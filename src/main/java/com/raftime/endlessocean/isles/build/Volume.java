package com.raftime.endlessocean.isles.build;

import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * The design kit in Java: one island as a block of material ids, v[(z * nx + x) * ny + y].
 * World axes: x east, z south, y up. Points (x, z) are centred on the island, y counts blocks above the sea (0 = first block above water),
 * exactly as in kit.py. A 2D field is a double[] with one value per column; c is the column number z * nx + x.
 */
public class Volume {
    public interface Cell { double at(double x, double z, int c); }
    public interface Edit { double at(double v, double x, double z, int c); }
    public interface Test { boolean at(double x, double z, int c); }
    /** c = column, y = raw level in the grid (sea = first air layer), m = the material id there now. */
    public interface Vox { boolean at(int c, int y, int m); }
    public interface VoxMat { Mat at(int c, int y, int m); }
    /** Solid where negative; x, z centred, y above the sea. */
    public interface Sdf { double at(double x, double y, double z); }
    /** A finished house as it stood when it was done: places, what was there, and exact blocks. The audit looks whether anything cut into it later (see Homes). */
    public record Home(String name, int[] at, byte[] was, String[] block) {}
    public final List<Home> homes = new ArrayList<>();
    /** Remembers a finished house that does not come from the kit: all that is built in this box, heights over the sea, both corners included. */
    public void home(String name, double x0, int y0, double z0, double x1, int y1, double z1) {
        List<Integer> l = new ArrayList<>(); for (double x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (double z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) if (inside(x, z)) for (int y = y0; y <= y1; y++) { int i = cell(x, z) * ny + y + sea; if (i > 0 && i < v.length && tag[i] == BUILT) l.add(i); } home(name, l);
    }
    public void home(String name, List<Integer> l) { int[] at = l.stream().mapToInt(i -> i).toArray(); byte[] was = new byte[at.length]; String[] b = new String[at.length]; for (int k = 0; k < at.length; k++) { was[k] = v[at[k]]; b[k] = blocks.get(at[k]); } homes.add(new Home(name, at, was, b)); }
    /** A way that has to be this one: walked from point to point (x, y over the sea, z) without straying farther than wide from the line between them. */
    public record Leg(String name, double wide, double[][] at) {}
    public final List<Leg> legs = new ArrayList<>();
    public record Need(boolean sail, double ax, double az, double bx, double by, double bz, double r, String name) {}

    public final int nx, nz, ny, sea, n2; public final long seed; public final byte[] v; public final Mat fluid; public final Rng r;
    /** Centred coordinates of every column. */
    public final double[] X, Z;
    public final List<Anchor> anchors = new ArrayList<>(); public final List<Need> needs = new ArrayList<>(); public final List<double[]> boxes = new ArrayList<>();
    /** Exact block states laid over the finished island: grid index to "minecraft:oak_stairs[facing=east]". */
    public final Map<Integer, String> blocks = new LinkedHashMap<>();
    /** Block states that stand for a material on this island. */
    public final Map<Mat, String> looks = new EnumMap<>(Mat.class);
    /**
     * This island shows a material as another block: look(STONE, "minecraft:tuff_bricks"), look(LOG, "minecraft:stripped_oak_log[axis=y]"). It is then placed even where it would be left to the biome.
     * Costs nothing per block; block() at a single place still wins. Lamps, vines, chests and loose sand still find their hold by themselves when the look is a block of the same family.
     */
    public void look(Mat m, String state) { looks.put(m, state); }
    /** Palette name for people, and the climate the pack's biomes are chosen by: -1 frozen .. 1 desert hot, -1 dry .. 1 soaked. NaN = any. */
    public String pal = ""; public double temp = Double.NaN, humid = Double.NaN;
    /** Zones of a huge island, or null when temp and humid count everywhere. */
    public Climate climate;
    /** Lie of the land for the biome choice when there is no zone map: -1 marsh, -0.5 river flat, 0 plain, 0.4 wooded hills, 0.7 plateau (meadow, cherry grove), 1 peaks. NaN = by height. */
    public double relief = Double.NaN;
    /** Which of two sister biomes: 1 the rarer variant (sunflower plains, cherry grove, bamboo), -1 the common one, 0 either. */
    public int variant;
    /** True: natural materials are placed too, not left to the biome (Nether islands). */
    public boolean own;
    /** Camera of the approved picture, for the previewer. */
    public double yaw, pitch = 28, zoom = 1, atX, atY = Double.NaN, atZ; public String light = "day";

    /** Who owns a block: 0 decide by material, 1 built (always placed), 2 wild (ordinary plants and props: seen in previews, left out of the game). */
    public static final int AUTO = 0, BUILT = 1, WILD = 2;
    public final byte[] tag; private int mode = AUTO;

    public Volume(int n, int ny, long seed, int sea) { this(n, n, ny, seed, sea, WATER, SAND); }
    public Volume(int nx, int nz, int ny, long seed, int sea, Mat fluid, Mat bed) {
        if (ny > 250) throw new IllegalArgumentException("at most 250 high"); this.nx = nx; this.nz = nz; this.ny = ny; this.seed = seed; this.sea = sea; this.fluid = fluid; n2 = nx * nz; r = new Rng(seed); v = new byte[n2 * ny]; tag = new byte[n2 * ny];
        X = new double[n2]; Z = new double[n2]; for (int c = 0; c < n2; c++) { X[c] = c % nx - nx / 2. + .5; Z[c] = c / nx - nz / 2. + .5; v[c * ny] = bed.id; }
    }

    // ---------------------------------------------------------------- ownership
    /** Everything written inside is part of a building: placed in the game whatever its material (its air too), and never overgrown. */
    public void built(Runnable f) { as(BUILT, f); }
    /** Everything written inside is only for the preview; the pack grows its own. */
    public void wild(Runnable f) { as(WILD, f); }
    public void as(int m, Runnable f) { int o = mode; mode = m; try { f.run(); } finally { mode = o; } }

    /** Draws the zone map from three fields (each -1..1), one sample per step blocks, and sets temp and humid to the average over the land in it. */
    public void climate(int step, Cell t, Cell q, Cell relief, Test land) {
        int w = (nx + step - 1) / step, h = (nz + step - 1) / step, n = 0; byte[][] b = new byte[3][w * h]; Cell[] f = {t, q, relief}; double[] sum = new double[2];
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) { double x = (i + .5 - w / 2.) * step, z = (j + .5 - h / 2.) * step; int c = cell(x, z); boolean on = land.at(x, z, c); if (on) n++; for (int k = 0; k < 3; k++) { double a = clip(f[k].at(x, z, c), -1, 1); b[k][j * w + i] = (byte) Math.rint(a * 100); if (on && k < 2) sum[k] += a; } }
        climate = new Climate(step, w, h, b[0], b[1], b[2]); if (n > 0) { temp = sum[0] / n; humid = sum[1] / n; }
    }

    // ---------------------------------------------------------------- fields
    public double[] field(Cell f) { double[] a = new double[n2]; for (int c = 0; c < n2; c++) a[c] = f.at(X[c], Z[c], c); return a; }
    /** h = np.where(...h...): writes the new value of every cell back into h. Neighbours must be read from another field. */
    public double[] edit(double[] h, Edit f) { for (int c = 0; c < n2; c++) h[c] = f.at(h[c], X[c], Z[c], c); return h; }
    public boolean[] mask(Test f) { boolean[] a = new boolean[n2]; for (int c = 0; c < n2; c++) a[c] = f.at(X[c], Z[c], c); return a; }
    /** 2D noise at a feature size in blocks: fbm(X/size, Z/size, s, o). */
    public double[] noise(double size, long s, int o) { return field((x, z, c) -> fbm(x / size, z / size, s, o)); }
    /** Distance and position along a line of (x, z) points for every column. */
    public record Line(double[] d, double[] t) {}
    public Line seg(double[][] p) { Line l = new Line(new double[n2], new double[n2]); Near n = new Near(); for (int c = 0; c < n2; c++) { Grid.seg(X[c], Z[c], p, n); l.d[c] = n.d; l.t[c] = n.t; } return l; }
    /** The same on other axes, e.g. warped ones. */
    public Line seg(double[] U, double[] W, double[][] p) { Line l = new Line(new double[n2], new double[n2]); Near n = new Near(); for (int c = 0; c < n2; c++) { Grid.seg(U[c], W[c], p, n); l.d[c] = n.d; l.t[c] = n.t; } return l; }
    public double[] maximum(double[] a, int k) { return Grid.maximum(a, nx, nz, k); }
    public double[] minimum(double[] a, int k) { return Grid.minimum(a, nx, nz, k); }
    public double[] gauss(double[] a, double s) { return Grid.gauss(a, nx, nz, s, true); }
    public double[] edt(boolean[] m) { return Grid.edt(m, nx, nz, null); }
    public double[] edt(Test m) { return edt(mask(m)); }
    /** Signed distance to the edge of a mask: + inside, - outside. */
    public double[] sdist(boolean[] m) { boolean[] q = new boolean[n2]; for (int c = 0; c < n2; c++) q[c] = !m[c]; double[] a = edt(m), b = edt(q); for (int c = 0; c < n2; c++) a[c] -= b[c]; return a; }
    public double[] gradX(double[] a) { return Grid.gradX(a, nx, nz); }
    public double[] gradZ(double[] a) { return Grid.gradZ(a, nx, nz); }
    public double[] slope(double[] h) { double[] a = gradX(h), b = gradZ(h); for (int c = 0; c < n2; c++) a[c] = hypot(a[c], b[c]); return a; }
    public double[] slope() { return slope(real(floor())); }
    /** Tallest minus lowest ground in a k x k square. */
    public double[] relief(int[] f, int k) { double[] a = real(f), hi = maximum(a, k), lo = minimum(a, k); for (int c = 0; c < n2; c++) hi[c] -= lo[c]; return hi; }
    public static double[] real(int[] a) { double[] b = new double[a.length]; for (int i = 0; i < a.length; i++) b[i] = a[i]; return b; }

    /** Lazy 3D noise -1..1; ask only for the blocks that matter. sx, sy, sz are feature sizes in blocks. */
    public final class N3 {
        final float sx, sy, sz; final int o, s;
        N3(double sx, double sy, double sz, int o, int s) { this.sx = (float) sx; this.sy = (float) sy; this.sz = (float) sz; this.o = o; this.s = (int) (seed * 31 + s); }
        public double at(int c, int y) { float t = 0, n = 0, a = .5f, f = 1, x = c % nx + 1000f, z = c / nx + 1000f; for (int q = 0; q < o; q++) { t += a * vn3(x / sx * f, y / sy * f, z / sz * f, s + 17 * q); n += a; a *= .5f; f *= 2; } return t / n * 2 - 1; }
    }
    public N3 noise3(double sx, double sy, double sz, int o, int seed) { return new N3(sx, sy, sz, o, seed); }

    // ---------------------------------------------------------------- raw access
    public int col(int i, int j) { return j * nx + i; }
    /** Column under a point, clamped to the grid. */
    public int cell(double x, double z) { return clip((int) (z + nz / 2.), 0, nz - 1) * nx + clip((int) (x + nx / 2.), 0, nx - 1); }
    public boolean inside(double x, double z) { return x >= -nx / 2. && x < nx / 2. && z >= -nz / 2. && z < nz / 2.; }
    public int get(int c, int y) { return v[c * ny + y]; }
    public boolean is(int c, int y, Mat m) { return v[c * ny + y] == m.id; }
    /** Writes one block by column and raw level. */
    public void set(int c, int y, Mat m) { int i = c * ny + y; v[i] = m.id; tag[i] = (byte) mode; }
    private void w(int i, byte m) { v[i] = m; tag[i] = (byte) mode; }

    // ---------------------------------------------------------------- terrain
    /** Fills solid up to h blocks above the sea (negative = seabed). */
    public void ground(double[] h, Mat m) { for (int c = 0; c < n2; c++) { int t = (int) clip(Math.rint(h[c] + sea), 1, ny - 1); for (int y = 0; y < t; y++) if (v[c * ny + y] == 0) w(c * ny + y, m.id); } }
    public void ground(double[] h) { ground(h, STONE); }
    public void solid(Vox f, Mat m) { for (int c = 0; c < n2; c++) for (int y = 0; y < ny; y++) if (f.at(c, y, v[c * ny + y])) w(c * ny + y, m.id); }
    public void carve(Vox f) { solid(f, AIR); }
    /** Any repaint: the function returns the new material, or null to leave the block. */
    public void paint(VoxMat f) { for (int c = 0; c < n2; c++) for (int y = 0; y < ny; y++) { Mat q = f.at(c, y, v[c * ny + y]); if (q != null) w(c * ny + y, q.id); } }
    /** Repaints one material in wavy level bands. */
    public void strata(Mat[] mats, double thick, double wob, Mat only, int s) {
        for (int c = 0; c < n2; c++) { double q = fbm(X[c] / 60, Z[c] / 60, seed + s) * wob; for (int y = 0; y < ny; y++) if (v[c * ny + y] == only.id) w(c * ny + y, mats[Math.floorMod((int) Math.floor((y + q) / thick), mats.length)].id); }
    }
    public void strata(Mat[] mats, double thick, double wob) { strata(mats, thick, wob, STONE, 3); }
    /** Raw level of the highest solid block of every column (fluid and leaves do not count). */
    public int[] floor() { int[] f = new int[n2]; for (int c = 0; c < n2; c++) f[c] = floor(c); return f; }
    public int floor(int c) { int y = ny - 1; while (y > 0) { int k = KIND[v[c * ny + y]]; if (k == 1 || k == 3) break; y--; } return y; }
    /** Material on top of the ground of every column. */
    public int[] surf(int[] f) { int[] t = new int[n2]; for (int c = 0; c < n2; c++) t[c] = v[c * ny + f[c]]; return t; }
    /** Covers exposed ground: top on gentle slopes, beach near the sea, bed under water. top holds one material id per column. */
    public void skin(byte[] top, Opt o) {
        int[] f = floor(); double[] sl = slope(real(f)); boolean[] on = o.on == null ? Mat.set(STONE) : o.on; double ms = o.slope == null ? 1.4 : o.slope;
        for (int c = 0; c < n2; c++) {
            if (!on[v[c * ny + f[c]]] || o.where != null && o.where.at(X[c], Z[c], c) <= 0) continue; int hh = f[c] - sea + 1; boolean land = hh > 0 && sl[c] < ms, b = land && hh <= o.beachH && o.beach != null, uw = hh <= 0 && o.bed != null; if (!land && !uw) continue;
            for (int d = 0; d < o.depth; d++) { int y = f[c] - d; if (y <= 0) break; if (on[v[c * ny + y]]) w(c * ny + y, uw ? o.bed.id : b ? o.beach.id : d == 0 ? top[c] : o.under.id); }
        }
    }
    public void skin(Mat top, Opt o) { byte[] t = new byte[n2]; Arrays.fill(t, top.id); skin(t, o); }
    /** Repaints the top block of the ground where the mask says so. */
    public void patch(Mat m, Test t) { int[] f = floor(); for (int c = 0; c < n2; c++) if (t.at(X[c], Z[c], c)) w(c * ny + f[c], m.id); }
    /** Fills air below the sea (or a level above it) with the fluid. Call after the terrain, before planting. */
    public void flood(int level) { int t = Math.min(ny, sea + level); for (int c = 0; c < n2; c++) for (int y = 0; y < t; y++) if (v[c * ny + y] == 0) w(c * ny + y, fluid.id); }
    public void flood() { flood(0); }

    /**
     * Removes pieces that hang loose. on = the materials that count as solid. corners: blocks touching at an edge or corner hold together.
     * least = smallest piece that may stay (0 = only what is joined to the bottom layer stays). Below the sea the gap is filled with fluid when wet is set.
     */
    public int loose(boolean[] on, boolean corners, int least, boolean wet) {
        int[] first = new int[n2 + 1], a = new int[1 << 16]; int n = 0; // runs of solid blocks: start << 8 | end
        for (int c = 0; c < n2; c++) { first[c] = n; for (int y = 0; y < ny; y++) if (on[v[c * ny + y]]) { int s = y; while (y + 1 < ny && on[v[c * ny + y + 1]]) y++; if (n == a.length) a = Arrays.copyOf(a, n * 2); a[n++] = s << 8 | y; } } first[n2] = n;
        int[] up = new int[n], size = new int[n]; for (int i = 0; i < n; i++) { up[i] = i; } int e = corners ? 1 : 0;
        for (int c = 0; c < n2; c++) for (int d = 0; d < 4; d++) { int dx = d == 0 ? 1 : d == 1 ? 0 : d == 2 ? 1 : -1, dz = d == 0 ? 0 : 1, x = c % nx + dx, z = c / nx + dz; if (d > 1 && !corners || x < 0 || x >= nx || z >= nz) continue; int q = z * nx + x, i = first[c], j = first[q];
            while (i < first[c + 1] && j < first[q + 1]) { int s = a[i] >> 8, t = a[i] & 255, u = a[j] >> 8, w = a[j] & 255; if (s <= w + e && u <= t + e) { int p = root(up, i), g = root(up, j); if (p != g) up[p] = g; } if (t < w) i++; else j++; } }
        boolean[] ground = new boolean[n]; for (int i = 0; i < n; i++) { int g = root(up, i); size[g] += (a[i] & 255) - (a[i] >> 8) + 1; if (a[i] >> 8 == 0) ground[g] = true; }
        int k = 0; for (int c = 0; c < n2; c++) for (int i = first[c]; i < first[c + 1]; i++) { int g = root(up, i); if (least > 0 ? size[g] >= least : ground[g]) continue; for (int y = a[i] >> 8; y <= (a[i] & 255); y++) { w(c * ny + y, wet && y < sea ? fluid.id : 0); k++; } }
        return k;
    }
    private static int root(int[] up, int i) { while (up[i] != i) { up[i] = up[up[i]]; i = up[i]; } return i; }
    /** Lookup of all materials of these kinds, for loose(). */
    public static boolean[] kinds(int... k) { boolean[] b = new boolean[256]; for (Mat m : Mat.values()) for (int q : k) if (m.kind == q) b[m.ordinal()] = true; return b; }

    // ---------------------------------------------------------------- bodies
    /** One block; over=false only fills air and leaves. */
    public void put(double x, double y, double z, Mat m, boolean over) {
        int i = (int) Math.floor(z + nz / 2.), j = (int) Math.floor(x + nx / 2.), k = (int) (y + sea); if (i < 0 || i >= nz || j < 0 || j >= nx || k < 0 || k >= ny) return;
        int q = (i * nx + j) * ny + k, t = KIND[v[q]]; if (over || t == 0 || t == 4) w(q, m.id);
    }
    public void put(double x, double y, double z, Mat m) { put(x, y, z, m, true); }
    /** An exact block state; m stands in for it in previews and decides whether it is solid. */
    public void block(double x, double y, double z, String state, Mat m) {
        int i = (int) Math.floor(z + nz / 2.), j = (int) Math.floor(x + nx / 2.), k = (int) (y + sea); if (i < 0 || i >= nz || j < 0 || j >= nx || k < 0 || k >= ny) return;
        int q = (i * nx + j) * ny + k; v[q] = m.id; tag[q] = BUILT; blocks.put(q, state);
    }
    /** The same by column and raw level. */
    public void block(int c, int y, String state, Mat m) { int q = c * ny + y; v[q] = m.id; tag[q] = BUILT; blocks.put(q, state); }
    /** Where a new block would stand: height of the ground above the sea at a point. */
    public int at(double x, double z) { int c = cell(x, z), k = KIND[v[c * ny + ny - 1]]; if (k == 1 || k == 3) return ny - sea; int y = floor(c); return y > 0 || KIND[v[c * ny]] == 1 || KIND[v[c * ny]] == 3 ? y + 1 - sea : -sea; }
    /** Inclusive block box; hollow keeps only the shell. */
    public void box(double x0, double y0, double z0, double x1, double y1, double z1, Mat m, boolean hollow, boolean over) {
        int a = (int) Math.floor(z0 + nz / 2.), b = (int) Math.floor(z1 + nz / 2.), i0 = Math.min(a, b), i1 = Math.max(a, b); a = (int) Math.floor(x0 + nx / 2.); b = (int) Math.floor(x1 + nx / 2.); int j0 = Math.min(a, b), j1 = Math.max(a, b); a = (int) (y0 + sea); b = (int) (y1 + sea); int k0 = Math.min(a, b), k1 = Math.max(a, b);
        for (int i = Math.max(0, i0); i <= Math.min(nz - 1, i1); i++) for (int j = Math.max(0, j0); j <= Math.min(nx - 1, j1); j++) for (int k = Math.max(0, k0); k <= Math.min(ny - 1, k1); k++) {
            if (hollow && i != i0 && i != i1 && j != j0 && j != j1 && k != k0 && k != k1) continue; int q = (i * nx + j) * ny + k, t = KIND[v[q]]; if (over || t == 0 || t == 2 || t == 4) w(q, m.id); }
    }
    public void box(double x0, double y0, double z0, double x1, double y1, double z1, Mat m) { box(x0, y0, z0, x1, y1, z1, m, false, true); }
    /** Fills where f is negative inside the bounds. null carves air. over=false only fills air. */
    public void sdf(Sdf f, Mat m, double x0, double x1, double y0, double y1, double z0, double z1, boolean over) {
        int i0 = Math.max(0, (int) (z0 + nz / 2.)), i1 = Math.min(nz, (int) (z1 + nz / 2.) + 1), j0 = Math.max(0, (int) (x0 + nx / 2.)), j1 = Math.min(nx, (int) (x1 + nx / 2.) + 1), k0 = Math.max(0, (int) (y0 + sea)), k1 = Math.min(ny, (int) (y1 + sea) + 1); byte id = m == null ? 0 : m.id;
        for (int i = i0; i < i1; i++) for (int j = j0; j < j1; j++) { double x = j - nx / 2. + .5, z = i - nz / 2. + .5; int c = (i * nx + j) * ny; for (int k = k0; k < k1; k++) if ((over || v[c + k] == 0) && f.at(x, k - sea + .5, z) < 0) w(c + k, id); }
    }
    public void sdf(Sdf f, Mat m, double x0, double x1, double y0, double y1, double z0, double z1) { sdf(f, m, x0, x1, y0, y1, z0, z1, true); }
    /** Upright cylinder or cone, radius r at the bottom and r2 at the top; hollow = thickness of the wall, 0 = full. */
    public void cyl(double x, double y0, double y1, double z, double r, Mat m, double r2, double hollow, boolean over) {
        double R = Math.max(r, r2) + 1;
        sdf((a, b, c) -> { if (b < y0 || b > y1 + 1) return 9; double d = hypot(a - x, c - z) - (r + (r2 - r) * (b - y0) / (y1 - y0 + 1e-6)); return hollow > 0 ? Math.max(d, -(d + hollow)) : d; }, m, x - R, x + R, y0, y1 + 1, z - R, z + R, over);
    }
    public void cyl(double x, double y0, double y1, double z, double r, Mat m) { cyl(x, y0, y1, z, r, m, r, 0, true); }
    public void cyl(double x, double y0, double y1, double z, double r, Mat m, double r2) { cyl(x, y0, y1, z, r, m, r2, 0, true); }
    public void ball(double x, double y, double z, double r, Mat m, double ry, boolean over) { sdf((a, b, c) -> { double p = (a - x) / r, q = (b - y) / ry, s = (c - z) / r; return Math.sqrt(p * p + q * q + s * s) - 1; }, m, x - r - 1, x + r + 1, y - ry - 1, y + ry + 1, z - r - 1, z + r + 1, over); }
    public void ball(double x, double y, double z, double r, Mat m, double ry) { ball(x, y, z, r, m, ry, true); }
    public void ball(double x, double y, double z, double r, Mat m) { ball(x, y, z, r, m, r, true); }
    /** Round tube along (x, y, z) points with a radius per point (one value = the same everywhere). null carves a tunnel. */
    public void tube(double[][] p, double[] rad, Mat m, boolean over) {
        for (int i = 0; i + 1 < p.length; i++) {
            double[] a = p[i], b = p[i + 1]; double ra = rad[rad.length == 1 ? 0 : i], rb = rad[rad.length == 1 ? 0 : i + 1], ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], L = ux * ux + uy * uy + uz * uz + 1e-9, q = Math.max(ra, rb) + 1;
            sdf((x, y, z) -> { double e = x - a[0], f = y - a[1], g = z - a[2], t = clip((e * ux + f * uy + g * uz) / L, 0, 1); e -= t * ux; f -= t * uy; g -= t * uz; return Math.sqrt(e * e + f * f + g * g) - (ra + (rb - ra) * t); }, m,
                Math.min(a[0], b[0]) - q, Math.max(a[0], b[0]) + q, Math.min(a[1], b[1]) - q, Math.max(a[1], b[1]) + q, Math.min(a[2], b[2]) - q, Math.max(a[2], b[2]) + q, over);
        }
    }
    public void tube(double[][] p, double r, Mat m) { tube(p, new double[]{r}, m, true); }
    public void tube(double[][] p, double[] r, Mat m) { tube(p, r, m, true); }
    /** Paints a walkway on the ground along (x, z) points. */
    public void path(double[][] p, double w, Mat m) { int[] f = floor(); Near n = new Near(); for (int c = 0; c < n2; c++) if (f[c] >= sea) { Grid.seg(X[c], Z[c], p, n); if (n.d < w / 2 + .35 * fbm(X[c] / 3, Z[c] / 3, seed + 77, 2)) w(c * ny + f[c], m.id); } }

    // ---------------------------------------------------------------- plants
    /** One tree, placed in the game too unless called from forest, plant or wild(): use it for landmark trees. */
    public void tree(double x, double z, String kind, double size) {
        int y = at(x, z); if (y < 1 && !kind.equals("mangrove")) return; Mat lg = LOG, lf = LEAVES;
        switch (kind) {
            case "oak" -> {} case "birch" -> lg = LOG_PALE; case "jungle", "palm" -> lf = LEAVES_JUNGLE; case "cherry" -> { lg = LOG_CHERRY; lf = LEAVES_CHERRY; } case "autumn" -> lf = LEAVES_AUTUMN; case "gold" -> { lg = LOG_PALE; lf = LEAVES_GOLD; } case "acacia" -> lf = LEAVES_ACACIA;
            case "mangrove" -> { lg = LOG_DARK; lf = LEAVES_JUNGLE; } case "dead" -> lg = LOG_PALE; case "pale" -> { lg = LOG_PALE; lf = LEAVES_PALE; } case "crimson" -> { lg = CRIMSON_STEM; lf = CRIMSON_CAP; } case "warped" -> { lg = WARPED_STEM; lf = WARPED_CAP; } case "pine" -> { lg = LOG_DARK; lf = LEAVES_PINE; } case "bush" -> {} default -> throw new IllegalArgumentException(kind);
        }
        switch (kind) {
            case "bush" -> { ball(x + .5, y + .4, z + .5, 1.6 * size, lf, 1.3 * size, false); return; }
            case "palm" -> {
                int h = (int) (r.integers(6, 11) * size); double a = r.uniform(0, 6.28), b = r.uniform(1, 3.5), tx = x, tz = z; for (int i = 0; i < h; i++) { double e = i / (double) h; e *= e; tx = x + Math.cos(a) * b * e; tz = z + Math.sin(a) * b * e; put(tx, y + i, tz, lg); }
                for (int k = 0; k < 7; k++) { double q = k / 7. * 6.28 + a; for (int i = 1; i < 5; i++) put(tx + Math.cos(q) * i, y + h + (i < 3 ? 0 : i == 3 ? -1 : -2), tz + Math.sin(q) * i, lf, false); } put(tx, y + h, tz, lf); return; }
            case "pine" -> {
                int h = (int) (r.integers(9, 17) * size); for (int i = 0; i < h; i++) put(x, y + i, z, lg);
                for (int i = 2; i < h + 2; i++) { double q = (h + 2 - i) / (double) h * 3.4 * size * (i % 3 != 0 ? 1 : .62); for (int a = -4; a < 5; a++) for (int b = -4; b < 5; b++) if (a * a + b * b <= q * q) put(x + a, y + i, z + b, lf, false); } return; }
            case "acacia" -> {
                int h = (int) (r.integers(5, 8) * size); double a = r.uniform(0, 6.28); for (int i = 0; i < h; i++) put(x + Math.cos(a) * Math.max(0, i - 2) * .6, y + i, z + Math.sin(a) * Math.max(0, i - 2) * .6, lg);
                ball(x + Math.cos(a) * Math.max(0, h - 3) * .6, y + h + .6, z + Math.sin(a) * Math.max(0, h - 3) * .6, 4.2 * size, lf, 1.2, false); return; }
            case "mangrove" -> {
                int h = (int) (r.integers(6, 10) * size); for (int k = 0; k < 5; k++) { double q = k / 5. * 6.28 + r.uniform(0, 1); tube(new double[][]{{x, 3, z}, {x + Math.cos(q) * 3, -2, z + Math.sin(q) * 3}}, .55, lg); }
                for (int i = 2; i < h; i++) put(x, i, z, lg); ball(x + .5, h + .5, z + .5, 3.6 * size, lf, 2.4 * size, false); return; }
            default -> {}
        }
        boolean jungle = kind.equals("jungle"); int h = jungle ? (int) (r.integers(10, 18) * size) : (int) (r.integers(5, 8) * size); double w = size < 1.6 && !jungle ? 1 : 1.4 * Math.sqrt(size);
        if (w > 1) tube(new double[][]{{x, y - 1, z}, {x, y + h, z}}, w, lg); else for (int i = 0; i < h; i++) put(x, y + i, z, lg);
        if (kind.equals("dead")) { for (int k = 0; k < 4; k++) { double q = k * 1.57 + r.uniform(0, 1); tube(new double[][]{{x, y + h * .6 + k * .4, z}, {x + Math.cos(q) * 3 * size, y + h + k * .4, z + Math.sin(q) * 3 * size}}, .5, lg); } return; }
        int n = kind.equals("cherry") || jungle || size > 1.4 ? 4 : 2; double q = (jungle ? 3.6 : 2.7) * size;
        if (kind.equals("crimson") || kind.equals("warped")) { ball(x + .5, y + h, z + .5, 3.2 * size, lf, 2.2 * size, false); put(x + 2, y + h - 2, z, SHROOMLIGHT, false); return; }
        for (int k = 0; k < n; k++) { double a = k / (double) n * 6.28 + r.uniform(0, 1.5); ball(x + .5 + Math.cos(a) * q * .55, y + h + r.uniform(-.6, 1), z + .5 + Math.sin(a) * q * .55, q * r.uniform(.8, 1), lf, q * r.uniform(.6, .75), false); }
    }
    /** Ordinary woodland for the preview; in the game the pack grows its own. density = trees per block of ground. */
    public void forest(String[] kinds, double density, Opt o) {
        int[] f = floor(); double[] sl = slope(real(f)); int lo = o.lo == null ? 3 : o.lo, hi = o.hi == null ? 999 : o.hi; double ms = o.slope == null ? 1.2 : o.slope; boolean[] k = new boolean[n2];
        for (int c = 0; c < n2; c++) { int hh = f[c] - sea + 1; k[c] = r.random() < density * (o.where == null ? 1 : o.where.at(X[c], Z[c], c)) && hh >= lo && hh <= hi && sl[c] < ms && (o.on == null || o.on[v[c * ny + f[c]]]); }
        wild(() -> { for (int c = 0; c < n2; c++) if (k[c]) { String s = kinds[r.integers(kinds.length)]; tree(X[c], Z[c], s, r.uniform(o.s0, o.s1)); } });
    }
    public void forest(String kind, double density, Opt o) { forest(new String[]{kind}, density, o); }
    /** Single blocks standing on the ground, or on the seabed with Opt.sea(). Plants are preview only; rock and coral are real. */
    public void scatter(Mat[] m, double density, Opt o) {
        int[] f = floor(); double[] sl = slope(real(f)); int lo = o.lo == null ? 1 : o.lo, hi = o.hi == null ? 999 : o.hi; double ms = o.slope == null ? 9 : o.slope; boolean[] k = new boolean[n2];
        for (int c = 0; c < n2; c++) { int hh = f[c] - sea + 1; k[c] = r.random() < density * (o.where == null ? 1 : o.where.at(X[c], Z[c], c)) && sl[c] < ms && (o.sea ? hh < -1 : hh >= lo && hh <= hi) && (o.on == null || o.on[v[c * ny + f[c]]]); }
        for (int c = 0; c < n2; c++) if (k[c]) { int h = o.tall ? r.integers(o.h0, o.h1) : o.h0; for (int q = 0; q < h; q++) { int y = f[c] + 1 + q; if (y < ny && (!o.sea || y < sea - 1)) { Mat a = m.length == 1 ? m[0] : m[r.integers(m.length)]; int o2 = mode; if (a.kind == 4) mode = WILD; set(c, y, a); mode = o2; } } }
    }
    public void scatter(Mat m, double density, Opt o) { scatter(new Mat[]{m}, density, o); }

    // ---------------------------------------------------------------- small built things
    /** A sheet of fluid falling from (x, z) at yTop down to yBot, facing (dx, dz). */
    public void waterfall(double x, double z, double yTop, double dx, double dz, double w, Mat m, double yBot) { for (double k : arange(-w / 2, w / 2, .5)) for (int y = (int) yBot; y <= (int) yTop; y++) put(x - dz * k, y, z + dx * k, m == null ? fluid : m, false); }
    /** Wooden pier from the shore at (x, z), n blocks out along (dx, dz). */
    public void dock(double x, double z, double dx, double dz, int n, int w) {
        double px = -dz, pz = dx; int h = w / 2; built(() -> { for (int i = 0; i < n; i++) { for (int k = -h; k <= h; k++) put(x + dx * i + px * k, 1, z + dz * i + pz * k, PLANKS); if (i % 4 == 1) for (int k = -h; k <= h; k += Math.max(1, 2 * h)) { for (int y = -8; y < 3; y++) put(x + dx * i + px * k, y, z + dz * i + pz * k, LOG_DARK); if (i % 8 == 5) put(x + dx * i + px * k, 3, z + dz * i + pz * k, LANTERN); } } });
    }
    /** A small raft for scale. Preview only; in the game it marks a mooring. */
    public void raft(double x, double z) { wild(() -> { box(x - 3, 0, z - 2, x + 3, 0, z + 2, PLANKS); box(x, 1, z, x, 8, z, LOG_DARK); for (int y = 3; y < 8; y++) box(x, y, z - 2, x, y, z + 2, WOOL_WHITE); }); anchors.add(new Anchor(Anchor.MOORING, x, 0, z, "", 6)); }
    public void person(double x, double z) { int y = at(x, z); wild(() -> { put(x, y, z, WOOL_BLUE); put(x, y + 1, z, PLANKS); }); }
    /** Randomly breaks a structure, more toward the top. */
    public void crumble(double x0, double y0, double z0, double x1, double y1, double z1, double amount, Mat... only) {
        int i0 = Math.max(0, (int) (z0 + nz / 2.)), i1 = Math.min(nz, (int) (z1 + nz / 2.) + 1), j0 = Math.max(0, (int) (x0 + nx / 2.)), j1 = Math.min(nx, (int) (x1 + nx / 2.) + 1), k0 = Math.max(0, (int) (y0 + sea)), k1 = Math.min(ny, (int) (y1 + sea) + 1), K = k1 - k0; if (i1 <= i0 || j1 <= j0 || K <= 0) return;
        double[] n = r.random((i1 - i0) * (j1 - j0)); boolean[] on = only.length == 0 ? null : Mat.set(only); int e = 0;
        for (int i = i0; i < i1; i++) for (int j = j0; j < j1; j++, e++) for (int k = 0; k < K; k++) { int q = (i * nx + j) * ny + k0 + k; double t = K == 1 ? 0 : k / (double) (K - 1); if (r.random() * .5 + n[e] * .5 < amount * 2 * t * Math.sqrt(t) && (on == null || on[v[q]])) w(q, (byte) 0); }
    }

    // ---------------------------------------------------------------- what the game needs to know
    private void anchor(String k, double x, double y, double z, String arg, double r) { anchors.add(new Anchor(k, x, (int) y, z, arg, r)); }
    /** Name of a place, for plans and tests. */
    public void label(double x, double z, String text, int y) { anchor(Anchor.LABEL, x, y, z, text, 0); }
    public void label(double x, double z, String text) { label(x, z, text, at(x, z)); }
    /** Where a raft lands: kept free of trees and buildings. */
    public void landing(double x, double z, double r) { anchor(Anchor.LANDING, x, at(x, z), z, "", r); }
    /** Where new players appear (start island only). */
    public void spawn(double x, double z) { anchor(Anchor.SPAWN, x, at(x, z), z, "", 4); }
    /** A chest block with loot. tier: main, side, secret, or temple:NAME. */
    public void chest(double x, int y, double z, String tier) { built(() -> put(x, y, z, CHEST)); anchor(Anchor.CHEST, x, y, z, tier, 0); }
    /** Level ground offered to the pack's structures; room = blocks to the nearest edge. Give none and they are searched for. */
    public void site(double x, double z, int room) { anchor(Anchor.SITE, x, at(x, z), z, "", room); }
    /** Columns where the pack may grow no kelp or seagrass, so a sandy lagoon or a reef stays in sight. */
    public void bare(Test t) { if (bare == null) bare = new boolean[n2]; for (int c = 0; c < n2; c++) if (t.at(X[c], Z[c], c)) bare[c] = true; }
    boolean[] bare;
    public void secret(double x, int y, double z) { anchor(Anchor.SECRET, x, y, z, "", 3); }
    /** Where a guardian stands; arg names it. */
    public void guard(double x, int y, double z, String arg) { anchor(Anchor.GUARD, x, y, z, arg, 0); }
    /** Anything else: a door, a plate, a rising water level. Read back by whoever owns the mechanic. */
    public void hook(String name, double x, int y, double z, double r) { anchor(Anchor.HOOK, x, y, z, name, r); }
    /** Nothing of the pack may change blocks in this box: trees, lakes, caves, structures. */
    public void protect(double x0, double y0, double z0, double x1, double y1, double z1) { boxes.add(new double[]{Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1), Math.max(x0, x1), Math.max(y0, y1), Math.max(z0, z1)}); }
    /** Route that must exist, or the island is drawn again with the next seed. Reached = standing on the ground anywhere within r of the goal. */
    public void mustWalk(String name, double ax, double az, double bx, double bz, double r) { needs.add(new Need(false, ax, az, bx, Double.NaN, bz, r, name)); }
    /** The same for a goal inside something: standing within 3 blocks of height by. */
    public void mustWalk(String name, double ax, double az, double bx, double by, double bz, double r) { needs.add(new Need(false, ax, az, bx, by, bz, r, name)); }
    /** The stair in the trunk, the bridge, the tunnel: a way that must work by itself, however else one gets there. mustWalk is content with any road. */
    public void mustPass(String name, double wide, double[]... at) { legs.add(new Leg(name, wide, at)); }
    /** A 7 wide raft with a 9 high mast gets from the open sea to within r of the place. */
    public void mustSail(String name, double bx, double bz, double r) { needs.add(new Need(true, 0, 0, bx, 0, bz, r, name)); }
}
