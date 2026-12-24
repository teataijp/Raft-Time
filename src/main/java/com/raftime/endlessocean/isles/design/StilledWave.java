package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.*;

/** The Stilled Wave: a breaker of lava that froze in the act of curling over; ships land inside the curl. Port of nether.py stilled_wave. */
public final class StilledWave implements Blueprint {
    private record P(String n, Mat a, Mat b, Mat c, Mat ember, Mat top, Mat foam) {}
    private static final P[] PAL = {new P("Obsidian and ember", OBSIDIAN, BLACKSTONE, BASALT, MAGMA, CRIMSON, TUFF), new P("Red slag", BRICK_RED, NETHERRACK, TERRACOTTA_BROWN, MAGMA, CRIMSON, TERRACOTTA_WHITE), new P("Soul glass", DEEPSLATE, OBSIDIAN, BASALT, SOUL_FIRE, WARPED, CALCITE)};
    private static final double SCALE = .88;

    @Override public Volume build(long seed) {
        final int n = 230; NetherKit I = new NetherKit(n, 130, seed, 16); Rng r = I.r; P A = PAL[mod((int) seed - 1, 3)]; I.pal = A.n; final int hand = I.hand = r.choice(-1, 1), S = I.sea, ny = I.ny; double face = I.face; double[] U = I.U, W = I.edit(I.W, (v, x, z, c) -> v * hand);
        double L = r.uniform(88, 98), Hm = r.uniform(80, 94) * SCALE, bow = r.uniform(.0012, .0024), pk = r.uniform(26, 44), we = pk + r.uniform(8, 14), tp = r.uniform(1.5, 2.0), rib = r.uniform(4.5, 6), drop = r.uniform(.56, .66); long sd = seed + 7;
        // back of the wave: long ripples, a shelf at the rear
        double[] u = I.field((x, z, c) -> U[c] + bow * W[c] * W[c] * 1.1 - 8);
        double[] h = I.field((x, z, c) -> {
            double w = W[c], t = w > pk ? 0 : (pk - w) / (L + pk), Hw = .01 + sm(we + 3, we - 1, w + 4 * fbm(U[c] / 9, 0, seed + 31, 3)) * Hm * Math.pow(clip(1 - Math.pow(t, tp), 0, 1), .95) * (1 + .06 * fbm(w / 11, 0, sd, 2)), ub = -u[c], bk = clip(1 - ub / (20 + Hw * .95), 0, 1), fl = 3 + 1.8 * fbm(x / 14, z / 14, seed + 5, 3), v = fl;
            if (ub > 0) v = Math.max(fl, (Hw - 1) * Math.pow(bk, 1.55) + (3 + 2.2 * fbm(x / 18, z / 18, seed + 2, 3)) + 2.2 * Math.sin(ub / 6.5 + 2.5 * fbm(x / 30, z / 30, seed + 3, 2)) * sm(0, 20, ub) * bk);
            v = -14 + (v + 14) * sm(1.02, .94, hypot((U[c] + 18) / 80, w / 98) + .12 * fbm(x / 22, z / 22, seed + 4, 3)); double bay = sm(38, 48, u[c] - 10 * fbm(x / 16, z / 16, seed + 6, 2) + .0009 * w * w); return v * (1 - bay) - 14 * bay; });
        double[] ry = I.xz(-62, hand * (pk * .3 + 6)); I.flat(h, ry[0], ry[1], 18, 8, 12); I.land(h, A.b, .9, 13, 8, 13);
        // the breaking crest, solved column by column: top skin, barrel, fingers of the falling lip
        int k1 = Math.min(ny, (int) (Hm * 1.12 + S) + 1);
        for (int c = 0; c < I.n2; c++) {
            double uu = u[c], w = W[c], t = w > pk ? 0 : (pk - w) / (L + pk), w1 = fbm(w / 11, 0, sd, 2), H = Hm * Math.pow(clip(1 - Math.pow(t, tp), 0, 1), .95) * (1 + .06 * w1) + .01; if (H < 5 || uu < -34) continue; double fin = .5 + .5 * Math.sin(w / rib + 3 * fbm(w / 19, 0, sd + 3, 2)), reach = H * (.74 + .10 * w1 + .12 * fin * fin); if (uu > reach) continue;
            double lip = H * (drop + .15 * (1 - fin) + .05 * w1), out = uu < 0 ? H * Math.pow(clip(1 + uu / (20 + H * .95), 0, 1), 1.55) : lip + (H - lip) * Math.sqrt(clip(1 - Math.pow(Math.abs(clip(uu / reach, -1, 1)), 2.3), 0, 1)), bu = reach * .34, bv = H * .39, rv = H * .45 + .8 * fin, wv = fbm(uu / 14, w / 14, sd + 22, 2); boolean foam = uu > reach * (.90 + .06 * fin);
            for (int y = Math.max(0, S - 6); y < k1; y++) {
                double Y = y - S + .5, ru = reach * .58 + 1.2 * Math.sin(Y / 3.1 + fin); if (Y >= out && Y <= 5) continue; double q = hypot((uu - bu) / ru, (Y - bv) / rv), flow = 1.1 * Math.sin(2.2 * Math.atan2(Y - bv, uu - bu) * 4 + w / 3.4 + 4 * fbm(w / 16, Y / 20, sd + 9, 2)), inn = (q - 1) * Math.min(ru, rv) + flow * .8;
                boolean rock = Y < out && inn > 0 && !(uu > bu && Y < lip - 2 * fin) && w - we - 4 * fbm(uu / 8, Y / 8, sd + 20, 3) < 0; Mat m = rock ? A.a : null; if (H > 6 && uu < bu + 3 && Y > 5 && inn < 0) m = AIR;
                if (rock) { if (Math.sin(q * 24 + 1.5 * wv) > .25) m = A.c; if (Math.abs(Math.sin(q * 12 + .75 * wv + .8)) < .10 && w > we - 7 && uu > -20) m = A.ember; if (foam) m = A.foam; }
                if (m != null) I.set(c, y, m);
            }
        }
        // the inland cut: the back of the wave shows the skins it froze in, one behind the other, with embers between
        for (int c = 0; c < I.n2; c++) if (W[c] > we - 14 && u[c] < 4 && h[c] > 6) { double e = 1.2 * fbm(I.X[c] / 9, I.Z[c] / 9, sd + 40, 3); for (int y = S + 2; y < h[c] + S + 3 && y < ny; y++) if (I.is(c, y, A.b)) { double d = (h[c] + S - y) * .62 + 2.4 * e + 1.1 * fbm(W[c] / 5, y / 6., sd + 41, 2), k = Math.sin(d); if (k > .35) I.set(c, y, A.c); else if (k > .22 && fbm(u[c] / 8, y / 8., sd + 42, 2) > .1) I.set(c, y, A.ember); else if (k < -.75) I.set(c, y, A.a); } }
        I.clean();
        // ember seams that still glow in the glass, strongest inside the curl
        for (int c = 0; c < I.n2; c++) if (u[c] > -14) { int x = c % n, z = c / n; for (int y = S + 3; y < ny; y++) { int m = I.get(c, y); if (m != A.a.id && m != A.b.id || !(I.get(c, y - 1) == 0 || x > 0 && I.get(c - 1, y) == 0 || x < n - 1 && I.get(c + 1, y) == 0 || z > 0 && I.get(c - n, y) == 0 || z < n - 1 && I.get(c + n, y) == 0)) continue;
            double yy = y - S, w = W[c]; if (Math.abs(fbm((w + 3.2 * Math.sin(yy / 8. + w / 17)) / 12, yy / 60., seed + 11, 2)) < (yy < Hm * .55 ? .042 : .018) && fbm(w / 20, yy / 14., seed + 12, 2) > -.15) I.set(c, y, A.ember); } }
        int[] f0 = I.floor(); double[] n1 = I.noise(15, seed + 13, 3);
        I.skin(I.lay(I.lay(I.lay(I.ids(A.c), A.top, (x, z, c) -> u[c] < -26 - 10 * n1[c] && n1[c] > -.35), GRAVEL, (x, z, c) -> n1[c] > .35 && f0[c] - S + 1 < 9), BLACKSTONE, (x, z, c) -> n1[c] < -.5), I.skinned().under(A.b).depth(1).slope(1.3).where((x, z, c) -> u[c] < -14 || f0[c] - S + 1 < 12 ? 1 : 0));
        for (int i = 0, k = r.integers(9, 15); i < k; i++) { double[] o = I.xz(r.uniform(-30, 34), hand * (we + r.uniform(5, 26))); double q = r.uniform(1.5, 5); int y = I.at(o); if (y > 1) I.ball(o[0], y + q * .2, o[1], q, i % 2 != 0 ? A.a : A.b, q, false); }
        // the floor under the curl
        for (int c = 0; c < I.n2; c++) if (u[c] > -6 && u[c] < 40 && h[c] > 1) { int y = (int) Math.rint(h[c]) + S - 1; if (I.get(c, y) != 0) I.set(c, y, n1[c] > .1 ? GRAVEL : SOUL_SAND); }
        I.flood(); I.glow(.07, 5); double ca = Math.cos(face), sa = Math.sin(face);
        for (int i = 0, k = r.integers(8, 13); i < k; i++) { double w = r.uniform(-.75, .75) * L; double[] o = I.xz(r.uniform(44, 70) - bow * w * w, hand * w); double g = r.uniform(3, 13), R = r.uniform(1.6, 3.6); if (Math.abs(w - pk) > 24) I.tube(new double[][]{{o[0], -8, o[1]}, {o[0] + ca * g * .2, g * .6, o[1] + sa * g * .2}, {o[0] + ca * g * .55, g, o[1] + sa * g * .55}}, new double[]{R, R * .7, .5}, A.a); } // frozen spray
        double b2 = bow * pk * pk; double[][] way = {I.xz(38 - b2, hand * pk), I.xz(24 - b2, hand * pk), I.xz(14, hand * (we + 13)), I.xz(-20, hand * (we + 17)), I.xz(-46, hand * (we + 8)), ry, I.xz(-36, hand * (pk + 6)), I.xz(-14 - b2, hand * pk)}; I.path(spline(way, 6), 3, SOUL_SAND); double[] pd = I.seg(way).d();
        I.forest(A.top == WARPED ? "warped" : "crimson", .022, Opt.o().where((x, z, c) -> pd[c] > 3 && hypot(x - ry[0], z - ry[1]) > 16 && u[c] < -20 ? 1 : 0).on(A.top).lo(3).hi(26).size(.7, 1.2));
        for (int i = 0; i < 9; i++) { double w = pk + (i - 4) * 13; double[] o = I.xz(8 - bow * w * w + r.uniform(-3, 3), hand * w); int y = (int) I.samp(h, o[0], o[1]); if (y > 1) { I.put(o[0], y, o[1], BLACKSTONE); I.put(o[0], y + 1, o[1], A.ember == SOUL_FIRE ? SOUL_FIRE : SHROOMLIGHT); } }
        double b3 = bow * (pk - 22) * (pk - 22); double[] hh = I.xz(-9 - b3, hand * (pk - 22)), en = I.xz(6 - b3, hand * (pk - 22)); I.tube(new double[][]{{en[0], 5, en[1]}, {hh[0], 6, hh[1]}}, new double[]{2.2, 6}, null); I.chestOn(hh[0], 4, hh[1], "secret"); I.secret(hh[0], 2, hh[1]);
        I.pier(I.xz(34 - b2, hand * pk), face, 18); I.label(I.xz(38 - b2, hand * pk), "Landing under the curl", 2); I.label(I.xz(10, hand * pk), "The breaking crest", Hm * .8); I.label(I.xz(-14, hand * (we + 16)), "Round the broken end"); I.label(ry, "Back shelf (building ground)"); I.label(I.xz(-14 - b2, hand * pk), "Crest walk", Hm * .9); I.label(hh, "Secret: ember pocket", 5);
        // the crest walk: to and fro up the ripples of the back
        double[][] zz = {{-62, pk * .3 + 6}, {-60, -16}, {-54, -36}, {-46, -20}, {-41, 6}, {-36, pk - 6}, {-30, 8}, {-26, -16}, {-20, 2}, {-15, pk - 10}, {-8, pk - 4}}, bp = new double[zz.length][]; for (int i = 0; i < zz.length; i++) bp[i] = I.xz(zz[i][0] - bow * zz[i][1] * zz[i][1] * 1.1 + 8, hand * zz[i][1]); bp[0] = ry;
        double[] pe = bp[bp.length - 1]; double[][] up = I.climb(h, bp, 8, Math.min(I.at(pe), TOP - 6), .55); I.trail(up, 3.2, GRAVEL, A.b, 2); int ty = I.at(pe); I.chest(pe[0], ty, pe[1], "main");
        double[] st = way[1]; I.landing(way[0][0], way[0][1], 9); I.site(ry[0], ry[1], 18); I.climate(A.top == WARPED ? BLUE : WASTES); I.mustWalk("landing to the back shelf", st[0], st[1], ry[0], ry[1], 8); I.mustWalk("landing to the crest", st[0], st[1], pe[0], ty, pe[1], 4); I.mustWalk("landing to the ember pocket", st[0], st[1], hh[0], 2, hh[1], 5); I.mustSail("under the curl", way[0][0], way[0][1], 14); I.finish();
        return I;
    }
}
