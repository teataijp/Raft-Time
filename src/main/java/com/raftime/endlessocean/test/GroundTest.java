package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.crew.CrewConfig;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.SeaData;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * Hulls of three sizes, without papers, run onto what stands in the sea (-Dendlessocean.groundtest=true): a shoal, a pillar and a cliff, and with the pack its own
 * ocean pillar and wreck. Slowly nothing may break, however long the wind presses her on; at full sail a cliff must still hurt.
 */
public final class GroundTest {
    private GroundTest() {}
    private record Hull(String name, int len, int wide, int walls) {}
    private static final Hull[] HULLS = {new Hull("small", 9, 5, 2), new Hull("medium", 15, 7, 3), new Hull("large", 28, 13, 5)};
    private record Case(Hull hull, String what, double speed) { @Override public String toString() { return hull.name + " hull, " + what + " at " + speed; } }
    private static final List<Case> CASES = new ArrayList<>(); private static final List<Vec3> USED = new ArrayList<>();
    private static MinecraftServer srv; private static ServerLevel l; private static ServerPlayer p; private static Vessel v; private static Vec3 spot; private static Case now;
    private static int stage, ticks, next, checks, failed, tries, blocks, front, column, touched; private static double most, lean; private static boolean over;

    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void note(String s) { System.out.println("[XTEST] note " + s); }
    private static String f(double d) { return String.format(Locale.ROOT, "%.2f", d); }
    /** The pack's own buildings, by the names it gives them. */
    private static final String PILLAR = "structory_towers:ocean_pillar", WRECK = "towns_and_towers:wreckage_ocean";
    private static boolean known(String id) { return l.registryAccess().registryOrThrow(Registries.STRUCTURE).containsKey(ResourceLocation.parse(id)); }

    /** Deep sea without an island, a place of its own for each case. */
    private static Vec3 lane() {
        Atlas a = Isles.of(l);
        for (int r = 1000; r < 12000; r += 100) for (int k = 0; k < 24; k++) {
            int x = (int) (Math.cos(k * .2618) * r), z = (int) (Math.sin(k * .2618) * r); if (USED.stream().anyMatch(u -> Math.abs(u.x - x) < 160 && Math.abs(u.z - z) < 260) || Ocean.chart(l, x, z, 250).length > 0) continue;
            boolean deep = true; for (int q = -90; q <= 90 && deep; q += 10) for (int w = -50; w <= 50 && deep; w += 10) deep = a.ground(x + w, z + q) < 46; if (deep) return new Vec3(x, 63, z);
        }
        throw new IllegalStateException("no deep sea");
    }
    private static boolean there() { for (int x = -4; x <= 4; x++) for (int z = -5; z <= 5; z++) if (!l.isPositionEntityTicking(BlockPos.containing(spot.x + x * 16, 63, spot.z + z * 16))) return false; return true; }
    private static void fill(int x0, int x1, int z0, int z1, int top) { for (BlockPos q : BlockPos.betweenClosed((int) spot.x + x0, 40, (int) spot.z + z0, (int) spot.x + x1, top, (int) spot.z + z1)) l.setBlock(q, Blocks.PRISMARINE.defaultBlockState(), 2 | 16); }
    /** Puts the obstacle there and finds where a keel first meets it: the row of blocks nearest to a ship that comes from the north. */
    private static boolean build() {
        switch (now.what) {
            case "a shoal" -> fill(-20, 20, 0, 30, now.hull.len < 12 ? 62 : 61); /* a small hull draws less */ case "a pillar" -> fill(-3, 3, 0, 6, 75); case "a cliff" -> fill(-30, 30, 0, 8, 85);
            default -> srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withPermission(4).withPosition(spot), "place structure " + now.what + " " + (int) spot.x + " 40 " + (int) spot.z);
        }
        front = Integer.MAX_VALUE; Map<Integer, Integer> rows = new HashMap<>();
        for (int z = (int) spot.z - 40; z <= (int) spot.z + 40; z++) for (int x = (int) spot.x - 40; x <= (int) spot.x + 40; x++) for (int y = 61; y <= 63; y++) if (l.getBlockState(new BlockPos(x, y, z)).blocksMotion()) rows.merge(x, 1, Integer::sum);
        if (rows.isEmpty()) return false; column = now.what.startsWith("a ") ? (int) spot.x : Collections.max(rows.entrySet(), Map.Entry.comparingByValue()).getKey();
        for (int z = (int) spot.z - 40; z <= (int) spot.z + 40 && front == Integer.MAX_VALUE; z++) for (int x = column - now.hull.wide / 2; x <= column + now.hull.wide / 2; x++) for (int y = 61; y <= 63; y++) if (l.getBlockState(new BlockPos(x, y, z)).blocksMotion()) front = Math.min(front, z);
        return front != Integer.MAX_VALUE;
    }
    private static void rig() {
        int z = -now.hull.len; while (l.getBlockState(v.core.offset(0, 0, z)).isAir()) z++; l.setBlock(v.core.offset(0, 0, z - 1), Reg.RUDDER.get().defaultBlockState().setValue(RudderBlock.FACING, Direction.SOUTH), 3);
        for (int i = 0; i < Reg.GRAND_SAIL.get().size.height; i++) l.setBlock(v.core.offset(0, now.hull.walls + i, 2), Reg.GRAND_SAIL.get().defaultBlockState().setValue(SailBlock.FACING, Direction.SOUTH).setValue(SailBlock.PART, i), 3);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (over) return;
        try {
            if (srv == null) {
                srv = e.getServer(); l = srv.overworld(); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); CrewConfig.ENEMIES.set(false); srv.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, srv);
                p = ShipTest.mock(srv, "Anna"); p.setInvulnerable(true); p.setNoGravity(true); boolean pack = known(PILLAR) && known(WRECK); note("the pack's pillar and wreck are " + (pack ? "there" : "not there, its cases are left out"));
                for (Hull h : HULLS) { for (String w : pack ? List.of(PILLAR, WRECK) : List.of("a shoal", "a pillar", "a cliff")) CASES.add(new Case(h, w, 2.5)); if (!pack) CASES.add(new Case(h, "a cliff", 9)); }
            }
            p.connection.resetPosition(); ticks++;
            switch (stage) {
                case 0 -> { if (next == CASES.size()) { done(); return; } now = CASES.get(next++); v = null; spot = lane(); USED.add(spot); p.teleportTo(l, spot.x, 85, spot.z, 0, 0); l.getChunkSource().move(p); go(); }
                case 1 -> { if (!there()) { if (ticks % 1000 == 0) { p.teleportTo(l, spot.x, ticks % 2000 == 0 ? 85 : 120, spot.z, 0, 0); l.getChunkSource().move(p); /* on a busy machine the game may forget somebody who came from far off */ } if (ticks > 8000) throw new IllegalStateException("no sea at " + spot); return; } if (!build()) { if (++tries < 6) { note(now + ": nothing at the water line near " + spot + ", another place"); next--; } else { tries = 0; check(now + ": there is something to run into", false, "nothing at the water line in six places"); } stage = 0; return; } tries = 0; go(); }
                case 2 -> {
                    if (ticks < 20) return; v = ClientDemo.boat(l, p, new Vec3(column + .5, 63, front - now.hull.len / 2.0 - (now.speed > 5 ? 34 : 10)), now.hull.len, now.hull.wide, now.hull.walls, true); go();
                }
                case 3 -> { if (ticks == 5) rig(); if (ticks < 40) return; ClientDemo.sails(l, v, true); aboard(); blocks = Ships.profile(v.sub(l)).blocks; v.struckTimes = 0; touched = -1; most = lean = 0; go(); }
                case 4 -> {
                    if (v.sub(l) == null || v.sinking) { verdict(true); return; } aboard();
                    // held at the wanted pace until she has touched, and at a slow one for good: wind and current go on pressing her against it
                    double s = v.motion.vz; if (v.struckTimes > 0 && touched < 0) touched = ticks; if (touched < 0) most = Math.max(most, s); lean = Math.max(lean, Math.toDegrees(v.motion.tilt));
                    if (touched < 0 || now.speed < 5) ShipPhysics.push(v, -v.motion.vx * .2, 0, Math.max(-.4, Math.min(.4, now.speed - s)) * .5, 0, -v.motion.wy * .3, 0);
                    if (touched >= 0 && ticks > touched + 300 || ticks > 1200) verdict(false);
                }
            }
        } catch (Throwable t) { t.printStackTrace(); check(now + "", false, t + ""); if (next >= CASES.size() || checks > 60) done(); else { clear(); stage = 0; ticks = 0; } }
    }
    private static void go() { stage++; ticks = 0; }
    private static void aboard() { if (v.sub(l) == null) throw new IllegalStateException("the ship is gone"); ShipSpots.put(p, v.sub(l), Vec3.atLowerCornerOf(v.core).add(.5, now.hull.walls, -2.5)); l.getChunkSource().move(p); }
    private static void clear() { if (v != null && v.sub(l) != null) for (BlockPos q : List.copyOf(v.sails)) l.removeBlock(q, false); }
    private static void verdict(boolean gone) {
        int left = gone && v.sub(l) == null ? 0 : Ships.profile(v.sub(l)).blocks; double worn = 0; for (float w : v.damage.values()) worn += w;
        String d = "came at " + f(most) + ", " + (touched >= 0 ? "touched" : v.at.z > front + now.hull.len ? "passed over it" : "came to rest without a blow") + ", " + v.struckTimes + " blows, " + left + " of " + blocks + " blocks left, " + v.damage.size() + " worn by " + f(worn) + " in all, " + v.holes.size() + " holes, water " + f(v.water) + ", lean at most " + f(lean) + ", sinking " + v.sinking + ", at " + v.at;
        if (now.speed < 5) check(now + ": a scratch and no more", !gone && left == blocks && v.holes.isEmpty() && v.water < 5 && lean < 25, d);
        else { check(now + ": it hurts", touched >= 0 && most > 7 && (gone || left < blocks), d); if (gone) note("and it is the end of her"); }
        if (touched >= 0) MET.merge(now.what, 1, Integer::sum); clear(); stage = 0; ticks = 0;
    }
    private static final Map<String, Integer> MET = new TreeMap<>();
    private static void done() { over = true; check("each of them was really struck by two hulls or more", !MET.isEmpty() && CASES.stream().allMatch(c -> MET.getOrDefault(c.what, 0) > 1), MET + ""); System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.halt(false); }
}
