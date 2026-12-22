package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.session.AdventureData;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Reacts to block changes on vessels: caches parts, and drops whatever is no longer connected to the core. */
public final class ShipStructure {
    private static final LongOpenHashSet REMOVED = new LongOpenHashSet();
    private static boolean partsDirty = true;
    public static final List<BlockPos> SAILS = new ArrayList<>(), RUDDERS = new ArrayList<>(), WINCHES = new ArrayList<>(), WEAPONS = new ArrayList<>(), NETS = new ArrayList<>();
    private static final int[][] LINKS = new int[18][];

    static {
        int n = 0;
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            int a = Math.abs(x) + Math.abs(y) + Math.abs(z);
            if (a == 1 || a == 2) LINKS[n++] = new int[]{x, y, z};
        }
    }

    private ShipStructure() {}
    public static void clear() { REMOVED.clear(); partsDirty = true; SAILS.clear(); RUDDERS.clear(); WINCHES.clear(); WEAPONS.clear(); NETS.clear(); }
    public static void markParts() { partsDirty = true; }

    /** Called from the plot whenever any block of any vessel changes. */
    public static void changed(SubLevel sub, BlockPos pos, BlockState state) {
        Ships.invalidate(sub);
        // Sable restores saved ships while the server is still creating its worlds; nothing has changed yet at that point
        if (!(sub.getLevel() instanceof ServerLevel level) || level.getServer().overworld() == null) return;
        AdventureData d = AdventureData.get(level.getServer());
        // broken by hand: also clear the cracks, or the next block placed here would seem damaged
        if (state.isAir() && d.damage.containsKey(pos.asLong())) { d.damage.remove(pos.asLong()); d.setDirty(); ShipDurability.crack(level, pos, -1); }
        if (sub.getUniqueId() == null || !sub.getUniqueId().equals(d.shipId)) return;
        partsDirty = true;
        if (state.isAir()) REMOVED.add(pos.asLong());
    }

    public static void tick(ServerLevel level, AdventureData d, SubLevel ship) {
        // whatever another mod does to it, the core is the ship's identity and always comes back
        if (level.hasChunk(d.corePos.getX() >> 4, d.corePos.getZ() >> 4) && !level.getBlockState(d.corePos).is(Reg.RAFT_CORE.get())) {
            level.setBlock(d.corePos, Reg.RAFT_CORE.get().defaultBlockState(), 3);
            if (level.getBlockEntity(d.corePos) instanceof RaftCoreBlockEntity be && !d.shipName.isEmpty()) { be.name = d.shipName; be.sync(); }
        }
        if (!REMOVED.isEmpty()) {
            long[] gone = REMOVED.toLongArray();
            REMOVED.clear();
            split(level, d, gone);
        }
        if (partsDirty) { partsDirty = false; scan(ship); }
    }

    private static void scan(SubLevel ship) {
        SAILS.clear(); RUDDERS.clear(); WINCHES.clear(); WEAPONS.clear(); NETS.clear();
        for (PlotChunkHolder c : ship.getPlot().getLoadedChunks()) {
            c.getChunk().findBlocks(s -> s.getBlock() instanceof CollectionNetBlock, (p, s) -> NETS.add(p.immutable()));
            for (BlockEntity be : c.getChunk().getBlockEntities().values()) {
            if (be instanceof SailBlockEntity) SAILS.add(be.getBlockPos());
            else if (be instanceof RudderBlockEntity) RUDDERS.add(be.getBlockPos());
            else if (be instanceof AnchorWinchBlockEntity) WINCHES.add(be.getBlockPos());
            else if (be instanceof WeaponBlockEntity) WEAPONS.add(be.getBlockPos());
            }
        }
    }

    /** Keeps the piece holding the core and breaks everything else, so containers empty through their normal removal path once. */
    private static void split(ServerLevel level, AdventureData d, long[] gone) {
        LongArrayList seeds = new LongArrayList();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (long g : gone) {
            BlockPos p = BlockPos.of(g);
            if (!level.getBlockState(p).isAir()) continue;
            LongArrayList near = new LongArrayList();
            for (int[] o : LINKS) if (!level.getBlockState(m.set(p.getX() + o[0], p.getY() + o[1], p.getZ() + o[2])).isAir()) near.add(m.asLong());
            if (near.size() > 1 && !locallyJoined(near)) seeds.addAll(near);
            else if (near.size() == 1) seeds.addAll(near);
        }
        if (seeds.isEmpty()) return;
        LongOpenHashSet kept = flood(level, d.corePos.asLong(), null);
        LongOpenHashSet lost = new LongOpenHashSet();
        for (long s : seeds) if (!kept.contains(s) && !lost.contains(s)) lost.addAll(flood(level, s, kept));
        if (lost.isEmpty()) return;
        long[] order = lost.toLongArray();
        for (long l : order) {
            BlockPos p = BlockPos.of(l);
            if (!level.getBlockState(p).isAir()) level.destroyBlock(p, true);
        }
        // every drop above also reported a removal; those positions are already accounted for
        for (long l : order) REMOVED.remove(l);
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
