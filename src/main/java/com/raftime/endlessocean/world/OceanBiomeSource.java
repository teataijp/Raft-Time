package com.raftime.endlessocean.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.biome.*;

import java.util.*;
import java.util.stream.Stream;

/** Ocean everywhere, with a matching land biome on each island so vanilla plants and mobs feel at home. */
public class OceanBiomeSource extends BiomeSource {
    public static final MapCodec<OceanBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(RegistryOps.retrieveGetter(Registries.BIOME)).apply(i, OceanBiomeSource::new));
    private final Map<OceanLayout.Biome, Holder<Biome>> land = new EnumMap<>(OceanLayout.Biome.class);
    private final Holder<Biome> ocean, warm, cold, deep;
    volatile OceanLayout layout;

    public OceanBiomeSource(HolderGetter<Biome> g) {
        ocean = g.getOrThrow(Biomes.OCEAN); warm = g.getOrThrow(Biomes.LUKEWARM_OCEAN); cold = g.getOrThrow(Biomes.COLD_OCEAN); deep = g.getOrThrow(Biomes.DEEP_OCEAN);
        land.put(OceanLayout.Biome.TROPICAL, g.getOrThrow(Biomes.SPARSE_JUNGLE)); land.put(OceanLayout.Biome.JUNGLE, g.getOrThrow(Biomes.JUNGLE));
        land.put(OceanLayout.Biome.VOLCANIC, g.getOrThrow(Biomes.STONY_SHORE)); land.put(OceanLayout.Biome.FROZEN, g.getOrThrow(Biomes.SNOWY_TAIGA));
        land.put(OceanLayout.Biome.FOREST, g.getOrThrow(Biomes.FOREST)); land.put(OceanLayout.Biome.ROCKY, g.getOrThrow(Biomes.WINDSWEPT_HILLS)); land.put(OceanLayout.Biome.DESERT, g.getOrThrow(Biomes.DESERT));
    }
    @Override protected MapCodec<? extends BiomeSource> codec() { return CODEC; }
    @Override protected Stream<Holder<Biome>> collectPossibleBiomes() { return Stream.concat(land.values().stream(), Stream.of(ocean, warm, cold, deep)); }

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler s) {
        OceanLayout l = layout;
        if (l == null) return ocean;
        int x = qx * 4 + 2, z = qz * 4 + 2;
        OceanLayout.Island i = l.islandAt(x, z, 1.02);
        if (i != null) return land.get(i.biome());
        double t = l.noise(x / 700.0, z / 700.0, 21);
        return l.seabed(x, z) < 38 ? deep : t > 0.62 ? warm : t < 0.34 ? cold : ocean;
    }
}
