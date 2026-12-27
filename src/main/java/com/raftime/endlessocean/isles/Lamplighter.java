package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.build.*;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.*;

/**
 * Takes the lamps that hang in the air off islands drawn by earlier versions, once for every chunk. Only a block that is still exactly what our drawing
 * gives for that place goes, and only while nothing holds it; whatever a player set there or fastened to it stays.
 */
public final class Lamplighter {
    private Lamplighter() {}
    private record Job(ServerLevel level, Isle isle, ChunkPos at) {}
    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>(); private static final int PER_TICK = 8;
    /** Lamps taken away since the server started, and a switch for the test that first wants to see them. */
    public static int taken; public static boolean on = true;

    /** Which chunks are done, by island. Only islands that have such lamps are in it. */
    public static final class Book extends SavedData {
        private final Map<String, LongOpenHashSet> done = new HashMap<>();
        boolean has(String isle, long chunk) { LongOpenHashSet d = done.get(isle); return d != null && d.contains(chunk); }
        static Book of(ServerLevel l) { return l.getDataStorage().computeIfAbsent(new Factory<>(Book::new, Book::load, null), "endlessocean_lamps"); }
        static Book load(CompoundTag t, HolderLookup.Provider r) { Book b = new Book(); for (String k : t.getAllKeys()) b.done.put(k, new LongOpenHashSet(t.getLongArray(k))); return b; }
        @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider r) { done.forEach((k, v) -> t.put(k, new LongArrayTag(v.toLongArray()))); return t; }
    }

    @SubscribeEvent public static void loaded(ChunkEvent.Load e) { if (on && e.getLevel() instanceof ServerLevel l) look(l, e.getChunk().getPos()); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { JOBS.clear(); taken = 0; }
    /** Puts a chunk on the list when a drawn island covers it. */
    public static void look(ServerLevel l, ChunkPos p) { Atlas a = Isles.of(l); if (a == null) return; int x = p.getMiddleBlockX(), z = p.getMiddleBlockZ(); for (Isle i : a.near(x, z, 640)) if (i.drawn() && Math.abs(i.x - x) <= i.size() / 2 + 8 && Math.abs(i.z - z) <= i.size() / 2 + 8) JOBS.add(new Job(l, i, p)); }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post e) {
        if (JOBS.isEmpty() || !(e.getLevel() instanceof ServerLevel l)) return;
        for (int n = Math.min(PER_TICK, JOBS.size()); n > 0; n--) { Job j = JOBS.poll(); if (j.level != l || !run(j)) JOBS.add(j); }
    }
    /** False when it has to wait: for the drawing, which is read on another thread, or for the chunks beside this one. */
    private static boolean run(Job j) {
        ServerLevel l = j.level; if (!l.hasChunk(j.at.x, j.at.z)) return true; // it comes again with the next load
        Baked b = j.isle.peek(); if (b == null) { j.isle.prepare(); return false; } int[][] all = b.loose(); if (all.length == 0) return true; Book book = Book.of(l); long here = j.at.toLong(); if (book.has(j.isle.id() + MIXED, here)) return true; boolean again = book.has(j.isle.id(), here); // beta 5.3 has been here and took the lamps that hang alone
        List<BlockPos[]> mine = new ArrayList<>(); for (int[] q : all) { BlockPos f = at(j.isle, b, q[0]); if (f.getX() >> 4 != j.at.x || f.getZ() >> 4 != j.at.z) continue; BlockPos[] p = new BlockPos[q.length]; for (int i = 0; i < p.length; i++) p[i] = at(j.isle, b, q[i]); mine.add(p); }
        for (BlockPos[] p : mine) for (BlockPos q : p) for (Direction d : Direction.Plane.HORIZONTAL) if (!l.hasChunk(q.getX() + d.getStepX() >> 4, q.getZ() + d.getStepZ() >> 4)) return l.getChunkSource().getChunkNow(j.at.x, j.at.z) == null;
        for (BlockPos[] p : mine) if (!again || mixed(j.isle, b, p)) clear(l, j.isle, b, p); if (!mine.isEmpty()) { book.done.computeIfAbsent(j.isle.id() + MIXED, k -> new LongOpenHashSet()).add(here); book.setDirty(); } return true;
    }
    private static final String MIXED = "+";
    /** A lamp together with something that is none: beta 5.3 left these. */
    private static boolean mixed(Isle i, Baked b, BlockPos[] p) { for (BlockPos q : p) { BlockState s = drawn(i, b, q); if (s != null && !lamp(s)) return true; } return false; }
    private static BlockPos at(Isle i, Baked b, int q) { int c = q / b.ny; return new BlockPos(i.x - b.nx / 2 + c % b.nx, i.level() - b.sea + q % b.ny, i.z - b.nz / 2 + c / b.nx); }
    private static BlockState drawn(Isle i, Baked b, BlockPos p) { return IslePlacer.drawn(b, b.col(p.getX() - i.x, p.getZ() - i.z), p.getY() - i.level() + b.sea); }

    /** Up to this many blocks a body is a lamp with its holder, or a lamp with the bit of a fungus it grew on, and goes as a whole. */
    private static final int SMALL = 12;
    private static void clear(ServerLevel l, Isle isle, Baked b, BlockPos[] body) {
        boolean all = body.length <= SMALL; Set<BlockPos> ours = new HashSet<>(); for (BlockPos p : body) { BlockState s = l.getBlockState(p); if (s.hasBlockEntity() && !(s.getBlock() instanceof CampfireBlock)) return; if ((all || lamp(s)) && s == drawn(isle, b, p)) ours.add(p); }
        for (BlockPos p : ours) for (Direction d : Direction.values()) { BlockPos n = p.relative(d); if (!ours.contains(n) && holds(l.getBlockState(n), n, isle, b)) return; }
        for (BlockPos p : ours) { boolean wet = false; for (Direction d : Direction.values()) wet |= d != Direction.DOWN && l.getFluidState(p.relative(d)).isSource() && p.getY() < isle.level(); l.setBlock(p, wet ? isle.sea.fluid() == Mat.LAVA ? Blocks.LAVA.defaultBlockState() : Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); taken++; }
    }
    /** Blocks our designs light an island with. */
    public static boolean lamp(BlockState s) {
        Block k = s.getBlock(); return k == Blocks.GLOWSTONE || k == Blocks.SEA_LANTERN || k == Blocks.SHROOMLIGHT || k == Blocks.OCHRE_FROGLIGHT || k == Blocks.VERDANT_FROGLIGHT || k == Blocks.PEARLESCENT_FROGLIGHT || k == Blocks.AMETHYST_BLOCK || k instanceof LanternBlock || k instanceof BaseTorchBlock || k == Blocks.JACK_O_LANTERN || k instanceof CampfireBlock || k instanceof BaseFireBlock || k == Blocks.END_ROD || k instanceof CandleBlock || k == Blocks.REDSTONE_LAMP;
    }
    /** Whether a neighbour is something a lamp can hang on. Air, water, plants, the leaves of trees and snow are not; anything else is, and so is every leaf a player set. */
    public static boolean loose(BlockState n) { Block k = n.getBlock(); return n.isAir() || k instanceof LiquidBlock || k instanceof BubbleColumnBlock || k instanceof BushBlock || k instanceof GrowingPlantBlock || k instanceof VineBlock || k instanceof SnowLayerBlock || k instanceof MultifaceBlock || k instanceof LeavesBlock && !n.getValue(LeavesBlock.PERSISTENT); }
    private static boolean holds(BlockState n, BlockPos p, Isle i, Baked b) { return !loose(n) && !(n.getBlock() instanceof LeavesBlock && n == drawn(i, b, p)); }
    /** For the tests: a lamp with nothing beside it but air, plants and more of its kind. */
    public static boolean hangs(ServerLevel l, BlockPos p) {
        if (!lamp(l.getBlockState(p))) return false; ArrayDeque<BlockPos> q = new ArrayDeque<>(List.of(p)); Set<BlockPos> seen = new HashSet<>(q);
        while (!q.isEmpty()) { BlockPos a = q.poll(); if (seen.size() > 40) return false; for (Direction d : Direction.values()) { BlockPos n = a.relative(d); if (seen.contains(n)) continue; BlockState s = l.getBlockState(n); if (lamp(s)) { seen.add(n); q.add(n); } else if (!loose(s) && !(s.getBlock() instanceof LeavesBlock)) return false; } } return true;
    }
}
