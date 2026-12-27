package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * What the seven temples share. One lost sea people, the Tidewrights, built them all:
 * tideline (a dark prismarine course at the same height above the sea), crest (an anchor whose arms are two waves), prow horns, moon gates, hook lamps.
 * Port of the helpers of temples.py. Everything drawn through a Frame counts as built, its air included.
 */
class TempleKit extends Volume {
    static final double PI = Math.PI; static final int TL = 5;
    /** The natural side of an island: ground, trees, shore plants, beach, rock bands, climate. */
    record Pal(String name, Mat top, String[] tr, String shore, Mat beach, Mat[] rock, double temp, double humid) {}
    static final Map<String, Pal> PALS = Map.ofEntries(
        p("lush", "jungle", GRASS_LUSH, "jungle palm jungle", "palm", SAND, .36, .62, ANDESITE, STONE, ANDESITE, CALCITE, STONE, ANDESITE, TUFF),
        p("temperate", "forest", GRASS, "oak oak birch", "bush", SAND, 0, .15, STONE, ANDESITE, STONE, STONE, GRAVEL),
        p("cherry", "cherry grove", GRASS_CHERRY, "cherry cherry birch", "bush", SAND, 0, -.1, CALCITE, STONE, CALCITE, ANDESITE, CALCITE),
        p("autumn", "autumn wood", GRASS, "autumn gold autumn", "bush", GRAVEL, 0, .2, ANDESITE, STONE, TUFF, STONE),
        p("savanna", "savanna", GRASS_DRY, "acacia", "palm", SAND, .36, -.6, TERRACOTTA, TERRACOTTA_ORANGE, SANDSTONE, TERRACOTTA, TERRACOTTA_WHITE),
        p("cold", "snowy pines", SNOW, "pine", "bush", GRAVEL, -.4, .1, STONE, ANDESITE, STONE, DEEPSLATE),
        p("taiga", "taiga", GRASS_COLD, "pine pine birch", "bush", GRAVEL, -.3, .3, ANDESITE, STONE, TUFF, DEEPSLATE),
        p("storm", "storm heath", GRASS_DARK, "pine dead", "bush", GRAVEL, -.3, .1, BASALT, BASALT, DEEPSLATE, BASALT, TUFF),
        p("ash", "ash waste", GRAVEL, "dead", "bush", GRAVEL, -.2, -.5, BASALT, BLACKSTONE, DEEPSLATE, BASALT),
        p("pale", "pale wood", GRASS_COLD, "pale dead", "bush", SAND, -.2, .6, CALCITE, TUFF, ANDESITE, CALCITE),
        p("desert", "desert", SAND, "palm acacia", "palm", SAND, .78, -.6, SANDSTONE, SANDSTONE, TERRACOTTA_WHITE, SANDSTONE, TERRACOTTA_YELLOW),
        p("mangrove", "mangrove", GRASS_DARK, "mangrove jungle", "palm", MUD, .5, .62, TUFF, STONE, MUD, STONE));
    private static Map.Entry<String, Pal> p(String k, String n, Mat top, String tr, String shore, Mat beach, double t, double h, Mat... rock) { return Map.entry(k, new Pal(n, top, tr.split(" "), shore, beach, rock, t, h)); }

    final long s; final Pal p;
    TempleKit(int n, int ny, long seed, int sea, String pal) { super(n, ny, seed, sea); s = seed; p = PALS.get(pal); this.pal = p.name; temp = p.temp; humid = p.humid; if (pal.equals("cherry")) { humid = -.3; relief = .7; variant = 1; } if (pal.equals("mangrove")) relief = -1; zoom = 1.3; }

    // ---------------------------------------------------------------- terrain helpers
    static double wrap(double a) { return Math.atan2(Math.sin(a), Math.cos(a)); }
    static int rint(double a) { return (int) Math.rint(a); }
    double[] wob(double a, double b, int k) { return field((x, z, c) -> a * fbm(x / b, z / b, s + k) + a * .25 * fbm(x / 7, z / 7, s + k + 4, 2)); }
    static double ell(double x, double z, double cx, double cz, double rx, double rz, double a) { double ca = Math.cos(a), sa = Math.sin(a), u = (x - cx) * ca + (z - cz) * sa, v = -(x - cx) * sa + (z - cz) * ca; return (hypot(u / rx, v / rz) - 1) * Math.min(rx, rz); }
    /** Blocks to the coast: + inland, - at sea. */
    double[] coast(double[] f) { return Grid.gauss(sdist(mask((x, z, c) -> f[c] < 0)), nx, nz, .8, false); }
    /** H = height of the plateau, W = width of the shore ramp (small = cliff), out = slope of the seabed. */
    double[] profile(double[] d, Cell H, Cell W, double out, double shelf, double rough) {
        return field((x, z, c) -> { double e = d[c]; if (e > 0) return .9 + H.at(x, z, c) * sm(0, 1, Math.pow(clip(e / W.at(x, z, c), 0, 1), .85) * .999) + rough * fbm(x / 20, z / 20, s + 11) * clip(e / 9, 0, 1);
            return Math.max(-(1.2 + Math.max(-e - shelf, 0) * out + Math.max(-e, 0) * .12) + 1.2 * fbm(x / 9, z / 9, s + 12) * clip(-e / 5, 0, 1), 2 - sea); });
    }
    static Cell k(double v) { return (x, z, c) -> v; }
    void steps(double[] h, double st, double k, double lo) { edit(h, (v, x, z, c) -> { if (v <= lo) return v; double t = (v - lo) / st, f = Math.floor(t), q = lo + st * (f + sm(.55, 1, t - f)); return v * (1 - k) + q * k; }); }
    void flat(double[] h, double cx, double cz, double r, double y, double b) { edit(h, (v, x, z, c) -> { double e = hypot(x - cx + 3 * fbm(x / 14, z / 14, s + 31), z - cz + 3 * fbm(x / 14, z / 14, s + 32)), k = 1 - sm(r, r + b, e); return v * (1 - k) + y * k; }); }
    void flat(double[] h, double[] at, double r, double y, double b) { flat(h, at[0], at[1], r, y, b); }
    /** Sea-cut notch at the waterline and broken cliff faces where w (0..1) says so. */
    void erode(double[] d, double[] w, double sx, double sy, double sz) {
        N3 N = noise3(sx, sy, sz, 3, 9); int ST = STONE.id;
        carve((c, Y, m) -> { if (m != ST || Y <= 2 || w[c] <= .3 || d[c] >= 15) return false; int y = Y - sea; double e = d[c]; double n = 9;
            if (e < 9 && y > 3) { n = N.at(c, Y); if (n > .27 + .05 * e / 3) return true; } if (e > -1 && w[c] > .35 && y > -3 && y < 6) { if (n == 9) n = N.at(c, Y); return e < (1.5 + 5 * w[c] + 4 * n) * clip(1 - Math.abs(y - 1.5) / 4.5, 0, 1); } return false; });
    }
    void erode(double[] d, double[] w) { erode(d, w, 13, 6, 13); }
    void talus(double[] d, double[] w, int n, double r0, double r1) {
        int[] k = cells((x, z, c) -> d[c] < 1 && d[c] > -9 && w[c] > .45); if (k.length == 0) return; int[] pick = r.integers(0, k.length, n);
        for (int i : pick) { double q = r.uniform(r0, r1), x = X[k[i]], z = Z[k[i]]; ball(x, Math.max(at(x, z), -3) - .2 * q, z, q, STONE, q * .75); }
    }
    void talus(double[] d, double[] w, int n) { talus(d, w, n, 1, 3.2); }
    int[] cells(Test t) { int[] k = new int[n2]; int n = 0; for (int c = 0; c < n2; c++) if (t.at(X[c], Z[c], c)) k[n++] = c; return Arrays.copyOf(k, n); }
    void stack(double x, double z, double R, double h) {
        double a = r.uniform(0, 6), lx = r.uniform(-.12, .12), lz = r.uniform(-.12, .12);
        sdf((u, y, v) -> hypot(u - x - lx * y, v - z - lz * y) - (R * (1.05 - .35 * clip(y / h, 0, 1)) + R * .22 * Math.sin(Math.atan2(v - z, u - x) * 3 + a + y / 5) - 1.2 * Math.exp(-(y - 1) * (y - 1) / 5) + Math.max(0, -y) * .35), STONE, x - R * 3, x + R * 3, 1 - sea, h, z - R * 3, z + R * 3);
    }
    void stacks(List<double[]> q) { for (double[] a : q) stack(a[0], a[1], a[2], a[3]); }
    void clothe(int depth, double slope, int beachH) { strata(p.rock, 3, 6); skin(p.top, Opt.o().on(p.rock).beach(p.beach).beachH(beachH).depth(depth).slope(slope).bed(p.beach == MUD ? MUD : SAND)); }
    void clothe() { clothe(3, 1.5, 2); }
    void plant(double dens, double[] keep, int maxH) {
        double[] t = field((x, z, c) -> sm(-.25, .35, fbm(x / 26, z / 26, s + 41))); int[] f = floor(); Mat top = p.top; Mat[] K = {top, MOSS, PODZOL}, B = {top, MOSS, PODZOL, p.beach};
        forest(p.tr, dens, Opt.o().where((x, z, c) -> keep[c] * t[c] * (1 - sm(maxH * .55, maxH, f[c] - sea))).lo(3).hi(maxH).on(K)); forest("bush", .02, Opt.o().where((x, z, c) -> keep[c] * (.35 + .65 * t[c])).lo(3).on(K)); forest(p.shore, dens * .45, Opt.o().where(keep).lo(2).hi(4).slope(.8).on(B));
        if (top == GRASS || top == GRASS_LUSH || top == GRASS_CHERRY || top == GRASS_COLD) scatter(FLOWERS, .012, Opt.o().where((x, z, c) -> keep[c] * sm(0, .4, fbm(x / 11, z / 11, s + 42))).lo(3).hi(maxH).slope(1).on(top));
    }
    void reefs(Cell w, double dens) { scatter(new Mat[]{CORAL_PINK, CORAL_YELLOW, CORAL_BLUE, CORAL_RED, KELP, KELP}, dens, Opt.o().where((x, z, c) -> w.at(x, z, c) * sm(-.05, .4, fbm(x / 13, z / 13, s + 51))).sea().height(1, 4)); }
    /** A stream sunk one block into the ground that runs in direction a and drops as falls wherever the ground drops, until the sea. */
    void cascade(double x, double z, double a, double L, int w, double wo) {
        double ph = r.uniform(0, 6); int[] f = floor(); double[] ks = arange(-(w - 1) / 2., w / 2., .5); int[] prev = new int[ks.length]; Arrays.fill(prev, 999); double ca = Math.cos(a), sa = Math.sin(a);
        for (double t : arange(0, L, .5)) { double b = wo * (Math.sin(t / 7 + ph) - Math.sin(ph)); for (int q = 0; q < ks.length; q++) {
            double u = x + ca * t - sa * (b + ks[q]), v = z + sa * t + ca * (b + ks[q]); int i = (int) (v + nz / 2.), j = (int) (u + nx / 2.); if (i < 0 || j < 0 || i >= nz || j >= nx) continue; int c = i * nx + j, g = f[c] - sea + 1, y = Math.min(g, prev[q]);
            if (g > 0) { for (int e = -1; e < 4; e++) raw(c, y + e, AIR); raw(c, y - 1, WATER); } if (prev[q] != 999 && prev[q] - y > 1) for (int e = Math.max(y, 0) - 1; e < prev[q]; e++) raw(c, e, WATER); prev[q] = y; } }
    }
    /** One block by column and height above the sea; outside is ignored. */
    void raw(int c, int y, Mat m) { y += sea; if (y >= 0 && y < ny) set(c, y, m); }
    double yawFrom(double a) { return Math.toDegrees(Math.atan2(Math.cos(a), -Math.sin(a))); }
    boolean disc(int c, double x, double z, double R) { return hypot(X[c] - x, Z[c] - z) < R; }
    void look(double a, double off, double y) { yaw = Math.toDegrees(Math.atan2(-Math.cos(a), Math.sin(a))) - off; atY = y; int[] f = floor(); double x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9; for (int c = 0; c < n2; c++) if (f[c] > sea) { x0 = Math.min(x0, X[c]); x1 = Math.max(x1, X[c]); z0 = Math.min(z0, Z[c]); z1 = Math.max(z1, Z[c]); } atX = (x0 + x1) / 2; atZ = (z0 + z1) / 2; }

    // ---------------------------------------------------------------- finish
    /** The dark course every Tidewright building wears. */
    void tideline(Test where, int y, Mat... on) { boolean[] k = Mat.set(on); int Y = sea + y; built(() -> { for (int c = 0; c < n2; c++) if (k[get(c, Y) & 255] && where.at(X[c], Z[c], c)) set(c, Y, PRISMARINE_DARK); }); }
    /** Moss, vines and stains on masonry. */
    void age(Test where, double pr, Mat[] to, double lo, double hi, Mat... on) {
        boolean[] k = Mat.set(on); int a = Math.max(0, sea + (int) lo), b = Math.min(ny, sea + (int) hi); int[] hit = new int[1 << 12]; int n = 0;
        for (int c = 0; c < n2; c++) { boolean w = where.at(X[c], Z[c], c); double q = w ? pr * clip(1 + 1.6 * fbm(X[c] / 6, Z[c] / 6, s + 61), 0, 2) : 0; for (int y = 0; y < ny; y++) { double e = r.random(); if (w && y >= a && y < b && e < q && k[get(c, y) & 255]) { if (n == hit.length) hit = Arrays.copyOf(hit, n * 2); hit[n++] = c * ny + y; } } }
        for (int i = 0; i < n; i++) { Mat m = to[r.integers(to.length)]; int c = hit[i] / ny, y = hit[i] % ny; built(() -> set(c, y, m)); }
    }
    /** Small bits not joined to the island, above the sea. */
    void drop() {
        byte[] low = new byte[n2 * (sea + 1)], own = new byte[low.length]; for (int c = 0; c < n2; c++) { System.arraycopy(v, c * ny, low, c * (sea + 1), sea + 1); System.arraycopy(tag, c * ny, own, c * (sea + 1), sea + 1); } // with its marks, or the raft of the picture is really built
        Map<Integer, String> keep = new LinkedHashMap<>(blocks); loose(kinds(1, 3, 4), true, 0, false); for (int c = 0; c < n2; c++) { System.arraycopy(low, c * (sea + 1), v, c * ny, sea + 1); System.arraycopy(own, c * (sea + 1), tag, c * ny, sea + 1); }
        blocks.keySet().removeIf(q -> v[q] == 0 && !keep.get(q).contains("air"));
    }

    // ---------------------------------------------------------------- playable: what must hold before the island is accepted
    private record Goal(String name, double x, double y, double z, double r, int gap) {}
    private final List<Goal> goals = new ArrayList<>(); private double[] from;
    /** Where the way in begins: a landing, kept clear. */
    void begin(double x, double z, double r) {
        int[] f = floor(); double b = 1e9; int best = cell(x, z); double[] rel = relief(f, 3); for (int c = 0; c < n2; c++) { double e = hypot(X[c] - x, Z[c] - z); if (e < b && e < 24 && rel[c] <= 1 && f[c] >= sea && f[c] < sea + 9 && tag[c * ny + f[c]] == AUTO) { b = e; best = c; } }
        landing(X[best], Z[best], r); from = new double[]{X[best], f[best] + 1 - sea, Z[best]};
    }
    /** A spot players must be able to reach from the landing on foot, swimming, diving, climbing and with jumps over at most gap blocks. */
    void reach(String name, double x, double y, double z, double r, int gap) { goals.add(new Goal(name, x, y, z, r, gap)); }
    final List<String> unreached = new ArrayList<>(); String note = "";
    /** Last step of every temple: falls that hold still, coral that does not die in the air, nothing floating, every route walked. An unreachable goal makes the engine draw the island again. */
    void finish() {
        drop(); settle(); coral(); face(); for (String t : Sight.hidden(this)) { unreached.add(t); needs.add(new Need(false, 0, 0, 1e6, Double.NaN, 1e6, 0, t)); } byte[] k = null; Map<Integer, BitSet> seen = new HashMap<>();
        for (Goal g : goals) { if (k == null) k = Route.look(this); byte[] K = k; BitSet b = seen.computeIfAbsent(g.gap, n -> Route.from(this, K, from[0], (int) from[1], from[2], n, 3)); if (!Route.hits(this, b, g.x, g.y, g.z, g.r)) { unreached.add(g.name); needs.add(new Need(false, from[0], from[2], 1e6, Double.NaN, 1e6, 0, g.name)); } }
    }
    /** Built water and lava with more of itself above and open air beside or below it is a fall: placed as one, so it does not spread when touched. */
    private void settle() {
        for (int c = 0; c < n2; c++) for (int y = 1; y < ny - 1; y++) { int i = c * ny + y, m = v[i]; if (tag[i] != BUILT || m != WATER.id && m != LAVA.id || v[i + 1] != m || blocks.containsKey(i)) continue; boolean open = v[i - 1] == 0; for (int d = 0; d < 4 && !open; d++) { int n = side(c, d); open = n >= 0 && Mat.kind(v[n * ny + y]) == 0; } if (open) blocks.put(i, m == WATER.id ? "minecraft:water[level=8]" : "minecraft:lava[level=8]"); }
    }
    /** Turns every inscription to where it can be read, or sets it a few steps aside, when later building steps or the ground closed the view; at worst the view is dug free. Then the place is ours, so nothing of the pack grows into it. */
    private void face() {
        for (int n = 0; n < anchors.size(); n++) {
            Anchor a = anchors.get(n); if (!a.kind().equals(Anchor.HOOK) || !a.arg().startsWith("sign:")) continue; int w0 = Sight.way((int) a.r()), y = a.y() + sea, c0 = cell(a.x(), a.z()), best = c0, way = -1, by = y; double least = 1e9;
            for (int dy = 0; dy < 3; dy++) for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) for (int t = 0; t < 4; t++) {
                int w = (w0 + new int[]{0, 1, 3, 2}[t]) % 4, e = dy == 2 ? -1 : dy, c = cell(a.x() + dx, a.z() + dz); double cost = 3 * hypot(dx, dz) + 4 * Math.abs(e) + (t == 0 ? 0 : t == 3 ? 2 : 1); if (cost >= least || !spot(c, y + e, c == c0 && e == 0) || !view(c, y + e, w)) continue; least = cost; best = c; way = w; by = y + e; }
            boolean dig = way < 0; if (dig) way = w0; if (best != c0 || by != y || way != w0) { String t = blocks.get(c0 * ny + y); if (t == null) continue; boolean wet = v[best * ny + by] == WATER.id || t.contains("waterlogged=true") && best == c0 && by == y; int o = c0 * ny + y; if (best != c0 || by != y) { blocks.remove(o); v[o] = (byte) (t.contains("waterlogged=true") ? WATER.id : 0); tag[o] = BUILT; }
                block(best, by, "minecraft:dark_oak_sign[rotation=" + Sight.turn(way) + ",waterlogged=" + wet + "]", LEAVES); a = new Anchor(a.kind(), X[best], by - sea, Z[best], a.arg(), Sight.code(way, false)); anchors.set(n, a); }
            boolean wet = blocks.get(best * ny + by).contains("waterlogged=true"); for (int[] e : Sight.SPACE) { int i = ahead(best, way, e[0]) * ny + by + e[1]; if (dig && v[i] != 0 && v[i] != WATER.id || tag[i] == WILD) { blocks.remove(i); v[i] = (byte) (wet ? WATER.id : 0); } tag[i] = BUILT; }
        }
    }
    private int ahead(int c, int w, int d) { return cell(X[c] + Sight.WAY[w][0] * d, Z[c] + Sight.WAY[w][1] * d); }
    /** Ground for a sign with its own place free, not where a chest, a lamp or a door of the trial is. */
    private boolean spot(int c, int y, boolean own) { if (y < 2 || y > ny - 3) return false; int i = c * ny + y; if (own) return true; if (blocks.containsKey(i) || v[i] != 0 && v[i] != WATER.id && tag[i] != WILD || Mat.kind(v[i - 1]) != 1 || tag[i - 1] == WILD || blocks.containsKey(i - 1)) return false; for (Anchor a : anchors) if (!a.kind().equals(Anchor.LABEL) && !a.kind().equals(Anchor.SITE) && a.y() + sea - y < 3 && a.y() + sea >= y && hypot(a.x() - X[c], a.z() - Z[c]) < 1.2) return false; return true; }
    private boolean view(int c, int y, int w) { for (int[] e : Sight.SPACE) { int i = ahead(c, w, e[0]) * ny + y + e[1]; if (blocks.containsKey(i) || v[i] != 0 && v[i] != WATER.id && tag[i] != WILD) return false; } return true; }
    private int side(int c, int d) { int x = c % nx + (d == 0 ? 1 : d == 1 ? -1 : 0), z = c / nx + (d == 2 ? 1 : d == 3 ? -1 : 0); return x < 0 || z < 0 || x >= nx || z >= nz ? -1 : z * nx + x; }
    private void coral() {
        for (int c = 0; c < n2; c++) for (int y = 1; y < ny - 1; y++) { int i = c * ny + y; String t = v[i] == CORAL_PINK.id ? "pink" : v[i] == CORAL_BLUE.id ? "blue" : v[i] == CORAL_YELLOW.id ? "yellow" : v[i] == CORAL_RED.id ? "red" : null; if (t == null) continue; boolean wet = v[i + 1] == WATER.id || v[i - 1] == WATER.id; for (int d = 0; d < 4 && !wet; d++) { int n = side(c, d); wet = n >= 0 && v[n * ny + y] == WATER.id; } if (!wet) blocks.put(i, "minecraft:" + t + "_concrete"); }
    }

    // ---------------------------------------------------------------- a building's own axes: u right, v forward, turned by quarter turns
    interface F3 { double at(double u, double y, double v); }
    final class Frame {
        final double x, z, a; final int y, q, c, sn;
        Frame(double x, double z, double y, int q) { this.x = Math.floor(x) + .5; this.z = Math.floor(z) + .5; this.y = rint(y); this.q = Math.floorMod(q, 4); c = new int[]{1, 0, -1, 0}[this.q]; sn = new int[]{0, 1, 0, -1}[this.q]; a = this.q * PI / 2; }
        double X(double u, double v) { return x + u * c - v * sn; } double Z(double u, double v) { return z + u * sn + v * c; }
        double[] P(double u, double v) { return new double[]{X(u, v), Z(u, v)}; }
        double U(double X, double Z) { return (X - x) * c + (Z - z) * sn; } double V(double X, double Z) { return -(X - x) * sn + (Z - z) * c; }
        void box(double u0, double y0, double v0, double u1, double y1, double v1, Mat m, boolean over) { built(() -> TempleKit.this.box(X(u0, v0), y0 + y, Z(u0, v0), X(u1, v1), y1 + y, Z(u1, v1), m, false, over)); }
        void box(double u0, double y0, double v0, double u1, double y1, double v1, Mat m) { box(u0, y0, v0, u1, y1, v1, m, true); }
        void air(double u0, double y0, double v0, double u1, double y1, double v1) { box(u0, y0, v0, u1, y1, v1, AIR, true); }
        void put(double u, double Y, double v, Mat m) { built(() -> TempleKit.this.put(X(u, v), Y + y, Z(u, v), m, true)); }
        void put(double u, double Y, double v, Mat m, boolean over) { built(() -> TempleKit.this.put(X(u, v), Y + y, Z(u, v), m, over)); }
        void cyl(double u, double y0, double y1, double v, double r, Mat m, double r2, double hollow, boolean over) { built(() -> TempleKit.this.cyl(X(u, v), y0 + y, y1 + y, Z(u, v), r, m, r2, hollow, over)); }
        void cyl(double u, double y0, double y1, double v, double r, Mat m) { cyl(u, y0, y1, v, r, m, r, 0, true); }
        void cone(double u, double y0, double y1, double v, double r, double r2, Mat m) { cyl(u, y0, y1, v, r, m, r2, 0, true); }
        void ring(double u, double y0, double y1, double v, double r, Mat m, double thick) { cyl(u, y0, y1, v, r, m, r, thick, true); }
        void ball(double u, double Y, double v, double r, Mat m, double ry) { built(() -> TempleKit.this.ball(X(u, v), Y + y, Z(u, v), r, m, ry, true)); }
        void ball(double u, double Y, double v, double r, Mat m) { ball(u, Y, v, r, m, r); }
        void tube(double[][] p, double[] r, Mat m) { double[][] o = new double[p.length][]; for (int i = 0; i < p.length; i++) o[i] = new double[]{X(p[i][0], p[i][2]), p[i][1] + y, Z(p[i][0], p[i][2])}; built(() -> TempleKit.this.tube(o, r, m, true)); }
        void tube(double r, Mat m, double[]... p) { tube(p, new double[]{r}, m); }
        void sdf(F3 f, Mat m, double u0, double u1, double y0, double y1, double v0, double v1, boolean over) {
            double a = X(u0, v0), b = Z(u0, v0), e = X(u1, v1), d = Z(u1, v1); built(() -> TempleKit.this.sdf((X, Y, Z) -> f.at(U(X, Z), Y - y, V(X, Z)), m, Math.min(a, e), Math.max(a, e), y0 + y, y1 + y, Math.min(b, d), Math.max(b, d), over)); }
        void sdf(F3 f, Mat m, double u0, double u1, double y0, double y1, double v0, double v1) { sdf(f, m, u0, u1, y0, y1, v0, v1, true); }
        int at(double u, double v) { return TempleKit.this.at(X(u, v), Z(u, v)) - y; }
        void label(double u, double v, String t, double Y) { TempleKit.this.label(X(u, v), Z(u, v), t, (int) Y + y); }
        void label(double u, double v, String t) { TempleKit.this.label(X(u, v), Z(u, v), t); }
        void chest(double u, double Y, double v, String tier) { TempleKit.this.chest(X(u, v), (int) Y + y, Z(u, v), tier); }
        void hook(String n, double u, double Y, double v, double r) { TempleKit.this.hook(n, X(u, v), (int) Y + y, Z(u, v), r); }
        void guard(double u, double Y, double v, String n) { TempleKit.this.guard(X(u, v), (int) Y + y, Z(u, v), n); }
        /** Compass name of the way a local direction points. */
        String dir(double du, double dv) { double X = du * c - dv * sn, Z = du * sn + dv * c; return Math.abs(X) > Math.abs(Z) ? X > 0 ? "east" : "west" : Z > 0 ? "south" : "north"; }
        void block(double u, double Y, double v, String st, Mat m) { TempleKit.this.block(X(u, v), Y + y, Z(u, v), st, m); }

        // ---------------------------------------------------------------- the Tidewrights' motifs
        void crest(double u, double Y, double v, Mat a, Mat b) { for (int j = 0; j < CREST.length; j++) { String w = CREST[CREST.length - 1 - j]; for (int i = 0; i < 9; i++) if (w.charAt(i) != '.') put(u + i - 4, Y + j, v, w.charAt(i) == 'G' ? b : a); } }
        void crest(double u, double Y, double v) { crest(u, Y, v, VERDIGRIS, GOLD); }
        void horn(double u, double Y, double v, double du, double dv, double l, double h, double r, Mat m) {
            double[][] p = new double[7][]; for (int i = 0; i < 7; i++) { double t = i / 6.; p[i] = new double[]{u + du * l * t, Y + h * Math.pow(t, 2.2), v + dv * l * t}; } tube(p, linspace(r, .55, 7), m); put(p[6][0], p[6][1] + 1, p[6][2], GOLD); }
        void lamp(double u, double v, int du, int dv, int h, double Y, Mat m) { box(u, Y - 1, v, u, Y, v, PRISMARINE_DARK); box(u, Y + 1, v, u, Y + h, v, m); put(u + du, Y + h, v + dv, m); put(u + 2 * du, Y + h, v + 2 * dv, m); put(u + 2 * du, Y + h - 1, v + 2 * dv, SEA_LANTERN); }
        void lamp(double u, double v, int du, int dv, int h, Mat m) { lamp(u, v, du, dv, h, at(u, v), m); }
        void lamp(double u, double v, int du, int dv, int h) { lamp(u, v, du, dv, h, VERDIGRIS); }
        void pillar(double u, double v, double y0, double h, double r, Mat m, Mat trim, double keep) { int H = Math.max(2, (int) (h * keep)); cyl(u, y0, y0 + 1, v, r + .9, m); cyl(u, y0 + 2, y0 + H - 1, v, r, m); if (keep >= 1) { cyl(u, y0 + h - 2, y0 + h - 2, v, r + .4, trim); cyl(u, y0 + h - 1, y0 + h - 1, v, r + .9, m); } }
        /** Round gate standing free: opening radius r, its centre r - 1 above Y. */
        void moongate(double u, double v, double Y, double r, double th, Mat m, Mat trim, double fl) {
            double c = Y + r - 1, R = r + 5;
            sdf((a, h, e) -> { double k = hypot(a - u, h - c - .5); return Math.max(Math.max(k - (r + 2.6), -(k - r)), Math.abs(e - v) - th - .4); }, m, u - R, u + R, Y - 3, c + R, v - R, v + R);
            sdf((a, h, e) -> { double k = hypot(a - u, h - c - .5); return Math.max(Math.max(k - (r + .9), -(k - r)), Math.abs(e - v) - th - 1.3); }, trim, u - R, u + R, Y - 3, c + R, v - R, v + R);
            sdf((a, h, e) -> Math.max(Math.max(Math.abs(a - u) - (r + 3.4), Math.abs(h - Y + .5) - 1.6 + fl), Math.abs(e - v) - th - 1.6), m, u - R, u + R, Y - 3, c + R, v - R, v + R);
            for (int g = -1; g <= 1; g += 2) horn(u + (r + 2) * Math.cos(.95) * g, c + (r + 2) * Math.sin(.95), v, g, 0, r * .7, r * .75, 1.4, trim);
        }
        /** A short text on a waxed sign; the words belong to Lore under this key. */
        void sign(double u, double Y, double v, double du, double dv, String key) { int rot = switch (dir(du, dv)) { case "south" -> 0; case "west" -> 4; case "north" -> 8; default -> 12; }; if (Mat.kind(TempleKit.this.get(cell(X(u, v), Z(u, v)), (int) Y + y + sea - 1)) % 2 == 0) put(u, Y - 1, v, PRISMARINE_DARK); boolean wet = TempleKit.this.get(cell(X(u, v), Z(u, v)), (int) Y + y + sea) == WATER.id; block(u, Y, v, "minecraft:dark_oak_sign[rotation=" + rot + ",waterlogged=" + wet + "]", LEAVES); hook("sign:" + key, u, Y, v, Sight.code(Sight.of(dir(du, dv)), false)); }
        void reach(String name, double u, double Y, double v, double r, int gap) { TempleKit.this.reach(name, X(u, v), Y + y, Z(u, v), r, gap); }
        /** A ladder from y0 up to y1 against the wall that lies behind it; (du, dv) points away from the wall. */
        void ladder(double u, double y0, double y1, double v, double du, double dv) { for (double e = y0; e <= y1; e++) block(u, e, v, "minecraft:ladder[facing=" + dir(du, dv) + "]", VINE); }
        void protect(double u0, double y0, double v0, double u1, double y1, double v1) { TempleKit.this.protect(X(u0, v0), y0 + y, Z(u0, v0), X(u1, v1), y1 + y, Z(u1, v1)); }
        /** Two opposite corners of a box the trial changes, as hooks name.a and name.b. */
        void span(String n, double u0, double y0, double v0, double u1, double y1, double v1) { hook(n + ".a", u0, y0, v0, 0); hook(n + ".b", u1, y1, v1, 0); }
        /** A copper bulb the trial lights. */
        void bulb(String n, double u, double Y, double v) { block(u, Y, v, "minecraft:waxed_oxidized_copper_bulb[lit=false,powered=false]", VERDIGRIS); hook(n, u, Y, v, 0); }
    }
    /** A sign on the ground at a place in the open. */
    void sign(double x, double z, Frame f, String key) { f.sign(f.U(x, z), at(x, z) - f.y, f.V(x, z), 0, 1, key); }
    private static final String[] CREST = {"....G....", "...G.G...", "....V....", "..VVVVV..", "....V....", "....V....", "V...V...V", "VV..V..VV", "VVV.V.VVV", ".VVVVVVV.", "...VVV..."};
}
