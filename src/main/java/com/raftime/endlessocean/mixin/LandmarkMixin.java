package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.isles.Landmarks;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Desert wells, obelisks and swamp arches of the pack on our few small deserts and swamps (see Landmarks). */
@Mixin(ChunkGenerator.class)
public abstract class LandmarkMixin {
    @Inject(method = "applyBiomeDecoration", at = @At("TAIL"))
    private void eo$landmark(WorldGenLevel l, ChunkAccess c, StructureManager m, CallbackInfo ci) { Landmarks.place(l, c, (ChunkGenerator) (Object) this); }
}
