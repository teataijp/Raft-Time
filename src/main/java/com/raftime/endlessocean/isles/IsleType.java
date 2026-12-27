package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.build.Blueprint;
import com.raftime.endlessocean.isles.design.*;

/** The kinds of place the chart knows, each with the design it was made for in 2.0; what stands there now is Isle.plan(). Either a drawn design with the width of its grid, or (until it is ported) a height map with a radius range and a number of flat places. */
public enum IsleType {
    TIDELANDS(180, 0, 0, new Tidelands()), SEA_STACKS(150, 0, 0, new SeaStacks()), CORAL_ATOLL(230, 0, 0, new CoralAtoll()), MANGROVE_MAZE(220, 0, 1, new MangroveMaze()),
    GLACIER_SHARDS(210, 0, 1, new GlacierShards()), CRESCENT_BAY(230, 0, 2, new CrescentBay()),
    VOLCANO(280, 1, 2, new Volcano()), THE_MAW(240, 1, 2, new TheMaw()), TERRACES(280, 1, 3, new Terraces()), SPLIT_CANYON(290, 1, 3, new SplitCanyon()),
    STEPPING_STONES(290, 1, 1, new SteppingStones()), SUNDERED_GEODE(236, 1, 2, new SunderedGeode()),
    SHATTERED_CROWN(350, 2, 3, new ShatteredCrown()), HANGING_ISLES(370, 2, 1, new HangingIsles()), SPIRAL_ARMS(360, 2, 2, new SpiralArms()), THE_SPINE(370, 2, 2, new TheSpine()),
    CONTINENT(836, 3, 16, new Continent()), FJORDLAND(600, 3, 12, new Fjordland()), INLAND_SEA(600, 3, 14, new InlandSea()), DRAGON_MOUNTAINS(510, 3, 12, new DragonMountains()),
    HEART_OF_THE_TIDE(216, 4, 0, new HeartOfTheTide()), STORMSPIRE(180, 5, 0, new Stormspire()), DROWNED_FOUNDRY(212, 5, 0, new DrownedFoundry()), DIVERS_WELL(184, 5, 0, new DiversWell()), CAUSEWAY(236, 5, 0, new Causeway()), REEF_VAULT(208, 5, 0, new ReefVault()), BROADSIDE_BASTION(224, 5, 0, new BroadsideBastion()),
    BASALT_SPIRES(200, 6, 1, new BasaltSpires()), CRIMSON_BAY(220, 6, 1, new CrimsonBay()), WARPED_CROWN(250, 6, 1, new WarpedCrown()), MAGMA_PEAK(260, 6, 1, new MagmaPeak()), THE_RIFT(250, 6, 2, new TheRift()), SOUL_TERRACES(250, 6, 1, new SoulTerraces()), STILLED_WAVE(230, 6, 1, new StilledWave()),
    NETHER_MAINLAND(420, 7, 3, new NetherMainland()), END_TEMPLE(260, 8, 0, new EndTemple()),
    /** Only in test worlds. */
    PROVING_GROUND(180, 8, 0, new ProvingGround()),
    /** Not a kind of place: what Isle.type() says for the designs of 2.1 that had no forerunner. */
    NEW(0, 8, 0, null),
    /** Only in test worlds. */
    SETTLEMENT_GROUND(600, 8, 0, new com.raftime.endlessocean.isles.design2.SettlementGround());

    /** Groups: 0 small, 1 medium, 2 clusters, 3 huge, 4 the common temple, 5 the rare temples, 6 Nether, 7 huge Nether, 8 set apart (placed by name). */
    private static final int COUNT = 9;
    public final double min, max; public final int group, sites, size; final Shapes.Maker maker; public final Blueprint design;
    IsleType(double min, double max, int group, int sites, Shapes.Maker m) { this.min = min; this.max = max; this.group = group; this.sites = sites; maker = m; design = null; size = 0; }
    /** size = width of the design's grid; sites = how many flat places are looked for when the design names none. */
    IsleType(int size, int group, int sites, Blueprint d) { min = max = size / 2.; this.group = group; this.sites = sites; maker = null; design = d; this.size = size; }
    static final IsleType[][] GROUPS = new IsleType[COUNT][];
    static { for (int g = 0; g < COUNT; g++) { int k = g; GROUPS[g] = java.util.Arrays.stream(values()).filter(t -> t.group == k).toArray(IsleType[]::new); } }
    public static IsleType[] group(int g) { return GROUPS[g].clone(); }
    public String title() { StringBuilder b = new StringBuilder(); for (String w : name().split("_")) b.append(b.isEmpty() ? "" : " ").append(w.charAt(0)).append(w.substring(1).toLowerCase(java.util.Locale.ROOT)); return b.toString(); }
}
