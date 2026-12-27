package com.raftime.film.mixin;

import com.raftime.film.Reel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game counts whole milliseconds, a picture lasts 33 and a third. While the film runs its ticks are counted in exact thirds. */
@Mixin(targets = "net.minecraft.client.DeltaTracker$Timer")
public abstract class TimerMixin {
    @Shadow private float deltaTicks;
    @Shadow private float deltaTickResidual;
    @Shadow private long lastMs;
    @Inject(method = "advanceGameTime", at = @At("HEAD"), cancellable = true)
    private void film$ticks(long now, CallbackInfoReturnable<Integer> c) {
        if (!Reel.running()) return; lastMs = now; int step = Reel.stepThirds(); long was = Reel.thirds() - step; deltaTicks = step / 3f; deltaTickResidual = Reel.thirds() % 3 / 3f; c.setReturnValue((int) (Reel.thirds() / 3 - was / 3));
    }
}
