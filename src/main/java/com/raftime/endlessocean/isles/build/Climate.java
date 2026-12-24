package com.raftime.endlessocean.isles.build;

import static com.raftime.endlessocean.isles.build.Grid.clip;

/**
 * Small map of the living zones of a huge island: one value per step x step blocks, -100 .. 100 for -1 .. 1, row by row (z * w + x).
 * temp: frozen .. desert hot, humid: dry .. soaked, relief: -1 marsh or delta, -0.5 beach and river flat, 0 plain, 0.4 wooded hills, 0.7 plateau and slopes, 1 peaks.
 * Points are centred on the island like anchors; the nearest cell answers, so borders stay where the design drew them.
 */
public record Climate(int step, int w, int h, byte[] temp, byte[] humid, byte[] relief) {
    private int cell(double x, double z) { return clip((int) Math.floor(z / step + h / 2.), 0, h - 1) * w + clip((int) Math.floor(x / step + w / 2.), 0, w - 1); }
    public double temp(double x, double z) { return temp[cell(x, z)] / 100.; }
    public double humid(double x, double z) { return humid[cell(x, z)] / 100.; }
    public double relief(double x, double z) { return relief[cell(x, z)] / 100.; }
}
