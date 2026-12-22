package com.raftime.endlessocean.mixin;

import net.minecraft.server.level.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

import java.util.function.BooleanSupplier;

/**
 * While the server stops, chunk unloading gets unlimited time. A chunk that is still generating requeues its own unload,
 * so that loop never returns to the main thread work the chunk is waiting for and the server hangs. Giving each pass a
 * short time limit lets the two alternate; the stop loop repeats until every chunk is done, so nothing is skipped.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkStopMixin {
    @Shadow @Final ServerLevel level;
    @ModifyVariable(method = "processUnloads", at = @At("HEAD"), argsOnly = true)
    private BooleanSupplier eo$limit(BooleanSupplier time) {
        if (level.getServer().isRunning()) return time;
        long end = System.nanoTime() + 50_000_000L;
        return () -> System.nanoTime() < end && time.getAsBoolean();
    }
}
