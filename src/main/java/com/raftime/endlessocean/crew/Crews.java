package com.raftime.endlessocean.crew;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.raftime.endlessocean.entity.ShipProjectile;
import com.raftime.endlessocean.ship.*;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/** Signing on, orders, and the tick of every crew. */
public final class Crews {
    private Crews() {}
    private static final Map<UUID, Company> COMPANIES = new HashMap<>(); private static final Map<UUID, Sailor> HANDS = new HashMap<>(); private static final Map<UUID, Deck> DECKS = new HashMap<>();
    private static final Map<UUID, long[]> HINTS = new HashMap<>();

    /** The ship this ship's crew has been pointed at, or null. */
    public static UUID marked(UUID ship) { Company c = COMPANIES.get(ship); return c == null ? null : c.mark; }
    static Company company(UUID ship) { return COMPANIES.get(ship); }
    static Company companyOf(UUID ship) { return COMPANIES.computeIfAbsent(ship, Company::new); }
    /** Whether somebody is a hand of a ship and has work there. */
    public static boolean onDuty(Entity e) { Sailor s = HANDS.get(e.getUUID()); return s != null && s.onDuty(); }
    /** Switched off only by the test that shows what happens without it. */
    public static boolean giveWay = true;
    /** Whether an Echo that walks about on a deck would push somebody else on it out of their place. Asked on both sides: a player is moved by their own game. */
    public static boolean shoves(Entity walker, Entity other) { if (!giveWay || !Echoes.is(walker) || Echoes.is(other)) return false; var s = Ships.under(walker); return s != null && s == Ships.under(other); }
    static Sailor sailor(Entity e) { return HANDS.get(e.getUUID()); }
    public static boolean ghostly(Entity e) { Sailor s = HANDS.get(e.getUUID()); return s != null && s.ghost; }
    static Collection<Company> companies() { return COMPANIES.values(); }
    static Deck deck(ServerLevel l, Vessel v) { Deck d = DECKS.get(v.id); if (d == null || l.getGameTime() - d.made > 100 || l.getGameTime() < d.made) DECKS.put(v.id, d = new Deck(l, v)); return d; }

    /** Places aboard: two on a bare raft, about four at 50 blocks, seven at 180 and twelve at 700. */
    public static int berths(ServerLevel l, Vessel v) { var s = v.sub(l); int min = CrewConfig.BERTHS_MIN.get(), max = Math.max(min, CrewConfig.BERTHS_MAX.get()); return s == null ? min : (int) Math.min(max, min + (max - min) * 0.0382 * Math.sqrt(Math.max(0, Ships.profile(s).blocks - 9))); }
    /** The creatures signed on a ship that are around. */
    public static List<Mob> hands(UUID ship) { Company c = COMPANIES.get(ship); return c == null ? List.of() : c.hands.values().stream().filter(Sailor::here).map(s -> s.mob).toList(); }
    public static String duty(Mob m) { Sailor s = sailor(m); return s == null ? "none" : s.leaping() ? "LEAP" : s.job.name(); }
    /** The ship a hand should be standing on right now. */
    public static UUID place(Mob m) { Sailor s = sailor(m); return s == null ? null : s.on; }

    // ---------------------------------------------------------------- signing on

    static Sailor enlist(Mob m, UUID ship, boolean ghost) { discharge(m); Sailor s = new Sailor(m, ship, ghost); HANDS.put(s.id, s); companyOf(ship).hands.put(s.id, s); return s; }
    static void discharge(Mob m) { Sailor s = HANDS.remove(m.getUUID()); if (s == null) return; s.release(); Company c = COMPANIES.get(s.home); if (c != null) c.hands.remove(s.id); }

    /** A player asks an Echo aboard to join or leave the crew. True when the click was about that. */
    public static boolean sign(ServerPlayer p, Mob m) {
        ServerLevel l = p.serverLevel(); if (!Echoes.is(m) || ghostly(m)) return false; Vessel v = Fleet.under(m); UUID o = Echoes.owner(m);
        if (v == null || v.sinking || !Diplomacy.owns(v, p.getUUID()) || o == null || !Teams.allied(v.owner, o)) return false;
        Muster u = Muster.of(l); Sailor s = sailor(m); Company c = companyOf(v.id);
        if (s != null && s.home.equals(v.id) && Berths.keys(Berths.of(l.getServer()).look(v.id)).contains(s.key)) { say(p, "endlessocean.crew.berthed", m.getDisplayName()); return true; }
        if (s != null && s.home.equals(v.id)) { u.remove(v.id, s.key); discharge(m); say(p, "endlessocean.crew.off", m.getDisplayName(), c.hands.size(), berths(l, v)); return true; }
        int most = berths(l, v); if (Berths.taken(l, v.id) >= most) { say(p, "endlessocean.crew.full", most); return true; }
        if (s != null) u.remove(s.home, s.key); s = enlist(m, v.id, false); u.add(v.id, s.key); Set<String> here = Berths.keys(Berths.of(l.getServer()).look(v.id)); c.hands.values().forEach(h -> here.add(h.key)); u.trim(v.id, here, most);
        say(p, "endlessocean.crew.on", m.getDisplayName(), c.hands.size(), most); l.playSound(null, m.blockPosition(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), net.minecraft.sounds.SoundSource.NEUTRAL, 0.7f, 1.2f); return true;
    }
    static void say(ServerPlayer p, String key, Object... a) { p.displayClientMessage(Component.translatable(key, a), true); }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !e.getItemStack().isEmpty() || !(e.getTarget() instanceof Mob m) || !Echoes.is(m)) return;
        if (e.getEntity() instanceof ServerPlayer p && sign(p, m)) { e.setCanceled(true); e.setCancellationResult(InteractionResult.SUCCESS); }
    }

    /** Echoes that belong to the ship but are not at work yet: those on the roll take their place, the others are pointed out to their owner. */
    private static void muster(ServerLevel l, Vessel v) {
        List<LivingEntity> idle = Crew.aboard(l, v, e -> e instanceof Mob && Echoes.is(e) && sailor(e) == null && Teams.allied(v.owner, Echoes.owner(e))); if (idle.isEmpty()) return;
        Muster u = Muster.of(l); int most = berths(l, v); Company c = companyOf(v.id); LivingEntity open = null;
        for (LivingEntity e : idle) if (u.has(v.id, Echoes.key((Mob) e)) && c.hands.size() < most) enlist((Mob) e, v.id, false); else open = e;
        if (open != null && Berths.taken(l, v.id) < most) for (ServerPlayer p : v.crew) if (p.distanceTo(open) < 7 && Diplomacy.owns(v, p.getUUID())) {
            long[] h = HINTS.computeIfAbsent(p.getUUID(), k -> new long[]{0, -100000}); if (h[0] >= 4 || l.getGameTime() - h[1] < 1200) continue;
            h[0]++; h[1] = l.getGameTime(); say(p, "endlessocean.crew.hint", open.getDisplayName(), c.hands.size(), most);
        }
    }

    // ---------------------------------------------------------------- orders

    /** A player points at a ship. Pointing at the marked one again, or at their own, calls the crew back. */
    public static void point(ServerPlayer p, UUID target) {
        ServerLevel l = p.serverLevel(); if (!p.isAlive() || p.isSpectator()) return; Fleet f = Fleet.of(l); Vessel t = f.get(target), v = command(l, p);
        if (t == null || !t.loaded(l) || t.at.distanceTo(p.position()) > 180) return;
        if (v == null) { if (!Diplomacy.owns(t, p.getUUID())) say(p, "endlessocean.crew.no_ship"); return; }
        Company c = companyOf(v.id);
        if (Diplomacy.owns(t, p.getUUID()) || target.equals(c.mark)) { if (c.mark != null) { c.recall(l); say(p, "endlessocean.crew.recalled"); } return; }
        if (!Rules.target(l, p.getUUID(), t)) { say(p, t.kind == Vessel.Kind.CREWED && !Rules.pvp(l) ? "endlessocean.crew.no_pvp" : "endlessocean.crew.not_that"); return; }
        c.recall(l); String no = Rules.refusal(l, v, t); boolean any = c.hands.values().stream().anyMatch(Sailor::here); boolean busy = Berths.repairs(l, v.id); c.order(l, t.id, no == null && any && !busy); if (no == null && any && busy) no = "endlessocean.crew.busy";
        for (ServerPlayer q : l.players()) if (Diplomacy.owns(v, q.getUUID()) && q.position().distanceTo(t.at) < 220) { say(q, no != null && any ? no : any ? "endlessocean.crew.marked" : "endlessocean.crew.marked_only", Fleet.title(t)); q.playNotifySound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), net.minecraft.sounds.SoundSource.PLAYERS, 1, 0.8f); }
    }
    /** The ship whose crew a player speaks to: the one under their feet, or the nearest of theirs. */
    private static Vessel command(ServerLevel l, ServerPlayer p) {
        Vessel v = Fleet.under(p); if (v != null && Diplomacy.owns(v, p.getUUID()) && !v.sinking) return v;
        for (Vessel o : Fleet.of(l).near(l, p.position(), 160)) if (Diplomacy.owns(o, p.getUUID()) && !o.sinking) return o; return null;
    }

    // ---------------------------------------------------------------- ticking

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void tick(ServerTickEvent.Post e) {
        if (e.getServer().tickRateManager().isFrozen()) return; long t = System.nanoTime();
        for (ServerLevel l : e.getServer().getAllLevels()) { if (l.players().isEmpty()) continue; Fleet f = Fleet.of(l); if (!f.all().isEmpty()) tick(l, f); Raiders.tick(l, f); }
        cost += System.nanoTime() - t;
    }
    /** Time spent in here since somebody last set it to 0, in nanoseconds. */
    public static long cost;
    private static void tick(ServerLevel l, Fleet f) {
        long now = l.getGameTime();
        for (Vessel v : List.copyOf(f.all())) {
            Company c = COMPANIES.get(v.id); int at = (int) Math.floorMod(now + v.id.hashCode(), 20L); if (c == null && (at != 0 || v.crew.isEmpty())) continue;
            if (!v.loaded(l)) continue;
            if (c != null) {
                for (Sailor s : c.hands.values()) if (s.leaping() && s.here()) s.fly(l);
                if (at % 10 == 5) Drill.tick(c, v); if (at % 10 == 5) for (Sailor s : c.hands.values()) s.footing(l);
                if (at == 10) for (Sailor s : List.copyOf(c.hands.values())) if (s.dead()) { c.hands.remove(s.id); HANDS.remove(s.id); }
            }
            if (at != 0) continue;
            if (v.kind == Vessel.Kind.CREWED && !v.crew.isEmpty() && !v.sinking && Echoes.possible()) muster(l, v);
            if (c != null) c.plan(l, v);
        }
        if (now % 20 == 0) CrewNet.sync(l, f); if (now % 10 == 0) CrewNet.enemies(l, f);
        if (now % 1200 == 0) {
            Muster.of(l).keep(id -> Port.known(l.getServer(), id)); DECKS.values().removeIf(d -> now - d.made > 2400);
            // crews of ships that are gone go back to being nobody's hands; other dimensions look after their own
            for (Company c : List.copyOf(COMPANIES.values())) if (gone(l, c.ship)) { for (Sailor s : List.copyOf(c.hands.values())) if (s.ghost) { HANDS.remove(s.id); s.mob.discard(); } else discharge(s.mob); COMPANIES.remove(c.ship); }
        }
    }
    private static boolean gone(ServerLevel l, UUID ship) { return !Port.known(l.getServer(), ship); }

    @SubscribeEvent(priority = EventPriority.HIGH) public static void stopping(ServerStoppingEvent e) { for (ServerLevel l : e.getServer().getAllLevels()) Raiders.clearAway(l); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { clear(); }
    @SubscribeEvent public static void starting(ServerAboutToStartEvent e) { clear(); }
    private static void clear() { COMPANIES.clear(); HANDS.clear(); DECKS.clear(); HINTS.clear(); Raiders.clear(); CrewNet.clear(); }

    // ---------------------------------------------------------------- creatures

    /** A chunk brings its creatures back as new objects: hands go back to work, and ghosts without a ship stay gone. */
    @SubscribeEvent
    public static void join(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide || !(e.getEntity() instanceof Mob m) || !m.getPersistentData().hasUUID(Sailor.TAG)) return;
        Sailor s = HANDS.get(m.getUUID()); if (s != null) { if (s.mob != m) s.bind(m); return; }
        if (m.getPersistentData().getBoolean(Raiders.TAG)) e.setCanceled(true);
    }
    @SubscribeEvent public static void drops(LivingDropsEvent e) { if (ghostly(e.getEntity())) e.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hurt(LivingIncomingDamageEvent e) {
        LivingEntity x = e.getEntity(); if (!(x.level() instanceof ServerLevel l) || HANDS.isEmpty() && !(e.getSource().getDirectEntity() instanceof ShipProjectile)) return; Sailor s = sailor(x);
        if (s != null && (e.getSource().is(DamageTypes.IN_WALL) || e.getSource().is(DamageTypes.FALL) || e.getSource().is(DamageTypes.CRAMMING))) { e.setCanceled(true); return; }
        // shots spare the people of the ship they came from, and of ships that sail with it
        if (e.getSource().getDirectEntity() instanceof ShipProjectile q && Fleet.at(l, q.from()) instanceof Vessel by) {
            UUID who = x instanceof Player ? x.getUUID() : Echoes.is(x) ? Echoes.owner(x) : null;
            if (by.kind == Vessel.Kind.GHOST ? ghostly(x) : who != null && (Diplomacy.owns(by, who) && !(x instanceof Player && e.getSource().getEntity() == x) || !Rules.pvp(l))) { e.setCanceled(true); return; }
            // guns are made to break hulls; from a ghost a direct hit wounds people badly, but does not kill a healthy one
            if (by.kind == Vessel.Kind.GHOST) e.setAmount(Math.min(e.getAmount() * Raiders.force(by), Raiders.worst(by)));
        }
        if (!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        Vessel v = s != null && !s.ghost ? Fleet.of(l).get(s.home) : x instanceof ServerPlayer ? Fleet.under(x) : null;
        if (v != null && v.kind == Vessel.Kind.CREWED && !Diplomacy.owns(v, p.getUUID()) && (s != null || Diplomacy.owns(v, x.getUUID())) && Rules.pvp(l)) companyOf(v.id).anger(p.getUUID(), l.getGameTime());
    }

    // ---------------------------------------------------------------- commands

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("ship")
            .then(Commands.literal("crew").executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException(); Vessel v = command(p.serverLevel(), p); if (v == null) { c.getSource().sendFailure(Component.translatable("endlessocean.crew.no_ship")); return 0; }
                List<Mob> h = hands(v.id); StringBuilder b = new StringBuilder(h.size() + " of " + berths(p.serverLevel(), v) + " berths taken"); for (Mob m : h) b.append("\n").append(m.getDisplayName().getString()).append(": ").append(duty(m).toLowerCase(Locale.ROOT)); c.getSource().sendSuccess(() -> Component.literal(b.toString()), false); return 1;
            }))
            .then(Commands.literal("recall").executes(c -> { ServerPlayer p = c.getSource().getPlayerOrException(); Vessel v = command(p.serverLevel(), p); if (v == null) return 0; companyOf(v.id).recall(p.serverLevel()); say(p, "endlessocean.crew.recalled"); return 1; }))
            .then(Commands.literal("pirate").requires(s -> s.hasPermission(2)).then(Commands.argument("kind", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c, b) -> { for (EnemyYard.Type t : EnemyYard.Type.values()) b.suggest(t.name().toLowerCase(Locale.ROOT)); return b.buildFuture(); }).executes(c -> enemy(c, 0)).then(Commands.argument("level", IntegerArgumentType.integer(1, Raiders.TOP)).executes(c -> enemy(c, IntegerArgumentType.getInteger(c, "level")))))));
    }
    private static int enemy(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c, int level) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException(); Vessel t = command(p.serverLevel(), p); if (t == null) { c.getSource().sendFailure(Component.translatable("endlessocean.crew.no_ship")); return 0; }
        EnemyYard.Type k; try { k = EnemyYard.Type.valueOf(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "kind").toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { c.getSource().sendFailure(Component.literal("There are carrier, warship and fighter.")); return 0; }
        var s = p.serverLevel().getSharedSpawnPos(); int at = level > 0 ? level : Raiders.level(Math.hypot(p.getX() - s.getX(), p.getZ() - s.getZ())); if (!Raiders.send(p.serverLevel(), t, k, at)) { c.getSource().sendFailure(Component.literal("No open water for a pirate ship near by, or too close to the start island.")); return 0; }
        c.getSource().sendSuccess(() -> Component.literal("A pirate " + k.name().toLowerCase(Locale.ROOT) + " of level " + at + " will come in sight in a few seconds."), false); return 1;
    }
}
