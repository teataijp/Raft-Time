package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** What the clusters and continents share. */
final class Big {
    private Big() {}
    /** h = n, keeping the array so lambdas can go on using it. */
    static void set(double[] h, double[] n) { System.arraycopy(n, 0, h, 0, h.length); }
    static double[] v(double... a) { return a; }
    static double[] unit(double x, double z) { double q = hypot(x, z); return new double[]{x / q, z / q}; }
    /** Height field at a point. */
    static double at(LargeKit I, double[] h, double[] p) { return h[I.lcell(p[0], p[1])]; }
    static double[] xz(LargeKit I, int c) { return new double[]{c % I.nx - I.nx / 2., c / I.nx - I.nz / 2.}; }
    /** Columns where the test holds, in reading order (np.argwhere). */
    static int[] where(LargeKit I, Volume.Test t) { int[] a = new int[I.n2]; int n = 0; for (int c = 0; c < I.n2; c++) if (t.at(I.X[c], I.Z[c], c)) a[n++] = c; return Arrays.copyOf(a, n); }
    /** Land without the crumbs of up to least columns. */
    static boolean[] land(LargeKit I, Volume.Test t, int least) {
        boolean[] m = I.mask(t); int[] cnt = {0}, l = label(m, I.nx, I.nz, false, cnt), n = new int[cnt[0] + 1]; for (int q : l) n[q]++; for (int c = 0; c < m.length; c++) m[c] = l[c] > 0 && n[l[c]] > least; return m;
    }
    /** 0..1: how much a shore faces the weather, which comes from direction wd. */
    static double[] expo(LargeKit I, double[] d, double wd, double a, double b, double k, long s) { double[] g = I.gau(d, 7), gx = I.gradX(g), gz = I.gradZ(g); double c = Math.cos(wd), n = Math.sin(wd); return I.field((x, z, i) -> sm(a, b, -(gx[i] * c + gz[i] * n) / (hypot(gx[i], gz[i]) + 1e-6) + k * fbm(x / 40, z / 40, s, 2))); }

    /** Noise test used for thinning woods. */
    static Volume.Cell patchy(long s, double size, double a, double b) { return (x, z, c) -> sm(a, b, fbm(x / size, z / size, s, 3)); }
    /** Lets a stream keep its valley but not plane off summits a long way from it. */
    static void stream(LargeKit I, LargeKit.River R, double[] h, double[] cut, double reach) { I.edit(h, (v, x, z, c) -> { double k = sm(reach * .55, reach, R.D[c]); return cut[c] * (1 - k) + Math.max(v, cut[c]) * k; }); }

    // ---------------------------------------------------------------- level ground
    /**
     * Chooses the centre of a level place of radius R: among grid points whose whole circle passes ok (0 = no), the one that is flattest already, with some chance.
     * taken holds x, z, R of the places chosen before; a new one keeps gap blocks from them. Null when there is no room.
     */
    static double[] plain(LargeKit I, double[] h, Volume.Test ok, double R, double gap, List<double[]> taken) {
        int step = Math.max(4, (int) (R / 6)); double[] best = null; double bs = 1e9; boolean[] m = I.mask(ok); double[] room = I.edt(m);
        for (int j = step; j < I.nz; j += step) for (int i = step; i < I.nx; i += step) {
            int c = j * I.nx + i; if (room[c] < R) continue; double x = I.X[c], z = I.Z[c]; boolean free = true; for (double[] t : taken) if (hypot(x - t[0], z - t[1]) < R + t[2] + gap) { free = false; break; } if (!free) continue;
            double lo = 1e9, hi = -1e9; for (int a = 0; a < 16; a++) { double q = R * (a % 2 == 0 ? .95 : .55), v = h[I.lcell(x + q * Math.cos(a * .3927), z + q * Math.sin(a * .3927))]; lo = Math.min(lo, v); hi = Math.max(hi, v); } double s = hi - lo + 14 * hash(i, j, I.seed + 77); if (s < bs) { bs = s; best = v(x, z, R); }
        }
        if (best != null) taken.add(best); return best;
    }
    /** Levels a place, easing into the land around it no steeper than about one in two. */
    static void level(LargeKit I, double[] h, double[] p, double lo, double hi, Volume.Test may) {
        double sum = 0; int n = 0; for (int a = -12; a < 13; a += 3) for (int b = -12; b < 13; b += 3) { sum += h[I.lcell(p[0] + a, p[1] + b)]; n++; } double lv = clip(sum / n, lo, hi), R = p[2]; long s = I.seed + (long) (p[0] * 7 + p[1]);
        I.edit(h, (v, x, z, c) -> { if (v <= 0 || !may.at(x, z, c)) return v; double q = hypot(x - p[0], z - p[1]); if (q > R * 2 + 60) return v; q += R * .16 * (fbm(x / R, z / R, s, 3) - .6) - R; double t = lv + .5 * fbm(x / 17, z / 17, s + 5, 2), e = Math.max(q, 0); return clip(v, t - e * .55 - e * e * .02, t + e * .55 + e * e * .02); });
    }
    /**
     * Declares level ground for the pack's structures, widest first: a circle counts as long as the ground stays within a few blocks of its middle and is free of water, walls and protected places.
     * Returns how many were found.
     */
    static int sites(LargeKit I, LargeKit.River R, int most, int least, List<double[]> wanted) {
        final int[] f = I.floor(); boolean[] bad = I.mask((x, z, c) -> f[c] < I.sea || R != null && R.W != null && R.W[c] > -99);
        for (double[] b : I.boxes) if (b[4] > 0) for (int c = 0; c < I.n2; c++) if (I.X[c] > b[0] - 2 && I.X[c] < b[3] + 2 && I.Z[c] > b[2] - 2 && I.Z[c] < b[5] + 2) bad[c] = true;
        for (Anchor a : I.anchors) if (a.kind().equals(Anchor.LANDING)) for (int c = 0; c < I.n2; c++) if (hypot(I.X[c] - a.x(), I.Z[c] - a.z()) < a.r()) bad[c] = true;
        boolean[] good = new boolean[I.n2]; for (int c = 0; c < I.n2; c++) good[c] = !bad[c]; double[] free = I.edt(good); List<int[]> all = new ArrayList<>();
        int step = I.nx > 450 ? 6 : 4; for (double[] w : wanted) all.add(room(I, f, free, I.lcell(w[0], w[1]))); for (int j = step; j < I.nz - step; j += step) for (int i = step; i < I.nx - step; i += step) { int c = j * I.nx + i; if (free[c] >= least && f[c] > I.sea) { int[] q = room(I, f, free, c); if (q[1] >= least) all.add(q); } }
        int k = wanted.size(); all.subList(k, all.size()).sort((a, b) -> b[1] != a[1] ? b[1] - a[1] : a[0] - b[0]); List<int[]> out = new ArrayList<>();
        for (int[] q : all) { if (out.size() >= most) break; if (q[1] < least) continue; boolean ok = true; for (int[] o : out) if (hypot(I.X[o[0]] - I.X[q[0]], I.Z[o[0]] - I.Z[q[0]]) < o[1] + q[1] + 4) { ok = false; break; } if (ok) out.add(q); }
        out.sort((a, b) -> b[1] - a[1]); for (int[] q : out) I.site(I.X[q[0]], I.Z[q[0]], q[1]); return out.size();
    }
    private static int[] room(LargeKit I, int[] f, double[] free, int c) {
        int got = 0; double x = I.X[c], z = I.Z[c]; for (int q = 4; q <= 72 && q <= free[c]; q += 4) { int off = 0; for (int a = 0; a < 24; a++) if (Math.abs(f[I.lcell(x + q * Math.cos(a * .2618), z + q * Math.sin(a * .2618))] - f[c]) > 2 + q * .05) off++; if (off > 1) break; got = q; } return new int[]{c, got};
    }

    // ---------------------------------------------------------------- roads and fairways
    /**
     * Makes a trail walkable for certain once the rock stands: one-block steps, three blocks of headroom, solid underfoot, planks over water. The height field promises a bench, but undercuts, lean and streams bite into it.
     * line = (x, z) points; ends keep the height of the ground there. Call after dress() and the water, before trees and buildings.
     */
    static void road(LargeKit I, double[][] line, double half, Mat top, Mat fill) { road(I, line, null, half, top, fill); }
    /** The same with the height of every point given, for stairs cut into a wall. */
    static void road(LargeKit I, double[][] line, double[] rise, double half, Mat top, Mat fill) {
        List<double[]> P = new ArrayList<>(); for (int i = 0; i + 1 < line.length; i++) { double[] a = line[i], b = line[i + 1]; double L = hypot(b[0] - a[0], b[1] - a[1]); int m = Math.max(1, (int) Math.ceil(L * 2)); for (int j = 0; j < m; j++) P.add(v(a[0] + (b[0] - a[0]) * j / m, a[1] + (b[1] - a[1]) * j / m)); } P.add(line[line.length - 1]);
        int n = P.size(); double[] y = new double[n]; for (int i = 0; i < n; i++) { int c = I.cell(P.get(i)[0], P.get(i)[1]); y[i] = Math.max(surface(I, c), 1); }
        final double y0 = y[0], y1 = y[n - 1]; y = gauss1(y, 3, true); y[0] = y0; y[n - 1] = y1; double[] s = new double[n], H = new double[n]; for (int i = 1; i < n; i++) s[i] = s[i - 1] + hypot(P.get(i)[0] - P.get(i - 1)[0], P.get(i)[1] - P.get(i - 1)[1]);
        final double L = s[n - 1], g = clip(Math.abs(y1 - y0) / Math.max(L - 2, 1) * 1.15, .72, .98); double[] lo = y.clone(), up = y.clone(); // as gentle as the length allows, never more than one block up per block forward
        for (int i = 1; i < n; i++) { double e = g * (s[i] - s[i - 1]); lo[i] = Math.min(lo[i], lo[i - 1] + e); up[i] = Math.max(up[i], up[i - 1] - e); } for (int i = n - 2; i >= 0; i--) { double e = g * (s[i + 1] - s[i]); lo[i] = Math.min(lo[i], lo[i + 1] + e); up[i] = Math.max(up[i], up[i + 1] - e); }
        for (int i = 0; i < n; i++) H[i] = clip(clip(.6 * lo[i] + .4 * up[i], y1 - g * (L - s[i]), y1 + g * (L - s[i])), y0 - g * s[i], y0 + g * s[i]);
        if (rise != null) for (int i = 0; i < n; i++) H[i] = along(s[i] / L, rise);
        // a column may carry the road twice, one level above the other, where it winds over itself
        Map<Integer, List<double[]>> near = new LinkedHashMap<>(); for (int i = 0; i < n; i++) { double[] p = P.get(i); double h = H[i]; for (int a = -3; a < 4; a++) for (int b = -3; b < 4; b++) { int c = I.cell(p[0] + a, p[1] + b); double d = hypot(I.X[c] - p[0], I.Z[c] - p[1]); if (d > half) continue; List<double[]> o = near.computeIfAbsent(c, q -> new ArrayList<>(2)); boolean add = true; for (int e = o.size() - 1; e >= 0; e--) if (Math.abs(o.get(e)[1] - h) < 6) { if (o.get(e)[0] <= d) add = false; else o.remove(e); } if (add) o.add(v(d, h)); } }
        if (I.keep == null) I.keep = new boolean[I.n2]; for (int pass = 0; pass < 2; pass++) for (var u : near.entrySet()) for (double[] o : u.getValue()) {
            int c = u.getKey(), t = (int) Math.rint(o[1]) + I.sea, w = surface(I, c) + I.sea; I.keep[c] = true; if (t >= I.ny - 4 || t < 3) continue; boolean taken = false; for (int q = t - 6; q < t + 5; q++) if (q > 0 && q != t - 1 && I.is(c, q, top) && I.tag[c * I.ny + q] == Volume.BUILT) taken = true; if (taken) continue; // an earlier road has the right of way
            if (pass == 1) { for (int q = t; q < t + 3; q++) { int k = what(I, c, q); if (k == 1 || k == 3 || k == 4) I.set(c, q, AIR); } if (what(I, c, t + 3) == 4) I.set(c, t + 3, AIR); continue; }
            if (w > 0 && what(I, c, w - 1) == 2 && t >= w) { I.built(() -> I.set(c, t - 1, PLANKS)); continue; } for (int q = 2; q < (u.getValue().size() == 1 ? 7 : 4) && t - q > 0; q++) if (what(I, c, t - q) != 1) I.set(c, t - q, fill); I.built(() -> I.set(c, t - 1, top));
        }
    }
    /** A trail that is long enough for its climb: steeper ground is avoided harder until every leg between two points can be walked. */
    static LargeKit.Trail climb(LargeKit I, double[] h, double[][] pts, double w, double k, int smooth, double grade, double[] avoid, double cut) {
        LargeKit.Trail t = null; for (int i = 0; i < 5; i++, k *= 1.6) {
            t = I.trail(h, pts, w, k, smooth, grade, avoid, cut); double[][] l = t.line(); boolean ok = true; int from = 0; double y = Math.max(at(I, h, pts[0]), 1.2);
            for (int p = 1; p < pts.length && ok; p++) { int to = from; double b = 1e9; for (int j = from; j < l.length; j++) { double d = hypot(l[j][0] - pts[p][0], l[j][1] - pts[p][1]); if (d < b) { b = d; to = j; } } double L = 0; for (int j = from; j < to; j++) L += hypot(l[j + 1][0] - l[j][0], l[j + 1][1] - l[j][1]); double u = at(I, h, pts[p]); if (Math.abs(u - y) > L * .86 + 1) ok = false; from = to; y = u; }
            if (ok) break;
        }
        return t;
    }
    private static int what(LargeKit I, int c, int y) { return Mat.kind(I.get(c, y)); }
    /** Where one would stand (or float) in a column, above the sea. */
    private static int surface(LargeKit I, int c) { int y = I.floor(c) + 1; while (y < I.ny - 1 && what(I, c, y) == 2) y++; return y - I.sea; }
    /** Points moved with the lean of the rock they lie on. */
    static double[][] leaned(LargeKit I, double[] h, double[] lx, double[] lz, double[][] line) { double[][] o = new double[line.length][]; for (int i = 0; i < o.length; i++) { int c = I.lcell(line[i][0], line[i][1]); double y = Math.max(h[c], 0); o[i] = v(line[i][0] + lx[c] * y, line[i][1] + lz[c] * y); } return o; }
    /** Reef, kelp and rubble stay four blocks below the surface wherever the sea floor is deeper, so rafts pass over them. */
    static void draft(LargeKit I) { for (int c = 0; c < I.n2; c++) if (I.f[c] < I.sea - 4) for (int y = I.sea - 4; y < I.sea; y++) if (I.get(c, y) != 0 && I.tag[c * I.ny + y] != Volume.BUILT && I.get(c, y) != WATER.id) I.set(c, y, WATER); }
    /** Stairs that wind down the wall of a round shaft from the rim to the floor. */
    static void helix(LargeKit I, double x, double z, double R, double top, double floor, double a0, int dir, Mat m) { double turn = Math.max((top - floor) / .7 / R, 1.2); int n = 90; double[][] l = new double[n][]; double[] y = new double[n]; for (int i = 0; i < n; i++) { double t = i / (n - 1.), a = a0 + dir * t * turn; l[i] = v(x + Math.cos(a) * R, z + Math.sin(a) * R); y[i] = top + (floor - top) * clip(t * 1.06, 0, 1); } road(I, l, y, 1.4, m, STONE); }
    /**
     * Sea cave under a cliff: follows the shore distance d outward from (x, z), then cuts a crooked passage in at the waterline to a dry-floored chamber.
     * Returns the middle of the chamber, or null when the sea is too far.
     */
    static double[] seaCave(LargeKit I, double[] h, double x, double z, double r) {
        double bx = 0, bz = 0; int bd = 999; for (int a = 0; a < 48; a++) { double c = Math.cos(a * .1309), s = Math.sin(a * .1309); for (int q = 4; q < bd; q++) if (h[I.lcell(x + c * q, z + s * q)] < -1.5 && h[I.lcell(x + c * (q + 6), z + s * (q + 6))] < -2) { bd = q; bx = c; bz = s; break; } } if (bd > 60) return null;
        double in = bd - 17 - r, cx = x + bx * in, cz = z + bz * in, mx = x + bx * (bd - 9), mz = z + bz * (bd - 9); I.ball(cx, 2.5, cz, r, null, Math.min(r * .8, 7)); I.tube(new double[][]{{x + bx * (bd + 5), 1, z + bz * (bd + 5)}, {mx - bz * 4, 1.2, mz + bx * 4}, {cx, 2, cz}}, v(4, 3.2, 4), null); return v(cx, cz);
    }
    /** Dry ground in a sea cave with its chest and lights. */
    static void hoard(LargeKit I, double x, double z, double r, Mat floor, Mat glow) { I.ball(x, 0, z, r * .6, floor, 1.7); I.litChest(x, 2, z, "secret"); I.secret(x, 2, z); Works.keep(I, x, 0, z, r, 8); for (int a = 0; a < 5; a++) { double px = x + Math.cos(a * 1.2566) * (r - 1.2), pz = z + Math.sin(a * 1.2566) * (r - 1.2); I.built(() -> I.put(px, 3, pz, glow)); } }
    /** Chest standing on the ground at a point. */
    static void side(LargeKit I, double x, double z, String tier) { I.chest(x, I.at(x, z), z, tier); }
    /** relief of the climate map from the height of plain land. */
    static double relief(double h) { return h < 3 ? -.5 * sm(3.2, 1.5, h) : h < 18 ? 0 : h < 34 ? .45 * sm(18, 34, h) : .45 + .55 * sm(34, 78, h); }
}
