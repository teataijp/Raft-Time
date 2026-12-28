package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import net.minecraft.server.level.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Queue;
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

    // measuring: is it the same while the server runs? With the guard an unload that puts itself back waits for the next tick instead of going round until the tick is over
    @Unique private int eo$left;
    @Inject(method = "processUnloads", at = @At("HEAD")) private void eo$pass(BooleanSupplier time, CallbackInfo ci) { eo$left = -1; }
    @WrapOperation(method = "processUnloads", at = @At(value = "INVOKE", target = "Ljava/util/Queue;poll()Ljava/lang/Object;"))
    private Object eo$once(Queue<?> q, Operation<Object> op) { if (com.raftime.endlessocean.test.SeaWatch.guard) { if (eo$left < 0) eo$left = q.size(); if (eo$left-- <= 0) return null; } return op.call(q); }
    @Inject(method = "scheduleUnload", at = @At("HEAD")) private void eo$count(long p, ChunkHolder h, CallbackInfo ci) { if (com.raftime.endlessocean.test.SeaWatch.on) com.raftime.endlessocean.test.SeaWatch.back(level, p, h); }
}
