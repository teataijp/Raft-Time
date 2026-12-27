package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 106 Reef Vault. A pearl as big as a house lies in an open shell on a knoll of coral, in the lagoon of a wooded shore. The strongroom is a well under its floor that the tide fills and empties.
 * Local axes: u right, v from the shore over the lagoon to the pearl (0, 0) and the hinge behind it; y = height above the sea.
 */
public final class ReefVault implements Blueprint {
    private static final String PLAN = "23.273342627475 22.758677 33.36 23.55 x1.4654 13.55"; private static final double RV = 7, RP = 13, CY = 6; private static final int HINGE = 13;
    @Override public Volume build(long seed) { return new Work(seed); }

    private static final class Work extends TrialKit {
        final Sketch S; final Frame F; final double[] focus, land; final double[][] way; final int side, lie; final double steps; double[] fall, pass, cellar; final Mat[] cor; final String tint;
        Work(long seed) {
            super(258, 78, seed, 24); pal = "lagoon"; temp = .8; humid = .4; relief = -.3;
            int turn = (int) (hash(seed, 3, 106) * 4); S = new Sketch(PLAN, 208, seed, .06, hash(seed, 7, 41) < .5, turn * PI / 2); focus = S.spot("55"); land = S.spot("36");
            double ax = focus[0] - land[0], az = focus[1] - land[1]; int q = Math.abs(az) >= Math.abs(ax) ? az > 0 ? 0 : 2 : ax > 0 ? 3 : 1; F = new Frame(focus[0], focus[1], 0, q); side = F.U(land[0], land[1]) > 0 ? -1 : 1; lie = (int) (hash(seed, 8, 106) * 3);
            // the shore ends in broad steps that look at the pearl
            steps = Math.min(-34, Math.max(-43, F.V(land[0], land[1]) + 17)); double[] top = F.P(0, steps - 6); double[] d = {land[0] - top[0], land[1] - top[1]}; double l = hypot(d[0], d[1]); if (l < 16) { land[0] = F.X(0, steps - 24); land[1] = F.Z(0, steps - 24); } way = new double[][]{land, {(land[0] + top[0]) / 2 + 4 * (hash(seed, 9, 106) - .5), (land[1] + top[1]) / 2 + 4 * (hash(seed, 10, 106) - .5)}, top};
            cor = hash(seed, 11, 106) < .5 ? new Mat[]{CORAL_PINK, CORAL_YELLOW, CORAL_BLUE} : new Mat[]{CORAL_RED, CORAL_PINK, CORAL_YELLOW}; tint = new String[]{"pink_terracotta", "white_terracotta", "magenta_terracotta"}[(int) (hash(seed, 12, 106) * 3)];
            ground(); shell(); pearl(); well(); stand(); terraces(); shoal(); cellar(); approach(); done();
        }

        // ------------------------------------------------------------ shore, lagoon, reef
        void ground() {
            double[] p = S.field(this), n = noise(15, seed + 1, 3), g = noise(44, seed + 2, 2), safe = free(way, 11); edit(safe, (a, x, z, c) -> Math.min(a, F.V(x, z) > steps - 12 ? sm(24, 34, Math.abs(F.U(x, z))) : 1)); fall = weather(p, safe, 1.0, 7 + r.integers(0, 6)); Line l = seg(way);
            // the widest gap in the ring is the pass
            double best = 1e9; int bi = 0; for (int i = 0; i < 48; i++) { double a = i * PI / 24, sum = 0; for (int k = 26; k < 100; k += 2) for (int o = -8; o <= 8; o += 8) { double x = F.x + Math.cos(a) * k - Math.sin(a) * o, z = F.z + Math.sin(a) * k + Math.cos(a) * o; if (inside(x, z)) sum += Math.max(0, p[cell(x, z)] + .4); } double away = Math.abs(wrap(a - Math.atan2(land[1] - F.z, land[0] - F.x))); if (away < .7) sum += 400; if (sum < best) { best = sum; bi = i; } } double pa = bi * PI / 24; pass = new double[]{Math.cos(pa), Math.sin(pa)};
            double[] h = field((x, z, c) -> { double e = p[c]; if (e < 0) return Math.max(e * 5.5 - 1 + 1.4 * n[c], 3 - sea); if (e < 1) return .4 + (2.2 + 1.4 * g[c]) * e; double raw = 2.6 + (e - 1) * (lie == 0 ? 5.5 : 3.6) + 3 * n[c] + 5 * g[c]; return Math.max(1.2, raw); });
            double[] ok = field((x, z, c) -> sm(12, 20, l.d()[c]) * sm(26, 36, hypot(F.U(x, z), F.V(x, z)))); double[] bare = scars(h, ok, r.uniform(0, 2 * PI), 2);
            // the lagoon round the pearl, a sill of reef where the ring is open
            edit(h, (a, x, z, c) -> { double u = F.U(x, z), v = F.V(x, z), d = hypot(u, v), rim = 47 + 7 * g[c] + 4 * n[c]; if (d < rim + 8 && a < 9) { double bed = -5.5 - 2 * sm(rim, rim - 14, d) + 1.3 * n[c]; if (d < rim - 6 && v > steps + 6) a = Math.min(a, bed); else if (a < 0 && d < rim + 4) a = Math.max(a, -2.4 - Math.abs(d - rim) * .5 + 1.5 * n[c]); } double t = (x - F.x) * pass[0] + (z - F.z) * pass[1], o = Math.abs(-(x - F.x) * pass[1] + (z - F.z) * pass[0]); if (t > 20 && o < 13) a = Math.min(a, -8 + Math.max(0, o - 7) * 1.6); return a; });
            edit(h, (a, x, z, c) -> { double d = l.d()[c], u = F.U(x, z), v = F.V(x, z), want = 3 + .5 * n[c]; if (v > steps - 9 && v < steps + 3 && Math.abs(u) < 17) return 3; if (d < 22) a = Math.min(a, want + 1 + Math.max(0, d - 8) * .7); return d < 20 && v < steps ? Math.max(a, want - Math.max(0, d - 5 - 2 * n[c]) * .95) : a; });
            // the knoll the shell lies on
            edit(h, (a, x, z, c) -> { double u = F.U(x, z), v = F.V(x, z), d = hypot(u, v - 2) + 2.5 * n[c]; return d < 32 ? Math.max(a, Math.min(-.6, -1 - Math.max(0, d - 17) * .75 + 1.2 * n[c])) : a; });
            // from the sea the shell shows over the wood: nothing tall stands in that line
            double sx = way[0][0] - F.x, sz = way[0][1] - F.z; double[][] sight = {{F.x + sx * 2.2, F.z + sz * 2.2}, F.P(0, steps)}; Near qs = new Near(); edit(h, (a, x, z, c) -> { if (a < 3 || F.V(x, z) > steps) return a; Grid.seg(x, z, sight, qs); return Math.min(a, 3.6 + 1.2 * n[c] + Math.max(0, qs.d - 13 - 4 * g[c]) * .7); });
            ground(h); for (int i = 0; i < 8; i++) { double in = r.uniform(-9, 5), al = r.uniform(-fall[4], fall[4]), px = fall[0] + fall[2] * in - fall[3] * al, pz = fall[1] + fall[3] * in + fall[2] * al, R = r.uniform(1.4, 3.2); if (at(px, pz) < 1) ball(px, Math.max(at(px, pz), 2 - sea) + R * .4, pz, R, STONE, R * r.uniform(.8, 1.4)); }
            loose(kinds(1), false, 0, false); int[] f = floor(); double[] sl = slope(real(f)); paint((c, Y, m) -> { if (m != STONE.id) return null; int y = Y - sea; if (Y == f[c]) { if (y < 1.8 + n[c]) return sl[c] < 1.6 || y < 0 ? SAND : SANDSTONE; if (sl[c] < 1.5) return n[c] > .35 ? MOSS : GRASS_LUSH; } if (Y >= f[c] - 2 && sl[c] < 1) return y < 3 ? SAND : DIRT; if (bare[c] > .5 || sl[c] > 1.4) return Math.floorMod((int) (y + 2.4 * g[c]), 6) == 0 ? SANDSTONE : CALCITE; return SANDSTONE; }); flood();
        }

        // ------------------------------------------------------------ the shell
        void b(double u, double y, double v, String s, Mat m) { F.block(u, y, v, "minecraft:" + s, m); }
        /** One valve: distance to its skin, 0 at the hinge to 1 at the lip, angle across the fan. */
        static double[] valve(double u, double y, double w0, double R, double lean, double spread, int ribs, boolean up) {
            double c = Math.cos(lean), s = Math.sin(lean), w = w0 * c + (y - 1) * s, h = -w0 * s + (y - 1) * c, ph = Math.atan2(u, w), rho = hypot(u, w), p = ph / spread, co = Math.cos(p * PI * ribs), Rm = R * (1.02 - .14 * p * p) * (1 + .05 * co), x = clip(rho / Rm, 0, 1);
            double dome = (up ? 1 : -1) * R * (up ? .26 : .17) * Math.pow(Math.max(0, Math.sin(PI * Math.pow(x, .8))), .8) * (1 - .35 * p * p) + 1.1 * co * clip(x * 2, 0, 1); return new double[]{Math.max(Math.max(Math.abs(h - dome) - 1.5 - (up ? 2.6 * Math.max(0, .75 - x) : 0), rho - Rm), Math.abs(ph) - spread), x, ph};
        }
        void shell() {
            int ribs = 7 + 2 * r.integers(0, 3); double R = 34 + r.uniform(-2, 4), lean = r.uniform(1.62, 1.86), spread = r.uniform(1.1, 1.3), worn = r.uniform(.15, .75); double[] chip = {r.uniform(-1, 1), r.uniform(.2, .45)};
            for (int u = -36; u <= 36; u++) for (int v = -26; v <= 34; v++) for (int y = -8; y <= 46; y++) { double w = HINGE + 2 - v; // out from the hinge towards the shore
                if (w > -26 && y > 0) { double[] a = valve(u, y, w, R, lean, spread, ribs, true); if (a[0] < 0) { double hole = fbm(u / 7., (y + v) / 7., seed + 77, 3); boolean gone = a[1] > .55 && hole > .75 - worn * .55 || Math.abs(a[2] / spread - chip[0]) < chip[1] * (a[1] - .68) * 1.6; if (!gone) skin(u, y, v, a[1], a[2] / spread, ribs, hole); } }
                if (v < HINGE + 4 && y < 9) { double[] a = valve(u, y + 2, w, 30, .06, 1.35, ribs, false); if (a[0] < 0 && hypot(u, v) > RV + 2.6) { int c = cell(F.X(u, v), F.Z(u, v)); for (int e = y - 1; e > -sea + 2 && kindOf(c, e + sea) != 1; e--) F.put(u, e, v, SANDSTONE); skin(u, y, v, a[1], a[2] / 1.35, ribs, 0); } } } // the lower valve lies full on the knoll
            // the lower valve is a clean dish under shallow water, not buried in the knoll
            for (int u = -36; u <= 36; u++) for (int v = -26; v <= HINGE + 3; v++) { int c = cell(F.X(u, v), F.Z(u, v)), top = 99; for (int y = 8; y >= -8 && top == 99; y--) if (hypot(u, v) > RV + 2.6 && valve(u, y + 2, HINGE + 2 - v, 30, .06, 1.35, ribs, false)[0] < 0) top = y; if (top < 0) for (int y = top + 1; y <= 0; y++) if (kindOf(c, y + sea) == 1 && valve(u, y, HINGE + 2 - v, R, lean, spread, ribs, true)[0] >= 0) F.put(u, y, v, y < 0 ? WATER : AIR); }
            // the hinge: a knuckle of smooth quartz with copper teeth
            F.ball(0, 2, HINGE + 3, 5.5, QUARTZ, 4.5); for (int s = -1; s <= 1; s += 2) { F.tube(new double[][]{{s * 2, 3, HINGE + 3}, {s * 12, 3, HINGE}}, new double[]{4, 2.4}, QUARTZ); for (int k = 0; k < 3; k++) b(s * (4 + 3 * k), 6 - k / 2, HINGE + 2, "waxed_oxidized_cut_copper", VERDIGRIS); }
        }
        /** Nothing of shell or pearl floats: whatever starts low over the water stands on the knoll. */
        void stand() { for (int u = -36; u <= 36; u++) for (int v = -26; v <= 24; v++) { double d = hypot(u, v); if (d < RV + 2) continue; int c = cell(F.X(u, v), F.Z(u, v)), y = -8; while (y < 2 && kindOf(c, y + sea) == 1) y++; if (y > 1) continue; int e = y, lim = d < 13.4 ? 7 : v < 9 ? 10 : 5; while (e < lim && kindOf(c, e + sea) != 1) e++; if (e < lim) for (int k = y; k < e; k++) F.put(u, k, v, k > -3 ? CALCITE : SANDSTONE); } }
        /** Plates of sandstone at the lip that turn to calcite and smooth quartz towards the hinge, tinted along the ribs. */
        void skin(int u, int y, int v, double x, double p, int ribs, double n) { double co = Math.cos(p * PI * ribs), k = hash(u * 7 + y, v * 3 + y, seed) * .16 - .08 + x; boolean ring = Math.abs(mod(x * 5, 1) - .5) < .09; if (co > .82 && x > .2) b(u, y, v, tint, TERRACOTTA_WHITE); else if (ring && x > .25) b(u, y, v, k > .7 ? "cut_sandstone" : "polished_diorite", k > .7 ? SANDSTONE : CALCITE); else if (k > .78) b(u, y, v, "smooth_sandstone", SANDSTONE); else if (k > .5) b(u, y, v, "calcite", CALCITE); else b(u, y, v, "smooth_quartz", QUARTZ); }

        // ------------------------------------------------------------ the pearl
        void pearl() {
            for (int u = -14; u <= 14; u++) for (int v = -14; v <= 14; v++) for (int y = -6; y <= 21; y++) { double d = Math.sqrt(u * u + v * v + (y - CY) * (y - CY)); if (d > RP) continue; if (y > 3 && d < RP - 1.7) { F.put(u, y, v, AIR); continue; }
                if (y == 3 && d < RP - 1.2) { double q = hypot(u, v); b(u, y, v, Math.abs(q - RV - 1) < .8 ? "waxed_oxidized_cut_copper" : Math.floorMod(rint(Math.atan2(v, u) * 8 / PI), 2) == 0 ? "calcite" : "smooth_quartz", Math.abs(q - RV - 1) < .8 ? VERDIGRIS : CALCITE); continue; }
                double sheen = fbm(u / 6. + y / 9., (v + y) / 7., seed + 61, 2); b(u, y, v, d > RP - 1 && y > 5 && sheen > .33 && hash(u * 5 + y, v, seed) < .22 ? "pearlescent_froglight[axis=y]" : sheen > .12 ? "smooth_quartz" : sheen < -.3 ? "polished_diorite" : "calcite", sheen > .33 && d > RP - 1 && y > 5 && hash(u * 5 + y, v, seed) < .22 ? AMETHYST : sheen > .12 ? QUARTZ : CALCITE); }
            // the notch: seen from the steps, as wide as three people, rimmed with copper
            for (int v = -16; v <= -9; v++) for (int u = -4; u <= 4; u++) for (int y = 3; y <= 12; y++) { double k = Math.abs(u) - 2.6 + Math.max(0, y - 8) * .75; boolean in = k <= 0 && y <= 11; if (in && y > 3) F.put(u, y, v, AIR); else if (k <= 1.1 && y > 3 && kindOf(cell(F.X(u, v), F.Z(u, v)), y + sea) == 1 && Math.sqrt(u * u + v * v + (y - CY) * (y - CY)) > RP - 1.2) b(u, y, v, "waxed_weathered_cut_copper", VERDIGRIS); }
            for (int s = -1; s <= 1; s += 2) for (double an : new double[]{.5, 1.5, 2.5}) { double a = PI / 2 + s * an * .9; int u = rint(10.2 * Math.cos(a)), v = rint(10.2 * Math.sin(a)); b(u, 4, v, "polished_diorite", CALCITE); b(u, 5, v, "sea_lantern", SEA_LANTERN); }
            // the small pearl over its lock
            for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) { double q = hypot(u, v); if (q > 2.3) continue; b(u, 3, v, "prismarine_bricks", PRISMARINE_BRICK); b(u, 2, v, "prismarine_bricks", PRISMARINE_BRICK); b(u, 4, v, "prismarine_bricks", PRISMARINE_BRICK); if (q < 1.5) { b(u, 5, v, "smooth_quartz", QUARTZ); b(u, 6, v, "waxed_oxidized_cut_copper", VERDIGRIS); } } F.ball(0, 9, 0, 2.6, SEA_LANTERN); for (int s = -1; s <= 1; s += 2) { b(s * 2, 7, 0, "waxed_copper_block", COPPER); b(s, 7, 0, "waxed_copper_block", COPPER); b(0, 7, s, "waxed_copper_block", COPPER); }
            F.bulb("lock", 0, 5, -2); b(0, 4, -2, "prismarine_bricks", PRISMARINE_BRICK); F.reach("lock", 0, 4, -4, 1.4, 0); F.sign(4, 4, -6, 0, -1, "reef.trial");
            // the way in: steps from the water's edge
            for (int v = -21; v <= -11; v++) { int y = v < -19 ? 0 : v < -17 ? 1 : v < -15 ? 2 : 3; for (int u = -4; u <= 4; u++) { if (v > -13 && Math.abs(u) > 2) continue; for (int e = -9; e <= y; e++) b(u, e, v, e == y ? Math.abs(u) == 4 ? "cut_sandstone" : "smooth_sandstone" : "sandstone", SANDSTONE); for (int e = y + 1; e < y + 7; e++) if (v < -13) F.put(u, e, v, AIR); } }
            for (int s = -1; s <= 1; s += 2) { b(s * 4, 2, -18, "prismarine_wall[up=true]", PRISMARINE_BRICK); b(s * 4, 3, -18, "sea_lantern", SEA_LANTERN); }
        }
        /** The strongroom: a round well, dry only at low water, with a stair on its wall and a hatch over the head of the stair. */
        void well() {
            for (int u = -10; u <= 10; u++) for (int v = -10; v <= 10; v++) { double q = hypot(u, v); if (q > RV + 2.6) continue; for (int y = -14; y <= 2; y++) { if (q < RV && y > -13) { if (y < 2) F.put(u, y, v, y <= -8 ? WATER : AIR); else b(u, 2, v, "prismarine_bricks", PRISMARINE_BRICK); } else b(u, y, v, y == -13 && q < RV ? Math.floorMod(u + v, 3) == 0 ? "sea_lantern" : "dark_prismarine" : Math.floorMod(y, 4) == 0 ? "smooth_quartz" : hash(u * 3 + y, v, seed) < .25 ? "prismarine" : "prismarine_bricks", y == -13 && q < RV && Math.floorMod(u + v, 3) == 0 ? SEA_LANTERN : Math.floorMod(y, 4) == 0 ? QUARTZ : PRISMARINE_BRICK); } }
            double ha = PI / 2 + side * 1.0; double hu = 6 * Math.cos(ha), hv = 6 * Math.sin(ha); for (int u = -8; u <= 8; u++) for (int v = -8; v <= 8; v++) if (hypot(u - hu, v - hv) < 2.7 && hypot(u, v) < RV - .1) { F.put(u, 3, v, AIR); F.put(u, 2, v, AIR); }
            for (int k = 0; k < 13; k++) for (int u = -7; u <= 7; u++) for (int v = -7; v <= 7; v++) { double q = hypot(u, v), an = wrap(Math.atan2(v, u) - ha + side * .28 - side * k * .27) * side; if (q >= RV || q < RV - 2.8 || Math.abs(an) > .145) continue; int y = 1 - k; if (y < -12) continue; b(u, y, v, k % 3 == 0 ? "smooth_quartz" : "prismarine_bricks", PRISMARINE_BRICK); b(u, y - 1, v, "dark_prismarine", PRISMARINE_DARK); for (int e = 1; e <= 3; e++) if (y + e > -8 && y + e <= 2 && (y + e < 2 || hypot(u - hu, v - hv) < 2.7)) F.put(u, y + e, v, AIR); }
            // the plinth in the middle and a bridge to it from the stair, seven steps down
            double ba = ha - side * .28 + side * 7 * .27; for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) { double q = hypot(u, v); if (q > 2.4) continue; for (int y = -12; y <= -6; y++) b(u, y, v, y == -6 ? q > 1.5 ? "waxed_cut_copper" : "smooth_quartz" : "prismarine_bricks", y == -6 ? COPPER : PRISMARINE_BRICK); } for (double t = 2; t < 5.2; t += .4) for (double o = -1; o <= 1; o += .5) { int u = rint(t * Math.cos(ba) - o * Math.sin(ba)), v = rint(t * Math.sin(ba) + o * Math.cos(ba)); if (hypot(u, v) > RV - 2.4) continue; b(u, -6, v, "smooth_quartz", QUARTZ); for (int y = -5; y <= -3; y++) F.put(u, y, v, AIR); }
            F.hook("well", 0, -12, 0, RV); F.hook("hatch", rint(hu), 3, rint(hv), 2.9); F.hook("reward", 0, -5, 0, 0); F.hook("reward2", rint(-Math.cos(ba)), -5, rint(-Math.sin(ba)), 0);
            // the release inside, beside the head of the stair; the shell that holds a second key
            double la = ha - side * .85; int lu = rint((RV + .4) * Math.cos(la)), lv = rint((RV + .4) * Math.sin(la)); F.bulb("latch", lu, 1, lv); for (int e = 0; e < 1; e++) b(lu, 0, lv, "smooth_quartz", QUARTZ); double sa = ba + PI; int su = rint((RV + .3) * Math.cos(sa)), sv = rint((RV + .3) * Math.sin(sa)); b(su, -4, sv, "waxed_chiseled_copper", COPPER); F.hook("clue", su, -4, sv, 0); int pu = rint(5.6 * Math.cos(sa)), pv = rint(5.6 * Math.sin(sa)); for (double t = 2; t < RV - .2; t += .4) for (double o = -.6; o <= .6; o += .4) { int u = rint(t * Math.cos(sa) - o * Math.sin(sa)), v = rint(t * Math.sin(sa) + o * Math.cos(sa)); if (hypot(u, v) < RV && kindOf(cell(F.X(u, v), F.Z(u, v)), -6 + sea) == 0) { b(u, -6, v, "smooth_quartz", QUARTZ); for (int y = -5; y <= -3; y++) F.put(u, y, v, AIR); } }
            for (int k = 0; k < 5; k++) { double an = ha + 1 + k * 1.1; int u = rint((RV + .4) * Math.cos(an)), v = rint((RV + .4) * Math.sin(an)); if (u == lu && v == lv || u == su && v == sv) continue; b(u, -2, v, "sea_lantern", SEA_LANTERN); }
            F.reach("strongroom", 0, -5, 0, 2.2, 0); F.reach("second key", pu, -5, pv, 1.5, 0); F.reach("latch", 5.4 * Math.cos(la + side * .3), 1, 5.4 * Math.sin(la + side * .3), 2, 0);
        }

        // ------------------------------------------------------------ the steps, the shoal, the cellar
        void terraces() {
            int s0 = (int) steps; for (int k = 0; k < 4; k++) for (int u = -17; u <= 17; u++) for (int v = s0; v <= s0 + 18; v++) { double d = Math.sqrt(u * u * .62 + (v - s0 + 3) * (v - s0 + 3)), lo = 3 + k * 4, hi = lo + 4; if (d < lo - (k == 0 ? 9 : 0) || d >= hi || v < s0 || v > -22) continue; int y = 2 - k; for (int e = -9; e <= y; e++) b(u, e, v, e == y ? d > hi - 1.1 ? "cut_sandstone" : (u + v) % 6 == 0 ? "prismarine_bricks" : "smooth_sandstone" : "sandstone", SANDSTONE); for (int e = y + 1; e < y + 7; e++) F.put(u, e, v, e < 0 ? WATER : AIR); }
            // stones over to the pearl
            double z0 = s0 + 14.5; int n = (int) Math.ceil((-21 - z0) / 4.2); for (int i = 0; n > 0 && i <= n; i++) { double v = z0 + (-21.5 - z0) * i / Math.max(1, n), o = 2 * Math.sin(i * 1.9 + seed) * (i % n == 0 ? 0 : 1); for (int a = -2; a <= 2; a++) for (int c = -2; c <= 2; c++) if (hypot(a, c) < 2.1) for (int e = -10; e <= 0; e++) b(rint(o) + a, e, rint(v) + c, e == 0 ? hypot(a, c) < 1.2 ? "smooth_sandstone" : "cut_sandstone" : "sandstone", SANDSTONE); }
            // the rack with rods, posts with lamps
            b(side * 9, 3, s0 - 3, "barrel[facing=up,open=false]", PLANKS); F.hook("rods", side * 9, 3, s0 - 3, 0); b(side * 9 + side, 3, s0 - 3, "stripped_jungle_log[axis=y]", LOG); b(side * 9 + side, 4, s0 - 3, "jungle_fence", LOG); b(side * 9 + side, 5, s0 - 3, "lantern[hanging=false]", LANTERN); b(side * 9 - side, 3, s0 - 3, "jungle_fence", LOG); b(side * 9 - side, 4, s0 - 3, "jungle_fence", LOG); F.sign(side * 7, 3, s0 - 1, 0, -1, "reef.rods"); F.reach("rack", side * 8, 3, s0 - 5, 2, 0); b(-side * 10, 3, s0 - 2, "stripped_jungle_log[axis=y]", LOG); b(-side * 10, 4, s0 - 2, "lantern[hanging=false]", LANTERN);
            F.hook("fishing", side * 9, 0, steps + 14, 22); F.reach("steps", 0, 1, s0 + 9, 2, 0);
        }
        /** Where the key lies: a ring of stakes round bright sand. */
        void shoal() {
            double u0 = side * 15, v0 = steps + 21; for (int u = -7; u <= 7; u++) for (int v = -7; v <= 7; v++) { double d = hypot(u, v); if (d > 6.6) continue; int g = F.at(u0 + u, v0 + v); if (d < 5 && g < 0 && g > -14) { for (int y = g; y < -3; y++) F.put(u0 + u, y, v0 + v, SAND); b(u0 + u, -4, v0 + v, hash(u, v, seed) < .12 ? "sea_lantern" : "sand", hash(u, v, seed) < .12 ? SEA_LANTERN : SAND); } }
            for (int k = 0; k < 7; k++) { double a = k * 2 * PI / 7; int u = rint(u0 + 6 * Math.cos(a)), v = rint(v0 + 6 * Math.sin(a)), g = F.at(u, v); if (g > 0 || g < -16) continue; for (int y = g - 1; y <= 1; y++) b(u, y, v, "stripped_jungle_log[axis=y]", LOG); b(u, 2, v, k % 2 == 0 ? "waxed_copper_block" : "lantern[hanging=false]", k % 2 == 0 ? COPPER : LANTERN); }
        }
        /** A hut of limestone in the wood where the salt was kept. */
        void cellar() {
            double best = 1e9; Near nw = new Near(); double wx = way[1][0], wz = way[1][1]; for (int i = 0; i < 500; i++) { double a = r.uniform(0, 2 * PI), d = r.uniform(15, 44), x = land[0] + d * Math.cos(a), z = land[1] + d * Math.sin(a); Grid.seg(x, z, way, nw); double k = Math.max(0, 13 - nw.d) * 9 + (hypot(F.U(x, z), F.V(x, z)) < 34 ? 60 : 0); int lo = 99, hi = -99; for (int p = -6; p <= 6; p += 3) for (int q = -6; q <= 6; q += 3) { int y = at(x + p, z + q); lo = Math.min(lo, y); hi = Math.max(hi, y); } k += (hi - lo) * 3 + Math.max(0, 2 - lo) * 20; if (k < best) { best = k; wx = x; wz = z; } }
            double px = land[0] - wx, pz = land[1] - wz; int q = Math.abs(px) > Math.abs(pz) ? px > 0 ? 3 : 1 : pz > 0 ? 0 : 2; Frame G = new Frame(wx, wz, Math.max(1, at(wx, wz)), q); // v points back to the landing
            G.sdf((u, y, v) -> Math.sqrt(u * u + v * v * 1.1 + Math.pow(Math.max(y, -2) * 1.25, 2)) - 6.2 - .8 * fbm(u / 3, v / 3 + y / 4, seed + 88, 2), CALCITE, -8, 8, -5, 7, -8, 8); G.air(-2, 0, -2, 2, 2, 2); G.air(0, 0, 2, 0, 1, 8); G.air(-1, 0, 7, 1, 3, 10); for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) G.block(u, -1, v, "minecraft:cut_sandstone", SANDSTONE); for (int v = 3; v <= 8; v++) if (G.at(0, v) < 0) for (int y = G.at(0, v); y < 0; y++) G.put(0, y, v, SAND);
            for (int y = 0; y <= 2; y++) for (int u = -1; u <= 1; u++) if (u != 0 || y == 2) G.block(u, y, 6, "minecraft:cut_sandstone", SANDSTONE); G.chest(-2, 0, -2, "secret"); secret(G.X(-2, -2), G.y, G.Z(-2, -2)); G.block(2, 0, -2, "minecraft:calcite", CALCITE); G.block(2, 1, -2, "minecraft:lantern[hanging=false]", LANTERN); G.block(2, 0, -1, "minecraft:calcite", CALCITE); G.block(0, 0, -2, "minecraft:barrel[facing=up,open=false]", PLANKS); G.sign(-2, 0, 2, 0, -1, "reef.secret"); G.reach("salt cellar", 0, 0, 0, 1.8, 0); cellar = new double[]{wx, wz};
        }

        void approach() {
            int[] f = floor(); Near n = new Near(); built(() -> { for (int c = 0; c < n2; c++) { if (f[c] < sea || f[c] > sea + 8 || tag[c * ny + f[c]] == BUILT) continue; Grid.seg(X[c], Z[c], way, n); if (n.d + .8 * fbm(X[c] / 4, Z[c] / 4, seed + 77, 2) < 1.7) { if (hash(c, 2, seed) < .5) block(c, f[c], "minecraft:smooth_sandstone", SANDSTONE); else set(c, f[c], PATH); } } });
            loose(kinds(1, 3, 4), false, 0, false); begin(land[0], land[1], 6); double[] m = moor(land, F.x, F.z); double tx = way[1][0] - way[0][0], tz = way[1][1] - way[0][1], tl = hypot(tx, tz); sign(land[0] + tx / tl * 4 - tz / tl * 2.6, land[1] + tz / tl * 4 + tx / tl * 2.6, F, "reef.landing"); mustSail("the pass", F.x + pass[0] * 36, F.z + pass[1] * 36, 8);
            Cell far = (x, z, c) -> { Grid.seg(x, z, way, n); double away = n.d; Grid.seg(x, z, new double[][]{{m[2] + m[0] * 40, m[3] + m[1] * 40}, F.P(0, 0)}, n); return away > 6 && n.d > 17 && F.V(x, z) < steps - 8 | hypot(F.U(x, z), F.V(x, z)) > 46 && hypot(x - cellar[0], z - cellar[1]) > 10 ? 1 : 0; };
            for (int i = 0, k = 0; i < 160 && k < 15; i++) { double x = land[0] + r.uniform(-50, 50), z = land[1] + r.uniform(-50, 50); int c = cell(x, z), y = at(x, z); if (y < 1 || y > 4 || far.at(x, z, c) == 0 || hypot(x - cellar[0], z - cellar[1]) < 11 || tag[c * ny + f[c]] == BUILT) continue; palm(x, z, r.integers(6, 11)); k++; }
            woods(() -> forest(new String[]{"jungle", "bush", "bush"}, .017, Opt.o().where(far).lo(4).on(GRASS_LUSH, MOSS)));
            // coral on the knoll, on the reef and up the shell
            for (int i = 0; i < 60; i++) { double a = r.uniform(0, 2 * PI), d = i % 2 == 0 ? r.uniform(22, 32) : r.uniform(40, 56), x = F.x + d * Math.cos(a), z = F.z + d * Math.sin(a); int g = at(x, z); double t = (x - F.x) * pass[0] + (z - F.z) * pass[1], o = Math.abs(-(x - F.x) * pass[1] + (z - F.z) * pass[0]); if (g > -2 || g < -13 || t > 15 && o < 12 || F.V(x, z) < -8 && Math.abs(F.U(x, z)) < 27) continue; double R = Math.min(-g * .55, r.uniform(1.2, 3.6)); Mat k = cor[r.integers(3)]; ball(x, g + R * .3, z, R, k, R * r.uniform(.6, 1.1)); if (r.random() < .5) ball(x + R, g + R * .2, z, R * .6, cor[r.integers(3)], R * .5); } reefs((x, z, c) -> hypot(x - F.x, z - F.z) < 60 && hypot(F.U(x, z) - side * 15, F.V(x, z) - steps - 21) > 8 && !(F.V(x, z) < -18 && Math.abs(F.U(x, z)) < 5) ? 1 : 0, .05); loose(kinds(1, 3), false, 0, false);
            label(m[2] + m[0] * 34, m[3] + m[1] * 34, "eye: deck", 3); label(F.x, F.z, "aim: deck", 14); double[] a = F.P(-side * 5, steps - 5), b = F.P(0, 2); label(a[0], a[1], "eye: steps", 4); label(b[0], b[1], "aim: steps", 13); a = F.P(1, -23); b = F.P(0, 0); label(a[0], a[1], "eye: notch", 2); label(b[0], b[1], "aim: notch", 9); a = F.P(-side * 6, -7); b = F.P(side * 2, 3); label(a[0], a[1], "eye: pearl", 5); label(b[0], b[1], "aim: pearl", 6); a = F.P(-4 * side, 1); b = F.P(0, 0); label(a[0], a[1], "eye: well", -2); label(b[0], b[1], "aim: well", -5); label(F.x + pass[0] * 48, F.z + pass[1] * 48, "eye: pass", 4); label(F.x, F.z, "aim: pass", 12);
        }
        void done() { F.protect(-37, -15, -27, 37, 48, 36); F.protect(-19, -10, steps - 5, 19, 9, steps + 19); look(Math.atan2(F.Z(0, -1) - F.z, F.X(0, -1) - F.x), 24, 8); pitch = 28; zoom = 1.3; finish(); }
    }
}
