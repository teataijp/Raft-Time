package com.raftime.endlessocean.block;

import com.mojang.serialization.MapCodec;
import com.raftime.endlessocean.Reg;
import net.minecraft.core.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** A five block mast. Every part opens or closes the cloth; the bottom part owns the state. */
public class SailBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final int HEIGHT = 5;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, HEIGHT - 1);
    public static final MapCodec<SailBlock> CODEC = simpleCodec(SailBlock::new);
    private static final VoxelShape MAST = Block.box(5, 0, 5, 11, 16, 11);

    public SailBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(PART, 0).setValue(FACING, Direction.NORTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, PART); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return MAST; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return s.getValue(PART) == 0 ? new SailBlockEntity(p, s) : null; }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        for (int i = 1; i < HEIGHT; i++) if (!c.getLevel().getBlockState(c.getClickedPos().above(i)).canBeReplaced(c)) return null;
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity who, ItemStack stack) {
        for (int i = 1; i < HEIGHT; i++) level.setBlock(pos.above(i), s.setValue(PART, i), 3);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos.below(s.getValue(PART))) instanceof SailBlockEntity be) be.setOpen(!be.isOpen());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!s.is(next.getBlock())) {
            int part = s.getValue(PART);
            for (int i = 0; i < HEIGHT; i++) {
                if (i == part) continue;
                BlockPos q = pos.above(i - part);
                BlockState o = level.getBlockState(q);
                if (o.is(this) && o.getValue(PART) == i) level.setBlock(q, Blocks.AIR.defaultBlockState(), 35);
            }
        }
        super.onRemove(s, level, pos, next, moved);
    }
}
