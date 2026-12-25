package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.MediumKit.*;

/** Volcano: a breached crater with a lava lake, a flow to a delta in the sea, woods and a building shelf in the lee, a cinder cone and a hidden lava tube. Port of medium.py volcano. */
public final class Volcano implements Blueprint {
    private record P(String n, Mat g, String[] t, double dens, int gap, double temp, double humid) {}
    private static final P[] PAL = {new P("tropical", GRASS_LUSH, new String[]{"jungle", "jungle", "palm", "oak"}, .05, 4, .36, .2), new P("savanna", GRASS_DRY, new String[]{"acacia", "acacia", "oak"}, .022, 6, .36, -.5), new P("frozen", GRASS_COLD, new String[]{"pine"}, .05, 3, -.72, .1)};

    @Override public Volume build(long seed) {
        final int n = 280; MediumKit I = new MediumKit(n, 150, seed, 24); Rng r = I.r; P p = PAL[mod((int) seed - 1, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; boolean frozen = p.n.equals("frozen"); int S = I.sea;
        double a = r.uniform(0, TAU), wind = a + Math.PI + r.uniform(-.45, .45), Hr = r.uniform(84, 102), Cr = r.uniform(100, 110), rc = r.uniform(19, 25), k = r.uniform(1.9, 2.4);
        double[] wx = I.warp(30, 7, 1), wz = I.warpZ(30, 7, 1), rr = I.field((x, z, c) -> hypot(wx[c], wz[c])), th = I.field((x, z, c) -> Math.atan2(wz[c], wx[c])), C = I.field((x, z, c) -> Cr * (1 + .13 * Math.cos(th[c] - wind) + .20 * I.ang(th[c], 1.1, 2))), q = I.field((x, z, c) -> rr[c] / C[c]);
        java.util.function.DoubleUnaryOperator E = t -> (Math.exp(-t * k) - Math.exp(-k)) / (1 - Math.exp(-k)); double top = Hr / E.applyAsDouble(rc / Cr);
        double[] h = I.field((x, z, c) -> { double bar = Math.abs(I.ang(th[c] + rr[c] / 260, 4.2, 3, 2)); return 3 + top * E.applyAsDouble(Math.min(q[c], 1)) - (1 - sm(0, .30, bar)) * 9 * sm(.24, .4, q[c]) * (1 - sm(.72, .95, q[c])) + 3 * fbm(x / 16, z / 16, seed + 4) * sm(.2, .5, q[c]); });
        // sea cliffs on one side, seabed
        double side = a + r.choice(-1, 1) * r.uniform(1.2, 1.6); double[] cl = I.field((x, z, c) -> 1 - sm(.35, .75, adiff(th[c], side)));
        I.edit(h, (v, x, z, c) -> { v += cl[c] * 13 * sm(.6, .9, q[c]); if (!(q[c] < 1)) v = 3 - 20 * sm(1, 1.34, q[c]); return q[c] > 1 ? Math.min(v, 2 - 26 * (q[c] - 1) * 3) : v; });
        // crater, open toward a
        double Lf = Hr * r.uniform(.56, .66), bend = r.uniform(6, 14) * r.choice(-1, 1); double[] u = I.along(a), w = I.across(a), wm = I.field((x, z, c) -> bend * Math.sin(clip(u[c] / Cr, 0, 1) * 5.2)), hw = I.field((x, z, c) -> 8 + 9 * clip(u[c] / Cr, 0, 1));
        I.edit(h, (v, x, z, c) -> {
            double cr = rr[c]; if (cr < rc * 1.6) v = Math.min(v, Hr * (1 + .10 * I.ang(th[c], 2.2, 6) - .10 * Math.cos(th[c] - a))); v += (3.5 * fbm(x / 8, z / 8, seed + 61) + 5 * Math.max(0, ridge(x / 15, z / 15, seed + 62, 4) - .45)) * sm(.62, .35, q[c]);
            if (cr < rc * 1.25) v = Math.min(v, Lf - 2 + Math.pow(Math.max(cr - rc * .62, 0) / (rc * .38), 1.5) * (Hr - Lf));
            if (u[c] > 0) v = Math.min(v, Lf + 2 - (Lf - 1) * sm(0, 1, Math.pow(clip(u[c] / Cr, 0, 1), .72)) + Math.max(0, Math.abs(w[c] - wm[c]) - hw[c]) * 1.45 + 1.5 * fbm(x / 9, z / 9, seed + 8)); return v; });
        // lava delta
        double cu = I.samp(C, pol(a, Cr * .9)); double[] D = wor(a, cu * .93, bend * Math.sin(5.2 * .93)); double dx = D[0], dz = D[1], f0 = r.uniform(30, 38); double[] dr = I.field((x, z, c) -> hypot(x - dx, z - dz)), fan = I.field((x, z, c) -> f0 * (1 + .30 * I.ang(Math.atan2(z - dz, x - dx), 2.6, 9, 2)));
        boolean[] delta = I.mask((x, z, c) -> dr[c] < fan[c] && q[c] > .6); I.edit(h, (v, x, z, c) -> delta[c] ? Math.max(v, 2.6 + 2.2 * sm(1, .3, dr[c] / fan[c]) + 1.2 * fbm(x / 6, z / 6, seed + 3)) : v); double fm = mean(fan);
        // cinder cone, lee shelf, bay
        double ca = a + r.choice(-1, 1) * r.uniform(1.0, 1.35); double[] cc = pol(ca, Cr * .60); double cx = cc[0], cz = cc[1], cw = r.uniform(17, 21), b0 = I.samp(h, cc); double[] cq = I.field((x, z, c) -> hypot(x - cx, z - cz));
        boolean[] cin = new boolean[I.n2]; I.edit(h, (v, x, z, c) -> { double cone = b0 + 4 + Math.min((cw - cq[c]) * .85, (cq[c] - 1) * 1.1 + 1) - 5 * sm(.5, 1.3, cq[c] / cw) * (1 - sm(0, .3, Math.abs(I.ang(Math.atan2(z - cz, x - cx), 3, 44, 2)))); cin[c] = cone > v && cq[c] < cw * 1.9; return cin[c] ? cone : v; });
        double[] sp0 = pol(wind, Cr * .80); double sx = sp0[0], sz = sp0[1], sr = r.uniform(20, 24), sh = r.integers(9, 14); double[] sq = I.field((x, z, c) -> hypot(x - sx + 4 * fbm(x / 14, z / 14, 5), z - sz)); I.edit(h, (v, x, z, c) -> { double e = 1 - sm(sr, sr + 11, sq[c]); return v * (1 - e) + (sh + .8 * fbm(x / 20, z / 20, 7)) * e; });
        double ba = wind + r.choice(-1, 1) * r.uniform(.42, .6); double[] by = pol(ba, I.samp(C, pol(ba, Cr * .9)) * 1.04); double bx = by[0], bz = by[1]; I.coast(h, .8, by, new double[]{dx, dz}); I.edit(h, (v, x, z, c) -> { double e = hypot(x - bx, z - bz); return e < 30 ? Math.min(v, (e - 17) * .32) : v; });
        // climb: bay, shelf, up the lee flank to the rim beside the breach
        int s = turn(wind - ba) > 0 ? 1 : -1; double[][] way = new double[10][]; way[0] = new double[]{bx * .86, bz * .86}; way[1] = sp0; for (int i = 1; i < 9; i++) { double t = i / 8.; way[i + 1] = pol(wind + s * (2.0 * t), Cr * (.70 - .42 * Math.pow(t, .9))); }
        boolean[] tr = I.trail(h, way, 3.4, 3, null, 5); double[][] rim = I.way; I.edit(h, (v, x, z, c) -> { double e = 1 - sm(sr - 5, sr, sq[c]); return v * (1 - e) + (sh + .4 * fbm(x / 20, z / 20, 7)) * e; });
        Chan brook = I.river(h, new double[][]{pol(wind - s * .25, Cr * .60), pol(wind - s * .35, Cr * .72), pol(wind - s * .22, Cr * .92), pol(wind - s * .15, Cr * 1.2)}, 3, 5, 4, 0);
        // lava courses
        double[][] main = new double[10][]; double[] tt = linspace(.12, 1, 10); for (int i = 0; i < 10; i++) main[i] = wor(a, tt[i] * cu * .95, bend * Math.sin(Math.min(tt[i] * cu * .95 / Cr, 1) * 5.2)); Chan lv = I.river(h, main, 6, 8, 2, 3); List<Chan> arms = new ArrayList<>(); List<double[]> steam = new ArrayList<>();
        double[] js = linspace(-.75, .75, 3), jo = r.uniform(-.15, .15, 3); for (int i = 0; i < 3; i++) { double j = js[i] + jo[i]; double[] e = pol(a + j, fm * 1.35), m1 = pol(a + j * .6, fm * .55); Chan c = I.river(h, new double[][]{main[9], {dx + m1[0], dz + m1[1]}, {dx + e[0], dz + e[1]}}, 4.5, 3.2, 2, 1); for (int g = 0; g < I.n2; g++) c.k()[g] &= delta[g] || dr[g] < 8; arms.add(c); steam.add(new double[]{dx + m1[0] * 1.75, dz + m1[1] * 1.75}); }
        // the bare side: old flows with raised edges, gullies of scree, fumaroles
        Rng x0 = I.extra; boolean[] keepOff = I.grow(I.mask((x, z, c) -> lv.k()[c] || tr[c]), 7); double[] flow = new double[I.n2], rib = I.field((x, z, c) -> I.ang(th[c] + rr[c] / 260, 4.2, 3, 2)); boolean[] bare = I.mask((x, z, c) -> !keepOff[c] && !delta[c] && !cin[c] && sq[c] > sr + 9 && rr[c] > rc * 1.35 && q[c] < .97);
        for (int i = 0; i < 6; i++) { double t = a + (i % 2 == 0 ? 1 : -1) * (.55 + .42 * (i / 2) + x0.uniform(-.12, .12)), q0 = x0.uniform(.26, .42), q1 = q0 + x0.uniform(.25, .5), b = x0.uniform(-.16, .16), wd = x0.uniform(3.2, 5.5); double[][] P = new double[6][]; for (int j = 0; j < 6; j++) { double g = j / 5., R = Cr * (q0 + (q1 - q0) * g); P[j] = pol(t + b * Math.sin(g * 4) + x0.uniform(-.03, .03), R); } Line l = I.seg(curve(P));
            I.edit(h, (v, x, z, c) -> { double d = l.d()[c] / (wd * (.7 + .8 * l.t()[c]) * (1 + .4 * fbm(x / 6, z / 6, seed + 71, 2))); if (d >= 1 || !bare[c]) return v; flow[c] = Math.max(flow[c], 1 - d * .5); return v + 2.1 * sm(1, .75, d) - 1.1 * sm(.62, .2, d); }); }
        List<double[]> vents = new ArrayList<>(); for (int i = 0; i < 40 && vents.size() < 4; i++) { double t = a + x0.choice(-1, 1) * x0.uniform(.5, 1.9), R = Cr * x0.uniform(.34, .72); double[] o = pol(t, R); int c = I.cell(o[0], o[1]); boolean ok = bare[c] && flow[c] == 0; for (double[] e : vents) ok &= hypot(e[0] - o[0], e[1] - o[1]) > 22; if (ok) vents.add(o); }
        I.ground(h); Volume.N3 N = I.noise3(15, 7, 15, 3, 5); I.carve((c, y, m) -> m == STONE.id && y > S + 4 && q[c] > .5 && cl[c] > .2 && N.at(c, y) > .40);
        I.dips(new Object[]{STONE, 4, ANDESITE, 2, BASALT, 3, TUFF, 3, DEEPSLATE, 2}, a, .0, 9);
        // hidden lava tube from the edge of the delta to a chamber
        double ta = a + r.choice(-1, 1) * r.uniform(.42, .5); double[] e = pol(ta, I.samp(C, pol(ta, Cr * .95)) * 1.02), mm = pol(ta + .12, Cr * .74), ch = pol(ta + .05, Cr * .52); I.tube(new double[][]{{e[0], 2, e[1]}, {mm[0], 5, mm[1]}, {ch[0], 8, ch[1]}}, new double[]{4.2, 3.4, 4}, null); I.ball(ch[0], 10, ch[1], 10, OBSIDIAN, 7); I.ball(ch[0], 10, ch[1], 8.5, null, 5.5);
        I.tidy(400);
        double[] cold = I.field((x, z, c) -> 1 - sm(-.25, .45, .62 * Math.cos(th[c] - wind) + .5 * fbm(x / 20, z / 20, seed + 11) - .55 * sm(.45, .95, 1 - q[c]) + .05)); byte[] T = new byte[I.n2];
        for (int c = 0; c < I.n2; c++) {
            double x = I.X[c], z = I.Z[c]; Mat m = fbm(x / 9, z / 9, seed + 21) > .12 ? GRAVEL : fbm(x / 12, z / 12, seed + 22) > -.1 ? TUFF : BASALT; if (h[c] > Hr * .72) m = fbm(x / 7, z / 7, seed + 23) > 0 ? DRIPSTONE : BASALT;
            else if (bare[c]) { double ev = Math.abs(rib[c]) + .12 * fbm(x / 5, z / 5, seed + 24, 2), g = fbm(x / 24, z / 24, seed + 25, 3); if (ev < .10) m = GRAVEL; else if (g > .28) m = fbm(x / 4, z / 4, seed + 26, 2) > 0 ? TERRACOTTA_BROWN : DRIPSTONE; else if (ev > .34) m = g < -.2 ? DEEPSLATE : BASALT; else if (cold[c] < .82 && fbm(x / 6, z / 6, seed + 27, 3) > .1 + 1.2 * (cold[c] - .5)) m = frozen ? SNOW : p.g; }
            if (flow[c] > 0) m = flow[c] < .68 ? BASALT : fbm(x / 3, z / 3, seed + 28, 2) > -.15 ? BLACKSTONE : BASALT; for (double[] o : vents) { double ev = hypot(x - o[0], z - o[1]) + 2 * fbm(x / 3, z / 3, seed + 29, 2); if (ev < 4.6) m = ev < 2.6 ? CALCITE : TERRACOTTA_YELLOW; } if (cold[c] < .5) m = p.g; if (cin[c]) m = fbm(x / 6, z / 6, 3) > .2 ? DRIPSTONE : TERRACOTTA_BROWN;
            if (delta[c] || u[c] > 0 && Math.abs(w[c] - wm[c]) < hw[c] * 1.15) m = fbm(x / 5, z / 5, seed + 31) > .05 ? BLACKSTONE : BASALT; if (frozen && h[c] > 30 + 8 * fbm(x / 14, z / 14, 9) && !cin[c] && adiff(th[c], a) > .45 && rr[c] > rc) m = SNOW; T[c] = m.id; }
        I.skin(T, Opt.o().under(TUFF).depth(2).on(CORR).beach(null).bed(GRAVEL).slope(frozen ? 2.4 : 2.0)); int[] f = I.floor(); Mat shore = p.n.equals("savanna") ? SAND : BLACKSTONE; for (int c = 0; c < I.n2; c++) { int hh = f[c] - S + 1; if (hh > 0 && hh <= (I.bays(I.X[c], I.Z[c]) < -.1 ? 3 : 2) && !delta[c]) { double ee = fbm(I.X[c] / 9, I.Z[c] / 9, seed + 933, 3); if (I.bays(I.X[c], I.Z[c]) + .5 * ee < .10) I.set(c, f[c], ee > .2 ? GRAVEL : shore); } }
        I.path(curve(way), 2.6, PATH); int[] f1 = I.floor(); for (int c = 0; c < I.n2; c++) if (rr[c] < rc * .80 && f1[c] - S + 1 <= Lf && u[c] < rc * .9) { for (int y = (int) Lf - 3; y <= (int) Lf; y++) I.set(c, S + y - 1, LAVA); if (fbm(I.X[c] / 4, I.Z[c] / 4, seed + 5) > .42) I.set(c, S + (int) Lf - 1, BLACKSTONE); }
        I.pour(lv, LAVA); for (Chan c : arms) I.pour(c, LAVA); boolean[] hot = I.grow(lv.k(), 2); I.patch(MAGMA, (x, z, c) -> hot[c] && !lv.k()[c] && fbm(x / 3, z / 3, 2) > .15);
        int y0 = I.at(cx, cz); I.solid((c, y, m) -> cq[c] < 3.6 && y < S + y0 + 1 && y >= S + y0 - 1, LAVA);
        I.flood(); I.pour(brook, WATER); I.put(ch[0] - 4, 6, ch[1], MAGMA);
        boolean[] av = new boolean[I.n2]; for (int c = 0; c < I.n2; c++) av[c] = lv.k()[c] || cin[c] || rr[c] < rc; boolean[] away = I.grow(av, 14), near = I.grow(tr, 2), lee = I.mask((x, z, c) -> cold[c] < .5 && dr[c] > 60);
        I.plant(p.t, p.dens, Trees.of((x, z, c) -> !away[c] && lee[c] && !near[c] && hypot(x - sx, z - sz) > 14 ? sm(1.0, .4, h[c] / (Hr * .62)) : 0).gap(p.gap, 3).hi(Hr * .62).steep(3)); I.plant("bush", .05, Trees.of((x, z, c) -> !away[c] && lee[c] && !near[c] ? 1 : 0).gap(2, 3).hi(Hr * .75).steep(4));
        if (p.n.equals("tropical")) I.coral(.04, (x, z, c) -> adiff(th[c], a) > .9 ? 1 : 0); I.talus(.012, new Mat[]{BASALT, ANDESITE, BLACKSTONE}, (x, z, c) -> cl[c]);
        double[] ra = pol(ba, Cr * 1.13); I.raft(ra[0], ra[1]); I.cam(a, r.choice(-1, 1) * r.uniform(24, 34), 25, frozen ? "day" : "sunset", 1.27, 24);
        I.label(bx * .9, bz * .9, "Landing: lee bay"); I.label(sp0, "Building shelf"); I.label(pol(wind + s * 1.2, Cr * .45), "Rim trail"); I.label(0, 0, "Lava lake"); I.label(cx, cz, "Cinder cone"); I.label(dx, dz, "Lava delta"); I.label(e, "Secret: lava tube");
        // bombs thrown out of the crater, burnt trunks where the woods end, vents
        for (int i = 0; i < 26; i++) { double[] o = pol(x0.uniform(0, TAU), Cr * x0.uniform(.32, .9)); int c = I.cell(o[0], o[1]); if (!bare[c]) continue; double R = x0.uniform(.8, 2.4); I.ball(o[0], I.at(o[0], o[1]) + R * .2, o[1], R, i % 5 == 0 ? OBSIDIAN : BLACKSTONE, R * .8); }
        for (int i = 0, k0 = 0; i < 400 && k0 < 16; i++) { double[] o = pol(x0.uniform(0, TAU), Cr * x0.uniform(.35, .85)); int c = I.cell(o[0], o[1]); if (bare[c] && !away[c] && flow[c] == 0 && cold[c] > .45 && cold[c] < .95) { I.snag(o[0], o[1], LOG_DARK); k0++; } }
        for (double[] o : vents) { int y = I.at(o[0], o[1]); I.set(I.cell(o[0], o[1]), S + y - 1, MAGMA); I.hook("fumarole", o[0], y, o[1], 3); } I.hook("smoke", 0, (int) Lf + 1, 0, rc * .7); for (double[] o : steam) I.hook("steam", o[0], 1, o[1], 7); I.hook("smoke", cx, y0 + 2, cz, 3);
        // routes, loot, ground for buildings
        double[] sea = e; for (double k1 = 1.0; k1 < 1.4; k1 += .02) { sea = new double[]{e[0] * k1, e[1] * k1}; if (I.at(sea[0], sea[1]) < -1) break; }
        I.tread(new double[][]{{sea[0], sea[1], 0}, {e[0], e[1], 0}, {mm[0], mm[1], 2}, {ch[0], ch[1], 5}, {ch[0] + 4, ch[1], 5}}, 3, BLACKSTONE, 4); I.loot(ch[0] + 4, 5, ch[1], "secret"); I.tread(rim, 2.6, GRAVEL, 4); double[] lip = {rim[rim.length - 1][0], rim[rim.length - 1][1]}; bank(I, 11, I.mask((x, z, c) -> cold[c] >= .5 && q[c] < 1.02)); I.arrive(I.beach(bx * .86, bz * .86), 8);
        I.cache("main", lip, 16, BLACKSTONE, BASALT); I.cache("side", pol(ca, Cr * .60 + cw * 1.3), 30, BASALT, BLACKSTONE); I.cache("side", pol(ba - .25 * s, Cr * .86), 34, ANDESITE, GRAVEL); I.route("to the crater rim", lip, 5); I.route("to the building shelf", sp0, 20); I.secret(ch[0] + 4, 5, ch[1]); I.route("lava tube", ch[0] + 4, 5, ch[1], 3);
        I.keep(new double[]{0, 0}, rc * 1.2, Lf - 6, Hr + 8); I.keep(ch, 12, 1, 18); I.keep(cc, 9, b0 - 4, b0 + 30); I.plot(sp0); I.plots(2);
        return I;
    }
    /** Walls every lava block in, so that it lies still for ever, and lays bare rock around it wider than fire can jump: lava lights things up to three blocks off, fire climbs four, a crown reaches out five. */
    private static void bank(MediumKit I, double bare, boolean[] ash) {
        int[] D = {1, -1, I.nx, -I.nx}; boolean[] hot = new boolean[I.n2]; for (int c = 0; c < I.n2; c++) for (int y = 1; y < I.ny; y++) if (I.is(c, y, LAVA)) { hot[c] = true; break; }
        I.built(() -> {
            for (int c = 0; c < I.n2; c++) if (hot[c]) for (int y = 1; y < I.ny; y++) if (I.is(c, y, LAVA)) {
                I.set(c, y, LAVA); if (open(I, c, y - 1)) I.set(c, y - 1, BLACKSTONE); // the bed
                for (int d : D) { int e = c + d; if (hot[e] || !open(I, e, y)) continue; for (int k = y; k > 0 && k > y - 40 && open(I, e, k); k--) I.set(e, k, k == y || k % 3 == 0 ? BLACKSTONE : BASALT); } } // the bank, down to the ground
            double[] far = I.edt((x, z, c) -> !hot[c]); int[] f = I.floor(); for (int c = 0; c < I.n2; c++) if (far[c] > 0 && far[c] < bare && f[c] >= I.sea) { Mat m = Mat.of(I.get(c, f[c])); I.set(c, f[c], m == PATH || m == SNOW || m == MAGMA || rock(m) ? m : fbm(I.X[c] / 5, I.Z[c] / 5, I.seed + 41) > 0 ? BASALT : TUFF); }
            // the pack's lava springs would open in the ash and run down to the woods: the skin of these slopes is ours, as deep as any side of it shows
            for (int c = 0; c < I.n2; c++) if (ash[c] && f[c] >= I.sea) { int x = c % I.nx, z = c / I.nx, lo = f[c]; if (x < 1 || z < 1 || x > I.nx - 2 || z > I.nz - 2) continue; for (int d : D) lo = Math.min(lo, f[c + d]); for (int y = f[c]; y >= Math.max(I.sea, Math.max(lo - 2, f[c] - 24)); y--) { int m = I.get(c, y) & 255; if ((Mat.kind(m) & 1) == 1) I.set(c, y, Mat.of(m)); } } });
    }
    private static boolean rock(Mat m) { for (Mat q : CORR) if (q == m) return m != STONE; return m == GRAVEL || m == CALCITE || m == DRIPSTONE || m == OBSIDIAN || m.name().startsWith("TERRACOTTA"); }
    private static boolean open(MediumKit I, int c, int y) { int k = Mat.kind(I.get(c, y) & 255); return k == 0 || k == 2 || k == 4; }
}
