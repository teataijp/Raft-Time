package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.TempleKit.*;

/** The Drowned Foundry: a shipyard forge fed by a volcano, one end sunk in the sea, a giant hull still on the slip. */
public final class DrownedFoundry implements Blueprint {
    private static void gantry(TempleKit.Frame F, int v, int w, int h, int hook) {
        for (int s = -1; s <= 1; s += 2) { F.tube(1, LOG, new double[]{s * (w + 3), -16, v - 3}, new double[]{s * w, h, v}); F.tube(1, LOG, new double[]{s * (w + 3), -16, v + 3}, new double[]{s * w, h, v}); F.tube(.6, LOG, new double[]{s * (w + 1.5), h * .45, v - 1.6}, new double[]{s * (w + 1.5), h * .45, v + 1.6}); F.horn(s * (w + 1), h, v, s, 0, 6, 5, 1.2, VERDIGRIS); }
        for (int s = -1; s <= 1; s += 2) for (int e = 0; e < 2; e++) F.put(s * (w - 2 - 4 * e), h - 1, v, LANTERN);
        F.box(-w - 1, h, v - 1, w + 1, h + 1, v + 1, LOG); F.box(-w - 1, h + 2, v, w + 1, h + 2, v, VERDIGRIS); F.box(0, h - hook, v, 0, h - 1, v, IRON); F.box(-1, h - hook - 1, v, 1, h - hook - 1, v, COPPER);
    }
    private static void slip(TempleKit.Frame F, double uc, double w, double v0, double v1, double s0, Mat W, Mat W2) {
        F.sdf((a, y, z) -> Math.max(Math.abs(a - uc) - w, Math.max(y - (5 - (z - v0) * s0), Math.max(v0 - z, z - v1))), W2, uc - w - 1, uc + w + 1, -20, 8, v0, v1);
        F.sdf((a, y, z) -> Math.max(Math.abs(Math.abs(a - uc) - w + 1) - 1.1, Math.max(y - (6.5 - (z - v0) * s0), Math.max(v0 - z, z - v1))), W, uc - w - 1, uc + w + 1, -20, 9, v0, v1);
        for (int z = (int) v0 + 3; z < (int) v1; z += 4) { int y = (int) (5 - (z - v0) * s0); F.box(uc - w + 2, y, z, uc + w - 2, y, z, LOG); }
    }
    @Override public Volume build(long seed) {
        Rng r = new Rng(seed * 7 + 3); String pal = new String[]{"ash", "savanna", "cold", "storm"}[mod((int) seed - 1, 4)]; TempleKit I = new TempleKit(212, 118, seed, 22, pal); Pal p = I.p; int n2 = I.n2, S = I.sea;
        Mat[] ws = switch (pal) { case "ash" -> new Mat[]{BRICK_DEEP, DEEPSLATE, BRICK}; case "savanna" -> new Mat[]{TERRACOTTA_WHITE, SANDSTONE, BRICK}; default -> new Mat[]{BRICK, ANDESITE, BRICK_DEEP}; }; Mat W = ws[0], W2 = ws[1], W3 = ws[2];
        int q = r.integers(4); TempleKit.Frame F = I.new Frame(0, 0, 0, q); double[] U = I.field((x, z, c) -> F.U(x, z)), V = I.field((x, z, c) -> F.V(x, z)), wx = I.wob(8, 24, 1), wz = I.wob(8, 24, 2); int sd = r.random() < .5 ? 1 : -1;
        int hw0 = r.integers(22, 29); double Hk = r.uniform(26, 36), vu = sd * r.uniform(10, 26), vv = -r.uniform(50, 56); // the -sd end of the yard has sunk
        double[] d = I.coast(I.field((x, z, c) -> { double u = U[c] + wx[c], v = V[c] + wz[c], f = Math.max(Math.max(u * sd - hw0 - 22, -u * sd - hw0 - 1), Math.max(-v - 52, v - 19)); f = smin(f, ell(u, v, vu, vv + 2, 38, 26, 0), 14); return smin(f, ell(u, v, sd * (hw0 + 18), -6, 24, 30, 0), 10); }));
        double[] e = I.field((x, z, c) -> hypot(U[c] - vu + wx[c] * .8, (V[c] - vv) * 1.05 + wz[c] * .8)), cone = I.field((x, z, c) -> Hk * Math.pow(clip(1 - e[c] / 46, 0, 1), 1.35) * 1.25); double cr = r.uniform(6, 8.5);
        double[] h = I.profile(d, (x, z, c) -> Math.max(4, cone[c]), k(8), .8, 5, 1.2); I.edit(h, (v, x, z, c) -> d[c] > 0 && cone[c] > 4 ? Math.max(v, (cone[c] + 2.5 * ridge(x / 14, z / 14, seed + 4, 3) * clip((cone[c] - 4) / 8, 0, 1)) * clip(d[c] / 5, 0, 1)) : v); I.steps(h, 6, .45, 8);
        I.edit(h, (v, x, z, c) -> { double u = Math.abs(U[c]), w = V[c]; if (u < hw0 + 12 && w > -30 && w < 16 && d[c] > 0) v = 5; if (w > 14 && w < 74 && u < hw0 + 18) v = Math.min(v, Math.max(3.5 - (w - 14) * .42, -19)); return e[c] < cr + 3 ? Math.min(v, Hk - 3) : v; });
        I.flat(h, F.P(sd * (hw0 + 20), -4), 13, 5, 6); I.edit(h, (v, x, z, c) -> d[c] > -2 ? v - sm(hw0 * .35, hw0 + 4, -sd * U[c]) * sm(-42, -18, V[c] + 6 * fbm(x / 15, z / 15, seed + 6)) * 8 : v);
        I.ground(h); double[] back = I.field((x, z, c) -> sm(5, -45, V[c])); I.erode(d, back); I.talus(d, back, 45); List<double[]> st = new ArrayList<>(); for (double a : r.uniform(-34, 34, r.integers(2, 5))) { double[] o = F.P(vu + a, vv - r.uniform(30, 40)); st.add(new double[]{o[0], o[1], r.uniform(3, 5), r.uniform(7, 20)}); } I.stacks(st);
        I.clothe(3, 1.6, 2); double cx = F.X(vu, vv), cz = F.Z(vu, vv); I.built(() -> { I.cyl(cx, Hk - 9, Hk + 12, cz, cr, AIR); I.cyl(cx, Hk - 10, Hk - 6, cz, cr + 1.5, LAVA); I.cyl(cx, Hk - 11, Hk - 11, cz, cr + 3, BLACKSTONE); });
        for (int c = 0; c < n2; c++) if (e[c] < cr + 9 + 3 * fbm(I.X[c] / 6, I.Z[c] / 6, seed + 7)) for (int y = 0; y < I.ny; y++) if (I.is(c, y, p.top())) I.set(c, y, BLACKSTONE); I.flood();
        // lava race: crater, hall, yard, sea
        int vh0 = -26, vh1 = -4, ul = rint(vu * .35); Volume.Line race = I.seg(U, V, new double[][]{{vu, vv + cr - 1}, {vu * .8, -40}, {ul, vh0 - 1}}); double[] ds = race.d(), ps = race.t(); int[] fl = I.floor();
        I.built(() -> { for (int c = 0; c < n2; c++) if (ds[c] < 2.6 && V[c] > vv + cr - 2) { int yl = rint(Hk - 7 - (Hk - 7 - 13) * sm(0, .92, ps[c])), y = S + yl;
            if (ds[c] < 1.3) { boolean pier = yl - (fl[c] - S + 1) < 4 || (int) (ps[c] * 40) % 5 == 0; if (pier) for (int g = 1; g < y; g++) if (I.get(c, g) == 0) I.set(c, g, W2); I.set(c, y - 2, W); I.set(c, y - 1, LAVA); for (int g = 0; g < 6; g++) I.set(c, y + g, AIR); }
            else { for (int g = -2; g < 1; g++) I.set(c, y + g, W); for (int g = 1; g < 6; g++) I.set(c, y + g, AIR); } } });

        // the hall: saw-tooth roof, one end sunk
        int hh = r.integers(13, 17), bay = r.integers(8, 11), nb = 2 * hw0 / bay, hw = nb * bay / 2, R5 = 5 + hh; F.air(-hw, 5, vh0, hw, R5 + 10, vh1); F.box(-hw - 2, -12, vh0 - 2, hw + 2, 4, vh1 + 2, W2); F.box(-hw - 1, 4, vh0 - 1, hw + 1, 4, vh1 + 1, W);
        F.box(-hw, 5, vh0, hw, R5, vh0 + 1, W); F.box(-hw, 5, vh1 - 1, hw, R5, vh1, W); F.box(-hw, 5, vh0, -hw + 1, R5, vh1, W); F.box(hw - 1, 5, vh0, hw, R5, vh1, W);
        for (int b = 0; b <= nb; b++) {
            int x = -hw + b * bay; for (int v : new int[]{vh0 - 1, vh1 + 1}) { F.box(x - 1, 4, v - 1, x + 1, R5 + 1, v + 1, W3); F.box(x - 1, R5 + 2, v, x + 1, R5 + 2, v, VERDIGRIS); } if (b == nb) break;
            for (int t = 0; t < bay; t++) { int g = (int) (t * .8); F.box(x + t, R5 + 1, vh0, x + t, R5 + 1 + g, vh0 + 1, W); F.box(x + t, R5 + 1, vh1 - 1, x + t, R5 + 1 + g, vh1, W); F.box(x + t, R5 + 1 + g, vh0 - 1, x + t, R5 + 2 + g, vh1 + 1, t % 4 != 0 ? VERDIGRIS : COPPER); }
            int g = (int) (bay * .8), c = x + bay / 2; F.box(x + bay - 1, R5, vh0 + 2, x + bay - 1, R5 + g - 1, vh1 - 2, W3); for (int z = vh0 + 4; z < vh1 - 3; z += 4) F.box(x + bay - 1, R5 + 1, z, x + bay - 1, R5 + g - 2, z + 1, GLOWSTONE);
            int top = Math.abs(c) < bay ? 11 : 10; F.sdf((a, y, z) -> Math.max(hypot(a - c, Math.max(y - top, 0)) - 2.6, 5 - y), null, x + 1, x + bay - 1, 5, 17, vh1 - 1, vh1 + 1); if (r.random() < .6) F.sdf((a, y, z) -> Math.max(hypot(a - c, Math.max(y - 11, 0)) - 2, 8 - y), null, x + 1, x + bay - 1, 5, 17, vh0 - 1, vh0 + 1);
        }
        // chimneys, one of them fallen
        int nc = r.integers(3, 6), bk = r.integers(nc);
        for (int i = 0; i < nc; i++) {
            double x0 = -hw + 6 + (2 * hw - 12) * i / (double) (nc - 1); int Hc = (int) (r.uniform(34, 50) * (i == nc / 2 ? 1.12 : 1)); double R = r.uniform(3.2, 4.4), x = x0 + (Math.abs(x0 - ul) > 7 ? 0 : 8 * Math.signum(x0 - ul + .1)); int kp = i != bk ? Hc : (int) (Hc * .55), v = vh0 - 6;
            F.box(x - R - 2, -10, v - R - 2, x + R + 2, 9, v + R + 2, W2); F.cone(x, 9, kp, v, R + .8, R * .7 + .6, W); for (int y = 16; y < kp - 2; y += 9) F.cyl(x, y, y, v, R + 1.4 - .5 * y / Hc, y / 9 % 2 == 1 ? COPPER : VERDIGRIS);
            if (i != bk) { F.cyl(x, Hc - 2, Hc + 1, v, R + .6, W3); F.cyl(x, Hc - 4, Hc + 3, v, R - 1.4, AIR); F.cyl(x, Hc - 5, Hc - 3, v, R - 1.2, MAGMA); int[][] D = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}}; for (int[] g : D) F.horn(x + R * g[0], Hc + 1, v + R * g[1], g[0], g[1], 3, 5, 1., COPPER); }
            else { F.sdf((a, y, z) -> y > kp - 7 + 4 * Math.sin(a * 1.3 + z) + 2 * Math.cos(z * 2) ? -1 : 1, null, x - 8, x + 8, kp - 9, kp + 3, v - 8, v + 8); int g = F.at(x - R - 9, v - 9); F.tube(R * .8, W, new double[]{x - R - 9, g + 2, v - 9}, new double[]{x - R - 12, g + 3, v - 20}); }
        }
        // inside: crucible, trip hammers, the great anvil
        F.box(-hw + 2, 4, vh0 + 2, hw - 2, 4, vh1 - 2, W3); int vc = -15; F.cyl(ul, 5, 7, vh0 + 7, 5.2, BLACKSTONE); F.cyl(ul, 6, 8, vh0 + 7, 3.8, LAVA); F.cyl(ul, 6, 6, vh0 + 7, 3.8, MAGMA); F.cyl(ul, 7, 8, vh0 + 7, 3.8, AIR);
        // the race ends at an iron gate in the back wall; behind it a dry trough runs out over the cold crucible
        F.air(ul - 1, 12, vh0 - 2, ul + 1, 15, vh0 + 3); F.box(ul - 1, 11, vh0 - 2, ul + 1, 12, vh0 + 3, W); F.box(ul, 12, vh0 - 1, ul, 12, vh0 + 3, AIR); F.box(ul - 1, 12, vh0 - 2, ul + 1, 14, vh0 - 2, IRON); F.air(ul, 12, vh0 + 4, ul, 12, vh0 + 4); F.span("race", ul, 12, vh0 - 2, ul, 12, vh0 + 4); F.hook("spout", ul, 8, vh0 + 4, 0); F.hook("crucible", ul, 7, vh0 + 7, 3.8); F.span("gate", ul - 1, 13, vh0 - 2, ul + 1, 14, vh0 - 2);
        int ua = Math.abs(ul) + bay > hw - 6 ? ul - sd * bay : ul + sd * bay; // the anvil keeps clear of the end wall
        F.box(ua - 3, 5, vc - 2, ua + 3, 5, vc + 2, BLACKSTONE); F.box(ua - 1, 6, vc - 1, ua + 1, 7, vc + 1, IRON); F.box(ua - 3, 8, vc - 1, ua + 3, 9, vc + 1, IRON); F.box(ua - 5, 9, vc, ua - 4, 9, vc, IRON); F.box(ua - 1, 10, vc, ua + 1, 12, vc, COPPER); F.put(ua, 13, vc, GOLD); F.put(ua - 2, 10, vc, GOLD);
        for (int b = 1; b < nb; b++) { int x = -hw + b * bay;
            if (Math.abs(x - ul) > 5 && Math.abs(x - ua) > 4) { F.box(x, 5, vc - 6, x, R5, vc - 6, LOG_DARK); F.box(x, 5, vc + 6, x, R5, vc + 6, LOG_DARK); F.box(x, 12, vc - 6, x, 12, vc + 6, LOG_DARK); F.box(x, 8, vc, x, 12, vc, LOG_DARK); F.box(x - 1, 6, vc - 1, x + 1, 8, vc + 1, IRON); F.box(x - 1, 5, vc - 1, x + 1, 5, vc + 1, BLACKSTONE); }
            F.put(x, R5 - 1, vc, LANTERN); }
        // lava runnel from the hall through the yard, quenched at the sea
        for (int v = vh1 - 3; v < 19; v++) { F.box(ul - 2, 3, v, ul + 2, 4, v, W); F.put(ul, 4, v, AIR); if (v <= vh1 + 1) F.air(ul - 1, 5, v, ul + 1, 8, v); }
        F.box(ul - 2, -6, 17, ul + 2, 4, 19, W); F.sdf((a, y, z) -> hypot((a - ul) / 7, (z - 22) / 6) + y / 3 - .6 + .25 * Math.sin(a * 1.7) + .2 * Math.sin(z * 2.1), OBSIDIAN, ul - 10, ul + 10, -12, 1, 14, 32); F.put(ul, 0, 21, MAGMA); F.box(ul - 1, 0, 20, ul + 1, 0, 22, MAGMA); F.air(ul, 1, 20, ul, 6, 20); F.put(ul, 4, 19, AIR); F.span("runnel", ul, 4, vh1 - 3, ul, 4, 19);

        // slipways and the giant hull
        double L = r.uniform(50, 62), B = r.uniform(9, 11.5), D = r.uniform(13, 16), sl = .2; int us = ul + sd * (int) (B + 8), u2 = ul - sd * r.integers(11, 14), v0 = 4; slip(F, us, B + 2, 0, L + 10, sl, W, W2); slip(F, u2, 6, 4, 40, .3, W, W2);
        int kind = (int) (seed / 5 % 3); // the hull: half planked, ready to launch, or bare ribs
        double prog = kind == 1 ? r.uniform(.35, .75) + .75 : r.uniform(.35, .75); boolean inv = r.random() < .3; Mat[] mt = {LOG, PLANKS, COPPER, LOG_DARK, PLANKS, LOG_DARK};
        for (int mode = 0; mode < 6; mode++) { int md = mode; if (kind == 2 && mode == 1) continue; F.sdf((a, y, z) -> {
            double t = (z - v0) / L; if (inv) t = 1 - t; y -= 7 - (z - v0) * sl; double b = B * clip(1 - Math.pow(Math.abs((t - .42) / .62), 2.4), 0, 1), sheer = D + 7 * (t - .45) * (t - .45) * 4, yy = clip(y / D, 0, 1.3), w = b * Math.pow(yy, .45) * (.85 + .15 * yy), x = Math.abs(a - us), sh = Math.max(Math.abs(x - w + .6) - 1.0, Math.max(Math.abs(t - .5) - .52, -y));
            return switch (md) {
                case 0 -> Math.max(Math.max(sh - .4, mod(z, 5) - 1.0), y - sheer - 1.5 * Math.sin(t * 23 + Math.signum(a - us)) * 2);
                case 1 -> Math.max(sh, y - ((a - us) * sd < 0 ? .62 : 1.0) * sheer * clip(prog * 2.1 - t * 1.0 + .12 * Math.sin(t * 31), .1, 1));
                case 2 -> Math.max(sh, y - .38 * D * clip(prog * 2.3 - t * 1.1, .0, 1) - .8 * Math.sin(t * 40));
                case 3 -> Math.max(Math.max(x - 1.1, Math.abs(y + 1) - 1.2), Math.abs(t - .5) - .54);
                case 4 -> Math.max(Math.max(x - w, Math.abs(y - .62 * D) - .6), Math.max(mod(z, 8) - 1.0, Math.abs(t - .42) - .44));
                default -> Math.max(Math.max(x - 1.1, Math.abs(Math.abs(t - .5) - .53) * L - 1.4 - clip(y, 0, 30) * .05), Math.max(-y, y - sheer - 5)); }; }, mt[md], us - B - 2, us + B + 2, -14, 40, v0 - 4, v0 + L + 4); }
        TempleKit.Frame G = I.new Frame(F.X(us, 0), F.Z(us, 0), 0, q); for (int i = 0, ng = r.integers(2, 4); i < ng; i++) gantry(G, (int) (v0 + L * (.06 + .84 * i / (ng - 1))), (int) (B + 4), (int) (D + 19 - (i * L * .12)), r.integers(5, 12));
        TempleKit.Frame G2 = I.new Frame(F.X(u2, 0), F.Z(u2, 0), 0, q); G2.sdf((a, y, z) -> Math.abs(hypot(a, y + 1 - (28 - z) * .1) - 5.2) - .9 + Math.max(0, mod(z, 4) - 1.4) * 3 + Math.max(0, Math.abs(z - 28) - 11) * 5, LOG_DARK, -8, 8, -10, 9, 14, 44); // a small sunk hull on the second slip
        // the sunk end: roof and wall broken away, sea inside
        boolean[] gone = Mat.set(W, W3, VERDIGRIS, COPPER, GLOWSTONE, LANTERN, LOG_DARK);
        I.built(() -> { for (int c = 0; c < n2; c++) { double es = -sd * U[c], N = fbm(U[c] / 7, V[c] / 7, seed + 66), w = V[c]; if (!(w > vh0 - 2)) continue; boolean near = Math.abs(U[c]) < hw + 6 && w < 2;
            if (near) for (int y = S + 4; y < I.ny; y++) if (es > hw * .62 + clip(S + 24 - y, -4, 40) * .35 + 5 * N && gone[I.get(c, y) & 255]) I.set(c, y, AIR);
            if (es > hw * .55 + 3 * N && es < hw - 1.5 && w > vh0 + 1 && w < vh1 - 1) for (int y = S - 6; y < S + 5; y++) if ((es - hw * .55) * .8 > S + 5 - y) I.set(c, y, y < S ? WATER : AIR); } });
        if (kind == 1) for (double t : new double[]{.3, .62}) { double z = v0 + L * t, y = 7 - L * t * sl; F.box(us, y, z, us, y + D + 20, z, LOG_DARK); F.box(us - 7, y + D + 14, z, us + 7, y + D + 14, z, LOG); F.put(us, y + D + 21, z, GOLD); }
        if (kind == 2) for (int i = 0; i < 5; i++) { double z = 10 + i * 9; int y = (int) (5 - z * sl) + 1; F.box(us - B + 1, y, z, us - B + 3, y + 1 + i % 2, z + 5, i % 2 == 0 ? PLANKS : LOG); }
        // hammers that still stand on dry floor
        List<int[]> hm = new ArrayList<>(); for (int b = 1; b < nb; b++) { int x = -hw + b * bay; if (Math.abs(x - ul) > 5 && Math.abs(x - ua) > 4 && clear(I, F, x, vc, true)) hm.add(new int[]{x, vc}); }
        for (int i = 0; i < 2 * hw && hm.size() < 3; i++) for (int g = -1; g < 2 && hm.size() < 3; g += 2) { int x = ua + sd * 3 + g * i, v = -9; boolean ok = Math.abs(x) < hw - 5 && Math.abs(x - ul) > 5 && clear(I, F, x, v, false); for (int[] o1 : hm) ok &= hypot(x - o1[0], v - o1[1]) > 7.5; if (!ok) continue; hm.add(new int[]{x, v});
            F.box(x - 3, 5, v, x - 3, 12, v, LOG_DARK); F.box(x + 3, 5, v, x + 3, 12, v, LOG_DARK); F.box(x - 4, 13, v, x + 4, 13, v, LOG_DARK); F.box(x, 9, v, x, 12, v, LOG_DARK); F.box(x - 1, 6, v - 1, x + 1, 8, v + 1, IRON); F.box(x - 1, 5, v - 1, x + 1, 5, v + 1, BLACKSTONE); }
        int ham = hm.size(); for (int i = 0; i < ham; i++) F.bulb("hammer" + i, hm.get(i)[0], 5, hm.get(i)[1]);
        // the sluice stands where the race runs level with the slope
        int sc = -1; double sb = 1e9; for (int c = 0; c < n2; c++) if (ds[c] > 1.4 && ds[c] < 2.5 && V[c] > vv + cr + 3 && V[c] < vh0 - 8) { int yl = rint(Hk - 7 - (Hk - 7 - 13) * sm(0, .92, ps[c])); double w = 9; for (int[] o : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) w = Math.min(w, Math.abs(fl[I.cell(I.X[c] + o[0], I.Z[c] + o[1])] - S - yl)); w += .05 * Math.abs(V[c] + 40); if (w < sb) { sb = w; sc = c; } }
        int sy = rint(Hk - 7 - (Hk - 7 - 13) * sm(0, .92, ps[sc])); double su = F.U(I.X[sc], I.Z[sc]), sv = F.V(I.X[sc], I.Z[sc]); F.bulb("sluice", su, sy + 1, sv); F.put(su, sy + 2, sv, GOLD);
        F.crest(ul, hh > 14 ? 8 + hh - 9 : 7 + hh - 6, vh1 + 1); double[] nc0 = F.P(0, -10); I.tideline((x, z, c) -> hypot(x - nc0[0], z - nc0[1]) < hw + 20, TL + 2, W); I.age((x, z, c) -> Math.abs(U[c]) < hw + 6 && V[c] > -36 && V[c] < 2, .05, pal.equals("ash") || pal.equals("cold") ? new Mat[]{GRAVEL, MAGMA, GRAVEL} : new Mat[]{MOSS, BRICK_MOSSY, GRAVEL}, 0, 12, W, W2);
        I.plant(.014, I.field((x, z, c) -> (Math.abs(U[c]) > hw + 9 || V[c] < -40) && e[c] > cr + 12 && ds[c] > 4 && hypot(U[c] - sd * (hw + 20), V[c] + 4) > 12 && V[c] < 18 ? 1 : 0), 26); I.reefs((x, z, c) -> V[c] < 10 ? 1 : 0, .03);
        if (pal.equals("ash") || pal.equals("storm")) I.scatter(MAGMA, .02, Opt.o().where((x, z, c) -> e[c] < cr + 14 ? 1 : 0).lo(4));
        double[] o = F.P(sd * (hw + 20), -4); int dx = F.c * sd, dz = F.sn * sd, k = 30; for (int t = 10; t < 40; t++) if (I.at(o[0] + dx * t, o[1] + dz * t) < 1) { k = t; break; } I.dock(o[0] + dx * (k - 2), o[1] + dz * (k - 2), dx, dz, 13, 3); I.raft(o[0] + dx * (k + 5) + dz * sd * 7, o[1] + dz * (k + 5) + dx * sd * 7);
        F.label(sd * (hw + 20), -4, "Yard landing"); F.label(us, L * .6, "The unfinished hull"); F.label(ul, vh0 + 8, "Crucible and great anvil", 30); F.label(vu, vv, "Vent"); F.label(-sd * hw * .8, -14, "Drowned bay"); F.label(u2, 30, "SECRET: sunk hull hold"); int gc = I.cell(G2.X(0, 32), G2.Z(0, 32)), gy = -9; while (gy < 0 && !(I.is(gc, S + gy, WATER) && I.is(gc, S + gy + 1, WATER))) gy++; G2.chest(0, gy, 32, "secret"); G2.sign(1, gy, 32, 0, -1, "foundry.secret"); G2.guard(0, gy + 1, 35, "drowned"); G2.guard(0, gy + 1, 28, "drowned");
        F.hook("hall", 0, 5, vc, hw + 14); F.hook("reward", ua, 6, vc + 2, 0); F.sign(ul + 4, 5, vh1 + 4, 0, 1, "foundry.trial"); F.sign(sd * (hw + 8), 5, 2, sd, 0, "foundry.landing"); F.protect(-hw - 8, -12, vh0 - 14, hw + 8, 62, 6); I.begin(o[0], o[1], 10); I.site(o[0], o[1], 11);
        F.reach("sluice", su, sy + 1, sv, 3, 0); for (int i = 0; i < ham; i++) { Anchor a = null; for (Anchor g : I.anchors) if (g.arg().equals("hammer" + i)) a = g; I.reach("hammer " + (i + 1), a.x(), a.y(), a.z(), 3, 0); } if (ham < 2) I.reach("two hammers", 1e5, 0, 0, 0, 0); F.reach("anvil", ua, 6, vc + 3, 2, 0); G2.reach("hull hold", 0, gy, 32, 2, 0);
        I.look(F.a + PI / 2, -32 * sd, 15); I.light = "sunset"; I.pitch = 30;
        I.note = ham + " hammers"; I.finish(); return I;
    }
    /** Level dry floor for a hammer, with nothing over it unless one stands there already. */
    private static boolean clear(TempleKit I, TempleKit.Frame F, int x, int v, boolean built) {
        for (int a = -3; a < 4; a++) for (int g = -3; g < 4; g++) { int c = I.cell(F.X(x + a, v + g), F.Z(x + a, v + g)); if (Mat.kind(I.get(c, I.sea + 4)) != 1) return false; if (!built) for (int y = 5; y < 9; y++) if (I.get(c, I.sea + y) != 0) return false; } return !built || I.is(I.cell(F.X(x, v), F.Z(x, v)), I.sea + 7, IRON);
    }
}
