package com.raftime.endlessocean.ocean;

/**
 * Position and time dependent sea surface. This class has no Minecraft dependencies on purpose: the server uses it for
 * physics, the client uses it for water contact, and the ocean shader receives the same constants, so all three agree.
 */
public final class WaveModel {
    /** Top of the vanilla water block at sea level 63. */
    public static final double SEA_SURFACE = 62.89;
    public static final int WATER_BLOCK_Y = 62;
    public static final int COUNT = 6;
    public static final double[] LENGTH = {96, 64, 41, 23, 13, 7.3};
    private static final double[] ANGLE = {0.35, -0.28, 0.95, -0.85, 1.75, -1.4};
    private static final double[] PHASE = {0, 1.7, 3.1, 4.4, 0.6, 2.2};
    private static final double[] CALM_WEIGHT = {0.10, 0.16, 0.22, 0.24, 0.17, 0.11};
    private static final double[] STORM_WEIGHT = {0.36, 0.30, 0.18, 0.10, 0.04, 0.02};
    public static final double[] KX = new double[COUNT], KZ = new double[COUNT], OMEGA = new double[COUNT];
    public static final double ROGUE_SPEED = 15.0, ROGUE_LENGTH = 11.0, ROGUE_WIDTH = 130.0, ROGUE_TRAVEL = 560.0;

    static {
        for (int i = 0; i < COUNT; i++) {
            double k = 2 * Math.PI / LENGTH[i];
            KX[i] = Math.cos(ANGLE[i]) * k;
            KZ[i] = Math.sin(ANGLE[i]) * k;
            OMEGA[i] = Math.sqrt(9.0 * k) * 0.72;
        }
    }

    private WaveModel() {}

    /** Amplitude of one component. The 1.25 factor makes typical crest-to-trough height match waveHeight. */
    public static double amplitude(int i, WaveState s) {
        return (CALM_WEIGHT[i] + (STORM_WEIGHT[i] - CALM_WEIGHT[i]) * s.storm) * s.waveHeight * 0.625 * 1.25;
    }

    /** Phase at a reference point, wrapped so 32-bit shader floats stay accurate far from the world origin. */
    public static double phase(int i, double x, double z, double t) {
        double p = KX[i] * x + KZ[i] * z - OMEGA[i] * t + PHASE[i];
        return p - Math.floor(p / (2 * Math.PI)) * 2 * Math.PI;
    }

    /** Displacement relative to the resting surface, before shore damping. t is in seconds. */
    public static double offset(double x, double z, double t, WaveState s) {
        double h = 0;
        for (int i = 0; i < COUNT; i++) h += amplitude(i, s) * Math.sin(KX[i] * x + KZ[i] * z - OMEGA[i] * t + PHASE[i]);
        return h + rogueOffset(x, z, t, s);
    }

    /** Signed distance from the rogue crest along its travel direction. Negative means the crest already passed. */
    public static double rogueDistance(double x, double z, double t, WaveState s) {
        return (x - s.rogueX) * s.rogueDirX + (z - s.rogueZ) * s.rogueDirZ - (t - s.rogueStart) * ROGUE_SPEED;
    }

    public static double rogueOffset(double x, double z, double t, WaveState s) {
        if (!s.rogueActive) return 0;
        double d = rogueDistance(x, z, t, s) / ROGUE_LENGTH;
        double side = (-(x - s.rogueX) * s.rogueDirZ + (z - s.rogueZ) * s.rogueDirX) / ROGUE_WIDTH;
        double front = Math.exp(-d * d) - 0.22 * Math.exp(-(d - 1.9) * (d - 1.9));
        return s.rogueHeight * 0.8 * front * Math.exp(-side * side);
    }

    /** Horizontal velocity of the water near the surface, used to push swimmers and sweep decks. */
    public static double[] orbital(double x, double z, double t, WaveState s) {
        double vx = 0, vz = 0;
        for (int i = 0; i < COUNT; i++) {
            double k = 2 * Math.PI / LENGTH[i];
            double v = amplitude(i, s) * OMEGA[i] * Math.sin(KX[i] * x + KZ[i] * z - OMEGA[i] * t + PHASE[i]);
            vx += v * KX[i] / k; vz += v * KZ[i] / k;
        }
        double r = rogueOffset(x, z, t, s);
        if (r > 0.5) { vx += s.rogueDirX * r * 1.1; vz += s.rogueDirZ * r * 1.1; }
        return new double[]{vx, vz};
    }
}
