package com.raftime.endlessocean.isles.build;

import java.util.*;

/** Amethyst shines in the design tool but not in the game: a room with nothing else in it is dark. There a block of the crystal wall itself becomes a violet froglight, so nothing hangs and nothing stands in the way. */
public final class Glow {
    private Glow() {}
    /** Darker than this and a room counts as dark; how far crystal is looked for from a place to stand. */ private static final int DIM = 4, NEAR = 7;
    private static final String[] THIN = {"slab", "stairs", "door", "fence", "pane", "glass", "carpet", "sign", "ladder", "chain", "bars", "rail", "button", "banner", "pot", "candle", "leaves", "cluster", "bud", "lever", "rod", "wall", "bed", "chest", "lectern", "vine", "coral_fan", "web", "roots", "lantern", "torch", "dripstone"};

    private static boolean opaque(Volume v, int i) {
        Mat m = Mat.of(v.v[i] & 255); if (m.kind != 1 && m.kind != 3) return false; String s = v.blocks.get(i); if (s == null) return m != Mat.LANTERN && m != Mat.TORCH && m != Mat.SOUL_FIRE && m != Mat.LAVA && m != Mat.GLASS_BLUE;
        if (s.contains("sea_lantern")) return true; for (String t : THIN) if (s.contains(t)) return false; return true;
    }
    private static int glow(Volume v, int i) {
        if (v.v[i] == 0) return 0; Mat m = Mat.of(v.v[i] & 255); String s = v.blocks.get(i); if (s != null && (s.contains("lit=false") || s.contains("candle"))) return 0; if (s != null && s.contains("amethyst_cluster")) return 5;
        return !Lamps.lit(m, s) ? 0 : m == Mat.SOUL_FIRE || s != null && s.contains("soul_") ? 10 : 14;
    }
    /** Lights the dark rooms beside crystal; the last step of a design. Returns how many lamps it took. */
    public static int gems(Volume v) {
        int ny = v.ny, row = v.nx * ny, made = 0; int[] step = {ny, -ny, row, -row, 1, -1}, top = new int[v.n2], q = new int[1 << 14]; BitSet seen = new BitSet(v.v.length); byte[] far = new byte[q.length];
        for (int c = 0; c < v.n2; c++) { int y = ny - 1; while (y > 0 && !opaque(v, c * ny + y)) y--; top[c] = y; }
        for (int c = 0; c < v.n2; c++) { int x = c % v.nx, z = c / v.nx; if (x < 16 || z < 16 || x >= v.nx - 16 || z >= v.nz - 16) continue;
            for (int y = 1; y < Math.min(top[c], ny - 17); y++) {
                int i = c * ny + y; if (v.v[i] != 0 || v.v[i + 1] != 0 || !opaque(v, i - 1) || y < v.sea && v.tag[i] == Volume.WILD) continue;
                boolean lit = false; int a = 0, b = 0, crystal = 0, room = 0, best = -1, score = 0; q[b] = i; far[b++] = 0; seen.set(i);
                while (a < b && !lit) {
                    int k = q[a], d = far[a++]; if (k % ny > top[k / ny] && 15 - d >= DIM || glow(v, k) - d >= DIM) { lit = true; break; } if (d < 6 && v.v[k] == 0 && v.v[k + 1] == 0 && opaque(v, k - 1)) room++;
                    for (int s = 0; s < 6; s++) { int e = k + step[s]; if (e < 0 || e >= v.v.length || e % ny == 0 || e % ny == ny - 1 || seen.get(e)) continue;
                        if (opaque(v, e)) { if (glow(v, e) - d - 1 >= DIM) { lit = true; break; }
                            if (d < NEAR && v.v[e] == Mat.AMETHYST.id && v.blocks.getOrDefault(e, "minecraft:amethyst_block").equals("minecraft:amethyst_block")) { crystal++; int hold = 0; for (int t : step) if (e + t >= 0 && e + t < v.v.length && opaque(v, e + t)) hold++; int up = e % ny - y, w = hold < 3 || s == 4 ? 0 : (s < 4 ? 20 : 5) - d - Math.abs(up - 1) * 2 + hold; if (w > score) { score = w; best = e; } }
                            continue; }
                        if (d + 1 > 15 - DIM || b == q.length) continue; seen.set(e); q[b] = e; far[b++] = (byte) (d + 1); }
                }
                for (int k = 0; k < b; k++) seen.clear(q[k]); if (lit || crystal == 0 || room < 8 /* a crevice */ || best < 0) continue; if (System.getProperty("glow.say") != null) System.out.println("  lamp at " + Math.round(v.X[best / ny]) + " " + (best % ny - v.sea) + " " + Math.round(v.Z[best / ny])); v.block(best / ny, best % ny, "minecraft:pearlescent_froglight", Mat.GLOWSTONE); made++;
            } }
        return made;
    }
}
