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
        if (netPos != null) { holdInNet(); return; }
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
