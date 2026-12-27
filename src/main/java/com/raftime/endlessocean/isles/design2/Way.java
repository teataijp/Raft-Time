package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.design2.Ground.v;

/** A way given beforehand: points (x, z, height of the feet). */
final class Way {
    /** The plan of an island is drawn with straight strokes; this bends its shores and hollows by up to `by` blocks, less where still[c] is under 1. */
    static double[] bend(Volume I, double[] p, double[] still, double by, double size) {
        long s = I.seed + 71; int gx = I.nx / 4 + 2, gz = I.nz / 4 + 2; double[] ax = new double[gx * gz], az = new double[gx * gz]; for (int j = 0; j < gz; j++) for (int i = 0; i < gx; i++) { double x = i * 4 - I.nx / 2., z = j * 4 - I.nz / 2.; ax[j * gx + i] = 2 * by * fbm(x / size, z / size, s, 3); az[j * gx + i] = 2 * by * fbm(x / size, z / size, s + 1, 3); } // slow noise: every fourth block is enough
        return I.field((x, z, c) -> { double k = still == null ? 1 : still[c]; int cx = c % I.nx, cz = c / I.nx; double sea = .07 * (Math.min(Math.min(cx, I.nx - 1 - cx), Math.min(cz, I.nz - 1 - cz)) - 14); if (k < .03) return Math.min(p[c], sea); return Math.min(sea, sample(p, I.nx, I.nz, cx + k * sample(ax, gx, gz, cx / 4., cz / 4.), cz + k * sample(az, gx, gz, cx / 4., cz / 4.))); }); // and no land at the edge of the drawing
    }
    /** Low notches that the noise of a cliff cuts right under heavy rock are closed again, up to `high` blocks; call it between build() and rebed(). */
    static void close(Volume I, int high) { for (int c = 0; c < I.n2; c++) { int last = -1; for (int y = 0; y < I.ny; y++) { int i = c * I.ny + y; if (Mat.kind(I.v[i] & 255) != 1) continue; if (last >= 0 && y - last > 1 && y - last - 1 <= high && I.tag[i] != Volume.BUILT) for (int k = last + 1; k < y; k++) I.set(c, k, Mat.STONE); last = y; } } }
    /** Open sky over a road before the rock is dressed, so that it undermines no overhang. */
    void open(Volume I, double half) { for (int c = 0; c < I.n2; c++) if (d[c] <= half) for (int y = Math.max(1, (int) Math.ceil(lv[c]) + 1 + I.sea); y < I.ny; y++) { int i = c * I.ny + y; if (I.v[i] != 0 && rock(I, i) && I.tag[i] != Volume.BUILT) I.v[i] = 0; } }
    /** The stretches of a road that no house of the village stands on or beside. */
    static List<List<double[]>> beside(LargeKit I, Settlement s, List<double[]> road) {
        List<List<double[]>> o = new ArrayList<>(); List<double[]> now = new ArrayList<>(); for (double[] p : road) { boolean free = true; for (int a = -2; a <= 2 && free; a++) for (int b = -2; b <= 2 && free; b++) if (I.inside(p[0] + a, p[2] + b)) free = !s.eave(I.cell(p[0] + a, p[2] + b)); if (free) now.add(p); else { if (now.size() > 6) o.add(now); now = new ArrayList<>(); } } if (now.size() > 6) o.add(now); return o;
    }
    /** The first look at an island for previews, like LargeKit.view, but without its search for loose bits: call it after Tidy.loose, which has done that. */
    static void frame(LargeKit I, double y, double pitch, String light) {
        I.pitch = pitch; I.light = light; double q = Math.toRadians(y), p = Math.toRadians(pitch), cq = Math.cos(q), sq = Math.sin(q), v0 = 1e9, v1 = -1e9, u0 = 1e9, u1 = -1e9; for (int c = 0; c < I.n2; c += 7) if (I.f[c] >= I.sea) { double a = c % I.nx - I.nx / 2., b = c / I.nx - I.nz / 2., w = -a * sq * Math.sin(p) + (I.f[c] - I.sea) * Math.cos(p) + b * cq * Math.sin(p), u = a * cq + b * sq; u0 = Math.min(u0, u); u1 = Math.max(u1, u); v0 = Math.min(v0, w); v1 = Math.max(v1, w); }
        v1 += 7; double s = Math.min(950 / (u1 - u0), 600 / (v1 - v0)), um = (u0 + u1) / 2, vm = (v0 + v1) / 2 / Math.sin(p); I.yaw = y - 180; I.zoom = s * (I.nx + I.nz) * .61 / 1000; I.atX = um * cq - vm * sq; I.atY = 0; I.atZ = um * sq + vm * cq;
    }
    /** Takes away rock above the sea that is only one block thin, layer by layer up to six times; what stood on it alone is loose then and goes with tidy(). */
    static void pare(Volume I) {
        int ny = I.ny, row = I.nx * ny, m = 0; int[] cut = new int[1 << 14]; for (int z = 1; z < I.nz - 1; z++) for (int c = z * I.nx + 1, e = c + I.nx - 2; c < e; c++) for (int i = c * ny + I.sea, top = c * ny + ny; i < top; i++) if (I.v[i] != 0 && thin(I, i, row)) { if (m == cut.length) cut = Arrays.copyOf(cut, m * 2); cut[m++] = i; }
        for (int round = 0, a = 0; round < 6 && a < m; round++) { int b = m; for (int k = a; k < b; k++) I.v[cut[k]] = 0; if (round < 5) for (int k = a; k < b; k++) for (int d : new int[]{ny, -ny, row, -row}) { int i = cut[k] + d, c = i / ny, x = c % I.nx; if (x < 1 || x > I.nx - 2 || c < I.nx || c >= I.n2 - I.nx || I.v[i] == 0 || !thin(I, i, row)) continue; if (m == cut.length) cut = Arrays.copyOf(cut, m * 2); cut[m++] = i; } a = b; }
    }
    private static boolean rock(Volume I, int i) { return Mat.kind(I.v[i] & 255) == 1; }
    private static boolean thin(Volume I, int i, int row) { int k = 0; if (rock(I, i + I.ny)) k++; if (rock(I, i - I.ny)) k++; if (k > 1) return false; if (rock(I, i + row)) k++; if (k > 1) return false; if (rock(I, i - row)) k++; return k < 2 && rock(I, i) && I.tag[i] != Volume.BUILT; }
    final double[][] p; final double[] at, y; final double[] d, lv;
    Way(LargeKit I, double[][] q) { p = q; int n = q.length; double[] len = new double[n]; for (int i = 1; i < n; i++) len[i] = len[i - 1] + hypot(q[i][0] - q[i - 1][0], q[i][1] - q[i - 1][1]); at = len; y = new double[n]; for (int i = 0; i < n; i++) y[i] = q[i][2]; d = new double[I.n2]; Arrays.fill(d, 999); lv = new double[I.n2];
        for (int i = 0; i + 1 < n; i++) { double ax = q[i][0], az = q[i][1], bx = q[i + 1][0] - ax, bz = q[i + 1][1] - az, l2 = bx * bx + bz * bz + 1e-9; int x0 = clip((int) (Math.min(ax, ax + bx) + I.nx / 2. - 34), 0, I.nx - 1), x1 = clip((int) (Math.max(ax, ax + bx) + I.nx / 2. + 34), 0, I.nx - 1), z0 = clip((int) (Math.min(az, az + bz) + I.nz / 2. - 34), 0, I.nz - 1), z1 = clip((int) (Math.max(az, az + bz) + I.nz / 2. + 34), 0, I.nz - 1); for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) { int c = z * I.nx + x; double t = clip(((I.X[c] - ax) * bx + (I.Z[c] - az) * bz) / l2, 0, 1), e = hypot(I.X[c] - ax - bx * t, I.Z[c] - az - bz * t); if (e < d[c]) { d[c] = e; lv[c] = q[i][2] + (q[i + 1][2] - q[i][2]) * t; } } } }
    /** Cuts and fills the hill to the way: steep above it, on its own talus below. */
    void cut(LargeKit I, double[] h, double half, double up, double down) { I.edit(h, (q, x, z, c) -> d[c] > 33 ? q : d[c] <= half ? lv[c] : Math.max(Math.min(q, lv[c] + (d[c] - half) * up), lv[c] - (d[c] - half) * down)); }
    double[][] line() { double[][] o = new double[p.length][]; for (int i = 0; i < o.length; i++) o[i] = v(p[i][0], p[i][1]); return o; }
    /** The way itself, half a block from point to point, at its own height. */
    List<double[]> points() { List<double[]> o = new ArrayList<>(); for (int i = 0; i + 1 < p.length; i++) { int k = Math.max(1, (int) Math.ceil((at[i + 1] - at[i]) * 2)); for (int j = 0; j < k; j++) { double t = j / (double) k; o.add(v(p[i][0] + (p[i + 1][0] - p[i][0]) * t, p[i][2] + (p[i + 1][2] - p[i][2]) * t, p[i][1] + (p[i + 1][1] - p[i][1]) * t)); } } double[] e = p[p.length - 1]; o.add(v(e[0], e[2], e[1])); return o; }
}
