package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * Whether creatures stay on the deck of a ship under way (-Dendlessocean.decktest=true): over loaded sea, on a server that needs
 * 100 ms a tick, and where the loaded world ends in front of the ship, with and without the lookout of ShipPhysics.
 */
public final class DeckTest {
    private DeckTest() {}
    /** name, extra ms a tick, whether the loaded world follows the helmsman, lookout on, whether the cows are expected to stay. */
    private record Leg(String name, int lag, boolean follow, boolean waits, boolean stay) {}
    private static final List<Leg> LEGS = List.of(new Leg("plain sailing, no lookout", 0, true, false, false), new Leg("plain sailing", 0, true, true, true), new Leg("100 ms ticks, no lookout", 100, true, false, false), new Leg("100 ms ticks", 100, true, true, true), new Leg("the loaded world ends ahead, no lookout", 0, false, false, false), new Leg("the loaded world ends ahead", 0, false, true, true));
    private static MinecraftServer srv; private static ServerLevel l; private static ServerPlayer p; private static Vessel v; private static final List<Mob> COWS = new ArrayList<>(); private static final List<Vec3> AT = new ArrayList<>();
    private static Vec3 sea, begun; private static int leg = -1, t, checks, failed, air, dead, missed, held, first; private static int[] age; private static int stopped; private static long clock; private static String story;

    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    private static Vec3 local(Entity e) { return Ships.toLocal(v.sub(l).logicalPose(), e.position()); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        try {
            if (srv == null) { srv = e.getServer(); l = srv.overworld(); com.raftime.endlessocean.session.SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv); sea = ClientDemo.openSea(l); p = ShipTest.mock(srv, "Skipper"); next(); }
            if (leg >= LEGS.size()) return; Leg g = LEGS.get(leg); t++; p.connection.resetPosition(); p.setNoGravity(true);
            if (v == null) { p.teleportTo(l, sea.x, 90, sea.z, 0, 0); l.getChunkSource().move(p); if (t == 200) launch(); return; }
            if (v.sub(l) == null) { check(g.name, false, "the ship is gone"); next(); return; }
            Vec3 h = Ships.toWorld(v.sub(l).logicalPose(), Vec3.atBottomCenterOf(v.core.offset(0, 5, -9)));
            if (g.follow || t < 340) { ShipSpots.put(p, v.sub(l), Vec3.atBottomCenterOf(v.core.offset(0, 5, -9))); l.getChunkSource().move(p); }
            // the skipper goes along but the world does not hear of it, as when it cannot be made fast enough
            else { p.setPosRaw(h.x, h.y, h.z); p.setBoundingBox(p.getDimensions(p.getPose()).makeBoundingBox(h)); }
            if (t == 260) for (int i = 0; i < 4; i++) { Mob c = EntityType.COW.create(l); c.goalSelector.removeAllGoals(q -> true); Vec3 w = Crew.world(l, v.core.offset(i % 2 == 0 ? -3 : 3, 5, i < 2 ? -6 : 3)); c.moveTo(w.x, w.y - .4, w.z); c.setPersistenceRequired(); l.addFreshEntity(c); COWS.add(c); }
            if (t == 300) { AT.clear(); age = new int[4]; for (int i = 0; i < 4; i++) { AT.add(local(COWS.get(i))); age[i] = COWS.get(i).tickCount; } ClientDemo.sails(l, v, true); begun = v.at; clock = System.currentTimeMillis(); }
            if (t > 340) { if (g.lag > 0) Thread.sleep(g.lag); watch(); }
            if (t == 1140) finish(g);
        } catch (Throwable x) { x.printStackTrace(); check("deck test", false, "threw " + x); srv.halt(false); leg = 99; }
    }
    private static void launch() {
        v = ClientDemo.boat(l, p, sea, 27, 11, 5, true); LEGS.get(leg); ShipPhysics.waits = LEGS.get(leg).waits; t = 200;
        for (int z : new int[]{-5, 6}) for (int i = 0; i < 14; i++) l.setBlock(v.core.offset(0, 5 + i, z), Reg.LARGE_SAIL.get().defaultBlockState().setValue(SailBlock.FACING, Direction.SOUTH).setValue(SailBlock.PART, i), 3);
    }
    private static void watch() {
        if (v.edge < 1) held++; if (v.edge <= 0) stopped++;
        for (int i = 0; i < COWS.size(); i++) {
            Mob c = COWS.get(i); if (!c.onGround()) air++; if (!l.isPositionEntityTicking(c.blockPosition())) dead++; if (c.tickCount == age[i]) missed++; age[i] = c.tickCount;
            double d = local(c).distanceTo(AT.get(i)); if (d > 2 && first == 0) { first = t; story = "cow " + i + " left at tick " + (t - 340) + ", chunk ticking " + l.isPositionEntityTicking(c.blockPosition()) + ", speed " + f(v.speed()) + ", tilt " + f(Math.toDegrees(v.motion.tilt)) + ", removed " + c.getRemovalReason(); }
        }
    }
    private static void finish(Leg g) {
        double most = 0; for (int i = 0; i < 4; i++) most = Math.max(most, local(COWS.get(i)).distanceTo(AT.get(i)));
        String d = "moved " + f(most) + "; of 3200 cow ticks " + missed + " never came, " + dead + " over ground that does not tick, " + air + " in the air; ship made " + f(v.at.subtract(begun).horizontalDistance()) + " blocks, held back for " + held + " of 800 ticks, to a stop for " + stopped + ", at " + f(800e3 / Math.max(1, System.currentTimeMillis() - clock)) + " ticks a second" + (story == null ? "" : "; " + story);
        if (g.stay) { check(g.name + ": cows stay on deck", most < 1.5, d); check(g.name + ": and she still gets on", v.at.subtract(begun).horizontalDistance() > 40, f(v.at.subtract(begun).horizontalDistance()) + " blocks"); } else System.out.println("[XTEST] note " + g.name + ": " + d);
        for (Mob c : COWS) c.discard(); var s = v.sub(l); Fleet.of(l).close(l, v); s.getPlot().destroyAllBlocks(); Shipyard.discard(l, s); v = null; next();
    }
    private static void next() { leg++; t = air = dead = missed = held = stopped = first = 0; story = null; COWS.clear(); sea = sea.add(0, 0, leg == 0 ? 0 : 400); if (leg == LEGS.size()) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.halt(false); } }
}
