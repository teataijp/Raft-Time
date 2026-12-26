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
            if (step) block(c, y, half, top == null ? fill : top);
        }
    }

    /** Middle and room of the widest level dry ground where ok holds, or null when it is narrower than min each way. Ask before trees are planted. */
    public double[] flat(boolean[] ok, int min, int max) {
        double[] f = real(floor()), bad = field((x, z, c) -> ok[c] && f[c] >= sea ? 0 : 1), got = null;
        while (min <= max) { int R = min + max + 1 >> 1, k = 2 * R + 1; double[] hi = maximum(f, k), lo = minimum(f, k), b = maximum(bad, k); int best = -1; for (int c = 0; c < n2; c++) if (b[c] == 0 && hi[c] - lo[c] <= 2 && (best < 0 || hi[c] - lo[c] < hi[best] - lo[best])) best = c; if (best >= 0) { got = new double[]{X[best], Z[best], R}; min = R + 1; } else max = R - 1; } return got;
    }
    /** Keeps the top two blocks of water free of weed, so that a raft floats over it. */
    public void trim() { for (int c = 0; c < n2; c++) for (int y = sea - 2; y < sea; y++) if (is(c, y, KELP)) set(c, y, WATER); }

    // ---------------------------------------------------------------- exact blocks
    /** Compass word for a direction. */
    public static String face(double dx, double dz) { return Math.abs(dx) > Math.abs(dz) ? dx > 0 ? "east" : "west" : dz > 0 ? "south" : "north"; }
    /** Stairs whose high side looks toward (dx, dz); under = hung upside down. */
    public void stairs(double x, double y, double z, String kind, double dx, double dz, boolean under, Mat m) { block(x, y, z, "minecraft:" + kind + "_stairs[facing=" + face(dx, dz) + ",half=" + (under ? "top" : "bottom") + "]", m); }
    public void slab(double x, double y, double z, String kind, boolean upper, Mat m) { block(x, y, z, "minecraft:" + kind + "_slab[type=" + (upper ? "top" : "bottom") + "]", m); }
    /** Snow lying n eighths high; only on ground, and never on more than it can carry. */
    public void drift(double x, double z, int n) { int y = feet(x, z), c = cell(x, z); if (y < 1 || y + sea >= ny || get(c, y + sea) != 0 || blocks.containsKey(c * ny + y + sea - 1)) return; block(c, y + sea, "minecraft:snow[layers=" + clip(n, 1, 7) + "]", SNOW); }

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
    public void cache(int c, String tier) { cache(c, feet(X[c], Z[c]), tier); }
    /** Chest on the floor whose feet level is y, with room to open it. */
    public void cache(int c, int y, String tier) { int k = y + sea; for (int q = k; q < k + 3; q++) { blocks.remove(c * ny + q); set(c, q, AIR); } chest(X[c], y, Z[c], tier); }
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
    public int settle() { int k = loose(kinds(1, 3), false, 0, true); blocks.keySet().removeIf(q -> { int m = v[q]; return m == 0 || m == fluid.id; }); return k; }
    /** Camera places for tools/isles/view.py: feet height, only used by the previewer. */
    public void camera(String name, double[] eye, double ey, double[] aim, double ay) { label(eye[0], eye[eye.length - 1], "eye: " + name, (int) Math.round(ey)); label(aim[0], aim[aim.length - 1], "aim: " + name, (int) Math.round(ay)); }
}
