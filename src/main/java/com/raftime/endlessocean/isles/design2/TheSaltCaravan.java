package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.MidKit.*;

/**
 * 136 The Salt Caravan. A flat white crust just above the sea, cut into pans like a chequerboard: some hold blue or rosy brine, some are dry and stand full of small white cones. Out of it rises
 * one great heap of salt with a way wound round it, and wagons with sails stand in line between the heap and a low village of mud walls and shade cloths. The heap is hollow; the diggers' way in
 * lies on the side nobody looks at.
 */
public final class TheSaltCaravan implements Blueprint {
    private record P(String n, Mat crust, Mat vein, Mat dune, Mat under, String dyke, String[] brine, String[] cloth, double temp, double humid) {}
    private static final P[] PAL = {new P("white noon", CALCITE, QUARTZ, SAND, SANDSTONE, "packed_mud", new String[]{"light_blue_terracotta", "cyan_terracotta", "prismarine"}, new String[]{"orange", "white", "blue"}, .9, -.8),
        new P("rose salt", TERRACOTTA_WHITE, CALCITE, RED_SAND, TERRACOTTA, "brown_terracotta", new String[]{"pink_terracotta", "magenta_terracotta", "light_blue_terracotta"}, new String[]{"red", "yellow", "white"}, .9, -.8),
        new P("grey flats", CALCITE, CLAY, GRAVEL, STONE, "mud_bricks", new String[]{"cyan_terracotta", "light_blue_terracotta", "warped_planks"}, new String[]{"green", "light_gray", "yellow"}, .6, -.5)};
    private static final int G = 3, TOP = 33; // feet on the flat, feet on the heap

    @Override public Volume build(long seed) {
        final int n = 312; MidKit I = new MidKit(n, 84, seed, 22); Rng r = I.r; P p = PAL[mod((int) seed - 1, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; final int S = I.sea, ny = I.ny; final long sd = seed; int side = r.choice(-1, 1);
        // ---- the flat, with dunes along its back
        double bay = r.uniform(-9, 9); double[] ro = I.field((x, z, c) -> hypot(x * .95, z)), th = I.field((x, z, c) -> Math.atan2(z, x)); double[] land = I.field((x, z, c) -> Math.min(107 + 12 * I.ang(th[c], 1.8, 3, 3) + 6 * I.ang(th[c], 5, 4, 2) - ro[c], hypot(x - bay, (z - 112) * 1.1) - 27 - 3 * fbm(x / 14, z / 14, sd + 4, 2))), out = I.sdist(I.mask((x, z, c) -> land[c] <= 0));
        double[] V = {-side * r.uniform(2, 9), 27}, K = {side * r.uniform(33, 41), -r.uniform(36, 44)}; double lean = r.uniform(-.4, .4), back = -Math.PI / 2 + side * r.uniform(.1, .7); // where the dunes lie, where the way in is
        double[] kq = I.field((x, z, c) -> hypot(x - K[0], z - K[1])), dune = I.field((x, z, c) -> { double far = -(z * Math.cos(lean) + x * Math.sin(lean)); double k = sm(48, 84, far + 10 * fbm(x / 20, z / 20, sd + 5, 2)) * sm(37, 52, kq[c]); return k * (3.5 + 9 * ridge(x / 30 + z / 90, z / 17, sd + 6, 2)); });
        double[] h = I.field((x, z, c) -> {
            if (out[c] > 0) { double v = I.sea(out[c], x, z); return hypot(x - bay, z - 108) < 30 ? Math.min(v, Math.max(-9, -1 - out[c])) : v; } double in = -out[c], heap = TOP + .2 - 1.02 * Math.max(0, kq[c] - 5.5) + 1.5 * fbm(x / 9, z / 9, sd + 7, 3) * sm(5, 12, kq[c]);
            return Math.min(Math.max(G + .2 + dune[c], heap), .8 + in * .45 + 3 * Math.max(0, in - 13)); });
        I.ground(h, p.under); byte[] top = new byte[I.n2]; for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c]; boolean salt = dune[c] < .8 && -out[c] > 7 + 4 * fbm(x / 11, z / 11, sd + 8, 2); double q = Math.abs(fbm(x / 7, z / 7, sd + 9, 2)); top[c] = (!salt ? p.dune : q < .035 ? p.vein : p.crust).id; }
        // the heap is salt through and through, in the layers it was tipped in
        for (int c = 0; c < I.n2; c++) if (kq[c] < 40) for (int y = S + G - 2; y < ny; y++) if (I.is(c, y, p.under)) I.set(c, y, mod((int) Math.floor(y + kq[c] * .35 + 2 * fbm(I.X[c] / 14, I.Z[c] / 14, sd + 10, 2)), 6) == 0 ? p.vein : p.crust);
        I.skin(top, Opt.o().on(p.under, STONE, SANDSTONE, TERRACOTTA).under(p.under).depth(2).beach(p.dune).bed(SAND).slope(3).where((x, z, c) -> kq[c] < 33 ? 0 : 1)); I.flood();
        // ---- the way round the heap, a turn and a half, and the hollow in it
        double[] foot = {K[0] - side * 30, K[1] + 24}; double t0 = Math.atan2(foot[1] - K[1], foot[0] - K[0]); int m = 40; double[][] wind = new double[m + 3][]; wind[0] = new double[]{foot[0], foot[1], G}; for (int i = 0; i <= m; i++) { double k = i / (double) m, y = G + (TOP - G) * k, R = 5.5 + (TOP - y) / 1.02 - 1.2 * sm(0, .1, k) * sm(1, .9, k), a = t0 + side * TAU * 1.5 * k; wind[i + 1] = new double[]{K[0] + Math.cos(a) * R, K[1] + Math.sin(a) * R, y}; } wind[m + 2] = new double[]{K[0], K[1], TOP}; I.tread(dense(wind, .5), 4, p.crust, 4); tracks(I, dense(wind, .5), p, sd);
        double[] gate = hollow(I, K, back, p, sd);
        // ---- village and causeway
        com.raftime.endlessocean.isles.design2.Settlement v = new com.raftime.endlessocean.isles.design2.Settlement(I, com.raftime.endlessocean.isles.design2.Setting.DESERT, seed).turf(p.crust); v.reserve(K[0], K[1], 35); double z0 = V[1] + 40; while (z0 < 112 && I.samp(out, bay, z0) < -1) z0++; double w = r.uniform(-4, 4);
        v.quay(bay, z0 - 3, 0, 1, 15); v.lane(new double[][]{{bay, z0 - 3}, {(bay + V[0]) / 2 + 3, (z0 + V[1]) / 2 + 6}, {V[0], V[1] + 12}, {V[0], V[1] + w * .5}}, 4); v.lane(new double[][]{{V[0] - 44, V[1] + w}, {V[0] - 20, V[1] - w * .7}, {V[0], V[1] + w * .5}, {V[0] + 20, V[1] + w}, {V[0] + 44, V[1] - w}}, 4); v.lane(new double[][]{{V[0] - side * 18, V[1] - w * .7}, {V[0] - side * 20, V[1] - 15}, {V[0], V[1] - 21}, {V[0] + side * 14, V[1] - 19}}, 3);
        double[][] road = curve(new double[][]{{V[0] + side * 14, V[1] - 19}, {V[0] + side * 16, V[1] - 34}, {foot[0] - side * 4, foot[1] + 5}, foot}); v.lane(road, 4); v.settle(7, 4, 3, 2, 1); v.finish(""); if (Boolean.getBoolean("eo.faults")) System.out.println(seed + " houses " + v.houses.size() + " people " + v.residents() + " " + v.faults);
        double[][] west = curve(new double[][]{foot, {K[0] - side * 48, K[1] + 14}, {-side * 46, K[1] + 4 + w}, {-side * 88, K[1] + 14}}); // the caravan goes on over the crust
        pans(I, v, p, V, K, west, out, dune, kq, r, sd, side); wagons(I, v, p, west, road, r, sd); shades(I, v, p, V, r, sd); crown(I, K, p);
        // ---- what little grows
        I.plant(new String[]{"palm", "bush"}, .03, Trees.of((x, z, c) -> v.free(c) && dune[c] > .9 && dune[c] < 5 || v.free(c) && -out[c] < 16 && -out[c] > 7 && kq[c] > 40 ? 1 : 0).gap(7, 3)); int[] f = I.earth(); I.built(() -> { for (int c = 0; c < I.n2; c++) if (v.free(c) && dune[c] > 1 && I.hard(c, f[c]) && I.free(c, f[c] + 1) && I.is(c, f[c], p.dune) && p.dune != GRAVEL && hash(c, 31, sd) < .012) I.lay(c, f[c] + 1, "dead_bush", FLOWERS); }); I.coral(.03, (x, z, c) -> out[c] > 8 ? 1 : 0);
        double[] a = {bay, z0 + 14}; for (Anchor o : I.anchors) if (o.kind().equals(Anchor.LANDING)) a = new double[]{o.x(), o.z()}; I.sweep(60); I.arrive(a, 4); I.chest(Math.floor(K[0]) - 1.5, TOP, Math.floor(K[1]) - 1.5, "main"); double[] in = gate; I.loot(in[2], G, in[3], "secret"); I.cache("side", new double[]{-side * 50, -74}, 40, LOG_PALE, p.crust);
        I.route("up the great heap", K[0], TOP, K[1] + 2, 3); I.route("the way in at the back", in[0], G, in[1], 3); I.secret(in[2], G, in[3]); I.route("into the hollow", K[0], G, K[1], 5); I.keep(K, 34, -4, TOP + 16);
        I.plot(new double[]{-side * 70, 30}); I.plots(1); I.raft(bay + 9, a[1] + 5); I.cam(Math.PI / 2 - side * .45, 0, 27, "day", 1.2, 14); I.label(a, "Landing"); I.label(K[0], K[1], "The great heap", TOP + 12); I.label(V, "Village"); I.label(in[2], in[3], "Secret: the hollow heap", G + 2);
        I.shot("pans and heap", new double[]{-side * 62, -4}, G + 7, K, 12); I.shot("the caravan", new double[]{west[west.length / 2][0] - side * 8, west[west.length / 2][1] + 12}, G + 4, new double[]{K[0] - side * 20, K[1] + 8}, 8); I.shot("village street", new double[]{V[0] - 32, V[1] + w}, G + 3, new double[]{V[0] + 12, V[1]}, G + 2); I.shot("from the heap", new double[]{K[0], K[1] + 4}, TOP + 2, new double[]{-side * 10, 30}, 2); I.shot("in the hollow", new double[]{K[0] - Math.cos(back + .9) * 7, K[1] - Math.sin(back + .9) * 7}, G + 3, new double[]{in[2], in[3]}, G + 3); I.shot("the way in", new double[]{in[0] + Math.cos(back) * 12 + 3, in[1] + Math.sin(back) * 12}, G + 5, new double[]{in[0], in[1]}, G + 2); return I;
    }

    /** The way is trodden brown, with stakes along its outer edge, some of them with a lamp. */
    private static void tracks(MidKit I, double[][] way, P p, long sd) {
        final int S = I.sea; I.built(() -> { for (double[] q : way) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { int c = I.cell(q[0] + x, q[1] + z), y = (int) Math.rint(q[2]) + S; for (int k = 1; k >= -1; k--) if (I.hard(c, y + k - 1) && I.free(c, y + k)) { I.lay(c, y + k - 1, hash(c, 71, sd) < .7 ? p.dyke : "coarse_dirt", TERRACOTTA); break; } } });
    }

    /** The diggers took the heart of the heap: a dome on pillars they left standing, and a bent gallery to it. Returns its mouth and the place of the chest. */
    private static double[] hollow(MidKit I, double[] K, double back, P p, long sd) {
        final int S = I.sea; double[] mouth = {K[0] + Math.cos(back) * 34, K[1] + Math.sin(back) * 34}, knee = {K[0] + Math.cos(back + .35) * 20, K[1] + Math.sin(back + .35) * 20}, end = {K[0] + Math.cos(back) * 8, K[1] + Math.sin(back) * 8}; Line l = I.seg(curve(new double[][]{mouth, knee, end}));
        I.carve((c, y, q) -> { double x = I.X[c] - K[0], z = I.Z[c] - K[1], e = y - S - G; if (e < 0) return false; double d = hypot(x, z) + 1.6 * fbm(x / 5, z / 5 + e / 5, sd + 41, 2), dome = d / 12.5; if (dome * dome + e * e / 92. < 1) return true; return hypot(x, z) < 36 && l.d()[c] < 1.7 + .5 * fbm(I.X[c] / 4, e / 3, sd + 42, 1) && e < 3.2; });
        I.built(() -> { for (int i = 0; i < 5; i++) { double a = back + 1.1 + i * TAU / 5, R = i % 2 == 0 ? 7 : 8; int hub = I.cell(K[0] + Math.cos(a) * R, K[1] + Math.sin(a) * R); for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) { int c = hub + z * I.nx + x; double d = hypot(x, z); for (int y = S + G; y < S + G + 11; y++) { double k = y - S - G, w = .7 + 1.5 * Math.pow(Math.abs(k - 3.5) / 5, 2); if (d <= w && I.free(c, y)) I.set(c, y, mod(y, 3) == 0 ? p.vein : p.crust); } } }
            // what hangs and stands under the dome, and the lamps the last shift left
            for (int i = 0; i < 26; i++) { double a = hash(i, 43, sd) * TAU, R = 2 + 9 * hash(i, 44, sd); int c = I.cell(K[0] + Math.cos(a) * R, K[1] + Math.sin(a) * R), y = S + G; if (!I.free(c, y)) continue; while (y < S + 20 && I.free(c, y)) y++; if (y >= S + 20 || y < S + G + 5) continue; if (i % 6 == 0) { int len = Math.max(1, y - S - G - 5); for (int k = 1; k <= len; k++) I.lay(c, y - k, "chain[axis=y,waterlogged=false]", IRON); I.lay(c, y - len - 1, "lantern[hanging=true,waterlogged=false]", LANTERN); } else for (int k = 1; k <= 1 + i % 3; k++) I.set(c, y - k, p.vein == CLAY ? p.crust : p.vein); }
            for (int i = 0; i < 4; i++) { double a = back - 1.2 - i * .5; int c = I.cell(K[0] + Math.cos(a) * 9.5, K[1] + Math.sin(a) * 9.5); if (I.free(c, S + G) && I.hard(c, S + G - 1)) I.lay(c, S + G, i % 2 == 0 ? "barrel[facing=up,open=false]" : "decorated_pot[facing=south,cracked=false,waterlogged=false]", PLANKS); }
            int g = I.cell(K[0] + Math.cos(back + .35) * 20, K[1] + Math.sin(back + .35) * 20); for (int y = S + G; y < S + G + 6; y++) if (I.hard(g, y)) { I.lay(g, y - 1, "lantern[hanging=true,waterlogged=false]", LANTERN); break; } });
        return new double[]{mouth[0], mouth[1], Math.floor(K[0] - Math.cos(back) * 5) + .5, Math.floor(K[1] - Math.sin(back) * 5) + .5};
    }
    /** A floor of planks on top, a mast, a cloth of three colours one can see from the sea. */
    private static void crown(MidKit I, double[] K, P p) {
        final int S = I.sea, F = S + TOP, hub = I.cell(K[0], K[1]); I.built(() -> { for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) { int c = hub + z * I.nx + x; if (hypot(x, z) > 4.4) continue; for (int y = F - 4; y < F - 1; y++) if (!I.hard(c, y)) I.set(c, y, p.crust); I.lay(c, F - 1, "smooth_sandstone", SANDSTONE); for (int y = F; y < F + 5; y++) if (!I.free(c, y)) I.drop(c, y); }
            for (int y = 0; y < 15; y++) I.lay(hub, F + y, y < 10 ? "stripped_acacia_log[axis=y]" : "acacia_fence", y < 10 ? LOG_DARK : PLANKS_RED); I.lay(hub, F + 15, "lantern[hanging=false,waterlogged=false]", LANTERN);
            for (int y = 5; y < 14; y++) for (int x = 1; x <= 1 + (13 - y) * .8; x++) I.lay(hub + x, F + y, p.cloth[(y - 5) / 3] + "_wool", WOOL_WHITE);
            I.lay(hub + 2 - 2 * I.nx, F, "barrel[facing=up,open=false]", PLANKS); I.lay(hub - 2 * I.nx, F, "lantern[hanging=false,waterlogged=false]", LANTERN); });
    }
    /** The chequerboard: rows of basins with dykes between them; brine, drying crust, or a crop of cones. */
    private static void pans(MidKit I, com.raftime.endlessocean.isles.design2.Settlement v, P p, double[] V, double[] K, double[][] west, double[] out, double[] dune, double[] kq, Rng r, long sd, int side) {
        final int S = I.sea, Y = S + G - 1, nx = I.nx; int[] f = I.earth(); Line l = I.seg(west); boolean[] no = new boolean[I.n2]; for (int c = 0; c < I.n2; c++) no[c] = !v.free(c) || f[c] != Y || -out[c] < 15 || kq[c] < 37 || l.d()[c] < 5.5; no = I.grow(no, 2); final boolean[] bad = no;
        int ox = 14 + r.integers(0, 6), x = ox, row = 0; while (x < nx - 24) { int w = r.integers(10, 17), z = 14 + r.integers(0, 8), col = 0; while (z < I.nz - 20) { int d = r.integers(8, 13); pan(I, p, bad, x, z, w, d, row + col, r, sd); z += d + (col % 3 == 2 ? 3 : 2); col++; } x += w + (row % 3 == 2 ? 4 : 2); row++; }
        for (int[] q : new int[][]{{12, 9}, {9, 11}, {8, 7}}) for (int b = ox; b < nx - 24; b += 2) for (int z = 14; z < I.nz - 24; z += 2) if (!bad[z * nx + b]) pan(I, p, bad, b, z, q[0], q[1], b / 11 + z / 10, r, sd); // smaller ones in the corners the board leaves
    }
    private static void pan(MidKit I, P p, boolean[] bad, int x0, int z0, int w, int d, int odd, Rng r, long sd) {
        final int S = I.sea, Y = S + G - 1, nx = I.nx; double roll = r.random(); String floor = p.brine[r.integers(3)]; boolean ok = true; for (int z = z0 - 1; z <= z0 + d && ok; z++) for (int x = x0 - 1; x <= x0 + w && ok; x++) ok = !bad[z * nx + x]; if (!ok) return; for (int z = z0 - 1; z <= z0 + d; z++) for (int x = x0 - 1; x <= x0 + w; x++) bad[z * nx + x] = true; int kind = odd % 2 == 0 ? roll < .8 ? 0 : 1 : roll < .55 ? 2 : roll < .8 ? 1 : 0; // brine beside salt, like a board of two colours
        I.built(() -> { for (int z = z0 - 1; z <= z0 + d; z++) for (int x = x0 - 1; x <= x0 + w; x++) { int c = z * nx + x; boolean rim = z < z0 || x < x0 || z == z0 + d || x == x0 + w; if (rim) { I.lay(c, Y, p.dyke, TERRACOTTA); continue; } int e = Math.min(Math.min(x - x0, x0 + w - 1 - x), Math.min(z - z0, z0 + d - 1 - z)); I.blocks.remove(c * I.ny + Y);
            if (kind == 0) { I.lay(c, Y - 1, e == 0 && hash(c, 51, sd) < .6 ? "calcite" : floor, CLAY); I.set(c, Y, WATER); } else { I.drop(c, Y); I.lay(c, Y - 1, hash(c, 52, sd) < (kind == 1 ? .25 : .7) ? "smooth_quartz" : "calcite", QUARTZ); } }
            if (kind == 2) for (int z = z0 + 2; z < z0 + d - 1; z += 4) for (int x = x0 + 2; x < x0 + w - 1; x += 4) { int c = z * nx + x; if (hash(c, 53, sd) < .1) continue; int high = 2 + (hash(c, 54, sd) < .45 ? 1 : 0); for (int y = 0; y < high; y++) I.lay(c, Y + y, "smooth_quartz", QUARTZ); for (int q : new int[]{1, -1, nx, -nx}) I.lay(c + q, Y, "smooth_quartz" + (hash(c + q, 55, sd) < .35 ? "_slab[type=bottom,waterlogged=false]" : ""), QUARTZ); }
            if (kind == 1 && hash(x0, z0, sd) < .6) { int c = (z0 + d / 2) * nx + x0 + w / 2; I.lay(c, Y, "barrel[facing=up,open=false]", PLANKS); I.lay(c + 1, Y, "smooth_quartz", QUARTZ); I.lay(c + 1 + nx, Y, "smooth_quartz_slab[type=bottom,waterlogged=false]", QUARTZ); } });
    }
    /** Wagons that the wind pushes over the flat: four wheels, a bed full of salt, a mast and one three-cornered sail. */
    private static void wagons(MidKit I, com.raftime.endlessocean.isles.design2.Settlement v, P p, double[][] west, double[][] road, Rng r, long sd) {
        final int S = I.sea, Y = S + G, nx = I.nx; int[] f = I.earth(); double gone = 8; int n = 0; double[] last = west[0]; I.built(() -> {}); for (double[] q : west) { gone += hypot(q[0] - last[0], q[1] - last[1]); last = q; if (gone < 15) continue; int hub = I.cell(q[0], q[1]); boolean ok = true; for (int x = -5; x <= 5 && ok; x++) for (int z = -3; z <= 3 && ok; z++) { int c = hub + z * nx + x; ok = v.free(c) && f[c] == Y - 1 && I.free(c, Y); } if (!ok) continue; gone = 0; final int k = n++; final String cloth = p.cloth[k % 3] + "_wool"; I.built(() -> {
            for (int x = -3; x <= 3; x++) for (int z = -1; z <= 1; z++) { int c = hub + z * nx + x; I.lay(c, Y + 1, Math.abs(x) == 3 ? "acacia_slab[type=bottom,waterlogged=false]" : "acacia_planks", PLANKS_RED); if (Math.abs(x) < 3 && x != 0 && k != 2) I.lay(c, Y + 2, hash(c, 61, sd) < .5 ? "smooth_quartz" : hash(c, 61, sd) < .75 ? "smooth_quartz_slab[type=bottom,waterlogged=false]" : "hay_block[axis=x]", QUARTZ); }
            for (int x = -2; x <= 2; x += 4) for (int z = -2; z <= 2; z += 4) { int c = hub + z * nx + x; I.lay(c, Y, "stripped_dark_oak_log[axis=z]", LOG_DARK); I.lay(c, Y + 1, "dark_oak_slab[type=bottom,waterlogged=false]", PLANKS_DARK); } for (int x = -2; x <= 2; x += 4) for (int z = -1; z <= 1; z++) I.lay(hub + z * nx + x, Y, "dark_oak_log[axis=z]", LOG_DARK); // wheels on their axles
            for (int y = 2; y < 11; y++) I.lay(hub, Y + y, y < 9 ? "stripped_acacia_log[axis=y]" : "acacia_fence", LOG_DARK); for (int y = 4; y < 10; y++) for (int x = 1; x <= 1 + (9 - y) * .75; x++) I.lay(hub + x, Y + y, y == 6 ? "white_wool" : cloth, WOOL_WHITE); }); }
    }
    /** Cloths on poles, where there is room beside the lanes. */
    private static void shades(MidKit I, com.raftime.endlessocean.isles.design2.Settlement v, P p, double[] V, Rng r, long sd) {
        final int S = I.sea, nx = I.nx; int[] f = I.earth(); List<double[]> at = new ArrayList<>(); for (int i = 0, n = 0; i < 900 && n < 7; i++) { double x = V[0] + r.uniform(-50, 50), z = V[1] + r.uniform(-28, 32); int hub = I.cell(x, z), a = r.integers(2, 4), b = r.integers(2, 4), g = f[hub] + 1; boolean ok = true; for (double[] o : at) ok &= hypot(o[0] - x, o[1] - z) > 12; for (int u = -a - 1; u <= a + 1 && ok; u++) for (int w = -b - 1; w <= b + 1 && ok; w++) { int c = hub + w * nx + u; ok = v.free(c) && f[c] == g - 1; for (int y = g; y < g + 6 && ok; y++) ok = I.free(c, y) && !I.blocks.containsKey(c * I.ny + y); } if (!ok) continue; at.add(new double[]{x, z}); final int k = n++; I.built(() -> {
            for (int u = -a; u <= a; u++) for (int w = -b; w <= b; w++) { int c = hub + w * nx + u; boolean post = Math.abs(u) == a && Math.abs(w) == b; if (post) for (int y = 0; y < 4; y++) I.lay(c, g + y, y < 1 ? "cut_sandstone" : "acacia_fence", y < 1 ? SANDSTONE : PLANKS_RED); I.lay(c, g + 4, p.cloth[mod(u + k, 4) < 2 ? k % 3 : (k + 1) % 3] + "_wool", WOOL_WHITE); }
            I.lay(hub, g, k % 2 == 0 ? "smooth_quartz" : "barrel[facing=up,open=false]", QUARTZ); I.lay(hub + 1, g, k % 3 == 0 ? "decorated_pot[facing=south,cracked=false,waterlogged=false]" : "smooth_quartz_slab[type=bottom,waterlogged=false]", PLANKS); I.lay(hub, g + 3, "lantern[hanging=true,waterlogged=false]", LANTERN); }); }
    }
}
