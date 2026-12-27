package com.raftime.endlessocean.mixin.echo;

import com.yuriscat.echowarrior.compat.entity.EgyptianArcherEchoEntity1211;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The mod's archer looks every tick whether any player of the world, however far away, looks her in the eye, and loads or makes every chunk
 * between them to find out. At sea players sail thousands of blocks apart, and somebody aboard may be counted at the ship's blocks, millions of
 * blocks away. Beyond 64 blocks nobody meets anybody's eye.
 */
@Mixin(value = EgyptianArcherEchoEntity1211.class, remap = false)
public abstract class GazeMixin {
    @Inject(method = "hasClearViewFromPlayer", at = @At("HEAD"), cancellable = true)
    private void endlessocean$near(Player p, Vec3 head, CallbackInfoReturnable<Boolean> c) { if (p.getEyePosition().distanceToSqr(head) > 4096) c.setReturnValue(false); }
}
