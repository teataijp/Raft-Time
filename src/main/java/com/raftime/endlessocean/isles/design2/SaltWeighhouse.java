package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 110 Salt Weighhouse. A brass balance as tall as a mast stands in a salt merchant's court cut into a banded desert rock; under the paving lies the counting room with its safe.
 * Local axes of the court: u along the beam (cargo below 0, weights above), v from the gate (-9) to the back wall (8), y from the paving. The moving parts are build/Scale.
 */
public final class SaltWeighhouse implements Blueprint {
    private static final String PLAN = "34.255464 22.6676 24.43", SMOOTH = "minecraft:smooth_sandstone", CUT = "minecraft:cut_sandstone", CARVED = "minecraft:chiseled_sandstone"; private static final int FLOOR = 10;
    @Override public Volume build(long seed) { return new Work(seed); }

    private static final class Work extends TrialKit {
        final Sketch S; final Frame F; final double[] focus, land, tower; final double[][] way; final int lie, side; final String cloth; double[] fall; final List<double[]> ponds = new ArrayList<>(); final int[] load = new int[2];
        Work(long seed) {
            super(166, 88, seed, 28); pal = "desert"; temp = .78; humid = -.6; relief = .2;
            int turn = (int) (hash(seed, 3, 110) * 4); S = new Sketch(PLAN, 116, seed, .08, hash(seed, 7, 41) < .5, turn * PI / 2); focus = S.spot("64"); land = S.spot("76"); tower = S.spot("43");
            double ax = focus[0] - land[0], az = focus[1] - land[1]; int q = Math.abs(az) >= Math.abs(ax) ? az > 0 ? 0 : 2 : ax > 0 ? 3 : 1; F = new Frame(focus[0], focus[1], FLOOR, q);
            lie = (int) (hash(seed, 8, 110) * 4); side = hash(seed, 5, 110) < .5 ? 1 : -1; cloth = new String[]{"orange", "red", "light_blue", "yellow"}[(int) (hash(seed, 6, 110) * 4)];
            double wx = F.X(0, -14) - land[0], wz = F.Z(0, -14) - land[1], bow = side * (.12 + .22 * hash(seed, 10, 110)); way = new double[][]{land, {land[0] + wx * .5 - wz * bow, land[1] + wz * .5 + wx * bow}, F.P(0, -14), F.P(0, -9)};
            load[0] = 1 + (int) (hash(seed, 11, 110) * 7); load[1] = 1 + (int) (hash(seed, 12, 110) * 6); if (load[1] >= load[0]) load[1]++;
            rock(); court(); pylons(); under(); stalls(); approach(); balance(); done();
        }

        // ------------------------------------------------------------ rock and shore
        void rock() {
            double[] p = S.field(this), n = noise(15, seed + 1, 3), g = noise(40, seed + 2, 2), safe = free(way, 6); edit(safe, (a, x, z, c) -> { double u = Math.abs(F.U(x, z)), v = Math.abs(F.V(x, z)); return Math.min(a, sm(17, 25, Math.max(u, v))); }); fall = weather(p, safe, 1.0, 5 + r.integers(0, 4)); Line l = seg(way);
            double[] h = field((x, z, c) -> { double e = p[c]; if (e < 0) return Math.max(e * 6 - 1 + 1.4 * n[c], 3 - sea); if (e < .8) return .5 + (2.6 + 1.6 * g[c]) * e; double raw = 3 + (e - .8) * 6.2 + 2.6 * n[c] + 7 * g[c], st = 5; double t = raw / st, f = Math.floor(t); return Math.max(1.5, st * (f + sm(.45, .75, t - f)) + .5); });
            // the court: rock behind and beside it, open towards the landing
            edit(h, (a, x, z, c) -> { double u = F.U(x, z), v = F.V(x, z), d = Math.max(Math.max(Math.abs(u) - 12, v - 9), -10 - v); if (d <= 0) return FLOOR; if (v > -9 && d > 12) return a; double lift = FLOOR + 4 + 5 * sm(-6, 10, v) + 3 * n[c], k = 1 - sm(3, 13, d); if (v > -9) return Math.max(a, d < 2 ? Math.max(lift * k, FLOOR - 1) : lift * k); double w = Math.abs(u) - 9 - .25 * (-10 - v); return Math.max(Math.min(a, FLOOR + Math.max(0, w) * 1.3), v > -14 && w < 10 ? FLOOR * (1 - sm(1, 11, Math.max(w, 0))) : -99); });
            edit(h, (a, x, z, c) -> { double t = clip(l.t()[c], 0, 1), want = 2.3 + (FLOOR - 2.3) * clip((t - .1) / .78, 0, 1) - Math.max(0, l.d()[c] - 3.5) * .85 + .4 * n[c]; double lid = want + 1 + Math.max(0, l.d()[c] - 4) * 1.4; if (F.V(x, z) > -10 && Math.abs(F.U(x, z)) < 14) return a; a = l.d()[c] < 14 ? Math.min(a, lid) : a; return l.d()[c] < 13 && want > a ? want : a; });
            ponds(h); ground(h); crags(); loose(kinds(1), false, 0, false);
            // bands of colour that dip a little, sand where it can lie
            int[] f = floor(); double[] sl = slope(real(f)); Mat[] B = {SANDSTONE, TERRACOTTA_ORANGE, SANDSTONE, SANDSTONE, TERRACOTTA_WHITE, TERRACOTTA, TERRACOTTA_ORANGE, SANDSTONE, TERRACOTTA_YELLOW, SANDSTONE};
            paint((c, Y, m) -> { if (m != STONE.id) return null; int y = Y - sea; if (Y == f[c] && (sl[c] < 1.05 || y < 2)) return SAND; if (Y == f[c] - 1 && sl[c] < .7) return SAND; return y < -3 ? SANDSTONE : B[Math.floorMod((int) Math.floor((y + 2.2 * g[c] + .04 * X[c]) / 1.7), B.length)]; }); flood();
        }
        /** Evaporation ponds beside the way: each one level lower than the last. */
        void ponds(double[] h) {
            for (int i = 0; i < 5; i++) { double t = .06 + i * .13, L = hypot(way[1][0] - way[0][0], way[1][1] - way[0][1]) * 2; double[] a = t < .5 ? way[0] : way[1], b = t < .5 ? way[1] : way[2]; double w = (t % .5) * 2, dx = b[0] - a[0], dz = b[1] - a[1], l = hypot(dx, dz), s = i % 2 == 0 ? side : -side; double x = Math.floor(a[0] + dx * w - dz / l * 9 * s) + .5, z = Math.floor(a[1] + dz * w + dx / l * 9 * s) + .5; int hw = r.integers(3, 6), hl = r.integers(3, 5);
                if (F.V(x, z) > -17) continue; int y = (int) Math.max(2, Math.min(4, Math.rint(h[cell(x, z)] - .6))); boolean ok = h[cell(x, z)] > .8; for (double[] o : ponds) ok &= Math.abs(o[0] - x) > hw + o[3] + 3 || Math.abs(o[1] - z) > hl + o[4] + 3; Near nw = new Near(); for (int e = -hw - 1; e <= hw + 1; e++) for (int j = -hl - 1; j <= hl + 1; j++) { Grid.seg(x + e, z + j, way, nw); ok &= nw.d > 3; } if (!ok) continue; ponds.add(new double[]{x, z, y, hw, hl, i});
                edit(h, (e, X, Z, c) -> { double d = Math.max(Math.abs(X - x) - hw, Math.abs(Z - z) - hl); return d <= 1 ? y : d < 6 ? Math.min(Math.max(e, y - (d - 1) * .7), y + (d - 1) * 1.4) : e; }); }
        }
        /** A pillar with a harder cap, worn thin under it. */
        void hoodoo(double x, double z, double R0, double H) { Near nw = new Near(); Grid.seg(x, z, way, nw); double R = Math.max(R0, 3.1); if (nw.d < R + 5 || Math.max(Math.abs(F.U(x, z)), Math.abs(F.V(x, z))) < 14 + R || at(x, z) > 22 || at(x, z) < 1) return; double y0 = at(x, z) - 3, a = r.uniform(0, 6); sdf((X, y, Z) -> { double t = (y - y0) / (H + 3), w = R * (t > .84 ? 1.12 : 1.05 - .28 * sm(0, .8, t) + .08 * Math.sin(y * 1.1 + a)); return t > 1 ? 9 : hypot(X - x, Z - z) - w - .35 * fbm(X / 3, Z / 3, seed + 9, 2); }, STONE, x - R - 3, x + R + 3, y0, y0 + H + 3, z - R - 3, z + R + 3, false); }
        /** A flat topped tower in four set-backs; never thinner than it can carry. */
        void mesa(double x, double z, double rx, double rz, double a, double top) { sdf((X, y, Z) -> { double t = clip(y / top, 0, 1), step = Math.floor(t * 4) / 4; return y > top + 1.5 * fbm(X / 7, Z / 7, seed + 5, 2) ? 9 : ell(X, Z, x, z, rx * (1.3 - .42 * step), rz * (1.3 - .42 * step), a) + 1.8 * fbm(X / 8, Z / 8 + y / 16, seed + 6, 2); }, STONE, x - rx * 1.6 - 4, x + rx * 1.6 + 4, 1 - sea, top + 3, z - rx * 1.6 - 4, z + rx * 1.6 + 4, false); }
        void crags() {
            double x = tower[0], z = tower[1], a = r.uniform(0, PI);
            switch (lie) {
                case 0 -> { mesa(x, z, 11, 8, a, 33); hoodoo(x + 13 * Math.cos(a), z + 13 * Math.sin(a), 3.2, 17); }
                case 1 -> { mesa(x + 7 * Math.cos(a), z + 7 * Math.sin(a), 7, 6, a, 37); mesa(x - 8 * Math.cos(a), z - 8 * Math.sin(a), 6, 5, a + 1, 26); }
                case 2 -> { mesa(x, z, 14, 9, a, 25); double ca = Math.cos(a), sa = Math.sin(a); sdf((X, y, Z) -> { double v = -(X - x) * sa + (Z - z) * ca, u = (X - x) * ca + (Z - z) * sa; return hypot(u, (y - 13) * .75) - 5.5 + 0 * v; }, null, x - 24, x + 24, 6, 24, z - 24, z + 24); }
                default -> { for (int i = 0; i < 6; i++) hoodoo(x + r.uniform(-11, 11), z + r.uniform(-11, 11), r.uniform(2.6, 4.6), r.uniform(13, 27)); }
            }
            int n = r.integers(2, 6); double[] base = S.spot("25"); for (int i = 0; i < n; i++) { double px = base[0] + r.uniform(-18, 18), pz = base[1] + r.uniform(-18, 18); if (at(px, pz) > 1) hoodoo(px, pz, r.uniform(1.8, 3.4), r.uniform(6, 14)); }
            for (int i = 0; i < 7; i++) { double in = r.uniform(-9, 5), al = r.uniform(-fall[4], fall[4]), px = fall[0] + fall[2] * in - fall[3] * al, pz = fall[1] + fall[3] * in + fall[2] * al, R = r.uniform(1.4, 3.4); if (at(px, pz) < 1) ball(px, Math.max(at(px, pz), 2 - sea) + R * .4, pz, R, STONE, R * r.uniform(.8, 1.5)); }
        }

        // ------------------------------------------------------------ the court
        void b(double u, double y, double v, String s, Mat m) { F.block(u, y, v, "minecraft:" + s, m); }
        void fill(double u0, double y0, double v0, double u1, double y1, double v1, String s, Mat m) { for (double u = Math.min(u0, u1); u <= Math.max(u0, u1); u++) for (double y = y0; y <= y1; y++) for (double v = Math.min(v0, v1); v <= Math.max(v0, v1); v++) b(u, y, v, s, m); }
        void step(double u, double y, double v, String kind, double du, double dv, boolean top) { b(u, y, v, kind + "_stairs[facing=" + F.dir(du, dv) + ",half=" + (top ? "top" : "bottom") + "]", SANDSTONE); }
        void court() {
            F.air(-12, 0, -13, 12, 30, 9); fill(-12, -3, -10, 12, -2, 9, "sandstone", SANDSTONE);
            for (int u = -12; u <= 12; u++) for (int v = -10; v <= 9; v++) { boolean yard = Math.abs(u) <= 9 && Math.abs(v) <= 7, rim = Math.abs(u) == 9 && Math.abs(v) <= 7 || Math.abs(v) == 7 && Math.abs(u) <= 9; String s = rim ? "brown_terracotta" : !yard ? "sandstone" : (Math.floorMod(u, 4) == 0 && Math.floorMod(v, 4) == 0) ? "chiseled_sandstone" : Math.floorMod(u + v, 4) == 0 || Math.floorMod(u - v, 4) == 0 ? "brown_terracotta" : "smooth_sandstone"; b(u, -1, v, s, s.startsWith("brown") ? TERRACOTTA_BROWN : SANDSTONE); }
            // front wall with the gate, lower where it has crumbled
            for (int u = -12; u <= 12; u++) { int a = Math.abs(u), top = a <= 3 ? -1 : a == 4 || a == 12 ? 6 : 3 - (hash(u, 3, seed) < .3 ? 1 : 0); for (int y = 0; y <= top; y++) b(u, y, -10, y == 2 && a > 4 && a < 12 ? "cut_sandstone" : a == 4 || a == 12 ? "smooth_sandstone" : "sandstone", SANDSTONE); if (a > 4 && a < 12 && top == 3 && a % 2 == 1) b(u, 4, -10, "sandstone_wall[up=true]", SANDSTONE); if (a == 4 || a == 12) { b(u, 7, -10, "chiseled_sandstone", SANDSTONE); b(u, 8, -10, "smooth_sandstone_slab[type=bottom]", SANDSTONE); } }
            for (int u = -4; u <= 4; u++) { b(u, 7, -10, "smooth_sandstone", SANDSTONE); if (Math.abs(u) < 4) b(u, 6, -10, "cut_sandstone", SANDSTONE); b(u, 8, -10, Math.abs(u) == 4 ? "chiseled_sandstone" : "smooth_sandstone_slab[type=bottom]", SANDSTONE); } for (int s = -1; s <= 1; s += 2) { step(s * 3, 5, -10, "smooth_sandstone", s, 0, true); b(s * 2, 5, -10, "lantern[hanging=true]", LANTERN); }
            b(0, 8, -10, "chiseled_sandstone", SANDSTONE); b(0, 9, -10, "waxed_cut_copper", COPPER); b(0, 10, -10, "waxed_copper_block", COPPER); for (int s = -1; s <= 1; s += 2) { b(s, 10, -10, "waxed_cut_copper_slab[type=top]", COPPER); }
            // back wall: three arches cut into the rock, a store in each
            for (int u = -12; u <= 12; u++) for (int y = 0; y <= 7; y++) { int k = Math.abs(Math.abs(u) - (Math.abs(u) > 4 ? 8 : 0)); boolean gap = k <= 2 && y <= (k == 2 ? 3 : k == 1 ? 4 : 5) && !(u > 2 && u < 11 && false); if (gap) { for (int v = 9; v <= 11; v++) F.put(u, y, v, AIR); b(u, y, 12, "smooth_sandstone", SANDSTONE); if (y == 0) for (int v = 9; v <= 11; v++) b(u, -1, v, "smooth_sandstone", SANDSTONE); } else { b(u, y, 9, y == 7 ? "brown_terracotta" : k == 3 ? "cut_sandstone" : "sandstone", y == 7 ? TERRACOTTA_BROWN : SANDSTONE); b(u, y, 10, "sandstone", SANDSTONE); } }
            for (int u = -12; u <= 12; u++) if (u % 2 == 0) b(u, 8, 9, "sandstone_wall[up=true]", SANDSTONE);
            for (int s = -1; s <= 1; s++) for (int k = -2; k <= 2; k++) { double h = hash(s * 5 + k, 8, seed); if (h < .3) b(s * 8 + k, 0, 11, "barrel[facing=up,open=false]", PLANKS); else if (h < .55) { b(s * 8 + k, 0, 11, "white_wool", WOOL_WHITE); if (h < .42) b(s * 8 + k, 1, 11, "white_wool", WOOL_WHITE); } else if (h < .7) b(s * 8 + k, 0, 11, "calcite", CALCITE); if (k == 0) b(s * 8, 5, 10, "lantern[hanging=true]", LANTERN); }
        }
        /** Two pylons of pale stone, wide at the foot, with the bearings on top. */
        void pylons() {
            for (int s = -1; s <= 1; s += 2) {
                for (int y = -2; y <= 20; y++) { int w = y < 3 ? 3 : y < 14 ? 2 : 1, d0 = 3, d1 = y < 3 ? 6 : y < 10 ? 5 : 4; for (int u = -w; u <= w; u++) for (int d = d0; d <= d1; d++) { if (Math.abs(u) <= 1 && y >= 0 && y < 4) { F.put(u, y, s * d, AIR); continue; } boolean corner = Math.abs(u) == w && d == d1; b(u, y, s * d, y == 2 || y == 13 || y == 9 ? "chiseled_sandstone" : y == 5 || y == 6 ? "calcite" : corner ? "cut_sandstone" : "smooth_sandstone", y == 5 || y == 6 ? CALCITE : SANDSTONE); } }
                for (int u = -3; u <= 3; u++) if (Math.abs(u) > 1) step(u, 3, s * 6, "smooth_sandstone", 0, -s, false); for (int d = 3; d <= 5; d++) for (int e = -1; e <= 1; e += 2) step(e, 3, s * d, "smooth_sandstone", e, 0, true); for (int d = 3; d <= 6; d++) for (int u = -1; u <= 1; u++) b(u, -1, s * d, "chiseled_sandstone", SANDSTONE); for (int y = 16; y <= 18; y++) for (int u = -1; u <= 1; u++) b(u, y, s * 3, "waxed_copper_block", COPPER); b(0, Scale.AXLE, s * 2, "waxed_chiseled_copper", COPPER);
                b(0, 21, s * 3, "waxed_cut_copper", COPPER); b(0, 21, s * 4, "waxed_cut_copper", COPPER); b(0, 22, s * 3, "lightning_rod[facing=up,powered=false,waterlogged=false]", COPPER); for (int u = -1; u <= 1; u += 2) b(u, 21, s * 4, "smooth_sandstone_slab[type=bottom]", SANDSTONE);
                for (int u = -1; u <= 1; u += 2) b(u * 3, 10, s * 4, "cut_sandstone", SANDSTONE); for (int u = -1; u <= 1; u += 2) b(u * 3, 9, s * 4, "lantern[hanging=true]", LANTERN);
            }
        }
        /** Counting room, stair, window, safe, and the smugglers' way out. */
        void under() {
            fill(-13, -11, -7, 9, -2, 8, "sandstone", SANDSTONE); for (int u = -12; u <= 12; u++) for (int v = -10; v <= 9; v++) if (blocks.get(cell(F.X(u, v), F.Z(u, v)) * ny + FLOOR - 2 + sea) == null) b(u, -2, v, "sandstone", SANDSTONE);
            for (int u = -6; u <= 6; u++) for (int v = -5; v <= 4; v++) { int top = Math.abs(v) >= 5 || v == 4 ? -5 : Math.abs(v) >= 3 ? -4 : -3; F.air(u, -8, v, u, top, v); b(u, -9, v, (u + v & 1) == 0 ? "cut_sandstone" : "smooth_sandstone", SANDSTONE); }
            for (int u : new int[]{-3, 1, 5}) for (int v = -5; v <= 4; v++) { if (v == -5 || v == 4) for (int y = -8; y <= -5; y++) b(u, y, v, "cut_sandstone", SANDSTONE); int y = Math.abs(v) >= 4 ? -5 : Math.abs(v) == 3 ? -4 : -3; b(u, y, v, "smooth_sandstone", SANDSTONE); } for (int u : new int[]{-1, 3}) b(u, -3, 0, "lantern[hanging=true]", LANTERN);
            // stair at the back of the court
            for (int k = 0; k <= 8; k++) for (int v = 6; v <= 7; v++) { int u = 7 - k; F.air(u, -k, v, u, k < 5 ? 0 : -k + 3, v); if (k > 0) step(u, -k, v, "smooth_sandstone", 1, 0, false); b(u, -k - 1, v, "sandstone", SANDSTONE); } F.air(-2, -8, 5, -1, -6, 7); fill(-2, -9, 5, -1, -9, 7, "smooth_sandstone", SANDSTONE); fill(-3, -9, 5, -3, -5, 8, "sandstone", SANDSTONE);
            for (int u = 2; u <= 6; u++) b(u, 0, 5, "sandstone_wall[up=true]", SANDSTONE); b(2, 0, 6, "sandstone_wall[up=true]", SANDSTONE); b(2, 0, 7, "sandstone_wall[up=true]", SANDSTONE); b(2, 1, 5, "lantern[hanging=false]", LANTERN); F.air(8, 0, 5, 9, 2, 7);
            // the safe: two leaves of old copper behind a bolt, and a window in the paving right over it
            slab(-12, -9, -3, -7, -3, 3); F.air(-11, -8, -2, -8, -5, 2); for (int v = -1; v <= 1; v++) for (int y = -8; y <= -6; y++) b(-7, y, v, "waxed_weathered_cut_copper", VERDIGRIS); for (int y = -8; y <= -5; y++) for (int v = -2; v <= 2; v++) if (Math.abs(v) == 2 || y == -5) b(-7, y, v, "waxed_oxidized_copper", VERDIGRIS); F.span("safe", -7, -8, -1, -7, -6, 1);
            for (int v = -3; v <= 3; v++) b(-6, -7, v, "waxed_weathered_copper", COPPER); F.span("bolt", -6, -7, -3, -6, -7, 3); for (int s = -1; s <= 1; s += 2) { b(-6, -8, s * 4, "waxed_oxidized_copper", VERDIGRIS); b(-6, -7, s * 4, "waxed_oxidized_copper", VERDIGRIS); }
            for (int u = -6; u <= -5; u++) for (int v = -1; v <= 1; v++) { b(u, -1, v, "glass", GLASS_BLUE); F.put(u, -2, v, AIR); F.put(u, -3, v, AIR); F.put(u, -4, v, AIR); } b(-6, -4, -2, "lantern[hanging=true]", LANTERN); b(-6, -3, -2, "smooth_sandstone", SANDSTONE); b(-6, -3, 2, "smooth_sandstone", SANDSTONE); b(-6, -4, 2, "lantern[hanging=true]", LANTERN);
            for (int u = -11; u <= -8; u++) for (int v = -2; v <= 2; v++) b(u, -9, v, "brown_terracotta", TERRACOTTA_BROWN); b(-10, -8, 0, "chiseled_sandstone", SANDSTONE); for (int s = -1; s <= 1; s += 2) { b(-11, -8, s * 2, "calcite", CALCITE); b(-11, -7, s * 2, "lantern[hanging=false]", LANTERN); b(-10, -8, s * 2, "calcite", CALCITE); } F.hook("reward", -10, -7, 0, 0); F.hook("reward2", -8, -8, 1, 0);
            // desk and stores
            b(3, -8, -4, "lectern[facing=" + F.dir(0, 1) + ",has_book=false,powered=false]", PLANKS); b(4, -8, -4, "barrel[facing=up,open=false]", PLANKS); b(-1, -8, -5, "calcite", CALCITE); b(0, -8, -5, "calcite", CALCITE); b(0, -7, -5, "calcite", CALCITE); b(-5, -8, -5, "barrel[facing=up,open=false]", PLANKS); F.sign(-4, -8, 2, 1, 0, "weigh.trial2");
            double[] a = F.P(7, 0); double[][] t = cleft(a[0], a[1], F.X(1, 0) - F.X(0, 0), F.Z(1, 0) - F.Z(0, 0), FLOOR - 8, 1.8, SANDSTONE); out = t[8]; b(6, -8, -1, "barrel[facing=up,open=false]", PLANKS); b(6, -7, -1, "barrel[facing=up,open=false]", PLANKS); b(6, -8, 1, "white_wool", WOOL_WHITE);
            double cx = t[3][0], cz = t[3][2]; tube(new double[][]{{cx, FLOOR - 6.6, cz}, {cx - (t[4][2] - cz) * .9, FLOOR - 6.6, cz + (t[4][0] - cx) * .9}}, 1.7, null); double ex = cx - (t[4][2] - cz) * .8, ez = cz + (t[4][0] - cx) * .8; int c = cell(ex, ez); set(c, FLOOR - 9 + sea, SANDSTONE); set(c, FLOOR - 8 + sea, AIR); set(c, FLOOR - 7 + sea, AIR); chest(X[c], FLOOR - 8, Z[c], "secret"); secret(X[c], FLOOR - 8, Z[c]); reach("hidden store", X[c], FLOOR - 8, Z[c], 2.5, 0);
        }
        double[] out;
        /** Solid box around the safe. */
        void slab(double u0, double y0, double v0, double u1, double y1, double v1) { fill(u0, y0, v0, u1, y1, v1, "smooth_sandstone", SANDSTONE); }
        /** Awnings along the sides, sacks and jars under them. */
        void stalls() {
            for (int s = -1; s <= 1; s += 2) for (int v : new int[]{-6, 4}) { if (s > 0 && v < 0) { roof(s, -8, -8 + 0); continue; } roof(s, v - 1, v + 1); for (int k = -1; k <= 1; k++) { double h = hash(s * 7 + v, k, seed); b(s * 12, 0, v + k, h < .35 ? "barrel[facing=up,open=false]" : h < .7 ? "white_wool" : "decorated_pot[cracked=false,facing=north,waterlogged=false]", h < .35 ? PLANKS : WOOL_WHITE); if (h > .5 && h < .7) b(s * 12, 1, v + k, "white_wool", WOOL_WHITE); } }
        }
        void roof(int s, int v0, int v1) { if (v1 - v0 < 1) return; for (int v = v0 - 1; v <= v1 + 1; v += v1 - v0 + 2) { for (int y = 0; y <= 2; y++) b(s * 10, y, v, "oak_fence", LOG); for (int y = 0; y <= 3; y++) b(s * 12, y, v, "stripped_oak_log[axis=y]", LOG); } for (int v = v0 - 1; v <= v1 + 1; v++) { String w = Math.floorMod(v, 2) == 0 ? cloth : "white"; b(s * 12, 4, v, w + "_wool", WOOL_WHITE); b(s * 11, 4, v, w + "_wool", WOOL_WHITE); b(s * 10, 3, v, w + "_wool", WOOL_WHITE); } }

        // ------------------------------------------------------------ the way there, the ponds
        void approach() {
            int[] f = floor(); Near n = new Near(); double[][] walk = {way[0], way[1], way[2], F.P(0, -11)}; built(() -> { for (int c = 0; c < n2; c++) if (f[c] >= sea && f[c] < sea + FLOOR + 2 && F.V(X[c], Z[c]) < -10) { Grid.seg(X[c], Z[c], walk, n); if (n.d + .8 * fbm(X[c] / 4, Z[c] / 4, seed + 77, 2) < 1.8) { double k = hash(c, 2, seed); block(c, f[c], k < .5 ? "minecraft:smooth_sandstone" : k < .75 ? "minecraft:cut_sandstone" : k < .9 ? "minecraft:sandstone" : "minecraft:brown_terracotta", SANDSTONE); } } });
            for (double[] p : ponds) { int y = (int) p[2], hw = (int) p[3], hl = (int) p[4]; built(() -> { for (int i = -hw - 1; i <= hw + 1; i++) for (int j = -hl - 1; j <= hl + 1; j++) { double x = p[0] + i, z = p[1] + j; boolean rim = Math.abs(i) > hw || Math.abs(j) > hl; for (int q = y; q < y + 6; q++) put(x, q, z, AIR); if (rim) block(x, y - 1, z, hash(i, j, seed) < .2 ? "minecraft:sandstone" : "minecraft:cut_sandstone", SANDSTONE); else if (p[5] % 2 == 0) { put(x, y - 1, z, WATER); block(x, y - 2, z, "minecraft:calcite", CALCITE); block(x, y - 3, z, "minecraft:sandstone", SANDSTONE); } else { block(x, y - 1, z, hash(i, j, seed + 1) < .75 ? "minecraft:calcite" : "minecraft:white_concrete_powder", CALCITE); block(x, y - 2, z, "minecraft:sandstone", SANDSTONE); } }
                if (p[5] % 2 == 1) for (int k = 0; k < 2; k++) { double x = p[0] + r.integers(-hw + 1, hw), z = p[1] + r.integers(-hl + 1, hl); block(x, y, z, "minecraft:calcite", CALCITE); for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if (r.random() < .7) block(x + d[0], y, z + d[1], "minecraft:diorite_slab[type=bottom]", CALCITE); } }); }
            loose(kinds(1, 3, 4), false, 0, false); begin(land[0], land[1], 6); double[] m = moor(land, F.x, F.z); double tx = way[1][0] - way[0][0], tz = way[1][1] - way[0][1], tl = hypot(tx, tz); sign(land[0] + tx / tl * 4 - tz / tl * 2.4, land[1] + tz / tl * 4 + tx / tl * 2.4, F, "weigh.landing"); for (int i = 0; i < 7; i++) { double[] p = i < 4 ? land : way[1]; double x = p[0] + r.uniform(-15, 15), z = p[1] + r.uniform(-15, 15); Grid.seg(x, z, way, n); boolean ok = n.d > 5 && at(x, z) > 1 && at(x, z) < 9 && Math.abs(F.U(x, z)) + Math.abs(F.V(x, z) + 10) > 12; for (double[] q : ponds) ok &= Math.abs(q[0] - x) > q[3] + 3 || Math.abs(q[1] - z) > q[4] + 3; if (ok) palm(x, z, r.integers(6, 11)); }
            label(m[2] + m[0] * 30, m[3] + m[1] * 30, "eye: deck", 3); label(F.x, F.z, "aim: deck", 17); double[] a = F.P(6, -26), b = F.P(0, 0); label(a[0], a[1], "eye: court", FLOOR + 2); label(b[0], b[1], "aim: court", FLOOR + 9); a = F.P(6, -9); b = F.P(6.5, -3); label(a[0], a[1], "eye: levers", FLOOR); label(b[0], b[1], "aim: levers", FLOOR + 2); a = F.P(5, 3); b = F.P(-7, 0); label(a[0], a[1], "eye: vault", FLOOR - 8); label(b[0], b[1], "aim: vault", FLOOR - 7);
        }
        void balance() {
            for (int i = 0; i < 3; i++) { int u = 4 + 2 * i; b(u, 0, -6, "chiseled_sandstone", SANDSTONE); b(u, 1, -6, "lever[face=floor,facing=" + F.dir(0, 1) + ",powered=false]", LEAVES); F.hook("lever" + i, u, 1, -6, 0); wall(u, 0, -7, "weigh.mark" + Scale.MASS[i]); } b(10, 0, -6, "waxed_cut_copper", COPPER); b(10, 1, -6, "lever[face=floor,facing=" + F.dir(0, 1) + ",powered=false]", LEAVES); F.hook("clear", 10, 1, -6, 0); wall(10, 0, -7, "weigh.clear");
            for (int u : new int[]{4, 6, 8, 9}) b(u, 0, -4, "smooth_sandstone", SANDSTONE); F.sign(-5, 0, -7, 0, -1, "weigh.trial");
            for (int i = 0; i < 2; i++) { b(-3 + 6 * i, 4, -6 + 0, "smooth_sandstone", SANDSTONE); b(i == 0 ? -1 : 1, 7, -5, "waxed_copper_bulb[lit=false,powered=false]", COPPER); F.hook("round" + i, i == 0 ? -1 : 1, 7, -5, load[i]); }
            for (Scale.Cell q : Scale.cells(Scale.tilt(0, load[0]), 0, load[0])) F.block(q.u(), q.y(), q.v(), q.state(), q.state().contains("calcite") ? CALCITE : q.state().contains("wool") ? PLANKS_DARK : q.state().contains("chain") ? IRON : q.state().contains("blackstone") ? BRICK_BLACK : COPPER); F.hook("scale", 0, 0, 0, F.q);
        }
        /** A short text on the front of a block. */
        void wall(double u, double y, double v, String key) { b(u, y, v, "oak_wall_sign[facing=" + F.dir(0, -1) + ",waterlogged=false]", LEAVES); reads.add(new Read(key, cell(F.X(u, v), F.Z(u, v)), (int) y + F.y + sea, Sight.of(F.dir(0, -1)), true)); F.put(u, y + 1, -10, AIR); }
        void done() {
            F.reach("gate", 0, 0, -8, 1.5, 0); F.reach("levers", 6, 0, -8, 1.5, 0); F.reach("counting room", 2, -8, 0, 2, 0); F.reach("bolt", -4, -8, 0, 1.5, 0); reach("back way", out[0], FLOOR - 9, out[2], 5, 0);
            F.protect(-14, -12, -12, 13, 26, 13); look(Math.atan2(land[1] - focus[1], land[0] - focus[0]), 28, 12); pitch = 27; zoom = 1.3; finish();
        }
    }
}
