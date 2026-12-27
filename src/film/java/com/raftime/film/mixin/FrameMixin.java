package com.raftime.film.mixin;

import com.raftime.film.Reel;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before anything of a frame happens, the film's clock moves on by one picture and the server catches up with it. */
@Mixin(Minecraft.class)
public abstract class FrameMixin { @Inject(method = "runTick", at = @At("HEAD")) private void film$frame(boolean render, CallbackInfo ci) { Reel.advance(); } }
