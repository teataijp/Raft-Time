package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.MediumKit.*;

/** The Sundered Geode: a hill-sized geode broken open toward the sea, crystals round a pool a raft can enter, the fallen piece in the bay. Port of medium.py geode. */
public final class SunderedGeode implements Blueprint {
    private record P(String n, Mat[] cm, Mat[] ba, Mat g, String[] t, Mat lamp, double temp, double humid) {}
    private static final P[] PAL = {
        new P("amethyst", new Mat[]{PURPUR, AMETHYST, PURPUR, PURPUR, AMETHYST, PURPUR}, new Mat[]{CALCITE, TERRACOTTA_WHITE, PURPUR, CALCITE, ANDESITE}, GRASS, new String[]{"birch", "oak", "cherry"}, AMETHYST, 0, 0),
        new P("citrine", new Mat[]{GOLD, TERRACOTTA_YELLOW, GOLD, GLOWSTONE, TERRACOTTA_YELLOW, GOLD}, new Mat[]{CALCITE, TERRACOTTA_YELLOW, SANDSTONE, TERRACOTTA_ORANGE, CALCITE}, GRASS_DRY, new String[]{"acacia", "gold", "oak"}, GLOWSTONE, .36, -.5),
        new P("ice diamond", new Mat[]{DIAMOND, PACKED_ICE, BLUE_ICE}, new Mat[]{CALCITE, PACKED_ICE, QUARTZ, BLUE_ICE, CALCITE}, GRASS_COLD, new String[]{"pine", "pine", "birch"}, SEA_LANTERN, -.72, .1),
        new P("sea jade", new Mat[]{PRISMARINE_BRICK, VERDIGRIS, PRISMARINE_BRICK, SEA_LANTERN, VERDIGRIS, PRISMARINE}, new Mat[]{CALCITE, PRISMARINE, QUARTZ, PRISMARINE_DARK, CALCITE}, GRASS_LUSH, new String[]{"jungle", "palm", "oak"}, SEA_LANTERN, .36, .62)};

    @Override public Volume build(long seed) {
        final int n = 236; MediumKit I = new MediumKit(n, 128, seed, 22); Rng r = I.r; P p = PAL[mod((int) seed - 1, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; int S = I.sea; Mat[] CM = p.cm, BA = p.ba;
        double a = r.uniform(0, TAU), Cr = r.uniform(88, 94); double[] wx = I.warp(28, 8, 1), wz = I.warpZ(28, 8, 1), th = I.field((x, z, c) -> Math.atan2(wz[c], wx[c])), q = I.field((x, z, c) -> { double e = adiff(th[c], a) / .38; return hypot(wx[c], wz[c]) / (Cr * (1 + .20 * I.ang(th[c], 1.4, 2)) * (1 - .12 * Math.exp(-e * e))); });
        double gu = -r.uniform(14, 22), gw = r.uniform(-7, 7), Rx = r.uniform(47, 53), Ry = r.uniform(56, 66), Rz = r.uniform(43, 50), cy = r.uniform(9, 14), tilt = r.uniform(-.16, .16); double[] g0 = wor(a, gu, gw), A = I.along(a), B = I.across(a), U0 = I.field((x, z, c) -> A[c] - gu), V = I.field((x, z, c) -> B[c] - gw), gr = I.field((x, z, c) -> hypot(U0[c] / Rx, V[c] / Rz));
        double[] h = I.field((x, z, c) -> q[c] < 1 ? 3 + 7 * sm(1, .55, q[c]) + 2.5 * fbm(x / 20, z / 20, seed + 3) * sm(1, .8, q[c]) + sm(1.55, .98, gr[c] + .10 * fbm(x / 14, z / 14, seed + 4)) * (9 + 22 * sm(-.1, -.9, Math.cos(Math.atan2(V[c], U0[c])))) : 2 - 24 * sm(1, 1.3, q[c]));
        int s = r.choice(-1, 1); double[] ft = pol(a + s * r.uniform(1.45, 1.75), Cr * .70), fq = I.field((x, z, c) -> hypot(x - ft[0] + 3 * fbm(x / 11, z / 11, 3), z - ft[1])); I.edit(h, (v, x, z, c) -> { double k = 1 - sm(16, 25, fq[c]); return v * (1 - k) + 7 * k; });
        // inlet that reaches the mouth of the geode
        Line ip = I.seg(curve(new double[][]{wor(a, Cr * 1.15, r.uniform(-8, 8)), wor(a, Cr * .72, r.uniform(-9, 9)), wor(a, gu + Rx * .62, 0)})); I.edit(h, (v, x, z, c) -> Math.min(v, Math.max(-6, -6 + Math.max(ip.d()[c] - (13 - 7 * ip.t()[c]) + 4 + 6 * fbm(x / 11, z / 11, seed + 19), 0) * (.62 + .3 * fbm(x / 19, z / 19, seed + 18))))); I.ground(h);
        Volume.N3 N3 = I.noise3(18, 14, 18, 3, 5); int ny = I.ny; float[] D = new float[I.n2 * ny]; Arrays.fill(D, 9);
        // the shell: depth in blocks below the skin, its layers, the broken front, a split running back over the crown
        for (int c = 0; c < I.n2; c++) if (gr[c] < 1.45) for (int y = 0; y < ny; y++) {
            double yy = y - S + .5, U = U0[c] - tilt * (yy - cy), ry = (yy - cy) / Ry, d = Math.sqrt(U / Rx * (U / Rx) + V[c] / Rz * (V[c] / Rz) + ry * ry); if (d > 1.15) continue; double N = N3.at(c, y); d += .050 * N; D[c * ny + y] = (float) d; double dep = (1 - d) * 50, Vz = V[c] / 9 + seed;
            double zig = 5 * Math.abs(Vz - Math.floor(Vz) - .5) * 2 + 4 * Math.abs(mod(yy / 13 + V[c] / 31, 1) - .5) * 2 + 5 * N, front = U - (16 - .30 * (yy - cy) + zig), thick = 16 + 3 * N; boolean crack = yy > 17 && U > -2 && Math.abs(V[c] - 6 * Math.sin(yy / 9 + seed) - 3 * Math.sin(yy / 4.3) - .12 * U * s) < 1.2 + .022 * Math.max(yy, 0) + 1.0 * N;
            boolean keep = dep > 0 && dep < thick && yy > -6 && front < 0 && !crack; if (dep >= thick && yy >= 3.0 || dep > 0 && front >= 0 && yy >= Math.max(h[c], 0) + 1) I.set(c, y, AIR); if (keep) I.set(c, y, dep < 7.5 ? STONE : dep < 9.3 ? BA[0] : dep < 10.8 ? BA[1] : dep < 12.2 ? BA[2] : dep < 13.2 ? BA[3] : dep < 14.2 ? BA[4] : CM[0]);
            if (gr[c] < .68 && yy > 3 && yy < 4 && dep >= thick) I.set(c, y, AIR); }
        // floor: crystal pool and beach inside, a channel for a raft
        double[] pool = I.field((x, z, c) -> hypot((U0[c] - Rx * .02) / (Rx * .40), V[c] / (Rz * .36)) + .16 * fbm(x / 8, z / 8, 7)); boolean[] ins = I.mask((x, z, c) -> gr[c] < .72 && U0[c] < 18);
        for (int c = 0; c < I.n2; c++) if (ins[c] && D[c * ny + S + 4] < .72) { int f = (int) Math.rint(pool[c] < 1 ? -5 + 4 * pool[c] * pool[c] : 2.0 + 1.5 * clip(pool[c] - 1, 0, 1)); for (int y = S + f; y < S + 5; y++) I.set(c, y, AIR); I.set(c, S + f - 1, pool[c] >= 1 ? CALCITE : CM[0]); }
        for (int c = 0; c < I.n2; c++) if (Math.abs(V[c] - 2 * Math.sin(U0[c] / 6)) < 6 && U0[c] > 4 && U0[c] < Rx * .75) for (int y = S - 4; y < S + 5; y++) I.set(c, y, AIR);
        // ledge climbing the agate wall to a window, then a notch over the shell to the crown
        double t0 = 1.05, span = TAU - 2 * t0 - .9, wa = s * (t0 + span), yw = 32, fr = Math.sqrt(Math.max(.05, 1 - (yw - cy) / Ry * ((yw - cy) / Ry)));
        for (int c = 0; c < I.n2; c++) if (gr[c] < 1.45) for (int y = 0; y < ny; y++) { float d = D[c * ny + y]; if (d == 9) continue; double yy = y - S + .5, U = U0[c] - tilt * (yy - cy), dep = (1 - d) * 50, f0 = mod(Math.atan2(V[c], U) * s - t0, TAU), yl = 2 + f0 / span * 30; if (!(f0 < span) || dep <= 11.5 || dep >= 25 || yy <= yl - 9 || yy >= yl + 5) continue; double N = N3.at(c, y), Vz = V[c] / 9 + seed, front = U - (16 - .30 * (yy - cy) + 5 * Math.abs(Vz - Math.floor(Vz) - .5) * 2 + 4 * Math.abs(mod(yy / 13 + V[c] / 31, 1) - .5) * 2 + 5 * N); if (front >= -3) continue;
            if (dep > 12.5 && dep < 23 + 2 * N && yy <= yl && yy > yl - 2.2 - Math.max(0, 20 - dep) * .5) I.set(c, y, CALCITE); if (dep < 24 && yy > yl) I.set(c, y, AIR); }
        double wu = gu + tilt * (yw - cy); double[] c0 = wor(a, wu + Math.cos(wa) * Rx * fr * .60, gw + Math.sin(wa) * Rz * fr * .60), c1 = wor(a, wu + Math.cos(wa) * Rx * fr * 1.12, gw + Math.sin(wa) * Rz * fr * 1.12); I.tube(new double[][]{{c0[0], yw + 2, c0[1]}, {c1[0], yw + 2.6, c1[1]}}, new double[]{3, 3.4}, null);
        for (int c = 0; c < I.n2; c++) if (gr[c] < 1.45) for (int y = S + 31; y < ny; y++) { float d = D[c * ny + y]; double yy = y - S + .5, dep = (1 - d) * 50; if (d == 9 || dep <= -4 || dep >= 5.2) continue; double f = mod(Math.atan2(V[c], U0[c] - tilt * (yy - cy)) * -s + wa * s, TAU), y2 = yw + f / 2.6 * (Ry + cy - yw - 6); if (f < 2.6 && yy > y2 && yy < y2 + 5) I.set(c, y, AIR); }
        // the piece that fell: a cup lying in the bay, layers and crystals showing
        double pu = Cr * r.uniform(.62, .72), pw = -s * r.uniform(24, 32), Rp = r.uniform(17, 21), py = r.uniform(9, 12), ta = a - s * r.uniform(.1, .7), nx = Math.cos(ta) * .72, nz = Math.sin(ta) * .72; double[] pc = wor(a, pu, pw); double px = pc[0], pz = pc[1];
        for (int c = 0; c < I.n2; c++) { double dx = I.X[c] - px, dz = I.Z[c] - pz; if (hypot(dx, dz) > Rp + 2) continue; for (int y = 0; y < ny; y++) { double yy = y - S + .5, dy = yy - py; if (Math.abs(dy) > Rp + 2) continue; double dp = Rp - Math.sqrt(dx * dx + dy * 1.05 * (dy * 1.05) + dz * dz) - 1.3 * N3.at(c, y), cut = dy * .9 + dx * nx + dz * nz + 3 * Math.abs(mod(Math.atan2(dz, dx) * 4, 1) - .5) * 2; if (dp <= 0) continue;
            if (cut >= 2) { if (yy > 0) I.set(c, y, AIR); } else I.set(c, y, dp >= 7.6 ? AIR : dp < 3.5 ? STONE : dp < 4.6 ? BA[0] : dp < 5.6 ? BA[1] : dp < 6.6 ? BA[2] : CM[0]); } }
        double[] wv = wor(a, 2, s * (Rp + 9)); I.tube(new double[][]{{px, 1, pz}, {px + wv[0], 1, pz + wv[1]}}, new double[]{2.6, 3.6}, null); // tide gap toward the inlet
        I.dips(new Object[]{STONE, 4, ANDESITE, 2, TUFF, 3, DEEPSLATE, 1, STONE, 3}, a, .2, 6); I.tidy(250);
        // crystals: great, middle, small, all pointing at the heart
        double[][] sz = {{4, 24, 33, 4.2, 5.6}, {16, 12, 19, 2.4, 3.4}, {60, 5, 10, 1.2, 2.0}}; double[] heart = wor(a, gu + 6, gw);
        for (double[] k : sz) for (int i = 0; i < k[0]; i++) for (int e = 0; e < 12; e++) {
            double pp = r.uniform(1.0, TAU - 1.0), el = k[1] < 20 ? r.uniform(-.12, .95) : r.uniform(-.10, .30), yy = cy + Ry * .68 * Math.sin(el), f = Math.cos(el) * .70, u = Rx * f * Math.cos(pp), v = Rz * f * Math.sin(pp), g = mod(pp * s - t0, TAU); boolean led = Math.abs(yy - (2 + g / span * 30)) < (k[1] < 20 ? 5 : 7) && g < span; if (yy < 3 || led || u > 4) continue;
            double[] o = wor(a, gu + u + tilt * (yy - cy), gw + v); double dx = heart[0] - o[0] + 9 * r.normal(), dy = cy + 14 - yy + 9 * r.normal(), dz = heart[1] - o[1] + 9 * r.normal(); I.crystal(o[0], yy, o[1], dx, dy, dz, r.uniform(k[1], k[2]), r.uniform(k[3], k[4]), CM); break; }
        int nf = r.integers(5, 8); for (int j = 0; j < nf; j++) { double t = r.uniform(.8, TAU - .8); double[] c = wor(a, gu + Rx * .52 * Math.cos(t), gw + Rz * .50 * Math.sin(t)); for (int k = 0; k < 4; k++) { double ox = r.uniform(-2, 2), oz = r.uniform(-2, 2), dx = .35 * r.normal(), dz = .35 * r.normal(); I.crystal(c[0] + ox, 0, c[1] + oz, dx, 1, dz, r.uniform(7, 20) * (k > 0 ? 1 : 1.3), r.uniform(1.4, 3.0), CM); } } // clusters standing on the floor
        for (int j = 0; j < 9; j++) { double t = r.uniform(0, TAU); I.crystal(px + Math.cos(t) * Rp * .5, py - Rp * .45, pz + Math.sin(t) * Rp * .5, -Math.cos(t) * .5, 1.2, -Math.sin(t) * .5, r.uniform(6, 13), r.uniform(1.2, 2.4), CM); }
        int nh = r.integers(8, 13); for (int j = 0; j < nh; j++) { double uu = r.uniform(.45, .95) * Cr; double[] c = wor(a, uu, r.uniform(-50, 50)); int yy = I.at(c[0], c[1]); if (-5 < yy && yy < 14 && hypot(c[0] - px, c[1] - pz) > Rp + 3 && hypot(c[0] - ft[0], c[1] - ft[1]) > 20) { double dx = .8 * r.normal(), dz = .8 * r.normal(); I.crystal(c[0], yy - 2, c[1], dx, 1, dz, r.uniform(5, 12), r.uniform(1.2, 2.6), CM); } } // shards thrown over the beach
        // secret: an unbroken little geode half buried in the bank behind
        double ea = a + Math.PI + r.uniform(-.7, .7); double[] ex = pol(ea, Cr * .84), oe = pol(ea, Cr * .84 + 9); int ey = I.at(ex[0], ex[1]) - 3; I.ball(ex[0], ey, ex[1], 8.5, BASALT, 8); I.ball(ex[0], ey, ex[1], 6.4, CALCITE, 5.9); I.ball(ex[0], ey, ex[1], 5.6, CM[0], 5.1); I.ball(ex[0], ey, ex[1], 4.6, null, 4.1); I.tube(new double[][]{{ex[0], ey - 1, ex[1]}, {oe[0], ey - 1, oe[1]}}, 1.5, null); I.loot(ex[0], ey - 4, ex[1], "secret");
        double[] pb = wor(a, Cr * .60, s * 20); byte[] T = new byte[I.n2]; for (int c = 0; c < I.n2; c++) T[c] = (fbm(I.X[c] / 12, I.Z[c] / 12, seed + 9) > .35 ? MOSS : p.g).id; int[] f0 = I.floor(); boolean[] outw = I.mask((x, z, c) -> !(gr[c] < 1.0 && U0[c] < 28 && f0[c] < S + 8) && hypot(x - px, z - pz) > Rp + 1); I.skin(T, Opt.o().depth(2).where(outw).on(CORR).slope(1.7)); I.path(curve(new double[][]{pb, ft}), 2.6, PATH);
        I.flood(); boolean[] lit = new boolean[I.n2]; for (int c = 0; c < I.n2; c++) lit[c] = r.random() < .035 && pool[c] < .95 && ins[c]; int[] f1 = I.floor(); for (int c = 0; c < I.n2; c++) if (lit[c] && f1[c] < S - 2) I.set(c, f1[c] + 1, p.lamp);
        int[] f2 = I.floor(); double[] rel = I.relief(f2, 5); int crown = 0; double best = -1; for (int c = 0; c < I.n2; c++) if (gr[c] < .9 && rel[c] < 4 && f2[c] > best) { best = f2[c]; crown = c; } double kx = I.X[crown], kz = I.Z[crown];
        boolean[] open = I.mask((x, z, c) -> fq[c] > 16 && gr[c] > 0 && !(gr[c] < .8 && f2[c] - S < 20)); I.plant(p.t, .024, Trees.of((x, z, c) -> open[c] && hypot(x - px, z - pz) > Rp + 3 && hypot(x - ex[0], z - ex[1]) > 10 ? sm(-.4, .3, fbm(x / 18, z / 18, seed + 14)) : 0).gap(4, 3).size(.7, 1.05)); I.plant("bush", .012, Trees.of((x, z, c) -> open[c] && hypot(x - px, z - pz) > Rp + 1 ? 1 : 0).gap(2, 3).steep(3).size(.6, 1));
        I.vines(.03, 3, 9, 0, (x, z, c) -> gr[c] > .5 ? 1 : 0); I.talus(.012, new Mat[]{STONE, ANDESITE, BASALT}, (x, z, c) -> gr[c] > .95 && q[c] < 1.05 ? 1 : 0); I.coral(.03, (x, z, c) -> q[c] > 1 ? 1 : 0); double[] ra = wor(a, Cr * 1.02, 0); I.raft(ra[0], ra[1]); I.cam(a, -s * r.uniform(10, 20), 27, "day", 1.22, 18);
        I.label(pb, "Landing: inlet beach"); I.label(ft, "Building meadow"); I.label(px, pz, "Fallen shell"); I.label(wor(a, gu + 4, 0), "Crystal pool"); I.label(kx, kz, "Crown lookout"); I.label(c1, "Window"); I.label(ex, "Secret: unbroken geode");
        return I;
    }
}
