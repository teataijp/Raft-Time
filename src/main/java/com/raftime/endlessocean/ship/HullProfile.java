package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.block.CollectionNetBlock;
import com.raftime.endlessocean.block.RudderBlock;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.SubLevel;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.PriorityQueue;

/**
 * Per-column summary of a ship. It answers "would the sea be inside the hull at this local point?" by finding the level
 * at which outside water spills over the rim of each column. Rebuilt only after blocks change.
 */
public final class HullProfile {
    public static final HullProfile EMPTY = new HullProfile(0, 0, 0, 0);
    public final int minX, minZ, sizeX, sizeZ;
    /** Lowest block bottom, highest block top and spill level in local coordinates. */
    public final float[] bottom, top, rim;
    /** Top of the solid blocks that rise unbroken from the underside. Between this and the rim lies the hold. */
    public final float[] floor;
    /** Room in the hold, in blocks, and how high water stands in it right now (NaN when dry). */
    public double hold; public float flood = Float.NaN;
    public int blocks;
    public double minY = Double.MAX_VALUE;

    private HullProfile(int minX, int minZ, int sizeX, int sizeZ) {
        this.minX = minX; this.minZ = minZ; this.sizeX = sizeX; this.sizeZ = sizeZ;
        bottom = new float[sizeX * sizeZ]; top = new float[sizeX * sizeZ]; rim = new float[sizeX * sizeZ]; floor = new float[sizeX * sizeZ];
    }

    /** The blocks of a ship, read once: 0 air, 1 passable, 2 solid but too thin to begin a hull with, 3 solid. Comparing many shapes of the same hull costs little after that. */
    public static final class Scan {
        private final int x0, y0, z0, sx, sy, sz; private final byte[] kind; private final boolean empty;
        public Scan(SubLevel sub) {
            BoundingBox3ic b = sub.getPlot().getBoundingBox(); boolean none = b == null || b.maxX() < b.minX(); x0 = none ? 0 : b.minX(); y0 = none ? 0 : b.minY(); z0 = none ? 0 : b.minZ();
            sx = none ? 0 : b.maxX() - x0 + 1; sy = none ? 0 : b.maxY() - y0 + 1; sz = none ? 0 : b.maxZ() - z0 + 1; empty = none || (long) sx * sz > 1_000_000L || (long) sx * sy * sz > 200_000_000L; kind = new byte[empty ? 0 : sx * sy * sz]; if (empty) return;
            Level level = sub.getLevel(); BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(); int i = 0;
            for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) for (int y = 0; y < sy; y++, i++) {
                BlockState s = level.getBlockState(m.set(x0 + x, y0 + y, z0 + z)); if (s.isAir()) continue;
                // something thin hanging over the side (a net, a fence, a rudder) is not a hull and leaves the sea alone
                kind[i] = (byte) (!s.blocksMotion() || s.getBlock() instanceof CollectionNetBlock ? 1 : fills(s, level, m) ? 3 : 2);
            }
        }
        /** plugs are holes that count as closed: the shape of the hold as it was built, whatever has been shot out of it. */
        public HullProfile with(LongSet plugs) {
            if (empty) return EMPTY;
            HullProfile p = new HullProfile(x0, z0, sx, sz); BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(); boolean any = !plugs.isEmpty(); int k = 0;
            for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
                int i = x * sz + z; p.bottom[i] = Float.MAX_VALUE; p.top[i] = -Float.MAX_VALUE; float wall = -Float.MAX_VALUE; boolean open = false;
                for (int y = y0; y < y0 + sy; y++, k++) {
                    int s = kind[k]; boolean begun = p.bottom[i] != Float.MAX_VALUE;
                    if (any && plugs.contains(m.set(x0 + x, y, z0 + z).asLong())) s = 4; else if (s != 0) p.blocks++;
                    if (s < 2) { open |= begun; continue; }
                    if (s == 2 && !begun) continue;
                    if (!begun) { p.bottom[i] = y; p.minY = Math.min(p.minY, y); }
                    p.top[i] = y + 1;
                    // the wall that keeps water out is the unbroken stack that starts at the hull bottom
                    if (!open) wall = y + 1;
                }
                p.rim[i] = p.floor[i] = wall;
            }
            p.spill();
            for (int i = 0; i < p.rim.length; i++) if (p.bottom[i] != Float.MAX_VALUE) p.hold += p.rim[i] - p.floor[i];
            return p;
        }
    }
    public static HullProfile build(SubLevel sub, LongSet plugs) { return new Scan(sub).with(plugs); }

    private static boolean fills(BlockState s, Level level, BlockPos p) {
        var shape = s.getCollisionShape(level, p);
        if (shape.isEmpty()) return false;
        var b = shape.bounds();
        return b.maxX - b.minX > 0.8 && b.maxZ - b.minZ > 0.8 && !(s.getBlock() instanceof RudderBlock);
    }

    /** Priority flood from the outside edge: every column ends up at the lowest rim water must cross to reach it. */
    private void spill() {
        boolean[] done = new boolean[rim.length];
        PriorityQueue<float[]> q = new PriorityQueue<>((u, v) -> Float.compare(u[0], v[0]));
        for (int x = 0; x < sizeX; x++) for (int z = 0; z < sizeZ; z++) {
            int i = x * sizeZ + z;
            if (x == 0 || z == 0 || x == sizeX - 1 || z == sizeZ - 1 || bottom[i] == Float.MAX_VALUE) { done[i] = true; q.add(new float[]{rim[i], x, z}); }
        }
        while (!q.isEmpty()) {
            float[] c = q.poll();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int x = (int) c[1] + d.getStepX(), z = (int) c[2] + d.getStepZ();
                if (x < 0 || z < 0 || x >= sizeX || z >= sizeZ) continue;
                int i = x * sizeZ + z;
                if (done[i]) continue;
                done[i] = true;
                rim[i] = Math.max(rim[i], c[0]);
                q.add(new float[]{rim[i], x, z});
            }
        }
    }

    private int index(double lx, double lz) {
        int x = (int) Math.floor(lx) - minX, z = (int) Math.floor(lz) - minZ;
        return x < 0 || z < 0 || x >= sizeX || z >= sizeZ ? -1 : x * sizeZ + z;
    }

    /** True when the ship keeps the sea out of this local point, given the sea height at that spot in local terms. */
    public boolean isDry(double lx, double ly, double lz, double localSurface) {
        int i = index(lx, lz);
        if (i < 0 || bottom[i] == Float.MAX_VALUE || ly < bottom[i]) return false;
        if (ly < flood && rim[i] > floor[i] && ly < rim[i]) return false; // NaN compares false: a dry hold
        if (localSurface <= rim[i]) return true;
        // under a roof: a sheltered cabin stays dry unless the sea stands over the whole column
        if (ly < top[i] - 1 && localSurface < top[i]) return true;
        // a thin film running over an open deck does not turn it into swimming water
        return ly >= rim[i] - 0.2 && localSurface - rim[i] < 0.9;
    }

    /** Highest solid block top in this column, or NaN where there is no ship. */
    public float topAt(double lx, double lz) { int i = index(lx, lz); return i < 0 || bottom[i] == Float.MAX_VALUE ? Float.NaN : top[i]; }
    public float bottomAt(double lx, double lz) { int i = index(lx, lz); return i < 0 || bottom[i] == Float.MAX_VALUE ? Float.NaN : bottom[i]; }

    public boolean covers(double lx, double lz) {
        int i = index(lx, lz);
        return i >= 0 && bottom[i] != Float.MAX_VALUE;
    }

    /** Height in the ship's own blocks to which this much water fills the hold. */
    public float levelFor(double volume) {
        if (hold <= 0 || volume <= 0.01) return Float.NaN;
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i = 0; i < rim.length; i++) if (bottom[i] != Float.MAX_VALUE && rim[i] > floor[i]) { lo = Math.min(lo, floor[i]); hi = Math.max(hi, rim[i]); }
        for (int n = 0; n < 18; n++) { double mid = (lo + hi) / 2; if (below(mid) < volume) lo = mid; else hi = mid; }
        return (float) hi;
    }
    /** Room in the hold below a height. */
    public double below(double y) { double v = 0; for (int i = 0; i < rim.length; i++) if (bottom[i] != Float.MAX_VALUE) v += Math.max(0, Math.min(y, rim[i]) - floor[i]); return v; }

    /** True between the floor and the rim of a column that has a hold. */
    public boolean inHold(double lx, double ly, double lz) { int i = index(lx, lz); return i >= 0 && bottom[i] != Float.MAX_VALUE && rim[i] > floor[i] && ly > floor[i] - 0.1 && ly < rim[i]; }
}
