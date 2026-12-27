package com.raftime.endlessocean.mixin;

import net.minecraft.server.level.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Asks for a chunk that is in memory, however far it is, without making or loading one. */
@Mixin(ChunkMap.class)
public interface ChunkMapAccess { @Invoker("getVisibleChunkIfPresent") ChunkHolder eo$holder(long p); }
