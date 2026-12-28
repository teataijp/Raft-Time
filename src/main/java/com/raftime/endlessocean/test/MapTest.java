package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.io.PrintWriter;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Follows treasure maps and explorer maps to where they lead and looks what is there. -Dendlessocean.maptest=true. Uses nothing of the test switches of other tests, so that it can be laid over older versions. */
public final class MapTest {
    private MapTest() {}
    private static long now() { return System.currentTimeMillis(); }
    private static void say(String s) { System.out.println("[MAPTEST] " + s); }
    private static String id(ServerLevel l, Structure s) { return String.valueOf(l.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(s)); }

    private static boolean make(ServerLevel l, Collection<ChunkPos> ps, ChunkStatus to, long secs) {
        long until = now() + secs * 1000; List<CompletableFuture<?>> fs = new CopyOnWriteArrayList<>(); AtomicBoolean asked = new AtomicBoolean(); Thread t = new Thread(() -> { for (ChunkPos p : ps) fs.add(l.getChunkSource().getChunkFuture(p.x, p.z, to, true)); asked.set(true); }, "Map test asks"); t.setDaemon(true); t.start();
        while ((!asked.get() || fs.stream().anyMatch(f -> !f.isDone())) && now() < until) if (!l.getChunkSource().pollTask()) try { Thread.sleep(1); } catch (InterruptedException e) { return false; } return now() < until;
    }
    private static List<ChunkPos> around(ChunkPos c, int r) { List<ChunkPos> l = new ArrayList<>(); for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) l.add(new ChunkPos(c.x + x, c.z + z)); return l; }

    private record Kind(String name, TagKey<Structure> tag, int radius, int maps, List<String> blocks, int need) {}

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        ServerLevel l = e.getServer().overworld(); long end = now() + Integer.getInteger("endlessocean.maptest.seconds", 1000) * 1000L; int n = Integer.getInteger("endlessocean.maptest.maps", 14);
        try (PrintWriter f = new PrintWriter(Files.newBufferedWriter(Files.createDirectories(Path.of("dump/packreport")).resolve("maps.tsv")))) {
            f.println("kind\tsource\tfromX\tfromZ\tmapX\tmapZ\tblocksAway\tms\tresult\twhat");
            List<Kind> kinds = List.of(new Kind("treasure", StructureTags.ON_TREASURE_MAPS, 50, n, List.of("chest"), 1), new Kind("monument", StructureTags.ON_OCEAN_EXPLORER_MAPS, 100, 7, List.of("prismarine"), 200), new Kind("trial chamber", StructureTags.ON_TRIAL_CHAMBERS_MAPS, 100, 7, List.of("tuff_brick", "copper", "trial_spawner"), 60), new Kind("mansion", StructureTags.ON_WOODLAND_EXPLORER_MAPS, 100, 6, List.of("dark_oak_planks", "birch_planks", "cobblestone"), 100));
            if (Boolean.getBoolean("endlessocean.maptest.make")) { oldChunks(l); say("DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false); return; }
            if (Boolean.getBoolean("endlessocean.maptest.shells")) { if (Boolean.getBoolean("endlessocean.maptest.again")) again(l); else shells(l); nap(3000); say("DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false); return; }
            wrecks(l, kinds.get(0), n, end, f); if (Isles.of(l) != null) burst(l, n); for (Kind k : kinds) { Random r = new Random(l.getSeed() ^ k.name.hashCode()); Map<String, Integer> sum = new TreeMap<>(); for (int i = 0; i < k.maps; i++) { if (now() > end) { sum.merge("no time left", 1, Integer::sum); continue; } BlockPos from = i == 0 ? new BlockPos(0, 63, 0) : new BlockPos(r.nextInt(12000) - 6000, 63, r.nextInt(12000) - 6000); if (k.name.equals("mansion")) ordered(l, from); rest(l); long t = System.nanoTime(); BlockPos p = l.findNearestMapStructure(k.tag, from, k.radius, true); SLOW = Math.max(SLOW, (System.nanoTime() - t) / 1000000); sum.merge(follow(l, k, "search", from, p, (System.nanoTime() - t) / 1000000, f), 1, Integer::sum); }
                say(k.name + " maps by the search: " + sum); ALL.put(k.name, sum); }
        } catch (Throwable x) { x.printStackTrace(); say("FAIL finished: " + x); }
        if (Isles.of(l) != null) {
            Map<String, Integer> w = ALL.getOrDefault("treasure from wrecks", Map.of()), s = ALL.getOrDefault("treasure", Map.of()); int all = w.values().stream().mapToInt(x -> x).sum();
            check("map chests of shipwrecks lead to a chest", all > 0 && w.getOrDefault("chest", 0) * 28 >= all * 24, w); check("no empty map lies in a wreck", w.getOrDefault("no map", 0) == 0, w); check("the search names chests", s.getOrDefault("chest", 0) * 28 >= n * 24, s);
            check("no map leads to nothing", ALL.values().stream().flatMap(x -> x.keySet().stream()).noneMatch(x -> x.contains("nothing") || x.contains("not standing") || x.contains("elsewhere") || x.contains("deep")), ALL); check("mansions are found", ALL.getOrDefault("mansion", Map.of()).getOrDefault("stands", 0) >= 5, ALL.get("mansion")); check("no search holds the server up", SLOW < 1500, SLOW + " ms at worst");
        }
        say("DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false);
    }

    private static final Map<String, Map<String, Integer>> ALL = new LinkedHashMap<>(); private static long SLOW; private static int checks, failed;
    private static void check(String n, boolean ok, Object why) { checks++; if (!ok) failed++; say((ok ? "ok   " : "FAIL ") + n + ": " + why); }
    /** What the game does in the background around a player: orders a mansion and surveys the island, until one is written down. */
    private static void ordered(ServerLevel l, BlockPos from) {
        Atlas a = Isles.of(l); if (a == null) return; long t = now(); int isles = 0; Isle i; while ((i = a.book.orderMaps(l, from)) != null && now() - t < 150000) { isles++; Future<?> f = a.book.survey(l, i); while (!f.isDone()) if (!l.getChunkSource().pollTask()) try { Thread.sleep(1); } catch (InterruptedException e) { return; } if (!a.book.surveyed(i)) try { Thread.sleep(50); } catch (InterruptedException e) { return; } } say("a mansion around " + from.toShortString() + " was ordered on " + isles + " islands, " + (now() - t) / 1000 + " s" + (i == null ? "" : ", none yet"));
    }

    /** Maps out of the map chests of real shipwrecks. */
    private static void wrecks(ServerLevel l, Kind k, int n, long end, PrintWriter f) {
        Random r = new Random(l.getSeed() ^ 99); Map<String, Integer> sum = new TreeMap<>(); int got = 0, wrecks = 0; long stop = Math.min(end, now() + 420000);
        for (int i = 0; got < n && i < 60 && now() < stop; i++) {
            BlockPos w = l.findNearestMapStructure(StructureTags.SHIPWRECK, new BlockPos(r.nextInt(12000) - 6000, 63, r.nextInt(12000) - 6000), 50, false); if (w == null) continue; wrecks++; List<ChunkPos> ps = around(new ChunkPos(w), 1); make(l, ps, ChunkStatus.FULL, 90); boolean any = false;
            for (ChunkPos c : ps) for (BlockPos b : List.copyOf(l.getChunk(c.x, c.z).getBlockEntitiesPos())) { BlockEntity be = l.getChunk(c.x, c.z).getBlockEntity(b); ResourceKey<LootTable> t = table(be, l); if (t == null || !t.location().getPath().contains("shipwreck_map") || any) continue; any = true; rest(l); long t0 = System.nanoTime();
                LootParams p = new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(b)).create(LootContextParamSets.CHEST); BlockPos to = null; boolean empty = false; for (var s : l.getServer().reloadableRegistries().getLootTable(t).getRandomItems(p, r.nextLong())) { var d = s.get(DataComponents.MAP_DECORATIONS); if (d != null) for (var q : d.decorations().values()) to = BlockPos.containing(q.x(), 0, q.z()); if (BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().equals("map")) empty = true; } if (to == null && !empty) { got++; sum.merge("another find", 1, Integer::sum); f.println("treasure\tshipwreck\t" + b.getX() + "\t" + b.getZ() + "\t\t\t\t\tanother find\t"); continue; }
                got++; sum.merge(follow(l, k, "shipwreck", b, to, (System.nanoTime() - t0) / 1000000, f), 1, Integer::sum); }
            l.getChunkSource().tick(() -> true, false);
        }
        say("treasure maps out of " + got + " map chests in " + wrecks + " shipwrecks: " + sum + ""); ALL.put("treasure from wrecks", sum);
    }
    /** How often a player who opens one chest at a time gets no map: at many places, late in one area, and where an older version made the chunks. */
    private static void shells(ServerLevel l) {
        Random r = new Random(l.getSeed() ^ 4711); List<BlockPos> at = new ArrayList<>(); for (int i = 0; i < 200; i++) at.add(new BlockPos(r.nextInt(24000) - 12000, 63, r.nextInt(24000) - 12000)); ask(l, "200 places", at);
        Atlas a = Isles.of(l); BlockPos late = new BlockPos(14000, 63, 14000); int drew = draw(l, late, 1500); ask(l, "late, 1500 blocks around drawn (" + drew + " islands), the first 30 maps", Collections.nCopies(30, late)); ask(l, "late, the next 60 maps from the same spot", Collections.nCopies(60, late));
        if (Boolean.getBoolean("endlessocean.maptest.old")) { BlockPos old = old(a); int had = 0; for (ChunkPos c : around(new ChunkPos(old), 8)) if (l.getChunkSource().chunkMap.read(c).join().isPresent()) had++; check("the old chunks are there", had == 289, had + " of 289"); drew = draw(l, old, 700);
            List<BlockPos> to = ask(l, "old world, 90 maps from the middle of the old chunks (" + drew + " islands)", Collections.nCopies(90, old)); Map<String, Integer> sum = new TreeMap<>(); long t = now(); Kind k = new Kind("treasure", StructureTags.ON_TREASURE_MAPS, 50, 0, List.of("chest"), 1);
            try (PrintWriter f = new PrintWriter(Files.newBufferedWriter(Path.of("dump/packreport/oldmaps.tsv")))) { for (BlockPos b : to) if (now() - t < 120000) sum.merge(follow(l, k, "old world", old, b, 0, f), 1, Integer::sum); } catch (java.io.IOException x) { throw new java.io.UncheckedIOException(x); }
            check("maps in an old world lead to a chest", !sum.isEmpty() && sum.keySet().equals(Set.of("chest")), sum); }
    }
    /** Where the test for old worlds makes its chunks: around the island nearest to a far corner, alike in every version. */
    private static BlockPos old(Atlas a) { return a.near(-14000, 14000, 3000).stream().filter(Isle::drawn).min(Comparator.comparingDouble(i -> Math.hypot(i.x + 14000, i.z - 14000))).map(i -> new BlockPos(i.x, 63, i.z)).orElseThrow(); }
    /** For an older version of the mod: makes finished chunks around that island, ring by ring, and leaves them for a newer one. */
    private static void oldChunks(ServerLevel l) {
        BlockPos at = old(Isles.of(l)); ChunkPos c = new ChunkPos(at); long until = now() + Integer.getInteger("endlessocean.maptest.seconds", 300) * 1000L; int r = 0, n = 0, most = Integer.getInteger("endlessocean.maptest.rings", 24);
        for (; r <= most && now() < until; r++) { int q = r; List<ChunkPos> ps = around(c, r).stream().filter(p -> Math.max(Math.abs(p.x - c.x), Math.abs(p.z - c.z)) == q).toList(); if (!make(l, ps, ChunkStatus.FULL, 120)) break; n += ps.size(); }
        say("OLD " + n + " chunks finished around " + at.toShortString() + ", " + r + " rings"); check("old chunks are made", n > 300, n);
    }
    /** After a save and a restart: the two worn spots once more. Nothing is drawn beforehand. */
    private static void again(ServerLevel l) {
        BlockPos old = old(Isles.of(l)); ask(l, "after a restart, the very first search", List.of(old)); ask(l, "after a restart, 30 more from the middle of the old chunks", Collections.nCopies(30, old));
        BlockPos late = new BlockPos(14000, 63, 14000); ask(l, "after a restart, 30 more from the late spot", Collections.nCopies(30, late)); Random r = new Random(l.getSeed() ^ 815); List<BlockPos> at = new ArrayList<>(); for (int i = 0; i < 50; i++) at.add(new BlockPos(r.nextInt(24000) - 12000, 63, r.nextInt(24000) - 12000)); ask(l, "after a restart, 50 places", at);
    }
    private static int draw(ServerLevel l, BlockPos p, int far) { List<Isle> is = Isles.of(l).near(p.getX(), p.getZ(), far).stream().filter(Isle::drawn).toList(); for (Isle i : is) i.baked(); return is.size(); }
    private static List<BlockPos> ask(ServerLevel l, String name, List<BlockPos> at) {
        Atlas a = Isles.of(l); Map<String, Integer> none = new TreeMap<>(); List<Long> ms = new ArrayList<>(); List<BlockPos> to = new ArrayList<>(); int most = 0, judged = 0; double far = 0;
        for (BlockPos p : at) { rest(l); long t = System.nanoTime(); BlockPos b = l.findNearestMapStructure(StructureTags.ON_TREASURE_MAPS, p, 50, true); ms.add((System.nanoTime() - t) / 1000000); if (b == null || ms.get(ms.size() - 1) > 200) say("  at " + p.toShortString() + ": " + (b == null ? "no map, " + a.book.why : "a map") + " after " + a.book.tries + " places (" + a.book.judged + " judged), search " + ms.size() + ", " + ms.get(ms.size() - 1) + " ms"); most = Math.max(most, a.book.tries); judged += a.book.judged; if (b == null) none.merge(a.book.why, 1, Integer::sum); else { to.add(b); far = Math.max(far, d(p, b)); } }
        Collections.sort(ms); int gone = at.size() - to.size(); say("SHELLS " + name + ": " + to.size() + " maps of " + at.size() + ", without " + none + "; most places asked " + most + ", places judged in all " + judged + "; farthest " + (int) far + " blocks; ms median " + ms.get(ms.size() / 2) + ", 95% " + ms.get(ms.size() * 95 / 100) + ", most " + ms.get(ms.size() - 1));
        check("a single chest has its map: " + name, gone == 0, none); return to;
    }

    /** Opens treasure map chests one right after the other, as within one tick, then with a tick's pause between them. */
    private static void burst(ServerLevel l, int n) {
        nap(3000); Atlas a = Isles.of(l); BlockPos at = new BlockPos(3000, 63, -3000); Set<String> before = begun(a, at); ResourceKey<LootTable> t = ResourceKey.create(Registries.LOOT_TABLE, net.minecraft.resources.ResourceLocation.parse("minecraft:chests/shipwreck_map"));
        for (int way = 0; way < 3; way++) { long worst = 0, all = 0; int maps = 0, none = 0, other = 0; rest(l); Random r = new Random(5 + way);
            for (int i = 0; i < n; i++) { if (way > 0) rest(l); long t0 = System.nanoTime(); boolean map = false, empty = false;
                if (way < 2) map = l.findNearestMapStructure(StructureTags.ON_TREASURE_MAPS, at, 50, true) != null;
                else for (var s : l.getServer().reloadableRegistries().getLootTable(t).getRandomItems(new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(at)).create(LootContextParamSets.CHEST), r.nextLong())) { if (s.get(DataComponents.MAP_DECORATIONS) != null) map = true; if (BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().equals("map")) empty = true; }
                long ms = (System.nanoTime() - t0) / 1000000; worst = Math.max(worst, ms); all += ms; if (map) maps++; else if (empty) none++; else other++; }
            say((way == 0 ? "searches in one tick" : way == 1 ? "searches a tick apart" : "whole map chests a tick apart, drawn maps and all") + ": " + n + " took " + all + " ms, the longest " + worst + " ms; " + maps + " maps, " + none + " empty maps, " + other + " without");
            if (way == 0) check("searches of one tick share one budget", all < 500, all + " ms"); if (way == 1) check("a tick apart most still find a chest", maps * 28 >= n * 24, maps + " of " + n); if (way == 2) check("no empty map among them", none == 0, none); }
        Set<String> now = begun(a, at); now.removeAll(before); check("no search draws an island", now.isEmpty(), before.size() + " drawn before, new: " + now);
    }
    private static Set<String> begun(Atlas a, BlockPos p) { Set<String> s = new TreeSet<>(); for (Isle i : a.near(p.getX(), p.getZ(), 9000)) if (i.drawn() && i.begun()) s.add(i.id()); return s; }
    private static void rest(ServerLevel l) { Atlas a = Isles.of(l); if (a != null) a.book.rested(); }
    private static void nap(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    /** The loot table a chest still holds; chests changed by other mods are asked for it by name. */
    @SuppressWarnings("unchecked") private static ResourceKey<LootTable> table(BlockEntity b, ServerLevel l) {
        if (b instanceof RandomizableContainerBlockEntity c && c.getLootTable() != null) return c.getLootTable(); if (b == null) return null; String s = b.saveWithoutMetadata(l.registryAccess()).toString(); int i = s.indexOf("chests/shipwreck_map"); return i < 0 ? null : BuiltInLootTables.SHIPWRECK_MAP;
    }

    private static String follow(ServerLevel l, Kind k, String how, BlockPos from, BlockPos p, long ms, PrintWriter f) {
        String result, what = ""; if (p == null) result = "no map"; else {
            ChunkPos c0 = new ChunkPos(p); Atlas a = Isles.of(l); Isle on = a == null ? null : a.isle(p.getX(), p.getZ()); what = "island " + (on == null ? "none" : on.layout() + (on.peek() != null ? " drawn" : " not drawn yet")) + "; "; boolean there = l.hasChunk(c0.x, c0.z);
            make(l, around(c0, k.name.equals("treasure") ? 1 : 0), ChunkStatus.FULL, 120); StructureStart s = null; ChunkPos at = null; HolderSet<Structure> want = l.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrCreateTag(k.tag);
            for (var x : l.getChunk(c0.x, c0.z).getAllStarts().entrySet()) if (x.getValue().isValid() && want.contains(l.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(x.getKey()))) { s = x.getValue(); at = c0; }
            int floor = l.getHeight(Heightmap.Types.OCEAN_FLOOR, p.getX(), p.getZ()); what += "floor " + floor + ", biome " + l.getBiome(new BlockPos(p.getX(), Math.min(floor, 62), p.getZ())).unwrapKey().map(q -> q.location().toString()).orElse("?") + (there ? ", chunk was there before" : "") + "; ";
            if (k.name.equals("treasure")) {
                BlockPos chest = null; for (ChunkPos c : around(c0, 1)) for (BlockPos b : l.getChunk(c.x, c.z).getBlockEntitiesPos()) if (name(l, b).contains("chest") && holds(l, b, "buried_treasure") && (chest == null || d(b, p) < d(chest, p))) chest = b;
                if (chest != null && d(chest, p) <= 8 && deep(l, chest) <= 12) result = "chest"; else if (chest != null) result = d(chest, p) > 8 ? "chest elsewhere" : "chest too deep"; else result = s != null ? "nothing, though the game laid it out" : "nothing, not laid out"; if (chest != null) what += "chest " + chest.toShortString() + ", " + deep(l, chest) + " deep; ";
                if (s != null && chest == null) { StringBuilder col = new StringBuilder(); for (int y = floor; y > floor - 24; y--) { String b = name(l, new BlockPos(p.getX(), y, p.getZ())); if (col.indexOf(b) < 0) col.append(b).append(' '); } what += "ground of " + col; }
            } else if (s == null) { result = "nothing, not laid out"; if (a != null) what += elsewhere(l, a, want, p); } else {
                BoundingBox b = s.getBoundingBox(); int r = 0; List<ChunkPos> ps = new ArrayList<>(); ChunkPos mid = new ChunkPos(new BlockPos((b.minX() + b.maxX()) / 2, 0, (b.minZ() + b.maxZ()) / 2)); for (ChunkPos c : around(mid, 2)) if (c.getMaxBlockX() >= b.minX() && c.getMinBlockX() <= b.maxX() && c.getMaxBlockZ() >= b.minZ() && c.getMinBlockZ() <= b.maxZ()) ps.add(c); make(l, ps, ChunkStatus.FULL, 150);
                int n = 0; for (ChunkPos c : ps) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = Math.max(b.minY(), l.getMinBuildHeight()); y <= b.maxY(); y++) { BlockPos q = new BlockPos(c.getMinBlockX() + x, y, c.getMinBlockZ() + z); if (!b.isInside(q)) continue; String m = name(l, q); for (String w : k.blocks) if (m.contains(w)) { n++; break; } }
                int off = (int) Math.hypot(Math.max(0, Math.max(b.minX() - p.getX(), p.getX() - b.maxX())), Math.max(0, Math.max(b.minZ() - p.getZ(), p.getZ() - b.maxZ()))); what += "mark " + off + " blocks beside it; "; result = n >= k.need && off <= 40 ? "stands" : "laid out, but not standing"; what += id(l, s.getStructure()) + ", " + n + " blocks of it in " + ps.size() + " chunks, heights " + b.minY() + " to " + b.maxY() + "; ";
            }
            if (s == null && !result.startsWith("chest")) what += why(l, a, want, c0);
        }
        f.println(k.name + "\t" + how + "\t" + from.getX() + "\t" + from.getZ() + "\t" + (p == null ? "\t" : p.getX() + "\t" + p.getZ()) + "\t" + (p == null ? "" : (int) d(from, p)) + "\t" + ms + "\t" + result + "\t" + what); f.flush(); l.getChunkSource().tick(() -> true, false); return result;
    }
    /** Whether the building stands on another place of the island the map names. */
    private static String elsewhere(ServerLevel l, Atlas a, HolderSet<Structure> want, BlockPos p) {
        Isle i = a.near(p.getX(), p.getZ(), 600).stream().min(Comparator.comparingDouble(q -> Math.hypot(q.x - p.getX(), q.z - p.getZ()))).orElse(null); if (i == null) return "no island near; "; List<Isle.Site> sites = new CopyOnWriteArrayList<>(); Thread t = new Thread(() -> sites.addAll(i.sites(a)), "Map test draws"); t.setDaemon(true); t.start(); while (t.isAlive()) if (!l.getChunkSource().pollTask()) try { Thread.sleep(1); } catch (InterruptedException e) { return ""; }
        List<ChunkPos> ps = sites.stream().map(q -> new ChunkPos(q.x() >> 4, q.z() >> 4)).toList(); make(l, ps, ChunkStatus.STRUCTURE_STARTS, 120); for (ChunkPos c : ps) for (var x : l.getChunk(c.x, c.z, ChunkStatus.STRUCTURE_STARTS).getAllStarts().entrySet()) if (x.getValue().isValid() && want.contains(l.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(x.getKey()))) return "it is ELSEWHERE on this island, " + (int) Math.hypot(c.getMiddleBlockX() - p.getX(), c.getMiddleBlockZ() - p.getZ()) + " blocks from the mark; "; return "on none of the " + ps.size() + " places of this island; ";
    }
    /** Lays the building out once more by its own rules, now that the ground is made, and asks our filter about it. */
    private static String why(ServerLevel l, Atlas a, HolderSet<Structure> want, ChunkPos c) {
        ChunkGenerator gen = l.getChunkSource().getGenerator(); StringBuilder s = new StringBuilder(); for (Holder<Structure> h : want) { Structure q = h.value(); boolean set = false, due = false; for (var x : l.getChunkSource().getGeneratorState().possibleStructureSets()) if (x.value().structures().stream().anyMatch(v -> v.structure().value() == q)) { set = true; due |= x.value().placement().isStructureChunk(l.getChunkSource().getGeneratorState(), c.x, c.z); }
            StructureStart own = q.generate(l.registryAccess(), gen, gen.getBiomeSource(), l.getChunkSource().randomState(), l.getStructureManager(), l.getSeed(), c, 0, l, q.biomes()::contains), any = own.isValid() ? own : q.generate(l.registryAccess(), gen, gen.getBiomeSource(), l.getChunkSource().randomState(), l.getStructureManager(), l.getSeed(), c, 0, l, b -> true);
            s.append(id(l, q)).append(!set ? ": in no set here" : !due ? ": its grid does not name this chunk" : own.isValid() ? a != null && !Isles.stands(a, q, own) ? ": the game would build it, OUR FILTER refuses" : ": the game would build it and our filter agrees" : any.isValid() ? ": wrong biome now that the ground is made" : ": refuses by its own rules").append("; "); }
        return s.toString();
    }
    /** Blocks to dig through from the open above down to a chest; trees do not count. */
    private static int deep(ServerLevel l, BlockPos b) { int n = 1; for (int y = b.getY() + 1; y < b.getY() + 60; y++) { BlockPos q = new BlockPos(b.getX(), y, b.getZ()); String m = name(l, q); if (l.getBlockState(q).getCollisionShape(l, q).isEmpty() || m.contains("leaves") || m.contains("_log") || m.contains("_wood")) break; n++; } return n; }
    private static boolean holds(ServerLevel l, BlockPos b, String table) { BlockEntity e = l.getChunk(b.getX() >> 4, b.getZ() >> 4).getBlockEntity(b); return e != null && e.saveWithoutMetadata(l.registryAccess()).toString().contains(table); }
    private static String name(ServerLevel l, BlockPos b) { return BuiltInRegistries.BLOCK.getKey(l.getChunk(b.getX() >> 4, b.getZ() >> 4).getBlockState(b).getBlock()).getPath(); }
    private static double d(BlockPos a, BlockPos b) { return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ()); }
}
