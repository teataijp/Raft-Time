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
    /** Points along a line with heights: start and end are given, in between the way follows the ground as far as steep allows. Returned as x, height of the feet, z. */
    static double[][] way(ShoreKit I, double[][] q, double y0, double y1, double steep) {
        int n = q.length; double[] at = new double[n], y = new double[n]; for (int i = 1; i < n; i++) at[i] = at[i - 1] + hypot(q[i][0] - q[i - 1][0], q[i][1] - q[i - 1][1]); double L = at[n - 1]; steep = Math.max(steep, Math.abs(y1 - y0) / Math.max(1, L) * 1.02);
        for (int i = 0; i < n; i++) y[i] = clip(Math.max(1.5, I.feet(q[i][0], q[i][1])), Math.max(y0 - steep * at[i], y1 - steep * (L - at[i])), Math.min(y0 + steep * at[i], y1 + steep * (L - at[i]))); y[0] = y0; y[n - 1] = y1;
        for (int i = 1; i < n; i++) y[i] = clip(y[i], y[i - 1] - steep * (at[i] - at[i - 1]), y[i - 1] + steep * (at[i] - at[i - 1])); for (int i = n - 2; i > 0; i--) y[i] = clip(y[i], y[i + 1] - steep * (at[i + 1] - at[i]), y[i + 1] + steep * (at[i + 1] - at[i])); y[0] = y0;
        double[][] p = new double[n][]; for (int i = 0; i < n; i++) p[i] = new double[]{q[i][0], y[i], q[i][1]}; return p;
    }
    /** Lays such a way and returns it. */
    static double[][] walk(ShoreKit I, double[][] q, double y0, double y1, double wide, Mat top, Mat fill, String half) { double[][] p = way(I, q, y0, y1, .5); I.road(p, wide, 5, 40, top, fill, half); return p; }
    static double[][] flat(double[][] p) { double[][] o = new double[p.length][]; for (int i = 0; i < p.length; i++) o[i] = new double[]{p[i][0], p[i][2]}; return o; }
    /** Top layer of the land: ground on gentle places with soil under it, gravel or sand along the shore, bare rock where it is steep. */
    static void dress(ShoreKit I, double[] e, Mat ground, Mat under, Mat shore, double strand, Test2 other) {
        int[] top = I.floor(); double[] f = Volume.real(top), hi = I.maximum(f, 3), lo = I.minimum(f, 3); int S = I.sea; for (int c = 0; c < I.n2; c++) { int y = top[c] - S; if (y < -1 || I.tag[c * I.ny + top[c]] == Volume.BUILT) { if (y < -1 && y > -9) I.set(c, top[c], shore); continue; } double step = hi[c] - lo[c]; Mat m = other == null ? null : other.at(c, y, step); if (m == null) { if (e[c] < strand && y < 3) m = shore; else if (step <= 3) m = ground; else continue; } I.set(c, top[c], m); if (m == ground && top[c] > 1) I.set(c, top[c] - 1, under); }
    }
    interface Test2 { Mat at(int c, int y, double step); }
    /** A lantern under an upturned stair that is fixed to a wall: a, h, f is the free cell beside the wall, (da, df) points from it to the wall. */
    static void bracket(ShoreKit.Lot L, int a, int h, int f, int da, int df, String stair, Mat m) { L.state(a, h + 1, f, stair + "_stairs[facing=" + L.way(da, df) + ",half=top]", m); L.state(a, h, f, "lantern[hanging=true]", LANTERN); }
    /** A lamp post: a short pillar of a wall block with a lantern standing on it. */
    static void post(ShoreKit I, double x, double z, String wall, Mat m) { int y = I.feet(x, z), c = I.cell(x, z); if (y < 1 || I.blocks.containsKey(c * I.ny + y + I.sea - 1)) return; for (int k = 0; k < 2; k++) I.block(c, y + I.sea + k, "minecraft:" + wall, m); I.block(c, y + I.sea + 2, "minecraft:lantern[hanging=false]", LANTERN); }
    /** Untags open cells in a region, so that open air beside water is not taken for a dry room. */
    static void open(ShoreKit I, Volume.Vox where) { for (int c = 0; c < I.n2; c++) for (int y = 1; y < I.ny; y++) { int i = c * I.ny + y; if (I.v[i] == 0 && I.tag[i] == Volume.BUILT && where.at(c, y, 0)) I.tag[i] = Volume.AUTO; } }
    /** The sea or a pond comes back into every open cell below a level. */
    static void fill(ShoreKit I, Volume.Test where, int from, int to) { for (int c = 0; c < I.n2; c++) if (where.at(I.X[c], I.Z[c], c)) for (int y = Math.max(1, from + I.sea); y <= to + I.sea; y++) if (I.v[c * I.ny + y] == 0) I.set(c, y, WATER); }
    /** Building ground for the Engine's own finds: a level spot away from everything drawn. */
    static void site(ShoreKit I, Volume.Test ok) { double[] p = I.flat(I.mask(ok), 6, 14); if (p != null) I.site(p[0], p[1], (int) p[2]); }
}
