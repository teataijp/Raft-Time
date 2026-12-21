package com.raftime.endlessocean.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.raftime.endlessocean.client.OceanRenderer;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The flat top layer of the sea is replaced by the moving surface. */
@Mixin(LiquidBlockRenderer.class)
public abstract class LiquidRendererMixin {
    @Inject(method = "tesselate", at = @At("HEAD"), cancellable = true)
    private void eo$hide(BlockAndTintGetter g, BlockPos pos, VertexConsumer v, BlockState s, FluidState f, CallbackInfo ci) { if (OceanRenderer.replaces(pos.getX(), pos.getY(), pos.getZ(), f)) ci.cancel(); }
}
