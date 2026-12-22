package com.raftime.endlessocean.block;

import com.mojang.serialization.MapCodec;
import com.raftime.endlessocean.session.AdventureData;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** FACING points outboard: the side the anchor hangs over. */
public class AnchorWinchBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<AnchorWinchBlock> CODEC = simpleCodec(AnchorWinchBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 13, 15);
    public AnchorWinchBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new AnchorWinchBlockEntity(p, s); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction look = c.getHorizontalDirection();
        // prefer the side with no floor beyond it, which is where an anchor can drop
        for (Direction d : new Direction[]{look, look.getClockWise(), look.getCounterClockWise(), look.getOpposite()})
            if (c.getLevel().getBlockState(c.getClickedPos().relative(d).below()).isAir()) return defaultBlockState().setValue(FACING, d);
        if (!c.getLevel().isClientSide && c.getPlayer() != null) c.getPlayer().displayClientMessage(net.minecraft.network.chat.Component.translatable("endlessocean.place.no_edge"), true);
        return null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl) {
            SubLevel ship = Ships.containing(level, pos);
            if (ship != null && ship.getUniqueId().equals(AdventureData.get(sl.getServer()).shipId)) ShipControl.toggleAnchor(sl, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
