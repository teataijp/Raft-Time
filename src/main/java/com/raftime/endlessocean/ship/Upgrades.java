package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import java.util.*;

/**
 * Papers that make a whole ship better, any number of each kind. They belong to the Vessel and are saved with it. The numbers they give
 * are asked for where they are used: speed by ShipControl, guns by ShipProjectile, hull by ShipDurability, crew by crew/Drill.
 */
public final class Upgrades {
    private Upgrades() {}
    public enum Kind { SPEED("speed"), CANNON("cannon_damage"), HULL("hull"), CREW("crew"); public final String id; Kind(String id) { this.id = id; } public Item item() { return Reg.PAPERS.get(this).get(); } }
    public static Kind kind(ItemStack s) { if (!s.isEmpty()) for (Kind k : Kind.values()) if (s.is(k.item())) return k; return null; }

    /** What so many papers of a kind give, as a share: 0.05 is five percent. Every paper of a kind gives the same. */
    public static double bonus(Kind k, long n) { return worth(k, Math.min(n, works(k))); }
    /** The same without the hold in the config. */
    public static double worth(Kind k, long n) { return n <= 0 ? 0 : Math.min(n, most(k)) * (switch (k) { case SPEED -> EOConfig.SPEED_PAPER; case CANNON -> EOConfig.CANNON_PAPER; case HULL -> EOConfig.HULL_PAPER; case CREW -> EOConfig.CREW_PAPER; }).get(); }
    /** How many papers of a kind a ship takes: for speed there is an end, because the sea has to be there before she is. */
    public static int most(Kind k) { return k == Kind.SPEED ? EOConfig.SPEED_MOST.get() : Integer.MAX_VALUE; }
    /** How many of them work. Fewer than she takes only while the config holds her speed back; the others wait aboard. */
    public static int works(Kind k) { return k == Kind.SPEED ? Math.min(most(k), EOConfig.SPEED_CALM.get()) : Integer.MAX_VALUE; }
    /** How many times as good as without papers. Only ships of players have any. */
    public static double factor(Vessel v, Kind k) { return v == null || v.kind != Vessel.Kind.CREWED ? 1 : 1 + bonus(k, v.papers[k.ordinal()]); }
    public static int count(Vessel v, Kind k) { return v.papers[k.ordinal()]; }

    /** Any member of the owner's team may add papers, only the owner takes them out again. */
    public static boolean mayAdd(Vessel v, Player p) { return Fittings.mayFit(v, p); }
    public static boolean mayTake(Vessel v, Player p) { return Fittings.mayFit(v, p) && p.getUUID().equals(v.owner); }

    /** Puts up to so many of a stack into the ship and returns how many. */
    public static int add(ServerLevel l, Vessel v, ItemStack s, int most) {
        Kind k = kind(s); if (k == null || v.kind != Vessel.Kind.CREWED || v.sinking) return 0; int n = (int) Math.min(Math.min(most, s.getCount()), (long) most(k) - v.papers[k.ordinal()]); if (n <= 0) return 0;
        s.shrink(n); change(l, v, k, n); return n;
    }
    /** Takes out up to so many, never more than a stack. */
    public static ItemStack take(ServerLevel l, Vessel v, Kind k, int most) {
        int n = Math.min(Math.min(most, count(v, k)), k.item().getDefaultMaxStackSize()); if (n <= 0 || v.sinking) return ItemStack.EMPTY; change(l, v, k, -n); return new ItemStack(k.item(), n);
    }
    /** For commands and tests. */
    public static void set(ServerLevel l, Vessel v, Kind k, int n) { v.papers[k.ordinal()] = Math.max(0, n); Fleet.of(l).setDirty(); }
    private static void change(ServerLevel l, Vessel v, Kind k, int n) { v.papers[k.ordinal()] += n; Fleet.of(l).setDirty(); l.playSound(null, v.at.x, v.at.y, v.at.z, n > 0 ? SoundEvents.VILLAGER_WORK_CARTOGRAPHER : SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, n > 0 ? 1.1f : 0.8f); }

    /**
     * One place of the ship for a menu. It never shows more than one ordinary stack, whatever there is, so nothing that handles stacks can
     * lose or double any: what is put in place of the stack shown counts as the difference to it.
     */
    public static Container slot(ServerLevel l, Vessel v, Kind k) { return new Slot(l, v, k); }
    private record Slot(ServerLevel l, Vessel v, Kind k) implements Container {
        private boolean here() { return Fleet.of(l).get(v.id) == v && !v.sinking; }
        @Override public int getContainerSize() { return 1; }
        @Override public boolean isEmpty() { return !here() || count(v, k) == 0; }
        @Override public ItemStack getItem(int i) { return isEmpty() ? ItemStack.EMPTY : new ItemStack(k.item(), Math.min(count(v, k), k.item().getDefaultMaxStackSize())); }
        @Override public ItemStack removeItem(int i, int n) { return here() ? take(l, v, k, n) : ItemStack.EMPTY; }
        @Override public ItemStack removeItemNoUpdate(int i) { return removeItem(i, 64); }
        @Override public void setItem(int i, ItemStack s) { if (here() && (s.isEmpty() || kind(s) == k)) { int d = s.getCount() - getItem(0).getCount(); if (d != 0) change(l, v, k, d); } }
        @Override public boolean canPlaceItem(int i, ItemStack s) { return here() && kind(s) == k && count(v, k) < most(k); }
        @Override public void setChanged() { Fleet.of(l).setDirty(); }
        @Override public boolean stillValid(Player p) { return here() && p.level() == l && mayAdd(v, p) && p.position().distanceTo(v.at) < 128; }
        @Override public void clearContent() {}
    }

    // ---------------------------------------------------------------- the end of a ship

    /** Everything as ordinary stacks, and none left on the ship. */
    static List<ItemStack> unload(Vessel v) {
        List<ItemStack> out = new ArrayList<>(); for (Kind k : Kind.values()) { int n = v.papers[k.ordinal()], most = k.item().getDefaultMaxStackSize(); v.papers[k.ordinal()] = 0; for (; n > 0; n -= most) out.add(new ItemStack(k.item(), Math.min(n, most))); } return out;
    }
    /** A sunk ship leaves her papers on the wreck: in her chests, then in new chests on top of her, and only as a last resort lying about. */
    static void salvage(ServerLevel l, Vessel v, Iterable<BlockPos> wreck, BlockPos heart) {
        ArrayDeque<ItemStack> left = new ArrayDeque<>(unload(v)); if (left.isEmpty()) return;
        for (BlockPos p : wreck) if (l.getBlockEntity(p) instanceof ChestBlockEntity c && c.getLootTable() == null) { stow(c, left); if (left.isEmpty()) return; }
        for (int r = 0; r < 6 && !left.isEmpty(); r++) for (BlockPos p : BlockPos.betweenClosed(heart.offset(-r, 0, -r), heart.offset(r, 6 + r, r))) {
            if (left.isEmpty()) return; BlockState s = l.getBlockState(p); if (!s.isAir() && !(s.getBlock() instanceof LiquidBlock) || p.getY() >= l.getMaxBuildHeight()) continue;
            // no two side by side, which would become one large chest around whatever lies there
            boolean by = false; for (Direction d : Direction.Plane.HORIZONTAL) by |= l.getBlockState(p.relative(d)).getBlock() instanceof ChestBlock; if (by) continue;
            l.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.WATERLOGGED, s.getFluidState().is(Fluids.WATER)), 3); if (l.getBlockEntity(p) instanceof ChestBlockEntity c) stow(c, left);
        }
        for (ItemStack s : left) drop(l, heart, s);
    }
    private static void stow(ChestBlockEntity c, ArrayDeque<ItemStack> left) { for (int i = 0; i < c.getContainerSize() && !left.isEmpty(); i++) if (c.getItem(i).isEmpty()) c.setItem(i, left.poll()); c.setChanged(); }
    static void drop(ServerLevel l, BlockPos p, ItemStack s) { ItemEntity e = new ItemEntity(l, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, s); e.setUnlimitedLifetime(); l.addFreshEntity(e); }
}
