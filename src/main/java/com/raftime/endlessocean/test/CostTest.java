package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * What ships cost a server, by size (-Dendlessocean.costtest=true). One ship at a time sails in a circle over chunks that were
 * made beforehand. "ours" is time spent in this mod's code; "Sable and the game" is what the whole tick takes more than the same sea without a ship.
 */
public final class CostTest {
    private CostTest() {}
    private static final int[][] HULLS = {{13, 7, 0, 100}, {28, 13, 5, 750}, {48, 19, 8, 2700}}; private static final int REST = 200, LOOK = 400;
    private static MinecraftServer srv; private static ServerLevel l; private static ServerPlayer p; private static Vec3 sea; private static Vessel v; private static int stage = -1, t, checks, failed; private static double tick, ours, peak, bare; private static long began;

    @SubscribeEvent public static void pre(ServerTickEvent.Pre e) { began = System.nanoTime(); }
    @SubscribeEvent
    public static void post(ServerTickEvent.Post e) {
        double ms = (System.nanoTime() - began) / 1e6;
        try {
            if (srv == null) { srv = e.getServer(); l = srv.overworld(); srv.tickRateManager().setTickRate(100); com.raftime.endlessocean.session.SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv); sea = ClientDemo.openSea(l).add(0, 0, 60); p = ShipTest.mock(srv, "Master"); }
            p.connection.resetPosition(); if (v != null && v.sub(l) != null) ShipSpots.put(p, v.sub(l), new Vec3(v.core.getX() + .5, v.core.getY() + Math.max(1, HULLS[stage][2]), v.core.getZ() - HULLS[stage][0] / 2 + 1.5)); else p.teleportTo(l, sea.x, 90, sea.z, 0, 0);
            p.setNoGravity(true); l.getChunkSource().move(p); step(ms);
        } catch (Throwable x) { x.printStackTrace(); done("threw " + x); }
    }
    private static void done(String bad) { if (bad != null) failed++; System.out.println("[XTEST] " + (bad == null ? "ok   " : "FAIL ") + "ship cost: " + bad); System.out.println("[XTEST] DONE " + ++checks + " checks, " + failed + " failed"); stage = 99; t = Integer.MIN_VALUE; srv.halt(false); }

    private static void step(double ms) {
        t++; if (stage == 99) return;
        if (stage < 0) { if (t > 1200) { tick += ms; if (t == 1200 + LOOK) { bare = tick / LOOK; System.out.printf(Locale.ROOT, "[XTEST] note empty sea with one player: %.2f ms a tick%n", bare); next(); } } return; }
        if (t == 5) rig();
        // wheel over, so that she circles where the chunks are already made
        if (t > 60) { var s = ShipControl.station(p); if (s != null) s.right = v.rudder < .95; }
        int from = v == null ? 0 : REST;
        if (t == from || t == from + LOOK + 400) { tick = peak = 0; Fleet.spentSoFar(); }
        if (t > from && t <= from + LOOK || t > from + LOOK + 400 && t <= from + 2 * LOOK + 400) { tick += ms; double o = Fleet.spentSoFar(); ours += o; peak = Math.max(peak, o); }
        if (t == from + LOOK) { note("at rest"); ClientDemo.sails(l, v, true); }
        if (t == from + 2 * LOOK + 400) { note("sailing at " + String.format(Locale.ROOT, "%.1f", v.speed()));
            for (int z = -5; z <= 5; z += 2) for (int x = -2; x <= 2; x += 4) l.destroyBlock(v.core.offset(x, 0, z), false); peak = 0; Fleet.spentSoFar(); }
        if (t > from + 2 * LOOK + 400) { ours += 0; double o = Fleet.spentSoFar(); peak = Math.max(peak, o); tick += ms; }
        if (t == from + 3 * LOOK + 400) { System.out.printf(Locale.ROOT, "[XTEST] note %d blocks, a dozen holes at once: worst tick of ours %.2f ms, water %.0f%n", Ships.profile(v.sub(l)).blocks, peak, v.water); ShipControl.leave(p); var s = v.sub(l); Fleet.of(l).close(l, v); s.getPlot().destroyAllBlocks(); Shipyard.discard(l, s); v = null; next(); }
    }
    private static void note(String how) { System.out.printf(Locale.ROOT, "[XTEST] note %d blocks, %s: ours %.3f ms a tick (worst %.2f), Sable and the game %.2f, whole tick %.2f%n", Ships.profile(v.sub(l)).blocks, how, ours / LOOK, peak, tick / LOOK - bare - ours / LOOK, tick / LOOK); ours = 0; }
    private static void next() { stage++; t = 0; ours = tick = 0; if (stage == HULLS.length) { done(null); return; } int[] h = HULLS[stage]; v = ClientDemo.boat(l, p, sea, h[0], h[1], h[2], h[2] > 0); }
    private static void rig() {
        int[] h = HULLS[stage]; SailBlock b = stage == 0 ? Reg.MEDIUM_SAIL.get() : stage == 1 ? Reg.LARGE_SAIL.get() : Reg.GRAND_SAIL.get();
        for (int z : stage == 0 ? new int[]{3} : stage == 1 ? new int[]{-7, 6} : new int[]{-16, -4, 10}) for (int i = 0; i < b.size.height; i++) l.setBlock(v.core.offset(0, Math.max(1, h[2]) + i, z), b.defaultBlockState().setValue(SailBlock.FACING, Direction.SOUTH).setValue(SailBlock.PART, i), 3);
        // ballast in the hold brings her to the number of blocks asked for
        int n = h[3] - Ships.profile(v.sub(l)).blocks; for (int y = 1; y < h[2] - 1 && n > 0; y++) for (int z = -h[0] / 2 + 5; z < h[0] / 2 - 8; z++) for (int x = 3; x < h[1] / 2 && n > 1; x++) for (int s = -1; s <= 1; s += 2) { BlockPos q = v.core.offset(x * s, y, z); if (l.getBlockState(q).isAir() && l.getBlockState(q.below()).blocksMotion()) { l.setBlock(q, Blocks.SPRUCE_PLANKS.defaultBlockState(), 2 | 16); n--; } }
        BlockPos w = v.core.offset(0, Math.max(1, h[2]), -h[0] / 2 + 2); l.setBlock(w, ClientDemo.wheel(), 3); ShipControl.operate(p, w);
    }
}
