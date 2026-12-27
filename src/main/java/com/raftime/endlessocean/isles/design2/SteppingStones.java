package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.MidKit.*;

/**
 * 051 Stepping Stones. A drowned headland thins out into a crooked chain of islets: andesite caps on tuff pedestals, joined by ledges with steps of one block that stay dry at high tide.
 * The last promontory ends in a wall with a keyhole through it, in line with the first rock. Behind it a blowhole drops into a grotto with a slit of daylight behind the ladder.
 */
public final class SteppingStones implements Blueprint {
    private record P(String n, Mat g, String[] t, double dens, double temp, double humid) {}
    private static final P[] PAL = {new P("palm green", GRASS_LUSH, new String[]{"oak", "bush", "oak"}, .022, .36, .2), new P("sea meadow", GRASS, new String[]{"oak", "birch", "bush"}, .022, .1, .1), new P("dry coast", GRASS_DRY, new String[]{"acacia", "bush", "acacia"}, .016, .5, -.4)};
    private record Pad(double x, double z, double r, int top) {}

    @Override public Volume build(long seed) {
        final int n = 336; MidKit I = new MidKit(n, 92, seed, 24); Rng r = I.r; P p = PAL[mod((int) seed - 1, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; final int S = I.sea, ny = I.ny;
        Sketch plan = new Sketch("14.1726 13.3544 24.5463 26.7372 12.86 11.65 11.55", 290, seed); double[] sk = plan.field(I); I.edit(sk, (v, x, z, c) -> v + .6 * fbm(x / 22, z / 22, seed + 1, 3) + .25 * fbm(x / 8, z / 8, seed + 2, 2));
        double[] A = plan.spot("17"), M = mid(A, plan.spot("26"), .45), F = plan.spot("72"), G = plan.spot("35"); double a = dir(G, F), ca = Math.cos(a), sa = Math.sin(a); // a = the line of sight from the first rock through the keyhole
        double[] u = I.field((x, z, c) -> (x - F[0]) * ca + (z - F[1]) * sa), w = I.field((x, z, c) -> -(x - F[0]) * sa + (z - F[1]) * ca), fr = I.field((x, z, c) -> hypot(u[c] - 6, w[c]));
        double ha = r.uniform(11, 13), H = r.uniform(33, 38), half = r.uniform(21, 25);
        I.edit(sk, (v, x, z, c) -> { double k = 1 - sm(.55, 1.1, hypot((u[c] - 5) / 34, w[c] / 32) + .14 * fbm(x / 11, z / 11, seed + 3, 2)), m = 1 - sm(24, 40, hypot(x - M[0], z - M[1]) + 5 * fbm(x / 13, z / 13, seed + 4, 2)); return Math.max(v > -.5 ? Math.max(-1, Math.min(v - 2.9, 1.6)) : v - .5, Math.max(3.4 * k - .4, 2.4 * m - .4)); }); // what is left of the drowned headland between the two ends: rocks
        double[] out = I.sdist(I.mask((x, z, c) -> sk[c] <= 0));
        double[][] way = curve(new double[][]{A, plan.spot("26"), G, plan.spot("44"), plan.spot("54"), plan.spot("63"), mid(plan.spot("63"), new double[]{F[0] - ca * 24, F[1] - sa * 24}, .6), {F[0] - ca * 15, F[1] - sa * 15}, {F[0] - ca * 6, F[1] - sa * 6}}, 1); Line wl = I.seg(way);
        double[] h = I.field((x, z, c) -> {
            if (out[c] > 0) return Math.max(I.sea(out[c], x, z), -5 - 9 * sm(14, 40, wl.d()[c]) - 12 * sm(30, 60, wl.d()[c])) - (out[c] < 9 && u[c] > 10 && fr[c] < 60 ? 3 : 0); double in = -out[c], v = pw(sk[c], 0, .9, .5, 3, 1.4, 6, 2.6, 9, 4.2, 14, 6.5, 22) + 1.8 * fbm(x / 13, z / 13, seed + 5, 2) * sm(3, 9, in), bold = sm(40, 26, fr[c]);
            v = Math.max(v, (ha + 1.6 * fbm(x / 9, z / 9, seed + 6, 2)) * bold); return Math.min(v, .9 + in * (.45 + .5 * Math.max(0, I.bays(x, z)) + 2.6 * bold) + 3 * Math.max(0, in - 12)); });
        double mh = r.integers(6, 9); double[] mq = I.field((x, z, c) -> hypot(x - M[0], z - M[1]) + 3 * fbm(x / 12, z / 12, seed + 7, 2)); I.edit(h, (v, x, z, c) -> { double k = 1 - sm(15, 25, mq[c]); return out[c] > -3 ? v : v * (1 - k) + (mh + .5 * fbm(x / 15, z / 15, seed + 8, 2)) * k; });
        double t0 = dir(F, M), R0 = I.shore(sk, M, t0 + .5); double[] bay = off(M, t0 + .5, R0); I.coast(h, .8, bay, new double[]{F[0], F[1]}); I.edit(h, (v, x, z, c) -> { double e = hypot(x - bay[0], z - bay[1]) + 3 * fbm(x / 9, z / 9, seed + 9, 2); return e < 26 ? Math.min(v, (e - 12) * .36) : v; }); double[] bi = off(bay, t0 + .5 + Math.PI, 14);
        boolean[] tr = I.trail(h, new double[][]{bi, mid(bi, M, .5), M, plan.spot("26")}, 3, 3, null, 4); double[][] up = dry(I.way);
        // ---- the wall with the keyhole: sheer, waisted like a sail, seated in the headland
        double lean = r.uniform(-.12, .12); I.edit(h, (v, x, z, c) -> { double q = Math.abs(w[c]) / half, e = Math.abs(u[c] - 1.5 * Math.sin(w[c] / 9)), th = 5.4 - 1.4 * q + 1.2 * fbm(x / 6, z / 6, seed + 10, 2); if (q > 1.25 || e > th + 3) return v; double top = H * (1 + lean * w[c] / half) * Math.pow(Math.max(0, 1 - Math.pow(q / 1.22, 3.2)), .5) + 2.4 * fbm(w[c] / 5, u[c] / 9, seed + 11, 2); return Math.max(v, top - Math.max(0, e - th) * 6); });
        I.ground(h); int s1 = 12, s2 = (int) (H * .66); int nb = 7 + mod((int) seed, 3); for (int c = 0; c < I.n2; c++) for (int y = 0; y < ny; y++) if (I.is(c, y, STONE)) { int k = y - S, b = (int) Math.floor(k + 1.6 * fbm(I.X[c] / 30, I.Z[c] / 30, seed + 12, 2)); boolean wall = Math.abs(u[c]) < 9 && Math.abs(w[c]) < half * 1.3; I.set(c, y, wall && (k == s1 || k == s1 + 1 || k == s2 || k == s2 + 1) ? CALCITE : mod(b, nb) < 2 ? ANDESITE : mod(b, nb * 3) == 4 ? STONE : TUFF); }
        double kw = r.uniform(2.6, 3.1), kr = r.uniform(5.4, 6.4), ky = H * .57; int kf = (int) Math.rint(ha) - 1; for (int c = 0; c < I.n2; c++) if (Math.abs(u[c]) < 13 && Math.abs(w[c]) < 9) for (int y = kf; y < H; y++) if (y < ky && Math.abs(w[c]) < kw || hypot(w[c], y - ky) < kr) I.drop(c, S + y);
        return chain(I, r, p, plan, F, G, M, a, u, w, fr, sk, out, h, way, bi, up, tr, mq, mh, ha, H, half, kf, ky);
    }

    private Volume chain(MidKit I, Rng r, P p, Sketch plan, double[] F, double[] G, double[] M, double a, double[] u, double[] w, double[] fr, double[] sk, double[] out, double[] h, double[][] way, double[] bi, double[][] up, boolean[] tr, double[] mq, double mh, double ha, double H, double half, int kf, double ky) {
        final int S = I.sea, ny = I.ny; final long seed = I.seed; double ca = Math.cos(a), sa = Math.sin(a);
        // ---- the grotto under the lookout, its shaft on a wall that is left standing in the slit
        double[] q = {Math.floor(F[0] + ca * 17) + .5, Math.floor(F[1] + sa * 17) + .5}; int[] D = {1, -1, I.nx, -I.nx}; double[][] V = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}; int d = 0; double least = 1e9; for (int i = 0; i < 4; i++) { if (V[i][0] * ca + V[i][1] * sa < -.3) continue; double k = I.shore(sk, q, Math.atan2(V[i][1], V[i][0])); if (k < least) { least = k; d = i; } }
        double dx = V[d][0], dz = V[d][1]; int lv = I.at(q[0], q[1]); double gx = q[0] - dx * 2, gz = q[1] - dz * 2; double roof = Math.min(8, lv - 5); I.sdf((x, y, z) -> { double k = .15 * fbm(x / 5, z / 5 + y * .2, seed + 21, 2); return Math.sqrt(Math.pow((x - gx) / 9, 2) + Math.pow((z - gz) / 9, 2) + Math.pow((y - 1) / (y > 1 ? roof - 1 : 7), 2)) - 1 + k; }, null, gx - 12, gx + 12, -7, roof + 1, gz - 12, gz + 12);
        for (double k = 0; k < least + 12; k++) for (double e = -2.5; e <= 2.5; e += .5) { double x = q[0] + dx * k - dz * e, z = q[1] + dz * k + dx * e; int c = I.cell(x, z), top = (int) (6 - Math.abs(e) * .8 + fbm(k / 6, e, seed + 22, 1)); for (int y = S - 5; y < S + top; y++) I.drop(c, y); }
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = S - 4; y < S + lv + 2; y++) I.drop(I.cell(q[0] + x, q[1] + z), y);
        int cp = I.cell(q[0] + dx * 2, q[1] + dz * 2), cl = I.cell(q[0] + dx, q[1] + dz); for (int e = -1; e <= 1; e++) { int c = cp + e * (dx != 0 ? I.nx : 1); for (int y = 1; y < S + lv; y++) if (e == 0 || y > S + 5) I.set(c, y, mod(y, 7) < 2 ? ANDESITE : TUFF); }
        // ---- the pads: broad caps, waisted pedestals that widen toward the sea floor
        List<Pad> pads = new ArrayList<>(); int N = way.length; double[] hp = new double[N]; boolean[] cap = new boolean[I.n2]; int i0 = 0; while (i0 < N - 1 && gap(way[i0], plan.spot("26")) > 9) i0++; double next = i0 + 10; int last = (int) mh;
        for (int i = i0; i < N - 24; i++) { if (i < next) continue; double rad = r.uniform(4.4, 7.6), side = r.uniform(-2.5, 2.5); double[] o = way[i], e = way[Math.min(N - 1, i + 1)]; double x = o[0] - (e[1] - o[1]) * side, z = o[1] + (e[0] - o[0]) * side, g = I.samp(h, x, z); int top = clip(last + r.integers(-3, 4), 4, 9); if (g > 5.5) { next = i + 6; last = (int) g; continue; } last = top; next = i + rad * 2 + r.uniform(4, 9); pads.add(new Pad(x, z, rad, top)); }
        for (int k = 0; k < 7; k++) { double[] o = way[r.integers(i0, N - 30)]; double t = r.uniform(0, TAU), l = r.uniform(15, 26), rad = r.uniform(3, 6); double x = o[0] + Math.cos(t) * l, z = o[1] + Math.sin(t) * l; if (I.samp(out, x, z) < 7) continue; boolean ok = true; for (Pad b : pads) ok &= hypot(b.x - x, b.z - z) > b.r + rad + 8; if (ok) pads.add(new Pad(x, z, rad, r.integers(3, 12))); } // strays beside the chain
        for (Pad b : pads) { double f0 = Math.min(-3, I.samp(h, b.x, b.z)), s = 100 * hash((long) b.x, (long) b.z, seed); for (int c = 0; c < I.n2; c++) { double l = hypot(I.X[c] - b.x, I.Z[c] - b.z); if (l > b.r * 2) continue; double t = Math.atan2(I.Z[c] - b.z, I.X[c] - b.x), k = l / (1 + .22 * I.ang(t, 1.6, (int) s, 2)); for (int y = 1; y < S + b.top; y++) { int e = S + b.top - 1 - y; double R = e < 2 ? b.r + .7 - (e == 0 ? .5 : 0) : b.r * (.66 + .62 * Math.pow(e / (b.top - f0 + 2), 1.3)); if (k < R && !I.hard(c, y)) I.set(c, y, e < 2 ? ANDESITE : mod(y, 9) == 3 ? ANDESITE : TUFF); } if (k < b.r + .7) cap[c] = true; } }
        // ---- the ledge from pad to pad on small piles, never lower than three blocks
        for (int i = 0; i < N; i++) { double g = Math.max(3, Math.min(I.samp(h, way[i]), 14)); for (Pad b : pads) if (hypot(b.x - way[i][0], b.z - way[i][1]) < b.r - .6) g = b.top; hp[i] = i > N - 14 ? kf : g; }
        double[] g = new double[N]; for (int i = 0; i < N; i++) { g[i] = 1e9; for (int j = 0; j < N; j++) g[i] = Math.min(g[i], Math.max(hp[j], 3) + .7 * Math.abs(i - j)); } double[][] ledge = new double[N - i0][]; for (int i = i0; i < N; i++) ledge[i - i0] = new double[]{way[i][0], way[i][1], g[i]};
        for (int i = 2; i < ledge.length; i += 4) { double[] o = ledge[i]; for (int c = 0; c < I.n2; c++) { double l = hypot(I.X[c] - o[0], I.Z[c] - o[1]); if (l > 4.5) continue; for (int y = 1; y < S + (int) o[2] - 1; y++) if (!I.hard(c, y) && l < 1.5 + .11 * (S + o[2] - y)) I.set(c, y, TUFF); } }
        I.tidy(200);
        // ---- cover
        byte[] T = new byte[I.n2]; for (int c = 0; c < I.n2; c++) T[c] = (fbm(I.X[c] / 12, I.Z[c] / 12, seed + 31, 2) > .3 ? MOSS : p.g).id; int[] f = I.floor(); I.skin(T, Opt.o().on(STONE, ANDESITE, TUFF).depth(3).beach(SAND).bed(SAND).slope(2.1).where((x, z, c) -> { for (Pad b : pads) { double l = hypot(b.x - x, b.z - z); if (l < b.r + 3) return b.r > 6 && l < b.r * .5 ? 1 : 0; } return Math.abs(u[c]) < 9 && f[c] > S + ha + 5 ? 0 : 1; })); I.shore(p.g, SAND, GRAVEL); I.path(xz(up), 2.6, PATH); I.flood();
        double[][] thr = {{F[0] - ca * 7, F[1] - sa * 7, kf}, {F[0] + ca * 7, F[1] + sa * 7, kf}, {q[0] - ca * 5, q[1] - sa * 5, lv}}; I.treads(2.6, ANDESITE, 4, ease(ledge), ease(thr));
        // ---- the ladder, and a worn kerb round the hole
        I.built(() -> { String fc = d(dx, dz); for (int y = S - 4; y < S + lv; y++) if (!I.hard(cl, y) && I.hard(cp, y)) I.lay(cl, y, "ladder[facing=" + fc + ",waterlogged=" + (y < S) + "]", y < S ? KELP : VINE); for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (Math.max(Math.abs(x), Math.abs(z)) == 2) { int c = I.cell(q[0] + x, q[1] + z); if (I.hard(c, S + lv - 1)) I.lay(c, S + lv - 1, (x + z & 1) == 0 ? "polished_andesite" : "andesite", ANDESITE); } });
        double[] lg = {gx - dx * 5, gz - dz * 5}; int ly = 1; for (int c = 0; c < I.n2; c++) { double l = hypot(I.X[c] - lg[0], I.Z[c] - lg[1]); if (l > 6.5) continue; for (int y = S + ly - 1; y > 1 && l < 3.6 + .3 * (S - y); y--) if (!I.hard(c, y)) I.set(c, y, TUFF); if (l < 3) for (int y = S + ly; y < S + ly + 3; y++) if (I.hard(c, y)) I.drop(c, y); }
        // ---- life
        boolean[] no = I.grow(I.mask((x, z, c) -> tr[c] || cap[c]), 2); I.plant(p.t, p.dens, Trees.of((x, z, c) -> !no[c] && fr[c] > 16 && mq[c] > 14 && Math.abs(w[c]) > 13 ? sm(-.3, .3, fbm(x / 20, z / 20, seed + 32, 2)) : 0).gap(4, 3)); I.plant("bush", .03, Trees.of((x, z, c) -> !no[c] && mq[c] > 13 && Math.abs(u[c]) > 9 && Math.abs(w[c]) > 7 ? 1 : 0).gap(3, 3).size(.6, 1)); I.vines(.05, 2, 6, 0, (x, z, c) -> fr[c] < 40 ? .6 : .3); I.talus(.02, new Mat[]{TUFF, ANDESITE}, 1.1, 2.4, (x, z, c) -> fr[c] > 16 ? 1 : 0, 8, -4); I.coral(.12, (x, z, c) -> out[c] > 5 ? 1 : 0);
        I.sweep(300); I.arrive(I.beach(bi[0], bi[1]), 6); I.loot(lg[0], ly, lg[1], "secret"); I.cache("main", off(q, a, 6), 16, BRICK_MOSSY, ANDESITE); I.cache("side", plan.spot("63"), 34, ANDESITE, GRAVEL); I.cache("side", off(M, a + 2, 24), 34, ANDESITE, GRAVEL);
        int m = ledge.length; I.route("to the building flat", M, 14); I.route("dry over the stones", ledge[m / 2][0], ledge[m / 2][2], ledge[m / 2][1], 2.5); I.route("through the keyhole", F[0] + ca * 3, kf, F[1] + sa * 3, 3); I.route("up to the lookout", q[0] - ca * 5, lv, q[1] - sa * 5, 3); I.secret(lg[0], ly, lg[1]); I.route("spray grotto by swimming", lg[0], ly, lg[1], 3.5);
        double[] sl = {q[0] + dx * (least + 14), q[1] + dz * (least + 14)}; I.mustSail("off the grotto's slit", sl[0], sl[1], 12); I.hook("mist", q[0], lv, q[1], 3); I.keep(F, half + 8, -8, H + 6); I.keep(q, 15, -9, lv + 6); for (Pad b : pads) I.keep(new double[]{b.x, b.z}, b.r + 2, -9, b.top + 6); for (int i = 0; i < m; i += 12) I.keep(ledge[i], 7, -4, ledge[i][2] + 5); I.sweep(80); I.plot(M); I.plots(1);
        double[] ra = off(ledge[m / 3], a - Math.PI / 2, 40); I.raft(ra[0], ra[1]); I.cam(a - Math.PI / 2 - .35, 0, 24, "day", 1.2, 10); I.label(bi, "Landing"); I.label(M, "Building flat"); I.label(F[0], F[1], "Keyhole arch", (int) H); I.label(ledge[m / 2][0], ledge[m / 2][1], "The stones", 8); I.label(q[0], q[1], "Blowhole", lv); I.label(lg[0], lg[1], "Secret: spray grotto", ly);
        double[] o1 = ledge[m / 5], o2 = ledge[Math.max(0, m - 42)]; I.shot("first rock", o1, o1[2] + 3, F, 14); I.shot("the stones", ledge[m / 3], ledge[m / 3][2] + 2, ledge[m * 2 / 3], ledge[m * 2 / 3][2]); I.shot("keyhole", o2, o2[2] + 3, F, 15); I.shot("grotto", lg, ly + 2, q, 3); I.shot("lookout", off(q, a, 9), lv + 2, F, 14); return I;
    }
    /** The way a ladder looks that hangs on the wall in direction (dx, dz). */
    private static String d(double dx, double dz) { return dx > 0 ? "west" : dx < 0 ? "east" : dz > 0 ? "north" : "south"; }
    private static double[][] xz(double[][] p) { double[][] q = new double[p.length][]; for (int i = 0; i < p.length; i++) q[i] = new double[]{p[i][0], p[i][1]}; return q; }
}
