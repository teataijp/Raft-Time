package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.client.SeaChunks;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Tells the sea when a rebuilt piece of a chunk has come on the screen. Does nothing when Sodium is absent. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.RenderSection", remap = false)
public abstract class SodiumShownMixin {
    @Shadow public abstract int getChunkX(); @Shadow public abstract int getChunkY(); @Shadow public abstract int getChunkZ();
    @Inject(method = "setInfo", at = @At("RETURN"), require = 0)
    private void eo$shown(@Coerce Object info, CallbackInfoReturnable<Boolean> ci) { if (info != null) SeaChunks.shown(getChunkX(), getChunkY(), getChunkZ()); }
}
