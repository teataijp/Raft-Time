package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * Islands drawn under autumn trees, made to the end (-Dendlessocean.grovetest=true, with -Dendlessocean.layout for more of them): the trees stand as drawn, on ground, and no leaf of them can fall by itself; the world grows none
 * of its own among them, but saplings do. -Dendlessocean.nogrove=true leaves our trees out and only tells what stands there, to compare the places for buildings and lairs.
 */
public final class GroveTest {
    private GroveTest() {}
    private static final boolean OFF = Boolean.getBoolean("endlessocean.nogrove"); private static int ticks, checks, failed; private static ServerLevel l; private static Atlas a; private static final ArrayDeque<Isle> ISLES = new ArrayDeque<>(); private static final Map<String, Integer> SEEN = new TreeMap<>(); private static long until;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static String name(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (ticks < 0) return;
        try {
            if (ticks++ == 0) { l = e.getServer().overworld(); a = Isles.of(l); until = System.currentTimeMillis() + Integer.getInteger("endlessocean.grovetest.seconds", 1000) * 1000L; List<Isle> all = new ArrayList<>(a.near(0, 0, 5000)); all.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))); ISLES.addAll(all); return; }
            Isle i = ISLES.poll(); if (i != null && System.currentTimeMillis() < until && SEEN.size() < 5) { if (i.drawn()) island(i); return; }
            check("islands under autumn trees were found", SEEN.size() >= 3, SEEN + ""); System.out.println("[XTEST] trees of the world kept out: " + Woods.KEPT_OUT.get());
        } catch (Throwable t) { t.printStackTrace(); check("script", false, t + ""); }
        ticks = -1; System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false);
    }
    private static boolean autumn(Isle i) { String p = i.baked().pal; return p.contains("autumn") || p.contains("russet") || p.contains("amber") || p.contains("birchfall"); }
    private static void island(Isle i) {
        Baked b = i.baked(); int all = 0; for (int c = 0; c < b.nx * b.nz; c++) if (b.grove(c)) all++; String n = i.layout() + " " + b.pal; if (OFF ? !autumn(i) : all == 0) return; if (SEEN.containsKey(n)) return; SEEN.put(n, all);
        int x0 = i.x - b.nx / 2, z0 = i.z - b.nz / 2, y0 = a.sea.level() - b.sea; long t = System.nanoTime(); Set<StructureStart> starts = new LinkedHashSet<>(); Registry<Structure> sr = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (int cx = x0 >> 4; cx <= x0 + b.nx - 1 >> 4; cx++) for (int cz = z0 >> 4; cz <= z0 + b.nz - 1 >> 4; cz++) for (StructureStart s : l.getChunk(cx, cz).getAllStarts().values()) if (s.isValid()) starts.add(s);
        long ms = (System.nanoTime() - t) / 1000000; List<String> on = new ArrayList<>(); int taken = 0; for (StructureStart s : starts) if (s.getBoundingBox().maxY() > a.sea.level()) on.add(sr.getKey(s.getStructure()) + "");
        List<Isle.Site> sites = i.sites(a); for (Isle.Site q : sites) if (starts.stream().anyMatch(s -> s.getBoundingBox().maxY() > a.sea.level() && s.getBoundingBox().intersects(q.x() - q.room() / 2, q.z() - q.room() / 2, q.x() + q.room() / 2, q.z() + q.room() / 2))) taken++;
        List<BoundingBox> pieces = new ArrayList<>(); for (StructureStart s : starts) for (StructurePiece p : s.getPieces()) pieces.add(p.getBoundingBox().inflatedBy(1));
        int wood = 0, leaf = 0, gone = 0, falls = 0, foot = 0, hang = 0, own = 0, sprout = 0, under = 0; Map<String, Integer> other = new TreeMap<>(), ground = new TreeMap<>(), missing = new TreeMap<>(); BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(); String first = "", firstTree = "";
        for (int c = 0; c < b.nx * b.nz; c++) {
            if (!OFF && !b.grove(c)) continue; int x = x0 + c % b.nx, z = z0 + c / b.nx; LevelChunk ch = l.getChunk(x >> 4, z >> 4); List<BoundingBox> here = pieces.stream().filter(q -> x >= q.minX() && x <= q.maxX() && z >= q.minZ() && z <= q.maxZ()).toList();
            for (int y = b.sea; y < b.ny + 30; y++) {
                p.set(x, y0 + y, z); BlockState s = ch.getBlockState(p); int k = y < b.ny ? b.code(c, y) : 0; BlockState w = y < b.ny ? IslePlacer.drawn(b, c, y) : null; boolean house = false; for (BoundingBox q : here) if (q.isInside(p)) { house = true; break; } if (house) continue;
                boolean tree = w != null && k < Baked.BUILT && (w.is(BlockTags.LOGS) || w.getBlock() instanceof LeavesBlock); // what Grove planted
                if (tree) { boolean log = w.is(BlockTags.LOGS); if (log) wood++; else leaf++; if (!s.is(w.getBlock())) { gone++; missing.merge(name(w) + ">" + name(s), 1, Integer::sum); continue; } if (!log && !s.getValue(LeavesBlock.PERSISTENT)) falls++;
                    if (log) { int d = b.code(c, y - 1); BlockState u = IslePlacer.drawn(b, c, y - 1); if (u == null || !u.is(BlockTags.LOGS)) { BlockState f = ch.getBlockState(p.below()); if (d != Baked.AIR) { foot++; ground.merge(name(f), 1, Integer::sum); if (!f.isSolid() || f.is(BlockTags.LEAVES)) { if (hang++ == 0) first = name(f) + " under " + p.toShortString(); } } } } }
                else if (w == null) { if (s.getBlock() instanceof LeavesBlock || s.is(BlockTags.LEAVES)) { under++; other.merge(name(s), 1, Integer::sum); } if (s.is(BlockTags.LOGS)) { BlockState f = ch.getBlockState(p.below()); if (f.is(BlockTags.DIRT) && s.hasProperty(RotatedPillarBlock.AXIS) && s.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y && ch.getBlockState(p.above()).is(BlockTags.LOGS)) { if (sprout++ == 0) firstTree = name(s) + " at " + p.toShortString(); other.merge(name(s) + " trunks", 1, Integer::sum); } } }
            }
        }
        System.out.println("[XTEST] " + n + " at " + i.x + " " + i.z + ": wood on " + all + " columns, " + (b.trees == null ? "?" : b.trees[0] + " trees planted, " + b.trees[1] + " left out, " + b.trees[2] + " ms") + "; made in " + ms + " ms; sites " + taken + " of " + sites.size() + " taken, buildings " + on + "; lair " + Lairs.chart(a, i) + "/" + Lairs.lives(a, i) + "; other leaves and trunks " + other + ", feet on " + ground);
        if (OFF) return;
        check(n + ": the trees stand as drawn", gone <= (wood + leaf) * .02, gone + " of " + (wood + leaf) + " blocks gone " + missing); check(n + ": every trunk on ground", hang <= foot / 50, hang + " of " + foot + " " + first); check(n + ": no leaf falls by itself", falls <= leaf / 1000, falls + " of " + leaf + " can (where a tree of the world grew into ours, its leaf may stand in the place of one)");
        check(n + ": hardly a tree of another kind among them", sprout <= foot / 10, sprout + " beside " + foot + " of ours " + firstTree);
        // a sapling somebody plants grows
        int c = 0; while (!b.grove(c)) c++; BlockPos q = new BlockPos(x0 + c % b.nx, 260, z0 + c / b.nx); for (int x = -1; x < 2; x++) for (int z = -1; z < 2; z++) l.setBlock(q.offset(x, -1, z), Blocks.DIRT.defaultBlockState(), 2); boolean grew = false; for (int k = 0; k < 30 && !grew; k++) { l.setBlock(q, Blocks.OAK_SAPLING.defaultBlockState(), 2); TreeGrower.OAK.growTree(l, l.getChunkSource().getGenerator(), q, l.getBlockState(q), l.random); grew = l.getBlockState(q).is(BlockTags.LOGS); } check(n + ": saplings grow", grew, l.getBlockState(q) + "");
    }
}
