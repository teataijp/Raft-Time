package com.raftime.endlessocean.isles;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.isles.build.*;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.*;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Sets a drawn island's own blocks into a chunk: after the game has made ground, surface and caves, before the pack grows things on it. */
public final class IslePlacer {
    private IslePlacer() {}
    private static final BlockState[] STATES = new BlockState[Mat.values().length];
    private static final Map<String, BlockState> EXACT = new ConcurrentHashMap<>();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private static BlockState state(Mat m) {
        BlockState s = STATES[m.ordinal()]; if (s != null) return s;
        s = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(m.block)).defaultBlockState(); if (s.hasProperty(BlockStateProperties.PERSISTENT)) s = s.setValue(BlockStateProperties.PERSISTENT, true); return STATES[m.ordinal()] = s;
    }
    /** A state written out in full; leaves stay green without a trunk unless the text says otherwise. */
    private static BlockState exact(String t, Mat m) { return EXACT.computeIfAbsent(t, k -> { try { BlockState s = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), k, false).blockState(); return s.hasProperty(BlockStateProperties.PERSISTENT) && !k.contains("persistent") ? s.setValue(BlockStateProperties.PERSISTENT, true) : s; } catch (CommandSyntaxException e) { Isles.LOG.error("[Isles] no such block: {}", k); return state(m); } }); }
    /** Loot of an island chest: endlessocean:chests/main, side, secret or temple/NAME. */
    public static ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot(String tier) { return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "chests/" + tier.replace(':', '/').toLowerCase(java.util.Locale.ROOT))); }

    public static void place(Atlas a, ChunkAccess chunk) {
        ChunkPos p = chunk.getPos(); BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(); Isle isle = null; Baked b = null;
        BlockState fluid = a.sea.fluid() == Mat.LAVA ? Blocks.LAVA.defaultBlockState() : Blocks.WATER.defaultBlockState(); int lo = Math.max(a.sea.minY(), chunk.getMinBuildHeight()), hi = Math.min(a.sea.maxY(), chunk.getMaxBuildHeight() - 1);
        for (int x = p.getMinBlockX(); x <= p.getMaxBlockX(); x++) for (int z = p.getMinBlockZ(); z <= p.getMaxBlockZ(); z++) {
            Atlas.Drawn w = a.drawn(x, z); if (w == null) continue; isle = w.isle(); Baked k = b = w.b(); int c = w.col(), base = a.sea.level() - k.sea, X = x, Z = z;
            if (k.top(c) <= k.sea) for (int q = k.sea; q < k.sea + 4; q++) if (k.code(c, q) == Baked.AIR) { at.set(x, base + q, z); if (!chunk.getBlockState(at).isAir()) chunk.setBlockState(at, AIR, false); } // the game sometimes walls off its aquifers right at the waterline; open water stays open
            if (k.routed(c)) for (int q = 1; q < k.ny; q++) if (k.code(c, q) == Baked.AIR && k.way(c, q) && base + q >= lo && base + q <= hi && !chunk.getBlockState(at.set(x, base + q, z)).isAir()) chunk.setBlockState(at, AIR, false); // a building the pack sets beside a route heaps earth around itself; the route stays open
            k.runs(c, (from, to, code) -> {
                if (code == Baked.ROCK || code == Baked.GUARDED) { // cold biomes lay pits of powder snow into the top of the ground, where a design has a path or a meadow
                    if (to + base >= a.sea.level() && !a.sea.allSurface()) for (int q = to; q >= from && q > to - 6; q--) if (base + q >= lo && base + q <= hi && chunk.getBlockState(at.set(X, base + q, Z)).is(Blocks.POWDER_SNOW)) chunk.setBlockState(at, Blocks.SNOW_BLOCK.defaultBlockState(), false);
                    return;
                }
                if (code == Baked.AIR) return;
                for (int q = from; q <= to; q++) {
                    int y = base + q; if (y < lo || y > hi) continue; at.set(X, y, Z); BlockState old = chunk.getBlockState(at), s;
                    if (code == Baked.DRY || code == Baked.ROOM) { if (old.isAir()) continue; s = AIR; }
                    else if (code == Baked.FLUID) { s = fluid; }
                    else if (Baked.running(code) > 0) s = fluid.setValue(LiquidBlock.LEVEL, Baked.running(code));
                    else if (Baked.lava(code) > 0) s = Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, Baked.lava(code));
                    else { Mat m = Mat.of(code >= Baked.BUILT ? code - Baked.BUILT : code - Baked.PLACE); String t = k.blocks.isEmpty() ? null : k.blocks.get(c * k.ny + q); s = t != null ? exact(t, m) : fit(k, c, q, m); if (s == null) continue; }
                    if (s != old) chunk.setBlockState(at, s, false);
                }
            });
        }
        if (b != null) chests(a, isle, b, chunk);
    }
    /** The block our drawing gives for one place, or null where it leaves the place to the game. */
    public static BlockState drawn(Baked b, int c, int y) { int k = c < 0 || y < 0 || y >= b.ny ? 0 : b.code(c, y); if (k < Baked.PLACE || Baked.running(k) > 0 || Baked.lava(k) > 0) return null; Mat m = Mat.of(k >= Baked.BUILT ? k - Baked.BUILT : k - Baked.PLACE); String t = b.blocks.get(c * b.ny + y); return t != null ? exact(t, m) : fit(b, c, y, m); }
    private static void chests(Atlas a, Isle isle, Baked b, ChunkAccess chunk) {
        for (Isle.Place q : isle.places(Anchor.CHEST)) {
            BlockPos p = q.pos(); if (p.getX() >> 4 != chunk.getPos().x || p.getZ() >> 4 != chunk.getPos().z) continue; BlockState s = chunk.getBlockState(p); if (q.arg().startsWith("temple:")) { chunk.setBlockState(p, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 0), false); continue; } // the trial sets this chest after the win; the unseen block tells it that none was drawn
            if (!(s.getBlock() instanceof ChestBlock)) { Isles.LOG.warn("[Isles] {} lost its chest at {}", isle, p); continue; }
            ChestBlockEntity e = new ChestBlockEntity(p, s); e.setLootTable(loot(q.arg()), isle.seed ^ p.asLong() * 0x9E3779B97F4A7C15L); chunk.setBlockEntity(e);
        }
    }

    private static final int[][] SIDES = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}}; private static final Direction[] FACES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static int side(Baked b, int c, int i) { int x = c % b.nx + SIDES[i][0], z = c / b.nx + SIDES[i][1]; return x < 0 || z < 0 || x >= b.nx || z >= b.nz ? -1 : z * b.nx + x; }
    private static boolean gap(Baked b, int c, int y) { int k = b.code(c, y); return k == Baked.AIR || k == Baked.DRY || k == Baked.ROOM; }
    private static boolean wet(Baked b, int c, int y) { int k = b.code(c, y); return k == Baked.FLUID || k == Baked.BUILT + Mat.WATER.ordinal() || Baked.running(k) > 0; }

    /** The block our drawing gives for one place, or null where it leaves the place to the game. */
    public static BlockState drawn(Baked b, int c, int y) { int k = c < 0 || y < 0 || y >= b.ny ? 0 : b.code(c, y); if (k < Baked.PLACE || Baked.running(k) > 0 || Baked.lava(k) > 0) return null; Mat m = Mat.of(k >= Baked.BUILT ? k - Baked.BUILT : k - Baked.PLACE); String t = b.blocks.get(c * b.ny + y); return t != null ? exact(t, m) : fit(b, c, y, m); }
    /** Turns a material into the block that holds in its place; null leaves the spot alone. */
    private static BlockState fit(Baked b, int c, int y, Mat m) {
        String look = b.look(m); BlockState own = look == null ? state(m) : exact(look, m);
        boolean down = y > 0 && b.solid(c, y - 1), up = b.solid(c, y + 1);
        switch (m) {
            case LANTERN, SOUL_FIRE -> { if (down || !own.hasProperty(LanternBlock.HANGING)) return own; if (up) return own.setValue(LanternBlock.HANGING, true); return (m == Mat.LANTERN ? Blocks.OCHRE_FROGLIGHT : Blocks.VERDANT_FROGLIGHT).defaultBlockState(); }
            case TORCH -> { if (down || look != null) return own; for (int i = 0; i < 4; i++) { int n = side(b, c, i); if (n >= 0 && b.solid(n, y)) return Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, FACES[i].getOpposite()); } return Blocks.GLOWSTONE.defaultBlockState(); }
            case PATH -> { return up && look == null ? Blocks.DIRT.defaultBlockState() : own; }
            case VINE -> { if (!(own.getBlock() instanceof VineBlock)) return own; // a curtain hangs from the first block of it that touches a wall
                for (int q = y; q < b.ny && b.code(c, q) == Baked.BUILT + Mat.VINE.ordinal(); q++) { BlockState s = own; boolean any = false; for (int i = 0; i < 4; i++) { int n = side(b, c, i); if (n >= 0 && b.solid(n, q)) { s = s.setValue(VineBlock.getPropertyForFace(FACES[i]), true); any = true; } } if (any) return s; } return null; }
            case FLOWERS, WHEAT -> { return down ? own : null; }
            case KELP -> { return wet(b, c, y + 1) ? own : null; }
            case CHEST -> { if (!own.hasProperty(ChestBlock.FACING)) return own; for (int i = 2; i < 6; i++) { int n = side(b, c, i & 3); if (n >= 0 && gap(b, n, y) && !b.solid(c, y + 1)) return own.setValue(ChestBlock.FACING, FACES[i & 3]); } return own; }
            case SAND -> { return down || !(own.getBlock() instanceof FallingBlock) ? own : Blocks.SANDSTONE.defaultBlockState(); }
            case RED_SAND -> { return down || !(own.getBlock() instanceof FallingBlock) ? own : Blocks.RED_SANDSTONE.defaultBlockState(); }
            case GRAVEL -> { return down || !(own.getBlock() instanceof FallingBlock) ? own : Blocks.ANDESITE.defaultBlockState(); }
            default -> { return own; }
        }
    }
}
