package com.raftime.endlessocean.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.*;

/** A mirror on a pivot, in one of eight poses. The trial it belongs to turns it (temple/Prism); by itself it does nothing and drops nothing. */
public class MirrorBlock extends Block {
    public static final IntegerProperty POSE = IntegerProperty.create("pose", 0, 7); private static final VoxelShape S = Block.box(2, 0, 2, 14, 16, 14);
    public MirrorBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(POSE, 0)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(POSE); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return S; }
    @Override protected BlockState rotate(BlockState s, Rotation r) { return s.setValue(POSE, Math.floorMod(s.getValue(POSE) + switch (r) { case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> 4; default -> 0; }, 8)); }
}
