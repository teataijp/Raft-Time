package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 112 Bellows of the Sun. Two horns of black rock lean over the mouth of a brick wind tunnel. Three vanes turn at its far end behind shutters of old copper; over the vent lies the offering hall.
 * Local axes: u across, v into the tunnel (its mouth is v = 0, the horns stand before it), y from its floor.
 */
public final class BellowsOfTheSun implements Blueprint {
    private static final String PLAN = "48.234253 37.6476 24.2636 23.57 x2.474554"; private static final int FLOOR = 7;
    /** Centres of the three vanes, u and y; seeds mirror them and deal out the order of the shutters. */
    private static final int[][] VANE = {{-4, 3}, {0, 7}, {4, 4}};
    @Override public Volume build(long seed) { return new Work(seed); }

    private static final class Work extends TrialKit {
        final Sketch S; final Frame F; final double[] focus, land; final double[][] way; final int side, lie; double[] fall, out;
        Work(long seed) {
            super(362, 104, seed, 32); pal = "ash waste"; temp = .36; humid = -.5; relief = .5;
            int turn = (int) (hash(seed, 3, 112) * 4); S = new Sketch(PLAN, 312, seed, .07, hash(seed, 7, 41) < .5, turn * PI / 2); focus = S.spot("64"); land = S.spot("26");
            double ax = focus[0] - land[0], az = focus[1] - land[1]; int q = Math.abs(az) >= Math.abs(ax) ? az > 0 ? 0 : 2 : ax > 0 ? 3 : 1; Frame a = new Frame(focus[0], focus[1], FLOOR, q); F = new Frame(a.X(0, -18), a.Z(0, -18), FLOOR, q);
            side = hash(seed, 5, 112) < .5 ? 1 : -1; lie = (int) (hash(seed, 8, 112) * 3); double wx = F.X(0, -44) - land[0], wz = F.Z(0, -44) - land[1], bow = (hash(seed, 10, 112) - .5) * .4; way = new double[][]{land, {land[0] + wx * .5 - wz * bow, land[1] + wz * .5 + wx * bow}, F.P(0, -44), F.P(0, -2)};
            ground(); front(); tunnel(); vanes(); wheel(); hall(); horns(); cave(); approach(); done();
        }

        // ------------------------------------------------------------ the island
        double roof(double u, double v) { double w = Math.abs(u), e = Math.max(0, Math.max(-1 - v, v - 44)); return FLOOR + 27 - .5 * Math.max(0, w - 7) - .035 * w * w - 1.5 * e; }
        void ground() {
            double[] p = S.field(this), n = noise(16, seed + 1, 3), g = noise(56, seed + 2, 2), safe = free(way, 9); edit(safe, (a, x, z, c) -> { double u = Math.abs(F.U(x, z)), v = F.V(x, z); return Math.min(a, v > -46 && v < 54 ? sm(28, 40, u) : 1); }); fall = weather(p, safe, 1.1, 10 + r.integers(0, 7)); Line l = seg(way);
            double[] h = field((x, z, c) -> { double e = p[c]; if (e < 0) return Math.max(e * 7 - 1 + 1.5 * n[c], 3 - sea); if (e < .9) return .5 + (3 + 2 * g[c]) * e; double raw = 3.5 + (e - .9) * (lie == 1 ? 6.2 : 5) + 3 * n[c] + 8 * g[c], st = lie == 2 ? 9 : 6, t = raw / st, f = Math.floor(t); double crack = Math.abs(fbm(x / 30, z / 30, seed + 31, 2)); return Math.max(1.5, st * (f + sm(.25, .8, t - f)) + 1 - (crack < .035 && e > 1.4 ? 3 : 0)); });
            edit(h, (a, x, z, c) -> { double u = F.U(x, z), v = F.V(x, z), w = Math.abs(u); if (v >= -1) { double s = roof(u, v) + 2.2 * n[c]; return s > 0 ? Math.max(a, s) : a; } double open = 14 + .3 * -v + 2.5 * n[c], d = hypot(Math.max(0, w - open + 14), Math.max(0, -36 - v)) - 14 + 3.5 * fbm(x / 10, z / 10, seed + 63, 3); if (d < 0) return FLOOR; return d < 16 ? Math.max(Math.min(a, FLOOR + d * 1.7), d < 11 ? FLOOR * (1 - sm(1, 11, d)) : -99) : a; });
            edit(h, (a, x, z, c) -> { if (F.V(x, z) > -48) return a; double t = clip(l.t()[c], 0, 1), d = l.d()[c], want = 2.4 + (FLOOR - 2.4) * clip((t - .15) / .5, 0, 1) - Math.max(0, d - 4.5) * .8 + .4 * n[c]; if (d < 26) a = Math.min(a, want + 1.5 + Math.max(0, d - 8) * .9); return d < 13 && want > a ? want : a; });
            Line view = seg(new double[][]{{land[0] * 1.5 - F.X(0, -40) * .5, land[1] * 1.5 - F.Z(0, -40) * .5}, F.P(0, -40)}); edit(h, (a, x, z, c) -> { if (F.V(x, z) > -46) return a; double lid = 4 + 1.2 * n[c] + (FLOOR - 4) * sm(.5, .95, view.t()[c]) + Math.max(0, view.d()[c] - 21 - 5 * g[c]) * .8; return Math.min(a, lid); });
            double[] flank = S.spot(hash(seed, 13, 112) < .5 ? "23" : "76"), other = S.spot(hash(seed, 13, 112) < .5 ? "76" : "23"); double fd = Math.atan2(flank[1] - focus[1], flank[0] - focus[0]) + r.uniform(-.7, .7), fx = Math.cos(fd), fz = Math.sin(fd), broad = r.uniform(34, 48); double[] fine = noise(8, seed + 62, 2); double drift = r.uniform(0, 2 * PI);
            edit(h, (a, x, z, c) -> { if (a < 2 || Math.abs(F.U(x, z)) < 40 && F.V(x, z) > -56 && F.V(x, z) < 56 || l.d()[c] < 24) return a; double in = (x - flank[0]) * fx + (z - flank[1]) * fz + 7 * n[c] + 5 * fine[c] + 6 * g[c], al = Math.abs(-(x - flank[0]) * fz + (z - flank[1]) * fx) + 5 * n[c];
                if (al < broad && in > -8) { double e = sm(broad, broad * .82, al), foot = 9 - .16 * in + 4 * Math.max(0, fine[c]) + 5 * Math.max(0, n[c]); a = a + (Math.min(a, Math.max(2, foot)) - a) * e; } // everything seaward of one line is gone, a wall is left and blocks at its foot
                double ox = x - other[0], oz = z - other[1], lee = ox * Math.cos(drift) + oz * Math.sin(drift), over = -ox * Math.sin(drift) + oz * Math.cos(drift), d = hypot(lee > 0 ? lee * 1.5 : lee * .8, over / 1.4) + 9 * n[c] + .006 * over * over * (lee > 0 ? 1 : 0); if (d < 46) { double k = sm(46, 30, d), slope = 29 - .6 * Math.max(d, 4) + 3.5 * g[c] + 1.6 * Math.sin((lee + 6 * n[c]) / 3.1) * sm(2, -8, lee); a = a * (1 - k) + Math.max(Math.min(a, 6 + .3 * d), slope) * k; dune[c] = k; } return a; });
            ground(h); for (int i = 0; i < 9; i++) { double in = r.uniform(-9, 5), al = r.uniform(-fall[4], fall[4]), px = fall[0] + fall[2] * in - fall[3] * al, pz = fall[1] + fall[3] * in + fall[2] * al, R = r.uniform(1.6, 4); if (at(px, pz) < 1) ball(px, Math.max(at(px, pz), 2 - sea) + R * .4, pz, R, STONE, R * r.uniform(.8, 1.5)); }
            // lesser horns of the same rock elsewhere, bent the same way as if by the same wind
            double[][] spots = {S.spot("23"), S.spot("42"), S.spot("76"), S.spot("57"), S.spot("33")}; double wind = Math.atan2(F.Z(0, -1) - F.Z(0, 0), F.X(0, -1) - F.X(0, 0)) + r.uniform(-.3, .3); Near nw = new Near(); for (int i = 0; i < 11; i++) { double[] o = spots[i % 5]; double x = o[0] + r.uniform(-22, 22), z = o[1] + r.uniform(-22, 22), H = r.uniform(9, i < 5 ? 30 : 16), R = 1.6 + H * .13; Grid.seg(x, z, way, nw); if (at(x, z) < 1 || nw.d < 22 || Math.abs(F.U(x, z)) < 40 && F.V(x, z) > -56 && F.V(x, z) < 52) continue; horn(x, z, wind, H, R, STONE); }
            loose(kinds(1), false, 0, false); int[] f = floor(); double[] sl = slope(real(f)); N3 b = noise3(22, 9, 22, 2, 8);
            paint((c, Y, m) -> { if (m != STONE.id) return null; int y = Y - sea; if (Y < f[c] - 8 - 3 * sl[c]) return BASALT; double q = b.at(c, Y); if (Y == f[c]) { if (y < 1.5 + n[c]) return GRAVEL; if (dune[c] > .45 && sl[c] < 1.6) return GRAVEL; double hu = Math.abs(F.U(X[c], Z[c])), hv = F.V(X[c], Z[c]); double ash = hypot(hu / 27, (hv + 24) / 25) + .5 * n[c] + .45 * fbm(X[c] / 7, Z[c] / 7, seed + 64, 2); if (hv < -2 && ash < 1 && sl[c] < 1.3) return ash > .82 || n[c] > .34 ? GRAVEL : CLAY; if (sl[c] < 1.3) return n[c] > .28 ? TUFF : n[c] < -.4 ? DIRT : g[c] > .12 ? GRAVEL : BASALT; } double crack = Math.abs(fbm(X[c] / 30, Z[c] / 30, seed + 31, 2)); if (crack < .02 && y > 3 && p[c] > 1.4 && Y >= f[c] - 1 && l.d()[c] > 9 && !hull(c)) return MAGMA; return Math.floorMod((int) (y + 3 * g[c]), 11) == 0 ? TUFF : q > .22 ? BLACKSTONE : q < -.35 ? DEEPSLATE : BASALT; }); flood();
        }
        final double[] dune = new double[n2];
        boolean hull(int c) { double u = F.U(X[c], Z[c]), v = F.V(X[c], Z[c]); return Math.abs(u) < 34 && v > -52 && v < 50; }
        /** A horn that leans over in direction a and curls to a point. */
        void horn(double x, double z, double a, double H, double R, Mat m) { double y = at(x, z), ca = Math.cos(a), sa = Math.sin(a); double[][] p = new double[9][]; double[] q = new double[9]; for (int i = 0; i < 9; i++) { double t = i / 8., lean = H * .62 * Math.pow(t, 2.1); p[i] = new double[]{x + ca * lean, y - 3 + (H + 3) * Math.sin(t * 1.45) / Math.sin(1.45), z + sa * lean}; q[i] = Math.max(.9, R * (1 - .86 * t)); } tube(p, q, m); }

        // ------------------------------------------------------------ brick
        void b(double u, double y, double v, String s, Mat m) { F.block(u, y, v, "minecraft:" + s, m); }
        void step(double u, double y, double v, String kind, double du, double dv, boolean top) { b(u, y, v, kind + "_stairs[facing=" + F.dir(du, dv) + ",half=" + (top ? "top" : "bottom") + "]", BRICK_RED); }
        void brick(double u, double y, double v) { boolean baked = fbm((u + v) / 6, y / 3.5, seed + 65, 2) > .3; b(u, y, v, baked ? "red_nether_bricks" : "bricks", BRICK_RED); }
        /** Half the width of the tunnel at a height. */
        static double wide(double y) { return y <= 5 ? 7.5 : y > 11 ? -1 : 7.5 * Math.sqrt(Math.max(0, 1 - (y - 5) * (y - 5) / 42.)); }
        void front() {
            for (int u = -15; u <= 15; u++) for (int v = -12; v <= -1; v++) F.air(u, 0, v, u, 34, v);
            for (int u = -15; u <= 15; u++) for (int y = -3; y <= 27; y++) { double a = Math.abs(u), top = 27 - Math.floor(Math.max(0, a - 3) / 2) * 2.2; if (y > top) continue; for (int v = -2; v <= 0; v++) { if (a <= wide(y) && y >= 0) continue; boolean rim = wide(y) > 0 && a <= wide(y) + 1.6 && y >= 0 || y > top - 1.6; if (v == -2 && !rim && a < 13.5) { F.put(u, y, v, y < 0 ? BLACKSTONE : AIR); continue; } if (rim) b(u, y, v, "polished_blackstone_bricks", BRICK_BLACK); else brick(u, y, v); } }
            // the sun over the mouth: a disc and twelve rays
            for (int u = -9; u <= 9; u++) for (int y = 9; y <= 27; y++) { double dx = u, dy = y - 18, d = hypot(dx, dy), an = Math.atan2(dy, dx); if (d < 3.4) b(u, y, -1, d < 1.6 ? "shroomlight" : "yellow_terracotta", d < 1.6 ? SHROOMLIGHT : TERRACOTTA_YELLOW); else if (d < 4.6) b(u, y, -1, "waxed_cut_copper", COPPER); else if (d < 8.2 && Math.abs(Math.sin(an * 6)) < .42 - .03 * d && y > 12) b(u, y, -1, "yellow_terracotta", TERRACOTTA_YELLOW); }
            for (int s = -1; s <= 1; s += 2) { for (int y = 0; y <= 12; y++) { b(s * 11, y, -3, "polished_basalt[axis=y]", BASALT); b(s * 11, y, -2, "polished_blackstone_bricks", BRICK_BLACK); } b(s * 11, 13, -3, "chiseled_polished_blackstone", BRICK_BLACK); b(s * 11, 13, -2, "polished_blackstone", BRICK_BLACK); b(s * 11, 14, -3, "lantern[hanging=false]", LANTERN); }
        }
        void tunnel() {
            for (int v = -2; v <= 36; v++) for (int u = -10; u <= 10; u++) for (int y = -3; y <= 13; y++) { double a = Math.abs(u), w = wide(y); if (y >= 0 && a <= w) { F.put(u, y, v, AIR); continue; } if (v < 1) continue; if (y < 0) { if (y == -1) b(u, y, v, a < 1 ? "polished_blackstone" : (u + v) % 5 == 0 ? "polished_blackstone_bricks" : "mud_bricks", BRICK_BLACK); else F.put(u, y, v, BASALT); continue; } if (a > w + 2.8 && y > 5 && !(y > 11 && a < 6)) continue; boolean rib = v % 8 == 0; if (rib && a <= w + 1.8) b(u, y, v, "polished_blackstone_bricks", BRICK_BLACK); else brick(u, y, v); }
            for (int v = 8; v <= 24; v += 8) for (int s = -1; s <= 1; s += 2) { for (int y = 0; y <= 4; y++) b(s * 7, y, v, "polished_blackstone_bricks", BRICK_BLACK); step(s * 7, 5, v, "polished_blackstone_brick", s, 0, true); b(s * 6, 5, v, "polished_blackstone", BRICK_BLACK); b(s * 6, 4, v, "lantern[hanging=true]", LANTERN); }
            // three firing places, each a step higher than the last, and bands that count the distance
            for (int v = 3; v <= 6; v++) for (int u = -2; u <= 2; u++) b(u, -1, v, "waxed_cut_copper", COPPER); stand(-side * 5, 10, 1); stand(side * 5, 14, 2);
            for (int i = 0; i < 3; i++) for (int u = -7; u <= 7; u++) if (Math.abs(u) <= wide(0)) b(u, -1, 18 + 4 * i, i == 0 || u % (i + 2) != 0 ? "yellow_terracotta" : "polished_blackstone", TERRACOTTA_YELLOW);
            for (int u = -7; u <= 7; u++) if (Math.abs(u) > 1) { b(u, 0, 17, "polished_blackstone_brick_wall[up=true]", BRICK_BLACK); }
            // rack with the shrine's bow, by the first firing place
            b(-side * 6, 0, 4, "fletching_table", PLANKS); b(-side * 6, 1, 4, "chiseled_polished_blackstone", BRICK_BLACK); b(-side * 6, 0, 5, "barrel[facing=up,open=false]", PLANKS); F.hook("rack", -side * 6, 0, 4, 0); F.sign(-side * 5, 0, 2, 0, -1, "vane.trial");
        }
        void stand(int u0, int v0, int h) { for (int u = -2; u <= 2; u++) for (int v = -1; v <= 2; v++) { if (Math.abs(u0 + u) > 7) continue; for (int y = 0; y < h; y++) b(u0 + u, y, v0 + v, y == h - 1 ? "waxed_cut_copper" : "mud_bricks", COPPER); } for (int y = 0; y < h; y++) for (int u = -2; u <= 2; u++) if (Math.abs(u0 + u) <= 7) step(u0 + u, y, v0 - 2 - (h - 1 - y), "mud_brick", 0, 1, false); if (h > 1) for (int u = -2; u <= 2; u++) if (Math.abs(u0 + u) <= 7) b(u0 + u, 0, v0 - 2, "mud_bricks", BRICK_BLACK); }
        /** The far wall: three round vanes on axles, a frame round each, the shutters in the frames, a thick wall behind that stops what misses. */
        void vanes() {
            for (int u = -9; u <= 9; u++) for (int y = 0; y <= 12; y++) for (int v = 34; v <= 37; v++) if (v == 34 && Math.abs(u) <= 7.5) b(u, y, v, "deepslate_tiles", BRICK_DEEP); else F.put(u, y, v, BASALT);
            int[] turn = {0, 1, 2}; for (int i = 2; i > 0; i--) { int k = r.integers(0, i + 1), t = turn[i]; turn[i] = turn[k]; turn[k] = t; }
            for (int i = 0; i < 3; i++) { int u = VANE[i][0] * side, y = VANE[i][1];
                for (int a = -2; a <= 2; a++) for (int c = -2; c <= 2; c++) { int m = Math.max(Math.abs(a), Math.abs(c)); if (y + c < 0 || y + c > 10) continue; if (m == 2) { if (Math.abs(a) == 2 && Math.abs(c) == 2) { b(u + a, y + c, 33, "shroomlight", SHROOMLIGHT); continue; } b(u + a, y + c, 31, "polished_blackstone", BRICK_BLACK); b(u + a, y + c, 32, "polished_blackstone", BRICK_BLACK); b(u + a, y + c, 33, "polished_blackstone", BRICK_BLACK); } else { b(u + a, y + c, 32, m == 0 ? "target[power=0]" : Math.abs(a) + Math.abs(c) == 2 ? "yellow_terracotta" : "waxed_copper_block", m == 0 ? WOOL_RED : COPPER); F.put(u + a, y + c, 33, AIR); b(u + a, y + c, 31, "waxed_oxidized_cut_copper", VERDIGRIS); } }
                b(u, y, 33, "waxed_cut_copper", COPPER); F.hook("vane" + i, u, y, 32, turn[i]); F.span("shutter" + i, u - 1, y - 1, 31, u + 1, y + 1, 31); int ly = y + 3 <= 10 ? y + 3 : y - 3; b(u, ly, 33, "waxed_copper_bulb[lit=false,powered=false]", COPPER); F.hook("lamp" + i, u, ly, 33, i); }
        }
        /** The flywheel turns beside the lane behind an open grille; its bearings sit in basalt. */
        void wheel() {
            int s = side; for (int v = 18; v <= 30; v++) for (int k = 8; k <= 14; k++) for (int y = -1; y <= 11; y++) { boolean shell = k == 14 || v == 18 || v == 30 || y == -1 || y == 11; if (k <= 9 && !(k == 8 && y >= 1 && y <= 5 && v > 19 && v < 29)) { if (k == 9 && v > 18 && v < 30 && y >= 0 && y <= 10) F.put(s * k, y, v, AIR); continue; } if (shell) F.put(s * k, y, v, BASALT); else F.put(s * k, y, v, AIR); }
            for (int v = 20; v <= 28; v++) for (int y = 1; y <= 5; y++) b(s * 8, y, v, "iron_bars", IRON); int cy = 5, cv = 24; for (int v = -5; v <= 5; v++) for (int y = -5; y <= 5; y++) { double d = hypot(v, y); if (d < 5.3 && d > 4) b(s * 11, cy + y, cv + v, "waxed_cut_copper", COPPER); else if (d <= 4 && (v == 0 || y == 0 || Math.abs(v) == Math.abs(y))) b(s * 11, cy + y, cv + v, "waxed_oxidized_copper", VERDIGRIS); }
            for (int k = 0; k < 8; k++) { double a = k * PI / 4; int v = rint(4.6 * Math.cos(a)), y = rint(4.6 * Math.sin(a)); if (Math.abs(v) == 3) { v = 3 * Integer.signum(v); y = 3 * Integer.signum(y); } b(s * 11, cy + y, cv + v, "waxed_copper_bulb[lit=false,powered=false]", COPPER); F.hook("wheel" + k, s * 11, cy + y, cv + v, k); }
            for (int v = -4; v <= 4; v++) for (int y = -4; y <= 4; y++) if (Math.abs(v) == Math.abs(y)) { b(s * 11, cy + y, cv + v, blocks.getOrDefault(cell(F.X(s * 11, cv + v), F.Z(s * 11, cv + v)) * ny + cy + y + FLOOR + sea, "").contains("bulb") ? "waxed_copper_bulb[lit=false,powered=false]" : "waxed_oxidized_copper", VERDIGRIS); if (Math.abs(v) < 4 && v != 0) b(s * 11, cy + y, cv + v + Integer.signum(v), "waxed_oxidized_copper", VERDIGRIS); }
            for (int k = 9; k <= 13; k++) if (k != 11) b(s * k, cy, cv, "polished_basalt[axis=" + (Math.abs(F.c) == 1 ? "x" : "z") + "]", BASALT); for (int y = 0; y < cy; y++) { b(s * 9, y, cv, "polished_basalt[axis=y]", BASALT); b(s * 13, y, cv, "polished_basalt[axis=y]", BASALT); } for (int v : new int[]{20, 28}) b(s * 13, 10, v, "shroomlight", SHROOMLIGHT);
        }
        /** Offering hall over the vent: a stair in the left wall, a gate of shutters, the plinth. */
        void hall() {
            int s = -side; for (int v = 14; v <= 38; v++) for (int u = -8; u <= 8; u++) for (int y = 13; y <= 21; y++) { double a = Math.abs(u), w = y <= 17 ? 6.5 : 6.5 - (y - 17) * 1.7; if (y > 13 && a <= w && v > 14 && v < 38) F.put(u, y, v, AIR); else if (a <= w + 2.2 || y <= 17) { if (y == 13) b(u, y, v, a < 1 || a == 6 ? "polished_blackstone" : (u + v) % 4 == 0 ? "yellow_terracotta" : "bricks", BRICK_RED); else brick(u, y, v); } }
            for (int v = 17; v <= 35; v += 6) for (int e = -1; e <= 1; e += 2) { for (int y = 14; y <= 17; y++) b(e * 6, y, v, "polished_blackstone_bricks", BRICK_BLACK); b(e * 5, 17, v, "polished_blackstone", BRICK_BLACK); b(e * 5, 16, v, "lantern[hanging=true]", LANTERN); }
            for (int k = 0; k <= 14; k++) { int v = 7 + k; for (int u = 8; u <= 13; u++) for (int y = Math.max(-1, k - 2); y <= k + 5; y++) { boolean in = u >= 10 && u <= 11 && y >= k && y <= k + 3; if (in) F.put(s * u, y, v, AIR); else if (u > 8 || y > 12) brick(s * u, y, v); } for (int u = 10; u <= 11; u++) step(s * u, k - 1, v, "brick", 0, 1, false); if (k % 5 == 2) b(s * 12, k + 2, v, "shroomlight", SHROOMLIGHT); }
            for (int v = 5; v <= 6; v++) for (int u = 8; u <= 13; u++) for (int y = -1; y <= 4; y++) if (u <= 11 && y >= 0 && y <= 2) F.put(s * u, y, v, AIR); else brick(s * u, y, v); for (int u = 9; u <= 13; u++) for (int y = 0; y <= 4; y++) brick(s * u, y, 4); for (int v = 22; v <= 24; v++) for (int u = 7; u <= 13; u++) for (int y = 13; y <= 18; y++) if (u <= 11 && y >= 14 && y <= 16 && v < 24) F.put(s * u, y, v, AIR); else brick(s * u, y, v);
            for (int u = -7; u <= 7; u++) for (int y = 14; y <= 21; y++) if (Math.abs(u) <= (y <= 17 ? 6.5 : 6.5 - (y - 17) * 1.7)) { if (Math.abs(u) <= 2 && y <= 17) b(u, y, 29, "waxed_weathered_cut_copper", VERDIGRIS); else if (Math.abs(u) == 3 || y == 18 && Math.abs(u) < 3) b(u, y, 29, "polished_blackstone_bricks", BRICK_BLACK); else brick(u, y, 29); } F.span("door", -2, 14, 29, 2, 17, 29); b(0, 19, 28, "yellow_terracotta", TERRACOTTA_YELLOW);
            b(0, 14, 34, "chiseled_polished_blackstone", BRICK_BLACK); for (int e = -1; e <= 1; e += 2) { step(e, 14, 34, "polished_blackstone_brick", -e, 0, false); b(e * 4, 14, 36, "polished_blackstone", BRICK_BLACK); b(e * 4, 15, 36, "lantern[hanging=false]", LANTERN); } step(0, 14, 33, "polished_blackstone_brick", 0, 1, false); F.hook("reward", 0, 15, 34, 0); F.hook("reward2", 3, 14, 32, 0); b(0, 17, 38, "shroomlight", SHROOMLIGHT); for (int e = -1; e <= 1; e += 2) for (int v : new int[]{20, 26}) b(e * 3, 13, v, "shroomlight", SHROOMLIGHT); F.sign(4, 14, 26, 0, -1, "vane.secret");
        }
        void cave() {
            double[] a = F.P(side * 8, 10); double[][] t = cleft(a[0], a[1], F.X(side, 0) - F.X(0, 0), F.Z(side, 0) - F.Z(0, 0), FLOOR, 1.8, BASALT); F.air(side * 8, 0, 9, side * 9, 2, 11); for (int v = 9; v <= 11; v++) for (int k = 7; k <= 9; k++) b(side * k, -1, v, "mud_bricks", BRICK_BLACK); out = t[8]; double hx = t[4][0], hz = t[4][2]; ball(hx, FLOOR + 1.6, hz, 3.6, null, 2.6); int c = cell(hx, hz); for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) { set(c + j * nx + i, FLOOR - 1 + sea, BLACKSTONE); for (int y = 0; y < 2; y++) set(c + j * nx + i, FLOOR + y + sea, AIR); } chest(X[c], FLOOR, Z[c], "secret"); secret(X[c], FLOOR, Z[c]); built(() -> block(X[c] + 2, FLOOR, Z[c], "minecraft:shroomlight", SHROOMLIGHT)); reach("smoke hole", X[c], FLOOR, Z[c], 2.5, 0);
        }
        /** The two great horns: broad feet beside the mouth, tips far out over the court. */
        void horns() {
            for (int s = -1; s <= 1; s += 2) { double k = 1 + .12 * (hash(seed, s, 77) - .5); double[][] q = {{s * 22, -8, 2}, {s * 22, 6, 0}, {s * 25, 20, -5}, {s * 27, 33, -13}, {s * 24, 44 * k, -24}, {s * 17, 52 * k, -36}, {s * 11, 55 * k, -43}}; double[] R = {9.5, 9, 7.6, 6.2, 4.6, 2.8, 1.1}; double[][] p = new double[7][]; for (int i = 0; i < 7; i++) p[i] = new double[]{F.X(q[i][0], q[i][2]), FLOOR + q[i][1], F.Z(q[i][0], q[i][2])}; tube(p, R, OBSIDIAN, false); }
            // the horn rock in rings, wound with a vein that glows a little
            for (int c = 0; c < n2; c++) for (int Y = 1; Y < ny; Y++) if (v[c * ny + Y] == OBSIDIAN.id) { int y = Y - sea; double w = y + 2.2 * Math.sin((X[c] + Z[c]) / 5) + .3 * F.V(X[c], Z[c]); set(c, Y, Math.floorMod((int) Math.floor(w), 9) == 0 ? hash(c, y, seed) < .3 && y > FLOOR + 6 ? MAGMA : CALCITE : Math.floorMod((int) Math.floor(w), 9) < 6 ? BLACKSTONE : OBSIDIAN); }
        }

        // ------------------------------------------------------------ the way there
        void approach() {
            int[] f = floor(); Near n = new Near(); built(() -> { for (int c = 0; c < n2; c++) { double u = F.U(X[c], Z[c]), v = F.V(X[c], Z[c]); if (f[c] < sea || f[c] >= sea + FLOOR + 2 || v > -3) continue; Grid.seg(X[c], Z[c], way, n); double k = hash(c, 2, seed), e = n.d + .9 * fbm(X[c] / 4, Z[c] / 4, seed + 77, 2); if (e < 1.9) block(c, f[c], k < .4 ? "minecraft:bricks" : k < .75 ? "minecraft:polished_blackstone_bricks" : "minecraft:cracked_polished_blackstone_bricks", BRICK_RED);
                else if (v > -40) { double a = Math.atan2(v + 1, u), d = hypot(u, v + 1); if (d > 8 && d < 26 && Math.abs(Math.sin(a * 6)) < .13) block(c, f[c], "minecraft:yellow_terracotta", TERRACOTTA_YELLOW); } } });
            for (int i = 0; i < 12; i++) { double t = (i / 2 + .5) / 6; int e = i % 2 * 2 - 1; double[] a = t < .5 ? way[0] : way[1], c = t < .5 ? way[1] : way[2]; double w = (t % .5) * 2, dx = c[0] - a[0], dz = c[1] - a[1], q = hypot(dx, dz), x = a[0] + dx * w - dz / q * 3.7 * e, z = a[1] + dz * w + dx / q * 3.7 * e; int y = at(x, z); if (y < 1 || y > FLOOR + 3) continue; built(() -> { block(x, y, z, "minecraft:polished_blackstone_brick_wall[up=true]", BRICK_BLACK); block(x, y + 1, z, "minecraft:polished_blackstone_brick_wall[up=true]", BRICK_BLACK); block(x, y + 2, z, "minecraft:lantern[hanging=false]", LANTERN); }); }
            loose(kinds(1, 3, 4), false, 0, false); begin(land[0], land[1], 7); double[] m = moor(land, F.x, F.z); double tx = way[1][0] - way[0][0], tz = way[1][1] - way[0][1], tl = hypot(tx, tz); sign(land[0] + tx / tl * 4 - tz / tl * 2.4, land[1] + tz / tl * 4 + tx / tl * 2.4, F, "vane.landing");
            woods(() -> { forest("dead", .0014, Opt.o().where((x, z, c) -> { Grid.seg(x, z, way, n); return n.d > 14 && !hull(c) ? 1 : 0; }).lo(3)); });
            label(m[2] + m[0] * 36, m[3] + m[1] * 36, "eye: deck", 3); label(F.X(0, -12), F.Z(0, -12), "aim: deck", 30); double[] a = F.P(2, -46), b = F.P(0, 0); label(a[0], a[1], "eye: court", FLOOR + 1); label(b[0], b[1], "aim: court", FLOOR + 22); a = F.P(side * 1, 5); b = F.P(0, 32); label(a[0], a[1], "eye: lane", FLOOR); label(b[0], b[1], "aim: lane", FLOOR + 5); a = F.P(-side * 4, 20); b = F.P(side * 11, 24); label(a[0], a[1], "eye: wheel", FLOOR); label(b[0], b[1], "aim: wheel", FLOOR + 4); a = F.P(2, 18); b = F.P(0, 30); label(a[0], a[1], "eye: hall", FLOOR + 14); label(b[0], b[1], "aim: hall", FLOOR + 17);
        }
        void done() {
            F.reach("first stand", 0, 0, 5, 1.6, 0); F.reach("second stand", -side * 5, 1, 10, 1.6, 0); F.reach("third stand", side * 5, 2, 14, 1.6, 0); F.reach("offering hall", 0, 14, 26, 2, 0); reach("smoke way", out[0], FLOOR - 1, out[2], 5, 0);
            F.protect(-17, -4, -13, 17, 30, 40); look(Math.atan2(land[1] - focus[1], land[0] - focus[0]), 22, 16); pitch = 24; zoom = 1.35; finish();
        }
    }
}
