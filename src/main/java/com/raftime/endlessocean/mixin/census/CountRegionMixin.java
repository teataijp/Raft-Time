package com.raftime.endlessocean.mixin.census;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.raftime.endlessocean.test.Tally;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** Late, so that what our own rules refuse is seen as refused. */
@Mixin(value = WorldGenRegion.class, priority = 2000)
public abstract class CountRegionMixin {
    @WrapMethod(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
    private boolean eo$count(BlockPos p, BlockState s, int flags, int depth, Operation<Boolean> op) { boolean ok = op.call(p, s, flags, depth); Tally.block(p, s, ok); return ok; }
    @WrapMethod(method = "addFreshEntity")
    private boolean eo$entity(Entity e, Operation<Boolean> op) { boolean ok = op.call(e); if (ok) Tally.entity(e); return ok; }
}
