package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.isles.Isles;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** /locate, treasure maps and cartographers try thousands of places on the server thread. Open sea is told from the chart instead of from terrain, and a search has an end. */
@Mixin(Structure.class)
public abstract class IsleSearchMixin {
    @Inject(method = "findValidGenerationPoint", at = @At("HEAD"), cancellable = true)
    private void eo$skip(Structure.GenerationContext c, CallbackInfoReturnable<Optional<Structure.GenerationPoint>> ci) { if (Isles.hopeless(c.randomState(), (Structure) (Object) this, c.chunkPos())) ci.setReturnValue(Optional.empty()); }
}
