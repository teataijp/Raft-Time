package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.*;

/** Warped Crown: a ring of leaning slabs around a still glowing spring, with one gap for ships. Port of nether.py warped_crown. */
public final class WarpedCrown implements Blueprint {
    private record P(String n, Mat rock, boolean mixed) {}
    private static final P[] PAL = {new P("Warped", NETHERRACK, false), new P("Verdigris and black", BLACKSTONE, false), new P("Mixed bloom", NETHERRACK, true)};
    private static final double SCALE = .8;

    @Override public Volume build(long seed) {
        final int n = 250; NetherKit I = new NetherKit(n, 130, seed, 16); Rng r = I.r; P A = PAL[mod((int) seed - 1, 3)]; I.pal = A.n; double face = I.face; int S = I.sea;
        double[] rr = I.field((x, z, c) -> hypot(x + 9 * fbm(x / 30, z / 30, seed + 1, 3), z + 9 * fbm(x / 30, z / 30, seed + 2, 3))); double R0 = r.uniform(66, 74);
        final int ns = r.integers(6, 9); double gap = r.uniform(.62, .85); double[] wd = r.uniform(.6, 1.4, ns), ang = new double[ns]; double t = sum(wd), cu = 0; for (int i = 0; i < ns; i++) { wd[i] = wd[i] / t * (TAU - gap); cu += wd[i]; ang[i] = face + gap / 2 + cu - wd[i] / 2; }
        double[] hs = r.uniform(34, 64, ns); final int k = r.integers(ns / 2 - 1, ns / 2 + 2); hs[k] = r.uniform(76, 88); hs[(k + 2) % ns] *= 1.2; for (int i = 0; i < ns; i++) hs[i] *= SCALE;
        double[] da = I.field((x, z, c) -> adiff(Math.atan2(z, x), face));
        double[] h = I.field((x, z, c) -> { double v = rr[c] < R0 * 1.35 ? 5.5 + 3.2 * fbm(x / 22, z / 22, seed + 3, 3) + 5 * sm(20, 60, rr[c]) : -14; v = -14 + (v + 14) * sm(R0 * 1.08, R0 * .90, rr[c] + 9 * fbm(x / 12, z / 12, seed + 4, 3));
            double in = sm(.30, .16, da[c] * (rr[c] / 60) + .10 * fbm(x / 10, z / 10, seed + 8, 2)) * sm(27, 34, rr[c]); return v * (1 - in) - 10 * in; }); // the way in for ships
        // one or two torn lava channels between slabs
        for (int e = 0, m = r.integers(1, 3); e < m; e++) { int i = r.integers(1, ns); double b = ang[i] - wd[i] / 2; double[][] q = {{Math.cos(b + .12) * 40, Math.sin(b + .12) * 40}, {Math.cos(b) * 62, Math.sin(b) * 62}, {Math.cos(b - .05) * 100, Math.sin(b - .05) * 100}}; double[] d = I.seg(q).d(); I.edit(h, (v, x, z, c) -> { double o = sm(9, 4, d[c] + 4 * fbm(x / 9, z / 9, seed + 9, 2)); return v * (1 - o) - 9 * o; }); }
        double pr = r.uniform(17, 21); double[] pq = I.field((x, z, c) -> hypot(x + 7 * fbm(x / 16, z / 16, seed + 5, 3), z + 7 * fbm(x / 16, z / 16, seed + 6, 3)) / pr); I.edit(h, (v, x, z, c) -> pq[c] < 1 ? 1 - 3 * (1 - pq[c]) : pq[c] < 1.28 ? Math.max(v, 4.6) : v);
        I.land(h, A.rock); double[][] tops = new double[ns][];
        for (int i = 0; i < ns; i++) {
            double a = ang[i], ca = Math.cos(a), sa = Math.sin(a), R = R0 * r.uniform(.92, 1.12), H = hs[i], b = r.uniform(12, 17) * (.8 + H / 200), tw = wd[i] * R * .5 * r.uniform(.72, .92), ln = r.uniform(.16, .38), tl = r.uniform(-.55, .55), sl = r.uniform(.5, .95), sk = r.uniform(-.25, .25); int sd = r.integers(1000000); tops[i] = new double[]{a, R, H, ln, b, tw};
            double M = Math.max(tw, b) * 1.5 + ln * H * 1.3 + 8, x = ca * (R + ln * H / 2), z = sa * (R + ln * H / 2);
            I.sdf((X, Y, Z) -> {
                double y = Math.max(Y, -6), p = X * ca + Z * sa - R - ln * y * (1 + .004 * y), q = -X * sa + Z * ca - sk * y, tp = 1 - .30 * clip(y / H, 0, 1), P = Math.abs(q) / (tw * tp), Q = Math.abs(p) / (b * tp), g = Math.max(Math.max(P, Q), (P + Q) * .70) - 1; if (g > .7) return 1; double lid = Y - (H * .86 - sl * p + tl * q); if (lid > 5) return 1;
                double nn = fbm(q / 11 + y / 23, p / 11 - y / 17, sd, 3); if (lid - 5 * nn >= 0) return 1; return g + .20 * nn + .07 * fbm((X + Y * .3) / 4, (Z - Y * .3) / 4, sd + 5, 2) - .35 * sm(7, -4, Y) + .05 * Math.sin(q * .9 + 3 * nn); }, A.rock, x - M, x + M, -16, Math.min(H + 34, 113), z - M, z + M);
        }
        I.undercut((x, z, c) -> rr[c] > R0 * .8 ? 4 : 0, 8); I.bands(A.rock, 8, b(A.rock, 9), b(NETHERRACK, 2), b(A.rock, 5), b(WARPED_STEM, 1), b(A.rock, 6), b(A.rock == BLACKSTONE ? BASALT : BLACKSTONE, 2)); I.clean();
        double[] n1 = I.noise(15, seed + 12, 3); boolean[] mix = I.mask((x, z, c) -> A.mixed && fbm(x / 38, z / 38, seed + 13, 2) > .05);
        I.skin(I.lay(I.lay(I.lay(I.ids(WARPED), CRIMSON, (x, z, c) -> mix[c]), NETHERRACK, (x, z, c) -> n1[c] > .42), SOUL_SAND, (x, z, c) -> n1[c] < -.5), I.skinned().slope(1.9)); I.flood(); I.glow(.08, 5);
        // the spring
        for (int c = 0; c < I.n2; c++) if (pq[c] < 1) { for (int y = 1; y < I.ny; y++) I.set(c, y, y < S + 3 ? NETHERRACK : AIR);
            // real water over a glowing floor: laid with the island it does not boil away
            boolean lamp = Math.sin(pq[c] * 13 + 3 * fbm(I.X[c] / 9, I.Z[c] / 9, seed + 20, 2)) > .1; int bed = S + (pq[c] > .8 ? 2 : pq[c] > .5 ? 1 : 0); I.block(c, bed, lamp ? "minecraft:sea_lantern" : "minecraft:prismarine", lamp ? SEA_LANTERN : PRISMARINE); for (int y = bed + 1; y <= S + 3; y++) I.block(c, y, "minecraft:water", WATER); }
        I.top((x, z, c) -> pq[c] >= 1 && pq[c] < 1.13, PRISMARINE_DARK);
        // a thread of the same light falling from the tallest slab
        double a = tops[k][0], R = tops[k][1], H = tops[k][2], ca = Math.cos(a), sa = Math.sin(a), q = R * .62; while (I.at(ca * q, sa * q) < H * .45 && q < R * 1.5) q++; int yt = I.at(ca * q, sa * q); double gx = ca * (q - 1), gz = sa * (q - 1); I.waterfall(gx, gz, yt, -ca, -sa, 3, SOUL_FIRE, 2);
        double[] d = I.seg(new double[][]{{gx, gz}, {Math.cos(a + .16) * 44, Math.sin(a + .16) * 44}, {Math.cos(a - .05) * 33, Math.sin(a - .05) * 33}, {ca * 20, sa * 20}}).d(); I.top((x, z, c) -> d[c] < 1.3 && rr[c] < R0, SOUL_FIRE);
        boolean[] keep = I.mask((x, z, c) -> pq[c] > 1.2 && d[c] > 3 && da[c] > .2); I.forest("warped", .022, Opt.o().where((x, z, c) -> keep[c] && !mix[c] ? sm(-.2, .3, fbm(x / 26, z / 26, seed + 16, 2)) : 0).lo(4).size(.8, 1.5).slope(1.6)); I.forest("crimson", .02, Opt.o().where((x, z, c) -> keep[c] && mix[c] ? 1 : 0).lo(4).slope(1.5));
        I.scatter(new Mat[]{WARPED_CAP, WARPED_CAP, SOUL_FIRE}, .045, Opt.o().where(keep).lo(2).slope(1.6).on(WARPED));
        for (double g : new double[]{-.75, .8, 2.2}) I.fungus(Math.cos(face + Math.PI + g) * 36, Math.sin(face + Math.PI + g) * 36, r.uniform(17, 25), r.uniform(9, 13), WARPED_STEM, WARPED_CAP, PRISMARINE, 8);
        double[][] way = {I.xz(33, 0), I.xz(26, 6), {Math.cos(face + 1) * 28, Math.sin(face + 1) * 28}, {Math.cos(face + 1.9) * 34, Math.sin(face + 1.9) * 34}}; I.path(spline(way, 6), 3, SOUL_SAND); I.pier(I.xz(29, 0), face, 13);
        int j = k == 0 ? 1 : 0; for (int i = 0; i < ns; i++) if (i != k && hs[i] < hs[j]) j = i; double e = ang[(k + 1) % ns], sx = Math.cos(e) * R0 * .8, sz = Math.sin(e) * R0 * .8; I.tube(new double[][]{{sx * .93, 8, sz * .93}, {sx * 1.2, 9, sz * 1.2}}, 3.4, null); double ix = sx * .72, iz = sz * .72; I.ramp(new double[][]{{ix, iz}, {sx * .98, sz * .98}, {sx * 1.1, sz * 1.1}}, I.at(ix, iz), 6, 3, BLACKSTONE, A.rock, 2); I.chestOn(sx * 1.16, 7, sz * 1.16, "secret"); I.secret(sx * 1.16, 6, sz * 1.16);
        I.label(I.xz(40, 0), "Ship gap and landing", 2); I.label(0, 0, "The still spring", 4); I.label(ca * R, sa * R, "Tallest slab, light-fall", (int) (H * .9)); I.label(Math.cos(ang[j]) * R0, Math.sin(ang[j]) * R0, "Low slab: climbable top"); I.label(sx * 1.1, sz * 1.1, "Secret: cave in the slab");
        // a ledge that winds up round the low slab to its top
        double[] J = tops[j]; double jl = J[3], cj = Math.cos(J[0]), sj = Math.sin(J[0]), H1 = J[2] * .80, bj = J[4], tj = J[5], p0 = J[1] - bj - 9; int yf = clip(I.at(cj * p0, sj * p0), 4, 14); List<double[]> st = new ArrayList<>(); st.add(new double[]{cj * p0, sj * p0, yf});
        double sweep = 0; for (int i = 0; i <= 48; i++) { double y = yf + (H1 - yf) * i / 48., tp = (1 - .30 * clip(y / J[2], 0, 1)) * .97, a0 = Math.PI + sweep, p = J[1] + jl * y * (1 + .004 * y) + Math.cos(a0) * bj * tp, t0 = Math.sin(a0) * tj * tp; st.add(new double[]{cj * p - sj * t0, sj * p + cj * t0, y}); sweep += (H1 - yf) / 48. / .55 / (.5 * (bj + tj) * tp); }
        double tp = J[1] + jl * H1 * (1 + .004 * H1); st.add(new double[]{cj * tp, sj * tp, H1});
        I.trail(st.toArray(double[][]::new), 3, BLACKSTONE, A.rock, 2); double[] tc = st.get(st.size() - 1); int ty = (int) Math.rint(tc[2]); I.chest(tc[0], ty, tc[1], "main"); double[] s0 = I.xz(30, 2);
        I.landing(s0[0], s0[1], 9); double[] si = {Math.cos(face + 2.6) * 34, Math.sin(face + 2.6) * 34}; I.site(si[0], si[1], 12); I.climate(BLUE); I.mustWalk("quay to the spring", s0[0], s0[1], 0, 4, 0, 24); I.mustWalk("quay to the low slab's top", s0[0], s0[1], tc[0], ty, tc[1], 4); I.mustWalk("quay to the cave in the slab", s0[0], s0[1], sx * 1.1, 6, sz * 1.1, 4); double[] g0 = I.xz(48, 0); I.mustSail("through the gap", g0[0], g0[1], 9); I.finish();
        return I;
    }
}
