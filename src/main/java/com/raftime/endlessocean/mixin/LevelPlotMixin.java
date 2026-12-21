package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.ship.ShipStructure;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LevelPlot.class, remap = false)
public abstract class LevelPlotMixin {
    @Shadow public abstract SubLevel getSubLevel();
    @Inject(method = "onBlockChange", at = @At("TAIL"))
    private void eo$changed(BlockPos pos, BlockState state, CallbackInfo ci) { if (getSubLevel() != null) ShipStructure.changed(getSubLevel(), pos.immutable(), state); }
}
