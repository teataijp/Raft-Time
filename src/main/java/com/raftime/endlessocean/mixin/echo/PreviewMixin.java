package com.raftime.endlessocean.mixin.echo;

import com.raftime.endlessocean.echo.*;
import com.yuriscat.echowarrior.compat.EchoHeroType1211;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The figure in the mod's own window. */
@Mixin(targets = "com.yuriscat.echowarrior.compat.client.LegacyGearPlatform", remap = false)
public abstract class PreviewMixin {
    @Inject(method = "preview", at = @At("HEAD"), cancellable = true)
    private static void endlessocean$figure(EchoHeroType1211 hero, ClientLevel l, CallbackInfoReturnable<LivingEntity> c) { Cast.Hero h = Heroes.of(hero); if (h != null) c.setReturnValue(Heroes.create(l, h).livingEntity()); }
}
