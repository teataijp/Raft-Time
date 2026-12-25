package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.crew.ActionWheel;
import net.minecraft.client.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** At the ship's wheel the key of the action wheel is ours: it is taken before the game or any mod hears of it. Everywhere else it passes. */
@Mixin(value = KeyboardHandler.class, priority = 500)
public abstract class WheelKeyMixin {
    @Shadow @Final private Minecraft minecraft;
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void eo$orders(long window, int key, int scan, int action, int mods, CallbackInfo c) { if (window == minecraft.getWindow().getWindow() && ActionWheel.key(key, scan, action)) c.cancel(); }
}
