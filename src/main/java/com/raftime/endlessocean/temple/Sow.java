package com.raftime.endlessocean.temple;

import com.raftime.endlessocean.isles.build.Flume;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

import java.util.*;

/**
 * A lever at the granary lets one seed go; two forks on the way decide which of three bowls it reaches. The forks stay as they are set, so one player can do it all, and they are read when the seed gets there,
 * so a partner may still turn them. A bowl that has its seed sprouts and draws one root from the granary door; a seed too many goes on the compost and the hopper is full again.
 */
final class Sow extends Trial {
    private static final String TAG = "eo_seed"; private static final int PACE = 3; private final BlockPos hub; private final int turn; private final List<BlockPos> bowls = all("bowl"), lamps = all("lamp"), forks = all("fork"); private Display.BlockDisplay seed; private int at = -1, target;

    Sow(ServerLevel l, Site i, CompoundTag s, Runnable d) {
        super(l, i, s, d); hub = at("stair"); turn = (int) r("stair"); lever("hopper", at("hopper"), () -> at >= 0); for (int k = 0; k < 2; k++) { int n = k; lever("fork" + k, forks.get(k), () -> right(n)); }
    }
    private void lever(String key, BlockPos p, java.util.function.BooleanSupplier on) { BlockState now = l.getBlockState(p), base = now.is(Blocks.LEVER) ? now : Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR); station(key, p, () -> base.setValue(LeverBlock.POWERED, on.getAsBoolean())); }
    @Override String name() { return "seed"; }
    private boolean right(int k) { return s.getBoolean("fork" + k); }
    private BlockPos world(int[] q) { int c = new int[]{1, 0, -1, 0}[turn & 3], n = new int[]{0, 1, 0, -1}[turn & 3]; return hub.offset(q[0] * c - q[2] * n, q[1], q[0] * n + q[2] * c); }
    /** The gates show from below which arm is open. */
    private void gates() { for (int k = 0; k < 2; k++) for (String e : new String[]{"l", "r"}) { BlockPos p = at("gate" + k + e); BlockState b = l.getBlockState(p); if (!b.isAir() && !b.is(Blocks.MANGROVE_PLANKS)) continue; set(p, e.equals("r") == right(k) ? AIR : Blocks.MANGROVE_PLANKS.defaultBlockState()); } }
    private void ready(boolean on) { bulb(at("full"), on); }
    @Override void restore() { drop(); strays(); for (Station q : List.copyOf(parts())) q.show(); gates(); ready(true); for (int i = 0; i < 3; i++) { bulb(lamps.get(i), lit(i)); if (lit(i) || won()) unbar(i); } }
    @Override void sleep() { drop(); strays(); }

    @Override public boolean use(ServerPlayer p, BlockPos b, ItemStack held) {
        int k = forks.indexOf(b); if (k >= 0) { if (won()) return true; s.putBoolean("fork" + k, !right(k)); save(); gates(); for (Station q : parts()) q.show(); l.playSound(null, b, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.2f, .7f); tell(p, right(k) ? "right" : "left"); return true; }
        if (!b.equals(at("hopper"))) return false; if (won()) return true; if (at >= 0) { tell(p, "rolling"); return true; } at = 0; target = -1; ready(false); for (Station q : parts()) q.show(); BlockPos w = world(Flume.way(0).get(0));
        seed = EntityType.BLOCK_DISPLAY.create(l); if (seed != null) { CompoundTag t = new CompoundTag(), bs = new CompoundTag(); bs.putString("Name", "minecraft:moss_block"); t.put("block_state", bs); t.putInt("teleport_duration", PACE); t.putFloat("view_range", 2); seed.load(t); seed.moveTo(w.getX(), w.getY() + .1, w.getZ(), 0, 0); seed.addTag(TAG); l.addFreshEntity(seed); }
        l.playSound(null, b, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1, .7f); l.playSound(null, w, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 1.5f, .7f); return true;
    }
    @Override void run(List<ServerPlayer> near, long t) {
        if (at < 0 || t % PACE != 0) return; if (at == Flume.FIRST) target = right(0) ? 1 : 0; else if (at == Flume.SECOND && target > 0) target = right(1) ? 2 : 1;
        List<int[]> way = Flume.way(Math.max(target < 0 ? 0 : target, 0)); if (at + 1 >= way.size()) { land(near, target); return; } BlockPos next = world(way.get(at + 1)); BlockState b = l.getBlockState(next);
        if (l.isLoaded(next) && b.isSolidRender(l, next)) { glow(next, ParticleTypes.SMOKE, 16, .4); for (ServerPlayer p : near) tell(p, "blocked", next.getX(), next.getY(), next.getZ()); drop(); refill(); return; }
        at++; if (seed != null) seed.moveTo(next.getX(), next.getY() + .1, next.getZ(), 0, 0); if (at % 2 == 0) l.playSound(null, next, SoundEvents.MOSS_STEP, SoundSource.BLOCKS, 1.5f, .8f); glow(next, ParticleTypes.COMPOSTER, 1, .2);
    }
    private void land(List<ServerPlayer> near, int i) {
        drop(); if (lit(i)) { BlockPos c = at("compost"); l.playSound(null, c, SoundEvents.COMPOSTER_FILL_SUCCESS, SoundSource.BLOCKS, 1.5f, .8f); glow(c, ParticleTypes.COMPOSTER, 20, .6); for (ServerPlayer p : near) tell(p, "taken"); refill(); return; }
        light(i, lamps.get(i)); sprout(bowls.get(i), i); unbar(i); l.playSound(null, at("root" + i + ".a"), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 2, .6f); int n = Integer.bitCount(lit()); if (n == 3) win(); else { for (ServerPlayer p : near) tell(p, "grown", n); refill(); }
    }
    private void refill() { ready(true); for (Station q : parts()) q.show(); }
    private void drop() { at = -1; if (seed != null) seed.discard(); seed = null; }
    private void strays() { for (Entity e : l.getEntitiesOfClass(Display.BlockDisplay.class, box(), e -> e.getTags().contains(TAG))) e.discard(); }
    private void grow(BlockPos p, BlockState b) { if (l.isLoaded(p) && l.getBlockState(p).isAir()) set(p, b); }
    private void sprout(BlockPos p, int i) {
        BlockState leaf = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true); int h = 3 + i; for (int y = 0; y < h; y++) grow(p.above(y), Blocks.MANGROVE_LOG.defaultBlockState()); BlockPos c = p.above(h); for (BlockPos q : BlockPos.betweenClosed(c.offset(-2, -1, -2), c.offset(2, 1, 2))) { int d = Math.abs(q.getX() - c.getX()) + Math.abs(q.getZ() - c.getZ()) + 2 * Math.max(0, q.getY() - c.getY()); if (d < 4) grow(q.immutable(), leaf); }
        glow(c, ParticleTypes.HAPPY_VILLAGER, 30, 1.5); l.playSound(null, p, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 2, .8f);
    }
    /** One root lets go of the granary door. Only the root itself is taken. */
    private void unbar(int i) { for (BlockPos q : span("root" + i)) if (l.isLoaded(q) && l.getBlockState(q).is(Blocks.MANGROVE_WOOD)) set(q, AIR); }
    @Override void open() { drop(); for (int i = 0; i < 3; i++) unbar(i); glow(at("root1.a"), ParticleTypes.HAPPY_VILLAGER, 40, 1.5); }
    @Override public String state() { return Integer.bitCount(lit()) + " of 3 bowls sown, forks " + (right(0) ? "right" : "left") + " and " + (right(1) ? "right" : "left") + (at >= 0 ? ", a seed on its way" : ""); }
}
