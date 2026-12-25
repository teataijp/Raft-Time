package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.ship.*;
import jdk.jfr.Recording;
import jdk.jfr.consumer.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.*;
import java.time.Duration;
import java.util.*;

/**
 * How fast the world is made in front of somebody who crosses new sea at 12 blocks a second, and who spends the time
 * (-Dendlessocean.sailtest=true): first a player alone, then the same with a ship of the fleet beside them that asks for its way ahead.
 */
public final class SailTest {
    private SailTest() {}
    private static final double SPEED = 12, SECONDS = Double.parseDouble(System.getProperty("endlessocean.sailtest.seconds", "120"));
    private static MinecraftServer srv; private static ServerLevel l; private static ServerPlayer p; private static Vec3 from; private static Vessel v; private static Recording rec; private static int stage = -1, ticks, looks, failed; private static long began, tick0; private static double ahead, least, busy; private static volatile int made;
    private static void say(String s) { System.out.println("[XTEST] note " + s); }

    @SubscribeEvent public static void load(ChunkEvent.Load e) { if (e.isNewChunk() && e.getLevel() instanceof ServerLevel) made++; }
    @SubscribeEvent public static void pre(ServerTickEvent.Pre e) { tick0 = System.nanoTime(); }
    @SubscribeEvent
    public static void post(ServerTickEvent.Post e) {
        double ms = (System.nanoTime() - tick0) / 1e6;
        try {
            if (srv == null) { srv = e.getServer(); l = srv.overworld(); srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv); com.raftime.endlessocean.session.SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); from = ClientDemo.openSea(l); p = ShipTest.mock(srv, "Master"); p.setNoGravity(true); }
            if (stage == 99) return; p.connection.resetPosition(); ticks++; double t = began == 0 ? 0 : (System.nanoTime() - began) / 1e9;
            if (stage < 0) { p.teleportTo(l, from.x, 75, from.z, 0, 0); l.getChunkSource().move(p); if (ticks > 200 && l.getChunkSource().chunkMap.getPlayers(p.chunkPosition(), false).size() >= 0 && front() >= view() - 2 || ticks > 4000) start(0); return; }
            p.setPos(from.x, 75, from.z + SPEED * t); l.getChunkSource().move(p); busy += ms;
            if (stage == 1 && v != null && v.sub(l) != null && ticks % 20 == 0) { var s = v.sub(l); /* she is only there for what she asks of the world, so she is carried along */ v.motion.vz = SPEED; }
            if (ticks % 20 == 0) { double f = front(); ahead += f; least = Math.min(least, f); looks++; }
            if (t > SECONDS) { finish(t); if (stage == 0) start(1); else { stage = 99; System.out.println("[XTEST] DONE 1 checks, " + failed + " failed"); srv.halt(false); } }
        } catch (Throwable x) { x.printStackTrace(); System.out.println("[XTEST] FAIL sailing: " + x + "\n[XTEST] DONE 1 checks, 1 failed"); stage = 99; srv.halt(false); }
    }
    private static int view() { return srv.getPlayerList().getViewDistance(); }
    /** Chunks ahead that are ready, counted from the player. */
    private static int front() { int n = 0, x = p.getBlockX() >> 4, z = p.getBlockZ() >> 4; while (n < view() && l.getChunkSource().getChunkNow(x, z + n + 1) != null) n++; return n; }
    private static void start(int k) throws Exception {
        stage = k; if (k == 1) { from = p.position(); v = ClientDemo.boat(l, p, new Vec3(from.x + 14, 63, from.z), 28, 13, 5, true); }
        ticks = looks = made = 0; ahead = busy = 0; least = 99; rec = new Recording(); rec.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(20)); rec.start(); began = System.nanoTime();
    }
    private static void finish(double t) throws Exception {
        rec.stop(); Path f = Files.createTempFile("sail", ".jfr"); rec.dump(f); rec.close(); String who = stage == 0 ? "alone" : "with a ship";
        say(String.format(Locale.ROOT, "%s, view %d: %.0f blocks in %.0f s, %d new chunks (%.1f a second), ready ahead %.1f chunks on average, %.0f at worst, %.1f ms a tick, %.1f ticks a second", who, view(), SPEED * t, t, made, made / t, ahead / Math.max(1, looks), least, busy / ticks, ticks / t));
        profile(f); Files.deleteIfExists(f);
    }
    private static final String OURS = "com.raftime.endlessocean";
    private static void profile(Path f) throws Exception {
        Map<String, Integer> all = new TreeMap<>(), ours = new TreeMap<>(), stages = new HashMap<>(), mine = new HashMap<>(), leaf = new HashMap<>(), mods = new HashMap<>(), wait = new HashMap<>(); int chunk = 0;
        try (RecordingFile r = new RecordingFile(f)) {
            while (r.hasMoreEvents()) {
                RecordedEvent e = r.readEvent(); if (!e.getEventType().getName().equals("jdk.ExecutionSample") || e.getStackTrace() == null) continue; RecordedThread th = e.getThread("sampledThread"); String n = th == null || th.getJavaName() == null ? "?" : th.getJavaName().replaceAll("[-#]?\\d+", "");
                String first = null, stage = null, mod = null; boolean top = true;
                // what the server thread does under this very test, which stands in for a player who moves
                if (n.equals("Server thread")) { var fr = e.getStackTrace().getFrames(); for (int i = 0; i < fr.size(); i++) if (fr.get(i).isJavaFrame() && fr.get(i).getMethod().getType().getName().endsWith("SailTest")) { StringBuilder b = new StringBuilder(); for (int j = i - 1; j >= Math.max(0, i - 9); j--) { String c = fr.get(j).getMethod().getType().getName(); b.append(c.substring(c.lastIndexOf('.') + 1)).append('.').append(fr.get(j).getMethod().getName()).append(" > "); } wait.merge(b.toString(), 1, Integer::sum); break; } }
                for (RecordedFrame q : e.getStackTrace().getFrames()) {
                    if (!q.isJavaFrame()) continue; String c = q.getMethod().getType().getName(), m = q.getMethod().getName(), s = c.substring(c.lastIndexOf('.') + 1) + "." + m; if (top) { if (!n.equals("Server thread")) leaf.merge(s, 1, Integer::sum); top = false; }
                    if (first == null && (c.startsWith(OURS) || m.contains("eo$"))) first = s; if (mod == null && !c.startsWith("java") && !c.startsWith("it.unimi") && !c.startsWith("jdk") && !c.startsWith("sun")) mod = c.replaceAll("^((?:[^.]+\\.){1,2}[^.]+).*", "$1");
                    if (c.endsWith("ChunkStatusTasks")) stage = m; else if (stage == null && (c.endsWith("ChunkMap") && m.startsWith("save") || c.endsWith("ThreadedLevelLightEngine"))) stage = m;
                }
                all.merge(n, 1, Integer::sum); if (first != null) { ours.merge(n, 1, Integer::sum); mine.merge((n.equals("Server thread") ? "server: " : "making: ") + first, 1, Integer::sum); }
                if (!n.equals("Server thread")) { chunk++; stages.merge((stage == null ? "other" : stage) + (first != null ? " (ours)" : ""), 1, Integer::sum); if (mod != null) mods.merge(mod, 1, Integer::sum); }
            }
        }
        int k = Math.max(1, chunk); all.forEach((n, c) -> { if (c > 30) say(String.format(Locale.ROOT, "  thread %s: %d samples, %.1f%% in our code", n, c, 100.0 * ours.getOrDefault(n, 0) / c)); });
        wait.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(8).forEach(w -> say("  server, " + w.getValue() + " samples: " + w.getKey())); say("  stages of making, % of those threads: " + top(stages, k, 24)); say("  our code by entry: " + top(mine, k, 24)); say("  busiest methods: " + top(leaf, k, 24)); say("  by package: " + top(mods, k, 16));
    }
    private static String top(Map<String, Integer> m, int of, int n) { return String.join(", ", m.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(n).map(e -> e.getKey() + " " + String.format(Locale.ROOT, "%.1f", 100.0 * e.getValue() / of)).toList()); }
}
