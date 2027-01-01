package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.*;
import dev.ryanhcode.sable.sublevel.*;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Reacts to block changes on vessels: caches parts, finds holes, and drops whatever is no longer connected to the core. */
public final class ShipStructure {
    private static final int[][] LINKS = new int[18][];

    static {
        int n = 0;
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            int a = Math.abs(x) + Math.abs(y) + Math.abs(z);
            if (a == 1 || a == 2) LINKS[n++] = new int[]{x, y, z};
        }
    }

    private ShipStructure() {}

    /** Called from the plot whenever any block of any structure changes. */
    public static void changed(SubLevel sub, BlockPos pos, BlockState state) {
        Ships.invalidate(sub);
        Vessel v = Fleet.of(sub); if (v == null) return;
        ServerLevel level = (ServerLevel) sub.getLevel(); if (Graves.is(v, pos) || Graves.placing(v, pos, state)) { v.partsDirty = true; return; }
        // broken by hand: also clear the cracks, or the next block placed here would seem damaged
        if (state.isAir() && v.damage.containsKey(pos.asLong())) { v.damage.remove(pos.asLong()); Fleet.of(level).setDirty(); ShipDurability.crack(level, pos, -1); }
        v.partsDirty = v.hullChanged = true;
        if (state.isAir()) v.removed.add(pos.asLong()); else v.lost = Math.max(0, v.lost - Motion.BLOCK);
    }

    static void tick(ServerLevel level, Vessel v, ServerSubLevel ship) {
        // whatever another mod does to it, the core is the ship's identity and always comes back
        if (v.core != null && !level.getBlockState(v.core).is(Reg.RAFT_CORE.get()) && level.hasChunk(v.core.getX() >> 4, v.core.getZ() >> 4)) {
            level.setBlock(v.core, Reg.RAFT_CORE.get().defaultBlockState().setValue(RaftCoreBlock.FACING, v.facing), 3);
            if (level.getBlockEntity(v.core) instanceof RaftCoreBlockEntity be && !v.name.isEmpty()) { be.name = v.name; be.sync(); }
        }
        if (v.hullChanged) {
            v.hullChanged = false; long[] gone = v.removed.toLongArray(); v.removed.clear();
            if (gone.length > 0 && v.core != null) split(level, v, gone);
            Flooding.hullChanged(level, v, ship, gone);
        }
        if (v.partsDirty) { v.partsDirty = false; scan(v, ship); Graves.tidy(level, v); }
    }
    /** Finds sails, winches and the rest right now instead of on the next tick. */
    static void survey(Vessel v, ServerSubLevel ship) { v.partsDirty = false; scan(v, ship); }

    private static void scan(Vessel v, SubLevel ship) {
        for (List<BlockPos> l : List.of(v.sails, v.rudders, v.winches, v.weapons, v.nets, v.chests)) l.clear();
        for (PlotChunkHolder c : ship.getPlot().getLoadedChunks()) {
            c.getChunk().findBlocks(s -> s.getBlock() instanceof CollectionNetBlock, (p, s) -> v.nets.add(p.immutable()));
            for (BlockEntity be : c.getChunk().getBlockEntities().values()) {
                BlockPos p = be.getBlockPos().immutable();
                if (be instanceof SailBlockEntity) v.sails.add(p);
                else if (be instanceof RudderBlockEntity) v.rudders.add(p);
                else if (be instanceof AnchorWinchBlockEntity) v.winches.add(p);
                else if (be instanceof WeaponBlockEntity) v.weapons.add(p);
                else if (be instanceof Container && !(be instanceof CollectionNetBlockEntity)) v.chests.add(p);
            }
        }
    }

    /** Keeps the piece holding the core and breaks everything else, so containers empty through their normal removal path once. */
    private static void split(ServerLevel level, Vessel v, long[] gone) {
        LongArrayList seeds = new LongArrayList();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (long g : gone) {
            BlockPos p = BlockPos.of(g);
            if (!level.getBlockState(p).isAir()) continue;
            LongArrayList near = new LongArrayList();
            for (int[] o : LINKS) if (!level.getBlockState(m.set(p.getX() + o[0], p.getY() + o[1], p.getZ() + o[2])).isAir()) near.add(m.asLong());
            if (near.size() == 1 || near.size() > 1 && !locallyJoined(near)) seeds.addAll(near);
        }
        if (seeds.isEmpty()) return;
        LongOpenHashSet kept = flood(level, v.core.asLong(), null);
        LongOpenHashSet lost = new LongOpenHashSet();
        for (long s : seeds) if (!kept.contains(s) && !lost.contains(s)) lost.addAll(flood(level, s, kept));
        List<Graves.Stone> graves = Graves.rescue(level, v, lost);
        for (long l : lost.toLongArray()) v.chests.remove(BlockPos.of(l));
        for (long l : lost.toLongArray()) { BlockPos p = BlockPos.of(l); if (!level.getBlockState(p).isAir()) {
            // what lay in a chest of a pirate's piece that breaks off is found in those that are left
            if (v.kind == Vessel.Kind.GHOST && level.getBlockEntity(p) instanceof net.minecraft.world.RandomizableContainer c) { for (int i = 0; i < c.getContainerSize(); i++) { var s = c.removeItemNoUpdate(i); if (!s.isEmpty()) Crew.put(level, v, s); } }
            level.destroyBlock(p, v.kind != Vessel.Kind.GHOST);
        } }
        // every drop above also reported a removal; those positions are already accounted for
        for (long l : lost.toLongArray()) v.removed.remove(l);
        if (!graves.isEmpty()) Graves.rest(level, v, graves);
    }

    /** If the neighbours of a removed block still touch each other, the ship cannot have split there. */
    private static boolean locallyJoined(LongArrayList near) {
        LongOpenHashSet left = new LongOpenHashSet(near);
        LongArrayFIFOQueue q = new LongArrayFIFOQueue();
        q.enqueue(near.getLong(0)); left.remove(near.getLong(0));
        while (!q.isEmpty()) {
            BlockPos p = BlockPos.of(q.dequeueLong());
            for (int[] o : LINKS) { long k = BlockPos.asLong(p.getX() + o[0], p.getY() + o[1], p.getZ() + o[2]); if (left.remove(k)) q.enqueue(k); }
        }
        return left.isEmpty();
    }

    private static LongOpenHashSet flood(ServerLevel level, long start, LongOpenHashSet stop) {
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue q = new LongArrayFIFOQueue();
        seen.add(start); q.enqueue(start);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        while (!q.isEmpty()) {
            long c = q.dequeueLong();
            int cx = BlockPos.getX(c), cy = BlockPos.getY(c), cz = BlockPos.getZ(c);
            for (int[] o : LINKS) {
                m.set(cx + o[0], cy + o[1], cz + o[2]);
                long k = m.asLong();
                if (seen.contains(k) || stop != null && stop.contains(k) || level.getBlockState(m).isAir()) continue;
                seen.add(k); q.enqueue(k);
            }
        }
        return seen;
    }
}
