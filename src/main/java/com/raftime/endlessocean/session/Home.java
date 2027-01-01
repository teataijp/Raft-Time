package com.raftime.endlessocean.session;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * The ship a player calls home: the last one of their own or their team's they stood on. Whoever dies, or leaves the End, comes
 * back on her deck. When she is stored, sunk or gone the game's own rule applies, a bed or an anchor, and never an older ship.
 */
public final class Home extends SavedData {
    private final Map<UUID, UUID> last = new HashMap<>();
    /** On the way to a ship, for a moment when she is loaded and longer when she first has to be. */
    private record Way(ServerLevel level, UUID ship, int age) {}
    private static final Map<UUID, Way> WAITING = new HashMap<>();
    /** A place aboard handed to the game, and in which tick: it counts only once the player really gets there. */
    private record Offer(ServerLevel level, UUID ship, Vec3 at, int tick) {}
    private static final Map<UUID, Offer> OFFERED = new HashMap<>();
    private static boolean bedOnly;

    public static Home of(MinecraftServer s) { return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(Home::new, Home::load, null), "endlessocean_home"); }
    static void clear() { WAITING.clear(); OFFERED.clear(); bedOnly = false; }

    /** Somebody stands on a ship. Only their own count: boarding an enemy does not make her a home. */
    static void stoodOn(ServerPlayer p, Vessel v) { if (!Diplomacy.owns(v, p.getUUID())) return; Home h = of(p.server); if (!v.id.equals(h.last.put(p.getUUID(), v.id))) h.setDirty(); }
    /** Their ship if she is afloat in some dimension, loaded or not; otherwise null. */
    public static Vessel ship(ServerPlayer p) {
        UUID id = of(p.server).last.get(p.getUUID()); if (id == null || Port.stored(id)) return null;
        Vessel v = Fleet.find(p.server, id); return v == null || v.sinking || !Diplomacy.owns(v, p.getUUID()) ? null : v;
    }
    /** On the way aboard and not to be taken for somebody who flies. */
    static boolean waiting(UUID player) { return WAITING.containsKey(player); }

    // ---------------------------------------------------------------- where on deck

    /** Dry standing room near the core, above the water outside if there is any, so that nobody wakes in the hold. In the ship's own blocks. */
    static Vec3 spot(ServerLevel l, Vessel v) {
        var s = v.sub(l); Vec3 core = Ships.toWorld(s.logicalPose(), v.heart(s).getCenter()); double sea = Ocean.of(l).surfaceNear(l, core.x, core.y, core.z); BlockPos second = null;
        for (BlockPos p : Crew.deck(l, v, core, 400)) { if (Ships.toWorld(s.logicalPose(), p.getBottomCenter()).y > sea) return p.getBottomCenter(); if (second == null) second = p; }
        return second != null ? second.getBottomCenter() : ShipSpots.safeLocal(l, v.heart(s));
    }

    // ---------------------------------------------------------------- coming back

    /** Where the game should put a player who respawns or leaves the End, or null for its own rule. */
    public static DimensionTransition place(ServerPlayer p) {
        if (bedOnly || !EOConfig.RESPAWN_ON_SHIP.get()) return null;
        try {
            Vessel v = ship(p); if (v == null) return null; ServerLevel l = Fleet.where(p.server, v.id); Port.fetch(l, v);
            Vec3 at = v.sub(l) != null ? Ships.toWorld(v.sub(l).logicalPose(), spot(l, v)).add(0, 0.08, 0) : v.at.add(0, 8, 0);
            OFFERED.put(p.getUUID(), new Offer(l, v.id, at, p.server.getTickCount())); return new DimensionTransition(l, at, Vec3.ZERO, p.getYRot(), 0, DimensionTransition.DO_NOTHING);
        } catch (RuntimeException x) { com.raftime.endlessocean.isles.Isles.LOG.error("[Home] no place aboard for {}", p.getScoreboardName(), x); return null; }
    }

    /** The player is where the game put them. If another mod chose a different place, that place stands. */
    static void arrived(ServerPlayer p) {
        Offer o = OFFERED.remove(p.getUUID()); if (o == null || p.server.getTickCount() - o.tick > 2 || p.level() != o.level || p.position().distanceTo(o.at) > 16) return;
        WAITING.put(p.getUUID(), new Way(o.level, o.ship, 0)); Vessel v = Fleet.of(o.level).get(o.ship);
        // leaving the game now must not leave them over the open sea
        if (v != null && v.core != null) v.lastLocal.put(p.getUUID(), v.core.above().getBottomCenter());
    }

    static void tick(MinecraftServer s) {
        for (UUID id : List.copyOf(WAITING.keySet())) {
            Way w = WAITING.get(id); ServerPlayer p = s.getPlayerList().getPlayer(id); if (p == null || !p.isAlive() || p.level() != w.level) { WAITING.remove(id); continue; }
            Vessel v = Fleet.of(w.level).get(w.ship); WAITING.put(id, new Way(w.level, w.ship, w.age + 1));
            if (v != null && p.position().distanceTo(v.at) > (v.look == Look.NONE ? 64 : v.look.span()) + 48) { WAITING.remove(id); continue; } // something else has moved them on: it stands
            p.setDeltaMovement(Vec3.ZERO); p.fallDistance = 0;
            if (v == null || v.sinking || w.age > 600) { WAITING.remove(id); toBed(p); continue; }
            if (v.sub(w.level) == null) {
                // held over her until she is there
                if (w.age % 40 == 0) Port.fetch(w.level, v); if (w.age % 5 == 0) p.teleportTo(w.level, v.at.x, v.at.y + 8, v.at.z, p.getYRot(), p.getXRot()); continue;
            }
            if (w.age < 2) continue; WAITING.remove(id); ShipSpots.put(p, v.sub(w.level), spot(w.level, v)); ShipSpots.holdClient(p, v.sub(w.level));
        }
        OFFERED.values().removeIf(o -> s.getTickCount() - o.tick > 2);
    }
    /** She went down or was put away in the very moment: the game's own rule after all. */
    private static void toBed(ServerPlayer p) {
        DimensionTransition t; bedOnly = true; try { t = p.findRespawnPositionAndUseSpawnBlock(false, DimensionTransition.DO_NOTHING); } finally { bedOnly = false; }
        p.changeDimension(t); p.fallDistance = 0; p.displayClientMessage(Component.translatable("endlessocean.home.gone"), false);
    }

    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider r) { ListTag a = new ListTag(); last.forEach((p, s) -> { CompoundTag c = new CompoundTag(); c.putUUID("player", p); c.putUUID("ship", s); a.add(c); }); t.put("last", a); return t; }
    private static Home load(CompoundTag t, HolderLookup.Provider r) { Home h = new Home(); for (Tag x : t.getList("last", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) x; h.last.put(c.getUUID("player"), c.getUUID("ship")); } return h; }
}
