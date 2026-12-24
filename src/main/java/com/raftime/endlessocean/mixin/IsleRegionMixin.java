package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.isles.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Trees, lakes, ores and buildings of the pack leave the built parts of an island alone. */
@Mixin(WorldGenRegion.class)
public abstract class IsleRegionMixin {
    @Shadow @Final private ServerLevel level;
    @Unique private Atlas eo$atlas; @Unique private boolean eo$asked;
    @Inject(method = "ensureCanWrite", at = @At("HEAD"), cancellable = true)
    private void eo$keep(BlockPos p, CallbackInfoReturnable<Boolean> ci) { if (!eo$asked) { eo$atlas = Isles.of(level); eo$asked = true; } if (eo$atlas != null && eo$atlas.kept(p.getX(), p.getY(), p.getZ())) ci.setReturnValue(false); }
}
