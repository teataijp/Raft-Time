package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 101 Heart of the Tide. A spring crosses a meadow on an aqueduct of seven arches; under the tallest a moon gate frames copper petals that stand in a round basin.
 * The basin has a tide of its own, fed from the spout: three seals wait at three heights of the water.
 * Local axes: u along the aqueduct (the spring lies uphill, on the side `up`), v from the gate (-17) over the basin (0) to the dry way out (24), y from the pavement.
 */
public final class HeartOfTheTide implements Blueprint {
    private static final String PLAN = "36.234263 33.263646 24.6576 22.56 x2.5755"; private static final int FLOOR = 12, LOW = -10, RIM = 13, TOP = 21;
    /** Widths of the seven openings, from the gate to the spring. */
    private static final int[] SPAN = {13, 11, 9, 8, 7, 6, 5};
    @Override public Volume build(long seed) { return new Work(seed); }

    private static final class Work extends TrialKit {
        final Sketch S; final Frame F; final double[] focus, land; final double[][] way; final int up, lie; final double bend; double[] fall; final String[] bloom;
        Work(long seed) {
            super(266, 92, seed, 30); pal = "meadow"; temp = .05; humid = .1; relief = .55;
            int turn = (int) (hash(seed, 3, 101) * 4); S = new Sketch(PLAN, 216, seed, .07, hash(seed, 7, 41) < .5, turn * PI / 2); focus = S.spot("46"); land = S.spot("26");
            double ax = focus[0] - land[0], az = focus[1] - land[1]; int q = Math.abs(az) >= Math.abs(ax) ? az > 0 ? 0 : 2 : ax > 0 ? 3 : 1; F = new Frame(focus[0], focus[1], FLOOR, q);
            double a = 0, b = 0; for (int k = 20; k < 90; k += 5) { a += Math.max(-2, S.at(F.X(k, -17), F.Z(k, -17))); b += Math.max(-2, S.at(F.X(-k, -17), F.Z(-k, -17))); } up = a >= b ? 1 : -1; lie = (int) (hash(seed, 8, 101) * 3); bend = (hash(seed, 9, 101) - .35) * 26;
            double wx = F.X(0, -34) - land[0], wz = F.Z(0, -34) - land[1], bow = (hash(seed, 10, 101) - .5) * .4; way = new double[][]{land, {land[0] + wx * .5 - wz * bow, land[1] + wz * .5 + wx * bow}, F.P(0, -34), F.P(0, -18)};
            bloom = new String[][]{{"pink_tulip", "allium", "oxeye_daisy"}, {"cornflower", "azure_bluet", "white_tulip"}, {"poppy", "dandelion", "oxeye_daisy"}}[(int) (hash(seed, 11, 101) * 3)];
            ground(); aqueduct(); gate(); basin(); spout(); shrine(); seals(); gallery(); springhouse(); approach(); done();
        }
        /** Where the line of arches runs: straight at the gate, bending with the slope further up. */
        double line(double u) { double t = Math.max(0, u - 12) / 62; return -17 + bend * t * t * (1.5 - .5 * t); }

        // ------------------------------------------------------------ the meadow
        void ground() {
            double[] p = S.field(this), off = edt((x, z, c) -> p[c] > 0), n = noise(20, seed + 1, 3), g = noise(50, seed + 2, 2), safe = free(way, 8); edit(safe, (a, x, z, c) -> { double u = F.U(x, z) * up, v = F.V(x, z); double d = hypot(u, v), e = u > 0 ? Math.abs(v - line(u)) + Math.max(0, u - 92) : 99; return Math.min(a, sm(30, 42, Math.min(d, e + 18))); }); edit(p, (e, x, z, c) -> e > 0 ? Math.min(e, .2 * off[c]) : e); /* the plan cuts its channel with a knife: no wall along it */ fall = weather(p, safe, 1.2, 7 + r.integers(0, 6)); Line l = seg(way);
            double[] h = field((x, z, c) -> { double e = p[c]; if (e < 0) return Math.max(e * 6 - 1 + 1.4 * n[c], 3 - sea); if (e < .8) return .5 + (3 + 2 * g[c]) * e; double raw = 3.5 + (e - .8) * 5.4 + 3 * n[c] + 6 * g[c]; if (lie == 1) { double t = raw / 9, f = Math.floor(t); raw = 9 * (f + sm(.3, .9, t - f)); } return Math.max(1.5, raw); });
            // the slope the arches climb: it meets the water line at the springhouse
            edit(h, (a, x, z, c) -> { double u = F.U(x, z) * up, v = F.V(x, z); if (u > 14 && u < 150) { double d = Math.abs(v - line(Math.min(u, 78))) + Math.max(0, u - 84), want = FLOOR + TOP * sm(8, 76, u) - .3 - Math.max(0, d - 8 - 5 * g[c]) * (.75 + .5 * n[c]) + 3.2 * n[c] * sm(3, 9, d) + 2.4 * sm(4, 10, d) * fbm(x / 7, z / 7, seed + 33, 2); double lid = FLOOR + TOP * sm(8, 72, u) - .5 + Math.max(0, d - 6) * 1.2; if (d < 60) a = Math.max(Math.min(a, lid), want > 1 ? want : -99); } return a; });
            edit(h, (a, x, z, c) -> { double u = F.U(x, z), v = F.V(x, z), d = Math.max(hypot(u, Math.min(0, v + 6)) - 24, 0), e = v > 0 ? Math.max(hypot(u, v) - 26, 0) : d; if (e <= 0) return FLOOR; return e < 24 ? Math.max(Math.min(a, FLOOR + e * (u * up > 0 ? 1.4 : .7) + n[c]), e < 18 ? FLOOR * (1 - sm(3, 18, e)) + n[c] * .6 : -99) : a; });
            edit(h, (a, x, z, c) -> { if (F.V(x, z) > -24) return a; double t = clip(l.t()[c], 0, 1), d = l.d()[c], want = 2.3 + (FLOOR - 2.3) * clip((t - .08) / .7, 0, 1) - Math.max(0, d - 4.5) * .55 + .5 * n[c]; if (d < 24) a = Math.min(a, want + 1 + Math.max(0, d - 6) * .8); return d < 15 && want > a ? want : a; });
            double[] bare = scars(h, field((x, z, c) -> { double u = F.U(x, z) * up, v = F.V(x, z), d = u > 0 && u < 90 ? Math.abs(v - line(Math.min(u, 78))) : 99; return Math.min(sm(9, 16, d), Math.min(sm(30, 38, hypot(u, v)), sm(10, 16, l.d()[c]))); }), hash(seed, 12, 101) * 6.28, 3 + r.integers(0, 4));
            ground(h); for (int i = 0; i < 8; i++) { double in = r.uniform(-9, 5), al = r.uniform(-fall[4], fall[4]), px = fall[0] + fall[2] * in - fall[3] * al, pz = fall[1] + fall[3] * in + fall[2] * al, R = r.uniform(1.4, 3.4); if (at(px, pz) < 1) ball(px, Math.max(at(px, pz), 2 - sea) + R * .4, pz, R, STONE, R * r.uniform(.8, 1.5)); }
            int[] f = floor(); double[] sl = slope(real(f)); paint((c, Y, m) -> { if (m != STONE.id) return null; int y = Y - sea; if (Y == f[c]) { if (y < 1 + 1.2 * n[c]) return SAND; if (bare[c] > .5 && sl[c] > .95 && n[c] > -.2) return n[c] > .25 ? ANDESITE : STONE; if (sl[c] < 1.5) return GRASS; } if (Y >= f[c] - 3 && sl[c] < 1.1) return y < 1 ? SAND : DIRT; return Math.floorMod((int) (y + 3 * g[c]), 10) < 3 ? ANDESITE : n[c] > .3 ? CALCITE : STONE; }); flood();
        }

        // ------------------------------------------------------------ stone
        void b(double u, double y, double v, String s, Mat m) { F.block(u, y, v, "minecraft:" + s, m); }
        void fill(double u0, double y0, double v0, double u1, double y1, double v1, String s, Mat m) { for (double u = Math.min(u0, u1); u <= Math.max(u0, u1); u++) for (double y = y0; y <= y1; y++) for (double v = Math.min(v0, v1); v <= Math.max(v0, v1); v++) b(u, y, v, s, m); }
        void step(double u, double y, double v, String kind, double du, double dv, boolean top) { b(u, y, v, kind + "_stairs[facing=" + F.dir(du, dv) + ",half=" + (top ? "top" : "bottom") + "]", BRICK); }
        void ashlar(double u, double y, double v) { double k = hash(Math.round(u * 17 + y * 5), Math.round(v * 11 - y), seed); b(u, y, v, k < .7 ? "tuff_bricks" : k < .84 ? "polished_tuff" : k < .94 ? "mossy_stone_bricks" : "polished_granite", BRICK); }
        /** Seven arches that shrink as the hill rises to meet the water. */
        void aqueduct() {
            int u = -SPAN[0] / 2 - 4; double[] piers = new double[9]; int k = 0, x = -SPAN[0] / 2 - 2; piers[k++] = x; for (int w : SPAN) { x += w + 3; piers[k++] = x; } int end = x + 6;
            for (int a = -SPAN[0] / 2 - 4; a <= end; a++) { int v0 = rint(line(a)); double open = -1, half = 0, mid = 0; for (int i = 0; i < SPAN.length; i++) if (a > piers[i] + 1 && a < piers[i + 1] - 1) { mid = (piers[i] + piers[i + 1]) / 2; half = SPAN[i] / 2. + .1; double d = Math.abs(a - mid); open = TOP - 4 - half + Math.sqrt(Math.max(0, half * half - d * d)); }
                int lo = rint(line(a - 1)), hi = v0; for (int v = Math.min(lo, hi) - 1; v <= Math.max(lo, hi) + 1; v++) { int foot = Math.min(F.at(a * up, v), TOP - 2); for (int y = Math.min(foot, 0) - 3; y <= TOP - 1; y++) { if (open >= 0 && y < open && y >= foot) continue; if (y < foot - 3) continue; if (y == TOP - 3 && (v == Math.min(lo, hi) - 1 || v == Math.max(lo, hi) + 1)) b(a * up, y, v, "polished_granite", TERRACOTTA_WHITE); else ashlar(a * up, y, v); }
                    boolean side = v == Math.min(lo, hi) - 1 || v == Math.max(lo, hi) + 1; if (side) b(a * up, TOP, v, a % 6 == 0 ? "chiseled_tuff_bricks" : "tuff_bricks", BRICK); else { b(a * up, TOP - 1, v, "polished_tuff", TUFF); F.put(a * up, TOP, v, WATER); } for (int y = TOP + 1; y < TOP + 5; y++) F.put(a * up, y, v, AIR); }
                if (a == -SPAN[0] / 2 - 4) for (int v = v0 - 1; v <= v0 + 1; v++) for (int y = -3; y <= TOP + 1; y++) ashlar(a * up, y, v); }
            // buttressed feet and a lamp on every pier near the gate
            for (int i = 0; i < 4; i++) for (int s = -1; s <= 1; s += 2) for (int d = -1; d <= 1; d++) { double pu = piers[i] + d; int v = rint(line(pu)) + s * 2, foot = F.at(pu * up, v); for (int y = foot - 3; y < Math.min(foot + 5, TOP - 6); y++) ashlar(pu * up, y, v); step(pu * up, Math.min(foot + 5, TOP - 6), v, "tuff_brick", 0, -s, false); }
            // the end over the basin: a head tower, and a spout that pours into the tide
            int t = -SPAN[0] / 2 - 3; fill((t - 2) * up, -3, -19, t * up, TOP + 1, -15, "tuff_bricks", BRICK); for (int y = 1; y < TOP; y += 6) for (int v = -19; v <= -15; v += 4) b((t - 2) * up, y, v, "polished_granite", TERRACOTTA_WHITE); for (int a = -2; a <= 0; a++) for (int v = -19; v <= -15; v++) { b((t + a) * up, TOP + 2, v, "tuff_brick_slab[type=bottom]", BRICK); }
            int su = 8 * up, TO = TOP + 1; for (int v = -16; v <= -9; v++) { for (int a = -2; a <= 2; a++) { ashlar(su + a, TO - 2, v); if (Math.abs(a) == 2) b(su + a, TO - 1, v, "tuff_bricks", BRICK); else F.put(su + a, TO - 1, v, WATER); for (int y = TO; y < TO + 4; y++) if (v > -16) F.put(su + a, y, v, AIR); } if (v < -11) for (int a = -2; a <= 2; a++) for (int e = 0; e < Math.min(4, -11 - v); e++) ashlar(su + a, TO - 3 - e, v); }
            for (int a = -1; a <= 1; a++) { F.put(su + a, TO - 1, -16, WATER); F.put(su + a, TO - 2, -9, WATER); b(su + a, TO - 3, -10, "tuff_bricks", BRICK); } for (int a = -2; a <= 2; a++) b(su + a, TO - 1, -8, "polished_granite", TERRACOTTA_WHITE); for (int y = TO - 2; y <= TO - 1; y++) for (int a = -2; a <= 2; a += 4) b(su + a, y, -9, "polished_granite", TERRACOTTA_WHITE);
        }
        /** The spring falls into the tide: down to the water as it stands. */
        void spout() {
            int su = 8 * up, TO = TOP + 1;
            for (int a = -1; a <= 1; a++) F.put(su + a, TO - 2, -9, WATER); // the fall itself hangs from the tide and is the trial's
            F.span("fall", su - 1, TO - 2, -9, su + 1, TO - 2, -9);
        }
        /** The moon gate: nine blocks across, a ring of rose granite set in tuff, three water lines cut into it. */
        void gate() {
            for (int u = -8; u <= 8; u++) for (int y = 0; y <= 12; y++) { double d = hypot(u, y - 4.5); if (d < 4.75) { for (int v = -19; v <= -15; v++) F.put(u, y, v, AIR); continue; } if (d < 7.6 && Math.abs(u) <= 6) for (int v = -18; v <= -16; v++) { if (d < 6) b(u, y, v, "polished_granite", TERRACOTTA_WHITE); else ashlar(u, y, v); } }
            for (int s = -1; s <= 1; s += 2) for (int y : new int[]{1, 4, 7}) { int u = 5; while (hypot(u, y - 4.5) < 4.75) u++; b(s * u, y, -18, "prismarine_bricks", PRISMARINE_BRICK); b(s * u, y, -16, "prismarine_bricks", PRISMARINE_BRICK); } for (int u = -4; u <= 4; u++) for (int v = -19; v <= -15; v++) b(u, -1, v, Math.abs(u) < 2 ? "polished_granite" : "polished_tuff", TUFF); for (int s = -1; s <= 1; s += 2) { b(s * 5, 0, -20, "tuff_brick_wall[up=true]", BRICK); b(s * 5, 1, -20, "tuff_brick_wall[up=true]", BRICK); b(s * 5, 2, -20, "lantern[hanging=false]", LANTERN); }
        }
        void basin() {
            for (int u = -21; u <= 21; u++) for (int v = -21; v <= 21; v++) { double d = hypot(u, v); if (d > 21.4 || v < -14) continue; F.air(u, 0, v, u, 12, v); String s = d < RIM + 1.4 ? "polished_granite" : d < RIM + 2.6 ? "prismarine_bricks" : (int) (d + 2 * Math.abs(Math.atan2(v, u))) % 5 == 0 ? "polished_tuff" : "tuff_bricks"; if (d >= RIM) { b(u, -1, v, s, d < RIM + 1.4 ? TERRACOTTA_WHITE : TUFF); for (int y = LOW - 2; y < -1; y++) if (d < RIM + 1.6) { int k = y - LOW; b(u, y, v, k == 0 || k == 4 ? "prismarine_bricks" : hash(u * 3 + y, v, seed) < .2 ? "mossy_stone_bricks" : "tuff_bricks", k == 0 || k == 4 ? PRISMARINE_BRICK : BRICK); } }
                else { b(u, LOW - 1, v, (u + v) % 6 == 0 ? "sea_lantern" : d < 6 ? "polished_granite" : "prismarine_bricks", (u + v) % 6 == 0 ? SEA_LANTERN : PRISMARINE_BRICK); b(u, LOW - 2, v, "tuff_bricks", BRICK); for (int y = LOW; y < 0; y++) F.put(u, y, v, y <= LOW + 4 ? WATER : AIR); } }
            // a stair winds down the wall
            double a0 = up > 0 ? 2.5 : .15, rs = RIM - 1.6; for (int k = 0; k < 11; k++) for (int u = -RIM; u <= RIM; u++) for (int v = -RIM; v <= RIM; v++) { double d = hypot(u, v), an = wrap(Math.atan2(v, u) - a0 - (k + .5) * .2); if (d >= RIM || d < RIM - 3 || Math.abs(an) > .11) continue; for (int y = LOW; y < -k; y++) b(u, y, v, y == -k - 1 ? "polished_tuff" : "tuff_bricks", BRICK); }
        }
        /** The pedestal in the middle, two causeways to it, and the petals folded over what they keep. */
        void shrine() {
            for (int u = -5; u <= 5; u++) for (int v = -5; v <= 5; v++) { double d = hypot(u, v); if (d > 5.2) continue; for (int y = LOW; y <= 0; y++) { if (d > 4.4 && y > -1) continue; b(u, y, v, y == 0 ? d > 3.4 ? "waxed_copper_block" : "waxed_cut_copper" : y == LOW || y == LOW + 4 ? "prismarine_bricks" : "tuff_bricks", y == 0 ? COPPER : BRICK); } }
            for (int v = 5; v <= RIM; v++) for (int u = -1; u <= 1; u++) for (int s = -1; s <= 1; s += 2) { b(u, -1, s * v, "polished_granite", TERRACOTTA_WHITE); if (v % 4 == 1) for (int y = LOW; y < -1; y++) b(u, y, s * v, "tuff_bricks", BRICK); else b(u, -2, s * v, "tuff_brick_stairs[facing=" + F.dir(0, v % 4 == 2 ? -s : s) + ",half=top]", BRICK); }
            for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) for (int y = 1; y <= 7; y++) { double q = hypot(u, v), g = new double[]{0, 2.7, 3.5, 3.8, 3.4, 2.7, 1.8, .9}[y] + .35 * Math.cos(Math.atan2(v, u) * 6); double e = Math.abs(mod(Math.atan2(v, u) + .001, PI / 3) - PI / 6); if (q > g + .15 || q < g - 1.25) continue; b(u, y, v, e < .1 && y % 2 == 0 ? "waxed_copper_bulb[lit=true,powered=false]" : e < .1 ? "waxed_copper_block" : (u + v + y) % 4 == 0 ? "waxed_weathered_cut_copper" : "waxed_oxidized_cut_copper", e < .1 && y % 2 == 0 ? GLOWSTONE : e < .1 ? COPPER : VERDIGRIS); } b(0, 7, 0, "waxed_copper_block", COPPER); b(0, 6, 0, "waxed_oxidized_cut_copper", VERDIGRIS);
            b(0, 1, 0, "waxed_chiseled_copper", COPPER); b(0, 2, 0, "sea_lantern", SEA_LANTERN); F.hook("bud", 0, 1, 0, 4.4); F.hook("reward", 0, 1, 0, 0); F.hook("reward2", 0, 0, 8, 0); F.hook("tide", 0, LOW, 0, RIM);
        }
        void seals() {
            int s = -up; // low: at the foot of the pedestal. middle: on the wall at half height. high: on a pillar in the open water
            b(s * 6, LOW, 2, "polished_granite", TERRACOTTA_WHITE); F.bulb("seal", s * 6, LOW + 1, 2); shell(s * 6, LOW, 3); b(s * 6, LOW + 2, 2, "waxed_copper_block", COPPER);
            int mu = s * 11, mv = 4; for (int y = LOW; y <= LOW + 4; y++) for (int e = -1; e <= 1; e++) if (hypot(mu, mv + e) < RIM) b(mu, y, mv + e, "tuff_bricks", BRICK); F.bulb("seal", mu, LOW + 5, mv); shell(mu, LOW + 5, mv + 1);
            int hu = s * 6, hv = -7; for (int y = LOW; y <= -1; y++) { b(hu, y, hv, "tuff_bricks", BRICK); if (y < -5) { b(hu + s, y, hv, "tuff_bricks", BRICK); b(hu, y, hv - 1, "tuff_bricks", BRICK); } } b(hu + s, -1, hv, "polished_granite", TERRACOTTA_WHITE); b(hu + s, -2, hv, "tuff_bricks", BRICK); F.bulb("seal", hu, 0, hv); shell(hu + s, 0, hv); b(hu, 1, hv, "waxed_copper_block", COPPER);
            F.sign(-up * 3, 0, -13, 0, -1, "heart.trial"); F.sign(up * 6, 0, -21, 0, -1, "heart.gate");
        }
        /** A stone shell: ribs fanned over a hinge. */
        void shell(double u, double y, double v) { b(u, y, v, "calcite", CALCITE); b(u, y + 1, v, "diorite_wall[up=true]", CALCITE); }

        /** At low water a door shows in the wall: a crooked gallery with the keepers' store, then dry steps up behind the shrine. */
        void gallery() {
            for (int v = RIM - 1; v <= 27; v++) for (int u = 2; u <= 4; u++) { int k = Math.max(0, v - 14), fl = Math.min(LOW + k, 0); if (fl >= 0 && v > 26) continue; for (int y = LOW - 1; y < fl; y++) ashlar(u, y, v); if (k > 0 && fl < 0) step(u, fl, v, "tuff_brick", 0, 1, false); for (int y = fl + (k > 0 && fl < 0 ? 1 : 0); y <= Math.max(fl + 3, fl >= -3 ? 1 : 0); y++) F.put(u, y, v, y <= LOW + 3 && hypot(u, v) < 17 ? WATER : AIR); if (fl + 4 < 0) ashlar(u, fl + 4, v); }
            for (int v = RIM + 1; v <= 26; v++) for (int u : new int[]{1, 5}) for (int y = LOW - 1; y <= 0; y++) if (y < 0 || v > 20) ashlar(u, y, v); for (int v = 22; v <= 27; v++) for (int u : new int[]{1, 5}) if (v % 2 == 0) { b(u, 1, v, "tuff_brick_wall[up=true]", BRICK); }
            // side room with the store
            F.air(6, LOW, 13, 10, LOW + 2, 16); for (int u = 6; u <= 11; u++) for (int v = 12; v <= 17; v++) for (int y = LOW - 1; y <= LOW + 3; y++) if (u == 11 || v == 12 || v == 17 || y == LOW - 1 || y == LOW + 3) ashlar(u, y, v); for (int v = 13; v <= 14; v++) for (int y = LOW; y <= LOW + 1; y++) { F.put(5, y, v, AIR); } for (int u = 5; u <= 10; u++) for (int v = 13; v <= 16; v++) for (int y = LOW; y <= LOW + 2; y++) if (get(cell(F.X(u, v), F.Z(u, v)), FLOOR + y + sea) == AIR.id && hypot(u, v) < 16.95) F.put(u, y, v, WATER); else if (get(cell(F.X(u, v), F.Z(u, v)), FLOOR + y + sea) == AIR.id) ashlar(u, y, v);
            b(8, LOW + 3, 14, "sea_lantern", SEA_LANTERN); b(3, LOW + 3, 14, "sea_lantern", SEA_LANTERN); F.chest(8, LOW, 13, "secret"); F.sign(6, LOW, 15, 0, -1, "heart.secret"); double[] q = F.P(8, 14); secret(q[0], FLOOR + LOW, q[1]); F.guard(3, LOW + 1, 13, "drowned"); F.hook("gallery", 0, LOW, 0, 17);
            F.reach("keepers' store", 7, LOW, 14, 2, 0);
        }
        void springhouse() {
            int u0 = 0; for (int w : SPAN) u0 += w + 3; u0 += -SPAN[0] / 2 - 2 + 9; int v0 = rint(line(u0)), y0 = TOP; for (int u = u0 - 4; u <= u0 + 4; u++) for (int v = v0 - 5; v <= v0 + 5; v++) { for (int y = y0 - 6; y < y0; y++) ashlar(u * up, y, v); for (int y = y0; y < y0 + 12; y++) F.put(u * up, y, v, AIR); boolean wall = Math.abs(u - u0) == 4 || Math.abs(v - v0) == 5; b(u * up, y0 - 1, v, Math.abs(v - v0) <= 1 ? "polished_tuff" : "polished_granite", TUFF);
                if (wall) for (int y = y0; y < y0 + 5; y++) { if (u == u0 - 4 && Math.abs(v - v0) <= 1 && y < y0 + 3 || u == u0 && Math.abs(v - v0) == 5 && y < y0 + 3) continue; if (y == y0 + 2 && Math.abs(u - u0) == 2) continue; ashlar(u * up, y, v); } if (Math.abs(v - v0) <= 1 && u < u0 + 3 && (!wall || u == u0 - 4)) { F.put(u * up, y0, v, WATER); } else if (Math.abs(v - v0) == 2 && u < u0 + 3 && !wall) b(u * up, y0, v, "tuff_brick_slab[type=bottom]", BRICK); }
            for (int k = 0; k <= 5; k++) for (int u = u0 - 5; u <= u0 + 5; u++) for (int s = -1; s <= 1; s += 2) { if (k == 5) { b(u * up, y0 + 9, v0, "granite", TERRACOTTA); b(u * up, y0 + 10, v0, "polished_granite_slab[type=bottom]", TERRACOTTA); continue; } int v = v0 + s * (6 - k); step(u * up, y0 + 4 + k, v, "polished_granite", 0, -s, false); if (k < 5) b(u * up, y0 + 4 + k, v0 + s * (5 - k), "granite", TERRACOTTA); if (Math.abs(u - u0) == 4) for (int y = y0 + 5; y < y0 + 4 + k; y++) ashlar(u * up, y, v); if (Math.abs(u - u0) == 4) for (int y = y0 + 5; y <= y0 + 8; y++) if (Math.abs(v - v0) <= y0 + 9 - y) ashlar(u * up, y, v0 + s * Math.min(4, y0 + 9 - y)); }
            for (int y = y0 + 5; y <= y0 + 9; y++) for (int v = v0 - (y0 + 9 - y); v <= v0 + (y0 + 9 - y); v++) for (int e = -1; e <= 1; e += 2) ashlar((u0 + 4 * e) * up, y, v); b((u0 + 2) * up, y0, v0 - 3, "lantern[hanging=false]", LANTERN); b((u0 - 2) * up, y0, v0 + 3, "lantern[hanging=false]", LANTERN); for (int v = v0 - 1; v <= v0 + 1; v++) { b((u0 + 3) * up, y0, v, "mossy_cobblestone", BRICK_MOSSY); b((u0 + 3) * up, y0 + 1, v, v == v0 ? "mossy_cobblestone" : "mossy_cobblestone_slab[type=bottom]", BRICK_MOSSY); }
            spring = F.P(u0 * up, v0 + 8 * (bend > 0 ? -1 : 1)); reach("springhouse", spring[0], at(spring[0], spring[1]), spring[1], 6, 0); top = u0;
        }
        double[] spring; int top;

        // ------------------------------------------------------------ the way there
        void approach() {
            int[] f = floor(); Near n = new Near(); double[][] hill = {F.P(up * 22, -26), F.P(up * 45, rint(line(45)) - 10), F.P(up * 66, rint(line(66)) - 9), spring}; built(() -> { for (int c = 0; c < n2; c++) { double v = F.V(X[c], Z[c]); if (f[c] < sea || v > -21 && hypot(F.U(X[c], Z[c]), v) < 24) continue; Grid.seg(X[c], Z[c], way, n); double k = hash(c, 2, seed), w = .8 * fbm(X[c] / 4, Z[c] / 4, seed + 77, 2), e = n.d + w; if (e < 1.9 && f[c] < sea + FLOOR + 2) block(c, f[c], k < .45 ? "minecraft:tuff_bricks" : k < .8 ? "minecraft:polished_granite" : "minecraft:mossy_stone_bricks", BRICK); else { Grid.seg(X[c], Z[c], hill, n); if (n.d + w < 1.1 && get(c, f[c]) == GRASS.id) block(c, f[c], "minecraft:dirt_path", PATH); } } });
            // flowers of one kind in drifts, real ones, so the meadow is there whatever the pack grows
            for (int c = 0; c < n2; c++) if (get(c, f[c]) == GRASS.id && get(c, f[c] + 1) == AIR.id && f[c] > sea + 2) { double d = fbm(X[c] / 13, Z[c] / 13, seed + 51, 2), k = hash(c, 9, seed); if (d > .16 && k < .3) block(c, f[c] + 1, "minecraft:" + bloom[d > .42 ? 0 : (int) (hash(c, 4, seed) * 3)], FLOWERS); }
            for (int i = 0; i < 8; i++) { double t = (i / 2 + .5) / 4; int e = i % 2 * 2 - 1; double[] a = t < .5 ? way[0] : way[1], c = t < .5 ? way[1] : way[2]; double w = (t % .5) * 2, dx = c[0] - a[0], dz = c[1] - a[1], q = hypot(dx, dz), x = a[0] + dx * w - dz / q * 3.7 * e, z = a[1] + dz * w + dx / q * 3.7 * e; int y = at(x, z); if (y < 1 || y > FLOOR + 3 || tag[cell(x, z) * ny + y - 1 + sea] == BUILT) continue; built(() -> { block(x, y, z, "minecraft:tuff_brick_wall[up=true]", BRICK); block(x, y + 1, z, "minecraft:tuff_brick_wall[up=true]", BRICK); block(x, y + 2, z, "minecraft:lantern[hanging=false]", LANTERN); }); }
            loose(kinds(1, 3), false, 0, false); begin(land[0], land[1], 7); double[] m = moor(land, F.x, F.z);
            woods(() -> forest(new String[]{"cherry", "birch", "birch", "bush"}, .010, Opt.o().where((x, z, c) -> { Grid.seg(x, z, way, n); double away = n.d; Grid.seg(x, z, new double[][]{{m[2] + m[0] * 40, m[3] + m[1] * 40}, F.P(0, 0)}, n); double sight = n.d; Grid.seg(x, z, hill, n); double u = F.U(x, z) * up, v = F.V(x, z); return away > 9 && sight > 22 && n.d > 4 && hypot(u, v) > 30 && !(u > -12 && u < top + 12 && Math.abs(v - line(u)) < 13) ? .35 + sm(-.1, .4, fbm(x / 25, z / 25, seed + 41)) : 0; }).lo(3).on(GRASS)));
            label(m[2] + m[0] * 34, m[3] + m[1] * 34, "eye: deck", 3); label(F.X(up * 14, -10), F.Z(up * 14, -10), "aim: deck", 24); double[] a = F.P(-up * 2, -40), b = F.P(up * 3, 0); label(a[0], a[1], "eye: gate", FLOOR + 1); label(b[0], b[1], "aim: gate", FLOOR + 9); a = F.P(-up * 14, 11); b = F.P(up * 3, -6); label(a[0], a[1], "eye: basin", FLOOR + 2); label(b[0], b[1], "aim: basin", FLOOR + 1); a = F.P(-up * 13, -34); b = F.P(up * 30, line(30)); label(a[0], a[1], "eye: arches", at(a[0], a[1]) + 1); label(b[0], b[1], "aim: arches", FLOOR + 13); a = F.P(-up * 9, 6); b = F.P(0, -2); label(a[0], a[1], "eye: low", FLOOR + LOW); label(b[0], b[1], "aim: low", FLOOR + LOW + 4);
        }
        void done() {
            F.reach("gate", 0, 0, -17, 1.6, 0); F.reach("petals", 0, 0, -6, 2, 0); F.reach("low seal", -up * 6, LOW, 3, 2.5, 0); F.reach("dry way out", 3, 0, 26, 3, 0);
            F.protect(-24, LOW - 3, -22, 24, TOP + 4, 29); double[] a = F.P(up * 10, line(10) - 4), b = F.P(up * (top + 6), line(top) + 8); protect(a[0], 0, a[1], b[0], FLOOR + TOP + 12, b[1]); look(Math.atan2(land[1] - focus[1], land[0] - focus[0]), 26 * up, 18); pitch = 27; zoom = 1.3; finish();
        }
    }
}
