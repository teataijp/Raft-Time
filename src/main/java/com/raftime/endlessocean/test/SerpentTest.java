package com.raftime.endlessocean.test;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.session.Serpents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.*;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * Counts the sea serpents of Ice and Fire in fresh ocean (-Dendlessocean.serpenttest=true). serpenttest.share sets our share, serpenttest.chance the
 * mod's own chance for a chunk (to have more to count), serpenttest.chunks how much sea is made. With serpenttest.rules=true it tries every other way
 * a serpent can come instead, and serpenttest.again=true looks after a restart whether it is still there.
 */
public final class SerpentTest {
    private SerpentTest() {}
    private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("iceandfire", "sea_serpent"); private static final BlockPos PLACE = new BlockPos(0, 120, 0);
    private static int checks, failed, born, loaded; private static final Set<UUID> SEEN = new HashSet<>(); private static final List<String> AT = new ArrayList<>();
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void say(String s) { System.out.println("[PACKREPORT] " + s); }
    private static String prop(String n, String or) { return System.getProperty("endlessocean.serpenttest." + n, or); }

    /** Before the first chunk is made. */
    @SubscribeEvent
    public static void before(ServerAboutToStartEvent e) {
        try {
            say("share in our config " + EOConfig.SERPENTS.get()); if (!prop("share", "").isEmpty()) EOConfig.SERPENTS.set(Double.parseDouble(prop("share", ""))); if (!BuiltInRegistries.ENTITY_TYPE.containsKey(KIND)) return;
            Class<?> c = Class.forName("com.iafenvoy.iceandfire.config.IafCommonConfig"); Object i = c.getField("INSTANCE").get(null), s = i.getClass().getField("seaSerpent").get(i), v = s.getClass().getField("spawnChance").get(s);
            say("Ice and Fire's own chance for a chunk " + v.getClass().getMethod("getValue").invoke(v)); if (!prop("chance", "").isEmpty()) { for (var m : v.getClass().getMethods()) if (m.getName().equals("setValue") && m.getParameterCount() == 1) { m.invoke(v, Double.valueOf(prop("chance", ""))); break; } say("set to " + v.getClass().getMethod("getValue").invoke(v)); }
        } catch (ReflectiveOperationException | RuntimeException x) { x.printStackTrace(); check("the mod's settings can be read", false, x.toString()); }
    }
    @SubscribeEvent
    public static void joins(EntityJoinLevelEvent e) { if (e.getLevel().isClientSide || !Serpents.is(e.getEntity())) return; if (e.loadedFromDisk()) loaded++; else if (SEEN.add(e.getEntity().getUUID())) { born++; AT.add(e.getEntity().getBlockX() + " " + e.getEntity().getBlockY() + " " + e.getEntity().getBlockZ()); } }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        MinecraftServer s = e.getServer(); ServerLevel l = s.overworld();
        try {
            int kept = 0, both = 0, ours = 0; double now = EOConfig.SERPENTS.getDefault(); for (int i = 0; i < 40000; i++) { boolean h = Serpents.keep(7, i % 200, i / 200, 0.5); if (h) kept++; if (Serpents.keep(7, i % 200, i / 200, now)) ours++; if (Serpents.keep(7, i % 200, i / 200, 0.25) && !h) both++; }
            check("a share of 0.5 keeps every second chunk's serpent, and a lower one only takes more away", Math.abs(kept - 20000) < 400 && both == 0 && Serpents.keep(7, 3, 4, 1) && !Serpents.keep(7, 3, 4, 0), kept + " of 40000, " + both + " only at 0.25");
            check("our own share lets every fifth one come", now == 0.2 && Math.abs(ours - 8000) < 320, ours + " of 40000 at " + now);
            if (!BuiltInRegistries.ENTITY_TYPE.containsKey(KIND)) { int n = make(s, l, 400, 400, 16); check("sea is made", n == 256, n + " chunks"); } if (!BuiltInRegistries.ENTITY_TYPE.containsKey(KIND)) check("without Ice and Fire nothing is asked and nothing happens", Serpents.ASKED.get() == 0, Serpents.ASKED + " asked"); else if (Boolean.parseBoolean(prop("again", "false"))) { wait = 200; return; } else if (Boolean.parseBoolean(prop("rules", "false"))) rules(s, l); else count(s, l);
        } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t.toString()); }
        System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); s.halt(false);
    }

    /** Makes whole squares of sea at once, so that every core has work, and lets them go again. */
    private static int make(MinecraftServer s, ServerLevel l, int x0, int z0, int wide) throws Exception {
        List<CompletableFuture<?>> f = Collections.synchronizedList(new ArrayList<>()); Thread t = new Thread(() -> { for (int x = 0; x < wide; x++) for (int z = 0; z < wide; z++) f.add(l.getChunkSource().getChunkFuture(x0 + x, z0 + z, ChunkStatus.FULL, true)); }); t.start();
        // the server only works on chunks when a tick has time left, and there is no tick yet
        long end = System.currentTimeMillis() + 240000; while (t.isAlive() || !f.stream().allMatch(CompletableFuture::isDone)) { if (!l.getChunkSource().pollTask()) java.util.concurrent.locks.LockSupport.parkNanos(200000); if (System.currentTimeMillis() > end) throw new IllegalStateException(f.stream().filter(q -> !q.isDone()).count() + " chunks of " + f.size() + " never came"); } int n = 0; for (CompletableFuture<?> q : f) if (q.get() instanceof ChunkResult<?> r && r.isSuccess()) n++; l.getChunkSource().tick(() -> true, false); return n;
    }
    private static void count(MinecraftServer s, ServerLevel l) throws Exception {
        int want = Integer.parseInt(prop("chunks", "10000")), done = 0, before = born, asked = Serpents.ASKED.get(), kept = Serpents.KEPT.get(), row = 0; long t0 = System.currentTimeMillis(), end = t0 + Long.parseLong(prop("seconds", "1000")) * 1000; int x0 = 400, z0 = 400, side = Math.max(1, (int) Math.round(Math.sqrt(want) / 16));
        for (int i = 0; i < side * side && System.currentTimeMillis() < end; i++) { done += make(s, l, x0 + i % side * 16, z0 + i / side * 16, 16); if (++row % 4 == 0) say("sea " + done + " chunks, serpents " + (born - before) + ", tried " + (Serpents.ASKED.get() - asked) + ", let through " + (Serpents.KEPT.get() - kept) + ", " + (System.currentTimeMillis() - t0) / 1000 + " s"); }
        int a = Serpents.ASKED.get() - asked, k = Serpents.KEPT.get() - kept; AT.sort(null); say("serpents at " + String.join("; ", AT)); say(String.format(Locale.ROOT, "RESULT share %.2f: %d chunks of fresh ocean, tried %d, let through %d, in the world %d, %.2f for 1000 chunks", EOConfig.SERPENTS.get(), done, a, k, born - before, (born - before) * 1000.0 / Math.max(1, done)));
        // the mod puts them up to a chunk and a half further on, so some of the last rows belong to chunks beyond the rim that are not made
        check("what was let through is what is in the world", born - before <= k && k - (born - before) <= Math.max(2, k * 8 / 100), (born - before) + " in the world, " + k + " let through"); check("sea was made", done >= 256, done + " chunks");
    }
    private static void rules(MinecraftServer s, ServerLevel l) throws Exception {
        int a = Serpents.ASKED.get(), b = born; make(s, l, 400, 400, 16); check("with a share of 0 no new chunk brings a serpent", Serpents.ASKED.get() - a > 20 && born == b, (Serpents.ASKED.get() - a) + " tried, " + (born - b) + " came"); l.setChunkForced(0, 0, true); l.getChunk(0, 0); EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.get(KIND);
        b = born; s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "summon iceandfire:sea_serpent 8 120 8"); check("a summoned one comes", born == b + 1, (born - b) + " came");
        for (MobSpawnType w : new MobSpawnType[]{MobSpawnType.SPAWN_EGG, MobSpawnType.SPAWNER, MobSpawnType.BREEDING, MobSpawnType.DISPENSER, MobSpawnType.COMMAND}) { int n = 0; for (int i = 0; i < 10; i++) { b = born; Entity e = t.spawn(l, PLACE.offset(8, 0, 8), w); if (e != null && born == b + 1 && !(e instanceof Mob m && m.isSpawnCancelled())) n++; if (e != null) e.discard(); } check("one by " + w + " always comes", n == 10, n + " of 10"); }
        for (double share : new double[]{0, 0.2, 0.5, 1}) { EOConfig.SERPENTS.set(share); int n = 0; for (int i = 0; i < 400; i++) { Mob m = (Mob) t.create(l); m.moveTo(8, 120, 8); EventHooks.finalizeMobSpawn(m, l, l.getCurrentDifficultyAt(PLACE), MobSpawnType.NATURAL, null); if (!m.isSpawnCancelled()) n++; } check("natural spawns at a share of " + share, share == 0 ? n == 0 : share == 1 ? n == 400 : Math.abs(n - 400 * share) < 40, n + " of 400"); }
        EOConfig.SERPENTS.set(0.0); EntityType<?> cow = EntityType.COW; Mob m = (Mob) cow.create(l); m.moveTo(8, 120, 8); EventHooks.finalizeMobSpawn(m, l, l.getCurrentDifficultyAt(PLACE), MobSpawnType.NATURAL, null); check("other creatures are not asked for", !m.isSpawnCancelled() && Serpents.made(1, m), "a cow comes"); s.saveEverything(true, true, true);
    }
    private static int wait = -1;
    /** Saved creatures only come back while the world runs. */
    @SubscribeEvent
    public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) { if (wait < 0 || --wait > 0 && !(e.getServer().overworld().areEntitiesLoaded(ChunkPos.asLong(0, 0)) && wait < 100)) return; wait = -1; again(e.getServer().overworld()); System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false); }
    private static void again(ServerLevel l) { int n = l.getEntities((Entity) null, new AABB(-60, -64, -60, 80, 320, 80), Serpents::is).size(); check("a saved one is still there after a restart, at a share of 0", n >= 1 && loaded >= 1, n + " there, " + loaded + " loaded"); }
}
