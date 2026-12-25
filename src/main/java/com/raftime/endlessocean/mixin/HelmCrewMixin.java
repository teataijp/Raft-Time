package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.client.HelmCamera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game draws nobody who stands in a piece of the world that is not built yet. A ship under way enters new ones all the time, and from above the helmsman would be seen to vanish. */
@Mixin(value = LevelRenderer.class, priority = 1500) // after Sodium, which replaces the method
public abstract class HelmCrewMixin {
    @Inject(method = "isSectionCompiled", at = @At("RETURN"), cancellable = true)
    private void eo$aboard(BlockPos pos, CallbackInfoReturnable<Boolean> c) { if (!c.getReturnValue() && HelmCamera.stands(pos)) c.setReturnValue(true); }
}
