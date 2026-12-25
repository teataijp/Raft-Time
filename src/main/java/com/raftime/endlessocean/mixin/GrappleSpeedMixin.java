package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.raftime.endlessocean.grapple.Grapple;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** After a hitch half a second of swinging arrives at once, which the game takes for cheating and undoes. Within what the rope allows it is let through. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class GrappleSpeedMixin {
    @WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isChangingDimension()Z"))
    private boolean eo$swinging(ServerPlayer p, Operation<Boolean> op, @Local(argsOnly = true) ServerboundMovePlayerPacket m) { return op.call(p) || Grapple.allows(p, m.getX(p.getX()), m.getY(p.getY()), m.getZ(p.getZ())); }
}
