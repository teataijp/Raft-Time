package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * What a ship as a whole can be fitted with, as opposed to blocks on her deck. One slot, held by the Vessel and saved with it.
 * A menu shows {@link #slot}, a Container of one place that writes straight to the ship; everything else uses fit and strip.
 */
public final class Fittings {
    private Fittings() {}

    public static boolean accepts(ItemStack s) { return s.is(Reg.NETHERITE_HULL.get()); }
    /** What is fitted, or an empty stack. Not a copy: do not change it. */
    public static ItemStack fitted(Vessel v) { return v.fitting; }
    /** Whether running into things, waves and storms leave this ship's blocks alone. */
    public static boolean armoured(Vessel v) { return v != null && v.fitting.is(Reg.NETHERITE_HULL.get()); }
    /** Only a ship of players, afloat, and only by somebody of the owner's team. */
    public static boolean mayFit(Vessel v, Player p) { return v != null && v.kind == Vessel.Kind.CREWED && !v.sinking && Diplomacy.owns(v, p.getUUID()); }

    /** Takes one of the stack and fits it. False, with the stack untouched, when it does not belong there or the slot is taken. */
    public static boolean fit(ServerLevel l, Vessel v, ItemStack s) {
        if (v.kind != Vessel.Kind.CREWED || v.sinking || !v.fitting.isEmpty() || !accepts(s)) return false;
        set(l, v, s.split(1)); return true;
    }
    /** Takes the fitting off and hands it over. */
    public static ItemStack strip(ServerLevel l, Vessel v) { ItemStack s = v.fitting; if (!s.isEmpty()) set(l, v, ItemStack.EMPTY); return s; }

    private static void set(ServerLevel l, Vessel v, ItemStack s) {
        boolean on = v.fitting.isEmpty() && !s.isEmpty(), off = !v.fitting.isEmpty() && s.isEmpty(); v.fitting = s; Fleet.of(l).setDirty();
        if (on || off) { Vec3 w = v.at; l.playSound(null, w.x, w.y, w.z, on ? SoundEvents.ARMOR_EQUIP_NETHERITE.value() : SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.4f, on ? 0.7f : 0.8f); }
    }

    /** The slot of a ship for a menu. It holds one piece, takes nothing but fittings, and closes when the ship is gone, sinking or put away. */
    public static Container slot(ServerLevel l, Vessel v) { return new Slot(l, v); }
    private record Slot(ServerLevel l, Vessel v) implements Container {
        private boolean here() { return Fleet.of(l).get(v.id) == v && !v.sinking; }
        @Override public int getContainerSize() { return 1; }
        @Override public boolean isEmpty() { return !here() || v.fitting.isEmpty(); }
        @Override public ItemStack getItem(int i) { return here() ? v.fitting : ItemStack.EMPTY; }
        @Override public ItemStack removeItem(int i, int n) { return here() && n > 0 ? strip(l, v) : ItemStack.EMPTY; }
        @Override public ItemStack removeItemNoUpdate(int i) { return removeItem(i, 1); }
        @Override public void setItem(int i, ItemStack s) { if (here() && s != v.fitting && (s.isEmpty() || accepts(s))) set(l, v, s); }
        @Override public int getMaxStackSize() { return 1; }
        @Override public boolean canPlaceItem(int i, ItemStack s) { return here() && accepts(s); }
        @Override public void setChanged() { Fleet.of(l).setDirty(); }
        @Override public boolean stillValid(Player p) { return here() && p.level() == l && mayFit(v, p) && p.position().distanceTo(v.at) < 128; }
        @Override public void clearContent() { if (here()) set(l, v, ItemStack.EMPTY); }
    }

    /** A sunk ship leaves her fitting on the wreck: in a chest with room, otherwise lying on it. */
    static void salvage(ServerLevel l, Vessel v, Iterable<BlockPos> wreck, BlockPos heart) {
        ItemStack s = v.fitting; if (s.isEmpty()) return; v.fitting = ItemStack.EMPTY;
        for (BlockPos p : wreck) if (l.getBlockEntity(p) instanceof Container c) for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).isEmpty() && c.canPlaceItem(i, s)) { c.setItem(i, s); c.setChanged(); return; }
        var e = new net.minecraft.world.entity.item.ItemEntity(l, heart.getX() + 0.5, heart.getY() + 1.2, heart.getZ() + 0.5, s); e.setUnlimitedLifetime(); l.addFreshEntity(e);
    }
}
