package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.client.OceanRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The same replacement for players who use Sodium. Does nothing when Sodium is absent. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer", remap = false)
public abstract class SodiumFluidMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void eo$hide(@Coerce Object level, BlockState state, FluidState f, BlockPos pos, BlockPos offset, @Coerce Object a, @Coerce Object b, @Coerce Object c, @Coerce Object d, TextureAtlasSprite[] e, CallbackInfo ci) { if (OceanRenderer.replaces(pos.getX(), pos.getY(), pos.getZ(), f)) ci.cancel(); }
}
