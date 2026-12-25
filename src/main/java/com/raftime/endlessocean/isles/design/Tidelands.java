package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Tidelands: braided sand bars cut by raft channels, a crescent dune and a stranded ship. Port of small.py tidelands. */
public final class Tidelands implements Blueprint {
    private record P(String n, Mat sand, Mat wet, Mat mud, Mat gr, Mat[] rk, String light, double temp, double humid) {}
    private static final P[] PAL = {
        new P("gold sand", SAND, SANDSTONE, CLAY, GRASS_DRY, new Mat[]{STONE, ANDESITE, TUFF}, "day", .7, -.5),
        new P("grey mudflat, storm", GRAVEL, MUD, CLAY, GRASS_COLD, new Mat[]{BASALT, BLACKSTONE, DEEPSLATE}, "storm", -.3, -.6),
        new P("red sand, sunset", RED_SAND, TERRACOTTA_ORANGE, TERRACOTTA_BROWN, GRASS_DRY, new Mat[]{TERRACOTTA, TERRACOTTA_WHITE, TERRACOTTA_BROWN}, "sunset", .7, -.8)};
    private static final double LEAN = .24;

    @Override public Volume build(long seed) {
        final int n = 180; SmallKit I = new SmallKit(n, 72, seed, 26); Rng r = I.r; P p = PAL[mod((int) seed, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; double[] U = I.U, W = I.W; final long sd = seed * 7; final int S = I.sea;
        double[] wu = I.field((x, z, c) -> U[c] + 9 * fbm(x / 34, z / 34, sd + 1, 3)), ww = I.field((x, z, c) -> W[c] + 9 * fbm(x / 34, z / 34, sd + 2, 3));
        // broad tidal apron: a long teardrop laid down by the current
        double[] h = I.field((x, z, c) -> -1.6 - 11 * sm(.72, 1.12, hypot(wu[c] / 80, ww[c] / 56)) - 1.2 * fbm(U[c] / 16, W[c] / 16, sd + 3, 3));
        // braided bars: sinuous tapered ribbons that split and rejoin downstream
        int nb = r.integers(5, 8); List<double[][]> bars = new ArrayList<>();
        for (int i = 0; i < nb; i++) {
            double w0 = (i / (nb - 1.) - .5) * 78 + r.uniform(-4, 4), l = (66 - Math.abs(w0) * .62) * r.uniform(.72, 1.05), u0 = r.uniform(-12, 12), ph = r.uniform(0, TAU), am = r.uniform(5, 9), t0 = r.uniform(5, 8); double[] ts = linspace(-1, 1, 14); double[][] pts = new double[14][];
            for (int k = 0; k < 14; k++) pts[k] = new double[]{u0 + l * ts[k], w0 * (1 - .25 * ts[k]) + am * Math.sin(2.6 * ts[k] + ph)};
            Volume.Line s = I.seg(wu, ww, pts); int q = i; I.edit(h, (v, x, z, c) -> { double wd = t0 * Math.pow(Math.sin(Math.PI * clip(s.t()[c], .02, .98)), .6) * (1 + .45 * fbm(U[c] / 13, W[c] / 13, sd + 9 + q, 2)), k = 1 - s.d()[c] / Math.max(wd, .5); return Math.max(v, k > 0 ? .2 + 2.2 * Math.pow(clip(k, 0, 1), .8) : k > -1 ? -2.2 + 2.2 * (k + 1) : -99); }); bars.add(pts);
        }
        // the big flat bar that carries the dune
        double du = r.uniform(-20, -6), dw = r.uniform(-14, -4); double[] dd = I.field((x, z, c) -> hypot((wu[c] - du) / 34, (ww[c] - dw) / 21)); I.edit(h, (v, x, z, c) -> Math.max(v, dd[c] < 1 ? .6 + 3 * Math.pow(Math.max(1 - dd[c], 0), .6) : -99));
        // channels cut through it all (3-4 deep, 8-10 wide: raft roads)
        double[] mu = I.field((x, z, c) -> wu[c] * .35 + U[c] * .65), mw = I.field((x, z, c) -> ww[c] * .35 + W[c] * .65); int nc = r.integers(2, 4);
        for (int i = 0; i < nc; i++) {
            double u0 = i > 0 ? r.uniform(-46, 46) : du + r.uniform(36, 44), k = r.uniform(-14, 14); double[] ts = linspace(-1, 1, 7); double[][] pts = new double[7][]; for (int j = 0; j < 7; j++) pts[j] = new double[]{u0 + k * ts[j] + 10 * Math.sin(3 * ts[j] + i * 2), 62 * ts[j]};
            double[] d = I.seg(mu, mw, spline(pts, 4)).d(); I.edit(h, (v, x, z, c) -> d[c] < 8 && dd[c] > 1.02 ? Math.min(v, -4 + 3.6 * sm(3.2, 8, d[c])) : v);
        }
        // tidal pools: shallow bowls with a raised lip on the bars
        int pools = 0; for (int e = 0; e < 60; e++) {
            double a = r.uniform(-62, 62), b = r.uniform(-42, 42); double[] o = I.w(a, b); int j = (int) (o[0] + n / 2.), i = (int) (o[1] + n / 2.); double R = r.uniform(3, 6.5); if (!(i > 0 && i < n && j > 0 && j < n)) continue; double g = h[i * n + j]; if (!(g > 1.2 && g < 3.4) || hypot(a - du, b - dw) < 13) continue;
            I.edit(h, (v, x, z, c) -> { double d = hypot(U[c] - a, (W[c] - b) * 1.5) / R; if (d > 1.8) return v; d += .22 * fbm(U[c] / 4, W[c] / 4, sd + 40, 2); return d < 1 ? -1.4 + 1.6 * d * d : d < 1.45 && v > .3 ? Math.max(v, 1.6) : v; }); if (++pools > 9) break;
        }
        // sand ripples on wet flats, one block high
        I.edit(h, (v, x, z, c) -> v > .4 && v < 1.9 ? v + .35 * Math.sin((U[c] * .55 + W[c] + 5 * fbm(U[c] / 14, W[c] / 14, sd + 5, 2)) / 1.75) : v);
        // crescent dune: gentle windward back, steep slip face, horns downwind
        double H = r.uniform(10, 14); double[] db = I.field((x, z, c) -> ww[c] * .3 + W[c] * .7 - dw), bow = I.field((x, z, c) -> wu[c] * .3 + U[c] * .7 - du + .022 * db[c] * db[c]);
        I.edit(h, (v, x, z, c) -> {
            double w = bow[c], b = db[c], pr = (w < 0 ? Math.pow(sm(-27, 0, w), 1.15) : 1 - sm(0, 10, w)) * Math.pow(clip(1 - b / 23 * (b / 23), 0, 1), 1.3), e = (b - 12) / 9, sec = .42 * (w < -9 ? sm(-24, -9, w) : 1 - sm(-9, -2, w)) * clip(1 - e * e, 0, 1);
            return pr > .02 || sec > .02 ? Math.max(v, 2 + H * Math.max(pr, sec)) : v; });
        Small.taper(I, h, .60); I.shelf(h, .90, 1.03); I.ground(h); I.strata(p.rk, 2, 3); double[] gn = I.field((x, z, c) -> fbm(U[c] / 7, W[c] / 7, sd + 6, 3)); byte[] top = new byte[I.n2];
        for (int c = 0; c < I.n2; c++) { double w = bow[c], b = Math.abs(db[c]); top[c] = h[c] > 5 && gn[c] + (w > -4 ? .05 * (3 - w) : 0) - (w > 1 ? .35 : 0) - (b > 9 ? .025 * b : 0) > -.05 ? p.gr.id : h[c] < 1.6 ? p.wet.id : p.sand.id; }
        Mat[] on = Arrays.copyOf(p.rk, 4); on[3] = STONE; I.skin(top, Opt.o().under(p.sand).depth(4).on(on).beach(null).slope(9).bed(p.sand)); int[] f = I.floor(); I.patch(p.mud, (x, z, c) -> f[c] < S - 1 && f[c] > S - 6 && fbm(U[c] / 9, W[c] / 9, sd + 8, 3) > .24);
        // storm-side skerries: dark rock teeth at the seaward end
        int kn = r.integers(5, 9), su = r.integers(2) == 0 ? 1 : -1;
        for (int i = 0; i < kn; i++) { double a = su * (64 + r.uniform(-9, 8)), b = (i / (kn - 1.) - .5) * 54 + r.uniform(-3, 3), R = r.uniform(2, 4.6); double[] o = I.w(a, b); I.rock(o[0], Math.min(I.at(o[0], o[1]), 0) + R * .3, o[1], R, p.rk[i % 3], R * r.uniform(.9, 1.5), true); }
        I.flood();
        // stranded ship: keel, curved ribs, one side planked, broken leaning mast
        double[] bi = null; double best = -1; for (double[][] b : bars) { double m = 1e9; for (int k = 4; k < 10; k++) m = Math.min(m, hypot(b[k][0] - du, b[k][1] - dw)); double s = (b[7][1] > dw ? m : 0) + r.uniform(0, 6); if (s > best) { best = s; bi = b[7]; } }
        double su0 = bi[0], sw0 = bi[1], tw = r.uniform(-.35, .35), L = r.uniform(15, 19); Ship G = new Ship(I, su0, sw0, Math.cos(tw), Math.sin(tw));
        for (double t : arange(-L, L + 1, .5)) {
            double b = Math.sqrt(Math.max(0, 1 - t / L * (t / L))); G.put(t, 0, 1, LOG_DARK, true);
            for (double g : linspace(.15, 1.05, 12)) if (t < L * .55 - 6 * g + 2 * Math.sin(t * 1.7) && b > .25) { double y = .8 + 4.9 * (1 - Math.cos(g * 1.75)) * (.5 + .5 * b); G.put(t, -6.2 * b * Math.sin(g * 1.75) + LEAN * y, y, ((int) y + (int) (t / 5)) % 4 != 0 ? PLANKS : PLANKS_DARK, true); }
        }
        for (double t : arange(-L + 2, L - .5, 4.6)) { double b = Math.sqrt(Math.max(0, 1 - t / L * (t / L))); for (int sg = -1; sg < 2; sg += 2) { double hi = 1.12 + r.uniform(-.25, .12); double[][] q = new double[9][]; for (int k = 0; k < 9; k++) { double e = 2.25 * hi * k / 8; q[k] = G.at(t, sg * 6.2 * b * Math.sin(e) + LEAN * 4.8 * (1 - Math.cos(e)), .6 + 4.9 * (1 - Math.cos(e)) * (.5 + .5 * b)); } I.tube(q, .6, LOG_DARK); } }
        I.tube(new double[][]{G.at(-L, 0, 1), G.at(-L - 3, 1, 5), G.at(-L - 4, 1.6, 9)}, .8, LOG_DARK); I.tube(new double[][]{G.at(-3, 0, 1), G.at(-6, 5, 17)}, .8, LOG); I.tube(new double[][]{G.at(-8.6, 1.6, 11), G.at(-2, 7, 12.4)}, .5, LOG_DARK);
        for (double k : arange(0, .7, .06)) for (int y = 0; y < (int) (2 + 5 * (1 - k) + 1.5 * Math.sin(k * 17)); y++) G.put(-8.4 + 6.2 * k, 1.8 + 5 * k, 11 - y, WOOL_WHITE, false);
        double[] sc = G.at(-L + 4, 1, 2); I.built(() -> { I.put(sc[0], 1, sc[2], PLANKS_DARK); I.put(sc[0], 3, sc[2], AIR); }); I.chest(sc[0], 2, sc[2], "secret"); I.secret(sc[0], 2, sc[2]);
        // the look-out: a driftwood post with a lantern on the crest, a chest at its foot; another chest far out on the bars
        int[] fl = I.floor(); double fu = su0, fw = sw0; int crest = Small.best(I, (x, z, c) -> hypot(U[c] - du, W[c] - dw) < 22, (x, z, c) -> -fl[c]); Small.chest(I, crest, "main"); double px = I.X[crest] + 2, pz = I.Z[crest]; Small.post(I, px, pz, 5, LOG_PALE);
        boolean[] calm = Small.calm(I, 2, 4); int bar = Small.best(I, (x, z, c) -> calm[c] && hypot(U[c], W[c]) < 66, (x, z, c) -> -Math.min(hypot(U[c] - fu, W[c] - fw), hypot(U[c] - du, W[c] - dw))); if (bar >= 0) { Small.chest(I, bar, "side"); I.label(I.X[bar], I.Z[bar], "Half buried chest"); }
        double[] room = Small.flat(I, I.mask((x, z, c) -> hypot(U[c] - fu, W[c] - fw) > 20 && fl[c] < S + 6 && Mat.kind(I.get(c, fl[c])) == 1), 10, 20);
        // driftwood and beach grass
        for (int i = 0; i < 26; i++) { double a = r.uniform(-60, 60), b = r.uniform(-42, 42); double[] o = I.w(a, b); int y = I.at(o[0], o[1]); if (y >= 1 && y <= 4 && hypot(a - su0, b - sw0) > 12 && (bar < 0 || hypot(o[0] - I.X[bar], o[1] - I.Z[bar]) > 7)) { double q = r.uniform(0, TAU), l = r.uniform(2, 4.5); I.tube(new double[][]{{o[0], y + .5, o[1]}, {o[0] + l * Math.cos(q), y + .9, o[1] + l * Math.sin(q)}}, .5, r.random() < .6 ? LOG_PALE : LOG); } }
        I.scatter(p.gr == GRASS_DRY ? WHEAT : LEAVES_PALE, .16, Opt.o().lo(5).on(p.gr)); I.scatter(KELP, .22, Opt.o().where((x, z, c) -> fbm(U[c] / 10, W[c] / 10, sd + 30, 2) > .45 ? 1 : 0).sea().height(1, 3)); Small.trim(I); I.scatter(WHEAT, .05, Opt.o().where((x, z, c) -> gn[c] > .2 ? 1 : 0).lo(2).hi(5));
        double[] deep = I.maximum(Volume.real(I.floor()), 9); int m = argmin(I.field((x, z, c) -> Math.abs(hypot(U[c] - su0, W[c] - sw0) - 27) + (deep[c] - S + 1 > -2 ? 999 : 0) + Math.max(hypot(U[c], W[c]) - 60, 0) * 4 - W[c] * .25)); double mx = I.X[m], mz = I.Z[m]; I.raft(mx, mz);
        I.label(mx, mz, "Landing: sail the deep channel"); I.lab(su0, sw0, "Stranded wreck", 8); I.lab(du, dw, "Dune lookout"); I.lab(su * 64, 0, "Skerries on the storm side"); I.lab(du - 24, dw + 8, "Flat bar, dry at every tide");
        I.label(sc[0], sc[2], "Secret: chest under the stern", 2);
        boolean[] dry = Small.calm(I, 1, 3); int beach = Small.best(I, (x, z, c) -> dry[c], (x, z, c) -> hypot(x - mx, z - mz)); double lx = I.X[beach], lz = I.Z[beach]; I.landing(lx, lz, 6); if (room != null) I.site(room[0], room[1], (int) room[2]); double[] sh = I.w(su0, sw0); I.protect(sh[0] - 19, -3, sh[1] - 19, sh[0] + 19, 20, sh[1] + 19);
        I.mustSail("open sea to the wreck", mx, mz, 6); I.mustWalk("beach to the dune", lx, lz, I.X[crest], I.Z[crest], 3); I.mustWalk("beach to the wreck", lx, lz, sc[0], 2, sc[2], 5);
        I.yaw = I.ang + r.uniform(-14, 14); I.pitch = 27; I.light = p.light; I.zoom = 1.42; I.atX = I.w(0, 2)[0]; I.atY = 3; I.atZ = I.w(0, 2)[1]; return I;
    }
    /** Ship axes: t along the keel, s to the side. */
    private record Ship(SmallKit I, double u, double w, double c, double s) {
        double[] at(double t, double e, double y) { double[] o = I.w(u + t * c - e * s, w + t * s + e * c); return new double[]{o[0], y, o[1]}; }
        void put(double t, double e, double y, Mat m, boolean over) { double[] o = at(t, e, y); I.put(o[0], y, o[2], m, over); }
    }
}
