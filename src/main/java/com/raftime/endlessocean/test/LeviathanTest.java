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
    private static double woke, top, close; private static int air, ticks; private static Vec3 first;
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
        GOAL.forEach((v, g) -> { Vec3 d = g.subtract(v.at).multiply(1, 0, 1); double m = d.length(); if (m < 4) return; d = d.scale(8 / m); ShipPhysics.push(v, (d.x - v.motion.vx) * .1, 0, (d.z - v.motion.vz) * .1, 0, 0, 0); });
        try { watch(); } catch (Throwable x) { x.printStackTrace(); }
        if (until != null) { if (!until.getAsBoolean() && --left > 0) return; until = null; } if (wait-- > 0) return;
        Object[] s = STEPS.poll(); if (s == null) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.halt(false); wait = 1 << 30; return; }
        if (s[3] != null) { until = (BooleanSupplier) s[3]; left = (int) s[0]; wait = 0; return; }
        try { ((Runnable) s[2]).run(); } catch (Throwable x) { x.printStackTrace(); check((String) s[1], false, x.toString()); } wait = (int) s[0]; System.out.println("[XTEST] -- " + s[1]);
    }
    private static SeaData data() { return SeaData.get(srv); }
    private static Mob boss() { return data().bossId != null && l.getEntity(data().bossId) instanceof Mob m ? m : null; }
    private static double out(Vec3 p) { return Math.hypot(p.x - mid.getX(), p.z - mid.getZ()); }

    private static void watch() {
        Mob b = boss(); if (b == null || v == null) return; ticks++; if (first == null) { first = b.position(); say("first seen at " + f(first) + ", " + f(out(first)) + " from the middle, ship at " + f(v.at)); }
        top = Math.max(top, b.getY()); if (!b.isInWater()) air++; ServerSubLevel s = v.sub(l); if (s == null) return; var q = s.boundingBox(); AABB a = b.getBoundingBox();
        double dx = Math.max(0, Math.max(q.minX() - a.maxX, a.minX - q.maxX())), dy = Math.max(0, Math.max(q.minY() - a.maxY, a.minY - q.maxY())), dz = Math.max(0, Math.max(q.minZ() - a.maxZ, a.minZ - q.maxZ())); if (data().phase == SeaData.Phase.EMERGING) close = Math.min(close, Math.sqrt(dx * dx + dy * dy + dz * dz));
    }
    private static Vec3 round(double a, double r) { return new Vec3(mid.getX() + Math.cos(a) * r, 63, mid.getZ() + Math.sin(a) * r); }
    /** Somebody has to be there before the ship, or she is put away at once. */
    private static void arrive(Vec3 at) { for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) l.getChunk((Mth.floor(at.x) >> 4) + x, (Mth.floor(at.z) >> 4) + z); ServerPlayer p = ShipTest.mock(srv, "Sailor" + names++); p.setGameMode(GameType.SURVIVAL); p.setNoGravity(true); p.teleportTo(l, at.x, 80, at.z, 0, 0); l.getChunkSource().move(p); COMING.add(p); }
    private static final ArrayDeque<ServerPlayer> COMING = new ArrayDeque<>();
    private static Vessel launch(Vec3 at) { ServerPlayer p = COMING.poll(); Vessel v = ClientDemo.boat(l, p, at, 27, 11, 5, true); HELM.put(v, p); return v; }
    private static void remove(Vessel v) { ServerPlayer p = HELM.remove(v); GOAL.remove(v); if (p != null) { p.teleportTo(l, 0, 90, 0, 0, 0); p.setNoGravity(true); srv.getPlayerList().remove(p); } ServerSubLevel s = v.sub(l); Fleet.of(l).close(l, v); if (s != null) { s.getPlot().destroyAllBlocks(); Shipyard.discard(l, s); } }

    private static void plan() {
        step(20, "the temple", () -> { mid = Temple.where(l); EOConfig.STORM_DAMAGE.set(0.0); data().nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv); say("temple at " + mid + ", difficulty " + l.getDifficulty() + ", view " + srv.getPlayerList().getViewDistance() + ", simulation " + srv.getPlayerList().getSimulationDistance()); });
        for (int k = 0; k < 4; k++) {
            double a = .3 + k * Math.PI / 2; String side = "side " + k; step(150, side + " crew", () -> arrive(round(a, 420)));
            step(20, side, () -> { Vec3 at = round(a, 420); for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) l.getChunk((Mth.floor(at.x) >> 4) + x, (Mth.floor(at.z) >> 4) + z); v = launch(at); first = null; top = -99; close = 99; air = ticks = 0; woke = 0; });
            step(200, side + " sails", () -> { say("afloat " + (v.sub(l) != null) + " at " + f(v.at) + ", aboard " + v.crew.size()); GOAL.put(v, round(a, 80)); }); step(1, side + " under way", () -> say("after 200 ticks at " + f(v.at) + ", speed " + f(Math.hypot(v.motion.vx, v.motion.vz)) + ", edge " + f(v.edge)));
            await(3200, side, () -> data().phase != SeaData.Phase.NONE || out(v.at) < 86);
            step(1, side + " there", () -> { woke = out(v.at); check(side + ": it wakes", data().phase != SeaData.Phase.NONE, data().phase + " with the ship " + f(woke) + " from the middle"); });
            await(900, side + " fight", () -> data().phase == SeaData.Phase.COMBAT || data().phase == SeaData.Phase.NONE);
            step(400, side + " open", () -> { Mob b = boss(); say(side + ": " + data().phase + ", boss " + (b == null ? "none" : f(b.position()) + " in water " + b.isInWater()) + ", highest " + f(top) + ", nearest to the hull " + f(close) + ", ship " + f(out(v.at)) + " out"); });
            step(1, side + " later", () -> { Mob b = boss(); say(side + " later: boss " + (b == null ? "none" : f(b.position()) + " in water " + b.isInWater() + " floor " + l.getHeight(Heightmap.Types.OCEAN_FLOOR, b.getBlockX(), b.getBlockZ())) + ", " + air + " of " + ticks + " ticks out of the water, ship " + f(v.at)); });
            step(40, side + " away", () -> { Encounter.dismiss(l, data()); remove(v); v = null; });
            step(200, side + " rest", () -> {});
        }
    }
}
