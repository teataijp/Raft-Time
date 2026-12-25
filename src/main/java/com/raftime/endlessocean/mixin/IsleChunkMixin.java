package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.isles.*;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Three moments in the making of a chunk: the island is drawn before biomes are read, carvers keep out of its shell, and its own blocks go in after them. */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class IsleChunkMixin {
    @Inject(method = "doCreateBiomes", at = @At("HEAD"))
    private void eo$draw(Blender b, RandomState r, StructureManager m, ChunkAccess c, CallbackInfo ci) { Atlas a = Isles.of(r); if (a != null) { ChunkPos p = c.getPos(); a.prepare(p.getMinBlockX(), p.getMinBlockZ(), p.getMaxBlockX(), p.getMaxBlockZ()); } }

    @Inject(method = "applyCarvers", at = @At("HEAD"))
    private void eo$guard(WorldGenRegion region, long seed, RandomState r, BiomeManager bm, StructureManager sm, ChunkAccess c, GenerationStep.Carving step, CallbackInfo ci) {
        Atlas a = Isles.of(r); if (a == null || !(c instanceof ProtoChunk p)) return; int x0 = c.getPos().getMinBlockX(), z0 = c.getPos().getMinBlockZ(); p.getOrCreateCarvingMask(step).setAdditionalMask((x, y, z) -> a.guarded(x0 + (x & 15), y, z0 + (z & 15)));
    }
    @Inject(method = "applyCarvers", at = @At("TAIL"))
    private void eo$place(WorldGenRegion region, long seed, RandomState r, BiomeManager bm, StructureManager sm, ChunkAccess c, GenerationStep.Carving step, CallbackInfo ci) { Atlas a = Isles.of(r); if (a != null) { com.raftime.endlessocean.nether.NetherIsles.tidy(a, c); IslePlacer.place(a, c); } }
}
