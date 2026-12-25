package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.TempleKit.*;

/** The Reef Vault: a giant clam of tidal stone in a drowned lagoon, a strongroom under its pearl. */
public final class ReefVault implements Blueprint {
    private static void coral(TempleKit I, double x, double y, double z, double s, Mat m, Rng r) {
        for (int k = 0, n = r.integers(4, 8); k < n; k++) { double a = r.uniform(0, 6.28); double[][] p = new double[5][]; p[0] = new double[]{x, y - 1, z}; for (int j = 0; j < 4; j++) { a += r.uniform(-.6, .6); double g = s * .22 * (1.3 - .2 * j); p[j + 1] = new double[]{p[j][0] + Math.cos(a) * g, p[j][1] + s * .27, p[j][2] + Math.sin(a) * g}; } I.tube(p, new double[]{s * .13 + .35, s * .11 + .3, s * .08 + .3, .6, .5}, m); I.ball(p[4][0], p[4][1], p[4][2], .7 + s * .06, m); }
    }
    @Override public Volume build(long seed) {
        Rng r = new Rng(seed * 7 + 6); String pal = new String[]{"lush", "mangrove", "desert", "cherry"}[mod((int) seed - 1, 4)]; TempleKit I = new TempleKit(208, 92, seed, 20, pal); int n2 = I.n2, S = I.sea;
        Mat[] cor = switch (pal) { case "lush" -> new Mat[]{CORAL_PINK, CORAL_YELLOW, CORAL_BLUE}; case "mangrove" -> new Mat[]{CORAL_YELLOW, CORAL_RED, CORAL_PINK}; case "desert" -> new Mat[]{CORAL_BLUE, CORAL_PINK, CORAL_BLUE}; default -> new Mat[]{CORAL_RED, CORAL_PINK, CORAL_YELLOW}; };
        boolean mg = pal.equals("mangrove"); Mat W = mg ? SANDSTONE : QUARTZ, W2 = mg ? CALCITE : SANDSTONE, W3 = mg ? BRICK_MOSSY : PRISMARINE_BRICK;
        int q = r.integers(4); TempleKit.Frame O = I.new Frame(0, 0, 0, q); double[] U = I.field((x, z, c) -> O.U(x, z)), V = I.field((x, z, c) -> O.V(x, z)), wx = I.wob(8, 24, 1), wz = I.wob(8, 24, 2); double op = O.a + PI / 2; int sd = r.random() < .5 ? 1 : -1; TempleKit.Frame F = I.new Frame(O.X(0, -6), O.Z(0, -6), 0, q);
        // a drowned lagoon: one real island behind, broken sand cays round the rest
        double R0 = r.uniform(58, 66), st = r.uniform(1.0, 1.14), mainA = -PI / 2 + sd * r.uniform(.25, .8), m0 = R0 * Math.cos(mainA), m1 = R0 * Math.sin(mainA); double[] RR = I.field((x, z, c) -> hypot((U[c] + wx[c]) / st, V[c] + wz[c]));
        double[] f = I.field((x, z, c) -> smin(60, ell(U[c] + wx[c], V[c] + wz[c], m0 * .93, m1 * .93, 38, 24, mainA + PI / 2), 8));
        for (int k = 0, n = r.integers(3, 6); k < n; k++) { double a = mainA + sd * (k % 2 == 0 ? 1 : -1) * (1.25 + .55 * (k / 2) + r.uniform(-.1, .2)), l = r.uniform(12, 21) * (1 - .12 * k), u = R0 * Math.cos(a), v = R0 * Math.sin(a); if (Math.abs(wrap(a - PI / 2)) < .42) continue; double w = r.uniform(5, 9), g = a + PI / 2 + r.uniform(-.2, .2); I.edit(f, (e, x, z, c) -> smin(e, ell(U[c] + wx[c], V[c] + wz[c], u, v, l, w, g), 7)); }
        double[] d = I.coast(f); double Hh = r.uniform(11, 18); double[] h = I.profile(d, (x, z, c) -> 3.5 + Hh * sm(4, -13, ell(U[c] + wx[c], V[c] + wz[c], m0 * 1.1, m1 * 1.1, 26, 15, mainA + PI / 2)), k(12), 1, 4, 1.5); I.steps(h, 5, .5, 4);
        I.edit(h, (v, x, z, c) -> { if (d[c] > 0) return Math.max(v, 2 - S); double rr = RR[c], reef = -2.2 - Math.max(Math.abs(rr - R0) - 7 - 3 * fbm(x / 12, z / 12, seed + 4), 0) + 1.6 * fbm(x / 8, z / 8, seed + 5), lag = -5.5 - 3. * sm(R0 - 8, R0 - 26, rr) + 1.2 * fbm(x / 11, z / 11, seed + 6); boolean open = !(Math.abs(wrap(Math.atan2(V[c] + wz[c], U[c] + wx[c]) - (PI / 2 + sd * .12))) * rr - 9 > 0);
            return Math.max(Math.max(v, rr < R0 ? Math.max(lag, open ? -9 : reef) : open ? -9 - Math.max(rr - R0, 0) : reef), 2 - S); });
        I.flat(h, O.P(m0 * .9, m1 * .9), 14, 4, 6); I.ground(h); I.clothe(3, 1.5, 3); I.flood();

        // the clam: hinge at the back, mouth to the pass
        double R = r.uniform(29, 35); int Nr = r.choice(9, 11, 13); double opn = r.uniform(1.62, 1.85), sp = r.uniform(1.18, 1.36), hv = -R * .34, bl = r.uniform(.30, .40), ruin = r.uniform(.2, .7);
        Valve up = new Valve(true, R, hv, opn, sp, bl, Nr), dn = new Valve(false, R, hv, opn, sp, bl, Nr); double[] B = {-R - 4, R + 4, -14, R + 16, hv - R * .75, R + 10};
        F.sdf((u, y, v) -> Math.max(Math.max(hypot(u, (v - hv - R * .42) * 1.05) - R * .80, y - 1), -y - 16), W2, -R - 3, R + 3, -17, 1, hv - 4, R + 10); F.sdf((u, y, v) -> dn.at(u, y, v)[0], W2, B[0], B[1], B[2], B[3], B[4], B[5]); F.sdf((u, y, v) -> up.at(u, y, v)[0], W, B[0], B[1], B[2], B[3], B[4], B[5]);
        F.sdf((u, y, v) -> { double[] g = up.at(u, y, v); return Math.max(g[0] - .25, Math.abs(mod(g[2] / sp * Nr / 2, 1) - .5) - .115 * (1.25 - .5 * g[1])); }, cor[0], B[0], B[1], B[2], B[3], B[4], B[5]);
        double[][] bands = {{.50, .030}, {.74, .030}, {.95, .05}}; for (int i = 0; i < 3; i++) { double e = bands[i][0], w = bands[i][1]; F.sdf((u, y, v) -> { double[] g = up.at(u, y, v); return Math.max(g[0] - .3, Math.abs(g[1] - e) - w); }, i < 2 ? W3 : VERDIGRIS, B[0], B[1], B[2], B[3], B[4], B[5]); }
        boolean[] shellM = Mat.set(W, W3, cor[0], VERDIGRIS); I.built(() -> { for (int c = 0; c < n2; c++) if (I.disc(c, F.x, F.z, R + 20)) { double x = I.X[c], z = I.Z[c]; if (fbm(x / 7, z / 7, seed + 77) + .3 * fbm((x + z) / 5, (x - z) / 5, seed + 78) > .98 - ruin * .62) for (int y = 0; y < I.ny; y++) if (y > S + 10 + 8 * (1 - ruin) && shellM[I.get(c, y)]) I.set(c, y, AIR); } });
        // floor, columns holding the lip, round strongroom with the pearl
        F.sdf((u, y, v) -> Math.max(hypot(u, v - hv - R * .45) - R * .66, Math.abs(y - 1.5) - .6), W2, -R, R, 1, 2, hv, R + 8); double zc = hv + R * .47, rv = r.uniform(6.5, 8.2); F.cyl(0, -13, -1, zc, rv + 2.2, W3); F.cyl(0, -12, 1, zc, rv, AIR);
        for (int k = 0; k < 3; k++) F.ring(0, -12 + k * 4, -12 + k * 4, zc, rv, W, 1.6); F.ring(0, 1, 3, zc, rv + 1.5, W, 1.6); double vx = F.X(0, zc), vz = F.Z(0, zc);
        I.built(() -> I.solid((c, y, m) -> m == 0 && y < S - 7 && y > S - 13 && I.disc(c, vx, vz, rv), WATER)); F.cyl(0, -12, -7, zc, 2.4, W); F.cyl(0, -6, -6, zc, 3, GOLD); F.ball(0, -3, zc, 2.3, SEA_LANTERN);
        for (int k = 0; k < 6; k++) { double a = k / 6. * 2 * PI, u = rint((rv - 1) * Math.cos(a)), v = zc + (rv - 1) * Math.sin(a); F.box(u, -11, v, u, -10, v, SEA_LANTERN); }
        F.sdf((u, y, v) -> Math.max(Math.abs(hypot(u, v - zc) - rv + 1) - 1.1, Math.abs(mod(Math.atan2(v - zc, u) / (2 * PI) - y / 12. + .5, 1) - .5) * 12 - .6), W2, -rv - 1, rv + 1, -11, 2, zc - rv - 1, zc + rv + 1);
        for (int k = 0, nc = r.integers(2, 4) * 2; k < nc; k++) { double a = ((k + .5) / nc - .5) * 2 * sp * .98, u = R * .56 * Math.sin(a), v = hv + R * .12 + R * .60 * Math.cos(a); F.pillar(u, v, 2, 9, 1.3, W, VERDIGRIS, r.random() > .3 * ruin ? 1 : .5); F.put(u, 3, v + 3, SEA_LANTERN); }
        F.cyl(0, 3, 3, zc, rv + .4, VERDIGRIS); F.ring(0, 3, 3, zc, 3.6, GOLD, 1); F.cyl(0, 4, 4, zc, 2.6, W); F.ball(0, 7, zc, 3, SEA_LANTERN); for (int k = 0; k < 4; k++) { double a = k * PI / 2 + .78; F.tube(.6, GOLD, new double[]{3.4 * Math.cos(a), 3, zc + 3.4 * Math.sin(a)}, new double[]{3.6 * Math.cos(a), 7, zc + 3.6 * Math.sin(a)}); }
        F.cyl(0, -4, 5, hv, 4.4, W2); F.cyl(0, 6, 6, hv, 5, VERDIGRIS); F.ball(0, 7, hv, 3.4, VERDIGRIS, 3); for (int g = -1; g < 2; g += 2) { F.tube(new double[][]{{g * 2, 4, hv}, {g * 11, 4, hv + 3}}, new double[]{3.6, 2.2}, W2); F.horn(g * 10, 4, hv + 3, g, -.3, 6, 9, 1.6, VERDIGRIS); }
        // fishing terraces fan out of the mouth, each a step lower, with rod perches
        int nt = r.integers(4, 7); double vm = hv + R * .98;
        for (int k = 0; k < nt; k++) { double w = R * (.62 - .055 * k) * (1 + .2 * Math.sin(k * 2.1 + seed)), v0 = vm + k * 4 - 5, o = sd * 2.2 * Math.sin(k * 1.3); int y = k < 4 ? 1 - (k + 1) / 2 : -1 - (k - 4) / 2;
            F.sdf((u, e, v) -> Math.max(Math.max(Math.abs(u - o) - w + .016 * (v - v0) * (v - v0), Math.abs(v - v0 - 2) - 2.6), Math.max(e - y - 1, -15 - e)), k % 2 == 1 ? W2 : W3, -R - 4, R + 4, -15, y + 1, v0 - 4, v0 + 8);
            for (int g = -1; g < 2; g += 2) if (r.random() < .75) { double u = o + g * (w - 2); F.box(u, y + 1, v0 + 2, u, y + 2, v0 + 2, W3); F.put(u, y + 3, v0 + 2, SEA_LANTERN); F.tube(.6, PLANKS, new double[]{u + g, y + 1, v0 + 2}, new double[]{u + g * 7, y + 2, v0 + 4}); } }
        for (int u = -4; u < 5; u += 8) F.box(u, -9, vm + nt * 4 - 4, u, 2, vm + nt * 4 - 4, VERDIGRIS);
        // coral takes it back: on the shell, round the plinth, along the reef
        int[] fl = I.floor(), shell = I.cells((x, z, c) -> hypot(x - F.x, z - F.z) < R + 4 && fl[c] - S > 4 && fl[c] - S < 18); for (int i : r.integers(0, shell.length, (int) (4 + 12 * ruin))) { double x = I.X[shell[i]], z = I.Z[shell[i]]; int y = I.at(x, z); double s = r.uniform(2.2, 5.5); coral(I, x, y, z, s, cor[r.integers(3)], r); }
        for (int k = 0, n = r.integers(9, 15); k < n; k++) { double a = r.uniform(0, 6.28), R1 = r.uniform(R * .95, R + 11), u = R1 * Math.cos(a), v = R1 * Math.sin(a); if (v > -R * .35 && Math.abs(u) < R * .9 || v > R * .5) continue; double x = F.X(u, v), z = F.Z(u, v), s = r.uniform(7, 13); int y = I.at(x, z); coral(I, x, y, z, s, cor[r.integers(3)], r); }
        for (int k = 0, n = r.integers(12, 20); k < n; k++) { double a = r.uniform(0, 6.28), R1 = R0 + r.uniform(-7, 7), x = O.X(R1 * Math.cos(a), R1 * Math.sin(a)), z = O.Z(R1 * Math.cos(a), R1 * Math.sin(a)); int y = I.at(x, z); if (y > -6 && y < 0 && Math.abs(wrap(a - PI / 2)) > .35) { double s = r.uniform(5, 11); coral(I, x, y, z, s, cor[r.integers(3)], r); } }
        I.solid((c, y, m) -> m == 0 && y < S && !I.disc(c, vx, vz, rv + 1.5) && hypot(I.X[c] - F.x, I.Z[c] - F.z) > rv + 4, WATER);
        I.age((x, z, c) -> hypot(x - F.x, z - F.z) < R + 10, .05 + .08 * ruin, new Mat[]{cor[0], MOSS, cor[1], MOSS}, -3, 30, W, W2); I.tideline((x, z, c) -> hypot(x - F.x, z - F.z) < R + 3, TL - 1, W, W2);
        double mx = O.X(m0 * .9, m1 * .9), mz = O.Z(m0 * .9, m1 * .9); I.plant(.045, I.field((x, z, c) -> hypot(x - mx, z - mz) > 11 && hypot(x - F.x, z - F.z) > R + 8 ? 1 : 0), 60); I.reefs((x, z, c) -> hypot(x - F.x, z - F.z) > R + 2 ? sm(R0 + 16, R0 + 4, hypot(x, z)) : 0, .14);
        double a = Math.atan2(mz - F.z, mx - F.x), D = hypot(mx - F.x, mz - F.z); List<double[]> hop = new ArrayList<>(); for (double t : arange(R * .8, D - 14, 5.5)) { double x = F.x + Math.cos(a) * t + 2 * Math.sin(t), z = F.z + Math.sin(a) * t + 2 * Math.cos(t); I.built(() -> I.cyl(x, -12, 0, z, 2.2, W2)); hop.add(new double[]{x, z}); }
        I.new Frame(0, 0, 0, 0).lamp(mx, mz, 1, 0, 5); I.raft(O.X(sd * 8, R0 - 14), O.Z(sd * 8, R0 - 14));
        O.label(sd * .12 * -R0, R0, "Pass, sail in"); I.label(mx, mz, "Wooded isle landing"); if (!hop.isEmpty()) I.label(hop.get(hop.size() / 2)[0], hop.get(hop.size() / 2)[1], "Stepping stones"); F.label(0, vm + nt * 2, "Fishing terraces"); F.label(0, zc, "Strongroom under the pearl", 8); F.label(0, hv, "Hinge");
        double sx = F.X(-sd * (rv + 5), zc), sz = F.Z(-sd * (rv + 5), zc); I.built(() -> I.box(sx - 1, -9, sz - 1, sx + 1, -6, sz + 1, AIR)); I.chest(sx, -9, sz, "secret"); F.sign(-sd * (rv + 5) + 1, -9, zc + 1, 0, -1, "reef.secret"); F.label(-sd * (R * .75), zc - 3, "SECRET: brine closet, mine in", 3);
        // the lid: a hatch over the head of the stair that opens at low water, a lock beside it, a latch inside, a bridge from the stair to the pearl
        F.ring(0, 2, 2, zc, rv + 2.7, W2, 1.3); double ha = .66, hx = (rv - 1) * Math.cos(ha), hz = zc + (rv - 1) * Math.sin(ha); F.sdf((u, y, v) -> Math.max(Math.max(hypot(u - hx, v - hz) - 2.9, hypot(u, v - zc) - rv + .1), 2 - y), null, -rv - 2, rv + 2, 3, 6, zc - rv - 2, zc + rv + 2); F.hook("hatch", hx, 3, hz, 2.9); F.hook("well", 0, -12, zc, rv);
        F.bulb("lock", 0, 4, zc + rv + .8); F.bulb("latch", (rv + .5) * Math.cos(-.35), 1, zc + (rv + .5) * Math.sin(-.35)); F.box(-rv + 1, -6, zc - 1, -4, -6, zc + 1, W); F.put(-3, -6, zc, GOLD); F.air(-rv + 1.6, -5, zc - 1, -4, -3, zc + 1); F.chest(-3, -5, zc, "temple:reef_vault");
        for (int k = 0, n = 0; k < 40 && n < 4; k++) { double g = 1.1 + k * 2.4, u = (R + 8 + k % 5) * Math.cos(g), v = (R + 8 + k % 5) * Math.sin(g); if (F.at(u, v) < -5 && Math.abs(u) > 9) { F.guard(u, -4, v, "guardian"); n++; } }
        F.sign(2, 4, zc + rv + .8, 0, 1, "reef.trial"); I.sign(mx + 3, mz, F, "reef.landing"); F.hook("fishing", 0, 0, vm + 4, R + 14); I.protect(F.x - R - 6, -18, F.z - R - 6, F.x + R + 6, 60, F.z + R + 6);
        O.protect(-22, -19, 30, 22, 1, 103); I.begin(mx, mz, 9); I.mustSail("the pass", O.X(sd * 8, R0 - 14), O.Z(sd * 8, R0 - 14), 10); F.reach("lock", 0, 4, zc + rv + 1.5, 2, 0); F.reach("strongroom chest", -4, -5, zc, 1.5, 0); F.reach("latch", (rv - 1) * Math.cos(-.35), 0, zc + (rv - 1) * Math.sin(-.35), 1.6, 0); F.reach("terraces", 0, 2, vm + 2, 4, 0);
        I.look(op, -30 * sd, 5); I.pitch = 29; I.zoom = 1.32;
        I.finish(); return I;
    }
    /** One shell of the clam: distance, position from hinge (0) to lip (1), angle across the fan. */
    private record Valve(boolean top, double R, double hv, double opn, double sp, double bl, int Nr) {
        double[] at(double u, double y, double v) {
            double c = Math.cos(opn), s = Math.sin(opn), w = top ? (v - hv) * c + (y - 1) * s : v - hv, h = top ? -(v - hv) * s + (y - 1) * c : -(y - 2.5), ph = Math.atan2(u, w), rho = hypot(u, w), p = ph / sp, co = Math.cos(p * PI * Nr), Rm = R * (1.02 - .12 * p * p) * (1 + .05 * co), x = clip(rho / Rm, 0, 1);
            double dome = R * (top ? bl * .8 : .16) * Math.pow(Math.max(0, Math.sin(PI * Math.pow(x, .8))), .8) * (1 - .35 * p * p) + (top ? 1.25 * co : .5) * clip(x * 2, 0, 1); return new double[]{Math.max(Math.max(Math.abs(h - dome) - 1.5, rho - Rm), Math.abs(ph) - sp), x, ph};
        }
    }
}
