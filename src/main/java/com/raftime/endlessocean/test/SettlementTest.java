package com.raftime.endlessocean.test;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.design2.*;
import com.raftime.endlessocean.isles.settle.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * -Dendlessocean.settletest=true: one village of each setting in a real world. Everybody moves in once, has a bed and a work place, walks there, sleeps at night, stays dry
 * at high and low water, and is there exactly once after the island was put away and loaded again; a second start on the same world looks once more. No trade makes money.
 */
public final class SettlementTest {
    private static int checks, failed, pause, waited; private static ServerLevel l; private static MinecraftServer srv; private static ServerPlayer p; private static Isle isle; private static final ArrayDeque<Runnable> STEPS = new ArrayDeque<>(); private static BooleanSupplier until; private static int most;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[SETTLETEST] " + (ok ? "ok   " : "FAIL ") + n + (d.isEmpty() ? "" : ": " + d)); }
    private static void note(String s) { System.out.println("[SETTLETEST] " + s); }
    private static void after(int t, Runnable r) { if (t > 0) STEPS.add(() -> pause = t); STEPS.add(r); }
    private static void await(int t, BooleanSupplier b) { STEPS.add(() -> { until = b; most = t; waited = 0; }); }
    @SubscribeEvent
    public static void post(ServerTickEvent.Post e) {
        if (l == null) return; for (ServerPlayer q : srv.getPlayerList().getPlayers()) if (q.connection != null) q.connection.resetPosition(); if (watching) watch();
        if (pause > 0) { pause--; return; } if (until != null) { if (!until.getAsBoolean() && ++waited < most) return; until = null; } Runnable r = STEPS.poll(); if (r == null) return; try { r.run(); } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t.toString()); STEPS.clear(); done(); }
    }
    private static void done() { note("DONE " + checks + " checks, " + failed + " failed"); l = null; srv.halt(false); }

    /** Somebody the designs name, and what became of them. */
    private static final class One { UUID id; String title, setting; BlockPos bed, job; int worked, slept, wet, seen, lost; double far; BlockPos last = BlockPos.ZERO; int still; @Override public String toString() { return setting + " " + title + " at " + last.toShortString() + " bed " + bed.toShortString() + " work " + job.toShortString(); } }
    private static final List<One> ALL = new ArrayList<>(); private static boolean watching;
    private static Villager who(One o) { return l.getEntity(o.id) instanceof Villager v && v.isAlive() ? v : null; }
    private static void watch() {
        if (l.getGameTime() % 60 == 0) settle(); trace(); if (l.getGameTime() % 10 != 0) return; for (One o : ALL) { Villager v = who(o); if (v == null) { o.lost++; continue; } o.seen++; o.last = v.blockPosition(); if (v.blockPosition().closerThan(o.job, 2.6)) o.worked++; if (v.isSleeping()) o.slept++; if (v.isInWater()) o.wet++; }
    }
    private static String why(One o) { Villager v = who(o); Isle.Place q = isle.places(Settlement.RESIDENT).stream().filter(b -> b.pos().equals(o.bed)).findFirst().orElse(null); return v == null || q == null ? "" : Residents.ahead(v, q, v.blockPosition(), "not at work") + " way " + q.arg() + " looks " + v.getPersistentData().getInt("eoLost") + " brain " + v.getBrain().getActiveNonCoreActivity().map(Object::toString).orElse("") + " target " + v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).map(t -> t.getTarget().currentBlockPosition().toShortString()).orElse("none"); }
    private static final Map<UUID, String> LAST = new HashMap<>(); private static final Map<UUID, Integer> SAME = new HashMap<>(); private static int told;
    /** Says what somebody does who gets nowhere: not at work or in bed though it is time, and within three blocks for half a minute. */
    private static void trace() {
        long day = l.getDayTime() % 24000; if (told > 160 || l.getGameTime() % 100 != 0) return; for (One o : ALL) { Villager v = who(o); if (v == null) continue; boolean night = day > 12600 && day < 23000, work = day > 2600 && day < 9000; BlockPos at = v.blockPosition(); BlockPos goal = night ? o.bed : o.job; if (!night && !work && !v.isInWater() || v.isSleeping() || !v.isInWater() && at.closerThan(goal, 2.6) || work && o.worked > 0 && !v.isInWater() && v.getPersistentData().getInt("eoLost") < 6) { SAME.remove(o.id); continue; }
            BlockPos old = LAST.get(o.id) == null ? BlockPos.ZERO : BlockPos.of(Long.parseLong(LAST.get(o.id))); if (!at.closerThan(old, 3)) { LAST.put(o.id, at.asLong() + ""); SAME.put(o.id, 0); continue; } int k = SAME.merge(o.id, 1, Integer::sum); if (k != 3 && k != 6 && k != 9) continue; told++; var path = v.getNavigation().getPath();
            note("stands still " + k * 5 + " s, time " + day + ": " + o + why(o) + " ground " + v.onGround() + " move " + v.getDeltaMovement() + " path " + (path == null ? "none" : path.getNextNodeIndex() + "/" + path.getNodeCount() + " to " + path.getTarget().toShortString() + (path.isDone() ? "" : " next " + path.getNextNodePos().toShortString())) + (k == 3 ? around(at) : "")); }
    }
    private static void clear() { for (One o : ALL) o.worked = o.slept = o.wet = o.seen = o.lost = 0; }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        srv = e.getServer(); l = srv.overworld(); Atlas a = Isles.of(l); GameRules g = l.getGameRules(); g.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, srv); g.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, srv); g.getRule(GameRules.RULE_PLAYERS_SLEEPING_PERCENTAGE).set(100, srv); l.setWeatherParameters(24000 * 20, 0, false, false); l.setDayTime(500); srv.tickRateManager().setTickRate(200);
        isle = a.near(0, 0, 30000).stream().filter(i -> i.type() == IsleType.SETTLEMENT_GROUND).findFirst().orElse(null); if (isle == null) { check("the test island exists", false, ""); done(); return; }
        for (Isle.Place q : isle.places(Settlement.RESIDENT)) { String[] w = q.arg().split("\\|"), d = w[3].split(","); One o = new One(); o.title = w[1]; o.setting = w[2]; o.bed = q.pos(); o.job = o.bed.offset(Integer.parseInt(d[0]), Integer.parseInt(d[1]), Integer.parseInt(d[2])); o.id = Residents.id(isle, o.bed); ALL.add(o); }
        note(isle + ", " + ALL.size() + " residents drawn"); Path memo = srv.getWorldPath(LevelResource.ROOT).resolve("settletest.txt"); if (Files.exists(memo)) { again(memo); return; }
        loops();
        Setting first = Setting.MANGROVE; after(5, () -> { p = ShipTest.mock(srv, "Guest"); p.setGameMode(GameType.SPECTATOR); go(isle.x + SettlementGround.x(first), 90, isle.z + SettlementGround.z(first)); });
        await(20000, () -> ALL.stream().filter(o -> o.setting.equals(first.key())).allMatch(o -> who(o) != null)); after(0, () -> { long n = ALL.stream().filter(o -> o.setting.equals(first.key()) && who(o) != null).count(), all = ALL.stream().filter(o -> o.setting.equals(first.key())).count(); check("people move in when a player comes near", n == all && all > 4, n + " of " + all + " after " + waited + " ticks"); });
        after(0, () -> force(true)); await(6000, SettlementTest::ready); after(20, () -> { settle(); blocks(); people("at first"); ways(); clear(); l.setDayTime(500); watching = true; });
        after(11200, () -> { int no = 0; for (One o : ALL) if (o.worked == 0) { no++; note("never at work: " + o + why(o)); } check("everybody was at their work place on the first day", no == 0, no + " of " + ALL.size() + " never"); });
        after(9300, () -> { int no = 0; for (One o : ALL) if (o.slept == 0) { no++; note("never slept: " + o); } check("everybody slept in the first night", no == 0, no + " of " + ALL.size() + " never"); });
        after(4000, () -> { health("after a day and a night"); watching = false; });
        after(0, () -> tide(1)); after(0, () -> { clear(); l.setDayTime(2000); watching = true; }); after(3000, () -> { dry("one block higher"); health("at high water"); tide(0); }); after(20, () -> tide(-1)); after(3000, () -> { docks(); health("at low water"); tide(0); watching = false; clear(); });
        after(100, () -> { Map<UUID, Integer> n = tagged(); before[0] = n.size(); check("nobody is doubled before the island is put away", n.values().stream().allMatch(v -> v == 1) && n.size() == ALL.size(), n.size() + " of " + ALL.size()); go(isle.x + 9000, 200, isle.z); force(false); });
        await(4000, () -> loaded() == 0); after(0, () -> { check("the island was put away", loaded() == 0, loaded() + " chunks left after " + waited + " ticks"); go(isle.x, 90, isle.z); force(true); }); await(6000, SettlementTest::ready); after(200, () -> { settle(); twice("after a reload"); people("after a reload"); blocks(); });
        after(0, () -> { l.setDayTime(1500); clear(); watching = true; }); after(6000, () -> { int no = 0; for (One o : ALL) if (o.worked == 0) { no++; note("not at work after the reload: " + o + why(o)); } check("everybody goes back to work after a reload", no == 0, no + " of " + ALL.size()); health("after a reload"); rescues(1.6, "with the tides and a reload"); watching = false; });
        // a night as the game has it, for the record: how many a village loses to monsters
        after(0, () -> { l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true, srv); srv.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); p.setGameMode(GameType.CREATIVE); go(isle.x + SettlementGround.x(Setting.TEMPERATE), 90, isle.z + SettlementGround.z(Setting.TEMPERATE)); l.setDayTime(12500); });
        after(11500, () -> { long t = ALL.stream().filter(o -> o.setting.equals("temperate")).count(), n = ALL.stream().filter(o -> o.setting.equals("temperate") && who(o) != null).count(); note("NOTE after a night with monsters on normal, " + n + " of " + t + " in the village beside the player are alive"); check("monsters leave the residents alone", n == t, ""); l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, srv); });
        after(20, () -> { settle(); Map<UUID, Integer> n = tagged(); try { Files.writeString(memo, n.size() + ""); } catch (Exception x) { throw new RuntimeException(x); } done(); });
    }
    private static final int[] before = {0};
    private static void again(Path memo) {
        after(5, () -> { p = ShipTest.mock(srv, "Guest"); p.setGameMode(GameType.SPECTATOR); go(isle.x, 90, isle.z); force(true); }); await(6000, SettlementTest::ready); after(200, () -> { settle(); int want; try { want = Integer.parseInt(Files.readString(memo).trim()); } catch (Exception x) { throw new RuntimeException(x); } Map<UUID, Integer> n = tagged(); check("after a restart the same people are there, the dead stay dead", n.size() == want && n.values().stream().allMatch(v -> v == 1), n.size() + ", " + want + " before; " + Residents.of(l).count() + " on record"); done(); });
    }
    private static void go(double x, double y, double z) { p.moveTo(x, y, z, 0, 0); l.getChunkSource().move(p); }
    private static int x0() { return isle.x - 300; } private static int z0() { return isle.z - 150; }
    private static void force(boolean on) { for (int cx = x0() >> 4; cx <= x0() + 599 >> 4; cx++) for (int cz = z0() >> 4; cz <= z0() + 299 >> 4; cz++) l.setChunkForced(cx, cz, on); }
    private static int loaded() { int n = 0; for (int cx = x0() >> 4; cx <= x0() + 599 >> 4; cx++) for (int cz = z0() >> 4; cz <= z0() + 299 >> 4; cz++) if (l.getChunkSource().getChunkNow(cx, cz) != null) n++; return n; }
    private static boolean ready() { for (One o : ALL) if (!l.isPositionEntityTicking(o.bed) || !l.areEntitiesLoaded(ChunkPos.asLong(o.bed))) return false; return l.isPositionEntityTicking(new BlockPos(x0(), 64, z0())) && l.isPositionEntityTicking(new BlockPos(x0() + 599, 64, z0() + 299)); }
    /** What a player walking through all the villages would set off. */
    private static void settle() { for (Setting k : Setting.values()) Residents.arrive(l, BlockPos.containing(isle.x + SettlementGround.x(k), 70, isle.z + SettlementGround.z(k))); }
    private static Map<UUID, Integer> tagged() { Map<UUID, Integer> n = new HashMap<>(); for (Entity e : l.getAllEntities()) if (e.getTags().contains(Residents.TAG) && e.isAlive()) n.merge(e.getUUID(), 1, Integer::sum); return n; }
    private static void twice(String when) { Map<UUID, Integer> n = tagged(); check("nobody is doubled or missing " + when, n.size() == before[0] && n.values().stream().allMatch(v -> v == 1), n.size() + " now, " + before[0] + " before, " + Residents.of(l).count() + " on record"); }

    private static void people(String when) {
        int gone = 0, trade = 0, home = 0, work = 0, goods = 0; for (One o : ALL) { Villager v = who(o); if (v == null) { gone++; note("missing: " + o); continue; } if (v.getVillagerData().getProfession() == VillagerProfession.NONE) trade++; if (v.getOffers().size() < 3) goods++;
            if (!v.getBrain().getMemory(MemoryModuleType.HOME).map(q -> q.pos().equals(o.bed)).orElse(false)) { home++; note("without a home: " + o); } if (!v.getBrain().getMemory(MemoryModuleType.JOB_SITE).map(q -> q.pos().equals(o.job)).orElse(false)) { work++; note("without work: " + o + " " + l.getBlockState(o.job)); } }
        check("everybody is there " + when, gone == 0 && ALL.size() >= 48, ALL.size() - gone + " of " + ALL.size()); check("everybody has a trade, wares, their own bed and their own work place " + when, trade + goods + home + work == 0, trade + " without trade, " + goods + " without wares, " + home + " homeless, " + work + " without work");
    }
    private static String around(BlockPos p) { StringBuilder b = new StringBuilder(); for (int y = -1; y < 2; y++) for (int z = -2; z <= 2; z++) { b.append(z == -2 ? "\n  level " + y + ": " : " / "); for (int x = -2; x <= 2; x++) { String n = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(p.offset(x, y, z)).getBlock()).getPath(); b.append(x > -2 ? "," : "").append(n.length() > 14 ? n.substring(n.length() - 14) : n); } } return b.toString(); }
    /** Whether the game finds the way from bend to bend of everybody's own route, there and back. */
    private static void ways() { // around() draws the blocks beside a bend that nobody gets to: a row for every z, feet and head level

        int bad = 0, all = 0; for (Isle.Place q : isle.places(Settlement.RESIDENT)) { String[] a = q.arg().split("\\|"); if (a.length < 6 || a[5].isEmpty()) { bad++; note("no route: " + q); continue; } if (!(l.getEntity(Residents.id(isle, q.pos())) instanceof Villager v)) continue; double ox = v.getX(), oy = v.getY(), oz = v.getZ(); List<BlockPos> p = new ArrayList<>(); for (String s : a[5].split(";")) { String[] d = s.split(","); p.add(q.pos().offset(Integer.parseInt(d[0]), Integer.parseInt(d[1]), Integer.parseInt(d[2]))); }
            for (int back = 0; back < 2; back++) { for (int i = 0; i + 1 < p.size(); i++) { BlockPos b = p.get(i), to = p.get(i + 1); all++; v.moveTo(b.getX() + .5, b.getY(), b.getZ() + .5); v.setOnGround(true); var way = v.getNavigation().createPath(to, 1); if (way == null || way.getEndNode().asBlockPos().distManhattan(to) > 2) { if (bad++ < 12) note("no way on: " + a[2] + " " + a[1] + " from " + b.toShortString() + " to " + to.toShortString() + (way == null ? " no path" : " ends " + way.getEndNode()) + " on " + l.getBlockState(to.below()) + " in " + l.getBlockState(to) + " under " + l.getBlockState(to.above()) + around(to) + (way == null ? "" : "\n round its end:" + around(way.getEndNode().asBlockPos()))); } } Collections.reverse(p); } v.moveTo(ox, oy, oz); }
        check("everybody's own way leads from bend to bend, there and back", bad == 0, bad + " of " + all + " pieces fail");
    }
    private static void rescues(double days, String when) {
        Map<String, Integer> n = new TreeMap<>(); for (Setting k : Setting.values()) n.put(k.key(), 0); for (String s : Residents.BROUGHT) { n.merge(s.substring(0, s.indexOf(' ')), 1, Integer::sum); note("brought home: " + s); }
        check("fewer than one rescue per village and day " + when, n.values().stream().allMatch(v -> v < days), n + " in " + String.format(Locale.ROOT, "%.1f", days) + " days"); Residents.BROUGHT.clear();
    }
    private static void health(String when) {
        int lost = 0, wet = 0, stuck = 0; for (One o : ALL) { Villager v = who(o); if (v == null) { lost++; note("lost " + when + ": " + o); continue; } if (o.wet > o.seen / 10 || v.isInWater()) { wet++; note("in the water " + o.wet + " of " + o.seen + " looks " + when + ": " + o); } if (v.isInWall()) { stuck++; note("in a wall " + when + ": " + o); } }
        check("nobody is lost, in the water or in a wall " + when, lost + wet + stuck == 0, lost + " lost, " + wet + " wet, " + stuck + " in walls");
    }

    /** Every exact block could have been set by hand: it holds where it is, and looks as its neighbours make it look. */
    private static void blocks() {
        var b = isle.baked(); BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(); int n = 0; Map<String, Integer> fall = new TreeMap<>(), join = new TreeMap<>(); Map<String, String> first = new TreeMap<>(); for (int k : b.blocks.keySet()) { int c = k / b.ny; q.set(isle.x - b.nx / 2 + c % b.nx, 63 - b.sea + k % b.ny, isle.z - b.nz / 2 + c / b.nx); BlockState s = l.getBlockState(q); if (s.isAir()) continue; n++; String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
            if (!s.canSurvive(l, q)) { fall.merge(id, 1, Integer::sum); first.putIfAbsent(id + BuiltInRegistries.BLOCK.getKey(l.getBlockState(q.above()).getBlock()), s + " at " + q.toShortString() + " under " + l.getBlockState(q.above())); } else { BlockState t = Block.updateFromNeighbourShapes(s, l, q); if (!t.equals(s)) { join.merge(id, 1, Integer::sum); { StringBuilder a = new StringBuilder(); for (Direction d : Direction.values()) a.append(' ').append(d).append('=').append(l.getBlockState(q.relative(d))); first.putIfAbsent(id, s + " -> " + t + " at " + q.toShortString() + a); } } } }
        check("every block holds where it stands", fall.isEmpty(), n + " blocks, " + fall); check("fences, walls, panes and stairs are joined as the game joins them", join.isEmpty(), join.toString()); first.values().stream().limit(20).forEach(v -> note("  " + v));
    }

    // ------------------------------------------------------------ water: the sea has no tide of its own, so the test makes one
    private static final List<BlockPos> MOVED = new ArrayList<>();
    private static void tide(int by) {
        int s = 62; if (by == 0) { for (BlockPos q : MOVED) { boolean up = q.getY() > s; if (up ? l.getBlockState(q).is(Blocks.WATER) : l.getBlockState(q).isAir() || l.getBlockState(q).is(Blocks.WATER)) l.setBlock(q, up ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState(), 2 | 16); } MOVED.clear(); return; }
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(); for (int x = x0() + 2; x < x0() + 598; x++) for (int z = z0() + 2; z < z0() + 298; z++) { q.set(x, s, z); if (!l.getBlockState(q).is(Blocks.WATER) || !l.getFluidState(q).isSource()) continue; if (by < 0) { MOVED.add(q.immutable()); l.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16); } else if (l.getBlockState(q.move(0, 1, 0)).isAir()) { MOVED.add(q.immutable()); l.setBlock(q, Blocks.WATER.defaultBlockState(), 2 | 16); } }
        note("water " + (by > 0 ? "raised" : "lowered") + " in " + MOVED.size() + " columns");
    }
    private static void dry(String when) { int wet = 0; String f = ""; for (One o : ALL) for (BlockPos q : new BlockPos[]{o.bed, o.job}) for (BlockPos r : BlockPos.betweenClosed(q.offset(-1, 0, -1), q.offset(1, 1, 1))) if (l.getBlockState(r).is(Blocks.WATER)) { if (wet++ == 0) f = o + " " + r.toShortString(); } check("beds and work places stay dry with the water " + when, wet == 0, wet + " wet blocks " + f); }
    /** At low water a swimmer still finds a ladder that reaches into the sea. */
    private static void docks() {
        int bad = 0; for (Isle.Place m : isle.places(com.raftime.endlessocean.isles.build.Anchor.MOORING)) { boolean ok = false; for (int x = -8; x <= 8 && !ok; x++) for (int z = -8; z <= 8 && !ok; z++) { BlockPos q = new BlockPos(m.pos().getX() + x, 61, m.pos().getZ() + z); if (l.getBlockState(q).is(Blocks.LADDER) && l.getFluidState(q).is(FluidTags.WATER) && l.getBlockState(q.above()).is(Blocks.LADDER)) ok = true; } if (!ok) { bad++; note("no ladder at low water near " + m.pos().toShortString()); } }
        check("the landings can be climbed at low water", bad == 0, bad + " cannot");
    }

    // ------------------------------------------------------------ money
    private record Deal(Item item, double each, String who) {}
    /** Buys everything that is for sale, crafts, smelts and cuts all that can be made of it, and tries to sell it again: ours to ours, ours to the game's villagers and theirs to ours. */
    private static void loops() {
        List<Deal> sell = new ArrayList<>(), buy = new ArrayList<>(), vsell = new ArrayList<>(), vbuy = new ArrayList<>(); for (String t : Wares.titles()) for (Setting k : Setting.values()) for (MerchantOffer o : Wares.of(t, k.key())) sort(o, t, sell, buy);
        Villager v = EntityType.VILLAGER.create(l); RandomSource r = RandomSource.create(5); VillagerTrades.TRADES.forEach((prof, levels) -> { if (prof == Residents.SHIPWRIGHT.get()) return; levels.values().forEach(a -> { for (var t : a) if (!t.getClass().getName().contains("TreasureMap")) for (int i = 0; i < 12; i++) { MerchantOffer o = t.getOffer(v, r); if (o != null) sort(o, "the game's " + prof.name(), vsell, vbuy); } }); });
        List<Deal> both = new ArrayList<>(sell); both.addAll(vsell); Map<String, Double> bad = new TreeMap<>(); double[] least = {1e9}; String[] at = {""}; for (int k = 0; k < 2; k++) { Map<Item, Double> cost = cost(k == 0 ? both : sell); for (Deal d : k == 0 ? buy : vbuy) { Double c = cost.get(d.item); if (c == null) continue; double m = c / d.each; if (m < least[0]) { least[0] = m; at[0] = d.item + " to " + d.who; } if (m < 1.2) bad.merge(d.item + " costs " + (float) (double) c + " and brings " + (float) d.each + " from " + d.who, m, Math::min); } }
        check("no chain of trades and recipes makes money", bad.isEmpty() && sell.size() > 100 && vbuy.size() > 50, sell.size() + " wares, " + buy.size() + " purchases, dearest way back returns " + String.format(Locale.ROOT, "%.0f%% (%s) ", 100 / least[0], at[0]) + bad.keySet());
        List<String> none = new ArrayList<>(); for (One o : ALL) if (Wares.of(o.title, o.setting).size() < 3) none.add(o.title); check("every resident's title has wares", none.isEmpty(), none.toString());
    }
    private static void sort(MerchantOffer o, String who, List<Deal> sell, List<Deal> buy) { ItemStack a = o.getBaseCostA(), b = o.getCostB(), c = o.getResult(); if (c.is(Items.EMERALD)) buy.add(new Deal(a.getItem(), c.getCount() / (double) a.getCount(), who)); else if (a.is(Items.EMERALD) && b.isEmpty()) sell.add(new Deal(c.getItem(), a.getCount() / (double) c.getCount(), who)); }
    private static Map<Item, Double> cost(List<Deal> from) {
        Map<Item, Double> m = new HashMap<>(); for (Deal d : from) m.merge(d.item, d.each, Math::min); boolean more = true; for (int n = 0; more && n < 40; n++) { more = false; for (RecipeHolder<?> h : srv.getRecipeManager().getRecipes()) { ItemStack out = h.value().getResultItem(l.registryAccess()); if (out.isEmpty() || h.value().getIngredients().isEmpty()) continue; double sum = 0; for (Ingredient i : h.value().getIngredients()) { if (i.isEmpty()) continue; double best = 1e9; for (ItemStack s : i.getItems()) best = Math.min(best, m.getOrDefault(s.getItem(), 1e9)); sum += best; } if (sum > 1e8) continue; double each = sum / out.getCount(); if (each < m.getOrDefault(out.getItem(), 1e9) - 1e-9) { m.put(out.getItem(), each); more = true; } } }
        return m;
    }
}
