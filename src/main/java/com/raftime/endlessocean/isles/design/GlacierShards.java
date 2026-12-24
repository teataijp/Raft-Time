package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Glacier Shards: a tilted main berg with a tunnel under it, one great flat plate, shards calving away. Port of small.py glacier_shards. */
public final class GlacierShards implements Blueprint {
    private record P(String n, Mat[] b, Mat core, String light) {}
    private static final P[] PAL = {
        new P("clean blue ice", new Mat[]{PACKED_ICE, ICE, PACKED_ICE, SNOW, ICE}, STONE, "day"), new P("ash-banded ice, sunset", new Mat[]{PACKED_ICE, ICE, TUFF, ICE, SNOW, PACKED_ICE}, BASALT, "sunset"), new P("deep blue ice, night", new Mat[]{PACKED_ICE, BLUE_ICE, PACKED_ICE, ICE}, DEEPSLATE, "night")};

    @Override public Volume build(long seed) {
        final int n = 210, ny = 112; SmallKit I = new SmallKit(n, ny, seed, 34); Rng r = I.r; P p = PAL[mod((int) seed - 1, 3)]; I.pal = p.n; I.own = true; I.temp = -.85; I.humid = 0; double[] U = I.U, W = I.W; final long sd = seed * 23; final int S = I.sea, sg = r.random() < .5 ? 1 : -1;
        double[] wu = I.field((x, z, c) -> U[c] + 5 * fbm(x / 26, z / 26, sd + 1, 3) + 1.3 * fbm(x / 5, z / 5, sd + 30, 2)), ww = I.field((x, z, c) -> W[c] + 5 * fbm(x / 26, z / 26, sd + 2, 3) + 1.3 * fbm(x / 5, z / 5, sd + 31, 2));
        // main berg behind, one great flat plate beside it, shards calving away toward the viewer
        final double mu = sg * -20, mw = -26, fu = sg * 34, fw = -14; List<double[]> P0 = new ArrayList<>(); P0.add(new double[]{mu, mw}); P0.add(new double[]{fu, fw});
        for (int t = 0; P0.size() < 14 + mod((int) seed, 3) * 2 && t < 900; t++) { double a = r.uniform(-88, 88), b = r.uniform(-74, 84), dd = hypot(a - mu, b - mw), near = 1e9; for (double[] o : P0) near = Math.min(near, hypot(a - o[0], b - o[1])); if (hypot(a / 88, (b - 2) / 80) < 1 && near > 19 + .05 * dd && dd > 33 && !(Math.abs(a - mu - sg * 4) < 22 && b > mw - 64 && b < mw + 62) && hypot(a - fu, b - fw) > 31) P0.add(new double[]{a, b}); }
        int N = P0.size(); double[] wt = new double[N], es = new double[N], rs = new double[N], rad = new double[N], base = new double[N]; wt[0] = 13; wt[1] = 10; for (int i = 2; i < N; i++) wt[i] = r.uniform(-4, 3); for (int i = 0; i < N; i++) { es[i] = r.uniform(.85, 1.2); rs[i] = r.uniform(0, Math.PI); } rad[0] = rad[1] = 99; int[] C = new int[I.n2];
        double[] D = new double[I.n2], D2 = I.field((x, z, c) -> { double d1 = 1e9, d2 = 1e9; int k = 0; for (int i = 0; i < N; i++) { double u = wu[c] - P0.get(i)[0], v = ww[c] - P0.get(i)[1], ct = Math.cos(rs[i]), st = Math.sin(rs[i]), d = hypot((u * ct + v * st) * es[i], (-u * st + v * ct) / es[i]) - wt[i]; if (d < d1) { d2 = d1; d1 = d; k = i; } else if (d < d2) d2 = d; } C[c] = k; D[c] = d1; return d2; });
        for (int i = 2; i < N; i++) rad[i] = r.uniform(9, 17);
        double[] lane = I.seg(U, W, spline(new double[][]{{mu + sg * 4, 22}, {mu + sg * 9, 46}, {mu - sg * 2, 74}, {mu + sg * 6, 118}}, 6)).d(); // open lead from the pool in front of the tunnel out to sea
        double[] inb = I.field((x, z, c) -> { // the last term keeps every plate clear of the edge of the grid
            int k = C[c]; double[] o = P0.get(k); double v = Math.min((D2[c] - D[c]) / 2 - (1.4 + hypot(o[0] - mu, o[1] - mw) * .055 + 1.2 * fbm(U[c] / 15, W[c] / 15, sd + 3, 2)), rad[k] - (D[c] + wt[k])); v = Math.min(v, n / 2. - 11 - Math.max(Math.abs(x), Math.abs(z)) + 3 * fbm(x / 9, z / 9, sd + 60, 2)); if (k > 1) return Math.min(v, lane[c] - 9.5 + 2 * fbm(x / 7, z / 7, sd + 61, 2)); double e = 3 * fbm(U[c] / 8, W[c] / 8, sd + 4, 2);
            return Math.min(v, k == 0 ? 31 + e - hypot((wu[c] - mu) * .95, (ww[c] - mw) * 1.12) : 30 + e - hypot((wu[c] - fu) * .92, ww[c] - fw)); });
        double H = r.uniform(44, 56); base[0] = H * .52; base[1] = r.uniform(11, 14); for (int i = 2; i < N; i++) base[i] = Math.max(4, r.uniform(8, 24) * (1 - .0045 * hypot(P0.get(i)[0] - mu, P0.get(i)[1] - mw))); double[] tx = r.uniform(-.30, .30, N), tz = r.uniform(-.30, .30, N); tx[0] = sg * -r.uniform(.78, .95); tz[0] = r.uniform(.18, .34); tx[1] = r.uniform(-.03, .03); tz[1] = .03;
        // fracture terraces on the main berg, wind-cut snow on the rest
        double[] tilt = I.field((x, z, c) -> tx[C[c]] * (U[c] - P0.get(C[c])[0]) + tz[C[c]] * (W[c] - P0.get(C[c])[1])), top = I.field((x, z, c) -> { int k = C[c]; double t = base[k] + tilt[c] + 1.1 * fbm(U[c] / 13, W[c] / 13, sd + 5, 3) * (k == 1 ? .4 : 1.6); if (k == 0) { t = Math.min(t, H + 3 * fbm(U[c] / 6, W[c] / 6, sd + 6, 2)); double q = Math.floor(t / 7) * 7; t = t * .45 + .55 * (q + 7 * sm(.55, 1, (t - q) / 7)); } return Math.max(t, 2.4); });
        // plate mask in 3D: waterline notch, slightly flaring foot, facetted sides
        double[] h = I.field((x, z, c) -> -15 - 14 * sm(.55, 1.0, hypot(U[c] / n * 2, W[c] / n * 2)) + 3 * fbm(U[c] / 20, W[c] / 20, sd + 7, 3)); I.shelf(h, .86, 1); I.ground(h, p.core); double[] prof = new double[ny]; for (int k = 0; k < ny; k++) { double y = k - S, g = (y - 1) / 1.7; prof[k] = -2.6 * Math.exp(-g * g) + 3.5 * sm(-1, -7, y) - .045 * Math.max(y, 0) + .7 * Math.sin(y * .9); }
        // strata tilt with each plate so the calving reads
        for (int c = 0; c < I.n2; c++) { double s = inb[c] + (vn(U[c] / 4.5, W[c] / 4.5, sd + 8) - .5) * 2.6, t = Math.rint(top[c]), lo = 20 - tilt[c] + 2 * fbm(U[c] / 30, W[c] / 30, sd + 9, 2); for (int k = Math.max(0, S - 29); k < ny && k - S < t; k++) if (s + prof[k] > 0 && I.get(c, k) == 0) { int y = k - S; I.set(c, k, y < 4 && y > -9 ? BLUE_ICE : p.b[mod((int) Math.floor((y + lo) / 3.2), p.b.length)]); } }
        // crevasses: zigzag wedge cuts, blue inside
        Mat[] im = Arrays.copyOf(p.b, p.b.length + 1); im[p.b.length] = BLUE_ICE; boolean[] ice = Mat.set(im); double an = r.uniform(-.5, .5); double[][] c1 = new double[6][], c2 = new double[5][], c3 = new double[6][]; double[] l6 = linspace(-1, 1, 6), l5 = linspace(-.95, .35, 5); double[] su = I.field((x, z, c) -> U[c] + 2 * fbm(U[c] / 5, W[c] / 5, sd + 40, 2)), sw = I.field((x, z, c) -> W[c] + 2 * fbm(U[c] / 5, W[c] / 5, sd + 41, 2));
        for (int i = 0; i < 6; i++) { double k = l6[i], o = i % 2 == 0 ? 3 : -3; c1[i] = new double[]{mu - sg * 4 + 14 * k * Math.sin(an) + o, mw + 34 * k}; c3[i] = new double[]{mu + sg * 13 + o, mw + 30 * k}; } for (int i = 0; i < 5; i++) c2[i] = new double[]{fu + 30 * l5[i], fw - 7 + (i % 2 == 0 ? 4 : -4) + sg * 5 * l5[i]};
        crevasse(I, su, sw, spline(c1, 3), 2.6, H * .42, ice); crevasse(I, su, sw, spline(c2, 3), 1.7, 9, ice); crevasse(I, su, sw, spline(c3, 3), 1.6, 14, ice);
        // snow on every top, bare ice where steep
        int[] f = I.floor(), tp = I.surf(f); double[] rel = I.relief(f, 3); for (int c = 0; c < I.n2; c++) if (f[c] - S + 1 > 3 && rel[c] <= 5 && ice[tp[c]] && fbm(U[c] / 6, W[c] / 6, sd + 10, 2) > -.42) { I.set(c, f[c], SNOW); I.set(c, f[c] - 1, SNOW); }
        // walk-through tunnel under the main berg, from the front pool to the back, lit by glow ice
        double[][] tl = spline(new double[][]{{mu + sg * 3, mw + 42}, {mu + sg * 2, mw + 22}, {mu - sg * 5, mw + 4}, {mu + sg, mw - 14}, {mu + sg * 4, mw - 40}}, 5), T = new double[tl.length][]; for (int i = 0; i < T.length; i++) { double[] o = I.w(tl[i][0], tl[i][1]); T[i] = new double[]{o[0], 4.6 + 1.2 * Math.sin(i * .5), o[1]}; } I.tube(T, 7.4, null); double[] dt = I.seg(U, W, tl).d();
        for (int c = 0; c < I.n2; c++) if (dt[c] < 10.5) for (int k = 0; k < ny; k++) { int y = k - S; if (ice[I.get(c, k)] && hypot(dt[c], y + .5 - 3.6) < 9.4) I.set(c, k, BLUE_ICE); else if (dt[c] < 3.2 && y <= 0 && y > -3 && inb[c] > -3 && I.get(c, k) == 0) I.set(c, k, PACKED_ICE); }
        for (int i = 3; i < T.length - 3; i += 3) for (int s = -1; s < 2; s += 2) I.ball(T[i][0] + s * 5.5, 6 + 2 * (i % 2), T[i][2] + s * 2, 1.1, SEA_LANTERN);
        // frozen chamber off the tunnel: the secret
        double[] K = I.w(mu - sg * 17, mw + 2), M = I.w(mu - sg * 5, mw + 4); I.ball(K[0], 5, K[1], 6.5, null, 5); I.tube(new double[][]{{M[0], 3, M[1]}, {K[0], 3, K[1]}}, 2.3, null); I.tube(new double[][]{{M[0], -1, M[1]}, {K[0], -1, K[1]}}, 1.7, PACKED_ICE); I.ball(K[0], -1.5, K[1], 6, PACKED_ICE, 2);
        for (int i = 0; i < 26; i++) { double q = r.uniform(0, TAU), e = r.uniform(3, 6.2); int g = r.integers(1, 4); for (int y = 1; y <= g; y++) I.put(K[0] + e * Math.cos(q), y, K[1] + e * Math.sin(q), AMETHYST); } I.built(() -> { I.put(K[0], 0, K[1], PACKED_ICE); I.put(K[0], 2, K[1], AIR); }); I.chest(K[0], 1, K[1], "secret"); I.secret(K[0], 1, K[1]);
        // the climb: steps kicked into the low flank of the berg, up to its lip; and a gully cut into the side of the flat plate
        double[][] up = new double[30][], ga = new double[16][]; int[] g0 = I.floor(); double lu0 = mu - sg * 26, lw0 = mw - 4, bl = 0; for (int c = 0; c < I.n2; c++) if (Math.abs(W[c] - mw) < 16 && Math.abs(U[c] - mu) < 34 && C[c] == 0 && g0[c] - S + 1 > bl) { bl = g0[c] - S + 1; lu0 = U[c]; lw0 = W[c]; }
        double[] tip = I.w(lu0 + sg * 3, lw0); double tv = Math.min(bl, I.at(tip[0], tip[1])), sv = Math.signum(mw + 1 - lw0); if (sv == 0) sv = 1; double u0 = lu0 + sg * 3, span = Math.max(44, tv * 1.18);
        // zigzag when the flank is too short for a straight way
        double reach = 46, slip = Math.sqrt(Math.max(0, span * span - reach * reach)); for (int i = 0; i < 30; i++) { double t = i / 29., b = (t < .5 ? t : 1 - t) * slip * sv; double[] o = I.w(u0 + sg * reach * (1 - t), lw0 + b); up[i] = new double[]{o[0], 1 + (tv - 1) * t, o[1]}; }
        Small.climb(I, up, 1.7, 5, 4, SNOW, PACKED_ICE); boolean[] open = Small.open(I); int f0 = Small.best(I, (x, z, c) -> open[c], (x, z, c) -> hypot(x - up[0][0], z - up[0][2])); Small.climb(I, new double[][]{{I.X[f0], 1, I.Z[f0]}, up[0]}, 1.7, 5, 3, SNOW, PACKED_ICE);
        double[] side = I.w(fu + sg * 2, fw + 34), hub = I.w(fu, fw); int foot = Small.best(I, (x, z, c) -> open[c] && (U[c] - fu) * sg > -6, (x, z, c) -> hypot(x - side[0], z - side[1])); double fx = I.X[foot], fz = I.Z[foot], hl = hypot(hub[0] - fx, hub[1] - fz), hx = (hub[0] - fx) / hl, hz = (hub[1] - fz) / hl, pl = 0, run = 20;
        for (double e = 18; e < 30; e++) { int y = I.at(fx + hx * e, fz + hz * e); if (y > pl && y * 1.2 < e) { pl = y; run = e; } } if (pl == 0) pl = I.at(fx + hx * run, fz + hz * run); for (int i = 0; i < 16; i++) { double t = i / 15.; ga[i] = new double[]{fx + hx * run * t, 1 + (pl - 1) * t, fz + hz * run * t}; } Small.climb(I, ga, 1.8, 5, 14, SNOW, PACKED_ICE);
        double[] room = Small.flat(I, I.mask((x, z, c) -> C[c] == 1 && inb[c] > 3), 8, 18);
        // snow country on the ice, but only a cold sea between: a frozen ocean would close the leads with an ice sheet and set its own icebergs among the shards
        int[] gf = I.floor(); I.climate(4, (x, z, c) -> gf[c] >= S ? -.85 : -.32, (x, z, c) -> 0, (x, z, c) -> 0, (x, z, c) -> gf[c] >= S);
        // brash ice, each piece awash in the water
        I.flood(); int nb = 0; for (int t = 0; t < 500; t++) {
            double a = r.uniform(-92, 92), b = r.uniform(-60, 94); double[] o = I.w(a, b); int i = (int) (o[1] + n / 2.), j = (int) (o[0] + n / 2.); if (!(i > 4 && i < n - 5 && j > 4 && j < n - 5 && hypot(a, b) < n * .45)) continue; boolean ok = true; for (int z = i - 5; ok && z < i + 6; z++) for (int x = j - 5; x < j + 6; x++) if (!I.is(z * n + x, S - 1, WATER)) { ok = false; break; } if (!ok) continue;
            double R = r.uniform(1.1, 3.4); I.rock(o[0], -.6, o[1], R, r.random() < .6 ? PACKED_ICE : ICE, R * .62, false); for (int z = i - 4; z < i + 5; z++) for (int x = j - 4; x < j + 5; x++) if (hypot(z - i, x - j) < R * .95) for (int y = S - 2; y < S; y++) if (I.is(z * n + x, y, WATER)) I.set(z * n + x, y, BLUE_ICE); if (++nb >= 30) break;
        }
        // pressure spires and a few frozen pines sheltered beside the berg
        int ns = r.integers(5, 9); for (int i = 0; i < ns; i++) { double a = mu + sg * r.uniform(-24, 24), b = mw + r.uniform(-22, 20); double[] o = I.w(a, b); int y = I.at(o[0], o[1]); if (y > 8 && Math.min(dist(o[0], o[1], flat2(up)), dist(o[0], o[1], flat2(ga))) > 5 && rough(I, I.cell(o[0], o[1])) < 6) { double g = r.uniform(4, 9); I.cyl(o[0], y - 2, y + g, o[1], r.uniform(1.4, 2.4), PACKED_ICE, .3); } }
        I.plant(new String[]{"pine"}, .02, Opt.o().size(.55, .85).where((x, z, c) -> hypot(U[c] - fu, W[c] - fw) > 12 && C[c] == 1 && inb[c] > 5 ? 1 : 0).lo(8).flat(2).gap(5).on(SNOW));
        double lu = mu + sg * 3, lw = mw + 50; double[] ra = I.w(lu + sg * 4, lw + 2); I.raft(ra[0], ra[1]); I.lab(lu, lw, "Landing: brash-ice pool", 0); I.lab(mu + sg * 2, mw + 24, "Ice tunnel mouth", 4); I.lab(mu - sg * 17, mw - 6, "Tilted main berg, high lip"); I.lab(fu, fw, "Great flat plate"); I.lab(mu - sg * 4, mw + 12, "Blue crevasse"); I.lab(mu - sg * 17, mw + 6, "Secret: frozen chamber", 5);
        double tx0 = up[29][0], tz0 = up[29][2]; int lip = Small.best(I, (x, z, c) -> hypot(x - tx0, z - tz0) < 3, (x, z, c) -> hypot(x - tx0, z - tz0)); Small.chest(I, lip, "main"); int[] pf = I.floor(); double[] pr = I.relief(pf, 3); int mid = Small.best(I, (x, z, c) -> C[c] == 1 && inb[c] > 4 && pr[c] <= 1 && I.is(c, pf[c], SNOW), (x, z, c) -> -hypot(x - ga[15][0], z - ga[15][2])); if (mid >= 0) Small.chest(I, mid, "side");
        // landing: the ice floor in the tunnel's mouth
        double[] mo = I.w(tl[4][0], tl[4][1]); int lc = Small.best(I, (x, z, c) -> pf[c] >= S - 1 && pf[c] < S + 2 && hypot(x - mo[0], z - mo[1]) < 14, (x, z, c) -> hypot(x - mo[0], z - mo[1])); double[] ld = lc < 0 ? new double[]{ra[0], ra[1]} : new double[]{I.X[lc], I.Z[lc]}; I.landing(ld[0], ld[1], 5); if (room != null) I.site(room[0], room[1], (int) room[2]); I.protect(Math.min(T[0][0], T[T.length - 1][0]) - 8, -3, Math.min(T[0][2], T[T.length - 1][2]) - 8, Math.max(T[0][0], T[T.length - 1][0]) + 8, 13, Math.max(T[0][2], T[T.length - 1][2]) + 8);
        double[] back = I.w(tl[tl.length - 5][0], tl[tl.length - 5][1]); I.mustSail("brash pool", ra[0], ra[1], 7); I.mustWalk("through the tunnel", ld[0], ld[1], back[0], 1, back[1], 5); I.mustWalk("frozen chamber", ld[0], ld[1], K[0], 1, K[1], 3); I.mustWalk("steps to the lip", ld[0], ld[1], I.X[lip], I.Z[lip], 3); I.mustWalk("gully to the flat plate", ld[0], ld[1], ga[15][0], ga[15][2], 4);
        I.yaw = I.ang + sg * r.uniform(2, 12); I.pitch = 27; I.light = p.light; I.zoom = 1.2; I.atX = I.w(0, 6)[0]; I.atY = 10; I.atZ = I.w(0, 6)[1]; return I;
    }
    private static double[][] flat2(double[][] p) { double[][] o = new double[p.length][]; for (int i = 0; i < p.length; i++) o[i] = new double[]{p[i][0], p[i][2]}; return o; }
    /** Largest step within one block, over a 5 x 5 patch. */
    private static int rough(Volume I, int c) { int m = 0; for (int i = -2; i < 3; i++) for (int j = -2; j < 3; j++) { int lo = 999, hi = 0; for (int a = Math.max(-2, i - 1); a <= Math.min(2, i + 1); a++) for (int b = Math.max(-2, j - 1); b <= Math.min(2, j + 1); b++) { int y = I.floor(c + a * I.nx + b); lo = Math.min(lo, y); hi = Math.max(hi, y); } m = Math.max(m, hi - lo); } return m; }
    private static void crevasse(SmallKit I, double[] su, double[] sw, double[][] pts, double w, double depth, boolean[] ice) {
        Volume.Line l = I.seg(su, sw, pts); int S = I.sea; for (int c = 0; c < I.n2; c++) {
            double t = Math.sqrt(Math.sin(Math.PI * clip(l.t()[c], 0, 1))), d = l.d()[c]; int f = I.floor(c) - S + 1; if (!(d < w * t + 2.6) || f <= 3) continue; double lo = Math.max(f - depth * t, 1);
            for (int k = Math.max(0, S + (int) lo - 3); k < I.ny; k++) { int y = k - S; if (!ice[I.get(c, k)]) continue; double wd = w * t * Math.pow(clip((y - lo) / (f - lo + .1), 0, 1), .7); if (d < wd && y > lo) I.set(c, k, AIR); else if (d < wd + 1.7 && y > lo - 2 && y < f - 1.5) I.set(c, k, BLUE_ICE); } }
    }
}
