package com.raftime.endlessocean.echo;

/** What the picture of an Echo needs to know, without a word about the mod it belongs to. */
public interface Performer {
    String who();
    /** The latest movement, how long it lasts, and how long ago it began. */
    String move();
    int moveTicks();
    float moveTime(float partial);
    /** How far the weapon is raised from rest to the fighting stance, 0 to 1. */
    float raised(float partial);
    /** The ship's work in hand, or the last one, and how far they are in its posture, 0 to 1. */
    String work();
    float working(float partial);
    /** Somebody at home, who carries the weapon on the back and lets the arms hang. */
    default boolean civil() { return false; }
    /** What they are best at aboard: gunner, repairer, boarder, lookout or sailor. */
    String duty();
    /** Where the mast is whose rope is being hauled on, on the server; null when no rope is. */
    net.minecraft.world.phys.Vec3 hauling();
    /** Something to do for a hand that has nothing to do. */
    void pastime(net.minecraft.util.RandomSource r);
}
