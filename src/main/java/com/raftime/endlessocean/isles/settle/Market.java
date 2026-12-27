package com.raftime.endlessocean.isles.settle;

import com.google.gson.*;
import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.isles.Isles;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.item.trading.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * The strong wares of the market island and the coin traders, read from data/endlessocean/echoes/market.json (tools/echoes/trades.py writes it). Stock and
 * restocking are the game's own; prices never move. Something that does not exist is left out with a word in the log.
 */
public final class Market {
    private Market() {}
    private static JsonObject data; private static final Set<String> TOLD = new HashSet<>(); private static final String TAG = "endlessocean.coin_trader";
    private static synchronized JsonObject data() {
        if (data == null) try (InputStream in = Market.class.getResourceAsStream("/data/" + EndlessOcean.ID + "/echoes/market.json"); Reader r = new InputStreamReader(Objects.requireNonNull(in, "market.json"), StandardCharsets.UTF_8)) { data = JsonParser.parseReader(r).getAsJsonObject(); } catch (IOException e) { throw new UncheckedIOException(e); } return data;
    }
    public static Set<String> titles() { return data().getAsJsonObject("traders").keySet(); }
    public static boolean has(String title) { return data().getAsJsonObject("traders").has(title); }
    /** The job of the game whose work block somebody with this title needs. */
    public static String job(String title) { return data().getAsJsonObject("traders").getAsJsonObject(title).get("job").getAsString(); }
    /** "high" for strong wares, "coin" for papers against gold coins. */
    public static String role(String title) { return data().getAsJsonObject("traders").getAsJsonObject(title).get("role").getAsString(); }
    public static MerchantOffers of(String title) { return offers(data().getAsJsonObject("traders").getAsJsonObject(title).getAsJsonArray("wares")); }
    /** What a travelling coin trader has, all kinds of papers in turn. */
    public static MerchantOffers travelling() { return offers(data().getAsJsonArray("travelling")); }

    private static MerchantOffers offers(JsonArray a) { MerchantOffers o = new MerchantOffers(); var s = ServerLifecycleHooks.getCurrentServer(); if (s != null) for (JsonElement e : a) { MerchantOffer m = offer(e.getAsJsonObject(), s.registryAccess()); if (m != null) o.add(m); } return o; }
    private static MerchantOffer offer(JsonObject o, HolderLookup.Provider r) {
        JsonArray pay = o.getAsJsonArray("pay"); JsonObject g = o.getAsJsonObject("get"); Item a = item(pay.get(0)), b = pay.size() > 1 ? item(pay.get(1)) : null, c = item(g); if (a == null || c == null || pay.size() > 1 && b == null) return null;
        ItemStack out = new ItemStack(c, g.get("count").getAsInt()); if (g.has("potion")) { var p = r.lookupOrThrow(Registries.POTION).get(ResourceKey.create(Registries.POTION, ResourceLocation.withDefaultNamespace(g.get("potion").getAsString()))); if (p.isEmpty()) return null; out.set(DataComponents.POTION_CONTENTS, new PotionContents(p.get())); }
        if (g.has("flight")) out.set(DataComponents.FIREWORKS, new Fireworks(g.get("flight").getAsInt(), List.of()));
        if (g.has("ench")) for (var e : g.getAsJsonObject("ench").entrySet()) { var h = r.lookupOrThrow(Registries.ENCHANTMENT).get(ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.withDefaultNamespace(e.getKey()))); if (h.isEmpty()) { missing(e.getKey()); return null; } out.enchant(h.get(), e.getValue().getAsInt()); }
        return new MerchantOffer(cost(a, pay.get(0)), b == null ? Optional.empty() : Optional.of(cost(b, pay.get(1))), out, o.get("stock").getAsInt(), 1, 0);
    }
    private static ItemCost cost(Item i, JsonElement e) { return new ItemCost(i, e.getAsJsonObject().get("count").getAsInt()); }
    private static Item item(JsonElement e) { String n = e.getAsJsonObject().get("item").getAsString(); Item i = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(n)).orElse(null); if (i == null) missing(n); return i; }
    private static void missing(String n) { if (TOLD.add(n)) Isles.LOG.warn("[Market] There is no {}; the wares with it are left out", n); }

    /** Now and then the wandering trader who turns up somewhere brings two of the papers. */
    @SubscribeEvent
    public static void arrives(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel l) || !(e.getEntity() instanceof WanderingTrader w) || w.getTags().contains(TAG) || w.getRandom().nextDouble() >= com.raftime.endlessocean.EOConfig.COIN_TRADER.get()) return; coins(w);
    }
    public static void coins(WanderingTrader w) { MerchantOffers all = travelling(); if (all.isEmpty()) return; w.addTag(TAG); int k = w.getRandom().nextInt(all.size()); MerchantOffers o = w.getOffers(); for (int i = 0; i < Math.min(2, all.size()); i++) o.add(all.get((k + i) % all.size())); if (!w.hasCustomName()) w.setCustomName(Component.translatable("endlessocean.trader.travelling")); }
}
