package com.raftime.endlessocean.isles.build;

import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/**
 * Lets natural land run out into the sea before the grid ends: a coast that reaches the edge would stand there like cut with a saw. The ground falls about one block for every step outward,
 * with an uneven line, and what grew on it goes with it. Buildings, and everything within three blocks of one, stay for a pair of eyes. For the game and the audit alike.
 */
public final class Rim {
    private Rim() {}
    /** So near the edge nothing natural stands above the sea, and from here on inward the ground may rise. */ private static final int BARE = 6, WIDE = 20;
    /** Returns how many columns were lowered. */
    public static int fade(Volume v) {
        int nx = v.nx, nz = v.nz, ny = v.ny, n = 0; boolean any = false; for (int c = 0; c < v.n2 && !any; c++) { int x = c % nx, z = c / nx; if (Math.min(Math.min(x, z), Math.min(nx - 1 - x, nz - 1 - z)) < BARE) for (int y = v.sea; y < ny && !any; y++) any = v.v[c * ny + y] != 0 && v.v[c * ny + y] != v.fluid.id; } if (!any) return 0;
        for (int c = 0; c < v.n2; c++) {
            int x = c % nx, z = c / nx, d = Math.min(Math.min(x, z), Math.min(nx - 1 - x, nz - 1 - z)); if (d >= WIDE) continue; int cap = v.sea + (int) Math.floor((d < BARE ? -4 + d * .5 : (d - BARE) * .9 - 1) + (d < BARE ? 0 : 3 * (fbm(x / 9., z / 9., v.seed + 71, 2)))); // first block that has to go
            int top = ny - 1; while (top >= cap && v.v[c * ny + top] == 0) top--; if (top < cap || cap < 1 || top < v.sea && cap >= v.sea) continue; boolean land = false; for (int y = Math.max(cap, v.sea); y <= top && !land; y++) land = v.v[c * ny + y] != v.fluid.id; if (!land || built(v, x, z, cap)) continue;
            byte skin = 0; for (int y = top; y > 0 && skin == 0; y--) { int m = v.v[c * ny + y] & 255; if (Mat.kind(m) == 1 && v.tag[c * ny + y] == Volume.AUTO) skin = (byte) m; }
            for (int y = cap; y <= top; y++) { int i = c * ny + y; v.v[i] = y < v.sea ? v.fluid.id : 0; v.tag[i] = Volume.AUTO; v.blocks.remove(i); } int i = c * ny + cap - 1; if (cap > v.sea && skin != 0 && Mat.kind(v.v[i] & 255) == 1 && v.tag[i] == Volume.AUTO) v.v[i] = skin; n++;
        }
        return n;
    }
    private static boolean built(Volume v, int x, int z, int cap) { for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) { if (x + a < 0 || z + b < 0 || x + a >= v.nx || z + b >= v.nz) continue; int c = ((z + b) * v.nx + x + a) * v.ny; for (int y = Math.max(cap - 2, v.sea - 2); y < v.ny; y++) if (v.tag[c + y] == Volume.BUILT && v.v[c + y] != 0 && v.v[c + y] != v.fluid.id) return true; } return false; }
}
