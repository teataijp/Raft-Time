package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.TempleKit.*;

/** The Broadside Bastion: a star fort with guns on every wall, a keep, and a walled harbour behind a chain. */
public final class BroadsideBastion implements Blueprint {
    private static void cannon(TempleKit.Frame F, double u, double y, double v, double a, double l) { double c = Math.cos(a), s = Math.sin(a); F.tube(.95, BLACKSTONE, new double[]{u - c, y + .5, v - s}, new double[]{u + c * l, y + .7, v + s * l}); F.tube(1.25, COPPER, new double[]{u + c * (l - .6), y + .7, v + s * (l - .6)}, new double[]{u + c * l, y + .7, v + s * l}); }
    /** The plan: a polygon with a pointed bastion on every corner. Negative inside. */
    private record Star(int n, double R, double tip, double a0) {
        double at(double u, double v) { double a = Math.atan2(v, u), g = hypot(u, v), k = 2 * PI / n, b = a - a0 - Math.floor((a - a0) / k + .5) * k, poly = g * Math.cos(mod(a - a0, k) - k / 2) - R * Math.cos(PI / n) * 1.02, x = g * Math.cos(b), t = Math.abs(g * Math.sin(b)), kite = Math.max((x - tip) * Math.sin(.62) + t * Math.cos(.62), Math.max(t - tip * .235 - (tip * .80 - x) * .12, tip * .45 - x)); return Math.min(poly, kite); }
    }
    @Override public Volume build(long seed) {
        Rng r = new Rng(seed * 7 + 7); String pal = new String[]{"temperate", "autumn", "savanna", "cold"}[mod((int) seed - 1, 4)]; TempleKit I = new TempleKit(224, 104, seed, 22, pal); int n2 = I.n2, S = I.sea; boolean cold = pal.equals("cold");
        Mat[] ws = switch (pal) { case "temperate" -> new Mat[]{BRICK, ANDESITE, BRICK_DEEP, WOOL_BLUE}; case "autumn" -> new Mat[]{SANDSTONE, ANDESITE, BRICK, WOOL_RED}; case "savanna" -> new Mat[]{TERRACOTTA, TERRACOTTA_ORANGE, SANDSTONE, WOOL_WHITE}; default -> new Mat[]{BRICK_DEEP, DEEPSLATE, BRICK, WOOL_RED}; }; Mat W = ws[0], W2 = ws[1], W3 = ws[2], ban = ws[3];
        int q = r.integers(4); TempleKit.Frame O = I.new Frame(0, 0, 0, q); double[] U = I.field((x, z, c) -> O.U(x, z)), V = I.field((x, z, c) -> O.V(x, z)); int sd = r.random() < .5 ? 1 : -1; double[] wx = I.wob(8, 25, 1), wz = I.wob(8, 25, 2); int py = r.integers(8, 12), fv = -16;
        int npt = r.choice(4, 5, 5, 6); double R = r.uniform(29, 33), tip = R * r.uniform(1.34, 1.5), a0 = PI / 2 + PI / npt, mu = sd * r.uniform(44, 50), mv = r.uniform(6, 20), b0 = -sd * r.uniform(38, 46), b1 = fv - r.uniform(10, 26); // a curtain wall with the gate faces the harbour
        double[] d = I.coast(I.field((x, z, c) -> { double u = U[c] + wx[c], v = V[c] + wz[c]; return smin(smin(ell(u, v, 0, fv, tip + 13, tip + 8, 0), ell(u, v, mu, mv, 28, 24, 0), 10), ell(u, v, b0, b1, 20, 24, 0), 9); })), wea = I.field((x, z, c) -> sm(6, -30, V[c])), ph = I.field((x, z, c) -> hypot(U[c], V[c] - fv));
        double hr = r.uniform(5, 14); double[] h = I.profile(d, k(py), (x, z, c) -> 4 + 13 * (1 - wea[c]), .8, 5, 1.); I.steps(h, 4, .5, 3); I.edit(h, (v, x, z, c) -> d[c] > 0 ? v + hr * sm(tip - 2, tip + 14, ph[c]) * wea[c] * sm(3, 12, d[c]) * (.6 + .8 * clip(fbm(x / 18, z / 18, seed + 4) + .3, 0, 1)) : v); I.flat(h, O.P(mu, mv), 15, 5, 9);
        int hv0 = (int) (tip * .86 + fv + 7); I.edit(h, (v, x, z, c) -> { if (ph[c] < tip + 3 && d[c] > 0) { double g = sm(tip + 3, tip - 6, ph[c]); v = v * (1 - g) + py * g; } double k = sm(23, 17, Math.abs(U[c])) * sm(hv0 - 5, hv0 + 1, V[c]); return k > .02 ? Math.min(v, v * (1 - k) - 7 * k) : v; });
        I.ground(h); I.erode(d, wea); I.talus(d, wea, 60); List<double[]> st = new ArrayList<>(); for (double a : r.uniform(-50, 50, r.integers(2, 5))) { double[] o = O.P(a, -r.uniform(72, 86)); st.add(new double[]{o[0], o[1], r.uniform(3, 6), r.uniform(8, 24)}); } I.stacks(st); I.clothe(); I.flood();

        // walls: battered, solid, a cordon, a notched parapet, a hollow court
        TempleKit.Frame F = I.new Frame(O.X(0, fv), O.Z(0, fv), py, q); int wh = r.integers(9, 12); double th = 5; Star star = new Star(npt, R, tip, a0); double T = tip;
        TempleKit.F3 wall = (u, y, v) -> star.at(u, v) - clip(wh * .7 - y, -9, wh * .7 + 3) * .22 - .3; F.sdf((u, y, v) -> Math.max(wall.at(u, y, v), y - wh), W, -T - 9, T + 9, -py - 8, wh + 5, -T - 9, T + 9); F.sdf((u, y, v) -> Math.max(wall.at(u, y, v), y + 1.), W2, -T - 9, T + 9, -py - 8, wh + 5, -T - 9, T + 9);
        F.sdf((u, y, v) -> Math.max(Math.abs(y - wh + 2.5) - .6, Math.abs(star.at(u, v) - .4) - 1.), W2, -T - 9, T + 9, -py - 8, wh + 5, -T - 9, T + 9); F.sdf((u, y, v) -> { double g = star.at(u, v); return Math.max(Math.max(g, -g - 1.9), Math.max(wh - y, y - wh - (mod(u + v, 5) < 2.6 ? 2.2 : 1.0))); }, W, -T - 9, T + 9, -py - 8, wh + 5, -T - 9, T + 9);
        F.sdf((u, y, v) -> Math.max(star.at(u, v) + th, -y), null, -T, T, 0, wh + 6, -T, T); F.sdf((u, y, v) -> Math.max(star.at(u, v) + th, Math.abs(y + .5) - .6), cold ? GRAVEL : PATH, -T, T, -1, 0, -T, T); F.sdf((u, y, v) -> Math.max(Math.max(star.at(u, v) + th, Math.abs(y + .5) - .6), Math.abs(hypot(u, v) - R * .62) - 1.2), W2, -T, T, -1, 0, -T, T);
        F.sdf((u, y, v) -> { double g = star.at(u, v); return Math.max(Math.max(g + 1.9, -g - th), Math.abs(y - wh + .5) - .5); }, W2, -T, T, wh - 1, wh, -T, T); // a darker walk behind the parapet keeps the star clear from the sea
        for (int k = 0; k < npt; k++) {
            // bastion: raised gun deck, ramp from the court, turret at the tip, guns on both faces
            double a = a0 + k * 2 * PI / npt, ca = Math.cos(a), sa = Math.sin(a); F.sdf((u, y, v) -> Math.max(Math.max(star.at(u, v) + 1.8, T * .60 - (u * ca + v * sa)), Math.max(y - wh + 2, -y)), W2, -T, T, 0, wh, -T, T);
            F.sdf((u, y, v) -> { double e = u * ca + v * sa; return Math.max(Math.max(Math.abs(-u * sa + v * ca) - 2.2, Math.abs(e - T * .45) - T * .16), Math.max(-y, y - (e - T * .29) / (T * .31) * (wh - 2))); }, W2, -T, T, 0, wh, -T, T);
            double tu = (T - 2.6) * ca, tv = (T - 2.6) * sa; F.cone(tu, wh - 6, wh + 3, tv, 2.6, 3., W); F.cyl(tu, wh + 4, wh + 4, tv, 3.6, W2); F.cone(tu, wh + 5, wh + 8, tv, 3.2, .6, VERDIGRIS); F.box(tu, wh + 9, tv, tu, wh + 10, tv, GOLD);
            for (int s = -1; s < 2; s += 2) for (int j = 0; j < 2; j++) { double x = T * (.93 - .105 * j - .05), t = (T - x) * Math.tan(.62), b = a + s * (PI / 2 - .62), cu = x * ca - s * t * sa, cv = x * sa + s * t * ca, cb = Math.cos(b), sb = Math.sin(b); F.tube(1.25, null, new double[]{cu - 3 * cb, wh + .5, cv - 3 * sb}, new double[]{cu + 2.4 * cb, wh + .5, cv + 2.4 * sb}); cannon(F, cu - 1.4 * cb, wh - 1, cv - 1.4 * sb, b, 4); }
            // curtain between this point and the next: embrasures with guns
            double b = a + PI / npt, rc = R * Math.cos(PI / npt) * 1.02, half = R * Math.sin(PI / npt) - T * .235, cb = Math.cos(b), sb = Math.sin(b); if (Math.abs(wrap(b - PI / 2)) < .1) continue; int ng = Math.max(1, (int) Math.floor(half / 4));
            for (int j = -ng; j <= ng; j++) { double o = j * 6., cu = rc * cb - o * sb, cv = rc * sb + o * cb; if (Math.abs(o) > half - 1) continue; F.tube(1.45, null, new double[]{cu - 6 * cb, 4.5, cv - 6 * sb}, new double[]{cu + 3 * cb, 4.5, cv + 3 * sb}); cannon(F, cu - cb, 4, cv - sb, b, 4); }
        }
        // sea gate in the harbour curtain
        int rc = (int) (R * Math.cos(PI / npt) * 1.02); F.box(-7, -1, rc - 6, 7, wh + 3, rc + 2, W); F.box(-8, wh + 4, rc - 7, 8, wh + 4, rc + 3, W2); F.sdf((u, y, v) -> Math.max(hypot(u, Math.max(y - 4, 0)) - 3.4, -y), null, -4, 4, 0, 9, rc - 8, rc + 4); F.sdf((u, y, v) -> Math.max(Math.abs(hypot(u, Math.max(y - 4, 0)) - 4) - .8, -y), VERDIGRIS, -6, 6, 0, 10, rc + 2, rc + 3.5);
        for (int s = -1; s < 2; s += 2) { F.cyl(s * 8, -3, wh + 5, rc - 1, 3.4, W); F.cyl(s * 8, wh + 6, wh + 6, rc - 1, 4.2, W2); F.cone(s * 8, wh + 7, wh + 12, rc - 1, 3.8, .6, VERDIGRIS); F.box(s * 8, 2, rc + 3, s * 8, wh + 2, rc + 3, ban); F.put(s * 5, 3, rc + 3, LANTERN); } F.crest(0, wh + 5, rc + 3);
        // keep: stacked drums or prisms, beacon, banners
        int ks = r.choice(4, npt, 8, 16), Hk = (int) r.uniform(28, 38); double Rk = r.uniform(9, 11), kv = -R * .12, Rt = 0; int tiers = r.integers(2, 4), y0 = 0; double[] X16 = {-16, 16, kv - 16, kv + 16}; Star2 poly = (u, v) -> hypot(u, v - kv) * Math.cos(mod(Math.atan2(v - kv, u), 2 * PI / ks) - PI / ks);
        for (int t = 0; t < tiers; t++) {
            int hh = (int) (Hk / (double) tiers * (t == 0 ? 1.15 : .92)), y = y0; double g = Rt = Rk * (1 - .22 * t); F.sdf((u, e, v) -> { double w = poly.at(u, v); return Math.max(Math.max(w - g - 1.6 * Math.exp(-(e - y) / 2.5), g - 2 - w), Math.max(y - e, e - y - hh)); }, W, -16, 16, y, y + hh, X16[2], X16[3]);
            F.sdf((u, e, v) -> Math.max(poly.at(u, v) - g + 1.9, Math.abs(e - y - .5) - .5), t > 0 ? PLANKS_DARK : W2, -16, 16, y, y + 1, X16[2], X16[3]); F.sdf((u, e, v) -> { double w = poly.at(u, v); return Math.max(Math.max(w - g - 1.4, g - 1.4 - w), Math.abs(e - y - hh - .5) - .5); }, W2, -16, 16, y + hh, y + hh + 1, X16[2], X16[3]);
            F.sdf((u, e, v) -> { double w = poly.at(u, v); return Math.max(Math.max(Math.max(w - g - 1.4, g + .2 - w), mod(Math.floor(u) + Math.floor(v), 4) - 1.5), Math.abs(e - y - hh - 1.6) - .6); }, W, -16, 16, y + hh + 1, y + hh + 2, X16[2], X16[3]);
            for (int j = 0; j < 8; j++) { double a = j * PI / 4 + PI / 8, e = y + hh * .55; F.tube(.9, null, new double[]{(g - 3) * Math.cos(a), e, kv + (g - 3) * Math.sin(a)}, new double[]{(g + 3) * Math.cos(a), e, kv + (g + 3) * Math.sin(a)}); }
            if (t > 0) F.sdf((u, e, v) -> Math.max(Math.max(Math.abs(u) - 1.6, Math.abs(v - kv - g - .6) - .6), Math.abs(e - y - hh * .55) - hh * .33), ban, -3, 3, y, y + hh, kv + g - 3, kv + g + 3); y0 += hh;
        }
        int y = y0; double g0 = Rt; F.sdf((u, e, v) -> Math.max(poly.at(u, v) - g0 + 1.9, Math.abs(e - y - .5) - .5), W2, -16, 16, y, y + 1, X16[2], X16[3]); F.sdf((u, e, v) -> Math.max(hypot(u, Math.max(e - 4, 0)) - 2.2, -e), null, -3, 3, 1, 7, kv + Rk - 4, kv + Rk + 4);
        for (int j = 0; j < 4; j++) { double a = j * PI / 2 + PI / 4; F.horn(Rt * Math.cos(a), y + 1, kv + Rt * Math.sin(a), Math.cos(a), Math.sin(a), 4, 7, 1.2, VERDIGRIS); F.cyl(2.6 * Math.cos(a), y + 1, y + 5, kv + 2.6 * Math.sin(a), .7, W); }
        F.cyl(0, y + 1, y + 2, kv, 2, COPPER); F.cyl(0, y + 3, y + 4, kv, 1.3, GLOWSTONE); F.cyl(0, y + 6, y + 6, kv, 4, VERDIGRIS); F.cone(0, y + 7, y + 10, kv, 3.2, .5, VERDIGRIS); F.box(0, y + 11, kv, 0, y + 13, kv, GOLD);
        F.box(-2, 1, kv - 2, 2, 1, kv + 2, W2); F.box(-1, 2, kv, 1, 2, kv, GOLD); F.box(0, 3, kv, 0, 6, kv, IRON); F.box(-1, 5, kv, 1, 5, kv, GOLD); // blade in its rack
        // barracks along the inner walls, crates in the court
        for (int k = 0; k < npt; k++) {
            double b = a0 + (k + .5) * 2 * PI / npt; if (Math.abs(wrap(b - PI / 2)) < .1 || r.random() < .25) continue; double rr = R * Math.cos(PI / npt) - th - 3.4, ln = R * Math.sin(PI / npt) * .52, cb = Math.cos(b), sb = Math.sin(b); boolean wr = r.random() < .3;
            Star2 gu = (u, v) -> Math.abs(u * cb + v * sb - rr), gv = (u, v) -> Math.abs(-u * sb + v * cb); F.sdf((u, e, v) -> Math.max(Math.max(gu.at(u, v) - 3.2, gv.at(u, v) - ln), Math.max(-e, e - 4.6)), W2, -R - 4, R + 4, 0, 12, -R - 4, R + 4); F.sdf((u, e, v) -> Math.max(Math.max(gu.at(u, v) - 2.1, gv.at(u, v) - ln + 1.1), Math.max(-e, e - 12)), null, -R - 4, R + 4, 0, 12, -R - 4, R + 4);
            if (!wr) F.sdf((u, e, v) -> { double w = gu.at(u, v) * .9; return Math.max(Math.max(w + e - 8.2, 3.6 - w - e + 3.2), Math.max(gv.at(u, v) - ln - 1, 4.2 - e)); }, PLANKS_RED, -R - 4, R + 4, 0, 12, -R - 4, R + 4); F.tube(1.2, null, new double[]{(rr - 4.6) * cb, 1.5, (rr - 4.6) * sb}, new double[]{(rr - 1) * cb, 1.5, (rr - 1) * sb});
        }
        for (int k = 0, n = r.integers(5, 10); k < n; k++) { double a = r.uniform(0, 6.28), e = r.uniform(Rk + 4, R * .6), u = e * Math.cos(a), v = e * Math.sin(a); if (Math.abs(u) > 4) { int t = r.integers(0, 2); F.box(u, 0, v, u + 1, t, v + 1, new Mat[]{PLANKS, PLANKS_DARK, COPPER}[r.integers(3)]); } }
        // walled harbour: curved moles, chain towers, quay
        int La = r.integers(34, 42), hw = 22; double gap = r.uniform(8, 10); double[][] tw = new double[2][];
        for (int s = -1; s < 2; s += 2) {
            double[][] pt = new double[13][]; pt[0] = new double[]{s * (hw + 1), hv0 - 9}; double[] ts = linspace(.12, 1, 12); for (int i = 0; i < 12; i++) { double t = ts[i]; pt[i + 1] = new double[]{s * (hw + 1 - (hw - gap) * sm(.45, 1., t) + 3 * Math.sin(t * PI)), hv0 - 9 + La * t}; }
            Volume.Line l = I.seg(U, V, pt); double brk = .35 + .3 * r.random(), wide = s == sd ? .05 : 0;
            I.built(() -> { for (int c = 0; c < n2; c++) { double t = l.d()[c], p = l.t()[c]; if (t >= 4.4) continue; boolean gone = Math.abs(p - brk) < wide; int tp = gone ? S - 1 - (int) (3 * vn(I.X[c] / 3, I.Z[c] / 3, seed)) : S + 3; for (int e = 0; e < tp; e++) if (Mat.kind(I.get(c, e)) != 1) I.set(c, e, W2); if (!gone && t > 3.) { I.set(c, tp, W); I.set(c, tp + 1, (int) (p * La) / 2 % 2 == 1 ? W : AIR); } } });
            double u = pt[12][0], v = pt[12][1]; tw[(s + 1) / 2] = pt[12]; O.cone(u, -18, 9, v, 5.4, 4.6, W); O.cyl(u, 10, 10, v, 5.6, W2); O.ring(u, 11, 12, v, 5.4, W, 1.2); O.cyl(u, 11, 15, v, 2.2, W2); O.put(u, 16, v, LANTERN); O.cone(u, 17, 20, v, 3, .6, VERDIGRIS); O.cyl(u, 16, 16, v, 1., LANTERN);
            for (double a : new double[]{PI / 2, PI / 2 - s * PI / 2}) cannon(O, u + 3.8 * Math.cos(a), 5, v + 3.8 * Math.sin(a), a, 4); O.horn(u, 9, v + 4, 0, 1, 6, 6, 1.3, VERDIGRIS);
        }
        double[] cs = linspace(0, r.random() < .5 ? .5 : 1, 14); double[][] ch = new double[14][]; for (int i = 0; i < 14; i++) { double t = cs[i]; ch[i] = new double[]{tw[0][0] + (tw[1][0] - tw[0][0]) * t, 4 - 4.6 * Math.sin(PI * t), tw[0][1] + (tw[1][1] - tw[0][1]) * t}; } O.tube(.6, IRON, ch);
        O.box(-hw, -12, hv0 - 7, hw, 2, hv0 - 2, W2); O.box(-hw, 2, hv0 - 7, hw, 2, hv0 - 3, W); int run = hv0 - 7 - (rc + fv + 2), rows = Math.max(run - 1, py - 2); /* at least a row for every block of height, if need be out onto the quay */ for (int i = 0; i <= Math.max(run, rows); i++) { int yy = rint(py + (2 - py) * clip(i / (double) rows, 0, 1)), v = rc + fv + 2 + i; O.box(-4, -4, v, 4, yy, v, W2); if (i > 1) O.air(-4, yy + 1, v, 4, Math.max(yy + 7, py + 2), v); else O.air(-3, yy + 1, v, 3, yy + 4, v); }
        // the stairs come out on the quay, and the quay is free as far as both jetties; masonry holds the lawn back where it was cut
        for (int v = rc + fv + 4; v < hv0 - 1; v++) for (int u = -13; u <= 13; u++) { boolean quay = v > hv0 - 5, open = quay ? Math.abs(u) < 13 : Math.abs(u) < 5; if (open) { if (v >= hv0 - 7 && (Math.abs(u) > 4 || v > rc + fv + 2 + rows)) O.air(u, 3, v, u, 12, v); } else if (quay || Math.abs(u) == 5 || v == hv0 - 5) for (int e = 0; e < py; e++) if (O.at(u, v) >= e) O.put(u, e, v, W2); }
        for (int s = -1; s < 2; s += 2) { for (int i = 0; i < 12; i++) { O.box(s * 9 - 1, 1, hv0 - 2 + i, s * 9 + 1, 1, hv0 - 2 + i, PLANKS); if (i % 4 == 3) O.box(s * 9 - 1, -9, hv0 - 2 + i, s * 9 - 1, 2, hv0 - 2 + i, LOG_DARK); } O.put(s * 9 - 1, 3, hv0 + 9, LANTERN); }
        // an Echo gunboat on its mooring
        double bu = sd * 3.5, bv = hv0 + 10; // at the inner side of its jetty: farther out the mole bends in
        O.sdf((u, e, v) -> Math.max(Math.max(Math.abs(u - bu) - 3.6 * clip(1 - Math.pow(Math.abs((v - bv) / 9.5), 2.4), 0, 1) * (.75 + .1 * clip(e, 0, 3)), e - 2 - 2 * Math.pow(Math.abs((v - bv) / 9), 3)), -e - 1.5), PLANKS_DARK, bu - 5, bu + 5, -2, 6, bv - 10, bv + 10);
        O.sdf((u, e, v) -> Math.max(Math.abs(u - bu) - 2.2 * clip(1 - Math.pow(Math.abs((v - bv) / 8.4), 2.4), 0, 1), 1. - e), null, bu - 5, bu + 5, 1, 6, bv - 9, bv + 9); O.box(bu, 1, bv, bu, 15, bv, LOG_DARK); O.sdf((u, e, v) -> Math.max(Math.abs(u - bu) - 4.5 + .12 * (e - 4), Math.max(Math.abs(v - bv - 1 - 1.6 * Math.sin((e - 4) / 9 * PI)) - .6, Math.abs(e - 8.5) - 4.5)), ban, bu - 6, bu + 6, 4, 13, bv - 3, bv + 5);
        O.box(sd * 6, 1, bv - 3, sd * 8, 1, bv - 2, PLANKS); O.air(sd * 6, 2, bv - 3, sd * 7, 4, bv - 2); // a gangplank: a way aboard, and what holds her
        // breach, tideline, age
        double ru = r.uniform(.15, .6), cr = r.uniform(0, 6.28), cx = F.X(R * Math.cos(cr), R * Math.sin(cr)), cz = F.Z(R * Math.cos(cr), R * Math.sin(cr)); boolean breach = Math.abs(wrap(cr - PI / 2)) > .7;
        if (breach) { I.built(() -> { for (int c = 0; c < n2; c++) { double e = hypot(I.X[c] - cx, I.Z[c] - cz); if (e < 11 * ru + 4 + 2 * fbm(I.X[c] / 4, I.Z[c] / 4, seed + 9)) for (int w = 0; w < S + py + wh + 13; w++) if (w > S + py + wh * (1 - ru * 1.3) + e * .55) I.set(c, w, AIR); } });
            for (int i = 0; i < 26; i++) { double a = r.uniform(0, 6.28), e = r.uniform(2, 10), x = cx + e * Math.cos(a), z = cz + e * Math.sin(a), g = r.uniform(.8, 1.7); int t = I.at(x, z); I.built(() -> I.ball(x, t, z, g, W)); } }
        I.tideline((x, z, c) -> hypot(x - F.x, z - F.z) < T + 8, py + 2, W, W2); I.age((x, z, c) -> hypot(x - F.x, z - F.z) < T + 8, .05 + .05 * ru, cold ? new Mat[]{W2, MOSS, W2} : new Mat[]{MOSS, BRICK_MOSSY, VINE}, py, py + wh + 2, W, W2);
        double gx = O.X(mu, mv), gz = O.Z(mu, mv); double[][] rp = {{gx, gz}, O.P(sd * 30, hv0 - 8), O.P(sd * 22, hv0 - 5)}; I.path(rp, 4, PATH); double[] rd = I.seg(rp).d();
        I.plant(.035, I.field((x, z, c) -> star.at(F.U(x, z), F.V(x, z)) > 7 && hypot(x - gx, z - gz) > 13 && rd[c] > 4 && !(Math.abs(U[c]) < hw + 6 && V[c] > hv0 - 22) ? 1 : 0), 60); I.reefs((x, z, c) -> Math.abs(U[c]) > 30 ? 1 : 0, .05); I.new Frame(0, 0, 0, 0).lamp(rp[1][0] + 3, rp[1][1], 1, 0, 4); I.raft(O.X(0, hv0 + La + 4), O.Z(0, hv0 + La + 4));
        // powder store under the keep, and a sally port below the weather wall
        F.air(-6, -7, kv - 6, 6, -3, kv + 6); F.box(-7, -8, kv - 7, 7, -8, kv + 7, W2); F.box(3, -7, kv - 4, 5, -6, kv + 4, PLANKS); F.chest(-5, -7, kv, "secret"); F.put(0, -4, kv - 5, LANTERN); F.box(5, -7, kv + 5, 5, 0, kv + 5, VERDIGRIS); F.ladder(4, -7, 0, kv + 5, -1, 0); F.block(4, 1, kv + 5, "minecraft:dark_oak_trapdoor[facing=" + F.dir(-1, 0) + ",half=bottom,open=false]", VINE);
        // a ladder through every floor of the keep up to the beacon
        double rt = Rk * (1 - .22 * (tiers - 1)) - 2; int Lv = (int) rt; F.box(0, 1, kv - Lv - 1, 0, y, kv - Lv - 1, W3); F.air(0, y + 1, kv - Lv, 0, y + 3, kv - Lv); F.ladder(0, 1, y, kv - Lv, 0, 1);
        int kx = 100; for (int t = (int) R; t < 110; t++) if (F.at(0, -t) + py < 2) { kx = t; break; } F.tube(1.7, null, new double[]{0, -5, kv - 5}, new double[]{0, -6, -R}, new double[]{0, 2 - py, -kx - 1}); F.put(2, -7, kv - 6, LANTERN);
        F.label(0, kv, "Keep: Tidebreaker", y); F.label(T * Math.cos(a0), T * Math.sin(a0), "Gun bastion", wh); O.label(0, hv0 + La - 14, "Harbour chain"); I.label(gx, gz, "Quiet cove landing"); O.label(0, hv0 - 5, "Quay and sea gate"); F.label(0, -kx, "SECRET: sally port"); if (breach) I.label(cx, cz, "Breach in the wall");
        I.look(F.a + PI / 2, -27 * sd, 10); I.pitch = 33; I.zoom = 1.32;
        F.sign(-3, -7, kv - 5, 0, 1, "bastion.secret"); F.sign(5, 0, rc + 6, 0, 1, "bastion.trial"); I.sign(gx + 3, gz, F, "bastion.landing"); F.hook("court", 0, 0, 0, R); F.hook("keep", 0, 1, kv, Rk); F.hook("reward", 0, 2, kv + 2, 0); F.guard(0, 1, kv + 4, "captain");
        for (int k = 0; k < 8; k++) { double a = .4 + k * PI / 4, u = R * .52 * Math.cos(a), v = R * .52 * Math.sin(a); F.guard(u, Math.max(0, F.at(u, v)), v, k % 3 == 2 ? "archer" : "soldier"); } double q0 = a0 + 2 * PI / npt; for (int k = 0; k < npt; k += 2) { double a = a0 + k * 2 * PI / npt, u = T * .72 * Math.cos(a), v = T * .72 * Math.sin(a); F.guard(u, F.at(u, v), v, "archer"); }
        I.protect(F.x - T - 6, 1, F.z - T - 6, F.x + T + 6, F.y + y + 16, F.z + T + 6); I.begin(gx, gz, 10); I.site(gx, gz, 11); I.mustSail("open sea to the harbour mouth", O.X(0, hv0 + La + 4), O.Z(0, hv0 + La + 4), 9);
        F.reach("court", 0, 0, R * .45, 4, 0); F.reach("keep", 0, 1, kv + 5, 2.5, 0); F.reach("beacon", 0, y + 1, kv - 3, 2.5, 0); F.reach("gun bastion", T * .7 * Math.cos(q0), wh - 1, T * .7 * Math.sin(q0), 3, 0); F.reach("powder store", -4, -7, kv, 2, 0); F.reach("sally port", 0, -5, kv - 8, 2, 0);
        I.finish(); return I;
    }
    private interface Star2 { double at(double u, double v); }
}
