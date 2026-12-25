package com.raftime.endlessocean.isles;

import com.mojang.serialization.MapCodec;
import com.raftime.endlessocean.isles.build.Grid;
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

    /** What the lie of the land in a design means in the game's own terms. */
    private static final double[] LIE = {-1, -.5, 0, .4, .7, 1}, EROSION = {.72, .3, .22, -.05, -.3, -.85}, RIDGE = {.15, .15, .2, .32, .48, .64};

    private enum Part { FINE, SHIELD, COARSE, FIRST, TEMPERATURE, HUMIDITY, CONTINENTS, EROSION, DEPTH, RIDGES }

    private static final class Fn implements DensityFunction {
        final Atlas atlas; final Part part; final DensityFunction base; final double max;
        Fn(Atlas a, Part p, DensityFunction base) { atlas = a; part = p; this.base = base; max = p == Part.FINE ? 1 : p == Part.COARSE || p == Part.FIRST || p == Part.SHIELD ? 64 : 2; }

        @Override public double compute(FunctionContext c) {
            int x = c.blockX(), y = c.blockY(), z = c.blockZ();
            return switch (part) {
                case FINE -> atlas.solid(x, y, z);
                case SHIELD -> atlas.shield(x, y, z);
                case COARSE -> Noise.clamp((atlas.crest(x, z) + 3 - y) * .156, -64, 64);
                case FIRST -> Noise.clamp((atlas.low(x, z) - y) * .156, -64, 64);
                default -> climate(c, x, y, z);
            };
        }

        private double climate(FunctionContext c, int x, int y, int z) {
            double g; Isle i, far = null; boolean gentle = true, sandy = false, at = atlas.charted(x, z), open = !at && (far = atlas.over(x, z)) == null;
            if (open) { i = null; g = Atlas.SEA + atlas.bed(x, z); }
            else if (!at && far.drawn() && far.peek() == null) { double d = far.far(x, z); i = d < 1 ? far : null; g = Atlas.SEA + (d < .7 ? 6 : d < 1 ? -6 : atlas.bed(x, z)); }
            else { g = atlas.local(x, y, z); i = atlas.isle(x, z); Atlas.Drawn w = atlas.drawn(x, z); gentle = atlas.steep(x, z) < .9; sandy = w == null || w.b().sandy(w.col()); }
            double h = g - Atlas.SEA;
            // 0 at the surface and 1.1 forty blocks below the old bedrock line, so the deepest caves can be deep dark under any seabed
            if (part == Part.DEPTH) { double d = g - y; return d < 0 ? d / 128 : Math.min(1.2, 1.1 * d / Math.max(40, g + 34)); }
            if (part == Part.CONTINENTS) {
                if (h < 0.3 || i == null) return h > -9 && i != null ? -.3 : h > -24 ? -.33 : -.7;
                if (i.mushroom) return -1.12;
                return h < 3.2 && gentle && sandy ? -.15 : Noise.clamp(.08 + h * .008, .08, .8);
            }
            if (i == null || h < 0.3 && (i.far(x, z) > 1.05 || part == Part.TEMPERATURE && i.drawn()) || (part == Part.EROSION || part == Part.RIDGES) && (h < .3 || g - y > 22)) return part == Part.TEMPERATURE && !open && (far == null || at || !far.drawn() || far.peek() != null) ? atlas.seaTemp(x, z, base.compute(c)) : base.compute(c);
            double rel = part != Part.EROSION && part != Part.RIDGES || h < 3.2 && sandy ? Double.NaN : i.relief(x, z); // a beach stays a beach whatever lies behind it
            return switch (part) {
                case TEMPERATURE -> i.temp(x, z);
                case HUMIDITY -> i.humid(x, z);
                case EROSION -> i.type == IsleType.MANGROVE_MAZE ? .72 : rel == rel ? Grid.interp(rel, LIE, EROSION) : h < 3.2 ? .1 : h < 26 ? .22 : .22 - 1.1 * Noise.smooth(26, 95, h);
                default -> i.side(x, z) * (rel == rel ? Grid.interp(rel, LIE, RIDGE) + .04 * Noise.fbm(x / 90.0, z / 90.0, atlas.seed + 14, 2) : h < 3.2 ? .15 : .2 + .1 * Noise.fbm(x / 90.0, z / 90.0, atlas.seed + 14, 2) + .4 * Noise.smooth(45, 105, h));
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
            new Fn(a, Part.TEMPERATURE, r.temperature()), new Fn(a, Part.HUMIDITY, r.vegetation()), new Fn(a, Part.CONTINENTS, null), new Fn(a, Part.EROSION, r.erosion()), new Fn(a, Part.DEPTH, null), new Fn(a, Part.RIDGES, r.ridges()),
            new Fn(a, Part.FIRST, null), DensityFunctions.max(DensityFunctions.min(new Fn(a, Part.FINE, null), caves), new Fn(a, Part.SHIELD, null)), r.veinToggle(), r.veinRidged(), r.veinGap());
        return new NoiseGeneratorSettings(s.noiseSettings(), s.defaultBlock(), s.defaultFluid(), n, s.surfaceRule(), s.spawnTarget(), s.seaLevel(), s.disableMobGeneration(), s.aquifersEnabled(), s.oreVeinsEnabled(), s.useLegacyRandomSource());
    }
}
