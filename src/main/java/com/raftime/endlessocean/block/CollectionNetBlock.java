package com.raftime.endlessocean.block;

import com.mojang.serialization.MapCodec;
import com.raftime.endlessocean.entity.*;
import net.minecraft.core.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/**
 * Dragged through the water by a ship under way it slowly gathers fish, kelp and driftwood, and keeps a crate that touches it beside the ship.
 * A click takes the catch, or opens the crate when there is none; crouching casts the crate off.
 */
public class CollectionNetBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<CollectionNetBlock> CODEC = simpleCodec(CollectionNetBlock::new);
    private static final VoxelShape Z = Block.box(0, 0, 7, 16, 16, 9), X = Block.box(7, 0, 0, 9, 16, 16);
    public CollectionNetBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return s.getValue(FACING).getAxis() == Direction.Axis.Z ? Z : X; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new CollectionNetBlockEntity(p, s); }
    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        FloatingEntity held = FloatingEntity.heldBy(level, pos); boolean full = level.getBlockEntity(pos) instanceof CollectionNetBlockEntity n && !n.isEmpty();
        if (held == null && !full) return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (held != null && player.isShiftKeyDown()) held.castOff();
            else if (full) { if (((CollectionNetBlockEntity) level.getBlockEntity(pos)).handOver(player)) level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4f, 1); }
            else if (held instanceof FloatingCrate c) c.open(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!s.is(next.getBlock()) && level.getBlockEntity(pos) instanceof CollectionNetBlockEntity n) { Containers.dropContents(level, pos, n); n.clearContent(); }
        super.onRemove(s, level, pos, next, moved);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }
}
