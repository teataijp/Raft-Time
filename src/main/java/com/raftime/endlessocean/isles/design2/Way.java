package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.design2.Ground.v;

/** A way given beforehand: points (x, z, height of the feet). */
final class Way {
    /** The plan of an island is drawn with straight strokes; this bends its shores and hollows by up to `by` blocks, less where still[c] is under 1. */
    static double[] bend(Volume I, double[] p, double[] still, double by, double size) { long s = I.seed + 71; return I.field((x, z, c) -> { double k = still == null ? by : by * still[c]; return k < .5 ? p[c] : sample(p, I.nx, I.nz, c % I.nx + 2 * k * fbm(x / size, z / size, s, 3), c / I.nx + 2 * k * fbm(x / size, z / size, s + 1, 3)); }); }
    /** Low notches that the noise of a cliff cuts right under heavy rock are closed again, up to `high` blocks; call it between build() and rebed(). */
    static void close(Volume I, int high) { for (int c = 0; c < I.n2; c++) { int last = -1; for (int y = 0; y < I.ny; y++) { int i = c * I.ny + y; if (Mat.kind(I.v[i] & 255) != 1) continue; if (last >= 0 && y - last > 1 && y - last - 1 <= high && I.tag[i] != Volume.BUILT) for (int k = last + 1; k < y; k++) I.set(c, k, Mat.STONE); last = y; } } }
    /** Takes away rock above the sea that is only one block thin, three rounds; what stood on it alone is loose then and goes with tidy(). */
    static void pare(Volume I) {
        int ny = I.ny, nx = I.nx, m = 0; int[] cut = new int[1 << 14]; for (int round = 0; round < 3; round++) { m = 0; for (int z = 1; z < I.nz - 1; z++) for (int x = 1; x < nx - 1; x++) { int c = z * nx + x; for (int y = I.sea; y < ny; y++) { int i = c * ny + y; if (I.v[i] == 0 || Mat.kind(I.v[i] & 255) != 1 || I.tag[i] == Volume.BUILT) continue; int k = 0; if (Mat.kind(I.v[i + ny] & 255) == 1) k++; if (Mat.kind(I.v[i - ny] & 255) == 1) k++; if (k > 1) continue; if (Mat.kind(I.v[i + nx * ny] & 255) == 1) k++; if (Mat.kind(I.v[i - nx * ny] & 255) == 1) k++; if (k > 1) continue; if (m == cut.length) cut = Arrays.copyOf(cut, m * 2); cut[m++] = i; } } for (int j = 0; j < m; j++) I.v[cut[j]] = 0; if (m == 0) break; }
    }
    final double[][] p; final double[] at, y; final double[] d, lv;
    Way(LargeKit I, double[][] q) { p = q; int n = q.length; double[] len = new double[n]; for (int i = 1; i < n; i++) len[i] = len[i - 1] + hypot(q[i][0] - q[i - 1][0], q[i][1] - q[i - 1][1]); at = len; y = new double[n]; for (int i = 0; i < n; i++) y[i] = q[i][2]; d = new double[I.n2]; Arrays.fill(d, 999); lv = new double[I.n2];
        for (int i = 0; i + 1 < n; i++) { double ax = q[i][0], az = q[i][1], bx = q[i + 1][0] - ax, bz = q[i + 1][1] - az, l2 = bx * bx + bz * bz + 1e-9; int x0 = clip((int) (Math.min(ax, ax + bx) + I.nx / 2. - 34), 0, I.nx - 1), x1 = clip((int) (Math.max(ax, ax + bx) + I.nx / 2. + 34), 0, I.nx - 1), z0 = clip((int) (Math.min(az, az + bz) + I.nz / 2. - 34), 0, I.nz - 1), z1 = clip((int) (Math.max(az, az + bz) + I.nz / 2. + 34), 0, I.nz - 1); for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) { int c = z * I.nx + x; double t = clip(((I.X[c] - ax) * bx + (I.Z[c] - az) * bz) / l2, 0, 1), e = hypot(I.X[c] - ax - bx * t, I.Z[c] - az - bz * t); if (e < d[c]) { d[c] = e; lv[c] = q[i][2] + (q[i + 1][2] - q[i][2]) * t; } } } }
    /** Cuts and fills the hill to the way: steep above it, on its own talus below. */
    void cut(LargeKit I, double[] h, double half, double up, double down) { I.edit(h, (q, x, z, c) -> d[c] > 33 ? q : d[c] <= half ? lv[c] : Math.max(Math.min(q, lv[c] + (d[c] - half) * up), lv[c] - (d[c] - half) * down)); }
    double[][] line() { double[][] o = new double[p.length][]; for (int i = 0; i < o.length; i++) o[i] = v(p[i][0], p[i][1]); return o; }
    /** The way itself, half a block from point to point, at its own height. */
    List<double[]> points() { List<double[]> o = new ArrayList<>(); for (int i = 0; i + 1 < p.length; i++) { int k = Math.max(1, (int) Math.ceil((at[i + 1] - at[i]) * 2)); for (int j = 0; j < k; j++) { double t = j / (double) k; o.add(v(p[i][0] + (p[i + 1][0] - p[i][0]) * t, p[i][2] + (p[i + 1][2] - p[i][2]) * t, p[i][1] + (p[i + 1][1] - p[i][1]) * t)); } } double[] e = p[p.length - 1]; o.add(v(e[0], e[2], e[1])); return o; }
}
