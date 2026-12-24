package com.raftime.endlessocean.nether;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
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

    /** Buildings for one flat place, best first. A mainland always has a fortress over its harbour shallows and a bastion on its plain; small islands may get a bastion, but a fortress would bury them. */
    public static List<StructureSet.StructureSelectionEntry> rank(Atlas a, List<StructureSet.StructureSelectionEntry> all, List<Double> weights, Isle.Site site, RandomSource r) {
        record Scored(StructureSet.StructureSelectionEntry e, double s) {} List<Scored> l = new ArrayList<>(); Isle i = a.isle(site.x(), site.z()); int n = i == null || i.type.group != 7 ? -1 : i.sites(a).indexOf(site); boolean fort = n == 0, bastion = n == 1 || n < 0 && r.nextFloat() < .3f;
        for (int k = 0; k < all.size(); k++) { String name = all.get(k).structure().unwrapKey().map(q -> q.location().getPath()).orElse(""); if (n < 0 && name.contains("fortress")) continue; double s = Math.pow(r.nextDouble(), 1 / Math.max(1e-3, weights.get(k))); if (name.contains("ruined_portal") || name.contains("fossil")) s *= .35; if (fort && name.contains("fortress") || bastion && name.contains("bastion")) s += 2; l.add(new Scored(all.get(k), s)); }
        l.sort(Comparator.comparingDouble(q -> -q.s)); return l.stream().limit(14).map(Scored::e).toList();
    }

    /** The game heaps rock round buildings that expect to be buried. In open air that leaves slabs hanging over them: whatever nobody drew and nothing holds up goes. */
    public static void tidy(Atlas a, ChunkAccess c) {
        if (a.sea != SEA) return; int x0 = c.getPos().getMinBlockX(), z0 = c.getPos().getMinBlockZ(); BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) { boolean gap = false; for (int y = LEVEL + 1; y < 112; y++) { if (c.getBlockState(p.set(x0 + x, y, z0 + z)).isAir()) gap = true; else if (a.solid(x0 + x, y, z0 + z) > 0) gap = false; else if (gap) c.setBlockState(p, Blocks.AIR.defaultBlockState(), false); } }
    }
}
