package com.raftime.endlessocean.block;

import com.mojang.serialization.MapCodec;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;

/** The heart of the raft. Indestructible; its carved arrow decides which way is forward. */
public class RaftCoreBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<RaftCoreBlock> CODEC = simpleCodec(RaftCoreBlock::new);
    public RaftCoreBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(FACING, net.minecraft.core.Direction.NORTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new RaftCoreBlockEntity(p, s); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.NAME_TAG) && stack.has(DataComponents.CUSTOM_NAME)) {
            if (level instanceof ServerLevel sl && ShipControl.allowed(sl, pos, player) && Fleet.at(sl, pos) instanceof Vessel v && Fleet.rename(sl, v, stack.getHoverName().getString()) && !player.hasInfiniteMaterials()) stack.shrink(1);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, s, level, pos, player, hand, hit);
    }

    /** Crouch and click with an empty hand to take a bare raft back out of the water. */
    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (player instanceof net.minecraft.server.level.ServerPlayer p && Fleet.at(p.serverLevel(), pos) instanceof Vessel v && ShipControl.allowed(p.serverLevel(), pos, p) && !Shipyard.packUp(p.serverLevel(), v, p)) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("endlessocean.core.too_big"), true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
