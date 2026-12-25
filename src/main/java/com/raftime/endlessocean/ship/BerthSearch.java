package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.ocean.Ocean;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.util.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.phys.*;

import java.util.*;

/**
 * Looks for the nearest place at sea where a ship can lie: her own outline and ten blocks around it, from two blocks under her
 * keel to two above her mast, hold nothing but water and air. Goes outward from a point, a little every tick. Chunks are asked
 * for and waited for, never forced. The chart of islands is asked first, so that no land is loaded in vain.
 */
public final class BerthSearch {
    public static final int CLEAR = 10, UNDER = 2; private static final int GRID = 4, TURNS = 24, AHEAD = 150, FAR = 300, AT_ONCE = 24, FURTHER = 128;
    private static final TicketType<ChunkPos> LOOK = TicketType.create("endlessocean_berth", Comparator.comparingLong(ChunkPos::toLong), 200);

    private final ServerLevel l; private final double fx, fz, half, across; private final int low, sea, high, reach; private final UUID self; private final double[] isles; private final boolean hot;
    private final Long2ObjectOpenHashMap<long[]> known = new Long2ObjectOpenHashMap<>(); private final Long2LongOpenHashMap asked = new Long2LongOpenHashMap();
    private int ring, on; private long now; private boolean missing;
    // ---- the answer
    /** Middle of the berth at the height of the sea, and the heading of the bow. Null while looking, or when there is none. */
    public Vec3 at; public double yaw, ahead; public boolean done;
    private Vec3 second; private double secondYaw, secondAhead = -1, secondRing;

    public BerthSearch(ServerLevel l, Vec3 from, Look look, UUID self, int reach) {
        this.l = l; fx = from.x; fz = from.z; half = look.length() / 2; across = look.beam() / 2; hot = Ocean.hot(l); sea = Ocean.seaLevel(l); this.self = self; this.reach = reach;
        double keel = Ocean.rest(l) - look.depth(l); low = Mth.floor(keel - UNDER); high = Math.min(l.getMaxBuildHeight() - 1, Mth.ceil(keel + look.height() + 2)); isles = Ocean.chart(l, (int) fx, (int) fz, reach + 700);
    }
    /** How far out it is looking now, in blocks. */
    public int out() { return ring * GRID; }

    /** Works for about this long. True when it has finished; at is null then if there is no berth. */
    public boolean tick(long nanos) {
        long until = System.nanoTime() + nanos; now = l.getGameTime(); if (asked.size() > 0) asked.values().removeIf(t -> now - t > 160);
        while (!done && System.nanoTime() < until) {
            if (ring * GRID > reach || second != null && ring * GRID > secondRing + FURTHER) { at = second; yaw = secondYaw; ahead = secondAhead; done = true; break; }
            int n = Math.max(1, ring * 6); if (on >= n) { ring++; on = 0; continue; }
            Vec3 c = spot(ring, on, n); missing = false;
            if (!consider(c) && missing) { coming(); return false; }
            on++;
        }
        return done;
    }
    private Vec3 spot(int r, int i, int n) { double a = Math.PI * 2 * i / n + r * 0.7; return new Vec3(Math.floor(fx + Math.cos(a) * r * GRID) + 0.5, sea, Math.floor(fz + Math.sin(a) * r * GRID) + 0.5); }
    /** Asks early for what the next places will need. */
    private void coming() { int r = ring, i = on; for (int k = 0; k < 60 && asked.size() < AT_ONCE && r * GRID <= reach; k++) { int n = Math.max(1, r * 6); if (i >= n) { r++; i = 0; continue; } Vec3 c = spot(r, i++, n); if (!land(c)) chunk(Mth.floor(c.x) >> 4, Mth.floor(c.z) >> 4, true); } }

    /** The inner part of every island is taken for land without a look. */
    private boolean land(Vec3 c) { for (int i = 0; i + 2 < isles.length; i += 3) if (Math.hypot(isles[i] - c.x, isles[i + 1] - c.z) < isles[i + 2] * 0.6) return true; return false; }

    private boolean consider(Vec3 c) {
        if (land(c) || !free(c.x, c.z, true)) return false;
        // whichever way she lies, this much around the middle has to be clear
        double r = Math.min(half, across) + CLEAR; for (int k = 0; k < 12; k++) if (!free(c.x + Math.sin(k * Math.PI / 6) * r, c.z + Math.cos(k * Math.PI / 6) * r, true) && !missing) return false;
        if (missing) return false; double[][] ways = headings(c);
        for (double[] w : ways) {
            if (w[1] < AHEAD && second != null && w[1] <= secondAhead) continue;
            if (!fits(c, w[0])) { if (missing) return false; continue; }
            if (w[1] >= AHEAD) { at = c; yaw = w[0]; ahead = w[1]; return done = true; }
            if (w[1] > secondAhead) { if (second == null) secondRing = ring * GRID; second = c; secondYaw = w[0]; secondAhead = w[1]; }
        }
        return false;
    }

    /** Headings from a place with the free water ahead of each, the best first: a long way open, and away from the shore. */
    private double[][] headings(Vec3 c) {
        double ox = c.x - fx, oz = c.z - fz, near = Double.MAX_VALUE; for (int i = 0; i + 2 < isles.length; i += 3) { double d = Math.hypot(isles[i] - c.x, isles[i + 1] - c.z) - isles[i + 2]; if (d < near && d < 300) { near = d; ox = c.x - isles[i]; oz = c.z - isles[i + 1]; } }
        double m = Math.max(1e-6, Math.hypot(ox, oz)); double[][] out = new double[TURNS][];
        for (int k = 0; k < TURNS; k++) { double h = k * Math.PI * 2 / TURNS, ux = Math.sin(h), uz = Math.cos(h), free = open(c, ux, uz); out[k] = new double[]{h, free, free / FAR + 0.3 * (ux * ox + uz * oz) / m}; }
        Arrays.sort(out, Comparator.comparingDouble(q -> -q[2])); return out;
    }
    /** Free water ahead of the bow, in three lanes, over what is loaded and what the chart shows. */
    private double open(Vec3 c, double ux, double uz) {
        double free = FAR, wide = across + 3;
        for (int i = 0; i + 2 < isles.length; i += 3) { double dx = isles[i] - c.x, dz = isles[i + 1] - c.z, along = dx * ux + dz * uz, off = Math.abs(dx * uz - dz * ux), r = isles[i + 2] * 0.85 + wide; if (along > 0 && off < r) free = Math.min(free, Math.max(0, along - Math.sqrt(r * r - off * off) - half)); }
        for (int lane = -1; lane <= 1; lane++) for (double d = half; d < half + free; d += 3) { double x = c.x + ux * d + uz * lane * wide, z = c.z + uz * d - ux * lane * wide; if (!free(x, z, false)) { free = d - half; break; } }
        for (AABB b : others()) { AABB q = b.inflate(wide, 1000, wide); Vec3 a = new Vec3(c.x + ux * half, sea, c.z + uz * half); var hit = q.contains(a) ? Optional.of(a) : q.clip(a, a.add(ux * free, 0, uz * free)); if (hit.isPresent()) free = Math.min(free, hit.get().distanceTo(a)); }
        return free;
    }

    /** Her outline and the room around it, turned this way. */
    private boolean fits(Vec3 c, double h) {
        double ux = Math.sin(h), uz = Math.cos(h), a = half + CLEAR, b = across + CLEAR;
        for (AABB o : others()) if (touches(c, ux, uz, a, b, o)) return false;
        for (Entity e : l.getEntities((Entity) null, new AABB(c.x - a, low, c.z - a, c.x + a, high, c.z + a), e -> (e instanceof Player p && !p.isSpectator() || e instanceof net.minecraft.world.entity.vehicle.VehicleEntity) && Ships.under(e) == null)) { double x = e.getX() - c.x, z = e.getZ() - c.z; if (Math.abs(x * ux + z * uz) < half + 2 && Math.abs(x * uz - z * ux) < across + 2) return false; }
        for (double p = -a; p <= a + 5; p += 5) for (double q = -b; q <= b + 5; q += 5) if (!at(c, ux, uz, Math.min(a, p), Math.min(b, q)) && !missing) return false;
        if (missing) return false;
        for (double p = -a; p <= a; p += 0.7) for (double q = -b; q <= b; q += 0.7) if (!at(c, ux, uz, p, q)) return false;
        return true;
    }
    private boolean at(Vec3 c, double ux, double uz, double p, double q) { return free(c.x + ux * p + uz * q, c.z + uz * p - ux * q, true); }
    /** Whether a level box overlaps the turned outline: they are apart when one of four lines parts them. */
    private static boolean touches(Vec3 c, double ux, double uz, double a, double b, AABB o) {
        double hx = o.getXsize() / 2, hz = o.getZsize() / 2, dx = (o.minX + o.maxX) / 2 - c.x, dz = (o.minZ + o.maxZ) / 2 - c.z, ax = Math.abs(ux), az = Math.abs(uz);
        return Math.abs(dx) < hx + a * ax + b * az && Math.abs(dz) < hz + a * az + b * ax && Math.abs(dx * ux + dz * uz) < a + hx * ax + hz * az && Math.abs(dx * uz - dz * ux) < b + hx * az + hz * ax;
    }
    private List<AABB> others; private long othersAt = -1;
    /** Every other ship and structure, also those that are not loaded. */
    private List<AABB> others() {
        if (othersAt == now && others != null) return others; othersAt = now; others = new ArrayList<>(); Set<UUID> seen = new HashSet<>();
        for (SubLevel s : SubLevelContainer.getContainer(l).getAllSubLevels()) { seen.add(s.getUniqueId()); if (s.getUniqueId().equals(self) || s.isRemoved()) continue; var b = s.boundingBox(); others.add(new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())); }
        for (Vessel v : Fleet.of(l).all()) if (!v.id.equals(self) && !seen.contains(v.id)) { double r = v.look.span() + 2; others.add(new AABB(v.at.x - r, v.at.y - 5, v.at.z - r, v.at.x + r, v.at.y + 20, v.at.z + r)); }
        return others;
    }

    /** One column. need: ask for its chunk when it is not there; otherwise the unknown counts as free. */
    private boolean free(double x, double z, boolean need) {
        int bx = Mth.floor(x), bz = Mth.floor(z); long[] c = chunk(bx >> 4, bz >> 4, need); if (c == null) { missing |= need; return !need; }
        int i = (bx & 15) << 4 | bz & 15; return (c[i >> 6] >>> i & 1) != 0;
    }
    private long[] chunk(int cx, int cz, boolean ask) {
        long k = ChunkPos.asLong(cx, cz); long[] c = known.get(k); if (c != null) return c;
        LevelChunk q = l.getChunkSource().getChunkNow(cx, cz); if (q != null) { known.put(k, c = scan(q)); asked.remove(k); return c; }
        if (ask && !asked.containsKey(k)) { ChunkPos p = new ChunkPos(cx, cz); l.getChunkSource().addRegionTicket(LOOK, p, 0, p); asked.put(k, now); } return null;
    }
    private long[] scan(LevelChunk c) {
        long[] out = new long[4];
        for (int i = 0; i < 256; i++) { boolean ok = true; for (int y = sea - 1; y >= low && ok; y--) ok = wet(c, i >> 4, y, i & 15); for (int y = sea; y <= high && ok; y++) ok = clear(c, i >> 4, y, i & 15); if (ok) out[i >> 6] |= 1L << i; }
        return out;
    }
    private static BlockState state(LevelChunk c, int x, int y, int z) { if (c.isOutsideBuildHeight(y)) return net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState(); LevelChunkSection s = c.getSection(c.getSectionIndex(y)); return s.hasOnlyAir() ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : s.getBlockState(x, y & 15, z); }
    private boolean wet(LevelChunk c, int x, int y, int z) { BlockState s = state(c, x, y, z); return s.getBlock() instanceof LiquidBlock && s.getFluidState().is(Ocean.fluid(l)); }
    private static boolean clear(LevelChunk c, int x, int y, int z) { return state(c, x, y, z).isAir(); }

    /** Looks at the place found once more, with nothing remembered: somebody may have built or moored there meanwhile. */
    public boolean still() { if (at == null) return false; known.clear(); others = null; now = l.getGameTime(); missing = false; return fits(at, yaw); }
    /** Keeps the chunks of the place found for ten more seconds. */
    void hold() { int r = Mth.ceil((Math.hypot(half, across) + CLEAR) / 16) ; ChunkPos c = new ChunkPos(BlockPos.containing(at)); for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) { ChunkPos p = new ChunkPos(c.x + x, c.z + z); l.getChunkSource().addRegionTicket(LOOK, p, 1, p); } }
}
