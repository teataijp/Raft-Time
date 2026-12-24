package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.Big.*;

/** Fjordland: a high, stepped plateau cut by long inlets with sheer walls and hanging valleys, a village at the head of the main one. From large.py fjordland, a fifth larger and level on top. */
public final class Fjordland implements Blueprint {
    private record P(String n, String rock, Mat g, Mat g2, Mat l, Mat l2, String[] t, String[] lt, double snow, String light, Mat roof, double t0, double h0) {}
    private static final P[] PAL = {
        new P("nordic", "slate", GRASS_COLD, GRASS, GRASS, GRASS_LUSH, new String[]{"pine"}, new String[]{"birch", "pine"}, 78, "cold", PLANKS_RED, -.4, .15),
        new P("autumnal", "grey", GRASS_DRY, GRASS_COLD, GRASS, GRASS_DRY, new String[]{"pine", "gold"}, new String[]{"autumn", "gold", "birch"}, 86, "morning", PLANKS_DARK, -.25, .1),
        new P("temperate", "umber", GRASS_LUSH, GRASS_DARK, GRASS_LUSH, MOSS, new String[]{"pine", "oak"}, new String[]{"oak", "jungle"}, 96, "day", PLANKS_DARK, .05, .45)};

    private static final double K = 1.2;
    /** Steps of eight blocks with level treads. */
    private static double step(double y) { double q = y / 8, f = Math.floor(q); return 8 * (f + sm(.62, .98, q - f)); }

    @Override public Volume build(long seed) {
        final int n = 600; LargeKit I = new LargeKit(n, 24 + 130, seed, 24); Rng r = I.r; LargeKit.Frame Fr = I.new Frame(); P p = PAL[mod((int) seed, 3)]; I.pal = p.n;
        double[] wx = I.field((x, z, c) -> 13 * fbm(x / 50, z / 50, seed + 1, 3)), wz = I.field((x, z, c) -> 13 * fbm(x / 50, z / 50, seed + 2, 3)); Fr.wx = wx; Fr.wz = wz; Fr.g = .5; double[] A = I.field((x, z, c) -> Fr.U[c] + wx[c]), B = I.field((x, z, c) -> Fr.V[c] + wz[c]), A5 = I.field((x, z, c) -> Fr.U[c] + .5 * wx[c]), B5 = I.field((x, z, c) -> Fr.V[c] + .5 * wz[c]);
        double[] f = I.outline(A, B, 205 * K, seed, .16, 0, r.uniform(1.05, 1.25), 10).f(); boolean[] land = land(I, (x, z, c) -> Math.min(f[c], n / 2. - 16 - Math.max(Math.abs(x), Math.abs(z))) > 0, 60); double[] d = I.gau(I.sdist(land), 1.5);
        // inlets: long, bent, one main arm with a branch, shorter ones beside it. The open sea lies on +U
        final int k = r.integers(4, 6); double[] ys = linspace(-118 * K, 118 * K, k), ya = r.uniform(-12, 12, k); int main = 0; for (int i = 0; i < k; i++) { ys[i] += ya[i]; if (Math.abs(ys[i]) < Math.abs(ys[main])) main = i; } double[] W = full(I.n2, 1e9), FS = new double[I.n2]; double[][][] fj = new double[k][][]; double[][] br = null;
        for (int i = 0; i < k; i++) {
            double len = K * (i == main ? r.uniform(270, 310) : r.uniform(130, 215)); int sg = r.choice(-1, 1); double[][] pts = new double[10][]; for (int j = 0; j < 10; j++) { double t = j / 9.; pts[j] = v(220 * K - len * t, ys[i] * 1.15 * (1 - .15 * t) + sg * (i == main ? 24 : 15) * Math.sin(t * r.uniform(5.6, 6.6)) * sm(0, .25, t)); }
            Volume.Line l = I.seg(A5, B5, pts); for (int c = 0; c < I.n2; c++) { double e = l.d()[c] - ((i == main ? 18 : 13) * (1 - .42 * l.t()[c]) + 3 * fbm(I.X[c] / 24, I.Z[c] / 24, seed + 20 + i, 2)); if (e < W[c]) { W[c] = e; FS[c] = l.t()[c]; } } fj[i] = pts;
            if (i == main) { double[] b = pts[5]; int g = b[1] > 0 ? -1 : 1; br = new double[][]{b, {b[0] - 26, b[1] + g * 31}, {b[0] - 34, b[1] + g * 62}, {b[0] - 60, b[1] + g * 82}}; l = I.seg(A5, B5, br); for (int c = 0; c < I.n2; c++) { double e = l.d()[c] - (10.5 - 3 * l.t()[c]); if (e < W[c]) { W[c] = e; FS[c] = l.t()[c]; } } }
        }
        // the top: broad steps that rise toward the back, three summits standing on them
        double[][] pc = {{-r.uniform(150, 185), r.uniform(-90, -30)}, {-r.uniform(110, 175), r.uniform(50, 125)}, {r.uniform(-30, 30), r.choice(-1, 1) * r.uniform(125, 150)}}; double[] pk = new double[I.n2]; for (int i = 0; i < 3; i++) { double q = r.uniform(44, 58) * (i == 0 ? 1.12 : .8), w = r.uniform(58, 74), a = pc[i][0], b = pc[i][1]; I.edit(pk, (v, x, z, c) -> { double e = 1 - hypot(A[c] - a, (B[c] - b) * .8) / w; return e > 0 ? Math.max(v, q * Math.pow(e, 1.15)) : v; }); }
        double[] pl = I.field((x, z, c) -> step(46 + 17 * (1 - sm(-150, 190, A[c])) + 9 * fbm(x / 80, z / 80, seed + 3, 3))); double[] h = I.field((x, z, c) -> !land[c] || W[c] <= 0 ? 0 : Math.min(Math.min(pl[c] + pk[c], 3 + d[c] * (1.6 + 1.5 * sm(-.1, .4, fbm(x / 45, z / 45, seed + 4, 2)))), Math.max(W[c], .1) * 2.7 + 1));
        set(h, I.grow(h, I.field((x, z, c) -> .3 + 1.4 * clip(pk[c] / 34, 0, 1)), full(I.n2, .016), full(I.n2, 2.3), 22, 1.3, .35, .8, 2)); I.edit(h, (v, x, z, c) -> { double k1 = sm(9, 2, pk[c]) * sm(16, 26, Math.min(W[c], d[c])); return v * (1 - k1) + Math.min(step(v + 2), pl[c] + 3) * k1; });
        // clean U-shaped walls: talus foot, sheer face, rounded shoulder
        I.edit(h, (v, x, z, c) -> { if (W[c] <= 0) return -1; if (!land[c]) return v; double e = W[c], w = e > 17 ? 50 + (e - 17) * .9 : e < 5 ? 1 + e * .75 : 4.75 + (e - 5) * (4.2 + 1.6 * fbm(x / 26, z / 26, seed + 5, 2)); return Math.min(v, Math.max(w, 1)); }); set(h, I.calm(h));
        // hanging valleys: streams kept high until the brink
        LargeKit.River R = I.new River(); List<double[]> hang = new ArrayList<>(); int[] cand = where(I, (x, z, c) -> W[c] > 42 && W[c] < 85 && h[c] > 44 && d[c] > 30 && FS[c] > .12); r.shuffle(cand);
        for (int i = 0; i < Math.min(4000, cand.length) && hang.size() < 7; i++) { double[] c = xz(I, cand[i]); if (hang.stream().allMatch(q -> hypot(c[0] - q[0], c[1] - q[1]) > 78)) { stream(I, R, h, R.run(h, c[0], c[1], 1.8, 3.4, 1, 2, .32, 3, 13, null), 45); hang.add(c); } }
        if (R.W == null) { R.W = full(I.n2, -99); R.D = full(I.n2, 999); }
        // head of the main inlet: river flat with the landing
        double[][] mp = fj[main]; double[] hd = Fr.w(mp[9][0], mp[9][1]), h2 = Fr.w(mp[8][0], mp[8][1]), dv = unit(h2[0] - hd[0], h2[1] - hd[1]), hc = v(hd[0] - dv[0] * 4, hd[1] - dv[1] * 4), q = I.field((x, z, c) -> hypot(x - hc[0], z - hc[1]) + 6 * fbm(x / 14, z / 14, seed + 6, 3));
        I.edit(h, (v, x, z, c) -> { double e = q[c], fl = 1.6 + Math.max(e - 8, 0) * .09, fz = W[c] > -3 || e < 16 ? sm(44, 32, e) : 0; if (fz > 0 && R.W[c] < -90) v = v * (1 - fz) + fl * fz; return e > 30 && e < 48 && v > 0 ? Math.min(v, fl + (e - 30) * 2.6) : v; });
        // a viewpoint on the brink above the main inlet, reached from the head
        int side = r.random() < .5 ? 1 : -1; double[] lo = null; for (int g : new int[]{side, -side}) for (int o = 24; o < 60 && lo == null; o += 3) { double[] c = Fr.w(mp[6][0], mp[6][1] + g * o); if (at(I, W, c) > 9 && at(I, h, c) > 30) lo = c; } if (lo == null) lo = Fr.w(-60, 40); final double[] look = lo;
        LargeKit.Trail tr = I.trail(h, new double[][]{{hc[0] - dv[0] * 6, hc[1] - dv[1] * 6}, look}, 3, 2.2, 9, .85, I.field((x, z, c) -> (R.D[c] < 3 ? 30 : 0) + (W[c] < 0 ? 30 : 0)), 1.6); double[] td = tr.d(); I.edit(h, (v, x, z, c) -> R.D[c] > 2 ? tr.h()[c] : v);
        // level ground on the plateau, the widest nearest to the brink road, which goes on to it
        List<double[]> flats = new ArrayList<>(), all = new ArrayList<>(); all.add(v(look[0], look[1], 7)); all.add(v(hc[0], hc[1], 30)); for (double e : new double[]{52, 46, 42, 38, 34, 30, 28, 26, 24, 22}) { double[] s = plain(I, h, (x, z, c) -> W[c] > 12 && d[c] > 14 && h[c] > 30 && h[c] < 82 && R.D[c] > 5 && pk[c] < 16, e, 7, all); if (s != null) { flats.add(s); level(I, h, s, 34, 74, (x, z, c) -> R.D[c] > 4 && W[c] > 9 && d[c] > 9); } }
        final double[] sp = flats.isEmpty() ? look : flats.stream().filter(e -> e[2] >= 28).min(Comparator.comparingDouble(e -> hypot(e[0] - look[0], e[1] - look[1]))).orElse(flats.get(0)); LargeKit.Trail t2 = climb(I, h, new double[][]{look, sp}, 3, 2.5, 9, .7, I.field((x, z, c) -> (R.D[c] < 3 ? 20 : 0) + (W[c] < 6 ? 30 : 0)), 1.6); I.edit(h, (v, x, z, c) -> R.D[c] > 2 && td[c] > 2.5 ? t2.h()[c] : v);
        boolean[] wat = I.mask((x, z, c) -> h[c] <= 0 && R.W[c] < -90); double[] dw = I.edt(wat), sb = I.seabed(I.field((x, z, c) -> -dw[c]), 22, 14); I.edit(h, (v, x, z, c) -> !wat[c] ? v : W[c] < 3 && d[c] > -6 ? -Math.min(2 + 1.5 * dw[c], 15) : sb[c]);
        I.build(h, p.rock, new LargeKit.Rock().amp(3.0).river(R).trails(td, t2.d()).dip(.10).notch(2.).start(1.3, 2.5));
        // secret: a slot in the wall of the branch leading to a roofless pool
        double[] be = Fr.w(br[3][0], br[3][1]), b2 = Fr.w(br[2][0], br[2][1]), bd = unit(be[0] - b2[0], be[1] - b2[1]), sc = v(be[0] + bd[0] * 30, be[1] + bd[1] * 30); I.tube(new double[][]{{be[0] - bd[0] * 4, 2, be[1] - bd[1] * 4}, {be[0] + bd[0] * 14, 2.5, be[1] + bd[1] * 14}, {sc[0], 3, sc[1]}}, v(4, 3.2, 4), null); I.cyl(sc[0], -3, 125, sc[1], 10, null, 15); double[] cp = Fr.w(mp[2][0], mp[2][1]), cave = seaCave(I, h, cp[0] + look[0] * .0 + dv[1] * 42, cp[1] - dv[0] * 42, 8); I.tidy();
        boolean[] low = I.mask((x, z, c) -> h[c] + 5 * fbm(x / 20, z / 20, seed + 7, 3) < 22); byte[] T = I.two(p.l, p.l2, 18, .12, 1), T2 = I.two(p.g, p.g2, 24, .12, 0); for (int c = 0; c < I.n2; c++) if (!low[c]) T[c] = T2[c]; I.dress(T, new LargeKit.Dress().river(R).trails(td, t2.d()).snow(p.snow).beach(GRAVEL).cliff(1.6).ledge(p.rock.equals("grey") ? GRASS_DRY : MOSS)); I.layWater(R, false); I.flood(); road(I, tr.line(), 1.6, PATH, STONE); road(I, t2.line(), 1.6, PATH, STONE);
        I.ball(sc[0], 0, sc[1], 5, MOSS, 1.7); I.litChest(sc[0] - 1, 2, sc[1], "secret"); I.secret(sc[0] - 1, 2, sc[1]); Works.keep(I, sc[0], 0, sc[1], 10, 14); I.waterfall(sc[0] + bd[0] * 9, sc[1] + bd[1] * 9, 30, -bd[0], -bd[1], 3, WATER, 0); if (cave != null) hoard(I, cave[0], cave[1], 8, GRAVEL, GLOWSTONE); I.clear(hc[0], hc[1], 13); I.clear(look[0], look[1], 8); for (double[] s : flats) I.clear(s[0], s[1], s[2] * .75);
        for (int t : new int[]{-14, 0, 14}) { double w = t != 0 ? 4 : 13, a = hc[0] - dv[1] * t - dv[0] * w, c = hc[1] + dv[0] * t - dv[1] * w; int y = I.at(a, c); if (y > 1 && y < 8) { double[] b = Works.hut(I, a, c, dv[0], dv[1], p.roof, PLANKS, BRICK); if (t == 0) I.chest(b[0], (int) b[1], b[2], "side"); } }
        double[] e = I.pier(hc[0], hc[1], dv[0], dv[1], 16, 4), m1 = Fr.w(mp[3][0], mp[3][1]); I.raft(e[0] + dv[0] * 7, e[1] + dv[1] * 7); I.raft(m1[0], m1[1]); I.landing(e[0], e[1], 9); final int ly = I.at(look[0], look[1]); double[] tw = Works.tower(I, look[0], look[1], 3.4, 11, BRICK, Works.Top.FIRE, .08, null, sp[0] - look[0], sp[1] - look[1]); I.chest(tw[0], (int) tw[1], tw[2], "main");
        double rx = sp[0] + (sp[0] - look[0]) * .0 + sp[2] * .72, rz = sp[1]; I.henge(rx, rz, 6, 8, p.rock.equals("slate") ? BRICK_DEEP : BRICK_MOSSY, 5, LANTERN, .3); side(I, rx + 4.5, rz, "side"); I.protect(rx - 8, 20, rz - 8, rx + 8, 120, rz + 8); double[] sm = Fr.w(pc[0][0], pc[0][1]); I.cairn(sm[0], sm[1], 1.3); side(I, sm[0] + 3, sm[1], "side");
        I.woods(p.lt, .045, LargeKit.t().where((x, z, c) -> low[c] ? sm(-.4, .0, fbm(x / 28, z / 28, seed + 30, 3)) : 0).lo(3).slope(1.2)); I.woods(p.t, .045, LargeKit.t().where((x, z, c) -> low[c] ? 0 : sm(-.15, .2, fbm(x / 28, z / 28, seed + 31, 3))).hi((int) p.snow + 4).slope(1.1), 20, 0); I.woods("bush", .006, LargeKit.t().gap(1).slope(1.4));
        I.scatter(FLOWERS, .02, Opt.o().where((x, z, c) -> sm(.1, .3, fbm(x / 28, z / 28, seed + 32, 3))).on(p.g, p.g2, p.l, p.l2).hi(60)); I.reef(.012, false); draft(I);
        double[] mth = Fr.w(mp[1][0], mp[1][1]); I.label(mth[0], mth[1], "Mouth of the main fjord", 1); I.label(e[0], e[1], "Landing: village flat at the head"); I.label(look[0], look[1], "Payoff: brink tower"); I.label(sp[0], sp[1], "Plateau for big structures"); I.label(sm[0], sm[1], "Summit cairn"); I.label(sc[0], sc[1], "Secret: hidden pool", 4);
        I.view(Fr.yaw(r.uniform(-24, 24)), 36, p.light, .95);
        I.climate(8, (x, z, c) -> p.t0 + (low[c] ? .25 : 0) - .7 * sm(p.snow - 18, p.snow + 14, h[c]), (x, z, c) -> p.h0 + (low[c] ? .15 : 0) + .25 * fbm(x / 110, z / 110, seed + 40, 2), (x, z, c) -> h[c] < 3.5 ? -.5 : h[c] < 28 ? .2 : pk[c] > 14 ? relief(h[c]) : .7, (x, z, c) -> h[c] > 0); sites(I, R, 14, 14, flats);
        I.mustSail("up the main fjord", e[0], e[1], 12); I.mustWalk("landing to the brink tower", e[0], e[1], look[0], ly, look[1], 8); I.mustWalk("landing to the plateau", e[0], e[1], sp[0], I.at(sp[0], sp[1]), sp[1], 10); I.mustWalk("swim to the hidden pool", e[0], e[1], sc[0] - 1, 2, sc[1], 4);
        return I;
    }
}
