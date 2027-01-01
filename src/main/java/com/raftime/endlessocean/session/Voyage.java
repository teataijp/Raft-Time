package com.raftime.endlessocean.session;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.boss.Encounter;
import com.raftime.endlessocean.entity.HookEntity;
import com.raftime.endlessocean.isles.Isles;
import com.raftime.endlessocean.item.TidalHeartItem;
import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/** The running game around the ships: opening and closing worlds, the tick, coming back aboard, and rescue. */
public final class Voyage {
    private Voyage() {}
    private record Return(ServerLevel level, UUID ship, int age) {}
    private static final Map<UUID, Return> BOARDING = new HashMap<>();
    private static final Map<UUID, Integer> STRANDED = new HashMap<>(); private static final Map<UUID, UUID> LAST = new HashMap<>(); private static final Set<UUID> OFFERED = new HashSet<>();

    // ---------------------------------------------------------------- lifecycle

    @SubscribeEvent
    public static void started(ServerStartedEvent e) { com.raftime.endlessocean.hook.Hooks.report();
        reset(); Port.started(e.getServer()); ServerLevel l = e.getServer().overworld();
        if (Isles.of(l) == null) return;
        Ocean o = Ocean.of(l); o.active = true; SeaData d = SeaData.get(e.getServer());
        o.state.storm = Weather.target(d); if (d.stormStart >= 0 || d.bossStorm) o.state.waveHeight = (d.bossStorm ? EOConfig.BOSS_SEA.get() : d.stormHeight) * Weather.target(d);
    }
    private static void reset() { Ocean.clearServer(); Ships.clear(false); Fleet.clear(); ShipControl.clear(); HookEntity.clear(); Encounter.clear(); Battles.clear(); StormDanger.clear(); BOARDING.clear(); STRANDED.clear(); LAST.clear(); OFFERED.clear(); Home.clear(); Graves.clear(); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent e) { Graves.finish(); for (ServerLevel l : e.getServer().getAllLevels()) Fleet.of(l).letGo(l); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { reset(); Port.clear(); }

    // ---------------------------------------------------------------- tick

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer(); if (server.tickRateManager().isFrozen()) return;
        ShipControl.check(server); Fleet.tally(); if (server.getTickCount() % 2 == 0) Battles.tick(server);
        for (ServerLevel l : server.getAllLevels()) {
            Fleet f = Fleet.of(l); f.tick(l); Net.syncShips(l, f);
            if (l.players().isEmpty() || f.all().isEmpty()) continue;
            standing(l, f); if (l.getGameTime() % 20 == 0) remember(l, f);
        }
        Port.tick(server); board(server); Home.tick(server); Graves.tick(server);
        ServerLevel sea = server.overworld(); if (!Ocean.of(sea).active || sea.players().isEmpty()) return;
        SeaData d = SeaData.get(server); d.activeTicks++; d.setDirty();
        Weather.tick(sea, d); Salvage.tick(sea); Encounter.tick(sea, d); rescue(sea); Net.syncSea(sea);
    }

    private static void remember(ServerLevel l, Fleet f) {
        for (Vessel v : f.all()) { v.lastLocal.keySet().removeIf(id -> l.getServer().getPlayerList().getPlayer(id) != null && !BOARDING.containsKey(id) && !Home.waiting(id)); SubLevel s = v.sub(l); if (s != null) for (ServerPlayer p : v.crew) { v.lastLocal.put(p.getUUID(), Ships.toLocal(s.logicalPose(), p.position())); LAST.put(p.getUUID(), v.id); Home.stoodOn(p, v); } }
    }

    /** The server cannot always see a moving deck under someone's feet, and would throw them out for flying. */
    private static void standing(ServerLevel l, Fleet f) {
        for (ServerPlayer p : l.players()) {
            if (p.connection == null) continue; if (BOARDING.containsKey(p.getUUID()) || Home.waiting(p.getUUID())) { p.connection.clientIsFloating = false; continue; }
            if (p.connection.clientIsFloating && !l.getEntitiesOfClass(com.raftime.endlessocean.entity.FloatingEntity.class, p.getBoundingBox().inflate(0.5, 1, 0.5)).isEmpty()) { p.connection.clientIsFloating = false; continue; } // on a crate in the swell
            for (SubLevel s : dev.ryanhcode.sable.Sable.HELPER.getAllIntersecting(l, new dev.ryanhcode.sable.companion.math.BoundingBox3d(p.getX() - 3, p.getY() - 3, p.getZ() - 3, p.getX() + 3, p.getY() + 3, p.getZ() + 3))) if (f.get(s.getUniqueId()) != null) { p.connection.clientIsFloating = false; break; }
        }
    }

    // ---------------------------------------------------------------- coming back aboard

    /** Whoever logged out on a ship that has sailed on meanwhile is put back on it, once it is there. */
    private static void board(MinecraftServer server) {
        for (UUID id : List.copyOf(BOARDING.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id); Return r = BOARDING.get(id); Vessel v = Fleet.of(r.level).get(r.ship);
            if (p == null || v == null || v.sinking || p.level() != r.level || r.age > 1200) { BOARDING.remove(id); continue; }
            BOARDING.put(id, new Return(r.level, r.ship, r.age + 1));
            if (r.age < 2 || !p.isAlive()) continue;
            if (v.sub(r.level) == null) { if (r.age == 40) p.teleportTo(r.level, v.at.x, v.at.y + 4, v.at.z, p.getYRot(), p.getXRot()); p.setDeltaMovement(Vec3.ZERO); p.fallDistance = 0; continue; }
            BOARDING.remove(id); if (Ships.under(p) != v.sub(r.level) || !ShipSpots.standable(r.level, BlockPos.containing(Ships.toLocal(v.sub(r.level).logicalPose(), p.position()).add(0, 0.2, 0)))) { ShipSpots.toShip(p, r.level, v, true); ShipSpots.holdClient(p, v.sub(r.level)); }
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Net.syncAll(p); TidalHeartItem.refresh(p, false); ServerLevel l = p.serverLevel();
        for (Vessel v : Fleet.of(l).all()) if (v.lastLocal.containsKey(p.getUUID()) && !v.sinking) { BOARDING.put(p.getUUID(), new Return(l, v.id, 0)); return; }
        Port.welcome(p);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Vessel v = Fleet.under(p); SubLevel s = v == null ? null : v.sub(p.serverLevel());
        if (s != null && p.isAlive() && !BOARDING.containsKey(p.getUUID())) { v.lastLocal.put(p.getUUID(), Ships.toLocal(s.logicalPose(), p.position())); Fleet.of(p.serverLevel()).setDirty(); }
        ShipControl.leave(p); STRANDED.remove(p.getUUID()); OFFERED.remove(p.getUUID()); BOARDING.remove(p.getUUID()); LAST.remove(p.getUUID());
        HookEntity h = HookEntity.of(p); if (h != null) h.discard();
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        TidalHeartItem.refresh(p, !e.isEndConquered()); Encounter.freshRespawn(p); LAST.remove(p.getUUID()); Net.syncAll(p); Home.arrived(p);
    }
    @SubscribeEvent public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) { LAST.remove(p.getUUID()); Net.syncAll(p); Home.arrived(p); } }

    // ---------------------------------------------------------------- rescue

    /** Someone who went overboard in the open sea and lost their ship is offered a way back to it after a while. */
    private static void rescue(ServerLevel l) {
        Ocean o = Ocean.of(l);
        for (ServerPlayer p : l.players()) {
            UUID id = p.getUUID(); Vessel v = Fleet.of(l).get(LAST.get(id));
            boolean adrift = v != null && !v.sinking && v.loaded(l) && p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.onGround() && !v.crew.contains(p) && p.position().distanceTo(v.at) > EOConfig.RESCUE_DISTANCE.get() && o.damping(l, p.getX(), p.getZ()) > 0.4;
            if (!adrift) { STRANDED.remove(id); OFFERED.remove(id); continue; }
            // a crest can lift a swimmer clear of the water for a moment; that pauses the count without losing it
            if (!p.isInWater() && p.getY() > o.surface(l, p.getX(), p.getZ(), 0) + 4) { STRANDED.remove(id); continue; }
            int t = STRANDED.merge(id, 1, Integer::sum);
            if (t >= EOConfig.RESCUE_SECONDS.get() * 20) { OFFERED.add(id); if (t % 40 == 0) p.displayClientMessage(Component.translatable("endlessocean.rescue.offer", Component.keybind("key.endlessocean.return")), true); }
        }
    }
    public static boolean acceptRescue(ServerPlayer p) {
        if (!OFFERED.remove(p.getUUID())) return false;
        STRANDED.remove(p.getUUID()); return ShipSpots.toShip(p, p.serverLevel(), Fleet.of(p.serverLevel()).get(LAST.get(p.getUUID())), false);
    }

    // ---------------------------------------------------------------- creatures and blasts

    /** Nothing hostile appears out of nowhere on a deck. */
    @SubscribeEvent
    public static void spawnCheck(FinalizeSpawnEvent e) {
        if (!(e.getLevel().getLevel() instanceof ServerLevel l) || e.getSpawnType() != MobSpawnType.NATURAL || !(e.getEntity() instanceof Enemy) || Fleet.of(l).all().isEmpty()) return;
        SubLevel s = Ships.containing(l, BlockPos.containing(e.getX(), e.getY(), e.getZ())); if (Fleet.of(s) != null || Fleet.of(Ships.over(l, new Vec3(e.getX(), e.getY(), e.getZ()))) != null) { e.setSpawnCancelled(true); e.setCanceled(true); }
    }

    @SubscribeEvent
    public static void joinLevel(EntityJoinLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !Ocean.of(l).appliesTo(l)) return;
        if (EntityType.getKey(e.getEntity().getType()).toString().equals("benssharks:blue_shark") && e.getEntity() instanceof PathfinderMob m) { var size = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE); if (size != null) size.setBaseValue(SharkHabits.SIZE); SharkHabits.apply(m); }
        Encounter.onJoin(e, l);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void died(LivingDeathEvent e) { if (e.getEntity().level() instanceof ServerLevel l) Encounter.onDeath(l, e.getEntity()); }
    /** The guardian of the temple leaves nothing behind. */
    @SubscribeEvent public static void drops(LivingDropsEvent e) { if (Encounter.isBoss(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void hurt(LivingDamageEvent.Post e) { if (Encounter.isBoss(e.getEntity()) && e.getSource().getEntity() instanceof ServerPlayer p) Encounter.noteDamage(p, e.getNewDamage()); }
    /** Nothing mends the Leviathan during the fight. */
    @SubscribeEvent public static void heal(LivingHealEvent e) { if (Encounter.isBoss(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void hurtIn(LivingIncomingDamageEvent e) { Encounter.filterStacked(e); }

    /** No explosion ever removes the core, and creepers and the like leave ships alone whose people are away. */
    @SubscribeEvent
    public static void exploded(ExplosionEvent.Detonate e) {
        if (!(e.getLevel() instanceof ServerLevel l) || Fleet.of(l).all().isEmpty()) return;
        LivingEntity by = e.getExplosion().getIndirectSourceEntity(); boolean player = by instanceof net.minecraft.world.entity.player.Player;
        e.getAffectedBlocks().removeIf(p -> { if (l.getBlockState(p).is(Reg.RAFT_CORE.get())) return true; Vessel v = Fleet.at(l, p); return v != null && (Graves.is(v, p) || !ShipDurability.mayHarm(v, player ? ShipDurability.Cause.PLAYER : ShipDurability.Cause.CREATURE)); });
    }
}
