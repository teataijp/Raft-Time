package com.raftime.endlessocean.session;

import com.raftime.endlessocean.EOConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Fewer sea serpents of Ice and Fire, an optional mod of which nothing is needed here but the name. It places them while a chunk is made, one try
 * in each chunk of ocean, without any spawn event. So the region that takes new creatures asks here (SerpentMixin), and besides it only spawns by
 * nature. Saved, bred, summoned ones and those from eggs and spawners pass neither way and are never touched.
 */
public final class Serpents {
    private Serpents() {}
    private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("iceandfire", "sea_serpent");
    /** For the test: asked and let through while chunks were made. */
    public static final java.util.concurrent.atomic.AtomicInteger ASKED = new java.util.concurrent.atomic.AtomicInteger(), KEPT = new java.util.concurrent.atomic.AtomicInteger();
    public static boolean is(Entity e) { return KIND.equals(EntityType.getKey(e.getType())); }

    /** Whether a creature that belongs to a new chunk may stay. The seed and the chunk decide, so a seed always gives the same world, and a lower share only takes serpents away. */
    public static boolean made(long seed, Entity e) { if (!is(e)) return true; ASKED.incrementAndGet(); boolean ok = keep(seed, e.getBlockX() >> 4, e.getBlockZ() >> 4, EOConfig.SERPENTS.get()); if (ok) KEPT.incrementAndGet(); return ok; }
    public static boolean keep(long seed, int x, int z, double share) {
        if (share >= 1) return true; long h = seed ^ 0x5E4A5E49E27L; h = mix(h + x * 0x9E3779B97F4A7C15L); h = mix(h + z * 0xC2B2AE3D27D4EB4FL); return (h >>> 11) * 0x1.0p-53 < share;
    }
    private static long mix(long h) { h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L; h = (h ^ h >>> 27) * 0x94D049BB133111EBL; return h ^ h >>> 31; }

    /** The mod has no such spawns itself, but a pack may add them. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void spawns(FinalizeSpawnEvent e) { if (e.getSpawnType() == MobSpawnType.NATURAL && is(e.getEntity()) && e.getLevel().getRandom().nextDouble() >= EOConfig.SERPENTS.get()) e.setSpawnCancelled(true); }
}
