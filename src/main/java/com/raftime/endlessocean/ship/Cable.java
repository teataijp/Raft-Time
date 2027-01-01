package com.raftime.endlessocean.ship;

/** What the settings make of an anchor, and where it falls. Free of Minecraft, like Motion. */
public final class Cable {
    private Cable() {}
    /** The usual setting for how well an anchor holds. */
    public static final double HOLD = 250;

    /** How well it holds against the usual: the setting against its usual value, and every winch up to the fourth adds as much again. */
    public static double hold(double setting, int winches) { return setting / HOLD * Math.max(1, Math.min(4, winches)); }
    /** How far from her side it is thrown: wider from a fast and from a long ship. */
    public static double side(double way, double length) { return Math.min(18, 3 + .7 * Math.max(0, way) + length / 12); }
    /** All the cable there is for a ship that can go this fast. */
    public static double longest(double way, double length) { return 30 + 3.5 * Math.max(0, way) + length; }
}
