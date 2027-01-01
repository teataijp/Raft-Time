package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.session.Home;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Asked before the bed is: an anchor in the Nether keeps its charge, and nobody is told that their bed is missing. Not required: should another mod have rewritten this place, the bed counts and the game starts. */
@Mixin(ServerPlayer.class)
public abstract class RespawnPlaceMixin {
    @Inject(method = "findRespawnPositionAndUseSpawnBlock", at = @At("HEAD"), cancellable = true, require = 0)
    private void eo$aboard(boolean keep, DimensionTransition.PostDimensionTransition after, CallbackInfoReturnable<DimensionTransition> ci) { DimensionTransition t = Home.place((ServerPlayer) (Object) this); if (t != null) ci.setReturnValue(t); }
}
