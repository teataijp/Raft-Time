package com.raftime.film.mixin;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The captain wears a skin of our own; an offline account has none. */
@Mixin(AbstractClientPlayer.class)
public abstract class SkinMixin {
    private static final PlayerSkin film$captain = new PlayerSkin(ResourceLocation.fromNamespaceAndPath("eofilm", "textures/captain.png"), null, null, null, PlayerSkin.Model.WIDE, true);
    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true) private void film$skin(CallbackInfoReturnable<PlayerSkin> c) { c.setReturnValue(film$captain); }
}
