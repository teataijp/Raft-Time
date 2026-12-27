package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.build.Mat;

/**
 * What one dimension's ocean is made of. level = first air layer. cell and huge are the grid pitches of ordinary and huge islands (huge 0 = none);
 * groups with their weights fill the cells (an empty group is skipped), giants fill the huge grid; each of rare exists at least once within 6,000 blocks, none within 1,000 of the middle.
 * temple is a single island 3,000 to 4,500 blocks out. Blocks are only written from minY to maxY. allSurface: the dimension has no surface/underground split.
 */
public record Sea(String name, int level, Mat fluid, int cell, int huge, IsleType[][] groups, double[] weights, float empty, IsleType[] giants, IsleType[] rare, IsleType start, IsleType temple, int minY, int maxY, boolean allSurface, Bed bed, double k) {
    public Sea(String name, int level, Mat fluid, int cell, int huge, IsleType[][] groups, double[] weights, float empty, IsleType[] giants, IsleType[] rare, IsleType start, IsleType temple, int minY, int maxY, boolean allSurface, Bed bed) { this(name, level, fluid, cell, huge, groups, weights, empty, giants, rare, start, temple, minY, maxY, allSurface, bed, 1); }
    /** Distances between the places of 2.1 against those of 2.0: about 1.38 times as many islands on the same water. The islands themselves keep their size. */
    public static final double DENSE = .85;
    /** The same ocean on the chart of 2.1. k scales every distance the chart keeps between places. */
    public Sea dense() { return new Sea(name, level, fluid, (int) Math.round(cell * DENSE), (int) Math.round(huge * DENSE), groups, weights, empty, giants, rare, start, temple, minY, maxY, allSurface, bed, DENSE); }
    /** Height of the open seabed relative to the sea. */
    @FunctionalInterface public interface Bed { double at(double x, double z, long seed); }

    public static final Sea OVERWORLD = new Sea("overworld", 63, Mat.WATER, 1180, 5200, new IsleType[][]{IsleType.GROUPS[0], IsleType.GROUPS[1], IsleType.GROUPS[2], IsleType.GROUPS[4], IsleType.GROUPS[5]}, new double[]{.29, .34, .22, .10, .05}, .06f, IsleType.GROUPS[3], IsleType.GROUPS[5], IsleType.CRESCENT_BAY, IsleType.END_TEMPLE, -59, 319, false, Sea::floor);

    /** Shelves, wide deep basins and a few trenches that cut down toward the caves. */
    private static double floor(double x, double z, long seed) {
        double basin = Noise.fbm(x / 900, z / 900, seed + 3, 3), h = -19 - 16 * Noise.smooth(-.15, .3, basin) + 5 * Noise.fbm(x / 120, z / 120, seed + 4) + 2 * Noise.fbm(x / 24, z / 24, seed + 5, 2);
        double t = Math.abs(Noise.fbm(x / 700, z / 700, seed + 6, 3)); return h - 26 * Noise.smooth(.045, .008, t) * Noise.smooth(-.3, .1, basin);
    }
}
