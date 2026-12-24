package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.Big.*;

/** Dragon Mountains: horned summits round a hidden bowl with nests, a glacier that runs from it to the sea. Port of large.py dragon_mountains. */
public final class DragonMountains implements Blueprint {
    private record P(String n, String rock, Mat g, Mat g2, Mat l, Mat l2, String[] t, String[] lt, double snow, String light, Mat glow) {}
    private static final P[] PAL = {
        new P("frost", "slate", GRASS_COLD, PODZOL, GRASS_DARK, GRASS_COLD, new String[]{"pine"}, new String[]{"pine", "birch"}, 50, "cold", SOUL_FIRE),
        new P("gold", "grey", GRASS_DRY, GRASS_COLD, GRASS, GRASS_DRY, new String[]{"pine", "gold"}, new String[]{"autumn", "gold", "oak"}, 62, "sunset", LANTERN),
        new P("jade", "basalt", GRASS_DARK, MOSS, GRASS_LUSH, MOSS, new String[]{"pine", "oak"}, new String[]{"jungle", "oak"}, 70, "day", LANTERN)};

    @Override public Volume build(long seed) {
        final int n = 510; LargeKit I = new LargeKit(n, 22 + 128, seed, 22); Rng r = I.r; LargeKit.Frame Fr = I.new Frame(); P p = PAL[mod((int) seed, 3)]; I.pal = p.n;
        double[] wx = I.field((x, z, c) -> 15 * fbm(x / 55, z / 55, seed + 1, 3)), wz = I.field((x, z, c) -> 15 * fbm(x / 55, z / 55, seed + 2, 3)); Fr.wx = wx; Fr.wz = wz; double[] A = I.field((x, z, c) -> Fr.U[c] + wx[c]), B = I.field((x, z, c) -> Fr.V[c] + wz[c]), f = I.outline(A, B, 208, seed, .20, r.integers(2, 4), r.uniform(1.0, 1.2), 11).f();
        final double cx = -r.uniform(18, 38), cz = r.uniform(-14, 14), Rc = r.uniform(52, 60); double[][] gl = {{cx + 6, cz}, {cx + Rc, cz + r.uniform(-8, 8)}, {cx + Rc + 48, cz + r.choice(-1, 1) * r.uniform(18, 32)}, {150, r.uniform(-20, 20)}, {205, r.uniform(-14, 14)}}; Volume.Line lg = I.seg(A, B, gl); double[] dg = lg.d(), sg = lg.t(), gw = I.field((x, z, c) -> 17 - 5 * sg[c] + 3 * fbm(x / 20, z / 20, seed + 3, 2)); final double gz = gl[4][1];
        boolean[] land = land(I, (x, z, c) -> smin(Math.min(f[c], n / 2. - 15 - Math.max(Math.abs(x), Math.abs(z))), hypot(A[c] - 222, B[c] - gz) - 46, 8) > 0, 80); double[] d = I.gau(I.sdist(land), 1.4), rad = I.field((x, z, c) -> hypot(A[c] - cx, B[c] - cz)), th = I.field((x, z, c) -> Math.atan2(B[c] - cz, A[c] - cx));
        final int k = r.integers(6, 9); double[] ha = r.uniform(.22, .78, k); for (int i = 0; i < k; i++) ha[i] = (i + ha[i]) / k * (2 * Math.PI - 1.5) + .75; Arrays.sort(ha); double[] HH = r.uniform(86, 106, k); final int lead = r.integers(1, k - 1); HH[lead] = 119; final double fl = r.uniform(50, 56);
        // spurs radiate from every horn down to the coast, with valleys between them
        double[] spur = new double[I.n2], horn = full(I.n2, -99), lx = new double[I.n2], lz = new double[I.n2]; Near N = new Near();
        for (int i = 0; i < k; i++) {
            double a = ha[i], b = a + r.uniform(-.35, .35), len = r.uniform(95, 140), L = i == lead ? .26 : .20; double[][] pt = {{cx + Math.cos(a) * Rc, cz + Math.sin(a) * Rc}, {cx + Math.cos((a + b) / 2) * (Rc + len * .45), cz + Math.sin((a + b) / 2) * (Rc + len * .45)}, {cx + Math.cos(b) * (Rc + len), cz + Math.sin(b) * (Rc + len)}}; double[] dr = Fr.w(-Math.cos(a), -Math.sin(a));
            for (int c = 0; c < I.n2; c++) {
                seg(A[c], B[c], pt, N); double s = N.t, w = 44 - 14 * s; if (N.d < w) spur[c] = Math.max(spur[c], (HH[i] * .90 * Math.pow(1 - s, 1.25) + 7 * (1 - s)) * Math.pow(clip(1 - N.d / w, 0, 1), 1.05));
                double ox = A[c] - pt[0][0], oz = B[c] - pt[0][1], q = hypot(ox, oz); if (q > 90) continue; double hn = HH[i] + 5 - (2.15 + .6 * Math.cos(3 * Math.atan2(oz, ox) + i)) * Math.pow(q, .97) - 2.2 * fbm(I.X[c] / 7, I.Z[c] / 7, seed + 30 + i, 2); horn[c] = Math.max(horn[c], hn); if (q < 30 && hn > 58) { lx[c] = dr[0] * L; lz[c] = dr[1] * L; }
            }
        }
        double[] mt = I.field((x, z, c) -> { double e = 9; for (double a : ha) e = Math.min(e, adiff(th[c], a)); double q = (rad[c] - Rc) / 19., t = 64 + 22 * Math.cos(clip(e * k * .55, 0, Math.PI)); return Math.max(spur[c], rad[c] > Rc ? t * Math.pow(clip(1 - (rad[c] - Rc) / 118, 0, 1), 1.5) : t * Math.exp(-q * q)); });
        double[] h = I.field((x, z, c) -> { if (!land[c]) return 0; double v = 1 + 8 * sm(2, 60, d[c]) + 6 * sm(-.1, .5, fbm(x / 45, z / 45, seed + 4, 3)) * sm(6, 34, d[c]) + mt[c]; if (sg[c] < .97) v = Math.min(v, Math.max(6, 58 - 64 * clip((sg[c] - .18) / .8, 0, 1)) + Math.max(dg[c] - gw[c], 0) * 1.6); return Math.max(v, 1); });
        set(h, I.grow(h, I.field((x, z, c) -> 1.6 * Math.pow(clip(mt[c] / 90, 0, 1), .7)), full(I.n2, .048), full(I.n2, 1.7), 34, 1.7, .4, .9, 2));
        // the roost: a flat-floored bowl behind the horns, open where the ice leaves it
        I.edit(h, (v, x, z, c) -> {
            if (!land[c]) return 0; double R = rad[c]; if (R > Rc - 14) v = Math.max(v, mt[c] * .90 * sm(.05, .35, dg[c] / 60)); v = Math.min(v, 1 + d[c] * .6 + Math.pow(Math.max(d[c] - 12, 0), 1.4) * .7);
            if (R < Rc) v = v < fl + 4 ? Math.max(v, fl) : Math.min(v, fl + Math.pow(Math.max(R - (Rc - 20) - 5 * fbm(x / 16, z / 16, seed + 5, 3), 0), 1.35) * .62); if (R < Rc - 16) v = fl + 1.6 * fbm(x / 15, z / 15, seed + 6, 3) + Math.max(R - (Rc - 24), 0) * .5; return dg[c] > gw[c] + 3 ? Math.max(v, horn[c]) : v; });
        // ice: convex tongue in its trough, stepped at the falls, crevassed, calving into the bay
        boolean[] icem = I.mask((x, z, c) -> dg[c] < gw[c] && sg[c] > .10 && sg[c] < .985 && rad[c] > Rc - 26), mor = I.mask((x, z, c) -> dg[c] >= gw[c] && dg[c] < gw[c] + 7 && sg[c] > .12 && land[c] && rad[c] > Rc - 10);
        double[] gs = I.field((x, z, c) -> clip((sg[c] - .10) / .86, 0, 1)); I.edit(h, (v, x, z, c) -> { if (!land[c]) return 0; double gy = fl - 1 - (fl - 9) * Math.pow(gs[c], .85) + 1.2 * Math.sin(gs[c] * 38), q = dg[c] / gw[c]; if (icem[c]) v = gy + 2.6 * (1 - q * q); if (mor[c]) v = Math.min(Math.max(v, gy - 1), gy + 2.5 + Math.max(dg[c] - gw[c] - 3, 0) * 1.5); return Math.max(v, .8); }); set(h, I.calm(h));
        boolean[] crev = I.mask((x, z, c) -> icem[c] && Math.abs(Math.sin(gs[c] * 95 + dg[c] * .10 + 2 * fbm(x / 13, z / 13, seed + 7, 2))) < .17 && fbm(x / 12, z / 12, seed + 8, 2) > -.15); I.edit(h, (v, x, z, c) -> crev[c] ? v - 6 : v);
        double[] lk = Fr.w(cx - 12, cz + r.uniform(-9, 9)); LargeKit.River R = I.new River(); set(h, R.lake(h, lk[0], lk[1], r.uniform(12, 15), Math.rint(fl) - 1, 3, .25)); List<double[]> ns = new ArrayList<>(); int[] cand = where(I, (x, z, c) -> h[c] > 20 && h[c] < 48 && d[c] > 34 && dg[c] > 45 && rad[c] > Rc + 35); r.shuffle(cand);
        for (int i = 0; i < Math.min(4000, cand.length) && ns.size() < 4; i++) { double[] c = xz(I, cand[i]); if (ns.stream().allMatch(q -> hypot(c[0] - q[0], c[1] - q[1]) > 90)) { set(h, R.run(h, c[0], c[1], 1.2, 2.8, 1, 2, .25, 3, 11, null)); ns.add(c); } }
        // landing beside the ice front, path up the moraine into the roost; village flat in the foothills
        int sd = r.choice(-1, 1); double[] v0 = Fr.w(150, gl[3][1] + sd * 52), dw0 = Fr.w(.85, -sd * .35), dv = unit(dw0[0], dw0[1]), s0 = I.shore(h, v0[0], v0[1], dv[0], dv[1], 1, 300), q0 = v(s0[0] - dv[0] * 9, s0[1] - dv[1] * 9); set(h, I.pad(h, q0[0], q0[1], 12, 2.7, 9)); double[] w0 = Fr.w(gl[2][0] + 30, gl[2][1] + sd * 27), w1 = Fr.w(gl[1][0] + 16, gl[1][1] + sd * 25), ent = Fr.w(cx + Rc - 24, cz + sd * 19);
        double[] fd = I.edt((x, z, c) -> rad[c] < Rc - 9 && h[c] < fl + 4 && R.D[c] > 3 && !icem[c] && land[c]); I.edit(fd, (v, x, z, c) -> v - .02 * rad[c]); double[] nest = mid(I, argmax(fd)); LargeKit.Trail tr = I.trail(h, new double[][]{q0, w0, w1, ent, nest}, 3, 2.6, 11, .8, I.field((x, z, c) -> (icem[c] ? 8 : 0) + (R.D[c] < 2 ? 30 : 0)), 1.6); double[] td = tr.d(); I.edit(h, (v, x, z, c) -> R.D[c] > 1 ? tr.h()[c] : v);
        cand = where(I, (x, z, c) -> d[c] > 30 && h[c] < 20 && R.D[c] > 30 && dg[c] > 50); double[] vp = cand.length > 0 ? xz(I, cand[r.integers(cand.length)]) : v(140, 0), pv = I.pad(h, vp[0], vp[1], 24, clip(at(I, I.gau(h, 6), vp), 5, 14), 12); I.edit(h, (v, x, z, c) -> R.D[c] > 7 ? pv[c] : v);
        boolean[] wat = I.mask((x, z, c) -> h[c] <= 0 && R.W[c] < -90); double[] dw = I.edt(wat), sb = I.seabed(I.field((x, z, c) -> -dw[c]), 20, 14); I.edit(h, (v, x, z, c) -> wat[c] ? sb[c] : v); I.build(h, p.rock, new LargeKit.Rock().amp(3.2).lean(I.gau(lx, 2), I.gau(lz, 2)).river(R).trails(td, I.field((x, z, c) -> icem[c] ? 0 : 99)).dip(.09).start(1.3, 2.5));
        // secret: a tunnel from the outer face through the rim to a hoard chamber behind the lead horn
        double a = ha[lead] + .5 * Math.PI / k; double[] os = {-22, -8, 4, 18, 34, 52}, oy = {2, 3, 3, 1, -6, -14}; double[][] ps = new double[6][]; for (int q = 0; q < 6; q++) { double[] w = Fr.w(cx + Math.cos(a + q * .05) * (Rc + os[q]), cz + Math.sin(a + q * .05) * (Rc + os[q])); ps[q] = v(w[0], fl + oy[q], w[1]); } I.tube(ps, v(3, 3, 8, 3, 2.6, 3), null); double sx = ps[2][0], sz = ps[2][2]; I.tidy();
        boolean[] low = I.mask((x, z, c) -> h[c] + 6 * fbm(x / 20, z / 20, seed + 9, 3) < 26); byte[] T = I.two(p.l, p.l2, 18, .12, 1), T2 = I.two(p.g, p.g2, 22, .12, 0), T3 = I.two(p.g, p.g2, 9, .12, 0); for (int c = 0; c < I.n2; c++) if (rad[c] < Rc - 14) T[c] = fbm(I.X[c] / 12, I.Z[c] / 12, seed + 10, 3) > .05 ? SNOW.id : T3[c]; else if (!low[c]) T[c] = T2[c];
        I.dress(T, new LargeKit.Dress().river(R).trails(td).snow(p.snow).beach(GRAVEL).cliff(1.3).ledge(p.rock.equals("slate") ? SNOW : MOSS));
        for (int c = 0; c < I.n2; c++) if (icem[c] && land[c] && I.f[c] > I.sea - 3) { boolean top = fbm(I.X[c] / 9, I.Z[c] / 9, seed + 11, 2) > -.05; for (int q = 0; q < 9; q++) I.set(c, I.f[c] - q, crev[c] || q >= 4 ? BLUE_ICE : q == 0 && top ? SNOW : PACKED_ICE); }
        I.layWater(R, true); int nb = r.integers(9, 15); for (int i = 0; i < nb; i++) { double[] c = Fr.w(r.uniform(196, 236), gz + r.uniform(-34, 34)); double q = r.uniform(1.5, 5); if (at(I, h, c) < -3) { double y = r.uniform(-1, .5); I.ball(c[0], y, c[1], q, PACKED_ICE, q * r.uniform(.6, 1.1)); I.ball(c[0] + 1, q * .45, c[1], q * .7, SNOW, q * .35); } }
        // nests, bones, perches, hoard
        I.clear(vp[0], vp[1], 20); I.clear(q0[0], q0[1], 10); I.edit(fd, (v, x, z, c) -> td[c] > 4 || hypot(x - nest[0], z - nest[1]) < 8 ? v : 0); double[] at = nest;
        for (int i = 0; i < 3; i++) { if (i > 0) { double[] o = at; I.edit(fd, (v, x, z, c) -> hypot(x - o[0], z - o[1]) < 15 ? 0 : v); int j = argmax(fd); if (fd[j] < 4) break; at = mid(I, j); } double[] c = at; int y = I.at(c[0], c[1]), id = i; double q = i == 0 ? 6 : 4.2; I.built(() -> { I.cyl(c[0], y - 1, y + 1, c[1], q, LOG_DARK, q + 1.4); I.ball(c[0], y + 2.6, c[1], q - .8, null, 2.4); for (double e : id == 0 ? v(0, 2.1, 4.2) : v(0, 3)) I.ball(c[0] + Math.cos(e) * 1.9, y + 1.6, c[1] + Math.sin(e) * 1.9, 1.35, id == 0 ? OBSIDIAN : BONE, 1.8); }); }
        double[] b0 = Fr.w(cx + Rc - 30, cz - sd * 20), bd = Fr.w(.75, sd * .4); I.built(() -> {
            for (int i = 0; i < 9; i++) { double x = b0[0] + bd[0] * (i * 2.6 - 10), z = b0[1] + bd[1] * (i * 2.6 - 10); int y = I.at(x, z); I.ball(x, y + .6, z, 1.3, BONE, 1.); if (i > 1 && i < 8) for (int s = -1; s < 2; s += 2) { double nx = -bd[1] * s, nz = bd[0] * s; I.tube(new double[][]{{x, y + 1, z}, {x + nx * 3.4, y + 4, z + nz * 3.4}, {x + nx * 2.2, y + 7, z + nz * 2.2}}, .6, BONE); } }
            double x = b0[0] + bd[0] * 15, z = b0[1] + bd[1] * 15; I.ball(x, I.at(x, z) + 1.2, z, 2.6, BONE, 1.9); I.ball(sx, fl - 2.5, sz, 5, GOLD, 2.4); }); I.litChest(sx, (int) fl, sz, "secret");
        double[] e = I.pier(q0[0], q0[1], dv[0], dv[1], 16, 4); I.raft(e[0] + dv[0] * 8, e[1] + dv[1] * 8); I.hut(q0[0] - dv[0] * 4, q0[1] - dv[1] * 4, 7, 9, PLANKS_DARK, LOG_DARK, BRICK, false); I.cairn(w0[0], w0[1], 1); I.tower(ent[0], ent[1], 2.6, 6, BRICK_DEEP, p.glow, .1, null);
        boolean[] fr = I.mask((x, z, c) -> dg[c] > gw[c] + 4 && rad[c] > Rc + 8); I.woods(p.lt, .045, LargeKit.t().where((x, z, c) -> low[c] && fr[c] ? sm(-.35, .05, fbm(x / 30, z / 30, seed + 20, 3)) : 0).gap(4).lo(3).slope(1.1)); I.woods(p.t, .045, LargeKit.t().where((x, z, c) -> !low[c] && fr[c] ? sm(-.3, .1, fbm(x / 30, z / 30, seed + 21, 3)) : 0).hi((int) p.snow + 6).slope(1.3), 24, 0);
        I.woods("bush", .005, LargeKit.t().where(fr).gap(1).slope(1.3).hi(40)); I.reef(.008, false); I.boulders(30, I.mask((x, z, c) -> mor[c] && h[c] > 4), new Mat[]{(Mat) LargeKit.ROCK.get(p.rock)[0]}, 1., 2.4);
        double[] gm = Fr.w(gl[2][0], gl[2][1]); I.label(e[0], e[1], "Landing: beside the ice front"); I.label(w0[0], w0[1], "Moraine path"); I.label(gm[0], gm[1], "Glacier and crevasses"); I.label(nest[0], nest[1], "Payoff: great nest in the roost"); I.label(lk[0], lk[1], "Meltwater tarn"); I.label(sx, sz, "Secret: hoard behind the rim", (int) fl); I.label(vp[0], vp[1], "Foothill flat for structures");
        I.view(Fr.yaw(r.uniform(-24, 24)), 32, p.light, .95);
        return I;
    }
    private static double[] mid(LargeKit I, int c) { return v(I.X[c], I.Z[c]); }
}
