package com.raftime.endlessocean.test;

import com.mojang.datafixers.util.Pair;
import com.raftime.endlessocean.isles.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.io.PrintWriter;
import java.nio.file.*;
import java.util.*;

/**
 * Compares the ocean with an ordinary world of the same modpack: biomes, structures, ores and speed.
 * Run with -Dendlessocean.packreport=true. On a world that is not an ocean it writes the same tables for the plain pack (prefix base).
 */
public final class PackReport {
    private static int checks, failed;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[PACKTEST] " + (ok ? "ok   " : "FAIL ") + n + (d.isEmpty() ? "" : ": " + d)); }
    private static void say(String s) { System.out.println("[PACKREPORT] " + s); }
    private static final Path OUT = Path.of("dump", "packreport");
    private static PrintWriter file(String n) throws Exception { Files.createDirectories(OUT); return new PrintWriter(Files.newBufferedWriter(OUT.resolve(n))); }
    private static String id(Holder<?> h) { return h.unwrapKey().map(k -> k.location().toString()).orElse("?"); }
    private static long now() { return System.nanoTime() / 1000000; }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        MinecraftServer s = e.getServer(); checks = failed = 0;
        try { run(s.overworld()); } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t.toString()); }
        System.out.println("[PACKTEST] DONE " + checks + " checks, " + failed + " failed"); s.halt(false);
    }

    private static void run(ServerLevel l) throws Exception {
        Atlas a = Isles.of(l); boolean chart = Files.exists(l.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("endlessocean_islands.json"));
        String w = a == null ? "base" : "ocean"; ChunkGenerator gen = l.getChunkSource().getGenerator();
        say("world " + w + ", generator " + gen.getClass().getName() + ", biome source " + gen.getBiomeSource().getClass().getName() + ", possible biomes " + gen.getBiomeSource().possibleBiomes().size() + ", structure sets " + l.getChunkSource().getGeneratorState().possibleStructureSets().size());
        check(a == null ? "a world that was there before is left alone" : "a new world becomes an ocean", chart == (a != null), "chart file " + chart);
        if (Boolean.getBoolean("endlessocean.packreport.again")) { check("the ocean is still one after a restart", a != null, ""); if (a != null) shape(l, a, new ChunkPos(a.start().x >> 4, a.start().z >> 4)); return; }
        List<String> parts = List.of(System.getProperty("endlessocean.packreport.parts", "biomes,structures,ores,plants").split(","));
        if (parts.contains("points")) step("climate points", () -> points(gen)); if (parts.contains("biomes")) step("biomes", () -> biomes(l, a, w)); if (parts.contains("structures")) { step("structures", () -> structures(l, a, w)); if (a != null) step("locate", () -> locate(l, a)); }
        if (parts.contains("ores")) step("ores", () -> ores(l, a, w)); if (a != null && parts.contains("plants")) step("plants", () -> plants(l, a));
    }
    private interface Part { void run() throws Exception; }
    private static void step(String n, Part p) { long t = now(); try { p.run(); } catch (Throwable x) { x.printStackTrace(); check(n + " finished", false, x.toString()); } Runtime r = Runtime.getRuntime(); say(n + " took " + (now() - t) + " ms, heap " + (r.totalMemory() - r.freeMemory() >> 20) + " MB"); }

    /** The climate rules of every biome, so that gaps can be explained. Mods wrap the game's biome source, so the tables are looked for inside whatever is there. */
    private static void points(ChunkGenerator gen) throws Exception {
        try (PrintWriter f = file("points.tsv")) { Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>()); int[] n = new int[1]; dig(gen.getBiomeSource(), "source", 0, seen, f, n); say("climate tables found: " + n[0]); }
    }
    private static void dig(Object o, String path, int depth, Set<Object> seen, PrintWriter f, int[] n) {
        if (o == null || depth > 9 || !seen.add(o)) return;
        if (o instanceof Climate.ParameterList<?> pl) {
            n[0]++; for (var p : pl.values()) { Climate.ParameterPoint q = p.getFirst(); StringBuilder b = new StringBuilder(path).append('\t').append(p.getSecond() instanceof Holder<?> h ? id(h) : String.valueOf(p.getSecond())); for (Climate.Parameter c : List.of(q.temperature(), q.humidity(), q.continentalness(), q.erosion(), q.depth(), q.weirdness())) b.append('\t').append(c.min()).append('\t').append(c.max()); f.println(b.append('\t').append(q.offset())); }
            return;
        }
        if (o instanceof Map<?, ?> m) { m.forEach((k, v) -> { dig(k, path + "/key", depth + 1, seen, f, n); dig(v, path + "/" + (k instanceof Holder<?> h ? id(h) : k.toString().length() < 90 ? k : "?"), depth + 1, seen, f, n); }); return; }
        if (o instanceof Iterable<?> i && !(o instanceof Path)) { int k = 0; for (Object v : i) dig(v, path + "[" + k++ + "]", depth + 1, seen, f, n); return; }
        if (o instanceof Holder<?> h) { String k = h.unwrapKey().map(x -> x.toString()).orElse(""); if (!k.contains("worldgen/biome ")) try { dig(h.value(), path + "<" + k + ">", depth + 1, seen, f, n); } catch (Exception x) { } return; }
        if (o instanceof com.mojang.datafixers.util.Either<?, ?> e) { e.ifLeft(v -> dig(v, path, depth + 1, seen, f, n)).ifRight(v -> dig(v, path, depth + 1, seen, f, n)); return; }
        if (o instanceof Optional<?> v) { dig(v.orElse(null), path, depth, seen, f, n); return; }
        if (o instanceof java.util.function.Supplier<?> v && !(o instanceof BiomeSource)) { try { dig(v.get(), path, depth + 1, seen, f, n); } catch (Throwable t) { } return; }
        if (o instanceof Climate.Parameter || o instanceof Number || o instanceof String || o instanceof Enum<?>) { f.println("#\t" + path + "\tvalue\t" + o); return; }
        String c = o.getClass().getName(); if (!(c.contains("lithostitched") || o instanceof BiomeSource || c.contains(".biome."))) return;
        if (depth < 5) f.println("#\t" + path + "\t" + c + "\t" + String.valueOf(o).substring(0, Math.min(2500, String.valueOf(o).length())).replace('\n', ' ').replace('\t', ' '));
        for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass()) for (var d : k.getDeclaredFields()) { if (java.lang.reflect.Modifier.isStatic(d.getModifiers()) || d.getType().isPrimitive()) continue; try { d.setAccessible(true); dig(d.get(o), path + "." + d.getName(), depth + 1, seen, f, n); } catch (Throwable t) { } }
    }

    /** Makes the sea around a place beforehand (-Dendlessocean.pregen=chunks), so that ship tests at five times normal speed measure ships and not how fast the machine makes chunks. */
    static void ready(ServerLevel l, net.minecraft.world.phys.Vec3 at) {
        int r = Integer.getInteger("endlessocean.pregen", 0); if (r <= 0 || at == null) return; long t = now(); int cx = (int) Math.floor(at.x) >> 4, cz = (int) Math.floor(at.z) >> 4;
        for (int x = -r; x <= r; x++) { for (int z = -r; z <= r; z++) l.getChunk(cx + x, cz + z); l.getChunkSource().tick(() -> true, false); } say("sea made ready: " + (2 * r + 1) * (2 * r + 1) + " chunks in " + (now() - t) + " ms");
    }

    // ------------------------------------------------------------ biomes

    private static void biomes(ServerLevel l, Atlas a, String w) throws Exception {
        BiomeSource bs = l.getChunkSource().getGenerator().getBiomeSource(); Climate.Sampler sm = l.getChunkSource().randomState().sampler(); RandomSource r = RandomSource.create(5);
        Map<String, long[]> n = new TreeMap<>(); for (Holder<Biome> b : bs.possibleBiomes()) n.put(id(b), new long[4]); long[] all = new long[4];
        if (a != null) {
            List<Isle> isles = new ArrayList<>(a.near(0, 0, 26000)); isles.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))); long end = now() + 120000; int used = 0;
            for (Isle i : isles) { if (now() > end) break; used++; int spots = i.radius() > 300 ? 40 : 8; for (int k = 0; k < spots; k++) {
                double q = Math.sqrt(r.nextDouble()) * i.radius(), t = r.nextDouble() * 6.283; int x = i.x + (int) (q * Math.cos(t)), z = i.z + (int) (q * Math.sin(t));
                for (int d = 0; d < 4; d++) { int xx = x + d * 7, zz = z + d * 5, g = (int) Math.floor(a.ground(xx, zz)); add(n, all, bs, sm, xx, g, zz, g >= Atlas.SEA - 1 ? 0 : 1); }
                add(n, all, bs, sm, x, -40 + r.nextInt(80), z, 2);
            } }
            say("sampled " + used + " of " + isles.size() + " islands");
            for (int k = 0; k < 12000; k++) { int x = r.nextInt(50000) - 25000, z = r.nextInt(50000) - 25000; if (a.near(x, z, 460).stream().anyMatch(i -> i.drawn() && i.peek() == null)) continue; int g = (int) a.ground(x, z); add(n, all, bs, sm, x, g, z, g >= Atlas.SEA - 1 ? 0 : 1); for (int y : new int[]{20, -10, -45}) if (y < g - 12) add(n, all, bs, sm, x, y, z, y > -30 ? 2 : 3); }
        } else for (int k = 0; k < 60000; k++) { int x = r.nextInt(50000) - 25000, z = r.nextInt(50000) - 25000; add(n, all, bs, sm, x, 80, z, 0); add(n, all, bs, sm, x, r.nextInt(50) - 10, z, 2); add(n, all, bs, sm, x, -45, z, 3); }
        int miss = 0; List<String> gone = new ArrayList<>();
        try (PrintWriter f = file(w + "-biomes.tsv")) { f.println("biome\tland\tseabed\tcaves\tdeep"); for (var e : n.entrySet()) { long[] v = e.getValue(); if (v[0] + v[1] + v[2] + v[3] == 0) { miss++; gone.add(e.getKey()); } f.println(e.getKey() + "\t" + v[0] + "\t" + v[1] + "\t" + v[2] + "\t" + v[3]); } f.println("ALL\t" + all[0] + "\t" + all[1] + "\t" + all[2] + "\t" + all[3]); }
        say(w + " reaches " + (n.size() - miss) + " of " + n.size() + " biomes; never seen " + gone);
        check("deep dark is under the " + w, n.getOrDefault("minecraft:deep_dark", new long[4])[3] > 0, "");
    }
    private static void add(Map<String, long[]> n, long[] all, BiomeSource bs, Climate.Sampler sm, int x, int y, int z, int col) { n.computeIfAbsent(id(bs.getNoiseBiome(x >> 2, y >> 2, z >> 2, sm)), k -> new long[4])[col]++; all[col]++; }

    // ------------------------------------------------------------ structures

    private static final class Row { String set, place; int spacing, biomes, reach, fit, offered, onSite, wild, tries, wide, wildWide, room; boolean land; Structure s; Holder<Structure> h; }

    /** Lays structures out in empty chunks, through the game's own method and so through every mod's changes to it. No terrain is made. */
    private static List<StructureStart> lay(ServerLevel l, ChunkPos p) {
        ServerChunkCache cs = l.getChunkSource(); ProtoChunk c = new ProtoChunk(p, UpgradeData.EMPTY, l, l.registryAccess().registryOrThrow(Registries.BIOME), null);
        cs.getGenerator().createStructures(l.registryAccess(), cs.getGeneratorState(), l.structureManager(), c, l.getServer().getStructureManager());
        return c.getAllStarts().values().stream().filter(StructureStart::isValid).toList();
    }

    private static final Map<Structure, BlockPos> SEEN = new IdentityHashMap<>();

    private static void structures(ServerLevel l, Atlas a, String w) throws Exception {
        ServerChunkCache cs = l.getChunkSource(); BiomeSource bs = cs.getGenerator().getBiomeSource(); Climate.Sampler sm = cs.randomState().sampler(); Registry<Structure> reg = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<Holder<StructureSet>> sets = cs.getGeneratorState().possibleStructureSets(); Map<Structure, Row> rows = new IdentityHashMap<>(); Map<String, Integer> kinds = new TreeMap<>();
        for (Holder<StructureSet> h : sets) { StructurePlacement pl = h.value().placement(); kinds.merge(pl.getClass().getName() + (pl instanceof RandomSpreadStructurePlacement ? " (random spread)" : ""), 1, Integer::sum);
            for (var e : h.value().structures()) rows.computeIfAbsent(e.structure().value(), k -> { Row r = new Row(); r.s = k; r.h = e.structure(); r.set = id(h); r.place = pl.getClass().getSimpleName(); r.spacing = pl instanceof RandomSpreadStructurePlacement q ? q.spacing() : -1; r.biomes = (int) bs.possibleBiomes().stream().filter(k.biomes()::contains).count(); r.land = Isles.land(a, k); return r; }); }
        say("placements " + kinds);
        long end = now() + 420000; int sites = 0, filled = 0, broken = 0; Set<String> roots = new TreeSet<>();
        if (a != null) {
            List<Isle> isles = new ArrayList<>(a.near(0, 0, 22000)); isles.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))); Map<String, int[]> perBiome = new TreeMap<>(); StringBuilder curve = new StringBuilder();
            for (Isle i : isles) { if (now() > end || i == a.start()) { if (i == a.start()) continue; break; }
                for (Isle.Site s : i.sites(a)) {
                    int g = (int) a.ground(s.x(), s.z()); Holder<Biome> b = bs.getNoiseBiome(s.x() >> 2, g >> 2, s.z() >> 2, sm); ChunkPos p = new ChunkPos(s.x() >> 4, s.z() >> 4); if (sites % 50 == 0) curve.append(sites).append(":").append(rows.values().stream().filter(r -> r.onSite > 0).count()).append(" "); sites++;
                    for (Row r : rows.values()) if (Isles.suits(r.h, b)) r.fit++;
                    for (var e : Isles.candidates(a, sets, b, s, RandomSource.create(s.x() * 31L + s.z()))) { Row r = rows.get(e.structure().value()); if (r != null) r.offered++; }
                    boolean any = false; try { for (StructureStart q : lay(l, p)) { Structure t = q.getStructure(); Row r = rows.get(t); if (r != null) { r.onSite++; any |= r.land; r.wide += Math.max(q.getBoundingBox().getXSpan(), q.getBoundingBox().getZSpan()); r.room += s.room(); SEEN.putIfAbsent(t, new BlockPos(s.x(), g, s.z())); } } } catch (Throwable t) { broken++; if (roots.add(t.toString())) t.printStackTrace(); }
                    int[] v = perBiome.computeIfAbsent(id(b), k -> new int[2]); v[0]++; if (any) { v[1]++; filled++; }
                }
            }
            say("laid out " + sites + " island sites, " + filled + " have a building, " + broken + " failed " + roots);
            say("kinds of buildings after so many sites: " + curve + sites + ":" + rows.values().stream().filter(r -> r.onSite > 0).count());
            try (PrintWriter f = file("ocean-sites.tsv")) { f.println("biome\tsites\tbuilt"); perBiome.forEach((k, v) -> f.println(k + "\t" + v[0] + "\t" + v[1])); }
            Isles.REFUSED.entrySet().stream().filter(e -> reg.getKey(e.getKey()).getNamespace().equals("cataclysm") || e.getValue()[2] > 90).sorted(Comparator.comparing(e -> reg.getKey(e.getKey()).toString())).forEach(e -> say("  footprint of " + reg.getKey(e.getKey()) + ": laid " + e.getValue()[0] + " times, driest " + e.getValue()[1] + " of 49, last " + e.getValue()[2] + " wide"));
            check("most island sites carry a building", filled * 10 > sites * 7, filled + " of " + sites); check("no structure fails while it is laid out", broken == 0, roots.toString());
        }
        // elsewhere: every set at the places its own spacing chooses, nearest first, so that rare kinds get a fair number of tries
        long stop = now() + 300000; ChunkGeneratorStructureState st = cs.getGeneratorState(); broken = 0; roots.clear(); int all = 0; Map<Long, List<StructureStart>> laid = new HashMap<>();
        for (Holder<StructureSet> h : sets) {
            if (h.value().structures().stream().noneMatch(e -> rows.get(e.structure().value()).biomes > 0)) continue;
            StructurePlacement pl = h.value().placement(); List<ChunkPos> spots = new ArrayList<>();
            if (pl instanceof RandomSpreadStructurePlacement q) { for (int d = 0; d <= 14; d++) for (int x = -d; x <= d; x++) for (int z = -d; z <= d; z++) if (Math.max(Math.abs(x), Math.abs(z)) == d) { ChunkPos p = q.getPotentialStructureChunk(st.getLevelSeed(), x * q.spacing(), z * q.spacing()); if (pl.isStructureChunk(st, p.x, p.z)) spots.add(p); } }
            else if (pl instanceof ConcentricRingsStructurePlacement q) spots.addAll(st.getRingPositionsFor(q)); else for (int x = -600; x <= 600; x++) for (int z = -600; z <= 600; z++) if (pl.isStructureChunk(st, x, z)) spots.add(new ChunkPos(x, z));
            int tries = 0; for (ChunkPos p : spots) { if (tries >= 60 || now() > stop) break; tries++; all++; List<StructureStart> got = laid.get(p.toLong());
                if (got == null) { try { got = lay(l, p); } catch (Throwable t) { broken++; got = List.of(); if (roots.add(id(h) + " " + t)) t.printStackTrace(); } laid.put(p.toLong(), got); }
                for (StructureStart q : got) for (var e : h.value().structures()) if (e.structure().value() == q.getStructure()) { Row w2 = rows.get(q.getStructure()); w2.wild++; w2.wildWide += Math.max(q.getBoundingBox().getXSpan(), q.getBoundingBox().getZSpan()); } }
            for (var e : h.value().structures()) rows.get(e.structure().value()).tries += tries;
        }
        say("laid out " + all + " places chosen by spacing, " + broken + " failed " + roots);
        int never = 0; List<String> gone = new ArrayList<>();
        try (PrintWriter f = file(w + "-structures.tsv")) { f.println("structure\tset\tplacement\tspacing\tbiomes\tland\tstep\tsitesFit\toffered\tonSites\telsewhere\ttries\twidth\troomUsed");
            for (Row q : rows.values().stream().sorted(Comparator.comparing(x -> id(x.h))).toList()) { if (q.biomes == 0) continue; if (q.onSite + q.wild == 0) { never++; gone.add(id(q.h)); }
                f.println(id(q.h) + "\t" + q.set + "\t" + q.place + "\t" + q.spacing + "\t" + q.biomes + "\t" + q.land + "\t" + q.s.step() + "\t" + q.fit + "\t" + q.offered + "\t" + q.onSite + "\t" + q.wild + "\t" + q.tries + "\t" + (q.wide + q.wildWide) / Math.max(1, q.onSite + q.wild) + "\t" + q.room / Math.max(1, q.onSite)); } }
        long home = rows.values().stream().filter(x -> x.biomes > 0).count(); say(w + ": " + (home - never) + " of " + home + " overworld structures seen; never " + gone);
    }

    // ------------------------------------------------------------ ores and speed

    private static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores"));

    private static void ores(ServerLevel l, Atlas a, String w) throws Exception {
        List<ChunkPos> at = new ArrayList<>(); List<String> name = new ArrayList<>();
        if (a != null) {
            List<Isle> isles = new ArrayList<>(a.near(0, 0, 9000)); isles.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))); int[] want = {2, 2, 1, 2};
            for (Isle i : isles) if (i != a.start() && i.group() < 4 && want[i.group()]-- > 0) { at.add(new ChunkPos(i.x >> 4, i.z >> 4)); name.add("island"); }
            RandomSource r = RandomSource.create(3); while (name.stream().filter("seabed"::equals).count() < 6) { int x = r.nextInt(12000) - 6000, z = r.nextInt(12000) - 6000; if (a.near(x, z, 900).stream().allMatch(i -> Math.hypot(i.x - x, i.z - z) > i.radius() * 1.4 + 90)) { at.add(new ChunkPos(x >> 4, z >> 4)); name.add("seabed"); } }
        } else { RandomSource r = RandomSource.create(3); for (int i = 0; i < 12; i++) { at.add(new ChunkPos(r.nextInt(750) - 375, r.nextInt(750) - 375)); name.add("plain"); } }
        Map<String, Map<String, long[]>> census = new TreeMap<>(); Registry<Block> reg = l.registryAccess().registryOrThrow(Registries.BLOCK); Map<String, long[]> time = new TreeMap<>(), stone = new TreeMap<>(), ore = new TreeMap<>();
        for (int k = 0; k < at.size(); k++) {
            ChunkPos m = at.get(k); String kind = name.get(k); long t = now();
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) l.getChunk(m.x + x, m.z + z);
            t = now() - t; if (k > 0) { long[] v = time.computeIfAbsent(kind, q -> new long[2]); v[0] += t; v[1] += 49; } say("patch " + k + " " + kind + " at " + m.getMinBlockX() + " " + m.getMinBlockZ() + ": 49 chunks in " + t + " ms" + (k == 0 ? " (warm up, not counted)" : ""));
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) { LevelChunk c = l.getChunk(m.x + x, m.z + z); LevelChunkSection[] ss = c.getSections();
                for (int i = 0; i < ss.length; i++) { if (ss[i].hasOnlyAir()) continue; int band = c.getSectionYFromSectionIndex(i) < 0 ? 0 : 1; ss[i].getStates().count((st, n) -> { census.computeIfAbsent(kind, q -> new TreeMap<>()).computeIfAbsent(String.valueOf(reg.getKey(st.getBlock())), q -> new long[2])[band] += n; if (st.is(BlockTags.BASE_STONE_OVERWORLD)) stone.computeIfAbsent(kind, q -> new long[2])[band] += n; if (st.is(ORES)) ore.computeIfAbsent(kind, q -> new long[2])[band] += n; }); } }
            if (a != null && k < 9 && (a.isle(m.getMiddleBlockX(), m.getMiddleBlockZ()) == null || !a.isle(m.getMiddleBlockX(), m.getMiddleBlockZ()).drawn())) shape(l, a, m); // drawn islands are compared block by block in the island test
            l.getChunkSource().tick(() -> true, false);
        }
        for (String kind : census.keySet()) { long[] s = stone.get(kind), o = ore.getOrDefault(kind, new long[2]), t = time.getOrDefault(kind, new long[]{0, 1}); say(String.format(Locale.ROOT, "%s: %.2f ores per 1000 stone below zero, %.2f above, %d ms per chunk, stone %d", kind, 1000.0 * o[0] / (s[0] + o[0]), 1000.0 * o[1] / Math.max(1, s[1] + o[1]), t[0] / t[1], s[0] + s[1])); }
        try (PrintWriter f = file(w + "-blocks.tsv")) { f.println("kind\tblock\tore\tbelow0\tabove0\tstoneBelow0\tstoneAbove0"); census.forEach((kind, m) -> m.forEach((b, v) -> f.println(kind + "\t" + b + "\t" + reg.get(ResourceLocation.parse(b)).defaultBlockState().is(ORES) + "\t" + v[0] + "\t" + v[1] + "\t" + stone.get(kind)[0] + "\t" + stone.get(kind)[1]))); }
    }

    /** The real ground must follow the chart. */
    private static void shape(ServerLevel l, Atlas a, ChunkPos m) {
        int off = 0, n = 0; for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) { ChunkAccess c = l.getChunk(m.x + x, m.z + z); for (int q = 0; q < 16; q += 5) for (int v = 0; v < 16; v += 5) { n++; if (Math.abs(a.ground(c.getPos().getMinBlockX() + q, c.getPos().getMinBlockZ() + v) - c.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, q, v) - 1) > 9) off++; } }
        check("ground at " + m + " follows the chart", off < n * .25, off + " of " + n + " columns differ");
    }

    // ------------------------------------------------------------ locate

    private static void locate(ServerLevel l, Atlas a) {
        int tried = 0, right = 0; long worst = 0; StringBuilder wrong = new StringBuilder(); Registry<Structure> reg = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var e : SEEN.entrySet()) { if (tried >= 12) break; if (!Isles.land(a, e.getKey())) continue; BlockPos at = e.getValue(); if (Math.hypot(at.getX(), at.getZ()) > 9000) continue; tried++; for (Isle i : a.near(at.getX(), at.getZ(), 900)) i.baked(); /* the search only knows islands that are at hand */ long t = now();
            Pair<BlockPos, Holder<Structure>> got = l.getChunkSource().getGenerator().findNearestMapStructure(l, HolderSet.direct(reg.wrapAsHolder(e.getKey())), at.offset(300, 0, 200), 100, false); t = now() - t; worst = Math.max(worst, t);
            if (got != null && Math.hypot(got.getFirst().getX() - at.getX(), got.getFirst().getZ() - at.getZ()) < 800) right++; else wrong.append(' ').append(reg.getKey(e.getKey())).append(" at ").append(at.toShortString()).append(" got ").append(got == null ? "nothing" : got.getFirst().toShortString()).append(" in ").append(t).append(" ms; laid out again ").append(lay(l, new ChunkPos(at)).stream().map(q -> String.valueOf(reg.getKey(q.getStructure()))).toList()).append(", in the world ").append(l.getChunk(at.getX() >> 4, at.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getAllStarts().values().stream().filter(StructureStart::isValid).map(q -> String.valueOf(reg.getKey(q.getStructure()))).toList()); }
        long t0 = now(); var none = l.getChunkSource().getGenerator().findNearestMapStructure(l, HolderSet.direct(reg.wrapAsHolder(reg.get(ResourceLocation.withDefaultNamespace("ancient_city")))), BlockPos.ZERO, 100, false); say("/locate ancient_city: " + (none == null ? "nothing" : none.getFirst().toShortString()) + " in " + (now() - t0) + " ms");
        check("/locate finds buildings on islands", tried > 0 && right == tried, right + " of " + tried + ", slowest " + worst + " ms" + wrong);
    }

    // ------------------------------------------------------------ plants

    /** What grows on drawn islands and round them once the pack has decorated them, counted and drawn from above (one picture a type). */
    private static void plants(ServerLevel l, Atlas a) throws Exception {
        for (String n : System.getProperty("endlessocean.packreport.plants", "CORAL_ATOLL,CRESCENT_BAY,SHATTERED_CROWN").split(",")) {
            Isle i = a.near(0, 0, 12000).stream().filter(q -> q.drawn() && q.type().name().equals(n)).min(Comparator.comparingDouble(q -> Math.hypot(q.x, q.z))).orElse(null); if (i == null) { say("no " + n); continue; }
            int half = Math.min(208, (int) (i.radius() * 1.4) + 8), size = half * 2; long t = now(); Map<String, int[]> wet = new TreeMap<>(), dry = new TreeMap<>(); Map<String, Integer> biomes = new TreeMap<>(); int sea = 0, land = 0;
            var img = new java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_RGB); BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int x = 0; x < size; x++) { int up = 0; for (int z = 0; z < size; z++) {
                int bx = i.x - half + x, bz = i.z - half + z; LevelChunk c = l.getChunk(bx >> 4, bz >> 4); int top = c.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, bx & 15, bz & 15), y = top, deep = 0, rgb = 0; boolean seen = false; Set<String> here = new HashSet<>();
                for (; y > top - 70 && y > l.getMinBuildHeight(); y--) {
                    p.set(bx, y, bz); var st = c.getBlockState(p); if (st.isAir()) continue; boolean water = st.getFluidState().is(FluidTags.WATER), plant = st.getCollisionShape(l, p).isEmpty() || st.is(BlockTags.LEAVES), plain = st.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock; String id = BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();
                    if (!plain && plant && here.add(id)) (water ? wet : dry).computeIfAbsent(id, k -> new int[1])[0]++;
                    if (!seen && !plain) { int col = id.contains("seagrass") ? 0x3FBF4F : id.contains("kelp") ? 0x1E6B2C : st.getMapColor(l, p).col; if (col != 0) { rgb = col; seen = true; } }
                    if (water && !seen) deep++; if (!plant && !plain) break;
                }
                if (y >= Atlas.SEA - 1) land++; else sea++; if ((x & 7) == 0 && (z & 7) == 0) biomes.merge(id(l.getBiome(p.set(bx, Math.max(y, Atlas.SEA), bz))), 1, Integer::sum);
                double k = 1 + Math.max(-.25, Math.min(.25, (y - up) * .07)), w = deep > 0 ? Math.min(.8, .12 + deep * .045) : 0; up = y; int[] blue = {30, 90, 170}; int out = 0; for (int q = 0; q < 3; q++) out = out << 8 | (int) Math.max(0, Math.min(255, ((rgb >> 16 - 8 * q & 255) * (1 - w) + blue[q] * w) * k)); img.setRGB(x, z, out);
            } }
            Files.createDirectories(OUT); javax.imageio.ImageIO.write(img, "png", OUT.resolve("plants-" + n + ".png").toFile());
            say("plants of " + i + " (" + (now() - t) + " ms), share of columns in percent, biomes " + biomes); say("  " + n + " in the water: " + share(wet, sea)); say("  " + n + " on land: " + share(dry, land)); l.getChunkSource().tick(() -> true, false);
        }
    }
    private static String share(Map<String, int[]> m, int of) { return String.join(", ", m.entrySet().stream().sorted((x, y) -> y.getValue()[0] - x.getValue()[0]).limit(26).map(q -> q.getKey().replace("minecraft:", "") + " " + String.format(Locale.ROOT, "%.1f", 100.0 * q.getValue()[0] / Math.max(1, of))).toList()); }
}
