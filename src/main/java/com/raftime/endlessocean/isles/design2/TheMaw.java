package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.MidKit.*;

/**
 * 048 The Maw. A dark cliff that opens like a jaw; far inside one luminous tree on a root-bound islet, under a shaft of daylight. A green ramp leads past a meadow and through the
 * hill to a ledge above the lake; behind the curtain of the waterfall lies a room, and a boat goes out between the teeth.
 */
public final class TheMaw implements Blueprint {
    private record P(String n, Mat g, String[] t, Mat[] rock, String leaf, double temp, double humid) {}
    private static final P[] PAL = {new P("dark oak", GRASS_DARK, new String[]{"oak", "pine", "oak"}, new Mat[]{TUFF, DEEPSLATE}, "flowering_azalea_leaves", -.1, .2), new P("blossom", GRASS_CHERRY, new String[]{"cherry", "cherry", "birch"}, new Mat[]{TUFF, ANDESITE}, "cherry_leaves", 0, -.1),
        new P("birch wood", GRASS, new String[]{"birch", "oak", "birch"}, new Mat[]{TUFF, STONE}, "flowering_azalea_leaves", 0, .2), new P("rain wood", GRASS_LUSH, new String[]{"jungle", "oak", "jungle"}, new Mat[]{TUFF, DEEPSLATE}, "azalea_leaves", .36, .2)};

    @Override public Volume build(long seed) {
        final int n = 300; MidKit I = new MidKit(n, 118, seed, 26); Rng r = I.r; P p = PAL[mod((int) seed - 1, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; final int S = I.sea, ny = I.ny; Mat band = p.rock[1];
        Sketch plan = new Sketch("47.2433537465 35.2536 34.6577 14.5746", 240, seed); double[] sk = plan.field(I); I.edit(sk, (v, x, z, c) -> v + .6 * fbm(x / 24, z / 24, seed + 1, 3) + .25 * fbm(x / 8, z / 8, seed + 2, 2));
        double[] F = plan.spot("55"), out0 = plan.spot("57"), land0 = plan.spot("36"); double a = dir(F, out0) + r.uniform(-.12, .12), ca = Math.cos(a), sa = Math.sin(a), jaw = r.uniform(40, 45), R = r.uniform(27, 30), H = r.uniform(23, 26); // F = heart of the lake, a = the way the jaw opens
        double[] u = I.field((x, z, c) -> (x - F[0]) * ca + (z - F[1]) * sa), w = I.field((x, z, c) -> -(x - F[0]) * sa + (z - F[1]) * ca), fr = I.field((x, z, c) -> hypot(x - F[0], z - F[1])), face = I.field((x, z, c) -> jaw + 5 * fbm(w[c] / 14, 3, seed + 5, 2) - .010 * w[c] * w[c] * (Math.abs(w[c]) > 18 ? 1 : 0));
        I.edit(sk, (v, x, z, c) -> { double hill = 1 - sm(R + 14, R + 34, fr[c]); if (hill > 0) v = Math.max(v, .02 + 6 * hill - 9 * hill * sm(0, 1, u[c] - face[c])); double sea = u[c] - face[c]; return sea > 0 && Math.abs(w[c]) < 34 + sea * .7 ? Math.min(v, -.1) : v; });
        double[] out = I.sdist(I.mask((x, z, c) -> sk[c] <= 0)), ax = I.field((x, z, c) -> 2 * Math.abs(fbm(x / 13, z / 13, seed + 11, 2)));
        double[] h = I.field((x, z, c) -> {
            if (out[c] > 0) { double s = I.sea(out[c], x, z); return u[c] > 0 && Math.abs(w[c]) < 40 ? Math.min(s, -7) : s; } double in = -out[c], hill = 1 - sm(R + 10, R + 44, fr[c]), v = pw(sk[c], 0, .8, .6, 3, 2, 10, 4, 20, 7, 31) + 2 * fbm(x / 15, z / 15, seed + 4, 2) * sm(3, 12, in);
            v = Math.max(v, (H + 17 + 4 * fbm(x / 20, z / 20, seed + 6, 2)) * hill * (hill > .02 ? 1 : 0)); double front = sm(28, 16, face[c] - u[c]) * (Math.abs(w[c]) < 40 ? 1 : 0); // the brow stands sheer over the sea
            double cap = .8 + in * (.42 + .25 * I.bays(x, z)) + 3 * Math.max(0, in - 14); return Math.min(v + 1.4 * ax[c] * hill, front > 0 ? 999 : cap); });
        // ---- meadow, bay, the ramp up to the hole in the hill
        double t1 = dir(F, land0); if (adiff(t1, a) < 1.2) t1 = a + Math.copySign(1.5, turn(t1 - a)); double Rs = I.shore(sk, F, t1); double[] bay = off(F, t1, Rs), md = off(F, t1 + .16, Math.max(R + 34, Rs - 34)); int s = turn(a - t1) > 0 ? -1 : 1; // s: the way round the lake, away from the jaw first
        double mh = r.integers(7, 10); double[] mq = I.field((x, z, c) -> hypot(x - md[0], z - md[1]) + 4 * fbm(x / 12, z / 12, seed + 7, 2)); I.edit(h, (v, x, z, c) -> { double k = 1 - sm(15, 27, mq[c]); return out[c] > -3 ? v : v * (1 - k) + (mh + .5 * fbm(x / 16, z / 16, seed + 8, 2)) * k; });
        I.coast(h, .9, bay, off(F, a, jaw + 10)); I.edit(h, (v, x, z, c) -> { double e = hypot(x - bay[0], z - bay[1]) + 3 * fbm(x / 9, z / 9, seed + 9, 2); return e < 30 ? Math.min(v, (e - 13) * .34) : v; }); double[] bi = off(bay, t1 + Math.PI, 16);
        double e0 = t1 - s * .10, y0 = 14; double[] door = off(F, e0, R + 13); boolean[] tr = I.trail(h, new double[][]{bi, md, mid(md, door, .6), door}, 3.6, 3, new double[]{1.5, mh, (mh + y0) / 2, y0}, 0); double[][] up = I.way; double[] brow = off(F, a + s * 1.9, R * .55);
        boolean[] t2 = I.trail(h, new double[][]{md, off(F, t1 + s * .7, R + 34), off(F, t1 + s * 1.4, R + 22), off(F, a + Math.PI + s * .2, R * .95), brow}, 3, 3, null, 3); double[][] over = I.way;
        // a stream over the hill that falls through the skylight's edge
        double fa = a + Math.PI - s * .25; Chan brook = I.river(h, new double[][]{off(F, fa, R + 26), off(F, fa + .1, R + 8), off(F, fa, 17)}, 3, 3.4, 3, Double.NaN); double spout = brook.low();
        I.ground(h); I.paint((c, y, m) -> m == STONE.id ? Math.abs(mod(y - S - 2, 9) - 4.5) > 2.4 ? p.rock[0] : mod(y, 9) == 4 ? ANDESITE : band : null);
        // ---- the hollow: a lake under a dome, a round hole over the tree, the throat to the sea
        I.sdf((x, y, z) -> { double X = (x - F[0]) / R, Z = (z - F[1]) / R, Y = (y + 1) / (y > -1 ? H : 9), k = .16 * fbm(x / 9, z / 9 + y * .12, seed + 21, 2); return Math.sqrt(X * X + Y * Y + Z * Z) - 1 + k; }, null, F[0] - R * 1.3, F[0] + R * 1.3, -11, H + 5, F[1] - R * 1.3, F[1] + R * 1.3);
        double sky = r.uniform(9.5, 11.5); for (int c = 0; c < I.n2; c++) if (fr[c] < sky + 1.0 * fbm(I.X[c] / 5, I.Z[c] / 5, seed + 22, 2)) for (int y = S + 12; y < ny; y++) I.drop(c, y);
        double hw = 13, hh = 13; for (int c = 0; c < I.n2; c++) { if (u[c] < 8 || u[c] > face[c] + 7 || Math.abs(w[c]) > hw + 3) continue; double g = sm(jaw * .5, jaw, u[c]), W = hw - 2.5 + 3.5 * g + 1.5 * fbm(u[c] / 6, w[c] > 0 ? 1 : 7, seed + 23, 2), top = (hh - 3 + 5 * g) * Math.sqrt(Math.max(0, 1 - w[c] * w[c] / (W * W))) + 1; if (Math.abs(w[c]) < W) for (int y = -8; y < top; y++) I.drop(c, S + y); }
        // no thin lips; the brow over the jaw stays nine blocks thick
        I.lips(5, (x, z, c) -> fr[c] < R + 12); for (int c = 0; c < I.n2; c++) if (u[c] > 6 && u[c] < face[c] - 1 && Math.abs(w[c]) < hw + 6 && fr[c] > sky + 4) { int y = S + 6; while (y < ny - 12 && !I.hard(c, y)) y++; if (y < ny - 12) for (int k = y; k < y + 9; k++) if (!I.hard(c, k)) I.set(c, k, p.rock[0]); }
        return inside(I, r, p, F, a, s, jaw, face, u, w, fr, out, h, R, H, sky, md, mh, mq, bay, bi, door, e0, (int) y0, up, over, tr, t2, brook, fa, spout, brow, t1, band);
    }

    private Volume inside(MidKit I, Rng r, P p, double[] F, double a, int s, double jaw, double[] face, double[] u, double[] w, double[] fr, double[] out, double[] h, double R, double H, double sky, double[] md, double mh, double[] mq, double[] bay, double[] bi, double[] door, double e0, int y0, double[][] up, double[][] over, boolean[] tr, boolean[] t2, Chan brook, double fa, double spout, double[] brow, double t1, Mat band) {
        final int S = I.sea, ny = I.ny; final long seed = I.seed; double ca = Math.cos(a), sa = Math.sin(a);
        // ---- teeth: blunt, in the same bands above and below; the middle stays open for boats
        for (int i = 0; i < 7; i++) { double W = -12 + 4 * i; for (int row = 0; row < 2; row++) { double du = row * 5.5, wx = W + row * 2; if (row == 1 && i == 6) continue; double[] q = {F[0] + ca * (I.samp(face, F[0] + ca * jaw - sa * wx, F[1] + sa * jaw + ca * wx) - 2.5 - du) - sa * wx, F[1] + sa * (I.samp(face, F[0] + ca * jaw - sa * wx, F[1] + sa * jaw + ca * wx) - 2.5 - du) + ca * wx}; double len = r.uniform(4.5, 7.5) - row * 1.2, fat = r.uniform(2.1, 2.7); int c0 = I.cell(q[0], q[1]), roof = S + 2; while (roof < ny - 1 && !I.hard(c0, roof)) roof++; if (roof > S + 24) continue; double top = roof - S;
            I.sdf((x, y, z) -> { double t = (top + 2 - y) / (len + 2); return t < 0 || t > 1 ? 1 : hypot(x - q[0], z - q[1]) - fat * (1 - .55 * t); }, TUFF, q[0] - 4, q[0] + 4, Math.max(Math.abs(wx) < 7 ? 10 : 5, top - len), top + 3, q[1] - 4, q[1] + 4);
            if (Math.abs(wx) > 8.5) { double lh = r.uniform(3, 5.5); int bed = I.floor(c0) - S; I.sdf((x, y, z) -> { double t = (y - bed) / (lh - bed); return t > 1 ? 1 : hypot(x - q[0], z - q[1]) - (fat + 1.2) * (1 - .55 * Math.max(0, t)); }, TUFF, q[0] - 5, q[0] + 5, bed - 1, lh, q[1] - 5, q[1] + 5); } } }
        for (int c = 0; c < I.n2; c++) if (Math.abs(u[c] - face[c] + 5) < 12 && Math.abs(w[c]) < 18) for (int y = S - 8; y < S + 22; y++) if (I.is(c, y, TUFF) && Math.abs(y - S - 5) % 4 == 3) I.set(c, y, band); // the bite closes band on band
        // ---- the way in, and the ledge down round the lake on corbels of rock
        double y1 = 2, sweep = s * Math.max(2.4, Math.min(4.2, mod(s * (a - s * .75 - e0), TAU))), rl = R - 5.2; int m = 40; double[][] ledge = new double[m + 1][]; for (int i = 0; i <= m; i++) { double t = i / (double) m; double[] o = off(F, e0 + sweep * t, rl); ledge[i] = new double[]{o[0], o[1], y0 - (y0 - y1) * sm(.04, .96, t)}; }
        for (int c = 0; c < I.n2; c++) if (fr[c] > rl - 2.2 && fr[c] < R + 6) { double t = mod(s * (Math.atan2(I.Z[c] - F[1], I.X[c] - F[0]) - e0), TAU) / Math.abs(sweep); if (t > 1.02 && t < TAU / Math.abs(sweep) - .03) continue; if (t > 1.02) t = 0; double y = y0 - (y0 - y1) * sm(.04, .96, Math.min(1, t)); for (int k = (int) Math.floor(y) - 1; k > y - 4 - (fr[c] - rl + 2.2) * 2.6 && k > -9; k--) if (!I.hard(c, S + k)) I.set(c, S + k, mod(k - 2, 9) < 3 ? band : p.rock[0]); }
        double[][] hall = {{door[0] + Math.cos(e0) * 4, door[1] + Math.sin(e0) * 4, y0}, {door[0], door[1], y0}, {ledge[0][0], ledge[0][1], y0}}; I.tube(new double[][]{{door[0] + Math.cos(e0) * 2, y0 + 2, door[1] + Math.sin(e0) * 2}, {ledge[0][0], y0 + 2, ledge[0][1]}}, new double[]{3.4, 3.0}, null); Mat tread = COBBLE(p); I.treads(3.2, tread, 4, hall, ledge);
        // ---- behind the curtain: a room at the ledge under the spout
        double tf = clip(mod(s * (fa - e0), TAU) / Math.abs(sweep), .2, .85), ta = e0 + sweep * tf; int yr = (int) Math.rint(y0 - (y0 - y1) * sm(.04, .96, tf)); double[] room = off(F, ta, R + 7.5), sill = off(F, ta, rl); I.ball(room[0], yr + 2, room[1], 6, null, 4); I.sdf((x, y, z) -> hypot(x - room[0], z - room[1]) < 6.5 ? -1 : 1, band, room[0] - 7, room[0] + 7, yr - 3, yr - 1, room[1] - 7, room[1] + 7); I.tread(new double[][]{{sill[0], sill[1], yr}, {room[0], room[1], yr}}, 2.6, tread, 3);
        // ---- the islet, its roots, the tree that shines
        I.sdf((x, y, z) -> { double d = hypot(x - F[0], z - F[1]) + 1.2 * fbm(x / 4, z / 4, seed + 31, 2); return d - (y > -1 ? 6.4 - y * 1.7 : 6.6 + (-y) * .55); }, STONE, F[0] - 13, F[0] + 13, -10, 3, F[1] - 13, F[1] + 13); for (int c = 0; c < I.n2; c++) if (fr[c] < 6) { int f = I.floor(c); if (f >= S && f < S + 5) I.set(c, f, MOSS); } tree(I, r, p, F, H, seed);
        I.tidy(300);
        // ---- skins outside only
        int[] f = I.floor(); byte[] T = new byte[I.n2]; for (int c = 0; c < I.n2; c++) T[c] = (fbm(I.X[c] / 15, I.Z[c] / 15, seed + 41, 2) > .3 ? MOSS : p.g).id; Mat[] on = {STONE, ANDESITE, TUFF, DEEPSLATE}; I.skin(T, Opt.o().on(on).depth(3).beach(SAND).bed(GRAVEL).slope(2.2).where((x, z, c) -> fr[c] < 7 ? 0 : 1)); I.shore(p.g, SAND, GRAVEL); I.path(xz(up), 2.8, PATH); I.path(xz(over), 2.2, PATH); I.pour(brook, WATER); I.flood();
        // the fall: from the notch in the skylight past the ledge into the lake, a thin curtain
        double[] lip = off(F, ta, rl - 2.7); List<Integer> cur = new ArrayList<>(); for (double k = -2.2; k <= 2.2; k += .5) { int c = I.cell(lip[0] - Math.sin(ta) * k, lip[1] + Math.cos(ta) * k); if (!cur.contains(c)) cur.add(c); } int roof = S + yr + 5; for (int c : cur) { int y = S + yr + 3; while (y < S + H + 6 && !I.hard(c, y)) y++; roof = Math.max(roof, y); for (int k = S; k < y; k++) if (!I.hard(c, k)) I.set(c, k, WATER); if (I.hard(c, y)) { I.set(c, y, WATER); for (int d : new int[]{1, -1, I.nx, -I.nx}) if (!I.hard(c + d, y) && !cur.contains(c + d)) I.set(c + d, y, band); if (!I.hard(c, y + 1)) I.set(c, y + 1, band); } }
        // ---- light in niches, glow lichen, vines at the brow
        for (int i = 4; i < m; i += 6) { double t = e0 + sweep * i / (double) m; if (Math.abs(i / (double) m - tf) < .08) continue; double[] o = off(F, t, R - 2); int y = S + (int) Math.rint(ledge[i][2]) + 1; for (double k = R - 3; k < R + 8; k += .5) { o = off(F, t, k); if (I.hard(I.cell(o[0], o[1]), y) && I.hard(I.cell(o[0], o[1]), y - 1)) break; } int c = I.cell(o[0], o[1]); if (I.hard(c, y) && I.hard(c, y + 1)) { I.set(c, y, SHROOMLIGHT); } }
        I.vines(.05, 3, 10, 0, (x, z, c) -> fr[c] < sky + 5 || u[c] > face[c] - 6 && Math.abs(w[c]) < 30 ? 1 : .15); boolean[] no = I.grow(I.mask((x, z, c) -> tr[c] || t2[c] || brook.k()[c]), 2); I.plant(p.t, .045, Trees.of((x, z, c) -> !no[c] && fr[c] > sky + 6 && mq[c] > 15 ? sm(-.3, .3, fbm(x / 20, z / 20, seed + 42, 2)) * (p.t[0].equals("jungle") ? .6 : 1) : 0).gap(4, 3).steep(3)); I.plant("bush", .02, Trees.of((x, z, c) -> !no[c] && fr[c] > sky + 4 && mq[c] > 14 ? 1 : 0).gap(3, 3)); I.talus(.02, new Mat[]{TUFF, band, ANDESITE}, (x, z, c) -> Math.abs(w[c]) > 12 ? 1 : 0); if (p.temp > .2) I.coral(.03, (x, z, c) -> fr[c] > R + 8 ? 1 : 0);
        // ---- a landing stage at the foot of the ledge
        double[] end = ledge[m]; double te = e0 + sweep; double[] q = off(F, te, rl - 3.4); I.built(() -> { for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) { int c = I.cell(q[0] + dx, q[1] + dz); if (hypot(dx, dz) > 2.6) continue; if (!I.hard(c, S)) { I.lay(c, S, "spruce_planks", PLANKS_DARK); if (Math.abs(dx) == 2 || Math.abs(dz) == 2) for (int y = S - 1; y > 1 && !I.hard(c, y); y--) I.lay(c, y, "spruce_log[axis=y]", LOG_DARK); } } }); I.treads(2.4, tread, 3, new double[][]{{end[0], end[1], 2}, {q[0], q[1], 1}});
        I.sweep(900); I.arrive(I.beach(bi[0], bi[1]), 8); I.loot(room[0] + Math.cos(ta) * 2, yr, room[1] + Math.sin(ta) * 2, "secret"); I.cache("main", brow, 24, BRICK_MOSSY, ANDESITE); I.cache("side", md, 30, BRICK_MOSSY, GRAVEL); I.cache("side", off(F, a + s * 1.2, R + 34), 40, ANDESITE, GRAVEL);
        I.route("green ramp to the meadow", md, 16); I.route("onto the ledge", ledge[2][0], y0, ledge[2][1], 3); I.route("down to the boat stage", q[0], 1, q[1], 3); I.secret(room[0], yr, room[1]); I.route("behind the fall", room[0], yr, room[1], 3); I.route("up on the brow", brow, 6); double[] lake = off(F, a, 15); I.mustSail("between the teeth to the lake", lake[0], lake[1], 6);
        I.hook("mist", lip[0], 0, lip[1], 5); I.hook("fireflies", F[0], 6, F[1], 14); I.keep(F, R + 9, -10, H + 8); I.keep(room, 8, yr - 4, yr + 8); I.keep(off(F, a, jaw), 18, -9, H + 8); I.sweep(60); I.plot(md); I.plots(2);
        double[] ra = off(F, a, jaw + 34); I.raft(ra[0], ra[1]); I.cam(a + s * .30, 0, 24, "day", 1.25, 16); I.label(bi, "Landing"); I.label(md, "Meadow"); I.label(F, "The shining tree"); I.label(off(F, a, jaw), "The jaw"); I.label(room[0], room[1], "Secret: behind the fall", yr);
        I.shot("jaw", off(F, a, jaw + 30), 3, F, 9); I.shot("teeth", off(F, a, jaw + 11), 2, F, 8); I.shot("ledge", xz(ledge)[3], ledge[3][2] + 1, F, 8); I.shot("tree", off(F, a, 17), 2, F, 11); I.shot("curtain", xz(ledge)[Math.min(m, (int) (tf * m) + 7)], ledge[Math.min(m, (int) (tf * m) + 7)][2] + 1, sill, yr + 3); I.shot("stage", q, 2, off(F, a, jaw), 6); return I;
    }
    private static Mat COBBLE(P p) { return ANDESITE; }
    private static double[][] xz(double[][] p) { double[][] q = new double[p.length][]; for (int i = 0; i < p.length; i++) q[i] = new double[]{p[i][0], p[i][1]}; return q; }
    /** An old azalea-crowned oak: forked roots that grip the islet, limbs that carry lights in the leaves. */
    private static void tree(MidKit I, Rng r, P p, double[] F, double H, long seed) {
        final int S = I.sea; int top = (int) Math.min(H - 6, 15); I.built(() -> {
            I.tube(new double[][]{{F[0], 0, F[1]}, {F[0] + .6, top * .5, F[1] - .4}, {F[0], top, F[1]}}, new double[]{2.7, 2.0, 1.8, 1.5}, LOG);
            for (int i = 0; i < 7; i++) { double t = TAU * i / 7 + r.uniform(-.2, .2), l = r.uniform(6.5, 9); double[] m = off(F, t, 3.4), e = off(F, t + r.uniform(-.3, .3), l); I.tube(new double[][]{{F[0], 4.2, F[1]}, {m[0], 2.6, m[1]}, {e[0], -.6, e[1]}, {off(F, t, l + 1)[0], -4, off(F, t, l + 1)[1]}}, new double[]{1.3, 1.1, .95, .9}, LOG); }
            double[][] tip = new double[6][]; for (int i = 0; i < 6; i++) { double t = TAU * i / 6 + r.uniform(-.25, .25), l = r.uniform(4.5, 6.5), y = top - 3 + r.uniform(0, 4); double[] e = off(F, t, l); I.tube(new double[][]{{F[0], y - 2, F[1]}, {off(F, t, l * .5)[0], y, off(F, t, l * .5)[1]}, {e[0], y + 2, e[1]}}, new double[]{1.2, 1.0, .9}, LOG); tip[i] = new double[]{e[0], y + 3, e[1]}; }
            for (int i = 0; i < 6; i++) crown(I, p, tip[i][0], tip[i][1], tip[i][2], r.uniform(2.9, 3.7), seed + i); // leaves last, round the finished wood
            crown(I, p, F[0], top + 3, F[1], 4.2, seed + 9);
        });
    }
    private static void crown(MidKit I, P p, double x, double y, double z, double q, long s) {
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) for (int dy = -4; dy <= 4; dy++) { double d = Math.sqrt(dx * dx + dz * dz + dy * dy * 2.4) + .9 * (vn((x + dx) / 2.2, (z + dz) / 2.2 + dy * .4, s) - .5); if (d > q) continue; int c = I.cell(x + dx, z + dz), k = I.sea + (int) Math.rint(y) + dy; if (!I.free(c, k)) continue; if (dy < 0 && d < q - 1.2 && hash(c, k, s) < .16) I.set(c, k, SHROOMLIGHT); else I.lay(c, k, p.leaf + "[distance=1,persistent=true]", p.leaf.startsWith("cherry") ? LEAVES_CHERRY : LEAVES); }
    }
}
