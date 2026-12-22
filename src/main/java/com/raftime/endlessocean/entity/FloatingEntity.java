package com.raftime.endlessocean.entity;

import com.raftime.endlessocean.block.CollectionNetBlock;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.Ships;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Shared behaviour of things adrift: ride the waves, move with the current, and get caught in nets. */
public abstract class FloatingEntity extends Entity {
    private static final EntityDataAccessor<Boolean> CAUGHT = SynchedEntityData.defineId(FloatingEntity.class, EntityDataSerializers.BOOLEAN);
    public double driftX, driftZ;
    /** A player interacted with this object, so distance cleanup must leave it alone. */
    public boolean claimed;
    public BlockPos netPos; private Vec3 netLocal = Vec3.ZERO;
    /** Set for a few ticks while a hook holds this object. */
    public int hooked;
    private int lerpSteps; private double lerpX, lerpY, lerpZ;

    protected FloatingEntity(EntityType<?> t, Level l) { super(t, l); blocksBuilding = false; }
    protected abstract double draft();
    protected boolean nettable() { return false; }
    public boolean isCaught() { return entityData.get(CAUGHT); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(CAUGHT, false); }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean isPushable() { return false; }
    @Override protected MovementEmission getMovementEmission() { return MovementEmission.NONE; }

    @Override public void lerpTo(double x, double y, double z, float yr, float xr, int steps) { lerpX = x; lerpY = y; lerpZ = z; lerpSteps = 4; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (lerpSteps > 0) { setPos(getX() + (lerpX - getX()) / lerpSteps, getY() + (lerpY - getY()) / lerpSteps, getZ() + (lerpZ - getZ()) / lerpSteps); lerpSteps--; }
            return;
        }
        if (hooked > 0) hooked--;
        if (netPos != null) { noPhysics = false; holdInNet(); return; }
        if (hooked == 0 && level() instanceof net.minecraft.server.level.ServerLevel) { Vec3 c = clearHull(); if (isCaught()) return; if (c != null) { noPhysics = true; setDeltaMovement(c); setPos(getX() + c.x, getY() + c.y, getZ() + c.z); return; } }
        noPhysics = false;
        Ocean o = Ocean.of(level());
        Vec3 v = getDeltaMovement();
        boolean sea = o.appliesTo(level()) && o.isSeaColumn(level(), getX(), getZ());
        if (sea) {
            double target = o.surface(level(), getX(), getZ(), 0) - draft();
            double vy = getY() > target + 1.5 ? v.y - 0.05 : Math.max(-0.5, Math.min(0.5, (target - getY()) * 0.35));
            double tx = (driftX + o.state.currentX) / 20, tz = (driftZ + o.state.currentZ) / 20;
            v = new Vec3(v.x + (tx - v.x) * 0.08, vy, v.z + (tz - v.z) * 0.08);
        } else v = isInWater() ? new Vec3(v.x * 0.9, 0.04, v.z * 0.9) : new Vec3(v.x * 0.9, v.y - 0.05, v.z * 0.9);
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        setDeltaMovement(getDeltaMovement());
        if (nettable() && tickCount % 4 == 0) tryCatch();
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
            // a free net gets the first claim on anything that can be netted
            if (nettable()) { tryCatch(s); if (isCaught()) return null; if (freeNet(l)) continue; }
            double edgeX = l.x - (h.minX + h.sizeX / 2.0), edgeZ = l.z - (h.minZ + h.sizeZ / 2.0);
            if (ax * ax + az * az < 1) { boolean x = h.sizeX / 2.0 - Math.abs(edgeX) < h.sizeZ / 2.0 - Math.abs(edgeZ); ax = x ? Math.signum(edgeX) + 0.01 : 0; az = x ? 0 : Math.signum(edgeZ) + 0.01; }
            Vec3 out = Ships.dirToWorld(s.logicalPose(), new Vec3(ax, 0, az)).multiply(1, 0, 1).normalize();
            Vec3 ship = position().subtract(Ships.toWorld(s.lastPose(), l));
            Vec3 flat = ship.multiply(1, 0, 1);
            if (flat.length() > 0.08) {
                // under way: aside rather than ahead, or the bow would push it along for ever
                Vec3 f = flat.normalize(), side = out.subtract(f.scale(out.dot(f)));
                if (side.length() < 0.3) { Vec3 across = new Vec3(-f.z, 0, f.x), c = position().subtract(Ships.toWorld(s.logicalPose(), new Vec3(h.minX + h.sizeX / 2.0, l.y, h.minZ + h.sizeZ / 2.0))); side = across.scale(c.dot(across) < 0 ? -1 : 1); }
                out = side.normalize();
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
            double sea = Ocean.of(level()).appliesTo(level()) ? Ocean.of(level()).surface(level(), getX(), getZ(), 0) - draft() : getY();
            double carry = flat.length() > 0.08 ? 0.35 : 1;
            return new Vec3(ship.x * carry + out.x * 0.14, Math.max(-0.4, Math.min(0.3, (sea - getY()) * 0.35)), ship.z * carry + out.z * 0.14);
        }
        return null;
    }

    private boolean freeNet(Vec3 l) {
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(l).offset(-2, -1, -2), BlockPos.containing(l).offset(2, 2, 2)))
            if (level().getBlockState(p).getBlock() instanceof CollectionNetBlock) { BlockPos q = p.immutable(); if (level().getEntitiesOfClass(FloatingEntity.class, getBoundingBox().inflate(5), e -> e != this && q.equals(e.netPos)).isEmpty()) return true; }
        return false;
    }

    private void tryCatch() {
        var box = getBoundingBox().inflate(1.5);
        for (SubLevel s : dev.ryanhcode.sable.Sable.HELPER.getAllIntersecting(level(), new dev.ryanhcode.sable.companion.math.BoundingBox3d(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ))) { tryCatch(s); if (isCaught()) return; }
    }

    private void tryCatch(SubLevel s) {
        Vec3 l = Ships.toLocal(s.logicalPose(), position().add(0, getBbHeight() / 2, 0));
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(l).offset(-1, -1, -1), BlockPos.containing(l).offset(1, 1, 1))) {
            if (!(level().getBlockState(p).getBlock() instanceof CollectionNetBlock) || p.getCenter().distanceTo(l) > 1.35) continue;
            boolean used = !level().getEntitiesOfClass(FloatingEntity.class, getBoundingBox().inflate(4), e -> e != this && p.equals(e.netPos)).isEmpty();
            if (used) continue;
            catchIn(p.immutable(), p.getCenter().add(l.subtract(p.getCenter()).normalize().scale(0.55)));
            return;
        }
    }

    public void catchIn(BlockPos at, Vec3 local) {
        netPos = at; netLocal = local; claimed = true; entityData.set(CAUGHT, true);
        level().playSound(null, getX(), getY(), getZ(), com.raftime.endlessocean.Reg.SOUND_NET.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
    }

    private void holdInNet() {
        SubLevel s = Ships.containing(level(), netPos);
        if (s == null) return; // ship not loaded yet
        if (!(level().getBlockState(netPos).getBlock() instanceof CollectionNetBlock)) { netPos = null; entityData.set(CAUGHT, false); return; }
        Vec3 w = Ships.toWorld(s.logicalPose(), netLocal);
        setDeltaMovement(Vec3.ZERO);
        setPos(w.x, w.y - getBbHeight() / 2, w.z);
    }

    @Override protected void addAdditionalSaveData(CompoundTag t) {
        t.putDouble("DriftX", driftX); t.putDouble("DriftZ", driftZ); t.putBoolean("Claimed", claimed);
        if (netPos != null) { t.putLong("Net", netPos.asLong()); t.putDouble("NX", netLocal.x); t.putDouble("NY", netLocal.y); t.putDouble("NZ", netLocal.z); }
    }
    @Override protected void readAdditionalSaveData(CompoundTag t) {
        driftX = t.getDouble("DriftX"); driftZ = t.getDouble("DriftZ"); claimed = t.getBoolean("Claimed");
        if (t.contains("Net")) { netPos = BlockPos.of(t.getLong("Net")); netLocal = new Vec3(t.getDouble("NX"), t.getDouble("NY"), t.getDouble("NZ")); entityData.set(CAUGHT, true); }
    }
}
