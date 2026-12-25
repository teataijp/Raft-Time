package com.raftime.endlessocean.isles.build;

/**
 * The parts of numpy and scipy the designs lean on. 2D fields are flat arrays, row by row: a[z * nx + x].
 * Everything is a pure function; nothing here knows about Minecraft.
 */
public final class Grid {
    private Grid() {}
    public static final double TAU = Math.PI * 2;

    // ---------------------------------------------------------------- numbers
    public static double clip(double v, double a, double b) { return v < a ? a : v > b ? b : v; }
    public static int clip(int v, int a, int b) { return v < a ? a : Math.min(v, b); }
    /** Smooth step from 0 at a to 1 at b (a may be larger than b). */
    public static double sm(double a, double b, double x) { double t = clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); }
    public static double hypot(double a, double b) { return Math.sqrt(a * a + b * b); }
    public static double smin(double a, double b, double k) { double h = clip(.5 + .5 * (b - a) / k, 0, 1); return b * (1 - h) + a * h - k * h * (1 - h); }
    public static double smax(double a, double b, double k) { return -smin(-a, -b, k); }
    /** Python's %: the result has the sign of b. */
    public static double mod(double a, double b) { double r = a % b; return r != 0 && r < 0 != b < 0 ? r + b : r; }
    public static int mod(int a, int b) { return Math.floorMod(a, b); }
    /** Smallest angle between two directions, 0..pi. */
    public static double adiff(double a, double b) { return Math.abs(mod(a - b + Math.PI, TAU) - Math.PI); }
    public static double[] linspace(double a, double b, int n) { double[] v = new double[n]; for (int i = 0; i < n; i++) v[i] = n == 1 ? a : a + (b - a) * i / (n - 1); return v; }
    /** a, a+s, a+2s ... below b. */
    public static double[] arange(double a, double b, double s) { int n = Math.max(0, (int) Math.ceil((b - a) / s)); double[] v = new double[n]; for (int i = 0; i < n; i++) v[i] = a + i * s; return v; }
    public static double[] full(int n, double v) { double[] a = new double[n]; java.util.Arrays.fill(a, v); return a; }
    /** Linear interpolation; xs must rise. Clamped at the ends. */
    public static double interp(double x, double[] xs, double[] ys) {
        int n = xs.length; if (x <= xs[0]) return ys[0]; if (x >= xs[n - 1]) return ys[n - 1]; int lo = 0, hi = n - 1; while (hi - lo > 1) { int m = lo + hi >>> 1; if (xs[m] <= x) lo = m; else hi = m; }
        return ys[lo] + (ys[lo + 1] - ys[lo]) * (x - xs[lo]) / (xs[lo + 1] - xs[lo]);
    }
    /** interp(t, linspace(0, 1, n), ys): ys spread evenly over 0..1. */
    public static double along(double t, double[] ys) { int n = ys.length - 1; if (t <= 0 || n == 0) return ys[0]; if (t >= 1) return ys[n]; double p = t * n; int i = (int) p; return ys[i] + (ys[i + 1] - ys[i]) * (p - i); }
    public static double max(double[] a) { double m = a[0]; for (double v : a) m = Math.max(m, v); return m; }
    public static double min(double[] a) { double m = a[0]; for (double v : a) m = Math.min(m, v); return m; }
    public static double sum(double[] a) { double m = 0; for (double v : a) m += v; return m; }
    public static int argmax(double[] a) { int b = 0; for (int i = 1; i < a.length; i++) if (a[i] > a[b]) b = i; return b; }
    public static int argmin(double[] a) { int b = 0; for (int i = 1; i < a.length; i++) if (a[i] < a[b]) b = i; return b; }

    // ---------------------------------------------------------------- noise (same values as kit.py)
    /** Random 0..1 for a pair of whole numbers. */
    public static double hash(long ix, long iz, long s) {
        int a = (int) ix * 374761393 + (int) iz * 668265263 + (int) s * (int) 2246822519L; a = (a ^ a >>> 13) * 1274126177; a ^= a >>> 16; a *= (int) 2654435761L; return ((a ^ a >>> 15) & 0xffffffffL) / 4294967296.;
    }
    /** Value noise 0..1. */
    public static double vn(double x, double z, long s) {
        double fx = Math.floor(x), fz = Math.floor(z), u = x - fx, v = z - fz; long ix = (long) fx, iz = (long) fz; u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v);
        return (hash(ix, iz, s) * (1 - u) + hash(ix + 1, iz, s) * u) * (1 - v) + (hash(ix, iz + 1, s) * (1 - u) + hash(ix + 1, iz + 1, s) * u) * v;
    }
    /** Layered noise -1..1. Divide x and z by the feature size in blocks first. */
    public static double fbm(double x, double z, long s, int o) { double t = 0, a = .5, n = 0, k = 1; for (int i = 0; i < o; i++) { t += a * vn(x * k, z * k, s + i * 17L); n += a; a *= .5; k *= 2; } return t / n * 2 - 1; }
    public static double fbm(double x, double z, long s) { return fbm(x, z, s, 4); }
    public static double ridge(double x, double z, long s, int o) { return 1 - Math.abs(fbm(x, z, s, o)) * 2; }
    static float hf(int x, int y, int z, int s) { int a = x * 374761393 + y * 668265263 + z * (int) 2246822519L + s * (int) 3266489917L; a = (a ^ a >>> 13) * 1274126177; a ^= a >>> 16; a *= (int) 2654435761L; return ((a ^ a >>> 15) & 0xffffffffL) / 4294967296f; }
    /** 3D value noise 0..1. */
    public static float vn3(float x, float y, float z, int s) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y), k = (int) Math.floor(z); float a = x - i, b = y - j, c = z - k; a = a * a * (3 - 2 * a); b = b * b * (3 - 2 * b); c = c * c * (3 - 2 * c);
        float p = hf(i, j, k, s) * (1 - c) + hf(i, j, k + 1, s) * c, q = hf(i, j + 1, k, s) * (1 - c) + hf(i, j + 1, k + 1, s) * c, r = hf(i + 1, j, k, s) * (1 - c) + hf(i + 1, j, k + 1, s) * c, t = hf(i + 1, j + 1, k, s) * (1 - c) + hf(i + 1, j + 1, k + 1, s) * c;
        return (p * (1 - b) + q * b) * (1 - a) + (r * (1 - b) + t * b) * a;
    }

    // ---------------------------------------------------------------- lines
    /** Distance to a line of (x, z) points and the position 0..1 along it. Extra numbers per point are ignored. */
    public static final class Near { public double d, t; }
    public static void seg(double x, double z, double[][] p, Near out) {
        double best = 1e18, at = 0; int n = p.length - 1;
        for (int i = 0; i < n; i++) { double ax = p[i][0], az = p[i][1], ux = p[i + 1][0] - ax, uz = p[i + 1][1] - az, t = clip(((x - ax) * ux + (z - az) * uz) / (ux * ux + uz * uz + 1e-9), 0, 1), a = x - ax - t * ux, b = z - az - t * uz, d = a * a + b * b; if (d < best) { best = d; at = (i + t) / n; } }
        out.d = Math.sqrt(best); out.t = at;
    }
    public static double dist(double x, double z, double[][] p) { Near n = new Near(); seg(x, z, p, n); return n.d; }
    /** Catmull-Rom through points of any dimension, k steps per piece (small.py and nether.py curve; the last point is kept). */
    public static double[][] spline(double[][] pts, int k) {
        int n = pts.length, m = pts[0].length; double[][] q = new double[n + 2][m], o = new double[(n - 1) * k + 1][m];
        for (int j = 0; j < m; j++) { q[0][j] = 2 * pts[0][j] - pts[1][j]; q[n + 1][j] = 2 * pts[n - 1][j] - pts[n - 2][j]; for (int i = 0; i < n; i++) q[i + 1][j] = pts[i][j]; o[(n - 1) * k][j] = pts[n - 1][j]; }
        for (int i = 1; i < n; i++) for (int e = 0; e < k; e++) { double t = e / (double) k; for (int j = 0; j < m; j++) { double a = q[i - 1][j], b = q[i][j], c = q[i + 1][j], d = q[i + 2][j]; o[(i - 1) * k + e][j] = .5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t); } }
        return o;
    }

    // ---------------------------------------------------------------- filters (scipy.ndimage)
    private static int mirror(int i, int n) { while (i < 0 || i >= n) i = i < 0 ? -i - 1 : 2 * n - 1 - i; return i; }
    private static double[] extreme(double[] a, int nx, int nz, int k, boolean max) {
        int lo = -(k / 2), hi = lo + k - 1; double[] t = new double[a.length], o = new double[a.length];
        for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++) { double m = a[z * nx + mirror(x + lo, nx)]; for (int i = lo + 1; i <= hi; i++) { double v = a[z * nx + mirror(x + i, nx)]; if (max ? v > m : v < m) m = v; } t[z * nx + x] = m; }
        for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++) { double m = t[mirror(z + lo, nz) * nx + x]; for (int i = lo + 1; i <= hi; i++) { double v = t[mirror(z + i, nz) * nx + x]; if (max ? v > m : v < m) m = v; } o[z * nx + x] = m; }
        return o;
    }
    /** Largest value in a k x k square around every cell. */
    public static double[] maximum(double[] a, int nx, int nz, int k) { return extreme(a, nx, nz, k, true); }
    public static double[] minimum(double[] a, int nx, int nz, int k) { return extreme(a, nx, nz, k, false); }
    public static double[] kernel(double s) { int r = (int) (4 * s + .5); double[] k = new double[2 * r + 1]; double t = 0; for (int i = -r; i <= r; i++) t += k[i + r] = Math.exp(-.5 * i * i / (s * s)); for (int i = 0; i < k.length; i++) k[i] /= t; return k; }
    /** Gaussian blur; nearest = repeat the edge (mode='nearest'), otherwise mirror it (scipy's default). */
    public static double[] gauss(double[] a, int nx, int nz, double s, boolean nearest) {
        double[] k = kernel(s), t = new double[a.length], o = new double[a.length]; int r = k.length / 2;
        for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++) { double v = 0; for (int i = -r; i <= r; i++) v += k[i + r] * a[(nearest ? clip(z + i, 0, nz - 1) : mirror(z + i, nz)) * nx + x]; t[z * nx + x] = v; }
        for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++) { double v = 0; for (int i = -r; i <= r; i++) v += k[i + r] * t[z * nx + (nearest ? clip(x + i, 0, nx - 1) : mirror(x + i, nx))]; o[z * nx + x] = v; }
        return o;
    }
    public static double[] gauss1(double[] a, double s, boolean nearest) { double[] k = kernel(s), o = new double[a.length]; int r = k.length / 2, n = a.length; for (int x = 0; x < n; x++) for (int i = -r; i <= r; i++) o[x] += k[i + r] * a[nearest ? clip(x + i, 0, n - 1) : mirror(x + i, n)]; return o; }
    public static double[] uniform1(double[] a, int k) { int n = a.length, lo = -(k / 2); double[] o = new double[n]; for (int x = 0; x < n; x++) { for (int i = lo; i < lo + k; i++) o[x] += a[mirror(x + i, n)]; o[x] /= k; } return o; }
    /** Running minimum / maximum along an array, in place. */
    public static double[] falling(double[] a) { for (int i = 1; i < a.length; i++) a[i] = Math.min(a[i], a[i - 1]); return a; }
    public static double[] rising(double[] a) { for (int i = 1; i < a.length; i++) a[i] = Math.max(a[i], a[i - 1]); return a; }
    /** np.gradient of a list. */
    public static double[] gradient(double[] a) { int n = a.length; double[] g = new double[n]; for (int i = 0; i < n; i++) g[i] = i == 0 ? a[1] - a[0] : i == n - 1 ? a[n - 1] - a[n - 2] : (a[i + 1] - a[i - 1]) / 2; return g; }
    public static double[] gradX(double[] a, int nx, int nz) { double[] g = new double[a.length]; for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++) { int c = z * nx + x; g[c] = x == 0 ? a[c + 1] - a[c] : x == nx - 1 ? a[c] - a[c - 1] : (a[c + 1] - a[c - 1]) / 2; } return g; }
    public static double[] gradZ(double[] a, int nx, int nz) { double[] g = new double[a.length]; for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++) { int c = z * nx + x; g[c] = z == 0 ? a[c + nx] - a[c] : z == nz - 1 ? a[c] - a[c - nx] : (a[c + nx] - a[c - nx]) / 2; } return g; }
    /** Resample to another size, ends on ends (nd.zoom, order 1). */
    public static double[] zoom(double[] a, int nx, int nz, int mx, int mz) { double[] o = new double[mx * mz]; for (int z = 0; z < mz; z++) for (int x = 0; x < mx; x++) o[z * mx + x] = sample(a, nx, nz, mx < 2 ? 0 : x * (nx - 1.) / (mx - 1), mz < 2 ? 0 : z * (nz - 1.) / (mz - 1)); return o; }
    /** Bilinear value at a fractional cell, clamped at the edges (map_coordinates, order 1). */
    public static double sample(double[] a, int nx, int nz, double x, double z) { x = clip(x, 0, nx - 1); z = clip(z, 0, nz - 1); int i = Math.min((int) x, nx - 2), j = Math.min((int) z, nz - 2), c = j * nx + i; double u = x - i, v = z - j; return (a[c] * (1 - u) + a[c + 1] * u) * (1 - v) + (a[c + nx] * (1 - u) + a[c + nx + 1] * u) * v; }

    /** Distance from every true cell to the nearest false one (0 where false). near, when given, receives the index of that false cell. */
    public static double[] edt(boolean[] m, int nx, int nz, int[] near) {
        final double inf = 1e12; double[] g = new double[m.length]; int[] nz0 = new int[m.length];
        for (int x = 0; x < nx; x++) { int last = -1; for (int z = 0; z < nz; z++) { int c = z * nx + x; if (!m[c]) last = z; nz0[c] = last; g[c] = last < 0 ? inf : z - last; } last = -1; for (int z = nz - 1; z >= 0; z--) { int c = z * nx + x; if (!m[c]) last = z; if (last >= 0 && last - z < g[c]) { g[c] = last - z; nz0[c] = last; } } }
        double[] o = new double[m.length], w = new double[nx + 1]; int[] v = new int[nx];
        for (int z = 0; z < nz; z++) {
            int k = -1, r = z * nx; for (int q = 0; q < nx; q++) { double f = g[r + q]; if (f >= inf) continue; f = f * f + (double) q * q; double s = -1e18; while (k >= 0) { double p = g[r + v[k]]; s = (f - (p * p + (double) v[k] * v[k])) / (2. * q - 2. * v[k]); if (s > w[k]) break; k--; } k++; v[k] = q; w[k] = k == 0 ? -1e18 : s; }
            for (int q = 0, j = 0; q < nx; q++) { if (k < 0) { o[r + q] = 1e6; continue; } while (j < k && w[j + 1] < q) j++; double p = g[r + v[j]]; o[r + q] = Math.sqrt((q - v[j]) * (double) (q - v[j]) + p * p); if (near != null) near[r + q] = nz0[r + v[j]] * nx + v[j]; }
        }
        return o;
    }
    /** Number connected true cells 1..n (0 = false). eight = corners join too. The count is left in count[0]. */
    public static int[] label(boolean[] m, int nx, int nz, boolean eight, int[] count) {
        int[] l = new int[m.length], q = new int[m.length]; int n = 0;
        for (int i = 0; i < m.length; i++) if (m[i] && l[i] == 0) { int a = 0, b = 0; q[b++] = i; l[i] = ++n; while (a < b) { int c = q[a++], x = c % nx, z = c / nx; for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) if ((eight || dx == 0 || dz == 0) && x + dx >= 0 && x + dx < nx && z + dz >= 0 && z + dz < nz) { int e = c + dz * nx + dx; if (m[e] && l[e] == 0) { l[e] = n; q[b++] = e; } } } }
        if (count != null) count[0] = n; return l;
    }
    /** Grow true cells by a k x k square. */
    public static boolean[] dilate(boolean[] m, int nx, int nz, int k) { double[] a = new double[m.length]; for (int i = 0; i < a.length; i++) a[i] = m[i] ? 1 : 0; a = maximum(a, nx, nz, k); boolean[] o = new boolean[m.length]; for (int i = 0; i < a.length; i++) o[i] = a[i] > 0; return o; }
}
