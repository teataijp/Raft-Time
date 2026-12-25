package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.crew.ActionWheel;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the action wheel is open the mouse chooses from it and turns neither head nor camera. The game forgets the movement by itself afterwards. */
@Mixin(MouseHandler.class)
public abstract class WheelMouseMixin {
    @Shadow private double accumulatedDX; @Shadow private double accumulatedDY;
    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void eo$choose(double time, CallbackInfo c) { if (ActionWheel.open()) { ActionWheel.move(accumulatedDX, accumulatedDY); c.cancel(); } }
}
