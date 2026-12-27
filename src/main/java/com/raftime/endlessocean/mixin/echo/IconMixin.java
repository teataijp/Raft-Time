package com.raftime.endlessocean.mixin.echo;

import com.raftime.endlessocean.echo.Heroes;
import com.yuriscat.echowarrior.compat.item.EchoSummonerItem1211;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** With Shift held a summoner shows whose relic is in it, by one of six pictures of the mod. For ours it keeps its own look. */
@Mixin(targets = "com.yuriscat.echowarrior.compat.client.SummonerRelicIconProperty1211", remap = false)
public abstract class IconMixin {
    @Inject(method = "selectedRelicIcon", at = @At("HEAD"), cancellable = true)
    private static void endlessocean$icon(ItemStack summoner, CallbackInfoReturnable<Float> c) { if (Heroes.of(EchoSummonerItem1211.relicStack(summoner)) != null) c.setReturnValue(0f); }
}
