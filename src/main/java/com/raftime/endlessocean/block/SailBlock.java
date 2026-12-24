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

/** A mast of one of four heights. Every part opens or closes the cloth; the bottom part owns the state. */
public class SailBlock extends HorizontalDirectionalBlock implements EntityBlock {
    /** Blocks high, pull (a small sail is 1), and half the width of the mast in sixteenths. */
    public enum Size { SMALL(5, 1, 3), MEDIUM(9, 3.5, 4), LARGE(14, 9, 5), GRAND(20, 20, 6);
        public final int height; public final double power; final int thick;
        Size(int height, double power, int thick) { this.height = height; this.power = power; this.thick = thick; } }
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 19);
    public static final MapCodec<SailBlock> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(i -> i.group(propertiesCodec(), com.mojang.serialization.Codec.STRING.xmap(Size::valueOf, Size::name).fieldOf("size").forGetter(b -> b.size)).apply(i, SailBlock::new));
    public final Size size; private final VoxelShape mast;

    public SailBlock(Properties p, Size size) { super(p); this.size = size; mast = Block.box(8 - size.thick, 0, 8 - size.thick, 8 + size.thick, 16, 8 + size.thick); registerDefaultState(defaultBlockState().setValue(PART, 0).setValue(FACING, Direction.NORTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, PART); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return mast; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return s.getValue(PART) == 0 ? new SailBlockEntity(p, s) : null; }

    @SuppressWarnings("unchecked")
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> t) { return level.isClientSide && t == Reg.SAIL_BE.get() ? (BlockEntityTicker<T>) (BlockEntityTicker<SailBlockEntity>) (l, p, st, be) -> be.clientTick() : null; }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        for (int i = 1; i < size.height; i++) if (!c.getLevel().getBlockState(c.getClickedPos().above(i)).canBeReplaced(c)) { if (!c.getLevel().isClientSide && c.getPlayer() != null) c.getPlayer().displayClientMessage(net.minecraft.network.chat.Component.translatable("endlessocean.place.no_height", size.height), true); return null; }
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity who, ItemStack stack) {
        for (int i = 1; i < size.height; i++) level.setBlock(pos.above(i), s.setValue(PART, i), 3);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof net.minecraft.server.level.ServerLevel sl && !com.raftime.endlessocean.ship.ShipControl.allowed(sl, pos, player)) return InteractionResult.CONSUME;
        if (!level.isClientSide && level.getBlockEntity(pos.below(s.getValue(PART))) instanceof SailBlockEntity be) be.setOpen(!be.isOpen());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!s.is(next.getBlock())) {
            int part = s.getValue(PART);
            for (int i = 0; i < size.height; i++) {
                if (i == part) continue;
                BlockPos q = pos.above(i - part);
                BlockState o = level.getBlockState(q);
                if (o.is(this) && o.getValue(PART) == i) level.setBlock(q, Blocks.AIR.defaultBlockState(), 35);
            }
        }
        super.onRemove(s, level, pos, next, moved);
    }
}
