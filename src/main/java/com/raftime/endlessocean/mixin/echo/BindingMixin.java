package com.raftime.endlessocean.mixin.echo;

import com.raftime.endlessocean.echo.*;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1211;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A summoner that holds a relic of ours calls a creature of ours. */
@Mixin(value = EchoBindingSystem1211.class, remap = false)
public abstract class BindingMixin {
    @Inject(method = "createHero", at = @At("HEAD"), cancellable = true)
    private static void endlessocean$create(ServerLevel l, ItemStack relic, CallbackInfoReturnable<EchoWarriorEntity1211> c) { Cast.Hero h = Heroes.of(relic); if (h != null) c.setReturnValue(Heroes.create(l, h)); }
}
