package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.MediumKit.*;

/** Split Canyon: a strait cut through an island, wide enough to sail, with rock bridges above, leaning trees on the lips and a boat grotto in the wall. Port of medium.py split_canyon. */
public final class SplitCanyon implements Blueprint {
    private record P(String n, Object[] rock, Mat g, Mat g2, String[] t, double dens, Mat log, Mat leaf, double temp, double humid) {}
    private static final P[] PAL = {
        new P("autumn", new Object[]{STONE, 5, ANDESITE, 2, TUFF, 3, STONE, 3, DRIPSTONE, 2}, GRASS, PODZOL, new String[]{"autumn", "autumn", "gold", "oak"}, .045, LOG, LEAVES_AUTUMN, 0, .2),
        new P("savanna", new Object[]{SANDSTONE, 4, TERRACOTTA_YELLOW, 2, TERRACOTTA, 2, SANDSTONE, 3, TERRACOTTA_WHITE, 1, TERRACOTTA_ORANGE, 3}, GRASS_DRY, RED_SAND, new String[]{"acacia", "acacia", "oak"}, .016, LOG, LEAVES_ACACIA, .36, -.5),
        new P("jungle", new Object[]{STONE, 4, TUFF, 3, ANDESITE, 2, DEEPSLATE, 1, STONE, 3}, GRASS_LUSH, MOSS, new String[]{"jungle", "oak", "jungle"}, .04, LOG, LEAVES_JUNGLE, .36, .2),
        new P("taiga", new Object[]{DEEPSLATE, 4, STONE, 3, CALCITE, 1, ANDESITE, 3, DEEPSLATE, 2}, GRASS_COLD, PODZOL, new String[]{"pine", "pine", "birch"}, .05, LOG_DARK, LEAVES_PINE, -.3, .2)};

    /** A tree growing out over a cliff edge. */
    private static void leaner(MediumKit I, double x, double z, double dx, double dz, Mat lg, Mat lf, double L, double q) {
        Rng r = I.r; int y = I.at(x, z); double ex = x + dx * L, ey = y + L * .55, ez = z + dz * L; I.tube(new double[][]{{x - dx * 2, y - 1.5, z - dz * 2}, {x + dx * L * .5, y + L * .15, z + dz * L * .5}, {ex, ey, ez}}, new double[]{1.2, .9, .6}, lg);
        for (int i = 0; i < 3; i++) { double a = r.uniform(0, TAU), b = r.uniform(-.3, 1); I.ball(ex + Math.cos(a) * q * .6, ey + b, ez + Math.sin(a) * q * .6, q * r.uniform(.8, 1.1), lf, q * .62, false); }
        for (int i = 0; i < 7; i++) { double a = r.uniform(0, TAU), b = r.uniform(.4, 1.3) * q; int k = r.integers(3, 8); for (int j = 0; j < k; j++) I.put(ex + Math.cos(a) * b, ey - 1 - j, ez + Math.sin(a) * b, VINE, false); }
    }

    @Override public Volume build(long seed) {
        final int n = 290; MediumKit I = new MediumKit(n, 122, seed, 24); Rng r = I.r; P p = PAL[mod((int) seed - 1, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; int S = I.sea; boolean taiga = p.n.equals("taiga"), savanna = p.n.equals("savanna");
        double a = r.uniform(0, TAU), A1 = r.uniform(9, 15), A2 = r.uniform(3, 6), p1 = r.uniform(0, TAU), L1 = r.uniform(30, 38); java.util.function.DoubleUnaryOperator WC = t -> A1 * Math.sin(t / L1 + p1) + A2 * Math.sin(t / 13 + p1 * 2); int sd = r.choice(-1, 1);
        // u along the strait, w across it from its middle: positive on the high half
        double[] u = I.along(a), w0 = I.across(a), w = I.field((x, z, c) -> (w0[c] - WC.applyAsDouble(u[c])) * sd), dw = I.field((x, z, c) -> Math.abs(w[c])); interface At { double[] at(double t, double k); } At W = (t, k) -> wor(a, t, k * sd + WC.applyAsDouble(t));
        double[] wx = I.warp(32, 9, 1), wz = I.warpZ(32, 9, 1), th = I.field((x, z, c) -> Math.atan2(wz[c], wx[c])); double Cr = r.uniform(116, 124); double[] q = I.field((x, z, c) -> hypot(wx[c], wz[c]) / (Cr * (1 + .20 * I.ang(th[c], 1.4, 2) - .09 * Math.cos(2 * (th[c] - a)))));
        double HA = r.uniform(50, 60), HB = r.uniform(31, 37); r.uniform(1.2, 1.9); r.uniform(-.3, .3); double[] bp = wor(a + sd * r.uniform(1.3, 1.85), Cr * 1.04, 0);
        double[] h = I.field((x, z, c) -> {
            double ed = (w[c] > 0 ? .50 : .60) + .34 * sm(-.05, .35, I.ang(th[c], 2.3, 61, 3)), t = q[c], prof = (.42 + .58 * sm(ed, ed - .42, t)) * Math.pow(sm(1.0, ed, t), .8); double e = dw[c] / 40; prof = Math.max(prof, Math.exp(-e * e) * (t < .93 + .05 * fbm(x / 9, z / 9, 4) ? .86 : 0));
            double v = 3 + ((w[c] > 0 ? HA : HB) * (1 + .17 * fbm(x / 34, z / 34, seed + 4)) - 3) * prof;
            // soft benches so the plateaus read as bedded rock, not a dome
            double b = v / 9, fr = b - Math.floor(b), hb = (Math.floor(b) + sm(.30, .72, fr) * .92 + .08 * fr) * 9, bk = sm(.05, .35, fbm(x / 26, z / 26, seed + 15)); v = v * (1 - bk) + hb * bk + 1.6 * fbm(x / 11, z / 11, seed + 16) * sm(6, 14, v); v = t < 1 ? Math.max(v, 1) : 2 - 26 * sm(1, 1.28, t);
            double bd = hypot(x - bp[0], z - bp[1]) * (1 + .25 * Math.cos(2 * Math.atan2(z - bp[1], x - bp[0]) + seed)); return Math.min(v, (bd - 24 + 15 * fbm(x / 20, z / 20, 4) + 5 * fbm(x / 7, z / 7, 5)) * .6); });
        // building ground on the low half
        double fu = r.uniform(-.25, .25) * Cr; double[] ft = W.at(fu, -r.uniform(50, 56)), fq = I.field((x, z, c) -> hypot(x - ft[0] + 4 * fbm(x / 13, z / 13, 3), z - ft[1])); double fh = I.samp(h, ft); I.edit(h, (v, x, z, c) -> { double k = 1 - sm(19, 30, fq[c]); return v * (1 - k) + fh * k; });
        I.coast(h, 1, W.at(Cr, 0), W.at(-Cr, 0)); // tributary gorge on the low side: a pocket beach and the way up
        double gu = fu + r.choice(-1, 1) * r.uniform(34, 44); I.edit(h, (v, x, z, c) -> w[c] < 0 ? Math.min(v, Math.max(1.2 + Math.max(-w[c] - 19, 0) * .62 + Math.max(0, Math.abs(u[c] - gu - 4 * Math.sin(w[c] / 9)) - 6) * 2.3, 1.2)) : v);
        double[][] pr = {W.at(gu, -18), W.at(gu, -36), W.at(gu * .6 + fu * .4, -58), ft}; boolean[] tr = I.trail(h, pr, 3.4, 2, null, 4); double[][] up = dry(I.way);
        // stream on the high side falling into the strait
        double ru = r.uniform(-.3, .3) * Cr; Chan ch = I.river(h, new double[][]{W.at(ru + 16, 50), W.at(ru + 6, 32), W.at(ru, 22), W.at(ru, 11)}, 3, 4, 3, Double.NaN); I.ground(h); Volume.N3 N = I.noise3(17, 8, 17, 3, 5); double h0w = r.uniform(13, 16); double[] hw = I.field((x, z, c) -> h0w + 3.5 * fbm(u[c] / 19, Math.signum(w[c]) * 3, seed + 6)); double K = mean(hw);
        double[] nw = I.noise(40, 8, 4); I.carve((c, yy, m) -> { int y = yy - S; if (y < -11 || dw[c] > 30) return false; double b = hw[c] + Math.max(y, 0) * .05 + (mod(y + 2 * nw[c], 11) < 4 ? 2.2 : 0) - (mod(y, 17) < 3 ? 1.5 : 0); return dw[c] < b + 2.6 && (dw[c] < b - 2.6 || dw[c] < b + 2.6 * N.at(c, yy)); });
        // bridges
        int nb = r.integers(2, 4); double[] bu = linspace(-.46, .46, nb), bo = r.uniform(-.07, .07, nb); double close = 99; for (int i = 0; i < nb; i++) bu[i] += bo[i]; Arrays.sort(bu); for (int i = 0; i < nb; i++) { bu[i] *= Cr; close = Math.min(close, Math.abs(bu[i] - ru)); } if (close < 13) for (int i = 0; i < nb; i++) if (Math.abs(bu[i] - ru) < 13) bu[i] += bu[i] > ru ? 14 : -14;
        int broken = nb == 3 ? r.integers(0, nb) : -1;
        for (int j = 0; j < nb; j++) {
            double b = bu[j], hb = I.samp(h, W.at(b, -18)), ha = I.samp(h, W.at(b, 18)), tA = Math.min(ha, hb + r.uniform(3, 8)), bw = r.uniform(4.2, 6.5), R = K + 7, deep = r.uniform(12, 17);
            for (int c = 0; c < I.n2; c++) {
                double x = I.X[c], z = I.Z[c], v = clip(w[c] / R, -1.3, 1.3), av = Math.abs(v), bb = Math.abs(u[c] - b - 4 * Math.sin(w[c] / 11 + j)), wd = bw * (1 + .35 * av * av); if (dw[c] >= R + 4 || bb >= wd + 1.3 * fbm(x / 6, z / 6, j + 4) || j == broken && !(w[c] < -3 + 2 * fbm(x / 4, z / 4, 1) || w[c] > 5 + 2 * fbm(x / 4, z / 4, 2))) continue;
                double tp = Math.rint(hb + (tA - hb) * sm(-1, 1, v) + 3.2 * Math.cos(v * 1.5) - 2.4 * (bb / wd) * (bb / wd) + 1.0 * fbm(x / 4, z / 4, j + 9)), und = Math.max(0, tp - 3.5 - deep * Math.pow(av, 2.3) - 2 * fbm(x / 7, z / 7, j)); for (int y = Math.max(-S, (int) und - 3); y < tp && y + S < I.ny; y++) if (y >= und + 1.8 * N.at(c, y + S) && I.get(c, y + S) == 0) I.set(c, y + S, STONE); }
            for (int c = 0; c < I.n2; c++) if (Math.abs(u[c] - b - 4 * Math.sin(w[c] / 11 + j)) < 3 && w[c] > R - 4 && w[c] < R + 18) { int t = Math.min((int) (tA + (w[c] - R + 4) * .8), (int) h[c]), e = t + S + (h[c] - t > 9 ? 5 : 60); for (int y = Math.max(0, t + S); y < Math.min(I.ny, e); y++) I.set(c, y, AIR); } // a way from the bridge up on to the high half
            if (j == broken) for (int i = 0; i < 7; i++) { double[] c = W.at(b + r.uniform(-6, 6), r.uniform(-5, 5)); I.ball(c[0], r.uniform(-6, -2), c[1], r.uniform(2, 3.6), STONE, r.uniform(2, 3)); }
        }
        // caves: a boat grotto on the high side, dry holes higher up
        double cu = (bu[0] + bu[1]) / 2 + r.uniform(-5, 5); double[] c0 = W.at(cu, 10), c1 = W.at(cu + 4, 27), c2 = W.at(cu + 9, 43), e = W.at(cu + 11, 51); I.tube(new double[][]{{c0[0], 1, c0[1]}, {c1[0], 1, c1[1]}, {c2[0], 2, c2[1]}}, 11, null); I.ball(c2[0], 2, c2[1], 15, null, 12); I.cyl(e[0], -9, 0, e[1], 8, STONE, 6);
        int nc = r.integers(4, 7); for (int j = 0; j < nc; j++) { double t = r.uniform(-.7, .7) * Cr; int k = r.choice(-1, 1); double y = r.random() < .5 ? r.uniform(3, 10) : r.uniform(16, 26); double[] f0 = W.at(t, k * 12), f1 = W.at(t + 3, k * 23), f2 = W.at(t + 9, k * 31); I.tube(new double[][]{{f0[0], y, f0[1]}, {f1[0], y, f1[1]}, {f2[0], y - 1, f2[1]}}, new double[]{r.uniform(3, 4.6), 2.8, 2.2}, null); }
        I.dips(p.rock, a + r.uniform(-.6, .6), r.uniform(.10, .24) * r.choice(-1, 1), 4); I.tidy(400); byte[] T = new byte[I.n2]; for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c]; T[c] = (taiga && h[c] > 40 + 6 * fbm(x / 12, z / 12, 3) ? SNOW : fbm(x / 13, z / 13, seed + 9) > .36 ? p.g2 : p.g).id; }
        I.skin(T, Opt.o().on(on(p.rock)).slope(2.2).bed(taiga ? GRAVEL : SAND)); I.shore(p.g, SAND, GRAVEL); I.path(curve(pr), 2.6, savanna ? TERRACOTTA_WHITE : PATH); I.pour(ch, WATER); I.flood(); int Le = (int) ch.low();
        for (double s : arange(-3, 12, .5)) for (double g : arange(-1.7, 1.8, .5)) { double[] c = W.at(ru + g, K - 3 + s); I.put(c[0], Le - 1, c[1], WATER, false); } for (double g : arange(-2, 2.1, .5)) for (int s = -3; s >= -4; s--) { double[] c = W.at(ru + g, K + s); for (int y = 0; y < Le; y++) I.put(c[0], y, c[1], WATER, false); }
        boolean[] no = I.grow(I.mask((x, z, c) -> tr[c] || ch.k()[c]), 2), cl = I.mask((x, z, c) -> !no[c] && fq[c] > 17 && dw[c] > 19); I.plant(p.t, p.dens, Trees.of((x, z, c) -> cl[c] ? sm(-.35, .35, fbm(x / 22, z / 22, seed + 12)) * (q[c] > .85 ? .5 : 1) : 0).gap(4, 3)); I.plant("bush", .02, Trees.of((x, z, c) -> cl[c] ? 1 : 0).gap(3, 3));
        int lean = 0; for (int i = 0; i < 60; i++) {
            double t = r.uniform(-.75, .75) * Cr; int k = r.choice(-1, 1); double nr = 99; for (double b : bu) nr = Math.min(nr, Math.abs(b - t)); if (lean >= 11 || Math.abs(t - ru) < 8 || nr < 10 || k < 0 && Math.abs(t - gu) < 13) continue;
            for (double d = 25; d > 10; d--) { double[] x0 = W.at(t, k * d), x9 = W.at(t, k * (d - 1)); if (I.at(x9[0], x9[1]) >= I.at(x0[0], x0[1]) - 8) continue; if (I.at(x0[0], x0[1]) > 18) { double[] x1 = W.at(t, k * (d - 4)); double l = hypot(x1[0] - x0[0], x1[1] - x0[1]); leaner(I, x0[0], x0[1], (x1[0] - x0[0]) / l, (x1[1] - x0[1]) / l, p.log, p.leaf, r.uniform(5, 8), r.uniform(2.4, 3.3)); lean++; } break; } }
        I.vines(savanna ? .02 : .05, 3, 12, 0, (x, z, c) -> dw[c] < 28 ? 1 : 0); I.talus(.02, first(p.rock, 3), (x, z, c) -> dw[c] > 25 ? 1 : 0); I.coral(taiga ? 0 : .03, (x, z, c) -> q[c] > 1 ? 1 : 0);
        I.loot(e[0], 1, e[1], "secret"); I.put(e[0] - 3, 1, e[1] + 1, SHROOMLIGHT); I.put(e[0] + 2, 1, e[1] - 3, SHROOMLIGHT); double[] ra = W.at(Cr * .62, 0); I.raft(ra[0], ra[1]); I.cam(a, sd * r.uniform(3, 9), 36, "day", 1.27, 14);
        I.label(W.at(gu, -20), "Landing: pocket beach"); I.label(ft, "Building meadow"); I.label(W.at(bu[0], 0), "Rock bridge"); I.label(W.at(bu[nb - 1], 0), "Far bridge"); I.label(W.at(ru, 20), "Hanging falls"); I.label(W.at(cu, 46), "Secret: boat grotto"); I.label(W.at(Cr * .2, 60), "High half");
        // a sure way over every whole bridge and on up to the high half
        Mat tread = B(p.rock); double R = K + 7; for (int j = 0; j < nb; j++) { if (j == broken) continue; List<double[]> l = new ArrayList<>(); double tA = Math.min(I.samp(h, W.at(bu[j], 18)), h[I.cell(W.at(bu[j], -18)[0], W.at(bu[j], -18)[1])] + 5), last = 0; for (double k = -R - 8; k < R + 70; k++) { double[] o = W.at(bu[j] + 4 * Math.sin(k / 11 + j), k); double y = I.at(o[0], o[1]); if (k > -R + 1) y = clip(y, last - .7, last + .7); last = y; l.add(new double[]{o[0], o[1], y}); if (k > R && Math.abs(I.at(o[0], o[1]) - y) < 1) break; } I.tread(l.toArray(double[][]::new), 3, tread, 4); }
        I.tread(Arrays.copyOf(up, Math.max(2, up.length - 5)), 2.4, savanna ? TERRACOTTA_WHITE : PATH, 4); I.arrive(I.beach(W.at(gu, -20)[0], W.at(gu, -20)[1]), 5); double[] hi = W.at(Cr * .2, 60); I.cache("main", hi, 45, BRICK_MOSSY, first(p.rock, 2)[1]); I.cache("side", W.at(fu + (gu > fu ? -40 : 40), -62), 40, first(p.rock, 2)[1], GRAVEL); I.cache("side", W.at(-Cr * .55, 45), 45, first(p.rock, 2)[1], GRAVEL);
        I.route("pocket beach to the meadow", ft, 22); I.route("over a bridge to the high half", hi, 25); I.secret(e[0], 1, e[1]); I.route("boat grotto", e[0], 1, e[1], 3); I.mustSail("through the strait", W.at(-Cr * .5, 0)[0], W.at(-Cr * .5, 0)[1], 10); I.mustSail("middle of the strait", W.at(Cr * .1, 0)[0], W.at(Cr * .1, 0)[1], 12); I.mustSail("boat grotto by raft", c1[0], c1[1], 8);
        for (int j = 0; j < nb; j++) I.keep(W.at(bu[j], 0), R + 3, 0, 80); I.keep(c2, 17, -12, 16); I.hook("mist", W.at(ru, K - 3)[0], 0, W.at(ru, K - 3)[1], 6); I.plot(ft); I.plots(2);
        return I;
    }
    private static Mat B(Object[] rock) { return (Mat) rock[2]; }
}
