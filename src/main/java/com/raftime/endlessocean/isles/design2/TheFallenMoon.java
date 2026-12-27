package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.Ground.*;

/**
 * 147 The Fallen Moon: a ball of pale stone as high as a hill lies half sunk in the crater it struck. It came in low from the sea: a furrow runs from the landing through the open side of the rim.
 * The blow split it from top to bottom, and the split is wide enough to walk through, past a cold white light where the heart was. A ledge winds round one half up to the crown. Under the heart
 * something stayed frozen. Huts of people who came to look at it stand empty by the shore.
 */
public final class TheFallenMoon implements Blueprint {
    private static final int F = 3; // feet on the floor of the crater
    private record P(String n, String rock, Mat g, Mat g2, Mat pale, Mat dust, Mat sea, String light, String[] trees, double temp, double humid, String sky) {}
    private static final P[] PAL = {
        new P("silver", "grey", GRASS, GRASS_COLD, CALCITE, BONE, ANDESITE, "pearlescent_froglight", new String[]{"birch", "pine"}, .3, .4, "day"),
        new P("harvest", "warm", GRASS_DRY, GRASS, END_STONE, SANDSTONE, TERRACOTTA_WHITE, "ochre_froglight", new String[]{"oak", "birch"}, .6, .3, "sunset"),
        new P("cold", "slate", GRASS_COLD, SNOW, CALCITE, SNOW, TUFF, "verdant_froglight", new String[]{"pine"}, -.1, .6, "storm")};

    /** The ball: middle, radius, and the direction of the split (from the middle toward the landing). */
    private record Ball(double x, double y, double z, double R, double bx, double bz, long seed) {
        double u(double px, double pz) { return (px - x) * bx + (pz - z) * bz; } double w(double px, double pz) { return -(px - x) * bz + (pz - z) * bx; }
        double[] at(double u, double w) { return v(x + bx * u - bz * w, z + bz * u + bx * w); }
        /** Half the width of the split at a place, and how far it swerves to the side. */
        double half(double u, double y) { return 2.9 + .055 * Math.max(0, y - F) + 1.1 * fbm(u / 9, y / 9, seed + 1, 2); }
        double bend(double u, double y) { return 7.5 * fbm(u / 26 + 3, y / 40, seed + 2, 2); }
        double skin(double px, double py, double pz) { return R - Math.sqrt((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z)); }
    }

    @Override public Volume build(long seed) {
        final int n = 420; LargeKit I = new LargeKit(n, 24 + 92, seed, 24); Rng r = I.r; P p = PAL[mod((int) seed, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; I.look(END_STONE, "smooth_sandstone");
        final int d = r.integers(4); final double qx = Joinery.DX[d], qz = Joinery.DZ[d]; final Ball M = new Ball(Joinery.mid(-qx * r.uniform(14, 26) - qz * r.uniform(-12, 12)), r.uniform(11, 17), Joinery.mid(-qz * r.uniform(14, 26) + qx * r.uniform(-12, 12)), r.uniform(37, 43), qx, qz, seed);
        double[] U = I.field((x, z, c) -> M.u(x, z)), W = I.field((x, z, c) -> M.w(x, z)), dd = I.field((x, z, c) -> hypot(U[c], W[c])); final double CR = M.R + r.uniform(27, 35), rh = r.uniform(12, 18);
        // small craters that the splinters made, all over the island
        double[][] pit = new double[11][]; for (int i = 0; i < pit.length; i++) { double a = r.uniform(.45, TAU - .45), q = r.uniform(CR + 22, 150); double[] e = M.at(Math.cos(a) * q, Math.sin(a) * q); pit[i] = v(e[0], e[1], r.uniform(5, 10)); }
        double[] h = I.field((x, z, c) -> { double u = U[c], w = W[c], q = dd[c], a = Math.atan2(w, u), coast = 128 + 20 * fbm(3 + 1.4 * Math.cos(a), 3 + 1.4 * Math.sin(a), seed + 3, 3) + 9 * fbm(x / 18, z / 18, seed + 4, 2) + 14 * Math.cos(a) - q, low = coast <= 0 ? -99 : Math.min(1 + coast * .5, 6.5 + 4 * fbm(x / 28, z / 28, seed + 5, 3));
            double cr = CR + 5 * fbm(2 + 1.8 * Math.cos(a), 5 + 1.8 * Math.sin(a), seed + 6, 2), o = q - cr, rim = (rh + 6 * fbm(3 + 2.4 * Math.cos(a), 8 + 2.4 * Math.sin(a), seed + 7, 3)) * (o < 0 ? sm(-19, 0, o) : 1 / (1 + Math.pow(o / 13, 2))), t = o < 0 ? F + rim : low + rim; if (coast < 6 && o > 0) t = Math.min(t, coast <= 0 ? -99 : 1 + coast);
            for (double[] k : pit) { double e = hypot(x - k[0], z - k[1]) / k[2]; if (e < 1.7 && low > 0) t += e < 1 ? -k[2] * .34 * (1 - e * e) + k[2] * .16 * e * e : k[2] * .16 * (1.7 - e) / .7; } if (o > 0 && low > 0) t = Math.max(t, 1);
            double side = Math.abs(w) - 11 - 3 * fbm(u / 16, Math.signum(w) * 3, seed + 8, 2) - Math.max(0, u - 60) * .06; if (u > 0 && coast > 0) { if (side < 0) t = Math.min(t, F + Math.max(0, -side < 3 ? 1 : 0)); else if (side < 14) t = Math.min(Math.max(t, F + 5 * sm(0, 6, side) * sm(16, 6, side)), F + side * 1.5); } return t; });
        Port port = Port.shelf(I, h, M.at(170, 0), M.x, M.z, 26, 4); double[] sea = I.edt((x, z, c) -> h[c] <= 0), sb = I.seabed(I.field((x, z, c) -> -sea[c]), 20, 10); I.edit(h, (q, x, z, c) -> q > 0 ? q : sb[c]); port.dredge(I, h);
        double[] calm = I.field((x, z, c) -> dd[c] < CR - 14 || U[c] > 0 && Math.abs(W[c]) < 12 ? 0 : 99); I.build(h, p.rock, new LargeKit.Rock().amp(1.8).dip(.05).notch(1.2).trails(calm)); Tidy.stout(I); I.rebed(); I.tidy(); I.dress(I.two(p.g, p.g2, 14, .1, 0), new LargeKit.Dress().under(DIRT).scree(true).cliff(1.4).beach(GRAVEL).shingle(GRAVEL)); I.flood();
        dust(I, p, M, U, W, dd, CR, seed); ball(I, p, M, seed); double[] shard = shard(I, p, M, CR, r, seed);

        // the empty camp at the landing, and the road up the furrow into the split
        Settlement s = new Settlement(I, Setting.HIGHLAND, seed).turf(p.g).wear(House.Wear.ABANDONED); double[] q0 = outer(I, null, port.pad, port.qx, port.qz); q0[0] = Joinery.mid(q0[0] - port.qx * 2); q0[1] = Joinery.mid(q0[1] - port.qz * 2); s.quay(q0[0], q0[1], (int) port.qx, (int) port.qz, 9); double[] exit = v(port.pad[0] - port.qx * 20, port.pad[1] - port.qz * 20); s.lane(new double[][]{{q0[0] - port.qx, q0[1] - port.qz}, {port.pad[0], port.pad[1]}, {exit[0], exit[1]}}, 3.2); s.reserve(exit[0], exit[1], 6); for (int e = -1; e < 2; e += 2) { double[] q = v(port.pad[0] - port.qz * 25 * e, port.pad[1] + port.qx * 25 * e); if (I.at(q[0], q[1]) > 1) s.lane(s.route(port.pad[0], port.pad[1], q[0], q[1]), 3); } s.settle(3, 2, 0, 1, 0); s.finish("watchers' camp"); Port.hold(I, s);
        double[] gate = M.at(M.R + 7, 0), g1 = M.at(CR + 8, 0); List<double[]> road = overland(I, new double[][]{exit, g1, gate}, .5, Double.NaN, F); way(I, road, 1.8, TRACK); List<double[]> split = new ArrayList<>(); for (double u = M.R + 7; u > -M.R - 7; u -= .45) { double[] e = M.at(u, M.bend(u, F) * sm(M.R + 7, M.R - 6, Math.abs(u))); split.add(v(e[0], F, e[1])); } way(I, split, 1.5, TRACK);
        double[] heart = heart(I, p, M, seed), ice = frozen(I, p, M, seed); List<double[]> up = ledge(I, p, M, split); double[] top = summit(I, p, M, up, seed);

        I.f = I.floor(); I.sl = I.slope(I.gau(Volume.real(I.f), 1.1)); Volume.Cell off = (x, z, c) -> dd[c] > CR + 3 && !(U[c] > 0 && Math.abs(W[c]) < 16) ? 1 : 0; I.woods(p.trees, .016, LargeKit.t().lo(3).slope(1.0).where(off), 9, .3); I.woods("bush", .012, LargeKit.t().lo(2).gap(1).slope(1.3).where(off)); mend(I, road, "polished_andesite"); mend(I, split, "polished_andesite"); mend(I, up, "polished_andesite"); draft(I); Joinery.finish(I); Tidy.loose(I); if (Doorway.open(I, "tuff_bricks") > 0) Tidy.loose(I);
        double[] pr = v(q0[0] + port.qx * 11, q0[1] + port.qz * 11), out = split.get(split.size() - 1); I.raft(pr[0] + port.qx * 8 - port.qz * 8, pr[1] + port.qz * 8 + port.qx * 8); I.label(pr[0], pr[1], "Landing: watchers' quay"); I.label(gate[0], gate[1], "The split", F); I.label(heart[0], heart[2], "The heart", (int) heart[1]); I.label(top[0], top[2], "Payoff: the crown of the moon", (int) top[1]); I.label(ice[0], ice[2], "Secret: what stayed frozen", (int) ice[1]); I.label(shard[0], shard[2], "The splinter", (int) shard[1]);
        I.view(Math.toDegrees(Math.atan2(qz, qx)) + 16, 20, p.sky, .95); sites(I, 3, 12, List.of()); I.mustSail("to the watchers' quay", pr[0], pr[1], 12); I.mustWalk("up the furrow to the split", pr[0], pr[1], gate[0], F, gate[1], 3); I.mustWalk("to the heart", pr[0], pr[1], heart[0], heart[1], heart[2], 3); I.mustWalk("out on the far side", pr[0], pr[1], out[0], F, out[2], 3); I.mustWalk("up to the crown", pr[0], pr[1], top[0], top[1], top[2], 3); I.mustWalk("to what stayed frozen", pr[0], pr[1], ice[0], ice[1], ice[2], 2); I.mustWalk("to the splinter", pr[0], pr[1], shard[0], shard[1], shard[2], 3); Tidy.origins(I); Volume.Need q = I.needs.get(I.needs.size() - 1); for (List<double[]> l : List.of(road, split, up)) Tidy.trace(I, q.ax(), q.az(), l);
        if (Boolean.getBoolean("faults")) System.out.println(s.houses.size() + " huts " + s.faults); return I;
    }
    static final Paving TRACK = new Paving(new String[]{"polished_andesite", "andesite", "polished_andesite", "smooth_stone"}, new String[]{"polished_andesite_slab", "andesite_slab", "polished_andesite_slab", "smooth_stone_slab"}, STONE);

    /** Pale ground in the crater, and rays of it thrown out over the grass. */
    private static void dust(LargeKit I, P p, Ball M, double[] U, double[] W, double[] dd, double CR, long seed) {
        for (int c = 0; c < I.n2; c++) { int f = I.floor(c); if (f < I.sea) continue; double x = I.X[c], z = I.Z[c], a = Math.atan2(W[c], U[c]), o = dd[c] - CR, k = hash(c, 1, seed + 20), ray = Math.max(0, fbm(5 + 3.1 * Math.cos(a), 5 + 3.1 * Math.sin(a), seed + 21, 2) * 2.6 - .3); double n = fbm(x / 9, z / 9, seed + 22, 3); if (o > 0 && ray * Math.exp(-o / 30) < .16 + .5 * k - .2 * n) continue; if (o > 0 && I.get(c, f) != p.g.id && I.get(c, f) != p.g2.id) continue; Mat m = o < -8 + 9 * n ? n > .22 ? p.sea : n < -.18 ? GRAVEL : p.dust == SNOW ? p.pale : p.dust : n > -.02 ? p.pale : GRAVEL; for (int y = 0; y < (o < 0 ? 3 : 1); y++) if (Mat.kind(I.get(c, f - y)) == 1) I.set(c, f - y, m); if (o < -2) { if (I.keep == null) I.keep = new boolean[I.n2]; I.keep[c] = true; } }
    }
    /** The two halves: seas of darker stone, craters with raised rims, a dark crust along the split. */
    private static void ball(LargeKit I, P p, Ball M, long seed) {
        Rng q = new Rng(seed + 30); double[][] dent = new double[26][]; for (int i = 0; i < dent.length; i++) { double a = q.uniform(0, TAU), y = q.uniform(-.1, .98), s = Math.sqrt(1 - y * y); dent[i] = v(Math.cos(a) * s, y, Math.sin(a) * s, i < 4 ? q.uniform(8, 12) : q.uniform(3, 7)); }
        int R = (int) M.R + 3; for (int c = 0; c < I.n2; c++) { double x = I.X[c] - M.x, z = I.Z[c] - M.z; if (hypot(x, z) > R) continue; double u = M.u(I.X[c], I.Z[c]), w = M.w(I.X[c], I.Z[c]); for (int y = -12; y < M.y + R; y++) {
            double Y = y + .5 - M.y, L = Math.sqrt(x * x + Y * Y + z * z), nx = x / L, ny = Y / L, nz = z / L, k = M.R + 1.2 * fbm(nx * 4 + 9, nz * 4 + ny * 5, seed + 31, 3); int i = c * I.ny + y + I.sea; if (L > R || L < 1) { if (L >= 1) continue; } boolean ring = false; if (L > M.R - 8) for (double[] e : dent) { double t = Math.sqrt(Math.max(0, 2 - 2 * (nx * e[0] + ny * e[1] + nz * e[2]))) * M.R / e[3]; if (t < 1) k -= e[3] * .30 * (1 - t * t); else if (t < 1.35) { k += e[3] * .10 * (1.35 - t) / .35; ring = true; } } if (L > k) continue;
            double cut = Math.abs(w - M.bend(u, y)) - M.half(u, y); if (cut < 0 && y >= F) { if (I.blocks.get(i) == null) { I.v[i] = 0; I.tag[i] = Volume.BUILT; } continue; } double deep = k - L, mare = fbm(nx * 2.3 + 4, nz * 2.3 + ny * 2.9 + 4, seed + 32, 3); Mat m = cut < 2.3 && deep > 1.5 ? vein(u, y, seed) ? DEEPSLATE : Math.abs(fbm(u / 13, y / 60., seed + 36, 2)) < .09 ? p.pale : p.sea : ring ? p.pale == CALCITE ? BONE : p.pale : mare > .12 ? mare > .30 ? TUFF : p.sea : p.pale; I.v[i] = m.id; I.tag[i] = Volume.AUTO; I.blocks.remove(i); } if (I.keep == null) I.keep = new boolean[I.n2]; I.keep[c] = true; }
    }
    /** Dark threads in the walls of the split; they run down it, wander a little and here and there join. */
    private static boolean vein(double u, int y, long seed) { double a = u + 3.4 * fbm(y / 13., 7, seed + 33, 2) + 1.2 * fbm(u / 5, y / 6., seed + 34, 2), b = u + .35 * y + 4 * fbm(y / 17., 19, seed + 35, 2); return Math.abs(a - 9 * Math.rint(a / 9)) < .55 || Math.abs(b - 23 * Math.rint(b / 23)) < .5; }
    /** A round hollow in the middle of the split; what gives the light hangs over the way, held by ribs that reach over from both halves. */
    private static double[] heart(LargeKit I, P p, Ball M, long seed) {
        double[] m = M.at(0, M.bend(0, F)); double cx = Joinery.mid(m[0]), cz = Joinery.mid(m[1]), cy = F + 10; for (int a = -13; a <= 13; a++) for (int b = -13; b <= 13; b++) for (int y = F; y < F + 22; y++) { double e = hypot(a, b) / 11.5, q = (y - F - 7) / 13.; if (e * e + q * q + .12 * fbm(a / 4., b / 4. + y / 4., seed + 40, 2) < 1) Spans.clear(I, cx + a, y, cz + b); }
        for (int a = -12; a <= 12; a++) for (int b = -12; b <= 12; b++) { double e = hypot(a, b); if (e < 11.4) Joinery.set(I, cx + a, F - 1, cz + b, e < 4.6 ? "polished_andesite" : hash(a, b, seed + 41) < .25 ? "tuff" : "smooth_stone"); for (int y = -4; y <= 4; y++) { double t = Math.sqrt(a * a + b * b + y * y); if (t < 3.7) Joinery.set(I, cx + a, cy + y, cz + b, p.light); } }
        for (int e = -1; e < 2; e += 2) for (int j = 0; j < 2; j++) { double an = Math.atan2(M.bz, M.bx) + e * (1.1 + j * .9); for (double t = 2.8; t < 16; t += .3) for (int k = 0; k < 2; k++) for (int m2 = 0; m2 < 2; m2++) { double x = cx + Math.cos(an) * t - Math.sin(an) * m2, z = cz + Math.sin(an) * t + Math.cos(an) * m2, y = cy + (j == 0 ? .10 : .40) * t; if (!Joinery.solid(I, x, y + k, z)) Joinery.set(I, x, y + k, z, "calcite"); } }
        I.protect(cx - 13, F - 2, cz - 13, cx + 13, F + 18, cz + 13); double[] o = M.at(7, M.bend(0, F)); return v(o[0], F, o[1]);
    }
    /** From the heart a low passage slants down on the side away from the ledge to a pocket of blue ice below the floor of the crater. */
    private static double[] frozen(LargeKit I, P p, Ball M, long seed) {
        double b0 = M.bend(0, F); double[] o = M.at(0, b0); double cx = Joinery.mid(o[0]), cz = Joinery.mid(o[1]), wx = M.bz, wz = -M.bx; final int Y = -5; double mx = cx + wx * 24, mz = cz + wz * 24; for (int a = -8; a <= 8; a++) for (int b = -8; b <= 8; b++) for (int y = -9; y < 3; y++) { double e = Math.sqrt(a * a + b * b + Math.pow((y - Y - 1.5) * 1.35, 2)) + .8 * fbm(a / 3., b / 3. + y / 3., seed + 50, 2); double x = mx + a, z = mz + b; if (e < 5.6 && y >= Y) { Spans.clear(I, x, y, z); int i = Joinery.index(I, x, y, z); I.v[i] = 0; I.tag[i] = Volume.BUILT; } else if (e < 7.8) Joinery.set(I, x, y, z, e < 6.4 ? hash(a * 17 + b, y, seed) < .06 ? "sea_lantern" : "blue_ice" : "packed_ice"); }
        for (int i = 9; i <= 21; i++) for (int k = -1; k <= 1; k++) { double x = cx + wx * i + M.bx * k, z = cz + wz * i + M.bz * k; int y = F - Math.max(0, Math.min(8, i - 10)); boolean wall = k != 0; for (int q = y - 1; q < y + 4; q++) { if (!wall && q >= y && q < y + 3 || wall && i < 11 && q >= y && q < y + 2) { Spans.clear(I, x, q, z); int j = Joinery.index(I, x, q, z); if (q < 0) { I.v[j] = 0; I.tag[j] = Volume.BUILT; I.blocks.remove(j); } } else if (!Joinery.solid(I, x, q, z)) Joinery.set(I, x, q, z, i > 16 ? "packed_ice" : "tuff"); } if (!wall) Joinery.set(I, x, y - 1, z, i > 16 ? "packed_ice" : "tuff"); }
        double ex = Joinery.mid(mx + wx * 3.4), ez = Joinery.mid(mz + wz * 3.4); Joinery.set(I, ex, Y - 1, ez, "blue_ice"); for (int q = Y; q < Y + 2; q++) Spans.clear(I, ex, q, ez); I.chest(ex, Y, ez, "secret"); I.secret(ex, Y, ez); I.protect(mx - 9, Y - 4, mz - 9, mx + 9, 4, mz + 9); return v(mx, Y, mz);
    }
    /** A groove round one half, from the mouth of the split at the far side up over its shoulder to the crown. */
    private static List<double[]> ledge(LargeKit I, P p, Ball M, List<double[]> split) {
        List<double[]> l = new ArrayList<>(); double a = .30, y = F, rise = M.y + M.R - 9; double[] s0 = M.at((M.R + 5) * Math.cos(.02), 0); double r0 = Math.sqrt(Math.max(1, M.R * M.R - Math.pow(F - M.y, 2))); for (double t = 0; t < 1; t += .04) { double q = r0 + 5 - 4.6 * t, an = .02 + .28 * t; double[] e = M.at(q * Math.cos(an), q * Math.sin(an)); l.add(v(e[0], F, e[1])); }
        while (y < rise && a < 9) { double q = Math.sqrt(Math.max(1, M.R * M.R - Math.pow(y + 1.5 - M.y, 2))) - .9; double[] e = M.at(q * Math.cos(a), q * Math.sin(a)); l.add(v(e[0], y, e[1])); a += .45 / q; y += .45 * (rise - F) / Math.max(rise - F + 1, 2.45 * r0 * .98); if (a > Math.PI - .55 && y < rise) { y += 0; if (a > Math.PI - .42) break; } }
        double[] z = l.get(l.size() - 1); double u = M.u(z[0], z[2]), w = M.w(z[0], z[2]); double gy = z[1]; int m = 0; double tu = -2, tw = M.bend(-2, M.y + M.R) + M.half(0, M.y + M.R) + 7.5; double len = hypot(tu - u, tw - w); for (double t = 0; t < 1; t += .45 / len) { double uu = u + (tu - u) * t, ww = w + (tw - w) * t, q = hypot(uu, ww), sy = M.y + Math.sqrt(Math.max(0, M.R * M.R - q * q)); gy = Math.min(gy + .24, Math.max(gy, sy)); double[] e = M.at(uu, ww); l.add(v(e[0], gy, e[1])); }
        way(I, l, 1.6, TRACK); handrail(I, l, 1.7, 7, "polished_tuff_wall", null); return l;
    }
    /** On the higher half, level ground two steps from the edge of the split: a mast, an armillary of copper, the chest. */
    private static double[] summit(LargeKit I, P p, Ball M, List<double[]> up, long seed) {
        double[] e = up.get(up.size() - 1); int y = (int) Math.rint(e[1]); double cx = Joinery.mid(e[0]), cz = Joinery.mid(e[2]); for (int a = -5; a <= 5; a++) for (int b = -5; b <= 5; b++) { double q = hypot(a, b); if (q > 5.4 || Math.abs(M.w(cx + a, cz + b) - M.bend(M.u(cx + a, cz + b), y)) < M.half(0, y) + 1) continue; for (int k = 0; k < 7; k++) Spans.clear(I, cx + a, y + k, cz + b); for (int k = 1; k < 9; k++) { if (k == 1) Joinery.set(I, cx + a, y - k, cz + b, q < 4.5 ? "polished_andesite" : "polished_tuff"); else if (!Joinery.solid(I, cx + a, y - k, cz + b)) I.put(cx + a, y - k, cz + b, p.pale); } }
        Joinery.Bench B = Joinery.Bench.facing(I, cx, y, cz, M.bx, M.bz); B.put(0, 0, 2, "polished_tuff"); B.put(0, 1, 2, "waxed_cut_copper"); B.put(0, 2, 2, "lightning_rod[facing=up]"); for (int g = -1; g < 2; g += 2) { B.put(g, 1, 2, "lightning_rod[facing=" + (g > 0 ? "east" : "west") + "]"); B.put(g * 3, 0, 1, "polished_tuff_wall"); B.put(g * 3, 1, 1, "lantern[hanging=false]"); } I.chest(B.wx(0, 3), y, B.wz(0, 3), "main"); I.protect(cx - 6, y - 3, cz - 6, cx + 6, y + 7, cz + 6); return v(cx, y, cz);
    }
    /** A piece that broke off and rolled up against the rim, hollowed by somebody into a shelter with a stove. */
    private static double[] shard(LargeKit I, P p, Ball M, double CR, Rng r, long seed) {
        double a = -r.uniform(1.0, 1.9), q = CR - 14; double[] m = M.at(Math.cos(a) * q, Math.sin(a) * q); double cx = Joinery.mid(m[0]), cz = Joinery.mid(m[1]); int y = F; double dx = M.x - cx, dz = M.z - cz; for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++) for (int k = -6; k < 12; k++) { double t = Math.sqrt(x * x + z * z + (k - 2) * (k - 2)) + 1.3 * fbm(x / 4., z / 4. + k / 4., seed + 60, 2), flat = (x * dz - z * dx) / hypot(dx, dz) * .4 + k; if (t < 9.4 && flat < 8.5 && (k < 0 || t > 5.4 || k > 4)) I.put(cx + x, y + k, cz + z, t > 8 && hash(x * 31 + z, k, seed) < .3 ? p.sea : p.pale); }
        Joinery.Bench B = Joinery.Bench.facing(I, cx, y, cz, dx, dz); for (int e = -4; e <= 4; e++) for (int b = -4; b <= 4; b++) if (hypot(e, b) < 4.7) { for (int k = 0; k < 4; k++) if (hypot(e, b) + k * .5 < 5.2) B.air(e, k, b); B.put(e, -1, b, "spruce_planks"); } for (int b = -12; b < -2; b++) for (int e = -1; e < 2; e++) { for (int k = 0; k < 3; k++) B.air(e, k, b); if (b > -10) { B.put(e, -1, b, "tuff"); B.foot(e, b, "tuff", 4); } }
        B.put(-3, 0, 2, "furnace[facing=south]"); B.put(-2, 0, 3, "crafting_table"); B.put(3, 0, 1, "red_bed[facing=south,part=head]"); B.put(3, 0, 0, "red_bed[facing=south,part=foot]"); B.put(2, 0, 3, "bookshelf"); B.put(1, 0, 3, "lectern[facing=south]"); B.put(2, 1, 3, "lantern[hanging=false]"); I.chest(B.wx(-1, 3), y, B.wz(-1, 3), "side"); I.protect(cx - 11, y - 3, cz - 11, cx + 11, y + 10, cz + 11); I.clear(cx, cz, 12); return v(cx, y, cz);
    }
}
