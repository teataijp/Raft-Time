package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/** What the small islands share beyond the kit: soft outer edges, cut paths, and finding good spots for anchors. */
final class Small {
    private Small() {}
    /** Lets land and shallows sink away in a natural curve toward the edge of the grid instead of ending in a wall. from: where it starts, 1 = middle of a side. */
    static void taper(SmallKit I, double[] h, double from) {
        double half = I.nx / 2., D = (1 - from) * half, k = (I.sea + 3 - .1 * D) / (D * D); I.edit(h, (v, x, z, c) -> { double d = (hypot(x, z) / half + .06 * fbm(x / 24, z / 24, I.seed + 900, 3) - from) * half; return d <= 0 ? v : Math.max(Math.min(v, 5 - .1 * d - k * d * d), -(I.sea - 2)); });
    }
    /** Cuts a walkable way along (x, y, z) points: y = level of the feet. Fills up to `under` blocks below it, clears `head` above. The line must not cross itself seen from above. */
    static void climb(Volume I, double[][] p, double half, int head, int under, Mat top, Mat fill) {
        double x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9; double[][] f = new double[p.length][]; double[] ys = new double[p.length]; for (int i = 0; i < p.length; i++) { f[i] = new double[]{p[i][0], p[i][2]}; ys[i] = p[i][1]; x0 = Math.min(x0, p[i][0]); x1 = Math.max(x1, p[i][0]); z0 = Math.min(z0, p[i][2]); z1 = Math.max(z1, p[i][2]); } Near n = new Near();
        for (int c = 0; c < I.n2; c++) {
            double x = I.X[c], z = I.Z[c]; if (x < x0 - half || x > x1 + half || z < z0 - half || z > z1 + half) continue; Grid.seg(x, z, f, n); if (n.d > half || n.d > .8 && (n.t <= 0 || n.t >= 1)) continue; // nothing past the ends, where the next piece goes on
            int y = (int) Math.rint(along(n.t, ys)) + I.sea; if (y < 2 || y + head >= I.ny) continue;
            for (int k = Math.max(y, I.sea); k < y + head; k++) I.set(c, k, Mat.AIR); I.set(c, y - 1, top); for (int k = y - 2; k >= Math.max(1, y - under); k--) { int m = Mat.kind(I.get(c, k)); if (m != 1 && m != 3) I.set(c, k, fill); }
        }
    }
    /** Middle and room of the widest level dry ground where ok holds, or null when it is narrower than min each way. Ask before trees are planted. */
    static double[] flat(Volume I, boolean[] ok, int min, int max) {
        double[] f = Volume.real(I.floor()), bad = I.field((x, z, c) -> ok[c] && f[c] >= I.sea ? 0 : 1);
        double[] got = null; while (min <= max) { int R = min + max + 1 >> 1, k = 2 * R + 1; double[] hi = I.maximum(f, k), lo = I.minimum(f, k), b = I.maximum(bad, k); int best = -1; for (int c = 0; c < I.n2; c++) if (b[c] == 0 && hi[c] - lo[c] <= 4 && (best < 0 || hi[c] - lo[c] < hi[best] - lo[best])) best = c; if (best >= 0) { got = new double[]{I.X[best], I.Z[best], R}; min = R + 1; } else max = R - 1; }
        return got;
    }
    /** Column with the lowest cost among those ok accepts, or -1. */
    static int best(Volume I, Volume.Test ok, Volume.Cell cost) { int b = -1; double m = 1e18; for (int c = 0; c < I.n2; c++) if (ok.at(I.X[c], I.Z[c], c)) { double q = cost.at(I.X[c], I.Z[c], c); if (q < m) { m = q; b = c; } } return b; }
    /** Dry, level ground (rise of at most one block to any neighbour) between two heights above the sea; the test for a landing or a chest. */
    static boolean[] calm(Volume I, int lo, int hi) { int[] f = I.floor(); double[] r = I.relief(f, 3); return I.mask((x, z, c) -> f[c] - I.sea + 1 >= lo && f[c] - I.sea + 1 <= hi && r[c] <= 1 && Mat.kind(I.get(c, Math.min(f[c] + 1, I.ny - 1))) != 2); }
    /** First level above the ground of a column, looking through the preview's ordinary trees. */
    static int ground(Volume I, int c) { int y = I.ny - 1; for (; y > 0; y--) { int k = Mat.kind(I.get(c, y)); if ((k == 1 || k == 3) && I.tag[c * I.ny + y] != Volume.WILD) break; } return y + 1; }
    /** Chest standing on the ground of a column. */
    static void chest(Volume I, int c, String tier) { int y = ground(I, c); for (int k = y; k < Math.min(y + 3, I.ny); k++) I.set(c, k, Mat.AIR); I.chest(I.X[c], y - I.sea, I.Z[c], tier); }
    /** Chest on the floor of a hollow: the first solid block below a point. Returns its level above the sea. */
    static int inside(Volume I, double x, double y, double z, String tier) { int c = I.cell(x, z), k = (int) y + I.sea; while (k > 1 && Mat.kind(I.get(c, k - 1)) != 1 && Mat.kind(I.get(c, k - 1)) != 3) k--; I.chest(x, k - I.sea, z, tier); return k - I.sea; }
    /** Keeps the top two blocks of water free of weed, so that a raft floats over it. */
    static void trim(Volume I) { for (int c = 0; c < I.n2; c++) for (int y = I.sea - 2; y < I.sea; y++) if (I.is(c, y, Mat.KELP)) I.set(c, y, Mat.WATER); }
    /** Open water under the sky, joined to the sea around the island. */
    static boolean[] open(Volume I) { int[] f = I.floor(), l = label(I.mask((x, z, c) -> f[c] < I.sea - 1), I.nx, I.nz, false, null); return I.mask((x, z, c) -> l[c] != 0 && l[c] == l[0]); }
    /** A post with a light on top. */
    static void post(Volume I, double x, double z, int h, Mat wood) { int y = I.at(x, z); if (y < -6) return; I.built(() -> { for (int k = 0; k < h; k++) I.put(x, y + k, z, wood); I.put(x, y + h, z, Mat.LANTERN); }); }
}
