package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.Big.*;

/** The Spine: a chain of sharp summits with ribs, drowned at its ends, a knife-edge walk to the beacon and a sea tunnel under one col. Port of large.py the_spine. */
public final class TheSpine implements Blueprint {
    private record P(String n, String rock, Mat g, Mat g2, String[] t, double snow, Mat led, String light, double temp, double humid) {}
    private static final P[] PAL = {
        new P("alpine", "grey", GRASS_COLD, GRASS, new String[]{"pine"}, 46, GRASS_COLD, "cold", -.5, .2), new P("heath", "slate", GRASS_DARK, PODZOL, new String[]{"pine", "dead"}, Double.NaN, MOSS, "storm", -.3, .3),
        new P("ember", "red", GRASS_DRY, RED_SAND, new String[]{"acacia", "bush"}, Double.NaN, GRASS_DRY, "sunset", .8, -.6), new P("green", "umber", GRASS_LUSH, MOSS, new String[]{"oak", "jungle"}, Double.NaN, GRASS_LUSH, "day", .4, .4)};

    @Override public Volume build(long seed) {
        final int n = 370; LargeKit I = new LargeKit(n, 24 + 106, seed, 24); Rng r = I.r; LargeKit.Frame Fr = I.new Frame(); P p = PAL[mod((int) seed, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid;
        final int k = r.integers(7, 9); final double L = n / 2. - 46; double[] us = linspace(-L, L, k), a7 = r.uniform(-7, 7, k); for (int i = 0; i < k; i++) us[i] += a7[i]; double amp = r.uniform(16, 28), f0 = r.uniform(0, 6.28), w0 = r.uniform(1.6, 2.6); double[] vs = r.uniform(-6, 6, k); for (int i = 0; i < k; i++) vs[i] += amp * Math.sin(us[i] / L * w0 + f0); double mv = sum(vs) / k; for (int i = 0; i < k; i++) vs[i] -= mv;
        final int top = r.integers(2, k - 2); double hk = r.uniform(90, 97); double[] Hk = r.uniform(.84, 1.08, k); for (int i = 0; i < k; i++) Hk[i] = i == top ? hk : Hk[i] * hk * (.80 - .46 * (Math.abs(i - top) - 1) / Math.max(Math.max(top - 1, k - 2 - top), 1)); final int ke = r.random() < .5 ? top : top - 1; double hmax = max(Hk);
        double[] wx = I.field((x, z, c) -> 9 * fbm(x / 30, z / 30, seed + 1, 3)), wz = I.field((x, z, c) -> 9 * fbm(x / 30, z / 30, seed + 2, 3)); Fr.wx = wx; Fr.wz = wz; double[] A = I.field((x, z, c) -> Fr.U[c] + wx[c]), B = I.field((x, z, c) -> Fr.V[c] + wz[c]); double[][] rp = new double[k][]; for (int i = 0; i < k; i++) rp[i] = v(us[i], vs[i]);
        Volume.Line ln = I.seg(A, B, rp); double[] d = ln.d(), s = ln.t(), fr = new double[I.n2], land = new double[I.n2], hh = new double[I.n2]; int[] i0 = new int[I.n2];
        for (int c = 0; c < I.n2; c++) {
            double t = s[c] * (k - 1); int i = i0[c] = clip((int) t, 0, k - 2); double f = fr[c] = t - i, m = Hk[i] * (1 - f) + Hk[i + 1] * f; boolean kn = i == ke; double q = Math.abs(2 * f - 1), wid = kn ? 14 + 20 * q * q : (20 + 18 * q) * (.75 + .35 * sm(0, .5, Math.min(s[c], 1 - s[c]) * 2)); m *= kn ? 1 - .16 * 4 * f * (1 - f) : 1 - .42 * 4 * f * (1 - f);
            land[c] = wid - d[c]; hh[c] = m * Math.pow(clip(1 - d[c] / Math.max(wid, 1), 0, 1), .9);
        }
        // ribs: spurs that run down from every summit and hold bays between them
        double[][][] ribs = new double[2 * k][][]; Near N = new Near();
        for (int i = 0; i < k; i++) for (int g = -1; g < 2; g += 2) {
            double len = r.uniform(38, 62) * (.62 + .45 * Hk[i] / hmax); double[] a = rp[Math.min(i + 1, k - 1)], b = rp[Math.max(i - 1, 0)]; double an = Math.atan2(a[1] - b[1], a[0] - b[0]) + g * Math.PI / 2 + r.uniform(-.35, .35); double[][] pts = new double[4][]; double[] Q = {0, .35, .7, 1}; for (int j = 0; j < 4; j++) pts[j] = v(rp[i][0] + Math.cos(an + Q[j] * r.uniform(-.25, .25)) * len * Q[j], rp[i][1] + Math.sin(an + Q[j] * .2) * len * Q[j]);
            for (int c = 0; c < I.n2; c++) { seg(A[c], B[c], pts, N); double q = N.t, w = 17 * (1 - .6 * q); if (w - N.d > land[c]) land[c] = w - N.d; if (N.d < w) hh[c] = Math.max(hh[c], (Hk[i] * Math.pow(1 - q, 1.35) + 5 * (1 - q)) * Math.pow(clip(1 - N.d / w, 0, 1), .8)); } ribs[2 * i + (g + 1) / 2] = pts;
        }
        // drowned cols: the outer links lie under water
        List<Integer> cut = new ArrayList<>(); final int far = ke == top ? ke + 1 : ke, out = far + (far > top ? 1 : -1), low = Math.min(far, out); for (int i : new int[]{0, k - 2}) if (r.random() < .8 && i != low) cut.add(i); if (cut.isEmpty()) cut.add(low == 0 ? k - 2 : 0); for (int q : cut) I.edit(land, (v, x, z, c) -> i0[c] == q && Math.abs(fr[c] - .5) < .5 ? Math.min(v, (Math.abs(fr[c] - .5) - .17) * 60 + 2 * fbm(x / 9, z / 9, seed + 5, 2)) : v);
        double[] h = I.field((x, z, c) -> { double v = land[c] + 3 * fbm(x / 10, z / 10, seed + 6, 3); return v > 0 ? Math.max(hh[c], 1 + .3 * v) : -9; }), sdv = I.sdist(I.mask((x, z, c) -> h[c] > 0)), sb = I.seabed(sdv, 22, 11); I.edit(h, (v, x, z, c) -> v > 0 ? v : sb[c]);
        double[] gr = I.grow(h, I.field((x, z, c) -> 1.5 * Math.pow(clip(hh[c] / 80, 0, 1), .8)), full(I.n2, .055), I.field((x, z, c) -> 1.55 + .5 * fbm(x / 40, z / 40, seed + 8, 2) + (i0[c] == ke ? 1.3 : 0)), 34, 1.6, .4, .8, 2);
        I.edit(h, (v, x, z, c) -> v > 0 ? Math.max(.35 * v + .65 * gr[c], hh[c] * (.86 + .12 * fbm(x / 8, z / 8, seed + 9, 3)) * sm(11, 3, d[c])) : v); set(h, I.calm(h));
        java.util.function.IntFunction<double[]> q = i -> Fr.w(rp[i][0], rp[i][1]); java.util.function.DoubleFunction<double[]> kn = f -> Fr.w(rp[ke][0] * (1 - f) + rp[ke + 1][0] * f, rp[ke][1] * (1 - f) + rp[ke + 1][1] * f);
        // cove landing in the widest bay on the lee side, a road over the col and across the lee face to the beacon, and the knife edge from there to the cairn
        int sg = r.choice(-1, 1); double[] tg = unit(rp[far + 1][0] - rp[far - 1][0], rp[far + 1][1] - rp[far - 1][1]), cl = Fr.w((rp[far][0] + rp[out][0]) / 2, (rp[far][1] + rp[out][1]) / 2), dv = Fr.w(-tg[1] * sg, tg[0] * sg), sh = I.shore(h, cl[0], cl[1], dv[0], dv[1], 1, 300), cv = v(sh[0] - dv[0] * 7, sh[1] - dv[1] * 7);
        set(h, I.pad(h, cv[0], cv[1], 13, 2.6, 9)); I.edit(h, (v, x, z, c) -> v < 1 && hypot(x - cv[0], z - cv[1]) < 13 ? 1.4 : v); double[] se = kn.apply(top == ke ? .24 : .76);
        double[] m1 = v((rp[ke][0] + rp[ke + 1][0]) / 2, (rp[ke][1] + rp[ke + 1][1]) / 2), nd = v(-tg[1] * sg, tg[0] * sg), fk = flank(I, Fr, h, rp[far], nd, .4 * at(I, h, se) + .6 * Math.max(at(I, h, cl), 8)), fm = flank(I, Fr, h, m1, nd, .74 * at(I, h, se) + .26 * Math.max(at(I, h, cl), 8));
        LargeKit.Trail T1 = climb(I, h, new double[][]{cv, cl, fk, fm, se}, 3, 1.5, 5, .85, null, 5), T2 = I.trail(T1.h(), new double[][]{se, kn.apply(.5), q.apply(far)}, 2.2, .5, 9, .9, null, 2.5); double[] t1 = T1.d(), t2 = T2.d(); set(h, T2.h());
        I.edit(h, (v, x, z, c) -> { if (t2[c] <= 2.5 || v <= 0) return v; double tooth = Hk[top] * 1.03 - (2.35 + .7 * fbm(x / 9, z / 9, seed + 12, 3)) * hypot(A[c] - us[top], B[c] - vs[top]); return Math.max(v, Math.min(tooth, v + (t2[c] - 2.5) * 3.2)); }); set(h, I.calm(h));
        // flat shelf beside the route, a third of the way up from the cove, for the pack's own structures; a second one on a far rib
        double[][] tl = T1.line(); double[] nr = null; double nb = 1e9; for (int i = tl.length / 6; i < tl.length * 2 / 3; i += 3) for (int g1 = -1; g1 < 2; g1 += 2) { double[] a = tl[Math.max(i - 6, 0)], b = tl[Math.min(i + 6, tl.length - 1)]; double[] w = unit(b[0] - a[0], b[1] - a[1]), qs = v(tl[i][0] - w[1] * 27 * g1, tl[i][1] + w[0] * 27 * g1); double y = at(I, h, v(tl[i][0], tl[i][1])), g = at(I, h, qs); int dry = 0; for (int e = 0; e < 12; e++) if (at(I, h, v(qs[0] + 18 * Math.cos(e * .5236), qs[1] + 18 * Math.sin(e * .5236))) > .5) dry++; double cost = Math.abs(g - y) + (12 - dry) * 3 + Math.abs(y - 11) * .7; if (y > 4 && t2[I.lcell(qs[0], qs[1])] > 24 && cost < nb) { nb = cost; nr = v(qs[0], qs[1], clip(y, 5, 18)); } }
        double[] km = kn.apply(.5); final double[] rs = nr == null ? v(cl[0], cl[1], 8) : nr; double[] sr = I.shelf(h, rs[0], rs[1], 21, rs[2], 1.6); I.edit(h, (v, x, z, c) -> t1[c] > 2.4 ? sr[c] : v);
        int ci = -1; for (int i = 1; i < k - 1; i++) if (i != top && i != far && i != ke && i != ke + 1 && (ci < 0 || Math.abs(i - top) > Math.abs(ci - top))) ci = i; if (ci < 0) ci = top > k / 2. ? 0 : k - 1; double[][] rib = ribs[ci * 2 + (sg < 0 ? 1 : 0)]; double[] fl = Fr.w(rib[1][0] * .35 + rib[2][0] * .65, rib[1][1] * .35 + rib[2][1] * .65), sf = I.shelf(h, fl[0], fl[1], 20, clip((float) at(I, h, fl), 7, 13), 1.5); I.edit(h, (v, x, z, c) -> t1[c] > 4 ? sf[c] : v);
        double[] dq = unit(dv[0], dv[1]), cd = I.seg(new double[][]{{cv[0] + dq[0] * 14, cv[1] + dq[1] * 14}, {cv[0] + dq[0] * 85, cv[1] + dq[1] * 85}}).d(); I.edit(h, (v, x, z, c) -> cd[c] < 11 && cd[c] < 8 + 2 * fbm(x / 9, z / 9, seed + 15, 2) ? Math.min(v, -4) : v);
        I.build(h, p.rock, new LargeKit.Rock().amp(2.7).trails(t1, t2, I.field((x, z, c) -> Math.max(hypot(x - se[0], z - se[1]) - 5, 0))).dip(.16).notch(3.).start(1.1, 2.4));
        // secret: a tunnel at water level straight through a col
        List<Integer> cs = new ArrayList<>(); for (int i = 1; i < k - 2; i++) if (i != ke && i != far) cs.add(i); int col = cs.isEmpty() ? 1 : cs.get(r.integers(cs.size())); double[] m0 = v((rp[col][0] + rp[col + 1][0]) / 2, (rp[col][1] + rp[col + 1][1]) / 2), tt = unit(rp[col + 1][0] - rp[col][0], rp[col + 1][1] - rp[col][1]), as = {-58, -30, -12, 0, 12, 30, 58}; double[][] tn = new double[7][];
        for (int i = 0; i < 7; i++) { double e = 3 * Math.sin(as[i] / 9); double[] w = Fr.w(m0[0] - tt[1] * as[i] + tt[0] * e, m0[1] + tt[0] * as[i] + tt[1] * e); tn[i] = v(w[0], 1.5, w[1]); } I.tube(tn, v(4, 4, 4.5, 7.5, 4.5, 4, 4), null); double sx = tn[3][0], sz = tn[3][2]; boolean red = p.rock.equals("red"), slate = p.rock.equals("slate");
        I.tidy(); I.dress(I.two(p.g, p.g2), new LargeKit.Dress().trails(t1, t2).ledge(p.led).snow(p.snow).cliff(1.45).beach(slate || p.rock.equals("grey") ? GRAVEL : red ? RED_SAND : SAND).path(red ? TERRACOTTA_WHITE : PATH)); I.flood(); Mat pm = red ? TERRACOTTA_WHITE : PATH; road(I, T1.line(), 1.6, pm, STONE); road(I, T2.line(), 1.2, pm, STONE); I.ball(sx, 0, sz, 3.5, GRAVEL, 1.7); I.litChest(sx, 2, sz, "secret"); for (double a : arange(0, 6.2, 1.2)) I.put(sx + Math.cos(a) * 6.5, 4, sz + Math.sin(a) * 6.5, slate ? SOUL_FIRE : GLOWSTONE);
        final int ty = I.at(se[0], se[1]); double[] tw = Works.tower(I, se[0], se[1], 3, 9, BRICK_MOSSY, Works.Top.FIRE, .1, null, km[0] - se[0], km[1] - se[1]); I.chest(tw[0], (int) tw[1], tw[2], "main"); double[] cn = q.apply(far); { double[] w = unit(cn[0] - cl[0], cn[1] - cl[1]); cn[0] += w[0] * 5; cn[1] += w[1] * 5; } I.cairn(cn[0], cn[1], 1); I.clear(cv[0], cv[1], 8); double[] hut = Works.hut(I, cv[0], cv[1], dq[0], dq[1], PLANKS_DARK, PLANKS, BRICK); I.chest(hut[0], (int) hut[1], hut[2], "side"); double[] e = I.pier(cv[0], cv[1], dq[0], dq[1], 15); I.raft(e[0] + dq[0] * 7, e[1] + dq[1] * 7);
        I.woods(p.t, red ? .012 : .045, LargeKit.t().lo(3).hi(44).gap(2).slope(1.25).size(.6, 1.05), 6, .4); I.woods("bush", .02, LargeKit.t().slope(1.5).gap(1).hi(60)); I.boulders(26, I.mask((x, z, c) -> sdv[c] < -2 && sdv[c] > -14 && cd[c] > 12), new Mat[]{(Mat) LargeKit.ROCK.get(p.rock)[0]}, 1.4, 4); I.reef(.04, red || p.rock.equals("umber"));
        draft(I); I.label(e[0], e[1], "Landing: shingle cove"); I.label(cl[0], cl[1], "First col"); I.label(cn[0], cn[1], "Cairn"); I.label(km[0], km[1], "Knife-edge walk"); I.label(se[0], se[1], "Payoff: summit beacon"); I.label(fl[0], fl[1], "Second shelf"); I.label(rs[0], rs[1], "Shelf beside the route"); I.label(sx, sz, "Secret: tunnel under the col", 3);
        I.view(Fr.yaw(90 * sg + r.uniform(12, 30) * r.choice(-1, 1)), 24, p.light, .95);
        double ox = cn[0] + 3, oz = cn[1]; I.chest(ox, I.at(ox, oz), oz, "side"); I.landing(e[0], e[1], 8); I.secret(sx, 2, sz); Works.keep(I, sx, 0, sz, 8, 9); sites(I, null, 4, 12, List.of(rs, fl));
        I.mustSail("into the cove", e[0], e[1], 10); I.mustWalk("landing to the beacon", e[0], e[1], se[0], ty, se[1], 7); I.mustWalk("landing to the shelf", e[0], e[1], rs[0], rs[1], 8); I.mustWalk("swim into the tunnel", e[0], e[1], sx, 2, sz, 4);
        return I;
    }
    /** The point beside the ridge, on the side nd, where the ground is nearest to a height: the road crosses the face there. */
    private static double[] flank(LargeKit I, LargeKit.Frame Fr, double[] h, double[] p, double[] nd, double y) { double[] best = null; double b = 1e9; for (int o = 2; o < 26; o++) { double[] q = Fr.w(p[0] + nd[0] * o, p[1] + nd[1] * o); double e = Math.abs(at(I, h, q) - y); if (e < b) { b = e; best = q; } } return best; }
}
