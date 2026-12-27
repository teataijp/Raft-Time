package com.raftime.endlessocean.isles.settle;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.trading.*;

import java.util.*;

/**
 * What the people of the islands buy and sell: useful things at small prices, nothing that skips a stage of the game, and one speciality of the region from the head of
 * the village. "2>4 rope" sells four for two emeralds, "16 cod>1" buys sixteen for one. SettlementTest proves that no chain of trades and recipes makes money.
 */
public final class Wares {
    private Wares() {}
    private static final String EO = "endlessocean:";
    private static final Map<String, String> SHOPS = new HashMap<>(), SPECIAL = new HashMap<>();
    private static void shop(String title, String wares) { SHOPS.put(title, wares); }
    static {
        // boats and the shore
        shop("shipwright", "1>3 " + EO + "rope;3>1 oak_boat;2>4 " + EO + "foundation;4>1 " + EO + "paddle;5>1 " + EO + "repair_hammer;10 honeycomb>1"); shop("boatbuilder", "1>3 " + EO + "rope;3>1 bamboo_raft;4>1 jungle_boat;4>1 " + EO + "paddle;10 honeycomb>1");
        shop("sailmaker", "1>3 " + EO + "rope;4>1 " + EO + "sail;1>2 white_carpet;2>1 white_banner;18 string>1"); shop("ferryman", "3>1 mangrove_boat;1>1 lantern;5>1 compass;1>1 decorated_pot;1 nautilus_shell>2");
        shop("fisher", "1>4 cooked_cod;3>1 fishing_rod;1>1 bucket;14 cod>1;12 salmon>1"); shop("fishmonger", "1>5 cooked_cod;1>4 cooked_salmon;14 cod>1;12 salmon>1"); shop("smoker", "1>4 cooked_salmon;1>5 cooked_cod;14 cod>1;16 charcoal>1");
        shop("pearl_diver", "1>4 sea_pickle;4>1 potion:water_breathing;2>2 tube_coral;1 nautilus_shell>2;12 kelp>1"); shop("shell_trader", "1>3 bone_meal;2>2 fire_coral;2>2 brain_coral;6 tropical_fish>1;1 nautilus_shell>2");
        // field, wood and hive
        shop("grocer", "1>6 bread;1>5 baked_potato;2>1 cake;22 wheat>1;24 carrot>1"); shop("fruit_seller", "1>4 cookie;1>3 apple;1>2 pumpkin_pie;14 cocoa_beans>1;5 melon>1"); shop("date_seller", "1>3 apple;1>5 bread;1>1 rabbit_stew;22 wheat>1;24 sweet_berries>1");
        shop("cheesemonger", "1>1 mushroom_stew;1>5 bread;2>1 cake;22 wheat>1;16 beetroot>1"); shop("mushroom_grower", "1>4 brown_mushroom;1>4 red_mushroom;1>4 glow_lichen;1>4 moss_block;16 bone_meal>1"); shop("beekeeper", "2>3 honey_bottle;1>4 candle;5>1 beehive;24 dandelion>1;24 poppy>1");
        shop("herbalist", "3>1 potion:healing;1>3 glow_berries;2>1 fermented_spider_eye;12 lily_pad>1;8 spider_eye>1"); shop("brewer", "3>1 potion:healing;4>1 potion:swiftness;1>4 glass_bottle;24 nether_wart>1;4 magma_cream>1"); shop("trap_maker", "1>6 scaffolding;3>1 lead;3>1 fishing_rod;18 string>1;10 slime_ball>1");
        shop("cook", "1>4 cooked_mutton;1>1 rabbit_stew;1>5 baked_potato;16 charcoal>1;9 mutton>1");
        // cloth and hides
        shop("shepherd", "1>3 light_gray_wool;2>1 shears;3>1 gray_bed;20 white_wool>1;20 black_wool>1"); shop("wool_trader", "1>3 brown_wool;1>5 brown_carpet;2>1 brown_banner;20 white_wool>1;18 string>1"); shop("outfitter", "4>1 leather_boots;4>1 leather_helmet;1>5 white_carpet;1>1 campfire;18 string>1");
        shop("leatherworker", "4>1 leather_boots;6>1 leather_chestplate;5>1 leather_horse_armor;8 leather>1;12 rabbit_hide>1"); shop("furrier", "4>1 leather_boots;1>5 light_gray_carpet;1>2 item_frame;8 leather>1;12 rabbit_hide>1");
        // stone, metal and glass
        shop("toolsmith", "3>1 iron_shovel;4>1 iron_axe;1>16 torch;18 charcoal>1;5 iron_ingot>1"); shop("quarry_worker", "3>1 stone_pickaxe;4>1 iron_pickaxe;1>16 torch;24 andesite>1;26 flint>1"); shop("armorer", "5>1 shield;5>1 iron_boots;3>1 chain;18 charcoal>1;5 iron_ingot>1"); shop("cutler", "4>1 iron_sword;2>1 shears;1>1 flint_and_steel;26 flint>1;5 iron_ingot>1");
        shop("mason", "1>10 tuff_bricks;1>10 stone_bricks;1>8 granite;12 clay_ball>1;14 quartz>1"); shop("ice_cutter", "1>8 packed_ice;1>8 snow_block;1>1 bucket;5 pointed_dripstone>1"); shop("prospector", "1>8 basalt;1>8 smooth_basalt;2>1 brush;14 quartz>1;6 raw_copper>1"); shop("potter", "1>2 flower_pot;1>8 terracotta;1>4 orange_glazed_terracotta;12 clay_ball>1");
        shop("gem_cutter", "1>8 calcite;2>2 amethyst_cluster;1>4 polished_diorite;14 quartz>1;6 raw_copper>1"); shop("lapidary", "1>8 calcite;1>2 candle;3>1 spyglass;14 quartz>1;12 lapis_lazuli>1"); shop("guild_master", "1>10 stone_bricks;1>10 tuff_bricks;1>1 lantern;12 clay_ball>1"); shop("glassworker", "1>3 glass;1>4 cyan_stained_glass;1>5 glass_bottle;16 charcoal>1;12 kelp>1"); shop("glass_seller", "1>4 orange_stained_glass;1>4 cyan_stained_glass;1>5 glass_bottle;12 sea_pickle>1");
        // paper and maps
        shop("cartographer", "1>3 map;5>1 compass;1>2 item_frame;26 paper>1"); shop("pilot", "1>3 map;5>1 compass;1>1 lantern;26 paper>1;6 ink_sac>1"); shop("surveyor", "1>3 map;5>1 compass;6>1 clock;26 paper>1"); shop("mineral_surveyor", "1>3 map;5>1 compass;2>1 brush;6 raw_copper>1");
        for (String s : new String[]{"harbour_master", "factor", "elder", "warden", "water_warden", "keeper", "clerk"}) shop(s, "2>1 book;1>1 lantern;3>1 writable_book;1>4 candle;26 paper>1;6 ink_sac>1");
        // the one thing each region is known for
        SPECIAL.put("temperate", "6>1 spyglass"); SPECIAL.put("tropical", "2>3 tube_coral_block"); SPECIAL.put("mangrove", "4>1 potion:water_breathing"); SPECIAL.put("glacial", "3>4 blue_ice"); SPECIAL.put("volcanic", "5>1 potion:fire_resistance"); SPECIAL.put("desert", "1>4 chiseled_sandstone;4>1 potion:night_vision"); SPECIAL.put("highland", "5>1 potion:slow_falling"); SPECIAL.put("crystal", "3>2 tinted_glass");
    }
    private static final Set<String> HEADS = Set.of("harbour_master", "factor", "elder", "warden", "water_warden", "guild_master", "keeper");
    public static Set<String> titles() { Set<String> s = new HashSet<>(SHOPS.keySet()); s.addAll(Market.titles()); return s; }

    public static MerchantOffers of(String title, String setting) {
        if (Market.has(title)) return Market.of(title); MerchantOffers o = new MerchantOffers(); String s = SHOPS.get(title); if (s == null) return o; if (HEADS.contains(title) && SPECIAL.containsKey(setting)) s += ";" + SPECIAL.get(setting); for (String w : s.split(";")) o.add(offer(w)); return o;
    }
    private static MerchantOffer offer(String w) {
        String[] p = w.split(">"); String[] a = p[0].split(" "), b = p[1].split(" "); int give = Integer.parseInt(a[0]), get = Integer.parseInt(b[0]);
        return a.length > 1 ? new MerchantOffer(new ItemCost(item(a[1]), give), new ItemStack(Items.EMERALD, get), 12, 2, 0) : new MerchantOffer(new ItemCost(Items.EMERALD, give), stack(b[1], get), 12, 1, 0); // a multiplier of 0: no haggling, so prices stay where the loop check saw them
    }
    private static Item item(String n) { ResourceLocation k = ResourceLocation.parse(n); return BuiltInRegistries.ITEM.getOptional(k).orElseThrow(() -> new IllegalArgumentException("no item " + k)); }
    private static ItemStack stack(String n, int count) {
        if (!n.startsWith("potion:")) return new ItemStack(item(n), count);
        return PotionContents.createItemStack(Items.POTION, BuiltInRegistries.POTION.getHolder(ResourceLocation.withDefaultNamespace(n.substring(7))).orElseThrow());
    }
}
