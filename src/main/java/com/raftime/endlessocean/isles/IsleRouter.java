package com.raftime.endlessocean.isles;

import com.mojang.serialization.MapCodec;
import com.raftime.endlessocean.isles.build.*;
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
            Atlas.Look q = atlas.look(x, z); double g; Isle i = q.far(); boolean gentle = true, sandy = false;
            if (q.charted()) { g = atlas.local(x, y, z); i = atlas.isle(x, z); Atlas.Drawn w = atlas.drawn(x, z); gentle = atlas.steep(x, z) < .9; sandy = w == null || w.b().sandy(w.col()); }
            else { // a question from far away (locate, stronghold rings, other mods): answered from the chart alone, nothing is built or tiled for it
                g = Atlas.SEA + q.bed(); if (i != null && !i.drawn()) { g = Atlas.SEA + i.height(x, z, q.bed()); sandy = true; }
                else if (i != null) { double d = i.far(x, z); Baked b = i.peek(); int k = b == null ? -1 : b.col(x - i.x, z - i.z); if (k >= 0 && !b.ring(k)) { g = Atlas.SEA - b.sea + b.local(k, y - Atlas.SEA + b.sea); sandy = b.sandy(k); } else if (b != null || d >= 1) i = null; else g = Atlas.SEA + Atlas.sketch(i, x, z, q.bed()); }
            }
            double h = g - Atlas.SEA;
            // 0 at the surface and 1.1 at y -27, the height at which ancient cities ask for deep dark. Only a third of the sea floor hides it, elsewhere other caves reach the bottom
            if (part == Part.DEPTH) { double d = g - y; return d < 0 ? d / 128 : Math.min(.9 + .3 * Noise.smooth(-.05, .25, Noise.fbm(x / 420.0, z / 420.0, atlas.seed + 23, 2)), 1.1 * d / Math.max(30, g + 27)); }
            // well below the ground the pack's own climate goes on, so that every cave biome, stronghold and mountain ore is found under the sea too
            if (part == Part.CONTINENTS) {
                if (g - y > 22) return base.compute(c);
                if (h < 0.3 || i == null) return h > -9 && i != null ? -.3 : h > -24 ? -.33 : -.7;
                if (i.mushroom) return -1.12;
                Isle.Mood m = i.mood(x, z); return h < 3.2 && (gentle ? sandy : !i.drawn()) ? -.15 : m == Isle.Mood.HIGHLAND ? .45 : m == Isle.Mood.WINDSWEPT && i.temp(x, z) > .2 ? 0 : Noise.clamp(.08 + h * .008, .08, .8);
            }
            if (i == null || h < 0.3 && (i.far(x, z) > 1.05 || part == Part.TEMPERATURE && i.drawn()) || (part == Part.EROSION || part == Part.RIDGES) && (h < .3 || g - y > 22)) return part == Part.TEMPERATURE && q.charted() ? atlas.seaTemp(x, z, base.compute(c)) : base.compute(c);
            double rel = part != Part.EROSION && part != Part.RIDGES || h < 3.2 && sandy ? Double.NaN : i.relief(x, z); // a beach stays a beach whatever lies behind it
            return switch (part) {
                case TEMPERATURE -> i.temp(x, z);
                case HUMIDITY -> i.humid(x, z);
                case EROSION -> {
                    if (i.type() == IsleType.MANGROVE_MAZE) yield .72; if (rel == rel) yield Grid.interp(rel, LIE, EROSION); Isle.Mood m = i.mood(x, z);
                    if (h < 3.2) yield m == Isle.Mood.SWAMP ? .7 : gentle || i.drawn() ? .1 : -.5; // rocky shores where the coast is steep
                    double low = switch (m) { case WINDSWEPT -> .5; case SWAMP -> h < 14 ? .75 : .22; case HIGHLAND -> -.5; default -> .22; };
                    yield h < 26 ? low : low - (low + .88) * Noise.smooth(26, 95, h);
                }
                default -> i.side(x, z) * (rel == rel ? Grid.interp(rel, LIE, RIDGE) + .04 * Noise.fbm(x / 90.0, z / 90.0, atlas.seed + 14, 2) : h < 3.2 ? .15 : (i.mood(x, z) == Isle.Mood.WINDSWEPT ? .36 : .2) + .1 * Noise.fbm(x / 90.0, z / 90.0, atlas.seed + 14, 2) + .4 * Noise.smooth(45, 105, h));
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
            new Fn(a, Part.FIRST, null), DensityFunctions.max(DensityFunctions.min(new Fn(a, Part.FINE, null), caves), new Fn(a, Part.SHIELD, null)), r.veinToggle(), r.veinRidged(), r.veinGap());
        return new NoiseGeneratorSettings(s.noiseSettings(), s.defaultBlock(), s.defaultFluid(), n, s.surfaceRule(), s.spawnTarget(), s.seaLevel(), s.disableMobGeneration(), s.aquifersEnabled(), s.oreVeinsEnabled(), s.useLegacyRandomSource());
    }
}
