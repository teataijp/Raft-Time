package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.Ground.*;

/**
 * 087 The Violet Fault: a grey island torn along a cleft full of amethyst. One bank has slid along the other and taken half a watchtower and its piece of road with it, so two open halves of one
 * tower look at each other aslant across the violet. The way over is a wedge of fallen rock; the compass rose of the first floor tells which corner of the second half has lost its tiles.
 */
public final class TheVioletFault implements Blueprint {
    private static final String PLAN = "46.243252 37.546476 36.2637 26.73 x1.05455495"; private static final int L = 21, R = 10, FL = 7;
    private record P(String n, String rock, Mat g, Mat g2, Mat ledge, String wall, String wall2, String wood, double temp, double humid, String light) {}
    private static final P[] PAL = {
        new P("ashlar", "grey", ANDESITE, GRASS_COLD, TUFF, "stone_bricks", "polished_andesite", "pine", .1, .1, "day"),
        new P("pewter", "grey", TUFF, GRAVEL, ANDESITE, "tuff_bricks", "polished_tuff", "dead", .2, -.4, "storm"),
        new P("lichen", "slate", TUFF, MOSS, ANDESITE, "deepslate_bricks", "polished_deepslate", "birch", .2, .4, "day")};

    @Override public Volume build(long seed) {
        final int n = 452; LargeKit I = new LargeKit(n, 24 + 84, seed, 24); Rng r = I.r; P p = PAL[mod((int) seed, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; I.look(BASALT, "smooth_basalt");
        final Sketch K = new Sketch(PLAN, 392, seed, .05, r.random() < .5, r.integers(4) * Math.PI / 2); double[] f0 = K.spot("73"), f1 = K.spot("26"); final int hd = Joinery.face(f1[0] - f0[0], f1[1] - f0[1]); final double hx = Joinery.DX[hd], hz = Joinery.DZ[hd]; double[] rel0 = K.field(I); double mx = 0, mz = 0, mn = 0; for (int c = 0; c < I.n2; c++) if (rel0[c] > .3) { mx += I.X[c]; mz += I.Z[c]; mn++; }
        final double ox = Joinery.mid(.75 * mx / mn + .25 * f0[0]), oz = Joinery.mid(.75 * mz / mn + .25 * f0[1]), D = r.uniform(48, 64) * r.choice(-1, 1), bend = r.uniform(0, 6), s0 = r.uniform(-3, 3); final double[] ts = {-D / 2, D / 2}; // the two banks have moved by D
        double[] al = I.field((x, z, c) -> (x - ox) * hx + (z - oz) * hz), ac = I.field((x, z, c) -> -(x - ox) * hz + (z - oz) * hx - 17 * Math.sin(((x - ox) * hx + (z - oz) * hz) / 52 + bend) * sm(46, 110, Math.abs((x - ox) * hx + (z - oz) * hz)));
        double[] rav = I.field((x, z, c) -> { double far = sm(44, 90, Math.abs(al[c])); return Math.abs(ac[c]) - 11.5 * (1 + .30 * far * fbm(al[c] / 34, 2, seed + 1, 2) * 2) - (.8 + 4 * far) * fbm(al[c] / 13, Math.signum(ac[c]) * 3, seed + 2, 3); });
        final double lift = r.uniform(4, 11); double[] rel = I.field((x, z, c) -> { double t = ts[ac[c] < 0 ? 0 : 1]; return rel0[I.lcell(x - hx * t * .8, z - hz * t * .8)]; });
        double[] h = I.field((x, z, c) -> { int b = ac[c] < 0 ? 0 : 1; double e = rel[c] + .45 * fbm(x / 33, z / 33, seed + 3 + b, 3), q = e <= 0 ? -99 : Math.min(1 + 17 * Math.pow(e, .95) * (1 + .3 * fbm(x / 21, z / 21, seed + 5, 3)), L + (b == 0 ? lift : 1) * sm(26, 70, Math.abs(ac[c])) + 5 * fbm(x / 25, z / 25, seed + 6, 3)), w = Math.abs(ac[c]);
            double a = Math.min(Math.max(Math.abs(al[c]) - Math.abs(D) / 2 - 22, w - 30), Math.max(Math.abs(al[c] - ts[b]) - 21, w - 47)) + 4 * fbm(x / 14, z / 14, seed + 7, 2); if (a < 30) q = Math.max(q, L - Math.max(0, a) * 1.0); if (a < 0) q = L; return q; });
        Port port = Port.shelf(I, h, v(ox - (-hz) * -110 * 1, oz - hx * 110), ox, oz, 25, 5); double[] sea = I.edt((x, z, c) -> h[c] <= 0), sb = I.seabed(I.field((x, z, c) -> -sea[c]), 22, 10);
        I.edit(h, (q, x, z, c) -> { q = q > 0 ? q : sb[c]; if (rav[c] < 6 && q > 3) { double fl = 5 + 1.8 * fbm(x / 9, z / 9, seed + 8, 3); q = Math.min(q, fl + Math.max(0, rav[c]) * 8); } return q; }); port.dredge(I, h);
        I.build(h, p.rock, new LargeKit.Rock().amp(1.7).dip(.06).notch(1.2)); wedge(I, al, ac, rav, s0, seed); Tidy.stout(I); I.rebed(); I.tidy(); I.dress(I.two(p.g, p.g2, 15, .1, 0), new LargeKit.Dress().ledge(p.ledge).under(p.g).scree(true).cliff(1.4).beach(GRAVEL).shingle(GRAVEL)); I.flood(); seams(I, al, ac, rav, s0, seed);

        double[][] door = new double[2][], in = new double[2][]; for (int b = 0; b < 2; b++) tower(I, p, ox, oz, hx, hz, ts[b], b == 0 ? -1 : 1, b == 0 ? 4 : 2, seed + b); int pb = -(port.pad[0] - ox) * hz + (port.pad[1] - oz) * hx < 0 ? 0 : 1;
        // the road runs to the half on the harbour's bank, along the rim to the wedge, and on the far bank it goes on, displaced
        double[] exit = v(port.pad[0] - port.qx * 24, port.pad[1] - port.qz * 24); java.util.function.BiFunction<Double, Double, double[]> at = (s, w) -> v(ox + hx * s - hz * w, oz + hz * s + hx * w); final double T = 13; double[][] g = new double[2][], w1 = new double[2][]; for (int b = 0; b < 2; b++) { int e = b == 0 ? -1 : 1; g[b] = at.apply(ts[b], e * (T + R + 5)); w1[b] = at.apply(ts[b] + Math.signum(-ts[b]) * (R + 6), e * (T + R)); }
        port.build(I, Setting.CRYSTAL, seed, p.g, exit, 30, 5, 4, 1, 2, 1, "faultside"); List<double[]> road = Port.road(I, exit, g[pb], Double.NaN, L, 1.8, FLAGS, .5); Port.lamps(I, road, 46, 3.3, p.wall2, p.wall.replace("bricks", "brick") + "_wall");
        List<double[]> over = overland(I, new double[][]{g[pb], w1[pb], at.apply(s0, (pb == 0 ? -1 : 1) * 18.), at.apply(s0, 0.), at.apply(s0, (pb == 0 ? 1 : -1) * 18.), w1[1 - pb], g[1 - pb]}, .5, L, L); for (double[] q : over) q[1] = L; way(I, over, 1.5, FLAGS); for (int b = 0; b < 2; b++) way(I, overland(I, new double[][]{g[b], at.apply(ts[b], (b == 0 ? -1 : 1) * (T + 5))}, .3, L, L), 1.2, FLAGS);
        double[] end = at.apply(ts[1 - pb], (pb == 0 ? 1 : -1) * (T + R + 42)); if (I.at(end[0], end[1]) > 3) way(I, overland(I, new double[][]{g[1 - pb], at.apply(ts[1 - pb], (pb == 0 ? 1 : -1) * (T + R + 24)), end}, .5, L, Double.NaN), 1.8, FLAGS);
        double[] top = at.apply(ts[0] - 5, -(T + 3)), cel = at.apply(ts[1] + 1, T + 4), tb = at.apply(ts[1] + 4, T + 5); int ty = L + 3 * FL, cy = L - FL; double[] mc = at.apply(ts[0] - 1, -(T + 4)); Joinery.set(I, mc[0], ty - 1, mc[1], p.wall); I.chest(Joinery.mid(mc[0]), ty, Joinery.mid(mc[1]), "main"); Joinery.set(I, tb[0], cy - 1, tb[1], p.wall); I.chest(Joinery.mid(tb[0]), cy, Joinery.mid(tb[1]), "secret"); I.secret(tb[0], cy, tb[1]);

        I.f = I.floor(); I.sl = I.slope(I.gau(Volume.real(I.f), 1.1)); I.woods(p.wood, .0035, LargeKit.t().lo(4).slope(.9).where((x, z, c) -> rav[c] > 14 ? 1 : 0)); I.woods("bush", .006, LargeKit.t().lo(3).gap(1).slope(1.2).where((x, z, c) -> rav[c] > 7 ? 1 : 0)); draft(I); Joinery.finish(I); Tidy.loose(I);
        double[] pr = port.pr; I.label(pr[0], pr[1], "Landing: faultside quay"); I.label(ox, oz, "The violet fault", L); I.label(top[0], top[1], "Payoff: top floor of the watchtower", ty); I.label(cel[0], cel[1], "Secret: cellar of the other half", cy); double[] a = at.apply(ts[0], -T), b = at.apply(ts[1], T); I.label(a[0], a[1], "The tall half", L); I.label(b[0], b[1], "The low half", L);
        I.view(Math.toDegrees(Math.atan2(hz, hx)) + 25, 26, p.light, .95); sites(I, 4, 14, List.of()); I.mustSail("to the faultside quay", pr[0], pr[1], 12); I.mustWalk("up to the first half", pr[0], pr[1], g[pb][0], L, g[pb][1], 3); I.mustWalk("over the wedge", pr[0], pr[1], g[1 - pb][0], L, g[1 - pb][1], 3); I.mustWalk("to the top floor", pr[0], pr[1], top[0], ty, top[1], 3); I.mustWalk("down to the cellar", pr[0], pr[1], cel[0], cy, cel[1], 3); Tidy.origins(I); Volume.Need q = I.needs.get(I.needs.size() - 1); Tidy.trace(I, q.ax(), q.az(), road); Tidy.trace(I, q.ax(), q.az(), over);
        if (Boolean.getBoolean("faults")) System.out.println(port.s.houses.size() + " houses " + port.s.faults); return I;
    }
    static final Paving FLAGS = new Paving(new String[]{"polished_andesite", "stone_bricks", "andesite", "polished_andesite"}, new String[]{"polished_andesite_slab", "stone_brick_slab", "andesite_slab", "polished_andesite_slab"}, STONE);

    /** Debris that fell in from both banks and jammed: level with the rims, wider below, blocks standing up at its sides. */
    private static void wedge(LargeKit I, double[] al, double[] ac, double[] rav, double s0, long seed) {
        for (int c = 0; c < I.n2; c++) { double s = al[c] - s0 + .45 * ac[c] * .5; if (rav[c] > 3 || Math.abs(s) > 24) continue; double x = I.X[c], z = I.Z[c], side = Math.abs(s); for (int y = 1; y < L + 5; y++) { double half = 3.6 + (L - y) * .55 + 1.6 * fbm(x / 4, z / 4 + y / 6., seed + 30, 2), tooth = side > 2.4 ? 4.5 * fbm(Math.floor(x / 3), Math.floor(z / 3), seed + 31, 1) : 0; if (side < half && y < L + Math.max(tooth, side > 2.4 ? -3 : 0)) I.set(c, y + I.sea, STONE); } }
    }
    /** Two seams on each wall, amethyst between smooth basalt below and calcite above, thinning out to both ends; crystals, light wells and violet rubble on the floor. */
    private static void seams(LargeKit I, double[] al, double[] ac, double[] rav, double s0, long seed) {
        int[] D = {1, -1, I.nx, -I.nx}; List<int[]> face = new ArrayList<>(); for (int c = I.nx; c < I.n2 - I.nx; c++) { if (rav[c] > 9) continue; double x = I.X[c], z = I.Z[c], s = al[c], t = Math.sqrt(Math.max(0, 1 - Math.pow(Math.abs(s) / 150, 2))), sd = Math.signum(ac[c]); int f = I.floor(c) - I.sea + 1; if (f < 2) continue; boolean floor = rav[c] < .5 && f < 11;
            if (floor) { double v = fbm(x / 6, z / 6, seed + 40, 3) + .30 * t; Mat m = v > .20 ? AMETHYST : v > .04 ? CALCITE : BASALT; for (int q = 1; q < 3; q++) I.set(c, f - q + I.sea, m); continue; }
            for (int y = Math.max(2, f - 22); y < f; y++) { int k = c * I.ny + y + I.sea; if (Mat.kind(I.v[k]) != 1) continue; boolean open = false; for (int d : D) if (Mat.kind(I.v[k + d * I.ny]) != 1 && Mat.kind(I.v[k + d * I.ny]) != 3) open = true; if (!open && rav[c] > 4) continue; double wave = 2.6 * fbm(s / 30, sd * 5, seed + 41, 2) + .05 * s * sd, a = Math.abs(y - 9.5 - wave), b = Math.abs(y - 17 - wave * .7 - 1.2 * fbm(s / 11, sd * 9, seed + 42, 2)), T = 2.3 * t + .8 * fbm(x / 5, z / 5 + y / 5., seed + 43, 2), e = Math.min(a, b); double sg = a < b ? y - 9.5 - wave : y - 17 - wave * .7; Mat m = e < T ? AMETHYST : e < T + 2 ? sg < 0 ? BASALT : CALCITE : null; if (m == null || t < .1) continue; I.set(c, y + I.sea, m); if (open && m == AMETHYST) face.add(new int[]{c, y}); } }
        for (int[] q : face) if (hash(q[0], q[1], seed + 44) < .10) for (int d = 0; d < 4; d++) { int c = q[0] + (Joinery.DX[d] > .5 ? 1 : Joinery.DX[d] < -.5 ? -1 : 0) + I.nx * (Joinery.DZ[d] > .5 ? 1 : Joinery.DZ[d] < -.5 ? -1 : 0), k = c * I.ny + q[1] + I.sea; if (I.v[k] == 0 && q[1] > 0) { Joinery.set(I, I.X[c], q[1], I.Z[c], "amethyst_cluster[facing=" + Joinery.FACE[d] + "]"); break; } }
        Rng r = new Rng(seed + 45); List<double[]> put = new ArrayList<>(); for (int t = 0; t < 1200 && put.size() < 30; t++) { int c = r.integers(I.n2); if (rav[c] > -3 || Math.abs(al[c] - s0) < 21 || Math.abs(al[c]) > 140) continue; double x = I.X[c], z = I.Z[c]; int f = I.floor(c) - I.sea + 1; if (f < 3 || f > 10) continue; boolean ok = true; for (double[] o : put) if (hypot(o[0] - x, o[1] - z) < 8) ok = false; if (!ok) continue; put.add(v(x, z));
            if (put.size() % 3 == 0) { for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) { double d = hypot(a, b); if (d > 2.4) continue; for (int y = f; y < f + 4; y++) Spans.clear(I, x + a, y, z + b); boolean in = d < 1.5; Joinery.set(I, x + a, f - 1, z + b, in ? "purple_stained_glass" : "amethyst_block"); Joinery.set(I, x + a, f - 2, z + b, in ? "sea_lantern" : "smooth_basalt"); Joinery.set(I, x + a, f - 3, z + b, "smooth_basalt"); if (!in && hash(a, b, f + c) < .55) Joinery.set(I, x + a, f, z + b, "amethyst_cluster[facing=up]"); } continue; }
            for (int j = 0; j < 3; j++) { double H = j == 0 ? r.uniform(9, 23) : r.uniform(4, 9), an = r.uniform(0, 6.28), tilt = r.uniform(.05, .3), bx = x + (j == 0 ? 0 : 2 * Math.cos(an)), bz = z + (j == 0 ? 0 : 2 * Math.sin(an)), w = j == 0 ? 2.1 : 1.3; for (double y = -2; y < H; y++) { double cx = bx + Math.cos(an) * tilt * y, cz = bz + Math.sin(an) * tilt * y, rad = y < H * .7 ? w : w * (H - y) / (H * .3); for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) { double px = Math.floor(cx) + .5 + a, pz = Math.floor(cz) + .5 + b; if (Math.abs(px - cx) + Math.abs(pz - cz) <= rad + .5 && I.inside(px, pz)) I.set(I.cell(px, pz), f + (int) y + I.sea, AMETHYST); } } }
        }
    }
    /** Half a round tower whose open side stands on the rim: floors with half a compass rose, a stair along the wall from floor to floor, and in the low half one more flight, down. */
    private static void tower(LargeKit I, P p, double ox, double oz, double hx, double hz, double s, int e, int floors, long seed) {
        final double w0 = 13; int hi = L + floors * FL, low = e > 0 ? L - FL : L; boolean[] none = null;
        for (int a = -R - 1; a <= R + 1; a++) for (int b = -1; b <= R + 1; b++) {
            double x = Math.floor(ox + hx * s - hz * e * w0) + .5 + hx * a - hz * e * b, z = Math.floor(oz + hz * s + hx * e * w0) + .5 + hz * a + hx * e * b, q = hypot(a, b), ph = Math.toDegrees(Math.atan2(b, a)); if (q > R + .6 || b < -1) continue; boolean wall = q > R - 1.4 && b >= 0; double rag = 3.4 * fbm(ph / 26, floors, seed + 50, 2) - (b < 2 ? 2 : 0); int ht = (int) (hi - 2.5 + 2 * rag);
            if (b < 0) { if (e > 0) for (int y = low - 1; y < L; y++) if (q < R) Joinery.set(I, x, y, z, p.wall); continue; }
            for (int y = low - 1; y < hi + 6; y++) Spans.clear(I, x, y, z); for (int y = low - 2; y > low - 11 && (y > low - 4 || !Joinery.solid(I, x, y, z)); y--) Joinery.set(I, x, y, z, y == low - 2 ? "smooth_basalt" : p.wall);
            for (int y = low - 1; y < ht; y++) { int k = Math.floorMod(y - L, FL); boolean win = y > L && (k == 2 || k == 3) && (Math.abs(ph - 45) < 4 || Math.abs(ph - 135) < 4 || y > L + FL && Math.abs(ph - 90) < 4); if (wall) Joinery.set(I, x, y, z, win ? "iron_bars" : k == 6 ? p.wall2 : k == 0 && hash(a, b, y) < .5 ? "smooth_basalt" : p.wall); else if (b == 0 && y < L - 1 && e > 0) Joinery.set(I, x, y, z, p.wall); }
            for (int k = e > 0 ? -1 : 0; k < floors; k++) { int y = L + k * FL; if (wall) continue; boolean torn = k > 0 && b < 1 + 1.6 * hash(a, k, seed) && Math.abs(a) < R - 3; if (torn) continue; if (q > 5.7 && k > (e > 0 ? -1 : 0) && inHole(ph, k - 1)) continue; Joinery.set(I, x, y - 1, z, rose(a, b * e, q)); }
            if (q > 5.7 && q < R - 1.3) for (int k = e > 0 ? -1 : 0; k < floors - 1; k++) { double t = flight(ph, k); if (t < 0 || t > 1) continue; int h2 = (int) Math.rint(2 * (L + k * FL + FL * t)), y = Math.floorDiv(h2, 2); if (h2 == 2 * (L + k * FL)) continue; if ((h2 & 1) == 1) Joinery.set(I, x, y, z, "polished_andesite_slab[type=bottom]"); else Joinery.set(I, x, y - 1, z, "polished_andesite_slab[type=top]"); }
        }
        double bx = Math.floor(ox + hx * s - hz * e * w0) + .5, bz = Math.floor(oz + hz * s + hx * e * w0) + .5; for (int a = -1; a <= 1; a++) for (int b = R - 2; b <= R + 1; b++) for (int y = L; y < L + 3; y++) { double x = bx + hx * a - hz * e * b, z = bz + hz * a + hx * e * b; Spans.clear(I, x, y, z); if (y == L) Joinery.set(I, x, L - 1, z, "polished_andesite"); }
        for (int k = e > 0 ? -1 : 0; k < floors - 1; k++) { double x = bx - hz * e * 4, z = bz + hx * e * 4; Joinery.set(I, x, L + (k + 1) * FL - 2, z, "lantern[hanging=true]"); } int fx = Joinery.face(-hz * e, hx * e); double x = bx + hx * 7 - hz * e, z = bz + hz * 7 + hx * e; Joinery.set(I, x, L, z, "barrel[facing=up]");
        I.protect(bx - R - 3, low - 3, bz - R - 3, bx + R + 3, hi + 6, bz + R + 3); I.clear(bx, bz, R + 5);
    }
    /** Part of the way up at an angle of the stair from floor k to the next; flights take turns at the two ends of the wall. */
    private static double flight(double ph, int k) { return (k & 1) == 0 ? (ph - 14) / 98 : (166 - ph) / 98; }
    private static boolean inHole(double ph, int k) { double t = flight(ph, k); return t > .42 && t < 1.0; }
    /** One tile of an eight-pointed compass rose, two-toned as on a chart. */
    private static String rose(int a, int b, double q) {
        if (q < 1.2) return "chiseled_polished_blackstone"; if (q > 7.6) return "polished_andesite"; double best = -9; boolean dark = false; for (int k = 0; k < 8; k++) { double an = k * Math.PI / 4, len = k % 2 == 0 ? 8 : 5.4, u = a * Math.cos(an) + b * Math.sin(an), w = -a * Math.sin(an) + b * Math.cos(an), o = (len - u) * (k % 2 == 0 ? .34 : .40) - Math.abs(w); if (u > 0 && o > 0 && o + (k % 2 == 0 ? 3 : 0) > best) { best = o + (k % 2 == 0 ? 3 : 0); dark = w > 0; } } return best > 0 ? dark ? "polished_blackstone" : "polished_diorite" : q > 6.4 ? "blackstone" : "smooth_stone";
    }
}
