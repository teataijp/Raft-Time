package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.client.CrewPoses;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before armour and sleeves copy the arms, so they follow too. */
@Mixin(HumanoidModel.class)
public abstract class CrewPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void eo$work(LivingEntity e, float a, float b, float c, float d, float f, CallbackInfo ci) {
        // vanilla poses the bare first person arm with all zeroes; that one stays as it is
        if (a != 0 || b != 0 || c != 0 || d != 0 || f != 0) CrewPoses.pose((HumanoidModel<?>) (Object) this, e);
    }
}
