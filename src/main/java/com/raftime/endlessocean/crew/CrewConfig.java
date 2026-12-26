package com.raftime.endlessocean.crew;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Crews and pirate ships, in a file of their own. */
public final class CrewConfig {
    private CrewConfig() {}
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue BERTHS_MIN, BERTHS_MAX, JUMP, RECOVERY, ENEMY_MINUTES, SAFE, LEVEL_EVERY, ENEMY_LIMIT, ENEMY_EACH, RANGE_FIGHTER, RANGE_WARSHIP, RANGE_CARRIER, ENEMY_WARNING, ENEMY_SINK;
    public static final ModConfigSpec.BooleanValue ENEMIES, ENEMY_BOARDERS;
    public static final ModConfigSpec.DoubleValue ENEMY_DAMAGE;
    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("crews");
        BERTHS_MIN = b.comment("Places for crew on a bare raft").defineInRange("crewSmallest", 2, 0, 64);
        BERTHS_MAX = b.comment("Places for crew on the largest ships, reached at about 700 blocks").defineInRange("crewLargest", 12, 0, 64);
        JUMP = b.comment("Widest gap between two hulls a boarding party jumps, in blocks").defineInRange("boardingJump", 7, 1, 32);
        RECOVERY = b.comment("Seconds before the ship calls a fallen Echo back whose summoner lies in a berth. Echo Warrior may make it wait longer").defineInRange("berthRecoverySeconds", 30, 0, 3600);
        b.pop().push("pirateShips");
        ENEMIES = b.define("pirateShipsSail", true);
        ENEMY_MINUTES = b.comment("Average time until the next pirate ship comes in sight of a ship at sea, in minutes").defineInRange("pirateMinutes", 4, 1, 10000);
        SAFE = b.comment("No pirate ship comes closer to the start island and the world's spawn than this, in blocks").defineInRange("pirateSafeDistance", 500, 0, 100000);
        LEVEL_EVERY = b.comment("Blocks of distance for one more level, counted from the edge of the safe waters. Levels go from 1 to 20").defineInRange("pirateLevelDistance", 700, 50, 100000);
        ENEMY_LIMIT = b.comment("Most pirate ships afloat on the whole server").defineInRange("pirateLimit", 4, 0, 20);
        ENEMY_EACH = b.comment("Most pirate ships around one ship at the same time. In easy waters it is never more than one").defineInRange("pirateLimitPerShip", 2, 1, 10);
        RANGE_FIGHTER = b.comment("How close a ship may come before a fighter attacks, in blocks").defineInRange("fighterAttackRange", 110, 10, 200);
        RANGE_WARSHIP = b.comment("The same for a battleship").defineInRange("battleshipAttackRange", 90, 10, 200);
        RANGE_CARRIER = b.comment("The same for a cargo carrier, which then runs and defends herself").defineInRange("carrierAttackRange", 60, 10, 200);
        ENEMY_WARNING = b.comment("Seconds between the horn of an attacking ship and her first shot").defineInRange("pirateWarningSeconds", 8, 0, 600);
        ENEMY_SINK = b.comment("Seconds an pirate ship stays afloat after her crew is beaten").defineInRange("pirateSinkSeconds", 45, 0, 3600);
        ENEMY_BOARDERS = b.comment("Whether pirate crews from level 3 on jump aboard when they come alongside").define("piratesBoard", true);
        ENEMY_DAMAGE = b.comment("Damage done by pirate ships and their crews, as a multiple of what their level gives").defineInRange("pirateDamage", 1.0, 0, 10);
        b.pop(); SPEC = b.build();
    }
}
