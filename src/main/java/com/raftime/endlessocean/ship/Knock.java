package com.raftime.endlessocean.ship;

/** How much timber a knock on ground, a wreck or a pillar may cost a player's ship. Free of Minecraft, so that it can be tried on its own: tools/ships/knock.sh. */
public final class Knock {
    private Knock() {}
    /** From this speed on, in blocks per second, a blow costs all it can. */
    public static final double FULL = 8;
    /** Knocks no further apart than this, in ticks, are one grounding: together they cost no more than the hardest of them alone. */
    public static final int APART = 200;

    /** How many blocks a blow can reach at all: what a ship under full sail pays for a cliff. */
    public static int reach(double blow) { return (int) Math.min(40, 5 + blow / 60); }
    /** And how many of them this one may break: none up to the soft speed, one just above it, then more with the square of what is over it. soft 0: every blow counts in full. */
    public static int most(double speed, double blow, double soft) {
        int all = reach(blow); if (soft <= 0) return all; if (speed <= soft) return 0; double k = Math.min(1, (speed - soft) / (Math.max(FULL, soft + 2) - soft)); return Math.min(all, 1 + (int) (all * k * k));
    }
    /** What it does to the block in the middle of it. */
    public static double force(double speed, double blow, double soft) { return (8 + 6 * Math.sqrt(blow)) * (soft <= 0 ? 1 : Math.max(0, Math.min(1, (speed - soft) / 2))); }
    public static double radius(double blow) { return Math.min(4.5, 2 + Math.sqrt(blow) / 25); }
}
