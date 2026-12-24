package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.TempleKit.*;

/** Heart of the Tide: a domed temple standing in a cliff-ringed bay. A spring runs down an aqueduct and makes the tide in the well under the dome. */
public final class HeartOfTheTide implements Blueprint {
    @Override public Volume build(long seed) {
        Rng r = new Rng(seed * 7 + 1); String pal = new String[]{"cherry", "lush", "desert", "autumn"}[(int) (seed % 4)]; TempleKit I = new TempleKit(216, 112, seed, 20, pal);
        Mat W = pal.equals("desert") ? SANDSTONE : QUARTZ, W2 = CALCITE, W3 = PRISMARINE_BRICK; int q = r.integers(4); double op = q * PI / 2 + PI / 2, ang = op + r.uniform(-.3, .3), co = Math.cos(op), so = Math.sin(op); // the basin opens to op, the frame's front
        int Rt = r.integers(17, 22); double Rb = Rt + r.uniform(15, 20), H = r.uniform(30, 42), span = r.uniform(2.0, 2.5); double[] wx = I.wob(7, 24, 1), wz = I.wob(7, 24, 2);
        double hx = co * 8, hz = so * 8; double[] rad = I.field((x, z, c) -> hypot(x - hx + wx[c], z - hz + wz[c])), th = I.field((x, z, c) -> wrap(Math.atan2(z - hz + wz[c], x - hx + wx[c]) - ang - PI)); // 0 at the back of the bay
        double skew = r.uniform(-.5, .5); double[] back = I.field((x, z, c) -> clip(1 - Math.abs(th[c] - skew * .4) / span, 0, 1));
        int side = r.random() < .5 ? 1 : -1; double ma = ang + PI + side * r.uniform(1.0, 1.35), mx = hx + Math.cos(ma) * (Rb + 20), mz = hz + Math.sin(ma) * (Rb + 20);
        double[] f = I.field((x, z, c) -> { double wid = 6 + 17 * sm(0, .8, back[c]) * (1 + .18 * fbm(x / 30, z / 30, seed + 3)), v = Math.abs(rad[c] - Rb - 15) - wid, t = Math.abs(th[c]); if (t > span) v = Math.max(v, (t - span) * rad[c] - 6);
            return Math.max(smin(v, ell(x + wx[c], z + wz[c], mx, mz, 24, 20, ma), 8), Rb - 7 - rad[c]); });
        double[] d = I.coast(f), outer = I.field((x, z, c) -> sm(Rb + 8, Rb + 20, rad[c]));
        double[] h = I.profile(d, (x, z, c) -> 5 + (H - 5) * sm(.12, .95, back[c]), (x, z, c) -> 5 + 5 * sm(-.3, .4, fbm(x / 16, z / 16, seed + 9)), .8, 5, 2.2); I.steps(h, 8, .6, 4); I.flat(h, mx, mz, 15, 6, 9);
        I.edit(h, (v, x, z, c) -> d[c] <= 0 && rad[c] < Rb + 6 ? Math.max(v, -5.5 - 1.2 * fbm(x / 10, z / 10, seed + 8)) : v); I.flat(h, hx, hz, Rt + 4, -7, 5);
        I.ground(h); I.erode(d, I.field((x, z, c) -> outer[c] * sm(.2, .5, back[c]))); I.talus(d, outer, 40);
        for (int k = 0, n = r.integers(2, 5); k < n; k++) { double a = ang + (k % 2 == 1 ? 1 : -1) * r.uniform(.55, .8), R = Rb + r.uniform(12, 34); I.stack(hx + Math.cos(a) * R, hz + Math.sin(a) * R, r.uniform(3, 5.5), r.uniform(8, 20)); }
        I.clothe(); I.flood();

        // the temple: stepped foot, tide well, pedestal with four bridges
        TempleKit.Frame F = I.new Frame(hx, hz, 0, q); int S = I.sea; int[][] foot = {{9, -20, -3}, {7, -3, -2}, {5, -2, -1}, {3, -1, 1}, {1, 1, 2}}; for (int[] a : foot) F.cyl(0, a[1], a[2], 0, Rt + a[0], W2);
        F.cyl(0, 2, 2, 0, Rt + 1, W); int N = r.choice(8, 12, 16), dr = r.integers(9, 13), Ri = Rt - 3, fl = 2; double ruin = r.uniform(.25, .75);
        F.cyl(0, -9, fl + 1, 0, Ri - 1, AIR); for (int k = 0; k < 5; k++) F.ring(0, -9, -7 + k * 2, 0, Ri - 1, k % 2 == 1 ? W2 : W3, 5.5 - k * 1.1); F.cyl(0, -10, -9, 0, Ri, W3);
        for (int k = 0; k < 16; k++) { double a = k / 16. * 2 * PI; F.put((Ri - 6.5) * Math.cos(a), -8, (Ri - 6.5) * Math.sin(a), SEA_LANTERN); F.put((Ri - 2) * Math.cos(a), -1, (Ri - 2) * Math.sin(a), SEA_LANTERN); }
        I.built(() -> I.solid((c, y, m) -> m == 0 && y < S - 3 && I.disc(c, F.x, F.z, Ri - 1), WATER));
        F.cyl(0, -9, 1, 0, 2.2, W2); F.cyl(0, 2, 3, 0, 3.9, W); F.cyl(0, 4, 4, 0, 2.4, GOLD);
        for (int[] a : new int[][]{{1, 0}, {0, 1}, {-1, 0}, {0, -1}}) { int c = a[0], s = a[1]; F.box(c * 3 + s, 2, s * 3 + c, c * Ri - s, 2, s * Ri - c, W); F.put(c * 2, 5, s * 2, GOLD); F.put(c * 2, 6, s * 2, GOLD); }
        F.ball(0, 7, 0, 1.6, CORAL_RED, 1.9); F.put(0, 9, 0, SEA_LANTERN);
        // drum with arched openings, colonnade, entablature
        double half = PI * Rt / N * .62; F.sdf((u, y, v) -> { double a = Math.atan2(v, u), k = Math.abs(mod(a * N / (2 * PI) + .5, 1) - .5) * 2 * PI / N * Rt, R = hypot(u, v), o = hypot(k, Math.max(y - (dr - 2 - half), 0)) - half; return Math.max(Math.max(R - Rt + 2., Ri - R), -o); }, W, -Rt, Rt, fl + 1, dr + 2, -Rt, Rt);
        for (int k = 0; k < N; k++) { double a = (k + .5) / N * 2 * PI; F.pillar(Rt * Math.cos(a), Rt * Math.sin(a), fl + 1, dr, 1.2, W, VERDIGRIS, 1); }
        F.ring(0, fl + dr + 1, fl + dr + 1, 0, Rt + 1.6, W, 6); F.ring(0, fl + dr + 2, fl + dr + 2, 0, Rt + 2.4, VERDIGRIS, 6); F.ring(0, fl + dr + 3, fl + dr + 3, 0, Rt + .6, W, 5);
        int y0 = fl + dr + 4, ribs = N < 16 ? N : 8; double kd = r.uniform(.72, 1.25), Rd = Rt - 1.5, Hd = Rd * kd;
        double[] B = {-Rt - 3, Rt + 3, y0 - 1, y0 + Hd + 4, -Rt - 3, Rt + 3}; Mat dm = new Mat[]{W3, W2, W3, W}[r.integers(4)]; F.sdf(dome(y0, kd, Rd, Hd, ribs, 1.8, 0, 0), dm, B[0], B[1], B[2], B[3], B[4], B[5]);
        I.built(() -> { for (int c = 0; c < I.n2; c++) if (I.disc(c, F.x, F.z, Rt) && fbm(I.X[c] / 8, I.Z[c] / 8, seed + 91) > .60 - ruin * .62) for (int y = S + y0 + 2; y < I.ny; y++) if (I.is(c, y, dm)) I.set(c, y, AIR); });
        F.sdf(dome(y0, kd, Rd, Hd, ribs, 2, 1, 1), VERDIGRIS, B[0], B[1], B[2], B[3], B[4], B[5]); F.sdf(dome(y0, kd, Rd, Hd, ribs, 2, 1, 2), W, B[0], B[1], B[2], B[3], B[4], B[5]);
        int yt = y0 + (int) Hd; F.ring(0, yt - 1, yt, 0, 4.6, VERDIGRIS, 1.8);
        for (int k = 0; k < 8; k++) { double a = k / 8. * 2 * PI; int u = rint(3.4 * Math.cos(a)), v = rint(3.4 * Math.sin(a)); F.box(u, yt + 1, v, u, yt + 4, v, W); }
        F.cyl(0, yt + 5, yt + 5, 0, 4.6, VERDIGRIS); F.cone(0, yt + 6, yt + 9, 0, 3.6, .8, VERDIGRIS); F.cyl(0, yt + 10, yt + 13, 0, .6, GOLD); F.cyl(0, yt + 1, yt + 3, 0, 1.3, SEA_LANTERN);
        for (int k = 0; k < 4; k++) { double a = k * PI / 2 + PI / 4; F.horn((Rt + 1) * Math.cos(a), fl + dr + 3, (Rt + 1) * Math.sin(a), Math.cos(a), Math.sin(a), 5, 7, 1.2, VERDIGRIS); }
        // sea stairs and front gate, lamps, tide bells on piers
        F.box(-5, -3, Rt, 5, 0, Rt + 15, W2); F.box(-4, 1, Rt, 4, 1, Rt + 7, W); F.moongate(0, Rt + 9, 1, 5.4, 1, W, VERDIGRIS, 1);
        for (int s = -1; s <= 1; s += 2) { F.lamp(s * 5, Rt + 14, s, 0, 5, 1, VERDIGRIS); F.box(s * 4, 1, Rt + 10, s * 5, 1, Rt + 15, W); }
        int nb = r.integers(1, 4) * 2;
        for (int k = 0; k < nb; k++) {
            double t = (k / 2 + 1) / (nb / 2 + 1.), a = PI / 2 + (k % 2 == 1 ? 1 : -1) * (.55 + 1.5 * t * .9), R = Rt + 13, u = R * Math.cos(a), v = R * Math.sin(a); F.cyl(u, -18, 0, v, 4.6, W2); F.cyl(u, 1, 1, v, 4, W); F.tube(1.4, W2, new double[]{u * .72, .3, v * .72}, new double[]{u, .3, v});
            double kp = r.random() > ruin * .5 ? 1 : r.uniform(.3, .7); for (int g = 0; g < 4; g++) { double e = g * PI / 2 + PI / 4 + a; F.cyl(u + 3 * Math.cos(e), 2, (int) (2 + 7 * kp), v + 3 * Math.sin(e), .8, W); }
            if (kp == 1) { F.cyl(u, 10, 10, v, 4.4, W); F.cone(u, 11, 15, v, 4.2, .6, VERDIGRIS); F.cyl(u, 16, 17, v, .6, GOLD); F.cyl(u, 6, 8, v, 1.5, COPPER); F.put(u, 9, v, GOLD); }
        }
        // aqueduct from the back cliff into the temple: this is what makes the tide
        int a0 = Math.max(6, fl + dr + 3); F.box(-2, a0 - 2, -Rb - 16, 2, a0 - 1, -Rt + 1, W, false); F.box(-2, a0, -Rb - 16, -2, a0, -Rt + 1, W, false); F.box(2, a0, -Rb - 16, 2, a0, -Rt + 1, W, false);
        for (int v = Rt + 5, s = r.integers(8, 11); v < (int) (Rb + 16); v += s) { F.box(-2, -9, -v - 1, 2, a0 - 3, -v + 1, W, false); for (int g = -1; g <= 1; g += 2) { F.box(-2, a0 - 3, -v + g * 2, 2, a0 - 3, -v + g * 2, W, false); F.box(-2, a0 - 4, -v + g * 2, 2, a0 - 4, -v + g * 2, W, false); } }
        int hv = (int) (Rb + 8); for (int v = Rt + 6; v < (int) (Rb + 20); v++) if (F.at(0, -v) > a0 + 4) { hv = v; break; } final int HV = hv;
        I.built(() -> { for (int c = 0; c < I.n2; c++) { double u = F.U(I.X[c], I.Z[c]), v = F.V(I.X[c], I.Z[c]); if (Math.abs(u) < 1.6 && v < -Rt + 2 && v > -HV - 2) for (int e = 0; e < 7; e++) I.raw(c, a0 + e, e < 1 ? WATER : AIR); } });
        int top = Math.max(F.at(0, -hv - 5), a0 + 4); I.built(() -> { for (int c = 0; c < I.n2; c++) { double u = F.U(I.X[c], I.Z[c]), v = F.V(I.X[c], I.Z[c]); if (v < -HV - 2 && v > -HV - 18 && Math.abs(u + 1.5 * Math.sin(v / 4)) < 2) { int y = I.at(I.X[c], I.Z[c]); if (y > a0 + 3) I.put(I.X[c], y - 1, I.Z[c], WATER); } } });
        for (int u = -1; u < 2; u++) { for (int y = a0 + 1; y < top; y++) F.put(u, y, -hv - 1, WATER); F.air(u, a0 + 1, -hv, u, top + 2, -hv); }
        F.box(-2, a0 - 2, -Rt - 1, 2, a0 - 1, -Ri + 2, W); F.box(-2, a0, -Rt - 1, 2, a0, -Ri + 2, W); F.box(-1, a0, -Rt - 1, 1, a0, -Ri + 2, WATER); F.air(-1, a0 + 1, -Rt - 1, 1, a0 + 4, -Ri + 3); F.box(-1, -3, -Ri + 3, 1, a0, -Ri + 3, WATER); // the spout under the dome
        for (int s = -1; s <= 1; s += 2) { double a = op + PI + s * r.uniform(.5, .75), R = Rb + 22; I.cascade(hx + Math.cos(a) * R, hz + Math.sin(a) * R, a + PI, 32, r.integers(2, 5), 2); }
        double Rg = Rt + 1.5; F.sdf((u, y, v) -> Math.max(Math.abs(hypot(u, v) - Rg) - 1.6, Math.abs(y + 5.5) - 2), null, -Rt - 5, Rt + 5, -9, -3, -Rt - 5, Rt + 5); // low-tide gallery
        // the gallery and the well are one water: it drains only at low tide
        F.box(-Rg, -7, -1, -Ri + 7, -5, 1, AIR); F.box(Ri - 7, -7, -1, Rg, -5, 1, AIR); I.built(() -> { for (int c = 0; c < I.n2; c++) if (I.disc(c, F.x, F.z, Rg + 2)) for (int y = S - 8; y < S - 3; y++) if (I.get(c, y) == 0) I.set(c, y, WATER); });
        F.chest(0, -7, -Rg, "secret"); F.sign(2, -7, -Rg, 0, 1, "heart.secret"); for (int k = 0; k < 12; k++) F.put(Rg * Math.cos(k * PI / 6 + .2), -4, Rg * Math.sin(k * PI / 6 + .2), SEA_LANTERN); for (int k = 0; k < 3; k++) { double a = -.6 + 1.1 * k; F.guard(Rg * Math.cos(a), -7, Rg * Math.sin(a), "drowned"); }
        // a stair along the wall of the well, from the rim to the floor
        double rs = Ri - 3, da = 2. / rs; for (int i = 0; i < 10; i++) { int k = i; double a = .3 + (i + .5) * da; F.sdf((u, y, v) -> { double g = hypot(u, v); return Math.max(Math.max(g - Ri + 1, rs - 1.4 - g), Math.abs(wrap(Math.atan2(v, u) - a)) - da * .55); }, null, -Rt, Rt, 1 - k, 5 - k, -Rt, Rt); }
        I.built(() -> { for (int c = 0; c < I.n2; c++) if (I.disc(c, F.x, F.z, Ri - 1)) for (int y = S - 9; y < S - 3; y++) if (I.get(c, y) == 0) I.set(c, y, WATER); });
        for (int i = 0; i < 10; i++) { int k = i; double a = .3 + (i + .5) * da; F.sdf((u, y, v) -> { double g = hypot(u, v); return Math.max(Math.max(g - Ri + 1, rs - 1.4 - g), Math.abs(wrap(Math.atan2(v, u) - a)) - da * .55); }, k % 2 == 0 ? W : W2, -Rt, Rt, -9, 1 - k, -Rt, Rt); }
        // three seals: at the foot of the pedestal, on the wall at half height, on a post only high water reaches
        F.bulb("seal", 2, -7, 0); double m0 = (Ri - 2.6) * Math.cos(3.9), m1 = (Ri - 2.6) * Math.sin(3.9), p0 = (Ri - 6.5) * Math.cos(5.5), p1 = (Ri - 6.5) * Math.sin(5.5); F.bulb("seal", rint(m0), -3, rint(m1)); F.box(rint(p0), -8, rint(p1), rint(p0), 1, rint(p1), W3); F.bulb("seal", rint(p0), 2, rint(p1)); F.put(rint(p0), 3, rint(p1), GOLD);
        // petals of verdigris closed over the Heart; they open when all three seals are lit
        F.sdf((u, y, v) -> { double q0 = hypot(u, v), g = Math.sqrt(q0 * q0 + (y - 6.4) * (y - 6.4) * .62), e = Math.abs(mod(Math.atan2(v, u), PI / 2) - PI / 4); return y < 5 ? 1 : Math.max(Math.max(g - 3.5, 2.6 - g), Math.max(e - .5, y - 10)); }, VERDIGRIS, -4, 4, 5, 10, -4, 4);
        F.hook("tide", 0, -8, 0, Ri - 1); F.hook("gallery", 0, -8, 0, Rg + 2); F.span("fall", -1, a0 - 1, -Ri + 3, 1, a0 - 1, -Ri + 3); F.hook("bud", 0, 5, 0, 4.4); F.hook("reward", 0, 5, 0, 0);
        F.sign(3, 1, Rt + 13, 0, 1, "heart.gate"); F.sign(3, 4, 1, 1, 0, "heart.trial"); I.protect(F.x - Rt - 9, -20, F.z - Rt - 9, F.x + Rt + 9, yt + 14, F.z + Rt + 9);
        // a lamp-lit path from the meadow round the bay to the head of the aqueduct
        I.tideline((x, z, c) -> hypot(x - F.x, z - F.z) < Rt + 20, TL + 1, W); I.age((x, z, c) -> hypot(x - F.x, z - F.z) < Rt + 20, .05 + .07 * ruin, new Mat[]{MOSS, VINE, MOSS}, 0, 9, W, W2);
        double[][] pth = new double[9][]; double[] ab = linspace(ma, ang + PI, 9); for (int i = 0; i < 9; i++) { double a = ab[i], R = Rb + 17 + 2 * Math.sin(3 * a); pth[i] = new double[]{hx + Math.cos(a) * R, hz + Math.sin(a) * R}; } I.path(pth, 4, PATH);
        double[] pd = I.seg(pth).d(), keep = I.field((x, z, c) -> hypot(x - F.x, z - F.z) > Rt + 17 && Math.abs(F.U(x, z)) > 5 && hypot(x - mx, z - mz) > 12 ? 1 - sm(-3, 0, 4 - pd[c]) : 0);
        I.plant(.022, keep, 60); I.reefs((x, z, c) -> hypot(x - F.x, z - F.z) > Rt + 9 ? 1 : 0, .07); TempleKit.Frame G = I.new Frame(0, 0, 0, 0); for (int i = 1; i < 6; i += 2) G.lamp(pth[i][0] + 3, pth[i][1], -1, 0, 4);
        I.label(mx, mz, "Meadow landing"); I.label(pth[5][0], pth[5][1], "Lamp path"); F.label(0, -Rb - 10, "Spring and aqueduct"); F.label(0, Rt + 12, "Moon gate, by raft"); F.label(0, 0, "Tidal Heart", y0); F.label(side > 0 ? -Rt - 1 : Rt + 1, -3, "SECRET: low-tide gallery", 1);
        double[] ra = F.P(0, Rt + 24); I.raft(ra[0], ra[1]); I.look(op, 24 * side, Double.NaN);
        I.begin(mx, mz, 10); I.site(mx, mz, 11); I.mustSail("open sea to the moon gate", ra[0], ra[1], 8); F.reach("pedestal", 0, 5, 3, 2, 0); F.reach("low seal", 3, -7, 0, 2, 0); F.reach("middle seal", m0 * .9, -4, m1 * .9, 2, 0); F.reach("high seal", p0, -4, p1, 2.5, 0); F.reach("gallery", 0, -7, -Rg, 2.5, 0); I.reach("aqueduct head", pth[7][0], I.at(pth[7][0], pth[7][1]), pth[7][1], 4, 0);
        I.finish(); return I;
    }
    private static TempleKit.F3 dome(int y0, double kd, double Rd, double Hd, int ribs, double t, double e, int only) {
        return (u, y, v) -> { double q = hypot(u, v); if (q < 3.4 || y < y0) return 1; double w = (y - y0) / kd, R = Math.sqrt(q * q + w * w), s = Math.max(R - Rd - e, Rd - t - R); if (s >= 0) return s;
            if (only == 1) { double k = Math.abs(mod(Math.atan2(v, u) * ribs / (2 * PI), 1) - .5) * 2 * PI / ribs * q; s = Math.max(s, PI / ribs * q - k - 1.1); } if (only == 2) s = Math.max(s, Math.abs((y - y0) / Hd - .42) * Hd - .8); return s; };
    }
}
