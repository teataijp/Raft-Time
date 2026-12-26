package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.raftime.endlessocean.boss.Guardian;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A black animal under a black sky would be a rumour: the guardian of the End temple carries a little light of its own. */
@Mixin(EntityRenderer.class)
public abstract class GuardianLightMixin {
    @ModifyReturnValue(method = "getBlockLightLevel", at = @At("RETURN")) private int eo$pale(int light, Entity e) { return light < 9 && Guardian.is(e) ? 9 : light; }
}
