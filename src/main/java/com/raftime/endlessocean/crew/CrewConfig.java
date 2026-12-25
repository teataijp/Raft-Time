package com.raftime.endlessocean.crew;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Crews and ghost ships, in a file of their own. */
public final class CrewConfig {
    private CrewConfig() {}
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue BERTHS_MIN, BERTHS_MAX, JUMP, RECOVERY, GHOST_MINUTES, GHOST_GRACE, GHOST_FROM, GHOST_LIMIT, GHOST_WARNING, GHOST_SINK;
    public static final ModConfigSpec.BooleanValue GHOSTS, GHOST_BOARDERS;
    public static final ModConfigSpec.DoubleValue GHOST_DAMAGE;
    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("crews");
        BERTHS_MIN = b.comment("Places for crew on a bare raft").defineInRange("crewSmallest", 2, 0, 64);
        BERTHS_MAX = b.comment("Places for crew on the largest ships, reached at about 700 blocks").defineInRange("crewLargest", 12, 0, 64);
        JUMP = b.comment("Widest gap between two hulls a boarding party jumps, in blocks").defineInRange("boardingJump", 7, 1, 32);
        RECOVERY = b.comment("Seconds before the ship calls a fallen Echo back whose summoner lies in a berth. Echo Warrior may make it wait longer").defineInRange("berthRecoverySeconds", 30, 0, 3600);
        b.pop().push("ghostShips");
        GHOSTS = b.define("ghostShipsSail", true);
        GHOST_MINUTES = b.comment("Average time between two ghost ships for one ship at sea, in minutes").defineInRange("ghostMinutes", 30, 1, 10000);
        GHOST_GRACE = b.comment("Minutes somebody has to have been in the ocean of this world before the first one comes").defineInRange("ghostGraceMinutes", 45, 0, 10000);
        GHOST_FROM = b.comment("No ghost ship comes closer to the start island than this, in blocks").defineInRange("ghostStartDistance", 1400, 0, 100000);
        GHOST_LIMIT = b.comment("Most ghost ships afloat at the same time").defineInRange("ghostLimit", 2, 0, 20);
        GHOST_WARNING = b.comment("Seconds between the first sight of a ghost ship and its first shot").defineInRange("ghostWarningSeconds", 25, 0, 600);
        GHOST_SINK = b.comment("Seconds a ghost ship stays afloat after its crew is beaten").defineInRange("ghostSinkSeconds", 45, 0, 3600);
        GHOST_BOARDERS = b.comment("Whether crews of larger ghost ships jump aboard when they come alongside").define("ghostsBoard", true);
        GHOST_DAMAGE = b.comment("Damage of a ghost sailor's blow, as a multiple of the creature's own").defineInRange("ghostDamage", 1.0, 0, 10);
        b.pop(); SPEC = b.build();
    }
}
