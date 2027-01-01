package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.MidKit.*;

/**
 * 052 Sundered Geode. A broken shell of stone round a violet pool: three blocks of smooth basalt, two of calcite, a lining of amethyst, and fans of crystal that grow inward from it.
 * A raft goes in through the split past a fallen piece that lies the other way up; a path climbs from a meadow to the crown. A thin ring of calcite in the slope marks a small sealed geode.
 */
public final class SunderedGeode implements Blueprint {
    private record P(String n, Mat g, String[] t, double dens, double temp, double humid) {}
    private static final P[] PAL = {new P("blossom", GRASS_CHERRY, new String[]{"cherry", "cherry", "birch"}, .03, 0, -.1), new P("birch wood", GRASS, new String[]{"birch", "oak", "birch"}, .032, 0, .2), new P("pine", GRASS_COLD, new String[]{"pine", "pine", "birch"}, .032, -.45, .1)};
    private static final Mat[] LAYER = {BASALT, BASALT, BASALT, CALCITE, CALCITE, AMETHYST, AMETHYST};

    /** Faces of a crystal: solid ones and clear ones by turns. */
    private static final Mat[] FACE = {AMETHYST, GLASS_BLUE, AMETHYST, AMETHYST, GLASS_BLUE, AMETHYST};

    @Override public Volume build(long seed) {
        final int n = 284; MidKit I = new MidKit(n, 96, seed, 26); Rng r = I.r; P p = PAL[mod((int) seed - 1, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; final int S = I.sea, ny = I.ny; I.look(BASALT, "minecraft:smooth_basalt"); I.look(GLASS_BLUE, "minecraft:purple_stained_glass");
        Sketch plan = new Sketch("48.2433426274 34.7576 34.2636 26.67 x3.4555 x2.4855", 236, seed); double[] sk = plan.field(I); I.edit(sk, (v, x, z, c) -> v + .6 * fbm(x / 22, z / 22, seed + 1, 3) + .25 * fbm(x / 8, z / 8, seed + 2, 2));
        double[] O = mid(mid(plan.spot("44"), plan.spot("54"), .5), mid(plan.spot("45"), plan.spot("55"), .5), .4); double Ro = r.uniform(46, 51), Rv = r.uniform(50, 56), a = dir(O, plan.spot("48")) + r.uniform(-.45, .45), tm = dir(O, plan.spot("26")); int s = turn(tm - a) > 0 ? 1 : -1; if (adiff(tm, a) < 1.15) tm = a + s * 1.15; if (adiff(tm, a) > 1.7) tm = a + s * 1.7; // a = the split, tm = the meadow, s = its side
        double gapA = r.uniform(.34, .42), HB = r.uniform(30, 35), tc = a + s * r.uniform(2.7, 3.05), td = a + s * (gapA + .42), mt = tm; double[] ro = I.field((x, z, c) -> hypot(x - O[0], z - O[1])), th = I.field((x, z, c) -> Math.atan2(z - O[1], x - O[0])); double[] M = off(O, tm, Ro + 26);
        I.edit(sk, (v, x, z, c) -> { double ring = 2.6 * (1 - sm(Ro + 2, Ro + 20, ro[c] + 5 * fbm(x / 12, z / 12, seed + 3, 2))) * sm(gapA + .02, gapA + .5, adiff(th[c], a)), m = 2.2 * (1 - sm(20, 34, hypot(x - M[0], z - M[1]) + 5 * fbm(x / 12, z / 12, seed + 4, 2))), cut = 7 * (1 - sm(gapA, gapA + .16, adiff(th[c], a) + .3 * fbm(x / 17, z / 17, seed + 13, 2) * sm(Ro + 4, Ro + 20, ro[c]))) * sm(10, 30, ro[c]); return Math.max(v, Math.max(ring, m) - .4) - cut; });
        double[] out = I.sdist(I.mask((x, z, c) -> sk[c] <= 0)), rim = I.field((x, z, c) -> { double d = adiff(th[c], a), q = sm(.25, .5, adiff(th[c], tc)); return pw(d, gapA, 3, gapA + .22, 11, 1.2, 19, 2.1, HB - 3, 2.7, HB, 3.2, HB) + q * (5 * Math.abs(mod(th[c] * 3.1 + .7 * fbm(th[c] * 4, 2, seed + 5, 2), 1) - .5) * 2 - 3 + 2 * fbm(x / 5, z / 5, seed + 6, 2)); });
        double[] h = I.field((x, z, c) -> {
            if (out[c] > 0) { double v = I.sea(out[c], x, z); return v + (Math.min(v, -8) - v) * sm(gapA + .25, gapA + .02, adiff(th[c], a)) * sm(Ro + 40, Ro + 12, ro[c]); } double in = -out[c], v = pw(sk[c], 0, .9, .6, 3, 1.5, 7, 3, 12, 5, 20, 8, 29) + 1.9 * fbm(x / 14, z / 14, seed + 7, 2) * sm(3, 10, in), shell = Math.max(0, ro[c] - Ro);
            v = Math.max(v, (rim[c] - 7 - shell * .62) * sm(1.0, 2.0, adiff(th[c], a))); return Math.min(v, .9 + in * (.5 + .4 * I.bays(x, z)) + 3 * Math.max(0, in - 11)); }); // the hill leans on the back of the shell
        double mh = r.integers(6, 9); double[] mq = I.field((x, z, c) -> hypot(x - M[0], z - M[1]) + 3 * fbm(x / 12, z / 12, seed + 8, 2)); I.edit(h, (v, x, z, c) -> { double k = 1 - sm(12, 22, mq[c]); return out[c] > -3 ? v : v * (1 - k) + (mh + .5 * fbm(x / 15, z / 15, seed + 9, 2)) * k; });
        double Rs = I.shore(sk, M, tm); double[] bay = off(M, tm, Rs); I.coast(h, .8, bay, off(O, a, Ro)); I.edit(h, (v, x, z, c) -> { double e = hypot(x - bay[0], z - bay[1]) + 3 * fbm(x / 9, z / 9, seed + 10, 2); return e < 24 && ro[c] > Ro + 4 ? Math.min(v, (e - 11) * .4) : v; }); double[] bi = off(bay, tm + Math.PI, 13);
        // ---- two ways from the meadow: low to a crack in the shell, high round the hill to the crown
        double top = Math.rint(I.samp(rim, off(O, tc, Ro - 4))) ; int m = 9; double[][] cr = new double[m + 2][]; cr[0] = M; for (int i = 0; i <= m; i++) { double t = i / (double) m; cr[i + 1] = off(O, mt + turn(tc - mt) * t, Ro + 18 - 11 * t); } boolean[] t2 = I.trail(h, cr, 3, 3, new double[]{mh, mh, mh + (top - mh) * .35, mh + (top - mh) * .7, top}, 0); double[][] crown = I.way;
        double[] dr = off(O, td, Ro + 9); boolean[] t1 = I.trail(h, new double[][]{bi, mid(bi, M, .5), M, off(O, (mt + td) / 2, Ro + 17), dr, off(O, td, Ro + 2)}, 3, 3, new double[]{1.4, mh * .7, mh, (mh + 2) / 2, 2, 2}, 0); double[][] up = I.way;
        I.ground(h); I.strata(new Mat[]{STONE, STONE, TUFF, STONE, ANDESITE}, 3, 2);
        // ---- the shell, layer by layer from the outside in; the same wobble runs through all of them
        double yc = 4, low = 21; double[] wob = I.field((x, z, c) -> 2.2 * I.ang(th[c], 3, 11, 2) * 1.6);
        for (int c = 0; c < I.n2; c++) { if (ro[c] > Ro + 5) continue; double d = adiff(th[c], a), edge = gapA + .05 * fbm(I.X[c] / 3, 7, seed + 12, 1); for (int y = 3; y < ny; y++) { double q = y - S - yc, R = Ro + wob[c], e = Math.sqrt(ro[c] * ro[c] / (R * R) + q * q / (q > 0 ? Rv * Rv : low * low)), t = (1 - e) * (q > 0 ? R : R * .55 + low * .45 * Math.min(1, Math.abs(q) / low)); if (t < 0) continue;
            if (t >= LAYER.length) { if (y - S > -9) I.drop(c, y); else I.set(c, y, AMETHYST); continue; } boolean open = d < edge + .02 * (y - S) / 10. && ro[c] > 14 && y - S > -9; if (open || y - S > rim[c]) { if (y - S > -9) I.drop(c, y); continue; } I.set(c, y, LAYER[(int) t]); } }
        // the hill above the rim of the shell is gone with the lid
        for (int c = 0; c < I.n2; c++) if (ro[c] < Ro + 2) for (int y = S + (int) Math.max(3, rim[c]) + 1; y < ny; y++) I.drop(c, y);
        return inside(I, r, p, O, Ro, Rv, yc, a, s, gapA, tc, td, tm, HB, top, M, mh, mq, bi, up, crown, t1, t2, ro, th, rim, out, wob, bay);
    }

    /** Radius of the finished lining at a height. */
    private static double inner(double Ro, double Rv, double yc, double y) { return Ro * Math.sqrt(Math.max(.05, 1 - Math.pow((y - yc) / Rv, 2))) - 6.5; }

    private Volume inside(MidKit I, Rng r, P p, double[] O, double Ro, double Rv, double yc, double a, int s, double gapA, double tc, double td, double tm, double HB, double top, double[] M, double mh, double[] mq, double[] bi, double[][] up, double[][] crown, boolean[] t1, boolean[] t2, double[] ro, double[] th, double[] rim, double[] out, double[] wob, double[] bay) {
        final int S = I.sea, ny = I.ny; final long seed = I.seed;
        // ---- a dry ledge of calcite inside, along the wall
        for (int c = 0; c < I.n2; c++) { double q = Ro + wob[c] - 6.5 - ro[c]; if (q < -1 || q > 5.2 + 1.2 * fbm(I.X[c] / 5, I.Z[c] / 5, seed + 21, 2) || adiff(th[c], a) < gapA + .12) continue; for (int y = S - 9; y < S + 2; y++) if (!I.hard(c, y)) I.set(c, y, y > S - 1 ? CALCITE : AMETHYST); }
        // ---- fans of crystal, each on its wide end
        int K = r.integers(8, 11); for (int i = 0; i < K; i++) { double t = a + (gapA + .55) + (TAU - 2 * gapA - 1.1) * (i + r.uniform(.2, .8)) / K, y = r.uniform(5, 12); if (adiff(t, td) < .22) continue; double rm = I.samp(rim, off(O, t, Ro - 4)); y = Math.min(y, rm * .55); double R0 = inner(Ro, Rv, yc, y) + .5; double[] o = off(O, t, R0); int k = r.integers(4, 7); double big = clip(rm / 24, .5, 1);
            for (int j = 0; j < k; j++) { double g = (j - (k - 1) / 2.) / k * 2.1 + r.uniform(-.1, .1), lift = r.uniform(.35, .95), L = big * r.uniform(14, 26) * (1 - .3 * Math.abs(g)), R = r.uniform(1.3, 2.3) * (.7 + .3 * big); double dt = t + Math.PI + g; I.crystal(o[0], y + j % 2, o[1], Math.cos(dt), lift, Math.sin(dt), L, R, FACE); } }
        double[] h0 = off(O, a + Math.PI, 9); for (int j = 0; j < 5; j++) { double t = r.uniform(0, TAU); I.crystal(h0[0], -11, h0[1], Math.cos(t) * .45, 1, Math.sin(t) * .45, r.uniform(17, 30), r.uniform(1.8, 2.8), FACE); } // one stands in the pool
        // ---- the fallen piece: a bowl of the same layers, lining upward, half sunk in its own shoal
        double ta = a - s * (gapA + .33); double[] f = off(O, ta, Ro + 21); double fx = f[0] + Math.cos(ta) * 9, fz = f[1] + Math.sin(ta) * 9, cy = 19, R = 24, wide = r.uniform(14, 17); for (int c = 0; c < I.n2; c++) { double l = hypot(I.X[c] - f[0], I.Z[c] - f[1]), t = Math.atan2(I.Z[c] - f[1], I.X[c] - f[0]), w = wide * (1 + .28 * I.ang(t, 1.7, 22, 2)); if (l < w + 5) for (int y = 1; y < S - 1 - (l - w > 0 ? (int) (l - w) * 2 : 0); y++) if (!I.hard(c, y)) I.set(c, y, y > S - 5 ? GRAVEL : STONE); if (l > w) continue;
            for (int y = S - 7; y < S + 16; y++) { double e = Math.sqrt(Math.pow(I.X[c] - fx, 2) + Math.pow(I.Z[c] - fz, 2) + Math.pow(y - S - cy, 2)), q = R - e; if (q >= 0 && q < 7) I.set(c, y, LAYER[(int) q]); else if (q >= 7) I.drop(c, y); } }
        // ---- the small one: sealed, with a ring of calcite where the slope cuts its shell
        double ts = tm + turn(tc - tm) * r.uniform(.45, .65); double[] g = off(O, ts, Ro + 28); for (double k = Ro + 28; k > Ro + 13 && I.at(g[0], g[1]) < 13; k--) g = off(O, ts, k); int gy = I.at(g[0], g[1]) - 7; double gx = g[0], gz = g[1]; I.sdf((x, y, z) -> Math.sqrt(Math.pow(x - gx, 2) + Math.pow(y - gy, 2) + Math.pow(z - gz, 2)) - 6.4, BASALT, gx - 8, gx + 8, gy - 8, gy + 8, gz - 8, gz + 8); I.ball(gx, gy, gz, 5.4, CALCITE); I.ball(gx, gy, gz, 4.4, AMETHYST); I.ball(gx, gy, gz, 3.2, null);
        I.tidy(200);
        // ---- cover outside
        byte[] T = new byte[I.n2]; for (int c = 0; c < I.n2; c++) T[c] = (fbm(I.X[c] / 13, I.Z[c] / 13, seed + 31, 2) > .32 ? MOSS : p.g).id; I.skin(T, Opt.o().on(STONE, ANDESITE, TUFF).depth(3).beach(SAND).bed(GRAVEL).slope(2.1).where((x, z, c) -> ro[c] > Ro - 2 && hypot(x - f[0], z - f[1]) > wide + 2 ? 1 : 0)); I.shore(p.g, SAND, GRAVEL); I.path(xz(up), 2.6, PATH); I.path(xz(crown), 2.2, PATH); I.flood();
        double[][] in = {off3(O, td, Ro + 6, 2), off3(O, td, Ro - 9.5, 2)}; I.treads(2.8, CALCITE, 5, in); double[][] led = arc(O, td, a + TAU * (s > 0 ? 1 : -1) - s * (gapA + .3), Ro - 9.5, 2); I.treads(2, CALCITE, 4, led); I.tread(Arrays.copyOf(crown, crown.length), 2.6, ANDESITE, 4); double[] ct = off(O, tc, Ro - 4); I.tread(ease(new double[][]{crown[crown.length - 1], {ct[0], ct[1], top}}), 2.6, CALCITE, 4);
        int[] fl = I.floor(); for (int c = 0; c < I.n2; c++) { double l = hypot(I.X[c] - gx, I.Z[c] - gz); if (l >= 3.6 && l < 4.7 && fl[c] >= S) I.set(c, fl[c], CALCITE); }
        // ---- light under the pool, clusters on the lining
        I.built(() -> { Rng q = I.extra; for (int i = 0, left = 22; i < 400 && left > 0; i++) { double[] o = off(O, q.uniform(0, TAU), Ro * .8 * Math.sqrt(q.random())); int c = I.cell(o[0], o[1]), y = fl[c]; if (y > S - 4 || !I.is(c, y, AMETHYST)) continue; boolean ok = true; for (int d : new int[]{1, -1, I.nx, -I.nx}) ok &= I.hard(c + d, y) && !I.is(c + d, y, GLASS_BLUE) && I.hard(c + d, y - 1); if (!ok) continue; I.lay(c, y, "purple_stained_glass", GLASS_BLUE); I.set(c, y - 1, SEA_LANTERN); left--; }
            for (int i = 0; i < 9000; i++) { int c = q.integers(I.n2); if (ro[c] > Ro) continue; int y = q.integers(S, S + 26); if (!I.is(c, y, AMETHYST) || I.blocks.containsKey(c * ny + y)) continue; int d = q.integers(5), e = d == 4 ? c : c + new int[]{1, -1, I.nx, -I.nx}[d], v = d == 4 ? y + 1 : y; if (!I.free(e, v) || I.blocks.containsKey(e * ny + v) || d == 4 && !I.free(c, y + 2)) continue; I.lay(e, v, new String[]{"amethyst_cluster", "large_amethyst_bud", "medium_amethyst_bud"}[q.integers(3)] + "[facing=" + new String[]{"east", "west", "south", "north", "up"}[d] + ",waterlogged=false]", LEAVES_PALE); } });
        // ---- life
        boolean[] no = I.grow(I.mask((x, z, c) -> t1[c] || t2[c] || ro[c] < Ro + 5 || hypot(x - gx, z - gz) < 7 || hypot(x - f[0], z - f[1]) < wide + 3), 2); I.plant(p.t, p.dens, Trees.of((x, z, c) -> !no[c] && mq[c] > 13 ? sm(-.3, .3, fbm(x / 20, z / 20, seed + 32, 2)) : 0).gap(4, 3)); I.plant("bush", .02, Trees.of((x, z, c) -> !no[c] && mq[c] > 13 ? 1 : 0).gap(3, 3)); I.talus(.02, new Mat[]{TUFF, BASALT, CALCITE}, 1.1, 2.6, (x, z, c) -> ro[c] > Ro + 5 && !t1[c] && !t2[c] ? 1 : 0, 9, -4);
        I.sweep(400); I.arrive(I.beach(bi[0], bi[1]), 6); I.loot(gx, gy - 3, gz, "secret"); I.cache("main", off(O, tc, Ro - 9), 40, CALCITE, BASALT); I.cache("side", off(O, a + Math.PI - s * .7, Ro + 24), 40, BRICK_MOSSY, ANDESITE); I.cache("side", off(M, tm + s, 16), 30, BRICK_MOSSY, GRAVEL);
        double[] far = led[led.length * 2 / 3]; I.route("to the meadow", M, 14); I.route("up to the crown", ct[0], top, ct[1], 3); I.route("through the crack to the pool", led[2][0], 2, led[2][1], 3); I.route("along the ledge", far[0], 2, far[1], 4); I.route("to the calcite ring", new double[]{gx, gz}, 7); I.secret(gx, gy - 3, gz); I.mustSail("through the split to the pool", O[0] + Math.cos(a) * 12, O[1] + Math.sin(a) * 12, 7);
        I.keep(O, Ro + 5, -16, HB + 4); I.keep(f, wide + 2, -8, 14); I.keep(new double[]{gx, gz}, 8, gy - 8, gy + 9); I.hook("fireflies", O[0], 6, O[1], 18); int gem = -1; double near = 1e9; // the glitter needs crystal with air over it
        for (int c = 0; c < I.n2; c++) if (hypot(I.X[c] - O[0], I.Z[c] - O[1]) < Ro) for (int y = S + 1; y < I.ny - 1; y++) if (I.is(c, y, AMETHYST) && I.free(c, y + 1) && hypot(I.X[c] - O[0], I.Z[c] - O[1]) + Math.abs(y - S - 6) < near) { near = hypot(I.X[c] - O[0], I.Z[c] - O[1]) + Math.abs(y - S - 6); gem = c * I.ny + y; }
        if (gem >= 0) I.hook("sparkle", I.X[gem / I.ny], gem % I.ny - S + 1, I.Z[gem / I.ny], 18); I.sweep(80); I.plot(M); I.plots(2);
        double[] ra = off(O, a, Ro + 34); I.raft(ra[0], ra[1]); I.cam(a + s * .25, 0, 26, "day", 1.2, 14); I.label(bi, "Landing"); I.label(M, "Meadow"); I.label(O, "The violet pool"); I.label(ct[0], ct[1], "The crown", (int) top); I.label(f, "Fallen piece"); I.label(gx, gz, "Secret: the sealed geode", gy);
        I.shot("the split", off(O, a, Ro + 30), 4, O, 10); I.shot("pool", off(O, a, 26), 3, off(O, a + Math.PI, Ro - 8), 11); I.shot("fallen piece", off(O, a, Ro + 16), 5, f, 4); I.shot("crown", off(O, tc, Ro - 4), top + 2, off(O, a, 10), 2); I.shot("crystals", far, 4, off(O, a + Math.PI, 20), 10); I.shot("ring", off(new double[]{gx, gz}, ts, 11), gy + 12, new double[]{gx, gz}, gy + 7); Glow.gems(I); return I;
    }
    private static double[] off3(double[] o, double t, double r, double y) { double[] q = off(o, t, r); return new double[]{q[0], q[1], y}; }
    private static double[][] arc(double[] o, double t0, double t1, double r, double y) { int k = (int) (Math.abs(t1 - t0) * r / 2); double[][] q = new double[k + 1][]; for (int i = 0; i <= k; i++) q[i] = off3(o, t0 + (t1 - t0) * i / k, r, y); return q; }
    private static double[][] xz(double[][] p) { double[][] q = new double[p.length][]; for (int i = 0; i < p.length; i++) q[i] = new double[]{p[i][0], p[i][1]}; return q; }
}
