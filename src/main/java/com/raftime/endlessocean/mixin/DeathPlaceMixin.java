package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.raftime.endlessocean.ship.Graves;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only while the death is announced and while things drop does the player lie elsewhere; messages, statistics and the last death location in between know the real place. */
@Mixin(ServerPlayer.class)
public abstract class DeathPlaceMixin {
    @WrapMethod(method = "die")
    private void eo$die(DamageSource s, Operation<Void> go) { Graves.around((ServerPlayer) (Object) this, () -> go.call(s)); }
    @WrapOperation(method = "die", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/common/CommonHooks;onLivingDeath(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)Z"))
    private boolean eo$told(LivingEntity e, DamageSource s, Operation<Boolean> go) { try { return go.call(e, s); } finally { Graves.stand((ServerPlayer) (Object) this); } }
    @WrapOperation(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;dropAllDeathLoot(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private void eo$drop(ServerPlayer p, ServerLevel l, DamageSource s, Operation<Void> go) { Graves.lie(p); try { go.call(p, l, s); } finally { Graves.stand(p); } }
}
