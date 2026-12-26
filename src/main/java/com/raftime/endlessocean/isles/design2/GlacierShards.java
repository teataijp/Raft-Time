package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.ShoreKit.pick;

/**
 * 025 Glacier Shards. One tilted glacier, split by a sea-filled fracture. A raft follows the fracture under a low crown of ice into a blue nave; a ledge along its wall leads on to an open crevasse,
 * over an ice arch and up to the high lip, and home through a frozen hall. The same ash band runs through every wall. All lamps sit in niches behind glass or in ribs that grow out of the wall.
 */
public final class GlacierShards implements Blueprint {
    private record P(String n, int blue, int firn, Mat ash, String trim, Mat core, String light) {}
    private static final P[] PAL = {new P("blue ice and tuff", 2, 0, TUFF, "tuff", STONE, "cold"), new P("old snow over grey ash", 1, 1, TUFF, "polished_tuff", STONE, "day"), new P("deep blue ice, black ash", 3, 0, DEEPSLATE, "cobbled_deepslate", DEEPSLATE, "sunset")};
    /** One block of ice: a line on the plan and how far it reaches from it, in blocks. */
    private record Shard(double[][] line, double r) {}

    @Override public Volume build(long seed) {
        final int n = 264, ny = 100; ShoreKit I = new ShoreKit("48.3353 35.5675 26.23 27.7253 22.37 x2.364554", 210, n, ny, seed, 36); Rng r = I.r; final int S = I.sea; final long sd = I.sd; P p = PAL[mod((int) seed, 3)]; I.pal = p.n; I.own = true; I.temp = -.85; I.humid = 0; final double u = I.u; double[] gx = I.gx, gz = I.gz;
        // ---- the fracture: from the sheltered side through under the crown to the sea behind
        double b1 = r.uniform(-.16, .16), b2 = r.uniform(-.14, .14), b3 = r.uniform(-.10, .10), lipY = r.uniform(43, 49);
        ShoreKit.Track F = I.track(I.line(10, 1.2, 6.75, 2.2, 6.35 + b1 * .5, 3.1, 5.72, 3.85, 5.0, 4.45 + b2, 4.58 + b2, 5.1, 4.02, 5.75, 3.86 + b3, 6.6, 3.88, 7.7, 3.62, 9.3, 3.1));
        double sMouth = at(F, I.p(3.72, 5.12)), sBay = at(F, I.p(4.45 + b2, 4.58 + b2)), sEnd = at(F, I.p(5.22, 3.98)), sArch = at(F, I.p(6.05, 3.87)); final int side = F.d[I.cell(I.p(5, 6))] > 0 ? 1 : -1; double[] fd = I.field((x, z, c) -> F.d[c] * side), fs = F.s; // fd > 0: the side of the low shoulder, where the ledge runs
        // ---- ice masses
        Shard main = new Shard(I.line(1, 3, 3, 5.1, 3), 1.86 * u), blade = new Shard(I.line(1, 5.3, 2.9, 7, 2.1), .86 * u), tooth = new Shard(I.line(1, 1.75, 2.75, 1.95, 3.15), .72 * u), low = new Shard(I.line(1, 5, 6, 7, 5.05), 1.36 * u), shelf = new Shard(I.line(1, 2.75, 7.2, 3.25, 6.95), .80 * u), neck = new Shard(I.line(1, 3.8, 5.05, 4.4, 4.55, 5.2, 4.0), .80 * u);
        double[] f1 = I.facets(15, 11), f2 = I.facets(8, 21), warp = I.field((x, z, c) -> 3.2 * fbm(x / 28, z / 28, sd + 1, 3)); double[] eMain = edge(I, main, warp), eBlade = edge(I, blade, warp), eTooth = edge(I, tooth, warp), eLow = edge(I, low, warp), eShelf = edge(I, shelf, warp), eNeck = edge(I, neck, warp);
        // cracks that keep the shards apart: one behind the west tooth, one across the ridge east of the lip
        double[] crackW = I.seg(I.line(6, 2.42, 1.0, 2.36, 2.2, 2.62, 3.4, 2.30, 5.2)).d(), crackE = I.seg(I.line(6, 5.78, 1.2, 5.95, 2.4, 5.80, 3.3, 5.86, 4.0)).d();
        ShoreKit.Track CL = I.track(I.line(8, 5.55, 7.9, 5.95, 6.6, 5.75, 5.6, 6.05, 4.6, 6.0, 3.6)); int cs = CL.d[I.cell(I.p(7, 5.6))] > 0 ? -1 : 1; double[] crackL = I.field((x, z, c) -> CL.d[c] * cs); // the table on the shoulder is cracked too
        double[] camp = I.p(3.0, 7.1); // a low edge to step ashore, drifts round the level camp
        // roof: the great slab rises from west to east and breaks off at the lip; the shoulder is a table, the shelf lies low and flat
        double[] fault = {1.5, r.uniform(2.95, 3.15), r.uniform(3.72, 3.92), r.uniform(4.42, 4.60), r.uniform(4.98, 5.10), 5.9}, steep = new double[5], floor = new double[5]; double deep = r.uniform(9, 13); floor[0] = r.uniform(10, 13); // the glacier has broken into slabs that lean on one another
        for (int i = 0; i < 5; i++) { double w = (fault[i + 1] - fault[i]) * u, goal = 12 + (lipY - 12) * Math.pow((i + 1) / 5., 1.15) + (i < 4 ? 1.5 : 0); if (i > 0) floor[i] = floor[i - 1] + steep[i - 1] * (fault[i] - fault[i - 1]) * u - r.uniform(2.5, 4.5); steep[i] = (goal - floor[i]) / w; }
        double hBay = r.uniform(16, 19); double[] roof = new double[I.n2], ed = new double[I.n2];
        for (int c = 0; c < I.n2; c++) {
            double x = gx[c], z = gz[c], rough = 1.3 * fbm(I.X[c] / 15, I.Z[c] / 15, sd + 5, 3), v = x + .16 * Math.sin(z * 1.9 + b1 * 9) + .05 * f1[c] * .3 + .05 * fbm(I.X[c] / 8, I.Z[c] / 8, sd + 6, 2); int g = 0; while (g < 4 && v > fault[g + 1]) g++; // which toppled slab
            double from = (v - fault[g]) * u, to_ = (fault[g + 1] - v) * u, a = floor[g] + from * steep[g] - 1.4 * (3 - z) * (g % 2 == 0 ? 1 : -.6) + rough, gap = Math.min(g > 0 ? from : 99, g < 4 ? to_ : 99); if (gap < 1.7) a -= deep * Math.sqrt(1 - gap / 1.7) * sm(.02, .35, Math.abs(vn(z * 2.1, g, sd + 9) - .18));
            double cut = Math.min(crackW[c] - 3.2 - f2[c], 99), cutE = crackE[c] - 2.0 - 1.2 * f2[c], e = Math.min(eMain[c], cut), top = a; if (x > 5.62) { e = Math.min(e, (5.86 - x) * u); } if (x > 5.86) e = -9;
            double bl = Math.min(eBlade[c], cutE), bt = Math.min(lipY - 3 - (x - 5.86) * u * .52, 5 + (z < 2.9 - (x - 5.3) * .47 ? 1.25 : 2.7) * eBlade[c]) + 2 * f2[c]; if (x < 5.86) bl = -9; if (bl > e) { e = bl; top = bt; }
            double to = Math.min(eTooth[c], cut), tt = 11 + 1.05 * eTooth[c] + (2.4 - x) * 9 + 2 * f2[c]; if (x < 2.4 && to > e) { e = to; top = tt; }
            double lo = Math.min(eLow[c], Math.abs(crackL[c]) - 1.9 - f2[c]), lt = (crackL[c] > 0 ? 15.5 - .13 * u * (z - 4.7) : 13 + .10 * u * (z - 5.6)) + .9 * rough + 1.6 * Math.max(0, fbm(I.X[c] / 9 + .4 * I.Z[c] / 9, I.Z[c] / 5, sd + 15, 2)); if (lo > e) { e = lo; top = lt; } else if (lo > 0 && e > 0 && fd[c] > 0) top = lt + (top - lt) * sm(0, 10, e - lo);
            double sh = eShelf[c] + 5 * fbm(I.X[c] / 13, I.Z[c] / 13, sd + 16, 2); if (sh > e && sh > 0) { top = clip(1 + sh * (gz[c] > 7 ? .13 : .45), 1, 3) + (hypot(I.X[c] - camp[0], I.Z[c] - camp[1]) > 11 ? 1.7 * Math.max(0, fbm(I.X[c] / 9 + I.Z[c] / 20, I.Z[c] / 6, sd + 17, 2)) : 0); e = sh; }
            if (eNeck[c] > -6 && fs[c] > sMouth - 8 && fs[c] < sEnd + 8) { double arch = pick(fs[c], sMouth, 17.6, sBay - 6, hBay + 6, sEnd, 24); if (gap < 1.7 && fs[c] > sMouth + 15) arch -= 2.6; arch += rough * 1.4 + 1.8 * f1[c]; double k = sm(-6, 4, eNeck[c]); if (eNeck[c] > e) { e = eNeck[c]; top = arch; } else if (fd[c] > 0 && fs[c] > sMouth + 4) top = Math.max(top, top + (arch - top) * k * sm(sMouth + 4, sMouth + 16, fs[c])); else if (fs[c] < sMouth + 14) top = top + (arch - top) * k * sm(sMouth + 14, sMouth + 4, fs[c]); }
            roof[c] = top; ed[c] = e;
        }
        double[] calm = I.gauss(roof, 1.2); for (int c = 0; c < I.n2; c++) if (Math.abs(calm[c] - roof[c]) < 1.7) roof[c] = calm[c]; // wind has smoothed the snow; edges and cracks stay sharp
        // ---- seabed, then the ice standing on it
        double[] near = I.gauss(I.field((x, z, c) -> ed[c] > 0 ? 1 : 0), 7), h = I.field((x, z, c) -> -20 + 9 * sm(.02, .5, near[c]) + 3 * fbm(x / 19, z / 19, sd + 7, 3) + 7 * sm(1.7 * u, .7 * u, hypot(x - I.p(2.1, 7.2)[0], z - I.p(2.1, 7.2)[1]))); I.shelf(h, .80, 1.0); I.ground(h, p.core); I.patch(GRAVEL, (x, z, c) -> fbm(x / 9, z / 9, sd + 8, 2) > -.05);
        double[] prof = new double[ny]; for (int k = 0; k < ny; k++) { double y = k - S, a = (y - .8) / 1.6; prof[k] = -2.4 * Math.exp(-a * a) + (y < -2 ? .34 * (-2 - y) : 0) - .035 * Math.max(y, 0) + .55 * Math.sin(y * .83 + 1); }
        double[] wide = I.field((x, z, c) -> pick(fs[c], sMouth - 60, 15, sMouth - 18, 9.5, sMouth, 8.2, sBay - 14, 7.9, sBay, 11.8, sBay + 13, 7.4, sEnd - 5, 5.6, sEnd + 5, 5.4, sArch - 5, 7.5, sArch + 14, 8.5, sArch + 60, 15) + .9 * f2[c] + .5 * fbm(x / 5, z / 5, sd + 9, 2)), high = I.field((x, z, c) -> pick(fs[c], sMouth, 14.2, sBay - 12, 14, sBay, hBay, sBay + 13, 11.5, sEnd - 5, 9, sEnd + 2, 10));
        // the ledge: along the wall on the shoulder's side, wide where one turns and stops
        double[] ledge = I.field((x, z, c) -> pick(fs[c], sMouth - 34, 4.5, sMouth, 4.2, sBay - 12, 4.0, sBay, 7.4, sBay + 12, 4.4, sEnd, 3.6, sEnd + 10, 4.2));
        for (int c = 0; c < I.n2; c++) {
            double e = ed[c] + 2.6 * f1[c] + .8 * f2[c], w = wide[c], a = Math.abs(fd[c]), hi = high[c] + .8 * f2[c]; boolean under = fs[c] > sMouth && fs[c] < sEnd, along = fs[c] > 4 && fs[c] < F.length - 2; int top = (int) Math.rint(roof[c]);
            for (int k = 2; k < ny - 2; k++) {
                int y = k - S; if (y >= top || e + prof[k] <= 0 && !(fd[c] > w - ledge[c] - 1 && fd[c] < w + 3 && y < 2 && fs[c] > sMouth - 34 && fs[c] < sEnd + 8 && ed[c] > -9)) continue;
                if (along && a < w + 6) { boolean room; if (under) { double q = Math.max(y + .5, 0) / hi, o = a / w; room = q < 1 && Math.pow(o, 3) + Math.pow(q, 3) < 1 || y < 1 && y > -9 && a < w - .6; } else room = y > -9 && a < w + (y > 0 ? .07 * y + .6 * f2[c] : y < -3 ? .5 * (y + 3) : 0); if (room && !(y < 2 && fd[c] > w - ledge[c] && fs[c] > sMouth - 34 && fs[c] < sEnd + 12)) continue; }
                if (I.get(c, k) == 0) I.set(c, k, PACKED_ICE);
            }
        }
        // ---- the way on: up along the crevasse wall, over the arch, by a cut stair to the lip, down again into the hall and out over the crown
        Mat ice = PACKED_ICE; String snow = "minecraft:snow[layers=4]"; double wA = pick(sArch, 0, 7.4, 1, 7.4);
        double[] a0 = F.beside(sEnd - 1, side * (pick(sEnd, sEnd, 5.6) - 1.8)), a1 = F.beside(sArch - 13, side * (wA + 1.2)), a2 = F.beside(sArch - 2, side * (wA + 4)), a3 = F.beside(sArch + 1, side * 7), a4 = F.beside(sArch + 1, -side * 7), a5 = F.beside(sArch - 4, -side * (wA + 3.2)), a6 = F.beside(sArch - 18, -side * (wA + 3.4)); int yA = 13;
        return finish(I, r, p, F, fd, side, sMouth, sBay, sEnd, sArch, hBay, lipY, ed, roof, new double[][]{a0, a1, a2, a3, a4, a5, a6}, yA, snow, eShelf, eLow, wide, ledge);
    }

    private Volume finish(ShoreKit I, Rng r, P p, ShoreKit.Track F, double[] fd, int side, double sMouth, double sBay, double sEnd, double sArch, double hBay, double lipY, double[] ed, double[] roof, double[][] a, int yA, String snow, double[] eShelf, double[] eLow, double[] wide, double[] ledge) {
        final int S = I.sea, ny = I.ny; final long sd = I.sd; final double u = I.u; double[] fs = F.s; Mat ice = PACKED_ICE;
        // arch over the crevasse: thick shoulders grown out of both walls, three to four blocks at the crown, clear of a mast below
        double[] A = F.on(sArch + 1); double span = 8.6; I.sdf((x, y, z) -> { double l = (x - A[0]) * A[2] + (z - A[1]) * A[3], w = Math.abs(-(x - A[0]) * A[3] + (z - A[1]) * A[2]); if (w > span + 6) return 1; double k = w / span, soffit = yA - 3.4 - 6.5 * k * k * k, half = 3.1 + 2.4 * k * k; return Math.max(Math.abs(l) + .5 * Math.sin(y) - half, Math.max(y - yA, soffit - y)); }, ice, A[0] - 20, A[0] + 20, 1, yA, A[1] - 20, A[1] + 20, false);
        double[] roofAt = I.p(4.62, 3.05), lip = I.p(5.64, 2.92), slot = I.p(5.05, 3.42); int yr = (int) Math.round(roof[I.cell(roofAt)]), yl = (int) Math.round(roof[I.cell(lip)]);
        I.road(new double[][]{{a[0][0], 2, a[0][1]}, {a[1][0], 7, a[1][1]}, {a[2][0], yA, a[2][1]}, {a[3][0], yA, a[3][1]}}, 1.8, 5, 6, SNOW, ice, snow);
        I.road(new double[][]{{a[3][0], yA, a[3][1]}, {a[4][0], yA, a[4][1]}, {a[5][0], yA + 2, a[5][1]}}, 1.7, 5, 1, SNOW, ice, snow);
        double y6 = Math.min(yA + 2 + .72 * hypot(a[6][0] - a[5][0], a[6][1] - a[5][1]), yr - 6), y7 = Math.min(y6 + .72 * hypot(slot[0] - a[6][0], slot[1] - a[6][1]), yr - 2);
        I.road(new double[][]{{a[5][0], yA + 2, a[5][1]}, {a[6][0], y6, a[6][1]}, {slot[0], y7, slot[1]}}, 1.7, 5, 5, SNOW, ice, snow); I.road(new double[][]{{slot[0], y7, slot[1]}, {roofAt[0], yr, roofAt[1]}}, 1.9, 6, 4, SNOW, ice, snow);
        double[][] up = new double[7][]; for (int i = 0; i < 7; i++) { double k = i / 6.; double[] o = {roofAt[0] + (lip[0] - roofAt[0]) * k, roofAt[1] + (lip[1] - roofAt[1]) * k}; up[i] = new double[]{o[0], i == 0 ? yr : clip(roof[I.cell(o)], up[i - 1][1] - 2, up[i - 1][1] + 3.4), o[1]}; } I.road(up, 2.4, 6, 6, SNOW, ice, snow); // drifted snow bridges the cracks on the way up
        double ly = up[6][1]; I.sdf((x, y, z) -> hypot(x - lip[0], z - lip[1]) - (y < ly + 1 ? 4.6 : 8 + .3 * (y - ly)) - 1.2 * vn(x / 3, z / 3, sd + 66), null, lip[0] - 14, lip[0] + 14, ly, ly + 24, lip[1] - 14, lip[1] + 14); I.sdf((x, y, z) -> hypot(x - lip[0], z - lip[1]) - 4.6, SNOW, lip[0] - 5, lip[0] + 5, ly - 1, ly - 1, lip[1] - 5, lip[1] + 5); // a trodden look-out in the lee of the last tooth
        // the frozen hall, inside the body of the glacier west of the nave
        double[] H = I.p(4.0 + r.uniform(-.06, .06), 3.5); double hr = r.uniform(8.6, 10), hh = r.uniform(10.5, 12), low = 99; for (int c = 0; c < I.n2; c++) if (hypot(I.X[c] - H[0], I.Z[c] - H[1]) < hr + 2) low = Math.min(low, roof[c]); int yh = (int) clip(low - 5 - hh, 3, 12); double[] f3 = I.facets(6, 61);
        I.sdf((x, y, z) -> { int c = I.cell(x, z); double w = hypot(x - H[0], z - H[1]) + 1.1 * f3[c], q = (y - yh) / hh; return q < 0 ? 1 : Math.pow(w / hr, 2.4) + Math.pow(q, 2.2) - 1; }, null, H[0] - 14, H[0] + 14, yh, yh + 15, H[1] - 14, H[1] + 14);
        double[][] down = {{roofAt[0], yr, roofAt[1]}, mid(I, 4.28, 2.62, -1), mid(I, 3.75, 2.36, -2), mid(I, 3.3, 2.55, -3), mid(I, 3.28, 3.15, -4), {H[0] - 0, yh, H[1]}}; down[1][1] = yr - 3; double L = 0, run = 0; for (int i = 2; i < down.length; i++) L += hypot(down[i][0] - down[i - 1][0], down[i][2] - down[i - 1][2]); L -= hr * .6; for (int i = 2; i < down.length; i++) { run += hypot(down[i][0] - down[i - 1][0], down[i][2] - down[i - 1][2]); down[i][1] = Math.max(yh, yr - 3 - (yr - 3 - yh) * Math.min(1, run / L)); }
        double[][] dn = spline(down, 6); for (double[] q : dn) q[1] = Math.max(q[1], yh); I.road(dn, 1.7, 4, 3, SNOW, ice, snow);
        // out over the crown of the tunnel and across the shoulder to the shelf
        double[] c0 = F.beside(sMouth + 5, -side * 10), c1 = F.beside(sMouth + 5, side * 9); int yc = I.feet(F.on(sMouth + 5)[0], F.on(sMouth + 5)[1]); double[] w1 = I.p(4.35, 5.85), w2 = I.p(4.1, 6.5), w3 = I.p(3.45, 6.95), shelfC = I.p(3.0, 7.1); double y1 = I.feet(w1[0], w1[1]);
        I.road(new double[][]{{H[0] + (c0[0] - H[0]) * .35, yh, H[1] + (c0[1] - H[1]) * .35}, {c0[0], yc, c0[1]}, {c1[0], yc, c1[1]}}, 1.6, 4, 4, SNOW, ice, snow); I.road(spline(new double[][]{{c1[0], yc, c1[1]}, {w1[0], y1, w1[1]}, {w2[0], 8.5, w2[1]}, {w3[0], 3, w3[1]}}, 6), 1.8, 5, 5, SNOW, ice, snow);
        // from the shelf along the foot of the shoulder to the ledge in the fracture
        double[] l0 = F.beside(sMouth - 26, side * (pick(sMouth - 26, sMouth - 60, 15, sMouth - 18, 9.5) - 2)), l1 = F.beside(sMouth - 6, side * 6.4); I.road(spline(new double[][]{{shelfC[0], 3, shelfC[1]}, {l0[0], 2, l0[1]}, {l1[0], 2, l1[1]}}, 6), 1.9, 6, 9, SNOW, ice, null);
        // a moulin: melt water has bored a shaft from the roof into the nave; daylight stands in it
        double[] mo = F.beside(sBay + 1, -side * 4.5); double[] mt = F.beside(sBay - 5, -side * 9); I.sdf((x, y, z) -> { double k = clip((y - hBay + 4) / 26, 0, 1); return hypot(x - mo[0] - (mt[0] - mo[0]) * k, z - mo[1] - (mt[1] - mo[1]) * k) - 2.1 - .5 * Math.sin(y * .5) - 1.6 * k; }, null, mo[0] - 14, mo[0] + 14, hBay - 5, 62, mo[1] - 14, mo[1] + 14);
        I.chips(3); I.loose(Volume.kinds(1, 3), false, 0, true); I.icicles((x, z, c) -> fs[c] > sMouth - 1 && fs[c] < sMouth + 3 && Math.abs(fd[c]) < 7 || fs[c] > sBay - 9 && fs[c] < sBay + 9 && fd[c] < 5 && fd[c] > -10 && hypot(x - H[0], z - H[1]) > 15, .07, 5, 11, ice);
        // bergs run aground round the shards: shelter for the landing, wreckage under the lip
        for (int i = 0; i < 26; i++) { double[] o = i < 12 ? I.p(r.uniform(.9, 2.6), r.uniform(5.6, 8.1)) : i < 18 ? I.p(r.uniform(5.6, 6.9), r.uniform(.7, 1.6)) : I.p(r.uniform(3.6, 8.6), r.uniform(7.2, 8.4)); int c = I.cell(o); double b = I.feet(o[0], o[1]); if (ed[c] > -7 || b > -3 || fs[c] < sMouth && Math.abs(F.d[c]) < 17) continue; if (b < -15) continue; double R0 = Math.max(r.uniform(2, 5), -b * .27); I.lump(o[0], o[1], R0, -b + r.uniform(1.2, 2 + R0), ice, r.random() < .6); }
        I.loose(Volume.kinds(1, 3), false, 0, true);
        // ---- courses: every block of ice takes its colour from one tilted stack, so the ash band meets itself across every gap
        double[] ax = F.on(sBay); double[] tilt = I.field((x, z, c) -> .15 * ((x - ax[0]) * ax[2] + (z - ax[1]) * ax[3]) + 1.3 * fbm(x / 36, z / 36, sd + 40, 2)); double ash = r.uniform(5.8, 7.2);
        I.paint((c, y, m) -> { if (m != PACKED_ICE.id) return null; double q = y - S - tilt[c]; if (q >= ash && q < ash + 1.25 || q >= ash + 19 && q < ash + 20.2) return p.ash; int k = Math.floorMod((int) Math.floor(q), 8); return k < p.blue ? BLUE_ICE : k == 5 && p.firn > 0 ? SNOW : null; });
        // snow on the tops, bare ice where it is steep or blown clean
        int[] f = I.floor(); double[] rel = I.relief(f, 3); for (int c = 0; c < I.n2; c++) if (f[c] >= S + 1 && rel[c] <= 4 && fbm(I.X[c] / 7, I.Z[c] / 7, sd + 41, 2) > -.40 && !I.blocks.containsKey(c * ny + f[c])) for (int d = 0; d < 2; d++) if (I.get(c, f[c] - d) != 0) I.set(c, f[c] - d, SNOW);
        for (int c = 0; c < I.n2; c++) if (fd[c] > wide[c] - ledge[c] + 1 && fd[c] < wide[c] + 1 && fs[c] > sMouth - 34 && fs[c] < sEnd + 3 && I.solidAt(c, S + 1) && !I.solidAt(c, S + 2)) I.set(c, S + 1, SNOW); // trodden snow on the ledge, a clean rim of ice at the drop
        I.flood();
        // ---- light, all of it in the walls
        String cy = "cyan_stained_glass"; int lamps = 0; double[][] seat = {{sMouth + 8, side}, {sBay - 13, -side}, {sBay - 6, side}, {sBay - 1, -side}, {sBay + 5, side}, {sBay + 13, -side}}; int[] rows = {4, 3, 4, 5, 5, 3};
        for (int i = 0; i < seat.length; i++) for (int t = 0; t < 7; t++) { double q = seat[i][0] + (t % 2 == 0 ? t : -t) * .8; double[] o = F.on(q); double k = seat[i][1]; if (I.niche(new double[]{o[0], o[1]}, rows[i], -o[3] * k, o[2] * k, 16, ice, p.trim, p.ash, cy, i == 2 || i == 3 || i == 4)) { lamps++; break; } }
        int hall = 0; for (int i = 0; i < 4; i++) { int dx = i == 0 ? 1 : i == 1 ? -1 : 0, dz = i == 2 ? 1 : i == 3 ? -1 : 0; for (int e = -1; e < 2; e += 2) for (int t = 0; t < 4; t++) { double o = e * (4.5 - t); if (I.niche(H[0] + dz * o, yh + 1 + (i + (e + 1) / 2) % 2, H[1] + dx * o, dx, dz, 14, ice, p.trim, p.ash, cy, true)) { hall++; break; } } }
        for (int i = 14; i < dn.length - 6; i += 9) { double[] q = dn[i], v = dn[i + 1]; for (int k = -1; k < 2; k += 2) if (I.niche(new double[]{q[0], q[2]}, (int) Math.ceil(q[1]) + 1, -(v[2] - q[2]) * k, (v[0] - q[0]) * k, 5, ice, p.trim, p.ash, cy, false)) break; }
        // ---- what the ice cutters left: a shed and a pier on the shelf, benches sawn into the shoulder, blocks never shipped
        double[] toLand = {shelfC[0] - F.on(sMouth - 30)[0], shelfC[1] - F.on(sMouth - 30)[1]}; int px = Math.abs(toLand[0]) > Math.abs(toLand[1]) ? toLand[0] > 0 ? -1 : 1 : 0, pz = px != 0 ? 0 : toLand[1] > 0 ? -1 : 1; double pe = 4; while (pe < 40 && I.feet(shelfC[0] + px * pe, shelfC[1] + pz * pe) > 0) pe++;
        I.road(new double[][]{{shelfC[0], 3, shelfC[1]}, {shelfC[0] + px * (pe - 3), 1.6, shelfC[1] + pz * (pe - 3)}, {shelfC[0] + px * pe, 1, shelfC[1] + pz * pe}}, 1.8, 5, 6, SNOW, ice, snow); I.pier(shelfC[0] + px * (pe - 1), shelfC[1] + pz * (pe - 1), px, pz, 11, 1, ShoreKit.SPRUCE);
        ShoreKit.Lot hut = null; for (int t = 0; t < 16 && hut == null; t++) { double q = t * TAU / 16 + 1; double bx = shelfC[0] + 13.5 * Math.cos(q), bz = shelfC[1] + 13.5 * Math.sin(q); int ddx = Math.abs(Math.cos(q)) > Math.abs(Math.sin(q)) ? Math.cos(q) > 0 ? -1 : 1 : 0, ddz = ddx != 0 ? 0 : Math.sin(q) > 0 ? -1 : 1; boolean ok = true; for (int a0 = -4; a0 < 5 && ok; a0++) for (int f0 = -8; f0 < 3; f0++) { int y = I.feet(bx - ddz * a0 + ddx * f0, bz + ddx * a0 + ddz * f0); if (y < 2 || y > 5 || hypot(bx - ddz * a0 + ddx * f0 - F.on(sMouth - 26)[0], bz + ddx * a0 + ddz * f0 - F.on(sMouth - 26)[1]) < 14) { ok = false; break; } double ox = bx - ddz * a0 + ddx * f0 - shelfC[0], oz = bz + ddx * a0 + ddz * f0 - shelfC[1]; if (ox * px + oz * pz > 0 && Math.abs(-ox * pz + oz * px) < 3.5) { ok = false; break; } } if (ok) hut = I.shed(bx, bz, 3, ddx, ddz, 2, 6, ShoreKit.SPRUCE, true); }
        if (hut != null) { hut.state(-1, 0, -5, "white_bed[facing=" + hut.way(0, -1) + ",part=head]", WOOL_WHITE); hut.state(-1, 0, -4, "white_bed[facing=" + hut.way(0, -1) + ",part=foot]", WOOL_WHITE); hut.state(-1, 0, -1, "barrel[facing=up]", PLANKS); hut.state(-1, 1, -1, "lantern", LANTERN); hut.state(1, 0, -2, "stonecutter[facing=" + hut.way(-1, 0) + "]", STONE); I.barrels(hut.px(-5, -2), hut.pz(-5, -2), 5); hut.state(4, 0, 1, "spruce_fence", LOG_DARK); }
        // sled tracks from the stack to the pier, and the winter's wood against the wall
        double[] from = {shelfC[0] - px * 7 + pz * 7, shelfC[1] - pz * 7 + px * 7}, to = {shelfC[0] + px * (pe - 5), shelfC[1] + pz * (pe - 5)}; ShoreKit.Track sled = I.track(spline(new double[][]{from, {shelfC[0] + pz * 3, shelfC[1] + px * 3}, to}, 6)); for (int c = 0; c < I.n2; c++) if (Math.abs(Math.abs(sled.d[c]) - 1.5) < .55 && sled.s[c] > 0 && sled.s[c] < sled.length - 1) { int q = I.floor(c); if (I.is(c, q, SNOW) && q < S + 5) I.set(c, q, PACKED_ICE); }
        if (hut != null) for (int f0 = -5; f0 < -1; f0++) for (int k = 0; k < 2 + (f0 & 1); k++) { double x = hut.px(3, f0), z = hut.pz(3, f0); if (I.feet(x, z) == 3 + k) I.block(x, 3 + k, z, "minecraft:spruce_log[axis=" + (hut.dx == 0 ? "z" : "x") + "]", LOG_DARK); }
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 2 - (i + j) / 3; k++) { double bx = shelfC[0] - px * 9 + pz * (6 + i), bz = shelfC[1] - pz * 9 + px * (6 + i); double ex = bx - px * j, ez = bz - pz * j; if (I.feet(ex, ez) == 3 + k) I.put(ex, 3 + k, ez, BLUE_ICE); }
        I.settle();
        int hc = I.cell(H); I.chest(I.X[hc], yh, I.Z[hc], "secret"); I.secret(I.X[hc], yh, I.Z[hc]);
        double[] lc = {lip[0] + (roofAt[0] - lip[0]) * .10, lip[1] + (roofAt[1] - lip[1]) * .10}; I.cache(I.cell(lc), "main"); double[] bayC = F.beside(sBay + 1, side * 9); int bc = I.cell(bayC); I.cache(bc, 2, "side");
        double[] ra = F.on(sMouth - 40); for (int i = 0; i < 40 && hypot(ra[0] - shelfC[0] - px * (pe + 5), ra[1] - shelfC[1] - pz * (pe + 5)) < 13; i++) ra = F.on(sMouth - 40 + (i % 2 == 0 ? i : -i)); I.raft(ra[0], ra[1]); double[] bay = F.on(sBay); I.landing(shelfC[0], shelfC[1], 7); I.site(shelfC[0], shelfC[1], 9);
        I.mustSail("fracture mouth", ra[0], ra[1], 8); I.mustSail("under the crown into the nave", bay[0], bay[1], 9); double sx = shelfC[0], sz = shelfC[1]; I.mustWalk("ledge to the nave", sx, sz, bayC[0], 2, bayC[1], 3); I.mustWalk("over the arch", sx, sz, A[0], yA, A[1], 3); I.mustWalk("the high lip", sx, sz, lc[0], lc[1], 4); I.mustWalk("frozen hall", sx, sz, H[0], yh, H[1], 4);
        I.label(ra[0], ra[1], "Landing: sheltered fracture mouth", 0); I.label(bay[0], bay[1], "Blue nave", 6); I.label(A[0], A[1], "Ice arch over the crevasse", yA); I.label(lc[0], lc[1], "High lip"); I.label(H[0], H[1], "Secret: frozen hall", yh + 2); I.label(shelfC[0], shelfC[1], "Flat camp shelf");
        double[] e0 = F.beside(sMouth + 1, side * 5.4), t0 = F.on(sBay - 4), e2 = F.beside(sBay - 7, side * 5.4), t2 = F.on(sEnd), e3 = F.beside(sEnd - 3, side * 4), t3 = F.on(sArch + 4), e4 = {ra[0] * 1.09 - F.on(sMouth)[0] * .09 - 5, ra[1] * 1.09 - F.on(sMouth)[1] * .09}, out = F.on(sMouth + 4), eb = F.beside(sBay + 10, side * 5), tb = F.on(sMouth); I.camera("tunnel mouth", e0, 2, t0, 4); I.camera("nave", e2, 2, t2, 4); I.camera("crevasse", e3, 2, t3, 14); I.camera("deck", e4, 3, out, 8); I.camera("look back", eb, 2, tb, 5);
        I.camera("hall", new double[]{H[0] + 7 * Math.cos(1), H[1] + 7 * Math.sin(1)}, yh, new double[]{H[0] - 6, H[1] - 6}, yh + 3); I.camera("lip", lip, I.feet(lip[0], lip[1]), I.p(7.4, 4.9), ly - 12); I.camera("sea", I.p(1.2, 9.4), 4, I.p(4.3, 3.5), 16); I.camera("sea behind", I.p(9.6, 1.2), 4, I.p(4.8, 3.6), 16); I.camera("roof way", roofAt, I.feet(roofAt[0], roofAt[1]), lip, yl + 1); I.camera("arch", a[3], yA, F.beside(sArch - 14, -side * 7), yA + 9); I.camera("camp", new double[]{shelfC[0] + 6, shelfC[1] + 6}, 3, hut == null ? shelfC : new double[]{hut.px(0, 0), hut.pz(0, 0)}, 4); I.camera("pier", new double[]{shelfC[0] + px * (pe + 16) + pz * 7, shelfC[1] + pz * (pe + 16) + px * 7}, 2, shelfC, 5); I.camera("hut", hut == null ? shelfC : new double[]{hut.px(0, -1), hut.pz(0, -1)}, 3, hut == null ? H : new double[]{hut.px(0, -6), hut.pz(0, -6)}, 4); I.camera("crown", c1, yc, H, yc + 4);
        I.pitch = 27; I.light = p.light; I.zoom = 1.15; I.atY = 10; return I;
    }
    private static double[] mid(ShoreKit I, double x, double z, double y) { double[] o = I.p(x, z); return new double[]{o[0], y, o[1]}; }
    private static double at(ShoreKit.Track t, double[] q) { double b = 1e9, s = 0; for (double k = 0; k < t.length; k += .5) { double[] o = t.on(k); double d = hypot(o[0] - q[0], o[1] - q[1]); if (d < b) { b = d; s = k; } } return s; }
    /** Blocks from the edge of a shard, + inside. */
    private static double[] edge(ShoreKit I, Shard s, double[] warp) { double[] d = s.line.length == 1 ? I.field((x, z, c) -> hypot(x - s.line[0][0], z - s.line[0][1])) : I.seg(s.line).d(); return I.field((x, z, c) -> s.r - d[c] + warp[c]); }
}
