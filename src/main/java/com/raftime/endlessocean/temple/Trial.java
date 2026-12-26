package com.raftime.endlessocean.temple;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * The game of one temple. Exists only while players are near; everything worth keeping is in `s`, which is saved with the world.
 * One trial is shared by everybody there. It never asks who did what, so players can split up, join late or leave.
 */
public abstract class Trial {
    /** Tell clients, but wake no neighbours: moving water must not start to run. */
    static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    static final BlockState AIR = Blocks.AIR.defaultBlockState(), WATER = Blocks.WATER.defaultBlockState(), FALL = WATER.setValue(LiquidBlock.LEVEL, 8), LAVA = Blocks.LAVA.defaultBlockState();
    public final ServerLevel l; public final Isle isle; final List<Isle.Place> places; final CompoundTag s; private final Runnable dirty; private final Map<String, Isle.Place> hooks = new HashMap<>();
    private final List<Isle.Place> texts = new ArrayList<>(), guards = new ArrayList<>();

    Trial(ServerLevel l, Isle isle, List<Isle.Place> places, CompoundTag s, Runnable dirty) {
        this.l = l; this.isle = isle; this.places = places; this.s = s; this.dirty = dirty;
        for (Isle.Place p : places) if (p.kind().equals(Anchor.HOOK)) { if (p.arg().startsWith("sign:")) texts.add(p); else hooks.putIfAbsent(p.arg(), p); } else if (p.kind().equals(Anchor.GUARD)) guards.add(p);
    }

    // ------------------------------------------------------------ what a temple does
    /** Puts blocks into the state that was saved; called when the temple wakes up. */
    void restore() {}
    /** t counts ticks while somebody is near. */
    abstract void run(List<ServerPlayer> near, long t);
    /** A click on a block. True when it belonged to the trial. */
    public boolean use(ServerPlayer p, BlockPos at, ItemStack held) { return false; }
    void slain(LivingEntity e) {}
    /** Something was pulled out of the water near the temple. Returns an extra catch, or empty. */
    public ItemStack fished(ServerPlayer p) { return ItemStack.EMPTY; }
    /** Removes whatever hides the reward. */
    void open() {}
    /** One line for /temple. */
    public abstract String state();

    // ------------------------------------------------------------ shared machinery
    public final void tick(List<ServerPlayer> near, long t) { if (t % 40 == 0 && !texts.isEmpty()) texts.removeIf(this::write); if (t % 20 == 0) garrison(near); run(near, t); }
    public final boolean won() { return s.getBoolean("won"); }
    public final void reset() { for (String k : List.copyOf(s.getAllKeys())) s.remove(k); save(); }
    /** The trial is over: the way opens and the chest stands there, once and for all. */
    public final void win() {
        if (won()) return; s.putBoolean("won", true); save(); open(); Isle.Place r = hooks.get("reward");
        if (r != null) { boolean wet = l.getFluidState(r.pos()).isSource() || l.getFluidState(r.pos().above()).isSource(); l.setBlock(r.pos(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.WATERLOGGED, wet), 3); if (l.getBlockEntity(r.pos()) instanceof RandomizableContainerBlockEntity c) { c.setLootTable(IslePlacer.loot("temple:" + isle.type().name()), l.random.nextLong()); c.setChanged(); } glow(r.pos(), ParticleTypes.END_ROD, 60, 1.2); }
        BlockPos at = r == null ? new BlockPos(isle.x, 70, isle.z) : r.pos(); l.playSound(null, at, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 3, .8f); l.playSound(null, at, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1.5f, 1); for (ServerPlayer p : l.players()) if (Math.hypot(p.getX() - isle.x, p.getZ() - isle.z) < isle.radius() + 20) p.displayClientMessage(text(name() + ".won"), false);
    }
    void save() { dirty.run(); }
    abstract String name();
    static Component text(String k, Object... a) { return Component.translatable("endlessocean.temple." + k, a); }
    /** A hint over the hotbar. */
    void tell(ServerPlayer p, String k, Object... a) { p.displayClientMessage(text(name() + "." + k, a), true); }

    int lit() { return s.getInt("lit"); }
    boolean lit(int i) { return (lit() >> i & 1) == 1; }
    void light(int i, BlockPos p) { s.putInt("lit", lit() | 1 << i); save(); bulb(p, true); glow(p, ParticleTypes.GLOW, 20, .7); l.playSound(null, p, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 1.5f, 1); l.playSound(null, p, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1, 1 + .15f * Integer.bitCount(lit())); }
    void bulb(BlockPos p, boolean on) { if (!l.isLoaded(p)) return; BlockState b = l.getBlockState(p); if (b.getBlock() instanceof CopperBulbBlock && b.getValue(CopperBulbBlock.LIT) != on) l.setBlock(p, b.setValue(CopperBulbBlock.LIT, on), Block.UPDATE_CLIENTS); }
    void set(BlockPos p, BlockState b) { if (l.isLoaded(p) && l.getBlockState(p) != b) l.setBlock(p, b, QUIET); }
    void glow(BlockPos p, ParticleOptions k, int n, double d) { l.sendParticles(k, p.getX() + .5, p.getY() + .7, p.getZ() + .5, n, d, d, d, .02); }

    @Nullable Isle.Place hook(String n) { return hooks.get(n); }
    BlockPos at(String n) { Isle.Place p = hooks.get(n); if (p == null) throw new IllegalStateException(isle + " has no place called " + n); return p.pos(); }
    double r(String n) { return hooks.get(n).r(); }
    /** All of hooks n0, n1, n2 ... in order, or every hook of one name in the order drawn. */
    List<BlockPos> all(String n) { List<BlockPos> o = new ArrayList<>(); if (hooks.containsKey(n + 0)) { for (int i = 0; hooks.containsKey(n + i); i++) o.add(at(n + i)); return o; } for (Isle.Place p : places) if (p.kind().equals(Anchor.HOOK) && p.arg().equals(n)) o.add(p.pos()); return o; }
    Iterable<BlockPos> span(String n) { return BlockPos.betweenClosed(at(n + ".a"), at(n + ".b")); }
    static boolean close(Entity e, BlockPos p, double r) { return e.distanceToSqr(p.getX() + .5, p.getY() + .5, p.getZ() + .5) < r * r; }
    static double flat(Entity e, BlockPos p) { return Math.hypot(e.getX() - p.getX() - .5, e.getZ() - p.getZ() - .5); }

    /** Writes an inscription. True when done. */
    private boolean write(Isle.Place q) {
        if (!l.isLoaded(q.pos())) return false; BlockState b = l.getBlockState(q.pos()); if (!(b.getBlock() instanceof SignBlock)) return true; if (!(l.getBlockEntity(q.pos()) instanceof SignBlockEntity e)) return true; if (e.isWaxed()) return true;
        SignText t = e.getFrontText(); for (int i = 0; i < 4; i++) t = t.setMessage(i, Component.translatable("endlessocean.sign." + q.arg().substring(5) + "." + (i + 1))); e.setText(t.setColor(net.minecraft.world.item.DyeColor.CYAN).setHasGlowingText(true), true); e.setWaxed(true); e.setChanged(); l.sendBlockUpdated(q.pos(), b, b, 3); return true;
    }

    // ------------------------------------------------------------ guardians
    String mark() { return "eo_temple." + isle.id(); }
    /** Those who only have to be there stand up once, when somebody comes near. A fort that fights in earnest overrides this. */
    void garrison(List<ServerPlayer> near) {
        int up = s.getInt("up"); if (won() || l.getDifficulty() == Difficulty.PEACEFUL) return;
        for (int i = 0; i < guards.size() && i < 31; i++) { Isle.Place g = guards.get(i); if ((up >> i & 1) == 1 || !l.isLoaded(g.pos())) continue; boolean seen = false; for (ServerPlayer p : near) seen |= close(p, g.pos(), 40); if (seen && Guardians.stand(l, g.pos(), g.arg(), mark()) != null) { up |= 1 << i; s.putInt("up", up); save(); } }
    }
    List<Isle.Place> guards() { return guards; }
    List<Mob> alive() { return l.getEntitiesOfClass(Mob.class, new AABB(isle.x - isle.radius() - 30, l.getMinBuildHeight(), isle.z - isle.radius() - 30, isle.x + isle.radius() + 30, l.getMaxBuildHeight(), isle.z + isle.radius() + 30), m -> m.isAlive() && m.getTags().contains(mark())); }

    // ------------------------------------------------------------ water that comes and goes
    /** A round basin whose water stands at `level` (world height of the highest wet layer) and moves one layer at a time between the heights of a timetable. */
    class Tide {
        final BlockPos c; final double r, r2; final int split, every; final int[][] plan; int level; private long next; private int step;
        /** r2: a wider ring that belongs to the basin up to and including height split. plan: {level, ticks held}. */
        Tide(BlockPos c, double r, double r2, int split, int start, int every, int[]... plan) { this.c = c; this.r = r; this.r2 = r2; this.split = split; this.every = every; this.plan = plan; level = s.contains("tide") ? s.getInt("tide") : start; step = s.getInt("step") % plan.length; }
        boolean steady() { return level == plan[step][0]; }
        void run(long t) {
            if (next == 0) next = steady() ? t + plan[step][1] / 2 : t; if (t < next) return;
            if (steady()) { step = (step + 1) % plan.length; s.putInt("step", step); l.playSound(null, c, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundSource.BLOCKS, 3, .6f); }
            boolean up = plan[step][0] > level; if (up) layer(++level, true); else if (plan[step][0] < level) layer(level--, false); s.putInt("tide", level); save(); next = t + (steady() ? plan[step][1] : every); moved();
        }
        void moved() {}
        private void layer(int y, boolean wet) {
            double q = y <= split ? Math.max(r, r2) : r; int n = (int) Math.ceil(q); BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) { if (x * x + z * z >= q * q) continue; p.set(c.getX() + x, y, c.getZ() + z); if (!l.isLoaded(p)) continue; BlockState b = l.getBlockState(p); if (wet ? b.isAir() || b.is(Blocks.WATER) && !b.getFluidState().isSource() : b.is(Blocks.WATER)) l.setBlock(p, wet ? WATER : AIR, QUIET); }
        }
    }
}
