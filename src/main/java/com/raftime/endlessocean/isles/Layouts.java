package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.Layout.*;
import com.raftime.endlessocean.isles.Layout.Setting; // design2 has a Setting of its own, for villages
import com.raftime.endlessocean.isles.build.Blueprint;
import com.raftime.endlessocean.isles.design2.*;
import java.util.*;

/**
 * Everything that can stand on a place. A finished design gets one line in its section below and is used from then on, in regions nobody has seen yet;
 * the old design with the same number then steps back. What is not listed does not exist for the game. Lines may be added, never removed or renamed:
 * saves know layouts by key.
 */
public final class Layouts {
    private final Map<String, Layout> byKey = new LinkedHashMap<>();
    public Layouts(Collection<Layout> l) { for (Layout q : l) if (byKey.put(q.key(), q) != null) throw new IllegalArgumentException("two layouts called " + q.key()); }
    public Layout get(String key) { return byKey.get(key); }
    public Collection<Layout> all() { return Collections.unmodifiableCollection(byKey.values()); }
    /** What this version offers a world. Saves write it down, so a design that is let go later counts as new then. */
    public List<String> keys() { return byKey.values().stream().filter(l -> !(l.gen() == 1 ? RETIRED : HELD).contains(l.no())).map(Layout::key).toList(); }
    /** Registered, audited and to be had for tests (-Dt.layout), but not given to any world yet: too many seeds of them fail the audit, or their lead is still at them. */
    /** Designs of 2.0 that no longer come up, though their successor is not there yet: islands somebody has seen keep them. 94 Dragon Mountains: loose ice, pits, chests out of reach. 24, 91, 119, 121: loose blocks, decks without a way ashore or chests out of reach. */
    static final Set<Integer> RETIRED = Set.of(24, 91, 94, 119, 121);
    /** Designs with a village of their own, those of the briefs for 125 to 150 included. */
    static final Set<Integer> PEOPLED = Set.of(71, 72, 73, 74, 75, 76, 77, 78, 79, 80, 81, 82, 83, 84, 85, 86, 87, 88, 89, 90, 91, 92, 93, 96, 97, 98, 99, 100, 125, 126, 128, 130, 132, 133, 134, 136, 138, 140, 141, 142, 144, 146, 148, 149, 150, 151);
    /** The same two lists as 2.1.0-beta.1 had them. Never to be changed: they tell which design an island had that somebody saw then. When either list changes after a release, its state goes here the same way, with a new Ledger.RULE. */
    private static final Set<Integer> PEOPLED_2 = Set.of(71, 72, 73, 74, 75, 76, 77, 78, 81, 82, 85, 87, 89, 90, 91, 97, 98, 99, 100, 125, 126, 128, 130, 132, 133, 134, 136, 138, 140, 141, 142, 144, 146, 148, 149, 151), RETIRED_2 = Set.of(24, 91, 94, 119, 121);
    /** As 2.1.0 had it, with the rule 4. */
    private static final Set<Integer> PEOPLED_4 = Set.of(71, 72, 73, 74, 75, 76, 77, 78, 81, 82, 84, 85, 87, 88, 89, 90, 91, 92, 97, 98, 99, 100, 125, 126, 128, 130, 132, 133, 134, 136, 138, 140, 141, 142, 144, 146, 148, 149, 151);
    static Set<Integer> peopled(int rule) { return rule <= 2 ? PEOPLED_2 : rule <= 4 ? PEOPLED_4 : PEOPLED; }
    static Set<Integer> retired(int rule) { return rule <= 2 ? RETIRED_2 : RETIRED; }
    /** The Gilded Exchange: one near the start of every world, then about one place in forty. */
    static final int MARKET = 151;
    static final Set<Integer> HELD = Set.of(24, 68, 90, 93, 95, 96, 97, 100, 134, 135, 141, 148, 149, 150);
    /** How many kinds of islands a new Nether has: a number counts while its new or its old design is given. For tests. */
    public static int netherKinds() { return (int) game().all().stream().filter(l -> l.kind() == Layout.Kind.NETHER && !(HELD.contains(l.no()) && RETIRED.contains(l.no()))).mapToInt(Layout::no).distinct().count(); }

    /** grid = span and at least 24 blocks of slope on each side. Rebuilt designs keep the type of their forerunner, so old rules still find them. */
    public static Layout of(int no, String key, int span, int grid, Kind kind, Setting setting, Blueprint design) {
        IsleType t = IsleType.NEW; for (IsleType q : IsleType.values()) if (q.name().equalsIgnoreCase(key)) t = q; if (kind == Kind.PORTAL) t = IsleType.END_TEMPLE; return new Layout(no, key, span, grid, kind, setting, kind.sites, false, t, 2, design);
    }
    private static Layout old(int no, IsleType t, Kind k, Setting s) { return new Layout(no, "old/" + t.name().toLowerCase(Locale.ROOT), t.size, t.size, k, s, t.sites, false, t, 1, t.design); }

    /** The islands of 2.0. Closed list. */
    static List<Layout> old() {
        return List.of(old(21, IsleType.TIDELANDS, Kind.SMALL, Setting.TEMPERATE), old(22, IsleType.SEA_STACKS, Kind.SMALL, Setting.HIGHLAND), old(23, IsleType.CORAL_ATOLL, Kind.SMALL, Setting.REEF), old(24, IsleType.MANGROVE_MAZE, Kind.SMALL, Setting.MANGROVE), old(25, IsleType.GLACIER_SHARDS, Kind.SMALL, Setting.GLACIAL), old(26, IsleType.CRESCENT_BAY, Kind.SMALL, Setting.TEMPERATE),
            old(47, IsleType.VOLCANO, Kind.MEDIUM, Setting.ASH), old(48, IsleType.THE_MAW, Kind.MEDIUM, Setting.TEMPERATE), old(49, IsleType.TERRACES, Kind.MEDIUM, Setting.MANGROVE), old(50, IsleType.SPLIT_CANYON, Kind.MEDIUM, Setting.DESERT), old(51, IsleType.STEPPING_STONES, Kind.MEDIUM, Setting.REEF), old(52, IsleType.SUNDERED_GEODE, Kind.MEDIUM, Setting.CRYSTAL),
            old(71, IsleType.SHATTERED_CROWN, Kind.LARGE, Setting.HIGHLAND), old(72, IsleType.HANGING_ISLES, Kind.LARGE, Setting.TEMPERATE), old(73, IsleType.SPIRAL_ARMS, Kind.LARGE, Setting.REEF), old(74, IsleType.THE_SPINE, Kind.LARGE, Setting.HIGHLAND),
            old(91, IsleType.CONTINENT, Kind.GRAND, Setting.TEMPERATE), old(92, IsleType.FJORDLAND, Kind.GRAND, Setting.GLACIAL), old(93, IsleType.INLAND_SEA, Kind.GRAND, Setting.TEMPERATE), old(94, IsleType.DRAGON_MOUNTAINS, Kind.GRAND, Setting.GLACIAL),
            old(101, IsleType.HEART_OF_THE_TIDE, Kind.TRIAL, Setting.TEMPERATE), old(102, IsleType.STORMSPIRE, Kind.TRIAL, Setting.HIGHLAND), old(103, IsleType.DROWNED_FOUNDRY, Kind.TRIAL, Setting.ASH), old(104, IsleType.DIVERS_WELL, Kind.TRIAL, Setting.MANGROVE), old(105, IsleType.CAUSEWAY, Kind.TRIAL, Setting.HIGHLAND), old(106, IsleType.REEF_VAULT, Kind.TRIAL, Setting.REEF), old(107, IsleType.BROADSIDE_BASTION, Kind.TRIAL, Setting.TEMPERATE),
            old(113, IsleType.END_TEMPLE, Kind.PORTAL, Setting.END),
            old(117, IsleType.BASALT_SPIRES, Kind.NETHER, Setting.NETHER), old(118, IsleType.CRIMSON_BAY, Kind.NETHER, Setting.NETHER), old(119, IsleType.WARPED_CROWN, Kind.NETHER, Setting.NETHER), old(120, IsleType.MAGMA_PEAK, Kind.NETHER, Setting.NETHER), old(121, IsleType.THE_RIFT, Kind.NETHER, Setting.NETHER), old(122, IsleType.SOUL_TERRACES, Kind.NETHER, Setting.NETHER), old(123, IsleType.STILLED_WAVE, Kind.NETHER, Setting.NETHER), old(124, IsleType.NETHER_MAINLAND, Kind.NETHER, Setting.NETHER),
            old(0, IsleType.PROVING_GROUND, Kind.SMALL, Setting.TEMPERATE), old(0, IsleType.SETTLEMENT_GROUND, Kind.SMALL, Setting.TEMPERATE));
    }

    /** The register of 2.1. Example: of(108, "prism_chapel", 142, 190, Kind.TRIAL, Setting.GLACIAL, new PrismChapel()), with .withRare() for an extreme skyline and .withSites(n) for more or fewer building places. */
    private static List<Layout> register() {
        return List.of(
            // ---- skerries 1-20
            of(1, "the_last_mooring", 36, 92, Kind.SKERRY, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.TheLastMooring()),
            of(2, "whalebone_rest", 48, 104, Kind.SKERRY, Setting.DESERT, new com.raftime.endlessocean.isles.design2.WhaleboneRest()),
            of(3, "gulls_needle", 42, 98, Kind.SKERRY, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.GullsNeedle()),
            of(4, "sunken_orchard", 68, 124, Kind.SKERRY, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.SunkenOrchard()),
            of(5, "candlewick", 38, 94, Kind.SKERRY, Setting.ASH, new com.raftime.endlessocean.isles.design2.Candlewick()),
            of(6, "pearl_pocket", 52, 108, Kind.SKERRY, Setting.REEF, new com.raftime.endlessocean.isles.design2.PearlPocket()),
            of(7, "torn_pennant", 46, 102, Kind.SKERRY, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.TornPennant()),
            of(8, "foxfire_cairn", 56, 112, Kind.SKERRY, Setting.CRYSTAL, new com.raftime.endlessocean.isles.design2.FoxfireCairn()),
            of(9, "glassfin_shoal", 72, 128, Kind.SKERRY, Setting.REEF, new com.raftime.endlessocean.isles.design2.GlassfinShoal()),
            of(10, "turtleback", 64, 120, Kind.SKERRY, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.Turtleback()),
            of(11, "the_brass_ear", 44, 100, Kind.SKERRY, Setting.DESERT, new com.raftime.endlessocean.isles.design2.TheBrassEar()),
            of(12, "snowmelt_step", 60, 116, Kind.SKERRY, Setting.GLACIAL, new com.raftime.endlessocean.isles.design2.SnowmeltStep()),
            of(13, "the_ships_nail", 34, 90, Kind.SKERRY, Setting.ASH, new com.raftime.endlessocean.isles.design2.TheShipsNail()),
            of(14, "wishing_stones", 58, 114, Kind.SKERRY, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.WishingStones()),
            of(15, "frost_lantern", 48, 104, Kind.SKERRY, Setting.GLACIAL, new com.raftime.endlessocean.isles.design2.FrostLantern()),
            of(16, "salt_lyre", 74, 130, Kind.SKERRY, Setting.DESERT, new com.raftime.endlessocean.isles.design2.SaltLyre()),
            of(17, "mossbell", 50, 106, Kind.SKERRY, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.Mossbell()),
            of(18, "kelp_loom", 66, 122, Kind.SKERRY, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.KelpLoom()),
            of(19, "cinder_rose", 54, 110, Kind.SKERRY, Setting.ASH, new com.raftime.endlessocean.isles.design2.CinderRose()),
            of(20, "the_blue_hour", 80, 136, Kind.SKERRY, Setting.CRYSTAL, new com.raftime.endlessocean.isles.design2.TheBlueHour()),

            // ---- small 21-46
            of(21, "tidelands", 180, 250, Kind.SMALL, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.Tidelands()),
            of(22, "sea_stacks", 150, 218, Kind.SMALL, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.SeaStacks()),
            of(23, "coral_atoll", 230, 304, Kind.SMALL, Setting.REEF, new com.raftime.endlessocean.isles.design2.CoralAtoll()),
            of(24, "mangrove_maze", 220, 293, Kind.SMALL, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.MangroveMaze()),
            of(25, "glacier_shards", 210, 264, Kind.SMALL, Setting.GLACIAL, new com.raftime.endlessocean.isles.design2.GlacierShards()),
            of(26, "crescent_bay", 230, 286, Kind.SMALL, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.CrescentBay()),
            of(27, "inkcap_sound", 118, 184, Kind.SMALL, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.InkcapSound()),
            of(28, "mooncalf_cove", 156, 224, Kind.SMALL, Setting.REEF, new com.raftime.endlessocean.isles.design2.MooncalfCove()),
            of(29, "the_long_kiln", 132, 199, Kind.SMALL, Setting.DESERT, new com.raftime.endlessocean.isles.design2.TheLongKiln()),
            of(30, "rootbound_ferry", 180, 250, Kind.SMALL, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.RootboundFerry()),
            of(31, "crown_of_kites", 144, 212, Kind.SMALL, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.CrownOfKites()),
            of(32, "the_green_cataract", 192, 263, Kind.SMALL, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.TheGreenCataract()),
            of(33, "opal_quarry", 174, 244, Kind.SMALL, Setting.CRYSTAL, new com.raftime.endlessocean.isles.design2.OpalQuarry()),
            of(34, "the_sleeping_forge", 160, 229, Kind.SMALL, Setting.ASH, new com.raftime.endlessocean.isles.design2.TheSleepingForge()),
            of(35, "puffin_steps", 116, 182, Kind.SMALL, Setting.GLACIAL, new com.raftime.endlessocean.isles.design2.PuffinSteps()),
            of(36, "the_crooked_library", 196, 267, Kind.SMALL, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.TheCrookedLibrary()),
            of(37, "sunspoke_flats", 208, 280, Kind.SMALL, Setting.DESERT, new com.raftime.endlessocean.isles.design2.SunspokeFlats()),
            of(38, "needlewood", 142, 209, Kind.SMALL, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.Needlewood()),
            of(39, "the_coral_choir", 188, 259, Kind.SMALL, Setting.REEF, new com.raftime.endlessocean.isles.design2.TheCoralChoir()),
            of(40, "broken_hourglass", 152, 220, Kind.SMALL, Setting.DESERT, new com.raftime.endlessocean.isles.design2.BrokenHourglass()),
            of(41, "the_winter_garden", 202, 274, Kind.SMALL, Setting.GLACIAL, new com.raftime.endlessocean.isles.design2.TheWinterGarden()),
            of(42, "the_black_comb", 184, 254, Kind.SMALL, Setting.ASH, new com.raftime.endlessocean.isles.design2.TheBlackComb()),
            of(43, "tideglass_beacon", 136, 203, Kind.SMALL, Setting.CRYSTAL, new com.raftime.endlessocean.isles.design2.TideglassBeacon()),
            of(44, "sailmakers_refuge", 122, 188, Kind.SMALL, Setting.REEF, new com.raftime.endlessocean.isles.design2.SailmakersRefuge()),
            of(45, "white_antlers", 218, 291, Kind.SMALL, Setting.GLACIAL, new com.raftime.endlessocean.isles.design2.WhiteAntlers()),
            of(46, "the_crab_pots", 108, 173, Kind.SMALL, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.TheCrabPots()),

            // ---- medium 47-70
            of(47, "volcano", 280, 336, Kind.MEDIUM, Setting.ASH, new com.raftime.endlessocean.isles.design2.Volcano()),
            of(48, "the_maw", 240, 300, Kind.MEDIUM, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.TheMaw()),
            of(49, "terraces", 280, 336, Kind.MEDIUM, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.Terraces()),
            of(50, "split_canyon", 290, 346, Kind.MEDIUM, Setting.DESERT, new com.raftime.endlessocean.isles.design2.SplitCanyon()),
            of(51, "stepping_stones", 290, 336, Kind.MEDIUM, Setting.REEF, new com.raftime.endlessocean.isles.design2.SteppingStones()),
            of(52, "sundered_geode", 236, 284, Kind.MEDIUM, Setting.CRYSTAL, new com.raftime.endlessocean.isles.design2.SunderedGeode()),
            of(53, "spindrift_throat", 256, 304, Kind.MEDIUM, Setting.ASH, new com.raftime.endlessocean.isles.design2.SpindriftThroat()),
            of(54, "the_giants_teacup", 244, 292, Kind.MEDIUM, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.TheGiantsTeacup()),
            of(55, "stormsplit_cedar", 268, 316, Kind.MEDIUM, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.StormsplitCedar()),
            of(56, "the_red_thread", 296, 344, Kind.MEDIUM, Setting.DESERT, new com.raftime.endlessocean.isles.design2.TheRedThread()),
            of(57, "the_painters_delta", 282, 330, Kind.MEDIUM, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.ThePaintersDelta()),
            of(58, "clockmakers_bluff", 258, 306, Kind.MEDIUM, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.ClockmakersBluff()),
            of(59, "the_observatory_of_rain", 302, 381, Kind.MEDIUM, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.TheObservatoryOfRain()),
            of(60, "brine_cathedral", 278, 355, Kind.MEDIUM, Setting.REEF, new com.raftime.endlessocean.isles.design2.BrineCathedral()),
            of(61, "sledbreaker", 248, 323, Kind.MEDIUM, Setting.GLACIAL, new com.raftime.endlessocean.isles.design2.Sledbreaker()),
            of(62, "the_glass_forest", 264, 340, Kind.MEDIUM, Setting.CRYSTAL, new com.raftime.endlessocean.isles.design2.TheGlassForest()),
            of(63, "oyster_parliament", 276, 353, Kind.MEDIUM, Setting.REEF, new com.raftime.endlessocean.isles.design2.OysterParliament()),
            of(64, "pilgrims_burden", 288, 366, Kind.MEDIUM, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.PilgrimsBurden()),
            of(65, "the_winter_longhouse", 254, 329, Kind.MEDIUM, Setting.GLACIAL, new com.raftime.endlessocean.isles.design2.TheWinterLonghouse()),
            of(66, "dragonfly_fen", 246, 321, Kind.MEDIUM, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.DragonflyFen()),
            of(67, "the_ship_grave", 310, 389, Kind.MEDIUM, Setting.ASH, new com.raftime.endlessocean.isles.design2.TheShipGrave()),
            of(68, "the_orchard_of_doors", 272, 349, Kind.MEDIUM, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.TheOrchardOfDoors()),
            of(69, "scorpion_tail", 286, 364, Kind.MEDIUM, Setting.DESERT, new com.raftime.endlessocean.isles.design2.ScorpionTail()),
            of(70, "the_hollow_compass", 300, 379, Kind.MEDIUM, Setting.CRYSTAL, new com.raftime.endlessocean.isles.design2.TheHollowCompass()),

            // ---- large and grand 71-100
            of(71, "shattered_crown", 350, 398, Kind.LARGE, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.ShatteredCrown()),
            of(72, "hanging_isles", 370, 446, Kind.LARGE, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.HangingIsles()),
            of(73, "spiral_arms", 360, 408, Kind.LARGE, Setting.REEF, new com.raftime.endlessocean.isles.design2.SpiralArms()),
            of(74, "the_spine", 370, 418, Kind.LARGE, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.TheSpine()),
            of(75, "the_porcelain_fleet", 332, 380, Kind.LARGE, Setting.REEF, new com.raftime.endlessocean.isles.design2.ThePorcelainFleet()).withRare(),
            of(76, "nightbloom_basin", 396, 444, Kind.LARGE, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.NightbloomBasin()),
            of(77, "the_sand_organ", 416, 464, Kind.LARGE, Setting.DESERT, new com.raftime.endlessocean.isles.design2.TheSandOrgan()),
            of(78, "gallows_reach", 344, 392, Kind.LARGE, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.GallowsReach()),
            of(79, "the_empty_council", 388, 436, Kind.LARGE, Setting.GLACIAL, new com.raftime.endlessocean.isles.design2.TheEmptyCouncil()),
            of(80, "ember_viaduct", 428, 476, Kind.LARGE, Setting.ASH, new com.raftime.endlessocean.isles.design2.EmberViaduct()).withRare(),
            of(81, "honeycomb_head", 328, 376, Kind.LARGE, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.HoneycombHead()),
            of(82, "the_running_hills", 440, 488, Kind.LARGE, Setting.DESERT, new com.raftime.endlessocean.isles.design2.TheRunningHills()),
            of(83, "arrowfall", 356, 404, Kind.LARGE, Setting.CRYSTAL, new com.raftime.endlessocean.isles.design2.Arrowfall()).withRare(),
            of(84, "the_iron_orchard", 408, 456, Kind.LARGE, Setting.ASH, new com.raftime.endlessocean.isles.design2.TheIronOrchard()),
            of(85, "the_mariners_hands", 380, 428, Kind.LARGE, Setting.REEF, new com.raftime.endlessocean.isles.design2.TheMarinersHands()).withRare(),
            of(86, "mistral_roost", 368, 416, Kind.LARGE, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.MistralRoost()),
            of(87, "the_violet_fault", 404, 452, Kind.LARGE, Setting.CRYSTAL, new com.raftime.endlessocean.isles.design2.TheVioletFault()),
            of(88, "ricepaper_delta", 448, 496, Kind.LARGE, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.RicepaperDelta()),
            of(89, "the_star_calendar", 352, 400, Kind.LARGE, Setting.GLACIAL, new com.raftime.endlessocean.isles.design2.TheStarCalendar()),
            of(90, "the_flooded_theatre", 392, 440, Kind.LARGE, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.TheFloodedTheatre()),
            of(91, "continent", 704, 752, Kind.GRAND, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.Continent()),
            of(92, "fjordland", 600, 648, Kind.GRAND, Setting.GLACIAL, new com.raftime.endlessocean.isles.design2.Fjordland()),
            of(93, "inland_sea", 600, 648, Kind.GRAND, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.InlandSea()),
            of(94, "dragon_mountains", 510, 558, Kind.GRAND, Setting.GLACIAL, new com.raftime.endlessocean.isles.design2.DragonMountains()),
            of(95, "the_leviathans_wake", 656, 704, Kind.GRAND, Setting.REEF, new com.raftime.endlessocean.isles.design2.LeviathansWake()),
            of(96, "kingdom_of_the_last_rain", 704, 752, Kind.GRAND, Setting.DESERT, new com.raftime.endlessocean.isles.design2.KingdomOfTheLastRain()),
            of(97, "the_walking_forest", 664, 712, Kind.GRAND, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.WalkingForest()).withRare(),
            of(98, "the_red_meridian", 704, 752, Kind.GRAND, Setting.ASH, new com.raftime.endlessocean.isles.design2.TheRedMeridian()),
            of(99, "the_hollow_sky", 580, 656, Kind.GRAND, Setting.CRYSTAL, new com.raftime.endlessocean.isles.design2.TheHollowSky()),
            of(100, "the_city_of_seven_bridges", 816, 864, Kind.GRAND, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.TheCityOfSevenBridges()),

            // ---- trials 101-112
            of(101, "heart_of_the_tide", 216, 266, Kind.TRIAL, Setting.TEMPERATE, new HeartOfTheTide()),
            of(102, "stormspire", 180, 230, Kind.TRIAL, Setting.HIGHLAND, new Stormspire()),
            of(103, "drowned_foundry", 212, 262, Kind.TRIAL, Setting.ASH, new DrownedFoundry()),
            of(104, "divers_well", 184, 236, Kind.TRIAL, Setting.MANGROVE, new DiversWell()),
            of(105, "causeway", 236, 288, Kind.TRIAL, Setting.HIGHLAND, new Causeway()),
            of(106, "reef_vault", 208, 258, Kind.TRIAL, Setting.REEF, new ReefVault()),
            of(107, "broadside_bastion", 224, 276, Kind.TRIAL, Setting.TEMPERATE, new BroadsideBastion()),
            of(108, "prism_chapel", 142, 190, Kind.TRIAL, Setting.GLACIAL, new PrismChapel()),
            of(109, "sowers_stair", 268, 316, Kind.TRIAL, Setting.MANGROVE, new SowersStair()),
            of(110, "salt_weighhouse", 116, 166, Kind.TRIAL, Setting.DESERT, new SaltWeighhouse()),
            of(111, "moth_archive", 196, 246, Kind.TRIAL, Setting.CRYSTAL, new MothArchive()),
            of(112, "bellows_of_the_sun", 312, 362, Kind.TRIAL, Setting.ASH, new BellowsOfTheSun()),

            // ---- End Portals 113-116 and Nether 117-124
            of(113, "end_temple", 260, 308, Kind.PORTAL, Setting.END, new com.raftime.endlessocean.isles.design2.EndTemple()),
            of(114, "the_inverted_observatory", 284, 332, Kind.PORTAL, Setting.END, new com.raftime.endlessocean.isles.design2.TheInvertedObservatory()),
            of(115, "the_kings_keel", 320, 368, Kind.PORTAL, Setting.END, new com.raftime.endlessocean.isles.design2.TheKingsKeel()),
            of(116, "the_twin_sentinels", 248, 296, Kind.PORTAL, Setting.END, new com.raftime.endlessocean.isles.design2.TheTwinSentinels()),
            of(117, "basalt_spires", 200, 252, Kind.NETHER, Setting.NETHER, new com.raftime.endlessocean.isles.design2.BasaltSpires()),
            of(118, "crimson_bay", 220, 272, Kind.NETHER, Setting.NETHER, new com.raftime.endlessocean.isles.design2.CrimsonBay()),
            of(119, "warped_crown", 250, 300, Kind.NETHER, Setting.NETHER, new com.raftime.endlessocean.isles.design2.WarpedCrown()),
            of(120, "magma_peak", 260, 312, Kind.NETHER, Setting.NETHER, new com.raftime.endlessocean.isles.design2.MagmaPeak()),
            of(121, "the_rift", 250, 304, Kind.NETHER, Setting.NETHER, new com.raftime.endlessocean.isles.design2.TheRift()),
            of(122, "soul_terraces", 250, 300, Kind.NETHER, Setting.NETHER, new com.raftime.endlessocean.isles.design2.SoulTerraces()),
            of(123, "stilled_wave", 230, 280, Kind.NETHER, Setting.NETHER, new com.raftime.endlessocean.isles.design2.StilledWave()),
            of(124, "nether_mainland", 420, 440, Kind.NETHER, Setting.NETHER, new com.raftime.endlessocean.isles.design2.NetherMainland()).withSites(3),

            // ---- the owner's extra islands 125-150 and the market 151
            of(125, "the_net_menders", 146, 214, Kind.SMALL, Setting.REEF, new com.raftime.endlessocean.isles.design2.TheNetMenders()),
            of(126, "the_tea_steps", 152, 220, Kind.SMALL, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.TheTeaSteps()),
            of(127, "kettle_rock", 104, 169, Kind.SMALL, Setting.REEF, new com.raftime.endlessocean.isles.design2.KettleRock()),
            of(128, "the_overturned_hull", 142, 209, Kind.SMALL, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.TheOverturnedHull()),
            of(129, "the_sugarloaf", 118, 184, Kind.SMALL, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.TheSugarloaf()),
            of(130, "the_bird_market", 146, 214, Kind.SMALL, Setting.REEF, new com.raftime.endlessocean.isles.design2.TheBirdMarket()),
            of(131, "the_drumhead", 132, 199, Kind.SMALL, Setting.DESERT, new com.raftime.endlessocean.isles.design2.TheDrumhead()),
            of(132, "cork_cove", 166, 235, Kind.SMALL, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.CorkCove()),
            of(133, "the_high_stilts", 264, 312, Kind.MEDIUM, Setting.MANGROVE, new com.raftime.endlessocean.isles.design2.TheHighStilts()),
            of(134, "lavender_steps", 268, 316, Kind.MEDIUM, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.LavenderSteps()),
            of(135, "the_broken_dam", 272, 320, Kind.MEDIUM, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.TheBrokenDam()),
            of(141, "the_ladder_city", 400, 448, Kind.LARGE, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.LadderCity()),
            of(142, "canal_row", 372, 420, Kind.LARGE, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.CanalRow()),
            of(143, "the_marble_stairs", 384, 432, Kind.LARGE, Setting.HIGHLAND, new com.raftime.endlessocean.isles.design2.MarbleStairs()),
            of(148, "the_crown_harbour", 704, 752, Kind.GRAND, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.CrownHarbour()),
            of(149, "the_great_meander", 704, 752, Kind.GRAND, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.TheGreatMeander()),
            of(150, "the_fire_arc", 704, 752, Kind.GRAND, Setting.ASH, new com.raftime.endlessocean.isles.design2.FireArc()),
            of(151, "the_gilded_exchange", 256, 304, Kind.MEDIUM, Setting.TEMPERATE, new com.raftime.endlessocean.isles.design2.TheGildedExchange())
        );
    }
    /** Built when first asked for, after IsleType. */
    private static final class Holder { static final Layouts ALL; static { List<Layout> l = new ArrayList<>(old()); l.addAll(register()); ALL = new Layouts(l); } }
    public static Layouts game() { return Holder.ALL; }
}
