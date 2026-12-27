package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.Reg;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Every vessel of one dimension, saved with it. The only place that knows which structures are ships. */
public final class Fleet extends SavedData {
    public static final SubLevelLoadingTicketType<Unit> TICKET = SubLevelLoadingTicketType.create(ResourceLocation.fromNamespaceAndPath("endlessocean", "crew_ship"), Unit.CODEC);
    private static final Map<ResourceKey<Level>, Fleet> OPEN = new HashMap<>();
    private final Map<UUID, Vessel> ships = new LinkedHashMap<>();

    /** Loads this class early: Sable reads saved loading tickets before any event reaches us. */
    public static void init() {}
    public static void clear() { OPEN.clear(); }

    public static Fleet of(ServerLevel l) { return OPEN.computeIfAbsent(l.dimension(), k -> l.getDataStorage().computeIfAbsent(new Factory<>(Fleet::new, Fleet::load, null), "endlessocean_fleet")); }
    /** False while the server is still opening its worlds, when Sable already restores structures but nothing can be looked up. */
    static boolean ready(ServerLevel l) { return l.getServer().overworld() != null && l.getServer().isSameThread(); }

    public Collection<Vessel> all() { return Collections.unmodifiableCollection(ships.values()); }
    public Vessel get(UUID id) { return id == null ? null : ships.get(id); }
    public static Vessel of(SubLevel s) { return s == null || !(s.getLevel() instanceof ServerLevel l) || !ready(l) ? null : of(l).get(s.getUniqueId()); }
    /** The vessel a block belongs to, by its place in the structure's own blocks. */
    public static Vessel at(ServerLevel l, BlockPos p) { return of(Ships.containing(l, p)); }
    /** The vessel an entity stands on, rides, or hangs over. */
    public static Vessel under(Entity e) { return e.level().isClientSide ? null : of(Ships.under(e)); }
    /** Loaded vessels whose middle lies within reach of a point, nearest first. */
    public List<Vessel> near(ServerLevel l, Vec3 p, double reach) {
        List<Vessel> out = new ArrayList<>(); for (Vessel v : ships.values()) if (v.at.distanceToSqr(p) < reach * reach && v.loaded(l)) out.add(v);
        out.sort(Comparator.comparingDouble(v -> v.at.distanceToSqr(p))); return out;
    }
    /** A ship by its id in any dimension, or null. */
    public static Vessel find(net.minecraft.server.MinecraftServer s, UUID id) { for (ServerLevel l : s.getAllLevels()) { Vessel v = of(l).get(id); if (v != null) return v; } return null; }
    public static ServerLevel where(net.minecraft.server.MinecraftServer s, UUID id) { for (ServerLevel l : s.getAllLevels()) if (of(l).get(id) != null) return l; return null; }
    void put(Vessel v) { ships.put(v.id, v); setDirty(); }
    void drop(UUID id) { if (ships.remove(id) != null) setDirty(); }
    public List<Vessel> loaded(ServerLevel l) { List<Vessel> out = new ArrayList<>(); for (Vessel v : ships.values()) if (v.loaded(l)) out.add(v); return out; }
    /** Ships of a player or their team, wherever they lie. */
    public List<Vessel> ownedBy(UUID player) { List<Vessel> out = new ArrayList<>(); for (Vessel v : ships.values()) if (v.kind == Vessel.Kind.CREWED && Teams.allied(v.owner, player)) out.add(v); return out; }

    public Vessel add(ServerLevel l, ServerSubLevel s, Vessel.Kind kind, BlockPos core) {
        Vessel v = new Vessel(s.getUniqueId(), kind, core); if (core != null) v.readFacing(l.getBlockState(core));
        var p = s.logicalPose().position(); v.at = new Vec3(p.x, p.y, p.z); v.yaw = v.heading(s); ships.put(v.id, v); setDirty(); return v;
    }
    /** Ends a vessel's record. Its blocks are left as they are. */
    public void close(ServerLevel l, Vessel v) {
        ServerSubLevel s = v.sub(l); if (s != null) release(l, v, s);
        ships.remove(v.id); if (s != null) Ships.invalidate(s); setDirty();
    }

    // ---------------------------------------------------------------- ticking

    public void tick(ServerLevel l) {
        if (ships.isEmpty()) return;
        long began = System.nanoTime();
        for (Vessel v : ships.values()) v.crew.clear();
        for (ServerPlayer p : l.players()) if (p.isAlive() && !p.isSpectator()) { Vessel v = get(idOf(Ships.under(p))); if (v != null) v.crew.add(p); }
        for (Vessel v : List.copyOf(ships.values())) {
            ServerSubLevel s = v.sub(l);
            if (s == null) { v.ticketed = false; v.stirred = false; v.motion.forget(); continue; }
            var c = s.logicalPose().position(); v.at = new Vec3(c.x, c.y, c.z); v.yaw = v.heading(s);
            if (v.crew.isEmpty()) v.emptyTicks++; else v.emptyTicks = 0;
            keepLoaded(l, v, s); if (v.building) continue;
            ShipStructure.tick(l, v, s);
            if ((l.getGameTime() + v.id.hashCode()) % 20 == 0) { var b = s.boundingBox(); int n = l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY() + 2, b.maxZ()), e -> !(e instanceof net.minecraft.world.entity.player.Player) && (Ships.under(e) == s || !l.isPositionEntityTicking(e.blockPosition()))).size();
                // one that stands still does not know its deck, nor for a moment after it wakes, so they count for five seconds more
                if (n > 0) { v.riders = n; v.unseen = 0; } else if (++v.unseen > 5) v.riders = 0; }
            ShipPhysics.lookout(l, v, s);
            Flooding.tick(l, v, s);
            if (ships.get(v.id) != v) continue; // settled on the seabed just now
            ShipControl.tick(l, v, s);
            if (l.getGameTime() % 200 == 0) ShipDurability.refresh(l, v);
            if ((l.getGameTime() + v.id.hashCode()) % 200 == 0 && v.kind == Vessel.Kind.CREWED && v.lookOf != Ships.profile(s)) { v.lookOf = Ships.profile(s); v.look = Look.of(l, v, s); }
            if (l.getGameTime() % 1200 == 0) v.grudges.values().removeIf(t -> t < l.getGameTime());
        }
        setDirty(); spent(System.nanoTime() - began);
    }
    /** Milliseconds per tick that ships cost by themselves, averaged over a few seconds. Sable's own share is not in it. */
    public static double cost; private static long sum; private static int ticks;
    static void spent(long nanos) { sum += nanos; since += nanos; }
    private static long since;
    /** Milliseconds since the last call, for measurements. */
    public static double spentSoFar() { double ms = since / 1e6; since = 0; return ms; }
    public static void tally() { if (++ticks >= 40) { cost = sum / 1e6 / ticks; sum = 0; ticks = 0; } }
    private static UUID idOf(SubLevel s) { return s == null ? null : s.getUniqueId(); }

    /** A ship under people's feet must not be put away because one end of it reaches into a chunk nobody sees. */
    private static void keepLoaded(ServerLevel l, Vessel v, ServerSubLevel s) {
        boolean want = v.emptyTicks < 100;
        if (want && !v.ticketed) { SubLevelContainer.getContainer(l).addForceLoadTicket(s, TICKET, Unit.INSTANCE); v.ticketed = true; }
        else if (!want && v.ticketed) release(l, v, s);
    }
    static void release(ServerLevel l, Vessel v, ServerSubLevel s) { SubLevelContainer.getContainer(l).removeForceLoadTicket(s, TICKET, Unit.INSTANCE); v.ticketed = false; }

    /** Loading tickets must not outlive the session: a saved one makes Sable reload the ship while the server unloads it. */
    public void letGo(ServerLevel l) { for (Vessel v : ships.values()) { ServerSubLevel s = v.sub(l); if (s != null) release(l, v, s); } setDirty(); }

    // ---------------------------------------------------------------- names

    public static boolean rename(ServerLevel l, Vessel v, String name) {
        ServerSubLevel s = v.sub(l); if (s == null || v.core == null) return false;
        v.name = name.substring(0, Math.min(32, name.length())); of(l).setDirty(); s.setName(v.name);
        if (l.getBlockEntity(v.core) instanceof com.raftime.endlessocean.block.RaftCoreBlockEntity be) { be.name = v.name; be.sync(); }
        l.playSound(null, BlockPos.containing(Ships.worldCenter(l, v.core)), Reg.SOUND_HAMMER.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
        return true;
    }
    public static Component title(Vessel v) {
        if (!v.name.isEmpty()) return Component.literal(v.name);
        return switch (v.kind) { case GHOST -> Component.translatable("endlessocean.ship.ghost"); case DERELICT -> Component.translatable("endlessocean.ship.derelict"); default -> Component.translatable("endlessocean.ship.unnamed", v.ownerName); };
    }

    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider p) { ListTag a = new ListTag(); for (Vessel v : ships.values()) a.add(v.save(p)); t.put("ships", a); return t; }
    static Fleet load(CompoundTag t, HolderLookup.Provider p) { Fleet f = new Fleet(); for (Tag x : t.getList("ships", Tag.TAG_COMPOUND)) { Vessel v = Vessel.load((CompoundTag) x, p); f.ships.put(v.id, v); } return f; }
}
