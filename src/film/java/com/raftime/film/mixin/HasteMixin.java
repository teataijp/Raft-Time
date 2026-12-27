package com.raftime.film.mixin;

import com.raftime.film.Reel;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Work that a tick does "as long as there is time left" would never end while the film's clock stands still: it gets a real twentieth of a second. */
@Mixin(MinecraftServer.class)
public abstract class HasteMixin { @Inject(method = "haveTime", at = @At("HEAD"), cancellable = true) private void film$haste(CallbackInfoReturnable<Boolean> c) { if (Reel.late()) c.setReturnValue(false); } }
