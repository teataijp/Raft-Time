package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Giant trees: fluted trunks one can walk inside, daughter trunks on stilts, limbs that let roots down, crowns of many clouds, and platforms carried by all of these. */
final class Banyan {
    private Banyan() {}
    private static double[] v(double... a) { return a; }
    static void put(LargeKit I, double x, double y, double z, Mat m) { if (!Joinery.inside(I, x, y, z)) return; int i = Joinery.index(I, x, y, z); I.v[i] = m.id; I.tag[i] = Volume.BUILT; I.blocks.remove(i); }

    /**
     * Fluted trunk between two levels. r0 at mid height, flare = how far the fins reach out at the foot, fins = how many. Leaves a round room of radius hollow between h0 and h1.
     * The ground may rise and fall round it: the foot goes down to firm soil.
     */
    static void trunk(LargeKit I, double x, double z, double y0, double y1, double r0, double flare, int fins, Mat bark, double hollow, double h0, double h1) {
        int e = (int) Math.ceil(r0 * 1.3 + flare) + 1; double ph = 6.28 * hash(I.seed, 31, 7); long sd = I.seed + 311;
        for (int a = -e; a <= e; a++) for (int b = -e; b <= e; b++) {
            double px = Math.floor(x) + .5 + a, pz = Math.floor(z) + .5 + b, d = hypot(px - x, pz - z), th = Math.atan2(pz - z, px - x); if (!I.inside(px, pz)) continue; int g = I.at(px, pz);
            for (int y = (int) Math.min(y0, g - 3); y < y1; y++) {
                double u = Math.max(0, y - y0), t = th + .010 * u, fin = Math.pow(.5 + .5 * Math.cos(fins * t + ph + .8 * fbm(u / 14, 1, sd, 2)), 2.2), R = r0 * (1.12 - .22 * sm(0, y1 - y0, u) + .16 * sm(.75, 1, u / (y1 - y0))) * (.94 + .12 * Math.cos(2 * fins * t + 1 + ph)) + flare * fin * Math.exp(-u / (flare * .55)) + .9 * fbm(px / 5, y / 9. + pz / 5, sd, 2);
                if (d < R) { int i = Joinery.index(I, px, y, pz); I.v[i] = d < hollow && y >= h0 && y < h1 ? AIR.id : bark.id; I.tag[i] = Volume.BUILT; I.blocks.remove(i); }
            } }
    }
    /** Arched stilt from a trunk at height y down into the ground, reach blocks out. */
    static void stilt(LargeKit I, double x, double y, double z, double an, double reach, double r, Mat bark) {
        double ex = x + Math.cos(an) * reach, ez = z + Math.sin(an) * reach; if (!I.inside(ex, ez)) return; int g = foot(I, ex, ez); double h = y - g; if (h < 2) { h = 2; }
        Limbs.wood(I, spline(new double[][]{{x, y, z}, {x + Math.cos(an) * reach * .5, y - h * .12, z + Math.sin(an) * reach * .5}, {x + Math.cos(an) * reach * .88, g + h * .42, z + Math.sin(an) * reach * .88}, {ex, g - 2.5, ez}}, 4), Limbs.taper(13, r, r * .8, 1), bark, true);
    }
    /** Ground below everything grown or built. */
    static int foot(LargeKit I, double x, double z) { int c = I.cell(x, z) * I.ny, y = I.ny - 1; while (y > 1) { int k = I.v[c + y]; if (I.tag[c + y] == Volume.AUTO && (Mat.kind(k) == 1 || Mat.kind(k) == 3)) return y + 1 - I.sea; y--; } return 1 - I.sea; }
    /** Upright root as thick as a leg, from a limb or a platform down into the soil, spreading a little where it lands. */
    static void leg(LargeKit I, double x, double z, double top, double r, Mat bark) {
        int g = foot(I, x, z); long sd = (long) (x * 13 + z * 7) + I.seed; int n = Math.max(3, (int) ((top - g) / 6)); double[][] p = new double[n + 1][]; double[] w = new double[n + 1]; for (int i = 0; i <= n; i++) { double t = i / (double) n, s = Math.sin(t * Math.PI) * 1.6; p[i] = v(x + s * fbm(t * 2, 1, sd, 2), top + (g - 3 - top) * t, z + s * fbm(t * 2, 5, sd, 2)); w[i] = r * (1 + .45 * Math.pow(t, 6) + .25 * Math.pow(1 - t, 4)); }
        Limbs.wood(I, p, w, bark, true); if (r > 1.1) for (int i = 0; i < 4; i++) stilt(I, x, g + 2 + r * 2, z, hash((long) x, i, sd) * 1.2 + i * 1.57, r * 2.4 + 1.5, Math.max(.6, r * .38), bark);
    }
    /** Thin roots let down from a limb; every third reaches the ground, the rest end in the air as strands. */
    static void strands(LargeKit I, Rng r, double[][] l, double from, double to, double every, Mat bark, double clear) {
        double L = 0; for (int i = 1; i < l.length; i++) L += hypot(l[i][0] - l[i - 1][0], l[i][2] - l[i - 1][2]); int n = (int) (L * (to - from) / every); for (int i = 0; i < n; i++) {
            double[] o = Limbs.on(l, from + (to - from) * (i + r.uniform(.2, .8)) / n); double x = Joinery.mid(o[0] + r.uniform(-1, 1)), z = Joinery.mid(o[2] + r.uniform(-1, 1)); if (!I.inside(x, z)) continue; int y = (int) o[1] + 1; while (y > o[1] - 5 && !Joinery.solid(I, x, y, z)) y--; if (!Joinery.solid(I, x, y, z)) continue; while (Joinery.solid(I, x, y - 1, z)) y--; int g = foot(I, x, z);
            if (i % 4 == 1 && y > g + 9) { int len = (int) r.uniform(3, Math.min(9, y - g - 5)); boolean room = true; for (int q = 1; q <= len + 1; q++) room &= Joinery.mat(I, x, y - q, z) == 0; if (room) { for (int q = 1; q <= len; q++) Joinery.set(I, x, y - q, z, "chain[axis=y]"); Joinery.set(I, x, y - len - 1, z, "lantern[hanging=true]"); continue; } }
            boolean land = g > -4 && r.random() < .30 && y - g > 6; int end = land ? g - 1 : (int) Math.max(Math.max(clear, g + 4), y - r.uniform(3, 11)); if (land) { boolean free = true; for (int q = y - 1; q >= g; q--) if (Joinery.mat(I, x, q, z) != 0 && Joinery.mat(I, x, q, z) != WATER.id) free = false; if (!free || g < 0) continue; for (int q = y - 1; q > end; q--) put(I, x, q, z, bark); put(I, x + 1, g, z, bark); put(I, x, g, z + 1, bark); if (y - g > 14) for (int q = y - 1; q > y - 5; q--) put(I, x + 1, q, z, bark); }
            else for (int q = y - 1; q >= end; q--) { if (Joinery.mat(I, x, q, z) != 0) break; if (q > y - 3 && i % 2 == 0) put(I, x, q, z, bark); else I.set(I.cell(x, z), q + I.sea, VINE); }
        } }

    /** A limb with side branches and clouds of leaves. low = nothing hangs or grows below this level. Returns its line. */
    static double[][] limb(LargeKit I, Rng r, double[] a, double an, double len, double rise, double r0, double cloud, Limbs.Kind k, double low, double[] parts) {
        double bend = r.uniform(-.35, .35); double[][] l = spline(new double[][]{a, {a[0] + Math.cos(an) * len * .33, a[1] + rise * .55, a[2] + Math.sin(an) * len * .33}, {a[0] + Math.cos(an + bend * .5) * len * .68, a[1] + rise * .85, a[2] + Math.sin(an + bend * .5) * len * .68}, {a[0] + Math.cos(an + bend) * len, a[1] + rise, a[2] + Math.sin(an + bend) * len}}, 5); Limbs.wood(I, l, Limbs.taper(l.length, r0, .6, 1), k.bark(), true);
        for (double f : parts) { double[] o = Limbs.on(l, f); int m = f == 1 ? 1 : 2; for (int g = 0; g < m; g++) { double an2 = an + bend * f + (f == 1 ? 0 : (g == 0 ? 1 : -1) * r.uniform(.6, 1.15)), q = f == 1 ? cloud * .3 : cloud * r.uniform(.8, 1.25), c = cloud * r.uniform(.85, 1.12); double[] tip = v(o[0] + Math.cos(an2) * q, Math.max(o[1] + r.uniform(1.5, 5), low + c * .4), o[2] + Math.sin(an2) * q); Limbs.wood(I, new double[][]{o, {(o[0] + tip[0]) / 2, (o[1] + tip[1]) / 2 + 1, (o[2] + tip[2]) / 2}, tip}, v(Math.max(.7, r0 * .4), .7, .5), k.bark(), true); Limbs.leaves(I, tip[0], tip[1] + 1, tip[2], c, c * .5, k.leaf(), .06); } }
        return l;
    }
    /** A daughter: trunk on arched stilts at (x, z), forking at level top into a flat crown of radius R. */
    static double[] daughter(LargeKit I, Rng r, double x, double z, double top, double R, double w, Limbs.Kind k) {
        int g = foot(I, x, z); double lx = r.uniform(-2.5, 2.5), lz = r.uniform(-2.5, 2.5), H = top - g; double[] fork = v(x + lx, top, z + lz); double[][] t = spline(new double[][]{{x, g - 3, z}, {x - lx * .4, g + H * .35, z - lz * .4}, {x + lx * .4, g + H * .7, z + lz * .4}, fork}, 4); Limbs.wood(I, t, Limbs.taper(t.length, w, w * .72, 1), k.bark(), true);
        int n = 5 + r.integers(3); double a0 = r.uniform(0, 6.28), up = Math.min(H * .4, 7 + w * 1.5); for (int i = 0; i < n; i++) stilt(I, x - lx * .3, g + up * r.uniform(.7, 1.2), z - lz * .3, a0 + i * TAU / n + r.uniform(-.25, .25), w * 1.6 + r.uniform(2, 5), Math.max(.7, w * .36), k.bark());
        n = 5 + r.integers(2); a0 = r.uniform(0, 6.28); for (int i = 0; i < n; i++) limb(I, r, fork, a0 + i * TAU / n + r.uniform(-.25, .25), R * r.uniform(.72, .95), r.uniform(3, 9), w * .55, R * r.uniform(.33, .42), k, -99, i % 2 == 0 ? new double[]{.55, 1} : new double[]{1}); Limbs.leaves(I, fork[0], top + 7, fork[2], R * .42, R * .24, k.leaf(), 0); return fork;
    }

    // ---------------------------------------------------------------- platforms and stairs in a tree
    /** Boards at level y (height of the feet) wherever in says so, with joists below and a kerb at the rim. Returns the cells. */
    static boolean[] deck(LargeKit I, Volume.Test in, int y, String board, String board2, String joist) {
        boolean[] m = I.mask(in); for (int c = 0; c < I.n2; c++) if (m[c]) { int i = c % I.nx, j = c / I.nx; if (i < 3 || j < 3 || i > I.nx - 4 || j > I.nz - 4) { m[c] = false; continue; } }
        for (int c = 0; c < I.n2; c++) if (m[c]) { int i = c % I.nx, j = c / I.nx; double x = I.X[c], z = I.Z[c]; if (Joinery.mat(I, x, y - 1, z) == LOG.id && Joinery.mat(I, x, y, z) == LOG.id) continue; boolean rim = !m[c + 1] || !m[c - 1] || !m[c + I.nx] || !m[c - I.nx]; Joinery.set(I, x, y - 1, z, rim ? joist + "[axis=" + (!m[c + 1] || !m[c - 1] ? "z" : "x") + "]" : hash(i / 5, j, 3) < .22 ? board2 : board); for (int q = 0; q < 4; q++) Spans.clear(I, x, y + q, z);
            if (!rim && !Joinery.solid(I, x, y - 2, z)) { if (i % 5 == 0) Joinery.set(I, x, y - 2, z, joist + "[axis=z]"); else if (j % 10 == 0) Joinery.set(I, x, y - 2, z, joist + "[axis=x]"); } }
        return m;
    }
    /** Railing round a deck, left open where open says so, with a lamp post every so many cells: post, collar of trapdoors, arm and lantern. */
    static void rail(LargeKit I, boolean[] m, int y, String wood, Volume.Test open) {
        int n = 0; int[] D = {1, I.nx, -1, -I.nx}; for (int c = I.nx + 1; c < I.n2 - I.nx - 1; c++) { if (!m[c] || m[c + 1] && m[c - 1] && m[c + I.nx] && m[c - I.nx]) continue; double x = I.X[c], z = I.Z[c]; if (open.at(x, z, c) || Joinery.kind(I, x, y, z) != 0 || Joinery.mat(I, x, y, z) != 0 || !Joinery.solid(I, x, y - 1, z)) continue; Joinery.set(I, x, y, z, wood + "_fence");
            if (Math.floorMod(c % I.nx * 3 + c / I.nx * 5, 41) < 2 && n++ % 2 == 0) { boolean room = true; for (int q = 1; q < 4; q++) if (Joinery.mat(I, x, y + q, z) != 0) room = false; if (!room) continue; Joinery.set(I, x, y, z, "stripped_" + wood + "_log[axis=y]"); for (int d = 0; d < 4; d++) if (Joinery.mat(I, x + Joinery.DX[d], y, z + Joinery.DZ[d]) == 0 && m[c + D[d]]) Joinery.set(I, x + Joinery.DX[d], y, z + Joinery.DZ[d], "spruce_trapdoor[facing=" + Joinery.FACE[d] + ",half=bottom,open=true]"); for (int q = 1; q < 3; q++) Joinery.set(I, x, y + q, z, wood + "_fence"); Joinery.set(I, x, y + 3, z, "lantern[hanging=false]"); } } }
    /** Winding stair inside a round room: from level top at angle a0 down to level bottom, half a block a step, round a newel. */
    static void coil(LargeKit I, double x, double z, double R, double top, double bottom, double a0, double turn, String wood, Mat newel) {
        double T = (top - bottom) / turn * TAU; int e = (int) Math.ceil(R) + 1; for (int a = -e; a <= e; a++) for (int b = -e; b <= e; b++) { double px = Math.floor(x) + .5 + a, pz = Math.floor(z) + .5 + b, d = hypot(px - x, pz - z); if (d > R + .8) continue; if (d < 1.2) { for (int y = (int) bottom - 1; y < top + 5; y++) put(I, px, y, pz, newel); continue; }
            double th = Math.atan2(pz - z, px - x) - a0; th = th - TAU * Math.floor(th / TAU); for (double t = th; t < T; t += TAU) { int h2 = (int) Math.rint(2 * (top - t / TAU * turn)), y = Math.floorDiv(h2, 2); if (Joinery.solid(I, px, y, pz)) continue; if ((h2 & 1) == 1) Joinery.set(I, px, y, pz, wood + "_slab[type=bottom]"); else Joinery.set(I, px, y - 1, pz, wood + "_slab[type=top]"); } }
    }
}
