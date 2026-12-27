package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.*;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Counts what world generation builds while it builds it: every feature and structure, its blocks, and the blocks somebody refused it. Fed by mixin/census, read by OddityTest. */
public final class Tally {
    private Tally() {}
    /** One thing in one dimension. where: 0 on islands (or anywhere in a world without a chart), 1 on open sea. */
    public static final class Row {
        public final long[] calls = new long[2], made = new long[2]; public long blocks, refused; public final Map<String, Integer> of = new HashMap<>(), beings = new TreeMap<>(); public final List<Trace> traces = new ArrayList<>(); public final Map<String, Integer> biomes = new HashMap<>();
    }
    /** Where something was built, with some of its blocks, so that one can look later whether it still stands. */
    public static final class Trace { public final BlockPos at; public final List<BlockPos> pos = new ArrayList<>(); public final List<BlockState> state = new ArrayList<>(); public int blocks, refused, seen; public BoundingBox box; public final Map<String, Integer> beings = new TreeMap<>(); Trace(BlockPos p) { at = p; } }
    public static final class Work { Object what; ServerLevel l; BlockPos at; Work outer; Trace t; BoundingBox box; long start; final Map<String, Integer> of = new HashMap<>(), beings = new TreeMap<>(); final Random r = new Random(5); }

    /** Features and structures by dimension. Structures of the truth part also by the chunk they start in. */
    /** Square blocks of the last survey. */ public static volatile double area;
    public static final Map<ServerLevel, Map<Object, Row>> ROWS = new ConcurrentHashMap<>(); public static final Map<String, Trace> STARTS = new ConcurrentHashMap<>(); public static final Map<ServerLevel, long[]> CHUNKS = new ConcurrentHashMap<>(); public static final Map<ServerLevel, Map<String, Integer>> BIOMES = new ConcurrentHashMap<>();
    /** Only a sample taken without looking counts toward the rates; chunks made to look at a known building do not. */
    public static volatile boolean sampling, tracing; private static final ThreadLocal<Work> NOW = new ThreadLocal<>();

    static int where(ServerLevel l, int x, int z) { Atlas a = Isles.of(l); if (a == null) return 0; for (Isle i : a.near(x, z, 900)) if (Math.hypot(i.x - x, i.z - z) < i.radius() * 1.15) return 0; return 1; }
    private static ServerLevel level(WorldGenLevel l) { return l.getLevel(); }
    public static void chunk(WorldGenLevel g, ChunkAccess c) {
        if (!sampling) return; ServerLevel l = level(g); int x = c.getPos().getMiddleBlockX(), z = c.getPos().getMiddleBlockZ(); long[] n = CHUNKS.computeIfAbsent(l, k -> new long[2]); int w = where(l, x, z); synchronized (n) { n[w]++; }
        String b = g.getBiome(new BlockPos(x, c.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, 8, 8), z)).unwrapKey().map(k -> k.location().toString()).orElse("?"); BIOMES.computeIfAbsent(l, k -> new ConcurrentHashMap<>()).merge(b, 1, Integer::sum);
    }
    public static Work begin(Object feature, WorldGenLevel g, BlockPos p) { if (!sampling) return null; Work w = new Work(); w.what = feature; w.l = level(g); w.at = p.immutable(); w.t = new Trace(w.at); w.outer = NOW.get(); NOW.set(w); return w; }
    public static Work begin(StructureStart s, WorldGenLevel g) {
        if (!sampling && !tracing) return null; Work w = new Work(); w.what = s.getStructure(); w.l = level(g); w.at = s.getChunkPos().getWorldPosition(); w.box = s.getBoundingBox(); w.start = s.getChunkPos().toLong(); w.outer = NOW.get(); w.t = new Trace(w.at); NOW.set(w); return w;
    }
    public static void block(BlockPos p, BlockState s, boolean ok) {
        Work w = NOW.get(); if (w == null) return; if (!ok) { w.t.refused++; return; } w.t.blocks++; if (s.isAir()) return; w.of.merge(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(), 1, Integer::sum); int keep = w.box != null ? 60 : 8, n = ++w.t.seen, k = n <= keep ? n - 1 : w.r.nextInt(n); if (k >= keep) return;
        if (k < w.t.pos.size()) { w.t.pos.set(k, p.immutable()); w.t.state.set(k, s); } else { w.t.pos.add(p.immutable()); w.t.state.add(s); }
    }
    public static void entity(Entity e) { Work w = NOW.get(); if (w != null) w.beings.merge(EntityType.getKey(e.getType()).toString(), 1, Integer::sum); }
    public static void end(Work w, boolean ok) {
        if (w == null) return; NOW.set(w.outer);
        if (w.box != null) { String k = w.l.dimension().location() + "|" + w.start + "|" + System.identityHashCode(w.what); Trace t = STARTS.computeIfAbsent(k, q -> new Trace(w.at)); boolean first; synchronized (t) { first = t.blocks == 0 && w.t.blocks > 0; t.box = w.box; t.blocks += w.t.blocks; t.refused += w.t.refused; t.pos.addAll(w.t.pos); t.state.addAll(w.t.state); w.beings.forEach((q, n) -> t.beings.merge(q, n, Integer::sum)); } if (sampling) add(w, first, null); return; }
        // a tree or a stone that wrote nothing is nothing, whatever the feature says; ores write past the region and are taken at their word
        add(w, ok, w.t);
    }
    private static void add(Work w, boolean made, Trace t) {
        Row r = ROWS.computeIfAbsent(w.l, k -> new ConcurrentHashMap<>()).computeIfAbsent(w.what, k -> new Row()); int q = where(w.l, w.at.getX() + 8, w.at.getZ() + 8); synchronized (r) {
            r.calls[q]++; if (made) { r.made[q]++; if (t != null && t.blocks > 0 && r.traces.size() < 40) r.traces.add(t); } r.blocks += w.t.blocks; r.refused += w.t.refused; w.of.forEach((k, n) -> r.of.merge(k, n, Integer::sum)); w.beings.forEach((k, n) -> r.beings.merge(k, n, Integer::sum)); }
    }
}
