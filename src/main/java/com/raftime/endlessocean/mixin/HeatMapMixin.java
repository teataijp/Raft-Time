package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.session.AdventureData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.heat.SubLevelHeatMapManager;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sable keeps the larger half when a structure splits. The crew's ship keeps the half with the core, so we handle it. */
@Mixin(value = SubLevelHeatMapManager.class, remap = false)
public abstract class HeatMapMixin {
    @Shadow @Final private ServerSubLevel subLevel;
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void eo$own(CallbackInfo ci) { if (subLevel.getLevel().getServer().overworld() != null && subLevel.getUniqueId() != null && subLevel.getUniqueId().equals(AdventureData.get(subLevel.getLevel().getServer()).shipId)) ci.cancel(); }
}
