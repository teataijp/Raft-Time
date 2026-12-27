package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.MidKit.*;

/**
 * 050 Split Canyon. A strait runs askew between two ochre plateaus; one thick rock bridge with a brown band through its crown joins their edges above hanging falls, a timber span
 * on wall sockets and stone piers crosses lower down. Pocket beach, building meadow, and a boat grotto in the high wall.
 */
public final class SplitCanyon implements Blueprint {
    private record P(String n, Object[] rock, Mat g, Mat g2, String[] t, double dens, double temp, double humid) {}
    private static final P[] PAL = {new P("ochre desert", new Object[]{SANDSTONE, 5, TERRACOTTA_ORANGE, 2, SANDSTONE, 3, TERRACOTTA_YELLOW, 2, TERRACOTTA_WHITE, 1, TERRACOTTA, 3}, SAND, TERRACOTTA_ORANGE, new String[]{"acacia", "dead"}, .006, .78, -.6),
        new P("red rock savanna", new Object[]{TERRACOTTA_ORANGE, 4, TERRACOTTA, 3, TERRACOTTA_YELLOW, 2, TERRACOTTA_WHITE, 1, TERRACOTTA_ORANGE, 3}, GRASS_DRY, RED_SAND, new String[]{"acacia", "acacia", "bush"}, .018, .68, -.45), new P("pale mesa", new Object[]{SANDSTONE, 6, TERRACOTTA_WHITE, 2, SANDSTONE, 3, TERRACOTTA_YELLOW, 3, DRIPSTONE, 1}, GRASS_DRY, SAND, new String[]{"acacia", "oak", "bush"}, .014, .62, -.5)};
    /** The line of the strait: points one block apart with their normals; k > 0 is the high side. */
    private record Cut(double[][] p, int side) {
        double[] at(double u, double k) { int i = clip((int) Math.rint(u), 1, p.length - 2); double dx = p[i + 1][0] - p[i - 1][0], dz = p[i + 1][1] - p[i - 1][1], l = hypot(dx, dz); return new double[]{p[i][0] - dz / l * k * side, p[i][1] + dx / l * k * side}; }
    }

    @Override public Volume build(long seed) {
        final int n = 346; MidKit I = new MidKit(n, 118, seed, 24); Rng r = I.r; P p = PAL[mod((int) seed - 1, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; final int S = I.sea;
        Sketch plan = new Sketch("47.263342 46.627576 24.6577 24.24", 290, seed); double[] sk = plan.field(I); double[][] ln = plan.line("375463"); double[] g0 = mid(ln[0], ln[1], -1.6), g1 = mid(ln[2], ln[1], -1.6); double bend = r.uniform(-7, 7), dx0 = ln[2][0] - ln[0][0], dz0 = ln[2][1] - ln[0][1], l0 = hypot(dx0, dz0); double[] q0 = {ln[1][0] - dz0 / l0 * bend, ln[1][1] + dx0 / l0 * bend};
        double[][] ax = dense(curve(new double[][]{g0, ln[0], mid(ln[0], q0, .5), q0, mid(q0, ln[2], .5), ln[2], g1}, 2), 1); smooth(ax, 20); double[] west = plan.spot("33"); int mi = ax.length / 2; int sd = (ax[mi + 1][0] - ax[mi - 1][0]) * (west[1] - ax[mi][1]) - (ax[mi + 1][1] - ax[mi - 1][1]) * (west[0] - ax[mi][0]) > 0 ? 1 : -1; Cut K = new Cut(ax, sd);
        Line al = I.seg(ax); int N = ax.length - 1; double[] u = I.field((x, z, c) -> al.t()[c] * N), w = I.field((x, z, c) -> { int i = clip((int) Math.rint(u[c]), 1, N - 1); double q = (ax[i + 1][0] - ax[i - 1][0]) * (z - ax[i][1]) - (ax[i + 1][1] - ax[i - 1][1]) * (x - ax[i][0]); return al.d()[c] * Math.signum(q) * sd; }), dw = al.d();
        // both halves reach to the cut, so that the walls meet it whole
        I.edit(sk, (v, x, z, c) -> { double near = 1 - sm(16, 60, dw[c]), mid = Math.exp(-Math.pow((u[c] - N / 2.) / (N * .27), 4)); return Math.max(v, Math.min(3.0 * near * mid - .4, (v + 1.0) * 2.6)) + .55 * fbm(x / 27, z / 27, seed + 1, 3) + .25 * fbm(x / 9, z / 9, seed + 2, 2); }); double[] out = I.sdist(I.mask((x, z, c) -> sk[c] <= 0));
        double HA = r.uniform(46, 53), HB = r.uniform(35, 40);
        double[] h = I.field((x, z, c) -> {
            if (out[c] > 0) return I.sea(out[c], x, z); double in = -out[c], H = (w[c] > 0 ? HA : HB) * (1 + .13 * fbm(x / 36, z / 36, seed + 4, 2)), v = H * pw(sk[c], 0, .03, .5, .14, 1.1, .36, 1.9, .74, 2.8, .95, 4, 1.02), b = v / 9, f = b - Math.floor(b), hb = (Math.floor(b) + sm(.45, .80, f) * .93 + .07 * f) * 9, k = sm(.0, .3, fbm(x / 26, z / 26, seed + 15, 2) + .15); v = v * (1 - k) + hb * k + 1.3 * fbm(x / 10, z / 10, seed + 16, 2) * sm(6, 14, v);
            return Math.max(.8, Math.min(v, 1 + in * (.35 + .5 * I.bays(x, z)) + 3 * Math.max(0, in - (dw[c] < 34 ? 2 : 12)))); });
        // ---- meadow on the low half, pocket beach in a side gorge
        double fw = N * r.uniform(.44, .52), fb = -99, fu = fw; for (int k = -36; k <= 36; k += 4) { double[] o = K.at(fw + k, -51); double q = Math.min(24, -I.samp(out, o)) + Math.min(0, I.samp(dw, o) - 45) - Math.abs(k) * .1; if (q > fb) { fb = q; fu = fw + k; } } // well inland
        double gu = fu + r.choice(-1, 1) * r.uniform(34, 42); double[] ft = K.at(fu, -r.uniform(48, 54)); double fh = clip(I.samp(h, ft), 14, 30); double[] fq = I.field((x, z, c) -> hypot(x - ft[0], z - ft[1]) + 5 * fbm(x / 13, z / 13, seed + 3, 2)); I.edit(h, (v, x, z, c) -> { double k = 1 - sm(18, 29, fq[c]); return out[c] > -3 ? v : v * (1 - k) + fh * k; });
        // both mouths run on to the open sea, wider the further out
        for (int e = 0; e < 2; e++) { double[] a = ax[e == 0 ? 0 : N], b = ax[e == 0 ? 12 : N - 12]; double l = gap(a, b), ex = (a[0] - b[0]) / l, ez = (a[1] - b[1]) / l; I.edit(h, (v, x, z, c) -> { double t = (x - a[0]) * ex + (z - a[1]) * ez, s = Math.abs((x - a[0]) * ez - (z - a[1]) * ex); return t < -14 ? v : Math.min(v, -9 + Math.max(0, s - 11 - .12 * Math.max(0, t) - 2.5 * fbm(x / 9, z / 9, seed + 21, 2)) * 2.4); }); }
        I.coast(h, .9, K.at(N * .1, 0), K.at(N * .9, 0)); I.edit(h, (v, x, z, c) -> w[c] < 0 && w[c] > -70 ? Math.min(v, Math.max(1.3, 1.3 + Math.max(-w[c] - 21, 0) * .60 + Math.max(0, Math.abs(u[c] - gu - 4 * Math.sin(w[c] / 9)) - 7) * 2.6)) : v); double[][] pr = {K.at(gu, -19), K.at(gu, -36), mid(K.at(gu, -54), K.at(fu, -54), .45), ft}; boolean[] tr = I.trail(h, pr, 3.4, 2, null, 4); double[][] up = dry(I.way);
        // ---- the brook on the high half
        double bw = clip(gu + (gu > fu ? -1 : 1) * r.uniform(52, 60), N * .28, N * .72), bb = -99, bu = bw; for (double q = N * .24; q <= N * .76; q += 3) { if (Math.abs(q - gu) < 38) continue; double m = 26; for (int k = 20; k <= 36; k += 4) for (int e = -1; e <= 1; e += 2) { double[] o = K.at(q, e * k); m = Math.min(m, I.samp(dw, o) < k - 6 ? 0 : I.samp(h, o)); } m -= Math.abs(q - bw) * .05; if (m > bb) { bb = m; bu = q; } } // where both edges are high enough to carry a bridge
        double ru = bu + r.choice(-1, 1) * r.uniform(20, 26); Chan ch = I.river(h, new double[][]{K.at(ru + 14, 58), K.at(ru + 5, 36), K.at(ru, 24), K.at(ru, 9)}, 3, 4.4, 3, Double.NaN); I.ground(h);
        Volume.N3 N3 = I.noise3(17, 8, 17, 3, 5); double hw0 = r.uniform(13.5, 15.5); double[] hw = I.field((x, z, c) -> hw0 + 3 * fbm(u[c] / 19, Math.signum(w[c]) * 3, seed + 6, 2)), nw = I.noise(40, 8, 4); I.carve((c, yy, m) -> { int y = yy - S; if (dw[c] < 10 && y > -8 && y < 24) return true; if (y < -11 || dw[c] > 32) return false; double b = hw[c] + Math.max(y, 0) * .06 + (mod(y + 2 * nw[c], 11) < 4 ? 2.4 : 0) - (mod(y, 17) < 3 ? 1.6 : 0); return dw[c] < b + 2.4 && (dw[c] < b - 2.4 || dw[c] < b + 2.4 * N3.at(c, yy)); });
        I.lips(6, (x, z, c) -> dw[c] < 30);
        return spans(I, r, p, K, N, u, w, dw, out, h, hw0, HA, HB, fu, gu, bu, ru, ft, fq, fh, pr, tr, up, ch, N3);
    }

    /** Takes the tight bends out of the strait, so that lines across it do not meet. */
    private static void smooth(double[][] a, double s) { for (int j = 0; j < 2; j++) { double[] q = new double[a.length]; for (int i = 0; i < q.length; i++) q[i] = a[i][j]; q = gauss1(q, s, true); for (int i = 0; i < q.length; i++) a[i][j] = q[i]; } }

    private Volume spans(MidKit I, Rng r, P p, Cut K, int N, double[] u, double[] w, double[] dw, double[] out, double[] h, double k0, double HA, double HB, double fu, double gu, double bu, double ru, double[] ft, double[] fq, double fh, double[][] pr, boolean[] tr, double[][] up, Chan ch, Volume.N3 N3) {
        final int S = I.sea, ny = I.ny; final long seed = I.seed;
        // ---- the rock bridge: haunches in steps, a crown four thick, set in the same bed on both walls
        double hb = I.samp(h, K.at(bu, -k0 - 7)), ha = I.samp(h, K.at(bu, k0 + 7)), ta = Math.min(ha, hb + r.uniform(2, 6)), wide = r.uniform(4.6, 6), R = k0 + 8; boolean[] arch = new boolean[I.n2]; double[] top = new double[I.n2];
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], v = clip(w[c] / R, -1.4, 1.4), av = Math.abs(v), bb = Math.abs(u[c] - bu - 3 * Math.sin(w[c] / 11)), wd = wide * (1 + .55 * Math.max(0, av - .25)); if (dw[c] >= R + 5 || bb >= wd + 1.1 * fbm(x / 6, z / 6, seed + 4, 2)) continue;
            double tp = Math.rint(hb + (ta - hb) * sm(-1, 1, v) + 2.6 * Math.cos(clip(v, -1, 1) * 1.55) - 1.6 * Math.pow(bb / wd, 2)), step = Math.floor(17 * Math.pow(Math.min(1, av), 2.2) / 3) * 3, und = tp - 4.6 - step - 1.2 * Math.max(0, fbm(x / 7, z / 7, seed + 5, 2)); arch[c] = true; top[c] = tp; for (int y = (int) und; y < tp && y + S < ny; y++) if (I.get(c, y + S) == 0) I.set(c, y + S, STONE); }
        for (int c = 0; c < I.n2; c++) if (Math.abs(u[c] - bu - 3 * Math.sin(w[c] / 11)) < 3 && w[c] > R - 4 && w[c] < R + 24) { int t = Math.min((int) (ta + (w[c] - R + 4) * .75), (int) h[c]), e = t + S + (h[c] - t > 9 ? 5 : 60); for (int y = Math.max(0, t + S); y < Math.min(ny, e); y++) I.set(c, y, AIR); }
        // ---- grotto in the high wall, open for a raft; hollows higher up
        double cu = bu + (ru > bu ? -1 : 1) * r.uniform(20, 26); double[] c0 = K.at(cu, 9), c1 = K.at(cu + 3, 26), c2 = K.at(cu + 6, 42), e2 = K.at(cu + 8, 51); I.tube(new double[][]{{c0[0], 2, c0[1]}, {c1[0], 2, c1[1]}, {c2[0], 2, c2[1]}}, new double[]{11, 11, 11}, null); I.ball(c2[0], 2, c2[1], 14, null, 11); I.cyl(e2[0], -9, 0, e2[1], 7.5, STONE, 6);
        int nc = r.integers(4, 7); for (int j = 0; j < nc; j++) { double t = N * r.uniform(.25, .75); int k = r.choice(-1, 1); if (Math.abs(t - bu) < 13 || Math.abs(t - ru) < 9 || Math.abs(t - cu) < 16) continue; double y = r.uniform(12, 26); double[] f0 = K.at(t, k * 12), f1 = K.at(t + 3, k * 23), f2 = K.at(t + 7, k * 30); I.tube(new double[][]{{f0[0], y, f0[1]}, {f1[0], y, f1[1]}, {f2[0], y - 1, f2[1]}}, new double[]{r.uniform(3, 4.4), 2.8, 2.2}, null); }
        I.lips(5, (x, z, c) -> !arch[c] && dw[c] < 44);
        // ---- beds that lean along the canyon, and one brown band unbroken from wall to wall through the crown
        double al = Math.atan2(K.p[N * 2 / 3][1] - K.p[N / 3][1], K.p[N * 2 / 3][0] - K.p[N / 3][0]); I.dips(p.rock, al + .4, r.uniform(.04, .10) * r.choice(-1, 1), 4); for (int c = 0; c < I.n2; c++) if (dw[c] < 64) { double t = arch[c] ? top[c] : hb + (ta - hb) * sm(-1, 1, clip(w[c] / R, -1, 1)) + 2.6 * Math.cos(clip(w[c] / R, -1, 1) * 1.55) + (dw[c] > R ? .03 * (dw[c] - R) : 0); for (int k = 2; k <= 3; k++) { int y = S + (int) Math.rint(t) - k; if (y > 2 && y < ny && I.hard(c, y)) I.set(c, y, TERRACOTTA_BROWN); } }
        I.tidy(400); byte[] T = new byte[I.n2]; for (int c = 0; c < I.n2; c++) T[c] = (fq[c] < 15 && p.g == SAND ? GRASS_DRY : fbm(I.X[c] / 14, I.Z[c] / 14, seed + 9, 2) > .3 ? p.g2 : p.g).id; I.skin(T, Opt.o().on(on(p.rock)).under(p.g == SAND ? SANDSTONE : DIRT).slope(1.9).bed(SAND).where((x, z, c) -> arch[c] && dw[c] < k0 + 2 ? 0 : 1)); I.shore(p.g, SAND, GRAVEL); I.path(curve(pr), 2.8, TERRACOTTA_WHITE); I.pour(ch, WATER); I.flood();
        // ---- the hanging falls, and a pool worn into the shelf below them
        int Le = (int) ch.low(); for (double s : arange(-3.5, 11, .5)) for (double g : arange(-1.9, 2, .5)) { double[] c = K.at(ru + g, k0 - 2 + s); int i = I.cell(c[0], c[1]); if (I.free(i, S + Le - 1)) { I.set(i, S + Le - 1, WATER); if (I.free(i, S + Le - 2) && s > -1.5) for (int y = S + Le - 2; y > S + Le - 6 && I.free(i, y); y--) I.set(i, y, (Mat) p.rock[0]); } } for (double g : arange(-1.9, 2, .5)) for (double s : new double[]{-3.5, -3, -4}) { double[] c = K.at(ru + g, k0 - 2 + s); int i = I.cell(c[0], c[1]); for (int y = S; y < S + Le; y++) if (I.free(i, y)) I.set(i, y, WATER); }
        // ---- the timber span: sockets in both walls, two pairs of stone piers, braces under the deck
        double tu = bu + (gu > bu ? 1 : -1) * r.uniform(24, 30); if (Math.abs(tu - gu) < 14) tu = gu + Math.signum(tu - gu + .01) * 15; if (Math.abs(tu - ru) < 9) tu += tu > ru ? 8 : -8; int deck = 14; double Tu = tu; List<double[]> way = timber(I, K, tu, k0, deck, p, h, fh); double[][] dk = way.toArray(double[][]::new);
        return rest(I, r, p, K, N, u, w, dw, out, h, k0, fu, gu, bu, ru, cu, Tu, ft, fq, tr, up, ch, arch, c0, c1, c2, e2, R, hb, ta, dk, deck, Le);
    }

    /** Lays the lower crossing and returns its deck as (x, z, height), from the low side to the high side with a stair cut up into the high wall. */
    private static List<double[]> timber(MidKit I, Cut K, double tu, double k0, int deck, P p, double[] h, double fh) {
        final int S = I.sea, ny = I.ny; List<double[]> way = new ArrayList<>(); double a = -k0 - 9, b = k0 + 9; double[] A = K.at(tu, a), B = K.at(tu, b); double l = gap(A, B), ux = (B[0] - A[0]) / l, uz = (B[1] - A[1]) / l; boolean ew = Math.abs(ux) > Math.abs(uz); String ax = ew ? "x" : "z", cr = ew ? "z" : "x"; int m = (int) l;
        I.built(() -> {
            // sockets: short dry galleries in the rock where the deck comes in
            for (double t = 0; t <= m; t += .5) for (double e = -2.5; e <= 2.5; e += .5) { int c = I.cell(A[0] + ux * t - uz * e, A[1] + uz * t + ux * e); boolean rail = Math.abs(e) > 1.8; if (Math.abs(e) <= 2 || !rail) for (int y = S + deck; y < S + deck + 4; y++) if (I.hard(c, y) && !I.blocks.containsKey(c * ny + y)) I.set(c, y, AIR); if (I.hard(c, S + deck - 1) && !I.blocks.containsKey(c * ny + S + deck - 1)) continue; I.lay(c, S + deck - 1, "spruce_planks", PLANKS_DARK); if (Math.abs(e) < .3 || Math.abs(Math.abs(e) - 2) < .3) { if (I.free(c, S + deck - 2)) I.lay(c, S + deck - 2, "stripped_spruce_log[axis=" + ax + "]", LOG_DARK); } }
            for (int s = 0; s < 2; s++) { double t = l * (s == 0 ? .5 - 9.0 / l : .5 + 9.0 / l); for (int e = -1; e <= 1; e += 2) { double px = A[0] + ux * t - uz * e * 2.5, pz = A[1] + uz * t + ux * e * 2.5; for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) { if (Math.abs(dx) + Math.abs(dz) == 2) continue; int c = I.cell(px + dx, pz + dz); for (int y = S + deck - 3; y > 1; y--) { if (I.hard(c, y) && !I.is(c, y, PLANKS_DARK)) break; I.lay(c, y, y % 5 == 0 ? "cut_sandstone" : "smooth_sandstone", SANDSTONE); } if (I.free(c, S + deck - 2)) I.lay(c, S + deck - 2, "stripped_spruce_log[axis=" + cr + "]", LOG_DARK); } } }
            for (double t = 1; t < m; t += 1) for (int e = -1; e <= 1; e += 2) { int c = I.cell(A[0] + ux * t - uz * e * 2.4, A[1] + uz * t + ux * e * 2.4); if (I.is(c, S + deck - 1, PLANKS_DARK) && I.free(c, S + deck)) { I.lay(c, S + deck, "spruce_fence", PLANKS_DARK); if ((int) t % 8 == 4 && I.free(c, S + deck + 1)) I.lay(c, S + deck + 1, "lantern[hanging=false]", LANTERN); } }
        });
        for (double t = 0; t <= m; t++) way.add(new double[]{A[0] + ux * t, A[1] + uz * t, deck}); return way;
    }

    private Volume rest(MidKit I, Rng r, P p, Cut K, int N, double[] u, double[] w, double[] dw, double[] out, double[] h, double k0, double fu, double gu, double bu, double ru, double cu, double tu, double[] ft, double[] fq, boolean[] tr, double[][] up, Chan ch, boolean[] arch, double[] c0, double[] c1, double[] c2, double[] e2, double R, double hb, double ta, double[][] dk, int deck, int Le) {
        final int S = I.sea; final long seed = I.seed; Mat tread = TERRACOTTA_WHITE;
        // ways: over the rock, over the timber, both on up to the high half; stairs run in the walls beside the canyon
        List<double[]> over = new ArrayList<>(); double last = 0; for (double k = -R - 8; k < R + 60; k++) { double[] o = K.at(bu + 3 * Math.sin(k / 11), k); double y = I.at(o[0], o[1]); if (k > -R - 7) y = clip(y, last - .7, last + .7); last = y; over.add(new double[]{o[0], o[1], y}); if (k > R && Math.abs(I.at(o[0], o[1]) - y) < 1) break; } I.tread(over.toArray(double[][]::new), 3, (Mat) p.rock[0], 4);
        double[][] ea = stair(I, K, dk[0], tu, -1, k0, deck, ft, h), eb = stair(I, K, dk[dk.length - 1], tu, 1, k0, deck, null, h); I.treads(2.4, tread, 4, ea, eb); I.tread(Arrays.copyOf(up, Math.max(2, up.length - 5)), 2.6, tread, 4);
        I.loot(e2[0], 1, e2[1], "secret"); double[] nc = K.at(cu + 8, 56); int ni = I.cell(e2[0] - 3, e2[1] + 1); if (I.free(ni, S + 1) && I.hard(ni, S)) I.set(ni, S, SHROOMLIGHT);
        // ---- plants
        boolean[] no = I.grow(I.mask((x, z, c) -> tr[c] || ch.k()[c] || arch[c]), 2), cl = I.mask((x, z, c) -> !no[c] && fq[c] > 17 && dw[c] > 21); I.plant(p.t, p.dens, Trees.of((x, z, c) -> cl[c] ? sm(-.35, .35, fbm(x / 22, z / 22, seed + 12, 2)) : 0).gap(5, 3)); I.plant("bush", .012, Trees.of((x, z, c) -> cl[c] || ch.k()[c] ? 1 : 0).gap(3, 3).size(.6, .9)); I.vines(.03, 3, 11, 0, (x, z, c) -> Math.abs(u[c] - ru) < 20 && dw[c] < 28 ? 1 : .1); I.talus(.02, first(p.rock, 3), (x, z, c) -> dw[c] > 25 && !no[c] ? 1 : 0); I.coral(.03, (x, z, c) -> dw[c] > 30 ? 1 : 0);
        int[] f = I.floor(); Rng x0 = I.extra; for (int t = 0; t < 700; t++) { int c = x0.integers(I.n2); if (f[c] <= S + 3 || no[c] || dw[c] < 20 || !I.is(c, f[c], SAND) || !I.free(c, f[c] + 1)) continue; boolean open = true; for (int d : new int[]{1, -1, I.nx, -I.nx}) open &= I.free(c + d, f[c] + 1) && I.free(c + d, f[c] + 2); if (!open) continue; if (x0.random() < .5) { int k = x0.integers(1, 4); for (int e = 1; e <= k; e++) { boolean ok = true; for (int d : new int[]{1, -1, I.nx, -I.nx}) ok &= I.free(c + d, f[c] + e); if (ok) I.lay(c, f[c] + e, "cactus", MOSS); else break; } } else I.lay(c, f[c] + 1, "dead_bush", BAMBOO); }
        double[] b0 = K.at(gu, -20); I.sweep(400); I.arrive(I.beach(b0[0], b0[1]), 5); I.join(tread, new double[]{ft[0], ft[1], I.at(ft[0], ft[1])}, over.get(3), ea[ea.length - 1], over.get(over.size() - 1)); double[] hi = K.at(N * .5 + 10, 62); I.cache("main", hi, 45, BRICK_MOSSY, (Mat) p.rock[2]); I.cache("side", K.at(fu + (gu > fu ? -40 : 40), -62), 40, SANDSTONE, GRAVEL); I.cache("side", K.at(N * .3, 50), 45, SANDSTONE, GRAVEL);
        I.route("pocket beach to the meadow", ft, 22); I.route("over the rock bridge", K.at(bu, R + 3), 8); double[] md = dk[dk.length / 2]; I.route("onto the timber span", md[0], deck, md[1], 3); I.route("up to the high half", hi, 25); I.secret(e2[0], 1, e2[1]); I.route("boat grotto", e2[0], 1, e2[1], 3);
        double[] m0 = K.at(N * .30, 0), m1 = K.at(N * .70, 0), mc = K.at(N * .5, 0); I.mustSail("through the strait", m0[0], m0[1], 10); I.mustSail("the other mouth", m1[0], m1[1], 10); I.mustSail("under the bridges", mc[0], mc[1], 9); I.mustSail("boat grotto by raft", c1[0], c1[1], 8);
        I.keep(K.at(bu, 0), R + 4, 0, 80); I.keep(K.at(tu, 0), k0 + 11, -8, deck + 8); I.keep(c2, 17, -12, 16); double[] fl = K.at(ru, k0 - 5.5); I.hook("mist", fl[0], 0, fl[1], 6); I.sweep(80); I.fences(); I.plot(ft); I.plots(2);
        double[] ra = K.at(N * .20, 0), rb = K.at(N * .33, 0); I.raft(ra[0], ra[1]); double yaw = Math.atan2(ra[1] - mc[1], ra[0] - mc[0]); I.cam(yaw, 10, 33, "day", 1.25, 14); I.label(b0, "Landing: pocket beach"); I.label(ft, "Building meadow"); I.label(K.at(bu, 0), "Rock bridge"); I.label(md[0], md[1], "Timber span", deck); I.label(K.at(ru, 20), "Hanging falls"); I.label(c2, "Secret: boat grotto"); I.label(hi, "High half");
        I.shot("strait", rb, 3, K.at(bu, 0), 20); I.shot("rock bridge", K.at(bu, -R - 6), hb + 3, K.at(bu, 8), ta - 1); I.shot("timber span", dk[4], deck + 1, dk[dk.length - 4], deck + 1); I.shot("falls", K.at(ru + 14, -4), 3, K.at(ru, k0), Le * .6); I.shot("grotto", K.at(cu, 2), 2, e2, 2); return I;
    }
    /** From an end of the timber deck a stair cut into the wall, back and forth until it comes out on top; to = where it should lead, or null. */
    private static double[][] stair(MidKit I, Cut K, double[] from, double tu, int side, double k0, int deck, double[] to, double[] h) {
        List<double[]> l = new ArrayList<>(); l.add(from.clone()); double y = deck, k = side * (k0 + 9), u = tu; int d = to != null && gap(K.at(tu + 10, k), to) > gap(K.at(tu - 10, k), to) ? -1 : 1; k += side * 3; double[] o = K.at(u, k); l.add(new double[]{o[0], o[1], y});
        for (int i = 0; i < 90; i++) { if (i % 16 == 15) { d = -d; k += side * 4.2; } else u += d; double[] q = K.at(u, k); y += i % 16 == 15 ? 0 : .72; double g = I.samp(h, q); l.add(new double[]{q[0], q[1], y}); if (y >= g - .5) break; } return ease(l.toArray(double[][]::new));
    }
}
