package com.raftime.endlessocean.ship;

import com.mojang.logging.LogUtils;
import com.raftime.endlessocean.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.Home;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.slf4j.Logger;

import java.util.*;

/**
 * Graves and dropped things of people who die on a ship or at sea. We set no graves ourselves: for the two moments in which a
 * grave mod, or the game, asks where somebody died, they stand on a chosen spot, and right after where they really are. The
 * spot is on the deck of their ship, in her own blocks, or on a float at the surface. On land nothing changes.
 *
 * <h2>Nothing lost, nothing doubled</h2>
 * A grave is a block with everything inside. Before a ship goes down, is packed up or loses the piece it stands on, it is lifted
 * as a whole: read, emptied, taken away, set down elsewhere. What cannot be set down yet, because the ship is not loaded, waits
 * in the save of the world. A ship in the port keeps her graves among her blocks.
 */
public final class Graves extends SavedData {
    private static final Logger LOG = LogUtils.getLogger();
    /** Overboard this close to a ship still counts as hers. */
    private static final double REACH = 48;
    private enum Kind { ABOARD, KEEP, AFLOAT }
    /** One death while it is handled. cell: where they stand for the grave mod. */
    private static final class Case {
        final ServerPlayer p; final ServerLevel l; final Kind kind; final Vessel ship; final BlockPos cell; final Set<BlockPos> before; final ListTag things = new ListTag(); /** The same spot as the world sees it. */ final Vec3 world; /** What the float took the place of. */ BlockState under; Vec3 real; boolean lying; int count, age; final List<Entity> loose = new ArrayList<>();
        Case(ServerPlayer p, Kind kind, Vessel ship, BlockPos cell) { this.p = p; l = p.serverLevel(); this.kind = kind; this.ship = ship; this.cell = cell; before = stones(l, cell); var s = kind == Kind.ABOARD ? ship.sub(l) : null; world = s != null ? Ships.toWorld(s.logicalPose(), cell.getCenter()) : kind == Kind.KEEP ? ship.at : cell.getCenter(); }
    }
    private static Case now;
    /** Deaths of the last three ticks. Some mods decide on the place at once but set the block only at the end of the tick. */
    private static final List<Case> PENDING = new ArrayList<>(); private static final int SOON = 3;
    /** Marks dropped things of the dead, so that a sinking ship does not take them along. */
    private static final String MARK = "endlessocean_of_the_dead", HERS = "endlessocean_of_ship";
    /** Those things and corpses, as long as they lie about in the loaded world; see watch. */
    private static final Set<Entity> LOOSE = Collections.newSetFromMap(new IdentityHashMap<>());

    /** A grave, or things without one, waiting for its ship; without a ship, for a place at the surface. */
    private record Kept(UUID ship, ResourceKey<Level> in, Vec3 at, CompoundTag state, CompoundTag data, ListTag things) {}
    private record Raft(ResourceKey<Level> in, BlockPos at) {}
    /** A block with what is in it, out of the world for a moment. */
    record Stone(CompoundTag state, CompoundTag data) {}
    private final List<Kept> kept = new ArrayList<>(); private final List<Raft> rafts = new ArrayList<>();

    public static Graves of(MinecraftServer s) { return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(Graves::new, Graves::load, null), "endlessocean_graves"); }
    public static void init() { Port.onSummon((l, v) -> { for (long g : v.graves) { BlockPos p = BlockPos.of(g); BlockEntity b = l.getBlockEntity(p); if (b != null) Yigd.moved(l, p, b.saveWithFullMetadata(l.registryAccess())); } }); }
    /** A grave is being set on her right now: no repair of her hull. */
    static boolean placing(Vessel v, BlockPos p, BlockState s) { if (!s.hasBlockEntity()) return false; if (now != null && now.lying && now.kind == Kind.ABOARD && now.ship == v) return true; for (Case c : PENDING) if (c.kind == Kind.ABOARD && c.ship == v && c.cell.closerThan(p, 2)) return true; return false; }
    private static boolean taken(BlockPos p) { if (now != null && now.cell.equals(p)) return true; for (Case c : PENDING) if (c.cell.equals(p)) return true; return false; }
    public static boolean is(Vessel v, BlockPos p) { return v != null && v.graves.contains(p.asLong()); }
    public int waiting() { return kept.size(); } public int floating() { return rafts.size(); }

    // ---------------------------------------------------------------- the moment of death

    /** Wraps all the game does when a player dies. */
    public static void around(ServerPlayer p, Runnable dying) {
        Case before = now, c = null; try { c = choose(p); } catch (RuntimeException x) { LOG.error("[Graves] no place for {}", p.getScoreboardName(), x); }
        now = c; try { dying.run(); } finally { if (c != null) { stand(p); now = before; if (p.isDeadOrDying()) { PENDING.add(c); if (!c.things.isEmpty()) { Graves g = of(c.l.getServer()); g.kept.add(new Kept(c.ship.id, c.l.dimension(), c.ship.at, null, null, c.things)); g.setDirty(); } } else if (c.kind != Kind.ABOARD) scuttle(c.l, c.cell.below(), c.under); } else now = before; }
    }
    /** To the chosen spot. Before the grave mods, which all look last, and after everything that wants to know where it really happened. Not reached when the death was called off. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void dies(LivingDeathEvent e) { if (e.getEntity() instanceof ServerPlayer p) lie(p); }
    public static void lie(ServerPlayer p) { Case c = now; if (c == null || c.p != p || c.lying || p.level() != c.l) return; c.real = p.position(); c.lying = true; p.setPosRaw(c.cell.getX() + .5, c.cell.getY(), c.cell.getZ() + .5); }
    /** And back, unless something has taken them elsewhere meanwhile, as a charm that saves its bearer would. */
    public static void stand(ServerPlayer p) { Case c = now; if (c == null || c.p != p || !c.lying) return; c.lying = false; if (p.level() == c.l && p.position().distanceToSqr(c.cell.getBottomCenter()) < 1e-6) p.setPos(c.real); }

    /** What appears while they lie there is theirs: the things they drop, or a corpse. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void appears(EntityJoinLevelEvent e) {
        Case c = now; Entity x = e.getEntity(); if (e.getLevel() instanceof ServerLevel && x.getPersistentData().getBoolean(MARK)) LOOSE.add(x);
        if (c == null || !c.lying || e.getLevel() != c.l || x instanceof LivingEntity || x instanceof Projectile || x instanceof LightningBolt || x.position().distanceTo(c.cell.getCenter()) > 8 && x.position().distanceTo(c.world) > 8) return; // Sable may have put it on the real deck already
        if (!(x instanceof ExperienceOrb)) c.count++; if (!(x instanceof ExperienceOrb)) { CompoundTag own = x.getPersistentData(); own.putBoolean(MARK, true); if (c.ship != null) own.putUUID(HERS, c.ship.id); }
        if (c.kind == Kind.KEEP) { CompoundTag t = new CompoundTag(); if (x.save(t)) { c.things.add(t); e.setCanceled(true); } return; }
        if (x instanceof ItemEntity) { x.setDeltaMovement(Vec3.ZERO); if (Ocean.hot(c.l)) x.setInvulnerable(true); }
        if (!(x instanceof ExperienceOrb)) LOOSE.add(x); if (c.kind == Kind.ABOARD) deck(x, c.ship, c.l, c.cell);
        if (c.kind == Kind.AFLOAT && (x instanceof ItemEntity || x instanceof ExperienceOrb)) c.loose.add(x);
    }

    /** Null when everything stays as the game or the grave mod has it. */
    private static Case choose(ServerPlayer p) {
        ServerLevel l = p.serverLevel(); if (!EOConfig.GRAVES_ABOARD.get() || p.isSpectator() || l.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return null;
        Vessel on = Fleet.under(p); boolean own = on != null && !on.sinking && Diplomacy.owns(on, p.getUUID()); if (!own && on == null && !adrift(l, p)) return null;
        Vessel v = own ? on : beside(l, p); if (v == null) { v = Home.ship(p); if (v != null && Fleet.where(p.server, v.id) != l) v = null; }
        if (v != null && v.sub(l) != null) { BlockPos c = spot(l, v, p.position()); if (c != null) return new Case(p, Kind.ABOARD, v, c); v = null; }
        BlockPos c = surface(l, p.position()); if (c == null && v != null) { BlockPos q = BlockPos.containing(p.getX(), Ocean.seaLevel(l), p.getZ()); if (l.getBlockState(q).isAir() && l.getBlockState(q.below()).isAir()) c = q; }
        if (c == null) return null; Case k = new Case(p, v != null ? Kind.KEEP : Kind.AFLOAT, v, c); k.under = l.getBlockState(c.below()); launch(l, c.below()); return k;
    }
    /** In the sea or falling into it, in the void, or on a deck that is not theirs. Wading at a beach and standing in a dry ruin is land. */
    private static boolean adrift(ServerLevel l, ServerPlayer p) {
        if (p.getY() < l.getMinBuildHeight()) return true; int sea = Ocean.seaLevel(l); BlockPos.MutableBlockPos m = p.blockPosition().mutable(); while (m.getY() >= sea && l.getBlockState(m).isAir()) m.move(0, -1, 0);
        if (!l.getFluidState(m).is(Ocean.fluid(l))) return false; while (m.getY() < sea + 8 && l.getFluidState(m.above()).is(Ocean.fluid(l))) m.move(0, 1, 0); if (!l.getFluidState(m.below()).is(Ocean.fluid(l))) return false;
        if (m.getY() >= sea - 3 && m.getY() <= sea + 2) return true; return !Ocean.hot(l) && m.getY() < sea && l.getFluidState(new BlockPos(m.getX(), l.getHeight(Heightmap.Types.WORLD_SURFACE, m.getX(), m.getZ()) - 1, m.getZ())).is(Ocean.fluid(l));
    }
    private static Vessel beside(ServerLevel l, ServerPlayer p) {
        Vessel best = null; double bd = REACH; for (Vessel v : Fleet.of(l).loaded(l)) { if (v.sinking || !Diplomacy.owns(v, p.getUUID())) continue; var b = v.sub(l).boundingBox(); double x = Math.max(0, Math.max(b.minX() - p.getX(), p.getX() - b.maxX())), z = Math.max(0, Math.max(b.minZ() - p.getZ(), p.getZ() - b.maxZ())), d = Math.hypot(x, z); if (d < bd) { bd = d; best = v; } } return best;
    }

    private static void close(Case c) {
        ServerLevel l = c.l; List<BlockPos> graves = new ArrayList<>(); for (BlockPos q : stones(l, c.cell)) if (!c.before.contains(q) && PENDING.stream().noneMatch(o -> o != c && o.l == l && o.cell.distSqr(q) < c.cell.distSqr(q))) graves.add(q);
        Graves g = of(l.getServer());
        switch (c.kind) {
            case ABOARD -> { for (BlockPos q : graves) c.ship.graves.add(q.asLong()); if (!graves.isEmpty()) Fleet.of(l).setDirty(); if (c.ship.sinking) abandon(l, c.ship); }
            case KEEP -> { for (BlockPos q : graves) { Stone s = lift(l, q); if (s != null) g.kept.add(new Kept(c.ship.id, l.dimension(), c.ship.at, s.state, s.data, new ListTag())); } Port.fetch(l, c.ship); scuttle(l, c.cell.below(), c.under); g.setDirty(); }
            case AFLOAT -> { boolean used = !graves.isEmpty() || !corpses(l, new AABB(c.cell).inflate(2), null).isEmpty(); if (used) g.raft(l, c.cell.below()); else { scuttle(l, c.cell.below(), c.under); for (Entity e : c.loose) if (e.isAlive()) bob(e, c.cell); } }
        }
        if (graves.isEmpty() && c.count == 0) return; ServerPlayer p = l.getServer().getPlayerList().getPlayer(c.p.getUUID()); if (p == null) return;
        // the compass that points to the last death finds the grave
        p.setLastDeathLocation(Optional.of(GlobalPos.of(l.dimension(), BlockPos.containing(c.world)))); String k = "endlessocean.grave." + (c.kind == Kind.KEEP ? "waits" : c.kind == Kind.ABOARD ? "aboard" : "afloat") + (graves.isEmpty() ? ".things" : "");
        p.sendSystemMessage(c.kind == Kind.AFLOAT ? Component.translatable(k, c.cell.getX(), c.cell.getZ()) : Component.translatable(k, Fleet.title(c.ship)));
    }

    /** Into the water rather than onto it: what falls in from above goes down twelve blocks before it rises again, and may come to lie on the sea bed. */
    private static void bob(Entity e, BlockPos cell) { e.setPos(cell.getX() + .5, cell.getY() - .5, cell.getZ() + .5); e.setDeltaMovement(Vec3.ZERO); e.hurtMarked = true; }
    /** Onto the planks and not into the air over them: a deck under way carries only what touches it, and would be gone before a thing has fallen from the height of a chest. */
    private static void deck(Entity e, Vessel v, ServerLevel l, BlockPos cell) {
        var s = v.sub(l); if (s == null) return; Vec3 w = Ships.toWorld(s.logicalPose(), cell.getBottomCenter()); e.setPos(w.x, w.y + .03, w.z); e.setDeltaMovement(Vec3.ZERO); e.fallDistance = 0; e.hurtMarked = true;
        if (e instanceof dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension m) m.sable$setTrackingSubLevel(s);
    }
    /** A net under it all, as long as somebody's things lie about: what has gone over the side comes back on deck, and without a ship to the surface. What somebody has picked up and throws away is no longer theirs. */
    private static void watch(MinecraftServer server) {
        LOOSE.removeIf(e -> e.isRemoved() || !(e.level() instanceof ServerLevel));
        Map<Vessel, BlockPos> cells = new HashMap<>(); // one search for all that fell together
        for (Entity e : List.copyOf(LOOSE)) {
            ServerLevel l = (ServerLevel) e.level(); CompoundTag t = e.getPersistentData(); Vessel v = t.hasUUID(HERS) ? Fleet.of(l).get(t.getUUID(HERS)) : null; if (v != null && (v.sinking || v.sub(l) == null)) v = null;
            boolean fell = e.getY() < l.getMinBuildHeight(), wet = !l.getFluidState(e.blockPosition()).isEmpty(); if (!fell && !wet || v != null && Fleet.under(e) == v && !fell) continue;
            BlockPos c = v == null ? null : cells.computeIfAbsent(v, q -> spot(l, q, e.position())); if (c != null) { deck(e, v, l, c); continue; }
            if (!fell && e.getY() > Ocean.seaLevel(l) - 2.5) continue; c = surface(l, e.position()); if (c == null) continue; if (e instanceof ItemEntity) bob(e, c); else { launch(l, c.below()); of(server).raft(l, c.below()); e.setPos(c.getX() + .5, c.getY() + .05, c.getZ() + .5); e.setDeltaMovement(Vec3.ZERO); }
        }
    }
    /** The server stops: what is still being looked after is settled now. */
    public static void finish() { for (Case c : List.copyOf(PENDING)) settle(c); }
    public static void clear() { PENDING.clear(); LOOSE.clear(); now = null; }
    private static void settle(Case c) { try { close(c); } catch (RuntimeException x) { LOG.error("[Graves] after the death of {}", c.p.getScoreboardName(), x); } PENDING.remove(c); }

    // ---------------------------------------------------------------- places

    /** Blocks with something in them around a spot, before and after: the new one is the grave, whoever made it. */
    private static Set<BlockPos> stones(ServerLevel l, BlockPos c) { Set<BlockPos> out = new HashSet<>(); for (BlockPos q : BlockPos.betweenClosed(c.offset(-5, -3, -5), c.offset(5, 8, 5))) if (l.getBlockState(q).hasBlockEntity() && l.getBlockEntity(q) != null) out.add(q.immutable()); return out; }

    /** A free dry spot on deck nearest to a point of the world, in her own blocks: on a whole block that is not a chest or the like, and if possible not beside one, nor in front of a ladder or a door. Null on a ship without any. */
    static BlockPos spot(ServerLevel l, Vessel v, Vec3 near) {
        var s = v.sub(l); if (s == null) return null; Vec3 c = Ships.toWorld(s.logicalPose(), v.heart(s).getCenter()); double sea = Ocean.of(l).surfaceNear(l, c.x, c.y, c.z); BlockPos[] best = new BlockPos[4];
        for (BlockPos p : Crew.deck(l, v, near, 8000)) {
            BlockPos f = p.below(); if (taken(p) || !l.getBlockState(p).isAir() || !l.getBlockState(p.above()).isAir() || l.getBlockState(f).hasBlockEntity() || !l.getBlockState(f).isFaceSturdy(l, f, Direction.UP)) continue;
            int k = (Ships.toWorld(s.logicalPose(), p.getBottomCenter()).y > sea ? 0 : 2) + (clear(l, p) ? 0 : 1); if (best[k] == null) best[k] = p; if (k == 0) break;
        }
        for (BlockPos p : best) if (p != null) return p; return null;
    }
    private static boolean clear(ServerLevel l, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) for (int y = -1; y <= 1; y++) { BlockState b = l.getBlockState(p.relative(d).above(y)); if (y >= 0 && b.hasBlockEntity() || b.is(BlockTags.CLIMBABLE) || b.is(BlockTags.DOORS) || b.is(BlockTags.TRAPDOORS) || b.is(BlockTags.FENCE_GATES)) return false; }
        return !l.getBlockState(p.below()).is(BlockTags.TRAPDOORS);
    }
    /** Open sea near a point with nothing over it, as the cell right above the water. Null when there is none. */
    private static BlockPos surface(ServerLevel l, Vec3 near) {
        int sea = Ocean.seaLevel(l), x0 = net.minecraft.util.Mth.floor(near.x), z0 = net.minecraft.util.Mth.floor(near.z); BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int r = 0; r <= 64; r += r < 12 ? 1 : 4) for (int x = -r; x <= r; x += r < 12 ? 1 : 4) for (int z = -r; z <= r; z += r < 12 ? 1 : 4) {
            if (Math.max(Math.abs(x), Math.abs(z)) != r || !l.isLoaded(m.set(x0 + x, sea, z0 + z)) || !l.getFluidState(m.set(x0 + x, sea - 1, z0 + z)).isSource() || !l.getFluidState(m).is(Ocean.fluid(l)) || !(l.getBlockState(m).getBlock() instanceof LiquidBlock)) continue;
            boolean free = true; for (int y = 0; y < 3 && free; y++) free = l.getBlockState(m.set(x0 + x, sea + y, z0 + z)).isAir(); if (!free || hull(l, x0 + x + .5, z0 + z + .5)) continue; return new BlockPos(x0 + x, sea, z0 + z);
        }
        return null;
    }
    private static boolean hull(ServerLevel l, double x, double z) { for (Vessel v : Fleet.of(l).loaded(l)) { var b = v.sub(l).boundingBox(); if (x > b.minX() - 2 && x < b.maxX() + 2 && z > b.minZ() - 2 && z < b.maxZ() + 2) return true; } return false; }

    private static BlockState wood(ServerLevel l) { return (Ocean.hot(l) ? Blocks.OBSIDIAN : Reg.FOUNDATION.get()).defaultBlockState(); }
    private static BlockState sea(ServerLevel l) { return (Ocean.hot(l) ? Blocks.LAVA : Blocks.WATER).defaultBlockState(); }
    /** One block of timber in the water for a grave to stand on. */
    private static void launch(ServerLevel l, BlockPos p) { l.setBlock(p, wood(l), 2 | 16); }
    private static void scuttle(ServerLevel l, BlockPos p, BlockState was) { if (l.getBlockState(p).is(wood(l).getBlock())) l.setBlock(p, was, 2 | 16); }
    private void raft(ServerLevel l, BlockPos p) { rafts.add(new Raft(l.dimension(), p.immutable())); setDirty(); }

    // ---------------------------------------------------------------- lifting and setting down

    /** Takes a grave out of the world with all that is in it. The block goes only after it has nothing left to spill. */
    static Stone lift(ServerLevel l, BlockPos p) {
        BlockEntity b = l.getBlockEntity(p); BlockState s = l.getBlockState(p); if (b == null) return null; CompoundTag t = b.saveWithFullMetadata(l.registryAccess());
        Yigd.forget(l, b, t); l.removeBlockEntity(p); l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16 | 32); Vessel v = Fleet.at(l, p); if (v != null) v.graves.remove(p.asLong()); return new Stone(NbtUtils.writeBlockState(s), t);
    }
    private static boolean set(ServerLevel l, BlockPos p, CompoundTag state, CompoundTag data) {
        BlockState s = NbtUtils.readBlockState(l.holderLookup(Registries.BLOCK), state); if (!s.hasBlockEntity() || !l.setBlock(p, s, 3)) return false; BlockEntity b = l.getBlockEntity(p); if (b == null) { l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16); return false; }
        CompoundTag t = data.copy(); t.putInt("x", p.getX()); t.putInt("y", p.getY()); t.putInt("z", p.getZ()); b.loadWithComponents(t, l.registryAccess()); b.setChanged(); l.sendBlockUpdated(p, s, s, 3); Yigd.moved(l, p, t); return true;
    }
    private static boolean aboard(ServerLevel l, Vessel v, Vec3 near, CompoundTag state, CompoundTag data) { BlockPos p = spot(l, v, near); if (p == null) return false; v.graves.add(p.asLong()); if (!set(l, p, state, data)) { v.graves.remove(p.asLong()); return false; } Fleet.of(l).setDirty(); return true; }
    private boolean afloat(ServerLevel l, Vec3 near, CompoundTag state, CompoundTag data) { BlockPos p = surface(l, near); if (p == null) return false; launch(l, p.below()); if (!set(l, p, state, data)) { scuttle(l, p.below(), sea(l)); return false; } raft(l, p.below()); return true; }

    /** Everything that is a grave leaves a ship that is about to be no more, and comes to the surface beside her. What finds no place waits. */
    static void abandon(ServerLevel l, Vessel v) {
        var s = v.sub(l); if (s == null) return; Graves g = of(l.getServer());
        for (long k : v.graves.toLongArray()) { BlockPos p = BlockPos.of(k); Vec3 w = Ships.toWorld(s.logicalPose(), p.getCenter()); Stone t = lift(l, p); v.graves.remove(k); if (t != null && !g.afloat(l, w, t.state, t.data)) { g.kept.add(new Kept(null, l.dimension(), w, t.state, t.data, new ListTag())); g.setDirty(); } }
        var b = s.boundingBox(); for (Entity e : corpses(l, new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).inflate(1, 3, 1), v)) { BlockPos p = surface(l, e.position()); if (p == null) continue; launch(l, p.below()); e.teleportTo(p.getX() + .5, p.getY() + .05, p.getZ() + .5); e.setDeltaMovement(Vec3.ZERO); g.raft(l, p.below()); }
        for (ItemEntity e : l.getEntitiesOfClass(ItemEntity.class, new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).inflate(1, 3, 1), x -> x.getPersistentData().getBoolean(MARK) && Fleet.under(x) == v)) { BlockPos p = surface(l, e.position()); if (p != null) { if (Ocean.hot(l)) e.setInvulnerable(true); bob(e, p); } }
        Fleet.of(l).setDirty();
    }
    private static List<Entity> corpses(ServerLevel l, AABB in, Vessel on) { return l.getEntities((Entity) null, in, e -> { String n = EntityType.getKey(e.getType()).getPath(); return e.isAlive() && !(e instanceof Player) && !(e instanceof LivingEntity) && (n.contains("corpse") || n.contains("grave") || n.contains("tomb")) && (on == null || Fleet.under(e) == on); }); }

    /** Graves among blocks that are about to break off, lifted; rest() sets them down on what is left of her. */
    static List<Stone> rescue(ServerLevel l, Vessel v, it.unimi.dsi.fastutil.longs.LongSet lost) { if (v.graves.isEmpty()) return List.of(); List<Stone> out = new ArrayList<>(); for (long k : v.graves.toLongArray()) if (lost.contains(k)) { Stone s = lift(l, BlockPos.of(k)); if (s != null) out.add(s); } return out; }
    static void rest(ServerLevel l, Vessel v, List<Stone> up) { Graves g = of(l.getServer()); for (Stone s : up) { Ships.invalidate(v.sub(l)); if (!aboard(l, v, v.at, s.state, s.data) && !g.afloat(l, v.at, s.state, s.data)) { g.kept.add(new Kept(v.id, l.dimension(), v.at, s.state, s.data, new ListTag())); g.setDirty(); } } }
    /** Opened and gone: the spot is an ordinary one again. */
    static void tidy(ServerLevel l, Vessel v) { if (!v.graves.isEmpty()) for (long k : v.graves.toLongArray()) { BlockPos p = BlockPos.of(k); if (l.hasChunk(p.getX() >> 4, p.getZ() >> 4) && !l.getBlockState(p).hasBlockEntity()) v.graves.remove(k); } }

    // ---------------------------------------------------------------- what waits

    public static void tick(MinecraftServer s) {
        for (Case c : List.copyOf(PENDING)) if (++c.age >= SOON) settle(c);
        if (s.getTickCount() % 5 == 0 && !LOOSE.isEmpty()) watch(s);
        if (s.getTickCount() % 20 != 0) return; Graves g = of(s);
        for (Kept k : List.copyOf(g.kept)) try { if (g.deliver(s, k)) { g.kept.remove(k); g.setDirty(); } } catch (RuntimeException x) { LOG.error("[Graves] could not be set down yet", x); }
        if (s.getTickCount() % 100 == 0) g.rafts.removeIf(r -> { boolean gone = idle(s.getLevel(r.in), r.at); if (gone) g.setDirty(); return gone; });
    }
    /** True once all of it is in the world again. */
    private boolean deliver(MinecraftServer s, Kept k) {
        if (k.ship != null && Port.stored(k.ship)) return false; Vessel v = k.ship == null ? null : Fleet.find(s, k.ship); ServerLevel l = v != null ? Fleet.where(s, v.id) : s.getLevel(k.in); if (l == null) return false;
        if (v != null && !v.sinking) { if (v.sub(l) == null || Ships.profile(v.sub(l)).blocks < 1) return false; if (k.state != null) return aboard(l, v, core(l, v), k.state, k.data) || afloat(l, v.at, k.state, k.data); BlockPos p = spot(l, v, core(l, v)); if (p != null) return spill(l, k, Ships.toWorld(v.sub(l).logicalPose(), p.getBottomCenter()), null, v, p); p = surface(l, v.at); return p != null && spill(l, k, null, p, null, null); }
        // she is gone: where she was last seen, and on land or under a roof if there is no open sea
        Vec3 at = v != null ? v.at : k.at; BlockPos q = BlockPos.containing(at); l.getChunk(q.getX() >> 4, q.getZ() >> 4); if (k.state != null && afloat(l, at, k.state, k.data)) return true; BlockPos p = surface(l, at), open = p; if (p == null) p = new BlockPos(q.getX(), l.getHeight(Heightmap.Types.MOTION_BLOCKING, q.getX(), q.getZ()), q.getZ());
        return k.state == null ? spill(l, k, p.getBottomCenter(), open, null, null) : l.getBlockState(p).isAir() && set(l, p, k.state, k.data);
    }
    private static Vec3 core(ServerLevel l, Vessel v) { return Ships.toWorld(v.sub(l).logicalPose(), v.heart(v.sub(l)).getCenter()); }
    /** Puts down things and corpses: on a deck, at a point, or in the open sea, where a corpse gets a float of its own. What the world does not take stays and is tried again. True when nothing is left. */
    private boolean spill(ServerLevel l, Kept k, Vec3 on, BlockPos sea, Vessel v, BlockPos cell) { k.things.removeIf(t -> EntityType.create((CompoundTag) t, l).map(e -> { boolean body = sea != null && !(e instanceof ItemEntity) && !(e instanceof ExperienceOrb); if (body) { launch(l, sea.below()); raft(l, sea.below()); } Vec3 at = sea == null ? on : body ? sea.getBottomCenter() : sea.getBottomCenter().add(0, -.6, 0); e.moveTo(at.x, at.y + .1, at.z, e.getYRot(), e.getXRot()); e.setDeltaMovement(Vec3.ZERO); if (Ocean.hot(l) && e instanceof ItemEntity) e.setInvulnerable(true); if (v != null) deck(e, v, l, cell); return l.addFreshEntity(e); }).orElse(false)); setDirty(); return k.things.isEmpty(); }
    /** A float nobody needs any more goes. */
    private static boolean idle(ServerLevel l, BlockPos p) {
        if (l == null) return true; if (!l.isLoaded(p) || !l.areEntitiesLoaded(ChunkPos.asLong(p))) return false;
        if (l.getBlockState(p).is(wood(l).getBlock())) { if (!l.getBlockState(p.above()).isAir() || !corpses(l, new AABB(p.above()).inflate(1), null).isEmpty()) return false; scuttle(l, p, sea(l)); } return true;
    }

    // ---------------------------------------------------------------- saving

    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
        ListTag a = new ListTag(), b = new ListTag(); for (Kept k : kept) { CompoundTag c = new CompoundTag(); if (k.ship != null) c.putUUID("ship", k.ship); c.putString("in", k.in.location().toString()); c.putDouble("x", k.at.x); c.putDouble("y", k.at.y); c.putDouble("z", k.at.z); if (k.state != null) { c.put("state", k.state); c.put("data", k.data); } c.put("things", k.things); a.add(c); }
        for (Raft f : rafts) { CompoundTag c = new CompoundTag(); c.putString("in", f.in.location().toString()); c.putLong("at", f.at.asLong()); b.add(c); } t.put("kept", a); t.put("rafts", b); return t;
    }
    private static ResourceKey<Level> level(CompoundTag c) { return ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(c.getString("in"))); }
    private static Graves load(CompoundTag t, HolderLookup.Provider r) {
        Graves g = new Graves(); for (Tag x : t.getList("kept", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) x; boolean s = c.contains("state"); g.kept.add(new Kept(c.hasUUID("ship") ? c.getUUID("ship") : null, level(c), new Vec3(c.getDouble("x"), c.getDouble("y"), c.getDouble("z")), s ? c.getCompound("state") : null, s ? c.getCompound("data") : null, c.getList("things", Tag.TAG_COMPOUND))); }
        for (Tag x : t.getList("rafts", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) x; g.rafts.add(new Raft(level(c), BlockPos.of(c.getLong("at")))); } return g;
    }

    // ---------------------------------------------------------------- You're in Grave Danger

    /** That mod keeps what is in a grave in a list of its own, with its place, and strikes it off when the block goes. */
    private static final class Yigd {
        private static boolean its(CompoundTag t) { return t.getString("id").startsWith("yigd:") && t.hasUUID("graveId"); }
        /** The block that is about to go belongs to no grave any more, so nothing is struck off. */
        static void forget(ServerLevel l, BlockEntity b, CompoundTag t) { if (!its(t)) return; CompoundTag q = t.copy(); q.putUUID("graveId", UUID.randomUUID()); b.loadWithComponents(q, l.registryAccess()); }
        static void moved(ServerLevel l, BlockPos p, CompoundTag t) {
            if (!its(t)) return;
            try { Object all = Class.forName("com.b1n_ry.yigd.data.DeathInfoManager").getField("INSTANCE").get(null); Object g = ((Optional<?>) all.getClass().getMethod("getGrave", UUID.class).invoke(all, t.getUUID("graveId"))).orElse(null); if (g == null) return; g.getClass().getMethod("setWorld", ServerLevel.class).invoke(g, l); g.getClass().getMethod("setPos", BlockPos.class).invoke(g, p.immutable()); }
            catch (ReflectiveOperationException x) { LOG.warn("[Graves] could not tell the grave mod about a move: {}", x.toString()); }
        }
    }
}
