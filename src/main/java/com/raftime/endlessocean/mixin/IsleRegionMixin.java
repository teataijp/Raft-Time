package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.isles.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Trees, lakes, ores and buildings of the pack leave the built parts of an island alone. */
@Mixin(WorldGenRegion.class)
public abstract class IsleRegionMixin {
    @Shadow @Final private ServerLevel level;
    @Unique private Atlas eo$atlas; @Unique private boolean eo$asked;
    @Unique private Atlas eo$chart() { if (!eo$asked) { eo$atlas = Isles.of(level); eo$asked = true; } return eo$atlas; }
    /** Kelp, seagrass and the like: plants that hold water without being waterlogged blocks. And whatever one cannot walk through, on the routes of an island. */
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
    private void eo$weeds(BlockPos p, BlockState s, int flags, int depth, CallbackInfoReturnable<Boolean> ci) { if (s.getBlock() instanceof LiquidBlockContainer && !(s.getBlock() instanceof SimpleWaterloggedBlock) && eo$chart() != null && eo$atlas.bare(p.getX(), p.getZ()) || eo$chart() != null && s.getBlock() != Blocks.AIR && !s.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() && eo$atlas.way(p.getX(), p.getY(), p.getZ())) ci.setReturnValue(false); }
    @Inject(method = "ensureCanWrite", at = @At("HEAD"), cancellable = true)
    private void eo$keep(BlockPos p, CallbackInfoReturnable<Boolean> ci) { if (eo$chart() != null && eo$atlas.kept(p.getX(), p.getY(), p.getZ())) ci.setReturnValue(false); }
}
