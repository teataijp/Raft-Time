package com.raftime.endlessocean.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.raftime.endlessocean.client.HelmCamera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game swings the whole picture with the player's steps, in third person as well, and takes a ship's way for walking. */
@Mixin(GameRenderer.class)
public abstract class HelmBobMixin {
    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void eo$noSteps(PoseStack ps, float pt, CallbackInfo ci) { if (HelmCamera.steady(false)) ci.cancel(); }
    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void eo$noJolt(PoseStack ps, float pt, CallbackInfo ci) { if (HelmCamera.steady(true)) ci.cancel(); }
}
