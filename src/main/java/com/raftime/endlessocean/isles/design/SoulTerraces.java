package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.*;

/** Soul Terraces: wide silent steps of soul sand up to a sunken fire court, tilted pillars wading out of the lava. Port of nether.py soul_terraces. */
public final class SoulTerraces implements Blueprint {
    private record P(String n, Mat a, Mat b, Mat c, Mat d, Mat top) {}
    private static final P[] PAL = {new P("Soul sand and basalt", SOUL_SAND, MUD, BASALT, DEEPSLATE, null), new P("Ashen", MUD, GRAVEL, TUFF, ANDESITE, null), new P("Warped fringe", SOUL_SAND, MUD, BLACKSTONE, BASALT, WARPED)};

    /** A leaning, broken, many-sided pillar with rubble at its foot. */
    private static void pillar(NetherKit I, P A, double x, double z, double H, double R, double a, double lean) {
        Rng r = I.r; int y = I.at(x, z); double ln = Math.max(lean, .13), dx = Math.cos(a) * ln, dz = Math.sin(a) * ln, tl = r.uniform(-1.3, 1.3), t2 = r.uniform(-1.3, 1.3); int S = r.integers(5, 8); double pz = r.uniform(0, 6), M = R * 2 + Math.abs(ln) * H + 4, half = Math.PI / S, cs = Math.cos(half); long s = I.seed + 9;
        I.sdf((X, Y, Z) -> { double v = Y - y, p = X - x - dx * v, q = Z - z - dz * v, rad = hypot(p, q) * Math.cos(mod(Math.atan2(q, p) + pz, TAU / S) - half) / cs * 1.06, lid = v - H - 1.5 * tl * p - 1.5 * t2 * q + 3 * Math.abs(fbm(X / 3, Z / 3, s + 3, 2)), w = rad - R * (1 - .30 * clip(v / H, 0, 1) + .22 * sm(4, -2, v)) - 1.1 * sm(3, -3, v); return lid >= 0 || w > 1 ? 1 : w + .9 * fbm(X / 4 + Y / 5, Z / 4 - Y / 6, s, 2); }, A.c, x - M, x + M, y - 8, y + H + R * 2, z - M, z + M);
        for (int i = 0, k = r.integers(1, 4); i < k; i++) { double g = r.uniform(0, TAU), q = r.uniform(1, 2), e = R + r.uniform(1, 4), xx = x + Math.cos(g) * e, zz = z + Math.sin(g) * e; I.ball(xx, Math.max(I.at(xx, zz), -2) + q * .2, zz, q, A.d, q, false); }
    }

    @Override public Volume build(long seed) {
        final int n = 250; NetherKit I = new NetherKit(n, 95, seed, 16); Rng r = I.r; P A = PAL[mod((int) seed - 1, 3)]; I.pal = A.n; final int hand = I.hand = r.choice(-1, 1); double face = I.face;
        double[] u = I.field((x, z, c) -> I.U[c] + 14 * fbm(x / 38, z / 38, seed + 1, 3)), w = I.field((x, z, c) -> I.W[c] * hand + 14 * fbm(x / 38, z / 38, seed + 2, 3)); double ht = r.uniform(44, 54), pu = -44 + r.uniform(-8, 8), pw = r.uniform(18, 40), bu = 30 + r.uniform(-6, 6), bw = -20 + r.uniform(-14, 6), st = ht / r.integers(6, 9);
        double[] h = I.field((x, z, c) -> { double b = ht * Math.pow(clip(1 - hypot((u[c] - pu) * .92, (w[c] - pw) * .72) / 118, 0, 1), 1.25) + 5 * fbm(x / 46, z / 46, seed + 4, 2); b *= 1 - .62 * Math.exp(-Math.pow(hypot(u[c] - bu, (w[c] - bw) * .75) / 34, 2.2)); double t = b / st + .35 * fbm(x / 26, z / 26, seed + 5, 3), k = Math.floor(t), fr = t - k;
            double q = hypot((u[c] + 2) / 94, w[c] / 104) + .10 * fbm(x / 20, z / 20, seed + 3, 3); return -14 + (Math.max(3, 3.5 + st * (k + sm(.80, .98, fr) + .13 * fr) * .96 + .8 * fbm(x / 8, z / 8, seed + 6, 2)) + 14) * sm(1.02, .95, q); });
        // sunken court at the head of the steps
        double[] ho = I.xz(pu + 2, hand * pw); double hx = ho[0], hz = ho[1], cap = ht * .9; double[] hd = I.field((x, z, c) -> hypot(x - hx, z - hz) + 4 * fbm(x / 13, z / 13, seed + 7, 3)); I.edit(h, (v, x, z, c) -> (hd[c] < 23 ? Math.max(v, cap) : v) - 7 * sm(14, 10, hd[c]));
        double[][] way = {p3(I.xz(86, hand * -22), 3), p3(I.xz(58, hand * -24), 5), p3(I.xz(24, hand * -20), 8), p3(I.xz(-2, hand * -34), 14), p3(I.xz(-30, hand * -22), ht * .5), p3(I.xz(-20, hand * 8), ht * .68), {hx * .75, hz * .75, cap - 1}, {hx, hz, cap - 7}}; I.road(h, way, 5, 3);
        I.land(h, A.c, .9, 11, 5, 11); I.undercut((x, z, c) -> u[c] < 0 ? 3.5 : 0, 6); I.bands(A.c, 2, b(A.c, 3), b(A.d, 2), b(NETHERRACK, 1), b(A.c, 2)); I.clean();
        double[] n1 = I.field((x, z, c) -> fbm(x / 13 + z / 40, z / 22, seed + 12, 3)); int[] f0 = I.floor(); double[] e5 = I.maximum(real(f0), 5); byte[] T = I.lay(I.lay(I.lay(I.ids(A.a), A.b, (x, z, c) -> n1[c] > .18), GRAVEL, (x, z, c) -> e5[c] - f0[c] > 3 && n1[c] > -.2), A.c, (x, z, c) -> n1[c] < -.58);
        if (A.top != null) I.lay(T, A.top, (x, z, c) -> f0[c] - I.sea + 1 < 14 && fbm(x / 24, z / 24, seed + 13, 2) > .12); I.skin(T, I.skinned(ANDESITE).under(SOUL_SAND).beach(GRAVEL).slope(1.6)); I.flood(); I.glow(.05, 3);
        // drowned pillars: two wandering files, taller at sea, sinking as they come ashore
        double[][] pts = xy(way); int np = r.integers(6, 9);
        for (int s = -1; s < 2; s += 2) for (int i = 0; i < np; i++) { double t = i / (np - 1.), uu = 106 - t * 96, ww = -22 + s * (17 + 5 * Math.sin(i * 1.3 + seed)) + r.uniform(-3, 3); double[] o = I.xz(uu, hand * ww); if (r.random() < .14) continue; double H = (30 - 17 * t) * r.uniform(.45, 1.2) + (I.at(o) < 1 ? 10 : 0); pillar(I, A, o[0], o[1], H, r.uniform(3.4, 5.4), r.uniform(0, TAU), r.uniform(.05, .36) * (1.3 - t)); }
        for (int i = 0, k = r.integers(7, 12); i < k; i++) { double g = r.uniform(0, TAU), x = Math.cos(g) * r.uniform(88, 112), z = Math.sin(g) * r.uniform(88, 112); if (Math.cos(g - face) < .75 && I.at(x, z) < 8) pillar(I, A, x, z, r.uniform(6, 30), r.uniform(2.6, 4.2), r.uniform(0, TAU), r.uniform(0, .3)); }
        int ring = r.integers(7, 10); for (int i = 0; i < ring; i++) { double g = i / (double) ring * TAU + .2, x = hx + Math.cos(g) * 19, z = hz + Math.sin(g) * 19; if (dist(x, z, pts) > 6) pillar(I, A, x, z, r.uniform(9, 24), r.uniform(2.4, 3.2), g + Math.PI, r.uniform(.02, .16)); }
        int[] f = I.floor(); double[] e7 = I.maximum(real(f), 7), pd = I.seg(pts).d(); boolean[] aw = I.mask((x, z, c) -> pd[c] > 3); I.scatter(SOUL_FIRE, .30, Opt.o().where((x, z, c) -> aw[c] && e7[c] - f[c] > 3 && ridge(x / 30, z / 30, seed + 20, 2) > .84 ? 1 : 0).lo(3).slope(1.6)); I.scatter(SOUL_FIRE, .0022, Opt.o().where(aw).lo(3).slope(1.2));
        I.path(spline(pts, 6), 3, A.a != MUD ? GRAVEL : SOUL_SAND); I.top((x, z, c) -> hd[c] < 5.5, SOUL_FIRE); I.top((x, z, c) -> hd[c] >= 5.5 && hd[c] < 7, BLACKSTONE); for (int i = 0; i < 6; i++) { double g = i / 6. * TAU, x = hx + Math.cos(g) * 10, z = hz + Math.sin(g) * 10; I.put(x, I.at(x, z), z, SOUL_FIRE); }
        if (A.top != null) I.forest("warped", .02, Opt.o().lo(3).on(A.top).where(aw)); I.forest("dead", .0009, Opt.o().where((x, z, c) -> aw[c] && hd[c] > 26 ? 1 : 0).lo(5).size(.9, 1.5));
        // secret: a crypt below the court, entered from the cliff at the back
        double[] s0 = I.xz(pu - 26, hand * pw), s1 = I.xz(pu - 72, hand * pw); I.tube(new double[][]{{hx, cap - 13, hz}, {(hx + s0[0]) / 2, cap - 15, (hz + s0[1]) / 2}, {s0[0], cap - 17, s0[1]}}, new double[]{5, 3, 2.5}, null); I.tube(new double[][]{{s0[0], cap - 17, s0[1]}, {s1[0], cap - 18, s1[1]}}, 2.5, null); // a back stair climbs out of it to the terraces
        double[][] back = null; double ey = 0; for (int e = -1; e < 2; e += 2) { double[][] q = {s0, I.xz(pu - 30, hand * pw + e * 14), I.xz(pu - 32, hand * pw + e * 36)}; double yy = I.at(q[2]); if (back == null || Math.abs(yy - cap + 17) < Math.abs(ey - cap + 17)) { back = q; ey = yy; } }
        I.ramp(back, Math.rint(cap - 19), ey, 3, BLACKSTONE, A.c, 2); I.chestOn(hx + 3, cap - 16, hz, "secret"); I.secret(hx + 3, (int) (cap - 17), hz);
        I.pier(I.xz(86, hand * -22), face, 13); I.label(I.xz(84, hand * -22), "Landing between the pillars", 2); I.label(I.xz(30, hand * -20), "Wading pillars"); I.label(I.xz(20, hand * 34), "Wide steps (building ground)"); I.label(I.xz(-30, hand * -22), "Turning stair"); I.label(hx, hz, "Payoff: sunken fire court"); I.label(s0, "Secret: crypt below the court", cap - 10);
        int cy = I.at(hx - 8, hz); I.chest(hx - 8, cy, hz, "main"); I.landing(way[0][0], way[0][1], 9); double[] w1 = I.xz(20, hand * 34); I.site(w1[0], w1[1], 20); I.climate(A.top == WARPED ? new double[]{0, -.2} : SOUL);
        I.mustWalk("landing to the fire court", way[0][0], way[0][1], hx - 8, cy, hz, 4); I.mustWalk("landing to the crypt", way[0][0], way[0][1], hx + 3, (int) (cap - 17), hz, 4); I.mustSail("open lava to the quay", way[0][0], way[0][1], 26); I.finish();
        return I;
    }
}
