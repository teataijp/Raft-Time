package com.raftime.endlessocean.isles.build;

import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** The shared helpers of small.py. The island is laid out in local axes (U right, W toward the viewer) turned by a seeded angle. */
public class SmallKit extends Volume {
    public final double ang; public final double[] U, W; private final double cs, sn;
    private static final boolean[] SOIL = Mat.set(GRASS, GRASS_LUSH, GRASS_DRY, GRASS_COLD, GRASS_CHERRY, GRASS_DARK, PODZOL, MOSS, SAND, RED_SAND, DIRT, MUD, SNOW, MYCELIUM);
    public SmallKit(int n, int ny, long seed, int sea) {
        super(n, ny, seed, sea); double a = r.uniform(-Math.PI, Math.PI); cs = Math.cos(a); sn = Math.sin(a); ang = Math.toDegrees(a); U = field((x, z, c) -> x * cs + z * sn); W = field((x, z, c) -> -x * sn + z * cs); yaw = ang; zoom = 1.1;
    }
    /** Local (u, w) to centred (x, z). */
    public double[] w(double u, double w) { return new double[]{u * cs - w * sn, u * sn + w * cs}; }
    public double[][] w(double[][] p) { double[][] o = new double[p.length][]; for (int i = 0; i < p.length; i++) o[i] = w(p[i][0], p[i][1]); return o; }
    public void lab(double u, double w, String t) { double[] p = w(u, w); label(p[0], p[1], t); }
    public void lab(double u, double w, String t, int y) { double[] p = w(u, w); label(p[0], p[1], t, y); }
    /** Lets the seabed fall away before the edge of the grid, along a ragged line. deep: height out there. */
    public double[] shelf(double[] h, double a, double b, double deep) { return edit(h, (v, x, z, c) -> { double t = sm(a, b, hypot(x / (nx / 2.), z / (nz / 2.)) + .07 * fbm(x / 24, z / 24, seed + 900, 3)); return v * (1 - t) + t * deep; }); }
    public double[] shelf(double[] h, double a, double b) { return shelf(h, a, b, -(sea - 2)); }
    /** Trees with real spacing, never on cliffs, water or structures. Preview only. Opt: where, lo (2), hi, flat (3), gap (4), size (.85, 1.25), on. */
    public int plant(String[] kinds, double density, Opt o) {
        int[] f = floor(); double[] rel = relief(f, 3), q = r.random(n2); int lo = o.lo == null ? 2 : o.lo, hi = o.hi == null ? 999 : o.hi; boolean[] on = o.on == null ? SOIL : o.on; List<Integer> k = new ArrayList<>();
        for (int c = 0; c < n2; c++) { int h = f[c] - sea + 1; if (h >= lo && h <= hi && rel[c] <= o.flat && on[v[c * ny + f[c]]] && v[c * ny + Math.min(f[c] + 1, ny - 1)] == 0 && q[c] < density * (o.where == null ? 1 : o.where.at(X[c], Z[c], c))) k.add(c); }
        r.shuffle(k); boolean[] used = new boolean[n2]; int[] n = {0};
        wild(() -> { for (int c : k) {
            int z = c / nx, x = c % nx; if (used[c] || Math.min(z, x) < 6 || z > nz - 7 || x > nx - 7) continue;
            for (int i = Math.max(0, z - o.gap); i <= Math.min(nz - 1, z + o.gap); i++) for (int j = Math.max(0, x - o.gap); j <= Math.min(nx - 1, x + o.gap); j++) used[i * nx + j] = true;
            String s = kinds[r.integers(kinds.length)]; tree(X[c], Z[c], s, r.uniform(o.s0, o.s1)); n[0]++; } }); return n[0];
    }
    /** size defaults here are (.85, 1.25): Opt starts at the forest default, so ask for these with p(). */
    public static Opt p() { return Opt.o().size(.85, 1.25); }
    /** A lumpy boulder. */
    public void rock(double x, double y, double z, double R, Mat m, double ry, boolean over) {
        int s = r.integers(1000000); double a = r.uniform(.8, 1.2), b = r.uniform(.8, 1.2), c = r.uniform(.8, 1.2);
        sdf((X, Y, Z) -> { double p = (X - x) / R / a, q = (Y - y) / ry, t = (Z - z) / R / c; return Math.sqrt(p * p + q * q + t * t) + .28 * (vn(X / 2.7 + Y * .31, Z / 2.7 - Y * .27, s) - .5) * 2 - 1; }, m, x - R * 1.6, x + R * 1.6, y - ry * 1.4, y + ry * 1.4, z - R * 1.6, z + R * 1.6, over);
    }
    public void rock(double x, double y, double z, double R, Mat m) { rock(x, y, z, R, m, R * .75, true); }
    /** wet = water cells, level = highest water block above the sea. */
    public record Stream(boolean[] wet, double[] level) {}
    /** Cuts a stream with stepped pools into h along centred points; levels are spread evenly over its length. */
    public Stream stream(double[] h, double[][] pts, double[] levels, double w) {
        Line l = seg(pts); boolean[] wet = new boolean[n2]; double[] L = new double[n2];
        edit(h, (v, x, z, c) -> {
            double d = l.d()[c], ww = w + .7 * fbm(x / 6, z / 6, seed + 50, 2); double q = L[c] = Math.floor(along(l.t()[c], levels)); wet[c] = d < ww && q >= 0; boolean bank = d < ww + 2.2 && !wet[c] && q >= 0;
            if (wet[c]) v = q - 1 - (d < ww * .5 ? 1 : 0); if (bank) v = Math.max(v, q + 1); if (d < ww + 9 && !wet[c] && !bank && q >= 0 && v > q + 1) v = q + 1 + (v - q - 1) * sm(0, 1, clip((d - ww - 2.2) / 7, 0, 1)); return v; });
        return new Stream(wet, L);
    }
    /** Lays the water of a stream and hangs falls down its steps. */
    public void pour(Stream s) {
        int[] f = floor(); boolean[] wet = s.wet; double[] L = s.level;
        for (int c = 0; c < n2; c++) if (wet[c]) for (int y = f[c] + 1; y <= (int) L[c] + sea; y++) if (KIND[v[c * ny + y]] != 1) set(c, y, fluid);
        double[] lo = minimum(field((x, z, c) -> wet[c] ? L[c] : 99), 3); int[][] D = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};
        for (int c = 0; c < n2; c++) if (wet[c] && lo[c] < L[c]) for (int[] d : D) { int i = c / nx + d[0], j = c % nx + d[1]; if (i < 0 || j < 0 || i >= nz || j >= nx) continue; int e = i * nx + j; if (wet[e] && L[e] < L[c]) for (int y = (int) L[e] + sea + 1; y <= (int) L[c] + sea; y++) if (v[e * ny + y] == 0) set(e, y, fluid); }
    }
}
