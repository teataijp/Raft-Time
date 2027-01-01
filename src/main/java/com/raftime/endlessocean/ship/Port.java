package com.raftime.endlessocean.ship;

import com.mojang.logging.LogUtils;
import com.raftime.endlessocean.*;
import com.raftime.endlessocean.crew.Crews;
import com.raftime.endlessocean.net.PortNet;
import com.raftime.endlessocean.ocean.Ocean;
import dev.ryanhcode.sable.api.sublevel.*;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.storage.holding.*;
import dev.ryanhcode.sable.sublevel.storage.serialization.*;
import dev.ryanhcode.sable.util.SableNBTUtils;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

import java.io.IOException;
import java.util.*;
import java.util.function.BiConsumer;

/**
 * What the Port Bench does: ships are put away into a file and brought back, or called over the sea. A ship keeps her id, and
 * in her own dimension also the place her blocks are kept at, so that nothing aboard that remembers a position is misled.
 *
 * <h2>Never lost, never doubled</h2>
 * Storing: the ship is written to a draft, the world is saved while she is still in it, the draft gets its final name (from
 * here on she is stored), and only then the structure goes. Launching: the ship is placed, the world is saved with her in it,
 * and then the file goes (from here on she is at sea). A world that stops anywhere in between finds the file when it starts
 * and clears away whatever copy it still has. A ship at sea that is called in the same dimension is moved, not rebuilt.
 */
public final class Port {
    private Port() {}
    static final Logger LOG = LogUtils.getLogger();
    private static final Map<UUID, Store.Entry> STORED = new LinkedHashMap<>(); private static final Map<UUID, Job> JOBS = new LinkedHashMap<>(); private static final Map<UUID, Long> LAST = new HashMap<>();
    private static final List<BiConsumer<ServerLevel, Vessel>> ON_STORE = new ArrayList<>(), ON_SUMMON = new ArrayList<>();
    private static final TicketType<ChunkPos> FETCH = TicketType.create("endlessocean_fetch", Comparator.comparingLong(ChunkPos::toLong), 200);

    /** Called right before a ship is taken out of the world, while everybody is still aboard. Not for a ship that is only moved. */
    public static void onStore(BiConsumer<ServerLevel, Vessel> f) { ON_STORE.add(f); }
    /** Called when a stored ship lies at her berth and is in the fleet again, also when storing her failed after onStore. */
    public static void onSummon(BiConsumer<ServerLevel, Vessel> f) { ON_SUMMON.add(f); }
    /** True for ships at sea in any dimension and for stored ones. What is kept by a ship's id may go when this turns false. */
    public static boolean known(MinecraftServer s, UUID ship) { return STORED.containsKey(ship) || Fleet.find(s, ship) != null; }
    public static boolean stored(UUID ship) { return STORED.containsKey(ship); }
    /** The record of a stored ship, to look at only. */
    public static Vessel record(UUID ship) { Store.Entry e = STORED.get(ship); return e == null ? null : e.ship; }
    public static boolean busy(UUID ship) { return JOBS.containsKey(ship); }
    public static boolean idle() { return JOBS.isEmpty(); }

    /** One order at a bench. */
    private static final class Job {
        final UUID ship, who; final ServerLevel bench; final BlockPos at; final boolean summon; int age, near; boolean fetched; BerthSearch search; Component note = say("fetching");
        Job(UUID ship, ServerPlayer p, BlockPos at, boolean summon) { this.ship = ship; who = p.getUUID(); bench = p.serverLevel(); this.at = at; this.summon = summon; }
    }
    private static Component say(String k, Object... a) { return Component.translatable("endlessocean.port." + k, a); }

    // ---------------------------------------------------------------- opening and closing worlds

    public static void started(MinecraftServer s) {
        clear(); STORED.putAll(Store.all(s));
        for (Store.Entry e : STORED.values()) for (ServerLevel l : s.getAllLevels()) {
            if (Fleet.of(l).get(e.ship.id) != null) { LOG.warn("[Port] {} is stored; the copy at sea is a leftover", e.ship.id); Fleet.of(l).drop(e.ship.id); }
            try { purge(l, e); } catch (RuntimeException x) { LOG.error("[Port] looking for leftovers of {} failed", e.ship.id, x); }
        }
        if (!STORED.isEmpty()) LOG.info("[Port] {} stored ships", STORED.size());
    }
    public static void clear() { STORED.clear(); JOBS.clear(); LAST.clear(); }

    /** Removes a copy of a stored ship that a world saved at the wrong moment still holds, loaded or not. */
    private static void purge(ServerLevel l, Store.Entry e) {
        UUID id = e.ship.id; ServerSubLevelContainer c = SubLevelContainer.getContainer(l); SubLevelHoldingChunkMap m = c.getHoldingChunkMap();
        if (c.getSubLevel(id) == null) search: for (int i = 0; i < e.traces.size(); i++) {
            if (e.tracesIn.getOrDefault(i, e.home) != l.dimension()) continue; double[] t = e.traces.get(i); int r = Mth.ceil(t[2] / 16) + 1, cx = Mth.floor(t[0]) >> 4, cz = Mth.floor(t[1]) >> 4;
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                ChunkPos p = new ChunkPos(cx + x, cz + z); SubLevelHoldingChunk h = m.getStorage().attemptLoadHoldingChunk(p); if (h == null) continue;
                for (SavedSubLevelPointer q : List.copyOf(h.getSubLevelPointers())) { SubLevelData d = m.getStorage().attemptLoadSubLevel(p, q); if (d != null && d.uuid().equals(id)) { m.snatchAndLoad(new GlobalSavedSubLevelPointer(p, q.storageIndex(), q.subLevelIndex()), id); break search; } }
            }
        }
        if (c.getSubLevel(id) instanceof ServerSubLevel s) { LOG.warn("[Port] cleared away a leftover copy of stored ship {}", id); takeOut(l, e.ship, s); }
    }

    /** Takes a structure out of the world the way a chunk that unloads does, and out of Sable's own store. Her place among the structures stays reserved. */
    private static void takeOut(ServerLevel l, Vessel v, ServerSubLevel s) {
        ServerSubLevelContainer c = SubLevelContainer.getContainer(l); Fleet.release(l, v, s); if (c.getSubLevel(s.getUniqueId()) != s) return;
        c.removeSubLevel(s, SubLevelRemovalReason.UNLOADED); c.getHoldingChunkMap().queueDeletion(s); Ships.invalidate(s);
    }

    // ---------------------------------------------------------------- orders

    /** Everything a player may see at a bench: their own ships, then those of their team. */
    public static List<Vessel> ships(ServerPlayer p) {
        List<Vessel> out = new ArrayList<>(); for (ServerLevel l : p.server.getAllLevels()) out.addAll(Fleet.of(l).ownedBy(p.getUUID())); for (Store.Entry e : STORED.values()) if (Teams.allied(e.ship.owner, p.getUUID())) out.add(e.ship);
        out.sort(Comparator.comparing((Vessel v) -> !p.getUUID().equals(v.owner)).thenComparing(v -> v.name.toLowerCase(Locale.ROOT)).thenComparing(v -> v.id)); return out;
    }
    public static Component progress(UUID ship) { Job j = JOBS.get(ship); return j == null ? null : j.note; }
    static int hands(Vessel v) { Store.Entry e = STORED.get(v.id); return e != null ? e.hands : Crews.hands(v.id).size(); }
    public static int crew(Vessel v) { return hands(v); }

    /** Why this cannot be done right now, or null. */
    public static Component refusal(ServerPlayer p, BlockPos bench, UUID ship, boolean summon) {
        Store.Entry e = STORED.get(ship); Vessel v = e != null ? e.ship : Fleet.find(p.server, ship); ServerLevel l = p.serverLevel();
        if (v == null || v.kind != Vessel.Kind.CREWED || !Teams.allied(v.owner, p.getUUID())) return say("unknown");
        if (JOBS.containsKey(ship)) return say("busy"); if (v.sinking) return say("sinking");
        if (e != null && !summon) return say("is_stored"); ServerLevel at = e != null ? null : Fleet.where(p.server, ship);
        if (at != null) { Component no = held(at, v, p, l, bench); if (no != null) return no; }
        if (summon) {
            if (Ships.containing(l, bench) != null) return say("bench_afloat"); if (l.dimension() == Level.END) return say("no_sea");
            if (v.look == Look.NONE && at != null && v.sub(at) != null) v.look = Look.of(at, v, v.sub(at));
            if (v.look != Look.NONE && Double.isNaN(v.look.depth(l))) return say(Ocean.hot(l) ? "burns" : "too_heavy");
        }
        return null;
    }
    /** Reasons that lie with a ship at sea. */
    private static Component held(ServerLevel at, Vessel v, ServerPlayer p, ServerLevel l, BlockPos bench) {
        long calm = at.getGameTime() - v.foughtAt; if (calm < EOConfig.PORT_CALM.get() * 20L) return say("fighting", (EOConfig.PORT_CALM.get() * 20L - calm + 19) / 20);
        ServerSubLevel s = v.sub(at); if (s == null) return null;
        if (at == l && Ships.containing(l, bench) == s) return say("bench_aboard"); List<String> others = new ArrayList<>(); for (ServerPlayer q : at.players()) if (!q.isSpectator() && Ships.under(q) == s) { if (q == p) return say("you_aboard"); others.add(q.getScoreboardName()); }
        if (!others.isEmpty()) return say("people_aboard", String.join(", ", others)); return tied(at, s) ? say("tied") : null;
    }
    /** Something of another mod joins her to a second structure: they would be torn apart. */
    private static boolean tied(ServerLevel l, ServerSubLevel s) {
        for (var a : s.getPlot().getBlockEntityActors()) if (joins(a.sable$getLoadingDependencies(), null)) return true;
        for (var n : dev.ryanhcode.sable.Sable.HELPER.getAllIntersecting(l, new dev.ryanhcode.sable.companion.math.BoundingBox3d(s.boundingBox()))) if (n != s && n instanceof ServerSubLevel o) for (var a : o.getPlot().getBlockEntityActors()) if (joins(a.sable$getLoadingDependencies(), s)) return true;
        return false;
    }
    private static boolean joins(Iterable<? extends dev.ryanhcode.sable.sublevel.SubLevel> to, ServerSubLevel only) { if (to != null) for (var o : to) if (o != null && (only == null || o == only)) return true; return false; }

    /** Gives an order at a bench. Null when it is under way, otherwise the reason why not. */
    public static Component order(ServerPlayer p, BlockPos bench, UUID ship, boolean summon) {
        if (!p.isAlive() || p.isSpectator() || !p.serverLevel().getBlockState(bench).is(Reg.PORT_BENCH.get()) || Ships.worldCenter(p.serverLevel(), bench).distanceTo(p.position()) > 9) return say("too_far");
        for (Job j : JOBS.values()) if (j.who.equals(p.getUUID())) return say("one_at_a_time"); long now = p.server.getTickCount(); Long last = LAST.get(p.getUUID()); if (last != null && now - last < 60 && now >= last) return say("wait");
        Component no = refusal(p, bench, ship, summon); if (no != null) return no; LAST.put(p.getUUID(), now); JOBS.put(ship, new Job(ship, p, bench.immutable(), summon)); return null;
    }

    // ---------------------------------------------------------------- the work, a little every tick

    /** After the fleets have ticked, outside anything of Sable's. */
    public static void tick(MinecraftServer s) {
        for (Job j : List.copyOf(JOBS.values())) {
            ServerPlayer p = s.getPlayerList().getPlayer(j.who); Component end;
            try { end = p == null ? say("gone") : work(s, j, p); } catch (Exception x) { LOG.error("[Port] order for {} failed", j.ship, x); end = say("failed"); }
            if (end == null) { if (++j.age % 20 == 10) p.displayClientMessage(j.note, true); continue; }
            JOBS.remove(j.ship); if (p != null) { p.displayClientMessage(end, true); PacketDistributor.sendToPlayer(p, new PortNet.Word(end)); }
        }
    }

    /** Null while it goes on, otherwise what to tell the player at the end. */
    private static Component work(MinecraftServer s, Job j, ServerPlayer p) throws Exception {
        Store.Entry e = STORED.get(j.ship); Vessel v = e != null ? e.ship : Fleet.find(s, j.ship); if (v == null || v.sinking) return say("unknown"); ServerLevel at = e != null ? null : Fleet.where(s, j.ship);
        if (e == null) {
            // a ship out of sight: ask for the sea around her and wait until Sable brings her, and the creatures aboard, who come a moment later
            boolean here = v.sub(at) != null; if (!here) { j.fetched = true; j.near = 0; }
            if (j.fetched && j.age % 40 == 0) {
                // enough for Sable to bring the ship, not enough for creatures to move: they would fall into the sea before she is there
                fetch(at, v);
            }
            if (!here) { j.note = say("fetching"); return j.age > 1800 ? say("unreachable") : null; }
            if (j.near++ == 0) v.look = Look.of(at, v, v.sub(at)); if (j.fetched && j.near < 400 && (j.near < 10 || !peopled(at, v.sub(at)))) return null;
            Component no = held(at, v, p, j.bench, j.at); if (no != null) return no;
            if (!j.summon) { v.look = Look.of(at, v, v.sub(at)); return store(s, at, v, v.sub(at), j.bench, j.at) ? done(j, p, say("stored", Fleet.title(v)), SoundEvents.ENDER_CHEST_CLOSE) : say("not_saved"); }
        }
        if (j.search == null) { Component no = Double.isNaN(v.look.depth(j.bench)) ? say(Ocean.hot(j.bench) ? "burns" : "too_heavy") : null; if (no != null) return no; j.search = new BerthSearch(j.bench, j.at.getCenter(), v.look, v.id, EOConfig.PORT_REACH.get()); }
        if (!j.search.tick(4_000_000)) { j.note = say("searching", j.search.out()); return j.age > 3600 ? say("no_berth") : null; }
        if (j.search.at == null) return say("no_berth"); if (!j.search.still()) { j.search = new BerthSearch(j.bench, j.at.getCenter(), v.look, v.id, EOConfig.PORT_REACH.get()); return null; }
        j.search.hold(); Vec3 to = j.search.at; double yaw = j.search.yaw;
        if (e == null && at == j.bench) { move(at, v, v.sub(at), to, yaw); return arrived(j, p, v, to); }
        if (e == null) { if (!store(s, at, v, v.sub(at), j.bench, j.at)) return say("not_saved"); e = STORED.get(j.ship); }
        return (v = launch(s, e, j.bench, to, yaw)) != null ? arrived(j, p, v, to) : say("not_launched");
    }

    /** Keeps the sea around a ship loaded for ten seconds, so that Sable brings her. */
    public static void fetch(ServerLevel at, Vessel v) { ChunkPos c = new ChunkPos(BlockPos.containing(v.at)); int r = 1 + Mth.ceil((v.look == Look.NONE ? 64 : v.look.span()) / 16); for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) { ChunkPos q = new ChunkPos(c.x + x, c.z + z); at.getChunkSource().addRegionTicket(FETCH, q, 1, q); } }

    /** Whether the creatures of every chunk she lies in have been read. */
    private static boolean peopled(ServerLevel l, ServerSubLevel s) { var b = s.boundingBox(); for (int x = Mth.floor(b.minX() - 1) >> 4; x <= Mth.floor(b.maxX() + 1) >> 4; x++) for (int z = Mth.floor(b.minZ() - 1) >> 4; z <= Mth.floor(b.maxZ() + 1) >> 4; z++) if (!l.areEntitiesLoaded(ChunkPos.asLong(x, z))) return false; return true; }

    private static Component done(Job j, ServerPlayer p, Component c, SoundEvent sound) { j.bench.playSound(null, j.at, sound, SoundSource.BLOCKS, 0.8f, 0.8f); return c; }
    private static Component arrived(Job j, ServerPlayer p, Vessel v, Vec3 to) {
        Vec3 d = to.subtract(p.position()); String[] way = {"south", "southeast", "east", "northeast", "north", "northwest", "west", "southwest"}; int k = Math.floorMod((int) Math.round(Math.atan2(d.x, d.z) / (Math.PI / 4)), 8);
        PacketDistributor.sendToPlayer(p, new PortNet.Beacon(v.id, to.x, to.y, to.z, 1800)); j.bench.playSound(null, to.x, to.y, to.z, Reg.SOUND_BIG_SPLASH.get(), SoundSource.BLOCKS, 2, 1);
        return done(j, p, say("arrived", Fleet.title(v), (int) Math.round(d.horizontalDistance()), Component.translatable("endlessocean.port.way." + way[k])), SoundEvents.ENDER_CHEST_OPEN);
    }

    // ---------------------------------------------------------------- what stands about on deck

    /** Animals, Echoes, boats and things lying on deck: whatever is loose. People are asked to leave, monsters are nobody's, and what hangs on the walls belongs to the blocks. */
    private static List<Entity> loose(ServerLevel l, ServerSubLevel s) {
        var b = s.boundingBox(); return l.getEntities((Entity) null, new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).inflate(1, 3, 1), e -> !(e instanceof net.minecraft.world.entity.player.Player) && !(e instanceof Projectile) && !(e instanceof ExperienceOrb) && !(e instanceof com.raftime.endlessocean.entity.FloatingEntity) && e.isAlive() && !e.isPassenger() && e.getPassengers().stream().noneMatch(q -> q instanceof net.minecraft.world.entity.player.Player)
                && (!(e instanceof Enemy) || e.hasCustomName() || e instanceof Mob m && m.isPersistenceRequired()) && Ships.containing(l, e.blockPosition()) == null && Ships.under(e) == s);
    }
    private static void settle(Entity e, ServerLevel to, Vec3 w, float turn) {
        if (e instanceof Leashable q && q.isLeashed()) q.dropLeash(true, true);
        e.setDeltaMovement(Vec3.ZERO); e.fallDistance = 0; e.teleportTo(to, w.x, w.y, w.z, Set.of(), e.getYRot() + turn, e.getXRot()); e.hurtMarked = true;
    }
    /** Dry standing room beside a bench. */
    private static Vec3 shore(ServerLevel l, BlockPos bench, int i) {
        List<BlockPos> out = new ArrayList<>(); for (BlockPos p : BlockPos.betweenClosed(bench.offset(-4, -2, -4), bench.offset(4, 2, 4))) if (ShipSpots.standable(l, p) && l.getFluidState(p.below()).isEmpty()) out.add(p.immutable());
        out.sort(Comparator.comparingDouble(p -> p.distSqr(bench))); return out.isEmpty() ? bench.getBottomCenter().add(0, 1, 0) : out.get(i % Math.min(out.size(), 24)).getBottomCenter().add(0, 0.05, 0);
    }

    // ---------------------------------------------------------------- moving, storing, launching

    private static void shut(ServerLevel l, Vessel v) { for (ServerPlayer q : l.players()) if (q.containerMenu != q.inventoryMenu && q.position().distanceTo(v.at) < v.look.span() + 40) q.closeContainer(); }

    /** The same ship in another place: nothing is copied, so nothing can be lost. */
    private static void move(ServerLevel l, Vessel v, ServerSubLevel s, Vec3 to, double yaw) {
        shut(l, v); List<Entity> with = loose(l, s); List<Vec3> spots = new ArrayList<>(); for (Entity e : with) spots.add(Ships.toLocal(s.logicalPose(), e.position())); double before = v.yaw;
        Shipyard.moor(l, v, s, to, v.look.depth(l), yaw); float turn = (float) -Math.toDegrees(v.yaw - before);
        LOG.info("[Port] moved {} to {} with {} creatures and loose things", v.id, to, with.size());
        for (int i = 0; i < with.size(); i++) settle(with.get(i), l, Ships.toWorld(s.logicalPose(), spots.get(i)).add(0, 0.08, 0), turn);
    }

    /** False when she could not be written; she is where she was then. */
    private static boolean store(MinecraftServer s, ServerLevel l, Vessel v, ServerSubLevel sub, ServerLevel shoreIn, BlockPos bench) {
        shut(l, v); long began = System.nanoTime(); int hands = hands(v); for (var f : ON_STORE) f.accept(l, v);
        int n = 0; for (Entity e : loose(l, sub)) settle(e, shoreIn, shore(shoreIn, bench, n++), 0);
        Store.Entry e = null;
        try {
            v.motion.vx = v.motion.vy = v.motion.vz = v.motion.wx = v.motion.wy = v.motion.wz = 0; v.rudder = 0;
            CompoundTag body = new CompoundTag(); CompoundTag plot = SubLevelSerializer.toData(sub, List.of()).fullTag(); plot.remove("linear_velocity"); plot.remove("angular_velocity"); body.put("structure", plot);
            // pictures and frames stay with her place among the structures; this copy is for the day she is launched in another dimension
            ListTag hung = new ListTag(); var b = sub.getPlot().getBoundingBox(); for (Entity x : l.getEntities((Entity) null, new AABB(b.minX() - 1, b.minY() - 1, b.minZ() - 1, b.maxX() + 2, b.maxY() + 2, b.maxZ() + 2), x -> !(x instanceof net.minecraft.world.entity.player.Player) && !x.isPassenger())) { CompoundTag t = new CompoundTag(); if (x.save(t)) hung.add(t); } body.put("hung", hung);
            Vessel record = Vessel.load(v.save(l.registryAccess()), l.registryAccess()); e = new Store.Entry(record, l.dimension(), hands, shoreIn.dimension(), shore(shoreIn, bench, 0), new ArrayList<>()); e.trace(l.dimension(), v.at, v.look.span() + 24);
            Store.prepare(s, e, body); s.saveEverything(true, false, false); Store.commit(s, v.id);
        } catch (Exception x) { LOG.error("[Port] {} could not be stored", v.id, x); Store.discard(s, v.id); for (var f : ON_SUMMON) f.accept(l, v); return false; }
        STORED.put(v.id, e); takeOut(l, v, sub); Fleet.of(l).drop(v.id); SubLevelContainer.getContainer(l).getHoldingChunkMap().saveAll(); LOG.info("[Port] stored {} ({} blocks) in {} ms", v.id, v.look.blocks(), (System.nanoTime() - began) / 1000000); return true;
    }

    /** Null when she could not be brought back; she is still stored then. */
    private static Vessel launch(MinecraftServer s, Store.Entry e, ServerLevel l, Vec3 to, double yaw) throws IOException {
        long began = System.nanoTime(); UUID id = e.ship.id; CompoundTag body = Store.blocks(s, id), plot = body.getCompound("structure"), blocks = plot.getCompound("plot"); ServerSubLevelContainer c = SubLevelContainer.getContainer(l);
        if (c.getSubLevel(id) != null) { LOG.error("[Port] {} is stored and yet there", id); purge(l, e); }
        // from now on a leftover may also lie here
        e.trace(l.dimension(), to, e.ship.look.span() + 24); Store.prepare(s, e, body.copy()); Store.commit(s, id);
        Vessel v = Vessel.load(e.ship.save(l.registryAccess()), l.registryAccess()); int px = blocks.getInt("plot_x"), pz = blocks.getInt("plot_z"); boolean home = l.dimension() == e.home && c.getSubLevel(px, pz) == null;
        if (!home) { int[] free = free(c); ServerLevel was = s.getLevel(e.home); if (free == null || was == null || !restack(blocks, was.getMinSection() - l.getMinSection(), l.getSectionsCount())) return null; int size = 16 << blocks.getInt("log_size"), dx = (free[0] - px) * size, dz = (free[1] - pz) * size; shift(body, dx, dz); v.move(dx, dz); }
        Pose3d pose = SableNBTUtils.readPose3d(plot.getCompound("pose")); pose.position().set(to.x, to.y + 4, to.z); plot.put("pose", SableNBTUtils.writePose3d(pose));
        ServerSubLevel sub = SubLevelSerializer.fullyLoad(l, SubLevelSerializer.fromData(plot)); if (sub == null) return null;
        Fleet.of(l).put(v); Ships.invalidate(sub); if (!v.name.isEmpty()) sub.setName(v.name); v.emptyTicks = 61; Shipyard.moor(l, v, sub, to, v.look.depth(l), yaw);
        if (!home) for (Tag t : body.getList("hung", Tag.TAG_COMPOUND)) EntityType.create((CompoundTag) t, l).ifPresent(l::addFreshEntity);
        s.saveEverything(true, false, false); GlobalSavedSubLevelPointer at = sub.getLastSerializationPointer(); SubLevelData back = at == null ? null : c.getHoldingChunkMap().getStorage().attemptLoadSubLevel(at.chunkPos(), at.local());
        try { if (back == null || !back.uuid().equals(id)) throw new IOException("Sable did not save her"); Store.release(s, id); }
        catch (IOException x) { LOG.error("[Port] {} stays stored", id, x); takeOut(l, v, sub); Fleet.of(l).drop(id); return null; }
        STORED.remove(id); for (var f : ON_SUMMON) f.accept(l, v); LOG.info("[Port] launched {} at {} in {} ms", id, to, (System.nanoTime() - began) / 1000000); return v;
    }
    private static int[] free(ServerSubLevelContainer c) { int side = 1 << SubLevelContainer.DEFAULT_LOG_SIZE_LENGTH; for (int i = 0; i < side * side; i++) { int x = i % side, z = i / side; if (!c.getOccupancy().get(c.getIndex(x, z)) && c.getSubLevel(x, z) == null) return new int[]{x, z}; } return null; }

    /** Sable numbers the layers of blocks from the bottom of the dimension, and the Nether begins higher than the overworld. False when a mast would stick out at the top. */
    private static boolean restack(CompoundTag plot, int by, int most) {
        if (by == 0) return true; CompoundTag chunks = plot.getCompound("chunks");
        for (String k : chunks.getAllKeys()) { CompoundTag c = chunks.getCompound(k), old = c.getCompound("sections"), now = new CompoundTag(); for (String q : old.getAllKeys()) { int y = Integer.parseInt(q) + by; if (y < 0 || y >= most) return false; now.put(String.valueOf(y), old.get(q)); } c.put("sections", now); c.remove("heightmaps"); }
        return true;
    }

    /** Moves everything in a stored ship that says where it is, by whole places. */
    private static void shift(CompoundTag body, int dx, int dz) {
        CompoundTag structure = body.getCompound("structure"), plot = structure.getCompound("plot"), chunks = plot.getCompound("chunks"); int size = 16 << plot.getInt("log_size"); plot.putInt("plot_x", plot.getInt("plot_x") + dx / size); plot.putInt("plot_z", plot.getInt("plot_z") + dz / size);
        for (String k : chunks.getAllKeys()) for (String list : new String[]{"block_entities", "block_ticks", "fluid_ticks"}) for (Tag t : chunks.getCompound(k).getList(list, Tag.TAG_COMPOUND)) { CompoundTag q = (CompoundTag) t; q.putInt("x", q.getInt("x") + dx); q.putInt("z", q.getInt("z") + dz); }
        Pose3d pose = SableNBTUtils.readPose3d(structure.getCompound("pose")); pose.rotationPoint().add(dx, 0, dz); structure.put("pose", SableNBTUtils.writePose3d(pose));
        for (Tag t : body.getList("hung", Tag.TAG_COMPOUND)) { CompoundTag q = (CompoundTag) t; ListTag at = q.getList("Pos", Tag.TAG_DOUBLE); if (at.size() == 3) { at.set(0, DoubleTag.valueOf(at.getDouble(0) + dx)); at.set(2, DoubleTag.valueOf(at.getDouble(2) + dz)); } if (q.contains("TileX")) { q.putInt("TileX", q.getInt("TileX") + dx); q.putInt("TileZ", q.getInt("TileZ") + dz); } }
    }

    // ---------------------------------------------------------------- people who left the game aboard

    /** Somebody comes back who logged out on a ship that has been stored since: they stand by the bench. */
    public static void welcome(ServerPlayer p) {
        for (Store.Entry e : STORED.values()) if (e.ship.lastLocal.containsKey(p.getUUID())) {
            ServerLevel l = p.server.getLevel(e.shoreIn); if (l == null || p.serverLevel().dimension() != e.home) continue; e.ship.lastLocal.remove(p.getUUID());
            ((dev.ryanhcode.sable.mixinterface.player_freezing.PlayerFreezeExtension) p).sable$freezeTo(null, null); p.teleportTo(l, e.shore.x, e.shore.y, e.shore.z, p.getYRot(), 0); p.fallDistance = 0; p.displayClientMessage(say("ashore", Fleet.title(e.ship)), false); return;
        }
    }
}
