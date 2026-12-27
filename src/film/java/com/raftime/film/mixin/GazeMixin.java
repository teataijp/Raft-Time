package com.raftime.film.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The ships lead's guard (atm10-echoes) for every kind of Echo aboard, not the archer alone: beyond 64 blocks nobody meets anybody's eye, and nothing is searched. */
@Pseudo @Mixin(targets = {"com.yuriscat.echowarrior.compat.entity.EgyptianArcherEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.AztecWarriorEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.JapaneseSamuraiEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.VikingBerserkerEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.RomanLegionaryEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.GuandaoWarriorEchoEntity1211"}, remap = false)
public abstract class GazeMixin {
    @Inject(method = "hasClearViewFromPlayer", at = @At("HEAD"), cancellable = true, require = 0)
    private void film$near(Player p, Vec3 head, CallbackInfoReturnable<Boolean> c) { if (p.getEyePosition().distanceToSqr(head) > 4096) c.setReturnValue(false); }
}
