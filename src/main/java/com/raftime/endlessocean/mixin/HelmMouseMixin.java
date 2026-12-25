package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.client.HelmCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** In the bird's-eye view the mouse turns the camera round the ship and leaves the helmsman's head alone. That body is drawn at any distance the view may have. */
@Mixin(Entity.class)
public abstract class HelmMouseMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void eo$orbit(double yaw, double pitch, CallbackInfo ci) { if ((Object) this == Minecraft.getInstance().player && HelmCamera.turn(yaw * 0.15, pitch * 0.15)) ci.cancel(); }
    @Inject(method = "shouldRenderAtSqrDistance", at = @At("HEAD"), cancellable = true)
    private void eo$seen(double distance, CallbackInfoReturnable<Boolean> c) { if ((Object) this == Minecraft.getInstance().player && HelmCamera.active()) c.setReturnValue(true); }
}
