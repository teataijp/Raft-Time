package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** What the medium islands 59-70 share on top of ShoreKit: quiet ground between the large forms, ways that never climb too fast, lamps on real brackets. */
final class MidLand {
    private MidLand() {}
    /** Smooths the gentle ground and leaves the cliffs broken: wide meadows and beaches read as one surface. until = slope up to which ground counts as gentle. */
    static double[] calm(ShoreKit I, double[] h, double size, double until) {
        double[] g = I.gauss(h, size), s = I.slope(I.gauss(h, size * .7)); return I.edit(h, (v, x, z, c) -> { if (v < .8 || g[c] < .8) return v; double k = 1 - sm(until * .6, until, s[c]); return v + (g[c] - v) * k; });
    }
    /** A berth as near to a place as the open sea allows: the shore cell from which a raft finds fifty blocks of clear deep water straight out. */
    static double[] harbour(ShoreKit I, double[] h, double[] at) {
        double best = 1e9; int b = -1; for (int c = I.nx * 2; c < I.n2 - I.nx * 2; c++) { if (h[c] < .4 || h[c] > 6 || Math.max(Math.abs(I.X[c]), Math.abs(I.Z[c])) > I.nx / 2. - 20) continue; double q = hypot(I.X[c] - at[0], I.Z[c] - at[1]); if (q >= best || q > 90 || !(h[c + 1] < 0 || h[c - 1] < 0 || h[c + I.nx] < 0 || h[c - I.nx] < 0)) continue;
            for (int k = 0; k < 24; k++) { double a = k * TAU / 24, dx = Math.cos(a), dz = Math.sin(a); boolean ok = h[I.cell(I.X[c] - dx * 9, I.Z[c] - dz * 9)] > .4 && h[I.cell(I.X[c] - dx * 17, I.Z[c] - dz * 17)] > .4; /* the island itself, no islet before it */ for (int d = 5; d < 54 && ok; d += 3) for (int w = -5; w < 6 && ok; w += 5) { double x = I.X[c] + dx * d - dz * w, z = I.Z[c] + dz * d + dx * w; if (I.inside(x, z) && h[I.cell(x, z)] > (d < 9 ? .2 : -2)) ok = false; } if (ok) { best = q; b = c; break; } } }
        double[] q = I.berth(h, b < 0 ? at : new double[]{I.X[b], I.Z[b]}); I.eye = new double[]{q[2] + q[4] * 18, q[3] + q[5] * 18}; return q;
    }
    /** A pier beside the berth, on the side to which the raft does not drift. Returns where it begins. */
    static double[] pier(ShoreKit I, double[] b, int len, ShoreKit.Style t) { int px = Math.abs(b[4]) >= Math.abs(b[5]) ? (int) Math.signum(b[4]) : 0, pz = px == 0 ? (int) Math.signum(b[5]) : 0; double k = b[4] * -pz + b[5] * px > 0 ? -6 : 6, x = b[0] - pz * k + px * 2, z = b[1] + px * k + pz * 2; I.pier(x, z, px, pz, len, 1, t); return new double[]{x - px * 3, z - pz * 3}; }
    /** Points along a line with heights: start and end are given, in between the way follows the ground as far as steep allows. Returned as x, height of the feet, z. */
    static double[][] way(ShoreKit I, double[][] q, double y0, double y1, double steep) {
        int n = q.length; double[] at = new double[n], y = new double[n]; for (int i = 1; i < n; i++) at[i] = at[i - 1] + hypot(q[i][0] - q[i - 1][0], q[i][1] - q[i - 1][1]); double L = at[n - 1]; steep = Math.max(steep, Math.abs(y1 - y0) / Math.max(1, L) * 1.02);
        for (int i = 0; i < n; i++) y[i] = clip(Math.max(1.5, I.feet(q[i][0], q[i][1])), Math.max(y0 - steep * at[i], y1 - steep * (L - at[i])), Math.min(y0 + steep * at[i], y1 + steep * (L - at[i]))); y[0] = y0; y[n - 1] = y1;
        for (int i = 1; i < n; i++) y[i] = clip(y[i], y[i - 1] - steep * (at[i] - at[i - 1]), y[i - 1] + steep * (at[i] - at[i - 1])); for (int i = n - 2; i > 0; i--) y[i] = clip(y[i], y[i + 1] - steep * (at[i + 1] - at[i]), y[i + 1] + steep * (at[i + 1] - at[i])); y[0] = y0;
        double[][] p = new double[n][]; for (int i = 0; i < n; i++) p[i] = new double[]{q[i][0], y[i], q[i][1]}; return p;
    }
    /** Lays such a way and returns it. */
    static double[][] walk(ShoreKit I, double[][] q, double y0, double y1, double wide, Mat top, Mat fill, String half) { double[][] p = way(I, q, y0, y1, .5); I.road(p, wide, 5, 40, top, fill, half); return p; }
    /** A tube that tapers from one end to the other, however many points it has. */
    static void taper(ShoreKit I, double[][] p, double r0, double r1, Mat m) { double[] w = new double[p.length]; for (int i = 0; i < w.length; i++) w[i] = r0 + (r1 - r0) * i / (w.length - 1.); I.tube(p, w, m); }
    static double[][] flat(double[][] p) { double[][] o = new double[p.length][]; for (int i = 0; i < p.length; i++) o[i] = new double[]{p[i][0], p[i][2]}; return o; }
    /** Top layer of the land: ground on gentle places with soil under it, gravel or sand along the shore, bare rock where it is steep. */
    static void dress(ShoreKit I, double[] e, Mat ground, Mat under, Mat shore, double strand, Test2 other) {
        int[] top = I.floor(); double[] f = Volume.real(top), hi = I.maximum(f, 3), lo = I.minimum(f, 3); int S = I.sea; for (int c = 0; c < I.n2; c++) { int y = top[c] - S; if (y < -1 || I.tag[c * I.ny + top[c]] == Volume.BUILT) { if (y < -1 && y > -9) I.set(c, top[c], shore); continue; } double step = hi[c] - lo[c]; Mat m = other == null ? null : other.at(c, y, step); if (m == null) { if (e[c] < strand && y < 3) m = shore; else if (step <= 3) m = ground; else continue; } I.set(c, top[c], m); if (m == ground && top[c] > 1) I.set(c, top[c] - 1, under); }
    }
    interface Test2 { Mat at(int c, int y, double step); }
    /** A lantern under a corbel that stands out of a wall: a, h, f is the free cell beside the wall, (da, df) points from it to the wall. block = id of the corbel, a log lies with its end to the wall. */
    static void bracket(ShoreKit.Lot L, int a, int h, int f, int da, int df, String block, Mat m) { boolean x = L.way(da, df).equals("east") || L.way(da, df).equals("west"); L.state(a, h + 1, f, block.endsWith("_log") ? block + "[axis=" + (x ? "x" : "z") + "]" : block, m); L.state(a, h, f, "lantern[hanging=true]", LANTERN); }
    /** A chest on the nearest cell whose floor is at y and which has room above to open it. */
    static boolean stow(ShoreKit I, double x, int y, double z, String tier) {
        int S = I.sea, b = -1; double best = 1e9; for (int c = 0; c < I.n2; c++) { double d = hypot(I.X[c] - x, I.Z[c] - z); if (d > 7 || d >= best) continue; int k = y + S; if (I.get(c, k) != 0 || I.get(c, k + 1) != 0 || !I.solidAt(c, k - 1) || I.blocks.containsKey(c * I.ny + k - 1) && I.blocks.get(c * I.ny + k - 1).contains("slab")) continue; best = d; b = c; } if (b < 0) return false; I.chest(I.X[b], y, I.Z[b], tier); return true;
    }
    /** A lamp post: a short pillar of a wall block with a lantern standing on it. */
    static void post(ShoreKit I, double x, double z, String wall, Mat m) { int y = I.feet(x, z), c = I.cell(x, z); if (y < 1 || I.blocks.containsKey(c * I.ny + y + I.sea - 1)) return; for (int k = 0; k < 2; k++) I.block(c, y + I.sea + k, "minecraft:" + wall, m); I.block(c, y + I.sea + 2, "minecraft:lantern[hanging=false]", LANTERN); }
    /** A lamp behind glass, flush in the first wall met from a point toward (dx, dz) and framed in dressed stone: it works on rough walls where a stepped niche finds no room. tall = panes above one another. */
    static boolean eye(ShoreKit I, double x, int y, double z, double dx, double dz, int reach, String frame, Mat fm, String glass, int tall) {
        double l = Math.max(Math.abs(dx), Math.abs(dz)); boolean ew = Math.abs(dx) >= Math.abs(dz); int c0 = I.cell(x, z); for (double q = 1; q <= reach; q += .5) { double X = x + dx / l * q, Z = z + dz / l * q; int c = I.cell(X, Z); if (!I.solidAt(c, y + I.sea)) { c0 = c; continue; } int o = ew ? (dx > 0 ? 1 : -1) : (dz > 0 ? I.nx : -I.nx), p = ew ? I.nx : 1; if (I.solidAt(c - o, y + I.sea)) c = c0 + o; if (q < 2) return false;
            for (int k = 0; k < tall; k++) if (!I.solidAt(c, y + k + I.sea) || !I.solidAt(c + o, y + k + I.sea) || !I.solidAt(c + 2 * o, y + k + I.sea) || I.solidAt(c - o, y + k + I.sea) || I.blocks.containsKey(c * I.ny + y + k + I.sea)) return false; int C = c; I.built(() -> { for (int a = -1; a < 2; a++) for (int k = -1; k <= tall; k++) { int d = C + a * p; if (a == 0 && k >= 0 && k < tall) { I.block(d, y + k + I.sea, "minecraft:" + glass, GLASS_BLUE); I.block(d + o, y + k + I.sea, "minecraft:sea_lantern", SEA_LANTERN); } else if (I.solidAt(d, y + k + I.sea) && !I.blocks.containsKey(d * I.ny + y + k + I.sea)) I.block(d, y + k + I.sea, "minecraft:" + frame, fm); } }); return true; } return false;
    }
    /** Untags open cells in a region, so that open air beside water is not taken for a dry room. */
    static void open(ShoreKit I, Volume.Vox where) { for (int c = 0; c < I.n2; c++) for (int y = 1; y < I.ny; y++) { int i = c * I.ny + y; if (I.v[i] == 0 && I.tag[i] == Volume.BUILT && where.at(c, y, 0)) I.tag[i] = Volume.AUTO; } }
    /** The sea or a pond comes back into every open cell below a level. */
    static void fill(ShoreKit I, Volume.Test where, int from, int to) { for (int c = 0; c < I.n2; c++) if (where.at(I.X[c], I.Z[c], c)) for (int y = Math.max(1, from + I.sea); y <= to + I.sea; y++) if (I.v[c * I.ny + y] == 0) I.set(c, y, WATER); }
    /** Building ground for the Engine's own finds: a level spot away from everything drawn. */
    static void site(ShoreKit I, Volume.Test ok) { double[] p = I.flat(I.mask(ok), 6, 14); if (p != null) I.site(p[0], p[1], (int) p[2]); }
}
