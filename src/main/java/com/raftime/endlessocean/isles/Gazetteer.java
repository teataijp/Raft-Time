package com.raftime.endlessocean.isles;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.*;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The book of what stands on which island. A thread of its own draws the islands around the players one by one and lays their buildings out, with no terrain and no
 * waiting, so that /locate, maps and other mods get their answer from the book within a few milliseconds. Kept with the save.
 * Asked for a building nobody has written down yet, it names a suitable island nobody has drawn, and promises: that island then gets the building.
 */
public final class Gazetteer {
    /** what = id of the structure, or empty when nothing could stand there. */
    public record Spot(int x, int y, int z, String what) {}
    private static final class Page { final Map<Long, Spot> spots = new ConcurrentHashMap<>(); volatile boolean whole; }
    private static final int REACH = 5700; private static final long BUDGET = 30_000_000L;
    private static final ExecutorService SCRIBE = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "Endless Ocean gazetteer"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY); return t; });

    private final Atlas a; private final Map<String, Page> pages = new ConcurrentHashMap<>(); private final Map<String, String> promised = new ConcurrentHashMap<>(); private final Map<String, String> dens = new ConcurrentHashMap<>(); private final Set<Long> chests = ConcurrentHashMap.newKeySet(); private final Map<Long, Spot> marks = new ConcurrentHashMap<>(); private final Map<String, Spot> lairs = new ConcurrentHashMap<>(); private final Set<Long> given = ConcurrentHashMap.newKeySet(); private final AtomicBoolean busy = new AtomicBoolean(); private volatile Path file;
    Gazetteer(Atlas a) { this.a = a; }
    private static long key(int x, int z) { return ChunkPos.asLong(x, z); }

    // ------------------------------------------------------------ writing
    /** Whether a building is promised to an island. */ boolean bound(Isle i) { return promised.containsKey(i.id()); }
    /** The den promised to an island because somebody asked the way to one, or null. */
    String den(Isle i) { return dens.get(i.id()); }
    void lair(Isle i, Isle.Den s, int y) { if (lairs.put(i.id(), new Spot(s.x(), y, s.z(), s.id())) == null) SCRIBE.execute(this::save); }
    /** Whether any place of an island was written down: for tests. */ public boolean touched(Isle i) { return pages.containsKey(i.id()); }
    void mark(BlockPos p, String what) { marks.put(key(p.getX(), p.getZ()), new Spot(p.getX(), p.getY(), p.getZ(), what)); }
    /** How many of each landmark stand within reach. */ Map<String, Integer> marks(int x, int z, int reach) { Map<String, Integer> n = new HashMap<>(); for (Spot s : marks.values()) if (Math.hypot(s.x - x, s.z - z) <= reach) n.merge(s.what, 1, Integer::sum); return n; }
    public Collection<Spot> marks() { return List.copyOf(marks.values()); }
    /** The den that was laid out on an island, or null. */ Spot lairOf(Isle i) { return lairs.get(i.id()); }
    /** Dens laid out so far. */ public Collection<Spot> lairs() { return List.copyOf(lairs.values()); }
    /** Called whenever a site's chunk has been laid out, by the game or by a survey. */
    public void note(Isle i, Isle.Site s, int y, String what) { pages.computeIfAbsent(i.id(), k -> new Page()).spots.put(key(s.x(), s.z()), new Spot(s.x(), y, s.z(), what)); }
    /** The building promised for an island, unless it stands at another of its sites already; empty = none. The site that has it is told again, so a chunk always gets what its survey wrote down. */
    public String owed(Isle i, Isle.Site at) { String w = promised.get(i.id()); if (w == null || light.contains(i.id()) && (free.contains(i.id()) || at != null && !Isles.main(a, i, at))) return ""; Page p = pages.get(i.id()); if (p != null) for (Spot s : p.spots.values()) if (s.what.equals(w) && (at == null || s.x != at.x() || s.z != at.z())) return ""; return w; }

    /** What a survey wrote down for a place, or null: the choice among buildings looks at what stands around by then, so it is made once. */
    public String told(Isle i, Isle.Site at) { Page p = pages.get(i.id()); Spot s = p == null ? null : p.spots.get(key(at.x(), at.z())); return s == null ? null : s.what; }
    /** How many of each building stand on places within reach. */
    Map<String, Integer> standing(int x, int z, int reach) { Map<String, Integer> n = new HashMap<>(); for (Page p : pages.values()) for (Spot s : p.spots.values()) if (!s.what.isEmpty() && Math.abs(s.x - x) <= reach && Math.abs(s.z - z) <= reach && Math.hypot(s.x - x, s.z - z) <= reach) n.merge(s.what, 1, Integer::sum); return n; }

    /** For the measurement of what this thread costs: works without a pause, as it used to. */ private static final boolean ALWAYS = Boolean.getBoolean("endlessocean.gazetteer.always");
    private List<BlockPos> before = List.of(); private volatile long rested = System.nanoTime();
    /** One island per call at most, promised ones first, then those nearest to a player. */
    void survey(ServerLevel l, List<BlockPos> around) {
        // drawing islands takes a processor for itself. While somebody travels it is needed for the chunks in front of them, and in between the thread rests three times as long as it works
        boolean travels = false; for (BlockPos b : around) { boolean near = false; for (BlockPos o : before) near |= far(b, o) < 30; travels |= !near; } before = List.copyOf(around);
        if (around.isEmpty() || !ALWAYS && (travels || System.nanoTime() < rested) || busy.get() || l.getServer().getCurrentSmoothedTickTime() > 35) return; Isle next = null; double best = 1e18; for (BlockPos b : around) if (order(l, b) != null) break;
        for (BlockPos b : around) for (Isle i : a.near(b.getX(), b.getZ(), REACH)) { if (i == a.start() || i == a.temple()) continue; Page p = pages.get(i.id()); if (p != null && p.whole) continue; double d = Math.hypot(i.x - b.getX(), i.z - b.getZ()) - (promised.containsKey(i.id()) ? 1e6 : 0); if (d < best) { best = d; next = i; } }
        if (next != null) survey(l, next);
    }
    /**
     * Sees to it that every building the villagers draw maps to, and which stands on islands, is laid out somewhere around before anybody asks: an island is promised one and surveyed next.
     * Returns that island, or null when one is written down already.
     */
    public Isle order(ServerLevel l, BlockPos b) { Isle i = orderMaps(l, b); return i != null ? i : orderQuests(l, b); }
    /** Buildings for islands that the pack's quest book sends the player to, and how wide an island they need. Left to the draw, some stood nowhere within a voyage. The Frosted Prison is 175 blocks wide and only ever fits a huge island; those that fit elsewhere leave the huge ones to it and to towns. */
    private static final Map<String, Integer> QUESTS = new LinkedHashMap<>(); private static final int HUGE = 999; static { QUESTS.put("cataclysm:frosted_prison", HUGE); QUESTS.put("cataclysm:cursed_pyramid", 100); for (String s : List.of("abandoned_spire", "abandoned_temple", "abandoned_village", "desert_occupied_village", "desert_site", "desert_temple")) QUESTS.put("cataclysm:" + s, 70); QUESTS.put("evilcraft:dark_temple", 70); }
    /** Islands ordered for the quest book: nobody was sent there yet, so the building only gets the widest place, and where that will not do the island is let go and may have a town like any other. */
    private final Set<String> light = ConcurrentHashMap.newKeySet(), free = ConcurrentHashMap.newKeySet();
    public void noRoom(Isle i, String what) { if (light.contains(i.id()) && free.add(i.id())) Isles.LOG.info("[Isles] {} is let go, its widest place is not for {}", i, what); }
    private static final int CALM = 1500, TRIES = 12;
    /** The same for those of the quest book: when one stands nowhere within a voyage, an island nobody has seen is promised it, not too near the start and none with people or a trial. Where it finds no room the next one is asked, a few times. */
    public Isle orderQuests(ServerLevel l, BlockPos b) {
        if (a.sea.allSurface() || l.dimension() != net.minecraft.world.level.Level.OVERWORLD) return null; Map<String, Integer> stand = standing(b.getX(), b.getZ(), Isles.AROUND); List<Isle> isles = null;
        for (var q : QUESTS.entrySet()) { String w = q.getKey(); if (stand.containsKey(w)) continue; Holder<Structure> h = l.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(ResourceLocation.parse(w)).orElse(null); if (h == null || !Isles.land(a, h.value())) continue;
            if (isles == null) isles = a.near(b.getX(), b.getZ(), REACH); Isle open = null; int full = 0; for (Isle i : isles) if (w.equals(promised.get(i.id()))) { if (surveyed(i)) full++; else open = i; } if (open != null) return open; int need = q.getValue(); if (full >= (need == HUGE ? 3 : TRIES)) continue;
            List<Isle> may = new ArrayList<>(); for (Isle i : isles) if ((need == HUGE ? i.group() == 3 : i.radius() >= need && (need >= 100 || i.group() != 3)) && Math.hypot(i.x, i.z) - i.radius() >= CALM && !i.trial() && !i.plan().peopled()) may.add(i);
            Pair<BlockPos, Holder<Structure>> t = promise(l, new LinkedHashMap<>(Map.of(w, h)), b, may, true); if (t != null) for (Isle i : may) if (i.x == t.getFirst().getX() && i.z == t.getFirst().getZ()) { light.add(i.id()); return i; } }
        return null;
    }
    /** The buildings of maps only. */
    public Isle orderMaps(ServerLevel l, BlockPos b) {
        List<Isle> isles = new ArrayList<>(a.near(b.getX(), b.getZ(), REACH)); Isle due = null; for (Holder<Structure> h : l.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrCreateTag(net.minecraft.tags.StructureTags.ON_WOODLAND_EXPLORER_MAPS)) { if (!Isles.land(a, h.value())) continue; String w = id(h); boolean there = false; Isle open = null;
            for (Isle i : isles) { Page p = pages.get(i.id()); if (p != null) for (Spot s : p.spots.values()) if (s.what.equals(w) && !given.contains(key(s.x, s.z))) there = true; if (w.equals(promised.get(i.id())) && !surveyed(i)) open = i; } if (there) continue;
            if (open == null) { Pair<BlockPos, Holder<Structure>> t = promise(l, new LinkedHashMap<>(Map.of(w, h)), b, isles, true); if (t != null) for (Isle i : isles) if (i.x == t.getFirst().getX() && i.z == t.getFirst().getZ()) open = i; } if (open != null) due = open; }
        return due;
    }
    /** Writes one island's page in the background. */
    public Future<?> survey(ServerLevel l, Isle i) {
        if (!busy.compareAndSet(false, true)) return CompletableFuture.completedFuture(null);
        return SCRIBE.submit(() -> { long t0 = System.nanoTime(); try {
            for (Isle.Site s : i.sites(a)) { if (!l.getServer().isRunning()) return; Page p = pages.get(i.id()); if (p != null && p.spots.containsKey(key(s.x(), s.z()))) continue; try { lay(l, new ChunkPos(s.x() >> 4, s.z() >> 4)); } catch (Throwable t) { Isles.LOG.warn("[Isles] nothing can be laid out at {} {}: {}", s.x(), s.z(), t.toString()); note(i, s, 0, ""); } }
            pages.computeIfAbsent(i.id(), k -> new Page()).whole = true; if (!owed(i, null).isEmpty()) Isles.LOG.info("[Isles] {} has no room for {}", i, owed(i, null)); save();
        } catch (Throwable t) { Isles.LOG.error("[Isles] could not survey {}", i, t); pages.computeIfAbsent(i.id(), k -> new Page()).whole = true; } finally { rested = System.nanoTime() + 3 * (System.nanoTime() - t0); busy.set(false); } });
    }
    /** Lays a chunk's structures out in an empty chunk, through the game's own method and every mod's changes to it. No terrain, and the world's own chunk is not touched. */
    private static void lay(ServerLevel l, ChunkPos p) { ServerChunkCache cs = l.getChunkSource(); cs.getGenerator().createStructures(l.registryAccess(), cs.getGeneratorState(), l.structureManager(), new ProtoChunk(p, UpgradeData.EMPTY, l, l.registryAccess().registryOrThrow(Registries.BIOME), null), l.getStructureManager()); }

    void open(Path f) {
        file = f; if (!Files.exists(f)) return;
        try { for (String s : Files.readAllLines(f)) { String[] w = s.split(" ", -1); switch (w[0]) { case "P" -> pages.computeIfAbsent(w[1], k -> new Page()).whole = true; case "S" -> { int x = Integer.parseInt(w[2]), z = Integer.parseInt(w[4]); pages.computeIfAbsent(w[1], k -> new Page()).spots.put(key(x, z), new Spot(x, Integer.parseInt(w[3]), z, w[5])); } case "W" -> promised.put(w[1], w[2]); case "B" -> chests.add(Long.parseLong(w[1])); case "O" -> mark(new BlockPos(Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3])), w[4]); case "D" -> dens.put(w[1], w[2]); case "L" -> lairs.put(w[1], new Spot(Integer.parseInt(w[2]), Integer.parseInt(w[3]), Integer.parseInt(w[4]), w[5])); case "G" -> given.add(Long.parseLong(w[1])); case RULE -> { for (int k = 1; k + 1 < w.length; k += 2) refused.put(Long.parseLong(w[k], 36), w[k + 1].equals("d")); } default -> {} } } }
        catch (IOException | RuntimeException e) { Isles.LOG.warn("[Isles] the book of buildings is unreadable and is written anew: {}", e.toString()); pages.clear(); }
    }
    private synchronized void save() {
        Path f = file; if (f == null) return; StringBuilder b = new StringBuilder(); pages.forEach((i, p) -> { if (p.whole) b.append("P ").append(i).append('\n'); p.spots.values().forEach(s -> b.append("S ").append(i).append(' ').append(s.x).append(' ').append(s.y).append(' ').append(s.z).append(' ').append(s.what).append('\n')); }); promised.forEach((i, w) -> b.append("W ").append(i).append(' ').append(w).append('\n')); chests.forEach(c -> b.append("B ").append(c).append('\n')); marks.values().forEach(s -> b.append("O ").append(s.x).append(' ').append(s.y).append(' ').append(s.z).append(' ').append(s.what).append('\n')); dens.forEach((i, w) -> b.append("D ").append(i).append(' ').append(w).append('\n')); lairs.forEach((i, s) -> b.append("L ").append(i).append(' ').append(s.x).append(' ').append(s.y).append(' ').append(s.z).append(' ').append(s.what).append('\n')); given.forEach(g -> b.append("G ").append(g).append('\n')); synchronized (refused) { if (!refused.isEmpty()) { b.append(RULE); refused.forEach((c, known) -> b.append(' ').append(Long.toString(c, 36)).append(known ? " d" : " s")); b.append('\n'); } }
        try { Files.createDirectories(f.getParent()); Path t = f.resolveSibling(f.getFileName() + ".part"); Files.writeString(t, b); Files.move(t, f, StandardCopyOption.REPLACE_EXISTING); } catch (IOException e) { Isles.LOG.warn("[Isles] could not keep the book of buildings: {}", e.toString()); }
    }

    // ------------------------------------------------------------ reading
    private static double far(BlockPos p, BlockPos o) { return Math.hypot(p.getX() - o.getX(), p.getZ() - o.getZ()); }
    private static String id(Holder<Structure> h) { return h.unwrapKey().map(k -> k.location().toString()).orElse("?"); }
    /** Everything written down, for tests and commands. */
    public List<Spot> spots() { List<Spot> l = new ArrayList<>(); pages.values().forEach(p -> l.addAll(p.spots.values())); return l; }
    /** Places a map was drawn for, x and z. */
    List<int[]> handed() { List<int[]> l = new ArrayList<>(); for (long k : given) l.add(new int[]{ChunkPos.getX(k), ChunkPos.getZ(k)}); return l; }
    /** Names of the islands a building was promised to. */
    Set<String> promised() { Set<String> s = new HashSet<>(promised.keySet()); s.addAll(dens.keySet()); return s; }
    public boolean surveyed(Isle i) { Page p = pages.get(i.id()); return p != null && p.whole; }

    /** Nearest wanted structure, within BUDGET. unseen: leave out what a map was already drawn for. Runs on the server thread. */
    public Pair<BlockPos, Holder<Structure>> find(ServerLevel l, HolderSet<Structure> wanted, BlockPos from, int radius, boolean unseen) {
        hint = null; long end = System.nanoTime() + (unseen ? BUDGET : LOCATE); Map<String, Holder<Structure>> land = new LinkedHashMap<>(); List<Holder<Structure>> wild = new ArrayList<>(); for (Holder<Structure> h : wanted) { if (Isles.land(a, h.value())) land.put(id(h), h); if (Isles.spread(a, h.value()) && (a.sea.allSurface() || !(h.value() instanceof net.minecraft.world.level.levelgen.structure.structures.BuriedTreasureStructure))) wild.add(h); } // the beaches of islands nobody has seen are guesses, and maps by them led to nothing: see treasure
        Pair<BlockPos, Holder<Structure>> best = null; List<Isle> isles = a.near(from.getX(), from.getZ(), REACH);
        if (!land.isEmpty()) for (Isle i : isles) { Page p = pages.get(i.id()); if (p != null) for (Spot s : p.spots.values()) { Holder<Structure> h = land.get(s.what); if (h == null || unseen && given.contains(key(s.x, s.z))) continue; BlockPos b = new BlockPos(s.x, s.y, s.z); if (best == null || far(b, from) < far(best.getFirst(), from)) best = Pair.of(b, h); } }
        Pair<BlockPos, Holder<Structure>> d = den(wanted, from, unseen); if (d != null && (best == null || far(d.getFirst(), from) < far(best.getFirst(), from))) best = d;
        if (!wild.isEmpty()) { Pair<BlockPos, Holder<Structure>> w = grid(l, wild, from, radius, unseen, end); if (w != null && (best == null || far(w.getFirst(), from) < far(best.getFirst(), from))) best = w; }
        for (Holder<Structure> h : wanted) if (h.value() instanceof net.minecraft.world.level.levelgen.structure.structures.BuriedTreasureStructure && !a.sea.allSurface()) { Pair<BlockPos, Holder<Structure>> t = treasure(l, h, from, unseen); if (t != null && (best == null || far(t.getFirst(), from) < far(best.getFirst(), from))) best = t; }
        // a map cannot be corrected later, so it only names what a survey has laid out; what is missing is ordered, and the next map finds it. /locate may name an island and is told better when asked again
        if (best == null && !land.isEmpty()) { best = promise(l, land, from, isles); if (unseen) return null; }
        if (best == null && !unseen) best = hint;
        if (best != null && unseen) { given.add(key(best.getFirst().getX(), best.getFirst().getZ())); SCRIBE.execute(this::save); } return best;
    }

    /** The nearest den of a wanted kind that is written down, or else the nearest undrawn island the chart gives that sort of den: it is promised this very one. */
    private Pair<BlockPos, Holder<Structure>> den(HolderSet<Structure> wanted, BlockPos from, boolean unseen) {
        Pair<BlockPos, Holder<Structure>> best = null; for (Holder<Structure> h : wanted) { String w = id(h); if (!w.startsWith("iceandfire:")) continue;
            for (Spot s : lairs.values()) if (s.what.equals(w) && !(unseen && given.contains(key(s.x, s.z)))) { BlockPos b = new BlockPos(s.x, s.y, s.z); if (best == null || far(b, from) < far(best.getFirst(), from)) best = Pair.of(b, h); } if (best != null) continue;
            Isle to = null; double at = 1e18; for (int reach = 8000; to == null && reach <= 64000; reach *= 2) for (Isle i : a.near(from.getX(), from.getZ(), reach)) { double q = Math.hypot(i.x - from.getX(), i.z - from.getZ()); String had = dens.get(i.id()); if (q < at && !lairs.containsKey(i.id()) && (w.equals(had) || had == null && Lairs.sort(a, i) == Lairs.sortOf(w) && !i.begun())) { at = q; to = i; } }
            if (to != null) { if (dens.put(to.id(), w) == null) { to.den = null; SCRIBE.execute(this::save); } best = Pair.of(new BlockPos(to.x, a.sea.level() + 6, to.z), h); } } return best;
    }

    /** Nothing written down: the nearest undrawn island whose climate suits the building will carry it. */
    private Pair<BlockPos, Holder<Structure>> promise(ServerLevel l, Map<String, Holder<Structure>> land, BlockPos from, List<Isle> isles) { return promise(l, land, from, isles, false); }
    /** ordered: for a map. Then only islands wide enough for a mansion, first those of the right country, then of a similar one, then any. */
    private Pair<BlockPos, Holder<Structure>> promise(ServerLevel l, Map<String, Holder<Structure>> land, BlockPos from, List<Isle> isles, boolean ordered) {
        BiomeSource bs = l.getChunkSource().getGenerator().getBiomeSource(); Climate.Sampler sm = l.getChunkSource().randomState().sampler(); isles.sort(Comparator.comparingDouble(i -> Math.hypot(i.x - from.getX(), i.z - from.getZ())));
        for (Isle i : isles) { String w = promised.get(i.id()); if (w != null && land.containsKey(w) && !owed(i, null).isEmpty() && !surveyed(i)) return Pair.of(new BlockPos(i.x, a.sea.level() + 6, i.z), land.get(w)); }
        for (int pass = 0; pass < (ordered ? 3 : 2); pass++) for (Isle i : isles) { // villages and great dungeons are only promised to huge islands, which have room for them; dungeons take a huge island of any climate when none suits
            if (i == a.start() || i == a.temple() || !i.drawn() || i.plan().sites() == 0 || ordered && i.radius() < 70 || promised.containsKey(i.id()) || pages.containsKey(i.id()) || dens.containsKey(i.id()) || i.begun() || Lairs.sort(a, i) != null) continue; Holder<Biome> b = bs.getNoiseBiome(i.x >> 2, a.sea.level() + 6 >> 2, i.z >> 2, sm);
            for (var e : land.entrySet()) if (!ordered && Isles.great(e.getValue()) ? (i.group() == 3 || a.sea.allSurface() && i.group() == 7) && (Isles.suits(e.getValue(), b) || pass == 1 && Isles.dungeon(e.getValue())) : pass == 0 && Isles.suits(e.getValue(), b) || ordered && (pass == 2 || pass == 1 && Isles.alike(e.getValue().value().biomes(), b))) { promised.put(i.id(), e.getKey()); SCRIBE.execute(this::save); Isles.LOG.info("[Isles] {} is promised to {}", i, e.getKey()); return Pair.of(new BlockPos(i.x, a.sea.level() + 6, i.z), e.getValue()); }
        }
        return null;
    }

    /** Whether a map leads to a chest so close to a building's place that the building would stand on it. */ public boolean dugUnder(Isle.Site s) { for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (buried(new ChunkPos((s.x() >> 4) + x, (s.z() >> 4) + z))) return true; return false; }
    /** Whether a map has been drawn to a chest in this chunk; also the maps of versions before 2.1.0-beta.1.2, which often led to nothing: where nobody has been yet the chest will be there. */
    boolean buried(ChunkPos p) { return chests.contains(p.toLong()) || given.contains(key(p.getBlockX(9), p.getBlockZ(9))); }
    /**
     * The nearest place for a chest in the shallows. Where nobody has been yet the place is written down, and the chunk gets its chest whatever the ground turns out to be.
     * A chunk that was made already is looked at as it is, in memory or on the disk: older versions made many without a chest. Nothing is laid out and no island drawn for it.
     */
    private Pair<BlockPos, Holder<Structure>> treasure(ServerLevel l, Holder<Structure> h, BlockPos from, boolean unseen) {
        int now = l.getServer().getTickCount(); if (now != tick) { tick = now; digs = 0; } tries = judged = 0; why = ""; if (digs >= DIGS) { why = "no time left in this tick"; return null; } long t0 = System.nanoTime(), end = t0 + (digs == 0 ? FIRST : DIGS - digs);
        try {
            ChunkGeneratorStructureState st = l.getChunkSource().getGeneratorState(); StructurePlacement pl = null; for (Holder<StructureSet> s : st.possibleStructureSets()) for (var e : s.value().structures()) if (e.structure().value() == h.value()) pl = s.value().placement(); if (pl == null) { why = "none in this world"; return null; }
            record Shore(Isle i, double way) {} record Dig(ChunkPos p, BlockPos b, Isle i, double way) {}
            PriorityQueue<Dig> near = new PriorityQueue<>(Comparator.comparingDouble(Dig::way)); Set<Long> had = new HashSet<>(); Set<String> seen = new HashSet<>();
            for (int reach = REACH; reach <= REACH * 2; reach *= 2) { // further out only when nothing is left nearer
                List<Shore> isles = new ArrayList<>(); for (Isle i : a.near(from.getX(), from.getZ(), reach)) if (seen.add(i.id())) isles.add(new Shore(i, Math.hypot(i.x - from.getX(), i.z - from.getZ()) - i.radius() - 90)); isles.sort(Comparator.comparingDouble(Shore::way)); int n = 0;
                while (n < isles.size() || !near.isEmpty()) {
                    if (System.nanoTime() >= end) { why = "time ran out"; if (judged > 0) SCRIBE.execute(this::save); return null; }
                    if (n < isles.size() && (near.isEmpty() || isles.get(n).way <= near.peek().way)) { Isle i = isles.get(n++).i; for (long c : shore(i, st, pl)) { if (bare.contains(c) || refused(c, i) || !had.add(c)) continue; ChunkPos p = new ChunkPos(c); BlockPos b = pl.getLocatePos(p); if (!unseen || !given.contains(key(b.getX(), b.getZ()))) near.add(new Dig(p, b, i, far(b, from))); } continue; }
                    Dig d = near.poll(); long c = d.p.toLong(); boolean known = !d.i.drawn() || d.i.peek() != null; judged++; if (!Isles.treasure(a, d.p)) { refused.put(c, known); continue; } tries++; boolean fresh = chests.add(c); int is = made(l, d.p, id(h));
                    if (is >= 0) { if (is > 0 && fresh) chests.remove(c); else if (fresh) SCRIBE.execute(this::save); return Pair.of(d.b, h); } if (fresh) chests.remove(c); if (is == -1) { if (bare.size() > 50000) bare.clear(); bare.add(c); }
                }
            }
            why = "no place left"; return null;
        } finally { digs += System.nanoTime() - t0; }
    }
    /** Time for all treasure searches of one tick together, however many chests ask: after that there is no map. Whoever asks first may take longer, so that a single chest does not miss its map on a slow machine. */
    private static final long DIGS = 100_000_000L, FIRST = 250_000_000L; private long digs; private int tick = -1; /** Chunks that were made without a chest; none ever comes later. */ private final Set<Long> bare = new HashSet<>();
    /** For tests: why the last search named nothing, and how many places it looked at. */ public String why = ""; public int tries, judged; /** Tests run within a single tick: as if the next one had begun. */ public void rested() { digs = 0; }
    /**
     * Places the rule has turned down, so that a search goes on where the last one stopped; kept with the save. true = by the finished drawing, for good.
     * false = by the sketch of an island that was not at hand: that one is asked again as soon as the drawing is. What the chunks hold has no say here. The longest unused go first.
     */
    private final Map<Long, Boolean> refused = Collections.synchronizedMap(new LinkedHashMap<>(256, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<Long, Boolean> e) { return size() > 16000; } });
    private static final String RULE = "N1"; // goes up when Isles.treasure changes: then all are asked again
    private boolean refused(long c, Isle i) { Boolean b = refused.get(c); return b != null && (b || i.drawn() && i.peek() == null); }
    /** The chunks around an island that the game's spacing allows a chest in; remembered, as asking for them all takes longest. Server thread only. */
    private long[] shore(Isle i, ChunkGeneratorStructureState st, StructurePlacement pl) { return shores.computeIfAbsent(i.id(), k -> { int r = (int) (i.radius() + 60) >> 4; List<Long> l = new ArrayList<>(); for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (pl.isStructureChunk(st, (i.x >> 4) + x, (i.z >> 4) + z)) l.add(ChunkPos.asLong((i.x >> 4) + x, (i.z >> 4) + z)); return l.stream().mapToLong(q -> q).toArray(); }); }
    private final Map<String, long[]> shores = new LinkedHashMap<>(256, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, long[]> e) { return size() > 4000; } };
    /** What is known of a chunk without making it: 1 = its chest is there or on its way, 0 = nobody has made it, -1 = made without one, or the chest has been opened, -2 = being made just now, or unreadable: ask again another time. */
    private static int made(ServerLevel l, ChunkPos p, String what) {
        ChunkHolder o = ((com.raftime.endlessocean.mixin.ChunkMapAccess) l.getChunkSource().chunkMap).eo$holder(p.toLong()); ChunkAccess c = o == null ? null : o.getLatestChunk();
        if (c != null) {
            if (!c.getPersistedStatus().isOrAfter(net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS)) return -2; boolean due = c.getAllStarts().entrySet().stream().anyMatch(s -> s.getValue().isValid() && s.getKey() instanceof net.minecraft.world.level.levelgen.structure.structures.BuriedTreasureStructure);
            if (!due || !c.getPersistedStatus().isOrAfter(net.minecraft.world.level.chunk.status.ChunkStatus.FEATURES)) return due ? 1 : -1; for (BlockPos b : c.getBlockEntitiesPos()) { var t = c.getBlockEntityNbtForSaving(b, l.registryAccess()); if (t != null && t.toString().contains("buried_treasure")) return 1; } return -1;
        }
        var look = new net.minecraft.nbt.visitors.CollectFields(new net.minecraft.nbt.visitors.FieldSelector(net.minecraft.nbt.StringTag.TYPE, "Status"), new net.minecraft.nbt.visitors.FieldSelector("structures", net.minecraft.nbt.CompoundTag.TYPE, "starts"), new net.minecraft.nbt.visitors.FieldSelector(net.minecraft.nbt.ListTag.TYPE, "block_entities"));
        try { l.getChunkSource().chunkScanner().scanChunk(p, look).join(); } catch (CompletionException x) { return -2; }
        if (!(look.getResult() instanceof net.minecraft.nbt.CompoundTag t) || !t.contains("Status")) return o == null ? 0 : -2; var start = t.getCompound("structures").getCompound("starts").getCompound(what); if (start.isEmpty() || start.getString("id").equals("INVALID")) return -1;
        var status = net.minecraft.world.level.chunk.status.ChunkStatus.byName(t.getString("Status")); return !status.isOrAfter(net.minecraft.world.level.chunk.status.ChunkStatus.FEATURES) || t.get("block_entities") != null && t.get("block_entities").toString().contains("buried_treasure") ? 1 : -1;
    }

    /** What the game places by its own spacing (monuments, wrecks, ruins, things below ground): the places come from the grid, their biome from the chart, and the find is laid out once to be sure. */
    private Pair<BlockPos, Holder<Structure>> hint; private static final long LOCATE = 150_000_000L; // somebody typed /locate and waits
    private Pair<BlockPos, Holder<Structure>> grid(ServerLevel l, List<Holder<Structure>> wild, BlockPos from, int radius, boolean unseen, long end) {
        ServerChunkCache cs = l.getChunkSource(); ChunkGeneratorStructureState st = cs.getGeneratorState(); ChunkGenerator gen = cs.getGenerator(); Climate.Sampler sm = cs.randomState().sampler(); Set<Structure> want = Collections.newSetFromMap(new IdentityHashMap<>()); wild.forEach(h -> want.add(h.value()));
        List<StructureSet> sets = new ArrayList<>(); for (Holder<StructureSet> h : st.possibleStructureSets()) if (h.value().placement() instanceof RandomSpreadStructurePlacement && h.value().structures().stream().anyMatch(e -> want.contains(e.structure().value()))) sets.add(h.value());
        int cx = from.getX() >> 4, cz = from.getZ() >> 4; Pair<BlockPos, Holder<Structure>> best = null;
        for (int r = 0; r <= radius && !sets.isEmpty(); r++) {
            for (StructureSet s : sets) { RandomSpreadStructurePlacement pl = (RandomSpreadStructurePlacement) s.placement(); int gap = pl.spacing();
                for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z += Math.abs(x) == r ? 1 : Math.max(1, 2 * r)) {
                    if (System.nanoTime() > end) return best; ChunkPos p = pl.getPotentialStructureChunk(st.getLevelSeed(), cx + gap * x, cz + gap * z); BlockPos b = pl.getLocatePos(p); if (best != null && far(b, from) >= far(best.getFirst(), from) || unseen && given.contains(key(b.getX(), b.getZ())) || !pl.isStructureChunk(st, p.x, p.z)) continue;
                    StructureSet.StructureSelectionEntry e = chosen(s, st.getLevelSeed(), p, gen.getBiomeSource(), sm); if (e == null || !want.contains(e.structure().value())) continue; Structure q = e.structure().value(); if (blank(p)) { if (hint == null) hint = Pair.of(b, e.structure()); continue; } // the ground there is a guess, and with it the answer: good enough for /locate when it has nothing better, never for a map
                    if (System.nanoTime() < end - BUDGET / 4) try { StructureStart t = q.generate(l.registryAccess(), gen, gen.getBiomeSource(), cs.randomState(), l.getStructureManager(), st.getLevelSeed(), p, 0, l, q.biomes()::contains); if (!t.isValid() || !Isles.stands(a, q, t)) continue; } catch (RuntimeException x2) { continue; }
                    best = Pair.of(b, e.structure());
                } }
            if (best != null) return best;
        }
        return best;
    }
    /** Which member of a set the game picks at a place: the same draws as in ChunkGenerator, with the biome on the chart standing in for a full layout. */
    private static boolean below(Structure s) { return s.step().ordinal() < GenerationStep.Decoration.SURFACE_STRUCTURES.ordinal() || s.step() == GenerationStep.Decoration.STRONGHOLDS || s.step() == GenerationStep.Decoration.UNDERGROUND_DECORATION; }
    /** Whether an island nobody has drawn yet reaches near a chunk. */
    private boolean blank(ChunkPos p) { for (Isle i : a.near(p.getMiddleBlockX(), p.getMiddleBlockZ(), 1000)) if (i.drawn() && i.peek() == null && Math.max(Math.abs(i.x - p.getMiddleBlockX()), Math.abs(i.z - p.getMiddleBlockZ())) <= i.size() / 2 + 110) return true; return false; }
    private StructureSet.StructureSelectionEntry chosen(StructureSet s, long seed, ChunkPos p, BiomeSource bs, Climate.Sampler sm) {
        int x = p.getMiddleBlockX(), z = p.getMiddleBlockZ(); List<Holder<Biome>> here = new ArrayList<>(4); for (int y : new int[]{(int) a.ground(x, z), a.sea.level(), -8, -40}) here.add(bs.getNoiseBiome(x >> 2, y >> 2, z >> 2, sm));
        List<StructureSet.StructureSelectionEntry> left = new ArrayList<>(s.structures()); WorldgenRandom r = new WorldgenRandom(new LegacyRandomSource(0L)); r.setLargeFeatureSeed(seed, p.x, p.z); int sum = 0; for (var e : left) sum += e.weight();
        while (!left.isEmpty()) { int k = 0; if (s.structures().size() > 1) { int j = r.nextInt(sum); for (var e : left) { j -= e.weight(); if (j < 0) break; k++; } } var e = left.get(k); boolean below = below(e.structure().value()); for (int i = 0; i < (below ? 4 : 2); i++) if (e.structure().value().biomes().contains(here.get(i))) return e; sum -= e.weight(); left.remove(k); if (sum <= 0) return null; }
        return null;
    }
}
