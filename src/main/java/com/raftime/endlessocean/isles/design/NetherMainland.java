package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.*;

/** Nether Mainland: a continent of five biomes around a lava-crowned table mountain, with three building shelves. Port of nether.py nether_mainland. */
public final class NetherMainland implements Blueprint {
    private record P(String n, Mat a, Mat b, Mat c) {}
    private static final P[] PAL = {new P("Five biomes, red rock", NETHERRACK, BLACKSTONE, BRICK_RED), new P("Five biomes, black rock", BLACKSTONE, NETHERRACK, BASALT), new P("Five biomes, brown rock", TERRACOTTA_BROWN, NETHERRACK, BLACKSTONE)};

    @Override public Volume build(long seed) {
        final int n = 420; NetherKit I = new NetherKit(n, 118, seed, 12); Rng r = I.r; P A = PAL[mod((int) seed - 1, 3)]; I.pal = A.n; final int hand = I.hand = r.choice(-1, 1), S = I.sea; double face = I.face;
        double[] wx = I.field((x, z, c) -> x + 26 * fbm(x / 70, z / 70, seed + 1, 4)), wz = I.field((x, z, c) -> z + 26 * fbm(x / 70, z / 70, seed + 2, 4)), ff = new double[I.n2]; int nb = r.integers(5, 8);
        for (int i = 0; i < nb; i++) { double g = face + i / (double) nb * TAU + r.uniform(-.35, .35), R = r.uniform(84, 112), cx = Math.cos(g) * R, cz = Math.sin(g) * R, k = r.uniform(62, 86); I.edit(ff, (v, x, z, c) -> Math.max(v, 1.25 - hypot(wx[c] - cx, wz[c] - cz) / k)); }
        double[] hb = I.xz(196, 0); I.edit(ff, (v, x, z, c) -> { double d = hypot(x - hb[0], z - hb[1]) / 62; return Math.max(v, 1.5 - hypot(wx[c], wz[c]) / 90) - 1.3 * Math.exp(-d * d); }); // the great front harbour
        double tu = -28 + r.uniform(-10, 10), tw = r.uniform(-18, 18); double[] to = I.xz(tu, hand * tw); double tx = to[0], tz = to[1], kz = r.uniform(1.0, 1.25), Ht = r.uniform(60, 70), lakeY = Math.rint(Ht - 1); double[] dt = I.field((x, z, c) -> hypot(wx[c] - tx, (wz[c] - tz) * kz));
        double[] m1 = I.field((x, z, c) -> sm(82, 66, dt[c] + 9 * ridge(x / 33, z / 33, seed + 4, 3))), m2 = I.field((x, z, c) -> sm(58, 49, dt[c] + 9 * ridge(x / 27, z / 27, seed + 5, 3))), lk = I.field((x, z, c) -> hypot(x - tx, z - tz) + 4 * fbm(x / 10, z / 10, seed + 8, 2));
        double[] h = I.field((x, z, c) -> lk[c] < 19 ? lakeY + 2 * sm(13, 17, lk[c]) - 6 * sm(13, 10, lk[c]) : 5 + 3 * sm(.25, .9, ff[c]) + 2.6 * fbm(x / 30, z / 30, seed + 3, 4) + 14 * m1[c] + (Ht * .52 - 14) * m2[c] + Ht * .48 * sm(36, 30, dt[c] + 6 * fbm(x / 17, z / 17, seed + 6, 3)) + 3 * fbm(x / 15, z / 15, seed + 7, 3) * m1[c]);
        // biome sectors around the mountain: 0 crimson 1 warped 2 delta 3 soul 4 wastes
        int[] order = r.permutation(5), B = new int[I.n2]; double[][] ps = new double[5][], at = new double[5][]; for (int i = 0; i < 5; i++) { double g = face + i / 5. * TAU + .4; ps[i] = new double[]{Math.cos(g) * 112, Math.sin(g) * 112}; at[order[i]] = ps[i]; }
        for (int c = 0; c < I.n2; c++) { double e = 10 * fbm(I.X[c] / 20, I.Z[c] / 20, seed + 40, 2), best = 1e9; for (int i = 0; i < 5; i++) { double d = hypot(wx[c] - ps[i][0] + e, wz[c] - ps[i][1]); if (d < best) { best = d; B[c] = order[i]; } } }
        NetherKit.Cells V = I.vor(6, 0); double[] rd = V.rd(); boolean[] dl = I.mask((x, z, c) -> B[c] == 2 && ff[c] > .28 && m1[c] < .3);
        I.edit(h, (v, x, z, c) -> {
            if (dl[c]) { double p = fbm(V.x()[c] / 24, V.z()[c] / 24, seed + 20, 3); v = Math.rint(5 + 15 * sm(.0, .55, p) * (.5 + rd[c]) + 3 * rd[c] - (p < -.22 ? 9 : 0)); }
            if (m1[c] < .4) { if (B[c] == 3) v = 3 + 7 * Math.floor(1.6 + 1.6 * fbm(x / 42, z / 42, seed + 21, 2)) * .8 + 1.4 * fbm(x / 9, z / 26, seed + 22, 2); if (B[c] == 4) v += 7 * sm(.55, .8, ridge(x / 40, z / 40, seed + 23, 3)); } return v; });
        // rivers from the crown lake
        boolean[] mk = new boolean[I.n2]; double[] bk = new double[I.n2]; int nr = r.integers(2, 4); double[] gs = {face + hand * .22, face + hand * 2.3, face - hand * 1.9}; double[][][] runs = new double[nr][][];
        for (int i = 0; i < nr; i++) { runs[i] = spline(every(I.trace(h, tx + Math.cos(gs[i]) * 11, tz + Math.sin(gs[i]) * 11, gs[i], 90, 4, 1.3, .55), 3), 4); Volume.Line l = I.seg(runs[i]); for (int c = 0; c < I.n2; c++) { double w = 3 + 5 * l.t()[c] + 1.3 * fbm(I.X[c] / 11, I.Z[c] / 11, seed + 24 + i, 2); mk[c] |= l.d()[c] < w; if (dt[c] > 30) bk[c] = Math.max(bk[c], sm(w + 11, w, l.d()[c])); } }
        I.edit(h, (v, x, z, c) -> { if (ff[c] > .15) { double k = .55 * bk[c] * (1 - m2[c]); v = v * (1 - k) + k * 2.5; } if (mk[c]) v -= 1.5; return -10 + (v + 10) * sm(.17, .23, ff[c] + .05 * fbm(x / 14, z / 14, seed + 9, 3)); });
        // building shelves: over the harbour shallows, on a dry plain, and one spare
        double[] fo = I.xz(104, hand * 58), bo = I.xz(60, hand * -104), go = I.xz(-118, hand * 30); I.edit(h, (v, x, z, c) -> hypot(x - fo[0], z - fo[1]) < 30 ? Math.max(v, 1.5) : v); I.flat(h, fo[0], fo[1], 28, 7, 14); I.flat(h, bo[0], bo[1], 29, 9, 12); I.flat(h, go[0], go[1], 26, 8, 12);
        I.land(h, A.a, 1.25, 15, 8, 15); I.bands(A.a, 8, b(A.a, 8), b(A.c, 2), b(A.a, 5), b(A.b, 1), b(A.a, 7), b(A.c, 3)); double[] n1 = I.noise(19, seed + 12, 3); byte[] T = new byte[I.n2];
        for (int c = 0; c < I.n2; c++) { int q = B[c]; double k = n1[c]; Mat m = q < 2 ? k > .45 ? NETHERRACK : q == 0 ? CRIMSON : WARPED : q == 2 ? rd[c] > .7 ? BLACKSTONE : BASALT : q == 3 ? k > .25 ? MUD : SOUL_SAND : k > .35 ? GRAVEL : k < -.5 ? SOUL_SAND : NETHERRACK; T[c] = (m2[c] > .6 && q > 1 ? BASALT : m).id; }
        I.skin(T, I.skinned().slope(1.5)); boolean[] rk = Mat.set(NETHERRACK, A.a, A.b, A.c, BRICK_RED); I.paint((c, y, m) -> dl[c] && rk[m] ? rd[c] > .7 ? BLACKSTONE : BASALT : null);
        int[] f0 = I.floor(); I.lavaRun((x, z, c) -> mk[c] && f0[c] >= S && lk[c] > 11); for (int c = 0; c < I.n2; c++) if (lk[c] < 14) for (int y = (int) lakeY - 7; y < (int) lakeY; y++) if (I.get(c, S + y) == 0) I.set(c, S + y, LAVA);
        I.flood(); I.clean(); boolean[] e2 = I.spread(mk, 2), e4 = I.spread(mk, 4); double[] r1 = r.random(I.n2); I.top((x, z, c) -> e2[c] && !mk[c] && r1[c] < .4, MAGMA); I.glow(.05, 5);
        boolean[] aw = I.mask((x, z, c) -> hypot(x - fo[0], z - fo[1]) > 33 && hypot(x - bo[0], z - bo[1]) > 31 && hypot(x - go[0], z - go[1]) > 25 && !e4[c]); double[] den = I.field((x, z, c) -> aw[c] ? sm(-.2, .3, fbm(x / 30, z / 30, seed + 16, 3)) : 0);
        I.forest("crimson", .02, Opt.o().where((x, z, c) -> B[c] == 0 ? den[c] : 0).lo(3).on(CRIMSON).size(.8, 1.5)); I.forest("warped", .02, Opt.o().where((x, z, c) -> B[c] == 1 ? den[c] : 0).lo(3).on(WARPED).size(.8, 1.5));
        I.scatter(SOUL_FIRE, .006, Opt.o().where((x, z, c) -> aw[c] && B[c] == 3 ? 1 : 0).lo(3).slope(1.2)); I.forest("dead", .0008, Opt.o().where((x, z, c) -> aw[c] && B[c] == 3 ? 1 : 0).lo(3).size(1, 1.7)); I.scatter(new Mat[]{BLACKSTONE, BASALT}, .004, Opt.o().where((x, z, c) -> aw[c] && B[c] == 4 ? 1 : 0).height(1, 4).slope(1.2));
        for (int b = 0; b < 2; b++) for (int i = 0, k = r.integers(4, 7); i < k; i++) { double x = at[b][0] + r.uniform(-42, 42), z = at[b][1] + r.uniform(-42, 42); int y = I.at(x, z); if (y > 3 && y < 24 && aw[I.cell(x, z)]) { double s = r.uniform(.8, 1.35); I.fungus(x, z, 28 * s, 17 * s, b == 0 ? CRIMSON_STEM : WARPED_STEM, b == 0 ? CRIMSON_CAP : WARPED_CAP, b == 0 ? WOOL_RED : PRISMARINE, 10); } }
        for (int i = 0, k = r.integers(5, 9); i < k; i++) { double x = at[2][0] + r.uniform(-45, 45), z = at[2][1] + r.uniform(-45, 45); if (I.at(x, z) > 2) { double s = r.uniform(3, 6), H = r.uniform(14, 38); I.cyl(x, -6, I.at(x, z) + H, z, s, BASALT, s * .55); } }
        int q = 150; while (q > 30 && I.at(I.xz(q, -6 * hand)) < 1) q -= 2; double[] la = I.xz(q, -6 * hand); I.pier(la, face, 18);
        // secret: a hall behind the falls of the first river
        double[] k = runs[0][runs[0].length / 4]; double dx = k[0] - tx, dz = k[1] - tz, dl0 = hypot(dx, dz), ux = dx / dl0, uz = dz / dl0, sx = tx + ux * 40, sz = tz + uz * 40; I.tube(new double[][]{{sx + ux * 6, 20, sz + uz * 6}, {sx - ux * 12, 20, sz - uz * 12}}, new double[]{3, 5}, null); I.chestOn(sx - ux * 12, 18, sz - uz * 12, "secret"); I.secret(sx - ux * 12, 16, sz - uz * 12);
        I.label(la, "Harbour landing", 2); I.label(fo, "Harbour shelf"); I.label(bo, "Plain shelf"); I.label(go, "Free building shelf"); I.label(tx, tz, "Payoff: crown lake", (int) lakeY); I.label(tx + ux * 62, tz + uz * 62, "River of falls"); I.label(sx, sz, "Secret: hall behind the falls", 20);
        // the climb: to and fro up the tiers of the table mountain, between two rivers
        double[][] G = {{-.15, 92}, {-.7, 86}, {-1.5, 80}, {-1.55, 72}, {-.9, 66}, {-.2, 62}, {-.25, 56}, {-.9, 53}, {-1.55, 50}, {-1.6, 42}, {-.9, 40}, {-.3, 38}, {-.35, 31}, {-1.1, 29}, {-1.7, 24}}, g2 = new double[G.length + 1][]; for (int i = 0; i < G.length; i++) { double a = face + hand * G[i][0]; g2[i + 1] = new double[]{tx + Math.cos(a) * G[i][1], tz + Math.sin(a) * G[i][1]}; } g2[0] = I.xz(q - 14, -6 * hand);
        double[] tp = g2[G.length]; double[][] up = I.climb(h, g2, Math.max(3, I.samp(h, g2[0][0], g2[0][1])), I.at(tp), .5); I.trail(up, 3.4, GRAVEL, A.a, 2); double[] en = {sx + ux * 5, sz + uz * 5}, near = up[0]; for (double[] e : up) if (hypot(e[0] - en[0], e[1] - en[1]) + 1.5 * Math.abs(e[2] - 18) < hypot(near[0] - en[0], near[1] - en[1]) + 1.5 * Math.abs(near[2] - 18)) near = e; I.ramp(new double[][]{near, {tx + ux * 58, tz + uz * 58}, en, {sx - ux * 8, sz - uz * 8}}, near[2], 17, 3, BLACKSTONE, A.a, 2); int ty = I.at(tp); I.chest(tp[0], ty, tp[1], "main"); I.chest(go[0], I.at(go), go[1], "side");
        double[][] cl = {RED, BLUE, DELTA, SOUL, WASTES}; for (int i = 0; i < 5; i++) I.climate(at[i][0], at[i][1], cl[i][0], cl[i][1], 80); I.landing(la[0], la[1], 10); I.site(fo[0], fo[1], 28); I.site(bo[0], bo[1], 28); I.site(go[0], go[1], 24);
        double[] st = g2[0]; I.mustWalk("harbour to the crown lake", st[0], st[1], tp[0], ty, tp[1], 4); I.mustWalk("harbour to the harbour shelf", st[0], st[1], fo[0], fo[1], 10); I.mustWalk("harbour to the plain shelf", st[0], st[1], bo[0], bo[1], 10); I.mustWalk("harbour to the free shelf", st[0], st[1], go[0], go[1], 10); I.mustWalk("harbour to the hall behind the falls", st[0], st[1], sx - ux * 12, 16, sz - uz * 12, 5); I.mustSail("into the harbour", la[0], la[1], 22); for (double[][] e : runs) { double[] o = e[e.length - 1]; I.hook("falls", o[0], 0, o[1], 12); } I.finish();
        return I;
    }
}
