package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.isles.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** In the autumn woods of an island the pack grows no trees of its own: they would be green. Only while the world is made; saplings grow as ever. Without this the woods are mixed. */
@Mixin(ConfiguredFeature.class)
public abstract class GroveMixin {
    @Unique private Boolean eo$tree;
    @Inject(method = "place", at = @At("HEAD"), cancellable = true, require = 0)
    private void eo$grove(WorldGenLevel l, ChunkGenerator g, RandomSource r, BlockPos p, CallbackInfoReturnable<Boolean> ci) {
        if (!(l instanceof WorldGenRegion w)) return; Boolean t = eo$tree; if (t == null) eo$tree = t = Woods.tree((ConfiguredFeature<?, ?>) (Object) this); if (!t) return;
        Atlas a = Isles.of(w.getLevel()); if (a != null && a.grove(p.getX(), p.getZ())) { Woods.KEPT_OUT.incrementAndGet(); ci.setReturnValue(false); }
    }
}
