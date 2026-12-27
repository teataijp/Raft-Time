package com.raftime.endlessocean.skill;

import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** The ground somebody stands on: the world, or a ship that carries every place on her along. at and the ways given to it are in its own measure. */
public record Spot(UUID ship, Vec3 at) {
    private static Pose3dc pose(SubLevel s) { return s instanceof ServerSubLevel v ? v.logicalPose() : s.logicalPose(); }
    public static Spot under(LivingEntity e) { SubLevel s = Ships.under(e); return s == null ? new Spot(null, e.position()) : new Spot(s.getUniqueId(), Ships.toLocal(pose(s), e.position())); }
    /** The same ground with another place on it, given in the world. */
    public Spot on(Level l, Vec3 world) { SubLevel s = sub(l); return s == null ? new Spot(null, world) : new Spot(ship, Ships.toLocal(pose(s), world)); }
    public Spot to(Vec3 local) { return new Spot(ship, local); }
    public SubLevel sub(Level l) { return ship == null ? null : Ships.byId(l, ship); }
    /** Where it is in the world now. A ship that has gone leaves its last places behind, far away, where nobody is. */
    public Vec3 world(Level l) { SubLevel s = sub(l); return s == null ? at : Ships.toWorld(pose(s), at); }
    public Vec3 local(Level l, Vec3 world) { SubLevel s = sub(l); return s == null ? world : Ships.toLocal(pose(s), world); }
    public Vec3 way(Level l, Vec3 local) { SubLevel s = sub(l); return s == null ? local : Ships.dirToWorld(pose(s), local); }
    public Vec3 wayIn(Level l, Vec3 world) { SubLevel s = sub(l); return s == null ? world : Ships.dirToLocal(pose(s), world); }

    /** Room for somebody at the height of these feet or a step up or down, or null. */
    static Vec3 foot(ServerLevel l, double x, double y, double z, int up, int down) {
        for (int k = 0; k <= Math.max(up, down); k++) for (int s = -1; s <= 1; s += 2) { if (k == 0 && s > 0 || s > 0 && k > up || s < 0 && k > down) continue; BlockPos p = BlockPos.containing(x, y + 0.3 + s * k, z); if (ShipSpots.standable(l, p)) return new Vec3(x, p.getY() + sink(l, p), z); } return null;
    }
    /** A slab or carpet under the feet. */
    private static double sink(ServerLevel l, BlockPos p) { var s = l.getBlockState(p).getCollisionShape(l, p); return s.isEmpty() ? 0 : s.max(net.minecraft.core.Direction.Axis.Y); }
}
