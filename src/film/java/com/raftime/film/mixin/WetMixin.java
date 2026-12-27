package com.raftime.film.mixin;

import com.raftime.film.Reel;
import net.minecraft.client.Camera;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Under water or not, by the shot's own eye. */
@Mixin(value = Camera.class, priority = 3000)
public abstract class WetMixin { @Inject(method = "getFluidInCamera", at = @At("RETURN"), cancellable = true) private void film$wet(CallbackInfoReturnable<FogType> c) { int w = Reel.wet(c.getReturnValue()); if (w >= 0) c.setReturnValue(w == 1 ? FogType.WATER : FogType.NONE); } }
