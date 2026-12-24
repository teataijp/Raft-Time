package com.raftime.endlessocean.isles;

import net.minecraft.util.RandomSource;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import static com.raftime.endlessocean.isles.Noise.*;

/** The chart of the whole ocean: which island lies where, and the height of the ground at every column. */
public final class Atlas {
    public static final int SEA = 63;
    /** Grid pitch of ordinary islands and of the rare huge ones. Stored with the world: changing them later would tear it. */
    static final int CELL = 1180, HUGE = 5200;
    public final long seed; private final Isle start;
    private final Map<Long, Optional<Isle>> small = new ConcurrentHashMap<>(), huge = new ConcurrentHashMap<>();
    private final Map<Long, Tile> tiles = Collections.synchronizedMap(new LinkedHashMap<>(4096, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<Long, Tile> e) { return size() > 3000; } });
    private final ThreadLocal<Tile> last = new ThreadLocal<>();

    public Atlas(long seed) { this.seed = seed; start = new Isle(IsleType.CRESCENT_BAY, 0, 0, mix(seed, 1, 2), true); }
    public Isle start() { return start; }

    private static long key(int x, int z) { return (long) x << 32 ^ z & 0xffffffffL; }
    private Optional<Isle> hugeIn(int cx, int cz) {
        return huge.computeIfAbsent(key(cx, cz), k -> {
            RandomSource r = RandomSource.create(mix(seed ^ 0x48, cx, cz)); IsleType t = IsleType.GROUPS[3][r.nextInt(4)]; int m = 900;
            int x = cx * HUGE + m + r.nextInt(HUGE - 2 * m), z = cz * HUGE + m + r.nextInt(HUGE - 2 * m);
            return Math.hypot(x, z) < 1700 ? Optional.empty() : Optional.of(new Isle(t, x, z, r.nextLong(), false));
        });
    }
    private Optional<Isle> smallIn(int cx, int cz) {
        return small.computeIfAbsent(key(cx, cz), k -> {
            RandomSource r = RandomSource.create(mix(seed ^ 0x51, cx, cz)); if (r.nextFloat() < .06f) return Optional.empty();
            float g = r.nextFloat(); IsleType[] set = IsleType.GROUPS[g < .34f ? 0 : g < .74f ? 1 : 2]; IsleType t = set[r.nextInt(set.length)]; int m = 290;
            int x = cx * CELL + m + r.nextInt(CELL - 2 * m), z = cz * CELL + m + r.nextInt(CELL - 2 * m);
            if (Math.hypot(x, z) < 620) return Optional.empty();
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { Isle h = hugeIn(Math.floorDiv(x, HUGE) + a, Math.floorDiv(z, HUGE) + b).orElse(null); if (h != null && Math.hypot(h.x - x, h.z - z) < h.radius + t.max + 450) return Optional.empty(); }
            return Optional.of(new Isle(t, x, z, r.nextLong(), false));
        });
    }
    /** Every island whose centre is within reach of a point. */
    public List<Isle> near(int x, int z, int reach) {
        List<Isle> out = new ArrayList<>(3); if (Math.hypot(x, z) <= reach) out.add(start);
        for (int cx = Math.floorDiv(x - reach, CELL); cx <= Math.floorDiv(x + reach, CELL); cx++) for (int cz = Math.floorDiv(z - reach, CELL); cz <= Math.floorDiv(z + reach, CELL); cz++) smallIn(cx, cz).filter(i -> Math.hypot(i.x - x, i.z - z) <= reach).ifPresent(out::add);
        for (int cx = Math.floorDiv(x - reach, HUGE); cx <= Math.floorDiv(x + reach, HUGE); cx++) for (int cz = Math.floorDiv(z - reach, HUGE); cz <= Math.floorDiv(z + reach, HUGE); cz++) hugeIn(cx, cz).filter(i -> Math.hypot(i.x - x, i.z - z) <= reach).ifPresent(out::add);
        return out;
    }

    /** Seabed relative to the sea: shelves, wide deep basins and a few trenches that cut down toward the caves. */
    double bed(double x, double z) {
        double basin = fbm(x / 900, z / 900, seed + 3, 3), h = -19 - 16 * smooth(-.15, .3, basin) + 5 * fbm(x / 120, z / 120, seed + 4) + 2 * fbm(x / 24, z / 24, seed + 5, 2);
        double t = Math.abs(fbm(x / 700, z / 700, seed + 6, 3)); return h - 26 * smooth(.045, .008, t) * smooth(-.3, .1, basin);
    }

    /** Heights of a 64 x 64 patch with one row of margin, so slopes can be read at its edge. */
    private final class Tile {
        final int tx, tz; final float[] h = new float[68 * 68]; final Isle[] isles;
        Tile(int tx, int tz) {
            this.tx = tx; this.tz = tz; int mx = tx * 64 + 32, mz = tz * 64 + 32;
            isles = near(mx, mz, 960).stream().filter(i -> Math.hypot(i.x - mx, i.z - mz) < i.reach() * 1.15 + 60).toArray(Isle[]::new);
            for (int i = 0; i < 68; i++) for (int k = 0; k < 68; k++) { double x = tx * 64 + i - 2, z = tz * 64 + k - 2, b = bed(x, z), v = b; for (Isle s : isles) if (s.far(x, z) < 1.35) { v = s.height(x, z, b); break; } h[i * 68 + k] = (float) (SEA + v); }
        }
    }
    private Tile tile(int x, int z) {
        int tx = x >> 6, tz = z >> 6; Tile t = last.get(); if (t != null && t.tx == tx && t.tz == tz) return t;
        long k = key(tx, tz); t = tiles.get(k); if (t == null) { t = new Tile(tx, tz); tiles.put(k, t); } last.set(t); return t;
    }
    /** Height of the ground: blocks below this y are solid. */
    public double ground(int x, int z) { return tile(x, z).h[((x & 63) + 2) * 68 + (z & 63) + 2]; }
    /** Highest ground within two blocks, and in the second slot how steep it is. */
    double crest(int x, int z) { float[] h = tile(x, z).h; int i = ((x & 63) + 2) * 68 + (z & 63) + 2; return Math.max(h[i], Math.max(Math.max(h[i - 2], h[i + 2]), Math.max(h[i - 136], h[i + 136]))); }
    double steep(int x, int z) { float[] h = tile(x, z).h; int i = ((x & 63) + 2) * 68 + (z & 63) + 2; return Math.max(Math.abs(h[i - 2] - h[i + 2]), Math.abs(h[i - 136] - h[i + 136])) / 4; }
    /** The island a column belongs to, or null in open water. */
    public Isle isle(int x, int z) { for (Isle s : tile(x, z).isles) if (s.far(x, z) < 1.3) return s; return null; }
}
