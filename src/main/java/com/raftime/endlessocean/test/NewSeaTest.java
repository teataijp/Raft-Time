package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.crew.CrewConfig;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.SeaData;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.*;
import java.util.*;

/**
 * A plain ship without speed papers sails 60 seconds into sea nobody has ever seen (-Dendlessocean.newseatest=true), on several lanes.
 * How fast the machine makes new sea decides much of it, so the numbers only mean something next to those of an older version on the same machine:
 * newseatest.save=FILE writes them down, newseatest.against=FILE compares. Kept free of anything new, so that it can be put into old versions.
 */
public final class NewSeaTest {
    private NewSeaTest() {}
    private static final int LANES = Integer.getInteger("endlessocean.newseatest.lanes", 3), RAMP = 240, SAIL = 1200;
    private static final String SAVE = System.getProperty("endlessocean.newseatest.save"), AGAINST = System.getProperty("endlessocean.newseatest.against");
    private static MinecraftServer srv; private static ServerLevel l; private static ServerPlayer p; private static Vessel v; private static Vec3 lane, from;
    private static final List<Vec3> USED = new ArrayList<>(); private static final List<Double> PACE = new ArrayList<>(), STILL = new ArrayList<>(), BRAKED = new ArrayList<>();
    private static int stage, ticks, still, braked, checks, failed; private static double top, least; private static long began; private static boolean over;

    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static String f(double d) { return String.format(Locale.ROOT, "%.2f", d); }
    private static double mean(List<Double> a) { return a.stream().mapToDouble(d -> d).average().orElse(0); }
    /** Deep sea without an island for 800 blocks to the south, away from the lanes before it. */
    private static Vec3 lane() {
        Atlas a = Isles.of(l);
        for (int r = 1000; r < 12000; r += 100) for (int k = 0; k < 24; k++) {
            int x = (int) (Math.cos(k * .2618) * r), z = (int) (Math.sin(k * .2618) * r); if (USED.stream().anyMatch(u -> Math.abs(u.x - x) < 500 && Math.abs(u.z - z) < 1500) || Ocean.chart(l, x, z + 400, 700).length > 0) continue;
            boolean deep = true; for (int q = -60; q <= 850 && deep; q += 16) for (int w = -80; w <= 80 && deep; w += 20) deep = a.ground(x + w, z + q) < 50; if (deep) return new Vec3(x, 63, z);
        }
        throw new IllegalStateException("no lane");
    }
    private static boolean there() { for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (!l.isPositionEntityTicking(BlockPos.containing(lane.x + x * 16, 63, lane.z + z * 16))) return false; return true; }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (over) return;
        try {
            if (srv == null) {
                srv = e.getServer(); l = srv.overworld(); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); CrewConfig.ENEMIES.set(false); srv.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, srv);
                p = ShipTest.mock(srv, "Anna"); p.setInvulnerable(true); p.setNoGravity(true);
            }
            p.connection.resetPosition(); ticks++;
            switch (stage) {
                case 0 -> { v = null; lane = lane(); USED.add(lane); p.teleportTo(l, lane.x, 85, lane.z, 0, 0); l.getChunkSource().move(p); next(); }
                case 1 -> { if (there()) { v = ClientDemo.boat(l, p, lane, 15, 7, 3, true); next(); } else if (ticks > 6000) throw new IllegalStateException("no sea at " + lane); }
                case 2 -> { if (ticks == 5) rig(); if (ticks == 30) { ClientDemo.sails(l, v, true); next(); } }
                case 3 -> { aboard(); if (ticks == RAMP) { from = v.at; top = still = braked = 0; least = 99; began = System.nanoTime(); next(); } }
                case 4 -> {
                    aboard(); double s = Math.hypot(v.motion.vx, v.motion.vz); top = Math.max(top, s); least = Math.min(least, s); if (s < 1) still++; if (v.edge < 1) braked++;
                    if (ticks < SAIL) return; double way = v.at.subtract(from).horizontalDistance(), pace = way / (SAIL / 20.0), tps = SAIL / ((System.nanoTime() - began) / 1e9); PACE.add(pace); STILL.add(100.0 * still / SAIL); BRAKED.add(100.0 * braked / SAIL);
                    System.out.println("[XTEST] note lane " + PACE.size() + " from " + lane + ": " + f(way) + " blocks in 60 seconds, " + f(pace) + " a second, top " + f(top) + ", least " + f(least) + ", stood still " + f(100.0 * still / SAIL) + "% and held back " + f(100.0 * braked / SAIL) + "% of the time, " + f(tps) + " ticks a second");
                    check("lane " + PACE.size() + " she is under way at all", top > 6, "top " + f(top)); for (BlockPos q : List.copyOf(v.sails)) l.removeBlock(q, false); if (PACE.size() < LANES) { stage = 0; ticks = 0; } else done();
                }
            }
        } catch (Throwable t) { t.printStackTrace(); check("sailing into new sea", false, t + ""); done(); }
    }
    /** Two grand sails and a rudder on a light hull: about nine blocks a second. */
    private static void rig() {
        for (int z : new int[]{3, -2}) for (int i = 0; i < Reg.GRAND_SAIL.get().size.height; i++) l.setBlock(v.core.offset(0, 3 + i, z), Reg.GRAND_SAIL.get().defaultBlockState().setValue(SailBlock.FACING, Direction.SOUTH).setValue(SailBlock.PART, i), 3);
        int z = -7; while (l.getBlockState(v.core.offset(0, 0, z)).isAir()) z++; l.setBlock(v.core.offset(0, 0, z - 1), Reg.RUDDER.get().defaultBlockState().setValue(RudderBlock.FACING, Direction.SOUTH), 3);
    }
    private static void next() { stage++; ticks = 0; }
    private static void aboard() { if (v.sub(l) == null) throw new IllegalStateException("the ship is gone"); ShipSpots.put(p, v.sub(l), Vec3.atLowerCornerOf(v.core).add(.5, 3, -4.5)); l.getChunkSource().move(p); }
    private static void done() {
        over = true;
        try {
            System.out.println("[XTEST] note all lanes: " + f(mean(PACE)) + " blocks a second, stood still " + f(mean(STILL)) + "%, held back " + f(mean(BRAKED)) + "%");
            if (SAVE != null) { StringBuilder b = new StringBuilder(); for (int i = 0; i < PACE.size(); i++) b.append(PACE.get(i)).append(' ').append(STILL.get(i)).append(' ').append(BRAKED.get(i)).append('\n'); Files.writeString(Path.of(SAVE), b, StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
            if (AGAINST != null) {
                List<Double> pace = new ArrayList<>(), rest = new ArrayList<>(); for (String s : Files.readAllLines(Path.of(AGAINST))) { String[] q = s.split(" "); pace.add(Double.parseDouble(q[0])); rest.add(Double.parseDouble(q[1])); }
                String d = f(mean(PACE)) + " blocks a second against " + f(mean(pace)) + " (" + f(Collections.min(pace)) + " to " + f(Collections.max(pace)) + " on " + pace.size() + " lanes)";
                check("a plain ship loses no speed in new sea against the older version", !PACE.isEmpty() && !pace.isEmpty() && mean(PACE) >= mean(pace) * .95, d); check("and does not stand still more often", mean(STILL) <= mean(rest) + 2, f(mean(STILL)) + "% against " + f(mean(rest)) + "%");
            }
        } catch (Throwable t) { t.printStackTrace(); check("numbers", false, t + ""); }
        System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.halt(false);
    }
}
