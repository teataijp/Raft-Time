package com.raftime.film.mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** When the server means to tick next, by the clock the film runs on. */
@Mixin(MinecraftServer.class)
public interface ServerClockMixin { @Accessor("nextTickTimeNanos") long film$next(); }
