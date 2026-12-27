package com.raftime.film.mixin;

import com.raftime.film.Reel;
import org.joml.Vector2i;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What a shader pack is told about the eye: Iris asks the camera whether it is in water, but the light around it is that of the player's body, which stands on deck. */
@Pseudo @Mixin(targets = "net.irisshaders.iris.uniforms.CommonUniforms", remap = false)
public abstract class IrisEyeMixin {
    @Inject(method = "isEyeInWater", at = @At("RETURN"), cancellable = true, require = 0) private static void film$water(CallbackInfoReturnable<Integer> c) { c.setReturnValue(Reel.told("water", c.getReturnValue())); }
    @Inject(method = "getEyeBrightness", at = @At("RETURN"), cancellable = true, require = 0) private static void film$light(CallbackInfoReturnable<Vector2i> c) { Vector2i v = Reel.light(c.getReturnValue()); if (v != null) c.setReturnValue(v); }
}
