package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 114 The Inverted Observatory. A plateau with a stepped bowl sunk into it: three galleries go round and down to a court with a ring of rain water, and three great ribs stand on the rim and hold one
 * bronze lens over its middle. A broken drum wall is all that is left of the house above. The portal chamber lies under the court, right below the lens, behind a door at the foot of the last stair.
 */
public final class TheInvertedObservatory implements Blueprint {
    private static final String PLAN = "35.254363 37.6375 34.3656 23.46 x1.54";
    /** Levels: rim of the bowl, then the galleries down to the court, then the floor of the chamber below it. */
    private static final int RIM = 28, COURT = 10, F = -4; private static final int[] R = {47, 39, 31, 23}, Y = {22, 16, COURT};
    private static final int S = EndKit.SEA;
    private static final class Kit extends EndKit { Kit(long seed) { super(332, 112, seed); } }

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; boolean mirror = r.random() < .5; int way = r.random() < .5 ? -1 : 1, high = r.random() < .5 ? -1 : 1; Sketch probe = new Sketch(PLAN, 284, seed, .05, mirror, 0); double[] land = probe.spot("36"); Sketch sk = new Sketch(PLAN, 284, seed, .05, mirror, Math.atan2(land[0], land[1]));
        double dip = r.uniform(.05, .11), da = r.uniform(0, TAU), dx = Math.sin(da) * dip, dz = Math.cos(da) * dip, tall = r.uniform(.8, 1.25);
        double[] h = I.shape(sk, r.uniform(46, 60), dx, dz, -.1, (P, rel) -> { double hi = sm(-70, 70, P[0] * high) * sm(60, -20, P[1]); return 6 + 11 * sm(0, 1.4, rel) + 7 * sm(1.2, 3.5, rel) + hi * 34 * sm(.4, 2.2, rel) * tall + (P[2] - .5) * 9; });
        I.edit(h, (v, x, z, c) -> { double q = hypot(x, z), a = Math.abs(x); if (q < 84) { double k = sm(80, 63, q + 13 * fbm(I.chip.x()[c] / 27, I.chip.z()[c] / 27, seed + 37, 2)), y = v * (1 - k) + (RIM - 1) * k; v = v > -2 || k > .5 ? Math.max(Math.min(v, RIM + Math.max(0, q - 60) * (1 + 1.6 * I.chip.rd()[c])), y) : Math.max(v, -33 + (RIM + 32) * sm(80, 60, q)); }
            if (z > 50) { double st = z < 68 ? RIM - 1 : z < 80 ? RIM - 2 - (z - 68) : z < 88 ? 14 : z < 100 ? 13 - (z - 88) : 1, d = a - (z > 100 ? 18 : 12); if (d < 26) v = d < 0 ? st - 1 : Math.min(v, st + d * (.7 + .6 * I.chip.rd()[c])); if (d < 10) v = Math.max(v, (z < 118 ? st - 1 : -33) - Math.max(0, d) * 2.6); if (z > 118) v = Math.min(v, a < 46 ? -30 + 10 * sm(26, 46, a) * sm(132, 119, z) : v); }
            return v; });
        I.beds(h, dx, dz, r.uniform(8, 14), TUFF, CALCITE, ANDESITE, DEEPSLATE, (x, z, c) -> hypot(x, z) < 66 || Math.abs(x) < 18 && z > 50);
        int top = r.integers(82, 98); double lee = way * r.uniform(.1, 1.3), wall = r.uniform(17, 29);
        I.built(() -> { bowl(I); drum(I, way, lee, wall); ribs(I, top); up(I); down(I, way); chamber(I); }); rain(I, way);
        I.sea(); I.frames(F + 3);
        I.zone("seal", -28, -S, -23, 27, COURT, 24); I.zone("hall", -15, F - 1, -15, 14, 6, 14); I.zone("hall", -4, F - 1, -19, 3, F + 9, -15);
        I.end(0, F + 1, -26, 0, 3, 110.5, 128, 168); I.mustWalk("quay to the gate", 0, 110.5, 0, F + 1, -26.5, 3); I.protect(-58, -S, -58, 58, 111, 122);
        I.label(0, 110, "Quay"); I.label(0, 60, "Rim", RIM + 1); I.label(way * 27, 0, "Lowest gallery", Y[1]); I.label(0, 0, "End Portal chamber", F + 3); I.label(0, -26, "Sealed gate", F + 1); gallery(I, way);
        I.loose(Volume.kinds(1, 3), false, 0, true); I.last(r.integers(0, 4)); return I;
    }

    /** Terraces of the bowl. Risers of dressed stone, floors paved in rings, a low kerb toward the drop. */
    private static void bowl(Kit I) {
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], q = hypot(x, z); if (q > 58) continue; int g = q > R[0] ? -1 : q > R[1] ? 0 : q > R[2] ? 1 : 2, y = g < 0 ? RIM : Y[g];
            for (int k = y + 1 + S; k < I.ny; k++) if (I.get(c, k) != 0) I.set(c, k, AIR); for (int k = Math.max(-S + 1, y - 9); k < y; k++) I.set(c, k + S, k > y - 3 || g >= 0 ? BRICK : TUFF); double e = q - (g < 0 ? R[0] : R[Math.min(3, g + 1)]);
            I.set(c, y + S, g < 0 ? e < 1.2 ? CALCITE : q > 56.6 ? CALCITE : ((int) (Math.atan2(x, z) * 14 + 99) & 1) == 0 ? BRICK : ANDESITE : g == 2 ? BRICK : e < 1.1 ? CALCITE : ((int) (Math.atan2(x, z) * (g == 0 ? 11 : 9) + 99) & 1) == 0 ? BRICK : TUFF);
            // the risers: bands of green copper under each kerb
            if (g >= 0) { double up = R[g] - q; if (up < 1.1) for (int k = y + 1; k <= (g == 0 ? RIM : Y[g - 1]); k++) if (k == (g == 0 ? RIM : Y[g - 1]) - 1) I.set(c, k + S, VERDIGRIS); } }
    }
    /** What stands of the house: a round wall with tall openings, high at the back, broken down toward the approach. */
    private static void drum(Kit I, int way, double lee, double high) {
        double[] tear = I.noise(9, I.seed + 41, 3);
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], q = hypot(x, z); if (q < 52 || q > 56) continue; double a = Math.atan2(x, z), back = .5 - .5 * Math.cos(a + lee), t = mod(a / TAU * 24, 1); if (Math.abs(a) < .33) continue; double top = 4 + high * Math.pow(back, 1.2) + 9 * tear[c] - 5 * Math.max(0, Math.sin(a * 2 + way)); boolean pier = t < .3;
            for (int k = 1; k < top; k++) { boolean open = !pier && k > 2 && k < 12 + 3 * Math.sin(Math.PI * (t - .3) / .7); if (open && top > 6) continue; I.set(c, RIM + k + S, k == 2 ? CALCITE : k == 17 || k == 18 ? VERDIGRIS : hash(c, k, I.seed) < .1 ? BRICK_MOSSY : BRICK); } }
    }
    /** Three ribs on broad footings, curved like callipers, gripped at the top by a bronze hoop that holds the lens. */
    private static void ribs(Kit I, int top) {
        double off = Math.PI / 3;
        for (int i = 0; i < 3; i++) { double a = off + i * TAU / 3, sx = Math.sin(a), sz = Math.cos(a); double[][] p = new double[13][]; double[] w = new double[13]; for (int k = 0; k < 13; k++) { double t = k / 12., q = 57 + 9 * Math.sin(Math.PI * Math.min(1, t * 1.15)) - 42.5 * Math.pow(t, 2.1); p[k] = new double[]{sx * q, RIM - 14 + (top - RIM + 14) * Math.pow(t, .86), sz * q}; w[k] = 6.6 - 3.7 * t; }
            I.tube(p, w, BRICK); double[][] o = new double[13][]; for (int k = 0; k < 13; k++) o[k] = new double[]{p[k][0] + sx * w[k] * .72, p[k][1] + w[k] * .5, p[k][2] + sz * w[k] * .72}; I.tube(o, 1.7, CALCITE); // a pale spine down the back of each
            for (int k = 3; k < 12; k += 3) { double[] m = p[k]; double u = w[k] + .9; I.sdf((x, y, z) -> { double d = Math.sqrt((x - m[0]) * (x - m[0]) + (y - m[1]) * (y - m[1]) + (z - m[2]) * (z - m[2])); double al = (x - m[0]) * -sx * .6 + (y - m[1]) * .8 + (z - m[2]) * -sz * .6; return Math.max(d - u - 1, Math.abs(al) - 1.2); }, COPPER, m[0] - 9, m[0] + 9, m[1] - 9, m[1] + 9, m[2] - 9, m[2] + 9, false); }
            I.cyl(sx * 57, RIM - 12, RIM + 5, sz * 57, 9.5, BRICK, 7.6); I.cyl(sx * 57, RIM + 5, RIM + 5, sz * 57, 8, VERDIGRIS); }
        // the lens hangs level in a heavy hoop that all three ribs run into: thick coloured glass bulging up and down, a core of light, four bronze spokes
        int L = top; I.sdf((x, y, z) -> Math.max(Math.abs(hypot(x, z) - 13.4) - 1.9, Math.abs(y - L - .5) - 3.2), COPPER, -17, 17, L - 5, L + 5, -17, 17); I.sdf((x, y, z) -> Math.max(Math.abs(hypot(x, z) - 15.8) - 1, Math.abs(y - L - .5) - 1.4), VERDIGRIS, -18, 18, L - 3, L + 3, -18, 18);
        for (int x = -13; x < 13; x++) for (int z = -13; z < 13; z++) for (int y = -6; y < 6; y++) { double q = hypot(x + .5, z + .5); if (q > 12.2) continue; double e = Math.abs(y + .5) - 5 * Math.sqrt(Math.max(0, 1 - q * q / 152)); if (e > 0) continue; if ((x == 0 || x == -1 || z == 0 || z == -1) && (y == 0 || y == -1) && q >= 4.5) I.set(I.cell(x + .5, z + .5), L + y + S, COPPER); else if (q < 4.5 && Math.abs(y + .5) < 3) I.block(x + .5, L + y + .5, z + .5, I.lamp.light(), I.lamp.mat()); else I.block(x + .5, L + y + .5, z + .5, I.lamp.glass(), GLASS_BLUE); }
    }
    /** Quay, two flights to the rim, a gap in the wall. */
    private static void up(Kit I) {
        I.pave(-18, 100, 17, 117, 2, BRICK, ANDESITE, BRICK, 9); for (int x = -18; x < 18; x++) { int c = I.cell(x + .5, 117.5); I.set(c, 2 + S, CALCITE); for (int y = -30; y < 2; y++) I.set(c, y + S, y < 0 ? PRISMARINE_BRICK : BRICK_MOSSY); }
        int z = I.flight(0, 100, 2, -1, 12, 9, "minecraft:stone_brick", BRICK, BRICK); I.pave(-9, 80, 8, 88, 14, BRICK, ANDESITE, BRICK, 9); z = I.flight(0, 80, 14, -1, 13, 9, "minecraft:stone_brick", BRICK, BRICK); I.pave(-9, 57, 8, 66, RIM, BRICK, ANDESITE, BRICK, 12);
        for (int s = -1; s < 2; s += 2) { int x = s < 0 ? -11 : 10; for (int q = 57; q < 101; q++) { int y = q < 68 ? RIM : q < 80 ? RIM - (q - 67) : q < 88 ? 14 : 14 - (q - 87); for (int w = 0; w < 2; w++) { int c = I.cell(x + (s < 0 ? w : -w + 0) + (s < 0 ? 0 : 0) + .5, q + .5); I.foot(c, y + 2, BRICK); I.set(c, y + 2 + S, CALCITE); for (int k = 3; k < 9; k++) I.set(c, y + k + S, AIR); } }
            for (int[] p : new int[][]{{58, RIM, 13}, {84, 14, 10}, {102, 2, 9}}) { int px = x, pz = p[0], y = p[1], hh = p[2]; I.sdf((a, b, c) -> Math.max(Math.abs(a - px - .5), Math.abs(c - pz - .5)) - (2.7 - 1.1 * Math.max(0, b - y) / hh), BRICK, px - 4, px + 5, y - 14, y + hh, pz - 4, pz + 5); for (int a = -1; a < 2; a++) for (int b = -1; b < 2; b++) I.foot(I.cell(px + a + .5, pz + b + .5), y - 13, BRICK); I.box(px - 1, y + hh, pz - 1, px + 1, y + hh, pz + 1, VERDIGRIS); I.block(px + .5, y + hh + 1, pz + .5, "minecraft:lantern[hanging=false]", LANTERN); I.niche(px + .5, y + 4, pz + 2.5, 0, 1); } }
        for (int k = 0; k < 4; k++) for (int q = 107; q < 112; q++) for (int s = -1; s < 2; s += 2) { int x = s < 0 ? -19 - k : 18 + k, c = I.cell(x + .5, q + .5); I.foot(c, 1 - k, BRICK); I.block(x + .5, 1 - k, q + .5, "minecraft:stone_brick_stairs[facing=" + (s < 0 ? "east" : "west") + ",half=bottom]", BRICK); for (int y = 2 - k; y < 5; y++) I.set(c, y + S, y < 0 ? WATER : AIR); }
        I.block(way(I) * 14.5, 3, 103.5, "minecraft:barrel[facing=up]", PLANKS); I.block(way(I) * 15.5, 3, 103.5, "minecraft:barrel[facing=south]", PLANKS); I.block(way(I) * 15.5, 4, 103.5, "minecraft:cartography_table", PLANKS);
    }
    private static int way(Kit I) { return (I.seed & 1) == 0 ? 1 : -1; }
    /** The descent: a flight on every riser, each a third of the way round from the last, always on the same hand; the last one goes from the court down to the door. */
    private static void down(Kit I, int way) {
        double[] at = {0, way * 1.25, way * 2.35};
        for (int g = 0; g < 3; g++) { double a = at[g], sx = Math.sin(a), sz = Math.cos(a); int hi = g == 0 ? RIM : Y[g - 1], lo = Y[g];
            // six steps along the riser's foot, straight out from the middle, four wide
            for (int c = 0; c < I.n2; c++) { double u = I.X[c] * sx + I.Z[c] * sz, w = I.X[c] * sz - I.Z[c] * sx; if (Math.abs(w) > 3.6 || u < R[g] - 7 || u > R[g] + 1.5) continue; int k = (int) Math.floor(u - (R[g] - 6)), y = (int) clip(lo + 1 + k, lo, hi); boolean rail = Math.abs(w) > 2.6; I.foot(c, y, BRICK); for (int q = lo - 2; q < y; q++) I.set(c, q + S, BRICK); for (int q = y + 1; q < y + 6; q++) I.set(c, q + S, AIR);
                if (rail && y < hi) { I.set(c, y + S, BRICK); I.set(c, y + 1 + S, CALCITE); } else if (y > lo && y < hi && (g == 0)) I.block(c, y + S, "minecraft:stone_brick_stairs[facing=south,half=bottom]", BRICK); else I.set(c, y + S, y == hi ? CALCITE : BRICK); } }
        // along the north side of the court a trench goes down on the curve, one step at a time, to the landing before the door
        int n = COURT - F; double r0 = 23.4, r1 = 30; for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], q = hypot(x, z); if (q < r0 - 2.4 || q > r1 + 1.5) continue; double a = mod(Math.atan2(x * -way, -z), TAU); if (a > Math.PI) a -= TAU; double run = a * 26.7 - 5; if (run > n + 1 || run < -11.5) continue;
            boolean wall = q < r0 || q > r1 || run < -10; int y = run < 0 ? F : (int) Math.min(COURT, F + 1 + Math.floor(run)); if (q > r1) { for (int k = y - 3; k <= COURT; k++) I.set(c, k + S, BRICK); continue; } for (int k = F - 3; k < (wall ? COURT : y); k++) I.set(c, k + S, wall && k == COURT - 2 ? VERDIGRIS : BRICK); if (wall) { if (Math.abs(x) < 5 && q < r0 && z < -19) continue; I.set(c, COURT + S, CALCITE); if (q > r0 - 1.2 || run < -10) I.set(c, COURT + 1 + S, BRICK); continue; }
            for (int k = y + 1; k <= COURT; k++) I.set(c, k + S, AIR); I.set(c, y + S, run < 0 ? (Math.floorDiv((int) Math.floor(x), 2) & 1) == 0 ? BRICK : ANDESITE : BRICK); if (run >= 0 && y < COURT) I.block(c, y + S, "minecraft:stone_brick_stairs[facing=" + (way > 0 ? "west" : "east") + ",half=bottom]", BRICK); }
        for (int s = -1; s < 2; s += 2) I.niche(s * 6.5 - (s > 0 ? 0 : 0), F + 2, -22.5, 0, -1);
    }
    private static void chamber(Kit I) {
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], q = EndKit.oct(x, z); if (q > 21.5 || z < -21) continue; for (int y = F - 5; y < COURT; y++) I.set(c, y + S, q < 19 ? BRICK_DEEP : BRICK); if (q < 14.5) for (int y = F + 1; y < 6; y++) { double lim = 14.5 - Math.max(0, y - F - 6) * 1.1; if (q < lim) I.set(c, y + S, AIR); else if (y % 2 == 0) I.set(c, y + S, VERDIGRIS); } if (q < 15) I.set(c, F + S, Math.abs(q - 13) < .6 ? CALCITE : Math.abs(q - 9) < .6 ? VERDIGRIS : (Math.floorDiv((int) Math.floor(x), 2) + Math.floorDiv((int) Math.floor(z), 2) & 1) == 0 ? BRICK_DEEP : TUFF); }
        for (int y = F + 1; y < F + 9; y++) for (int x = -4; x < 4; x++) for (int z = -24; z < -12; z++) I.set(I.cell(x + .5, z + .5), y + S, y == F + 8 && (x == -4 || x == 3) ? BRICK_DEEP : AIR); for (int x = -4; x < 4; x++) for (int z = -21; z < -12; z++) I.set(I.cell(x + .5, z + .5), F + S, x == -2 || x == 1 ? CALCITE : BRICK_DEEP);
        I.door(-4, F + 1, -21, 3, F + 8, -20, BRICK_DEEP, CALCITE);
        // the shaft: light falls through a plug of glass four thick in the middle of the court, which nobody can lift while the guardian lives
        for (int x = -4; x < 4; x++) for (int z = -4; z < 4; z++) { double q = hypot(x + .5, z + .5); if (q > 4.4) continue; for (int y = 6; y <= COURT; y++) if (q > 3.4) I.set(I.cell(x + .5, z + .5), y + S, COPPER); else I.block(x + .5, y, z + .5, y == 7 && q < 2.6 ? I.lamp.light() : I.lamp.glass(), y == 7 && q < 2.6 ? I.lamp.mat() : GLASS_BLUE); }
        I.dais(F, BRICK_DEEP, CALCITE, "minecraft:stone_brick", BRICK); for (int s = 0; s < 3; s++) for (int k = -1; k < 2; k++) { int dx = s == 0 ? 1 : s == 1 ? -1 : 0, dz = s == 2 ? -1 : 0; I.slot(dx != 0 ? -dx * 14.5 + (dx > 0 ? 0 : 0) : k * 4 + .5, F + 2, F + 7, dx != 0 ? k * 4 + .5 : 14.5, dx, dz, CALCITE); }
        for (int q = 0; q < 4; q++) { double x = (q & 1) == 0 ? -9.5 : 9.5, z = (q & 2) == 0 ? -9.5 : 9.5; I.box(x, F + 1, z, x, F + 1, z, CALCITE); I.block(x, F + 2, z, I.lamp.light(), I.lamp.mat()); }
    }
    /** A ring of rain water in the court with one drain, and a channel on the lee side that ends in a spout over the sea. */
    private static void rain(Kit I, int way) {
        I.built(() -> { for (int c = 0; c < I.n2; c++) { double q = hypot(I.X[c], I.Z[c]); if (q > 17.6 && q < 20.4 && !(Math.abs(I.X[c]) < 7 && I.Z[c] < 0) && !(Math.abs(I.X[c]) < 3 && I.Z[c] > 0)) { I.set(c, COURT - 1 + S, PRISMARINE_BRICK); I.set(c, COURT + S, WATER); } else if (Math.abs(q - 17) < .6 || Math.abs(q - 21) < .6) if (I.is(c, COURT + S, BRICK)) I.set(c, COURT + S, VERDIGRIS); } });
    }
    
    /** A cabinet in the second gallery: the astronomers' store, behind an open arch on the far side of the bowl from the stairs. */
    private static void gallery(Kit I, int way) {
        double a = -way * 1.5, sx = Math.sin(a), sz = Math.cos(a); int y = Y[1]; I.built(() -> { I.sdf((x, b, z) -> { double u = x * sx + z * sz, w = Math.abs(x * sz - z * sx); return Math.max(Math.max(37 - u, u - 50), Math.max(w - 3.2, Math.max(y + 1 - b, b - y - 5 + Math.max(0, w - 1.5)))); }, null, -52, 52, y, y + 7, -52, 52); I.sdf((x, b, z) -> { double u = x * sx + z * sz, w = Math.abs(x * sz - z * sx); return Math.max(Math.max(38 - u, u - 51), Math.max(w - 4, Math.abs(b - y - .5) - .6)); }, TUFF, -52, 52, y - 1, y + 1, -52, 52); });
        double x = sx * 47, z = sz * 47; I.chest(x, y + 1, z, "secret"); I.secret(sx * 44, y + 1, sz * 44); I.label(sx * 44, sz * 44, "Astronomers' store", y + 1); int c = I.cell(sx * 45 + sz * 2, sz * 45 - sx * 2); I.block(c, y + 1 + S, "minecraft:lantern[hanging=false]", LANTERN); c = I.cell(sx * 45 - sz * 2, sz * 45 + sx * 2); I.block(c, y + 1 + S, "minecraft:bookshelf", PLANKS); I.mustWalk("to the astronomers' store", 0, 110.5, sx * 44, y + 1, sz * 44, 3);
    }
}
