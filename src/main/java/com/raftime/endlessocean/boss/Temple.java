package com.raftime.endlessocean.boss;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import com.raftime.endlessocean.isles.design.EndTemple;
import com.raftime.endlessocean.session.SeaData;
import com.raftime.endlessocean.ship.Fleet;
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
    /** The body of the temple: how far from the middle its seal can reach at all; how near its shore somebody wakes the guardian, and how far off it lets them go. In blocks. */
    static final double WAKE = 200, FORGET = 340; private static final int FAR = 160;
    private static final int SEA = 63, ALONE = 60 * 20;

    /** Saved with the world. */
    public static final class Data extends SavedData {
        public boolean beaten, open; public int gone;
        static Data get(MinecraftServer s) { return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(Data::new, Data::load, null), "endlessocean_temple"); }
        static Data load(CompoundTag t, HolderLookup.Provider p) { Data d = new Data(); d.beaten = t.getBoolean("beaten"); d.open = t.getBoolean("open"); return d; }
        @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider p) { t.putBoolean("beaten", beaten); t.putBoolean("open", open); return t; }
    }

    // where it is; read by the block guard on every change, so plain fields
    private static volatile Level world; private static volatile boolean sealed; private static volatile int cx, cz; private static Form form; private static boolean pass;
    private static int alone, opening = -1, rest; private static double[] shore;

    public static void init() { NeoForge.EVENT_BUS.register(Temple.class); TempleStorm.init(); }
    public static boolean isStronghold(Holder<Structure> s) { return s.value().step() == net.minecraft.world.level.levelgen.GenerationStep.Decoration.STRONGHOLDS && !s.unwrapKey().map(k -> k.location().getPath().contains("sign")).orElse(false) /* signposts are filed there too */ || s.unwrapKey().map(k -> k.location().getPath().contains("stronghold")).orElse(false); }
    /** Middle of the temple of an ocean world, or null. */
    public static BlockPos where(ServerLevel l) { Atlas a = l.dimension() == Level.OVERWORLD ? Isles.of(l) : null; Isle i = a == null ? null : a.temple(); return i == null ? null : new BlockPos(i.x, SEA + EndTemple.FLOOR, i.z); }
    public static boolean beaten(MinecraftServer s) { return Data.get(s).beaten; }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        reset(); ServerLevel l = e.getServer().overworld(); BlockPos p = where(l); if (p == null) return; cx = p.getX(); cz = p.getZ(); world = l; sealed = !Data.get(e.getServer()).beaten; TempleStorm.server(l, cx, cz); Isles.of(l).temple().prepare();
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { reset(); }
    private static void reset() { world = null; sealed = false; form = null; pass = false; alone = 0; opening = -1; rest = 0; shore = null; TempleStorm.server(null, 0, 0); }

    // ---------------------------------------------------------------- the seal

    /** Whether a block belongs to the closed temple: its rock and hall, and the stair up to the gate. Asked for every block change, so the cheap tests come first. */
    public static boolean guards(Level l, BlockPos p) {
        if (!sealed || pass || l != world) return false; int dx = p.getX() - cx, dz = p.getZ() - cz; if (Math.abs(dx) > FAR || Math.abs(dz) > FAR || p.getY() < SEA - EndTemple.SEA || p.getY() > SEA + EndTemple.HIGH) return false;
        Form f = form; return f == null && !learn() ? Math.abs(dx) < 97 && Math.abs(dz) < 97 : form.keeps(dx, p.getY() - SEA, dz);
    }
    /** Reads the drawing, once the island is built. */
    private static boolean learn() {
        if (form != null) return true; Level w = world; if (w == null) return false; Isle i = Isles.of(w).temple(); List<Isle.Place> p = i.placesNow(); if (p == null) { i.prepare(); return false; } form = Form.read(p, cx, cz); return form != null;
    }
    /** What the encounter knows about the island it is held at. dx, dz count from the middle of the island, y from the sea. */
    interface Form {
        boolean keeps(int dx, int y, int dz);
        /** Inside the hall or the passage behind the door. */
        boolean hall(double dx, double y, double dz);
        Vec3 quay(); int height(); /** One course of the door, from its foot (0) up. */ List<BlockPos> door(int up);
        /** A layout of 2.1 says all of it in hooks; the temple of 2.0 only says how it was turned. Null for something that is neither. */
        static Form read(List<Isle.Place> all, int cx, int cz) {
            int turn = -1; boolean frame = false; for (Isle.Place q : all) if (q.kind().equals(Anchor.HOOK)) { if (q.arg().equals("turn")) turn = (int) q.r(); frame |= q.arg().equals("frame"); } return turn < 0 ? null : frame ? new Drawn(all, cx, cz) : new First(turn, cx, cz);
        }
    }
    private static final class Drawn implements Form {
        private final List<BoundingBox> seal, hall, door; private final Vec3 quay; private final int cx, cz;
        Drawn(List<Isle.Place> all, int cx, int cz) { this.cx = cx; this.cz = cz; seal = boxes(all, "seal"); hall = boxes(all, "hall"); door = boxes(all, "door"); quay = all.stream().filter(q -> q.kind().equals(Anchor.HOOK) && q.arg().equals("quay")).map(q -> Vec3.atBottomCenterOf(q.pos())).findFirst().orElseThrow(); }
        private static List<BoundingBox> boxes(List<Isle.Place> all, String kind) { List<BoundingBox> o = new ArrayList<>(); BlockPos p = null; for (Isle.Place q : all) if (q.kind().equals(Anchor.HOOK) && q.arg().equals(kind)) { if (p == null) p = q.pos(); else { o.add(BoundingBox.fromCorners(p, q.pos())); p = null; } } return List.copyOf(o); }
        private static boolean in(List<BoundingBox> l, int x, int y, int z) { for (BoundingBox b : l) if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ() && y >= b.minY() && y <= b.maxY()) return true; return false; }
        @Override public boolean keeps(int dx, int y, int dz) { return in(seal, cx + dx, SEA + y, cz + dz) || in(door, cx + dx, SEA + y, cz + dz); }
        @Override public boolean hall(double dx, double y, double dz) { return in(hall, Mth.floor(cx + dx), Mth.floor(SEA + y), Mth.floor(cz + dz)); }
        @Override public Vec3 quay() { return quay; }
        @Override public int height() { int h = 0; for (BoundingBox b : door) h = Math.max(h, b.getYSpan()); return h; }
        @Override public List<BlockPos> door(int up) { List<BlockPos> o = new ArrayList<>(); for (BoundingBox b : door) if (up < b.getYSpan()) for (int x = b.minX(); x <= b.maxX(); x++) for (int z = b.minZ(); z <= b.maxZ(); z++) o.add(new BlockPos(x, b.minY() + up, z)); return o; }
    }
    /** The temple of 2.0. */
    private record First(int turn, int cx, int cz) implements Form {
        /** Offset from the middle in the unturned drawing, where the stair runs to -z. */
        private double[] local(double x, double z) { for (int i = 0; i < turn; i++) { double t = x; x = -z; z = t; } return new double[]{x, z}; }
        private Vec3 place(double x, double y, double z) { for (int i = 0; i < turn; i++) { double t = x; x = z; z = -t; } return new Vec3(cx + x, y, cz + z); }
        @Override public boolean keeps(int dx, int y, int dz) { if (Math.abs(dx) > 97 || Math.abs(dz) > 97) return false; if (dx * dx + dz * dz < 63 * 63) return true; double[] q = local(dx + .5, dz + .5); return Math.abs(q[0]) < 22 && q[1] < 0 && q[1] > -96; }
        @Override public boolean hall(double x, double y, double z) { if (y < EndTemple.FLOOR - 1 || y > EndTemple.FLOOR + 60) return false; double[] q = local(x, z); return x * x + z * z < 33 * 33 || Math.abs(q[0]) < 9 && q[1] < 0 && q[1] > EndTemple.GATE_Z + 3; }
        @Override public Vec3 quay() { return place(.5, SEA + 2.1, -87.5); }
        @Override public int height() { return 36; }
        @Override public List<BlockPos> door(int up) { List<BlockPos> o = new ArrayList<>(); for (int x = -10; x < 10; x++) for (int z = EndTemple.GATE_Z - 3; z < EndTemple.GATE_Z + 3; z++) if (EndTemple.door(x + .5, up + .5, z + .5)) o.add(BlockPos.containing(place(x + .5, SEA + EndTemple.FLOOR + up + 1.5, z + .5))); return o; }
    }

    private static boolean inHall(Vec3 p) { Form f = form; return f != null && f.hall(p.x - cx, p.y - SEA, p.z - cz); }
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
        for (ServerPlayer p : l.players()) if (p.isAlive() && near(p) < 100 && learn() && inHall(p.position())) { // whatever way they came, waypoints and other mods included
            if (sealed) { if (!free(p)) { Vec3 q = form.quay(); p.stopRiding(); p.teleportTo(l, q.x, q.y, q.z, p.getYRot(), p.getXRot()); p.fallDistance = 0; say(p, "endlessocean.temple.kept_out", "Something in the temple throws you back"); l.playSound(null, BlockPos.containing(q), SoundEvents.CONDUIT_DEACTIVATE, SoundSource.BLOCKS, 1, .7f); } }
            else arrived(p);
        }
        if (d.beaten) { if (!d.open && opening < 0 && t % 100 == 0 && l.hasChunkAt(new BlockPos(cx, SEA, cz))) opening = 0; return; } if (t % 20 != 0 || !learn()) return; if (shore == null) shore = shore(Isles.of(l).temple());
        SeaData s = SeaData.get(e.getServer()); int about = 0; ServerPlayer first = null;
        for (ServerPlayer p : l.players()) { if (p.isSpectator() || !p.isAlive()) continue; if (about(p)) about++; double r = ashore(p); if (r < WAKE + 120 && afloat(p) && s.phase == SeaData.Phase.NONE) Opening.prepare(l, p); if (r < WAKE && afloat(p) && (first == null || ashore(first) > r)) first = p; }
        if (Encounter.guarding(s)) { // it only forgets when everybody has been gone for a minute: dying and coming back within that time finds it as it was
            if (about > 0) alone = 0; else if ((alone += 20) >= ALONE) { Encounter.dismiss(l, s); alone = 0; rest = 5; } return;
        }
        if (rest > 0) { rest--; return; }
        if (first != null && s.phase == SeaData.Phase.NONE && Encounter.guard(l, s, first)) alone = 0;
    }
    /** For operators: wakes the guardian for somebody in its sea, without waiting for its minute of rest. */
    public static boolean wake(ServerLevel l, SeaData s, ServerPlayer p) { if (l != world || Data.get(l.getServer()).beaten || !learn()) return false; if (shore == null) shore = shore(Isles.of(l).temple()); return about(p) && Encounter.guard(l, s, p); }
    private static double near(Entity p) { return Math.hypot(p.getX() - cx, p.getZ() - cz); }
    /** On a ship, in a boat, in the water or on the shore; those who only fly past do not wake it. Somebody in creative mode does. */
    private static boolean afloat(ServerPlayer p) { return p.getY() < SEA + 90 && !p.isFallFlying() && (!p.getAbilities().flying || Fleet.under(p) != null); }
    /** Within the sea it guards. */
    static boolean about(ServerPlayer p) { return ashore(p) < FORGET; }
    /** Blocks from the island's shore, 0 on it. */
    public static double ashore(Entity p) {
        double x = p.getX() - cx, z = p.getZ() - cz, m = Math.hypot(x, z); double[] s = shore; if (s == null) return Math.max(0, m - 95); if (m < s[Mth.floor((Math.atan2(z, x) / (Math.PI * 2) + 1) * s.length) % s.length]) return 0;
        double d = 1e9; for (int i = 0; i < s.length; i++) { double a = (i + .5) * Math.PI * 2 / s.length; d = Math.min(d, Math.hypot(x - Math.cos(a) * s[i], z - Math.sin(a) * s[i])); } return d;
    }
    /** How far the island reaches out of the sea in every direction, from its drawing whatever that looks like: its largest piece of land, without the rocks around it. */
    private static double[] shore(Isle i) {
        Baked b = i.baked(); int n = i.size() / 4, w = 2 * n + 1; int[] of = new int[w * w]; int best = 0, most = 0, id = 0; int[] q = new int[w * w];
        for (int s = 0; s < of.length; s++) { if (of[s] != 0 || !land(b, s % w - n, s / w - n)) continue; int head = 0, tail = 0; q[tail++] = s; of[s] = ++id;
            while (head < tail) { int c = q[head++], x = c % w, z = c / w; for (int k = 0; k < 4; k++) { int X = x + (k == 0 ? 1 : k == 1 ? -1 : 0), Z = z + (k == 2 ? 1 : k == 3 ? -1 : 0), e = Z * w + X; if (X < 0 || Z < 0 || X >= w || Z >= w || of[e] != 0 || !land(b, X - n, Z - n)) continue; of[e] = id; q[tail++] = e; } } if (tail > most) { most = tail; best = id; } }
        double[] r = new double[128]; if (best == 0) { Arrays.fill(r, i.radius()); return r; }
        for (int s = 0; s < of.length; s++) if (of[s] == best) { double x = (s % w - n) * 2, z = (s / w - n) * 2; int k = Mth.floor((Math.atan2(z, x) / (Math.PI * 2) + 1) * r.length) % r.length; r[k] = Math.max(r[k], Math.hypot(x, z)); } return r;
    }
    private static boolean land(Baked b, int x, int z) { int c = b.col(x * 2, z * 2); return c >= 0 && b.top(c) > b.sea; }

    /** The guardian is dead. */
    static void won(ServerLevel l) {
        Data d = Data.get(l.getServer()); if (d.beaten) return; d.beaten = true; d.setDirty(); opening = 0;
        for (ServerPlayer p : l.players()) if (about(p)) { l.playSound(null, p.blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.AMBIENT, 2, .6f); say(p, "endlessocean.temple.open", "The guardian is dead. The temple opens"); }
    }
    /** For operators and tests: opens the temple without a fight, or closes the book on it again. */
    public static void settle(ServerLevel l, boolean beaten) { Data d = Data.get(l.getServer()); d.beaten = beaten; d.open &= beaten; d.setDirty(); sealed = !beaten; opening = beaten && !d.open ? 0 : -1; }

    /** The doors crumble from the top down, three ticks a course. */
    private static void open(ServerLevel l) {
        if (!learn()) return; int up = form.height() - 1 - opening / 3; List<BlockPos> row = up < 0 ? List.of() : form.door(up); for (BlockPos p : form.door(0)) if (!l.hasChunkAt(p)) return; opening++; if (opening % 3 != 1) return; if (up < 0) { Data d = Data.get(l.getServer()); d.open = true; d.setDirty(); opening = -1; sealed = false; return; }
        pass = true; int n = 0; BlockPos at = null; try { for (BlockPos p : row) { BlockState s = l.getBlockState(p); if (s.isAir()) continue; at = p; if (n++ % 5 == 0) l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + .5, p.getY() + .5, p.getZ() + .5, 8, .4, .4, .4, .05); l.setBlock(p, Blocks.AIR.defaultBlockState(), 2); } } finally { pass = false; }
        if (at != null) l.playSound(null, at, SoundEvents.DEEPSLATE_BRICKS_BREAK, SoundSource.BLOCKS, 3, .5f);
    }

    /** For tests: every block of the door, whichever layout this is; empty until the island is built. */
    public static List<BlockPos> door() { List<BlockPos> o = new ArrayList<>(); if (learn()) for (int k = 0; k < form.height(); k++) o.addAll(form.door(k)); return o; }
    /** The pack's quest wants the advancement for finding a stronghold. This is what there is to find here. */
    private static void arrived(ServerPlayer p) {
        AdvancementHolder a = p.server.getAdvancements().get(ResourceLocation.withDefaultNamespace("story/follow_ender_eye")); if (a == null) return; var g = p.getAdvancements().getOrStartProgress(a); if (!g.isDone()) for (String c : g.getRemainingCriteria()) p.getAdvancements().award(a, c);
    }
}
