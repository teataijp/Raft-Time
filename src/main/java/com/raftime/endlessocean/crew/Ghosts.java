package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.block.SailBlockEntity;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.SeaData;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Hostile ships of the open sea: when they come, how they sail, and how they go. None of them outlives its players or the session. */
public final class Ghosts {
    private Ghosts() {}
    static final String TAG = "endlessocean_ghost";
    private static final SubLevelLoadingTicketType<Unit> TICKET = SubLevelLoadingTicketType.create(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "ghost_ship"), Unit.CODEC);
    /** Loads this class early: Sable reads saved loading tickets before any event reaches us. */
    public static void init() {}

    static final class Ghost { final UUID id; UUID prey; final int size; final long born; int crew; long beaten = -1, alone, stopped; int side; boolean leaving, held; Ghost(UUID id, UUID prey, int size, long born) { this.id = id; this.prey = prey; this.size = size; this.born = born; crew = GhostYard.CREW[size]; } }
    private static final Map<UUID, Ghost> AFLOAT = new HashMap<>(); private static final Map<UUID, Long> REST = new HashMap<>();
    /** When a ghost gunner last lit a fuse, for the tests. */
    public static long LAST_WARNING = -1;
    static Ghost of(UUID ship) { return AFLOAT.get(ship); }
    static void clear() { AFLOAT.clear(); REST.clear(); }
    private static final String[] NAMES = {"Pale Lantern", "Widow's Tide", "Hollow Bell", "Cold Harbour", "Last Watch", "Drowned Vesper", "Unlit Shore", "Ninth Hour", "Quiet Oar", "Salt Mourner"};

    static void tick(ServerLevel l, Fleet f) {
        long now = l.getGameTime();
        for (Ghost g : List.copyOf(AFLOAT.values())) {
            Vessel v = f.get(g.id); if (v == null) { if (elsewhere(l, g.id)) continue; end(l, g); continue; }
            if (!v.loaded(l)) { if (++g.alone > 600) { f.close(l, v); end(l, g); } continue; }
            if (now % 5 == 0) sail(l, f, v, g); if (now % 20 == 0) watch(l, f, v, g);
        }
        if (now % 100 != 0) return;
        // left over from a crash: nobody sails it any more
        for (Vessel v : List.copyOf(f.all())) if (v.kind == Vessel.Kind.GHOST && !v.sinking && !AFLOAT.containsKey(v.id) && EnemyYard.posts(v) == null && v.loaded(l)) scuttle(l, v);
        come(l, f);
    }
    private static boolean elsewhere(ServerLevel l, UUID id) { for (ServerLevel o : l.getServer().getAllLevels()) if (o != l && Fleet.of(o).get(id) != null) return true; return false; }

    // ---------------------------------------------------------------- coming

    private static boolean safe(ServerLevel l, Vec3 p) { Atlas a = Isles.of(l); Isle s = a == null ? null : a.start(); return s == null || Math.hypot(p.x - s.x, p.z - s.z) < CrewConfig.GHOST_FROM.get(); }
    /** Whether a ship at sea may be found by a ghost at all. */
    public static boolean hunts(ServerLevel l, Vessel v) {
        if (!CrewConfig.GHOSTS.get() || !Ocean.of(l).appliesTo(l) || l.getDifficulty() == Difficulty.PEACEFUL) return false; SeaData d = SeaData.get(l.getServer());
        return d.phase == SeaData.Phase.NONE && d.activeTicks >= CrewConfig.GHOST_GRACE.get() * 1200L && v.kind == Vessel.Kind.CREWED && !v.sinking && v.loaded(l) && Rules.attended(v) && Ships.profile(v.sub(l)).blocks >= 12 && !safe(l, v.at) && Ocean.of(l).damping(l, v.at.x, v.at.z) > 0.8;
    }
    private static void come(ServerLevel l, Fleet f) {
        long now = l.getGameTime(); if (AFLOAT.size() >= CrewConfig.GHOST_LIMIT.get() || goneAt == now) return; int odds = Math.max(1, CrewConfig.GHOST_MINUTES.get() * 12 / 2);
        for (Vessel v : f.all()) {
            if (v.crew.isEmpty() || !hunts(l, v)) continue;
            // the first half of the average time is certain peace, the rest is chance
            Long rest = REST.get(v.id); if (rest == null) { REST.put(v.id, now + CrewConfig.GHOST_MINUTES.get() * 300L); continue; } if (now < rest || l.random.nextInt(odds) != 0) continue;
            if (AFLOAT.values().stream().anyMatch(g -> v.id.equals(g.prey) || f.get(g.id) instanceof Vessel o && o.at.distanceTo(v.at) < 400)) continue;
            int n = Ships.profile(v.sub(l)).blocks, size = n < 60 ? 0 : n < 220 ? l.random.nextInt(3) == 0 ? 0 : 1 : l.random.nextInt(3) == 0 ? 1 : 2; if (spawn(l, v, size) != null) { REST.put(v.id, now + CrewConfig.GHOST_MINUTES.get() * 600L); return; }
        }
    }
    /** Sets a ghost ship on the horizon of another ship. Null when there is no open water there. */
    public static Vessel spawn(ServerLevel l, Vessel prey, int size) {
        for (int i = 0; i < 24; i++) {
            // as far out as the world is alive: creatures only move there, and a ship with people aboard waits where it ends
            // built with the bow to the south, so it starts out north of its prey and has it ahead
            double a = (l.random.nextDouble() - 0.5) * 2.4, r = 118 - i * 2.4; Vec3 at = prey.at.add(Math.sin(a) * r, 0, -Math.cos(a) * r); if (!open(l, at)) continue;
            Vessel v = GhostYard.build(l, at, size, l.random); if (v == null) continue; Ghost g = new Ghost(v.id, prey.id, size, l.getGameTime()); AFLOAT.put(v.id, g); v.name = NAMES[l.random.nextInt(NAMES.length)];
            Crews.companyOf(v.id).holdFire = l.getGameTime() + CrewConfig.GHOST_WARNING.get() * 20L;
            for (ServerPlayer p : l.players()) if (p.position().distanceTo(prey.at) < 160) { p.displayClientMessage(Component.translatable("endlessocean.ghost.sighted", v.name), true); p.playNotifySound(SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2, 0.5f); }
            return v;
        }
        return null;
    }
    private static boolean open(ServerLevel l, Vec3 at) {
        if (safe(l, at)) return false; int bx = Mth.floor(at.x), bz = Mth.floor(at.z); Ocean o = Ocean.of(l);
        for (int x = -20; x <= 20; x += 10) for (int z = -20; z <= 20; z += 10) if (!l.isPositionEntityTicking(new BlockPos(bx + x, 63, bz + z)) || o.cell(l, Math.floorDiv(bx + x, 4), Math.floorDiv(bz + z, 4)) < 0.9) return false;
        for (Vessel v : Fleet.of(l).all()) if (v.at.distanceTo(at) < 60) return false; return true;
    }

    /** One more hand on deck. Echoes where the mod is there and players may fight them, drowned sailors otherwise. */
    private static void man(ServerLevel l, Vessel v, Ghost g) {
        List<BlockPos> main = Crews.deck(l, v).main; if (main.isEmpty()) return; List<EntityType<?>> kinds = Echoes.kinds(); Mob m = null;
        // Echo Warrior shields every Echo from players on servers without PvP
        if (!kinds.isEmpty() && Rules.pvp(l)) m = kinds.get(l.random.nextInt(kinds.size())).create(l) instanceof Mob q ? q : null;
        if (m == null) {
            m = (l.random.nextInt(3) == 0 ? EntityType.STRAY : EntityType.DROWNED).create(l); if (m == null) return;
            ItemStack hat = new ItemStack(l.random.nextBoolean() ? Items.CHAINMAIL_HELMET : Items.LEATHER_HELMET); hat.set(DataComponents.UNBREAKABLE, new Unbreakable(false)); m.setItemSlot(EquipmentSlot.HEAD, hat); m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(l.random.nextBoolean() ? Items.IRON_SWORD : Items.STONE_AXE));
        }
        for (EquipmentSlot s : EquipmentSlot.values()) m.setDropChance(s, 0); m.setCustomName(Component.translatable("endlessocean.ghost.sailor")); m.getPersistentData().putBoolean(TAG, true);
        Vec3 w = Crew.world(l, main.get(l.random.nextInt(main.size()))); m.moveTo(w.x, w.y - 0.4, w.z, l.random.nextFloat() * 360, 0); Crews.enlist(m, v.id, true); if (!l.addFreshEntity(m)) { Crews.discharge(m); return; } g.crew--;
        l.sendParticles(ParticleTypes.SOUL, w.x, w.y + 0.6, w.z, 10, 0.3, 0.6, 0.3, 0.02);
    }

    /** Prints the plans, one line per block, so that the looks can be judged without a client. */
    public static void draw() { for (int s = 0; s < 3; s++) { Map<BlockPos, String> c = new HashMap<>(); StringBuilder b = new StringBuilder(); int k = s; GhostYard.plan(s, RandomSource.create(7), c).forEach((p, t) -> b.append("[PLAN] ").append(k).append(' ').append(p.getX()).append(' ').append(p.getY()).append(' ').append(p.getZ()).append(' ').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(t.getBlock()).getPath()).append('\n')); System.out.print(b); } }

    // ---------------------------------------------------------------- sailing

    private static void sail(ServerLevel l, Fleet f, Vessel v, Ghost g) {
        if (v.sinking) return; if (g.beaten >= 0) { v.rudder = 0; canvas(l, v, 0); return; } if (g.crew > 0) { man(l, v, g); return; }
        Vessel t = f.get(g.prey); if (t == null || t.sinking || !t.loaded(l) || !Rules.attended(t) && !stormed(v, t) || t.at.distanceTo(v.at) > 230 || safe(l, t.at) || Ocean.of(l).damping(l, t.at.x, t.at.z) < 0.3) g.leaving = true;
        double yaw = v.yaw, want; double far = 1e9;
        if (t == null || g.leaving) { want = t == null ? yaw : bearing(t.at, v.at); }
        else {
            // up to gun range at an angle, then along the prey's side
            far = v.at.distanceTo(t.at); double to = bearing(v.at, t.at); if (g.side == 0 || far > 60) g.side = ShipPhysics.wrap(yaw - to) >= 0 ? 1 : -1;
            double keep = 22 + 5 * g.size, in = Mth.clamp((far - keep) / 30, -0.5, 1); want = to + g.side * (Math.PI / 2) * (1 - in);
        }
        want = around(l, v, want); v.rudder = Mth.clamp(-ShipPhysics.wrap(want - yaw) * 1.4, -1, 1); canvas(l, v, far > 45 || g.leaving ? 99 : 1);
        if (g.leaving) return; Company c = Crews.companyOf(v.id);
        // larger crews come over the rail when the hulls all but touch
        if (g.size > 0 && t != null && CrewConfig.GHOST_BOARDERS.get() && l.getGameTime() > c.holdFire && Crew.gap(l, v, t) < 5 && Rules.mayHit(l, v, t)) { if (!c.boarding() || !c.boards(t.id)) { c.order(l, t.id, true); for (ServerPlayer p : t.crew) Crews.say(p, "endlessocean.ghost.boarders"); } }
        else if (c.boards(t.id) && Crew.gap(l, v, t) > 12) c.recall(l);
    }
    /** The prey's own people have come aboard this ghost ship: that is no reason to run. */
    private static boolean stormed(Vessel v, Vessel prey) { for (ServerPlayer p : v.crew) if (Diplomacy.owns(prey, p.getUUID())) return true; return false; }
    /** Whether a ghost ship has broken off, for the tests. */
    public static boolean leaving(UUID ship) { Ghost g = AFLOAT.get(ship); return g == null || g.leaving; }
    private static double bearing(Vec3 from, Vec3 to) { return Math.atan2(to.x - from.x, to.z - from.z); }
    private static void canvas(ServerLevel l, Vessel v, int most) { int n = 0; for (BlockPos p : v.sails) if (l.getBlockEntity(p) instanceof SailBlockEntity s) s.setOpen(n++ < most); }
    /** The closest course to the wanted one that keeps deep water ahead. */
    private static double around(ServerLevel l, Vessel v, double want) {
        Atlas a = Isles.of(l); if (a == null) return want;
        for (double d : new double[]{0, 0.45, -0.45, 0.9, -0.9, 1.5, -1.5, 2.3, -2.3, Math.PI}) { boolean deep = true; for (int r = 25; r <= 75 && deep; r += 25) deep = a.ground(Mth.floor(v.at.x + Math.sin(want + d) * r), Mth.floor(v.at.z + Math.cos(want + d) * r)) < 52; if (deep) return want + d; }
        return want;
    }

    // ---------------------------------------------------------------- going

    private static void watch(ServerLevel l, Fleet f, Vessel v, Ghost g) {
        ServerSubLevel s = v.sub(l); if (!g.held && s != null) { SubLevelContainer.getContainer(l).addForceLoadTicket(s, TICKET, Unit.INSTANCE); g.held = true; }
        Company c = Crews.companyOf(v.id); double near = 1e9; for (ServerPlayer p : l.players()) near = Math.min(near, p.position().distanceTo(v.at));
        if (v.sinking) { if (v.sinkTicks > 80) for (Sailor h : List.copyOf(c.hands.values())) fade(l, h); return; }
        g.alone = near > (g.leaving ? 140 : 210) ? g.alone + 20 : 0;
        // held at the end of the loaded world, where she can neither fight nor leave
        g.stopped = v.edge <= 0 && near > 70 ? g.stopped + 20 : 0; if (g.alone >= 200 || g.stopped >= (g.leaving ? 200 : 600) || near > 320) { scuttle(l, v); return; }
        if (g.crew > 0) return; boolean any = false; for (Sailor h : c.hands.values()) any |= !h.dead();
        if (!any && g.beaten < 0) { g.beaten = l.getGameTime(); for (ServerPlayer p : l.players()) if (p.position().distanceTo(v.at) < 120) p.displayClientMessage(Component.translatable("endlessocean.ghost.beaten", Fleet.title(v), CrewConfig.GHOST_SINK.get()), true); }
        if (g.beaten >= 0 && l.getGameTime() - g.beaten >= CrewConfig.GHOST_SINK.get() * 20L) Flooding.founder(l, v, s);
    }
    private static void fade(ServerLevel l, Sailor h) { if (h.here()) l.sendParticles(ParticleTypes.SOUL, h.mob.getX(), h.mob.getY() + 1, h.mob.getZ(), 20, 0.3, 0.7, 0.3, 0.04); Mob m = h.mob; Crews.discharge(m); m.discard(); }
    private static void end(ServerLevel l, Ghost g) { AFLOAT.remove(g.id); Company c = Crews.company(g.id); if (c != null) for (Sailor h : List.copyOf(c.hands.values())) fade(l, h); }

    /** Takes a ghost ship off the sea without a trace: no wreck, no drops, nothing for the next session. */
    static void scuttle(ServerLevel l, Vessel v) {
        ServerSubLevel s = v.sub(l); Ghost g = AFLOAT.get(v.id); if (g != null) end(l, g); if (s == null) { Fleet.of(l).close(l, v); return; }
        if (g != null && g.held) SubLevelContainer.getContainer(l).removeForceLoadTicket(s, TICKET, Unit.INSTANCE);
        var b = s.getPlot().getBoundingBox(); List<BlockPos> all = new ArrayList<>(); for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) if (!l.getBlockState(p).isAir()) all.add(p.immutable());
        Fleet.of(l).close(l, v);
        for (BlockPos p : all) { var e = l.getBlockEntity(p); if (e instanceof RandomizableContainer c) c.setLootTable(null); Clearable.tryClear(e); }
        for (BlockPos p : all) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16); Shipyard.discard(l, s); goneAt = l.getGameTime();
    }
    /** A structure given up and a new one in the same tick may share a plot whose old chunks the game still remembers. */
    private static long goneAt = -1;
    /** The session ends: ships that are still fighting go, those already going down may finish. */
    static void clearAway(ServerLevel l) {
        for (Vessel v : List.copyOf(Fleet.of(l).all())) if (v.kind == Vessel.Kind.GHOST) { ServerSubLevel s = v.sub(l); Ghost g = AFLOAT.get(v.id); if (!v.sinking) scuttle(l, v); else if (s != null && g != null) { if (g.held) SubLevelContainer.getContainer(l).removeForceLoadTicket(s, TICKET, Unit.INSTANCE); end(l, g); } }
        // Sable takes emptied structures out at its next tick, which will not come any more, and fails to save them until then
        var c = SubLevelContainer.getContainer(l); if (c != null) for (var s : List.copyOf(c.getAllSubLevels())) if (s.isRemoved() && s instanceof ServerSubLevel x) Shipyard.discard(l, x);
    }
}
