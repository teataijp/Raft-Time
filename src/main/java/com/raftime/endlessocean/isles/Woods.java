package com.raftime.endlessocean.isles;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.foliageplacers.BushFoliagePlacer;

import java.util.concurrent.atomic.AtomicInteger;

/** Tells a tree from the other things a biome grows. */
public final class Woods {
    private Woods() {}
    /** Trees of the pack that were not grown because the wood there is ours. */
    public static final AtomicInteger KEPT_OUT = new AtomicInteger();
    /** The game's trees and those of mods that use its pattern, or name what they grow a tree. Bushes, huge mushrooms and fallen logs are none; neither are lists of features, whose trees are asked for one by one. */
    public static boolean tree(ConfiguredFeature<?, ?> f) {
        if (f.config() instanceof TreeConfiguration t) return !(t.foliagePlacer instanceof BushFoliagePlacer); if (f.feature() instanceof TreeFeature) return true;
        var k = BuiltInRegistries.FEATURE.getKey(f.feature()); String n = ((k == null ? "" : k.getPath()) + " " + f.feature().getClass().getSimpleName()).toLowerCase(java.util.Locale.ROOT);
        return n.contains("tree") && !n.contains("fallen") && !n.contains("street") && !n.contains("selector");
    }
}
