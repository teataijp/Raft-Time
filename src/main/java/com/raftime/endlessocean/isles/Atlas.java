package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.build.Baked;
import net.minecraft.util.RandomSource;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import static com.raftime.endlessocean.isles.Noise.*;

/** The chart of one dimension's ocean: which island lies where, and the shape of the ground at every block. Any thread may ask. */
public final class Atlas {
    /** Sea level of the overworld. Code that works on a chart asks sea.level() instead. */
    public static final int SEA = 63;
    /** How far an island's climate reaches over the sea; less than half the least gap between two islands. */
    private final int around;
    public final long seed; public final Sea sea; volatile Planner planner; final IsleStore store = new IsleStore(); /** What stands on which island. */ public final Gazetteer book = new Gazetteer(this); private final int level; private volatile Isle start, temple;
    /** The chart in use: the one of 2.0 or, 15% closer, that of 2.1. */ private volatile Sea grid; private final List<IsleType> asked = new ArrayList<>();
    /** In a world that 2.0 began: its islands that stay, by squares of 1024 blocks, and the names of new places that would come too close to them or to made sea. See Ledger. */
    private volatile Map<Long, List<Isle>> kept = Map.of(); private volatile Set<String> refused = Set.of();
    private final Map<Long, Optional<Isle>> small = new ConcurrentHashMap<>(), huge = new ConcurrentHashMap<>(); private final Map<Long, IsleType> promised = new HashMap<>(); /** Cell next to the start whose island has a village, on the chart of 2.1. */ private volatile Long haven;
    private final Map<Long, Tile> tiles = Collections.synchronizedMap(new LinkedHashMap<>(2048, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<Long, Tile> e) { return size() > 1500; } });
    /** The patches asked for lately, found without a lock or a search: these questions come for every block of a chunk. A patch never changes, so it does no harm when two threads overwrite each other's. */
    private final Tile[] quick = new Tile[256]; private static int slot(int tx, int tz) { return tx * 31 + tz & 255; }

    /** The overworld of a new world. */
    public Atlas(long seed) { this(seed, Sea.OVERWORLD.dense()); }
    public Atlas(long seed, Sea sea) {
        this.seed = seed; this.sea = sea; level = sea.level(); around = (int) Math.round(sea.cell() / sea.k() * .11 - .5); chart(sea);
    }
    Sea grid() { return grid; }
    /** Draws the chart anew with other distances. Only before anything is made. */
    void chart(Sea g) {
        Sea sea = grid = g; kept = Map.of(); refused = Set.of(); promised.clear(); haven = null; small.clear(); huge.clear(); tiles.clear(); Arrays.fill(quick, null); temple = null; start = sea.start() == null ? null : new Isle(sea.start(), 0, 0, mix(seed, 1, 2), true, this); RandomSource r = RandomSource.create(mix(seed, 5, 9)); Isle t = null;
        for (int i = 0; sea.temple() != null && t == null && i < 200; i++) { double a = r.nextDouble() * Math.PI * 2, d = 3000 + 1500 * r.nextDouble(); int x = (int) (d * Math.cos(a)), z = (int) (d * Math.sin(a)); if (i == 199 || clearOfHuge(x, z, sea.temple().max + 500)) t = new Isle(sea.temple(), x, z, r.nextLong(), false, this); }
        temple = t;
        if (g.k() < 1 && start != null && !g.allSurface()) { IsleType[] set = IsleType.GROUPS[2]; IsleType q = set[Math.floorMod(mix(seed, 31, 4), set.length)]; int first = Math.floorMod(mix(seed, 31, 5), 4), c = g.cell(), far = c - (int) (q.max + c * .15);
            for (int i = 0; i < 4 && haven == null; i++) { int cx = -(first + i & 1), cz = -((first + i) >> 1 & 1); if (clearOfHuge(cx < 0 ? -far : far, cz < 0 ? -far : far, q.max + 450 * g.k() + c * .15)) { haven = key(cx, cz); promised.put(haven, q); } } }
        // every rare island gets one cell of its own near enough to be found, in a different direction each
        List<IsleType> rare = new ArrayList<>(List.of(sea.rare())); for (int i = rare.size() - 1; i > 0; i--) Collections.swap(rare, i, r.nextInt(i + 1)); double turn = r.nextDouble() * Math.PI * 2;
        for (int k = 0; k < rare.size(); k++) for (int i = 0; i < 400; i++) {
            double a = turn + (k + r.nextDouble() * (i < 200 ? 1 : rare.size())) / rare.size() * Math.PI * 2, d = (1700 + 3500 * Math.sqrt(r.nextDouble())) * sea.k(); int cx = Math.floorDiv((int) (d * Math.cos(a)), sea.cell()), cz = Math.floorDiv((int) (d * Math.sin(a)), sea.cell()); int c = sea.cell(), mx = cx * c + c / 2, mz = cz * c + c / 2; double span = Math.hypot(mx, mz), reach = rare.get(k).max + c * .36;
            if (promised.containsKey(key(cx, cz)) || span < 1000 + c * .36 || span > 6000 - c * .36 || !clearOfHuge(mx, mz, reach + 450 * sea.k()) || temple != null && Math.hypot(temple.x - mx, temple.z - mz) < temple.room + reach + 500) continue; promised.put(key(cx, cz), rare.get(k)); break;
        }
        for (IsleType q : asked) put(q); planner = new Planner(this, Layouts.game(), Layouts.game().keys(), Map.of()); // Isles.register puts the one of the save in its place
    }
    /** Changes who decides what stands on the places, before anything is drawn. The places stay. */
    void plan(Planner p) { planner = p; small.clear(); huge.clear(); kept.values().forEach(l -> l.forEach(Isle::forget)); if (start != null) start.forget(); if (temple != null) temple.forget(); }
    int around() { return around; }
    /** Islands somebody had seen before dens came to the overworld (see Lairs); null while that is not known. */ volatile Set<String> seen;
    List<IsleType> asked() { return List.copyOf(asked); }
    /** Lets islands of the chart of 2.0 stand on this one, and leaves out the new places named. */
    void merge(Collection<Isle> old, Set<String> without) {
        Map<Long, List<Isle>> m = new HashMap<>(); for (Isle q : old) { if (q.x == 0 && q.z == 0 && start != null) continue; Isle i = new Isle(q.place, q.x, q.z, q.seed, false, this); if (sea.temple() != null && q.place == sea.temple()) { temple = i; continue; } m.computeIfAbsent(key(q.x >> 10, q.z >> 10), k -> new ArrayList<>()).add(i); }
        refused = Set.copyOf(without); kept = m; small.clear(); huge.clear(); tiles.clear(); Arrays.fill(quick, null);
    }
    /** Whether a new place leaves the usual water to an island that stays: as much as two places of its own chart have between them. */
    boolean apart(Isle n, Isle k) { double need = k.place == sea.temple() ? 500 : (n.place.group == 3 || n.place.group == 7 || k.place.group == 3 || k.place.group == 7 ? 450 : 354) * grid.k(); return Math.hypot(n.x - k.x, n.z - k.z) - n.place.size / 2. - k.place.size / 2. >= need; }
    /** Test worlds only: puts one island of a kind in the nearest cell that is free of huge ones. */
    void promise(IsleType t) { asked.add(t); put(t); }
    private void put(IsleType t) { Sea sea = grid; for (int q = 1; q < 6; q++) if (!promised.containsKey(key(q, q)) && clearOfHuge(q * sea.cell() + sea.cell() / 2, q * sea.cell() + sea.cell() / 2, t.max + 900)) { promised.put(key(q, q), t); return; } }
    /** Whether this is the island near the start that always has a village. */
    boolean haven(Isle i) { Long h = haven; int c = grid.cell(); return h != null && i.place.group == 2 && h == key(Math.floorDiv(i.x, c), Math.floorDiv(i.z, c)); }
    /** Island in the middle of the chart, or null. */
    public Isle start() { return start; }
    /** Islands that keep the layout an earlier version gave them, by name: for tests. */
    public Map<String, String> kept() { return planner.pins; }
    /** The one temple that is placed by name, or null. */
    public Isle temple() { return temple; }

    private static long key(int x, int z) { return (long) x << 32 ^ z & 0xffffffffL; }
    private Optional<Isle> hugeIn(int cx, int cz) {
        Sea sea = grid;
        return huge.computeIfAbsent(key(cx, cz), k -> {
            RandomSource r = RandomSource.create(mix(seed ^ 0x48, cx, cz)); IsleType t = sea.giants()[r.nextInt(sea.giants().length)]; int h = sea.huge(), m = Math.min((int) (900 * sea.k()), h / 4);
            int x = cx * h + m + r.nextInt(h - 2 * m), z = cz * h + m + r.nextInt(h - 2 * m);
            return start != null && Math.hypot(x, z) < 1060 * sea.k() + t.max ? Optional.empty() : allowed(new Isle(t, x, z, r.nextLong(), false, this));
        });
    }
    private Optional<Isle> allowed(Isle i) { return refused.isEmpty() || !refused.contains(i.id()) ? Optional.of(i) : Optional.empty(); }
    private boolean clearOfHuge(int x, int z, double room) {
        Sea sea = grid;
        if (sea.huge() == 0 || sea.giants().length == 0) return true;
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { Isle h = hugeIn(Math.floorDiv(x, sea.huge()) + a, Math.floorDiv(z, sea.huge()) + b).orElse(null); if (h != null && Math.hypot(h.x - x, h.z - z) < h.room + room) return false; } return true;
    }
    private IsleType kind(RandomSource r) { double sum = 0; IsleType[][] g = sea.groups(); for (int i = 0; i < g.length; i++) if (g[i].length > 0) sum += sea.weights()[i]; double p = r.nextDouble() * sum; IsleType[] set = null; for (int i = 0; i < g.length; i++) if (g[i].length > 0) { set = g[i]; p -= sea.weights()[i]; if (p < 0) break; } return set[r.nextInt(set.length)]; }
    private Optional<Isle> smallIn(int cx, int cz) {
        Sea sea = grid;
        return small.computeIfAbsent(key(cx, cz), k -> {
            RandomSource r = RandomSource.create(mix(seed ^ 0x51, cx, cz)); IsleType must = promised.get(k); boolean none = r.nextFloat() < sea.empty(); IsleType t = kind(r); if (must != null) t = must; else if (none) return Optional.empty();
            int c = sea.cell(), m = Math.min(c / 2 - 1, (int) (t.max + c * .15)), // every island keeps 15% of the pitch clear of its cell's border: ships always find 30% (354 blocks) of open sea between two
                 x = cx * c + m + r.nextInt(c - 2 * m), z = cz * c + m + r.nextInt(c - 2 * m); if (k.equals(haven)) for (int i = 0; i < 60 && Math.hypot(x, z) < start.room + t.max + 400 * sea.k(); i++) { x = cx * c + m + r.nextInt(c - 2 * m); z = cz * c + m + r.nextInt(c - 2 * m); } double mid = Math.hypot(x, z);
            if (must == null) { if (start != null && mid < start.room + t.max + 400 * sea.k()) return Optional.empty(); if (mid < 1000 && List.of(sea.rare()).contains(t)) return Optional.empty(); if (!clearOfHuge(x, z, t.max + 450 * sea.k()) || temple != null && Math.hypot(temple.x - x, temple.z - z) < temple.room + t.max + 500) return Optional.empty(); }
            return allowed(new Isle(t, x, z, r.nextLong(), false, this));
        });
    }
    /** Every island whose centre is within reach of a point. Cheap, and never builds one. */
    public List<Isle> near(int x, int z, int reach) {
        Sea sea = grid; List<Isle> out = new ArrayList<>(3); Isle temple = this.temple; if (start != null && Math.hypot(x, z) <= reach) out.add(start); if (temple != null && Math.hypot(temple.x - x, temple.z - z) <= reach) out.add(temple); int c = sea.cell(), h = sea.huge();
        for (int cx = Math.floorDiv(x - reach, c); cx <= Math.floorDiv(x + reach, c); cx++) for (int cz = Math.floorDiv(z - reach, c); cz <= Math.floorDiv(z + reach, c); cz++) smallIn(cx, cz).filter(i -> Math.hypot(i.x - x, i.z - z) <= reach).ifPresent(out::add);
        if (h > 0 && sea.giants().length > 0) for (int cx = Math.floorDiv(x - reach, h); cx <= Math.floorDiv(x + reach, h); cx++) for (int cz = Math.floorDiv(z - reach, h); cz <= Math.floorDiv(z + reach, h); cz++) hugeIn(cx, cz).filter(i -> Math.hypot(i.x - x, i.z - z) <= reach).ifPresent(out::add);
        if (!kept.isEmpty()) for (int cx = x - reach >> 10; cx <= x + reach >> 10; cx++) for (int cz = z - reach >> 10; cz <= z + reach >> 10; cz++) { List<Isle> l = kept.get(key(cx, cz)); if (l != null) for (Isle i : l) if (Math.hypot(i.x - x, i.z - z) <= reach) out.add(i); }
        return out;
    }

    /** The ocean's own floor. Around the temple it lies at least 27 deep, 340 blocks out from its middle (400 for the wider designs of 2.1): its guardian fights there. */
    double bed(double x, double z) { double h = sea.bed().at(x, z, seed), d; return temple == null || h <= -27 || (d = Math.hypot(x - temple.x, z - temple.z) - (temple.plan().gen() == 1 ? 340 : 400)) > 120 ? h : h + (-27 - h) * smooth(120, 0, d); }

    /** Heights of a 64 x 64 patch with two rows of margin, so slopes can be read at its edge. Holds on to the drawn island in it, so that one stays while chunks are made. */
    private final class Tile {
        final int tx, tz; final float[] h = new float[68 * 68]; /** Where the ocean's own floor stands in for the drawing. */ final boolean[] plain = new boolean[68 * 68]; final Isle[] isles; final Isle own; final Baked b;
        /** guess: an island that is not built yet is only sketched, and none is built. */
        Tile(int tx, int tz, boolean guess) {
            this.tx = tx; this.tz = tz; int mx = tx * 64 + 32, mz = tz * 64 + 32; Isle o = null;
            isles = near(mx, mz, 1000).stream().filter(i -> Math.hypot(i.x - mx, i.z - mz) < i.reach() * 1.15 + 60 + around).toArray(Isle[]::new);
            double near = 34 + around; if (!guess) for (Isle i : isles) if (i.drawn()) { double d = Math.max(Math.abs(i.x - mx), Math.abs(i.z - mz)) - i.size() / 2; if (d <= near) { near = d; o = i; } }
            own = o; b = o == null ? null : o.baked(); if (o != null) o.touch();
            for (int i = 0; i < 68; i++) for (int k = 0; k < 68; k++) { int x = tx * 64 + i - 2, z = tz * 64 + k - 2; h[i * 68 + k] = (float) (level + height(x, z, i * 68 + k)); }
        }
        private double height(int x, int z, int n) {
            double v = bed(x, z); if (b != null) { int c = b.col(x - own.x, z - own.z); if (c >= 0) { double t = b.top(c) - b.sea; if (!b.ring(c)) return t; double e = b.edge(c); if (e <= 0 && t > v) return t; plain[n] = true; e = Math.max(0, e + 7 * fbm(x / 15., z / 15., seed + 41, 2) * smooth(0, 6, e)); return Math.max(t - e * 1.5, v); } }
            for (Isle s : isles) if (!s.drawn()) { if (s.far(x, z) < 1.35) return s.height(x, z, v); } else if (b == null && s.covers(x, z)) return sketch(s, x, z, v); return v;
        }
        /** Column of the drawn island's body, or -1 where the plain height field rules. */
        int col(int x, int z) { if (b == null) return -1; int c = b.col(x - own.x, z - own.z); return c >= 0 && plain[((x & 63) + 2) * 68 + (z & 63) + 2] ? -1 : c; }
    }
    private Tile tile(int x, int z) {
        int tx = x >> 6, tz = z >> 6; int at = slot(tx, tz); Tile t = quick[at]; if (t != null && t.tx == tx && t.tz == tz) return t;
        long k = key(tx, tz); t = tiles.get(k); if (t == null) { if (serving()) { t = guess(tx, tz); if (t != null) return t; } t = new Tile(tx, tz, false); tiles.put(k, t); } quick[at] = t; return t;
    }
    /** The thread that runs the game must never build an island or wait for one. What it asks about unbuilt ones (structure searches, spawn checks) is answered from a sketch; only chunk making waits. */
    private volatile Thread server; private boolean making; private Tile guess;
    void serve(Thread t) { server = t; }
    boolean serving() { return Thread.currentThread() == server && !making; }
    private Tile guess(int tx, int tz) {
        int mx = tx * 64 + 32, mz = tz * 64 + 32; boolean blank = false; for (Isle i : near(mx, mz, 1000)) if (i.drawn() && i.peek() == null && Math.max(Math.abs(i.x - mx), Math.abs(i.z - mz)) <= i.size() / 2 + 34 + around) blank = true;
        if (!blank) return null; if (guess == null || guess.tx != tx || guess.tz != tz) guess = new Tile(tx, tz, true); return guess;
    }
    /** Rough lie of an island nobody has drawn yet: a low plain with a shore. */
    static double sketch(Isle i, int x, int z, double bed) { double d = i.far(x, z); return d < .6 ? 6 : d < .85 ? 6 - 48 * (d - .6) : Math.min(-6, -6 + (bed + 6) * smooth(.85, 1.1, d)); }
    /** Builds what a block range needs. Called at the start of a chunk's stages, before anything samples it; on a machine with one core that may be the server thread itself. */
    public void prepare(int x0, int z0, int x1, int z1) {
        boolean mine = serving(); if (mine) making = true;
        try { for (int x = x0 >> 6; x <= x1 >> 6; x++) for (int z = z0 >> 6; z <= z1 >> 6; z++) tile(x << 6, z << 6); } finally { if (mine) making = false; }
    }

    /** Top of the ground: the first open y above the highest rock of a column. May build an island. */
    public double ground(int x, int z) { return tile(x, z).h[((x & 63) + 2) * 68 + (z & 63) + 2]; }
    /** The lowest ground with open air over it; differs from ground() only under arches. */
    public double low(int x, int z) { Tile t = tile(x, z); int c = t.col(x, z); return c < 0 ? ground(x, z) : level - t.b.sea + t.b.low(c); }
    /** Ground that belongs to a height: the top of the rock around it, or of the next rock below. */
    double local(int x, int y, int z) { Tile t = tile(x, z); int c = t.col(x, z); return c < 0 ? ground(x, z) : level - t.b.sea + t.b.local(c, y - level + t.b.sea); }
    /** Highest ground within two blocks. */
    double crest(int x, int z) { float[] h = tile(x, z).h; int i = ((x & 63) + 2) * 68 + (z & 63) + 2; return Math.max(h[i], Math.max(Math.max(h[i - 2], h[i + 2]), Math.max(h[i - 136], h[i + 136]))); }
    double steep(int x, int z) { float[] h = tile(x, z).h; int i = ((x & 63) + 2) * 68 + (z & 63) + 2; return Math.max(Math.abs(h[i - 2] - h[i + 2]), Math.abs(h[i - 136] - h[i + 136])) / 4; }

    /** Density of the land alone, -1..1, more than 0 = rock. */
    public double solid(int x, int y, int z) { return solid(tile(x, z), x, y, z); }
    // asked for every block of every chunk, so the patch of heights is looked up only once
    private double solid(Tile t, int x, int y, int z) {
        int c = t.col(x, z); if (c >= 0) { int d = t.b.depth(c, y - level + t.b.sea); return clamp((d > 0 ? d : d - 1) / 8., -1, 1); }
        float[] h = t.h; int i = ((x & 63) + 2) * 68 + (z & 63) + 2; double d = (double) h[i] - y; if (d > 14) return 1; if (d < -14) return -1; double s = Math.max(Math.abs(h[i - 2] - h[i + 2]), Math.abs(h[i - 136] - h[i + 136])) / 4;
        // weather and waves eat into steep rock; gentle ground stays exactly as drawn
        if (s > 1.1 && y > level - 4 && t.b == null) d += Math.min(1, (s - 1.1) * .8) * 5 * three(x / 7.0, y / 5.0, z / 7.0, seed + 21); return clamp(d / 8, -1, 1);
    }
    /** Its density where rock of a drawn island must stay whole (arches, thin walls, shores), far below zero elsewhere. */
    public double shield(int x, int y, int z) { Tile t = tile(x, z); int c = t.col(x, z); return c >= 0 && t.b.guarded(c, y - level + t.b.sea) ? solid(t, x, y, z) : -64; }
    /** Rock no cave may open. */
    public boolean guarded(int x, int y, int z) { Tile t = tile(x, z); int c = t.col(x, z); return c >= 0 && t.b.guarded(c, y - level + t.b.sea); }
    /** Blocks the pack's trees, lakes, ores and buildings must leave alone. */
    public boolean kept(int x, int y, int z) { Tile t = tile(x, z); int c = t.col(x, z); return c >= 0 && t.b.kept(c, Math.max(0, y - level + t.b.sea)) && y >= level - t.b.sea; }

    /** Whether the pack may not grow kelp and seagrass here. */
    /** Highest block weeds may reach: a storm's trough takes five blocks off deep water and, like the swell, less over a shallow bed (Ocean.MAX_DEPTH). */
    public int weeds(int x, int z) { return level - 2 - (int) Math.ceil(5 * Math.min(1, Math.max(0, level - ground(x, z)) / 10.)); }
    /** Room somebody needs on a route of the design. */
    public boolean way(int x, int y, int z) { Tile t = tile(x, z); int c = t.col(x, z), h = y - level + (t.b == null ? 0 : t.b.sea); return c >= 0 && h >= 0 && h < t.b.ny && t.b.way(c, h); }
    public boolean bare(int x, int z) { Tile t = tile(x, z); int c = t.b == null ? -1 : t.b.col(x - t.own.x, z - t.own.z); return c >= 0 && t.b.bare(c); }

    /** Whether the trees here are ours, see build.Grove. */
    public boolean grove(int x, int z) { Tile t = tile(x, z); int c = t.b == null ? -1 : t.b.col(x - t.own.x, z - t.own.z); return c >= 0 && t.b.grove(c); }

    /** The island a column belongs to, or null in open water. */
    public Isle isle(int x, int z) { Tile t = tile(x, z); if (t.own != null && t.own.covers(x, z)) return t.own; for (Isle s : t.isles) if (!s.drawn() && s.far(x, z) < 1.3) return s; return null; }
    /** Temperature of the sea: that of an island close by, blending into the open ocean's own, so no iceberg drifts up to a palm beach. */
    double seaTemp(int x, int z, double open) {
        Tile t = tile(x, z); if (t.own == null || t.b.temp != t.b.temp && t.b.climate == null) return open; int h = t.own.size() / 2; double dx = Math.max(0, Math.abs(x - t.own.x) - h), dz = Math.max(0, Math.abs(z - t.own.z) - h), d = Math.sqrt(dx * dx + dz * dz); if (d >= around) return open;
        double k = smooth(30, around, d); return Math.max(-.4, t.own.temp(clamp(x, t.own.x - h, t.own.x + h), clamp(z, t.own.z - h, t.own.z + h))) * (1 - k) + open * k; // cold at most: a sheet of ice would lock ships out
    }
    /** The drawn island in a column with its finished shape. */
    record Drawn(Isle isle, Baked b, int col) {}
    Drawn drawn(int x, int z) { Tile t = tile(x, z); int c = t.col(x, z); return c < 0 ? null : new Drawn(t.own, t.b, c); }

    /** Whether the heights around a column are at hand. */
    public boolean charted(int x, int z) { int tx = x >> 6, tz = z >> 6; Tile t = quick[slot(tx, tz)]; return t != null && t.tx == tx && t.tz == tz || tiles.containsKey(key(tx, tz)); }
    /** What is known about a column without building anything: whether its heights are at hand, else which island may reach it and how deep the open sea is there. */
    record Look(int x, int z, boolean charted, Isle far, double bed) {}
    private static final Look CHARTED = new Look(0, 0, true, null, 0); private final ThreadLocal<Look> look = new ThreadLocal<>();
    /** Biome searches ask six questions at several heights of the same column, so the last answer about an uncharted one is kept per thread. */
    Look look(int x, int z) { if (charted(x, z)) return CHARTED; Look q = look.get(); if (q != null && q.x == x && q.z == z) return q; q = new Look(x, z, false, over(x, z), bed(x, z)); look.set(q); return q; }

    /** An island that may reach a column, or null for certain open water; one that is not built yet goes first. Never builds. */
    public Isle over(int x, int z) { Isle o = null; for (Isle i : near(x, z, 960)) if (i.drawn() ? Math.abs(i.x - x) <= i.size() / 2 + 66 + around && Math.abs(i.z - z) <= i.size() / 2 + 66 + around : i.far(x, z) < 1.4) { if (i.drawn() && i.peek() == null) return i; o = i; } return o; }
}
