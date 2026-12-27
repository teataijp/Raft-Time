package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;

/**
 * Where a player can get to inside a trial island. Stricter and wider than Check: it climbs ladders, dives through water, and jumps gaps of up to `gap` blocks
 * on the level (one less upward), but never stands on or passes through lava.
 */
final class TrialRoute {
    private TrialRoute() {}
    private static final int[][] D = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /** 0 open air, 1 solid, 2 water, 3 ladder, 4 lava. */
    static byte[] look(TrialKit I) {
        byte[] t = new byte[256]; for (Mat m : Mat.values()) t[m.ordinal()] = (byte) (m == Mat.LAVA ? 4 : m.kind == 1 || m.kind == 3 ? 1 : m.kind == 2 ? 2 : 0); byte[] k = new byte[I.v.length]; for (int i = 0; i < k.length; i++) { k[i] = t[I.v[i] & 255]; if (k[i] == 1 && I.tag[i] == Volume.WILD) k[i] = 0; }
        for (var e : I.blocks.entrySet()) { String s = e.getValue(); if (s.contains("ladder")) k[e.getKey()] = 3; else if (s.contains("sign") || s.contains("_door") || s.contains("bell") || s.contains("trapdoor")) k[e.getKey()] = 0; } return k;
    }
    /** Every feet position reachable from (x, y, z) or within 3 blocks of it. drop: the deepest fall onto land that is allowed; falls into water are free. */
    static BitSet from(TrialKit I, byte[] k, double x, int y, double z, int gap, int drop) {
        int ny = I.ny, nx = I.nx, nz = I.nz; BitSet seen = new BitSet(k.length); int[] q = new int[1 << 16]; int a = 0, b = 0;
        for (int c = 0; c < I.n2; c++) if (Math.hypot(I.X[c] - x, I.Z[c] - z) < 3) for (int e = y + I.sea - 3; e <= y + I.sea + 3; e++) if (e > 0 && e < ny - 2 && fits(k, c * ny + e) && held(k, c * ny + e)) { seen.set(c * ny + e); q[b++] = c * ny + e; }
        int[] out = new int[1200];
        while (a < b) {
            int i = q[a++], c = i / ny, Y = i % ny, cx = c % nx, cz = c / nx, n = 0; boolean wet = k[i] == 2 || k[i] == 3, floor = k[i - 1] == 1, edge = false;
            if (Y + 2 < ny && (wet || k[i + 1] == 3) && free(k[i + 2])) out[n++] = i + 1; if (Y > 1 && fits(k, i - 1)) out[n++] = i - 1;
            for (int[] d : D) {
                int X = cx + d[0], Z = cz + d[1]; if (X < 0 || Z < 0 || X >= nx || Z >= nz) continue; int j = (Z * nx + X) * ny + Y;
                if (fits(k, j)) { if (held(k, j)) out[n++] = j; else { edge = true; int e = j; while (e % ny > 1 && !held(k, e) && fits(k, e - 1)) e--; if (held(k, e) && (k[e] == 2 || k[e - 1] == 2 || j - e <= drop)) out[n++] = e; } }
                else if (Y + 2 < ny && fits(k, j + 1) && free(k[i + 2]) && (floor || wet) && held(k, j + 1)) out[n++] = j + 1;
            }
            if (gap > 0 && floor && edge && free(k[i + 2])) {
                int R = gap + 2; for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) < 2 || cx + dx < 0 || cz + dz < 0 || cx + dx >= nx || cz + dz >= nz) continue; double g = Math.hypot(Math.max(Math.abs(dx) - 1, 0), Math.max(Math.abs(dz) - 1, 0)); if (g > gap + 1) continue; int j = ((cz + dz) * nx + cx + dx) * ny + Y;
                    for (int dy = 1; dy >= -3; dy--) { if (g > (dy > 0 ? gap - 1 : dy == 0 ? gap : gap + .5)) continue; int e = j + dy; if (seen.get(e) || !fits(k, e) || k[e - 1] != 1 || !clear(k, i, c, dx, dz, dy, nx, ny)) continue; if (n < out.length) out[n++] = e; break; } }
            }
            for (int t = 0; t < n; t++) { int e = out[t]; if (e < 1 || seen.get(e)) continue; seen.set(e); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = e; }
        }
        return seen;
    }
    private static boolean free(byte b) { return b == 0 || b == 2 || b == 3; }
    private static boolean fits(byte[] k, int i) { return free(k[i]) && free(k[i + 1]); }
    private static boolean held(byte[] k, int i) { return k[i] == 2 || k[i] == 3 || k[i - 1] == 1 || k[i - 1] == 2; }
    private static boolean clear(byte[] k, int i, int c, int dx, int dz, int dy, int nx, int ny) {
        int n = Math.max(Math.abs(dx), Math.abs(dz)) * 2; for (int t = 1; t < n; t++) { int e = (c + (int) Math.rint(dz * t / (double) n) * nx + (int) Math.rint(dx * t / (double) n)) * ny + i % ny + (t > n * .7 ? Math.max(dy, 0) : 0); for (int y = 0; y < 3; y++) if (!free(k[e + y]) && !(y == 0 && t > n * .7)) return false; } return true;
    }
    static boolean hits(TrialKit I, BitSet s, double x, double y, double z, double r) { int t = (int) Math.floor(y) + I.sea; for (int c = 0; c < I.n2; c++) if (Math.hypot(I.X[c] - x, I.Z[c] - z) <= r) for (int e = Math.max(1, t - 2); e <= Math.min(I.ny - 2, t + 2); e++) if (s.get(c * I.ny + e)) return true; return false; }
}
