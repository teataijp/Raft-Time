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
    /** Kelp that ends right under the surface stands out of every trough of the moving sea. It stops below the deepest one the water there can have, and is full-grown, so it stays there. */
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
    private void eo$kelp(BlockPos p, BlockState s, int flags, int depth, CallbackInfoReturnable<Boolean> ci) {
        if (!s.is(Blocks.KELP) && !s.is(Blocks.KELP_PLANT) || eo$chart() == null) return; int top = eo$atlas.weeds(p.getX(), p.getZ()); if (p.getY() > top) { ci.setReturnValue(false); return; }
        BlockState head = Blocks.KELP.defaultBlockState().setValue(KelpBlock.AGE, GrowingPlantHeadBlock.MAX_AGE); if (s != head && (p.getY() == top || s.is(Blocks.KELP))) ci.setReturnValue(((WorldGenRegion) (Object) this).setBlock(p, head, flags, depth));
    }
    /** Lakes of water, lava or a mod's oil do not open the rock a design relies on. */
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
    private void eo$lakes(BlockPos p, BlockState s, int flags, int depth, CallbackInfoReturnable<Boolean> ci) { if ((s.isAir() || s.getBlock() instanceof LiquidBlock) && eo$chart() != null && eo$atlas.guarded(p.getX(), p.getY(), p.getZ())) ci.setReturnValue(false); }
    @Inject(method = "ensureCanWrite", at = @At("HEAD"), cancellable = true)
    private void eo$keep(BlockPos p, CallbackInfoReturnable<Boolean> ci) { if (eo$chart() != null && eo$atlas.kept(p.getX(), p.getY(), p.getZ()) && !Isles.digging()) ci.setReturnValue(false); }
}
