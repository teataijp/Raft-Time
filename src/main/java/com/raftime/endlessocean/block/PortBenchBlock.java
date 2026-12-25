package com.raftime.endlessocean.block;

import com.mojang.serialization.MapCodec;
import com.raftime.endlessocean.net.PortNet;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

import java.util.*;

/** A slanted writing desk with a chart unrolled on it. FACING is the side one writes from. What it does is in ship.Port. */
public class PortBenchBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<PortBenchBlock> CODEC = simpleCodec(PortBenchBlock::new);
    /** Facing south, front to back: the top climbs in steps under the slope of the board. */
    private static final double[][] PARTS = {{1, 0, 1, 3, 10, 3}, {13, 0, 1, 15, 10, 3}, {1, 0, 12, 3, 9, 14}, {13, 0, 12, 15, 9, 14}, {1, 3, 1, 15, 5, 14}, {0, 8, 11.5, 16, 11.5, 15.5}, {0, 8, 8, 16, 13, 11.5}, {0, 8, 4.5, 16, 14.5, 8}, {0, 8, 1, 16, 16, 4.5}};
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);
    static {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape s = Shapes.empty();
            for (double[] p : PARTS) s = Shapes.or(s, switch (d) { case NORTH -> Block.box(16 - p[3], p[1], 16 - p[5], 16 - p[0], p[4], 16 - p[2]); case WEST -> Block.box(16 - p[5], p[1], p[0], 16 - p[2], p[4], p[3]); case EAST -> Block.box(p[2], p[1], 16 - p[3], p[5], p[4], 16 - p[0]); default -> Block.box(p[0], p[1], p[2], p[3], p[4], p[5]); });
            SHAPES.put(d, s.optimize());
        }
    }
    public PortBenchBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPES.get(s.getValue(FACING)); }
    @Override protected boolean isPathfindable(BlockState s, PathComputationType t) { return false; }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) { level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 0.9f); PortNet.show(p, pos, true); }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
