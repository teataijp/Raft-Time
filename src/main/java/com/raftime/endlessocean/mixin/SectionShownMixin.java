package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.client.SeaChunks;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Tells the sea when a rebuilt piece of a chunk has come on the screen. */
@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class SectionShownMixin {
    @Shadow public abstract BlockPos getOrigin();
    @Inject(method = "setCompiled", at = @At("RETURN"), require = 0)
    private void eo$shown(SectionRenderDispatcher.CompiledSection c, CallbackInfo ci) { BlockPos p = getOrigin(); SeaChunks.shown(p.getX() >> 4, p.getY() >> 4, p.getZ() >> 4); }
}
