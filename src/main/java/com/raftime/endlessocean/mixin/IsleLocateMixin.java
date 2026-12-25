package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.datafixers.util.Pair;
import com.raftime.endlessocean.isles.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;

/** /locate, treasure and explorer maps, and every mod that asks the game where a structure is: answered from the book of buildings and the chart, never by making chunks. */
@Mixin(ChunkGenerator.class)
public abstract class IsleLocateMixin {
    @WrapMethod(method = "findNearestMapStructure")
    private Pair<BlockPos, Holder<Structure>> eo$book(ServerLevel l, HolderSet<Structure> wanted, BlockPos from, int radius, boolean unseen, Operation<Pair<BlockPos, Holder<Structure>>> op) {
        Atlas a = Isles.of(l); if (a == null) return op.call(l, wanted, from, radius, unseen);
        // Eyes of Ender lead to the End temple first, whatever other buildings a pack has added to what they look for
        BlockPos t = com.raftime.endlessocean.boss.Temple.where(l); if (t != null) for (Holder<Structure> h : wanted) if (h.unwrapKey().map(k -> k.location().getPath().contains("stronghold")).orElse(false) || h.is(net.minecraft.tags.StructureTags.EYE_OF_ENDER_LOCATED)) return Pair.of(t, h);
        Pair<BlockPos, Holder<Structure>> got = a.book.find(l, wanted, from, radius, unseen); if (got != null) return got;
        Isles.searching(true); try { return op.call(l, wanted, from, Math.min(radius, 4), unseen); } finally { Isles.searching(false); } // placements only a mod knows how to read
    }
}
