package com.raftime.endlessocean.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.raftime.endlessocean.client.CrewPoses;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hands on the wheel hold nothing else. */
@Mixin(ItemInHandLayer.class)
public abstract class HeldItemMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"), cancellable = true)
    private void eo$free(PoseStack ps, MultiBufferSource b, int light, LivingEntity e, float a, float c, float d, float f, float g, float h, CallbackInfo ci) { if (CrewPoses.handsAt(e) != null) ci.cancel(); }
}
