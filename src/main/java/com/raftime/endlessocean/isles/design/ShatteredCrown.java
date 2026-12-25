package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.Big.*;

/** Shattered Crown: leaning shards in a broken ring round a calm lagoon, a beacon on the tallest crest, a sea cave through its foot. Port of large.py shattered_crown. */
public final class ShatteredCrown implements Blueprint {
    private record P(String n, String rock, Mat g, Mat g2, String[] t, String isle, double temp, double humid) {}
    private static final P[] PAL = {
        new P("cherry", "grey", GRASS_CHERRY, GRASS_LUSH, new String[]{"cherry", "cherry", "birch"}, "cherry", 0, -.2), new P("chalk", "chalk", GRASS, GRASS_LUSH, new String[]{"oak", "birch"}, "oak", 0, .2),
        new P("amber", "umber", GRASS_DRY, GRASS, new String[]{"autumn", "gold", "autumn"}, "gold", -.1, .1), new P("tropic", "basalt", GRASS_LUSH, MOSS, new String[]{"jungle", "palm"}, "jungle", .46, .6)};
    private record Shard(double c, double R, double L, double H, double T, double cx, double cz, double ux, double uz) {}
    private static double[] on(LargeKit.Frame f, Shard b, double t, double s) { return f.w(b.cx + b.ux * t - b.uz * s, b.cz + b.uz * t + b.ux * s); }

    @Override public Volume build(long seed) {
        final int n = 350; LargeKit I = new LargeKit(n, 24 + 100, seed, 24); Rng r = I.r; LargeKit.Frame Fr = I.new Frame(); P p = PAL[mod((int) seed, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; if (p.isle.equals("cherry")) { I.relief = .7; I.variant = 1; } double[] U = Fr.U, V = Fr.V;
        int k = r.integers(6, 9); double R0 = r.uniform(100, 110); double[] gap = r.dirichlet(k, 9); double gs = r.uniform(1.25, 1.7), tot = 0; for (int i = 0; i < k; i++) tot += gap[i] *= gs; double[] span = r.dirichlet(k, 7); for (int i = 0; i < k; i++) span[i] *= TAU - tot; int big = argmax(span); double H0 = r.uniform(66, 82), a = 0;
        double[] h = full(I.n2, -99), lx = new double[I.n2], lz = new double[I.n2], wx = I.field((x, z, c) -> 9 * fbm(x / 34, z / 34, seed + 1, 3)), wz = I.field((x, z, c) -> 9 * fbm(x / 34, z / 34, seed + 2, 3)); Fr.wx = wx; Fr.wz = wz; Shard[] S = new Shard[k];
        for (int i = 0; i < k; i++) {
            double c = a + span[i] / 2; a += span[i] + gap[i]; double R = R0 * r.uniform(.92, 1.07), cx = Math.cos(c) * R, cz = Math.sin(c) * R, o = c + r.uniform(-.28, .28), ux = Math.cos(o), uz = Math.sin(o), L = R * Math.sin(Math.min(span[i], 2.2) / 2) * 1.02;
            double H = H0 * (i == big ? 1 : r.uniform(.42, .82)), T = r.uniform(44, 52) * (L > 30 ? 1 : .8), m0 = r.uniform(-.35, .35), fw = r.uniform(10, 15), bench = r.uniform(.30, .40), ln = r.uniform(.16, .30); double[] w = Fr.w(ux, uz); int id = i;
            for (int e = 0; e < I.n2; e++) {
                double px = U[e] + wx[e] - cx, pz = V[e] + wz[e] - cz, t = px * ux + pz * uz, s = -px * uz + pz * ux; t -= Math.sqrt(Math.max(R * R - s * s, R * .3 * (R * .3))) - R; boolean ok = t > -T * .55 && Math.abs(s) < L + 22 && t < 60;
                double inn = Math.min(Math.min(t + T - 14, 15 - t), (L - Math.abs(s)) * 1.15 + 4 * fbm(I.X[e] / 11, I.Z[e] / 11, seed + 20 + id, 2)), f = inn;
                if (inn > 0) { double u = Math.abs(s / L - m0) / (1 + Math.abs(m0)), jag = .80 + .28 * hash((long) Math.floor((s + 7 * fbm(t / 16, s / 40, seed + id, 2)) / fw), id, seed), crown = (1 - .72 * sm(.0, 1.05, u)) * jag, q = clip((t + T - 14) / T, 0, 1.2); f = 2.2 + 5 * sm(0, bench, q) + (H * crown - 7) * Math.pow(sm(bench * .8, 1, q), 1.15); f = Math.max(f * sm(-1.5, 3, Math.min(15 - t, L - Math.abs(s))), .8); }
                boolean up = f > h[e]; if (up) h[e] = f; if (ok && (up || id == 0)) { lx[e] = w[0] * ln; lz[e] = w[1] * ln; }
            }
            S[i] = new Shard(c, R, L, H, T, cx, cz, ux, uz);
        }
        a = 0; double[] gm = new double[I.n2];
        for (int i = 0; i < k; i++) { a += span[i]; double c = a + gap[i] / 2, hw, co = Math.cos(c), si = Math.sin(c); a += gap[i]; hw = r.uniform(9.5, 13); int id = i; for (int e = 0; e < I.n2; e++) { double al = U[e] * co + V[e] * si; if (al <= R0 - 62 || al >= R0 + 44) continue; double ac = Math.abs(-U[e] * si + V[e] * co + 6 * fbm(I.X[e] / 18, I.Z[e] / 18, seed + 40 + id, 3)); if (ac < hw && al < R0 + 40) h[e] = Math.min(h[e], -1); gm[e] = Math.max(gm[e], sm(hw, hw - 3, ac)); } }
        // calm lagoon, its isle and a sunken rubble apron
        double[] D = I.edt((x, z, c) -> h[c] <= 0), rad = I.field((x, z, c) -> hypot(U[c], V[c])); double iu = r.uniform(-9, 9), iv = r.uniform(-9, 9), ir = r.uniform(25, 31), el = r.uniform(.75, 1.0); double[] iq = I.field((x, z, c) -> hypot(U[c] - iu + wx[c], (V[c] - iv + wz[c]) * el) / ir);
        double[] hi = I.field((x, z, c) -> { if (iq[c] >= 1) return -99; double u = U[c] - iu, m = u - ir * .38, w = V[c] - iv; return 1 + 11 * Math.pow(clip(1 - iq[c], 0, 1), .75) * (.8 + .5 * sm(-.3, .5, u / ir)) + 8 * Math.exp(-(m * m + w * w) / 70.); }), D2 = I.edt((x, z, c) -> hi[c] <= 0); I.edit(D, (v, x, z, c) -> Math.min(v, D2[c]));
        double[] sb = I.seabed(I.field((x, z, c) -> -D[c]), 22, 15); I.edit(h, (v, x, z, c) -> { if (v > 0) return v; if (hi[c] > 0) return hi[c]; double lag = 1 - sm(R0 - 38, R0 - 8, rad[c]), s = sb[c]; if (lag > 0) s = Math.max(s, -(1.2 + 5.5 * sm(0, 16, D[c]))) * lag + s * (1 - lag); return Math.min(s, -5.5 * gm[c]); });
        set(lx, I.gau(lx, 2.5)); set(lz, I.gau(lz, 2.5)); for (int c = 0; c < I.n2; c++) if (rad[c] < R0 - 44) lx[c] = lz[c] = 0;
        Shard B = S[big]; int sd = r.choice(-1, 1); double[] foot = on(Fr, B, -B.T + 20, -B.L * .72 * sd), fp = on(Fr, B, -B.T + 33, B.L * .40 * sd), sh = I.shelf(h, fp[0], fp[1], 20, 9., 1.5); I.edit(h, (v, x, z, c) -> v > 0 && hypot(x - fp[0], z - fp[1]) < 60 ? sh[c] : v);
        // a second bench on every other broad shard, then the summit of the crown: the highest crest is levelled just enough to carry the beacon
        List<double[]> flats = new ArrayList<>(List.of(fp)); for (Shard s : S) if (s != B && s.L > 32) { double[] q = on(Fr, s, -s.T + 32, 0); double R = clip(s.L * .42, 14, 20); double[] e = I.shelf(h, q[0], q[1], R, 7 + r.integers(0, 4), 1.5); I.edit(h, (v, x, z, c) -> v > 0 && hypot(x - q[0], z - q[1]) < 50 ? e[c] : v); flats.add(q); }
        int sc = -1; for (int c = 0; c < I.n2; c++) { double px = U[c] + wx[c] - B.cx, pz = V[c] + wz[c] - B.cz; if (hypot(px, pz) < B.L && (sc < 0 || h[c] > h[sc])) sc = c; } final double sx0 = I.X[sc] - 5 * Fr.w(B.ux, B.uz)[0], sz0 = I.Z[sc] - 5 * Fr.w(B.ux, B.uz)[1], sy = h[sc] - 4; double[] brow = v(sx0, sz0); set(h, I.shelf(h, sx0, sz0, 6.5, sy, 3));
        LargeKit.Trail tr = I.trail(h, new double[][]{foot, on(Fr, B, -B.T * .5, B.L * .35 * sd), on(Fr, B, -7, B.L * .42 * sd), on(Fr, B, -5, -B.L * .45 * sd), brow}, 3, 1.7, 9, .95, null, 1.9); set(h, tr.h()); double[] top = lean(I, h, lx, lz, brow), ft = lean(I, h, lx, lz, foot); I.build(h, p.rock, new LargeKit.Rock().amp(3.4).lean(lx, lz).trails(tr.d(), I.field((x, z, c) -> Math.max(hypot(x - brow[0], z - brow[1]) - 8, 0))).dip(.07).notch(3.5));
        // the back door: a sea cave through the tallest shard
        double s1 = -B.L * sd * r.uniform(.25, .4); double[] ts = {34, 18, 4, -10, -24, -38, -52}, ys = {1, 1.5, 4, 3, 1.5, 1, 1}; double[][] cv = new double[7][]; for (int i = 0; i < 7; i++) { double[] q = on(Fr, B, ts[i], s1 + 4 * Math.sin(ts[i] / 9.)); cv[i] = v(q[0], ys[i], q[1]); } I.tube(cv, v(5, 4.5, 8, 6, 4, 4, 4), null); double cx = cv[2][0], cz = cv[2][2];
        I.tidy(); double[] td = I.unlean(tr.d(), lx, lz); I.dress(I.two(p.g, p.g2), new LargeKit.Dress().trails(td).ledge(p.rock.equals("umber") ? GRASS_DRY : GRASS_LUSH)); I.flood(); road(I, leaned(I, h, lx, lz, tr.line()), 1.6, PATH, STONE);
        I.ball(cx + 3, -1, cz + 3, 4, GRAVEL, 2); I.litChest(cx + 3, 1, cz + 3, "secret"); for (int x = -4; x < 5; x += 2) I.put(cx + x, 7 + mod(x, 3), cz + x / 2., AMETHYST);
        double[] lp0 = Fr.w(iu, iv); // built: beacon on the crest, bridge over the narrowest gap, ring of stones on the isle
        final int ty = I.at(top[0], top[1]); double[] tw = Works.tower(I, top[0], top[1], 3.6, 13, p.rock.equals("basalt") ? BRICK_DEEP : BRICK, Works.Top.FIRE, .16, null, lp0[0] - top[0], lp0[1] - top[1]); I.chest(tw[0], (int) tw[1], tw[2], "main"); I.clear(top[0], top[1], 8); double[] ic = Fr.w(iu - ir * .2, iv); I.henge(ic[0], ic[1], 7, 9); I.clear(ic[0], ic[1], 10);
        int g = 0; double gb = 99; for (int i = 0; i < k; i++) { double q = i != big && (i + 1) % k != big ? gap[i] : 9; if (q < gb) { gb = q; g = i; } } Shard A = S[g], C = S[(g + 1) % k]; double[] ba = null, bb = null; double bd = 1e9;
        for (int da = 4; da < 40; da += 3) for (int ta : new int[]{-22, -14, -6, 2}) { double[] q = on(Fr, A, ta, A.L - da), w = on(Fr, C, ta, -C.L + da); int ya = I.at(q[0], q[1]), yb = I.at(w[0], w[1]); double d = hypot(q[0] - w[0], q[1] - w[1]); if (Math.min(ya, yb) > 9 && Math.abs(ya - yb) < d * .4 && d + da < bd) { bd = d + da; ba = v(q[0], ya, q[1]); bb = v(w[0], yb, w[1]); } }
        if (ba != null) I.ropebridge(ba, bb, .09);
        I.woods(p.isle, .05, LargeKit.t().where((x, z, c) -> iq[c] < 1 ? 1 : 0).lo(2)); I.woods(p.t, .028, LargeKit.t().where((x, z, c) -> iq[c] > 1 ? 1 : 0).hi(70).slope(1.0), 6, .35); I.woods("bush", .02, LargeKit.t().slope(1.6).gap(1)); I.scatter(FLOWERS, .03, Opt.o().where((x, z, c) -> sm(.1, .3, fbm(x / 12, z / 12, seed + 50))).lo(3).on(p.g, p.g2)); I.reef(.05);
        int[] f = I.f; I.scatter(new Mat[]{STONE, ANDESITE}, .03, Opt.o().where((x, z, c) -> rad[c] > R0 - 20 && f[c] > I.sea - 9 ? 1 : 0).sea().height(1, 5));
        draft(I); double[] lp = Fr.w(iu - ir, iv), dv = Fr.w(-1, .2), ps = Fr.w(iu - ir * .6, iv), e = I.pier(ps[0], ps[1], dv[0], dv[1], 14); I.raft(e[0] + dv[0] * 8, e[1] + dv[1] * 8);
        I.label(lp[0], lp[1], "Landing: lagoon pier"); I.label(ic[0], ic[1], "Ring of stones"); I.label(ft[0], ft[1], "Bench and foot of the climb"); I.label(fp[0], fp[1], "Level bench for structures"); I.label(top[0], top[1], "Payoff: beacon on the crest"); I.label(cx, cz, "Secret: back-door sea cave", 3);
        if (ba != null) I.label((ba[0] + bb[0]) / 2, (ba[2] + bb[2]) / 2, "Rope bridge", (int) ba[1]);
        I.view(Fr.yaw(Math.toDegrees(B.c) + 180 + r.uniform(-28, 28)), 31, "day", .94);
        I.landing(e[0], e[1], 8); I.secret(cx + 3, 1, cz + 3); Works.keep(I, cx, 0, cz, 7, 9); double hx = ic[0] + 5, hz = ic[1]; I.chest(hx, I.at(hx, hz), hz, "side"); if (ba != null) { double[] q = A.L > C.L ? ba : bb, o = q == ba ? bb : ba, w = unit(q[0] - o[0], q[2] - o[2]); double a1 = q[0] + w[0] * 4, a2 = q[2] + w[1] * 4; I.chest(a1, I.at(a1, a2), a2, "side"); }
        sites(I, null, 5, 12, flats); I.mustSail("into the lagoon", e[0], e[1], 12); I.mustWalk("landing to the beacon", e[0], e[1], top[0], ty, top[1], 9); I.mustWalk("landing to the bench", e[0], e[1], fp[0], fp[1], 8); I.mustWalk("swim into the sea cave", e[0], e[1], cx + 3, 1, cz + 3, 4);
        return I;
    }
    /** Where a point of the upright plan ends up on the leaning rock. */
    private static double[] lean(LargeKit I, double[] h, double[] lx, double[] lz, double[] q) { int c = I.lcell(q[0], q[1]); return v(q[0] + lx[c] * h[c], q[1] + lz[c] * h[c]); }
}
