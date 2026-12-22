package com.raftime.endlessocean.world;

import com.raftime.endlessocean.EOConfig;
import net.minecraft.util.RandomSource;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Deterministic placement of islands, wrecks and seabed. Pure maths on the world seed, so every chunk agrees. */
public final class OceanLayout {
    public enum Biome { TROPICAL, JUNGLE, VOLCANIC, FROZEN, FOREST, ROCKY, DESERT }
    public enum Site { NONE, VILLAGE, MINE, OUTPOST, LIGHTHOUSE, TEMPLE }
    public enum Hull { FISHING, MERCHANT, SAILBOAT, WARSHIP }
    public record Island(int x, int z, double radius, Biome biome, Site site, long seed) {}
    public record Wreck(int x, int z, Hull hull, int turn, boolean deep, long seed) {}

    public final long seed; private final int islandCell, wreckCell;
    // asked for every column by several world generation threads at once
    private final Map<Long, Optional<Island>> islands = new ConcurrentHashMap<>(); private final Map<Long, Optional<Wreck>> wrecks = new ConcurrentHashMap<>();

    public OceanLayout(long seed) { this(seed, EOConfig.ISLAND_SPACING.get(), EOConfig.WRECK_SPACING.get()); }
    public OceanLayout(long seed, int islandCell, int wreckCell) { this.seed = seed; this.islandCell = islandCell; this.wreckCell = wreckCell; }

    private static long mix(long a, long b, long c) { long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + c * 0x165667B19E3779F9L; h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; return h ^ h >>> 32; }
    private static long key(int x, int z) { return (long) x << 32 ^ z & 0xffffffffL; }

    public Optional<Island> islandIn(int cx, int cz) {
        return islands.computeIfAbsent(key(cx, cz), k -> {
            RandomSource r = RandomSource.create(mix(seed, cx, cz));
            if (r.nextFloat() > 0.88f) return Optional.empty();
            double rad = 24 + r.nextDouble() * 34;
            int m = (int) (rad * 2.4);
            int x = cx * islandCell + m + r.nextInt(Math.max(1, islandCell - 2 * m)), z = cz * islandCell + m + r.nextInt(Math.max(1, islandCell - 2 * m));
            if (Math.hypot(x, z) < 330) return Optional.empty();
            Biome b = Biome.values()[r.nextInt(7)];
            Site s = r.nextFloat() < 0.78f ? Site.values()[1 + r.nextInt(5)] : Site.NONE;
            return Optional.of(new Island(x, z, rad, b, s, r.nextLong()));
        });
    }

    public List<Island> islandsNear(int x, int z, int reach) {
        List<Island> out = new ArrayList<>(2);
        for (int cx = Math.floorDiv(x - reach, islandCell); cx <= Math.floorDiv(x + reach, islandCell); cx++) for (int cz = Math.floorDiv(z - reach, islandCell); cz <= Math.floorDiv(z + reach, islandCell); cz++) islandIn(cx, cz).ifPresent(out::add);
        return out;
    }

    public double nearestIsland(int x, int z) { double b = 1e9; for (Island i : islandsNear(x, z, islandCell)) b = Math.min(b, Math.hypot(i.x - x, i.z - z) - i.radius); return b; }

    public Optional<Wreck> wreckIn(int cx, int cz) { return wrecks.computeIfAbsent(key(cx, cz), k -> findWreck(cx, cz)); }
    private Optional<Wreck> findWreck(int cx, int cz) {
        RandomSource r = RandomSource.create(mix(seed ^ 0x5EA, cx, cz));
        if (r.nextFloat() > 0.6f) return Optional.empty();
        int x = cx * wreckCell + 20 + r.nextInt(wreckCell - 40), z = cz * wreckCell + 20 + r.nextInt(wreckCell - 40);
        if (Math.hypot(x, z) < 60 || nearestIsland(x, z) < 45) return Optional.empty();
        int t = r.nextInt(10);
        return Optional.of(new Wreck(x, z, t < 4 ? Hull.FISHING : t < 7 ? Hull.SAILBOAT : t < 9 ? Hull.MERCHANT : Hull.WARSHIP, r.nextInt(4), r.nextInt(6) == 0, r.nextLong()));
    }
    public List<Wreck> wrecksNear(int x, int z, int reach) {
        List<Wreck> out = new ArrayList<>(2);
        for (int cx = Math.floorDiv(x - reach, wreckCell); cx <= Math.floorDiv(x + reach, wreckCell); cx++) for (int cz = Math.floorDiv(z - reach, wreckCell); cz <= Math.floorDiv(z + reach, wreckCell); cz++) wreckIn(cx, cz).ifPresent(out::add);
        return out;
    }
    public double nearestWreck(int x, int z) { double b = 1e9; for (Wreck w : wrecksNear(x, z, wreckCell)) b = Math.min(b, Math.hypot(w.x - x, w.z - z)); return b; }

    // ------------------------------------------------------------ terrain

    private double lattice(int x, int z, long s) { return (mix(seed ^ s, x, z) >>> 11) / (double) (1L << 53); }
    public double noise(double x, double z, long s) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z); double fx = x - ix, fz = z - iz;
        fx = fx * fx * (3 - 2 * fx); fz = fz * fz * (3 - 2 * fz);
        double a = lattice(ix, iz, s), b = lattice(ix + 1, iz, s), c = lattice(ix, iz + 1, s), d = lattice(ix + 1, iz + 1, s);
        return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
    }

    public double seabed(int x, int z) {
        double depth = 11 + 6 * noise(x / 90.0, z / 90.0, 1) + 3 * noise(x / 23.0, z / 23.0, 2) - 2;
        double trench = noise(x / 260.0, z / 260.0, 3);
        if (trench > 0.72) depth += (trench - 0.72) * 90;
        for (Wreck w : wrecksNear(x, z, 40)) if (w.deep) depth += 13 * Math.max(0, 1 - Math.hypot(w.x - x, w.z - z) / 38);
        return 62 - depth;
    }

    /** Normalised distance from an island's centre with a ragged coastline. 1 is the shore. */
    public double shore(Island i, double x, double z) {
        double dx = x - i.x, dz = z - i.z, a = Math.atan2(dz, dx);
        double rag = 0.82 + 0.36 * noise(Math.cos(a) * 1.7 + i.x * 0.13, Math.sin(a) * 1.7 + i.z * 0.13, i.seed);
        return Math.hypot(dx, dz) / (i.radius * rag);
    }

    /** Height above the sea of an island at normalised distance s, giving each type its own silhouette. */
    private double relief(Island i, int x, int z, double s) {
        double in = 1 - s, bump = noise(x / 9.0, z / 9.0, i.seed + 7), wide = noise(x / 21.0, z / 21.0, i.seed + 9);
        return switch (i.biome) {
            case TROPICAL -> 1.5 + 5 * Math.sqrt(in) + bump * 1.5;
            case JUNGLE -> 1.5 + 17 * Math.pow(in, 0.8) * (0.55 + 0.75 * wide) + bump * 2;
            case VOLCANIC -> { double cone = 2 + 44 * Math.pow(in, 1.45) + bump * 2.5; yield s < 0.2 ? 2 + 44 * Math.pow(0.8, 1.45) - (0.2 - s) * 38 : cone; }
            case FROZEN -> 2 + 6 * in + (wide > 0.62 ? (wide - 0.62) * 62 * Math.min(1, in * 3) : 0) + bump;
            case FOREST -> 1.5 + 11 * smooth(in * 1.3) * (0.6 + 0.6 * wide) + bump * 1.5;
            case ROCKY -> { double p = noise(x / 6.5, z / 6.5, i.seed + 11); yield 1 + 7 * in + (p > 0.55 ? (p - 0.55) * 75 * Math.min(1, in * 2.5) : 0); }
            case DESERT -> 1.5 + (in > 0.35 && wide > 0.4 ? 9 + 3 * Math.floor(wide * 4) : 4 * in * (0.7 + bump));
        };
    }
    private static double smooth(double x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }

    public double height(int x, int z) { return height(x, z, islandsNear(x, z, 150)); }
    public double height(int x, int z, List<Island> near) {
        double h = seabed(x, z);
        for (Island i : near) {
            double s = shore(i, x, z);
            if (s < 1) h = Math.max(h, 62 + relief(i, x, z, s));
            else if (s < 2.1) { double k = smooth((s - 1) / 1.1); h = Math.max(h, 62.4 - (62.4 - h) * k); }
        }
        return h;
    }

    public Island islandAt(int x, int z, double limit) { for (Island i : islandsNear(x, z, 150)) if (shore(i, x, z) < limit) return i; return null; }
}
