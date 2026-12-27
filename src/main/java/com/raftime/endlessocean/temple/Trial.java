package com.raftime.endlessocean.temple;

import com.raftime.endlessocean.isles.Isle;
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
import java.util.function.Supplier;

/**
 * The game of one temple. Exists only while players are near; everything worth keeping is in `s`, which is saved with the world.
 * One trial is shared by everybody there. It never asks who did what, so players can split up, join late or leave.
 */
public abstract class Trial {
    /** Tell clients, but wake no neighbours: moving water must not start to run. */
    static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    static final BlockState AIR = Blocks.AIR.defaultBlockState(), WATER = Blocks.WATER.defaultBlockState(), FALL = WATER.setValue(LiquidBlock.LEVEL, 8), LAVA = Blocks.LAVA.defaultBlockState();
    public final ServerLevel l; public final Site site; final List<Isle.Place> places; final CompoundTag s; final Reward reward; private final Runnable dirty; private final Map<String, Isle.Place> hooks = new HashMap<>();
    private final List<Isle.Place> guards = new ArrayList<>();

    Trial(ServerLevel l, Site site, CompoundTag s, Runnable dirty) {
        this.l = l; this.site = site; places = site.places(); this.s = s; this.dirty = dirty; boolean aged = !s.isEmpty() && s.getInt("v") < 2; texts = new Inscriptions(l, places, s, dirty, this::drawn); s.putInt("v", 2); reward = new Reward(this, aged);
        for (Isle.Place p : places) if (p.kind().equals(Anchor.HOOK)) { if (!p.arg().startsWith("sign:")) hooks.putIfAbsent(p.arg(), p); } else if (p.kind().equals(Anchor.GUARD)) guards.add(p);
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
    public final void tick(List<ServerPlayer> near, long t) {
        if (t % 40 == 0) texts.keep(); if (t % 20 == 0) { garrison(near); reward.tick(near); } if (t % 10 == 0) mend(near); run(near, t);
    }
    /** Nobody is near any more: take back what was only for the eye. */
    void sleep() {}
    public final boolean won() { return s.getBoolean("won"); }
    public final void reset() { for (String k : List.copyOf(s.getAllKeys())) s.remove(k); save(); }
    /** The trial is over, once and for all. Only the last correct station may call this: being somewhere, or breaking in, never does. */
    public final void win() {
        if (won()) return; reward.learn(); if (won()) return; s.putBoolean("won", true); save(); open(); reward.earned();
        BlockPos at = reward.at() == null ? new BlockPos(site.x(), 70, site.z()) : reward.at(); l.playSound(null, at, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 3, .8f); l.playSound(null, at, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1.5f, 1); for (ServerPlayer p : l.players()) if (Math.hypot(p.getX() - site.x(), p.getZ() - site.z()) < site.radius() + 20) p.displayClientMessage(text(name() + ".won"), false);
    }
    public final String payout() { return reward.state(); }
    @Nullable public final BlockPos rewardAt() { return reward.at(); }
    void save() { dirty.run(); }
    abstract String name();
    static Component text(String k, Object... a) { return Component.translatable("endlessocean.temple." + k, a); }
    /** A hint over the hotbar. */
    void tell(ServerPlayer p, String k, Object... a) { p.displayClientMessage(text(name() + "." + k, a), true); }

    int lit() { return s.getInt("lit"); }
    boolean lit(int i) { return (lit() >> i & 1) == 1; }
    void light(int i, BlockPos p) { s.putInt("lit", lit() | 1 << i); save(); bulb(p, true); glow(p, ParticleTypes.GLOW, 20, .7); l.playSound(null, p, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 1.5f, 1); l.playSound(null, p, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1, 1 + .15f * Integer.bitCount(lit())); }
    void bulb(BlockPos p, boolean on) { if (!l.isLoaded(p)) return; BlockState b = l.getBlockState(p); if (b.getBlock() instanceof CopperBulbBlock && b.getValue(CopperBulbBlock.LIT) != on) l.setBlock(p, b.setValue(CopperBulbBlock.LIT, on), Block.UPDATE_CLIENTS); }
    static BlockState lamp(boolean on) { return Blocks.WAXED_OXIDIZED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, on); }
    /** Makes every lamp of a list a station of its own. */
    void lamps(String n, List<BlockPos> at) { for (int i = 0; i < at.size(); i++) { int k = i; station(n + i, at.get(i), () -> lamp(lit(k))); } }
    void set(BlockPos p, BlockState b) { if (l.isLoaded(p) && l.getBlockState(p) != b) l.setBlock(p, b, QUIET); }
    void glow(BlockPos p, ParticleOptions k, int n, double d) { l.sendParticles(k, p.getX() + .5, p.getY() + .7, p.getZ() + .5, n, d, d, d, .02); }

    @Nullable Isle.Place hook(String n) { return hooks.get(n); }
    BlockPos at(String n) { Isle.Place p = hooks.get(n); if (p == null) throw new IllegalStateException(site + " has no place called " + n); return p.pos(); }
    double r(String n) { return hooks.get(n).r(); }
    /** All of hooks n0, n1, n2 ... in order, or every hook of one name in the order drawn. */
    List<BlockPos> all(String n) { List<BlockPos> o = new ArrayList<>(); if (hooks.containsKey(n + 0)) { for (int i = 0; hooks.containsKey(n + i); i++) o.add(at(n + i)); return o; } for (Isle.Place p : places) if (p.kind().equals(Anchor.HOOK) && p.arg().equals(n)) o.add(p.pos()); return o; }
    Iterable<BlockPos> span(String n) { return BlockPos.betweenClosed(at(n + ".a"), at(n + ".b")); }
    static boolean close(Entity e, BlockPos p, double r) { return e.distanceToSqr(p.getX() + .5, p.getY() + .5, p.getZ() + .5) < r * r; }
    static double flat(Entity e, BlockPos p) { return Math.hypot(e.getX() - p.getX() - .5, e.getZ() - p.getZ() - .5); }

    private final Inscriptions texts; @Nullable private Isle isle;
    /** The block the island's own drawing gives for a place; null where it gives none, or where the temple stands on no island (test worlds). */
    @Nullable private BlockState drawn(BlockPos p) { if (isle == null) for (Isle i : com.raftime.endlessocean.isles.Isles.near(l, new BlockPos(site.x(), 64, site.z()), 8)) if (i.id().equals(site.id())) isle = i; var b = isle == null ? null : isle.peek(); return b == null ? null : com.raftime.endlessocean.isles.IslePlacer.drawn(b, b.col(p.getX() - isle.x, p.getZ() - isle.z), p.getY() - isle.level() + b.sea); }
    /** For tests: what keeps an inscription from being read, empty when nothing does. */
    public final Inscriptions inscriptions() { return texts; }

    // ------------------------------------------------------------ guardians
    String mark() { return "eo_temple." + site.id(); }
    /** Those who only have to be there stand up once, when somebody comes near. A fort that fights in earnest overrides this. */
    void garrison(List<ServerPlayer> near) {
        int up = s.getInt("up"); if (won() || l.getDifficulty() == Difficulty.PEACEFUL) return;
        for (int i = 0; i < guards.size() && i < 31; i++) { Isle.Place g = guards.get(i); if ((up >> i & 1) == 1 || !l.isLoaded(g.pos())) continue; boolean seen = false; for (ServerPlayer p : near) seen |= close(p, g.pos(), 40); if (seen && Guardians.stand(l, g.pos(), g.arg(), mark()) != null) { up |= 1 << i; s.putInt("up", up); save(); } }
    }
    List<Isle.Place> guards() { return guards; }
    List<Mob> alive() { return l.getEntitiesOfClass(Mob.class, box(), m -> m.isAlive() && m.getTags().contains(mark())); }

    AABB box() { double r = site.radius() + 30; return new AABB(site.x() - r, l.getMinBuildHeight(), site.z() - r, site.x() + r, l.getMaxBuildHeight(), site.z() + r); }

    // ------------------------------------------------------------ stations: the few blocks a trial needs
    /** One thing a player works: a mirror, a bell, a lever. What it has done is kept in `s`; the block is only its face in the world and may be broken, buried or built over. */
    final class Station {
        final String key; final BlockPos home; final Supplier<BlockState> look; private long mended = -1000; private int crouch;
        Station(String key, BlockPos home, Supplier<BlockState> look) { this.key = key; this.home = home; this.look = look; }
        boolean whole() { return l.getBlockState(home).is(look.get().getBlock()); }
        /** Something else stands where it was. It is left alone; the station is worked through it. */
        boolean covered() { return !whole() && !(l.getBlockState(home).canBeReplaced() && look.get().canSurvive(l, home)); }
        /** Puts the block back into the shape its record says. */
        void show() { if (l.isLoaded(home) && whole() && l.getBlockState(home) != look.get()) l.setBlock(home, look.get(), 3); }
    }
    private final Map<String, Station> stations = new LinkedHashMap<>();
    Station station(String key, BlockPos home, Supplier<BlockState> look) { Station q = new Station(key, home, look); stations.put(key, q); return q; }
    final Collection<Station> parts() { return stations.values(); }
    public final Collection<BlockPos> stations() { return stations.values().stream().map(q -> q.home).toList(); }
    /** Whether a broken block belonged to the trial, so that breaking it again and again pays nothing. What somebody built in the same place is theirs. */
    final boolean owns(BlockPos p, BlockState b) { for (Station q : stations.values()) if (q.home.equals(p)) return b.is(q.look.get().getBlock()); return texts.owns(p, b) || prop(p, b) || won() && p.equals(reward.at()) && Reward.chest(b); }
    /** Moving scenery the trial sets again by itself. */
    boolean prop(BlockPos p, BlockState b) { return false; }
    /**
     * A broken station costs nothing to repair: crouch beside its place for a moment. If a block was built there, crouching works the station through that block.
     * No tool, no part and no second player is ever needed, and nothing anybody built is touched.
     */
    private void mend(List<ServerPlayer> near) {
        if (won()) return; long now = l.getGameTime();
        for (Station q : stations.values()) {
            if (!l.isLoaded(q.home) || q.whole()) { q.crouch = 0; continue; } boolean cover = q.covered(); if (now % 20 < 10) glow(q.home, cover ? ParticleTypes.ENCHANTED_HIT : ParticleTypes.SOUL_FIRE_FLAME, 4, .35); ServerPlayer hand = null;
            for (ServerPlayer p : near) if (close(p, q.home, 3.6) || p.getEyePosition().distanceTo(q.home.getCenter()) < 3.6) { if (p.isShiftKeyDown() && !p.isSpectator()) { hand = p; break; } p.displayClientMessage(text(cover ? "station.covered" : "station.lost"), true); }
            if (hand == null) { q.crouch = 0; continue; } if (++q.crouch < 3) continue; q.crouch = 0;
            if (cover) { use(hand, q.home, ItemStack.EMPTY); l.playSound(null, q.home, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, .6f, 1.2f); } else if (now - q.mended > 60) { q.mended = now; l.setBlock(q.home, q.look.get(), 3); l.playSound(null, q.home, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1, 1.1f); glow(q.home, ParticleTypes.WAX_ON, 16, .5); }
        }
    }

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
