package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 111 Moth Archive. A split cliff of dark basalt bears a moth sixty blocks across, drawn in amethyst; between its lower wings an open gallery with four stone scales.
 * Each scale has a mark, and the same mark is an eye on one of the four wings, so the order the wings show can be read from the gallery and from the balcony across the court.
 * Local axes: u across the face, v into the cliff (the face is v = 0, the court lies before it), y from the floor of the court.
 */
public final class MothArchive implements Blueprint {
    private static final String PLAN = "36.253363 26.6375 34.3746 15.52 x1.4555"; private static final int FLOOR = 6, TOP = 41;
    /** The four marks, five by five: a dot, a bar, a cross, a ring. The gallery shows their middle three by three. */
    static final String[][] MARK = {{".....", "..#..", ".###.", "..#..", "....."}, {"..#..", "..#..", "..#..", "..#..", "..#.."}, {"#...#", ".#.#.", "..#..", ".#.#.", "#...#"}, {".###.", "#...#", "#...#", "#...#", ".###."}}, SMALL = {{"...", ".#.", "..."}, {".#.", ".#.", ".#."}, {"#.#", ".#.", "#.#"}, {"###", "#.#", "###"}};
    @Override public Volume build(long seed) { return new Work(seed); }

    private static final class Work extends TrialKit {
        final Sketch S; final Frame F; final double[] focus, land; final double[][] way; final int lie, side; final int[] sign = {0, 1, 2, 3}, order = {0, 1, 2, 3}; double[] fall, out; final double spread;
        Work(long seed) {
            super(246, 96, seed, 32); pal = "crystal"; temp = -.1; humid = .15; relief = .4;
            int turn = (int) (hash(seed, 3, 111) * 4); S = new Sketch(PLAN, 196, seed, .08, hash(seed, 7, 41) < .5, turn * PI / 2); focus = S.spot("33"); land = S.spot("37");
            double ax = focus[0] - land[0], az = focus[1] - land[1]; int q = Math.abs(az) >= Math.abs(ax) ? az > 0 ? 0 : 2 : ax > 0 ? 3 : 1; Frame a = new Frame(focus[0], focus[1], FLOOR, q); F = new Frame(a.X(0, -10), a.Z(0, -10), FLOOR, q);
            lie = (int) (hash(seed, 8, 111) * 3); side = hash(seed, 5, 111) < .5 ? 1 : -1; spread = .9 + .16 * hash(seed, 6, 111); mix(sign); mix(order); if (order[0] == 0 && order[1] == 1 && order[2] == 2) { order[0] = 2; order[2] = 0; }
            double wx = F.X(0, -34) - land[0], wz = F.Z(0, -34) - land[1], bow = side * (.08 + .2 * hash(seed, 10, 111)); way = new double[][]{land, {land[0] + wx * .5 - wz * bow, land[1] + wz * .5 + wx * bow}, F.P(0, -34), F.P(0, -6)};
            ground(); wings(); gallery(); archive(); balcony(); scales(); approach(); done();
        }
        void mix(int[] a) { for (int i = 3; i > 0; i--) { int k = r.integers(0, i + 1), t = a[i]; a[i] = a[k]; a[k] = t; } }

        // ------------------------------------------------------------ the island
        /** The top of the cliff over the face: two shoulders, split in the middle. */
        double shoulder(double u, double v) { double e = Math.max(0, v - 14), w = Math.abs(u); return TOP - 1.2 * e - Math.max(0, w - 33) * 2.2 - .06 * w * (lie == 1 && u * side > 0 ? 5 : 1) + (lie == 2 ? 5 * Math.cos(w / 7) : 0); }
        void ground() {
            double[] p = S.field(this), n = noise(17, seed + 1, 3), g = noise(44, seed + 2, 2), safe = free(way, 8); edit(safe, (a, x, z, c) -> { double u = Math.abs(F.U(x, z)), v = F.V(x, z); return Math.min(a, v > -32 && v < 34 ? sm(36, 46, u) : 1); }); fall = weather(p, safe, 1.1, 7 + r.integers(0, 5)); Line l = seg(way);
            double[] h = field((x, z, c) -> { double e = p[c]; if (e < 0) return Math.max(e * 6.5 - 1 + 1.5 * n[c], 3 - sea); if (e < 1) return .5 + (3 + 1.8 * g[c]) * e; double raw = 3.5 + (e - 1) * 5.6 + 2.6 * n[c] + 5 * g[c], st = 7, t = raw / st, f = Math.floor(t); return Math.max(1.5, st * (f + sm(.3, .72, t - f)) + 1); });
            edit(h, (a, x, z, c) -> { double u = F.U(x, z), v = F.V(x, z), w = Math.abs(u); if (v >= 0) { double s = shoulder(u, v) + 2.4 * n[c]; if (w < 1.6 + 1.1 * fbm(v / 6, 3, seed + 5) && v < 26) s = 14; return s > 0 ? Math.max(a, s) : a; }
                double open = 25 - .12 * (-v) + 3 * n[c], d = Math.max(w - open, -34 - v); if (v > -40 && d < 0) return FLOOR; if (v <= -40) return a; return d < 14 ? Math.max(Math.min(a, FLOOR + d * 1.5), FLOOR * (1 - sm(1, 12, d)) - (d > 11 ? 99 : 0)) : a; });
            edit(h, (a, x, z, c) -> { if (F.V(x, z) > -34) return a; double t = clip(l.t()[c], 0, 1), d = l.d()[c], want = 2.3 + (FLOOR - 2.3) * clip((t - .1) / .45, 0, 1) - Math.max(0, d - 4) * .8 + .4 * n[c], lid = want + 1.5 + Math.max(0, d - 6) * 1.1; if (d < 22) a = Math.min(a, lid); return d < 13 && want > a ? want : a; });
            Line view = seg(new double[][]{{land[0] * 1.8 - F.X(0, -30) * .8, land[1] * 1.8 - F.Z(0, -30) * .8}, F.P(0, -30)}); edit(h, (a, x, z, c) -> { if (F.V(x, z) > -36) return a; double lid = 3.5 + .5 * n[c] + (FLOOR - 3.5) * sm(.55, .95, view.t()[c]) + Math.max(0, view.d()[c] - 17) * .7; return Math.min(a, lid); });
            ground(h); crystals(); loose(kinds(1), false, 0, false); int[] f = floor(); double[] sl = slope(real(f)); N3 b = noise3(20, 8, 20, 2, 8);
            paint((c, Y, m) -> { if (m != STONE.id) return null; int y = Y - sea; if (Y == f[c]) { if (y < 1) return GRAVEL; if (y < 2 + 1.5 * n[c]) return GRAVEL; if (sl[c] < 1.35) return n[c] > .25 ? MOSS : GRASS_COLD; } if (Y >= f[c] - 2 && sl[c] < .8 && y > 1) return DIRT; if (Y < f[c] - 8 - 3 * sl[c]) return BASALT; double q = b.at(c, Y); return Math.floorMod((int) (y + 2.5 * g[c] + .05 * X[c]), 13) == 0 ? CALCITE : q > .3 ? DEEPSLATE : q < -.42 ? TUFF : BASALT; }); flood();
        }
        void crystals() {
            double[][] ridge = {S.spot("25"), S.spot("63"), S.spot("75"), S.spot("52"), S.spot("46")}; Near nw = new Near(); int groups = 5 + r.integers(0, 4);
            for (int g = 0; g < groups; g++) { double[] o = ridge[g % 5]; double x = o[0] + r.uniform(-14, 14), z = o[1] + r.uniform(-14, 14); Grid.seg(x, z, way, nw); if (nw.d < 16 || Math.abs(F.U(x, z)) < 38 && F.V(x, z) > -36 && F.V(x, z) < 30 || at(x, z) < 1) continue; double big = g % 5 == 3 ? r.uniform(26, 38) : r.uniform(9, 20); int k = r.integers(2, 6);
                for (int i = 0; i < k; i++) { double a = r.uniform(0, 6.28), d = i == 0 ? 0 : r.uniform(2, 6), sx = x + d * Math.cos(a), sz = z + d * Math.sin(a), len = i == 0 ? big : big * r.uniform(.4, .75); shard(sx, sz, at(sx, sz) - 5, len + 5, 1.2 + len * .1, a, i == 0 ? .08 : r.uniform(.15, .4), i % 3 == 1 ? 2 : 0, AMETHYST); } }
            for (int i = 0; i < 8; i++) { double in = r.uniform(-9, 5), al = r.uniform(-fall[4], fall[4]), px = fall[0] + fall[2] * in - fall[3] * al, pz = fall[1] + fall[3] * in + fall[2] * al, R = r.uniform(1.4, 3.6); if (at(px, pz) < 1) ball(px, Math.max(at(px, pz), 2 - sea) + R * .4, pz, R, STONE, R * r.uniform(.8, 1.5)); }
        }

        // ------------------------------------------------------------ the moth
        void b(double u, double y, double v, String s, Mat m) { F.block(u, y, v, "minecraft:" + s, m); }
        void fill(double u0, double y0, double v0, double u1, double y1, double v1, String s, Mat m) { for (double u = Math.min(u0, u1); u <= Math.max(u0, u1); u++) for (double y = y0; y <= y1; y++) for (double v = Math.min(v0, v1); v <= Math.max(v0, v1); v++) b(u, y, v, s, m); }
        void step(double u, double y, double v, String kind, double du, double dv, boolean top) { b(u, y, v, kind + "_stairs[facing=" + F.dir(du, dv) + ",half=" + (top ? "top" : "bottom") + "]", BRICK_BLACK); }
        static final double[][] FORE = {{2, 17}, {7, 24}, {15, 31}, {24, 35}, {31, 35.5}, {30, 30}, {27, 24}, {23, 19.5}, {15, 18}, {2, 15}}, HIND = {{2, 14}, {13, 16.5}, {21, 17}, {25, 12.5}, {24, 7}, {20, 3}, {16.5, 1.5}, {15, 6}, {14, 9}, {3, 10}};
        /** Depth inside an outline (positive within). */
        static double in(double[][] o, double x, double y, double k) { boolean w = false; double d = 1e9; Near n = new Near(); for (int i = 0, j = o.length - 1; i < o.length; j = i++) { double x0 = o[j][0] * k, y0 = o[j][1], x1 = o[i][0] * k, y1 = o[i][1]; if (y0 > y != y1 > y && x < (x1 - x0) * (y - y0) / (y1 - y0) + x0) w = !w; Grid.seg(x, y, new double[][]{{x0, y0}, {x1, y1}}, n); d = Math.min(d, n.d); } return w ? d : -d; }
        final int[][] spot = new int[4][];
        void wings() {
            int U0 = (int) Math.round(20 * spread), U1 = (int) Math.round(19 * spread); spot[0] = new int[]{-U0, 27}; spot[1] = new int[]{U0, 27}; spot[2] = new int[]{-U1, 11}; spot[3] = new int[]{U1, 11};
            for (int u = -35; u <= 35; u++) for (int y = 0; y <= 40; y++) {
                double a = Math.abs(u), f = in(FORE, a, y, spread), g = in(HIND, a, y, spread), d = Math.max(f, g); int c = cell(F.X(u, 0), F.Z(u, 0)); if (kindOf(c, y + FLOOR + sea) != 1) continue; F.put(u, y, -1, AIR); if (d < -1.2) continue;
                if (a < 13 && y < 9) continue; double root = hypot(a - 2, y - (f > g ? 16 : 13)), ang = Math.atan2(y - (f > g ? 16 : 13), a - 2); boolean vein = Math.abs(Math.sin(ang * (f > g ? 7 : 6))) < 1.05 / Math.max(3, root * .42) && root > 3;
                double e = 1e9; for (int i = 0; i < 4; i++) e = Math.min(e, Math.max(Math.abs(u - spot[i][0]), Math.abs(y - spot[i][1])));
                if (d < 1.05) { b(u, y, -1, "calcite", CALCITE); b(u, y, 0, "calcite", CALCITE); } else if (e <= 3) { b(u, y, 0, "polished_blackstone", BRICK_BLACK); if (e == 3) b(u, y, -1, "amethyst_block", AMETHYST); }
                else if (vein || d < 2.1) { b(u, y, -1, "amethyst_block", AMETHYST); b(u, y, 0, "amethyst_block", AMETHYST); } else { double band = Math.floorMod((int) (root * .8), 5); b(u, y, 0, band == 0 ? "purple_terracotta" : band == 2 ? "magenta_terracotta" : band == 3 ? "purple_concrete" : "smooth_basalt", band == 1 || band == 4 ? BASALT : PURPUR); }
                if (d > 1.05 && d < 2.1 && Math.floorMod(u * 3 + y, 7) == 0) b(u, y, -1, "pearlescent_froglight", GLOWSTONE);
            }
            // the eyes: each carries one mark, in lamps
            for (int i = 0; i < 4; i++) { int n = 0; for (int x = 0; x < 5; x++) for (int y = 0; y < 5; y++) if (MARK[sign[i]][4 - y].charAt(x) == '#') { int u = spot[i][0] + x - 2, h = spot[i][1] + y - 2; b(u, h, 0, "waxed_copper_bulb[lit=false,powered=false]", COPPER); F.hook("eye" + i, u, h, 0, i); } }
            // the body: a mast of ribbed stone in the split, head and two feelers above
            for (int y = 9; y <= 21; y++) { int w = y < 12 || y > 18 ? 1 : 2; for (int u = -w; u <= w; u++) for (int v = -1; v <= 3; v++) b(u, y, v, y % 3 == 0 ? "calcite" : "polished_blackstone_bricks", y % 3 == 0 ? CALCITE : BRICK_BLACK); } for (int s = -1; s <= 1; s += 2) { b(s, 20, -2, "amethyst_block", AMETHYST); int u = s, y = 22; for (int i = 0; i < 9; i++) { b(u, y, 0, "polished_blackstone", BRICK_BLACK); b(u, y, 1, "polished_blackstone", BRICK_BLACK); if (i % 2 == 0) { u += s; b(u, y, 0, "polished_blackstone", BRICK_BLACK); b(u, y, 1, "polished_blackstone", BRICK_BLACK); } y++; } b(u, y, 0, "pearlescent_froglight", GLOWSTONE); b(u, y, 1, "polished_blackstone", BRICK_BLACK); }
        }

        /** Open to the court, five bays, the roof on paired braces. The back wall carries the scales. */
        void gallery() {
            fill(-13, -3, -8, 13, -2, 8, "deepslate_tiles", BRICK_DEEP); F.air(-12, 0, -2, 12, 7, 6); fill(-13, 8, -1, 13, 8, 7, "polished_blackstone_bricks", BRICK_BLACK); fill(-13, -1, -3, 13, -1, 7, "polished_blackstone", BRICK_BLACK);
            for (int u = -12; u <= 12; u++) for (int v = 0; v <= 6; v++) b(u, -1, v, Math.floorMod(u, 4) == 0 && v % 3 == 0 ? "chiseled_polished_blackstone" : v == 3 ? "calcite" : (u + v & 1) == 0 ? "deepslate_tiles" : "polished_deepslate", v == 3 ? CALCITE : BRICK_DEEP);
            fill(-13, 0, 7, 13, 7, 8, "polished_blackstone_bricks", BRICK_BLACK); for (int s = -1; s <= 1; s += 2) fill(s * 13, 0, -1, s * 13, 7, 7, "polished_blackstone_bricks", BRICK_BLACK);
            for (int s = -1; s <= 1; s += 2) for (int u : new int[]{4, 11}) { for (int y = 0; y <= 7; y++) b(s * u, y, -1, y == 0 || y == 7 ? "polished_blackstone" : "polished_basalt[axis=y]", BASALT); // post, two braces to the beam, one back into the hall
                for (int e = -1; e <= 1; e += 2) { b(s * u + e, 6, -1, "polished_blackstone", BRICK_BLACK); b(s * u + e, 7, -1, "polished_blackstone", BRICK_BLACK); b(s * u + 2 * e, 7, -1, "polished_blackstone", BRICK_BLACK); step(s * u + e, 5, -1, "polished_blackstone", -e, 0, true); if (Math.abs(s * u + 2 * e) < 13) step(s * u + 2 * e, 6, -1, "polished_blackstone", -e, 0, true); }
                b(s * u, 7, 0, "polished_blackstone", BRICK_BLACK); b(s * u, 7, 1, "polished_blackstone", BRICK_BLACK); step(s * u, 6, 0, "polished_blackstone", 0, -1, true); for (int v = 2; v <= 6; v++) b(s * u, 7, v, "polished_blackstone", BRICK_BLACK); step(s * u, 6, 6, "polished_blackstone", 0, 1, true); b(s * u, 6, 3, "soul_lantern[hanging=true]", SOUL_FIRE); }
            for (int u = -13; u <= 13; u++) b(u, 9, -1, "polished_blackstone_brick_slab[type=bottom]", BRICK_BLACK); for (int u : new int[]{-8, 0, 8}) { b(u, 7, 2, "pearlescent_froglight", GLOWSTONE); }
            // the reading desk with the order of the archive, and the cord
            b(-2, 0, 1, "lectern[facing=" + F.dir(0, -1) + ",has_book=false,powered=false]", PLANKS_DARK); b(-3, 0, 1, "bookshelf", PLANKS_DARK); b(-1, 0, 1, "polished_blackstone_slab[type=bottom]", BRICK_BLACK); for (int y = 3; y <= 7; y++) b(2, y, 1, y == 7 ? "polished_blackstone" : "chain[axis=y,waterlogged=false]", y == 7 ? BRICK_BLACK : IRON); b(2, 2, 1, "bell[attachment=ceiling,facing=" + F.dir(0, -1) + ",powered=false]", GOLD); F.hook("cord", 2, 2, 1, 0); F.sign(-4, 0, 1, 0, -1, "moth.trial");
        }
        void scales() {
            int[] at = {-10, -6, 6, 10}; for (int i = 0; i < 4; i++) { int u = at[i];
                for (int x = -1; x <= 1; x++) for (int y = 0; y <= 6; y++) b(u + x, y, 7, "polished_blackstone", BRICK_BLACK); for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) if (SMALL[sign[i]][2 - y].charAt(x) == '#') b(u + x - 1, y + 4, 7, "calcite", CALCITE);
                b(u, 2, 7, "waxed_cut_copper", COPPER); b(u, 2, 6, "waxed_copper_trapdoor[facing=" + F.dir(0, -1) + ",half=bottom,open=true,powered=false,waterlogged=false]", LEAVES); F.hook("scale" + i, u, 2, 6, i); b(u, 1, 7, "waxed_copper_bulb[lit=false,powered=false]", COPPER); F.hook("lamp" + i, u, 1, 7, i); b(u - 1, 2, 7, "waxed_copper_block", COPPER); b(u + 1, 2, 7, "waxed_copper_block", COPPER); }
            for (int i = 0; i < 4; i++) F.hook("order" + i, 0, 0, 0, order[i]);
        }
        /** Behind the folding panels: a hollow crystal with the store in it. */
        void archive() {
            for (int u = -3; u <= 3; u++) for (int y = 0; y <= 7; y++) if (Math.abs(u) == 3 || y == 7) b(u, y, 6, y == 7 && Math.abs(u) == 3 ? "chiseled_polished_blackstone" : "calcite", CALCITE);
            F.ball(0, 3, 14, 7.6, BASALT, 6.8); F.ball(0, 3, 14, 6.6, CALCITE, 5.8); F.ball(0, 3, 14, 5.8, AMETHYST, 5); F.ball(0, 3, 14, 4.9, AIR, 4.3); fill(-5, -2, 9, 5, -2, 19, "smooth_basalt", BASALT); for (int u = -5; u <= 5; u++) for (int v = 9; v <= 19; v++) if (hypot(u, v - 14) < 5.3) { b(u, -1, v, hypot(u, v - 14) < 2.4 ? "calcite" : "amethyst_block", hypot(u, v - 14) < 2.4 ? CALCITE : AMETHYST); F.put(u, 0, v, AIR); }
            fill(-3, 0, 8, 3, 6, 9, "polished_blackstone_bricks", BRICK_BLACK); F.air(-2, 0, 8, 2, 5, 10); for (int u = -2; u <= 2; u++) for (int y = 0; y <= 6; y++) b(u, y, 7, "waxed_weathered_cut_copper", VERDIGRIS); fill(-2, -1, 7, 2, -1, 10, "polished_blackstone", BRICK_BLACK); F.span("panel", -2, 0, 7, 2, 6, 7);
            b(0, 0, 15, "chiseled_polished_blackstone", BRICK_BLACK); for (int s = -1; s <= 1; s += 2) { step(s, 0, 15, "polished_blackstone", -s, 0, false); b(s * 3, 0, 16, "pearlescent_froglight", GLOWSTONE); b(s * 3, 1, 16, "amethyst_cluster[facing=up,waterlogged=false]", LEAVES); } step(0, 0, 14, "polished_blackstone", 0, 1, false); F.hook("reward", 0, 1, 15, 0); F.hook("reward2", 2, 0, 12, 0);
            // out of the end of the gallery a crack leads through the shoulder
            double[] a = F.P(side * 13, 4); fill(side * 13, 0, 3, side * 13, 2, 5, "smooth_basalt", BASALT); double[][] t = cleft(a[0], a[1], F.X(side, 0) - F.X(0, 0), F.Z(side, 0) - F.Z(0, 0), FLOOR, 1.8, BASALT); out = t[8]; F.air(side * 13, 0, 3, side * 13, 2, 5);
            double ux = -(t[4][2] - t[3][2]), uz = t[4][0] - t[3][0], ul = hypot(ux, uz), vx = F.X(0, 1) - F.X(0, 0), vz = F.Z(0, 1) - F.Z(0, 0); if (ux * vx + uz * vz < 0) { ux = -ux; uz = -uz; } double hx = t[3][0] + ux / ul * 6, hz = t[3][2] + uz / ul * 6; ball(hx, FLOOR + 2, hz, 4.6, CALCITE, 4); ball(hx, FLOOR + 2, hz, 3.9, AMETHYST, 3.4); ball(hx, FLOOR + 2, hz, 3.1, null, 2.7); tube(new double[][]{t[3], {hx, FLOOR + 1.3, hz}}, 1.5, null);
            int c = cell(hx, hz); for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { int e = c + z * nx + x; set(e, FLOOR - 1 + sea, CALCITE); set(e, FLOOR + sea, AIR); } double cx = X[c], cz = Z[c]; chest(cx, FLOOR, cz, "secret"); secret(cx, FLOOR, cz); built(() -> { double lx = cx - vx * 0 + 1; block(lx, FLOOR, cz, "minecraft:pearlescent_froglight", GLOWSTONE); }); reach("hollow", cx, FLOOR, cz, 2.4, 0);
        }
        /** Across the court, off to one side: a terrace from which all four eyes can be seen at once. */
        void balcony() {
            int s = -side, u0 = s * 17, v0 = -27; for (int u = -4; u <= 4; u++) for (int v = -3; v <= 3; v++) { for (int y = -2; y <= 5; y++) if (Math.abs(u) == 4 || Math.abs(v) == 3 || y == 5 || y < 0) b(u0 + u, y, v0 + v, y == 5 ? "polished_blackstone_bricks" : y == 2 ? "calcite" : "deepslate_bricks", y == 2 ? CALCITE : BRICK_DEEP); else F.put(u0 + u, y, v0 + v, BASALT); for (int y = 6; y < 14; y++) F.put(u0 + u, y, v0 + v, AIR); if ((Math.abs(u) == 4 || Math.abs(v) == 3) && !(u * s == -4 && v == -2)) b(u0 + u, 6, v0 + v, Math.abs(u) == 4 && Math.abs(v) == 3 ? "polished_blackstone" : "polished_blackstone_wall[up=true]", BRICK_BLACK); if (Math.abs(u) == 4 && Math.abs(v) == 3) b(u0 + u, 7, v0 + v, "soul_lantern[hanging=false]", SOUL_FIRE); }
            for (int k = 0; k < 6; k++) { int u = u0 - s * (5 + k); for (int y = -2; y < 5 - k; y++) b(u, y, v0 - 2, "deepslate_bricks", BRICK_DEEP); step(u, 5 - k, v0 - 2, "polished_blackstone_brick", s, 0, false); for (int y = 6 - k; y < 12; y++) F.put(u, y, v0 - 2, AIR); } F.sign(u0, 6, v0 + 1, 0, -1, "moth.balcony"); b(u0 + s * 2, 6, v0, "polished_blackstone_stairs[facing=" + F.dir(0, -1) + ",half=bottom]", BRICK_BLACK); F.reach("balcony", u0, 6, v0, 1.6, 0);
        }

        // ------------------------------------------------------------ the way there
        void approach() {
            int[] f = floor(); Near n = new Near(); built(() -> { for (int c = 0; c < n2; c++) { double u = F.U(X[c], Z[c]), v = F.V(X[c], Z[c]); if (f[c] < sea || f[c] >= sea + FLOOR + 2 || v > -3) continue; Grid.seg(X[c], Z[c], way, n); double k = hash(c, 2, seed), e = n.d + .8 * fbm(X[c] / 4, Z[c] / 4, seed + 77, 2); if (e < 1.8) block(c, f[c], k < .5 ? "minecraft:deepslate_tiles" : k < .8 ? "minecraft:polished_deepslate" : "minecraft:calcite", BRICK_DEEP);
                else if (v > -32 && hypot(u, v + 14) < 13.5 && hypot(u, v + 14) > 12.2) block(c, f[c], "minecraft:calcite", CALCITE); } });
            for (double t : new double[]{.2, .5, .8}) for (int e = -1; e <= 1; e += 2) { double[] a = t < .5 ? way[0] : way[1], c = t < .5 ? way[1] : way[2]; double w = (t % .5) * 2, dx = c[0] - a[0], dz = c[1] - a[1], q = hypot(dx, dz), x = a[0] + dx * w - dz / q * 3.6 * e, z = a[1] + dz * w + dx / q * 3.6 * e; int y = at(x, z); if (y < 1 || y > FLOOR + 3) continue; built(() -> { block(x, y, z, "minecraft:polished_blackstone_wall[up=true]", BRICK_BLACK); block(x, y + 1, z, "minecraft:polished_blackstone_wall[up=true]", BRICK_BLACK); block(x, y + 2, z, "minecraft:soul_lantern[hanging=false]", SOUL_FIRE); }); }
            for (int e = -1; e <= 1; e += 2) { shard(F.X(e * 11, -35), F.Z(e * 11, -35), FLOOR - 4, 13 + 4 * hash(seed, e, 5), 2.1, Math.atan2(F.Z(e, 0) - F.Z(0, 0), F.X(e, 0) - F.X(0, 0)), .18, 0, AMETHYST); }
            loose(kinds(1, 3, 4), false, 0, false); begin(land[0], land[1], 7); double[] m = moor(land, F.x, F.z); double tx = way[1][0] - way[0][0], tz = way[1][1] - way[0][1], tl = hypot(tx, tz); sign(land[0] + tx / tl * 4 - tz / tl * 2.4, land[1] + tz / tl * 4 + tx / tl * 2.4, F, "moth.landing");
            woods(() -> { forest(new String[]{"pale", "birch", "bush"}, .012, Opt.o().where((x, z, c) -> { Grid.seg(x, z, way, n); double away = n.d; Grid.seg(x, z, new double[][]{{m[2] + m[0] * 40, m[3] + m[1] * 40}, F.P(0, 0)}, n); return away > 12 && n.d > 23 && !(Math.abs(F.U(x, z)) < 40 && F.V(x, z) > -38 && F.V(x, z) < 34) ? 1 : 0; }).lo(3).on(GRASS_COLD, MOSS)); });
            label(m[2] + m[0] * 34, m[3] + m[1] * 34, "eye: deck", 3); label(F.x, F.z, "aim: deck", 20); double[] a = F.P(0, -40), b = F.P(0, 0); label(a[0], a[1], "eye: court", FLOOR + 1); label(b[0], b[1], "aim: court", FLOOR + 17); a = F.P(-3, -4); b = F.P(4, 8); label(a[0], a[1], "eye: gallery", FLOOR); label(b[0], b[1], "aim: gallery", FLOOR + 4); a = F.P(-side * 17, -28); b = F.P(0, 0); label(a[0], a[1], "eye: balcony", FLOOR + 6); label(b[0], b[1], "aim: balcony", FLOOR + 17); a = F.P(1, 4); b = F.P(0, 15); label(a[0], a[1], "eye: store", FLOOR); label(b[0], b[1], "aim: store", FLOOR + 2);
        }
        void done() {
            F.reach("gallery", 0, 0, 4, 2, 0); reach("back way", out[0], FLOOR - 1, out[2], 5, 0); F.protect(-36, -4, -3, 36, 42, 23); F.protect(-24, -3, -34, 24, 8, -3); look(Math.atan2(land[1] - focus[1], land[0] - focus[0]), 20, 14); pitch = 24; zoom = 1.3; finish();
        }
    }
}
