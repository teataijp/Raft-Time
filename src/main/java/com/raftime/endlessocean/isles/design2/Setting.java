package com.raftime.endlessocean.isles.design2;

import java.util.*;

/**
 * The eight ways people build on the islands: what every part of a house is made of. Forms (piles, banks, vaults, terraces) are in the plans themselves.
 * roof/step/wood are families: "spruce" gives spruce_stairs and spruce_slab; roofF is the full block of the roof family.
 */
public enum Setting {
    TEMPERATE("plains", "base=cobblestone base2=mossy_cobblestone low=cobblestone post=oak_log beam=stripped_oak_log wall=calcite wall2=white_terracotta floor=spruce_planks roof=spruce roofF=spruce_planks roof2=dark_oak roof2F=dark_oak_planks wood=spruce pane=glass_pane path=gravel path2=cobblestone tree=oak lstep=cobblestone step=cobblestone rail=cobblestone_wall pile=spruce_log flue=bricks beds=red,blue,green cloth=blue,white"),
    TROPICAL("jungle", "base=smooth_sandstone base2=sandstone low=smooth_sandstone post=jungle_log beam=stripped_jungle_log wall=bamboo_planks wall2=bamboo_mosaic floor=jungle_planks roof=bamboo_mosaic roofF=bamboo_mosaic roof2=jungle roof2F=jungle_planks wood=jungle pane=air path=sand path2=smooth_sandstone tree=jungle lstep=smooth_sandstone step=smooth_sandstone rail=bamboo_fence pile=jungle_log flue=mud_bricks beds=cyan,yellow,lime cloth=cyan,yellow"),
    MANGROVE("swamp", "base=mud_bricks base2=packed_mud low=mangrove_planks post=mangrove_log beam=stripped_mangrove_log wall=packed_mud wall2=mangrove_planks floor=mangrove_planks roof=spruce roofF=spruce_planks roof2=mangrove roof2F=mangrove_planks wood=mangrove pane=brown_stained_glass_pane path=packed_mud path2=muddy_mangrove_roots tree=mangrove lstep=mud_brick step=mud_brick rail=mangrove_fence pile=mangrove_log flue=mud_bricks beds=green,brown,orange cloth=green,orange"),
    GLACIAL("snow", "base=cobbled_deepslate base2=deepslate_bricks low=stone_bricks post=spruce_log beam=stripped_spruce_log wall=spruce_planks wall2=stripped_spruce_wood floor=spruce_planks roof=dark_oak roofF=dark_oak_planks roof2=spruce roof2F=spruce_planks wood=spruce pane=light_blue_stained_glass_pane path=cobbled_deepslate path2=deepslate_bricks tree=spruce lstep=cobbled_deepslate step=cobbled_deepslate rail=cobbled_deepslate_wall pile=spruce_log flue=deepslate_bricks beds=light_blue,white,gray cloth=light_blue,white"),
    VOLCANIC("plains", "base=blackstone base2=basalt low=blackstone post=polished_basalt beam=polished_basalt wall=polished_blackstone_bricks wall2=cracked_polished_blackstone_bricks floor=polished_andesite roof=deepslate_tile roofF=deepslate_tiles roof2=polished_blackstone_brick roof2F=polished_blackstone_bricks wood=dark_oak pane=orange_stained_glass_pane path=polished_blackstone_bricks path2=cracked_polished_blackstone_bricks tree=dead lstep=polished_blackstone_brick step=blackstone rail=blackstone_wall pile=polished_blackstone flue=bricks beds=black,red,orange cloth=red,black"),
    DESERT("desert", "base=sandstone base2=smooth_sandstone low=cut_sandstone post=chiseled_sandstone beam=stripped_acacia_log wall=smooth_sandstone wall2=white_terracotta floor=smooth_red_sandstone roof=smooth_sandstone roofF=smooth_sandstone roof2=sandstone roof2F=sandstone wood=acacia pane=cyan_stained_glass_pane path=cut_red_sandstone path2=smooth_red_sandstone tree=acacia lstep=smooth_red_sandstone step=sandstone rail=sandstone_wall pile=sandstone flue=terracotta beds=orange,magenta,yellow cloth=orange,white"),
    HIGHLAND("taiga", "base=granite base2=tuff low=tuff_bricks post=spruce_log beam=stripped_spruce_log wall=tuff_bricks wall2=spruce_planks floor=spruce_planks roof=tuff_brick roofF=tuff_bricks roof2=andesite roof2F=andesite wood=spruce pane=glass_pane path=cobblestone path2=andesite tree=spruce lstep=cobblestone step=granite rail=granite_wall pile=spruce_log flue=granite beds=gray,brown,purple cloth=brown,white"),
    CRYSTAL("taiga", "base=smooth_basalt base2=calcite low=smooth_basalt post=waxed_cut_copper beam=waxed_cut_copper wall=calcite wall2=polished_diorite floor=polished_diorite roof=waxed_weathered_cut_copper roofF=waxed_weathered_cut_copper roof2=waxed_oxidized_cut_copper roof2F=waxed_oxidized_cut_copper wood=birch pane=purple_stained_glass_pane path=calcite path2=polished_diorite tree=azalea lstep=polished_diorite step=polished_diorite rail=diorite_wall pile=smooth_basalt flue=tuff_bricks beds=purple,magenta,white cloth=purple,white");

    /** Villager look of the climate. */
    public final String look; private final Map<String, String> m = new HashMap<>();
    Setting(String look, String s) { this.look = look; for (String w : s.split(" ")) { int i = w.indexOf('='); m.put(w.substring(0, i), w.substring(i + 1)); } }
    public String key() { return name().toLowerCase(Locale.ROOT); }
    public String g(String k) { return m.get(k); }
    public String[] list(String k) { return m.get(k).split(","); }
}
