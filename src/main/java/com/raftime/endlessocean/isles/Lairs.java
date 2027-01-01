package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.isles.build.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.*;
import java.util.function.*;
import static com.raftime.endlessocean.isles.Noise.mix;

/**
 * Dens of Ice and Fire on a few large, remote islands. The pack keeps them all in The Other and nothing here changes that: its biome lists stay as they are, and we lay the
 * buildings out ourselves. Whether an island is a lair, and of which sort, follows from the chart; the climate of its ground then decides between fire, ice and lightning.
 * Never on an island with a village, a trial, the market, the start or the End temple, never near a neighbour's village, and never on an island somebody saw before this version.
 */
public final class Lairs {
    private Lairs() {}
    private static final String MOD = "iceandfire:";
    /** Large and huge islands for each that may be a lair, 3,200 to 10,000 blocks out. Measured by the test "dens as rare as they should be": it grows with every large design that has a village. */ private static final double OUT_OF = 6.35;
    /** What the ground must be like. */
    enum Ground { /** Level and empty. */ LAND, /** Level, with the sea in sight. */ COAST, /** Shallow water off the shore. */ SHOAL, /** Anything dry: it lies deep below. */ BELOW }
    /** The six dragon places are one sort. */
    enum Sort {
        DRAGON(true), HYDRA(true), CYCLOPS(true), GORGON(true), SIREN(true), MAUSOLEUM(true), PIXIE(false), GRAVEYARD(false);
        final boolean dangerous; Sort(boolean d) { dangerous = d; }
        /** Chance for an island that may be a lair. The settings count among all large and huge islands, two thirds of which have villages or are otherwise out of the question. */
        double chance() { int n = (this == DRAGON ? EOConfig.LAIR_DRAGONS : dangerous ? EOConfig.LAIR_DANGERS : EOConfig.LAIR_MILD).get(); return n == 0 ? 0 : OUT_OF / n / (this == DRAGON ? 1 : dangerous ? 5 : 2); }
    }
    enum Den {
        FIRE_ROOST("fire_dragon_roost", Sort.DRAGON, Ground.LAND, 24, b -> !cold(b) && !damp(b)), FIRE_CAVE("fire_dragon_cave", Sort.DRAGON, Ground.BELOW, 48, b -> !cold(b) && !damp(b)),
        ICE_ROOST("ice_dragon_roost", Sort.DRAGON, Ground.LAND, 24, Lairs::cold), ICE_CAVE("ice_dragon_cave", Sort.DRAGON, Ground.BELOW, 48, Lairs::cold),
        STORM_ROOST("lightning_dragon_roost", Sort.DRAGON, Ground.LAND, 24, b -> damp(b) || b.is(BiomeTags.IS_SAVANNA) || b.is(BiomeTags.IS_BADLANDS)), STORM_CAVE("lightning_dragon_cave", Sort.DRAGON, Ground.BELOW, 48, b -> damp(b) || b.is(BiomeTags.IS_SAVANNA) || b.is(BiomeTags.IS_BADLANDS)),
        HYDRA("hydra_cave", Sort.HYDRA, Ground.LAND, 18, Lairs::damp), CYCLOPS("cyclops_cave", Sort.CYCLOPS, Ground.COAST, 24, b -> !cold(b)), GORGON("gorgon_temple", Sort.GORGON, Ground.COAST, 30, b -> !cold(b)), SIREN("siren_island", Sort.SIREN, Ground.SHOAL, 14, b -> !cold(b)),
        MAUSOLEUM("mausoleum", Sort.MAUSOLEUM, Ground.LAND, 30, Lairs::cold), PIXIE("pixie_village", Sort.PIXIE, Ground.LAND, 16, b -> !cold(b) && (b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_JUNGLE) || b.is(BiomeTags.IS_TAIGA) || b.is(Biomes.MUSHROOM_FIELDS) || b.is(Biomes.MEADOW) || b.is(Biomes.CHERRY_GROVE) || path(b).contains("forest") || path(b).contains("grove") || path(b).contains("wood"))),
        GRAVEYARD("graveyard", Sort.GRAVEYARD, Ground.LAND, 24, b -> !b.is(Biomes.MUSHROOM_FIELDS));
        final String id; final Sort sort; final Ground ground; final int r; final Predicate<Holder<Biome>> likes;
        Den(String i, Sort s, Ground g, int r, Predicate<Holder<Biome>> l) { id = MOD + i; sort = s; ground = g; this.r = r; likes = l; }
    }
    private static String path(Holder<Biome> b) { return b.unwrapKey().map(k -> k.location().getPath()).orElse(""); }
    private static boolean cold(Holder<Biome> b) { return b.value().getBaseTemperature() < .15f; }
    private static boolean damp(Holder<Biome> b) { return !cold(b) && (b.is(BiomeTags.IS_JUNGLE) || b.is(Biomes.SWAMP) || b.is(Biomes.MANGROVE_SWAMP) || path(b).matches(".*(swamp|marsh|bayou|bog|fen|mangrove|jungle|rainforest|wetland).*")); }

    private static final Isle.Den NONE = new Isle.Den("", 0, 0, 0, false);
    /** Kept from the villages of other islands, shore to den. */ private static final int PEOPLE = 600;
    /** The start island is about this wide, and people spawn anywhere on it. */ private static final int HOME = 200;

    public static List<String> ids() { return Arrays.stream(Den.values()).map(d -> d.id).toList(); }
    public static boolean dangerous(String id) { return Arrays.stream(Den.values()).anyMatch(d -> d.id.equals(id) && d.sort.dangerous); }
    static Sort sortOf(String id) { for (Den d : Den.values()) if (d.id.equals(id)) return d.sort; return null; }
    public static double from(boolean dangerous) { return (dangerous ? EOConfig.LAIRS_FROM : EOConfig.LAIRS_MILD_FROM).get(); }
    private static double roll(Isle i, int stream) { return (mix(i.seed + stream, i.x, i.z) >>> 11) * 0x1.0p-53; }

    /** Whether an island could be a lair at all: what the chart alone can tell, the same for ever. */
    public static boolean fit(Atlas a, Isle i) { return !a.sea.allSurface() && a.seen != null && i != a.start() && i != a.temple() && (i.group() == 2 || i.group() == 3) && i.drawn() && !i.trial() && !i.plan().peopled() && i.plan().no() != Layouts.MARKET && !a.haven(i) && !a.book.bound(i) && !a.seen.contains(i.id()); }
    /** What lives on an island that has been made, or "". */
    public static String lives(Atlas a, Isle i) { Isle.Den d = i.den; String b = a.book.den(i); return d != null && !d.id().isEmpty() ? d.id() : b == null ? "" : b; }
    /** The sort of den the chart gives an island, or null. */
    static Sort sort(Atlas a, Isle i) {
        if (i.place.group != 2 && i.place.group != 3) return null; Gazetteer.Spot laid = a.book.lairOf(i); if (laid != null) return sortOf(laid.what()); /* what stands stays, whatever the lots of a later version say */ double p = roll(i, 61);
        for (Sort s : Sort.values()) if ((p -= s.chance()) < 0) return Math.hypot(i.x, i.z) + i.radius() >= from(s.dangerous) + HOME && fit(a, i) ? s : null; return null; // the lot first: whether an island fits asks for its layout and that of its neighbours
    }
    /** Whether a village here would have a den for a neighbour. */
    static boolean near(Atlas a, int x, int z) { if (a.sea.allSurface()) return false; for (Isle i : a.near(x, z, PEOPLE + 700)) if (Math.hypot(i.x - x, i.z - z) - i.radius() < PEOPLE && (sort(a, i) != null || a.book.den(i) != null)) return true; return false; }

    /** The den of an island and where it goes; draws the island if need be. Found once and kept with the island. */
    static Isle.Den seat(Atlas a, Isle i, Climate2 climate) {
        Isle.Den s = i.den; if (s != null) return s; Gazetteer.Spot laid = a.book.lairOf(i); if (laid != null) for (Den d : Den.values()) if (d.id.equals(laid.what())) return i.den = new Isle.Den(d.id, laid.x(), laid.z(), d.r, d.ground == Ground.BELOW); String told = a.book.den(i); Sort sort = told == null ? sort(a, i) : null; if (told == null && sort == null) return i.den = NONE;
        List<Den> dens = new ArrayList<>(); for (Den d : Den.values()) if (told != null ? d.id.equals(told) : d.sort == sort) dens.add(d);
        // where the climate will not have the sort that was drawn, one that is as harmless or as dangerous takes its place
        if (told == null) { List<Den> rest = new ArrayList<>(); for (Den d : Den.values()) if (d.sort != sort && d.sort.dangerous == sort.dangerous) rest.add(d); Collections.shuffle(dens, new Random(mix(i.seed, 63, 1))); Collections.shuffle(rest, new Random(mix(i.seed, 63, 2))); dens.addAll(rest); }
        for (Den d : dens) { s = search(a, i, d, told != null, climate); if (s != null) return i.den = s; } return i.den = NONE;
    }
    /** The den of an island, drawing it if need be; null when it has none. Not for the server thread. */
    public static Isle.Den of(net.minecraft.server.level.ServerLevel l, Isle i) { Atlas a = Isles.of(l); var cs = l.getChunkSource(); BiomeSource bs = cs.getGenerator().getBiomeSource(); if (a == null || a.seen == null) return null; Isle.Den d = seat(a, i, (x, y, z) -> bs.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z), cs.randomState().sampler())); return d.id().isEmpty() ? null : d; }
    /** For counting on charts without a save: nobody has seen any island of theirs. Returns "" or "dragon", "danger" or "mild". */
    public static String chart(Atlas a, Isle i) { if (a.seen == null) a.seen = Set.of(); Sort s = sort(a, i); return s == null ? "" : s == Sort.DRAGON ? "dragon" : s.dangerous ? "danger" : "mild"; }
    /** The biome at a column. */
    @FunctionalInterface interface Climate2 { Holder<Biome> at(int x, int y, int z); }

    private static Isle.Den search(Atlas a, Isle i, Den d, boolean anyClimate, Climate2 climate) {
        int n = (int) ((i.radius() + (d.ground == Ground.SHOAL ? 80 : 0)) / 16); List<int[]> at = new ArrayList<>(); int ox = i.x >> 4, oz = i.z >> 4; for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) at.add(new int[]{ox + x, oz + z}); Collections.shuffle(at, new Random(mix(i.seed, 64, d.ordinal())));
        Baked b = i.baked(); if (b == null) return null; List<Isle.Place> keep = i.places().stream().filter(p -> p.kind().equals(Anchor.LANDING) || p.kind().equals(Anchor.MOORING) || p.kind().equals(Anchor.SPAWN)).toList(); double from = from(d.sort.dangerous) + HOME; List<Isle> folk = a.near(i.x, i.z, 2600).stream().filter(q -> q != i && (q.plan().peopled() || a.haven(q))).toList();
        for (int[] c : at) {
            int x = c[0] * 16 + 7, z = c[1] * 16 + 7; if (Math.hypot(x, z) < from) continue; if (d.ground != Ground.BELOW && keep.stream().anyMatch(p -> Math.hypot(p.pos().getX() - x, p.pos().getZ() - z) < d.r + 36)) continue; if (folk.stream().anyMatch(q -> Math.hypot(q.x - x, q.z - z) - q.radius() < PEOPLE)) continue;
            if (ground(a, i, b, d, x, z) && (anyClimate || d.likes.test(climate.at(x, (int) Math.max(a.sea.level(), a.ground(x, z)), z)))) return new Isle.Den(d.id, x, z, d.r, d.ground == Ground.BELOW);
        }
        return null;
    }
    private static boolean ground(Atlas a, Isle i, Baked b, Den d, int x, int z) {
        int sea = a.sea.level(); double lo = 1e9, hi = -1e9; for (int p = -d.r; p <= d.r; p += 6) for (int q = -d.r; q <= d.r; q += 6) {
            if (p * p + q * q > d.r * d.r + 9) continue; int c = b.col(x + p - i.x, z + q - i.z); double g = a.ground(x + p, z + q) - sea;
            if (d.ground == Ground.SHOAL) { if (g > -4 || g < -26 || c >= 0 && (b.busy(c) || b.lane(c))) return false; continue; }
            if (g < 1 || c < 0) return false; if (d.ground == Ground.BELOW) { if (b.low(c) - b.sea < -10) return false; continue; } if (b.busy(c) || b.low(c) < b.top(c)) return false; lo = Math.min(lo, g); hi = Math.max(hi, g);
        }
        if (d.ground == Ground.BELOW) return true; if (d.ground != Ground.SHOAL && hi - lo > 18) return false; if (d.ground == Ground.LAND) return true;
        for (int k = 0; k < 16; k++) { int q = d.ground == Ground.SHOAL ? 56 : 80; double g = a.ground(x + (int) (q * Math.cos(k * .3927)), z + (int) (q * Math.sin(k * .3927))) - sea; if (d.ground == Ground.SHOAL ? g > 0 : g < -1) return true; } return false;
    }

    /** The den whose ground a place lies in, so that no other building goes there; null when there is none. */
    public static boolean taken(Isle.Den s, int x, int z, int room) { return !s.id().isEmpty() && !s.below() && Math.hypot(s.x() - x, s.z() - z) < s.r() + room + 12; }

    /** Called when the structures of a chunk have been laid out: adds the den whose middle lies in it. The mod's own chances (one in two or five for a place) are drawn again until it says yes. */
    public static Isle.Den settle(RegistryAccess reg, ChunkGeneratorStructureState state, StructureManager m, ChunkAccess c, StructureTemplateManager t, ChunkGenerator gen, BiomeSource biomes, Atlas a) {
        ChunkPos p = c.getPos(); int x = p.getMiddleBlockX(), z = p.getMiddleBlockZ(); Isle i = null; if (a.sea.allSurface() || a.seen == null) return NONE; for (Isle q : a.near(x, z, 900)) if ((sort(a, q) != null || a.book.den(q) != null) && Math.max(Math.abs(q.x - x), Math.abs(q.z - z)) < q.radius() + 110) i = q; if (i == null || a.serving() && i.peek() == null) return NONE;
        RandomState r = state.randomState(); Isle.Den s = seat(a, i, (bx, by, bz) -> biomes.getNoiseBiome(QuartPos.fromBlock(bx), QuartPos.fromBlock(by), QuartPos.fromBlock(bz), r.sampler())); if (s.id().isEmpty() || s.x() >> 4 != p.x || s.z() >> 4 != p.z) return s;
        Holder<Structure> h = reg.registryOrThrow(Registries.STRUCTURE).getHolder(ResourceLocation.parse(s.id())).orElse(null); if (h == null || h.value().biomes().size() == 0) return NONE;
        BiomeSource own = new FixedBiomeSource(h.value().biomes().get(0)); // the graveyard looks for the biomes of its home before it is laid out
        for (int k = 0; k < 24; k++) { StructureStart st = h.value().generate(reg, gen, own, r, t, state.getLevelSeed() + k * 7919L, p, 0, c, b -> true); if (!st.isValid()) continue; int y = st.getBoundingBox().minY(); m.setStartForStructure(SectionPos.bottomOf(c), h.value(), st, c); a.book.lair(i, s, y); return s; }
        Isles.LOG.warn("[Isles] {} could not be laid out at {} {}", s.id(), s.x(), s.z()); return s;
    }
}
