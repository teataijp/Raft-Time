package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/**
 * A complete village on a finished piece of ground. Use, in this order:
 *   Settlement v = new Settlement(I, Setting.MANGROVE, seed).deck(3);   // deck: lanes on piles at that level, for water and mud; leave it out on dry land
 *   v.quay(x, z, dx, dz, 14);                                          // where boats land; the first lane starts there
 *   v.lane(new double[][]{{x, z}, ...}, 3);                            // as many as wanted; v.route(...) finds one along the slope
 *   v.settle(8, 4, 2, 1, 1) or v.place("trap_maker", x, z, front);     // homes, works, stalls, stores, halls beside the lanes, or one by hand
 *   v.finish();                                                        // joins fences, hangs lamps, declares residents, routes and protection; v.faults says what is wrong
 * Plant trees afterwards, only where free(c).
 */
public final class Settlement {
    public static final String RESIDENT = "resident", BELL = "bell";
    public final Volume I; public final Masonry w; public final Setting k; public final List<House> houses = new ArrayList<>(); /** Everything that is not right, for tests and previews. */ public final List<String> faults = new ArrayList<>();
    final Rng r; private final long seed; private final int[] lane; private final boolean[] used, plot, quay, open, board, eave; private final List<int[]> spine = new ArrayList<>(); private int deck = -99, bell = -1, bellY; private double[] land; private House.Wear wear = House.Wear.LIVED; private Mat turf; private boolean yards = true;

    public Settlement(Volume I, Setting k, long seed) { this.I = I; this.k = k; this.seed = seed; turf = k == Setting.GLACIAL ? Mat.SNOW : k == Setting.DESERT ? Mat.SAND : Mat.GRASS; w = new Masonry(I); r = new Rng(seed * 131 + 17); lane = new int[I.n2]; Arrays.fill(lane, -999); used = new boolean[I.n2]; plot = new boolean[I.n2]; quay = new boolean[I.n2]; open = new boolean[I.n2]; board = new boolean[I.n2]; eave = new boolean[I.n2]; }
    public Settlement deck(int y) { deck = y; return this; }
    /** What became of the houses set from now on. */
    public Settlement wear(House.Wear v) { wear = v; return this; }
    private String[] trades, stalls;
    /** A village of chosen people: "job|title" for each. The second list stands at the last work places, which are the stalls; of the first as many come as there is room for, the most important first. */
    public Settlement people(String[] trades, String[] stalls) { this.trades = trades; this.stalls = stalls; return this; }
    private Map<String, String> persons = Map.of();
    /** Which of the sixty somebody is, by title. All others are drawn by the seed of the world. */
    public Settlement persons(Map<String, String> byTitle) { persons = byTitle; return this; }
    private void trades() { if (trades == null) return; int n = residents(), k = 0; for (House h : houses) for (int i = 0; i < h.jobs.size(); i++, k++) { int e = n - k - 1; String t = e < stalls.length ? stalls[e] : k < trades.length ? trades[k] : null; if (t != null) h.trade(i, t); } }
    /** People with a work place. */
    public int residents() { int n = 0; for (House h : houses) n += h.jobs.size(); return n; }
    /** Ground cover for banked earth. */
    public Settlement turf(Mat m) { turf = m; return this; }
    String turf() { return turf.block; }
    public boolean lane(int c) { return lane[c] > -999; }
    public boolean taken(int c) { return used[c]; }
    /** Neither lane nor house nor their margins. */
    public boolean free(int c) { return !used[c] && !open[c] && lane[c] == -999; }
    public boolean free(double x, double z) { return free(I.cell(x, z)); }
    /** Keeps houses off a piece of ground. */
    public void reserve(double x, double z, double rad) { int i0 = (int) Math.floor(x - rad + I.nx / 2.) - 1, j0 = (int) Math.floor(z - rad + I.nz / 2.) - 1, n = (int) Math.ceil(2 * rad) + 3; for (int j = Math.max(0, j0); j < Math.min(I.nz, j0 + n); j++) for (int i = Math.max(0, i0); i < Math.min(I.nx, i0 + n); i++) { int c = j * I.nx + i; if (hypot(I.X[c] - x, I.Z[c] - z) <= rad) used[c] = true; } }
    void take(int c) { used[c] = true; reach(c); }
    private int x0 = 9999, x1 = -1, z0 = 9999, z1 = -1; private void reach(int c) { int x = c % I.nx, z = c / I.nx; x0 = Math.min(x0, x); x1 = Math.max(x1, x); z0 = Math.min(z0, z); z1 = Math.max(z1, z); }
    boolean eave(int c) { return eave[c]; }
    /** Leaves the ground between the houses to the design. */
    public Settlement bare() { yards = false; return this; }
    void bell(int c, int y) { if (bell < 0 && wear == House.Wear.LIVED) { bell = c; bellY = y; } }
    /** Puts the bell where the design wants it, beside a lane in the middle of the place; without this it hangs in the hall or stands by the main lane. */
    public void bell(double x, double z) { int c = I.cell(x, z), g = w.ground(c); w.set(c, g, k.g("base")); w.set(c, g + 1, "bell[attachment=floor,facing=south]"); used[c] = true; bell(c, g + 1); }
    void smoke(int c, int y) { I.hook("smoke", I.X[c], y, I.Z[c], 1); }

    // ---------------------------------------------------------------- lanes
    /** A way that goes round steep ground and buildings, as points for lane(). */
    public double[][] route(double ax, double az, double bx, double bz) {
        float[] h = new float[I.n2], e = new float[I.n2]; for (int c = 0; c < I.n2; c++) { int g = w.ground(c); h[c] = deck > -99 ? Math.max(g, deck) : g; e[c] = used[c] && lane[c] == -999 ? 400 : g < 1 && deck == -99 ? 60 : lane[c] > -999 ? -.6f : 0; }
        int[] p = Terrain.walk(I.nx, I.nz, h, e, 2.2f, I.cell(ax, az), I.cell(bx, bz)); List<double[]> l = new ArrayList<>(); for (int i = 0; i < p.length; i += 5) l.add(new double[]{I.X[p[i]], I.Z[p[i]]}); l.add(new double[]{bx, bz}); return l.toArray(double[][]::new);
    }
    /** Builds a lane of the given width along points: cut into slopes, steps where it climbs, a boardwalk on piles over water and hollows. */
    public void lane(double[][] pts, double width) {
        double len = 0; for (int i = 1; i < pts.length; i++) len += hypot(pts[i][0] - pts[i - 1][0], pts[i][1] - pts[i - 1][1]); int n = Math.max(2, (int) (len * 2)); double[][] p = pts.length > 2 ? spread(spline(pts, 6), n) : spread(pts, n); n = p.length; double[] q = new double[n]; boolean[] pin = new boolean[n];
        for (int i = 0; i < n; i++) { int c = I.cell(p[i][0], p[i][1]), g = w.ground(c); q[i] = Math.max(deck > -99 ? deck : 2, g); } q = gauss1(q, 7, true); for (int i = 0; i < n; i++) { int c = I.cell(p[i][0], p[i][1]); if (lane[c] > -999) { q[i] = lane[c]; pin[i] = true; } }
        for (int i = 1; i < n; i++) if (!pin[i]) q[i] = clip(q[i], q[i - 1] - .22, q[i - 1] + .22); for (int i = n - 2; i >= 0; i--) if (!pin[i]) q[i] = clip(q[i], q[i + 1] - .22, q[i + 1] + .22); // one step in two blocks at most
        int[] lv = new int[I.n2]; Arrays.fill(lv, -999); double[] far = full(I.n2, 1e9); int R = (int) (width / 2) + 1; for (int i = 0; i < n; i++) { int x0 = (int) Math.floor(p[i][0] + I.nx / 2.), z0 = (int) Math.floor(p[i][1] + I.nz / 2.); for (int z = z0 - R; z <= z0 + R; z++) for (int x = x0 - R; x <= x0 + R; x++) if (x > 0 && z > 0 && x < I.nx - 1 && z < I.nz - 1) { int c = z * I.nx + x; double d = hypot(I.X[c] - p[i][0], I.Z[c] - p[i][1]); if (d < width / 2 && d < far[c]) { far[c] = d; lv[c] = (int) Math.rint(q[i]); } } }
        boolean[] mine = new boolean[I.n2]; for (int c = 0; c < I.n2; c++) if (lv[c] > -999 && lane[c] == -999 && !used[c]) { lane[c] = lv[c]; mine[c] = true; }
        for (boolean more = true; more; ) { more = false; for (int c = 0; c < I.n2; c++) if (mine[c]) for (int d = 0; d < 4; d++) { int e = w.by(c, d); if (e >= 0 && lane[e] > -999 && lane[c] > lane[e] + 1) { lane[c] = lane[e] + 1; more = true; } } }
        for (int c = 0; c < I.n2; c++) if (mine[c]) pave(c); int last = -1; for (double[] a : p) { int c = I.cell(a[0], a[1]); if (c != last && lane[c] > -999) spine.add(new int[]{c}); last = c; } if (land == null) land = pts[0];
    }
    private static double[][] spread(double[][] p, int n) { double[] d = new double[p.length]; for (int i = 1; i < p.length; i++) d[i] = d[i - 1] + hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]) + 1e-9; double[] x = new double[p.length], z = new double[p.length]; for (int i = 0; i < p.length; i++) { x[i] = p[i][0]; z[i] = p[i][1]; } double[][] o = new double[n][]; for (int i = 0; i < n; i++) { double t = d[p.length - 1] * i / (n - 1); o[i] = new double[]{interp(t, d, x), interp(t, d, z)}; } return o; }
    private boolean over(int c, int y) { int g = w.ground(c); if (deck > -99) return g < y; return g < y - 2 || g < 1 && g < y; }
    /** Surface of one lane cell, with what carries it and room to walk. */
    private void pave(int c) {
        int y = lane[c], g = w.ground(c); for (int i = y; i < y + 4; i++) if (w.hard(c, i) && !w.mine.get(w.i(c, i)) || w.wild(c, i)) w.set(c, i, "air"); board[c] = over(c, y); if (board[c]) { w.set(c, y - 1, plank()); return; }
        for (int i = g - 1; i < y - 1; i++) w.set(c, i, k.g("base2")); double n = fbm(I.X[c] / 5, I.Z[c] / 5, seed + 3, 2); w.set(c, y - 1, n > .12 ? k.g("path2") : k.g("path"));
    }
    private String plank() { return switch (k) { case VOLCANIC, DESERT -> k.g("base2"); case CRYSTAL -> "polished_diorite"; default -> k.g("floor"); }; }
    /** Steps, stringers, piles and railings, once every lane is known. */
    private void trimLanes() {
        for (int c = 0; c < I.n2; c++) if (lane[c] > -999) { int down = -1, n = 0; for (int d = 0; d < 4; d++) { int e = w.by(c, d); if (e >= 0 && lane[e] == lane[c] - 1) { down = d; n++; } } if (n == 1 || n == 2) { w.set(c, lane[c] - 1, k.g("lstep") + "_stairs[facing=" + Masonry.DIR[down + 2 & 3] + "]"); if (!w.hard(c, lane[c] - 2)) w.set(c, lane[c] - 2, plank()); } }
        int lamps = 0; for (int c = 0; c < I.n2; c++) if (lane[c] > -999 && board[c]) {
            int y = lane[c]; for (int d = 0; d < 4; d++) { int e = w.by(c, d); if (e < 0 || lane[e] > -999 || used[e] && w.hard(e, y - 1) || w.hard(e, y - 1) && w.hard(e, y)) continue; boolean drop = w.under(e, y) < y - 1 && !quay[c]; int x = e % I.nx, z = e / I.nx; boolean pile = Math.floorMod((d & 1) == 0 ? x : z, 4) == 0; if (plot[e] && (!drop || !w.at(e, y).equals("air") || w.hard(e, y - 1))) continue; /* beside a house only where its floor leaves a gap */
                if (pile) { for (int i = w.under(e, y) - 2; i <= y; i++) if (!w.hard(e, i) || !w.own(e, i) || i < w.under(e, y)) w.set(e, i, k.g("pile").endsWith("_log") ? k.g("pile") + "[axis=y]" : k.g("pile")); if (wear == House.Wear.LIVED && w.at(e, y + 1).equals("air") && w.at(e, y + 2).equals("air") && Math.floorMod((d & 1) == 0 ? x : z, 8) == 0 && Math.floorMod(lamps++, 3) == 0) { w.set(e, y + 1, k.g("rail")); w.set(e, y + 2, "lantern[hanging=false]"); } }
                else if (!w.hard(e, y - 1) && !quay[c]) { w.set(e, y - 1, k.g("beam").endsWith("_log") ? k.g("beam") + "[axis=" + ((d & 1) == 0 ? "x" : "z") + "]" : k.g("beam")); if (drop) w.set(e, y, k.g("rail")); } } }
        // lamps along the dry lanes, on posts beside them
        if (wear == House.Wear.LIVED) { int since = 5; for (int[] s : spine) { int c = s[0]; if (++since < 11 || lane[c] == -999 || board[c]) continue; for (int d = 0; d < 4 && since > 0; d++) { int e = c, n = 0; while (e >= 0 && lane[e] > -999 && n++ < 4) e = w.by(e, d); if (e < 0 || lane[e] > -999 || used[e] || !w.own(e, w.ground(e) - 1)) continue; int g = w.ground(e); if (Math.abs(g - lane[c]) > 1 || g < 1) continue; w.set(e, g, k.g("base")); w.set(e, g + 1, k.g("rail")); w.set(e, g + 2, k.g("rail")); w.set(e, g + 3, "lantern[hanging=false]"); used[e] = true; since = 0; } } }
    }

    /** In front of a building, where people come and go. */
    private boolean approach(int c) { for (int d = 0; d < 4; d++) { int e = w.by(c, d); if (e >= 0 && plot[e]) return true; } return false; }

    // ---------------------------------------------------------------- the quay
    /** A pier from the shore point (x, z) out along (dx, dz): a high deck, steps down to a low landing at its head, and a ladder into the water. dx, dz one of the four main directions. */
    public void quay(double x, double z, int dx, int dz, int len) {
        int L = Math.max(2, deck); double[][] p = {{x, z}, {x + dx * len, z + dz * len}}; boolean[] had = new boolean[I.n2]; for (int c = 0; c < I.n2; c++) had[c] = lane[c] > -999; for (int i = -2; i <= 2; i++) for (int j = 0; j <= len; j++) force(x + dx * j - dz * i, z + dz * j + dx * i, L); int j = len + 1; for (int y = L - 1; y >= 1; y--, j++) for (int i = -2; i <= 2; i++) force(x + dx * j - dz * i, z + dz * j + dx * i, y); int end = j + 3; for (; j < end; j++) for (int i = -2; i <= 2; i++) force(x + dx * j - dz * i, z + dz * j + dx * i, 1);
        for (int c = 0; c < I.n2; c++) if (lane[c] > -999 && !had[c]) { quay[c] = true; pave(c); if (!stilts()) for (int y = Math.min(-1, lane[c] - 2); y >= w.ground(c) - 1 && y > -I.sea; y--) w.set(c, y, hash(c, y, 5) < .3 ? k.g("base2") : k.g("base")); if (!stilts()) for (int y = 0; y < lane[c] - 1; y++) w.set(c, y, k.g("base")); }
        for (int q = 0; q <= len; q++) spine.add(new int[]{I.cell(x + dx * q, z + dz * q)}); int d = dx > 0 ? 1 : dx < 0 ? 3 : dz > 0 ? 2 : 0, tip = I.cell(x + dx * (j - 1), z + dz * (j - 1)), out = w.by(tip, d);
        for (int y = 0; y >= -4 && out >= 0; y--) { if (!w.hard(tip, y)) w.set(tip, y, k.g("pile").endsWith("_log") ? k.g("pile") + "[axis=y]" : k.g("pile")); w.set(out, y, "ladder[facing=" + Masonry.DIR[d] + (y < 0 ? ",waterlogged=true" : "") + "]"); }
        land = new double[]{x + dx * (j - 2), z + dz * (j - 2)}; I.anchors.add(new Anchor(Anchor.MOORING, x + dx * (j + 4), 0, z + dz * (j + 4), "", 5)); keepOpen(x + dx * len / 2., z + dz * len / 2., len / 2. + 6);
    }
    private boolean stilts() { return deck > -99 || k == Setting.TROPICAL || k == Setting.MANGROVE; }
    private void force(double x, double z, int y) { if (!I.inside(x, z)) return; int c = I.cell(x, z); if (lane[c] == -999) lane[c] = y; }
    /** Water kept free of houses round a pier; lanes may still cross it. */
    private void keepOpen(double x, double z, double r) { for (int c = 0; c < I.n2; c++) if (hypot(I.X[c] - x, I.Z[c] - z) < r && w.ground(c) < 1) open[c] = true; }

    // ---------------------------------------------------------------- houses
    private record Fit(Plan p, int ox, int oz, int front, boolean mirror, int y0, int gap, int level, double cost) {}
    /** Tries a plan with its entrance at a cell; null when the ground does not suit it. level = that of the lane, gap = cells between lane and front. */
    private Fit fit(Plan p, int entry, int front, boolean mirror, int level, int gap, boolean must) {
        int q = front + 3 & 3, b = front + 2 & 3, u = p.entry(); if (mirror) u = p.U - 1 - u; int ox = entry % I.nx - Masonry.DX[q] * u, oz = entry / I.nx - Masonry.DZ[q] * u, lo = 99, hi = -99, wet = 0, n = 0, m = p.over + 1; double sum = 0;
        for (int d = -m; d < p.D + m; d++) for (int v = -m; v < p.U + m; v++) {
            int x = ox + Masonry.DX[q] * v + Masonry.DX[b] * d, z = oz + Masonry.DZ[q] * v + Masonry.DZ[b] * d; if (x < 3 || z < 3 || x >= I.nx - 3 || z >= I.nz - 3) return null; int c = z * I.nx + x, pu = mirror ? p.U - 1 - v : v; boolean body = d >= 0 && v >= 0 && d < p.D && v < p.U && p.rows[d][pu] != ' ';
            if (body && (used[c] || open[c] || lane[c] > -999)) { return null; } if (!body && plot[c] || eave[c] && d >= -p.over && v >= -p.over && d < p.D + p.over && v < p.U + p.over) return null; if (!body && lane[c] > -999 && d >= 0) return null; if (!body) continue; int g = w.ground(c); lo = Math.min(lo, g); hi = Math.max(hi, g); sum += g; n++; if (g < 1) wet++; }
        int y0 = level + gap - 1; if (gap == 1) y0 = level; if (p.piles()) { if (y0 != level || y0 < 2 || hi > y0 + 3 || lo < y0 - 14) return null; } else { if (wet > 0 || y0 < 2 || hi > y0 + 4 || lo < y0 - 5) return null; } double mean = sum / n, cost = Math.abs(mean - y0) * 1.4 + (hi - lo) * .5; if (!must && !p.piles() && mean > y0 + 1.6) return null;
        if (p.shore()) { int a = 0; for (int d = p.D + 1; d < p.D + 7; d++) { int v = p.U / 2, x = ox + Masonry.DX[q] * v + Masonry.DX[b] * d, z = oz + Masonry.DZ[q] * v + Masonry.DZ[b] * d; if (x > 2 && z > 2 && x < I.nx - 2 && z < I.nz - 2 && w.ground(z * I.nx + x) < 1) a++; } cost += (6 - a) * 2.5; }
        return new Fit(p, ox, oz, front, mirror, y0, gap, level, cost);
    }
    private House raise(Fit f) {
        // the way from the lane to the door
        Plan p = f.p; int q = f.front + 3 & 3, u = p.entry(); if (f.mirror) u = p.U - 1 - u; for (int i = 1; i <= f.gap; i++) for (int s = -1; s <= 1; s++) { int x = f.ox + Masonry.DX[q] * (u + s) + Masonry.DX[f.front] * i, z = f.oz + Masonry.DZ[q] * (u + s) + Masonry.DZ[f.front] * i, c = z * I.nx + x; if (lane[c] > -999) continue; if (s != 0 && !(p.use == Plan.Use.HALL || p.use == Plan.Use.STORE || p.rows[0][p.entry()] == 'G')) continue; lane[c] = f.gap == 1 ? f.level : f.y0 - i + 1; pave(c); }
        House h = new House(this, p, f.ox, f.oz, f.front, f.mirror, f.y0, wear, seed * 911 + houses.size() * 7919L + 13); h.build(); houses.add(h); int m = p.over + 1; for (int d = -m; d < p.D + m; d++) for (int v = -m; v < p.U + m; v++) { int c = h.c(v, d); if (c >= 0) { used[c] = true; if (h.inPlan(v, d)) plot[c] = true; if (d >= -p.over && v >= -p.over && d < p.D + p.over && v < p.U + p.over) eave[c] = true; } } return h;
    }
    /** One building by name with its entrance at a place; front = the side that looks at the lane, 0 north, 1 east, 2 south, 3 west. Null when it does not fit. */
    public House place(String plan, double x, double z, int front) {
        Plan p = Plans.get(k, plan); int e = I.cell(x, z), best = -999, gap = 1; for (int i = 1, c = e; i < 6 && c >= 0; i++) { c = w.by(c, front); if (c >= 0 && lane[c] > -999) { best = lane[c]; gap = i; break; } } if (best == -999) { best = Math.max(deck > -99 ? deck : 2, w.ground(e)); gap = 1; }
        Fit f = fit(p, e, front, r.random() < .5, best, Math.max(1, gap - 1), true); if (f == null) { faults.add("no room for " + plan); return null; } return raise(f);
    }
    /** Puts up a whole village beside the lanes: how many homes, workshops, stalls, stores and halls. Homes are added until everybody has a bed. Returns what found room. */
    public int settle(int homes, int works, int stalls, int stores, int halls) {
        int was = houses.size(); int[] want = {halls, stores, works, stalls, homes}; Plan.Use[] use = {Plan.Use.HALL, Plan.Use.STORE, Plan.Use.WORK, Plan.Use.STALL, Plan.Use.HOME}; int jobs = 0, beds = 0; for (House h : houses) { jobs += h.jobs.size(); beds += h.beds.size(); }
        // workshops before stores, so that the shore is theirs; stalls round the hall
        for (int g : new int[]{0, 2, 1, 3, 4}) { List<Plan> pool = new ArrayList<>(Plans.of(k, use[g])); r.shuffle(pool); pool.sort(Comparator.comparing(p -> !p.shore())); int miss = 0; for (int i = 0; i < want[g] + (g == 4 ? 12 : 0) && miss < pool.size() * 2; i++) { if (g == 4 && i >= want[g] && beds >= jobs) break; House h = best(pool.get((i + miss) % pool.size())); if (h == null) { miss++; i--; continue; } jobs += h.jobs.size(); beds += h.beds.size(); } }
        return houses.size() - was;
    }
    private House best(Plan p) {
        Fit top = null; int hall = -1; for (House h : houses) if (h.p.use == Plan.Use.HALL) hall = h.c(h.U / 2, 0); int mid = hall >= 0 ? hall : spine.get(spine.size() / 2)[0];
        for (int i = 0; i < spine.size(); i += 2) for (int dir = 0; dir < 4; dir++) {
            int c = spine.get(i)[0], last = c, n = 0; if (quay[c] || lane[c] == -999) continue; while (c >= 0 && lane[c] > -999 && n++ < 7) { last = c; c = w.by(c, dir); } if (c < 0 || lane[c] > -999) continue; int level = lane[last];
            for (int gap = 1; gap <= 4; gap++) { int e = last; for (int j = 0; j <= gap && e >= 0; j++) e = w.by(e, dir); if (e < 0) break; boolean flip = r.random() < .5; Fit f = fit(p, e, dir + 2 & 3, flip, level, gap, false); if (f == null) continue;
                double cost = f.cost + r.random() * 3 + gap * .6, dm = hypot(I.X[e] - I.X[mid], I.Z[e] - I.Z[mid]); cost += switch (p.use) { case HALL -> dm * .12; case STALL -> dm * .16; case STORE, WORK -> p.shore() ? 0 : .02 * hypot(I.X[e] - land[0], I.Z[e] - land[1]); default -> -.01 * dm; };
                for (House h : houses) { double a = hypot(I.X[h.c(h.U / 2, h.D / 2)] - I.X[e], I.Z[h.c(h.U / 2, h.D / 2)] - I.Z[e]); if (h.p == p && a < 34) cost += 9; else if (a < 60 && h.front == (dir + 2 & 3) && h.p.use == p.use) cost += .4; } if (top == null || cost < top.cost) top = new Fit(f.p, f.ox, f.oz, f.front, f.mirror, f.y0, f.gap, f.level, cost); } }
        return top == null ? null : raise(top);
    }

    // ---------------------------------------------------------------- a sign of the place
    /** The thing a village is known by, 9 to 14 blocks high, on firm ground at (x, z); d = direction it reaches toward. */
    public void landmark(double x, double z, int d) {
        int c0 = I.cell(x, z), y = Math.max(1, w.ground(c0)); int X = c0 % I.nx, Z = c0 / I.nx; java.util.function.BiFunction<Integer, Integer, Integer> at = (a, b) -> (Z + b) * I.nx + X + a; String base = k.g("base"), post = k.g("post") + (k.g("post").endsWith("_log") ? "[axis=y]" : ""), ax = (d & 1) == 0 ? "z" : "x"; int fx = Masonry.DX[d], fz = Masonry.DZ[d];
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) { int c = at.apply(a, b); used[c] = true; plot[c] = true; for (int i = y; i < y + 16; i++) if (w.wild(c, i) || w.hard(c, i)) w.set(c, i, "air"); if (Math.abs(a) + Math.abs(b) < 4) for (int i = w.ground(c) - 1; i < y; i++) w.set(c, i, base); }
        switch (k) {
            case TEMPERATE, HIGHLAND -> { // a loading crane: braced mast, jib, chain and a crate on its way
                for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int i = 0; i < 2; i++) w.set(at.apply(a, b), y + i, i == 1 && (a != 0 || b != 0) ? k.g("step") + "_slab[type=bottom]" : base); for (int i = 1; i < 9; i++) w.set(at.apply(0, 0), y + i, post); for (int j = -2; j <= 6; j++) if (I.inside(x + fx * j, z + fz * j)) w.set(at.apply(fx * j, fz * j), y + 9, k.g("beam") + "[axis=" + ax + "]");
                w.set(at.apply(fx, fz), y + 8, k.g("wood") + "_stairs[facing=" + Masonry.DIR[d + 2 & 3] + ",half=top]"); w.set(at.apply(-fx, -fz), y + 8, k.g("wood") + "_stairs[facing=" + Masonry.DIR[d] + ",half=top]"); for (int b = 0; b < 2; b++) w.set(at.apply(-2 * fx, -2 * fz), y + 8 - b, b == 0 ? base : k.g("rail")); for (int i = 8; i > 4; i--) w.set(at.apply(6 * fx, 6 * fz), y + i, "chain[axis=y]"); w.set(at.apply(6 * fx, 6 * fz), y + 4, "barrel[facing=up]"); w.set(at.apply(3 * fx, 3 * fz), y + 8, "lantern[hanging=true]"); }
            case TROPICAL, MANGROVE -> { // a look-out on four legs with a ladder and a thatched cap
                for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) for (int i = 0; i < 11; i++) w.set(at.apply(a, b), y + i, i > 7 ? k.g("rail") : post); for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) { if (a == 0 && b == 1) continue; w.set(at.apply(a, b), y + 7, k.g("floor")); if (Math.abs(a) == 2 || Math.abs(b) == 2) w.set(at.apply(a, b), y + 8, k.g("rail")); }
                for (int i = 0; i < 7; i++) w.set(at.apply(0, 0), y + i, post); for (int i = 0; i < 8; i++) w.set(at.apply(0, 1), y + i, "ladder[facing=south]"); w.set(at.apply(0, 0), y + 7, k.g("floor")); for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) { int m = Math.max(Math.abs(a), Math.abs(b)); w.set(at.apply(a, b), y + 13 - m, m == 0 ? k.g("roofF") : k.g("roof") + "_stairs[facing=" + (Math.abs(a) >= Math.abs(b) ? a > 0 ? "west" : "east" : b > 0 ? "north" : "south") + "]"); if (m < 2) w.fill(at.apply(a, b), y + 11, k.g("roofF")); if (m == 0) w.fill(at.apply(a, b), y + 12, k.g("roofF")); } w.set(at.apply(0, 0), y + 10, "lantern[hanging=true]"); }
            case GLACIAL -> { // an ice lamp: the light sits inside the ice
                for (int i = 0; i < 9; i++) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { boolean rim = a != 0 && b != 0; if (i > 6 && (a != 0 || b != 0) || i == 6 && rim) continue; w.set(at.apply(a, b), y + i, i == 0 ? k.g("base2") : rim ? "blue_ice" : a == 0 && b == 0 ? i % 3 == 2 ? "sea_lantern" : "packed_ice" : i % 3 == 2 ? "light_blue_stained_glass" : "packed_ice"); } for (int e = 0; e < 4; e++) w.set(at.apply(2 * Masonry.DX[e], 2 * Masonry.DZ[e]), y, k.g("step") + "_stairs[facing=" + Masonry.DIR[e + 2 & 3] + "]"); }
            case VOLCANIC -> { // the great flue
                for (int i = 0; i < 14; i++) for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) { int m = Math.max(Math.abs(a), Math.abs(b)), n = Math.abs(a) + Math.abs(b), s = i < 3 ? 2 : i < 9 ? 1 : 1; if (m > s || s == 2 && n == 4 || i > 1 && a == 0 && b == 0) continue; if (i > 8 && a != 0 && b != 0) { w.set(at.apply(a, b), y + i, k.g("rail")); continue; } w.set(at.apply(a, b), y + i, i == 3 || i == 9 ? "polished_blackstone" : i < 3 ? base : hash(at.apply(a, b), i, 3) < .2 ? "blackstone" : "bricks"); } w.set(at.apply(0, 0), y + 1, "campfire[lit=" + (wear == House.Wear.LIVED) + ",signal_fire=false]"); if (wear == House.Wear.LIVED) { smoke(at.apply(0, 0), y + 14); smoke(at.apply(0, 0), y + 15); } }
            case DESERT -> { // a wind tower
                for (int i = 0; i < 12; i++) for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) { int m = Math.max(Math.abs(a), Math.abs(b)); boolean rim = Math.abs(a) == 2 && Math.abs(b) == 2; if (i == 11) { if (m == 2) w.set(at.apply(a, b), y + i, (a + b & 1) == 0 ? "smooth_sandstone_slab[type=bottom]" : "smooth_sandstone"); continue; } if (i == 10) { w.set(at.apply(a, b), y + i, "smooth_sandstone"); continue; } if (m < 2) continue; if (i >= 6 && i <= 8 && !rim && (a & 1) + (b & 1) == 1) continue; w.set(at.apply(a, b), y + i, i == 5 || i == 9 ? "cyan_terracotta" : rim ? "cut_sandstone" : "smooth_sandstone"); } w.set(at.apply(0, 0), y + 9, "lantern[hanging=true]"); for (int i = 0; i < 2; i++) w.set(at.apply(2 * fx, 2 * fz), y + i, i == 0 ? k.g("wood") + "_door[facing=" + Masonry.DIR[d + 2 & 3] + ",hinge=left,half=lower]" : k.g("wood") + "_door[facing=" + Masonry.DIR[d + 2 & 3] + ",hinge=left,half=upper]"); }
            case CRYSTAL -> { // the mother crystal in its copper cradle
                int[][] s = {{0, 0, 10}, {1, 0, 7}, {0, 1, 5}, {-1, 0, 4}, {0, -1, 6}, {1, 1, 3}, {-1, -1, 2}}; for (int[] t : s) for (int i = 0; i < t[2]; i++) w.set(at.apply(t[0], t[1]), y + i, i == 0 ? "calcite" : "amethyst_block"); for (int[] t : s) w.set(at.apply(t[0], t[1]), y + t[2], "amethyst_cluster[facing=up]"); for (int e = 0; e < 4; e++) { int a = 2 * Masonry.DX[e], b = 2 * Masonry.DZ[e]; for (int i = 0; i < 3; i++) w.set(at.apply(a, b), y + i, "waxed_cut_copper"); w.set(at.apply(a, b), y + 3, "waxed_cut_copper_slab[type=bottom]"); } }
        }
    }

    // ---------------------------------------------------------------- the last hand
    public void finish(String name) {
        trimLanes(); boolean worn = false; for (House h : houses) worn |= h.wear != House.Wear.LIVED; for (int n = 0; worn && n < 40; n++) { List<Integer> l = w.unheld(w.mine); if (l.isEmpty()) break; for (int j : l) w.set(j / I.ny, j % I.ny - I.sea, "air"); } // what lost its hold in a ruin comes down
        if (wear == House.Wear.LIVED && bell < 0) for (int i = spine.size() / 2; i < spine.size() && bell < 0; i++) for (int d = 0; d < 4 && bell < 0; d++) { int e = spine.get(i)[0], n = 0; while (e >= 0 && lane[e] > -999 && n++ < 5) e = w.by(e, d); if (e < 0 || lane[e] > -999 || used[e] || !w.own(e, w.ground(e) - 1) || Math.abs(w.ground(e) - lane[spine.get(i)[0]]) > 1) continue; int g = w.ground(e); w.set(e, g, k.g("base")); w.set(e, g + 1, "bell[attachment=floor,facing=" + Masonry.DIR[d + 2 & 3] + "]"); used[e] = true; bell = e; bellY = g + 1; }
        if (yards) new Yards(this, new Rng(seed * 77 + 5), worn).lay();
        trades(); porches(); steps(); ramps(); heads(); w.join(); BitSet walked = land == null ? new BitSet() : Check.walk(I, land[0], land[1], 3); people(); if (land != null) { I.landing(land[0], land[1], 5); I.mustSail(name + " landing", land[0], land[1], 14); }
        for (House h : houses) {
            for (House.Spot s : h.doors) { if (!near(walked, s.c(), s.y(), 1)) { if (h.wear != House.Wear.RUINED) faults.add("no way to the door of " + h.p); } else if (land != null && s == h.doors.get(0)) I.mustWalk(name + " " + h.p.name, land[0], land[1], I.X[s.c()], s.y(), I.Z[s.c()], 2); } if (h.wear == House.Wear.LIVED) { for (House.Spot s : h.beds) if (!near(walked, s.c(), s.y(), 2)) faults.add("no way to a bed in " + h.p); for (House.Spot s : h.jobs) if (!near(walked, s.c(), s.y(), 1)) faults.add("no way to work in " + h.p); }
        }
        // one box round it all: the pack's own trees and ores keep out of lanes and yards
        for (int c = 0; c < I.n2; c++) if (lane[c] > -999 || plot[c]) reach(c); if (x1 >= 0) I.protect(I.X[x0] - 1, -4, I.Z[z0 * I.nx] - 1, I.X[x1] + 1, 60, I.Z[z1 * I.nx] + 1);
        if (bell >= 0) { Feet f = new Feet(w, bell, bellY); for (House h : houses) if (h.wear == House.Wear.LIVED) for (House.Spot q : h.beds) if (f.to(q.c(), q.y()) < 0) faults.add("no way for a villager to a bed in " + h.p); }
        faults.addAll(w.loose());
        // how every house stands now, for the audit: what a road or a bridge laid later does to it is a fault
        for (House h : houses) { if (h.wear == House.Wear.RUINED) continue; List<Integer> l = new ArrayList<>(); for (int d = 0; d < h.D; d++) for (int u = 0; u < h.U; u++) { int c = h.c(u, d); if (c < 0 || !h.inPlan(u, d)) continue; for (int y = h.y0 - 1; y < h.y0 + 12 && y + I.sea < I.ny; y++) { int i = c * I.ny + y + I.sea; if (I.v[i] != 0 && I.tag[i] == Volume.BUILT || I.v[i] == 0 && y < h.y0 + 2) l.add(i); } } I.home(name + " " + h.p.name, l); }
    }
    private boolean near(BitSet w0, int c, int y, int r) { for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) for (int i = -1; i <= 1; i++) { int e = c + b * I.nx + a; if (e >= 0 && e < I.n2 && w0.get(e * I.ny + y + I.sea + i)) return true; } return false; }
    /** Heaps earth at the edge of every hole near the lanes, until whoever falls in can walk out again. */
    private void ramps() {
        if (bell < 0) return; for (int turn = 0; turn < 12; turn++) {
            Feet f = new Feet(w, bell, bellY); for (House h : houses) for (House.Spot q : h.beds) for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int v = -3; v <= 1; v++) { int e = q.c() + dz * I.nx + dx; if (e >= 0 && e < I.n2 && !h.within(e)) f.also(e, q.y() + v); } /* the game may set a sleeper down on the far side of a wall */ Set<Long> in = new HashSet<>(); List<int[]> t = f.traps(); for (int[] p : t) in.add(p[0] * 1000L + p[1] + 500); int done = 0; Set<Integer> hit = new HashSet<>();
            for (int[] p : t) { if (done > 30) break; int c = p[0], y = p[1]; if (y < 1 || plot[c] || lane[c] > -999 || !w.own(c, y - 1) && !w.at(c, y - 1).contains("dirt") || hit.contains(c)) continue; boolean edge = false; for (int d = 0; d < 4 && !edge; d++) { int e = w.by(c, d); if (e >= 0) for (int v = 2; v <= 3; v++) edge |= f.reached(e, y + v) && !in.contains(e * 1000L + y + v + 500); } if (!edge) continue; w.set(c, y, w.at(c, y - 1)); hit.add(c); for (int d = 0; d < 4; d++) if (w.by(c, d) >= 0) hit.add(w.by(c, d)); done++; }
            if (done == 0) return; }
    }
    /** A few steps down from every open side of a house that lies higher than the ground there. */
    /** The game takes a trapdoor for a free cell. A flower shelf at the height of somebody's head, where the ground lies lower than the floor inside, would hold them there: it goes. */
    private void heads() {
        for (int i : w.mine.stream().toArray()) { int c = i / I.ny, y = i % I.ny - I.sea; String s = w.at(c, y); if (!s.contains("_trapdoor") || s.contains("open=true") || w.hard(c, y - 1) || !w.hard(c, y - 2)) continue; if (w.at(c, y + 1).contains("potted_")) w.set(c, y + 1, "air"); w.set(c, y, "air"); }
    }
    private void porches() {
        for (House h : houses) { if (h.wear == House.Wear.RUINED) continue; List<Integer> made = new ArrayList<>(); for (int u = 0; u < h.U; u++) for (int v = 0; v < h.D; v++) { int c = h.c(u, v), y = h.y0; if (c < 0 || !h.within(c) || !w.hard(c, y - 1) || w.hard(c, y) || w.hard(c, y + 1)) continue;
            for (int d = 0; d < 4; d++) { int e = w.by(c, d); if (e < 0 || h.within(e) || lane[e] > -999 || !w.at(e, y).equals("air") || !w.at(e, y + 1).equals("air")) continue; int drop = y - w.ground(e); if (w.ground(e) < 1 || drop < 2 || drop > 6) continue; boolean ok = true; for (int m : made) ok &= Math.abs(m % I.nx - e % I.nx) + Math.abs(m / I.nx - e / I.nx) > 5;
                int q = e; for (int i = 0; i < drop - 1 && ok; i++, q = w.by(q, d)) { ok = q >= 0 && lane[q] == -999 && !quay[q] && w.ground(q) >= 1 && w.ground(q) <= y - 1 - i && w.own(q, w.ground(q) - 1); for (House o : houses) ok &= q < 0 || !o.within(q); for (int k = 0; k < 3 && ok; k++) ok = !w.hard(q, y - 1 - i + k) || w.ground(q) > y - 1 - i + k; } if (!ok) continue;
                q = e; for (int i = 0; i < drop - 1; i++, q = w.by(q, d)) { for (int t = w.ground(q); t <= y - 2 - i; t++) w.set(q, t, k.g("base")); used[q] = true; } made.add(e); } } }
    }
    /** Steps in every low cliff people could drop down from but would have to walk far round to come up again: three blocks at most, so one or two steps of the same ground. */
    private void steps() {
        if (bell < 0) return; List<Integer> made = new ArrayList<>(); for (int turn = 0; turn < 14; turn++) {
            Feet f = new Feet(w, bell, bellY, true); int done = 0; List<int[]> cand = new ArrayList<>(); // {lower column, side it falls to, level above, level below, steps from the bell}
            for (int e = I.nx * 4; e < I.n2 - I.nx * 4; e++) { if (Math.abs(e % I.nx - bell % I.nx) > 100 || Math.abs(e / I.nx - bell / I.nx) > 100) continue; /* Feet looks no farther */ int g = w.ground(e), k = g < 1 ? -1 : f.far(e, g); if (k < 0 || k > 110) continue; for (int d = 0; d < 4; d++) { int c = w.by(e, d), y = w.ground(c), up = g - y; if (up < 2 || up > 3 || y < 1) continue; int m = f.far(c, y); if (m >= 0 && m < k + 28) continue; cand.add(new int[]{c, d, g, y, k}); } }
            cand.sort(Comparator.comparingInt(a -> a[4])); for (int[] a : cand) {
                boolean near = false; for (int m : made) near |= Math.abs(m % I.nx - a[0] % I.nx) + Math.abs(m / I.nx - a[0] / I.nx) < 9; if (near) continue; int n = a[2] - a[3] - 1; boolean ok = true; int side = a[1] + 1 & 3; int[] cs = new int[2 * n]; for (int i = 0, c = a[0]; i < n && ok; i++, c = w.by(c, a[1])) for (int j = 0; j < 2; j++) { int q = j == 0 ? c : w.by(c, side); cs[2 * i + j] = q; ok &= q >= 0 && !plot[q] && lane[q] == -999 && !quay[q] && w.ground(q) >= 1 && w.ground(q) <= a[2] - 1 - i && a[2] - 1 - i - w.ground(q) < 4 && w.own(q, w.ground(q) - 1); }
                if (!ok) continue; for (int i = 0; i < n; i++) for (int j = 0; j < 2; j++) { int q = cs[2 * i + j]; String t = w.at(q, w.ground(q) - 1); for (int y = w.ground(q); y < a[2] - 1 - i; y++) w.set(q, y, t); used[q] = true; } made.add(a[0]); done++; }
            if (done == 0) return; }
    }
    /** Points along the lanes from home to work, seen from the bed. The game itself only looks for a way straight at the goal and would end under the next wall. */
    private String route(Feet way, House.Spot b) { StringBuilder o = new StringBuilder(); for (int[] p : way.way(b.c(), b.y())) o.append(o.isEmpty() ? "" : ";").append((int) (I.X[p[0]] - I.X[b.c()])).append(',').append(p[1] - b.y()).append(',').append((int) (I.Z[p[0]] - I.Z[b.c()])); return o.toString(); }
    /** Everybody gets the nearest bed to where they work; both are written down for the game (see isles.settle.Residents). */
    private String person(String what) { String s = persons.get(what.substring(what.indexOf('|') + 1)); return s == null ? "" : "||" + s; }
    private void people() {
        List<House.Spot> beds = new ArrayList<>(), jobs = new ArrayList<>(); for (House h : houses) { beds.addAll(h.beds); jobs.addAll(h.jobs); if (h.wear == House.Wear.LIVED) for (House.Spot s : h.chests) I.anchors.add(new Anchor(Anchor.CHEST, I.X[s.c()], s.y(), I.Z[s.c()], s.what(), 0)); else if (!h.chests.isEmpty()) for (House.Spot s : h.chests) if (w.at(s.c(), s.y()).startsWith("chest")) I.anchors.add(new Anchor(Anchor.CHEST, I.X[s.c()], s.y(), I.Z[s.c()], "side", 0)); }
        int n = 0; for (House.Spot j : jobs) { Feet way = new Feet(w, j.c(), j.y(), true); if (bell >= 0 && way.to(bell, bellY) < 0) faults.add("no way for a villager from the bell to the " + j.what()); House.Spot b = null; double best = 1e9; for (House.Spot q : beds) { double d = way.to(q.c(), q.y()); if (d < 0) d = 9000; if (d < best) { best = d; b = q; } } if (b == null) { faults.add("no bed for the " + j.what()); continue; } if (best >= 9000) faults.add("no way for a villager from a bed to the " + j.what()); beds.remove(b); I.anchors.add(new Anchor(RESIDENT, I.X[b.c()], b.y(), I.Z[b.c()], j.what() + "|" + k.key() + "|" + (int) (I.X[j.c()] - I.X[b.c()]) + "," + (j.y() - b.y()) + "," + (int) (I.Z[j.c()] - I.Z[b.c()]) + "|" + n++ + "|" + route(way, b) + person(j.what()), 0)); }
        if (bell >= 0) I.anchors.add(new Anchor(BELL, I.X[bell], bellY, I.Z[bell], k.key(), 0));
    }
}
