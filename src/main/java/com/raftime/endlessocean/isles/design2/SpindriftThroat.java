package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.MidKit.*;

/**
 * 053 Spindrift Throat. Two volcanic ridges press a channel of surf into a chamber under a terrace; spray leaves it through a row of round vents with bells of polished basalt and
 * white lips. A stone gantry on pairs of corbels runs along the cliff beside them, and a ladder goes down from it to a cave over the chamber.
 */
public final class SpindriftThroat implements Blueprint {
    private record P(String n, Mat g, String[] t, double dens, double temp, double humid) {}
    private static final P[] PAL = {new P("dry slopes", GRASS_DRY, new String[]{"acacia", "bush", "dead"}, .016, .5, -.5), new P("cold slopes", GRASS_COLD, new String[]{"pine", "pine", "dead"}, .022, -.1, -.2), new P("green slopes", GRASS_LUSH, new String[]{"jungle", "oak", "bush"}, .022, .4, .0)};
    private static final Mat WHITE = QUARTZ, SMOOTH = IRON; // stand for diorite and polished basalt

    @Override public Volume build(long seed) {
        final int n = 304; MidKit I = new MidKit(n, 104, seed, 24); Rng r = I.r; P p = PAL[mod((int) seed - 1, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; final int S = I.sea, ny = I.ny; I.look(WHITE, "minecraft:polished_diorite"); I.look(SMOOTH, "minecraft:polished_basalt");
        Sketch plan = new Sketch("37.2643 37.6476 33.3463 24.27 x2.365564", 256, seed); double[] sk = plan.field(I); I.edit(sk, (v, x, z, c) -> v + .6 * fbm(x / 22, z / 22, seed + 1, 3) + .25 * fbm(x / 8, z / 8, seed + 2, 2));
        double[] C = mid(plan.spot("43"), plan.spot("54"), .6), E = plan.spot("47"); double a = dir(C, E) + r.uniform(-.1, .1), ca = Math.cos(a), sa = Math.sin(a); double[] low = plan.spot("26"); int s = (low[0] - C[0]) * -sa + (low[1] - C[1]) * ca > 0 ? -1 : 1; // the gantry's cliff stands away from the landing
        double[] u = I.field((x, z, c) -> (x - C[0]) * ca + (z - C[1]) * sa), w = I.field((x, z, c) -> (-(x - C[0]) * sa + (z - C[1]) * ca) * s); double half = r.uniform(20, 23), wide = r.uniform(10.5, 12.5), thr = r.uniform(6.6, 8.4); int T = r.integers(17, 20); // +w = the side of the cliff
        double[] bend = I.field((x, z, c) -> 9 * Math.sin(u[c] / 34. + seed % 7) * sm(half, half + 40, u[c])); double[] gut = I.field((x, z, c) -> Math.abs(w[c] - bend[c]) - thr - .11 * Math.max(0, u[c] - half - 8) - 1.3 * fbm(x / 7, z / 7, seed + 3, 2));
        I.edit(sk, (v, x, z, c) -> { double core = 1 - sm(.8, 1.35, hypot(u[c] / 42, w[c] / 40) + .15 * fbm(x / 12, z / 12, seed + 4, 2)), jaws = (1 - sm(20, 38, Math.abs(gut[c]))) * sm(half + 62, half + 34, u[c]) * sm(-10, 6, u[c]); return Math.max(v, Math.max(4.4 * core, 3.2 * jaws) - .4); });
        double[] cut = I.field((x, z, c) -> u[c] > half - 6 ? gut[c] : 9); double[] out = I.sdist(I.mask((x, z, c) -> sk[c] <= 0 || cut[c] < 0));
        double[] h = I.field((x, z, c) -> {
            if (out[c] > 0) return cut[c] < 1 ? Math.min(-8, I.sea(out[c], x, z)) : I.sea(out[c], x, z); double in = -out[c], rg = ridge(x / 26, z / 26, seed + 5, 4), v = pw(sk[c], 0, .9, .6, 3, 1.5, 7, 3, 14, 5, 24, 8, 33) + 6 * (rg - .5) * sm(6, 20, in);
            double gate = sm(half + 58, half + 6, u[c]) * sm(-12, 6, u[c]) * (1 - sm(9, 26, Math.abs(gut[c]))); v = Math.max(v, (T + 5 + 7 * fbm(x / 15, z / 15, seed + 6, 2)) * gate); boolean steep = gate > .05 || cut[c] < 30 && u[c] > half - 8; return Math.min(v, 1 + in * (steep ? 4 : .5 + .4 * I.bays(x, z)) + 3 * Math.max(0, in - 11)); });
        // ---- terrace over the chamber, cliff beside it
        double cliff = wide + 5; I.edit(h, (v, x, z, c) -> { double e = Math.max(Math.abs(u[c]) - half - 7, Math.abs(w[c]) - wide - 8) + 2.4 * fbm(x / 8, z / 8, seed + 7, 2); if (u[c] < half + 9) v += (T + .6 * fbm(x / 9, z / 9, seed + 8, 2) - v) * (1 - sm(0, 9, e)); double f = w[c] - cliff - 1.2 * fbm(u[c] / 7, 3, seed + 9, 2), lo = Math.max(Math.abs(u[c] + 2) - half - 8, w[c] - cliff - 17); if (f > 0) v = Math.max(v, (T + 15 + 5 * fbm(x / 13, z / 13, seed + 10, 2)) - Math.max(0, lo) * 1.1); return cut[c] < 0 && u[c] > half + 3 ? Math.min(v, -8) : v; });
        double[] M = mid(low, plan.spot("27"), .35); double mh = r.integers(6, 9); double[] mq = I.field((x, z, c) -> hypot(x - M[0], z - M[1]) + 3 * fbm(x / 12, z / 12, seed + 11, 2)); I.edit(h, (v, x, z, c) -> { double k = 1 - sm(13, 24, mq[c]); return out[c] > -3 ? v : v * (1 - k) + (mh + .5 * fbm(x / 15, z / 15, seed + 12, 2)) * k; });
        double tb = dir(C, M), Rs = I.shore(sk, M, tb); double[] bay = off(M, tb, Rs); I.coast(h, .9, bay, off(C, a, half + 40)); I.edit(h, (v, x, z, c) -> { double e = hypot(x - bay[0], z - bay[1]) + 3 * fbm(x / 9, z / 9, seed + 13, 2); return e < 26 ? Math.min(v, (e - 12) * .36) : v; }); double[] bi = off(bay, tb + Math.PI, 14);
        double[] t0 = at(C, ca, sa, s, -half - 5, 0), tw = at(C, ca, sa, s, -half - 13, -20); boolean[] tr = I.trail(h, new double[][]{bi, M, mid(M, tw, .55), tw, t0, at(C, ca, sa, s, -half + 2, 1)}, 3, 3, null, 5); double[][] up = dry(I.way);
        I.edit(h, (v, x, z, c) -> cut[c] < 0 && u[c] > half + 3 ? Math.min(v, -8) : v); // nothing laid since may close the throat
        I.ground(h); double tl = r.uniform(.05, .12); I.paint((c, y, m) -> m != STONE.id ? null : new Mat[]{BASALT, BASALT, TUFF, BLACKSTONE, BASALT, BLACKSTONE, TUFF, BASALT}[mod((int) Math.floor((y + tl * u[c] + 3 * fbm(I.X[c] / 40, I.Z[c] / 40, seed + 14, 2)) / 2.2), 8)]);
        // ---- the chamber and its mouth
        I.sdf((x, y, z) -> { double U = (x - C[0]) * ca + (z - C[1]) * sa, W = -(x - C[0]) * sa + (z - C[1]) * ca, k = .10 * fbm(x / 8, z / 8 + y * .15, seed + 21, 2); return Math.sqrt(Math.pow(U / half, 2) + Math.pow(W / wide, 2) + Math.pow(y / (y > 0 ? roof(T) : 9), 2)) - 1 + k; }, null, C[0] - 28, C[0] + 28, -10, T - 3, C[1] - 28, C[1] + 28);
        for (int c = 0; c < I.n2; c++) if (u[c] > 6 && u[c] < half + 16 && Math.abs(w[c] - bend[c]) < 7) { double g = Math.abs(w[c] - bend[c]); int t = (int) (roof(T) * Math.sqrt(Math.max(0, 1 - Math.pow(g / 8.4, 2))) + .5); for (int y = -8; y < t; y++) I.drop(c, S + y); }
        return works(I, r, p, C, ca, sa, s, a, half, wide, cliff, T, u, w, gut, h, out, mq, M, bi, up, tr);
    }
    private static double roof(int T) { return T - 6.5; }
    private static double[] at(double[] C, double ca, double sa, int s, double u, double w) { return new double[]{C[0] + ca * u - sa * w * s, C[1] + sa * u + ca * w * s}; }
    private static double[] at(double[] C, double ca, double sa, int s, double u, double w, double y) { double[] q = at(C, ca, sa, s, u, w); return new double[]{q[0], q[1], y}; }

    private Volume works(MidKit I, Rng r, P p, double[] C, double ca, double sa, int s, double a, double half, double wide, double cliff, int T, double[] u, double[] w, double[] gut, double[] h, double[] out, double[] mq, double[] M, double[] bi, double[][] up, boolean[] tr) {
        final int S = I.sea, ny = I.ny; final long seed = I.seed; int G = T + 6;
        I.lips(4, (x, z, c) -> Math.abs(u[c]) < half + 18 && Math.abs(w[c]) < wide + 4); I.tidy(300);
        byte[] top = new byte[I.n2]; for (int c = 0; c < I.n2; c++) top[c] = (fbm(I.X[c] / 12, I.Z[c] / 12, seed + 31, 2) > .3 ? GRAVEL : p.g).id; I.skin(top, Opt.o().on(STONE, BASALT, TUFF, BLACKSTONE).depth(2).beach(GRAVEL).bed(GRAVEL).slope(1.9).where((x, z, c) -> Math.abs(u[c]) < half + 5 && w[c] > -wide - 3 && w[c] < cliff + 3 ? 0 : 1)); I.shore(p.g, GRAVEL, TUFF); I.path(xz(up), 2.6, GRAVEL); I.flood();
        // ---- vents: a bell under the roof, a throat, a white lip
        List<double[]> vents = new ArrayList<>(); double step = r.uniform(6.4, 8.2); for (double q = -half + 7; q < half - 5; q += step + r.uniform(-.6, .8)) vents.add(at(C, ca, sa, s, q, r.uniform(-1.6, .8), roof(T) * Math.sqrt(1 - q * q / half / half)));
        I.built(() -> { for (double[] v : vents) { int y0 = (int) v[2] - 2; for (int c = 0; c < I.n2; c++) { double l = hypot(I.X[c] - v[0], I.Z[c] - v[1]); if (l > 7) continue; for (int y = y0; y < T + 2; y++) { double R = 1.75 + Math.max(0, y0 + 5 - y) * .75, e = y >= T ? (y == T ? 1.9 : 1.3) : 1.6; if (l < R) I.drop(c, S + y); else if (l < R + e && (y >= T || I.hard(c, S + y))) I.set(c, S + y, y >= T && mod((int) Math.floor(Math.atan2(I.Z[c] - v[1], I.X[c] - v[0]) / TAU * 12), 2) == 0 ? WHITE : SMOOTH); } } } });
        // ---- the gantry along the cliff
        double g0 = -half - 1, g1 = half - 4, gw = cliff - 1.6; double[][] walk = {at(C, ca, sa, s, g0 - 9, gw, T), at(C, ca, sa, s, g0, gw, G), at(C, ca, sa, s, g1, gw, G)}; List<double[]> cor = new ArrayList<>(); for (double q = g0 + 2; q < g1; q += 5.5) { cor.add(at(C, ca, sa, s, q - 1, gw)); cor.add(at(C, ca, sa, s, q + 1, gw)); }
        for (int c = 0; c < I.n2; c++) { double q = w[c] - gw; if (Math.abs(q) > 1.9 || u[c] < g0 - 9 || u[c] > g1 + 1) continue; double y = u[c] < g0 ? T + 6 * clip((u[c] - g0 + 9) / 9, 0, 1) : G; for (int k = S + (int) Math.rint(y); k < S + G + 4; k++) if (I.hard(c, k)) I.drop(c, k); }
        I.built(() -> { for (int c = 0; c < I.n2; c++) { double q = w[c] - gw; if (Math.abs(q) > 1.9 || u[c] < g0 - 9 || u[c] > g1 + 1) continue; int y = (int) Math.rint(u[c] < g0 ? T + 6 * clip((u[c] - g0 + 9) / 9, 0, 1) : G) - 1; I.lay(c, S + y, "polished_blackstone_bricks", BRICK_BLACK); if (u[c] < g0) for (int k = S + y - 1; k >= S + T - 1 && !I.hard(c, k); k--) I.lay(c, k, "polished_blackstone_bricks", BRICK_BLACK); else if (I.free(c, S + y - 1)) I.lay(c, S + y - 1, "blackstone", BLACKSTONE); if (q < -.95 && u[c] > g0) { I.lay(c, S + y + 1, mod((int) u[c], 5) == 0 ? "polished_blackstone_wall" : "polished_blackstone_brick_wall", BRICK_BLACK); if (mod((int) u[c], 10) == 0) I.lay(c, S + y + 2, "lantern[hanging=false]", LANTERN); } }
            for (double[] k : cor) for (double e = -2; e < 5; e += .5) { int c = I.cell(k[0] - sa * s * e, k[1] + ca * s * e); int d = e < -.9 ? 3 : e < .6 ? 4 : e < 1.6 ? 5 : 6; for (int y = G - 3; y >= G - d; y--) if (I.free(c, S + y)) I.lay(c, S + y, y == G - d ? "polished_blackstone" : "blackstone", BLACKSTONE); } });
        I.walls();
        // ---- the cave over the chamber: a ladder down from the gantry, a crawl out to the terrace
        double uc = r.uniform(-8, 4); double[] q0 = at(C, ca, sa, s, uc, cliff + 5); double[] q = {Math.floor(q0[0]) + .5, Math.floor(q0[1]) + .5}, cv = at(C, ca, sa, s, uc + 3, cliff + 7); int[][] V = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}; int d = 0; double best = -9; for (int i = 0; i < 4; i++) { double k = V[i][0] * -sa * s + V[i][1] * ca * s; if (k > best) { best = k; d = i; } }
        I.sdf((x, y, z) -> Math.sqrt(Math.pow((x - cv[0]) / 7, 2) + Math.pow((z - cv[1]) / 7, 2) + Math.pow((y - T) / 4.6, 2)) - 1 + .12 * fbm(x / 4, z / 4, seed + 41, 2), null, cv[0] - 8, cv[0] + 8, T, T + 5, cv[1] - 8, cv[1] + 8); I.treads(2, SMOOTH, 3, new double[][]{at(C, ca, sa, s, uc + 6, gw - 3, T), at(C, ca, sa, s, uc + 5, cliff + 5, T)}, new double[][]{{cv[0], cv[1], T}, {q[0], q[1], T}}); I.treads(2.2, BRICK_BLACK, 3, new double[][]{at(C, ca, sa, s, uc, gw, G), {q[0], q[1], G}});
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = T; y < G + 3; y++) I.drop(I.cell(q[0] + x, q[1] + z), S + y);
        int dx = -V[d][0], dz = -V[d][1], cp = I.cell(q[0] + 2 * dx, q[1] + 2 * dz), cl = I.cell(q[0] + dx, q[1] + dz); String fc = dx > 0 ? "west" : dx < 0 ? "east" : dz > 0 ? "north" : "south";
        I.built(() -> { for (int y = T; y < G; y++) { for (int e = -1; e <= 1; e++) { int c = cp + e * (dx != 0 ? I.nx : 1); if (e == 0 || y >= T + 3) if (!I.hard(c, S + y)) I.set(c, S + y, BLACKSTONE); } I.lay(cl, S + y, "ladder[facing=" + fc + ",waterlogged=false]", VINE); } for (int y = T + 1; y < G + 2; y += 3) for (int e = -1; e <= 1; e += 2) { int c = cp + e * (dx != 0 ? I.nx : 1); int b = c + dx + dz * I.nx; if (I.hard(c, S + y) && I.hard(b, S + y)) { I.lay(c, S + y, "waxed_copper_grate", COPPER); I.set(b, S + y, SEA_LANTERN); } } });
        I.loot(cv[0] - sa * s * 3, T, cv[1] + ca * s * 3, "secret");
        // ---- life
        boolean[] no = I.grow(I.mask((x, z, c) -> tr[c] || Math.abs(u[c]) < half + 6 && w[c] > -wide - 4 && w[c] < cliff + 2), 2); I.plant(p.t, p.dens, Trees.of((x, z, c) -> !no[c] && mq[c] > 13 ? sm(-.3, .3, fbm(x / 20, z / 20, seed + 32, 2)) : 0).gap(5, 3)); I.plant("bush", .02, Trees.of((x, z, c) -> !no[c] && mq[c] > 13 ? 1 : 0).gap(3, 3).size(.6, 1)); I.talus(.02, new Mat[]{BASALT, BLACKSTONE, TUFF}, (x, z, c) -> !no[c] && gut[c] > 6 ? 1 : 0); I.vines(.03, 2, 7, 0, (x, z, c) -> gut[c] < 5 ? 1 : .2);
        I.sweep(400); I.arrive(I.beach(bi[0], bi[1]), 6); I.join(BRICK_BLACK, walk[0]); I.cache("main", at(C, ca, sa, s, 4, cliff + 13), 50, BRICK_BLACK, BLACKSTONE); I.cache("side", at(C, ca, sa, s, -half - 4, -wide - 4), 30, BRICK_BLACK, GRAVEL); I.cache("side", off(M, a, 22), 40, ANDESITE, GRAVEL);
        double[] ge = at(C, ca, sa, s, g1 - 3, gw, G), mouth = at(C, ca, sa, s, half + 6, 0); I.route("to the flat", M, 13); I.route("up to the vents", up[up.length - 1][0], T, up[up.length - 1][1], 5); I.route("along the gantry", ge[0], G, ge[1], 3); I.secret(cv[0], T, cv[1]); I.route("cave over the chamber", cv[0], T, cv[1], 2.5); I.mustSail("through the throat", mouth[0], mouth[1], 7); I.mustSail("into the chamber", C[0], C[1], 9);
        for (int i = 0; i < vents.size(); i += 2) I.hook("mist", vents.get(i)[0], T + 3, vents.get(i)[1], 3); I.keep(C, half + 9, -10, G + 12); I.keep(cv, 9, T - 2, G + 4); I.sweep(80); I.fences(); I.plot(M); I.plots(2);
        double[] ra = at(C, ca, sa, s, half + 66, 6); I.raft(ra[0], ra[1]); I.cam(a - s * .35, 0, 28, "day", 1.2, 14); I.label(bi, "Landing: the spit"); I.label(M, "Flat"); I.label(C[0], C[1], "Row of vents", T + 2); I.label(ge[0], ge[1], "Gantry", G); I.label(mouth[0], mouth[1], "The throat", 1); I.label(cv[0], cv[1], "Secret: cave over the chamber", T);
        double[] v0 = at(C, ca, sa, s, -half - 3, 1), v1 = at(C, ca, sa, s, half + 34, 2), v2 = at(C, ca, sa, s, g0 + 1, gw), v3 = at(C, ca, sa, s, 6, 0), v4 = at(C, ca, sa, s, -half + 5, 0); I.shot("vents", v0, T + 3, v3, T + 1); I.shot("throat", v1, 4, C, 8); I.shot("gantry", v2, G + 2, ge, G); I.shot("chamber", v3, 2, v4, 8); I.shot("cave", at(C, ca, sa, s, uc + 7, cliff + 9), T + 1, q, T + 2); I.shot("from the terrace", at(C, ca, sa, s, 2, -wide), T + 2, at(C, ca, sa, s, 0, cliff), G); return I;
    }
    private static double[][] xz(double[][] p) { double[][] q = new double[p.length][]; for (int i = 0; i < p.length; i++) q[i] = new double[]{p[i][0], p[i][1]}; return q; }
}
