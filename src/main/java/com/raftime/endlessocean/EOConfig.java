package com.raftime.endlessocean;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Gameplay tuning (server side, one file per install) and personal sound and graphics settings (client side). */
public final class EOConfig {
    public static final ModConfigSpec COMMON, CLIENT;
    // session
    public static final ModConfigSpec.DoubleValue DAY_MINUTES, NIGHT_MINUTES, BOAT_SPEED;
    // navigation
    public static final ModConfigSpec.DoubleValue SAIL_1, SAIL_2, SAIL_3, SAIL_4, RUDDER_MAX, TURN_RATE, PADDLE_POWER, PADDLE_MAX;
    public static final ModConfigSpec.IntValue ANCHOR_DROP, ANCHOR_RAISE;
    public static final ModConfigSpec.DoubleValue IMPACT_SPEED;
    // weather
    public static final ModConfigSpec.IntValue STORM_MIN, STORM_MAX, PEAK_MIN, PEAK_MAX, STORM_RAMP;
    public static final ModConfigSpec.DoubleValue CALM_MIN, CALM_MAX, STORM_SEA_MIN, STORM_SEA_MAX, BOSS_SEA, ROGUE_CHANCE, ROGUE_MIN, ROGUE_MAX;
    // storm danger
    public static final ModConfigSpec.DoubleValue STORM_DAMAGE, SLAM_DAMAGE, SAIL_TEAR, BOLT_HEARTS, BOLT_HULL;
    public static final ModConfigSpec.IntValue SLAM_MIN, SLAM_MAX, GUST_MIN, GUST_MAX, BOLT_MIN, BOLT_MAX, ROD_RADIUS;
    // rescue
    public static final ModConfigSpec.IntValue RESCUE_SECONDS; public static final ModConfigSpec.DoubleValue RESCUE_DISTANCE;
    // gathering
    public static final ModConfigSpec.IntValue FLOATING_MIN, FLOATING_MAX, ISLAND_SPACING, WRECK_SPACING;
    // frames: chance in percent at 3000 / 5000 / 10000 / 20000 blocks
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends Double>> F_BARREL, F_CHEST, F_WRECK, F_ISLAND;
    // weapons
    public static final ModConfigSpec.DoubleValue CANNON_DMG, HARPOON_DMG, BALLISTA_DMG;
    public static final ModConfigSpec.IntValue CANNON_RELOAD, HARPOON_RELOAD, BALLISTA_RELOAD;
    // boss
    public static final ModConfigSpec.IntValue BREACH_MIN, BREACH_MAX, LEASH; public static final ModConfigSpec.DoubleValue SHIP_HIT, LEVIATHAN_SIZE;
    // legendary finds: percent at 0 / 4000 / 10000 blocks
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends Double>> L_ISLAND_MAIN, L_ISLAND, L_WRECK_MAIN, L_WRECK; public static final ModConfigSpec.IntValue MAX_HEARTS;
    // client
    public static final ModConfigSpec.BooleanValue WAVES, REFLECTIONS; public static final ModConfigSpec.DoubleValue CAMERA_ROCK;
    public static final ModConfigSpec.DoubleValue V_OCEAN, V_WAVES, V_STORM, V_CREAK, V_SAIL, V_WEAPON, V_HOOK, V_BOSS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("session");
        DAY_MINUTES = b.comment("Length of daylight in real minutes").defineInRange("dayMinutes", 16.0, 0.5, 240);
        NIGHT_MINUTES = b.comment("Length of night in real minutes").defineInRange("nightMinutes", 4.0, 0.5, 240);
        BOAT_SPEED = b.comment("Vanilla boat speed compared with normal. Each player's own game reads this, so use the same value everywhere").defineInRange("boatSpeed", 0.25, 0.01, 1);
        b.pop().push("navigation");
        SAIL_1 = b.comment("Ship speed in blocks per second for 1, 2, 3 and 4+ open sails").defineInRange("oneSailSpeed", 2.8, 0, 40);
        SAIL_2 = b.defineInRange("twoSailSpeed", 3.6, 0, 40); SAIL_3 = b.defineInRange("threeSailSpeed", 4.0, 0, 40); SAIL_4 = b.defineInRange("fourSailSpeed", 4.4, 0, 40);
        RUDDER_MAX = b.comment("How far the rudder blade is drawn swinging. Looks only, read by each player's own game; turnRate sets how fast the ship turns").defineInRange("rudderDegrees", 40.0, 1, 80);
        TURN_RATE = b.comment("Turn rate in degrees per second at full rudder and speed").defineInRange("turnRate", 16.0, 1, 90);
        PADDLE_POWER = b.comment("Speed added per stroke, blocks per second").defineInRange("paddlePower", 0.75, 0, 10);
        PADDLE_MAX = b.comment("Fastest speed paddles alone can reach").defineInRange("paddleMaxSpeed", 3.6, 0, 20);
        ANCHOR_DROP = b.defineInRange("anchorDropTicks", 60, 1, 1200); ANCHOR_RAISE = b.defineInRange("anchorRaiseTicks", 100, 1, 1200);
        IMPACT_SPEED = b.comment("Collisions slower than this never damage the ship").defineInRange("impactDamageSpeed", 2.4, 0, 40);
        b.pop().push("weather");
        STORM_MIN = b.comment("Active minutes between natural storms").defineInRange("stormMinMinutes", 30, 1, 600); STORM_MAX = b.defineInRange("stormMaxMinutes", 45, 1, 600);
        PEAK_MIN = b.defineInRange("peakMinSeconds", 120, 5, 3600); PEAK_MAX = b.defineInRange("peakMaxSeconds", 240, 5, 3600);
        STORM_RAMP = b.defineInRange("rampSeconds", 60, 1, 600);
        CALM_MIN = b.defineInRange("calmWaveMin", 0.1, 0, 5); CALM_MAX = b.defineInRange("calmWaveMax", 0.6, 0, 5);
        STORM_SEA_MIN = b.comment("Height of the waves at the worst of a natural storm, in blocks. Each storm picks a value between the two").defineInRange("stormSeaMin", 6.0, 0, 15); STORM_SEA_MAX = b.defineInRange("stormSeaMax", 11.0, 0, 15);
        BOSS_SEA = b.comment("Height of the waves during the Leviathan fight, in blocks").defineInRange("bossSea", 5.0, 0, 8);
        ROGUE_CHANCE = b.comment("Chance of one rogue wave in each natural storm, 0 to 1. rogueSeaMin and rogueSeaMax are its height in blocks").defineInRange("rogueChance", 0.3, 0, 1); ROGUE_MIN = b.defineInRange("rogueSeaMin", 14.0, 1, 25); ROGUE_MAX = b.defineInRange("rogueSeaMax", 20.0, 1, 25);
        b.pop().push("stormDanger");
        STORM_DAMAGE = b.comment("Multiplies all damage storms do to ships, sails and players. 0 turns it off and leaves the weather itself unchanged").defineInRange("stormDamage", 1.0, 0, 5);
        SLAM_DAMAGE = b.comment("Damage in the middle of an ordinary wave slam that hits the side squarely. A rogue wave does about three times as much").defineInRange("waveSlamDamage", 20.0, 0, 200);
        SLAM_MIN = b.comment("Shortest and longest pause between two wave slams").defineInRange("waveSlamMinSeconds", 6, 1, 120); SLAM_MAX = b.defineInRange("waveSlamMaxSeconds", 10, 1, 120);
        GUST_MIN = b.comment("Shortest and longest time between gusts at the height of a storm").defineInRange("gustMinSeconds", 18, 6, 600); GUST_MAX = b.defineInRange("gustMaxSeconds", 40, 6, 600);
        SAIL_TEAR = b.comment("Chance that a full gust tears a sail left open, 0 to 1").defineInRange("sailTearChance", 0.35, 0, 1);
        BOLT_MIN = b.comment("Shortest and longest time between lightning strikes aimed at the ship at the height of a storm").defineInRange("lightningMinSeconds", 60, 10, 3600); BOLT_MAX = b.defineInRange("lightningMaxSeconds", 100, 10, 3600);
        BOLT_HEARTS = b.comment("Hearts lost by a player standing right where lightning strikes the ship. Falls to nothing four blocks away").defineInRange("lightningHearts", 5.0, 0, 20);
        BOLT_HULL = b.comment("Damage to the block lightning strikes on the ship").defineInRange("lightningHullDamage", 40.0, 0, 500);
        ROD_RADIUS = b.comment("How far across the ship a lightning rod draws strikes to itself, in blocks").defineInRange("lightningRodRadius", 24, 0, 128);
        b.pop().push("rescue");
        RESCUE_SECONDS = b.defineInRange("strandedSeconds", 60, 1, 3600); RESCUE_DISTANCE = b.defineInRange("strandedDistance", 50.0, 1, 1000);
        b.pop().push("gathering");
        FLOATING_MIN = b.comment("Drifting items kept around the ship").defineInRange("floatingItemsMin", 5, 0, 200); FLOATING_MAX = b.defineInRange("floatingItemsMax", 7, 0, 200);
        ISLAND_SPACING = b.comment("World generation. Change only before creating a world. 960 means about 2,900 blocks of sailing between islands sighted; four times as many islands at half the value").defineInRange("islandSpacing", 960, 300, 6000);
        WRECK_SPACING = b.defineInRange("wreckCell", 170, 64, 2000);
        b.pop().push("frames");
        b.comment("Percent chance per source at 3000, 5000, 10000 and 20000 blocks from the first spawn. Keep four numbers in each list and write them with a decimal point, such as 45.0");
        F_BARREL = curve(b, "barrel", 0.01, 0.10, 0.50, 1.0); F_CHEST = curve(b, "chest", 0.05, 0.50, 2.0, 4.0);
        F_WRECK = curve(b, "wreck", 0.5, 15, 35, 40); F_ISLAND = curve(b, "island", 2, 45, 60, 65);
        b.pop().push("weapons");
        CANNON_DMG = b.defineInRange("cannonDamage", 35.0, 0, 1000); HARPOON_DMG = b.defineInRange("harpoonDamage", 15.0, 0, 1000); BALLISTA_DMG = b.defineInRange("ballistaDamage", 25.0, 0, 1000);
        CANNON_RELOAD = b.defineInRange("cannonReloadTicks", 100, 1, 1200); HARPOON_RELOAD = b.defineInRange("harpoonReloadTicks", 60, 1, 1200); BALLISTA_RELOAD = b.defineInRange("ballistaReloadTicks", 50, 1, 1200);
        b.pop().push("boss");
        BREACH_MIN = b.comment("Seconds between special surface attacks").defineInRange("breachMinSeconds", 16, 5, 600); BREACH_MAX = b.defineInRange("breachMaxSeconds", 28, 5, 600);
        SHIP_HIT = b.comment("Structural damage of one direct ship attack").defineInRange("shipHit", 60.0, 0, 5000);
        LEVIATHAN_SIZE = b.comment("How large the Leviathan is, as a multiple of its normal size. Applies to its hit boxes and reach too").defineInRange("leviathanSize", 2.0, 0.5, 3.0);
        LEASH = b.comment("The Leviathan never gets further than this from the ship during the fight, in blocks").defineInRange("leashBlocks", 50, 24, 200);
        b.pop().push("legendary");
        b.comment("Percent chance per chest: below 4000 blocks from the first spawn, just past 4000, and from 10000 on. Keep three numbers in each list and write them with a decimal point, such as 45.0");
        L_ISLAND_MAIN = curve(b, "islandMain", 5, 30, 45); L_ISLAND = curve(b, "island", 1, 6, 10); L_WRECK_MAIN = curve(b, "wreckMain", 3, 18, 28); L_WRECK = curve(b, "wreck", 0.5, 4, 7);
        MAX_HEARTS = b.comment("Most extra hearts one player can gain from Tidal Hearts").defineInRange("maxExtraHearts", 20, 0, 500);
        b.pop();
        COMMON = b.build();

        ModConfigSpec.Builder c = new ModConfigSpec.Builder();
        c.push("volume");
        V_OCEAN = c.defineInRange("oceanAmbience", 1.0, 0, 1); V_WAVES = c.defineInRange("waves", 1.0, 0, 1); V_STORM = c.defineInRange("storms", 1.0, 0, 1);
        V_CREAK = c.defineInRange("shipDamage", 1.0, 0, 1); V_SAIL = c.defineInRange("sailingEquipment", 1.0, 0, 1); V_WEAPON = c.defineInRange("weapons", 1.0, 0, 1);
        V_HOOK = c.defineInRange("hooks", 1.0, 0, 1); V_BOSS = c.defineInRange("bossAudio", 1.0, 0, 1);
        c.pop().push("graphics");
        WAVES = c.comment("Draw the moving sea. Turning this off never changes physics").define("renderWaves", true);
        REFLECTIONS = c.define("screenSpaceReflections", true);
        CAMERA_ROCK = c.comment("Share of the deck's tilt applied to your camera").defineInRange("cameraRocking", 0.25, 0, 1);
        c.pop();
        CLIENT = c.build();
    }

    private static ModConfigSpec.ConfigValue<java.util.List<? extends Double>> curve(ModConfigSpec.Builder b, String n, double... v) {
        java.util.List<Double> d = java.util.Arrays.stream(v).boxed().toList();
        return b.defineList(n, d, () -> 0.0, o -> o instanceof Double x && x >= 0 && x <= 100);
    }

    private EOConfig() {}
}
