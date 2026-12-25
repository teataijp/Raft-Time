package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.grapple.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A player on a hook's rope is moved by it instead of by walking and air friction. Applied before Sable's own changes, so that its handling of hulls still follows. */
@Mixin(value = LivingEntity.class, priority = 900)
public abstract class GrappleMixin {
    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void eo$swing(Vec3 input, CallbackInfo ci) { Rider r = Grapple.of((LivingEntity) (Object) this); if (r != null && r.travel()) ci.cancel(); }
}
