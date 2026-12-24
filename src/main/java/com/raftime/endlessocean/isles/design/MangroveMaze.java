package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Mangrove Maze: mud islets split by water lanes, one true way to the pool under the mother tree. Port of small.py mangrove_maze. */
public final class MangroveMaze implements Blueprint {
    private record P(String n, Mat gr, Mat lf, Mat lf2, Mat ml, Mat vine, Mat lg, Mat hum, Mat mud, String tree, String light, double temp, double humid) {}
    private static final P[] PAL = {
        new P("green swamp", MOSS, LEAVES, LEAVES_ACACIA, LEAVES_JUNGLE, VINE, LOG_DARK, GRASS, MUD, "oak", "day", .05, .5),
        new P("autumn swamp, sunset", PODZOL, LEAVES_AUTUMN, LEAVES_ACACIA, LEAVES_GOLD, LEAVES_ACACIA, LOG_DARK, GRASS, MUD, "gold", "sunset", .05, .3),
        new P("pale ghost swamp, storm", GRASS_COLD, LEAVES_ACACIA, LEAVES_PINE, LEAVES_PALE, LEAVES_PALE, LOG_PALE, GRASS_COLD, CLAY, "pale", "storm", -.25, .5)};

    /** Stilt-root mangrove: arching prop roots down to the water, low spreading crown. */
    private static void mangrove(SmallKit I, double x, double z, Mat lg, Mat lf, double size, Mat vine) {
        Rng r = I.r; int g = Math.max(I.at(x, z), -3), b = g + r.integers(2, 5), h = b + (int) (r.integers(5, 9) * size), k = r.integers(5, 8); double a0 = r.uniform(0, TAU);
        for (int i = 0; i < k; i++) { double q = a0 + i / (double) k * TAU + r.uniform(-.25, .25), L = r.uniform(2.6, 4.4) * size, u = Math.cos(q) * L, w = Math.sin(q) * L; I.tube(new double[][]{{x, b + 1, z}, {x + u * .6, b, z + w * .6}, {x + u, g - 2.5, z + w}}, new double[]{.45}, lg, false); }
        double lx = r.uniform(-1.5, 1.5), lz = r.uniform(-1.5, 1.5); I.tube(new double[][]{{x, b, z}, {x + lx * .4, (b + h) / 2., z + lz * .4}, {x + lx, h, z + lz}}, .62 * size, lg); int m = r.integers(3, 5);
        for (int i = 0; i < m; i++) { double q = r.uniform(0, TAU), d = r.uniform(1.2, 2.8) * size, y = h + r.uniform(-.8, 1.2), R = r.uniform(2.3, 3.3) * size; I.ball(x + lx + Math.cos(q) * d, y, z + lz + Math.sin(q) * d, R, lf, r.uniform(1.3, 1.9) * size, false); }
        for (int i = 0; i < 3; i++) { double q = r.uniform(0, TAU), e = 3 * size; int d = r.integers(2, 5); for (int y = 0; y < d; y++) I.put(x + lx + Math.cos(q) * e, h - 1 - y, z + lz + Math.sin(q) * e, vine, false); }
    }

    @Override public Volume build(long seed) {
        final int n = 220; SmallKit I = new SmallKit(n, 84, seed, 24); Rng r = I.r; P p = PAL[mod((int) seed - 1, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; I.relief = -1; double[] U = I.U, W = I.W; final long sd = seed * 19; final int S = I.sea;
        double[] wu = I.field((x, z, c) -> U[c] + 13 * fbm(x / 38, z / 38, sd + 1, 3) + 3.5 * fbm(x / 11, z / 11, sd + 3, 2)), ww = I.field((x, z, c) -> W[c] + 13 * fbm(x / 38, z / 38, sd + 2, 3) + 3.5 * fbm(x / 11, z / 11, sd + 4, 2));
        double ex = r.uniform(1.08, 1.3); r.uniform(-.5, .5); double ph = r.uniform(0, TAU); double[] q = I.field((x, z, c) -> hypot(wu[c] / ex, ww[c]) / (n * .335) + .13 * Math.sin(3 * Math.atan2(ww[c], wu[c]) + ph) + .10 * fbm(U[c] / 26, W[c] / 26, sd + 5, 2));
        // heart of the swamp and the mother tree
        double cu = r.uniform(-14, 14), cw = r.uniform(-16, 2), CR = r.uniform(20, 24);
        // islets: warped cells, each one shrunk by the channels between them
        double s0 = r.uniform(27, 32); List<double[]> P0 = new ArrayList<>(); for (int i = -5; i < 6; i++) for (int j = -5; j < 6; j++) { double a = (i + .5 * mod(j, 2) + r.uniform(-.33, .33)) * s0, b = (j * .88 + r.uniform(-.33, .33)) * s0; if (hypot(a - cu, b - cw) > CR * .9) P0.add(new double[]{a, b}); }
        double[] hc = r.uniform(1.4, 3.0, P0.size()); double wid = r.uniform(3.6, 4.9); double[] edge = new double[I.n2], h = I.field((x, z, c) -> {
            double d1 = 1e9, d2 = 1e9; int k = 0; for (int i = 0; i < P0.size(); i++) { double[] o = P0.get(i); double u = wu[c] - o[0], w = ww[c] - o[1], d = u * u + w * w; if (d < d1) { d2 = d1; d1 = d; k = i; } else if (d < d2) d2 = d; }
            double e = edge[c] = (Math.sqrt(d2) - Math.sqrt(d1)) / 2; return e > wid ? Math.min(.5 + (e - wid) * .5, hc[k]) + .5 * fbm(U[c] / 6, W[c] / 6, sd + 6, 2) : -3.4 + 3.8 * sm(wid - 3.2, wid, e); });
        // some channels silted up: blind alleys, never on the true route
        double ang = r.uniform(-.35, .35), eu = cu + n * .36 * ex * Math.sin(ang) * .8, ew = cw + n * .40 * Math.cos(ang) + 6; int m = r.integers(4, 6), sg = r.random() < .5 ? 1 : -1; List<double[]> rp = new ArrayList<>(); rp.add(new double[]{eu, ew});
        for (int i = 1; i < m; i++) { double t = i / (double) m; rp.add(new double[]{eu + (cu - eu) * t + sg * (i % 2 == 0 ? 1 : -1) * r.uniform(15, 24), ew + (cw + CR - ew) * t}); } rp.add(new double[]{cu, cw + CR - 4}); rp.add(new double[]{cu, cw});
        double[][] rt = spline(rp.toArray(new double[0][]), 6), bk = spline(new double[][]{{cu, cw}, {cu - sg * 30, cw - 10}, {cu - sg * 44, cw - 30}, {cu - sg * 50, cw - 64}}, 6), sea = new double[rt.length + 1][], out = Arrays.copyOf(bk, bk.length + 1); sea[0] = new double[]{rt[0][0] * 1.25, n * .56}; System.arraycopy(rt, 0, sea, 1, rt.length); out[bk.length] = new double[]{bk[bk.length - 1][0] * 1.2, -n * .56};
        I.edit(h, (v, x, z, c) -> edge[c] <= wid && fbm(U[c] / 17, W[c] / 17, sd + 9, 2) > .30 ? Math.max(v, -.6) : v);
        double[] ru = I.field((x, z, c) -> U[c] + 2.5 * fbm(U[c] / 9, W[c] / 9, sd + 10, 2)), rw = I.field((x, z, c) -> W[c] + 2.5 * fbm(U[c] / 9, W[c] / 9, sd + 11, 2)), dr = I.seg(ru, rw, sea).d(), d2 = I.seg(ru, W, out).d(); for (int c = 0; c < I.n2; c++) dr[c] = Math.min(dr[c], d2[c] + .8);
        double[] dc = I.field((x, z, c) -> hypot(U[c] - cu, (W[c] - cw) * 1.1) + 3.2 * fbm(U[c] / 9, W[c] / 9, sd + 12, 3)); I.edit(h, (v, x, z, c) -> { if (dr[c] <= 8) v = Math.min(v, -4 + 5 * sm(4.4, 8, dr[c])); return dc[c] < CR ? -3.8 + 4.2 * sm(CR - 6, CR, dc[c]) : v; });
        // one dry hummock big enough to build on
        double hu = cu + sg * r.uniform(44, 52), hw = cw + r.uniform(-14, 10); double[] dh = I.field((x, z, c) -> hypot((U[c] - hu) / 1.15, W[c] - hw) + 3 * fbm(U[c] / 11, W[c] / 11, sd + 13, 3)); I.edit(h, (v, x, z, c) -> dh[c] < 21 && dr[c] > 6 ? Math.max(v, Math.min(1 + (21 - dh[c]) * .6, 5 + .8 * fbm(U[c] / 14, W[c] / 14, sd + 14, 2))) : v);
        // out to sea: mud fingers, then the shelf
        I.edit(h, (v, x, z, c) -> { double t = sm(.97, 1.10, q[c]); v = v * (1 - t) + t * Math.min(v, -1.2 - 13 * sm(1.05, 1.5, q[c])); if (dc[c] < CR + 5 && dr[c] < 8.5) v = Math.min(v, -3); return dr[c] > 9 ? v : Math.min(v, -4 + 5 * sm(5.4, 9, dr[c])); }); Small.taper(I, h, .80); I.shelf(h, .86, .99); I.ground(h); I.strata(new Mat[]{STONE, TUFF}, 3, 3);
        byte[] top = new byte[I.n2]; for (int c = 0; c < I.n2; c++) top[c] = dh[c] < 15 ? p.hum.id : h[c] > 2.2 - .9 * fbm(U[c] / 7, W[c] / 7, sd + 15, 3) ? p.gr.id : p.mud.id; I.skin(top, Opt.o().under(MUD).depth(4).on(STONE, TUFF).beach(null).slope(3).bed(MUD)); int[] f = I.floor();
        I.patch(DIRT, (x, z, c) -> f[c] < S && fbm(U[c] / 8, W[c] / 8, sd + 16, 2) > .15); I.patch(GRAVEL, (x, z, c) -> f[c] < S - 2 && dr[c] < 3.5 && fbm(U[c] / 5, W[c] / 5, sd + 17, 2) > .1); I.flood();
        // mother tree: hollow, straddling the pool on arched roots a raft can sail under (the two in front stand apart as a gate)
        double MH = r.uniform(38, 48); int kr = r.integers(7, 10); double a0 = Math.PI / 2 + Math.PI / kr;
        for (int i = 0; i < kr; i++) { double o = a0 + i / (double) kr * TAU + r.uniform(-.1, .1) + (i == 0 ? .2 : i == kr - 1 ? -.38 : 0), L = r.uniform(14, 18), y0 = r.uniform(12, 15); I.tube(new double[][]{w(I, cu + 2 * Math.cos(o), cw + 2 * Math.sin(o), y0 + 2), w(I, cu + L * .45 * Math.cos(o), cw + L * .45 * Math.sin(o), y0 - 1), w(I, cu + L * .78 * Math.cos(o + .08), cw + L * .78 * Math.sin(o + .08), y0 * .52), w(I, cu + L * Math.cos(o + .12), cw + L * Math.sin(o + .12), -5)}, new double[]{2.6, 1.9, 1.5, 1.2}, p.lg); }
        double tu = r.uniform(-4, 4), tw = r.uniform(-4, 4); I.tube(new double[][]{w(I, cu, cw, 11), w(I, cu + tu * .3, cw + tw * .3, MH * .6), w(I, cu + tu, cw + tw, MH)}, new double[]{5.4, 3.9, 3.0}, p.lg); int nb = r.integers(6, 9);
        for (int i = 0; i < nb; i++) {
            double o = i / (double) nb * TAU + r.uniform(-.3, .3), L = r.uniform(11, 18), y = MH * r.uniform(.72, .98); I.tube(new double[][]{w(I, cu + tu * .8, cw + tw * .8, y - 6), w(I, cu + tu + L * .5 * Math.cos(o), cw + tw + L * .5 * Math.sin(o), y), w(I, cu + tu + L * Math.cos(o), cw + tw + L * Math.sin(o), y + 3)}, new double[]{1.7, 1.2, .8}, p.lg);
            for (int j = 0; j < 4; j++) { double e = L * r.uniform(.6, 1.15), a = o + r.uniform(-.3, .3); double[] c = w(I, cu + tu + e * Math.cos(a), cw + tw + e * Math.sin(a), y + r.uniform(2, 6)); double R = r.uniform(4, 6.5); r.random(); I.ball(c[0], c[1], c[2], R, p.ml, r.uniform(2, 3.2), false); }
            for (int j = 0; j < 7; j++) { double e = L * r.uniform(.4, 1.2), a = o + r.uniform(-.35, .35); double[] c = w(I, cu + tu + e * Math.cos(a), cw + tw + e * Math.sin(a), y + 1); int d = r.integers(5, 15); for (int k = 0; k < d; k++) I.put(c[0], c[1] - k, c[2], p.vine, false); }
        }
        for (int i = 0; i < 5; i++) { double o = r.uniform(0, TAU), e = r.uniform(0, 6); double[] c = w(I, cu + tu + e * Math.cos(o), cw + tw + e * Math.sin(o), MH + r.uniform(3, 6)); double R = r.uniform(5, 7); I.ball(c[0], c[1], c[2], R, p.ml, r.uniform(2.5, 3.5), false); }
        // shrine-like hollow in the trunk with glowing fruit
        double[] ho = I.w(cu, cw + 2), ce = I.w(cu, cw); I.ball(ho[0], 14, ho[1], 3.4, null, 3);
        // one great root has fallen across the pool: the way up to the hollow, on the side toward the hummock
        double[][] root = new double[24][]; for (int i = 0; i < 24; i++) { double t = i / 23., o = .35 * Math.sin(t * 3), e = (CR + 2) * (1 - t); root[i] = w(I, cu + sg * e * Math.cos(o), cw + 1 + e * Math.sin(o), 1 + 11 * Math.min(1, t / .84)); }
        for (int i = 0; i < 23; i++) I.tube(new double[][]{{root[i][0], root[i][1] - 2.6, root[i][2]}, {root[i + 1][0], root[i + 1][1] - 2.6, root[i + 1][2]}}, 1.5, p.lg); I.built(() -> Small.climb(I, root, 1.5, 4, 2, p.lg, p.lg)); I.built(() -> { I.put(ce[0], 11, ce[1], p.lg); I.put(ce[0], 13, ce[1], AIR); }); I.chest(ce[0], 12, ce[1], "main");
        for (int i = 0; i < 16; i++) { double o = r.uniform(0, TAU), e = r.uniform(4, 12); double[] c = w(I, cu + e * Math.cos(o), cw + e * Math.sin(o), r.uniform(9, 16)); I.put(c[0], c[1], c[2], GLOWSTONE, false); }
        double[] room = Small.flat(I, I.mask((x, z, c) -> dh[c] < 16), 8, 16);
        // the swamp itself: dense on the banks, open over the route
        int[] f1 = I.floor(); double[] rnd = r.random(I.n2); int[] sp = java.util.stream.IntStream.range(0, I.n2).filter(c -> { int y = f1[c] - S + 1; return rnd[c] < .12 && y >= 0 && y <= 4 && dr[c] > 9.6 && dc[c] > CR + 3 && dh[c] > 17; }).toArray(); r.shuffle(sp); boolean[] used = new boolean[I.n2];
        for (int c : sp) { int x = c % n, z = c / n; if (used[c] || Math.min(z, x) < 8 || Math.max(z, x) > n - 9) continue; int g = fbm(U[c] / 20, W[c] / 20, sd + 18, 2) > -.25 ? 4 : 7; for (int i = z - g; i <= z + g; i++) for (int j = x - g; j <= x + g; j++) used[i * n + j] = true; Mat lf = r.random() < .85 ? p.lf : p.lf2; mangrove(I, I.X[c], I.Z[c], p.lg, lf, r.uniform(.8, 1.3), p.vine); }
        I.plant(new String[]{p.tree}, .05, SmallKit.p().where((x, z, c) -> dh[c] > 13 && dh[c] < 20 ? 1 : 0).lo(3).gap(5)); I.scatter(LEAVES_ACACIA, .05, Opt.o().where((x, z, c) -> dh[c] > 14 ? 1 : 0).lo(1).hi(4)); I.scatter(KELP, .04, Opt.o().where((x, z, c) -> dr[c] > 5 ? 1 : 0).sea().height(1, 3)); Small.trim(I);
        // no branch hangs into the lanes a raft takes
        for (int c = 0; c < I.n2; c++) if (dr[c] < 5.5) for (int y = S; y < S + 10; y++) if (Mat.kind(I.get(c, y)) == 4 || I.is(c, y, p.lg) && dc[c] > CR + 4) I.set(c, y, AIR);
        // rewards on the dry hummock and at the end of a blind lane, far from the true way
        boolean[] calm = Small.calm(I, 1, 6); int dry = Small.best(I, (x, z, c) -> calm[c] && dh[c] < 14, (x, z, c) -> dh[c]), blind = Small.best(I, (x, z, c) -> calm[c] && q[c] < .92 && dh[c] > 40 && dc[c] > CR + 12, (x, z, c) -> -dr[c]);
        if (dry >= 0) Small.chest(I, dry, "side"); if (blind >= 0) { Small.chest(I, blind, "secret"); I.secret(I.X[blind], I.at(I.X[blind], I.Z[blind]), I.Z[blind]); I.label(I.X[blind], I.Z[blind], "Secret: cache in a blind lane"); }
        for (int i : new int[]{3, 9, 15}) if (i < rt.length - 6) { double[] o = I.w(rt[i][0] + 7, rt[i][1]); for (int y = Math.max(I.at(o[0], o[1]) - 1, -5); y < 4; y++) I.put(o[0], y, o[1], p.lg != LOG_PALE ? LOG_PALE : LOG_DARK); I.put(o[0], 4, o[1], LANTERN); } // lantern stakes mark the true channel
        double[] ld = I.w(rt[0][0], rt[0][1] - 3); I.raft(ld[0], ld[1]); I.label(ld[0], ld[1], "Landing: channel mouth", 0); double[] o3 = rt[rt.length / 3], o4 = bk[bk.length / 2 + 2]; I.lab(o3[0], o3[1], "Lantern stakes mark the way", 0); I.lab(cu, cw, "Mother tree over the hidden pool", (int) MH); I.lab(hu, hw, "Dry hummock: build here"); I.lab(o4[0], o4[1], "Back way out", 0);
        int land = Small.best(I, (x, z, c) -> calm[c] && I.floor(c) < S + 3, (x, z, c) -> hypot(x - ld[0], z - ld[1])); double lx = land < 0 ? ld[0] : I.X[land], lz = land < 0 ? ld[1] : I.Z[land]; I.landing(lx, lz, 5); if (room != null) I.site(room[0], room[1], (int) room[2]);
        // the pack's swamp trees grow in water too: keep them out of the lanes
        for (double[][] l : new double[][][]{sea, out}) for (int i = 0; i + 1 < l.length; i++) { double[] s = I.w(l[i][0], l[i][1]), e = I.w(l[i + 1][0], l[i + 1][1]); int k = Math.max(1, (int) (hypot(e[0] - s[0], e[1] - s[1]) / 6)); for (int j = 0; j < k; j++) { double x = s[0] + (e[0] - s[0]) * j / k, z = s[1] + (e[1] - s[1]) * j / k; I.protect(x - 6, -4, z - 6, x + 6, 14, z + 6); } } I.protect(ce[0] - 19, -5, ce[1] - 19, ce[0] + 19, MH + 12, ce[1] + 19);
        double[] go = I.w(o4[0], o4[1]), hm = I.w(hu, hw); I.mustSail("the lanes to the pool", ce[0], ce[1], 14); I.mustSail("the back way out", go[0], go[1], 6); I.mustWalk("root up to the hollow", lx, lz, ce[0], 12, ce[1], 2); I.mustWalk("hummock", lx, lz, hm[0], hm[1], 8); if (blind >= 0) I.mustWalk("cache", lx, lz, I.X[blind], I.Z[blind], 3);
        I.yaw = I.ang + r.uniform(-10, 10); I.pitch = 31; I.light = p.light; I.zoom = 1.08; I.atX = I.w(0, 2)[0]; I.atY = 10; I.atZ = I.w(0, 2)[1]; return I;
    }
    private static double[] w(SmallKit I, double u, double w, double y) { double[] o = I.w(u, w); return new double[]{o[0], y, o[1]}; }
}
