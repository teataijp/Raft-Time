package com.raftime.endlessocean.mixin.echo;

import com.raftime.endlessocean.echo.Cast;
import com.yuriscat.echowarrior.config.TunerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The mod's settings have a page for each of its own heroes. Ours have none and answer with the neutral factor. */
@Mixin(value = TunerConfig.class, remap = false)
public abstract class TunerMixin {
    @Inject(method = "value(Ljava/lang/String;Ljava/lang/String;)D", at = @At("HEAD"), cancellable = true)
    private static void endlessocean$neutral(String hero, String key, CallbackInfoReturnable<Double> c) { if (Cast.of(hero) != null) c.setReturnValue(1.0); }
}
