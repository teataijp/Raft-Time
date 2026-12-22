package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.block.RaftCoreBlock;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.AdventureData;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePrePhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Arcade boat handling on top of Sable's rigid bodies. Every physics substep the vessel is given the velocity it should
 * have; Sable still resolves contacts, so shores stop or deflect it. Mass and size never enter the handling maths.
 */
public final class ShipPhysics {
    public static final String WATERLINE = "eo_waterline";
    private static final double GRAVITY = 11.0;

    /** Per-vessel values that only matter while it is loaded. */
    private static final class Body { Vector3d commanded; double slipX, slipZ; int impactCooldown; long lastTick; }
    private static final Map<UUID, Body> BODIES = new HashMap<>();

    private ShipPhysics() {}
    public static void clear() { BODIES.clear(); }

    public static void onPhysics(ForgeSablePrePhysicsTickEvent e) {
        ServerLevel level = e.getPhysicsSystem().getLevel();
        if (level.getServer().overworld() == null) return;
        if (level.dimension() != Level.OVERWORLD || !Ocean.of(level).active) return;
        AdventureData data = AdventureData.get(level.getServer());
        SubLevelContainer c = SubLevelContainer.getContainer((Level) level);
        if (c == null) return;
        ServerSubLevel ship = (ServerSubLevel) Ships.byId(level, data.shipId);
        if (ship != null && !ship.isRemoved()) stepShip(level, data, ship, e);
        for (UUID id : data.derelicts) {
            ServerSubLevel d = (ServerSubLevel) Ships.byId(level, id);
            if (d != null && !d.isRemoved() && d != ship) stepDerelict(level, d, e);
        }
    }

    private static void stepShip(ServerLevel level, AdventureData data, ServerSubLevel ship, ForgeSablePrePhysicsTickEvent e) {
        BlockState core = level.getBlockState(data.corePos);
        if (!(core.getBlock() instanceof RaftCoreBlock)) return;
        Direction f = core.getValue(RaftCoreBlock.FACING);
        Vec3 ref = new Vec3(data.corePos.getX() + 0.5, data.corePos.getY() + 0.5, data.corePos.getZ() + 0.5);
        RigidBodyHandle h = e.getPhysicsSystem().getPhysicsHandle(ship);
        Body b = BODIES.computeIfAbsent(ship.getUniqueId(), k -> new Body());
        double yaw = heading(ship.logicalPose(), f);

        // what did contacts do to the velocity we asked for last substep?
        if (b.commanded != null) {
            Vector3d v = h.getLinearVelocity(new Vector3d());
            double dx = b.commanded.x - v.x, dz = b.commanded.z - v.z, lost = Math.sqrt(dx * dx + dz * dz);
            if (lost > 0.6) {
                double fx = Math.sin(yaw), fz = Math.cos(yaw);
                double along = dx * fx + dz * fz;
                if (Math.signum(along) == Math.signum(data.speed)) data.speed -= Math.signum(data.speed) * Math.min(Math.abs(data.speed), Math.abs(along) * 0.6);
                if (lost > EOConfig.IMPACT_SPEED.get() && level.getGameTime() - b.lastTick > 20) {
                    b.lastTick = level.getGameTime();
                    ShipDurability.collision(level, ship, new Vec3(dx / lost, 0, dz / lost), lost);
                }
                data.setDirty();
            }
        }

        Ocean o = Ocean.of(level);
        double vx, vz, turn;
        if (data.anchorDown && data.anchorProgress >= 1) {
            Vec3 w = Ships.toWorld(ship.logicalPose(), ref);
            vx = clamp((data.anchorX - w.x) * 2, 4); vz = clamp((data.anchorZ - w.z) * 2, 4);
            turn = clamp(wrap(data.anchorYaw - yaw) * 2, 1);
        } else {
            vx = Math.sin(yaw) * data.speed + o.state.currentX;
            vz = Math.cos(yaw) * data.speed + o.state.currentZ;
            turn = data.yawRate;
        }
        drive(level, ship, h, b, ref, f, yaw, vx, vz, turn, Math.toRadians(9 + 7 * o.state.storm), e.getTimeStep());
    }

    private static void stepDerelict(ServerLevel level, ServerSubLevel d, ForgeSablePrePhysicsTickEvent e) {
        CompoundTag tag = d.getUserDataTag();
        BoundingBox3ic bb = d.getPlot().getBoundingBox();
        if (bb == null || bb.maxX() < bb.minX()) return;
        double line = tag != null && tag.contains(WATERLINE) ? tag.getDouble(WATERLINE) : bb.minY() + 1.4;
        Vec3 ref = new Vec3((bb.minX() + bb.maxX() + 1) / 2.0, line, (bb.minZ() + bb.maxZ() + 1) / 2.0);
        Body b = BODIES.computeIfAbsent(d.getUniqueId(), k -> new Body());
        RigidBodyHandle h = e.getPhysicsSystem().getPhysicsHandle(d);
        if (b.commanded != null) {
            // being shoved by the crew's ship leaves a slip that fades, so wrecks drift when pushed
            Vector3d v = h.getLinearVelocity(new Vector3d());
            b.slipX += clamp(v.x - b.commanded.x, 3) * 0.5; b.slipZ += clamp(v.z - b.commanded.z, 3) * 0.5;
        }
        double fade = Math.pow(0.6, e.getTimeStep());
        b.slipX = clamp(b.slipX * fade, 4); b.slipZ = clamp(b.slipZ * fade, 4);
        Ocean o = Ocean.of(level);
        double yaw = heading(d.logicalPose(), Direction.SOUTH);
        drive(level, d, h, b, ref, Direction.SOUTH, yaw, o.state.currentX + b.slipX, o.state.currentZ + b.slipZ, 0, Math.toRadians(8), e.getTimeStep());
    }

    private static void drive(ServerLevel level, ServerSubLevel sub, RigidBodyHandle h, Body body, Vec3 ref, Direction f, double yaw,
                              double vx, double vz, double turn, double maxTilt, double dt) {
        Pose3dc pose = sub.logicalPose();
        Vec3 w = Ships.toWorld(pose, ref);
        BoundingBox3ic bb = sub.getPlot().getBoundingBox();
        double theta = yaw - Math.atan2(f.getStepX(), f.getStepZ());
        double cos = Math.cos(theta), sin = Math.sin(theta);
        double x0 = Math.min(bb.minX() - ref.x, -1.5), x1 = Math.max(bb.maxX() + 1 - ref.x, 1.5);
        double z0 = Math.min(bb.minZ() - ref.z, -1.5), z1 = Math.max(bb.maxZ() + 1 - ref.z, 1.5);
        Ocean ocean = Ocean.of(level);
        int n = 5;
        double mean = 0, sx = 0, sz = 0, sxx = 0, szz = 0, mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
        for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) {
            double lx = x0 + (x1 - x0) * i / (n - 1), lz = z0 + (z1 - z0) * k / (n - 1);
            double s = ocean.surface(level, w.x + lx * cos + lz * sin, w.z - lx * sin + lz * cos, 0);
            mean += s; sx += s * (lx - mx); sz += s * (lz - mz); sxx += (lx - mx) * (lx - mx); szz += (lz - mz) * (lz - mz);
        }
        mean /= n * n; sx /= sxx; sz /= szz;
        // the fitted plane evaluated at the core
        double targetY = mean - sx * mx - sz * mz;
        double slope = Math.sqrt(sx * sx + sz * sz), limit = Math.tan(maxTilt);
        if (slope > limit) { sx *= limit / slope; sz *= limit / slope; targetY = mean - sx * mx - sz * mz; }
        Vector3d normal = new Vector3d(-sx, 1, -sz).normalize();
        Quaterniond want = new Quaterniond().rotateY(theta).mul(new Quaterniond().rotationTo(new Vector3d(0, 1, 0), normal));
        Quaterniond err = want.mul(new Quaterniond(pose.orientation()).conjugate(), new Quaterniond()).normalize();
        if (err.w < 0) err.set(-err.x, -err.y, -err.z, -err.w);
        double half = Math.acos(Math.min(1, err.w)), sinHalf = Math.sin(half);
        Vector3d spin = sinHalf < 1e-6 ? new Vector3d() : new Vector3d(err.x, err.y, err.z).mul(2 * half / sinHalf * 4.0);
        spin.y += turn;
        double vy = clamp((targetY - w.y) * 5.0, 14);
        Vector3d v = new Vector3d(vx, vy, vz);
        Vector3d arm = new Vector3d(pose.position()).sub(w.x, w.y, w.z);
        v.add(spin.cross(arm, new Vector3d()));
        body.commanded = new Vector3d(v);
        Vector3d dv = v.sub(h.getLinearVelocity(new Vector3d()), new Vector3d()).add(0, GRAVITY * dt, 0);
        Vector3d dw = spin.sub(h.getAngularVelocity(new Vector3d()), new Vector3d());
        if (Double.isFinite(dv.lengthSquared()) && Double.isFinite(dw.lengthSquared())) h.addLinearAndAngularVelocity(dv, dw);
    }

    /** Compass heading as atan2(x, z). Increasing values turn the bow to port (left). */
    public static double heading(Pose3dc pose, Direction f) {
        Vec3 d = Ships.dirToWorld(pose, new Vec3(f.getStepX(), 0, f.getStepZ()));
        return Math.atan2(d.x, d.z);
    }

    public static double shipHeading(Level level, AdventureData data, SubLevel ship) {
        BlockState core = level.getBlockState(data.corePos);
        return heading(ship.logicalPose(), core.getBlock() instanceof RaftCoreBlock ? core.getValue(RaftCoreBlock.FACING) : Direction.SOUTH);
    }

    static double clamp(double v, double m) { return Math.max(-m, Math.min(m, v)); }
    public static double wrap(double a) { while (a > Math.PI) a -= 2 * Math.PI; while (a < -Math.PI) a += 2 * Math.PI; return a; }
}
