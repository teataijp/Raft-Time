package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.block.SailBlock;
import com.raftime.endlessocean.ocean.Ocean;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * What is worth knowing about a ship that is not here: a small picture from the side in map colours (bow to the right, top row
 * first, 0 is sky), her size, and how deep she lies in water and in lava (NaN where she would not float, or would burn).
 */
public record Look(int w, int h, byte[] px, int blocks, double length, double beam, double height, double water, double lava, int condition) {
    public static final Look NONE = new Look(0, 0, new byte[0], 0, 3, 3, 2, 0.5, Double.NaN, 100);
    private static final int WIDE = 64, HIGH = 40;

    public double depth(ServerLevel l) { return Ocean.hot(l) ? lava : water; }
    /** Half the way from one corner to the other: she fits into this circle whichever way she points. */
    public double span() { return Math.hypot(length, beam) / 2; }

    static Look of(ServerLevel l, Vessel v, ServerSubLevel s) {
        var b = s.getPlot().getBoundingBox(); if (b == null || b.maxX() < b.minX()) return NONE; HullProfile p = Ships.profile(s); Direction f = v.facing; boolean alongX = f.getAxis() == Direction.Axis.X;
        int sx = b.maxX() - b.minX() + 1, sy = b.maxY() - b.minY() + 1, sz = b.maxZ() - b.minZ() + 1, len = alongX ? sx : sz, wide = alongX ? sz : sx, step = Math.max(1, Math.max((len + WIDE - 1) / WIDE, (sy + HIGH - 1) / HIGH)), w = (len + step - 1) / step, h = (sy + step - 1) / step;
        byte[] px = new byte[w * h]; BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(); boolean burns = false; double sum = 0;
        for (int a = 0; a < len; a++) for (int y = 0; y < sy; y++) {
            int along = (alongX ? f.getStepX() : f.getStepZ()) > 0 ? a : len - 1 - a, i = (h - 1 - y / step) * w + a / step;
            for (int c = 0; c < wide; c++) {
                BlockState t = l.getBlockState(m.set(b.minX() + (alongX ? along : c), b.minY() + y, b.minZ() + (alongX ? c : along))); if (t.isAir()) continue;
                if (px[i] == 0) { MapColor k = t.getMapColor(l, m); px[i] = (byte) (k == MapColor.NONE ? MapColor.STONE.id : k.id); }
                burns = burns || y < 4 && t.ignitedByLava() && outside(p, m.getX(), m.getY(), m.getZ());
                // a yard is drawn as cloth: the sail hangs before the mast
                if (t.getBlock() instanceof SailBlock && y > 1 && a + step < len) { int q = i + 1; if (q / w == i / w && px[q] == 0) px[q] = (byte) MapColor.WOOL.id; }
            }
        }
        for (float d : v.damage.values()) sum += d / 60; double mass = s.getMassTracker().getMass() + v.water;
        int whole = (int) Math.round(100 * (1 - Math.min(1, (sum + v.holes.size() * 2 + v.lost * 2) / Math.max(1, p.blocks))));
        return new Look(w, h, px, p.blocks, len, wide, sy, Shipyard.draught(p, mass, 1), burns ? Double.NaN : Shipyard.draught(p, mass, 2.6), Math.max(0, whole));
    }

    /** Whether what lies around the ship can touch this block: the underside, and whatever stands at the edge. A chest in the hold is safe. */
    private static boolean outside(HullProfile p, int x, int y, int z) {
        if (Float.isNaN(p.bottomAt(x + 0.5, z + 0.5)) || y <= p.bottomAt(x + 0.5, z + 0.5)) return true;
        for (Direction d : Direction.Plane.HORIZONTAL) if (Float.isNaN(p.bottomAt(x + d.getStepX() + 0.5, z + d.getStepZ() + 0.5))) return true; return false;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag(); t.putInt("w", w); t.putInt("h", h); t.putByteArray("px", px); t.putInt("blocks", blocks); t.putDouble("length", length); t.putDouble("beam", beam); t.putDouble("height", height); t.putDouble("water", water); t.putDouble("lava", lava); t.putInt("condition", condition); return t;
    }
    static Look load(CompoundTag t) {
        if (!t.contains("px")) return NONE; int w = t.getInt("w"), h = t.getInt("h"); byte[] px = t.getByteArray("px"); if (w < 0 || h < 0 || w > 256 || h > 256 || px.length != w * h) return NONE;
        return new Look(w, h, px, t.getInt("blocks"), t.getDouble("length"), t.getDouble("beam"), t.getDouble("height"), t.getDouble("water"), t.getDouble("lava"), t.getInt("condition"));
    }
}
