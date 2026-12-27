package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 109 Sower's Stair. A green hillside is one broad stair between walls of giant roots, hung with seed pods as big as boats. From the granary at the top two forked chutes run down to three clay bowls.
 * Local axes: u across, v up the hill from the bowls (0) to the granary (28), y from the court. The chutes are build/Flume, the same cells the seed of the trial rolls along.
 */
public final class SowersStair implements Blueprint {
    private static final String PLAN = "38.325273 35.4465 32.3667 22.27 x1.4777"; private static final int FLOOR = 5;
    @Override public Volume build(long seed) { return new Work(seed); }

    private static final class Work extends TrialKit {
        final Sketch S; final Frame F; final double[] focus, land; final double[][] way; final int side, lie; double[] fall, out;
        Work(long seed) {
            super(316, 112, seed, 32); pal = "mangrove"; temp = .5; humid = .62; relief = -1;
            int turn = (int) (hash(seed, 3, 109) * 4); S = new Sketch(PLAN, 268, seed, .07, hash(seed, 7, 41) < .5, turn * PI / 2); focus = S.spot("52"); land = S.spot("27");
            double ax = focus[0] - land[0], az = focus[1] - land[1]; int q = Math.abs(az) >= Math.abs(ax) ? az > 0 ? 0 : 2 : ax > 0 ? 3 : 1; Frame a = new Frame(focus[0], focus[1], FLOOR, q); F = new Frame(a.X(0, -34), a.Z(0, -34), FLOOR, q);
            side = hash(seed, 5, 109) < .5 ? 1 : -1; lie = (int) (hash(seed, 8, 109) * 3); double wx = F.X(0, -26) - land[0], wz = F.Z(0, -26) - land[1], bow = side * (.05 + .16 * hash(seed, 10, 109)); way = new double[][]{land, {land[0] + wx * .5 - wz * bow, land[1] + wz * .5 + wx * bow}, F.P(0, -26), F.P(0, -3)};
            ground(); stair(); granary(); chutes(); bowls(); roots(); cave(); approach(); done();
        }

        // ------------------------------------------------------------ the hill
        void ground() {
            double[] p0 = S.field(this), n = noise(18, seed + 1, 3), g = noise(52, seed + 2, 2), safe = free(way, 9); edit(safe, (a, x, z, c) -> { double u = Math.abs(F.U(x, z)), v = F.V(x, z); return Math.min(a, v > -24 && v < 56 ? sm(30, 42, u) : 1); }); final double[] p = Way.bend(this, p0, safe, 17, 34); fall = weather(p, safe, 1.0, 8 + r.integers(0, 6)); Line l = seg(way), view = seg(new double[][]{{land[0] * 1.6 - F.X(0, -20) * .6, land[1] * 1.6 - F.Z(0, -20) * .6}, F.P(0, -20)});
            double[] h = field((x, z, c) -> { double e = p[c]; if (e < 0) return Math.max(e * 6 - 1 + 1.4 * n[c], 3 - sea); if (e < 1.1) return .5 + (2.4 + 1.6 * g[c]) * e; double raw = 3 + (e - 1.1) * (lie == 0 ? 6.4 : 5.2) + 4 * n[c] + 7 * g[c], st = 5, t = raw / st, f = Math.floor(t), q = st * (f + sm(.35, 1, t - f)); return Math.max(1.5, raw * .45 + q * .55); }); scars(h, p, n, g);
            edit(h, (a, x, z, c) -> { double u = F.U(x, z), w = Math.abs(u), v = F.V(x, z); if (v < -22 || v > 62) return a; double k = v < 0 ? 0 : v < 28 ? Flume.step((int) Math.floor(v)) : 18, base = FLOOR + k; double wide = 17.5 + (v < 0 ? .15 * -v : 0), back = v - 44;
                if (w <= wide && back <= 0) return base; double d = Math.hypot(Math.max(0, w - wide), Math.max(0, back)); double wall = base + 5 + 4 * sm(0, 20, v) + 3 * n[c] - Math.max(0, d - 7) * 1.4; if (v < -4) return d < 26 ? Math.max(Math.min(a, base + d * 1.1), d < 12 ? base * (1 - sm(3, 12, d)) : -99) : a; return d < 22 ? Math.max(Math.min(a, base + 7 + d * 2.2), wall > 0 ? wall : -99) : a; });
            edit(h, (a, x, z, c) -> { if (F.V(x, z) > -22) return a; double lid = 3.4 + .6 * n[c] + (FLOOR - 3.4) * sm(.6, .97, view.t()[c]) + Math.max(0, view.d()[c] - 18) * .55; double t = clip(l.t()[c], 0, 1), d = l.d()[c], want = 2.2 + (FLOOR - 2.2) * clip((t - .1) / .6, 0, 1) - Math.max(0, d - 4.5) * .7 + .4 * n[c]; a = Math.min(a, lid); if (d < 22) a = Math.min(a, want + 1.5 + Math.max(0, d - 6)); return d < 13 && want > a ? want : a; });
            ground(h); for (int i = 0; i < 9; i++) { double in = r.uniform(-9, 5), al = r.uniform(-fall[4], fall[4]), px = fall[0] + fall[2] * in - fall[3] * al, pz = fall[1] + fall[3] * in + fall[2] * al, R = r.uniform(1.4, 3.6); if (at(px, pz) < 1) ball(px, Math.max(at(px, pz), 2 - sea) + R * .4, pz, R, STONE, R * r.uniform(.8, 1.4)); }
            int[] f = floor(); double[] sl = slope(real(f)); paint((c, Y, m) -> { if (m != STONE.id) return null; int y = Y - sea; if (Y == f[c]) { if (y < 0) return MUD; if (y < 1 + 1.4 * n[c]) return MUD; if (cliff[c] > .5 && n[c] > -.05 && sl[c] > .9 && !(Math.abs(F.U(X[c], Z[c])) < 20)) return n[c] > .2 ? ANDESITE : TUFF; if (sl[c] < 1.5) return n[c] > .3 ? MOSS : g[c] < -.35 ? MUD : GRASS_LUSH; return n[c] > .1 ? MOSS : TUFF; } if (Y >= f[c] - 3 && sl[c] < 1) return y < 2 ? MUD : DIRT; return Math.floorMod((int) (y + 3 * g[c]), 9) < 2 ? ANDESITE : n[c] > .25 ? STONE : TUFF; }); flood();
        }
        double[] cliff;
        /** What keeps the hills from being cones: a rock face on one flank, planting beds cut level on the other, and slips where the slope came down. */
        void scars(double[] h, double[] p, double[] n, double[] g) {
            cliff = new double[n2]; double[] m = noise(30, seed + 41, 3), k = noise(11, seed + 42, 2); edit(h, (a, x, z, c) -> { if (p[c] < 1.2 || a < 6) return a; double u = F.U(x, z) * side;
                if (u > 24 && m[c] > -.12) { double st = 4, t = (a + 1.5 * g[c]) / st, f = Math.floor(t); return st * f + 1 + (t - f > .82 ? 1 : 0); } // beds, each one level
                if (u < -20) { double st = 11 + 3 * g[c], t = (a + 4 * m[c]) / st, f = Math.floor(t), q = st * (f + sm(.16, .34, t - f) * .92 + .08 * (t - f)) + 1.2 * k[c]; cliff[c] = 1; return Math.max(3, q); } // faces of rock with broken shelves
                return a + 3.2 * k[c] + 4 * Math.max(0, m[c]) - 5 * sm(.05, .2, Math.abs(fbm(x / 46, z / 46, seed + 44, 2)) < .05 ? .2 : 0); });
            int[] at = cells((x, z, c) -> h[c] > 14 && Math.abs(F.U(x, z)) > 34 && p[c] > 2); if (at.length == 0) return; double[] sx = gradX(h), sz = gradZ(h);
            for (int i = 0, m0 = 3 + r.integers(0, 4); i < m0; i++) { int c0 = at[r.integers(at.length)]; double L = hypot(sx[c0], sz[c0]) + 1e-6, dx = sx[c0] / L, dz = sz[c0] / L, R = r.uniform(10, 19), y0 = h[c0], x0 = X[c0], z0 = Z[c0]; if (L < .3) continue; // level ground does not slip. A scoop with a steep back, its earth spread below
                edit(h, (a, x, z, c) -> { double in = (x - x0) * dx + (z - z0) * dz, al = Math.abs(-(x - x0) * dz + (z - z0) * dx) + 2.5 * k[c]; if (al > R || in > R * .9 || in < -R * 2.2) return a; double edge = sm(R, R * .72, al), bed = y0 - 7 + in * .28 + 1.5 * k[c]; if (in < -R * .6) bed = Math.min(a + 2.2 * edge, bed + 3); cliff[c] = Math.max(cliff[c], edge); return a < 3 ? a : Math.max(2, a + (Math.min(a, bed) - a) * edge); }); }
        }
        // ------------------------------------------------------------ the stair
        void b(double u, double y, double v, String s, Mat m) { F.block(u, y, v, "minecraft:" + s, m); }
        void fill(double u0, double y0, double v0, double u1, double y1, double v1, String s, Mat m) { for (double u = Math.min(u0, u1); u <= Math.max(u0, u1); u++) for (double y = y0; y <= y1; y++) for (double v = Math.min(v0, v1); v <= Math.max(v0, v1); v++) b(u, y, v, s, m); }
        void step(double u, double y, double v, String kind, double du, double dv, boolean top) { b(u, y, v, kind + "_stairs[facing=" + F.dir(du, dv) + ",half=" + (top ? "top" : "bottom") + "]", TERRACOTTA); }
        void stair() {
            for (int v = -8; v <= 27; v++) for (int u = -17; u <= 17; u++) { int y = Flume.step(v); F.air(u, y, v, u, y + 9, v); double k = hash(u, v, seed); boolean tread = v > 0 && Flume.step(v) > Flume.step(v - 1), walk = Math.abs(Math.abs(u) - 15) <= 1; for (int e = 2; e <= 4; e++) F.put(u, y - e, v, e == 2 ? DIRT : TUFF);
                if (walk && v >= 0) { b(u, y - 1, v, k < .7 ? "mud_bricks" : "packed_mud", TERRACOTTA_BROWN); if (tread) step(u, y - 1, v, "mud_brick", 0, 1, false); } else if (tread && k < .8) b(u, y - 1, v, k < .5 ? "mud_bricks" : "packed_mud", TERRACOTTA_BROWN); else if (v < 0) b(u, y - 1, v, hypot(u, v + 1) % 5 < 1 ? "mud_bricks" : k < .12 ? "packed_mud" : "moss_block", MOSS); else F.put(u, y - 1, v, k < .3 ? MOSS : GRASS_LUSH);
                if (v > 0 && !walk && !tread && k > .93) F.put(u, y, v, FLOWERS); }
            for (int s = -1; s <= 1; s += 2) for (int v : new int[]{2, 9, 16, 23}) { int y = Flume.step(v); b(s * 13, y, v, "mud_brick_wall[up=true]", TERRACOTTA_BROWN); b(s * 13, y + 1, v, "lantern[hanging=false]", LANTERN); }
        }
        /** Mud brick store with a deep thatched roof. The door is barred by three roots, one for every bowl. */
        void granary() {
            int y0 = 18; fill(-18, y0 - 4, 28, 18, y0 - 2, 44, "packed_mud", TERRACOTTA_BROWN); for (int u = -17; u <= 17; u++) for (int v = 28; v <= 43; v++) { F.air(u, y0, v, u, y0 + 20, v); b(u, y0 - 1, v, hash(u, v, seed) < .75 ? "mud_bricks" : "packed_mud", TERRACOTTA_BROWN); }
            for (int u = -9; u <= 9; u++) for (int v = 29; v <= 41; v++) for (int y = 0; y <= 6; y++) { boolean wall = Math.abs(u) == 9 || v == 29 || v == 41, post = (Math.abs(u) == 9 || Math.abs(u) == 3) && (v == 29 || v == 41) || Math.abs(u) == 9 && v == 35; if (!wall) continue; b(u, y0 + y, v, post ? "stripped_mangrove_log[axis=y]" : y == 0 ? "mossy_stone_bricks" : y == 6 ? "mangrove_planks" : y == 3 ? "terracotta" : "mud_bricks", post ? LOG_CHERRY : TERRACOTTA); }
            for (int k = 0; k <= 8; k++) for (int u = -11; u <= 11; u++) for (int v = 27 + k; v <= 43 - k; v++) { boolean edge = v == 27 + k || v == 43 - k; if (edge || k == 8) { b(u, y0 + 6 + k, v, "hay_block[axis=" + (Math.abs(F.c) == 1 ? "x" : "z") + "]", WHEAT_THATCH); if (k < 8) b(u, y0 + 7 + k - (k == 0 ? 1 : 0), v, "hay_block[axis=" + (Math.abs(F.c) == 1 ? "x" : "z") + "]", WHEAT_THATCH); } else if (Math.abs(u) == 9 && k > 0) b(u, y0 + 6 + k, v, "mangrove_planks", PLANKS_RED); }
            for (int u = -11; u <= 11; u++) b(u, y0 + 15, 35, "stripped_mangrove_log[axis=" + (Math.abs(F.c) == 1 ? "x" : "z") + "]", LOG_CHERRY);
            // inside: floor, bins, light, the chest's plinth
            for (int u = -8; u <= 8; u++) for (int v = 30; v <= 40; v++) b(u, y0 - 1, v, "mangrove_planks", PLANKS_RED); for (int s : new int[]{2, 7}) for (int k = 0; k < 4; k++) { b(s, y0, 31 + 3 * k, "composter[level=0]", PLANKS); b(s, y0, 32 + 3 * k, k % 2 == 0 ? "hay_block[axis=y]" : "barrel[facing=up,open=false]", PLANKS); }
            for (int v : new int[]{32, 38}) for (int u : new int[]{-5, 5}) { b(u, y0 + 6, v, "stripped_mangrove_log[axis=" + (Math.abs(F.c) == 1 ? "z" : "x") + "]", LOG_CHERRY); } for (int u : new int[]{-5, 5}) for (int v = 30; v <= 40; v++) b(u, y0 + 6, v, "stripped_mangrove_log[axis=" + (Math.abs(F.c) == 1 ? "z" : "x") + "]", LOG_CHERRY); for (int u : new int[]{-5, 5}) for (int v : new int[]{33, 37}) b(u, y0 + 5, v, "lantern[hanging=true]", LANTERN);
            b(-5, y0, 38, "chiseled_stone_bricks", BRICK); step(-4, y0, 38, "stone_brick", -1, 0, false); step(-6, y0, 38, "stone_brick", 1, 0, false); step(-5, y0, 37, "stone_brick", 0, 1, false); F.hook("reward", -5, y0 + 1, 38, 0); F.hook("reward2", -2, y0, 35, 0);
            // door, three wide, three roots across it
            for (int u = -6; u <= -4; u++) for (int y = 0; y < 3; y++) b(u, y0 + y, 29, "mangrove_wood[axis=y]", LOG_CHERRY); for (int y = 0; y <= 3; y++) for (int u : new int[]{-7, -3}) b(u, y0 + y, 29, "stripped_mangrove_log[axis=y]", LOG_CHERRY); for (int u = -6; u <= -4; u++) b(u, y0 + 3, 29, "chiseled_stone_bricks", BRICK); for (int i = 0; i < 3; i++) F.span("root" + i, -6, y0 + i, 29, -4, y0 + i, 29);
            // hopper in the wall over the head of the chute
            for (int y = 1; y <= 5; y++) for (int u = -2; u <= 2; u++) if (Math.abs(u) <= Math.max(1, y - 2)) b(u, y0 + y, 28, y == 5 ? "mangrove_planks" : "terracotta", TERRACOTTA); b(0, y0 + 1, 28, "waxed_copper_block", COPPER); b(0, y0 + 2, 28, "waxed_copper_bulb[lit=false,powered=false]", COPPER); F.hook("full", 0, y0 + 2, 28, 0);
            b(3, y0, 27, "chiseled_stone_bricks", BRICK); b(3, y0 + 1, 27, "lever[face=floor,facing=" + F.dir(0, 1) + ",powered=false]", LEAVES); F.hook("hopper", 3, y0 + 1, 27, 0); F.sign(5, y0, 27, 0, -1, "seed.trial2");
        }
        static final Mat WHEAT_THATCH = Mat.TERRACOTTA_YELLOW;
        /** Troughs of fired clay on masonry, with a gate at either side of every fork. */
        void chutes() {
            Set<Long> run = new HashSet<>(); for (int k = 0; k < 3; k++) for (int[] c : Flume.way(k)) if (c[2] >= 4) run.add((long) (c[0] + 99) << 20 | c[2] + 99);
            for (long q : run) { int u = (int) (q >> 20) - 99, v = (int) (q & 0xFFFFF) - 99, y = Flume.step(v); for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) { if (v + c < 4 || run.contains((long) (u + a + 99) << 20 | v + c + 99)) continue; int g = Flume.step(v + c), top = Math.max(g, y) + 1; for (int e = g - 1; e < top; e++) b(u + a, e, v + c, "stone_bricks", BRICK); b(u + a, top, v + c, "terracotta", TERRACOTTA); if (hash(u + a, v + c, seed) < .16) b(u + a, top, v + c, "mossy_stone_bricks", BRICK_MOSSY); } }
            for (long q : run) { int u = (int) (q >> 20) - 99, v = (int) (q & 0xFFFFF) - 99, y = Flume.step(v); b(u, y - 1, v, "stone_bricks", BRICK); b(u, y, v, "orange_terracotta", TERRACOTTA_ORANGE); for (int e = 1; e < 4; e++) F.put(u, y + e, v, AIR); }
            int[][] fork = {Flume.FORK_A, Flume.FORK_B}; for (int i = 0; i < 2; i++) { int u = fork[i][0], v = fork[i][1], y = Flume.step(v); for (int s = -1; s <= 1; s += 2) { boolean shut = s > 0; if (shut) b(u + s, y + 1, v, "mangrove_planks", PLANKS_RED); F.hook("gate" + i + (s < 0 ? "l" : "r"), u + s, y + 1, v, 0); }
                // the lever stands below the fork, where the arms part
                int lv = v - 2, ly = Flume.step(lv); b(u, ly, lv, "chiseled_stone_bricks", BRICK); b(u, ly + 1, lv, "chiseled_stone_bricks", BRICK); b(u, ly + 2, lv, "lever[face=floor,facing=" + F.dir(1, 0) + ",powered=false]", LEAVES); F.hook("fork" + i, u, ly + 2, lv, 0); for (int s = -1; s <= 1; s += 2) b(u + s, ly, lv, "mud_brick_slab[type=bottom]", TERRACOTTA_BROWN); }
        }
        void bowls() {
            for (int i = 0; i < 3; i++) { int u = Flume.BOWLS[i], v = Flume.BOWL; for (int a = -3; a <= 3; a++) for (int c = -3; c <= 3; c++) { double d = hypot(a, c); if (d > 3.5) continue; for (int y = -2; y <= 1; y++) b(u + a, y, v + c, d > 2.4 ? y == 1 ? "orange_terracotta" : "terracotta" : y == 1 ? "farmland[moisture=7]" : "dirt", d > 2.4 ? TERRACOTTA : MUD); for (int y = 2; y < 8; y++) F.put(u + a, y, v + c, AIR); if (d > 2.4 && !(a == 0 && c == 3)) b(u + a, 2, v + c, "terracotta", TERRACOTTA); }
                for (int k = 0; k <= i; k++) { int a = i == 0 ? 0 : i == 1 ? 2 * k - 1 : 2 * k - 2; b(u + (i == 1 ? a : a / 2 * (i == 2 ? 1 : 1)), i == 2 && k != 1 ? 1 : i == 2 ? 2 : 1, v - 3, "pink_glazed_terracotta[facing=" + F.dir(0, 1) + "]", CORAL_PINK); }
                b(u, 0, v - 3, "waxed_copper_bulb[lit=false,powered=false]", COPPER); F.hook("lamp" + i, u, 0, v - 3, i); F.hook("bowl" + i, u, 2, v, i); }
            // compost pit for seeds that find their bowl full
            for (int a = -2; a <= 2; a++) for (int c = -1; c <= 1; c++) { b(6 + a, -1, -5 + c, "podzol", PODZOL); if (Math.abs(a) == 2 || Math.abs(c) == 1) b(6 + a, 0, -5 + c, "mossy_cobblestone_slab[type=bottom]", BRICK_MOSSY); else b(6 + a, 0, -5 + c, "composter[level=" + (4 + a) + "]", PLANKS); } F.hook("compost", 6, 1, -5, 0); F.hook("stair", 0, 0, 0, F.q); F.sign(-6, 0, -4, 0, -1, "seed.trial");
        }

        // ------------------------------------------------------------ roots and pods
        void wood(double[][] p, double[] rad) { tube(p, rad, LOG_CHERRY, true); }
        void roots() {
            boolean[] box = new boolean[1];
            for (int s = -1; s <= 1; s += 2) {
                for (int i = 0; i < 6; i++) { double v1 = 46 - i * 9 + r.uniform(-3, 3), v0 = v1 - r.uniform(12, 20), u1 = s * (25 + r.uniform(-2, 5)), u0 = s * (19.5 + r.uniform(0, 3)); double[] a = F.P(u1, v1), m = F.P((u0 + u1) / 2 + s * r.uniform(1, 4), (v0 + v1) / 2), e = F.P(u0, v0); double ya = Math.max(2, at(a[0], a[1])), ye = Math.max(0, at(e[0], e[1])), R = r.uniform(1.3, 2.3);
                    wood(new double[][]{{a[0], ya - 3, a[1]}, {(a[0] + m[0]) / 2, ya + 3, (a[1] + m[1]) / 2}, {m[0], Math.max((ya + ye) / 2 + 3, at(m[0], m[1]) + 1), m[1]}, {e[0], ye + .5, e[1]}, {e[0] + (e[0] - m[0]) * .1, ye - 4, e[1] + (e[1] - m[1]) * .1}}, new double[]{R, R, R * .85, R * .7, R * .5}); }
                for (int i = 0; i < 4; i++) { double v = 4 + i * 9 + r.uniform(-2, 2), u = s * r.uniform(21.5, 24.5); double[] a = F.P(u, v); double y = at(a[0], a[1]); pod(a[0], y, a[1], r.uniform(2.3, 3.6)); }
            }
            // the mother root arches over the granary and down on both sides
            double[] a = F.P(-23, 30), c = F.P(-13, 45), d = F.P(0, 47), e = F.P(13, 45), g = F.P(23, 30); double y = FLOOR + 18; wood(new double[][]{{a[0], y - 7, a[1]}, {a[0], y + 6, a[1]}, {c[0], y + 17, c[1]}, {d[0], y + 22, d[1]}, {e[0], y + 17, e[1]}, {g[0], y + 6, g[1]}, {g[0], y - 7, g[1]}}, new double[]{3, 2.8, 2.6, 3, 2.6, 2.8, 3}); double[] t = F.P(0, 52); wood(new double[][]{{t[0], y - 4, t[1]}, {d[0], y + 22, d[1]}, {d[0], y + 38, d[1]}}, new double[]{4.5, 3.2, 1.8});
            for (int i = 0; i < 5; i++) { double an = i * 1.257 + r.uniform(-.3, .3), L = r.uniform(9, 14), x = d[0] + Math.cos(an) * L, z = d[1] + Math.sin(an) * L, top = y + r.uniform(33, 40); wood(new double[][]{{d[0], y + 27, d[1]}, {(d[0] + x) / 2, top - 5, (d[1] + z) / 2}, {x, top, z}}, new double[]{2, 1.5, 1}); crown(x, top + 1, z, r.uniform(5.5, 7.5));
                double px = d[0] + Math.cos(an) * L * .8, pz = d[1] + Math.sin(an) * L * .8, R = r.uniform(2.6, 3.6), py = top - 8 - R; built(() -> { ball(px, py, pz, R, TERRACOTTA_BROWN, R * 1.45); ball(px, py - .4, pz, R * .82, HONEYCOMB, R * 1.4); }); wood(new double[][]{{px, py + R, pz}, {px, top - 1.5, pz}}, new double[]{.75}); } crown(d[0], y + 40, d[1], 8);
            for (int i = 0; i < n2; i++) for (int k = sea - 8; k < ny; k++) if (v[i * ny + k] == LOG_CHERRY.id && !blocks.containsKey(i * ny + k)) block(i, k, "minecraft:mangrove_wood[axis=y]", LOG_CHERRY);
        }
        void crown(double x, double y, double z, double R) { built(() -> sdf((X, Y, Z) -> { double d = Math.sqrt((X - x) * (X - x) + (Y - y) * (Y - y) * 3.2 + (Z - z) * (Z - z)); return d - R - 1.6 * fbm(X / 4, Z / 4 + Y / 5, seed + 13, 2); }, LEAVES_JUNGLE, x - R - 3, x + R + 3, y - R, y + R, z - R - 3, z + R + 3, false)); }
        /** A seed pod: ribbed husk, split on one side to show the seeds. */
        void pod(double x, double y, double z, double R) { double cy = y + R * 1.15; built(() -> { sdf((X, Y, Z) -> { double a = Math.atan2(Z - z, X - x), rr = R * (1 + .08 * Math.cos(a * 6)); return Math.sqrt((X - x) * (X - x) / (rr * rr) + (Y - cy) * (Y - cy) / (R * R * 1.9) + (Z - z) * (Z - z) / (rr * rr)) - 1; }, TERRACOTTA_BROWN, x - R - 1, x + R + 1, y - 1, cy + R * 1.5, z - R - 1, z + R + 1, true); double[] o = F.P(0, 14); double an = Math.atan2(o[1] - z, o[0] - x); ball(x + Math.cos(an) * R * .75, cy, z + Math.sin(an) * R * .75, R * .5, HONEYCOMB, R * .85); }); wood(new double[][]{{x, cy + R * 1.2, z}, {x + (x - F.X(0, 20)) * .12, cy + R * 1.7, z + (z - F.Z(0, 20)) * .12}, {x + (x - F.X(0, 20)) * .2, y - 2, z + (z - F.Z(0, 20)) * .2}}, new double[]{.8, 1, 1.2}); }
        /** Behind the granary a crack leads through the roots of the hill to the far shore. */
        void cave() {
            double[] a = F.P(9, 35); int y = FLOOR + 18; F.air(9, 18, 34, 9, 20, 36); for (int e = 34; e <= 36; e++) { b(9, 18, e, "muddy_mangrove_roots[axis=y]", LOG_CHERRY); b(9, 20, e, "muddy_mangrove_roots[axis=y]", LOG_CHERRY); b(9, 19, e, "muddy_mangrove_roots[axis=y]", LOG_CHERRY); }
            double s = side; double[] p = F.P(s * 18, 12); int fy = FLOOR + Flume.step(12); double[][] t = cleft(p[0], p[1], F.X(s, 0) - F.X(0, 0), F.Z(s, 0) - F.Z(0, 0), fy, 1.8, MUD); out = t[8]; double hx = t[4][0], hz = t[4][2]; if (at(hx, hz) > fy + 7) { ball(hx, fy + 2, hz, 4.2, null, 3); int c = cell(hx, hz); for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) { set(c + j * nx + i, fy - 1 + sea, MOSS); set(c + j * nx + i, fy + sea, AIR); } built(() -> block(X[c] + 2, fy, Z[c], "minecraft:shroomlight", SHROOMLIGHT)); }
            int c = cell(hx, hz); set(c, fy - 1 + sea, MOSS); set(c, fy + sea, AIR); set(c, fy + 1 + sea, AIR); chest(X[c], fy, Z[c], "secret"); secret(X[c], fy, Z[c]); reach("hidden seed store", X[c], fy, Z[c], 2.5, 0);
        }
        // ------------------------------------------------------------ the way there
        void approach() {
            int[] f = floor(); Near n = new Near(); built(() -> { for (int c = 0; c < n2; c++) { if (f[c] < sea || f[c] >= sea + FLOOR + 3 || F.V(X[c], Z[c]) > -9) continue; Grid.seg(X[c], Z[c], way, n); double k = hash(c, 2, seed), e = n.d + .9 * fbm(X[c] / 4, Z[c] / 4, seed + 77, 2); if (e < 1.8) block(c, f[c], k < .5 ? "minecraft:mud_bricks" : k < .85 ? "minecraft:packed_mud" : "minecraft:moss_block", TERRACOTTA_BROWN); } });
            for (int i = 0; i < 10; i++) { double t = (i / 2 + .5) / 5; int e = i % 2 * 2 - 1; double[] a = t < .5 ? way[0] : way[1], c = t < .5 ? way[1] : way[2]; double w = (t % .5) * 2, dx = c[0] - a[0], dz = c[1] - a[1], q = hypot(dx, dz), x = a[0] + dx * w - dz / q * 3.6 * e, z = a[1] + dz * w + dx / q * 3.6 * e; int y = at(x, z); if (y < 1 || y > FLOOR + 3) continue; built(() -> { block(x, y, z, "minecraft:mud_brick_wall[up=true]", TERRACOTTA_BROWN); block(x, y + 1, z, "minecraft:mud_brick_wall[up=true]", TERRACOTTA_BROWN); block(x, y + 2, z, "minecraft:lantern[hanging=false]", LANTERN); }); }
            loose(kinds(1, 3, 4), false, 0, false); begin(land[0], land[1], 7); double[] m = moor(land, F.x, F.z); double tx = way[1][0] - way[0][0], tz = way[1][1] - way[0][1], tl = hypot(tx, tz); sign(land[0] + tx / tl * 4 - tz / tl * 2.4, land[1] + tz / tl * 4 + tx / tl * 2.4, F, "seed.landing");
            woods(() -> { forest(new String[]{"jungle", "oak", "bush"}, .014, Opt.o().where((x, z, c) -> { Grid.seg(x, z, way, n); double away = n.d; Grid.seg(x, z, new double[][]{{m[2] + m[0] * 40, m[3] + m[1] * 40}, F.P(0, 0)}, n); return away > 11 && n.d > 21 && !(Math.abs(F.U(x, z)) < 34 && F.V(x, z) > -22 && F.V(x, z) < 62) ? 1 : 0; }).lo(3)); forest("bush", .02, Opt.o().where((x, z, c) -> { Grid.seg(x, z, way, n); return n.d > 9 ? 1 : 0; }).lo(1).hi(2)); });
            label(m[2] + m[0] * 34, m[3] + m[1] * 34, "eye: deck", 3); label(F.X(0, 14), F.Z(0, 14), "aim: deck", 26); double[] a = F.P(3, -20), b = F.P(0, 20); label(a[0], a[1], "eye: court", FLOOR + 2); label(b[0], b[1], "aim: court", FLOOR + 14); a = F.P(5, 27); b = F.P(-3, 0); label(a[0], a[1], "eye: top", FLOOR + 19); label(b[0], b[1], "aim: top", FLOOR); a = F.P(-13, 24); b = F.P(-4, 30); label(a[0], a[1], "eye: granary", FLOOR + 18); label(b[0], b[1], "aim: granary", FLOOR + 21); a = F.P(9, 5); b = F.P(4, 13); label(a[0], a[1], "eye: fork", FLOOR + 4); label(b[0], b[1], "aim: fork", FLOOR + 9);
        }
        void done() {
            F.reach("bowls", 6, 0, -8, 2, 0); F.reach("hopper", 4, 18, 26, 2, 0); F.reach("granary door", -5, 18, 27, 1.6, 0); F.reach("upper fork", 2, Flume.step(15), 15, 2.5, 0); F.reach("lower fork", 8, Flume.step(7), 7, 2.5, 0);
            F.protect(-19, -5, -12, 19, 36, 45); look(Math.atan2(land[1] - focus[1], land[0] - focus[0]), 24, 14); pitch = 26; zoom = 1.3; finish();
        }
    }
}
