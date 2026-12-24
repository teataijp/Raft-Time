package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A ray that hits a vessel reports the block's storage position, millions of blocks away. The Leviathan's beams used that as
 * their end point, which deleted hull outright and missed everyone aboard. They now end where the hull really is and wear
 * the block down like any other hit.
 */
@Pseudo
@Mixin(targets = {"com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.Abyss_Blast_Entity", "com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.Portal_Abyss_Blast_Entity"}, remap = false)
public abstract class BeamMixin {
    @WrapOperation(method = "raytraceEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult eo$hull(Level level, ClipContext ray, Operation<BlockHitResult> op) {
        BlockHitResult hit = op.call(level, ray);
        SubLevel ship = hit.getType() == HitResult.Type.BLOCK ? Ships.containing(level, hit.getBlockPos()) : null;
        if (ship == null) return hit;
        if (level instanceof ServerLevel s && EventHooks.canEntityGrief(s, (Entity) (Object) this)) ShipDurability.damage(s, hit.getBlockPos(), ShipDurability.BEAM, ShipDurability.Cause.CREATURE);
        Vec3 at = hit.getLocation();
        if (Ships.isStorage(level, at)) at = Ships.toWorld(ship.logicalPose(), at);
        return new BlockHitResult(at, hit.getDirection(), net.minecraft.core.BlockPos.containing(at), hit.isInside());
    }
}
