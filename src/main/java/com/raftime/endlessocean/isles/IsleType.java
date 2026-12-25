package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.build.Blueprint;
import com.raftime.endlessocean.isles.design.*;

/** The island kinds. Either a drawn design with the width of its grid, or (until it is ported) a height map with a radius range and a number of flat places. */
public enum IsleType {
    TIDELANDS(45, 85, 0, 0, Shapes::tidelands), SEA_STACKS(45, 90, 0, 0, Shapes::seaStacks), CORAL_ATOLL(60, 115, 0, 0, Shapes::atoll), MANGROVE_MAZE(70, 125, 0, 1, Shapes::mangroveMaze),
    GLACIER_SHARDS(55, 105, 0, 1, Shapes::glacier), CRESCENT_BAY(230, 0, 2, new CrescentBay()),
    VOLCANO(100, 175, 1, 2, Shapes::volcano), THE_MAW(95, 160, 1, 2, Shapes::maw), TERRACES(95, 165, 1, 3, Shapes::terraces), SPLIT_CANYON(105, 175, 1, 3, Shapes::splitCanyon),
    STEPPING_STONES(100, 170, 1, 1, Shapes::steppingStones), SUNDERED_GEODE(100, 150, 1, 2, Shapes::geode),
    SHATTERED_CROWN(350, 2, 3, new ShatteredCrown()), HANGING_ISLES(370, 2, 1, new HangingIsles()), SPIRAL_ARMS(360, 2, 2, new SpiralArms()), THE_SPINE(370, 2, 2, new TheSpine()),
    CONTINENT(836, 3, 16, new Continent()), FJORDLAND(600, 3, 12, new Fjordland()), INLAND_SEA(600, 3, 14, new InlandSea()), DRAGON_MOUNTAINS(510, 3, 12, new DragonMountains());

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
