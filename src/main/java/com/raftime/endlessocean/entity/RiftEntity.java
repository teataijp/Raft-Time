package com.raftime.endlessocean.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

/** A sheet of starfield: flat for the summoning rift, upright and enormous for the final gate. Purely visual. */
public class RiftEntity extends Entity {
    private static final EntityDataAccessor<Float> W = SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.FLOAT), H = SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> UPRIGHT = SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.BOOLEAN);
    private int life = -1;
    /** Client growth animation, 0 to 1. */
    public float grown, grownOld;
    public RiftEntity(EntityType<?> t, Level l) { super(t, l); noPhysics = true; noCulling = true; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(W, 3f); b.define(H, 3f); b.define(UPRIGHT, false); }
    public void setup(float w, float h, boolean upright, int life) { entityData.set(W, w); entityData.set(H, h); entityData.set(UPRIGHT, upright); this.life = life; }
    public float width() { return entityData.get(W); }
    public float height() { return entityData.get(H); }
    public boolean upright() { return entityData.get(UPRIGHT); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return true; }
    @Override public void tick() {
        super.tick();
        grownOld = grown; grown = Math.min(1, grown + (upright() ? 0.0085f : 0.04f));
        if (!level().isClientSide && life > 0 && --life == 0) discard();
    }
    @Override protected void addAdditionalSaveData(CompoundTag t) { t.putFloat("W", width()); t.putFloat("H", height()); t.putBoolean("Up", upright()); t.putInt("Life", life); }
    @Override protected void readAdditionalSaveData(CompoundTag t) { setup(t.getFloat("W"), t.getFloat("H"), t.getBoolean("Up"), t.getInt("Life")); }
}
