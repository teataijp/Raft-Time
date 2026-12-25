package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.nether.*;
import net.minecraft.BlockUtil;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.portal.PortalForcer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Optional;

/** The game would hang a new portal in the air at y 70; over the lava ocean that is a trap. */
@Mixin(PortalForcer.class)
public abstract class PortalLandingMixin {
    @Shadow @Final protected ServerLevel level;
    @Inject(method = "createPortal", at = @At("HEAD"), cancellable = true)
    private void eo$land(BlockPos p, Direction.Axis a, CallbackInfoReturnable<Optional<BlockUtil.FoundRectangle>> ci) { if (NetherSea.isLavaOcean(level)) ci.setReturnValue(Landing.open(level, p, a)); }
}
