package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/**
 * Generates real chunks of the ocean world on a server and checks them. Run with -Dendlessocean.isletest=true.
 * -Dendlessocean.isletest.types=CRESCENT_BAY,HANGING_ISLES picks drawn islands: every one is generated whole, compared with its design, walked over and written to dump/TYPE.vol
 * for tools/isles/preview.py --file. -Dendlessocean.isletest.islands=N adds the N nearest islands of any kind.
 */
public final class IsleTest {
    private static int checks, failed;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[ISLETEST] " + (ok ? "ok   " : "FAIL ") + n + (d.isEmpty() ? "" : ": " + d)); }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        MinecraftServer s = e.getServer(); ServerLevel l = s.overworld(); checks = failed = 0;
        try { run(l); } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t.toString()); }
        System.out.println("[ISLETEST] DONE " + checks + " checks, " + failed + " failed"); s.halt(false);
    }

    private static void run(ServerLevel l) throws IOException {
        Atlas a = Isles.of(l); check("the overworld is an ocean", a != null, ""); if (a == null) return;
        Map<String, Integer> biomes = new TreeMap<>(); BiomeSource bs = l.getChunkSource().getGenerator().getBiomeSource(); Climate.Sampler sm = l.getChunkSource().randomState().sampler(); long t0 = System.nanoTime();
        for (int x = -9000; x <= 9000; x += 60) for (int z = -9000; z <= 9000; z += 60) for (int y : new int[]{66, 20, -40}) biomes.merge((y == 66 ? "" : "below ") + bs.getNoiseBiome(x >> 2, y >> 2, z >> 2, sm).unwrapKey().map(k -> k.location().toString()).orElse("?"), 1, Integer::sum);
        List<Isle> isles = new ArrayList<>(a.near(0, 0, 6000)); isles.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))); long far = isles.stream().filter(i -> i.drawn() && i != a.start() && i.peek() != null).count();
        System.out.println("[ISLETEST] biomes " + biomes); check("deep dark lies under the sea", biomes.containsKey("below minecraft:deep_dark"), ""); check("asking for far biomes builds no islands", far == 0, far + " built, survey took " + (System.nanoTime() - t0) / 1000000 + " ms");
        check("there are islands to find", isles.size() > 20, isles.size() + ""); int close = 0; for (Isle i : isles) for (Isle k : isles) if (i != k && Math.hypot(i.x - k.x, i.z - k.z) < (i.radius + k.radius) * .95) close++; check("no two islands overlap", close == 0, close / 2 + " pairs");
        BlockPos sp = l.getSharedSpawnPos(); BlockPos want = a.start().places(Anchor.SPAWN).get(0).pos(); l.getChunk(sp); BlockState under = l.getBlockState(sp.below()); check("spawn is on the start island's beach", sp.equals(want) && under.is(BlockTags.SAND) && sp.getY() <= Atlas.SEA + 3 && l.getBlockState(sp).getCollisionShape(l, sp).isEmpty(), sp + " standing on " + under);
        for (String n : System.getProperty("endlessocean.isletest.types", "CRESCENT_BAY,HANGING_ISLES").split(",")) if (!n.isBlank()) { Isle i = nearest(a, IsleType.valueOf(n.trim())); if (i == null) check(n + " exists within 12,000 blocks", false, ""); else whole(l, a, i); }
        int budget = Integer.getInteger("endlessocean.isletest.islands", 0); for (Isle i : isles.subList(0, Math.min(budget, isles.size()))) if (!i.drawn()) old(l, a, i);
    }
    private static Isle nearest(Atlas a, IsleType t) { return a.near(0, 0, 12000).stream().filter(i -> i.type == t).min(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))).orElse(null); }

    /** Generates one drawn island to the end and holds it against its design. */
    private static void whole(ServerLevel l, Atlas a, Isle i) throws IOException {
        long t = System.nanoTime(); Baked b = i.baked(); long drew = (System.nanoTime() - t) / 1000000; String n = i.type.name(); int x0 = i.x - b.nx / 2, z0 = i.z - b.nz / 2, y0 = a.sea.level() - b.sea; t = System.nanoTime(); int chunks = 0; Registry<Structure> sr = l.registryAccess().registryOrThrow(Registries.STRUCTURE); Map<String, Integer> found = new TreeMap<>(); List<BoundingBox> built = new ArrayList<>();
        for (int cx = x0 >> 4; cx <= x0 + b.nx - 1 >> 4; cx++) for (int cz = z0 >> 4; cz <= z0 + b.nz - 1 >> 4; cz++) { ChunkAccess c = l.getChunk(cx, cz); chunks++; for (var en : c.getAllStarts().entrySet()) if (en.getValue().isValid()) { found.merge(String.valueOf(sr.getKey(en.getKey())), 1, Integer::sum); for (StructurePiece q : en.getValue().getPieces()) built.add(q.getBoundingBox()); } }
        System.out.printf("[ISLETEST] %s %s at %d %d: drawn in %d ms, %d chunks in %d ms, sites %d, structures %s%n", n, b.pal, i.x, i.z, drew, chunks, (System.nanoTime() - t) / 1000000, i.sites(a).size(), found);
        Volume v = new Volume(b.nx, b.nz, b.ny, 1, b.sea, Mat.WATER, Mat.STONE); BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(); int rock = 0, holes = 0, extra = 0, open = 0, made = 0, lost = 0; Map<String, Integer> gone = new TreeMap<>(), tops = new TreeMap<>(), life = new TreeMap<>(); String firstHole = "", firstExtra = "";
        for (int c = 0; c < v.n2; c++) {
            int x = x0 + c % b.nx, z = z0 + c / b.nx; ChunkAccess ch = l.getChunk(x >> 4, z >> 4); boolean ring = b.ring(c), top = true;
            for (int y = b.ny - 1; y >= 0; y--) {
                p.set(x, y0 + y, z); BlockState s = ch.getBlockState(p); Mat m = look(s); v.set(c, y, m); if (ring || y == 0) continue; int k = b.code(c, y); if (top && m.kind == 1) { top = false; if (y >= b.sea) { tops.merge(name(s), 1, Integer::sum); life.merge(l.getBiome(p).unwrapKey().map(q -> q.location().getPath()).orElse("?"), 1, Integer::sum); } }
                boolean house = false; for (BoundingBox q : built) if (q.isInside(p)) { house = true; break; } if (house) continue;
                if (k == Baked.GUARDED) { rock++; if (m.kind != 1 && m.kind != 3) { if (holes++ == 0) firstHole = name(s) + " at " + p.toShortString(); } }
                else if (k == Baked.AIR || k == Baked.DRY || k == Baked.ROOM || k == Baked.FLUID) { open++; if (m == Mat.STONE || m == Mat.DIRT || m == Mat.GRASS) { if (extra++ == 0) firstExtra = name(s) + " at " + p.toShortString(); } }
                else if (k >= Baked.BUILT) { Mat w = Mat.of(k - Baked.BUILT); if (w == Mat.VINE || w == Mat.FLOWERS || w == Mat.WHEAT || w == Mat.KELP) continue; made++; if (s.isAir() && w != Mat.AIR || w.kind == 1 && m.kind != 1 && m.kind != 3) { lost++; gone.merge(w + ">" + name(s), 1, Integer::sum); } }
            }
        }
        System.out.println("[ISLETEST] " + n + " ground " + tops + " biomes " + life);
        check(n + " rock is where it was drawn", holes < rock * .01, holes + " holes in " + rock + " guarded blocks " + firstHole); check(n + " nothing fills its open space", extra < open * .001, extra + " of " + open + " " + firstExtra); check(n + " built blocks stand", lost < Math.max(3, made * .01), lost + " of " + made + " missing " + gone);
        int bad = 0, all = 0; for (Isle.Place q : i.places(Anchor.CHEST)) { all++; if (!(l.getBlockEntity(q.pos()) instanceof RandomizableContainerBlockEntity r) || r.getLootTable() == null || l.getServer().reloadableRegistries().getLootTable(r.getLootTable()) == net.minecraft.world.level.storage.loot.LootTable.EMPTY) { bad++; System.out.println("[ISLETEST] chest " + q + " is " + l.getBlockState(q.pos()) + " " + (l.getBlockEntity(q.pos()) instanceof RandomizableContainerBlockEntity r2 ? r2.getLootTable() : null)); } }
        check(n + " chests hold loot", bad == 0, all + " chests, " + bad + " bad");
        Path kept = l.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("endlessocean/isles/overworld/" + i.id() + ".isle"); String same = "missing"; if (Files.exists(kept)) try (DataInputStream in = new DataInputStream(new BufferedInputStream(new java.util.zip.GZIPInputStream(Files.newInputStream(kept))))) { Baked r = Baked.read(in); int d = 0; for (int c = 0; c < b.nx * b.nz; c++) for (int y = 0; y < b.ny; y++) if (r.code(c, y) != b.code(c, y)) d++; same = d == 0 && r.anchors.equals(b.anchors) ? "" : d + " blocks differ"; } check(n + " is kept with the save", same.isEmpty(), same);
        // the design's own routes, walked over the blocks that are really there
        Volume plan = null; for (int q = 0; q < 6 && (plan == null || !Check.problems(plan).isEmpty()); q++) plan = i.type.design.build(i.drawing(q)); v.needs.addAll(plan.needs); List<String> blocked = Check.problems(v); check(n + " routes work in the world", blocked.isEmpty(), plan.needs.size() + " routes, blocked " + blocked);
        Path d = Path.of("dump"); Files.createDirectories(d); try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(d.resolve(n + ".vol")))))) { byte[] h = (v.nx + " " + v.nz + " " + v.ny + " " + v.sea + " " + plan.yaw + " " + plan.pitch + " " + plan.zoom + " " + plan.atX + " " + plan.atY + " " + plan.atZ + " " + plan.light + " " + b.pal.replace(' ', '_') + "\n").getBytes(StandardCharsets.UTF_8); o.writeInt(h.length); o.write(h); o.write(v.v); }
    }
    private static String name(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(); }
    private static final Map<Block, Mat> SEEN = new IdentityHashMap<>(); private static final Map<String, Mat> NAMES = new HashMap<>(); static { for (Mat m : Mat.values()) NAMES.putIfAbsent(m.block, m); }
    /** The design material that looks most like a block. */
    private static Mat look(BlockState s) {
        return SEEN.computeIfAbsent(s.getBlock(), k -> { String n = name(s); Mat m = NAMES.get(n); if (s.isAir()) return Mat.AIR; if (m != null) return m; if (n.contains("ice")) return Mat.ICE; if (s.is(BlockTags.LEAVES)) return Mat.LEAVES; if (s.is(BlockTags.LOGS)) return Mat.LOG; if (s.is(BlockTags.PLANKS)) return Mat.PLANKS; if (n.contains("seagrass") || n.contains("kelp")) return Mat.KELP; if (n.contains("bubble")) return Mat.WATER; if (n.contains("coral") && !n.contains("block")) return Mat.CORAL_PINK;
            if (n.equals("snow")) return Mat.AIR; if (n.endsWith("_ore") || n.equals("granite") || n.equals("diorite")) return Mat.STONE; if (n.contains("grass") || n.contains("fern") || n.contains("bush")) return Mat.WHEAT; if (n.contains("dirt") || n.contains("mud") || n.equals("farmland")) return Mat.DIRT; if (n.contains("sandstone")) return Mat.SANDSTONE; if (n.contains("terracotta")) return Mat.TERRACOTTA;
            return s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() ? s.getFluidState().isEmpty() ? Mat.FLOWERS : Mat.WATER : s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) ? Mat.BRICK : Mat.PLANKS; });
    }

    private static void old(ServerLevel l, Atlas a, Isle i) {
        int off = 0, n = 0, r = Math.min(8, (int) (i.radius / 16) + 1);
        for (int cx = -r; cx <= r; cx++) for (int cz = -r; cz <= r; cz++) { ChunkPos p = new ChunkPos((i.x >> 4) + cx, (i.z >> 4) + cz); ChunkAccess c = l.getChunk(p.x, p.z); n++; for (int q = 0; q < 16; q += 5) for (int w = 0; w < 16; w += 5) if (Math.abs(a.ground(p.getMinBlockX() + q, p.getMinBlockZ() + w) - c.getHeight(Heightmap.Types.OCEAN_FLOOR, q, w) - 1) > 9) off++; }
        check(i + " stands as charted", off < n * 16 * .2, off + " of " + n * 16 + " columns differ by more than 9");
    }
}
