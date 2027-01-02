package com.raftime.endlessocean;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Gameplay tuning (server side, one file per install) and personal sound and graphics settings (client side). */
public final class EOConfig {
    public static final ModConfigSpec COMMON, CLIENT;
    public static final ModConfigSpec.BooleanValue RESPAWN_ON_SHIP, GRAVES_ABOARD, INTRO_FILM, INTRO;
    // navigation
    public static final ModConfigSpec.DoubleValue RUDDER_MAX, TURN_RATE, PADDLE_POWER, PADDLE_MAX;
    public static final ModConfigSpec.DoubleValue DIG_SHARE;
    public static final ModConfigSpec.IntValue ANCHOR_DROP, ANCHOR_RAISE;
    public static final ModConfigSpec.DoubleValue IMPACT_SPEED, SOFT_TOUCH, RAM_DAMAGE, RECOIL, WIND_SHIFT, ANCHOR_HOLD, FLOOD_RATE, DRAIN_RATE; public static final ModConfigSpec.BooleanValue FLOODING;
    // weather
    public static final ModConfigSpec.IntValue STORM_MIN, STORM_MAX, PEAK_MIN, PEAK_MAX, STORM_RAMP;
    public static final ModConfigSpec.DoubleValue CALM_MIN, CALM_MAX, STORM_SEA_MIN, STORM_SEA_MAX, BOSS_SEA, ROGUE_CHANCE, ROGUE_MIN, ROGUE_MAX;
    // storm danger
    public static final ModConfigSpec.DoubleValue STORM_DAMAGE, SLAM_DAMAGE, SAIL_TEAR, BOLT_HEARTS, BOLT_HULL;
    public static final ModConfigSpec.IntValue SLAM_MIN, SLAM_MAX, GUST_MIN, GUST_MAX, BOLT_MIN, BOLT_MAX, ROD_RADIUS;
    // rescue
    public static final ModConfigSpec.IntValue RESCUE_SECONDS, PORT_REACH, PORT_CALM; public static final ModConfigSpec.DoubleValue RESCUE_DISTANCE;
    // gathering
    public static final ModConfigSpec.BooleanValue CRATES; public static final ModConfigSpec.IntValue CRATE_MIN, CRATE_MAX; public static final ModConfigSpec.DoubleValue NET_MINUTES;
    // hooks
    public static final ModConfigSpec.BooleanValue HOOK_GRAPPLE, HOOK_HINT; public static final ModConfigSpec.DoubleValue HOOK_REACH, HOOK_REEL, HOOK_SWING;
    // upgrades and coins
    public static final ModConfigSpec.DoubleValue SPEED_PAPER, CANNON_PAPER, HULL_PAPER, CREW_PAPER, COIN_CHANCE, COIN_TRADER; public static final ModConfigSpec.IntValue SPEED_MOST, SPEED_CALM, CONFIG_VERSION, COIN_MIN, COIN_MAX;
    // weapons
    public static final ModConfigSpec.DoubleValue CANNON_DMG, HARPOON_DMG, BALLISTA_DMG;
    public static final ModConfigSpec.IntValue CANNON_RELOAD, HARPOON_RELOAD, BALLISTA_RELOAD;
    // boss
    public static final ModConfigSpec.IntValue BREACH_MIN, BREACH_MAX, LEASH; public static final ModConfigSpec.DoubleValue SHIP_HIT, LEVIATHAN_SIZE;
    public static final ModConfigSpec.IntValue MAX_HEARTS;
    // islands
    public static final ModConfigSpec.BooleanValue ISLE_EFFECTS; public static final ModConfigSpec.IntValue LAIR_DRAGONS, LAIR_DANGERS, LAIR_MILD, LAIRS_FROM, LAIRS_MILD_FROM;
    // creatures of other mods
    public static final ModConfigSpec.DoubleValue SERPENTS;
    // client
    public static final ModConfigSpec.BooleanValue WAVES; public static final ModConfigSpec.IntValue WAVE_RANGE; public static final ModConfigSpec.DoubleValue CAMERA_ROCK;
    public static final ModConfigSpec.BooleanValue HELM_VIEW, HELM_RECENTRE, HELM_REDUCE, HELM_HUD; public static final ModConfigSpec.DoubleValue HELM_DISTANCE, HELM_TIME, HELM_ZOOM; public static final ModConfigSpec.IntValue HELM_HINTS;
    public static final ModConfigSpec.BooleanValue M_EXIT, M_PIRATES, M_LEVIATHAN; public static final ModConfigSpec.DoubleValue MV_EXIT, MV_PIRATES, MV_LEVIATHAN;
    public static final ModConfigSpec.DoubleValue V_OCEAN, V_WAVES, V_STORM, V_CREAK, V_SAIL, V_WEAPON, V_HOOK, V_BOSS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        CONFIG_VERSION = b.comment("Written by the game: which changes of defaults this file has been through. Leave it as it is").defineInRange("configVersion", 1, 1, 1000);
        b.push("navigation");
        RUDDER_MAX = b.comment("How far the rudder blade is drawn swinging. Looks only, read by each player's own game; turnRate sets how fast the ship turns").defineInRange("rudderDegrees", 40.0, 1, 80);
        TURN_RATE = b.comment("Turn rate in degrees per second at full rudder and speed").defineInRange("turnRate", 16.0, 1, 90);
        PADDLE_POWER = b.comment("Speed a stroke adds to a small raft, blocks per second. Heavier ships gain less").defineInRange("paddlePower", 0.75, 0, 10);
        PADDLE_MAX = b.comment("Fastest speed paddles alone can reach").defineInRange("paddleMaxSpeed", 3.6, 0, 20);
        ANCHOR_DROP = b.comment("Ticks from the order until the iron bites. The ship sails on for so long").defineInRange("anchorDropTicks", 5, 1, 1200); ANCHOR_RAISE = b.comment("Ticks until the iron is back aboard. It lets go of the ship at once").defineInRange("anchorRaiseTicks", 30, 1, 1200);
        ANCHOR_HOLD = b.comment("How well an anchor holds. The pull goes by the weight of the ship, so that 250 does for a raft and for a flagship; 500 stops a ship about a third sooner, 125 lets her run on. Every further winch, up to four, adds as much again").defineInRange("anchorHold", 250.0, 1, 100000);
        WIND_SHIFT = b.comment("How much the shifting wind helps or hinders the sails, as a share of their pull. 0 keeps speeds steady").defineInRange("windShift", 0.15, 0, 0.9);
        IMPACT_SPEED = b.comment("Collisions that cost less speed than this do no damage, unless the ship is very heavy").defineInRange("impactDamageSpeed", 2.4, 0, 40);
        SOFT_TOUCH = b.comment("A player's ship that touches ground, a wreck or a pillar no faster than this, in blocks per second, is only scratched and never holed. Above it a blow costs more with the speed, one block at first and all it can from 8 on, or from 2 above this if that is more; knocks within ten seconds of each other count as one. 0: every blow counts in full").defineInRange("softTouchSpeed", 3.0, 0, 20);
        RAM_DAMAGE = b.comment("Multiplies damage from ramming and running aground").defineInRange("ramDamage", 1.0, 0, 10);
        RECOIL = b.comment("How hard a ship feels its own weapons").defineInRange("recoil", 1.0, 0, 10);
        b.pop().push("flooding");
        FLOODING = b.comment("Holes below the water line let the sea in").define("flooding", true);
        FLOOD_RATE = b.comment("Water that comes in through one hole a block deep, in blocks per second").defineInRange("floodRate", 0.35, 0, 20);
        DRAIN_RATE = b.comment("Water that leaves a ship once its holes are closed, in blocks per second. Everybody aboard adds half as much again").defineInRange("drainRate", 0.8, 0, 100);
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
        RESPAWN_ON_SHIP = b.comment("Who dies comes back on the ship of their own or their team they were last aboard. When she is stored, sunk or gone, at their bed").define("respawnOnShip", true);
        GRAVES_ABOARD = b.comment("Graves and dropped things of those who die aboard or at sea come to the deck of their ship, or to the surface when there is none. Works with grave mods that set the grave where the player died").define("gravesOnShip", true);
        b.pop().push("port");
        PORT_REACH = b.comment("How far from a Port Bench a free berth is looked for, in blocks").defineInRange("berthReach", 400, 50, 2000);
        PORT_CALM = b.comment("Seconds after a fight before a ship can be stored or summoned").defineInRange("calmSeconds", 30, 0, 3600);
        b.pop().push("gathering");
        CRATES = b.comment("Now and then a crate of ship's stores drifts on the open sea ahead of a ship under way").define("floatingCrates", true);
        CRATE_MIN = b.comment("Shortest and longest time under sail between two crates, in minutes. A ship at rest never gets one").defineInRange("crateMinMinutes", 20, 1, 1440); CRATE_MAX = b.defineInRange("crateMaxMinutes", 30, 1, 1440);
        NET_MINUTES = b.comment("Minutes under way in which one collection net catches something. More than four nets on one ship share the catch of four. 0 turns it off").defineInRange("netMinutes", 4.0, 0, 1440);
        b.pop().push("grapple");
        HOOK_GRAPPLE = b.comment("Hooks bite into blocks and ships and pull their thrower, who can swing from them. Off: they only stop there, as before, and hold on the copper of old temples").define("hookGrapple", true);
        HOOK_REACH = b.comment("Multiplies the longest rope one can swing from: 26 blocks for a wooden hook, 36 iron, 46 diamond, 62 for the Long Arm").defineInRange("hookReach", 1.0, 0.2, 2);
        HOOK_REEL = b.comment("Multiplies how fast a rope winds its thrower in, and with it the top speed").defineInRange("hookReelSpeed", 1.0, 0.2, 2);
        HOOK_SWING = b.comment("Multiplies how much leaning adds to a swing").defineInRange("hookSwing", 1.0, 0, 4);
        b.pop().push("upgrades");
        SPEED_PAPER = b.comment("What each speed paper adds to a ship's normal speed, as a share. 100 of them at 0.025 make her three and a half times as fast, and the world has to load ahead of the bow: more than that is not tested").defineInRange("speedPaper", 0.025, 0, 0.05);
        SPEED_CALM = b.comment("How many of a ship's speed papers work at most, 0 lets none work. All others are kept aboard and shown in the menu, but add nothing").defineInRange("calmSpeedPapers", 100, 0, 100);
        SPEED_MOST = b.comment("Most speed papers one ship takes. The other kinds have no limit").defineInRange("speedPapersMost", 100, 0, 100);
        CANNON_PAPER = b.comment("What each paper adds to the damage of the ship's guns, without end").defineInRange("cannonPaper", 0.05, 0, 10);
        HULL_PAPER = b.comment("What each paper adds to the damage every block of the ship bears, without end").defineInRange("hullPaper", 0.05, 0, 10);
        CREW_PAPER = b.comment("What each paper adds to the health and the blows of the crew, without end").defineInRange("crewPaper", 0.05, 0, 10);
        b.pop().push("coins");
        COIN_CHANCE = b.comment("Share of all chests with gold coins in them, on islands, in wrecks and in structures. The chests of trials never have any").defineInRange("coinChance", 0.34, 0, 1);
        COIN_TRADER = b.comment("How often a wandering trader is a travelling coin trader, who has two of the upgrade papers for gold coins").defineInRange("coinTraderChance", 0.2, 0, 1);
        COIN_MIN = b.comment("Fewest and most coins in such a chest").defineInRange("coinMin", 1, 1, 64); COIN_MAX = b.defineInRange("coinMax", 3, 1, 64);
        b.pop().push("weapons");
        CANNON_DMG = b.defineInRange("cannonDamage", 35.0, 0, 1000); HARPOON_DMG = b.defineInRange("harpoonDamage", 15.0, 0, 1000); BALLISTA_DMG = b.defineInRange("ballistaDamage", 25.0, 0, 1000);
        CANNON_RELOAD = b.defineInRange("cannonReloadTicks", 100, 1, 1200); HARPOON_RELOAD = b.defineInRange("harpoonReloadTicks", 60, 1, 1200); BALLISTA_RELOAD = b.defineInRange("ballistaReloadTicks", 50, 1, 1200);
        b.pop().push("boss");
        BREACH_MIN = b.comment("Seconds between special surface attacks").defineInRange("breachMinSeconds", 16, 5, 600); BREACH_MAX = b.defineInRange("breachMaxSeconds", 28, 5, 600);
        SHIP_HIT = b.comment("Structural damage of one direct ship attack").defineInRange("shipHit", 60.0, 0, 5000);
        LEVIATHAN_SIZE = b.comment("How large the Leviathan that guards the End temple is, as a multiple of its normal size. Applies to its hit boxes and reach too. All other Leviathans keep Cataclysm's size").defineInRange("leviathanSize", 2.0, 0.5, 3.0);
        LEASH = b.comment("The Leviathan never gets further than this from the ship during the fight, in blocks").defineInRange("leashBlocks", 50, 24, 200);
        b.pop().push("hearts");
        MAX_HEARTS = b.comment("Most extra hearts one player can gain from Tidal Hearts").defineInRange("maxExtraHearts", 20, 0, 500);
        b.pop().push("islands");
        ISLE_EFFECTS = b.comment("Smoke, steam, spray, fireflies and glints at special places on the islands. Particles only, sent to players near them").define("effects", true);
        LAIR_DRAGONS = b.comment("Ice and Fire away from The Other: one dragon's roost or cave to this many large and huge islands. 0 = none. These settings change only islands nobody has seen").defineInRange("islandsPerDragonLair", 70, 0, 100000);
        LAIR_DANGERS = b.comment("The same for hydras, cyclopes, gorgons, sirens and mausoleums taken together").defineInRange("islandsPerMonsterLair", 70, 0, 100000); LAIR_MILD = b.comment("The same for pixie villages and graveyards taken together").defineInRange("islandsPerMildLair", 40, 0, 100000);
        LAIRS_FROM = b.comment("How far from the start the dangerous ones begin, in blocks, and how far the pixies and graveyards").defineInRange("lairsFrom", 6000, 1000, 100000); LAIRS_MILD_FROM = b.defineInRange("mildLairsFrom", 3000, 1000, 100000);
        b.pop().push("creatures");
        SERPENTS = b.comment("How many of the sea serpents of Ice and Fire Community Edition that nature would bring do appear. 0.2 is every fifth one, 1 leaves them as that mod has them, 0 keeps them all away. Counts for chunks made from now on; serpents that are there stay, and summoned, bred ones and those from eggs and spawners always come").defineInRange("seaSerpentShare", 0.2, 0, 1);
        b.pop();
        b.push("echoes"); DIG_SHARE = b.comment("Relics of our sixty Echoes under the brush at the dig sites of the Echo Warrior mod: 1 as often as the mod's own relics lie in ordinary blocks there, 0 never. The mod's own stay as likely as they are").defineInRange("digShare", 1.0, 0, 5); b.pop();
        b.push("intro"); INTRO_FILM = b.comment("Show the opening film to every player who comes into this world for the first time. Nobody can be hurt while it runs").define("openingFilm", true); b.pop();
        COMMON = b.build();

        ModConfigSpec.Builder c = new ModConfigSpec.Builder();
        INTRO = c.comment("Show the opening film the first time you come into a world. Off: such worlds begin at once, and it does not come later either").define("intro", true);
        c.push("volume");
        V_OCEAN = c.defineInRange("oceanAmbience", 1.0, 0, 1); V_WAVES = c.defineInRange("waves", 1.0, 0, 1); V_STORM = c.defineInRange("storms", 1.0, 0, 1);
        V_CREAK = c.defineInRange("shipDamage", 1.0, 0, 1); V_SAIL = c.defineInRange("sailingEquipment", 1.0, 0, 1); V_WEAPON = c.defineInRange("weapons", 1.0, 0, 1);
        V_HOOK = c.defineInRange("hooks", 1.0, 0, 1); V_BOSS = c.defineInRange("bossAudio", 1.0, 0, 1);
        c.pop().push("music");
        M_EXIT = c.comment("Music by Derelictive. Great Exit builds up while you are on a ship at the spawn island and breaks free once you are 30 blocks out").define("greatExit", true); MV_EXIT = c.defineInRange("greatExitVolume", 1.0, 0, 1);
        M_PIRATES = c.comment("One of four pieces plays while an enemy ship is attacking you").define("pirateBattle", true); MV_PIRATES = c.defineInRange("pirateBattleVolume", 1.0, 0, 1);
        M_LEVIATHAN = c.comment("Plays during the fight with the guardian of the End temple").define("leviathanFight", true); MV_LEVIATHAN = c.defineInRange("leviathanFightVolume", 1.0, 0, 1);
        c.pop().push("graphics");
        WAVES = c.comment("Draw the moving sea. Turning this off never changes physics").define("renderWaves", true);
        WAVE_RANGE = c.comment("How far from you the waves are drawn, in chunks. Water further out lies still").defineInRange("waveRange", 8, 4, 12);
        CAMERA_ROCK = c.comment("Share of the deck's tilt applied to your camera").defineInRange("cameraRocking", 0.25, 0, 1);
        c.pop().push("hints");
        HOOK_HINT = c.comment("Show the grapple's keys the next time a hook bites. Turns itself off").define("hookHint", true);
        c.pop().push("helm");
        HELM_VIEW = c.comment("Rise to a bird's-eye view of the whole ship when you take the wheel. The mouse wheel goes from far off to right behind the helmsman and on into your own eyes; the key that changes the perspective (F5) does that at once").define("birdsEyeView", true);
        HELM_DISTANCE = c.comment("Distance of that view. 1 frames the ship, whatever its size").defineInRange("viewDistance", 1.0, 0.5, 2);
        HELM_TIME = c.comment("Seconds the camera takes on its way up").defineInRange("viewSeconds", 1.2, 0.2, 5);
        HELM_RECENTRE = c.comment("Turn the view back behind the ship after you have steered for a moment").define("viewReturns", true);
        HELM_REDUCE = c.comment("Shorter ways, no swinging after turns and no widening with speed").define("reduceMotion", false);
        HELM_HUD = c.comment("Show speed, heading, sails, anchor and leaks while you hold the wheel").define("helmDisplay", true);
        HELM_ZOOM = c.comment("Where you last left the mouse wheel: -1 right behind the helmsman, 0 the whole ship, 1 far off. Remembered by the game").defineInRange("lastZoom", 0.0, -1, 1);
        HELM_HINTS = c.comment("How often the keys have been shown at the wheel. They are shown three times; set this to 0 to see them again").defineInRange("hintsShown", 0, 0, 3);
        c.pop();
        CLIENT = c.build();
    }

    private EOConfig() {}
}
