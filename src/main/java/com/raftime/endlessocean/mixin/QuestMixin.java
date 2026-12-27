package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.raftime.endlessocean.echo.Quests;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While a player trades with one of our people, the list ends with the quest for their Echo. The villager's own list, and what is saved, never holds it. */
@Mixin(AbstractVillager.class)
public abstract class QuestMixin {
    @Shadow public abstract Player getTradingPlayer();
    @Unique private Quests.Offer endlessocean$quest; @Unique private Player endlessocean$for; @Unique private boolean endlessocean$plain;
    @Inject(method = "setTradingPlayer", at = @At("HEAD"))
    private void endlessocean$whoTrades(Player p, CallbackInfo c) { AbstractVillager v = (AbstractVillager) (Object) this; endlessocean$for = p; endlessocean$quest = p == null || v.level().isClientSide ? null : Quests.line(v, p); }
    @ModifyReturnValue(method = "getOffers", at = @At("RETURN"))
    private MerchantOffers endlessocean$withQuest(MerchantOffers own) {
        if (endlessocean$quest == null || endlessocean$plain || own == null || getTradingPlayer() != endlessocean$for) return own; MerchantOffers all = new MerchantOffers(); all.addAll(own); all.add(endlessocean$quest); return all;
    }
    @Inject(method = "addAdditionalSaveData", at = @At("HEAD")) private void endlessocean$saves(CompoundTag t, CallbackInfo c) { endlessocean$plain = true; }
    @Inject(method = "addAdditionalSaveData", at = @At("RETURN")) private void endlessocean$saved(CompoundTag t, CallbackInfo c) { endlessocean$plain = false; }
    @Inject(method = "notifyTrade", at = @At("HEAD"), cancellable = true)
    private void endlessocean$made(MerchantOffer o, CallbackInfo c) { if (Quests.made(o)) c.cancel(); }
}
