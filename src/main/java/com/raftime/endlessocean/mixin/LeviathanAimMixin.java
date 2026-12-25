package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

/**
 * It judges distance from its middle, so a larger body has to start its close attacks from further out or it could never get
 * near enough. Its long range attacks, from 26 blocks, keep their own distances: the arena does not grow with it.
 */
@Pseudo
@Mixin(targets = "com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.The_Leviathan_Entity$LeviathanAttackGoal", remap = false)
public abstract class LeviathanAimMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lcom/github/L_Ender/cataclysm/entity/AnimationMonster/BossMonsters/The_Leviathan/The_Leviathan_Entity;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"))
    private double eo$near(@Coerce LivingEntity self, Entity target, Operation<Double> op) {
        double d = op.call(self, target); if (!com.raftime.endlessocean.boss.Guardian.is(self)) return d; float s = self.getScale();
        return d >= 700 ? d : d / (s * s);
    }
}
