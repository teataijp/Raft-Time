package com.raftime.endlessocean.mixin.census;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.raftime.endlessocean.test.Tally;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.*;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ChunkGenerator.class)
public abstract class CountChunkMixin {
    @WrapMethod(method = "applyBiomeDecoration")
    private void eo$count(WorldGenLevel l, ChunkAccess c, StructureManager m, Operation<Void> op) { Tally.chunk(l, c); op.call(l, c, m); }
}
