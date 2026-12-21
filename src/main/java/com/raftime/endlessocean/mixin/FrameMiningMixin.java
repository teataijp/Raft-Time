package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.Adventure;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets a diamond or better pickaxe lift End Portal Frames in the ocean preset, in about three seconds. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class FrameMiningMixin {
    @Shadow public abstract net.minecraft.world.level.block.Block getBlock();
    @Inject(method = "getDestroyProgress", at = @At("HEAD"), cancellable = true)
    private void eo$frame(Player p, BlockGetter g, BlockPos pos, CallbackInfoReturnable<Float> c) {
        if (getBlock() == Blocks.END_PORTAL_FRAME && Ocean.of(p.level()).active) c.setReturnValue(Adventure.canLiftFrame(p.getMainHandItem()) ? 1 / 60f : 0f);
    }
}
