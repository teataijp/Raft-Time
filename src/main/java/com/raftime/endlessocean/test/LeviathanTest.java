package com.raftime.endlessocean.test;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.boss.*;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.SeaData;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;
import java.util.function.BooleanSupplier;

/** Real ships sail to the End temple from all sides (-Dendlessocean.leviathantest=true): when its guardian shows itself, where, and whether it keeps to the water. Players are server-side mocks that stand on the decks. */
public final class LeviathanTest {
    private LeviathanTest() {}
    private static int checks, failed, wait = 40, left; private static MinecraftServer srv; private static ServerLevel l; private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>(); private static BooleanSupplier until;
    private static final Map<Vessel, ServerPlayer> HELM = new LinkedHashMap<>(); private static final Map<Vessel, Vec3> GOAL = new HashMap<>(); private static BlockPos mid; private static Vessel v; private static int names;
    private static double woke, top, close, health; private static int air, ticks, water; private static Vec3 spot; private static Vessel other; private static ServerPlayer swimmer;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void say(String s) { System.out.println("[XTEST] note " + s); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r, null}); }
    /** Waits for something, at most that many ticks. */
    private static void await(int most, String n, BooleanSupplier b) { STEPS.add(new Object[]{most, n, null, b}); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.1f", v); }
    private static String f(Vec3 v) { return v == null ? "-" : f(v.x) + " " + f(v.y) + " " + f(v.z); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (srv == null) { srv = e.getServer(); l = srv.overworld(); srv.tickRateManager().setTickRate(60); plan(); }
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) if (p.connection != null) p.connection.resetPosition();
        HELM.forEach((v, p) -> { ServerSubLevel s = v.sub(l); if (s != null && v.core != null) { ShipSpots.put(p, s, new Vec3(v.core.getX() + 2.5, v.core.getY() + 5, v.core.getZ() + .5)); l.getChunkSource().move(p); } });
        if (swimmer != null) { swimmer.setDeltaMovement(Vec3.ZERO); swimmer.setAirSupply(300); if (spot != null && swimmer.distanceToSqr(mid.getX(), 63, mid.getZ()) < 500 * 500) swimmer.setPos(spot.x, 62, spot.z); l.getChunkSource().move(swimmer); }
        for (Vessel x : HELM.keySet()) x.water = 0; // nobody mends or bails here, and the test needs her afloat for a quarter of an hour
        GOAL.forEach((v, g) -> { Vec3 d = g.subtract(v.at).multiply(1, 0, 1); double m = d.length(); d = d.scale(m < 3 ? 0 : 8 / m); ShipPhysics.push(v, (d.x - v.motion.vx) * .1, 0, (d.z - v.motion.vz) * .1, 0, 0, 0); });
        try { watch(); } catch (Throwable x) { x.printStackTrace(); }
        if (until != null) { if (!until.getAsBoolean() && --left > 0) return; until = null; } if (wait-- > 0) return;
        Object[] s = STEPS.poll(); if (s == null) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.halt(false); wait = 1 << 30; return; }
        if (s[3] != null) { until = (BooleanSupplier) s[3]; left = (int) s[0]; wait = 0; return; }
        try { ((Runnable) s[2]).run(); } catch (Throwable x) { x.printStackTrace(); check((String) s[1], false, x.toString()); } wait = (int) s[0]; System.out.println("[XTEST] -- " + s[1]);
    }
    private static int left2;
    /** Who takes it out of the world, and how. */
    @SubscribeEvent public static void leaves(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e) {
        if (e.getLevel() != l || !e.getEntity().getTags().contains(Encounter.TAG) || left2++ > 14) return; StringBuilder o = new StringBuilder(); for (StackTraceElement x : new Throwable().getStackTrace()) { String c = x.getClassName(); if (o.length() < 1500 && !c.startsWith("net.neoforged.bus")) o.append(c.substring(c.lastIndexOf('.') + 1)).append('.').append(x.getMethodName()).append(':').append(x.getLineNumber()).append(" < "); }
        say("the guardian leaves the world, " + e.getEntity().getRemovalReason() + " at " + f(e.getEntity().position()) + ": " + o);
    }
    private static SeaData data() { return SeaData.get(srv); }
    private static Mob boss() { return data().bossId != null && l.getEntity(data().bossId) instanceof Mob m ? m : null; }
    private static double out(Vec3 p) { return Math.hypot(p.x - mid.getX(), p.z - mid.getZ()); }

    /** Free water around its middle: false in rock, under the bed or on dry land. */
    private static boolean stuck(Mob b) { BlockPos p = BlockPos.containing(b.position().add(0, b.getBbHeight() * .5, 0)); return !l.getBlockState(p).getCollisionShape(l, p).isEmpty() || b.getY() < l.getHeight(Heightmap.Types.OCEAN_FLOOR, b.getBlockX(), b.getBlockZ()) - 1; }
    private static double gap(Mob b, Vessel v) { ServerSubLevel s = v == null ? null : v.sub(l); if (s == null) return 99; var q = s.boundingBox(); AABB a = b.getBoundingBox(); double dx = Math.max(0, Math.max(q.minX() - a.maxX, a.minX - q.maxX())), dy = Math.max(0, Math.max(q.minY() - a.maxY, a.minY - q.maxY())), dz = Math.max(0, Math.max(q.minZ() - a.maxZ, a.minZ - q.maxZ())); return Math.sqrt(dx * dx + dy * dy + dz * dz); }
    private static void watch() {
        Mob b = boss(); if (b == null) return; ticks++; String now = data().phase == SeaData.Phase.EMERGING ? "OPENING" : Encounter.doing(); if (now.equals("NONE")) { free++; if (!b.isInWater() && ++air % 10 == 1) say("dry at " + f(b.position()) + " on " + l.getBlockState(b.blockPosition()) + ", ship over it " + (Ships.over(l, b.position()) != null)); longest = Math.max(longest, run = b.isInWater() ? 0 : run + 1); } else run = 0; if (!now.equals(last)) { moves.merge(now, 1, Integer::sum); last = now; }
        if (stuck(b)) { rock++; if (rock % 40 == 1) say("in rock at " + f(b.position()) + " during " + now); } if (v != null) far = Math.max(far, Math.hypot(b.getX() - v.at.x, b.getZ() - v.at.z));
        if (data().phase != SeaData.Phase.EMERGING) return; top = Math.max(top, b.getY()); if (b.getY() > 56) for (Vessel x : HELM.keySet()) close = Math.min(close, gap(b, x)); if (b.getY() > 63 && up == null) { up = b.position(); upFrom = v == null ? null : v.at; } if (b.getY() > 63) down = b.position();
    }
    private static int free, longest, run, rock; private static double far; private static String last = ""; private static Vec3 up, upFrom, down; private static final Map<String, Integer> moves = new TreeMap<>();
    private static Vec3 laid;
    private static void reset() { free = longest = run = rock = air = ticks = 0; far = 0; top = -99; close = 99; up = upFrom = down = null; last = ""; moves.clear(); }
    private static double flat(Vec3 a, Vec3 b) { return a == null || b == null ? -1 : a.subtract(b).horizontalDistance(); }
    private static void swims(String n) { say(n + ": " + ticks + " ticks, " + free + " of them steered by itself, moves " + moves + ", at most " + f(far) + " from the ship"); check(n + ": always in the water", ticks > 0 && longest <= 30 && air * 40 <= free + 400, air + " of " + free + " ticks out of it, " + longest + " in a row"); check(n + ": never in rock", rock == 0, rock + " ticks"); }
    private static void leapt(String n, Vec3 from) {
        check(n + ": it leaps high", top > 76, f(top)); check(n + ": beside the ship, not into it", close > 3 && close < 45, "nearest " + f(close) + " to a hull"); check(n + ": 15 to 64 blocks from her", flat(up, from) > 14 && flat(up, from) < (n.startsWith("two") ? 75 : 64), "up at " + f(up) + ", down at " + f(down) + ", ship at " + f(from)); check(n + ": the fight is on", data().phase == SeaData.Phase.COMBAT && boss() != null && boss().isInWater(), data().phase + "");
    }
    private static void sea(Vec3 at) { for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) l.getChunk((Mth.floor(at.x) >> 4) + x, (Mth.floor(at.z) >> 4) + z); }
    private static Vec3 round(double a, double r) { return new Vec3(mid.getX() + Math.cos(a) * r, 63, mid.getZ() + Math.sin(a) * r); }
    /** Somebody has to be there before the ship, or she is put away at once. */
    private static void arrive(Vec3 at) { for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) l.getChunk((Mth.floor(at.x) >> 4) + x, (Mth.floor(at.z) >> 4) + z); ServerPlayer p = ShipTest.mock(srv, "Sailor" + names++); p.setGameMode(GameType.SURVIVAL); p.setNoGravity(true); p.teleportTo(l, at.x, 80, at.z, 0, 0); l.getChunkSource().move(p); COMING.add(p); }
    private static final ArrayDeque<ServerPlayer> COMING = new ArrayDeque<>();
    private static Vessel launch(Vec3 at) { ServerPlayer p = COMING.poll(); Vessel v = ClientDemo.boat(l, p, at, 27, 11, 5, true); HELM.put(v, p); return v; }
    private static void remove(Vessel v) { ServerPlayer p = HELM.remove(v); GOAL.remove(v); if (p != null) { p.teleportTo(l, 0, 90, 0, 0, 0); p.setNoGravity(true); srv.getPlayerList().remove(p); } ServerSubLevel s = v.sub(l); Fleet.of(l).close(l, v); if (s != null) { s.getPlot().destroyAllBlocks(); Shipyard.discard(l, s); } }

    private static Mob wild; private static Vec3 spot2;
    private static String size(Mob b) { return "scale " + b.getScale() + ", " + b.getBbWidth() + " wide, health " + b.getMaxHealth(); }
    private static void plan() {
        step(20, "the temple", () -> { mid = Temple.where(l); EOConfig.STORM_DAMAGE.set(0.0); EOConfig.BREACH_MIN.set(8); EOConfig.BREACH_MAX.set(14); data().nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv); say("temple at " + mid + ", difficulty " + l.getDifficulty() + ", view " + srv.getPlayerList().getViewDistance() + ", simulation " + srv.getPlayerList().getSimulationDistance()); });
        step(1, "deep sea around it", () -> { Atlas a = Isles.of(l); int n = 0, ok = 0, least = 99; for (int r = 160; r <= 370; r += 10) for (int i = 0; i < 48; i++) { int d = (int) (63 - a.ground((int) (mid.getX() + Math.cos(i * .1309) * r), (int) (mid.getZ() + Math.sin(i * .1309) * r))); n++; if (d >= 25) ok++; least = Math.min(least, d); } check("at least 25 deep from 160 to 370 blocks out", ok == n, ok + " of " + n + ", least " + least); });
        for (int k = 0; k < 4; k++) {
            double a = .3 + k * Math.PI / 2; String side = "side " + k; step(150, side + " crew", () -> arrive(round(a, 400)));
            step(20, side, () -> { Vec3 at = round(a, 400); sea(at); v = launch(at); reset(); woke = 0; });
            step(200, side + " sails", () -> { say("afloat " + (v.sub(l) != null) + " at " + f(v.at) + ", aboard " + v.crew.size()); GOAL.put(v, round(a, 80)); }); step(1, side + " under way", () -> say("after 200 ticks at " + f(v.at) + ", speed " + f(Math.hypot(v.motion.vx, v.motion.vz)) + ", edge " + f(v.edge)));
            await(3200, side, () -> data().phase != SeaData.Phase.NONE || out(v.at) < 110);
            step(1, side + " there", () -> { woke = Temple.ashore(HELM.get(v)); check(side + ": it stirs 200 blocks from the shore", data().phase != SeaData.Phase.NONE && woke > 170 && woke <= 200, data().phase + " with the ship " + f(woke) + " from the shore, " + f(out(v.at)) + " from the middle"); water = v.damage.size(); });
            await(1500, side + " fight", () -> data().phase == SeaData.Phase.COMBAT || data().phase == SeaData.Phase.NONE);
            step(k == 3 ? 40 : 30, side + " landed", () -> {}); step(k == 3 ? 40 : 300, side + " open", () -> { leapt(side, upFrom); check(side + ": it did her no harm", v.damage.size() == water && !v.sinking, water + " to " + v.damage.size() + " worn blocks"); });
            if (k < 3) { step(1, side + " swims", () -> swims(side)); step(40, side + " away", () -> { Encounter.dismiss(l, data()); remove(v); v = null; }); step(200, side + " rest", () -> {}); }
        }
        // the last ship drops anchor close to the island and is left to fight for five minutes
        await(1500, "close to the island", () -> { HELM.get(v).setInvulnerable(true); return Temple.ashore(HELM.get(v)) < 60; /* some temples have rock in the water 50 blocks out */ });
        step(6000, "at anchor", () -> { GOAL.put(v, v.at); reset(); EOConfig.SHIP_HIT.set(0.0); say("at anchor " + f(Temple.ashore(HELM.get(v))) + " from the shore"); });
        step(1, "five minutes", () -> { swims("at anchor"); check("it attacks", moves.size() > 1, moves + ""); check("it stays near her", boss() != null && flat(boss().position(), v.at) < 90, boss() == null ? "none" : f(flat(boss().position(), v.at))); });
        // she sails off, it follows a little way; back within the minute the same one is there
        step(600, "retreat", () -> { Mob b = boss(); if (b != null) b.hurt(l.damageSources().playerAttack(HELM.get(v)), 40); health = data().bossHealth; GOAL.put(v, round(.3 + 3 * Math.PI / 2, 480)); reset(); });
        step(1, "gone a way", () -> swims("in retreat"));
        await(1500, "out of its sea", () -> Temple.ashore(HELM.get(v)) > 270);
        step(300, "back", () -> { health = data().bossHealth; check("she got away", Temple.ashore(HELM.get(v)) > 260, "sinking " + v.sinking); say("out at " + f(Temple.ashore(HELM.get(v))) + ", boss " + (boss() == null ? "not loaded" : f(boss().position()))); GOAL.put(v, round(.3 + 3 * Math.PI / 2, 300)); });
        step(200, "found again", () -> { });
        await(900, "it is there", () -> boss() != null && flat(boss().position(), v.at) < 80);
        step(1, "the same one", () -> { check("back again, the same fight goes on", Encounter.guarding(data()) && boss() != null && flat(boss().position(), v.at) < 90 && boss().getHealth() <= health + 1, data().phase + ", boss " + (boss() == null ? "none" : f(boss().position()) + " health " + boss().getHealth() + " of " + health)); });
        step(1, "everybody leaves", () -> { if (boss() instanceof dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension m) m.sable$setTrackingSubLevel(v.sub(l)); /* lying against her as she goes: this once stopped a server */ remove(v); v = null; });
        step(1, "a watcher", () -> { swimmer = ShipTest.mock(srv, "Watcher"); swimmer.setNoGravity(true); swimmer.setGameMode(GameType.SURVIVAL); swimmer.teleportTo(l, mid.getX() + 900, 100, mid.getZ(), 0, 0); });
        step(1400, "alone for a minute", () -> {}); step(100, "asleep", () -> { check("nobody is in the fight", !Encounter.fighting(swimmer), ""); check("it goes back to sleep when all have left", data().phase == SeaData.Phase.NONE && !Temple.beaten(srv), data().phase + ""); });
        // a swimmer, then somebody who only looks on in creative mode
        for (GameType g : new GameType[]{GameType.SURVIVAL, GameType.CREATIVE}) {
            String n = g == GameType.SURVIVAL ? "a swimmer" : "in creative mode";
            step(120, n, () -> { reset(); Vec3 at = round(2, 240); sea(at); swimmer.setGameMode(g); swimmer.getAbilities().flying = false; swimmer.teleportTo(l, at.x, 62, at.z, 0, 0); spot = at; });
            await(900, n + " waits", () -> data().phase == SeaData.Phase.COMBAT);
            step(1, n + " sees it", () -> { check(n + ": it comes for them too", data().phase == SeaData.Phase.COMBAT && top > 76, data().phase + " highest " + f(top)); check(n + ": near, not onto them", flat(up, spot) > 10 && flat(up, spot) < 60, "up at " + f(up) + ", down at " + f(down) + ", they are at " + f(spot)); });
            step(1200, n + " fights", () -> reset()); step(1, n + " a minute later", () -> { swims(n); check(n + ": it attacks", moves.size() > 1, moves + ""); });
            if (g == GameType.CREATIVE) {
                step(60, "a wild one", () -> { Vec3 at = round(2, 330); wild = (Mob) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(Encounter.LEVIATHAN).spawn(l, BlockPos.containing(at.x, 48, at.z), net.minecraft.world.entity.MobSpawnType.SPAWN_EGG); });
                step(200, "side by side", () -> { Mob b = boss(); check("the guardian is marked and large", b != null && Guardian.is(b) && b.getScale() == EOConfig.LEVIATHAN_SIZE.get().floatValue(), b == null ? "none" : size(b)); check("a wild Leviathan is Cataclysm's own", wild != null && !Guardian.is(wild) && !Encounter.isBoss(wild) && wild.getScale() == 1 && Math.abs(wild.getBbWidth() * EOConfig.LEVIATHAN_SIZE.get() - b.getBbWidth()) < .01, wild == null ? "none" : size(wild));
                    var x = wild.getParts(); var y = b.getParts(); boolean ok = x != null && x.length == y.length; for (int i = 0; ok && i < x.length; i++) ok = Math.abs(x[i].getBbWidth() * EOConfig.LEVIATHAN_SIZE.get() - y[i].getBbWidth()) < .02; check("and so are its parts", ok, ""); check("the watcher is in the fight", Encounter.fighting(swimmer), ""); wild.setHealth(wild.getMaxHealth() - 100); health = wild.getHealth(); wild.heal(20); check("it heals as ever", wild.getHealth() > health, wild.getHealth() + ""); net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag(); b.saveWithoutId(t); check("the mark is saved", t.toString().contains("endlessocean:guardian"), ""); spot2 = wild.position(); wild.kill(); });
                step(20, "wild loot", () -> { var items = l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(spot2, spot2).inflate(60)); check("it leaves its loot", !items.isEmpty(), items.size() + " stacks"); check("the guardian fights on", boss() != null && Encounter.guarding(data()), ""); });
            }
            step(200, n + " leaves", () -> { swimmer.teleportTo(l, mid.getX() + 900, 100, mid.getZ(), 0, 0); Encounter.dismiss(l, data()); });
        }
        // two ships close together
        step(150, "two crews", () -> { spot = null; arrive(round(4, 350)); arrive(round(4, 350).add(34, 0, 0)); });
        step(20, "two ships", () -> { spot = null; Vec3 at = round(4, 350); sea(at); v = launch(at); other = launch(at.add(34, 0, 0)); reset(); GOAL.put(v, round(4, 100)); GOAL.put(other, round(4, 100).add(34, 0, 0)); });
        await(3000, "two ships", () -> data().phase == SeaData.Phase.COMBAT);
        step(30, "two landed", () -> {}); step(200, "two ships meet it", () -> { leapt("two ships", upFrom); GOAL.put(v, v.at); GOAL.put(other, other.at); });
        step(1600, "two ships fight", () -> reset()); step(1, "after that", () -> swims("two ships"));
        step(50, "onto her deck", () -> { Mob b = boss(); ServerSubLevel h = v == null ? null : v.sub(l); if (b == null || h == null) return; Encounter.rest(l, b); var q = h.boundingBox(); b.setPos((q.minX() + q.maxX()) / 2, q.maxY() + .5, (q.minZ() + q.maxZ()) / 2); laid = b.position(); });
        step(1, "off her deck", () -> { Mob b = boss(); check("laid on a hull, it slides off into the water", laid != null && b != null && b.isInWater() && b.getY() < 63, laid == null ? "no ship" : f(laid) + " to " + (b == null ? "none" : f(b.position())) + ", " + Encounter.doing()); });
        step(400, "win", () -> { Mob b = boss(); if (b == null) return; b.setInvulnerable(false); b.setNoAi(false); b.hurt(l.damageSources().genericKill(), Float.MAX_VALUE); if (b.isAlive()) b.kill(); });
        await(400, "won", () -> Temple.beaten(srv)); step(1, "won", () -> check("beaten, the temple is won", Temple.beaten(srv) && data().phase == SeaData.Phase.NONE, data().phase + ""));
        step(300, "quiet", () -> {}); step(1, "for good", () -> check("it never comes back", data().phase == SeaData.Phase.NONE, data().phase + ""));
    }
}
