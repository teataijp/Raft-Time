package com.raftime.endlessocean.test;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.echo.*;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.design2.Settlement;
import com.raftime.endlessocean.isles.settle.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * The Gilded Exchange in a real world (-Dendlessocean.exchangetest=true with -Dendlessocean.layout=the_gilded_exchange): everybody moves in as the person the design names, works by day and
 * sleeps at night, and a player on the spot buys a paper from each coin trader through the trade window.
 */
public final class ExchangeTest {
    private ExchangeTest() {}
    private static int checks, failed, pause, most; private static BooleanSupplier until; private static MinecraftServer srv; private static ServerLevel l; private static ServerPlayer p; private static Isle isle; private static boolean watching; private static final ArrayDeque<Runnable> STEPS = new ArrayDeque<>();
    private static final List<Isle.Place> BEDS = new ArrayList<>(); private static final Set<BlockPos> WORKED = new HashSet<>(), SLEPT = new HashSet<>();
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void after(int t, Runnable r) { if (t > 0) STEPS.add(() -> pause = t); STEPS.add(r); }
    private static void await(int t, BooleanSupplier b) { STEPS.add(() -> { until = b; most = t; }); }
    private static Villager who(Isle.Place q) { return l.getEntity(Residents.id(isle, q.pos())) instanceof Villager v && v.isAlive() ? v : null; }
    private static String title(Isle.Place q) { return q.arg().split("\\|")[1]; }
    private static BlockPos job(Isle.Place q) { String[] d = q.arg().split("\\|")[3].split(","); return q.pos().offset(Integer.parseInt(d[0]), Integer.parseInt(d[1]), Integer.parseInt(d[2])); }
    private static void done() { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); l = null; srv.halt(false); }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        srv = e.getServer(); l = srv.overworld(); GameRules g = l.getGameRules(); g.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, srv); g.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, srv); l.setWeatherParameters(24000 * 20, 0, false, false); l.setDayTime(500); srv.tickRateManager().setTickRate(200);
        isle = Isles.of(l).near(0, 0, 30000).stream().filter(i -> i.drawn() && i.plan().key().equals("the_gilded_exchange")).min(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))).orElse(null); check("the Exchange stands in this world", isle != null, isle + ""); if (isle == null) { done(); return; }
        BEDS.addAll(isle.places(Settlement.RESIDENT)); after(5, () -> { p = ShipTest.mock(srv, "Guest"); p.setGameMode(GameType.CREATIVE); go(isle.x, 90, isle.z); force(); });
        await(9000, () -> BEDS.stream().allMatch(q -> l.isPositionEntityTicking(q.pos()) && l.areEntitiesLoaded(ChunkPos.asLong(q.pos())) && l.isPositionEntityTicking(job(q)))); await(3000, () -> BEDS.stream().allMatch(q -> who(q) != null));
        after(20, ExchangeTest::people); for (String t : new String[]{"coin_speed", "coin_guns", "coin_hull", "coin_crew"}) after(20, () -> buy(t));
        after(0, () -> { p.closeContainer(); go(isle.x, 120, isle.z); l.setDayTime(500); watching = true; }); after(11200, () -> told("everybody was at work on the first day", WORKED)); after(9300, () -> told("everybody slept in the first night", SLEPT));
        after(0, () -> { check("at most one rescue in a day and a night", Residents.BROUGHT.size() < 2, Residents.BROUGHT + ""); done(); });
    }
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (l == null) return; for (ServerPlayer q : srv.getPlayerList().getPlayers()) if (q.connection != null) q.connection.resetPosition(); if (p != null && l.getGameTime() % 60 == 0) Residents.arrive(l, new BlockPos(isle.x, 70, isle.z));
        if (watching && l.getGameTime() % 10 == 0) for (Isle.Place q : BEDS) { Villager v = who(q); if (v == null) continue; if (v.blockPosition().closerThan(job(q), 2.6)) WORKED.add(q.pos()); if (v.isSleeping()) SLEPT.add(q.pos()); }
        if (pause > 0) { pause--; return; } if (until != null) { if (!until.getAsBoolean() && --most > 0) return; until = null; } Runnable r = STEPS.poll(); if (r == null) return; try { r.run(); } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t.toString()); done(); }
    }
    private static void go(double x, double y, double z) { p.moveTo(x, y, z, 0, 0); l.getChunkSource().move(p); }
    private static void force() { int r = isle.size() / 2; for (int x = isle.x - r >> 4; x <= isle.x + r >> 4; x++) for (int z = isle.z - r >> 4; z <= isle.z + r >> 4; z++) l.setChunkForced(x, z, true); }
    private static void told(String n, Set<BlockPos> did) { List<String> no = new ArrayList<>(); for (Isle.Place q : BEDS) if (!did.contains(q.pos())) { Villager v = who(q); no.add(title(q) + " at " + (v == null ? "nowhere" : v.blockPosition().toShortString()) + " bed " + q.pos().toShortString() + " work " + job(q).toShortString()); } check(n, no.isEmpty(), BEDS.size() - no.size() + " of " + BEDS.size() + " " + no); }

    private static void people() {
        List<String> bad = new ArrayList<>(); Set<String> all = new HashSet<>(); for (Isle.Place q : BEDS) { Villager v = who(q); String[] a = q.arg().split("\\|", -1); String want = a.length > 7 ? a[7] : ""; if (v == null) { bad.add(title(q) + " did not come"); continue; } String s = People.who(v); if (want.isEmpty() || Cast.of(want) == null) bad.add(title(q) + " has no person of their own in the design"); else if (!want.equals(s)) bad.add(title(q) + " is " + s + ", not " + want); if (!all.add(s)) bad.add(s + " twice"); if (!Market.has(title(q))) bad.add(title(q) + " has no wares"); }
        check("every trader is the person the design names, nobody twice", bad.isEmpty() && BEDS.size() >= 14, BEDS.size() + " residents " + bad);
    }
    /** Walks up with coins, opens the window, takes one paper. */
    private static void buy(String title) {
        Isle.Place q = BEDS.stream().filter(b -> title(b).equals(title)).findFirst().orElse(null); Villager v = q == null ? null : who(q); if (v == null) { check(title + " sells a paper", false, "is not there"); return; }
        p.closeContainer(); p.setGameMode(GameType.SURVIVAL); p.getInventory().clearContent(); go(v.getX() + 1, v.getY(), v.getZ()); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); p.getInventory().setItem(9, new ItemStack(Reg.GOLD_COIN.get(), 16)); if (v.isSleeping()) v.stopSleeping(); p.interactOn(v, InteractionHand.MAIN_HAND);
        if (!(p.containerMenu instanceof MerchantMenu m) || m.getOffers().isEmpty()) { check(title + " sells a paper", false, "no trade window"); return; } var o = m.getOffers().get(0); int price = o.getCostA().getCount(), used = o.getUses(); m.setSelectionHint(0); m.tryMoveItems(0); m.clicked(2, 0, ClickType.PICKUP, p); ItemStack got = m.getCarried().copy(); p.getInventory().add(m.getCarried()); m.setCarried(ItemStack.EMPTY); p.closeContainer();
        int left = 0; for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(Reg.GOLD_COIN.get())) left += p.getInventory().getItem(i).getCount(); String id = BuiltInRegistries.ITEM.getKey(got.getItem()).getPath();
        check(title + " sells a paper", id.startsWith("upgrade_") && left == 16 - price && o.getUses() == used + 1, id + " x" + got.getCount() + " for " + price + " coins, " + left + " of 16 left, sold by " + v.getName().getString()); p.setGameMode(GameType.CREATIVE);
    }
}
