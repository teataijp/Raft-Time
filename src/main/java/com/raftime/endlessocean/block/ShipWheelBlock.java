package com.raftime.endlessocean.block;

import com.mojang.serialization.MapCodec;
import com.raftime.endlessocean.session.AdventureData;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public class ShipWheelBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<ShipWheelBlock> CODEC = simpleCodec(ShipWheelBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(3, 0, 3, 13, 4, 13), Block.box(5, 4, 5, 11, 16, 11));
    public ShipWheelBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new PartBlockEntity(p, s); }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            SubLevel ship = Ships.containing(level, pos);
            if (ship == null || !ship.getUniqueId().equals(AdventureData.get(sp.server).shipId)) sp.displayClientMessage(Component.translatable("endlessocean.wheel.no_ship"), true);
            else if (!ShipControl.operate(sp, pos)) sp.displayClientMessage(Component.translatable("endlessocean.station.busy"), true);
            else { var w = Ships.worldCenter(level, pos); level.playSound(null, w.x, w.y, w.z, com.raftime.endlessocean.Reg.SOUND_WHEEL.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.5f, 1f); }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!s.is(next.getBlock()) && level instanceof ServerLevel sl) ShipControl.vacate(sl, pos);
        super.onRemove(s, level, pos, next, moved);
    }
}
