package com.raftime.endlessocean.isles.build;

import java.util.*;

/**
 * The seed chutes of the Sower's Stair, cell by cell from the hopper down. Local axes: u across the stair, v up the hill, y from the court. No Minecraft here: the design builds along these cells and the trial rolls the seed along them.
 * The first fork sends a seed left to bowl 0 or on to the second fork, which sends it to bowl 1 or bowl 2.
 */
public final class Flume {
    private Flume() {}
    public static final int TOP = 26, BOWL = 1; public static final int[] FORK_A = {0, 18}, FORK_B = {6, 10}, BOWLS = {-12, 0, 12};
    /** First air above the stair: seven steps up for ten forward. */
    public static int step(int v) { return v <= 0 ? 0 : v >= TOP ? 18 : (int) Math.floor(v * .7); }
    /** Which bowl the forks lead to; false = left. */
    public static int bowl(boolean a, boolean b) { return !a ? 0 : !b ? 1 : 2; }
    /** Cells {u, y, v} of the way to a bowl. The first fork stands at index FIRST, the second (bowls 1 and 2) at SECOND. */
    public static List<int[]> way(int bowl) {
        List<int[]> o = new ArrayList<>(); line(o, 0, TOP, 0, FORK_A[1]); if (bowl == 0) { line(o, 0, 18, -12, 18); line(o, -12, 18, -12, 4); }
        else { line(o, 0, 18, 6, 18); line(o, 6, 18, 6, FORK_B[1]); line(o, 6, 10, BOWLS[bowl], 10); line(o, BOWLS[bowl], 10, BOWLS[bowl], 4); }
        for (int v = 3; v >= BOWL; v--) o.add(new int[]{BOWLS[bowl], 3, v}); return o;
    }
    public static final int FIRST = TOP - FORK_A[1], SECOND = FIRST + 6 + 8;
    private static void line(List<int[]> o, int u0, int v0, int u1, int v1) { int n = Math.max(Math.abs(u1 - u0), Math.abs(v1 - v0)); for (int i = o.isEmpty() ? 0 : 1; i <= n; i++) { int u = u0 + Integer.signum(u1 - u0) * i, v = v0 + Integer.signum(v1 - v0) * i; o.add(new int[]{u, step(v) + 1, v}); } }
}
