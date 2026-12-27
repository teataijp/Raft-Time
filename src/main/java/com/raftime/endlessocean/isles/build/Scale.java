package com.raftime.endlessocean.isles.build;

import java.util.*;

/**
 * The great balance of the Salt Weighhouse, block by block, for any tilt and any load. The design draws it level with this; the trial moves it with the same.
 * Local axes: u along the beam (cargo side below 0, weights side above), v along the axle, y above the court's floor. No Minecraft here.
 */
public final class Scale {
    private Scale() {}
    public static final int ARM = 9, AXLE = 17, PAN = 5, MOST = 3; public static final int[] MASS = {1, 2, 4};
    public record Cell(int u, int y, int v, String state) {}
    private static final String BEAM = "minecraft:polished_blackstone", TRIM = "minecraft:waxed_copper_block", CHAIN = "minecraft:chain[axis=y,waterlogged=false]", RIM = "minecraft:waxed_cut_copper_slab[type=top,waterlogged=false]", DISH = "minecraft:waxed_exposed_cut_copper_slab[type=top,waterlogged=false]", SALT = "minecraft:calcite", SACK = "minecraft:brown_wool";
    /** Where the weights rest beside their levers: 1, 2 and 4 blocks of salt. */
    private static final int[][][] SHELF = {{{4, 1, -4}}, {{6, 1, -4}, {6, 2, -4}}, {{8, 1, -4}, {9, 1, -4}, {8, 2, -4}, {9, 2, -4}}}, LOADED = {{{-1, 1, 1}}, {{1, 1, 1}, {1, 2, 1}}, {{-1, 1, -1}, {0, 1, -1}, {-1, 2, -1}, {0, 2, -1}}};
    private static final int[][] SACKS = {{0, 0, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {1, 1, 0}};

    public static int sum(int mask) { int n = 0; for (int i = 0; i < 3; i++) if ((mask >> i & 1) == 1) n += MASS[i]; return n; }
    /** How far the weights side hangs below the level, in blocks. */
    public static int tilt(int mask, int cargo) { return Math.max(-MOST, Math.min(MOST, sum(mask) - cargo)); }
    /** tilt, which weights lie in the pan, how many sacks in the other. */
    public static List<Cell> cells(int tilt, int mask, int cargo) {
        List<Cell> o = new ArrayList<>();
        for (int u = -ARM; u <= ARM; u++) { int y = AXLE - (int) Math.rint(tilt * u / (double) ARM); int b = u == -ARM ? y : AXLE - (int) Math.rint(tilt * (u - 1) / (double) ARM); if (b != y) o.add(new Cell(u, b, 0, BEAM)); // one step, held by a face
            for (int v = -1; v <= 1; v++) { if (v == 0 || Math.abs(u) < 7) o.add(new Cell(u, y, v, BEAM)); if (v == 0 && Math.abs(u) < 7 || Math.abs(u) < 4) o.add(new Cell(u, y + 1, v, TRIM)); if (Math.abs(u) < 3) o.add(new Cell(u, y - 1, v, TRIM)); } }
        Set<Integer> seen = new HashSet<>(); o.removeIf(q -> !seen.add((q.u + 32) << 16 | (q.y + 64) << 8 | q.v + 32));
        for (int s = -1; s <= 1; s += 2) {
            int end = AXLE - s * tilt, pan = PAN - s * tilt, c = s * ARM; for (int k = -1; k <= 1; k += 2) { o.add(new Cell(c, end, k, BEAM)); o.add(new Cell(c, end, 2 * k, BEAM)); for (int y = pan + 1; y < end; y++) o.add(new Cell(c, y, 2 * k, CHAIN)); }
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) if (Math.abs(a) + Math.abs(b) < 4) o.add(new Cell(c + a, pan, b, Math.max(Math.abs(a), Math.abs(b)) == 2 ? RIM : DISH));
        }
        for (int i = 0; i < 3; i++) for (int k = 0; k < SHELF[i].length; k++) { int[] q = (mask >> i & 1) == 1 ? LOADED[i][k] : SHELF[i][k]; o.add((mask >> i & 1) == 1 ? new Cell(ARM + q[0], PAN - tilt + q[1], q[2], SALT) : new Cell(q[0], q[1], q[2], SALT)); }
        for (int i = 0; i < Math.min(cargo, SACKS.length); i++) o.add(new Cell(-ARM + SACKS[i][0], PAN + tilt + 1 + SACKS[i][1], SACKS[i][2], SACK)); return o;
    }
}
