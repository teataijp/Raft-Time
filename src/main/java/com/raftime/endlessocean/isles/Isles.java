package com.raftime.endlessocean.isles;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import com.raftime.endlessocean.isles.build.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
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
    private static final int FORMAT = 2;
    private static final Map<RandomState, Atlas> BY_STATE = Collections.synchronizedMap(new WeakHashMap<>());
    private Isles() {}

    public static Atlas of(RandomState s) { return BY_STATE.get(s); }
    /** The chart of a level, or null when the level is not one of our oceans. */
    public static Atlas of(Level l) { return l instanceof ServerLevel s ? BY_STATE.get(s.getChunkSource().randomState()) : null; }

    /** Whether this save is one of our oceans, whichever dimension asks first. New worlds become one and remember it; worlds that already exist are never touched. */
    public static synchronized boolean ocean(ServerLevel level) {
        Path file = level.getServer().getWorldPath(LevelResource.ROOT).resolve("endlessocean_islands.json");
        try {
            if (Files.exists(file)) {
                int f = JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("format").getAsInt();
                if (f != FORMAT) LOG.warn("[Isles] this ocean was charted by another version (format {}, now {}): new chunks may not meet old ones", f, FORMAT); return true;
            }
            if (level.getServer().getWorldData().overworldData().isInitialized()) { LOG.warn("[Isles] this world already existed without islands, so its terrain is left alone. Create a new world for the ocean."); return false; }
            JsonObject o = new JsonObject(); o.addProperty("format", FORMAT); o.addProperty("cell", Sea.OVERWORLD.cell()); o.addProperty("huge", Sea.OVERWORLD.huge()); Files.createDirectories(file.getParent()); Files.writeString(file, o.toString()); return true;
        } catch (Exception e) { LOG.error("[Isles] could not read or write {}", file, e); return false; }
    }
    /** Makes a chart known, so the rest of the game finds it by the dimension's random state. */
    /** Chunks a dimension has on disk in any state, by region (x << 32 | z): for tests. */
    public static Map<Long, BitSet> onDisk(ServerLevel l) throws java.io.IOException { return Ledger.started(regions(l)); }
    private static java.nio.file.Path regions(ServerLevel l) { return net.minecraft.world.level.dimension.DimensionType.getStorageFolder(l.dimension(), l.getServer().getWorldPath(LevelResource.ROOT)).resolve("region"); }
    /** What our own files in a save say about islands: names of trials and villages, and where the ships lie, the pirates' too. Asked for once, when a world of 2.0 is opened. */
    private static void mentioned(Path data, Set<String> named, List<int[]> spots) {
        if (!Files.isDirectory(data)) return; try (var l = Files.list(data)) { for (Path p : l.filter(q -> q.getFileName().toString().matches("endlessocean_.*\\.dat")).toList()) try { walk(net.minecraft.nbt.NbtIo.readCompressed(p, net.minecraft.nbt.NbtAccounter.unlimitedHeap()).getCompound("data"), named, spots); } catch (java.io.IOException | RuntimeException e) { LOG.warn("[Isles] could not look into {}: {}", p, e.toString()); } } catch (java.io.IOException e) { LOG.warn("[Isles] could not look into {}: {}", data, e.toString()); }
    }
    private static final java.util.regex.Pattern NAME = java.util.regex.Pattern.compile("[a-z_]+_-?\\d+_-?\\d+");
    private static void walk(net.minecraft.nbt.Tag t, Set<String> named, List<int[]> spots) {
        if (t instanceof net.minecraft.nbt.CompoundTag q && q.contains("atX") && q.contains("atZ")) spots.add(new int[]{(int) Math.floor(q.getDouble("atX")), (int) Math.floor(q.getDouble("atZ"))}); // a ship
        if (t instanceof net.minecraft.nbt.CompoundTag c) for (String k : c.getAllKeys()) {
            if (NAME.matcher(k).matches()) named.add(k); net.minecraft.nbt.Tag v = c.get(k); walk(v, named, spots);
        } else if (t instanceof net.minecraft.nbt.ListTag l) l.forEach(v -> walk(v, named, spots)); else if (t instanceof net.minecraft.nbt.StringTag s && NAME.matcher(s.getAsString()).matches()) named.add(s.getAsString());
    }
    public static void register(RandomState s, Atlas a, ServerLevel level) {
        a.store.dir = level.getServer().getWorldPath(LevelResource.ROOT).resolve("endlessocean/isles/" + a.sea.name()); a.serve(level.getServer().getRunningThread()); a.book.open(a.store.dir.resolve("buildings.txt")); Set<String> named = new HashSet<>(a.book.promised()); List<int[]> spots = new ArrayList<>(a.book.handed()); if (!Ledger.sorted(a.store.dir)) mentioned(regions(level).resolveSibling("data"), named, spots); Ledger.open(a, a.store.dir, regions(level), named, spots); BY_STATE.put(s, a); KINDS.clear(); PICKS.clear(); WIDE.clear(); if (a.start() != null) a.start().prepare(); if (a.temple() != null) a.temple().prepare();
    }
    /** Called while the overworld is being set up; null leaves the world as it is. */
    public static RandomState create(ServerLevel level, NoiseGeneratorSettings settings, net.minecraft.core.HolderGetter<net.minecraft.world.level.levelgen.synth.NormalNoise.NoiseParameters> noises, long seed) {
        if (!ocean(level)) return null; Atlas a = new Atlas(seed, Sea.OVERWORLD); if (Boolean.getBoolean("endlessocean.isletest") || Boolean.getBoolean("endlessocean.lamptest") || Boolean.getBoolean("endlessocean.oldworldtest")) a.promise(IsleType.PROVING_GROUND); if (Boolean.getBoolean("endlessocean.settletest")) a.promise(IsleType.SETTLEMENT_GROUND); RandomState s = RandomState.create(IsleRouter.reshape(settings, a, level.registryAccess().lookupOrThrow(Registries.DENSITY_FUNCTION), noises), noises, seed);
        register(s, a, level); LOG.info("[Isles] the overworld is an ocean of islands"); return s;
    }

    /** Islands drawn ahead of need, islands somebody had to wait for, and how often that somebody was the server thread, since the game started. */
    public static int[] drawn() { return new int[]{IsleStore.EARLY.get(), IsleStore.LATE.get(), IsleStore.SERVER.get()}; }

    /** Islands around a place, nearest first. Cheap; none is built for it (see Isle.placesNow). */
    public static List<Isle> near(ServerLevel l, net.minecraft.core.BlockPos p, int reach) { Atlas a = of(l); if (a == null) return List.of(); List<Isle> n = a.near(p.getX(), p.getZ(), reach); n.sort(Comparator.comparingDouble(i -> Math.hypot(i.x - p.getX(), i.z - p.getZ()))); return n; }

    // ------------------------------------------------------------ structures

    /** LAND needs dry ground, SHORE a beach, SEA and FREE are left to the game; DIG lies under dry ground and is offered to islands too. */
    private enum Kind { LAND, SHORE, DIG, SEA, FREE }
    private static final Map<Structure, Kind> KINDS = Collections.synchronizedMap(new IdentityHashMap<>());

    private static Kind kind(Structure s) {
        return KINDS.computeIfAbsent(s, k -> {
            int wet = 0, sand = 0, all = 0; for (Holder<Biome> b : s.biomes()) { all++; if (b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_RIVER)) wet++; else if (b.is(BiomeTags.IS_BEACH)) sand++; }
            if (s.type() == StructureType.STRONGHOLD || s.step() == GenerationStep.Decoration.STRONGHOLDS && !(wet < all && s.terrainAdaptation() == TerrainAdjustment.BEARD_THIN)) return Kind.FREE; // signposts are filed under strongholds too, but stand in the open
            if (all > 0 && wet * 2 > all) return Kind.SEA;
            return switch (s.step()) { case UNDERGROUND_STRUCTURES -> wet == 0 && sand == 0 ? Kind.DIG : Kind.FREE; case UNDERGROUND_DECORATION, UNDERGROUND_ORES -> Kind.FREE; default -> sand * 2 > all ? Kind.SHORE : Kind.LAND; };
        });
    }

    private static Kind kind(Atlas a, Structure s) { Kind k = kind(s); return k == Kind.FREE && a != null && a.sea.allSurface() ? Kind.LAND : k; }

    /** The ground a building really takes. A meteorite of Applied Energistics claims every chunk its crater could reach, 64 blocks to each side: measured by that it would fit on no island. */
    private static BoundingBox real(Structure s, BoundingBox b) {
        var k = net.minecraft.core.registries.BuiltInRegistries.STRUCTURE_TYPE.getKey(s.type()); if (k == null || !k.getNamespace().equals("ae2") || Math.max(b.getXSpan(), b.getZSpan()) <= 2 * METEOR) return b;
        int x = (b.minX() + b.maxX()) / 2, z = (b.minZ() + b.maxZ()) / 2; return new BoundingBox(x - METEOR, b.minY(), z - METEOR, x + METEOR, b.maxY(), z + METEOR);
    }
    private static final int METEOR = 18;

    /** The dens of Ars Nouveau take 62 to 64 blocks: no castle, but judged like a village, whose outskirts may reach the shore. */
    private static boolean wilden(Structure s) { var k = net.minecraft.core.registries.BuiltInRegistries.STRUCTURE_TYPE.getKey(s.type()); return k != null && k.getNamespace().equals("ars_nouveau"); }
    private static boolean meteor(Structure s) { var k = net.minecraft.core.registries.BuiltInRegistries.STRUCTURE_TYPE.getKey(s.type()); return k != null && k.getNamespace().equals("ae2"); }
    /** A meteorite may come down anywhere, on the open seabed as on and under an island, only not in what is drawn there: buildings, paths, caves, lanes, landings, trials and the End temple. */
    private static boolean falls(Atlas a, int cx, int cz) {
        int r = METEOR + 4; for (int x = -r; x <= r; x += 4) for (int z = -r; z <= r; z += 4) { if (x * x + z * z > r * r) continue; Isle i = a.isle(cx + x, cz + z); if (i == null) continue; if (i == a.temple() || i.drawn() && i.trial()) return false; if (!i.drawn()) continue; com.raftime.endlessocean.isles.build.Baked d = a.serving() ? i.peek() : i.baked(); if (d == null) continue; int c = d.col(cx + x - i.x, cz + z - i.z); if (c >= 0 && (d.busy(c) || d.lane(c) || d.routed(c) || d.low(c) < d.top(c))) return false; }
        Isle i = a.isle(cx, cz); if (i == null || !i.drawn() || a.serving() && i.peek() == null) return true; for (Isle.Place p : i.places()) if ((p.kind().equals(Anchor.LANDING) || p.kind().equals(Anchor.SPAWN) || p.kind().equals(Anchor.MOORING) || p.kind().equals(Anchor.HOOK)) && Math.hypot(p.pos().getX() - cx, p.pos().getZ() - cz) < r + p.r()) return false; return true;
    }

    private static final ThreadLocal<Boolean> DIG = new ThreadLocal<>();
    /** While a promised chest is put into ground that is otherwise kept as drawn. */ public static void digging(boolean on) { if (on) DIG.set(true); else DIG.remove(); } public static boolean digging() { return DIG.get() != null; }
    /** How far under water a chest is still found by a swimmer. */ private static final int DIVE = 9;
    /**
     * Buried treasure wants a beach, and ours are strips a few blocks wide: so it also lies in the shallows before an island's shore, where a map can lead and one can dig.
     */
    public static boolean treasure(Atlas a, ChunkPos p) {
        if (a == null || a.sea.allSurface()) return false; if (a.book.buried(p)) return true; int x = p.getBlockX(9), z = p.getBlockZ(9);
        double g = a.ground(x, z) - a.sea.level(); if (g > 0 || g < -DIVE) return false; boolean land = false; for (int d = 12; !land && d <= 48; d += 12) for (int k = 0; k < 8; k++) if (a.ground(x + (int) (d * Math.cos(k * .7854)), z + (int) (d * Math.sin(k * .7854))) > a.sea.level() + .5) { land = true; break; } if (!land) return false;
        Isle i = a.isle(x, z); if (i == null) return true; if (i == a.temple() || !i.drawn() || i.trial()) return false; com.raftime.endlessocean.isles.build.Baked d = a.serving() ? i.peek() : i.baked(); if (d == null) return true; for (int q = -4; q <= 4; q += 4) for (int w = -4; w <= 4; w += 4) { int c = d.col(x + q - i.x, z + w - i.z); if (c >= 0 && (d.busy(c) || d.lane(c) || d.routed(c))) return false; } return true;
    }
    /** Whether something of ours is built on a column: a house, a wall, a path. */
    public static boolean drawn(Atlas a, int x, int z) { Isle i = a.isle(x, z); if (i == null || !i.drawn()) return false; com.raftime.endlessocean.isles.build.Baked d = i.baked(); int c = d == null ? -1 : d.col(x - i.x, z - i.z); return c >= 0 && d.busy(c); }
    private static volatile HolderSet<Biome> everywhere; private static volatile net.minecraft.world.level.biome.BiomeSource everywhereOf;
    /** Every biome of a dimension: for what we have found a place for ourselves. */
    public static HolderSet<Biome> all(net.minecraft.world.level.biome.BiomeSource s) { if (everywhereOf != s) { everywhere = HolderSet.direct(List.copyOf(s.possibleBiomes())); everywhereOf = s; } return everywhere; }

    /** Whether a structure the game just laid out has ground to stand on. Land buildings need four fifths of their footprint on an island. */
    public static boolean stands(Atlas a, Structure s, StructureStart start) {
        BoundingBox b = real(s, start.getBoundingBox()); WIDE.merge(s, Math.max(b.getXSpan(), b.getZSpan()), (x, y) -> (x + y) / 2); int cx = (b.minX() + b.maxX()) / 2, cz = (b.minZ() + b.maxZ()) / 2; if (!a.sea.allSurface() && s.terrainAdaptation() == net.minecraft.world.level.levelgen.structure.TerrainAdjustment.BURY && !buried(a, b)) return false;
        if (!a.sea.allSurface() && meteor(s)) return falls(a, cx, cz);
        Kind kind = kind(a, s); if (kind != Kind.LAND && kind != Kind.SHORE) return true; if (!a.sea.allSurface() && blocks(a, b, cx, cz)) return false; double g = a.ground(cx, cz); Isle on = a.isle(cx, cz); if (a.temple() != null && on == a.temple()) return false;
        if (!a.sea.allSurface() && on != null && g > a.sea.level() && Math.max(b.getXSpan(), b.getZSpan()) >= BIG && !wilden(s) && b.minY() < g + 24 && b.maxY() > g - 4 && !anywhere() /* a promised village may take any place of its island, no other big one is offered there */ && !main(a, on, SITE.get())) return false;
        if (!a.sea.allSurface() && on != null && SITE.get() != null && (!anywhere() || CAREFUL.get() != null) && covers(a, on, start)) return false;
        if (a.sea.allSurface()) { Isle i = a.isle(cx, cz); if (i == null || g < a.sea.level() || i.group() != 7 && Math.max(b.getXSpan(), b.getZSpan()) > i.radius() * 1.05) return false; }
        if (!a.sea.allSurface()) if (b.maxY() < g - 4 || b.minY() > Math.max(g, a.sea.level()) + 24) return true;
        int dry = 0; for (int i = 0; i < 7; i++) for (int k = 0; k < 7; k++) if (a.ground(b.minX() + (b.maxX() - b.minX()) * i / 6, b.minZ() + (b.maxZ() - b.minZ()) * k / 6) > a.sea.level() - .5) dry++;
        boolean town = Math.max(b.getXSpan(), b.getZSpan()) >= 64 || wilden(s); // villages and the big dungeons are wider than most level ground; their outskirts may reach the shore, their middle may not
        if (REFUSED != null) { int d = dry; REFUSED.merge(s, new int[]{1, d, Math.max(b.getXSpan(), b.getZSpan())}, (x, y) -> new int[]{x[0] + 1, Math.max(x[1], y[1]), y[2]}); }
        return dry >= (a.sea.allSurface() ? 15 : kind == Kind.SHORE ? 24 : town ? 30 : 39) && (!town || a.sea.allSurface() || g > a.sea.level()); // a fortress is wider than most islands, and its piers may stand in the lava
    }

    /** Trail ruins bring their own hill along: where they would stick out of a slope the game heaps dirt around them, over paths and into bays. On islands they stay where the ground hides them. */
    private static boolean buried(Atlas a, BoundingBox b) {
        boolean isle = false; for (int i = 0; i < 5; i++) for (int k = 0; k < 5; k++) { int x = b.minX() + (b.maxX() - b.minX()) * i / 4, z = b.minZ() + (b.maxZ() - b.minZ()) * k / 4; if (!isle && a.over(x, z) != null) isle = true; if (isle && a.ground(x, z) < b.minY() + 3) return false; } return true;
    }
    /** Whether a building would stand on an island's landing, its moorings or something a trial needs. */
    private static boolean blocks(Atlas a, BoundingBox b, int cx, int cz) {
        Isle i = a.isle(cx, cz); if (i == null || !i.drawn() || i.group() == 3 && Math.max(b.getXSpan(), b.getZSpan()) >= 64) return false; /* towns are promised to the huge islands */ List<Isle.Place> l = i.placesNow(); if (l == null && a.serving()) return false; /* only a guess for a map */ for (Isle.Place p : l != null ? l : i.places()) { boolean land = p.kind().equals(Anchor.LANDING) || p.kind().equals(Anchor.SPAWN); if (!land && !p.kind().equals(Anchor.MOORING) && !p.kind().equals(Anchor.HOOK)) continue; double r = land ? Math.max(3, p.r() * .6) : 1; if (p.pos().getX() + r >= b.minX() && p.pos().getX() - r <= b.maxX() && p.pos().getZ() + r >= b.minZ() && p.pos().getZ() - r <= b.maxZ() && (land || p.pos().getY() >= b.minY() - 1 && p.pos().getY() <= b.maxY() + 1)) return true; }
        // and not across the ways a design promises
        Baked k = i.peek(); if (k == null && a.serving()) return false; if (k == null) k = i.baked(); if (i.plan().gen() == 1) return false; int over = 0; for (int x = b.minX(); x <= b.maxX(); x++) for (int z = b.minZ(); z <= b.maxZ(); z++) { int c = k.col(x - i.x, z - i.z); if (c >= 0 && k.routed(c) && ++over > 14) return true; } return false;
    }

    /** The flat place in this chunk that is kept for a building, if any. */
    public static Isle.Site site(Atlas a, ChunkPos p) {
        int x = p.getMiddleBlockX(), z = p.getMiddleBlockZ();
        for (Isle i : a.near(x, z, 1000)) if (i != a.start() && (i.drawn() ? i.covers(x, z) : i.far(x, z) < 1.2)) if (!i.drawn() || i.peek() != null || !a.serving()) for (Isle.Site s : i.sites(a)) if (s.x() >> 4 == p.x && s.z() >> 4 == p.z) return s;
        return null;
    }

    /** Structures made for few biomes come first, or the many that stand anywhere would take every place. Villages and the dungeons of Cataclysm, whose bosses the pack's progress asks for, are favoured once more. */
    private static double rare(Holder<Structure> h) { return Math.pow(60.0 / Math.max(1, h.value().biomes().size()), .6) * (great(h) ? 2.5 : 1); }
    static boolean dungeon(Holder<Structure> h) { return h.unwrapKey().map(k -> k.location().getNamespace().equals("cataclysm")).orElse(false); }
    /** Buildings wider than the level ground of most islands. */
    static boolean great(Holder<Structure> h) { return h.is(StructureTags.VILLAGE) || dungeon(h); }

    /**
     * Moog's structures ask for ground that is level to three blocks over five chunks, which no island has. A site is already known to be level where the
     * building stands, so while one is settled they are told that the site's own height goes on around it.
     */
    private static final ThreadLocal<Isle.Site> LEVEL = new ThreadLocal<>();
    public static void settle(Structure s, Isle.Site site) { if (TRIED != null && s != null) TRIED.merge(s, 1, Integer::sum); var k = s == null ? null : net.minecraft.core.registries.BuiltInRegistries.STRUCTURE_TYPE.getKey(s.type()); if (k != null && k.getNamespace().equals("moogs_structures")) LEVEL.set(site); else LEVEL.remove(); }
    public static Isle.Site level() { return LEVEL.get(); }

    /**
     * Cataclysm keeps its great dungeons, and the bosses in them, to one desert and one snowy biome. No island large enough for them need have either, so on
     * island sites their kin will do: badlands and savannas for the desert, any country with snow for the snow.
     */
    public static boolean suits(Holder<Structure> h, Holder<Biome> b) {
        HolderSet<Biome> own = h.value().biomes(); if (own.contains(b)) return true;
        // our beaches are strips a few blocks wide, never a flat place: what belongs on one stands on level ground behind it, in the same warmth
        if (kind(h.value()) == Kind.SHORE) return !b.is(BiomeTags.IS_OCEAN) && !b.is(BiomeTags.IS_RIVER) && own.stream().anyMatch(o -> o.value().getBaseTemperature() < .15f == b.value().getBaseTemperature() < .15f);
        if (own.size() > 3 || !dungeon(h)) return false;
        for (Holder<Biome> o : own) if (o.is(net.minecraft.world.level.biome.Biomes.NETHER_WASTES)) return b.is(BiomeTags.IS_NETHER); // the arena of the Nether's boss: a mainland is one biome, seldom this one
            else if (o.is(net.minecraft.world.level.biome.Biomes.DESERT)) return b.is(BiomeTags.IS_BADLANDS) || b.is(BiomeTags.IS_SAVANNA) || b.unwrapKey().map(k -> k.location().getPath().contains("desert") || k.location().getPath().contains("outback")).orElse(false);
            else if (o.is(net.minecraft.world.level.biome.Biomes.SNOWY_PLAINS)) return b.value().getBaseTemperature() < .15f && !b.is(BiomeTags.IS_OCEAN) && !b.is(BiomeTags.IS_RIVER);
        return false;
    }
    /**
     * Countries that are alike. The chart has far fewer islands than the pack has biomes, and some biomes (cherry groves, swamps, high slopes) come up on none for thousands of
     * blocks. A building made for those only, which stands nowhere around yet, may stand in a country of the same sort.
     */
    private static int country(Holder<Biome> b) {
        if (b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_RIVER)) { float t = b.value().getBaseTemperature(); return t < .15f ? 1 | 2 | 128 : b.unwrapKey().map(k -> k.location().getPath().contains("warm")).orElse(false) ? 8 | 16 | 256 : 2 | 4 | 32 | 64 | 128 | 256; } // islands without a country of their own take the sea's
        String n = b.unwrapKey().map(k -> k.location().getPath()).orElse(""); boolean cold = b.value().getBaseTemperature() < .15f; int c = cold ? 1 : 0;
        if (n.matches(".*(taiga|pine|spruce|redwood|boreal|larch|fir_).*")) c |= 2; if (b.is(BiomeTags.IS_FOREST) || n.matches(".*(forest|grove|wood|maple|birch|cherry|orchard).*")) c |= 4; if (b.is(BiomeTags.IS_JUNGLE) || n.matches(".*(jungle|rainforest|eucalyptus|bamboo|tropic).*")) c |= 8;
        if (b.is(BiomeTags.IS_SAVANNA) || b.is(BiomeTags.IS_BADLANDS) || n.matches(".*(desert|badlands|savanna|outback|bushland|steppe|mesa|dune).*")) c |= 16; if (n.matches(".*(swamp|marsh|fen|bayou|bog|mangrove|willow|rainforest|dark_forest).*")) c |= 32;
        if (n.matches(".*(plains|meadow|fields|grassland|prairie|shrubland|tundra).*") && !n.contains("mushroom")) c |= 64; if (b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_HILL) || n.matches(".*(peak|slope|windswept|highland|height|mountain|hills|tundra).*")) c |= 128; if (n.matches(".*(mushroom|fungal|shroom|blackwood|dark_forest).*")) c |= 256; return c;
    }
    private static boolean kin(Holder<Structure> h, Holder<Biome> b) { HolderSet<Biome> own = h.value().biomes(); return own.size() <= 16 && !own.contains(b) && alike(own, b); }
    /** Whether a country is one of some, or of their sort. */
    static boolean alike(Iterable<Holder<Biome>> own, Holder<Biome> b) {
        if (b.is(BiomeTags.IS_NETHER)) return false; int c = country(b), all = 0; boolean cold = false, warm = false; for (Holder<Biome> o : own) { int q = country(o); all |= q; if ((q & 1) != 0) cold = true; else warm = true; }
        return (c & all) != 0 && ((c & 1) != 0 ? cold : warm);
    }
    private static final ThreadLocal<Holder<Biome>> HOME = new ThreadLocal<>();
    /** The biome of the site that is being settled on this thread, or none. */
    public static void home(Holder<Biome> b, Isle.Site s) { if (b == null) { HOME.remove(); SITE.remove(); } else { HOME.set(b); SITE.set(s); } }
    /** The biomes a structure may stand in, with that of the site being settled when it suits. */
    public static HolderSet<Biome> biomes(Holder<Structure> h, HolderSet<Biome> own) {
        Holder<Biome> b = HOME.get(); if (b == null || own.contains(b) || !suits(h, b) && !kin(h, b)) return own; List<Holder<Biome>> l = new ArrayList<>(own.stream().toList()); l.add(b); return HolderSet.direct(l);
    }
    /** For the pack report: how much of each refused building's footprint was dry at best, of 49, and its width. */
    /** For the list of oddities: how often the game laid a kind out, and how often we said no, over sea and over islands. */ public static final Map<Structure, int[]> LAID = Boolean.getBoolean("endlessocean.oddities") ? new ConcurrentHashMap<>() : null;
    /** For the list of oddities: how often a kind was tried on a place. */ public static final Map<Structure, Integer> TRIED = Boolean.getBoolean("endlessocean.oddities") ? new ConcurrentHashMap<>() : null;
    public static final Map<Structure, int[]> REFUSED = Boolean.getBoolean("endlessocean.packreport") || Boolean.getBoolean("endlessocean.oddities") ? new ConcurrentHashMap<>() : null;

    private record Pick(StructureSet.StructureSelectionEntry entry, double weight, double share, int spacing, boolean kin) {}
    private static final Map<ResourceKey<Biome>, List<Pick>> PICKS = new ConcurrentHashMap<>();

    /** Buildings that suit a biome in a random order. Those made for few biomes, such as villages and temples, come before the many that stand anywhere. */
    public static List<StructureSet.StructureSelectionEntry> candidates(Atlas a, List<Holder<StructureSet>> sets, Holder<Biome> biome, Isle.Site site, RandomSource r) {
        ResourceKey<Biome> key = biome.unwrapKey().orElse(null); if (key == null) return List.of();
        List<Pick> all = PICKS.computeIfAbsent(key, k -> {
            List<Pick> out = new ArrayList<>();
            for (Holder<StructureSet> h : sets) {
                int spacing = h.value().placement() instanceof RandomSpreadStructurePlacement p ? p.spacing() : h.value().placement() instanceof ConcentricRingsStructurePlacement ? 0 : 32; if (spacing < 8) continue; // shafts and buried chests, which the game sets in every chunk by chance
                List<StructureSet.StructureSelectionEntry> fit = h.value().structures().stream().filter(e -> (suits(e.structure(), biome) || kin(e.structure(), biome)) && land(a, e.structure().value()) && e.structure().value().step() != GenerationStep.Decoration.LOCAL_MODIFICATIONS).toList(); // springs and geysers have their own dense grid and need no building ground
                double sum = fit.stream().mapToInt(StructureSet.StructureSelectionEntry::weight).sum(); for (var e : fit) { boolean kin = !suits(e.structure(), biome); out.add(new Pick(e, rare(e.structure()) * (kin ? .3 : 1), e.weight() / Math.max(1, sum), spacing, kin)); }
            }
            return out;
        });
        // what stands nowhere around yet goes first: the pack has more kinds of buildings than a voyage has places for them, and drawn blindly every third would never be seen
        Map<String, Integer> stand = a.book.standing(site.x(), site.z(), AROUND); boolean lair = Lairs.near(a, site.x(), site.z()), shore = shore(a, site); Isle on = a.isle(site.x(), site.z()); boolean main = a.sea.allSurface() || on != null && a.book.owed(on, null).isEmpty() && main(a, on, site);
        all = all.stream().filter(p -> !(p.kin && need(p.entry.structure(), stand) < 1) && (main || !big(p.entry.structure().value()) && !great(p.entry.structure())) && !(lair && p.entry.structure().is(StructureTags.VILLAGE)) && (shore || kind(p.entry.structure().value()) != Kind.SHORE)).map(p -> new Pick(p.entry, p.weight * need(p.entry.structure(), stand) * (need(p.entry.structure(), stand) == 1 ? 1 : p.share) /* the lot of a set is shared only among repeats: twenty outposts that nobody has seen each count for themselves */ * (narrow(p.entry.structure().value(), site, main && on != null ? on.radius() * .8 : 0) ? .02 : 1) * (main && !a.sea.allSurface() && (great(p.entry.structure()) || big(p.entry.structure().value())) ? need(p.entry.structure(), stand) == 1 ? 12 : 3 : 1), 1, p.spacing, p.kin)).toList();
        if (a.sea.allSurface()) return com.raftime.endlessocean.nether.NetherIsles.rank(a, all.stream().map(Pick::entry).toList(), all.stream().map(Pick::weight).toList(), site, r);
        record Scored(StructureSet.StructureSelectionEntry e, double s) {}
        return all.stream().map(p -> new Scored(p.entry, Math.pow(r.nextDouble(), 1 / (p.weight * Math.pow(p.spacing / 40.0, site.room() >= 40 ? .5 : site.room() >= 24 ? 0 : -.4))))).sorted(Comparator.comparingDouble((Scored q) -> -q.s)).limit(40).map(Scored::e).toList();
    }

    /** How far apart two of a kind should be while others are missing: about what a player sees of a world. */ static final int AROUND = 10000;
    private static double need(Holder<Structure> h, Map<String, Integer> stand) { int n = stand.getOrDefault(h.unwrapKey().map(k -> k.location().toString()).orElse(""), 0); return n == 0 ? 1 : h.is(StructureTags.VILLAGE) && kind(h.value()) == Kind.LAND ? .1 : .01 / n; }
    /** Widths of buildings as they were laid out, so that a small place does not spend its tries on castles. */ private static final Map<Structure, Integer> WIDE = new ConcurrentHashMap<>();
    private static boolean narrow(Structure s, Isle.Site site, double most) { Integer w = WIDE.get(s); return w != null && w / 2 > Math.max(most, site.room() * 1.5 + 6); }
    /** Wider than this it is a village or a castle, and an island carries one of those at most: on its widest place. */ private static final int BIG = 64;
    private static final ThreadLocal<Isle.Site> SITE = new ThreadLocal<>();
    static boolean big(Structure s) { return WIDE.getOrDefault(s, 0) >= BIG && !wilden(s); }
    private static boolean main(Atlas a, Isle i, Isle.Site s) { if (s == null || Lairs.sort(a, i) != null || a.book.den(i) != null) return false; Isle.Site best = null; for (Isle.Site q : i.sites(a)) if (best == null || q.room() > best.room()) best = q; return s.equals(best); }
    /** Whether a building would stand on what is drawn there: houses, walls and paths of ours. A corner of one piece in ten is forgiven. */
    private static boolean covers(Atlas a, Isle i, StructureStart s) {
        com.raftime.endlessocean.isles.build.Baked d = i.baked(); if (d == null) return false; int all = 0, on = 0; for (net.minecraft.world.level.levelgen.structure.StructurePiece p : s.getPieces()) { BoundingBox b = real(s.getStructure(), p.getBoundingBox()); boolean busy = false; int nx = Math.max(2, b.getXSpan() / 6), nz = Math.max(2, b.getZSpan() / 6); for (int x = 0; !busy && x <= nx; x++) for (int z = 0; z <= nz; z++) { int c = d.col(b.minX() + (b.maxX() - b.minX()) * x / nx - i.x, b.minZ() + (b.maxZ() - b.minZ()) * z / nz - i.z); if (c >= 0 && d.busy(c)) { busy = true; break; } } all++; if (busy) on++; }
        return on * 10 > all;
    }
    /** Whether the sea is close enough for a lighthouse or a beach bar. */
    private static boolean shore(Atlas a, Isle.Site s) { if (a.sea.allSurface()) return true; for (int d = 24; d <= 72; d += 16) for (int i = 0; i < 8; i++) if (a.ground(s.x() + (int) (d * Math.cos(i * .7854)), s.z() + (int) (d * Math.sin(i * .7854))) < a.sea.level() - 1) return true; return false; }

    /** What we take a structure for, in one word, for the list of oddities. */
    public static String kindName(Atlas a, Structure s) { return kind(a, s).name(); }

    /** Whether a structure is offered to the flat places of islands. */
    public static boolean land(Atlas a, Structure s) { Kind k = kind(a, s); return k == Kind.LAND || k == Kind.SHORE || k == Kind.DIG; }

    /** Whether the game also sets a structure by its own spacing, outside our sites: everything that is not meant for dry ground. */
    static boolean spread(Atlas a, Structure s) { Kind k = kind(a, s); return k != Kind.LAND && k != Kind.SHORE; }

    /** Biome rules are waived while a promised building is settled (see Gazetteer). */
    private static final ThreadLocal<Boolean> ANYWHERE = new ThreadLocal<>();
    public static boolean anywhere() { return ANYWHERE.get() != null; }
    public static void anywhere(boolean on) { if (on) ANYWHERE.set(true); else { ANYWHERE.remove(); CAREFUL.remove(); } }
    /** Promised, but not at any price: a dungeon of Cataclysm still keeps off our houses. */
    private static final ThreadLocal<Boolean> CAREFUL = new ThreadLocal<>();
    public static void anywhere(Holder<Structure> h) { anywhere(true); if (dungeon(h)) CAREFUL.set(true); }

    /** Searches of the game itself look at thousands of places on the server thread. Until when the current one may go on; 0 = none runs. Only that thread uses it. */
    private static long until; public static void searching(boolean on) { until = on ? System.nanoTime() + 40_000_000L : 0; }
    /** Whether laying out a structure can be skipped: a land building asked for from the server thread where the chart shows no island or one that is not drawn yet, or a search that has run too long. */
    public static boolean hopeless(RandomState r, Structure s, ChunkPos p) {
        Atlas a = of(r); if (a == null || !a.serving()) return false; if (until != 0 && System.nanoTime() > until) return true; Kind k = kind(a, s); if (k != Kind.LAND && k != Kind.SHORE) return false;
        int x = p.getMiddleBlockX(), z = p.getMiddleBlockZ(); for (Isle i : a.near(x, z, 960)) if (Math.max(Math.abs(i.x - x), Math.abs(i.z - z)) < i.radius() * 1.1 + 48) return i.drawn() && i.peek() == null; return true; // on an island that is not drawn yet the answer would have to wait for it
    }
}
