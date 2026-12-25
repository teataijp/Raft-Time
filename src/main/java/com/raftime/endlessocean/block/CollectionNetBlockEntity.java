package com.raftime.endlessocean.block;

import com.raftime.endlessocean.Reg;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** What a net has gathered: nine stacks, taken out by hand or by a hopper. Nothing can be put in. */
public class CollectionNetBlockEntity extends SyncedBlockEntity implements Container {
    public final NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
    public CollectionNetBlockEntity(BlockPos p, BlockState s) { super(Reg.NET_BE.get(), p, s); }

    /** Takes in as much of a stack as fits, and leaves the rest in it. */
    public void stow(ItemStack s) {
        int had = s.getCount(); if (had == 0) return;
        for (int i = 0; i < 9 && !s.isEmpty(); i++) if (ItemStack.isSameItemSameComponents(items.get(i), s)) { int m = Math.min(s.getCount(), items.get(i).getMaxStackSize() - items.get(i).getCount()); items.get(i).grow(m); s.shrink(m); }
        for (int i = 0; i < 9 && !s.isEmpty(); i++) if (items.get(i).isEmpty()) items.set(i, s.split(s.getMaxStackSize()));
        if (s.getCount() != had) sync();
    }
    /** Hands everything over; what does not fit into the inventory stays in the net. */
    public boolean handOver(Player p) {
        boolean any = false; for (int i = 0; i < 9; i++) if (!items.get(i).isEmpty()) { int n = items.get(i).getCount(); p.getInventory().add(items.get(i)); any |= items.get(i).getCount() < n; if (items.get(i).isEmpty()) items.set(i, ItemStack.EMPTY); }
        if (any) sync(); return any;
    }

    @Override public int getContainerSize() { return 9; }
    @Override public boolean isEmpty() { for (ItemStack s : items) if (!s.isEmpty()) return false; return true; }
    @Override public ItemStack getItem(int i) { return items.get(i); }
    @Override public ItemStack removeItem(int i, int n) { ItemStack s = ContainerHelper.removeItem(items, i, n); if (!s.isEmpty()) sync(); return s; }
    @Override public ItemStack removeItemNoUpdate(int i) { return ContainerHelper.takeItem(items, i); }
    @Override public void setItem(int i, ItemStack s) { items.set(i, s); sync(); }
    @Override public boolean canPlaceItem(int i, ItemStack s) { return false; }
    @Override public boolean stillValid(Player p) { return Container.stillValidBlockEntity(this, p); }
    @Override public void clearContent() { items.clear(); setChanged(); }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) { super.saveAdditional(t, p); ContainerHelper.saveAllItems(t, items, p); }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) { super.loadAdditional(t, p); items.clear(); ContainerHelper.loadAllItems(t, items, p); }
}
