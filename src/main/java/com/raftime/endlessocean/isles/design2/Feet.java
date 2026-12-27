package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;

/** Where a villager can walk, by the rules of the game's own pathfinding: doors open, fences, flower pots and scaffolding do not, one block up needs headroom where the step begins, at most three down. */
final class Feet {
    private static final String[] THIN = {"carpet", "trapdoor", "ladder", "cobweb", "cluster", "_bud", "fern", "dead_bush", "wheat", "carrots", "potatoes", "beetroots", "allium", "orchid", "bluet", "banner", "torch", "_stem"};
    private final Masonry w; private final Volume I; private static final int R = 100; /** Steps from the start within R blocks of it, -1 = no way. */ private final short[] far; private final int x0, z0, ny, base; private final byte[] kind;
    /** From everywhere a villager can stand beside or on this block. */
    Feet(Masonry w, int c, int y) { this(w, c, y, false); }
    private final boolean even;
    /** even = only ways that can be walked in both directions. */
    Feet(Masonry w, int c, int y, boolean even) {
        this.even = even;
        this.w = w; I = w.I; x0 = c % I.nx - R; z0 = c / I.nx - R; base = Math.max(1, y + I.sea - 48); ny = Math.min(I.ny, y + I.sea + 48) - base; far = new short[(2 * R + 1) * (2 * R + 1) * ny]; kind = new byte[far.length]; Arrays.fill(far, (short) -1); ArrayDeque<int[]> q = new ArrayDeque<>(); for (int d = 0; d < 5; d++) for (int v = d < 4 ? 0 : 1; v <= 1; v++) { int e = d < 4 ? w.by(c, d) : c; if (e >= 0 && stand(e, y + v)) { far[at(e, y + v)] = 0; q.add(new int[]{e, y + v}); } }
        run(q);
    }
    /** Everything that can be got to from here as well, though perhaps with no way back. */
    void also(int c, int y) { int k = at(c, y); if (k < 0 || far[k] >= 0 || !stand(c, y)) return; far[k] = 9000; ArrayDeque<int[]> q = new ArrayDeque<>(); q.add(new int[]{c, y}); run(q); }
    /** Spreads from the given places. Reads the drawing through indices of the window; only next to its floor and lid through the slower questions below, which mind the edge. */
    private void run(ArrayDeque<int[]> first) {
        final int W = 2 * R + 1, nx = I.nx, nz = I.nz; final byte[] tops = new byte[far.length]; int[] q = new int[1 << 12]; int i = 0, n = 0; for (int[] p : first) { if (n == q.length) q = Arrays.copyOf(q, n * 2); q[n++] = at(p[0], p[1]); }
        while (i < n) {
            int k = q[i++], u = k % ny, col = k / ny, x = col % W, z = col / W, a = (z + z0) * nx + x + x0, b = u + base - I.sea; if (n + 4 > q.length) q = Arrays.copyOf(q, q.length * 2);
            if (u < 5 || u > ny - 6) { for (int d = 0; d < 4; d++) { int m = edge(a, b, d); if (m >= 0) { far[m] = (short) (far[k] + 1); q[n++] = m; } } continue; }
            double f = b - 1 + top(tops, k - 1, a, b - 1);
            for (int d = 0; d < 4; d++) {
                int dx = Masonry.DX[d], dz = Masonry.DZ[d], x1 = x + dx, z1 = z + dz; if (x1 < 0 || z1 < 0 || x1 >= W || z1 >= W || x1 + x0 < 0 || z1 + z0 < 0 || x1 + x0 >= nx || z1 + z0 >= nz) continue; int e = a + dx + dz * nx, m = k + (dx + dz * W) * ny;
                for (int v = 1; v >= (even ? -1 : -3); v--) {
                    int g = b + v, o = m + v; if (v == 1 && type(k + 2, a, b + 2) != 0 || type(o, e, g) != 0 || type(o + 1, e, g + 1) != 0 || type(o - 1, e, g - 1) != 1 || even && v == -1 && type(o + 2, e, g + 2) != 0) continue;
                    double t = g - 1 + top(tops, o - 1, e, g - 1); if (t - f > 1.125 || even && v == -1 && f - t > 1.125) continue; boolean ok = true; for (int h = g + 2; h < b + 2 && ok; h++) ok = type(m + h - b, e, h) == 0; if (!ok) continue;
                    if (far[o] < 0) { far[o] = (short) (far[k] + 1); q[n++] = o; } break; } }
        }
    }
    /** One step from (a, b) toward side d near the edge of the window: the index of a new place, or -1. */
    private int edge(int a, int b, int d) {
        int e = w.by(a, d); if (e < 0) return -1; double f = b - 1 + top(a, b - 1);
        for (int v = 1; v >= (even ? -1 : -3); v--) { int g = b + v; if (v == 1 && !clear(a, b + 2) || even && v == -1 && (!w.in(e, g) || !clear(e, g + 2) || f - (g - 1 + top(e, g - 1)) > 1.125) || !w.in(e, g) || !stand(e, g) || g - 1 + top(e, g - 1) - f > 1.125) continue; boolean ok = true; for (int h = g + 2; h < b + 2 && ok; h++) ok = clear(e, h); if (!ok) continue; int n = at(e, g); return n >= 0 && far[n] < 0 ? n : -1; } return -1;
    }
    private int type(int k, int c, int y) { int t = kind[k]; if (t == 0) kind[k] = (byte) (t = 1 + look(c, y)); return t - 1; }
    private static final double[] TOP = {0, 0, 1.5, .5, .5625, 1};
    /** Height of what one stands on, kept for the length of one search. */
    private double top(byte[] tops, int k, int c, int y) { int t = tops[k]; if (t == 0) { double h = top(c, y); t = 1; while (TOP[t] != h) t++; tops[k] = (byte) t; } return TOP[t]; }
    private int at(int c, int y) { int x = c % I.nx - x0, z = c / I.nx - z0, v = y + I.sea - base; return x < 0 || z < 0 || x > 2 * R || z > 2 * R || v < 0 || v >= ny ? -1 : (z * (2 * R + 1) + x) * ny + v; }
    /** The way from a place to where this began, every sixth step of it, as {column, level}. */
    List<int[]> way(int c, int y) {
        List<int[]> o = new ArrayList<>(); int[] p = null; int n = 99999; for (int d = 0; d < 5; d++) { int e = d < 4 ? w.by(c, d) : c, v = d < 4 ? 0 : 1, k = e < 0 ? -1 : at(e, y + v); if (k >= 0 && far[k] >= 0 && far[k] < n) { n = far[k]; p = new int[]{e, y + v}; } }
        boolean due = false; for (int i = 0; p != null; i++) { due |= i % 6 == 0; if (n == 0 || due && !w.at(p[0], p[1]).contains("_door[")) { o.add(p); due = false; } /* never a doorway: the game takes a shut door for a wall and looks for a way onto its top */ if (n == 0) break; int[] q = null; for (int d = 0; d < 4 && q == null; d++) { int e = w.by(p[0], d); for (int v = -1; v <= 1 && e >= 0; v++) { int k = at(e, p[1] + v); if (k >= 0 && far[k] == n - 1) { q = new int[]{e, p[1] + v}; break; } } } p = q; n--; } return o;
    }
    int far(int c, int y) { int k = at(c, y); return k < 0 ? -1 : far[k]; }
    boolean reached(int c, int y) { int k = at(c, y); return k >= 0 && far[k] >= 0; }
    /** Steps to a place beside a block, or onto it; -1 = cannot be reached. */
    int to(int c, int y) { int n = -1; for (int d = 0; d < 5; d++) for (int v = d < 4 ? 0 : 1; v <= 1; v++) { int e = d < 4 ? w.by(c, d) : c; if (e < 0 || d < 4 && v == 1 || at(e, y + v) < 0) continue; int f = far[at(e, y + v)]; if (f >= 0 && (n < 0 || f < n)) n = f; } return n; }
    /** 0 free, 1 shut, 2 as high as a fence. */
    private int type(int c, int y) { int k = at(c, y); if (k < 0) return 1; if (kind[k] == 0) kind[k] = (byte) (1 + look(c, y)); return kind[k] - 1; }
    private int look(int c, int y) { Mat m = w.mat(c, y); if (m == Mat.AIR || m == Mat.WATER) return 0; String x = I.blocks.get(c * I.ny + y + I.sea); if (x == null) return m.kind == 4 ? 0 : 1; String n = Masonry.id(w.at(c, y)); if (n.endsWith("_fence") || n.endsWith("_wall") || n.endsWith("_fence_gate")) return 2; if (n.endsWith("_door")) return 0; for (String s : THIN) if (n.contains(s)) return 0; return 1; }
    private boolean clear(int c, int y) { return type(c, y) == 0; }
    private double top(int c, int y) { int t = type(c, y); if (t != 1) return t == 0 ? 0 : 1.5; String s = w.at(c, y); return s.endsWith("_slab[type=bottom]") ? .5 : s.contains("_bed[") ? .5625 : 1; }
    private boolean stand(int c, int y) { return clear(c, y) && clear(c, y + 1) && type(c, y - 1) == 1; }

    /** The one place a step from (c, y) toward side d leads to, as {column, level}, or null. */
    private int[] step(int c, int y, int d) { int e = w.by(c, d); if (e < 0) return null; double f = y - 1 + top(c, y - 1); for (int v = 1; v >= -3; v--) { int g = y + v; if (v == 1 && !clear(c, y + 2) || !w.in(e, g) || !stand(e, g) || g - 1 + top(e, g - 1) - f > 1.125) continue; for (int h = g + 2; h < y + 2; h++) if (!clear(e, h)) return null; return new int[]{e, g}; } return null; }
    /** Where somebody can get to and never back from: holes behind houses, ledges under a drop. As {column, level}. */
    List<int[]> traps() {
        boolean[] back = new boolean[far.length]; ArrayDeque<int[]> q = new ArrayDeque<>(); List<int[]> all = new ArrayList<>(); int n = 2 * R + 1; for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) { int X = x + x0, Z = z + z0; if (X < 0 || Z < 0 || X >= I.nx || Z >= I.nz) continue; for (int v = 0; v < ny; v++) { int k = (z * n + x) * ny + v; if (far[k] < 0) continue; int[] p = {Z * I.nx + X, v + base - I.sea}; if (far[k] == 0) { back[k] = true; q.add(p); } else all.add(p); } }
        while (!q.isEmpty()) { int[] p = q.poll(); for (int d = 0; d < 4; d++) { int e = w.by(p[0], d); if (e < 0) continue; for (int v = -1; v <= 3; v++) { int k = at(e, p[1] + v); if (k < 0 || far[k] < 0 || back[k]) continue; int[] t = step(e, p[1] + v, d + 2 & 3); if (t != null && t[0] == p[0] && t[1] == p[1]) { back[k] = true; q.add(new int[]{e, p[1] + v}); } } } }
        all.removeIf(p -> back[at(p[0], p[1])]); return all;
    }
}
