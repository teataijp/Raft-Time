package com.raftime.endlessocean.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.shapes.*;

/** Hangs off an exterior edge. FACING points back at the hull it is mounted on. */
public class RudderBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<RudderBlock> CODEC = simpleCodec(RudderBlock::new);
    private static final VoxelShape Z = Block.box(6, 0, 1, 10, 16, 15), X = Block.box(1, 0, 6, 15, 16, 10);
    public RudderBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return s.getValue(FACING).getAxis() == Direction.Axis.Z ? Z : X; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new RudderBlockEntity(p, s); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction want = c.getClickedFace().getAxis().isHorizontal() ? c.getClickedFace().getOpposite() : c.getHorizontalDirection().getOpposite();
        BlockState s = defaultBlockState().setValue(FACING, want);
        if (s.canSurvive(c.getLevel(), c.getClickedPos())) return s;
        for (Direction d : Direction.Plane.HORIZONTAL) if (s.setValue(FACING, d).canSurvive(c.getLevel(), c.getClickedPos())) return s.setValue(FACING, d);
        if (!c.getLevel().isClientSide && c.getPlayer() != null) c.getPlayer().displayClientMessage(net.minecraft.network.chat.Component.translatable("endlessocean.place.no_edge"), true);
        return null;
    }

    /** Needs hull on one side and open space behind it. */
    @Override
    protected boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
        Direction f = s.getValue(FACING);
        return level.getBlockState(pos.relative(f)).blocksMotion() && !level.getBlockState(pos.relative(f.getOpposite())).blocksMotion();
    }
}
