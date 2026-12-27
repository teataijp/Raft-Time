package com.raftime.endlessocean.echo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;

/** An Echo of ours in a world without a fitting Echo Warrior: unseen, untouchable, and keeping every line of its data for the day it wakes. */
public final class SleepingEcho extends Entity {
    private CompoundTag kept = new CompoundTag();
    SleepingEcho(EntityType<?> t, Level l) { super(t, l); noPhysics = true; setInvisible(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {}
    @Override public void tick() {}
    @Override protected void readAdditionalSaveData(CompoundTag t) { kept = t.copy(); }
    @Override protected void addAdditionalSaveData(CompoundTag t) { for (String k : kept.getAllKeys()) t.put(k, kept.get(k).copy()); }
    @Override public boolean hurt(DamageSource s, float f) { return false; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
}
