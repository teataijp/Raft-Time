package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.*;

/**
 * 118 Crimson Bay. A dark ridge bends round a bay of red fungi like a hook. An obsidian pier lies at the tip of the near arm; the market path follows the shore into a court of blackstone under
 * the overlapping caps. The oldest fungus stands over a hollow, and a notch in the ridge behind it lets a second path in from the weather side.
 */
public final class CrimsonBay implements Blueprint {
    private static final String PLAN = "34.272433536374 37.3352 23.7577 22.36 x2.4855";
    private static final int COURT = 6, S = HellKit.SEA;
    private static final class Kit extends HellKit { Kit(long seed) { super(272, seed); } }

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; I.plan(PLAN, 220, "36"); int s = r.random() < .5 ? -1 : 1; Mat rock = r.random() < .5 ? BLACKSTONE : BASALT; I.pal = rock == BASALT ? "basalt ridge" : "blackstone ridge"; HellKit.Wood W = HellKit.RED;
        double k = r.uniform(.88, 1.12), px = -s * r.uniform(2, 26), hi = r.uniform(36, 46), low = r.uniform(.7, 1);
        double[][] crest = spline(new double[][]{{0, 64, 4}, {s * 17, 55, 7}, {s * 33 * k, 30, 13 * low}, {s * 37 * k, 0, 21 * low}, {s * 24, -34, 30}, {px, -56, hi}, {-s * 48, -48, hi * .84}, {-s * 76, -20, 25 * low}, {-s * 84, 14, 13}, {-s * 72, 46, 6}, {-s * 58, 58, 3}}, 8); double[] ys = new double[crest.length]; for (int i = 0; i < ys.length; i++) ys[i] = crest[i][2];
        double ox = -s * r.uniform(18, 30), oz = -22, nx = ox * 1.25, nz = -78; Near N = new Near(); // the oldest fungus, and the notch behind it
        double[][] sea = {{-s * 26, 20}, {-s * 33, 52}, {-s * 24, 122}};
        double[] h = I.field((x, z, c) -> {
            double X = I.hex.x()[c], Z = I.hex.z()[c], bend = 6 * fbm(x / 26, z / 26, seed + 5, 3), q = I.coast[c]; Grid.seg(x + bend, z - bend, crest, N); double t = N.t, y = along(t, ys), in = hypot(x + s * 20, z - 6) < hypot(at2(crest, t, 0) + s * 20, at2(crest, t, 1) - 6) ? 1 : -1, d = N.d * in, w = 9 + y * .42;
            // inside: a wall, then the shelf the forest stands on; outside: the weather cliff in two steps with a ledge between
            double v; if (d > 0) { double wall = y - Math.max(0, d - w * .35) * 2.1; v = Math.max(wall, d < w + 13 ? 4.5 + 1.4 * fbm(x / 14, z / 14, seed + 6, 2) : 4.5 - (d - w - 13) * .55); } else { double e = -d + 3 * I.hex.rd()[c]; v = e < w * .5 ? y : e < w * .5 + 9 ? y * .55 - (e - w * .5) * .3 : y * .55 - 3 - (e - w * .5 - 9) * 2.6; if (y < 9) v = y - e * .8; }
            v += (d < 4 ? 5 * fbm(X / 13, Z / 13, seed + 7, 3) * sm(6, 22, y) : 0); if (q > .25 && v < 3 && d < 0 && d > -40) v = Math.max(v, 1.4 + 2.6 * sm(.25, .9, q) * I.hex.rd()[c] + 1.5 * sm(-40, -20, d)); // low ledges the plan asks for outside the hook
            double bay = hypot((x + s * 24) / 1.04, z - 16) + 4 * fbm(x / 17, z / 17, seed + 8, 2); if (bay < 34) v = Math.min(v, -11 + 14 * sm(20, 34, bay)); double mouth = dist(x, z, sea) + 6 * fbm(x / 13, z / 13, seed + 10, 3); if (mouth < 26) v = Math.min(v, -11 + 14 * sm(14, 26, mouth)); // the bay and its mouth
            double front = hypot(x, Math.min(0, z - 98)) + 6 * fbm(x / 13, z / 13, seed + 11, 3); if (front < 36) v = Math.min(v, -12 + 15 * sm(19, 36, front)); if (Math.abs(x) < 13 && z > 56 && z < 80) v = Math.max(v, 1); return I.rim(v, x, z); });
        double cx = -s * 8, cz = -20; I.edit(h, (v, x, z, c) -> { double d = Math.min(hypot(x - cx, z - cz) - 20, hypot(x - ox, z - oz) - 15) + 3 * fbm(x / 9, z / 9, seed + 9, 2); return d < 0 ? COURT : d < 7 ? v + (COURT - v) * (1 - d / 7) : v; });
        double[] st = {-s * 78, 24}; I.flat(h, st[0], st[1], 18, 8, 8); // building shelf on the far arm
        double[][] walk = {{0, 66, 2}, {s * 12, 54, 4}, {s * 21, 34, 5}, {s * 21, 10, 5}, {s * 10, -10, 6}, {cx, cz, 6}}, back = {{s * 21, 34, 5}, {s * 40, 26, 9}, {s * 58, 4, 9}, {s * 56, -30, 10}, {s * 30, -66, 12}, {nx * .4, -84, 12}, {nx, nz, 9}, {ox * 1.12, -56, 5}, {ox, oz - 8, 3}};
        I.road(h, walk, 6, 5); I.road(h, back, 5, 4); I.ground(h, rock); double[] gr = I.noise(15, seed + 12, 3); I.bands(rock, 1.6, b(rock, 7), b(rock == BASALT ? BLACKSTONE : BASALT, 3), b(NETHERRACK, 2), b(rock, 5));
        I.keep(); int[] f = I.land; double[] sl = I.relief(f, 2); for (int c = 0; c < I.n2; c++) { int y = f[c] - S; if (y >= 2 && y < 17 + 5 * gr[c] && sl[c] < 3 && gr[c] > (I.coast[c] < 1 && y < 4 ? .2 : -.45)) { I.set(c, f[c], W.top()); I.set(c, f[c] - 1, NETHERRACK); } else if (y >= -1 && y < 2 && gr[c] > .1) I.set(c, f[c], gr[c] > .4 ? MAGMA : NETHERRACK); }
        double toBay = Math.atan2(16 - oz, -s * 24 - ox); I.giant(W, ox, oz, 46, r.uniform(31, 35), Math.cos(toBay) * 9, Math.sin(toBay) * 9, 7, 60); 
        hollow(I, ox, oz, nx, nz, back); I.sea(); court(I, cx, cz, walk, ox, oz);
        // the caps: the oldest over the hollow, two more that slide over and under it, the rest along the shelf
        props(I, ox, oz, W);
        double[][] more = {{s * 20, -26, 33, 21, 5}, {-s * 54, -14, 37, 22, 5}, {s * 33, 14, 21, 13, 4}, {-s * 64, 34, 18, 12, 4}, {s * 8, -46, 27, 14, 4}}; for (double[] g : more) { double x = g[0] + r.uniform(-4, 4), z = g[1] + r.uniform(-4, 4); if (I.at(x, z) < 3 || dist(x, z, walk) < 7) continue; I.giant(W, x, z, g[2] * r.uniform(.88, 1.12), g[3] * r.uniform(.9, 1.1), (-s * 20 - x) * .1, (4 - z) * .1, (int) g[4], (int) g[3]); }
        Test free = (x, z, c) -> hypot(x - cx, z - cz) > 23 && hypot(x - ox, z - oz) > 16 && dist(x, z, walk) > 4.5 && dist(x, z, back) > 4 && hypot(x - st[0], z - st[1]) > 20; I.forest("crimson", .012, Opt.o().where((x, z, c) -> free.at(x, z, c) ? sm(-.2, .4, gr[c]) : 0).lo(4).on(W.top()).size(.7, 1.2)); I.undergrowth(W, .3, (x, z, c) -> free.at(x, z, c) && fbm(x / 6, z / 6, seed + 13, 2) > .28);
        I.quay(66, 80, 11, OBSIDIAN, BLACKSTONE); for (int i = 2; i < back.length - 2; i++) I.post(back[i][0] + (back[i][0] - 0) / 60 * 3, back[i][1] - 3, BASALT);
        double lx = s * 38 * k, lz = 2; I.chestOn(cx + s * 13, I.at(cx + s * 13, cz - 9), cz - 9, "main"); I.site(st[0], st[1], 18); I.mood(0, 0, NetherKitRED); I.mood(st[0], st[1], NetherKitRED);
        I.label(0, 74, "Obsidian pier", 3); I.label(cx, cz, "Court", COURT + 1); I.label(ox, oz, "The oldest fungus", 50); I.label(nx, nz, "Notch in the ridge", 12); I.label(st[0], st[1], "Building shelf"); I.label(ox, oz, "Hollow", 1);
        I.mustWalk("pier to the court", 0, 75.5, cx, COURT, cz, 5); I.mustWalk("round the ridge into the hollow", 0, 75.5, ox, -2, oz, 4); I.mustSail("into the bay", -s * 24, 20, 8); I.close(r.integers(0, 4)); return I;
    }
    private static final double[] NetherKitRED = com.raftime.endlessocean.isles.design.NetherKit.RED;
    private static double at2(double[][] p, double t, int k) { double q = t * (p.length - 1); int i = (int) Math.min(p.length - 2, q); return p[i][k] + (p[i + 1][k] - p[i][k]) * (q - i); }

    /** The room under the root collar: a round vault with its floor at the level of the lava outside but walled off by six blocks of rock, open to the notch behind and by a stair to the court. */
    private static void hollow(Kit I, double ox, double oz, double nx, double nz, double[][] back) {
        I.built(() -> { I.sdf((x, y, z) -> Math.max(hypot(x - ox, z - oz) - 12.5, Math.max(-8 - y, y - 4)), BLACKSTONE, ox - 13, ox + 13, -8, 4, oz - 13, oz + 13, true); I.sdf((x, y, z) -> { double d = hypot(x - ox, z - oz); return Math.max(d - 8.4 + Math.max(0, y) * 1.1, Math.max(-2 - y, y - 3)); }, null, ox - 9, ox + 9, -3, 3, oz - 9, oz + 9);
            double[][] in = {{nx, nz, 9}, {ox * 1.12, -56, 5}, {ox * 1.04, oz - 18, 1}, {ox, oz - 7, -3}}; I.tube(new double[][]{{nx, 12, nz + 4}, {ox * 1.12, 8.4, -56}, {ox * 1.04, 3.6, oz - 18}, {ox, -.6, oz - 7}}, new double[]{4, 3.4, 2.7, 2.4}, null); I.trail(in, 3.4, BLACKSTONE, BLACKSTONE, 3); });
        // up to the court, along the side that looks away from the pier
        int e = ox < 0 ? 1 : -1; for (int k = 0; k <= 9; k++) for (int w = -1; w < 2; w++) { double x = ox + e * (6 + k), z = oz + 2 + w; int y = -3 + k, c = I.cell(x, z); for (int q = 1; q < 6; q++) { I.set(c, y + q + S, AIR); I.tag[c * I.ny + y + q + S] = Volume.BUILT; } I.foot(c, y, BLACKSTONE); if (k == 0 || k == 9) { int K = y; I.built(() -> I.set(c, K + S, BRICK_BLACK)); } else I.block(x, y, z, HellKit.BB + "_stairs[facing=" + (e > 0 ? "east" : "west") + ",half=bottom]", BRICK_BLACK); }
        I.built(() -> { for (int c = 0; c < I.n2; c++) { double q = hypot(I.X[c] - ox, I.Z[c] - oz); if (q < 8.4 && q > 6.2 && hash(c, 1, I.seed) < .6 && I.get(c, -3 + S) != 0 && I.get(c, -2 + S) == 0) I.set(c, -3 + S, SHROOMLIGHT); } }); I.chest(ox - e * 5, -2, oz + 1, "secret"); I.secret(ox, -2, oz);
    }
    /** Two leaning supports the keepers set under the oldest cap, each on a shoe of blackstone. */
    private static void props(Kit I, double ox, double oz, HellKit.Wood W) { int y = COURT; for (int k = -1; k < 2; k += 2) { double a = k * 1.15 + (ox < 0 ? .6 : Math.PI - .6), x = ox + Math.cos(a) * 13, z = oz + Math.sin(a) * 13; int g = I.at(x, z); if (g < 2) continue; I.tube(new double[][]{{x, g - 2, z}, {ox + Math.cos(a) * 2.5, y + 24, oz + Math.sin(a) * 2.5}}, new double[]{1.9, 1.3}, W.stem()); I.cyl(x, g - 2, g + 1, z, 3, BLACKSTONE); } }
    /** Paving in worn rounds, the market path in dark red masonry, three stalls and hanging lamps on posts. */
    private static void court(Kit I, double cx, double cz, double[][] walk, double ox, double oz) {
        I.built(() -> { for (int c = 0; c < I.n2; c++) { double q = hypot(I.X[c] - cx, I.Z[c] - cz) + 1.2 * fbm(I.X[c] / 5, I.Z[c] / 5, I.seed + 14, 2), p = dist(I.X[c], I.Z[c], walk); int y = I.land[c]; if (y < S + 1) continue; double st = (I.X[c] - ox) * (ox < 0 ? 1 : -1); if (st > 9.5 && st < 15.4 && Math.abs(I.Z[c] - oz - 2) < 1.6) continue; /* the stair from the vault comes up here */ if (q < 19.5 && Math.abs(y - S - COURT) < 2) { y = COURT + S - 1; for (int k = 1; k < 8; k++) if (I.tag[c * I.ny + y + k] != Volume.BUILT) I.set(c, y + k, AIR); I.set(c, y - 1, BLACKSTONE); I.set(c, y, p < 2 ? BRICK_RED : q > 18 ? BRICK_BLACK : (int) (q / 4) % 2 == 0 ? BLACKSTONE : hash(c, 2, I.seed) < .2 ? BLACKSTONE : BRICK_BLACK); } else if (p < 1.9) I.set(c, y, BRICK_RED); else if (p < 2.8 && hash(c, 3, I.seed) < .5) I.set(c, y, BRICK_BLACK); } });
        for (int k = 0; k < 3; k++) { double a = (cx < 0 ? 0 : Math.PI) + (k - 1) * .95 * (cx < 0 ? 1 : -1) - .5 * (cx < 0 ? 1 : -1); stall(I, (int) Math.floor(cx + Math.cos(a) * 14.5), (int) Math.floor(cz + Math.sin(a) * 14.5), k); }
        // light to walk by: lamps sunk into the paving in two rings, standing lanterns round the edge
        for (int k = 0; k < 20; k++) { double q = k < 7 ? 7.5 : 14.5, a = k < 7 ? k * TAU / 7 : (k - 7) * TAU / 13 + .2, x = cx + Math.cos(a) * q, z = cz + Math.sin(a) * q; int c = I.cell(x, z), y = COURT + S - 1; if (I.get(c, y + 1) != 0 || Mat.kind(I.get(c, y)) != 1) continue; I.block(c, y, "minecraft:shroomlight", SHROOMLIGHT); }
        for (int k = 0; k < 9; k++) { double a = k * TAU / 9 + .5, x = cx + Math.cos(a) * 17.4, z = cz + Math.sin(a) * 17.4; int c = I.cell(x, z), y = COURT + S - 1; if (I.get(c, y + 1) != 0 || Mat.kind(I.get(c, y)) != 1 || dist(x, z, walk) < 3) continue; I.box(x, COURT, z, x, COURT + 1, z, BRICK_NETHER); I.lantern(x, COURT + 2, z); }
        double[][] p = spline(walk, 8); for (int i = 7; i < p.length - 6; i += 9) { double dx = p[i + 1][0] - p[i][0], dz = p[i + 1][1] - p[i][1], l = hypot(dx, dz); I.post(p[i][0] - dz / l * 3.6, p[i][1] + dx / l * 3.6, BRICK_NETHER); }
    }
    /** A stall five by four: posts of crimson fence, a counter with goods, a cloth roof on beams. */
    private static void stall(Kit I, int x, int z, int k) {
        int y = COURT; String[] goods = {"minecraft:crimson_fungus", "minecraft:nether_wart_block", "minecraft:bone_block[axis=y]"}; Mat[] cloth = {WOOL_RED, BRICK_NETHER, WOOL_RED};
        for (int a = 0; a < 5; a++) for (int b = 0; b < 4; b++) { int c = I.cell(x + a + .5, z + b + .5); I.foot(c, y, BLACKSTONE); for (int q = 0; q < 5; q++) { I.set(c, y + q + S, AIR); I.tag[c * I.ny + y + q + S] = Volume.BUILT; } boolean post = (a == 0 || a == 4) && (b == 0 || b == 3); if (post) for (int q = 0; q < 3; q++) I.block(x + a + .5, y + q, z + b + .5, "minecraft:crimson_planks", CRIMSON_STEM); int A = a, B = b; I.built(() -> I.put(x + A + .5, y + 3, z + B + .5, A % 2 == 0 ? cloth[k] : CRIMSON_STEM)); if (b == 3 && a > 0 && a < 4) { I.block(x + a + .5, y, z + b + .5, "minecraft:barrel[facing=up]", PLANKS); if (a == 2) I.block(x + a + .5, y + 1, z + b + .5, goods[k].contains("fungus") ? "minecraft:shroomlight" : goods[k], k == 0 ? SHROOMLIGHT : k == 1 ? CRIMSON_CAP : BONE); } }
        I.block(x + 2.5, y + 2, z + 1.5, "minecraft:lantern[hanging=true]", LANTERN);
    }
}
