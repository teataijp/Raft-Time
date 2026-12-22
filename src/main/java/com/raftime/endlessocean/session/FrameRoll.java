package com.raftime.endlessocean.session;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.*;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Loot condition: the chance of an End Portal Frame, by source and distance from the immutable first spawn. */
public record FrameRoll(String source) implements LootItemCondition {
    public static final MapCodec<FrameRoll> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Codec.STRING.fieldOf("source").forGetter(FrameRoll::source)).apply(i, FrameRoll::new));
    private static final double[] AT = {3000, 5000, 10000, 20000};
    @Override public LootItemConditionType getType() { return Reg.FRAME_ROLL.get(); }

    @Override
    public boolean test(LootContext c) {
        Vec3 o = c.getParamOrNull(LootContextParams.ORIGIN);
        if (o == null || !Adventure.isPreset(c.getLevel())) return false;
        AdventureData d = AdventureData.get(c.getLevel().getServer());
        return c.getRandom().nextDouble() * 100 < chance(source, Math.hypot(o.x - d.spawnX, o.z - d.spawnZ));
    }

    /** Percent. Flat up to 3,000 blocks, then piecewise linear, then flat past 20,000. */
    public static double chance(String source, double dist) {
        List<? extends Double> v = switch (source) { case "barrel" -> EOConfig.F_BARREL.get(); case "chest" -> EOConfig.F_CHEST.get(); case "wreck" -> EOConfig.F_WRECK.get(); default -> EOConfig.F_ISLAND.get(); };
        return chance(v.stream().mapToDouble(x -> x).toArray(), dist);
    }

    public static double chance(double[] v, double dist) {
        if (v.length < AT.length) return v.length == 0 ? 0 : v[0]; // a shortened list in the config
        if (dist <= AT[0]) return v[0];
        for (int i = 1; i < AT.length; i++) if (dist <= AT[i]) return v[i - 1] + (v[i] - v[i - 1]) * (dist - AT[i - 1]) / (AT[i] - AT[i - 1]);
        return v[AT.length - 1];
    }
}
