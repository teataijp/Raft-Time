package com.raftime.endlessocean.isles.build;

import java.util.*;

/**
 * Two things the pictures of the design tool do not tell: rooms where only amethyst shines, which gives no light in the game, and living coral out of the water, which turns grey.
 *   gloom.sh amethyst|coral SEEDS Design ...      never part of the mod
 */
public final class Gloom {
    private static final Map<String, Integer> GLOW = Map.ofEntries(Map.entry("sea_lantern", 15), Map.entry("glowstone", 15), Map.entry("lantern", 15), Map.entry("shroomlight", 15), Map.entry("froglight", 15), Map.entry("torch", 14), Map.entry("campfire", 15), Map.entry("end_rod", 14), Map.entry("soul_lantern", 10), Map.entry("soul_torch", 10), Map.entry("soul_wall_torch", 10), Map.entry("soul_campfire", 10), Map.entry("lava", 15), Map.entry("magma_block", 3), Map.entry("amethyst_cluster", 5), Map.entry("large_amethyst_bud", 4), Map.entry("crying_obsidian", 10), Map.entry("glow_lichen", 7), Map.entry("jack_o_lantern", 15), Map.entry("fire", 15), Map.entry("beacon", 15), Map.entry("conduit", 15), Map.entry("sea_pickle", 6), Map.entry("light", 15));
    private static String name(String s) { int a = s.indexOf(':') + 1, b = s.indexOf('['); return s.substring(a, b < 0 ? s.length() : b); }
    private static int glow(String s) {
        String n = name(s); if (s.contains("lit=false") || s.contains("berries=false")) return 0; if (n.endsWith("candle")) return s.contains("lit=true") ? 3 : 0; if (n.startsWith("cave_vines")) return s.contains("berries=true") ? 14 : 0; if (n.contains("copper_bulb") || n.equals("redstone_lamp") || n.endsWith("furnace") || n.equals("smoker")) return s.contains("lit=true") ? 13 : 0;
        Integer g = GLOW.get(n); return g != null ? g : n.endsWith("froglight") ? 15 : n.equals("wall_torch") ? 14 : 0;
    }
    private static final String[] THIN = {"slab", "stairs", "door", "fence", "pane", "glass", "carpet", "sign", "ladder", "chain", "bars", "rail", "button", "banner", "pot", "candle", "leaves", "cluster", "bud", "lever", "rod", "wall", "bed", "chest", "lectern", "vine", "coral_fan", "web", "roots", "lantern", "torch", "dripstone"};
    private static boolean opaque(Volume v, int i) { String s = v.blocks.get(i); Mat m = Mat.of(v.v[i] & 255); if (v.v[i] == 0) return false; if (s != null) { String n = name(s); if (n.equals("water") || n.equals("air")) return false; for (String t : THIN) if (n.contains(t)) return n.equals("sea_lantern"); return m.kind == 1 || m.kind == 3; } return (m.kind == 1 || m.kind == 3) && m != Mat.LANTERN && m != Mat.TORCH && m != Mat.SOUL_FIRE && m != Mat.LAVA && m != Mat.GLASS_BLUE; }
    private static String at(Volume v, int i) { String s = v.blocks.get(i); if (s != null) return s; Mat m = Mat.of(v.v[i] & 255); return v.looks.getOrDefault(m, m.block); }
    private static byte[] flood(Volume v, byte[] l, BitSet solid) {
        int row = v.nx * v.ny, ny = v.ny; int[] step = {1, -1, ny, -ny, row, -row};
        for (int k = 15; k > 1; k--) for (int i = 0; i < l.length; i++) { if (l[i] != k) continue; int y = i % ny, c = i / ny, x = c % v.nx, z = c / v.nx;
            for (int d = 0; d < 6; d++) { if (d == 0 && y == ny - 1 || d == 1 && y == 0 || d == 2 && x == v.nx - 1 || d == 3 && x == 0 || d == 4 && z == v.nz - 1 || d == 5 && z == 0) continue; int e = i + step[d]; if (l[e] < k - 1 && !solid.get(e)) l[e] = (byte) (k - 1); } }
        return l;
    }
    private static void groups(Volume v, BitSet hit, int least, int reach, String what) {
        BitSet done = new BitSet(); for (int i = hit.nextSetBit(0); i >= 0; i = hit.nextSetBit(i + 1)) {
            if (done.get(i)) continue; ArrayDeque<Integer> q = new ArrayDeque<>(List.of(i)); done.set(i); int n = 0, y0 = 999, y1 = -999; double sx = 0, sz = 0; while (!q.isEmpty()) { int k = q.poll(), y = k % v.ny, c = k / v.ny, x = c % v.nx, z = c / v.nx; n++; sx += v.X[c]; sz += v.Z[c]; y0 = Math.min(y0, y); y1 = Math.max(y1, y); for (int a = -reach; a <= reach; a++) for (int b = -reach; b <= reach; b++) for (int h = -reach; h <= reach; h++) { if (x + a < 0 || x + a >= v.nx || z + b < 0 || z + b >= v.nz || y + h < 0 || y + h >= v.ny) continue; int e = ((z + b) * v.nx + x + a) * v.ny + y + h; if (hit.get(e) && !done.get(e)) { done.set(e); q.add(e); } } }
            if (n >= least) System.out.printf("  %s: %d around %.0f %d..%d %.0f%n", what, n, sx / n, y0 - v.sea, y1 - v.sea, sz / n);
        }
    }
    public static void main(String[] a) throws Exception {
        for (int k = 2; k < a.length; k++) for (int seed = 1; seed <= Integer.parseInt(a[1]); seed++) {
            Volume v; try { v = Audit.design(a[k]).build(seed); } catch (Throwable t) { System.out.println(a[k] + " " + seed + ": " + t); continue; } int N = v.v.length, ny = v.ny; System.out.println(a[k] + " seed " + seed + " (" + v.pal + ")"); BitSet hit = new BitSet(N);
            if (a[0].equals("coral")) { int row = v.nx * ny; for (int i = 0; i < N; i++) { if (v.v[i] == 0) continue; String s = at(v, i), n = name(s); if (!n.contains("coral") || n.startsWith("dead") || s.contains("waterlogged=true")) continue; int y = i % ny, c = i / ny, x = c % v.nx, z = c / v.nx; boolean wet = false; for (int d = 0; d < 6; d++) { if (d == 0 && y == ny - 1 || d == 1 && y == 0 || d == 2 && x == v.nx - 1 || d == 3 && x == 0 || d == 4 && z == v.nz - 1 || d == 5 && z == 0) continue; int e = i + new int[]{1, -1, ny, -ny, row, -row}[d]; if (v.v[e] == 0) { wet |= e % ny < v.sea && v.tag[e] == Volume.WILD; continue; } String w = at(v, e); wet |= name(w).equals("water") || w.contains("waterlogged=true") || name(w).startsWith("kelp") || name(w).contains("seagrass"); }
                // under others of its kind it is not seen
                boolean seen = false; for (int d = 0; d < 6; d++) { if (d == 0 && y == ny - 1 || d == 1 && y == 0 || d == 2 && x == v.nx - 1 || d == 3 && x == 0 || d == 4 && z == v.nz - 1 || d == 5 && z == 0) continue; seen |= !opaque(v, i + new int[]{1, -1, ny, -ny, row, -row}[d]); } if (!wet && seen) hit.set(i); } groups(v, hit, 3, 3, "coral that turns grey"); continue; }
            BitSet solid = new BitSet(N); for (int i = 0; i < N; i++) if (opaque(v, i)) solid.set(i); byte[] sky = new byte[N], lamp = new byte[N], gem = new byte[N]; for (int c = 0; c < v.n2; c++) for (int y = ny - 1; y >= 0 && !solid.get(c * ny + y); y--) sky[c * ny + y] = 15; for (int i = 0; i < N; i++) if (v.v[i] != 0) { String s = at(v, i); lamp[i] = (byte) glow(s); if (name(s).endsWith("amethyst_block") || name(s).equals("budding_amethyst")) gem[i] = 13; }
            flood(v, sky, solid); flood(v, lamp, solid); flood(v, gem, solid); for (int c = 0; c < v.n2; c++) for (int y = 1; y < ny - 2; y++) { int i = c * ny + y; if (gem[i] > 6 && sky[i] < 4 && lamp[i] < 4 && !solid.get(i) && !solid.get(i + 1) && solid.get(i - 1) && (v.v[i] == 0 || v.blocks.containsKey(i)) && (y >= v.sea || v.tag[i] == Volume.BUILT || true) && !name(v.v[i] == 0 ? "air" : at(v, i)).equals("water") && sky[i] < 4 && lamp[i] < 4 && gem[i] > 6 && !(v.v[i] == 0 && y < v.sea && v.tag[i] == Volume.WILD)) hit.set(i); } groups(v, hit, 10, 2, "dark but for amethyst");
        }
    }
}
