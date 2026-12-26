package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.SOUL;

/**
 * 122 Soul Terraces. Pairs of weathered pillars walk out of the lava toward wide tiers of ash. A stair that changes sides on every tier climbs to a sunken court of blue flames; its smoke vents
 * lead the eye to a screen of stone, and behind that a stair goes down into the crypt. The second tier is open and level: most first portals come out there.
 */
public final class SoulTerraces implements Blueprint {
    private static final String PLAN = "34.255575 26.24335273 36.43 23.46 15.27 17.67 14.16";
    /** Levels of the four tiers, floor of the court and of the crypt; middle of the court. */
    private static final int[] T = {4, 10, 18, 27}; private static final int COURT = 24, CRYPT = 12, CZ = -70, S = HellKit.SEA;
    private static final class Kit extends HellKit { Kit(long seed) { super(300, seed); } }

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; I.plan(PLAN, 250, "46"); int s = r.random() < .5 ? -1 : 1; boolean pale = r.random() < .5; Mat rock = pale ? TUFF : BASALT, band = pale ? BASALT : BLACKSTONE; I.pal = pale ? "tuff tiers" : "basalt tiers";
        double bow = r.uniform(.003, .0065), skew = r.uniform(-.12, .12); double[] n1 = I.noise(30, seed + 21, 3), edge = {r.uniform(40, 46), r.uniform(-26, -20), r.uniform(-43, -39)}; int[] side = r.random() < .4 ? new int[]{s, -s, s} : r.random() < .5 ? new int[]{-s, -s, s} : new int[]{s, -s, -s}; double[] at = {side[0] * r.uniform(18, 26), side[1] * r.uniform(24, 34), side[2] * r.uniform(8, 16)};
        for (int i = 0; i < 3; i++) at[i] = Math.rint(at[i]); java.util.function.DoubleUnaryOperator arc = x -> bow * x * x * (Math.abs(x) > 40 ? 1.2 : 1) + skew * x;
        double[] site = {-s * 66, 6}; double[] h = I.field((x, z, c) -> {
            double q = I.coast[c], j = I.hex.rd()[c], X = I.hex.x()[c], Z = I.hex.z()[c], m = Math.max(q * .8, 1 - hypot(x / 90, (z + 20) / 96) + .1 * n1[c]), led = fbm(X / 21, Z / 21, seed + 41, 3); if (m < 0) return -2 - 13 * sm(0, -.16, m);
            double e = Z + 0 * X, v = T[0] - 1; for (int i = 0; i < 3; i++) { double d = edge[i] + arc.applyAsDouble(X) * (i == 1 ? .5 : 1) * (i == 0 ? 1 : -.35) + 5 * n1[c] - e; if (d > 0) v = T[i + 1] - 1 - (d < 3.2 ? 1 + 3 * j : 0) + (d > 8 ? led > .3 ? 2 : led > .16 ? 1 : led < -.34 ? -1 : 0 : 0); }
            if (Z < CZ - 24 + 6 * n1[c]) v = Math.max(v, T[3] + 4 + 13 * sm(CZ - 24, CZ - 34, Z) * (.6 + .8 * sm(-60, 60, X * s)) - 4 * j); // a low wall of rock behind the court, higher on one side
            double shore = 3 + 40 * m; return Math.min(v, shore + 2 * j); });
        I.edit(h, (v, x, z, c) -> { double d = hypot(x, z - 2) - 30; return d < 0 ? T[1] - 1 : d < 5 ? v + (T[1] - 1 - v) * (1 - d / 5) * .8 : v; }); I.flat(h, site[0], site[1], 19, T[1] - 1, 7);
        // pads and cuts for the three flights
        int[] z0 = new int[3]; for (int i = 0; i < 3; i++) { int n = T[i + 1] - T[i], x = (int) at[i], k = i; double ze = edge[i] + arc.applyAsDouble(x) * (i == 1 ? .5 : 1) * (i == 0 ? 1 : -.35); int lo = (int) Math.rint(ze + n * .6); z0[i] = lo; I.edit(h, (v, X, Z, c) -> { double a = Math.abs(X - x); if (a > 10) return v; double u = Z - lo; if (u >= 0 && u < 7) return a < 7 ? T[k] - 1 : v; if (u < 0 && u > -n) return a < 5 ? T[k] - 2 - u : a < 7 ? T[k] - u : Math.max(v, Math.min(T[k + 1] - 1, T[k] - 1 - u)); if (u <= -n && u > -n - 7) return a < 8 ? T[k + 1] - 1 : v; return v; }); }
        I.edit(h, (v, x, z, c) -> { double d = Math.max(Math.abs(x) - 24, Math.abs(z - CZ) - 20); if (d < 0) v = T[3] - 1; else if (d < 4 && z > CZ - 20) v = v + (T[3] - 1 - v) * (1 - d / 4); if (Math.abs(x) < 10 && z > 62 && z < 74) v = Math.max(v, T[0] - 1); double f = Math.abs(x) + 5 * fbm(x / 12, z / 12, seed + 10, 2); if (z > 80 && f < 52) v = Math.min(v, -13 + 15 * sm(24, 52, f)); return I.rim(v > 1.5 ? v + 1 : v, x, z); }); // heights so far name the floor block
        // walks between the flights
        double[][] way = {{0, 66}, {0, 58}, {at[0], z0[0] + 5}, {at[0], z0[0] - 10}, {0, 14}, {at[1], z0[1] + 5}, {at[1], z0[1] - 11}, {at[2], z0[2] + 4}, {at[2], z0[2] - 12}, {0, CZ + 21}};
        I.ground(h, rock); I.bands(rock, 1, com.raftime.endlessocean.isles.design.NetherKit.b(rock, 4), com.raftime.endlessocean.isles.design.NetherKit.b(band, 2), com.raftime.endlessocean.isles.design.NetherKit.b(rock, 2), com.raftime.endlessocean.isles.design.NetherKit.b(DEEPSLATE, 1)); I.keep(); double[] sl = I.relief(I.land, 2), gr = I.noise(13, seed + 12, 3);
        for (int c = 0; c < I.n2; c++) { int y = I.land[c] - S; if (y < 1) { if (y >= -2 && gr[c] > .3) I.set(c, I.land[c], MAGMA); continue; } if (sl[c] > 3.5) continue; double d = dist(I.X[c], I.Z[c], way); Mat m = d < 1.7 ? hash(c, 1, seed) < .3 ? BLACKSTONE : BRICK_BLACK : d < 2.6 && hash(c, 2, seed) < .5 ? BLACKSTONE : gr[c] > .4 ? GRAVEL : SOUL_SAND; I.set(c, I.land[c], m); if (m == SOUL_SAND) I.set(c, I.land[c] - 1, SOUL_SAND); }
        I.sea(); for (int i = 0; i < 3; i++) I.stairs((int) at[i], z0[i], T[i] - 1, -1, T[i + 1] - T[i], 3, HellKit.BB, BRICK_BLACK, BLACKSTONE, rock);
        procession(I, r, s, rock); ribs(I, s); court(I); crypt(I, s); I.quay(66, 80, 13, BRICK_BLACK, BLACKSTONE); I.stairs(0, 66, 2, -1, 1, 6, HellKit.BB, BRICK_BLACK, BLACKSTONE, BLACKSTONE); I.pave(-6, 56, 5, 64, T[0] - 1, BLACKSTONE, BRICK_BLACK, BLACKSTONE, 6);
        // guides: a lamp stone beside the walk at every turn, and small spires at the edges of the tiers
        for (int i = 2; i < way.length - 1; i++) I.post(way[i][0] + (way[i][0] < 0 ? -5 : 5), way[i][1], BASALT); for (int i = 0; i < 60; i++) { double x = r.uniform(-84, 84), z = r.uniform(-86, 52); if (I.at(x, z) < 3 || dist(x, z, way) < 7 || hypot(x, z - 2) < 30 || hypot(x - site[0], z - site[1]) < 23 || Math.abs(x) < 26 && z < CZ + 26 || i % 2 == 0 && sl[I.cell(x, z)] < 3) continue; double H = r.uniform(4, 13), w = r.uniform(1.4, 2.6); int y = I.at(x, z); I.tube(new double[][]{{x, y - 4, z}, {x + r.uniform(-2, 2), y + H, z + r.uniform(-2, 2)}}, new double[]{w * 1.4, w * .6}, i % 3 == 0 ? band : rock); }
        // drums of a pillar that fell across the second tier long ago
        double fa = r.uniform(-.5, .5), fx = s * 44, fz = 26; for (int i = 0; i < 5; i++) { double x = fx + Math.cos(fa) * (i * 7.4 - 14), z = fz + Math.sin(fa) * (i * 7.4 - 14) + (i % 2) * 1.5; if (I.at(x, z) < 6 || dist(x, z, way) < 6 || hypot(x - s * 58, z - 0) < 14) continue; int y = I.at(x, z); double L = 2.9 - .1 * i, c1 = Math.cos(fa + .1 * i), s1 = Math.sin(fa + .1 * i); I.sdf((X, Y, Z) -> { double a = (X - x) * c1 + (Z - z) * s1, b = -(X - x) * s1 + (Z - z) * c1; return Math.max(Math.abs(a) - L, hypot(b, Y - y - 1.6) - 3.6); }, BASALT, x - 6, x + 6, y - 3, y + 6, z - 6, z + 6); }
        I.site(site[0], site[1], 18); I.mood(0, 0, SOUL); I.label(0, 74, "Quay", 3); I.label(0, 0, "Open terrace (portals)"); I.label(0, CZ, "Court of blue flames", COURT + 1); I.label(site, "Building shelf"); I.label(0, 108, "The procession", 24);
        I.mustWalk("quay to the open terrace", 0, 75.5, 0, T[1], 6, 5); I.mustWalk("up the turning stair to the court", 0, 75.5, 0, COURT + 1, CZ + 4, 4); I.mustWalk("behind the screen into the crypt", 0, 75.5, 0, CRYPT + 1, CZ + 4, 4); I.mustSail("between the pillars", 0, 112, 8); I.close(r.integers(0, 4)); return I;
    }

    /** Pairs of pillars from the open lava to the quay, each on its own root, taller toward the land; one has lost its head, one leans hard. */
    private static void procession(Kit I, Rng r, int s, Mat rock) {
        int broke = r.integers(0, 10), hard = r.integers(0, 10), k = 0; for (int i = 0; i < 5; i++) for (int q = -1; q < 2; q += 2, k++) { double z = 122 - i * 11.5 + r.uniform(-2, 2), x = q * (17.5 + 2.2 * i + r.uniform(-1.5, 1.5)), H = (16 + 8 * i) * r.uniform(.85, 1.12), w = 3.6 + .35 * i, lx = r.uniform(-.09, .09) + (k == hard ? q * .22 : 0), lz = r.uniform(-.06, .06); if (k == broke) H *= .5; double HH = H, ph = r.uniform(0, 6); int id = k;
            I.sdf((X, Y, Z) -> { double y = Math.max(0, Y), a = X - x - lx * y, b = Z - z - lz * y, t = y / HH, an = Math.PI / 8 + ph, u = a * Math.cos(an) - b * Math.sin(an), v = a * Math.sin(an) + b * Math.cos(an); double waist = w * (1 + .55 * Math.pow(1 - Math.min(1, y / 9), 2) + (Y < 0 ? -Y * .11 : 0) - .22 * Math.sin(Math.PI * clip(t, 0, 1)) + (t > .86 ? .25 : 0) + (Math.floorMod((int) Math.floor(Y), 9) == 4 ? -.09 : 0)); if (Y > HH - (id == broke ? 3.5 * hash((long) Math.floor(X), (long) Math.floor(Z), I.seed) : .7 * Math.abs(u) * .3)) return 1; return Math.max(Math.max(Math.abs(u), Math.abs(v)), (Math.abs(u) + Math.abs(v)) * .75) - waist; }, BASALT, x - 14, x + 14, HellKit.DEEP, H, z - 9, z + 9);
            for (int c = 0; c < I.n2; c++) if (Math.abs(I.X[c] - x) < 15 && Math.abs(I.Z[c] - z) < 10) for (int y = 2; y < H; y++) if (I.is(c, y + S, BASALT)) { int m = Math.floorMod(y, 9); if (m == 4) I.set(c, y + S, BLACKSTONE); else if (m > 4 && hash(c, y / 9, I.seed) < .25) I.block(c, y + S, "minecraft:polished_basalt[axis=y]", BASALT); }
            if (k != broke && i % 2 == 0) { int y = (int) H + 1; double X = Math.floor(x + lx * H) + .5, Z = Math.floor(z + lz * H) + .5; int c = I.cell(X, Z), t = I.floor(c) - S; if (t > 6) { I.set(c, t + S, SOUL_SAND); I.block(X, t + 1, Z, "minecraft:soul_lantern[hanging=false]", LANTERN); } } }
    }
    /** What is left of something large that died on the ash: five pairs of ribs, half buried. */
    private static void ribs(Kit I, int s) {
        double x0 = s * 58, z0 = 12; for (int i = 0; i < 6; i++) { double z = z0 + 14 - i * 6, H = 9 + 5 * Math.sin(Math.PI * (i + .6) / 6), w = 6 + 3 * Math.sin(Math.PI * (i + .6) / 6); for (int q = -1; q < 2; q += 2) { if (i == 4 && q > 0) continue; int y = I.at(x0 + q * w, z); if (y < 3) continue; I.tube(new double[][]{{x0 + q * w * .8, y - 4, z}, {x0 + q * w * 1.25, y + H * .4, z}, {x0 + q * w * .9, y + H * .85, z + .5}, {x0 + q * 1.2, y + H, z + 1}}, new double[]{1.5, 1.35, 1.1, .8}, BONE); } }
    }
    /** The court: a U of ashlar round a sunk floor, open to the stair; beds of soul soil with real fire along the inside of both arms behind a kerb, and a line of vents down the middle. */
    private static void court(Kit I) {
        I.built(() -> { for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c] - CZ, a = Math.abs(x); if (a > 22 || z < -18 || z > 21) continue; boolean open = z > 15; double wall = open ? a - 9 : Math.max(a - 18, -z - 14); // > 0: outside the sunk floor
                for (int y = CRYPT - 2; y <= T[3] - 1; y++) I.set(c, y + S, BLACKSTONE); for (int y = T[3]; y < T[3] + 16; y++) I.set(c, y + S, AIR); if (wall > 0) { boolean rim = wall < 2 && !open; I.set(c, T[3] - 1 + S, rim ? BRICK_DEEP : a > 20 || z < -16.5 ? BRICK_BLACK : BLACKSTONE); if (!open && wall >= 2) { int H = Math.floorMod((int) Math.floor(a > 18 ? z : x), 6) < 4 ? 3 : 2; for (int y = 0; y < H; y++) I.set(c, T[3] + y + S, y == H - 1 ? BRICK_DEEP : BLACKSTONE); } continue; }
                int top = open ? COURT + (int) Math.min(3, Math.max(0, z - 17)) : COURT; for (int y = top + 1; y < T[3]; y++) I.set(c, y + S, AIR); I.set(c, top + S, (Math.floorDiv((int) Math.floor(x), 3) + Math.floorDiv((int) Math.floor(z), 3) & 1) == 0 ? BRICK_DEEP : BLACKSTONE);
                if (!open && a > 12.9 && z > -10) { if (a < 14) { I.set(c, COURT + 1 + S, BRICK_BLACK); } else if (a < 17) { I.set(c, COURT + 1 + S, SOUL_SAND); if (hash(c, 6, I.seed) < .8) I.set(c, COURT + 2 + S, SOUL_FIRE); } else { I.set(c, COURT + 1 + S, BRICK_BLACK); if (Math.floorMod((int) Math.floor(z), 4) == 1) I.block(c, COURT + 2 + S, "minecraft:sea_lantern", SEA_LANTERN); else I.set(c, COURT + 2 + S, BRICK_BLACK); } } } });
        for (int i = 0; i < 4; i++) { int z = CZ + 9 - i * 5; for (int x = -1; x < 1; x++) { int X = x; I.built(() -> I.set(I.cell(X + .5, z + .5), COURT - 2 + S, BLACKSTONE)); I.block(x + .5, COURT - 1, z + .5, "minecraft:soul_campfire[lit=true,signal_fire=false]", BRICK_NETHER); I.block(x + .5, COURT, z + .5, "minecraft:iron_trapdoor[half=top,open=false,facing=north]", IRON); } }
    }
    /** The screen at the head of the court stands free, held by two cross walls; between them a stair goes down to a small ashlar crypt under the floor. */
    private static void crypt(Kit I, int s) {
        int zs = CZ - 9; I.built(() -> { I.box(-7, COURT + 1, zs, 6, COURT + 9, zs + 1, BRICK_DEEP); I.box(-7, COURT + 9, zs, 6, COURT + 9, zs + 1, BRICK_BLACK); for (int x : new int[]{-7, 6}) for (int k = 0; k < 4; k++) I.box(x, COURT + 1, zs - 1 - k, x, COURT + 8 - k * 2, zs - 1 - k, BRICK_DEEP);
            // three carved flames in its face: basalt bodies standing one block out, a pale edge, light in the heart of each
            String[] f = {"......#.......", "......##......", ".....###...#..", ".#...#o##..##.", ".##.##o##.##..", ".#o##ooo###o#.", "##o##ooo##oo##", "#oo##ooo##oo##"};
            for (int q = 0; q < f.length; q++) for (int x = -7; x < 7; x++) { char m = f[q].charAt(x + 7); int y = COURT + 9 - q; int c = I.cell(x + .5, zs + 1.5), o = I.cell(x + .5, zs + 2.5); if (m == '#') { I.set(o, y + S, q == 0 || f[q - 1].charAt(x + 7) == '.' ? BONE : BASALT); } else if (m == 'o') { I.block(c, y + S, "minecraft:light_blue_stained_glass", GLASS_BLUE); I.block(I.cell(x + .5, zs + .5), y + S, "minecraft:sea_lantern", SEA_LANTERN); } }
            for (int x = -8; x < 8; x++) { I.set(I.cell(x + .5, zs + 2.5), COURT + 1 + S, BRICK_BLACK); if (x == -8 || x == 7) for (int y = 1; y < 11; y++) for (int z = 0; z < 3; z++) I.set(I.cell(x + .5, zs + z + .5), COURT + y + S, y == 10 || y == 1 ? BRICK_BLACK : BASALT); }
            // the room: vault on two rows of piers
            I.box(-13, CRYPT - 1, CZ - 8, 12, COURT - 3, CZ + 13, BRICK_DEEP); I.box(-11, CRYPT + 1, CZ - 6, 10, CRYPT + 7, CZ + 11, AIR); for (int c = 0; c < I.n2; c++) { double x = Math.abs(I.X[c]), z = I.Z[c]; if (x < 11 && z > CZ - 6 && z < CZ + 12) { if (x > 8.5) I.set(c, CRYPT + 7 + S, BRICK_DEEP); if (x > 9.6) I.set(c, CRYPT + 6 + S, BRICK_BLACK); I.set(c, CRYPT + S, x < 2 ? BRICK_BLACK : (Math.floorDiv((int) Math.floor(z), 2) & 1) == 0 ? BLACKSTONE : BRICK_DEEP); } }
            for (int z = CZ - 3; z < CZ + 11; z += 6) for (int q = -1; q < 2; q += 2) { double x = q * 5.5; I.box(x, CRYPT + 1, z, x, CRYPT + 7, z, BASALT); I.box(x, CRYPT + 7, z - 1, x, CRYPT + 7, z + 1, BRICK_BLACK); }
            // graves: long low blocks with a slab of bone
            for (int q = -1; q < 2; q += 2) for (int z = CZ - 1; z < CZ + 9; z += 6) { double x = q * 8.5; I.box(x - .5, CRYPT + 1, z, x + .5, CRYPT + 1, z + 3, BRICK_BLACK); I.box(x, CRYPT + 2, z + 1, x, CRYPT + 2, z + 2, BONE); }
            // the way down, behind the screen, along x and round the corner
            int a = -5, y0 = COURT; for (int k = 0; k <= COURT - CRYPT; k++) for (int w = 0; w < 3; w++) { int x = a + k, z = zs - 1 - w, y = y0 - k; int c = I.cell(x * s + (s < 0 ? -.5 : .5), z + .5); for (int q = 1; q < 5; q++) I.set(c, y + q + S, AIR); I.set(c, y - 1 + S, BLACKSTONE); I.set(c, y + S, BLACKSTONE); if (k > 3 && y + 5 <= COURT) I.set(c, y + 5 + S, BRICK_DEEP); }
            int e = a + COURT - CRYPT; for (int x = e; x < e + 3; x++) for (int z = zs - 3; z < CZ - 5; z++) { int c = I.cell(x * s + (s < 0 ? -.5 : .5), z + .5); I.set(c, CRYPT + S, BLACKSTONE); for (int q = 1; q < 5; q++) I.set(c, CRYPT + q + S, AIR); } });
        for (int k = 1; k <= COURT - CRYPT; k++) for (int w = 0; w < 3; w++) { int x = -5 + k; I.block(x * s + (s < 0 ? -.5 : .5), COURT - k + 1, CZ - 10 - w + .5, HellKit.BB + "_stairs[facing=" + (s > 0 ? "west" : "east") + ",half=bottom]", BRICK_BLACK); }
        for (int z = CZ - 4; z < CZ + 10; z += 6) for (int q = -1; q < 2; q += 2) for (int y = CRYPT + 3; y < CRYPT + 5; y++) { I.block(q > 0 ? 11.5 : -11.5, y, z + .5, "minecraft:cyan_stained_glass", GLASS_BLUE); I.block(q > 0 ? 12.5 : -12.5, y, z + .5, "minecraft:sea_lantern", SEA_LANTERN); } for (int q = -1; q < 2; q += 2) for (int z = CZ - 3; z < CZ + 11; z += 6) { I.block(q * 5.5, CRYPT + 5, z + .5, "minecraft:shroomlight", SHROOMLIGHT); I.block(q * 2.5, CRYPT, z + 3.5, "minecraft:shroomlight", SHROOMLIGHT); }
        for (int z = CZ; z < CZ + 11; z += 6) I.block(.5, CRYPT + 7, z + .5, "minecraft:soul_lantern[hanging=true]", LANTERN); I.chest(.5, CRYPT + 1, CZ + 10.5, "secret"); I.secret(.5, CRYPT + 1, CZ + 5); I.chest(s * 19.5, T[3], CZ + 17.5, "main"); I.label(0, CZ - 11, "Stair behind the screen", COURT + 1);
    }
}
