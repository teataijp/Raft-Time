package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.Big.*;

/** Fjordland: a high plateau cut by long inlets with sheer walls and hanging valleys, a village at the head of the main one. Port of large.py fjordland. */
public final class Fjordland implements Blueprint {
    private record P(String n, String rock, Mat g, Mat g2, Mat l, Mat l2, String[] t, String[] lt, double snow, String light, Mat roof) {}
    private static final P[] PAL = {
        new P("nordic", "slate", GRASS_COLD, GRASS, GRASS, GRASS_LUSH, new String[]{"pine"}, new String[]{"birch", "pine"}, 66, "cold", PLANKS_RED),
        new P("autumnal", "grey", GRASS_DRY, GRASS_COLD, GRASS, GRASS_DRY, new String[]{"pine", "gold"}, new String[]{"autumn", "gold", "birch"}, 74, "morning", PLANKS_DARK),
        new P("temperate", "umber", GRASS_LUSH, GRASS_DARK, GRASS_LUSH, MOSS, new String[]{"pine", "oak"}, new String[]{"oak", "jungle"}, 82, "day", PLANKS_DARK)};

    @Override public Volume build(long seed) {
        final int n = 500; LargeKit I = new LargeKit(n, 24 + 110, seed, 24); Rng r = I.r; LargeKit.Frame Fr = I.new Frame(); P p = PAL[mod((int) seed, 3)]; I.pal = p.n;
        double[] wx = I.field((x, z, c) -> 13 * fbm(x / 50, z / 50, seed + 1, 3)), wz = I.field((x, z, c) -> 13 * fbm(x / 50, z / 50, seed + 2, 3)); Fr.wx = wx; Fr.wz = wz; Fr.g = .5; double[] A = I.field((x, z, c) -> Fr.U[c] + wx[c]), B = I.field((x, z, c) -> Fr.V[c] + wz[c]), A5 = I.field((x, z, c) -> Fr.U[c] + .5 * wx[c]), B5 = I.field((x, z, c) -> Fr.V[c] + .5 * wz[c]);
        double[] f = I.outline(A, B, 205, seed, .16, 0, r.uniform(1.05, 1.25), 9).f(); boolean[] land = land(I, (x, z, c) -> Math.min(f[c], n / 2. - 16 - Math.max(Math.abs(x), Math.abs(z))) > 0, 60); double[] d = I.gau(I.sdist(land), 1.5);
        // inlets: long, bent, one main arm with a branch, shorter ones beside it. The open sea lies on +U
        final int k = r.integers(4, 6); double[] ys = linspace(-118, 118, k), ya = r.uniform(-10, 10, k); int main = 0; for (int i = 0; i < k; i++) { ys[i] += ya[i]; if (Math.abs(ys[i]) < Math.abs(ys[main])) main = i; } double[] W = full(I.n2, 1e9), FS = new double[I.n2]; double[][][] fj = new double[k][][]; double[][] br = null;
        for (int i = 0; i < k; i++) {
            double len = i == main ? r.uniform(270, 310) : r.uniform(130, 215); int sg = r.choice(-1, 1); double[][] pts = new double[10][]; for (int j = 0; j < 10; j++) { double t = j / 9.; pts[j] = v(220 - len * t, ys[i] * 1.15 * (1 - .15 * t) + sg * (i == main ? 20 : 13) * Math.sin(t * r.uniform(5.6, 6.6)) * sm(0, .25, t)); }
            Volume.Line l = I.seg(A5, B5, pts); for (int c = 0; c < I.n2; c++) { double e = l.d()[c] - ((i == main ? 17 : 12) * (1 - .42 * l.t()[c]) + 3 * fbm(I.X[c] / 24, I.Z[c] / 24, seed + 20 + i, 2)); if (e < W[c]) { W[c] = e; FS[c] = l.t()[c]; } } fj[i] = pts;
            if (i == main) { double[] b = pts[5]; int g = b[1] > 0 ? -1 : 1; br = new double[][]{b, {b[0] - 22, b[1] + g * 26}, {b[0] - 28, b[1] + g * 52}, {b[0] - 50, b[1] + g * 68}}; l = I.seg(A5, B5, br); for (int c = 0; c < I.n2; c++) { double e = l.d()[c] - (10.5 - 3 * l.t()[c]); if (e < W[c]) { W[c] = e; FS[c] = l.t()[c]; } } }
        }
        double[][] pc = {{-r.uniform(95, 130), r.uniform(-70, -20)}, {-r.uniform(60, 120), r.uniform(30, 90)}, {r.uniform(-10, 40), r.choice(-1, 1) * r.uniform(85, 110)}}; double[] pk = new double[I.n2]; for (int i = 0; i < 3; i++) { double q = r.uniform(30, 42) * (i == 0 ? 1.12 : .9), w = r.uniform(56, 72), a = pc[i][0], b = pc[i][1]; I.edit(pk, (v, x, z, c) -> { double e = 1 - hypot(A[c] - a, (B[c] - b) * .8) / w; return e > 0 ? Math.max(v, q * Math.pow(e, 1.1)) : v; }); }
        double[] h = I.field((x, z, c) -> !land[c] || W[c] <= 0 ? 0 : Math.min(Math.min(44 + 13 * (1 - sm(-120, 170, A[c])) + 6 * fbm(x / 60, z / 60, seed + 3, 3) + pk[c], 3 + d[c] * (1.6 + 1.5 * sm(-.1, .4, fbm(x / 45, z / 45, seed + 4, 2)))), Math.max(W[c], .1) * 2.7 + 1));
        set(h, I.grow(h, I.field((x, z, c) -> .35 + 1.2 * clip(pk[c] / 30, 0, 1)), full(I.n2, .016), full(I.n2, 2.3), 24, 1.3, .35, .8, 2));
        // clean U-shaped walls: talus foot, sheer face, rounded shoulder
        I.edit(h, (v, x, z, c) -> { if (W[c] <= 0) return -1; if (!land[c]) return v; double e = W[c], w = e > 17 ? 50 + (e - 17) * .55 : e < 5 ? 1 + e * .75 : 4.75 + (e - 5) * (4.2 + 1.6 * fbm(x / 26, z / 26, seed + 5, 2)); return Math.min(v, Math.max(w, 1)); }); set(h, I.calm(h));
        // hanging valleys: streams kept high until the brink
        LargeKit.River R = I.new River(); List<double[]> hang = new ArrayList<>(); int[] cand = where(I, (x, z, c) -> W[c] > 42 && W[c] < 75 && h[c] > 44 && d[c] > 26 && FS[c] > .12); r.shuffle(cand);
        for (int i = 0; i < Math.min(4000, cand.length) && hang.size() < 6; i++) { double[] c = xz(I, cand[i]); if (hang.stream().allMatch(q -> hypot(c[0] - q[0], c[1] - q[1]) > 62)) { set(h, R.run(h, c[0], c[1], 1.8, 3.2, 1, 2, .32, 3, 13, null)); hang.add(c); } }
        if (R.W == null) { R.W = full(I.n2, -99); R.D = full(I.n2, 999); }
        // head of the main inlet: river flat with the landing
        double[][] mp = fj[main]; double[] hd = Fr.w(mp[9][0], mp[9][1]), h2 = Fr.w(mp[8][0], mp[8][1]), dv = unit(h2[0] - hd[0], h2[1] - hd[1]), hc = v(hd[0] - dv[0] * 4, hd[1] - dv[1] * 4), q = I.field((x, z, c) -> hypot(x - hc[0], z - hc[1]) + 6 * fbm(x / 14, z / 14, seed + 6, 3));
        I.edit(h, (v, x, z, c) -> { double e = q[c], fl = 1.6 + Math.max(e - 8, 0) * .09, fz = W[c] > -3 || e < 16 ? sm(44, 32, e) : 0; if (fz > 0 && R.W[c] < -90) v = v * (1 - fz) + fl * fz; return e > 30 && e < 48 && v > 0 ? Math.min(v, fl + (e - 30) * 2.6) : v; });
        // a viewpoint on the brink above the main inlet, reached from the head
        int side = r.random() < .5 ? 1 : -1; double[] lo = null; for (int g : new int[]{side, -side}) for (int o = 24; o < 60 && lo == null; o += 3) { double[] c = Fr.w(mp[6][0], mp[6][1] + g * o); if (at(I, W, c) > 9 && at(I, h, c) > 30) lo = c; } if (lo == null) lo = Fr.w(-60, 40); final double[] look = lo;
        LargeKit.Trail tr = I.trail(h, new double[][]{{hc[0] - dv[0] * 6, hc[1] - dv[1] * 6}, look}, 3, 2.2, 9, .85, I.field((x, z, c) -> (R.D[c] < 3 ? 30 : 0) + (W[c] < 0 ? 30 : 0)), 1.6); double[] td = tr.d(); I.edit(h, (v, x, z, c) -> R.D[c] > 2 ? tr.h()[c] : v);
        cand = where(I, (x, z, c) -> W[c] > 34 && d[c] > 40 && h[c] > 38 && h[c] < 70); double[] g9 = I.gau(h, 9), sp = v(0, 0); double bs = 1e9; for (int c : cand) { double a = g9[c - n - 1], b = g9[c - n], e = g9[c - n + 1], s = g9[c - 1], t = g9[c + 1], u = g9[c + n - 1], w = g9[c + n], y = g9[c + n + 1], gx = e + 2 * t + y - a - 2 * s - u, gz = u + 2 * w + y - a - 2 * b - e, m = gx * gx + gz * gz; if (m < bs) { bs = m; sp = xz(I, c); } }
        double[] ps = I.pad(h, sp[0], sp[1], 18, Double.NaN, 14); I.edit(h, (v, x, z, c) -> R.D[c] > 5 ? ps[c] : v);
        boolean[] wat = I.mask((x, z, c) -> h[c] <= 0 && R.W[c] < -90); double[] dw = I.edt(wat), sb = I.seabed(I.field((x, z, c) -> -dw[c]), 22, 14); I.edit(h, (v, x, z, c) -> !wat[c] ? v : W[c] < 3 && d[c] > -6 ? -Math.min(2 + 1.5 * dw[c], 15) : sb[c]);
        I.build(h, p.rock, new LargeKit.Rock().amp(3.0).river(R).trails(td).dip(.10).notch(2.).start(1.3, 2.5));
        // secret: a slot in the wall of the branch leading to a roofless pool
        double[] be = Fr.w(br[3][0], br[3][1]), b2 = Fr.w(br[2][0], br[2][1]), bd = unit(be[0] - b2[0], be[1] - b2[1]), sc = v(be[0] + bd[0] * 30, be[1] + bd[1] * 30); I.tube(new double[][]{{be[0] - bd[0] * 4, 2, be[1] - bd[1] * 4}, {be[0] + bd[0] * 14, 2.5, be[1] + bd[1] * 14}, {sc[0], 3, sc[1]}}, v(4, 3.2, 4), null); I.cyl(sc[0], -3, 100, sc[1], 10, null, 15); I.tidy();
        boolean[] low = I.mask((x, z, c) -> h[c] + 5 * fbm(x / 20, z / 20, seed + 7, 3) < 22); byte[] T = I.two(p.l, p.l2, 18, .12, 1), T2 = I.two(p.g, p.g2, 24, .12, 0); for (int c = 0; c < I.n2; c++) if (!low[c]) T[c] = T2[c]; I.dress(T, new LargeKit.Dress().river(R).trails(td).snow(p.snow).beach(GRAVEL).cliff(1.6).ledge(p.rock.equals("grey") ? GRASS_DRY : MOSS)); I.layWater(R, true); I.flood();
        I.ball(sc[0], 0, sc[1], 5, MOSS, 1.7); I.litChest(sc[0] - 1, 2, sc[1], "secret"); I.waterfall(sc[0] + bd[0] * 9, sc[1] + bd[1] * 9, 30, -bd[0], -bd[1], 3, ICE, 0); I.clear(hc[0], hc[1], 13); I.clear(look[0], look[1], 8); I.clear(sp[0], sp[1], 15);
        for (int t : new int[]{-14, 0, 14}) { double w = t != 0 ? 4 : 13, a = hc[0] - dv[1] * t - dv[0] * w, c = hc[1] + dv[0] * t - dv[1] * w; int y = I.at(a, c); if (y > 1 && y < 8) I.hut(a, c, 7, 9, p.roof, PLANKS, BRICK, r.integers(2) == 1); }
        double[] e = I.pier(hc[0], hc[1], dv[0], dv[1], 16, 4), m1 = Fr.w(mp[3][0], mp[3][1]); I.raft(e[0] + dv[0] * 7, e[1] + dv[1] * 7); I.raft(m1[0], m1[1]); I.tower(look[0], look[1], 3.2, 9, BRICK, LANTERN, .08, null);
        I.woods(p.lt, .045, LargeKit.t().where((x, z, c) -> low[c] ? sm(-.4, .0, fbm(x / 28, z / 28, seed + 30, 3)) : 0).lo(3).slope(1.2)); I.woods(p.t, .045, LargeKit.t().where((x, z, c) -> low[c] ? 0 : sm(-.15, .2, fbm(x / 28, z / 28, seed + 31, 3))).hi((int) p.snow + 4).slope(1.1), 20, 0); I.woods("bush", .006, LargeKit.t().gap(1).slope(1.4));
        I.scatter(FLOWERS, .02, Opt.o().where((x, z, c) -> sm(.1, .3, fbm(x / 28, z / 28, seed + 32, 3))).on(p.g, p.g2, p.l, p.l2).hi(60)); I.reef(.012, false);
        double[] mth = Fr.w(mp[1][0], mp[1][1]); I.label(mth[0], mth[1], "Mouth of the main fjord", 1); I.label(e[0], e[1], "Landing: village flat at the head"); I.label(look[0], look[1], "Payoff: brink tower"); I.label(sp[0], sp[1], "Plateau for big structures"); I.label(sc[0], sc[1], "Secret: hidden pool", 4);
        I.view(Fr.yaw(r.uniform(-24, 24)), 36, p.light, .95);
        return I;
    }
}
