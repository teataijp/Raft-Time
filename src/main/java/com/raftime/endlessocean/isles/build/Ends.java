package com.raftime.endlessocean.isles.build;

import java.util.*;

/**
 * Do ladders and bridges lead somewhere? A ladder needs a place to step on or off at its foot and at its head; a bridge (a built deck, narrower than long, over three blocks or more of air or water)
 * must not run into a wall with nothing beside it. Decks that end over water are jetties, and one that is open on neither end but in the middle is a balcony: both are left alone. Only for the audit.
 * A flight of three stairs or more that one can climb must end where one can walk on.
 * hook("hidden", x, y, z, r) keeps it quiet, as in Access.
 */
public final class Ends {
    private Ends() {}
    /** Half as many places as a deck must have at least. */ private static final int LONG = 4, /** Less ground than this beyond a bridge is no place to go to. */ PLACE = 40;
    private static boolean hard(Volume v, int i) { int k = Mat.kind(v.v[i] & 255); return k == 1 || k == 3; }
    private static boolean rung(Volume v, int i) { String s = v.blocks.get(i); return s != null && s.contains(":ladder"); }
    private static boolean clear(Volume v, int i) { return v.v[i] == 0 || v.v[i] == v.fluid.id; }

    static List<Support.Finding> check(Volume v, List<Support.Finding> out) { ladders(v, out); stairs(v, out); bridges(v, out); return out; }

    private static void add(Volume v, List<Support.Finding> out, boolean must, String kind, int i, int n, String what) {
        double x = v.X[i / v.ny], z = v.Z[i / v.ny]; int y = i % v.ny - v.sea; for (Anchor a : v.anchors) if (a.kind().equals(Anchor.HOOK) && a.arg().equals("hidden") && Math.hypot(a.x() - x, a.z() - z) <= a.r() + 2 && Math.abs(a.y() - y) <= Math.max(6, a.r())) return;
        out.add(new Support.Finding(must, kind, (int) Math.floor(x), y, (int) Math.floor(z), n, what));
    }
    private static void ladders(Volume v, List<Support.Finding> out) {
        int ny = v.ny; for (int k : new TreeSet<>(v.blocks.keySet())) {
            if (!rung(v, k) || k % ny == 0 || rung(v, k - 1)) continue; int top = k; while (top + 1 < v.v.length && rung(v, top + 1)) top++; if (top - k < 2) continue; // two rungs are a decoration or a step
            int gap = 0; while (gap < 12 && (k - 1 - gap) % ny > 0 && v.v[k - 1 - gap] == 0) gap++; boolean foot = gap <= 1 || off(v, k, k - 1, k + 1), head = off(v, k, top - 1, top + 2);
            if (!foot) add(v, out, true, "ladder hangs", k, top - k + 1, "its foot is " + gap + " blocks above " + (v.v[k - 1 - gap] == v.fluid.id ? "the water" : "the ground")); if (!head) add(v, out, true, "ladder leads nowhere", top, top - k + 1, "no place to step off at its head");
        }
    }
    private static final String[] WAY = {"facing=east", "facing=west", "facing=south", "facing=north"};
    /** Side a flight climbs to if this block is a step of it, else -1. */
    private static int step(Volume v, int i) { String s = i < 1 || i >= v.v.length ? null : v.blocks.get(i); if (s == null || !s.contains("_stairs[") || s.contains("half=top")) return -1; for (int d = 0; d < 4; d++) if (s.contains(WAY[d])) return d; return -1; }
    private static void stairs(Volume v, List<Support.Finding> out) {
        int ny = v.ny; int[] D = {ny, -ny, ny * v.nx, -ny * v.nx}; BitSet w = Check.afoot(v), told = new BitSet();
        for (int t : new TreeSet<>(v.blocks.keySet())) {
            int f = step(v, t); if (f < 0 || step(v, t + D[f] + 1) == f || !w.get(t + 1) || told.get(t)) continue; int n = 1, b = t; while (step(v, b - D[f] - 1) == f && w.get(b - D[f])) { b -= D[f] + 1; n++; } if (n < 3) continue;
            // the whole width of the top step, then what one gets to from it without going down the flight again
            BitSet seen = new BitSet(); ArrayDeque<Integer> q = new ArrayDeque<>(); int side = D[(f + 2) % 4 < 2 ? 0 : 2]; for (int o = -1; o < 2; o += 2) for (int j = t; step(v, j) == f && w.get(j + 1) && !seen.get(j + 1) | j == t; j += o * side) { told.set(j); if (!seen.get(j + 1)) { seen.set(j + 1); q.add(j + 1); } } int free = 0;
            while (!q.isEmpty() && free < 3) { int i = q.poll(); for (int d = 0; d < 4; d++) for (int y = -1; y < 2; y++) { int j = i + D[d] + y; if (j < 1 || j >= v.v.length || !w.get(j) || seen.get(j) || step(v, j - 1) == f && y < 0 || !Check.steps(v, i, (i + D[d]) / ny, i % ny, y)) continue; seen.set(j); q.add(j); free++; } }
            if (free < 2) add(v, out, false, "stair leads nowhere", t + 1, n, "no floor to step on at its top");
        }
    }
    /** A place to stand beside the ladder, or on its own column above it, between two heights. */
    private static boolean off(Volume v, int k, int from, int to) {
        int c = k / v.ny, x = c % v.nx, z = c / v.nx; for (int y = from % v.ny; y <= to % v.ny; y++) { if (y < 1 || y > v.ny - 3) continue; for (int d = 0; d < 5; d++) { int X = x + (d == 0 ? 1 : d == 1 ? -1 : 0), Z = z + (d == 2 ? 1 : d == 3 ? -1 : 0); if (X < 0 || Z < 0 || X >= v.nx || Z >= v.nz) continue; int i = (Z * v.nx + X) * v.ny + y; if (!rung(v, i) && Check.stands(v, i)) return true; } } return false;
    }

    private static void bridges(Volume v, List<Support.Finding> out) {
        int ny = v.ny; BitSet w = Check.afoot(v), deck = new BitSet();
        for (int i = w.nextSetBit(0); i >= 0; i = w.nextSetBit(i + 1)) { if (i % ny < 6 || v.tag[i - 1] != Volume.BUILT || !hard(v, i - 1)) continue; int b = i - 2; if (hard(v, b)) b--; if (hard(v, b)) b--; boolean free = true; for (int q = 0; q < 3 && free; q++) free = (b - q) % ny > 0 && clear(v, b - q); for (int q = 2; q < 8 && free; q++) free = i % ny + q >= ny || !hard(v, i + q); if (free) deck.set(i); } // under a ceiling it is the floor of a room
        int[] D = {ny, -ny, ny * v.nx, -ny * v.nx}; BitSet left = (BitSet) deck.clone();
        for (int s = left.nextSetBit(0); s >= 0; s = left.nextSetBit(s + 1)) {
            int[] all = flood(v, left, s, D); for (int i : all) left.clear(i); if (all.length < LONG * 2 || all.length > 200) continue; BitSet own = new BitSet(); for (int i : all) own.set(i);
            for (int k = 0; k < 4; k += 2) { // along each axis: what lies straight ahead at its two edges, and how much of it
                BitSet[] at = {ahead(w, own, all, D[k]), ahead(w, own, all, D[k + 1])}; boolean[] good = new boolean[2]; for (int e = 0; e < 2; e++) good[e] = beyond(at[e], w, own, D).cardinality() >= PLACE; if (good[0] == good[1]) continue;
                int e = good[0] ? 1 : 0, d = D[k + e], wall = 0, end = -1; BitSet rest = beyond(at[e], w, own, D); boolean use = false; for (int i : all) rest.set(i);
                for (int i = rest.nextSetBit(0); i >= 0; i = rest.nextSetBit(i + 1)) {
                    boolean edge = own.get(i) ? !own.get(i + d) && !own.get(i + d - 1) && !own.get(i + d + 1) : true; if (!edge || i + d < 1 || i + d + 1 >= v.v.length) continue;
                    if (!rest.get(i + d) && Mat.kind(v.v[i + d] & 255) == 1 && Mat.kind(v.v[i + d + 1] & 255) == 1 && v.tag[i + d + 1] == Volume.BUILT) { wall++; if (end < 0) end = i; }
                    for (int f : D) for (int y = -1; y < 3; y++) { String t = i + f + y < 0 ? null : v.blocks.get(i + f + y); use |= t != null && (t.contains("ladder") || t.contains("_door") || t.contains("chest") || t.contains("_bed") || t.contains("lectern")); }
                }
                if (end >= 0) for (Anchor q : v.anchors) if ((q.kind().equals(Anchor.LANDING) || q.kind().equals(Anchor.MOORING)) && Math.hypot(q.x() - v.X[end / ny], q.z() - v.Z[end / ny]) < 6) use = true;
                if (!use && wall >= 2) { add(v, out, false, "bridge ends at a wall", end, all.length, "nothing to walk on to there"); break; }
            }
        }
    }
    private static int[] flood(Volume v, BitSet in, int s, int[] D) { int[] q = new int[64]; int a = 0, b = 0; BitSet done = new BitSet(); q[b++] = s; done.set(s); while (a < b) { int i = q[a++]; for (int d : D) for (int y = -1; y < 2; y++) { int j = i + d + y; if (j < 0 || !in.get(j) || done.get(j)) continue; done.set(j); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = j; } } return Arrays.copyOf(q, b); }
    /** The top of a parapet or railing: one block up and down again behind it. Nobody takes that for a way. */
    private static boolean ridge(BitSet w, int j, int d) { return j + d >= 0 && !w.get(j + d) && !w.get(j + d + 1); }
    /** Places next to the edge of a deck in one direction that are not the deck. */
    private static BitSet ahead(BitSet w, BitSet own, int[] all, int d) { BitSet o = new BitSet(); for (int i : all) for (int y = -1; y < 2; y++) { int j = i + d + y; if (j >= 1 && w.get(j) && !own.get(j) && !(y == 1 && ridge(w, j, d))) o.set(j); } return o; }
    /** Where one can walk from there without going over the bridge, up to PLACE places. */
    private static BitSet beyond(BitSet from, BitSet w, BitSet own, int[] D) { BitSet o = (BitSet) from.clone(); ArrayDeque<Integer> q = new ArrayDeque<>(); for (int i = from.nextSetBit(0); i >= 0; i = from.nextSetBit(i + 1)) q.add(i); int n = q.size(); while (!q.isEmpty() && n < PLACE) { int i = q.poll(); for (int d : D) for (int y = -1; y < 2; y++) { int j = i + d + y; if (j < 1 || !w.get(j) || own.get(j) || o.get(j) || y == 1 && ridge(w, j, d)) continue; o.set(j); q.add(j); n++; } } return o; }
}
