package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.Big.*;

/** Spiral Arms: two or three long ridges that curl out of a peak and hold a harbour between them. Port of large.py spiral_arms. */
public final class SpiralArms implements Blueprint {
    private record P(String n, String rock, Mat g, Mat g2, String[] t, String[] low, Mat led, Mat roof, double snow, double temp, double humid) {}
    private static final double NO = Double.NaN;
    private static final P[] PAL = {
        new P("tropic", "basalt", GRASS_LUSH, MOSS, new String[]{"jungle", "palm"}, new String[]{"palm"}, GRASS_LUSH, PLANKS_DARK, NO, .46, .6), new P("autumn", "grey", GRASS, GRASS_DRY, new String[]{"autumn", "gold", "oak"}, new String[]{"birch", "autumn"}, MOSS, PLANKS_RED, NO, -.1, .1),
        new P("north", "slate", GRASS_COLD, PODZOL, new String[]{"pine"}, new String[]{"pine"}, SNOW, PLANKS_DARK, 52, -.42, .3), new P("orchard", "chalk", GRASS_CHERRY, GRASS, new String[]{"cherry", "birch", "cherry"}, new String[]{"cherry", "oak"}, GRASS_CHERRY, PLANKS_RED, NO, 0, -.2)};

    @Override public Volume build(long seed) {
        final int n = 360; LargeKit I = new LargeKit(n, 24 + 96, seed, 24); Rng r = I.r; LargeKit.Frame Fr = I.new Frame(); P p = PAL[mod((int) seed, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; if (p.n.equals("orchard")) { I.relief = .7; I.variant = 1; }
        int k = r.random() < .55 ? 3 : 2; double turn = (k == 2 ? r.uniform(.72, .84) : r.uniform(.50, .60)) * 2 * Math.PI, ra = r.uniform(31, 35), rb = r.uniform(130, 140), b = Math.log(rb / ra) / turn; double[] wx = I.field((x, z, c) -> 10 * fbm(x / 40, z / 40, seed + 1, 3)), wz = I.field((x, z, c) -> 10 * fbm(x / 40, z / 40, seed + 2, 3)); Fr.wx = wx; Fr.wz = wz;
        double[] A = I.field((x, z, c) -> Fr.U[c] + wx[c]), B = I.field((x, z, c) -> Fr.V[c] + wz[c]), rad = I.field((x, z, c) -> hypot(A[c], B[c])), th = I.field((x, z, c) -> Math.atan2(B[c], A[c])), h = full(I.n2, -99); double Hp = r.uniform(70, 80); double[] Q = new double[k], J = new double[k];
        for (int j = 0; j < k; j++) {
            double q0 = Q[j] = j / (double) k * 2 * Math.PI + r.uniform(-.12, .12), tj = J[j] = turn * (j == 0 ? 1 : r.uniform(.80, 1.0)), wk = r.uniform(.92, 1.1) * (k == 2 ? 1 : .86), ok = r.uniform(.9, 1.1), c0 = r.uniform(34, 40), c1 = r.uniform(9, 13); double[] t = linspace(-.5, tj, 46); double[][] pts = new double[46][];
            for (int i = 0; i < 46; i++) { double R = ra * Math.exp(b * t[i]); pts[i] = v(R * Math.cos(q0 + t[i]), R * Math.sin(q0 + t[i])); } Near N = new Near(); int id = j;
            I.edit(h, (v, x, z, c) -> {
                seg(A[c], B[c], pts, N); double d = N.d, s = clip((N.t * (tj + .5) - .5) / tj, 0, 1); if (d > 24) return v; double phi = mod(th[c] - q0, TAU), e0 = rad[c] - ra * Math.exp(b * phi), e1 = rad[c] - ra * Math.exp(b * (phi + TAU)), sd = d * Math.signum(Math.abs(e1) < Math.abs(e0) ? e1 : e0);
                double wi = (18 - 7 * Math.pow(s, 1.2)) * wk * (1 + .22 * fbm(x / 26, z / 26, seed + 10 + id, 2)), wo = (12 - 6 * s) * ok, bay = 5 * sm(.1, .6, fbm(x / 22, z / 22, seed + 14 + id, 2)), o = wo - sd, i = wi - bay + sd, inn = Math.min(o, i); if (s >= .995) inn = Math.min(inn, 9 - d); if (inn <= 0) return v;
                double crest = (c0 * Math.pow(1 - s, 1.25) + c1 * (1 - s * s * s)) * (1 + .30 * fbm(x / 20, z / 20, seed + 20 + id, 3)); return Math.max(v, 1 + crest * Math.pow(clip(i / (wi + wo * .45), 0, 1), 1.35) * sm(-.5, 2.5 + 4 * s, o)); });
        }
        // the peak carries the same curl up to its summit
        double cr = r.uniform(41, 45); I.edit(h, (v, x, z, c) -> { double cone = clip(1 - rad[c] / cr, 0, 1); if (cone > 0) { double sw = .5 + .5 * Math.cos(k * (th[c] - Math.log(Math.max(rad[c], 4) / ra) / b)); v = Math.max(v, 2 + (Hp - 4) * Math.pow(cone, 1.22) * (.80 + .20 * sw) + 9 * (sw - .35) * sm(0, .25, cone) * sm(1., .7, cone) + 3 * fbm(x / 9, z / 9, seed + 30, 3) * cone); } return v > -50 ? Math.max(v, .7) : v; });
        double[] D = I.edt((x, z, c) -> h[c] <= 0), sb = I.seabed(I.field((x, z, c) -> -D[c]), 22, 13); I.edit(h, (v, x, z, c) -> { if (v > 0) return v; double har = sm(rb * 1.02, rb * .62, rad[c]); return Math.max(sb[c], -(2.0 + 9 * sm(0, 13, D[c]))) * har + sb[c] * (1 - har); });
        set(h, I.grow(h, I.field((x, z, c) -> .9 * clip(h[c] / Hp, 0, 1)), full(I.n2, .035), full(I.n2, 1.9), 14, 1.2, .3, .7, 2)); I.edit(h, (v, x, z, c) -> { double q = rad[c] + 1.5 * fbm(x / 6, z / 6, seed + 31, 2); return v <= 0 || q > 24 ? v : q < 5 ? Hp * .96 - 6.5 : Math.max(v, Hp * .96 - 6.5 - 2.1 * (q - 5)); }); // a small level top for the cairn
        Arm pt = (j, s, off) -> { double t = Q[j] + J[j] * s, R = ra * Math.exp(b * J[j] * s) + off; return Fr.w(R * Math.cos(t), R * Math.sin(t)); };
        // harbour flat on the inner side of arm 0, then the walk along the crest and up the curl
        double[] fp = pt.at(1, .14, -7); set(h, I.shelf(h, fp[0], fp[1], 23, r.uniform(15, 18), 4.)); double hs = k == 2 ? .60 : .70; double[] hb = pt.at(0, hs, -7); double[][] chn = new double[12][]; double[] ls = linspace(hs - .02, 1.3, 12); for (int i = 0; i < 12; i++) { double t = Q[0] + J[0] * ls[i], R = ra * Math.exp(b * J[0] * ls[i] - b * Math.PI / k * .92); chn[i] = v(R * Math.cos(t), R * Math.sin(t)); }
        double[] dc = I.seg(A, B, chn).d(); I.edit(h, (v, x, z, c) -> dc[c] < 8.5 ? Math.min(v, -4.5) : v); double[] pd = I.pad(h, hb[0], hb[1], 12, 3.2, 6); I.edit(h, (v, x, z, c) -> dc[c] > 9 ? pd[c] : v); double[] tip = pt.at(0, .93, -1); double[][] cur = new double[5][]; double[] cR = {30, 22, 15, 9, 3.5}; for (int i = 0; i < 5; i++) { double t = Q[0] + Math.log(cR[i] / ra) / b; cur[i] = Fr.w(cR[i] * Math.cos(t), cR[i] * Math.sin(t)); }
        LargeKit.Trail t1 = I.trail(h, new double[][]{tip, pt.at(0, (hs + .93) / 2, -3), hb, pt.at(0, .28, -2), pt.at(0, .08, -1), cur[0]}, 3, 3, 9, .8, null, 1.6), t2 = I.trail(t1.h(), cur, 3, 1.2, 9, 1.15, null, 2.5); set(h, t2.h());
        I.build(h, p.rock, new LargeKit.Rock().amp(3.0).trails(t1.d(), t2.d(), I.field((x, z, c) -> Math.max(rad[c] - 4, 0))).dip(.06).notch(3.));
        // secret: a water cave at the root of the last arm that runs under the peak
        double R0 = 999, co = 0, si = 0; for (double a : linspace(0, 6.28, 72)) { double c = Math.cos(a), s = Math.sin(a), R = 999; for (int q = 24; q < 110; q++) if (h[I.lcell(c * q, s * q)] < -1.5 && h[I.lcell(c * (q + 5), s * (q + 5))] < -1.5) { R = q; break; } if (R < R0) { R0 = R; co = c; si = s; } }
        double cx = co * 13, cz = si * 13, w1x = co * (R0 + 4), w1z = si * (R0 + 4), qm = (R0 + 13) / 2; I.tube(new double[][]{{w1x, 1.2, w1z}, {co * qm - si * 4, 1.5, si * qm + co * 4}, {cx, 3, cz}}, v(4, 3.6, 6), null); I.ball(cx, 3, cz, 11, null, 8); I.tidy();
        I.dress(I.two(p.g, p.g2), new LargeKit.Dress().trails(t1.d(), t2.d()).ledge(p.led).snow(p.snow)); I.flood(); road(I, t1.line(), 1.6, PATH, STONE); road(I, t2.line(), 1.6, PATH, STONE); I.ball(cx, 0, cz, 5, GRAVEL, 1.6); I.litChest(cx, 2, cz, "secret"); for (double a : arange(0, 6.2, .5)) I.put(cx + Math.cos(a) * 8, 5 + (int) (2 * Math.sin(3 * a)), cz + Math.sin(a) * 8, AMETHYST);
        // harbour: three huts, a pier, moored rafts; lighthouse on the tip; ring at the summit
        I.clear(hb[0], hb[1], 13); double[] io = unit(-hb[0], -hb[1]), e = I.pier(hb[0], hb[1], io[0], io[1], 13, 4); double sx = -io[1], sz = io[0]; for (int s = -1; s < 2; s += 2) I.raft(e[0] - io[0] * 5 + sx * 7 * s, e[1] - io[1] * 5 + sz * 7 * s);
        for (int t : new int[]{-11, 0, 11}) { double q = t != 0 ? 3 : 6, a = hb[0] + sx * t - io[0] * q, c = hb[1] + sz * t - io[1] * q; if (I.at(a, c) > 1) { double[] w = Works.hut(I, a, c, io[0], io[1], p.roof, PLANKS, BRICK); if (t == 0) I.chest(w[0], (int) w[1], w[2], "side"); } }
        double[] lt = Works.tower(I, tip[0], tip[1], 3.4, 15, p.rock.equals("chalk") ? QUARTZ : BRICK, Works.Top.LIGHT, 0, COPPER, hb[0] - tip[0], hb[1] - tip[1]); I.chest(lt[0], (int) lt[1], lt[2], "side"); I.clear(tip[0], tip[1], 8); int ct = argmin(rad); final double sa = I.X[ct], sc = I.Z[ct]; final int sy = I.at(sa, sc); I.cairn(sa, sc, 1); double[] o = pt.at(1, .9, 0); final int oy = I.at(o[0], o[1]); double[] ow = Works.tower(I, o[0], o[1], 2.8, 7, BRICK_MOSSY, Works.Top.BARE, .3, null, -o[0], -o[1]); I.chest(ow[0], (int) ow[1], ow[2], "side");
        I.woods(p.low, .03, LargeKit.t().hi(12).lo(2), 6, .4); I.woods(p.t, .06, LargeKit.t().lo(7).hi(58).slope(1.5), 6, .4); I.woods("bush", .02, LargeKit.t().slope(1.6).gap(1)); I.scatter(FLOWERS, .03, Opt.o().where((x, z, c) -> sm(.1, .3, fbm(x / 12, z / 12, seed + 50))).lo(3).on(p.g, p.g2)); I.reef(.05, p.snow != p.snow);
        I.boulders(14, I.mask((x, z, c) -> D[c] > 1 && D[c] < 9 && rad[c] > rb * .5), p.rock.equals("basalt") ? new Mat[]{BASALT} : new Mat[]{STONE, ANDESITE}, 1.2, 3);
        draft(I); double[] cw = pt.at(0, .28, -2); I.label(tip[0], tip[1], "Lighthouse on the arm tip"); I.label(e[0], e[1], "Landing: harbour pier"); I.label(cw[0], cw[1], "Crest walk"); I.label(cur[1][0], cur[1][1], "The curl climbs the peak"); I.label(sa, sc, "Payoff: summit cairn"); I.label(w1x, w1z, "Secret: cave under the peak", 2); I.label(o[0], o[1], "Ruined watch post"); I.label(fp[0], fp[1], "Level shoulder");
        I.view(Fr.yaw(Math.toDegrees(Q[0] + J[0] * .8) + r.uniform(-15, 15)), 32, "morning", .94);
        double mx = sa + 2.5, mz = sc; I.chest(mx, I.at(mx, mz), mz, "main"); I.landing(e[0], e[1], 8); I.secret(cx, 2, cz); Works.keep(I, cx, 0, cz, 9, 8); sites(I, null, 4, 12, List.of(fp));
        I.mustSail("into the harbour", e[0], e[1], 10); I.mustWalk("landing to the summit", e[0], e[1], sa, sy, sc, 5); I.mustWalk("landing to the lighthouse", e[0], e[1], tip[0], I.at(tip[0], tip[1] + 6), tip[1], 8); I.mustWalk("swim into the cave", e[0], e[1], cx, 2, cz, 4);
        return I;
    }
    private interface Arm { double[] at(int j, double s, double off); }
}
