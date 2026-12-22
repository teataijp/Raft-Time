package com.raftime.endlessocean.entity;

import com.raftime.endlessocean.Reg;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

/** A barrel, chest or crate adrift. Its one server-owned inventory is shared by hands, nets and hooks. */
public class FloatingContainer extends FloatingEntity {
    public enum Kind { BARREL, CHEST, CRATE }
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(FloatingContainer.class, EntityDataSerializers.INT);
    public final SimpleContainer items = new SimpleContainer(27) {
        @Override public boolean stillValid(Player p) { return !isRemoved() && p.distanceToSqr(FloatingContainer.this) < 49; }
    };
    private int hits; private boolean emptied;

    public FloatingContainer(EntityType<?> t, Level l) { super(t, l); }
    public Kind kind() { return Kind.values()[Math.floorMod(entityData.get(KIND), 3)]; }
    public void setKind(Kind k) { entityData.set(KIND, k.ordinal()); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(KIND, 0); }
    @Override protected double draft() { return 0.45; }
    @Override protected boolean bulky() { return true; }
    @Override public void collect(Player p) { collectInto(p); }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (!level().isClientSide && !emptied) {
            claimed = true;
            p.openMenu(new SimpleMenuProvider((id, inv, pl) -> ChestMenu.threeRows(id, inv, items), Component.translatable("entity.endlessocean." + kind().name().toLowerCase())));
            playSound(kind() == Kind.CHEST ? SoundEvents.CHEST_OPEN : SoundEvents.BARREL_OPEN, 0.6f, 1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** Hands every remaining stack to a player exactly once and removes the container. */
    public void collectInto(Player p) {
        if (emptied || isRemoved()) return;
        emptied = true;
        for (int i = 0; i < items.getContainerSize(); i++) {
            ItemStack s = items.removeItemNoUpdate(i);
            if (!s.isEmpty() && !p.getInventory().add(s)) p.drop(s, false);
        }
        level().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 0.8f);
        discard();
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || isRemoved() || isInvulnerableTo(src)) return false;
        playSound(SoundEvents.WOOD_HIT, 1, 0.8f);
        if (++hits < 3 && amount < 10) return true;
        if (!emptied) {
            emptied = true;
            Containers.dropContents(level(), this, items);
            items.clearContent();
            spawnAtLocation(kind() == Kind.CHEST ? Items.CHEST : kind() == Kind.BARREL ? Items.BARREL : Items.OAK_PLANKS);
        }
        playSound(SoundEvents.WOOD_BREAK, 1, 1);
        discard();
        return true;
    }

    @Override protected void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        NonNullList<ItemStack> l = NonNullList.withSize(27, ItemStack.EMPTY);
        for (int i = 0; i < 27; i++) l.set(i, items.getItem(i));
        ContainerHelper.saveAllItems(t, l, registryAccess());
        t.putInt("Kind", kind().ordinal());
    }
    @Override protected void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        NonNullList<ItemStack> l = NonNullList.withSize(27, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(t, l, registryAccess());
        for (int i = 0; i < 27; i++) items.setItem(i, l.get(i));
        entityData.set(KIND, t.getInt("Kind"));
    }
}
