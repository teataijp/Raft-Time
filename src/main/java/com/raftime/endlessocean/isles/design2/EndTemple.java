package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 113 End Temple. A gap in a low reef, an unloading quay, three monumental flights and a dark battered temple with pale lines running up its face, set into a broken ridge under a crown of
 * leaning stones, one of them fallen. The hall lies in the body of the temple behind one door. The drowned postern on the lee shore leads to a shrine of its own, never into the hall.
 */
public final class EndTemple implements Blueprint {
    private static final String PLAN = "45.345464 36.4363 32.46 12.2637 12.7675 x1.4857";
    /** Grid width, floor of the hall, height kept above the sea. */
    public static final int GRID = 308, F = 32, HIGH = 128;
    private static final int S = EndKit.SEA;

    private static final class Kit extends EndKit { Kit(long seed) { super(GRID, HIGH, seed); } }

    /** Floor of the climb along z: hall level, landing of the relief, first landing, quay. */
    private static int climb(double z) { return z < 45 ? F : z < 55 ? F - 1 - (int) (z - 45) : z < 63 ? F - 10 : z < 73 ? F - 11 - (int) (z - 63) : z < 80 ? F - 20 : z < 90 ? F - 21 - (int) (z - 80) : 2; }
    private static boolean flight(double z) { return z >= 45 && z < 55 || z >= 63 && z < 73 || z >= 80 && z < 90; }
    private static int half(double z) { return z < 55 ? 7 : z < 63 ? 9 : z < 73 ? 9 : z < 80 ? 12 : z < 90 ? 12 : 20; }

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; boolean mirror = r.random() < .5; int side = mirror ? -1 : 1;
        // the landing of the plan is laid exactly south of the frames
        Sketch probe = new Sketch(PLAN, 260, seed, .05, mirror, 0); double[] land = probe.spot("46"); double turn = Math.atan2(land[0], land[1]); Sketch sk = new Sketch(PLAN, 260, seed, .05, mirror, turn);
        double[][] reefA = sk.line("2637"), reefB = sk.line("7675"); double[] warpX = I.noise(26, seed + 1, 3), warpZ = I.noise(26, seed + 2, 3); double wild = r.uniform(.8, 1.25), weather = r.uniform(0, 1);
        double[][] inlet = {{-side * 150, -70}, {-side * 104, -44}, {-side * 74, -34}, {-side * 58, -12}}; double[] rf = I.field((x, z, c) -> { double p = x + 5 * warpX[c], q = z + 5 * warpZ[c]; return Math.min(dist(p, q, reefA), dist(p, q, reefB)); });
        double[] s = I.field((x, z, c) -> sk.at(x + 9 * warpX[c], z + 9 * warpZ[c]));
        double[] h = I.field((x, z, c) -> {
            // high and broken on the weather side, low benches on the lee; a narrow sea cut parts the high ridge from the temple
            double lee = sm(-75, 75, x * side), v = s[c], y = v > 0 ? 1 + (6 + 8 * (1 - lee)) * sm(0, .4, v) + 13 * sm(.5, 1.7, v) * wild + (8 + 26 * (1 - lee)) * sm(1.4, 4, v) : -2 - 31 * sm(0, -.62, v), a = Math.abs(x), R = hypot(x, z);
            y += (4 * fbm(x / 34, z / 34, seed + 4, 3)) * sm(1, 9, y);
            double cut = dist(x + 7 * warpZ[c], z + 7 * warpX[c], inlet); y = Math.min(y, -13 + 60 * sm(7, 19, cut) + (cut > 19 ? 90 : 0));
            // the reef is low: three teeth and wet shelves, whatever height its strokes have in the plan
            double low = 4 * sm(15, 4, rf[c]) - 33 * sm(12, 27, rf[c]) + 2.6 * fbm(x / 7, z / 7, seed + 6, 2) - 1; if (rf[c] < 34) y = Math.min(y, Math.max(low, R < 92 && rf[c] > 22 ? y : -33));
            if (rf[c] < 27) y = Math.max(y, low);
            y = Math.max(y, z < 26 && R < 62 ? -8 + (F + 9) * sm(62, 45, R) : -33); // shoulders that carry the temple
            if (z > 26) { double st = climb(z) - 2, w = half(z) + 4, d = a - w; if (d < 34) y = d < 0 ? Math.min(st, 26) : Math.min(y, st + Math.max(0, d - 1) * (1.0 + .5 * fbm(x / 9, z / 9, seed + 7, 2))); if (d < 9) y = Math.max(y, Math.min(st, (z < 106 ? st : -33)) - Math.max(0, d) * 2.4); }
            if (z > 104) y = Math.min(y, a < 40 ? -33 + 8 * sm(24, 40, a) * sm(118, 106, z) : y);
            return Math.max(-33, Math.min(y, -33 + 70 * sm(152, 136, R))); // beyond that the sea belongs to the guardian
        });
        var cells = I.vor(6.5, 0); double[] g = I.columns(h, cells, 3.2); I.edit(g, (v, x, z, c) -> z > 40 && Math.abs(x) < half(z) + 5 ? Math.min(v, h[c]) : v); I.ground(g, BLACKSTONE);
        // vertical ranks of three dark rocks, wetter and darker low down
        double[] tone = I.noise(17, seed + 9, 3), band = I.field((x, z, c) -> 17 + .1 * x * side - .06 * z + 3 * fbm(x / 40, z / 40, seed + 14, 2)); /* one pale bed runs tilted through the whole ridge */ I.paint((c, y, m) -> m != BLACKSTONE.id ? null : cells.rd()[c] > .72 + .2 * tone[c] ? BASALT : y > S && Math.abs(y - S - band[c]) < 1.2 ? CALCITE : cells.rd()[c] < .3 + .25 * tone[c] ? DEEPSLATE : tone[c] > .3 && y > S + 12 ? TUFF : null);
        double[] gr = I.noise(9, seed + 12, 3); int[] top = I.floor(); for (int c = 0; c < I.n2; c++) { int y = top[c] - S; if (y < -8 && gr[c] > -.1) for (int k = 0; k < 2; k++) I.set(c, Math.max(1, top[c] - k), GRAVEL); else if (y >= -4 && y <= 1 && cells.rd()[c] > .55) I.set(c, top[c], PRISMARINE_DARK); }

        I.built(() -> { crown(I, seed, side); body(I); stair(I, weather); quay(I, side); gate(I); hall(I); });
        postern(I, h, side, seed); rubble(I, side);
        I.flood(); I.frames(F + 3);
        I.zone("door", -5, F + 1, 38, 4, F + 16, 39); I.zone("seal", -34, -S, -34, 33, HIGH - 1, 44); I.zone("seal", -13, 0, 45, 12, F + 34, 91); I.zone("hall", -21, F - 1, -21, 20, F + 28, 21); I.zone("hall", -5, F - 1, 19, 4, F + 16, 37);
        I.hook("gate", 0, F + 1, 40.5, 5); I.hook("quay", 0, 3, 97.5, 8); I.hook("mooring", 0, 0, 113, 8); I.hook("pass", 0, 0, 128, 12); I.hook("ring", 0, 0, 0, 156);
        I.landing(0, 97.5, 10); I.protect(-40, -S, -40, 40, HIGH - 1, 108); I.raft(side * 14, 111);
        I.mustSail("through the reef to the quay", 0, 113, 6); I.mustWalk("quay to the gate", 0, 97.5, 0, F + 1, 42.5, 3);
        I.label(0, 97, "Unloading quay"); I.label(0, 76, "First landing"); I.label(0, 59, "Guardian relief"); I.label(0, 41, "Sealed gate", F + 1); I.label(0, 0, "End Portal hall", F + 3);
        I.loose(Volume.kinds(1, 3), true, 0, true); I.pitch = 20; I.zoom = 1.1; I.yaw = 0; I.atY = 40; I.last(r.integers(0, 4)); return I;
    }

    // ---------------------------------------------------------------- the temple
    /** Distance outside the battered body at a height: an eight-sided block that leans in as it rises. */
    private static double body(double x, double y, double z) { double a = Math.abs(x), b = Math.abs(z); return Math.max(Math.max(a, b), (a + b) * .73) - (31.5 - .17 * Math.max(0, y - F + 14)); }
    private static void body(Kit I) {
        int T = F + 40;
        I.sdf((x, y, z) -> { double d = body(x, y, z); if (d > 1.6) return 1; double t = Math.abs(x) > Math.abs(z) ? z : x, m = mod(t + 4, 8); // ribs of masonry, a dark seam between two
            double lip = y > T - 3 || y > F + 21 && y < F + 23 ? 1.4 : 0; return d - (m > 1.4 && m < 6.6 ? .9 : 0) - lip; }, BRICK_DEEP, -34, 34, -10, T, -34, 34);
        // courses: black below, tide-worn deepslate, a pale string course under the cornice
        for (int c = 0; c < I.n2; c++) if (Math.abs(I.X[c]) < 36 && Math.abs(I.Z[c]) < 36) for (int y = -10; y <= T; y++) if (I.is(c, y + S, BRICK_DEEP)) { double n = hash(c, y, I.seed + 3); int q = y - F; if (q < 4 || q == 9 || q == 10 || q > 36) I.set(c, y + S, BRICK_BLACK); else if (q == 22) I.set(c, y + S, BRICK_END); else if (n < .05) I.block(c, y + S, "minecraft:cracked_deepslate_bricks", BRICK_DEEP); }
        // stepped roof with a lens of coloured light over the hall, sealed from above
        for (int k = 0; k < 6; k++) { int q = k; I.sdf((x, y, z) -> Math.max(Math.max(Math.abs(x), Math.abs(z)), (Math.abs(x) + Math.abs(z)) * .73) - (21 - q * 3), k % 2 == 0 ? BRICK_BLACK : BRICK_DEEP, -22, 22, T + 1 + k, T + 1 + k, -22, 22); }
        for (int a = -1; a < 1; a++) for (int b = -1; b < 1; b++) I.block(a + .5, T + 6, b + .5, I.lamp.light(), I.lamp.mat());
        for (int q = -1; q < 2; q++) { I.niche(-29.5 + 0, F + 14, q * 8 + .5, -1, 0); I.niche(28.5, F + 14, q * 8 + .5, 1, 0); }
    }
    /** Five to eight stones lean over the temple like a hand; one broke long ago and lies where it fell. */
    private static void crown(Kit I, long seed, int side) {
        Rng r = I.r; int n = r.choice(5, 7, 7, 8), peak = r.integers(1, n - 1), gone = (peak + r.integers(1, 3)) % n; double lean = r.uniform(.85, 1.15), twist = side * r.uniform(.1, .22);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * (.33 + 1.34 * i / (n - 1)) + r.uniform(-.05, .05), H = (i == peak ? 125 : 88 + 27 * Math.sin(Math.PI * (i + .5) / n) + r.uniform(-7, 7)), cut = i == gone ? r.uniform(.5, .6) : 1; int id = i;
            // a = 0 is south, so the approach stays open
            I.sdf((x, y, z) -> {
                double t = (y + 12) / (H + 12); if (t < 0 || t > 1) return 1; double A = a + twist * t * t, sx = Math.sin(A), sz = Math.cos(A), R = 45 + 7 * Math.sin(Math.PI * Math.min(1, t * 1.25)) - 30 * lean * Math.pow(t, 2.3), u = x * sx + z * sz - R, w = x * sz - z * sx;
                double wide = (id % 2 == 0 ? 11.5 : 9) * (1 - .74 * t * t) + .8 * Math.sin(y / 9 + id), thick = 7.6 * (1 - .66 * t); if (t > cut + .05 * Math.sin(w * .9 + id) + .03 * Math.sin(w * 2.1)) return 1;
                double d = Math.max(Math.abs(w) - wide, Math.abs(u) + Math.abs(w) * .28 - thick); if (d > 0) return d; if (u > 0 && Math.abs(w) < .8 && t > .16 && u + Math.abs(w) * .28 > thick - 1.3) return 1; return d; // a groove down the outer face
            }, id % 3 == 0 ? DEEPSLATE : id % 3 == 1 ? BLACKSTONE : BASALT, -64, 64, -12, Math.min(H, HIGH - 2), -64, 64);
        }
    }
    private static void gate(Kit I) {
        // pylon: two leaning masses and a lintel, pale lines from the stair running on up its face
        I.sdf((x, y, z) -> { double q = y - F, a = Math.abs(x); return Math.max(Math.max(a - 17.5 + .13 * q, q - 33 - (a > 7 ? 5 : 0)), Math.max(24 - z, z - 43.5 + .09 * Math.max(q, 0))); }, BRICK_BLACK, -20, 20, -6, F + 40, 23, 44);
        I.sdf((x, y, z) -> { double q = y - F, a = Math.abs(x); return Math.max(Math.abs(a - 11) - 2.4, Math.max(Math.abs(q - 17) - 13, Math.abs(z - 43 + .09 * q) - 1)); }, BRICK_DEEP, -15, 15, F + 3, F + 31, 38, 45);
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c]; if (z < 34 || z > 45 || Math.abs(Math.abs(x) - 6.5) > .6) continue; for (int y = F + 1; y < F + 36; y++) if (I.is(c, y + S, BRICK_BLACK) || I.is(c, y + S, BRICK_DEEP)) { int e = I.cell(x, z + 1); if (I.get(e, y + S) == 0) I.set(c, y + S, END_STONE); } }
        I.box(-5, F + 1, 40, 4, F + 16, 46, AIR); I.box(-5, F + 1, 17, 4, F + 13, 37, AIR); // porch and passage
        for (int k = 0; k < 4; k++) for (int q = 0; q < 2; q++) { int x = q == 0 ? -5 + k : 4 - k; for (int z = 40; z < 44; z++) I.box(x, F + 16 - (3 - k), z, x, F + 16, z, k == 3 ? AIR : BRICK_DEEP); for (int z = 19; z < 38; z++) if (k < 3) I.box(x, F + 13 - (2 - k), z, x, F + 13, z, BRICK_DEEP); }
        for (int z = 22; z < 38; z += 5) { I.box(-6, F + 1, z, -5, F + 12, z, PRISMARINE_DARK); I.box(4, F + 1, z, 5, F + 12, z, PRISMARINE_DARK); I.box(-5, F + 12, z, 4, F + 12, z, PRISMARINE_DARK); }
        for (int z = 24; z < 38; z += 5) { I.niche(-5.5, F + 4, z + .5, 1, 0); I.niche(5.5, F + 4, z + .5, -1, 0); }
        // the door: every block of the box is door; three pale bars lie across it and the light behind shows along the middle
        I.box(-5, F + 1, 38, 4, F + 16, 39, BRICK_BLACK); for (int y : new int[]{4, 9, 14}) I.box(-5, F + y, 39, 4, F + y, 39, BRICK_END); for (int y = 1; y <= 16; y++) if (y % 5 != 4) for (int x = -1; x < 1; x++) I.block(x + .5, F + y, 39.5, I.lamp.light(), I.lamp.mat());
        I.box(-6, F, 21, 5, F, 44, BRICK_DEEP); for (int z = 21; z < 45; z++) for (int q = -1; q < 2; q += 2) I.set(I.cell(q * 3 + (q > 0 ? -.5 : .5), z + .5), F + S, END_STONE);
    }
    private static double oct(double x, double z) { double a = Math.abs(x), b = Math.abs(z); return Math.max(Math.max(a, b), (a + b) * .71); }
    private static void hall(Kit I) {
        int H = F + 26;
        for (int c = 0; c < I.n2; c++) { double q = oct(I.X[c], I.Z[c]); if (q > 24) continue;
            for (int y = F; y <= H; y++) { double R = 19.5 - 1.9 * Math.floor(Math.max(0, y - F - 12) / 2.); if (q < R) I.set(c, y + S, AIR); else if (q < R + 2 && y > F + 11) I.set(c, y + S, (y - F) % 4 < 2 ? PRISMARINE_DARK : BRICK_DEEP); }
            if (q < 21) { double x = Math.abs(I.X[c]), z = Math.abs(I.Z[c]); I.set(c, F + S, Math.abs(q - 18) < .6 || Math.abs(q - 11) < .6 ? PRISMARINE_DARK : x < 1 || z < 1 ? BRICK_END : (Math.floor(I.X[c] / 2) + Math.floor(I.Z[c] / 2)) % 2 == 0 ? BRICK_DEEP : BRICK_BLACK); } }
        // eight stepped buttresses of dark prismarine, each with a lamp in its foot; none reaches the dais
        for (int i = 0; i < 8; i++) { double a = (i + .5) * TAU / 8, sx = Math.sin(a), sz = Math.cos(a);
            I.sdf((x, y, z) -> { double u = x * sx + z * sz, w = Math.abs(x * sz - z * sx), q = y - F, in = q < 5 ? 14.3 : q < 9 ? 15.4 : q < 14 ? 16.5 : 17.4 - (q - 14) * 1.05; return Math.max(Math.max(in - u, u - 22), w - (q < 5 ? 2.4 : 1.5)); }, PRISMARINE_DARK, -22, 22, F + 1, F + 24, -22, 22);
            double x = sx * 14.4, z = sz * 14.4; for (int k = 2; k < 4; k++) { int c = I.cell(x, z); I.block(x, F + k, z, I.lamp.light(), I.lamp.mat()); } }
        // dais: two low steps on every side up to the level the frames stand on
        for (int k = 0; k < 2; k++) for (int a = -7 + k; a < 7 - k + 1; a++) for (int b = -7 + k; b < 7 - k + 1; b++) { int m = Math.max(Math.abs(a), Math.abs(b)), y = F + 1 + k; if (m < 7 - k) { I.box(a, y, b, a, y, b, BRICK_DEEP); continue; }
            String up = Math.abs(a) == m && Math.abs(b) == m ? null : a == -m ? "east" : a == m ? "west" : b == -m ? "south" : "north"; if (up == null) I.box(a, y, b, a, y, b, BRICK_BLACK); else I.step(a + .5, y, b + .5, up, EndKit.PB, BRICK_BLACK, 0); }
        for (int a = -4; a < 5; a++) for (int b = -4; b < 5; b++) if (Math.max(Math.abs(a), Math.abs(b)) == 4) I.set(I.cell(a + .5, b + .5), F + 2 + S, BRICK_END); for (int a = -4; a < 5; a += 8) for (int b = -4; b < 5; b += 8) I.block(a + .5, F + 2, b + .5, I.lamp.light(), I.lamp.mat());
        for (int i = 0; i < 4; i++) { double a = i * TAU / 4; if (i == 0) continue; double x = Math.sin(a) * 19.5, z = Math.cos(a) * 19.5; int dx = -(int) Math.rint(Math.sin(a)), dz = -(int) Math.rint(Math.cos(a)); I.niche((dx > 0 ? -20.5 : dx < 0 ? 19.5 : .5), F + 5, dz > 0 ? -20.5 : dz < 0 ? 19.5 : .5, dx, dz); }
    }

    // ---------------------------------------------------------------- the way up
    private static void stair(Kit I, double weather) {
        for (int z = 44; z < 90; z++) { int y = climb(z), w = half(z); boolean st = flight(z);
            for (int x = -w - 4; x < w + 4; x++) { int c = I.cell(x + .5, z + .5), a = x < 0 ? -x - 1 : x; for (int k = 1; k < HIGH + S - y - 40 && y + k < F + 46; k++) if (z > 44 || a < 12) I.set(c, y + k + S, AIR); for (int k = y - 1; k > -14; k--) if (k > y - 5 || Mat.kind(I.get(c, k + S)) != 1) I.set(c, k + S, BRICK_DEEP);
                if (a >= w) { int up = y + (st ? 2 : 1); I.box(x, y, z, x, up, z, a == w || a == w + 3 ? BRICK_BLACK : BRICK_DEEP); continue; } // solid cheeks
                boolean pale = (a == 2 || a == 3 && z >= 80) && z < 90, worn = a < 2 && hash(x, z, I.seed + 5) < .2 + .35 * weather;
                if (st) I.step(x + .5, y, z + .5, "north", a == 2 && z < 55 ? EndKit.EB : pale && z >= 63 && z < 73 ? EndKit.EB : EndKit.PB, a == 2 && z < 73 ? BRICK_END : BRICK_BLACK, 3);
                else { I.set(c, y + S, a == 2 ? BRICK_END : (x + z & 1) == 0 ? BRICK_DEEP : BRICK_BLACK); if (worn) I.block(c, y + S, "minecraft:cracked_polished_blackstone_bricks", BRICK_BLACK); } } }
        relief(I);
        // pylons stand on the cheeks at every landing, a lamp in the face that looks down the stair
        int[][] at = {{59, 9}, {76, 12}, {91, 12}}; int[] hs = {15, 11, 8}; for (int i = 0; i < 3; i++) for (int s = -1; s < 2; s += 2) { int z = at[i][0], y = climb(z), x = s * (at[i][1] + 2) - (s > 0 ? 0 : 1), h = hs[i];
            int X = x, Y = y; I.sdf((a, b, c) -> Math.max(Math.abs(a - X - .5), Math.abs(c - z - .5)) - (2.9 - 1.3 * Math.max(0, b - Y) / h), BRICK_BLACK, x - 4, x + 5, -12, y + h, z - 4, z + 5); I.box(x - 1, y + h, z - 1, x + 1, y + h, z + 1, BRICK_END); I.box(x, y + h + 1, z, x, y + h + 1, z, BRICK_BLACK); I.block(x + .5, y + h + 2, z + .5, "minecraft:soul_lantern[hanging=false]", SOUL_FIRE); I.niche(x + .5, y + 4, z + 2.5, 0, 1); }
    }
    /** The guardian in the floor of the second landing: a long body in pale stone, four arms and one eye, flush with the paving. */
    private static void relief(Kit I) {
        String[] m = {"..#......#......#.", "...#....###....#..", "....##.#####.##...", "......##OO##......", "....##.#####.##...", "...#....###....#..", "..#......#......#.", ".........#........"};
        for (int z = 0; z < 8; z++) for (int x = 0; x < 18; x++) { char q = m[z].charAt(x); int c = I.cell(x - 9 + .5, 55 + z + .5); if (q == '#') I.set(c, F - 10 + S, PURPUR); else if (q == 'O') I.block(c, F - 10 + S, I.lamp.light(), I.lamp.mat()); else I.set(c, F - 10 + S, BRICK_BLACK); }
    }
    private static void quay(Kit I, int side) {
        for (int z = 90; z < 106; z++) for (int x = -20; x < 20; x++) { int c = I.cell(x + .5, z + .5); boolean rim = z == 105 || x == -20 || x == 19; for (int y = -33; y < 2; y++) if (rim || y > -12) I.set(c, y + S, y < 0 ? (hash(x, y * 31 + z, I.seed) < .4 ? PRISMARINE_DARK : BRICK_DEEP) : BRICK_DEEP); for (int k = 3; k < 12; k++) if (Math.abs(x + .5) < 12 || z > 93) I.set(c, k + S, AIR);
            I.set(c, 2 + S, rim ? BRICK_BLACK : x == -3 || x == 2 ? BRICK_END : (Math.floorDiv(x, 3) + z / 3) % 2 == 0 ? BRICK_DEEP : BRICK_BLACK); }
        for (int c = 0; c < I.n2; c++) if (Math.abs(I.X[c]) < 20 && I.Z[c] > 88 && I.Z[c] < 106) for (int y = 0; y < 2; y++) if (I.is(c, y + S, BRICK_DEEP)) I.block(c, y + S, hash(c, y, 9) < .5 ? "minecraft:mossy_stone_bricks" : "minecraft:prismarine_bricks", y == 0 ? PRISMARINE_BRICK : BRICK_MOSSY); // the line of the tide
        // steps down into the water at both ends, for swimmers and low hulls
        for (int q = 0; q < 2; q++) for (int k = 0; k < 4; k++) for (int z = 96; z < 101; z++) { int x = q == 0 ? -21 - k : 20 + k; for (int y = -20; y < 1 - k; y++) I.set(I.cell(x + .5, z + .5), y + S, BRICK_DEEP); I.step(x + .5, 1 - k, z + .5, q == 0 ? "east" : "west", EndKit.PB, BRICK_BLACK, 0); for (int y = 2 - k; y < 5; y++) I.set(I.cell(x + .5, z + .5), y + S, y < 0 ? WATER : AIR); }
        for (int x : new int[]{-17, -9, 8, 16}) { I.box(x, 3, 104, x, 4, 104, BRICK_BLACK); I.block(x + .5, 5, 104.5, "minecraft:polished_blackstone_brick_slab[type=bottom]", BRICK_BLACK); }
        // what the last crew unloaded
        double b = side * 14.5; I.block(b, 3, 92.5, "minecraft:barrel[facing=up]", PLANKS); I.block(b + 1, 3, 92.5, "minecraft:barrel[facing=south]", PLANKS); I.block(b, 4, 92.5, "minecraft:barrel[facing=east]", PLANKS); I.block(-b, 3, 93.5, "minecraft:chiseled_deepslate", BRICK_DEEP); I.block(-b, 4, 93.5, "minecraft:soul_lantern[hanging=false]", SOUL_FIRE);
    }

    // ---------------------------------------------------------------- away from the stair
    /** A flooded way in under the lee shore, up into a dry shrine that shows how the frames are filled. At least 20 blocks of rock lie between it and the hall. */
    private static void postern(Kit I, double[] h, int side, long seed) {
        double best = 0, a = side * 1.9; for (int k = 0; k < 24; k++) { double b = side * (1.35 + k * .055), low = 99, x = Math.sin(b) * 68, z = Math.cos(b) * 68; for (int i = 0; i < 9; i++) low = Math.min(low, I.samp(h, x + (i % 3 - 1) * 6, z + (i / 3 - 1) * 6)); double m = low; if (m > best) { best = m; a = b; } }
        double A = a, sx = Math.sin(A), sz = Math.cos(A), R = 68; double out = R; while (out < 150 && I.samp(h, sx * out, sz * out) > -14) out += 1; double O = out + 4, cx = sx * R, cz = sz * R;
        I.built(() -> { I.tube(new double[][]{{sx * O, -9, sz * O}, {sx * (O - 14), -8, sz * (O - 14)}, {sx * (R + 9), -4.5, sz * (R + 9)}}, new double[]{3.6, 2.8, 2.6}, WATER);
            I.sdf((x, y, z) -> Math.max(hypot(x - cx, z - cz) - 8.4, Math.abs(y - 4.5) - 5), BRICK_DEEP, cx - 10, cx + 10, -1, 10, cz - 10, cz + 10);
            I.sdf((x, y, z) -> { double d = hypot(x - cx, z - cz); return Math.max(d - 6.4 + (y > 6 ? (y - 6) * .9 : 0), Math.max(2 - y, y - 9)); }, null, cx - 8, cx + 8, 1, 9, cz - 8, cz + 8);
            I.tube(new double[][]{{sx * (R + 9), -5, sz * (R + 9)}, {sx * (R + 9), 1, sz * (R + 9)}, {sx * (R + 5), 2, sz * (R + 5)}}, 2.3, WATER); for (int u = 0; u < 4; u++) for (double w = -1.5; w <= 1.5; w += .5) for (double e = 0; e < 1; e += .5) { int c = I.cell(sx * (R + 7 - u + e) + sz * w, sz * (R + 7 - u + e) - sx * w), t = Math.min(1, u - 2); for (int y = t - 3; y <= t; y++) I.set(c, y + S, BRICK_DEEP); for (int y = t + 1; y < t + 4; y++) I.set(c, y + S, y < 0 ? WATER : AIR); } /* steps out of the water */ for (int c = 0; c < I.n2; c++) if (hypot(I.X[c] - cx, I.Z[c] - cz) < 13) for (int y = 0; y < 12; y++) if (I.is(c, y + S, WATER)) I.set(c, y + S, AIR); });
        for (int i = 0; i < 12; i++) { double q = i * TAU / 12; I.block(cx + Math.sin(q) * 3.4, 1, cz + Math.cos(q) * 3.4, i % 3 == 0 ? "minecraft:chiseled_polished_blackstone" : "minecraft:end_stone_bricks", BRICK_END); } I.block(cx, 1, cz, I.lamp.light(), I.lamp.mat());
        double bx = cx - sx * 5, bz = cz - sz * 5; I.chest(bx, 2, bz, "secret"); I.secret(cx, 2, cz); I.label(cx, cz, "Drowned postern", 2); I.label(sx * O, sz * O, "Way in under water", -9);
    }
    /** The broken stone of the crown lies on the shoulder below its stump, half sunk into the ground. */
    private static void rubble(Kit I, int side) {
        Rng r = I.r; double a = side * r.uniform(1.0, 1.25), x = Math.sin(a) * 58, z = Math.cos(a) * 58, b = a + side * r.uniform(.5, .9); double[][] p = new double[3][]; for (int i = 0; i < 3; i++) { double q = x + Math.sin(b) * i * 11, w = z + Math.cos(b) * i * 11; p[i] = new double[]{q, Math.max(-6, I.at(q, w)) + .8, w}; }
        I.tube(p, new double[]{5, 4.2, 1.6}, BLACKSTONE, false); for (int i = 0; i < 9; i++) { double q = x + r.uniform(-14, 14), w = z + r.uniform(-14, 14); if (Math.abs(q) < 24 && w > 30) continue; I.ball(q, I.at(q, w), w, r.uniform(1.2, 2.6), i % 2 == 0 ? BLACKSTONE : BASALT); }
    }
}
