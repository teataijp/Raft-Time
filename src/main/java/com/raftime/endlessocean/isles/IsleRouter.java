package com.raftime.endlessocean.isles;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.*;

/**
 * Reshapes the overworld without replacing its generator. Only where land and sea go, and the climate over them, is ours;
 * caves, aquifers, ore veins, surface blocks, biomes and structures are still made by the game and the modpack.
 */
public final class IsleRouter {
    private IsleRouter() {}

    private enum Part { FINE, COARSE, FIRST, TEMPERATURE, HUMIDITY, CONTINENTS, EROSION, DEPTH, RIDGES }

    private static final class Fn implements DensityFunction {
        final Atlas atlas; final Part part; final DensityFunction base; final double max;
        Fn(Atlas a, Part p, DensityFunction base) { atlas = a; part = p; this.base = base; max = p == Part.FINE ? 1 : p == Part.COARSE || p == Part.FIRST ? 64 : 2; }

        @Override public double compute(FunctionContext c) {
            int x = c.blockX(), y = c.blockY(), z = c.blockZ();
            switch (part) {
                case FINE -> {
                    double g = atlas.ground(x, z), d = g - y; if (d > 14) return 1; if (d < -14) return -1;
                    double s = atlas.steep(x, z);
                    // weather and waves eat into steep rock; gentle ground stays exactly as drawn
                    if (s > 1.1 && y > Atlas.SEA - 4) d += Math.min(1, (s - 1.1) * .8) * 5 * Noise.three(x / 7.0, y / 5.0, z / 7.0, atlas.seed + 21);
                    return Noise.clamp(d / 8, -1, 1);
                }
                case COARSE -> { return Noise.clamp((atlas.crest(x, z) + 3 - y) * .156, -64, 64); }
                case FIRST -> { return Noise.clamp((atlas.ground(x, z) - y) * .156, -64, 64); }
                // 0 at the surface and 1.1 at y -27, the height at which ancient cities ask for deep dark. Only a third of the sea floor hides it, elsewhere other caves reach the bottom
                case DEPTH -> { double g = atlas.ground(x, z), d = g - y; return d < 0 ? d / 128 : Math.min(.9 + .3 * Noise.smooth(-.05, .25, Noise.fbm(x / 420.0, z / 420.0, atlas.seed + 23, 2)), 1.1 * d / Math.max(30, g + 27)); }
                default -> { return climate(c, x, y, z); }
            }
        }

        private double climate(FunctionContext c, int x, int y, int z) {
            double g = atlas.ground(x, z); Isle i = atlas.isle(x, z); double h = g - Atlas.SEA;
            // well below the ground the pack's own climate goes on, so that every cave biome, stronghold and mountain ore is found under the sea too
            if (part == Part.CONTINENTS) {
                if (g - y > 22) return base.compute(c);
                if (h < 0.3 || i == null) return h > -9 && i != null ? -.3 : h > -24 ? -.33 : -.7;
                if (i.mushroom) return -1.12;
                return h < 3.2 ? -.15 : i.mood(x, z) == Isle.Mood.HIGHLAND ? .45 : i.mood(x, z) == Isle.Mood.WINDSWEPT && i.temp(x, z) > .2 ? 0 : Noise.clamp(.08 + h * .008, .08, .8);
            }
            if (i == null || h < 0.3 && i.far(x, z) > 1.05 || (part == Part.EROSION || part == Part.RIDGES) && (h < .3 || g - y > 22)) return base.compute(c);
            return switch (part) {
                case TEMPERATURE -> i.temp(x, z);
                case HUMIDITY -> i.humid(x, z);
                case EROSION -> {
                    if (i.type == IsleType.MANGROVE_MAZE) yield .72; Isle.Mood m = i.mood(x, z);
                    if (h < 3.2) yield m == Isle.Mood.SWAMP ? .7 : atlas.steep(x, z) < .9 ? .1 : -.5; // rocky shores where the coast is steep
                    double low = switch (m) { case WINDSWEPT -> .5; case SWAMP -> h < 14 ? .75 : .22; case HIGHLAND -> -.5; default -> .22; };
                    yield h < 26 ? low : low - (low + .88) * Noise.smooth(26, 95, h);
                }
                default -> i.side(x, z) * (h < 3.2 ? .15 : (i.mood(x, z) == Isle.Mood.WINDSWEPT ? .36 : .2) + .1 * Noise.fbm(x / 90.0, z / 90.0, atlas.seed + 14, 2) + .4 * Noise.smooth(45, 105, h));
            };
        }

        @Override public void fillArray(double[] a, ContextProvider p) { p.fillAllDirectly(a, this); }
        @Override public DensityFunction mapAll(Visitor v) { return v.apply(new Fn(atlas, part, base == null ? null : base.mapAll(v))); }
        @Override public double minValue() { return -max; }
        @Override public double maxValue() { return max; }
        @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return KeyDispatchDataCodec.of(MapCodec.unit(this)); }
    }

    private static ResourceKey<DensityFunction> key(String n) { return ResourceKey.create(Registries.DENSITY_FUNCTION, ResourceLocation.withDefaultNamespace(n)); }

    public static NoiseGeneratorSettings reshape(NoiseGeneratorSettings s, Atlas a, HolderGetter<DensityFunction> df, HolderGetter<net.minecraft.world.level.levelgen.synth.NormalNoise.NoiseParameters> noises) {
        NoiseRouter r = s.noiseRouter();
        DensityFunction coarse = DensityFunctions.cacheOnce(new Fn(a, Part.COARSE, null));
        DensityFunction mouths = DensityFunctions.min(coarse, DensityFunctions.mul(DensityFunctions.constant(5), NoiseRouterData.getFunction(df, key("overworld/caves/entrances"))));
        DensityFunction rock = DensityFunctions.rangeChoice(coarse, -1000000, 1.5625, mouths, NoiseRouterData.underground(df, noises, coarse));
        DensityFunction caves = DensityFunctions.min(NoiseRouterData.postProcess(NoiseRouterData.slideOverworld(false, rock)), NoiseRouterData.getFunction(df, key("overworld/caves/noodle")));
        NoiseRouter n = new NoiseRouter(r.barrierNoise(), r.fluidLevelFloodednessNoise(), r.fluidLevelSpreadNoise(), r.lavaNoise(),
            new Fn(a, Part.TEMPERATURE, r.temperature()), new Fn(a, Part.HUMIDITY, r.vegetation()), new Fn(a, Part.CONTINENTS, r.continents()), new Fn(a, Part.EROSION, r.erosion()), new Fn(a, Part.DEPTH, null), new Fn(a, Part.RIDGES, r.ridges()),
            new Fn(a, Part.FIRST, null), DensityFunctions.min(new Fn(a, Part.FINE, null), caves), r.veinToggle(), r.veinRidged(), r.veinGap());
        return new NoiseGeneratorSettings(s.noiseSettings(), s.defaultBlock(), s.defaultFluid(), n, s.surfaceRule(), s.spawnTarget(), s.seaLevel(), s.disableMobGeneration(), s.aquifersEnabled(), s.oreVeinsEnabled(), s.useLegacyRandomSource());
    }
}
