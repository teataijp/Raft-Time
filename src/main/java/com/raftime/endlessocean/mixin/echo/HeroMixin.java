package com.raftime.endlessocean.mixin.echo;

import com.raftime.endlessocean.echo.Cast;
import com.yuriscat.echowarrior.compat.EchoHeroType1211;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.*;

/** Echo Warrior's list of heroes goes on with our sixty. */
@Mixin(value = EchoHeroType1211.class, remap = false)
public abstract class HeroMixin {
    @Shadow @Final @Mutable private static EchoHeroType1211[] $VALUES;
    @Invoker("<init>") private static EchoHeroType1211 endlessocean$hero(String constant, int place, String id, double health, double attack, double armor, double speed, double steady, int interval, int skills) { throw new AssertionError(); }

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void endlessocean$join(CallbackInfo c) {
        List<EchoHeroType1211> all = new ArrayList<>(Arrays.asList($VALUES));
        for (Cast.Hero h : Cast.ALL) all.add(endlessocean$hero(h.id(), all.size(), h.id(), h.health(), h.attack(), h.armor(), h.speed(), h.steady(), h.interval(), Cast.SKILLS));
        $VALUES = all.toArray(EchoHeroType1211[]::new);
    }
}
