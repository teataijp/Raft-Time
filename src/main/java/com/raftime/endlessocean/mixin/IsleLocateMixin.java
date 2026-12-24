package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Pair;
import com.raftime.endlessocean.isles.Isles;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets /locate and explorer maps find the buildings we settled on islands, which no spacing grid knows about. */
@Mixin(ChunkGenerator.class)
public abstract class IsleLocateMixin {
    @ModifyReturnValue(method = "findNearestMapStructure", at = @At("RETURN"))
    private Pair<BlockPos, Holder<Structure>> eo$islandsToo(Pair<BlockPos, Holder<Structure>> found, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) HolderSet<Structure> wanted, @Local(argsOnly = true) BlockPos from, @Local(argsOnly = true) boolean unknownOnly) { return Isles.locate(level, wanted, from, unknownOnly, found); }
}
