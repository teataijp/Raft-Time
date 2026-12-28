package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.isles.settle.Residents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.pathfinder.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The people of our settlements do not plan their ways over tables, counters and barrels. All other creatures stay as they are. */
@Mixin(WalkNodeEvaluator.class)
public abstract class ResidentWayMixin {
    @Inject(method = "getPathTypeOfMob", at = @At("RETURN"), cancellable = true, require = 0)
    private void eo$noTables(PathfindingContext c, int x, int y, int z, Mob mob, CallbackInfoReturnable<PathType> r) {
        if (r.getReturnValue() == PathType.WALKABLE && mob instanceof Villager v && v.getTags().contains(Residents.TAG) && !v.getTags().contains(Residents.CLIMBS) && Residents.furniture(c.getBlockState(new BlockPos(x, y - 1, z)))) r.setReturnValue(PathType.BLOCKED);
    }
}
