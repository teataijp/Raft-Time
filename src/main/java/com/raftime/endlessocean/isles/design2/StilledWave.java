package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.DELTA;

/**
 * 123 Stilled Wave. A breaker of basalt and obsidian stands frozen over an inlet that ships can sail into. Pale bands sweep over it and end in a ragged lip of mineral foam; one end has
 * collapsed into a bank of rubble. A path leads round that end and up the long back to the crest, and a cleft behind the upper shelf opens into a pocket of embers.
 */
public final class StilledWave implements Blueprint {
    private static final String PLAN = "25.2634426273 28.4273 35.7486 24.7667 22.27 x2.4755";
    private static final int S = HellKit.SEA;
    private static final class Kit extends HellKit { Kit(long seed) { super(280, seed); } }
    /** The form: u runs from the inlet toward the back, z along the crest. Round the axis of the barrel (at(z), Y) the rock is hollow out to in(); it stands up to the angle tip(z). */
    private record Wave(int s, double bend, double off, int end, double H, double curl, double[] ph) {
        static final double Y = 21;
        double at(double z) { return -33 + bend * Math.pow((z - off) / 80, 2) + 1.6 * Math.sin(z / 19 + ph[0]); }
        /** 1 in the middle of the wave, 0 at both ends; the broken end falls off sooner. */
        double size(double z) { double a = z * end; return sm(-88, -40, a) * sm(74, 34, a); }
        double in(double z) { return 13 + 11 * size(z) + .8 * Math.sin(z / 11 + ph[1]); }
        double tip(double z) { double a = z * end; return (curl + .1 * Math.sin(z / 8 + ph[2]) + .06 * Math.sin(z / 3.1)) * sm(-86, -46, a) * (1 - .62 * sm(20, 36, a)) + .5; }
        /** Height of the back and of the outside of the curl. */
        double top(double u, double z) { double v = u - at(z), k = size(z), R = in(z), f = sm(.02, .3, k), crest = 4 + (Y + R + (5 + 10 * k) + (H - 58) * k - 4) * f; if (k < .03) return -99; if (v < 0 && f < 1) return v < -8 ? -99 : crest + v * 1.4; if (v < 0) { double o = crest - Y; return Y + Math.sqrt(Math.max(0, o * o - v * v * Math.pow(o / (R + 6 + 3 * k), 2))); } double L = 40 + 48 * k, t = v / L; return t > 1 ? -99 : 4 + (crest - 4) * (1 - .35 * t - .65 * sm(0, 1, t)); }
        double r(double u, double y, double z) { return hypot(u - at(z), y - Y); } double ang(double u, double y, double z) { return Math.atan2(y - Y, u - at(z)); }
        /** The curl is as thick as the crest where it leaves it and thins out to three blocks at the lip. */
        double thick(double a, double z) { double o = top(at(z), z) - Y - in(z); return 2.6 + (o - 2.6) * sm(tip(z), 1.35, a); }
        /** True where the breaker is hollow or open: the barrel, and all that lies past the lip. */
        boolean open(double u, double y, double z) { double v = u - at(z); if (v > in(z) + 2) return false; if (y < 11 && Math.abs(v + 3) < 11 && z < 84 && z > -58) return true; /* room for a hull and its mast */ if (size(z) < .3) return y > 4 && v < -9; double r = r(u, y, z), a = ang(u, y, z), R = in(z); if (a > -Math.PI / 2 && a < .5) R -= 2.2 * Math.floor(2.4 * (.5 - a)) ; if (y < Y && v < 0) return true; if (v < 0 && r > R + thick(a, z)) return true; return r < R || a > tip(z) && v < R || a < -Math.PI / 2; }
    }

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; I.plan(PLAN, 230, "55"); int s = r.random() < .5 ? -1 : 1, end = r.random() < .5 ? -1 : 1; Wave W = new Wave(s, r.uniform(-9, 14), r.uniform(-20, 20), end, r.uniform(58, 66), r.uniform(2.65, 2.95), r.uniform(0, TAU, 3)); boolean basalt = r.random() < .6; Mat core = basalt ? BASALT : BLACKSTONE, skin = OBSIDIAN; I.pal = (basalt ? "basalt" : "blackstone") + (end > 0 ? ", broken at the mouth" : ", broken at the back");
        double[] n1 = I.noise(24, seed + 21, 3); double[] site = {s * 76, -16}; int nr = r.integers(4, 6); double pr = r.uniform(0, 1);
        double[] h = I.field((x, z, c) -> {
            double u = x * s, q = I.coast[c], j = I.hex.rd()[c], v = q > 0 ? 2.5 + 3 * sm(0, 1, q) + 2 * j * j : -2 - 13 * sm(0, -.5, q); double foot = 1 - hypot((u - 30) / 62, (z + 2) / 84) + .13 * n1[c]; if (foot > 0) v = Math.max(v, 3.4 + 3 * sm(0, .4, foot) + 1.3 * j);
            double t = W.top(u, z); if (t > v && u > W.at(z) - W.in(z) - 14) { double rib = Math.pow(.5 + .5 * Math.cos((z / 34 * nr / 4 + pr) * TAU), 6) * sm(6, 30, u - W.at(z)) * 5 * W.size(z); v = Math.max(v, t + rib + (u - W.at(z) > 20 ? Math.rint(2 * n1[c]) : 0)); } return v; });
        // the inlet: deep from the open lava to its head, black shelves on the far side
        double head = -62; I.edit(h, (v, x, z, c) -> { double u = x * s, a = W.at(z), d = Math.abs(u - a + 3) - (15 + 3 * n1[c]) + 14 * sm(head + 14, head - 4, z); if (v > 9 && u > a - W.in(z) - 12) return v; if (u < a && d >= 0 && z < 84) { double e = d + 3 * n1[c]; v = Math.max(Math.min(v, 6), e < 16 ? 3.2 - Math.floor(Math.abs(e - 7) / 4) * 1.4 - Math.max(0, -3.5 - v + 3 * n1[c]) * 1.3 : v); /* sinks where the coast ends */ return e < 2.5 ? Math.min(v, .5 - (2.5 - e) * 4) : v; } return d < 0 && v < 8 ? Math.min(v, -12) : v; });
        I.flat(h, site[0], site[1], 19, 7, 8); for (int c = 0; c < I.n2; c++) if (Math.abs(I.X[c]) < 12 && I.Z[c] > 62 && I.Z[c] < 76 && h[c] < 8) h[c] = Math.max(h[c], 3);
        // quay, along the foot of the back to the broken end, then in long bends up to the crest
        double ze = end * 62, zc = end * 4; double a0 = W.at(ze), aC = W.at(zc); double[][] pts = {{s * 2, 70}, {s * (50), end > 0 ? 58 : 40}, {s * 58, end * 44}, {s * (a0 + 40), end * 47}, {s * (a0 + 24), end * 40}, {s * (W.at(end * 20) + 34), end * 14}, {s * (W.at(-end * 14) + 50), -end * 16}, {s * (W.at(-end * 28) + 38), -end * 26}, {s * (W.at(-end * 8) + 26), -end * 6}, {s * (W.at(end * 18) + 15), end * 18}, {s * (W.at(end * 26) + 3), end * 26}, {s * (aC - 1), zc}, {s * (W.at(-end * 16) - 1), -end * 16}};
        double[] f0 = I.soft(h, 2); double yt = Math.min(83, I.samp(f0, pts[12][0], pts[12][1])); double[][] way = I.climb(h, pts, 3, yt, .62); double[] keepTop = h.clone(); I.road1(h, way, 4, 3.4); for (int c = 0; c < I.n2; c++) if (I.X[c] * s < W.at(I.Z[c]) - 4) h[c] = Math.min(h[c], keepTop[c]);
        I.edit(h, (v, x, z, c) -> { double f = Math.abs(x) + 5 * fbm(x / 12, z / 12, seed + 10, 2); if (z > 86 && f < 46) v = Math.min(v, -13 + 15 * sm(20, 46, f)); return I.rim(v, x, z); });
        I.edit(h, (v, x, z, c) -> { double u = x * s, a = W.at(z), d = Math.max(Math.abs(z + 80 + 5 * n1[c]) - 5 - 3 * fbm(x / 9, z / 9, seed + 14, 2), Math.abs(u - a) - 36 + 9 * n1[c]); return v < 4 && d < 9 ? Math.max(v, 3.2 - Math.max(0, d) * (.8 + .5 * I.hex.rd()[c]) + 1.2 * n1[c]) : v; }); /* a bar of rock closes the inlet behind its head */ double[] low = h.clone(); boolean[] curl = new boolean[I.n2]; for (int c = 0; c < I.n2; c++) { double u = I.X[c] * s, z = I.Z[c], a = W.at(z); if (Math.abs(z) > 92 || u > a + W.in(z) + 3 || u < a - 70 || h[c] <= 7.5 || W.size(z) <= .02 || !W.open(u, 3.5, z)) continue; curl[c] = true; low[c] = Math.abs(u - a + 3) < 15 + 3 * n1[c] || u > a - 3 ? -12 : 2; } // what lies under the curl once it is hollowed out
        List<double[][]> up = I.join(low, new double[]{0, 68}, 250, 1.8, (x, z, c) -> low[c] < 1 && z > -68 && Math.abs(x * s - W.at(Math.min(z, 84)) + 3) < 19); for (int c = 0; c < I.n2; c++) if (!curl[c]) h[c] = low[c]; // nothing over the way in
        I.ground(h, core); for (int c = 0; c < I.n2; c++) { double u = I.X[c] * s, z = I.Z[c]; if (Math.abs(z) > 92 || u > W.at(z) + W.in(z) + 3 || u < W.at(z) - 70) continue; int sill = Math.abs(u - W.at(z) + 3) < 15 + 3 * n1[c] || u > W.at(z) - 3 ? -14 : 2; for (int y = sill; y < 86 && y < h[c] + 2; y++) if (h[c] > 7.5 && W.size(z) > .02 && W.open(u, y + .5, z)) I.set(c, y + S, y < -11 ? core : AIR); }
        I.clean(); skin(I, W, core, skin); I.keep(); double[] sl = I.relief(I.land, 2); for (int c = 0; c < I.n2; c++) { int y = I.land[c] - S; double u = I.X[c] * s; if (y < 1) { if (y > -3 && n1[c] > .2) I.set(c, I.land[c], MAGMA); continue; } if (y < 12 && sl[c] < 3 && u > W.at(I.Z[c]) + 20) I.set(c, I.land[c], n1[c] > .25 ? GRAVEL : n1[c] < -.35 ? SOUL_SAND : BLACKSTONE); else if (u < W.at(I.Z[c]) - 12 && y < 7) I.set(c, I.land[c], hash(c, 3, seed) < .18 ? BLACKSTONE : OBSIDIAN); }
        I.sea(); debris(I, r, W, core, end, way); I.trail(way, 3.4, BLACKSTONE, core, 2); for (double[][] w : up) I.trail(w, 3.4, BLACKSTONE, core, 2); pocket(I, W, way, end);
        I.quay(72, 86, 13, OBSIDIAN, BLACKSTONE); I.stairs(0, 72, 2, -1, 1, 6, HellKit.BB, BRICK_BLACK, BLACKSTONE, BASALT); I.pave(-6, 64, 5, 70, 3, BRICK_BLACK, BLACKSTONE, BLACKSTONE, 7);
        for (int i = 12; i < way.length - 5; i += Math.max(8, way.length / 9)) { double dx = way[i + 1][0] - way[i][0], dz = way[i + 1][1] - way[i][1], l = Math.max(.01, hypot(dx, dz)); I.post(way[i][0] - dz / l * 3.2, way[i][1] + dx / l * 3.2, CALCITE); }
        double[] tp = way[way.length - 1]; int ty = I.floor(I.cell(tp[0], tp[1])) - S + 1; I.chest(tp[0], ty, tp[1], "main"); I.site(site[0], site[1], 18); I.mood(0, 0, DELTA); I.label(0, 80, "Quay", 3); I.label(site, "Building shelf"); I.label(tp, "Crest", ty); I.label(s * W.at(0), 0, "Under the curl", 1); I.label(s * W.at(end * 50), end * 50, "Broken end");
        I.mustWalk("quay to the crest", 0, 81.5, tp[0], ty, tp[1], 4); I.mustSail("under the curl", s * (W.at(0) - 3), 0, 6); I.mustSail("to the head of the inlet", s * (W.at(-40) - 3), -40, 6); I.close(r.integers(0, 4)); return I;
    }

    /** Obsidian two deep on everything that is wave and not path; pale streaks that sweep over it on a slant; at the lip they run together into foam. */
    private static void skin(Kit I, Wave W, Mat core, Mat skin) {
        for (int c = 0; c < I.n2; c++) { double u = I.X[c] * W.s, z = I.Z[c], v = u - W.at(z); if (Math.abs(z) > 90 || v < -46 || v > 90) continue; int top = I.floor(c) - S; if (top < 8) continue;
            for (int y = -6; y <= top; y++) { int m = I.get(c, y + S); if (m != core.id) continue; double r = W.r(u, y + .5, z), a = W.ang(u, y + .5, z), R = W.in(z), depth = v < R + 1 ? r - R : 99, out = top - y; boolean lip = v < 2 && W.tip(z) > 1.9 && a > W.tip(z) - .2 - .13 * Math.abs(Math.sin(z / 2.7 + W.ph[1])); double streak = mod((z + a * 13 + 2 * Math.sin(z / 9)) / 12.5, 1);
                boolean hollow = W.size(z) >= .3, inner = hollow && depth < 1.8, outer = out < 2 || hollow && v < 0 && r > R + W.thick(a, z) - 1.9; if (lip) { I.set(c, y + S, hash(c, y, I.seed) < .35 ? BONE : hash(c, y, 7) < .3 ? TERRACOTTA_WHITE : CALCITE); continue; } if (inner || outer && v < 14) I.set(c, y + S, inner && streak < .03 && Math.floorMod((int) Math.floor(a * 6), 3) == 0 ? SHROOMLIGHT : streak < .085 ? CALCITE : streak > .5 && streak < .54 ? TUFF : skin); else if (outer) { double e = mod((z + v * .35 + 3 * Math.sin(v / 13)) / 15, 1); I.set(c, y + S, e < .07 ? CALCITE : e < .5 ? skin : core); }
                else { double band = mod((r - R) / 7 + .1 * Math.sin(a * 3), 1); if (band < .15) I.set(c, y + S, TUFF); } } }
    }
    /** What broke off lies where it fell: a bank of slabs under the open end, coarse at the foot, pale pieces of the lip among them. */
    private static void debris(Kit I, Rng r, Wave W, Mat core, int end, double[][] way) {
        for (int i = 0; i < 46; i++) { double z = end * r.uniform(36, 66), u = W.at(z) + r.uniform(-34, 14); double x = u * W.s; int y = I.at(x, z); if (dist(x, z, way) < 5 || Math.abs(u - W.at(z) + 3) < 13 && true || y < -4) continue; double q = r.uniform(1.3, 4.2), an = r.uniform(0, TAU), t = r.uniform(-.5, .5), ca = Math.cos(an), sa = Math.sin(an); boolean pale = i % 4 == 0; int Y = Math.max(y, 0); I.sdf((X, b, Z) -> { double e = (X - x) * ca + (Z - z) * sa, w = -(X - x) * sa + (Z - z) * ca, d = b - Y - q * .3 - e * t; return Math.max(Math.max(Math.abs(e) - q, Math.abs(w) - q * .7), Math.abs(d) - q * .55); }, pale ? CALCITE : i % 3 == 0 ? OBSIDIAN : core, x - 7, x + 7, Y - 5, Y + 6, z - 7, z + 7, false); }
    }
    /** A cleft in the back beside the path goes down eight steps to a round pocket with embers in its floor. */
    private static void pocket(Kit I, Wave W, double[][] way, int end) {
        int k = 0; double want = W.at(-end * 14) + 50, best = 1e9; for (int i = way.length / 3; i < way.length * 4 / 5; i++) { double d = hypot(way[i][0] * W.s - want, way[i][1] + end * 16); if (d < best) { best = d; k = i; } } double[] p = way[k]; double z1 = p[1] - end * 13, u1 = Math.max(W.at(z1) + W.in(z1) + 14, p[0] * W.s - 7), x1 = u1 * W.s; int y0 = (int) Math.rint(p[2]), y1 = Math.max(4, y0 - 8); double mx = (p[0] + x1) / 2, mz = (p[1] + z1) / 2;
        I.built(() -> { I.sdf((x, y, z) -> Math.max(Math.sqrt((x - x1) * (x - x1) + (z - z1) * (z - z1) + (y - y1 - 3) * (y - y1 - 3) * 1.4) - 7.6, y1 - 1 - y), BLACKSTONE, x1 - 8, x1 + 8, y1 - 1, y1 + 10, z1 - 8, z1 + 8, false); I.sdf((x, y, z) -> Math.max(Math.sqrt((x - x1) * (x - x1) + (z - z1) * (z - z1) + (y - y1 - 2.5) * (y - y1 - 2.5) * 1.5) - 5.8, y1 + 1 - y), null, x1 - 7, x1 + 7, y1 + 1, y1 + 8, z1 - 7, z1 + 7); I.tube(new double[][]{{p[0], y0 + 2.6, p[1]}, {mx, (y0 + y1) / 2. + 3, mz}, {x1, y1 + 3, z1}}, new double[]{2.1}, null); I.trail(new double[][]{{p[0], p[1], y0}, {mx, mz, (y0 + y1) / 2.}, {x1, z1, y1}}, 3, BLACKSTONE, BLACKSTONE, 2);
            for (int c = 0; c < I.n2; c++) if (hypot(I.X[c] - x1, I.Z[c] - z1) < 5.8) I.set(c, y1 + S, hypot(I.X[c] - x1, I.Z[c] - z1) > 4.6 || Math.abs(fbm(I.X[c] / 4, I.Z[c] / 4, I.seed + 88, 2)) < .15 ? MAGMA : BLACKSTONE); });
        I.chest(x1, y1 + 1, z1 - end * 4, "secret"); I.secret(x1, y1 + 1, z1); I.label(x1, z1, "Pocket of embers", y1 + 2); I.mustWalk("through the cleft to the embers", 0, 81.5, x1, y1 + 1, z1, 3);
    }
}
