package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.client.intro.Opening;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The opening film lies over everything, whatever has been drawn into the picture before. */
@Mixin(Minecraft.class)
public abstract class IntroFrameMixin { @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V")) private void eo$film(boolean render, CallbackInfo ci) { Opening.frame((Minecraft) (Object) this); } }
