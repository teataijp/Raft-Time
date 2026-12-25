package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Coral Atoll: a ring reef with palm islets, a ship pass, a lagoon of coral heads, a blue hole with a drowned way out. Port of small.py coral_atoll. */
public final class CoralAtoll implements Blueprint {
    private record P(String n, Mat sand, Mat gr, Mat rk, String[] tr, String light, double temp, double humid) {}
    private static final P[] PAL = {
        new P("white sand and palms", SAND, GRASS_LUSH, CALCITE, new String[]{"palm", "palm", "palm", "bush"}, "day", .38, .2),
        new P("dry coral rag, sunset", SANDSTONE, GRASS_DRY, TERRACOTTA_WHITE, new String[]{"palm", "acacia", "bush"}, "sunset", .38, -.5),
        new P("jungle motus", SAND, GRASS, STONE, new String[]{"palm", "jungle", "palm", "bush"}, "day", .4, .7)};
    private static final Mat[] CORAL = {CORAL_PINK, CORAL_BLUE, CORAL_YELLOW, CORAL_RED};
    /** Islet: middle angle, half length in radians, width. */
    private record Motu(double c, double l, double w, boolean first) {}
    private static double turn(double a) { return Math.atan2(Math.sin(a), Math.cos(a)); }

    @Override public Volume build(long seed) {
        final int n = 230; SmallKit I = new SmallKit(n, 92, seed, 44); Rng r = I.r; P p = PAL[mod((int) seed - 1, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; double[] U = I.U, W = I.W; final long sd = seed * 17; final int S = I.sea;
        double[] wu = I.field((x, z, c) -> U[c] + 10 * fbm(x / 30, z / 30, sd + 1, 3)), ww = I.field((x, z, c) -> W[c] + 10 * fbm(x / 30, z / 30, sd + 2, 3)), th = I.field((x, z, c) -> Math.atan2(ww[c] * 1.22, wu[c])), q = I.field((x, z, c) -> hypot(wu[c], ww[c] * 1.22));
        double[] p4 = r.uniform(0, TAU, 4); r.uniform(.42, .75); r.random(); double wa = -Math.PI / 2 + r.uniform(-.7, .7), kid = r.uniform(.10, .2); // wa = where the wind comes from
        double[] R0 = I.field((x, z, c) -> { double t = th[c], g = turn(t - wa - 2.3) / .35; return n * .325 * (1 + kid * Math.cos(2 * t + p4[0]) * .6 + .10 * Math.cos(3 * t + p4[1]) + .05 * Math.cos(5 * t + p4[2]) - .16 * Math.exp(-g * g)); }), e = I.field((x, z, c) -> q[c] - R0[c]);
        // reef platform: steep outside, crest just awash, gentle sand apron into the lagoon
        double[] h = I.field((x, z, c) -> {
            double lag = -7.5 - 2.5 * fbm(U[c] / 22, W[c] / 22, sd + 3, 3), rim = -1.3 + .7 * fbm(U[c] / 8, W[c] / 8, sd + 4, 2), d = e[c], v = d > 0 ? rim - 42 * sm(9, 33, d) - 2.2 * sm(6, 11, d) : rim + (lag - rim) * sm(4, 26 + 8 * sm(2.5, .4, Math.abs(turn(th[c] - wa))), -d);
            return d > 7 && d < 22 ? v - 2.6 * clip(Math.sin(th[c] * 52 + 3 * fbm(U[c] / 14, W[c] / 14, sd + 6, 2)), 0, 1) : v; }); // spur and groove on the outer face
        // motus: islets of very different length, big ones upwind, sand cays downwind
        List<Motu> cs = new ArrayList<>(); double a = wa + r.uniform(-.2, .2); boolean first = true;
        while (a < wa + TAU - .35) { double dd = Math.abs(turn(a - wa)), l = first ? r.uniform(.42, .60) : r.uniform(.10, .36) * (1.15 - .24 * dd); cs.add(new Motu(a + (first ? 0 : l), l, r.uniform(9, 12) * (first ? 1.75 : 1.12 - .22 * dd), first)); a += (first ? l : 2 * l) + r.uniform(.10, .30) + .09 * dd; first = false; }
        double[] land = new double[I.n2], ln = I.field((x, z, c) -> .42 * fbm(U[c] / 11, W[c] / 11, sd + 7, 3));
        for (Motu m : cs) { double off = -3 + 3.5 * Math.sin(m.c * 3); for (int c = 0; c < I.n2; c++) { double t = turn(th[c] - m.c) / m.l, k = (e[c] - off + 3 * t * t * m.l * 6) / m.w, g = 1 - (Math.pow(Math.abs(t), 2.6) + k * k) + ln[c]; if (g > 0) land[c] = Math.max(land[c], g * (m.first ? 1.35 : 1)); if (g > -.9) h[c] = Math.max(h[c], -2.4 + 2.4 * clip(g + .9, 0, .9) / .9); } }
        I.edit(h, (v, x, z, c) -> land[c] > 0 ? Math.max(v, .4 + 4.4 * Math.pow(clip(land[c], 0, 1), .75)) : v);
        // the pass: one deep ship channel through the lee rim
        double pa = wa + Math.PI + r.uniform(-.5, .5); double[] pd = I.field((x, z, c) -> Math.abs(turn(th[c] - pa)) * q[c]); I.edit(h, (v, x, z, c) -> e[c] > -34 ? Math.min(v, -9 + 10 * sm(5, 13, pd[c]) + Math.max(pd[c] - 13, 0) * .7) : v);
        // blue hole: a collapsed cave in the lagoon floor
        double ba = r.uniform(0, TAU), bu = r.uniform(8, 17) * Math.cos(ba), bw = r.uniform(6, 12) * Math.sin(ba), bR = r.uniform(14, 18), sq = r.uniform(.9, 1.1); double[] bd = I.field((x, z, c) -> hypot((U[c] - bu) * sq, W[c] - bw) + 4.5 * fbm(U[c] / 13, W[c] / 13, sd + 8, 3) + 1.2 * fbm(U[c] / 5, W[c] / 5, sd + 18, 2));
        I.edit(h, (v, x, z, c) -> bd[c] < bR ? -3 - 39 * Math.pow(sm(0, 2.6, bR - bd[c]), .6) : bd[c] < bR + 9 ? Math.max(v, -1.6 - 5 * sm(1.5, 9, Math.abs(bd[c] - bR - 1.5))) : v); I.shelf(h, .88, 1); I.ground(h, p.rk);
        // makatea: a raised knob of old reef on the biggest motu, undercut by waves
        Rng r2 = new Rng(sd + 9); Motu M = cs.get(0); double c0 = M.c + M.l * r.choice(-.66, .66); int kc = argmin(I.field((x, z, c) -> Math.abs(turn(th[c] - c0)) * 60 + Math.abs(e[c]))); double kx = I.X[kc], kz = I.Z[kc], KH = r.uniform(17, 23); double[][] kn = new double[4][]; kn[0] = new double[]{0, 0, 9.5, KH}; for (int i = 1; i < 4; i++) kn[i] = new double[]{r.uniform(-11, 11), r.uniform(-11, 11), r.uniform(5, 7.5), KH * r.uniform(.4, .72)};
        for (double[] k : kn) { double x0 = kx + k[0], z0 = kz + k[1]; I.sdf((x, y, z) -> { double t = clip(y / k[3], 0, 1), g = (y - 4.4) / 1.9; return Math.max(hypot(x - x0, z - z0) - (k[2] * (1 - .16 * t * t * t) - 3.1 * Math.exp(-g * g) + 3.2 * (vn(x / 4 + y * .15, z / 4, sd + 31) - .5) + 1.3 * Math.sin(y * 1.25)), y - k[3] - 3 * (vn(x / 5, z / 5, sd + 32) - .5)); }, p.rk, x0 - 16, x0 + 16, -3, k[3] + 3, z0 - 16, z0 + 16); }
        // a path worn round the knob, up to the look-out on top
        double inw = Math.atan2(-kz, -kx), turn = r2.random() < .5 ? 1 : -1, sweep = 4.4; double[][] way = new double[60][]; for (int i = 0; i < 60; i++) { double t = i / 59., q0 = inw + turn * sweep * t, rr = t < .8 ? 13.5 - 7 * sm(0, .25, t) : 6.5 * (1 - (t - .8) / .2 * .85); way[i] = new double[]{kx + rr * Math.cos(q0), 3 + (KH - 2) * Math.min(1, t / .93), kz + rr * Math.sin(q0)}; }
        Small.climb(I, way, 1.8, 5, 5, p.rk, p.rk);
        int[] f0 = I.floor(); I.skin(p.gr, Opt.o().under(p.sand).on(p.rk).beach(p.sand).slope(1.6).bed(p.sand).where((x, z, c) -> f0[c] - S + 1 > -14 && bd[c] > bR + 1 ? 1 : 0));
        // living reef: colour along the crest, bommies in the lagoon that stop one block under the surface
        boolean[] cr = I.mask((x, z, c) -> f0[c] < S - 1 && f0[c] - S + 1 > -9 && e[c] > 1 && e[c] < 16 && fbm(U[c] / 6, W[c] / 6, sd + 9, 2) > -.12);
        for (int i = 0; i < 4; i++) for (int c = 0; c < I.n2; c++) if (r.random() < .62 && cr[c] && (int) (vn(U[c] / 5, W[c] / 5, sd + 20) * 4) % 4 == i) I.set(c, f0[c], CORAL[i]);
        Rng g = new Rng(sd + 5); int nb = 0; for (int i = 0; i < 400; i++) {
            double[] ab = r.uniform(-80, 80, 2), o = I.w(ab[0], ab[1]); if (!I.inside(o[0], o[1])) continue; int c = I.cell(o[0], o[1]); if (!(h[c] > -12 && h[c] < -4.2) || e[c] > -9 || bd[c] < bR + 5 || pd[c] < 11) continue;
            double R = r.uniform(1.6, 4.6), y0 = h[c], ty = Math.min(-1.6, y0 + R * r.uniform(1, 1.7)), m = R * 1.5; int hue = r.integers(4); Mat cc = CORAL[hue], c2 = CORAL[(hue + 1 + nb % 3) % 4]; long s = sd + nb;
            // a head of living coral, not a table: two or three lobes under a broken dome, crusted in two colours with bare reef between, fans and fingers on top
            double[][] lobe = new double[R > 3 ? 3 : 2][]; double lt = g.uniform(0, TAU); for (int j = 0; j < lobe.length; j++) { double t = lt + j * TAU / lobe.length + g.uniform(-.5, .5); lobe[j] = new double[]{o[0] + R * .55 * Math.cos(t), o[1] + R * .55 * Math.sin(t), R * g.uniform(.6, .95), ty - (j == 0 ? 0 : g.uniform(.4, 2.2))}; }
            for (double[] j : lobe) I.sdf((x, y, z) -> { double t = clip((y - y0) / (j[3] - y0), 0, 1), d = hypot(x - j[0], z - j[1]); return Math.max(d + 1.8 * (vn(x / 2.2 + y, z / 2.2, s) - .5) - j[2] * (.66 + .5 * t * t), y - j[3] + 1.9 * d * d / (j[2] * j[2]) + 1.4 * vn(x / 1.7, z / 1.7, s + 3) - .7); }, p.rk, j[0] - m, j[0] + m, y0 - 1, ty, j[1] - m, j[1] + m);
            for (int x = -7; x < 8; x++) for (int z = -7; z < 8; z++) { double X = o[0] + x, Z = o[1] + z; if (!I.inside(X, Z) || hypot(x, z) > m + 1) continue; int q0 = I.cell(X, Z), y = I.floor(q0); if (y <= Math.floor(y0) + S || y >= S - 1) continue; double k = vn(X / 2.6, Z / 2.6, s + 7); Mat crust = k > .56 ? cc : k < .36 ? c2 : null;
                if (crust != null) { I.set(q0, y, crust); if (vn(X * .9, Z * .9, s + 9) > .5 && I.get(q0, y - 1) != 0) I.set(q0, y - 1, crust); if (y < S - 2 && g.random() < .22) I.set(q0, y + 1, crust); } }
            if (++nb >= 44) break;
        }
        double[] rk = r.random(I.n2); int[] f1 = I.floor(); for (int c = 0; c < I.n2; c++) if (Math.abs(bd[c] - bR - 2) < 2.6 && rk[c] < .6 && fbm(U[c] / 9, W[c] / 9, sd + 19, 2) > -.05 && f1[c] < S - 1) I.set(c, f1[c], CORAL[(int) (vn(U[c] / 4, W[c] / 4, sd + 21) * 4) % 4]);
        // drowned passage from the hole to the open sea
        double aa = Math.atan2(bw, bu) + r.uniform(-.4, .4), ux = Math.cos(aa), uz = Math.sin(aa); double[] t0 = I.w(bu, bw), t1 = I.w(bu + 34 * ux, bw + 34 * uz), t2 = I.w(bu + 112 * ux, bw + 112 * uz); I.tube(new double[][]{{t0[0], -20, t0[1]}, {t1[0], -17, t1[1]}, {t2[0], -26, t2[1]}}, 3.4, null);
        I.flood();
        // half way out the passage a pocket of air under the reef, with a dry ledge
        double gu = bu + 40 * ux, gw = bw + 40 * uz; double[] gr = I.w(gu, gw), ge = I.w(gu - 4 * uz, gw + 4 * ux); int gy = -17;
        I.built(() -> { I.sdf((x, y, z) -> Math.sqrt((x - gr[0]) * (x - gr[0]) + (z - gr[1]) * (z - gr[1]) + (y - gy) * (y - gy) * 1.9) - 9.5, p.rk, gr[0] - 11, gr[0] + 11, gy - 4, gy + 8, gr[1] - 11, gr[1] + 11); I.sdf((x, y, z) -> Math.sqrt((x - gr[0]) * (x - gr[0]) + (z - gr[1]) * (z - gr[1]) + (y - gy) * (y - gy) * 2) - 6 + 1.2 * (vn(x / 2, z / 2 + y, sd + 51) - .5), null, gr[0] - 8, gr[0] + 8, gy, gy + 6, gr[1] - 8, gr[1] + 8); });
        I.built(() -> { I.tube(new double[][]{{t0[0], -20, t0[1]}, {t1[0], -17, t1[1]}, {t2[0], -26, t2[1]}}, new double[]{2.6}, WATER, true); I.sdf((x, y, z) -> hypot(x - ge[0], z - ge[1]) - 2.6, p.rk, ge[0] - 3, ge[0] + 3, gy - 3, gy, ge[1] - 3, ge[1] + 3); I.sdf((x, y, z) -> hypot(x - ge[0], z - ge[1]) - 2.6, null, ge[0] - 3, ge[0] + 3, gy, gy + 3, ge[1] - 3, ge[1] + 3); });
        for (int c = 0; c < I.n2; c++) if (hypot(I.X[c] - gr[0], I.Z[c] - gr[1]) < 13) for (int y = S + gy; y < S + gy + 7; y++) if (I.is(c, y, AIR) && I.tag[c * I.ny + y] == Volume.BUILT && (I.is(c - 1, y, WATER) || I.is(c + 1, y, WATER) || I.is(c - I.nx, y, WATER) || I.is(c + I.nx, y, WATER) || I.is(c, y + 1, WATER))) { int cc = c, yy = y; I.built(() -> I.set(cc, yy, p.rk)); } // a rim, or the sea would pour into the pocket
        I.bare((x, z, c) -> e[c] < 24 && fbm(x / 12, z / 12, sd + 77, 2) < .42); // clear water over the coral, a few weed beds
        I.chest(ge[0], gy, ge[1], "secret"); I.secret(ge[0], gy, ge[1]); I.built(() -> { I.put(ge[0] + 1, gy, ge[1] + 1, SEA_LANTERN); });
        boolean[] big = I.mask((x, z, c) -> hypot(x - kx, z - kz) > 15 && land[c] > 0); double[] room = Small.flat(I, big, 9, 20);
        I.plant(p.tr, .10, Opt.o().size(.85, 1.35).where((x, z, c) -> sm(-.35, .35, fbm(U[c] / 12, W[c] / 12, sd + 11, 2) + .25)).lo(3).flat(2).gap(3)); I.scatter(LEAVES, .02, Opt.o().lo(3).on(p.gr)); I.scatter(KELP, .01, Opt.o().where((x, z, c) -> bd[c] > bR ? 1 : 0).sea().height(1, 3)); Small.trim(I);
        // fisher's perch: a stilt platform over the lagoon, reached by planks from the big motu
        double c1 = M.c - Math.signum(c0 - M.c) * M.l * .35; int k = -1; double[] perch = null; for (int c = 0; c < I.n2; c++) if (Math.abs(turn(th[c] - c1)) < .03 && h[c] > 0 && (k < 0 || e[c] < e[k])) k = c;
        if (k >= 0) {
            double l = hypot(I.X[k], I.Z[k]), dx = -I.X[k] / l, dz = -I.Z[k] / l, x0 = I.X[k] - dx * 2, z0 = I.Z[k] - dz * 2, X0 = x0 + dx * 23, Z0 = z0 + dz * 23;
            for (int i = 0; i < 20; i++) { for (int o = -1; o < 2; o++) I.put(x0 + dx * i - dz * o, 2, z0 + dz * i + dx * o, PLANKS); if (i % 5 == 4) for (int o = -1; o < 2; o += 2) for (int y = -9; y < 2; y++) I.put(x0 + dx * i - dz * o, y, z0 + dz * i + dx * o, LOG, false); }
            I.box(X0 - 4, 2, Z0 - 4, X0 + 4, 2, Z0 + 4, PLANKS); for (int i = -4; i < 5; i += 8) for (int j = -4; j < 5; j += 8) for (int y = -10; y < 7; y++) I.put(X0 + i, y, Z0 + j, LOG, false);
            for (int i = -5; i < 6; i++) for (int j = -5; j < 6; j++) I.block(X0 + i, 7 + (5 - Math.max(Math.abs(i), Math.abs(j))) / 2, Z0 + j, "minecraft:hay_block", WHEAT); I.box(X0 - 2, 3, Z0 - 2, X0 + 1, 4, Z0 - 2, PLANKS_DARK); I.put(X0 + 3, 3, Z0 + 3, LANTERN); I.label(X0, Z0, "Fisher's perch", 6);
            I.chest(X0 - 3, 3, Z0 + 2, "main"); perch = new double[]{X0, Z0, x0 + dx * 3, z0 + dz * 3}; I.protect(Math.min(x0, X0 - 6), -9, Math.min(z0, Z0 - 6), Math.max(x0, X0 + 6), 12, Math.max(z0, Z0 + 6));
        }
        double Rm = sum(R0) / I.n2; double[] ps = I.w(Rm * Math.cos(pa) * .95, Rm * Math.sin(pa) / 1.22 * .95), mm = I.w(Rm * Math.cos(M.c), Rm * Math.sin(M.c) / 1.22); I.raft(ps[0], ps[1]); I.label(ps[0], ps[1], "Landing: the lee pass", 0); I.label(kx, kz, "Raised reef knob, lookout"); I.label(mm[0], mm[1], "Main motu: flat palm ground"); I.lab(bu, bw, "Blue hole, 40 deep", 0); I.lab(-20, 34, "Reef heads", 0);
        int[] lf = I.floor(); double Px = perch == null ? mm[0] : perch[2], Pz = perch == null ? mm[1] : perch[3]; int ld = Small.best(I, (x, z, c) -> land[c] > 0 && lf[c] >= S && lf[c] < S + 3 && e[c] < 0 && Mat.kind(I.get(c, lf[c])) == 1, (x, z, c) -> hypot(x - Px, z - Pz)); double lx = I.X[ld], lz = I.Z[ld]; I.landing(lx, lz, 6); double[] bh = I.w(bu, bw); I.label(ge[0], ge[1], "Secret: air pocket in the drowned passage", gy);
        Small.chest(I, I.cell(kx, kz), perch == null ? "main" : "side"); I.mustWalk("path up the knob", lx, lz, kx, kz, 3); if (perch != null) I.mustWalk("planks to the perch", lx, lz, perch[0], 3, perch[1], 4); I.mustSail("through the pass to the blue hole", bh[0], bh[1], 14); I.mustSail("the pass", ps[0], ps[1], 6);
        if (room != null) I.site(room[0], room[1], (int) room[2]); I.yaw = I.ang + r.uniform(-12, 12); I.pitch = 33; I.light = p.light; I.zoom = 1.18; I.atY = 2; return I;
    }
}
