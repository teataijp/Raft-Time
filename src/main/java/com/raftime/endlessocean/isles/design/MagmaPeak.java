package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.*;

/** Magma Peak: a breached volcano, a burning coast on one side and one quiet harbour on the other. Its falls push ships off (hooks "falls"). Port of nether.py magma_peak. */
public final class MagmaPeak implements Blueprint {
    private record P(String n, Mat a, Mat b, Mat c, Mat top) {}
    private static final P[] PAL = {new P("Black slag", BLACKSTONE, BASALT, DEEPSLATE, CRIMSON), new P("Red cinder", NETHERRACK, TERRACOTTA_BROWN, BRICK_RED, CRIMSON), new P("Pale ash", TUFF, BASALT, GRAVEL, WARPED)};
    private static final double SCALE = .74;

    @Override public Volume build(long seed) {
        final int n = 260; NetherKit I = new NetherKit(n, 155, seed, 14); Rng r = I.r; P A = PAL[mod((int) seed - 1, 3)]; I.pal = A.n; final int hand = I.hand = r.choice(-1, 1), S = I.sea; double face = I.face, act = face + hand * r.uniform(1.9, 2.3);
        double x0 = Math.cos(act) * 16 - Math.cos(face) * 8, z0 = Math.sin(act) * 16 - Math.sin(face) * 8; double[] X = I.field((x, z, c) -> x - x0 + 5 * fbm(x / 30, z / 30, seed + 1, 3)), Z = I.field((x, z, c) -> z - z0 + 5 * fbm(x / 30, z / 30, seed + 2, 3)), R = I.field((x, z, c) -> hypot(X[c], Z[c])), ph = I.field((x, z, c) -> Math.atan2(Z[c], X[c])), da = I.field((x, z, c) -> adiff(ph[c], act));
        double H = r.uniform(104, 120) * SCALE, cr = r.uniform(12, 15), pw = r.uniform(1.5, 1.8); double[] q = I.field((x, z, c) -> clip(R[c] / (90 + 9 * fbm(Math.cos(ph[c]) * 1.6, Math.sin(ph[c]) * 1.6, seed + 3, 3) + 10 * Math.cos(ph[c] - face) - 8 * sm(1.1, .4, da[c])), 0, 1.6));
        double[] h = I.field((x, z, c) -> { double t = q[c], gul = ridge(Math.cos(ph[c]) * 3.4 + R[c] / 160, Math.sin(ph[c]) * 3.4, seed + 4, 3); return 4 + (H - 4) * Math.pow(clip(1 - t, 0, 1), pw) * 1.12 - 13 * sm(.1, .35, t) * sm(.95, .55, t) * sm(.35, .95, gul) * (da[c] > 1 ? 1 : .6) + 2.2 * fbm(x / 11, z / 11, seed + 5, 3) * sm(.05, .3, t); });
        double t0 = 0; int k0 = 0; for (int c = 0; c < I.n2; c++) if (Math.abs(R[c] - cr) < 2) { t0 += h[c]; k0++; } final double rim = t0 / k0 - 2, lake = rim - 10;
        I.edit(h, (v, x, z, c) -> { double lip = R[c] - cr; if (lip >= 9) return v; double hc = rim + 5 * fbm(Math.cos(ph[c]) * 2.2, Math.sin(ph[c]) * 2.2, seed + 7, 3) + 7 * Math.cos(ph[c] - act - Math.PI) - 10 * sm(.5, .3, da[c] + .15 * fbm(R[c] / 14, ph[c], seed + 6, 2)); return lip < 0 ? Math.max(hc + lip * 3.2, rim - 14) : Math.min(v, hc); });
        // active coast is cut into high cliffs; the quiet side runs out into flats
        I.edit(h, (v, x, z, c) -> { v = Math.max(v, q[c] < 1 ? 16 * sm(1.35, .8, da[c]) + 2 * fbm(x / 14, z / 14, seed + 8, 2) : 0); return -14 + (v + 14) * sm(1.03, .95, q[c] + .05 * fbm(x / 9, z / 9, seed + 9, 2)); });
        // parasite cone and building shelf
        double aa = face - hand * .75, px = Math.cos(aa) * 66 + x0 * .3, pz = Math.sin(aa) * 66 + z0 * .3, p2 = r.uniform(20, 27); I.edit(h, (v, x, z, c) -> { double d = hypot(x - px, z - pz) + 2 * fbm(x / 9, z / 9, seed + 10, 2); return Math.max(v, d < 5 ? p2 - 6 + d * .6 : p2 - (d - 5)); });
        double[] sh = I.xz(62, hand * 20), hb = I.xz(86, hand * 24); double sx = sh[0], sz = sh[1]; I.flat(h, sx, sz, 20, 6, 12);
        // the climb: once round the quiet side, never downhill
        double[][] G = {{.5, 60}, {.62, 53}, {.1, 50}, {-.45, 46}, {-.95, 40}, {-1.0, 35}, {-.5, 32}, {.1, 30}, {.62, 27}, {.62, 23}, {.1, 21}, {-.5, 19.5}, {-.9, cr + 3.5}}, g2 = new double[G.length + 2][]; g2[0] = hb; g2[1] = sh;
        for (int i = 0; i < G.length; i++) { double a = face + hand * G[i][0]; g2[i + 2] = new double[]{x0 + Math.cos(a) * G[i][1], z0 + Math.sin(a) * G[i][1]}; } double[][] way = I.climb(h, g2, 3, rim - 1, .5); I.road1(h, way, 3.6, 3.5);
        // lava courses from the breach
        int ns = r.integers(2, 5); double[][][] runs = new double[ns][][]; boolean[] mk = new boolean[I.n2]; double[] lev = new double[I.n2];
        for (int i = 0; i < ns; i++) { double o = (i - (ns - 1) / 2.) * r.uniform(.42, .6), a = act + o * .35; int id = i; runs[i] = I.trace(h, x0 + Math.cos(a) * (cr - 3), z0 + Math.sin(a) * (cr - 3), act + o * 1.15, 60, 3, 1.1, .35); Volume.Line l = I.seg(runs[i]);
            for (int c = 0; c < I.n2; c++) { double w = 2.0 + 2.6 * l.t()[c] + (id == ns / 2 ? 1.4 : 0) + .9 * fbm(I.X[c] / 8, I.Z[c] / 8, seed + 11 + id, 2); mk[c] |= l.d()[c] < w; lev[c] = Math.max(lev[c], sm(w + 5, w, l.d()[c])); } }
        I.edit(h, (v, x, z, c) -> mk[c] ? v > 2 ? v - 2.2 : v : v > 4 ? v + 1.5 * lev[c] : v);
        I.land(h, A.a, 1.15, 13, 8, 13); I.clean(); double[] sk = I.field((x, z, c) -> fbm(Math.cos(ph[c]) * 7 + R[c] / 90, Math.sin(ph[c]) * 7, seed + 21, 3) + .35 * fbm(x / 7, z / 7, seed + 22, 2)); I.paint((c, y, m) -> m != A.a.id ? null : sk[c] > .34 ? A.c : sk[c] > .02 ? A.b : null);
        double[] n1 = I.noise(16, seed + 12, 3); int[] f0 = I.floor(), hh = new int[I.n2]; for (int c = 0; c < I.n2; c++) hh[c] = f0[c] - S + 1; boolean[] quiet = I.mask((x, z, c) -> da[c] > 1.35);
        I.skin(I.lay(I.lay(I.lay(I.ids(A.b), A.c, (x, z, c) -> n1[c] > .22), GRAVEL, (x, z, c) -> n1[c] < -.45 && hh[c] < 60), A.top, (x, z, c) -> quiet[c] && hh[c] < 26 + 8 * n1[c] && n1[c] > -.3), I.skinned(GRAVEL).under(A.a).depth(1).beachH(2).slope(1.25));
        I.lavaRun((x, z, c) -> mk[c] && hh[c] > 0); int[] f1 = I.floor(); for (int c = 0; c < I.n2; c++) if (R[c] < cr && f1[c] - S < lake) for (int y = (int) lake - 8; y <= (int) lake; y++) if (I.get(c, S + y) == 0) I.set(c, S + y, LAVA);
        I.flood(); boolean[] ed = I.spread(mk, 2); for (int c = 0; c < I.n2; c++) ed[c] &= !mk[c]; double[] r1 = r.random(I.n2); I.top((x, z, c) -> ed[c] && r1[c] < .55, MAGMA); double[] r2 = r.random(I.n2); I.top((x, z, c) -> ed[c] && r2[c] < .3, OBSIDIAN);
        I.glow(MAGMA, .10, (x, z, c) -> da[c] < 1.4 ? 1 : 0, 0, 14); I.glow(MAGMA, .06, (x, z, c) -> R[c] < cr + 6 ? 1 : 0, (int) rim - 14, (int) rim + 8); I.top((x, z, c) -> da[c] < 1.1 && hh[c] > 8 && ridge(x / 20, z / 20, seed + 30, 2) > .93, MAGMA);
        double[][] pts = xy(way); I.trail(way, 3.2, GRAVEL, A.b, 2); double[] pd = I.seg(pts).d(); I.forest(A.top == WARPED ? "warped" : "crimson", .022, Opt.o().where((x, z, c) -> quiet[c] && pd[c] > 3 && hypot(x - sx, z - sz) > 17 ? sm(-.1, .3, n1[c]) : 0).on(A.top).size(.7, 1.2));
        for (int i = 0; i < 26; i++) { double a = act + r.uniform(-1.2, 1.2) * (i < 16 ? 1 : 2.4), e = r.uniform(.45, .9) * 85, x = x0 + Math.cos(a) * e, z = z0 + Math.sin(a) * e; int y = I.at(x, z); if (y > 3) { double s = r.uniform(1, 2.6); I.ball(x, y + s * .3, z, s, i % 3 != 0 ? A.b : OBSIDIAN, s, false); } }
        // lava tube: a drained vein from the quiet slope into the crater wall
        double ta = face - hand * .12, ox = x0 + Math.cos(ta) * 50, oz = z0 + Math.sin(ta) * 50, cx = x0 + Math.cos(ta + .2) * 18, cz = z0 + Math.sin(ta + .2) * 18; int y0 = I.at(ox, oz); I.tube(new double[][]{{ox, y0 + 1, oz}, {x0 + Math.cos(ta) * 30, y0 + 3, z0 + Math.sin(ta) * 30}, {cx, y0 + 6, cz}}, new double[]{2.6, 3.4, 5}, null); I.chestOn(cx, y0 + 4, cz, "secret"); I.secret(cx, y0 + 2, cz);
        double[] la = I.xz(84, hand * 24); I.pier(I.xz(88, hand * 24), face, 14); I.label(la, "Quiet harbour", 2); I.label(sx, sz, "Ash flat (building shelf)"); I.label(x0 + Math.cos(face - hand * .35) * 37, z0 + Math.sin(face - hand * .35) * 37, "Switchback climb"); I.label(x0, z0, "Crater lake", (int) (rim - 10)); I.label(ox, oz, "Secret: drained lava tube"); double[][] mr = runs[ns / 2]; I.label(mr[mr.length - 4], "Lava falls push ships off", 12); I.label(px, pz, "Parasite cone");
        for (double[][] p : runs) { double[] e = p[p.length - 1]; I.hook("falls", e[0], 0, e[1], 14); }
        double[] tp = way[way.length - 1]; int ty = I.at(tp[0], tp[1]); I.chest(tp[0], ty, tp[1], "main"); I.landing(la[0], la[1], 9); I.site(sx, sz, 20); I.climate(A.top == WARPED ? BLUE : DELTA);
        I.mustWalk("harbour to the ash flat", hb[0], hb[1], sx, sz, 10); I.mustWalk("harbour to the crater rim", hb[0], hb[1], tp[0], ty, tp[1], 4); I.mustWalk("harbour to the lava tube", hb[0], hb[1], cx, y0 + 2, cz, 4); I.mustSail("open lava to the harbour", la[0], la[1], 16); I.finish();
        return I;
    }
}
