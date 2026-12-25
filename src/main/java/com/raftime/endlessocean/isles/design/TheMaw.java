package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.MediumKit.*;

/** The Maw: a high wooded island round one great hole; a ledge winds down past waterfalls to a lit lake, a toothed sea tunnel leads in below. Port of medium.py maw. */
public final class TheMaw implements Blueprint {
    private record P(String n, Mat g, String[] t, String hero, double temp, double humid) {}
    private static final P[] PAL = {new P("jungle", GRASS_LUSH, new String[]{"jungle", "jungle", "oak"}, "cherry", .36, .2), new P("blossom", GRASS_CHERRY, new String[]{"cherry", "cherry", "birch"}, "gold", 0, -.1),
        new P("gold birch", GRASS, new String[]{"gold", "gold", "autumn", "birch"}, "cherry", 0, .2), new P("dark pine", GRASS_DARK, new String[]{"pine", "pine", "oak"}, "autumn", -.3, .2)};

    @Override public Volume build(long seed) {
        final int n = 240; MediumKit I = new MediumKit(n, 118, seed, 26); Rng r = I.r; P p = PAL[mod((int) seed - 1, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; int S = I.sea;
        double a = r.uniform(0, TAU), Cr = r.uniform(86, 93), lo = r.uniform(21, 25), hi = r.uniform(50, 60), R0 = r.uniform(29, 34), hu = r.uniform(2, 10), ca = Math.cos(a), sa = Math.sin(a); double[] u = I.along(a);
        double[] wx = I.warp(26, 8, 1), wz = I.warpZ(26, 8, 1), rr = I.field((x, z, c) -> hypot(wx[c], wz[c])), th = I.field((x, z, c) -> Math.atan2(wz[c], wx[c])), C = I.field((x, z, c) -> Cr * (1 + .22 * I.ang(th[c], 1.2, 2) + .05 * Math.cos(2 * (th[c] - a)))), q = I.field((x, z, c) -> rr[c] / C[c]);
        double ra = a + r.choice(-1, 1) * r.uniform(1.25, 1.6);
        double[] h = I.field((x, z, c) -> {
            double P = lo + (hi - lo) * sm(.75, -.8, u[c] / Cr) + 3 * fbm(x / 28, z / 28, seed + 3), ramp = 1 - sm(.30, .62, adiff(th[c], ra)), e = .86 + .035 * I.ang(th[c], 9, 5, 2), t = q[c], v = t < e ? P : t < e + .09 ? P - P * .45 * sm(e, e + .03, t) - P * .45 * sm(e + .045, e + .085, t) : 3.5;
            if (t >= e + .09) v = 3.5 - 3.5 * sm(e + .09, 1, t); double g = 3 + (P - 3) * Math.pow(sm(1.0, .50, t), .9); v = v * (1 - ramp) + Math.min(P, g) * ramp; return t > 1 ? -24 * sm(1, 1.3, t) : v; });
        double[] H = wor(a, -hu, r.uniform(-5, 5)); double hx = H[0], hz = H[1]; double[] ph = I.field((x, z, c) -> Math.atan2(z - hz, x - hx)), hr = I.field((x, z, c) -> hypot(x - hx, z - hz));
        double fa = ra + (turn(ra - a) > 0 ? .62 : -.62) * .55; double[] ft = pol(fa, Cr * .66), sq = I.field((x, z, c) -> hypot(x - ft[0], z - ft[1]) * (1 + .62 * fbm(x / 21, z / 21, seed + 71, 3)) + 5 * fbm(x / 7, z / 7, seed + 72, 2)), roll = I.field((x, z, c) -> 1.1 * fbm(x / 15, z / 15, seed + 73, 3)); double fr = I.samp(h, ft); I.edit(h, (v, x, z, c) -> { double k = 1 - sm(13, 31, sq[c]); return v * (1 - k) + (fr + roll[c]) * k; }); I.coast(h, 1, pol(ra, Cr), pol(a, Cr));
        double br = n / 2. - 3; while (br > Cr * .7 && I.samp(h, pol(ra, br)) < .8) br--; // the ramp starts at the true waterline
        double[] base = pol(ra, br), l0 = {hx + ca * (R0 + 13), hz + sa * (R0 + 13)}; double[][] P1 = {base, pol(ra, Math.min(br - 4, Cr * .74)), pol(ra * .6 + a * .4, Cr * .66), l0}; boolean[] tr = I.trail(h, P1, 3.4, 3, null, 6); double[][] ramp = dry(I.way); I.edit(h, (v, x, z, c) -> { double k = 1 - sm(12, 19, sq[c]); return v * (1 - k) + (fr + roll[c]) * k; });
        double[] fl = {a + Math.PI - .75 + r.uniform(-.15, .15), a + Math.PI + .1 + r.uniform(-.2, .2), a + Math.PI + .95 + r.uniform(-.15, .15)}; fl = Arrays.copyOf(fl, r.integers(2, 4)); List<Chan> ch = new ArrayList<>();
        for (double t : fl) ch.add(I.river(h, new double[][]{{hx + Math.cos(t) * (R0 + 26), hz + Math.sin(t) * (R0 + 26)}, {hx + Math.cos(t + .14) * (R0 + 18), hz + Math.sin(t + .14) * (R0 + 18)}, {hx + Math.cos(t) * (R0 + 2), hz + Math.sin(t) * (R0 + 2)}}, 5, 4, 3, Double.NaN));
        I.ground(h); Volume.N3 N = I.noise3(13, 9, 13, 3, 5);
        // the hole: a bell with one ledge winding down it
        double fr0 = I.samp(h, l0), D = (fr0 - 1) / .93; double[] Rb = I.field((x, z, c) -> R0 * (1 + .16 * I.ang(ph[c], 1.3, 40, 2))); int sgn = r.choice(-1, 1); double[] led = I.field((x, z, c) -> fr0 - D * (mod(sgn * (ph[c] - a), TAU) / TAU)), lw = I.field((x, z, c) -> 5.5 + 1.6 * I.ang(ph[c], 3, 41, 2));
        I.carve((c, yy, m) -> { int y = yy - S; if (y < 0 || hr[c] > Rb[c] + 24) return false; double R = Rb[c] + (y >= led[c] ? lw[c] : 0) + (y < Math.min(led[c] - 2, 12) ? 1.5 : 0) + Math.max(0, y - 22) * .10; return hr[c] < R + 2.2 && (hr[c] < R - 2.2 || hr[c] < R + 2.2 * N.at(c, yy)); });
        int[] lk = new int[I.n2]; for (int c = 0; c < I.n2; c++) lk[c] = hr[c] < Rb[c] + 2 ? (int) Math.rint((adiff(ph[c], a) > .55 ? -9 * sm(1, .55, hr[c] / Rb[c]) + 2.4 * sm(.80, 1.0, hr[c] / Rb[c]) : -7) + S) : 999; I.carve((c, y, m) -> y >= lk[c] && y < S + 1);
        // sea tunnel with a toothed mouth
        double mo = I.samp(C, pol(a, Cr * .9)) + 11; double[] mouth = {ca * mo, sa * mo}, inn = {hx + ca * (R0 - 6), hz + sa * (R0 - 6)}; Line L = I.seg(curve(new double[][]{inn, {(mouth[0] + inn[0]) / 2 - sa * 4, (mouth[1] + inn[1]) / 2 + ca * 4}, mouth}, 4));
        I.carve((c, yy, m) -> { int y = yy - S; double d = L.d()[c], t = L.t()[c]; if (y < -8 || d > 16 || hr[c] < R0 - 6 || t > 1) return false; double W = 9.4 + 5 * sm(.55, 1, t), g = Math.max(y, 0) / (14 + 3 * sm(.55, 1, t)); return d < W * Math.sqrt(clip(1 - g * g, 0, 1)) + .8 * N.at(c, yy); });
        for (int j = 0; j < 7; j++) { double s = (j - 3) / 3.4, ry = 14 * Math.sqrt(1 - s * s * .95); I.cyl(mouth[0] - ca * 15 - sa * s * 12, Math.max(Math.abs(s) < .5 ? 11.5 : 3, ry - r.uniform(4, 8) * (1 - .25 * Math.abs(s))), ry + 3, mouth[1] - sa * 15 + ca * s * 12, .5, STONE, 2.4); }
        // caves off the floor, hidden room behind the widest fall
        List<double[]> caves = new ArrayList<>(); int nc = r.integers(3, 5); for (int j = 0; j < nc; j++) {
            double t = a + Math.PI + (j - 1.5) * .95 + r.uniform(-.2, .2) + .45, co = Math.cos(t), si = Math.sin(t), qx = hx + Math.cos(t + .2) * (R0 + 20), qz = hz + Math.sin(t + .2) * (R0 + 20); I.tube(new double[][]{{hx + co * (R0 - 1), 3, hz + si * (R0 - 1)}, {hx + co * (R0 + 10), 4, hz + si * (R0 + 10)}, {qx, 3, qz}}, new double[]{4.6, 3.4, 2.6}, null); I.ball(qx, 4, qz, 6, null, 4.5); caves.add(new double[]{qx, qz}); I.put(qx, 0, qz, SHROOMLIGHT); I.put(qx + 2, 1, qz + 2, SHROOMLIGHT); }
        double t0 = fl[0], c0 = Math.cos(t0), s0 = Math.sin(t0), yl = fr0 - D * (mod(sgn * (t0 - a), TAU) / TAU); double[] sec = {hx + c0 * (R0 + 17), yl + 3, hz + s0 * (R0 + 17)}; I.tube(new double[][]{{hx + c0 * (R0 + 3), yl + 2, hz + s0 * (R0 + 3)}, sec}, 2.4, null); I.ball(sec[0], sec[1], sec[2], 6.5, CALCITE, 5); I.ball(sec[0], sec[1], sec[2], 5.4, null, 4);
        for (int i = 0; i < fl.length; i++) { double Le = ch.get(i).low(), co = Math.cos(fl[i]), si = Math.sin(fl[i]); I.tube(new double[][]{{hx + co * (R0 + 9), Le - 3.5, hz + si * (R0 + 9)}, {hx + co * (R0 - 1), Le - 3, hz + si * (R0 - 1)}}, new double[]{3.5, 2.2}, STONE, false); }
        I.dips(new Object[]{STONE, 5, ANDESITE, 2, STONE, 3, TUFF, 2, CALCITE, 1, STONE, 4, DEEPSLATE, 1}, a, .10, 5); I.tidy(400);
        byte[] T = new byte[I.n2]; for (int c = 0; c < I.n2; c++) T[c] = (hr[c] < Rb[c] + lw[c] + 2 ? MOSS : fbm(I.X[c] / 11, I.Z[c] / 11, seed + 9) > .38 ? p.n.equals("blossom") ? MOSS : PODZOL : p.g).id; I.skin(T, Opt.o().on(STONE, ANDESITE, TUFF, DEEPSLATE, BASALT, BLACKSTONE, CALCITE).slope(1.6)); I.shore(p.g, SAND, GRAVEL); I.path(curve(P1), 2.6, PATH); I.flood();
        for (int i = 0; i < fl.length; i++) {
            Chan k = ch.get(i); I.pour(k, WATER); int Le = (int) k.low(); double co = Math.cos(fl[i]), si = Math.sin(fl[i]), px = hx + co * (R0 - 1.8), pz = hz + si * (R0 - 1.8); for (double s : arange(0, 9, .5)) for (double g : arange(-1.6, 1.7, .5)) I.put(px + co * s - si * g, Le - 1, pz + si * s + co * g, WATER);
            I.waterfall(px, pz, Le - 1, co, si, 4, null, 0); I.waterfall(px - co, pz - si, Le - 1, co, si, 3, null, 0); }
        // payoff: lit islet tree in the lake
        double ix = hx - ca * 3, iz = hz - sa * 3; I.cyl(ix, -9, 1, iz, 9, STONE, 5.5); I.cyl(ix, 1, 1, iz, 5.4, MOSS); boolean[] lamp = new boolean[I.n2]; for (int c = 0; c < I.n2; c++) lamp[c] = r.random() < .045 && hr[c] < Rb[c] - 2 && hr[c] > 7; int[] f = I.floor(); for (int c = 0; c < I.n2; c++) if (lamp[c] && f[c] < S - 1) I.set(c, Math.min(f[c] + 1, S - 2), SEA_LANTERN);
        I.tree(ix, iz, p.hero, 1.9); for (int i = 0; i < 8; i++) { double t = TAU * i / 8; I.put(ix + 4.2 * Math.cos(t), 2, iz + 4.2 * Math.sin(t), LANTERN); }
        I.vines(.10, 4, 14, .35, (x, z, c) -> hr[c] < Rb[c] + lw[c] + 6 ? 1 : 0); I.vines(.03, 3, 8, 0, (x, z, c) -> hr[c] > Rb[c] + 12 ? 1 : 0);
        boolean[] near = I.grow(tr, 2); I.plant(p.t, .05, Trees.of((x, z, c) -> hr[c] > Rb[c] + lw[c] + 4 && !near[c] ? sm(-.5, .35, fbm(x / 24, z / 24, seed + 30)) * (.03 + .97 * sm(10, 25, sq[c])) : 0).gap(4, 5)); I.plant("bush", .03, Trees.of((x, z, c) -> hr[c] > Rb[c] + lw[c] + 2 ? sq[c] < 18 ? .05 + .4 * sm(9, 18, sq[c]) : 1 : 0).gap(2, 3).steep(3)); I.plant("bush", .05, Trees.of((x, z, c) -> hr[c] < Rb[c] + 2 ? 1 : 0).gap(2, 2).steep(3).size(.6, .9));
        I.talus(.02, new Mat[]{STONE, ANDESITE, TUFF}, 1.2, 3.2, (x, z, c) -> rr[c] > 50 ? 1 : 0, 11, -2); I.coral(.03, (x, z, c) -> rr[c] > 60 ? 1 : 0);
        double rx = mouth[0] + ca * 12, rz = mouth[1] + sa * 12, rk = Math.min(1, (n / 2. - 6) / Math.max(Math.abs(rx), Math.abs(rz))); I.raft(rx * rk, rz * rk); I.cam(a, r.choice(-1, 1) * r.uniform(14, 24), 37, "day", 1.17, 21);
        I.label(base, "Landing: green ramp"); I.label(ft, "Building meadow"); I.label(l0, "Ledge path begins"); I.label(ix, iz, "Lit lake and tree"); I.label(mouth, "Sea tunnel"); I.label(caves.get(0), "Cave mouth"); I.label(sec[0], sec[2], "Secret: behind the fall");
        I.scatter(new Mat[]{FLOWERS, WHEAT, WHEAT}, .16, Opt.o().where((x, z, c) -> sq[c] < 24 && fbm(x / 6, z / 6, seed + 74, 2) > .05 ? 1 : 0).lo(4).slope(1.2).on(p.g)); // meadow flowers
        // the ledge: sure footing all the way round the bell
        double[][] ring = new double[121][]; for (int i = 0; i <= 120; i++) { double f0 = .015 + .90 * i / 120, t = a + sgn * f0 * TAU, R = R0 * (1 + .16 * I.ang(t, 1.3, 40, 2)) + (5.5 + 1.6 * I.ang(t, 3, 41, 2)) * .62; ring[i] = new double[]{hx + Math.cos(t) * R, hz + Math.sin(t) * R, Math.rint(fr0 - D * f0) + 0.}; }
        double near0 = 1e9; double[] fork = ramp[0]; for (double[] o : ramp) { double d = hypot(o[0] - ft[0], o[1] - ft[1]); if (d < near0) { near0 = d; fork = o; } } double[][] lane = {fork, {fork[0], fork[1], fork[2]}}; if (near0 > 14) { double g = 1 - 12 / near0, ex = fork[0] + (ft[0] - fork[0]) * g, ez = fork[1] + (ft[1] - fork[1]) * g; lane[1] = new double[]{ex, ez, I.samp(h, ex, ez)}; }
        I.treads(2.4, PATH, 4, ramp, ease(lane)); double[][] full = new double[122][]; System.arraycopy(ring, 0, full, 1, 121); full[0] = new double[]{l0[0], l0[1], I.at(l0[0], l0[1])}; I.tread(full, 2.4, STONE, 4); double sr = R0 * (1 + .16 * I.ang(t0, 1.3, 40, 2)) + (5.5 + 1.6 * I.ang(t0, 3, 41, 2)) * .62, sy = Math.rint(yl); I.tread(new double[][]{{hx + c0 * sr, hz + s0 * sr, sy}, {sec[0], sec[2], sy}}, 2.4, CALCITE, 3); I.loot(sec[0], (int) sy, sec[2], "secret");
        I.arrive(I.approach(I.beach(base[0], base[1]), ramp, PATH), 7); double[] cv = caves.get(caves.size() - 1); I.cache("main", new double[]{ix, iz}, 14, BRICK_MOSSY, MOSS); I.cache("side", cv, 9, ANDESITE, STONE); I.chest(cv[0], I.under(cv[0], cv[1], 4), cv[1], "side"); I.cache("side", pol(a + Math.PI, Cr * .72), 34, BRICK_MOSSY, ANDESITE);
        I.route("green ramp to the meadow", ft, 18); I.route("ledge to the lake", hx + Math.cos(a) * -(R0 * .5), 0, hz - sa * R0 * .5, 8); I.route("cave", cv[0], 1, cv[1], 5); I.secret(sec[0], (int) sy, sec[2]); I.route("room behind the fall", sec[0], sy, sec[2], 3); I.mustSail("sea tunnel to the lake", hx + ca * (R0 - 8), hz + sa * (R0 - 8), 10);
        for (int i = 0; i < fl.length; i++) I.hook("mist", hx + Math.cos(fl[i]) * (R0 - 3), 0, hz + Math.sin(fl[i]) * (R0 - 3), 6); I.hook("fireflies", ix, 3, iz, 14);
        I.keep(H, R0 + 3, -12, hi + 12); I.keep(new double[]{sec[0], sec[2]}, 8, sec[1] - 6, sec[1] + 6); for (double[] o : caves) I.keep(o, 7, -2, 9); I.protect(Math.min(inn[0], mouth[0]) - 14, -10, Math.min(inn[1], mouth[1]) - 14, Math.max(inn[0], mouth[0]) + 14, 20, Math.max(inn[1], mouth[1]) + 14); I.plot(ft); I.plots(1);
        return I;
    }
}
