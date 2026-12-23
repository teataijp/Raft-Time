package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.raftime.endlessocean.ocean.Ocean;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lightning over this ocean always comes with a warning, so the game's own unannounced bolts stay away. Tridents still call theirs. */
@Mixin(ServerLevel.class)
public abstract class StormLightningMixin {
    @WrapOperation(method = "tickChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isThundering()Z"))
    private boolean eo$ownLightning(ServerLevel l, Operation<Boolean> op) { return !Ocean.of(l).appliesTo(l) && op.call(l); }
}
