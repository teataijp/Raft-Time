package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.*;

/** The Rift: one island torn in two whose walls would still fit together, a lava head pool falling into the gorge, strands of rock across it. Port of nether.py the_rift. */
public final class TheRift implements Blueprint {
    private record P(String n, Mat a, Mat b, Mat ra, Mat rb) {}
    private static final P[] PAL = {new P("Crimson against warped", CRIMSON, WARPED, NETHERRACK, NETHERRACK), new P("Crimson against soul sand", CRIMSON, SOUL_SAND, NETHERRACK, DEEPSLATE), new P("Warped against basalt", WARPED, BASALT, NETHERRACK, BLACKSTONE)};
    private static boolean plant(Mat m) { return m == CRIMSON || m == WARPED; }

    @Override public Volume build(long seed) {
        final int n = 250; NetherKit I = new NetherKit(n, 125, seed, 16); Rng r = I.r; P A = PAL[mod((int) seed - 1, 3)]; I.pal = A.n; double[] U = I.U, W = I.W, pp = r.uniform(0, TAU, 2); int S = I.sea;
        double amp = r.uniform(7, 12), r1 = r.uniform(28, 38); java.util.function.DoubleUnaryOperator C = u -> amp * .55 * Math.sin(u / r1 + pp[0]) + 2.5 * Math.sin(u / 13 + pp[1]); // gentle enough that the head falls are seen from the mouth
        boolean[] hi = I.mask((x, z, c) -> W[c] - C.applyAsDouble(U[c]) > 0); double[] ad = I.field((x, z, c) -> Math.abs(W[c] - C.applyAsDouble(U[c])));
        double sh = r.uniform(7, 14) * r.choice(-1, 1); double[] gw = I.field((x, z, c) -> 9 + (U[c] > -40 ? sm(-40, 95, U[c]) * 13 : 0) + 1.6 * fbm(U[c] / 7, 0, seed + 3, 2)); double wa = r.uniform(78, 90), wb = r.uniform(68, 80);
        double[] q = I.field((x, z, c) -> hypot((U[c] + (hi[c] ? sh : -sh) + 10 * fbm(x / 32, z / 32, seed + 1, 3)) / 96, (Math.abs(W[c]) - 6 + 9 * fbm(x / 30, z / 30, seed + 2, 3)) / (hi[c] ? wa : wb)) + .12 * fbm(x / 22, z / 22, seed + 4, 3)); double HA = r.uniform(50, 62), HB = r.uniform(36, 46), st = 9;
        double[] h = I.field((x, z, c) -> { double e = U[c] + 18, env = Math.pow(clip(1 - e * e / (105. * 105), 0, 1), .6), v = (5 + (hi[c] ? HA : HB) * Math.exp(-Math.pow(ad[c] / (hi[c] ? 30 : 36), 1.6)) * env + 6 * fbm(x / 24, z / 24, seed + 5, 3)) / st, fl = Math.floor(v); v = st * (fl + sm(.45, 1, v - fl)) * .75 + v * st * .25; return -14 + (Math.max(v, 4 + 2 * fbm(x / 15, z / 15, seed + 6, 2)) + 14) * sm(1.04, .93, q[c]); });
        double hd = r.uniform(26, 31), uh = -46 + r.uniform(-6, 6); I.edit(h, (v, x, z, c) -> { double fl = U[c] < uh ? hd + 2 * fbm(x / 9, z / 9, seed + 7, 2) : -12; return q[c] < 1 || U[c] > uh ? Math.min(v, fl + sm(gw[c], gw[c] + 2.2, ad[c]) * (v - fl)) : v; });
        // shelves, and the climb behind the lower lip
        double[] sa = I.xz(8, 58), sb = I.xz(20, -56); I.flat(h, sa[0], sa[1], 17, 6, 10); I.flat(h, sb[0], sb[1], 17, 6, 10); double[][] way = {p3(I.xz(66, -34), 3), p3(sb, 6), p3(I.xz(-14, -58), 12), p3(I.xz(-34, -44), 22), p3(I.xz(-20, C.applyAsDouble(-20) - 22), HB * .80), p3(I.xz(6, C.applyAsDouble(6) - 16), HB * .85)}; I.road(h, way, 4, 4);
        I.land(h, A.ra, 1.2, 13, 8, 13); if (A.rb != A.ra) I.paint((c, y, m) -> m == A.ra.id && !hi[c] ? A.rb : null); I.bands(A.ra, 4, b(NETHERRACK, 5), b(BRICK_RED, 1), b(NETHERRACK, 4), b(BLACKSTONE, 2), b(CRIMSON, 1)); if (A.rb != NETHERRACK) I.bands(A.rb, 4, b(A.rb, 4), b(NETHERRACK, 2), b(A.rb, 5), b(BLACKSTONE, 1));
        I.clean(); double[] n1 = I.noise(15, seed + 12, 3); I.skin(I.lay(I.lay(I.lay(I.ids(A.b), A.a, (x, z, c) -> hi[c]), NETHERRACK, (x, z, c) -> n1[c] > .45), BLACKSTONE, (x, z, c) -> n1[c] < -.5), I.skinned(CRIMSON).slope(1.5));
        // lava: head pool, falls, gorge floor
        int H0 = S + (int) hd; for (int c = 0; c < I.n2; c++) if (ad[c] < gw[c] * .62 && U[c] < uh + 1 && U[c] > uh - 26 && q[c] < 1) for (int y = -2; y < 3; y++) I.set(c, H0 + y, y < 0 ? LAVA : AIR);
        double cf = Math.cos(I.face), sf = Math.sin(I.face), gm = sum(gw) / I.n2; for (double o : arange(-1, 1.01, .5)) for (int e = 0; e < 2; e++) { double[] p = I.xz(uh + 1.5 + e, C.applyAsDouble(uh) + o * gm * .42); I.waterfall(p[0], p[1], hd - 1 - e * 2, cf, sf, 3, null, -2); }
        I.flood(); I.glow(MAGMA, .13, (x, z, c) -> ad[c] < gw[c] + 5 ? 1 : 0, 0, 22); I.glow(.05, 5);
        // stretched strands of rock still joining the halves
        int ns = r.integers(7, 11); double[] us = linspace(uh + 16, 58, ns), ju = r.uniform(-4, 4, ns), t = linspace(0, 1, 15), best = null; boolean snapped = false; Mat ma = A.a == CRIMSON ? CRIMSON_STEM : NETHERRACK, mb = A.b == WARPED ? WARPED_STEM : A.rb;
        for (int i = 0; i < ns; i++) {
            double u0 = us[i] + ju[i], g = 9 + sm(-40, 95, u0) * 13, du = 2 * sh * .35, c0 = C.applyAsDouble(u0); double[] la = I.xz(u0 + du, c0 + g + 3), lb = I.xz(u0 - du, c0 - g - 3); double y1 = Math.min(I.at(la), I.at(lb)) * r.uniform(.45, .97); if (y1 < 12) continue;
            double thin = r.uniform(.9, 1.9), rk = r.uniform(3, 4.6), tw = r.uniform(-3, 3), sag = r.uniform(3, 9); double[] R = new double[15]; double[][] p = new double[15][]; for (int k = 0; k < 15; k++) { double e = 2 * t[k] - 1; R[k] = thin + rk * Math.pow(Math.abs(e), 2.2); p[k] = new double[]{la[0] + (lb[0] - la[0]) * t[k], y1 - 2 + tw * e - sag * 4 * t[k] * (1 - t[k]) * .6, la[1] + (lb[1] - la[1]) * t[k]}; }
            boolean snap = r.random() < .3 && best != null && !snapped && i < ns - 2; snapped = snap;
            for (int e = 0; e < (snap ? 2 : 1); e++) { int a = snap && e == 1 ? 9 : 0, b = snap && e == 0 ? 5 : 15, m = b - a, half = m / 2; double[][] Q = Arrays.copyOfRange(p, a, b); double[] RR = Arrays.copyOfRange(R, a, b); if (snap) { for (int k = 0; k < m; k++) { double d = (a == 0 ? k : m - 1 - k) / (double) (m - 1); Q[k][1] -= d * d * 7; } RR[a == 0 ? m - 1 : 0] = .6; }
                I.tube(Arrays.copyOfRange(Q, 0, half + 1), Arrays.copyOfRange(RR, 0, half + 1), a == 0 ? ma : mb, false); I.tube(Arrays.copyOfRange(Q, half, m), Arrays.copyOfRange(RR, half, m), a > 0 || !snap ? mb : ma, false); }
            if (!snap && (best == null || thin > best[0])) best = new double[]{thin, (la[0] + lb[0]) / 2, (la[1] + lb[1]) / 2, y1 - 6};
        }
        double[][] pts = xy(way); I.path(spline(pts, 6), 3, GRAVEL); double[] pd = I.seg(pts).d(), den = I.field((x, z, c) -> pd[c] > 3 && hypot(x - sa[0], z - sa[1]) > 14 && hypot(x - sb[0], z - sb[1]) > 14 && ad[c] > gw[c] + 3 ? 1 : 0);
        for (int e = 0; e < 2; e++) { Mat m = e == 0 ? A.a : A.b; boolean side = e == 0; double[] w = I.field((x, z, c) -> hi[c] == side ? den[c] : 0);
            if (plant(m)) { I.forest(m == CRIMSON ? "crimson" : "warped", .03, Opt.o().where((x, z, c) -> w[c] * sm(-.25, .3, fbm(x / 24, z / 24, seed + 16, 2))).lo(4).size(.8, 1.45).on(m)); I.scatter(m == CRIMSON ? CRIMSON_CAP : WARPED_CAP, .05, Opt.o().where(w).lo(2).slope(1.4).on(m)); }
            else { I.scatter(SOUL_FIRE, .006, Opt.o().where(w).lo(3).slope(1).on(m)); I.scatter(new Mat[]{BASALT, BLACKSTONE}, .01, Opt.o().where(w).height(1, 5).slope(1.2)); } }
        for (int e = 1; e > -2; e -= 2) { Mat m = e > 0 ? A.a : A.b; if (plant(m)) for (int k = 0; k < 2; k++) { double[] p = I.xz(r.uniform(-30, 40), e * r.uniform(38, 60)); boolean red = m == CRIMSON; I.fungus(p[0], p[1], r.uniform(18, 27), r.uniform(10, 14), red ? CRIMSON_STEM : WARPED_STEM, red ? CRIMSON_CAP : WARPED_CAP, red ? WOOL_RED : PRISMARINE, 8); } }
        double[] o = I.xz(uh + 8, C.applyAsDouble(uh + 8) + 9), ex = I.xz(uh + 4, C.applyAsDouble(uh + 4) + 17); I.tube(new double[][]{{o[0], 5, o[1]}, {ex[0], 5, ex[1]}}, 3, null); I.trail(new double[][]{p3(I.xz(uh + 13, C.applyAsDouble(uh + 13) + 5), 1), p3(I.xz(uh + 8, C.applyAsDouble(uh + 8) + 10), 1), p3(ex, 2)}, 3, BLACKSTONE, BLACKSTONE, 2); I.chestOn(ex[0], 3, ex[1], "secret"); I.secret(ex[0], 2, ex[1]);
        double[] lp = I.xz(68, -36); I.pier(I.xz(74, -34), I.face, 13); I.label(lp, "Landing", 2); I.label(sb, "Lower shelf (building ground)"); I.label(I.xz(-34, -44), "Climb behind the lip"); if (best != null) I.label(best[1], best[2], "Crossing strand", (int) best[3]); I.label(I.xz(uh, C.applyAsDouble(uh)), "Head falls", hd); I.label(ex, "Secret: cave beside the falls", 4); I.label(I.xz(10, C.applyAsDouble(10) + 22), "High lip", HA * .8);
        double[] fo = I.xz(uh + 3, C.applyAsDouble(uh)); I.hook("falls", fo[0], 0, fo[1], 12);
        // a second climb, to the high lip on the other side
        double[][] up = I.climb(h, new double[][]{sa, I.xz(-22, 64), I.xz(-48, 52), I.xz(-40, C.applyAsDouble(-40) + 34), I.xz(-14, C.applyAsDouble(-14) + 30), I.xz(10, C.applyAsDouble(10) + 18)}, 7, HA * .82, .55); I.trail(up, 3.2, GRAVEL, A.ra, 2); double[] tp = up[up.length - 1], beach = way[0], lw = way[5]; int ty = I.at(tp[0], tp[1]), ly = I.at(lw[0], lw[1]); I.chest(tp[0], ty, tp[1], "main"); I.chest(lw[0], ly, lw[1], "side");
        I.landing(lp[0], lp[1], 9); I.site(sa[0], sa[1], 17); I.site(sb[0], sb[1], 17); double[] ca = I.xz(0, 50), cb = I.xz(0, -50); for (int e = 0; e < 2; e++) { Mat m = e == 0 ? A.a : A.b; double[] k = m == CRIMSON ? RED : m == WARPED ? BLUE : m == SOUL_SAND ? SOUL : DELTA, p = e == 0 ? ca : cb; I.climate(p[0], p[1], k[0], k[1], 60); }
        I.mustWalk("landing to the lower shelf", beach[0], beach[1], sb[0], sb[1], 6); I.mustWalk("landing to the lower lip", beach[0], beach[1], lw[0], ly, lw[1], 4); I.mustWalk("high shelf to the high lip", sa[0], sa[1], tp[0], ty, tp[1], 4); I.mustWalk("by boat to the cave beside the falls", beach[0], beach[1], ex[0], 2, ex[1], 4); double[] gm0 = I.xz(20, C.applyAsDouble(20)); I.mustSail("into the gorge", gm0[0], gm0[1], 6); I.finish();
        return I;
    }
}
