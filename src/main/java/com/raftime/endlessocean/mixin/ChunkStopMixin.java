package com.raftime.endlessocean.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.server.level.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * While the server stops, chunk unloading gets unlimited time. A chunk that is still generating requeues its own unload,
 * so that loop never returns to the main thread work the chunk is waiting for and the server hangs. Giving each pass a
 * short time limit lets the two alternate; the stop loop repeats until every chunk is done, so nothing is skipped.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkStopMixin {
    @Shadow @Final ServerLevel level;
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<ChunkHolder> updatingChunkMap;
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<ChunkHolder> pendingUnloads;
    @Shadow @Final private Queue<Runnable> unloadQueue;
    @Unique private long eo$since, eo$said;
    @ModifyVariable(method = "processUnloads", at = @At("HEAD"), argsOnly = true)
    private BooleanSupplier eo$limit(BooleanSupplier time) {
        if (level.getServer().isRunning()) return time;
        long now = System.currentTimeMillis();
        if (eo$since == 0) eo$since = now;
        if (now - eo$since > 8000 && now - eo$said > 8000) {
            eo$said = now;
            StringBuilder b = new StringBuilder("[Endless Ocean] still unloading " + level.dimension().location() + ": active " + updatingChunkMap.size() + ", unloading " + pendingUnloads.size() + ", queued " + unloadQueue.size());
            for (var map : List.of(updatingChunkMap, pendingUnloads)) map.values().stream().limit(4).forEach(h -> b.append("\n   ").append(h.getClass().getSimpleName()).append(' ').append(h.getPos()).append(" level ").append(h.getTicketLevel()).append(" status ").append(h.getPersistedStatus()).append(" generating ").append(h.getGenerationRefCount()).append(" ready ").append(h.isReadyForSaving()));
            System.out.println(b);
            if (!updatingChunkMap.isEmpty()) com.raftime.endlessocean.test.GenProbe.dump(this);
        }
        long end = System.nanoTime() + 50_000_000L;
        return () -> System.nanoTime() < end && time.getAsBoolean();
    }
}
