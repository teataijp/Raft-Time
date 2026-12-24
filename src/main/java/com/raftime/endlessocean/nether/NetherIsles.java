package com.raftime.endlessocean.nether;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.util.*;

/** The Nether of an ocean world: open lava with islands, under the usual bedrock roof. Worlds that existed before keep their Nether. */
public final class NetherIsles {
    private NetherIsles() {}
    /** First block of air over the lava. */
    public static final int LEVEL = 32;
    /** Soul Terraces lie at the middle, because the first portal of a world is built near the start island and should lead to land. */
    public static final Sea SEA = new Sea("nether", LEVEL, Mat.LAVA, 700, 2600, new IsleType[][]{IsleType.group(6)}, new double[]{1}, .05f, IsleType.group(7), new IsleType[0], IsleType.SOUL_TERRACES, null, 5, 121, true, NetherIsles::bed);

    /** Eight to twenty blocks of lava over netherrack, with banks that nearly reach the surface. */
    private static double bed(double x, double z, long seed) { return Math.max(-25, Math.min(-3, -14 + 7 * Grid.fbm(x / 170, z / 170, seed + 3, 3) + 3 * Grid.fbm(x / 28, z / 28, seed + 4, 3))); }

    /** Called while the Nether is being set up; null leaves it as it is. */
    public static RandomState create(ServerLevel level, NoiseGeneratorSettings s, HolderGetter<NormalNoise.NoiseParameters> noises, long seed) {
        if (!Isles.ocean(level)) return null;
        Atlas a = new Atlas(seed ^ 0x4E657468L, SEA); RandomState r = RandomState.create(NetherRouter.reshape(s, a), noises, seed); Isles.register(r, a, level); Isles.LOG.info("[Isles] the Nether is a lava ocean"); return r;
    }

    /** Buildings for one flat place, best first: every second place leads with a fortress or a bastion, because the game needs both, and the rest are drawn by weight. */
    public static List<StructureSet.StructureSelectionEntry> rank(List<StructureSet.StructureSelectionEntry> all, List<Double> weights, Isle.Site site, RandomSource r) {
        record Scored(StructureSet.StructureSelectionEntry e, double s) {} List<Scored> l = new ArrayList<>(); double luck = r.nextDouble(), big = site.room() >= 24 ? .85 : .5; boolean fort = luck < big * .55, bastion = !fort && luck < big;
        for (int i = 0; i < all.size(); i++) { String n = all.get(i).structure().unwrapKey().map(k -> k.location().getPath()).orElse(""); double s = Math.pow(r.nextDouble(), 1 / Math.max(1e-3, weights.get(i))); if (fort && n.contains("fortress") || bastion && n.contains("bastion")) s += 2; l.add(new Scored(all.get(i), s)); }
        l.sort(Comparator.comparingDouble(q -> -q.s)); return l.stream().limit(14).map(Scored::e).toList();
    }
}
