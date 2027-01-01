package com.raftime.endlessocean.isles.build;

/**
 * Every material a design may use, in the order of the design kit's MATS table (the ids are the same).
 * kind: 0 air, 1 solid, 2 fluid, 3 glowing, 4 leafy (does not count as ground).
 * block: the game's own unless a name space is given.
 * use:  N left to the pack's own biome and surface rules, C rock with character (placed where it can be seen), B always placed.
 */
public enum Mat {
    AIR(0x000000,0,'N',"air"), STONE(0x80807E,1,'N',"stone"), ANDESITE(0x8A8C8A,1,'C',"andesite"), DEEPSLATE(0x4E4E54,1,'C',"deepslate"), TUFF(0x6C6E66,1,'C',"tuff"), 
    CALCITE(0xE0E2DC,1,'C',"calcite"), DRIPSTONE(0x866B5C,1,'C',"dripstone_block"), BASALT(0x505058,1,'C',"basalt"), BLACKSTONE(0x302A34,1,'C',"blackstone"), 
    OBSIDIAN(0x1A1428,1,'C',"obsidian"), MAGMA(0xD65C18,3,'C',"magma_block"), LAVA(0xFF7E18,3,'N',"lava"), SAND(0xE2D4A0,1,'N',"sand"), 
    SANDSTONE(0xD8C894,1,'C',"sandstone"), RED_SAND(0xC46A2C,1,'C',"red_sand"), TERRACOTTA(0xAA6244,1,'C',"terracotta"), 
    TERRACOTTA_ORANGE(0xB25C2C,1,'C',"orange_terracotta"), TERRACOTTA_YELLOW(0xC48E36,1,'C',"yellow_terracotta"), TERRACOTTA_WHITE(0xD6B8A4,1,'C',"white_terracotta"), 
    TERRACOTTA_BROWN(0x5C3E2C,1,'C',"brown_terracotta"), MUD(0x423E42,1,'C',"mud"), CLAY(0xA0A6B4,1,'C',"clay"), GRAVEL(0x86807E,1,'C',"gravel"), 
    DIRT(0x866042,1,'N',"dirt"), PODZOL(0x70522A,1,'C',"podzol"), PATH(0x9C824A,1,'B',"dirt_path"), MOSS(0x5C742E,1,'C',"moss_block"), MYCELIUM(0x76686E,1,'N',"mycelium"), 
    GRASS(0x6EA046,1,'N',"grass_block"), GRASS_LUSH(0x4E9E30,1,'N',"grass_block"), GRASS_DRY(0xB8AC58,1,'N',"grass_block"), GRASS_COLD(0x86A67E,1,'N',"grass_block"), 
    GRASS_CHERRY(0x8CC262,1,'N',"grass_block"), GRASS_DARK(0x4A7036,1,'N',"grass_block"), SNOW(0xF2F7FA,1,'N',"snow_block"), ICE(0xA0C0F8,1,'C',"ice"), 
    PACKED_ICE(0x8CB2F4,1,'C',"packed_ice"), BLUE_ICE(0x70A4FA,1,'C',"blue_ice"), LOG(0x685232,1,'B',"oak_log"), LOG_DARK(0x3C2C1C,1,'B',"dark_oak_log"), 
    LOG_PALE(0xD4D0C4,1,'B',"birch_log"), LOG_CHERRY(0x3E262C,1,'B',"cherry_log"), PLANKS(0xA68450,1,'B',"oak_planks"), PLANKS_DARK(0x48321C,1,'B',"dark_oak_planks"), 
    PLANKS_RED(0x763630,1,'B',"mangrove_planks"), LEAVES(0x3E7A2A,4,'B',"oak_leaves"), LEAVES_JUNGLE(0x2C861E,4,'B',"jungle_leaves"), 
    LEAVES_PINE(0x2C5436,4,'B',"spruce_leaves"), LEAVES_CHERRY(0xF0ACCA,4,'B',"cherry_leaves"), LEAVES_AUTUMN(0xCE6C26,4,'B',"endlessocean:autumn_leaves"), 
    LEAVES_GOLD(0xDEAC34,4,'B',"endlessocean:golden_leaves"), LEAVES_ACACIA(0x7E8C34,4,'B',"acacia_leaves"), LEAVES_PALE(0xB2BAA8,4,'B',"azalea_leaves"), 
    BAMBOO(0x74A032,4,'B',"bamboo_block"), FLOWERS(0xE66060,4,'B',"poppy"), WHEAT(0xD6BA54,4,'B',"endlessocean:dry_grass"), VINE(0x3A6E24,4,'B',"vine"), 
    WATER(0x2864AA,2,'N',"water"), CORAL_PINK(0xE25C9E,1,'C',"brain_coral_block"), CORAL_BLUE(0x345CD8,1,'C',"tube_coral_block"), 
    CORAL_YELLOW(0xE8CE40,1,'C',"horn_coral_block"), CORAL_RED(0xBE2A30,1,'C',"fire_coral_block"), KELP(0x42762C,4,'B',"kelp_plant"), 
    PRISMARINE(0x62A696,1,'B',"prismarine"), PRISMARINE_DARK(0x345C4E,1,'B',"dark_prismarine"), PRISMARINE_BRICK(0x6AB4A6,1,'B',"prismarine_bricks"), 
    SEA_LANTERN(0xBEE8E0,3,'B',"sea_lantern"), BRICK(0x7E7C7A,1,'B',"stone_bricks"), BRICK_MOSSY(0x6A7A5E,1,'B',"mossy_stone_bricks"), 
    BRICK_DEEP(0x44444A,1,'B',"deepslate_bricks"), BRICK_BLACK(0x342E3A,1,'B',"polished_blackstone_bricks"), BRICK_NETHER(0x32181E,1,'B',"nether_bricks"), 
    BRICK_RED(0x5C0E12,1,'B',"red_nether_bricks"), BRICK_END(0xDEE4A6,1,'B',"end_stone_bricks"), PURPUR(0xAC7EAC,1,'B',"purpur_block"), 
    QUARTZ(0xEEE8E0,1,'B',"smooth_quartz"), GOLD(0xFAD240,1,'B',"gold_block"), COPPER(0xC06C50,1,'B',"waxed_exposed_copper"), 
    VERDIGRIS(0x54A688,1,'B',"waxed_oxidized_copper"), IRON(0xDEDEDE,1,'B',"iron_block"), DIAMOND(0x6CECE2,1,'B',"diamond_block"), 
    AMETHYST(0x9268CC,1,'B',"amethyst_block"), GLOWSTONE(0xFFD682,3,'B',"glowstone"), LANTERN(0xFFBE60,3,'B',"lantern"), SOUL_FIRE(0x56E0E8,3,'B',"soul_lantern"), 
    PORTAL(0x28E8BE,3,'B',"sea_lantern"), TORCH(0xFFC85C,3,'B',"torch"), BONE(0xE4E0CC,1,'C',"bone_block"), WOOL_WHITE(0xEAECEC,1,'B',"white_wool"), 
    WOOL_RED(0xA42824,1,'B',"red_wool"), WOOL_BLUE(0x363CA0,1,'B',"blue_wool"), CHEST(0xB07628,1,'B',"chest"), NETHERRACK(0x723232,1,'C',"netherrack"), 
    CRIMSON(0x941C20,1,'C',"crimson_nylium"), WARPED(0x1A7A70,1,'C',"warped_nylium"), CRIMSON_CAP(0x820608,4,'B',"nether_wart_block"), 
    WARPED_CAP(0x168886,4,'B',"warped_wart_block"), SHROOMLIGHT(0xFA9C4E,3,'B',"shroomlight"), CRIMSON_STEM(0x642C44,1,'B',"crimson_stem"), 
    WARPED_STEM(0x346C6A,1,'B',"warped_stem"), SOUL_SAND(0x544034,1,'C',"soul_sand"), END_STONE(0xDEE0A8,1,'C',"end_stone"),
    /* not in the Python kit; add new ones at the end only, at most 112 in all */ HONEYCOMB(0xE5941D,1,'B',"honeycomb_block"), GLASS_BLUE(0x9CC8EC,1,'B',"light_blue_stained_glass");

    public final int rgb, kind; public final char use; public final byte id; public final String block;
    Mat(int rgb, int kind, char use, String block) { this.rgb = rgb; this.kind = kind; this.use = use; this.block = block; id = (byte) ordinal(); }
    private static final Mat[] ALL = values();
    /** Kind of every id, for tight loops. */
    static final byte[] KIND = new byte[256];
    static { for (Mat m : ALL) KIND[m.ordinal()] = (byte) m.kind; }
    public static Mat of(int id) { return ALL[id]; }
    /** By the name used in the Python designs: "leaves_gold". */
    public static Mat of(String name) { return valueOf(name.toUpperCase(java.util.Locale.ROOT)); }
    public static int kind(int id) { return KIND[id]; }
    /** Lookup table: set(STONE, TUFF)[id] is true for those two. */
    public static boolean[] set(Mat... m) { boolean[] b = new boolean[256]; for (Mat q : m) b[q.ordinal()] = true; return b; }
}
