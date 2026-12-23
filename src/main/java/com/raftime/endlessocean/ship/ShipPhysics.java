package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.block.RaftCoreBlock;
import com.raftime.endlessocean.ocean.*;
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
    private static final class Body { Vector3d commanded; double slipX, slipZ, sink, pinned, vy; final Vector3d spin = new Vector3d(); int impactCooldown; long lastTick; }
    private static final Map<UUID, Body> BODIES = new HashMap<>();

    private ShipPhysics() {}
    public static void clear() { BODIES.clear(); com.raftime.endlessocean.session.StormDanger.clear(); }

    /** A gust leans on a vessel: a sideways slip in blocks per second that fades over a couple of seconds. */
    public static void shove(UUID id, double x, double z) { Body b = BODIES.computeIfAbsent(id, k -> new Body()); b.slipX = clamp(b.slipX + x, 2); b.slipZ = clamp(b.slipZ + z, 2); }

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
            if (d != null && !d.isRemoved() && d != ship) stepDerelict(level, data, d, ship, e);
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
        double vx, vz, turn, ease = Math.pow(0.45, e.getTimeStep());
        b.slipX *= ease; b.slipZ *= ease;
        if (data.anchorDown && data.anchorProgress >= 1) {
            Vec3 w = Ships.toWorld(ship.logicalPose(), ref);
            vx = clamp((data.anchorX - w.x) * 2, 4); vz = clamp((data.anchorZ - w.z) * 2, 4);
            turn = clamp(wrap(data.anchorYaw - yaw) * 2, 1);
        } else {
            vx = Math.sin(yaw) * data.speed + o.state.currentX + b.slipX;
            vz = Math.cos(yaw) * data.speed + o.state.currentZ + b.slipZ;
            turn = data.yawRate;
        }
        drive(level, ship, h, b, ref, f, yaw, vx, vz, turn, Math.toRadians(9 + (data.bossStorm ? 7 : 13) * o.state.storm), e.getTimeStep(), 0);
    }

    private static void stepDerelict(ServerLevel level, AdventureData data, ServerSubLevel d, ServerSubLevel ship, ForgeSablePrePhysicsTickEvent e) {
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
        double yaw = heading(d.logicalPose(), Direction.SOUTH), dt = e.getTimeStep(), px = 0, pz = 0;
        int[] touch = ship == null ? new int[2] : touching(d, ship);
        boolean moving = Math.abs(data.speed) > 1.5;
        // a crew that moored alongside to search it is left in peace
        boolean visited = !moving && level.players().stream().anyMatch(p -> Ships.under(p) == d);
        boolean contact = touch[0] > 0 && (!visited || touch[1] > 0);
        if (contact) {
            Vec3 at = Ships.toWorld(d.logicalPose(), ref), core = Ships.toWorld(ship.logicalPose(), centre(ship)), out = at.subtract(core).multiply(1, 0, 1);
            if (moving) {
                double y = shipHeading(level, data, ship); Vec3 f = new Vec3(Math.sin(y), 0, Math.cos(y)), across = new Vec3(-f.z, 0, f.x);
                double k = out.dot(across) < 0 ? -1 : 1;
                out = across.scale(k); px = f.x * data.speed * 0.4; pz = f.z * data.speed * 0.4;
            }
            out = out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize();
            double push = touch[1] > 0 ? 4 : 2; px += out.x * push; pz += out.z * push;
            // keep a little way on afterwards, so it does not settle back against the hull
            b.slipX += (out.x * 1.6 - b.slipX) * Math.min(1, dt * 2); b.slipZ += (out.z * 1.6 - b.slipZ) * Math.min(1, dt * 2);
            b.pinned += dt;
        } else b.pinned = Math.max(0, b.pinned - dt * 2);
        // still caught after a second of being pushed aside: let the hull ride over it
        boolean above = contact && Ships.toWorld(d.logicalPose(), new Vec3(ref.x, bb.minY(), ref.z)).y > Ships.worldCenter(level, data.corePos).y;
        if (contact && b.pinned > 1 && !above) {
            double limit = Math.max(0, bb.maxY() + 1 - line) + 3, floor = depth(level, Ships.toWorld(d.logicalPose(), ref)) - (line - bb.minY()) - 0.5;
            b.sink = Math.min(b.sink + 4 * dt, Math.max(0, Math.min(limit, floor)));
        } else if (!contact) b.sink = Math.max(0, b.sink - 1.5 * dt);
        drive(level, d, h, b, ref, Direction.SOUTH, yaw, o.state.currentX + b.slipX + px, o.state.currentZ + b.slipZ + pz, 0, Math.toRadians(8), dt, b.sink);
    }

    private static Vec3 centre(ServerSubLevel s) { BoundingBox3ic b = s.getPlot().getBoundingBox(); return new Vec3((b.minX() + b.maxX() + 1) / 2.0, b.minY(), (b.minZ() + b.maxZ() + 1) / 2.0); }

    private static double depth(ServerLevel l, Vec3 at) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(); int n = 0;
        while (n < 40 && l.getBlockState(p.set(Math.floor(at.x), 62 - n, Math.floor(at.z))).getFluidState().is(net.minecraft.tags.FluidTags.WATER)) n++;
        return n;
    }

    /** Columns of a derelict that are within a block of the ship, and columns that overlap it outright. */
    public static int[] touching(ServerSubLevel d, ServerSubLevel ship) {
        int[] n = new int[2];
        var x = d.boundingBox(); var y = ship.boundingBox();
        if (x.maxX() + 1.5 < y.minX() || y.maxX() + 1.5 < x.minX() || x.maxZ() + 1.5 < y.minZ() || y.maxZ() + 1.5 < x.minZ()) return n;
        HullProfile a = Ships.profile(d), b = Ships.profile(ship);
        double line = d.getPlot().getBoundingBox().minY();
        for (int i = 0; i < a.sizeX; i++) for (int k = 0; k < a.sizeZ; k++) {
            double lx = a.minX + i + 0.5, lz = a.minZ + k + 0.5;
            if (!a.covers(lx, lz)) continue;
            Vec3 c = Ships.toLocal(ship.logicalPose(), Ships.toWorld(d.logicalPose(), new Vec3(lx, line, lz)));
            if (b.covers(c.x, c.z)) { n[0]++; n[1]++; } else if (b.covers(c.x + 1, c.z) || b.covers(c.x - 1, c.z) || b.covers(c.x, c.z + 1) || b.covers(c.x, c.z - 1)) n[0]++;
        }
        return n;
    }

    private static void drive(ServerLevel level, ServerSubLevel sub, RigidBodyHandle h, Body body, Vec3 ref, Direction f, double yaw,
                              double vx, double vz, double turn, double maxTilt, double dt, double sink) {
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
        // a deep trough over shallow ground must not set the keel down on the bed
        if (targetY < WaveModel.SEA_SURFACE - 3) targetY = Math.max(targetY, Math.min(WaveModel.SEA_SURFACE - 3, 63 - depth(level, w) + ref.y - bb.minY() + 0.6));
        Vector3d normal = new Vector3d(-sx, 1, -sz).normalize();
        Quaterniond want = new Quaterniond().rotateY(theta).mul(new Quaterniond().rotationTo(new Vector3d(0, 1, 0), normal));
        Quaterniond err = want.mul(new Quaterniond(pose.orientation()).conjugate(), new Quaterniond()).normalize();
        if (err.w < 0) err.set(-err.x, -err.y, -err.z, -err.w);
        double half = Math.acos(Math.min(1, err.w)), sinHalf = Math.sin(half);
        // No part of the deck may drop away faster than people fall (32 blocks/s2), or a steep crest throws them off.
        // So heave and tilt both gather speed gradually, and tilt slows down in time instead of overshooting.
        double gain = Math.max(0.5, 10 / Math.hypot(Math.max(-x0, x1), Math.max(-z0, z1))), rate = Math.min(8 * half, 0.8 * Math.sqrt(4 * gain * half));
        Vector3d tip = sinHalf < 1e-6 ? new Vector3d() : new Vector3d(err.x, err.y, err.z).mul(rate / sinHalf);
        tip.sub(body.spin); double step = tip.length(), most = gain * dt; if (step > most) tip.mul(most / step);
        body.spin.add(tip); if (!Double.isFinite(body.spin.lengthSquared())) body.spin.zero();
        Vector3d spin = new Vector3d(body.spin);
        spin.y += turn;
        double vy = Math.max(body.vy - 20 * dt, Math.min(body.vy + 45 * dt, clamp((targetY - sink - w.y) * 5.0, 14)));
        if (!Double.isFinite(vy)) vy = 0;
        body.vy = vy;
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
