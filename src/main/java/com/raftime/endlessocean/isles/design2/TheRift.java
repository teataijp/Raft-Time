package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 121 The Rift. A fault has let one half of the island drop: a low forested shelf on one side, a sheer escarpment of the other forest on the other, and a fjord of lava between them. A cable
 * bridge hangs from two pairs of stone towers high over the mouth. Below the head falls there is a second landing, seen only from above, with a cave behind it.
 */
public final class TheRift implements Blueprint {
    private static final String PLAN = "36.262343 39.637477 24.3646 27.4363 x2.58464453";
    private static final int S = HellKit.SEA, SHELF = 11, DECK = 41, HEAD = -70;
    private static final class Kit extends HellKit { Kit(long seed) { super(304, seed); } }

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; I.plan(PLAN, 250, "36"); int s = r.random() < .5 ? -1 : 1, kind = r.integers(0, 3); HellKit.Wood LO = kind == 1 ? HellKit.BLUE : HellKit.RED, HI = kind == 1 ? HellKit.RED : HellKit.BLUE; boolean wall = kind == 2; Mat hiRock = wall ? BASALT : BLACKSTONE; I.pal = kind == 0 ? "crimson below" : kind == 1 ? "warped below" : "basalt wall";
        double p1 = r.uniform(0, TAU), amp = r.uniform(5, 9), high = r.uniform(60, 68), zb = r.uniform(36, 46); java.util.function.DoubleUnaryOperator ax = z -> -s * (22 + amp * Math.sin(z / 34 + p1) + 5 * sm(20, 80, z)), hw = z -> 11.5 + 8.5 * sm(-30, 78, z);
        double[] n1 = I.noise(26, seed + 21, 3), n2 = I.noise(9, seed + 22, 3); double axb = ax.applyAsDouble(zb), hb = hw.applyAsDouble(zb), lowX = axb + s * (hb + 5), highX = axb - s * (hb + 6);
        double[] site = {s * 50, 16}, view = {-s * 62, -14}; double cz = -50, cx = ax.applyAsDouble(cz) - s * (hw.applyAsDouble(cz) + 1); // second landing on the high side
        double[] h = I.field((x, z, c) -> {
            double q = Math.min(I.coast[c], (106 - Math.pow(x * x * x * x + z * z * z * z, .25)) / 20 + .6 * n1[c] + .25 * n2[c]), j = I.hex.rd()[c], d = (x - ax.applyAsDouble(z)) * s, w = hw.applyAsDouble(z) + 2.6 * n2[c], lo = 1 - hypot((x - s * 40) / 62, (z - 6) / 80) + .13 * n1[c], up = 1 - hypot((x + s * 64) / 44, (z + 2) / 84) + .13 * n1[c]; boolean low = d > 0; double m = Math.max(low ? lo : up, Math.min(.5, q * .5) - .12); if (z < HEAD + 4) m = Math.max(m, 1 - hypot((x + s * 14) / 50, (z + 78) / 26) + .1 * n1[c]);
            if (m < 0) return -2 - 13 * sm(0, -.16, m); double v;
            if (low) { double back = d - w, lip = 25 * sm(-12, 14, z) * sm(84, 66, z) + 13 * sm(-30, -60, z); double st = fbm(x / 27, z / 27, seed + 41, 3); v = 3 + (SHELF - 3 + 1.6 * n1[c] + 5 * sm(.12, .2, st) + 6 * sm(.4, .47, st) - 5 * sm(-.22, -.32, st)) * sm(0, .3, m) + lip * sm(26, 9, back) * sm(0, .2, m) + 1.5 * j * sm(18, 8, back); }
            else { double back = -d - w, top = high + 7 * n1[c] - .22 * Math.max(0, back - 20) - 9 * sm(20, 78, Math.abs(z - 4)); v = Math.min(top - 6 * j * sm(12, 2, back), 4 + 260 * Math.max(0, up)); if (up < .03) v = Math.min(v, 1.5 + 3 * j); if (wall && back < 34) v = Math.min(v, top - Math.floor((34 - Math.min(34, back)) / 9) * (3 + 7 * hash((long) Math.floor(I.hex.x()[c] / 9), (long) Math.floor(I.hex.z()[c] / 9), seed))); }
            // the fjord, square walled, closed at the head by a hanging valley
            double g = Math.abs(d) - w; if (z > HEAD) { if (g < 0) v = -12; else if (g < 4) v = Math.min(v, v * .75 + 8 * j); } else { double val = 25 + 4 * sm(HEAD, HEAD - 24, z); if (g < 9) v = Math.max(Math.min(v, val + Math.max(0, g) * 1.6), g < 3 ? val : v); if (z < HEAD - 24) v = Math.min(v, val + 6 - (HEAD - 24 - z) * 2.2); }
            return v; });
        double by = 1; I.edit(h, (v, x, z, c) -> { double d = hypot((x - cx) * 1.1, (z - cz) * .8); return d < 7 && v < 10 ? Math.max(v, by) : v; }); I.flat(h, site[0], site[1], 20, SHELF + 1, 8);
        double[][] lowWay = I.climb(h, new double[][]{{0, 82}, {s * 14, 64}, {s * 34, 40}, {s * 27, 16}, {lowX + s * 24, -8}, {lowX + s * 14, 2}, {lowX + s * 13, 20}, {lowX + s * 11, zb - 7}, {lowX + s * 6, zb - 1}}, 2.4, DECK, .55); I.road1(h, lowWay, 4.6, 4);
        double[][] hiWay = I.climb(h, new double[][]{{highX - s * 6, zb}, {highX - s * 12, zb - 2}, {highX - s * 18, zb - 14}, {highX - s * 14, zb - 30}, {highX - s * 28, zb - 38}, {view[0], view[1]}, {ax.applyAsDouble(-30) - s * (hw.applyAsDouble(-30) + 9), -30}}, DECK, high - 5, .6); I.road1(h, hiWay, 4.6, 4); double[] seat = hiWay[hiWay.length - 1];
        for (double[] t : new double[][]{{lowX, zb}, {highX, zb}}) I.edit(h, (v, x, z, c) -> { double d = Math.max(Math.abs(x - t[0]) - 5, Math.abs(z - t[1]) - 9); return d < 0 ? DECK : d < 5 && v < DECK ? Math.max(v, DECK - d * 5) : v; });
        I.edit(h, (v, x, z, c) -> { double f = Math.abs(x) + 5 * fbm(x / 12, z / 12, seed + 10, 2); if (z > 92 && f < 46) v = Math.min(v, -13 + 15 * sm(20, 46, f)); return I.rim(v, x, z); });
        { boolean[] m = I.mask((x, z, c) -> h[c] > -1); int[] cnt = {0}, l = label(m, I.nx, I.nz, false, cnt), n = new int[cnt[0] + 1]; for (int q : l) n[q]++; for (int c = 0; c < I.n2; c++) if (l[c] > 0 && n[l[c]] < 90) h[c] = -7; } // no lone slivers in the lava
        I.ground(h, NETHERRACK); double tilt = r.uniform(-.05, .05); // the same beds on both banks, thrown apart by the fault
        I.paint((c, y, m) -> { if (m != NETHERRACK.id) return null; boolean low = (I.X[c] - ax.applyAsDouble(I.Z[c])) * s > 0; double e = y - S + (low ? 24 : 0) + tilt * I.Z[c] + 1.5 * n1[c]; int k = Math.floorMod((int) Math.floor(e), 34); return low ? k < 3 ? BLACKSTONE : k < 5 ? TERRACOTTA_BROWN : k > 20 && k < 24 ? BASALT : null : k < 3 ? NETHERRACK : k < 5 ? TERRACOTTA_BROWN : k > 20 && k < 24 ? TUFF : hiRock; });
        I.keep(); double[] sl = I.relief(I.land, 2), gr = I.noise(15, seed + 12, 3); for (int c = 0; c < I.n2; c++) { int y = I.land[c] - S; boolean low = (I.X[c] - ax.applyAsDouble(I.Z[c])) * s > 0; if (y >= 2 && sl[c] < 4 && gr[c] > -.45 && !(I.Z[c] < HEAD && y < 32 && Math.abs(I.X[c] - ax.applyAsDouble(I.Z[c])) < 14)) { I.set(c, I.land[c], (low ? LO : HI).top()); I.set(c, I.land[c] - 1, NETHERRACK); } else if (y >= -1 && y < 2) I.set(c, I.land[c], gr[c] > .2 ? MAGMA : BLACKSTONE); }
        falls(I, ax, hw); I.sea(); I.trail(lowWay, 3.4, BLACKSTONE, BLACKSTONE, 3); I.trail(hiWay, 3.4, BLACKSTONE, BLACKSTONE, 3); bridge(I, lowX, highX, zb, s, LO, HI); landing2(I, cx, cz, s);
        java.util.function.BiPredicate<Double, Double> clear = (x, z) -> dist(x, z, lowWay) > 6 && dist(x, z, hiWay) > 6 && hypot(x - site[0], z - site[1]) > 23 && Math.abs((x - ax.applyAsDouble(z)) * s) > hw.applyAsDouble(z) + 9 && Math.abs(z - zb) > 14;
        for (int i = 0, k = 0; i < 60 && k < 7; i++) { boolean low = k < 4; double x = (low ? s : -s) * r.uniform(low ? 14 : 52, low ? 88 : 94), z = r.uniform(-60, 62); if (!clear.test(x, z) || I.at(x, z) < 5 || sl[I.cell(x, z)] > 6 || !low && I.at(x, z) > 62) continue; double H = low ? r.uniform(22, 34) : r.uniform(13, 18); I.giant(low ? LO : HI, x, z, H, low ? r.uniform(12, 17) : r.uniform(8, 11), r.uniform(-4, 4), r.uniform(-4, 4), 5, 12); k++; }
        Volume.Test free = (x, z, c) -> clear.test(x, z); for (int k = 0; k < 2; k++) { boolean low = k == 0; HellKit.Wood W = low ? LO : HI; I.forest(W.name(), .016, Opt.o().where((x, z, c) -> free.at(x, z, c) ? sm(-.2, .4, gr[c]) : 0).lo(4).hi(66).on(W.top()).size(.7, 1.1)); I.undergrowth(W, .28, (x, z, c) -> free.at(x, z, c) && fbm(x / 6, z / 6, seed + 13, 2) > .3); }
        I.quay(82, 96, 13, OBSIDIAN, BLACKSTONE); for (int i = 10; i < lowWay.length - 8; i += Math.max(8, lowWay.length / 6)) I.post(lowWay[i][0] + s * 3, lowWay[i][1] + 3, BASALT); for (int i = 14; i < hiWay.length - 6; i += Math.max(8, hiWay.length / 4)) I.post(hiWay[i][0] - s * 3, hiWay[i][1] + 3, BASALT);
        int sy = I.floor(I.cell(seat[0], seat[1])) - S + 1; I.chest(seat[0], sy, seat[1], "main"); I.lantern(seat[0] + 2, I.at(seat[0] + 2, seat[1]), seat[1]); I.site(site[0], site[1], 19); I.mood(s * 40, 0, LO == HellKit.RED ? NetherRED : NetherBLUE); I.mood(-s * 70, 0, wall ? com.raftime.endlessocean.isles.design.NetherKit.DELTA : HI == HellKit.RED ? NetherRED : NetherBLUE);
        I.label(0, 90, "Quay", 3); I.label(site, "Lower shelf (building shelf)"); I.label(ax.applyAsDouble(zb), zb, "Cable bridge", DECK + 2); I.label(seat, "Lookout over the head"); I.label(ax.applyAsDouble(HEAD), HEAD, "Head falls", 26); I.label(cx, cz, "Second landing", 3);
        I.mustWalk("quay to the bridge", 0, 91.5, lowX, DECK + 1, zb, 4); I.mustWalk("over the bridge to the lookout", 0, 91.5, seat[0], sy, seat[1], 4); I.mustSail("up the fjord to the second landing", ax.applyAsDouble(cz) + s * 2, cz, 5); I.mustSail("under the bridge", ax.applyAsDouble(zb), zb, 6); I.close(r.integers(0, 4)); return I;
    }
    private static final double[] NetherRED = com.raftime.endlessocean.isles.design.NetherKit.RED, NetherBLUE = com.raftime.endlessocean.isles.design.NetherKit.BLUE;

    /** A shallow river in the hanging valley, a curtain down the end wall, and the push at its foot. */
    private static void falls(Kit I, java.util.function.DoubleUnaryOperator ax, java.util.function.DoubleUnaryOperator hw) {
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], w = Math.abs(x - ax.applyAsDouble(z) - 1.5 * Math.sin(z / 6)); if (z > HEAD + 1 || z < HEAD - 23) continue; int y = I.land[c]; double wide = 3.6 + .06 * (HEAD - z); if (w < wide && y - S > 10) { int top = 23 + S; for (int k = top + 1; k < top + 9; k++) if (k <= y) I.set(c, k, AIR); I.set(c, top, LAVA); I.set(c, top - 1, LAVA); I.set(c, top - 2, BLACKSTONE); } else if (w < wide + 2 && y - S > 10 && y - S < 34) I.set(c, y, hash(c, 1, I.seed) < .5 ? MAGMA : BLACKSTONE); }
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c]; if (z < HEAD - 1 || z > HEAD + 3 || Math.abs(x - ax.applyAsDouble(HEAD) - 1.5 * Math.sin(HEAD / 6.)) > 3.4) continue; if (I.land[c] - S < 5) for (int y = 0; y <= 23; y++) I.set(c, y + S, LAVA); }
        I.hook("falls", ax.applyAsDouble(HEAD), 0, HEAD + 4, 12);
    }
    /** Two pairs of towers, a taut cable from head to head on each side, chains down to beams under a deck five wide. */
    private static void bridge(Kit I, double lx, double hx, double zb, int s, HellKit.Wood LO, HellKit.Wood HI) {
        int z0 = (int) Math.floor(zb), a = (int) Math.floor(Math.min(lx, hx)), b = (int) Math.floor(Math.max(lx, hx)), L = b - a, top = DECK + 15; Mat deck = HI.stem();
        I.built(() -> { for (int x : new int[]{a, b}) { int out = x == a ? -1 : 1; I.pave(x - 4, z0 - 7, x + 4, z0 + 7, DECK, BLACKSTONE, BRICK_BLACK, BLACKSTONE, 9); for (int q = -1; q < 2; q += 2) { int z = z0 + q * 5; I.sdf((X, Y, Z) -> { double t = Y - DECK; return Math.max(Math.abs(X - x - .5), Math.abs(Z - z - .5)) - (2.6 - .09 * Math.max(0, t)); }, BLACKSTONE, x - 4, x + 5, DECK - 12, top, z - 4, z + 5); I.box(x - 1, top, z - 1, x + 1, top, z + 1, BRICK_BLACK); I.box(x, top + 1, z, x, top + 1, z, GOLD); I.box(x - 2, DECK + 4, z - 2, x + 2, DECK + 4, z + 2, BRICK_BLACK); // stay behind the tower, down into the rock
                for (int k = 0; k <= 13; k++) { int X = x + out * k; for (int e = 0; e < 2; e++) { int y = top - k - e; if (y > I.at(X, z) - 4) I.set(I.cell(X + .5, z + .5), y + S, BRICK_NETHER); } } I.box(x + out * 13, DECK - 6, z, x + out * 13, DECK + 1, z, BLACKSTONE); } I.box(x, DECK + 11, z0 - 4, x, DECK + 12, z0 + 4, BRICK_BLACK); } });
        for (int k = 1; k < L; k++) { double t = k / (double) L; int X = a + k, y = DECK - (int) Math.rint(3.2 * 4 * t * (1 - t)), cy = top - (int) Math.rint((top - DECK - 3) * 4 * t * (1 - t)); double tn = (k + 1.) / L; int cn = top - (int) Math.rint((top - DECK - 3) * 4 * tn * (1 - tn));
            I.built(() -> { for (int z = z0 - 3; z <= z0 + 3; z++) for (int q = 0; q < 6; q++) if (q > 0) I.set(I.cell(X + .5, z + .5), y + q + S, AIR); I.box(X, y, z0 - 2, X, y, z0 + 2, deck); if (X % 4 == 0) I.box(X, y - 1, z0 - 5, X, y - 1, z0 + 5, BRICK_NETHER); for (int q = -1; q < 2; q += 2) { I.box(X, y, z0 + q * 3, X, y, z0 + q * 3, BRICK_NETHER); I.box(X, Math.min(cy, cn), z0 + q * 5, X, Math.max(cy, cn), z0 + q * 5, BRICK_NETHER); } });
            for (int q = -1; q < 2; q += 2) { I.block(X + .5, y + 1, z0 + q * 3 + .5, "minecraft:nether_brick_fence[east=true,west=true]", BRICK_NETHER); if (X % 4 == 0) for (int e = y; e < Math.min(cy, cn); e++) I.block(X + .5, e, z0 + q * 5 + .5, "minecraft:chain[axis=y]", IRON); if (X % 8 == 0) I.block(X + .5, y + 2, z0 + q * 3 + .5, "minecraft:lantern[hanging=false]", LANTERN); } }
    }
    /** The hidden landing: a shelf of obsidian under the escarpment and a cave behind it, well clear of the falls. */
    private static void landing2(Kit I, double cx, double cz, int s) {
        double bx = cx - s * 17; I.built(() -> { for (int c = 0; c < I.n2; c++) { double x = (I.X[c] - cx) * -s, z = I.Z[c] - cz; if (x < -5 || x > 6 || Math.abs(z) > 6) continue; for (int y = -14; y <= 1; y++) I.set(c, y + S, y == 1 ? Math.abs(z) > 5 || x < -4 ? BLACKSTONE : BRICK_BLACK : OBSIDIAN); for (int y = 2; y < 9; y++) I.set(c, y + S, AIR); }
            I.sdf((x, y, z) -> Math.max(Math.sqrt((x - bx) * (x - bx) + (z - cz) * (z - cz) + (y - 4) * (y - 4) * 1.7) - 8, 2 - y), null, bx - 9, bx + 9, 2, 11, cz - 9, cz + 9); I.tube(new double[][]{{cx - s * 3, 4.6, cz}, {bx, 4.6, cz}}, new double[]{2.7}, null); for (int c = 0; c < I.n2; c++) if (hypot(I.X[c] - bx, I.Z[c] - cz) < 8 || Math.abs(I.Z[c] - cz) < 2.5 && (I.X[c] - cx) * -s > 3 && (I.X[c] - cx) * -s < 16) I.set(c, 1 + S, hash(c, 2, I.seed) < .14 ? MAGMA : BLACKSTONE); });
        I.chest(bx - s * 5, 2, cz, "secret"); I.secret(bx, 2, cz); I.block(Math.floor(bx - s * 4) + .5, 2, Math.floor(cz) + 3.5, "minecraft:shroomlight", SHROOMLIGHT); I.block(Math.floor(bx - s * 4) + .5, 2, Math.floor(cz) - 2.5, "minecraft:barrel[facing=up]", PLANKS); I.lantern(cx + s * 3, 2, cz + 4); I.lantern(cx + s * 3, 2, cz - 4); I.landing(cx + s * 2, cz, 5);
    }
}
