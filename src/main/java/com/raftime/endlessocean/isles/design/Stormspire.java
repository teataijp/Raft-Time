package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.TempleKit.*;

/** Stormspire: a broken tower on a crag of basalt columns, girdled by copper hoops that call the lightning. */
public final class Stormspire implements Blueprint {
    @Override public Volume build(long seed) {
        Rng r = new Rng(seed * 7 + 2); String pal = new String[]{"storm", "cold", "taiga", "ash"}[mod((int) seed - 1, 4)]; TempleKit I = new TempleKit(180, 170, seed, 26, pal); Pal p = I.p;
        Mat[] ws = switch (pal) { case "storm" -> new Mat[]{BRICK, ANDESITE, BRICK_DEEP}; case "cold" -> new Mat[]{QUARTZ, CALCITE, BRICK}; case "taiga" -> new Mat[]{SANDSTONE, CALCITE, BRICK}; default -> new Mat[]{BRICK_DEEP, DEEPSLATE, BRICK_BLACK}; }; Mat W = ws[0], W2 = ws[1], W3 = ws[2];
        int q = r.integers(4); double lee = q * PI / 2 + PI / 2, c = Math.cos(lee), s = Math.sin(lee); double[] wx = I.wob(6, 20, 1), wz = I.wob(6, 20, 2), V = I.field((x, z, i) -> x * c + z * s); // the frame's front looks to the lee landing
        double R = r.uniform(33, 40), el = r.uniform(.85, 1.2), H = r.uniform(34, 45), e0 = r.uniform(-14, 14), e1 = r.uniform(-14, 14);
        double[] d = I.coast(I.field((x, z, i) -> smin(ell(x + wx[i], z + wz[i], -c * 10, -s * 10, R, R * el, lee), ell(x + wx[i], z + wz[i], c * 30 + s * e0, s * 30 - c * e1, 32, 26, lee), 12)));
        // columnar basalt: a jittered cell pattern, each column one flat-topped height
        double cs = r.uniform(4.2, 5.6); int n2 = I.n2; double[] vv = new double[n2], dd = new double[n2], bh = new double[n2];
        for (int i = 0; i < n2; i++) { double x = I.X[i], z = I.Z[i], best = 1e9, bx = 0, bz = 0; long gx = (long) Math.floor(x / cs), gz = (long) Math.floor(z / cs);
            for (int a = -1; a < 2; a++) for (int b = -1; b < 2; b++) { long A = gx + a, C = gz + b; double px = (A + .5 + .42 * (hash(A, C, seed) - .5) * 2) * cs, pz = (C + .5 + .42 * (hash(A, C, seed + 9) - .5) * 2) * cs, e = hypot(x - px, z - pz); if (e < best) { best = e; bx = px; bz = pz; bh[i] = hash(A, C, seed + 5); } }
            dd[i] = d[I.cell(bx, bz)]; vv[i] = bx * c + bz * s; }
        double[] h = I.profile(d, k(7), k(16), .8, 5, 1.5), low = I.profile(d, k(5), k(8), .9, 3, 1.5);
        I.edit(h, (v, x, z, i) -> { double e = dd[i]; if (d[i] > 0 || e > 1) v = Math.max(v, e > 0 ? (H * sm(26, -22, vv[i]) * Math.pow(sm(-1, 9 + 5 * sm(-20, 25, vv[i]), e - 1), .8) + 3 * bh[i] + 1.2) * (.93 + .14 * bh[i]) : -9); else v = low[i]; return e <= 1 && d[i] <= 0 && d[i] > -12 ? Math.max(v, -9 + 8 * bh[i] + d[i] * .7) : v; });
        double tx = -c * r.uniform(12, 18), tz = -s * r.uniform(12, 18), T = H * .93, mx = c * 34, mz = s * 34; I.flat(h, tx, tz, 15, T, 6); I.flat(h, mx, mz, 18, 5, 8);
        // switchback stair cut in the lee face
        TempleKit.Frame F = I.new Frame(tx, tz, rint(T), q); double fz = F.V(mx, mz); int turns = r.integers(4, 6), sd = r.random() < .5 ? 1 : -1; double[][] sw = new double[turns + 1][];
        for (int k = 0; k <= turns; k++) { double t = k / (double) turns, v = fz * (1 - t) + 12 * t; sw[k] = F.P(k == 0 || k == turns ? 0 : sd * (18 - 6 * t) * (k % 2 == 1 ? 1 : -1), k > 0 ? v : fz); }
        Volume.Line sl = I.seg(sw); double[] ds = sl.d(), ps = sl.t(); I.edit(h, (v, x, z, i) -> { if (d[i] <= 2) return v; double k = 1 - sm(1.8, 3.6, ds[i]); return v * (1 - k) + (5 + (T - 5) * ps[i]) * k; });
        I.ground(h); I.talus(d, I.field((x, z, i) -> sm(10, -10, V[i])), 70, 1, 3); List<double[]> st = new ArrayList<>(); for (double b : r.uniform(-32, 32, r.integers(2, 5))) st.add(new double[]{tx - c * r.uniform(38, 50) + s * b, tz - s * r.uniform(38, 50) - c * b, r.uniform(3, 5), r.uniform(12, 34)}); I.stacks(st);
        I.strata(p.rock(), 7, 2); I.skin(p.top(), Opt.o().on(p.rock()).beach(p.beach()).slope(1.6).depth(2)); I.flood(); int[] stair = I.cells((x, z, i) -> ds[i] < 1.6 && d[i] > 2); I.built(() -> { for (int i : stair) I.put(I.X[i], I.at(I.X[i], I.Z[i]) - 1, I.Z[i], W2); });

        // the tower: tapering, sides count varies, broken crown
        int sides = r.choice(6, 8, 12); double Rb = r.uniform(9.5, 11.5); int Ht = (int) r.uniform(57, 72); double tp = r.uniform(.52, .64); F.cyl(0, -14, -1, 0, 16, W2, 16, 0, false); F.cyl(0, 0, 0, 0, 15, W); F.cyl(0, 1, 1, 0, 13.6, W2);
        double lx = r.uniform(-.045, .045), lz = r.uniform(-.045, .045), brk = r.uniform(0, 6.28), dmg = r.uniform(.28, .62), K = PI / sides; Rad rr = y -> Rb * (1 - (1 - tp) * Math.pow(clip(y / Ht, 0, 1), .8)) + 1.8 * Math.exp(-y / 5);
        Top top = (u, v) -> { double a = Math.atan2(v, u); return Ht * (1 - dmg * sm(-.35, .9, Math.cos(a - brk))) + 4 * Math.sin(a * 5 + seed) + 2 * Math.sin(a * 11); };
        TempleKit.F3 shell = (u, y, v) -> { u -= lx * y; v -= lz * y; double g = hypot(u, v) * Math.cos(mod(Math.atan2(v, u), 2 * K) - K), e = rr.at(y), w = Math.max(g - e, e - 2.2 - g); return w >= 0 ? w : Math.max(w, Math.max(y - top.at(u, v), -y)); };
        F.sdf(shell, W, -18, 18, 0, Ht + 7, -18, 18); F.sdf((u, y, v) -> { double b = Math.abs(mod(y, 13) - 1) - 1.0; return b >= 0 ? b : Math.max(shell.at(u, y, v), b); }, W3, -18, 18, 0, Ht + 7, -18, 18);
        F.sdf((u, y, v) -> { u -= lx * y; v -= lz * y; double e = mod(Math.atan2(v, u), 2 * K), g = hypot(u, v); e = Math.min(e, 2 * K - e) * g; double w = Math.max(e - 1.1, Math.abs(g - rr.at(y) / Math.cos(K) - .3) - 1.2); return w >= 0 ? w : Math.max(w, Math.max(y - top.at(u, v) - 2, -y)); }, W2, -18, 18, 0, Ht + 7, -18, 18);
        F.sdf((u, y, v) -> { u -= lx * y; v -= lz * y; double e = Math.abs(mod(Math.atan2(v, u), 2 * K) - K) * hypot(u, v); return Math.max(Math.max(e - 1.0, Math.abs(mod(y, 13) - 7) - 3), 8 - y); }, null, -18, 18, 0, Ht + 7, -18, 18);
        for (int y = 13; y < (int) (Ht * (1 - dmg)) - 2; y += 13) { double a = lx * y, b = lz * y; F.cyl(a, y - 1, y - 1, b, rr.at(y) - 1.5, y % 26 != 0 ? PLANKS_DARK : W2); F.sdf((u, g, v) -> hypot(u - a - 3, v - b) - 2.2, null, -12, 12, y - 1, y - 1, -12, 12); F.put(a, y, b, LANTERN); }
        for (double t : arange(0, (int) (Ht * .85), .12)) { double a = t * .36, e = rr.at(t) - 3.3; for (double g : new double[]{0, 1., 1.8}) F.put(lx * t + (e - g) * Math.cos(a), (int) t, lz * t + (e - g) * Math.sin(a), W2, false); }
        // copper hoops on arms, tilted; rods on every hoop
        int nh = r.integers(3, 5); double[] hoops = new double[nh];
        for (int k = 0; k < nh; k++) {
            double y = Ht * (.30 + .62 * k / (nh - 1)), Rh = rr.at(y) + r.uniform(4.5, 6.5) + (nh - k) * 1.0, a0 = r.uniform(0, 6.28), tl = r.uniform(.05, .28), gap = Math.max(0, r.uniform(-.2, 1.4) * (k % 2 == 1 ? 1 : .3)), ga = r.uniform(0, 6.28), x = lx * y, z = lz * y; hoops[k] = y;
            double[] aa = linspace(ga + gap / 2, ga + 2 * PI - gap / 2, 40); double[][] pt = new double[40][]; for (int i = 0; i < 40; i++) pt[i] = new double[]{x + Rh * Math.cos(aa[i]), y + tl * Rh * Math.cos(aa[i] - a0), z + Rh * Math.sin(aa[i])}; F.tube(.95, k % 2 == 0 ? COPPER : VERDIGRIS, pt);
            for (int j = 0; j < 4; j++) { double a = ga + PI + (j - 1.5) * 1.45, ri = rr.at(y) - 1.5; double[] e = {x + Rh * Math.cos(a), y + tl * Rh * Math.cos(a - a0), z + Rh * Math.sin(a)}; F.tube(.7, VERDIGRIS, new double[]{x + ri * Math.cos(a), Math.min(y, e[1]) - 2, z + ri * Math.sin(a)}, e); F.box(e[0], e[1], e[2], e[0], e[1] + 5, e[2], COPPER); F.put(e[0], e[1] + 6, e[2], GOLD); }
        }
        // mast on the highest rim, storm altar on the highest whole floor
        double am = brk + PI; int yt = Ht - 3; double mu = lx * yt + (rr.at(yt) - 1) * Math.cos(am), mv = lz * yt + (rr.at(yt) - 1) * Math.sin(am); F.tube(new double[][]{{mu, yt - 8, mv}, {mu, yt + 15, mv}}, new double[]{1.4, .6}, COPPER); F.box(mu, yt + 15, mv, mu, yt + 20, mv, GOLD);
        for (int j = 0; j < 3; j++) { int y = yt + 5 + 3 * j; F.tube(.5, VERDIGRIS, new double[]{mu - 3 + j, y, mv}, new double[]{mu + 3 - j, y, mv}); F.tube(.5, VERDIGRIS, new double[]{mu, y, mv - 3 + j}, new double[]{mu, y, mv + 3 - j}); }
        int yf = Math.floorDiv((int) (Ht * (1 - dmg)) - 3, 13) * 13; double ax = lx * yf, az = lz * yf; F.cyl(ax, yf, yf, az, 2.4, W3); F.put(ax, yf + 1, az, GOLD); F.box(ax, yf + 2, az, ax, yf + 6, az, PRISMARINE); F.box(ax - 1, yf + 5, az, ax + 1, yf + 5, az, GOLD);
        // door, forecourt rods, fallen crown lying down the lee slope
        double r0 = rr.at(0); F.box(-2, 2, r0 - 4, 2, 6, r0 + 4, AIR); F.moongate(0, r0 + 2, 2, 3.4, 1, W, COPPER, 1);
        for (int k = 0, nr = r.integers(4, 8); k < nr; k++) { double a = (k + .5) / nr * 2 * PI + PI / 2, u = 13.6 * Math.cos(a), v = 13.6 * Math.sin(a), kp = r.random() < .4 ? r.uniform(.4, 1) : 1; F.pillar(u, v, 0, 7, 1.2, W, COPPER, kp); if (kp == 1) { F.box(u, 7, v, u, 13, v, COPPER); F.put(u, 14, v, GOLD); } }
        double cu = -sd * r.uniform(9, 13), cv = fz - r.uniform(-4, 3), fr = rr.at(Ht) + .6, l = r.uniform(6, 8), t0 = r.uniform(-.5, .5); int gy = F.at(cu, cv); double[] e = {Math.cos(t0), r.uniform(-.12, .12), Math.sin(t0)}, o = {cu, gy + fr * .42, cv};
        F.tube(fr, W, new double[]{o[0] - e[0] * l, o[1] - e[1] * l, o[2] - e[2] * l}, new double[]{o[0] + e[0] * l, o[1] + e[1] * l, o[2] + e[2] * l}); double l2 = l + fr; F.tube(fr - 1.9, null, new double[]{o[0] - e[0] * l2, o[1] - e[1] * l2, o[2] - e[2] * l2}, new double[]{o[0] + e[0] * l2, o[1] + e[1] * l2, o[2] + e[2] * l2});
        for (double w : new double[]{-.75, 0, .75}) F.sdf((u, y, v) -> { double a = u - o[0], b = y - o[1], g = v - o[2], t = a * e[0] + b * e[1] + g * e[2]; return Math.max(Math.abs(t - w * l) - .8, Math.abs(Math.sqrt(Math.max(a * a + b * b + g * g - t * t, 0)) - fr - .2) - .9); }, w != 0 ? W3 : COPPER, cu - 18, cu + 18, gy - 2, gy + 20, cv - 18, cv + 18);
        F.sdf((u, y, v) -> Math.max(hypot(u - cu, v - cv) - 14, y - gy + .1), p.top(), cu - 14, cu + 14, gy - 1, gy, cv - 14, cv + 14, false);
        // wild rods across the crag
        int[] fl = I.floor(), kk = I.cells((x, z, i) -> fl[i] - I.sea > 12 && hypot(x - tx, z - tz) > 20 && d[i] > 5 && ds[i] > 5); if (kk.length > 0) for (int i : r.integers(0, kk.length, r.integers(4, 8))) { double x = I.X[kk[i]], z = I.Z[kk[i]]; int y = I.at(x, z), g = r.integers(6, 12); I.box(x, y - 1, z, x, y + g, z, COPPER); I.box(x - 1, y + g - 2, z, x + 1, y + g - 2, z, VERDIGRIS); I.put(x, y + g + 1, z, GOLD); }
        I.tideline((x, z, i) -> hypot(x - tx, z - tz) < 17, F.y + TL, W); I.age((x, z, i) -> hypot(x - tx, z - tz) < 17, .05, pal.equals("cold") ? new Mat[]{SNOW, MOSS} : new Mat[]{MOSS, BRICK_MOSSY}, F.y, F.y + 20, W, W2);
        I.plant(.02, I.field((x, z, i) -> ds[i] > 4 && hypot(x - tx, z - tz) > 19 && hypot(x - mx, z - mz) > 12 ? 1 : 0), 48); I.reefs(k(1), .03); TempleKit.Frame G = I.new Frame(0, 0, 0, 0); for (int i = 1; i < turns; i++) G.lamp(sw[i][0], sw[i][1], 1, 0, 4, COPPER);
        TempleKit.Frame D = I.new Frame(F.X(0, fz + 12), F.Z(0, fz + 12), 0, q); I.dock(D.x, D.z, rint(c), rint(s), 16, 3); I.raft(D.x + c * 20 + s * 7, D.z + s * 20 - c * 7);
        // hermit cave on the weather face
        double cy = F.y * .45; I.built(() -> I.tube(new double[][]{{tx - c * 34, cy, tz - s * 34}, {tx - c * 20, cy, tz - s * 20}, {tx - c * 6, cy + 2, tz - s * 6}}, new double[]{4, 3.2, 2.2}, null)); I.chest(tx - c * 8, (int) cy, tz - s * 8, "secret"); I.built(() -> I.put(tx - c * 12, cy + 1, tz - s * 12, LANTERN));
        F.label(0, fz, "Lee landing and heath"); I.label(sw[2][0], sw[2][1], "Column stair"); F.label(cu, cv, "Fallen crown, shelter"); F.label(0, 0, "Storm altar", yf); F.label(mu, mv, "Mast", yt + 20); I.label(tx - c * 24, tz - s * 24, "SECRET: hermit cave, sea side");
        I.look(lee, -34 * sd, (F.y + Ht) * .46); I.light = "storm"; I.pitch = 24; I.zoom = 1;
        I.drop(); return I;
    }
    interface Rad { double at(double y); }
    interface Top { double at(double u, double v); }
}
