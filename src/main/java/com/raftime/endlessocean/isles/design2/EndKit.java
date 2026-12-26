package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import com.raftime.endlessocean.isles.design.NetherKit;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * What the four End islands (113 to 116) share. Each is drawn with its approach from the south (+z) and the twelve frames round the middle of the grid, and turned as a whole at the very end:
 * blocks, exact states, routes and every anchor in the one step of turn(). The encounter reads the island through these anchors and nothing else:
 * hooks "turn" (r = quarter turns), "frame" (the middle cell, at the level of the frames), "gate", "quay", "mooring", "pass", "ring" (r = how far out the fight water begins),
 * and boxes, each two hooks for its corners: "door" (every block in it is door), "seal" (nobody changes a block there while the guardian lives), "hall" (nobody stays there).
 */
abstract class EndKit extends NetherKit {
    static final int SEA = 34;
    /** Glowing block, glass before it, and the material standing in for both in previews. */
    record Lamp(String name, String light, String glass, Mat mat) {}
    static final Lamp[] LAMPS = {new Lamp("green", "minecraft:verdant_froglight", "minecraft:green_stained_glass", PORTAL), new Lamp("violet", "minecraft:pearlescent_froglight", "minecraft:purple_stained_glass", AMETHYST), new Lamp("amber", "minecraft:ochre_froglight", "minecraft:orange_stained_glass", GLOWSTONE), new Lamp("pale", "minecraft:sea_lantern", "minecraft:cyan_stained_glass", SEA_LANTERN)};
    final Lamp lamp;
    /** One prefix for stairs, slabs and walls of the dark masonry. */
    static final String PB = "minecraft:polished_blackstone_brick", DB = "minecraft:deepslate_brick", EB = "minecraft:end_stone_brick", DP = "minecraft:dark_prismarine";

    EndKit(int n, int high, long seed) { super(n, SEA + high, seed, SEA, WATER, DEEPSLATE); light = "storm"; face = Math.PI / 2; axes(); lamp = LAMPS[r.integers(0, LAMPS.length)]; pal = lamp.name; }

    private final Map<Integer, Byte> meant = new HashMap<>();
    @Override public void block(double x, double y, double z, String state, Mat m) { super.block(x, y, z, state, m); if (inside(x, z)) meant.put(cell(x, z) * ny + (int) (y + sea), m.id); }
    @Override public void block(int c, int y, String state, Mat m) { super.block(c, y, state, m); meant.put(c * ny + y, m.id); }
    /** Forgets exact states of blocks that something else was built over later. */
    private void sweep() { blocks.keySet().removeIf(i -> { Byte m = meant.get(i); return m == null || m != v[i]; }); }

    // ---------------------------------------------------------------- anchors
    /** A box of whole blocks, both corners included. */
    void zone(String kind, int x0, int y0, int z0, int x1, int y1, int z1) { hook(kind, x0 + .5, y0, z0 + .5, 0); hook(kind, x1 + .5, y1, z1 + .5, 1); }

    @Override public void turn(int k) {
        for (int q = 0; q < k; q++) {
            Map<Integer, String> old = new LinkedHashMap<>(blocks); blocks.clear(); for (var e : old.entrySet()) { int c = e.getKey() / ny, y = e.getKey() % ny, x = c % nx, z = c / nx; blocks.put(((nx - 1 - x) * nx + z) * ny + y, turned(e.getValue())); }
            super.turn(1);
        }
    }
    /** South becomes east, east north, north west, west south. */
    static String turned(String s) {
        int b = s.indexOf('['); if (b < 0) return s; StringBuilder o = new StringBuilder(s.substring(0, b + 1)); boolean first = true;
        for (String p : s.substring(b + 1, s.length() - 1).split(",")) { String[] kv = p.split("="); if (side(kv[0]) != null) kv[0] = side(kv[0]); if (kv[0].equals("facing") && side(kv[1]) != null) kv[1] = side(kv[1]); if (kv[0].equals("axis")) kv[1] = kv[1].equals("x") ? "z" : kv[1].equals("z") ? "x" : "y"; if (!first) o.append(','); o.append(kv[0]).append('=').append(kv[1]); first = false; }
        return o.append(']').toString();
    }
    private static String side(String s) { return switch (s) { case "south" -> "east"; case "east" -> "north"; case "north" -> "west"; case "west" -> "south"; default -> null; }; }

    // ---------------------------------------------------------------- the frames
    /** The twelve empty frames round the middle, all on the level y and looking inward; the nine cells inside are air over a lit floor, and nothing stands within the ring or 4 blocks above it. */
    void frames(int y) {
        built(() -> { box(-2.5, y, -2.5, 3.5, y + 5, 3.5, AIR); box(-2.5, y - 1, -2.5, 3.5, y - 1, 3.5, BRICK_BLACK); for (int a = -2; a < 3; a += 4) for (int b = -2; b < 3; b += 4) block(a + .5, y - 1, b + .5, "minecraft:sea_lantern", SEA_LANTERN); }); // pale frames on black, lit from the four empty corners
        for (int a = -1; a < 2; a++) { frame(a, y, -2, "south"); frame(a, y, 2, "north"); frame(-2, y, a, "east"); frame(2, y, a, "west"); for (int b = -1; b < 2; b++) block(a + .5, y - 1, b + .5, a == 0 && b == 0 ? lamp.light : "minecraft:crying_obsidian", a == 0 && b == 0 ? lamp.mat : OBSIDIAN); }
        hook("frame", .5, y, .5, 2);
    }
    private void frame(int x, int y, int z, String facing) { block(x + .5, y, z + .5, "minecraft:end_portal_frame[eye=false,facing=" + facing + "]", VERDIGRIS); }

    // ---------------------------------------------------------------- masonry
    /** One course of a stair climbing to the given side: a real stair block on solid masonry. */
    void step(double x, int y, double z, String up, String family, Mat m, int foot) { block(x, y, z, family + "_stairs[facing=" + up + ",half=bottom]", m); for (int d = 1; d <= foot; d++) { int c = cell(x, z), k = y - d + sea; if (k > 0 && Mat.kind(get(c, k)) != 1) { set(c, k, BRICK_DEEP); tag[c * ny + k] = BUILT; } } }
    /** A niche two high in a wall: the lamp one block behind coloured glass, solid stone behind and above it. (dx, dz) points out of the wall. */
    void niche(double x, int y, double z, int dx, int dz) {
        built(() -> { for (int a = -1; a < 2; a++) for (int k = -1; k < 3; k++) { double px = x + (dz != 0 ? a : 0), pz = z + (dx != 0 ? a : 0); for (int d = 1; d < 4; d++) if (get(cell(px - dx * d, pz - dz * d), y + k + sea) == 0) put(px - dx * d, y + k, pz - dz * d, BRICK_DEEP); if (a != 0 || k < 0 || k > 1) put(px, y + k, pz, k == 2 && a == 0 ? BRICK_END : BRICK_BLACK); } });
        for (int k = 0; k < 2; k++) { block(x, y + k, z, lamp.glass, GLASS_BLUE); block(x - dx, y + k, z - dz, lamp.light, lamp.mat); }
    }
    /** Hangs a lantern on a chain below a solid ceiling, or nothing at all if there is none within reach. */
    void pendant(double x, int y, double z, int most) { int c = cell(x, z), k = y + sea; int up = 1; while (up <= most && get(c, k + up) == 0) up++; if (up > most || Mat.kind(get(c, k + up)) != 1) return; for (int d = 1; d < up; d++) block(x, y + d, z, "minecraft:chain[axis=y]", IRON); block(x, y, z, "minecraft:soul_lantern[hanging=true]", SOUL_FIRE); }
    /** Which side of an open cell has a full wall for a lantern bracket and the like. */
    boolean solidAt(double x, int y, double z) { int k = Mat.kind(get(cell(x, z), y + sea)); return k == 1 || k == 3; }

    // ---------------------------------------------------------------- ground
    /** Columns of dark rock five blocks wide that step up from the shore; h is the wanted ground, in blocks over the sea. */
    double[] columns(double[] h, Cells q, double rough) { return edit(h, (v, x, z, c) -> { if (v < -12) return v; double w = samp(h0(h), q.x()[c], q.z()[c]); w = w * .7 + .3 * 4 * Math.rint(w / 4); return Math.rint(w * .85 + v * .15 + (q.rd()[c] - .5) * rough * sm(-14, 4, v)); }); }
    private double[] copy; private double[] h0(double[] h) { if (copy == null) copy = h.clone(); return copy; }
    void last(int k) { sweep(); hook("turn", 0, 0, 0, k); turn(k); }
}
