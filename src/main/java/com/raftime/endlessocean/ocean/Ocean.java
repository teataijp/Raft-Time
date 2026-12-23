package com.raftime.endlessocean.ocean;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.FluidTags;

/** Side-aware access to the live sea. One instance per side, so an integrated server and its client never share state. */
public final class Ocean {
    private static final Ocean SERVER = new Ocean(), CLIENT = new Ocean();
    public static final int CELL = 4, MAX_DEPTH = 10;

    public volatile boolean active;
    public volatile WaveState state = new WaveState();
    private final Long2LongOpenHashMap depthCache = new Long2LongOpenHashMap();

    private Ocean() { depthCache.defaultReturnValue(Long.MIN_VALUE); }

    public static Ocean get(boolean client) { return client ? CLIENT : SERVER; }
    public static Ocean of(Level level) { return get(level.isClientSide); }

    public boolean appliesTo(Level level) { return active && level.dimension() == Level.OVERWORLD; }

    public void reset() { active = false; state = new WaveState(); synchronized (depthCache) { depthCache.clear(); } }

    public static double time(Level level, float partial) { return (level.getGameTime() + partial) / 20.0; }

    /** World height of the sea surface, including shore damping. */
    public double surface(Level level, double x, double z, float partial) {
        return WaveModel.SEA_SURFACE + WaveModel.offset(x, z, time(level, partial), state) * damping(level, x, z);
    }

    /** 0 at the beach, 1 over water at least MAX_DEPTH deep. Bilinear, so the shader can sample the same lattice. */
    public double damping(Level level, double x, double z) {
        double gx = x / CELL - 0.5, gz = z / CELL - 0.5;
        int ix = (int) Math.floor(gx), iz = (int) Math.floor(gz);
        double fx = gx - ix, fz = gz - iz;
        double a = cell(level, ix, iz), b = cell(level, ix + 1, iz), c = cell(level, ix, iz + 1), d = cell(level, ix + 1, iz + 1);
        return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
    }

    /** Open water is always at least MAX_DEPTH deep, and storm troughs reach 8.6 blocks down, so the sea never drops below its bed near a shore. */
    public double cell(Level level, int cx, int cz) {
        long key = ((long) cx << 32) ^ (cz & 0xffffffffL);
        long now = level.getGameTime();
        synchronized (depthCache) {
            long v = depthCache.get(key);
            if (v != Long.MIN_VALUE && now - (v >> 8) < 1200 && now >= (v >> 8)) return (v & 0xff) / 255.0;
        }
        int bx = cx * CELL + CELL / 2, bz = cz * CELL + CELL / 2;
        if (!level.hasChunk(bx >> 4, bz >> 4)) return 1;
        int depth = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        while (depth < MAX_DEPTH) {
            BlockState s = level.getBlockState(p.set(bx, WaveModel.WATER_BLOCK_Y - depth, bz));
            if (!s.getFluidState().is(FluidTags.WATER)) break;
            depth++;
        }
        int v = depth * 255 / MAX_DEPTH;
        synchronized (depthCache) {
            if (depthCache.size() > 60000) depthCache.clear();
            depthCache.put(key, (now << 8) | v);
        }
        return v / 255.0;
    }

    /** True when the column belongs to the sea rather than to land or a building. */
    public boolean isSeaColumn(Level level, double x, double z) {
        BlockPos p = BlockPos.containing(x, WaveModel.WATER_BLOCK_Y, z);
        return level.hasChunk(p.getX() >> 4, p.getZ() >> 4) && level.getBlockState(p).getFluidState().is(FluidTags.WATER);
    }
}
