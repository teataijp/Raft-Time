package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.ship.*;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;

import java.util.*;

/** Where feet fit on one ship, in its own blocks, and the ways between those places. */
final class Deck {
    final long made; private final LongOpenHashSet cells = new LongOpenHashSet(); final List<BlockPos> main = new ArrayList<>(); private final List<BlockPos> rest = new ArrayList<>();

    Deck(ServerLevel l, Vessel v) {
        made = l.getGameTime(); List<BlockPos> all = Crew.deck(l, v, v.at, 6000); for (BlockPos p : all) cells.add(p.asLong());
        // the largest stretch that hangs together is the deck proper; mast tops and flooded corners are not
        LongOpenHashSet seen = new LongOpenHashSet(); LongOpenHashSet best = new LongOpenHashSet();
        for (BlockPos p : all) { if (seen.contains(p.asLong())) continue; LongOpenHashSet part = new LongOpenHashSet(); LongArrayFIFOQueue q = new LongArrayFIFOQueue(); part.add(p.asLong()); q.enqueue(p.asLong()); while (!q.isEmpty()) for (long n : around(q.dequeueLong())) if (part.add(n)) q.enqueue(n); seen.addAll(part); if (part.size() > best.size()) best = part; }
        for (BlockPos p : all) (best.contains(p.asLong()) ? main : rest).add(p); posts(l, v);
    }
    /** A place worth standing at, and what one looks at from there. */
    record Post(BlockPos at, net.minecraft.world.phys.Vec3 view) {}
    final List<Post> posts = new ArrayList<>();
    /** Along the rail with a view of the sea, beside the guns and by the wheel. */
    private void posts(ServerLevel l, Vessel v) {
        LongOpenHashSet deck = new LongOpenHashSet(); for (BlockPos p : main) deck.add(p.asLong());
        for (BlockPos p : main) for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = p.relative(d), m = n.relative(d); if (deck.contains(n.asLong()) || deck.contains(m.asLong()) || l.getBlockState(n.above()).isCollisionShapeFullBlock(l, n.above()) || l.getBlockState(m.above()).blocksMotion()) continue;
            posts.add(new Post(p, p.getBottomCenter().add(d.getStepX() * 24, 0.4, d.getStepZ() * 24))); break;
        }
        List<BlockPos> gear = new ArrayList<>(v.weapons); for (BlockPos p : main) for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 1, 1))) if (l.getBlockState(q).getBlock() instanceof com.raftime.endlessocean.block.ShipWheelBlock && !gear.contains(q)) gear.add(q.immutable());
        for (BlockPos g : gear) { BlockPos at = near(main, g, 2.5, Set.of()); if (at != null) for (int i = 0; i < 3; i++) posts.add(new Post(at, g.getCenter())); }
    }
    boolean has(BlockPos p) { return cells.contains(p.asLong()); }
    private long[] around(long at) {
        long[] out = new long[4]; int n = 0; int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
        for (Direction d : Direction.Plane.HORIZONTAL) for (int h : new int[]{0, 1, -1}) { long k = BlockPos.asLong(x + d.getStepX(), y + h, z + d.getStepZ()); if (cells.contains(k)) { out[n++] = k; break; } }
        return n == 4 ? out : Arrays.copyOf(out, n);
    }
    /** The place to stand closest to a block, on the open deck if that is within reach. Null when there is none. */
    BlockPos near(BlockPos p, double reach, Set<BlockPos> taken) { BlockPos a = near(main, p, reach, taken); return a != null ? a : near(rest, p, reach, taken); }
    private static BlockPos near(List<BlockPos> in, BlockPos p, double reach, Set<BlockPos> taken) { BlockPos best = null; double bd = reach * reach; for (BlockPos q : in) { double d = q.distSqr(p); if (d <= bd && !q.equals(p) && !taken.contains(q)) { bd = d; best = q; } } return best; }
    /** Steps from one place to another, without the first; null when there is no way on foot. */
    List<BlockPos> path(BlockPos from, BlockPos to) {
        if (!has(from)) { from = near(from, 2.5, Set.of()); if (from == null) return null; }
        if (from.equals(to)) return new ArrayList<>(List.of(to)); long goal = to.asLong(); Long2LongOpenHashMap back = new Long2LongOpenHashMap(); LongArrayFIFOQueue q = new LongArrayFIFOQueue(); q.enqueue(goal); back.put(goal, goal);
        while (!q.isEmpty()) {
            long c = q.dequeueLong(); if (c == from.asLong()) { List<BlockPos> out = new ArrayList<>(); while (c != goal) { c = back.get(c); out.add(BlockPos.of(c)); } return out; }
            for (long n : around(c)) if (!back.containsKey(n)) { back.put(n, c); q.enqueue(n); }
        }
        return null;
    }
}
