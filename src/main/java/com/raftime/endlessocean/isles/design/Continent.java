package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.Big.*;

/** Continent: a range that feeds a river, a wet and a dry side, a tableland, a village plain and a delta. Port of large.py continent. */
public final class Continent implements Blueprint {
    private record P(String n, String rock, String[] wet, Mat w1, Mat w2, String[] dry, Mat d1, Mat d2, String[] hill, Mat h1, Mat h2, String[] high, Mat t1, Mat t2, double snow, String light) {}
    private static final P[] PAL = {
        new P("temperate", "grey", new String[]{"oak", "birch"}, GRASS, GRASS_LUSH, new String[]{"acacia"}, GRASS_DRY, SAND, new String[]{"pine"}, GRASS_COLD, PODZOL, new String[]{"cherry"}, GRASS_CHERRY, GRASS, 56, "day"),
        new P("boreal", "slate", new String[]{"pine", "pine", "birch"}, PODZOL, GRASS_DARK, new String[]{"gold", "birch"}, GRASS_DRY, GRASS, new String[]{"pine"}, GRASS_COLD, SNOW, new String[]{"autumn"}, GRASS_COLD, GRASS_DRY, 42, "cold"),
        new P("sunland", "red", new String[]{"jungle", "oak"}, GRASS_LUSH, MOSS, new String[]{"acacia"}, RED_SAND, GRASS_DRY, new String[]{"oak", "acacia"}, GRASS_DRY, GRASS, new String[]{"gold"}, GRASS, GRASS_DRY, Double.NaN, "morning")};

    @Override public Volume build(long seed) {
        final int n = 510; LargeKit I = new LargeKit(n, 24 + 100, seed, 24); Rng r = I.r; LargeKit.Frame Fr = I.new Frame(); P p = PAL[mod((int) seed, 3)]; I.pal = p.n;
        double[] wx = I.field((x, z, c) -> 16 * fbm(x / 60, z / 60, seed + 1, 3)), wz = I.field((x, z, c) -> 16 * fbm(x / 60, z / 60, seed + 2, 3)); Fr.wx = wx; Fr.wz = wz; double[] A = I.field((x, z, c) -> Fr.U[c] + wx[c]), B = I.field((x, z, c) -> Fr.V[c] + wz[c]); LargeKit.Coast co = I.outline(A, B, 206, seed, .20, r.integers(3, 5), r.uniform(1.08, 1.25), 11);
        // delta bulge on the +U coast; keep bays off it
        final double dl = r.uniform(-35, 35), mu = 165; double[] f = co.f(); boolean[] land = land(I, (x, z, c) -> Math.min(smax(f[c], 62 - hypot(A[c] - mu + 30, (B[c] - dl) * .8) + 6 * fbm(x / 20, z / 20, seed + 3, 3), 12), n / 2. - 14 - Math.max(Math.abs(x), Math.abs(z))) > 0, 60); double[] d0 = I.gau(I.sdist(land), 1.5);
        // massif on the far side: a bent range with one lead summit
        final double mc = -r.uniform(70, 88); final int k = 6; double vk = r.uniform(.8, 1); double[] vs = linspace(-108, 108, k), us = r.uniform(-16, 16, k); for (int i = 0; i < k; i++) { vs[i] *= vk; us[i] += mc - 22 * Math.cos(vs[i] / 70); } final int top = r.integers(1, k - 1); double hk = r.uniform(84, 94); double[] Hk = new double[k]; double[][] rg = new double[k][]; for (int i = 0; i < k; i++) { Hk[i] = (1 - .16 * Math.abs(i - top)) * hk; rg[i] = v(us[i], vs[i]); }
        Volume.Line ml = I.seg(A, B, rg); double[] dm = ml.d(), mt = I.field((x, z, c) -> { double t = ml.t()[c] * (k - 1); int i = clip((int) t, 0, k - 2); double q = t - i, e = clip(1 - dm[c] / (56 + 14 * fbm(x / 40, z / 40, seed + 4, 2)), 0, 1); return e <= 0 ? 0 : (Hk[i] * (1 - q) + Hk[i + 1] * q) * (1 - .30 * 4 * q * (1 - q)) * 1.08 * Math.pow(e, 1.1); });
        final double hx = r.uniform(-20, 50), hz = r.choice(-1, 1) * r.uniform(78, 98); // a tableland away from the range
        double[][] rv = {{us[top] + 34, vs[top] * .6}, {-25, vs[top] * .35 + r.uniform(-22, 22)}, {35, dl * .5 + r.uniform(-28, 28)}, {90, dl * .8 + r.uniform(-20, 20)}, {mu - 32, dl}}; Volume.Line rl = I.seg(A, B, rv); double[] dr = rl.d(), rs = rl.t();
        double[] h = I.field((x, z, c) -> { if (!land[c]) return 0; double d = d0[c], v = 1.2 + 9 * sm(2, 70, d) + 5 * sm(-.1, .5, fbm(x / 55, z / 55, seed + 5, 3)) * sm(8, 40, d) + 10 * sm(60, -120, A[c]) * sm(5, 50, d) + 17 * sm(52, 30, hypot(A[c] - hx, B[c] - hz)) * sm(4, 16, d); return Math.max(smin(Math.max(v, mt[c]), Math.max(26 * Math.pow(1 - rs[c], 2.2) + 1.2 + Math.max(dr[c] - 5, 0) * .11, 1), 4), .8); });
        set(h, I.grow(h, I.field((x, z, c) -> 1.35 * Math.pow(clip(mt[c] / 80, 0, 1), .75)), full(I.n2, .05), full(I.n2, 1.35), 34, 1.7, .5, .8, 2)); I.edit(h, (v, x, z, c) -> land[c] ? Math.max(Math.max(v, mt[c] * .80 * sm(24, 4, dm[c])), .8) : 0); set(h, I.calm(h));
        // shores: cliffs where the weather bites, beaches elsewhere
        double wd = r.uniform(0, 6.28); double[] ex = expo(I, d0, wd, .25, .8, .35, seed + 6), fan = I.field((x, z, c) -> sm(60, 34, hypot(A[c] - mu + 18, (B[c] - dl) * .85)));
        I.edit(h, (v, x, z, c) -> { if (!land[c]) return v; double d = d0[c]; v = Math.max(v, (13 + 8 * fbm(x / 30, z / 30, seed + 7, 3)) * ex[c] * sm(30, 3, d) * sm(26, 55, hypot(A[c] - mu, B[c] - dl)) * sm(.5, 4, d)); if (ex[c] < .4) v = Math.min(v, .8 + d * .5 + Math.pow(Math.max(d - 16, 0), 1.35) * .5); return v * (1 - fan[c]) + (1.0 + .9 * fbm(x / 9, z / 9, seed + 8, 3)) * fan[c]; });
        LargeKit.River R = I.new River(); double[] lk = Fr.w(rv[0][0], rv[0][1]); double lv = Math.max(at(I, I.gau(h, 3), lk), 26); set(h, R.lake(h, lk[0], lk[1], r.uniform(12, 16), Math.rint(lv), 5, .25)); double[] rim = Fr.w(rv[0][0] + 22, rv[0][1]);
        set(h, R.run(h, rim[0], rim[1], 2, 6, 1, 4, .10, 7, 15, I.field((x, z, c) -> h[c] > 0 ? dr[c] < 14 ? 2 + (1 - rs[c]) * 30 + dr[c] * .35 : h[c] + 40 : h[c]))); I.edit(h, (v, x, z, c) -> land[c] || R.W[c] > -99 ? v : Math.min(v, 0));
        for (int q = 0; q < 2; q++) { double[] a = Fr.w(mc + r.uniform(30, 44), vs[top] * .4 + (q == 0 ? 1 : -1) * r.uniform(45, 70)); set(h, R.run(h, a[0], a[1], 1.2, 2.2, 1, 2, .22, 3, 11, null)); }
        for (int q = 0; q < 3; q++) { double ex1 = mu + 46, ez = dl + (q - 1) * r.uniform(38, 54); double[] dd = I.seg(A, B, new double[][]{{mu - 40, dl}, {(mu - 40 + ex1) / 2, (dl + ez) / 2 + r.uniform(-9, 9)}, {ex1, ez}}).d(); double w = r.uniform(3, 4.6); int id = q; I.edit(h, (v, x, z, c) -> dd[c] < 6 && dd[c] < w + 1.2 * fbm(x / 11, z / 11, seed + 9 + id, 2) ? Math.min(v, -2.2) : v); }
        double[] vp = Fr.w(r.uniform(30, 60), dl * .5 + r.choice(-1, 1) * r.uniform(40, 50)), pv = I.pad(h, vp[0], vp[1], 30, clip(at(I, I.gau(h, 6), vp), 5, 11), 16); I.edit(h, (v, x, z, c) -> R.D[c] > 9 ? pv[c] : v);
        double[] d = I.gau(I.sdist(I.mask((x, z, c) -> h[c] > 0 || R.W[c] > -99)), 1), sb = I.seabed(d, 22, 17); I.edit(h, (v, x, z, c) -> v > 0 || R.W[c] > -99 || R.D[c] < 0 ? v : Math.min(sb[c], v));
        double[] bb = Arrays.stream(co.bays()).min(Comparator.comparingDouble(b -> Math.abs(b[0] - 15) - .4 * Math.abs(b[1]))).get(), b0 = Fr.w(bb[0], bb[1]), cen = Fr.w(bb[0] * .3, bb[1] * .3), dv = unit(b0[0] - cen[0], b0[1] - cen[1]), c0 = b0.clone();
        while (at(I, h, c0) <= .5 && hypot(c0[0], c0[1]) > 40) { c0[0] -= dv[0]; c0[1] -= dv[1]; } c0[0] -= dv[0] * 8; c0[1] -= dv[1] * 8; double[] pc = I.pad(h, c0[0], c0[1], 12, 2.6, 10); I.edit(h, (v, x, z, c) -> R.D[c] > 4 ? pc[c] : v);
        double[] lead = Fr.w(us[top], vs[top]), pas = Fr.w(rv[0][0] + 4, rv[0][1] + 22), cr = Fr.w(-22, rv[1][1] + 16); LargeKit.Trail tr = I.trail(h, new double[][]{c0, vp, cr, pas}, 3, 5, 13, .5, I.field((x, z, c) -> R.D[c] < 3 ? 25 : 0), 1.6); double[] td = tr.d(); I.edit(h, (v, x, z, c) -> R.D[c] > 3 ? tr.h()[c] : v);
        double[] ce = Fr.w(hx, hz); final double cy = at(I, I.gau(h, 2), ce); I.edit(h, (v, x, z, c) -> hypot(x - ce[0], z - ce[1]) < 20 ? Math.max(v, cy - 1) : v);
        I.build(h, p.rock, new LargeKit.Rock().amp(2.8).river(R).trails(td).dip(.05).start(1.2, 2.4)); I.cyl(ce[0], -9, cy + 6, ce[1], 9.5, null, 8); I.ball(ce[0], 0, ce[1], 13, null, 9); I.tidy();
        // living zones: river and height are the borders, the range casts a rain shadow
        double sh = Math.signum(r.uniform(-1, 1)); double[] rx = new double[5], rz = new double[5]; for (int i = 0; i < 5; i++) { rx[i] = rv[i][0]; rz[i] = rv[i][1]; } boolean red = p.rock.equals("red"), slate = p.rock.equals("slate");
        byte[] T0 = I.two(p.d1, p.d2, 26, .18, 0), T1 = I.two(p.w1, p.w2, 18, .12, 1), T2 = I.two(p.h1, p.h2, 18, .12, 2), T3 = I.two(p.t1, p.t2, 18, .12, 3), T = new byte[I.n2], U = new byte[I.n2], Q = new byte[I.n2]; // zones: 0 upland, 1 wet, 2 dry, 3 hill, 4 tableland, 5 meadow, 6 delta
        for (int c = 0; c < I.n2; c++) {
            double x = I.X[c], z = I.Z[c]; boolean dry = sh * (B[c] - interp(A[c], rx, rz)) + 9 * fbm(x / 20, z / 20, seed + 11, 3) < 0 && A[c] > mc + 20, hill = Math.max(h[c], 0) + 5 * fbm(x / 18, z / 18, seed + 12, 3) > 21, tb = hypot(A[c] - hx, B[c] - hz) + 6 * fbm(x / 14, z / 14, seed + 13, 3) < 50;
            boolean mead = R.D[c] > -90 && A[c] > -70 && !hill && !tb && R.D[c] + 7 * fbm(x / 22, z / 22, seed + 14, 3) < 30, fz = fan[c] + .25 * fbm(x / 10, z / 10, seed + 15, 3) > .5; int q = fz ? 6 : mead ? 5 : tb ? 4 : hill ? 3 : dry ? 2 : A[c] > -60 ? 1 : 0; Q[c] = (byte) q;
            T[c] = q == 6 ? fbm(x / 7, z / 7, seed + 16, 3) > .05 ? MUD.id : MOSS.id : q == 5 ? GRASS.id : q == 4 ? T3[c] : q == 3 || q == 0 ? T2[c] : q == 2 ? T0[c] : T1[c]; U[c] = T[c] == SAND.id || T[c] == RED_SAND.id ? red ? TERRACOTTA.id : SANDSTONE.id : DIRT.id;
        }
        I.dress(T, new LargeKit.Dress().under(U).river(R).trails(td).snow(p.snow).expo(ex).beach(slate ? GRAVEL : SAND).ledge(red ? TERRACOTTA : MOSS)); I.layWater(R, true); I.clear(vp[0], vp[1], 24); I.clear(c0[0], c0[1], 10); I.clear(lk[0], lk[1], 17); I.clear(ce[0], ce[1], 11);
        Nz nz = (s, a, b) -> (x, z, c) -> sm(a, b, fbm(x / 30, z / 30, seed + s, 3)); Volume.Cell n20 = nz.at(20, -.35, .05), n21 = nz.at(21, -.3, .1), n22 = nz.at(22, -.2, .2), n23 = nz.at(23, .1, .3);
        I.woods(p.wet, .045, LargeKit.t().where((x, z, c) -> Q[c] == 1 ? n20.at(x, z, c) : 0).gap(4).lo(3)); I.woods(p.hill, .045, LargeKit.t().where((x, z, c) -> Q[c] == 3 || Q[c] == 0 ? n21.at(x, z, c) : 0).hi((int) (p.snow == p.snow ? p.snow : 62) + 4).slope(1.15), 22, 0); I.woods(p.dry, .006, LargeKit.t().where((x, z, c) -> Q[c] == 2 ? 1 : 0).gap(5)); I.woods(p.high, .035, LargeKit.t().where((x, z, c) -> Q[c] == 4 ? n22.at(x, z, c) : 0).gap(4));
        I.woods("mangrove", .03, LargeKit.t().where((x, z, c) -> Q[c] == 6 ? 1 : 0).gap(4).lo(1)); I.woods(p.wet, .004, LargeKit.t().where((x, z, c) -> Q[c] == 5 ? 1 : 0).gap(6)); I.woods("bush", .006, LargeKit.t().lo(3).gap(1).slope(1.3).hi(50)); I.scatter(FLOWERS, .05, Opt.o().where((x, z, c) -> Q[c] == 5 ? n23.at(x, z, c) : 0).on(GRASS)); I.reef(.012);
        // built: landing pier, a bridge where the road meets the river, waystone, tarn shrine, cenote hoard
        double[] e = I.pier(c0[0], c0[1], dv[0], dv[1], 18, 4); I.raft(e[0] + dv[0] * 8, e[1] + dv[1] * 8); I.hut(c0[0] - dv[0] * 3, c0[1] - dv[1] * 3, 7, 9, PLANKS_DARK, PLANKS, BRICK, false);
        double[][] L = R.lines.get(0); int j = (int) (L.length * .55); double[] q = L[j], tt = unit(L[j + 6][0] - L[j - 6][0], L[j + 6][1] - L[j - 6][1]); I.bridgeDeck(v(q[0] + tt[1] * 8, q[1] - tt[0] * 8), v(q[0] - tt[1] * 8, q[1] + tt[0] * 8), 2, PLANKS_DARK, LOG_DARK, 3);
        I.henge(pas[0], pas[1], 7, 8, slate ? BRICK_DEEP : BRICK_MOSSY, 5, LANTERN, .25); I.cairn(cr[0], cr[1], 1); I.flood(); I.ball(ce[0], 0, ce[1], 3.5, MOSS, 1.6); I.litChest(ce[0], 2, ce[1], "secret");
        int[] hd = where(I, (x, z, c) -> ex[c] > .7 && h[c] > 9 && d[c] > 5 && d[c] < 12 && hypot(A[c] - mu, B[c] - dl) > 90); double[] lt = null; if (hd.length > 0) { lt = xz(I, hd[r.integers(hd.length)]); I.tower(lt[0], lt[1], 3.6, 15, red ? TERRACOTTA_WHITE : QUARTZ, LANTERN, 0, COPPER); }
        double[] del = Fr.w(mu, dl); I.label(e[0], e[1], "Landing: sheltered bay"); I.label(vp[0], vp[1], "Village plain"); I.label(q[0], q[1], "River bridge"); I.label(del[0], del[1], "Delta"); I.label(pas[0], pas[1], "Payoff: tarn and stone ring"); I.label(ce[0], ce[1], "Secret: sunken pool", 8); I.label(lead[0], lead[1], "Lead summit"); if (lt != null) I.label(lt[0], lt[1], "Lighthouse");
        I.view(Fr.yaw(r.uniform(-40, 40)), 33, p.light, .95);
        return I;
    }
    private interface Nz { Volume.Cell at(int s, double a, double b); }
}
