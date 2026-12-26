package com.raftime.endlessocean.ocean;

import com.raftime.endlessocean.isles.*;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.*;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The live sea of one dimension. The server keeps one per level and the client one for the level it is in, so an integrated
 * server and its client never share state. Waves only run where a level is one of our oceans; everywhere else water lies still.
 */
public final class Ocean {
    private static final Map<ResourceKey<Level>, Ocean> SERVER = new ConcurrentHashMap<>(); private static final Ocean CLIENT = new Ocean();
    public static final int CELL = 4, MAX_DEPTH = 10;
    /** What surfaceNear answers where there is neither water nor lava to float on. */
    public static final double NONE = -1e9;

    public volatile boolean active;
    public volatile WaveState state = new WaveState();
    /** Client: islands close by as x, z, radius. The server reads the chart itself. */
    private volatile double[] isles = new double[0];
    private final Long2LongOpenHashMap depthCache = new Long2LongOpenHashMap(); private final Long2FloatOpenHashMap calmCache = new Long2FloatOpenHashMap(), stormCache = new Long2FloatOpenHashMap(), flatCache = new Long2FloatOpenHashMap(); private final Long2LongOpenHashMap openCache = new Long2LongOpenHashMap(), edgeCache = new Long2LongOpenHashMap(); private long flatAt;

    private Ocean() { depthCache.defaultReturnValue(Long.MIN_VALUE); openCache.defaultReturnValue(Long.MIN_VALUE); edgeCache.defaultReturnValue(Long.MIN_VALUE); calmCache.defaultReturnValue(-1); stormCache.defaultReturnValue(-1); flatCache.defaultReturnValue(Float.NaN); }

    public static Ocean client() { return CLIENT; }
    public static Ocean of(Level level) { return level.isClientSide ? CLIENT : SERVER.computeIfAbsent(level.dimension(), k -> new Ocean()); }
    public static void clearServer() { SERVER.clear(); }

    // ---- what fills the seas of a dimension: water at 63, or in the Nether lava at 32
    public static boolean hot(Level l) { return l.dimensionType().ultraWarm(); }
    public static TagKey<Fluid> fluid(Level l) { return hot(l) ? FluidTags.LAVA : FluidTags.WATER; }
    /** What flies up where something hits the surface. */
    public static net.minecraft.core.particles.SimpleParticleType spray(Level l) { return hot(l) ? net.minecraft.core.particles.ParticleTypes.LAVA : net.minecraft.core.particles.ParticleTypes.SPLASH; }
    public static int seaLevel(Level l) { return hot(l) ? 32 : 63; }
    public static double rest(Level l) { return seaLevel(l) - 0.11; }
    /** How much a cubic block of it carries, compared with water. */
    public static double density(Level l) { return hot(l) ? 2.6 : 1; }

    public boolean appliesTo(Level level) { return active && level.dimension() == Level.OVERWORLD; }

    public void reset() { active = false; state = new WaveState(); isles = new double[0]; synchronized (depthCache) { depthCache.clear(); calmCache.clear(); stormCache.clear(); flatCache.clear(); openCache.clear(); edgeCache.clear(); } }

    public static double time(Level level, float partial) { return (level.getGameTime() + partial) / 20.0; }

    /** World height of the sea surface, waves and shelter included. */
    public double surface(Level level, double x, double z, float partial) {
        return active ? WaveModel.SEA_SURFACE + WaveModel.offset(x, z, time(level, partial), state) * damping(level, x, z) : rest(level);
    }

    /** The surface a hull at this height would float on: the sea with its waves, or a lake or river of whatever level. NONE over land. */
    public double surfaceNear(Level level, double x, double y, double z) {
        if (appliesTo(level) && Math.abs(y - WaveModel.SEA_SURFACE) < 40) { double s = surface(level, x, z, 0); if (y > s + 8 || depth(level, Math.floorDiv((int) Math.floor(x), CELL), Math.floorDiv((int) Math.floor(z), CELL)) > 0 || isSeaColumn(level, x, z)) return s; }
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), by = Math.floorDiv((int) Math.floor(y), 8); long key = BlockPos.asLong(bx, by, bz), now = level.getGameTime();
        synchronized (depthCache) {
            if (now - flatAt > 60 || now < flatAt || flatCache.size() > 20000) { flatCache.clear(); flatAt = now; }
            float f = flatCache.get(key); if (!Float.isNaN(f)) return f < -1e6f ? NONE : f;
        }
        double out = NONE;
        if (here(level, bx >> 4, bz >> 4)) {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(); boolean above = false;
            for (int q = by * 8 + 13; q >= by * 8 - 10; q--) {
                FluidState s = level.getBlockState(p.set(bx, q, bz)).getFluidState(); boolean wet = s.is(fluid(level));
                if (wet && !above) { out = q + s.getOwnHeight(); if (q < y + 3) break; }
                above = wet;
            }
        } else out = rest(level);
        synchronized (depthCache) { flatCache.put(key, (float) out); }
        return out;
    }

    /** 0 at the beach and beside everything that is not open sea, 1 over open water at least MAX_DEPTH deep, more inside a standing storm. Bilinear between cells; the drawn sea uses the same lattice. */
    public double damping(Level level, double x, double z) {
        double gx = x / CELL - 0.5, gz = z / CELL - 0.5;
        int ix = (int) Math.floor(gx), iz = (int) Math.floor(gz);
        double fx = gx - ix, fz = gz - iz;
        double a = strength(level, ix, iz), b = strength(level, ix + 1, iz), c = strength(level, ix, iz + 1), d = strength(level, ix + 1, iz + 1);
        return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
    }
    /** How high the swell runs in one cell, compared with the open sea outside any standing storm. */
    public double strength(Level level, int cx, int cz) { double run = cell(level, cx, cz), wild = run <= 0 ? 0 : stormCell(level, cx, cz); return wild <= 0 ? run : run * (1 + wild * (boost() - 1)); }

    /** A storm that stays in one place, 0 to 1 by position. Must answer the same on both sides. */
    public interface Local { double strength(Level l, double x, double z); }
    private static volatile Local local = (l, x, z) -> 0;
    public static void localStorm(Local s) { local = s; }
    /** Height of the waves in the middle of such a storm. */
    public static final double LOCAL_HEIGHT = 7;
    /** How strongly a standing storm blows here, 0 where none is. */
    public double local(Level l, double x, double z) { return appliesTo(l) ? Math.max(0, Math.min(1, local.strength(l, x, z))) : 0; }
    /** How many times higher the waves run in the middle of a standing storm than elsewhere right now. */
    public double boost() { return Math.max(1, LOCAL_HEIGHT / Math.max(0.05, state.waveHeight)); }
    /** Call when what localStorm answers has changed, for example once the client has learnt where the storm is. */
    public void rethink() { synchronized (depthCache) { calmCache.clear(); stormCache.clear(); } }
    /** Strength in one cell, for the shader and for damping. */
    public double stormCell(Level l, int cx, int cz) {
        long key = ((long) cx << 32) ^ (cz & 0xffffffffL);
        synchronized (depthCache) { float v = stormCache.get(key); if (v >= 0) return v; }
        double out = local(l, cx * CELL + CELL / 2.0, cz * CELL + CELL / 2.0);
        synchronized (depthCache) { if (stormCache.size() > 60000) stormCache.clear(); stormCache.put(key, (float) out); }
        return out;
    }

    /** How freely the swell runs in one cell: held back by shallow ground, by the shelter of an island and its lagoon, and by whatever breaks the open surface. */
    public double cell(Level level, int cx, int cz) { double e = edge(level, cx, cz); return e <= 0 ? 0 : e * depth(level, cx, cz) * calm(level, cx, cz); }

    /** Whether a chunk is really there. A client's own hasChunk always says yes, and a chunk that has not arrived would pass for land. */
    public static boolean here(Level l, int cx, int cz) { return l.getChunkSource().hasChunk(cx, cz); }

    /** Open sea: a full block of water at sea level and nothing at all above it. Caves, overhangs, houses, waterfalls and water that flows are not. */
    public static boolean isOpen(net.minecraft.world.level.chunk.LevelChunk c, int x, int z) {
        if (c.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x & 15, z & 15) != WaveModel.WATER_BLOCK_Y) return false;
        FluidState f = c.getFluidState(x & 15, WaveModel.WATER_BLOCK_Y, z & 15); return f.isSource() && f.is(FluidTags.WATER);
    }
    public static boolean isOpen(Level l, double x, double z) { int bx = (int) Math.floor(x), bz = (int) Math.floor(z); return here(l, bx >> 4, bz >> 4) && isOpen(l.getChunk(bx >> 4, bz >> 4), bx, bz); }
    private static final int OPEN = 1, UNKNOWN = 2, KEEP = 200;
    /** 0 when some column of the cell is not open sea. */
    private int open(Level level, int cx, int cz) {
        long key = ((long) cx << 32) ^ (cz & 0xffffffffL), now = level.getGameTime();
        synchronized (depthCache) { long v = openCache.get(key); if (v != Long.MIN_VALUE && now - (v >> 8) < KEEP && now >= (v >> 8)) return (int) (v & 0xff); }
        if (!here(level, cx >> 2, cz >> 2)) return UNKNOWN;
        var c = level.getChunk(cx >> 2, cz >> 2); int out = OPEN;
        for (int i = 0; i < CELL * CELL && out == OPEN; i++) if (!isOpen(c, cx * CELL + i / CELL, cz * CELL + i % CELL)) out = 0;
        synchronized (depthCache) { if (openCache.size() > 60000) openCache.clear(); openCache.put(key, now << 8 | out); }
        return out;
    }
    /** Swell by distance in cells from the nearest cell that is not open. The first two must be 0: then the moving sea meets still water, flowing water and walls at exactly the height the game gives them. */
    private static final double[] EDGE = {0, 0, 0.3, 0.65, 0.9};
    private double edge(Level level, int cx, int cz) {
        long key = ((long) cx << 32) ^ (cz & 0xffffffffL), now = level.getGameTime();
        synchronized (depthCache) { long v = edgeCache.get(key); if (v != Long.MIN_VALUE && now - (v >> 8) < KEEP && now >= (v >> 8)) { int d = (int) (v & 0xff); return d < EDGE.length ? EDGE[d] : 1; } }
        int d = 0; boolean sure = true;
        search: for (; d < EDGE.length; d++) for (int a = -d; a <= d; a++) for (int b = -d; b <= d; b += Math.abs(a) == d || d == 0 ? 1 : 2 * d) { int o = open(level, cx + a, cz + b); if (o == 0) break search; sure &= o == OPEN; }
        if (sure || d == 0) synchronized (depthCache) { if (edgeCache.size() > 60000) edgeCache.clear(); edgeCache.put(key, now << 8 | d); }
        return d < EDGE.length ? EDGE[d] : 1;
    }
    /** Client: something was built or broken at the surface of this chunk. */
    public void touched(int chunkX, int chunkZ) {
        synchronized (depthCache) { for (int a = -EDGE.length; a < 4 + EDGE.length; a++) for (int b = -EDGE.length; b < 4 + EDGE.length; b++) { long k = ((long) (chunkX * 4 + a) << 32) ^ ((chunkZ * 4 + b) & 0xffffffffL); edgeCache.remove(k); if (a >= 0 && b >= 0 && a < 4 && b < 4) { openCache.remove(k); depthCache.remove(k); } } }
    }

    /** Share of MAX_DEPTH. Open water is always deeper than storm troughs reach, so the sea never drops below its bed near a shore. */
    public double depth(Level level, int cx, int cz) {
        long key = ((long) cx << 32) ^ (cz & 0xffffffffL), now = level.getGameTime();
        synchronized (depthCache) {
            long v = depthCache.get(key);
            if (v != Long.MIN_VALUE && now - (v >> 8) < 1200 && now >= (v >> 8)) return (v & 0xff) / 255.0;
        }
        int bx = cx * CELL + CELL / 2, bz = cz * CELL + CELL / 2;
        if (!here(level, bx >> 4, bz >> 4)) return 1;
        int depth = 0, top = seaLevel(level) - 1; TagKey<Fluid> f = fluid(level);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        while (depth < MAX_DEPTH && level.getBlockState(p.set(bx, top - depth, bz)).getFluidState().is(f)) depth++;
        int v = depth * 255 / MAX_DEPTH;
        synchronized (depthCache) {
            if (depthCache.size() > 60000) depthCache.clear();
            depthCache.put(key, (now << 8) | v);
        }
        return v / 255.0;
    }

    private double calm(Level level, int cx, int cz) {
        long key = ((long) cx << 32) ^ (cz & 0xffffffffL);
        synchronized (depthCache) { float v = calmCache.get(key); if (v >= 0) return v; }
        double x = cx * CELL + CELL / 2.0, z = cz * CELL + CELL / 2.0, out = shelter(level.isClientSide ? isles : chart(level, (int) x, (int) z, 1000), x, z);
        synchronized (depthCache) { if (calmCache.size() > 60000) calmCache.clear(); calmCache.put(key, (float) out); }
        return out;
    }

    /** Waves lose most of their height inside an island's reach and find it again half a radius out. */
    static double shelter(double[] isles, double x, double z) {
        double out = 1;
        for (int i = 0; i + 2 < isles.length; i += 3) { double d = Math.hypot(isles[i] - x, isles[i + 1] - z) / isles[i + 2], t = Math.max(0, Math.min(1, (d - 0.9) / 0.6)); out = Math.min(out, 0.12 + 0.88 * t * t * (3 - 2 * t)); }
        return out;
    }

    /** Islands around a point, as x, z, radius. Empty where the level is not one of our oceans. */
    public static double[] chart(Level l, int x, int z, int reach) {
        Atlas a = Isles.of(l); if (a == null) return new double[0];
        List<Isle> near = a.near(x, z, reach); double[] out = new double[near.size() * 3];
        for (int i = 0; i < near.size(); i++) { Isle s = near.get(i); out[i * 3] = s.x; out[i * 3 + 1] = s.z; out[i * 3 + 2] = s.radius(); }
        return out;
    }
    /** Client: the islands around, as x, z, radius of the shore. The spawn island lies at 0, 0. */
    public double[] isles() { return isles; }
    public void chart(double[] v) { if (Arrays.equals(v, isles)) return; isles = v; synchronized (depthCache) { calmCache.clear(); } }

    /** Water, or lava in the Nether, at this very point. */
    public boolean isWet(Level level, double x, double y, double z) { BlockPos p = BlockPos.containing(x, y, z); return here(level, p.getX() >> 4, p.getZ() >> 4) && level.getBlockState(p).getFluidState().is(fluid(level)); }
    /** True where water contact follows the swell: anywhere at the level of the sea, and higher up only over open sea, so that waterfalls stay wet. */
    public boolean follows(Level level, double x, double y, double z) { return isSeaColumn(level, x, z) && (y < seaLevel(level) || isOpen(level, x, z)); }
    /** True when the column belongs to the sea rather than to land or a building. */
    public boolean isSeaColumn(Level level, double x, double z) {
        BlockPos p = BlockPos.containing(x, seaLevel(level) - 1, z);
        return here(level, p.getX() >> 4, p.getZ() >> 4) && level.getBlockState(p).getFluidState().is(fluid(level));
    }
}
