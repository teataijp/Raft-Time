package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.combat.AmmoType;
import com.raftime.endlessocean.crew.*;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.ship.EnemyYard.Type;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/** Enemy ships: levels, when they come, how they behave, and fights that measure the balance (-Dendlessocean.raidertest=true). */
public final class RaiderTest {
    private RaiderTest() {}
    private static int checks, failed, wait = 40; private static boolean built; private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>(); private static MinecraftServer srv; private static ServerLevel l; private static Vec3 sea; private static Vessel a, g; private static ServerPlayer alice; private static int n1; private static double d1, d2; private static float hurt, worst; private static long t0;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void note(String s) { System.out.println("[XTEST] note " + s); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r}); }
    private static void until(int most, String n, java.util.function.BooleanSupplier c) { for (int i = 0; i < most / 5; i++) step(5, n, () -> { if (c.getAsBoolean()) while (!STEPS.isEmpty() && STEPS.peek()[1].equals(n)) STEPS.poll(); }); }

    /** What the pirate fired in this fight, and how near her best shot came to the middle of our ship. */
    private static final boolean STUCK = Boolean.getBoolean("endlessocean.raidertest.stuck"); private static final Map<net.minecraft.world.entity.Entity, Vec3> FROM = new WeakHashMap<>();
    private static int fired; private static double nearest; private static final List<com.raftime.endlessocean.entity.ShipProjectile> BALLS = new ArrayList<>();
    @SubscribeEvent public static void shot(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) { if (g != null && e.getEntity() instanceof com.raftime.endlessocean.entity.ShipProjectile q && !e.getLevel().isClientSide && Fleet.at(l, q.from()) == g) { fired++; BALLS.add(q); FROM.put(q, Ships.worldCenter(l, q.from())); } }
    private static final Set<String> OTHERS = new TreeSet<>();
    @SubscribeEvent public static void harm(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) { if (e.getEntity() == alice) {
        var q = e.getSource(); String by = q.getMsgId() + (q.getDirectEntity() == null ? "" : " by " + net.minecraft.world.entity.EntityType.getKey(q.getDirectEntity().getType()));
        if (OTHERS.add(by)) note("the captain is hurt: " + by + " for " + f(e.getNewDamage()) + (q.getEntity() == null ? "" : ", sent by " + q.getEntity().getName().getString()));
        // a pack has more dangers at sea than pirates, and those say nothing about the balance
        if (!(q.getDirectEntity() instanceof com.raftime.endlessocean.entity.ShipProjectile) && !q.getMsgId().contains("blade") && !(q.getEntity() instanceof LivingEntity x && Crews.ghostly(x))) { alice.setHealth(alice.getMaxHealth()); return; }
        hurt += e.getNewDamage(); worst = Math.max(worst, e.getNewDamage()); alice.setHealth(alice.getMaxHealth()); } }
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!built) { built = true; srv = e.getServer(); l = srv.overworld(); srv.tickRateManager().setTickRate(200); try { script(); } catch (Throwable t) { t.printStackTrace(); check("script", false, t + ""); } }
        // ten times the usual speed is too fast for the world to be made in: while she has to wait for it, time runs as it does for players
        if (g != null && g.sub(l) != null && !g.sinking && Fleet.of(l).get(g.id) == g && g.edge < 0.95) slow = 100; else if (slow > 0) slow--; if (slow > 0) slowly++; float rate = slow > 0 ? 20 : 200; if (srv.tickRateManager().tickrate() != rate) srv.tickRateManager().setTickRate(rate);
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) if (p.connection != null) p.connection.resetPosition();
        if (a != null && alice != null && a.sub(l) != null) { ShipSpots.put(alice, a.sub(l), new Vec3(a.core.getX() + .5, a.core.getY() + 1, a.core.getZ() + .5)); l.getChunkSource().move(alice); }
        if (a != null) {
            // where each of her balls ended, seen from her gun: long or short, left or right, and how old it was
            if (STUCK) for (var q : BALLS) if (q.isRemoved() && FROM.get(q) instanceof Vec3 from) { Vec3 to = a.at.subtract(from), p = q.position().subtract(from); double d = to.horizontalDistance(), ux = to.x / d, uz = to.z / d; note("BALL range " + f(d) + " long " + f(p.x * ux + p.z * uz - d) + " side " + f(p.x * uz - p.z * ux) + " y " + f(q.getY()) + " age " + q.tickCount + " her speed " + f(g == null ? 0 : g.speed())); }
            BALLS.removeIf(net.minecraft.world.entity.Entity::isRemoved); for (var q : BALLS) nearest = Math.min(nearest, q.position().distanceTo(a.at)); }
        if (wait-- > 0) return; if (STEPS.isEmpty()) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); wait = Integer.MAX_VALUE; srv.halt(false); return; }
        Object[] s = STEPS.poll(); try { ((Runnable) s[2]).run(); } catch (Throwable t) { check((String) s[1], false, "threw " + t); t.printStackTrace(); } wait = STEPS.isEmpty() ? 1 : (int) STEPS.peek()[0];
    }
    private static BlockPos on(Vessel v, int x, int y, int z) { return v.core.offset(x, y, z); }
    /** Where the people are, which is where the world is alive. */
    private static Vec3 at;
    /** A ship of a player: 5 wide and long with one cannon for level 1, larger with more guns after that. */
    private static Vessel ship(int len, int wide, int walls, int guns, boolean iron) {
        Vessel v = ClientDemo.boat(l, alice, at, len, wide, walls, walls > 0); int d = Math.max(1, walls); int half = wide / 2;
        for (int i = 0; i < guns; i++) { BlockPos p = on(v, walls == 0 ? 0 : i % 2 == 0 ? half - 1 : 1 - half, d, walls == 0 ? 1 : 2 - i / 2 * 2); l.setBlock(p, Reg.CANNON.get().defaultBlockState(), 3); }
        return v;
    }
    private static void remove(Vessel v) { if (v == null) return; ServerSubLevel s = v.sub(l); Fleet.of(l).close(l, v); if (s != null) { s.getPlot().destroyAllBlocks(); Shipyard.discard(l, s); } }
    /** The captain serves the guns alone: one shot from every loaded gun that bears, as a player with some practice would. */
    private static void guns() {
        if (g == null || g.sub(l) == null || a.sub(l) == null || g.sinking) return;
        for (BlockPos p : List.copyOf(a.weapons)) if (l.getBlockEntity(p) instanceof WeaponBlockEntity w) {
            if (w.loaded.isEmpty()) { w.seat(l, new ItemStack(Reg.AMMO.get(AmmoType.IRON_SHOT).get())); continue; } if (!w.ready(l.getGameTime()) || l.random.nextInt(12) != 0) continue;
            Vec3 at = Crew.aimAt(l, g), from = Crew.world(l, p); double fly = at.distanceTo(from) / w.kind().speed; at = at.add(g.motion.vx * fly / 20, 0, g.motion.vz * fly / 20).add(l.random.nextGaussian() * 1.6, l.random.nextGaussian() * 0.8, l.random.nextGaussian() * 1.6); if (Crew.covers(l, p, at)) { Crew.fire(l, p, alice, at); n1++; }
        }
    }

    /** A ship that is only a place on the chart. */
    private static Vessel ghostly(double x, double z) { Vessel v = new Vessel(UUID.randomUUID(), Vessel.Kind.CREWED, null); v.at = new Vec3(x, 63, z); return v; }

    private static int looked;
    /** No pillar, ruin or wreck of the pack stands up into the water ships need: the fights are measured, not the rocks. */
    private static boolean bare(int x, int z) {
        for (int cx = -11; cx <= 11; cx++) for (int cz = -11; cz <= 11; cz++) for (var e : l.getChunk((x >> 4) + cx, (z >> 4) + cz, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getAllStarts().values()) if (e.isValid() && e.getBoundingBox().maxY() > 57) { note("not at " + x + " " + z + ", something of the pack stands there up to y " + e.getBoundingBox().maxY()); return false; } return true;
    }
    private static void script() {
        step(0, "world", () -> {
            for (int d : new int[]{0, 500, 1200, 3300, 7500, 20000}) note("level at " + d + " blocks: " + Raiders.level(d)); check("levels rise with the distance from the start", Raiders.level(400) == 1 && Raiders.level(1300) == 2 && Raiders.level(14000) == 20 && Raiders.level(100000) == 20, "");
            Atlas t = Isles.of(l); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); CrewConfig.ENEMIES.set(false); srv.setDifficulty(Difficulty.NORMAL, true); srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv);
            search: for (int r = 2200; r < 9000; r += 100) for (int k = 0; k < 24; k++) { int x = (int) (Math.cos(k * .2618) * r), z = (int) (Math.sin(k * .2618) * r); if (Ocean.chart(l, x, z, 700).length > 0) continue; boolean deep = true; for (int q = -240; q <= 240 && deep; q += 24) for (int w = -240; w <= 240 && deep; w += 24) deep = t.ground(x + w, z + q) < 50; if (!deep) continue; if (sea == null) sea = new Vec3(x, 63, z); if (bare(x, z)) { sea = new Vec3(x, 63, z); break search; } if (++looked > 40) break search; /* the pack sets ruins into every sea: then the first place has to do */ }
            check("open water found", sea != null, sea + ""); alice = ShipTest.mock(srv, "Alice"); alice.setGameMode(GameType.SURVIVAL); alice.setInvulnerable(false); alice.setNoGravity(true); alice.teleportTo(l, sea.x, 90, sea.z, 0, 0); l.getChunkSource().move(alice); for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) l.setChunkForced(((int) sea.x >> 4) + x, ((int) sea.z >> 4) + z, true);
        });
        step(5, "guardian", () -> { Isle t = Isles.of(l).temple(); if (t == null) { note("no End temple in this world"); return; } double e = t.radius(); boolean all = true; for (double d : new double[]{0, 100, 250, 340}) all &= Raiders.guarded(l, t.x + e + d, t.z) && Raiders.guarded(l, t.x, t.z - e - d); check("the End guardian's sea is closed to pirates, and only that", all && !Raiders.guarded(l, t.x + e + 360, t.z) && Raiders.send(l, a == null ? ghostly(t.x + e + 150, t.z) : a, Type.FIGHTER, 3) == false, "temple at " + t.x + " " + t.z + ", " + (int) (2 * t.radius()) + " wide"); });
        until(12000, "sea", () -> { for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) if (!l.hasChunk(((int) sea.x >> 4) + x, ((int) sea.z >> 4) + z)) return false; return true; });
        step(5, "small raft", () -> { for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) l.setChunkForced(((int) sea.x >> 4) + x, ((int) sea.z >> 4) + z, false); at = sea; a = ship(5, 5, 0, 1, false); });

        if (DUELS > 0) { for (int i = 0; i < DUELS; i++) fight("raft with one cannon", 5, 5, 0, 1, FOE, 1); step(5, "duels", () -> { check("no " + FOE + " runs into a raft" + (FOE == Type.WARSHIP ? "" : ", and a lone captain wins them all"), (sunk == 0 || FOE == Type.WARSHIP) && touched == 0 && !drowned, won + " won, " + sunk + " lost, touched in " + touched + (drowned ? ", one pressed under whole" : "")); check("nor does she lie beside one with her sails taken in", stillest <= 200, stillest + " ticks at most"); note("DUELS " + won + " won, " + sunk + " lost of " + DUELS + ", touched in " + touched); }); return; }
        if (Boolean.getBoolean("endlessocean.raidertest.beside")) { beside(); return; }
        // ---- how they come: by themselves, built over many ticks, on a course of their own
        step(100, "wait for one", () -> { CrewConfig.ENEMIES.set(true); check("a raft with people aboard can meet enemies", Raiders.hunts(l, a), ""); CrewConfig.ENEMIES.set(false); check("one is sent", Raiders.send(l, a, Type.WARSHIP, 4), ""); d1 = d2 = 0; t0 = l.getGameTime(); });
        until(6000, "built", () -> { double ms = srv.getAverageTickTimeNanos() / 1e6; d1 = Math.max(d1, ms); g = Fleet.of(l).all().stream().filter(v -> v.kind == Vessel.Kind.GHOST && Raiders.levelOf(v.id) > 0).findFirst().orElse(null); return g != null; });
        step(5, "there", () -> { check("she appears far off", g != null && g.at.distanceTo(a.at) > 90, g == null ? "" : g.name + " at " + f(g.at.distanceTo(a.at)) + " after " + (l.getGameTime() - t0) + " ticks, mean tick at most " + f(d1) + " ms"); d2 = 1e9; });
        until(2400, "passing", () -> { if (g == null) return true; if (l.getGameTime() % 200 < 5) note("course: apart " + f(g.at.distanceTo(a.at)) + " speed " + f(g.speed()) + " yaw " + f(Math.toDegrees(g.yaw)) + " rudder " + f(g.rudder) + " edge " + f(g.edge)); d2 = Math.min(d2, g.at.distanceTo(a.at)); return Raiders.hostile(g.id); });
        step(5, "provoked", () -> { check("she minds her own course until the raft is within her range, and attacks then", g != null && Raiders.hostile(g.id) && d2 < CrewConfig.RANGE_WARSHIP.get() + 3 && d2 > CrewConfig.RANGE_WARSHIP.get() - 25, "at " + f(d2)); check("which counts as a battle for whoever is aboard", Raiders.battling(alice), ""); Raiders.LAST_WARNING = -1; n1 = (int) l.getGameTime(); });
        until(2000, "first fuse", () -> Raiders.LAST_WARNING >= 0);
        step(5, "warned", () -> check("the horn comes well before the first shot", Raiders.LAST_WARNING - n1 >= CrewConfig.ENEMY_WARNING.get() * 20 - 20, (Raiders.LAST_WARNING - n1) + " ticks"));
        step(5, "fled", () -> { Vessel away = a; Shipyard.afloat(l, away, a.at.add(0, 0, -190)); note("apart after the jump " + (g == null ? "gone" : f(g.at.distanceTo(a.at)))); });
        until(1500, "loses interest", () -> g == null || !Raiders.hostile(g.id)); step(130, "gave up", () -> { check("she gives up a ship that got away", g != null && !Raiders.hostile(g.id), g == null ? "gone" : "apart " + f(g.at.distanceTo(a.at)) + ", ours at " + a.at + ", hers at " + g.at + ", loaded " + (a.sub(l) != null) + " " + (g.sub(l) != null)); check("and the battle is over", !Raiders.battling(alice), ""); if (g != null) Raiders.dismiss(l, g); g = null; });
        // ---- by chance, over ten minutes of sailing
        step(20, "chance", () -> { CrewConfig.ENEMIES.set(true); n1 = 0; t0 = l.getGameTime(); });
        int trips = Boolean.getBoolean("endlessocean.raidertest.short") ? 2 : 6; for (int i = 0; i < trips; i++) { step(5, "trip", () -> { t0 = l.getGameTime(); g = null; }); until(12000, "trip " + i, () -> { g = Fleet.of(l).all().stream().filter(v -> v.kind == Vessel.Kind.GHOST && Raiders.levelOf(v.id) > 0).findFirst().orElse(null); return g != null; }); int k = i; step(5, "met", () -> { if (g != null) n1++; note("trip " + k + ": " + (g == null ? "nobody" : "level " + Raiders.levelOf(g.id) + " after " + (l.getGameTime() - t0) / 1200.0 + " minutes")); if (g != null) Raiders.dismiss(l, g); g = null; }); }
        step(5, "trips", () -> { check("most trips of ten minutes meet somebody", n1 >= trips * 0.8, n1 + " of " + trips); CrewConfig.ENEMIES.set(false); });

        // ---- fights
        if (STUCK) { fight("sloop with four cannons", 15, 7, 3, 4, Type.CARRIER, 7); fight("raft with one cannon", 5, 5, 0, 1, Type.CARRIER, 1); for (int i = 0; i < 4; i++) { fight("sloop with four cannons", 15, 7, 3, 4, Type.WARSHIP, 5); fight("raft with one cannon", 5, 5, 0, 1, Type.WARSHIP, 1); } step(20, "end", () -> {}); return; }
        fight("raft with one cannon", 5, 5, 0, 1, Type.FIGHTER, 1); fight("raft with one cannon", 5, 5, 0, 1, Type.CARRIER, 1); fight("raft with one cannon", 5, 5, 0, 1, Type.WARSHIP, 1);
        if (trips > 2) fight("sloop with two cannons", 15, 7, 3, 2, Type.FIGHTER, 5); fight("sloop with four cannons", 15, 7, 3, 4, Type.WARSHIP, 5); fight("sloop with four cannons", 15, 7, 3, 4, Type.CARRIER, 7); fight("ship with six cannons", 27, 11, 5, 6, Type.WARSHIP, 10); fight("ship with six cannons", 27, 11, 5, 6, Type.FIGHTER, 15); fight("ship with six cannons", 27, 11, 5, 6, Type.WARSHIP, 20);
        // ---- one after another in the same place, large ones too, close to a player's ship: none may be thrown about
        for (int i = 0; i < (trips > 2 ? 6 : 2); i++) { Type t = Type.values()[i % 3]; int lv = new int[]{16, 6, 20, 1, 11, 20}[i]; step(30, "berth", () -> { g = Raiders.spawn(l, a, t, lv, a.at.add(38, 0, 70)); }); for (int k = 0; k < 4; k++) step(30, "kept", () -> { if (g != null) Shipyard.afloat(l, g, a.at.add(35, 0, 65)); }); step(100, "gone", () -> { if (g != null) Raiders.dismiss(l, g); g = null; }); }
        step(5, "flung", () -> check("no pirate ship was thrown out of the sea", Raiders.FLUNG == 0, Raiders.FLUNG + " times"));
        // ---- what they cost: three afloat and fighting, against the same sea without them
        step(30, "last", () -> { at = new Vec3(alice.getX(), 63, alice.getZ()); remove(a); a = null; }); step(5, "quiet ship", () -> a = ship(27, 11, 5, 0, false));
        step(200, "alone", () -> { Fleet.spentSoFar(); Crews.cost = 0; t0 = l.getGameTime(); });
        step(600, "cost alone", () -> { long n = l.getGameTime() - t0; note("COST without pirates: ships " + f(Fleet.spentSoFar() / n) + " ms a tick, crews and pirates " + f(Crews.cost / 1e6 / n) + ", whole tick " + f(srv.getAverageTickTimeNanos() / 1e6)); for (int i = 0; i < 3; i++) if (Raiders.spawn(l, a, Type.values()[i], 6, a.at.add(i * 60 - 60, 0, 66)) == null) note("one was not built"); });
        step(200, "three", () -> { Fleet.spentSoFar(); Crews.cost = 0; t0 = l.getGameTime(); });
        step(800, "cost", () -> { long n = l.getGameTime() - t0; double c = Crews.cost / 1e6 / n; n1 = (int) Fleet.of(l).all().stream().filter(v -> Raiders.levelOf(v.id) > 0).count(); note("COST with " + n1 + " pirates: ships " + f(Fleet.spentSoFar() / n) + " ms a tick, crews and pirates " + f(c) + ", whole tick " + f(srv.getAverageTickTimeNanos() / 1e6)); check("crews and courses of three pirates cost little", n1 == 3 && c < 3, f(c) + " ms a tick"); });
        step(20, "end", () -> note("ticks at the speed of play, waiting for the world: " + slowly));
    }
    /** Lays a pirate hull to hull with a raft: across her bow, and with the bow on the raft. */
    private static void lay(boolean bow) { var b = g.sub(l).boundingBox(); double reach = 2.5 + (bow ? Math.max(b.maxX() - b.minX(), b.maxZ() - b.minZ()) : Math.min(b.maxX() - b.minX(), b.maxZ() - b.minZ())) / 2, k = g.yaw + (bow ? 0 : Math.PI / 2); Shipyard.afloat(l, g, new Vec3(a.at.x - Math.sin(k) * reach, 63, a.at.z - Math.cos(k) * reach)); }
    /** -Dendlessocean.raidertest.beside=true: every kind of pirate laid against a raft gets off again, and a raft that is really lost goes down with a pirate beside her as it does alone. */
    private static void beside() {
        for (Type t : Type.values()) for (int k = 0; k < 6; k++) { boolean bow = k % 2 == 1; String n = t + (bow ? " with her bow on a raft" : " along a raft");
            step(30, "clear", () -> { at = new Vec3(a.at.x, 63, a.at.z); remove(a); a = null; }); step(5, "launch", () -> a = ship(5, 5, 0, 0, false));
            step(60, "meet", () -> { g = Raiders.spawn(l, a, t, 1, a.at.add(50, 0, 40)); if (g == null) check(n + " is there", false, ""); }); until(1500, "hostile", () -> g == null || Raiders.hostile(g.id));
            step(5, "laid", () -> { if (g == null) return; lay(bow); t0 = l.getGameTime(); d1 = Crew.gap(l, g, a); d2 = 0; n1 = -1; TRACE.clear(); }); until(1200, "off", () -> { if (g == null || g.sub(l) == null || a.sinking || a.sub(l) == null) return true; long now = l.getGameTime() - t0; trace(now); d2 = Math.max(d2, Crew.gap(l, g, a)); if (d2 > 8) n1 = (int) now; return n1 >= 0; });
            step(5, "result", () -> { check(n + " gets off again within half a minute, and the raft floats", n1 >= 0 && n1 <= 600 && !a.sinking && a.sub(l) != null, "gap " + f(d1) + " at first, clear after " + n1 + " ticks, raft worn " + a.damage.size() + " lost " + f(a.lost)); if (n1 < 0 || n1 > 600) for (String q : TRACE) note("TRACE " + q); if (g != null) Raiders.dismiss(l, g); g = null; });
        }
        // what is really lost: nobody near, a pirate close by, a pirate that has just touched her
        for (int w = 0; w < 2; w++) for (int k = 0; k < 3; k++) { int walls = w * 2, how = k; String n = (walls == 0 ? "a raft shot to pieces" : "an open boat with holes in her bottom") + (how == 0 ? ", alone" : how == 1 ? ", a pirate held against her" : ", just touched by a pirate"); 
            step(30, "clear", () -> { at = new Vec3(a.at.x, 63, a.at.z); remove(a); a = null; }); step(5, "launch", () -> a = walls == 0 ? ship(7, 7, 0, 0, false) : ClientDemo.boat(l, alice, at, 9, 5, walls, false));
            step(60, "meet", () -> { if (how > 0) { g = Raiders.spawn(l, a, Type.FIGHTER, 1, a.at.add(50, 0, 40)); if (g == null) check(n + ": a pirate is there", false, ""); } }); until(1500, "hostile", () -> how == 0 || g == null || Raiders.hostile(g.id)); step(5, "laid", () -> { if (g != null) lay(false); });
            step(20, "broken", () -> { ServerSubLevel s = a.sub(l); var b = s.getPlot().getBoundingBox(); List<BlockPos> floor = new ArrayList<>(); for (BlockPos p : BlockPos.betweenClosed(b.minX(), a.core.getY(), b.minZ(), b.maxX(), a.core.getY(), b.maxZ())) if (!p.equals(a.core) && !l.getBlockState(p).isAir()) floor.add(p.immutable()); floor.sort(Comparator.comparingDouble(p -> -p.distSqr(a.core))); int most = walls == 0 ? floor.size() * 3 / 4 : floor.size(); n1 = 0;
                for (int i = 0; i < most; i++) { BlockPos p = floor.get(i); if (walls > 0) { if (p.distManhattan(a.core) > 2 || n1 >= 3) continue; } if (ShipDurability.damage(l, p, 1e4f, ShipDurability.Cause.CREATURE)) n1++; } t0 = l.getGameTime(); });
            until(4000, "going down", () -> { if (how == 1 && g != null && g.sub(l) != null && a.sub(l) != null && Crew.gap(l, g, a) > 1 && l.getGameTime() % 40 < 5) lay(false); return a.sinking || a.sub(l) == null; });
            step(5, "result", () -> { check(n + " goes down", a.sinking || a.sub(l) == null, n1 + " blocks broken, sinking after " + (l.getGameTime() - t0) + " ticks, lost " + f(a.lost) + " holes " + a.holes.size() + " water " + f(a.flooded()) + " awash " + f(a.awash()) + ", room for water " + (a.sub(l) == null ? "?" : f(Ships.profile(a.sub(l)).hold))); if (g != null) Raiders.dismiss(l, g); g = null; });
        }
        step(20, "end", () -> {});
    }
    /** A pirate under full sail that makes no way: what holds her. */
    private static void stuck() {
        ServerSubLevel s = g.sub(l); var h = SubLevelContainer.getContainer(l).physicsSystem().getPhysicsHandle(s); StringBuilder d = new StringBuilder(); var b = s.boundingBox();
        for (var o : SubLevelContainer.getContainer(l).getAllSubLevels()) if (o != s && !o.isRemoved()) { var p = o.logicalPose().position(); double far = Math.sqrt(new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).distanceToSqr(new Vec3(p.x(), p.y(), p.z()))); if (far < 30) d.append(" [").append(Fleet.of(o) == null ? "loose" : Fleet.of(o).kind.name()).append(' ').append(Ships.profile((ServerSubLevel) o).blocks).append(" blocks ").append(f(far)).append(" off]"); }
        note("STUCK pull " + f(g.sailPower()) + " thrust " + f(g.motion.thrust) + " ahead " + f(g.motion.ahead) + " leeway " + f(g.motion.leeway) + " velocity " + h.getLinearVelocity(new org.joml.Vector3d()) + " spin " + h.getAngularVelocity(new org.joml.Vector3d()) + " tilt " + f(Math.toDegrees(g.motion.tilt)) + " rudder " + f(g.rudder) + " yaw " + f(Math.toDegrees(g.yaw)) + " heading " + f(Math.toDegrees(g.heading(s))) + " y " + f(s.logicalPose().position().y()) + " mass " + f(s.getMassTracker().getMass()) + " blocks " + Ships.profile(s).blocks + " anchor " + g.anchorDown + g.holding + " edge " + f(g.edge) + " struck " + g.struckTimes + " near:" + d + " touching:" + touching(b)); if (g.edge < 0.5) note("WAITS " + world(b));
    }
    /** The chunks under and before a hull that waits: which are alive, and what the game says about those that are not. */
    private static String world(dev.ryanhcode.sable.companion.math.BoundingBox3dc b) {
        StringBuilder d = new StringBuilder(); double cx = (b.minX() + b.maxX()) / 2, cz = (b.minZ() + b.maxZ()) / 2, hx = (b.maxX() - b.minX()) / 2, hz = (b.maxZ() - b.minZ()) / 2; int dead = 0;
        for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) { BlockPos p = BlockPos.containing(cx + hx * i, 0, cz + hz * k); if (l.isPositionEntityTicking(p)) { d.append(" +"); continue; } var c = new net.minecraft.world.level.ChunkPos(p); d.append(" -").append(c).append(l.getChunkSource().getChunkNow(c.x, c.z) != null ? " full" : " missing").append(l.isNaturalSpawningAllowed(p) ? " open to creatures, out of range" : " in range, closed to creatures"); if (dead++ < 2) d.append(" {").append(l.getChunkSource().getChunkDebugData(c).replace('\n', ' ')).append("}"); }
        d.append("; hull ").append(f(hx * 2)).append(" by ").append(f(hz * 2)).append("; people:"); for (ServerPlayer p : l.players()) d.append(' ').append(p.getGameProfile().getName()).append(" at ").append(p.position()).append(l.isPositionEntityTicking(p.blockPosition()) ? " alive" : " in dead water"); return d + ", tick " + l.getGameTime() + ", pending " + l.getChunkSource().getPendingTasksCount();
    }
    /** Blocks of the world and large creatures in the way of a hull. */
    private static String touching(dev.ryanhcode.sable.companion.math.BoundingBox3dc b) {
        Map<String, Integer> n = new TreeMap<>(); for (BlockPos p : BlockPos.betweenClosed((int) b.minX() - 1, (int) b.minY() - 1, (int) b.minZ() - 1, (int) b.maxX() + 1, (int) b.maxY() + 1, (int) b.maxZ() + 1)) { var s = l.getBlockState(p); if (!s.getCollisionShape(l, p).isEmpty()) n.merge(s.getBlock().getDescriptionId() + " y" + p.getY(), 1, Integer::sum); }
        for (Entity e : l.getEntities((Entity) null, new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).inflate(3), e -> !Crews.hands(g.id).contains(e))) n.merge(EntityType.getKey(e.getType()).toString() + " " + f(e.getBbWidth()), 1, Integer::sum); return n.toString();
    }
    private static int slow, slowly;
    /** -Dendlessocean.raidertest.duel=N: only the lone captain on a raft against a fighter of level 1, so often, with what happened to the raft when she is lost. */
    private static final int DUELS = Integer.getInteger("endlessocean.raidertest.duel", 0); private static final Type FOE = Type.valueOf(System.getProperty("endlessocean.raidertest.foe", "FIGHTER")); private static int won, sunk, touched, still, stillest; private static boolean drowned; private static final ArrayDeque<String> TRACE = new ArrayDeque<>();
    private static void trace(long now) { ServerSubLevel s = a.sub(l); if (s == null) { TRACE.add(now + " raft has no body"); return; } var b = s.boundingBox(); var c = g == null || g.sub(l) == null ? null : g.sub(l).boundingBox(); String gap = c == null ? "-" : f(Math.max(Math.max(c.minX() - b.maxX(), b.minX() - c.maxX()), Math.max(c.minZ() - b.maxZ(), b.minZ() - c.maxZ()))) + " her keel " + f(c.minY());
        TRACE.add(now + ": gap " + gap + ", raft y " + f(b.minY()) + ".." + f(b.maxY()) + " sea " + f(a.motion.sea) + " awash " + f(a.awash()) + " tilt " + f(Math.toDegrees(a.motion.tilt)) + " lost " + f(a.lost) + " worn " + a.damage.size() + " struck " + a.struckTimes + " hers " + g.struckTimes + " sinking " + a.sinking); while (TRACE.size() > 60) TRACE.poll(); }
    private static long down, lost;
    private static void fight(String mine, int len, int wide, int walls, int guns, Type t, int level) {
        step(30, "prepare", () -> { at = new Vec3(a.at.x, 63, a.at.z); remove(a); a = null; }); step(5, "launch", () -> a = ship(len, wide, walls, guns, false));
        step(60, "meet", () -> { hurt = worst = 0; n1 = fired = 0; nearest = 1e9; BALLS.clear(); down = lost = -1; t0 = l.getGameTime(); g = Raiders.spawn(l, a, t, level, a.at.add(60, 0, 40)); if (g == null) check("a " + t + " of level " + level + " is there", false, ""); });
        until(7200, "fight", () -> { if (g == null) return true; guns(); long now = l.getGameTime() - t0; if (DUELS > 0) { if (now < 10) { TRACE.clear(); still = 0; } trace(now); still = g.sub(l) != null && !g.sinking && Crew.gap(l, g, a) < 4 && Math.abs(g.speed()) < 1 ? still + 5 : 0; stillest = Math.max(stillest, still); } if (now % 200 < 5 && now > 200 && g.sub(l) != null && !g.sinking && g.sailPower() > 0 && Math.abs(g.speed()) < 0.9) stuck(); if (now % 400 < 5) note(t + " " + level + " at " + now / 20 + " s: apart " + f(g.at.distanceTo(a.at)) + " speed " + f(g.speed()) + ", hers " + f(Raiders.hull(l, g)) + " water " + f(g.flooded()) + " hands " + Crews.hands(g.id).size() + " sails " + g.sails.size() + " pull " + f(g.sailPower()) + " edge " + f(g.edge) + ", ours lost " + f(a.lost) + " water " + f(a.flooded()) + " holes " + a.holes.size() + ", shots " + n1 + ", hurt " + f(hurt)); if (t == Type.CARRIER && g.at.distanceTo(a.at) > 60 && !g.sinking) { /* we give chase, straight at her */ a.anchorDown = false; Vec3 d = a.at.subtract(g.at).multiply(1, 0, 1).normalize(); Shipyard.afloat(l, a, new Vec3(g.at.x + d.x * 42, 63, g.at.z + d.z * 42)); } if (down < 0 && (g.sinking || Fleet.of(l).get(g.id) == null)) down = now; if (lost < 0 && (a.sinking || a.sub(l) == null)) lost = now; return down >= 0 || lost >= 0; });
        step(5, "result", () -> {
            if (g == null) return; if (DUELS > 0) { if (a.struckTimes > 0) touched++; if (down >= 0 && lost < 0) won++; else { sunk++; drowned |= a.lost < 1 && a.holes.isEmpty(); for (String q : TRACE) note("TRACE " + q); } } String hull = "hers " + f(Raiders.hull(l, g)) + ", ours lost " + f(a.lost) + " water " + f(a.flooded()); note("BALANCE | " + mine + " | " + t + " " + level + " | " + (down >= 0 ? "sunk after " + down / 20 + " s" : lost >= 0 ? "we go down after " + lost / 20 + " s" : "undecided after 360 s") + " | " + n1 + " shots, hers " + fired + ", nearest " + f(nearest) + ", " + a.damage.size() + " of our blocks worn | " + hull + " | " + f(hurt) + " damage to the captain, worst blow " + f(worst));
            if (DUELS == 0) check(t + " " + level + " fights back", fired >= 4 && nearest < 9, fired + " shots, nearest " + f(nearest));
            check("no blow of level " + level + " would kill a healthy player at once", worst < 20, f(worst)); if (level == 1 && t != Type.WARSHIP) check("a lone captain on a raft beats a " + t + " of level 1, unhurried", down >= 0 && lost < 0 && down < (t == Type.CARRIER ? 6600 : 5400) && hurt < 14 * Math.max(1, down / 1200.0), "down " + down + " lost " + lost + " hurt " + f(hurt)); Raiders.dismiss(l, g); g = null;
        });
    }
}
