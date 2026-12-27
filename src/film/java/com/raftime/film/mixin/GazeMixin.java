package com.raftime.film.mixin;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The ships lead's guard (atm10-echoes) for every kind of Echo aboard, not the archer alone: in the film no Echo looks for anybody's eye at all. The guard's 64 blocks did not help here. */
@Pseudo @Mixin(targets = {"com.yuriscat.echowarrior.compat.entity.EgyptianArcherEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.AztecWarriorEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.JapaneseSamuraiEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.VikingBerserkerEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.RomanLegionaryEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.GuandaoWarriorEchoEntity1211"}, remap = false)
public abstract class GazeMixin {
    @Inject(method = "hasClearViewFromPlayer", at = @At("HEAD"), cancellable = true, require = 0)
    private void film$near(CallbackInfoReturnable<Boolean> c) { if (!film$told) { film$told = true; System.out.println("[FILM] an Echo's gaze is kept short: " + this); } c.setReturnValue(false); }
    @Unique private static boolean film$told;
}
