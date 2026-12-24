package com.raftime.endlessocean.isles;

/** The island kinds, their radius in blocks and how many flat places are offered to the pack's structures. */
public enum IsleType {
    TIDELANDS(45, 85, 0, 0, Shapes::tidelands), SEA_STACKS(45, 90, 0, 0, Shapes::seaStacks), CORAL_ATOLL(60, 115, 0, 0, Shapes::atoll), MANGROVE_MAZE(70, 125, 0, 1, Shapes::mangroveMaze),
    GLACIER_SHARDS(55, 105, 0, 1, Shapes::glacier), CRESCENT_BAY(95, 150, 0, 2, Shapes::crescentBay),
    VOLCANO(100, 175, 1, 2, Shapes::volcano), THE_MAW(95, 160, 1, 2, Shapes::maw), TERRACES(95, 165, 1, 3, Shapes::terraces), SPLIT_CANYON(105, 175, 1, 3, Shapes::splitCanyon),
    STEPPING_STONES(100, 170, 1, 1, Shapes::steppingStones), SUNDERED_GEODE(100, 150, 1, 2, Shapes::geode),
    SHATTERED_CROWN(115, 200, 2, 2, Shapes::shatteredCrown), HANGING_ISLES(110, 200, 2, 1, Shapes::hangingIsles), SPIRAL_ARMS(125, 220, 2, 2, Shapes::spiralArms), THE_SPINE(140, 240, 2, 2, Shapes::spine),
    CONTINENT(480, 640, 3, 14, Shapes::continent), FJORDLAND(330, 480, 3, 9, Shapes::fjordland), INLAND_SEA(340, 500, 3, 9, Shapes::inlandSea), DRAGON_MOUNTAINS(320, 460, 3, 8, Shapes::dragonMountains);

    public final double min, max; public final int group, sites; final Shapes.Maker maker;
    IsleType(double min, double max, int group, int sites, Shapes.Maker m) { this.min = min; this.max = max; this.group = group; this.sites = sites; maker = m; }
    static final IsleType[][] GROUPS = new IsleType[4][];
    static { for (int g = 0; g < 4; g++) { int k = g; GROUPS[g] = java.util.Arrays.stream(values()).filter(t -> t.group == k).toArray(IsleType[]::new); } }
    public String title() { StringBuilder b = new StringBuilder(); for (String w : name().split("_")) b.append(b.isEmpty() ? "" : " ").append(w.charAt(0)).append(w.substring(1).toLowerCase(java.util.Locale.ROOT)); return b.toString(); }
}
