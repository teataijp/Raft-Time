package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Crescent Bay, the start island: a lee beach, a meadow, a stream, a cliff look-out with one great tree and a first mine. Port of small.py crescent_bay. */
public final class CrescentBay implements Blueprint {
    private record P(String n, Mat gr, Mat gr2, String[] tr, String[] hi, Mat[] b, String hero, String light, double temp, double humid) {}
    private static final P[] PAL = {
        new P("oak and birch meadow", GRASS, GRASS_LUSH, new String[]{"oak", "oak", "birch"}, new String[]{"pine", "oak"}, new Mat[]{STONE, STONE, ANDESITE, STONE, TUFF}, "oak", "day", .02, .02),
        new P("cherry blossom", GRASS_CHERRY, GRASS, new String[]{"cherry", "cherry", "birch"}, new String[]{"cherry", "pine"}, new Mat[]{STONE, ANDESITE, STONE, CALCITE}, "cherry", "day", 0, -.3),
        new P("autumn wood, sunset", GRASS_DRY, GRASS, new String[]{"autumn", "gold", "autumn", "oak"}, new String[]{"pine", "autumn"}, new Mat[]{STONE, TUFF, STONE, ANDESITE}, "autumn", "sunset", .0, .2),
        new P("palm and jungle", GRASS_LUSH, MOSS, new String[]{"jungle", "palm", "jungle"}, new String[]{"jungle", "bush"}, new Mat[]{SANDSTONE, STONE, TERRACOTTA_WHITE, STONE}, "jungle", "day", .36, .62)};

    @Override public Volume build(long seed) {
        final int n = 230; SmallKit I = new SmallKit(n, 104, seed, 26); Rng r = I.r; P p = PAL[mod((int) seed - 1, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; if (p.hero.equals("cherry")) { I.relief = .7; I.variant = 1; } final int sg = r.random() < .5 ? 1 : -1; double[] W = I.W, U = I.field((x, z, c) -> I.U[c] * sg); long sd = seed * 29;
        double[] wu = I.field((x, z, c) -> U[c] + 9 * fbm(x / 32, z / 32, sd + 1, 3) + 1.5 * fbm(x / 8, z / 8, sd + 3, 2)), ww = I.field((x, z, c) -> W[c] + 9 * fbm(x / 32, z / 32, sd + 2, 3) + 1.5 * fbm(x / 8, z / 8, sd + 4, 2));
        // outer coast: lumpy, not round. bay: an egg bitten out of the front
        double[] q3 = r.uniform(0, TAU, 3);
        double[] dO = I.field((x, z, c) -> { double th = Math.atan2(ww[c] + 4, wu[c]); return n * .385 * (1 + .07 * Math.cos(2 * th + q3[0]) + .06 * Math.cos(3 * th + q3[1]) + .035 * Math.cos(5 * th + q3[2])) - hypot(wu[c] * .96, (ww[c] + 4) * 1.04); });
        double bv = r.uniform(26, 34), ba = r.uniform(33, 39), bb = r.uniform(36, 42); r.uniform(.30, .55);
        double[] db = I.field((x, z, c) -> { double d = (hypot(wu[c] / (ba * (1 - .18 * sm(20, 60, ww[c] - bv + 20))), (ww[c] - bv) / bb) - 1) * 36; return ww[c] > bv ? Math.min(d, Math.abs(wu[c] + 4) - ba * .80 + 6 * sm(0, 40, ww[c] - bv)) : d; });
        // land = away from the bay and inside the coast; the lee side is gentle, the weather side steep
        double[] h = I.field((x, z, c) -> {
            double lee = sm(-.2, .8, ww[c] / 60), d = db[c], o = dO[c], u = U[c], w = W[c], beach = .35 + .27 * clip(d, 0, 10), mead = beach + clip(d - 10, 0, 14) * .16, hill = mead + Math.max(d - 36, 0) * (.62 + .2 * fbm(u / 30, w / 30, sd + 5, 2)), g = (wu[c] - 26) / 34;
            double cap = 15 + 13 * Math.exp(-g * g) * sm(20, -40, ww[c]) + 5 * fbm(u / 24, w / 24, sd + 6, 3) + 3 * fbm(u / 9, w / 9, sd + 7, 2), inn = Math.min(hill, cap), cl = 1.9 * (1 - lee) + .34 * lee, rough = 1 + .7 * fbm(u / 9, w / 9, sd + 8, 3), outp = o > 0 ? .4 + o * cl * rough : -1;
            double seaB = -.4 - .17 * clip(-d, 0, 60), seaO = -.6 - .42 * clip(-o, 0, 8) * (1 + 1.4 * (1 - lee)) - .55 * clip(-o - 8, 0, 60); return Math.max(-24, o > 0 && d > 0 ? Math.min(inn, outp) : o <= 0 ? Math.min(seaO, d < 0 ? seaB : 0) : seaB); });
        // flat meadow: enough room for a village-size structure
        double fu = r.uniform(-8, 8), fw = -24 + r.uniform(-5, 0); double[] mf = I.field((x, z, c) -> hypot((U[c] - fu) / 1.7, W[c] - fw));
        I.edit(h, (v, x, z, c) -> { if (!(db[c] > 6 && dO[c] > 12)) return v; double k = 1 - sm(18, 29, mf[c]); return v * (1 - k) + k * (4 + .5 * fbm(U[c] / 15, W[c] / 15, sd + 9, 2)); });
        // cliff lookout on one headland: ramp behind, sheer to bay and sea
        double lu = -r.uniform(55, 60), lw = r.uniform(14, 24), LH = r.uniform(33, 42);
        I.edit(h, (v, x, z, c) -> {
            double u = U[c], w = W[c], du = u - lu + 3 * fbm(u / 7, w / 7, sd + 10, 2), dw = w - lw + 3 * fbm(u / 7, w / 7, sd + 11, 2), an = Math.atan2(dw, du), back = clip((-dw + .35 * du) / (hypot(du, dw) + .1), -1, 1), dl = hypot(du, dw * .9);
            dl *= 1 + (.10 * Math.sin(9 * an + 3 * Math.sin(2 * an + q3[0])) + .05 * Math.sin(17 * an + q3[1])) * sm(.8, .3, back); double st = .70 + 3.2 * sm(.80, .25, back), lk = LH + .8 * fbm(u / 6, w / 6, sd + 12, 2) - Math.max(dl - 10, 0) * st, tz = Math.floor((lk + 3 * fbm(u / 6, w / 6, sd + 33, 2)) / 8) * 8;
            if (back < .8 && dl > 10.5 && lk > 2) lk = tz + 8 * sm(.45, .95, (lk - tz) / 8) * .95; return dO[c] > -5 || lk > 8 ? Math.max(v, lk > 0 ? lk : -99) : v; });
        // low headland opposite: rocky steps, so the two horns differ
        double ru = r.uniform(60, 66), rw = r.uniform(26, 34);
        I.edit(h, (v, x, z, c) -> { double u = U[c], w = W[c], dr = hypot((u - ru) / 1.1, (w - rw) / 1.5) + 3 * fbm(u / 7, w / 7, sd + 13, 3); return Math.max(v, dr < 17 && db[c] > -4 + 3 * Math.sin(u * .7) ? Math.min(9 + 3 * fbm(u / 5, w / 5, sd + 14, 2), (17 - dr) * 1.5 - 1) : -99); });
        // stream: spring on the hill, falls to a pool, wanders over the meadow into the bay
        double a = r.uniform(12, 24); double[][] sp = spline(new double[][]{{a + 10, -66}, {a + 4, -54}, {a + 6, -46}, {a - 6, -34}, {a + 2, -24}, {a - 9, -15}, {a - 7, bv - bb + 4}, {a - 11, bv - bb + 16}}, 5);
        double[][] spw = w(I, sg, sp); double[] hm = I.minimum(h, 7), lev = new double[sp.length]; double cur = 99; for (int i = 0; i < sp.length; i++) { double v = hm[I.cell(spw[i][0], spw[i][1])]; cur = Math.min(cur, Math.max(Math.floor(v) - 1, -1)); lev[i] = v > .9 ? Math.max(cur, 0) : cur; }
        SmallKit.Stream s = I.stream(h, spw, falling(lev), 2.1); boolean[] wet = s.wet(); for (int c = 0; c < I.n2; c++) wet[c] &= h[c] > -1.5;
        I.shelf(h, .88, 1.0); I.ground(h);
        // weather side: notch, overhang and gullies in the outer cliffs
        int[] f = I.floor(); double[] dist = I.edt((x, z, c) -> !(f[c] < I.sea && dO[c] < 14)); int S = I.sea; Volume.N3 N = I.noise3(9, 5, 9, 2, 8);
        for (int c = 0; c < I.n2; c++) if (dist[c] > 0 && f[c] - S + 1 > 9) for (int y = 0; y < 5; y++) if (dist[c] < 3.4 - Math.abs(y - 1.6) * .9 + 1.0 * fbm(U[c] / 5, W[c] / 5, sd + 15, 2)) I.set(c, S + y, AIR);
        I.carve((c, y, m) -> m == STONE.id && y > S + 4 && dist[c] < 7 && f[c] - S + 1 > 10 && y <= f[c] - 3 && N.at(c, y) > .30);
        I.strata(p.b, 3, 5); Mat[] on = Arrays.copyOf(p.b, p.b.length + 1); on[p.b.length] = STONE; boolean[] onB = Mat.set(on);
        int[] f1 = I.floor(); double[] gm = I.field((x, z, c) -> fbm(U[c] / 16, W[c] / 16, sd + 16, 3)); boolean[] be = I.mask((x, z, c) -> db[c] < 11 + 2.5 * fbm(U[c] / 8, W[c] / 8, sd + 17, 2) && db[c] > -2); byte[] T = new byte[I.n2];
        for (int c = 0; c < I.n2; c++) T[c] = wet[c] ? GRAVEL.id : be[c] && f1[c] - S + 1 <= 4 ? SAND.id : gm[c] > .12 ? p.gr2.id : p.gr.id;
        I.skin(T, Opt.o().on(on).beachH(1).slope(1.45)); int[] f2 = I.floor(); I.patch(GRAVEL, (x, z, c) -> f2[c] < S - 1 && gm[c] > .34); I.flood(); I.pour(s);
        // talus under the cliffs, skerries off the weather coast
        int[] cl = java.util.stream.IntStream.range(0, I.n2).filter(c -> dist[c] < 1.5 && dist[c] > 0 && f[c] - S + 1 > 8).toArray(); r.shuffle(cl);
        for (int i = 0; i < Math.min(30, cl.length); i++) { int x = cl[i] % n, z = cl[i] / n; I.rock(x - n / 2. + r.uniform(-2, 2), r.uniform(-1.2, .6), z - n / 2. + r.uniform(-2, 2), r.uniform(1.2, 2.9), p.b[r.integers(p.b.length)]); }
        for (int i = 0; i < 4; i++) { double q = -Math.PI / 2 + r.uniform(-1.3, 1.3), e = n * .385 + r.uniform(5, 11); double[] o = I.w(e * Math.cos(q) * sg, e * Math.sin(q) - 4); double R = r.uniform(2.5, 4.6); I.rock(o[0], 0, o[1], R, STONE, R * 1.7, true); }
        // a tide cave in the low headland, open to the bay: swim in, a dry shelf at the back
        double[] g1 = I.w(ru * sg, rw), g2 = I.w((ru - 26) * sg, rw - 3); double gh = 0; for (double e : arange(-6, 7, 3)) for (double q : arange(-6, 7, 3)) { double[] o = I.w((ru + e) * sg, rw + q); if (I.at(o[0], o[1]) > gh) { gh = I.at(o[0], o[1]); g1 = o; } } final double gx1 = g1[0], gz1 = g1[1];
        I.sdf((x, y, z) -> { double k = Math.max(y - 1, 0) / 7.5; return Math.sqrt(((x - gx1) * (x - gx1) + (z - gz1) * (z - gz1)) / 64 + k * k) - 1 + .3 * (vn(x / 3, z / 3 + y * .2, sd + 71) - .5); }, STONE, gx1 - 9, gx1 + 9, -4, 9, gz1 - 9, gz1 + 9, false);
        I.tube(new double[][]{{g2[0], 0, g2[1]}, {(g2[0] + gx1) / 2, .4, (g2[1] + gz1) / 2}, {gx1, 1, gz1}}, new double[]{2.6, 2.2, 3.6}, null); I.flood(); I.strata(p.b, 3, 5);
        // starter mine: a mouth in the foot of the lookout cliff facing the beach, coal and iron showing beside it
        double[] tgt = null; for (double ofs : linspace(-10, 14, 17)) {
            double[] s0 = I.w(lu * sg, lw - ofs), g = I.w(-2 * sg, lw - ofs - 4); g[0] -= s0[0]; g[1] -= s0[1]; double L = hypot(g[0], g[1]); g[0] /= L; g[1] /= L; int[] hs = new int[44]; for (int e = 4; e < 48; e++) hs[e - 4] = I.at(s0[0] + g[0] * e, s0[1] + g[1] * e);
            for (int e = 4; e < 40; e++) if (hs[e] <= 4 && hs[e] >= 1 && hs[Math.max(e - 7, 0)] >= 11) { int lo = 99; for (int i = e + 1; i < Math.min(e + 6, 44); i++) lo = Math.min(lo, hs[i]); double sc = hs[Math.max(e - 7, 0)] - Math.abs(ofs) * 1.2 - (lo < 1 ? 14 : 0); if (tgt == null || sc > tgt[0]) tgt = new double[]{sc, s0[0] + g[0] * (e + 4), s0[1] + g[1] * (e + 4), -g[0], -g[1], hs[e]}; break; }
        }
        if (tgt == null) { double[] o = I.w(lu * sg, lw), e = I.w(sg, 0); tgt = new double[]{0, o[0] + e[0] * 18, o[1] + e[1] * 18, -e[0], -e[1], 2}; }
        double[] cam = I.w(0, 1); double mx = tgt[1], mz = tgt[2], ox = -tgt[3] * .65 + cam[0] * .6, oz = -tgt[4] * .65 + cam[1] * .6, ol = hypot(ox, oz), gx = -ox / ol, gz = -oz / ol, px = -gz, pz = gx, y0 = Math.max(Math.min(tgt[5], 3), 1), cx = mx + gx * 8, cz = mz + gz * 8, BR = r.uniform(9.5, 11.5);
        I.sdf((x, y, z) -> { double e = (x - cx) * px + (z - cz) * pz, g = (x - cx) * gx + (z - cz) * gz, k = Math.max(y - 2, 0) * .80; return Math.sqrt(e * e / 1.35 + g * g * 1.5 + k * k) - BR + 4 * (vn(x / 4 + y * .12, z / 4 - y * .1, sd + 61) - .5) + .9 * Math.sin(y * 1.1); }, STONE, cx - 18, cx + 18, -2, 18, cz - 18, cz + 18); I.strata(p.b, 3, 5);
        double[][] C = new double[5][]; int[] es = {-6, 2, 11, 20, 29}; for (int i = 0; i < 5; i++) { double e = es[i], b = 3 * Math.sin(e / 7); C[i] = new double[]{mx + gx * e + px * b, y0 + 2.6 - Math.max(e - 14, 0) * .3, mz + gz * e + pz * b}; } I.tube(C, new double[]{7.2, 6.4, 3.8, 3.0, 4.6}, null);
        for (double e : arange(-7, 17, .5)) for (double q : arange(-2.5, 3, .5)) { double b = 3 * Math.sin(e / 7) + q, x = mx + gx * e + px * b, z = mz + gz * e + pz * b; if ((e < -2 ? I.at(x, z) : 0) <= y0) { I.put(x, y0 - 1, z, GRAVEL); I.put(x, y0 - 2, z, STONE, false); } }
        List<int[]> ex = new ArrayList<>(); int ny = I.ny; for (int c = 0; c < I.n2; c++) if (hypot(I.X[c] - mx, I.Z[c] - mz) < 17) for (int y = S + (int) y0 - 1; y < S + y0 + 15; y++) if (onB[I.get(c, y)] && (I.get(c - n, y) == 0 || I.get(c + n, y) == 0 || I.get(c - 1, y) == 0 || I.get(c + 1, y) == 0)) ex.add(new int[]{c / n, c % n, y});
        for (int i = 0; i < Math.min(9, ex.size()); i++) { int[] o = ex.get(r.integers(ex.size())); int R = r.integers(2, 4); boolean iron = i % 3 == 2; for (int[] e : ex) if (Math.abs(e[0] - o[0]) + Math.abs(e[1] - o[1]) + Math.abs(e[2] - o[2]) <= R) I.block(e[0] * n + e[1], e[2], iron ? "minecraft:iron_ore" : "minecraft:coal_ore", iron ? TERRACOTTA_ORANGE : BLACKSTONE); }
        I.put(mx + gx * 8 + px * 2.2, y0 + 1, mz + gz * 8 + pz * 2.2, TORCH, false);
        // the mouth is dressed in timber and lit, with a gravel apron and two lamp posts down to the beach: seen from a raft in the bay
        I.built(() -> { for (int d = -1; d < 2; d += 2) for (int i = 0; i < 2; i++) { double e = -1 + i * 6, k = 4 - i, b = 3 * Math.sin(e / 7) + d * k, x = mx + gx * e + px * b, z = mz + gz * e + pz * b; for (int y = 0; y < 6; y++) I.put(x, y0 + y, z, LOG_DARK); I.put(x, y0 + 4, z, LOG_DARK); }
            for (int i = 0; i < 2; i++) { double e = -1 + i * 6; for (double k = -4.6 + i; k <= 4.6 - i; k += .5) { double b = 3 * Math.sin(e / 7) + k; I.put(mx + gx * e + px * b, y0 + 6, mz + gz * e + pz * b, LOG_DARK); } for (int d = -1; d < 2; d += 2) { double b = 3 * Math.sin(e / 7) + d * 2; I.put(mx + gx * e + px * b, y0 + 5, mz + gz * e + pz * b, LANTERN); } } });
        for (int c = 0; c < I.n2; c++) { double e = (I.X[c] - mx) * gx + (I.Z[c] - mz) * gz, k = Math.abs((I.X[c] - mx) * px + (I.Z[c] - mz) * pz); int t = I.floor(c); if (e < -4 && e > -20 && k < 2.6 + .14 * -e + 1.2 * fbm(I.X[c] / 4, I.Z[c] / 4, sd + 72, 2) && t >= S && t < S + 5 && Mat.kind(I.get(c, t)) == 1) I.set(c, t, GRAVEL); }
        for (int d = -1; d < 2; d += 2) Small.post(I, mx - gx * 11 + px * d * 5, mz - gz * 11 + pz * d * 5, 4, LOG_DARK);
        double[] room = Small.flat(I, I.mask((x, z, c) -> mf[c] < 34 && db[c] > 8 && !wet[c]), 10, 26);
        // worn track: beach, meadow edge, ramp, lookout
        double[][] tr = spline(new double[][]{{-14, bv - bb + 2}, {-30, -20}, {lu + 16, -26}, {lu + 3, -22}, {lu + 4, lw - 14}, {lu, lw}}, 6); I.path(w(I, sg, tr), 2.6, PATH); int[] f3 = I.floor(); I.patch(SAND, (x, z, c) -> be[c] && f3[c] < S + 2 && f3[c] >= S && !wet[c]);
        // hero tree on the lookout with a ring of stones, then woods
        double[] hp = I.w((lu - 1) * sg, lw - 1); I.tree(hp[0], hp[1], p.hero, 1.75); double[] ptd = I.seg(U, W, tr).d(), std = I.seg(U, W, sp).d(); for (int i = 0; i < 6; i++) { double q = TAU * i / 6, x = hp[0] + 7 * Math.cos(q), z = hp[1] + 7 * Math.sin(q); I.put(x, I.at(x, z), z, ANDESITE); }
        double[] mine = I.seg(new double[][]{{mx, mz}, {mx - gx * 46, mz - gz * 46}}).d(); boolean[] far = I.mask((x, z, c) -> hypot(x - mx, z - mz) > 14 && mine[c] > 8 + .25 * Math.max(0, hypot(x - mx, z - mz) - 10)), open = I.mask((x, z, c) -> ptd[c] > 4 && std[c] > 4.5 && mf[c] > 21 && db[c] > 13 && hypot(U[c] - lu, W[c] - lw) > 13); double[] dens = I.field((x, z, c) -> open[c] && far[c] ? sm(-.22, .25, fbm(U[c] / 21, W[c] / 21, sd + 18, 3) + .04) : 0);
        I.plant(p.tr, .09, SmallKit.p().where(dens).lo(3).hi(17)); I.plant(p.hi, .05, SmallKit.p().where(dens).lo(16).flat(4).size(.8, 1.1)); I.plant(p.tr, .004, SmallKit.p().where((x, z, c) -> mf[c] < 18 && ptd[c] > 4 && std[c] > 4 && db[c] > 14 ? 1 : 0).lo(3).gap(8));
        I.plant(new String[]{p.hero.equals("autumn") ? "bush" : "palm"}, .012, SmallKit.p().where((x, z, c) -> db[c] > 6 && db[c] < 12 && std[c] > 5 && far[c] ? 1 : 0).lo(1).hi(4).gap(6).on(SAND));
        I.scatter(LEAVES, .025, Opt.o().where(open).lo(4).hi(30).on(p.gr, p.gr2).slope(1.5)); I.scatter(new Mat[]{FLOWERS, WHEAT, FLOWERS}, .10, Opt.o().where((x, z, c) -> fbm(U[c] / 7, W[c] / 7, sd + 19, 2) > .18 && std[c] > 4 && ptd[c] > 2.5 ? 1 : 0).lo(3).hi(8).on(p.gr, p.gr2));
        I.scatter(BAMBOO, .25, Opt.o().where((x, z, c) -> std[c] > 2.6 && std[c] < 4.6 && W[c] > -34 ? 1 : 0).lo(2).hi(6).height(1, 3)); I.scatter(new Mat[]{CORAL_PINK, CORAL_YELLOW, KELP, KELP}, .06, Opt.o().where((x, z, c) -> gm[c] < -.1 && dO[c] < 8 ? 1 : 0).sea().height(1, 3));
        int[] f4 = I.floor(), tp = I.surf(f4); double[] rel = I.relief(f4, 3), rnd = r.random(I.n2); I.wild(() -> { for (int c = 0; c < I.n2; c++) if (rnd[c] < .05 && hypot(U[c] - lu, W[c] - lw) < 30 && f4[c] - S + 1 > 7 && onB[tp[c]] && rel[c] >= 3) I.ball(I.X[c], f4[c] - S + 1, I.Z[c], r.uniform(1, 1.9), LEAVES, 1, false); });
        // driftwood on the sand and the first raft, half built at the waterline
        for (int i = 0; i < 9; i++) { double u = r.uniform(-34, 34), w = bv - bb + r.uniform(-8, 4); double[] o = I.w(u * sg, w); int y = I.at(o[0], o[1]); if (y >= 1 && y <= 3) { double q = r.uniform(0, TAU), l = r.uniform(2, 4); I.tube(new double[][]{{o[0], y + .5, o[1]}, {o[0] + l * Math.cos(q), y + .6, o[1] + l * Math.sin(q)}}, .5, LOG); } }
        double rau = r.uniform(-6, 2), raw = bv - bb + 13; double[] ra = I.w(rau * sg, raw), bc = beach(I, ra, be, wet), lo = I.w(lu * sg, lw), me = I.w(fu * sg, fw), hn = I.w(ru * sg, rw); I.raft(ra[0], ra[1]);
        I.label(ra[0], ra[1], "First raft floats here", 0); I.label(bc[0], bc[1], "Gentle beach, spawn"); I.label(mx, mz, "Cave mouth, coal and iron", (int) y0 + 2); I.label(lo[0], lo[1], "Cliff lookout, hero tree", (int) LH); I.label(me[0], me[1], "Flat meadow for the first base"); I.label(spw[12][0], spw[12][1], "Stream and falls"); I.label(hn[0], hn[1], "Low rocky horn");
        // rewards: under the great tree, at the end of the mine, in the tide cave
        double[] lt = I.w((lu + 4) * sg, lw - 3); int lk = I.cell(lt[0], lt[1]); Small.chest(I, lk, "main"); int my = Small.inside(I, C[4][0], C[4][1], C[4][2], "side"); I.put(C[4][0] + 1, my, C[4][2] + 1, TORCH, false); int gy = Small.inside(I, gx1, 2, gz1, "secret"); I.secret(gx1, gy, gz1); I.label(gx1, gz1, "Secret: tide cave", gy);
        I.mustWalk("mine to its end", bc[0], bc[1], C[4][0], my, C[4][2], 3); I.mustWalk("tide cave", bc[0], bc[1], gx1, gy, gz1, 3); I.protect(mx - 13, -8, mz - 13, mx + 13, y0 + 8, mz + 13);
        I.bare((x, z, c) -> db[c] < 3 && dO[c] > -10 && fbm(x / 10, z / 10, sd + 77, 2) < .5 || dO[c] <= 0 && dO[c] > -14 && fbm(x / 12, z / 12, sd + 78, 2) < .1); // the bay is sand, with a weed bed or two
        I.spawn(bc[0], bc[1]); I.landing(bc[0], bc[1], 9); if (room != null) I.site(room[0], room[1], (int) room[2]); I.mustWalk("beach to lookout", bc[0], bc[1], lo[0], lo[1], 6); I.mustWalk("beach to mine", bc[0], bc[1], mx, y0, mz, 4); I.mustSail("open sea to the beach", ra[0], ra[1], 8);
        I.yaw = I.ang + sg * -r.uniform(4, 12); I.pitch = 31; I.light = p.light; I.zoom = 1.2; I.atY = 8; return I;
    }
    /** Open, nearly level sand a few steps from the raft, clear of trees. */
    private static double[] beach(SmallKit I, double[] raft, boolean[] sand, boolean[] wet) {
        int[] f = I.floor(); double[] rel = I.relief(f, 3); int best = -1; double b = 1e9;
        for (int c = 0; c < I.n2; c++) { int h = f[c] - I.sea + 1; if (!sand[c] || wet[c] || h < 1 || h > 3 || rel[c] > 2 || !I.is(c, f[c], SAND) || I.get(c, f[c] + 1) != 0 || I.get(c, f[c] + 2) != 0) continue; double d = hypot(I.X[c] - raft[0], I.Z[c] - raft[1]) + (h == 2 ? 0 : 3) + 2 * rel[c]; if (d < b) { b = d; best = c; } }
        return best < 0 ? raft : new double[]{I.X[best], I.Z[best]};
    }
    private static double[][] w(SmallKit I, int sg, double[][] p) { double[][] o = new double[p.length][]; for (int i = 0; i < p.length; i++) o[i] = I.w(p[i][0] * sg, p[i][1]); return o; }
}
