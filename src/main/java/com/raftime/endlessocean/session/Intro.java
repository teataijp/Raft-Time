package com.raftime.endlessocean.session;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.net.IntroNet;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.file.Files;
import java.util.*;

/**
 * The opening film, seen from the server: who gets it, and who is watching it now. It is shown once to each player who comes into a world for the very first
 * time. Whoever watches stands still, cannot be hurt and cannot do anything either; that ends with the film, or when the time for it is up, whatever the player's game says.
 */
public final class Intro {
    private Intro() {}
    /** Seconds: for the player's game to get ready, for the film with some room, and for the picture to come back after it. */
    public static double READY = 150, FILM = 91.7 + 20, RETURN = 15;
    /** So often somebody may drop out of it before it is given up. */
    private static final int TRIES = 6;

    /** Who came for the first time but has not seen it to the end or skipped it, and how often it was tried. Kept with the world. */
    public static final class Owed extends SavedData {
        public final Map<UUID, Integer> who = new HashMap<>();
        public static Owed of(MinecraftServer s) { return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(Owed::new, Owed::load, null), "endlessocean_intro"); }
        private static Owed load(CompoundTag t, HolderLookup.Provider p) { Owed o = new Owed(); for (Tag q : t.getList("owed", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) q; o.who.put(c.getUUID("id"), c.getInt("tries")); } return o; }
        @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider p) { ListTag l = new ListTag(); who.forEach((id, n) -> { CompoundTag c = new CompoundTag(); c.putUUID("id", id); c.putInt("tries", n); l.add(c); }); t.put("owed", l); return t; }
    }

    private static final class Guest { long until; boolean runs, ended; Vec3 at; int food; Guest(ServerPlayer p) { at = p.position(); food = p.getFoodData().getFoodLevel(); until = in(READY); } }
    private static final Map<UUID, Guest> GUESTS = new HashMap<>();
    private static long in(double seconds) { return System.nanoTime() + (long) (seconds * 1e9); }
    /** For tests, whose players have no real connection. */
    public static boolean anybody;

    /** Off for a whole run with -Dendlessocean.intro=false, on either side. */
    public static boolean allowed() { return !"false".equals(System.getProperty("endlessocean.intro")); }
    public static boolean watching(Entity e) { return e instanceof ServerPlayer && GUESTS.containsKey(e.getUUID()); }
    /** Nothing in this world remembers the player: no minute played, no leaving, no file. */
    public static boolean fresh(ServerPlayer p) { return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) == 0 && p.getStats().getValue(Stats.CUSTOM.get(Stats.LEAVE_GAME)) == 0 && !Files.exists(p.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(p.getStringUUID() + ".dat")); }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !allowed() || !EOConfig.INTRO_FILM.get()) return; Owed o = Owed.of(p.server); UUID id = p.getUUID(); if (!anybody && !p.connection.hasChannel(IntroNet.Show.TYPE)) return;
        if (fresh(p)) o.who.putIfAbsent(id, 0); if (!o.who.containsKey(id)) return; int n = o.who.merge(id, 1, Integer::sum); if (n > TRIES) o.who.remove(id); o.setDirty(); if (n <= TRIES) show(p);
    }
    /** Shows it, first time or not. */
    public static void show(ServerPlayer p) {
        GUESTS.put(p.getUUID(), new Guest(p)); PacketDistributor.sendToPlayer(p, new IntroNet.Show(true));
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(64), m -> m.getTarget() == p)) m.setTarget(null);
    }
    public static void said(ServerPlayer p, int what) {
        Guest g = GUESTS.get(p.getUUID()); if (g == null) return;
        if (what == IntroNet.Said.RUNS && !g.runs && !g.ended) { g.runs = true; g.until = in(FILM); }
        if ((what == IntroNet.Said.ENDED || what == IntroNet.Said.DONE) && !g.ended) { g.ended = true; g.until = Math.min(g.until, in(RETURN)); Owed o = Owed.of(p.server); if (o.who.remove(p.getUUID()) != null) o.setDirty(); }
        if (what == IntroNet.Said.DONE) GUESTS.remove(p.getUUID());
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { GUESTS.remove(e.getEntity().getUUID()); }
    @SubscribeEvent public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e) { GUESTS.clear(); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (GUESTS.isEmpty()) return; for (var i = GUESTS.entrySet().iterator(); i.hasNext(); ) {
            var q = i.next(); Guest g = q.getValue(); ServerPlayer p = e.getServer().getPlayerList().getPlayer(q.getKey()); if (p == null) { i.remove(); continue; }
            if (System.nanoTime() - g.until > 0) { i.remove(); PacketDistributor.sendToPlayer(p, new IntroNet.Show(false)); continue; } hold(p, g);
        }
    }
    private static void hold(ServerPlayer p, Guest g) {
        p.setAirSupply(p.getMaxAirSupply()); p.clearFire(); p.setTicksFrozen(0); p.fallDistance = 0; if (p.getFoodData().getFoodLevel() < g.food) p.getFoodData().setFoodLevel(g.food);
        // whoever is carried by a ship or an animal stays with it; a long way off means that somebody has moved them on purpose. Only sideways: hanging in the air would count as flying
        double x = p.getX() - g.at.x, z = p.getZ() - g.at.z, d = x * x + z * z; if (p.isPassenger() || Ships.under(p) != null || d > 64) { g.at = p.position(); return; } if (d > .04) p.connection.teleport(g.at.x, p.getY(), g.at.z, p.getYRot(), p.getXRot());
    }

    // ---- while it runs, nothing happens to them and nothing through them
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void hurt(LivingIncomingDamageEvent e) { if (watching(e.getEntity()) && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || watching(e.getSource().getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void pushed(LivingKnockBackEvent e) { if (watching(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void aimed(LivingChangeTargetEvent e) { if (e.getNewAboutToBeSetTarget() != null && watching(e.getNewAboutToBeSetTarget())) e.setCanceled(true); }
    @SubscribeEvent public static void effect(MobEffectEvent.Applicable e) { if (watching(e.getEntity()) && e.getEffectInstance() != null && !e.getEffectInstance().getEffect().value().isBeneficial()) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY); }
    @SubscribeEvent public static void strikes(AttackEntityEvent e) { if (watching(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void breaks(BlockEvent.BreakEvent e) { if (watching(e.getPlayer())) e.setCanceled(true); }
    @SubscribeEvent public static void block(PlayerInteractEvent.RightClickBlock e) { if (watching(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void item(PlayerInteractEvent.RightClickItem e) { if (watching(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void digs(PlayerInteractEvent.LeftClickBlock e) { if (watching(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void touches(PlayerInteractEvent.EntityInteract e) { if (watching(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void touchesAt(PlayerInteractEvent.EntityInteractSpecific e) { if (watching(e.getEntity())) e.setCanceled(true); }
}
