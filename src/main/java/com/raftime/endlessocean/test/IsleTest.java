package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.levelgen.structure.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/**
 * Generates real chunks of the ocean world on a server and checks them. Run with -Dendlessocean.isletest=true.
 * -Dendlessocean.isletest.types=CRESCENT_BAY,HANGING_ISLES picks drawn islands: every one is generated whole, compared with its design, walked over and written to dump/TYPE.vol
 * for tools/isles/preview.py --file. -Dendlessocean.isletest.islands=N adds the N nearest islands of any kind.
 */
public final class IsleTest {
    private static int checks; static int failed;
    /** A world that beta 5 began. */ private static final boolean OLD = Boolean.getBoolean("endlessocean.oldworldtest");
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[ISLETEST] " + (ok ? "ok   " : "FAIL ") + n + (d.isEmpty() ? "" : ": " + d)); }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        MinecraftServer s = e.getServer(); ServerLevel l = s.overworld(); checks = failed = 0;
        try { run(l); live(l); } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t.toString()); STEPS.clear(); }
        begun = true;
    }

    // ------------------------------------------------------------ what needs the server to run on: a queue of steps, one per tick
    private static final ArrayDeque<Runnable> STEPS = new ArrayDeque<>(); private static boolean begun; private static int pause; private static long began, ended; private static volatile boolean clock; private static final List<Integer> ticks = new ArrayList<>(), gaps = new ArrayList<>();
    private static String spread(List<Integer> l) { int[] a = l.stream().mapToInt(Integer::intValue).sorted().toArray(); return a.length == 0 ? "none" : "median " + a[a.length / 2] + ", 99% " + a[a.length * 99 / 100] + ", most " + a[a.length - 1] + " ms, " + Arrays.stream(a).filter(v -> v > 60).count() + " over 60"; }
    private static String frames(StackTraceElement[] t, int from, int n) { StringBuilder b = new StringBuilder(); for (int i = from; i < Math.min(t.length, from + n); i++) b.append(b.isEmpty() ? "" : " < ").append(t[i].getClassName().replaceAll(".*\\.", "")).append('.').append(t[i].getMethodName()); return b.toString(); }
    /** Looks at what the server thread does every 10 ms and counts it, so a stall has a name. */
    private static Map<String, Integer> watch(Thread server) {
        Map<String, Integer> seen = new java.util.concurrent.ConcurrentHashMap<>(); Thread w = new Thread(() -> { while (clock) { StackTraceElement[] t = server.getStackTrace(); int own = -1, test = -1; for (int q = 0; q < t.length; q++) if (t[q].getClassName().startsWith("com.raftime")) { if (t[q].getClassName().contains(".test.")) test = q; else if (own < 0) own = q; }
            String name; if (own >= 0) name = "OURS " + frames(t, own, 1) + " <- " + frames(t, 0, 1); else if (test > 0) name = "TEST calls " + frames(t, 0, 3) + " ... " + frames(t, Math.max(0, test - 7), 7); else { StackTraceElement[] u = Arrays.stream(t).filter(q -> !q.getMethodName().equals("getChunk") && !q.getClassName().contains("MainThreadExecutor") && !q.getClassName().startsWith("java") && !q.getClassName().startsWith("jdk") && !q.getClassName().endsWith("BlockableEventLoop")).toArray(StackTraceElement[]::new); name = (t.length > 0 && t[0].getMethodName().startsWith("park") || frames(t, 0, 1).contains("yield") ? "waits: " : "") + frames(u, 0, 5); } seen.merge(name, 1, Integer::sum); try { Thread.sleep(10); } catch (InterruptedException e) { return; } } }, "stall watch"); w.setDaemon(true); w.start(); return seen;
    }
    private static void after(int ticks, Runnable r) { if (ticks > 0) STEPS.add(() -> pause = ticks); STEPS.add(r); }
    @SubscribeEvent
    public static void pre(ServerTickEvent.Pre e) { began = System.nanoTime(); }
    @SubscribeEvent
    public static void post(ServerTickEvent.Post e) {
        if (!begun) return; long now = System.nanoTime(), ms = (now - began) / 1000000, all = (now - ended) / 1000000; ended = now; if (clock) { ticks.add((int) ms); gaps.add((int) all); }
        if (pause > 0) { pause--; return; } Runnable r = STEPS.poll();
        if (r == null) { begun = false; System.out.println("[ISLETEST] DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false); return; }
        try { r.run(); } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t.toString()); }
    }

    /** Everything wet or burning that a design put above the sea, and its lava. */
    private static final class Fluids {
        final ServerLevel l; final Isle i; final Baked b; final int x0, y0, z0; final Map<BlockPos, FluidState> was = new HashMap<>(); final Set<BlockPos> beside = new HashSet<>();
        Fluids(ServerLevel l, Atlas a, Isle i) {
            this.l = l; this.i = i; b = i.baked(); x0 = i.x - b.nx / 2; z0 = i.z - b.nz / 2; y0 = a.sea.level() - b.sea;
            for (int c = 0; c < b.nx * b.nz; c++) for (int y = 0; y < b.ny; y++) { int k = b.code(c, y); if (!(Baked.running(k) > 0 || Baked.lava(k) > 0 || k == Baked.BUILT + Mat.LAVA.ordinal() || k == Baked.BUILT + Mat.WATER.ordinal() || k == Baked.FLUID && y >= b.sea)) continue; BlockPos p = new BlockPos(x0 + c % b.nx, y0 + y, z0 + c / b.nx); was.put(p, l.getFluidState(p)); }
            for (BlockPos p : was.keySet()) for (Direction d : Direction.values()) { BlockPos q = p.relative(d); if (!was.containsKey(q) && l.getBlockState(q).isAir()) beside.add(q); }
        }
        void force(boolean on) { for (int cx = x0 >> 4; cx <= x0 + b.nx - 1 >> 4; cx++) for (int cz = z0 >> 4; cz <= z0 + b.nz - 1 >> 4; cz++) l.setChunkForced(cx, cz, on); }
        int loaded() { int n = 0; for (int cx = x0 >> 4; cx <= x0 + b.nx - 1 >> 4; cx++) for (int cz = z0 >> 4; cz <= z0 + b.nz - 1 >> 4; cz++) if (l.getChunkSource().getChunkNow(cx, cz) != null) n++; return n; }
        void fill(Block k) { for (BlockPos p : beside) l.setBlock(p, k.defaultBlockState(), 3); }
        void compare(String when) {
            int lost = 0, more = 0, wrong = 0; String first = ""; for (var e : was.entrySet()) { FluidState f = l.getFluidState(e.getKey()); if (!f.equals(e.getValue())) { if (lost++ == 0) first = e.getValue() + " is " + f + " at " + e.getKey().toShortString(); } }
            for (BlockPos p : beside) { FluidState f = l.getFluidState(p); if (!f.isEmpty() && more++ == 0) first += " new " + f + " at " + p.toShortString(); if (!l.getBlockState(p).isAir() && f.isEmpty()) wrong++; }
            check(i.type() + " water and lava lie still " + when, lost + more == 0 && !was.isEmpty(), was.size() + " blocks, " + lost + " changed, " + more + " of " + beside.size() + " places beside them wet, " + wrong + " otherwise filled " + first);
        }
    }

    private static void live(ServerLevel l) {
        Atlas a = Isles.of(l); for (String n : System.getProperty("endlessocean.isletest.fluids", "CRESCENT_BAY,PROVING_GROUND").split(",")) if (!n.isBlank()) {
            Isle i = pick(a, n.trim()); if (i == null) continue; Fluids[] f = new Fluids[1]; int[] left = {0};
            after(0, () -> { f[0] = new Fluids(l, a, i); f[0].force(true); });
            after(60, () -> { f[0].compare("when chunks tick"); f[0].fill(Blocks.STONE); });
            after(40, () -> f[0].fill(Blocks.AIR));
            after(400, () -> { f[0].compare("after stones were set beside them and broken again"); f[0].force(false); left[0] = 60; });
            for (int k = 0; k < 60; k++) after(0, () -> { if (left[0] > 0 && f[0].loaded() > 0 && i != a.start()) pause = 20; else left[0] = 0; });
            after(0, () -> { int still = f[0].loaded(); System.out.println("[ISLETEST] " + i + " chunks still loaded before the reload: " + still); if (i != a.start()) check(i.type() + " chunks were unloaded", still == 0, still + " still loaded"); f[0].force(true); });
            after(100, () -> { f[0].compare("after a reload"); f[0].fill(Blocks.STONE); }); after(20, () -> f[0].fill(Blocks.AIR)); after(300, () -> { f[0].compare("after a reload and more updates"); f[0].force(false); });
        }
        // the island named for a village gets surveyed; then the answer must be the village itself, standing in the world
        after(0, () -> { for (var tag : List.of(StructureTags.ON_OCEAN_EXPLORER_MAPS, StructureTags.SHIPWRECK, StructureTags.MINESHAFT)) { BlockPos p = FOUND.get(tag); if (p != null) check("what locate named is there: " + tag.location().getPath(), has(l, p, tag), p.toShortString()); } });
        java.util.concurrent.Future<?>[] work = new java.util.concurrent.Future[1]; Isle[] named = new Isle[1]; long[] t0 = new long[1];
        after(0, () -> { BlockPos p = FOUND.get(StructureTags.VILLAGE); if (p == null) return; named[0] = a.near(p.getX(), p.getZ(), 700).stream().min(Comparator.comparingDouble(i -> Math.hypot(i.x - p.getX(), i.z - p.getZ()))).orElse(null); t0[0] = System.nanoTime(); work[0] = a.book.survey(l, named[0]); });
        for (int k = 0; k < 120; k++) after(0, () -> { if (work[0] != null && !work[0].isDone()) pause = 10; });
        after(0, () -> { if (named[0] == null) return; long ms = (System.nanoTime() - t0[0]) / 1000000, s = System.nanoTime(); BlockPos p = l.findNearestMapStructure(StructureTags.VILLAGE, new BlockPos(named[0].x, 63, named[0].z), 50, false); long us = (System.nanoTime() - s) / 1000;
            check("a promised village stands on the island that was named", p != null && a.book.surveyed(named[0]) && Math.hypot(p.getX() - named[0].x, p.getZ() - named[0].z) < 700 && has(l, p, StructureTags.VILLAGE), named[0] + ", surveyed in " + ms + " ms, found " + p + " in " + us + " us, book " + a.book.spots()); });
        // what stays in memory of great islands once nobody is there any more
        if (Boolean.getBoolean("endlessocean.isletest.leak")) {
            List<Isle> great = a.near(0, 0, 9000).stream().filter(i -> i.group() >= 2 && i.group() < 4 && Math.hypot(i.x, i.z) > 1500).sorted(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))).limit(8).toList(); long[] used = new long[great.size() + 1]; after(100, () -> used[0] = heap());
            for (int n = 0; n < great.size(); n++) { Isle i = great.get(n); int k = n, r = i.size() / 32, cx = i.x >> 4, cz = i.z >> 4, need = (2 * r + 1) * (2 * r + 1); int[] have = {0};
                after(0, () -> { for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) l.setChunkForced(cx + x, cz + z, true); }); for (int q = 0; q < 400; q++) after(0, () -> { if (have[0] >= need) return; have[0] = 0; for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (l.getChunkSource().getChunkNow(cx + x, cz + z) != null) have[0]++; if (have[0] < need) pause = 20; });
                after(0, () -> { System.out.println("[ISLETEST] " + i + " stands with " + have[0] + " of " + need + " chunks, heap " + (heap() >> 20) + " MB"); for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) l.setChunkForced(cx + x, cz + z, false); }); after(700, () -> { used[k + 1] = heap(); System.out.println("[ISLETEST] and unloaded again: " + (used[k + 1] >> 20) + " MB, " + l.getChunkSource().getLoadedChunksCount() + " chunks loaded"); }); }
            after(0, () -> { long late = used[great.size()] - used[great.size() / 2]; check("great islands leave nothing behind in memory", great.size() > 5 && late < 120L << 20, great.size() + " islands, heap after each in MB " + Arrays.stream(used).map(u -> u >> 20).boxed().toList()); });
        }
        int secs = Integer.getInteger("endlessocean.isletest.fly", 90); if (secs <= 0) return; ServerPlayer[] p = new ServerPlayer[1]; double[] at = new double[3]; int[] miss = {0, 0, 0}, held = {0}; int[][] drawn = new int[1][]; List<Isle> past = new ArrayList<>(); @SuppressWarnings("unchecked") Map<String, Integer>[] seen = new Map[1];
        after(40, () -> { // the heading that passes over most islands nobody has drawn yet
            int len = secs * 40, most = -1; for (int k = 0; k < 72; k++) { double g = k * Math.PI / 36, ux = Math.cos(g), uz = Math.sin(g); List<Isle> on = new ArrayList<>(); for (Isle i : a.near((int) (ux * len / 2), (int) (uz * len / 2), len / 2 + 300)) { double t = i.x * ux + i.z * uz, d = Math.abs(-i.x * uz + i.z * ux); if (t > 600 && t < len && d < 160 && i.drawn() && i.peek() == null) on.add(i); } if (on.size() > most) { most = on.size(); at[2] = g; past.clear(); past.addAll(on); } }
            p[0] = ShipTest.mock(l.getServer(), "Flyer"); p[0].setGameMode(GameType.SPECTATOR); drawn[0] = Isles.drawn(); System.out.println("[ISLETEST] flying " + len + " blocks at 40 blocks/s over " + past); });
        after(100, () -> { clock = true; ticks.clear(); gaps.clear(); seen[0] = watch(Thread.currentThread()); });
        for (int k = 0; k < secs * 20; k++) after(0, () -> { double nx = at[0] + 2 * Math.cos(at[2]), nz = at[1] + 2 * Math.sin(at[2]); /* like a client, which stops at the edge of what it was sent */ if (l.getChunkSource().getChunkNow((int) Math.floor(nx) >> 4, (int) Math.floor(nz) >> 4) == null) { held[0]++; return; } at[0] = nx; at[1] = nz; p[0].moveTo(at[0], 160, at[1], 0, 0); l.getChunkSource().move(p[0]); boolean gone = l.getChunkSource().getChunkNow((int) Math.floor(at[0]) >> 4, (int) Math.floor(at[1]) >> 4) == null; miss[2] = gone ? miss[2] + 1 : 0; if (gone) miss[0]++; miss[1] = Math.max(miss[1], miss[2]); });
        after(0, () -> { clock = false; int[] d = Isles.drawn(); int late = d[1] - drawn[0][1], built = (int) past.stream().filter(i -> i.peek() != null).count(), reached = (int) past.stream().filter(i -> Math.hypot(i.x, i.z) < Math.hypot(at[0], at[1]) + 300).count(); System.out.println("[ISLETEST] flight: work per tick " + spread(ticks) + "; time from tick to tick " + spread(gaps) + "; " + held[0] + " ticks held at the edge of made chunks, " + (int) Math.hypot(at[0], at[1]) + " blocks flown; ground missing below for " + miss[0] + " of " + secs * 20 + " ticks, longest " + miss[1] + " ticks in a row, islands drawn ahead " + (d[0] - drawn[0][0]) + ", waited for " + late);
            int total = seen[0].values().stream().mapToInt(Integer::intValue).sum(), ours = seen[0].entrySet().stream().filter(q -> q.getKey().startsWith("OURS")).mapToInt(Map.Entry::getValue).sum(); seen[0].entrySet().stream().sorted((q, w) -> w.getValue() - q.getValue()).limit(9).forEach(q -> System.out.println("[ISLETEST]   server thread " + q.getValue() * 100 / Math.max(1, total) + "% " + q.getKey())); seen[0].entrySet().stream().filter(q -> q.getKey().startsWith("OURS")).sorted((q, w) -> w.getValue() - q.getValue()).limit(6).forEach(q -> System.out.println("[ISLETEST]   server thread, ours: " + q.getValue() + " of " + total + " looks " + q.getKey()));
            check("the server thread does not wait for this mod while flying", ours < total * .05, ours + " of " + total + " looks found it in our code"); if (Collections.max(gaps) >= 1000) System.out.println("[ISLETEST] NOTE a tick came " + Collections.max(gaps) + " ms late while flying; see above for who the server thread waited for"); System.out.println("[ISLETEST] the book holds " + a.book.spots().size() + " sites, " + a.book.spots().stream().filter(q -> !q.what().isEmpty()).count() + " with a building"); int[] same = {0, 0}; for (Gazetteer.Spot q : a.book.spots()) if (!q.what().isEmpty() && same[1] < 12) { same[1]++; ResourceKey<Structure> rk = ResourceKey.create(Registries.STRUCTURE, net.minecraft.resources.ResourceLocation.parse(q.what())); if (l.getChunk(q.x() >> 4, q.z() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getAllStarts().entrySet().stream().anyMatch(w -> w.getValue().isValid() && l.registryAccess().registryOrThrow(Registries.STRUCTURE).getResourceKey(w.getKey()).orElse(null) == rk)) same[0]++; } check("the book tells what the world holds", same[0] == same[1] && same[1] > 0, same[0] + " of " + same[1]);
            check("islands are drawn before the flyer gets there" /* one that lies at the very start of the flight may still be drawn by the worker that needs it */, late <= 1 && built >= reached && d[2] == drawn[0][2], late + " late, " + built + " of " + past.size() + " islands on the way drawn, " + reached + " reached, server thread waited " + (d[2] - drawn[0][2]) + " times"); l.getServer().getPlayerList().remove(p[0]); });
    }

    private static void run(ServerLevel l) throws IOException {
        Atlas a = Isles.of(l); check("the overworld is an ocean", a != null, ""); if (a == null) return;
        Set<Isle> before = new HashSet<>(a.near(0, 0, 6000).stream().filter(i -> i.peek() != null).toList()); /* what the start itself needed */ Map<String, Integer> biomes = new TreeMap<>(); BiomeSource bs = l.getChunkSource().getGenerator().getBiomeSource(); Climate.Sampler sm = l.getChunkSource().randomState().sampler(); long t0 = System.nanoTime();
        for (int x = -9000; x <= 9000; x += 60) for (int z = -9000; z <= 9000; z += 60) for (int y : new int[]{66, 20, -40}) biomes.merge((y == 66 ? "" : "below ") + bs.getNoiseBiome(x >> 2, y >> 2, z >> 2, sm).unwrapKey().map(k -> k.location().toString()).orElse("?"), 1, Integer::sum);
        List<Isle> isles = new ArrayList<>(a.near(0, 0, 6000)); isles.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))); long far = isles.stream().filter(i -> !before.contains(i) && i.drawn() && i != a.start() && i != a.temple() && i.peek() != null).count();
        System.out.println("[ISLETEST] biomes " + biomes); check("deep dark lies under the sea", biomes.containsKey("below minecraft:deep_dark"), ""); check("asking for far biomes builds no islands", far == 0, far + " built, survey took " + (System.nanoTime() - t0) / 1000000 + " ms " + isles.stream().filter(i -> i.drawn() && i != a.start() && i != a.temple() && i.peek() != null).toList());
        search(l, a);
        check("there are islands to find", isles.size() > 20, isles.size() + ""); int close = 0; for (Isle i : isles) for (Isle k : isles) if (i != k && Math.hypot(i.x - k.x, i.z - k.z) < (i.radius() + k.radius()) * .95) close++; check("no two islands overlap", close == 0, close / 2 + " pairs");
        double least = 1e9, sum = 0; String who = ""; for (Isle i : isles) { double[] g = isles.stream().filter(k -> k != i).mapToDouble(k -> Math.hypot(i.x - k.x, i.z - k.z) - i.radius() - k.radius()).sorted().toArray(); if (g[0] < least) { least = g[0]; who = i.toString(); } for (int k = 0; k < 4; k++) sum += g[k] / 4; }
        check("open sea between any two islands", least >= 295, String.format(Locale.ROOT, "least %.0f blocks edge to edge (%s), %.0f on average to the four nearest", least, who, sum / isles.size()));
        // a great ship needs a channel at least 60 blocks wide and 12 deep between any two, the grand islands as well
        int narrow = Integer.MAX_VALUE, pairs = 0; String strait = ""; for (Isle i : isles) for (Isle k : isles) { double d = Math.hypot(i.x - k.x, i.z - k.z); if (i.id().compareTo(k.id()) >= 0 || d - i.radius() - k.radius() > 480) continue; pairs++; int run = 0, wide = 0; for (int q = 0; q <= d; q += 2) { run = a.ground((int) (i.x + (k.x - i.x) * q / d), (int) (i.z + (k.z - i.z) * q / d)) < Atlas.SEA - 12 ? run + 2 : 0; wide = Math.max(wide, run); } if (wide < narrow) { narrow = wide; strait = i + " and " + k; } }
        check("a great ship finds deep water between neighbours", pairs > 0 && narrow >= 60, narrow + " blocks at the narrowest of " + pairs + " straits, " + strait);
        BlockPos sp = l.getSharedSpawnPos(); BlockPos want = a.start().places(Anchor.SPAWN).get(0).pos(); l.getChunk(sp); BlockState under = l.getBlockState(sp.below()); check("spawn is on the start island's beach", sp.equals(want) && under.is(BlockTags.SAND) && sp.getY() <= Atlas.SEA + 3 && l.getBlockState(sp).getCollisionShape(l, sp).isEmpty(), sp + " standing on " + under);
        for (String n : System.getProperty("endlessocean.isletest.types", "CRESCENT_BAY,HANGING_ISLES,PROVING_GROUND").split(",")) if (!n.isBlank()) { Isle i = pick(a, n.trim()); if (i == null) check(n + " exists within 30,000 blocks", false, ""); else whole(l, a, i); }
        int budget = Integer.getInteger("endlessocean.isletest.islands", 0); for (Isle i : isles.subList(0, Math.min(budget, isles.size()))) if (!i.drawn()) old(l, a, i);
    }
    private static long heap() { for (int k = 0; k < 2; k++) System.gc(); return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory(); }
    private static final Map<net.minecraft.tags.TagKey<Structure>, BlockPos> FOUND = new LinkedHashMap<>();
    private static boolean has(ServerLevel l, BlockPos p, net.minecraft.tags.TagKey<Structure> tag) { return l.getChunk(p.getX() >> 4, p.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getAllStarts().entrySet().stream().anyMatch(e -> e.getValue().isValid() && l.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(e.getKey()).is(tag)); }
    /** The longest search the game itself makes (locate biome, 6,400 blocks around, nothing found) on the server thread, against the same search in an ordinary world. */
    private static void search(ServerLevel l, Atlas a) {
        BiomeSource bs = l.getChunkSource().getGenerator().getBiomeSource(); int[] before = Isles.drawn(); long[] t = new long[2]; Climate.Sampler plain = net.minecraft.world.level.levelgen.RandomState.create(l.registryAccess().asGetterLookup(), net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD, l.getSeed()).sampler();
        for (int k = 0; k < 2; k++) { long s = System.nanoTime(); Climate.Sampler m = k == 0 ? plain : l.getChunkSource().randomState().sampler(); for (int x = -6400; x <= 6400; x += 32) for (int z = -6400; z <= 6400; z += 32) for (int y = -64; y < 320; y += 64) bs.getNoiseBiome(x - 20000 >> 2, y >> 2, z + 20000 >> 2, m); t[k] = (System.nanoTime() - s) / 1000000; }
        int[] after = Isles.drawn(); check("a hopeless biome search costs little more than in an ordinary world", t[1] < 2 * t[0] + 1000 && after[1] == before[1] && after[2] == before[2], t[1] + " ms, ordinary world " + t[0] + " ms, islands built for it " + (after[1] - before[1]));
        for (net.minecraft.tags.TagKey<Structure> tag : List.of(StructureTags.VILLAGE, StructureTags.ON_WOODLAND_EXPLORER_MAPS, StructureTags.ON_OCEAN_EXPLORER_MAPS, StructureTags.SHIPWRECK, StructureTags.MINESHAFT)) {
            before = Isles.drawn(); BlockPos from = new BlockPos(20000, 63, -20000); long s = System.nanoTime(); BlockPos p = l.findNearestMapStructure(tag, from, 50, false); long ms = (System.nanoTime() - s) / 1000000; after = Isles.drawn(); boolean first = tag == StructureTags.VILLAGE; // the first call also loads classes and lists
            check("locate " + tag.location().getPath() + " answers at once", p != null && ms < (first ? 2500 : 250) && after[2] == before[2], ms + " ms, found " + p + (p == null ? "" : ", " + (int) Math.hypot(p.getX() - from.getX(), p.getZ() - from.getZ()) + " blocks away") + ", server thread waited for " + (after[2] - before[2])); if (p != null) FOUND.put(tag, p); }
    }
    /** An island by type (CRESCENT_BAY) or by the key of its layout (the_last_mooring). */
    private static Isle pick(Atlas a, String n) { return n.equals(n.toLowerCase(Locale.ROOT)) ? a.near(0, 0, 30000).stream().filter(q -> q.layout().equals(n)).min(Comparator.comparingDouble(q -> Math.hypot(q.x, q.z))).orElse(null) : nearest(a, IsleType.valueOf(n)); }
    private static Isle nearest(Atlas a, IsleType t) { return a.near(0, 0, 30000).stream().filter(i -> i.type() == t).min(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))).orElse(null); }

    /** Whether a light is part of something of forty blocks or more, over chains, fences and other thin things as well. */
    private static boolean fastened(ServerLevel l, BlockPos from) {
        Set<BlockPos> seen = new HashSet<>(Set.of(from)); ArrayDeque<BlockPos> q = new ArrayDeque<>(seen); while (!q.isEmpty() && seen.size() < 40) { BlockPos u = q.poll(); for (Direction d : Direction.values()) { BlockPos g = u.relative(d); if (seen.contains(g)) continue; BlockState s = l.getBlockState(g); if (s.isAir() || s.getCollisionShape(l, g).isEmpty()) continue; seen.add(g); q.add(g); } } return seen.size() >= 40;
    }
    /** What stands between a sign and the eyes of a reader four blocks away, or null. */
    private static String covered(ServerLevel l, BlockPos p) {
        BlockState s = l.getBlockState(p); Direction d; if (s.getBlock() instanceof WallSignBlock) d = s.getValue(WallSignBlock.FACING); else { int r = s.getValue(StandingSignBlock.ROTATION); if (r % 4 != 0) return null; d = Direction.from2DDataValue(r / 4); }
        for (int[] k : Sight.SPACE) { BlockPos q = p.relative(d, k[0]).above(k[1]); BlockState o = l.getBlockState(q); if (!o.getCollisionShape(l, q).isEmpty()) return p.toShortString() + " behind " + name(o) + " at " + k[0] + "/" + k[1]; } return null;
    }
    /** Generates one drawn island to the end and holds it against its design. */
    static void whole(ServerLevel l, Atlas a, Isle i) throws IOException {
        long t = System.nanoTime(); Baked b = i.baked(); long drew = (System.nanoTime() - t) / 1000000; String n = i.layout().isEmpty() ? i.type().name() : i.layout(); int x0 = i.x - b.nx / 2, z0 = i.z - b.nz / 2, y0 = a.sea.level() - b.sea; t = System.nanoTime(); int chunks = 0; Registry<Structure> sr = l.registryAccess().registryOrThrow(Registries.STRUCTURE); Map<String, Integer> found = new TreeMap<>(); List<BoundingBox> built = new ArrayList<>();
        for (int cx = x0 >> 4; cx <= x0 + b.nx - 1 >> 4; cx++) for (int cz = z0 >> 4; cz <= z0 + b.nz - 1 >> 4; cz++) { ChunkAccess c = l.getChunk(cx, cz); chunks++; for (var en : c.getAllStarts().entrySet()) if (en.getValue().isValid()) { found.merge(String.valueOf(sr.getKey(en.getKey())), 1, Integer::sum); for (StructurePiece q : en.getValue().getPieces()) built.add(q.getBoundingBox()); } }
        System.out.printf("[ISLETEST] %s %s at %d %d: drawn in %d ms, %d chunks in %d ms, sites %d, structures %s%n", n, b.pal, i.x, i.z, drew, chunks, (System.nanoTime() - t) / 1000000, i.sites(a).size(), found);
        Volume v = new Volume(b.nx, b.nz, b.ny, 1, b.sea, Mat.WATER, Mat.STONE); BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(); Map<String, Integer> fills = new HashMap<>(); int reef = 0, weedy = 0, tall = 0, rock = 0, holes = 0, extra = 0, open = 0, made = 0, lost = 0; Map<String, Integer> gone = new TreeMap<>(), tops = new TreeMap<>(), life = new TreeMap<>(); String firstHole = "", firstExtra = ""; List<BlockPos> lights = new ArrayList<>(), signs = new ArrayList<>();
        for (int c = 0; c < v.n2; c++) {
            int x = x0 + c % b.nx, z = z0 + c / b.nx; ChunkAccess ch = l.getChunk(x >> 4, z >> 4); boolean ring = b.ring(c), top = true; List<BoundingBox> here = built.stream().filter(q -> x >= q.minX() && x <= q.maxX() && z >= q.minZ() && z <= q.maxZ()).toList(); // huge islands hold hundreds of pieces
            for (int y = b.ny - 1; y >= 0; y--) {
                p.set(x, y0 + y, z); BlockState s = ch.getBlockState(p); if ((s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT)) && b.code(c, y) < Baked.BUILT) { weedy++; if (y0 + y > a.weeds(x, z)) tall++; } Mat m = look(s); v.set(c, y, m == Mat.WATER && s.is(Blocks.WATER) && !s.getFluidState().isSource() ? Mat.AIR : m); /* one wades through running water */ if (ring || y == 0) continue; int k = b.code(c, y); if (top && m.kind == 1) { top = false; if (y >= b.sea) { tops.merge(name(s), 1, Integer::sum); life.merge(l.getBiome(p).unwrapKey().map(q -> q.location().getPath()).orElse("?"), 1, Integer::sum); } }
                boolean house = false; for (BoundingBox q : here) if (q.isInside(p)) { house = true; break; } if (house) continue; if (s.getLightEmission() >= 7 && BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("minecraft") && /* what other mods grow is theirs */ s.getFluidState().isEmpty() && !(s.getBlock() instanceof CaveVines) && !(s.getBlock() instanceof MultifaceBlock) && !s.is(net.neoforged.neoforge.common.Tags.Blocks.ORES)) lights.add(p.immutable()); else if (s.getBlock() instanceof StandingSignBlock || s.getBlock() instanceof WallSignBlock) signs.add(p.immutable());
                if (k == Baked.GUARDED) { rock++; if (m.kind != 1 && m.kind != 3) { if (holes++ == 0) firstHole = name(s) + " at " + p.toShortString(); } }
                else if (k == Baked.AIR || k == Baked.DRY || k == Baked.ROOM || k == Baked.FLUID || Baked.running(k) > 0 || Baked.lava(k) > 0) { open++; boolean heaped = false; if (k == Baked.AIR && !b.kept(c, y)) for (BoundingBox q : built) if (q.inflatedBy(13).isInside(p)) { heaped = true; break; } /* the ground a building of the pack brings along */ if (!heaped && (m == Mat.STONE || m == Mat.GRASS || m == Mat.DIRT) && l.getBiome(p).unwrapKey().map(q -> q.location().getPath().equals("rocky_reef")).orElse(false)) { heaped = true; reef++; } /* a sea of Regions Unexplored that is full of rocks; they stand clear of the routes */ if (!heaped && (m == Mat.STONE || m == Mat.DIRT || m == Mat.GRASS)) { if (extra++ == 0) firstExtra = name(s) + " at " + p.toShortString(); BoundingBox by = null; int at = 40; for (BoundingBox q : built) { int w = Math.max(Math.max(Math.max(q.minX() - x, x - q.maxX()), Math.max(q.minZ() - z, z - q.maxZ())), Math.max(q.minY() - y0 - y, y0 + y - q.maxY())); if (w < at) { at = w; by = q; } } if (extra < 20000) fills.merge(by == null ? "nothing near" : by.toString(), 1, Integer::sum); } }
                else if (k >= Baked.BUILT && k < Baked.BUILT + 112 && !b.blocks.containsKey(c * b.ny + y)) { /* blocks named in full are compared below */ Mat w = Mat.of(k - Baked.BUILT); if (w == Mat.VINE || w == Mat.FLOWERS || w == Mat.WHEAT || w == Mat.KELP) continue; made++; if (s.isAir() && w != Mat.AIR || (w.kind == 1 || w == Mat.LAVA) && m.kind != 1 && m.kind != 3 && s.getCollisionShape(l, p).isEmpty()) { lost++; gone.merge(w + ">" + name(s), 1, Integer::sum); } }
            }
        }
        if (reef > 0) System.out.println("[ISLETEST] NOTE " + reef + " blocks of rock of the biome rocky_reef stand on " + n); System.out.println("[ISLETEST] " + n + " ground " + tops + " biomes " + life);
        check(n + " kelp stays under the troughs of the sea", tall == 0 || OLD /* chunks of beta 5 keep their weeds */, tall + " of " + weedy + " blocks too high"); check(n + " rock is where it was drawn", holes < rock * .01, holes + " holes in " + rock + " guarded blocks " + firstHole); check(n + " nothing fills its open space", extra < open * .001, extra + " of " + open + " " + firstExtra + " beside " + fills.entrySet().stream().sorted((q, w) -> w.getValue() - q.getValue()).limit(3).toList()); check(n + " built blocks stand", lost < Math.max(3, made * .01), lost + " of " + made + " missing " + gone);
        // what the owner saw in 2.0: lights that hang on nothing, signs behind blocks. The old designs only tell
        List<String> loose = lights.stream().filter(q -> !fastened(l, q)).map(q -> name(l.getBlockState(q)) + " " + q.toShortString()).toList(), hid = signs.stream().map(q -> covered(l, q)).filter(q -> q != null).toList(); boolean told = OLD || i.plan().gen() == 1; if (told && loose.size() + hid.size() > 0) System.out.println("[ISLETEST] NOTE " + n + ": loose lights " + loose.stream().limit(6).toList() + ", covered signs " + hid.stream().limit(6).toList());
        check(n + " every light is fastened", told || loose.isEmpty(), loose.size() + " of " + lights.size() + " " + loose.stream().limit(6).toList()); check(n + " every sign can be read", told || hid.isEmpty(), hid.size() + " of " + signs.size() + " " + hid.stream().limit(6).toList());
        int bad = 0, all = 0; for (Isle.Place q : i.places(Anchor.CHEST)) { all++; if (!(l.getBlockEntity(q.pos()) instanceof RandomizableContainerBlockEntity r) || r.getLootTable() == null || l.getServer().reloadableRegistries().getLootTable(r.getLootTable()) == net.minecraft.world.level.storage.loot.LootTable.EMPTY) { bad++; System.out.println("[ISLETEST] chest " + q + " is " + l.getBlockState(q.pos()) + " " + (l.getBlockEntity(q.pos()) instanceof RandomizableContainerBlockEntity r2 ? r2.getLootTable() : null)); } }
        check(n + " chests hold loot", bad == 0, all + " chests, " + bad + " bad");
        Path kept = l.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("endlessocean/isles/overworld/" + i.id() + ".isle"); String same = "missing"; if (Files.exists(kept)) try (DataInputStream in = new DataInputStream(new BufferedInputStream(new java.util.zip.GZIPInputStream(Files.newInputStream(kept))))) { Baked r = Baked.read(in); int d = 0; for (int c = 0; c < b.nx * b.nz; c++) for (int y = 0; y < b.ny; y++) if (r.code(c, y) != b.code(c, y)) d++; same = d == 0 && r.anchors.equals(b.anchors) ? "" : d + " blocks differ"; } check(n + " is kept with the save", same.isEmpty(), same);
        int states = 0, off = 0, dumb = 0; String firstOff = ""; for (var en : b.blocks.entrySet()) { int c = en.getKey() / b.ny; p.set(x0 + c % b.nx, y0 + en.getKey() % b.ny, z0 + c / b.nx); if (b.code(c, en.getKey() % b.ny) < Baked.BUILT) continue; states++; BlockState have = l.getBlockState(p), need; try { need = net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), en.getValue(), false).blockState(); } catch (Exception ex) { need = Blocks.BARRIER.defaultBlockState(); } if (!have.equals(need) && off++ == 0) firstOff = en.getValue() + " is " + have; if (need.hasBlockEntity() && l.getBlockEntity(p) == null) { dumb++; firstOff += " no block entity for " + have; } }
        check(n + " exact blocks are exact", off + dumb == 0, states + " blocks, " + off + " differ, " + dumb + " without block entity " + firstOff);
        if (i.plan().design() instanceof com.raftime.endlessocean.isles.design.ProvingGround) {
            int grown = 0, dug = 0, seen = 0, ore = 0; String what = ""; for (int[] q : new int[][]{{-40, -10, 20, -16, 40, 44}, {-20, -20, -84, 4, 6, -70}}) for (int x = q[0]; x < q[3]; x++) for (int z = q[2]; z < q[5]; z++) { int c = b.col(x, z); for (int y = q[1]; y < q[4]; y++) { p.set(i.x + x, a.sea.level() + y, i.z + z); BlockState s = l.getBlockState(p); boolean firm = b.solid(c, y + b.sea); seen++; if (firm && !s.isSolid()) dug++; if (!firm && !s.isAir() && !s.is(Blocks.WATER)) { if (grown++ == 0) what = name(s) + " at " + p.toShortString(); } if (name(s).endsWith("_ore")) ore++; } }
            check("protected boxes stay as drawn", grown + dug + ore == 0, seen + " blocks, " + grown + " grown over, " + dug + " dug out, " + ore + " ore " + what);
        }
        int weed = 0, sand = 0; for (int c = 0; c < v.n2; c++) if (b.bare(c) && !b.busy(c)) { sand++; for (int y = 1; y < b.sea; y++) if (v.get(c, y) == Mat.KELP.id) { weed++; break; } } if (sand > 0) check(n + " clear water stays clear", weed == 0, weed + " of " + sand + " columns with weeds");
        // the design's own routes, walked over the blocks that are really there
        Volume plan = null; boolean mine = false; for (int q = 0; q < 6 && !mine; q++) { plan = i.plan().design().build(i.drawing(q)); if (i.plan().gen() > 1) { Rim.fade(plan); Escape.free(plan); Support.mend(plan); } mine = like(Baked.of(plan), b); if (!mine && i.plan().gen() == 1 && Lamps.mend(plan) > 0) mine = like(Baked.of(plan), b); /* drawn before beta 5.3, or since */ } boolean kept5 = OLD && !mine && i.plan().gen() == 1; if (kept5) System.out.println("[ISLETEST] NOTE " + n + " stands as its file from beta 5 has it; the design draws it otherwise today, so its routes are not known"); else check(n + " is one of the drawings its place can have", mine, ""); v.needs.addAll(plan.needs); for (int q = 0; q < v.v.length; q++) if (v.v[q] == Mat.KELP.id) v.v[q] = Mat.WATER.id; /* one swims through weeds */ List<String> blocked = Check.problems(v); if (!kept5) check(n + " routes work in the world", blocked.isEmpty(), plan.needs.size() + " routes, blocked " + blocked);
        Path d = Path.of("dump"); Files.createDirectories(d); try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(d.resolve(n + ".vol")))))) { byte[] h = (v.nx + " " + v.nz + " " + v.ny + " " + v.sea + " " + plan.yaw + " " + plan.pitch + " " + plan.zoom + " " + plan.atX + " " + plan.atY + " " + plan.atZ + " " + plan.light + " " + b.pal.replace(' ', '_') + "\n").getBytes(StandardCharsets.UTF_8); o.writeInt(h.length); o.write(h); o.write(v.v); }
    }
    /** Whether two islands are the same drawing. */
    private static boolean like(Baked a, Baked b) { if (a.nx != b.nx || a.nz != b.nz || a.ny != b.ny) return false; for (int c = 0; c < a.nx * a.nz; c += 5) for (int y = 0; y < a.ny; y++) if (a.code(c, y) != b.code(c, y)) return false; return true; }
    private static String name(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(); }
    private static final Map<Block, Mat> SEEN = new IdentityHashMap<>(); private static final Map<String, Mat> NAMES = new HashMap<>(); static { for (Mat m : Mat.values()) NAMES.putIfAbsent(m.block.substring(m.block.indexOf(':') + 1), m); }
    /** The design material that looks most like a block. */
    private static Mat look(BlockState s) {
        return SEEN.computeIfAbsent(s.getBlock(), k -> { String n = name(s); Mat m = NAMES.get(n); if (s.isAir()) return Mat.AIR; if (s.is(BlockTags.CLIMBABLE)) return Mat.VINE; if (s.is(BlockTags.WOODEN_DOORS)) return Mat.FLOWERS; /* one opens it */ if (m != null) return m; if (n.contains("ice")) return Mat.ICE; if (s.is(BlockTags.LEAVES)) return Mat.LEAVES; if (s.is(BlockTags.LOGS)) return Mat.LOG; if (s.is(BlockTags.PLANKS)) return Mat.PLANKS; if (n.contains("seagrass") || n.contains("kelp")) return Mat.KELP; if (n.contains("bubble")) return Mat.WATER; if (n.contains("coral") && !n.contains("block")) return Mat.CORAL_PINK;
            if (n.equals("snow")) return Mat.AIR; if (n.endsWith("_ore") || n.equals("granite") || n.equals("diorite")) return Mat.STONE; boolean soft = s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty(); if (soft && (n.contains("grass") || n.contains("fern") || n.contains("bush"))) return Mat.WHEAT; if (n.endsWith("grass_block") || n.endsWith("_grass") && !soft) return Mat.GRASS; if (n.contains("dirt") || n.contains("mud") || n.equals("farmland")) return Mat.DIRT; if (n.contains("sandstone")) return Mat.SANDSTONE; if (n.contains("terracotta")) return Mat.TERRACOTTA;
            return s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() ? s.getFluidState().isEmpty() ? Mat.FLOWERS : Mat.WATER : s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) ? Mat.BRICK : Mat.PLANKS; });
    }

    private static void old(ServerLevel l, Atlas a, Isle i) {
        int off = 0, n = 0, r = Math.min(8, (int) (i.radius() / 16) + 1);
        for (int cx = -r; cx <= r; cx++) for (int cz = -r; cz <= r; cz++) { ChunkPos p = new ChunkPos((i.x >> 4) + cx, (i.z >> 4) + cz); ChunkAccess c = l.getChunk(p.x, p.z); n++; for (int q = 0; q < 16; q += 5) for (int w = 0; w < 16; w += 5) if (Math.abs(a.ground(p.getMinBlockX() + q, p.getMinBlockZ() + w) - c.getHeight(Heightmap.Types.OCEAN_FLOOR, q, w) - 1) > 9) off++; }
        check(i + " stands as charted", off < n * 16 * .2, off + " of " + n * 16 + " columns differ by more than 9");
    }
}
