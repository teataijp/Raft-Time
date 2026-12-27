package com.raftime.film.mixin;

import com.raftime.film.Reel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The count of frames that dither and edge smoothing go by. */
@Pseudo @Mixin(targets = "net.irisshaders.iris.uniforms.SystemTimeUniforms$FrameCounter", remap = false)
public abstract class IrisCountMixin { @Inject(method = "getAsInt", at = @At("RETURN"), cancellable = true, require = 0) private void film$count(CallbackInfoReturnable<Integer> c) { c.setReturnValue(Reel.shaderCount(c.getReturnValueI())); } }
