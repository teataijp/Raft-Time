package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.entity.PartEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

/** Head and tail hit boxes as large as the body they belong to. */
@Pseudo
@Mixin(targets = "com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.The_Leviathan_Part", remap = false)
public abstract class LeviathanPartMixin {
    @ModifyReturnValue(method = "getDimensions", at = @At("RETURN"))
    private EntityDimensions eo$size(EntityDimensions d) {
        return d != null && ((PartEntity<?>) (Object) this).getParent() instanceof LivingEntity e && com.raftime.endlessocean.boss.Guardian.is(e) ? d.scale(e.getScale()) : d;
    }
}
