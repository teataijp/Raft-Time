package com.raftime.endlessocean.mixin.echo;

import com.raftime.endlessocean.echo.Heroes;
import com.yuriscat.echowarrior.compat.item.EchoRelicState1211;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The screen's one gauge shows how far our one active skill has recovered, in thousandths. */
@Mixin(value = EchoRelicState1211.class, remap = false)
public abstract class RelicMixin {
    @Inject(method = "activeSkillCharges", at = @At("HEAD"), cancellable = true)
    private static void endlessocean$charges(ItemStack relic, long now, CallbackInfoReturnable<Integer> c) { if (Heroes.of(relic) != null) c.setReturnValue(0); }
    @Inject(method = "activeSkillMaximumCharges", at = @At("HEAD"), cancellable = true)
    private static void endlessocean$most(ItemStack relic, CallbackInfoReturnable<Integer> c) { if (Heroes.of(relic) != null) c.setReturnValue(0); }
    @Inject(method = "activeSkillChargeProgress", at = @At("HEAD"), cancellable = true)
    private static void endlessocean$progress(ItemStack relic, long now, CallbackInfoReturnable<Integer> c) { if (Heroes.of(relic) != null) c.setReturnValue(Heroes.gauge(relic, now)); }
}
