package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.raftime.endlessocean.client.intro.Opening;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Toasts count their time by being drawn: behind the opening film they would be over before anybody saw them. Taken at the call, since other mods bring a toast window of their own. */
@Mixin(GameRenderer.class)
public abstract class IntroToastMixin { @WrapOperation(method = "render", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/toasts/ToastComponent;render(Lnet/minecraft/client/gui/GuiGraphics;)V")) private void eo$wait(ToastComponent t, GuiGraphics g, Operation<Void> o) { if (!Opening.quiet()) o.call(t, g); } }
