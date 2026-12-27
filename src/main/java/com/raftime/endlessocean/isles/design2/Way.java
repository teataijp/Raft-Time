package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.design2.Ground.v;

/** A way given beforehand: points (x, z, height of the feet). */
final class Way {
    final double[][] p; final double[] at, y; final double[] d, lv;
    Way(LargeKit I, double[][] q) { p = q; int n = q.length; double[] len = new double[n]; for (int i = 1; i < n; i++) len[i] = len[i - 1] + hypot(q[i][0] - q[i - 1][0], q[i][1] - q[i - 1][1]); at = len; y = new double[n]; for (int i = 0; i < n; i++) y[i] = q[i][2]; d = new double[I.n2]; Arrays.fill(d, 999); lv = new double[I.n2];
        for (int i = 0; i + 1 < n; i++) { double ax = q[i][0], az = q[i][1], bx = q[i + 1][0] - ax, bz = q[i + 1][1] - az, l2 = bx * bx + bz * bz + 1e-9; int x0 = clip((int) (Math.min(ax, ax + bx) + I.nx / 2. - 34), 0, I.nx - 1), x1 = clip((int) (Math.max(ax, ax + bx) + I.nx / 2. + 34), 0, I.nx - 1), z0 = clip((int) (Math.min(az, az + bz) + I.nz / 2. - 34), 0, I.nz - 1), z1 = clip((int) (Math.max(az, az + bz) + I.nz / 2. + 34), 0, I.nz - 1); for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) { int c = z * I.nx + x; double t = clip(((I.X[c] - ax) * bx + (I.Z[c] - az) * bz) / l2, 0, 1), e = hypot(I.X[c] - ax - bx * t, I.Z[c] - az - bz * t); if (e < d[c]) { d[c] = e; lv[c] = q[i][2] + (q[i + 1][2] - q[i][2]) * t; } } } }
    /** Cuts and fills the hill to the way: steep above it, on its own talus below. */
    void cut(LargeKit I, double[] h, double half, double up, double down) { I.edit(h, (q, x, z, c) -> d[c] > 33 ? q : d[c] <= half ? lv[c] : Math.max(Math.min(q, lv[c] + (d[c] - half) * up), lv[c] - (d[c] - half) * down)); }
    double[][] line() { double[][] o = new double[p.length][]; for (int i = 0; i < o.length; i++) o[i] = v(p[i][0], p[i][1]); return o; }
    /** The way itself, half a block from point to point, at its own height. */
    List<double[]> points() { List<double[]> o = new ArrayList<>(); for (int i = 0; i + 1 < p.length; i++) { int k = Math.max(1, (int) Math.ceil((at[i + 1] - at[i]) * 2)); for (int j = 0; j < k; j++) { double t = j / (double) k; o.add(v(p[i][0] + (p[i + 1][0] - p[i][0]) * t, p[i][2] + (p[i + 1][2] - p[i][2]) * t, p[i][1] + (p[i + 1][1] - p[i][1]) * t)); } } double[] e = p[p.length - 1]; o.add(v(e[0], e[2], e[1])); return o; }
}
