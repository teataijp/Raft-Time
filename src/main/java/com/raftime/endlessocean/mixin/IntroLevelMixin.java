package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.client.intro.Opening;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nobody sees the world behind the opening film, so it is seldom drawn. */
@Mixin(GameRenderer.class)
public abstract class IntroLevelMixin { @Inject(method = "renderLevel", at = @At("HEAD"), cancellable = true) private void eo$hidden(DeltaTracker t, CallbackInfo ci) { if (Opening.hides()) ci.cancel(); } }
