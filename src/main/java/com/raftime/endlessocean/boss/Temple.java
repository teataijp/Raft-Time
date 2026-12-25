package com.raftime.endlessocean.boss;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import com.raftime.endlessocean.isles.design.EndTemple;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.SeaData;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * The End temple at play: nobody changes its blocks or gets into its hall while its guardian lives; the Leviathan wakes when people come near,
 * goes back to sleep when all have left, and once beaten the gate opens for good. Exactly one per world, in ocean worlds only.
 */
public final class Temple {
    private Temple() {}
    /** The body of the temple, the ring sea around it where the fight is held, and how far away the guardian forgets. All from the middle, in blocks. */
    static final double BODY = 63, RING = 87, WAKE = 135, ARENA = 165, FORGET = 260;
    private static final int SEA = 63, ALONE = 60 * 20;

    /** Saved with the world. */
    public static final class Data extends SavedData {
        public boolean beaten, open; public int gone;
        static Data get(MinecraftServer s) { return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(Data::new, Data::load, null), "endlessocean_temple"); }
        static Data load(CompoundTag t, HolderLookup.Provider p) { Data d = new Data(); d.beaten = t.getBoolean("beaten"); d.open = t.getBoolean("open"); return d; }
        @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider p) { t.putBoolean("beaten", beaten); t.putBoolean("open", open); return t; }
    }

    // where it is; read by the block guard on every change, so plain fields
    private static volatile Level world; private static volatile boolean sealed; private static volatile int cx, cz; private static int turn = -1; private static boolean pass;
    private static int alone, opening = -1, rest;

    public static void init() { NeoForge.EVENT_BUS.register(Temple.class); TempleStorm.init(); }
    public static boolean isStronghold(Holder<Structure> s) { return s.value().step() == net.minecraft.world.level.levelgen.GenerationStep.Decoration.STRONGHOLDS || s.unwrapKey().map(k -> k.location().getPath().contains("stronghold")).orElse(false); }
    /** Middle of the temple of an ocean world, or null. */
    public static BlockPos where(ServerLevel l) { Atlas a = l.dimension() == Level.OVERWORLD ? Isles.of(l) : null; Isle i = a == null ? null : a.temple(); return i == null ? null : new BlockPos(i.x, SEA + EndTemple.FLOOR, i.z); }
    public static boolean beaten(MinecraftServer s) { return Data.get(s).beaten; }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        reset(); ServerLevel l = e.getServer().overworld(); BlockPos p = where(l); if (p == null) return; cx = p.getX(); cz = p.getZ(); world = l; sealed = !Data.get(e.getServer()).beaten; TempleStorm.server(l, cx, cz); Isles.of(l).temple().prepare();
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { reset(); }
    private static void reset() { world = null; sealed = false; turn = -1; pass = false; alone = 0; opening = -1; rest = 0; TempleStorm.server(null, 0, 0); }

    // ---------------------------------------------------------------- the seal

    /** Whether a block belongs to the closed temple: its rock and hall, and the stair up to the gate. Asked for every block change, so the cheap tests come first. */
    public static boolean guards(Level l, BlockPos p) {
        if (!sealed || pass || l != world) return false; int dx = p.getX() - cx, dz = p.getZ() - cz; if (Math.abs(dx) > 97 || Math.abs(dz) > 97 || p.getY() < SEA - EndTemple.SEA || p.getY() > SEA + EndTemple.HIGH) return false;
        if (dx * dx + dz * dz < BODY * BODY) return true; if (!learn()) return true; double[] q = local(dx + .5, dz + .5); return Math.abs(q[0]) < 22 && q[1] < 0 && q[1] > -96;
    }
    /** Quarter turns of the drawing, known once the island is built. */
    private static boolean learn() {
        if (turn >= 0) return true; Level w = world; if (w == null) return false; Isle i = Isles.of(w).temple(); List<Isle.Place> p = i.placesNow(); if (p == null) { i.prepare(); return false; }
        for (Isle.Place q : p) if (q.kind().equals(Anchor.HOOK) && q.arg().equals("turn")) turn = (int) q.r(); return turn >= 0;
    }
    /** Offset from the middle in the unturned drawing, where the stair runs to -z. */
    private static double[] local(double x, double z) { for (int i = 0; i < turn; i++) { double t = x; x = -z; z = t; } return new double[]{x, z}; }
    private static Vec3 place(double x, double y, double z) { for (int i = 0; i < turn; i++) { double t = x; x = z; z = -t; } return new Vec3(cx + x, y, cz + z); }

    /** Inside the hall or the passage behind the doors. */
    private static boolean inHall(Vec3 p) { if (p.y < SEA + EndTemple.FLOOR - 1 || p.y > SEA + EndTemple.FLOOR + 60 || turn < 0) return false; double x = p.x - cx, z = p.z - cz; double[] q = local(x, z); return x * x + z * z < 33 * 33 || Math.abs(q[0]) < 9 && q[1] < 0 && q[1] > EndTemple.GATE_Z + 3; }
    private static boolean free(Entity e) { return e instanceof ServerPlayer p && (p.isCreative() || p.isSpectator()); }

    @SubscribeEvent public static void broken(BlockEvent.BreakEvent e) { if (e.getLevel() instanceof Level l && guards(l, e.getPos())) { e.setCanceled(true); if (e.getPlayer() instanceof ServerPlayer p) say(p, "endlessocean.temple.sealed", "The temple cannot be harmed while its guardian lives"); } }
    @SubscribeEvent public static void struck(PlayerInteractEvent.LeftClickBlock e) { if (e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START && e.getEntity() instanceof ServerPlayer p && guards(p.level(), e.getPos())) say(p, "endlessocean.temple.sealed", "The temple cannot be harmed while its guardian lives"); }
    /** What cannot be broken gives nothing either, or blasts and drills would copy its blocks. */
    @SubscribeEvent public static void blast(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate e) { if (sealed && e.getLevel() == world) e.getAffectedBlocks().removeIf(p -> guards(e.getLevel(), p)); }
    @SubscribeEvent public static void yields(net.neoforged.neoforge.event.level.BlockDropsEvent e) { if (guards(e.getLevel(), e.getPos())) e.setCanceled(true); }
    /** Pearls, chorus fruit and the like. */
    @SubscribeEvent public static void jumped(EntityTeleportEvent e) { if (sealed && e.getEntity().level() == world && !free(e.getEntity()) && learn() && inHall(e.getTarget())) { e.setCanceled(true); if (e.getEntity() instanceof ServerPlayer p) say(p, "endlessocean.temple.kept_out", "Something in the temple throws you back"); } }
    @SubscribeEvent public static void spoils(LivingExperienceDropEvent e) { if (Encounter.isBoss(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void joins(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) { if (!e.loadedFromDisk() && e.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity && e.getLevel() == world && Encounter.spoils((ServerLevel) world, e.getEntity())) e.setCanceled(true); }
    static void say(ServerPlayer p, String key, String en) { p.displayClientMessage(Component.translatableWithFallback(key, en), true); }

    // ---------------------------------------------------------------- the fight

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!(world instanceof ServerLevel l) || e.getServer().tickRateManager().isFrozen()) return; long t = l.getGameTime(); TempleStorm.tick(l); if (l.players().isEmpty()) return;
        if (opening >= 0) open(l); if (t % 5 != 0) return; Data d = Data.get(e.getServer());
        for (ServerPlayer p : l.players()) if (p.isAlive() && near(p) < 45 && learn() && inHall(p.position())) { // whatever way they came, waypoints and other mods included
            if (sealed) { if (!free(p)) { Vec3 q = place(.5, SEA + 2.1, -87.5); p.stopRiding(); p.teleportTo(l, q.x, q.y, q.z, p.getYRot(), p.getXRot()); p.fallDistance = 0; say(p, "endlessocean.temple.kept_out", "Something in the temple throws you back"); l.playSound(null, BlockPos.containing(q), SoundEvents.CONDUIT_DEACTIVATE, SoundSource.BLOCKS, 1, .7f); } }
            else arrived(p);
        }
        if (d.beaten) { if (!d.open && opening < 0 && t % 100 == 0 && l.hasChunkAt(new BlockPos(cx, SEA, cz))) opening = 0; return; } if (t % 20 != 0 || !learn()) return;
        SeaData s = SeaData.get(e.getServer()); int close = 0, about = 0; ServerPlayer first = null;
        for (ServerPlayer p : l.players()) { if (p.isSpectator() || !p.isAlive()) continue; double r = near(p); if (r < FORGET) about++; if (r < WAKE && p.getY() < SEA + 150 && !p.isCreative()) { close++; if (first == null || near(first) > r) first = p; } }
        if (Encounter.guarding(s)) { // it only forgets when everybody has been gone for a minute: dying and coming back within that time finds it as it was
            if (about > 0) alone = 0; else if ((alone += 20) >= ALONE) { Encounter.dismiss(l, s); alone = 0; rest = 5; } return;
        }
        if (rest > 0) { rest--; return; }
        if (close > 0 && s.phase == SeaData.Phase.NONE && Encounter.guard(l, s, water(l, first.position()))) { alone = 0; for (ServerPlayer p : l.players()) if (near(p) < FORGET) say(p, "endlessocean.temple.wakes", "The guardian of the temple wakes"); }
    }
    private static double near(Entity p) { return Math.hypot(p.getX() - cx, p.getZ() - cz); }
    static Vec3 middle() { return new Vec3(cx, SEA, cz); }

    /** Deep water of the ring sea closest to a point, with nothing floating on it. Null when the ring is not loaded yet. */
    static Vec3 water(ServerLevel l, Vec3 to) {
        double a = Math.atan2(to.z - cz, to.x - cx); Ocean o = Ocean.of(l);
        for (int i = 0; i < 48; i++) for (double r : new double[]{RING, RING + 10, RING - 8, RING + 45}) {
            double b = a + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 24, x = cx + Math.cos(b) * r, z = cz + Math.sin(b) * r; boolean ok = true;
            for (int k = 0; k < 9 && ok; k++) { double sx = x + (k % 3 - 1) * 8, sz = z + (k / 3 - 1) * 8; ok = l.hasChunk(Mth.floor(sx) >> 4, Mth.floor(sz) >> 4) && o.depth(l, Mth.floor(sx / Ocean.CELL), Mth.floor(sz / Ocean.CELL)) > .99 && Ships.over(l, new Vec3(sx, SEA, sz)) == null; } if (ok) return new Vec3(x, SEA - 1, z);
        } return null;
    }
    /** Keeps the guardian in the ring sea and the water outside the reef: neither in the rock nor off to the horizon. */
    static Vec3 hold(Vec3 p, double wide) { double x = p.x - cx, z = p.z - cz, r = Math.sqrt(x * x + z * z), in = BODY + 7 + wide, q = Mth.clamp(r, in, ARENA); return q == r || r < .01 ? p : new Vec3(cx + x * q / r, p.y, cz + z * q / r); }

    /** The guardian is dead. */
    static void won(ServerLevel l) {
        Data d = Data.get(l.getServer()); if (d.beaten) return; d.beaten = true; d.setDirty(); opening = 0;
        for (ServerPlayer p : l.players()) if (near(p) < FORGET) { l.playSound(null, p.blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.AMBIENT, 2, .6f); say(p, "endlessocean.temple.open", "The guardian is dead. The temple opens"); }
    }
    /** For operators and tests: opens the temple without a fight, or closes the book on it again. */
    public static void settle(ServerLevel l, boolean beaten) { Data d = Data.get(l.getServer()); d.beaten = beaten; d.open &= beaten; d.setDirty(); sealed = !beaten; opening = beaten && !d.open ? 0 : -1; }

    /** The doors crumble from the top down, over six seconds. */
    private static void open(ServerLevel l) {
        if (!learn() || !l.hasChunkAt(BlockPos.containing(place(.5, SEA, EndTemple.GATE_Z)))) return; int up = 36 - opening / 3; opening++; if (opening % 3 != 1) return; if (up <= 0) { Data d = Data.get(l.getServer()); d.open = true; d.setDirty(); opening = -1; sealed = false; return; }
        pass = true; int n = 0; try { for (int x = -10; x < 10; x++) for (int z = EndTemple.GATE_Z - 3; z < EndTemple.GATE_Z + 3; z++) {
            if (!EndTemple.door(x + .5, up - .5, z + .5)) continue; BlockPos p = BlockPos.containing(place(x + .5, SEA + EndTemple.FLOOR + up + .5, z + .5)); BlockState s = l.getBlockState(p); if (s.isAir()) continue; if (n++ % 5 == 0) l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + .5, p.getY() + .5, p.getZ() + .5, 8, .4, .4, .4, .05); l.setBlock(p, Blocks.AIR.defaultBlockState(), 2); } } finally { pass = false; }
        if (n > 0) l.playSound(null, BlockPos.containing(place(.5, SEA + EndTemple.FLOOR + up, EndTemple.GATE_Z)), SoundEvents.DEEPSLATE_BRICKS_BREAK, SoundSource.BLOCKS, 3, .5f);
    }

    /** The pack's quest wants the advancement for finding a stronghold. This is what there is to find here. */
    private static void arrived(ServerPlayer p) {
        AdvancementHolder a = p.server.getAdvancements().get(ResourceLocation.withDefaultNamespace("story/follow_ender_eye")); if (a == null) return; var g = p.getAdvancements().getOrStartProgress(a); if (!g.isDone()) for (String c : g.getRemainingCriteria()) p.getAdvancements().award(a, c);
    }
}
