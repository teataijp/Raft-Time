package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 116 The Twin Sentinels. Two watchmen a hundred blocks tall stand out of opposing cliffs, their cloaks running into the rock, their shields planted either side of the way up. Behind them a
 * bridge crosses a low saddle, and the thick vault that carries it is the portal chamber. A path behind one cloak climbs to the bridge and over it into the breast of the other cliff.
 */
public final class TheTwinSentinels implements Blueprint {
    private static final String PLAN = "38.2335 38.6375 34.345464 22.46 x1.4657";
    /** Floor of saddle and chamber, deck of the bridge, where the watchmen stand. */
    private static final int F = 18, DECK = F + 28, CX = 42, CZ = 34, S = EndKit.SEA;
    private static final class Kit extends EndKit { Kit(long seed) { super(296, 114, seed); } }

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; boolean mirror = r.random() < .5; int lee = r.random() < .5 ? -1 : 1, high = r.random() < .5 ? -1 : 1; Sketch probe = new Sketch(PLAN, 248, seed, .05, mirror, 0); double[] land = probe.spot("46"); Sketch sk = new Sketch(PLAN, 248, seed, .05, mirror, Math.atan2(land[0], land[1]));
        double dip = r.uniform(.06, .14), dx = high * dip, dz = r.uniform(-.06, .06), wild = r.uniform(.85, 1.2), fj = r.uniform(-12, 12), tall = r.uniform(70, 80), low = r.uniform(58, 68); int[] crest = {r.integers(0, 4), 0}; crest[1] = (crest[0] + r.integers(1, 4)) % 4;
        double[] h = I.shape(sk, r.uniform(38, 50), dx, dz, -.1, (P, rel) -> 4 + 10 * sm(0, 1.4, rel) + (P[0] * high > 0 ? 20 : 8) * wild * sm(.6, 2.6, rel) + (P[2] - .5) * 9);
        double[][] path = {{lee * 20, 90, 2.4}, {lee * 40, 84, 5}, {lee * 66, 70, 11}, {lee * 80, 44, 19}, {lee * 82, 12, 27}, {lee * 74, -18, 35}, {lee * 54, -30, 42}, {lee * 36, -16, DECK}, {lee * 27, -1, DECK}};
        I.edit(h, (v, x, z, c) -> { double jag = I.chip.rd()[c], n = fbm(I.chip.x()[c] / 24, I.chip.z()[c] / 24, seed + 37, 2), a = Math.abs(x); int s = x < 0 ? -1 : 1; double top = s == high ? tall : low;
            // the parent cliffs: a high block behind each watchman that steps down outward in three great benches
            double q = hypot(Math.max(0, a - 56) * 1.05, Math.max(0, Math.abs(z - 2) - 24 + .25 * Math.max(0, a - 40))) + 11 * n, block = q < 9 ? top - 9 * jag - 13 * sm(.1, .5, n + .3 * Math.sin(z / 9 + s)) - 10 * sm(40, 62, a) : q < 24 ? top * .66 - (q - 9) * .7 - 4 * jag : q < 42 ? top * .36 - (q - 24) * .5 - 3 * jag : -40; if (a > 22 + 3 * n && z < 27 + 3 * n) v = Math.max(v, block);
            // saddle between them, open to a small sound behind
            if (a < 27 + 3 * n) v = z > -26 ? F - 1 : Math.min(v, F - 3 + (z + 26) * 1.6 - 3 * jag); double g = hypot((x - fj) * 1.5, Math.min(0, z + 62)) + 7 * n; if (z < -44 && z > -150 && Math.abs(x - fj) < 40) v = Math.min(v, -20 + 22 * sm(12, 30, Math.abs(x - fj) + 7 * n + Math.max(0, z + 56) * 1.5));
            if (z > 24) { double st = z < 63 ? F - 1 : z < 73 ? F - 2 - (z - 63) : z < 77 ? 10 : z < 85 ? 10 - (z - 77) : 1, w = z < 63 ? 13 : z < 84 ? 13 : 18, e = a - w; if (e < 30) v = e < 0 ? st - 1 : z < 60 ? Math.max(Math.min(v, st + 2 + 3 * jag), F - 1 - Math.max(0, e - 40)) : Math.min(v, st + e * (.7 + .6 * jag)); if (e < 9) v = Math.max(v, (z < 102 ? st - 1 : -33) - Math.max(0, e) * 2.6); if (z > 102) v = Math.min(v, a < 46 ? -30 + 10 * sm(26, 46, a) * sm(114, 102, z) : v); if (a < 64 && z < 52) v = Math.max(v, 7 - 3 * jag); if (z > 46 - 3 * jag && a < 72) v = Math.min(v, F - 3 + Math.max(0, a - 58) * 1.2 - Math.max(0, z - 60) * .25); }
            return Math.max(-33, Math.min(v, -33 + 130 * sm(142, 118, hypot(x, z)))); });
        I.road(h, path, 5, 3); I.beds(h, dx, dz, r.uniform(8, 16), BASALT, CALCITE, BLACKSTONE, DEEPSLATE, (x, z, c) -> Math.abs(x) < 30 || z > 60 && Math.abs(x) < 26);

        I.built(() -> { for (int s = -1; s < 2; s += 2) watchman(I, s, s == high ? crest[0] : crest[1], s == -high, s == high ? 0 : -6); bridge(I); up(I); chamber(I); vestibule(I, -lee); heart(I, -lee); marks(I, path, lee); });
        I.sea(); I.frames(F - 2);
        I.zone("seal", -27, -S, -23, 26, F + 21, 27); I.zone("hall", -15, F - 6, -15, 14, F + 15, 14); I.zone("hall", -4, F - 1, 15, 3, F + 9, 23);
        I.end(0, F + 1, 28, 0, 3, 94.5, 114, 148); I.mustWalk("quay to the gate", 0, 94.5, 0, F + 1, 28.5, 3); I.protect(-66, -S, -24, 66, 113, 104);
        I.label(0, 94, "Quay"); I.label(0, 50, "Between the shields", F + 1); I.label(0, 28, "Sealed gate", F + 1); I.label(0, 0, "End Portal chamber", F - 2); I.label(0, 1, "Bridge", DECK + 1); I.label(-lee * 17, 33, "Vestibule", F + 1); I.label(-lee * 46, 0, "Heart of the cliff", DECK + 1);
        I.loose(Volume.kinds(1, 3), false, 0, true); I.last(r.integers(0, 4)); return I;
    }

    /** One watchman, looking out over the approach. Everything grows out of the plinth or the cloak, and the cloak out of the cliff. */
    private static void watchman(Kit I, int s, int crest, boolean worn, int drop) {
        double cx = s * CX, cz = CZ; int H = drop; double[] rot = I.noise(6, I.seed + 60 + s, 2); long sd = I.seed + s;
        // plinth down into the rock
        I.sdf((x, y, z) -> Math.max(Math.max(Math.abs(x - cx) - 23, Math.abs(z - cz - 2) - 19), y - F - (Math.max(Math.abs(x - cx) - 21, Math.abs(z - cz - 2) - 17) > 0 ? -2 : 0)), BRICK_DEEP, cx - 24, cx + 24, -20, F, cz - 20, cz + 22, false);
        // robe with deep folds that open toward the hem
        I.sdf((x, y, z) -> { double q = y - F, t = q / (58. + H), w = 15 - 3.5 * Math.sin(Math.PI * clip(t, 0, 1) * .9) + 2.5 * sm(.75, 1, t), d = 10.5 - 2 * sm(0, .6, t); double u = (x - cx) / w, v = (z - cz) / d, f = .055 * Math.sin((x - cx) * 1.25 + 1.4 * Math.sin(q / 17)) * sm(.95, .5, t); return Math.sqrt(u * u + v * v) - 1 + f; }, ANDESITE, cx - 18, cx + 18, F + 1, F + 58 + H, cz - 12, cz + 13);
        I.sdf((x, y, z) -> { double q = y - F; double u = (x - cx) / 13.2, v = (z - cz) / 10.4; return Math.max(Math.sqrt(u * u + v * v) - 1, Math.abs(q - 40 - H) - 2); }, BRICK_END, cx - 16, cx + 16, F + 36, F + 44, cz - 12, cz + 13); // girdle
        // the cloak: a broad sheet behind, falling in heavy pleats into the cliff
        I.sdf((x, y, z) -> { double q = y - F + Math.max(0, cz - 6 - z) * 1.3, t = clip(q / (64. + H), 0, 1), w = 22.5 - 3 * t - .3 * Math.max(0, cz - 5 - z), f = 1.3 * Math.sin((x - cx) * .8 + q / 23), g = 1.1 * Math.sin((z - cz) * .9 + q / 19); if (t >= 1) return 1; return Math.max(Math.abs(x - cx) - w - g + Math.max(0, z - cz + 1) * 1.1, Math.max(z - cz - 1.5 - f - 4 * Math.pow(Math.abs(x - cx) / 22, 2), cz - 26 - z)); }, BASALT, cx - 24, cx + 24, F - 6, F + 64 + H, cz - 27, cz + 9);
        // shoulders, pauldrons, neck
        I.sdf((x, y, z) -> { double u = (x - cx) / 20.5, v = (y - F - 61 - H) / 9.5, w = (z - cz + 1) / 11; return Math.pow(Math.pow(Math.abs(u), 2.6) + Math.pow(Math.abs(v), 2.6) + Math.pow(Math.abs(w), 2.6), 1 / 2.6) - 1; }, STONE, cx - 21, cx + 21, F + 51 + H, F + 71 + H, cz - 13, cz + 11);
        for (int k = -1; k < 2; k += 2) { double px = cx + k * 17, py = F + 63 + H, pz = cz + 1; I.sdf((x, y, z) -> { double q = Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) * 1.2 + (z - pz) * (z - pz)); return Math.max(q - 9, py - 4 - y); }, BRICK_DEEP, px - 9, px + 9, py - 4, py + 9, pz - 9, pz + 9); I.sdf((x, y, z) -> { double q = Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) * 1.2 + (z - pz) * (z - pz)); return Math.max(q - 9.8, Math.abs(y - py + 4) - .9); }, BRICK_END, px - 10, px + 10, py - 6, py - 2, pz - 10, pz + 10); }
        // helmet: a tall bell with a brow, one slot for the eyes and a nose guard
        int N = F + 69 + H; I.sdf((x, y, z) -> { double q = y - N, w = q < 11 ? 8.2 : 8.2 * Math.sqrt(Math.max(0, 1 - Math.pow((q - 11) / 9, 2))); return Math.max(hypot((x - cx), (z - cz) * .92) - w, -q); }, BRICK_DEEP, cx - 9, cx + 9, N, N + 20, cz - 10, cz + 10);
        I.sdf((x, y, z) -> { double q = y - N; return Math.max(Math.abs(hypot((x - cx), (z - cz) * .92) - 8.6) - .8, Math.abs(q - 10) - 1.2); }, BRICK_END, cx - 10, cx + 10, N + 8, N + 12, cz - 11, cz + 11);
        for (int x = -6; x < 6; x++) for (int q = 5; q < 8; q++) { double X = Math.floor(cx) + x + .5; if (Math.abs(x + .5) < 1.2) continue; for (int z = 10; z > 3; z--) { int c = I.cell(X, cz + z + .5); if (I.get(c, N + q + S) == 0) continue; I.set(c, N + q + S, AIR); I.set(I.cell(X, cz + z - .5), N + q + S, AIR); boolean eye = q == 6 && Math.abs(Math.abs(x + .5) - 3.5) < 1.1; I.set(I.cell(X, cz + z - 1.5), N + q + S, BRICK_BLACK); if (eye) I.block(X, N + q, cz + z - 1.5, I.lamp.light(), I.lamp.mat()); break; } }
        crest(I, crest, cx, cz, N + 17, s);
        // shield: a tall slab with a round head and a pointed foot, set toward the way up; forearm and fist hold its rim
        double sx = cx - s * 7, sz = cz + 17; java.util.function.ToDoubleBiFunction<Double, Double> out = (X, q) -> { double a = Math.abs(X); return q > 34 ? hypot(a, q - 34) - 13.5 : q > 12 ? a - 13.5 : a - 13.5 + (12 - q) * .45; };
        I.sdf((x, y, z) -> { double q = y - F, b = out.applyAsDouble(x - sx, q), dome = 2.2 * (1 - Math.pow((x - sx) / 14, 2)); return q < 0 ? 1 : Math.max(b, Math.max(sz - 3 - z, z - sz - dome)); }, PURPUR, sx - 15, sx + 15, F, F + 50, sz - 3, sz + 4);
        I.sdf((x, y, z) -> { double q = y - F, b = out.applyAsDouble(x - sx, q), dome = 2.2 * (1 - Math.pow((x - sx) / 14, 2)); return q < 0 ? 1 : Math.max(Math.abs(b + .6) - 1.3, Math.max(sz - 3.5 - z, z - sz - dome - 1)); }, BRICK_END, sx - 16, sx + 16, F, F + 50, sz - 4, sz + 5);
        // on it an open eye, the sign of the guardian's keepers
        for (int c = 0; c < I.n2; c++) { double x = I.X[c] - sx; if (Math.abs(x) > 10 || I.Z[c] < sz - 1 || I.Z[c] > sz + 4) continue; for (int q = 18; q < 44; q++) { if (I.get(c, F + q + S) == 0 || I.get(I.cell(I.X[c], I.Z[c] + 1), F + q + S) != 0) continue; double y = q - 31, lid = Math.abs(Math.abs(y) - 7 * Math.sqrt(Math.max(0, 1 - x * x / 100))); if (hypot(x, y) < 2.6) I.block(c, F + q + S, I.lamp.light(), I.lamp.mat()); else if (lid < 1 || Math.abs(hypot(x, y) - 4.6) < .7) I.set(c, F + q + S, BRICK_END); } }
        I.tube(new double[][]{{cx - s * 17, F + 60 + H, cz + 2}, {cx - s * 17, F + 47 + H * .5, cz + 7}, {sx - s * 5, F + 45, sz - 2}}, new double[]{5, 4.4, 3.8}, STONE); I.ball(sx - s * 5, F + 47.5, sz, 4, BRICK_DEEP, 3, true);
        // spear in the outer hand, foot on the plinth
        double px = cx + s * 18, pz = cz + 14; int top = worn ? F + 52 : F + 84; I.tube(new double[][]{{cx + s * 17, F + 60 + H, cz + 2}, {cx + s * 20, F + 46 + H, cz + 7}, {px, F + 42, pz}}, new double[]{5, 4.2, 3.4}, STONE); I.cyl(px, F, top, pz, 1.9, DRIPSTONE); I.cyl(px, F, F + 2, pz, 3.4, BRICK_END); I.ball(px, F + 42, pz, 3.6, BRICK_DEEP, 3, true); if (!worn) I.sdf((x, y, z) -> { double q = y - top, w = q < 4 ? 1 + q * .75 : 4 * (1 - (q - 4) / 9.); return Math.max(Math.abs(x - px) - w, Math.abs(z - pz) - 1.2); }, BRICK_END, px - 5, px + 5, top, Math.min(top + 13, 112), pz - 2, pz + 2);
        for (int c = 0; c < I.n2; c++) if (Math.abs(I.X[c] - cx) < 25 && I.Z[c] > 4 && I.Z[c] < 46) for (int y = F + 1 + S; y < I.ny; y++) if (I.get(c, y) != 0) I.tag[c * I.ny + y] = Volume.BUILT; // cloak and cliff are one piece
        // weather: the side that takes the storms has lost skin, a shoulder piece and part of the rim
        double bite = worn ? .3 : .52; for (int c = 0; c < I.n2; c++) { double x = I.X[c] - cx, z = I.Z[c] - cz; if (Math.abs(x) > 27 || z < -20 || z > 21) continue; for (int y = F + 4; y < F + 92; y++) { int m = I.get(c, y + S); if (m == 0) continue; double n = hash(c, y / 3, sd); if (m == ANDESITE.id) I.set(c, y + S, rot[c] + .5 * Math.sin(y / 7.) > .5 ? TUFF : n < .06 ? BRICK_MOSSY : ANDESITE); if (m == STONE.id && rot[c] > .2) I.set(c, y + S, ANDESITE); } }
        if (worn) { double bx = cx + s * 20, by = F + 70 + H, bz = cz + 4; I.sdf((x, y, z) -> Math.sqrt((x - bx) * (x - bx) + (y - by) * (y - by) + (z - bz) * (z - bz)) - 8.5 - 2 * fbm(x / 4, y / 4 + z / 5, sd, 2), null, bx - 12, bx + 12, by - 12, by + 12, bz - 12, bz + 12); double kx = sx + s * 11, ky = F + 45; I.sdf((x, y, z) -> hypot(x - kx, y - ky) - 6 - 1.6 * fbm(x / 3, y / 3, sd + 3, 2), null, kx - 9, kx + 9, ky - 9, ky + 9, sz - 4, sz + 5); }
    }
    /** Four crests: a fin, horns, a crown of points, a pair of wings. Cut from one course wide enough to stand. */
    private static void crest(Kit I, int kind, double cx, double cz, int y, int s) {
        int t = Math.min(y + 17, 112); switch (kind) {
            case 0 -> I.sdf((x, b, z) -> { double q = b - y + 6; return Math.max(Math.abs(x - cx) - 1.6, Math.max(hypot(z - cz + 2, q * .8) - 13, -q)); }, BRICK_END, cx - 2, cx + 2, y - 6, t, cz - 16, cz + 12);
            case 1 -> { for (int k = -1; k < 2; k += 2) I.tube(new double[][]{{cx + k * 6, y - 6, cz}, {cx + k * 13, y - 3, cz}, {cx + k * 16, y + 5, cz + 1}, {cx + k * 13, Math.min(y + 13, 111), cz + 3}}, new double[]{3, 2.8, 2.2, 1.3}, BRICK_END); }
            case 2 -> { for (int k = 0; k < 7; k++) { double a = k * TAU / 7, px = cx + 6.6 * Math.sin(a), pz = cz + 6.6 * Math.cos(a); I.tube(new double[][]{{px, y - 8, pz}, {cx + 9 * Math.sin(a), Math.min(y + (k % 2 == 0 ? 8 : 4), 110), cz + 9 * Math.cos(a)}}, new double[]{2.7, 1.5}, BRICK_END); } }
            default -> { for (int k = -1; k < 2; k += 2) { int e = k; I.sdf((x, b, z) -> { double u = (x - cx) * e - 6, q = b - y + 7; return Math.max(Math.abs(z - cz + 1) - 1.5, Math.max(Math.max(-u - 2, q - 9 - u * 1.1), Math.max(u * 1.2 - q * .9 - 1, u - 11 + .12 * q))); }, BRICK_END, cx - 20, cx + 20, y - 7, t, cz - 3, cz + 2); } }
        }
    }
    /** The solid vault across the saddle, and on its back the bridge on small open arches, let into both cliffs. */
    private static void bridge(Kit I) {
        I.sdf((x, y, z) -> { double q = y - F, a = Math.abs(x); return Math.max(Math.max(a - 30, Math.abs(z - 2) - 22.5 + (q > 17 ? (q - 17) * 2 : 0)), q - 20); }, BRICK_DEEP, -31, 31, F - 9, F + 20, -22, 26);
        // the face: a broad arch of pale stones round the gate, with a keystone, on dark stone
        for (int f = -1; f < 2; f += 2) { double z0 = f > 0 ? 25 : -21; int ff = f; I.sdf((x, y, z) -> { double q = y - F, d = hypot(x, q - 2) - 14.5, a = Math.atan2(x, q - 2); if (q < 0) return 1; return Math.max(Math.abs(d) - 1.9, Math.abs(z - z0) - 1.6 - (((int) Math.floor((a + 9) * 6.4) & 1) == 0 ? .8 : 0)); }, BRICK_END, -18, 18, F, F + 20, z0 - 3, z0 + 3); }
        for (int c = 0; c < I.n2; c++) if (Math.abs(I.X[c]) < 31 && Math.abs(I.Z[c]) < 9) for (int y = DECK + 1 + S; y < I.ny; y++) if (I.tag[c * I.ny + y] != Volume.BUILT) I.set(c, y, AIR); // open sky over the bridge
        for (int x = -30; x < 30; x++) for (int z = -6; z < 6; z++) { int c = I.cell(x + .5, z + .5); double w = mod(x + .5 + 5.5, 11) - 5.5, a = Math.abs(w); for (int y = F + 17; y < DECK; y++) { double q = DECK - 3 - y; boolean open = a < 3.6 && q > 3.6 - Math.sqrt(Math.max(0, 13 - w * w)) && y > F + 20; if (!open) I.set(c, y + S, y == DECK - 3 ? BRICK_END : BRICK); } boolean rim = z == -6 || z == 5; I.set(c, DECK + S, rim ? BRICK_END : (x + z & 1) == 0 ? BRICK_DEEP : BRICK); for (int k = 1; k < 9; k++) if (k > 2 || !rim) I.set(c, DECK + k + S, AIR); if (rim && Math.floorMod(x, 6) < 4) { I.set(c, DECK + 1 + S, BRICK); I.set(c, DECK + 2 + S, BRICK_END); } else if (rim) I.set(c, DECK + 1 + S, BRICK_END); }
        for (int s = -1; s < 2; s += 2) for (int z = -6; z < 6; z += 11) { I.box(s * 18.5, DECK + 1, z, s * 18.5, DECK + 3, z, BRICK_END); I.block(s * 18.5, DECK + 4, z + .5, "minecraft:soul_lantern[hanging=false]", SOUL_FIRE); }
    }
    private static void up(Kit I) {
        I.pave(-18, 85, 17, 101, 2, BRICK_DEEP, BASALT, BRICK_DEEP, 9); for (int x = -18; x < 18; x++) { int c = I.cell(x + .5, 101.5); I.set(c, 2 + S, BRICK_END); for (int y = -30; y < 2; y++) I.set(c, y + S, y < 0 ? PRISMARINE_DARK : BRICK_DEEP); }
        I.flight(0, 85, 2, -1, 8, 10, EndKit.DB, BRICK_DEEP, BRICK_DEEP); I.pave(-10, 72, 9, 76, 10, BRICK_DEEP, PURPUR, BRICK_DEEP, 9); I.flight(0, 72, 10, -1, 8, 10, EndKit.DB, BRICK_DEEP, BRICK_DEEP); I.pave(-13, 27, 12, 63, F, BRICK_DEEP, BASALT, BRICK_DEEP, 18);
        for (int z = 27; z < 64; z++) for (int s = -1; s < 2; s += 2) I.set(I.cell(s * 4.5, z + .5), F + S, BRICK_END);
        for (int s = -1; s < 2; s += 2) { for (int z = 64; z < 86; z++) { int y = z < 72 ? F - (z - 63) + 1 : z < 77 ? 10 : 10 - (z - 76) + 1; for (int w = 0; w < 3; w++) { int c = I.cell(s * (10.5 + w), z + .5); I.foot(c, y + 2, BRICK_DEEP); I.set(c, y + 2 + S, w == 1 ? BRICK_END : BRICK_DEEP); } }
            for (int k = 0; k < 4; k++) for (int q = 91; q < 96; q++) { int x = s < 0 ? -19 - k : 18 + k, c = I.cell(x + .5, q + .5); I.foot(c, 1 - k, BRICK_DEEP); I.block(x + .5, 1 - k, q + .5, EndKit.DB + "_stairs[facing=" + (s < 0 ? "east" : "west") + ",half=bottom]", BRICK_DEEP); for (int y = 2 - k; y < 5; y++) I.set(c, y + S, y < 0 ? WATER : AIR); }
            for (int[] p : new int[][]{{87, 2, 8}, {74, 10, 8}, {62, F, 7}}) { int px = s < 0 ? -13 : 12, pz = p[0], y = p[1], hh = p[2]; I.sdf((a, b, c) -> Math.max(Math.abs(a - px - .5), Math.abs(c - pz - .5)) - (2.6 - 1.1 * Math.max(0, b - y) / hh), BRICK_DEEP, px - 4, px + 5, y - 12, y + hh, pz - 4, pz + 5); I.box(px - 1, y + hh, pz - 1, px + 1, y + hh, pz + 1, BRICK_END); I.block(px + .5, y + hh + 1, pz + .5, "minecraft:soul_lantern[hanging=false]", SOUL_FIRE); I.niche(px + .5, y + 4, pz + 2.5, 0, 1); } }
    }
    private static void chamber(Kit I) {
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], q = EndKit.oct(x, z); if (q > 17) continue; for (int y = F + 1; y < F + 16; y++) { double lim = Math.min(14.5, 14.5 - Math.max(0, y - F - 7) * 1.1); if (q < lim) I.set(c, y + S, AIR); else if (q < lim + 1.2 && y > F + 6) I.set(c, y + S, y == F + 8 || y == F + 12 ? BRICK_END : BRICK); } if (q < 15) I.set(c, F + S, Math.abs(q - 13) < .6 ? BRICK_END : Math.abs(q - 9.5) < .6 ? PURPUR : (Math.floorDiv((int) Math.floor(x), 3) + Math.floorDiv((int) Math.floor(z), 3) & 1) == 0 ? BRICK_DEEP : BRICK); }
        for (int y = F + 1; y < F + 10; y++) for (int x = -4; x < 4; x++) for (int z = 12; z < 28; z++) I.set(I.cell(x + .5, z + .5), y + S, y == F + 9 && (x == -4 || x == 3) ? BRICK_END : AIR); for (int x = -4; x < 4; x++) for (int z = 13; z < 28; z++) I.set(I.cell(x + .5, z + .5), F + S, x == -4 || x == 3 ? BRICK_END : BRICK_DEEP);
        I.door(-4, F + 1, 24, 3, F + 9, 25, BRICK_BLACK, BRICK_END); I.niche(-4.5, F + 3, 19.5, 1, 0); I.niche(4.5, F + 3, 19.5, -1, 0);
        // a stepped well: whoever stands in the door looks down on the whole ring
        for (int c = 0; c < I.n2; c++) { double q = EndKit.oct(I.X[c], I.Z[c]); if (q > 12.4) continue; int y = F - Math.min(5, 1 + (int) Math.floor((12.4 - q) / .95)); for (int k = F; k > y; k--) I.set(c, k + S, AIR); I.set(c, y + S, y == F - 5 ? (Math.floorDiv((int) Math.floor(I.X[c]), 2) + Math.floorDiv((int) Math.floor(I.Z[c]), 2) & 1) == 0 ? BRICK_DEEP : BRICK : y % 2 == 0 ? BRICK_END : BRICK_DEEP); }
        I.dais(F - 5, BRICK_DEEP, BRICK_END, EndKit.PB, BRICK_BLACK); for (int d = 0; d < 3; d++) for (int k = -1; k < 2; k++) { int dx = d == 0 ? 1 : d == 1 ? -1 : 0, dz = d == 2 ? 1 : 0; I.slot(dx != 0 ? -dx * 14.5 : k * 4 + .5, F + 2, F + 7, dx != 0 ? k * 4 + .5 : -14.5, dx, dz, BRICK_END); }
        for (int c = 0; c < I.n2; c++) { double q = hypot(I.X[c], I.Z[c]); if (q > 4.2) continue; int y = F + 13 + S; while (y < F + 19 + S && I.get(c, y) == 0) y++; if (q < 3) I.block(c, y, I.lamp.light(), I.lamp.mat()); else I.set(c, y, BRICK_END); }
        for (int q = 0; q < 4; q++) { double x = (q & 1) == 0 ? -9.5 : 9.5, z = (q & 2) == 0 ? -9.5 : 9.5; I.box(x, F + 1, z, x, F + 1, z, BRICK_END); I.block(x, F + 2, z, I.lamp.light(), I.lamp.mat()); }
    }
    /** A dry room in one bank before the gate, where a crew can wait out the storm. */
    private static void vestibule(Kit I, int b) {
        int x0 = b > 0 ? 13 : -25, x1 = b > 0 ? 24 : -14; I.box(x0 - 1, F, 28, x1 + 1, F + 8, 39, BRICK_DEEP); I.box(x0, F + 1, 30, x1, F + 6, 37, AIR); I.box(b > 0 ? 12 : -13, F + 1, 31, b > 0 ? 13 : -14, F + 5, 36, AIR); int back = b > 0 ? x1 : x0;
        for (int z = 31; z < 37; z += 5) I.niche(back + b + .5, F + 3, z + .5, -b, 0); for (int z = 32; z < 36; z++) I.block(back + .5, F + 1, z + .5, "minecraft:purpur_stairs[facing=" + (b > 0 ? "east" : "west") + ",half=bottom]", PURPUR); I.block(back - b + .5, F + 1, 30.5, "minecraft:barrel[facing=up]", PLANKS); I.block(back - 2 * b + .5, F + 1, 30.5, "minecraft:crafting_table", PLANKS);
    }
    /** Behind the far end of the bridge a gallery leads into the breast of the other cliff. */
    private static void heart(Kit I, int s) {
        double hx = s * 47; I.sdf((x, y, z) -> Math.max(hypot(x - hx, z) - 10.5, Math.abs(y - DECK - 4) - 6), BRICK_DEEP, hx - 11, hx + 11, DECK - 2, DECK + 10, -11, 11); I.sdf((x, y, z) -> Math.max(Math.abs(x - s * 33) - 8, Math.max(Math.abs(z) - 4.5, Math.abs(y - DECK - 3) - 4)), BRICK_DEEP, s * 33 - 9, s * 33 + 9, DECK - 1, DECK + 7, -5, 5);
        I.sdf((x, y, z) -> { double q = y - DECK, d = hypot(x - hx, z); return Math.max(d - 7.6 + Math.max(0, q - 5) * 1.3, Math.max(.6 - q, q - 9)); }, null, hx - 9, hx + 9, DECK + 1, DECK + 9, -9, 9); I.sdf((x, y, z) -> Math.max(Math.abs(x - s * 33) - 9, Math.max(Math.abs(z) - 2.5, Math.max(DECK + .6 - y, y - DECK - 5 + Math.max(0, Math.abs(z) - 1)))), null, s * 33 - 10, s * 33 + 10, DECK + 1, DECK + 6, -4, 4);
        for (int c = 0; c < I.n2; c++) { double d = hypot(I.X[c] - hx, I.Z[c]); if (d < 7.6) I.set(c, DECK + S, Math.abs(d - 5.5) < .6 ? BRICK_END : d < 2.4 ? PURPUR : BRICK); }
        // the rock over the masonry shell rests on it
        for (int c = 0; c < I.n2; c++) if (hypot(I.X[c] - hx, I.Z[c]) < 17 || Math.abs(I.X[c] - s * 33) < 9 && Math.abs(I.Z[c]) < 6) for (int y = DECK + 6 + S; y < I.ny && I.get(c, y) != 0; y++) I.tag[c * I.ny + y] = Volume.BUILT;
        for (int k = 0; k < 4; k++) { double a = (k + .5) * TAU / 4, x = hx + 6.2 * Math.sin(a), z = 6.2 * Math.cos(a); I.box(x, DECK + 1, z, x, DECK + 1, z, BRICK_END); I.block(x, DECK + 2, z, I.lamp.light(), I.lamp.mat()); }
        I.chest(hx + s * 4.5, DECK + 1, .5, "secret"); I.secret(hx, DECK + 1, .5); I.mustWalk("over the bridge into the heart of the cliff", 0, 94.5, hx, DECK + 1, .5, 3); I.block(hx + s * 5, DECK + 1, 2.5, "minecraft:bookshelf", PLANKS); I.block(hx + s * 5, DECK + 1, -1.5, "minecraft:lectern[facing=" + (s > 0 ? "west" : "east") + "]", PLANKS);
    }
    private static void marks(Kit I, double[][] path, int lee) { for (int i = 1; i < path.length - 2; i++) { double x = path[i][0], z = path[i][1], d = hypot(x, z), px = x + x / d * 2.6, pz = z + z / d * 2.6; int y = (int) Math.rint(path[i][2]); for (int k = -4; k < 3; k++) I.put(px, y + k, pz, BRICK_END); I.block(Math.floor(px) + .5, y + 3, Math.floor(pz) + .5, "minecraft:soul_lantern[hanging=false]", SOUL_FIRE); } }
}
