package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Parts for skerries and small islands of the second generation: ground from the owner's plan, tracks, roads with half steps, lamp niches, old trees, sheds. Nothing here hangs in the air. */
public class ShoreKit extends SmallKit {
    public final Sketch plan; /** Blocks per grid unit of the plan. */ public final double u; public final long sd;
    /** Grid coordinates of every column on the owner's plan. */
    public final double[] gx, gz;

    public ShoreKit(String strokes, double span, int n, int ny, long seed, int sea) { this(new Sketch(strokes, span, seed, .05, hash(seed, 7, 41) < .5, hash(seed, 3, 17) * TAU), n, ny, seed, sea); }
    public ShoreKit(Sketch s, int n, int ny, long seed, int sea) {
        super(n, ny, seed, sea); plan = s; u = s.unit(); sd = seed * 31 + 7; gx = new double[n2]; gz = new double[n2]; for (int c = 0; c < n2; c++) { double[] g = s.grid(X[c], Z[c]); gx[c] = g[0]; gz[c] = g[1]; }
        double[] a = s.point(5, 5), b = s.point(5, 9); yaw = Math.toDegrees(Math.atan2(-(b[0] - a[0]), b[1] - a[1])); // the picture looks at the plan the way it is drawn
    }
    /** Centred blocks of a place on the plan. */
    public double[] p(double x, double z) { return plan.point(x, z); }
    /** x, z, x, z ... on the plan as a smooth line of centred points. */
    public double[][] line(int steps, double... xz) { double[][] q = new double[xz.length / 2][]; for (int i = 0; i < q.length; i++) q[i] = p(xz[2 * i], xz[2 * i + 1]); return steps < 2 ? q : spline(q, steps); }
    /** x, height, z, x, height, z ... with places on the plan and heights in blocks above the sea, smoothed. */
    public double[][] climb(int steps, double... xyz) { double[][] q = new double[xyz.length / 3][]; for (int i = 0; i < q.length; i++) { double[] o = p(xyz[3 * i], xyz[3 * i + 2]); q[i] = new double[]{o[0], xyz[3 * i + 1], o[1]}; } return steps < 2 ? q : spline(q, steps); }
    public int cell(double[] q) { return cell(q[0], q[q.length - 1]); }

    // ---------------------------------------------------------------- tracks
    /** A line with, for every column, the distance along it in blocks (s) and the distance to its side (d, sign tells which). */
    public static final class Track {
        public final double[][] p; public final double[] s, d, at; public final double length;
        Track(Volume v, double[][] p) {
            this.p = p; at = new double[p.length]; for (int i = 1; i < p.length; i++) at[i] = at[i - 1] + hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]); length = at[p.length - 1]; s = new double[v.n2]; d = new double[v.n2];
            for (int c = 0; c < v.n2; c++) { double x = v.X[c], z = v.Z[c], best = 1e18; for (int i = 0; i + 1 < p.length; i++) { double ux = p[i + 1][0] - p[i][0], uz = p[i + 1][1] - p[i][1], L = ux * ux + uz * uz + 1e-9, t = ((x - p[i][0]) * ux + (z - p[i][1]) * uz) / L, k = clip(t, 0, 1), a = x - p[i][0] - k * ux, b = z - p[i][1] - k * uz, q = a * a + b * b; if (q < best) { best = q; s[c] = at[i] + k * Math.sqrt(L); d[c] = Math.sqrt(q) * (ux * b - uz * a < 0 ? -1 : 1); } } }
        }
        /** x, z and the unit direction at a distance along the line. */
        public double[] on(double q) { q = clip(q, 0, length); int i = 0; while (i < p.length - 2 && at[i + 1] < q) i++; double L = at[i + 1] - at[i], k = (q - at[i]) / Math.max(L, 1e-9), ux = (p[i + 1][0] - p[i][0]) / Math.max(L, 1e-9), uz = (p[i + 1][1] - p[i][1]) / Math.max(L, 1e-9); return new double[]{p[i][0] + (p[i + 1][0] - p[i][0]) * k, p[i][1] + (p[i + 1][1] - p[i][1]) * k, ux, uz}; }
        /** A point beside the line: side as in d. */
        public double[] beside(double q, double side) { double[] o = on(q); return new double[]{o[0] - o[3] * side, o[1] + o[2] * side}; }
    }
    public Track track(double[][] p) { return new Track(this, p); }
    /** Smooth value from a table of (position, value) pairs. */
    public static double pick(double s, double... t) { int n = t.length / 2; if (s <= t[0]) return t[1]; for (int i = 1; i < n; i++) if (s <= t[2 * i]) return t[2 * i - 1] + (t[2 * i + 1] - t[2 * i - 1]) * sm(t[2 * i - 2], t[2 * i], s); return t[2 * n - 1]; }

    // ---------------------------------------------------------------- ground
    /** Broken rock or ice face: one offset (-1..1) for every flat facet of about this many blocks, so that walls are planes with edges instead of noise. */
    public double[] facets(double size, int salt) {
        return field((x, z, c) -> { double a = x + 2.5 * fbm(x / 9, z / 9, sd + salt, 2), b = z + 2.5 * fbm(x / 9, z / 9, sd + salt + 1, 2); long i = (long) Math.floor(a / size), j = (long) Math.floor(b / size); double best = 1e9, v = 0; for (long p = i - 1; p <= i + 1; p++) for (long q = j - 1; q <= j + 1; q++) { double e = (p + hash(p, q, sd + salt + 2)) * size - a, f = (q + hash(p, q, sd + salt + 3)) * size - b, w = e * e + f * f; if (w < best) { best = w; v = hash(p, q, sd + salt + 4) * 2 - 1; } } return v; });
    }
    public boolean solidAt(int c, int y) { if (y < 0) return true; if (y >= ny) return false; int k = Mat.kind(get(c, y)); return (k == 1 || k == 3) && tag[c * ny + y] != WILD; }
    /** Height above the sea where feet stand, looking through preview trees. */
    public int feet(double x, double z) { int c = cell(x, z), y = ny - 1; while (y > 0 && !solidAt(c, y)) y--; return y + 1 - sea; }

    /** The same below a ceiling: first floor at or under a height. */
    public int feetUnder(double x, double z, int from) { int c = cell(x, z), y = Math.min(ny - 1, from + sea); while (y > 0 && !solidAt(c, y)) y--; return y + 1 - sea; }

    /**
     * A way to walk along (x, height of the feet, z) points. Cuts headroom, fills what is missing below down to solid ground (at most under blocks), and lays half steps where the height is between two blocks.
     * half: exact state of a block half as high ("minecraft:spruce_slab"), or null. The line must not cross itself seen from above: split it.
     */
    public void road(double[][] p, double wide, int head, int under, Mat top, Mat fill, String half) {
        double x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9; double[][] f = new double[p.length][]; double[] ys = new double[p.length]; for (int i = 0; i < p.length; i++) { f[i] = new double[]{p[i][0], p[i][2]}; ys[i] = p[i][1]; x0 = Math.min(x0, p[i][0]); x1 = Math.max(x1, p[i][0]); z0 = Math.min(z0, p[i][2]); z1 = Math.max(z1, p[i][2]); }
        Near n = new Near(); for (int c = 0; c < n2; c++) {
            double x = X[c], z = Z[c]; if (x < x0 - wide || x > x1 + wide || z < z0 - wide || z > z1 + wide) continue; Grid.seg(x, z, f, n); if (n.d > wide || n.d > .9 && (n.t <= 0 || n.t >= 1)) continue;
            double q = along(n.t, ys) + .02; int lo = (int) Math.floor(q), y = lo + sea; boolean step = half != null && q - lo >= .5; if (q - lo >= .5 && !step) { lo++; y++; } if (y < 2 || y + head + 1 >= ny) continue;
            for (int k = y; k < y + head + (step ? 1 : 0); k++) if (k >= sea || get(c, k) != 0) { blocks.remove(c * ny + k); set(c, k, AIR); } if (top != null) { blocks.remove(c * ny + y - 1); set(c, y - 1, top); } for (int k = y - (top == null ? 1 : 2); k >= Math.max(1, y - under); k--) { if (solidAt(c, k)) break; set(c, k, fill); }
            if (step) block(c, y, half, half.contains(":snow[") ? LEAVES_PALE : top == null ? fill : top);
        }
    }

    /** Middle and room of the widest level dry ground where ok holds, or null when it is narrower than min each way. Ask before trees are planted. */
    public double[] flat(boolean[] ok, int min, int max) {
        double[] f = real(floor()), bad = field((x, z, c) -> ok[c] && f[c] >= sea ? 0 : 1), got = null;
        while (min <= max) { int R = min + max + 1 >> 1, k = 2 * R + 1; double[] hi = maximum(f, k), lo = minimum(f, k), b = maximum(bad, k); int best = -1; for (int c = 0; c < n2; c++) if (b[c] == 0 && hi[c] - lo[c] <= 2 && (best < 0 || hi[c] - lo[c] < hi[best] - lo[best])) best = c; if (best >= 0) { got = new double[]{X[best], Z[best], R}; min = R + 1; } else max = R - 1; } return got;
    }
    /** Keeps the top two blocks of water free of weed, so that a raft floats over it. */
    public void trim() { for (int c = 0; c < n2; c++) for (int y = sea - 2; y < sea; y++) if (is(c, y, KELP)) set(c, y, WATER); }

    // ---------------------------------------------------------------- skerries: a whole rock in a few calls
    /** What sets one seed of a rock apart from the next: mirrored, turned, larger or smaller, higher or lower, points of the plan moved, bits of coast fallen in or left standing off shore. */
    private record Own(boolean flip, double turn, double size, double tall) {}
    private static Own own(long seed) { Rng q = new Rng(seed * 7919 + 101); q.random(); return new Own(q.random() < .5, q.random() * TAU, q.uniform(.90, 1.10), q.uniform(.85, 1.17)); }
    /** Where the picture from the deck is taken, if not beside the berth. */
    public double[] eye;
    /** Factor for heights on this rock, .85 .. 1.17. */
    public double tall = 1;
    /** Kit for a small rock: grid with room for its foot, sea at 24, high = room above the water. */
    public static ShoreKit skerry(String strokes, int span, long seed, int high) { Own o = own(seed); return rock(new Sketch(strokes, span * o.size, seed, .11, o.flip, o.turn), span, seed, high, o); }
    /** The same, turned so that the line between two places of the plan runs along a compass axis: for things built of ribs, frames and beams that must read cleanly. */
    public static ShoreKit skerry(String strokes, int span, long seed, int high, String from, String to) {
        Own o = own(seed); double dx = to.charAt(0) - from.charAt(0), dz = to.charAt(1) - from.charAt(1), a = Math.atan2(dz, o.flip ? -dx : dx), t = Math.floor(o.turn / TAU * 4) * Math.PI / 2 - a; return rock(new Sketch(strokes, span * o.size, seed, .08, o.flip, t), span, seed, high, o);
    }
    private static ShoreKit rock(Sketch s, int span, long seed, int high, Own o) { ShoreKit I = new ShoreKit(s, span + 56, 24 + high, seed, 24); I.varied = true; I.tall = o.tall; I.pitch = 24; I.zoom = 1.25; I.atY = high * .22; return I; }
    /** Kit for a small island of the register: as varied from seed to seed as a skerry, with a deeper sea if wanted. from, to: the line of the plan to lay along a compass axis, or null. */
    public static ShoreKit isle(String strokes, int span, long seed, int high, int sea, String from, String to) {
        Own o = own(seed); double size = 1 + (o.size - 1) * .7; Sketch k; if (from == null) k = new Sketch(strokes, span * size, seed, .09, o.flip, o.turn); else { double dx = to.charAt(0) - from.charAt(0), dz = to.charAt(1) - from.charAt(1), a = Math.atan2(dz, o.flip ? -dx : dx); k = new Sketch(strokes, span * size, seed, .07, o.flip, Math.floor(o.turn / TAU * 4) * Math.PI / 2 - a); }
        ShoreKit I = new ShoreKit(k, (int) (span * 1.07) + 58, sea + high, seed, sea); I.varied = true; I.tall = o.tall; I.pitch = 27; I.zoom = 1.15; I.atY = high * .15; return I;
    }
    private boolean varied;
    /** Land with a beach: beach blocks of gentle shore, then per blocks for every unit of the plan, rolling by rough; under water a broken floor down to deep. */
    public double[] country(double[] s, double[] e, double beach, double per, double rough) {
        double[] n = field((x, z, c) -> fbm(x / 17, z / 17, sd + 21, 3)), m = field((x, z, c) -> fbm(x / 7, z / 7, sd + 22, 2)); return field((x, z, c) -> { if (s[c] > 0) { double q = sm(beach * .5, beach + 9, e[c]); return .75 + .15 * Math.min(e[c], beach) + q * Math.max(-.4, per * tall * s[c] + rough * (n[c] + .3 * m[c])); } double o = -e[c] + 2 * m[c]; return Math.max(2 - sea, pick(o, 0, -.7, 5, -1.9, 10, -3.2, 15, -7, 22, -11, 32, 2 - sea)); });
    }
    /** Rounded stones, alone and in families, on ground that ok allows. */
    public int boulders(int n, Test ok, double big, Mat... m) { int k = 0; for (int i = 0; i < n * 40 && k < n; i++) { int c = r.integers(n2); if (!ok.at(X[c], Z[c], c) || tag[c * ny + floor(c)] == BUILT) continue; k++; int fam = 1 + r.integers(3); for (int j = 0; j < fam; j++) { double R = big * r.uniform(.45, 1) / (1 + .5 * j), a = r.uniform(0, TAU), x = X[c] + Math.cos(a) * big * 1.7 * j, z = Z[c] + Math.sin(a) * big * 1.7 * j; if (feet(x, z) > 0 && tag[cell(x, z) * ny + floor(cell(x, z))] != BUILT) lump(x, z, R, R * r.uniform(.8, 1.5), m[r.integers(m.length)], r.random() < .4); } } return k; }
    /** Points of a climb round a rock: at radius rad(y) from k, from bearing a0, turning by sweep, from height y0 to y1. */
    public double[][] helix(double[] k, java.util.function.DoubleUnaryOperator rad, double a0, int turn, double sweep, double y0, double y1, int n) { double[][] p = new double[n][]; for (int i = 0; i < n; i++) { double t = i / (n - 1.), a = a0 + turn * sweep * t, y = y0 + (y1 - y0) * t, R = rad.applyAsDouble(y); p[i] = new double[]{k[0] + Math.cos(a) * R, y, k[1] + Math.sin(a) * R}; } return p; }
    /** Clusters and buds of amethyst on the walls of a hollow, clear of the way at its floor; under some of them the wall glows. */
    public void crystals(double x, double z, int y, double rad, Mat wall, double density) {
        int[][] D = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}; built(() -> { for (int c = 0; c < n2; c++) if (hypot(X[c] - x, Z[c] - z) < rad) for (int k = y + sea + 2; k < y + sea + 7; k++) { if (get(c, k) != 0) continue; /* the two lowest blocks stay free: nobody walks through a cluster */ for (int[] d : D) { int o = c - d[0] - d[1] * nx; if (is(o, k, wall) && hash(c, k, sd + 81) < density) { if (hash(c, k, sd + 82) < .6) set(o, k, AMETHYST); block(c, k, "minecraft:" + (hash(c, k, sd + 83) < .5 ? "amethyst_cluster" : "large_amethyst_bud") + "[facing=" + face(d[0], d[1]) + "]", LEAVES_PALE); break; } } } });
    }
    /** A palm: a bowed trunk and eight fronds that hang. */
    /** No tree grows on the crown of another: whether what carries this column is leaves or a bough. */
    boolean crowned(double x, double z) { int c = cell(x, z), y = feet(x, z) - 1 + sea; String n = Mat.of(get(c, y)).name(); return n.startsWith("LEAVES") || n.startsWith("LOG"); }
    public void palm(double x, double z, double tall, double lean, double a) { if (crowned(x, z)) return;
        int y = feet(x, z); double tx = x + Math.cos(a) * lean, tz = z + Math.sin(a) * lean; built(() -> { wire(new double[][]{{x, y - 1.5, z}, {x + Math.cos(a) * lean * .15, y + tall * .45, z + Math.sin(a) * lean * .15}, {x + Math.cos(a) * lean * .5, y + tall * .8, z + Math.sin(a) * lean * .5}, {tx, y + tall, tz}}, "jungle_log[axis={a}]", LOG);
            for (int i = 0; i < 8; i++) { double q = a + i * TAU / 8 + .2, L = r.uniform(3.4, 5); int px = 0, pz = 0, py = 0; for (double t = .5; t <= L; t += .5) { int X0 = (int) Math.floor(tx + Math.cos(q) * t), Z0 = (int) Math.floor(tz + Math.sin(q) * t), Y0 = (int) Math.floor(y + tall + 1 + .5 * Math.sin(t / L * 2.4) * 1.6 - .13 * t * t); put(X0 + .5, Y0, Z0 + .5, LEAVES_JUNGLE, false); if (t > .5 && (X0 != px || Z0 != pz)) { put(X0 + .5, py, Z0 + .5, LEAVES_JUNGLE, false); if (X0 != px && Z0 != pz) put(X0 + .5, py, pz + .5, LEAVES_JUNGLE, false); for (int k = Math.min(py, Y0); k <= Math.max(py, Y0); k++) put(X0 + .5, k, Z0 + .5, LEAVES_JUNGLE, false); } px = X0; pz = Z0; py = Y0; } } put(tx, y + tall + 1, tz, LEAVES_JUNGLE, false); });
    }
    /** A mangrove as big as a house: a trunk lifted clear on arched roots, a wide flat crown. rad = how far the roots reach. */
    public void mangrove(double x, double z, double tall, double rad, double crown) { if (crowned(x, z)) return;
        int y = Math.max(1, feet(x, z)); double lift = rad * .75, la = r.uniform(0, TAU), fx = x + Math.cos(la) * 1.5, fz = z + Math.sin(la) * 1.5; int n = 6 + r.integers(3); double a0 = r.uniform(0, TAU); built(() -> { tube(new double[][]{{x, y + lift - 1, z}, {fx, y + tall, fz}}, new double[]{1.6, 1.15}, LOG); for (int i = 0; i < n; i++) { double a = a0 + i * TAU / n + r.uniform(-.25, .25), R = rad * r.uniform(.75, 1.15), ex = x + Math.cos(a) * R, ez = z + Math.sin(a) * R; int g = feetUnder(ex, ez, y); tube(spline(new double[][]{{x, y + lift, z}, {x + Math.cos(a) * R * .55, y + lift * .82, z + Math.sin(a) * R * .55}, {ex, g - 2, ez}}, 5), 1.0, LOG); }
            for (int i = 0; i < 5; i++) { double a = a0 + i * TAU / 5 + r.uniform(-.3, .3), R = crown * r.uniform(.45, .75); tube(new double[][]{{fx, y + tall * .8, fz}, {fx + Math.cos(a) * R, y + tall + 1.5, fz + Math.sin(a) * R}}, new double[]{1, .9}, LOG); cloud(fx + Math.cos(a) * R, y + tall + 2.5, fz + Math.sin(a) * R, crown * r.uniform(.48, .62), LEAVES); } cloud(fx, y + tall + 3, fz, crown * .6, LEAVES); });
    }
    /** Exact block for a material this rock is made of; states with axis become upright. */
    public void looks(Object... p) { for (int i = 0; i < p.length; i += 2) look((Mat) p[i], "minecraft:" + p[i + 1]); }
    /** The timbers of a ship: f from bow (-N) to stern (+N), keel at the lot's level, side planks where shut allows. Ribs of stairs every three blocks. */
    public void hull(Lot L, int N, double W, int H, java.util.function.BiPredicate<Integer, Integer> shut, String plank, String rail, String rib) {
        String ax = L.dx == 0 ? "z" : "x"; built(() -> { for (int f = -N; f <= N; f++) { double k = Math.abs(f) / (double) N, w = f < 0 ? W * Math.pow(Math.max(0, 1 - Math.pow(k, 1.9)), .8) : W * (1 - .42 * k * k); int sheer = H + (f < -N * .7 ? 2 : f < -N * .4 ? 1 : f > N * .7 ? 1 : 0); L.state(0, 0, f, "dark_oak_log[axis=" + ax + "]", LOG_DARK);
            for (int j = 1; j <= sheer; j++) { int hw = (int) Math.round(w * Math.min(1, .45 + .75 * j / H)), in = j == 1 ? 0 : (int) Math.round(w * Math.min(1, .45 + .75 * (j - 1) / H)); for (int d = -1; d < 2; d += 2) { if (shut.test(d * j, f)) for (int a = Math.min(in, hw); a <= hw; a++) if (j == 1 || a >= hw || a > in) L.state(d * a, j, f, j == sheer ? rail : plank, PLANKS_DARK); if (Math.floorMod(f, 3) == 0 && hw > 0) L.state(d * Math.max(1, j == 1 ? hw : hw - (shut.test(d * j, f) ? 1 : 0)), j, f, shut.test(d * j, f) && j > 1 ? rib : "stripped_spruce_log[axis=y]", LOG_DARK); if (Math.floorMod(f, 3) == 0) for (int a = 0; a <= hw && j == 1; a++) if (!shut.test(d, f)) L.state(d * a, 1, f, "stripped_spruce_log[axis=" + (L.dx == 0 ? "x" : "z") + "]", LOG_DARK); } } }
            for (int j = 1; j < H + 3; j++) { L.state(0, j, -N, "dark_oak_log[axis=y]", LOG_DARK); L.state(0, j, N, "dark_oak_log[axis=y]", LOG_DARK); } });
    }
    /** Levels a place for a house: feet at y, half across, deep back from the front of the lot; what is missing below is filled. */
    public void plot(Lot q, int y, int half, int deep, Mat fill) { for (int a = -half; a <= half; a++) for (int f = -deep; f <= 2; f++) { int c = cell(q.px(a, f), q.pz(a, f)); pile(X[c], y - 1, Z[c], fill); for (int j = y; j < y + 9; j++) { blocks.remove(c * ny + j + sea); set(c, j + sea, AIR); } } }
    /** A small camp: a cold or warm fire, logs to sit on, a sail for a roof. */
    public void camp(double x, double z, boolean lit) { int y = feet(x, z); Lot L = new Lot(x, z, y, r.random() < .5 ? 1 : -1, 0); built(() -> { pile(x, y - 1, z, COBBLE()); add(x, y, z, "campfire[lit=" + lit + "]", TORCH); for (int f = -1; f < 2; f++) for (int d = -1; d < 2; d += 2) if (feet(L.px(2 * d, f), L.pz(2 * d, f)) == y) L.state(2 * d, 0, f, "stripped_oak_log[axis=" + (L.dx == 0 ? "z" : "x") + "]", LOG); if (feet(L.px(0, 3), L.pz(0, 3)) == y) L.state(0, 0, 3, "barrel[facing=up]", PLANKS); }); }
    private static Mat COBBLE() { return STONE; }
    /** Height on the plan (0 = shore) with a coast broken by the sea, amp blocks in and out. No two seeds keep the same coast: it is bent in the large, one to three pieces have fallen in, and some rocks stand off it. */
    public double[] outline(double amp) {
        double[] s = field((x, z, c) -> plan.at(x + amp * fbm(x / 9, z / 9, sd + 1, 3) + 9 * fbm(x / 26, z / 26, sd + 11, 1), z + amp * fbm(x / 9, z / 9, sd + 2, 3) + 9 * fbm(x / 26, z / 26, sd + 12, 1))); if (!varied) return s;
        Rng q = new Rng(seed * 104729 + 7); double[] e = sdist(mask((x, z, c) -> s[c] > 0)); double big = Math.max(1, nx / 130.); int bites = 1 + q.integers(big > 1.2 ? 5 : 3), rocks = q.integers(big > 1.2 ? 7 : 4);
        for (int i = 0, n = 0; i < 60 && n < bites; i++) { int b = q.integers(n2); if (e[b] < 0 || e[b] > 2.5) continue; n++; double R = big * q.uniform(3.5, 6.5), x0 = X[b], z0 = Z[b]; edit(s, (v, x, z, c) -> { double d = hypot(x - x0, z - z0) + 1.5 * fbm(x / 5, z / 5, sd + 13, 2); return d < R + 2 ? Math.min(v, (d - R) * .35) : v; }); }
        for (int i = 0, n = 0; i < 90 && n < rocks; i++) { int b = q.integers(n2); if (e[b] > -5 || e[b] < -11 * big || hypot(X[b], Z[b]) > nx / 2. - 17) continue; n++; double R = big * q.uniform(2.2, 4.6), T = q.uniform(.8, 3.6), x0 = X[b], z0 = Z[b]; edit(s, (v, x, z, c) -> { double d = hypot(x - x0, z - z0) + 1.2 * fbm(x / 4, z / 4, sd + 14, 2); return d < R ? Math.max(v, T * (1 - d * d / (R * R)) + .05) : v; }); }
        return s;
    }
    /** What the sea left on the shore: logs, crates, rounded stones, a post with a rope end; another handful on every seed. */
    private void flotsam(double[] b) {
        Rng q = new Rng(seed * 15485863 + 3); boolean cold = temp < -.5; int n = (3 + q.integers(6)) * Math.max(1, nx / 110); built(() -> { for (int i = 0, k = 0; i < 400 && k < n; i++) { int c = q.integers(n2), y = floor(c); double x = X[c], z = Z[c]; if (y < sea || y > sea + 1 || tag[c * ny + y] == BUILT || blocks.containsKey(c * ny + y) || get(c, y + 1) != 0 || hypot(x - b[0], z - b[1]) < 5) continue; int t = q.integers(5); boolean ew = q.random() < .5; k++;
            if (t < 2) { int L = 2 + q.integers(3); for (int p = 0; p < L; p++) { int d = cell(x + (ew ? p : 0), z + (ew ? 0 : p)); if (floor(d) != y || get(d, y + 1) != 0) break; block(d, y + 1, "minecraft:stripped_" + (cold ? "spruce" : "oak") + "_log[axis=" + (ew ? "x" : "z") + "]", LOG); } }
            else if (t == 2) block(c, y + 1, "minecraft:barrel[facing=" + (ew ? "up" : "east") + "]", PLANKS); else if (t == 3) { block(c, y + 1, "minecraft:mossy_cobblestone", BRICK_MOSSY); int d = cell(x + 1, z); if (floor(d) == y && get(d, y + 1) == 0) block(d, y + 1, "minecraft:cobblestone_slab", STONE); }
            else { for (int j = 1; j < 3; j++) block(c, y + j, "minecraft:stripped_spruce_log[axis=y]", LOG_DARK); block(c, y + 3, "minecraft:spruce_fence", LOG_DARK); } } });
    }
    /** Blocks from the shore, + on land. */
    public double[] shore(double[] s) { return sdist(mask((x, z, c) -> s[c] > 0)); }
    /** Rock rising per blocks for every unit of the plan, sinking away in uneven steps below the water. rough = height of its facets. */
    public double[] crag(double[] s, double[] e, double per, double rough) {
        double[] f = facets(7, 31), g = facets(4, 41); return field((x, z, c) -> { double o = -e[c] + 2 * fbm(x / 7, z / 7, sd + 5, 2); return s[c] > 0 ? .7 + per * tall * s[c] + rough * (f[c] + .5 * g[c]) * Math.min(1, e[c] / 4) : Math.max(2 - sea, pick(o, 0, -.7, 2, -2, 6, -3.2, 9, -6, 14, -8, 24, -18, 34, -22) + rough * .4 * f[c]); });
    }
    /** Breaks slopes into ledges that all dip the same way: size = height of a ledge, dip = blocks of tilt per block along (cos a, sin a). */
    public double[] ledges(double[] h, double size, double dip, double a, double mix) { double cx = Math.cos(a) * dip, cz = Math.sin(a) * dip; return edit(h, (v, x, z, c) -> { if (v < .6) return v; double t = x * cx + z * cz, q = v - t, b = Math.floor(q / size) * size; return Math.max(.6, v * (1 - mix) + mix * (b + size * sm(.55, 1, (q - b) / size) + t)); }); }
    /** Paints rock (one material) in tilted beds: list of materials, thick blocks each. */
    public void beds(Mat only, double thick, double dip, double a, Mat... m) { double cx = Math.cos(a) * dip, cz = Math.sin(a) * dip; paint((c, y, k) -> { if (k != only.id) return null; double q = y - sea - X[c] * cx - Z[c] * cz + 1.1 * fbm(X[c] / 14, Z[c] / 14, sd + 6, 2); return m[Math.floorMod((int) Math.floor(q / thick), m.length)]; }); }
    /**
     * Where one comes ashore: from the plan's landing point outward. Grades a small level place at the water's edge and dredges a berth and a lane for a raft. Call on the height field.
     * Returns {shore x, z, berth x, z, outward x, z}.
     */
    public double[] berth(double[] h, double[] at) {
        double[] f = h.clone(); int b = best((x, z, c) -> f[c] > .4 && f[c] < 9 && open(f, c), (x, z, c) -> hypot(x - at[0], z - at[1])); double sx = X[b], sz = Z[b], ox = 0, oz = 0; for (int i = 0; i < 48; i++) { double q = i * TAU / 48; int w = 0; for (int k = 2; k < 26; k++) if (f[cell(sx + Math.cos(q) * k, sz + Math.sin(q) * k)] < 0) w++; double k = Math.pow(w / 24., 3); ox += k * Math.cos(q); oz += k * Math.sin(q); } double l = Math.max(hypot(ox, oz), 1e-6), dx = ox / l, dz = oz / l;
        edit(h, (v, x, z, c) -> { double a = (x - sx) * dx + (z - sz) * dz, w = Math.abs(-(x - sx) * dz + (z - sz) * dx) + 1.2 * fbm(x / 5, z / 5, sd + 7, 2); if (a > 3 && w < 6.5 + .12 * a) v = Math.min(v, -4.2 + 3 * sm(4.5, 7, w)); double d = hypot(x - sx + dx * 2, z - sz + dz * 2); if (d < 7 && a < 3.4 && v > -3) { double k = 1 - sm(3, 7, d); v = v * (1 - k) + k * clip(1.2 - a * .28, a > 2 ? -.8 : .7, 2.4); } return v; });
        return new double[]{sx - dx * 1.5, sz - dz * 1.5, sx + dx * 9.5, sz + dz * 9.5, dx, dz};
    }
    /** Like berth, but moves along the shore from at until a raft has a straight way out to the open sea: for islands with bays and off-lying rocks. */
    public double[] moor(double[] h, double[] at) {
        List<Integer> q = new ArrayList<>(); for (int c = 0; c < n2; c++) if (h[c] > .4 && h[c] < 9 && hypot(X[c] - at[0], Z[c] - at[1]) < 60 && open(h, c)) q.add(c); q.sort(Comparator.comparingDouble(c -> hypot(X[c] - at[0], Z[c] - at[1]))); double best = 1e9; double[] to = at;
        for (int c : q) { double far = hypot(X[c] - at[0], Z[c] - at[1]); if (far >= best) break; double ox = 0, oz = 0; for (int i = 0; i < 48; i++) { double a = i * TAU / 48; int w = 0; for (int k = 2; k < 26; k++) if (h[cell(X[c] + Math.cos(a) * k, Z[c] + Math.sin(a) * k)] < 0) w++; double k = Math.pow(w / 24., 3); ox += k * Math.cos(a); oz += k * Math.sin(a); } double l = Math.max(hypot(ox, oz), 1e-6), dx = ox / l, dz = oz / l; double ex = X[c] + dx * 26, ez = Z[c] + dz * 26; int shut = Math.max(Math.abs(ex), Math.abs(ez)) > nx / 2. - 8 ? 40 : 0; /* room for a pier inside the grid */ for (int k = 4; k < 110; k += 2) for (int w = -5; w <= 5; w += 5) if (h[cell(X[c] + dx * k - dz * w, Z[c] + dz * k + dx * w)] > -2.2) shut += k < 12 ? 0 : 2; if (far + shut < best) { best = far + shut; to = new double[]{X[c], Z[c]}; } }
        return berth(h, to);
    }
    private boolean open(double[] f, int c) { int i = c % nx, j = c / nx; if (i < 2 || j < 2 || i > nx - 3 || j > nz - 3) return false; return f[c + 1] < 0 || f[c - 1] < 0 || f[c + nx] < 0 || f[c - nx] < 0; }
    /** Column with the lowest cost among those ok accepts, or -1. */
    public int best(Test ok, Cell cost) { int b = -1; double m = 1e18; for (int c = 0; c < n2; c++) if (ok.at(X[c], Z[c], c)) { double q = cost.at(X[c], Z[c], c); if (q < m) { m = q; b = c; } } return b; }
    /** Declares what berth() made: landing, raft, the sail route, cameras from the deck and from farther out. */
    public void ashore(double[] b, double[] sight, double sy) {
        if (varied) flotsam(b); join(); foothold(b); held();
        int c = best((x, z, q) -> { int y = floor(q); return y >= sea && y < sea + 4 && Mat.kind(get(q, Math.min(ny - 1, y + 1))) != 2; }, (x, z, q) -> hypot(x - b[0], z - b[1])); landing(X[c], Z[c], 4); raft(b[2], b[3]); mustSail("berth", b[2], b[3], 5);
        double k0 = (sight[0] - b[2]) * -b[5] + (sight[1] - b[3]) * b[4] > 0 ? 1 : -1, ex = b[2] + b[4] * 10 - b[5] * 14 * k0, ez = b[3] + b[5] * 10 + b[4] * 14 * k0; camera("deck", eye != null ? eye : new double[]{ex, ez}, 3, sight, sy); camera("ashore", new double[]{X[c], Z[c]}, floor(c) + 1 - sea, sight, sy); camera("far", new double[]{b[2] + b[4] * 34 - b[5] * 22, b[3] + b[5] * 34 + b[4] * 22}, 4, sight, sy * .7);
    }
    public double[] land() { for (Anchor a : anchors) if (a.kind().equals(Anchor.LANDING)) return new double[]{a.x(), a.z()}; throw new IllegalStateException("no landing"); }
    /** A walk from the landing to a place at a height, required. */
    public void reach(String name, double x, double y, double z, double r) { double[] l = land(); mustWalk(name, l[0], l[1], x, y, z, r); }
    /** Path from the landing to a point, laid on the ground as it is and dug in where it is too steep. Only surface blocks of these grounds are repainted; null = keep the ground. */
    public double[][] trail(double[][] q, double wide, Mat top, Mat fill, String half) {
        int m = q.length; double[] y = new double[m], at = new double[m]; for (int i = 0; i < m; i++) { y[i] = Math.max(1, feet(q[i][0], q[i][1])); if (i > 0) at[i] = at[i - 1] + hypot(q[i][0] - q[i - 1][0], q[i][1] - q[i - 1][1]); }
        for (int i = 1; i < m; i++) y[i] = Math.min(y[i], y[i - 1] + .8 * (at[i] - at[i - 1])); for (int i = m - 2; i >= 0; i--) y[i] = Math.min(y[i], y[i + 1] + .8 * (at[i + 1] - at[i])); double[][] p = new double[m][]; for (int i = 0; i < m; i++) p[i] = new double[]{q[i][0], y[i], q[i][1]}; road(p, wide, 5, 40, top, fill, half); return p;
    }

    // ---------------------------------------------------------------- things made of single blocks
    /** What stands at a step along a wire: position 0..1 and the direction it runs in ("x", "y" or "z"). Null leaves the block as it is. */
    public interface Bit { String at(double t, String axis); }
    /** Lays blocks one after another so that every one shares a face with the last: ribs, chains, pipes, ropes. Points are x, y, z. */
    public void wire(double[][] p, Bit b, Mat m) {
        built(() -> { int px = 0, py = 0, pz = 0; boolean first = true; double L = 0, run = 0; for (int i = 1; i < p.length; i++) L += Math.sqrt(sq(p[i][0] - p[i - 1][0]) + sq(p[i][1] - p[i - 1][1]) + sq(p[i][2] - p[i - 1][2]));
            for (int i = 1; i < p.length; i++) { double l = Math.sqrt(sq(p[i][0] - p[i - 1][0]) + sq(p[i][1] - p[i - 1][1]) + sq(p[i][2] - p[i - 1][2])); int n = Math.max(1, (int) (l * 5)); for (int k = 0; k <= n; k++) { double t = k / (double) n, x = p[i - 1][0] + (p[i][0] - p[i - 1][0]) * t, y = p[i - 1][1] + (p[i][1] - p[i - 1][1]) * t, z = p[i - 1][2] + (p[i][2] - p[i - 1][2]) * t; int X = (int) Math.floor(x), Y = (int) Math.floor(y), Z = (int) Math.floor(z); double f = (run + l * t) / Math.max(L, 1e-9);
                if (first) { lay(X, Y, Z, b.at(0, axis(p, i)), m); first = false; px = X; py = Y; pz = Z; continue; } int guard = 0; while ((px != X || py != Y || pz != Z) && guard++ < 9) { String a; if (py != Y && (Math.abs(p[i][1] - p[i - 1][1]) >= .5 * l || px == X && pz == Z)) { py += Integer.signum(Y - py); a = "y"; } else if (px != X && (pz == Z || Math.abs(p[i][0] - p[i - 1][0]) >= Math.abs(p[i][2] - p[i - 1][2]))) { px += Integer.signum(X - px); a = "x"; } else if (pz != Z) { pz += Integer.signum(Z - pz); a = "z"; } else { py += Integer.signum(Y - py); a = "y"; } lay(px, py, pz, b.at(f, a), m); } } run += l; } });
    }
    private static double sq(double a) { return a * a; }
    private static String axis(double[][] p, int i) { double a = Math.abs(p[i][0] - p[i - 1][0]), b = Math.abs(p[i][1] - p[i - 1][1]), c = Math.abs(p[i][2] - p[i - 1][2]); return b >= a && b >= c ? "y" : a >= c ? "x" : "z"; }
    private void lay(int x, int y, int z, String s, Mat m) { if (s != null) block(x + .5, y, z + .5, "minecraft:" + s, m); }
    /** The same with one block all the way; {a} is replaced by the axis. */
    public void wire(double[][] p, String state, Mat m) { wire(p, (t, a) -> state.replace("{a}", a), m); }
    /** A curved bone, beam or horn in one upright plane: points are (a, y) steps from an origin, thick at each end in blocks. Drawn whole, so the curve is smooth and every part touches the next. state: "{a}" = axis. */
    public void curve(Lot L, int f, double[][] p, double t0, double t1, String state, Mat m) {
        double a0 = 1e9, a1 = -1e9, b0 = 1e9, b1 = -1e9; for (double[] q : p) { a0 = Math.min(a0, q[0]); a1 = Math.max(a1, q[0]); b0 = Math.min(b0, q[1]); b1 = Math.max(b1, q[1]); } Near n = new Near(); String side = L.dx == 0 ? "x" : "z";
        for (int a = (int) Math.floor(a0) - 2; a <= a1 + 2; a++) for (int h = (int) Math.floor(b0) - 2; h <= b1 + 2; h++) { Grid.seg(a, h, p, n); if (n.d > t0 + (t1 - t0) * n.t) continue; double e = .02, u = clip(n.t + e, 0, 1), w = clip(n.t - e, 0, 1); int k = p.length - 1; double[] A = p[(int) Math.min(k, Math.ceil(u * k))], B = p[(int) Math.floor(w * k)]; L.state(a, h, f, state.replace("{a}", Math.abs(A[0] - B[0]) > Math.abs(A[1] - B[1]) ? side : "y"), m); }
    }
    /** Half steps where the ground rises by one block, so that rock looks worn and is easy to climb: stairs of this kind against the higher side. */
    public void soften(Test ok, String kind, Mat m, double density) {
        int[] f = floor(); int[][] D = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}; built(() -> { for (int c = 0; c < n2; c++) { int i = c % nx, j = c / nx; if (i < 1 || j < 1 || i > nx - 2 || j > nz - 2 || f[c] < sea || !ok.at(X[c], Z[c], c) || hash(c, 77, sd) > density || get(c, f[c] + 1) != 0 || tag[c * ny + f[c]] == BUILT) continue; int up = -1, n = 0; for (int k = 0; k < 4; k++) if (f[c + D[k][0] + D[k][1] * nx] == f[c] + 1) { up = k; n++; } if (n != 1 || f[c - D[up][0] - D[up][1] * nx] > f[c]) continue; block(c, f[c] + 1, "minecraft:" + kind + "_stairs[facing=" + face(D[up][0], D[up][1]) + "]", m); } });
    }
    /** Fans, corals and the like on the sides of rock under water. {f} = the side they look to. */
    public void fans(Test ok, String[] states, double density, int y0, int y1) {
        int[][] D = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}; for (int c = 0; c < n2; c++) { int i = c % nx, j = c / nx; if (i < 1 || j < 1 || i > nx - 2 || j > nz - 2 || !ok.at(X[c], Z[c], c)) continue; for (int y = y0; y <= y1; y++) { if (!is(c, y + sea, fluid) || hash(c, y, sd + 78) > density) continue; int k = (int) (hash(c, y, sd + 79) * 4), o = c + D[k][0] + D[k][1] * nx; if (solidAt(o, y + sea) && !blocks.containsKey(o * ny + y + sea)) block(c, y + sea, "minecraft:" + states[(int) (hash(c, y, sd + 80) * states.length)].replace("{f}", face(-D[k][0], -D[k][1])), KELP); } }
    }
    /** Fills down from a place to the first rock, so that nothing hangs. */
    public void pile(double x, int y, double z, Mat m) { int c = cell(x, z); for (int j = y + sea; j > 0 && !solidAt(c, j); j--) set(c, j, m); }
    /** Chest in the water: it fills with sea, its loot does not mind. */
    public void sunken(double x, int y, double z, String tier) { chest(x, y, z, tier); block(x, y, z, "minecraft:chest[waterlogged=true]", CHEST); int c = cell(x, z); for (int k = 1; k < 3; k++) if (y + k < 0 && solidAt(c, y + k + sea)) set(c, y + k + sea, WATER); }
    /** Exact block, if there is nothing solid yet. */
    public void add(double x, double y, double z, String state, Mat m) { if (!solidAt(cell(x, z), (int) Math.floor(y) + sea)) block(x, Math.floor(y), z, "minecraft:" + state, m); }
    /** Blocks standing on the sea floor under a point: where a pile or a wreck would rest. */
    public int bedAt(double x, double z) { return feet(x, z); }

    // ---------------------------------------------------------------- exact blocks
    /** Compass word for a direction. */
    public static String face(double dx, double dz) { return Math.abs(dx) > Math.abs(dz) ? dx > 0 ? "east" : "west" : dz > 0 ? "south" : "north"; }
    /** Stairs whose high side looks toward (dx, dz); under = hung upside down. */
    public void stairs(double x, double y, double z, String kind, double dx, double dz, boolean under, Mat m) { block(x, y, z, "minecraft:" + kind + "_stairs[facing=" + face(dx, dz) + ",half=" + (under ? "top" : "bottom") + "]", m); }
    public void slab(double x, double y, double z, String kind, boolean upper, Mat m) { block(x, y, z, "minecraft:" + kind + "_slab[type=" + (upper ? "top" : "bottom") + "]", m); }
    /** Snow lying n eighths high; only on ground, and never on more than it can carry. */
    public void drift(double x, double z, int n) { int y = feet(x, z), c = cell(x, z); if (y < 1 || y + sea >= ny || get(c, y + sea) != 0 || blocks.containsKey(c * ny + y + sea - 1)) return; block(c, y + sea, "minecraft:snow[layers=" + clip(n, 1, 7) + "]", LEAVES_PALE); }

    /**
     * A lamp let into a wall: a stepped alcove three wide and four high, coloured glass in its back and the light one block behind the glass, all in sound rock. Seen from a room point toward (dx, dz) (one of the four compass directions).
     * y = the lower row of the alcove. trim: slab and stair family ("tuff"), glass: block id. Returns false, and leaves the wall as it was, when the wall is too thin, too rough or not there.
     */
    public boolean niche(double x, int y, double z, int dx, int dz, int reach, Mat wall, String trim, Mat trimMat, String glass, boolean twin) {
        int c0 = cell(x, z), i0 = c0 % nx, j0 = c0 / nx, px = -dz, pz = dx, Y = y + sea; int[] far = new int[6 * 7]; int plane = 0, near = 99;
        for (int a = -2; a <= 2; a++) for (int b = -1; b <= 4; b++) { int q = 0; for (; q <= reach; q++) { int i = i0 + dx * q + px * a, j = j0 + dz * q + pz * a; if (i < 1 || j < 1 || i >= nx - 1 || j >= nz - 1) return false; if (solidAt(col(i, j), Y + b)) break; } if (Math.abs(a) < 2 && b >= 0 && b < 4) { plane = Math.max(plane, q); near = Math.min(near, q); } far[(a + 2) * 7 + b + 1] = q; }
        if (plane > reach - 1 || plane - near > 4 || near < 1) return false;
        for (int a = -2; a <= 2; a++) for (int b = -1; b <= 4; b++) for (int q = plane + 1; q <= plane + 4; q++) if (!solidAt(col(i0 + dx * q + px * a, j0 + dz * q + pz * a), Y + b)) return false; // sound material all round, nothing cut before this line
        for (int a = -2; a <= 2; a++) for (int b = -1; b <= 4; b++) for (int q = far[(a + 2) * 7 + b + 1]; q <= plane; q++) { int c = col(i0 + dx * q + px * a, j0 + dz * q + pz * a); boolean open = Math.abs(a) < 2 && b >= 0 && b < 4; if (open) { set(c, Y + b, AIR); blocks.remove(c * ny + Y + b); } else if (q == plane && !solidAt(c, Y + b) && (b < 0 || Math.abs(a) == 2)) set(c, Y + b, wall); }
        // what stands inside the opening leans on the plane behind it
        final int P = plane; double wx = X[c0] + dx * P, wz = Z[c0] + dz * P; built(() -> {
            for (int a = -1; a <= 1; a++) { int c = col(i0 + dx * P + px * a, j0 + dz * P + pz * a); if (!solidAt(c, Y - 1)) set(c, Y - 1, wall); slab(wx + px * a, y, wz + pz * a, trim, false, trimMat); if (a != 0) stairs(wx + px * a, y + 3, wz + pz * a, trim, px * a, pz * a, true, trimMat); else slab(wx, y + 3, wz, trim, true, trimMat); }
            for (int a = twin ? -1 : 0; a <= (twin ? 1 : 0); a++) for (int b = 1; b < 3; b++) { double gxx = wx + dx + px * a, gzz = wz + dz + pz * a; block(gxx, y + b, gzz, "minecraft:" + glass, GLASS_BLUE); put(gxx + dx, y + b, gzz + dz, SEA_LANTERN); } });
        return true;
    }
    /** The same, aimed at the wall that lies most squarely in a direction. */
    public boolean niche(double[] from, int y, double dx, double dz, int reach, Mat wall, String trim, Mat trimMat, String glass, boolean twin) { boolean ew = Math.abs(dx) > Math.abs(dz); return niche(from[0], y, from[1], ew ? dx > 0 ? 1 : -1 : 0, ew ? 0 : dz > 0 ? 1 : -1, reach, wall, trim, trimMat, glass, twin); }
    // ---------------------------------------------------------------- growth and debris
    /** Spikes growing down from a roof: long in the middle, short round it, every block of them held from above by the next. Nothing comes lower than lowest blocks above the sea. */
    public int icicles(Test where, double density, int longest, int lowest, Mat m) {
        int k = 0; double[] q = r.random(n2); for (int c = 0; c < n2; c++) { int i = c % nx, j = c / nx; if (q[c] >= density || i < 3 || j < 3 || i > nx - 4 || j > nz - 4 || !where.at(X[c], Z[c], c)) continue; int y = -1; for (int e = sea + 4; e < ny - 3; e++) if (!solidAt(c, e) && solidAt(c, e + 1) && solidAt(c, e + 2)) { y = e; break; } if (y < 0) continue; int len = 1 + r.integers(longest);
            for (int a = -1; a < 2; a++) for (int b = -1; b < 2; b++) { int w = a == 0 && b == 0 ? len : a == 0 || b == 0 ? Math.max(0, len / 2 - r.integers(3)) : 0, d = c + b * nx + a, t = y; while (t < y + 3 && !solidAt(d, t + 1)) t++; if (!solidAt(d, t + 1)) continue; while (t > sea + 5 && solidAt(d, t)) t--; for (int e = 0; e < w; e++) if (t - e >= sea + lowest && get(d, t - e) == 0) set(d, t - e, m); else break; } k++; } return k;
    }
    /** A lump standing on the sea floor or the ground, wider at its foot: ry above its base, seen as a tilted block when flat is set. */
    public void lump(double x, double z, double rad, double tall, Mat m, boolean flat) {
        int y0 = feet(x, z); double tx = r.uniform(-.35, .35), tz = r.uniform(-.35, .35), a = r.uniform(0, TAU), c = Math.cos(a), s = Math.sin(a); int salt = r.integers(100000);
        sdf((X, Y, Z) -> { double p = X - x, q = Z - z, i = (p * c + q * s) * 1.15, j = -p * s + q * c, d = flat ? Math.pow(Math.pow(Math.abs(i), 4) + Math.pow(Math.abs(j), 4), .25) : hypot(i, j), h = Y - y0; return Math.max(d - rad * (1.35 - .5 * clip(h / tall, 0, 1)) + 1.2 * (vn(X / 2.6 + Y * .2, Z / 2.6, salt) - .5), h - tall - tx * p - tz * q); }, m, x - rad * 1.6, x + rad * 1.6, y0 - 2, y0 + tall + rad * .7, z - rad * 1.6, z + rad * 1.6, false);
    }

    /**
     * An old tree with a leaning trunk, a root flare that grips the ground, and limbs that carry every cloud of leaves. tall = blocks from the ground to the top of the crown. wood: "oak", bark on every side.
     * free: directions (radians) where no root may grow, NaN for none. Real in the game.
     */
    public void oldTree(double x, double z, double tall, double spread, String wood, Mat log, Mat leaf, double free) {
        int y0 = feet(x, z); double la = r.uniform(0, TAU), lean = r.uniform(1.5, 3), fork = tall * r.uniform(.36, .44), fx = x + Math.cos(la) * lean, fz = z + Math.sin(la) * lean; boolean[] before = new boolean[n2 * ny]; int R = (int) spread + 9, cx = cell(x, z) % nx, cz = cell(x, z) / nx;
        for (int j = Math.max(0, cz - R); j <= Math.min(nz - 1, cz + R); j++) for (int i = Math.max(0, cx - R); i <= Math.min(nx - 1, cx + R); i++) for (int k = 0; k < ny; k++) { int q = col(i, j) * ny + k; before[q] = v[q] == log.id; }
        built(() -> {
            double base = tall / 13.; tube(spline(new double[][]{{x, y0 - 2, z}, {x + (fx - x) * .35, y0 + fork * .45, z + (fz - z) * .35}, {fx, y0 + fork, fz}}, 5), new double[]{base * 1.25, base * 1.2, base * 1.1, base, base * .92, base * .88, base * .85, base * .82, base * .8, base * .78, base * .75}, log);
            int nr = 8; double a0 = r.uniform(0, TAU); for (int i = 0; i < nr; i++) { double a = a0 + i * TAU / nr + r.uniform(-.22, .22); if (free == free && adiff(a, free) < .5) continue; double L = base * r.uniform(2.4, 4.2), bend = r.uniform(-.35, .35), ex = x + Math.cos(a + bend) * L, ez = z + Math.sin(a + bend) * L, mx = x + Math.cos(a) * L * .5, mz = z + Math.sin(a) * L * .5; tube(new double[][]{{x + Math.cos(a) * base * .5, y0 + base * 1.3, z + Math.sin(a) * base * .5}, {mx, Math.max(feet(mx, mz), y0 - 3) + .1, mz}, {ex, Math.max(y0 - 5, Math.min(y0 + 2, feet(ex, ez))) - 1.2, ez}}, new double[]{base * .5, base * .44, .9}, log); }
            int nl = 6; for (int i = 0; i < nl; i++) { double a = a0 + i * TAU / nl + r.uniform(-.3, .3), L = spread * r.uniform(.62, .95), up = tall * r.uniform(.24, .42), ex = fx + Math.cos(a) * L, ez = fz + Math.sin(a) * L, ey = y0 + fork + up; double[][] b = spline(new double[][]{{fx, y0 + fork - 1.5, fz}, {fx + Math.cos(a + .25) * L * .45, y0 + fork + up * .35, fz + Math.sin(a + .25) * L * .45}, {ex, ey, ez}}, 4); tube(b, new double[]{base * .62, base * .55, base * .48, base * .44, Math.max(1, base * .4), 1, 1, 1, .95}, log); cloud(ex, ey + 1, ez, spread * r.uniform(.36, .46), leaf); double[] h = b[5]; cloud(h[0] + r.uniform(-2, 2), h[1] + 3, h[2] + r.uniform(-2, 2), spread * r.uniform(.28, .38), leaf); }
            tube(new double[][]{{fx, y0 + fork - 1, fz}, {fx + r.uniform(-1, 1), y0 + tall * .86, fz + r.uniform(-1, 1)}}, new double[]{base * .7, 1}, log); cloud(fx, y0 + tall * .88, fz, spread * .5, leaf); });
        for (int j = Math.max(0, cz - R); j <= Math.min(nz - 1, cz + R); j++) for (int i = Math.max(0, cx - R); i <= Math.min(nx - 1, cx + R); i++) for (int k = 0; k < ny; k++) { int q = col(i, j) * ny + k; if (v[q] == log.id && !before[q]) block(col(i, j), k, "minecraft:" + wood + "_wood[axis=y]", log); }
    }
    /** Flat-bottomed cloud of leaves round the end of a limb. */
    public void cloud(double x, double y, double z, double rad, Mat leaf) { int salt = r.integers(100000); double ry = rad * .55; sdf((X, Y, Z) -> { double a = (X - x) / rad, b = (Y - y) / (Y < y ? ry * .7 : ry), c = (Z - z) / rad; return Math.sqrt(a * a + b * b + c * c) - 1 + .42 * (vn(X / 2.4 + Y * .3, Z / 2.4 - Y * .2, salt) - .45); }, leaf, x - rad * 1.3, x + rad * 1.3, y - ry - 1, y + ry * 1.4, z - rad * 1.3, z + rad * 1.3, false); }
    /** Ground cover by exact name on grass, dry and open. */
    public void sow(String state, int count, double x, double z, double within) { for (int i = 0, k = 0; i < count * 12 && k < count; i++) { double a = r.uniform(0, TAU), d = within * Math.sqrt(r.random()), px = x + d * Math.cos(a), pz = z + d * Math.sin(a); int c = cell(px, pz), y = feet(px, pz) + sea; if (y < sea + 2 || get(c, y) != 0 || !Mat.of(get(c, y - 1)).name().startsWith("GRASS") || blocks.containsKey(c * ny + y - 1)) continue; block(c, y, state, WHEAT); k++; } }
    // ---------------------------------------------------------------- small buildings
    /** Local axes of a small building: along = the way its front looks. */
    /** Lot that looks from one point toward another along the nearest compass direction. */
    public Lot lot(double x, double z, int y, double tx, double tz) { boolean ew = Math.abs(tx - x) > Math.abs(tz - z); return new Lot(x, z, y, ew ? tx > x ? 1 : -1 : 0, ew ? 0 : tz > z ? 1 : -1); }
    /** Room below ground with a straight stair down to it from the side: inner half width 1, walls of a state, feet at L.y. Returns nothing; the way in lies toward +a. */
    public void cellar(Lot L, int half, int tall, int upTo, String wall, Mat wm, String floor, Mat fm, String slab) {
        built(() -> { int w = half + 1; for (int a = -w; a <= w; a++) for (int f = -w; f <= w; f++) for (int j = -1; j <= tall; j++) { boolean in = Math.abs(a) < w && Math.abs(f) < w && j >= 0 && j < tall; if (in) L.put(a, j, f, AIR); else L.state(a, j, f, j < 0 ? floor : wall, j < 0 ? fm : wm); } });
        stair(L, half, upTo, wm, fm, slab);
    }
    /** The straight flight that leads up out of a cellar along +a. Laid again after other things were built it is clear once more. */
    public void stair(Lot L, int half, int upTo, Mat wm, Mat fm, String slab) {
        int up = Math.max(1, upTo - L.y), far = half + 3 + (int) Math.ceil(up * 1.35); road(new double[][]{{L.px(half, 0), L.y, L.pz(half, 0)}, {L.px(half + 2, 0), L.y, L.pz(half + 2, 0)}, {L.px(far, 0), upTo, L.pz(far, 0)}}, .9, 3, 8, fm, wm, slab); for (int j = 0; j < 2; j++) L.put(half + 1, j, 0, AIR);
    }
    public final class Lot {
        public final double x, z; public final int y, dx, dz;
        public Lot(double x, double z, int y, int dx, int dz) { this.x = Math.floor(x) + .5; this.z = Math.floor(z) + .5; this.y = y; this.dx = dx; this.dz = dz; }
        /** a = steps to the right as one looks out of the front, f = steps forward. */
        public double px(double a, double f) { return x - dz * a + dx * f; } public double pz(double a, double f) { return z + dx * a + dz * f; }
        public void put(int a, int h, int f, Mat m) { blocks.remove(cell(px(a, f), pz(a, f)) * ny + y + h + sea); ShoreKit.this.put(px(a, f), y + h, pz(a, f), m); }
        public void state(int a, int h, int f, String s, Mat m) { block(px(a, f), y + h, pz(a, f), "minecraft:" + s, m); }
        /** Compass word for a local direction. */
        public String way(int a, int f) { return face(-dz * a + dx * f, dx * a + dz * f); }
    }
    public record Style(String wood, Mat plank, Mat log, String logName, String plinth, Mat plinthMat, String roof, Mat roofMat) {}
    public static final Style SPRUCE = new Style("spruce", PLANKS_DARK, LOG_DARK, "stripped_spruce_log", "cobblestone", STONE, "spruce", PLANKS_DARK), OAK = new Style("oak", PLANKS, LOG, "stripped_oak_log", "cobblestone", STONE, "spruce", PLANKS_DARK);
    /**
     * A one-room shed, 2 * half + 1 wide and deep + 1 long behind its door, ridge running back from the front. Stone footings go down to the ground, posts at the corners, a tie beam under the ridge, a hearth with a flue. Returns the lot for furnishing.
     */
    public Lot shed(double x, double z, int y, int dx, int dz, int half, int deep, Style t, boolean hearth) {
        Lot L = new Lot(x, z, y, dx, dz); built(() -> {
            for (int a = -half; a <= half; a++) for (int f = -deep; f <= 0; f++) { boolean rim = Math.abs(a) == half || f == 0 || f == -deep, post = Math.abs(a) == half && (f == 0 || f == -deep); int c = cell(L.px(a, f), L.pz(a, f));
                for (int h = 0; h < half + 6; h++) { L.put(a, h, f, AIR); } for (int k = y + sea - 1; k > 0 && (k == y + sea - 1 || !solidAt(c, k)); k--) set(c, k, rim ? BRICK : t.plank); if (!rim) continue;
                for (int h = 0; h < 4; h++) if (post) L.state(a, h, f, t.logName + "[axis=y]", t.log); else if (h == 0) L.state(a, h, f, t.plinth, t.plinthMat); else if (h == 3) L.state(a, h, f, t.logName + "[axis=" + (f == 0 || f == -deep ? L.dx == 0 ? "x" : "z" : L.dx == 0 ? "z" : "x") + "]", t.log); else L.state(a, h, f, t.wood + "_planks", t.plank); }
            for (int f = -deep - 1; f <= 1; f++) { boolean gable = f == 0 || f == -deep; for (int a = half + 1; a > 0; a--) { int h = 3 + half + 1 - a; for (int e = -1; e < 2; e += 2) { L.state(e * a, h, f, t.roof + "_stairs[facing=" + L.way(-e, 0) + ",half=bottom]", t.roofMat); if (gable && a <= half) for (int k = 4; k < h; k++) L.state(e * a, k, f, t.wood + "_planks", t.plank); if (!gable && a <= half && f > -deep && f < 0 && a == half) L.state(e * (a - 0), h - 1 < 4 ? 3 : h - 1, f, t.logName + "[axis=" + (L.dx == 0 ? "z" : "x") + "]", t.log); } }
                L.state(0, 4 + half, f, t.roof + "_slab[type=bottom]", t.roofMat); L.state(0, 3 + half, f, t.logName + "[axis=" + (L.dx == 0 ? "z" : "x") + "]", t.log); if (gable) for (int k = 4; k < 3 + half; k++) L.state(0, k, f, k == 4 ? t.wood + "_trapdoor[facing=" + L.way(0, f == 0 ? 1 : -1) + ",half=bottom,open=true]" : t.wood + "_planks", t.plank); }
            L.state(0, 0, 0, t.wood + "_door[facing=" + L.way(0, -1) + ",half=lower,hinge=left]", AIR); L.state(0, 1, 0, t.wood + "_door[facing=" + L.way(0, -1) + ",half=upper,hinge=left]", AIR); L.state(0, 2, 0, t.logName + "[axis=" + (L.dx == 0 ? "x" : "z") + "]", t.log);
            for (int e = -1; e < 2; e += 2) { int f = -deep / 2; String ax = L.dx == 0 ? "north=true,south=true" : "east=true,west=true"; for (int q = 0; q < 2; q++) L.state(e * half, 1, f - q, "glass_pane[" + ax + "]", GLASS_BLUE); }
            if (hearth) { int a = half - 1; L.state(a, 0, -deep + 1, "campfire[lit=true,facing=" + L.way(0, 1) + "]", TORCH); for (int h = 0; h < half + 6; h++) { L.state(a, h, -deep, "bricks", BRICK); if (h > 1) L.state(a, h, -deep + 1, h == 2 ? "brick_stairs[facing=" + L.way(0, -1) + ",half=top]" : "bricks", BRICK); } }
        }); return L;
    }
    /** Chest on the open ground of a column. */
    public void cache(int c, String tier) { if (tier.equals("side")) c = ashoreOf(c); cache(c, feet(X[c], Z[c]), tier); }
    /** The nearest place to a column that one can walk to from the landing over open ground, one block up at a time; the column itself when nothing else will do. */
    private int ashoreOf(int c) {
        double[] l; try { l = land(); } catch (IllegalStateException e) { return c; } boolean[] on = new boolean[n2]; int[] q = new int[n2], f = new int[n2]; int a = 0, b = 0; for (int i = 0; i < n2; i++) f[i] = feet(X[i], Z[i]); for (int i = 0; i < n2; i++) if (hypot(X[i] - l[0], Z[i] - l[1]) < 3 && f[i] > 0 && f[i] < 5) { on[i] = true; q[b++] = i; } int[] D = {1, -1, nx, -nx};
        while (a < b) { int i = q[a++], x = i % nx; for (int d : D) { int j = i + d; if (j < 0 || j >= n2 || on[j] || Math.abs(j % nx - x) > 1 || f[j] < 1 || f[j] > f[i] + 1 || f[j] < f[i] - 1) continue; on[j] = true; q[b++] = j; } } if (on[c]) return c;
        int best = c; double m = 1e18; for (int i = 0; i < b; i++) { int j = q[i]; if (tag[j * ny + f[j] + sea - 1] == BUILT || get(j, f[j] + sea) != 0 || hypot(X[j] - l[0], Z[j] - l[1]) < 7) continue; double d = hypot(X[j] - X[c], Z[j] - Z[c]); if (d < m) { m = d; best = j; } } return best;
    }
    /** Ground of the shore there, so that a rock set beside it is of its kind. */
    private Mat rimMat(int o, Mat fill) { Mat m = Mat.of(get(o, sea - 1)); return tag[o * ny + sea - 1] != BUILT && m.kind == 1 && !blocks.containsKey(o * ny + sea - 1) ? m : fill; }
    /** Clears the ground before a door at f = 0 of a lot, so that it is no higher than the sill, with steps up to what lies behind. */
    public void doorway(Lot L) {
        built(() -> { for (int f = 1; f < 5; f++) for (int a = -1; a <= 1; a++) { int lift = Math.max(0, f - 2), c = cell(L.px(a, f), L.pz(a, f)); if (feetUnder(L.px(a, f), L.pz(a, f), L.y + lift + 3) <= L.y + lift) continue; for (int j = lift; j < lift + 4; j++) { blocks.remove(c * ny + L.y + sea + j); set(c, L.y + sea + j, AIR); } } });
    }
    /** Natural hollows under the open sky that can be fallen into but not left: small ones are filled until the lowest rim is one step up, larger ones get steps against that rim. Under roofs and arches the ground below counts, trees are looked through, and nothing made by hand is touched. */
    /** What a village of the island could not do right. */ List<String> bad = List.of();
    boolean roots; /* set where trunks and roots are ground to walk on */
    public void pits() {
        int[] D = {1, -1, nx, -nx}, f = new int[n2], cap = new int[n2]; Arrays.fill(cap, ny); boolean[] sea0 = open(); boolean[] odd = new boolean[n2], hand = new boolean[n2], back = new boolean[n2], wt = new boolean[n2], dead = new boolean[n2]; int[] q = new int[n2]; for (int c = 0; c < n2; c++) { int y = ny - 1; while (y > 0 && get(c, y) == 0) y--; if (is(c, y, WATER)) { f[c] = y; odd[c] = sea0[c] || y < sea - 1; hand[c] = wt[c] = true; continue; } while (y > 0 && !solidAt(c, y)) y--; f[c] = y + 1; int i = c * ny + y; Mat m = Mat.of(get(c, y)); hand[c] = tag[i] == BUILT && !(roots && m == LOG) || m.kind != 1 && m != AMETHYST || half(i); odd[c] = f[c] < sea; for (int k = 1; k < 17 && !odd[c] && y - k > sea - 2; k++) if (!solidAt(c, y - k)) { /* a roof, a bough of rock: the ground below it counts */ int w = y - k; while (w > 0 && !solidAt(c, w)) w--; if (y - k - w < 2 || w < sea) { k += Math.max(0, y - k - w); continue; } else { f[c] = w + 1; cap[c] = y - k + 1; hand[c] = tag[c * ny + w] == BUILT && !(roots && is(c, w, LOG)) || Mat.kind(get(c, w)) != 1 || half(c * ny + w); } break; } }
        for (int c = 0; c < n2; c++) if (stem(c, f[c])) hand[c] = true; int a = 0, b = 0; for (int c = 0; c < n2; c++) { int x = c % nx, z = c / nx; if (odd[c] || x < 2 || z < 2 || x > nx - 3 || z > nz - 3) { back[c] = true; q[b++] = c; } } while (true) { while (a < b) { int c = q[a++], x = c % nx, z = c / nx; if (x < 1 || z < 1 || x > nx - 2 || z > nz - 2) continue; for (int d : D) { int o = c + d; if (back[o] || !odd[c] && f[c] > f[o] + 1) continue; back[o] = true; q[b++] = o; } }
            int s = -1; for (int c = 0; c < n2 && s < 0; c++) if (!back[c] && (s < 0 || f[c] < f[s])) s = c; if (s < 0) return; int[] m = new int[n2 - b + 8]; int e = 0, g = 0; m[g++] = s; back[s] = true; while (e < g) { int c = m[e++]; for (int d : D) { int o = c + d; if (!back[o] && Math.abs(f[o] - f[c]) < 2) { back[o] = true; m[g++] = o; } } }
            int edge = -1, rim = 1 << 20, at = -1, way = 0, low = 1 << 20; for (int i = 0; i < g; i++) back[m[i]] = false; // the lowest rim against which a flight of steps has room: straight out of the hollow or along its wall
            for (int i = 0; i < g; i++) for (int d : D) { int c = m[i], o = c + d, up = f[o] - f[c]; if (up < 2 || !back[o] || dead[o] || hand[o] && (up > 3 || wt[c] || wt[o] || !firm(o, f[o] - 1))) continue; low = Math.min(low, f[o]); if (up >= rim || up > 14 || cap[c] < f[o] + 2 || cap[o] < f[o] + 2) continue; int t = Math.abs(d) == 1 ? nx : 1; for (int go : new int[]{-d, t, -t}) { boolean ok = true; for (int k = 0; ok; k++) { int w = c + go * k; if (k > up + 6 || w < 0 || w >= n2 || back[w] || odd[w]) { ok = false; break; } if (k > 0 && f[w] >= f[o] - 1 - k) { ok = f[w] <= f[o] - k; break; } ok = (!hand[w] || wt[w] && !mouth(w)) && f[w] >= f[c] - 6 && cap[w] >= f[o] - 1 - k + 3; } if (ok) { rim = up; at = c; way = go; edge = o; break; } } }
            boolean made = g > 60 || low > (1 << 18); int roofed = 0; for (int i = 0; i < g; i++) { made |= hand[m[i]] || low - f[m[i]] > 5 || cap[m[i]] < low + 2; if (cap[m[i]] < ny) roofed++; } for (int i = 0; i < g; i++) { back[m[i]] = true; q[b++] = m[i]; if (at < 0 && (made || roofed * 2 >= g)) dead[m[i]] = true; } if (g < 3) continue;
            if (!made && roofed * 2 < g) { for (int i = 0; i < g; i++) if (f[m[i]] < low - 1) { raise(m[i], f[m[i]], low - 1); f[m[i]] = low - 1; } } else if (at >= 0) { int top = f[at] + rim - 1; for (int k = 0; k < rim + 7; k++) { int w = at + way * k; if (k > 0 && f[w] >= top - k) break; if (f[w] < top - k) { if (wt[w]) { Mat m2 = rimMat(edge, STONE); for (int y = top - k - 1; y > 0 && (y >= f[w] || !solidAt(w, y)); y--) { set(w, y, m2); blocks.remove(w * ny + y); } wt[w] = false; } else raise(w, f[w], top - k); f[w] = top - k; } } } }
    }
    /** Water at the surface of the sea that is joined to the edge of the grid. */
    private boolean[] open() {
        boolean[] on = new boolean[n2]; int[] q = new int[n2], D = {1, -1, nx, -nx}; int a = 0, b = 0; for (int c = 0; c < n2; c++) { int x = c % nx, z = c / nx; if ((x < 3 || z < 3 || x > nx - 4 || z > nz - 4) && wet(c)) { on[c] = true; q[b++] = c; } }
        while (a < b) { int c = q[a++]; for (int d : D) { int o = c + d; if (o < 0 || o >= n2 || on[o] || Math.abs(o % nx - c % nx) > 1 || !wet(o)) continue; on[o] = true; q[b++] = o; } } return on;
    }
    /** Beside the way into a flooded passage: nothing may be filled in there. */
    private boolean mouth(int c) { for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) { int o = c + a + b * nx; if (o < 0 || o >= n2 || !solidAt(o, sea)) continue; for (int y = sea - 2; y > Math.max(0, sea - 9); y--) if (is(o, y, WATER)) return true; } return false; }
    /** Nothing stands above the sea in the outermost columns: the grid would saw it off there. */
    private void edge() { for (int c = 0; c < n2; c++) { int x = c % nx, z = c / nx; if (Math.min(Math.min(x, z), Math.min(nx - 1 - x, nz - 1 - z)) > 4) continue; for (int y = sea; y < ny; y++) if (v[c * ny + y] != 0) { v[c * ny + y] = 0; blocks.remove(c * ny + y); } } }
    /** Clumps of leaves that touch nothing but air: what was left of a crown whose stem went. */
    private void crowns() {
        boolean[] leaf = new boolean[256]; for (Mat m : Mat.values()) leaf[m.ordinal()] = m.name().startsWith("LEAVES"); int[] D = {ny, -ny, nx * ny, -nx * ny, 1, -1}; BitSet on = new BitSet(v.length); int[] q = new int[1024];
        for (int s = ny; s < v.length - ny; s++) { if (!leaf[v[s] & 255] || on.get(s) || !crown(s)) continue; int a = 0, b = 0; boolean held = false; q[b++] = s; on.set(s); while (a < b) { int i = q[a++]; for (int d : D) { int j = i + d; if (j < 0 || j >= v.length || v[j] == 0 || v[j] == fluid.id) continue; if (!leaf[v[j] & 255] || !crown(j)) { int k = Mat.kind(v[j]); if ((k == 1 || k == 3) && (tag[j] != WILD || Mat.of(v[j]).name().startsWith("LOG")) && !leaf[v[j] & 255]) held = true; continue; } if (on.get(j)) continue; on.set(j); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = j; } } if (!held) for (int i = 0; i < b; i++) { v[q[i]] = 0; blocks.remove(q[i]); } }
    }
    private boolean crown(int i) { String t = blocks.get(i); return t == null || t.contains("leaves"); }
    /** A trunk or bush that stands there. */
    private boolean stem(int c, int y) { return y < ny && tag[c * ny + y] == WILD && Mat.of(get(c, y)).name().startsWith("LOG"); }
    private boolean half(int i) { String t = blocks.get(i); return t != null && (t.contains("slab") || t.contains("stairs")); }
    /** A full block somebody laid, broad enough to climb onto. */
    private boolean firm(int c, int y) { String t = blocks.get(c * ny + y); if (t == null) return Mat.kind(get(c, y)) == 1; for (String n : new String[]{"fence", "wall", "pane", "bars", "slab", "stairs", "door", "chain", "lantern", "barrel", "chest", "fire", "sign", "leaves"}) if (t.contains(n)) return false; return Mat.kind(get(c, y)) == 1; }
    /** A piece of shore level with the sea near the landing, so that a swimmer gets ashore: the lowest bank is cut down by one block where there is none. */
    void foothold(double[] b) {
        boolean[] on = open(); int[] D = {1, -1, nx, -nx}; int at = best((x, z, c) -> floor(c) >= sea && floor(c) < sea + 4 && solidAt(c, floor(c)), (x, z, c) -> hypot(x - b[0], z - b[1])); if (at < 0) return; int[] q = new int[n2]; boolean[] seen = new boolean[n2]; int a = 0, n = 0, best = -1, side = 0, in = 0; double far = 1e9; q[n++] = at; seen[at] = true;
        while (a < n) { int o = q[a++]; double d = hypot(X[o] - b[0], Z[o] - b[1]); int f = ground(o); for (int e : D) { int w = o - e; if (w < 0 || w >= n2) continue; if (on[w] && !solidAt(w, sea)) { if (f == sea) return; double w2 = d + 9 * (f - sea); if (f < sea + 5 && w2 < far && tag[o * ny + f - 1] == 0 && solidAt(o, sea - 1)) { boolean ok = !stem(o, f); for (int k = 1; ok; k++) { int g = o + e * k, h = ground(g); if (h == sea + k || h == sea + k - 1) break; ok = k < 6 && h > sea + k && !stem(g, h) && tag[g * ny + h - 1] == 0 && solidAt(g, sea + k - 1); } if (ok) { far = w2; best = o; side = Math.abs(e) == 1 ? nx : 1; in = e; } } } }
            if (d < 70) for (int e : D) { int o2 = o + e; if (o2 < nx || o2 >= n2 - nx || seen[o2] || on[o2]) continue; int g = ground(o2); if (g < sea || Math.abs(g - f) > 1) continue; seen[o2] = true; q[n++] = o2; } }
        if (best < 0) return; for (int k = -1; k < 2; k++) for (int t = 0; t < 6; t++) { int o = best + side * k + in * t, g = ground(o); if (g <= sea + t || stem(o, g) || tag[o * ny + g - 1] != 0 || !solidAt(o, sea + t - 1)) break; Mat m = Mat.of(get(o, g - 1)); for (int y = sea + t - 1; y <= g; y++) { blocks.remove(o * ny + y); set(o, y, y == sea + t - 1 ? m : AIR); } }
    }
    private int ground(int c) { int y = Math.min(ny - 1, sea + 8); while (y > 0 && !solidAt(c, y)) y--; return y + 1; }
    /** More of the same ground on top of a column, from the first free block up to a height. */
    void raise(int c, int from, int to) { int b = c * ny + from - 1; Mat m = Mat.of(get(c, from - 1)); String t = blocks.get(b); if (t != null && t.contains("layers")) { blocks.remove(b); t = null; } for (int y = from; y < to; y++) { set(c, y, m); blocks.remove(c * ny + y); if (t != null) blocks.put(c * ny + y, t); } }
    private boolean wet(int c) { int m = get(c, sea - 1); return m == WATER.id || m == KELP.id; }
    /** Closed ponds nobody asked for: surface water that has no way to the open sea and is smaller than max cells is filled with ground, unless keep holds it; the others get rocks to climb out on. */
    public void ponds(int max, Test keep, Mat fill) {
        boolean[] on = new boolean[n2]; int[] q = new int[n2]; for (int s = 0; s < n2; s++) { if (on[s] || !wet(s)) continue; int a = 0, b = 0; boolean open = false, kept = false; q[b++] = s; on[s] = true; while (a < b) { int c = q[a++], x = c % nx, z = c / nx; if (x < 3 || z < 3 || x > nx - 4 || z > nz - 4) open = true; if (keep.at(X[c], Z[c], c)) kept = true; int[] D = {1, -1, nx, -nx}; for (int d : D) { int o = c + d; if (o < 0 || o >= n2 || on[o] || Math.abs(o % nx - x) > 1 || !wet(o)) continue; on[o] = true; q[b++] = o; } } if (open) continue; for (int i = 0; i < b && !kept; i += 3) for (int y = sea + 1; y < sea + 9 && !kept; y++) kept = solidAt(q[i], y); /* a pool in a cave belongs to somebody */ if (kept || b > max) { // water that stays shut in: a rock at the edge every few steps, where a swimmer can climb out over a rim that is too high
                List<double[]> put = new ArrayList<>(); for (int any = 0; any < 8 && put.isEmpty(); any++) { int up = 1 + any / 2; for (int i = 0; i < b; i++) { int c = q[i]; if (c < 5 * nx || c >= n2 - 5 * nx) continue; for (int d : new int[]{1, -1, nx, -nx}) { int o = c + d; boolean ok = any % 2 == 1 || tag[o * ny + sea + up - 1] != BUILT; for (int y = sea - 1; ok && y < sea + up; y++) ok = solidAt(o, y); for (int y = sea + up; ok && y < sea + up + 3; y++) ok = !solidAt(o, y); for (int k = 0; ok && k < up; k++) { int e = c - d * k; ok = is(e, sea - 1, WATER) && !is(e, sea, WATER) && !mouth(e); for (int y = sea; ok && y < sea + up + 3; y++) ok = !solidAt(e, y); } if (!ok) continue; boolean near = false; for (double[] w : put) near |= hypot(w[0] - X[c], w[1] - Z[c]) < 9; if (near) break; put.add(new double[]{X[c], Z[c]}); Mat m = rimMat(o, fill); for (int k = 0; k < up; k++) { int e = c - d * k; for (int y = sea + up - 2 - k; y > 0 && (y >= sea - 1 || !solidAt(e, y)); y--) { set(e, y, m); blocks.remove(e * ny + y); } } break; } } } continue; }
            for (int i = 0; i < b; i++) for (int y = sea - 1; y > 0 && !solidAt(q[i], y); y--) { set(q[i], y, fill); blocks.remove(q[i] * ny + y); } }
    }
    /** Sea water shut in on a few blocks, too narrow to climb out of: ground up to the lowest bank. Basins somebody built, pools in caves and mouths of passages stay. */
    private int low(int c, int bank) { int y = sea; while (y < bank && !solidAt(c, y)) y++; return y; }
    private void puddles(int max) {
        boolean[] on = new boolean[n2]; int[] q = new int[n2], D = {1, -1, nx, -nx}; for (int s = 0; s < n2; s++) { if (on[s] || !wet(s)) continue; int a = 0, b = 0, bank = 99, rim = -1; boolean keep = false; q[b++] = s; on[s] = true; while (a < b) { int c = q[a++], x = c % nx, z = c / nx; if (x < 3 || z < 3 || x > nx - 4 || z > nz - 4) { keep = true; continue; } keep |= mouth(c); int bed = sea - 1; while (bed > 0 && !solidAt(c, bed)) bed--; keep |= tag[c * ny + bed] == BUILT || tag[c * ny + sea - 1] == BUILT; for (int y = sea; y < sea + 9 && !keep && !solidAt(c, y); y++) keep = y > sea && solidAt(c, y + 1) || v[c * ny + y] != 0; /* under a roof lower than a man only */ for (int d : D) { int o = c + d; if (wet(o)) { if (!on[o]) { on[o] = true; q[b++] = o; } continue; } int y = sea; while (y < sea + 9 && solidAt(o, y)) y++; if (y < bank) { bank = y; rim = o; } } } if (keep || b > max || rim < 0 || bank > sea + 4) continue;
            Mat m = rimMat(rim, STONE); for (int i = 0; i < b; i++) for (int y = low(q[i], bank) - 1; y > 0 && !solidAt(q[i], y); y--) { blocks.remove(q[i] * ny + y); set(q[i], y, m); } }
    }
    /** A bank round a levelled place, so that it does not stand there like a cake: falls by slope blocks a block from height y (feet) at its edge. half, front and back as given to the lot. */
    public void skirt(Lot q, int half, int back, int front, int y, double slope, Mat fill, Mat top) {
        for (int a = -half - 16; a <= half + 16; a++) for (int f = -back - 16; f <= front + 16; f++) { double d = hypot(Math.max(0, Math.abs(a) - half), Math.max(0, Math.max(f - front, -back - f))) + 1.3 * fbm(q.px(a, f) / 5, q.pz(a, f) / 5, sd + 91, 2); if (Math.abs(a) <= half && f >= -back && f <= front || d <= 0) continue; int t = (int) Math.floor(y - 1 - slope * d), c = cell(q.px(a, f), q.pz(a, f)); if (t < -3 || t + 1 <= feet(X[c], Z[c]) || get(c, t + sea) != 0 && get(c, t + sea) != fluid.id) continue; pile(X[c], t, Z[c], fill); if (t >= 0) set(c, t + sea, top); }
    }
    /** Chest on the floor whose feet level is y, with room to open it. */
    public void cache(int c, int y, String tier) { int k = y + sea; for (int q = k; q < k + 3; q++) { blocks.remove(c * ny + q); set(c, q, AIR); } chest(X[c], y, Z[c], tier); held(); }
    /** Pier straight out from the shore: slabs on cross beams, piles down to the sea floor, a lantern on every third pair. Deck level = top of the slab one block above the water. */
    public void pier(double x, double z, int dx, int dz, int len, int half, Style t) {
        Lot L = new Lot(x, z, 0, dx, dz); built(() -> { for (int f = 0; f < len; f++) { boolean pile = f % 4 == 2 || f == len - 1; for (int a = -half; a <= half; a++) { int c = cell(L.px(a, f), L.pz(a, f)); if (solidAt(c, sea + 1)) { if (f > 2) return; continue; } L.state(a, 0, f, t.wood + "_slab[type=top]", t.plank); if (pile && Math.abs(a) == half) { L.state(a, 0, f, "stripped_" + t.wood + "_log[axis=y]", t.log); for (int k = sea - 1; k > 0 && !solidAt(c, k); k--) set(c, k, t.log); if (f % 12 == 6 || f == len - 1) { L.state(a, 1, f, t.wood + "_fence", t.log); if (a > 0 || f == len - 1) L.put(a, 2, f, LANTERN); } } else if (pile) set(c, sea - 1, t.log); } } });
    }
    /** Cargo: barrels and crates that stand on what is under them. */
    public void barrels(double x, double z, int n) { built(() -> { for (int i = 0; i < n; i++) { double a = x + r.uniform(-1.6, 1.6), b = z + r.uniform(-1.6, 1.6); int y = feet(a, b); if (y < 1 || solidAt(cell(a, b), y + sea)) continue; block(a, y, b, "minecraft:barrel[facing=" + (r.random() < .6 ? "up" : r.pick("north", "east", "south", "west")) + "]", PLANKS); } }); }
    /** Knocks off single blocks that hang from a roof or stick out of a wall with nothing under them: held, but they look like mistakes. Before anything is built. */
    public void chips(int from) {
        for (int pass = 0; pass < 4; pass++) for (int c = 0; c < n2; c++) { int i = c % nx, j = c / nx; if (i < 1 || j < 1 || i >= nx - 1 || j >= nz - 1) continue; for (int k = sea + from; k < ny - 1; k++) { if (!solidAt(c, k) || solidAt(c, k - 1)) continue; int s = (solidAt(c - 1, k) ? 1 : 0) + (solidAt(c + 1, k) ? 1 : 0) + (solidAt(c - nx, k) ? 1 : 0) + (solidAt(c + nx, k) ? 1 : 0); if (s < 2) set(c, k, AIR); } }
    }
    /** Last look before the anchors: whatever still has no way down to the sea floor, face to face, goes. Returns how much that was. */
    @Override public double[] shelf(double[] h, double a, double b) {
        if (varied) { /* a sea floor of humps, holes and broken steps instead of rings round the rock; never higher than a raft needs */ double[] f = facets(6, 91), g = facets(11, 95); edit(h, (v, x, z, c) -> v > -2.6 ? v : Math.min(-2.9, v + (3.2 * fbm(x / 8, z / 8, sd + 97, 3) + 1.3 * f[c] + 1.6 * g[c]) * sm(-2.6, -6, v))); }
        double[] was = h.clone(); edit(h, (v, x, z, c) -> { int i = c % nx, j = c / nx; if (v < 1 || i < 1 || j < 1 || i > nx - 2 || j > nz - 2) return v; double[] q = {was[c - 1], was[c + 1], was[c - nx], was[c + nx]}; java.util.Arrays.sort(q); return v > q[2] + 1.6 ? q[2] + .5 : v; }); /* no lonely pillars */
        return super.shelf(h, a, b);
    }
    /** A chest always stands on something: what is missing below it is filled. */
    @Override public void chest(double x, int y, double z, String tier) { int c = cell(x, z); blocks.remove(c * ny + y + sea); String on = blocks.get(c * ny + y - 1 + sea); if (on != null && (on.contains("_slab") || on.contains("_stairs") || on.contains(":snow["))) { blocks.remove(c * ny + y - 1 + sea); if (on.contains(":snow[")) set(c, y - 1 + sea, SNOW); } if (!solidAt(c, y - 1 + sea)) built(() -> { for (int j = y - 1 + sea, n = 0; j > 0 && !solidAt(c, j); j--, n++) set(c, j, n < 1 && y < 0 ? GRAVEL : STONE); }); super.chest(x, y, z, tier); if (y > 0 && solidAt(c, y + 1 + sea)) { blocks.remove(c * ny + y + 1 + sea); set(c, y + 1 + sea, AIR); } }
    /** Takes away fungus caps whose stem is gone. Call after settle(). */
    public void caps() {
        int[] D = {1, -1, ny, -ny, nx * ny, -nx * ny}; boolean[] seen = new boolean[v.length]; for (int i = 0; i < v.length; i++) { if (seen[i] || !cap(i)) continue; List<Integer> w = new ArrayList<>(List.of(i)); seen[i] = true; boolean held = false; for (int a = 0; a < w.size(); a++) for (int d : D) { int j = w.get(a) + d; if (j < 0 || j >= v.length) continue; if (v[j] == WARPED_STEM.id || v[j] == CRIMSON_STEM.id) held = true; if (!seen[j] && cap(j)) { seen[j] = true; w.add(j); } } if (!held) for (int k : w) { v[k] = 0; blocks.remove(k); } }
    }
    private boolean cap(int i) { if (v[i] != WARPED_CAP.id && v[i] != CRIMSON_CAP.id) return false; String s = blocks.get(i); return s == null || s.endsWith("wart_block") || s.endsWith("shroomlight"); }
    /** Draws an island and holds it against routes and support; one that fails is drawn again with the next seed derived from its own, at most three times. Always the same answer for a seed. */
    public static Volume sound(long seed, java.util.function.LongFunction<Volume> draw) {
        Volume v = draw.apply(seed); for (int i = 1; i < 4 && !(Check.problems(v).isEmpty() && Check.audit(v).stream().noneMatch(Support.Finding::must)); i++) v = draw.apply(seed * 31 + 1009L * i); return v;
    }
    /** Low ground that juts out over the water or a gully, up to a height above the sea, gets rock under it down to the bed: for shores that a path or a yard has undercut. */
    public void prop(int upTo, Mat m) { for (int c = 0; c < n2; c++) for (int y = sea + upTo; y > sea - 1; y--) { if (!solidAt(c, y) || solidAt(c, y - 1) || Mat.kind(get(c, y)) != 1) continue; int k = y - 1; while (k > 0 && !solidAt(c, k) && y - k < 8 && tag[c * ny + k] != BUILT) k--; if (!solidAt(c, k)) continue; for (int j = k + 1; j < y; j++) { blocks.remove(c * ny + j); set(c, j, m); } } }
    /** Takes away natural rock one block thin that hangs free: plates held only by such a neck fall with the next settle(). */
    public void necks(int from) {
        for (int pass = 0; pass < 6; pass++) for (int c = 0; c < n2; c++) { int i = c % nx, j = c / nx; if (i < 1 || j < 1 || i >= nx - 1 || j >= nz - 1) continue; boolean hangs = false; for (int k = 1; k < ny - 1; k++) { if (!solidAt(c, k)) { hangs = true; continue; } if (!hangs || k < sea + from || tag[c * ny + k] == BUILT) continue; boolean w = solidAt(c - 1, k), e = solidAt(c + 1, k), n = solidAt(c - nx, k), o = solidAt(c + nx, k); if (!w && !e || !n && !o || !(w && n && solidAt(c - nx - 1, k) || e && n && solidAt(c - nx + 1, k) || w && o && solidAt(c + nx - 1, k) || e && o && solidAt(c + nx + 1, k))) set(c, k, AIR); /* what stays is part of a block of two by two */ } }
    }
    /** Fences, bars, panes and walls reach for their neighbours. States that name their sides stay as they are. */
    public void join() {
        int[][] D = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}}; String[] F = {"north", "east", "south", "west"}; Map<Integer, String> made = new HashMap<>(); for (var q : blocks.entrySet()) { String t = q.getValue(); int k = t.indexOf('['); String n = k < 0 ? t : t.substring(0, k); boolean post = n.endsWith("_fence"), thin = n.endsWith("iron_bars") || n.endsWith("glass_pane"); if (!post && !thin || t.contains("north=") || t.contains("east=") || t.contains("south=") || t.contains("west=")) continue; int i = q.getKey(), c = i / ny, y = i % ny; StringBuilder b = new StringBuilder(); for (int d = 0; d < 4; d++) { int x = c % nx + D[d][0], z = c / nx + D[d][1]; if (x < 0 || z < 0 || x >= nx || z >= nz) continue; int j = (z * nx + x) * ny + y; String o = blocks.get(j); boolean on = o == null ? tag[j] != WILD && Mat.kind(v[j]) == 1 : post ? o.contains("_fence") && !o.contains("gate") || full(o) : o.contains("iron_bars") || o.contains("glass_pane") || full(o); if (on) b.append(b.length() > 0 ? "," : "").append(F[d]).append("=true"); } if (b.length() > 0) made.put(i, n + "[" + (k < 0 ? "" : t.substring(k + 1, t.length() - 1) + ",") + b + "]"); } blocks.putAll(made);
    }
    private static boolean full(String s) { return s.endsWith("planks") || s.contains("_log") || s.contains("_wood") || s.endsWith("bricks") || s.endsWith("stone") || s.endsWith("_block") || s.endsWith("wool") || s.endsWith("terracotta") || s.endsWith("glass"); }
    /** Closes built rooms below the water line where the sea would come in, and drops crystals that lost their wall. */
    private void seal() {
        int[] D = {ny, -ny, nx * ny, -nx * ny, 1}; for (int i = ny * (nx + 1); i < v.length - ny * (nx + 1); i++) if (v[i] == 0 && tag[i] == BUILT && i % ny < sea) for (int d : D) { int j = i + d; if ((v[j] == fluid.id || v[j] != 0 && tag[j] == WILD) && (j % ny) < sea) { int g = j - 1; while (g % ny > 0 && j - g < 6 && Mat.kind(v[g]) != 1) g--; int m = v[g]; for (int y = j; y > g; y--) { if (y < j && v[y] == 0) break; v[y] = Mat.kind(m) == 1 && Mat.of(m).use != 'B' ? (byte) m : STONE.id; tag[y] = BUILT; blocks.remove(y); } } }
        blocks.entrySet().removeIf(q -> { String t = q.getValue(); if (!t.startsWith("minecraft:amethyst_cluster[") && !t.startsWith("minecraft:large_amethyst_bud[")) return false; int i = q.getKey(), d = t.contains("east") ? -ny : t.contains("west") ? ny : t.contains("south") ? -nx * ny : t.contains("north") ? nx * ny : -1; if (solidAt((i + d) / ny, (i + d) % ny)) return false; v[i] = 0; return true; });
    }
    /** Sand and gravel with nothing below turn to stone, before they fall. */
    private void firm() { for (int i = ny * 2; i < v.length; i++) if ((v[i] == GRAVEL.id || v[i] == SAND.id || v[i] == RED_SAND.id) && i % ny > 1 && (Mat.kind(v[i - 1]) & 1) == 0) { v[i] = v[i] == GRAVEL.id ? STONE.id : v[i] == SAND.id ? SANDSTONE.id : TERRACOTTA_ORANGE.id; blocks.remove(i); } }
    /** Last look: what only a plant or a loose stone would hold falls as well. */
    private void held() { crowns(); java.util.List<Integer> low = new java.util.ArrayList<>(); int k = 0; int[] at = new int[1024]; byte[] was = new byte[1024]; for (int i = 0; i < v.length; i++) if (tag[i] == WILD && v[i] != 0) { if (k == at.length) { at = java.util.Arrays.copyOf(at, k * 2); was = java.util.Arrays.copyOf(was, k * 2); } at[k] = i; was[k++] = v[i]; v[i] = 0; } loose(kinds(1, 3), false, 0, true); for (int i = 0; i < k; i++) v[at[i]] = was[i]; prune(); firm(); for (var it = blocks.entrySet().iterator(); it.hasNext(); ) { var e = it.next(); String t = e.getValue(); int i = e.getKey(); if (t.contains("_wall_fan[facing=")) { int j = i + (t.contains("=north") ? nx * ny : t.contains("=south") ? -nx * ny : t.contains("=east") ? -ny : ny); if (j < 0 || j >= v.length || !solidAt(j / ny, j % ny)) { v[i] = fluid.id; it.remove(); } } else if (t.startsWith("minecraft:campfire[")) { String u = blocks.get(i - 1); if (u != null && u.contains("_slab") && !u.contains("type=top")) e.setValue("minecraft:campfire[lit=" + t.contains("lit=true") + "]"); if (u != null && u.contains("_slab") && !u.contains("type=")) low.add(i - 1); } } for (int i : low) blocks.put(i, blocks.get(i).replace("_slab", "_slab[type=double]")); blocks.keySet().removeIf(q -> v[q] == 0 || v[q] == fluid.id); }
    /** Takes away leaves that no wood holds within seven steps. */
    public void prune() {
        boolean[] leaf = new boolean[256], wood = new boolean[256]; for (Mat m : Mat.values()) { leaf[m.ordinal()] = m.name().startsWith("LEAVES"); wood[m.ordinal()] = m.name().startsWith("LOG") || m.name().endsWith("_STEM"); } int[] D = {ny, -ny, nx * ny, -nx * ny, 1, -1}; byte[] far = new byte[v.length]; int[] q = new int[1024]; int a = 0, b = 0;
        for (int i = ny; i < v.length; i++) if (leaf[v[i] & 255] && tag[i] != WILD && !(v[i] == LEAVES_PALE.id && blocks.containsKey(i))) for (int d : D) { int j = i + d; if (j >= 0 && j < v.length && tag[j] != WILD && wood[v[j] & 255]) { far[i] = 1; if (b == q.length) q = java.util.Arrays.copyOf(q, b * 2); q[b++] = i; break; } }
        while (a < b) { int i = q[a++]; if (far[i] >= 6) continue; for (int d : D) { int j = i + d; if (j < 0 || j >= v.length || tag[j] == WILD || !leaf[v[j] & 255] || far[j] != 0 || v[j] == LEAVES_PALE.id && blocks.containsKey(j)) continue; /* snow and crystals stand in as pale leaves */ far[j] = (byte) (far[i] + 1); if (b == q.length) q = java.util.Arrays.copyOf(q, b * 2); q[b++] = j; } }
        for (int i = 0; i < v.length; i++) if (leaf[v[i] & 255] && far[i] == 0 && tag[i] != WILD && !blocks.containsKey(i)) v[i] = 0;
    }
    public int settle() { edge(); /* ground piled up where snow or a twig lay: the ground wins */ blocks.entrySet().removeIf(q -> { int i = q.getKey(); String t = q.getValue(); return tag[i] == 0 && Mat.kind(v[i]) == 1 && !Mat.of(v[i]).name().startsWith("LEAVES") && (t.startsWith("minecraft:snow[layers") || t.endsWith(":dead_bush")); }); puddles(12); pits(); pits(); /* a hollow may open into another */ ponds(0, (x, z, c) -> false, STONE); prune(); int k = loose(kinds(1, 3), false, 0, true); prune(); blocks.keySet().removeIf(q -> { int m = v[q]; return m == 0 || m == fluid.id; }); seal(); blocks.entrySet().removeIf(q -> { int i = q.getKey(); String t = q.getValue(); if (!(t.startsWith("minecraft:snow[") || t.endsWith(":dead_bush") || t.endsWith("ed_roots") && !t.contains("muddy") || t.endsWith("son_roots") || t.endsWith("_fungus") || t.endsWith("_mushroom") || t.endsWith("_carpet")) || solidAt(i / ny, i % ny - 1)) return false; v[i] = 0; return true; }); beds(); crowns(); firm(); return k; }
    /** A bed whose other half had to give way to something goes as a whole. */
    private void beds() { for (int i : new ArrayList<>(blocks.keySet())) { String t = blocks.get(i); int f = t == null ? -1 : t.indexOf("_bed[facing="); if (f < 0) continue; String w = t.substring(f + 12, t.indexOf(',', f)); int d = w.equals("east") ? ny : w.equals("west") ? -ny : w.equals("south") ? nx * ny : w.equals("north") ? -nx * ny : 0; if (d == 0) continue; boolean head = t.contains("part=head"); String o = blocks.get(head ? i - d : i + d); if (o != null && o.equals(head ? t.replace("part=head", "part=foot") : t.replace("part=foot", "part=head"))) continue; blocks.remove(i); v[i] = 0; } }
    /** Camera places for tools/isles/view.py: feet height, only used by the previewer. */
    public void camera(String name, double[] eye, double ey, double[] aim, double ay) { label(eye[0], eye[eye.length - 1], "eye: " + name, (int) Math.round(ey)); label(aim[0], aim[aim.length - 1], "aim: " + name, (int) Math.round(ay)); }
}
