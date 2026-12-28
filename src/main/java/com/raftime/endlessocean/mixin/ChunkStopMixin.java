package com.raftime.endlessocean.mixin;

import net.minecraft.server.level.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/**
 * While the server stops, a chunk that is still loading requeues its own unload without end, and the stop loop only runs
 * chunk work when it has time left, which it then never has. The chunk waits for work that never runs and the server hangs
 * before the last save. So during a stop each unloading pass is short, and is followed by a turn for that waiting work.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkStopMixin {
    @Shadow @Final ServerLevel level;
    @ModifyVariable(method = "processUnloads", at = @At("HEAD"), argsOnly = true)
    private BooleanSupplier eo$limit(BooleanSupplier time) {
        if (level.getServer().isRunning()) return time;
        long end = System.nanoTime() + 10_000_000L;
        return () -> System.nanoTime() < end && time.getAsBoolean();
    }

    @Inject(method = "processUnloads", at = @At("TAIL"))
    private void eo$turn(BooleanSupplier time, CallbackInfo ci) {
        if (level.getServer().isRunning()) return;
        long end = System.nanoTime() + 50_000_000L;
        while (System.nanoTime() < end && level.getChunkSource().pollTask()) {}
    }
}
