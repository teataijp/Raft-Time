package com.raftime.film.mixin;

import com.raftime.film.Reel;
import net.minecraft.Util;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

/** Shader time follows the film's clock, not the wall clock. */
@Pseudo @Mixin(targets = "net.irisshaders.iris.uniforms.SystemTimeUniforms$Timer", remap = false)
public abstract class IrisClockMixin { @ModifyVariable(method = "beginFrame", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0) private long film$now(long wall) { return Util.getNanos(); } 
    @Inject(method = "getFrameTimeCounter", at = @At("RETURN"), cancellable = true, require = 0) private void film$counter(CallbackInfoReturnable<Float> c) { c.setReturnValue(Reel.shaderTime(c.getReturnValueF())); }
}
