package com.raftime.endlessocean.entity;

import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** How something big adrift behaves: it rides the waves, moves with the current, slides off along hulls, and stays beside a ship whose net it touches. Ships never feel it. */
public abstract class FloatingEntity extends Entity {
    private static final EntityDataAccessor<Boolean> CAUGHT = SynchedEntityData.defineId(FloatingEntity.class, EntityDataSerializers.BOOLEAN);
    /** The net holding this and the offset from its middle, so clients can hang it on the ship they see instead of trailing behind. */
    private static final EntityDataAccessor<java.util.Optional<BlockPos>> NET = SynchedEntityData.defineId(FloatingEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<org.joml.Vector3f> HANG = SynchedEntityData.defineId(FloatingEntity.class, EntityDataSerializers.VECTOR3);
    public double driftX, driftZ;
    /** A player has had to do with this object, so nothing clears it away any more. */
    public boolean claimed;
    public BlockPos netPos; private Vec3 netLocal = Vec3.ZERO;
    /** Set for a few ticks while a hook holds this object. */
    public int hooked;
    /** Ticks spent against a hull without getting clear of it, ticks for which nets leave it alone, and when it last knocked. */
    private int pinned, loose, knocked;
    private int lerpSteps; private double lerpX, lerpY, lerpZ;

    protected FloatingEntity(EntityType<?> t, Level l) { super(t, l); blocksBuilding = false; }
    /** How deep it lies in the water. */
    public abstract double draft();
    public boolean isCaught() { return entityData.get(CAUGHT); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(CAUGHT, false); b.define(NET, java.util.Optional.empty()); b.define(HANG, new org.joml.Vector3f()); }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean isPushable() { return false; }
    @Override protected MovementEmission getMovementEmission() { return MovementEmission.NONE; }

    @Override public void lerpTo(double x, double y, double z, float yr, float xr, int steps) { lerpX = x; lerpY = y; lerpZ = z; lerpSteps = 4; }

    @Override
    public void tick() {
        super.tick(); Vec3 was = position();
        if (level().isClientSide) {
            if (isCaught() && hang()) return;
            if (lerpSteps > 0) { setPos(getX() + (lerpX - getX()) / lerpSteps, getY() + (lerpY - getY()) / lerpSteps, getZ() + (lerpZ - getZ()) / lerpSteps); lerpSteps--; }
        } else adrift();
        carry(position().subtract(was));
    }

    private void adrift() {
        if (hooked > 0) hooked--; if (loose > 0) loose--; if (knocked > 0) knocked--;
        if (netPos != null) { noPhysics = false; holdInNet(); return; }
        Vec3 with = station();
        if (hooked == 0 && with == null) {
            Vec3 c = loose > 0 ? null : toNet();
            if (isCaught()) return;
            if (c == null) c = clearHull();
            if (c == null) pinned = 0;
            else { noPhysics = true; setDeltaMovement(c); setPos(getX() + c.x, getY() + c.y, getZ() + c.z); return; }
        }
        noPhysics = false;
        Ocean o = Ocean.of(level());
        Vec3 v = getDeltaMovement();
        boolean sea = o.isSeaColumn(level(), getX(), getZ()) && Math.abs(getY() - Ocean.rest(level())) < 40;
        if (sea) {
            double target = o.surface(level(), getX(), getZ(), 0) - draft();
            double vy = getY() > target + 1.5 ? v.y - 0.05 : Math.max(-0.5, Math.min(0.5, (target - getY()) * 0.35));
            double tx = (driftX + o.state.currentX) / 20, tz = (driftZ + o.state.currentZ) / 20;
            v = with != null && hooked == 0 ? new Vec3(with.x, vy, with.z) : new Vec3(v.x + (tx - v.x) * 0.08, vy, v.z + (tz - v.z) * 0.08);
        } else v = isInWater() ? new Vec3(v.x * 0.9, 0.04, v.z * 0.9) : new Vec3(v.x * 0.9, v.y - 0.05, v.z * 0.9);
        setDeltaMovement(v);
        move(MoverType.SELF, v);
    }

    /** The motion it shares with somebody busy with it, or null when it is left to the sea. */
    protected Vec3 station() { return null; }
    /** How a ship moves at the place of this object in one tick. */
    protected Vec3 wayOf(SubLevel s) { return position().subtract(Ships.toWorld(s.lastPose(), Ships.toLocal(s.logicalPose(), position()))); }

    /** Whoever stands on top goes along. Each side moves those it decides about: the client its own player, the server everybody else. */
    private void carry(Vec3 by) {
        if (!canBeCollidedWith() || by.lengthSqr() < 1e-8 || by.lengthSqr() > 1) return;
        AABB top = new AABB(getX() - getBbWidth() / 2, getY() + getBbHeight() - Math.abs(by.y) - 0.15, getZ() - getBbWidth() / 2, getX() + getBbWidth() / 2, getY() + getBbHeight() + Math.abs(by.y) + 0.15, getZ() + getBbWidth() / 2);
        for (Entity e : level().getEntities(this, top, e -> !(e instanceof FloatingEntity) && !e.noPhysics && !e.isPassenger() && !e.isSpectator() && e.getY() > getY() + getBbHeight() - Math.abs(by.y) - 0.3 && e.isControlledByLocalInstance() && !(e instanceof Player && !level().isClientSide)))
            e.move(MoverType.SHULKER_BOX, by.add(0, Math.max(0, getY() + getBbHeight() - e.getY() - by.y), 0));
    }

    /** Client side: follows the net on the ship as this client has it. False while the ship is unknown here. */
    private boolean hang() {
        BlockPos net = entityData.get(NET).orElse(null);
        SubLevel s = net == null ? null : Ships.containing(level(), net);
        if (s == null) return false;
        Vec3 w = Ships.toWorld(s.logicalPose(), net.getCenter().add(new Vec3(entityData.get(HANG))));
        setPos(w.x, moored(w), w.z);
        lerpSteps = 0;
        return true;
    }

    /** Motion that takes this object off, round or under a vessel it touches. Null when nothing is in the way. */
    private Vec3 clearHull() {
        for (SubLevel s : dev.ryanhcode.sable.Sable.HELPER.getAllIntersecting(level(), new dev.ryanhcode.sable.companion.math.BoundingBox3d(getX() - 2, getY() - 3, getZ() - 2, getX() + 2, getY() + 12, getZ() + 2))) {
            Vec3 l = Ships.toLocal(s.logicalPose(), position());
            var h = Ships.profile(s);
            double reach = getBbWidth() / 2 + 0.45, ax = 0, az = 0; int hits = 0;
            for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6, c = Math.cos(a), n = Math.sin(a); if (h.covers(l.x + c * reach, l.z + n * reach)) { hits++; ax -= c; az -= n; } }
            boolean inside = h.covers(l.x, l.z);
            if (hits == 0 && !inside) continue;
            double edgeX = l.x - (h.minX + h.sizeX / 2.0), edgeZ = l.z - (h.minZ + h.sizeZ / 2.0);
            if (ax * ax + az * az < 1) { boolean x = h.sizeX / 2.0 - Math.abs(edgeX) < h.sizeZ / 2.0 - Math.abs(edgeZ); ax = x ? Math.signum(edgeX) + 0.01 : 0; az = x ? 0 : Math.signum(edgeZ) + 0.01; }
            Vec3 out = Ships.dirToWorld(s.logicalPose(), new Vec3(ax, 0, az)).multiply(1, 0, 1).normalize();
            Vec3 ship = position().subtract(Ships.toWorld(s.lastPose(), l));
            Vec3 flat = ship.multiply(1, 0, 1); boolean ahead = false;
            if (flat.length() > 0.08) {
                // under way: aside rather than ahead, or the bow would push it along for ever
                Vec3 f = flat.normalize(), side = out.subtract(f.scale(out.dot(f))); ahead = out.dot(f) > 0.5;
                if (side.length() < 0.3) { Vec3 across = new Vec3(-f.z, 0, f.x), c = position().subtract(Ships.toWorld(s.logicalPose(), new Vec3(h.minX + h.sizeX / 2.0, l.y, h.minZ + h.sizeZ / 2.0))); side = across.scale(c.dot(across) < 0 ? -1 : 1); }
                out = side.normalize();
            }
            if (pinned == 0 && knocked == 0 && flat.length() > 0.03) { knocked = 80; level().playSound(null, getX(), getY() + 1, getZ(), SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.5f, 0.6f); }
            if (++pinned > 60) {
                // caught in a hole, a corner or against a broad bow: straight down under the keel, and the ship passes over
                double keel = Ships.toWorld(s.logicalPose(), new Vec3(l.x, h.minY, l.z)).y - getBbHeight() - 0.6, away = flat.length() > 0.08 ? 0 : 0.12;
                return new Vec3(out.x * away, Math.max(-0.5, Math.min(0.2, (keel - getY()) * 0.5)), out.z * away);
            }
            float top = h.topAt(l.x, l.z), bottom = h.bottomAt(l.x, l.z);
            if (inside && l.y + getBbHeight() * 0.5 > top - 0.6) {
                // left on deck by a wave: slide off with the ship's own motion added
                double rest = Ships.toWorld(s.logicalPose(), new Vec3(l.x, top, l.z)).y;
                return new Vec3(ship.x + out.x * 0.2, Math.max(-0.4, Math.min(0.4, rest - getY())), ship.z + out.z * 0.2);
            }
            if (inside) {
                double under = Ships.toWorld(s.logicalPose(), new Vec3(l.x, bottom, l.z)).y - getBbHeight() - 0.4;
                return new Vec3(out.x * 0.12, Math.max(-0.5, Math.min(0.2, (under - getY()) * 0.5)), out.z * 0.12);
            }
            // the bow takes it along for the moment it needs to get out of the way, the sides let it go; the faster the ship, the harder it is pushed off
            double sea = Ocean.of(level()).isSeaColumn(level(), getX(), getZ()) ? Ocean.of(level()).surface(level(), getX(), getZ(), 0) - draft() : getY();
            double carry = flat.length() > 0.08 ? ahead ? 0.95 : 0.35 : 1, off = 0.14 + 0.45 * flat.length();
            return new Vec3(ship.x * carry + out.x * off, Math.max(-0.4, Math.min(0.3, (sea - getY()) * 0.35)), ship.z * carry + out.z * off);
        }
        return null;
    }

    /** Horizontal reach within which a net draws it in, how close counts as caught, and how far above or below the net still works. */
    private static final double GATHER = 3, TOUCH = 1.7, HEIGHT = 2.5;

    /** Nets come before the hull: whatever drifts near a free one, on any ship, is drawn in and held. */
    private Vec3 toNet() {
        if (!(level() instanceof ServerLevel l)) return null;
        for (Vessel v : Fleet.of(l).all()) {
            if (v.nets.isEmpty() || v.at.distanceToSqr(position()) > 160 * 160) continue; SubLevel s = v.sub(l); if (s == null) continue;
            var bb = s.boundingBox(); if (getX() < bb.minX() - 3 || getX() > bb.maxX() + 3 || getZ() < bb.minZ() - 3 || getZ() > bb.maxZ() + 3) continue;
            Vec3 pull = toNet(l, v, s); if (pull != null || isCaught()) return pull;
        }
        return null;
    }
    private Vec3 toNet(ServerLevel l, Vessel v, SubLevel s) {
        Vec3 at = Ships.toLocal(s.logicalPose(), position().add(0, getBbHeight() / 2, 0));
        var h = Ships.profile(s);
        BlockPos best = null; double bd = GATHER * GATHER;
        for (BlockPos p : v.nets) {
            double dx = p.getX() + 0.5 - at.x, dz = p.getZ() + 0.5 - at.z, d = dx * dx + dz * dz;
            if (d < bd && Math.abs(p.getY() + 0.5 - at.y) < HEIGHT
                    // the list is refreshed at the end of the tick, so a net broken just now may still be in it
                    && l.getBlockState(p).getBlock() instanceof CollectionNetBlock && heldBy(l, p) == null && clearWay(h, at, p)) { bd = d; best = p; }
        }
        if (best == null) return null;
        Vec3 c = best.getCenter(), way = c.subtract(at);
        if (bd < TOUCH * TOUCH) { catchIn(best, place(l, best, at)); return null; }
        // carried along with the ship and drawn in, so a fast ship does not outrun its own catch
        Vec3 ship = position().subtract(Ships.toWorld(s.lastPose(), Ships.toLocal(s.logicalPose(), position())));
        Vec3 pull = Ships.dirToWorld(s.logicalPose(), new Vec3(way.x, 0, way.z)).multiply(1, 0, 1).normalize().scale(0.16);
        Ocean o = Ocean.of(l);
        double sea = o.appliesTo(l) ? o.surface(l, getX(), getZ(), 0) - draft() : getY();
        return new Vec3(ship.x * 0.8 + pull.x, Math.max(-0.4, Math.min(0.4, (sea - getY()) * 0.35)), ship.z * 0.8 + pull.z);
    }

    /** A net only draws in what it can reach over open water. Pulled at through the hull, a find would be pinned to the ship instead. */
    private boolean clearWay(HullProfile h, Vec3 at, BlockPos net) {
        double x = net.getX() + 0.5 - at.x, z = net.getZ() + 0.5 - at.z;
        for (int i = 0; i < 8; i++) if (h.covers(at.x + x * i / 8, at.z + z * i / 8)) return false;
        return true;
    }

    /** What a net holds beside the ship, or null. Works on both sides. */
    public static FloatingEntity heldBy(Level l, BlockPos net) {
        Vec3 w = Ships.worldCenter(l, net);
        for (FloatingEntity e : l.getEntitiesOfClass(FloatingEntity.class, new AABB(w, w).inflate(3), e -> net.equals(e.entityData.get(NET).orElse(null)))) return e;
        return null;
    }

    /** It lies outside the mesh, on whichever side is open. */
    private Vec3 place(ServerLevel l, BlockPos net, Vec3 from) {
        boolean z = l.getBlockState(net).getValue(CollectionNetBlock.FACING).getAxis() == Direction.Axis.Z;
        Vec3 n = z ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0), c = net.getCenter();
        double k = from.subtract(c).dot(n) < 0 ? -1 : 1;
        if (l.getBlockState(net.relative(Direction.getNearest(n.x * k, 0, n.z * k))).blocksMotion()) k = -k;
        return c.add(n.scale(k * (getBbWidth() / 2 + 0.12)));
    }

    public void catchIn(BlockPos at, Vec3 local) {
        netPos = at; netLocal = local; claimed = true; showCaught();
        level().playSound(null, getX(), getY(), getZ(), com.raftime.endlessocean.Reg.SOUND_NET.get(), SoundSource.BLOCKS, 1f, 1f);
    }
    /** Lets go of the ship, and nets leave it alone for a while. */
    public void castOff() { netPos = null; loose = 300; entityData.set(CAUGHT, false); entityData.set(NET, java.util.Optional.empty()); }

    private void showCaught() {
        entityData.set(NET, java.util.Optional.of(netPos)); entityData.set(HANG, netLocal.subtract(netPos.getCenter()).toVector3f()); entityData.set(CAUGHT, true);
    }

    private void holdInNet() {
        SubLevel s = Ships.containing(level(), netPos);
        if (s == null) return; // ship not loaded yet
        if (!(level().getBlockState(netPos).getBlock() instanceof CollectionNetBlock)) { castOff(); return; }
        Vec3 w = Ships.toWorld(s.logicalPose(), netLocal);
        setDeltaMovement(Vec3.ZERO);
        setPos(w.x, moored(w), w.z);
    }
    /** Lashed alongside it still floats: the net keeps its place beside the ship, the sea its height, within a rope's length of the net. */
    private double moored(Vec3 w) { double sea = Ocean.of(level()).surfaceNear(level(), w.x, w.y, w.z) - draft(), net = w.y - getBbHeight() / 2; return Math.max(net - 2, Math.min(net + 2.5, sea)); }

    /** A hook winds this in. True once it lies beside the player, or against the hull below them, and the hook has done its work. */
    public boolean reeledIn(Player p) {
        double flat = p.position().subtract(position()).horizontalDistance();
        if (flat > getBbWidth() / 2 + 1.4 && !(flat < 5 && horizontalCollision)) return false;
        hooked = 0; claimed = true; driftX = driftZ = 0; setDeltaMovement(Vec3.ZERO); alongside(p); return true;
    }
    protected void alongside(Player p) {}

    @Override protected void addAdditionalSaveData(CompoundTag t) {
        t.putDouble("DriftX", driftX); t.putDouble("DriftZ", driftZ); t.putBoolean("Claimed", claimed);
        if (netPos != null) { t.putLong("Net", netPos.asLong()); t.putDouble("NX", netLocal.x); t.putDouble("NY", netLocal.y); t.putDouble("NZ", netLocal.z); }
    }
    @Override protected void readAdditionalSaveData(CompoundTag t) {
        driftX = t.getDouble("DriftX"); driftZ = t.getDouble("DriftZ"); claimed = t.getBoolean("Claimed");
        if (t.contains("Net")) { netPos = BlockPos.of(t.getLong("Net")); netLocal = new Vec3(t.getDouble("NX"), t.getDouble("NY"), t.getDouble("NZ")); showCaught(); }
    }
}
