package com.raftime.endlessocean.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ItemInHandRenderer.class)
public interface HandAccess {
    @Invoker("renderPlayerArm") void eo$arm(PoseStack ps, MultiBufferSource b, int light, float equip, float swing, HumanoidArm side);
}
