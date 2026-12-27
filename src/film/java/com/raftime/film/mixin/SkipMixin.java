package com.raftime.film.mixin;

import com.raftime.film.Reel;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Frames of the run-up that nobody sees are not drawn: they cost as much as the others. */
@Mixin(GameRenderer.class)
public abstract class SkipMixin { @Inject(method = "renderLevel", at = @At("HEAD"), cancellable = true) private void film$skip(DeltaTracker t, CallbackInfo ci) { if (Reel.blind()) ci.cancel(); } }
