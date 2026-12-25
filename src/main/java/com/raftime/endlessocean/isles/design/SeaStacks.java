package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Sea Stacks: the remnants of one headland, a ledge stair up the tallest, a rope bridge, an arch to sail through. Port of small.py sea_stacks. */
public final class SeaStacks implements Blueprint {
    private record P(String n, Mat[] b, Mat gr, String[] tr, Mat[] fl, String light, double temp, double humid) {}
    private static final P[] PAL = {
        new P("grey sandstone and heather", new Mat[]{STONE, ANDESITE, STONE, TUFF}, GRASS_LUSH, new String[]{"pine", "bush"}, new Mat[]{FLOWERS, FLOWERS}, "day", -.25, .2),
        new P("white chalk", new Mat[]{CALCITE, CALCITE, TERRACOTTA_WHITE, CALCITE, ANDESITE}, GRASS, new String[]{"oak", "bush"}, new Mat[]{FLOWERS}, "day", .05, 0),
        new P("red desert rock, sunset", new Mat[]{TERRACOTTA, TERRACOTTA_ORANGE, TERRACOTTA_WHITE, TERRACOTTA, TERRACOTTA_BROWN}, GRASS_DRY, new String[]{"acacia", "bush"}, new Mat[]{WHEAT}, "sunset", .38, -.6),
        new P("black basalt, storm", new Mat[]{BASALT, DEEPSLATE, BASALT, TUFF}, MOSS, new String[]{"dead", "bush"}, new Mat[]{LEAVES_PALE}, "storm", -.3, -.5)};
    /** A stack in local axes: centre, radius, height; x, z, lx, lz = its foot in the world and how it leans per block of height. */
    private static final class Stack { final double a, b, R, H; double x, z, lx, lz; Stack(double a, double b, double R, double H) { this.a = a; this.b = b; this.R = R; this.H = H; } double cx(double y) { return x + lx * Math.max(y, 0); } double cz(double y) { return z + lz * Math.max(y, 0); } }

    @Override public Volume build(long seed) {
        final int n = 150, ny = 140; SmallKit I = new SmallKit(n, ny, seed, 26); Rng r = I.r; P p = PAL[mod((int) seed - 1, 4)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; double[] U = I.U, W = I.W; final long sd = seed * 13; final int S = I.sea;
        // the stacks are what is left of one headland: a bent line of remnants, tallest inland
        double Hm = r.uniform(60, 82); int k = r.integers(6, 9); double bend = r.uniform(-.0045, .0045); int side = r.random() < .5 ? 1 : -1; List<Stack> st = new ArrayList<>(); st.add(new Stack(side * -23, -6, r.uniform(15, 18), Hm));
        st.add(new Stack(side * 17, r.uniform(-6, 4), r.uniform(10.5, 12.5), Hm * r.uniform(.86, .94))); double au = side * 46, aw = r.uniform(-4, 8), aH = r.uniform(25, 33);
        for (int i = 0; i < k - 2; i++) for (int e = 0; e < 60; e++) {
            double a = side * r.uniform(-60, 40), b = r.uniform(-34, 40) + bend * a * a, R = r.uniform(4.5, 9.5); boolean ok = true; for (Stack q : st) if (!(hypot(a - q.a, b - q.b) > R + q.R + r.uniform(5, 9))) { ok = false; break; }
            if (ok && hypot(a - au, b - aw) > R + 23 && hypot(a, b) < n * .43 && !(b > 4 && Math.abs(a + side * 23) < R + 9)) { st.add(new Stack(a, b, R, (14 + R * 3.3) * r.uniform(.7, 1.35))); break; }
        }
        // wave-cut platform and seabed
        double[] h = I.field((x, z, c) -> { double d = hypot((U[c] - au) / 1.7, W[c] - aw) - 7; for (Stack q : st) d = Math.min(d, hypot(U[c] - q.a, W[c] - q.b) - q.R); d += 4 * fbm(U[c] / 11, W[c] / 11, sd, 3); return -1.4 - 1.9 * sm(0, 5, d) - 3 * sm(4, 10, d) - 11 * sm(9, 24, d) + 1.2 * fbm(U[c] / 7, W[c] / 7, sd + 2, 2); });
        I.shelf(h, .80, .96); I.ground(h); double[] band = new double[ny]; Rng g = new Rng(seed + 5); for (int y = 0; y < ny; ) { int t = g.integers(3, 8); double v = g.choice(-1.6, -.7, 0, .5, 1.3); for (int e = y; e < Math.min(ny, y + t); e++) band[e] = v; y += t; } for (int y = S - 3; y < S + 5; y++) band[y] = 0;
        for (int i = 0; i < st.size(); i++) { double ex = r.uniform(1, 1.22), rot = r.uniform(0, 3.1); body(I, st.get(i), ex, rot, .16, i, band, sd); }
        // the arch: a thin fin of the old headland with its heart punched out, long axis across the view
        double aa = Math.toRadians(I.ang) + r.uniform(-.2, .2); Stack arch = new Stack(au, aw, 8.5, aH); body(I, arch, 2.05, aa, .10, 40, band, sd); double ax = arch.x, az = arch.z, ca = Math.cos(aa), sa = Math.sin(aa), hw = r.uniform(8.5, 10.5), hh = aH * r.uniform(.56, .64), sh = r.uniform(-2, 2);
        I.sdf((x, y, z) -> hypot(((x - ax) * ca + (z - az) * sa - sh) / (hw * (1 - .12 * Math.sin(y / 5))), Math.max(y + 1, 0) / hh) - 1 + .08 * (vn(x / 3 + y / 4, z / 3, sd + 3) - .5), null, ax - 30, ax + 30, -3, hh + 4, az - 30, az + 30);
        // a stair of ledges winding up the main stack (3 wide, 4 high, one step per ~2 blocks)
        Stack A = st.get(0), B = st.get(1); double a = A.a, b = A.b, R = A.R, H = A.H, toward = Math.atan2(I.w(0, 1)[1], I.w(0, 1)[0]); int sp = r.random() < .5 ? -1 : 1; double turns = (H - 4) / (2 * Math.PI * R * .95) / .62; double[] pa = arange(0, turns * TAU, .5 / R), es = arange(R * .45, R * 1.7, .5), E = new double[pa.length]; int m = pa.length;
        for (int i = 0; i < m; i++) { int y = (int) Math.rint(rise(pa[i], H, turns)); double th = toward + sp * (pa[i] + .2); E[i] = Double.NaN; for (double e : es) if (I.is(I.cell(A.cx(y) + Math.cos(th) * e, A.cz(y) + Math.sin(th) * e), Math.min(y + S + 1, ny - 1), STONE)) E[i] = e; }
        E = steady(E, R * 1.35); List<double[]> steps = new ArrayList<>(); for (int i = 0; i < m; i++) steps.add(new double[]{pa[i], rise(pa[i], H, turns), E[i]}); double last = pa[m - 1]; for (double q : arange(0, R * .75, .5)) steps.add(new double[]{last, rise(last, H, turns) + q * .9, E[m - 1] - q}); // last steps climb inward onto the summit
        // where the stack narrows the same turn is a shorter way: then share the height out along the way instead of by angle
        double[] far0 = new double[steps.size()]; boolean steep = false; for (int i = 1; i < far0.length; i++) { double[] s = steps.get(i), q = steps.get(i - 1); double run = Math.max(hypot((s[0] - q[0]) * (s[2] - 1.4), s[2] - q[2]), .02); far0[i] = far0[i - 1] + run; int j = Math.max(0, i - 8); steep |= i < m && i > 8 && s[1] - steps.get(j)[1] > .85 * (far0[i] - far0[j]); }
        if (steep) { double top = steps.get(far0.length - 1)[1]; for (int i = 0; i < far0.length; i++) steps.get(i)[1] = 2 + (top - 2) * far0[i] / far0[far0.length - 1]; }
        int[] f0 = I.floor(); List<int[]> cut = new ArrayList<>(), lay = new ArrayList<>();
        for (double[] s : steps) {
            int y = (int) Math.rint(s[1]); double th = toward + sp * (s[0] + .2), cx = A.cx(y), cz = A.cz(y), dx = Math.cos(th), dz = Math.sin(th), e = s[2]; boolean in = s[0] == last; if (in && f0[I.cell(cx + dx * e, cz + dz * e)] - S + 1 <= y) break;
            for (double q : in ? arange(-1.2, 1.3, .5) : new double[]{0}) { for (double o : arange(-3.2, 3, .5)) cut.add(new int[]{I.cell(cx + dx * (e + o) - dz * q, cz + dz * (e + o) + dx * q), y + S}); for (double o : arange(-3.7, .6, .5)) lay.add(new int[]{I.cell(cx + dx * (e + o) - dz * q, cz + dz * (e + o) + dx * q), y + S}); }
        }
        for (int[] q : cut) if (q[1] + 5 < ny) for (int y = 0; y < 5; y++) I.set(q[0], q[1] + y, AIR);
        for (int[] q : lay) { for (int y = q[1] - 3; y < q[1]; y++) if (I.get(q[0], y) == 0) I.set(q[0], y, STONE); I.set(q[0], q[1] - 1, GRAVEL); }
        // the same way once more as one clean line, half a turn at a time, so that no step is higher than a block
        List<double[]> way = new ArrayList<>(); for (double[] s : steps) { double th = toward + sp * (s[0] + .2), cx = A.cx(s[1]), cz = A.cz(s[1]), dx = Math.cos(th), dz = Math.sin(th), e = s[2] - 1.4; way.add(new double[]{cx + dx * e, s[1], cz + dz * e}); if (s[0] == last && f0[I.cell(cx + dx * e, cz + dz * e)] - S + 1 <= s[1]) break; }
        int half = (int) (Math.PI / (.5 / R)); for (int i = 0; i < way.size() - 1; i += half) Small.climb(I, way.subList(i, Math.min(way.size(), i + half + 1)).toArray(new double[0][]), 1.9, 5, 4, GRAVEL, STONE);
        // rock falls at the feet, and the lee landing: a shingle spit reaching the stair foot
        List<Stack> feet = new ArrayList<>(st); feet.add(new Stack(au, aw, 15, 20)); for (Stack s : feet) for (int i = 0; i < (int) (s.R * .8); i++) { double q = r.uniform(0, TAU), e = s.R * r.uniform(.95, 1.35) + 1; double[] o = I.w(s.a + e * Math.cos(q), s.b + e * Math.sin(q)); I.rock(o[0], r.uniform(-2.5, .3), o[1], r.uniform(1.2, 3.1), STONE); }
        I.sdf((x, y, z) -> Math.max(Math.abs((x - ax) * ca + (z - az) * sa - sh) - hw * .72 - .12 * y, Math.abs(-(x - ax) * sa + (z - az) * ca) - 15), null, ax - 30, ax + 30, -4, 3, az - 30, az + 30);
        I.sdf((x, y, z) -> Math.max(Math.abs((x - ax) * ca + (z - az) * sa - sh) - 6.5 + .7 * vn(x / 3 + y / 4, z / 3, sd + 77), Math.abs(-(x - ax) * sa + (z - az) * ca) - 26), null, ax - 30, ax + 30, -4, 9, az - 30, az + 30); // keel and mast room for a raft
        for (int c = 0; c < I.n2; c++) { // a dredged lane on both sides of it, and no foot of a stack running into the edge of the grid
            double u = Math.abs((I.X[c] - ax) * ca + (I.Z[c] - az) * sa - sh), v = Math.abs(-(I.X[c] - ax) * sa + (I.Z[c] - az) * ca), over = Math.max(Math.abs(I.X[c]), Math.abs(I.Z[c])) - (n / 2 - 5); int t = I.floor(c);
            if (u < 7.3 + 1.2 * fbm(I.X[c] / 5, I.Z[c] / 5, sd + 78, 2) && v < 52 && t < S + 5) for (int y = S - 4; y <= t; y++) I.set(c, y, AIR); if (over > 0) for (int y = (int) (S - 4 - over * 2); y < ny; y++) I.set(c, y, AIR);
        }
        I.strata(p.b, 3, 5);
        for (int c = 0; c < I.n2; c++) { double d = hypot((U[c] - a) / 1.4, W[c] - (b + R + 5)) + 2.2 * fbm(U[c] / 6, W[c] / 6, sd + 20, 2); if (d >= 21) continue; int t = (int) clip(3.4 - d * .42, -9, 2) + S; for (int y = 0; y < t; y++) if (I.get(c, y) == 0) I.set(c, y, STONE); if (I.get(c, t) == 0 && I.is(c, t - 1, STONE)) I.set(c, t - 1, GRAVEL); }
        // from the shingle onto the first step, clear of fallen rock
        double[][] start = new double[Math.min(way.size(), (int) (2.4 * R)) + 1][]; double[] w0 = way.get(0); double ox = w0[0] - A.cx(0), oz = w0[2] - A.cz(0), ol = hypot(ox, oz); start[0] = new double[]{w0[0] + ox / ol * 8, 1, w0[2] + oz / ol * 8}; for (int i = 1; i < start.length; i++) start[i] = way.get(i - 1); Small.climb(I, start, 1.9, 5, 3, GRAVEL, p.b[0]);
        Mat[] on = Arrays.copyOf(p.b, p.b.length + 1); on[p.b.length] = STONE; int[] f1 = I.floor(); I.skin(p.gr, Opt.o().depth(2).where((x, z, c) -> f1[c] - S + 1 > 7 ? 1 : 0).on(on).beach(null).slope(1.5).bed(null)); I.skin(GRAVEL, Opt.o().under(GRAVEL).depth(2).where((x, z, c) -> f1[c] < S ? 1 : 0).on(on).beach(null).slope(1.6).bed(GRAVEL));
        // guano streaks, nests, vines on the ledges
        int[] f = I.floor(); double[] rel = I.relief(f, 3), rnd = r.random(I.n2); Mat guano = p.b[0] == CALCITE ? MOSS : BONE; for (int c = 0; c < I.n2; c++) if (rel[c] > 6 && f[c] - S + 1 > 9 && rnd[c] < .10) { int q = r.integers(2, 6); for (int y = f[c]; y > f[c] - q; y--) if (Mat.kind(I.get(c, y)) == 1 && r.random() < .8) I.set(c, y, guano); }
        double[] rn2 = r.random(I.n2); int nests = 0; for (int c = 0; c < I.n2 && nests < 9; c++) if (rel[c] <= 1 && f[c] - S + 1 > 12 && rn2[c] < .02) { nests++; for (int i = -1; i < 2; i++) for (int j = -1; j < 2; j++) I.put(I.X[c] + i, f[c] - S + 1, I.Z[c] + j, i != 0 || j != 0 ? WHEAT : BONE, false); }
        // sea cave bored into the back of the main stack: the hidden thing
        double[] bk = I.w(a, b - R - 6), md = I.w(a, b); I.tube(new double[][]{{bk[0], 1, bk[1]}, {(bk[0] + md[0]) / 2, 2, (bk[1] + md[1]) / 2}, {md[0], 3, md[1]}}, new double[]{3.6, 3.2, 4.4}, null); I.put(md[0], -1, md[1], AMETHYST);
        for (int i = 0; i < 22; i++) { double q = r.uniform(0, TAU), e = r.uniform(3.6, 4.8), y = r.uniform(1, 7); I.put(md[0] + e * Math.cos(q), y, md[1] + e * Math.sin(q), AMETHYST); }
        I.flood();
        // rope bridge between the two tallest tops
        double xa = A.cx(A.H), za = A.cz(A.H), xb = B.cx(B.H), zb = B.cz(B.H), L = hypot(xb - xa, zb - za), dx = (xb - xa) / L, dz = (zb - za) / L, ea = L * .35, eb = L * .3;
        for (double e : arange(3, L, .5)) if (I.at(xa + dx * e, za + dz * e) < A.H - 9) { ea = e; break; } for (double e : arange(3, L, .5)) if (I.at(xb - dx * e, zb - dz * e) < B.H - 7) { eb = e; break; }
        double px = xa + dx * (ea - 1.5), pz = za + dz * (ea - 1.5), qx = xb - dx * (eb - 1.5), qz = zb - dz * (eb - 1.5); int ya = I.at(px, pz), yb = I.at(qx, qz), N = (int) (hypot(qx - px, qz - pz) * 2) + 1; double gap = N / 2.; if (Math.abs(yb - ya) > .8 * gap) { if (ya > yb) ya = yb + (int) (.8 * gap); else yb = ya + (int) (.8 * gap); } double sag = clip((.95 * gap - Math.abs(yb - ya)) / 4, 0, 1.5 + .07 * N);
        // a worn way from each summit down to its end of the bridge
        int hi = summit(I, xa, za, A.R * .55), far = summit(I, xb, zb, B.R * .55); lead(I, hi, px - dx, ya, pz - dz); lead(I, far, qx + dx, yb, qz + dz);
        for (int i = 0; i <= N; i++) {
            double t = i / (double) N, x = px + (qx - px) * t, z = pz + (qz - pz) * t; int y = (int) Math.rint(ya - 1 + (yb - ya) * t - sag * 4 * t * (1 - t)); for (double o = -1; o < 1.1; o += .5) I.put(x - dz * o, y, z + dx * o, i / 2 % 5 != 0 ? PLANKS : PLANKS_DARK);
            for (double o = -1.7; o < 2; o += 3.4) { if (i % 2 == 0) I.put(x - dz * o, y + 2, z + dx * o, LOG, false); if (i % 8 == 0) I.put(x - dz * o, y + 1, z + dx * o, LOG, false); }
        }
        for (double[] q : new double[][]{{px, ya, pz}, {qx, yb, qz}}) for (int o = -2; o < 3; o += 4) { for (int e = -1; e < 4; e++) I.put(q[0] - dz * o, q[1] + e, q[2] + dx * o, LOG_DARK); I.put(q[0] - dz * o, q[1] + 4, q[2] + dx * o, LANTERN); }
        I.plant(p.tr, .05, Opt.o().size(.7, 1).lo(12).flat(3).gap(3).on(p.gr)); I.scatter(p.fl, .07, Opt.o().lo(12).on(p.gr)); I.scatter(KELP, .05, Opt.o().sea().height(2, 6)); Small.trim(I);
        // ivy hanging from the grassy brows
        // rewards: the high look-out, the far end of the bridge, the crystal cave
        Small.chest(I, hi, "main"); Small.chest(I, far, "side"); I.chest(md[0], 0, md[1], "secret"); I.secret(md[0], 0, md[1]);
        int[] f3 = I.floor(), tp = I.surf(f3); double[] re = I.relief(f3, 3), rn3 = r.random(I.n2); int[][] D = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};
        for (int c = 0; c < I.n2; c++) if (re[c] > 6 && tp[c] == p.gr.id && rn3[c] < .3) for (int[] d : D) { int i = c / n + d[0], j = c % n + d[1]; if (i < 0 || j < 0 || i >= n || j >= n) continue; int e = i * n + j; if (f3[e] < f3[c] - 5) { for (int y = f3[c] - r.integers(2, 8); y <= f3[c]; y++) if (I.get(e, y) == 0) I.set(e, y, VINE); break; } }
        double[] ra = I.w(a + 2, b + R + 22); I.raft(ra[0], ra[1]);
        I.lab(a, b + R + 7, "Landing: shingle in the lee"); I.lab(a - side * R, b + 3, "Ledge stair winds up", 20); I.lab(a, b, "High lookout"); I.lab((A.a + B.a) / 2 + side * 4, (A.b + B.b) / 2, "Rope bridge", (int) B.H); I.lab(au, aw, "Sea arch: sail through");
        double[] l0 = I.w(a, b + R + 8); int[] fl = I.floor(); int lc = Small.best(I, (x, z, c) -> fl[c] >= S && fl[c] < S + 2 && Mat.kind(I.get(c, fl[c])) == 1, (x, z, c) -> hypot(x - l0[0], z - l0[1])); double[] ld = {I.X[lc], I.Z[lc]}; I.landing(ld[0], ld[1], 7); I.label(md[0], md[1], "Secret: crystal sea cave", 2); double[] ar = I.w(au, aw); I.protect(Math.min(px, qx) - 3, Math.min(ya, yb) - sag - 3, Math.min(pz, qz) - 3, Math.max(px, qx) + 3, Math.max(ya, yb) + 6, Math.max(pz, qz) + 3);
        I.mustWalk("stair to the look-out", ld[0], ld[1], I.X[hi], I.Z[hi], 3); I.mustWalk("over the bridge", ld[0], ld[1], I.X[far], I.Z[far], 3); I.mustWalk("sea cave", ld[0], ld[1], md[0], 0, md[1], 3); I.mustSail("lee landing", ra[0], ra[1], 8); I.mustSail("under the arch", ar[0], ar[1], 6);
        I.yaw = I.ang + side * r.uniform(4, 14); I.pitch = 24; I.light = p.light; I.zoom = .88; double[] at = I.w(side * 6, 0); I.atX = at[0]; I.atY = Hm * .47; I.atZ = at[1]; return I;
    }
    private static void lead(SmallKit I, int c, double x, int y, double z) { int t = I.floor(c) + 1 - I.sea; double L = hypot(I.X[c] - x, I.Z[c] - z), d = Math.max(L, Math.abs(t - y) * 1.15), k = L / Math.max(d, .1); if (L < 1) return; Small.climb(I, new double[][]{{I.X[c], y + (t - y) * k, I.Z[c]}, {x, y, z}}, 1.3, 4, 3, PATH, STONE); }
    /** Highest level spot near a point: chest ground on top of a stack. */
    private static int summit(SmallKit I, double x, double z, double r) { int[] f = I.floor(); double[] re = I.relief(f, 3); return Small.best(I, (X, Z, c) -> hypot(X - x, Z - z) < r, (X, Z, c) -> re[c] * 3 + hypot(X - x, Z - z)); }
    private static double rise(double t, double H, double turns) { return 2 + (H - 3) * t / (turns * TAU); }
    /** One remnant: rounded buttresses split by sharp gullies, hard and soft beds, a wave notch at the foot. */
    private static void body(SmallKit I, Stack q, double ex, double rot, double tap, int k, double[] band, long sd) {
        Rng r = I.r; double[] o = I.w(q.a, q.b), l = r.uniform(-.05, .05, 2), p = r.uniform(0, TAU, 4), tilt = r.uniform(-.16, .16, 2); int nf = r.integers(4, 7); q.x = o[0]; q.z = o[1]; q.lx = l[0]; q.lz = l[1]; double ca = Math.cos(rot), sa = Math.sin(rot), R = q.R, H = q.H, m = R * ex * 1.6 + 6; int ny = I.ny, S = I.sea;
        I.sdf((X, Y, Z) -> {
            double x = X - q.x - q.lx * Math.max(Y, 0), z = Z - q.z - q.lz * Math.max(Y, 0), top = H + tilt[0] * x + tilt[1] * z + 2.4 * (vn(X / 7, Z / 7, sd + 9 + k) - .5) * 2; if (Y >= top) return 1;
            double u = (x * ca + z * sa) / ex, v = -x * sa + z * ca, d = hypot(u, v), th = Math.atan2(v, u), t = clip(Y / H, 0, 1), col = Math.abs(Math.sin(th * nf / 2 + p[0] + .5 * Math.sin(Y / 19 + p[2]))), n1 = (Y - 2.2) / 2.6, n2 = (Y + 3) / 2.5;
            double rr = R * (1 - tap * t + .10 * Math.sin(2 * th + p[1]) + .05 * Math.sin(3 * th + p[3])) + R * .17 * (Math.pow(col, .55) - .75) * (1.2 - .4 * t) + band[clip((int) (Y + S), 0, ny - 1)] * (.45 + R * .045);
            return d - (rr - (2.6 + R * .1) * Math.exp(-n1 * n1) + 2.2 * Math.exp(-n2 * n2) + 1.1 * (vn(X / 3.3 + Y * .21, Z / 3.3 - Y * .17, sd + k) - .5) * 2); }, STONE, q.x - m, q.x + m, -18, H + 8, q.z - m, q.z + m);
    }
    /** Fills gaps with the median, caps, then a running median and mean of nine. */
    private static double[] steady(double[] e, double cap) {
        int n = e.length; double[] s = Arrays.stream(e).filter(v -> v == v).sorted().toArray(); double md = s.length == 0 ? cap / 1.35 : (s[(s.length - 1) / 2] + s[s.length / 2]) / 2; double[] o = new double[n], w = new double[9];
        for (int i = 0; i < n; i++) { for (int k = -4; k < 5; k++) { int j = i + k; while (j < 0 || j >= n) j = j < 0 ? -j - 1 : 2 * n - 1 - j; w[k + 4] = Math.min(e[j] == e[j] ? e[j] : md, cap); } Arrays.sort(w); o[i] = w[4]; } return uniform1(o, 9);
    }
}
