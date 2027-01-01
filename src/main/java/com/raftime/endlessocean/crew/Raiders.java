package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.block.SailBlockEntity;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.SeaData;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.ship.EnemyYard.Type;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * Enemy ships of the open sea: when they come, how strong they are, how they sail and fight, and how they go. EnemyYard builds them.
 * They sail their own course until a ship with people of her own aboard comes within reach. None of them outlives its players or the session.
 */
public final class Raiders {
    private Raiders() {}
    static final String TAG = "endlessocean_raider";
    private static final SubLevelLoadingTicketType<Unit> TICKET = SubLevelLoadingTicketType.create(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "enemy_ship"), Unit.CODEC);
    /** Keeps the sea around an enemy ship alive while somebody is near enough to see her. */
    private static final TicketType<ChunkPos> SEA = TicketType.create("endlessocean_enemy", Comparator.comparingLong(ChunkPos::toLong), 60);
    /** Loads this class early: Sable reads saved loading tickets before any event reaches us. */
    public static void init() {}

    // ---------------------------------------------------------------- levels

    public static final int TOP = 20;
    /** The level of ships met at this distance from the world's spawn, without the small spread they have. */
    public static int level(double distance) { return Mth.clamp(1 + (int) Math.floor(Math.max(0, distance - CrewConfig.SAFE.get()) / CrewConfig.LEVEL_EVERY.get()), 1, TOP); }
    /** Damage of a shot to a hull, as a share of what the same gun does for players. */
    static float shot(int level) { return 0.35f + 0.09f * (level - 1); }
    /** The most a direct hit from a gun takes from a person, before armour: never a healthy one's life. */
    static float wound(int level) { return 2.6f + 0.35f * level; }
    /** How much a plank of theirs bears, compared to a player's. */
    static float tough(int level) { return 0.6f + 0.05f * (level - 1); }
    static float health(int level) { return 0.5f + 0.09f * level; }
    static float blow(int level) { return 0.45f + 0.075f * level; }
    /** Ticks a gunner takes over a shot on top of the gun's own time. */
    static int slow(int level) { return Math.max(20, 130 - 6 * level); }
    static double stray(int level) { return Math.max(0.9, 1.9 - 0.05 * level); }
    static int hands(Type t, int level) { return switch (t) { case FIGHTER -> 2 + level / 5; case CARRIER -> 3 + level / 5; case WARSHIP -> 4 + level / 3; }; }
    static int range(Type t) { return switch (t) { case FIGHTER -> CrewConfig.RANGE_FIGHTER.get(); case WARSHIP -> CrewConfig.RANGE_WARSHIP.get(); case CARRIER -> CrewConfig.RANGE_CARRIER.get(); }; }

    // ---------------------------------------------------------------- those afloat

    static final class Raider {
        final UUID id; final Type type; final int level; UUID prey; double heading; int crew, side, thrown; Vec3 well; boolean hostile, leaving, held, near; long born, beaten = -1, alone, bored, calmUntil, turned;
        Raider(UUID id, Type type, int level, UUID prey, long born) { this.id = id; this.type = type; this.level = level; this.prey = prey; this.born = born; crew = hands(type, level); }
    }
    /** A ship that is still being built. */
    private static final class Coming { final ServerLevel l; final UUID prey; final Type type; final int level; final Vec3 at; final CompletableFuture<EnemyYard.Plan> plan; EnemyYard.Build build; int age; Coming(ServerLevel l, UUID prey, Type type, int level, Vec3 at, long seed) { this.l = l; this.prey = prey; this.type = type; this.level = level; this.at = at; plan = EnemyYard.draw(type, level, seed); } }
    private static final Map<UUID, Raider> AFLOAT = new LinkedHashMap<>(); private static final List<Coming> COMING = new ArrayList<>(); private static final Map<UUID, Long> REST = new HashMap<>();
    /** When an enemy gunner last lit a fuse, for the tests. */
    public static long LAST_WARNING = -1;
    static Raider of(UUID ship) { return AFLOAT.get(ship); }
    static void clear() { AFLOAT.clear(); COMING.clear(); REST.clear(); BATTLE.clear(); SONGS.clear(); SONG.clear(); }
    /** Players in a fight with pirates, and until when that lasts unless it is renewed. */
    private static final Map<UUID, Long> BATTLE = new HashMap<>();
    /** Whether a pirate ship is attacking this player or the ship they belong to. True from the horn until the last attacker has lost interest or her crew, or is going down, and five seconds more. */
    public static boolean battling(ServerPlayer p) { Long t = BATTLE.get(p.getUUID()); return t != null && t > p.level().getGameTime(); }
    /** One song for each ship attacked, and the one each player got with their battle. */
    public static final com.raftime.endlessocean.session.Songs SONGS = new com.raftime.endlessocean.session.Songs(n -> java.util.concurrent.ThreadLocalRandom.current().nextInt(n)); private static final Map<UUID, Integer> SONG = new HashMap<>();
    static int song(ServerPlayer p) { return SONG.getOrDefault(p.getUUID(), 0); }
    /** Puts a player into the battle of the ship that is attacked. */
    public static void engage(ServerPlayer p, UUID prey, long until) { SONG.put(p.getUUID(), SONGS.of(prey, p.level().getGameTime(), until)); BATTLE.put(p.getUUID(), until); }
    private static void battle(ServerLevel l, Vessel v, Raider r) {
        Vessel t = Fleet.of(l).get(r.prey); if (!r.hostile || r.beaten >= 0 || v.sinking || t == null || t.sinking) return; long until = l.getGameTime() + 100;
        for (ServerPlayer p : l.players()) if (p.isAlive() && !p.isSpectator()) { Vessel on = Fleet.under(p); if (on == t || on == v || on == null && Diplomacy.owns(t, p.getUUID()) && p.position().distanceTo(t.at) < 60) engage(p, t.id, until); }
    }
    /** Level of an enemy ship, or 0. */
    public static int levelOf(UUID ship) { Raider r = AFLOAT.get(ship); return r == null ? 0 : r.level; }
    public static boolean hostile(UUID ship) { Raider r = AFLOAT.get(ship); return r != null && r.hostile; }
    /** How hard the shots of a ship hit, compared to the same gun in a player's hands. */
    public static float force(Vessel v) { Raider r = v == null ? null : AFLOAT.get(v.id); return r == null ? 1 : shot(r.level) * CrewConfig.ENEMY_DAMAGE.get().floatValue(); }
    static float worst(Vessel v) { Raider r = AFLOAT.get(v.id); return wound(r == null ? 1 : r.level) * CrewConfig.ENEMY_DAMAGE.get().floatValue(); }
    static float blow(Sailor s) { Raider r = AFLOAT.get(s.home); return blow(r == null ? 1 : r.level) * CrewConfig.ENEMY_DAMAGE.get().floatValue(); }
    static int slow(Sailor s) { Raider r = AFLOAT.get(s.home); return slow(r == null ? 1 : r.level); }
    /** A carrier fires from far off and with few guns, so she takes more care, or none of her shots would tell. */
    static double stray(Sailor s) { Raider r = AFLOAT.get(s.home); return stray(r == null ? 1 : r.level) * (r != null && r.type == Type.CARRIER ? 0.62 : 1); }
    private static final String[] NAMES = {"Black Heron", "Salt Widow", "Red Lantern", "Iron Petrel", "Grim Tide", "Last Bargain", "Cold Harbour", "Broken Oath", "Tar Queen", "Storm Crow", "Gallows Wind", "Brine Wolf", "Copper Jack", "Lost Wager", "Night Heron", "Sharp Eel"};

    static void tick(ServerLevel l, Fleet f) {
        long now = l.getGameTime(); build(l);
        for (Raider r : List.copyOf(AFLOAT.values())) {
            Vessel v = f.get(r.id); if (v == null) { if (elsewhere(l, r.id)) continue; end(l, r); continue; }
            if (!v.loaded(l)) { if (++r.alone > 600) { f.close(l, v); end(l, r); } continue; }
            if (now % 5 == 0 && !v.sinking && flung(l, f, v, r)) continue;
            if (now % 5 == 0) sail(l, f, v, r); if (now % 20 == 0) watch(l, f, v, r);
        }
        if (now % 100 != 0) return;
        // left over from a crash: nobody sails it any more
        for (Vessel v : List.copyOf(f.all())) if (v.kind == Vessel.Kind.GHOST && !v.sinking && !AFLOAT.containsKey(v.id) && EnemyYard.posts(v) == null && v.loaded(l)) scuttle(l, v);
        come(l, f);
    }
    private static boolean elsewhere(ServerLevel l, UUID id) { for (ServerLevel o : l.getServer().getAllLevels()) if (o != l && Fleet.of(o).get(id) != null) return true; return false; }

    // ---------------------------------------------------------------- coming

    private static double fromSpawn(ServerLevel l, Vec3 p) { BlockPos s = l.getSharedSpawnPos(); return Math.hypot(p.x - s.getX(), p.z - s.getZ()); }
    /** The sea of the End temple's guardian, 340 blocks out from its shore, belongs to that fight alone: no pirate comes there or follows anybody in. */
    public static boolean guarded(ServerLevel l, double x, double z) { Atlas a = Isles.of(l); Isle t = a == null ? null : a.temple(); return t != null && Math.hypot(Math.max(0, Math.abs(x - t.x) - t.radius()), Math.max(0, Math.abs(z - t.z) - t.radius())) < 345; }
    private static boolean safe(ServerLevel l, Vec3 p) { if (guarded(l, p.x, p.z)) return true; Atlas a = Isles.of(l); Isle s = a == null ? null : a.start(); return s != null && Math.hypot(p.x - s.x, p.z - s.z) < CrewConfig.SAFE.get() || fromSpawn(l, p) < CrewConfig.SAFE.get(); }
    /** Whether a ship at sea can meet enemies at all. */
    public static boolean hunts(ServerLevel l, Vessel v) {
        if (!CrewConfig.ENEMIES.get() || !Ocean.of(l).appliesTo(l) || l.getDifficulty() == Difficulty.PEACEFUL) return false;
        return SeaData.get(l.getServer()).phase == SeaData.Phase.NONE && v.kind == Vessel.Kind.CREWED && !v.sinking && v.loaded(l) && Rules.attended(v) && !safe(l, v.at) && Ocean.of(l).damping(l, v.at.x, v.at.z) > 0.6;
    }
    /** Tests of other things sail for an hour and more; a chance meeting would spoil what they measure. Those about pirates call them themselves. */
    private static final boolean QUIET = System.getProperty("endlessocean.scenes") != null || System.getProperties().stringPropertyNames().stream().anyMatch(k -> k.startsWith("endlessocean.") && k.endsWith("test") && !k.equals("endlessocean.raidertest") && Boolean.getBoolean(k));
    private static void come(ServerLevel l, Fleet f) {
        if (QUIET) return;
        long now = l.getGameTime(); if (AFLOAT.size() + COMING.size() >= CrewConfig.ENEMY_LIMIT.get()) return; int mean = CrewConfig.ENEMY_MINUTES.get() * 1200;
        for (Vessel v : f.all()) {
            if (v.crew.isEmpty() || !hunts(l, v)) continue;
            // half of the average time is certain peace, the rest is chance
            Long rest = REST.get(v.id); if (rest == null) { REST.put(v.id, now + mean / 4); continue; } if (now < rest || l.random.nextInt(Math.max(1, mean / 200)) != 0) continue;
            int level = Mth.clamp(level(fromSpawn(l, v.at)) + l.random.nextInt(3) - 1, 1, TOP), about = 0; for (Raider r : AFLOAT.values()) if (f.get(r.id) instanceof Vessel o && o.at.distanceTo(v.at) < 350) about++; for (Coming c : COMING) if (c.l == l && c.at.distanceTo(v.at) < 350) about++;
            // two at once only where people can be expected to handle them
            if (about >= (level < 5 ? 1 : CrewConfig.ENEMY_EACH.get())) continue;
            int k = l.random.nextInt(100); Type t = k < (level < 4 ? 50 : 40) ? Type.FIGHTER : k < (level < 4 ? 88 : 68) ? Type.CARRIER : Type.WARSHIP;
            if (send(l, v, t, level)) { REST.put(v.id, now + mean / 2); return; }
        }
    }
    /** Orders a ship to appear on the horizon of another one. False when there is no open water. It takes some seconds until she is there. */
    public static boolean send(ServerLevel l, Vessel prey, Type t, int level) {
        for (int i = 0; i < 24; i++) {
            // rather ahead than astern, where people look
            double a = prey.yaw + (l.random.nextDouble() - 0.5) * (i < 12 ? 2.6 : Math.PI * 2), d = 150 - i * 1.5; Vec3 at = prey.at.add(Math.sin(a) * d, 0, Math.cos(a) * d); if (!open(l, at)) continue;
            COMING.add(new Coming(l, prey.id, t, Mth.clamp(level, 1, TOP), at, l.random.nextLong())); return true;
        }
        return false;
    }
    /** The same at once, for tests and commands. */
    public static Vessel spawn(ServerLevel l, Vessel prey, Type t, int level, Vec3 at) { Vessel v = EnemyYard.build(l, at, t, level, l.random.nextLong()); return v == null ? null : launch(l, v, t, level, prey.id); }
    /** Somewhere within sight that is alive already, for tests. */
    public static Vessel spawn(ServerLevel l, Vessel prey, Type t, int level) {
        for (int i = 0; i < 24; i++) { double a = prey.yaw + (l.random.nextDouble() - 0.5) * (i < 12 ? 2.4 : 6.2), d = 112 - i; Vec3 at = prey.at.add(Math.sin(a) * d, 0, Math.cos(a) * d); if (open(l, at) && l.isPositionEntityTicking(BlockPos.containing(at))) return spawn(l, prey, t, level, at); } return null;
    }
    private static boolean open(ServerLevel l, Vec3 at) {
        if (safe(l, at)) return false; int bx = Mth.floor(at.x), bz = Mth.floor(at.z); Ocean o = Ocean.of(l); Atlas a = Isles.of(l);
        for (int x = -32; x <= 32; x += 16) for (int z = -32; z <= 32; z += 16) if (a != null && a.ground(bx + x, bz + z) > 50 || o.damping(l, bx + x, bz + z) < 0.6) return false;
        for (Vessel v : Fleet.of(l).all()) if (v.at.distanceTo(at) < 70) return false; for (Coming c : COMING) if (c.l == l && c.at.distanceTo(at) < 90) return false; return true;
    }
    private static void build(ServerLevel l) {
        // a structure given up and a new one in the same tick may share a plot whose old chunks the game still remembers
        if (goneAt == l.getGameTime()) return;
        for (var it = COMING.iterator(); it.hasNext(); ) {
            Coming c = it.next(); if (c.l != l) continue; ChunkPos m = new ChunkPos(BlockPos.containing(c.at)); if (c.age++ % 40 == 0) l.getChunkSource().addRegionTicket(SEA, m, 5, m);
            if (c.build == null) { if (c.plan.isCompletedExceptionally() || c.age > 1200) { it.remove(); continue; } if (c.plan.isDone() && l.isPositionEntityTicking(BlockPos.containing(c.at))) c.build = EnemyYard.lay(l, c.at, c.plan.join()); continue; }
            if (!c.build.step(1_500_000)) { if (c.age > 3600) { c.build.cancel(); it.remove(); } continue; }
            it.remove(); Vessel v = c.build.ship(); if (v != null) launch(l, v, c.type, c.level, c.prey); return;
        }
    }
    private static Vessel launch(ServerLevel l, Vessel v, Type t, int level, UUID prey) {
        Raider r = new Raider(v.id, t, level, prey, l.getGameTime()); AFLOAT.put(v.id, r); v.name = NAMES[l.random.nextInt(NAMES.length)]; Vessel p = Fleet.of(l).get(prey);
        // she has somewhere to go, and it leads past the other ship within sight of her guns, not at her
        double to = p == null ? l.random.nextDouble() * 6 : bearing(v.at, p.at); r.heading = to + (l.random.nextBoolean() ? 1 : -1) * Math.asin(Mth.clamp(range(t) * (0.35 + l.random.nextDouble() * 0.5) / Math.max(60, p == null ? 150 : v.at.distanceTo(p.at)), 0, 0.9)); turn(l, v, r.heading); stock(l, v, level); Crews.companyOf(v.id).holdFire = Long.MAX_VALUE; v.toughness = tough(level);
        com.raftime.endlessocean.isles.Isles.LOG.info("[Pirates] {} of level {} at {} {}, {} blocks from {}", t, level, (int) v.at.x, (int) v.at.z, p == null ? 0 : (int) v.at.distanceTo(p.at), p == null ? "nobody" : Fleet.title(p).getString());
        return v;
    }
    /** How often a pirate had to be put back on the water, for the tests. */
    public static int FLUNG;
    /** Two hulls pushed into each other can throw one of them out of the sea. She is set down again where she last lay well; one that will not stay goes. */
    private static boolean flung(ServerLevel l, Fleet f, Vessel v, Raider r) {
        ServerSubLevel s = v.sub(l); if (s == null) return false; var h = SubLevelContainer.getContainer(l).physicsSystem().getPhysicsHandle(s); var u = h.getLinearVelocity(new org.joml.Vector3d()); var w = h.getAngularVelocity(new org.joml.Vector3d()); var pos = s.logicalPose().position(); double sea = Ocean.of(l).surfaceNear(l, pos.x, pos.y, pos.z); if (sea < -1e6) sea = Ocean.seaLevel(l);
        if (u.length() < 26 && pos.y < sea + 14) { if (u.length() < 12) r.well = new Vec3(pos.x, sea, pos.z); return false; }
        FLUNG++; StringBuilder d = new StringBuilder(); for (Vessel o : f.all()) if (o != v && o.at.distanceTo(v.at) < 90) d.append(' ').append(o.kind).append(o.building ? " (building)" : "").append(" at ").append(o.at); com.raftime.endlessocean.isles.Isles.LOG.warn("[Pirates] {} {} thrown up at {} {} {}, velocity {}, turning {}, {} ticks old, last well at {}, near her:{}", r.type, r.level, pos.x, pos.y, pos.z, u, w, l.getGameTime() - r.born, r.well, d);
        if (++r.thrown > 3) { scuttle(l, v); return true; } Vec3 to = r.well != null && r.well.distanceTo(new Vec3(pos.x, sea, pos.z)) > 40 ? r.well : new Vec3(pos.x, sea, pos.z);
        var q = new org.joml.Quaterniond().rotationY(v.yaw - Math.atan2(v.facing.getStepX(), v.facing.getStepZ())); SubLevelContainer.getContainer(l).physicsSystem().getPipeline().teleport(s, new org.joml.Vector3d(pos), q); s.logicalPose().orientation().set(q); h.addLinearAndAngularVelocity(u.negate(), w.negate()); Shipyard.afloat(l, v, to); return true;
    }
    /** Points a new ship along her course. */
    private static void turn(ServerLevel l, Vessel v, double yaw) {
        ServerSubLevel s = v.sub(l); if (s == null) return; double by = ShipPhysics.wrap(yaw - v.heading(s)); var pose = s.logicalPose(); var q = new org.joml.Quaterniond().rotateY(by).mul(pose.orientation()); var pos = new org.joml.Vector3d(pose.position());
        SubLevelContainer.getContainer(l).physicsSystem().getPipeline().teleport(s, pos, q); pose.orientation().set(q); s.updateLastPose(); s.updateBoundingBox(); v.yaw = v.heading(s);
    }
    private static void stock(ServerLevel l, Vessel v, int level) {
        EnemyYard.Posts p = EnemyYard.posts(v); if (p == null) return; int tier = level < 4 ? 1 : level < 8 ? 2 : level < 13 ? 3 : 4;
        for (EnemyYard.Chest c : p.chests()) if (l.getBlockEntity(c.pos()) instanceof RandomizableContainer box) box.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "chests/enemy_" + c.role() + "_" + tier)), l.random.nextLong());
    }

    /** One more hand on deck. Echoes where the mod is there and players may fight them, drowned sailors otherwise. */
    private static void man(ServerLevel l, Vessel v, Raider r) {
        EnemyYard.Posts q = EnemyYard.posts(v); List<BlockPos> deck = q != null && !q.deck().isEmpty() ? q.deck() : Crews.deck(l, v).main; if (deck.isEmpty()) return; List<EntityType<?>> kinds = Echoes.kinds(); Mob m = null; r.crew--;
        // Echo Warrior shields every Echo from players on servers without PvP
        if (!kinds.isEmpty() && Rules.pvp(l)) m = kinds.get(l.random.nextInt(kinds.size())).create(l) instanceof Mob e ? e : null;
        if (m == null) {
            m = (l.random.nextInt(3) == 0 ? EntityType.STRAY : EntityType.DROWNED).create(l); if (m == null) return; int k = r.level < 4 ? 0 : r.level < 8 ? 1 : r.level < 13 ? 2 : 3;
            ItemStack hat = new ItemStack(new Item[]{Items.LEATHER_HELMET, Items.CHAINMAIL_HELMET, Items.IRON_HELMET, Items.DIAMOND_HELMET}[k]); hat.set(DataComponents.UNBREAKABLE, new Unbreakable(false)); m.setItemSlot(EquipmentSlot.HEAD, hat); if (k > 0) m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(new Item[]{null, Items.LEATHER_CHESTPLATE, Items.CHAINMAIL_CHESTPLATE, Items.IRON_CHESTPLATE}[k])); m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(k > 1 ? Items.IRON_SWORD : Items.STONE_AXE));
        }
        for (EquipmentSlot s : EquipmentSlot.values()) m.setDropChance(s, 0); boolean first = r.crew == hands(r.type, r.level) - 1 && r.type == Type.WARSHIP;
        m.setCustomName(Component.translatable(first ? "endlessocean.enemy.captain" : "endlessocean.enemy.sailor")); m.getPersistentData().putBoolean(TAG, true);
        var hp = m.getAttribute(Attributes.MAX_HEALTH); if (hp != null) { hp.setBaseValue(Math.max(6, hp.getBaseValue() * health(r.level) * (first ? 1.5 : 1))); m.setHealth(m.getMaxHealth()); }
        Vec3 w = Crew.world(l, first && q != null ? q.captain() : deck.get(l.random.nextInt(deck.size()))); m.moveTo(w.x, w.y - 0.4, w.z, l.random.nextFloat() * 360, 0); Crews.enlist(m, v.id, true); if (!l.addFreshEntity(m)) Crews.discharge(m);
    }

    // ---------------------------------------------------------------- sailing

    private static void sail(ServerLevel l, Fleet f, Vessel v, Raider r) {
        if (v.sinking) return; if (r.beaten >= 0) { v.rudder = 0; canvas(l, v, 0); return; } if (r.crew > 0) man(l, v, r);
        long now = l.getGameTime(); Vessel t = f.get(r.prey); double far = t == null ? 1e9 : v.at.distanceTo(t.at), want; int sails = 99; Company c = Crews.companyOf(v.id); boolean fit = t != null && !t.sinking && t.loaded(l) && (Rules.attended(t) || stormed(v, t)) && !safe(l, t.at);
        if (r.hostile) {
            // enough of it when the other one is out of reach for a while, or has nobody left aboard
            r.bored = !fit || far > range(r.type) * 1.2 + 15 ? r.bored + 5 : 0; if (r.bored >= (fit ? 200 : 60)) calm(l, v, r, c, now + 1200);
        } else if (!r.leaving && now >= r.calmUntil && now - r.born > 100) {
            Vessel n = fit && far < range(r.type) ? t : null; if (n == null && now % 20 == 0) for (Vessel o : f.near(l, v.at, range(r.type))) if (o.kind == Vessel.Kind.CREWED && !o.sinking && Rules.attended(o) && !safe(l, o.at)) { n = o; break; }
            if (n != null) { provoke(l, v, r, n); t = n; far = v.at.distanceTo(t.at); }
        }
        if (!r.hostile || t == null) {
            if (t != null && far < 125) r.near = true; want = r.heading; if (r.leaving && t != null) want = bearing(t.at, v.at);
        } else {
            double to = bearing(v.at, t.at); if (r.side == 0 || far > 70) r.side = ShipPhysics.wrap(v.yaw - to) >= 0 ? 1 : -1;
            want = switch (r.type) {
                // broadside to broadside: up to gun range at an angle, then along the other's side; from time to time she closes in to board
                case WARSHIP -> { boolean board = now > c.holdFire && boarding(r, now); double in = Mth.clamp((far - (board ? 9 : 32)) / (board ? 16 : 30), -0.5, 1); if (far < 45) sails = board ? 2 : 1; yield to + r.side * (Math.PI / 2) * (1 - in); }
                // round and round, and now and then right across her bow or stern
                case FIGHTER -> { if (now > r.turned) { r.turned = now + 500 + l.random.nextInt(300); if (far < 60) r.side = -r.side; } double in = Mth.clamp((far - 24) / 26, -0.6, 1); yield to + r.side * (Math.PI / 2) * (1 - in); }
                // away from here, with the guns of one side bearing astern; cornered, she turns and fights
                case CARRIER -> far < 26 ? to + r.side * Math.PI / 2 : to + r.side * (Math.PI - 1.05);
            };
            // whoever is boarded answers at once, warning or not
            Company their = Crews.company(t.id); if (r.type != Type.CARRIER && r.level >= 3 && CrewConfig.ENEMY_BOARDERS.get() && (now > c.holdFire || their != null && their.boarding() && their.boards(v.id)) && Crew.gap(l, v, t) < 5 && Rules.mayHit(l, v, t)) { if (!c.boarding() || !c.boards(t.id)) { c.order(l, t.id, true); for (ServerPlayer p : t.crew) Crews.say(p, "endlessocean.enemy.boarders"); } }
            else if (c.boards(t.id) && Crew.gap(l, v, t) > 12) c.recall(l);
        }
        boolean close = r.hostile && Crews.companyOf(v.id).boards(t == null ? null : t.id) || boarding(r, now); want = around(l, f, v, t, want, close ? 8 : 17); double turn = ShipPhysics.wrap(want - v.yaw);
        if (t != null && !close && far < 60) {
            // she never turns through the one she fights: a raft that comes under her bow is pressed under water. The long way round then
            double to = ShipPhysics.wrap(bearing(v.at, t.at) - v.yaw); if (to * turn > 0 && Math.abs(to) < Math.abs(turn)) turn = -turn;
            // and where they touch all the same, she takes in her sails and is fended off, until the other one is no longer before her bow
            double gap = Crew.gap(l, v, t); if (gap < 1 || gap < 5 && Math.abs(to) < 1.3) { sails = 0; ShipPhysics.fend(v, t.at, turn); }
        }
        v.rudder = Mth.clamp(-turn * 1.4, -1, 1); canvas(l, v, sails);
    }
    /** Battleships spend a part of the fight trying to come alongside. */
    private static boolean boarding(Raider r, long now) { return r.type == Type.WARSHIP && r.level >= 3 && r.hostile && CrewConfig.ENEMY_BOARDERS.get() && (now - r.born) % 1600 > 1100; }
    /** She has seen somebody worth the powder. Everybody there hears it, and has time to turn or to load. */
    private static void provoke(ServerLevel l, Vessel v, Raider r, Vessel t) {
        r.hostile = true; r.leaving = false; r.prey = t.id; r.bored = 0; r.side = 0; battle(l, v, r); Crews.companyOf(v.id).holdFire = l.getGameTime() + CrewConfig.ENEMY_WARNING.get() * 20L;
        l.playSound(null, v.at.x, v.at.y + 4, v.at.z, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 6, 0.9f); for (ServerPlayer p : t.crew) { p.displayClientMessage(Component.translatable("endlessocean.enemy." + (r.type == Type.CARRIER ? "wary" : "attacks"), Component.translatable(key(r.type)), v.name, r.level), true); p.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1, 0.7f); }
        for (int i = 0; i < 20; i++) l.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, v.at.x, v.at.y + 5, v.at.z, 0, (l.random.nextDouble() - 0.5) * 0.1, 0.12, (l.random.nextDouble() - 0.5) * 0.1, 1);
    }
    private static void calm(ServerLevel l, Vessel v, Raider r, Company c, long until) { r.hostile = false; r.calmUntil = until; r.leaving = true; r.bored = 0; c.recall(l); c.holdFire = Long.MAX_VALUE; for (Sailor s : c.hands.values()) s.prey = null; }
    static String key(Type t) { return "endlessocean.enemy." + t.name().toLowerCase(Locale.ROOT); }
    /** The other ship's own people have come aboard this one: that is no reason to stop. */
    private static boolean stormed(Vessel v, Vessel prey) { for (ServerPlayer p : v.crew) if (Diplomacy.owns(prey, p.getUUID())) return true; return false; }
    /** Whether an enemy ship has broken off, for the tests. */
    public static boolean leaving(UUID ship) { Raider r = AFLOAT.get(ship); return r == null || r.leaving; }
    private static double bearing(Vec3 from, Vec3 to) { return Math.atan2(to.x - from.x, to.z - from.z); }
    private static void canvas(ServerLevel l, Vessel v, int most) { int n = 0; for (BlockPos p : v.sails) if (l.getBlockEntity(p) instanceof SailBlockEntity s) s.setOpen(n++ < most); }
    /** The closest course to the wanted one that keeps deep water ahead and clear of other hulls. */
    private static double around(ServerLevel l, Fleet f, Vessel v, Vessel prey, double want, double room) {
        Atlas a = Isles.of(l); List<Vessel> close = new ArrayList<>(); for (Vessel o : f.all()) if (o != v && !o.sinking && o.at.distanceToSqr(v.at) < 60 * 60) close.add(o);
        boolean in = guarded(l, v.at.x, v.at.z); // once inside, any way out will do
        for (double d : new double[]{0, 0.45, -0.45, 0.9, -0.9, 1.5, -1.5, 2.3, -2.3, Math.PI}) {
            boolean clear = true; for (int r = 12; r <= 84 && clear; r += 12) { double x = v.at.x + Math.sin(want + d) * r, z = v.at.z + Math.cos(want + d) * r; if (r > 12 && a != null) clear = a.ground(Mth.floor(x), Mth.floor(z)) < 52 && (in || !guarded(l, x, z)); if (r <= 36) for (Vessel o : close) clear &= Math.hypot(o.at.x - x, o.at.z - z) > (o == prey ? room : 22); }
            if (clear) return want + d;
        }
        return want;
    }

    // ---------------------------------------------------------------- going

    private static void watch(ServerLevel l, Fleet f, Vessel v, Raider r) {
        ServerSubLevel s = v.sub(l); if (!r.held && s != null) { SubLevelContainer.getContainer(l).addForceLoadTicket(s, TICKET, Unit.INSTANCE); r.held = true; }
        battle(l, v, r); Company c = Crews.companyOf(v.id); double near = 1e9; for (ServerPlayer p : l.players()) near = Math.min(near, p.position().distanceTo(v.at));
        // the sea under and ahead of her stays alive while anybody could see her
        if (near < 260) { ChunkPos m = new ChunkPos(BlockPos.containing(v.at.x + Math.sin(v.yaw) * 16, 63, v.at.z + Math.cos(v.yaw) * 16)); l.getChunkSource().addRegionTicket(SEA, m, 5, m); }
        if (v.sinking) { if (v.sinkTicks > 80) for (Sailor h : List.copyOf(c.hands.values())) fade(l, h); return; }
        r.alone = near > (r.hostile ? 260 : 190) ? r.alone + 20 : 0; if (r.alone >= 160 || near > 330 || l.getGameTime() - r.born > 24000 && !r.hostile && near > 120) { scuttle(l, v); return; }
        if (!r.hostile && r.near && near > 160) r.leaving = true;
        // what the bar says is what happens: with nothing left of it she breaks up
        if (hull(l, v) <= 0) { Flooding.founder(l, v, s); return; }
        if (r.crew > 0) return; boolean any = false; for (Sailor h : c.hands.values()) any |= !h.dead();
        if (!any && r.beaten < 0) { r.beaten = l.getGameTime(); for (ServerPlayer p : l.players()) if (p.position().distanceTo(v.at) < 120) p.displayClientMessage(Component.translatable("endlessocean.enemy.beaten", Fleet.title(v), CrewConfig.ENEMY_SINK.get()), true); }
        if (r.beaten >= 0 && l.getGameTime() - r.beaten >= CrewConfig.ENEMY_SINK.get() * 20L) Flooding.founder(l, v, s);
    }
    private static void fade(ServerLevel l, Sailor h) { if (h.here()) l.sendParticles(ParticleTypes.POOF, h.mob.getX(), h.mob.getY() + 1, h.mob.getZ(), 12, 0.3, 0.7, 0.3, 0.02); Mob m = h.mob; Crews.discharge(m); m.discard(); }
    private static void end(ServerLevel l, Raider r) { AFLOAT.remove(r.id); Company c = Crews.company(r.id); if (c != null) for (Sailor h : List.copyOf(c.hands.values())) fade(l, h); }

    /** The first pirates are barely held together, so that one gun is enough for them. */
    private static double weak(int level) { return Math.max(1, 1.7 - 0.2 * (level - 1)); }
    /** What is left of her: 1 for a sound ship, 0 for one that goes down. Water counts as much as missing planks, whichever is worse. */
    public static float hull(ServerLevel l, Vessel v) {
        EnemyYard.Posts p = EnemyYard.posts(v); if (v.sinking) return 0; if (p == null || v.sub(l) == null) return 1; double worn = 0; for (long k : v.damage.keySet()) { var b = l.getBlockState(BlockPos.of(k)); if (!b.isAir()) worn += Math.min(1, v.damage.get(k) / ShipDurability.maxHp(v, b)); }
        // a hull that has lost a sixth of its blocks is a wreck in all but name, and a large one before that
        double gone = (v.lost / 0.5 + worn * 0.5) / Math.max(20, p.blocks() / (p.type() == Type.CARRIER ? 14.0 : p.type() == Type.WARSHIP ? 7.0 : 6.0) / weak(p.level())); return (float) Mth.clamp(1 - Math.max(gone, v.flooded()), 0, 1);
    }

    /** For the tests. */
    public static void dismiss(ServerLevel l, Vessel v) { if (Fleet.of(l).get(v.id) != null) scuttle(l, v); }
    /** Takes an enemy ship off the sea without a trace: no wreck, no drops, nothing for the next session. */
    static void scuttle(ServerLevel l, Vessel v) {
        ServerSubLevel s = v.sub(l); Raider r = AFLOAT.get(v.id); if (r != null) end(l, r); if (s == null) { Fleet.of(l).close(l, v); return; }
        if (r != null && r.held) SubLevelContainer.getContainer(l).removeForceLoadTicket(s, TICKET, Unit.INSTANCE);
        var b = s.getPlot().getBoundingBox(); List<BlockPos> all = new ArrayList<>(); for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) if (!l.getBlockState(p).isAir()) all.add(p.immutable());
        Fleet.of(l).close(l, v);
        for (BlockPos p : all) { var e = l.getBlockEntity(p); if (e instanceof RandomizableContainer c) c.setLootTable(null); Clearable.tryClear(e); }
        for (BlockPos p : all) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16); Shipyard.discard(l, s); goneAt = l.getGameTime();
    }
    private static long goneAt = -1;
    /** The session ends: ships that are still fighting go, those already going down may finish. */
    static void clearAway(ServerLevel l) {
        for (Coming c : List.copyOf(COMING)) if (c.l == l) { if (c.build != null) c.build.cancel(); COMING.remove(c); }
        for (Vessel v : List.copyOf(Fleet.of(l).all())) if (v.kind == Vessel.Kind.GHOST) { ServerSubLevel s = v.sub(l); Raider r = AFLOAT.get(v.id); if (!v.sinking) scuttle(l, v); else if (s != null && r != null) { if (r.held) SubLevelContainer.getContainer(l).removeForceLoadTicket(s, TICKET, Unit.INSTANCE); end(l, r); } }
        // Sable takes emptied structures out at its next tick, which will not come any more, and fails to save them until then
        var c = SubLevelContainer.getContainer(l); if (c != null) for (var s : List.copyOf(c.getAllSubLevels())) if (s.isRemoved() && s instanceof ServerSubLevel x) Shipyard.discard(l, x);
    }

    // ---------------------------------------------------------------- what people see of them

    /** 0 to 3: easy prey, an even match, dangerous, deadly for this ship as she is now. Null stands for somebody without a ship. */
    static int danger(ServerLevel l, Vessel mine, Raider r) {
        double own = 0.5; if (mine != null && mine.sub(l) != null) own = 1 + mine.weapons.size() * 1.3 + Crews.hands(mine.id).size() * 0.8 + Ships.profile(mine.sub(l)).blocks / 90.0 + (Fittings.armoured(mine) ? 1 : 0);
        if (mine != null) own *= Math.sqrt(Upgrades.factor(mine, Upgrades.Kind.CANNON) * Upgrades.factor(mine, Upgrades.Kind.HULL));
        double theirs = (r.level + 1) * switch (r.type) { case FIGHTER -> 0.9; case CARRIER -> 0.75; case WARSHIP -> 1.35; }, k = theirs / own; return k < 0.55 ? 0 : k < 1.1 ? 1 : k < 1.9 ? 2 : 3;
    }
    static List<CrewNet.Enemy> seen(ServerLevel l, Fleet f, ServerPlayer p) {
        List<CrewNet.Enemy> out = new ArrayList<>(); if (AFLOAT.isEmpty()) return out; Vessel mine = Fleet.under(p);
        for (Raider r : AFLOAT.values()) if (f.get(r.id) instanceof Vessel v && v.loaded(l) && v.at.distanceToSqr(p.position()) < 240 * 240) out.add(new CrewNet.Enemy(v.id, r.type.ordinal(), r.level, Math.round(hull(l, v) * 100), danger(l, mine, r), r.hostile, v.name)); return out;
    }
}
