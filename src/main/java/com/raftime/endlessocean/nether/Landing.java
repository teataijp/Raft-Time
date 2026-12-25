package com.raftime.endlessocean.nether;

import net.minecraft.BlockUtil;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/** Where a new portal comes out in the lava ocean: on firm level ground close by, or on an obsidian quay of its own. Never further than sixteen blocks away, or the way back would lead elsewhere. */
public final class Landing {
    private Landing() {}
    private static final int REACH = 14, HALF = 4;

    public static Optional<BlockUtil.FoundRectangle> open(ServerLevel l, BlockPos want, Direction.Axis axis) {
        Direction d = Direction.get(Direction.AxisDirection.POSITIVE, axis); BlockPos best = null; double score = 1e9;
        for (int x = -REACH; x <= REACH; x++) for (int z = -REACH; z <= REACH; z++) {
            for (int y = NetherSea.SEA + 40; y >= NetherSea.SEA; y--) { BlockPos p = new BlockPos(want.getX() + x, y, want.getZ() + z); if (!firm(l, p.below()) || !clear(l, p)) continue; double s = x * x + z * z + (y - NetherSea.SEA) * .5; if (s < score && good(l, p, d)) { best = p; score = s; } break; }
        }
        BlockPos at = best != null ? best : quay(l, want, d); frame(l, at, d, axis); return Optional.of(new BlockUtil.FoundRectangle(at.immutable(), 2, 3));
    }
    private static boolean firm(ServerLevel l, BlockPos p) { BlockState s = l.getBlockState(p); return s.isFaceSturdy(l, p, Direction.UP) && !s.is(Blocks.MAGMA_BLOCK); }
    private static boolean clear(ServerLevel l, BlockPos p) { BlockState s = l.getBlockState(p); return s.canBeReplaced() && s.getFluidState().isEmpty() && !s.is(net.minecraft.tags.BlockTags.FIRE) && l.getWorldBorder().isWithinBounds(p); }
    /** Room for the frame, and a step to either side of it that is neither a drop nor a wall. */
    private static boolean good(ServerLevel l, BlockPos p, Direction d) {
        Direction s = d.getClockWise(); BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int a = -1; a <= 2; a++) for (int b = -2; b <= 2; b++) { q.setWithOffset(p, d.getStepX() * a + s.getStepX() * b, -1, d.getStepZ() * a + s.getStepZ() * b); if (!firm(l, q)) return false; for (int y = 0; y < 4; y++) { q.move(Direction.UP); if (!clear(l, q)) return false; } }
        return true;
    }

    /** A square of obsidian on blackstone piles, with a rail, lamps, and two open sides for a ship or a boat. */
    private static BlockPos quay(ServerLevel l, BlockPos want, Direction d) {
        BlockPos c = new BlockPos(want.getX(), NetherSea.SEA, want.getZ()); Direction s = d.getClockWise(); BlockState deck = Blocks.OBSIDIAN.defaultBlockState(), pile = Blocks.POLISHED_BLACKSTONE.defaultBlockState(), rail = Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (int a = -HALF; a <= HALF + 1; a++) for (int b = -HALF; b <= HALF; b++) {
            BlockPos p = c.relative(d, a).relative(s, b); boolean ea = a == -HALF || a == HALF + 1, eb = Math.abs(b) == HALF, corner = ea && eb;
            for (int y = 1; y <= 6; y++) l.setBlock(p.above(y), air, 2); l.setBlock(p, deck, 2); l.setBlock(p.below(), deck, 2);
            if (corner) { for (int y = 2; y < 24; y++) { BlockPos q = p.below(y); if (q.getY() < 2 || l.getBlockState(q).isFaceSturdy(l, q, Direction.UP)) break; l.setBlock(q, pile, 2); } l.setBlock(p.above(), pile, 2); l.setBlock(p.above(2), Blocks.LANTERN.defaultBlockState(), 2); }
            else if (ea) l.setBlock(p.above(), rail, 3);
        }
        return c.above();
    }
    private static void frame(ServerLevel l, BlockPos p, Direction d, Direction.Axis axis) {
        BlockState o = Blocks.OBSIDIAN.defaultBlockState(), portal = Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, axis);
        for (int a = -1; a <= 2; a++) for (int y = -1; y <= 3; y++) if (a == -1 || a == 2 || y == -1 || y == 3) l.setBlock(p.relative(d, a).above(y), o, 3);
        for (int a = 0; a < 2; a++) for (int y = 0; y < 3; y++) l.setBlock(p.relative(d, a).above(y), portal, 18);
    }
}
