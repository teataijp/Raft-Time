package com.raftime.endlessocean.mixin.census;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.raftime.endlessocean.test.Tally;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(PlacedFeature.class)
public abstract class CountFeatureMixin {
    @WrapMethod(method = "placeWithBiomeCheck")
    private boolean eo$count(WorldGenLevel l, ChunkGenerator g, RandomSource r, BlockPos p, Operation<Boolean> op) { Tally.Work w = Tally.begin(this, l, p); boolean ok = false; try { return ok = op.call(l, g, r, p); } finally { Tally.end(w, ok); } }
}
