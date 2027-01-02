package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** What the eight islands of the lava sea (117 to 124) share. Drawn like the End islands with the approach from the south (+z) and turned as a whole at the end. No water anywhere; nothing higher than the ceiling and a mast allow. */
abstract class HellKit extends EndKit {
    static final int SEA = 16, DEEP = -15;
    /** Prefix of the stairs, slabs and walls of the masonry down here. */
    static final String BB = "minecraft:polished_blackstone_brick", RB = "minecraft:red_nether_brick", NB = "minecraft:nether_brick";
    Cells hex; double[] coast; Sketch plan;
    HellKit(int n, long seed) { super(n, SEA + TOP, seed, SEA, LAVA, NETHERRACK); light = "nether"; hex = vor(4.6, 0); }

    /** Reads the plan of the card, turned so that the landing it names lies due south; coast = its relief with a slightly bent edge. */
    void plan(String strokes, double span, String land) {
        boolean mirror = r.random() < .5; double[] p = new Sketch(strokes, span, seed, .05, mirror, 0).spot(land); plan = new Sketch(strokes, span, seed, .05, mirror, Math.atan2(p[0], p[1])); double[] a = noise(22, seed + 1, 3), b = noise(22, seed + 2, 3); coast = field((x, z, c) -> plan.at(x + 7 * a[c], z + 7 * b[c]));
    }
    /** The ground before anything grew or was built over it; once kept, at() answers from it. */
    int[] land; void keep() { land = floor(); }
    @Override public int at(double x, double z) { return land == null ? super.at(x, z) : land[cell(x, z)] - sea + 1; }
    /** The value of a field at the middle of the column a cell belongs to, so that rock stands in columns. */
    double col(double[] f, int c) { return samp(f, hex.x()[c], hex.z()[c]); }
    /** A climb always arrives at the height it was asked for. */
    @Override public double[][] climb(double[] h, double[][] pts, double y0, double y1, double grade) { double[][] p = super.climb(h, pts, y0, y1, grade); int n = p.length; p[n - 1][2] = y1; for (int i = n - 2; i > 0; i--) p[i][2] = Math.max(p[i][2], p[i + 1][2] - grade * hypot(p[i + 1][0] - p[i][0], p[i + 1][1] - p[i][1])); return p; }
    /**
     * Ground one gets down to but not back from: every stretch of at least so many columns that no walk leads out of is joined to the ground round home by a real path, cut and banked into the heights.
     * shut = where no path may go. Call with the finished heights, before ground(); gives the paths for trail().
     */
    List<double[][]> join(double[] h, double[] home, int least, double half, Volume.Test shut) {
        List<double[][]> out = new ArrayList<>(); int[] D = {1, -1, nx, -nx}; boolean[] no = mask(shut), tried = new boolean[n2];
        for (int turn = 0; turn < 9; turn++) {
            int[] L = new int[n2], q = new int[n2]; for (int c = 0; c < n2; c++) L[c] = (int) Math.rint(h[c]); boolean[] good = new boolean[n2]; int a = 0, b = 0, s0 = cell(home[0], home[1]); good[s0] = true; q[b++] = s0; // backwards: from where one gets home
            while (a < b) { int c = q[a++], x = c % nx, z = c / nx; for (int d = 0; d < 4; d++) { if (d == 0 && x == nx - 1 || d == 1 && x == 0 || d == 2 && z == nz - 1 || d == 3 && z == 0) continue; int e = c + D[d]; if (good[e] || L[e] < 1 || L[c] - L[e] > 1 || L[e] - L[c] > 3) continue; good[e] = true; q[b++] = e; } }
            boolean[] seen = good.clone(); int[] most = new int[0]; for (int s = nx; s < n2 - nx; s++) { if (seen[s] || L[s] < 1) continue; a = b = 0; q[b++] = s; seen[s] = true; while (a < b) { int c = q[a++], x = c % nx; for (int d = 0; d < 4; d++) { int e = c + D[d]; if (e < nx || e >= n2 - nx || d == 0 && x == nx - 1 || d == 1 && x == 0 || seen[e] || L[e] < 1 || Math.abs(L[e] - L[c]) > 1) continue; seen[e] = true; q[b++] = e; } } if (b >= least && b > most.length && !tried[s]) most = Arrays.copyOf(q, b); }
            if (most.length == 0) return out; tried[most[0]] = true; for (int c : most) tried[c] = true; boolean[] own = new boolean[n2]; double mx = 0, mz = 0; for (int c : most) { own[c] = true; mx += X[c] / most.length; mz += Z[c] / most.length; } int from = most[0]; for (int c : most) if (hypot(X[c] - mx, Z[c] - mz) < hypot(X[from] - mx, Z[from] - mz)) from = c;
            float[] H = new float[n2], ex = new float[n2]; for (int c = 0; c < n2; c++) { H[c] = (float) Math.max(h[c], 1); ex[c] = no[c] ? 4000 : h[c] < 1 ? 5 : own[c] || good[c] ? 0 : .5f; } int[] p = Terrain.walk(nx, nz, H, ex, 2.4f, from, s0);
            int i = 0, j; for (int k = 0; k < p.length; k++) if (own[p[k]]) i = k; for (j = i + 1; j < p.length - 1 && !good[p[j]]; j++) { } i = Math.max(0, i - 4); j = Math.min(p.length - 1, j + 4); while (Math.abs(H[p[i]] - H[p[j]]) > .45 * (j - i) && (i > 0 || j < p.length - 1)) { i = Math.max(0, i - 2); j = Math.min(p.length - 1, j + 2); }
            boolean bars = false; for (int k = i; k <= j; k++) bars |= no[p[k]]; if (bars) continue; // better none than one where none may be
            List<double[]> t = new ArrayList<>(); for (int k = i; k < j; k += 7) t.add(new double[]{X[p[k]], Z[p[k]]}); if (t.size() > 1 && hypot(t.get(t.size() - 1)[0] - X[p[j]], t.get(t.size() - 1)[1] - Z[p[j]]) < 4) t.remove(t.size() - 1); t.add(new double[]{X[p[j]], Z[p[j]]}); if (t.size() < 2) continue; boolean down = H[p[i]] > H[p[j]]; if (down) Collections.reverse(t); double[][] w = climb(h, t.toArray(double[][]::new), Math.min(H[p[i]], H[p[j]]), Math.max(H[p[i]], H[p[j]]), .5); /* from low to high */ road1(h, w, 2 * half + 1.4, 4); out.add(w);
        }
        return out;
    }
    /**
     * A trodden way along such a path: the ground keeps its own soil and only gets even steps, two to four wide with a ragged edge. Single worn stones lie where it climbs, never two together, and a lamp stone stands at the foot
     * of a real climb. Where the ground is level already nothing is laid at all.
     */
    void worn(List<double[][]> ways, Mat stone, Mat lamp) {
        int no = 0; for (double[][] w : ways) {
            no++; Map<Integer, double[]> near = new TreeMap<>(); double low = 1e9, high = -1e9; for (double[] p : w) { low = Math.min(low, p[2]); high = Math.max(high, p[2]); }
            for (int i = 0; i + 1 < w.length; i++) { double[] a = w[i], b = w[i + 1]; double L = hypot(b[0] - a[0], b[1] - a[1]), rise = Math.abs(b[2] - a[2]) / Math.max(L, .1); int k = Math.max(1, (int) Math.ceil(L * 2.5)); for (int e = 0; e <= k; e++) { double t = e / (double) k, x = a[0] + (b[0] - a[0]) * t, z = a[1] + (b[1] - a[1]) * t; for (int p = -3; p <= 3; p++) for (int q = -3; q <= 3; q++) { int c = cell(x + p, z + q); if (c < 0) continue; double d = hypot(X[c] - x, Z[c] - z); double[] o = near.get(c); if (d < 2.8 && (o == null || d < o[0])) near.put(c, new double[]{d, a[2] + (b[2] - a[2]) * t, rise}); } } }
            for (Map.Entry<Integer, double[]> u : near.entrySet()) { int c = u.getKey(); double[] o = u.getValue(); if (o[0] > clip(1.55 + 1.5 * fbm(X[c] / 3.3, Z[c] / 3.3, seed + 71, 2) + .5 * (hash(c, 8, seed) - .5), 1.05, 2.15)) continue; int f = land[c], top = (int) Math.rint(o[1]) + sea - 1; if (top < 3 || top > ny - 7 || tag[c * ny + f] == BUILT) continue; Mat m = Mat.of(get(c, f)); if (m == MAGMA || m == LAVA) m = stone; Mat in = m == CRIMSON || m == WARPED ? NETHERRACK : m;
                for (int y = f; y < top; y++) set(c, y, in); for (int y = top + 1; y < top + 5; y++) if (get(c, y) != 0) set(c, y, AIR); if (f != top) { set(c, top, m); land[c] = top; } if (o[2] > .14 && Math.floorMod((int) Math.floor(X[c]), 2) == 0 && Math.floorMod((int) Math.floor(Z[c]), 2) == 0 && hash(c, 9, seed) < .6) set(c, top, stone); }
            if (high - low < 2.5) continue; double[] a = w[0], b = w[Math.min(w.length - 1, 4)], d = {b[0] - a[0], b[1] - a[1]}; double q = Math.max(.1, hypot(d[0], d[1])); post(a[0] - d[1] / q * 3.4, a[1] + d[0] / q * 3.4, lamp);
            if (Boolean.getBoolean("ways")) { double[] m = w[w.length * 3 / 5]; label(a[0] - d[0] / q * 9, a[1] - d[1] / q * 9, "eye: way" + no, (int) Math.rint(a[2]) + 4); label(m[0], m[1], "aim: way" + no, (int) Math.rint(m[2]) + 1); } // for pictures
        }
    }
    /** The last word on a height: deep lava at the rim of the grid, never through its floor. */
    double rim(double v, double x, double z) { double o = nx / 2. - 4; return Math.max(DEEP, Math.min(v, DEEP + 110 * sm(o, o - 22, hypot(x, z)))); }

    /** A landing of blackstone on obsidian feet: deck at 2, front edge at z1, bollards, a lamp at each corner and steps down at both ends for low hulls. */
    void quay(int z0, int z1, int half, Mat a, Mat b) {
        for (int c = 0; c < n2; c++) if (Math.abs(X[c]) < half + 1 && Z[c] > z0 - 1 && Z[c] < z1 + 3) for (int y = 3 + SEA; y < ny; y++) if (tag[c * ny + y] != BUILT) set(c, y, AIR); // open sky over it
        pave(-half, z0, half - 1, z1, 2, a, b, BRICK_BLACK, 9); for (int x = -half; x < half; x++) { int c = cell(x + .5, z1 + .5); set(c, 2 + SEA, BLACKSTONE); for (int y = DEEP; y < 2; y++) set(c, y + SEA, Math.floorMod(x, 6) < 3 ? OBSIDIAN : BRICK_BLACK); }
        for (int x = -half + 3; x < half - 2; x += 5) { box(x, 3, z1 - 1, x, 3, z1 - 1, BASALT); block(x + .5, 4, z1 - .5, BB + "_slab[type=bottom]", BRICK_BLACK); }
        for (int s = -1; s < 2; s += 2) { int x = s < 0 ? -half : half - 1; for (int z : new int[]{z0 + 1, z1}) { box(x, 3, z, x, 5, z, BRICK_BLACK); block(x + .5, 6, z + .5, "minecraft:lantern[hanging=false]", LANTERN); } }
        landing(0, z1 - 4.5, 9); mustSail("open lava to the quay", 0, z1 + 14, 10); protect(-half - 2, DEEP, z0, half + 2, 40, z1 + 2); hook("quay", 0, 3, z1 - 4.5, 8);
    }
    /** A flight between two paved levels, as long as the difference asks; walls of the given height along it. */
    void stairs(int x, int zLow, int yLow, int up, int n, int half, String family, Mat m, Mat under, Mat cheek) {
        flight(x, zLow, yLow, up, n, half, family, m, under); for (int k = 1; k <= n; k++) for (int s = -1; s < 2; s += 2) for (int w = 0; w < 2; w++) { int c = cell(x + s * (half + w + .5), zLow + up * k + .5), y = yLow + k + 1; foot(c, y, under); set(c, y + sea, cheek); }
    }
    void lantern(double x, int y, double z) { block(Math.floor(x) + .5, y, Math.floor(z) + .5, "minecraft:lantern[hanging=false]", LANTERN); }
    /** A way post beside a path: three blocks of stone and a lantern. */
    void post(double x, double z, Mat m) { int y = at(x, z); if (y < 1) return; built(() -> { box(x, y - 2, z, x, y + 1, z, m); }); lantern(x, y + 2, z); }

    // ---------------------------------------------------------------- growth
    /** Colours of one kind of forest. */
    record Wood(Mat top, Mat cap, Mat stem, String name, String vine, String roots) {}
    static final Wood RED = new Wood(CRIMSON, CRIMSON_CAP, CRIMSON_STEM, "crimson", "weeping_vines", "crimson_roots"), BLUE = new Wood(WARPED, WARPED_CAP, WARPED_STEM, "warped", null, "warped_roots");
    /**
     * A giant fungus. Its stem flares into a round pedestal of roots five high, a few of them running out over the ground; the cap is a thick shell with a waved rim, and under it ribs run
     * outward with lights set back between them. (lx, lz) = how far the head leans away from the foot.
     */
    void giant(Wood w, double x, double z, double H, double R, double lx, double lz, int roots, int strands) {
        int y0 = at(x, z); double tr = Math.max(1.8, R * .115), cx = x + lx, cz = z + lz, cy = y0 + H, Hc = R * .44; long s = seed + (int) (x * 31 + z * 7); double[] ph = r.uniform(0, TAU, 3); int nr = Math.max(9, (int) (R * .62));
        double[][] p = new double[9][]; double[] rad = new double[9]; for (int i = 0; i < 9; i++) { double t = i / 8., b = Math.pow(t, 1.8); p[i] = new double[]{x + lx * b, y0 - 5 + (H + 5 + Hc * .25) * t, z + lz * b}; rad[i] = tr * (1 + .5 * Math.pow(1 - t, 3) + .25 * t * t); }
        tube(p, rad, w.stem); sdf((a, b, c) -> { double q = b - y0; return hypot(a - x, c - z) - tr * (2.5 - .27 * Math.max(0, q)) - .5 * Math.sin(Math.atan2(a - x, c - z) * 7 + s % 7); }, w.stem, x - tr * 4, x + tr * 4, y0 - 6, y0 + 4, z - tr * 4, z + tr * 4); for (double a = -tr * 2.4; a <= tr * 2.4; a++) for (double b = -tr * 2.4; b <= tr * 2.4; b++) if (hypot(a, b) < tr * 2.3 && inside(x + a, z + b)) foot(cell(x + a, z + b), y0 - 6, w.stem); // on a slope the collar reaches down to the rock
        for (int k = 0; k < roots; k++) { double a = (k + r.uniform(-.25, .25)) / roots * TAU, l = tr * r.uniform(3, 4.8), ex = x + Math.cos(a) * l, ez = z + Math.sin(a) * l; if (!inside(ex, ez) || Math.abs(at(ex, ez) - y0) > 7) continue; tube(new double[][]{{x + Math.cos(a) * tr, y0 + 3.4, z + Math.sin(a) * tr}, {x + Math.cos(a) * l * .6, y0 + 1.6, z + Math.sin(a) * l * .6}, {ex, at(ex, ez) - 2, ez}}, new double[]{tr * .62, tr * .45, tr * .3}, w.stem); }
        int M = (int) (R * 1.15) + 2; for (int i = -M; i <= M; i++) for (int j = -M; j <= M; j++) { double px = cx + i, pz = cz + j; if (!inside(px, pz)) continue; int c = cell(px, pz); double dx = X[c] - cx, dz = Z[c] - cz, a = Math.atan2(dz, dx), Ra = R * (1 + .07 * Math.sin(3 * a + ph[0]) + .05 * Math.sin(5 * a + ph[1]) + .025 * Math.sin(11 * a + ph[2])), d = hypot(dx, dz) / Ra; if (d > 1) continue;
            double top = cy + Hc * (1.02 * Math.sqrt(1 - d * d) - .16) + .8 * fbm(X[c] / 7, Z[c] / 7, s, 2), low = cy + Hc * (.72 * Math.sqrt(Math.max(0, 1 - d * d * 1.12)) - .28), g = a / TAU * nr, e = Math.abs(g - Math.rint(g)) * TAU / nr * d * Ra; boolean rib = e < .8 && d > .16 && d < .97; int lo = (int) Math.rint(low - (rib ? 1 + 1.6 * (1 - d) : 0)), hi = (int) Math.rint(Math.max(top, low + 1)); if (hi + sea > ny - 2) hi = ny - 2 - sea;
            for (int y = lo; y <= hi; y++) if (y > 1 && get(c, y + sea) == 0) set(c, y + sea, rib && y < low ? w.stem : y == hi && fbm(X[c] / 4.5, Z[c] / 4.5, s + 3, 2) > .42 ? w.cap == CRIMSON_CAP ? BRICK_RED : PRISMARINE_DARK : w.cap);
            if (!rib && e > 1 && (d * Ra + 2) % 6 < 1.4 && d > .2 && d < .9 && hi > lo + 1 && hash(i, j, s) < .7 && get(c, lo + sea) == w.cap.id) { set(c, lo + sea + 1, SHROOMLIGHT); set(c, lo + sea, AIR); } }
        if (w.vine != null) for (int k = 0; k < strands; k++) { double a = r.uniform(0, TAU), q = r.uniform(.5, .93) * R, vx = cx + Math.cos(a) * q, vz = cz + Math.sin(a) * q; if (!inside(vx, vz)) continue; int c = cell(vx, vz), y = (int) cy + sea - 8; while (y < ny - 2 && get(c, y) != w.cap.id) y++; int n = (int) (r.uniform(.12, .42) * H); if (y >= ny - 2) continue; for (int e = 1; e <= n; e++) if (get(c, y - e) != 0) { n = e - 1; break; } for (int e = 1; e <= n; e++) block(c, y - e, "minecraft:" + w.vine + (e == n ? "[age=25]" : "_plant"), VINE); }
    }
    /** Small growth on nylium: roots and fungi one block high. */
    void undergrowth(Wood w, double p, Test where) { int[] f = floor(); for (int c = 0; c < n2; c++) { int y = f[c]; if (y < sea + 1 || !is(c, y, w.top) || get(c, y + 1) != 0 || r.random() > p || where != null && !where.at(X[c], Z[c], c)) continue; double q = r.random(); block(c, y + 1, "minecraft:" + (q < .75 ? w.roots : q < .93 || w == RED ? w.name + "_fungus" : "nether_sprouts"), FLOWERS); } }

    /** A lamp set flush into a wall, held by a frame of dark brick on all four sides. */
    void inset(int c, int y) { for (int[] d : new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}, {nx, 0}, {-nx, 0}}) { int q = c + d[0]; if (Mat.kind(get(q, y + d[1])) == 1) { set(q, y + d[1], BRICK_BLACK); tag[q * ny + y + d[1]] = BUILT; } } block(c, y, "minecraft:shroomlight", SHROOMLIGHT); }
    /** Ribs of something that died on the soul sand. */
    void bones(double x, double z, double a, double k) { double ca = Math.cos(a), sa = Math.sin(a); for (int i = 0; i < 7; i++) { double u = (i - 3) * 5.5 * k, H = k * (7 + 6 * Math.sin(Math.PI * (i + .7) / 7)), w = k * (4.5 + 3 * Math.sin(Math.PI * (i + .7) / 7)); for (int q = -1; q < 2; q += 2) { if (hash(i, q, seed) < .12) continue; double bx = x + ca * u - sa * w * q, bz = z + sa * u + ca * w * q; int y = at(bx, bz); if (y < 3 || Math.abs(y - at(x, z)) > 6) continue; tube(new double[][]{{bx, y - 4, bz}, {x + ca * u - sa * w * 1.25 * q, y + H * .45, z + sa * u + ca * w * 1.25 * q}, {x + ca * u - sa * w * .8 * q, y + H * .9, z + sa * u + ca * w * .8 * q}, {x + ca * u - sa * q, y + H, z + sa * u + ca * q}}, new double[]{1.5, 1.4, 1.1, .8}, BONE); } } }

    // ---------------------------------------------------------------- the end
    private boolean solid(int c, int y) { int m = get(c, y), k = Mat.kind(m); return m != LANTERN.id && (k == 1 || k == 3 || m == IRON.id); }
    private final List<double[]> moods = new ArrayList<>();
    /** A living zone, see climate(); given in the coordinates of the drawing. */
    void mood(double x, double z, double[] t) { moods.add(new double[]{x, z, t[0], t[1]}); }
    /** Drops what hangs in the air, turns the island by k quarter turns, then sets the zones and the real fire. */
    void close(int k) {
        for (int c = nx + 1; c < n2 - nx - 1; c++) for (int y = sea; y < ny - 1; y++) if (v[c * ny + y] == LAVA.id) for (int d : new int[]{ny, -ny, nx * ny, -nx * ny, -1}) if (v[c * ny + y + d] == 0 && tag[c * ny + y + d] == BUILT) { set(c, y, BLACKSTONE); break; } // no lava over the wall of a room
        shed(); crowns(34); clean(); boolean[] on = kinds(1, 3, 4); on[LAVA.id] = on[VINE.id] = on[FLOWERS.id] = on[LANTERN.id] = false; loose(on, false, 0, true); for (int c = 0; c < n2; c++) for (int y = ny - 2; y > 0; y--) if (is(c, y, VINE) && !is(c, y + 1, VINE) && Mat.kind(get(c, y + 1)) != 1 && Mat.kind(get(c, y + 1)) != 4) set(c, y, AIR); /* vines hang from something, or go */ else if (is(c, y, LANTERN) && !solid(c, y - 1) && !solid(c, y + 1)) set(c, y, AIR); else if (is(c, y, FLOWERS) && Mat.kind(get(c, y - 1)) != 1) set(c, y, AIR);
        sweep(); land = null; turn(k); for (double[] m : moods) { double x = m[0], z = m[1]; for (int q = 0; q < k; q++) { double t = x; x = z; z = -t; } climate(x, z, m[2], m[3]); } finish();
    }
}
