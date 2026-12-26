package com.raftime.endlessocean.boss;

import com.raftime.endlessocean.ship.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;

/** Where something enormous fits into the sea. Asks the seabed that is really there, never a drawing, so it holds in old worlds, among reefs and around any island. */
final class Waters {
    private Waters() {}
    static final int SEA = 63;
    /** How deep the sea should be for it, best first: the last is the least it can turn round in. */
    static final int[] DEPTHS = {24, 18, 13};

    /** Blocks of water over the bed; 0 on land and where no creature lives yet: moved past the edge of the living world, it would be gone. */
    static int depth(ServerLevel l, double x, double z) { int X = Mth.floor(x), Z = Mth.floor(z); return l.isPositionEntityTicking(new BlockPos(X, SEA, Z)) ? Math.max(0, SEA - l.getHeight(Heightmap.Types.OCEAN_FLOOR, X, Z)) : 0; }
    /** Least depth within r of a point. */
    static int least(ServerLevel l, double x, double z, double r) { int d = depth(l, x, z); for (int i = 0; i < 16 && d > 0; i++) { double a = i * Math.PI / 8, q = i % 2 == 0 ? r : r * .55; d = Math.min(d, depth(l, x + Math.cos(a) * q, z + Math.sin(a) * q)); } return d; }
    /** Whether a straight way crosses nothing that comes near the surface. */
    static boolean open(ServerLevel l, Vec3 a, Vec3 b, int deep) { for (int i = 0; i <= 8; i++) { Vec3 p = a.lerp(b, i / 8.); if (depth(l, p.x, p.z) < deep) return false; } return true; }
    /** No hull within m of a way, whoever sails it. */
    static boolean clear(ServerLevel l, Vec3 a, Vec3 b, double m) {
        for (Vessel v : Fleet.of(l).loaded(l)) { if (v.at.distanceToSqr(a) > 160 * 160) continue; var q = v.sub(l).boundingBox(); for (int i = 0; i <= 8; i++) { Vec3 p = a.lerp(b, i / 8.); if (p.x > q.minX() - m && p.x < q.maxX() + m && p.z > q.minZ() - m && p.z < q.maxZ() + m) return false; } } return true;
    }
    /** The nearest deep place with room between two distances from a point, on the surface, or null. The deepest kind of sea wins over the nearest. */
    static Vec3 find(ServerLevel l, Vec3 c, double min, double max, double room) {
        double turn = l.random.nextDouble() * Math.PI * 2;
        for (int deep : DEPTHS) for (double r = min; r <= max; r += 8) for (int k = 0; k < 20; k++) { double a = turn + k * Math.PI / 10, x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r; if (least(l, x, z, room) < deep) continue; Vec3 p = new Vec3(x, SEA - 1, z); if (clear(l, p, p, room + 2)) return p; }
        return null;
    }
}
