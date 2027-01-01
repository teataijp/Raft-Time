package com.raftime.endlessocean.isles.build;

import java.io.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/**
 * A finished island the way the game keeps it: per column a few runs of instructions instead of blocks. Immutable, shared by all threads.
 * Levels are raw (sea = first air layer), columns are z * nx + x.
 */
public final class Baked {
    /** What to do with a block. From PLACE on: this material, where it can be seen. From BUILT on: this material, and nobody may touch it. */
    public static final int AIR = 0, FLUID = 1, ROCK = 2, GUARDED = 3, DRY = 4, ROOM = 5, PLACE = 16, BUILT = 128;
    private static final int VERSION = 6, OLDEST = 4, SHELL = 7, SKIN = 4, RING = 40;

    public final int nx, nz, ny, sea; public final String pal; public final double temp, humid, relief; public final int variant; /** Zones of a huge island, or null. */ public final Climate climate; public final List<Anchor> anchors; public final Map<Integer, String> blocks; /** By material: what it looks like here, null = as usual. */ private final String[] looks;
    private final int[] at, segAt; private final char[] runs, segs; private final double[][] boxes;
    /** Per column: 1 sandy ground, 2 something built here, 4 outer ring of plain seabed, 8 no water weeds, 16 sailing lane, 32 on a walking route. */
    /** Blocks of built dry air that touch still water at a side or from above; known only right after building. */
    public int leaks;
    /** Trees of an autumn wood: planted, left out, time in ms; null where there is none, and after a reload. */
    public int[] trees;
    /** Lamps that hang in the air on this island, looked for once. Empty on everything drawn since they are mended. */
    private volatile int[][] loose; public int[][] loose() { int[][] l = loose; return l != null ? l : (loose = Lamps.loose(this)); }
    private final byte[] flags; private final double[][] clearings;

    public static Baked of(Volume v) {
        boolean[] way = Check.ways(v), lane = Check.lanes(v); /* coral, wrecks and trees of the pack stay out of the way in */ long t0 = System.nanoTime(); int[] trees = Grove.plant(v, way, lane); if (trees != null) trees = new int[]{trees[0], trees[1], (int) ((System.nanoTime() - t0) / 1000000)};
        int n2 = v.n2, ny = v.ny, sea = v.sea, row = v.nx * ny; byte[] m = v.v, tag = v.tag; byte[] dist = new byte[m.length]; // distance of solid blocks to open space, 1..SHELL, 0 = deeper
        int[] q = new int[1 << 18]; int a = 0, b = 0; int[] step = {1, -1, ny, -ny, row, -row};
        for (int c = 0; c < n2; c++) { int x = c % v.nx, z = c / v.nx; for (int y = 1; y < ny; y++) {
            int i = c * ny + y; if (!hard(m[i], tag[i])) continue;
            boolean open = y + 1 < ny && !hard(m[i + 1], tag[i + 1]) || !hard(m[i - 1], tag[i - 1]) || x > 0 && !hard(m[i - ny], tag[i - ny]) || x < v.nx - 1 && !hard(m[i + ny], tag[i + ny]) || z > 0 && !hard(m[i - row], tag[i - row]) || z < v.nz - 1 && !hard(m[i + row], tag[i + row]);
            if (open) { dist[i] = 1; if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = i; } } }
        while (a < b) { int i = q[a++], d = dist[i] + 1; if (d > SHELL) continue; int y = i % ny, x = i / ny % v.nx, z = i / ny / v.nx; for (int k = 0; k < 6; k++) { if (k == 0 && y == ny - 1 || k == 1 && y == 0 || k == 2 && x == v.nx - 1 || k == 3 && x == 0 || k == 4 && z == v.nz - 1 || k == 5 && z == 0) continue; int j = i + step[k]; if (dist[j] == 0 && hard(m[j], tag[j])) { dist[j] = (byte) d; if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = j; } } }
        Grove.tufts(v);
        boolean[] sandy = Mat.set(Mat.SAND, Mat.RED_SAND, Mat.GRAVEL, Mat.SANDSTONE), busy = new boolean[n2]; byte[] flags = new byte[n2]; int[] at = new int[n2 + 1], segAt = new int[n2 + 1]; char[] runs = new char[n2 * 4], segs = new char[n2 * 2]; int nr = 0, ns = 0;
        for (int c = 0; c < n2; c++) for (int y = 0; y < ny; y++) { int i = c * ny + y; if (tag[i] == Volume.BUILT || tag[i] != Volume.WILD && Mat.of(m[i]).use == 'B' && (tag[i] != Volume.GROWN || Mat.KIND[m[i]] == 1)) { busy[c] = true; break; } }
        // a few quiet patches of thick ground where the pack's caves may open to the sky
        double[] near = v.edt((x, z, c) -> !busy[c]); boolean[] open = v.mask((x, z, c) -> near[c] > 9 && fbm(x / 26, z / 26, v.seed + 771, 3) > .22); for (Anchor k : v.anchors) for (int c = 0; c < n2; c++) if (open[c] && hypot(v.X[c] - k.x(), v.Z[c] - k.z()) < 10 + k.r()) open[c] = false;
        boolean[] shore = new boolean[n2]; for (Anchor k : v.anchors) if (k.kind().equals(Anchor.LANDING) || k.kind().equals(Anchor.SPAWN)) for (int c = 0; c < n2; c++) if (hypot(v.X[c] - k.x(), v.Z[c] - k.z()) < k.r()) shore[c] = true; // landing sand is ours: a biome border may cross it
        Mat[] bank = new Mat[n2];
        // plain deep seabed that reaches the edge of the grid: there the ocean's own floor may take over
        boolean[] outer = new boolean[n2]; int[] tops = new int[n2]; a = b = 0; for (int c = 0; c < n2; c++) { for (int y = ny - 1; y > 0; y--) if (terrain(m[c * ny + y], tag[c * ny + y])) { tops[c] = y; break; } int x = c % v.nx, z = c / v.nx; if (x == 0 || z == 0 || x == v.nx - 1 || z == v.nz - 1) { outer[c] = true; if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = c; } }
        while (a < b) { int c = q[a++], x = c % v.nx, z = c / v.nx; for (int k = 0; k < 4; k++) { int i = x + (k == 0 ? 1 : k == 1 ? -1 : 0), j = z + (k == 2 ? 1 : k == 3 ? -1 : 0), e = j * v.nx + i; if (i < 0 || j < 0 || i >= v.nx || j >= v.nz || outer[e] || tops[e] >= sea - 10) continue; outer[e] = true; if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = e; } }
        for (int c = 0; c < n2; c++) {
            int top = 0, k = c * ny; for (int y = ny - 1; y > 0; y--) if (terrain(m[k + y], tag[k + y])) { top = y; break; } int mat = m[k + top];
            boolean ring = (outer[c] && top < sea - 10 || edge(c, v.nx, v.nz) > 0) && top < sea - 3 && !busy[c] && !boxed(v.boxes, v.X[c], v.Z[c]); flags[c] = (byte) ((sandy[mat] ? 1 : 0) | (busy[c] ? 2 : 0) | (ring ? 4 : 0) | (v.bare != null && v.bare[c] ? 8 : 0) | (lane != null && lane[c] ? 16 : 0) | (way != null && way[c] ? 32 : 0) | (v.grove != null && v.grove[c] ? 64 : 0));
            boolean sky = true, gap = false; for (int y = 1; y < top; y++) if (!terrain(m[k + y], tag[k + y])) { gap = true; break; } boolean cave = top < sea - 4 || open[c] && !gap;
            Mat g = Mat.of(mat); bank[c] = g.name().startsWith("GRASS") ? Mat.GRASS : g.kind == 1 && mat != Mat.SAND.id && mat != Mat.GRAVEL.id && mat != Mat.RED_SAND.id ? g : Mat.STONE;
            for (int y = ny - 1; y >= 0; y--) {
                int i = k + y, t = tag[i], w = m[i], d = dist[i], o; Mat p = Mat.of(w);
                if (y == 0) o = ROCK;
                else if (t == Volume.WILD) o = y < sea ? FLUID : AIR;
                else if (w == 0) o = t == Volume.BUILT ? ROOM : y < sea || !sky ? DRY : AIR;
                else if (p == v.fluid && t != Volume.BUILT) o = FLUID;
                else if (t == Volume.GROWN) o = PLACE + w;
                else if (t == Volume.BUILT || p.use == 'B' || p.kind == 2 || p == Mat.LAVA) o = BUILT + w;
                else if ((p.use == 'C' || v.own || v.looks.containsKey(p) || shore[c] && p == Mat.SAND) && d > 0 && d <= SKIN) o = PLACE + w;
                else o = cave || d == 0 ? ROCK : GUARDED;
                dist[i] = (byte) o; if (hard(m[i], tag[i])) sky = false; // the distance is spent, its place holds the instruction from here on
            }
        }
        int leaks = Flow.leaks(dist, v.nx, ny, sea, v.fluid); Flow.settle(dist, v.nx, ny, sea, v.fluid, bank); int[] code = new int[ny];
        for (int c = 0; c < n2; c++) {
            int k = c * ny; for (int y = 0; y < ny; y++) code[y] = dist[k + y] & 255; at[c] = nr; segAt[c] = ns;
            for (int y = 0; y < ny; y++) { int s = y; while (y + 1 < ny && code[y + 1] == code[s]) y++; if (code[s] == AIR && y == ny - 1) break; if (nr == runs.length) runs = Arrays.copyOf(runs, nr * 3 / 2); runs[nr++] = (char) (y << 8 | code[s]); } // a run is kept as its last level and its code
            for (int y = 0; y < ny; y++) if (y == 0 || terrain(m[k + y], tag[k + y])) { int s = y; while (y + 1 < ny && terrain(m[k + y + 1], tag[k + y + 1])) y++; if (ns == segs.length) segs = Arrays.copyOf(segs, ns * 3 / 2); segs[ns++] = (char) (s << 8 | y); }
        }
        at[n2] = nr; segAt[n2] = ns; Baked made = new Baked(v.nx, v.nz, ny, sea, v.pal, v.temp, v.humid, v.relief, v.variant, v.climate, List.copyOf(v.anchors), Map.copyOf(v.blocks), looks(v.looks), at, Arrays.copyOf(runs, nr), segAt, Arrays.copyOf(segs, ns), v.boxes.toArray(double[][]::new), flags); made.leaks = leaks; made.trees = trees; return made;
    }
    private static boolean boxed(List<double[]> boxes, double x, double z) { for (double[] q : boxes) if (x >= q[0] && x <= q[3] && z >= q[2] && z <= q[5]) return true; return false; }
    private static boolean hard(byte m, byte t) { int k = Mat.KIND[m]; return (k == 1 || k == 3) && t != Volume.WILD && t != Volume.GROWN; }
    /** Ground the game's own generator makes; whatever is built is set into it afterwards. */
    private static boolean terrain(byte m, byte t) { int k = Mat.KIND[m]; return (k == 1 || k == 3) && t == Volume.AUTO && Mat.of(m).use != 'B' && m != Mat.LAVA.id; }
    private static double edge(int c, int nx, int nz) { return Math.max(0, hypot(Math.max(0, Math.abs(c % nx - nx / 2. + .5) - (nx / 2. - RING)), Math.max(0, Math.abs(c / nx - nz / 2. + .5) - (nz / 2. - RING))) - RING / 3.); }

    private Baked(int nx, int nz, int ny, int sea, String pal, double temp, double humid, double relief, int variant, Climate climate, List<Anchor> anchors, Map<Integer, String> blocks, String[] looks, int[] at, char[] runs, int[] segAt, char[] segs, double[][] boxes, byte[] flags) {
        this.nx = nx; this.nz = nz; this.ny = ny; this.sea = sea; this.pal = pal; this.temp = temp; this.humid = humid; this.relief = relief; this.variant = variant; this.climate = climate; this.anchors = anchors; this.blocks = blocks; this.looks = looks; this.at = at; this.runs = runs; this.segAt = segAt; this.segs = segs; this.boxes = boxes; this.flags = flags;
        clearings = anchors.stream().filter(a -> a.r() > 0 && (a.kind().equals(Anchor.LANDING) || a.kind().equals(Anchor.SPAWN))).map(a -> new double[]{a.x(), a.z(), a.r()}).toArray(double[][]::new);
    }

    private static String[] looks(Map<Mat, String> m) { if (m.isEmpty()) return null; String[] s = new String[Mat.values().length]; m.forEach((k, t) -> s[k.ordinal()] = t); return s; }
    /** The block state this island uses for a material, or null for the usual one. */
    public String look(Mat m) { return looks == null ? null : looks[m.ordinal()]; }

    // ---------------------------------------------------------------- questions; c from col()
    /** Column under whole centred coordinates (block minus island centre), or -1 outside. */
    public int col(int x, int z) { int i = x + nx / 2, j = z + nz / 2; return i < 0 || j < 0 || i >= nx || j >= nz ? -1 : j * nx + i; }
    public int code(int c, int y) { if (y < 0) return ROCK; for (int i = at[c]; i < at[c + 1]; i++) if (runs[i] >> 8 >= y) return runs[i] & 255; return AIR; }
    public interface Run { void at(int from, int to, int code); }
    public void runs(int c, Run r) { int s = 0; for (int i = at[c]; i < at[c + 1]; i++) { int e = runs[i] >> 8; r.at(s, e, runs[i] & 255); s = e + 1; } }
    /** Solid block once everything is placed (leaves and fluid are not). */
    public boolean solid(int c, int y) { int k = code(c, y); if (k == ROCK || k == GUARDED) return true; if (k < PLACE) return false; int t = Mat.kind(k >= BUILT ? k - BUILT : k - PLACE); return t == 1 || t == 3; }
    /** First open level above the highest terrain. */
    public int top(int c) { return (segs[segAt[c + 1] - 1] & 255) + 1; }
    /** The same for the lowest ground with more than eight blocks of room over it: the beach under an arch. */
    public int low(int c) { for (int i = segAt[c]; i < segAt[c + 1] - 1; i++) if ((segs[i + 1] >> 8) - (segs[i] & 255) > 8) return (segs[i] & 255) + 1; return top(c); }
    /** Surface that belongs to a level: top of the rock it is in, else of the next rock below. */
    public int local(int c, int y) { int r = (segs[segAt[c]] & 255) + 1; for (int i = segAt[c]; i < segAt[c + 1]; i++) if (segs[i] >> 8 <= y) r = (segs[i] & 255) + 1; return r; }
    /** Blocks inside the terrain (positive) or outside it (zero or less), up and down. */
    public int depth(int c, int y) { int out = -99; for (int i = segAt[c]; i < segAt[c + 1]; i++) { int lo = segs[i] >> 8, hi = segs[i] & 255; if (y > hi) out = hi + 1 - y; else if (y >= lo) return Math.min(hi + 1 - y, lo == 0 ? 99 : y - lo + 1); else return Math.max(out, y - lo); } return out; }
    public boolean sandy(int c) { return (flags[c] & 1) != 0; }
    public boolean bare(int c) { return (flags[c] & 8) != 0; }
    /** Where somebody on one of the design's routes needs room for feet and head: no trunk and no bamboo there. */
    public boolean routed(int c) { return (flags[c] & 32) != 0; }
    public boolean way(int c, int y) { if (!routed(c)) return false; int g = local(c, y); return y >= g && y < g + 3; }
    /** On the way a raft takes in. */
    public boolean lane(int c) { return (flags[c] & 16) != 0; }
    /** A wood of ours: the pack grows no trees here. */
    public boolean grove(int c) { return (flags[c] & 64) != 0; }
    public boolean busy(int c) { return (flags[c] & 2) != 0; }
    /** Plain seabed toward the edge of the grid: the ocean floor takes over where it is higher, and altogether where edge() is above 0. */
    public boolean ring(int c) { return (flags[c] & 4) != 0; }
    /** How far out in that ring a column lies, in blocks. */
    public double edge(int c) { return edge(c, nx, nz); }
    /** Whether the pack's features and buildings must leave this block alone. */
    public boolean kept(int c, int y) {
        if (y >= sea - 4 && y < sea + 10 && lane(c)) return true;
        int k = code(c, y); if (k >= BUILT || k == ROOM || (k == FLUID || k > Flow.STREAM && k < PLACE) && y >= sea) return true;
        if (k == AIR || k == DRY || k == FLUID) for (int d = 1; d < 3 && y - d >= 0; d++) { int u = code(c, y - d); if (u >= BUILT && (Mat.kind(u - BUILT) & 1) == 1) return true; }
        if (clearings.length + boxes.length == 0) return false; double x = c % nx - nx / 2. + .5, z = c / nx - nz / 2. + .5;
        if (y >= sea - 1 && y >= top(c)) for (double[] q : clearings) if (hypot(x - q[0], z - q[1]) < q[2]) return true;
        return boxed(x, y - sea, z);
    }
    /** Whether the design has protected boxes at all, and whether one covers this block. */
    public boolean boxes() { return boxes.length > 0; }
    public boolean boxed(int c, int y) { return boxed(c % nx - nx / 2. + .5, y - sea, c / nx - nz / 2. + .5); }
    private boolean boxed(double x, int y, double z) { for (double[] q : boxes) if (x >= q[0] && x <= q[3] && z >= q[2] && z <= q[5] && y >= q[1] && y <= q[4]) return true; return false; }
    /** Rock no cave may open. */
    public boolean guarded(int c, int y) { if (y < 0 || y >= ny) return false; int k = code(c, y); return k == GUARDED || k >= PLACE || k == ROCK && boxes.length > 0 && boxed(c % nx - nx / 2. + .5, y - sea, c / nx - nz / 2. + .5); }
    /** Level of running fluid in a code: 0 = none, 1..7 thinning, 8 falling. running() for the sea's own fluid, lava() for lava on a water world. */
    public static int running(int code) { return code > Flow.STREAM && code <= Flow.STREAM + 8 ? code - Flow.STREAM : 0; }
    public static int lava(int code) { return code > Flow.LAVA && code <= Flow.LAVA + 8 ? code - Flow.LAVA : 0; }
    /** Blocks of fluid that would move at the next update; 0 is right. */
    public int restless(Mat fluid) { return Flow.restless(this, fluid); }
    public Anchor first(String kind) { for (Anchor a : anchors) if (a.kind().equals(kind)) return a; return null; }
    public int weight() { return 2 * (runs.length + segs.length) + 9 * flags.length + 64 * blocks.size() + 1000; }

    // ---------------------------------------------------------------- on disk
    public void write(DataOutput o) throws IOException {
        o.writeInt(VERSION); for (int i : new int[]{nx, nz, ny, sea}) o.writeInt(i); o.writeUTF(pal); o.writeDouble(temp); o.writeDouble(humid); o.writeDouble(relief); o.writeInt(variant); o.writeInt(climate == null ? 0 : climate.step()); if (climate != null) { o.writeInt(climate.w()); o.writeInt(climate.h()); o.write(climate.temp()); o.write(climate.humid()); o.write(climate.relief()); } o.writeInt(anchors.size()); for (Anchor a : anchors) { o.writeUTF(a.kind()); o.writeDouble(a.x()); o.writeInt(a.y()); o.writeDouble(a.z()); o.writeUTF(a.arg()); o.writeDouble(a.r()); }
        o.writeInt(blocks.size()); for (var e : blocks.entrySet()) { o.writeInt(e.getKey()); o.writeUTF(e.getValue()); } o.writeInt(boxes.length); for (double[] b : boxes) for (double d : b) o.writeDouble(d); int n = 0; if (looks != null) for (String s : looks) if (s != null) n++; o.writeInt(n); if (n > 0) for (int i = 0; i < looks.length; i++) if (looks[i] != null) { o.writeUTF(Mat.of(i).name()); o.writeUTF(looks[i]); } o.write(flags); lens(o, at); chars(o, runs); lens(o, segAt); chars(o, segs);
    }
    private static void lens(DataOutput o, int[] a) throws IOException { byte[] b = new byte[a.length - 1]; for (int i = 0; i < b.length; i++) b[i] = (byte) (a[i + 1] - a[i]); o.write(b); }
    private static void chars(DataOutput o, char[] a) throws IOException { byte[] b = new byte[a.length * 2]; for (int i = 0; i < a.length; i++) { b[i] = (byte) (a[i] >> 8); b[i + a.length] = (byte) a[i]; } o.writeInt(a.length); o.write(b); }
    private static int[] lens(DataInput in, int n) throws IOException { int[] a = new int[n + 1]; byte[] b = new byte[n]; in.readFully(b); for (int i = 0; i < n; i++) a[i + 1] = a[i] + (b[i] & 255); return a; }
    private static char[] chars(DataInput in, int want) throws IOException { int n = in.readInt(); if (n != want) throw new IOException("damaged"); byte[] b = new byte[n * 2]; in.readFully(b); char[] a = new char[n]; for (int i = 0; i < n; i++) a[i] = (char) ((b[i] & 255) << 8 | b[i + n] & 255); return a; }
    public static Baked read(DataInput in) throws IOException {
        int version = in.readInt(); if (version < OLDEST || version > VERSION) throw new IOException("other version"); int nx = in.readInt(), nz = in.readInt(), ny = in.readInt(), sea = in.readInt(); if (nx < 1 || nz < 1 || nx > 2000 || nz > 2000) throw new IOException("damaged"); String pal = in.readUTF(); double t = in.readDouble(), h = in.readDouble(), rl = in.readDouble(); int va = in.readInt(), st = in.readInt(); Climate cl = null; if (st > 0) { int w = in.readInt(), e = in.readInt(); if (w < 1 || e < 1 || (long) w * e > 4000000) throw new IOException("damaged"); byte[][] f = new byte[3][w * e]; for (byte[] q : f) in.readFully(q); cl = new Climate(st, w, e, f[0], f[1], f[2]); } List<Anchor> an = new ArrayList<>(); for (int n = in.readInt(); n > 0; n--) an.add(new Anchor(in.readUTF(), in.readDouble(), in.readInt(), in.readDouble(), in.readUTF(), in.readDouble()));
        Map<Integer, String> bl = new HashMap<>(); for (int n = in.readInt(); n > 0; n--) { int k = in.readInt(); bl.put(k, in.readUTF()); } double[][] bx = new double[in.readInt()][6]; for (double[] b : bx) for (int i = 0; i < 6; i++) b[i] = in.readDouble(); Map<Mat, String> lk = new EnumMap<>(Mat.class); if (version > 4) for (int n = in.readInt(); n > 0; n--) try { lk.put(Mat.valueOf(in.readUTF()), in.readUTF()); } catch (IllegalArgumentException e) { throw new IOException("damaged"); }
        // up to version 5 autumn trees stood in the game's own leaves, and dry grass was green: half of such an island may be in the world already, so the other half gets the same
        if (version < 6) { lk.putIfAbsent(Mat.LEAVES_AUTUMN, "minecraft:mangrove_leaves"); lk.putIfAbsent(Mat.LEAVES_GOLD, "minecraft:birch_leaves"); lk.putIfAbsent(Mat.WHEAT, "minecraft:short_grass"); }
        byte[] f = new byte[nx * nz]; in.readFully(f);
        int[] at = lens(in, nx * nz); char[] r = chars(in, at[nx * nz]); int[] sa = lens(in, nx * nz); char[] s = chars(in, sa[nx * nz]); return new Baked(nx, nz, ny, sea, pal, t, h, rl, va, cl, List.copyOf(an), Map.copyOf(bl), looks(lk), at, r, sa, s, bx, f);
    }
}
