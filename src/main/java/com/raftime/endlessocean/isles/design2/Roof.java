package com.raftime.endlessocean.isles.design2;

import java.util.*;

/** Lays a roof over any outline: every cell knows how far it is from the eaves, a profile turns that into a height, and a lining under the slope ties the courses together face to face. */
final class Roof {
    private final House h; private final boolean[][] m; private final int y, over, O; private final String form; private final int[][] k, run; private final char[][] up; private final int W, L; private final boolean cross;
    Roof(House h, boolean[][] m, int y, String form, int over) {
        this.h = h; this.y = y; this.form = form.contains("-") ? form.substring(0, form.indexOf('-')) : form; if (form.equals("flat") || form.equals("cloth") || form.equals("terrace")) over = 0; this.over = over; O = over; W = h.U + 2 * O; L = h.D + 2 * O; this.m = new boolean[L][W]; k = new int[L][W]; run = new int[L][W]; up = new char[L][W];
        cross = form.endsWith("-u"); boolean hip = this.form.equals("hip") || this.form.equals("low"), lean = this.form.equals("lean"), across = !cross && !lean; // "-u" turns the ridge along the front
        for (int d = 0; d < h.D; d++) for (int u = 0; u < h.U; u++) if (m[d][u]) for (int a = -O; a <= O; a++) for (int b = -O; b <= O; b++) if (hip || (across ? a : b) == 0) this.m[d + O + a][u + O + b] = true;
        for (int d = 0; d < L; d++) for (int u = 0; u < W; u++) if (this.m[d][u]) {
            int l = 0, r = 0, f = 0, b = 0; while (on(u - l - 1, d)) l++; while (on(u + r + 1, d)) r++; while (on(u, d - f - 1)) f++; while (on(u, d + b + 1)) b++;
            int side = Math.min(l, r), deep = Math.min(f, b); if (lean) { k[d][u] = f - O; up[d][u] = 'B'; run[d][u] = f + b + 1; continue; }
            boolean s = hip ? side <= deep : !cross; int q = s ? side : deep; k[d][u] = q - O; up[d][u] = s ? l < r ? 'R' : 'L' : f < b ? 'B' : 'F'; run[d][u] = s ? l + r + 1 : f + b + 1;
        }
        // past the gables the last course simply runs on
        if (!hip) for (int o = 0; o < O; o++) { List<int[]> add = new ArrayList<>(); for (int d = 0; d < L; d++) for (int u = 0; u < W; u++) if (!on(u, d)) for (int e = -1; e <= 1; e += 2) { int a = across ? u : u + e, b = across ? d + e : d; if (on(a, b)) { add.add(new int[]{u, d, a, b}); break; } } for (int[] q : add) { this.m[q[1]][q[0]] = true; k[q[1]][q[0]] = k[q[3]][q[2]]; run[q[1]][q[0]] = run[q[3]][q[2]]; up[q[1]][q[0]] = up[q[3]][q[2]]; } }
    }
    private boolean on(int u, int d) { return u >= 0 && d >= 0 && u < W && d < L && m[d][u]; }
    /** Height in half blocks above the top of the walls. */
    private int p(int q, int n) {
        if (q < 0 && O > 1 && !form.equals("low")) return -1; // wide eaves run out level, high enough to walk under
        if (q < 0 && O > 1) return Math.max(q, -1);
        return switch (form) { case "low" -> q; case "steep" -> q < 0 ? 2 * q : 4 * q; case "lean" -> q; case "vault" -> { double a = n / 2., t = 1 - (a - Math.min(q, (n - 1) / 2) - .5) / a, e = Math.sqrt(Math.max(0, 1 - (1 - t) * (1 - t))); yield q < 0 ? 0 : (int) Math.round(2 * Math.min(4.5, a) * e); } case "flat", "cloth", "terrace" -> 0; default -> 2 * q; };
    }
    /** A saddle roof climbs toward both gables, like a boat turned over. */
    private int lift(int u, int d) { if (!form.equals("saddle")) return 0; double n = (cross ? W : L) / 2., a = Math.abs((cross ? u : d) + .5 - n) / n; return (int) (2.6 * a * a + .1); }
    /** A monitor roof carries a glazed lantern along its ridge. True where that stands instead of the slope. */
    private boolean lantern(int lu, int ld, int u, int d, int q, int n) {
        int e = (n - 1) / 2 - 1 - O, a = cross ? lu : ld, len = cross ? h.U : h.D; if (e < 0 || q < e || a < 2 || a > len - 3) return false; int t = y + e + 2; boolean rim = q == e || a == 2 || a == len - 3;
        if (rim) for (int i = y + Math.max(0, e - 1); i < t; i++) h.put(lu, i, ld, "glass"); h.put(lu, t, ld, rim ? h.roofFull() : a % 2 == 0 ? h.roofFull() : "glass"); return true;
    }
    void lay() {
        String S = h.roofName(), F = h.roofFull(); int top = 0;
        for (int d = 0; d < L; d++) for (int u = 0; u < W; u++) if (m[d][u]) {
            int lu = u - O, ld = d - O, q = k[d][u], n = run[d][u]; boolean inside = lu >= 0 && ld >= 0 && lu < h.U && ld < h.D && h.inPlan(lu, ld);
            if (form.equals("flat") || form.equals("terrace")) { flat(lu, ld, u, d); continue; } if (form.equals("cloth")) { h.put(lu, y, ld, h.k.list("cloth")[(lu + 99) / 2 % 2] + "_wool"); continue; }
            int y = this.y + lift(u, d), now = p(q, n), was = p(q - 1, n), rise = now - was, t = y + Math.floorDiv(now, 2); char to = up[d][u]; boolean ridge = n % 2 == 1 && (form.equals("lean") ? false : q + O == n / 2); if (form.equals("monitor") && lantern(lu, ld, u, d, q, n)) continue;
            if (form.equals("vault") && q == 0) { h.put(lu, y, ld, F); for (int i = y + 1; i < t; i++) h.put(lu, i, ld, F); if (t > y) h.put(lu, t, ld, S + "_stairs[facing=@" + to + "]"); continue; }
            for (int i = this.y; i < t - 1 && inside && h.wallAt(lu, ld) && !h.lofty(lu, ld); i++) h.put(lu, i, ld, h.wallName()); // gable ends
            if (rise > 2 && q > 0) lining(lu, y + Math.floorDiv(was, 2), ld, ridge ? F : S + "_stairs[facing=@" + House.turn(to) + ",half=top]", inside);
            if (ridge) { if (rise > 2) for (int i = y + Math.floorDiv(was, 2) + 1; i < t; i++) h.put(lu, i, ld, F); if (rise >= 2) lining(lu, t - 1, ld, F, inside); h.put(lu, t, ld, S + "_slab[type=" + (Math.floorMod(now, 2) == 0 ? "bottom" : "top") + "]"); if (rise == 1 && Math.floorMod(now, 2) == 0) h.add(lu, t - 1, ld, S + "_slab[type=top]"); }
            else if (rise <= 1) { boolean odd = Math.floorMod(now, 2) == 1; h.put(lu, t, ld, S + "_slab[type=" + (inside && h.wallAt(lu, ld) && odd ? "double" : odd ? "top" : "bottom") + "]"); if (!odd && (q > 0 || (form.equals("low") || form.equals("saddle")) && q >= 0)) h.add(lu, t - 1, ld, S + "_slab[type=top]"); }
            else { if (rise > 2) for (int i = y + Math.floorDiv(was, 2) + 1; i < t; i++) h.put(lu, i, ld, F); h.put(lu, t, ld, S + "_stairs[facing=@" + to + "]"); if (q == 0 && form.equals("saddle")) h.add(lu, t - 1, ld, S + "_stairs[facing=@" + House.turn(to) + ",half=top]"); else if (q > 0 || inside) lining(lu, t - 1, ld, S + "_stairs[facing=@" + House.turn(to) + ",half=top]", inside); }
            if (inside && h.wallAt(lu, ld)) { for (int i = this.y; i < t && !h.lofty(lu, ld); i++) if (!h.hard(lu, i, ld)) h.put(lu, i, ld, h.wallName()); if (t - y >= 4 && q + O >= n / 2 - 1 && n % 2 == 1 && ridge) h.window(lu, y + 1, ld); }
            top = Math.max(top, t);
        }
    }
    /** Under the slope, never where a wall already stands. */
    private void lining(int u, int t, int d, String n, boolean inside) { if (t >= y || !inside) h.add(u, t, d, n); }
    private void flat(int lu, int ld, int u, int d) {
        boolean rim = false; for (int e = 0; e < 4; e++) if (!on(u + House.LU[e], d + House.LD[e])) rim = true; h.put(lu, y, ld, h.roofFull());
        if (form.equals("terrace")) { if (rim && !h.tall(lu, ld)) h.add(lu, y + 1, ld, h.k.g("rail")); return; }
        if (rim) h.add(lu, y + 1, ld, (u + d) % 4 == 0 && h.k == Setting.DESERT ? h.roofFull() : h.roofName() + "_slab[type=bottom]");
    }
}
