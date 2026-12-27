package com.raftime.film.mixin;

import com.raftime.film.Reel;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The colour of the fog as a shader pack hears it: under water the pack makes its water from it. */
@Pseudo @Mixin(targets = "net.irisshaders.iris.uniforms.CapturedRenderingState", remap = false)
public abstract class IrisFogMixin { @Inject(method = "getFogColor", at = @At("RETURN"), cancellable = true, require = 0) private void film$fog(CallbackInfoReturnable<Vector3d> c) { Vector3d v = Reel.fog(c.getReturnValue()); if (v != null) c.setReturnValue(v); } }
