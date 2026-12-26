package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 108 Prism Chapel. A ridge of blue ice roofs a chapel of dark slate. A shaft cut through the ridge feeds a lamp sealed over the door, and three mirrors carry its beam into a stone eye.
 * Local axes of the chapel: u across, v from the door (0) to the eye (26), y from its floor. The light path is drawn first and proven with the same Light the game plays by; piers and arches stand clear of it.
 */
public final class PrismChapel implements Blueprint {
    private static final String PLAN = "37.244352 26.5365 23.3676 14.72", TILE = "minecraft:deepslate_tiles", POLISH = "minecraft:polished_deepslate";
    private static final int FLOOR = 5, BEAM = 3, EYE = 26;
    /** Tested light paths, as (u, v) of the three mirrors on the right hand side; every one is used mirrored too. All cross the arcade in its two open bays, v 6..12 and 14..20. */
    private static final int[][][] PATHS = {{{0, 3}, {10, 13}, {0, 23}}, {{0, 8}, {10, 8}, {0, 18}}, {{0, 8}, {10, 18}, {0, 18}}, {{0, 2}, {10, 12}, {0, 22}}, {{0, 9}, {10, 9}, {0, 19}}, {{0, 9}, {10, 19}, {0, 19}}};

    @Override public Volume build(long seed) { return new Work(seed); }

    private static final class Work extends TrialKit {
        final Sketch S; final Frame F; final double[] focus, land; final int side; final int[][] path; final int lie, court; double[][] way;
        Work(long seed) {
            super(190, 104, seed, 32); pal = "glacier"; temp = -.95; humid = .1; relief = .8; light = "cold";
            int turn = (int) (hash(seed, 3, 108) * 4); S = new Sketch(PLAN, 142, seed, .085, hash(seed, 7, 41) < .5, turn * PI / 2); focus = S.spot("53"); land = S.spot("36");
            double ax = focus[0] - land[0], az = focus[1] - land[1]; int q = Math.abs(az) >= Math.abs(ax) ? az > 0 ? 0 : 2 : ax > 0 ? 3 : 1; Frame a = new Frame(focus[0], focus[1], FLOOR, q); F = new Frame(a.X(0, -13), a.Z(0, -13), FLOOR, q);
            side = hash(seed, 5, 108) < .5 ? 1 : -1; path = PATHS[(int) (hash(seed, 6, 108) * PATHS.length)]; lie = (int) (hash(seed, 8, 108) * 4); court = (int) (hash(seed, 9, 108) * 3);
            double wx = F.X(0, -27) - land[0], wz = F.Z(0, -27) - land[1], bow = (court - 1) * (.16 + .16 * hash(seed, 10, 108)); way = new double[][]{land, {land[0] + wx * .5 - wz * bow, land[1] + wz * .5 + wx * bow}, F.P(0, -24), F.P(0, -14), F.P(0, -10)};
            ridge(); front(); hall(); aisles(); lampRoom(); eye(); puzzle(); loose(kinds(1, 3, 4), false, 0, false); approach(); done();
        }

        // ------------------------------------------------------------ the island
        /** How high the ice must stand over the chapel. */
        double roof(double u, double v) { double e = Math.max(0, Math.max(-7 - v, v - 33)); return 37 - 1.05 * Math.abs(u) - 1.6 * e - .012 * u * u; }
        void ridge() {
            double[] p = coastline(), n = noise(16, seed + 1, 3); double[][] spine = {S.spot("24"), S.spot("43"), S.spot("52")}; Line back = seg(spine); long k = seed * 13 + 5; int[] mid = new int[n2];
            double[] h = field((x, z, c) -> {
                double e = p[c]; if (ice != null && ice[c]) return e < .31 ? 1 : 2; if (e < 0) return Math.max(e * 6.5 - 1.2 + 1.5 * n[c], 3 - sea);
                double soft = e < 1.1 ? .6 + (3.4 + 2.2 * n[c]) * e : 4.3 + 2.2 * n[c] * sm(1.6, 1.1, e) + (e - 1.1) * 5.7;
                // the ice stands in leaning columns: every cell takes the height of its own middle
                double s = 6.5, gx = Math.floor(x / s), gz = Math.floor(z / s), b = 1e9, bx = 0, bz = 0; for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) { double cx = (gx + i + .15 + .7 * hash((long) gx + i, (long) gz + j, k)) * s, cz = (gz + j + .15 + .7 * hash((long) gx + i, (long) gz + j, k + 1)) * s, d = hypot(x - cx, z - cz); if (d < b) { b = d; bx = cx; bz = cz; } }
                mid[c] = cell(bx, bz); double m = S.at(bx, bz), tall = 4.3 + (Math.max(m, 1.1) - 1.1) * 5.9 + 3.6 * (hash(Math.round(bx * 7), Math.round(bz * 7), k + 2) - .5) + .28 * (x - bx) * (hash(Math.round(bx * 7), 3, k) - .5); tall = 4.3 + (tall - 4.3) * profile(back.t()[mid[c]]); double w = sm(1.1, 2.2, e); return soft * (1 - w) + tall * w + (1 - w) * .8 * n[c];
            });
            edit(h, (a, x, z, c) -> { double u = F.U(x, z), v = F.V(x, z), r = roof(u, v) + 2.2 * n[c]; if (v > -8 && r > a && r > 0) a = r;
                // the court before the door, open to the sea
                double wide = 9 + Math.max(0, -8 - v) * .45; if (v <= -7 && v > -46) { double lid = FLOOR + Math.max(0, Math.min(Math.abs(u), Math.abs(F.U(X[mid[c]], Z[mid[c]])) + 1) - wide) * 2.1; if (Math.abs(u) < wide + 9) a = Math.min(a, lid); } return a; });
            edit(h, (a, x, z, c) -> { if (F.V(x, z) > -10 || a < 0) return a; double u = F.U(X[mid[c]], Z[mid[c]]), v = F.V(X[mid[c]], Z[mid[c]]), cap = FLOOR + 1 + Math.max(0, Math.abs(u) - 13 - (v > -24 ? 0 : 5)) * (v > -24 ? .8 : .34) + 1.6 * n[c]; return a > cap ? cap + Math.min(3, (a - cap) * .12) : a; });
            // from the landing to the court there is always dry ground
            Line l = seg(way), sight = seg(new double[][]{{land[0] * 1.6 - F.X(0, -10) * .6, land[1] * 1.6 - F.Z(0, -10) * .6}, F.P(0, -10)});
            edit(h, (a, x, z, c) -> { if (F.V(x, z) > -10 || a < 0) return a; double cap = FLOOR + 1 + Math.max(0, sight.d()[mid[c]] - 13) * .75 + n[c]; return a > cap ? cap + Math.min(2, (a - cap) * .08) : a; });
            edit(h, (a, x, z, c) -> { double t = clip(l.t()[c], 0, 1), want = 2.4 + (FLOOR - 2.4) * sm(.25, .85, t) - Math.max(0, l.d()[c] - 4.5) * .8 + .5 * n[c]; return l.d()[c] < 14 && want > a ? want : a; });
            edit(h, (a, x, z, c) -> { double u = F.U(x, z), v = F.V(x, z); if (Math.abs(u) < 9 && v > -20 && v <= -7) return FLOOR; return a; });
            ground(h); shards(); loose(kinds(1), false, 0, false); int[] f = floor(); double[] sl = slope(real(f)); N3 b = noise3(26, 9, 26, 2, 8);
            paint((c, Y, m) -> { if (m != STONE.id) return null; int y = Y - sea; double e = p[c], low = 3.5 + 2.5 * n[c]; boolean hull = inHull(c); if (!ice[c] && !hull && (e < 1.05 && y < low + 2 + (Y == f[c] ? 9 : 0) || y < low)) return Y == f[c] && y > 1 + 1.4 * n[c] && sl[c] < 1.3 ? SNOW : y > -3 && y < 2 && e < .8 ? GRAVEL : (Math.floorMod((int) (y + 3 * n[c]), 9) < 3 ? TUFF : DEEPSLATE);
                if (y < low && !ice[c]) return Math.floorMod(y, 7) < 2 ? TUFF : DEEPSLATE; if (Y == f[c] && sl[c] < 1.25) return SNOW; if (ice[c] && y > -4) return Y == f[c] && hash(c, 3, seed) < .55 ? SNOW : y > -2 ? PACKED_ICE : BLUE_ICE; double q = b.at(c, Y) + .13 * Math.sin((y + .5 * X[c] + .3 * Z[c]) / 3.2); return q > .02 ? BLUE_ICE : PACKED_ICE; });
            flood();
        }
        /** Four ways the ridge can lie, from its far end (0) to the chapel (1): a wall that climbs to the chapel, a high head by the sea, a saddle between two, steps broken off to the water. */
        double profile(double t) { t = clip(t, 0, 1); return switch (lie) { case 0 -> .42 + .72 * t; case 1 -> 1.3 - .75 * sm(.15, .6, t) + .35 * sm(.65, 1, t); case 2 -> .45 + .75 * Math.exp(-Math.pow((t - .18) / .15, 2)) + .6 * sm(.6, .95, t); default -> t < .25 ? .3 : t < .5 ? .62 : t < .72 ? .92 : 1.12; }; }
        /** The plan's outline is only a rule of thumb: here the sea has been at it. Bays, narrow notches, one corner that broke off, and floes that crack away from the low end. */
        double[] coastline() {
            double[] p = S.field(this), wide = noise(34, seed + 21, 2), fine = noise(9, seed + 22, 3); double[][] low = S.line("3676"); Line lw = seg(way), sp = seg(low);
            double[] safe = field((x, z, c) -> { double u = F.U(x, z), v = F.V(x, z), hull = v > -26 && v < 42 ? sm(17, 27, Math.abs(u)) : 1; return hull * sm(7, 13, lw.d()[c]); });
            edit(p, (e, x, z, c) -> e + safe[c] * (1.25 * wide[c] + .5 * fine[c]) * sm(2.6, .6, Math.abs(e)));
            int[] edge = cells((x, z, c) -> Math.abs(p[c]) < .12 && safe[c] > .8); if (edge.length == 0) return p; double[] g = p.clone(); double[] gx = gradX(g), gz = gradZ(g);
            for (int i = 0, m = 6 + r.integers(0, 5); i < m; i++) { int c = edge[r.integers(edge.length)]; double L = hypot(gx[c], gz[c]) + 1e-6, a = Math.atan2(gz[c] / L, gx[c] / L) + r.uniform(-.6, .6), len = r.uniform(7, 17), rad = r.uniform(1.6, 3.8), x0 = X[c] - 5 * Math.cos(a), z0 = Z[c] - 5 * Math.sin(a); double[][] cut = {{x0, z0}, {x0 + Math.cos(a) * (len + 5), z0 + Math.sin(a) * (len + 5)}}; Near q = new Near();
                edit(p, (e, x, z, d) -> { if (hypot(x - x0, z - z0) > 40 || safe[d] < .3) return e; Grid.seg(x, z, cut, q); double wd = rad * (1.25 - .85 * q.t); return q.d < wd + 1.6 ? Math.min(e, -.55 + .7 * Math.max(0, q.d - wd) + (1 - safe[d]) * 2) : e; }); }
            // the corner that went into the sea: a straight break and its rubble
            int b = edge[r.integers(edge.length)]; double L = hypot(gx[b], gz[b]) + 1e-6, nx0 = gx[b] / L, nz0 = gz[b] / L, deep = r.uniform(7, 13), half = r.uniform(12, 20); fall = new double[]{X[b], Z[b], nx0, nz0, half};
            edit(p, (e, x, z, c) -> { double in = (x - X[b]) * nx0 + (z - Z[b]) * nz0, al = -(x - X[b]) * nz0 + (z - Z[b]) * nx0; return Math.abs(al + 1.5 * fine[c]) < half && in + .35 * al * (hash(seed, 4, 9) - .5) < deep && in > -30 && safe[c] > .5 ? Math.min(e, -.5 + .12 * Math.min(0, in - deep)) : e; });
            // floes: plates at the open end of the low spur, parted by black water
            double[] end = sp.t()[cell(land[0], land[1])] < .5 ? low[1] : low[0], from = end == low[1] ? low[0] : low[1]; double R = r.uniform(17, 25), sz = r.uniform(6.5, 9), dx = end[0] - from[0], dz = end[1] - from[1], D = hypot(dx, dz) + 1e-6, cx = end[0] + dx / D * 7, cz = end[1] + dz / D * 7; long k = seed * 7 + 91; ice = new boolean[n2];
            edit(p, (e, x, z, c) -> { double d = hypot(x - cx, z - cz) + 3 * fine[c]; if (d > R || safe[c] < .9) return e; double qx = Math.floor(x / sz), qz = Math.floor(z / sz), b1 = 1e9, b2 = 1e9; long id = 0; for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) { double h1 = hash((long) qx + i, (long) qz + j, k), h2 = hash((long) qx + i, (long) qz + j, k + 1), t = hypot(x - (qx + i + h1) * sz, z - (qz + j + h2) * sz); if (t < b1) { b2 = b1; b1 = t; id = Math.round((h1 * 91 + h2) * 1e4); } else b2 = Math.min(b2, t); }
                boolean gone = hash(id, 5, k) < .12 + .5 * sm(R * .55, R, d); if (gone || b2 - b1 < 1 + 1.6 * d / R) return Math.min(e, -.7); ice[c] = true; return .16 + .3 * hash(id, 6, k); });
            return p;
        }
        boolean[] ice; double[] fall;
        boolean inHull(int c) { double u = F.U(X[c], Z[c]), v = F.V(X[c], Z[c]); return v > -9 && v < 40 && Math.abs(u) < 24; }
        /** A six sided splinter of ice that leans. head: 0 a point, 1 broken off flat, 2 sheared at a slant, 3 a chisel. */
        void shard(double x, double z, double y0, double len, double R, double a, double lean, int head) {
            double lx = Math.cos(a) * lean, lz = Math.sin(a) * lean, tip = len * (head == 0 ? .34 : .14), rot = hash((long) x, (long) z, seed) * 2, ca = Math.cos(rot + a), sa = Math.sin(rot + a), top = head == 0 ? len : len * (.68 + .14 * hash((long) x, (long) z, seed + 3)), rough = seed + 77;
            sdf((X, y, Z) -> { double t = y - y0, u = X - x - lx * t, v = Z - z - lz * t, s = u * ca + v * sa, o = -u * sa + v * ca, lid = switch (head) { case 1 -> top + 1.6 * fbm(X / 3, Z / 3, (long) rough, 2); case 2 -> top + 1.5 * s; case 3 -> top + 2.4 * R - 2.6 * Math.abs(o); default -> len; }; if (t > lid) return 9;
                double r = R * (head == 0 && t > len - tip ? (len - t) / tip : .8 + .22 * (1 - t / len)), d = 0; for (int i = 0; i < 3; i++) d = Math.max(d, Math.abs(u * Math.cos(rot + i * PI / 3) + v * Math.sin(rot + i * PI / 3))); return d - r; }, STONE,
                x + Math.min(0, lx * len) - R - 2, x + Math.max(0, lx * len) + R + 2, y0, y0 + len + 9, z + Math.min(0, lz * len) - R - 2, z + Math.max(0, lz * len) + R + 2, false);
        }
        int head() { double q = r.random(); return q < .3 ? 0 : q < .52 ? 1 : q < .8 ? 2 : 3; }
        void shards() {
            double[][] a = S.line("2443"), b = S.line("4352"), e = S.line("5365"); double[] nd = S.spot("72");
            // two to four groups, each one tall mast among shorter ones that lean away from it; where they stand is what tells one chapel from the next
            int groups = r.integers(2, 5); double off = r.random(); for (int g = 0; g < groups; g++) { double w = (g + off) / groups * 3; double[][] l = w < 1 ? a : w < 2 ? b : e; w %= 1; double x = l[0][0] + (l[1][0] - l[0][0]) * w + r.uniform(-8, 8), z = l[0][1] + (l[1][1] - l[0][1]) * w + r.uniform(-8, 8); int n = r.integers(2, 6); double tall = r.uniform(24, 40);
                for (int i = 0; i < n; i++) { double an = r.uniform(0, 2 * PI), d = i == 0 ? 0 : r.uniform(4, 9), sx = x + d * Math.cos(an), sz = z + d * Math.sin(an), v = F.V(sx, sz), u = F.U(sx, sz); if (v < 0 && v > -48 && Math.abs(u) < 20) continue; double len = i == 0 ? tall : tall * r.uniform(.45, .8); shard(sx, sz, at(sx, sz) - 13, len, i == 0 ? r.uniform(4, 6.4) : r.uniform(2, 4.2), an, i == 0 ? r.uniform(.02, .14) : r.uniform(.12, .42), head()); } }
            // rubble under the broken corner
            for (int i = 0; i < 9; i++) { double in = r.uniform(-9, 5), al = r.uniform(-fall[4], fall[4]), x = fall[0] + fall[2] * in - fall[3] * al, z = fall[1] + fall[3] * in + fall[2] * al; if (at(x, z) < 1) shard(x, z, Math.max(at(x, z), 3 - sea) - 2, 6 + Math.max(0, -at(x, z)) + r.uniform(0, 5), r.uniform(1.4, 3.4), r.uniform(0, 6.28), r.uniform(.1, .5), 1 + r.integers(0, 3)); }
            // two horns over the gable: what a helmsman steers by
            for (int s = -1; s <= 1; s += 2) shard(F.X(s * 12, 0), F.Z(s * 12, 0), 14, 40, 4.6, Math.atan2(F.Z(s * 12, 0) - F.Z(0, 0), F.X(s * 12, 0) - F.X(0, 0)), .16, s == side ? 0 : 2);
            double[][] spur = S.line("3676"), line = {land, way[1], F.P(0, -10)}; Near q = new Near(); for (int i = 0; i < 26; i++) { double t = r.uniform(-.15, 1.1), x = spur[0][0] + (spur[1][0] - spur[0][0]) * t + r.uniform(-15, 15), z = spur[0][1] + (spur[1][1] - spur[0][1]) * t + r.uniform(-15, 15), an = r.uniform(0, 6.28), len = r.uniform(5, 13); Grid.seg(x, z, line, q); int g = at(x, z); if (g < 1 || q.d < 9 || F.V(x, z) > -14 || q.d < 20 && len > 8) continue; shard(x, z, g - 4, len + 4, .9 + len * .13, an, r.uniform(.1, .5), head()); if (i % 2 == 0) shard(x + 2.5 * Math.cos(an + 2), z + 2.5 * Math.sin(an + 2), g - 4, len * .6 + 4, 1.1, an + 1.6, .4, 1); }
            shard(nd[0], nd[1], -6, r.uniform(34, 42), 6, r.uniform(0, 6.28), .1, head()); shard(nd[0] + 5, nd[1] + 4, -6, 20, 3.6, r.uniform(0, 6.28), .25, 2);
        }

        // ------------------------------------------------------------ slate
        void tile(double u, double y, double v) { F.block(u, y, v, TILE, BRICK_DEEP); }
        void slate(double u0, double y0, double v0, double u1, double y1, double v1) { for (double u = u0; u <= u1; u++) for (double v = v0; v <= v1; v++) for (double y = y0; y <= y1; y++) tile(u, y, v); }
        void polish(double u, double y, double v) { F.block(u, y, v, POLISH, DEEPSLATE); }
        void stair(double u, double y, double v, String kind, double du, double dv, boolean top) { F.block(u, y, v, "minecraft:" + kind + "_stairs[facing=" + F.dir(du, dv) + ",half=" + (top ? "top" : "bottom") + "]", BRICK_DEEP); }
        /** Half the width of the nave at a height: upright to 6, then a pointed vault up to 15. */
        static double nave(double y) { return y <= 6 ? 6.5 : 6.5 * (1 - Math.pow((y - 6) / 9, 1.75)); }

        void front() {
            F.air(-9, 0, -20, 9, 30, -9);
            // the gable, two blocks thick, slate set into the ice
            for (int v = -8; v <= -6; v++) for (int u = -11; u <= 11; u++) for (int y = -2; y <= 21; y++) { double w = y <= 8 ? 9.5 : 9.5 * Math.pow(Math.max(0, 1 - (y - 8) / 13.), .8), a = Math.abs(u); if (a > w + (v == -8 ? 0 : 1)) { if (v == -8 && y >= 0) F.put(u, y, v, AIR); continue; }
                if (v == -8 && a > w - 1.2 && y > 0) polish(u, y, v); else tile(u, y, v); }
            // buttresses with a splinter on top
            for (int s = -1; s <= 1; s += 2) { slate(s * 11 - 1, -3, -10, s * 11 + 1, 9, -7); for (int y = 0; y < 10; y += 3) for (int k = -1; k <= 1; k++) polish(s * 11 + k, y, -10); for (int k = -1; k <= 1; k++) stair(s * 11 + k, 10, -10, "deepslate_tile", 0, 1, false); slate(s * 11 - 1, 10, -9, s * 11 + 1, 10, -7);
                F.box(s * 11, 11, -8, s * 11, 15, -8, BLUE_ICE); F.box(s * 11, 11, -9, s * 11, 13, -9, BLUE_ICE); F.put(s * 11 - 1, 11, -8, PACKED_ICE); F.put(s * 11 + 1, 11, -8, PACKED_ICE); F.put(s * 11 + 1, 12, -8, PACKED_ICE); }
            // three orders of the door, stepping in
            for (int y = 0; y <= 6; y++) for (int u = -3; u <= 3; u++) { int a = Math.abs(u); if (a <= (y <= 3 ? 2 : 5 - y)) F.put(u, y, -8, AIR); else if (a <= (y <= 3 ? 3 : 6 - y)) polish(u, y, -8); if (a <= (y <= 2 ? 1 : 3 - y)) F.put(u, y, -7, AIR); else if (a <= 2 && y <= 3) polish(u, y, -7); }
            F.air(-1, 0, -6, 1, 2, -1); for (int s = -1; s <= 1; s += 2) { stair(s * 2, 4, -8, "polished_deepslate", s, 0, true); stair(s, 5, -8, "polished_deepslate", s, 0, true); stair(s, 3, -7, "polished_deepslate", s, 0, true);
                for (int y = 0; y <= 14; y++) if (y < 8) polish(s * 7, y, -9); stair(s * 7, 8, -9, "polished_deepslate", 0, 1, false); F.block(s * 5, 4, -9, "minecraft:soul_wall_torch[facing=" + F.dir(0, -1) + "]", SOUL_FIRE); }
            for (int v = -8; v <= -1; v++) for (int u = -4; u <= 4; u++) if (v < -6 || Math.abs(u) < 2) F.block(u, -1, v, Math.abs(u) < 2 ? "minecraft:polished_tuff" : TILE, TUFF);
            for (int u = -4; u <= 4; u++) for (int v = -10; v <= -9; v++) F.block(u, -1, v, POLISH, DEEPSLATE);
            // the lens: a round window with a ring of old copper, the lamp behind it
            for (int u = -5; u <= 5; u++) for (int y = 5; y <= 15; y++) { double d = hypot(u, y - 10); if (d < 3.6) { F.put(u, y, -8, AIR); F.block(u, y, -7, u == 0 || y == 10 ? "minecraft:waxed_oxidized_cut_copper" : "minecraft:light_blue_stained_glass", u == 0 || y == 10 ? VERDIGRIS : GLASS_BLUE); F.put(u, y, -6, SEA_LANTERN); } else if (d < 4.7) F.block(u, y, -8, "minecraft:waxed_oxidized_cut_copper", VERDIGRIS); }
        }

        void hall() {
            // hollow, a little wider between the ribs, with the ice itself for a ceiling
            for (int v = 0; v <= 24; v++) for (int u = -8; u <= 8; u++) for (int y = 0; y <= 16; y++) if (Math.abs(u) <= nave(y) + (y > 6 ? .7 : 0) && y < 16) F.put(u, y, v, AIR);
            slate(-13, -3, -1, 13, -1, 27); for (int s = -1; s <= 1; s += 2) slate(s * 7, 0, -1, s * 7, 6, 25);
            slate(-7, 0, -1, 7, 6, -1); F.air(-1, 0, -1, 1, 2, -1); for (int u = -7; u <= 7; u++) for (int y = 7; y <= 16; y++) if (Math.abs(u) <= nave(y) + 1.6) { tile(u, y, -1); tile(u, y, 25); } slate(-7, 0, 25, 7, 6, 25);
            // floor: dark tiles, a lighter aisle, a border
            for (int v = 0; v <= 24; v++) for (int u = -6; u <= 6; u++) F.block(u, -1, v, Math.abs(u) == 6 || v == 0 || v == 24 ? POLISH : Math.abs(u) == 2 ? "minecraft:polished_tuff" : (u + v & 3) == 0 && Math.abs(u) > 2 ? "minecraft:cracked_deepslate_tiles" : TILE, DEEPSLATE);
            // three pairs of ribs: pier, spring stone, pointed arch, keystone
            for (int v : new int[]{5, 13, 21}) {
                for (int s = -1; s <= 1; s += 2) { for (int y = 0; y <= 6; y++) polish(s * 7, y, v); for (int e = -1; e <= 1; e++) { polish(s * 7, 0, v + e); } stair(s * 6, 6, v, "polished_deepslate", s, 0, true); }
                for (int y = 7; y <= 16; y++) for (int u = -8; u <= 8; u++) { double w = nave(y), a = Math.abs(u); if (a <= w + 1.7 && a > nave(y + 1) - 1.1 - (y > 12 ? .5 : 0)) polish(u, y, v); } polish(0, 14, v); F.block(0, 13, v, "minecraft:chiseled_deepslate", DEEPSLATE);
            }
            for (int v : new int[]{0, 1, 2, 3, 7, 8, 9, 10, 11, 15, 16, 17, 18, 19, 23, 24}) for (int u = -1; u <= 1; u++) { F.put(u, 14, v, SEA_LANTERN); F.block(u, 13, v, "minecraft:light_blue_stained_glass", GLASS_BLUE); F.put(u, 15, v, BLUE_ICE); }
            for (int s = -1; s <= 1; s += 2) { F.block(s * 6, 0, 24, "minecraft:polished_deepslate_wall[up=true]", DEEPSLATE); F.block(s * 6, 1, 24, "minecraft:soul_lantern[hanging=false]", SOUL_FIRE); }
            // the two open bays of the arcade, wide enough for every light path
            for (int s = -1; s <= 1; s += 2) for (int v0 : new int[]{6, 14}) { F.air(s * 7, 0, v0, s * 7, 5, v0 + 6); stair(s * 7, 5, v0, "deepslate_tile", 0, -1, true); stair(s * 7, 5, v0 + 6, "deepslate_tile", 0, 1, true); F.block(s * 7, 5, v0 + 3, "minecraft:soul_lantern[hanging=true]", SOUL_FIRE); }
            // blind niches in the closed bays
            for (int s = -1; s <= 1; s += 2) for (int v : new int[]{2, 23}) { for (int y = 1; y <= 3; y++) F.block(s * 7, y, v, y == 2 ? "minecraft:sea_lantern" : "minecraft:chiseled_deepslate", y == 2 ? SEA_LANTERN : DEEPSLATE); }
        }

        void aisles() {
            for (int s = -1; s <= 1; s += 2) {
                for (int v = 1; v <= 24; v++) for (int k = 8; k <= 13; k++) for (int y = 0; y <= 8; y++) { double w = y <= 5 ? 2.5 : 2.5 - (y - 5) * .9; if (Math.abs(k - 10) <= w) F.put(s * k, y, v, AIR); else if (k == 13 && y <= 4) tile(s * k, y, v); }
                for (int v = 1; v <= 24; v++) for (int k = 8; k <= 12; k++) F.block(s * k, -1, v, k == 8 || k == 12 ? POLISH : TILE, DEEPSLATE); slate(s * 10 - 3, 0, 0, s * 10 + 3, 5, 0); slate(s * 10 - 3, 0, 25, s * 10 + 3, 5, 25);
                for (int v : new int[]{5, 13, 21}) { for (int y = 0; y <= 5; y++) polish(s * 13, y, v); stair(s * 12, 5, v, "polished_deepslate", s, 0, true); stair(s * 8, 5, v, "polished_deepslate", -s, 0, true); for (int k = 8; k <= 12; k++) polish(s * k, k == 10 ? 7 : 6, v); F.block(s * 10, 6, v, "minecraft:soul_lantern[hanging=true]", SOUL_FIRE); }
            }
            // a cleft in the ice leads out of the aisle without the ladder: a second way in, and back to a mirror
            double[] a = F.P(-side * 12, 22); double x = a[0], z = a[1], dx = F.X(-side, 0) - F.X(0, 0), dz = F.Z(-side, 0) - F.Z(0, 0); int n = 0; while (n < 60 && at(x + dx * (n + 2), z + dz * (n + 2)) > FLOOR) n++;
            int len = n + 4; double ph = r.uniform(0, 6); double[][] t = new double[9][]; for (int i = 0; i < 9; i++) { double e = len * i / 8., wv = 2.2 * Math.sin(ph + i * .9) * Math.min(1, i / 2.) ; t[i] = new double[]{x + dx * e - dz * wv, FLOOR + 1.3, z + dz * e + dx * wv}; }
            tube(t, 1.9, null); for (int i = 0; i + 1 < 9; i++) { double[] p = t[i], q = t[i + 1]; for (double e = 0; e < 1; e += .05) { double X = p[0] + (q[0] - p[0]) * e, Z = p[2] + (q[2] - p[2]) * e; for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) { int c = cell(X + ox, Z + oz), y = FLOOR - 1 + sea; if (kindOf(c, y) == 1 || kindOf(c, y - 1) == 1) set(c, y, PACKED_ICE); } } }
            back = new double[]{t[8][0], t[8][2]};
        }
        double[] back;
        int kindOf(int c, int y) { return Mat.kind(v[c * ny + y] & 255); }

        /** The room over the door: the lamp, its keeper's shelf, the shaft up through the ridge. */
        void lampRoom() {
            F.air(-4, 4, -5, 4, 12, -2); slate(-5, 3, -6, 5, 3, -1); slate(-5, 4, -1, 5, 6, -1); slate(-5, 3, -5, -5, 12, -2); slate(5, 3, -5, 5, 12, -2); slate(-5, 13, -6, 5, 13, -2);
            for (int u = -4; u <= 4; u++) for (int y = 7; y <= 13; y++) { double d = hypot(u, y - 10); if (d < 2.6) F.block(u, y, -1, "minecraft:light_blue_stained_glass", GLASS_BLUE); else if (d < 3.7) F.block(u, y, -1, "minecraft:waxed_oxidized_cut_copper", VERDIGRIS); }
            // the lamp on its foot, held by four copper bars, and the nozzle through the wall
            F.block(0, 4, -4, "minecraft:waxed_cut_copper", COPPER); F.block(0, 5, -4, "minecraft:waxed_cut_copper", COPPER); for (int y = 6; y <= 8; y++) for (int u = -1; u <= 1; u++) for (int v = -5; v <= -3; v++) if (y == 7 || u == 0 && v == -4 || y != 7 && u * u + (v + 4) * (v + 4) == 1) F.put(u, y, v, SEA_LANTERN);
            for (int y = 9; y <= 12; y++) F.block(0, y, -4, "minecraft:waxed_copper_grate", COPPER);
            F.block(0, BEAM, -1, "minecraft:sea_lantern", SEA_LANTERN); F.block(0, BEAM, -2, "minecraft:sea_lantern", SEA_LANTERN); for (int s = -1; s <= 1; s += 2) F.block(s, BEAM, -1, "minecraft:waxed_cut_copper", COPPER); F.block(0, BEAM + 1, -1, "minecraft:waxed_cut_copper", COPPER); F.hook("source", 0, BEAM, -1, heading(0, 1));
            // the shaft: three by three, open to the sky, glazed once
            for (int y = 14; y <= 60; y++) for (int u = -1; u <= 1; u++) for (int v = -5; v <= -3; v++) F.put(u, y, v, AIR); F.box(-1, 13, -5, 1, 13, -3, GLASS_BLUE); for (int y = 14; y <= 18; y++) for (int u = -2; u <= 2; u++) for (int v = -6; v <= -2; v++) if (Math.max(Math.abs(u), Math.abs(v + 4)) == 2 && kindOf(cell(F.X(u, v), F.Z(u, v)), y + FLOOR + sea) == 1) tile(u, y, v);
            // up from the aisle by a ladder, then a crawl behind the wall
            int s = side; F.air(s * 12, 0, 1, s * 12, 6, 2); F.air(s * 12, 4, -3, s * 12, 5, 1); F.air(s * 5, 4, -3, s * 12, 5, -3); slate(s * 8.5 - 3.5, 3, -3, s * 8.5 + 3.5, 3, -3); for (int v = -3; v <= 0; v++) tile(s * 12, 3, v); for (int y = 0; y <= 3; y++) tile(s * 12, y, 0); F.ladder(s * 12, 0, 3, 1, 0, 1); F.block(s * 9, 5, -4, "minecraft:soul_lantern[hanging=true]", SOUL_FIRE);
            F.chest(-s * 3, 4, -4, "secret"); F.block(-s * 4, 4, -3, "minecraft:barrel[facing=up,open=false]", PLANKS_DARK); F.block(-s * 4, 4, -5, "minecraft:lectern[facing=" + F.dir(s, 0) + ",has_book=false,powered=false]", PLANKS_DARK); F.sign(s * 3, 4, -5, 0, 1, "prism.secret"); double[] q = F.P(-s * 2, -4); secret(q[0], 4 + FLOOR, q[1]);
            F.reach("lamp room", -s * 2, 4, -4, 1.6, 0);
        }

        /** The far wall is one great carved eye. Its iris, seven blocks across, is the door of the reliquary. */
        void eye() {
            for (int u = -7; u <= 7; u++) for (int y = 0; y <= 10; y++) { double a = Math.abs(u) / 7.4, up = BEAM + 6.4 * (1 - a * a), dn = BEAM - 5.2 * (1 - a * a), d = hypot(u, y - BEAM); if (a > 1) continue;
                if (d < 3.5) { F.put(u, y, 25, AIR); continue; } if (y > up + 1 || y < dn - 1) continue; if (y > up - .4 || y < dn + .4 && y > 0) { polish(u, y, 25); F.block(u, y, 24, y > BEAM ? "minecraft:polished_deepslate_slab[type=" + (y > up ? "bottom" : "top") + "]" : POLISH, DEEPSLATE); } else if (d < 4.25) F.block(u, y, 25, "minecraft:waxed_oxidized_cut_copper", VERDIGRIS); else F.block(u, y, 25, "minecraft:calcite", CALCITE); }
            for (int y = 0; y < 3; y++) for (int u = -7; u <= 7; u++) if (hypot(u, y - BEAM) >= 3.5 || Math.abs(u) > 3) { int c = cell(F.X(u, 24), F.Z(u, 24)); if (Math.abs(u) <= 6 && blocks.getOrDefault(c * ny + y + FLOOR + sea, "").contains("polished_deepslate")) F.put(u, y, 24, AIR); }
            slate(-5, -3, 26, 5, 8, 33); F.air(-3, 0, 27, 3, 5, 32); F.air(-2, 6, 28, 2, 6, 31);
            for (int u = -3; u <= 3; u++) for (int y = 0; y <= 6; y++) if (hypot(u, y - BEAM) < 3.5) F.block(u, y, EYE, "minecraft:waxed_exposed_cut_copper", COPPER);
            for (int y = 0; y < BEAM; y++) F.block(0, y, EYE, "minecraft:polished_deepslate_wall[up=true]", DEEPSLATE); F.block(0, BEAM, EYE, "minecraft:waxed_chiseled_copper", COPPER); F.hook("eye", 0, BEAM, EYE, 0); F.span("iris", -3, 0, EYE, 3, 6, EYE);
            for (int u = -3; u <= 3; u++) for (int v = 27; v <= 32; v++) F.block(u, -1, v, Math.abs(u) == 3 || v == 27 || v == 32 ? POLISH : "minecraft:polished_tuff", TUFF);
            F.block(0, 0, 30, "minecraft:chiseled_deepslate", DEEPSLATE); for (int s = -1; s <= 1; s += 2) { stair(s, 0, 30, "polished_deepslate", -s, 0, false); F.block(s * 3, 0, 32, POLISH, DEEPSLATE); F.block(s * 3, 1, 32, "minecraft:soul_lantern[hanging=false]", SOUL_FIRE); } stair(0, 0, 29, "polished_deepslate", 0, 1, false); stair(0, 0, 31, "polished_deepslate", 0, -1, false);
            F.block(0, 3, 33, "minecraft:sea_lantern", SEA_LANTERN); F.hook("reward", 0, 1, 30, 0); F.hook("reward2", 2, 0, 28, 0);
        }

        // ------------------------------------------------------------ the light
        /** The world heading of a local direction. */
        int heading(double du, double dv) { double x = F.X(du, dv) - F.X(0, 0), z = F.Z(du, dv) - F.Z(0, 0); for (int i = 0; i < 8; i++) if (Light.D[i][0] == Math.signum(Math.rint(x)) && Light.D[i][1] == Math.signum(Math.rint(z))) return i; throw new IllegalStateException(); }
        void puzzle() {
            int[][] at = new int[5][]; at[0] = new int[]{0, -1}; for (int i = 0; i < 3; i++) at[i + 1] = new int[]{path[i][0] * side, path[i][1]}; at[4] = new int[]{0, EYE};
            int[] right = new int[3], start = new int[3]; int[][] m = new int[3][]; for (int i = 0; i < 3; i++) { right[i] = Light.pose(heading(at[i + 1][0] - at[i][0], at[i + 1][1] - at[i][1]), heading(at[i + 2][0] - at[i + 1][0], at[i + 2][1] - at[i + 1][1])); start[i] = (right[i] + 2 + r.integers(0, 5)) % 8; m[i] = cellOf(at[i + 1]); }
            for (int i = 0; i < 3; i++) {
                double u = at[i + 1][0], w = at[i + 1][1]; F.block(u, 0, w, "minecraft:chiseled_deepslate", DEEPSLATE); F.block(u, 1, w, "minecraft:waxed_cut_copper", COPPER); F.block(u, 2, w, "minecraft:waxed_copper_bulb[lit=false,powered=false]", COPPER); F.hook("receiver" + i, u, 2, w, 0); F.block(u, BEAM, w, "endlessocean:mirror[pose=" + start[i] + "]", GLASS_BLUE); F.hook("mirror" + i, u, BEAM, w, start[i]);
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) stair(u + d[0], 0, w + d[1], "polished_deepslate", -d[0], -d[1], false);
                if (i == 0) for (int du = -1; du <= 1; du += 2) for (int dv = -1; dv <= 1; dv += 2) F.put(u + du, -1, w + dv, SEA_LANTERN);
                // studs in the floor show the eight ways a mirror can throw the light
                for (int du = -1; du <= 1; du++) for (int dv = -1; dv <= 1; dv++) if (du != 0 || dv != 0) F.block(u + 2 * du, -1, w + 2 * dv, "minecraft:waxed_cut_copper", COPPER);
            }
            // the lever that swings all three back
            F.block(4, 0, 1, "minecraft:chiseled_deepslate", DEEPSLATE); F.block(4, 1, 1, "minecraft:lever[face=floor,facing=" + F.dir(0, 1) + ",powered=false]", LEAVES); F.hook("reset", 4, 1, 1, 0); F.sign(-4, 0, 1, 0, -1, "prism.trial");
            stale(); // proof: the wanted poses open the eye, the poses drawn do not, and a wall never stands in the way
            int[] s = cellOf(at[0]), e = cellOf(at[4]); int y = BEAM + FLOOR + sea; Light.Clear free = (x, z) -> { int k = kindOf(cellAt(x, z), y); String b = blocks.get(cellAt(x, z) * ny + y); return k == 0 || k == 4 || b != null && (b.contains("glass") || b.contains("lantern[")); };
            if (!lit(s, m, right, e, free) || lit(s, m, start, e, free)) needs.add(new Need(false, 0, 0, 1e6, Double.NaN, 1e6, 0, "light")); good = right;
        }
        int[] good;
        int[] cellOf(int[] p) { return new int[]{(int) Math.floor(F.X(p[0], p[1])), (int) Math.floor(F.Z(p[0], p[1]))}; }
        int cellAt(int x, int z) { return cell(x + .5, z + .5); }
        boolean lit(int[] s, int[][] m, int[] pose, int[] e, Light.Clear f) { int[][] q = new int[3][]; for (int i = 0; i < 3; i++) q[i] = new int[]{m[i][0], m[i][1], pose[i]}; return Light.run(s[0], s[1], heading(0, 1), q, e, f, 96).reaches(3); }

        // ------------------------------------------------------------ the way there
        void approach() {
            double[] bend = way[1];
            int[] f = floor(); Near n = new Near(); built(() -> { for (int c = 0; c < n2; c++) if (f[c] >= sea && f[c] < sea + FLOOR + 3 && F.V(X[c], Z[c]) < -8) { Grid.seg(X[c], Z[c], way, n); double e = n.d + .7 * fbm(X[c] / 4, Z[c] / 4, seed + 77, 2); if (e < 1.9) { double k = hash(c, 2, seed); block(c, f[c], k < .5 ? "minecraft:tuff_bricks" : k < .8 ? "minecraft:polished_tuff" : "minecraft:cobbled_deepslate", TUFF); } } });
            for (double t : new double[]{.16, .4, .64, .86}) { double L = 0; for (int i = 0; i < 3; i++) L += hypot(way[i + 1][0] - way[i][0], way[i + 1][1] - way[i][1]); double q = t * L; int i = 0; while (i < 2 && q > hypot(way[i + 1][0] - way[i][0], way[i + 1][1] - way[i][1])) { q -= hypot(way[i + 1][0] - way[i][0], way[i + 1][1] - way[i][1]); i++; }
                double dx = way[i + 1][0] - way[i][0], dz = way[i + 1][1] - way[i][1], l = hypot(dx, dz); dx /= l; dz /= l; post(way[i][0] + dx * q - dz * 3.6, way[i][1] + dz * q + dx * 3.6); post(way[i][0] + dx * q + dz * 3.6, way[i][1] + dz * q - dx * 3.6); }
            begin(land[0], land[1], 7); F.reach("door", 0, 0, -3, 1.6, 0); F.reach("eye", 0, 0, 24, 2, 0); F.reach("mirror", path[1][0] * side, 0, path[1][1] + 2, 2, 0); reach("way back", back[0], FLOOR - 1, back[1], 5, 0);
            double ax = land[0] - F.X(0, -14), az = land[1] - F.Z(0, -14), l = hypot(ax, az); ax /= l; az /= l; double k = 0; while (k < 60 && !open(land[0] + ax * (k + 6), land[1] + az * (k + 6))) k++; double mx = land[0] + ax * (k + 6), mz = land[1] + az * (k + 6); raft(mx, mz); mustSail("landing", land[0] + ax * (k + 4), land[1] + az * (k + 4), 9);
            double[] sg = {land[0] + (bend[0] - land[0]) * .14, land[1] + (bend[1] - land[1]) * .14}; sign(sg[0] + 2 * az, sg[1] - 2 * ax, F, "prism.landing");
            label(mx + ax * 34, mz + az * 34, "eye: deck", 3); label(F.X(0, 0), F.Z(0, 0), "aim: deck", 20); double[] a = F.P(1, -26), b = F.P(0, -2); label(a[0], a[1], "eye: court", FLOOR); label(b[0], b[1], "aim: court", FLOOR + 8); a = F.P(-3, 1); b = F.P(1, 24); label(a[0], a[1], "eye: nave", FLOOR); label(b[0], b[1], "aim: nave", FLOOR + 4); a = F.P(3, 22); b = F.P(-1, 0); label(a[0], a[1], "eye: lamp", FLOOR); label(b[0], b[1], "aim: lamp", FLOOR + 6);
            a = F.P(side * 9, 3); b = F.P(side * 10, 20); label(a[0], a[1], "eye: aisle", FLOOR); label(b[0], b[1], "aim: aisle", FLOOR + 2);
        }
        /** Deep water all round a moored raft. */
        boolean open(double x, double z) { for (int i = -6; i <= 6; i += 2) for (int j = -6; j <= 6; j += 2) if (at(x + i, z + j) > -2) return false; return true; }
        void post(double x, double z) { int y = at(x, z); if (y < 1 || y > FLOOR + 4) return; built(() -> { block(x, y, z, "minecraft:polished_deepslate_wall[up=true]", DEEPSLATE); block(x, y + 1, z, "minecraft:polished_deepslate_wall[up=true]", DEEPSLATE); block(x, y + 2, z, "minecraft:soul_lantern[hanging=false]", SOUL_FIRE); }); }

        void done() {
            F.protect(-15, -4, -12, 15, 22, 35); look(Math.atan2(land[1] - focus[1], land[0] - focus[0]), 28, 14); pitch = 26; zoom = 1.25; finish();
        }
    }
}
