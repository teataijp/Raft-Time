package com.raftime.film.mixin;

import net.minecraft.Util;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

/** Shader time follows the film's clock, not the wall clock. */
@Pseudo @Mixin(targets = "net.irisshaders.iris.uniforms.SystemTimeUniforms$Timer", remap = false)
public abstract class IrisClockMixin { @ModifyVariable(method = "beginFrame", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0) private long film$now(long wall) { return Util.getNanos(); } }
