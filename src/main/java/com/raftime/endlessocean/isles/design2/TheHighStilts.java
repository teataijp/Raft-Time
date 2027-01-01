package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.MidKit.*;

/**
 * 133 The High Stilts. Tidal flats, cut by creeks and dotted with green hummocks, and over them a village on piles in three storeys: the boat people low by the channel, the homes above them,
 * the elders highest. One hut stands alone on four long legs, more than twice as high as all others; its stair climbs round it, and below its floor hangs a box that is on no plan.
 */
public final class TheHighStilts implements Blueprint {
    private record P(String n, com.raftime.endlessocean.isles.design2.Setting k, Mat flat, Mat green, Mat bar, String[] t, String wood, String roof, double temp, double humid) {}
    private static final P[] PAL = {new P("brown flats", com.raftime.endlessocean.isles.design2.Setting.MANGROVE, MUD, GRASS_LUSH, SAND, new String[]{"oak", "bush", "bush"}, "mangrove", "spruce", .6, .7),
        new P("white flats", com.raftime.endlessocean.isles.design2.Setting.TROPICAL, SAND, GRASS_LUSH, SAND, new String[]{"jungle", "bush", "bush"}, "jungle", "bamboo_mosaic", .8, .3), new P("grey flats", com.raftime.endlessocean.isles.design2.Setting.MANGROVE, CLAY, GRASS_DRY, GRAVEL, new String[]{"birch", "bush", "bush"}, "mangrove", "mangrove", .3, .2)};
    private static final int LOW = 4, MID = 8, TOP = 12, NEST = 31; // feet levels of the three storeys and of the lone hut

    @Override public Volume build(long seed) {
        final int n = 312; MidKit I = new MidKit(n, 92, seed, 22); Rng r = I.r; P p = PAL[mod((int) seed - 1, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; final int S = I.sea; int side = r.choice(-1, 1);
        // ---- flats, creeks, hummocks and a bar on the sea side
        double[] ro = I.field((x, z, c) -> hypot(x * .94, z)), th = I.field((x, z, c) -> Math.atan2(z, x)); double[] land = I.field((x, z, c) -> 104 + 15 * I.ang(th[c], 1.9, 3, 3) + 8 * I.ang(th[c], 5, 4, 2) - ro[c]), out = I.sdist(I.mask((x, z, c) -> land[c] <= 0)); double bend = r.uniform(15, 26), ph = r.uniform(0, TAU);
        int m = r.integers(6, 9); double[][] hum = new double[m][]; double t0 = r.uniform(0, TAU); for (int i = 0; i < m; i++) { double t = t0 + TAU * (i + r.uniform(-.25, .25)) / m; hum[i] = new double[]{Math.cos(t) * r.uniform(74, 92), Math.sin(t) * r.uniform(74, 90), r.uniform(9, 17), r.uniform(3, 7)}; }
        double[] green = I.field((x, z, c) -> { double v = 0; for (double[] q : hum) v = Math.max(v, q[3] * (1 - sm(.35, 1.15, hypot(x - q[0], z - q[1]) / q[2] + .3 * fbm(x / 8, z / 8, seed + 11, 2)))); return v; });
        double[] way = I.field((x, z, c) -> Math.abs(x - bend * Math.sin((z - 30) / 34 + ph) + bend * Math.sin(ph)) + (z < 30 ? hypot(0, 30 - z) : 0)); // the channel the boats come in by
        double[] h = I.field((x, z, c) -> {
            if (out[c] > 0) { double v = I.sea(out[c], x, z); return Math.min(v, Math.max(-9, (way[c] - 12) * .8)); } double in = -out[c], v = 1.0 + .5 * fbm(x / 15, z / 15, seed + 5, 2), creek = Math.abs(fbm(x / 30, z / 30, seed + 6, 2)) + .5 * Math.max(0, 1 - ro[c] / 26); v -= 2.9 * (1 - sm(.04, .13, creek)) * sm(3, 12, in); if (green[c] > .2) v = Math.max(v, .8 + green[c]);
            double bar = 1 - sm(3, 8, Math.abs(in - 9 - 3 * fbm(x / 20, z / 20, seed + 7, 2))); if (I.ang(th[c], 1.4, 9, 2) > -.05) v = Math.max(v, 1 + 1.6 * bar * sm(-.1, .3, fbm(x / 13, z / 13, seed + 8, 3))); return Math.min(Math.min(v, .9 + in * .3), Math.max(-9, (way[c] - 11) * .7)); });
        I.ground(h, SANDSTONE); byte[] top = new byte[I.n2]; for (int c = 0; c < I.n2; c++) top[c] = (green[c] > .9 ? p.green : -out[c] < 17 && h[c] > 1.3 ? p.bar : p.flat).id; I.skin(top, Opt.o().on(SANDSTONE).under(p.flat == MUD ? MUD : p.flat == CLAY ? CLAY : SAND).depth(3).beach(p.flat).bed(p.flat == SAND ? SAND : MUD).slope(2.2)); I.flood();
        // ---- the village: three lanes one behind the other, each five higher; slanting ways between them
        com.raftime.endlessocean.isles.design2.Settlement v = new com.raftime.endlessocean.isles.design2.Settlement(I, p.k, seed).turf(p.green).deck(LOW); double[] T = {side * 38.5, -52.5}; double w = r.uniform(-3, 3), len = r.uniform(42, 50);
        v.quay(0, 26, 0, 1, 14); v.lane(new double[][]{{0, 26}, {0, 11}}, 4); v.lane(new double[][]{{-len, 9 + w}, {-20, 12 - w}, {0, 11}, {20, 9 + w}, {len, 12}}, 3.6);
        v.deck(MID); v.lane(new double[][]{{-side * (len - 5), 10}, {-side * (len + 3), 0}, {-side * (len - 5), -13}, {-side * 26, -16 + w}}, 3.2); v.lane(new double[][]{{-side * 26, -16 + w}, {0, -15 - w}, {side * (len - 4), -15}}, 3.4); v.lane(new double[][]{{side * 14, 10}, {side * 15, 0}, {side * 14, -15}}, 3);
        v.deck(TOP); v.lane(new double[][]{{side * (len - 5), -15}, {side * (len + 6), -24}, {side * (len + 7), -34}, {T[0] + side * 8, -40}}, 3); v.lane(new double[][]{{T[0] + side * 8, -40}, {T[0], -39}, {0, -40 + w}, {-side * (len - 14), -39}}, 3.2);
        v.deck(NEST); double q = 8; double[][] up = {{T[0], -39}, {T[0] - side * 2, T[1] + q + 2}, {T[0] - side * q, T[1] + q - 1}, {T[0] - side * q, T[1] - q + 1}, {T[0] - side * (q - 1), T[1] - q}, {T[0] + side * (q - 1), T[1] - q}, {T[0] + side * q, T[1] - q + 1}, {T[0] + side * q, T[1] - 1}, {T[0] + side * q, T[1] + 1}}; v.lane(up, 2.6); v.deck(TOP); v.reserve(T[0], T[1], 12);
        nest(I, T, side, p, seed); String[] home = p.k == com.raftime.endlessocean.isles.design2.Setting.TROPICAL ? new String[]{"reef_hut", "gallery"} : new String[]{"fisher", "wing", "two_rooms"}; int f = r.integers(3);
        v.settle(0, 4, 2, 1, 1); for (int i = 0; i < 4; i++) attempt(v, home[(f + i) % home.length], side * (18 - 14 * i) + r.uniform(-2, 2), -40 + (i % 2 == 0 ? -3.6 : 3.6), i % 2 == 0 ? 2 : 0); for (int i = 0; i < 3; i++) attempt(v, home[(f + i + 1) % home.length], side * (26 - 22 * i), -15 - 3.8, 2); v.settle(5, 0, 0, 0, 0); v.finish(""); if (Boolean.getBoolean("eo.faults")) System.out.println(seed + " houses " + v.houses.size() + " people " + v.residents() + " " + v.faults);
        I.sweep(60);
        // ---- life on the flats
        I.plant(p.t, .05, Trees.of((x, z, c) -> v.free(c) && green[c] > 1.4 && !I.blocks.containsKey(c * I.ny + S) ? 1 : 0).gap(4, 3)); I.plant("bush", .02, Trees.of((x, z, c) -> v.free(c) && green[c] > .9 ? 1 : 0).gap(3, 2)); I.coral(.03, (x, z, c) -> out[c] > 6 ? 1 : 0);
        double[] a = {0, 42}; for (Anchor k : I.anchors) if (k.kind().equals(Anchor.LANDING)) a = new double[]{k.x(), k.z()}; I.arrive(a, 4); I.loot(T[0] - 2, NEST, T[1] - 2, "main"); I.loot(T[0] + 2, NEST - 6, T[1] + 2, "secret"); double[] far = hum[0], near = hum[1]; for (double[] k : hum) { if (hypot(k[0] - a[0], k[1] - a[1]) > hypot(far[0] - a[0], far[1] - a[1])) far = k; if (hypot(k[0] - a[0], k[1] - a[1]) < hypot(near[0] - a[0], near[1] - a[1])) near = k; } I.cache("side", far, 26, p.bar, GRAVEL);
        I.route("up to the lone hut", T[0], NEST, T[1], 2.5); I.secret(T[0], NEST - 6, T[1]); I.route("the highest storey", 0, TOP, -40 + w, 5); I.mustSail("channel to the pier", bend * Math.sin(50 / 34. + ph) - bend * Math.sin(ph), 80, 9); I.keep(T, 11, -4, NEST + 24);
        I.plot(near); I.plots(2); I.raft(a[0] + 9, a[1] + 5); I.cam(Math.PI / 2 - side * .55, 0, 24, "day", 1.25, 16); I.label(a, "Landing: the pier"); I.label(T[0], T[1], "The lone hut", NEST + 14); I.label(T[0], T[1] - 1, "Secret: the box under the floor", NEST - 5); I.label(far, "Hummock");
        I.shot("three storeys", new double[]{-side * 14, 52}, 9, new double[]{side * 14, -20}, 13); I.shot("the lone hut", new double[]{T[0] - side * 34, T[1] + 26}, 6, T, NEST - 4); I.shot("round the hut", new double[]{T[0] + side * 7.5, T[1] + 5}, NEST + 2, new double[]{0, 10}, 6); I.shot("in the hut", new double[]{T[0] + 3, T[1] + 3}, NEST + 1, new double[]{T[0] - 3, T[1] - 3}, NEST); I.shot("under the decks", new double[]{-side * 6, -28}, 2, new double[]{side * 20, -18}, 7); I.shot("middle lane", new double[]{-side * 24, -16 + w}, MID + 2, new double[]{side * 20, -15}, MID + 2); return I;
    }

    /** A house more, where there is room for it; none is no fault. */
    private static void attempt(com.raftime.endlessocean.isles.design2.Settlement v, String plan, double x, double z, int front) { int n = v.faults.size(); if (v.place(plan, x, z, front) == null) while (v.faults.size() > n) v.faults.remove(v.faults.size() - 1); }
    /** Four legs with crossed braces, a hut with a pointed roof, a hatch in its floor and a box between the legs below. */
    private static void nest(MidKit I, double[] T, int side, P p, long seed) {
        final int S = I.sea, hub = I.cell(T[0], T[1]), F = S + NEST; String log = p.wood + "_log", pl = p.wood.equals("jungle") ? "bamboo_planks" : p.wood + "_planks", st = p.roof + "_stairs"; Mat wood = p.wood.equals("jungle") ? PLANKS : PLANKS_RED, thatch = p.roof.equals("spruce") ? PLANKS_DARK : p.roof.equals("mangrove") ? PLANKS_RED : BAMBOO; I.built(() -> {
            for (int a = -4; a <= 4; a += 8) for (int b = -4; b <= 4; b += 8) { int c = hub + b * I.nx + a; for (int y = I.floor(c) - 2; y < F + 4; y++) I.lay(c, y, log + "[axis=y]", LOG_DARK); }
            for (int f = 0; f < 4; f++) for (int y = S + 3; y < F - 8; y++) { int k = mod(y - S - 3, 14), a = (k < 7 ? k : 13 - k) - 3; for (int s = -1; s <= 1; s += 2) { int u = s * a, c = hub + (f < 2 ? (f == 0 ? -4 : 4) * I.nx + u : u * I.nx + (f == 2 ? -4 : 4)); I.lay(c, y, "stripped_" + log + "[axis=y]", LOG_DARK); } } // crossed braces on all four sides
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) { int c = hub + z * I.nx + x, m = Math.max(Math.abs(x), Math.abs(z)); if (m == 6 && x * side != 6) continue; if (m == 6 && Math.abs(z) > 2 || v(I, c, F - 1)) continue; I.lay(c, F - 1, pl, wood); } // floor, with a bridge to the head of the stair
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) { int c = hub + z * I.nx + x, m = Math.max(Math.abs(x), Math.abs(z)); boolean door = x * side >= 4 && Math.abs(z) <= 1; if (m == 5) { if (!door) I.lay(c, F, p.wood + "_fence", wood); continue; } if (m != 4 || Math.abs(x) == 4 && Math.abs(z) == 4) continue; boolean win = Math.abs(Math.min(Math.abs(x), Math.abs(z))) < 2; for (int y = 0; y < 4; y++) { if (door && y < 3) continue; if (win && y > 0 && y < 3) continue; I.lay(c, F + y, y == 3 ? "stripped_" + log + "[axis=" + (Math.abs(x) == 4 ? "z" : "x") + "]" : pl, wood); } }
            for (int k = 0; k <= 5; k++) for (int x = -5 + k; x <= 5 - k; x++) for (int z = -5 + k; z <= 5 - k; z++) { int m = Math.max(Math.abs(x), Math.abs(z)); if (m != 5 - k) continue; int c = hub + z * I.nx + x; for (int y = k == 0 ? 0 : -1; y < (k == 0 ? 1 : 2); y++) { boolean lip = y == (k == 0 ? 0 : 1) && k < 5; String to = Math.abs(x) >= Math.abs(z) ? x > 0 ? "west" : "east" : z > 0 ? "north" : "south"; I.lay(c, F + 4 + 2 * k - (k == 0 ? 0 : 1) + y, lip ? st + "[facing=" + to + ",half=bottom,shape=straight,waterlogged=false]" : p.roof.equals("bamboo_mosaic") ? "bamboo_mosaic" : p.roof + "_planks", thatch); } } // a roof twice as steep as the others
            int ridge = F + 15; I.lay(hub, ridge, "stripped_" + log + "[axis=y]", LOG_DARK); I.lay(hub, ridge + 1, p.wood + "_fence", wood); I.lay(hub, ridge + 2, "lantern[hanging=false,waterlogged=false]", LANTERN);
            // the box between the legs, with a ladder from a hatch
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) { int c = hub + z * I.nx + x, m = Math.max(Math.abs(x), Math.abs(z)); if (Math.abs(x) == 4 && Math.abs(z) == 4) continue; for (int y = F - 7; y < F - 1; y++) if (m == 4 || y == F - 7) I.lay(c, y, y == F - 7 || y == F - 2 ? "stripped_" + log + "[axis=" + (Math.abs(x) == 4 ? "z" : "x") + "]" : pl, wood); else if (!I.free(c, y)) I.drop(c, y); }
            int l = hub - side * 3 + 3 * I.nx; for (int y = F - 6; y < F; y++) I.lay(l, y, y == F - 1 ? p.wood + "_trapdoor[facing=north,half=top,open=false,powered=false,waterlogged=false]" : "ladder[facing=north,waterlogged=false]", y == F - 1 ? wood : VINE);
            I.lay(hub, F - 2, "lantern[hanging=true,waterlogged=false]", LANTERN); I.lay(hub - 3 - 2 * I.nx, F - 6, "barrel[facing=up,open=false]", PLANKS); I.lay(hub - 3 - I.nx, F - 6, "decorated_pot[facing=east,cracked=false,waterlogged=false]", PLANKS); I.lay(hub - 2 - 3 * I.nx, F - 6, "crafting_table", PLANKS);
            I.lay(hub, F + 3, "lantern[hanging=true,waterlogged=false]", LANTERN); for (int y = F + 4; y < F + 14 && I.free(hub, y); y++) I.lay(hub, y, "chain[axis=y,waterlogged=false]", IRON);
            I.lay(hub - side * 3 - 3 * I.nx, F, "loom[facing=south]", PLANKS); I.lay(hub - side * 3 - I.nx, F, "barrel[facing=up,open=false]", PLANKS); I.lay(hub - side * 2 + 3 * I.nx, F, "cartography_table", PLANKS); });
    }
    private static boolean v(MidKit I, int c, int y) { return I.blocks.containsKey(c * I.ny + y); }
}
