package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Hanging Isles: a bent line of tall stacks joined by true arches and rope bridges, a great tree on the widest, a wave-cut chamber beneath it. Port of large.py hanging_isles. */
public final class HangingIsles implements Blueprint {
    private record P(String n, String rock, Mat g, Mat g2, String[] t, String big, Mat roof, double temp, double humid) {}
    private static final P[] PAL = {
        new P("blossom", "grey", GRASS_CHERRY, MOSS, new String[]{"cherry"}, "cherry", PLANKS_RED, 0, -.3), new P("verdant", "umber", GRASS_LUSH, MOSS, new String[]{"jungle", "oak"}, "oak", PLANKS_DARK, .36, .3),
        new P("frost", "slate", GRASS_COLD, SNOW, new String[]{"pine"}, "pale", PLANKS_DARK, -.72, .1), new P("savanna", "red", GRASS_DRY, GRASS, new String[]{"acacia"}, "acacia", COPPER, .36, -.5)};
    private record Stack(double x, double z, double R, double h) {}

    private static void stack(LargeKit I, double x, double z, double R, double h, int j) {
        Rng r = I.r; double[] ph = r.uniform(0, 6.28, 3); double wa = r.uniform(.62, .74), lx = r.uniform(-.07, .07), lz = r.uniform(-.07, .07); long sd = I.seed;
        I.sdf((a, y, c) -> {
            double q = I.bed[I.cell(a, c)], A = a - x - lx * y, C = c - z - lz * y, t = Math.atan2(C, A), rr = hypot(A, C), u = clip(y / h, 0, 1), e = (y - 1) / 2.2; int b = Math.floorMod((int) Math.floor(y + I.sea + q), 256);
            double prof = wa + (1 - wa) * Math.pow(u, 1.7) - .10 * Math.exp(-e * e) + .5 * sm(2, -16, y), rad = R * prof * (1 + .13 * Math.sin(2 * t + ph[0]) + .08 * Math.sin(3 * t + ph[1] + y / 19)) - I.soft[b] * 1.9 + 1.7 * fbm(a / 6 + y / 30, c / 6 - y / 30, sd + 70 + j, 3);
            return Math.max(rr - rad, -(h + 1.8 * fbm(a / 9, c / 9, sd + 71, 3) - 1.6 * sm(.72, 1.02, rr / R) - y)); }, STONE, x - R * 1.6 - 8, x + R * 1.6 + 8, -23, h + 4, z - R * 1.6 - 8, z + R * 1.6 + 8);
    }
    /** Steps toward the middle of a stack until standing on its top. */
    private static double[] inward(LargeKit I, double x, double z, Stack s) { double a = x, b = z; for (double t : linspace(0, .8, 20)) { a = x + (s.x - x) * t; b = z + (s.z - z) * t; if (I.at(a, b) > s.h - 3.5) break; } return new double[]{a, b}; }

    @Override public Volume build(long seed) {
        final int n = 370; LargeKit I = new LargeKit(n, 24 + 92, seed, 24); Rng r = I.r; LargeKit.Frame Fr = I.new Frame(); P p = PAL[mod((int) seed, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; if (p.big.equals("cherry")) { I.relief = .7; I.variant = 1; }
        int k = r.integers(6, 8); double c1 = r.uniform(26, 46) * r.choice(-1, 1), c2 = r.uniform(8, 20) * r.choice(-1, 1); int mid = r.integers(2, k - 2); double[] rt = r.uniform(9.5, 13, k); rt[mid] = r.uniform(25, 28); rt[0] = r.uniform(12, 14); rt[mid + 2 < k ? (mid + 2) % k : 1] = r.uniform(16, 18);
        double[] cu = new double[k]; for (int i = 1; i < k; i++) cu[i] = cu[i - 1] + rt[i - 1] + rt[i] + r.uniform(22, 29); double end = cu[k - 1], half = Math.min(end / 2, n / 2. - 44); double[] cv = new double[k]; for (int i = 0; i < k; i++) { cu[i] = (cu[i] / end * 2 - 1) * half; double e = cu[i] / 140; cv[i] = c1 * (1 - e * e) * 1.3 - c1 * .6 + c2 * Math.sin(cu[i] / 140 * Math.PI * 1.2); }
        double top = r.uniform(52, 60); Stack[] S = new Stack[k]; double[] hh = new double[k]; for (int i = 0; i < k; i++) hh[i] = i <= mid ? 19 + (top - 19) * Math.pow(sm(0, mid, i), .8) : top - (i - mid) * r.uniform(5, 8); for (int i = 0; i < k; i++) hh[i] += r.uniform(-2, 2);
        for (int i = 0; i < k; i++) { double[] w = Fr.w(cu[i], cv[i]); S[i] = new Stack(w[0], w[1], rt[i], hh[i]); }
        double[] d0 = I.field((x, z, c) -> { double d = 1e9; for (Stack s : S) d = Math.min(d, hypot(x - s.x, z - s.z) - s.R * 1.02); return d; });
        // a low foot isle beside the first stack, on the lee side
        double[] a0 = Fr.w(cu[0] - 5, cv[0] - Math.signum(cv[0] - sum(cv) / k) * 25); double fr = r.uniform(26, 30);
        double[] h = I.field((x, z, c) -> { double q = hypot(x - a0[0] + 7 * fbm(x / 20, z / 20, seed + 3, 3), z - a0[1] + 7 * fbm(x / 20, z / 20, seed + 4, 3)) / fr; return q < 1 ? .8 + 7 * Math.pow(clip(1 - q, 0, 1), .8) + (S[0].h - 4) * sm(16, -4, hypot(x - S[0].x, z - S[0].z) - S[0].R + 2) : -99; });
        double[] e0 = I.edt((x, z, c) -> h[c] <= 0), sb = I.seabed(I.field((x, z, c) -> -Math.min(Math.max(d0[c], .5), e0[c])), 21, 8); I.edit(h, (v, x, z, c) -> v > 0 ? v : sb[c]); I.build(h, p.rock, new LargeKit.Rock().amp(2.4).dip(.04));
        for (int j = 0; j < k; j++) stack(I, S[j].x, S[j].z, S[j].R, S[j].h, j);
        boolean[] arch = new boolean[k - 1]; Arrays.fill(arch, true); int[] br = r.permutation(k - 1); for (int i = 0; i < Math.max(2, (k - 1) / 2); i++) arch[br[i]] = false; List<Integer> stub = new ArrayList<>(); for (int i = 0; i < k - 1; i++) if (arch[i]) stub.add(i);
        int broken0 = stub.size() > 2 ? stub.get(r.integers(stub.size())) : -1; arch[mid - 1] = true; final int broken = broken0 == mid - 1 ? -1 : broken0; double[][] ends = new double[k - 1][];
        for (int i = 0; i < k - 1; i++) {
            Stack a = S[i], b = S[i + 1]; double L = hypot(b.x - a.x, b.z - a.z), ux = (b.x - a.x) / L, uz = (b.z - a.z) / L, ta = a.R * .80, tb = L - b.R * .80; ends[i] = new double[]{a.x + ux * (a.R - 2.5), a.z + uz * (a.R - 2.5), b.x - ux * (b.R - 2.5), b.z - uz * (b.R - 2.5)}; if (!arch[i]) continue;
            double tm = (ta + tb) / 2, hf = (tb - ta) / 2 - 1, th = r.uniform(8, 11), wd = r.uniform(3.8, 5.2), bow = r.uniform(0, 2.5), hole = i == broken ? r.uniform(4.5, 6.5) : 0; int id = i;
            I.sdf((x, y, z) -> {
                double u = (x - a.x) * ux + (z - a.z) * uz, w = -(x - a.x) * uz + (z - a.z) * ux + 3 * fbm(u / 22, id, seed + 81, 2); if (u < ta - 2 || u > tb + 2) return 9; double t = clip((u - ta) / (tb - ta), 0, 1), yt = a.h + (b.h - a.h) * sm(-.1, 1.1, t) - 1 - bow * 4 * t * (1 - t) + .8 * fbm(x / 7, z / 7, seed + 82, 2);
                if (hole > 0 && Math.abs(u - tm) < hole + .25 * (yt - y)) return 9; double cr = (a.h + b.h) / 2 - bow - th, g = (u - tm) / hf, v = clip(1 - g * g, 0, 1), yu = -3 + (cr + 3) * Math.pow(v, .45) + 1.6 * fbm(x / 5, z / 5 + y / 9, seed + 83, 2), q = 2 * t - 1, W = wd + 3.5 * q * q + 1.4 * fbm(x / 5 + y / 7, z / 5, seed + 84, 2);
                return Math.max(Math.max(y - yt, yu - y), Math.abs(w) - W); }, STONE, Math.min(a.x, b.x) - 14, Math.max(a.x, b.x) + 14, -3, Math.max(a.h, b.h) + 4, Math.min(a.z, b.z) - 14, Math.max(a.z, b.z) + 14);
        }
        // loose needles beside the line
        int nd = r.integers(3, 6); for (int j = 0; j < nd; j++) { int i = r.integers(0, k); double t = r.uniform(0, 6.28), R = S[i].R * 1.3 + r.uniform(12, 24), x = S[i].x + Math.cos(t) * R, z = S[i].z + Math.sin(t) * R, q = 1e9; for (Stack s : S) q = Math.min(q, hypot(x - s.x, z - s.z) - s.R); if (q > 9 && Math.max(Math.abs(x), Math.abs(z)) < n / 2. - 22) { double R1 = r.uniform(4, 6.5); stack(I, x, z, R1, r.uniform(10, 30), 40 + j); } }
        // secret: a wave-cut chamber inside the widest stack, open to the water on one side, with a chimney up
        Stack M = S[mid]; double[] f0 = Fr.w(0, 1); double ct = Math.atan2(f0[1], f0[0]) + r.uniform(-.4, .4), cc = Math.cos(ct), cs = Math.sin(ct); I.ball(M.x, 3, M.z, M.R * .42, null, 7); I.tube(new double[][]{{M.x, 1.5, M.z}, {M.x + cc * M.R * 1.3, 1.5, M.z + cs * M.R * 1.3}}, new double[]{4.5, 4}, null);
        I.tube(new double[][]{{M.x + 2, 8, M.z}, {M.x - cc * M.R * .4, M.h * .55, M.z - cs * M.R * .4}, {M.x - cc * M.R * .80, M.h + 3, M.z - cs * M.R * .80}}, new double[]{2.2, 1.8, 2.}, null);
        // spiral ledge cut into the first stack from the foot isle to its top
        I.rebed(); I.tidy(); Stack A = S[0]; double t0 = Math.atan2(a0[1] - A.z, a0[0] - A.x); int dirn = r.choice(-1, 1); int hs = I.at(A.x + Math.cos(t0) * (A.R + 1), A.z + Math.sin(t0) * (A.R + 1));
        for (double t : linspace(0, 1, 260)) { double an = t0 + dirn * t * 5.0; int y = (int) Math.rint(hs + (A.h - hs) * t); for (double q : arange(A.R * .62, A.R * 1.12 + 2.5, .5)) { double x = A.x + Math.cos(an) * q, z = A.z + Math.sin(an) * q; if (q <= A.R * .80) continue; if (q < A.R * .80 + 3.2) { I.put(x, y - 1, z, PATH); I.put(x, y - 2, z, STONE); if (q < A.R * .8 + 2) I.put(x, y - 3, z, STONE); } for (int yy = y; yy < Math.min(y + 4, (int) A.h + 3); yy++) I.put(x, yy, z, AIR); } }
        I.rebed(); I.tidy(); boolean snowy = p.n.equals("frost"); I.dress(I.two(p.g, p.g2, 12, .12, 0), new LargeKit.Dress().ledge(snowy ? SNOW : p.g).scree(false).cliff(1.7)); I.flood();
        for (int y = -2; y < 1; y++) I.cyl(M.x - 3, y, y, M.z - 3, 3.4, GRAVEL); I.litChest(M.x - 3, 1, M.z - 3, "secret"); I.secret(M.x - 3, 1, M.z - 3); for (double a : arange(0, 6.2, .7)) I.put(M.x + Math.cos(a) * M.R * .36, 4 + (int) (3 * Math.sin(a * 3)), M.z + Math.sin(a) * M.R * .36, GLOWSTONE);
        for (int i = 0; i < k - 1; i++) if (!arch[i] || i == broken) {
            Stack a = S[i], b = S[i + 1]; double[] e = ends[i], s, t; if (i == broken) { double L = hypot(b.x - a.x, b.z - a.z), ux = (b.x - a.x) / L, uz = (b.z - a.z) / L, c = (a.R * .8 + L - b.R * .8) / 2; s = new double[]{a.x + ux * (c - 11), a.z + uz * (c - 11)}; t = new double[]{a.x + ux * (c + 11), a.z + uz * (c + 11)}; } else { s = inward(I, e[0], e[1], a); t = inward(I, e[2], e[3], b); }
            I.ropebridge(new double[]{s[0], I.at(s[0], s[1]), s[1]}, new double[]{t[0], I.at(t[0], t[1]), t[1]}, .07); }
        // pavilion and great tree on the wide stack, look-out at the end
        I.f = I.floor(); I.sl = I.slope(I.gau(Volume.real(I.f), 1.1)); I.clear(M.x, M.z, 9); for (double[] e : ends) { I.clear(e[0], e[1], 4); I.clear(e[2], e[3], 4); }
        double gx = f0[0], gz = f0[1], tx = M.x + gx * M.R * .35, tz = M.z + gz * M.R * .35; I.stand(tx, tz, p.big, 2.9); I.clear(tx, tz, 11); double px = M.x - gx * M.R * .42, pz = M.z - gz * M.R * .42; I.tower(px, pz, 4, 3, BRICK_MOSSY, null, 0, p.roof); I.clear(px, pz, 8); Stack Z = S[k - 1]; double pl = I.tower(Z.x, Z.z, 3.4, 9, BRICK, LANTERN, .12, null); I.clear(Z.x, Z.z, 7);
        I.woods(p.t, .045, LargeKit.t().lo(2).size(.7, 1.0).slope(1.1)); I.woods("bush", .03, LargeKit.t().lo(2).gap(1).slope(1.5)); I.scatter(FLOWERS, .035, Opt.o().lo(3).on(p.g, p.g2).slope(1.5));
        // hanging vines under the brows
        int[] f = I.f; double[] rnd = r.random(I.n2); int[] D = {1, n, -1, -n};
        for (int c = 0; c < I.n2; c++) if (I.sl[c] > 2.5 && f[c] > I.sea + 12 && rnd[c] < .22) for (int d : D) { int e = c + d, a = c / n + (d == n ? 1 : d == -n ? -1 : 0), b = c % n + (d == 1 ? 1 : d == -1 ? -1 : 0); if (a <= 0 || a >= n - 1 || b <= 0 || b >= n - 1 || I.get(e, f[c]) != 0) continue; int L = r.integers(3, 13); for (int y = Math.max(f[c] - L, I.sea + 2); y <= f[c]; y++) if (I.get(e, y) == 0) I.set(e, y, snowy ? ICE : VINE); break; }
        I.reef(.05); double vx = a0[0] - A.x, vz = a0[1] - A.z, vl = hypot(vx, vz); vx /= vl; vz /= vl; double[] e = I.pier(a0[0] + vx * 8, a0[1] + vz * 8, vx, vz, 15); I.raft(e[0] + vx * 8, e[1] + vz * 8);
        int j = -1, b = -1; for (int i = k - 2; i >= 0; i--) { if (arch[i] && i != broken) j = i; if (!arch[i]) b = i; } double xm = (S[j].x + S[j + 1].x) / 2, zm = (S[j].z + S[j + 1].z) / 2; I.raft(xm, zm);
        I.label(e[0], e[1], "Landing: foot isle"); I.label(A.x, A.z, "Ledge path up the first stack"); I.label(xm, zm, "Sail-through arch"); if (b >= 0) I.label((ends[b][0] + ends[b][2]) / 2, (ends[b][1] + ends[b][3]) / 2, "Rope bridge", (int) hh[b]); if (broken >= 0) I.label((S[broken].x + S[broken + 1].x) / 2, (S[broken].z + S[broken + 1].z) / 2, "Broken arch", (int) hh[broken]); I.label(M.x, M.z, "Payoff: great tree and pavilion"); I.label(M.x + 6, M.z + 6, "Secret: chamber under the tree", 3); I.label(Z.x, Z.z, "Look-out");
        I.view(Fr.yaw(90 * r.choice(-1, 1) + r.uniform(-16, 16)), 24, "day", .96);
        I.chest(px + 2, I.at(px + 2, pz), pz, "main"); I.landing(e[0], e[1], 8); I.mustWalk("landing to the first top", e[0], e[1], A.x, A.h, A.z, A.R * .6); I.mustWalk("landing to the great tree", e[0], e[1], M.x, M.h, M.z, 10); I.mustWalk("landing to the look-out", e[0], e[1], Z.x, Z.h, Z.z, Z.R - 1); I.mustSail("under the arch", xm, zm, 5); I.mustWalk("swim into the chamber", e[0], e[1], M.x - 3, 1, M.z - 3, 3); return I;
    }
}
