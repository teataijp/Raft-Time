package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.raftime.endlessocean.crew.Crews;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Two bodies that meet push each other apart. On a deck an Echo at work steps aside and moves nobody else. */
@Mixin(Entity.class)
public abstract class GiveWayMixin {
    @WrapWithCondition(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;push(DDD)V"))
    private boolean eo$way(Entity pushed, double x, double y, double z, @Local(argsOnly = true) Entity other) {
        return !Crews.shoves(pushed == other ? (Entity) (Object) this : other, pushed);
    }
}
