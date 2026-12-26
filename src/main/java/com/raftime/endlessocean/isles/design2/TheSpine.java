package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.Ground.*;

/**
 * 074 The Spine: a serrated ridge that rises out of the surf at one end and climbs over two saddles to a sheltered fire on the summit. The trail keeps to the crest, past fins of tilted rock and
 * cairns whose paired slabs point the way; under the first saddle the sea runs right through the mountain.
 */
public final class TheSpine implements Blueprint {
    private static final String PLAN = "34.172635546372 27.2635 29.5463 24.73 23.46";
    private record P(String n, String rock, Mat fin, Mat band, Mat g, Mat g2, String[] trees, double temp, double humid, double snow, String light) {}
    private static final P[] PAL = {
        new P("slate", "slate", DEEPSLATE, BASALT, GRASS_COLD, MOSS, new String[]{"pine"}, -.2, .2, Double.NaN, "cold"),
        new P("heath", "grey", ANDESITE, TUFF, GRASS, GRASS_DRY, new String[]{"pine", "birch"}, 0, .1, Double.NaN, "day"),
        new P("frost", "chalk", CALCITE, ANDESITE, GRASS_COLD, GRASS, new String[]{"pine"}, -.5, .2, 52, "cold"),
        new P("ember", "red", TERRACOTTA, TERRACOTTA_BROWN, GRASS_DRY, GRASS, new String[]{"autumn", "pine"}, .1, -.2, Double.NaN, "sunset")};

    @Override public Volume build(long seed) {
        final int n = 418; LargeKit I = new LargeKit(n, 24 + 122, seed, 24); Rng r = I.r; P p = PAL[mod((int) seed, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid;
        final Sketch K = new Sketch(PLAN, 360, seed, .06, r.random() < .5, r.integers(4) * Math.PI / 2); double[] c0 = K.spot("46"); Rim R = new Rim(K.line("172635546372"), c0[0], c0[1]); R.field(I, 118); final double N = R.n; final double top = R.near(K.spot("63")[0], K.spot("63")[1]);
        // two saddles stay where they are; the number of peaks round them changes
        final double s1 = N * .34, s2 = Math.min(top - 46, N * .62), Y1 = r.uniform(23, 27), Y2 = r.uniform(43, 48), YT = r.uniform(76, 86); int peaks = 2 + r.integers(3); double phase = r.uniform(0, 6);
        final double[] Y = new double[R.n]; double[][] key = {{0, 1}, {N * .10, 7}, {(N * .10 + s1) / 2 + 6, Y1 + 9}, {s1 - 9, Y1}, {s1 + 9, Y1}, {(s1 + s2) / 2, Y2 + 7}, {s2 - 7, Y2}, {s2 + 7, Y2}, {top, YT}, {N - 1, YT - 38}}; double[] kx = new double[key.length], ky = new double[key.length]; for (int i = 0; i < key.length; i++) { kx[i] = key[i][0]; ky[i] = key[i][1]; } double[] y0 = new double[R.n]; for (int i = 0; i < R.n; i++) y0[i] = interp(i, kx, ky); System.arraycopy(gauss1(y0, 6, true), 0, Y, 0, R.n);
        double[] fins = I.field((x, z, c) -> { if (R.s[c] > 900) return 0; double u = R.u[c], s = R.s[c], calm = Math.min(sm(9, 24, Math.abs(u - s1)), sm(7, 20, Math.abs(u - s2))) * sm(N * .06, N * .16, u) * sm(6, 18, Math.abs(u - top)); double k = u / 13. + .055 * s + phase, saw = k - Math.floor(k), size = .35 + .65 * hash((long) Math.floor(k), 3, seed), big = .55 + .45 * Math.sin(u / N * Math.PI * 2 * peaks + phase), e = Math.exp(-Math.pow((s - 8.5) / 6.5, 2)) + .55 * Math.exp(-Math.pow((s + 9.5) / 5, 2)) * (hash((long) Math.floor(k), 4, seed) < .5 ? 1 : 0); return 21 * calm * size * big * e * Math.pow(saw, .7) * (saw > .93 ? .4 : 1); });
        double[] h = I.field((x, z, c) -> {
            double best = -99; if (R.s[c] < 900) { double u = R.u[c], s = R.s[c], yy = Y[(int) u], over = Math.abs(s) - 3.2, past = u < 1 ? hypot(x - R.x[0], z - R.z[0]) : u > N - 2 ? hypot(x - R.x[R.n - 1], z - R.z[R.n - 1]) : 0; double wob = 1 + .5 * fbm(x / 21, z / 21, seed + 1, 3), rib = 5.5 * ridge(u / 17, s / 60, seed + 2, 2) * sm(3, 24, Math.abs(s)), steep = (s > 0 ? 1.30 : .92) * wob; double q = Math.max(over, past - 2);
                best = q <= 0 ? yy : yy - steep * Math.min(q, 26) - .62 * wob * Math.max(0, q - 26) + rib; best += fins[c]; }
            for (int j = 0; j < 2; j++) { double[] o = j == 0 ? K.spot("46") : K.spot("29"); double e = 1 - (hypot(x - o[0], z - o[1]) + 9 * fbm(x / 22, z / 22, seed + 5 + j, 3)) / (j == 0 ? 52 : 25); if (e > 0) best = Math.max(best, 1.2 + (j == 0 ? 9 : 15) * Math.pow(e, .75)); } return best; });
        // the landing shelf on the lee side, a second bench on the other
        double[] sh = K.spot("46"), away = unit(sh[0] - R.at(R.near(sh[0], sh[1]), 0)[0], sh[1] - R.at(R.near(sh[0], sh[1]), 0)[1]); double[] b2 = R.at((s1 + s2) / 2 + 12, -away(R, sh) * 44); set(h, I.pad(h, sh[0], sh[1], 24, 6, 14)); if (at(I, h, b2) > 2) set(h, I.pad(h, b2[0], b2[1], 15, Math.max(6, at(I, h, b2) - 3), 9));
        double[] sea = I.edt((x, z, c) -> h[c] <= 0), sb = I.seabed(I.field((x, z, c) -> -sea[c]), 24, 9); I.edit(h, (q, x, z, c) -> q > 0 ? q : sb[c]); I.build(h, p.rock, new LargeKit.Rock().amp(3).dip(.55).notch(3));
        // fins are of harder rock, with a pale band along the bedding
        for (int c = 0; c < I.n2; c++) if (fins[c] > 1.5) { int f = I.floor(c); for (int y = f; y > f - (int) fins[c] - 4 && y > I.sea; y--) if (Mat.kind(I.get(c, y)) == 1) I.set(c, y, Math.floorMod((int) Math.floor((y + .8 * R.s[c] + .3 * R.u[c]) / 2.2), 6) == 0 ? p.band : p.fin); }
        // the passage under the first saddle
        double[] pc = R.at(s1, 0), pa = R.at(s1 + 8, 95), pb = R.at(s1 - 8, -95); I.tube(new double[][]{{pa[0], 0, pa[1]}, {R.at(s1 + 9, 38)[0], .5, R.at(s1 + 9, 38)[1]}, {pc[0], 1, pc[1]}, {R.at(s1 - 9, -38)[0], .5, R.at(s1 - 9, -38)[1]}, {pb[0], 0, pb[1]}}, v(8, 6, 6.8, 6, 8), null); I.ball(pc[0], 2, pc[1], 10.5, null, 9); double[] nook = R.at(s1 + 16, -3); I.tube(new double[][]{{pc[0], 3, pc[1]}, {nook[0], 4.5, nook[1]}}, v(4, 4.4), null);
        I.rebed(); I.tidy(); I.dress(I.two(p.g, p.g2, 15, .1, 0), new LargeKit.Dress().ledge(p.g).scree(true).snow(p.snow).cliff(1.45).beach(GRAVEL).shingle(GRAVEL).beach(3, 14)); I.flood();

        // village on the shelf, and the trail: up to the first saddle, then along the crest
        Settlement s = new Settlement(I, Setting.HIGHLAND, seed).turf(p.g); int qd = Joinery.face(away[0], away[1]); double qx = Joinery.DX[qd], qz = Joinery.DZ[qd]; double[] q0 = sh.clone(); while (I.at(q0[0], q0[1]) > 1 && I.inside(q0[0] + qx * 3, q0[1] + qz * 3)) { q0[0] += qx; q0[1] += qz; } q0[0] = Joinery.mid(q0[0] - qx * 2); q0[1] = Joinery.mid(q0[1] - qz * 2);
        double su = R.near(sh[0], sh[1]); double side = away(R, sh); List<double[]> climb = climb(I, R, Y, su, side, s1, sh, away); for (int i = 0; i < 30 && i < climb.size(); i += 5) s.reserve(climb.get(i)[0], climb.get(i)[2], 3.5);
        s.quay(q0[0], q0[1], (int) qx, (int) qz, 11); double[] st = climb.get(0); s.lane(s.route(q0[0] - qx, q0[1] - qz, sh[0], sh[1]), 3.2); s.lane(s.route(sh[0], sh[1], st[0] + away[0] * 4, st[2] + away[1] * 4), 3); for (int g = -1; g < 2; g += 2) { double[] e = v(sh[0] - away[1] * 24 * g, sh[1] + away[0] * 24 * g); if (I.at(e[0], e[1]) > 2) s.lane(s.route(sh[0], sh[1], e[0], e[1]), 3); } s.settle(4, 2, 1, 1, 1); s.finish("shelf village"); if (I.keep == null) I.keep = new boolean[I.n2]; for (int c = 0; c < I.n2; c++) if (!s.free(c)) I.keep[c] = true;
        way(I, overland(I, new double[][]{{st[0] + away[0] * 4, st[2] + away[1] * 4}, {st[0], st[2]}}, .6, Double.NaN, st[1]), 1.6, ROCK); way(I, climb, 1.6, ROCK); handrail(I, climb, 1.7, 6, "cobbled_deepslate_wall", null);
        List<double[]> crest = new ArrayList<>(); for (double u = s1; u < top - 3; u += .5) { double[] q = R.at(u, 0); double lv = Y[(int) u]; crest.add(v(q[0], lv, q[1])); } way(I, crest, 1.7, ROCK);
        // cairns at every rise, slabs end to end toward the summit
        int cn = 0; for (int i = 24; i < crest.size() - 30; i += 58) { double[] q = crest.get(i), a = crest.get(i - 2), b = crest.get(i + 2), u = unit(b[0] - a[0], b[2] - a[2]); double cx = Joinery.mid(q[0] - u[1] * 3.2), cz = Joinery.mid(q[2] + u[0] * 3.2); cairn(I, cx, I.at(cx, cz), cz, Joinery.face(u[0], u[1])); cn++; }
        double[] tp = R.at(top, 0); double tx = Joinery.mid(tp[0]), tz = Joinery.mid(tp[1]); double[] cr = crest.get(crest.size() - 1); int ty = (int) Math.rint(cr[1]); fire(I, tx, ty, tz, Joinery.face(R.nx[(int) top], R.nz[(int) top]));
        I.ball(nook[0], .4, nook[1], 4.5, GRAVEL, 2.4); double nx = Joinery.mid(nook[0]), nz = Joinery.mid(nook[1]); int ny = 6; while (ny > -2 && !Joinery.solid(I, nx, ny - 1, nz)) ny--; I.chest(nx, ny, nz, "secret"); I.secret(nx, ny, nz); ShatteredCrown.glow(I, r, pc[0], pc[1], 9); ShatteredCrown.glow(I, r, nook[0], nook[1], 5); I.protect(pc[0] - 14, -8, pc[1] - 14, pc[0] + 14, 13, pc[1] + 14); I.protect(nook[0] - 7, -3, nook[1] - 7, nook[0] + 7, 10, nook[1] + 7);
        double[] bay = crest.get(crest.size() / 2); double bx = Joinery.mid(bay[0] - R.nx[(int) ((s1 + top) / 2)] * 4.5), bz = Joinery.mid(bay[2] - R.nz[(int) ((s1 + top) / 2)] * 4.5); way(I, overland(I, new double[][]{{bay[0], bay[2]}, {bx, bz}}, .2, bay[1], bay[1]), 2.4, ROCK); I.chest(bx, (int) Math.rint(bay[1]), bz, "side");
        I.f = I.floor(); I.sl = I.slope(I.gau(Volume.real(I.f), 1.1)); I.woods(p.trees, .05, LargeKit.t().lo(3).hi(56).slope(1.15).where((x, z, c) -> Math.abs(R.s[c]) > 13 ? 1 : 0), 10, .3); I.woods("bush", .03, LargeKit.t().lo(3).gap(1).slope(1.6)); I.reef(.03, false); draft(I); Joinery.finish(I); Tidy.loose(I);
        double[] pr = v(q0[0] + qx * 13, q0[1] + qz * 13); I.raft(pr[0] + qx * 8 - qz * 8, pr[1] + qz * 8 + qx * 8);
        I.label(pr[0], pr[1], "Landing: shingle quay"); I.label(sh[0], sh[1], "Shelf village"); I.label(R.at(s1, 0)[0], R.at(s1, 0)[1], "First saddle", (int) Y1); I.label(R.at(s2, 0)[0], R.at(s2, 0)[1], "Second saddle", (int) Y2); I.label(tx, tz, "Payoff: summit fire", ty); I.label(nx, nz, "Secret: hollow in the passage", ny); I.label(pc[0], pc[1], "Flooded passage", 1); I.label(bx, bz, "Passing bay", (int) bay[1]);
        double yaw = Math.toDegrees(Math.atan2(away[1], away[0])) + 90; I.view(yaw, 24, p.light, .95); sites(I, 4, 12, List.of(b2)); I.mustSail("to the quay", pr[0], pr[1], 12); I.mustSail("into the passage", R.at(s1 - 8, -110)[0], R.at(s1 - 8, -110)[1], 20); I.mustWalk("quay to the first saddle", pr[0], pr[1], R.at(s1, 0)[0], Y1, R.at(s1, 0)[1], 5); I.mustWalk("along the crest to the fire", pr[0], pr[1], tx, ty, tz, 5); I.mustWalk("swim into the passage", pr[0], pr[1], nx, ny, nz, 4); I.mustWalk("passing bay", pr[0], pr[1], bx, bay[1], bz, 3); Tidy.origins(I);
        Volume.Need q = I.needs.get(I.needs.size() - 1); Tidy.trace(I, q.ax(), q.az(), climb); Tidy.trace(I, q.ax(), q.az(), crest); if (Boolean.getBoolean("faults")) System.out.println(s.houses.size() + " houses, " + cn + " cairns " + s.faults); return I;
    }
    private static double away(Rim R, double[] p) { int i = (int) R.near(p[0], p[1]); return (p[0] - R.x[i]) * R.nx[i] + (p[1] - R.z[i]) * R.nz[i] > 0 ? 1 : -1; }
    /** From the shelf slantwise up the flank to the first saddle, turning back on itself where the slope is too short. */
    private static List<double[]> climb(LargeKit I, Rim R, double[] Y, double su, double side, double s1, double[] sh, double[] away) {
        double o0 = hypot(sh[0] - R.at(su, 0)[0], sh[1] - R.at(su, 0)[1]) - 24, y1 = Y[(int) s1], rise = y1 - 7, run = Math.abs(su - s1), need = rise / .42; List<double[]> l = new ArrayList<>(); double dir = s1 > su ? 1 : -1; l.add(R.at(su, side * o0)); if (Math.hypot(run, o0) < need) { double far = (need - run) / 2; l.add(R.at(clip(su - dir * far, 6, R.n - 7), side * o0 * .66)); } l.add(R.at((su + s1) / 2, side * o0 * .40)); l.add(R.at(s1 - dir * 5, side * 7)); l.add(R.at(s1, 0));
        double[][] q = spline(l.toArray(double[][]::new), 8); double a = I.at(q[0][0], q[0][1]); double L = 0; for (int i = 1; i < q.length; i++) L += hypot(q[i][0] - q[i - 1][0], q[i][1] - q[i - 1][1]); return overland(I, q, .5, a, y1);
    }
    private static void cairn(LargeKit I, double x, int y, double z, int d) { for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { Joinery.set(I, x + a, y - 1, z + b, "cobbled_deepslate"); if (Math.abs(a) + Math.abs(b) < 2) Joinery.set(I, x + a, y, z + b, "cobbled_deepslate"); else Joinery.set(I, x + a, y, z + b, "cobbled_deepslate_slab[type=bottom]"); } Joinery.set(I, x, y + 1, z, "cobbled_deepslate"); Joinery.set(I, x, y + 2, z, "cobbled_deepslate"); Joinery.set(I, x, y + 3, z, "stone_slab[type=bottom]"); Joinery.set(I, x + Joinery.DX[d], y + 1, z + Joinery.DZ[d], "cobbled_deepslate"); Joinery.set(I, x + Joinery.DX[d], y + 2, z + Joinery.DZ[d], "stone_slab[type=bottom]"); Joinery.set(I, x - Joinery.DX[d], y + 1, z - Joinery.DZ[d], "lantern[hanging=false]"); }
    /** Fire on the summit behind a windbreak on three sides, benches inside it. d = side the weather comes from. */
    private static void fire(LargeKit I, double x, int y, double z, int d) {
        Joinery.Bench B = Joinery.Bench.facing(I, x, y, z, -Joinery.DX[d], -Joinery.DZ[d]); for (int a = -5; a <= 5; a++) for (int b = -5; b <= 5; b++) if (hypot(a, b) < 5.6) { for (int q = 0; q < 16; q++) B.air(a, q, b); B.put(a, -1, b, hash(a, b, 7) < .3 ? "tuff_bricks" : "polished_tuff"); for (int q = -2; q > -12 && !Joinery.solid(I, B.wx(a, b), y + q, B.wz(a, b)); q--) B.put(a, q, b, "tuff"); }
        for (int a = -3; a <= 3; a++) for (int q = 0; q < 4; q++) if (q < 3 || a % 2 == 0) B.put(a, q, 3, hash(a, q, 8) < .25 ? "chiseled_tuff_bricks" : "tuff_bricks"); for (int g = -1; g < 2; g += 2) for (int b = -1; b < 3; b++) for (int q = 0; q < (b < 0 ? 2 : 3); q++) B.put(3 * g, q, b, "tuff_bricks"); for (int g = -1; g < 2; g += 2) { B.put(3 * g, 3, 2, "tuff_brick_wall"); B.put(2 * g, 0, 1, "spruce_stairs[facing=" + (g > 0 ? "east" : "west") + ",half=bottom]"); B.put(2 * g, 0, 0, "spruce_stairs[facing=" + (g > 0 ? "east" : "west") + ",half=bottom]"); B.put(3 * g, 2, -1, "lantern[hanging=false]"); }
        for (int a = -1; a <= 1; a++) for (int b = 0; b <= 1; b++) B.put(a, 0, b, a == 0 && b == 0 ? "hay_block[axis=y]" : a == 0 ? "tuff_brick_slab[type=bottom]" : "polished_tuff_slab[type=bottom]"); B.put(0, 1, 0, "campfire[lit=true,signal_fire=true]"); B.put(0, 0, 2, "barrel[facing=up]"); I.chest(B.wx(2, 2), y, B.wz(2, 2), "main"); I.protect(x - 6, y - 3, z - 6, x + 6, y + 7, z + 6); I.clear(x, z, 8);
    }
}
