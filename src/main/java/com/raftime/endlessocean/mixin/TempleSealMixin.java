package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.boss.Temple;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every change of a block in the world ends here, whoever makes it: picks, blasts, drills, withers, other mods. The sealed temple refuses them all. */
@Mixin(LevelChunk.class)
public abstract class TempleSealMixin {
    @Shadow @Final Level level;
    @Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
    private void eo$sealed(BlockPos p, BlockState s, boolean moved, CallbackInfoReturnable<BlockState> ci) { if (Temple.guards(level, p)) ci.setReturnValue(null); }
}
