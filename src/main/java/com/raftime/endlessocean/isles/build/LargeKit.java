package com.raftime.endlessocean.isles.build;

import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** large_tools.py: drainage and erosion, graded trails, rivers, bedded cliffs, dressing, trees with room, small built things. */
public class LargeKit extends Volume {
    public LargeKit(int n, int ny, long seed, int sea) { super(n, ny, seed, sea); }
    public LargeKit(int nx, int nz, int ny, long seed, int sea, Mat fluid, Mat bed) { super(nx, nz, ny, seed, sea, fluid, bed); }

    /** Bed by bed: material, thickness. */
    public static final Map<String, Object[]> ROCK = Map.of(
        "grey", new Object[]{STONE, 5, ANDESITE, 2, STONE, 3, TUFF, 2, STONE, 6, ANDESITE, 4}, "slate", new Object[]{DEEPSLATE, 4, TUFF, 2, DEEPSLATE, 3, BASALT, 2, ANDESITE, 2, DEEPSLATE, 5},
        "chalk", new Object[]{CALCITE, 5, BONE, 2, CALCITE, 4, ANDESITE, 1, CALCITE, 6, TERRACOTTA_WHITE, 2}, "warm", new Object[]{SANDSTONE, 4, TERRACOTTA_WHITE, 3, SANDSTONE, 3, TERRACOTTA, 2, SANDSTONE, 6, TERRACOTTA_ORANGE, 2},
        "umber", new Object[]{DRIPSTONE, 5, TUFF, 2, DRIPSTONE, 3, TERRACOTTA_BROWN, 1, DRIPSTONE, 5, ANDESITE, 2}, "red", new Object[]{TERRACOTTA, 5, TERRACOTTA_ORANGE, 3, RED_SAND, 2, TERRACOTTA, 4, TERRACOTTA_WHITE, 1, TERRACOTTA_BROWN, 2},
        "basalt", new Object[]{BASALT, 6, BLACKSTONE, 2, BASALT, 4, DEEPSLATE, 3, BASALT, 5, TUFF, 2});

    /** 256 layers of rock, how easily each is cut back, and the tilt of the layers per column (I._bed). */
    public Mat[] band; public float[] soft; public double[] bed;
    /** Ground height and slope as dress() left them, places kept free of trees, and where trees stand (I._f, _sl, _keep, _occ). */
    public int[] f; public double[] sl; public boolean[] keep, occ;

    public double[] gau(double[] a, double s) { // single precision between the passes, like scipy on float32
        double[] k = kernel(s), t = new double[n2], o = new double[n2]; int R = k.length / 2;
        double[] w = new double[nx]; // whole rows at a time: far kinder to the cache than walking down columns
        for (int z = 0; z < nz; z++) { Arrays.fill(w, 0); for (int i = -R; i <= R; i++) { int p = clip(z + i, 0, nz - 1) * nx; double e = k[i + R]; for (int x = 0; x < nx; x++) w[x] += e * (float) a[p + x]; } for (int x = 0; x < nx; x++) t[z * nx + x] = (float) w[x]; }
        for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++) { double q = 0; for (int i = -R; i <= R; i++) q += k[i + R] * t[z * nx + clip(x + i, 0, nx - 1)]; o[z * nx + x] = (float) q; }
        return o;
    }
    private void bands(String kind, Rng q) {
        Object[] L = ROCK.get(kind); List<Mat> b = new ArrayList<>(); List<Double> s = new ArrayList<>(); int i = 0;
        while (b.size() < 256) { int e = i % (L.length / 2), t = Math.max(1, (int) Math.rint((Integer) L[2 * e + 1] * q.uniform(.6, 1.7))); double u = i % 3 != 0 ? q.uniform(0, .35) : q.uniform(.6, 1.25); for (int j = 0; j < t; j++) { b.add((Mat) L[2 * e]); s.add(u); } i++; }
        band = b.subList(0, 256).toArray(Mat[]::new); double[] a = new double[256]; for (int j = 0; j < 256; j++) a[j] = s.get(j); soft = Terrain.f(uniform1(a, 2));
    }

    /** A turned and perhaps mirrored set of axes, so no layout is tied to north. */
    public final class Frame {
        public final double th; public final int f; private final double c, s; public final double[] U, V; /** Set when the outline was drawn on warped axes: places then move with it. */ public double[] wx, wz; public double g = 1;
        public Frame() { this(r.uniform(0, 2 * Math.PI)); }
        public Frame(double th) { this.th = th; f = r.random() < .5 ? 1 : -1; c = Math.cos(th); s = Math.sin(th); U = field((x, z, i) -> x * c + z * s); V = field((x, z, i) -> (-x * s + z * c) * f); }
        private double[] raw(double u, double v) { v *= f; return new double[]{u * c - v * s, u * s + v * c}; }
        public double[] w(double u, double v) { return w(u, v, g); }
        public double[] w(double u, double v, double g) { if (wx == null || hypot(u, v) < 3) return raw(u, v); double a = u, b = v; for (int i = 0; i < 6; i++) { double[] p = raw(a, b); int q = lcell(p[0], p[1]); a = .5 * a + .5 * (u - g * wx[q]); b = .5 * b + .5 * (v - g * wz[q]); } return raw(a, b); }
        /** Camera direction that looks at the island from local direction a in degrees (the kit's convention, for view()). */
        public double yaw(double a) { double[] p = w(Math.cos(Math.toRadians(a)), Math.sin(Math.toRadians(a))); return Math.toDegrees(Math.atan2(p[1], p[0])) + 90; }
    }
    /** large_tools.cell: never on the outermost row. */
    public int lcell(double x, double z) { return clip((int) (z + nz / 2.), 1, nz - 2) * nx + clip((int) (x + nx / 2.), 1, nx - 2); }

    /** Height of the sea floor from the distance to shore (d below 0 outside). */
    public double[] seabed(double[] d, double depth, double shelf) { return field((x, z, c) -> { double q = -d[c]; q = Math.max(q + 5 * fbm(x / 26, z / 26, seed + 61) * sm(3, 14, q), 0); return -(1 + 3.2 * sm(0, shelf * .8, q) + (depth - 4.2) * sm(shelf * .7, shelf * 2.6, q)); }); }

    /** Lets rain cut the height field on a grid sub times coarser, then brings it back with fine detail. up, K, talus per column. */
    public double[] grow(double[] h, double[] up, double[] K, double[] talus, int iters, double dt, double fill, double rough, int sub) {
        int mx = sub > 1 ? (int) Math.rint(nx / (double) sub) : nx, mz = sub > 1 ? (int) Math.rint(nz / (double) sub) : nz; java.util.function.UnaryOperator<double[]> S = q -> sub > 1 ? zoom(q, nx, nz, mx, mz) : q.clone();
        double[] a = S.apply(h), k = S.apply(K), xs = S.apply(X), zs = S.apply(Z); for (int i = 0; i < a.length; i++) { k[i] *= Math.exp(rough * 1.4 * fbm(xs[i] / 30, zs[i] / 30, seed + 301, 3)); a[i] = (float) a[i]; if (a[i] > 0) a[i] += .6 * fbm(xs[i] / 7, zs[i] / 7, seed + 302, 3); }
        float[] A = Terrain.f(a); Terrain.erode(mx, mz, sub, A, Terrain.f(S.apply(up)), Terrain.f(k), Terrain.f(S.apply(talus)), iters, (float) dt, (float) fill);
        double[] b = sub > 1 ? gau(zoom(Grid.gauss(Terrain.d(A), mx, mz, .6, true), mx, mz, nx, nz), .8) : gau(Terrain.d(A), .7), g = slope(b);
        return field((x, z, c) -> h[c] > 0 ? Math.max(b[c] + clip(g[c], 0, 1.5) * 1.6 * fbm(x / 6, z / 6, seed + 303, 3), .6) : h[c]);
    }
    public double[] grow(double[] h, double[] up, double K) { return grow(h, up, full(n2, K), full(n2, 1.3), 40, 2, .6, .5, 2); }
    public Terrain.Flow drainage(double[] h) { return Terrain.flow(nx, nz, Terrain.f(h)); }

    /** Smooths a list of (z, x) cells into a line, keeping the ends. */
    static double[][] softLine(List<double[]> c, int w) {
        int n = c.size(), k = Math.min(w, n / 3 * 2 + 1); double[][] a = c.toArray(double[][]::new); if (k < 3) return a; int m = k / 2; double[][] s = new double[n][2];
        for (int i = 0; i < n; i++) for (int j = 0; j < 2; j++) { double t = 0; for (int e = i - m; e <= i + m; e++) t += e < 0 ? 2 * a[0][j] - a[-e][j] : e >= n ? 2 * a[n - 1][j] - a[2 * (n - 1) - e][j] : a[e][j]; s[i][j] = t / k; }
        s[0] = a[0]; s[n - 1] = a[n - 1]; return s;
    }
    /** Distance to a line of (z, x) cells and the value carried by its nearest point. */
    private double[][] nearest(double[][] L, double[]... vals) {
        int n = L.length, m = n * 3; boolean[] M = new boolean[n2]; Arrays.fill(M, true); double[] zs = new double[n], xs = new double[n]; for (int i = 0; i < n; i++) { zs[i] = L[i][0]; xs[i] = L[i][1]; } double[][] V = new double[vals.length][n2];
        for (int e = m - 1; e >= 0; e--) { double t = e / (double) (m - 1); int c = clip((int) Math.rint(along(t, zs)), 0, nz - 1) * nx + clip((int) Math.rint(along(t, xs)), 0, nx - 1); M[c] = false; for (int q = 0; q < vals.length; q++) V[q][c] = (float) along(t, vals[q]); }
        int[] at = new int[n2]; double[][] o = new double[vals.length + 1][]; o[0] = Grid.edt(M, nx, nz, at); for (int q = 0; q < vals.length; q++) { double[] src = V[q]; o[q + 1] = field((x, z, c) -> src[at[c]]); } return o;
    }

    /** Follows the drainage from a source to the sea and cuts a channel with a floodplain. W = water level per column (-99 none), D = distance to the bank. */
    public final class River {
        public double[] W, D; /** Per river: (x, z, level) along it. */ public final List<double[][]> lines = new ArrayList<>();
        private void init() { if (W == null) { W = full(n2, -99); D = full(n2, 999); } }
        /** guide: another surface that decides the course, or null. Returns the new height field. */
        public double[] run(double[] h, double sx, double sz, double w0, double w1, double d0, double d1, double valley, double meander, int smooth, double[] guide) {
            init(); Terrain.Flow fl = drainage(guide != null ? guide : field((x, z, c) -> W[c] > -99 ? Math.min(h[c], W[c] - .5) : h[c])); int k = lcell(sx, sz); List<double[]> c = new ArrayList<>(); List<Integer> cs = new ArrayList<>();
            while (c.size() < 3000) { c.add(new double[]{k / nx, k % nx}); cs.add(k); if (fl.to()[k] == k || h[k] <= 0 || W[k] > -99) break; k = fl.to()[k]; }
            double end = W[k] > -99 ? W[k] : 0; double[][] L = softLine(c, smooth); int n = L.length; if (n < 8) return h; double[] lev = new double[n]; for (int i = 0; i < n; i++) lev[i] = h[cs.get(i)] - 1; lev = falling(gauss1(falling(lev), 3, false)); for (int i = 0; i < n; i++) lev[i] = Math.max(lev[i], end);
            if (meander > 0) { double[] z = new double[n], x = new double[n]; for (int i = 0; i < n; i++) { z[i] = L[i][0]; x[i] = L[i][1]; } double[] tz = gradient(z), tx = gradient(x), g = gradient(gauss1(lev, 8, false)); double[][] M = new double[n][];
                for (int i = 0; i < n; i++) { double q = hypot(tz[i], tx[i]) + 1e-6, e = clip(Math.min(i, n - 1 - i) / 25., 0, 1), a = meander * Math.sin(i / 12. + 2 * Math.sin(i / 31. + seed)) * (1 - sm(.04, .22, -g[i])) * e; M[i] = new double[]{z[i] - tx[i] / q * a, x[i] + tz[i] / q * a}; } L = M; }
            double[] wd = new double[n], dp = new double[n]; for (int i = 0; i < n; i++) { lev[i] = lev[i] < .6 ? 0 : Math.rint(lev[i]); double p = i / (double) n; wd[i] = w0 + (w1 - w0) * Math.pow(p, .8); dp[i] = d0 + (d1 - d0) * p; }
            double[][] q = nearest(L, lev, wd, dp); double[] d = field((x, z, i) -> q[0][i] + .8 * fbm(x / 7, z / 7, seed + 311, 2)), lv = q[1], ww = q[2], dd = q[3];
            double[] o = field((x, z, i) -> { double t = Math.max(d[i] - ww[i] - 1.5, 0), cut = lv[i] + .8 + t * valley + t * t * .012, v = h[i]; boolean land = v > 0; if (land) v = valley < 1 ? smin(v, cut, 3) : Math.min(v, cut); if (land && d[i] < ww[i] + 2.6 && lv[i] > 0) v = Math.max(Math.min(v, lv[i] + 1.2), lv[i]); if (d[i] < ww[i]) { double e = d[i] / Math.max(ww[i], .5); v = Math.min(v, lv[i] - 1 - dd[i] * Math.sqrt(clip(1 - e * e, 0, 1))); } return v; });
            for (int i = 0; i < n2; i++) { if (d[i] < ww[i] && lv[i] > 0 && W[i] < -90) W[i] = lv[i]; if (lv[i] >= 0) D[i] = Math.min(D[i], d[i] - ww[i]); } double[][] ln = new double[n][]; for (int i = 0; i < n; i++) ln[i] = new double[]{L[i][1] - nx / 2., L[i][0] - nz / 2., lev[i]}; lines.add(ln); return o;
        }
        public double[] lake(double[] h, double x, double z, double R, double level, double depth, double wob) {
            init(); double[] q = field((a, b, c) -> hypot(a - x, b - z) / R + wob * fbm(a / R, b / R, seed + 312, 3));
            double[] o = field((a, b, c) -> { double v = h[c], e = q[c]; if (e < 1.7) v = Math.min(v, level + .8 + Math.max(e - 1.12, 0) * R * .9); if (e >= 1 && e < 1.25) v = Math.max(v, level + .6); return e < 1 ? level - 1 - depth * Math.pow(clip(1 - e, 0, 1), .7) : v; });
            for (int c = 0; c < n2; c++) { if (q[c] < 1) W[c] = level; D[c] = Math.min(D[c], (q[c] - 1) * R); } return o;
        }
    }

    /** h = new height field, line = (x, z) along the path, d = distance to it. */
    public record Trail(double[] h, double[][] line, double[] d) {}
    /** Graded path between (x, z) points: least effort over the ground, then a bench cut and filled to a walkable slope. */
    public Trail trail(double[] h, double[][] pts, double w, double k, int smooth, double grade, double[] avoid, double cut) {
        double[] H = gau(h, 1.2); float[] hf = Terrain.f(H), E = Terrain.f(field((x, z, c) -> (h[c] < .8 ? 14 : 0) + (avoid == null ? 0 : avoid[c]))); List<double[]> C = new ArrayList<>(); List<Integer> cs = new ArrayList<>();
        for (int i = 0; i + 1 < pts.length; i++) { int[] p = Terrain.walk(nx, nz, hf, E, (float) k, lcell(pts[i][0], pts[i][1]), lcell(pts[i + 1][0], pts[i + 1][1])); for (int j = C.isEmpty() ? 0 : 1; j < p.length; j++) { C.add(new double[]{p[j] / nx, p[j] % nx}); cs.add(p[j]); } }
        double[][] L = softLine(C, smooth); int n = L.length; double[] y = new double[n]; for (int i = 0; i < n; i++) y[i] = Math.max(H[cs.get(i)], 1.2); y = gauss1(y, 4, true); double[] lo = y.clone(), up = y.clone();
        for (int i = 1; i < n; i++) { lo[i] = Math.min(lo[i], lo[i - 1] + grade); up[i] = Math.max(up[i], up[i - 1] - grade); } for (int i = n - 2; i >= 0; i--) { lo[i] = Math.min(lo[i], lo[i + 1] + grade); up[i] = Math.max(up[i], up[i + 1] - grade); } for (int i = 0; i < n; i++) y[i] = .72 * lo[i] + .28 * up[i];
        double[][] q = nearest(L, y); double[] d = q[0], v = q[1], o = field((x, z, c) -> { double t = Math.max(d[c] - w / 2 - .6, 0); return h[c] > -1.5 && d[c] < 14 ? Math.min(Math.max(h[c], v[c] - t * 1.3 - (t > 0 ? .2 : 0)), v[c] + t * cut) : h[c]; });
        double[][] ln = new double[n][]; for (int i = 0; i < n; i++) ln[i] = new double[]{L[i][1] - nx / 2., L[i][0] - nz / 2.}; return new Trail(o, ln, d);
    }
    public Trail trail(double[] h, double[][] pts, double w) { return trail(h, pts, w, 5, 9, .55, null, 1.6); }
    /** Eases the ground toward one level around a point; level NaN = the height there now. */
    public double[] pad(double[] h, double x, double z, double R, double level, double softness) { double lv = level == level ? level : gau(h, 2)[lcell(x, z)]; long s = seed + (long) (x * 7 + z); return field((a, b, c) -> { if (h[c] <= -1) return h[c]; double k = 1 - sm(R, R + softness, hypot(a - x, b - z) + R * .25 * fbm(a / R, b / R, s, 3)); return h[c] * (1 - k) + lv * k; }); }
    /** A level terrace, cut into the hill on one side and carried on its own talus on the other. */
    public double[] shelf(double[] h, double x, double z, double R, double level, double fill) { long s = seed + (long) (x * 7 + z); return field((a, b, c) -> { double q = hypot(a - x, b - z) + R * .22 * fbm(a / R, b / R, s, 3), t = level + .7 * fbm(a / 14, b / 14, seed + 431, 2), v = Math.max(h[c], t - Math.max(q - R, 0) * fill); return q < R + 9 ? Math.min(v, t + Math.pow(Math.max(q - R - .5, 0), 1.3) * 2.6) : v; }); }
    /** Takes one-block needles and slots off the land. */
    public double[] calm(double[] h) { double[] o = maximum(minimum(h, 3), 3); return field((x, z, c) -> h[c] > 0 ? Math.min(h[c], o[c] + .8) : h[c]); }

    /** Optional arguments of build(). */
    public static final class Rock { double amp = 3, dip = .05, notch = 2.5, s0 = .9, s1 = 2.1, smooth = 1.6; double[] lx, lz; double[][] trails = {}; River river;
        public Rock amp(double v) { amp = v; return this; } public Rock dip(double v) { dip = v; return this; } public Rock notch(double v) { notch = v; return this; } public Rock start(double a, double b) { s0 = a; s1 = b; return this; } public Rock smooth(double v) { smooth = v; return this; }
        public Rock lean(double[] x, double[] z) { lx = x; lz = z; return this; } public Rock trails(double[]... t) { trails = t; return this; } public Rock river(River r) { river = r; return this; } }
    /** Height field to rock, with bedding, undercuts and lean. */
    public void build(double[] h, String rock, Rock o) {
        Rng q = new Rng(seed + 5); bands(rock, q); double[] g = gau(h, o.smooth), gx = gradX(g), gz = gradZ(g), s = field((x, z, c) -> hypot(gx[c], gz[c]) + 1e-6), sx = maximum(s, 5);
        double[] A = field((x, z, c) -> { double a = o.amp * sm(o.s0, o.s1, sx[c]); for (double[] d : o.trails) a *= sm(3, 7, d[c]); if (o.river != null && o.river.W != null) a *= sm(2, 6, o.river.D[c]); return a; }); tilt(q.uniform(0, 6.28), o.dip); float[] H = Terrain.f(h);
        double am = 0; for (double v : A) am = Math.max(am, v); int k = 2 * (int) Math.ceil(2.35 * am + o.notch * Math.min(am / 3, 1)) + 5; double[] lo = minimum(h, k), hi = maximum(h, k); // no undercut reaches further, so only levels between these need the noise
        for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++) {
            int c = z * nx + x; float a = (float) A[c], lx = o.lx == null ? 0 : (float) o.lx[c], lz = o.lz == null ? 0 : (float) o.lz[c], ux = (float) (-gx[c] / s[c]), uz = (float) (-gz[c] / s[c]), b = (float) bed[c]; boolean plain = a < .25f && Math.abs(lx) + Math.abs(lz) < 1e-4f, straight = Math.abs(lx) + Math.abs(lz) < 1e-4f; float l0 = (float) lo[c] - .01f, h0 = (float) hi[c] + .01f;
            int deep = 0, high = ny; if (straight) { high = clip((int) Math.floor((plain ? H[c] : h0) + sea - .5f) + 2, 1, ny); deep = clip((int) Math.floor((plain ? H[c] : l0) + sea - .5f), 0, ny); for (int y = 0; y < deep; y++) set(c, y, band[Math.floorMod((int) Math.floor(y + b), 256)]); } // solid below, open above: nothing to work out there
            for (int y = deep; y < high; y++) {
                float ya = y - sea + .5f; int bi = Math.floorMod((int) Math.floor(y + b), 256); boolean on = y == 0 || (plain ? H[c] >= ya : straight && ya <= l0);
                if (y > 0 && !plain && !(straight && (ya <= l0 || ya > h0))) { float e = a * (soft[bi] + .75f * (vn3(x / 5f, y / 15f, z / 5f, (int) seed) * 2 - 1) + .35f); e += (float) o.notch * Math.min(a / 3, 1) * Math.max(0, 1 - Math.abs(ya - 1.5f) / 3.5f); float yy = Math.max(ya, 0); on = smp(H, x + ux * e - lx * yy, z + uz * e - lz * yy) >= ya; }
                if (on) set(c, y, band[bi]);
            }
        }
    }
    private float smp(float[] h, float x, float z) { x = x < 0 ? 0 : x > nx - 1.01f ? nx - 1.01f : x; z = z < 0 ? 0 : z > nz - 1.01f ? nz - 1.01f : z; int i = (int) x, j = (int) z, p = j * nx + i; float a = x - i, b = z - j; return (h[p] * (1 - a) + h[p + 1] * a) * (1 - b) + (h[p + nx] * (1 - a) + h[p + nx + 1] * a) * b; }
    private void tilt(double a, double dip) { bed = field((x, z, c) -> (x * Math.cos(a) + z * Math.sin(a)) * dip + 3.5 * fbm(x / 70, z / 70, seed + 7, 3)); }
    /** Sets up the beds without building, for rebed(). */
    public void beds(String rock, double dip) { Rng q = new Rng(seed + 5); bands(rock, q); tilt(q.uniform(0, 6.28), dip); }
    /** Repaints plain stone with the same beds as build(). */
    public void rebed() { for (int c = 0; c < n2; c++) for (int y = 0; y < ny; y++) if (is(c, y, STONE)) set(c, y, band[Math.floorMod((int) Math.floor(y + bed[c]), 256)]); }
    /** Carries a field drawn on the upright plan up to the leaning surface. */
    public double[] unlean(double[] d, double[] lx, double[] lz) { int[] g = floor(); return field((x, z, c) -> { int y = Math.max(g[c] - sea + 1, 0); return sample(d, nx, nz, c % nx - lx[c] * y, c / nx - lz[c] * y); }); }
    private static final boolean[] ANY = new boolean[256]; static { Arrays.fill(ANY, true); ANY[0] = false; }
    /** Drops everything that is not joined to the bottom layer. */
    public int tidy() { return loose(ANY, false, 0, false); }

    double[] rand(int s) { return new Rng(seed * 13 + s).random(n2); }
    /** Patches of a second ground cover. */
    public byte[] two(Mat a, Mat b, double size, double cut, int s) { double[] q = rand(s); byte[] t = new byte[n2]; for (int c = 0; c < n2; c++) t[c] = fbm(X[c] / size, Z[c] / size, seed + 401 + s, 4) + .18 * (q[c] - .5) > cut ? b.id : a.id; return t; }
    public byte[] two(Mat a, Mat b) { return two(a, b, 18, .12, 0); }

    /** Optional arguments of dress(). */
    public static final class Dress { Mat under = DIRT, beach = SAND, shingle = GRAVEL, path = PATH, bed = SAND, ledge = MOSS, deep = GRAVEL; byte[] unders; double snow = Double.NaN, cliff = 1.3, beachH = 2.4, beachW = 9; boolean scree = true; River river; double[][] trails = {}; double[] expo;
        public Dress under(Mat m) { under = m; return this; } public Dress under(byte[] m) { unders = m; return this; } public Dress beach(Mat m) { beach = m; return this; } public Dress shingle(Mat m) { shingle = m; return this; } public Dress path(Mat m) { path = m; return this; } public Dress bed(Mat m) { bed = m; return this; } public Dress ledge(Mat m) { ledge = m; return this; } public Dress deep(Mat m) { deep = m; return this; }
        public Dress snow(double h) { snow = h; return this; } public Dress cliff(double v) { cliff = v; return this; } public Dress beach(double h, double w) { beachH = h; beachW = w; return this; } public Dress scree(boolean b) { scree = b; return this; } public Dress river(River r) { river = r; return this; } public Dress trails(double[]... t) { trails = t; return this; } public Dress expo(double[] e) { expo = e; return this; } }
    /** Covers the ground: soil by slope, ledge growth, talus, beaches in the lee, shingle on the weather side, river beds, paths. */
    public void dress(byte[] top, Dress o) {
        Mat bedM = o.beach == GRAVEL ? GRAVEL : o.bed; f = floor(); double[] g = gau(real(f), 1.1), hi = maximum(g, 9), rnd = rand(9); sl = slope(g); byte[] T = top.clone(), U = new byte[n2]; if (o.unders != null) U = o.unders.clone(); else Arrays.fill(U, o.under.id);
        double[] D = edt((x, z, c) -> f[c] >= sea); boolean rv = o.river != null && o.river.W != null;
        for (int c = 0; c < n2; c++) {
            double x = X[c], z = Z[c], j = .35 * fbm(x / 9, z / 9, seed + 411, 3), s = sl[c], cl = o.cliff + j, q = rnd[c]; int hh = f[c] - sea + 1, F = c * ny + f[c]; boolean land = hh > 0;
            if (land) {
                boolean kp = s < cl, led = !kp && s < cl + 1.3 && fbm(x / 6, z / 6, seed + 412, 3) + .25 * (q - .5) > .12;
                if (o.scree && kp && s > .72 + j * .5 && hi[c] - g[c] > 5.5 && q < .8) { T[c] = q < .45 ? GRAVEL.id : q < .6 ? ANDESITE.id : STONE.id; U[c] = GRAVEL.id; }
                if (o.snow == o.snow) { double e = hh + 7 * fbm(x / 20, z / 20, seed + 413, 3); if (e > o.snow) { if (s < cl + .55) { kp = true; T[c] = U[c] = SNOW.id; } } else if (kp && e > o.snow - 7 && q < .45) T[c] = SNOW.id; }
                double bn = clip(.62 + 1.5 * fbm(x / 38, z / 38, seed + 415, 3), .12, 1.5); if (kp && hh <= o.beachH + 1.2 * j && D[c] < o.beachW * bn && s < .9) T[c] = U[c] = (o.expo == null ? 0 : o.expo[c]) + .5 * j > .55 ? o.shingle.id : o.beach.id;
                if (rv && kp && o.river.D[c] < 1.6 && o.river.D[c] > -90 && q < .6) T[c] = GRAVEL.id;
                if (kp || led) for (int d = 0; d < (led ? 1 : 4); d++) { int y = f[c] - d; if (y <= 0) break; if (v[c * ny + y] > 0) set(c, y, Mat.of(led ? o.ledge.id : d == 0 ? T[c] : U[c])); }
            } else if (s < 1.6) { double n = fbm(x / 14, z / 14, seed + 414, 3); Mat m = hh < -16 ? MUD : hh < -9 && n > -.1 ? o.deep : n > .42 ? GRAVEL : bedM; set(c, f[c], m); if (f[c] > 1) set(c, f[c] - 1, m); }
            if (rv && o.river.W[c] > -99) set(c, f[c], q < .5 ? CLAY : GRAVEL);
            for (double[] d : o.trails) if (d[c] < 1.7 + .5 * j && land && s < 2.4 && (!rv || o.river.W[c] < -90) && q < .93) set(c, f[c], o.path);
        }
    }
    /** Sea, rivers and lakes; where a river steps down more than one block a fall is hung (ice in the pictures, real water here only when frozen is false). */
    public void layWater(River R, boolean frozen) {
        flood(); if (R == null || R.W == null) return; double[] W = field((x, z, c) -> R.W[c] > -99 ? (int) (Math.rint(R.W[c]) + sea) : 0), hi = maximum(W, 3); int[] g = floor();
        for (int c = 0; c < n2; c++) if (W[c] > 0) { int lo = g[c] + 1, w = (int) W[c]; for (int y = lo; y < w; y++) set(c, y, WATER); if (hi[c] > w + 1) { int x = c % nx, z = c / nx; for (int y = Math.max(lo, w); y < (int) hi[c]; y++) if (get(c, y) == 0) set(c, y, !frozen ? WATER : (x * 7 + z * 3) % 5 < 2 ? PACKED_ICE : ICE); } }
    }

    // ---------------------------------------------------------------- trees
    private final Map<String, List<int[][]>> stamps = new HashMap<>();
    private List<int[][]> stamps(String kind, double size) {
        return stamps.computeIfAbsent(kind + size, k -> { int e = 0; for (int i = 0; i < kind.length(); i++) e += kind.charAt(i) * (i + 1); List<int[][]> L = new ArrayList<>();
            for (int i = 0; i < 5; i++) { Volume J = new Volume(31, 64, 1000 + i * 7 + e, 2); for (int c = 0; c < J.n2; c++) for (int y = 0; y < 3; y++) J.set(c, y, STONE); J.tree(0, 0, kind, size); List<int[]> q = new ArrayList<>(); for (int c = 0; c < J.n2; c++) for (int y = 3; y < 64; y++) if (J.get(c, y) != 0) q.add(new int[]{c / 31 - 15, c % 31 - 15, y - 3, J.get(c, y)}); L.add(q.toArray(int[][]::new)); } return L; });
    }
    /** One tree. Placed in the game (a landmark) unless inside woods() or wild(). */
    public void stand(double x, double z, String kind, double size) {
        List<int[][]> L = stamps(kind, Math.rint(size * 10) / 10); int[][] t = L.get(r.integers(L.size())); int y = at(x, z) + sea, c = lcell(x, z), i = c / nx, j = c % nx;
        for (int[] q : t) { int a = q[0] + i, b = q[1] + j, e = q[2] + y; if (a < 0 || b < 0 || a >= nz || b >= nx || e >= ny) continue; int p = a * nx + b, m = get(p, e); if (m == 0 || KIND[m] == 4 && KIND[q[3]] == 1) set(p, e, Mat.of(q[3])); }
    }
    private static final boolean[] BARE = Mat.set(PATH, GRAVEL, CLAY, PLANKS, BRICK, SAND, BRICK_MOSSY);
    /** Ordinary trees with room between them (preview only). Opt: where, lo (3), hi, gap (3), size, slope (.95), on; edge = fade below hi, clump = 0 for even. Call after dress(). */
    public int woods(String[] kinds, double density, Opt o, double edge, double clump) {
        int lo = o.lo == null ? 3 : o.lo, hi = o.hi == null ? 999 : o.hi; double ms = o.slope == null ? .95 : o.slope; List<Integer> k = new ArrayList<>();
        for (int c = 0; c < n2; c++) { int hh = f[c] - sea + 1, t = v[c * ny + f[c]]; double p = 0; if (hh >= lo && sl[c] < ms && !BARE[t] && (o.on == null || o.on[t]) && (keep == null || !keep[c])) { p = density * (o.where == null ? 1 : o.where.at(X[c], Z[c], c)) * clip((hi - hh) / edge, 0, 1); if (clump > 0) p *= sm(-clump, clump, fbm(X[c] / 16, Z[c] / 16, seed + 421, 3) + .05); } if (r.random() < p) k.add(c); }
        r.shuffle(k); if (occ == null) occ = new boolean[n2]; int[] n = {0}; int gap = o.gap;
        wild(() -> { for (int c : k) { if (occ[c]) continue; double s = Math.rint(r.uniform(o.s0, o.s1) * 10) / 10; stand(X[c], Z[c], kinds[r.integers(kinds.length)], s); int g = (int) Math.rint(gap * s), x = c % nx, z = c / nx; for (int i = Math.max(0, z - g); i <= Math.min(nz - 1, z + g); i++) for (int j = Math.max(0, x - g); j <= Math.min(nx - 1, x + g); j++) occ[i * nx + j] = true; n[0]++; } }); return n[0];
    }
    /** Defaults of woods(): size (.8, 1.2), gap 3. */
    public static Opt t() { return Opt.o().size(.8, 1.2).gap(3); }
    public int woods(String[] kinds, double density, Opt o) { return woods(kinds, density, o, 6, 0); }
    public int woods(String kind, double density, Opt o) { return woods(new String[]{kind}, density, o, 6, 0); }
    /** Keeps trees away from a place. */
    public void clear(double x, double z, double R) { if (keep == null) keep = new boolean[n2]; for (int c = 0; c < n2; c++) if (hypot(X[c] - x, Z[c] - z) < R) keep[c] = true; }
    public void boulders(int n, boolean[] where, Mat[] m, double s0, double s1) { int[] k = java.util.stream.IntStream.range(0, n2).filter(c -> where[c]).toArray(); if (k.length == 0) return; for (int e : r.integers(0, k.length, n)) { double a = k[e] % nx - nx / 2., b = k[e] / nx - nz / 2., q = r.uniform(s0, s1); int y = at(a, b); Mat t = m.length == 1 ? m[0] : m[r.integers(m.length)]; ball(a, y + q * .15, b, q, t, q * r.uniform(.6, .95)); } }

    /** Coast: f = distance-like field (positive inside, in blocks), bays = x, z, radius, angle of each bitten bay in local axes. */
    public record Coast(double[] f, double[][] bays) {}
    public Coast outline(double[] A, double[] B, double R, long s, double wob, int bays, double el, double detail) {
        double[] g = field((x, z, i) -> { double th = Math.atan2(B[i] * el, A[i]), c = Math.cos(th), n = Math.sin(th); return R * (1 + wob * fbm(c * 1.6 + 9, n * 1.6 + 9, s + 500, 3) + .5 * wob * fbm(c * 4 + 9, n * 4 + 9, s + 501, 2)) - hypot(A[i], B[i] * el) + detail * fbm(x / 34, z / 34, s + 502, 4); }); double[][] L = new double[bays][]; double a0 = r.uniform(0, 6.28);
        for (int k = 0; k < bays; k++) { double a = a0 + k / (double) bays * 6.28 + r.uniform(-.5, .5), q = R * r.uniform(.98, 1.10), bx = Math.cos(a) * q, bz = Math.sin(a) * q / el, br = R * r.uniform(.22, .34); int e = k; edit(g, (v, x, z, i) -> smin(v, hypot(A[i] - bx, B[i] - bz) - br + 5 * fbm(x / 17, z / 17, s + 510 + e, 3), 7)); L[k] = new double[]{bx, bz, br, a}; }
        return new Coast(g, L);
    }

    // ---------------------------------------------------------------- small built things
    /** Low humped bridge between two bank points (x, z). */
    public void bridgeDeck(double[] a, double[] b, double w, Mat m, Mat rail, double arch) {
        double L = hypot(b[0] - a[0], b[1] - a[1]), ux = (b[0] - a[0]) / L, uz = (b[1] - a[1]) / L; int ya = at(a[0], a[1]) - 1, yb = at(b[0], b[1]) - 1;
        built(() -> { for (double i : arange(0, L + .1, .5)) { double t = i / L, y = Math.rint(ya + (yb - ya) * t + arch * 4 * t * (1 - t)), x = a[0] + ux * i, z = a[1] + uz * i; for (double k : arange(-w, w + .1, .5)) put(x - uz * k, y, z + ux * k, m); for (double k : new double[]{-w, w}) put(x - uz * k, y + 1, z + ux * k, rail); if ((int) i % 7 == 3 && i == (int) i) for (double k : new double[]{-w, w}) for (int q = -5; q < 0; q++) put(x - uz * k, y + q, z + ux * k, rail); } });
    }
    /** Rope bridge between deck ends (x, y, z). */
    public void ropebridge(double[] a, double[] b, double sag, double w, Mat deck, Mat rope) {
        double L = hypot(b[0] - a[0], b[2] - a[2]), nX = -(b[2] - a[2]) / L, nZ = (b[0] - a[0]) / L; int N = (int) (L * 2);
        built(() -> {
            for (int i = 0; i <= N; i++) { double t = i / (double) N, x = a[0] + (b[0] - a[0]) * t, y = Math.rint(a[1] + (b[1] - a[1]) * t - 4 * L * sag * t * (1 - t)), z = a[2] + (b[2] - a[2]) * t; for (double k : arange(-w, w + .01, .5)) if (Math.abs(k) < w - .4 && (i / 2 % 9 != 5 || Math.abs(k) < .6)) put(x + nX * k, y, z + nZ * k, deck); for (double k : new double[]{-w - .3, w + .3}) put(x + nX * k, y + 1, z + nZ * k, rope, false); }
            for (double[] p : new double[][]{a, b}) for (double k : new double[]{-w - .3, w + .3}) { for (int y = -1; y < 4; y++) put(p[0] + nX * k, Math.rint(p[1]) + y, p[2] + nZ * k, rope); put(p[0] + nX * k, Math.rint(p[1]) + 4, p[2] + nZ * k, LANTERN); } });
    }
    public void ropebridge(double[] a, double[] b, double sag) { ropebridge(a, b, sag, 1.6, PLANKS, LOG_DARK); }
    /** Round tower; fire and roof may be null. Returns the height of its platform. */
    public double tower(double x, double z, double R, double h, Mat m, Mat fire, double ruin, Mat roof) {
        int lo = 999; for (double a : new double[]{-R, 0, R}) for (double b : new double[]{-R, 0, R}) lo = Math.min(lo, at(x + a, z + b)); double y = lo;
        built(() -> {
            cyl(x, y - 4, y + h, z, R + .9, m, R); cyl(x, y + 1, y + h + 1, z, R - 1.2, null); cyl(x, y + h - 1, y + h, z, R + 1.7, m); cyl(x, y + h + 1, y + h + 1, z, R + 1.7, m, R + 1.7, 1, true); for (int q = 0; q < 8; q++) { double t = q / 8. * 6.283; put(x + Math.cos(t) * (R + 1.2), y + h + 2, z + Math.sin(t) * (R + 1.2), m); }
            if (ruin > 0) crumble(x - R - 3, y + h * .35, z - R - 3, x + R + 3, y + h + 3, z + R + 3, ruin); if (fire != null) ball(x, y + h + 1.5, z, 1.6, fire);
            if (roof != null) { for (int k = 0; k < 4; k++) { double t = k / 4. * 6.283 + .78, a = x + Math.cos(t) * R * .8, b = z + Math.sin(t) * R * .8; box(a, y + h + 1, b, a, y + h + 5, b, LOG_DARK); } cyl(x, y + h + 6, y + h + 6 + R * 1.4, z, R + 2, roof, .6); } });
        return y + h;
    }
    public void hut(double x, double z, int w0, int l0, Mat roof, Mat wall, Mat base, boolean turn) {
        int w = turn ? l0 : w0, l = turn ? w0 : l0, w2 = Math.floorDiv(-w, 2), l2 = Math.floorDiv(-l, 2), hw = w / 2, hl = l / 2; int[] ys = new int[9]; int e = 0; for (int a : new int[]{w2, 0, hw}) for (int b : new int[]{l2, 0, hl}) ys[e++] = at(x + a, z + b); Arrays.sort(ys); int y = ys[4];
        built(() -> {
            box(x - hw, y - 4, z - hl, x + hw, y, z + hl, base); box(x - hw, y + 1, z - hl, x + hw, y + 4, z + hl, wall, true, true); box(x - hw + 1, y + 1, z - hl + 1, x + hw - 1, y + 4, z + hl - 1, PLANKS);
            for (int i = 0; i < (turn ? l : w) / 2 + 2; i++) if (turn) box(x - hw - 1, y + 5 + i, z - hl - 1 + i, x + hw + 1, y + 5 + i, z + hl + 1 - i, roof); else box(x - hw - 1 + i, y + 5 + i, z - hl - 1, x + hw + 1 - i, y + 5 + i, z + hl + 1, roof);
            for (int s = -1; s < 2; s += 2) { put(x + s * hw, y + 2, z, LANTERN); put(x, y + 2, z + s * hl, LANTERN); } box(x + w / 4, y + 5, z + l / 4, x + w / 4, y + 9, z + l / 4, BRICK); });
    }
    public void cairn(double x, double z, double s) { int y = at(x, z); double[] q = {1.6, 1.3, .9, .6}; built(() -> { for (int i = 0; i < 4; i++) ball(x, y + i * 1.4 * s, z, q[i] * s, i % 2 == 1 ? ANDESITE : STONE, .9 * s); }); }
    public void henge(double x, double z, double R, int n, Mat m, int h, Mat core, double fall) {
        int y = at(x, z); int[] top = new int[n]; built(() -> { for (int k = 0; k < n; k++) { double t = k / (double) n * 6.283 + .2, a = x + Math.cos(t) * R, b = z + Math.sin(t) * R; int g = at(a, b), q = r.random() > fall ? h : 2; box(a - .5, g - 2, b - .5, a + .5, g + q - 1, b + .5, m); top[k] = q == h ? g + h : -999 - k; }
            // a lintel lies only on two stones that stand and are level
            for (int k = 0; k + 1 < n; k += 2) if (top[k] == top[k + 1]) { double t = k / (double) n * 6.283 + .2, u = (k + 1) / (double) n * 6.283 + .2; tube(new double[][]{{x + Math.cos(t) * R, top[k], z + Math.sin(t) * R}, {x + Math.cos(u) * R, top[k], z + Math.sin(u) * R}}, 1, m); } cyl(x, y - 1, y, z, 3, m); cyl(x, y + 1, y + 1, z, 1.7, m); put(x, y + 2, z, core); });
    }
    public void henge(double x, double z, double R, int n) { henge(x, z, R, n, BRICK_MOSSY, 5, LANTERN, .25); }
    /** Chest with a lantern beside it. */
    public void litChest(double x, int y, double z, String tier) { chest(x, y, z, tier); built(() -> put(x + 1, y, z, LANTERN)); }
    /** Pier from the shore out to open water; returns its far end. */
    public double[] pier(double x, double z, double dx, double dz, int n, int w) { double q = hypot(dx, dz); dx /= q; dz /= q; for (int i = 0; i < 60 && at(x, z) > 1; i++) { x += dx; z += dz; } x -= dx * 2; z -= dz * 2; dock(x, z, dx, dz, n, w); return new double[]{x + dx * n, z + dz * n}; }
    public double[] pier(double x, double z, double dx, double dz, int n) { return pier(x, z, dx, dz, n, 4); }
    /** Walks from a point in a direction until the sea starts. */
    public double[] shore(double[] h, double x, double z, double dx, double dz, double step, int lim) { for (int i = 0; i < lim && h[lcell(x, z)] > .3; i++) { x += dx * step; z += dz * step; } return new double[]{x, z}; }
    public void reef(double d, boolean warm) {
        int[] g = f; if (warm) scatter(new Mat[]{CORAL_PINK, CORAL_YELLOW, CORAL_BLUE, CORAL_RED, KELP}, d, Opt.o().where((x, z, c) -> g[c] > sea - 12 ? sm(-.05, .3, fbm(x / 13, z / 13, seed + 431, 3)) : 0).sea().height(1, 4));
        scatter(KELP, d * 1.2, Opt.o().where((x, z, c) -> g[c] > sea - 17 && g[c] < sea - 5 ? sm(.05, .35, fbm(x / 11, z / 11, seed + 432, 3)) : 0).sea().height(3, 8));
    }
    public void reef(double d) { reef(d, true); }
    /** Last call of a design: takes away anything left hanging in the air and frames the picture. y = the kit's camera yaw (Frame.yaw). */
    public void view(double y, double pitch, String light, double fill) {
        loose(kinds(1, 3, 4), true, 40, true); this.pitch = pitch; this.light = light; double q = Math.toRadians(y), p = Math.toRadians(pitch), cq = Math.cos(q), sq = Math.sin(q), v0 = 1e9, v1 = -1e9; int[] g = floor(); double[] u = new double[n2]; int n = 0;
        for (int c = 0; c < n2; c++) if (g[c] >= sea) { double a = c % nx - nx / 2., b = c / nx - nz / 2., w = -a * sq * Math.sin(p) + (g[c] - sea) * Math.cos(p) + b * cq * Math.sin(p); u[n++] = a * cq + b * sq; v0 = Math.min(v0, w); v1 = Math.max(v1, w); }
        u = Arrays.copyOf(u, n); Arrays.sort(u); double u0 = along(.002, u), u1 = along(.998, u), W = 1000, H = 660; v1 += 7; double s = Math.min(W * fill / (u1 - u0), H * (fill - .04) / (v1 - v0)), um = (u0 + u1) / 2, vm = (v0 + v1) / 2 / Math.sin(p);
        yaw = y - 180; zoom = s * (nx + nz) * .61 / W; atX = um * cq - vm * sq; atY = 0; atZ = um * sq + vm * cq;
    }
}
