package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.raftime.endlessocean.client.HelmCamera;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Sixty blocks up nothing of the ship would be heard any more, so the ears do not fly along all the way. They still turn with the camera. */
@Mixin(SoundEngine.class)
public abstract class HelmEarMixin {
    @ModifyExpressionValue(method = "updateSource", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getPosition()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 eo$near(Vec3 camera) { return HelmCamera.ear(camera); }
}
