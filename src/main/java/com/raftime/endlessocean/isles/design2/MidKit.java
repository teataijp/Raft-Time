package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Helpers of the medium islands: turned axes, graded trails, stepped streams, tilted beds, spaced trees, talus, vines, crystals, and masonry of exact blocks. Grown out of design/MediumKit, which stays as 2.0 had it. */
public class MidKit extends Volume {
    /** Rock that skin() may cover. */
    static final Mat[] CORR = {STONE, ANDESITE, TUFF, DEEPSLATE, BASALT, BLACKSTONE};
    private static final boolean[] SOIL = Mat.set(GRASS, GRASS_LUSH, GRASS_DRY, GRASS_COLD, GRASS_CHERRY, GRASS_DARK, PODZOL, MOSS, SNOW, MYCELIUM, DIRT, RED_SAND, SAND);
    private static final int[] DX = {1, -1, 0, 0}, DZ = {0, 0, 1, -1}; private static final String[] BACK = {"west", "east", "north", "south"};
    /** Draws for everything the Python designs did not have, so that their own sequence stays as it was. */
    public final Rng extra;

    public MidKit(int nx, int nz, int ny, long seed, int sea) { super(nx, nz, ny, seed, sea, WATER, SAND); extra = new Rng(seed * 77 + 5); }
    public MidKit(int n, int ny, long seed, int sea) { this(n, n, ny, seed, sea); }
    /** Boxes that would leave the grid are skipped, as in the original. */
    @Override public void box(double x0, double y0, double z0, double x1, double y1, double z1, Mat m, boolean hollow, boolean over) { if (Math.max(Math.abs(x0), Math.abs(x1)) < nx / 2. - 1 && Math.max(Math.abs(z0), Math.abs(z1)) < nz / 2. - 1) super.box(x0, y0, z0, x1, y1, z1, m, hollow, over); }

    // ---------------------------------------------------------------- axes and fields
    /** Coordinates along and across a direction. */
    double[] along(double a) { double c = Math.cos(a), s = Math.sin(a); return field((x, z, i) -> x * c + z * s); }
    double[] across(double a) { double c = Math.cos(a), s = Math.sin(a); return field((x, z, i) -> -x * s + z * c); }
    static double[] wor(double a, double u, double w) { double c = Math.cos(a), s = Math.sin(a); return new double[]{u * c - w * s, u * s + w * c}; }
    static double[] pol(double t, double r) { return new double[]{Math.cos(t) * r, Math.sin(t) * r}; }
    /** An angle brought into -pi..pi. */
    static double turn(double a) { return mod(a + Math.PI, TAU) - Math.PI; }
    double[] warp(double k, double amp, int s) { return noiseOf(X, k, amp, s); }
    double[] warpZ(double k, double amp, int s) { return noiseOf(Z, k, amp, s + 50); }
    private double[] noiseOf(double[] base, double k, double amp, int s) { return field((x, z, c) -> base[c] + amp * fbm(x / k, z / k, seed * 7 + s)); }
    /** Noise round a circle: lumps in an outline, f = how many. */
    double ang(double th, double f, int s, int o) { return fbm(Math.cos(th) * f + 9.3, Math.sin(th) * f + 4.1, seed * 13 + s, o); }
    double ang(double th, double f, int s) { return ang(th, f, s, 3); }
    double samp(double[] h, double x, double z) { return h[cell(x, z)]; }
    double samp(double[] h, double[] p) { return h[cell(p[0], p[1])]; }
    static double mean(double[] a) { return sum(a) / a.length; }

    static double[][] dense(double[][] p, double step) {
        int k = p.length, m = p[0].length; double[] d = new double[k]; for (int i = 1; i < k; i++) d[i] = d[i - 1] + hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]);
        int n = Math.max(2, (int) (d[k - 1] / step)); double[] t = linspace(0, d[k - 1], n + 1); double[][] o = new double[n + 1][m]; for (int j = 0; j < m; j++) { double[] y = new double[k]; for (int i = 0; i < k; i++) y[i] = p[i][j]; for (int i = 0; i <= n; i++) o[i][j] = interp(t[i], d, y); } return o;
    }
    /** Smooth curve past the points. */
    static double[][] curve(double[][] p, double step) {
        int m = p[0].length; for (int e = 0; e < 3; e++) { int k = p.length; double[][] q = new double[2 * k][m]; q[0] = p[0]; q[2 * k - 1] = p[k - 1]; for (int i = 0; i + 1 < k; i++) for (int j = 0; j < m; j++) { q[2 * i + 1][j] = p[i][j] * .75 + p[i + 1][j] * .25; q[2 * i + 2][j] = p[i][j] * .25 + p[i + 1][j] * .75; } p = q; }
        return dense(p, step);
    }
    static double[][] curve(double[][] p) { return curve(p, 3); }

    // ---------------------------------------------------------------- trails and streams
    /** The last trail as (x, z, height) points, for tread(). */
    double[][] way;
    /** Cuts and fills a graded route into h, never steeper than a player can walk. hs = heights along it, or null to follow the ground. Returns the cells on the route. */
    boolean[] trail(double[] h, double[][] pts, double w, double soft, double[] hs, double smooth) {
        double[][] p = curve(pts); int n = p.length; double[] q = new double[n], st = new double[n], g = new double[n]; for (int i = 0; i < n; i++) { q[i] = hs == null ? samp(h, p[i]) : Grid.along(i / (double) (n - 1), hs); if (i > 0) st[i] = st[i - 1] + hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]); }
        if (hs == null) q = gauss1(q, smooth, true); for (int i = 0; i < n; i++) { g[i] = 1e9; for (int j = 0; j < n; j++) g[i] = Math.min(g[i], q[j] + .8 * Math.abs(st[i] - st[j])); }
        way = new double[n][]; for (int i = 0; i < n; i++) way[i] = new double[]{p[i][0], p[i][1], g[i]};
        Line l = seg(p); edit(h, (v, x, z, c) -> { double k = 1 - sm(w / 2, w / 2 + soft, l.d()[c]); return v * (1 - k) + Grid.along(l.t()[c], g) * k; }); return mask((x, z, c) -> l.d()[c] < w / 2 + .3);
    }
    /** A stream: its cells and the level of its surface (first air above it). */
    record Chan(boolean[] k, double[] L) { double top() { double m = -1e9; for (int c = 0; c < L.length; c++) if (k[c]) m = Math.max(m, L[c]); return m; } double low() { double m = 1e9; for (int c = 0; c < L.length; c++) if (k[c]) m = Math.min(m, L[c]); return m; } }
    /** Cuts a channel that only ever goes down into h. end = lowest level, NaN = none. */
    Chan river(double[] h, double[][] pts, double w, double w2, double soft, double end) {
        double[][] p = curve(pts); double[] q = new double[p.length]; for (int i = 0; i < q.length; i++) q[i] = samp(h, p[i]); q = falling(gauss1(q, 1.5, true)); for (int i = 0; i < q.length; i++) { q[i] -= 1; if (end == end) q[i] = Math.max(q[i], end); }
        double[] lv = q, L = new double[n2]; Line l = seg(p); boolean[] m = new boolean[n2];
        edit(h, (v, x, z, c) -> {
            double d = l.d()[c], t = l.t()[c], e = L[c] = Math.rint(Grid.along(t, lv)), W = (w + (w2 - w) * t) / 2, k = 1 - sm(W + 1, W + 1 + soft, d), g = d < W + 1.6 ? Math.max(v * (1 - k) + e * k, e) : Math.min(v, e + (d - W) * 1.6 + 1);
            g = v < e - 1 && v > 0 ? Math.max(v, e - (d - W) * 1.5) : v <= 0 ? v : g; m[c] = d < W && v > -1.2; return m[c] ? e - 1 : g; });
        return new Chan(m, L);
    }
    /** Fills a channel; where it steps down the face becomes a fall. */
    void pour(Chan ch, Mat m) {
        double[] Lm = field((x, z, c) -> ch.k[c] ? ch.L[c] : 999), lo = minimum(Lm, 3); boolean w = m == WATER;
        for (int c = 0; c < n2; c++) if (ch.k[c]) { int b = (int) (Math.min(lo[c], ch.L[c] - 1) + sea); for (int y = Math.max(1, b); y < Math.min(ny, (int) (ch.L[c] + sea)); y++) set(c, y, m); }
        if (w) for (int c = 0; c < n2; c++) if (ch.k[c]) { int y = (int) (Math.min(lo[c], ch.L[c] - 1) + sea) - 1; if (y > 1 && Mat.kind(get(c, y) & 255) == 1) set(c, y, CLAY); }
    }

    // ---------------------------------------------------------------- rock
    /** Drops floating crumbs. */
    void tidy(int least) { loose(kinds(1, 3), false, least, false); }
    /** Tilted beds: material, thickness, material, thickness ... */
    void dips(Object[] mats, double a, double dip, double wob) {
        Mat[] T = beds(mats); double cs = Math.cos(a), sn = Math.sin(a); for (int c = 0; c < n2; c++) { double q = (X[c] * cs + Z[c] * sn) * dip + fbm(X[c] / 50, Z[c] / 50, seed + 3) * wob; for (int y = 0; y < ny; y++) if (is(c, y, STONE)) set(c, y, T[mod((int) Math.floor(y + q), T.length)]); }
    }
    static Mat[] beds(Object[] m) { List<Mat> t = new ArrayList<>(); for (int i = 0; i < m.length; i += 2) for (int k = 0; k < (Integer) m[i + 1]; k++) t.add((Mat) m[i]); return t.toArray(Mat[]::new); }
    /** The rock types of a list of beds, and the common ones, for skin(). */
    static Mat[] on(Object[] m) { List<Mat> t = new ArrayList<>(List.of(CORR)); for (int i = 0; i < m.length; i += 2) t.add((Mat) m[i]); return t.toArray(Mat[]::new); }
    /** First three beds, for boulders. */
    static Mat[] first(Object[] m, int n) { Mat[] o = new Mat[n]; for (int i = 0; i < n; i++) o[i] = (Mat) m[2 * i]; return o; }

    /** Grows a mask by whole steps sideways, never diagonally. */
    boolean[] grow(boolean[] m, int times) {
        boolean[] a = m.clone(); for (int e = 0; e < times; e++) { boolean[] b = a.clone(); for (int c = 0; c < n2; c++) if (a[c]) { int x = c % nx, z = c / nx; if (x > 0) b[c - 1] = true; if (x < nx - 1) b[c + 1] = true; if (z > 0) b[c - nx] = true; if (z < nz - 1) b[c + nx] = true; } a = b; } return a;
    }

    // ---------------------------------------------------------------- plants and dressing
    /** Trees with spacing, never on cliffs or in water. Preview only. Opt: where, lo, hi, flat = steepest step, gap, size. */
    record Trees(Cell where, int gap, int lo, double hi, double s0, double s1, int steep) {
        static Trees of(Cell w) { return new Trees(w, 4, 2, 999, .85, 1.2, 2); }
        Trees gap(int g, int l) { return new Trees(where, g, l, hi, s0, s1, steep); } Trees hi(double h) { return new Trees(where, gap, lo, h, s0, s1, steep); } Trees size(double a, double b) { return new Trees(where, gap, lo, hi, a, b, steep); } Trees steep(int s) { return new Trees(where, gap, lo, hi, s0, s1, s); }
    }
    void plant(String[] ks, double density, Trees o) {
        int[] f = floor(); double[] rel = relief(f, 3), wet = maximum(field((x, z, c) -> is(c, Math.min(f[c] + 1, ny - 1), fluid) ? 1 : 0), 3); List<Integer> C = new ArrayList<>();
        for (int c = 0; c < n2; c++) { int hh = f[c] - sea + 1; if (r.random() < density * o.where.at(X[c], Z[c], c) && hh >= o.lo && hh <= o.hi && rel[c] <= o.steep && wet[c] == 0 && SOIL[get(c, f[c])]) C.add(c); }
        r.shuffle(C); int g = o.gap, w = nx / g + 2, d = nz / g + 2, most = g > 3 ? 1 : 3; boolean[] occ = new boolean[w * d];
        wild(() -> { for (int c : C) { int a = c / nx / g + 1, b = c % nx / g + 1, n = 0; for (int i = a - 1; i <= Math.min(d - 1, a + 1); i++) for (int j = b - 1; j <= Math.min(w - 1, b + 1); j++) if (occ[i * w + j]) n++; if (n > most || occ[a * w + b]) continue; occ[a * w + b] = true; String s = ks[r.integers(ks.length)]; tree(X[c], Z[c], s, r.uniform(o.s0, o.s1)); } });
    }
    void plant(String k, double density, Trees o) { plant(new String[]{k}, density, o); }
    /** Fallen boulders at the feet of cliffs higher than cl. */
    void talus(double density, Mat[] m, double s0, double s1, Cell where, int cl, int lo) {
        int[] f = floor(); double[] F = real(f), hi = maximum(F, 13), n = maximum(F, 3); List<Integer> C = new ArrayList<>(); for (int c = 0; c < n2; c++) if (r.random() < density * where.at(X[c], Z[c], c) && hi[c] - F[c] > cl && n[c] - F[c] < 4 && f[c] - sea + 1 >= lo) C.add(c);
        for (int c : C) { double q = r.uniform(s0, s1) * r.uniform(.6, 1); Mat a = m[r.integers(m.length)]; ball(X[c], f[c] - sea + 1 + q * .2, Z[c], q, a, q * r.uniform(.6, .9)); }
    }
    void talus(double density, Mat[] m, Cell where) { talus(density, m, 1.2, 3.2, where, 11, -3); }
    /** Hangs vines down cliff edges, some with a lantern at the end. */
    void vines(double density, int l0, int l1, double lamp, Cell where) {
        int[] f = floor();
        for (int d = 0; d < 4; d++) {
            List<Integer> C = new ArrayList<>(); int s = DZ[d] * nx + DX[d]; for (int c = 0; c < n2; c++) { boolean k = r.random() < density * where.at(X[c], Z[c], c); int x = c % nx, z = c / nx; if (k && x >= 2 && z >= 2 && x < nx - 2 && z < nz - 2 && f[c] - f[c + s] > 7 && f[c] - sea > 4) C.add(c); }
            for (int c : C) { int L = r.integers(l0, l1), q = 0, y = 0; for (; q < L; q++) { y = f[c] - q; if (y <= f[c + s] + 1 || y <= sea + 1 || get(c + s, y) != 0) break; block(c + s, y, "minecraft:vine[" + BACK[d] + "=true]", VINE); } if (q == L && r.random() < lamp) block(c + s, y, "minecraft:shroomlight", LANTERN); }
        }
    }
    void coral(double d, Cell where) {
        int[] f = floor(); Mat[] k = {CORAL_PINK, CORAL_YELLOW, CORAL_BLUE}; for (int c = 0; c < n2; c++) { int hh = f[c] - sea + 1; if (hh > -2 || hh < -13 || Mat.kind(get(c, f[c]) & 255) != 1 || r.random() > d * where.at(X[c], Z[c], c) * 2 * sm(-.1, .3, fbm(X[c] / 9, Z[c] / 9, seed + 951, 2))) continue; set(c, f[c] + 1, k[r.integers(3)]); if (hh < -4 && r.random() < .3) set(c, f[c] + 2, k[r.integers(3)]); }
        scatter(KELP, d, Opt.o().where(where).sea().height(1, 4));
    }
    /** A chest with a lantern beside it, both on solid ground. */
    void loot(double x, int y, double z, String tier) { for (int i = 0; i < 2; i++) for (int k = 1; k < 3; k++) { int t = Mat.kind(get(cell(x + i, z), y + sea - k) & 255); if (t != 1 && t != 3) put(x + i, y - k, z, ANDESITE); } drop(cell(x, z), y + sea + 1); chest(x, y, z, tier); built(() -> put(x + 1, y, z, LANTERN)); }

    /** Six-sided prism with a pointed end, growing from p along d; its faces take turns through the materials. */
    void crystal(double px, double py, double pz, double dx, double dy, double dz, double L, double R, Mat[] mats) {
        double l = Math.sqrt(dx * dx + dy * dy + dz * dz), a = dx / l, b = dy / l, c = dz / l, ex = b * .2 - c, ey = c * .3 - a * .2, ez = a - b * .3; l = Math.sqrt(ex * ex + ey * ey + ez * ez); ex /= l; ey /= l; ez /= l; double gx = b * ez - c * ey, gy = c * ex - a * ez, gz = a * ey - b * ex;
        double q = R + 2; int i0 = Math.max(0, (int) (Math.min(pz, pz + c * L) - q + nz / 2.)), i1 = Math.min(nz, (int) (Math.max(pz, pz + c * L) + q + nz / 2.) + 1), j0 = Math.max(0, (int) (Math.min(px, px + a * L) - q + nx / 2.)), j1 = Math.min(nx, (int) (Math.max(px, px + a * L) + q + nx / 2.) + 1), k0 = Math.max(1, (int) (Math.min(py, py + b * L) - q + sea)), k1 = Math.min(ny, (int) (Math.max(py, py + b * L) + q + sea) + 1);
        for (int i = i0; i < i1; i++) for (int j = j0; j < j1; j++) for (int k = k0; k < k1; k++) {
            double x = j - nx / 2. + .5 - px, y = k - sea + .5 - py, z = i - nz / 2. + .5 - pz, t = x * a + y * b + z * c; if (t <= -1 || t >= L) continue; double A = x * ex + y * ey + z * ez, B = x * gx + y * gy + z * gz, rad = Math.min(R, (L - t) / 1.5); if (rad <= 0 || A * A + B * B > 1.4 * rad * rad) continue;
            double an = Math.atan2(B, A) + Math.PI; if (hypot(A, B) * Math.cos(mod(an, TAU / 6) - TAU / 12) < rad) set(i * nx + j, k, mats[mod((int) Math.floor(an / TAU * 6), 6) % mats.length]); }
    }

    // ---------------------------------------------------------------- what the game needs: coasts, sure footing, caches, sites
    /** Rocky points and small coves along the shore instead of one even ring of sand. Call before streams and trails; the places named in keep stay as they are. */
    void coast(double[] h, double strength, double[]... keep) {
        double[] d = sdist(mask((x, z, c) -> h[c] > .5));
        edit(h, (v, x, z, c) -> {
            if (d[c] < -8 || d[c] > 17) return v; double n = bays(x, z), k = strength; for (double[] p : keep) k *= sm(10, 24, hypot(x - p[0], z - p[1])); double b = sm(.06, .30, n) * k, e = sm(.08, .34, -n) * k, t = d[c] + 1.6 * fbm(x / 6, z / 6, seed + 932, 2);
            if (b > .05 && t > -5 * b) v = Math.max(v, (1.6 + 6.5 * b) * sm(12, 5, t) * (.8 + .35 * fbm(x / 5, z / 5, seed + 934, 2))); if (e > .05) v = Math.min(v, v + (Math.min(v, .3 + (t - 8 * e) * .42) - v) * sm(.05, .3, e)); return v; });
    }
    /** The noise coast() and shore() share: above 0 rocky, below 0 sandy. */
    double bays(double x, double z) { return fbm(x / 23, z / 23, seed + 931, 3); }
    /** Breaks up the sand after skin(): turf and shingle down to the water in places, dunes further up in others. */
    void shore(Mat turf, Mat sand, Mat shingle) {
        int[] f = floor(); double[] rel = relief(f, 3); for (int c = 0; c < n2; c++) { int hh = f[c] - sea + 1; if (hh < 0 || hh > 4) continue; double n = bays(X[c], Z[c]), k = fbm(X[c] / 9, Z[c] / 9, seed + 933, 3); boolean s = is(c, f[c], sand); if (s && k > .16) set(c, f[c], shingle); else if (s && hh >= 1 && n + .5 * k > .04) set(c, f[c], turf); else if (hh > 2 && rel[c] < 3 && n + .4 * k < -.06 && is(c, f[c], turf)) set(c, f[c], sand); }
    }
    /** Makes a route surely walkable in the finished rock: solid tread, head room above it. pts = (x, z, height of the feet) with no step steeper than about 1 in 1. */
    void tread(double[][] pts, double w, Mat m, int head) { treads(w, m, head, pts); }
    /** Every tread so far, for the tools that look for breaks. */
    public final List<double[][]> laid = new ArrayList<>();
    /** Several routes that meet: laid in one go, so that none becomes the roof of another. */
    void treads(double w, Mat m, int head, double[][]... routes) {
        laid.addAll(Arrays.asList(routes));
        List<double[]> p = new ArrayList<>(); for (double[][] q : routes) p.addAll(Arrays.asList(dense(q, .5))); double[] best = full(n2, 1e9); int[] y = new int[n2]; int R = (int) (w / 2) + 1;
        for (double[] q : p) { int i = (int) Math.floor(q[1] + nz / 2.), j = (int) Math.floor(q[0] + nx / 2.); for (int a = Math.max(1, i - R); a <= Math.min(nz - 2, i + R); a++) for (int b = Math.max(1, j - R); b <= Math.min(nx - 2, j + R); b++) { int c = a * nx + b; double d = hypot(X[c] - q[0], Z[c] - q[1]); if (d < best[c]) { best[c] = d; y[c] = clip((int) Math.rint(q[2]) + sea, 3, ny - head - 1); } } }
        for (int c = 0; c < n2; c++) if (best[c] < w / 2) {
            for (int k = y[c]; k < y[c] + head; k++) { int t = Mat.kind(get(c, k) & 255); if (t != 0 && t != 2) drop(c, k); }
            for (int k = y[c] - 1; k > y[c] - 4; k--) { int t = Mat.kind(get(c, k) & 255); if (t == 2 && k < sea) break; if (t != 1 && t != 3 || tag[c * ny + k] == WILD) { blocks.remove(c * ny + k); set(c, k, m); } }
            int k = Mat.kind(get(c, y[c] - 1) & 255); if (k == 1 || k == 3) tag[c * ny + y[c] - 1] = BUILT; } // nothing of the pack grows on a route
    }
    /** Takes steps steeper than 0.8 out of a route; the end keeps its height, what comes before gives way. */
    static double[][] ease(double[][] p) { double[][] q = dense(p, 1); for (int i = q.length - 2; i >= 0; i--) { double d = .8 * hypot(q[i][0] - q[i + 1][0], q[i][1] - q[i + 1][1]); q[i][2] = clip(q[i][2], q[i + 1][2] - d, q[i + 1][2] + d); } return q; }
    /** Treads for a trail across open ground: only its dry part, as (x, z, height) points. */
    static double[][] dry(double[][] p) { int i = 0; while (i < p.length - 2 && p[i][2] < 1) i++; return Arrays.copyOfRange(p, i, p.length); }
    /** Takes a block away, back to water below the sea. */
    void drop(int c, int y) { blocks.remove(c * ny + y); set(c, y, y < sea ? fluid : AIR); }
    /** An exact state for a block that is already there; its material stays for the preview. */
    void state(int c, int y, String s) { blocks.put(c * ny + y, s); }

    /** floor() without the trees of the preview. */
    int[] earth() { int[] f = floor(); for (int c = 0; c < n2; c++) while (f[c] > 0 && (tag[c * ny + f[c]] == WILD || (Mat.kind(get(c, f[c]) & 255) & 1) == 0)) f[c]--; return f; }
    /** Nearest shore to a point a raft can come in to: low open ground that one can sail to within ten blocks of. */
    double[] beach(double x, double z) {
        int[] f = earth(); boolean[] sail = Check.sail(this, 7, 9); double[] far = edt((a, b, c) -> !sail[c]), rel = relief(f, 3); double best = 1e9; double[] o = {x, z}; for (int c = 0; c < n2; c++) { int hh = f[c] - sea + 1; if (hh < 1 || hh > 3 || far[c] > 10 || rel[c] > 2 || tag[c * ny + f[c]] == WILD || get(c, f[c] + 1) != 0) continue; double d = hypot(X[c] - x, Z[c] - z); if (d < best) { best = d; o = new double[]{X[c], Z[c]}; } } return o;
    }
    /** Lowest standing room at a point, looking up from a height above the sea: the floor of a cave. */
    int under(double x, double z, int y) { int c = cell(x, z); y += sea; while (y > 1) { int t = Mat.kind(get(c, y - 1) & 255); if (t == 1 || t == 3 || t == 2) break; y--; } return y - sea; }
    /** Joins a beach to the first point of a route it can climb to, so that no chance ledge is needed. Returns the beach. */
    double[] approach(double[] b, double[][] route, Mat m) {
        double y = at(b[0], b[1]); for (double[] q : route) { double d = hypot(q[0] - b[0], q[1] - b[1]); if (Math.abs(q[2] - y) <= .72 * d) { tread(new double[][]{{b[0], b[1], y}, q}, 2.4, m, 4); break; } if (d < 2) break; } return b;
    }
    double[] land; private BitSet walked;
    /** Declares the landing and works out everything a player can walk to from it. Call when the island is finished. */
    void arrive(double[] p, double r) { rim(); pits(90, (x, z, c) -> hypot(x - p[0], z - p[1]) < r + 4); land = p; landing(p[0], p[1], r); mustSail("open sea to the landing", p[0], p[1], 13); walked = roam(); for (int k = 0; k < 5 && exits(k * 4); k++); exits(-1); }
    /** Always clear of the edge of the grid. */
    @Override public void raft(double x, double z) { super.raft(clip(x, 9 - nx / 2., nx / 2. - 9), clip(z, 9 - nz / 2., nz / 2. - 9)); }
    /**
     * Digs a few steps out of every hollow and pool one can drop into and not leave again: at most twelve a round, the largest first, and never through a building. Several rounds, for a hollow
     * can have ledges of its own. False when there was none left.
     */
    private boolean exits(int least) {
        List<int[]> holes = new ArrayList<>(); BitSet trap = (BitSet) got.clone(); trap.andNot(walked); int[] D = {1, -1, nx, -nx};
        for (int i = trap.nextSetBit(0); i >= 0; i = trap.nextSetBit(i + 1)) { List<Integer> q = new ArrayList<>(List.of(i)); trap.clear(i); boolean out = false; int wet = 0; for (int a = 0; a < q.size(); a++) { int k = q.get(a); if (v[k - 1] == fluid.id) wet++;
                for (int t = 0; t < 2; t++) { String b = blocks.get(k + t); out |= v[k + t] == VINE.id || b != null && (b.contains("ladder") || b.contains("vine")); } for (int d : D) for (int t = -3; t <= 3; t++) { int e = k + d * ny + t; if (e >= 0 && e < v.length && trap.get(e)) { trap.clear(e); q.add(e); } } }
            if (!out && q.size() >= (wet * 2 > q.size() ? 40 : 20)) holes.add(q.stream().mapToInt(Integer::intValue).toArray()); }
        holes.sort((a, b) -> b.length - a.length); boolean dug = false; for (int[] h : holes.subList(0, Math.min(12, holes.size()))) {
            int best = 24, at = -1, to = -1; for (int j = 0; j < h.length; j += Math.max(1, h.length / 80)) { int c = h[j] / ny, y = h[j] % ny; if (y < sea) continue; for (int r = Math.max(2, least > 4 ? 2 : least); least >= 0 && r < best; r++) for (int d = 0; d < 8 && r < best; d++) { int x = c % nx + (int) Math.round(r * Math.cos(d * TAU / 8)), z = c / nx + (int) Math.round(r * Math.sin(d * TAU / 8)); if (x < 3 || z < 3 || x >= nx - 3 || z >= nz - 3) continue; for (int t = (int) (.7 * r); t >= -.7 * r; t--) { int e = (z * nx + x) * ny + y + t; if (y + t >= sea && y + t < ny - 4 && walked.get(e) && wild(h[j], e, r, least > 4)) { best = r; at = h[j]; to = e; break; } } } }
            if (least < 0) { stop(h); continue; }
            if (at < 0) continue; int c = at / ny, y = at % ny, e = to / ny; Mat m = Mat.of(get(c, y - 1) & 255); tread(new double[][]{{X[e], Z[e], to % ny - sea}, {X[c], Z[c], y - sea}}, 2.4, m == null || Mat.kind(m.id & 255) != 1 ? STONE : m, 3); dug = true; }
        if (dug) walked = roam(); return dug;
    }
    /** Fills a hollow no stair leads out of with the rock of its floor, unless somebody keeps something in it. */
    private void stop(int[] h) {
        for (Anchor a : anchors) for (int k : h) if (Math.abs(X[k / ny] - a.x()) < 3 && Math.abs(Z[k / ny] - a.z()) < 3 && Math.abs(k % ny - sea - a.y()) < 5) return;
        for (int k : h) { int c = k / ny, y = k % ny, top = y; if (v[k - 1] == fluid.id) return; while (top < y + 5 && free(c, top) && !blocks.containsKey(c * ny + top)) top++; boolean way = false; for (int t = y - 3; t <= top + 1; t++) for (int d : new int[]{0, 1, -1, nx, -nx}) way |= walked.get((c + d) * ny + t); if (way) continue; Mat m = Mat.of(get(c, y - 1) & 255); if (m == null || Mat.kind(m.id & 255) != 1) m = STONE; for (int t = y; t < top; t++) set(c, t, m); }
    }
    /** No masonry, no way and no lava on the straight line between two places. Bold: dressed ground may go, named blocks not. */
    private boolean wild(int a, int b, int r, boolean bold) { int ca = a / ny, cb = b / ny; for (int k = 1; k < r; k++) { double t = k / (double) r; int c = (int) Math.rint(ca / nx + t * (cb / nx - ca / nx)) * nx + (int) Math.rint(ca % nx + t * (cb % nx - ca % nx)), y = (int) Math.rint(a % ny + t * (b % ny - a % ny)); for (int s = -1; s <= 1; s++) for (int d : new int[]{0, 1, nx}) { int i = (c + s * d) * ny + y; for (int q = -2; q < 4; q++) if (i + q > 0 && i + q < v.length && (tag[i + q] == BUILT && !bold || v[i + q] == LAVA.id || blocks.containsKey(i + q))) return false; } } return true; }
    /** What talus and tools left standing at the very edge of the grid goes. */
    private void rim() { for (int c = 0; c < n2; c++) if (Math.min(Math.min(c % nx, nx - 1 - c % nx), Math.min(c / nx, nz - 1 - c / nx)) < 6) for (int y = sea - 2; y < ny; y++) if (v[c * ny + y] != 0 && v[c * ny + y] != fluid.id) { set(c, y, y < sea ? fluid : AIR); blocks.remove(c * ny + y); } }
    /** Where a player gets to from the landing and back again: no ledge one can only jump down to. */
    private BitSet got; // where one gets to, back or not
    private BitSet roam() {
        BitSet w = Check.walk(this, land[0], land[1], 5), a = spread(w, false), b = spread(w, true); got = (BitSet) a.clone(); a.and(b); return a;
    }
    /** Cells one gets to from the landing, or, turned round, from which one gets to it: with the rules of the strict audit. */
    private BitSet spread(BitSet w, boolean back) {
        BitSet o = new BitSet(w.size()); ArrayDeque<Integer> q = new ArrayDeque<>(); int y0 = at(land[0], land[1]) + sea; for (int c = 0; c < n2; c++) if (hypot(X[c] - land[0], Z[c] - land[1]) <= 5) for (int y = Math.max(1, y0 - 3); y <= y0 + 3; y++) if (w.get(c * ny + y) && !o.get(c * ny + y)) { o.set(c * ny + y); q.add(c * ny + y); }
        while (!q.isEmpty()) { int i = q.poll(), c = i / ny, y = i % ny, x = c % nx; for (int d = 0; d < 4; d++) { int e = c + DX[d] + DZ[d] * nx; if (x + DX[d] < 0 || x + DX[d] >= nx || e < 0 || e >= n2) continue; for (int t = -3; t <= 3; t++) { int v = y + t, j = e * ny + v; if (v < 1 || v > ny - 2 || (back ? t < -1 : t > 1) || !w.get(j) || o.get(j) || !(back ? steps(e, v, c, y) : steps(c, y, e, v))) continue; o.set(j); q.add(j); } } } return o;
    }
    /** From feet at y in column c to feet at v in column e: head room over the higher side, and out of the water only over a stair, a slab or a shore level with it. */
    private boolean steps(int c, int y, int e, int v) {
        if (v == y + 1) { if (firmAt(c, y + 2)) return false; if (v(c, y - 1) == fluid.id) { String s = blocks.get(e * ny + y); return s != null && (s.contains("_stairs") || s.contains("_slab") && !s.contains("type=double") && !s.contains("type=top")); } }
        for (int k = v + 2; k < y + 2; k++) if (firmAt(e, k)) return false; return true;
    }
    private int v(int c, int y) { return v[c * ny + y]; }
    private boolean firmAt(int c, int y) { return y > 0 && y < ny && hard(c, y) && tag[c * ny + y] != WILD; }
    /** Digs or lays a short way from the nearest reachable ground to a place that must not be cut off. */
    void link(double x, double y, double z, double min, Mat m) {
        double best = 1e9; double[] o = null; for (int c = 0; c < n2; c++) { double d = hypot(X[c] - x, Z[c] - z); if (d < min || d >= best) continue; int t = (int) (.72 * d); for (int k = Math.max(sea, (int) y + sea - t); k <= Math.min(ny - 5, (int) y + sea + t); k++) if (walked.get(c * ny + k)) { best = d; o = new double[]{X[c], Z[c], k - sea}; break; } }
        if (o != null) tread(new double[][]{o, {x, z, y}}, 2.4, m, 3);
    }
    /** Makes sure of the way to each of these points (x, z, height): where one is cut off, a short climb is dug to it from the nearest ground a player gets to. */
    void join(Mat m, double[]... to) {
        for (double[] p : to) for (int min = 0; min < 28; min += 7) { boolean ok = false; int c = cell(p[0], p[1]), y = (int) Math.rint(p[2]) + sea; for (int d = -1; d <= 1; d++) ok |= walked.get(c * ny + y + d); if (ok) break; link(p[0], p[2], p[1], min, m); walked = roam(); }
    }
    /** Route to a place, reached within r blocks. For building ground r is its edge: something may stand on the middle. */
    /** Route to a chest or room at (x, y, z); reached means within r blocks of it. */
    void route(String name, double x, double y, double z, double r) { mustWalk(name, land[0], land[1], x, y, z, r); }
    void route(String name, double[] p, double r) { mustWalk(name, land[0], land[1], p[0], p[1], r); }
    /** Sets a chest among broken posts on the nearest level, dry ground to a point that can be walked to. Quietly does nothing when there is none within r. */
    boolean cache(String tier, double[] p, double r, Mat post, Mat pad) {
        int[] f = earth(); double[] rel = relief(f, 3); int at = -1; boolean wide = false; double best = r;
        for (int c = 0; c < n2; c++) { double d = hypot(X[c] - p[0], Z[c] - p[1]); int y = f[c] + 1, x = c % nx, z = c / nx; if (d >= best || y <= sea || x < 3 || z < 3 || x >= nx - 3 || z >= nz - 3 || rel[c] > 1 || !walked.get(c * ny + y) || tag[c * ny + f[c]] == WILD || is(c, f[c], PATH)) continue; boolean ok = true; for (Anchor a : anchors) if (a.kind().equals(Anchor.CHEST) && hypot(a.x() - X[c], a.z() - Z[c]) < 18 || a.kind().equals(Anchor.LANDING) && hypot(a.x() - X[c], a.z() - Z[c]) < a.r() + 2) { ok = false; break; } int side = 0; for (int t = 0; t < 4; t++) for (int q = -1; q <= 1; q++) if (walked.get((c + 2 * (DX[t] + DZ[t] * nx)) * ny + y + q)) { side++; break; } /* the posts at its corners must not close a ledge */ if (ok && side > 2) { best = d; at = c; wide = side == 4; } }
        if (at < 0) return false; int y0 = f[at] + 1; int[] tall = {3, 2, 2, 0}; int turn = extra.integers(4);
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) { int c = at + dz * nx + dx; if (Math.abs(dx) + Math.abs(dz) == 4) { int e = tall[((dz > 0 ? 2 : 0) + (dx > 0 ? 1 : 0) + turn) % 4], g = f[c]; if (wide && Math.abs(g + 1 - y0) <= 2 && !blocks.containsKey(c * ny + g)) for (int k = 0; k < e && (free(c, g + 1 + k) || tag[c * ny + g + 1 + k] == WILD); k++) { int y = g + 1 + k; built(() -> set(c, y, post)); } } else if (Math.abs(dx) < 2 && Math.abs(dz) < 2) { int g = f[c]; if (g >= sea && Math.abs(g + 1 - y0) <= 1) { built(() -> set(c, g, pad)); for (int k = g + 1; k < g + 4; k++) if (get(c, k) != 0) drop(c, k); } } }
        double x = X[at], z = Z[at]; chest(x, y0 - sea, z, tier); int lc = cell(x + 1, z), ly = Math.abs(f[lc] + 1 - y0) <= 1 ? f[lc] + 1 : floor(lc) + 1; drop(lc, ly); built(() -> set(lc, ly, LANTERN)); route(tier + " cache", x, y0 - sea, z, 2.5); return true;
    }

    /** Offers the roomiest level place near a point to the pack's buildings, beside the path rather than on it; nothing below 8 blocks. */
    void plot(double[] p) { int[] f = earth(); boolean[] no = taken(f); int best = 7; double[] at = null; for (int a = -16; a <= 16; a += 2) for (int b = -16; b <= 16; b += 2) if (inside(p[0] + a, p[1] + b)) { int r = room(f, cell(p[0] + a, p[1] + b), no); if (r > best) { best = r; at = new double[]{p[0] + a, p[1] + b}; } } if (at != null) site(at[0], at[1], best); }
    /** Looks for up to k more of them away from protected boxes and each other. */
    void plots(int k) { plots(k, 6, 11); if (anchors.stream().noneMatch(a -> a.kind().equals(Anchor.SITE))) plots(1, 3, 8); }
    private void plots(int k, int step, int least) {
        int[] f = earth(); boolean[] no = taken(f); List<int[]> l = new ArrayList<>(); for (int z = 12; z < nz - 12; z += step) for (int x = 12; x < nx - 12; x += step) { int c = z * nx + x, h = f[c] - sea + 1; if (h < 3 || h > 75 || barred(X[c], Z[c], h, 10)) continue; int r = room(f, c, no); if (r >= least) l.add(new int[]{c, r}); }
        l.sort((a, b) -> a[1] != b[1] ? b[1] - a[1] : a[0] - b[0]); for (int[] q : l) { if (k == 0) return; boolean ok = true; for (Anchor a : anchors) { double d = hypot(a.x() - X[q[0]], a.z() - Z[q[0]]); if (a.kind().equals(Anchor.SITE) && d < 20 + a.r() + q[1] || a.kind().equals(Anchor.CHEST) && d < 12 || a.kind().equals(Anchor.LANDING) && d < 16) { ok = false; break; } } if (ok) { site(X[q[0]], Z[q[0]], q[1]); k--; } }
    }
    private boolean barred(double x, double z, double y, double m) { for (double[] b : boxes) if (x > b[0] - m && x < b[3] + m && z > b[2] - m && z < b[5] + m && y > b[1] - 6 && y < b[4] + 6) return true; return false; }
    /** Ground that is already something: paths, pools, fields, streams, treads and masonry. */
    private boolean[] taken(int[] f) { boolean[] b = new boolean[n2]; for (int c = 0; c < n2; c++) { int i = c * ny + f[c]; b[c] = f[c] >= sea && (tag[i] == BUILT || Mat.of(v[i]).use == 'B' || get(c, f[c] + 1) == WATER.id || get(c, f[c] + 1) == LAVA.id || blocks.containsKey(i)); } return b; }
    private int room(int[] f, int c, boolean[] no) { int g = f[c]; if (no[c]) return 0; for (int q = 3; q <= 30; q += 3) for (int a = 0; a < 16; a++) { double x = X[c] + q * Math.cos(a * TAU / 16), z = Z[c] + q * Math.sin(a * TAU / 16); if (!inside(x, z)) return q - 3; int e = f[cell(x, z)]; if (e < sea || no[cell(x, z)] || Math.abs(e - g) > 2 + q * .1) return q - 3; } return 30; }
    /** Protects everything within r of a point, from y0 to y1. */
    void keep(double[] p, double r, double y0, double y1) { protect(p[0] - r, y0, p[1] - r, p[0] + r, y1, p[1] + r); }
    /** A burnt or drowned trunk without leaves. */
    void snag(double x, double z, Mat m) { int c = cell(x, z), g = floor(c), t = extra.integers(3, 8); if (g < sea || Mat.kind(get(c, g) & 255) != 1) return; for (int i = 0; i < t; i++) set(c, g + 1 + i, m); int d = extra.integers(4), e = c + (d == 0 ? 1 : d == 1 ? -1 : d == 2 ? nx : -nx), y = g + 1 + t * 2 / 3; if (t > 4 && free(e, y)) { block(e, y, "minecraft:" + (m == LOG_DARK ? "dark_oak" : "oak") + "_log[axis=" + (d < 2 ? "x" : "z") + "]", m); if (free(e, y + 1)) set(e, y + 1, m); } }

    // ---------------------------------------------------------------- picture
    /** Camera from direction t (radians), turned by off degrees; the zoom of the Python picture. */
    void cam(double t, double off, double pitch, String light, double zoom, double atY) { yaw = Math.toDegrees(t) - 90 + off; this.pitch = pitch; this.light = light; this.zoom = zoom * (nx + nz) * .61 / (1.29 * Math.max(nx, nz)); this.atY = atY; }
    void label(double[] p, String t) { label(p[0], p[1], t); }

    // ---------------------------------------------------------------- 2.1: the owner's plan, coasts and exact blocks
    /** Height by a table: x0, y0, x1, y1 ... */
    static double pw(double v, double... t) { if (v <= t[0]) return t[1]; for (int i = 2; i < t.length; i += 2) if (v <= t[i]) return t[i - 1] + (t[i + 1] - t[i - 1]) * (v - t[i - 2]) / (t[i] - t[i - 2]); return t[t.length - 1]; }
    /** Sea floor from the distance to the shore: a shallow shelf, a drop, the deep. */
    double sea(double d, double x, double z) { double w = 2.5 * fbm(x / 21, z / 21, seed + 940, 2); return Math.max(-sea + 1, pw(d + w, 0, -.6, 5, -1.8, 12, -3.2, 17, -6, 26, -10, 40, -20, 54, -sea + 1)); }
    /** Where a ray from a point meets the shore. */
    double shore(double[] relief, double[] from, double t) { double k = 4; while (k < nx && inside(from[0] + Math.cos(t) * k, from[1] + Math.sin(t) * k) && relief[cell(from[0] + Math.cos(t) * k, from[1] + Math.sin(t) * k)] > 0) k++; return k; }
    static double[] off(double[] o, double t, double r) { return new double[]{o[0] + Math.cos(t) * r, o[1] + Math.sin(t) * r}; }
    static double dir(double[] a, double[] b) { return Math.atan2(b[1] - a[1], b[0] - a[0]); }
    static double gap(double[] a, double[] b) { return hypot(a[0] - b[0], a[1] - b[1]); }
    static double[] mid(double[] a, double[] b, double t) { return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t}; }
    /** Whether something at (c, raw y) can carry. */
    boolean hard(int c, int y) { int m = get(c, y) & 255, k = Mat.kind(m); return (k == 1 || k == 3) && m != LAVA.id; }
    boolean free(int c, int y) { return Mat.kind(get(c, y) & 255) == 0; }
    /** An exact block where there is air or water, or rock to replace. */
    void lay(int c, int y, String state, Mat m) { if (y > 0 && y < ny) { block(c, y, "minecraft:" + state, m); } }
    /** A parapet along both sides of a way: solid blocks, a cap slab on every other one, only where the ground falls away. */
    void parapet(double[][] way, double half, String full, String slab, Mat m, Test where) {
        Line l = seg(way); int[] f = earth(); for (int c = 0; c < n2; c++) { double d = l.d()[c]; if (d < half || d >= half + 1.05 || !where.at(X[c], Z[c], c)) continue; int y = sea + (int) Math.rint(Grid.along(l.t()[c], heights(way))), g = f[c]; if (g < y - 5 || g > y) continue; int x = c % nx, z = c / nx; for (int k = g + 1; k <= y; k++) lay(c, k, full, m); if ((x + z) % 3 == 0) lay(c, y + 1, slab + "[type=bottom]", m); }
    }
    static double[] heights(double[][] way) { double[] h = new double[way.length]; for (int i = 0; i < h.length; i++) h[i] = way[i][2]; return h; }
    /** A lantern on a short post of rock and fence beside a way. */
    void post(double x, double z, String wood, Mat m) { int c = cell(x, z), g = earth()[c]; if (g < sea || !free(c, g + 1) || !free(c, g + 2) || !free(c, g + 3)) return; built(() -> { lay(c, g + 1, wood + "_fence", m); lay(c, g + 2, "lantern[hanging=false]", LANTERN); }); }
    /** Camera for view.py, from the labels "eye: name" and "aim: name". */
    void shot(String name, double[] eye, double ey, double[] aim, double ay) { label(eye[0], eye[1], "eye: " + name, (int) Math.rint(ey)); label(aim[0], aim[1], "aim: " + name, (int) Math.rint(ay)); }
    /** Takes away every crumb of rock that no chain of touching faces joins to the ground: what tools left hanging. Lava closes over it, elsewhere air or water. */
    int sweep(int most) {
        BitSet held = new BitSet(n2 * ny); ArrayDeque<Integer> q = new ArrayDeque<>(); for (int c = 0; c < n2; c++) for (int y = 0; y < 2; y++) if (hard(c, y)) { held.set(c * ny + y); q.add(c * ny + y); } spread(q, held); int gone = 0;
        for (int c = 0; c < n2; c++) for (int y = 2; y < ny; y++) { int k = c * ny + y; if (held.get(k) || !hard(c, y) || tag[k] == WILD || !firm(c, y)) continue; BitSet part = new BitSet(); ArrayDeque<Integer> p = new ArrayDeque<>(List.of(k)); part.set(k); spread(p, part); held.or(part); if (part.cardinality() > most) continue;
            for (int j = part.nextSetBit(0); j >= 0; j = part.nextSetBit(j + 1)) { int e = j / ny, v = j % ny; boolean hot = false; for (int d : new int[]{1, -1, nx, -nx}) hot |= e + d >= 0 && e + d < n2 && is(e + d, v, LAVA); blocks.remove(j); set(e, v, hot ? LAVA : v < sea ? fluid : AIR); gone++; } }
        for (int j : new ArrayList<>(blocks.keySet())) { String s = blocks.get(j); if (!s.startsWith("minecraft:vine[")) continue; int c = j / ny, y = j % ny, e = s.contains("west=true") ? c - 1 : s.contains("east=true") ? c + 1 : s.contains("north=true") ? c - nx : c + nx; if (!hard(e, y) || tag[e * ny + y] == WILD || part(blocks.getOrDefault(e * ny + y, ""))) { blocks.remove(j); set(c, y, y < sea ? fluid : AIR); } } // vines whose wall is gone
        for (int j : new TreeSet<>(blocks.keySet())) { String s = blocks.get(j); int y = j % ny; if (y == 0 || !s.contains("dead_bush") && !s.contains("sugar_cane") && !s.contains(":fern") && !s.contains("cactus") && !s.contains("dripleaf") && !s.contains("facing=up,waterlogged=false")) continue; String u = blocks.getOrDefault(j - 1, ""); if ((!hard(j / ny, y - 1) || tag[j - 1] == WILD) && !(s.contains("sugar_cane") && u.contains("sugar_cane"))) { blocks.remove(j); set(j / ny, y, y < sea ? fluid : AIR); } } // plants whose ground is gone
        return gone;
    }
    private boolean bare(int c, int y) { return free(c, y) || tag[c * ny + y] == WILD; }
    /** Fills small dry pits nobody would walk out of: hollows of up to most columns that lie two blocks or more under their lowest way out. Places in keep stay open. */
    void pits(int most, Test keep) {
        int[] f = earth(); boolean[] seen = new boolean[n2]; int[] D = {1, -1, nx, -nx}; for (int c = nx + 1; c < n2 - nx - 1; c++) {
            if (seen[c] || f[c] < sea || !bare(c, f[c] + 1) || keep.at(X[c], Z[c], c)) continue; boolean low = false; for (int d : D) low |= f[c + d] >= f[c] + 2; if (!low) continue;
            // raise the water step by step: the last level at which it still stays among a few columns is the rim
            int rim = 0; Set<Integer> pit = new HashSet<>(List.of(c)); ArrayDeque<Integer> g; int up = f[c]; for (int step = 1; step < 60; step++) { Set<Integer> a = new HashSet<>(List.of(c)); g = new ArrayDeque<>(List.of(c)); boolean out = false; while (!g.isEmpty() && !out) { int k = g.poll(); for (int d : D) { int e = k + d; if (e < 0 || e >= n2 || f[e] > f[c] + step - 1 || !a.add(e)) continue; g.add(e); if (a.size() > most || f[e] < f[c]) { out = true; break; } } } if (out) break; pit = a; up = f[c] + step; rim = step; }
            if (rim < 2) continue; boolean dry = true; for (int k : pit) { seen[k] = true; dry &= bare(k, f[k] + 1) && !keep.at(X[k], Z[k], k) && tag[k * ny + f[k]] != BUILT && !blocks.containsKey(k * ny + f[k]); for (int d : D) if (!pit.contains(k + d)) { dry &= tag[(k + d) * ny + f[k + d]] != BUILT; for (int y = f[k] + 1; y < up; y++) dry &= hard(k + d, y); } } if (!dry) continue; // a hole in the side is a way out: caves, grottoes
            for (int k : pit) { Mat m = Mat.of(get(k, f[k]) & 255); for (int y = f[k]; y < up - 1; y++) set(k, y, y > up - 4 ? DIRT : m == null ? STONE : m); boolean turf = SOIL[m.ordinal()]; if (!turf) for (int y = f[k]; y < up - 1; y++) set(k, y, m); set(k, up - 1, m); f[k] = up - 1; } }
    }
    /** A block with less than a whole face: nothing to hang a vine on. */
    private static boolean part(String s) { return s.indexOf('[') >= 0 && !s.contains("axis=") || s.contains("_fence") || s.contains("_slab") || s.contains("_wall") || s.contains("_stairs"); }
    /** Cuts necks: slices of rock of at most least blocks that carry something three times as wide. A sweep then takes what stood on them. */
    void necks(int least, int from, Test where) {
        for (int y = ny - 6; y >= sea + from; y--) { BitSet seen = new BitSet(n2); for (int c = nx + 1; c < n2 - nx - 1; c++) {
            if (seen.get(c) || !hard(c, y) || tag[c * ny + y] == BUILT || !where.at(X[c], Z[c], c)) continue; List<Integer> a = slice(c, y, least * 3, seen); if (a.size() > least) continue; boolean wide = false; for (int k : a) for (int t = 1; t < 4 && !wide && hard(k, y + t); t++) wide = slice(k, y + t, least * 3, null).size() >= least * 3; if (wide) for (int k : a) set(k, y, AIR); } }
    }
    private List<Integer> slice(int c, int y, int most, BitSet seen) { List<Integer> q = new ArrayList<>(List.of(c)); Set<Integer> in = new HashSet<>(q); for (int i = 0; i < q.size(); i++) for (int d = 0; d < 4; d++) { int e = q.get(i) + DX[d] + DZ[d] * nx; if (e >= 0 && e < n2 && hard(e, y) && in.add(e)) q.add(e); if (q.size() >= most && seen == null) return q; } if (seen != null) for (int e : q) seen.set(e); return q; }
    /** Takes away thin lips of rock over a hollow: runs of fewer than least blocks with air under and over them. */
    void lips(int least, Test where) { for (int c = 0; c < n2; c++) if (where.at(X[c], Z[c], c)) for (int y = sea - 2; y < ny - 1; y++) if (hard(c, y) && !hard(c, y - 1)) { int e = y; while (e < ny && hard(c, e)) e++; if (e - y < least) for (int k = y; k < e; k++) set(c, k, k < sea ? fluid : AIR); y = e; } }
    /** Rock, wood and masonry, not lamps or leaves. */
    private boolean firm(int c, int y) { Mat m = Mat.of(get(c, y) & 255); return m != LANTERN && m != SHROOMLIGHT && !m.name().startsWith("LEAVES"); }
    private void spread(ArrayDeque<Integer> q, BitSet seen) { while (!q.isEmpty()) { int k = q.poll(), c = k / ny, y = k % ny, x = c % nx; for (int d = 0; d < 6; d++) { int e = d == 0 ? c + 1 : d == 1 ? c - 1 : d == 2 ? c + nx : d == 3 ? c - nx : c, v = d == 4 ? y + 1 : d == 5 ? y - 1 : y; if (e < 0 || e >= n2 || v < 0 || v >= ny || d == 0 && x == nx - 1 || d == 1 && x == 0) continue; int j = e * ny + v; if (!seen.get(j) && hard(e, v) && tag[j] != WILD && firm(e, v)) { seen.set(j); q.add(j); } } } }
    /** Joins the walls among the exact blocks to each other and to whole rock beside them. */
    void walls() {
        int[] D = {-nx, 1, nx, -1}; String[] N = {"north", "east", "south", "west"}; for (var e : new ArrayList<>(blocks.entrySet())) { String s = e.getValue(); if (!s.endsWith("_wall")) continue; int c = e.getKey() / ny, y = e.getKey() % ny; boolean[] on = new boolean[4]; StringBuilder o = new StringBuilder(s).append('[');
            for (int d = 0; d < 4; d++) { int q = c + D[d]; if (q < 0 || q >= n2) continue; String t = blocks.get(q * ny + y); on[d] = t == null ? hard(q, y) && Mat.kind(get(q, y) & 255) == 1 : t.contains("_wall") && !t.contains("banner"); o.append(N[d]).append('=').append(on[d] ? "low" : "none").append(','); }
            boolean post = !(on[0] && on[2] && !on[1] && !on[3] || on[1] && on[3] && !on[0] && !on[2]) || blocks.containsKey(e.getKey() + 1); blocks.put(e.getKey(), o.append("up=").append(post).append(']').toString()); }
    }
    /** Joins the fences among the exact blocks to each other and to whole blocks beside them. */
    void fences() {
        int[] D = {-nx, 1, nx, -1}; String[] N = {"north", "east", "south", "west"}; for (var e : new ArrayList<>(blocks.entrySet())) { String s = e.getValue(); int b = s.indexOf('['); String n = b < 0 ? s : s.substring(0, b); if (!n.endsWith("_fence")) continue; int c = e.getKey() / ny, y = e.getKey() % ny; StringBuilder o = new StringBuilder(n).append('[');
            for (int d = 0; d < 4; d++) { int q = c + D[d]; String t = q < 0 || q >= n2 ? "" : blocks.get(q * ny + y); boolean on = q >= 0 && q < n2 && (t == null ? hard(q, y) && Mat.kind(get(q, y) & 255) == 1 : t.contains("_fence") && !t.contains("gate") || !t.isEmpty() && t.indexOf('[') < 0 && hard(q, y)); o.append(d > 0 ? "," : "").append(N[d]).append('=').append(on); } blocks.put(e.getKey(), o.append(']').toString()); }
    }
}
