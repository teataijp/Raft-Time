package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/** A line across an island that walls, ridges and crests follow: length along it, distance to either side, and back again to places. */
final class Rim {
    final double[] x, z, nx, nz; /** Points one block apart; the last index is the length. */ final int n; /** Per column: nearest place along the line and signed distance; positive on the side away from the middle. */ double[] u, s;

    /** pts = (x, z) points; (cx, cz) = the middle the line bends round, on its negative side. */
    Rim(double[][] pts, double cx, double cz) {
        double[][] p = spline(pts, 12); List<double[]> l = new ArrayList<>(); double left = 0; for (int i = 0; i + 1 < p.length; i++) { double L = hypot(p[i + 1][0] - p[i][0], p[i + 1][1] - p[i][1]); double t = left; for (; t < L; t++) l.add(new double[]{p[i][0] + (p[i + 1][0] - p[i][0]) * t / L, p[i][1] + (p[i + 1][1] - p[i][1]) * t / L}); left = t - L; }
        n = l.size(); x = new double[n]; z = new double[n]; nx = new double[n]; nz = new double[n]; for (int i = 0; i < n; i++) { x[i] = l.get(i)[0]; z[i] = l.get(i)[1]; } double side = 0;
        for (int i = 0; i < n; i++) { int a = Math.max(0, i - 7), b = Math.min(n - 1, i + 7); double dx = x[b] - x[a], dz = z[b] - z[a], q = hypot(dx, dz) + 1e-9; nx[i] = dz / q; nz[i] = -dx / q; side += nx[i] * (x[i] - cx) + nz[i] * (z[i] - cz); } if (side < 0) for (int i = 0; i < n; i++) { nx[i] = -nx[i]; nz[i] = -nz[i]; }
    }
    /** Fills u and s for every column no further than reach from the line; the rest get s = 999. */
    void field(LargeKit I, double reach) {
        u = new double[I.n2]; s = full(I.n2, 999); double[] d = full(I.n2, 1e9); int R = (int) Math.ceil(reach); for (int i = 0; i < n; i += 2) { int X = (int) Math.floor(x[i] + I.nx / 2.), Z = (int) Math.floor(z[i] + I.nz / 2.); for (int b = Math.max(0, Z - R); b <= Math.min(I.nz - 1, Z + R); b++) for (int a = Math.max(0, X - R); a <= Math.min(I.nx - 1, X + R); a++) { int c = b * I.nx + a; double ex = I.X[c] - x[i], ez = I.Z[c] - z[i], q = ex * ex + ez * ez; if (q < d[c]) { d[c] = q; u[c] = i; } } }
        for (int c = 0; c < I.n2; c++) if (d[c] < reach * reach) { int i = (int) u[c]; double ex = I.X[c] - x[i], ez = I.Z[c] - z[i], t = ex * -nz[i] + ez * nx[i]; u[c] = clip(i + (dirAlong(i) ? t : -t), 0, n - 1); s[c] = Math.sqrt(d[c]) * (ex * nx[i] + ez * nz[i] < 0 ? -1 : 1); }
    }
    private boolean dirAlong(int i) { int b = Math.min(n - 1, i + 1), a = b - 1; return (x[b] - x[a]) * -nz[i] + (z[b] - z[a]) * nx[i] > 0; }
    /** Place at u along the line, off to its outer side by o. */
    double[] at(double u, double o) { double q = clip(u, 0, n - 1.001); int i = (int) q; double t = q - i; return new double[]{x[i] + (x[i + 1] - x[i]) * t + nx[i] * o, z[i] + (z[i + 1] - z[i]) * t + nz[i] * o}; }
    /** Nearest place along the line to a point. */
    double near(double px, double pz) { int b = 0; double d = 1e18; for (int i = 0; i < n; i++) { double q = (x[i] - px) * (x[i] - px) + (z[i] - pz) * (z[i] - pz); if (q < d) { d = q; b = i; } } return b; }
}
