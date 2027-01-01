package com.raftime.endlessocean.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.common.IShearable;

/** A golden tuft for dry islands; the game tints its own short grass by the place. It also stands on sand, and bone meal does not wake it. */
public class DryGrassBlock extends BushBlock implements IShearable {
    private static final MapCodec<DryGrassBlock> CODEC = simpleCodec(DryGrassBlock::new); private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 13, 14);
    public DryGrassBlock(Properties p) { super(p); }
    public static Properties tuft() { return Properties.of().mapColor(MapColor.COLOR_YELLOW).replaceable().noCollission().instabreak().sound(SoundType.GRASS).offsetType(OffsetType.XYZ).ignitedByLava().pushReaction(PushReaction.DESTROY); }
    @Override protected MapCodec<? extends BushBlock> codec() { return CODEC; }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override protected boolean mayPlaceOn(BlockState s, BlockGetter l, BlockPos p) { return s.is(BlockTags.DEAD_BUSH_MAY_PLACE_ON) || super.mayPlaceOn(s, l, p); }
    @Override public int getFlammability(BlockState s, BlockGetter l, BlockPos p, Direction d) { return 100; }
    @Override public int getFireSpreadSpeed(BlockState s, BlockGetter l, BlockPos p, Direction d) { return 60; }
}
