package com.raftime.endlessocean.block;

import com.mojang.serialization.MapCodec;
import com.raftime.endlessocean.entity.FloatingEntity;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.core.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

import java.util.List;

/** Gathers in whatever drifts past and holds it in plain view. Clicking the net itself takes everything out at once. */
public class CollectionNetBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<CollectionNetBlock> CODEC = simpleCodec(CollectionNetBlock::new);
    private static final VoxelShape Z = Block.box(0, 0, 7, 16, 16, 9), X = Block.box(7, 0, 0, 9, 16, 16);
    public CollectionNetBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return s.getValue(FACING).getAxis() == Direction.Axis.Z ? Z : X; }
    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Vec3 w = Ships.worldCenter(level, pos);
        List<FloatingEntity> held = level.getEntitiesOfClass(FloatingEntity.class, new AABB(w, w).inflate(2), e -> level.isClientSide ? e.isCaught() : pos.equals(e.netPos));
        if (held.isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide) for (FloatingEntity e : held) e.collect(player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }
}
