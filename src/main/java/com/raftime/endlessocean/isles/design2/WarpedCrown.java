package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 119 Warped Crown. Tilted slabs stand in a common ring of rock round a still basin of turquoise stone and light; one tooth of the ring is missing, and through that gap one sails in. A shining
 * vein runs in a groove down the highest slab into the basin; across from it a cave opens in the back of the lowest.
 */
public final class WarpedCrown implements Blueprint {
    private static final String PLAN = "43.4455 26.2532 29.5263 27.7466 23.36 15.77 x1.4846";
    /** Wart in a floor is a block one stands on; as the material of fungus caps it would count as leaves. */ private static final String WART = "minecraft:warped_wart_block"; private static final int POOL = 4, S = HellKit.SEA; private static final double RING = 58;
    private static final class Kit extends HellKit { Kit(long seed) { super(300, seed); } }
    /** One slab: bearing (0 = north), height, half width, half thickness, lean outward and roll to one side. */
    private record Slab(double a, double H, double w, double d, double lean, double roll) {
        double[] at(double u, double v) { return new double[]{Math.sin(a) * u + Math.cos(a) * v, -Math.cos(a) * u + Math.sin(a) * v}; }
        double u(double x, double z) { return x * Math.sin(a) - z * Math.cos(a); }
        double v(double x, double z) { return x * Math.cos(a) + z * Math.sin(a); }
        /** Distance outside the slab, sheared so that it leans; its head is cut slanting. */
        double out(double x, double y, double z) { double u = u(x, z) - RING - lean * y, v = v(x, z) - roll * y, t = clip(y / H, 0, 1), top = H - v * (roll > 0 ? .45 : -.45) - Math.abs(v) * .12; return Math.max(Math.max(Math.abs(v) - w * (1 - .3 * t), Math.abs(u) - d * (1 - .35 * t) + .1 * Math.abs(v)), y - top); }
    }

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; I.plan(PLAN, 250, "46"); HellKit.Wood W = HellKit.BLUE; boolean basalt = r.random() < .5; Mat slab = basalt ? BASALT : BLACKSTONE, vein = basalt ? BLACKSTONE : DEEPSLATE; I.pal = basalt ? "basalt slabs" : "blackstone slabs"; int s = r.random() < .5 ? -1 : 1;
        // the gap lies toward the quay, a little to one side; from there the slabs go round, highest at one bearing and lowest across from it
        double gap = Math.PI + s * r.uniform(.1, .45); int n = r.integers(7, 9), peak = r.integers(2, n - 2), lowest = r.random() < .5 ? 0 : n - 1; List<Slab> l = new ArrayList<>(); double open = r.uniform(.95, 1.15);
        for (int i = 0; i < n; i++) { double a = gap + open / 2 + (TAU - open) * (i + .5) / n + r.uniform(-.05, .05), q = Math.abs(i - peak) / (double) n, H = i == peak ? r.uniform(70, 77) : i == lowest ? r.uniform(20, 25) : Math.max(27, 66 - 62 * q + r.uniform(-9, 9)); l.add(new Slab(a, H, r.uniform(15.5, 19) * (i == peak ? 1.05 : 1), r.uniform(6.5, 8.5), r.uniform(.05, .3) + (i == lowest ? .2 : 0), r.uniform(-.22, .22))); }
        Slab top = l.get(peak), low = l.get(lowest); double gx = Math.sin(gap), gz = -Math.cos(gap); double[] st = {-s * 82, 40};
        double[] h = I.field((x, z, c) -> {
            double X = I.hex.x()[c], Z = I.hex.z()[c], R = hypot(x, z) + 5 * fbm(x / 24, z / 24, seed + 5, 3), q = I.coast[c], j = I.hex.rd()[c]; double v = q > 0 ? 1.6 + 5 * sm(0, 1.3, q) + 3 * j * j + 9 * sm(.1, .55, fbm(X / 23, Z / 23, seed + 4, 3)) * sm(.3, 1.2, q) : -2 - 13 * sm(0, -.5, q);
            // the ring all slabs stand in: its shoulders slope to the lava outside and step down to the shore of the basin inside
            double e = Math.abs(R - RING); if (e < 34) v = Math.max(v, R > RING ? 15 - Math.max(0, e - 7) * .85 - 3 * j : Math.max(POOL + 1, 15 - Math.max(0, e - 6) * .8 - 2 * j)); if (R < RING - 8) v = Math.max(v, POOL + 1 + .8 * fbm(x / 9, z / 9, seed + 6, 2));
            double b = hypot(x * 1.05, z) + 4 * fbm(x / 15, z / 15, seed + 7, 2); if (b < 31) v = POOL + 1 - Math.floor(Math.min(3, (31 - b) / 3));
            // the missing tooth: a channel from the open lava to a small harbour inside the ring
            double u = x * gx + z * gz, w = Math.abs(x * gz - z * gx) + 4 * fbm(x / 14, z / 14, seed + 8, 3); if (u > 36) { double k = w - 13 - 7 * sm(66, 100, u); if (k < 12) v = Math.min(v, k < 0 ? -12 : -12 + k * 1.6 + 4 * sm(8, 12, k) * 3); }
            double t = hypot(X - st[0], Z - st[1]) + 4 * fbm(X / 14, Z / 14, seed + 9, 2); if (t < 36) v = Math.max(v, t < 21 ? 7 : 7 - (t - 21) * .8); if (z > 98 && Math.abs(x) < 50) { double f = Math.abs(x) + 5 * fbm(x / 12, z / 12, seed + 10, 2); if (f < 44) v = Math.min(v, -12 + 14 * sm(20, 44, f)); } return I.rim(v, x, z); });
        // way: quay, along the ring to the inside, round the basin to the foot of the lowest slab, up its back, and to the cave across from the vein
        double qa = Math.PI, dir = Math.sin(gap - Math.PI) > 0 ? -1 : 1; double side = gap + (lowest == 0 ? 1 : -1) * (open / 2 + .02); int turn = lowest == 0 ? 1 : -1; List<double[]> w = new ArrayList<>(); w.add(new double[]{0, 90, 2}); double a0 = Math.PI, a1 = gap - Math.signum(gap - Math.PI) * open * .5 - Math.signum(gap - Math.PI) * .12;
        double at = a1; w.add(new double[]{Math.sin(at) * 80, -Math.cos(at) * 80, 5}); w.add(new double[]{Math.sin(at) * 62, -Math.cos(at) * 62, 11}); w.add(new double[]{Math.sin(at) * 44, -Math.cos(at) * 44, 6}); double[][] in = w.toArray(double[][]::new);
        Slab opp = l.get(Math.floorMod(peak + n / 2, n)); if (opp == low || opp == top) opp = l.get(lowest == 0 ? n - 1 : 0) == low ? l.get(1) : l.get(lowest == 0 ? n - 1 : 0); Slab cave = opp;
        // the shore walk goes the long way about the basin, never over the channel
        double b0 = norm(at - gap), span = TAU - b0; List<double[]> sh = new ArrayList<>(); int m = 26; double lim = TAU - open / 2 - .1; for (int i = 0; i <= m; i++) { double q = b0 > Math.PI ? b0 - (b0 - open / 2 - .1) * i / m : b0 + (lim - b0) * i / m; sh.add(new double[]{Math.sin(gap + q) * 39, -Math.cos(gap + q) * 39, 6}); } double[][] shore = sh.toArray(double[][]::new);
        I.road(h, in, 6, 5); I.road(h, shore, 5, 3); I.ground(h, NETHERRACK); double[] gr = I.noise(15, seed + 12, 3); I.bands(NETHERRACK, 2, com.raftime.endlessocean.isles.design.NetherKit.b(NETHERRACK, 6), com.raftime.endlessocean.isles.design.NetherKit.b(slab, 4), com.raftime.endlessocean.isles.design.NetherKit.b(NETHERRACK, 3), com.raftime.endlessocean.isles.design.NetherKit.b(vein, 2)); I.keep(); double[] sl = I.relief(I.land, 2);
        for (int c = 0; c < I.n2; c++) { int y = I.land[c] - S; double R = hypot(I.X[c], I.Z[c]); if (R < 31) continue; if (y >= 2 && sl[c] < 3 && gr[c] > -.4) I.set(c, I.land[c], W.top()); else if (y >= -1 && y < 2 && gr[c] > .3) I.set(c, I.land[c], MAGMA); }
        slabs(I, l, slab, vein, top); I.sea(); basin(I, top, slab); cave(I, cave, slab); climb(I, low, shore);
        I.quay(88, 102, 13, BLACKSTONE, BRICK_BLACK); I.built(() -> { for (double[][] p : new double[][][]{in, shore}) { double[][] q = spline(p, 6); for (int c = 0; c < I.n2; c++) { double d = dist(I.X[c], I.Z[c], q); if (d < 1.8 && I.land[c] - S < 14 && I.get(c, I.land[c] + 1) == 0) I.set(c, I.land[c], hash(c, 1, seed) < .25 ? BLACKSTONE : BRICK_BLACK); } } }); for (int i = 4; i < shore.length - 2; i += 7) { double q = 1.12; I.post(shore[i][0] * q, shore[i][1] * q, slab); }
        // warped forest on the shoulders; three tall ones frame the gap and the shelf
        Volume.Test free = (x, z, c) -> hypot(x, z) > 42 && dist(x, z, in) > 5 && dist(x, z, shore) > 5 && hypot(x - st[0], z - st[1]) > 22 && l.stream().allMatch(q -> q.out(x, 6, z) > 3); double[][] big = {{gap - open * .62, 74, 33, 15}, {gap + open * .66, 76, 26, 12}, {gap + Math.PI * .8, 80, 24, 12}, {gap - Math.PI * .7, 82, 28, 13}}; for (double[] g : big) { double x = Math.sin(g[0]) * g[1], z = -Math.cos(g[0]) * g[1]; if (I.at(x, z) > 3 && dist(x, z, in) > 9 && hypot(x - st[0], z - st[1]) > 16 && l.stream().allMatch(q -> q.out(x, 8, z) > 3)) I.giant(W, x, z, g[2] * r.uniform(.9, 1.1), g[3], x * .05, z * .05, 5, 0); }
        I.forest("warped", .02, Opt.o().where((x, z, c) -> free.at(x, z, c) ? sm(-.2, .4, gr[c]) : 0).lo(4).on(W.top()).size(.7, 1.2)); I.undergrowth(W, .3, (x, z, c) -> free.at(x, z, c) && fbm(x / 6, z / 6, seed + 13, 2) > .4);
        double[] e = low.at(RING, 0); I.site(st[0], st[1], 18); I.mood(0, 0, com.raftime.endlessocean.isles.design.NetherKit.BLUE); I.label(0, 96, "Quay", 3); I.label(0, 0, "Mineral basin", POOL); I.label(top.at(RING, 0), "Highest slab", 60); I.label(e, "Lowest slab"); I.label(cave.at(RING - 4, 0), "Cave across the pool", 9); I.label(st, "Building shelf");
        I.mustWalk("quay to the basin", 0, 97.5, shore[6][0], 6, shore[6][1], 5); double[] cv = cave.at(RING, 0); I.mustWalk("to the cave", 0, 97.5, cv[0], 7, cv[1], 4); I.mustSail("through the missing tooth", gx * 52, gz * 52, 7); I.close(r.integers(0, 4)); return I;
    }
    private static double norm(double a) { return Grid.mod(a, TAU); }

    private static void slabs(Kit I, List<Slab> l, Mat m, Mat line, Slab top) {
        for (Slab q : l) { boolean lit = q == top; int hi = (int) Math.min(85, q.H + 6); double far = q.lean * q.H + q.d + 2, wide = q.w + Math.abs(q.roll) * q.H + 1;
            for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], u0 = q.u(x, z) - RING, v0 = q.v(x, z); if (u0 < -q.d - 2 || u0 > far || Math.abs(v0) > wide) continue;
                for (int y = -14; y <= hi; y++) { int y2 = Math.max(y, 0); double d = q.out(x, y2, z); if (d - Math.min(0, y) * .15 > 0) continue; double v = v0 - q.roll * y2, u = u0 - q.lean * y2, face = -q.d * (1 - .35 * clip(y / q.H, 0, 1)) + .1 * Math.abs(v); if (lit && y > 5 && Math.abs(v - 1.6 * Math.sin(y / 11.)) < 2.1 && u < face + 1.6) continue; // the groove of the vein
                    I.set(c, y + S, y > 3 && d > -1.4 && Math.floorMod((int) Math.floor(u + 40), 5) == 0 ? line : m); } } }
        // the vein in its groove, from the head of the highest slab down to the basin
        double[] f = top.at(RING, 0); double R = top.w + top.H * .35 + 12; for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c]; if (hypot(x - f[0], z - f[1]) > R + 10) continue; for (int y = 6; y < top.H + 4 && y < 85; y++) { double t = clip(y / top.H, 0, 1), v = top.v(x, z) - top.roll * y, u = top.u(x, z) - RING - top.lean * y, face = -top.d * (1 - .35 * t) + .1 * Math.abs(v); double w = Math.abs(v - 1.6 * Math.sin(y / 11.)); if (w < 1.6 && u >= face + 1.6 && u < face + 2.8 && Mat.kind(I.get(c, y + S)) == 1) { boolean core = w < .8; int C = c, Y = y; if (core && (y % 3 != 0)) I.block(c, y + S, "minecraft:sea_lantern", SEA_LANTERN); else I.block(c, y + S, core ? "minecraft:cyan_stained_glass" : "minecraft:warped_wart_block", core ? GLASS_BLUE : WARPED_CAP); } } }
    }
    /** Water there is none: the spring is stone. Bands of turquoise round a floor of cyan glass with light under it, and the vein running in from the slab. */
    private static void basin(Kit I, Slab top, Mat slab) {
        double[] f = top.at(RING - top.d, 0); double L = hypot(f[0], f[1]); I.built(() -> { for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], b = hypot(x * 1.05, z) + 4 * fbm(x / 15, z / 15, I.seed + 7, 2); double u = (x * f[0] + z * f[1]) / L, w = Math.abs(x * f[1] - z * f[0]) / L, wave = Math.abs(w - 1.3 * Math.sin(u / 6) - .0); boolean run = u > 18 && u < L + 3 && wave < 2.4;
            if (b >= 31 && !run) continue; int y = b < 31 ? POOL + S - (int) Math.floor(Math.min(3, (31 - b) / 3)) : I.land[c]; for (int k = 1; k < 6; k++) if (I.tag[c * I.ny + y + k] != Volume.BUILT && b < 31) I.set(c, y + k, AIR); if (run && b >= 28) { if (wave < .9) I.block(c, y, "minecraft:sea_lantern", SEA_LANTERN); else if (wave < 1.7) I.block(c, y, WART, PRISMARINE); else I.set(c, y, PRISMARINE_DARK); continue; }
            if (b > 25 && b <= 28) I.block(c, y, WART, PRISMARINE); else if (b > 22) I.set(c, y, b > 28 ? PRISMARINE_DARK : PRISMARINE); else { double e = Math.sin(b * 1.1 + 2 * fbm(x / 6, z / 6, I.seed + 21, 2)); boolean lamp = e > .82; I.block(c, y, e > -.35 ? "minecraft:cyan_stained_glass" : WART, e > -.35 ? GLASS_BLUE : PRISMARINE); if (e > -.35) I.block(c, y - 1, lamp || hash(c, 2, I.seed) < .3 ? "minecraft:sea_lantern" : "minecraft:prismarine_bricks", lamp ? SEA_LANTERN : PRISMARINE_BRICK); } } });
        // one low step all round between the basin and its shore, so that whoever goes down also comes up again
        I.built(() -> { for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], b = hypot(x * 1.05, z) + 4 * fbm(x / 15, z / 15, I.seed + 7, 2); int t = I.floor(c) - S; if (b < 31 || b >= 34.5 || t < POOL - 1 || t > POOL + 4 || t == POOL + 1 && b < 33) continue; int y = b < 33 ? POOL + 1 : Math.min(t, POOL + 2); for (int k = y + 1; k <= t; k++) I.set(c, k + S, AIR); if (y != t) for (int k = Math.min(t, y); k <= y; k++) I.set(c, k + S, k == y ? PRISMARINE_DARK : NETHERRACK); } });
        for (int k = 0; k < 5; k++) { double a = k * 1.9 + I.seed % 7, q = 12 + 3 * (k % 3); int x = (int) (Math.cos(a) * q), z = (int) (Math.sin(a) * q); I.built(() -> { I.box(x, 0, z, x, POOL - 1, z, PRISMARINE); }); I.block(x + .5, POOL, z + .5, "minecraft:warped_fungus", FLOWERS); }
    }
    /** The cave: a cleft at the foot of the slab across from the vein, a warped store room behind it. */
    private static void cave(Kit I, Slab q, Mat m) {
        double[] o = q.at(RING, 0), a = q.at(41, 0), b = q.at(RING + 2, 0); I.built(() -> { I.sdf((x, y, z) -> Math.max(Math.sqrt((x - o[0]) * (x - o[0]) + (z - o[1]) * (z - o[1]) + (y - 9) * (y - 9) * 1.6) - 9.6, 4.6 - y), m, o[0] - 10, o[0] + 10, 5, 18, o[1] - 10, o[1] + 10); I.sdf((x, y, z) -> Math.max(Math.sqrt((x - o[0]) * (x - o[0]) + (z - o[1]) * (z - o[1]) + (y - 7.5) * (y - 7.5) * 1.6) - 7, 7 - y), null, o[0] - 8, o[0] + 8, 7, 14, o[1] - 8, o[1] + 8); I.tube(new double[][]{{a[0], 8.4, a[1]}, {o[0], 9, o[1]}}, new double[]{2.8, 2.6}, null); I.trail(new double[][]{{a[0], a[1], 6}, {q.at(48, 0)[0], q.at(48, 0)[1], 7}, {o[0], o[1], 7}}, 3.4, m, m, 3); });
        double[] c = q.at(RING + 4.5, .5); I.chestOn(c[0], 7, c[1], "secret"); I.secret(o[0], 7, o[1]); double[] g = q.at(RING + 3.5, -3.5), d = q.at(RING + 3.5, 4.5); for (double[] p : new double[][]{g, d}) { I.block(Math.floor(p[0]) + .5, 7, Math.floor(p[1]) + .5, "minecraft:warped_planks", WARPED_STEM); I.block(Math.floor(p[0]) + .5, 8, Math.floor(p[1]) + .5, "minecraft:sea_lantern", SEA_LANTERN); }
    }
    /** Steps cut up the inner face of the lowest slab to a seat on its head, from where the vein is seen mirrored in the glass. */
    private static void climb(Kit I, Slab q, double[][] shore) {
        double u0 = RING - q.d - 5, y1 = Math.floor(q.H * .82); List<double[]> p = new ArrayList<>(); double[] s = q.at(41, -q.w * .9); p.add(new double[]{s[0], s[1], 6}); int n = 14; for (int i = 0; i <= n; i++) { double t = i / (double) n, y = 7 + (y1 - 7) * t, v = q.w * (-.78 + 1.5 * t), u = RING + q.lean * y - q.d * (1 - .35 * y / q.H) - 1.6; double[] e = q.at(u, v + q.roll * y); p.add(new double[]{e[0], e[1], y}); }
        double[][] w = p.toArray(double[][]::new); I.built(() -> { I.ramp(xz(w), 6, y1, 3.6, BLACKSTONE, BRICK_BLACK, 12); }); double[] e = w[w.length - 1], f = q.at(RING + q.lean * y1, q.roll * y1); int y = (int) y1; I.built(() -> { I.cyl(f[0], y - 1, y, f[1], 4.2, BRICK_BLACK); I.cyl(f[0], y + 1, y + 9, f[1], 4.2, null); I.trail(new double[][]{{e[0], e[1], y}, {f[0], f[1], y + 1}}, 3.2, BLACKSTONE, BRICK_BLACK, 2); }); I.chest(f[0], y + 1, f[1], "main"); I.lantern(f[0] + 2, y + 1, f[1]); I.mustWalk("up the lowest slab", 0, 97.5, f[0], y + 1, f[1], 4);
    }
    private static double[][] xz(double[][] p) { double[][] o = new double[p.length][]; for (int i = 0; i < p.length; i++) o[i] = new double[]{p[i][0], p[i][1]}; return o; }
}
