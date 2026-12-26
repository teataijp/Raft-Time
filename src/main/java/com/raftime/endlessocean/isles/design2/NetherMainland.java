package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.*;

/**
 * 124 Nether Mainland. Five landscapes lie round a table mountain with a lake of lava in its crown. The lake spills down a chain of stone basins into an inlet. The harbour road passes two broad
 * shelves and a covered cut on the dry side and climbs to the lake; the way back follows the other bank of the river, down inside the rock and out through a hall behind the last fall.
 */
public final class NetherMainland implements Blueprint {
    private static final String PLAN = "45.2533446275 48.4353 34.3566 23.1727 24.7677 26.7284 x2.4856";
    /** Crown lake and the three basins below it: level of the lava, distance from the middle, radius. Then the hall behind the last fall. */
    private static final int[] L = {56, 38, 29, 20}, D = {0, 47, 66, 84}, B = {15, 8, 8, 9}; private static final int LIP = 97, HALL = 4, S = HellKit.SEA; private static final double Z0 = -34;
    private static final class Kit extends HellKit { Kit(long seed) { super(440, seed); } }
    /** A point by its bearing from the lake (0 = south) and distance. */
    private static double[] at(double a, double d) { return new double[]{Math.sin(a) * d, Z0 + Math.cos(a) * d}; }
    private static double[] at(double a, double d, double y) { double[] p = at(a, d); return new double[]{p[0], p[1], y}; }

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; I.plan(PLAN, 420, "36"); int s = r.random() < .5 ? -1 : 1; boolean swap = r.random() < .5; double be = s * r.uniform(.8, 1.15), kz = r.uniform(.92, 1.08); HellKit.Wood W1 = swap ? HellKit.BLUE : HellKit.RED, W2 = swap ? HellKit.RED : HellKit.BLUE; I.pal = (swap ? "warped" : "crimson") + " toward the harbour";
        double[] n1 = I.noise(44, seed + 21, 4), n2 = I.noise(17, seed + 22, 3); double[] fort = {-s * 78, 104}, bast = {-s * 128, 4}, free = {s * 62, -148};
        // the living zones: forest, waste saddle, forest on the dry side; soul sand and basalt delta below the falls
        double[][] zone = {{-s * 126, 62}, {s * 30, -150}, {s * 112, 92}, {s * 136, -40}, {-s * 104, -112}, {-s * 10, 150}}; int[] kind = {0, 1, 2, 3, 4, r.random() < .5 ? 4 : 0}; int[] bio = new int[I.n2];
        double[] dist = I.field((x, z, c) -> hypot(x * kz, z - Z0) + 6 * n2[c] * sm(24, 40, hypot(x, z - Z0))), brg = I.field((x, z, c) -> Math.atan2(x, z - Z0)); for (int c = 0; c < I.n2; c++) { double best = 1e9, x = I.X[c] + 34 * n1[c] + 12 * n2[c], z = I.Z[c] + 22 * n2[c] - 26 * n1[c]; for (int i = 0; i < zone.length; i++) { double d = hypot(x - zone[i][0], z - zone[i][1]); if (d < best) { best = d; bio[c] = kind[i]; } } if (bio[c] < 2 && dist[c] < 66 && adiff(brg[c], be) < .9) bio[c] = 2; }
        double[] h = I.field((x, z, c) -> {
            double q = I.coast[c], j = I.hex.rd()[c], m = Math.max(q * .7, 1 - hypot(x / 196, (z + 4) / 186) + .13 * n1[c]); if (m < 0) return -2 - 13 * sm(0, -.12, m); double v = 3 + 4 * sm(0, .15, m) + 2.4 * n2[c] + 2 * n1[c];
            switch (bio[c]) { case 0, 1 -> v += 4 * Math.floor(2.2 * sm(-.3, .6, fbm(x / 46, z / 46, seed + 31, 3)));
                case 2 -> { double p = fbm(I.hex.x()[c] / 25, I.hex.z()[c] / 25, seed + 32, 3); v = p < -.2 ? -3 : 3 + 15 * sm(-.02, .5, p) * (.45 + j) + 2 * j; }
                case 3 -> v = 4 + 5 * Math.floor(2.4 * sm(-.4, .6, n1[c])) + 1.6 * Math.sin((x + 9 * n2[c]) / 6) * sm(0, .2, m);
                default -> v += 24 * sm(.55, .95, ridge(x / 74 + 3, z / 74, seed + 33, 3)) * sm(0, .2, m); }
            // the table mountain in three steps
            double t = dist[c], w = 3 * j; double top = t < 27 ? L[0] + 1.4 + .8 * n2[c] : t < 36 ? L[0] + 1 - (t - 27) * 2 - w : t < 57 ? L[1] + 1 : t < 63 ? L[1] - (t - 57) * 2.4 - w : t < 92 ? L[3] + 2 + 1.5 * n2[c] : L[3] + 1 - (t - 92) * 2 - w; if (t < 104) v = Math.max(v, top); return Math.min(v, 4 + 190 * m); });
        // bulge that carries the last basin, and the inlet its fall drops into
        double[] bc = at(be, 82); I.edit(h, (v, x, z, c) -> { double u = (x - bc[0]) * Math.sin(be) + (z - bc[1]) * Math.cos(be), w = Math.abs((x - bc[0]) * Math.cos(be) - (z - bc[1]) * Math.sin(be)); if (u > -16 && u < LIP - 82 && w < 24 + 3 * n2[c]) v = L[3] + 1; else if (u >= LIP - 82 && w < 30) { double e = w - 8 - 10 * sm(20, 120, u) + 3 * n2[c]; if (e < 0) v = Math.min(v, -11); else if (e < 12) v = Math.min(v, 1.4 + e * .5); } else if (u >= LIP - 82 && u < 150 && w < 38) v = Math.min(v, 6 + (w - 30) * 1.4); return v; });
        I.edit(h, (v, x, z, c) -> { double u = (x - bc[0]) * Math.sin(be) + (z - bc[1]) * Math.cos(be), w = Math.abs((x - bc[0]) * Math.cos(be) - (z - bc[1]) * Math.sin(be)); return u > 40 && w < 14 + .12 * u + 5 * n2[c] ? Math.min(v, -11) : v; });
        // harbour: calm and open, with a low arm on each side
        I.edit(h, (v, x, z, c) -> { double f = Math.abs(x) + 7 * n2[c]; if (z > 168 && f < 66) return Math.min(v, -13 + 16 * sm(34, 66, f)); if (z > 146 && z <= 172 && Math.abs(x) < 16) return Math.max(Math.min(v, 6), 3); return v; });
        I.flat(h, fort[0], fort[1], 29, 7, 12); I.flat(h, bast[0], bast[1], 30, 9, 12); I.flat(h, free[0], free[1], 27, 8, 11);
        // the harbour road, always on the dry side; round the back of the mountain it meets the covered cut
        double[][] road = {{0, 164}, {0, 142}, {-s * 30, 118}, {-s * 46, 78}, {-s * 88, 62}, {-s * 92, 24}, {-s * 94, -14}, at(-s * 1.75, 100), at(-s * 2.15, 92), at(-s * 2.5, 86), at(-s * 2.85, 78), at(-s * 2.5, 72), at(-s * 2.05, 68), at(-s * 1.65, 65), at(-s * 1.4, 58), at(-s * 1.75, 52), at(-s * 2.3, 48), at(-s * 2.75, 44), at(-s * 2.5, 38), at(-s * 2, 34), at(-s * 1.55, 30), at(-s * 1.4, 22)};
        double[][] way = I.climb(h, road, 3, L[0] + 1, .52); I.road1(h, way, 5, 4); double[][] back = I.climb(h, new double[][]{at(be + s * .62, 80), at(be + s * .95, 82), at(be + s * 1.25, 74), at(be + s * .95, 66), at(be + s * .6, 62), at(be + s * .85, 55), at(be + s * 1.3, 49), at(be + s * 1.6, 42), at(be + s * 1.2, 37), at(be + s * .8, 32), at(be + s * .55, 23)}, L[3] + 1, L[0] + 1, .6); I.road1(h, back, 4, 4);
        double[][] spare = I.climb(h, new double[][]{at(be + s * .62, 80), at(be + s * .95, 88), at(be + s * 1.2, 102), {s * 104, -96}, {free[0] + s * 14, free[1] + 20}}, 8, 21, .5); // laid from the bench down to the free shelf
        { double[] y = {L[3] + 1, 19, 11, 9, 8}; double[][] p = {at(be + s * .62, 80, y[0]), at(be + s * .95, 90, y[1]), at(be + s * 1.2, 104, y[2]), {s * 104, -96, y[3]}, {free[0] + s * 14, free[1] + 20, y[4]}}; spare = spline(p, 9); I.road1(h, spare, 4.4, 5); }
        double[] cut = at(-s * 2.15, 92); int ci = 0; for (int i = 0; i < way.length; i++) if (hypot(way[i][0] - cut[0], way[i][1] - cut[1]) < hypot(way[ci][0] - cut[0], way[ci][1] - cut[1])) ci = i; double cy = way[ci][2]; double ca = -s * 2.15; I.edit(h, (v, x, z, c) -> { double u = x * Math.sin(ca) + (z - Z0) * Math.cos(ca), w = x * Math.cos(ca) - (z - Z0) * Math.sin(ca); double e = Math.max(0, Math.abs(w + 3 * n2[c]) - 10) * 2.4 + Math.max(0, Math.abs(u - 95) - 20) * 1.3; return Math.max(v, cy + 13 + 2 * I.hex.rd()[c] - e); }); // the spur the road goes through
        double[] fin = h; for (int c = 0; c < I.n2; c++) fin[c] = I.rim(h[c], I.X[c], I.Z[c]);
        I.ground(h, NETHERRACK); I.bands(NETHERRACK, 3, b(NETHERRACK, 7), b(BLACKSTONE, 2), b(NETHERRACK, 5), b(BASALT, 3), b(NETHERRACK, 3), b(TERRACOTTA_BROWN, 1)); I.paint((c, y, m) -> bio[c] == 2 && m != 0 ? I.hex.rd()[c] * 7 % 1 < .35 ? BLACKSTONE : BASALT : null); I.keep(); double[] sl = I.relief(I.land, 2);
        for (int c = 0; c < I.n2; c++) { int y = I.land[c] - S, k = bio[c]; if (y < 1) { if (y > -3 && n2[c] > .25) I.set(c, I.land[c], MAGMA); continue; } if (sl[c] > 4) continue; double q = n2[c]; Mat m = switch (k) { case 0, 1 -> q > .5 ? NETHERRACK : (k == 0 ? W1 : W2).top(); case 2 -> hash(c, 1, seed) < .06 ? MAGMA : null; case 3 -> q > .35 ? GRAVEL : SOUL_SAND; default -> q > .4 ? GRAVEL : q < -.5 ? SOUL_SAND : null; }; if (m != null) I.set(c, I.land[c], m); if (k == 3) I.set(c, I.land[c] - 1, SOUL_SAND); }
        I.clean(); I.sea(); river(I, be); I.trail(way, 4, BLACKSTONE, BLACKSTONE, 3); I.trail(back, 3.4, BLACKSTONE, BLACKSTONE, 3); I.trail(spare, 3.2, BLACKSTONE, BLACKSTONE, 2); covered(I, way, ci); double[] hall = hall(I, be, s);
        // what grows and stands on it
        List<double[][]> all = List.of(way, back, spare); Volume.Test clear = (x, z, c) -> hypot(x - fort[0], z - fort[1]) > 34 && hypot(x - bast[0], z - bast[1]) > 35 && hypot(x - free[0], z - free[1]) > 31 && all.stream().allMatch(p -> dist(x, z, p) > 6) && hypot(x, z - Z0) > 28 && !(adiff(Math.atan2(x, z - Z0), be) < .42 && hypot(x, z - Z0) < 150);
        for (int k = 0; k < 2; k++) { int n = 0; for (int i = 0; i < 90 && n < 6; i++) { double x = zone[k][0] + r.uniform(-62, 62), z = zone[k][1] + r.uniform(-50, 50); int c = I.cell(x, z); if (bio[c] != k || !clear.at(x, z, c) || I.at(x, z) < 4 || I.at(x, z) > 26 || sl[c] > 5) continue; double q = r.uniform(.75, 1.25); I.giant(k == 0 ? W1 : W2, x, z, 30 * q, 16 * q, r.uniform(-5, 5), r.uniform(-5, 5), 6, 14); n++; } }
        for (int k = 0; k < 2; k++) { int K = k; HellKit.Wood W = k == 0 ? W1 : W2; I.forest(W.name(), .014, Opt.o().where((x, z, c) -> bio[c] == K && clear.at(x, z, c) ? sm(-.3, .3, n2[c]) : 0).lo(4).hi(50).on(W.top()).size(.8, 1.4)); I.undergrowth(W, .25, (x, z, c) -> clear.at(x, z, c) && fbm(x / 7, z / 7, seed + 13, 2) > .3); }
        for (int i = 0; i < 40; i++) { double x = zone[2][0] + r.uniform(-60, 60), z = zone[2][1] + r.uniform(-60, 60); int c = I.cell(x, z), y = I.at(x, z); if (bio[c] != 2 || !clear.at(x, z, c) || y < 2) continue; double w = r.uniform(2.4, 4.6), H = r.uniform(9, 26); I.cyl(x, y - 6, y + H, z, w, i % 3 == 0 ? BLACKSTONE : BASALT, w * .62); }
        for (int i = 0, n = 0; i < 40 && n < 2; i++) { double x = zone[3][0] + r.uniform(-34, 34), z = zone[3][1] + r.uniform(-40, 40); if (bio[I.cell(x, z)] != 3 || !clear.at(x, z, 0) || I.at(x, z) < 4) continue; I.bones(x, z, r.uniform(0, TAU), r.uniform(.9, 1.4)); n++; } I.scatter(SOUL_FIRE, .003, Opt.o().where((x, z, c) -> bio[c] == 3 && clear.at(x, z, c) ? 1 : 0).lo(3).slope(1).on(SOUL_SAND));
        I.quay(164, 178, 18, BRICK_BLACK, BLACKSTONE); I.pave(-7, 152, 6, 163, 2, BLACKSTONE, BRICK_BLACK, BLACKSTONE, 7); for (int i = 10; i < way.length - 6; i += 11) if (Math.abs(i - ci) > 7) { double dx = way[i + 1][0] - way[i][0], dz = way[i + 1][1] - way[i][1], l = Math.max(.01, hypot(dx, dz)); I.post(way[i][0] - dz / l * 3.6, way[i][1] + dx / l * 3.6, BRICK_BLACK); }
        double[] tp = way[way.length - 1]; int ty = I.floor(I.cell(tp[0], tp[1])) - S + 1; I.chest(tp[0], ty, tp[1], "main"); double[] fc = {free[0] + s * 10, free[1] + 12}; I.chest(fc[0], I.floor(I.cell(fc[0], fc[1])) - S + 1, fc[1], "side");
        I.site(fort[0], fort[1], 28); I.site(bast[0], bast[1], 28); I.site(free[0], free[1], 24); double[][] cl = {swap ? BLUE : RED, swap ? RED : BLUE, DELTA, SOUL, WASTES}; for (int i = 0; i < zone.length; i++) I.mood(zone[i][0], zone[i][1], cl[kind[i]]);
        I.label(0, 174, "Harbour", 3); I.label(fort, "Harbour shelf"); I.label(bast, "Plain shelf"); I.label(free, "Free building shelf"); I.label(0, Z0, "Crown lake", L[0]); I.label(cut, "Covered cut", (int) cy + 2); I.label(at(be, LIP + 4), "Last fall", 14); I.label(hall, "Hall behind the fall", HALL + 2);
        double[] qy = {0, 173.5}; I.mustWalk("harbour to the harbour shelf", 0, qy[1], fort[0], fort[1], 8); I.mustWalk("to the plain shelf", 0, qy[1], bast[0], bast[1], 8); I.mustWalk("through the covered cut", 0, qy[1], way[ci][0], (int) cy + 1, way[ci][1], 3); I.mustWalk("to the crown lake", 0, qy[1], tp[0], ty, tp[1], 4); I.mustWalk("to the free shelf", 0, qy[1], free[0], free[1], 8); I.mustWalk("into the hall behind the fall", 0, qy[1], hall[0], HALL + 1, hall[1], 4); double[] in = at(be, 150); I.mustSail("up the inlet", in[0], in[1], 9); I.close(r.integers(0, 4)); return I;
    }

    /** Lake and basins with raised rims, a channel from each lip and a curtain at each drop; the profile only ever goes down. */
    private static void river(Kit I, double be) {
        double sx = Math.sin(be), sz = Math.cos(be); for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c] - Z0, u = x * sx + z * sz, w = Math.abs(x * sz - z * sx - 1.4 * Math.sin(u / 7)); if (u < -24 || u > LIP + 3 || w > 24) continue; int in = -1; double rim = 9; for (int i = 0; i < 4; i++) { double d = hypot(u - D[i], w) - B[i] - .8 * Math.sin(Math.atan2(x * sz - z * sx, u - D[i]) * 3 + i); if (d < 0) in = i; else rim = Math.min(rim, d); }
            // level of the channel: that of the last basin passed, until the drop halfway to the next
            int lv = -1; for (int i = 0; i < 4; i++) { int drop = i < 3 ? (D[i] + B[i] + D[i + 1] - B[i + 1]) / 2 : LIP; if (u >= D[i] && u < drop) lv = i; if (u >= drop && i < 3 && u < D[i + 1]) lv = i + 1; if (Math.abs(u - drop) < 1 && w < 2.8 && in < 0) lv = 10 + i; }
            int a, b; if (in >= 0) { a = L[in] - 3; b = L[in]; } else if (w < 2.8 && lv >= 10) { int i = lv - 10; b = L[i]; a = i < 3 ? L[i + 1] - 1 : 0; } else if (w < 2.8 && lv >= 0 && u > 0) { b = L[lv]; a = b - 1; } else { if (rim < 3 || w < 5 && lv >= 0 && u > 0) { int lvl = lv >= 10 ? L[lv - 10] : lv >= 0 ? L[lv] : L[0]; if (rim < 3) { double best = 1e9; for (int i = 0; i < 4; i++) { double d = hypot(u - D[i], w) - B[i]; if (d < best) { best = d; lvl = L[i]; } } } if (u > LIP - 1) continue; int top = lvl + 1; for (int y = top - 6; y <= top; y++) if (Mat.kind(I.get(c, y + S)) != 1) I.set(c, y + S, BLACKSTONE); if (I.floor(c) - S <= top + 1) I.set(c, I.floor(c), hash(c, 5, I.seed) < .3 ? MAGMA : BLACKSTONE); } continue; }
            for (int y = b + 1; y < b + 26 && y + S < I.ny; y++) I.set(c, y + S, AIR); for (int y = a; y <= b; y++) I.set(c, y + S, LAVA); if (a > 0) for (int y = a - 1; y > a - 5; y--) I.set(c, y + S, BLACKSTONE); }
        double[] f = at(be, LIP + 4); I.hook("falls", f[0], 0, f[1], 12);
    }
    /** The road's way through the spur: a barrel vault of black brick with ribs and lamps, open at both ends. */
    private static void covered(Kit I, double[][] way, int ci) {
        int a = Math.max(1, ci - 9), b = Math.min(way.length - 2, ci + 9); double[][] p = new double[b - a + 1][]; for (int i = a; i <= b; i++) p[i - a] = new double[]{way[i][0], way[i][2] + 3.2, way[i][1]}; double[][] seg = Arrays.copyOfRange(way, a, b + 1); I.built(() -> { I.tube(p, new double[]{4.7}, BRICK_BLACK, false); I.tube(p, new double[]{3.5}, null); I.trail(seg, 4.4, BRICK_BLACK, BLACKSTONE, 2); });
        for (int i = a + 2; i < b - 1; i += 4) { double dx = way[i + 1][0] - way[i][0], dz = way[i + 1][1] - way[i][1], l = Math.max(.01, hypot(dx, dz)); for (int q = -1; q < 2; q += 2) for (double e = 2.4; e < 6; e += .4) { double x = way[i][0] - dz / l * e * q, z = way[i][1] + dx / l * e * q; int c = I.cell(x, z), y = (int) Math.rint(way[i][2]) + 3 + S; if (Mat.kind(I.get(c, y)) == 1) { I.inset(c, y); break; } } }
    }
    /** A round hall under the last basin, five blocks of rock above it and five toward the fall. One door leads out toward the harbour; inside a stair winds up to the bench. */
    private static double[] hall(Kit I, double be, int s) {
        double[] m = at(be, 85), o = at(be - s * .36, 101), e = at(be - s * .5, 112); I.built(() -> { I.sdf((x, y, z) -> Math.max(hypot(x - m[0], z - m[1]) - 11, Math.max(HALL - 2 - y, y - 15)), BASALT, m[0] - 12, m[0] + 12, HALL - 2, 15, m[1] - 12, m[1] + 12); I.sdf((x, y, z) -> { double q = y - HALL; return Math.max(hypot(x - m[0], z - m[1]) - 7.4 + Math.max(0, q - 4) * 1.2, Math.max(.99 - q, q - 7)); }, null, m[0] - 8, m[0] + 8, HALL + 1, HALL + 7, m[1] - 8, m[1] + 8);
            for (int c = 0; c < I.n2; c++) { double q = hypot(I.X[c] - m[0], I.Z[c] - m[1]); if (q < 7.6) I.set(c, HALL + S, q < 1.6 ? MAGMA : Math.abs(q - 5) < .6 ? BRICK_BLACK : BLACKSTONE); }
            I.tube(new double[][]{{m[0], HALL + 3, m[1]}, {o[0], HALL + 3, o[1]}, {e[0], HALL + 3.4, e[1]}}, new double[]{2.5}, null); I.trail(new double[][]{{m[0], m[1], HALL}, {o[0], o[1], HALL}, {e[0], e[1], HALL}}, 3.6, BLACKSTONE, BLACKSTONE, 14);
            double[][] st = spline(new double[][]{at(be, 84, HALL), at(be + s * .12, 77, HALL + 1), at(be + s * .3, 74, HALL + 7), at(be + s * .48, 76, HALL + 13), at(be + s * .62, 80, L[3] + 1)}, 7), tb = new double[st.length][]; for (int i = 0; i < st.length; i++) tb[i] = new double[]{st[i][0], st[i][2] + 2.9, st[i][1]}; I.tube(tb, new double[]{2.3}, null); I.trail(st, 3.2, BLACKSTONE, BLACKSTONE, 3); });
        // four framed niches on the axes, wherever the wall behind is whole; the lamp stands behind glass, one block deep
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int q = 6; q < 10; q++) { double x = Math.floor(m[0]) + .5 + d[0] * q, z = Math.floor(m[1]) + .5 + d[1] * q; boolean whole = true; for (int t = -1; t < 2; t++) for (int y = 1; y < 6; y++) whole &= Mat.kind(I.get(I.cell(x + d[1] * t, z + d[0] * t), HALL + y + S)) == 1; if (whole) { I.niche(x, HALL + 3, z, -d[0], -d[1]); break; } }
        double[] ch = at(be, 90); I.chest(ch[0], HALL + 1, ch[1], "secret"); I.secret(m[0], HALL + 1, m[1]);
        // from the outer door on to the harbour road
        double[][] go = {{e[0], e[1], HALL}, {e[0] * .55, e[1] + (126 - e[1]) * .5, 5}, {0, 140, 5}}; int[] f = I.land; I.trail(level(I, spline(go, 9), f), 3.2, BLACKSTONE, BLACKSTONE, 3); return m;
    }
    /** Lays a level way across open ground: cuts what stands above it. */
    private static double[][] level(Kit I, double[][] p, int[] land) { Near n = new Near(); for (int c = 0; c < I.n2; c++) { Grid.seg(I.X[c], I.Z[c], p, n); if (n.d > 7) continue; double[] ys = new double[p.length]; for (int i = 0; i < ys.length; i++) ys[i] = p[i][2]; int y = (int) Math.rint(along(n.t, ys)), t = land[c] - S, cap = y + (int) Math.max(0, (n.d - 2.4) * 1.6); if (t > cap && n.t > .02) { for (int k = cap + 1; k <= t; k++) if (I.tag[c * I.ny + k + S] != Volume.BUILT) I.set(c, k + S, AIR); } else if (t < y && n.d < 3) for (int k = Math.max(t, -14); k < y; k++) I.set(c, k + S, BLACKSTONE); } return p; }
}
