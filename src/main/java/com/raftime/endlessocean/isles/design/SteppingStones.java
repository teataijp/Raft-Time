package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.MediumKit.*;

/** Stepping Stones: a bent chain of tilted islets joined by sand bars and flat rocks, growing toward a high headland with a keyhole arch. Port of medium.py stepping_stones. */
public final class SteppingStones implements Blueprint {
    private record P(String n, Object[] rock, Mat g, String[] t, double temp, double humid) {}
    private static final P[] PAL = {
        new P("heath", new Object[]{STONE, 3, ANDESITE, 2, DEEPSLATE, 1, STONE, 2, CALCITE, 1}, GRASS_COLD, new String[]{"pine", "birch"}, -.3, 0), new P("sun coast", new Object[]{SANDSTONE, 4, TERRACOTTA_YELLOW, 2, SANDSTONE, 2, TERRACOTTA_WHITE, 1}, GRASS_DRY, new String[]{"palm", "palm", "acacia"}, .36, -.3),
        new P("blossom", new Object[]{CALCITE, 3, STONE, 2, ANDESITE, 3, CALCITE, 1}, GRASS_CHERRY, new String[]{"cherry", "birch"}, 0, -.1), new P("moor", new Object[]{DEEPSLATE, 3, TUFF, 2, STONE, 2, BASALT, 2}, GRASS_DARK, new String[]{"pine", "dead"}, -.3, .2)};
    private record Gap(boolean dry, double[] a, double[] b, double[] mid) {}

    @Override public Volume build(long seed) {
        final int n = 290, nz = 260; MediumKit I = new MediumKit(n, nz, 110, seed, 28); Rng r = I.r; P p = PAL[mod((int) seed - 1, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; int S = I.sea;
        double a0 = r.uniform(-.32, .32), a = a0 + (r.random() < .5 ? Math.PI : 0), Aw = r.uniform(38, 54) * r.choice(-1, 1), ph = r.uniform(-.5, .5), ca = Math.cos(a), sa = Math.sin(a); java.util.function.DoubleUnaryOperator line = t -> Aw * Math.sin(t / 125 * 2.9 + ph); int K = r.integers(6, 9);
        double da = a + Math.PI / 2 * (r.random() < .5 ? 1 : -1) + r.uniform(-.35, .35), cd = Math.cos(da), sn = Math.sin(da); double[] v0 = I.along(da); // scarps face da, beds dip the other way
        double[] wx = I.field((x, z, c) -> x + 5 * fbm(x / 14, z / 14, seed * 7)), wz = I.field((x, z, c) -> z + 5 * fbm(x / 14, z / 14, seed * 7 + 50)), U = I.field((x, z, c) -> wx[c] * ca + wz[c] * sa), V = I.field((x, z, c) -> -wx[c] * sa + wz[c] * ca);
        double[] size = new double[K]; for (int j = 0; j < K; j++) size[j] = (6 + 10 * Math.pow(j / (double) (K - 1), 1.3)) * r.uniform(.78, 1.25); double room = 126 + 126 - 70 - 2 * sum(size) * .80; double[] gap = r.uniform(.6, 1.4, K); double gs = sum(gap), t0 = -126; double[][] ln = new double[K + 1][];
        for (int j = 0; j < K; j++) { double g = gap[j] / gs * Math.max(room, 30); t0 += size[j] * .8 + g / 2; ln[j] = new double[]{t0, line.applyAsDouble(t0) + r.uniform(-7, 7), size[j]}; t0 += size[j] * .8 + g / 2; } double HR = r.uniform(38, 42); ln[K] = new double[]{88, line.applyAsDouble(88) * .8, HR}; double HH = r.uniform(42, 50);
        Line sp = I.seg(U, V, ln); double[] h = I.field((x, z, c) -> -27 + 23.5 * (1 - sm(14, 46, sp.d()[c] + 6 * fbm(x / 20, z / 20, seed + 3))));
        int ns = r.integers(9, 15); for (int i = 0; i < ns; i++) { int j = r.integers(0, K); double[] e = wor(a, ln[j][0] + r.uniform(-16, 16), ln[j][1] + r.choice(-1, 1) * r.uniform(20, 40)); double w = r.uniform(2.5, 6), top = r.uniform(-1, 6); I.edit(h, (v, x, z, c) -> { double q = hypot(wx[c] - e[0], wz[c] - e[1]) / w; return Math.max(v, q < 1 ? top - 1.5 * q : -1.5 - 26 * sm(1, 5, q)); }); } // stray skerries off the line
        for (int j = 0; j <= K; j++) {
            boolean big = j == K; int jj = j; double R = ln[j][2]; double[] o = wor(a, ln[j][0], ln[j][1]); double el = big ? 1.05 : r.uniform(1.0, 1.45), Hj = big ? HH : R * r.choice(.45, .8, 1.0, 1.35) * r.uniform(.9, 1.1) + 2;
            I.edit(h, (v, x, z, c) -> {
                double dx = wx[c] - o[0], dz = wz[c] - o[1], vv = dx * cd + dz * sn, tt = (-dx * sn + dz * cd) / el, rad = hypot(vv, tt); if (rad > R * 3.6) return Math.max(v, -28); double t = Math.atan2(tt, vv), Rm = R * (1 + .24 * I.ang(t + jj, 1.7, jj, 2)), e = clip(Math.abs(tt) / Rm, 0, 1), shp = 2.2 + (Hj - 2) * Math.pow(clip((vv / Rm + 1) / 1.52, 0, 1), big ? .85 : 1.05) * (1 - .55 * e * e);
                double q = rad / Rm * (1 + .16 * I.ang(t, 4, 70 + jj, 2) + (big ? .10 * (1 - sm(0, .22, Math.abs(I.ang(t, 3.2, 90 + jj, 2)))) : 0)); return Math.max(v, vv / Rm > -.15 ? q < .96 ? shp : -3 - 25 * sm(1, 1.7, q) : q < 1 ? 1 + (shp - 1) * sm(1, .72, q) : 1 - 29 * sm(1, 2.1, q)); }); // cliff on the scarp edge, slope on the lee
        }
        // building ground on the headland's back
        double[] hc = wor(a, ln[K][0], ln[K][1]); double hx = hc[0], hz = hc[1], fx = hx - cd * HR * .20, fz = hz - sn * HR * .20; double[] fq = I.field((x, z, c) -> hypot(x - fx + 3 * fbm(x / 11, z / 11, 3), z - fz)); double fh = I.samp(h, fx, fz); I.edit(h, (v, x, z, c) -> { double k = 1 - sm(16, 22, fq[c]); return v * (1 - k) + fh * k; });
        // bars and shallows between
        List<Gap> gaps = new ArrayList<>(); for (int j = 0; j < K; j++) { double[] p0 = {ln[j][0], ln[j][1]}, p1 = {ln[j + 1][0], ln[j + 1][1]}, md = {(p0[0] + p1[0]) / 2 + r.uniform(-3, 3), (p0[1] + p1[1]) / 2 + r.uniform(-9, 9)}; Line d = I.seg(U, V, curve(new double[][]{p0, md, p1}, 4)); boolean dry = r.random() < .58; double lvl = dry ? 1.9 : -1.4, bw = r.uniform(3.5, 6.5); I.edit(h, (v, x, z, c) -> d.d()[c] < 30 ? Math.max(v, lvl - Math.pow(Math.max(d.d()[c] - bw, 0), 1.25) * .30) : v); gaps.add(new Gap(dry, p0, p1, md)); }
        boolean[] tr = I.trail(h, new double[][]{wor(a, ln[K - 1][0], ln[K - 1][1]), {hx - cd * HR * .75, hz - sn * HR * .75}, {fx, fz}, {hx + cd * HR * .42, hz + sn * HR * .42}}, 3.4, 3, null, 4); I.edit(h, (v, x, z, c) -> { double k = 1 - sm(16, 21, fq[c]); return v * (1 - k) + fh * k; });
        I.ground(h); Volume.N3 N = I.noise3(13, 8, 13, 3, 5); double[] dip = I.field((x, z, c) -> v0[c] * -.42 + 2.5 * fbm(x / 45, z / 45, seed + 2)), dv = I.edt((x, z, c) -> h[c] > 0);
        // hard beds stand out as fins on the scarps
        I.carve((c, y, m) -> { double f = Math.rint(h[c]); if (!(f > 6 && dv[c] < 5.2 && y > S && y < f + S - 2)) return false; double e = N.at(c, y); return e > -.05 && dv[c] < 1.6 + 2.2 * clip(e + .35, 0, 1) && mod(y - S + dip[c], 9) < 2.2 + 2 * e; });
        // keyhole arch through the prow, stack beyond
        double ax = hx + ca * HR * .80, az = hz + sa * HR * .80; I.sdf((x, y, z) -> hypot(((x - ax) * ca + (z - az) * sa) / 6.5, (y - 2) / 19) - 1 - .12 * Math.sin(y / 3), null, ax - 60, ax + 60, 0, 24, az - 60, az + 60);
        double sx = hx + ca * HR * .35 + cd * HR * 1.32, sz = hz + sa * HR * .35 + sn * HR * 1.32; I.sdf((x, y, z) -> hypot(x - sx + y * .06, z - sz) - (7.5 - .10 * y + 1.3 * Math.sin(Math.atan2(z - sz, x - sx) * 3 + y / 6) + 1.0 * Math.sin(y * .7)), STONE, sx - 14, sx + 14, -18, HH * r.uniform(.55, .75), sz - 14, sz + 14);
        // blowhole grotto in a middle islet
        int gi = K - 3; for (int j = K - 2; j < K; j++) if (ln[j][2] > ln[gi][2]) gi = j; double GR = ln[gi][2]; double[] go = wor(a, ln[gi][0], ln[gi][1]); double gx = go[0], gz = go[1], gh = I.samp(h, gx, gz); I.ball(gx, 1, gz, Math.min(GR * .62, 11), null, Math.max(4, Math.min(gh - 3, 8))); I.cyl(gx, 1, gh + 3, gz, 2.6, null); double far = GR * 1.4; while (far < GR * 1.4 + 30 && (I.samp(h, gx + cd * far, gz + sn * far) > -3 || I.samp(h, gx + cd * (far + 3), gz + sn * (far + 3)) > -3)) far++; I.tube(new double[][]{{gx, 0, gz}, {gx + cd * (far + 3), 0, gz + sn * (far + 3)}}, new double[]{3.2, 3.8}, null); // out to open water, whatever lies in front
        double lr = Math.min(GR * .62, 11) - 2.2, lx0 = gx + ca * lr, lz0 = gz + sa * lr; I.cyl(lx0, -9, -1, lz0, 3, STONE); I.sdf((x, y, z) -> hypot(x - lx0, z - lz0) - 2.2, null, lx0 - 3, lx0 + 3, 0, 3, lz0 - 3, lz0 + 3); // dry shelf for the chest
        Mat[] B = beds(p.rock); for (int c = 0; c < I.n2; c++) for (int y = 0; y < I.ny; y++) if (I.is(c, y, STONE)) I.set(c, y, B[mod((int) Math.floor(y - S + dip[c]), 9)]); I.tidy(300);
        byte[] T = new byte[I.n2]; for (int c = 0; c < I.n2; c++) T[c] = (fbm(I.X[c] / 8, I.Z[c] / 8, seed + 5) > .42 ? p.n.equals("sun coast") ? SAND : MOSS : p.g).id; I.skin(T, Opt.o().depth(2).on(on(p.rock)).slope(1.9)); I.shore(p.g, SAND, GRAVEL); I.flood(); I.patch(PATH, (x, z, c) -> tr[c] && h[c] > 2);
        // flat rocks to hop where the bar is drowned
        for (Gap g : gaps) if (!g.dry) for (double[] e : curve(new double[][]{g.a, g.mid, g.b}, 4.2)) { double[] o = wor(a, e[0] + r.uniform(-.8, .8), e[1] + r.uniform(-.8, .8)); if (I.at(o[0], o[1]) <= 0) I.cyl(o[0], -7, r.integers(0, 2), o[1], r.uniform(1.5, 2.1), B[0], r.uniform(1.1, 1.6)); }
        boolean[] near = I.grow(tr, 2), lee = I.mask((x, z, c) -> !near[c] && fq[c] > 13); I.plant(p.t, .022, Trees.of((x, z, c) -> lee[c] ? sm(-.2, .4, fbm(x / 16, z / 16, seed + 6)) : 0).gap(4, 4)); I.plant("bush", .035, Trees.of((x, z, c) -> lee[c] ? 1 : 0).gap(2, 3).size(.5, .9)); I.scatter(FLOWERS, .05, Opt.o().where((x, z, c) -> sm(.1, .4, fbm(x / 12, z / 12, seed + 8))).lo(4).slope(1).on(p.g));
        I.talus(.035, first(p.rock, 2), 1, 2.6, (x, z, c) -> h[c] < 4 ? 1 : 0, 8, -3); I.coral(p.n.equals("moor") ? .02 : .05, (x, z, c) -> h[c] > -9 ? 1 : 0); I.loot(lx0, 0, lz0, "secret"); I.put(gx - 3, -4, gz, SEA_LANTERN); I.put(gx, -4, gz + 3, SEA_LANTERN);
        I.tread(I.way, 2.4, B[0], 4); double[] la = wor(a, ln[0][0] + 4, ln[0][1] + 18); I.raft(la[0], la[1]); I.cam(a + Math.PI, (Math.sin(da - a - Math.PI) > 0 ? 1 : -1) * r.uniform(38, 50), 31, "day", 1.36, 8);
        I.label(wor(a, ln[0][0], ln[0][1]), "Landing: first skerry"); I.label(wor(a, gaps.get(1).mid[0], gaps.get(1).mid[1]), "Bar or stepping rocks"); I.label(gx, gz, "Secret: blowhole grotto"); I.label(fx, fz, "Building ground"); I.label(ax, az, "Keyhole arch"); I.label(hx + cd * HR * .5, hz + sn * HR * .5, "Headland lookout"); I.label(sx, sz, "Stack");
        double[] st = wor(a, ln[0][0], ln[0][1]), look = {hx + cd * HR * .42, hz + sn * HR * .42}, m1 = wor(a, ln[K / 2][0], ln[K / 2][1]), m2 = wor(a, ln[K - 1][0], ln[K - 1][1]); I.arrive(I.beach(st[0], st[1]), 6);
        I.cache("main", look, 22, BRICK_MOSSY, B[0]); I.cache("side", m1, 40, B[0], GRAVEL); I.cache("side", m2, 40, B[0], GRAVEL); I.route("along the chain to the headland", look, 6); I.route("to the building ground", fx, fh, fz, 16); I.secret(lx0, 0, lz0); I.route("blowhole grotto", lx0, 0, lz0, 3);
        I.hook("blowhole", gx, (int) gh, gz, 3); I.hook("surf", sx, 0, sz, 9); I.keep(new double[]{gx, gz}, GR * .8, -9, gh + 4); I.keep(new double[]{ax, az}, 17, -3, 28); I.keep(new double[]{sx, sz}, 11, -10, HH); I.plot(new double[]{fx, fz}); I.plots(1);
        return I;
    }
}
