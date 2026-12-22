package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.ship.DeckWash;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Crouching stops a player walking off an edge, but not a sea that is dragging them over it. */
@Mixin(Player.class)
public abstract class EdgeGuardMixin {
    @Inject(method = "isStayingOnGroundSurface", at = @At("HEAD"), cancellable = true)
    private void eo$dragged(CallbackInfoReturnable<Boolean> c) { if (DeckWash.localPull && ((Player) (Object) this).isLocalPlayer()) c.setReturnValue(false); }
}
