package com.raftime.film.mixin;

import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** One sea for the whole film: a warm ocean's fog in the water and one colour from shore to shore, whatever biomes lie side by side. */
@Mixin(Biome.class)
public abstract class SeaColourMixin {
    /** The sea in its own colours. */
    private static final boolean film$own = System.getProperty("endlessocean.filmoff", "").contains("colour");
    @Inject(method = "getWaterColor", at = @At("HEAD"), cancellable = true) private void film$sea(CallbackInfoReturnable<Integer> c) { if (!film$own) c.setReturnValue(0x43D5EE); }
    @Inject(method = "getWaterFogColor", at = @At("HEAD"), cancellable = true) private void film$deep(CallbackInfoReturnable<Integer> c) { if (!film$own) c.setReturnValue(0x041F33); }
}
