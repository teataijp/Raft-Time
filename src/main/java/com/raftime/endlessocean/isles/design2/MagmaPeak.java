package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.DELTA;

/**
 * 120 Magma Peak. A broken summit holds a lake of lava that spills through one notch and down to the sea on the far side, where it pushes ships away. On the near side lie ash flats, a quiet
 * harbour and a small flank cone. Switchbacks climb behind the buttresses to the lip; a drained tube winds down inside the mountain to a ledge beside the falls.
 */
public final class MagmaPeak implements Blueprint {
    private static final String PLAN = "55.4455 38.34425364554634 26.76 23.2736 x1.2837";
    private static final int S = HellKit.SEA, FLAT = 6;
    private static final class Kit extends HellKit { Kit(long seed) { super(312, seed); } }
    private record Slag(String n, Mat a, Mat b, Mat c, Mat ash) {}
    private static final Slag[] SLAG = {new Slag("black slag", BLACKSTONE, BASALT, DEEPSLATE, TUFF), new Slag("red cinder", NETHERRACK, BLACKSTONE, BASALT, TERRACOTTA_BROWN), new Slag("grey slag", BASALT, DEEPSLATE, BLACKSTONE, ANDESITE)};

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; Slag A = SLAG[r.integers(0, 3)]; I.pal = A.n; I.plan(PLAN, 260, "36"); int s = r.random() < .5 ? -1 : 1; final double x0 = -s * r.uniform(4, 12), z0 = -26, cr = r.uniform(15, 18), rim = r.uniform(63, 71), lake = Math.floor(rim - 11), act = Math.PI - s * r.uniform(.25, .95);
        // bearing 0 is south, toward the harbour; the notch and its falls lie on the far side
        double[] w1 = I.noise(30, seed + 21, 3), w2 = I.noise(30, seed + 22, 3), R = I.field((x, z, c) -> hypot(x - x0 + 5 * w1[c], z - z0 + 5 * w2[c])), P = I.field((x, z, c) -> Math.atan2(x - x0 + 5 * w1[c], z - z0 + 5 * w2[c])), D = I.field((x, z, c) -> adiff(P[c], act)); int nb = r.integers(4, 7); double ph = r.uniform(0, TAU), shelfA = s * r.uniform(1.1, 1.7);
        double[] h = I.field((x, z, c) -> {
            double q = I.coast[c], t = clip(R[c] / (84 + 8 * w1[c]), 0, 1.3), butt = Math.pow(.5 + .5 * Math.cos(P[c] * nb + ph + 1.3 * w2[c]), 2) * sm(.12, .4, t) * sm(1, .6, t), v = q > 0 ? 2.5 + 3 * sm(0, 1, q) + 1.2 * fbm(x / 13, z / 13, seed + 5, 3) : -2 - 13 * sm(0, -.5, q);
            double cone = 4 + (rim + 7) * Math.pow(Math.max(0, 1 - t), 1.55) + 11 * butt - 5 * sm(.35, .9, ridge(P[c] * 2.6 + 9, R[c] / 70, seed + 6, 2)) * sm(.15, .4, t); if (t < 1) v = Math.max(v, cone);
            // an old bench on one flank, where the mountain slipped
            double b = adiff(P[c], shelfA); if (b < .55 && t > .35 && t < .8) v = Math.min(v, Math.max(cone * .5, 20 - 16 * (t - .35) + 5 * w2[c]) + 60 * sm(.35, .55, b)); return v; });
        I.edit(h, (v, x, z, c) -> { double lip = R[c] - cr; if (lip > 12) return v; double a = P[c], hc = rim + 5 * Math.sin(a * 2 + ph) + 4 * w1[c] - 3.5 * Math.cos(a) + 3 * I.hex.rd()[c] - (rim - lake + 7) * sm(.42, .2, D[c] + .1 * w2[c]); return lip < 0 ? Math.max(hc + lip * 2.6, lake - 9) : v + (Math.min(v, hc - lip * .5) - v) * sm(12, 6, lip); });
        // burning coast: cut to cliffs; harbour side: ash flats, the flank cone and its long slope
        I.edit(h, (v, x, z, c) -> D[c] < 1.35 && I.coast[c] > .15 && R[c] < 104 ? Math.max(v, 13 * sm(1.35, .9, D[c]) * sm(.15, .5, I.coast[c]) + 4 * I.hex.rd()[c]) : v);
        double[] fc = {s * r.uniform(48, 56), r.uniform(26, 34)}; double fh = r.uniform(27, 34); I.edit(h, (v, x, z, c) -> { double d = hypot(x - fc[0], z - fc[1]) * (1 + .12 * Math.sin(3 * Math.atan2(z - fc[1], x - fc[0]) + ph)) + 2 * w1[c]; return Math.max(v, d < 6 ? fh - 7 + d * .5 : fh - (d - 6) * .95 + (d > 18 ? 3 * w2[c] : 0)); });
        double[] sh = {-s * 34, 58}; I.flat(h, 0, 62, 24, FLAT, 9); I.flat(h, sh[0], sh[1], 21, FLAT, 9);
        // the climb: broad bends on the near face, never downhill
        double[][] G = {{-.55, 66}, {-.75, 58}, {-.2, 53}, {.42, 49}, {.5, 43.5}, {0, 40}, {-.55, 37}, {-.62, 32}, {-.1, 29.5}, {.4, 27}, {.42, 23.5}, {0, cr + 4.5}}, g = new double[G.length + 2][]; g[0] = new double[]{0, 84}; g[1] = new double[]{-s * 6, 62}; for (int i = 0; i < G.length; i++) g[i + 2] = new double[]{x0 + Math.sin(s * G[i][0]) * G[i][1], z0 + Math.cos(s * G[i][0]) * G[i][1]};
        double[][] way = I.climb(h, g, 2.4, rim - 1, .5); I.road1(h, way, 4.2, 3.6);
        // lava courses from the notch to the sea
        int ns = r.integers(1, 4); double[][][] runs = new double[ns][][]; boolean[] mk = new boolean[I.n2]; double[] lev = new double[I.n2]; for (int i = 0; i < ns; i++) { double o = (i - (ns - 1) / 2.) * r.uniform(.4, .55), a = act + o * .3, ta = act + o * 1.1; runs[i] = I.trace(h, x0 + Math.sin(a) * (cr - 4), z0 + Math.cos(a) * (cr - 4), Math.atan2(Math.cos(ta), Math.sin(ta)), 70, 3, 1.1, .35); Near n = new Near(); for (int c = 0; c < I.n2; c++) { Grid.seg(I.X[c], I.Z[c], runs[i], n); double w = 2.2 + 2.8 * n.t + (i == ns / 2 ? 1.4 : 0) + .9 * w1[c]; if (R[c] > cr - 3 && n.d < w) mk[c] = true; if (R[c] > cr) lev[c] = Math.max(lev[c], sm(w + 5, w, n.d)); } }
        I.edit(h, (v, x, z, c) -> mk[c] ? v > 2 ? v - 2.2 : v : v > 4 ? v + 1.5 * lev[c] : v); double[][] tube = tube(I, h, x0, z0, way[way.length - 1], act, s, runs); double[] end = tube[tube.length - 1];
        I.edit(h, (v, x, z, c) -> { double f = Math.abs(x) + 5 * fbm(x / 12, z / 12, seed + 10, 2); if (z > 94 && f < 46) v = Math.min(v, -13 + 15 * sm(20, 46, f)); return I.rim(v, x, z); });
        I.land(h, A.a, 1, 13, 8, 13); I.clean(); double[] streak = I.field((x, z, c) -> fbm(P[c] * 5 + R[c] / 80, R[c] / 60, seed + 23, 3) + .3 * fbm(x / 7, z / 7, seed + 24, 2)); I.paint((c, y, m) -> m != A.a.id ? null : streak[c] > .32 ? A.c : streak[c] > .02 ? A.b : null); I.keep(); double[] sl = I.relief(I.land, 2);
        for (int c = 0; c < I.n2; c++) { int y = I.land[c] - S; if (y >= 1 && D[c] > 1.25 && sl[c] < 4 && y < 22 + 9 * w1[c]) { I.set(c, I.land[c], w2[c] > .45 ? GRAVEL : A.ash); if (y > 2) I.set(c, I.land[c] - 1, A.ash); } else if (D[c] < 1.5 && y >= 0 && y < 10 && hash(c, 1, seed) < .12) I.set(c, I.land[c], MAGMA); else if (hypot(I.X[c] - fc[0], I.Z[c] - fc[1]) < 5) I.set(c, I.land[c], MAGMA); }
        I.lavaRun((x, z, c) -> mk[c] && I.land[c] - S > 0); for (int c = 0; c < I.n2; c++) if (R[c] < cr + 1 && I.land[c] - S < lake) for (int y = (int) lake - 10; y <= (int) lake; y++) if (I.get(c, S + y) == 0) I.set(c, S + y, LAVA);
        boolean[] ed = I.spread(mk, 2); for (int c = 0; c < I.n2; c++) if (ed[c] && !mk[c] && I.land[c] - S > 1) { double q = hash(c, 2, seed); if (q < .7) I.set(c, I.land[c], q < .4 ? MAGMA : OBSIDIAN); }
        I.sea(); lookout(I, way[way.length - 1], x0, z0, cr); I.trail(way, 3.4, BLACKSTONE, A.b, 3); steps(I, way); hollow(I, tube, A);
        double[][] road = spline(way, 1); for (int i = 12; i < way.length - 4; i += Math.max(8, way.length / 9)) { double dx = way[i + 1][0] - way[i][0], dz = way[i + 1][1] - way[i][1], l = Math.max(.01, hypot(dx, dz)); I.post(way[i][0] - dz / l * 3.4, way[i][1] + dx / l * 3.4, BASALT); }
        for (int i = 0; i < 22; i++) { double a = act + r.uniform(-1.3, 1.3), e = r.uniform(46, 82), x = x0 + Math.sin(a) * e, z = z0 + Math.cos(a) * e; int y = I.at(x, z); if (y > 3 && !mk[I.cell(x, z)] && hypot(x - end[0], z - end[1]) > 9) { double q = r.uniform(1.2, 2.8); I.ball(x, y + q * .3, z, q, i % 3 != 0 ? A.b : OBSIDIAN, q, false); } }
        flow(I, s, x0, z0, A); hut(I, -s * 61, 66, s); I.bones(-s * 70, 8, 1.2 * s, 1.1);
        I.quay(84, 98, 14, BRICK_BLACK, BLACKSTONE); I.stairs(0, 84, 2, -1, 4, 5, HellKit.BB, BRICK_BLACK, BLACKSTONE, BASALT); I.pave(-5, 70, 4, 79, FLAT, BRICK_BLACK, BLACKSTONE, BLACKSTONE, 8);
        double[] tp = way[way.length - 1]; int ty = I.floor(I.cell(tp[0], tp[1])) - S + 1; I.chest(tp[0], ty, tp[1], "main"); for (double[][] p : runs) { double[] e = p[p.length - 1]; for (double[] q : p) if (I.at(q[0], q[1]) <= 0) { e = q; break; } I.hook("falls", e[0], 0, e[1], 14); }
        I.site(sh[0], sh[1], 20); I.mood(0, 0, DELTA); I.label(0, 92, "Quiet harbour", 3); I.label(sh, "Ash flat (building shelf)"); I.label(fc, "Flank cone"); I.label(tp, "Crater lip"); I.label(x0, z0, "Crater lake", (int) lake); I.label(end, "Ledge beside the falls", (int) end[2] + 1);
        double[] mid = tube[tube.length * 2 / 5]; I.mustWalk("harbour to the crater lip", 0, 93.5, tp[0], ty, tp[1], 4); I.mustWalk("down the drained tube", 0, 93.5, mid[0], (int) mid[2] + 1, mid[1], 4); I.mustWalk("out beside the falls", 0, 93.5, end[0], (int) end[2] + 1, end[1], 5); I.close(r.integers(0, 4)); return I;
    }

    /** The way of the drained tube: from the lip down inside the flank, always eight blocks and more under the surface, to daylight beside the falls. x, z, floor. */
    private static double[][] tube(Kit I, double[] h, double x0, double z0, double[] lip, double act, int s, double[][][] runs) {
        double[] g = I.soft(h, 3); double a0 = Math.atan2(lip[0] - x0, lip[1] - z0), a1 = act + s * 1.5; for (boolean free = true; free && (a1 - act) * s > .5; ) { double b = a1 - s * .04; for (double q = 30; q < 100; q += 6) for (double[][] e : runs) free &= dist(x0 + Math.sin(b) * q, z0 + Math.cos(b) * q, e) > 14; if (free) a1 = b; } double da = Grid.mod(a1 - a0, TAU); if (s > 0) da -= TAU; /* away from the side the road comes from */ int n = 34; List<double[]> p = new ArrayList<>(); p.add(new double[]{lip[0], lip[1], lip[2]}); double y0 = lip[2], y1 = 11, last = hypot(lip[0] - x0, lip[1] - z0);
        for (int i = 1; i <= n; i++) { double t = i / (double) n, a = a0 + da * Math.min(1, t * 1.04), y = y0 + (y1 - y0) * Math.pow(t, .92), deep = 9 * sm(0, .2, t) * sm(1, .84, t), R = last; for (double q = last; q < 104; q += .5) { double e = I.samp(g, x0 + Math.sin(a) * q, z0 + Math.cos(a) * q); if (e < y + deep) break; R = q; } R = Math.min(R, last + 5); last = Math.max(20, R); p.add(new double[]{x0 + Math.sin(a) * last, z0 + Math.cos(a) * last, y}); }
        double[] e = p.get(n); I.flat(h, e[0], e[1], 5, e[2] + 1, 4); return p.toArray(double[][]::new);
    }
    /** Hollows it out: smooth walls with a skin of cooled rock, a black floor, one bubble to the side with what somebody left there, lights in the wall at the bends. */
    private static void hollow(Kit I, double[][] t, Slag A) {
        double[][] p = spline(t, 4), mid = new double[p.length][]; for (int i = 0; i < p.length; i++) mid[i] = new double[]{p[i][0], p[i][2] + 2.8, p[i][1]}; int from = 3; double[][] in = Arrays.copyOfRange(mid, from, mid.length);
        I.built(() -> { I.tube(in, new double[]{2.7}, null); }); I.built(() -> I.trail(p, 3.6, BLACKSTONE, BLACKSTONE, 2)); int k = p.length * 2 / 5; double[] c = p[k], d = {p[k + 1][0] - p[k - 1][0], p[k + 1][1] - p[k - 1][1]}; double l = Math.max(.01, hypot(d[0], d[1])), nx = -d[1] / l, nz = d[0] / l, mx = 0, mz = 0; if (hypot(c[0] + nx * 9, c[1] + nz * 9 + 26) > hypot(c[0] - nx * 9, c[1] - nz * 9 + 26)) { nx = -nx; nz = -nz; } // the bubble lies on the side of the mountain
        double bx = c[0] + nx * 8, bz = c[1] + nz * 8, y = Math.rint(c[2]); I.built(() -> { I.sdf((x, b, z) -> Math.max(Math.sqrt((x - bx) * (x - bx) + (z - bz) * (z - bz) + (b - y - 3) * (b - y - 3) * 1.5) - 5.4, y + 1 - b), null, bx - 6, bx + 6, y + 1, y + 9, bz - 6, bz + 6); I.tube(new double[][]{{c[0], y + 2.8, c[1]}, {bx, y + 3, bz}}, new double[]{2.2}, null); I.trail(new double[][]{{c[0], c[1], y}, {bx, bz, y}}, 3.4, BLACKSTONE, BLACKSTONE, 2); for (int q = 0; q < I.n2; q++) if (hypot(I.X[q] - bx, I.Z[q] - bz) < 5.4) { I.set(q, (int) y + S, hash(q, 4, I.seed) < .15 ? MAGMA : BLACKSTONE); I.foot(q, (int) y, BLACKSTONE); } });
        I.chest(bx + nx * 3, (int) y + 1, bz + nz * 3, "secret"); I.secret(bx, (int) y + 1, bz); I.label(bx, bz, "Bubble in the tube", (int) y + 2);
        for (int i = 14; i < p.length - 10; i += 13) { double ex = p[i + 1][0] - p[i][0], ez = p[i + 1][1] - p[i][1], m = Math.max(.01, hypot(ex, ez)); for (double q = 1.5; q < 6; q += .5) { double x = p[i][0] - ez / m * q, z = p[i][1] + ex / m * q; int C = I.cell(x, z), Y = (int) Math.rint(p[i][2]) + 3 + S; if (Mat.kind(I.get(C, Y)) == 1) { I.inset(C, Y); break; } } }
    }
    /** An old flow that came down over the ash flat and froze: a tongue of black rope with embers still in its cracks. */
    private static void flow(Kit I, int s, double x0, double z0, Slag A) {
        double[][] p = spline(new double[][]{{x0 - s * 44, z0 + 34}, {-s * 62, 26}, {-s * 74, 36}, {-s * 80, 52}, {-s * 88, 64}}, 8); Near n = new Near(); I.built(() -> { for (int c = 0; c < I.n2; c++) { Grid.seg(I.X[c], I.Z[c], p, n); double w = 7 + 5 * n.t + 1.6 * fbm(I.X[c] / 7, I.Z[c] / 7, I.seed + 51, 2), e = n.d / w; int b = I.land[c]; if (e > 1 || b < S) continue; double rope = Math.sin(n.t * 62 - 7 * e * e), up = (4.6 - 1.4 * n.t) * Math.sqrt(1 - e * e) + .9 * rope; int t = b + (int) Math.max(1, Math.rint(up)); boolean crack = e < .75 && rope < -.72 && fbm(I.X[c] / 5, I.Z[c] / 5, I.seed + 52, 2) > -.1;
            for (int y = b; y <= t; y++) I.set(c, y, y == t && crack ? MAGMA : rope > .45 ? BASALT : BLACKSTONE); } });
    }
    /** What is left of a keeper's hut: two walls and a corner still up, the roof beam down across the floor. */
    private static void hut(Kit I, int cx, int cz, int s) {
        int y = I.at(cx, cz); if (y < 3) return; for (int x = -5; x < 5; x++) for (int z = -4; z < 4; z++) { int c = I.cell(cx + x + .5, cz + z + .5); I.foot(c, y, BLACKSTONE); boolean edge = x == -5 || x == 4 || z == -4 || z == 3, door = z == 3 && (x == 0 || x == 1); double H = 5.5 - .55 * (x * s + 5) - .3 * (z + 4) + 1.2 * hash(x, z, I.seed); int X = x, Z = z; I.built(() -> { I.set(c, y - 1 + S, (X + Z & 1) == 0 ? BRICK_BLACK : BLACKSTONE); for (int k = 0; k < 8; k++) I.set(c, y + k + S, edge && !door && k < H ? k == 0 ? BLACKSTONE : hash(c, k, I.seed) < .2 ? BLACKSTONE : BRICK_NETHER : AIR); }); }
        I.built(() -> { for (int k = -4; k < 4; k++) I.box(cx + k, y + (k * s < -1 ? 1 : 0), cz - 1, cx + k, y + (k * s < -1 ? 1 : 0), cz - 1, CRIMSON_STEM); for (int k = -4; k < 4; k++) if (k * s < -1) I.box(cx + k, y, cz - 1, cx + k, y, cz - 1, BLACKSTONE); }); I.block(cx - s * 3 + .5, y, cz + 1.5, "minecraft:barrel[facing=up]", PLANKS); I.block(cx - s * 3 + .5, y + 1, cz + 1.5, "minecraft:lantern[hanging=false]", LANTERN); I.block(cx - s * 2 + .5, y, cz - 2.5, "minecraft:blast_furnace[facing=south,lit=false]", BLACKSTONE);
    }
    /** A level place on the lip, open to the lake: the wall in front of it is cut down to a parapet. */
    private static void lookout(Kit I, double[] p, double x0, double z0, double cr) {
        double L = hypot(p[0] - x0, p[1] - z0), ux = (x0 - p[0]) / L, uz = (z0 - p[1]) / L; int y = (int) Math.rint(p[2]) - 1; for (int c = 0; c < I.n2; c++) { double u = (I.X[c] - p[0]) * ux + (I.Z[c] - p[1]) * uz, w = Math.abs((I.X[c] - p[0]) * uz - (I.Z[c] - p[1]) * ux); if (u < -3 || u > L - 4 || w > 5.5 + Math.max(0, u) * .35) continue; int t = I.floor(c) - S; for (int k = y + (w > 4.5 ? 2 : 1); k <= t; k++) I.set(c, k + S, AIR); if (u < 4 && t >= y - 4) { for (int k = Math.min(t, y); k <= y; k++) I.set(c, k + S, BLACKSTONE); if (u > 3 && w < 5) I.set(c, y + 1 + S, BRICK_BLACK); } I.land[c] = Math.min(I.land[c], I.floor(c)); } }
    /** Real steps of polished blackstone wherever the climb goes up a block along one of the axes. */
    private static void steps(Kit I, double[][] way) {
        double[][] p = spline(way, 3); for (int c = 0; c < I.n2; c++) { if (dist(I.X[c], I.Z[c], p) > 1.8) continue; int y = I.floor(c); if (y < S + 3 || !I.is(c, y, BLACKSTONE)) continue; int[] d = {1, -1, I.nx, -I.nx}; String[] f = {"east", "west", "south", "north"}; for (int k = 0; k < 4; k++) if (I.floor(c + d[k]) == y + 1 && I.floor(c - d[k]) == y && I.is(c + d[k], y + 1, BLACKSTONE)) { I.block(c, y + 1, HellKit.BB + "_stairs[facing=" + f[k] + ",half=bottom]", BRICK_BLACK); break; } }
    }
}
