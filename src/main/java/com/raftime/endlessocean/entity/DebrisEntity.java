package com.raftime.endlessocean.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Loose supplies: a plank, a log, a tangle of string. Click it, swim into it, or hook it. */
public class DebrisEntity extends FloatingEntity {
    private static final EntityDataAccessor<ItemStack> STACK = SynchedEntityData.defineId(DebrisEntity.class, EntityDataSerializers.ITEM_STACK);
    public DebrisEntity(EntityType<?> t, Level l) { super(t, l); }
    public ItemStack stack() { return entityData.get(STACK); }
    public void setStack(ItemStack s) { entityData.set(STACK, s); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(STACK, ItemStack.EMPTY); }
    @Override protected double draft() { return 0.18; }

    @Override public InteractionResult interact(Player p, InteractionHand h) { if (!level().isClientSide) give(p); return InteractionResult.sidedSuccess(level().isClientSide); }
    @Override public void playerTouch(Player p) { if (!level().isClientSide && p.isInWater()) give(p); }

    @Override public void collect(Player p) { give(p); }
    public void give(Player p) {
        if (isRemoved()) return;
        ItemStack s = stack().copy();
        discard();
        if (!p.getInventory().add(s)) p.drop(s, false);
        level().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4f, 1.2f);
    }

    @Override protected void addAdditionalSaveData(CompoundTag t) { super.addAdditionalSaveData(t); if (!stack().isEmpty()) t.put("Item", stack().save(registryAccess())); }
    @Override protected void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        setStack(ItemStack.parseOptional(registryAccess(), t.getCompound("Item")));
        if (stack().isEmpty()) discard();
    }
}
