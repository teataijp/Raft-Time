package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.block.RaftCoreBlock;
import dev.ryanhcode.sable.sublevel.*;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** One ship. The blocks live in Sable's structure of the same id; this is everything else worth remembering about it. */
public final class Vessel {
    /** Built by players, sailed by hostile Echoes, or an empty hull of an older version, cleared away by Salvage. */
    public enum Kind { CREWED, GHOST, DERELICT }

    public final UUID id; public final Kind kind;
    /** Where the raft core stands in the structure's own blocks. Null on derelicts, which have none. */
    public BlockPos core;
    /** Its arrow, remembered so that nothing has to look the block up. South on derelicts. */
    public Direction facing = Direction.SOUTH;
    public String name = "", ownerName = ""; public UUID owner;
    /** Last known place and bearing in the world, also while it is not loaded. */
    public Vec3 at = Vec3.ZERO; public double yaw;

    // ---- helm
    public double rudder; public boolean anchorDown, holding; public float anchorProgress;
    /** The iron on the seabed, the length of cable out, and the winch it hangs from. */
    public double ironX, ironZ, cable; /** Its length when the chain was last heard. */ double heard; public BlockPos winch;
    // ---- hull
    public final Long2FloatOpenHashMap damage = new Long2FloatOpenHashMap();
    /** Hull blocks that are missing and let the sea in. */
    public final LongOpenHashSet holes = new LongOpenHashSet();
    /** Graves of her people on deck: no part of the hull. See Graves. */
    public final LongOpenHashSet graves = new LongOpenHashSet();
    /** What the whole ship is fitted with; see Fittings. */
    net.minecraft.world.item.ItemStack fitting = net.minecraft.world.item.ItemStack.EMPTY;
    /** Upgrade papers aboard, by Upgrades.Kind. */
    final int[] papers = new int[Upgrades.Kind.values().length];
    /** How much more every block of her bears than on any other ship. */
    public float toughness = 1; EnemyYard.Plan plan; /** Still growing in the yard: nothing sails, floods or looks at her. */ public boolean building; EnemyYard.Posts posts; BlockPos postsAt;
    public double water, lost; public boolean sinking; public int sinkTicks;
    // ---- people
    public final Map<UUID, Vec3> lastLocal = new HashMap<>();
    /** Ships that have fired on this one, and until when it is held against them. */
    public final Map<UUID, Long> grudges = new HashMap<>();

    /** Size and picture, refreshed now and then while she is loaded. */
    public Look look = Look.NONE; HullProfile lookOf;
    /** When she last gave or took a blow in a fight, in game time. Not saved. */
    long foughtAt = Long.MIN_VALUE / 2;

    // ---- only while loaded
    public final Motion motion = new Motion(); Motion.Hull hull; HullProfile hullOf; final org.joml.Vector3d hullAt = new org.joml.Vector3d(); double hullMass;
    /** Share of the top speed the loaded world allows right now, whether the ground under the hull was alive at the last look, and creatures aboard. */
    public double edge = 1; /** With speed papers: the speed she would have without them, the most she may do now, the free way ahead, and how fast she slows. */ /** How far the living sea reaches ahead, how fast its end moves on in blocks a second, and the pace she has settled to. */ public double lead, rate = 12, steady = Motion.TOP; boolean endless; Vec3 leadAt = Vec3.ZERO; public double own = Motion.TOP, soft = 1e9, free; double slow, cap; /** Open water before her bow, and whether papers may pull there: 1 at sea, 0 with a shore under her bow. */ public double shore = 1e9, open = 1; boolean steered; public boolean aground; Vec3 came; int slips, stuck; boolean wasReady = true, lenient, fading; int riders, waiting;
    /** Creatures on her deck where the world does not live yet, and where on her they stand, see ShipPhysics.sleepers. */
    public final java.util.Map<net.minecraft.world.entity.LivingEntity, Vec3> asleep = new java.util.IdentityHashMap<>();
    boolean stirred; long steppedAt = -1, struckAt = -100, groundAt = -1000; int gave; /** What the last blow came at, in blocks a second, and how many blocks it broke. */ public double knock; public int knocked; public int struckTimes;
    /** Sable's own flat-water push of this tick, straight and turning, and how the body moved right after the last step. */
    double bx, by, bz, bwx, bwy, bwz; final org.joml.Vector3d after = new org.joml.Vector3d(), afterSpin = new org.joml.Vector3d();
    /** Pushes from outside since the last step. */
    final org.joml.Vector3d pushed = new org.joml.Vector3d(), spun = new org.joml.Vector3d();
    public final List<BlockPos> sails = new ArrayList<>(), rudders = new ArrayList<>(), winches = new ArrayList<>(), weapons = new ArrayList<>(), nets = new ArrayList<>(), chests = new ArrayList<>();
    boolean partsDirty = true; final LongOpenHashSet removed = new LongOpenHashSet(); boolean hullChanged = true;
    /** Living players aboard, refreshed every tick. */
    public final List<ServerPlayer> crew = new ArrayList<>(); /** Ticks under way since the last crate, and how many bring the next one. */ public int sailed, crateAt = -1; public int emptyTicks; boolean furled, ticketed;
    double releaseFrom; int releaseTicks = 1000; double power, awash, lastY; int still;
    public final com.raftime.endlessocean.session.StormDanger.Exposure storm = new com.raftime.endlessocean.session.StormDanger.Exposure();

    public Vessel(UUID id, Kind kind, BlockPos core) { this.id = id; this.kind = kind; this.core = core == null ? null : core.immutable(); }

    /** The moving structure, or null while it is not loaded. */
    public ServerSubLevel sub(ServerLevel l) { return Ships.byId(l, id) instanceof ServerSubLevel s && !s.isRemoved() ? s : null; }
    public boolean loaded(ServerLevel l) { return sub(l) != null; }

    /** A block that stands for the whole ship: its core, or on derelicts the middle of the hull. */
    public BlockPos heart(SubLevel s) { if (core != null) return core; var b = s.getPlot().getBoundingBox(); return new BlockPos((b.minX() + b.maxX()) / 2, b.minY(), (b.minZ() + b.maxZ()) / 2); }

    /** Compass heading as atan2(x, z) of the bow. Increasing values turn the bow to port (left). */
    public double heading(SubLevel s) { return ShipPhysics.heading(s.logicalPose(), facing); }
    /** Way through the water toward the bow, in blocks per second. */
    public double speed() { return motion.ahead; }
    /** Share of the hold that is full, 0 to 1. */
    public double flooded() { return hull == null || hull.hold <= 0 ? 0 : Math.min(1, water / hull.hold); }
    public double hold() { return hull == null ? 0 : hull.hold; }
    /** How far the sea stands above her rail, on average along it and over the last seconds. She ships water over the side from 0.1 on; negative while the rail is clear. */
    public double awash() { return awash; }
    public double mass() { return hull == null ? 0 : hull.mass; }
    /** Ship blocks by weight, as the speed table counts them. */
    public double size() { return hull == null ? 0 : hull.mass / Motion.BLOCK; }
    public double sailPower() { return power; }
    /** Her size and picture as they are now if she is loaded here, otherwise as last seen. */
    public Look look(ServerLevel l) { ServerSubLevel s = l == null ? null : sub(l); if (s != null && (look == Look.NONE || lookOf != Ships.profile(s) || (l.getGameTime() + id.hashCode()) % 5 == 0)) { lookOf = Ships.profile(s); look = Look.of(l, this, s); } return look; }
    public float worn(BlockPos p) { return damage.getOrDefault(p.asLong(), 0f); }

    void readFacing(BlockState s) { if (s.getBlock() instanceof RaftCoreBlock) facing = s.getValue(RaftCoreBlock.FACING); }

    /** Her blocks lie elsewhere now: everything that names one of them moves along. */
    void move(int dx, int dz) {
        if (core != null) core = core.offset(dx, 0, dz); if (winch != null) winch = winch.offset(dx, 0, dz);
        var old = new Long2FloatOpenHashMap(damage); damage.clear(); old.forEach((k, d) -> damage.put(BlockPos.offset(k, dx, 0, dz), (float) d)); long[] h = holes.toLongArray(); holes.clear(); for (long k : h) holes.add(BlockPos.offset(k, dx, 0, dz)); h = graves.toLongArray(); graves.clear(); for (long k : h) graves.add(BlockPos.offset(k, dx, 0, dz)); lastLocal.replaceAll((u, p) -> p.add(dx, 0, dz));
    }

    CompoundTag save(HolderLookup.Provider r) {
        CompoundTag t = new CompoundTag(); t.putUUID("id", id); t.putString("kind", kind.name()); if (core != null) t.putLong("core", core.asLong()); t.putInt("facing", facing.get3DDataValue());
        t.putString("name", name); if (owner != null) { t.putUUID("owner", owner); t.putString("ownerName", ownerName); }
        vec(t, "at", at); t.putDouble("yaw", yaw); t.putDouble("rudder", rudder); t.putBoolean("anchor", anchorDown); t.putBoolean("holding", holding); t.putFloat("progress", anchorProgress);
        t.putDouble("ironX", ironX); t.putDouble("ironZ", ironZ); t.putDouble("cable", cable); if (winch != null) t.putLong("winch", winch.asLong());
        vec(t, "way", new Vec3(motion.vx, motion.vy, motion.vz)); t.putDouble("spin", motion.wy);
        long[] k = damage.keySet().toLongArray(); int[] v = new int[k.length]; for (int i = 0; i < k.length; i++) v[i] = Float.floatToIntBits(damage.get(k[i]));
        t.putLongArray("damagePos", k); t.putIntArray("damageVal", v); t.putLongArray("holes", holes.toLongArray()); if (!graves.isEmpty()) t.putLongArray("graves", graves.toLongArray()); t.putDouble("water", water); t.putDouble("lost", lost); t.putBoolean("sinking", sinking); t.putInt("sinkTicks", sinkTicks); t.putInt("sailed", sailed); t.putInt("crateAt", crateAt);
        if (toughness != 1) t.putFloat("toughness", toughness);
        if (!fitting.isEmpty()) t.put("fitting", fitting.save(r));
        if (java.util.Arrays.stream(papers).anyMatch(n -> n > 0)) t.putIntArray("papers", papers.clone());
        if (look != Look.NONE) t.put("look", look.save());
        ListTag people = new ListTag(); lastLocal.forEach((u, p) -> { CompoundTag c = new CompoundTag(); c.putUUID("id", u); vec(c, "p", p); people.add(c); }); t.put("aboard", people);
        ListTag foes = new ListTag(); grudges.forEach((u, until) -> { CompoundTag c = new CompoundTag(); c.putUUID("id", u); c.putLong("until", until); foes.add(c); }); t.put("grudges", foes);
        return t;
    }

    static Vessel load(CompoundTag t, HolderLookup.Provider r) {
        Kind k; try { k = Kind.valueOf(t.getString("kind")); } catch (IllegalArgumentException e) { k = Kind.DERELICT; }
        Vessel s = new Vessel(t.getUUID("id"), k, t.contains("core") ? BlockPos.of(t.getLong("core")) : null); s.facing = Direction.from3DDataValue(t.getInt("facing"));
        s.name = t.getString("name"); if (t.hasUUID("owner")) { s.owner = t.getUUID("owner"); s.ownerName = t.getString("ownerName"); }
        s.at = vec(t, "at"); s.yaw = t.getDouble("yaw"); s.rudder = t.getDouble("rudder"); s.anchorDown = t.getBoolean("anchor"); s.holding = t.getBoolean("holding"); s.anchorProgress = t.getFloat("progress");
        s.ironX = t.getDouble("ironX"); s.ironZ = t.getDouble("ironZ"); s.cable = t.getDouble("cable"); if (t.contains("winch")) s.winch = BlockPos.of(t.getLong("winch"));
        Vec3 way = vec(t, "way"); s.motion.vx = way.x; s.motion.vy = way.y; s.motion.vz = way.z; s.motion.wy = t.getDouble("spin");
        long[] p = t.getLongArray("damagePos"); int[] v = t.getIntArray("damageVal"); for (int i = 0; i < Math.min(p.length, v.length); i++) s.damage.put(p[i], Float.intBitsToFloat(v[i]));
        for (long h : t.getLongArray("holes")) s.holes.add(h); for (long h : t.getLongArray("graves")) s.graves.add(h); s.water = t.getDouble("water"); s.lost = t.getDouble("lost"); s.sinking = t.getBoolean("sinking"); s.sinkTicks = t.getInt("sinkTicks"); s.sailed = t.getInt("sailed"); s.crateAt = t.contains("crateAt") ? t.getInt("crateAt") : -1;
        if (t.contains("toughness")) s.toughness = t.getFloat("toughness");
        if (t.contains("fitting")) s.fitting = net.minecraft.world.item.ItemStack.parseOptional(r, t.getCompound("fitting"));
        int[] w = t.getIntArray("papers"); for (int i = 0; i < Math.min(w.length, s.papers.length); i++) s.papers[i] = Math.max(0, w[i]); s.motion.quick = Upgrades.factor(s, Upgrades.Kind.SPEED);
        s.look = Look.load(t.getCompound("look"));
        for (Tag x : t.getList("aboard", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) x; s.lastLocal.put(c.getUUID("id"), vec(c, "p")); }
        for (Tag x : t.getList("grudges", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) x; s.grudges.put(c.getUUID("id"), c.getLong("until")); }
        return s;
    }
    private static void vec(CompoundTag t, String k, Vec3 v) { t.putDouble(k + "X", v.x); t.putDouble(k + "Y", v.y); t.putDouble(k + "Z", v.z); }
    private static Vec3 vec(CompoundTag t, String k) { return new Vec3(t.getDouble(k + "X"), t.getDouble(k + "Y"), t.getDouble(k + "Z")); }
}
