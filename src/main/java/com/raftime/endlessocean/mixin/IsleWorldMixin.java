package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.raftime.endlessocean.isles.Isles;
import net.minecraft.core.HolderGetter;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The one place where the overworld's noise is bound to its seed: the ocean takes over here, for the overworld and the Nether. */
@Mixin(ChunkMap.class)
public abstract class IsleWorldMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/RandomState;create(Lnet/minecraft/world/level/levelgen/NoiseGeneratorSettings;Lnet/minecraft/core/HolderGetter;J)Lnet/minecraft/world/level/levelgen/RandomState;", ordinal = 0))
    private RandomState eo$isles(NoiseGeneratorSettings s, HolderGetter<NormalNoise.NoiseParameters> n, long seed, Operation<RandomState> op, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) ChunkGenerator gen) {
        if (level.dimension() == Level.OVERWORLD && gen instanceof NoiseBasedChunkGenerator g && g.stable(NoiseGeneratorSettings.OVERWORLD)) { RandomState r = Isles.create(level, s, n, seed); if (r != null) return r; }
        if (level.dimension() == Level.NETHER && gen instanceof NoiseBasedChunkGenerator g && g.stable(NoiseGeneratorSettings.NETHER)) { RandomState r = com.raftime.endlessocean.nether.NetherIsles.create(level, s, n, seed); if (r != null) return r; }
        return op.call(s, n, seed);
    }
}
