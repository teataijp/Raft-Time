package com.raftime.endlessocean.nether;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.Anchor;
import com.raftime.endlessocean.ship.ShipPhysics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.*;

/** The lava ocean at play: where it is, and the falls that push whatever floats away from their foot. */
public final class NetherSea {
    private NetherSea() {}
    /** First block of air over the lava, and the height of its surface. */
    public static final int SEA = NetherIsles.LEVEL; public static final double SURFACE = SEA - .11;
    /** Push at the very foot of a fall, in blocks per second squared. */
    private static final double FORCE = 3.2;
    private static final Map<Isle, double[][]> FALLS = Collections.synchronizedMap(new WeakHashMap<>());

    /** Once, when the mod is set up. */
    public static void init() { ShipPhysics.addField(NetherSea::push); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { FALLS.clear(); }

    /** Server only: whether this level is one of our lava oceans. */
    public static boolean isLavaOcean(Level l) { return l.dimension() == Level.NETHER && Isles.of(l) != null; }

    /** Acceleration away from the falls near a point, zero nearly everywhere. Never builds an island. */
    public static Vec3 push(ServerLevel l, double x, double z) {
        if (l.dimension() != Level.NETHER) return Vec3.ZERO; Atlas a = Isles.of(l); if (a == null) return Vec3.ZERO; double px = 0, pz = 0;
        for (Isle i : a.near(Mth.floor(x), Mth.floor(z), 330)) {
            double[][] f = FALLS.get(i); if (f == null) { List<Isle.Place> p = i.placesNow(); if (p == null) continue; f = p.stream().filter(q -> q.kind().equals(Anchor.HOOK) && q.arg().equals("falls")).map(q -> new double[]{q.pos().getX() + .5, q.pos().getZ() + .5, q.r()}).toArray(double[][]::new); FALLS.put(i, f); }
            for (double[] q : f) { double dx = x - q[0], dz = z - q[1], d = Math.sqrt(dx * dx + dz * dz); if (d >= q[2]) continue; double k = 1 - d / q[2]; k = FORCE * k * (2 - k); if (d < .5) { dx = x - i.x; dz = z - i.z; d = Math.max(.5, Math.sqrt(dx * dx + dz * dz)); } px += dx / d * k; pz += dz / d * k; }
        }
        return px == 0 && pz == 0 ? Vec3.ZERO : new Vec3(px, 0, pz);
    }

    /** Boats and swimmers feel it too. A boat is steered by its player's own game, so it gets a new speed four times a second instead of a push. */
    @SubscribeEvent
    public static void drift(EntityTickEvent.Post e) {
        Entity n = e.getEntity(); boolean boat = n instanceof Boat; if (!boat && !(n instanceof LivingEntity) || n.tickCount % 5 != 0 || !(n.level() instanceof ServerLevel l) || l.dimension() != Level.NETHER || n.getY() > SEA + 1.5 || n.getY() < SEA - 6 || n.isPassenger()) return;
        if (!boat && !n.isInLava()) return; Vec3 p = push(l, n.getX(), n.getZ()); if (p == Vec3.ZERO) return;
        Vec3 v = n.getControllingPassenger() instanceof Player || n instanceof Player ? new Vec3(n.getX() - n.xo, n.getDeltaMovement().y, n.getZ() - n.zo) : n.getDeltaMovement(); n.setDeltaMovement(v.add(p.scale(5 / 400.0))); n.hurtMarked = true;
        if (l.random.nextInt(3) == 0) l.sendParticles(ParticleTypes.LAVA, n.getX(), SEA, n.getZ(), 2, .6, .1, .6, 0);
    }
}
