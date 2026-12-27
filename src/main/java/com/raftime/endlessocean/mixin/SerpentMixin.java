package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.session.Serpents;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Creatures that come with a new chunk: some of the sea serpents of Ice and Fire stay away. */
@Mixin(WorldGenRegion.class)
public abstract class SerpentMixin {
    @Shadow @Final private ServerLevel level;
    @Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
    private void eo$serpents(Entity e, CallbackInfoReturnable<Boolean> ci) { if (!Serpents.made(level.getSeed(), e)) ci.setReturnValue(false); }
}
