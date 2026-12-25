package com.raftime.endlessocean.entity;

import com.raftime.endlessocean.block.CollectionNetBlockEntity;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The loose planks, barrels and chests of earlier versions. They go without a trace when an old world loads them; what already hung in somebody's net moves into that net, as far as it fits. */
public class Flotsam extends Entity {
    private BlockPos net; private final NonNullList<ItemStack> items = NonNullList.withSize(28, ItemStack.EMPTY);
    public Flotsam(EntityType<?> t, Level l) { super(t, l); noPhysics = true; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {}
    @Override
    public void tick() {
        if (level().isClientSide) return;
        if (net != null && Ships.containing(level(), net) == null && tickCount++ < 200) return; // the ship may load a little later
        if (net != null && level().getBlockEntity(net) instanceof CollectionNetBlockEntity n) for (ItemStack s : items) n.stow(s);
        discard();
    }
    @Override protected void readAdditionalSaveData(CompoundTag t) {
        if (!t.contains("Net")) return; net = BlockPos.of(t.getLong("Net"));
        ContainerHelper.loadAllItems(t, items, registryAccess()); if (t.contains("Item")) items.set(27, ItemStack.parseOptional(registryAccess(), t.getCompound("Item")));
    }
    @Override protected void addAdditionalSaveData(CompoundTag t) { if (net == null) return; t.putLong("Net", net.asLong()); ContainerHelper.saveAllItems(t, items, registryAccess()); }
}
