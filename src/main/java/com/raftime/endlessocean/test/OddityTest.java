package com.raftime.endlessocean.test;

import com.mojang.serialization.JsonOps;
import com.raftime.endlessocean.isles.*;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.io.PrintWriter;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;

/**
 * Which of the structures and oddities the pack means to have really come up in the world. Run with -Dendlessocean.oddities=true; writes dump/packreport/odd-*.tsv.
 * .parts: list (what the registries promise), survey (lays structures out over a wide area, no terrain), truth (makes the ground round found ones and looks at them), sample (fresh chunks, counts features).
 * .dims: dimensions; .seconds: time for survey, truth and sample each; .shard=i/n: which part of the structures truth takes.
 */
public final class OddityTest {
    private static int checks, failed;
    private static void check(String n, boolean ok, Object d) { checks++; if (!ok) failed++; System.out.println("[ODDTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void say(String s) { System.out.println("[ODDTEST] " + s); }
    private static String prop(String n, String or) { return System.getProperty("endlessocean.oddities." + n, or); }
    private static final Path OUT = Path.of("dump", "packreport");
    private static PrintWriter file(String n) throws Exception { Files.createDirectories(OUT); return new PrintWriter(Files.newBufferedWriter(OUT.resolve(n))); }
    private static String id(Holder<?> h) { return h.unwrapKey().map(k -> k.location().toString()).orElse("?"); }
    private static long now() { return System.nanoTime() / 1000000; }
    private static String dim(ServerLevel l) { return l.dimension().location().toString(); }
    private static String safe(ServerLevel l) { return l.dimension().location().getPath(); }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        List<String> parts = List.of(prop("parts", "list,survey,truth,sample").split(",")); List<ServerLevel> dims = new ArrayList<>(); String want = prop("dims", "minecraft:overworld,minecraft:the_nether,minecraft:the_end"); for (ServerLevel l : e.getServer().getAllLevels()) if (List.of(want.split(",")).contains(dim(l))) dims.add(l);
        step("list", parts, () -> list(e.getServer().getAllLevels())); Map<ServerLevel, Map<Structure, List<Found>>> found = new LinkedHashMap<>();
        for (ServerLevel l : dims) if (Isles.of(l) != null && l.dimension() == net.minecraft.world.level.Level.OVERWORLD) step("lairs " + dim(l), parts, () -> lairs(l));
        for (ServerLevel l : dims) if (Isles.of(l) != null && l.dimension() == net.minecraft.world.level.Level.OVERWORLD) step("marks " + dim(l), parts, () -> marks(l));
        step("quests", parts, () -> quests(e.getServer()));
        for (ServerLevel l : dims) step("survey " + dim(l), parts, () -> found.put(l, survey(l)));
        for (ServerLevel l : dims) if (Isles.of(l) != null && l.dimension() == net.minecraft.world.level.Level.OVERWORLD) step("chests " + dim(l), parts, () -> chests(l));
        for (ServerLevel l : dims) if (Isles.of(l) != null && l.dimension() == net.minecraft.world.level.Level.OVERWORLD) step("why " + dim(l), parts, () -> why(l));
        for (ServerLevel l : dims) step("meteors " + dim(l), parts, () -> meteors(l, found.getOrDefault(l, Map.of())));
        for (ServerLevel l : dims) step("truth " + dim(l), parts, () -> truth(l, found.getOrDefault(l, Map.of())));
        for (ServerLevel l : dims) step("sample " + dim(l), parts, () -> sample(l));
        System.out.println("[ODDTEST] DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false);
    }
    /** Seconds for each part, by dimension in the order of .dims; the last number goes for the rest. */
    private static long secs(ServerLevel l) { String[] v = prop("seconds", "400").split(","), d = prop("dims", "minecraft:overworld,minecraft:the_nether,minecraft:the_end").split(","); int i = Math.max(0, List.of(d).indexOf(dim(l))); return Long.parseLong(v[Math.min(i, v.length - 1)]); }
    private interface Part { void run() throws Exception; }
    private static void step(String n, List<String> parts, Part p) { if (!parts.contains(n.split(" ")[0])) return; long t = now(); try { p.run(); } catch (Throwable x) { x.printStackTrace(); check(n + " finished", false, x); } say(n + " took " + (now() - t) / 1000 + " s"); }

    // ------------------------------------------------------------ what the registries promise

    /** Biomes in few words: the tag they were asked for by and how many of them this dimension has. */
    private static String biomes(HolderSet<Biome> b, Set<Holder<Biome>> here) { List<String> l = b.stream().filter(here::contains).map(OddityTest::id).sorted().toList(); return b.unwrapKey().map(t -> "#" + t.location()).orElse("list") + "\t" + b.size() + "\t" + l.size() + "\t" + String.join(",", l.subList(0, Math.min(8, l.size()))) + (l.size() > 8 ? ",..." : ""); }

    private static void list(Iterable<ServerLevel> levels) throws Exception {
        Set<Structure> homed = Collections.newSetFromMap(new IdentityHashMap<>()); Map<String, int[]> sum = new TreeMap<>(); Registry<Structure> reg = null; Registry<PlacedFeature> pf = null; Map<Structure, String> sets = new IdentityHashMap<>(), rules = new IdentityHashMap<>(); Set<PlacedFeature> used = Collections.newSetFromMap(new IdentityHashMap<>());
        try (PrintWriter s = file("odd-list-structures.tsv"); PrintWriter f = file("odd-list-features.tsv")) {
            s.println("dim\tid\tset\ttype\tstep\tadapts\tasks\tasked\there\tbiomes\tplacement\tours"); f.println("dim\tid\tfeature\tstep\tbiomes\tof\twhich\tplacement");
            for (ServerLevel l : levels) {
                ChunkGenerator gen = l.getChunkSource().getGenerator(); Set<Holder<Biome>> here = gen.getBiomeSource().possibleBiomes(); if (reg == null) { reg = l.registryAccess().registryOrThrow(Registries.STRUCTURE); pf = l.registryAccess().registryOrThrow(Registries.PLACED_FEATURE); Registry<StructureSet> ss = l.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
                    ss.holders().forEach(h -> h.value().structures().forEach(e -> { sets.merge(e.structure().value(), id(h), (a, b) -> a + "," + b); rules.put(e.structure().value(), StructurePlacement.CODEC.encodeStart(l.registryAccess().createSerializationContext(JsonOps.INSTANCE), h.value().placement()).result().map(Object::toString).orElse(h.value().placement().getClass().getSimpleName()) + " weight " + e.weight() + "/" + h.value().structures().stream().mapToInt(StructureSet.StructureSelectionEntry::weight).sum()); })); }
                int[] n = sum.computeIfAbsent(dim(l), k -> new int[2]); Atlas a = Isles.of(l);
                for (Holder.Reference<Structure> h : reg.holders().toList()) { Structure q = h.value(); if (q.biomes().stream().noneMatch(here::contains) || !sets.containsKey(q)) continue; homed.add(q); n[0]++; s.println(dim(l) + "\t" + id(h) + "\t" + sets.get(q) + "\t" + BuiltInRegistries.STRUCTURE_TYPE.getKey(q.type()) + "\t" + q.step() + "\t" + q.terrainAdaptation() + "\t" + biomes(q.biomes(), here) + "\t" + rules.get(q) + "\t" + (a == null ? "-" : Isles.kindName(a, q))); }
                Map<PlacedFeature, Integer> steps = new IdentityHashMap<>(); Map<PlacedFeature, Set<String>> in = new IdentityHashMap<>(); Map<PlacedFeature, String> names = new IdentityHashMap<>();
                for (Holder<Biome> b : here) { List<HolderSet<PlacedFeature>> fs = gen.getBiomeGenerationSettings(b).features(); for (int i = 0; i < fs.size(); i++) for (Holder<PlacedFeature> h : fs.get(i)) { steps.put(h.value(), i); names.put(h.value(), id(h)); in.computeIfAbsent(h.value(), k -> new TreeSet<>()).add(id(b)); } }
                used.addAll(in.keySet()); n[1] += in.size();
                in.entrySet().stream().sorted(Comparator.comparing(x -> names.get(x.getKey()))).forEach(x -> { List<String> bs = List.copyOf(x.getValue()); f.println(dim(l) + "\t" + names.get(x.getKey()) + "\t" + BuiltInRegistries.FEATURE.getKey(x.getKey().feature().value().feature()) + "\t" + GenerationStep.Decoration.values()[steps.get(x.getKey())] + "\t" + bs.size() + "\t" + here.size() + "\t" + String.join(",", bs.subList(0, Math.min(8, bs.size()))) + (bs.size() > 8 ? ",..." : "") + "\t" + x.getKey().placement().stream().map(m -> String.valueOf(BuiltInRegistries.PLACEMENT_MODIFIER_TYPE.getKey(m.type())).replace("minecraft:", "")).collect(Collectors.joining(" "))); });
            }
            for (Holder.Reference<Structure> h : reg.holders().toList()) if (!homed.contains(h.value())) s.println("NOWHERE\t" + id(h) + "\t" + sets.getOrDefault(h.value(), "in no set") + "\t" + BuiltInRegistries.STRUCTURE_TYPE.getKey(h.value().type()) + "\t" + h.value().step() + "\t" + h.value().terrainAdaptation() + "\t" + biomes(h.value().biomes(), Set.of()) + "\t" + rules.getOrDefault(h.value(), "") + "\t-");
            for (Holder.Reference<PlacedFeature> h : pf.holders().toList()) if (!used.contains(h.value())) f.println("NOWHERE\t" + id(h) + "\t" + BuiltInRegistries.FEATURE.getKey(h.value().feature().value().feature()) + "\t\t0\t0\t\t");
        }
        sum.forEach((k, v) -> say("promised in " + k + ": " + v[0] + " structures, " + v[1] + " features")); say("registered: " + reg.size() + " structures of which " + (reg.size() - homed.size()) + " have a home in no dimension, " + pf.size() + " features of which " + (pf.size() - used.size()) + " no biome names itself");
    }

    // ------------------------------------------------------------ structures over a wide area

    record Found(ChunkPos p, BoundingBox box) {}
    /** Runs jobs on two threads while the server thread goes on serving what they may ask it for. */
    private static <T> long spread(ServerLevel l, List<T> jobs, long until, Consumer2<T> run) {
        AtomicInteger next = new AtomicInteger(); AtomicLong done = new AtomicLong(); List<Thread> ts = new ArrayList<>(); for (int i = 0; i < 2; i++) { Thread t = new Thread(() -> { int k; while (now() < until && (k = next.getAndIncrement()) < jobs.size()) { run.accept(jobs.get(k)); done.incrementAndGet(); } }, "Oddities " + i); t.setDaemon(true); t.start(); ts.add(t); }
        while (ts.stream().anyMatch(Thread::isAlive)) if (!l.getChunkSource().pollTask()) try { Thread.sleep(1); } catch (InterruptedException e) { return done.get(); } return done.get();
    }
    private static final AtomicLong DRAW = new AtomicLong(); private static final AtomicLong[] LAY = {new AtomicLong(), new AtomicLong()}; private static List<Isle.Site> drawn(Atlas a, Isle i) { long t = System.nanoTime(); try { return i.sites(a); } finally { DRAW.addAndGet(System.nanoTime() - t); } }
    private interface Consumer2<T> { void accept(T t); }

    private static Map<Structure, List<Found>> survey(ServerLevel l) throws Exception {
        // square by square, so that the islands of one square are drawn once and not thrown away and fetched again for every place
        ServerChunkCache cs = l.getChunkSource(); ChunkGeneratorStructureState st = cs.getGeneratorState(); ChunkGenerator gen = cs.getGenerator(); Atlas a = Isles.of(l); int R = Integer.parseInt(prop("reach", "384")), T = 64; long end = now() + secs(l) * 1000;
        List<long[]> rings = new ArrayList<>(); List<Holder<StructureSet>> grids = new ArrayList<>(), odd = new ArrayList<>(); for (Holder<StructureSet> h : st.possibleStructureSets()) { StructurePlacement pl = h.value().placement(); if (pl instanceof RandomSpreadStructurePlacement) grids.add(h); else if (pl instanceof ConcentricRingsStructurePlacement q) { List<ChunkPos> ps = st.getRingPositionsFor(q); if (ps != null) for (ChunkPos p : ps) rings.add(new long[]{p.x, p.z}); } else odd.add(h); }
        boolean only = a != null && prop("only", "").equals("sites"); if (only) { grids.clear(); odd.clear(); rings.clear(); } List<int[]> jobs = new ArrayList<>(); for (int x = -R; x < R; x += T) for (int z = -R; z < R; z += T) jobs.add(new int[]{x, z}); if (only) jobs.sort(Comparator.comparingDouble(q -> Math.hypot(q[0] + T / 2., q[1] + T / 2.))); /* outward, as somebody would explore */ else Collections.shuffle(jobs, new Random(7)); Map<Structure, List<Found>> found = new ConcurrentHashMap<>(); Map<String, Integer> broken = new ConcurrentHashMap<>(); Registry<Biome> biomes = l.registryAccess().registryOrThrow(Registries.BIOME); AtomicInteger places = new AtomicInteger();
        long n = spread(l, jobs, end, k -> {
            int x0 = k[0], z0 = k[1], x1 = x0 + T, z1 = z0 + T; LongSet at = new LongOpenHashSet();
            for (Holder<StructureSet> h : grids) { RandomSpreadStructurePlacement q = (RandomSpreadStructurePlacement) h.value().placement(); int g = q.spacing(); for (int x = Math.floorDiv(x0, g) * g; x < x1; x += g) for (int z = Math.floorDiv(z0, g) * g; z < z1; z += g) { ChunkPos p = q.getPotentialStructureChunk(st.getLevelSeed(), x, z); if (p.x >= x0 && p.x < x1 && p.z >= z0 && p.z < z1 && q.isStructureChunk(st, p.x, p.z)) at.add(p.toLong()); } }
            for (Holder<StructureSet> h : odd) for (int x = x0; x < x1; x++) for (int z = z0; z < z1; z++) if (h.value().placement().isStructureChunk(st, x, z)) at.add(ChunkPos.asLong(x, z)); for (long[] p : rings) if (p[0] >= x0 && p[0] < x1 && p[1] >= z0 && p[1] < z1) at.add(ChunkPos.asLong((int) p[0], (int) p[1]));
            if (a != null) for (Isle i : a.near((x0 + T / 2) * 16, (z0 + T / 2) * 16, T * 12 + 600)) if (i != a.start()) for (Isle.Site q : drawn(a, i)) if (q.x() >> 4 >= x0 && q.x() >> 4 < x1 && q.z() >> 4 >= z0 && q.z() >> 4 < z1) at.add(ChunkPos.asLong(q.x() >> 4, q.z() >> 4));
            for (long c0 : at) { places.incrementAndGet(); long t0 = System.nanoTime(); try { ChunkPos p = new ChunkPos(c0); ProtoChunk c = new ProtoChunk(p, UpgradeData.EMPTY, l, biomes, null); gen.createStructures(l.registryAccess(), st, l.structureManager(), c, l.getStructureManager()); for (var e : c.getAllStarts().entrySet()) if (e.getValue().isValid()) found.computeIfAbsent(e.getKey(), q -> Collections.synchronizedList(new ArrayList<>())).add(new Found(p, e.getValue().getBoundingBox())); } catch (Throwable t) { if (broken.merge(t.toString(), 1, Integer::sum) == 1) t.printStackTrace(); } long t1 = System.nanoTime() - t0; LAY[0].addAndGet(t1); LAY[1].accumulateAndGet(t1, Math::max); } });
        say(String.format(Locale.ROOT, "time in %s: islands drawn %.0f s, places laid out %.0f s, %.0f ms each and %.0f ms at worst", dim(l), DRAW.get() / 1e9, LAY[0].get() / 1e9, LAY[0].get() / 1e6 / Math.max(1, places.get()), LAY[1].get() / 1e6)); DRAW.set(0); LAY[0].set(0); LAY[1].set(0);
        if (a != null) try (PrintWriter f = file("odd-sites-" + safe(l) + ".tsv")) { f.println("x\tz\tisle\tgroup\troom\tbiome\tstands"); Map<Long, Gazetteer.Spot> by = new HashMap<>(); for (Gazetteer.Spot q : a.book.spots()) by.put(ChunkPos.asLong(q.x(), q.z()), q);
            for (Isle i : a.near(0, 0, R * 23)) if (a.book.touched(i)) for (Isle.Site q : i.sites(a)) { Gazetteer.Spot w = by.get(ChunkPos.asLong(q.x(), q.z())); if (w != null) f.println(q.x() + "\t" + q.z() + "\t" + i.layout() + "\t" + i.group() + "\t" + q.room() + "\t" + id(gen.getBiomeSource().getNoiseBiome(q.x() >> 2, (int) a.ground(q.x(), q.z()) >> 2, q.z() >> 2, cs.randomState().sampler())) + "\t" + w.what()); } say("dens in " + dim(l) + ": " + a.book.lairs()); }
        if (a != null && only) { Registry<Structure> all = l.registryAccess().registryOrThrow(Registries.STRUCTURE); Set<Structure> own = Collections.newSetFromMap(new IdentityHashMap<>()); found.forEach((q, v) -> { if (!v.isEmpty()) own.add(q); }); List<String> miss = new ArrayList<>(); int kinds = 0;
            for (Holder<StructureSet> h : cs.getGeneratorState().possibleStructureSets()) { int gap = h.value().placement() instanceof net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement p ? p.spacing() : 32; if (gap >= 8) for (var e : h.value().structures()) { Structure q = e.structure().value(); if (!Isles.land(a, q) || q.step() == GenerationStep.Decoration.LOCAL_MODIFICATIONS || q.biomes().stream().noneMatch(gen.getBiomeSource().possibleBiomes()::contains)) continue; /* some have no country in this pack at all */ kinds++; if (own.contains(q)) continue; int[] w = Isles.REFUSED.get(q); miss.add(all.getKey(q) + " (tried " + Isles.TRIED.getOrDefault(q, 0) + ", no room " + (w == null ? 0 : w[0]) + (w == null ? "" : ", dry at best " + w[1] + " of 49, width " + w[2]) + ")"); } }
            Collections.sort(miss); int may = Integer.getInteger("endlessocean.oddities.missing", 1000); check("kinds of buildings for islands that came up in " + dim(l), miss.size() <= may, (kinds - miss.size()) + " of " + kinds + ", at most " + may + " may be missing: " + miss); if (may < 1000 /* the long survey only */ && l.dimension() == net.minecraft.world.level.Level.OVERWORLD && net.neoforged.fml.ModList.get().isLoaded("ae2")) check("meteorites came down", miss.stream().noneMatch(q -> q.startsWith("ae2:meteorite")), ""); }
        double area = n * Math.pow(T * 16., 2); Tally.area = area; if (a != null && !only) ratio(l, found, area); Registry<Structure> reg = l.registryAccess().registryOrThrow(Registries.STRUCTURE); Set<Holder<Biome>> here = gen.getBiomeSource().possibleBiomes(); int never = 0, all = 0; List<String> gone = new ArrayList<>();
        try (PrintWriter f = file("odd-survey-" + safe(l) + ".tsv")) { f.println("dim\tid\tfound\tperMillion\twidth\tisles\tnearest\tarea\tlaidSea\trefusedSea\tlaidIsle\trefusedIsle");
            for (Holder.Reference<Structure> h : reg.holders().sorted(Comparator.comparing(OddityTest::id)).toList()) { if (h.value().biomes().stream().noneMatch(here::contains)) continue; List<Found> q = found.getOrDefault(h.value(), List.of()); all++; if (q.isEmpty()) { never++; gone.add(id(h)); }
                f.println(dim(l) + "\t" + id(h) + "\t" + q.size() + "\t" + String.format(Locale.ROOT, "%.4f", q.size() * 1e6 / area) + "\t" + (int) q.stream().mapToInt(x -> Math.max(x.box.getXSpan(), x.box.getZSpan())).average().orElse(0) + "\t" + q.stream().filter(x -> Tally.where(l, x.p.getMiddleBlockX(), x.p.getMiddleBlockZ()) == 0).count() + "\t" + (int) q.stream().mapToDouble(x -> Math.hypot(x.p.getMiddleBlockX(), x.p.getMiddleBlockZ())).min().orElse(-1) + "\t" + (long) area + "\t" + Arrays.stream(Isles.LAID.getOrDefault(h.value(), new int[4])).mapToObj(String::valueOf).collect(Collectors.joining("\t"))); } }
        say("survey of " + dim(l) + ": " + places.get() + " places in " + n + " of " + jobs.size() + " squares laid out = " + (long) (area / 1e6) + " million square blocks, " + (all - never) + " of " + all + " structures came up, never " + gone); check("nothing fails while structures are laid out in " + dim(l), broken.isEmpty(), broken); return found;
    }

    // ------------------------------------------------------------ against the pack alone

    /** How many of each kind the pack alone lays out on a million square blocks: ci/plain-rates.tsv, our own count on two seeds. */
    private static Map<String, Double> plain() throws java.io.IOException { Map<String, Double> m = new TreeMap<>(); String f = prop("plain", ""); if (!f.isEmpty()) for (String r : Files.readAllLines(Path.of(f))) { String[] w = r.split("\t"); if (w.length > 2 && !r.startsWith("#")) m.put(w[0], Double.parseDouble(w[2])); } return m; }
    private static void ratio(ServerLevel l, Map<Structure, List<Found>> found, double area) {
        if (!l.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) return; Registry<Structure> reg = l.registryAccess().registryOrThrow(Registries.STRUCTURE); Map<String, Double> plain; try { plain = plain(); } catch (java.io.IOException e) { check("the pack's own rates can be read", false, e); return; } if (plain.isEmpty()) return; int low = 0; StringBuilder s = new StringBuilder();
        try (PrintWriter f = file("odd-ratio-overworld.tsv")) { f.println("id\tours\tplain\tratio"); for (var e : plain.entrySet()) { Structure q = reg.get(ResourceLocation.parse(e.getKey())); if (q == null || e.getValue() <= 0) continue; double r = found.getOrDefault(q, List.of()).size() * 1e6 / area; f.println(String.format(Locale.ROOT, "%s\t%.4f\t%.4f\t%.2f", e.getKey(), r, e.getValue(), r / e.getValue())); if (r < e.getValue() / 3) { low++; if (!Isles.land(Isles.of(l), q)) s.append(' ').append(e.getKey()).append(String.format(Locale.ROOT, "=%.2f", r / e.getValue())); } } } catch (Exception e) { check("the ratios are written", false, e); }
        say(low + " kinds come at less than a third of the pack's rate, of those not bound to dry land:" + s); double t = found.getOrDefault(reg.get(ResourceLocation.parse("minecraft:buried_treasure")), List.of()).size() * 1e6 / area, want = plain.getOrDefault("minecraft:buried_treasure", 0.); if (want > 0) check("buried treasure comes at a third to two thirds of the pack's rate", t >= want / 3 && t <= want * .67, String.format(Locale.ROOT, "%.2f to a million square blocks, %.2f in the pack alone", t, want));
    }

    // ------------------------------------------------------------ chests in the shallows, and the maps to them

    private static void chests(ServerLevel l) throws Exception {
        Atlas a = Isles.of(l); ChunkGenerator gen = l.getChunkSource().getGenerator(); Random r = new Random(l.getSeed() ^ 5); int maps = 0, there = 0; List<String> bad = new ArrayList<>(); double sum = 0; long slow = 0; List<String> at = new ArrayList<>();
        for (int k = 0; k < 14; k++) { BlockPos from = new BlockPos(k == 0 ? 0 : r.nextInt(12000) - 6000, 63, k == 0 ? 0 : r.nextInt(12000) - 6000); long t0 = System.nanoTime(); if (Isles.of(l) != null) Isles.of(l).book.rested(); var way = gen.findNearestMapStructure(l, l.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrCreateTag(net.minecraft.tags.StructureTags.ON_TREASURE_MAPS), from, 50, true); slow = Math.max(slow, System.nanoTime() - t0); maps++; if (way == null) { bad.add("no map from " + from.toShortString()); continue; }
            BlockPos p = way.getFirst(); ChunkPos c0 = new ChunkPos(p); make(l, List.of(c0), ChunkStatus.FULL, now() + 60000); ChunkAccess c = l.getChunk(c0.x, c0.z); BlockPos chest = null; for (BlockPos q : c.getBlockEntitiesPos()) { String n = BuiltInRegistries.BLOCK.getKey(c.getBlockState(q).getBlock()).toString(); if (n.contains("chest") && Math.hypot(q.getX() - p.getX(), q.getZ() - p.getZ()) < 12) chest = q; }
            int floor = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, p.getX(), p.getZ()); sum += Math.hypot(p.getX() - from.getX(), p.getZ() - from.getZ()); if (chest == null) bad.add("no chest at " + p.toShortString() + ", ground " + floor); else if (floor - chest.getY() > 12) bad.add("too deep: " + chest.toShortString() + ", ground " + floor); else { there++; at.add(chest.toShortString() + " under " + floor); } l.getChunkSource().tick(() -> true, false); }
        check("every treasure map leads to a chest one can dig up", there == maps, there + " of " + maps + ", on average " + (int) (sum / maps) + " blocks away, the slowest search " + slow / 1000000 + " ms, not " + bad + ", chests " + at);
    }

    // ------------------------------------------------------------ why some kinds refuse a place

    private static void why(ServerLevel l) {
        Atlas a = Isles.of(l); ServerChunkCache cs = l.getChunkSource(); ChunkGenerator gen = cs.getGenerator(); Registry<Structure> reg = l.registryAccess().registryOrThrow(Registries.STRUCTURE); Random r = new Random(3);
        List<Isle> isles = a.near(0, 0, 5000).stream().filter(i -> i.drawn() && !i.trial()).limit(24).toList(); List<BlockPos> dry = Collections.synchronizedList(new ArrayList<>()), wet = Collections.synchronizedList(new ArrayList<>());
        spread(l, isles, now() + 200000, i -> { for (Isle.Site s : i.sites(a)) dry.add(new BlockPos(s.x(), (int) a.ground(s.x(), s.z()), s.z())); for (int k = 0; k < 6; k++) { double w = k * 1.047, d = i.radius() + 40; int x = i.x + (int) (d * Math.cos(w)), z = i.z + (int) (d * Math.sin(w)); double g = a.ground(x, z); if (g < 60 && g > 38) wet.add(new BlockPos(x, (int) g, z)); } });
        for (String id : List.of("xycraft_world:surface_geyser", "ars_nouveau:hunter_wilden_den", "ars_nouveau:stalker_wilden_den", "ars_nouveau:guardian_wilden_den")) { Structure q = reg.get(ResourceLocation.parse(id)); if (q == null) continue; for (List<BlockPos> ps : List.of(dry, wet)) { int one = 0, some = 0; StringBuilder s = new StringBuilder(); for (BlockPos p : ps) { boolean any = false; for (int k = 0; k < 8; k++) try { StructureStart t = q.generate(l.registryAccess(), gen, gen.getBiomeSource(), cs.randomState(), l.getStructureManager(), l.getSeed() + k * 7919L, new ChunkPos(p), 0, l, b -> true); if (t.isValid()) { if (k == 0) one++; if (!any && s.length() < 700) s.append(" ground ").append(p.getY()).append(" box ").append(t.getBoundingBox().minY()).append("..").append(t.getBoundingBox().maxY()).append(" wide ").append(t.getBoundingBox().getXSpan()).append(Isles.stands(a, q, t) ? " stands;" : " refused;"); any = true; } } catch (RuntimeException e) { s.append(e); } if (any) some++; }
            say("why " + id + (ps == dry ? " on building places: " : " in the shallows: ") + one + " of " + ps.size() + " at once, " + some + " with other lots;" + s); } }
    }

    // ------------------------------------------------------------ the meteorites of Applied Energistics, block by block

    private static void meteors(ServerLevel l, Map<Structure, List<Found>> found) throws Exception {
        Structure m = l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.parse("ae2:meteorite")); if (m == null) return; Atlas a = Isles.of(l); long end = now() + Integer.parseInt(prop("meteors", "300")) * 1000L; List<Found> all = new ArrayList<>(found.getOrDefault(m, List.of())); all.sort(Comparator.comparingDouble(x -> Math.hypot(x.p.getMiddleBlockX(), x.p.getMiddleBlockZ())));
        int looked = 0, core = 0, near = 0, hit = 0; List<BlockPos> cores = new ArrayList<>(); double first = -1; for (Found x : all) { double d = Math.hypot(x.p.getMiddleBlockX(), x.p.getMiddleBlockZ()); if (d <= 1000) near++; if (first < 0) first = d; }
        try (PrintWriter f = file("odd-meteors-" + safe(l) + ".tsv")) { f.println("x\tz\tdistance\tground\tisle\tcubeY\tcubes\tskystone\tbiome\tbox");
            for (Found x : all) { if (now() > end) break; List<ChunkPos> ps = new ArrayList<>(); for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) ps.add(new ChunkPos(x.p.x + i, x.p.z + k)); make(l, ps, ChunkStatus.FULL, Math.min(end + 60000, now() + 120000)); int cubes = 0, stone = 0, y0 = -999; BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
                for (ChunkPos p : ps) { if (!(l.getChunkSource().getChunk(p.x, p.z, ChunkStatus.FULL, false) instanceof ChunkAccess c)) continue; for (int y = l.getMinBuildHeight(); y < 200; y++) for (int i = 0; i < 16; i++) for (int k = 0; k < 16; k++) { String s = BuiltInRegistries.BLOCK.getKey(c.getBlockState(at.set(p.getMinBlockX() + i, y, p.getMinBlockZ() + k)).getBlock()).toString(); if (s.equals("ae2:mysterious_cube")) { cubes++; y0 = y; cores.add(at.immutable()); } else if (s.equals("ae2:sky_stone_block")) { stone++; if (a != null && a.kept(at.getX(), at.getY(), at.getZ())) hit++; } } }
                looked++; if (cubes > 0) core++; int bx = x.p.getMiddleBlockX(), bz = x.p.getMiddleBlockZ(); Isle on = a == null ? null : a.isle(bx, bz);
                f.println(bx + "\t" + bz + "\t" + (int) Math.hypot(bx, bz) + "\t" + (a == null ? l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, bx, bz) : (int) a.ground(bx, bz)) + "\t" + (on == null ? "" : on.layout()) + "\t" + y0 + "\t" + cubes + "\t" + stone + "\t" + id(l.getBiome(new BlockPos(bx, 63, bz))) + "\t" + x.box); f.flush(); l.getChunkSource().tick(() -> true, false); } }
        int[] w = Isles.LAID.getOrDefault(m, new int[4]); say(String.format(Locale.ROOT, "meteorites in %s: %d laid out, nearest %.0f, %d within 1000; %d looked at, %d with their core; the game offered %d over sea (we refused %d) and %d over islands (refused %d)", dim(l), all.size(), first, near, looked, core, w[0], w[1], w[2], w[3]));
        double million = Tally.area / 1e6; if (a != null && million > 0) { double plain = plain().getOrDefault("ae2:meteorite", 0.); if (plain > 0) check("meteorites come at about the pack's rate", all.size() / million >= .8 * plain, String.format(Locale.ROOT, "%.2f to a million square blocks, %.2f in the pack alone", all.size() / million, plain)); }
        check("the nearest meteorite lies within 1000 blocks", first >= 0 && first <= 1000, first); check("every meteorite has its core", looked > 0 && core == looked, core + " of " + looked); check("no meteorite came down in what is drawn on an island", hit == 0, hit + " blocks");
        // the mod's own compass, asked from three chunks beside each core
        try { var ask = Class.forName("appeng.server.services.compass.ServerCompassService").getMethod("getClosestMeteorite", ServerLevel.class, ChunkPos.class); int ok = 0, n = 0; Object last = null; for (BlockPos c : cores) { Object o = ask.invoke(null, l, new ChunkPos((c.getX() >> 4) + 3, c.getZ() >> 4)); n++; Object v = o instanceof Optional<?> q ? q.orElse(null) : null; last = v; int[] at = v instanceof BlockPos b ? new int[]{b.getX(), b.getZ()} : v instanceof ChunkPos b ? new int[]{b.getMiddleBlockX(), b.getMiddleBlockZ()} : null; if (at != null && cores.stream().anyMatch(b -> Math.hypot(b.getX() - at[0], b.getZ() - at[1]) < 24)) ok++; }
            check("the meteorite compass finds them", n > 0 && ok == n, ok + " of " + n + ", the last answer " + last); } catch (ClassNotFoundException e) { say("no compass here"); }
    }

    // ------------------------------------------------------------ do they stand?

    /** Makes chunks in the background, many at once, and lets the server thread serve them. */
    private static void make(ServerLevel l, Collection<ChunkPos> ps, ChunkStatus to, long until) {
        List<CompletableFuture<?>> fs = new CopyOnWriteArrayList<>(); AtomicBoolean asked = new AtomicBoolean(); Thread t = new Thread(() -> { for (ChunkPos p : ps) fs.add(l.getChunkSource().getChunkFuture(p.x, p.z, to, true)); asked.set(true); }, "Oddities asks"); t.setDaemon(true); t.start();
        while ((!asked.get() || fs.stream().anyMatch(f -> !f.isDone())) && now() < until) if (!l.getChunkSource().pollTask()) try { Thread.sleep(1); } catch (InterruptedException e) { return; }
    }
    private static BlockState at(ServerLevel l, BlockPos p, ChunkStatus s) { ChunkAccess c = l.getChunkSource().getChunk(p.getX() >> 4, p.getZ() >> 4, s, false); return c == null ? null : c.getBlockState(p); }
    /** Percent of remembered blocks that are still there, or -1 when none can be looked at. */
    private static int kept(ServerLevel l, Tally.Trace t, ChunkStatus s) { int n = 0, ok = 0; for (int i = 0; i < t.pos.size(); i++) { BlockState b = at(l, t.pos.get(i), s); if (b == null) continue; n++; if (b.is(t.state.get(i).getBlock())) ok++; } return n == 0 ? -1 : 100 * ok / n; }

    private static void truth(ServerLevel l, Map<Structure, List<Found>> found) throws Exception {
        long end = now() + secs(l) * 1000; Registry<Structure> reg = l.registryAccess().registryOrThrow(Registries.STRUCTURE); String[] sh = prop("shard", "0/1").split("/"); int me = Integer.parseInt(sh[0]), of = Integer.parseInt(sh[1]), stood = 0, tried = 0; Tally.tracing = true; List<String> bad = new ArrayList<>(); Atlas a = Isles.of(l);
        List<Structure> order = found.keySet().stream().sorted(Comparator.comparing(q -> String.valueOf(reg.getKey(q)))).toList(); Map<Structure, Boolean> good = new IdentityHashMap<>();
        try (PrintWriter f = file("odd-truth-" + safe(l) + ".tsv")) { f.println("dim\tid\tx\tz\tblocks\trefused\tkept\tbox\tground\tblocksOf\tbeings");
            for (int round = 0; round < 3; round++) for (int k = 0; k < order.size(); k++) { // what stands at once is not looked at again; what does not gets two more chances elsewhere
                Structure q = order.get(k); List<Found> l2 = new ArrayList<>(found.get(q)); l2.removeIf(w -> Math.hypot(w.p.x, w.p.z) < 30); /* the game made these chunks before we began to look */ l2.sort(Comparator.comparingDouble(x -> x.p.x * (double) x.p.x + x.p.z * (double) x.p.z)); if (k % of != me || round >= l2.size() || Boolean.TRUE.equals(good.get(q)) || now() > end) continue; Found x = l2.get(round); BoundingBox b = x.box; int cx = b.minX() + b.maxX() >> 5, cz = b.minZ() + b.maxZ() >> 5; List<ChunkPos> ps = new ArrayList<>();
                for (int i = Math.max(b.minX() >> 4, cx - 5); i <= Math.min(b.maxX() >> 4, cx + 5); i++) for (int j = Math.max(b.minZ() >> 4, cz - 5); j <= Math.min(b.maxZ() >> 4, cz + 5); j++) ps.add(new ChunkPos(i, j));
                make(l, ps, ChunkStatus.FULL, Math.min(end + 60000, now() + 120000)); Tally.Trace t = Tally.STARTS.get(dim(l) + "|" + x.p.toLong() + "|" + System.identityHashCode(q)); int kept = t == null ? -1 : kept(l, t, ChunkStatus.FULL); boolean ok = t != null && t.blocks > 0 && kept >= 50; if (round == 0) tried++; if (ok) { stood++; good.put(q, true); } else good.putIfAbsent(q, false);
                f.println(dim(l) + "\t" + reg.getKey(q) + "\t" + x.p.getMiddleBlockX() + "\t" + x.p.getMiddleBlockZ() + "\t" + (t == null ? 0 : t.blocks) + "\t" + (t == null ? 0 : t.refused) + "\t" + kept + "\t" + b.minX() + " " + b.minY() + " " + b.minZ() + " " + b.maxX() + " " + b.maxY() + " " + b.maxZ() + "\t" + (a == null ? 0 : (int) a.ground((b.minX() + b.maxX()) / 2, (b.minZ() + b.maxZ()) / 2)) + "\t" + (t == null ? "" : t.state.stream().collect(Collectors.groupingBy(s -> BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(), Collectors.counting())).entrySet().stream().sorted((v, w) -> Long.compare(w.getValue(), v.getValue())).limit(5).map(v -> v.getKey() + "=" + v.getValue()).collect(Collectors.joining(" "))) + "\t" + (t == null ? "" : t.beings)); f.flush();
                Tally.STARTS.remove(dim(l) + "|" + x.p.toLong() + "|" + System.identityHashCode(q)); l.getChunkSource().tick(() -> true, false); // the others stay: a neighbour on the same island may be looked at later
            }
        }
        Tally.STARTS.clear();
        Tally.tracing = false; good.forEach((q, ok) -> { if (!ok) bad.add(String.valueOf(reg.getKey(q))); }); Collections.sort(bad); say("truth in " + dim(l) + ": " + stood + " of " + tried + " structures looked at really stand, not so " + bad);
    }

    // ------------------------------------------------------------ what the pack's quest book sends one to

    private static final String[] BOOK = {"minecraft:overworld minecraft:ancient_city", "minecraft:overworld evilcraft:dark_temple", "minecraft:overworld cataclysm:abandoned_spire,abandoned_temple,abandoned_village,acropolis,amethyst_nest,ancient_factory,cursed_pyramid,desert_occupied_village,desert_site,desert_temple,frosted_prison,sunken_city", "minecraft:the_nether cataclysm:burning_arena,soul_black_smith", "minecraft:the_end cataclysm:ruined_citadel",
        "allthemodium:the_other iceandfire:siren_island,pixie_village,lightning_dragon_roost,lightning_dragon_cave,ice_dragon_roost,ice_dragon_cave,hydra_cave,graveyard,gorgon_temple,fire_dragon_roost,fire_dragon_cave,cyclops_cave", "allthemodium:the_other allthemodium:ancient_pyramid", "undergarden:undergarden undergarden:catacombs,forgotten_vestige", "deeperdarker:otherside deeperdarker:ancient_temple", "aether:the_aether aether:bronze_dungeon,silver_dungeon,gold_dungeon"};
    /** Does as the game does around a player near the start, then asks the way to each like /locate, makes the ground there and looks at it. */
    private static void quests(net.minecraft.server.MinecraftServer s) throws Exception {
        ServerLevel o = s.overworld(); Atlas a = Isles.of(o); long t0 = now(); int isles = 0; Isle i; while (a != null && (i = a.book.order(o, BlockPos.ZERO)) != null && now() - t0 < Integer.getInteger("endlessocean.oddities.ordering", 500) * 1000L) { isles++; var f = a.book.survey(o, i); while (!f.isDone()) if (!o.getChunkSource().pollTask()) Thread.sleep(1); }
        say("quests: " + isles + " islands surveyed for orders in " + (now() - t0) / 1000 + " s; towns that stand by now " + (a == null ? 0 : a.book.spots().stream().filter(p -> p.what().contains("village") && !p.what().startsWith("cataclysm")).count()));
        if (a != null) { List<Isle> wide = a.near(0, 0, 5700).stream().filter(c -> c.radius() >= 70 && c.plan().sites() > 0).toList(); say("quests: within 5700 blocks " + a.near(0, 0, 5700).size() + " islands, " + wide.size() + " of radius 70 and more with building places, " + wide.stream().filter(c -> c.group() == 3).count() + " huge, " + wide.stream().filter(c -> c.plan().peopled()).count() + " with villagers of ours"); }
        List<String> none = new ArrayList<>(), far = new ArrayList<>(), bad = new ArrayList<>(); Tally.tracing = true; long end = now() + Integer.getInteger("endlessocean.oddities.looking", 600) * 1000L;
        try (PrintWriter f = file("odd-quests.tsv")) { f.println("dimension\tid\tdistance\tms\tx\tz\tisland\tblocks\tkept\thouses\tbox"); for (String line : BOOK) { String[] w = line.split(" "); ServerLevel l = null; for (ServerLevel q : s.getAllLevels()) if (dim(q).equals(w[0])) l = q; String ns = w[1].substring(0, w[1].indexOf(':') + 1);
            for (String n : w[1].substring(ns.length()).split(",")) { String id = ns + n; Structure q = l == null ? null : l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.parse(id)); if (q == null) { f.println(w[0] + "\t" + id + "\tno such thing here"); none.add(id); continue; } if (now() > end) { f.println(w[0] + "\t" + id + "\tno time left"); continue; }
                Holder<Structure> h = l.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(q); Atlas b = Isles.of(l); long t = now(); var way = l.getChunkSource().getGenerator().findNearestMapStructure(l, HolderSet.direct(h), BlockPos.ZERO, 100, false); long ms = now() - t;
                if (way != null && b != null) { BlockPos to = way.getFirst(); Isle on = b.near(to.getX(), to.getZ(), 900).stream().filter(c -> c.x == to.getX() && c.z == to.getZ()).findFirst().orElse(null); if (on != null && !b.book.surveyed(on)) { var g = b.book.survey(l, on); while (!g.isDone()) if (!l.getChunkSource().pollTask()) Thread.sleep(1); way = l.getChunkSource().getGenerator().findNearestMapStructure(l, HolderSet.direct(h), BlockPos.ZERO, 100, false); } }
                if (way == null) { none.add(id); f.println(w[0] + "\t" + id + "\tnowhere\t" + ms); f.flush(); continue; } BlockPos p = way.getFirst(); int d = (int) Math.hypot(p.getX(), p.getZ()); if (d > 10000) far.add(id + " " + d);
                ChunkPos c = new ChunkPos(p); List<ChunkPos> ps = new ArrayList<>(); for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) ps.add(new ChunkPos(c.x + x, c.z + z)); make(l, ps, ChunkStatus.FULL, now() + 90000);
                ChunkAccess k = l.getChunkSource().getChunk(c.x, c.z, ChunkStatus.STRUCTURE_STARTS, false); StructureStart start = k == null ? null : k.getAllStarts().get(q); boolean stands = start != null && start.isValid(); Tally.Trace tr = Tally.STARTS.get(dim(l) + "|" + c.toLong() + "|" + System.identityHashCode(q)); int kept = tr == null ? -1 : kept(l, tr, ChunkStatus.FULL); Isle on = b == null ? null : b.isle(p.getX(), p.getZ()); int houses = 0, pieces = 0;
                if (stands && on != null) for (var piece : start.getPieces()) { pieces++; BoundingBox x = piece.getBoundingBox(); if (Isles.drawn(b, (x.minX() + x.maxX()) / 2, (x.minZ() + x.maxZ()) / 2)) houses++; }
                if (!stands) bad.add(id + " at " + p.toShortString()); f.println(w[0] + "\t" + id + "\t" + d + "\t" + ms + "\t" + p.getX() + "\t" + p.getZ() + "\t" + (on == null ? "" : on) + "\t" + (tr == null ? 0 : tr.blocks) + "\t" + kept + "\t" + houses + " of " + pieces + "\t" + (stands ? start.getBoundingBox() : "not standing")); f.flush(); Tally.STARTS.clear(); l.getChunkSource().tick(() -> true, false); } } }
        Tally.tracing = false; long t1 = now(); int seen = 0; if (a != null) for (Isle v : a.near(0, 0, 5000).stream().sorted(Comparator.comparingDouble(c -> Math.hypot(c.x, c.z))).toList()) { if (now() - t1 > 280000 || v == a.start() || v == a.temple()) continue; if (!a.book.surveyed(v)) { var g = a.book.survey(o, v); while (!g.isDone()) if (!o.getChunkSource().pollTask()) Thread.sleep(1); } if (a.book.surveyed(v)) seen++; }
        if (a != null) { Registry<Structure> reg = o.registryAccess().registryOrThrow(Registries.STRUCTURE); say("towns of the pack on " + seen + " islands within 5000 blocks: " + a.book.spots().stream().filter(p -> Math.hypot(p.x(), p.z()) < 5400 && !p.what().isEmpty() && reg.getHolder(ResourceLocation.parse(p.what())).map(c -> c.is(net.minecraft.tags.StructureTags.VILLAGE)).orElse(false)).count()); }
        if (a != null) { Registry<Structure> reg = o.registryAccess().registryOrThrow(Registries.STRUCTURE); say("towns nearest first: " + a.book.spots().stream().filter(p -> !p.what().isEmpty() && reg.getHolder(ResourceLocation.parse(p.what())).map(c -> c.is(net.minecraft.tags.StructureTags.VILLAGE)).orElse(false)).sorted(Comparator.comparingDouble(p -> Math.hypot(p.x(), p.z()))).limit(9).map(p -> (int) Math.hypot(p.x(), p.z()) + " " + p.what() + " at " + p.x() + " " + p.z()).toList());
            say("villages of our own nearest first: " + a.near(0, 0, 5000).stream().filter(c -> c.plan().peopled()).map(c -> (int) Math.hypot(c.x, c.z)).sorted().limit(5).toList()); }
        if (Integer.getInteger("endlessocean.oddities.looking", 600) == 0) return;
        check("every building of the quest book is found", none.isEmpty(), none); check("none of them is farther than 10,000 blocks", far.isEmpty(), far); check("each stands where /locate leads", bad.isEmpty(), bad);
    }

    // ------------------------------------------------------------ dens of Ice and Fire

    private static void lairs(ServerLevel l) throws Exception {
        Atlas a = Isles.of(l); Registry<Structure> reg = l.registryAccess().registryOrThrow(Registries.STRUCTURE); ChunkGenerator gen = l.getChunkSource().getGenerator();
        // the chart, on many worlds
        int seeds = 200, wrong = 0; double[] from = {Lairs.from(true), Lairs.from(true), Lairs.from(false)}, to = {70, 70, 40}; String[] what = {"dragon", "danger", "mild"}; int[] n = new int[3], great = new int[3]; List<Double> first = new ArrayList<>();
        for (int s = 0; s < seeds; s++) { Atlas q = new Atlas(Census.seed(s)); double near = 99999; for (Isle i : q.near(0, 0, 14000)) { double d = Math.hypot(i.x, i.z); boolean large = (i.group() == 2 || i.group() == 3) && i != q.start() && i != q.temple(); String w = Lairs.chart(q, i); for (int k = 0; k < 3; k++) { if (large && d >= from[k] + 200) great[k]++; if (w.equals(what[k]) && d >= from[k] + 200) n[k]++; } if (w.isEmpty()) continue; if (w.equals("dragon")) near = Math.min(near, d); if (d + i.radius() < Lairs.from(!w.equals("mild")) || !large || i.trial() || i.plan().peopled()) wrong++; } first.add(near); }
        Collections.sort(first); check("no den near the start, on a trial or beside villagers on 200 charts", wrong == 0, wrong); say(String.format(Locale.ROOT, "the nearest dragon lies at %.0f in the middle case, %.0f at least, %.0f in nine of ten", first.get(seeds / 2), first.get(0), first.get(seeds * 9 / 10)));
        for (int k = 0; k < 3; k++) { double per = great[k] / (double) Math.max(1, n[k]); check("dens as rare as they should be: " + what[k], Math.abs(per / to[k] - 1) < .2, String.format(Locale.ROOT, "one to %.0f large or huge islands, wanted %.0f; %.2f a world within 14,000 blocks", per, to[k], n[k] / (double) seeds)); }
        List<String> ids = Lairs.ids(); Set<String> strange = new TreeSet<>(); for (String id : ids) { Holder.Reference<Structure> h = reg.getHolder(ResourceLocation.parse(id)).orElse(null); if (h != null) h.value().biomes().forEach(b -> { if (!id(b).startsWith("allthemodium:")) strange.add(id(b)); }); } if (net.neoforged.fml.ModList.get().isLoaded("iceandfire")) check("the pack's own homes for them are as they were: The Other only", strange.isEmpty(), strange);
        // every kind, asked for by name and looked at
        Tally.tracing = true; long end = now() + secs(l) * 1000; int stood = 0, there = 0; List<String> bad = new ArrayList<>();
        for (String id : ids) {
            Holder.Reference<Structure> h = reg.getHolder(ResourceLocation.parse(id)).orElse(null); if (h == null) continue; there++; if (now() > end) { bad.add(id + ": no time left"); continue; }
            var way = gen.findNearestMapStructure(l, HolderSet.direct(h), BlockPos.ZERO, 100, false); if (way == null) { bad.add(id + ": nowhere"); continue; } Isle isle = a.near(way.getFirst().getX(), way.getFirst().getZ(), 900).stream().min(Comparator.comparingDouble(i -> Math.hypot(i.x - way.getFirst().getX(), i.z - way.getFirst().getZ()))).orElse(null); if (isle == null) { bad.add(id + ": no island at " + way.getFirst()); continue; }
            AtomicReference<Isle.Den> den = new AtomicReference<>(); spread(l, List.of(isle), end, i -> den.set(Lairs.of(l, i))); Isle.Den d = den.get(); if (d == null || !d.id().equals(id)) { bad.add(id + ": " + isle + " has no ground for it"); continue; }
            List<ChunkPos> ps = new ArrayList<>(); for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) ps.add(new ChunkPos((d.x() >> 4) + x, (d.z() >> 4) + z)); make(l, ps, ChunkStatus.FULL, now() + 180000);
            Tally.Trace t = Tally.STARTS.get(dim(l) + "|" + ChunkPos.asLong(d.x() >> 4, d.z() >> 4) + "|" + System.identityHashCode(h.value())); int kept = t == null ? -1 : kept(l, t, ChunkStatus.FULL); double far = Math.hypot(d.x(), d.z()); var again = gen.findNearestMapStructure(l, HolderSet.direct(h), BlockPos.ZERO, 100, false); boolean home = again != null && Math.hypot(again.getFirst().getX() - d.x(), again.getFirst().getZ() - d.z()) < 24, ok = t != null && t.blocks > 50 && kept >= 30 /* they build over themselves, more than others do */ && far >= Lairs.from(Lairs.dangerous(id)) && home; if (ok) stood++; else bad.add(id + (home ? "" : ": the way leads elsewhere"));
            say("den " + id + " on " + isle + " (" + isle.layout() + ") at " + d.x() + " " + d.z() + ", " + (int) far + " from the start, ground " + (int) a.ground(d.x(), d.z()) + ", " + (t == null ? "not built" : t.blocks + " blocks, " + t.refused + " refused, " + kept + "% still there, box " + t.box + ", beings " + t.beings + ", " + t.state.stream().collect(Collectors.groupingBy(s -> BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(), Collectors.counting())))); Tally.STARTS.clear(); l.getChunkSource().tick(() -> true, false);
        }
        Tally.tracing = false; if (there > 0) check("every den of Ice and Fire stands on an island of ours", stood == there, stood + " of " + there + ", not " + bad);
    }

    // ------------------------------------------------------------ small landmarks

    private static void marks(ServerLevel l) throws Exception {
        Atlas a = Isles.of(l); ChunkGenerator gen = l.getChunkSource().getGenerator(); long end = now() + secs(l) * 1000; Set<String> ids = Landmarks.ids(l, gen); BiomeSource bs = gen.getBiomeSource(); List<Isle> isles = a.near(0, 0, 10000).stream().filter(i -> i.drawn() && !i.trial() && !i.plan().peopled()).toList(); Map<Isle, List<BlockPos>> at = new ConcurrentHashMap<>();
        // islands whose country on the chart has landmarks go first
        List<Isle> dry = new ArrayList<>(isles); dry.sort(Comparator.comparingDouble(i -> { String n = id(bs.getNoiseBiome(i.x >> 2, 20, i.z >> 2, l.getChunkSource().randomState().sampler())); return n.matches(".*(desert|badlands|savanna|outback|bush|swamp|marsh|fen|bayou|mangrove|willow|rainforest|dark_forest).*") ? 0 : 1; }));
        int seen = 0; for (Isle i : dry) { if (now() > end || seen > 400) break; spread(l, List.of(i), end, q -> at.put(q, Landmarks.spots(a, q))); seen++; for (BlockPos p : at.getOrDefault(i, List.of())) make(l, List.of(new ChunkPos(p)), ChunkStatus.FEATURES, now() + 60000); l.getChunkSource().tick(() -> true, false); }
        Set<String> got = new TreeSet<>(), fams = new TreeSet<>(), all = new TreeSet<>(); a.book.marks().forEach(s -> { got.add(s.what()); fams.add(Landmarks.family(s.what())); }); ids.forEach(s -> all.add(Landmarks.family(s))); List<String> hollow = Landmarks.SET.entrySet().stream().filter(e -> e.getValue() < 3).map(Map.Entry::getKey).sorted().toList(), gone = all.stream().filter(s -> !fams.contains(s)).toList();
        say(a.book.marks().size() + " landmarks on " + seen + " islands: " + got.size() + " of " + ids.size() + ", blocks changed by each " + new TreeMap<>(Landmarks.SET)); if (!ids.isEmpty()) check("the sorts of landmarks are met on islands, all but three at most", gone.size() <= 3 /* one world has few deserts; two sorts of YUNG's Extras and the well were missing on the seed of the candidate. the well of the game itself wants plain sand under it, which some worlds have on none of these islands */, fams.size() + " of " + all.size() + ", not " + gone); check("no landmark is hollow", hollow.isEmpty(), hollow);
    }

    // ------------------------------------------------------------ features in fresh chunks

    private static void sample(ServerLevel l) throws Exception {
        long end = now() + secs(l) * 1000; Atlas a = Isles.of(l); Random r = new Random(l.getSeed() ^ 77); List<int[]> spots = new ArrayList<>(); double isle = 1;
        if (a != null) { // islands and open sea by turns; how much of the world each is comes from the chart
            int in = 0; for (int i = 0; i < 20000; i++) if (Tally.where(l, r.nextInt(24000) - 12000, r.nextInt(24000) - 12000) == 0) in++; isle = in / 20000.; List<Isle> isles = new ArrayList<>(a.near(0, 0, 9000)); Collections.shuffle(isles, r);
            // country by country, or else the rare ones never get their turn: the numbers per million say little then, only what comes up at all
            Map<String, Integer> turn = new HashMap<>(); BiomeSource bs = l.getChunkSource().getGenerator().getBiomeSource(); Map<Isle, Integer> no = new IdentityHashMap<>(); for (Isle i : isles) no.put(i, turn.merge(id(bs.getNoiseBiome(i.x >> 2, 20, i.z >> 2, l.getChunkSource().randomState().sampler())), 1, Integer::sum)); isles.sort(Comparator.comparingInt(no::get));
            for (Isle i : isles) { double w = r.nextDouble() * 6.283, d = i.radius() > 100 ? r.nextDouble() * (i.radius() - 70) : 0; spots.add(new int[]{(int) (i.x + d * Math.cos(w)) >> 4, (int) (i.z + d * Math.sin(w)) >> 4}); if (spots.size() % 4 == 3) { int x, z; do { x = r.nextInt(18000) - 9000; z = r.nextInt(18000) - 9000; } while (Tally.where(l, x, z) == 0); spots.add(new int[]{x >> 4, z >> 4}); } }
        } else for (int i = 0; i < 400; i++) spots.add(new int[]{r.nextInt(1200) - 600, r.nextInt(1200) - 600});
        Tally.sampling = true; int side = 5, done = 0; Map<Object, int[]> stands = new IdentityHashMap<>(); Map<Object, Tally.Row> rows = Tally.ROWS.computeIfAbsent(l, k -> new ConcurrentHashMap<>()); Map<Tally.Trace, Boolean> seen = new IdentityHashMap<>();
        for (int[] s : spots) { if (now() > end) break; List<ChunkPos> ps = new ArrayList<>(); for (int x = -side; x <= side; x++) for (int z = -side; z <= side; z++) ps.add(new ChunkPos(s[0] + x, s[1] + z)); make(l, ps, ChunkStatus.FEATURES, now() + 180000); done++;
            rows.forEach((k, w) -> { List<Tally.Trace> ts; synchronized (w) { ts = List.copyOf(w.traces); } for (Tally.Trace t : ts) if (seen.putIfAbsent(t, true) == null) { int q = kept(l, t, ChunkStatus.FEATURES); if (q >= 0) { int[] n = stands.computeIfAbsent(k, v -> new int[2]); n[0]++; if (q >= 50) n[1]++; } } }); l.getChunkSource().tick(() -> true, false); }
        Tally.sampling = false; long[] c = Tally.CHUNKS.getOrDefault(l, new long[2]); Registry<PlacedFeature> pf = l.registryAccess().registryOrThrow(Registries.PLACED_FEATURE); Registry<Structure> reg = l.registryAccess().registryOrThrow(Registries.STRUCTURE); double f0 = a == null ? 1 : isle, f1 = 1 - f0; int never = 0, all = 0; List<String> gone = new ArrayList<>(); Set<PlacedFeature> mine = Collections.newSetFromMap(new IdentityHashMap<>()); ChunkGenerator gen = l.getChunkSource().getGenerator(); for (Holder<Biome> b : gen.getBiomeSource().possibleBiomes()) gen.getBiomeGenerationSettings(b).features().forEach(h -> h.forEach(p -> mine.add(p.value())));
        Map<PlacedFeature, String> names = new IdentityHashMap<>(); for (PlacedFeature p : mine) { ResourceLocation k = pf.getKey(p); names.put(p, k == null ? "?" : k.toString()); }
        try (PrintWriter f = file("odd-features-" + safe(l) + ".tsv")) { f.println("dim\tid\tcallsIsle\tmadeIsle\tcallsSea\tmadeSea\tperMillion\tblocks\trefused\tlooked\tstand\tbeings\tblocksOf");
            for (PlacedFeature p : mine.stream().sorted(Comparator.comparing(names::get)).toList()) { Tally.Row w = rows.get(p); if (w == null) w = new Tally.Row(); all++; long made = w.made[0] + w.made[1]; if (made == 0) { never++; gone.add(names.get(p)); } int[] n = stands.getOrDefault(p, new int[2]);
                double per = (c[0] == 0 ? 0 : f0 * w.made[0] / c[0]) + (c[1] == 0 ? 0 : f1 * w.made[1] / c[1]); f.println(dim(l) + "\t" + names.get(p) + "\t" + w.calls[0] + "\t" + w.made[0] + "\t" + w.calls[1] + "\t" + w.made[1] + "\t" + String.format(Locale.ROOT, "%.3f", per * 1e6 / 256) + "\t" + w.blocks + "\t" + w.refused + "\t" + n[0] + "\t" + n[1] + "\t" + w.beings + "\t" + w.of.entrySet().stream().sorted((v, x) -> x.getValue() - v.getValue()).limit(5).map(v -> v.getKey() + "=" + v.getValue()).collect(Collectors.joining(" "))); } }
        try (PrintWriter f = file("odd-area-" + safe(l) + ".tsv")) { f.println("biome\tchunks"); Tally.BIOMES.getOrDefault(l, Map.of()).entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(x -> f.println(x.getKey() + "\t" + x.getValue())); f.println("ISLE\t" + c[0] + "\nSEA\t" + c[1] + "\nSHARE\t" + isle); }
        say(String.format(Locale.ROOT, "sample of %s: %d spots, %d chunks on islands (%.1f%% of this world), %d at sea; %d of %d features came up, never %s", dim(l), done, c[0], 100 * isle, c[1], all - never, all, gone));
    }
}
