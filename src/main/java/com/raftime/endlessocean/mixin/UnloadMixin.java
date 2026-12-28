package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.raftime.endlessocean.Unloads;
import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Queue;
import java.util.function.BooleanSupplier;

/**
 * A chunk that is to be unloaded while others are still being made from it puts its unload back into the queue, and the game takes it out again at once, until the tick is over. What would free
 * the chunk is work for this very thread, which then never gets its turn: new sea stands still for minutes. So a pass handles what was there when it began, and what comes back waits for the next tick.
 */
@Mixin(ChunkMap.class)
public abstract class UnloadMixin {
    @Unique private int eo$left;
    @Inject(method = "processUnloads", at = @At("HEAD"))
    private void eo$pass(BooleanSupplier time, CallbackInfo ci) { eo$left = -1; }
    @WrapOperation(method = "processUnloads", at = @At(value = "INVOKE", target = "Ljava/util/Queue;poll()Ljava/lang/Object;"))
    private Object eo$once(Queue<?> q, Operation<Object> op) {
        if (Unloads.CIRCLE) return op.call(q);
        if (eo$left < 0) eo$left = q.size(); // counted when the loop begins: the pass has just added the chunks nobody asks for any more
        if (eo$left-- > 0) return op.call(q);
        if (!q.isEmpty()) Unloads.waited++; return null;
    }
}
