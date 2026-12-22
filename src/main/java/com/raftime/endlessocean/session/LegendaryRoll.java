package com.raftime.endlessocean.session;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.raftime.endlessocean.*;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.*;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Loot condition: the chance of a legendary find. Rare near home, common once the crew is 4,000 blocks out. */
public record LegendaryRoll(String source) implements LootItemCondition {
    public static final MapCodec<LegendaryRoll> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Codec.STRING.fieldOf("source").forGetter(LegendaryRoll::source)).apply(i, LegendaryRoll::new));
    public static final double FAR = 4000, FARTHEST = 10000;
    @Override public LootItemConditionType getType() { return Reg.LEGENDARY_ROLL.get(); }

    @Override
    public boolean test(LootContext c) {
        Vec3 o = c.getParamOrNull(LootContextParams.ORIGIN);
        if (o == null || !Adventure.isPreset(c.getLevel())) return false;
        AdventureData d = AdventureData.get(c.getLevel().getServer());
        return c.getRandom().nextDouble() * 100 < chance(source, Math.hypot(o.x - d.spawnX, o.z - d.spawnZ));
    }

    /** Percent: one value inside 4,000 blocks, a jump there, then a steady climb to 10,000. */
    public static double chance(String source, double dist) {
        List<? extends Double> v = switch (source) { case "island_main" -> EOConfig.L_ISLAND_MAIN.get(); case "island" -> EOConfig.L_ISLAND.get(); case "wreck_main" -> EOConfig.L_WRECK_MAIN.get(); default -> EOConfig.L_WRECK.get(); };
        if (v.size() < 3) return v.isEmpty() ? 0 : v.get(0);
        if (dist < FAR) return v.get(0);
        return v.get(1) + (v.get(2) - v.get(1)) * Math.min(1, (dist - FAR) / (FARTHEST - FAR));
    }
}
