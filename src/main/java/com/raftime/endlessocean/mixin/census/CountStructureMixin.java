package com.raftime.endlessocean.mixin.census;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.raftime.endlessocean.test.Tally;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.*;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(StructureStart.class)
public abstract class CountStructureMixin {
    @WrapMethod(method = "placeInChunk")
    private void eo$count(WorldGenLevel l, StructureManager m, ChunkGenerator g, RandomSource r, BoundingBox b, ChunkPos p, Operation<Void> op) { Tally.Work w = Tally.begin((StructureStart) (Object) this, l); try { op.call(l, m, g, r, b, p); } finally { Tally.end(w, true); } }
}
