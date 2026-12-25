package com.raftime.endlessocean.nether;

import com.mojang.serialization.MapCodec;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.*;

/** Shapes the Nether: islands and seabed from the chart, a ragged ceiling under the bedrock, and the climate the pack's biomes are chosen by. Surface blocks, carvers, ores and plants stay the game's. */
final class NetherRouter {
    private NetherRouter() {}
    /** The ceiling hangs down to about here; above it all is rock up to the bedrock. */
    static final int CEILING = 121;
    private enum Part { ROCK, FIRST, TEMPERATURE, HUMIDITY }

    private static final class Fn implements DensityFunction {
        final Atlas atlas; final Part part; final DensityFunction base; final double max;
        Fn(Atlas a, Part p, DensityFunction base) { atlas = a; part = p; this.base = base; max = p == Part.FIRST ? 64 : p == Part.ROCK ? 1 : 2; }

        @Override public double compute(FunctionContext c) {
            int x = c.blockX(), y = c.blockY(), z = c.blockZ();
            return switch (part) {
                case ROCK -> { if (y > CEILING - 12) { double roof = (y - CEILING + 1.5 + 4 * Grid.fbm(x / 37.0, z / 37.0, atlas.seed + 31, 3) - 2 * Math.max(0, Grid.fbm(x / 7.0, z / 7.0, atlas.seed + 32, 2))) / 8; if (roof > 0) yield Math.min(1, roof); } yield atlas.solid(x, y, z); }
                case FIRST -> Grid.clip((atlas.low(x, z) - y) * .156, -64, 64);
                default -> climate(c, x, z);
            };
        }

        /** Over open lava the game's own weather map rules; an island asks for what its ground is made of, with some room for the pack's rarer biomes. */
        private double climate(FunctionContext c, int x, int z) {
            Isle i = atlas.charted(x, z) ? atlas.isle(x, z) : atlas.over(x, z); double sea = base.compute(c); if (i == null) return sea;
            double k = 1 - Grid.sm(.85, 1.15, i.far(x, z)); if (k <= 0) return sea; Baked b = i.peek(); double lx = x - i.x, lz = z - i.z, own = b == null ? Double.NaN : b.climate != null ? part == Part.TEMPERATURE ? b.climate.temp(lx, lz) : b.climate.humid(lx, lz) : part == Part.TEMPERATURE ? b.temp : b.humid;
            return own != own ? sea : Grid.clip(own + .16 * sea, -1, 1) * k + sea * (1 - k);
        }

        @Override public void fillArray(double[] a, ContextProvider p) { p.fillAllDirectly(a, this); }
        @Override public DensityFunction mapAll(Visitor v) { return v.apply(new Fn(atlas, part, base == null ? null : base.mapAll(v))); }
        @Override public double minValue() { return -max; }
        @Override public double maxValue() { return max; }
        @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return KeyDispatchDataCodec.of(MapCodec.unit(this)); }
    }

    static NoiseGeneratorSettings reshape(NoiseGeneratorSettings s, Atlas a) {
        NoiseRouter r = s.noiseRouter();
        NoiseRouter n = new NoiseRouter(r.barrierNoise(), r.fluidLevelFloodednessNoise(), r.fluidLevelSpreadNoise(), r.lavaNoise(), new Fn(a, Part.TEMPERATURE, r.temperature()), new Fn(a, Part.HUMIDITY, r.vegetation()),
            r.continents(), r.erosion(), r.depth(), r.ridges(), new Fn(a, Part.FIRST, null), new Fn(a, Part.ROCK, null), r.veinToggle(), r.veinRidged(), r.veinGap());
        return new NoiseGeneratorSettings(s.noiseSettings(), s.defaultBlock(), s.defaultFluid(), n, s.surfaceRule(), s.spawnTarget(), s.seaLevel(), s.disableMobGeneration(), s.aquifersEnabled(), s.oreVeinsEnabled(), s.useLegacyRandomSource());
    }
}
