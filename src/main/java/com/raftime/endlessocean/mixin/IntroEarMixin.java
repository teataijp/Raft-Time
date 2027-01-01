package com.raftime.endlessocean.mixin;

import com.mojang.blaze3d.audio.Listener;
import com.raftime.endlessocean.client.intro.Opening;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** During the opening film the game is silent, without any setting being changed. */
@Mixin(Listener.class)
public abstract class IntroEarMixin { @ModifyVariable(method = "setGain", at = @At("HEAD"), argsOnly = true) private float eo$ear(float gain) { return gain * Opening.ear(); } }
