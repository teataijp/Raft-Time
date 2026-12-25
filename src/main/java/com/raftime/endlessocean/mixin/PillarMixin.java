package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.nether.NetherSea;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Basalt threads run from the ceiling down to the next ground. Under a roof eighty blocks up they would fence in the whole lava sea. */
@Mixin(BasaltPillarFeature.class)
public abstract class PillarMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void eo$openSky(FeaturePlaceContext<NoneFeatureConfiguration> c, CallbackInfoReturnable<Boolean> ci) { if (NetherSea.isLavaOcean(c.level().getLevel())) ci.setReturnValue(false); }
}
