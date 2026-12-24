package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.util.*;

/** Generates real chunks of the ocean world on a server and checks them. Run with -Dendlessocean.isletest=true. */
public final class IsleTest {
    private static int checks, failed;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[ISLETEST] " + (ok ? "ok   " : "FAIL ") + n + (d.isEmpty() ? "" : ": " + d)); }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        MinecraftServer s = e.getServer(); ServerLevel l = s.overworld(); checks = failed = 0;
        try { run(l); } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t.toString()); }
        System.out.println("[ISLETEST] DONE " + checks + " checks, " + failed + " failed"); s.halt(false);
    }

    private static void run(ServerLevel l) {
        Atlas a = Isles.of(l); check("the overworld is an ocean", a != null, ""); if (a == null) return;
        Map<String, Integer> biomes = new TreeMap<>(); BiomeSource bs = l.getChunkSource().getGenerator().getBiomeSource(); Climate.Sampler sm = l.getChunkSource().randomState().sampler();
        for (int x = -9000; x <= 9000; x += 60) for (int z = -9000; z <= 9000; z += 60) for (int y : new int[]{(int) a.ground(x, z), 20, -40}) biomes.merge((y == 20 || y == -40 ? "below " : "") + bs.getNoiseBiome(x >> 2, y >> 2, z >> 2, sm).unwrapKey().map(k -> k.location().toString()).orElse("?"), 1, Integer::sum);
        System.out.println("[ISLETEST] biomes " + biomes); check("deep dark lies under the sea", biomes.containsKey("below minecraft:deep_dark"), "");
        List<Isle> isles = new ArrayList<>(a.near(0, 0, 4200)); isles.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))); check("there are islands to find", isles.size() > 12, isles.size() + "");
        int budget = Integer.getInteger("endlessocean.isletest.islands", 6); Registry<Structure> sr = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Isle i : isles.subList(0, Math.min(budget, isles.size()))) {
            long t = System.nanoTime(); int off = 0, n = 0, r = Math.min(8, (int) (i.radius / 16) + 1), wet = 0; Map<String, Integer> found = new TreeMap<>(); double worst = 0;
            for (int cx = -r; cx <= r; cx++) for (int cz = -r; cz <= r; cz++) {
                ChunkPos p = new ChunkPos((i.x >> 4) + cx, (i.z >> 4) + cz); ChunkAccess c = l.getChunk(p.x, p.z); n++;
                for (int q = 0; q < 16; q += 5) for (int w = 0; w < 16; w += 5) { int x = p.getMinBlockX() + q, z = p.getMinBlockZ() + w; double g = a.ground(x, z), h = c.getHeight(Heightmap.Types.OCEAN_FLOOR, q, w) + 1; if (Math.abs(g - h) > 9) off++; if (g > Atlas.SEA + 1.5 && c.getHeight(Heightmap.Types.WORLD_SURFACE, q, w) < Atlas.SEA - 1) wet++; }
                for (var en : c.getAllStarts().entrySet()) if (en.getValue().isValid()) found.merge(String.valueOf(sr.getKey(en.getKey())), 1, Integer::sum);
            }
            System.out.printf("[ISLETEST] %s at %d %d radius %d: %d chunks in %d ms, sites %d, structures %s%n", i.type, i.x, i.z, (int) i.radius, n, (System.nanoTime() - t) / 1000000, i.sites(a).size(), found);
            check(i.type + " stands as charted", off < n * 16 * .2, off + " of " + n * 16 + " columns differ by more than 9");
        }
    }
}
