package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * What the twelve trials of the second generation share: a building's own axes, falls and coral that hold still, routes that are walked before an island is accepted,
 * hooks for the game (temple/). Grown out of design/TrialKit, which stays as it is for the islands of earlier versions.
 */
class TrialKit extends Volume {
    static final double PI = Math.PI;
    final long s;
    TrialKit(int n, int ny, long seed, int sea) { super(n, ny, seed, sea); s = seed; }
    /** What each exact state was drawn as: one that was painted over later must not come back through the list of states. */
    private final Map<Integer, Mat> drawnAs = new HashMap<>();
    @Override public void block(double x, double y, double z, String state, Mat m) { if (inside(x, z)) block(cell(x, z), (int) (y + sea), state, m); }
    @Override public void block(int c, int y, String state, Mat m) { if (y < 0 || y >= ny) return; super.block(c, y, state, m); drawnAs.put(c * ny + y, m); }
    void stale() { blocks.keySet().removeIf(q -> drawnAs.containsKey(q) && drawnAs.get(q).id != v[q]); }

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

    // ---------------------------------------------------------------- things that must hold together
    /** Trees of the picture must not eat into the ground: the game leaves them out, and their trunks would stay as holes. */
    void woods(Runnable f) { byte[] was = v.clone(), own = tag.clone(); f.run(); for (int i = 0; i < v.length; i++) if (tag[i] == WILD && Mat.kind(was[i]) != 0) { v[i] = was[i]; tag[i] = own[i]; } }
    /** A palm whose trunk is joined block to block and whose fronds all hang on the crown. */
    void palm(double x, double z, int h) {
        x = Math.floor(x) + .5; z = Math.floor(z) + .5; int y = at(x, z), dir = r.integers(0, 4), bend = r.integers(1, 4); if (y < 1) return; int[][] D = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}}; double X = x, Z = z; List<double[]> t = new ArrayList<>(); for (int i = 0; i < h; i++) { t.add(new double[]{X, y + i, Z}); if (bend > 0 && i > h / 3 && i < h - 1 && (i - h / 3) % 2 == 0) { bend--; X += D[dir][0]; Z += D[dir][1]; t.add(new double[]{X, y + i, Z}); } }
        for (double[] q : t) block(q[0], q[1], q[2], "minecraft:jungle_log[axis=y]", LOG); int top = y + h; List<double[]> f = new ArrayList<>(); f.add(new double[]{X, top, Z}); for (int d = 0; d < 4; d++) { int a = D[d][0], b = D[d][1], c = D[(d + 1) % 4][0], e = D[(d + 1) % 4][1]; for (int i = 1; i <= 3; i++) f.add(new double[]{X + a * i, top, Z + b * i}); f.add(new double[]{X + a * 3, top - 1, Z + b * 3}); f.add(new double[]{X + a * 4, top - 1, Z + b * 4}); f.add(new double[]{X + a + c, top, Z + b + e}); f.add(new double[]{X + a * 2 + c, top, Z + b * 2 + e}); f.add(new double[]{X + a * 2 + c * 2, top, Z + b * 2 + e * 2}); f.add(new double[]{X + a * 2 + c * 2, top - 1, Z + b * 2 + e * 2}); }
        for (double[] q : f) if (inside(q[0], q[2]) && kindOf(cell(q[0], q[2]), (int) q[1] + sea) == 0) block(q[0], q[1], q[2], "minecraft:jungle_leaves[distance=1,persistent=true,waterlogged=false]", LEAVES_JUNGLE);
    }
    /** Walls and fences say which sides they join, as they would when a player sets them. */
    private void join() {
        int[] step = {-nx, nx, 1, -1}; String[] name = {"north", "south", "east", "west"}; Map<Integer, String> now = new HashMap<>();
        for (var q : blocks.entrySet()) { String t = q.getValue(); int at = t.indexOf('['); String id = at < 0 ? t : t.substring(0, at); boolean wall = id.endsWith("_wall"), fence = id.endsWith("_fence"), bars = id.endsWith("iron_bars") || id.endsWith("_pane"); if (!wall && !fence && !bars) continue; int c = q.getKey() / ny, y = q.getKey() % ny; StringBuilder o = new StringBuilder(id).append('['); boolean ns = true, ew = true; int n = 0;
            for (int d = 0; d < 4; d++) { int e = c + step[d]; boolean on = false; if (e >= 0 && e < n2) { String u = blocks.get(e * ny + y); int k = kindOf(e, y); on = bars && u != null && (u.contains("iron_bars") || u.contains("_pane")) || u != null && (u.contains("_wall[") || u.contains("_fence[") || u.endsWith("_wall") || u.endsWith("_fence")) ? u.contains("_wall") == wall && !u.contains("_sign") && !u.contains("torch") : k == 1 && (u == null || !u.contains("slab") && !u.contains("stairs") && !u.contains("chain") && !u.contains("lantern") && !u.contains("barrel") && !u.contains("pot[")); } if (on) n++; if (d < 2) ns &= on; else ew &= on; o.append(name[d]).append('=').append(wall ? on ? "low" : "none" : on ? "true" : "false").append(','); }
            if (wall) { String up = y + 1 < ny ? blocks.get(q.getKey() + 1) : null; boolean over = kindOf(c, y + 1) != 0 || up != null; o.append("up=").append(over || !(n == 2 && (ns || ew))).append(','); } now.put(q.getKey(), o.append("waterlogged=false]").toString()); }
        blocks.putAll(now);
    }

    // ---------------------------------------------------------------- coast and caves
    /** 1 where the coast may be broken, 0 within `near` blocks of the way and rising over 7 more. */
    double[] free(double[][] way, double near) { Line l = seg(way); return field((x, z, c) -> sm(near, near + 7, l.d()[c])); }
    /** Bays, narrow notches and one corner that fell into the sea. p is a plan's relief (0 = shore), safe says where it may happen. Returns the broken corner: x, z, inward direction, half width. */
    double[] weather(double[] p, double[] safe, double bays, int notches) {
        double[] wide = noise(34, seed + 21, 2), fine = noise(9, seed + 22, 3); edit(p, (e, x, z, c) -> Math.min(e, .09 * (Math.min(nx / 2. - Math.abs(x), nz / 2. - Math.abs(z)) - 15))); /* no land at the edge of the drawing */ edit(p, (e, x, z, c) -> e + safe[c] * (bays * wide[c] + .4 * bays * fine[c]) * sm(2.6, .6, Math.abs(e)));
        int[] edge = cells((x, z, c) -> Math.abs(p[c]) < .12 && safe[c] > .8); if (edge.length == 0) return new double[]{0, 0, 1, 0, 0}; double[] gx = gradX(p), gz = gradZ(p); Near q = new Near();
        for (int i = 0; i < notches; i++) { int c = edge[r.integers(edge.length)]; double L = hypot(gx[c], gz[c]) + 1e-6, a = Math.atan2(gz[c] / L, gx[c] / L) + r.uniform(-.6, .6), len = r.uniform(7, 17), rad = r.uniform(1.6, 3.8), x0 = X[c] - 5 * Math.cos(a), z0 = Z[c] - 5 * Math.sin(a); double[][] cut = {{x0, z0}, {x0 + Math.cos(a) * (len + 5), z0 + Math.sin(a) * (len + 5)}};
            edit(p, (e, x, z, d) -> { if (hypot(x - x0, z - z0) > 40 || safe[d] < .3) return e; Grid.seg(x, z, cut, q); double wd = rad * (1.25 - .85 * q.t); return q.d < wd + 1.6 ? Math.min(e, -.55 + .7 * Math.max(0, q.d - wd) + (1 - safe[d]) * 2) : e; }); }
        int b = edge[r.integers(edge.length)]; double L = hypot(gx[b], gz[b]) + 1e-6, nx0 = gx[b] / L, nz0 = gz[b] / L, deep = r.uniform(6, 12), half = r.uniform(10, 18), skew = hash(seed, 4, 9) - .5;
        edit(p, (e, x, z, c) -> { double in = (x - X[b]) * nx0 + (z - Z[b]) * nz0, al = -(x - X[b]) * nz0 + (z - Z[b]) * nx0; if (in < -34 || in > deep * 2 || Math.abs(al) > half * 1.8 || safe[c] < .3) return e; double d = hypot(al / half, Math.max(0, in + .35 * al * skew) / deep) + .22 * fine[c] + .3 * wide[c], k = sm(1.15, .7, d) * sm(-34, -20, in) * sm(.3, .7, safe[c]); return e + (Math.min(e, -.55 - 1.1 * sm(.9, .2, d)) - e) * k; });
        return new double[]{X[b], Z[b], nx0, nz0, half};
    }
    /** A six sided splinter of ice or crystal that leans. head: 0 a point, 1 broken off flat, 2 sheared at a slant, 3 a chisel. */
    void shard(double x, double z, double y0, double len, double R, double a, double lean, int head, Mat m) {
        double lx = Math.cos(a) * lean, lz = Math.sin(a) * lean, tip = len * (head == 0 ? .34 : .14), rot = hash((long) x, (long) z, seed) * 2, ca = Math.cos(rot + a), sa = Math.sin(rot + a), top = head == 0 ? len : len * (.68 + .14 * hash((long) x, (long) z, seed + 3)), rough = seed + 77;
        sdf((X, y, Z) -> { double t = y - y0, u = X - x - lx * t, v = Z - z - lz * t, s = u * ca + v * sa, o = -u * sa + v * ca, lid = switch (head) { case 1 -> top + 1.6 * fbm(X / 3, Z / 3, (long) rough, 2); case 2 -> top + 1.5 * s; case 3 -> top + 2.4 * R - 2.6 * Math.abs(o); default -> len; }; if (t > lid) return 9;
            double r = R * (head == 0 && t > len - tip ? (len - t) / tip : .8 + .22 * (1 - t / len)), d = 0; for (int i = 0; i < 3; i++) d = Math.max(d, Math.abs(u * Math.cos(rot + i * PI / 3) + v * Math.sin(rot + i * PI / 3))); return d - r; }, m,
            x + Math.min(0, lx * len) - R - 2, x + Math.max(0, lx * len) + R + 2, y0, y0 + len + 9, z + Math.min(0, lz * len) - R - 2, z + Math.max(0, lz * len) + R + 2, false);
    }
    /** Keeps hills from being cones: broken faces of rock on one side of a line through the island, and slips with a steep back. ok = 1 where the hill may change. Returns 1 where bare rock should show. */
    double[] scars(double[] h, double[] ok, double dir, int slips) {
        double[] bare = new double[n2], m = noise(30, seed + 41, 3), k = noise(11, seed + 42, 2); double cd = Math.cos(dir), sd = Math.sin(dir);
        edit(h, (a, x, z, c) -> { if (a < 6 || ok[c] < .5) return a; if (x * cd + z * sd + 26 * m[c] < 0) { double st = 6 + 2.5 * m[c], t = (a + 7 * m[c] + 2 * k[c]) / st, f = Math.floor(t), q = st * (f + sm(.3, .62, t - f)) - 3 * m[c] + 1.6 * k[c]; if (m[c] > .22) { q = 5 * Math.floor((a + 2 * k[c]) / 5) + 1; } bare[c] = k[c] > .1 ? .8 : 0; return a + (Math.max(3, q) - a) * ok[c]; } double st = 10 + 4 * m[c], t = (a + 4 * m[c]) / st, f = Math.floor(t), q = st * (f + sm(.16, .36, t - f) * .9 + .1 * (t - f)) + 1.2 * k[c]; bare[c] = 1; return a + (Math.max(3, q) - a) * ok[c]; });
        int[] at = cells((x, z, c) -> h[c] > 13 && ok[c] > .9); if (at.length == 0) return bare; double[] sx = gradX(h), sz = gradZ(h);
        for (int i = 0; i < slips; i++) { int c0 = at[r.integers(at.length)]; double L = hypot(sx[c0], sz[c0]) + 1e-6, dx = sx[c0] / L, dz = sz[c0] / L, R = r.uniform(10, 19), y0 = h[c0], x0 = X[c0], z0 = Z[c0]; if (L < .3) continue;
            edit(h, (a, x, z, c) -> { double in = (x - x0) * dx + (z - z0) * dz, al = Math.abs(-(x - x0) * dz + (z - z0) * dx) + 2.5 * k[c]; if (a < 3 || ok[c] < .5 || al > R || in > R * .9 || in < -R * 2.2) return a; double e = sm(R, R * .72, al) * ok[c], bed = y0 - 7 + in * .28 + 1.5 * k[c]; if (in < -R * .6) bed = Math.min(a + 2.2 * e, bed + 3); bare[c] = Math.max(bare[c], e); return Math.max(2, a + (Math.min(a, bed) - a) * e); }); }
        return bare;
    }
    /** A crooked passage a player can walk, from (x, z) in direction (dx, dz) until it comes out of the rock. y = height of the air over its floor. Returns points along its floor, the last one outside. */
    double[][] cleft(double x, double z, double dx, double dz, int y, double rad, Mat floor) {
        int n = 0; while (n < 90 && inside(x + dx * (n + 4), z + dz * (n + 4)) && at(x + dx * (n + 2), z + dz * (n + 2)) > y) n++; int len = n + 4; double ph = r.uniform(0, 6); double[][] t = new double[9][];
        for (int i = 0; i < 9; i++) { double e = len * i / 8., w = 2.4 * Math.sin(ph + i * .9) * Math.min(1, i / 2.); t[i] = new double[]{x + dx * e - dz * w, y + 1.3, z + dz * e + dx * w}; } tube(t, rad, null);
        for (int i = 0; i + 1 < 9; i++) for (double e = 0; e < 1; e += .05) { double X = t[i][0] + (t[i + 1][0] - t[i][0]) * e, Z = t[i][2] + (t[i + 1][2] - t[i][2]) * e; for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { int c = cell(X + a, Z + b), h = y - 1 + sea; if (kindOf(c, h) == 1 || kindOf(c, h - 1) == 1) set(c, h, floor); } }
        // two small lamps at the side, where the passage bends
        for (int i : new int[]{2, 6}) { int c = cell(t[i][0] - dz, t[i][2] + dx), h = y + sea; boolean roof = false; for (int e = h + 2; e < h + 8; e++) roof |= kindOf(c, e) == 1; if (roof && v[c * ny + h] == 0 && v[c * ny + h + 1] == 0 && kindOf(c, h - 1) == 1 && !blocks.containsKey(c * ny + h) && !blocks.containsKey(c * ny + h - 1)) block(c, h, "minecraft:lantern[hanging=false]", LANTERN); } return t;
    }
    int kindOf(int c, int y) { return Mat.kind(v[c * ny + y] & 255); }
    /** Deep water all round a moored raft. */
    boolean open(double x, double z) { for (int i = -6; i <= 6; i += 2) for (int j = -6; j <= 6; j += 2) if (at(x + i, z + j) > -2) return false; return true; }
    /** Raft, landing and the first view: out to sea from the landing, away from (fx, fz). Returns the direction seaward and the raft. */
    double[] moor(double[] land, double fx, double fz) {
        double a0 = Math.atan2(land[1] - fz, land[0] - fx), best = 1e9, ax = Math.cos(a0), az = Math.sin(a0); for (int i = 0; i < 9; i++) { double a = a0 + (i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * .2; int k = 0; while (k < 60 && !open(land[0] + Math.cos(a) * (k + 6), land[1] + Math.sin(a) * (k + 6))) k++; if (k + i * 1.5 < best) { best = k + i * 1.5; ax = Math.cos(a); az = Math.sin(a); } }
        double k = 0; while (k < 60 && !open(land[0] + ax * (k + 6), land[1] + az * (k + 6))) k++; double mx = land[0] + ax * (k + 6), mz = land[1] + az * (k + 6); raft(mx, mz); mustSail("landing", mx, mz, 9); return new double[]{ax, az, mx, mz};
    }

    // ---------------------------------------------------------------- finish
    /** Moss, vines and stains on masonry. */
    void age(Test where, double pr, Mat[] to, double lo, double hi, Mat... on) {
        boolean[] k = Mat.set(on); int a = Math.max(0, sea + (int) lo), b = Math.min(ny, sea + (int) hi); int[] hit = new int[1 << 12]; int n = 0;
        for (int c = 0; c < n2; c++) { boolean w = where.at(X[c], Z[c], c); double q = w ? pr * clip(1 + 1.6 * fbm(X[c] / 6, Z[c] / 6, s + 61), 0, 2) : 0; for (int y = 0; y < ny; y++) { double e = r.random(); if (w && y >= a && y < b && e < q && k[get(c, y) & 255]) { if (n == hit.length) hit = Arrays.copyOf(hit, n * 2); hit[n++] = c * ny + y; } } }
        for (int i = 0; i < n; i++) { Mat m = to[r.integers(to.length)]; int c = hit[i] / ny, y = hit[i] % ny; built(() -> set(c, y, m)); }
    }
    /** Small bits not joined to the island, above the sea. */
    void drop() {
        byte[] low = new byte[n2 * (sea + 1)], own = new byte[low.length]; for (int c = 0; c < n2; c++) { System.arraycopy(v, c * ny, low, c * (sea + 1), sea + 1); System.arraycopy(tag, c * ny, own, c * (sea + 1), sea + 1); } // the marks go with the blocks, or a preview raft turns real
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
        stale(); drop(); join(); settle(); coral(); pits(); legible(); byte[] k = null; Map<Integer, BitSet> seen = new HashMap<>();
        for (Goal g : goals) { if (k == null) k = TrialRoute.look(this); byte[] K = k; BitSet b = seen.computeIfAbsent(g.gap, n -> TrialRoute.from(this, K, from[0], (int) from[1], from[2], n, 3)); if (!TrialRoute.hits(this, b, g.x, g.y, g.z, g.r)) { unreached.add(g.name); needs.add(new Need(false, from[0], from[2], 1e6, Double.NaN, 1e6, 0, g.name)); } }
        // rock on too thin a foot is rare, and drawing the island once more is the surest cure
        if (unreached.isEmpty()) for (Support.Finding q : Check.audit(this)) if (q.must() && q.kind().startsWith("thin")) { needs.add(new Need(false, 0, 0, 1e6, Double.NaN, 1e6, 0, q.kind())); break; }
    }
    /** Slits and holes of a few blocks in open ground, two to four deep, are filled to the rim: they come from the noise of the terrain and lead nowhere. What has a way out sideways or something built in it is left alone. */
    private void pits() {
        int[] f = floor(); boolean[] seen = new boolean[n2]; int[] D = {1, -1, nx, -nx}, q = new int[16];
        for (int s = nx + 1; s < n2 - nx - 1; s++) {
            if (seen[s] || f[s] < sea) continue; int near = 0; for (int d : D) near = Math.max(near, f[s + d] - f[s]); if (near < 2) continue; int n = 1, rim = 999; q[0] = s; boolean ok = true; BitSet in = new BitSet(); in.set(s);
            for (int i = 0; i < n && ok; i++) for (int d : D) { int e = q[i] + d, x = e % nx; if (x == 0 || x == nx - 1 || e < nx || e >= n2 - nx) { ok = false; break; } if (in.get(e)) continue; if (f[e] >= f[s] + 2) { rim = Math.min(rim, f[e]); continue; } if (n >= 12) { ok = false; break; } in.set(e); q[n++] = e; }
            for (int i = 0; i < n; i++) seen[q[i]] = true; if (!ok || rim > f[s] + 5) continue; for (int i = 0; i < n && ok; i++) { ok = f[q[i]] >= sea && tag[q[i] * ny + f[q[i]]] == AUTO; for (int y = f[q[i]] + 1; y <= rim && ok; y++) { ok = !blocks.containsKey(q[i] * ny + y) && v[q[i] * ny + y] == 0 && tag[q[i] * ny + y] != BUILT; for (int d : D) ok &= in.get(q[i] + d) || Mat.kind(v[(q[i] + d) * ny + y] & 255) == 1; } } if (!ok) continue;
            for (Anchor a : anchors) if (in.get(cell(a.x(), a.z()))) ok = false; if (!ok) continue; for (int i = 0; i < n; i++) { int c = q[i]; byte top = v[c * ny + f[c]], under = v[c * ny + f[c] - 1]; for (int y = f[c]; y <= rim; y++) { v[c * ny + y] = y == rim ? top : under; tag[c * ny + y] = AUTO; } }
        }
    }
    /** An inscription: the cell it stands in, the way it looks (see Sight). */
    record Read(String key, int c, int y, int way, boolean wall) {}
    final List<Read> reads = new ArrayList<>();
    /** What grows or lies there and may go; masonry may not. */
    private boolean wildAt(int i) { String t = blocks.get(i); return t == null ? tag[i] != BUILT : t.matches(".*(tulip|daisy|dandelion|poppy|orchid|allium|bluet|cornflower|lily|grass|fern|bush|vine|moss_carpet|snow|leaves|sapling|petals|roots|lichen|kelp|coral|pickle|candle|flower|azalea).*") && !t.contains("grass_block"); }
    private boolean emptyAt(int i) { String t = blocks.get(i); return t == null ? v[i] == 0 || v[i] == WATER.id : t.contains("air") || t.contains("water[") || t.contains("_sign["); }
    /** Cost of reading a sign from its front, 99 when masonry stands in the way. */
    private double hidden(int c, int y, int way) { double o = 0; for (int[] e : Sight.SPACE) { int x = c % nx + Sight.WAY[way][0] * e[0], z = c / nx + Sight.WAY[way][1] * e[0]; if (x < 1 || z < 1 || x >= nx - 1 || z >= nz - 1) return 99; int i = (z * nx + x) * ny + y + e[1]; if (emptyAt(i)) o += v[i] == WATER.id ? .3 : 0; else if (wildAt(i)) o += .15; else return 99; if (e[0] == 3 && !emptyAt(i - 1)) o += .9; } return o; }
    /**
     * The very last hand on the drawing: every inscription can be read from four blocks away, by somebody who can get there. One that looks at a wall is turned, or set a few steps aside when no side of it is open;
     * plants, snow and earth before it go. What the world generator adds later is cleared by the temple itself (Trial).
     */
    private void legible() {
        if (reads.isEmpty()) return; byte[] k = TrialRoute.look(this); int gap = 0; for (Goal g : goals) gap = Math.max(gap, g.gap); BitSet walk = from == null ? null : TrialRoute.from(this, k, from[0], (int) from[1], from[2], gap, 3); Set<Integer> used = new HashSet<>(); for (Anchor a : anchors) used.add(cell(a.x(), a.z())); for (Read r : reads) used.add(r.c);
        for (Read r0 : reads) { Read r = lift(r0);
            int bc = r.c, bw = r.way; double best = 99; boolean wet = v[r.c * ny + r.y] == WATER.id || blocks.getOrDefault(r.c * ny + r.y, "").contains("waterlogged=true"); int R = r.wall ? 0 : 6;
            for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) { int x = r.c % nx + dx, z = r.c / nx + dz; if (x < 5 || z < 5 || x >= nx - 5 || z >= nz - 5) continue; int c = z * nx + x, i = c * ny + r.y; double far = Math.hypot(dx, dz); if (far * .8 >= best) continue;
                if (c != r.c) { String under = blocks.get(i - 1); if (used.contains(c) || blocks.containsKey(i) || v[i] != (wet ? WATER.id : 0) || !emptyAt(i + 1) || Mat.kind(v[i - 1] & 255) != 1 || under != null && under.matches(".*(slab|stairs|wall|bulb|lever|target|door|chest|bell|copper|fence|lantern|carpet|glass|barrel|magma|sand|gravel).*") || walk != null && !walk.get(i)) continue; }
                for (int w = 0; w < 4; w++) { if (r.wall && w != r.way) continue; double q = far * .8 + (w == r.way ? 0 : .5) + hidden(c, r.y, w); if (q >= best) continue; if (walk != null) { boolean on = false; for (int d = 1; d <= 4 && !on; d++) { int e = ((z + Sight.WAY[w][1] * d) * nx + x + Sight.WAY[w][0] * d) * ny + r.y; for (int s = -2; s <= 1 && !on; s++) on = walk.get(e + s); } if (!on) q += 5; } if (q < best) { best = q; bc = c; bw = w; } } }
            int i = bc * ny + r.y; if (best >= 99) { unreached.add("read " + r.key); needs.add(new Need(false, X[r.c], Z[r.c], 1e6, Double.NaN, 1e6, 0, "read " + r.key)); }
            if (bc != r.c) { int o = r.c * ny + r.y; blocks.remove(o); drawnAs.remove(o); v[o] = wet ? WATER.id : 0; tag[o] = BUILT; }
            if (!r.wall) block(bc, r.y, "minecraft:dark_oak_sign[rotation=" + Sight.turn(bw) + ",waterlogged=" + wet + "]", LEAVES);
            if (best < 99) for (int[] e : Sight.SPACE) { int j = ((bc / nx + Sight.WAY[bw][1] * e[0]) * nx + bc % nx + Sight.WAY[bw][0] * e[0]) * ny + r.y + e[1]; for (int s = 0; s < 3 && (s == 0 || blocks.containsKey(j + s) && !emptyAt(j + s) && wildAt(j + s)); s++) { if (emptyAt(j + s) || !wildAt(j + s)) break; int was = v[j + s]; blocks.remove(j + s); drawnAs.remove(j + s); if (e[1] == 0 && s == 0 && Mat.kind(was) == 1 && Mat.kind(v[j - 1] & 255) == 1 && wildAt(j - 1) && !blocks.containsKey(j - 1)) v[j - 1] = (byte) was; v[j + s] = 0; tag[j + s] = BUILT; } }
            if (best < 99) for (int e = 0; e <= 3; e++) for (int o = -1; o <= 1; o += 2) { int c = (bc / nx + Sight.WAY[bw][1] * e + Sight.WAY[bw][0] * o) * nx + bc % nx + Sight.WAY[bw][0] * e - Sight.WAY[bw][1] * o, i0 = c * ny + r.y; if (r.wall || used.contains(c) || !emptyAt(i0 + 2) && !(Mat.kind(v[i0 + 2] & 255) != 1)) continue; for (int s = 1; s >= 0; s--) { int j = i0 + s; if (emptyAt(j) || !wildAt(j) || blocks.containsKey(j)) continue; int was = v[j]; if (Mat.kind(was & 255) == 1 && s == 0 && Mat.kind(v[j - 1] & 255) == 1 && wildAt(j - 1) && !blocks.containsKey(j - 1)) v[j - 1] = (byte) was; v[j] = 0; tag[j] = BUILT; } }
            hook("sign:" + r.key, X[bc], r.y - sea, Z[bc], Sight.code(bw, r.wall));
        }
    }
    /** Ground right before a sign and beside it stands one higher than its foot: then the sign goes up on that ground too. */
    private Read lift(Read r) {
        if (r.wall) return r; int x = r.c % nx, z = r.c / nx, high = 0, all = 0; for (int e = 0; e <= 2; e++) for (int o = -1; o <= 1; o++) { if (e == 0 && o == 0) continue; int a = x + Sight.WAY[r.way][0] * e - Sight.WAY[r.way][1] * o, b = z + Sight.WAY[r.way][1] * e + Sight.WAY[r.way][0] * o; if (a < 1 || b < 1 || a >= nx - 1 || b >= nz - 1) return r; int i = (b * nx + a) * ny + r.y; all++; if (!emptyAt(i) && wildAt(i) && Mat.kind(v[i] & 255) == 1 && emptyAt(i + 1)) high++; }
        int i = r.c * ny + r.y; if (high * 2 < all || !emptyAt(i + 1) || v[i - 1] == 0) return r; blocks.remove(i); drawnAs.remove(i); v[i] = v[i - 1]; tag[i] = BUILT; block(r.c, r.y + 1, "minecraft:dark_oak_sign[rotation=" + Sight.turn(r.way) + ",waterlogged=false]", LEAVES); return new Read(r.key, r.c, r.y + 1, r.way, false);
    }
    /** The widest jump each leg of a line needs when neither water nor ladders help: one number per leg, 9 where no jump of up to 4 blocks does it. Call after finish(). */
    int[] leaps(double[][] p) {
        byte[] k = TrialRoute.look(this); for (int i = 0; i < k.length; i++) if (k[i] == 2 || k[i] == 3) k[i] = 4; int[] o = new int[p.length - 1]; Arrays.fill(o, 9);
        for (int g = 4; g >= 0; g--) for (int i = 0; i + 1 < p.length; i++) { if (g < 4 && o[i] > g + 1) continue; BitSet b = TrialRoute.from(this, k, p[i][0], (int) p[i][1], p[i][2], g, 3); if (TrialRoute.hits(this, b, p[i + 1][0], p[i + 1][1], p[i + 1][2], 1.5)) o[i] = g; }
        return o;
    }
    /** Built water and lava with more of itself above and open air beside or below it is a fall: placed as one, so it does not spread when touched. */
    private void settle() {
        for (int c = 0; c < n2; c++) for (int y = 1; y < ny - 1; y++) { int i = c * ny + y, m = v[i]; if (tag[i] != BUILT || m != WATER.id && m != LAVA.id || v[i + 1] != m || blocks.containsKey(i)) continue; boolean open = v[i - 1] == 0; for (int d = 0; d < 4 && !open; d++) { int n = side(c, d); open = n >= 0 && Mat.kind(v[n * ny + y]) == 0; } if (open) blocks.put(i, m == WATER.id ? "minecraft:water[level=8]" : "minecraft:lava[level=8]"); }
    }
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
        void box(double u0, double y0, double v0, double u1, double y1, double v1, Mat m, boolean over) { built(() -> TrialKit.this.box(X(u0, v0), y0 + y, Z(u0, v0), X(u1, v1), y1 + y, Z(u1, v1), m, false, over)); }
        void box(double u0, double y0, double v0, double u1, double y1, double v1, Mat m) { box(u0, y0, v0, u1, y1, v1, m, true); }
        void air(double u0, double y0, double v0, double u1, double y1, double v1) { box(u0, y0, v0, u1, y1, v1, AIR, true); }
        void put(double u, double Y, double v, Mat m) { built(() -> TrialKit.this.put(X(u, v), Y + y, Z(u, v), m, true)); }
        void put(double u, double Y, double v, Mat m, boolean over) { built(() -> TrialKit.this.put(X(u, v), Y + y, Z(u, v), m, over)); }
        void cyl(double u, double y0, double y1, double v, double r, Mat m, double r2, double hollow, boolean over) { built(() -> TrialKit.this.cyl(X(u, v), y0 + y, y1 + y, Z(u, v), r, m, r2, hollow, over)); }
        void cyl(double u, double y0, double y1, double v, double r, Mat m) { cyl(u, y0, y1, v, r, m, r, 0, true); }
        void cone(double u, double y0, double y1, double v, double r, double r2, Mat m) { cyl(u, y0, y1, v, r, m, r2, 0, true); }
        void ring(double u, double y0, double y1, double v, double r, Mat m, double thick) { cyl(u, y0, y1, v, r, m, r, thick, true); }
        void ball(double u, double Y, double v, double r, Mat m, double ry) { built(() -> TrialKit.this.ball(X(u, v), Y + y, Z(u, v), r, m, ry, true)); }
        void ball(double u, double Y, double v, double r, Mat m) { ball(u, Y, v, r, m, r); }
        void tube(double[][] p, double[] r, Mat m) { double[][] o = new double[p.length][]; for (int i = 0; i < p.length; i++) o[i] = new double[]{X(p[i][0], p[i][2]), p[i][1] + y, Z(p[i][0], p[i][2])}; built(() -> TrialKit.this.tube(o, r, m, true)); }
        void tube(double r, Mat m, double[]... p) { tube(p, new double[]{r}, m); }
        void sdf(F3 f, Mat m, double u0, double u1, double y0, double y1, double v0, double v1, boolean over) {
            double a = X(u0, v0), b = Z(u0, v0), e = X(u1, v1), d = Z(u1, v1); built(() -> TrialKit.this.sdf((X, Y, Z) -> f.at(U(X, Z), Y - y, V(X, Z)), m, Math.min(a, e), Math.max(a, e), y0 + y, y1 + y, Math.min(b, d), Math.max(b, d), over)); }
        void sdf(F3 f, Mat m, double u0, double u1, double y0, double y1, double v0, double v1) { sdf(f, m, u0, u1, y0, y1, v0, v1, true); }
        int at(double u, double v) { return TrialKit.this.at(X(u, v), Z(u, v)) - y; }
        void label(double u, double v, String t, double Y) { TrialKit.this.label(X(u, v), Z(u, v), t, (int) Y + y); }
        void label(double u, double v, String t) { TrialKit.this.label(X(u, v), Z(u, v), t); }
        void chest(double u, double Y, double v, String tier) { TrialKit.this.chest(X(u, v), (int) Y + y, Z(u, v), tier); }
        void hook(String n, double u, double Y, double v, double r) { TrialKit.this.hook(n, X(u, v), (int) Y + y, Z(u, v), r); }
        void guard(double u, double Y, double v, String n) { TrialKit.this.guard(X(u, v), (int) Y + y, Z(u, v), n); }
        /** Compass name of the way a local direction points. */
        String dir(double du, double dv) { double X = du * c - dv * sn, Z = du * sn + dv * c; return Math.abs(X) > Math.abs(Z) ? X > 0 ? "east" : "west" : Z > 0 ? "south" : "north"; }
        void block(double u, double Y, double v, String st, Mat m) { TrialKit.this.block(X(u, v), Y + y, Z(u, v), st, m); }

        void pillar(double u, double v, double y0, double h, double r, Mat m, Mat trim, double keep) { int H = Math.max(2, (int) (h * keep)); cyl(u, y0, y0 + 1, v, r + .9, m); cyl(u, y0 + 2, y0 + H - 1, v, r, m); if (keep >= 1) { cyl(u, y0 + h - 2, y0 + h - 2, v, r + .4, trim); cyl(u, y0 + h - 1, y0 + h - 1, v, r + .9, m); } }
        /** A short text on a waxed sign; the words belong to the language file under this key. */
        void sign(double u, double Y, double v, double du, double dv, String key) { int way = Sight.of(dir(du, dv)), rot = Sight.turn(way); if (Mat.kind(TrialKit.this.get(cell(X(u, v), Z(u, v)), (int) Y + y + sea - 1)) % 2 == 0) put(u, Y - 1, v, DEEPSLATE); boolean wet = TrialKit.this.get(cell(X(u, v), Z(u, v)), (int) Y + y + sea) == WATER.id; block(u, Y, v, "minecraft:dark_oak_sign[rotation=" + rot + ",waterlogged=" + wet + "]", LEAVES); reads.add(new Read(key, cell(X(u, v), Z(u, v)), (int) Y + y + sea, way, false)); }
        void reach(String name, double u, double Y, double v, double r, int gap) { TrialKit.this.reach(name, X(u, v), Y + y, Z(u, v), r, gap); }
        /** A ladder from y0 up to y1 against the wall that lies behind it; (du, dv) points away from the wall. */
        void ladder(double u, double y0, double y1, double v, double du, double dv) { for (double e = y0; e <= y1; e++) block(u, e, v, "minecraft:ladder[facing=" + dir(du, dv) + "]", VINE); }
        void protect(double u0, double y0, double v0, double u1, double y1, double v1) { TrialKit.this.protect(X(u0, v0), y0 + y, Z(u0, v0), X(u1, v1), y1 + y, Z(u1, v1)); }
        /** Two opposite corners of a box the trial changes, as hooks name.a and name.b. */
        void span(String n, double u0, double y0, double v0, double u1, double y1, double v1) { hook(n + ".a", u0, y0, v0, 0); hook(n + ".b", u1, y1, v1, 0); }
        /** A copper bulb the trial lights. */
        void bulb(String n, double u, double Y, double v) { block(u, Y, v, "minecraft:waxed_oxidized_copper_bulb[lit=false,powered=false]", VERDIGRIS); hook(n, u, Y, v, 0); }
    }
    /** A sign on the ground at a place in the open. */
    void sign(double x, double z, Frame f, String key) { f.sign(f.U(x, z), at(x, z) - f.y, f.V(x, z), 0, 1, key); }
}
