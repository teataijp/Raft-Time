package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.*;

/** Crimson Bay: a hooked crescent with one gigantic fungus shading a calm bay, and a hollow through the ridge behind its trunk. Port of nether.py crimson_bay. */
public final class CrimsonBay implements Blueprint {
    private record P(String n, Mat top, Mat rock, Mat cap, Mat stem, Mat spot) {}
    private static final P[] PAL = {new P("Deep crimson", CRIMSON, NETHERRACK, CRIMSON_CAP, CRIMSON_STEM, WOOL_RED), new P("Old growth on blackstone", CRIMSON, BLACKSTONE, CRIMSON_CAP, CRIMSON_STEM, SHROOMLIGHT), new P("Warped seep", WARPED, NETHERRACK, WARPED_CAP, WARPED_STEM, PRISMARINE)};

    @Override public Volume build(long seed) {
        final int n = 220; NetherKit I = new NetherKit(n, 125, seed, 16); Rng r = I.r; P A = PAL[mod((int) seed - 1, 3)]; I.pal = A.n; final int hand = I.hand = r.choice(-1, 1); double[] U = I.U, W = I.edit(I.W, (v, x, z, c) -> v * hand);
        double sq = r.uniform(.86, .98); double[] u = I.field((x, z, c) -> U[c] + 11 * fbm(x / 34, z / 34, seed + 1, 3) + 4), w = I.field((x, z, c) -> W[c] + 11 * fbm(x / 34, z / 34, seed + 2, 3)), back = I.field((x, z, c) -> (1 - Math.cos(Math.atan2(w[c], u[c]))) / 2);
        // 0 at the mouth, 1 at the back; one arm of the hook is longer
        double la = r.uniform(.42, .62), lb = r.uniform(.85, 1.05), Rc = r.uniform(54, 60), Hb = r.uniform(34, 44);
        double[] h = I.field((x, z, c) -> {
            double ph = Math.atan2(w[c], u[c]), lng = ph > 0 ? la : lb, tip = sm(lng - .18, lng + .55, Math.abs(ph)), T = 6 + (30 + 7 * fbm(x / 40, z / 40, seed + 3, 2)) * Math.pow(tip, .8) * (.72 + .28 * back[c]), t = (hypot(u[c], w[c] * sq) - Rc) / T;
            double H = 5 + (Hb * Math.pow(back[c], 1.3) + 9 * ridge(x / 42, z / 42, seed + 4, 3)) * tip, shelf = 3 + 2.2 * tip + 1.2 * fbm(x / 16, z / 16, seed + 6, 3), v = tip > .02 ? shelf + (H - shelf) * Math.pow(sm(-.55, .45, t), 1.25) : -12;
            return -14 + (v + 14) * sm(1.1, .78, t + .16 * fbm(x / 11, z / 11, seed + 7, 3)) * sm(-1.5, -1.12, t + .1 * fbm(x / 14, z / 14, seed + 8, 3)) * sm(0, .16, tip); });
        // fungus foot: a broad flat on the back shelf, and the climb along the long arm
        double ft = Math.PI * r.uniform(.86, .95) * r.choice(-1, 1); double[] F = p(I, Rc, ft, .76); double fx = F[0], fz = F[1]; I.flat(h, fx, fz, 17, 8, 10); double a0 = -1.35; double[] L = p(I, Rc, a0, .80);
        double[][] way = {p3(p(I, Rc, a0, .82), 3), p3(p(I, Rc, -1.8, .84), 5), p3(p(I, Rc, -2.3, .83), 7), {fx, fz, 8}, p3(p(I, Rc, 2.35, 1.0), 16), p3(p(I, Rc, 1.95, 1.12), 26 * .8), p3(p(I, Rc, 1.62, 1.12), 24 * .8)}; I.road(h, way, 4, 5);
        I.land(h, A.rock); I.undercut((x, z, c) -> 5.5 * sm(.35, .8, back[c]) * (1 + .5 * fbm(x / 20, z / 20, seed + 11, 2)), 9); I.bands(A.rock, 5, b(A.rock, 5), b(NETHERRACK, 4), b(BLACKSTONE, 1), b(NETHERRACK, 6), b(BRICK_RED, 2)); I.clean();
        double[] n1 = I.noise(17, seed + 12, 3); I.skin(I.lay(I.lay(I.ids(A.top), NETHERRACK, (x, z, c) -> n1[c] > .38), BLACKSTONE, (x, z, c) -> n1[c] < -.55), I.skinned().slope(1.6)); I.flood(); I.glow(.10, 6);
        double[][] pts = xy(way); I.path(spline(pts, 6), 3, SOUL_SAND); double[] d = I.xz(1, 0), pd = I.seg(pts).d(), tr = I.field((x, z, c) -> hypot(x - fx, z - fz) > 13 && pd[c] > 3.5 ? 1 : 0);
        double gh = r.uniform(64, 72) - CUT, gr = r.uniform(33, 38); I.fungus(fx, fz, gh, gr, A.stem, A.cap, A.spot, d[0] * 24, d[1] * 24, 7, .34, 46);
        for (int q = 0, k = r.integers(2, 4); q < k; q++) { double[] o = p(I, Rc, Math.PI + r.uniform(-1.9, 1.9), r.uniform(1.0, 1.25)); if (I.at(o) > 4 && hypot(o[0] - fx, o[1] - fz) > 30) I.fungus(o[0], o[1], r.uniform(20, 32), r.uniform(12, 17), A.stem, A.cap, A.spot, 10); }
        I.forest(A.top == WARPED ? "warped" : "crimson", .03, Opt.o().where((x, z, c) -> sm(-.1, .4, fbm(x / 24, z / 24, seed + 15, 2)) * tr[c]).lo(3).size(.7, 1.3)); I.scatter(new Mat[]{A.cap, A.spot}, .05, Opt.o().where(tr).lo(2).slope(1.3).on(A.top));
        // secret: a hollow through the ridge behind the trunk, opening on the weather cliff
        double[] B = p(I, Rc, ft, 1.55); double bx = B[0], bz = B[1], sx = fx + (bx - fx) * .6, sz = fz + (bz - fz) * .6; I.tube(new double[][]{{fx + (bx - fx) * .16, 10, fz + (bz - fz) * .16}, {sx, 12, sz}, {bx, 13, bz}}, new double[]{2.4, 5.5, 3}, null); I.chestOn(sx, 9, sz, "secret"); I.secret(sx, 7, sz);
        I.pier(p(I, Rc, a0, .72), Math.atan2(-L[1], -L[0]), 15);
        double[] la0 = p(I, Rc, a0, .62), lk = p(I, Rc, 1.85, 1.12); I.label(la0, "Obsidian landing", 2); I.label(p(I, Rc, -2.0, .84), "Shore path"); I.label(fx, fz, "Great fungus court", 60); I.label(lk, "Ridge lookout"); I.label(sx, sz, "Secret: root hollow"); I.label(I.xz(14, 0), "Sheltered bay", 0);
        double[] st = way[0], lo = way[6], bay = I.xz(14, 0); int ly = I.at(lo[0], lo[1]); I.chest(lo[0], ly, lo[1], "main"); I.landing(st[0], st[1], 9); I.climate(A.top == WARPED ? BLUE : RED);
        I.mustWalk("landing to the fungus court", st[0], st[1], fx, fz, 14); I.mustWalk("landing to the ridge lookout", st[0], st[1], lo[0], ly, lo[1], 4); I.mustWalk("landing to the root hollow", st[0], st[1], sx, 7, sz, 4); I.mustSail("into the bay", bay[0], bay[1], 8); I.finish();
        return I;
    }
    private static final double CUT = 9;
    /** A point on the crescent: angle from the mouth, distance as a share of its radius. */
    private static double[] p(NetherKit I, double Rc, double a, double q) { return I.xz(Rc * q * Math.cos(a) - 4, I.hand * Rc * q * Math.sin(a)); }
}
