package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.client.intro.Opening;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Titles and chat do not run out behind the opening film: for them the game stands still. */
@Mixin(Gui.class)
public abstract class IntroGuiMixin { @ModifyVariable(method = "tick(Z)V", at = @At("HEAD"), argsOnly = true) private boolean eo$wait(boolean paused) { return paused || Opening.quiet(); } }
