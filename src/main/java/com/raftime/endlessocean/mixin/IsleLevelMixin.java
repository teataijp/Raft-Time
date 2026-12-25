package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.isles.*;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While a building is settled on an island site, the site's height stands for the ground around it (see Isles.settle). */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class IsleLevelMixin {
    @Inject(method = "getBaseHeight", at = @At("HEAD"), cancellable = true)
    private void eo$level(int x, int z, Heightmap.Types type, LevelHeightAccessor l, RandomState r, CallbackInfoReturnable<Integer> ci) {
        Isle.Site s = Isles.level(); if (s != null && (x != s.x() || z != s.z())) ci.setReturnValue(((NoiseBasedChunkGenerator) (Object) this).getBaseHeight(s.x(), s.z(), type, l, r));
    }
}
