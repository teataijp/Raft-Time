package com.raftime.endlessocean.isles.build;

import java.util.*;

/**
 * No light hangs in the air. The designs set their lamps before or after the ground, trees and roofs around them, and where a cave turned out higher, a
 * cliff stepped back or a tree is grown by the pack instead, some were left with nothing beside them; the placer then even made glowstone of a torch and
 * froglight of a lantern that had nothing to stand on. After the drawing every such lamp gets a post, a chain or solid ground, or goes.
 */
public final class Lamps {
    private Lamps() {}
    /** Pieces with more blocks than this are a floating rock or a building, not a lamp. */
    private static final int MOST = 400;
    /** Longest post and longest chain. */
    private static final int POST = 5, CHAIN = 8;
    private static final String[] WORDS = {"light", "lantern", "torch", "candle", "glowstone", "campfire", "end_rod", "lamp", "fire", "bulb"};

    static boolean lit(Mat m, String state) { if (state == null) return m.kind == 3 && m != Mat.LAVA && m != Mat.MAGMA; for (String w : WORDS) if (state.contains(w)) return true; return false; }
    /** What a lamp may hang on: solid blocks, and the caps of the great fungi, where shroomlight grows. */
    private static boolean holds(Mat m) { return m.kind == 1 || m.kind == 3 && m != Mat.LAVA || m == Mat.CRIMSON_CAP || m == Mat.WARPED_CAP; }

    /** Every body of blocks with a light in it that touches nothing else, by faces. Each is a list of indices, column * ny + level. */
    private static List<int[]> loose(int nx, int nz, int ny, BitSet solid, BitSet lit, Set<Integer> spare) {
        List<int[]> out = new ArrayList<>(); BitSet known = new BitSet(), mine = new BitSet(); mine.set(nx * nz * ny); /* one for all bodies, emptied after each: a new one per lamp would be as long as the island. The bit past the end stays set, or every clear() would look through the whole length for the last one */ int row = nx * ny; int[] q = new int[MOST + 8];
        for (int i = lit.nextSetBit(0); i >= 0; i = lit.nextSetBit(i + 1)) {
            if (known.get(i)) continue; int a = 0, b = 0; boolean held = false; q[b++] = i; mine.set(i);
            while (a < b && !held) {
                int p = q[a++], y = p % ny, x = p / ny % nx, z = p / row; if (y == 0 || x == 0 || z == 0 || x == nx - 1 || z == nz - 1 || spare.contains(p)) { held = true; break; }
                for (int n : new int[]{p + 1, p - 1, p + ny, p - ny, p + row, p - row}) { if (n % ny == 0 && n == p + 1 || !solid.get(n) || mine.get(n)) continue; if (known.get(n) || b >= MOST) { held = true; break; } mine.set(n); q[b++] = n; }
            }
            for (int k = 0; k < b; k++) { mine.clear(q[k]); if (held) known.set(q[k]); } if (!held) { for (int k = 0; k < b; k++) lit.clear(q[k]); out.add(Arrays.copyOf(q, b)); }
        }
        return out;
    }

    /** Mends a drawing; call it when everything else is done. Returns how many lamps hung loose. */
    public static int mend(Volume v) {
        BitSet solid = new BitSet(v.v.length), lit = new BitSet(); for (int i = 0; i < v.v.length; i++) { if (v.v[i] == 0 || v.tag[i] == Volume.WILD) continue; Mat m = Mat.of(v.v[i]); if (holds(m)) solid.set(i); if (m.kind == 3 && !v.blocks.containsKey(i) && lit(m, null)) lit.set(i); }
        for (var e : v.blocks.entrySet()) if (v.v[e.getKey()] != 0 && lit(Mat.of(v.v[e.getKey()]), e.getValue())) lit.set(e.getKey());
        // lamps that a trial lights are its own business
        Set<Integer> spare = new HashSet<>(); for (Anchor a : v.anchors) if (a.kind().equals(Anchor.HOOK) && a.y() + v.sea >= 0 && a.y() + v.sea < v.ny) spare.add(v.cell(a.x(), a.z()) * v.ny + a.y() + v.sea);
        List<int[]> bad = loose(v.nx, v.nz, v.ny, solid, lit, spare); for (int[] b : bad) for (int i : b) solid.clear(i); /* nothing hangs on what hangs itself */ for (int[] b : bad) mend(v, b, solid); return bad.size();
    }
    /** A thing of its own and no scrap that hangs in the air itself. */
    private static boolean firm(Volume v, int i, BitSet solid) {
        if (!solid.get(i)) return false; int row = v.nx * v.ny; Set<Integer> seen = new HashSet<>(Set.of(i)); ArrayDeque<Integer> q = new ArrayDeque<>(seen);
        while (!q.isEmpty() && seen.size() <= MOST) { int p = q.poll(); if (p % v.ny == 0) return true; for (int n : new int[]{p + 1, p - 1, p + v.ny, p - v.ny, p + row, p - row}) if (n >= 0 && n < v.v.length && solid.get(n) && seen.add(n)) q.add(n); } return seen.size() > MOST;
    }
    private static boolean room(Volume v, int i) { int k = Mat.KIND[v.v[i]]; return k == 0 || v.tag[i] == Volume.WILD || k == 4 && !v.blocks.containsKey(i); }
    private static void clear(Volume v, int i, BitSet solid) { int y = i % v.ny; boolean wet = y < v.sea && (v.v[i + 1] == v.fluid.id || v.v[i - 1] == v.fluid.id || v.v[i + v.ny] == v.fluid.id || v.v[i - v.ny] == v.fluid.id); v.v[i] = wet ? v.fluid.id : 0; v.tag[i] = Volume.AUTO; v.blocks.remove(i); solid.clear(i); }
    private static void set(Volume v, int i, Mat m, String state, BitSet solid) { v.v[i] = m.id; v.tag[i] = Volume.BUILT; if (state == null) v.blocks.remove(i); else v.blocks.put(i, state); if (holds(m)) solid.set(i); }

    private static void mend(Volume v, int[] body, BitSet solid) {
        int low = Integer.MAX_VALUE, first = body[0]; boolean plain = true, whole = true; for (int i : body) { Mat m = Mat.of(v.v[i]); if (!lit(m, v.blocks.get(i))) plain = false; if (m == Mat.CHEST) whole = false; if (i % v.ny < low) { low = i % v.ny; first = i; } }
        if (!plain) { // a frame, a post, a brazier: its feet go down to the ground
            Set<Integer> own = new HashSet<>(); for (int i : body) own.add(i); boolean stands = false;
            for (int i : body) { int y = i % v.ny; if (y > low + 1 || own.contains(i - 1)) continue; int d = 1, far = whole && y >= v.sea ? 8 : 40; while (d <= far && y - d > 0 && !solid.get(i - d)) d++; if (d > far || y - d <= 0 || !firm(v, i - d, solid)) continue; /* an islet with a chest that floats on the water gets a foot */ Mat m = Mat.of(v.v[i]); boolean own2 = m.kind != 1 || v.blocks.containsKey(i); for (int k = 1; k < d; k++) set(v, i - k, own2 ? Mat.LOG_DARK : m, null, solid); stands = true; }
            if (!stands && whole) for (int i : body) clear(v, i, solid); return;
        }
        Mat m = Mat.of(v.v[first]); String was = v.blocks.get(first); for (int i : body) clear(v, i, solid); if (m == Mat.AMETHYST) return; // a crystal without a wall is no lamp
        int down = 1; while (down <= CHAIN && low - down > 0 && !solid.get(first - down) && (room(v, first - down) || v.v[first - down] == v.fluid.id)) down++; boolean ground = down <= CHAIN && low - down > 0 && firm(v, first - down, solid);
        if (v.v[first] == v.fluid.id) { if (ground && v.v[first - down] != Mat.SAND.id) set(v, first - down, m, was, solid); else if (ground) set(v, first - down + 1, m, was, solid); return; } // under water it lies in the ground
        if (ground && down <= POST + 1) for (int k = 1; k < down; k++) if (v.v[first - k] == v.fluid.id) ground = false;
        if (m == Mat.TORCH && ground) { set(v, first - down + 1, m, null, solid); return; }
        if (ground && down <= POST + 1) { for (int k = 1; k < down; k++) set(v, first - k, Mat.LOG_DARK, "minecraft:dark_oak_fence", solid); set(v, first, m == Mat.SOUL_FIRE ? m : Mat.LANTERN, null, solid); return; }
        int up = 1; while (up <= CHAIN && low + up < v.ny - 1 && !solid.get(first + up) && room(v, first + up)) up++;
        if (up <= CHAIN && low + up < v.ny - 1 && firm(v, first + up, solid)) { for (int k = 1; k < up; k++) set(v, first + k, Mat.IRON, "minecraft:chain", solid); set(v, first, m == Mat.SOUL_FIRE ? m : Mat.LANTERN, null, solid); }
    }

    /** The same question for a finished island, also one drawn by an earlier version: the loose lamps, each body a list of column * ny + level. */
    static int[][] loose(Baked b) {
        BitSet solid = new BitSet(b.nx * b.nz * b.ny), lit = new BitSet();
        for (int c = 0; c < b.nx * b.nz; c++) { int k = c * b.ny; b.runs(c, (from, to, code) -> {
            if (code == Baked.ROCK || code == Baked.GUARDED) { solid.set(k + from, k + to + 1); return; } int n = code - (code >= Baked.BUILT ? Baked.BUILT : Baked.PLACE); if (n < 0 || code >= Flow.LAVA) return; Mat m = Mat.of(n); if (holds(m)) solid.set(k + from, k + to + 1); if (lit(m, null)) lit.set(k + from, k + to + 1); }); }
        b.blocks.forEach((i, s) -> lit.set(i, b.code(i / b.ny, i % b.ny) >= Baked.BUILT && lit(Mat.STONE, s)));
        Set<Integer> spare = new HashSet<>(); for (Anchor a : b.anchors) if (a.kind().equals(Anchor.HOOK)) { int c = b.col((int) Math.floor(a.x() + b.nx / 2.) - b.nx / 2, (int) Math.floor(a.z() + b.nz / 2.) - b.nz / 2); if (c >= 0) spare.add(c * b.ny + a.y() + b.sea); }
        return loose(b.nx, b.nz, b.ny, solid, lit, spare).toArray(int[][]::new);
    }
}
