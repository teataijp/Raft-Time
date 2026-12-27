package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Trees that are grown, not stamped: bent trunks, limbs that start in the trunk and end inside their leaves, roots that follow the ground or a cliff. */
final class Limbs {
    private Limbs() {}
    /** Bark and leaves of a tree. The island tells the game with Volume.look what the bark is. */
    record Kind(Mat bark, Mat leaf) {}

    /** Wood along (x, y, z) points with a radius at each; never breaks apart, however thin. only air and leaves are replaced when soft is set. */
    static void wood(Volume I, double[][] p, double[] r, Mat m, boolean soft) {
        for (int i = 0; i + 1 < p.length; i++) {
            double[] a = p[i], b = p[i + 1]; double L = Math.sqrt((b[0] - a[0]) * (b[0] - a[0]) + (b[1] - a[1]) * (b[1] - a[1]) + (b[2] - a[2]) * (b[2] - a[2])); int n = Math.max(1, (int) Math.ceil(L * 2.5)); int[] last = null;
            for (int k = 0; k <= n; k++) {
                double t = k / (double) n, x = a[0] + (b[0] - a[0]) * t, y = a[1] + (b[1] - a[1]) * t, z = a[2] + (b[2] - a[2]) * t, q = r[i] + (r[i + 1] - r[i]) * t; int X = (int) Math.floor(x), Y = (int) Math.floor(y), Z = (int) Math.floor(z);
                if (q > .8) { if (k % 2 == 0 || k == n) { int e = (int) Math.ceil(q); double q2 = q * q; for (int u = -e; u <= e; u++) for (int v = -e; v <= e; v++) for (int w = -e; w <= e; w++) { double dx = X + u + .5 - x, dy = Y + v + .5 - y, dz = Z + w + .5 - z; if (dx * dx + dy * dy + dz * dz <= q2) one(I, X + u, Y + v, Z + w, m, soft); } } }
                else { if (last != null) { int cx = last[0], cy = last[1], cz = last[2]; while (cx != X || cy != Y || cz != Z) { if (cy != Y) cy += Integer.signum(Y - cy); else if (cx != X) cx += Integer.signum(X - cx); else cz += Integer.signum(Z - cz); one(I, cx, cy, cz, m, soft); } } one(I, X, Y, Z, m, soft); }
                last = new int[]{X, Y, Z};
            }
        }
    }
    private static void one(Volume I, int x, int y, int z, Mat m, boolean soft) { if (!I.inside(x + .5, z + .5) || y + I.sea < 1 || y + I.sea >= I.ny) return; int i = Joinery.index(I, x + .5, y, z + .5), k = Mat.kind(I.v[i]); if (soft && (k == 1 || k == 3)) return; I.v[i] = m.id; I.tag[i] = Volume.BUILT; if (!I.blocks.isEmpty()) I.blocks.remove(i); }
    /** Even taper from a to b with a little unrest. */
    static double[] taper(int n, double a, double b, double bend) { double[] r = new double[n]; for (int i = 0; i < n; i++) r[i] = b + (a - b) * Math.pow(1 - i / (n - 1.), bend); return r; }

    /** Cloud of leaves round the end of a limb: ragged, denser on top, flat below, with strands hanging from its rim. Fills air only. */
    static void leaves(Volume I, double x, double y, double z, double R, double ry, Mat m, double strands) {
        long sd = I.seed + (long) (x * 11 + z * 5); int e = (int) Math.ceil(R * 1.15) + 1, f = (int) Math.ceil(ry * 1.2) + 1;
        for (int a = -e; a <= e; a++) for (int c = -e; c <= e; c++) {
            double px = Math.floor(x) + a + .5, pz = Math.floor(z) + c + .5; if (!I.inside(px, pz)) continue; double q = hypot(px - x, pz - z) / R; if (q > 1.2) continue; double n = .30 * fbm(px / 4.5, pz / 4.5, sd, 2); int lowest = 999;
            for (int b = -f; b <= f; b++) { double py = Math.floor(y) + b, h = (py - y) / (b < 0 ? ry * .55 : ry), d = q * q + h * h + n + .22 * (hash((long) px * 7 + b, (long) pz, sd) - .5); if (d < 1) { put(I, px, py, pz, m); lowest = Math.min(lowest, (int) py); } }
            if (strands > 0 && lowest < 999 && q > .45 && hash((long) px, (long) pz, sd + 3) < strands) { int len = 1 + (int) (3.4 * hash((long) px, (long) pz, sd + 4)); for (int k = 1; k <= len; k++) put(I, px, lowest - k, pz, m); }
        }
    }
    static void put(Volume I, double x, double y, double z, Mat m) { if (!I.inside(x, z) || y + I.sea < I.sea || y + I.sea >= I.ny) return; int i = Joinery.index(I, x, y, z); if (I.v[i] == 0) { I.v[i] = m.id; I.tag[i] = Volume.BUILT; } }

    /** Root that runs out from a trunk over the ground, dipping in and out of it, and ends under it. */
    static void root(Volume I, double x, double y, double z, double an, double len, double r, Mat bark) {
        int n = Math.max(4, (int) (len / 2.5)); double[][] p = new double[n + 1][]; long sd = I.seed + (long) (an * 100 + x); double h = y + r * 1.6; for (int i = 0; i <= n; i++) { double t = i / (double) n, a = an + .7 * fbm(t * 2.2, .3, sd, 2), q = len * t, px = x + Math.cos(a) * q, pz = z + Math.sin(a) * q; double g = I.at(px, pz) - .5; h = i == 0 ? h : Math.max(Math.min(g + r * .5 * (1 - t) - 1.6 * t * t, h), h - 3.2); p[i] = new double[]{px, h, pz}; }
        wood(I, p, taper(n + 1, r, Math.min(.5, r * .4), 1), bark, false);
    }
    /**
     * A whole tree on the ground at (x, z): height of the crown H, reach of its limbs R, leaning along (lx, lz) as a share of the height. Draws its shape from r.
     * Landmark trees only; ordinary woods are left to the pack.
     */
    static void tree(LargeKit I, Rng r, double x, double z, double H, double R, double lx, double lz, Kind k, double strands) {
        double y = I.at(x, z), b = Math.max(.75, H / 13), tx = x + lx * H, tz = z + lz * H; double[][] t = spline(new double[][]{{x, y - 2, z}, {x + lx * H * .12 + r.uniform(-.6, .6), y + H * .3, z + lz * H * .12 + r.uniform(-.6, .6)}, {x + lx * H * .5 + r.uniform(-1, 1), y + H * .62, z + lz * H * .5 + r.uniform(-1, 1)}, {tx, y + H * .9, tz}}, 4);
        wood(I, t, taper(t.length, b, .6, 1), k.bark, true); int nr = b > 1 ? 5 : 3; double a0 = r.uniform(0, 6.28); for (int i = 0; i < nr; i++) root(I, x, y - .5, z, a0 + i * TAU / nr + r.uniform(-.3, .3), b * r.uniform(2.6, 4.2), b * .62, k.bark);
        int n = 4 + (int) (H / 7); a0 = r.uniform(0, 6.28); for (int i = 0; i < n; i++) {
            double f = .50 + .42 * i / (n - 1.), a = a0 + i * 2.4 + r.uniform(-.3, .3), q = R * (1.05 - .55 * (f - .5) / .42) * r.uniform(.75, 1); double[] s = on(t, f); double ex = s[0] + Math.cos(a) * q, ez = s[2] + Math.sin(a) * q, ey = s[1] + H * r.uniform(.05, .18);
            wood(I, spline(new double[][]{s, {s[0] + Math.cos(a) * q * .45, s[1] + H * .03, s[2] + Math.sin(a) * q * .45}, {ex, ey, ez}}, 3), taper(7, Math.max(.55, b * .5), .5, 1), k.bark, true); double c = R * r.uniform(.44, .58); leaves(I, ex, ey + .5, ez, c, c * .62, k.leaf, strands); }
        leaves(I, tx, y + H * .95, tz, R * .6, R * .4, k.leaf, strands); I.clear(x, z, b + 3);
    }
    /** Point part f of the way along a line. */
    static double[] on(double[][] p, double f) { double q = clip(f, 0, 1) * (p.length - 1); int i = Math.min((int) q, p.length - 2); double t = q - i; double[] o = new double[3]; for (int j = 0; j < 3; j++) o[j] = p[i][j] + (p[i + 1][j] - p[i][j]) * t; return o; }
}
