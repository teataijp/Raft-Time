package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.TempleKit.*;

/** The Causeway: broken stepping towers climb from a landing isle to a gate shrine on a mesa. Jump, grapple, or fall in the sea and start again. */
public final class Causeway implements Blueprint {
    private record Tower(double x, double z, int T, double R) {}
    @Override public Volume build(long seed) {
        Rng r = new Rng(seed * 7 + 5); String pal = new String[]{"lush", "cherry", "taiga", "desert"}[mod((int) seed - 1, 4)]; TempleKit I = new TempleKit(236, 122, seed, 22, pal); int n2 = I.n2, S = I.sea;
        Mat[] ws = switch (pal) { case "lush" -> new Mat[]{SANDSTONE, CALCITE, PRISMARINE_BRICK}; case "cherry" -> new Mat[]{QUARTZ, CALCITE, PRISMARINE_BRICK}; case "taiga" -> new Mat[]{BRICK, ANDESITE, BRICK_DEEP}; default -> new Mat[]{TERRACOTTA_WHITE, SANDSTONE, TERRACOTTA}; }; Mat W = ws[0], W2 = ws[1], W3 = ws[2];
        int q0 = r.integers(4); double dr = q0 * PI / 2 + PI / 4 * (r.random() < .5 ? 1 : -1) + r.uniform(-.2, .2), c = Math.cos(dr), s = Math.sin(dr); double[] wx = I.wob(7, 22, 1), wz = I.wob(7, 22, 2); double L = r.uniform(80, 90);
        double bend = r.uniform(18, 34) * (r.random() < .5 ? 1 : -1), sg = Math.signum(bend); boolean S2 = r.random() < .45; int q = mod(rint((dr + PI / 2) / (PI / 2)), 4); // the shrine faces back down the causeway
        double[] pa = P(c, s, -L, line(bend, S2, 0)), pb = P(c, s, L * .80, line(bend, S2, 1)); double ax = pa[0], az = pa[1], bx = pb[0], bz = pb[1], l1 = line(bend, S2, 1);
        double ra = r.uniform(27, 31), rb = r.uniform(23, 27), aa = dr + r.uniform(-.5, .5), ea = r.uniform(0, 3); double[] ex = P(c, s, -L + 14, -sg * 26), lo = P(c, s, L * .8 + 4, l1 - sg * 26); double Rm = r.uniform(25, 30), Hm = r.uniform(26, 38), rm = Rm * r.uniform(.82, 1.);
        double[] d = I.coast(I.field((x, z, i) -> smin(ell(x + wx[i], z + wz[i], ax, az, ra, rb, aa), ell(x + wx[i], z + wz[i], ex[0], ex[1], 15, 11, ea), 9))), dm = I.coast(I.field((x, z, i) -> smin(ell(x + wx[i], z + wz[i], bx, bz, Rm, rm, dr), ell(x + wx[i], z + wz[i], lo[0], lo[1], 13, 10, dr), 8)));
        double[] h = I.profile(d, k(6), k(13), .8, 5, 1.5); I.flat(h, ax, az, 14, 5, 8); double[] hm = I.profile(dm, (x, z, i) -> Hm * (.93 + .1 * clip((x * c + z * s - L * .8) / Rm, -1, 1)) + 2.5 * fbm(x / 14, z / 14, seed + 3), (x, z, i) -> 3.5 + 4 * clip(fbm(x / 18, z / 18, seed + 4), 0, 1), 1.1, 2, 2.5); I.steps(hm, 8, .55, 4);
        double[] low = I.field((x, z, i) -> sm(9, 20, hypot(x - lo[0], z - lo[1]))); I.edit(hm, (v, x, z, i) -> dm[i] > 0 ? v * low[i] + (4 + (v - 4) * .18) * (1 - low[i]) : v); I.flat(hm, bx, bz, 13, (int) Hm, 5); I.edit(h, (v, x, z, i) -> Math.max(v, hm[i]));
        // natural stacks the builders used as footings
        int nt = r.integers(6, 9); double t0 = -L + 24, t1 = L * .8 - Rm - 5; double[][] pos = new double[nt][]; for (int k = 0; k < nt; k++) pos[k] = P(c, s, t0 + (t1 - t0) * k / (nt - 1), line(bend, S2, .12 + .80 * k / (nt - 1)) + r.uniform(-3, 3));
        I.edit(h, (v, x, z, i) -> { double w = 1.5 * fbm(x / 7, z / 7, seed + 15); for (double[] o : pos) v = Math.max(v, -3.5 - .62 * Math.max(hypot(x - o[0], z - o[1]) - 4, 0) + w); return Math.max(v, 2 - S); });
        I.ground(h); I.erode(dm, I.field((x, z, i) -> dm[i] > -3 ? low[i] : 0), 12, 6, 12); I.talus(dm, I.field((x, z, i) -> dm[i] > -9 ? low[i] : 0), 45); boolean[] rock = new boolean[nt]; for (int k = 1; k < nt - 1; k++) rock[k] = r.random() < .42;
        List<double[]> st = new ArrayList<>(); for (int k = 0; k < nt; k++) if (rock[k]) st.add(new double[]{pos[k][0], pos[k][1], r.uniform(6, 8), 4 + (Hm - 9) * Math.pow(k / (double) (nt - 1), 1.1)}); I.stacks(st); st.clear();
        for (int k = 0, n = r.integers(2, 5); k < n; k++) { double u = r.uniform(-20, L * .9); double[] o = P(c, s, u, sg * -r.uniform(30, 52)); st.add(new double[]{o[0], o[1], r.uniform(3, 6), r.uniform(6, 24)}); } I.stacks(st);
        // sea arch through the mesa
        double ap = r.uniform(6, 8), oa = r.uniform(-4, 4); I.sdf((x, y, z) -> hypot((x - bx) * c + (z - bz) * s - Rm * .35 - oa, y * .62) - ap - 1.5 * Math.sin((-(x - bx) * s + (z - bz) * c) / 8), null, bx - 50, bx + 50, -7, 16, bz - 50, bz + 50);
        I.clothe(); I.flood();

        // broken stepping towers: height climbs to the shrine
        Tower[] tops = new Tower[nt]; TempleKit.Frame[] top = new TempleKit.Frame[nt]; TempleKit.Frame G = I.new Frame(0, 0, 0, 0); boolean[] masonry = Mat.set(W, W2, W3);
        for (int k = 0; k < nt; k++) {
            double x = pos[k][0], z = pos[k][1], t = k / (double) (nt - 1); int T0 = (int) (5 + (Hm - 4) * Math.pow(t, .9) + r.uniform(-2.5, 2.5)); double R = r.uniform(3.6, 5.2); int B0 = I.at(x, z); boolean mid = k > 0 && k < nt - 1; int kind = mid ? r.integers(3) : 0, B = Math.min(B0, T0 - 3), T = rock[k] ? Math.max(T0, B + 4) : T0;
            TempleKit.Frame F = I.new Frame(x, z, 0, r.integers(4)); double lnx = r.uniform(-.09, .09) * (mid ? 1 : 0), lnz = r.uniform(-.09, .09) * (mid ? 1 : 0);
            TempleKit.F3 f = (u, y, v) -> { double a = Math.atan2(v, u); return Math.max(hypot(u - lnx * (y - B), v - lnz * (y - B)) * (kind == 1 ? Math.max(Math.abs(Math.cos(a)), Math.abs(Math.sin(a))) : 1) - (R + 2.0 * Math.min(Math.exp(-(y - Math.min(B, 0) - 1) / 3.), 1.4) + (Math.abs(y - T + 1) < 1 ? .9 : 0)), y - T); };
            F.sdf(f, W, -14, 14, -S + 1, T, -14, 14); F.sdf((u, y, v) -> Math.max(f.at(u, y, v) - .4, Math.abs(mod(y - T, 8) - 4) - .9), k % 2 == 1 ? W3 : W2, -14, 14, Math.max(B, 1), T - 2, -14, 14);
            double ox = lnx * (T - B), oz = lnz * (T - B); Tower o = tops[k] = new Tower(F.q == 0 ? x + ox : F.X(ox, oz), F.q == 0 ? z + oz : F.Z(ox, oz), T, R); TempleKit.Frame E = I.new Frame(o.x, o.z, T, r.integers(4)); top[k] = E;
            if (r.random() < .62 || k == 0) { // arched gate stump left on top: something to hook
                int hh = r.integers(6, 10); E.box(-3, 0, 0, -2, hh, 1, W); E.box(2, 0, 0, 3, r.random() < .6 ? hh : hh - 3, 1, W); E.box(-4, hh + 1, 0, r.random() < .6 ? 3 : -1, hh + 2, 1, W2); E.put(-4, hh + 3, 0, VERDIGRIS); E.horn(-3, hh + 2, .5, -1, 0, 4, 4, .9, VERDIGRIS); E.put(-2, hh, 1, SEA_LANTERN); }
            else { E.box(0, 0, 0, 0, 7, 0, VERDIGRIS); E.tube(.6, COPPER, new double[]{0, 7, 0}, new double[]{3, 8.6, 0}, new double[]{4.4, 7, 0}, new double[]{3.6, 5.2, 0}); E.put(1, 7, 0, GOLD); }
            int kk = k; I.built(() -> { for (int i = 0; i < n2; i++) { double g = hypot(I.X[i] - o.x, I.Z[i] - o.z); if (g < R + 2 && g > R * .72 && fbm(I.X[i] / 2.3, I.Z[i] / 2.3, seed + kk) > .18) for (int y = S + T - 3; y < S + T; y++) if (masonry[I.get(i, y) & 255]) I.set(i, y, AIR); } });
            if (r.random() < .35 && mid) { double a = r.uniform(0, 6.28); int zz = I.at(x + Math.cos(a) * 11, z + Math.sin(a) * 11); I.built(() -> I.tube(new double[][]{{x + Math.cos(a) * (R + 5), zz + 2, z + Math.sin(a) * (R + 5)}, {x + Math.cos(a) * (R + 14), zz + 1.5, z + Math.sin(a) * (R + 14)}}, R * .62, W)); }
        }
        // spans between the towers: most are broken stubs, up to three still stand
        for (int k = 0, arch = 0; k < nt - 1; k++) {
            Tower a = tops[k], b = tops[k + 1]; double D = hypot(b.x - a.x, b.z - a.z), e0 = (b.x - a.x) / D, e1 = (b.z - a.z) / D; boolean whole = r.random() < .30 && arch < 3; if (whole) arch++; int T0 = a.T, T1 = b.T, tm = Math.min(T0, T1), kk = k;
            Sdf fa = (x, y, z) -> { double w = Math.abs(-(x - a.x) * e1 + (z - a.z) * e0) - 1.9; if (w >= 0) return w; double u = ((x - a.x) * e0 + (z - a.z) * e1) / D, yt = T0 + (T1 - T0) * u, ys = tm - 1 - .36 * D + (.36 * D + (yt - tm)) * Math.sqrt(clip(1 - (2 * u - 1) * (2 * u - 1), 0, 1)) - 1.6, br = Math.min(Math.abs(u - .5) * D - (.5 * D - a.R - 3.2 - 1.6 * Math.sin(y * 1.1 + kk)), 9); return Math.max(Math.max(w, Math.max(y - yt, ys - y)), Math.max(whole ? -1 : -br, Math.abs(u - .5) - .5)); };
            I.built(() -> I.sdf(fa, W, Math.min(a.x, b.x) - 4, Math.max(a.x, b.x) + 4, tm - .4 * D - 3, Math.max(T0, T1) + 1, Math.min(a.z, b.z) - 4, Math.max(a.z, b.z) + 4)); if (whole) G.put(a.x + e0 * D * .5 - e1 * 2 - G.x, (T0 + T1) / 2, a.z + e1 * D * .5 + e0 * 2 - G.z, SEA_LANTERN);
        }
        // a walkable deck over the broken spans, rising a step at a time, and broken piers in the wider gaps: every leap can be made without a hook, faster with one
        for (int k = 0; k < nt; k++) {
            Tower a = tops[k]; boolean last = k == nt - 1; double tox = last ? bx : tops[k + 1].x, toz = last ? bz : tops[k + 1].z, D = hypot(tox - a.x, toz - a.z), e0 = (tox - a.x) / D, e1 = (toz - a.z) / D, R1 = last ? 13 : tops[k + 1].R, len = D - a.R - R1; int T0 = a.T, T1 = last ? (int) Hm : tops[k + 1].T;
            double want = k % 2 == 0 ? 2.6 : 3.4, g0 = a.R + len / 2 - want / 2, g1 = g0 + want, side = 2.2; int n = 0; if (len > 9) { g0 = a.R + 2.2 + k % 2; g1 = D - R1 - 2.2; n = Math.max(1, (int) Math.round((g1 - g0 - want) / (want + side))); }
            // the climb is shared out: one step a leap, a step a block on the decks, and a ladder up the next tower for what is left
            int Q = T1 - T0, hr = Q > 0 ? Math.min(Q, n + 1) : Math.max(Q, -2 * (n + 1)); double LA = Math.max(.6, g0 - a.R + .5), LB = Math.max(.6, D - R1 + .5 - g1), h0 = g0, h1 = g1, st0 = a.R - .5; int rem = Q - hr, qa = (int) clip(Math.rint(rem * LA / (LA + LB)), -(int) (.8 * LA), (int) (.8 * LA)), qb = (int) clip(rem - qa, -(int) (.8 * LB), (int) (.8 * LB)), E = T0 + qa + hr + qb;
            Rise at = t -> t <= h0 ? T0 + (int) Math.rint(qa * clip((t - st0) / LA, 0, 1)) : T0 + qa + hr + (int) Math.rint(qb * clip((t - h1) / LB, 0, 1));
            I.built(() -> { for (double t = a.R - 1.5; t < D - R1 + 1.5; t += .4) { if (t > h0 && t < h1) continue; int y = at.at(t); if (t > D - R1 + .4 && T1 - E > 1) break; for (double w = -1.4; w <= 1.4; w += .4) { double x = a.x + e0 * t - e1 * w, z = a.z + e1 * t + e0 * w; I.box(x, y - 2, z, x, y - 1, z, W, false, false); I.box(x, y, z, x, y + 3, z, AIR); } } });
            for (int i = 1; i <= n; i++) { double t = g0 + (g1 - g0) * i / (n + 1), x = a.x + e0 * t, z = a.z + e1 * t; int y = T0 + qa + (int) Math.rint(hr * i / (double) (n + 1)); I.built(() -> { I.box(x - 1, 1 - S, z - 1, x, y - 1, z, W2); I.box(x - 1, y - 1, z - 1, x, y - 1, z, W3); I.box(x - 2, y, z - 2, x + 1, y + 3, z + 1, AIR); }); }
            if (T1 - E > 1) { boolean ew = Math.abs(e0) > Math.abs(e1); int sx = ew ? (int) Math.signum(e0) : 0, sz = ew ? 0 : (int) Math.signum(e1); double x = a.x + e0 * (D - R1 - .3), z = a.z + e1 * (D - R1 - .3);
                I.built(() -> { for (int i = 1; i < 5; i++) for (int g = -1; g < 2; g++) { double u = x + sx * i + sz * g, v = z + sz * i + sx * g; I.box(u, E - 1, v, u, T1 - 1, v, W, false, false); I.box(u, T1, v, u, T1 + 2, v, AIR); } I.box(x, E, z, x, T1 + 2, z, AIR); I.box(x, E - 2, z, x, E - 1, z, W); for (int i = 1; i < 3; i++) I.box(x - sx * i, E, z - sz * i, x - sx * i, E + 2, z - sz * i, AIR); });
                G.ladder(G.U(x, z), E, T1 - 1, G.V(x, z), -sx, -sz); }
        }
        // stair up from the landing isle
        Tower f0 = tops[0]; double D0 = hypot(f0.x - ax, f0.z - az), u0 = (f0.x - ax) / D0, u1 = (f0.z - az) / D0;
        for (double t : arange(8, D0 - f0.R + 2, .5)) { int g = I.at(ax + u0 * 8, az + u1 * 8), y = Math.min((int) (1 + g + (f0.T - g) * (t - 8) / (D0 - f0.R - 6)), f0.T); I.built(() -> { for (double w : arange(-2, 2.5, .5)) { double x = ax + u0 * t - u1 * w, z = az + u1 * t + u0 * w; I.box(x, -5, z, x, y - 1, z, (int) t % 4 != 0 ? W : W3, false, false); } }); }
        // gate shrine
        TempleKit.Frame F = I.new Frame(bx, bz, (int) Hm, q); F.cyl(0, -8, -1, 0, 14.5, W2, 14.5, 0, false); F.cyl(0, 0, 0, 0, 13, W); F.cyl(0, 1, 1, 0, 11, W2); F.cyl(0, 2, 2, 0, 9, W); double rg = r.uniform(8.5, 11.5); F.moongate(0, 0, 3, rg, 2, W, VERDIGRIS, 0);
        F.box(-4, 1, 8, 4, 1, 15, W); F.box(-3, 2, 6, 3, 2, 11, W); F.cyl(0, 3, 3, -5, 2.6, W2); F.box(-1, 4, -5, 1, 4, -5, GOLD); F.put(0, 5, -5, COPPER); F.tube(.7, GOLD, new double[]{0, 3 + 2 * rg + 3, 0}, new double[]{0, 3 + 2 * rg + 7, 0});
        for (int k = 0, nc = r.integers(2, 5) * 2; k < nc; k++) { double a = -PI / 2 + (k - (nc - 1) / 2.) * (2.6 / nc), kp = r.random() < .6 ? 1 : r.uniform(.4, .8); F.pillar(11.4 * Math.cos(a), 11.4 * Math.sin(a), 1, 11, 1.1, W, VERDIGRIS, kp); }
        for (int g = -1; g < 2; g += 2) { F.box(g * 8, 1, 9, g * 8, 2, 9, W3); F.put(g * 8, 3, 9, SEA_LANTERN); F.cyl(g * (rg + 5), 0, 5, 4, 1.6, W); F.cyl(g * (rg + 5), 6, 6, 4, 2.2, VERDIGRIS); F.put(g * (rg + 5), 7, 4, SEA_LANTERN); }
        for (int g = -1; g < 2; g += 2) { double[] o = P(c, s, L * .8 - Rm * .35, l1 + g * Rm * .55); I.cascade(o[0], o[1], dr + PI + g * .35, 34, r.integers(2, 4), 1); }
        boolean[] near = I.mask((x, z, i) -> { for (Tower o : tops) if (hypot(x - o.x, z - o.z) < o.R + 4) return true; return false; }); boolean dry = pal.equals("desert"); Mat[] sandy = {SANDSTONE, SAND, CALCITE};
        I.tideline((x, z, i) -> near[i], TL - 2, W, W2, W3); I.age((x, z, i) -> near[i], .10, dry ? sandy : new Mat[]{MOSS, VINE, MOSS}, 0, 40, W, W2); I.age((x, z, i) -> hypot(x - bx, z - bz) < 15, .06, dry ? sandy : new Mat[]{MOSS, MOSS, VINE}, Hm, Hm + 8, W, W2);
        double[] sp = I.seg(new double[][]{{ax, az}, {f0.x, f0.z}}).d(); I.plant(.04, I.field((x, z, i) -> sp[i] > 4 && hypot(x - bx, z - bz) > 19 && hypot(x - ax, z - az) > 11 && !near[i] ? 1 : 0), 60); I.reefs(k(1), .05);
        int[] di = null; double best = -9; for (int[] g : new int[][]{{1, 0}, {0, 1}, {-1, 0}, {0, -1}}) { double w = -(g[0] * c + g[1] * s); if (w > best) { best = w; di = g; } } int k2 = 30; for (int t = 6; t < 60; t++) if (I.at(ax + di[0] * t, az + di[1] * t) < 1) { k2 = t; break; }
        I.dock(ax + di[0] * (k2 - 2), az + di[1] * (k2 - 2), di[0], di[1], 14, 3); I.raft(ax + di[0] * (k2 + 6) + di[1] * 7, az + di[1] * (k2 + 6) + di[0] * 7);
        Tower mid = tops[nt / 2], last = tops[nt - 1]; double[] gr = P(c, s, L * .8 + Rm * .35 + ap, l1); I.label(ax, az, "Landing isle"); I.label(f0.x, f0.z, "First hook tower"); I.label(mid.x, mid.z, "Broken spans: grapple or jump"); I.label(last.x, last.z, "Last leap"); I.label(bx, bz, "Gate shrine", (int) Hm + 20); I.label(lo[0], lo[1], "Back ledge, way down"); I.label(gr[0], gr[1], "SECRET: sea-arch grotto under it", 2); I.built(() -> { I.cyl(gr[0], -9, -1, gr[1], 2.6, W2); I.cyl(gr[0], 0, 3, gr[1], 2.2, AIR); for (double t = 0; t < 16; t += .5) for (double w = -1.5; w <= 1.5; w += .5) { double x = gr[0] - c * t - s * w, z = gr[1] - s * t + c * w; I.box(x, -2, z, x, -1, z, WATER); I.box(x, 0, z, x, 2, z, AIR); if (t < 2.5) I.box(x, -2, z, x, -1, z, W2); } }); I.chest(gr[0], 0, gr[1], "secret"); I.block(gr[0] + 1, 0, gr[1], "minecraft:dark_oak_sign[rotation=8,waterlogged=false]", LEAVES); I.hook("sign:causeway.secret", gr[0] + 1, 0, gr[1], Sight.code(0, false));
        for (int k = 0; k < nt; k++) { TempleKit.Frame E = top[k]; E.air(-1, 0, -2, 1, 2, -1); E.box(-1, -1, -2, 1, -1, -1, W); E.bulb("tower" + k, 0, -1, -1); I.protect(E.x - 7, -S + 1, E.z - 7, E.x + 7, E.y + 14, E.z + 7); } top[0].sign(1, 0, -2, 0, -1, "causeway.trial"); F.hook("reward", 0, 5, -5, 0); F.hook("shrine", 0, 3, 0, 12); I.protect(bx - 16, Hm - 8, bz - 16, bx + 16, Hm + 40, bz + 16);
        double[] sf = {ax + u0 * 6 - u1 * 3, az + u1 * 6 + u0 * 3}; I.sign(sf[0], sf[1], F, "causeway.landing"); I.begin(ax, az, 10); I.site(ax, az, 11); I.mustSail("open sea to the pier", ax + di[0] * (k2 + 6) + di[1] * 7, az + di[1] * (k2 + 6) + di[0] * 7, 9);
        for (int k = 0; k < nt; k++) top[k].reach("tower " + (k + 1), 0, 0, -1, 1, 4); F.reach("shrine", 0, 4, -3, 2, 4); I.reach("grotto", gr[0], 0, gr[1], 2, 4); I.note = nt + " towers";
        I.look(F.a + PI / 2 - Math.signum(wrap(dr + PI - F.a - PI / 2)) * .45, 0, 18); I.light = "sunset"; I.pitch = 27; I.zoom = 1.36;
        I.finish(); return I;
    }
    private interface Rise { int at(double t); }
    private static double[] P(double c, double s, double t, double o) { return new double[]{c * t - s * o, s * t + c * o}; }
    private static double line(double bend, boolean two, double t) { return bend * (two ? .75 * Math.sin(2 * PI * t) : Math.sin(PI * t)); }
}
