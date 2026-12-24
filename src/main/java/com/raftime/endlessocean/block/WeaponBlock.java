package com.raftime.endlessocean.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.combat.WeaponKind;
import com.raftime.endlessocean.ship.ShipControl;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public class WeaponBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<WeaponBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(propertiesCodec(),
            com.mojang.serialization.Codec.STRING.xmap(WeaponKind::valueOf, WeaponKind::name).fieldOf("kind").forGetter(b -> b.kind)).apply(i, WeaponBlock::new));
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);
    public final WeaponKind kind;
    public WeaponBlock(Properties p, WeaponKind kind) { super(p); this.kind = kind; registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new WeaponBlockEntity(p, s); }

    @SuppressWarnings("unchecked")
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> t) {
        return t == Reg.WEAPON_BE.get() ? (BlockEntityTicker<T>) (BlockEntityTicker<WeaponBlockEntity>) (l, p, st, be) -> be.tick() : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && ShipControl.allowed(sp.serverLevel(), pos, sp) && !ShipControl.operate(sp, pos)) sp.displayClientMessage(Component.translatable("endlessocean.station.busy"), true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!s.is(next.getBlock()) && level instanceof ServerLevel sl) ShipControl.vacate(sl, pos);
        if (!s.is(next.getBlock()) && level.getBlockEntity(pos) instanceof WeaponBlockEntity be && !be.loaded.isEmpty()) {
            Block.popResource(level, pos, be.loaded.copy());
            be.loaded = net.minecraft.world.item.ItemStack.EMPTY;
        }
        super.onRemove(s, level, pos, next, moved);
    }
}
