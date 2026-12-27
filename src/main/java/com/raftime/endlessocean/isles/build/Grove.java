package com.raftime.endlessocean.isles.build;

import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/**
 * Woods in autumn colours. Ordinary woodland of a design is only a picture, the game's biomes grow their own; but no biome grows orange and golden trees, so these
 * are planted as they were drawn, all kinds that stand among them too, and the pack keeps its trees out of there. Works on a finished design: nothing else on the
 * island changes by it, and what would stand in somebody's way is left out.
 */
public final class Grove {
    private Grove() {}
    /** From an autumn tree so far the wood is ours. */ private static final int REACH = 22;
    /** So much of a flat place stays a clearing, for what the pack may build there; round it the wood stands as drawn. */ private static final double SITE = .7;
    /** Only to compare in tests. */ private static final boolean OFF = Boolean.getBoolean("endlessocean.nogrove");
    private static final boolean[] WOOD = Mat.set(Mat.LOG, Mat.LOG_DARK, Mat.LOG_PALE, Mat.LOG_CHERRY), LEAF = Mat.set(Mat.LEAVES, Mat.LEAVES_JUNGLE, Mat.LEAVES_PINE, Mat.LEAVES_CHERRY, Mat.LEAVES_AUTUMN, Mat.LEAVES_GOLD, Mat.LEAVES_ACACIA, Mat.LEAVES_PALE), GAY = Mat.set(Mat.LEAVES_AUTUMN, Mat.LEAVES_GOLD);

    private static final class Ints { int[] a = new int[256]; int n; void add(int i) { if (n == a.length) a = Arrays.copyOf(a, n * 2); a[n++] = i; } }

    /** Plants them; way and lane as in Baked. Returns how many trees were planted and how many left out, or null where no autumn wood was drawn. */
    static int[] plant(Volume v, boolean[] way, boolean[] lane) {
        final int ny = v.ny, nx = v.nx, nz = v.nz, N = v.v.length; boolean any = false; for (int i = 0; i < N && !any; i++) any = v.tag[i] == Volume.WILD && GAY[v.v[i] & 255]; if (!any || OFF) return null;
        // every trunk with its branches is one tree
        int[] own = new int[N]; List<Ints> trunk = new ArrayList<>(); trunk.add(null); for (int i = 0; i < N; i++) { if (own[i] != 0 || !wood(v, i)) continue; int id = trunk.size(); Ints t = new Ints(); trunk.add(t); own[i] = id; t.add(i); for (int k = 0; k < t.n; k++) { int j = t.a[k], y = j % ny, c = j / ny, x = c % nx, z = c / nx; for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int h = -1; h <= 1; h++) { if (x + a < 0 || z + b < 0 || x + a >= nx || z + b >= nz || y + h < 0 || y + h >= ny) continue; int e = ((z + b) * nx + x + a) * ny + y + h; if (own[e] == 0 && wood(v, e)) { own[e] = id; t.add(e); } } } }
        int n = trunk.size(); boolean[] noLeaf = new boolean[v.n2], noTrunk = bans(v, way, lane, noLeaf); int[] low = v.floorOfOurs(); List<int[]> signs = new ArrayList<>(); for (Map.Entry<Integer, String> e : v.blocks.entrySet()) if (e.getValue().contains("_sign")) signs.add(new int[]{e.getKey() / ny % nx, e.getKey() / ny / nx, e.getKey() % ny});
        // leaves belong to the trunk they are nearest to, step by step; those in the way are left out, and whatever hung on them
        int[] step = {1, -1, ny, -ny, nx * ny, -nx * ny}; int[] gay = new int[n], all = new int[n]; Ints edge = new Ints(); for (int t = 1; t < n; t++) for (int k = 0; k < trunk.get(t).n; k++) edge.add(trunk.get(t).a[k]);
        Ints[] crown = new Ints[n]; for (int far = 0; far < 8 && edge.n > 0; far++) { Ints next = new Ints(); for (int k = 0; k < edge.n; k++) { int i = edge.a[k], y = i % ny, c = i / ny, x = c % nx, z = c / nx; for (int d = 0; d < 6; d++) {
            if (d == 0 && y == ny - 1 || d == 1 && y == 0 || d == 2 && x == nx - 1 || d == 3 && x == 0 || d == 4 && z == nz - 1 || d == 5 && z == 0) continue; int e = i + step[d]; if (own[e] != 0 || v.tag[e] != Volume.WILD || !LEAF[v.v[e] & 255]) continue; int t = own[i]; if (GAY[v.v[e] & 255]) gay[t]++; all[t]++;
            if (blocked(v, e, noLeaf, way, low, signs)) { own[e] = -1; continue; } own[e] = t; if (crown[t] == null) crown[t] = new Ints(); crown[t].add(e); next.add(e); } } edge = next; }
        // the wood is ours around every tree in autumn colours
        double[] near; { boolean[] core = new boolean[v.n2]; boolean some = false; for (int t = 1; t < n; t++) if (gay[t] >= 8) { core[trunk.get(t).a[0] / ny] = true; some = true; } if (!some) return null; near = v.edt((x, z, c) -> !core[c]); }
        int planted = 0, left = 0; for (int t = 1; t < n; t++) {
            Ints w = trunk.get(t); if (near[w.a[0] / ny] > REACH) continue; boolean ok = false, bad = false; int pale = 0;
            for (int k = 0; k < w.n; k++) { int i = w.a[k], c = i / ny, y = i % ny; if (v.v[i] == Mat.LOG_PALE.id) pale++; if (!wood(v, i - 1)) { if (y == low[c] + 1 && y > v.sea && firm(v, i - 1)) ok = true; } bad |= noTrunk[c] && y < low[c] + 6; for (int d : step) { int e = i + d; if (e >= 0 && e < N && v.tag[e] == Volume.BUILT && (d != 1 || i % ny < ny - 1)) bad = true; } }
            int got = crown[t] == null ? 0 : crown[t].n; if (!ok || bad || got < all[t] * .7) { left++; continue; } planted++;
            for (int k = 0; k < w.n; k++) v.tag[w.a[k]] = Volume.GROWN; for (int k = 0; k < got; k++) { int i = crown[t].a[k]; v.tag[i] = Volume.GROWN; if (pale * 2 > w.n && v.v[i] == Mat.LEAVES.id) v.blocks.put(i, "minecraft:birch_leaves"); }
        }
        // the tip of a limb that meets it at a corner only becomes a leaf of its crown; what then still hangs on nothing stays a picture
        BitSet held = held(v, low, false); for (int i = 1; i < N; i++) { if (v.tag[i] != Volume.GROWN || !WOOD[v.v[i] & 255] || held.get(i)) continue; for (int d : step) { int e = i + d; if (e >= 0 && e < N && v.tag[e] == Volume.GROWN && LEAF[v.v[e] & 255]) { v.v[i] = v.v[e]; String s = v.blocks.get(e); if (s != null) v.blocks.put(i, s); break; } } }
        held = held(v, low, true); for (int i = 0; i < N; i++) if (v.tag[i] == Volume.GROWN && !held.get(i)) { v.tag[i] = Volume.WILD; v.blocks.remove(i); }
        v.grove = new boolean[v.n2]; int land = 0, ours = 0; for (int c = 0; c < v.n2; c++) { v.grove[c] = near[c] <= REACH; if (low[c] > v.sea) { land++; if (v.grove[c]) ours++; } }
        if (ours * 2 > land) Arrays.fill(v.grove, true); // an island that is mostly autumn is so to its last corner
        return new int[]{planted, left};
    }
    private static final boolean[] DRY = Mat.set(Mat.GRASS_DRY, Mat.SAND, Mat.RED_SAND, Mat.TERRACOTTA, Mat.TERRACOTTA_ORANGE, Mat.TERRACOTTA_YELLOW, Mat.TERRACOTTA_WHITE, Mat.TERRACOTTA_BROWN), SOFT = Mat.set(Mat.GRASS, Mat.GRASS_DARK, Mat.GRASS_COLD, Mat.GRASS_LUSH, Mat.PODZOL, Mat.DIRT);
    /** Dry tufts where the ground was drawn dry, and in an autumn wood: the game's own grass is green. Returns how many. */
    static int tufts(Volume v) {
        int n = 0; for (int c = 0; c < v.n2; c++) for (int y = v.sea + 1; y < v.ny; y++) { int i = c * v.ny + y; if (v.v[i] != Mat.WHEAT.id || v.tag[i] != Volume.WILD || v.tag[i - 1] != Volume.AUTO || v.blocks.containsKey(i - 1)) continue; int g = v.v[i - 1] & 255; if (DRY[g] || SOFT[g] && v.grove != null && v.grove[c]) { v.tag[i] = Volume.GROWN; n++; } } return n;
    }
    /** What is joined to a foot on firm ground: wood by faces and edges, as limbs grow, leaves by faces. */
    private static BitSet held(Volume v, int[] low, boolean leaves) {
        int ny = v.ny, nx = v.nx, N = v.v.length; BitSet held = new BitSet(N); Ints go = new Ints(); for (int i = 1; i < N; i++) if (v.tag[i] == Volume.GROWN && WOOD[v.v[i] & 255] && i % ny == low[i / ny] + 1 && firm(v, i - 1)) { held.set(i); go.add(i); }
        for (int k = 0; k < go.n; k++) { int i = go.a[k], y = i % ny, c = i / ny, x = c % nx, z = c / nx; boolean log = WOOD[v.v[i] & 255];
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int h = -1; h <= 1; h++) { int far = Math.abs(a) + Math.abs(b) + Math.abs(h); if (far == 0 || far == 3 || x + a < 0 || z + b < 0 || x + a >= nx || z + b >= v.nz || y + h < 0 || y + h >= ny) continue; int e = ((z + b) * nx + x + a) * ny + y + h; if (v.tag[e] != Volume.GROWN || held.get(e)) continue; if (WOOD[v.v[e] & 255] ? far == 1 || log : leaves && far == 1) { held.set(e); go.add(e); } } }
        return held;
    }
    /** Ground that is there in the game too and carries a tree. */
    private static boolean firm(Volume v, int i) { return v.tag[i] == Volume.AUTO && Mat.KIND[v.v[i]] == 1 && !v.blocks.containsKey(i); }
    private static boolean wood(Volume v, int i) { return v.tag[i] == Volume.WILD && WOOD[v.v[i] & 255]; }
    /** Columns without trunks. noLeaf: without leaves either. */
    private static boolean[] bans(Volume v, boolean[] way, boolean[] lane, boolean[] noLeaf) {
        boolean[] near = new boolean[v.n2]; for (int c = 0; c < v.n2; c++) for (int y = 0; y < v.ny; y++) { int i = c * v.ny + y; if (v.tag[i] == Volume.BUILT || v.tag[i] != Volume.WILD && Mat.of(v.v[i] & 255).use == 'B') { near[c] = true; break; } }
        near = Grid.dilate(near, v.nx, v.nz, 2); if (way != null) { boolean[] w = Grid.dilate(way, v.nx, v.nz, 1); for (int c = 0; c < v.n2; c++) near[c] |= w[c]; }
        for (int c = 0; c < v.n2; c++) if (lane != null && lane[c]) near[c] = noLeaf[c] = true;
        for (Anchor a : v.anchors) switch (a.kind()) { case Anchor.SITE -> { disc(v, near, a.x(), a.z(), a.r() * SITE + 2); disc(v, noLeaf, a.x(), a.z(), a.r() * SITE); } case Anchor.LANDING, Anchor.SPAWN, Anchor.MOORING -> { disc(v, near, a.x(), a.z(), a.r() + 2); disc(v, noLeaf, a.x(), a.z(), a.r()); } case Anchor.CHEST, Anchor.SECRET, Anchor.GUARD, Anchor.HOOK -> disc(v, near, a.x(), a.z(), 3.5); default -> {} }
        return near;
    }
    private static void disc(Volume v, boolean[] m, double x, double z, double r) { int h = (int) Math.ceil(r); for (int i = -h; i <= h; i++) for (int j = -h; j <= h; j++) { int c = v.cell(x + i, z + j); if (hypot(v.X[c] - x, v.Z[c] - z) < r) m[c] = true; } }
    private static boolean blocked(Volume v, int i, boolean[] noLeaf, boolean[] way, int[] low, List<int[]> signs) {
        int y = i % v.ny, c = i / v.ny, x = c % v.nx, z = c / v.nx; if (noLeaf[c] || way != null && way[c] && y < low[c] + 5 || y <= v.sea) return true; for (int[] s : signs) if (Math.abs(s[0] - x) < 6 && Math.abs(s[1] - z) < 6 && Math.abs(s[2] - y) < 4) return true;
        for (int d : new int[]{1, -1, v.ny, -v.ny, v.nx * v.ny, -v.nx * v.ny}) { int e = i + d; if (e >= 0 && e < v.v.length && v.tag[e] == Volume.BUILT) return true; } return false;
    }
}
