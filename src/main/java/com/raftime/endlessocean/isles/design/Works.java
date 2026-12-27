package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Buildings one can walk into: huts with a door, bed and hearth light, and towers with a door, a ladder and a fire on top. Everything is a protected place. */
final class Works {
    private Works() {}
    private static final String[] FACE = {"east", "south", "west", "north"}; private static final int[] DX = {1, 0, -1, 0}, DZ = {0, 1, 0, -1};
    /** Compass direction nearest to a vector: 0 east, 1 south, 2 west, 3 north. */
    static int face(double dx, double dz) { return Math.abs(dx) >= Math.abs(dz) ? dx >= 0 ? 0 : 2 : dz >= 0 ? 1 : 3; }
    private static String wood(Mat m) { return switch (m) { case PLANKS_DARK -> "dark_oak"; case PLANKS_RED -> "mangrove"; case PLANKS -> "oak"; default -> "spruce"; }; }

    /** Hut of 7 x 9 with its door toward (dx, dz). Returns x, y, z of the free floor block meant for a chest. */
    static double[] hut(LargeKit I, double x0, double z0, double dx, double dz, Mat roof, Mat wall, Mat base) {
        final double x = Math.floor(x0) + .5, z = Math.floor(z0) + .5; final int d = face(dx, dz), hl = 4, hw = 3; int[] ys = new int[9]; int k = 0; for (int a = -3; a < 4; a += 3) for (int b = -3; b < 4; b += 3) ys[k++] = I.at(x + a, z + b); java.util.Arrays.sort(ys); final int y = Math.max(ys[4], 1);
        // along the ridge: a (the door is in the long side, at b = hw); (ax, az) and (bx, bz) are those directions on the map
        final int bx = DX[d], bz = DZ[d], ax = -bz, az = bx; final String w = wood(roof), out = FACE[d], in = FACE[(d + 2) % 4], along = ax != 0 ? "x" : "z";
        I.built(() -> {
            for (int a = -hl - 1; a <= hl + 1; a++) for (int b = -hw - 1; b <= hw + 3; b++) {
                double px = x + ax * a + bx * b, pz = z + az * a + bz * b; boolean room = Math.abs(a) <= hl && Math.abs(b) <= hw, step = b > hw && Math.abs(a) <= 1; if (!room && !step && (b > hw + 1)) continue;
                for (int q = 0; q < 9; q++) I.put(px, y + q, pz, AIR); if (room) { for (int q = 2; q < 7; q++) I.put(px, y - q, pz, base); I.put(px, y - 1, pz, Math.abs(a) == hl || Math.abs(b) == hw ? base : wall); } else if (step) { for (int q = 1; q < 4; q++) if (I.at(px, pz) < y - q + 1) I.put(px, y - q, pz, q == 1 ? base : base); I.put(px, y - 1, pz, base); }
            }
            for (int a = -hl; a <= hl; a++) for (int b = -hw; b <= hw; b++) {
                double px = x + ax * a + bx * b, pz = z + az * a + bz * b; boolean ea = Math.abs(a) == hl, eb = Math.abs(b) == hw; if (!ea && !eb) continue; for (int q = 0; q < 3; q++) if (ea && eb) I.put(px, y + q, pz, LOG_DARK); else I.put(px, y + q, pz, wall);
                if (ea && eb || eb) I.block(px, y + 3, pz, "minecraft:dark_oak_log[axis=" + (ax != 0 ? "x" : "z") + "]", LOG_DARK); if (ea && !eb) for (int q = 3; q < 4 + hw - Math.abs(b); q++) I.put(px, y + q, pz, wall);
                if (ea && b == 0 || eb && Math.abs(a) == 2) I.block(px, y + 1, pz, "minecraft:glass", LANTERN);
            }
            for (int a = -hl - 1; a <= hl + 1; a++) for (int b = -hw - 1; b <= hw + 1; b++) { double px = x + ax * a + bx * b, pz = z + az * a + bz * b; int q = y + 3 + hw + 1 - Math.abs(b); if (b == 0) I.put(px, q, pz, roof); else I.block(px, q, pz, "minecraft:" + w + "_stairs[facing=" + (b < 0 ? out : in) + ",half=bottom,shape=straight]", roof); }
            double ex = x + bx * hw, ez = z + bz * hw; I.block(ex, y, ez, "minecraft:spruce_door[facing=" + in + ",half=lower,hinge=left,open=false]", WHEAT); I.block(ex, y + 1, ez, "minecraft:spruce_door[facing=" + in + ",half=upper,hinge=left,open=false]", WHEAT);
            I.block(x, y + 3 + hw, z, "minecraft:lantern[hanging=true]", LANTERN); double cx = x + ax * 3 - bx * 2, cz = z + az * 3 - bz * 2; String af = FACE[face(ax, az)]; // bed in one corner, bench and shelf in the other
            I.block(cx, y, cz, "minecraft:red_bed[facing=" + af + ",part=head]", WOOL_RED); I.block(cx - ax, y, cz - az, "minecraft:red_bed[facing=" + af + ",part=foot]", WOOL_RED); I.block(x - ax * 3 - bx * 2, y, z - az * 3 - bz * 2, "minecraft:crafting_table", PLANKS); I.block(x - ax * 3 - bx, y, z - az * 3 - bz, "minecraft:bookshelf", PLANKS_DARK); I.block(x - ax * 3 - bx, y + 1, z - az * 3 - bz, "minecraft:lantern[hanging=false]", LANTERN);
        });
        I.protect(x - 6, y - 6, z - 6, x + 6, y + 9, z + 6); I.clear(x, z, 9); return new double[]{x - bx * 2, y, z - bz * 2};
    }

    /** Shell of a tower on its own footing: it stands at the height of the middle of its ground and is carried down to the rock on every side. */
    private static int body(LargeKit I, double x, double z, double R, int h, Mat m, double ruin, Mat roof) {
        int[] ys = new int[9]; int k = 0; for (double a = -R; a <= R; a += R) for (double b = -R; b <= R; b += R) ys[k++] = I.at(x + a, z + b); java.util.Arrays.sort(ys); final int y = Math.max(Math.max(ys[4], I.at(x, z) - 2), 1);
        I.built(() -> {
            for (int a = -(int) R - 2; a <= R + 2; a++) for (int b = -(int) R - 2; b <= R + 2; b++) if (hypot(a, b) < R + .9) for (int q = I.at(x + a, z + b); q < y; q++) I.put(x + a, q, z + b, m);
            I.cyl(x, y - 3, y + h, z, R + .9, m, R); I.cyl(x, y + 1, y + h + 1, z, R - 1.2, null); I.cyl(x, y + h - 1, y + h, z, R + 1.7, m); I.cyl(x, y + h + 1, y + h + 1, z, R + 1.7, m, R + 1.7, 1, true); for (int q = 0; q < 8; q++) { double t = q / 8. * 6.283; I.put(x + Math.cos(t) * (R + 1.2), y + h + 2, z + Math.sin(t) * (R + 1.2), m); }
            if (ruin > 0) I.crumble(x - R - 3, y + h * .35, z - R - 3, x + R + 3, y + h + 3, z + R + 3, ruin);
            if (roof != null) { for (int q = 0; q < 4; q++) { double t = q / 4. * 6.283 + .78, a = x + Math.cos(t) * R * .8, b = z + Math.sin(t) * R * .8; I.box(a, y + h + 1, b, a, y + h + 5, b, LOG_DARK); } I.cyl(x, y + h + 6, y + h + 6 + R * 1.4, z, R + 2, roof, .6); } });
        return y;
    }

    enum Top { FIRE, LIGHT, BARE }
    /**
     * Round tower with a door toward (dx, dz), a ladder inside and a parapet. Returns x, y, z on the platform, beside the fire, where a chest can stand.
     * ruin: 0 whole .. .3 tumbled. roof may be null.
     */
    static double[] tower(LargeKit I, double x0, double z0, double R, int h, Mat m, Top top, double ruin, Mat roof, double dx, double dz) {
        final double x = Math.floor(x0) + .5, z = Math.floor(z0) + .5; final int d = face(dx, dz), bx = DX[d], bz = DZ[d], y = body(I, x, z, R, h, m, ruin, roof); // y = floor block inside
        final int in = (int) Math.ceil(R - 1.2) - 1 /* the last free block before the wall, as body leaves it */, door = clip(I.at(x + bx * (R + 3), z + bz * (R + 3)), y + 1, y + h - 4); final String away = FACE[d], w = "minecraft:ladder[facing=" + away + "]";
        I.built(() -> {
            for (int q = y + 1; q <= y + h; q++) { double px = x - bx * in, pz = z - bz * in; I.put(px - bx, q, pz - bz, m); if (in == 1) for (int s = -1; s < 2; s += 2) I.put(px - bz * s, q, pz + bx * s, m); I.block(px, q, pz, w, WHEAT); }
            for (double a = in + 1; a <= R + 3; a++) for (int q = 0; q < 2; q++) I.put(x + bx * a, door + q, z + bz * a, AIR); for (double a = in + 1; a <= R + 3; a++) { double px = x + bx * a, pz = z + bz * a; for (int q = 1; q < 5 && (q == 1 || I.at(px, pz) < door - q + 1); q++) I.put(px, door - q, pz, m); }
            for (int q = y + 1; q < door; q++) if (door > y + 1 && q == door - 1) for (int a = 0; a <= in; a++) if (in > 1 || a > 0) I.put(x + bx * a, q, z + bz * a, m);
            for (int q = y + 4; q < y + h - 1; q += 6) I.block(x + bx * in, Math.max(q, door + 2), z + bz * in, "minecraft:wall_torch[facing=" + FACE[(d + 2) % 4] + "]", TORCH);
            if (top == Top.FIRE) { I.put(x, y + h + 1, z, m); I.block(x, y + h + 2, z, "minecraft:campfire[lit=true,signal_fire=true]", LANTERN); } else if (top == Top.LIGHT) { I.put(x, y + h + 1, z, SEA_LANTERN); I.put(x, y + h + 2, z, SEA_LANTERN); I.put(x, y + h + 3, z, SEA_LANTERN); }
        });
        I.protect(x - R - 3, y - 4, z - R - 3, x + R + 3, y + h + (roof == null ? 4 : 13), z + R + 3); double[] o = {x - bz * 1.0 + bx * 1.0, y + h + 1, z + bx * 1.0 + bz * 1.0}; return o;
    }
    /** Protected box round a secret place. */
    static void keep(LargeKit I, double x, double y, double z, double r, double up) { I.protect(x - r, y - 4, z - r, x + r, y + up, z + r); }
}
