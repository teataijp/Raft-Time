package com.raftime.endlessocean.temple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/**
 * Three vanes behind shutters that open and close by turns, long enough for a full draw. An arrow of any player that strikes a vane, from wherever it was shot, locks it open for good.
 * The rack lends a bow and tops up a handful of arrows; both are marked, cannot be picked up again or handed on, and are gone when the trial is won or the borrower walks away.
 */
final class Vanes extends Trial {
    static final String LOAN = "eo_loan"; private static final int OPEN = 56, ROUND = 132, QUIVER = 6, DAILY = 96; private static final BlockState PANEL = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
    private final List<BlockPos> vanes = all("vane"), lamps = all("lamp"), wheel = all("wheel"); private final int[] turn = new int[3]; private int shown = -1, spin; private final Map<UUID, Integer> given = new HashMap<>(); private long day;

    Vanes(ServerLevel l, Site i, CompoundTag s, Runnable d) { super(l, i, s, d); for (int k = 0; k < 3; k++) { turn[k] = (int) r("vane" + k); station("vane" + k, vanes.get(k), Blocks.TARGET::defaultBlockState); } station("rack", at("rack"), Blocks.FLETCHING_TABLE::defaultBlockState); }
    @Override String name() { return "vane"; }
    /** Each vane has its window once in a round, one after the other with a short rest between. */
    boolean open(int k) { return won() || lit(k) || Math.floorMod(l.getGameTime() - turn[k] * (ROUND / 3L), (long) ROUND) < OPEN; }
    private void shutter(int k, boolean open) { for (BlockPos q : span("shutter" + k)) { if (!l.isLoaded(q)) continue; BlockState b = l.getBlockState(q); if (open ? b.is(PANEL.getBlock()) : b.isAir()) set(q, open ? AIR : PANEL); } }
    @Override void restore() { shown = -1; for (int k = 0; k < 3; k++) bulb(lamps.get(k), lit(k)); for (BlockPos q : wheel) bulb(q, false); shutters(); }
    private void shutters() { int now = 0; for (int k = 0; k < 3; k++) if (open(k)) now |= 1 << k; if (now == shown) return; for (int k = 0; k < 3; k++) { boolean o = (now >> k & 1) == 1; if (shown >= 0 && o == ((shown >> k & 1) == 1)) continue; shutter(k, o); if (shown >= 0) l.playSound(null, vanes.get(k), o ? SoundEvents.COPPER_TRAPDOOR_OPEN : SoundEvents.COPPER_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 2.5f, .7f + .2f * k); } shown = now; }

    @Override public boolean use(ServerPlayer p, BlockPos b, ItemStack held) {
        if (b.equals(at("rack"))) { if (!won()) lend(p); return true; } if (!vanes.contains(b)) return false; if (!won()) tell(p, "shoot"); return true;
    }
    private void lend(ServerPlayer p) {
        long now = l.getGameTime() / 24000; if (now != day) { day = now; given.clear(); } boolean bow = false; int arrows = 0; for (int i = 0; i < p.getInventory().getContainerSize(); i++) { ItemStack q = p.getInventory().getItem(i); if (!loan(q)) continue; if (q.is(Items.BOW)) bow = true; else arrows += q.getCount(); }
        if (!bow) { ItemStack q = mark(new ItemStack(Items.BOW)); q.set(DataComponents.DAMAGE, q.getMaxDamage() - 64); give(p, q); } int more = Math.min(QUIVER - arrows, DAILY - given.getOrDefault(p.getUUID(), 0)); if (more > 0) { give(p, mark(new ItemStack(Items.ARROW, more))); given.merge(p.getUUID(), more, Integer::sum); }
        l.playSound(null, at("rack"), SoundEvents.VILLAGER_WORK_FLETCHER, SoundSource.BLOCKS, 1, 1); tell(p, more > 0 || !bow ? "lent" : arrows > 0 ? "enough" : "empty");
    }
    private static void give(ServerPlayer p, ItemStack q) { if (!p.getInventory().add(q)) q.setCount(0); }
    private static ItemStack mark(ItemStack q) { CompoundTag t = new CompoundTag(); t.putBoolean(LOAN, true); q.set(DataComponents.CUSTOM_DATA, CustomData.of(t)); q.set(DataComponents.ITEM_NAME, Component.translatable("endlessocean.temple.vane.loan")); return q; }
    static boolean loan(ItemStack q) { CustomData d = q.get(DataComponents.CUSTOM_DATA); return !q.isEmpty() && d != null && d.contains(LOAN); }
    /** Takes back what was lent. */
    static void back(ServerPlayer p) { for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (loan(p.getInventory().getItem(i))) p.getInventory().setItem(i, ItemStack.EMPTY); }

    /** An arrow came to rest in a block; owner and place have been checked. */
    void struck(ServerPlayer p, AbstractArrow a, BlockPos b) {
        if (won()) return; for (int k = 0; k < 3; k++) { BlockPos v = vanes.get(k); if (lit(k) || !open(k) || !on(k, b)) continue; light(k, lamps.get(k)); shutters(); l.playSound(null, v, SoundEvents.ARROW_HIT_PLAYER, SoundSource.BLOCKS, 2, 1); glow(v, ParticleTypes.WAX_ON, 24, .8); int n = Integer.bitCount(lit()); if (n == 3) { win(); return; } for (ServerPlayer q : l.players()) if (close(q, v, 60)) tell(q, "locked", n); return; }
    }
    /** Whether a block belongs to the disc of a vane: three by three, in the plane of its shutter. */
    private boolean on(int k, BlockPos b) { BlockPos v = vanes.get(k), a = at("shutter" + k + ".a"), c = at("shutter" + k + ".b"); boolean x = a.getX() == c.getX(); return (x ? b.getX() == v.getX() && Math.abs(b.getZ() - v.getZ()) < 2 : b.getZ() == v.getZ() && Math.abs(b.getX() - v.getX()) < 2) && Math.abs(b.getY() - v.getY()) < 2; }

    @Override void run(List<ServerPlayer> near, long t) {
        if (!won()) shutters(); else for (int k = 0; k < 3; k++) shutter(k, true); int n = won() ? 4 : Integer.bitCount(lit()); if (n > 0 && t % (n == 4 ? 2 : 16 / n) == 0) { spin++; for (int i = 0; i < wheel.size(); i++) bulb(wheel.get(i), (i - spin & 3) == 0); }
        if (t % 6 == 0) for (int k = 0; k < 3; k++) if (lit(k)) glow(vanes.get(k), ParticleTypes.CLOUD, 1 + n, .5); if (t % 100 == 0) for (ServerPlayer p : l.getServer().getPlayerList().getPlayers()) if (won() || !near.contains(p)) back(p);
    }
    @Override void sleep() { for (ServerPlayer p : l.getServer().getPlayerList().getPlayers()) back(p); }
    @Override void open() { for (int k = 0; k < 3; k++) shutter(k, true); for (BlockPos q : span("door")) if (l.isLoaded(q) && l.getBlockState(q).is(Blocks.WAXED_WEATHERED_CUT_COPPER)) set(q, AIR); l.playSound(null, at("door.a"), SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 3, .5f); }
    /** Shutters come and go, so they pay nothing. */
    @Override boolean prop(BlockPos p, BlockState b) { if (!b.is(PANEL.getBlock())) return false; for (int k = 0; k < 3; k++) for (BlockPos q : span("shutter" + k)) if (q.equals(p)) return true; return false; }
    @Override public String state() { return Integer.bitCount(lit()) + " of 3 vanes locked"; }
}
