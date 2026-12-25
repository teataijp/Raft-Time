package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.raftime.endlessocean.isles.*;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps buildings out of the water, and gives every island's flat ground something of the pack's to find. */
@Mixin(ChunkGenerator.class)
public abstract class IsleStructureMixin {
    @Shadow @Final protected BiomeSource biomeSource;
    @Shadow private boolean tryGenerateStructure(StructureSet.StructureSelectionEntry e, StructureManager m, RegistryAccess a, RandomState r, StructureTemplateManager t, long seed, ChunkAccess c, ChunkPos p, SectionPos s) { throw new AssertionError(); }

    @ModifyExpressionValue(method = "tryGenerateStructure", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/Structure;generate(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/biome/BiomeSource;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;JLnet/minecraft/world/level/ChunkPos;ILnet/minecraft/world/level/LevelHeightAccessor;Ljava/util/function/Predicate;)Lnet/minecraft/world/level/levelgen/structure/StructureStart;"))
    private StructureStart eo$needsGround(StructureStart s, @Local(argsOnly = true) RandomState r, @Local(argsOnly = true) StructureSet.StructureSelectionEntry e) {
        Atlas a = Isles.of(r); return a == null || !s.isValid() || !(a.temple() != null && com.raftime.endlessocean.boss.Temple.isStronghold(e.structure())) && Isles.stands(a, e.structure().value(), s) ? s : StructureStart.INVALID_START;
    }

    @ModifyExpressionValue(method = "tryGenerateStructure", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/Structure;biomes()Lnet/minecraft/core/HolderSet;"))
    private HolderSet<Biome> eo$kin(HolderSet<Biome> own, @Local(argsOnly = true) StructureSet.StructureSelectionEntry e) { return Isles.biomes(e.structure(), own); }

    @Inject(method = "createStructures", at = @At("HEAD"))
    private void eo$draw(RegistryAccess reg, ChunkGeneratorStructureState state, StructureManager m, ChunkAccess c, StructureTemplateManager t, CallbackInfo ci) {
        Atlas a = Isles.of(state.randomState()); if (a != null) { ChunkPos p = c.getPos(); a.prepare(p.getMinBlockX() - 16, p.getMinBlockZ() - 16, p.getMaxBlockX() + 16, p.getMaxBlockZ() + 16); }
    }

    @Inject(method = "createStructures", at = @At("TAIL"))
    private void eo$settleIslands(RegistryAccess reg, ChunkGeneratorStructureState state, StructureManager m, ChunkAccess c, StructureTemplateManager t, CallbackInfo ci) {
        Atlas a = Isles.of(state.randomState()); if (a == null) return;
        ChunkPos p = c.getPos(); Isle.Site site = Isles.site(a, p); if (site == null) return;
        Isle isle = a.isle(site.x(), site.z()); int y = (int) a.ground(site.x(), site.z()); String stands = ""; if (isle == null) return;
        SectionPos sp = SectionPos.bottomOf(c); // ask the chunk itself: the structure manager would wait for this very chunk
        for (StructureStart s : c.getAllStarts().values()) if (s.isValid() && s.getBoundingBox().maxY() > y - 4) { a.book.note(isle, site, y, eo$name(reg, s.getStructure())); return; }
        RandomSource r = RandomSource.create(state.getLevelSeed() ^ p.toLong() * 0x9E3779B97F4A7C15L);
<<<<<<< HEAD
        Holder<Biome> b = biomeSource.getNoiseBiome(QuartPos.fromBlock(site.x()), QuartPos.fromBlock((int) a.ground(site.x(), site.z())), QuartPos.fromBlock(site.z()), state.randomState().sampler());
        Isles.home(b);
        try { for (StructureSet.StructureSelectionEntry e : Isles.candidates(a, state.possibleStructureSets(), b, site, r)) { Isles.settle(e.structure().value(), site); if (tryGenerateStructure(e, m, reg, state.randomState(), t, state.getLevelSeed(), c, p, sp)) return; } }
        finally { Isles.settle(null, null); Isles.home(null); }
=======
        Holder<Biome> b = biomeSource.getNoiseBiome(QuartPos.fromBlock(site.x()), QuartPos.fromBlock(y), QuartPos.fromBlock(site.z()), state.randomState().sampler()); String owed = a.book.owed(isle, site);
        try {
            if (!owed.isEmpty()) { Holder<Structure> h = reg.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getHolder(net.minecraft.resources.ResourceLocation.parse(owed)).orElse(null); if (h != null) { Isles.settle(h.value(), site); Isles.anywhere(true); try { if (tryGenerateStructure(new StructureSet.StructureSelectionEntry(h, 1), m, reg, state.randomState(), t, state.getLevelSeed(), c, p, sp)) { stands = owed; return; } } finally { Isles.anywhere(false); } } }
            for (StructureSet.StructureSelectionEntry e : Isles.candidates(a, state.possibleStructureSets(), b, site, r)) { Isles.settle(e.structure().value(), site); if (tryGenerateStructure(e, m, reg, state.randomState(), t, state.getLevelSeed(), c, p, sp)) { stands = eo$name(reg, e.structure().value()); return; } }
        }
        finally { Isles.settle(null, null); a.book.note(isle, site, y, stands); }
>>>>>>> origin/atm10
    }
    private static String eo$name(RegistryAccess reg, Structure s) { return String.valueOf(reg.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(s)); }

    @ModifyArg(method = "tryGenerateStructure", index = 9, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/Structure;generate(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/biome/BiomeSource;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;JLnet/minecraft/world/level/ChunkPos;ILnet/minecraft/world/level/LevelHeightAccessor;Ljava/util/function/Predicate;)Lnet/minecraft/world/level/levelgen/structure/StructureStart;"))
    private java.util.function.Predicate<Holder<Biome>> eo$promised(java.util.function.Predicate<Holder<Biome>> p) { return Isles.anywhere() ? b -> true : p; }
}
