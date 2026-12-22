package com.raftime.endlessocean.world;

import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Writes a structure one chunk at a time: anything outside the current chunk is skipped and drawn by its own chunk. */
public final class Painter {
    public final WorldGenLevel level; private final ChunkPos chunk;
    private int ox, oy, oz; private Rotation rot = Rotation.NONE;
    /** A null chunk means "everywhere", used by operator commands. */
    public Painter(WorldGenLevel l, ChunkPos c) { level = l; chunk = c; }
    public Painter at(int x, int y, int z, int quarterTurns) { ox = x; oy = y; oz = z; rot = Rotation.values()[quarterTurns & 3]; return this; }

    public BlockPos pos(int x, int y, int z) { return new BlockPos(x, y, z).rotate(rot).offset(ox, oy, oz); }
    private boolean in(BlockPos p) { return chunk == null || p.getX() >> 4 == chunk.x && p.getZ() >> 4 == chunk.z; }

    public void set(int x, int y, int z, BlockState s) {
        BlockPos p = pos(x, y, z);
        if (!in(p)) return;
        BlockState t = s.rotate(level, p, rot);
        if (t.hasProperty(BlockStateProperties.WATERLOGGED)) t = t.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(p).isSource());
        // fences, panes, bars and walls only join up with their neighbours once everything around them stands
        boolean joins = t.getBlock() instanceof CrossCollisionBlock || t.getBlock() instanceof WallBlock;
        if (joins && chunk == null) t = Block.updateFromNeighbourShapes(t, level, p);
        level.setBlock(p, t, joins && chunk == null ? 2 : 2 | 16);
        if (joins && chunk != null) level.getChunk(p).markPosForPostprocessing(p);
    }
    public void set(int x, int y, int z, Block b) { set(x, y, z, b.defaultBlockState()); }
    public void box(int x0, int y0, int z0, int x1, int y1, int z1, Block b) { for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(x, y, z, b); }
    /** Extends a foundation down until it meets ground. */
    public void footing(int x, int y, int z, Block b) { BlockPos p = pos(x, y, z); if (in(p)) for (int i = 0; i < 24 && !level.getBlockState(p.below(i)).isSolid(); i++) level.setBlock(p.below(i), b.defaultBlockState(), 2 | 16); }

    public void chest(int x, int y, int z, Block b, String table) {
        BlockPos p = pos(x, y, z);
        if (!in(p)) return;
        set(x, y, z, b);
        RandomSource r = RandomSource.create(p.asLong() ^ level.getSeed());
        RandomizableContainer.setBlockEntityLootTable(level, r, p, ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("endlessocean", table)));
    }

    public void mob(int x, int y, int z, EntityType<?> t) {
        BlockPos p = pos(x, y, z);
        if (!in(p) || !(t.create(level.getLevel()) instanceof Mob m)) return;
        m.setPersistenceRequired(); m.moveTo(p, 0, 0);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
        level.addFreshEntityWithPassengers(m);
    }
}
