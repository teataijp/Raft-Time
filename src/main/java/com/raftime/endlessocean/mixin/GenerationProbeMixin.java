package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.test.GenProbe;
import net.minecraft.server.level.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkGenerationTask.class)
public abstract class GenerationProbeMixin {
    @Inject(method = "<init>", at = @At("TAIL")) private void eo$new(CallbackInfo ci) { GenProbe.open(this); }
    @Inject(method = "releaseClaim", at = @At("HEAD")) private void eo$done(CallbackInfo ci) { GenProbe.close(this); }
}
