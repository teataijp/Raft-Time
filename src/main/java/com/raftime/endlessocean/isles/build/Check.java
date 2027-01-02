package com.raftime.endlessocean.isles.build;

import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/** Can a player walk (one-block steps, swimming allowed) and can a raft sail where the design says so? */
public final class Check {
    private Check() {}
    /** Names of the routes that are blocked; empty when the island is good. */
    public static List<String> problems(Volume v) { return problems(v, false); }
    /** strict: head room over the higher side of every step, and no climbing out of deep water up a whole block, no way over lava. For the audit; what the game asks when it draws an island stays as it was. */
    public static List<String> problems(Volume v, boolean strict) {
        List<String> bad = new ArrayList<>(); boolean[] sea = null; Map<Long, BitSet> walks = new HashMap<>();
        for (Volume.Need n : v.needs) {
            if (n.sail()) { if (sea == null) sea = sail(v, 7, 9); if (!near(v, sea, n.bx(), n.bz(), n.r())) bad.add("sail: " + n.name()); }
            else { BitSet w = walks.computeIfAbsent(Double.doubleToLongBits(n.ax()) * 31 + Double.doubleToLongBits(n.az()), k -> walk(v, n.ax(), n.az(), 5, null, strict)); if (!(n.by() == n.by() ? reachedAt(v, w, n.bx(), n.by(), n.bz(), n.r()) : reached(v, w, n.bx(), n.bz(), n.r()))) bad.add("walk: " + n.name()); }
        }
        for (Volume.Leg g : v.legs) for (int k = 0; k + 1 < g.at().length; k++) if (!passes(v, g.at()[k], g.at()[k + 1], g.wide(), strict)) { bad.add("pass: " + g.name() + ", leg " + (k + 1)); break; }
        bad.addAll(Sight.hidden(v)); return bad;
    }
    /** From p to q on foot, never farther than wide from the line between them nor more than four blocks above or below both. */
    private static boolean passes(Volume v, double[] p, double[] q, double wide, boolean dry) {
        int ny = v.ny, lo = (int) Math.floor(Math.min(p[1], q[1])) + v.sea - 4, hi = (int) Math.ceil(Math.max(p[1], q[1])) + v.sea + 4; double dx = q[0] - p[0], dz = q[2] - p[2], l2 = Math.max(1e-6, dx * dx + dz * dz); BitSet seen = new BitSet(); ArrayDeque<Integer> todo = new ArrayDeque<>();
        for (int c = 0; c < v.n2; c++) if (hypot(v.X[c] - p[0], v.Z[c] - p[2]) <= 2.5) for (int y = Math.max(1, (int) p[1] + v.sea - 2); y <= Math.min(ny - 2, (int) p[1] + v.sea + 2); y++) if (stands(v, c * ny + y, dry)) { seen.set(c * ny + y); todo.add(c * ny + y); }
        while (!todo.isEmpty()) {
            int i = todo.poll(), c = i / ny, y = i % ny; if (hypot(v.X[c] - q[0], v.Z[c] - q[2]) <= 2.5 && Math.abs(y - v.sea - q[1]) <= 2) return true;
            for (int d = 0; d < 4; d++) { int x = c % v.nx + (d == 0 ? 1 : d == 1 ? -1 : 0), z = c / v.nx + (d == 2 ? 1 : d == 3 ? -1 : 0); if (x < 0 || z < 0 || x >= v.nx || z >= v.nz) continue; int e = z * v.nx + x; double t = Math.max(0, Math.min(1, ((v.X[e] - p[0]) * dx + (v.Z[e] - p[2]) * dz) / l2)); if (hypot(v.X[e] - p[0] - t * dx, v.Z[e] - p[2] - t * dz) > wide) continue;
                for (int k = 1; k >= -3; k--) { int j = e * ny + y + k; if (y + k < Math.max(1, lo) || y + k > Math.min(ny - 2, hi) || seen.get(j) || !stands(v, j, dry) || !steps(v, i, e, y, k)) continue; seen.set(j); todo.add(j); } }
        }
        return false;
    }
    /** Whether everything is held up, block by block (see Support). For designers: tools/isles/check.sh runs it over many seeds. */
    public static List<Support.Finding> audit(Volume v) { return Ends.check(v, Escape.check(v, Access.check(v, Lights.check(v, Support.findings(v))))); }
    /** Columns of one shortest way for every walking route, a single file. Null when the design asks for none. */
    public static boolean[] ways(Volume v) {
        boolean[] out = null; Map<Long, int[][]> trees = new HashMap<>(); // per start: the cells in the order they are reached, and where each was reached from
        for (Volume.Need n : v.needs) {
            if (n.sail()) continue; int[][] t = trees.computeIfAbsent(Double.doubleToLongBits(n.ax()) * 31 + Double.doubleToLongBits(n.az()), k -> { int[][] g = new int[2][1 << 12]; walk(v, n.ax(), n.az(), 5, g, false); return g; });
            int goal = -1; for (int k = 0; k < t[0].length && t[0][k] != 0; k++) { int c = t[0][k] / v.ny, y = t[0][k] % v.ny; if (hypot(v.X[c] - n.bx(), v.Z[c] - n.bz()) <= n.r() && (n.by() == n.by() ? Math.abs(y - (int) n.by() - v.sea) <= 3 : y == v.floor(c) + 1)) { goal = k; break; } }
            if (goal < 0) continue; if (out == null) out = new boolean[v.n2]; for (int k = goal; k >= 0; k = t[1][k]) out[t[0][k] / v.ny] = true;
        }
        if (out != null) for (Anchor a : v.anchors) if (a.kind().equals(Anchor.SITE)) for (int c = 0; c < v.n2; c++) if (out[c] && hypot(v.X[c] - a.x(), v.Z[c] - a.z()) < a.r() + 3) out[c] = false; // the pack's house there keeps its walls
        return out;
    }
    /** The water every sailing route runs through, as wide as a raft and some more: one shortest way from each goal to the open sea. Null when the design asks for none. */
    public static boolean[] lanes(Volume v) {
        boolean[] ok = null, out = null; for (Volume.Need n : v.needs) {
            if (!n.sail()) continue; if (ok == null) { double[] f = v.minimum(clear(v, 9), 7); ok = new boolean[v.n2]; for (int c = 0; c < v.n2; c++) ok[c] = f[c] > 0; }
            int[] from = new int[v.n2], q = new int[v.n2]; int a = 0, b = 0, end = -1; double best = 1e9; int first = -1; for (int c = 0; c < v.n2; c++) if (ok[c]) { double d = hypot(v.X[c] - n.bx(), v.Z[c] - n.bz()); if (d < best) { best = d; first = c; } } if (first < 0 || best > n.r() + 4) continue; from[first] = -1; q[b++] = first; boolean[] seen = new boolean[v.n2]; seen[first] = true;
            while (a < b && end < 0) { int c = q[a++], x = c % v.nx, z = c / v.nx; if (x < 6 || z < 6 || x >= v.nx - 6 || z >= v.nz - 6) { end = c; break; } for (int k = 0; k < 4; k++) { int e = c + (k == 0 ? 1 : k == 1 ? -1 : k == 2 ? v.nx : -v.nx); if (ok[e] && !seen[e]) { seen[e] = true; from[e] = c; q[b++] = e; } } }
            if (end < 0) continue; if (out == null) out = new boolean[v.n2]; for (int c = end; c >= 0; c = from[c]) out[c] = true;
        }
        return out == null ? null : Grid.dilate(out, v.nx, v.nz, 13);
    }
    /** 1 where a hull and a mast of that height find nothing in their way. */
    private static double[] clear(Volume v, int mast) { double[] ok = new double[v.n2]; for (int c = 0; c < v.n2; c++) { boolean g = floats(v, v.get(c, v.sea - 1)) && floats(v, v.get(c, v.sea - 2)); for (int y = v.sea; g && y < Math.min(v.ny, v.sea + mast); y++) { int k = Mat.KIND[v.get(c, y)]; if (k == 1 || k == 3) { int t = v.tag[c * v.ny + y]; g = t == Volume.WILD; } } ok[c] = g ? 1 : 0; } return ok; }
    /** Columns a raft of the given width and mast height can reach from the open sea. */
    public static boolean[] sail(Volume v, int width, int mast) {
        double[] ok = clear(v, mast);
        ok = v.minimum(ok, width | 1); boolean[] m = new boolean[v.n2]; for (int c = 0; c < v.n2; c++) m[c] = ok[c] > 0; int[] l = Grid.label(m, v.nx, v.nz, false, null); boolean[] open = new boolean[v.n2 + 1];
        for (int c = 0; c < v.n2; c++) { int x = c % v.nx, z = c / v.nx; if (x < 2 || z < 2 || x >= v.nx - 2 || z >= v.nz - 2) open[l[c]] = true; } open[0] = false; for (int c = 0; c < v.n2; c++) m[c] = open[l[c]]; return Grid.dilate(m, v.nx, v.nz, width | 1);
    }
    /** Kelp and seagrass stand in water; a hull passes over them. */
    private static boolean floats(Volume v, int m) { return m == v.fluid.id || m == Mat.KELP.id; }
    public static boolean near(Volume v, boolean[] m, double x, double z, double r) { for (int c = 0; c < v.n2; c++) if (m[c] && hypot(v.X[c] - x, v.Z[c] - z) <= r) return true; return false; }
    private static boolean hard(int k) { return k == 1 || k == 3; }
    static boolean stands(Volume v, int i) { // i = feet block
        int y = i % v.ny; if (y < 1 || y >= v.ny - 1) return false; int a = Mat.KIND[v.v[i]], b = Mat.KIND[v.v[i + 1]], u = Mat.KIND[v.v[i - 1]]; boolean wild = v.tag[i] == Volume.WILD, wildUp = v.tag[i + 1] == Volume.WILD;
        return (!hard(a) && a != 2 || wild) && (!hard(b) || wildUp) && (hard(u) || u == 2);
    }
    /** dry: nobody walks on lava or swims in it. Only the audit asks so: what the game draws (redraws, steps out of hollows) hangs on the other answer, and islands somebody has seen must come out the same again. */
    static boolean stands(Volume v, int i, boolean dry) { return stands(v, i) && !(dry && molten(v, i)); }
    static boolean molten(Volume v, int i) { return v.v[i - 1] == Mat.LAVA.id || v.v[i] == Mat.LAVA.id; }
    /** What is reached on foot or swimming from any landing, and from the places a design says a ship goes to: hook("ship", x, y, z, r). Each landing is taken with the part of the island it opens. */
    static BitSet afoot(Volume v) { BitSet w = new BitSet(); for (Anchor a : v.anchors) if (moors(a)) w.or(strict(v, a.x(), a.z(), 6)); return w; }
    static boolean moors(Anchor a) { return a.kind().equals(Anchor.LANDING) || a.kind().equals(Anchor.HOOK) && a.arg().equals("ship"); }
    /** Every place a player can get to from a point: indices of the block the feet are in. */
    public static BitSet walk(Volume v, double x, double z, double r) { return walk(v, x, z, r, null, false); }
    private static BitSet walk(Volume v, double x, double z, double r, int[][] tree, boolean strict) { return walk(v, x, z, r, tree, strict, strict); }
    private static BitSet walk(Volume v, double x, double z, double r, int[][] tree, boolean strict, boolean dry) {
        BitSet seen = new BitSet(v.v.length); int[] q = new int[1 << 16], from = tree == null ? null : new int[1 << 16]; int a = 0, b = 0, y0 = Math.max(v.at(x, z), 0) + v.sea;
        for (int c = 0; c < v.n2; c++) if (hypot(v.X[c] - x, v.Z[c] - z) <= r) for (int y = Math.max(1, y0 - 3); y <= Math.min(v.ny - 2, y0 + 3); y++) if (stands(v, c * v.ny + y, dry)) { seen.set(c * v.ny + y); if (b == q.length) q = Arrays.copyOf(q, b * 2); if (from != null) { if (b >= from.length) from = Arrays.copyOf(from, b * 2); from[b] = -1; } q[b++] = c * v.ny + y; }
        int[] D = {1, -1, v.nx, -v.nx};
        while (a < b) {
            int i = q[a++], c = i / v.ny, y = i % v.ny, cx = c % v.nx, cz = c / v.nx;
            for (int d = 0; d < 4; d++) { if (d == 0 && cx == v.nx - 1 || d == 1 && cx == 0 || d == 2 && cz == v.nz - 1 || d == 3 && cz == 0) continue; int e = c + D[d];
                for (int dy = 1; dy >= -3; dy--) { int j = e * v.ny + y + dy; if (y + dy < 1 || y + dy >= v.ny - 1 || seen.get(j) || !stands(v, j, dry) || strict && !steps(v, i, e, y, dy)) continue; if (b == q.length) q = Arrays.copyOf(q, b * 2); seen.set(j); if (from != null) { if (b >= from.length) from = Arrays.copyOf(from, b * 2); from[b] = a - 1; } q[b++] = j; } }
        }
        if (tree != null) { tree[0] = Arrays.copyOf(q, b + 1); tree[0][b] = 0; tree[1] = from; } return seen;
    }
    /** Whether a body gets from feet block i to the column e, dy higher. */
    static boolean steps(Volume v, int i, int e, int y, int dy) {
        if (dy == 1) { if (y + 2 < v.ny && hard(v, i + 2)) return false; if (v.v[i - 1] == v.fluid.id) { String s = v.blocks.get(e * v.ny + y); return s != null && (s.contains("_stairs") || s.contains("_slab") && !s.contains("type=double") && !s.contains("type=top")); } }
        for (int k = y + dy + 2; k < y + 2; k++) if (k > 0 && k < v.ny && hard(v, e * v.ny + k)) return false; return true;
    }
    /** Of the places reached (strictly) from a point, those one can get back from. */
    static BitSet back(Volume v, BitSet reached, double x, double z, double r) {
        BitSet out = new BitSet(v.v.length); int[] q = new int[1 << 16]; int a = 0, b = 0, y0 = Math.max(v.at(x, z), 0) + v.sea; int[] D = {1, -1, v.nx, -v.nx};
        for (int c = 0; c < v.n2; c++) if (hypot(v.X[c] - x, v.Z[c] - z) <= r) for (int y = Math.max(1, y0 - 3); y <= Math.min(v.ny - 2, y0 + 3); y++) if (reached.get(c * v.ny + y)) { out.set(c * v.ny + y); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = c * v.ny + y; }
        while (a < b) { int i = q[a++], c = i / v.ny, y = i % v.ny, cx = c % v.nx, cz = c / v.nx; for (int d = 0; d < 4; d++) { if (d == 0 && cx == v.nx - 1 || d == 1 && cx == 0 || d == 2 && cz == v.nz - 1 || d == 3 && cz == 0) continue; int e = c + D[d];
            for (int dy = 1; dy >= -3; dy--) { int from = y - dy, j = e * v.ny + from; if (from < 1 || from >= v.ny - 1 || out.get(j) || !reached.get(j) || !steps(v, j, c, from, dy)) continue; out.set(j); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = j; } } }
        return out;
    }
    static BitSet strict(Volume v, double x, double z, double r) { return walk(v, x, z, r, null, true); }
    /** The same over lava too, as the game asked it from the beginning. */
    static BitSet loose(Volume v, double x, double z, double r) { return walk(v, x, z, r, null, true, false); }
    private static boolean hard(Volume v, int i) { return hard(Mat.KIND[v.v[i]]) && v.tag[i] != Volume.WILD; }
    /** Standing on top of the ground of any column within r of a point. */
    public static boolean reached(Volume v, BitSet w, double x, double z, double r) { for (int c = 0; c < v.n2; c++) if (hypot(v.X[c] - x, v.Z[c] - z) <= r && w.get(c * v.ny + v.floor(c) + 1)) return true; return false; }
    public static boolean reachedAt(Volume v, BitSet w, double x, double y, double z, double r) { int t = (int) y + v.sea; for (int c = 0; c < v.n2; c++) if (hypot(v.X[c] - x, v.Z[c] - z) <= r) for (int k = Math.max(1, t - 3); k <= Math.min(v.ny - 2, t + 3); k++) if (w.get(c * v.ny + k)) return true; return false; }
}
