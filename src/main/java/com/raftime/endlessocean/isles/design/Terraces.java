package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.MediumKit.*;

/** Terraces: a bowl of stepped paddies round a stream that springs from a cave in the tallest of several mesas. Port of medium.py terraces. */
public final class Terraces implements Blueprint {
    private record P(String n, Mat g, String[] t, double dens, Object[] rock, double temp, double humid) {}
    private static final P[] PAL = {
        new P("jade paddies", GRASS_LUSH, new String[]{"jungle", "oak", "palm"}, .03, new Object[]{STONE, 3, CALCITE, 1, ANDESITE, 3, TUFF, 2, CALCITE, 2, STONE, 4}, .36, .2),
        new P("painted badlands", RED_SAND, new String[]{"acacia", "dead", "acacia"}, .006, new Object[]{TERRACOTTA_ORANGE, 4, TERRACOTTA, 2, TERRACOTTA_WHITE, 1, TERRACOTTA_YELLOW, 2, TERRACOTTA, 3, TERRACOTTA_BROWN, 1, TERRACOTTA_ORANGE, 3, TERRACOTTA_WHITE, 2}, .78, -.6),
        new P("harvest gold", GRASS_DRY, new String[]{"autumn", "gold", "gold"}, .022, new Object[]{SANDSTONE, 4, TERRACOTTA_YELLOW, 2, SANDSTONE, 2, DRIPSTONE, 2, TERRACOTTA_WHITE, 2}, .2, -.22),
        new P("blossom", GRASS_CHERRY, new String[]{"cherry", "cherry", "birch"}, .028, new Object[]{CALCITE, 3, ANDESITE, 2, STONE, 3, TERRACOTTA_WHITE, 2, ANDESITE, 1}, 0, -.1)};
    private static final double[] SIZE = {25, 19, 15, 12}, RISE = {35, 24, 19, 12};
    private record Mesa(double R, double x, double z, double g, double top) {}

    @Override public Volume build(long seed) {
        final int n = 280; MediumKit I = new MediumKit(n, 136, seed, 22); Rng r = I.r; P p = PAL[mod((int) seed - 1, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; boolean dry = p.g == RED_SAND; int S = I.sea;
        double a = r.uniform(0, TAU), Cr = r.uniform(112, 120), Ht = r.uniform(44, 54); int step = dry ? 7 : r.choice(3, 4); double[] u = I.along(a), w = I.across(a), wx = I.warp(34, 9, 1), wz = I.warpZ(34, 9, 1), rr = I.field((x, z, c) -> hypot(wx[c], wz[c])), th = I.field((x, z, c) -> Math.atan2(wz[c], wx[c]));
        double[] q = I.field((x, z, c) -> { double e = adiff(th[c], a) / .42; return rr[c] / (Cr * (1 + .22 * I.ang(th[c], 1.3, 2) - .24 * Math.exp(-e * e))); }); double bend = r.uniform(8, 16) * r.choice(-1, 1); double[] wc = I.field((x, z, c) -> bend * Math.sin(u[c] / 42 + .6)), bowl = I.field((x, z, c) -> { double e = (w[c] - wc[c]) / (15 + .32 * clip(u[c] + 45, 0, 200)); return Math.exp(-e * e) * sm(-58, -10, u[c]); });
        double[] h = I.field((x, z, c) -> {
            double F = Ht * Math.pow(clip(1 - q[c], 0, 1), .80) + 4 * fbm(x / 30, z / 30, seed + 3); F -= (F - 1) * .80 * bowl[c]; F = q[c] < 1 ? Math.max(F, 1) : 0; if (q[c] < .955 + .03 * fbm(x / 9, z / 9, 2) && adiff(th[c], a) > .38) F = Math.max(F, step + .2);
            double big = Math.floor(F / step), fr = F / step - big, v = big * step + step * (dry ? .22 : .0) * sm(.55, 1, fr) + 2; if (!(q[c] < 1)) v = 2 - 23 * sm(1, 1.30, q[c]); return q[c] < 1 && big < 1 ? 1 + 2 * sm(1, .93, q[c]) : v; });
        I.coast(h, 1, wor(a, Cr * .76, 0)); // caprock mesas behind the bowl
        List<Mesa> M = new ArrayList<>(); int nm = r.integers(3, 5); int[] order = r.permutation(nm);
        for (int j = 0; j < nm; j++) {
            double t = a + Math.PI + (j - (nm - 1) / 2.) * r.uniform(.85, 1.05), d = Cr * r.uniform(.36, .52), mx = Math.cos(t) * d, mz = Math.sin(t) * d, R = SIZE[order[j]] * r.uniform(.92, 1.1), g = I.samp(h, mx, mz), top = g + RISE[order[j]] * r.uniform(.9, 1.1), oval = r.uniform(.8, 1.2); int jj = j; M.add(new Mesa(R, mx, mz, g, top));
            I.edit(h, (v, x, z, c) -> { double dq = hypot(x - mx, (z - mz) * oval); if (dq > R * 1.3 + 20) return v; double mt = Math.atan2(z - mz, x - mx), dd = dq - R * (1 + .26 * I.ang(mt + jj, 1.6, 20 + jj, 2)) + 5 * (1 - sm(0, .16, Math.abs(I.ang(mt, 5, 30 + jj, 2)))); return dd < 14 ? Math.max(v, dd < 0 ? top + 1.2 * fbm(x / 9, z / 9, jj) : dd < 2.2 ? top - (top - g) * .42 : g + (top - g) * .40 * clip(1 - (dd - 2.2) / 11, 0, 1)) : v; });
            int nh = r.integers(1, 4); for (int e = 0; e < nh; e++) { double t2 = r.uniform(0, TAU), px = mx + Math.cos(t2) * (R + 9), pz = mz + Math.sin(t2) * (R + 9), rad = r.uniform(2.2, 3.6), y = g + (top - g) * r.uniform(.45, .8); I.edit(h, (v, x, z, c) -> hypot(x - px, z - pz) < rad && q[c] < .9 ? Math.max(v, y) : v); }
        }
        M.sort(Comparator.comparingDouble((Mesa b) -> -b.R)); Mesa B = M.get(0); double R = B.R, g0 = B.g, mx = B.x, mz = B.z, top = B.top, mt = Math.atan2(-mz, -mx);
        // building shelf on the shoulder of the bowl
        int s = r.choice(-1, 1); double[] sh = wor(a, Cr * .18, s * Cr * .52), fq = I.field((x, z, c) -> hypot(x - sh[0] + 3 * fbm(x / 12, z / 12, 3), z - sh[1])); double fh = Math.rint(part(h, fq, 19, 30) / step) * step + 2;
        I.edit(h, (v, x, z, c) -> { double fe = fq[c] + 7 * I.ang(Math.atan2(z - sh[1], x - sh[0]), 2.1, 77, 2) + 2.5 * fbm(x / 6, z / 6, 9); return fe < 20 ? v > fh ? Math.max(fh, v - Math.floor(clip(20 - fe, 0, 9) / 1.5) * 3) : fh : v; });
        // stream out of a spring cave in the tallest mesa, down the bowl
        double[] src = {mx + Math.cos(mt) * (R + 4), mz + Math.sin(mt) * (R + 4)}, us = linspace(src[0] * Math.cos(a) + src[1] * Math.sin(a) + 22, Cr * 1.02, 8); double[][] pts = new double[9][]; pts[0] = src; for (int i = 0; i < 8; i++) pts[i + 1] = wor(a, us[i], bend * Math.sin(us[i] / 42 + .6)); Chan ch = I.river(h, pts, 3.2, 7, 2, 0);
        // rock stair: bay, shelf, mesa foot, once round the mesa to the top
        double[] b0 = wor(a, Cr * .74, bend * Math.sin(Cr * .74 / 42 + .6) + s * 15), pe = wor(a, -Cr * .12, s * Cr * .42); double t0 = mt + Math.copySign(.95, turn(Math.atan2(pe[1] - mz, pe[0] - mx) - mt)); double[][] P1 = {b0, wor(a, Cr * .42, s * Cr * .33), sh, pe, {mx + Math.cos(t0) * (R + 13), mz + Math.sin(t0) * (R + 13)}}; boolean[] t1 = I.trail(h, P1, 3.6, 1.5, null, 2);
        int ss = turn(t0 - mt) > 0 ? -1 : 1; double arc = 4.3; double[][] P2 = new double[15][]; double[] ww = linspace(0, 1, 14), hs = new double[15]; for (int i = 0; i < 14; i++) { double t = t0 - ss * ww[i] * arc, d = R + 13 - 11 * Math.pow(ww[i], .7); P2[i] = new double[]{mx + Math.cos(t) * d, mz + Math.sin(t) * d}; } P2[14] = new double[]{mx, mz};
        double e0 = I.samp(h, P2[0]); for (int i = 0; i < 14; i++) hs[i] = e0 + (top - e0) * ww[i]; hs[14] = top; double[][] w1 = I.way; boolean[] t2 = I.trail(h, P2, 2.6, 1.2, hs, 0), tr = I.mask((x, z, c) -> t1[c] || t2[c]); double[][] w2 = I.way; I.edit(h, (v, x, z, c) -> ch.k()[c] ? Math.min(v, ch.L()[c] - 1) : v); I.ground(h);
        // paddies: level pools held by turf bunds
        double[] lev = I.field((x, z, c) -> Math.rint(h[c])), out = new double[I.n2], inn = new double[I.n2]; TreeSet<Integer> lv = new TreeSet<>(); for (int c = 0; c < I.n2; c++) if (lev[c] > 2 && q[c] < 1) lv.add((int) lev[c]); for (int L : lv) { double[] e = I.edt((x, z, c) -> lev[c] >= L), i = I.edt((x, z, c) -> lev[c] <= L); for (int c = 0; c < I.n2; c++) if (lev[c] == L) { out[c] = e[c]; inn[c] = i[c]; } }
        boolean[] mes = I.mask((x, z, c) -> { for (Mesa m : M) if (hypot(x - m.x, z - m.z) < m.R + 14) return true; return false; }), by = I.grow(ch.k(), 2), wat = new boolean[I.n2], crop = new boolean[I.n2]; double[] kind = new double[I.n2];
        for (int c = 0; c < I.n2; c++) {
            double x = I.X[c], z = I.Z[c], cell = th[c] * rr[c] / (dry ? 17 : 12) + lev[c] * .37 + .15 * fbm(x / 8, z / 8, 4), id = Math.floor(cell); kind[c] = hash((long) id + 200, (long) lev[c] + 50, seed); if (!(q[c] < .93 && lev[c] > 2 && !mes[c] && !tr[c] && !by[c] && fq[c] > 18 && out[c] > 1.9 && inn[c] > 1.3 && cell - id >= .12)) continue;
            double e = (w[c] - wc[c]) / (dry ? 26 : 38), wet = Math.exp(-e * e) + .35 * fbm(x / 40, z / 40, 6); wat[c] = kind[c] < (dry ? .8 : .62) && wet > (dry ? .30 : .02); crop[c] = !wat[c] && wet > .05 && kind[c] < .9 && !dry; }
        for (int e = 0; e < 6; e++) { boolean[] bad = new boolean[I.n2]; boolean any = false; for (int c = 0; c < I.n2; c++) if (wat[c]) for (int d : new int[]{1, -1, n, -n}) if (!wat[c + d] && lev[c + d] < lev[c]) any = bad[c] = true; if (!any) break; for (int c = 0; c < I.n2; c++) wat[c] &= !bad[c]; }
        int[] cnt = new int[1], l = label(wat, n, n, false, cnt), sz = new int[cnt[0] + 1]; for (int v : l) sz[v]++; for (int c = 0; c < I.n2; c++) wat[c] &= sz[l[c]] >= 9;
        I.dips(p.rock, a, .03, 4);
        // spring cave
        double lt = ch.top(), cy = lt + 4; I.tube(new double[][]{{src[0] + Math.cos(mt) * 4, lt + 2, src[1] + Math.sin(mt) * 4}, {mx + Math.cos(mt) * 4, lt + 3, mz + Math.sin(mt) * 4}}, new double[]{3.4, 3}, null); I.ball(mx, cy, mz, 9, null, 5.5); I.tidy(400);
        byte[] T = new byte[I.n2]; for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c]; Mat m = p.g; if (dry) { if (fbm(x / 15, z / 15, seed + 9) > .25) m = TERRACOTTA_ORANGE; if (bowl[c] > .5 && fbm(x / 8, z / 8, seed + 7) > -.1 && lev[c] > 2) m = GRASS_DRY; } T[c] = m.id; } Mat sand = dry ? RED_SAND : SAND;
        I.skin(T, Opt.o().under(dry ? RED_SAND : DIRT).depth(2).on(on(p.rock)).beach(sand).bed(sand).slope(dry ? 3.2 : 2.6));
        I.shore(p.g, sand, dry ? TERRACOTTA_WHITE : GRAVEL); int[] f = I.floor(); for (int c = 0; c < I.n2; c++) if (wat[c]) { I.set(c, f[c], WATER); I.set(c, f[c] - 1, WATER); I.set(c, f[c] - 2, PRISMARINE); } if (dry) { boolean[] rim = I.grow(wat, 1); I.patch(CALCITE, (x, z, c) -> rim[c] && !wat[c] && lev[c] > 2); }
        for (int c = 0; c < I.n2; c++) if (r.random() < .35 && wat[c] && kind[c] < .17 && !dry) { I.set(c, f[c] + 1, BAMBOO); I.state(c, f[c] + 1, "minecraft:lily_pad"); } for (int c = 0; c < I.n2; c++) if (crop[c]) { boolean fl = p.n.equals("blossom"); I.set(c, f[c] + 1, fl ? FLOWERS : WHEAT); I.set(c, f[c], DIRT); I.state(c, f[c] + 1, fl ? "minecraft:pink_tulip" : "minecraft:wheat[age=" + (5 + (int) (kind[c] * 37) % 3) + "]"); I.state(c, f[c], fl ? "minecraft:grass_block" : "minecraft:farmland[moisture=7]"); }
        I.patch(dry ? TERRACOTTA_WHITE : PATH, (x, z, c) -> t1[c] && !wat[c]); I.patch(dry ? TERRACOTTA_WHITE : GRAVEL, (x, z, c) -> t2[c] && !wat[c] && h[c] < top - 1 && fbm(x / 3, z / 3, 5) > -.35); I.pour(ch, WATER); I.flood(); I.sdf((x, y, z) -> hypot(x - mx, z - mz) - 4, WATER, mx - 5, mx + 5, cy - 6, cy - 5, mz - 5, mz + 5); 
        boolean[] no = I.grow(I.mask((x, z, c) -> wat[c] || crop[c] || tr[c] || ch.k()[c]), 2), cl = I.mask((x, z, c) -> !no[c] && fq[c] > 16);
        I.plant(p.t, p.dens, Trees.of((x, z, c) -> cl[c] ? sm(-.35, .4, fbm(x / 22, z / 22, seed + 2)) : 0).gap(4, 3)); I.plant("bush", .02, Trees.of((x, z, c) -> cl[c] ? 1 : 0).gap(3, 3).size(.6, 1)); I.vines(dry ? .008 : .03, 2, 6, 0, (x, z, c) -> 1); I.talus(.02, first(p.rock, 3), 1.2, 3.2, (x, z, c) -> mes[c] ? 1 : 0, 14, -3); I.coral(.03, (x, z, c) -> 1);
        double[] la = wor(a, Cr * .98, bend * Math.sin(Cr / 42 + .6) + s * 9); I.raft(la[0], la[1]); I.cam(a, r.choice(-1, 1) * r.uniform(8, 20), 32, "day", 1.27, 16);
        I.label(b0, "Landing: stream mouth"); I.label(sh, "Building shelf"); I.label(wor(a, Cr * .25, bend * Math.sin(Cr * .25 / 42 + .6)), "Pools and falls"); I.label(M.get(1).x, M.get(1).z, "Second mesa"); I.label(mx + Math.cos(mt + .5) * (R - 2), mz + Math.sin(mt + .5) * (R - 2), "High mesa"); I.label(src, "Secret: spring cave");
        // sure footing: field stair, mesa stair, and a side way along the foot of the mesa into the spring cave
        double cl0 = lt; double[][] w3 = new double[26][]; double y3 = w2[0][2], end = turn(mt + (t0 > mt ? .16 : -.16) - t0); for (int i = 0; i < 24; i++) { double g = i / 23., t = t0 + end * g, d = R + 13 - 8 * sm(.2, 1, g); w3[i] = new double[]{mx + Math.cos(t) * d, mz + Math.sin(t) * d, y3 + (cl0 - y3) * g}; } w3[24] = new double[]{mx + Math.cos(mt) * 6, mz + Math.sin(mt) * 6, cl0}; w3[25] = new double[]{mx, mz, cl0}; Mat st = dry ? TERRACOTTA_WHITE : ANDESITE;
        w3 = ease(w3); I.treads(2.4, st, 4, join(w1, w2, w3), w2, w3); I.tread(new double[][]{{mx, mz, lt}, {mx - 5, mz, lt}}, 2, st, 3); I.loot(mx - 5, (int) lt, mz, "secret");
        I.arrive(I.beach(b0[0] + (b0[0] * .12), b0[1] * 1.12), 8); double[] hm = {mx + Math.cos(mt + .5) * (R - 2), mz + Math.sin(mt + .5) * (R - 2)}; I.cache("main", new double[]{mx, mz}, R, dry ? TERRACOTTA_BROWN : BRICK_MOSSY, st); I.cache("side", new double[]{M.get(1).x, M.get(1).z}, 40, st, GRAVEL); I.cache("side", wor(a, Cr * .3, -s * Cr * .55), 40, st, GRAVEL);
        I.route("stair to the high mesa", new double[]{w2[w2.length - 1][0], w2[w2.length - 1][1]}, 4); I.route("to the building shelf", sh, 20); I.secret(mx - 5, (int) (cy - 4), mz); I.route("spring cave", mx - 5, (int) (cy - 4), mz, 3); I.hook("mist", src[0], (int) lt, src[1], 4); I.hook("fireflies", wor(a, Cr * .3, 0)[0], 6, wor(a, Cr * .3, 0)[1], 30);
        I.keep(new double[]{mx, mz}, R, g0 - 2, top - 3); I.keep(src, 8, lt - 4, lt + 7); I.plot(sh); I.plots(2);
        return I;
    }
    /** The field stair, ended where it first meets another route away from the common corner, and graded to its height there. */
    private static double[][] join(double[][] a, double[][]... others) {
        double[][] p = dense(a, 1); double[] corner = others[0][0]; for (int i = 0; i < p.length; i++) { if (hypot(p[i][0] - corner[0], p[i][1] - corner[1]) < 6) break; for (double[][] o : others) for (double[] q : dense(o, 1)) if (hypot(q[0] - p[i][0], q[1] - p[i][1]) < 2.6) { double[][] c = Arrays.copyOf(p, i + 2); c[i + 1] = q; return ease(c); } }
        return a;
    }
    /** The given percentile of h where d < r. */
    private static double part(double[] h, double[] d, double r, double pc) { double[] v = new double[h.length]; int k = 0; for (int c = 0; c < h.length; c++) if (d[c] < r) v[k++] = h[c]; v = Arrays.copyOf(v, k); Arrays.sort(v); double t = pc / 100 * (k - 1); int i = (int) t; return v[i] + (v[Math.min(k - 1, i + 1)] - v[i]) * (t - i); }
}
