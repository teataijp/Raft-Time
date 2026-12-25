package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.ocean.Ocean;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Helpers shared by both sides for working with moving block structures. */
public final class Ships {
    private static final Map<UUID, HullProfile> SERVER = new ConcurrentHashMap<>(), CLIENT = new ConcurrentHashMap<>();

    private Ships() {}

    public static HullProfile profile(SubLevel sub) {
        Map<UUID, HullProfile> map = sub.getLevel().isClientSide ? CLIENT : SERVER;
        HullProfile p = map.get(sub.getUniqueId());
        // blocks that arrive with a loading chunk may never be reported as changes, but they do move the bounds
        BoundingBox3ic b = sub.getPlot().getBoundingBox();
        boolean none = b == null || b.maxX() < b.minX();
        if (p == null || (none ? p != HullProfile.EMPTY : p.minX != b.minX() || p.minZ != b.minZ() || p.sizeX != b.maxX() - b.minX() + 1 || p.sizeZ != b.maxZ() - b.minZ() + 1)) { p = HullProfile.build(sub, plugs(sub)); if (sub.getLevel().isClientSide) p.flood = FLOOD.getOrDefault(sub.getUniqueId(), Float.NaN); map.put(sub.getUniqueId(), p); }
        return p;
    }

    // what the server told this client about leaks; the server itself asks the fleet
    private static final Map<UUID, LongOpenHashSet> HOLES = new ConcurrentHashMap<>(); private static final Map<UUID, Float> FLOOD = new ConcurrentHashMap<>();
    private static LongSet plugs(SubLevel sub) {
        if (sub.getLevel().isClientSide) { LongOpenHashSet h = HOLES.get(sub.getUniqueId()); return h == null ? LongSets.EMPTY_SET : h; }
        Vessel v = Fleet.of(sub); return v == null ? LongSets.EMPTY_SET : v.holes;
    }
    /** Client only: holes and the height of the water in the hold, as last reported. */
    public static void leaks(UUID id, long[] holes, float flood) {
        LongOpenHashSet h = new LongOpenHashSet(holes), old = HOLES.put(id, h); if (!h.equals(old)) CLIENT.remove(id);
        FLOOD.put(id, flood); HullProfile p = CLIENT.get(id); if (p != null) p.flood = flood;
    }

    public static void invalidate(SubLevel sub) {
        if (sub.getUniqueId() != null) (sub.getLevel().isClientSide ? CLIENT : SERVER).remove(sub.getUniqueId());
    }

    public static void clear(boolean client) { (client ? CLIENT : SERVER).clear(); if (client) { HOLES.clear(); FLOOD.clear(); } }

    public static SubLevel byId(Level level, UUID id) {
        if (id == null) return null;
        SubLevelContainer c = SubLevelContainer.getContainer(level);
        return c == null ? null : c.getSubLevel(id);
    }

    public static Vec3 toWorld(Pose3dc pose, Vec3 local) {
        Vector3d v = pose.transformPosition(new Vector3d(local.x, local.y, local.z));
        return new Vec3(v.x, v.y, v.z);
    }

    public static Vec3 toLocal(Pose3dc pose, Vec3 world) {
        Vector3d v = pose.transformPositionInverse(new Vector3d(world.x, world.y, world.z));
        return new Vec3(v.x, v.y, v.z);
    }

    public static Vec3 dirToWorld(Pose3dc pose, Vec3 dir) {
        Vector3d v = pose.orientation().transform(new Vector3d(dir.x, dir.y, dir.z));
        return new Vec3(v.x, v.y, v.z);
    }

    public static Vec3 dirToLocal(Pose3dc pose, Vec3 dir) {
        Vector3d v = pose.orientation().transformInverse(new Vector3d(dir.x, dir.y, dir.z));
        return new Vec3(v.x, v.y, v.z);
    }

    /** World position of a block that may live on a ship. */
    public static Vec3 worldCenter(Level level, BlockPos pos) {
        return Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(pos));
    }

    public static SubLevel containing(Level level, BlockPos pos) { return Sable.HELPER.getContaining(level, pos); }

    /** The structure an entity stands on or rides, falling back to one whose hull covers it. */
    public static SubLevel under(Entity e) {
        SubLevel s = Sable.HELPER.getTrackingOrVehicleSubLevel(e);
        // whoever slept while the ship was put away and brought back may still hold on to the structure as it was
        return s != null && !s.isRemoved() ? s : over(e.level(), e.position());
    }

    /** True for the far-off coordinates where vessels keep their blocks. */
    public static boolean isStorage(Level level, Vec3 p) { return containing(level, BlockPos.containing(p)) != null; }

    public static SubLevel over(Level level, Vec3 world) {
        BoundingBox3d box = new BoundingBox3d(world.x - 0.5, world.y - 3, world.z - 0.5, world.x + 0.5, world.y + 1, world.z + 0.5);
        for (SubLevel s : Sable.HELPER.getAllIntersecting(level, box)) {
            Vec3 l = toLocal(s.logicalPose(), world);
            if (profile(s).covers(l.x, l.z)) return s;
        }
        return null;
    }

    /** True when some hull keeps the sea away from this world position. */
    public static boolean isDry(Level level, Vec3 world, float partial) {
        BoundingBox3d box = new BoundingBox3d(world.x - 0.1, world.y - 0.1, world.z - 0.1, world.x + 0.1, world.y + 0.1, world.z + 0.1);
        for (SubLevel s : Sable.HELPER.getAllIntersecting(level, box)) if (dryIn(s, level, world, partial)) return true;
        SubLevel below = over(level, world);
        return below != null && dryIn(below, level, world, partial);
    }

    private static boolean dryIn(SubLevel s, Level level, Vec3 world, float partial) {
        Vec3 l = toLocal(s.logicalPose(), world);
        double surface = Ocean.of(level).surface(level, world.x, world.z, partial);
        // the deck is close to level, so the vertical gap carries over to local space
        return profile(s).isDry(l.x, l.y + 0.05, l.z, l.y + (surface - world.y));
    }

    /** World height of the water in the hold this point is in, or NaN where there is none. */
    public static double holdWater(Level level, Vec3 world) {
        SubLevel s = over(level, world); if (s == null) return Double.NaN;
        HullProfile p = profile(s); if (Float.isNaN(p.flood)) return Double.NaN;
        Vec3 l = toLocal(s.logicalPose(), world); return p.inHold(l.x, l.y, l.z) && p.flood > l.y - 2 ? world.y + p.flood - l.y : Double.NaN;
    }
}
