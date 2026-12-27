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
    private static BitSet in(Volume v) { BitSet o = new BitSet(); for (Anchor a : v.anchors) if (a.kind().equals(Anchor.LANDING)) o.or(Check.strict(v, a.x(), a.z(), 6)); return o; }
    private static BitSet home(Volume v, BitSet in) { BitSet o = new BitSet(); for (Anchor a : v.anchors) if (a.kind().equals(Anchor.LANDING)) o.or(Check.back(v, in, a.x(), a.z(), 6)); return o; }

    private static List<Trap> traps(Volume v, BitSet in, BitSet home) {
        List<Anchor> spare = new ArrayList<>(); for (Anchor a : v.anchors) if (a.kind().equals(Anchor.HOOK) && a.arg().equals("hidden")) spare.add(a);
        BitSet trap = (BitSet) in.clone(); trap.andNot(home); int ny = v.ny, n = v.v.length; int[] D = {ny, -ny, ny * v.nx, -ny * v.nx}; List<Trap> out = new ArrayList<>();
        for (int i = trap.nextSetBit(0); i >= 0; i = trap.nextSetBit(i + 1)) {
            int[] q = new int[64]; int a = 0, b = 0, wet = 0; boolean free = false; q[b++] = i; trap.clear(i);
            while (a < b) { int k = q[a++], c = k / ny; if (v.v[k - 1] == v.fluid.id) wet++; for (int y = 0; y < 3 && k + y < n; y++) free |= water(v, k + y); // under water
                for (int y = -1; y < 3; y++) { if (k + y < 0 || k + y >= n) continue; free |= climb(v, k + y); for (int d : D) if (k + y + d >= 0 && k + y + d < n) free |= climb(v, k + y + d); }
                for (int d : D) { int e = k + d; if (e < 4 || e + 1 >= n || shut(v, e) || shut(v, e + 1)) continue; boolean floor = false; for (int y = 1; y < 5; y++) floor |= shut(v, e - y) || v.v[e - y] == v.fluid.id; if (!floor) free = true; }
                for (Anchor s : spare) if (Math.hypot(v.X[c] - s.x(), v.Z[c] - s.z()) <= s.r() + 2) free = true; if (k % ny <= 1 || c % v.nx < 2 || c % v.nx > v.nx - 3 || c / v.nx < 2 || c / v.nx > v.nz - 3) free = true;
                for (int d : D) for (int dy = -3; dy <= 3; dy++) { int e = k + d + dy; if (e >= 0 && e < n && trap.get(e)) { trap.clear(e); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = e; } } }
            if (v.fluid == Mat.LAVA && wet * 2 > b) free = true; /* nobody swims in lava */ if (!free && b >= LEAST) out.add(new Trap(Arrays.copyOf(q, b), wet * 2 > b));
        }
        out.sort((x, y) -> y.cells.length - x.cells.length); return out;
    }
    /** Lowers a natural bank by one block, three wide where it can, on every pool that has none to walk out over. For the game and the audit alike; gives the number of pools freed. A dry hollow gets a fan of rubble against its lowest rim; between masonry and under cliffs a ladder hangs there. */
    public static int free(Volume v) {
        if (!landed(v)) return 0; int done = 0, ny = v.ny; int[] D = {ny, -ny, ny * v.nx, -ny * v.nx};
        for (int pass = 0; pass < 4; pass++) { // one way out can open the next pool, seldom twice
            BitSet in = in(v), home = home(v, in); int now = 0;
            for (Trap t : traps(v, in, home)) { if (!t.wet) { if (scree(v, home, t, D) || rungs(v, home, t, D)) now++; continue; } int best = -1, side = 0, most = -1;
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
        for (int i = from; i < foot + rise; i++) v.block(i / ny, i % ny, "minecraft:ladder[facing=" + away[side] + ",waterlogged=" + (i < foot) + "]", m); return true;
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

    public static List<Support.Finding> check(Volume v, List<Support.Finding> out) {
        if (!landed(v)) return out; BitSet in = in(v); int ny = v.ny, small = 0;
        for (Trap t : traps(v, in, home(v, in))) {
            boolean chest = false; for (Anchor a : v.anchors) if (a.kind().equals(Anchor.CHEST)) for (int k : t.cells) if (Math.abs(v.X[k / ny] - a.x()) < 2 && Math.abs(v.Z[k / ny] - a.z()) < 2 && Math.abs(k % ny - v.sea - a.y()) < 3) chest = true;
            boolean must = chest || t.cells.length >= (t.wet ? WET : DRY); if (!must && ++small > 4) continue; int k = t.cells[0], c = k / ny;
            out.add(new Support.Finding(must, "no way back out", (int) Math.floor(v.X[c]), k % ny - v.sea, (int) Math.floor(v.Z[c]), t.cells.length, (t.wet ? "water without a flat shore" : "a hollow without steps") + (chest ? ", with a chest" : "")));
        }
        return out;
    }
}
