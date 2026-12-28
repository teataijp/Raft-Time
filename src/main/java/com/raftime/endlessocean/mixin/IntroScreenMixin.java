package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.raftime.endlessocean.client.intro.Curtain;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The empty window behind the opening film is not drawn at all, so other mods have nothing to put their bars and buttons on. */
@Mixin(GameRenderer.class)
public abstract class IntroScreenMixin { @WrapOperation(method = "render", require = 0, at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/client/ClientHooks;drawScreen(Lnet/minecraft/client/gui/screens/Screen;Lnet/minecraft/client/gui/GuiGraphics;IIF)V")) private void eo$empty(Screen s, GuiGraphics g, int x, int y, float t, Operation<Void> o) { if (!(s instanceof Curtain)) o.call(s, g, x, y, t); } }
