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

    /** What a seed decides for the whole island: side of the high shoulder, side of the postern, dip of all beds. */
    private static final class Lie { int high, door; double dipX, dipZ, doorAt; double[][] path; double[] mouth, shrine; double[] slip; double broken; void mouthOf(double a) { broken = a; } }

    /** Big plates of rock some fifty blocks wide: middle and a random number of the one a point lies on. */
    private static double[] plate(double x, double z, double size, long s) {
        double gx = Math.floor(x / size), gz = Math.floor(z / size), best = 1e9; double[] o = new double[3]; for (int i = -1; i < 2; i++) for (int k = -1; k < 2; k++) { long a = (long) gx + i, b = (long) gz + k; double px = (a + .18 + .64 * hash(a, b, s)) * size, pz = (b + .18 + .64 * hash(a, b, s + 50)) * size, d = hypot(x - px, z - pz); if (d < best) { best = d; o[0] = px; o[1] = pz; o[2] = hash(a, b, s + 99); } } return o;
    }

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; boolean mirror = r.random() < .5; int side = mirror ? -1 : 1; Lie L = new Lie(); L.high = r.random() < .5 ? -1 : 1; L.door = r.random() < .5 ? -1 : 1; double dip = r.uniform(.12, .2), da = L.high * r.uniform(.9, 1.9); L.dipX = Math.sin(da) * dip; L.dipZ = Math.cos(da) * dip;
        // the landing of the plan is laid exactly south of the frames; the reef arms are drawn by hand below
        String plan = PLAN.replace("12.2637 12.7675 ", ""); Sketch probe = new Sketch(plan, 236, seed, .05, mirror, 0); double[] land = probe.spot("46"); Sketch sk = new Sketch(plan, 236, seed, .05, mirror, Math.atan2(land[0], land[1]));
        double wild = r.uniform(.85, 1.2), weather = r.uniform(0, 1), sizeOf = r.uniform(44, 58); double[] warpX = I.noise(24, seed + 1, 3), warpZ = I.noise(24, seed + 2, 3); var chip = I.vor(5, 0);
        // a narrow sea cut parts the high shoulder from the temple; on the other side a terrace has slid toward the water
        double ia = r.uniform(1.75, 2.5) * -L.door, ib = ia + r.uniform(-.25, .25); double[][] inlet = {{Math.sin(ia) * 150, Math.cos(ia) * 150}, {Math.sin(ia) * 100, Math.cos(ia) * 100}, {Math.sin(ib) * 68, Math.cos(ib) * 68}};
        double sa = L.door * r.uniform(2.35, 2.8); L.slip = new double[]{Math.sin(sa) * 84, Math.cos(sa) * 84, r.uniform(20, 28)};
        double[] s = I.field((x, z, c) -> sk.at(x + 8 * warpX[c], z + 8 * warpZ[c]));
        double[] h = I.field((x, z, c) -> {
            // which plate: asked at the middle of a small column, so that only the edges of the plates are broken into columns and their tops stay quiet
            double qx = chip.x()[c], qz = chip.z()[c]; int q = I.cell(qx, qz); double wx = qx + 7 * warpZ[q], wz = qz + 7 * warpX[q], v = s[q], R = hypot(x, z), a = Math.abs(x); double[] P = plate(wx, wz, sizeOf, seed + 20);
            double hi = sm(-60, 60, P[0] * L.high), rel = sk.at(P[0], P[1]), base = (5 + 9 * sm(0, 1.6, rel) + 12 * sm(1.2, 3.6, rel)) * (.62 + .1 * hi) + hi * 38 * sm(.5, 2.6, rel) * wild + (P[2] - .5) * (7 + 8 * hi);
            double y = v > 0 ? base - (x - P[0]) * L.dipX - (z - P[1]) * L.dipZ : -2 - 31 * sm(0, -.55, v);
            if (v > 0 && v < .34 && fbm(qx / 38, qz / 38, seed + 31, 2) > -.15 + .5 * hi) y = Math.min(y, 2 + 1.6 * chip.rd()[c]); // a wet ledge at the foot, more of it on the lee side
            if (v > 0) y = Math.max(y, 1.4) + .7 * fbm(x / 15, z / 15, seed + 4, 2);
            double sd = hypot(qx - L.slip[0], (qz - L.slip[1]) * 1.25) + 13 * fbm(qx / 21, qz / 21, seed + 33, 2) - L.slip[2]; if (sd < 0 && v > 0) y = Math.min(y, 5 + .22 * ((x - L.slip[0]) * Math.sin(sa) * -1 + (z - L.slip[1]) * Math.cos(sa) * -1) + 5 * (P[2] - .5)); // the slid terrace lies lower and tilts to the sea
            double cut = dist(qx + 6 * warpZ[q], qz + 6 * warpX[q], inlet); if (cut < 11) y = Math.min(y, -15 + 9 * sm(5, 11, cut)); else if (cut < 26) y = Math.min(y, y * .5 + 9); // cliffs of the cut step down once
            if (z < 26 && R < 64) y = Math.max(y, -8 + (F + 9) * sm(64, 46, R)); // shoulders that carry the temple
            if (z > 26) { double st = climb(z) - 2, w = half(z) + 4, d = a - w; if (d < 30) y = d < 0 ? Math.min(st, 26) : Math.min(y, st + 1 + d * (.8 + .5 * chip.rd()[c])); if (d < 9) y = Math.max(y, Math.min(st, (z < 106 ? st : -33)) - Math.max(0, d) * 2.4); }
            if (z > 104) y = Math.min(y, a < 44 ? -30 + 10 * sm(24, 44, a) * sm(116, 106, z) : y);
            return Math.max(-33, Math.min(y, -33 + 70 * sm(152, 136, R))); // beyond that the sea belongs to the guardian
        });
        reef(I, h, seed); double[] sheer = I.edit(I.field((x, z, c) -> 0), (v, x, z, c) -> h[c] - Math.min(I.samp(h, x + 4, z), Math.min(I.samp(h, x - 4, z), Math.min(I.samp(h, x, z + 4), I.samp(h, x, z - 4)))));
        fans(I, h, L, inlet, seed); shorePath(I, h, L, s); I.ground(h, BLACKSTONE);
        // the beds all tilt one way: a pale one, a tuff one above it, darker rock below; seen in the cliffs, never as a stripe over the quiet tops
        double[] tone = I.noise(30, seed + 9, 3); double off = r.uniform(9, 16); int[] top = I.floor();
        I.paint((c, y, m) -> { if (m != BLACKSTONE.id) return null; double e = y - S - off + I.X[c] * L.dipX + I.Z[c] * L.dipZ + 1.2 * tone[c]; boolean under = y < top[c]; return under && e > 0 && e < 1.7 ? CALCITE : under && e >= 1.7 && e < 5 ? TUFF : under && (e > 17 && e < 19.5) ? BASALT : y < S - 1 || e < -14 ? DEEPSLATE : tone[c] > .28 ? BASALT : null; });
        double[] gr = I.noise(9, seed + 12, 3); for (int c = 0; c < I.n2; c++) { int y = top[c] - S; if (y < -8 && gr[c] > -.1) for (int k = 0; k < 2; k++) I.set(c, Math.max(1, top[c] - k), GRAVEL); else if (y >= -3 && y <= 0 && chip.rd()[c] > .6) I.set(c, top[c], PRISMARINE_DARK); else if (y > 2 && sheer[c] > 7 && chip.rd()[c] > .55) { if (chip.e()[c] > 1 && dist(I.X[c], I.Z[c], L.path) > 5) I.set(c, top[c] + 1, chip.rd()[c] > .8 ? BASALT : BLACKSTONE); } } // chips only along the edges

        I.built(() -> { crown(I, L); body(I); stair(I, weather); quay(I, side); gate(I); hall(I); });
        postern(I, L); rubble(I, L);
        I.flood(); I.frames(F + 3);
        I.zone("door", -5, F + 1, 38, 4, F + 16, 39); I.zone("seal", -34, -S, -34, 33, HIGH - 1, 44); I.zone("seal", -13, 0, 45, 12, F + 34, 91); I.zone("hall", -21, F - 1, -21, 20, F + 28, 21); I.zone("hall", -5, F - 1, 19, 4, F + 16, 37);
        I.hook("gate", 0, F + 1, 40.5, 5); I.hook("quay", 0, 3, 97.5, 8); I.hook("mooring", 0, 0, 113, 8); I.hook("pass", 0, 0, 128, 12); I.hook("ring", 0, 0, 0, 156);
        I.landing(0, 97.5, 10); I.protect(-40, -S, -40, 40, HIGH - 1, 108); I.raft(side * 14, 111);
        I.mustSail("through the reef to the quay", 0, 113, 6); I.mustWalk("along the shore to the postern", 0, 97.5, L.mouth[0], 3, L.mouth[1], 4); I.mustWalk("quay to the gate", 0, 97.5, 0, F + 1, 42.5, 3);
        I.label(0, 97, "Unloading quay"); I.label(0, 76, "First landing"); I.label(0, 59, "Guardian relief"); I.label(0, 41, "Sealed gate", F + 1); I.label(0, 0, "End Portal hall", F + 3);
        I.loose(Volume.kinds(1, 3), false, 0, true); I.pitch = 20; I.zoom = 1.1; I.yaw = 0; I.atY = 40; I.last(r.integers(0, 4)); return I;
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
    /** Five to eight stones lean over the temple like a hand, highest where the seed wants it; one or two broke long ago and lie where they fell. */
    private static void crown(Kit I, Lie L) {
        Rng r = I.r; int n = r.choice(5, 6, 7, 7, 8), peak = r.integers(1, n - 1), gone = (peak + r.integers(1, 3)) % n, two = n > 6 && r.random() < .5 ? (gone + 2) % n : -1; if (two == peak) two = -1; double lean = r.uniform(.8, 1.2), twist = r.choice(-1, 1) * r.uniform(.05, .3), fall = r.uniform(9, 17), low = r.uniform(74, 88);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * (.33 + 1.34 * i / (n - 1)) + r.uniform(-.07, .07), H = i == peak ? 125 : Math.max(low, 122 - fall * Math.abs(i - peak)) + r.uniform(-6, 6), cut = i == gone ? r.uniform(.42, .58) : i == two ? r.uniform(.62, .75) : 1; int id = i; if (i == gone) L.mouthOf(a);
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
            if (q < 21) { double x = Math.abs(I.X[c]), z = Math.abs(I.Z[c]); I.set(c, F + S, Math.abs(q - 18) < .6 ? BRICK_END : Math.abs(q - 11) < .6 ? PRISMARINE_DARK : x < 1 || z < 1 ? BRICK_END : (Math.floor(I.X[c] / 2) + Math.floor(I.Z[c] / 2)) % 2 == 0 ? BRICK_DEEP : BRICK_BLACK); } }
        // eight stepped buttresses of dark prismarine, each with a lamp in its foot; none reaches the dais
        for (int i = 0; i < 8; i++) { double a = (i + .5) * TAU / 8, sx = Math.sin(a), sz = Math.cos(a);
            I.sdf((x, y, z) -> { double u = x * sx + z * sz, w = Math.abs(x * sz - z * sx), q = y - F, in = q < 5 ? 14.3 : q < 9 ? 15.4 : q < 14 ? 16.5 : 17.4 - (q - 14) * 1.05; return Math.max(Math.max(in - u, u - 22), w - (q < 5 ? 2.4 : 1.5)); }, PRISMARINE_DARK, -22, 22, F + 1, F + 24, -22, 22);
            double x = sx * 14.4, z = sz * 14.4; for (int k = 2; k < 4; k++) { int c = I.cell(x, z); I.block(x, F + k, z, I.lamp.light(), I.lamp.mat()); } }
        for (int q = 0; q < 4; q++) { double x = (q & 1) == 0 ? -12.5 : 12.5, z = (q & 2) == 0 ? -12.5 : 12.5; I.box(x, F + 1, z, x, F + 1, z, BRICK_END); I.block(x, F + 2, z, I.lamp.light(), I.lamp.mat()); I.block(x, F + 3, z, "minecraft:end_stone_brick_slab[type=bottom]", BRICK_END); } // lights in the four corners
        // dais: two low steps on every side up to the level the frames stand on
        for (int k = 0; k < 2; k++) for (int a = -7 + k; a < 7 - k + 1; a++) for (int b = -7 + k; b < 7 - k + 1; b++) { int m = Math.max(Math.abs(a), Math.abs(b)), y = F + 1 + k; if (m < 7 - k) { I.box(a, y, b, a, y, b, BRICK_DEEP); continue; }
            String up = Math.abs(a) == m && Math.abs(b) == m ? null : a == -m ? "east" : a == m ? "west" : b == -m ? "south" : "north"; if (up == null) I.box(a, y, b, a, y, b, BRICK_BLACK); else I.step(a + .5, y, b + .5, up, EndKit.PB, BRICK_BLACK, 0); }
        for (int a = -4; a < 5; a++) for (int b = -4; b < 5; b++) if (Math.max(Math.abs(a), Math.abs(b)) == 4) I.set(I.cell(a + .5, b + .5), F + 2 + S, BRICK_END); for (int a = -4; a < 5; a += 8) for (int b = -4; b < 5; b += 8) I.block(a + .5, F + 2, b + .5, I.lamp.light(), I.lamp.mat());
        // tall slots of light in the three closed walls, glass flush with the stone and the lamps behind it; a ring of lamps set into the vault, and one great lens in its crown
        for (int i = 1; i < 4; i++) for (int k = -1; k < 2; k++) { int dx = i == 1 ? -1 : i == 3 ? 1 : 0, dz = i == 2 ? 1 : 0, wall = dx + dz > 0 ? -20 : 19; for (int y = F + 3; y < F + 12; y++) { double x = dx != 0 ? wall + .5 : k * 4 + .5, z = dx != 0 ? k * 4 + .5 : wall + .5; if (y == F + 3 || y == F + 11) { I.set(I.cell(x, z), y + S, BRICK_END); continue; } I.block(x, y, z, I.lamp.glass(), GLASS_BLUE); I.block(x - dx, y, z - dz, y % 2 == 0 ? I.lamp.light() : "minecraft:ochre_froglight", I.lamp.mat()); I.set(I.cell(x - 2 * dx, z - 2 * dz), y + S, BRICK_DEEP); } }
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], q = oct(x, z); if (q > 16) continue; int y = F + S + 12; while (y < H + S + 3 && I.get(c, y) == 0) y++; if (Mat.kind(I.get(c, y)) != 1) continue; boolean lens = hypot(x, z) < 3, ring = q > 12.6 && q < 13.6 && (Math.floorMod((int) Math.floor(x), 3) == 0 || Math.floorMod((int) Math.floor(z), 3) == 0); if (lens || ring) I.block(c, y, lens ? I.lamp.light() : "minecraft:ochre_froglight", lens ? I.lamp.mat() : GLOWSTONE); else if (hypot(x, z) < 4.4) I.set(c, y, BRICK_END); }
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
    /** Two low arms of reef reach out from the shores and leave one gap before the quay, with a taller tooth on either side of it: a gate of rock with the lit stair in it, seen from the deck. */
    private static void reef(Kit I, double[] h, long seed) {
        Rng r = I.r; double gap = r.uniform(17, 21), mid = r.uniform(-6, 6);
        for (int q = -1; q < 2; q += 2) {
            double far = r.uniform(70, 96), bend = r.uniform(118, 132), end = r.uniform(130, 137); int S1 = q; double[][] p = spline(new double[][]{{q * (far + 8), r.uniform(58, 74)}, {q * far, 98}, {q * (far * .62 + 6), bend}, {mid + q * (gap + 7), end}}, 8); double hole = r.uniform(.25, .6), hw = r.uniform(.04, .08), teeth = r.uniform(5, 8); Near n = new Near();
            I.edit(h, (v, x, z, c) -> { seg(x + 3 * fbm(x / 11, z / 11, seed + 61, 2), z + 3 * fbm(x / 11, z / 11, seed + 62, 2), p, n); double w = 7.5 - 2 * n.t, open = Math.min(1, Math.abs(n.t - hole) / hw), saw = 2.2 + 1.8 * Math.sin(n.t * 34 + S1) + 2 * fbm(x / 6, z / 6, seed + 63, 2) + (teeth - 3) * sm(.9, 1, n.t); double y = (open < 1 ? -9 + 9 * open : 0) + saw - Math.pow(Math.max(0, n.d - w * .45), 1.35) * 1.15; return hypot(x, z) > 148 ? v : Math.max(v, y); });
            double px = mid + q * (gap + 8), pz = end - 1, H = q == S1 && r.random() < .5 ? r.uniform(17, 21) : r.uniform(12, 16); I.edit(h, (v, x, z, c) -> { double d = hypot(x - px, z - pz) + 1.4 * fbm(x / 4, z / 4, seed + 64, 2); return d > 9 ? v : Math.max(v, H - Math.pow(d, 1.55) * 1.25); }); // the tooth at the gap
        }
    }
    /** Broken rock slides into cones: at the foot of the broken stone, where the terrace slipped and at the head of the cut. Coarse blocks lie low, fine rubble high. */
    private static void fans(Kit I, double[] h, Lie L, double[][] inlet, long seed) {
        double[][] at = {{L.slip[0] * .86, L.slip[1] * .86, 20, 19}, {inlet[2][0] * 1.02, inlet[2][1] * 1.02, 14, 13}};
        for (double[] f : at) I.edit(h, (v, x, z, c) -> { double d = hypot(x - f[0], z - f[1]) * (1 + .18 * Math.sin(Math.atan2(z - f[1], x - f[0]) * 5)), y = f[2] - d * .72 + 1.6 * fbm(x / 4, z / 4, seed + 71, 2); return d > f[3] || y < v ? v : y; });
    }
    /** A ledge along the shore from the end of the quay to the drowned postern, never far from the water. */
    private static void shorePath(Kit I, double[] h, Lie L, double[] s) {
        Rng r = I.r; double to = r.uniform(1.15, 1.75); List<double[]> p = new ArrayList<>(); p.add(new double[]{L.door * 19, 95}); double last = 0;
        for (double a = .34; a <= to; a += .06) { double R = 146; while (R > 60 && !(I.samp(s, Math.sin(a) * L.door * R, Math.cos(a) * R) > .16 && I.samp(h, Math.sin(a) * L.door * (R - 5), Math.cos(a) * (R - 5)) > 0)) R--; R -= 5; if (last > 0) R = clip(R, last - 5, last + 5); last = R; p.add(new double[]{Math.sin(a) * L.door * R, Math.cos(a) * R}); }
        L.doorAt = to * L.door; L.path = spline(p.toArray(double[][]::new), 3); double M = last; Near n = new Near(); double sx = Math.sin(L.doorAt), sz = Math.cos(L.doorAt); L.mouth = new double[]{sx * last, sz * last}; L.shrine = new double[]{sx * (last - 27), sz * (last - 27)};
        I.edit(h, (v, x, z, c) -> { seg(x, z, L.path, n); double w = n.d + .8 * fbm(x / 5, z / 5, I.seed + 81, 2); if (w > 9) return v; double y = 2.4; return w < 2.6 ? y : v > y ? Math.min(v, y + (w - 2.6) * 2.6) : w < 5 ? Math.max(v, y - (w - 2.6) * 1.8) : v; });
        // rock over the shrine, and a cove before its door
        I.edit(h, (v, x, z, c) -> { double d = hypot(x - L.shrine[0], z - L.shrine[1]), u = x * sx + z * sz - M, w = Math.abs(x * sz - z * sx); if (d < 30) { double e = Math.max(0, d - 10) + (d > 10 ? 7 * fbm(x / 9, z / 9, I.seed + 82, 2) : 0); v = Math.max(v, 14.5 - x * L.dipX + L.shrine[0] * L.dipX - z * L.dipZ + L.shrine[1] * L.dipZ - Math.max(0, e) * 1.3); } if (u > -16 && u < -4 && w < 9) v = Math.max(v, 9.5 - Math.max(0, w - 6)); if (u >= -4 && u < 26 && w < 16) { v = Math.min(v, 2.4 + Math.max(0, w - 6) * 1.7); if (u > 2.5 && w < 5.5) v = Math.min(v, -3 - (u - 2.5) * .8); if (u <= 2.5 && w < 5) v = Math.max(v, 2.4); } return v; }); // open to the sea in front, so the arch is seen from a passing deck
    }
    /** The drowned postern: an arch at the end of the shore path with the tide standing in it. Behind it a flooded way leads down and up again into a dry shrine that shows how the frames are filled. At least 20 blocks of rock lie between that and the hall. */
    private static void postern(Kit I, Lie L) {
        double sx = Math.sin(L.doorAt), sz = Math.cos(L.doorAt), M = hypot(L.mouth[0], L.mouth[1]), R = M - 27, cx = L.shrine[0], cz = L.shrine[1];
        java.util.function.BiFunction<Double, Double, double[]> at = (u, w) -> new double[]{sx * u + sz * w, sz * u - sx * w};
        I.built(() -> {
            I.sdf((x, y, z) -> { double u = x * sx + z * sz - (M - 6), w = Math.abs(x * sz - z * sx); return Math.max(Math.max(Math.abs(u) - 2.2, w - 5.2), Math.max(y - 9 + (w > 3.4 ? 1.5 : 0), -6 - y)); }, BRICK_DEEP, L.mouth[0] - 16, L.mouth[0] + 16, -6, 10, L.mouth[1] - 16, L.mouth[1] + 16); // the front
            for (int k = 0; k < 2; k++) { double g = k == 0 ? 1.1 : 0; I.sdf((x, y, z) -> { double u = x * sx + z * sz - (M - 6), w = Math.abs(x * sz - z * sx); return Math.max(Math.max(-u - (g > 0 ? 0 : 3.4), u - 4), Math.max(w - 3 - g, Math.max(y - 4.6 - g - (3 + g - w) * .8, 1 - y))); }, k == 0 ? BRICK_END : null, L.mouth[0] - 16, L.mouth[0] + 16, 1, 9, L.mouth[1] - 16, L.mouth[1] + 16, k == 1); } // a pointed arch in a pale frame
            I.tube(new double[][]{{sx * (M + 1), 1, sz * (M + 1)}, {sx * (M - 9), 0, sz * (M - 9)}, {sx * (M - 14), -5, sz * (M - 14)}, {sx * (R + 9), -4.5, sz * (R + 9)}}, new double[]{3, 2.9, 2.6, 2.4}, null);
            I.sdf((x, y, z) -> Math.max(hypot(x - cx, z - cz) - 8.4, Math.abs(y - 4.5) - 5), BRICK_DEEP, cx - 10, cx + 10, -1, 10, cz - 10, cz + 10);
            I.sdf((x, y, z) -> { double d = hypot(x - cx, z - cz); return Math.max(d - 6.4 + (y > 6 ? (y - 6) * .9 : 0), Math.max(2 - y, y - 9)); }, null, cx - 8, cx + 8, 1, 9, cz - 8, cz + 8);
            I.tube(new double[][]{{sx * (R + 9), -5, sz * (R + 9)}, {sx * (R + 9), 1, sz * (R + 9)}, {sx * (R + 5), 2, sz * (R + 5)}}, 2.3, null);
            for (int u = 0; u < 4; u++) for (double w = -1.5; w <= 1.5; w += .5) for (double e = 0; e < 1; e += .5) { double[] q = at.apply(R + 7 - u + e, w); int c = I.cell(q[0], q[1]), t = Math.min(1, u - 2); for (int y = t - 3; y <= t; y++) I.set(c, y + S, BRICK_DEEP); for (int y = t + 1; y < t + 4; y++) I.set(c, y + S, AIR); } // steps out of the water
            // before the arch the paving goes down into the water one step at a time
            for (int k = 0; k < 6; k++) for (double w = -2.5; w <= 2.5; w += .5) for (double e = 0; e < 1; e += .5) { double[] q = at.apply(M + 1 - k - e, w); int c = I.cell(q[0], q[1]), t = Math.max(-2, 2 - Math.max(0, k - 1)); for (int y = t - 4; y <= t; y++) I.set(c, y + S, y == t && k < 2 ? BRICK_MOSSY : BRICK_DEEP); for (int y = t + 1; y < 4; y++) I.set(c, y + S, AIR); }
            for (int c = 0; c < I.n2; c++) { double u = I.X[c] * sx + I.Z[c] * sz, w = Math.abs(I.X[c] * sz - I.Z[c] * sx); if (w < 7 && u > R + 3 && u < M + 4) for (int y = -9; y < 0; y++) if (I.get(c, y + S) == 0) I.set(c, y + S, WATER); }
        });
        for (int q = -1; q < 2; q += 2) for (double u = M + 2; u > M - 10; u -= .5) { double[] p = at.apply(u, q * 5.); int c = I.cell(p[0], p[1]); if (Mat.kind(I.get(c, 5 + S)) == 1) { I.block(c, 5 + S, I.lamp.light(), I.lamp.mat()); break; } } // the first stone one meets on either side
        for (int i = 0; i < 12; i++) { double q = i * TAU / 12; I.block(cx + Math.sin(q) * 3.4, 1, cz + Math.cos(q) * 3.4, i % 3 == 0 ? "minecraft:chiseled_polished_blackstone" : "minecraft:end_stone_bricks", BRICK_END); } I.block(cx, 1, cz, I.lamp.light(), I.lamp.mat());
        double[] b = at.apply(R - 5, 0.); I.chest(b[0], 2, b[1], "secret"); I.secret(cx, 2, cz); I.label(cx, cz, "Shrine behind the postern", 2); I.label(L.mouth[0], L.mouth[1], "Drowned postern", 3);
    }
    /** The broken stone of the crown lies on the shoulder below its stump, half sunk into the ground. */
    private static void rubble(Kit I, Lie L) {
        Rng r = I.r; double a = L.broken, x = Math.sin(a) * 64, z = Math.cos(a) * 64, b = a + r.choice(-1, 1) * r.uniform(.4, 1.1); double[][] p = new double[3][]; for (int i = 0; i < 3; i++) { double q = x + Math.sin(b) * i * 13, w = z + Math.cos(b) * i * 13; p[i] = new double[]{q, Math.max(-6, I.at(q, w)) + 1.2, w}; }
        I.tube(p, new double[]{5.6, 4.6, 1.8}, L.high > 0 ? BLACKSTONE : BASALT, false); for (int i = 0; i < 12; i++) { double q = x + r.uniform(-17, 17), w = z + r.uniform(-17, 17); if (Math.abs(q) < 26 && w > 26 || hypot(q, w) < 52) continue; I.ball(q, I.at(q, w), w, r.uniform(1.2, 2.8), i % 2 == 0 ? BLACKSTONE : BASALT); }
    }
}
