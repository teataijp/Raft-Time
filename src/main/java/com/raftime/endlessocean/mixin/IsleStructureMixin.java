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
        Atlas a = Isles.of(r); if (a == null || !s.isValid()) return s; boolean ok = !(a.temple() != null && com.raftime.endlessocean.boss.Temple.isStronghold(e.structure())) && Isles.stands(a, e.structure().value(), s);
        if (Isles.LAID != null) { var b = s.getBoundingBox(); int k = a.isle((b.minX() + b.maxX()) / 2, (b.minZ() + b.maxZ()) / 2) == null ? 0 : 2; Isles.LAID.merge(e.structure().value(), new int[]{k == 0 ? 1 : 0, k == 0 && !ok ? 1 : 0, k == 2 ? 1 : 0, k == 2 && !ok ? 1 : 0}, (x, y) -> new int[]{x[0] + y[0], x[1] + y[1], x[2] + y[2], x[3] + y[3]}); }
        return ok ? s : StructureStart.INVALID_START;
    }

    @ModifyExpressionValue(method = "tryGenerateStructure", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/Structure;biomes()Lnet/minecraft/core/HolderSet;"))
    private HolderSet<Biome> eo$kin(HolderSet<Biome> own, @Local(argsOnly = true) StructureSet.StructureSelectionEntry e, @Local(argsOnly = true) RandomState r, @Local(argsOnly = true) ChunkPos p) {
        if (e.structure().value() instanceof net.minecraft.world.level.levelgen.structure.structures.BuriedTreasureStructure && Isles.treasure(Isles.of(r), p)) return Isles.all(biomeSource); return Isles.biomes(e.structure(), own);
    }

    @Inject(method = "createStructures", at = @At("HEAD"))
    private void eo$draw(RegistryAccess reg, ChunkGeneratorStructureState state, StructureManager m, ChunkAccess c, StructureTemplateManager t, CallbackInfo ci) {
        Atlas a = Isles.of(state.randomState()); if (a != null) { ChunkPos p = c.getPos(); a.prepare(p.getMinBlockX() - 16, p.getMinBlockZ() - 16, p.getMaxBlockX() + 16, p.getMaxBlockZ() + 16); }
    }

    @Inject(method = "createStructures", at = @At("TAIL"))
    private void eo$settleIslands(RegistryAccess reg, ChunkGeneratorStructureState state, StructureManager m, ChunkAccess c, StructureTemplateManager t, CallbackInfo ci) {
        Atlas a = Isles.of(state.randomState()); if (a == null) return;
        ChunkPos p = c.getPos(); Isle.Den den = Lairs.settle(reg, state, m, c, t, (ChunkGenerator) (Object) this, biomeSource, a); Isle.Site site = Isles.site(a, p); if (site == null) return;
        Isle isle = a.isle(site.x(), site.z()); int y = (int) a.ground(site.x(), site.z()); String stands = ""; if (isle == null) return;
        if (Lairs.taken(den, site.x(), site.z(), site.room()) || a.book.dugUnder(site)) { a.book.note(isle, site, y, ""); return; }
        SectionPos sp = SectionPos.bottomOf(c); // ask the chunk itself: the structure manager would wait for this very chunk
        for (StructureStart s : c.getAllStarts().values()) if (s.isValid() && s.getBoundingBox().maxY() > y - 4) { a.book.note(isle, site, y, eo$name(reg, s.getStructure())); return; }
        RandomSource r = RandomSource.create(state.getLevelSeed() ^ p.toLong() * 0x9E3779B97F4A7C15L);
        Holder<Biome> b = biomeSource.getNoiseBiome(QuartPos.fromBlock(site.x()), QuartPos.fromBlock(y), QuartPos.fromBlock(site.z()), state.randomState().sampler()); String owed = a.book.owed(isle, site), told = a.book.told(isle, site); if (told != null && !told.isEmpty()) owed = told; else if (told != null && owed.isEmpty()) return; Isles.home(b, site);
        try {
            if (!owed.isEmpty()) { Holder<Structure> h = reg.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getHolder(net.minecraft.resources.ResourceLocation.parse(owed)).orElse(null); if (h != null) { Isles.settle(h.value(), site); Isles.anywhere(h); try { if (tryGenerateStructure(new StructureSet.StructureSelectionEntry(h, 1), m, reg, state.randomState(), t, state.getLevelSeed(), c, p, sp)) { stands = owed; return; } } finally { Isles.anywhere(false); } } a.book.noRoom(isle, owed); }
            for (StructureSet.StructureSelectionEntry e : Isles.candidates(a, state.possibleStructureSets(), b, site, r)) { Isles.settle(e.structure().value(), site); if (tryGenerateStructure(e, m, reg, state.randomState(), t, state.getLevelSeed(), c, p, sp)) { stands = eo$name(reg, e.structure().value()); return; } }
        }
        finally { Isles.settle(null, null); Isles.home(null, null); a.book.note(isle, site, y, stands); }
    }
    private static String eo$name(RegistryAccess reg, Structure s) { return String.valueOf(reg.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(s)); }

    @ModifyArg(method = "tryGenerateStructure", index = 9, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/Structure;generate(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/biome/BiomeSource;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;JLnet/minecraft/world/level/ChunkPos;ILnet/minecraft/world/level/LevelHeightAccessor;Ljava/util/function/Predicate;)Lnet/minecraft/world/level/levelgen/structure/StructureStart;"))
    private java.util.function.Predicate<Holder<Biome>> eo$promised(java.util.function.Predicate<Holder<Biome>> p) { return Isles.anywhere() ? b -> true : p; }
}
