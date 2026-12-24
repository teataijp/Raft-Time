package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.TempleKit.*;

/** The Diver's Well: a round shaft of galleries sunk through a green island into a drowned hall, a great bell hung over it. */
public final class DiversWell implements Blueprint {
    @Override public Volume build(long seed) {
        Rng r = new Rng(seed * 7 + 4); String pal = new String[]{"temperate", "mangrove", "pale", "lush"}[mod((int) seed - 1, 4)]; TempleKit I = new TempleKit(184, 128, seed, 60, pal); int n2 = I.n2, S = I.sea;
        Mat[] ws = switch (pal) { case "temperate" -> new Mat[]{PRISMARINE_BRICK, ANDESITE, CALCITE}; case "mangrove" -> new Mat[]{SANDSTONE, CALCITE, BRICK_MOSSY}; case "pale" -> new Mat[]{BRICK, ANDESITE, PRISMARINE_BRICK}; default -> new Mat[]{QUARTZ, CALCITE, PRISMARINE_BRICK}; }; Mat W = ws[0], W2 = ws[1], W3 = ws[2];
        int q = r.integers(4); double op = q * PI / 2 + PI / 2, c = Math.cos(op), s = Math.sin(op); double[] wx = I.wob(8, 24, 1), wz = I.wob(8, 24, 2); int sd = r.random() < .5 ? 1 : -1;
        int Rs = r.integers(17, 22); double Hc = r.uniform(17, 26), wind = op + PI + sd * r.uniform(.2, .9), lx = c * 16 + s * sd * 40, lz = s * 16 - c * sd * 40, la = r.uniform(0, 3);
        double[] d = I.coast(I.field((x, z, i) -> { double a = x + wx[i], b = z + wz[i], f = smin(ell(a, b, 0, 0, Rs + 30, Rs + 24, wind), ell(a, b, lx, lz, 27, 22, la), 12); return smin(f, ell(a, b, c * 34 - s * sd * 22, s * 34 + c * sd * 22, 20, 17, 0), 8); }));
        double[] rim = I.field((x, z, i) -> sm(.05, .95, (x * Math.cos(wind) + z * Math.sin(wind)) / (Rs + 28) + .18 * fbm(x / 20, z / 20, seed + 5))), h = I.profile(d, (x, z, i) -> 5 + (Hc - 3) * rim[i], (x, z, i) -> 14 - 10 * rim[i], 1.5, 7, 2);
        I.steps(h, 5, .65, 4); I.flat(h, lx, lz, 14, 5, 8); I.edit(h, (v, x, z, i) -> { double R = hypot(x, z), g = sm(Rs + 5, Rs + 15, R); return R < Rs + 13 ? v * g + 5 * (1 - g) : v; });
        // blue eyes: smaller natural sinks full of sea water
        List<double[]> eyes = new ArrayList<>();
        for (int k = 0, n = r.integers(2, 5); k < n; k++) for (int t = 0; t < 60; t++) {
            double a = r.uniform(0, 6.28), R = r.uniform(Rs + 17, Rs + 36), x = Math.cos(a) * R, z = Math.sin(a) * R, g = r.uniform(4, 7.5); int i = I.cell(x, z); boolean ok = d[i] > g + 4 && hypot(x - lx, z - lz) > g + 15 && h[i] < 12 && Math.abs(-x * s + z * c) > 9; for (double[] o : eyes) ok &= hypot(x - o[0], z - o[1]) > g + o[2] + 3; if (ok) { eyes.add(new double[]{x, z, g}); break; } }
        for (double[] o : eyes) I.edit(h, (v, x, z, i) -> { double e = hypot(x - o[0] + wx[i] * .35, z - o[1] + wz[i] * .35); return e < o[2] ? -14 : e < o[2] + 3 ? Math.min(v, 1 + 1.3 * (e - o[2])) : v; });
        I.ground(h); I.erode(d, I.field((x, z, i) -> sm(.2, .7, rim[i])), 12, 5, 12); I.talus(d, rim, 40); List<double[]> st = new ArrayList<>(); for (double a : r.uniform(-.7, .7, r.integers(1, 4))) st.add(new double[]{Math.cos(wind + a) * (Rs + r.uniform(38, 46)), Math.sin(wind + a) * (Rs + r.uniform(36, 44)), r.uniform(3, 5), r.uniform(8, 20)}); I.stacks(st);
        I.clothe(); I.flood();

        // the shaft; y in the frame: 0 = paving, -Db = floor of the hall
        TempleKit.Frame F = I.new Frame(0, 0, 5, q); int Db = r.integers(44, 51), ng = r.integers(4, 7); double pitch = (Db - 12) / (double) ng; int wl = (int) (-Db * r.uniform(.52, .68)), tw = r.random() < .5 ? 1 : -1;
        Stormspire.Rad rs = y -> y > -Db + 13 ? Rs - (Rs - 10) * Math.pow(clip(-y / (Db - 13), 0, 1), 1.2) : 9.; double Rh = r2(r), hs = Db - 9;
        F.sdf((u, y, v) -> hypot(u, v) - rs.at(y) - 3.5, W2, -Rs - 6, Rs + 6, -Db + 10, -1, -Rs - 6, Rs + 6); F.sdf((u, y, v) -> hypot(u, v) - rs.at(y), null, -Rs - 4, Rs + 4, -Db + 8, 20, -Rs - 4, Rs + 4);
        F.sdf((u, y, v) -> { double a = Math.max(y + hs - 4, 0) * 1.75, b = Math.min(y + hs - 4, 0) * .3; return Math.sqrt(u * u + v * v + a * a + b * b) - Rh - 2.5; }, W2, -28, 28, -Db - 3, -Db + 20, -28, 28);
        F.sdf((u, y, v) -> { double a = Math.max(y + hs - 4, 0) * 1.75; return Math.max(Math.sqrt(u * u + v * v + a * a) - Rh, -Db - y); }, null, -28, 28, -Db, -Db + 20, -28, 28); F.sdf((u, y, v) -> hypot(u, v) - 9, null, -10, 10, -Db + 6, -Db + 18, -10, 10);
        // galleries: ledge, arcade cut back into the rock, rail; a stair round the wall links them
        int[] lev = new int[ng]; for (int k = 0; k < ng; k++) lev[k] = -rint(pitch * (k + 1));
        for (int i = 0; i < ng; i++) {
            int y0 = lev[i], N = 0; double Ro = rs.at(y0); N = r.choice(8, 10, 12, 14);
            F.sdf((u, y, v) -> { double g = hypot(u, v); return Math.max(Math.max(g - Ro - 6.5, Ro - 1 - g), Math.max(y0 - y, y - y0 - 5.2)); }, null, -Ro - 8, Ro + 8, y0, y0 + 6, -Ro - 8, Ro + 8);
            F.ring(0, y0 - 1, y0 - 1, 0, Ro + 7, W, 10.2); F.ring(0, y0 - 2, y0 - 2, 0, Ro + 6, i % 2 == 1 ? W3 : W, 8.6); F.ring(0, y0 - 1, y0 - 1, 0, Ro - 2.4, VERDIGRIS, .9); F.ring(0, y0 + 5, y0 + 5, 0, Ro + 2, W, 2.4);
            for (int k = 0; k < N; k++) { double a = k / (double) N * 2 * PI + i * .3; int u = rint((Ro + .6) * Math.cos(a)), v = rint((Ro + .6) * Math.sin(a)); F.box(u, y0, v, u, y0 + 4, v, W); F.put(rint((Ro + 5.5) * Math.cos(a + PI / N)), y0 + 1, rint((Ro + 5.5) * Math.sin(a + PI / N)), k % 2 == 1 ? SEA_LANTERN : W2); }
        }
        F.sdf((u, y, v) -> Math.max(Math.abs(hypot(u, v) - rs.at(y) + 1.6) - 1.9, Math.abs((mod(Math.atan2(v, u) * tw / (2 * PI) - y / pitch + .5, 1) - .5) * pitch) - .55), W, -Rs - 1, Rs + 1, -Db + 13, -1, -Rs - 1, Rs + 1);
        F.sdf((u, y, v) -> Math.max(Math.abs(hypot(u, v) - rs.at(y) + 1.6) - 1.9, Math.abs((mod(Math.atan2(v, u) * tw / (2 * PI) - (y - 2.4) / pitch + .5, 1) - .5) * pitch) - 1.7), null, -Rs - 1, Rs + 1, -Db + 13, 0, -Rs - 1, Rs + 1);
        // drowned hall
        F.cyl(0, -Db - 1, -Db - 1, 0, Rh + 1, W); int nh = r.choice(6, 8, 10); for (int k = 0; k < nh; k++) { double a = (k + .5) / nh * 2 * PI; F.pillar((Rh - 6) * Math.cos(a), (Rh - 6) * Math.sin(a), -Db, 10, 1.4, W, VERDIGRIS, 1); F.put(rint((Rh - 3) * Math.cos(a + PI / nh)), -Db + 1, rint((Rh - 3) * Math.sin(a + PI / nh)), SEA_LANTERN); }
        for (int k = 0; k < 3; k++) F.cyl(0, -Db + k, -Db + k, 0, 7 - k * 1.6, k % 2 == 0 ? W : W3); F.box(0, -Db + 3, 0, 0, -Db + 4, 0, GOLD); F.cyl(0, -Db + 5, -Db + 6, 0, 1.6, COPPER); F.put(0, -Db + 7, 0, SEA_LANTERN); for (int[] a : new int[][]{{2, 0}, {0, 2}, {-2, 0}, {0, -2}}) F.put(a[0], -Db + 3, a[1], GOLD);
        I.built(() -> { for (int i = 0; i < n2; i++) if (hypot(I.X[i], I.Z[i]) < Rh + 3) for (int y = S + 5 - Db; y < S + 5 + wl; y++) if (I.get(i, y) == 0) I.set(i, y, WATER); });
        for (int k = 0, nf = r.integers(2, 4); k < nf; k++) { double a = r.uniform(0, 6.28), Ro = rs.at(-5), x = (Ro + 2) * Math.cos(a), z = (Ro + 2) * Math.sin(a), R = rs.at(-6) - 2.2; for (double e : new double[]{-.5, .5, 1.5}) for (int y = wl; y < -5; y++) F.put(R * Math.cos(a) - e * Math.sin(a), y, R * Math.sin(a) + e * Math.cos(a), WATER);
            F.tube(1.6, VERDIGRIS, new double[]{x * 1.25, -4, z * 1.25}, new double[]{x * .9, -5, z * .9}); F.tube(.8, WATER, new double[]{x * 1.25, -4, z * 1.25}, new double[]{x * .86, -5, z * .86}); }
        // a passage from a gallery to the nearest blue eye, kept dry by an old sea door
        int tl = -13; for (int v : lev) if (Math.abs(v + 12) < Math.abs(tl + 12) + (tl == -13 ? 9 : 0) && v <= -8 && v >= -16) tl = v; final int TY = tl; double[] tc = null;
        if (!eyes.isEmpty()) {
            double[] o = eyes.get(0); double ou = F.U(o[0], o[1]), ov = F.V(o[0], o[1]), R = hypot(ou, ov), du = ou / R, dv = ov / R, g = o[2]; boolean along = Math.abs(du) > Math.abs(dv); int su = along ? (int) Math.signum(du) : 0, sv = along ? 0 : (int) Math.signum(dv); double at = R - g - 5; int pu = rint(du * at), pv = rint(dv * at);
            F.tube(new double[][]{{du * (Rs - 4), TY + 1.3, dv * (Rs - 4)}, {ou, TY + 1.3, ov}}, new double[]{1.8}, null); F.sdf((u, y, v) -> { double t = u * du + v * dv; return Math.max(Math.abs(t - at) - 1.6, hypot(u * dv - v * du, y - TY - 1.3) - 4); }, W3, pu - 7, pu + 7, TY - 3, TY + 6, pv - 7, pv + 7);
            F.air(pu - 3 * su, TY, pv - 3 * sv, pu + 3 * su, TY + 1, pv + 3 * sv); F.box(pu - 3 * su, TY - 1, pv - 3 * sv, pu + 3 * su, TY - 1, pv + 3 * sv, W3); F.box(pu + su, TY, pv + sv, pu + 3 * su, TY + 1, pv + 3 * sv, WATER); I.built(() -> I.solid((i, y, w) -> w == 0 && y < S && I.disc(i, o[0], o[1], g + 3), WATER));
            for (int e = 0; e < 2; e++) F.block(pu, TY + e, pv, "minecraft:dark_oak_door[facing=" + F.dir(su, sv) + ",half=" + (e == 0 ? "lower" : "upper") + ",hinge=left,open=false,powered=false]", PLANKS_DARK);
            double ta = (Rs + 7 + at) / 2; tc = new double[]{rint(du * ta - dv * 2.4), rint(dv * ta + du * 2.4)}; F.air(tc[0] - 1, TY, tc[1] - 1, tc[0] + 1, TY + 1, tc[1] + 1); F.box(tc[0] - 1, TY - 1, tc[1] - 1, tc[0] + 1, TY - 1, tc[1] + 1, W3); F.chest(tc[0], TY, tc[1], "secret"); F.sign(tc[0] + 1, TY, tc[1] + 1, -du, -dv, "well.secret"); F.put(rint(du * (Rs + 9)), TY + 3, rint(dv * (Rs + 9)), SEA_LANTERN);
        }
        // three diving bells full of air on the way down, each with a lamp to light; a boss at the altar opens when all burn
        List<double[]> bells = new ArrayList<>(); for (int i = 0; i < ng && bells.size() < 2; i++) if (lev[i] + 5 < wl - 1) { double Ro = rs.at(lev[i]), a = 1.1 + 2.3 * i; bells.add(new double[]{rint((Ro + 2.4) * Math.cos(a)), lev[i] + 3, rint((Ro + 2.4) * Math.sin(a))}); }
        for (int k = 0; bells.size() < 3; k++) { double a = (2 * k + 1) * 2 * PI / nh; bells.add(new double[]{rint((Rh - 10) * Math.cos(a)), -Db + 6, rint((Rh - 10) * Math.sin(a))}); }
        for (int i = 0; i < 3; i++) { double[] o = bells.get(i); double u = o[0], y = o[1], v = o[2]; F.box(u - 2, y, v - 2, u + 2, y + 1, v + 2, COPPER); F.box(u - 2, y + 2, v - 2, u + 2, y + 2, v + 2, VERDIGRIS); F.box(u - 2, y - 1, v - 2, u + 2, y - 1, v + 2, VERDIGRIS); F.box(u - 1, y - 2, v - 1, u + 1, y - 1, v + 1, WATER); F.air(u - 1, y, v - 1, u + 1, y + 1, v + 1); for (int e = 3; e < 26 && Mat.kind(I.get(I.cell(F.X(u, v), F.Z(u, v)), S + F.y + (int) y + e)) != 1; e++) F.put(u, y + e, v, IRON); F.bulb("air" + i, u, y + 2, v); }
        F.span("altar", -2, -Db + 5, -2, 2, -Db + 7, 2); F.hook("reward", 0, -Db + 5, 0, 0); F.hook("shaft", 0, -1, 0, Rs + 8); for (int k = 0; k < 4; k++) { double a = k * PI / 2 + .6; F.guard((Rh - 5) * Math.cos(a), -Db + 1, (Rh - 5) * Math.sin(a), "drowned"); }
        // paving, broken ring colonnade
        F.ring(0, -1, -1, 0, Rs + 7, W, 7.5); F.ring(0, 0, 3, 0, Rs + 7, AIR, 7); F.ring(0, 0, 0, 0, Rs + 1.4, W2, 1.4); int N = r.choice(12, 14, 16, 18); double ru = r.uniform(.15, .5); boolean[] ok = new boolean[N];
        for (int k = 0; k < N; k++) { double a = (k + .5) / N * 2 * PI; if (Math.abs(wrap(a - PI / 2)) < .32) { int u = rint((Rs + 1) * Math.cos(a)), v = rint((Rs + 1) * Math.sin(a)); F.box(u - 1, 0, v - 1, u + 1, 0, v + 1, W); continue; } double kp = r.random() > ru ? 1 : r.uniform(.3, .7); ok[k] = kp == 1; F.pillar((Rs + 5) * Math.cos(a), (Rs + 5) * Math.sin(a), 0, 9, 1.1, W, VERDIGRIS, kp); }
        for (int k = 0; k < N; k++) if (ok[k] && ok[(k + 1) % N]) { double am = ((k + .5) / N * 2 * PI + (k + 1.5) / N * 2 * PI) / 2; F.sdf((u, y, v) -> Math.max(Math.max(Math.abs(hypot(u, v) - Rs - 5) - 1.4, Math.abs(y - 9.9) - 1), Math.abs(wrap(Math.atan2(v, u) - am)) - PI / N - .03), W, -Rs - 7, Rs + 7, 8, 12, -Rs - 7, Rs + 7); }
        // ship ribs meeting over the shaft, and the bell
        int nr = r.integers(3, 6); double Ht = r.uniform(38, 48); r.uniform(-2, 2); r.uniform(0, 2); int bk = r.random() < .6 ? r.integers(nr) : -1;
        for (int k = 0; k < nr; k++) { double a = PI / 2 + (k + .5) / nr * 2 * PI, Rt = Rs + 10; double[] ts = linspace(0, k != bk ? 1 : .55, 16); double[][] A = new double[16][], B = new double[16][];
            for (int i = 0; i < 16; i++) { double t = ts[i], g = Math.pow(Math.cos(t * PI / 2), .75) * (1 + .12 * Math.sin(t * PI)); A[i] = new double[]{Rt * Math.cos(a) * g, Ht * Math.pow(Math.sin(t * PI / 2), .9), Rt * Math.sin(a) * g}; B[i] = new double[]{A[i][0] * 1.03, A[i][1] + 1.4, A[i][2] * 1.03}; }
            F.tube(A, linspace(2.5, 1.3, 16), pal.equals("lush") ? W : LOG_DARK); F.tube(B, linspace(1.2, .7, 16), VERDIGRIS); F.cyl(Rt * Math.cos(a), -6, 2, Rt * Math.sin(a), 4, W2); F.cyl(Rt * Math.cos(a), 3, 3, Rt * Math.sin(a), 3.4, VERDIGRIS); }
        F.ball(0, Ht, 0, 3.4, VERDIGRIS, 2.4); F.box(0, Ht + 2, 0, 0, Ht + 8, 0, GOLD); int[][] X4 = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}}; for (int[] g : X4) F.horn(g[0] * 2, Ht + 1, g[1] * 2, g[0], g[1], 4, 5, 1, VERDIGRIS);
        double yb = r.uniform(9, 16); F.box(0, yb + 9, 0, 0, Ht - 1, 0, IRON); F.cyl(0, yb, yb + 5, 0, 4.6, COPPER, 3.8, 1.4, true); F.ball(0, yb + 6, 0, 3.9, COPPER, 3.6); F.ring(0, yb - 1, yb - 1, 0, 5.3, VERDIGRIS, 2); F.ring(0, yb + 3, yb + 3, 0, 4.9, GOLD, 1.2); F.cyl(0, yb + 1, yb + 2, 0, 1.2, SEA_LANTERN); for (int[] g : X4) F.cyl(g[0] * 4, yb + 5, yb + 6, g[1] * 4, 1.2, SEA_LANTERN);
        F.moongate(0, Rs + 12, 0, 4.4, 1, W, VERDIGRIS, 1); int k0 = 70; for (int t = Rs + 14; t < 95; t++) if (F.at(0, t) < -4) { k0 = t; break; } double[][] pts = {F.P(0, Rs + 13), F.P(2 * sd, (Rs + k0) / 2.), F.P(0, k0 - 2)}, mp = {F.P(sd * 3, Rs + 16), {lx * .8 + c * 8, lz * .8 + s * 8}, {lx, lz}};
        I.path(pts, 4, PATH); I.dock(pts[2][0], pts[2][1], rint(c), rint(s), 16, 3); I.raft(F.X(7 * sd, k0 + 13), F.Z(7 * sd, k0 + 13)); I.path(mp, 3, PATH);
        I.tideline((x, z, i) -> hypot(x, z) < Rs + 16, F.y + TL - 1, W); I.age((x, z, i) -> hypot(x, z) < Rs + 16, .07, new Mat[]{MOSS, VINE, MOSS}, F.y - Db * .4, F.y + 12, W, W2); double[] d0 = I.seg(pts).d(), d1 = I.seg(mp).d();
        I.plant(.042, I.field((x, z, i) -> { if (hypot(x, z) <= Rs + 15 || Math.min(d0[i], d1[i]) <= 4 || hypot(x - lx, z - lz) <= 12) return 0; for (double[] o : eyes) if (hypot(x - o[0], z - o[1]) <= o[2] + 4) return 0; return 1; }), 60); I.reefs(k(1), .05); TempleKit.Frame G = I.new Frame(0, 0, 0, 0); G.lamp(pts[1][0] + 3, pts[1][1], -1, 0, 4); G.lamp(mp[1][0] + 3, mp[1][1], -1, 0, 4);
        F.label(0, k0, "Landing pier"); I.label(lx, lz, "Pasture, flat ground"); F.label(0, Rs + 12, "Moon gate and ring"); F.label(0, 0, "Diver's bell over the shaft", Ht); if (!eyes.isEmpty()) I.label(eyes.get(0)[0], eyes.get(0)[1], "SECRET: blue eye tunnel"); F.label(-Rs * .7, -6, "Galleries going down", 0);
        I.look(op, 26 * sd, 12); I.pitch = 30; I.zoom = 1.32;
        F.sign(3, 0, Rs + 5, 0, 1, "well.trial"); double[] lp = F.P(3, k0 - 7); I.sign(lp[0], lp[1], F, "well.landing"); I.protect(-Rh - 4, F.y - Db - 3, -Rh - 4, Rh + 4, F.y + Ht + 12, Rh + 4); I.protect(-Rs - 12, F.y - 8, -Rs - 12, Rs + 12, F.y + 20, Rs + 12);
        I.begin(F.X(0, k0 - 8), F.Z(0, k0 - 8), 8); I.mustSail("open sea to the pier", F.X(7 * sd, k0 + 13), F.Z(7 * sd, k0 + 13), 9); I.reach("pasture", lx, 5, lz, 6, 0); F.reach("first gallery", rs.at(lev[0]) + 3, lev[0], 0, 6, 0); for (int i = 0; i < 3; i++) F.reach("air bell " + (i + 1), bells.get(i)[0], bells.get(i)[1], bells.get(i)[2], 1, 0); F.reach("altar", 0, -Db + 3, 3, 3, 0); if (tc != null) F.reach("sea door passage", tc[0], TY, tc[1], 1.5, 0); else I.reach("a blue eye", 1e5, 0, 0, 0, 0);
        I.finish(); return I;
    }
    private static double r2(Rng r) { return r.uniform(20, 24); }
}
