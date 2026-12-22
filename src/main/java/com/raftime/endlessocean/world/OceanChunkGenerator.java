package com.raftime.endlessocean.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.*;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Open sea without continents. No vanilla structure is ever placed, so strongholds cannot bypass the voyage. */
public class OceanChunkGenerator extends ChunkGenerator {
    public static final MapCodec<OceanChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource)).apply(i, OceanChunkGenerator::new));
    private static final int LAVA = 92;   // a level lake, three blocks under the crater's rim
    private volatile OceanLayout layout;
    public OceanChunkGenerator(BiomeSource b) { super(b); }
    @Override protected MapCodec<? extends ChunkGenerator> codec() { return CODEC; }
    public OceanLayout layout() { if (layout == null) setSeed(0); return layout; }
    private void setSeed(long seed) { layout = new OceanLayout(seed); if (biomeSource instanceof OceanBiomeSource b) b.layout = layout; }

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState r, long seed) {
        setSeed(seed);
        return super.createState(sets, r, seed);
    }
    @Override public void createStructures(RegistryAccess a, ChunkGeneratorStructureState s, StructureManager m, ChunkAccess c, StructureTemplateManager t) {}
    @Override public void createReferences(WorldGenLevel l, StructureManager m, ChunkAccess c) {}
    @Override public void applyCarvers(WorldGenRegion r, long seed, RandomState s, BiomeManager b, StructureManager m, ChunkAccess c, GenerationStep.Carving g) {}
    @Override public int getGenDepth() { return 384; }
    @Override public int getSeaLevel() { return 63; }
    @Override public int getMinY() { return -64; }

    private static BlockState ground(OceanLayout l, OceanLayout.Island i, int x, int y, int z, int top, double s) {
        int d = top - y;
        BlockState stone = y < 0 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState();
        if (i == null || s >= 1.0 && top < 62) {
            if (d > 3) return stone;
            double n = l.noise(x / 19.0, z / 19.0, 31);
            return (n > 0.68 ? Blocks.GRAVEL : n < 0.12 ? Blocks.CLAY : Blocks.SAND).defaultBlockState();
        }
        boolean beach = top <= 63;
        return switch (i.biome()) {
            case TROPICAL, JUNGLE, FOREST -> beach ? d < 4 ? Blocks.SAND.defaultBlockState() : stone : d == 0 ? Blocks.GRASS_BLOCK.defaultBlockState() : d < 4 ? Blocks.DIRT.defaultBlockState() : stone;
            case VOLCANIC -> d < 8 ? (l.noise(x / 5.0, z / 5.0, 41) > 0.5 ? Blocks.BASALT : beach ? Blocks.BLACKSTONE : Blocks.TUFF).defaultBlockState() : stone;
            case FROZEN -> top > 74 ? (d < 12 ? Blocks.PACKED_ICE.defaultBlockState() : stone) : d == 0 ? Blocks.SNOW_BLOCK.defaultBlockState() : d < 4 ? Blocks.DIRT.defaultBlockState() : stone;
            case ROCKY -> top > 72 || beach ? (l.noise(x / 4.0, z / 4.0, 43) > 0.6 ? Blocks.ANDESITE : Blocks.STONE).defaultBlockState() : d == 0 ? Blocks.GRASS_BLOCK.defaultBlockState() : d < 3 ? Blocks.DIRT.defaultBlockState() : stone;
            case DESERT -> d < 4 ? Blocks.SAND.defaultBlockState() : d < 16 ? Blocks.SANDSTONE.defaultBlockState() : stone;
        };
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender b, RandomState r, StructureManager m, ChunkAccess c) {
        OceanLayout l = layout();
        Heightmap floor = c.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG), surf = c.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        int x0 = c.getPos().getMinBlockX(), z0 = c.getPos().getMinBlockZ();
        List<OceanLayout.Island> near = l.islandsNear(x0 + 8, z0 + 8, 160);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = 0; dx < 16; dx++) for (int dz = 0; dz < 16; dz++) {
            int x = x0 + dx, z = z0 + dz, top = (int) Math.floor(l.height(x, z, near));
            OceanLayout.Island is = null; double s = 9;
            for (OceanLayout.Island i : near) { double k = l.shore(i, x, z); if (k < 1.5 && k < s) { is = i; s = k; } }
            boolean crater = is != null && is.biome() == OceanLayout.Biome.VOLCANIC && s < 0.2;
            for (int y = -64; y <= Math.max(top, crater ? LAVA : 62); y++) {
                BlockState st = y == -64 ? Blocks.BEDROCK.defaultBlockState() : y <= top ? ground(l, is, x, y, z, top, s) : crater ? Blocks.LAVA.defaultBlockState() : Blocks.WATER.defaultBlockState();
                c.setBlockState(p.set(dx, y, dz), st, false);
                floor.update(dx, y, dz, st); surf.update(dx, y, dz, st);
            }
        }
        return CompletableFuture.completedFuture(c);
    }

    @Override public void buildSurface(WorldGenRegion r, StructureManager m, RandomState s, ChunkAccess c) {}

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess c, StructureManager m) {
        super.applyBiomeDecoration(level, c, m);
        OceanLayout l = layout();
        int x = c.getPos().getMiddleBlockX(), z = c.getPos().getMiddleBlockZ();
        // the lists are by map cell; only what can reach this chunk is worth drawing
        for (OceanLayout.Wreck w : l.wrecksNear(x, z, 34)) if (Math.hypot(w.x() - x, w.z() - z) < 40) WreckBuilder.build(new Painter(level, c.getPos()), l, w);
        for (OceanLayout.Island i : l.islandsNear(x, z, 40)) if (i.site() != OceanLayout.Site.NONE && Math.hypot(i.x() - x, i.z() - z) < i.radius() + 32) SiteBuilder.build(new Painter(level, c.getPos()), l, i);
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion r) {
        ChunkPos p = r.getCenter();
        WorldgenRandom w = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        w.setDecorationSeed(r.getSeed(), p.getMinBlockX(), p.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(r, r.getBiome(p.getWorldPosition().atY(r.getMaxBuildHeight() - 1)), p, w);
    }

    @Override public int getBaseHeight(int x, int z, Heightmap.Types t, LevelHeightAccessor a, RandomState r) { int h = (int) Math.floor(layout().height(x, z)) + 1; return t == Heightmap.Types.OCEAN_FLOOR || t == Heightmap.Types.OCEAN_FLOOR_WG ? h : Math.max(h, 63); }
    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor a, RandomState r) {
        int h = (int) Math.floor(layout().height(x, z)); BlockState[] s = new BlockState[Math.max(h, 62) + 65];
        for (int i = 0; i < s.length; i++) s[i] = i - 64 <= h ? Blocks.STONE.defaultBlockState() : Blocks.WATER.defaultBlockState();
        return new NoiseColumn(-64, s);
    }
    @Override public void addDebugScreenInfo(List<String> out, RandomState r, BlockPos p) { out.add("Endless Ocean, nearest island " + (int) layout().nearestIsland(p.getX(), p.getZ())); }
}
