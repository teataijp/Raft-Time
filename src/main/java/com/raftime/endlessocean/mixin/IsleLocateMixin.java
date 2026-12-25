package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.datafixers.util.Pair;
import com.raftime.endlessocean.isles.Isles;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;

/** Lets /locate and explorer maps find the buildings we settled on islands, which no spacing grid knows about. */
@Mixin(ChunkGenerator.class)
public abstract class IsleLocateMixin {
    @WrapMethod(method = "findNearestMapStructure")
    private Pair<BlockPos, Holder<Structure>> eo$islandsToo(ServerLevel l, HolderSet<Structure> wanted, BlockPos from, int radius, boolean unknownOnly, Operation<Pair<BlockPos, Holder<Structure>>> op) {
        Isles.searching(true);
        try { return eo$search(l, wanted, from, radius, unknownOnly, op); } finally { Isles.searching(false); }
    }
    private static Pair<BlockPos, Holder<Structure>> eo$search(ServerLevel l, HolderSet<Structure> wanted, BlockPos from, int radius, boolean unknownOnly, Operation<Pair<BlockPos, Holder<Structure>>> op) {
        Pair<BlockPos, Holder<Structure>> isle = Isles.locate(l, wanted, from, unknownOnly); if (isle == null) return op.call(l, wanted, from, radius, unknownOnly);
        // the radius counts grid cells of 20 chunks or more: no need to search the open sea beyond what we already have
        double d = eo$far(isle, from); Pair<BlockPos, Holder<Structure>> wild = op.call(l, wanted, from, Math.min(radius, (int) (d / 320) + 1), unknownOnly);
        if (wild != null && eo$far(wild, from) <= d) return wild;
        if (unknownOnly) Isles.markFound(l, isle); return isle;
    }
    private static double eo$far(Pair<BlockPos, Holder<Structure>> p, BlockPos o) { return Math.hypot(p.getFirst().getX() - o.getX(), p.getFirst().getZ() - o.getZ()); }
}
