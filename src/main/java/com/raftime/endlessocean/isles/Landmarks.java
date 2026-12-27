package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.build.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.placement.*;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import static com.raftime.endlessocean.isles.Noise.mix;

/**
 * Wells, obelisks, arches and other small landmarks which the game scatters as features over deserts and swamps, one to hundreds of chunks. Our deserts and swamps are single islands of a few
 * dozen chunks, so by that measure nearly none would ever be met. Every island of such a country gets one to three of them on ground nobody else wants, those first that stand nowhere around.
 */
public final class Landmarks {
    private Landmarks() {}
    /** family = the id without number and size: twenty swamp arches are one kind to a player. */
    private record Kind(String id, String family, PlacedFeature feature, List<Holder<Biome>> home) {}
    private record All(ChunkGenerator of, List<Kind> kinds) {}
    private static volatile All all;
    /** For tests: blocks each landmark changed where it was set. */ public static final Map<String, Integer> SET = Boolean.getBoolean("endlessocean.oddities") ? new ConcurrentHashMap<>() : null;
    private static final int AROUND = 10000, ROOM = 9;

    private static List<Kind> kinds(WorldGenLevel l, ChunkGenerator gen) {
        All k = all; if (k != null && k.of == gen) return k.kinds; Map<PlacedFeature, List<Holder<Biome>>> home = new IdentityHashMap<>(); int step = GenerationStep.Decoration.SURFACE_STRUCTURES.ordinal();
        for (Holder<Biome> b : gen.getBiomeSource().possibleBiomes()) { var f = gen.getBiomeGenerationSettings(b).features(); if (f.size() > step) for (Holder<PlacedFeature> p : f.get(step)) home.computeIfAbsent(p.value(), q -> new ArrayList<>()).add(b); }
        Registry<PlacedFeature> reg = l.registryAccess().registryOrThrow(Registries.PLACED_FEATURE); List<Kind> out = new ArrayList<>();
        home.forEach((p, h) -> { ResourceLocation id = reg.getKey(p); if (id == null || h.size() > 4 || h.stream().anyMatch(b -> b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_RIVER)) || id.getNamespace().equals("minecraft") && !id.getPath().equals("desert_well")) return; out.add(new Kind(id.toString(), id.toString().replaceAll("(_\\d+|_(sm|md|lg|rare|ruined|creeper))+$", ""), p, List.copyOf(h))); });
        out.sort(Comparator.comparing(Kind::id)); all = new All(gen, List.copyOf(out)); return out;
    }

    /** Middles of chunks on an island with level, empty ground. */
    public static List<BlockPos> spots(Atlas a, Isle i) {
        List<BlockPos> l = i.marks; if (l != null) return l; if (a.sea.allSurface() || i == a.start() || i == a.temple() || !i.drawn() || i.trial() || i.plan().peopled() || i.plan().no() == Layouts.MARKET || a.haven(i)) return i.marks = List.of();
        Baked b = i.baked(); if (b == null) return List.of(); int want = i.radius() < 70 ? 1 : i.radius() < 150 ? 2 : 3, n = (int) (i.radius() / 16) + 1; List<int[]> at = new ArrayList<>(); for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) at.add(new int[]{((i.x >> 4) + x) * 16 + 8, ((i.z >> 4) + z) * 16 + 8}); Collections.shuffle(at, new Random(mix(i.seed, 71, 1)));
        List<BlockPos> out = new ArrayList<>(); List<Isle.Place> keep = i.places().stream().filter(p -> !p.kind().equals(Anchor.SITE)).toList(); boolean den = Lairs.sort(a, i) != null || a.book.den(i) != null; if (den) want = 0; // a den has the island to itself
        for (int[] c : at) { if (out.size() >= want) break; int x = c[0], z = c[1]; if (i.sites(a).stream().anyMatch(s -> Math.hypot(s.x() - x, s.z() - z) < s.room() + 18) || keep.stream().anyMatch(p -> Math.hypot(p.pos().getX() - x, p.pos().getZ() - z) < ROOM + 8) || out.stream().anyMatch(o -> Math.hypot(o.getX() - x, o.getZ() - z) < 48)) continue;
            double lo = 1e9, hi = -1e9; boolean ok = true; for (int p = -ROOM; ok && p <= ROOM; p += 3) for (int q = -ROOM; q <= ROOM; q += 3) { int k = b.col(x + p - i.x, z + q - i.z); double g = a.ground(x + p, z + q) - a.sea.level(); if (k < 0 || g < 1 || b.busy(k) || b.low(k) < b.top(k)) { ok = false; break; } lo = Math.min(lo, g); hi = Math.max(hi, g); }
            if (ok && hi - lo <= 4) out.add(new BlockPos(x, (int) a.ground(x, z), z)); }
        return i.marks = List.copyOf(out);
    }

    /** After a chunk has its trees and buildings: the landmark whose place is its middle. */
    public static void place(WorldGenLevel l, ChunkAccess c, ChunkGenerator gen) {
        Atlas a = Isles.of(l.getLevel()); if (a == null || a.sea.allSurface()) return; int x = c.getPos().getMinBlockX() + 8, z = c.getPos().getMinBlockZ() + 8; Isle i = a.isle(x, z); if (i == null || a.serving() && i.peek() == null) return; BlockPos at = null; for (BlockPos p : spots(a, i)) if (p.getX() == x && p.getZ() == z) at = p; if (at == null) return;
        Holder<Biome> b = l.getBiome(at); List<Kind> fit = kinds(l, gen).stream().filter(k -> Isles.alike(k.home, b)).toList(); if (fit.isEmpty()) return; Map<String, Integer> stand = a.book.marks(x, z, AROUND), family = new HashMap<>(); for (Kind k : fit) family.merge(k.family, stand.getOrDefault(k.id, 0), Integer::sum);
        RandomSource r = RandomSource.create(mix(i.seed + 72, x, z)); Map<Kind, Double> lot = new HashMap<>(); for (Kind k : fit) lot.put(k, r.nextDouble());
        for (Kind k : fit.stream().sorted(Comparator.comparingInt((Kind q) -> family.get(q.family)).thenComparingInt(q -> stand.getOrDefault(q.id, 0)).thenComparingDouble(lot::get)).limit(6).toList()) {
            List<PlacementModifier> rest = k.feature.placement().stream().filter(m -> !(m instanceof RarityFilter) && !(m instanceof InSquarePlacement) && !(m instanceof BiomeFilter)).toList(); int[] was = SET == null ? null : look(l, at);
            try { if (new PlacedFeature(k.feature.feature(), rest).place(l, gen, r, at)) { a.book.mark(at, k.id); if (was != null) { int[] now = look(l, at); int n = 0; for (int q = 0; q < now.length; q++) if (now[q] != was[q]) n++; SET.merge(k.id, n, Math::max); } return; } }
            catch (RuntimeException e) { Isles.LOG.warn("[Isles] landmark {} at {} failed: {}", k.id, at, e.toString()); }
        }
    }
    private static int[] look(WorldGenLevel l, BlockPos p) { int[] s = new int[17 * 17 * 32]; int n = 0; for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) for (int y = -8; y < 24; y++) s[n++] = System.identityHashCode(l.getBlockState(p.offset(x, y, z))); return s; }
    /** For tests: every landmark that may be set, by id. */
    public static Set<String> ids(WorldGenLevel l, ChunkGenerator gen) { return kinds(l, gen).stream().map(Kind::id).collect(Collectors.toCollection(TreeSet::new)); }
    public static String family(String id) { All k = all; return k == null ? id : k.kinds.stream().filter(q -> q.id.equals(id)).map(Kind::family).findFirst().orElse(id); }
}
