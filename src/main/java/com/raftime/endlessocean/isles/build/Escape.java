package com.raftime.endlessocean.isles.build;

import java.util.*;

/**
 * Can the player get back out? Every hollow, cave and pool one can walk, drop or swim into from the landing must have a way back to it, by steps of one block, level ground at the water's edge
 * or something to climb: nobody climbs a whole block out of deep water. A ledge from which one can fall farther down is no trap, and under water one swims up. free() gives a pool a flat piece
 * of shore; check() names what is left. Places a design means to be left another way (a grapple, a lift) carry hook("hidden", x, y, z, r), like in Access.
 */
public final class Escape {
    private Escape() {}
    /** Smaller holes are not looked at; from these sizes on a trap is a fault, and always when a chest lies in it. */ private static final int LEAST = 4, WET = 50, DRY = 30;
    private record Trap(int[] cells, boolean wet) {}
    private static boolean climb(Volume v, int i) { String s = v.blocks.get(i); return s != null ? s.contains("ladder") || s.contains("vine") || s.contains("scaffolding") : v.v[i] == Mat.VINE.id; }
    private static boolean shut(Volume v, int i) { return (Mat.kind(v.v[i] & 255) & 1) == 1; }
    private static boolean water(Volume v, int i) { if (v.v[i] == v.fluid.id || v.v[i] == Mat.KELP.id) return true; String s = v.blocks.get(i); return s != null && (s.contains("waterlogged=true") || s.contains("kelp") || s.contains("seagrass") || s.contains("sea_pickle")); }
    private static boolean landed(Volume v) { for (Anchor a : v.anchors) if (a.kind().equals(Anchor.LANDING)) return true; return false; }
    /** What one gets to from any landing, and from where one gets back to any of them: like Access. */
    private static BitSet in(Volume v, boolean dry) { BitSet o = new BitSet(); if (dry) o = Check.afoot(v); else for (Anchor a : v.anchors) if (a.kind().equals(Anchor.LANDING)) o.or(Check.loose(v, a.x(), a.z(), 6)); overboard(v, o, dry); falls(v, o, dry); return o; }
    /** So many blocks one falls on to hard ground and lives (damage 17 of 20); into water from any height; into lava nobody does. */ private static final int FALL = 20;
    private static boolean firm(Volume v, int i) { return shut(v, i) && v.tag[i] != Volume.WILD; }
    /** Adds every place somebody drops into who walks, runs or is pushed off an edge anywhere, up to three blocks out from it, and all one walks to from there. */
    private static void falls(Volume v, BitSet o, boolean dry) {
        int ny = v.ny, nx = v.nx, b = 0; int[] D = {1, -1, nx, -nx}, q = new int[Math.max(1 << 14, o.cardinality() + 64)]; for (int i = o.nextSetBit(0); i >= 0; i = o.nextSetBit(i + 1)) q[b++] = i; BitSet air = new BitSet(v.v.length);
        while (b > 0) { int i = q[--b], c = i / ny, y0 = i % ny, x = c % nx, z = c / nx; for (int d = 0; d < 4; d++) for (int r = 1; r < 4; r++) {
            int X = x + (d == 0 ? r : d == 1 ? -r : 0), Z = z + (d == 2 ? r : d == 3 ? -r : 0); if (X < 0 || Z < 0 || X >= nx || Z >= v.nz) break; int e = c + D[d] * r, to = -1;
            if (r == 1) for (int k = 1; k >= -3; k--) { int y = y0 + k, j = e * ny + y; if (y < 1 || y >= ny - 1 || o.get(j) || !Check.stands(v, j, dry) || !Check.steps(v, i, e, y0, k)) continue; o.set(j); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = j; }
            int j = e * ny + y0; if (y0 + 1 >= ny || firm(v, j) || firm(v, j + 1)) break; if (water(v, j) || firm(v, j - 1)) { if (r > 1 || firm(v, j - 1)) break; continue; }
            int k = j; while (k % ny > 1 && !firm(v, k - 1) && !water(v, k - 1) && v.v[k - 1] != v.fluid.id && v.v[k - 1] != Mat.LAVA.id && !air.get(k - 1)) k--; if (k % ny <= 1 || air.get(k - 1) || v.v[k - 1] == Mat.LAVA.id) continue; boolean wet = !firm(v, k - 1); if (!wet && j - k > FALL) continue;
            for (int a = k; a <= j; a++) air.set(a); if (o.get(k) || !Check.stands(v, k, dry)) continue; o.set(k); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = k; } }
    }
    /** Adds where a swimmer gets to who fell off a ship beside the island: the quay may be too high to have been walked down from. */
    private static void overboard(Volume v, BitSet o, boolean dry) {
        if (v.fluid == Mat.LAVA) return; int ny = v.ny; int[] D = {1, -1, v.nx, -v.nx}, q = new int[1 << 14]; int a = 0, b = 0;
        for (int c = 0; c < v.n2; c++) { int x = c % v.nx, z = c / v.nx, i = c * ny + v.sea; if (x > 0 && z > 0 && x < v.nx - 1 && z < v.nz - 1 || o.get(i) || v.v[i - 1] != v.fluid.id || !Check.stands(v, i)) continue; o.set(i); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = i; }
        while (a < b) { int i = q[a++], c = i / ny, x = c % v.nx, z = c / v.nx; for (int d = 0; d < 4; d++) { if (d == 0 && x == v.nx - 1 || d == 1 && x == 0 || d == 2 && z == v.nz - 1 || d == 3 && z == 0) continue; int e = c + D[d]; for (int k = 1; k >= -3; k--) { int y = i % ny + k, j = e * ny + y; if (y < 1 || y >= ny - 1 || o.get(j) || !Check.stands(v, j, dry) || !Check.steps(v, i, e, i % ny, k)) continue; o.set(j); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = j; } } }
    }
    private static BitSet home(Volume v, BitSet in, boolean dry) { BitSet o = new BitSet(); for (Anchor a : v.anchors) if (dry ? Check.moors(a) : a.kind().equals(Anchor.LANDING)) o.or(Check.back(v, in, a.x(), a.z(), 6)); return o; }

    /**
     * Pieces of ground and water one gets into and not back out of. A ladder, a deep drop or water to dive in is a way out only if it is followed to a place from where one gets home (or to another
     * piece that has such a place): a ledge over the same pool is none. The open sea counts like any pool: whoever falls in must be able to land somewhere.
     */
    private static List<Trap> traps(Volume v, BitSet in, BitSet home, boolean dry) {
        List<Anchor> spare = new ArrayList<>(); for (Anchor a : v.anchors) if (a.kind().equals(Anchor.HOOK) && a.arg().equals("hidden")) spare.add(a);
        BitSet trap = (BitSet) in.clone(); trap.andNot(home); BitSet good = (BitSet) home.clone(), known = new BitSet(); int ny = v.ny, n = v.v.length; int[] D = {ny, -ny, ny * v.nx, -ny * v.nx}; List<int[]> all = new ArrayList<>(); List<Set<Integer>> to = new ArrayList<>(); BitSet mark = new BitSet(n); /* one for all: a set as long as the island for every hollow would fill the memory */ List<Boolean> soggy = new ArrayList<>();
        for (int i = trap.nextSetBit(0); i >= 0; i = trap.nextSetBit(i + 1)) {
            int[] q = new int[64]; int a = 0, b = 0, wet = 0; boolean free = false; Set<Integer> exits = new HashSet<>(); q[b++] = i; trap.clear(i);
            while (a < b) {
                int k = q[a++], c = k / ny; if (v.v[k - 1] == v.fluid.id) wet++; free |= good.get(k);
                if (water(v, k)) { int y = k; while (y % ny < ny - 2 && water(v, y)) y++; if (!shut(v, y)) exits.add(y); } // one swims up
                for (int d = -1; d < 4; d++) for (int y = -1; y < 3; y++) { int e = k + y + (d < 0 ? 0 : D[d]); if (e < 1 || e >= n || !climb(v, e)) continue; int t = e; while (t % ny < ny - 3 && climb(v, t + 1)) t++; for (int h = 0; h < 3; h++) for (int f = -1; f < 4; f++) { int j = t + h + (f < 0 ? 0 : D[f]); if (j > 0 && j + 1 < n && j != k && Check.stands(v, j, dry)) exits.add(j); } }
                for (int d : D) { int e = k + d; if (e < 4 || e + 1 >= n || shut(v, e) || shut(v, e + 1)) continue; int y = 1; while (y < e % ny && !shut(v, e - y) && v.v[e - y] != v.fluid.id) y++; if (y >= 5 && !(dry && v.v[e - y] == Mat.LAVA.id) && (y - 1 <= FALL || v.v[e - y] == v.fluid.id)) exits.add(e - y + 1); }
                for (Anchor s : spare) if (Math.hypot(v.X[c] - s.x(), v.Z[c] - s.z()) <= s.r() + 2) free = true;
                for (int d : D) for (int dy = -3; dy <= 3; dy++) { int e = k + d + dy; if (e >= 0 && e < n && trap.get(e)) { trap.clear(e); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = e; } }
            }
            if (v.fluid == Mat.LAVA && wet * 2 > b) free = true; /* nobody swims in lava */ int[] cells = Arrays.copyOf(q, b); if (free) { for (int k : cells) good.set(k); continue; } all.add(cells); to.add(exits); soggy.add(wet * 2 > b);
        }
        // exits lead into other pieces, so it takes a few rounds until nothing changes
        for (boolean more = true; more; ) { more = false; for (int t = 0; t < all.size(); t++) { if (all.get(t) == null) continue; boolean out = false; for (int j : to.get(t)) if (out = good.get(j) || !in.get(j) && leads(v, j, good, known, mark, D, dry)) break; if (out) { for (int k : all.get(t)) good.set(k); all.set(t, null); more = true; } } if (more) known.clear(); }
        List<Trap> out = new ArrayList<>(); for (int t = 0; t < all.size(); t++) if (all.get(t) != null && all.get(t).length >= LEAST) out.add(new Trap(all.get(t), soggy.get(t)));
        out.sort((x, y) -> y.cells.length - x.cells.length); return out;
    }
    /** Whether one walks from a place nobody had reached before to ground that leads home. known = places that do not. */
    private static boolean leads(Volume v, int from, BitSet good, BitSet known, BitSet seen, int[] D, boolean dry) {
        if (known.get(from) || !Check.stands(v, from, dry)) return false; int ny = v.ny, a = 0, b = 0; int[] q = new int[256]; q[b++] = from; seen.set(from); boolean yes = false;
        while (a < b && !yes) { int i = q[a++], x = i / ny % v.nx, z = i / ny / v.nx; if (yes = good.get(i) || a > 20000 /* that is no hole */) break; for (int d = 0; d < 4; d++) { if (d == 0 && x == v.nx - 1 || d == 1 && x == 0 || d == 2 && z == v.nz - 1 || d == 3 && z == 0) continue; for (int k = 1; k >= -3; k--) { int j = i + D[d] + k; if (i % ny + k < 1 || i % ny + k >= ny - 1 || seen.get(j) || !Check.stands(v, j, dry) || !Check.steps(v, i, (i + D[d]) / ny, i % ny, k)) continue; seen.set(j); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = j; } } }
        for (int k = 0; k < b; k++) { seen.clear(q[k]); if (!yes) known.set(q[k]); } return yes;
    }
    /** Lowers a natural bank by one block, three wide where it can, on every pool that has none to walk out over. For the game and the audit alike; gives the number of pools freed. A dry hollow gets a fan of rubble against its lowest rim; between masonry and under cliffs a ladder hangs there. */
    public static int free(Volume v) {
        if (!landed(v)) return 0; int done = 0, ny = v.ny; int[] D = {ny, -ny, ny * v.nx, -ny * v.nx};
        for (int pass = 0; pass < 4; pass++) { // one way out can open the next pool, seldom twice
            BitSet in = in(v, true), home = home(v, in, true); int now = 0;
            for (Trap t : traps(v, in, home, true)) { if (!t.wet) { if (scree(v, home, t, D) || rungs(v, home, t, D)) now++; continue; } int best = -1, side = 0, most = -1;
                for (int k : t.cells) { if (v.v[k - 1] != v.fluid.id) continue; for (int d = 0; d < 4; d++) { int e = k + D[d]; if (!bank(v, home, e, D)) continue; int s = D[(d + 2) % 4], wide = (bank(v, home, e + s, D) ? 1 : 0) + (bank(v, home, e - s, D) ? 1 : 0); if (wide > most) { most = wide; best = e; side = s; } } }
                if (best < 0) { if (scree(v, home, t, D) || rungs(v, home, t, D)) now++; continue; } boolean l = bank(v, home, best + side, D), r = bank(v, home, best - side, D); lower(v, best); if (l) lower(v, best + side); if (r) lower(v, best - side); now++; }
            if (pass == 0 && v.fluid != Mat.LAVA && shore(v, in, home, D)) now++;
            done += now; if (now == 0) break;
        }
        return done;
    }
    /** Rubble from the ground of the lowest rim, from one block under it down by one with every step away; in a pool it runs out level with the water. Natural ground only, and nothing where a chest or the like stands. */
    private static boolean scree(Volume v, BitSet home, Trap t, int[] D) {
        int ny = v.ny, foot = -1, rise = t.wet ? 15 : 10; byte stone = 0; for (int k : t.cells) { if (!loose(v, k)) continue; for (int d : D) for (int up = t.wet ? 1 : 2; up < rise; up++) { int e = k + d + up; if (e < 0 || e >= v.v.length || e / ny != (k + d) / ny) break; if (home.get(e) && shut(v, e - 1) && v.tag[e - 1] == Volume.AUTO && open(v, k, up + 2)) { rise = up; foot = k; stone = v.v[e - 1]; break; } } }
        if (foot < 0) return false; int x0 = foot / ny % v.nx, z0 = foot / ny / v.nx, top = foot % ny + rise - 1; boolean done = false;
        for (int k : t.cells) { int c = k / ny, far = Math.abs(c % v.nx - x0) + Math.abs(c / v.nx - z0), want = Math.min(top - far, ny - 4); boolean pool = v.v[k - 1] == v.fluid.id; if (want < k % ny || want == k % ny && !pool || !loose(v, k)) continue; boolean ok = true; for (int y = k % ny; y < want + 2 && ok; y++) ok = v.v[c * ny + y] == 0 && !v.blocks.containsKey(c * ny + y); for (Anchor a : v.anchors) ok &= a.kind().equals(Anchor.SITE) || Math.abs(a.x() - v.X[c]) >= 2 || Math.abs(a.z() - v.Z[c]) >= 2; if (!ok) continue;
            for (int y = want - 1; y > 0; y--) { int i = c * ny + y; if (v.v[i] != 0 && v.v[i] != v.fluid.id || v.blocks.containsKey(i)) break; v.v[i] = stone; v.tag[i] = Volume.AUTO; } done = true; }
        return done;
    }
    /** Whoever falls into the open sea must be able to land somewhere: where no beach and no step allows it, a ladder hangs on the quay or the lowest cliff. */
    private static boolean shore(Volume v, BitSet in, BitSet home, int[] D) {
        int ny = v.ny, n = 0; boolean open = false; int[] q = new int[1 << 12]; for (int i = in.nextSetBit(0); i >= 0; i = in.nextSetBit(i + 1)) { if (v.v[i - 1] != v.fluid.id) continue; int c = i / ny, x = c % v.nx, z = c / v.nx; if (x < 3 || z < 3 || x > v.nx - 4 || z > v.nz - 4) { if (home.get(i)) return false; open = true; continue; } if (home.get(i)) continue; boolean wall = false; for (int d : D) { wall |= shut(v, i + d); if (climb(v, i + d) || climb(v, i + d - 1)) return false; } if (climb(v, i) || climb(v, i - 1)) return false; if (!wall) continue; if (n == q.length) q = Arrays.copyOf(q, n * 2); q[n++] = i; }
        return open && n > 0 && rungs(v, home, new Trap(Arrays.copyOf(q, n), true), D);
    }
    /** A ladder up the lowest whole wall that ends where one gets home. */
    private static boolean rungs(Volume v, BitSet home, Trap t, int[] D) {
        int ny = v.ny, foot = -1, side = 0, rise = 25; for (int k : t.cells) for (int d = 0; d < 4; d++) for (int up = 1; up < rise; up++) { int e = k + D[d] + up; if (e < 0 || e + 2 >= v.v.length || k % ny + up + 2 >= ny || !whole(v, e - 1) || v.v[k + up - 1] != 0 || v.blocks.containsKey(k + up - 1)) break; if (up > 1 && home.get(e) && v.v[k + up] == 0 && v.v[k + up + 1] == 0) { rise = up; foot = k; side = d; break; } }
        if (foot < 0) return false; int from = foot; if (v.v[foot - 1] == v.fluid.id && whole(v, foot - 1 + D[side])) from--; Mat m = Mat.VINE; String[] away = {"west", "east", "north", "south"}; // D: east, west, south, north
        // on bare rock only the first rungs are made by hand, above them vines hang down the cliff; by lava they would burn
        boolean bare = v.fluid != Mat.LAVA; for (int i = foot; i < foot + rise - 1 && bare; i++) bare = v.tag[i + D[side]] == Volume.AUTO && !v.blocks.containsKey(i + D[side]); for (int i = from; i < foot + rise; i++) if (bare && i > foot) { v.v[i] = Mat.VINE.id; v.tag[i] = Volume.BUILT; } else v.block(i / ny, i % ny, "minecraft:ladder[facing=" + away[side] + ",waterlogged=" + (i < foot) + "]", m); return true;
    }
    private static boolean whole(Volume v, int i) { if (!shut(v, i) || (Mat.kind(v.v[i] & 255)) != 1) return false; String s = v.blocks.get(i); return s == null || !s.matches(".*(slab|stairs|_wall|fence|pane|bars|door|lantern|chain|chest|barrel|cauldron|campfire|carpet|candle|pot|bed|sign|banner|leaves|ice|glass|shulker|rod|anvil|bell|lectern|end_portal).*"); }
    /** Air over a place, so many blocks high: under an overhang a ramp leads the head against the rock. */
    private static boolean open(Volume v, int k, int high) { for (int y = 0; y < high; y++) if (k + y >= v.v.length || v.v[k + y] != 0) return false; return true; }
    /** Open natural ground or plain water under the feet. */
    private static boolean loose(Volume v, int k) { return !v.blocks.containsKey(k - 1) && (v.v[k - 1] == v.fluid.id || shut(v, k - 1) && v.tag[k - 1] == Volume.AUTO); }
    /** A block of natural ground level with the feet of a swimmer, open above, from whose top one gets home over ground no higher. */
    private static boolean bank(Volume v, BitSet home, int e, int[] D) {
        if (e < 2 || e + 3 >= v.v.length || !shut(v, e) || !shut(v, e - 1) || v.tag[e] != Volume.AUTO || v.tag[e - 1] != Volume.AUTO || v.blocks.containsKey(e) || shut(v, e + 1) || shut(v, e + 2) || shut(v, e + 3) || v.blocks.containsKey(e + 1) || !home.get(e + 1)) return false;
        for (Anchor a : v.anchors) if (!a.kind().equals(Anchor.HOOK) && Math.abs(a.x() - v.X[e / v.ny]) < 2 && Math.abs(a.z() - v.Z[e / v.ny]) < 2) return false;
        for (int d : D) if (e + 1 + d > 0 && e + 1 + d < v.v.length && home.get(e + 1 + d)) return true; return false;
    }
    private static void lower(Volume v, int e) { byte top = v.v[e]; v.v[e] = 0; v.v[e - 1] = top; if (!shut(v, e + 1)) v.v[e + 1] = 0; }

    /** For trials: every place with no way back, and how big its piece is; and every place looked at. */
    static Map<Integer, Integer> trapped(Volume v) { Map<Integer, Integer> m = new HashMap<>(); BitSet in = in(v, true); for (Trap t : traps(v, in, home(v, in, true), true)) for (int k : t.cells) m.put(k, t.cells.length); return m; }
    static BitSet reach(Volume v) { return in(v, true); }
    public static List<Support.Finding> check(Volume v, List<Support.Finding> out) {
        if (!landed(v)) return out; BitSet in = in(v, true); int ny = v.ny, small = 0;
        for (Trap t : traps(v, in, home(v, in, true), true)) {
            boolean chest = false; for (Anchor a : v.anchors) if (a.kind().equals(Anchor.CHEST)) for (int k : t.cells) if (Math.abs(v.X[k / ny] - a.x()) < 2 && Math.abs(v.Z[k / ny] - a.z()) < 2 && Math.abs(k % ny - v.sea - a.y()) < 3) chest = true;
            boolean must = chest || t.cells.length >= (t.wet ? WET : DRY); if (!must && ++small > 4) continue; int k = t.cells[0], c = k / ny;
            out.add(new Support.Finding(must, "no way back out", (int) Math.floor(v.X[c]), k % ny - v.sea, (int) Math.floor(v.Z[c]), t.cells.length, (t.wet ? "water without a flat shore" : "a hollow without steps") + (chest ? ", with a chest" : "")));
        }
        return out;
    }
}
