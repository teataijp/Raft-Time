package com.raftime.endlessocean.isles;

import com.google.gson.*;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.*;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Decides which worlds become an ocean, and which structures may stand on its islands. */
public final class Isles {
    public static final Logger LOG = LogUtils.getLogger();
    private static final int FORMAT = 1;
    private static final Map<RandomState, Atlas> BY_STATE = Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile Atlas overworld;
    private Isles() {}

    public static Atlas of(RandomState s) { return BY_STATE.get(s); }
    /** The chart of a level, or null when the level is not one of our oceans. */
    public static Atlas of(Level l) { return l instanceof ServerLevel s && l.dimension() == Level.OVERWORLD ? BY_STATE.get(s.getChunkSource().randomState()) : null; }

    /** Called while the overworld is being set up. New worlds become an ocean and remember it; worlds that already exist are never touched. */
    public static RandomState create(ServerLevel level, NoiseGeneratorSettings settings, net.minecraft.core.HolderGetter<net.minecraft.world.level.levelgen.synth.NormalNoise.NoiseParameters> noises, long seed) {
        Path file = level.getServer().getWorldPath(LevelResource.ROOT).resolve("endlessocean_islands.json");
        boolean fresh = !level.getServer().getWorldData().overworldData().isInitialized();
        try {
            if (Files.exists(file)) {
                int f = JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("format").getAsInt();
                if (f != FORMAT) LOG.warn("[Isles] this ocean was charted by another version (format {}, now {}): new chunks may not meet old ones", f, FORMAT);
            } else if (fresh) { JsonObject o = new JsonObject(); o.addProperty("format", FORMAT); o.addProperty("cell", Atlas.CELL); o.addProperty("huge", Atlas.HUGE); Files.createDirectories(file.getParent()); Files.writeString(file, o.toString()); }
            else { LOG.warn("[Isles] this world already existed without islands, so its terrain is left alone. Create a new world for the ocean."); return null; }
        } catch (Exception e) { LOG.error("[Isles] could not read or write {}", file, e); return null; }
        Atlas a = new Atlas(seed); RandomState s = RandomState.create(IsleRouter.reshape(settings, a, level.registryAccess().lookupOrThrow(Registries.DENSITY_FUNCTION), noises), noises, seed);
        BY_STATE.put(s, a); KINDS.clear(); PICKS.clear(); LOG.info("[Isles] the overworld is an ocean of islands"); return s;
    }

    // ------------------------------------------------------------ structures

    private enum Kind { LAND, SEA, FREE }
    private static final Map<Structure, Kind> KINDS = Collections.synchronizedMap(new IdentityHashMap<>());

    private static Kind kind(Structure s) {
        return KINDS.computeIfAbsent(s, k -> {
            int wet = 0, all = 0; for (Holder<Biome> b : s.biomes()) { all++; if (b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_BEACH) || b.is(BiomeTags.IS_RIVER)) wet++; }
            if (all > 0 && wet * 2 > all) return Kind.SEA;
            return switch (s.step()) { case UNDERGROUND_STRUCTURES, STRONGHOLDS, UNDERGROUND_DECORATION, UNDERGROUND_ORES -> Kind.FREE; default -> Kind.LAND; };
        });
    }

    /** Whether a structure the game just laid out has ground to stand on. Land buildings need four fifths of their footprint on an island. */
    public static boolean stands(Atlas a, Structure s, StructureStart start) {
        if (kind(s) != Kind.LAND) return true;
        BoundingBox b = start.getBoundingBox(); int cx = (b.minX() + b.maxX()) / 2, cz = (b.minZ() + b.maxZ()) / 2; double g = a.ground(cx, cz);
        if (b.maxY() < g - 4 || b.minY() > Math.max(g, Atlas.SEA) + 24) return true;
        int dry = 0; for (int i = 0; i < 7; i++) for (int k = 0; k < 7; k++) if (a.ground(b.minX() + (b.maxX() - b.minX()) * i / 6, b.minZ() + (b.maxZ() - b.minZ()) * k / 6) > Atlas.SEA - .5) dry++;
        return dry >= 39;
    }

    /** The flat place in this chunk that is kept for a building, if any. */
    public static Isle.Site site(Atlas a, ChunkPos p) {
        int x = p.getMiddleBlockX(), z = p.getMiddleBlockZ();
        for (Isle i : a.near(x, z, 900)) if (i != a.start() && i.far(x, z) < 1.2) for (Isle.Site s : i.sites(a)) if (s.x() >> 4 == p.x && s.z() >> 4 == p.z) return s;
        return null;
    }

    private record Pick(StructureSet.StructureSelectionEntry entry, double weight, int spacing) {}
    private static final Map<ResourceKey<Biome>, List<Pick>> PICKS = new ConcurrentHashMap<>();

    /** Buildings that suit a biome in a random order, rarer and larger kinds first in line on roomier ground. */
    public static List<StructureSet.StructureSelectionEntry> candidates(List<Holder<StructureSet>> sets, Holder<Biome> biome, Isle.Site site, RandomSource r) {
        ResourceKey<Biome> key = biome.unwrapKey().orElse(null); if (key == null) return List.of();
        List<Pick> all = PICKS.computeIfAbsent(key, k -> {
            List<Pick> out = new ArrayList<>();
            for (Holder<StructureSet> h : sets) {
                int spacing = h.value().placement() instanceof RandomSpreadStructurePlacement p ? p.spacing() : h.value().placement() instanceof ConcentricRingsStructurePlacement ? 0 : 32; if (spacing < 24) continue;
                List<StructureSet.StructureSelectionEntry> fit = h.value().structures().stream().filter(e -> e.structure().value().biomes().contains(biome) && kind(e.structure().value()) == Kind.LAND).toList();
                double sum = fit.stream().mapToInt(StructureSet.StructureSelectionEntry::weight).sum(); for (var e : fit) out.add(new Pick(e, e.weight() / Math.max(1, sum), spacing));
            }
            return out;
        });
        record Scored(StructureSet.StructureSelectionEntry e, double s) {}
        return all.stream().map(p -> new Scored(p.entry, Math.pow(r.nextDouble(), 1 / (p.weight * Math.pow(p.spacing / 40.0, site.room() >= 40 ? 1.5 : site.room() >= 24 ? .3 : -.8))))).sorted(Comparator.comparingDouble((Scored q) -> -q.s)).limit(14).map(Scored::e).toList();
    }

    /** Whether a structure is a building that wants dry ground. */
    public static boolean land(Structure s) { return kind(s) == Kind.LAND; }

    /** The nearest wanted building on an island site when it is closer than what the game found by itself. Only lays structures out, never terrain. */
    public static Pair<BlockPos, Holder<Structure>> locate(ServerLevel l, HolderSet<Structure> wanted, BlockPos from, boolean unknownOnly, Pair<BlockPos, Holder<Structure>> found) {
        Atlas a = of(l); List<Holder<Structure>> want = a == null ? List.of() : wanted.stream().filter(h -> land(h.value())).toList(); if (want.isEmpty()) return found;
        double best = found == null ? 5000 : Math.min(5000, Math.hypot(found.getFirst().getX() - from.getX(), found.getFirst().getZ() - from.getZ())); long end = System.nanoTime() + 8_000_000_000L;
        List<Isle> isles = new ArrayList<>(a.near(from.getX(), from.getZ(), (int) best + 700)); isles.sort(Comparator.comparingDouble(i -> Math.hypot(i.x - from.getX(), i.z - from.getZ()) - i.radius));
        ChunkGeneratorStructureState st = l.getChunkSource().getGeneratorState(); var biomes = l.getChunkSource().getGenerator().getBiomeSource();
        for (Isle i : isles) { if (Math.hypot(i.x - from.getX(), i.z - from.getZ()) - i.radius > best || System.nanoTime() > end) break; if (i == a.start()) continue;
            for (Isle.Site s : i.sites(a)) { double d = Math.hypot(s.x() - from.getX(), s.z() - from.getZ()); if (d >= best) continue;
                Holder<Biome> b = biomes.getNoiseBiome(s.x() >> 2, (int) a.ground(s.x(), s.z()) >> 2, s.z() >> 2, st.randomState().sampler()); if (want.stream().noneMatch(h -> h.value().biomes().contains(b))) continue;
                var c = l.getChunk(s.x() >> 4, s.z() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS);
                for (Holder<Structure> h : want) { StructureStart q = c.getStartForStructure(h.value()); if (q == null || !q.isValid() || unknownOnly && !q.canBeReferenced()) continue; best = d; found = Pair.of(new BlockPos(s.x(), 0, s.z()), h); break; }
            } }
        if (unknownOnly && found != null) { var c = l.getChunk(found.getFirst().getX() >> 4, found.getFirst().getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS); StructureStart q = c.getStartForStructure(found.getSecond().value()); if (q != null && q.canBeReferenced() && site(a, c.getPos()) != null) l.structureManager().addReference(q); }
        return found;
    }
}
