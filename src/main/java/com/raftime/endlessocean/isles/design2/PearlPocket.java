package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** 006 Pearl Pocket: a horseshoe of bleached coral rock round a round pool; under its thick lip an air hollow with a scalloped roof, reached by diving, left by daylight. */
public final class PearlPocket implements Blueprint {
    @Override public Volume build(long seed) {
        ShoreKit I = ShoreKit.skerry("22.2633426274 21.77 12.46", 52, seed, 26); Rng r = I.r; I.pal = "bleached coral"; I.temp = .55; I.humid = .2; I.light = seed % 3 == 0 ? "sunset" : "day"; double[] s = I.outline(2.2), e = I.shore(s), k = I.p(7.0, 4.0), m = I.p(4.6, 4.6), l = I.p(3.2, 6.6); double u = I.u; double[] f7 = I.facets(5, 31);
        double[] h = I.field((x, z, c) -> { double o = -e[c] + 1.6 * fbm(x / 7, z / 7, I.sd + 5, 2), in = hypot(x - m[0], z - m[1]); return s[c] > 0 ? .8 + 1.15 * s[c] + .7 * f7[c] * Math.min(1, e[c] / 3) : in < 3.2 * u && o < 14 ? ShoreKit.pick(o, 0, -.7, 2, -2.4, 5, -4.2, 9, -5.6) : ShoreKit.pick(o, 0, -.7, 3, -2, 7, -3, 11, -6, 18, -10, 30, -21); });
        double R = r.uniform(8.2, 9.4), top = r.uniform(7.4, 8.6); I.edit(h, (v, x, z, c) -> { double d = hypot(x - k[0], z - k[1]) + 1.1 * fbm(x / 4, z / 4, I.sd + 8, 2); return d < R + 4 ? Math.max(v, d < R ? top - .055 * d * d + .4 * f7[c] : top - .055 * R * R - 1.6 * (d - R)) : v; }); double[] b = I.berth(h, l); I.shelf(h, .84, 1); I.ground(h, CALCITE);
        // where the sea is nearest to the hollow: that is where the throat goes
        double qa = 0, bd = 1e9; for (int i = 0; i < 48; i++) { double a = i * TAU / 48; if (hypot(k[0] + 14 * Math.cos(a) - b[2], k[1] + 14 * Math.sin(a) - b[3]) < 14) continue; for (double t = 5; t < 24; t += .5) if (h[I.cell(k[0] + t * Math.cos(a), k[1] + t * Math.sin(a))] < -4.6) { double w = t + 3 * hash(i, 3, seed); if (w < bd) { bd = w; qa = a; } break; } }
        double ca = Math.cos(qa), sa = Math.sin(qa), len = bd + 3; I.patch(SAND, (x, z, c) -> h[c] < 1.3 && fbm(x / 5, z / 5, I.sd + 9, 2) > .02 || h[c] < -1.5 && fbm(x / 5, z / 5, I.sd + 9, 2) > -.15); I.paint((c, y, q) -> q == CALCITE.id && y < I.sea - 4 ? SANDSTONE : q == CALCITE.id && hash(c, y, seed) < .12 ? BONE : null); I.flood();
        // hollow: scallops like the inside of a shell, a beach on one side, water on the other
        I.sdf((x, y, z) -> { double p = x - k[0], q = z - k[1], a = Math.atan2(q, p), d = hypot(p, q), v = y - .2; return Math.sqrt(sq(d / (4.9 + .55 * Math.cos(a * 7))) + sq(v / (v > 0 ? 4.6 : 3.6))) - 1; }, AIR, k[0] - 7, k[0] + 7, -4, 6, k[1] - 7, k[1] + 7);
        for (int c = 0; c < I.n2; c++) { double p = I.X[c] - k[0], q = I.Z[c] - k[1], d = hypot(p, q), a = p * ca + q * sa, w = -p * sa + q * ca; if (d > 7) continue; for (int y = -5; y < 0; y++) { int i = y + I.sea; if (I.get(c, i) == 0) I.set(c, i, a < -.5 - .7 * (y + 1) ? y == -1 ? SAND : SANDSTONE : WATER); } }
        for (double t = 0; t < len; t += .4) for (double w = -.5; w <= .5; w += .5) { int c = I.cell(k[0] + ca * t - sa * w, k[1] + sa * t + ca * w); for (int y = -4; y < -2; y++) I.set(c, y + I.sea, WATER); if (t < 3) I.set(c, I.sea - 2, WATER); }
        // the shaft: two by two, its mouth edged with pale sand, rungs on the side of the beach
        double hx = Math.floor(k[0] - ca * 1.6) + .5, hz = Math.floor(k[1] - sa * 1.6) + .5; int lip = I.feet(hx, hz); for (int p = -1; p < 3; p++) for (int q = -1; q < 3; q++) { int c = I.cell(hx + p, hz + q); boolean in = p >= 0 && p < 2 && q >= 0 && q < 2; int g = I.feet(hx + p, hz + q); lip = Math.max(lip, g); if (in) for (int y = 2; y < 14; y++) I.set(c, y + I.sea, AIR); else if (g > 3) { I.set(c, g - 1 + I.sea, SAND); I.set(c, g - 2 + I.sea, SANDSTONE); } }
        int rung = I.cell(hx, hz), wall = I.cell(hx - 1, hz), end = I.feet(hx - 1, hz); I.built(() -> { for (int y = 0; y < end; y++) { if (!I.solidAt(wall, y + I.sea)) I.set(wall, y + I.sea, CALCITE); I.block(rung, y + I.sea, "minecraft:ladder[facing=east]", VINE); } }); if (!I.solidAt(rung, I.sea - 1)) I.set(rung, I.sea - 1, SANDSTONE);
        // shells: a clam of quartz stairs with one pearl
        double cx = k[0] - ca * 3 - sa * 1.6, cz = k[1] - sa * 3 + ca * 1.6; int cc = I.cell(cx, cz); I.built(() -> { int y = I.feet(cx, cz); if (y < 3) I.block(cc, y + I.sea, "minecraft:pearlescent_froglight[axis=y]", SEA_LANTERN); });
        I.soften((x, z, c) -> h[c] > 1 && hypot(x - k[0], z - k[1]) > 4, "smooth_quartz", QUARTZ, .7); I.fans((x, z, c) -> true, new String[]{"dead_tube_coral_wall_fan[facing={f},waterlogged=true]", "dead_tube_coral_wall_fan[facing={f},waterlogged=true]", "dead_bubble_coral_wall_fan[facing={f},waterlogged=true]", "tube_coral_wall_fan[facing={f},waterlogged=true]"}, .35, -7, -1); I.settle();
        I.ashore(b, k, top); double sx = k[0] - ca * 3.2 + sa * 1.4, sz = k[1] - sa * 3.2 - ca * 1.4; int yy = I.feetUnder(sx, sz, 3); I.pile(sx, yy - 1, sz, SANDSTONE); I.cache(I.cell(sx, sz), yy, "secret"); I.secret(sx, yy, sz); double[] o = I.p(2.5, 3.0); int side = I.best((x, z, c) -> h[c] > 1.2 && h[c] < 5 && I.feet(x, z) == Math.round(h[c]) && hypot(x - k[0], z - k[1]) > 11, (x, z, c) -> hypot(x - o[0], z - o[1])); I.cache(side, "side");
        I.reach("lip over the hollow", hx - 1, I.feet(hx - 1, hz), hz, 2.5); I.label(k[0], k[1], "Lip and light shaft", (int) top); I.label(sx, sz, "Secret: air hollow", yy); double ex = k[0] + ca * 3.4, ez = k[1] + sa * 3.4; I.camera("hollow", new double[]{ex, ez}, 0, new double[]{hx, hz}, 1); I.camera("pool", new double[]{m[0] * 1.5 - k[0] * .5, m[1] * 1.5 - k[1] * .5}, 2, k, 4); I.camera("throat", new double[]{k[0] + ca * (len + 3), k[1] + sa * (len + 3)}, -4, k, -3); return I;
    }
    private static double sq(double a) { return a * a; }
}
