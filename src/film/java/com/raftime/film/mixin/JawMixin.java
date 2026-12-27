package com.raftime.film.mixin;

import com.raftime.film.Jaw;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The dragon's own jaw, turned further open for its roar than its flight lets it. */
@Pseudo @Mixin(targets = "software.bernie.geckolib.cache.object.GeoBone", remap = false)
public abstract class JawMixin {
    @Shadow public abstract String getName();
    @Inject(method = "getRotX", at = @At("RETURN"), cancellable = true, require = 0) private void film$jaw(CallbackInfoReturnable<Float> c) { if (Jaw.open == 0) return; Jaw.heard(getName()); if (Jaw.is(getName())) c.setReturnValue(c.getReturnValue() + Jaw.open); }
}
