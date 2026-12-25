package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.heat.SubLevelHeatMapManager;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sable keeps the larger half when a structure splits. A ship keeps the half with the core, so we handle it. The splits it noted
 * meanwhile must not be carried out on what is left of a ship that has just been taken apart: that stops the server.
 */
@Mixin(value = SubLevelHeatMapManager.class, remap = false)
public abstract class HeatMapMixin {
    @Shadow @Final private ServerSubLevel subLevel;
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void eo$own(CallbackInfo ci) { Vessel v = Fleet.of(subLevel); if (v != null ? v.core != null : subLevel.isRemoved() || Fleet.retired(subLevel.getUniqueId())) ci.cancel(); }
}
