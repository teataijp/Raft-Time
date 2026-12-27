package com.raftime.endlessocean.isles.build;

import java.util.*;

/**
 * Can the player get back out? For the audit: every hollow, cave and flooded cut one can walk, drop or swim into from the landing must have a way back to it, by steps of one block, level
 * ground at the water's edge or something to climb. A ledge from which one can fall farther down is
 * no trap. For now it only names places to look at: water one cannot climb out of is common, and a pair of eyes has to say where it matters. Places a design means to be left another way (a grapple, a lift) carry hook("hidden", x, y, z, r), like in Access.
 */
public final class Escape {
    private Escape() {}
    /** Smaller holes are a nuisance, not a trap. */ private static final int LEAST = 4;
    private static boolean climb(Volume v, int i) { String s = v.blocks.get(i); return s != null ? s.contains("ladder") || s.contains("vine") || s.contains("scaffolding") : v.v[i] == Mat.VINE.id; }

    private static boolean shut(Volume v, int i) { return (Mat.kind(v.v[i] & 255) & 1) == 1; }
    public static List<Support.Finding> check(Volume v, List<Support.Finding> out) {
        Anchor from = null; List<Anchor> spare = new ArrayList<>(); for (Anchor a : v.anchors) { if (a.kind().equals(Anchor.LANDING) && from == null) from = a; if (a.kind().equals(Anchor.HOOK)) if (a.arg().equals("hidden")) spare.add(a); } if (from == null) return out;
        BitSet in = Check.strict(v, from.x(), from.z(), 6), trap = (BitSet) in.clone(); trap.andNot(Check.back(v, in, from.x(), from.z(), 6)); int ny = v.ny, n = v.v.length; int[] D = {ny, -ny, ny * v.nx, -ny * v.nx};
        List<int[]> found = new ArrayList<>(); // size, first cell
        for (int i = trap.nextSetBit(0); i >= 0; i = trap.nextSetBit(i + 1)) {
            ArrayDeque<Integer> q = new ArrayDeque<>(List.of(i)); trap.clear(i); int size = 0; boolean free = false;
            while (!q.isEmpty()) { int k = q.poll(), c = k / ny; size++; for (int y = -1; y < 3; y++) { if (k + y < 0 || k + y >= n) continue; free |= climb(v, k + y); for (int d : D) if (k + y + d >= 0 && k + y + d < n) free |= climb(v, k + y + d); }
                for (int d : D) { int e = k + d; if (e < 4 || e + 1 >= n || shut(v, e) || shut(v, e + 1)) continue; boolean floor = false; for (int y = 1; y < 5; y++) floor |= shut(v, e - y) || v.v[e - y] == v.fluid.id; if (!floor) free = true; }
                for (Anchor a : spare) if (Math.hypot(v.X[c] - a.x(), v.Z[c] - a.z()) <= a.r() + 2) free = true; if (k % ny <= 1 || c % v.nx < 2 || c % v.nx > v.nx - 3 || c / v.nx < 2 || c / v.nx > v.nz - 3) free = true;
                for (int d : D) for (int dy = -3; dy <= 3; dy++) { int e = k + d + dy; if (e >= 0 && e < n && trap.get(e)) { trap.clear(e); q.add(e); } } }
            if (!free && size >= LEAST) found.add(new int[]{size, i});
        }
        found.sort((a, b) -> b[0] - a[0]); for (int[] f : found.subList(0, Math.min(6, found.size()))) { int c = f[1] / ny; out.add(new Support.Finding(false, "no way back out", (int) Math.floor(v.X[c]), f[1] % ny - v.sea, (int) Math.floor(v.Z[c]), f[0], "whoever gets in here stays, " + (v.v[f[1] - 1] == v.fluid.id ? "in the water" : "on foot"))); }
        return out;
    }
}
