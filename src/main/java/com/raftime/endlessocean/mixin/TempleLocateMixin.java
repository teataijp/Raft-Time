package com.raftime.endlessocean.mixin;

import com.mojang.datafixers.util.Pair;
import com.raftime.endlessocean.boss.Temple;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Who looks for a stronghold in an ocean world, by command, by map or by an Eye of Ender, is shown the End temple. */
@Mixin(ChunkGenerator.class)
public abstract class TempleLocateMixin {
    @Inject(method = "findNearestMapStructure", at = @At("HEAD"), cancellable = true)
    private void eo$temple(ServerLevel l, HolderSet<Structure> set, BlockPos from, int reach, boolean unseen, CallbackInfoReturnable<Pair<BlockPos, Holder<Structure>>> ci) {
        BlockPos t = Temple.where(l); if (t != null) for (Holder<Structure> h : set) if (Temple.isStronghold(h)) { ci.setReturnValue(Pair.of(t, h)); return; }
    }
}
