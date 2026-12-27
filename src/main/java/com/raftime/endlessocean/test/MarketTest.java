package com.raftime.endlessocean.test;

import com.google.gson.*;
import com.raftime.endlessocean.*;
import com.raftime.endlessocean.isles.settle.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.item.trading.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.io.InputStreamReader;
import java.util.*;

/** The wares of the market traders, the coin traders and the things the sixty ask for (-Dendlessocean.markettest=true): all there, sound, for sale as often as they say, and no way to make money. */
public final class MarketTest {
    private MarketTest() {}
    private static int checks, failed; private static MinecraftServer srv; private static ServerLevel l;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static JsonObject read(String n) throws Exception { try (var r = new InputStreamReader(MarketTest.class.getResourceAsStream("/data/endlessocean/echoes/" + n + ".json"), java.nio.charset.StandardCharsets.UTF_8)) { return JsonParser.parseReader(r).getAsJsonObject(); } }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) { srv = e.getServer(); l = srv.overworld(); try { quests(); wares(); money(); travelling(); } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t.toString()); } System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.halt(false); }

    private static void quests() throws Exception {
        List<String> bad = new ArrayList<>(); Set<String> items = new HashSet<>(); JsonObject q = read("quests"); for (var e : q.entrySet()) { String n = e.getValue().getAsJsonObject().get("item").getAsString(); int c = e.getValue().getAsJsonObject().get("count").getAsInt(); Item i = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(n)).orElse(null); if (i == null) bad.add(e.getKey() + " asks for " + n + ", which does not exist"); else if (c < 1 || c > i.getDefaultMaxStackSize()) bad.add(e.getKey() + " asks for " + c + " " + n + ", a stack is " + i.getDefaultMaxStackSize()); if (!items.add(n)) bad.add(n + " twice"); }
        check("sixty people ask for sixty different things that exist and fit in a slot", q.size() == 60 && bad.isEmpty(), q.size() + " " + bad);
    }
    private static void wares() throws Exception {
        JsonObject all = read("market").getAsJsonObject("traders"); List<String> bad = new ArrayList<>(); int n = 0, coins = 0; Set<Item> papers = new HashSet<>();
        for (String t : Market.titles()) {
            JsonArray want = all.getAsJsonObject(t).getAsJsonArray("wares"); MerchantOffers o = Wares.of(t, "temperate"); n += o.size(); if (o.size() != want.size()) bad.add(t + " has " + o.size() + " of " + want.size()); if (BuiltInRegistries.VILLAGER_PROFESSION.getOptional(ResourceLocation.withDefaultNamespace(Market.job(t))).isEmpty()) bad.add(t + " has no job " + Market.job(t));
            for (int i = 0; i < Math.min(o.size(), want.size()); i++) { MerchantOffer m = o.get(i); JsonObject g = want.get(i).getAsJsonObject().getAsJsonObject("get"); ItemStack r = m.getResult(); String name = t + " " + r.getHoverName().getString();
                if (m.getBaseCostA().getCount() > m.getBaseCostA().getMaxStackSize() || m.getCostB().getCount() > Math.max(1, m.getCostB().getMaxStackSize())) bad.add(name + ": the price does not fit in a slot"); if (r.getCount() > r.getMaxStackSize()) bad.add(name + ": more than a stack"); if (m.getPriceMultiplier() != 0) bad.add(name + ": the price moves");
                if (g.has("potion") && r.getOrDefault(DataComponents.POTION_CONTENTS, net.minecraft.world.item.alchemy.PotionContents.EMPTY).potion().isEmpty()) bad.add(name + ": an empty bottle"); if (g.has("ench")) { ItemEnchantments x = EnchantmentHelper.getEnchantmentsForCrafting(r); if (x.size() != g.getAsJsonObject("ench").size()) bad.add(name + ": " + x.size() + " enchantments"); List<Holder<Enchantment>> h = List.copyOf(x.keySet()); for (var a : h) { if (x.getLevel(a) > a.value().getMaxLevel()) bad.add(name + ": level too high"); if (!r.is(Items.ENCHANTED_BOOK) && !a.value().canEnchant(r)) bad.add(name + ": " + a.getRegisteredName() + " does not belong on it"); for (var b : h) if (a != b && !Enchantment.areCompatible(a, b)) bad.add(name + ": " + a.getRegisteredName() + " with " + b.getRegisteredName()); } }
                if (BuiltInRegistries.ITEM.getKey(r.getItem()).getPath().startsWith("upgrade_")) { papers.add(r.getItem()); if (!m.getBaseCostA().is(Reg.GOLD_COIN.get()) || !Market.role(t).equals("coin")) bad.add(name + ": a paper without coins"); } else if (Market.role(t).equals("coin") && i == 0) bad.add(name + ": a coin trader begins with a paper"); }
            if (Market.role(t).equals("coin")) coins++;
        }
        check("every trader has every ware, whole and allowed", bad.isEmpty() && n > 80, Market.titles().size() + " traders, " + n + " wares " + bad); check("three to five coin traders sell all four papers", coins >= 3 && coins <= 5 && papers.size() == 4, coins + " traders, " + papers.size() + " papers");
        // a real villager: buys until the stock is out, restocks, sells again
        Villager v = EntityType.VILLAGER.create(l); v.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.LIBRARIAN, 5)); v.setVillagerXp(250); v.setOffers(Wares.of("grand_librarian", "")); MerchantOffer m = v.getOffers().get(0); ItemStack em = new ItemStack(Items.EMERALD, 64), b = new ItemStack(Items.BOOK, 64); int sold = 0; for (int i = 0; i < 10 && !m.isOutOfStock(); i++) { em.setCount(64); if (m.take(em, b)) { v.notifyTrade(m); sold++; } }
        boolean out = m.isOutOfStock(); int price = m.getCostA().getCount(); v.restock(); check("stock runs out, comes back, and the price stays", sold == 3 && out && !m.isOutOfStock() && m.getCostA().getCount() == price && v.getOffers().size() == 6 && b.getCount() == 61, sold + " sold, out " + out + ", again " + !m.isOutOfStock() + ", price " + price + " then " + m.getCostA().getCount() + ", " + v.getOffers().size() + " wares");
        var t = v.saveWithoutId(new net.minecraft.nbt.CompoundTag()); Villager w = EntityType.VILLAGER.create(l); w.load(t); check("wares are kept with the save", w.getOffers().size() == 6 && ItemStack.isSameItemSameComponents(w.getOffers().get(0).getResult(), m.getResult()), w.getOffers().size() + " wares");
    }
    /** What everything costs at least, in emeralds, when bought here or from the game's villagers and crafted on; and whether anybody pays more for it. A diamond counts as the emerald a toolsmith gives for it. */
    private static void money() {
        Map<String, Double> without = ways(false), with = ways(true); List<String> bad = new ArrayList<>(); String at = ""; double least = 1e9; for (var e : with.entrySet()) { if (e.getValue() < least) { least = e.getValue(); at = e.getKey(); } if (e.getValue() < 1.1 && e.getValue() < without.getOrDefault(e.getKey(), 1e9) - 1e-9) bad.add(e.getKey() + " costs " + e.getValue() + " for each emerald, " + without.get(e.getKey()) + " without the market"); }
        check("the market opens no way to make money", bad.isEmpty() && least >= 1 && with.size() > 40, with.size() + " purchases; the best way back is " + at + " and costs " + String.format(Locale.ROOT, "%.2f", least) + " for each emerald " + bad);
    }
    /** Each purchase of somebody and what it costs to serve it, for one emerald. */
    private static Map<String, Double> ways(boolean market) {
        Map<Item, Double> cost = new HashMap<>(); cost.put(Items.EMERALD, 1.0); cost.put(Items.DIAMOND, 1.0); List<MerchantOffer> all = new ArrayList<>(); for (String t : Wares.titles()) if (market || !Market.has(t)) all.addAll(Wares.of(t, "temperate")); if (market) all.addAll(Market.travelling()); Villager v = EntityType.VILLAGER.create(l); v.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.FARMER, 5)); var rnd = net.minecraft.util.RandomSource.create(5);
        VillagerTrades.TRADES.values().forEach(a -> a.values().forEach(x -> { for (var t : x) if (!t.getClass().getName().contains("TreasureMap")) for (int i = 0; i < 8; i++) { MerchantOffer o = t.getOffer(v, rnd); if (o != null) all.add(o); } }));
        boolean more = true; for (int n = 0; more && n < 40; n++) { more = false; for (MerchantOffer o : all) { if (o.getResult().is(Items.EMERALD)) continue; double c = price(cost, o.getBaseCostA()) + price(cost, o.getCostB()); more |= lower(cost, o.getResult(), c); }
            for (RecipeHolder<?> h : srv.getRecipeManager().getRecipes()) { ItemStack r = h.value().getResultItem(l.registryAccess()); if (r.isEmpty() || h.value().getIngredients().isEmpty()) continue; double c = 0; for (Ingredient i : h.value().getIngredients()) { if (i.isEmpty()) continue; double best = 1e9; for (ItemStack s : i.getItems()) best = Math.min(best, cost.getOrDefault(s.getItem(), 1e9)); c += best; } more |= lower(cost, r, c); } }
        Map<String, Double> out = new TreeMap<>(); for (MerchantOffer o : all) if (o.getResult().is(Items.EMERALD) && !o.getBaseCostA().is(Items.DIAMOND)) { double c = price(cost, o.getBaseCostA()) + price(cost, o.getCostB()); if (c < 1e8) out.merge(o.getBaseCostA() + " for " + o.getResult().getCount(), c / o.getResult().getCount(), Math::min); } return out;
    }
    private static double price(Map<Item, Double> cost, ItemStack s) { return s.isEmpty() ? 0 : cost.getOrDefault(s.getItem(), 1e9) * s.getCount(); }
    private static boolean lower(Map<Item, Double> cost, ItemStack r, double c) { double each = c / r.getCount(); if (c > 1e8 || each >= cost.getOrDefault(r.getItem(), 1e9) - 1e-9 || r.is(Items.DIAMOND)) return false; cost.put(r.getItem(), each); return true; }

    private static void travelling() {
        l.setChunkForced(0, 0, true); l.getChunk(0, 0); int coin = 0; boolean good = true; double was = EOConfig.COIN_TRADER.get(); EOConfig.COIN_TRADER.set(0.2);
        for (int i = 0; i < 400; i++) { WanderingTrader w = EntityType.WANDERING_TRADER.create(l); w.moveTo(8, 200, 8); l.addFreshEntity(w); int n = w.getOffers().size(), p = 0; for (MerchantOffer o : w.getOffers()) if (o.getBaseCostA().is(Reg.GOLD_COIN.get())) p++; if (p > 0) coin++; good &= p == 0 || p == 2 && n > 4 && w.hasCustomName(); w.discard(); } EOConfig.COIN_TRADER.set(was);
        check("one wandering trader in five brings two papers beside the usual wares", good && coin > 45 && coin < 120, coin + " of 400");
        EOConfig.COIN_TRADER.set(1.0); WanderingTrader w = EntityType.WANDERING_TRADER.create(l); w.moveTo(8, 200, 8); l.addFreshEntity(w); int n = w.getOffers().size(); var t = w.saveWithoutId(new net.minecraft.nbt.CompoundTag()); w.discard(); WanderingTrader x = EntityType.WANDERING_TRADER.create(l); x.load(t); l.addFreshEntity(x); check("and gets no more of them when loaded again", x.getOffers().size() == n, n + " then " + x.getOffers().size()); x.discard(); EOConfig.COIN_TRADER.set(was);
    }
}
