package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** The shared helpers of nether.py: lava islands seen from an approach direction (face). U runs toward the approach, W across. */
public class NetherKit extends Volume {
    /** Rock the skins may cover. */
    public static final Mat[] ROCK = {NETHERRACK, BLACKSTONE, BASALT, BRICK_RED, BRICK_NETHER, DEEPSLATE, TUFF, TERRACOTTA_BROWN, MUD, SOUL_SAND, WARPED_STEM, OBSIDIAN, BRICK_DEEP};
    /** Highest block above the lava a Nether island may use: the bedrock roof is at 127 and people need air under it. */
    public static final int TOP = 88;
    public double face; public int hand = 1; public double[] U, W;
    private final int nx1, nz1;

    public NetherKit(int n, int ny, long seed, int sea) { this(n, ny, seed, sea, LAVA, NETHERRACK); face = r.uniform(0, TAU); axes(); }
    protected NetherKit(int n, int ny, long seed, int sea, Mat fluid, Mat bed) { super(n, n, fluid == LAVA ? Math.min(ny, sea + TOP) : ny, seed, sea, fluid, bed); nx1 = nx - 1; nz1 = nz - 1; light = "nether"; }
    protected final void axes() { double a = Math.cos(face), b = Math.sin(face); U = field((x, z, c) -> x * a + z * b); W = field((x, z, c) -> -x * b + z * a); yaw = Math.toDegrees(Math.atan2(-Math.cos(face), Math.sin(face))); }

    // ---------------------------------------------------------------- axes
    public double[] xz(double u, double w, double a) { double p = Math.cos(a), q = Math.sin(a); return new double[]{u * p - w * q, u * q + w * p}; }
    public double[] xz(double u, double w) { return xz(u, w, face); }
    public double samp(double[] h, double x, double z) { return h[(int) clip(z + nz / 2., 0, nz1) * nx + (int) clip(x + nx / 2., 0, nx1)]; }
    public int at(double[] p) { return at(p[0], p[1]); }
    public static double[] p3(double[] p, double y) { return new double[]{p[0], p[1], y}; }
    public static double[] xyz(double[] p, double y) { return new double[]{p[0], y, p[1]}; }
    public void label(double[] p, String t) { label(p[0], p[1], t); }
    public void label(double[] p, String t, double y) { label(p[0], p[1], t, (int) y); }

    // ---------------------------------------------------------------- fields
    /** Jittered cells of about s blocks: centre x, centre z, random 0..1 and distance to the border of the cell. */
    public record Cells(double[] x, double[] z, double[] rd, double[] e) {}
    public Cells vor(double s, int k) {
        Cells o = new Cells(new double[n2], new double[n2], new double[n2], new double[n2]); long q = seed + k;
        for (int c = 0; c < n2; c++) {
            double gx = Math.floor(X[c] / s), gz = Math.floor(Z[c] / s), b1 = 1e9, b2 = 1e9, cx = 0, cz = 0; long ra = 0, rb = 0;
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) { long a = (long) gx + i, b = (long) gz + j; double px = (a + .15 + .7 * hash(a, b, q)) * s, pz = (b + .15 + .7 * hash(a, b, q + 50)) * s, d = hypot(X[c] - px, Z[c] - pz); if (d < b1) { b2 = b1; b1 = d; cx = px; cz = pz; ra = a; rb = b; } else b2 = Math.min(b2, d); }
            o.x[c] = cx; o.z[c] = cz; o.rd[c] = hash(ra, rb, q + 99); o.e[c] = b2 - b1;
        }
        return o;
    }
    public double[] soft(double[] a, double s) { return Grid.gauss(a, nx, nz, s, false); }
    /** Grades a walkable shelf into a height field along (x, z, y) points. */
    public double[] road(double[] h, double[][] pts, double w, double soft) {
        double[][] p = spline(pts, 6); double[] ys = new double[p.length]; for (int i = 0; i < ys.length; i++) ys[i] = p[i][2]; Near n = new Near();
        return edit(h, (v, x, z, c) -> { Grid.seg(x, z, p, n); double k = sm(w / 2 + soft, w / 2, n.d); return k == 0 ? v : v * (1 - k) + along(n.t, ys) * k; });
    }
    /** The same for points that are close together already, such as those of climb(). */
    public double[] road1(double[] h, double[][] p, double w, double soft) { double[] ys = new double[p.length]; for (int i = 0; i < ys.length; i++) ys[i] = p[i][2]; Near n = new Near(); return edit(h, (v, x, z, c) -> { Grid.seg(x, z, p, n); double k = sm(w / 2 + soft, w / 2, n.d); return k == 0 ? v : v * (1 - k) + along(n.t, ys) * k; }); }
    public double[] flat(double[] h, double x, double z, double R, double y, double soft) {
        return edit(h, (v, a, b, c) -> { double d = hypot(a - x, b - z) + R * .22 * fbm(a / 15, b / 15, seed + 41, 3), k = sm(R + soft, R, d); return k == 0 ? v : v * (1 - k) + (y + .5 * fbm(a / 14, b / 14, seed + 42, 2)) * k; });
    }
    /** A downhill course from (x, z), biased along angle a, ending in the sea. */
    public double[][] trace(double[] h, double x, double z, double a, int n, double step, double pull, double w) {
        double[] g = soft(h, 3), gx = gradX(g), gz = gradZ(g); List<double[]> p = new ArrayList<>(); p.add(new double[]{x, z}); double ca = Math.cos(a), sa = Math.sin(a), dx = ca, dz = sa;
        for (int i = 0; i < n; i++) {
            double sx = -samp(gx, x, z), sz = -samp(gz, x, z), l = hypot(sx, sz) + 1e-6, q = w * Math.sin(i / 3.1 + x), ex = sx / l + pull * (ca - sa * q) + dx * .7, ez = sz / l + pull * (sa + ca * q) + dz * .7;
            l = hypot(ex, ez); dx = ex / l; dz = ez / l; x += dx * step; z += dz * step; p.add(new double[]{x, z}); if (samp(h, x, z) < -3 || Math.abs(x) > nx / 2. - 4 || Math.abs(z) > nz / 2. - 4) break;
        }
        return p.toArray(double[][]::new);
    }
    /** (x, z, y) points without their height. */
    public static double[][] xy(double[][] p) { double[][] o = new double[p.length][]; for (int i = 0; i < o.length; i++) o[i] = new double[]{p[i][0], p[i][1]}; return o; }
    /** Grows a mask n times by its four neighbours (scipy's binary_dilation). */
    public boolean[] spread(boolean[] m, int n) { for (int q = 0; q < n; q++) { boolean[] o = m.clone(); for (int c = 0; c < n2; c++) if (m[c]) { int x = c % nx, z = c / nx; if (x > 0) o[c - 1] = true; if (x < nx1) o[c + 1] = true; if (z > 0) o[c - nx] = true; if (z < nz1) o[c + nx] = true; } m = o; } return m; }
    /** Every k-th point. */
    public static double[][] every(double[][] p, int k) { double[][] o = new double[(p.length + k - 1) / k][]; for (int i = 0; i < o.length; i++) o[i] = p[i * k]; return o; }

    /** Heights for a climb along (x, z) points: follows the ground, never downhill, and never steeper than grade blocks per block. Returns (x, z, y) every few blocks. */
    public double[][] climb(double[] h, double[][] pts, double y0, double y1, double grade) {
        double[][] p = spline(pts, 8); int n = p.length; double[] g = soft(h, 2), y = new double[n], at = new double[n]; for (int i = 1; i < n; i++) at[i] = at[i - 1] + hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]);
        for (int i = 0; i < n; i++) y[i] = clip(samp(g, p[i][0], p[i][1]), y0, y1); y[0] = y0; rising(y); y[n - 1] = y1; for (int i = 1; i < n; i++) y[i] = Math.min(y[i], y[i - 1] + grade * (at[i] - at[i - 1])); for (int i = n - 2; i >= 0; i--) y[i] = Math.max(y[i], y1 - grade * (at[n - 1] - at[i]));
        double[][] o = new double[n][]; for (int i = 0; i < n; i++) o[i] = new double[]{p[i][0], p[i][1], y[i]}; return o;
    }
    /** A way cut into or built onto the rock along (x, z, y) points, one block up at a time: surface at y, head room above, a footing below. Returns the points it ran along. */
    public void trail(double[][] pts, double w, Mat m, Mat under, int foot) {
        for (int i = 0; i + 1 < pts.length; i++) { double[] a = pts[i], b = pts[i + 1]; int k = Math.max(1, (int) Math.ceil(hypot(b[0] - a[0], b[1] - a[1]) * 2.5));
            for (int e = 0; e < k; e++) { double t = e / (double) k, x = a[0] + (b[0] - a[0]) * t, z = a[1] + (b[1] - a[1]) * t; int y = (int) Math.rint(a[2] + (b[2] - a[2]) * t) + sea;
                for (double p = -w / 2; p <= w / 2; p += .5) for (double q = -w / 2; q <= w / 2; q += .5) if (p * p + q * q <= w * w / 4 && inside(x + p, z + q) && y > 3 && y < ny - 5) { int c = cell(x + p, z + q); set(c, y - 1, m); for (int d = 2; d < 2 + foot; d++) if (y - d > 0 && Mat.kind(get(c, y - d)) != 1) set(c, y - d, under); for (int d = 0; d < 4; d++) if (get(c, y + d) != 0) set(c, y + d, AIR); } } }
    }

    /** Lays a trail whose height runs evenly between two levels along the points. */
    public void ramp(double[][] xz, double y0, double y1, double w, Mat m, Mat under, int foot) {
        double[] d = new double[xz.length]; for (int i = 1; i < d.length; i++) d[i] = d[i - 1] + hypot(xz[i][0] - xz[i - 1][0], xz[i][1] - xz[i - 1][1]); double[][] p = new double[d.length][]; for (int i = 0; i < d.length; i++) p[i] = new double[]{xz[i][0], xz[i][1], y0 + (y1 - y0) * d[i] / d[d.length - 1]}; trail(p, w, m, under, foot);
    }
    /** A chest on the floor at or below a height. Returns where it stands. */
    public int chestOn(double x, double y, double z, String tier) { int c = cell(x, z), k = (int) y + sea; while (k > 2 && Mat.kind(get(c, k - 1)) != 1 && Mat.kind(get(c, k - 1)) != 3) k--; if (k - sea < 1) { set(c, sea, BLACKSTONE); k = sea + 1; } chest(x, k - sea, z, tier); return k - sea; }

    // ---------------------------------------------------------------- rock
    /** Solid ground from a height field, with real overhangs and ledges where it is steep. */
    public void land(double[] h, Mat m, double amp, double sx, double sy, double sz) {
        N3 N = noise3(sx, sy, sz, 3, 9); double[] g = soft(h, 1.2), a = gradX(g), b = gradZ(g);
        for (int c = 0; c < n2; c++) { float k = (float) (amp * clip(hypot(a[c], b[c]) - .7, 0, 5) * 1.6), H = (float) h[c]; for (int y = 0; y < ny; y++) { if (v[c * ny + y] != 0) continue; float d = y - sea; if (d >= H + k) break; if (d < H - k || (k == 0 ? H > d : (float) N.at(c, y) * k + H > d)) set(c, y, m); } }
    }
    public void land(double[] h, Mat m) { land(h, m, 1.3, 13, 8, 13); }
    /** Waves of lava eat the foot of the cliffs. */
    public void undercut(Cell amt, int h) {
        double[] d = edt((x, z, c) -> KIND(get(c, sea)) == 1); int[] f = floor();
        for (int c = 0; c < n2; c++) if (d[c] > 0 && f[c] - sea + 1 > h + 3) { double a = amt.at(X[c], Z[c], c); for (int y = 0; y < h; y++) { double q = (y - h * .35) / (h * .68); if (d[c] < a * (1 - q * q)) set(c, sea + y, AIR); } }
    }
    static int KIND(int id) { return Mat.kind(id); }
    /** Drops floating crumbs. */
    public void clean() { boolean[] on = kinds(1, 3); on[LAVA.id] = false; loose(on, false, 0, true); }
    public record Band(Mat m, int t) {}
    public static Band b(Mat m, int t) { return new Band(m, t); }
    /** Geological column repeated upward, gently folded. */
    public void bands(Mat on, int s, double wob, Band... cum) {
        int n = 0; for (Band q : cum) n += q.t; Mat[] m = new Mat[n]; n = 0; for (Band q : cum) for (int i = 0; i < q.t; i++) m[n++] = q.m;
        for (int c = 0; c < n2; c++) { double w = fbm(X[c] / 70, Z[c] / 70, seed + s, 3) * wob + .8 * fbm(X[c] / 5, Z[c] / 5, seed + s + 1, 2); for (int y = 0; y < ny; y++) if (is(c, y, on)) set(c, y, m[Math.floorMod((int) Math.floor(y + w), m.length)]); }
    }
    public void bands(Mat on, double wob, Band... cum) { bands(on, 3, wob, cum); }
    /** Ground map: one material, then layers over it. */
    public byte[] ids(Mat base) { byte[] t = new byte[n2]; Arrays.fill(t, base.id); return t; }
    public byte[] lay(byte[] t, Mat m, Test k) { for (int c = 0; c < n2; c++) if (k.at(X[c], Z[c], c)) t[c] = m.id; return t; }
    public Opt skinned(Mat... more) { Mat[] on = Arrays.copyOf(ROCK, ROCK.length + more.length); System.arraycopy(more, 0, on, ROCK.length, more.length); return Opt.o().under(NETHERRACK).depth(2).on(on).beach(BLACKSTONE).beachH(1).bed(null); }
    /** Repaints the top blocks of the ground. */
    public void top(Test k, Mat m, Cell depth, int minY) {
        int[] f = floor(); for (int c = 0; c < n2; c++) if (f[c] >= sea + minY && k.at(X[c], Z[c], c)) { double d = depth.at(X[c], Z[c], c); for (int q = 0; q < d && f[c] - q > 0; q++) set(c, f[c] - q, m); }
    }
    public void top(Test k, Mat m) { top(k, m, (x, z, c) -> 1, 0); }
    /** Embers in the rock face just above the lava line. */
    public void glow(Mat mat, double p, Cell where, int lo, int hi) {
        boolean[] k = new boolean[v.length]; int i = 0;
        for (int c = 0; c < n2; c++) { int x = c % nx, z = c / nx; double w = where == null ? 1 : where.at(X[c], Z[c], c);
            for (int y = 0; y < ny; y++, i++) { float q = r.randomF(); int Y = y - sea; if (Y < lo || Y >= hi || w <= 0 || q >= p * clip(1 - (Y - lo) / (double) (hi - lo), 0, 1) || Mat.kind(v[i]) != 1) continue; k[i] = z > 0 && v[i - nx * ny] == 0 || z < nz1 && v[i + nx * ny] == 0 || x > 0 && v[i - ny] == 0 || x < nx1 && v[i + ny] == 0; } }
        for (i = 0; i < k.length; i++) if (k[i]) v[i] = mat.id;
    }
    public void glow(double p, int hi) { glow(MAGMA, p, null, 0, hi); }
    /** Surface flow that also covers the steps it falls over. */
    public void lavaRun(Test k) { int[] f = floor(); double[] sl = relief(f, 3); top(k, LAVA, (x, z, c) -> clip(sl[c] + 2, 2, 40), 0); }

    /** Turns the finished island by quarter turns: (x, z) becomes (z, -x) each time. Exact block states must be set after this. */
    public void turn(int k) {
        for (; k > 0; k--) {
            for (byte[] a : new byte[][]{v, tag}) { byte[] o = a.clone(); for (int i = 0; i < nz; i++) for (int j = 0; j < nx; j++) System.arraycopy(o, (j * nx + nx1 - i) * ny, a, (i * nx + j) * ny, ny); }
            anchors.replaceAll(q -> new Anchor(q.kind(), q.z(), q.y(), -q.x(), q.arg(), q.r())); needs.replaceAll(q -> new Need(q.sail(), q.az(), -q.ax(), q.bz(), q.by(), -q.bx(), q.r(), q.name())); boxes.replaceAll(b -> new double[]{b[2], b[1], -b[3], b[5], b[4], -b[0]}); legs.replaceAll(g -> new Leg(g.name(), g.wide(), Arrays.stream(g.at()).map(q -> new double[]{q[2], q[1], -q[0]}).toArray(double[][]::new)));
            face -= Math.PI / 2; turned++;
        }
        yaw = Math.toDegrees(Math.atan2(-Math.cos(face), Math.sin(face)));
    }
    public int turned;

    // ---------------------------------------------------------------- what the game places
    /** Fire that is real fire, light that is real light. Call last. */
    public void finish() {
        own = true; zone();
        for (int c = nx + 1; c < n2 - nx - 1; c++) for (int y = 2; y < ny - 1; y++) if (is(c, y, SOUL_FIRE)) {
            int below = get(c, y - 1), hard = 0; for (int d : new int[]{1, -1, nx, -nx}) { int k = Mat.kind(get(c + d, y)); if (k == 1 || k == 3) hard++; }
            if (Mat.kind(below) == 1 && hard < 3 && get(c, y + 1) != SOUL_FIRE.id) { block(c, y - 1, "minecraft:soul_soil", SOUL_SAND); blocks.put(c * ny + y, "minecraft:soul_fire"); tag[c * ny + y] = BUILT; }
            else if (get(c, y + 1) == 0 && Mat.kind(below) == 1) { block(c, y, "minecraft:soul_soil", SOUL_SAND); if ((hash(c, y, seed) < .4)) { block(c, y + 1, "minecraft:soul_fire", SOUL_FIRE); y++; } }
            else block(c, y, (y & 3) == 0 ? "minecraft:sea_lantern" : "minecraft:light_blue_stained_glass", PORTAL);
        }
    }
    /** A living zone around a point, on the Nether's own scale of temperature and humidity. The nearest one rules. */
    public void climate(double x, double z, double t, double h) { zones.add(new double[]{x, z, t, h}); }
    private final List<double[]> zones = new ArrayList<>();
    private void zone() {
        if (zones.isEmpty()) return; int step = 6, w = nx / step + 1; byte[] t = new byte[w * w], h = new byte[w * w], r = new byte[w * w];
        for (int i = 0; i < t.length; i++) { double x = (i % w - w / 2. + .5) * step, z = (i / w - w / 2. + .5) * step, a = 14 * fbm(x / 26, z / 26, seed + 71, 2), b = 14 * fbm(x / 26, z / 26, seed + 72, 2), best = 1e9; for (double[] q : zones) { double d = hypot(x + a - q[0], z + b - q[1]); if (d < best) { best = d; t[i] = (byte) Math.rint(q[2] * 100); h[i] = (byte) Math.rint(q[3] * 100); } } }
        climate = new Climate(step, w, w, t, h, r);
    }
    public static final double[] WASTES = {0, 0}, SOUL = {0, -.5}, RED = {.4, 0}, BLUE = {0, .5}, DELTA = {-.5, 0};
    public void climate(double[] t) { temp = t[0]; humid = t[1]; }

    // ---------------------------------------------------------------- landmarks
    /** Giant fungus: buttressed bending trunk, broad cap with gills, hanging strands and lamps. */
    public void fungus(double x, double z, double H, double R, Mat stem, Mat cap, Mat spot, double lx, double lz, int roots, double dome, int strands) {
        int y0 = at(x, z); double tr = Math.max(1.4, R * .105); double[] t = linspace(0, 1, 9), rad = new double[9]; double[][] P = new double[9][];
        for (int i = 0; i < 9; i++) { double b = Math.pow(t[i], 1.8), e = 1 - t[i]; P[i] = new double[]{x + lx * b, y0 - 4 + (H + 4) * t[i], z + lz * b}; rad[i] = tr * (1 + 1.1 * e * e * e); }
        tube(P, rad, stem);
        for (int k = 0; k < roots; k++) { double a = k / (double) roots * TAU + r.uniform(-.3, .3), l = tr * r.uniform(2.6, 4.4), ex = x + Math.cos(a) * l, ez = z + Math.sin(a) * l; tube(new double[][]{{x, y0 + tr * 2.6, z}, {x + Math.cos(a) * l * .5, y0 + tr * .8, z + Math.sin(a) * l * .5}, {ex, at(ex, ez) - 1.5, ez}}, new double[]{tr * .6, tr * .5, tr * .3}, stem); }
        double cx = P[8][0], cz = P[8][2], cy = y0 + H, Hc = R * dome, tx = lx / (H + 1) * .25, tz = lz / (H + 1) * .25; double[] ph = r.uniform(0, TAU, 3); int G = Math.max(10, (int) (R * 1.1));
        java.util.function.DoubleUnaryOperator ra = a -> R * (1 + .09 * Math.sin(3 * a + ph[0]) + .05 * Math.sin(5 * a + ph[1]) + .03 * Math.sin(9 * a + ph[2])); double M = R * 1.25;
        sdf((p, y, w) -> { double dx = p - cx, dz = w - cz, a = Math.atan2(dz, dx), q = hypot(dx, dz) / ra.applyAsDouble(a); if (q >= 1) return 1; double e = y - cy + tx * dx + tz * dz, u = Math.sqrt(1 - q * q), hi = Hc * Math.pow(u, .8) - 1 + (1 - q * q) * (1.9 * fbm(p / 5, w / 5, seed + 61, 2) + 1.1 * Math.sin(a * G * .5 + 5 * q) * q) + .9 * (hash((long) Math.floor(p), (long) Math.floor(w), seed + 62) - .5); if (e >= hi) return 1; // lumps, ribs and ragged edges: a smooth dome of blocks shows contour lines
            return e > Hc * .5 * (1 - Math.pow(q, 2.2)) - 2.2 - Hc * .22 * Math.pow(q, 5) - (Math.sin(a * G) > .2 && q > .2 ? 1.2 : 0) ? -1 : 1; }, cap, cx - M, cx + M, cy - Hc, cy + Hc * 1.6, cz - M, cz + M, false);
        int i0 = Math.max(0, (int) (cz - M + nz / 2.)), i1 = Math.min(nz, (int) (cz + M + nz / 2.)), j0 = Math.max(0, (int) (cx - M + nx / 2.)), j1 = Math.min(nx, (int) (cx + M + nx / 2.)); long s = seed + (int) x + 7; double fs = Math.max(3, R * .16); byte[] col = new byte[ny];
        for (int i = i0; i < i1; i++) for (int j = j0; j < j1; j++) { int o = (i * nx + j) * ny; System.arraycopy(v, o, col, 0, ny); boolean pt = false, asked = false;
            for (int y = 0; y < ny; y++) { boolean lit = r.random() < .035; if (col[y] != cap.id || tag[o + y] == WILD) /* the cap of a small fungus the game grows itself */ continue; if (y == ny - 1 || col[y + 1] == 0) { if (!asked) { pt = fbm((j - j0) / fs, (i - i0) / fs, s, 2) > .5; asked = true; } if (pt) set(i * nx + j, y, spot); } if (lit && y > 0 && col[y - 1] == 0) set(i * nx + j, y, SHROOMLIGHT); } }
        for (int e = 0; e < strands; e++) {
            double a = r.uniform(0, TAU), q = r.uniform(.55, .97) * ra.applyAsDouble(a); int i = (int) (cz + Math.sin(a) * q + nz / 2.), j = (int) (cx + Math.cos(a) * q + nx / 2.); if (i < 0 || j < 0 || i >= nz || j >= nx) continue; int c = i * nx + j, lo = 0; while (lo < ny && !is(c, lo, cap)) lo++; if (lo == ny) continue;
            for (int k = 1, n = (int) (r.uniform(.1, .42) * H); k < n; k++) if (lo - k > sea && get(c, lo - k) == 0) set(c, lo - k, cap);
        }
    }
    public void fungus(double x, double z, double H, double R, Mat stem, Mat cap, Mat spot, int strands) { fungus(x, z, H, R, stem, cap, spot, 0, 0, 5, .42, strands); }
    /** Obsidian quay on blackstone piles running out along angle a. */
    public void pier(double x, double z, double a, int n) {
        double p = Math.cos(a), q = Math.sin(a), w = 5; int y = 1;
        built(() -> { sdf((X, Y, Z) -> Math.max(Math.max(Math.abs((X - x) * p + (Z - z) * q - n / 2.) - n / 2., Math.abs(-(X - x) * q + (Z - z) * p) - w / 2), Math.abs(Y - y - .5) - .55), OBSIDIAN, x - n - w, x + n + w, -1, y + 2, z - n - w, z + n + w);
            for (int i = 2; i <= n; i += 5) for (double k = -w / 2; k <= w / 2; k += w) { double px = x + p * i - q * k, pz = z + q * i + p * k; box(px, -9, pz, px, y + 2, pz, BLACKSTONE); put(px, y + 3, pz, LANTERN); } });
    }
    public void pier(double[] o, double a, int n) { pier(o[0], o[1], a, n); }
}
