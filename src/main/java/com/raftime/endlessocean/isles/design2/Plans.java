package com.raftime.endlessocean.isles.design2;

import java.util.*;

/**
 * Every house, drawn from above with the lane at the bottom. A plan starts with "* setting use name options"; after "--" comes the upper floor (or the loft under the roof).
 *   O post   # wall   W window   D door (DD double)   G open goods door   h hearth with chimney   H work fire with chimney
 *   . floor  , veranda floor   _ open deck   o veranda post   = railing   ~ slipway toward the back   1 2 3 .. stair
 *   B head and b foot of a bed   J K Q work places of job=   C chest with loot   r barrel   R stacked barrels   t table   T side table   c chair   s books   m workbench
 *   w cauldron   p pot   v plant   f counter   F counter with goods top=   x raw goods   y work in hand   z finished goods   - + carpets   l ladder   L lamp   a hay   g bed for plants   u basin   e bell
 *   An open yard with walls or a roof on all sides is a court: at least 3 x 3, with a basin (u) in the middle. House paves it, sets a coloured rim round the opening and a lintel over its open sides.
 *   / is an empty row
 * Options: h, h2 room heights; roof= gable gable-u steep steep-u hip low lean vault flat terrace cloth; low= the same for what the upper floor leaves open; over= eaves; open= rows at the lane without a roof;
 * piles, stone (stone veranda posts), tall (windows of two panes), shore (back to the water), loft (the upper drawing lies under the roof, counted from the lane); feat= shade boxes buttress bank jars; band= a course under the eaves.
 */
public final class Plans {
    private Plans() {}
    private static final String TEXT = """
* temperate home cottage roof=steep over=1 feat=boxes
O#W#W#O
#B.r.h#
#b....#
W..tc.W
#s..c.#
O#WD##O
* temperate home longhouse roof=steep over=1 loft
O##W##O
#B.v.B#
#b...b#
W.....W
O#D###O
#R..l.#
W.tc..#
#.tc..W
O.....O
#h...r#
O#WD#WO
--
/
  ... 
  .L. 
  z.z 
  ... 
/
/
/
/
/
/
* temperate home corner roof=gable over=1 feat=boxes
O#W#O
#BB.#
#bb.W
W...#
O#D#O##W#O
#R.......h
W..tc..m.#
#s.c.-...W
O##W#D##WO
* temperate work shipwright h=4 roof=steep over=1 piles shore loft tall job=shipwright:shipwright x=spruce_log[axis=@D];stripped_spruce_log[axis=@D] y=stripped_oak_log[axis=@D]
O##GGG##O
W.......#
#x...y.J#
#x.1.y.mW
O..2.y..O
W..3...z#
#..4...z#
W..5....W
O###D###O
#Rr...RR#
W.....r.#
#R......W
O##D##W#O
--
  =.===  
  ..Bb.  
  .....  
  .LBb.  
/
* temperate work chart_house roof=steep h2=3 over=1 job=cartographer:cartographer
O##W##O
#Rr..1#
W....2#
#h.tc3#
O...c4O
W.....W
O#WD##O
--
O##W##O
#J.s..#
Wc....#
#T.s..#
O.....O
W.v.T.W
O##W##O
* temperate work net_loft roof=gable-u over=1 job=fisherman:fisher shore
O#W#GG#W#O
#x.......#
#x..yy..RW
W.......r#
#J.....z.h
O#WD###W#O
* temperate work smithy roof=gable over=1 job=toolsmith:toolsmith fire=blast_furnace[facing=@F,lit=true]
O##W##O
#H.z.x#
#..y.x#
WJ...m#
OGGG##O
,,,,,,,
o,,,o,o
* temperate stall fish roof=low over=1 job=fisherman:fishmonger top=white_carpet;barrel[facing=up]
O###O
#r.J#
o....
FFfF.
* temperate stall provisions roof=cloth over=0 job=farmer:grocer top=potted_dandelion;pumpkin
OR#RO
J...o
F.x..
oFfF.
* temperate store rope_store roof=steep over=1 loft x=barrel[facing=up];oak_log[axis=@U]
O#W#W#O
#Rxlx.#
#R...R#
W.....W
#r...x#
O#GGG#O
--
/
  z.z  
  ...  
  L..  
/
/
* temperate store salt_house roof=hip over=1 stone
O###O
#RxR#
#x.x#
#..C#
O#D#O
* temperate hall harbour_hall h=4 roof=steep over=1 tall job=librarian:harbour_master
O##W#h#W##O
#s..J....s#
#s..cTc..s#
W.........W
O.........O
W.tc...ct.W
#.tc...ct.#
O.tc.-.ct.O
W.tc.-.ct.W
#....-....#
O###GG####O
o,,,,,,,,,o
o==,,,==e,o

* tropical home reef_hut roof=low over=2 piles feat=jars
O#W#W#O
#B...r#
Wb.-..W
#....p#
O#WD#WO
o,,,,,o
o=,,==o
* tropical home gallery roof=saddle over=2 piles
o,,,,,,,,o
,O#W##W#O,
,#BB#.tc#,
,#bb#..cW,
,W..D..r#,
,O##O#D#O,
o,,,,,,,,o
o==,,,===o
* tropical home cook_yard roof=low over=1 feat=jars
O##W#O____
#B..b#__h_
#b..B#____
W....D,,,o
#p..r#,tco
O#WD#O,,,o
* tropical work dive_house roof=low over=2 piles shore job=fisherman:pearl_diver z=sea_pickle[pickles=3,waterlogged=false];prismarine
o_______o
o,,,,,,,o
O#GGG##WO
#x.....z#
W...ff.J#
#R......W
O##W#D##O
o==,,,==o
* tropical work sail_loft h=4 roof=saddle over=1 job=shepherd:sailmaker x=white_wool;light_blue_wool y=white_carpet z=white_wool
O##W#W##O
#J.....z#
W.yyyyy.W
#.yyyyy.#
Wx.....m#
O..#.#..O
,,,,,,,,,
o,,,,,,,o
* tropical work boat_shed h=4 roof=gable over=1 piles shore stone job=shipwright:boatbuilder y=stripped_jungle_log[axis=@D] x=jungle_log[axis=@D]
o,GGG,,o
,..y..x,
o..y..xo
,..y...,
oJ....mo
,,..R.r,
o==,,==o
* tropical stall fruit roof=cloth over=0 job=farmer:fruit_seller top=melon;potted_fern
oR.Ro
....,
J...,
FfFfo
* tropical stall shells roof=low over=1 job=fisherman:shell_trader top=sea_lantern;decorated_pot[facing=@F]
o,,,o
r.J.,
FFfF,
* tropical store copra roof=low over=1 piles z=hay_block[axis=y]
O#W#W#O
#R...R#
#z.x.z#
O#GGG#O
o,,,,,o
* tropical store cistern_store roof=hip over=1
O###O
#wRw#
W...#
#R.C#
O#D#O
* tropical hall exchange h=4 roof=saddle-u over=2 stone job=librarian:factor,cartographer:pilot
o,,,,,,,,,,,o
,O#W#W#W#W#O,
,#s.J...K.s#,
,W.........W,
o.tc.....ct.o
,.tc.vvv.ct.,
o.tc.vvv.ct.o
,...........,
o,,,,,,,,,,,o
o==,,,,,,e==o

* mangrove home fisher roof=hip over=2 piles
O##W##O
#B.r..#
Wb....W
#..-..h
#tc.m.#
O#WD##O
o,,,,,o
o==,==o
* mangrove home wing roof=gable over=1 piles
O#W#O###O
#BB.#Rm.h
#bb.#...#
W...D.tcW
O#W#O..c#
o,,,D.-.W
o==,O#W#O
* mangrove home two_rooms roof=hip over=1 piles feat=shade
O#W###W#O
#B.#h.r.#
#b.#..tcW
W..D..c.#
O###..-.O
o,,D....#
o=,O#W##O
* mangrove work apothecary roof=hip over=2 piles job=cleric:herbalist x=hay_block[axis=@D];moss_block top=potted_red_mushroom;potted_fern;potted_azure_bluet
O##W#W##O
#J.sRs.x#
W.......W
#x.FFF..h
#x......#
O#W#D#W#O
o,x,,,x,o
o==,,,==o
* mangrove work trap_maker roof=gable-u over=1 piles shore job=fletcher:trap_maker x=mangrove_log[axis=@D] y=scaffolding[bottom=true,distance=0] z=scaffolding[bottom=true,distance=0]
o=,,,,,=o
o,,z,,z,o
O#GG##W#O
#x..y..J#
#x.....mW
WR....r.#
O#WD##W#O
* mangrove work bee_house roof=hip over=1 piles job=farmer:beekeeper y=bee_nest[facing=@F,honey_level=4] z=honeycomb_block
ggggggggg
=y=y=y=y=
_________
O#W#D#W#O
#J.....z#
Wrtc...zW
O##.D##WO
  o,,,o  
* mangrove stall smoke_fish roof=hip over=1 piles job=butcher:smoker top=barrel[facing=up];brown_carpet
O##J#
#r..o
F...,
FFfF,
* mangrove stall ferry_goods roof=low over=1 piles job=fisherman:ferryman top=decorated_pot[facing=@F];lantern
oR#RO
,J..#
,...F
o,FfF
* mangrove store drying_shed roof=gable over=1 piles x=hay_block[axis=@U] z=mangrove_log[axis=@U]
o#=#=#o
#x...z#
=.....=
#x.r.z#
=.....=
o#GGG#o
* mangrove store crab_store roof=hip over=1 piles
O#W#O
#RwR#
W...#
#r.C#
O#D#O
* mangrove hall lodge h=4 roof=hip over=2 piles job=librarian:elder
o,,,,,,,,,,,o
,O##W#h#W##O,
,#s..J....s#,
,W.........W,
,O..tcccct.O,
,W..tttttt.W,
,#..tccccc.#,
,O.........O,
,W....-....W,
,O#W#GGG#W#O,
o,,,,,,,,,,,o
o==,,,,,,e==o

* glacial home half_buried roof=steep over=1 feat=bank
O##W##O
#B...B#
#b...b#
O..h..O
#.....#
W.tc..W
#.c..r#
O##D##O
 #p..#
 O#D#O
* glacial home drift_house roof=steep-u over=1 feat=bank
O##W###W#O
#Bb..h..r#
W......m.O##O
#Bb.ct...D..#
O##W###W#O#DO
* glacial home sled_house roof=steep over=1 feat=bank
O#W#W#O
#B.r..#
#b..h.#
O.tc..O
#.....#
O##D#O#
o,,,,,o
o,=x==o
* glacial work ice_house roof=steep over=1 job=mason:ice_cutter x=packed_ice;blue_ice y=packed_ice z=packed_ice
O##GG##O
#x....x#
#x.yy.J#
O......O
#z....z#
#z....mW
O#W#D##O
  #..#
  OD#O
* glacial work tannery roof=gable over=1 feat=bank job=leatherworker:leatherworker y=brown_wool z=brown_carpet
O##W###O
#J.w..h#
#......#
Oy..y..O
#...y..#
Wm...tc#
O##D#W#O
 #..#
 O#DO
* glacial work outfitter roof=steep-u over=1 job=shepherd:outfitter x=white_wool;light_blue_wool top=white_carpet;light_gray_carpet z=brown_wool
O##W##W##O
#J.x.z..s#
W........h
#..FFfF..#
#........#
O#W#GG#W#O
 O#.  .#O 
 o,,,,,,o 
* glacial stall furs roof=lean over=1 stone job=leatherworker:furrier top=brown_carpet;white_carpet
O###O
#z.J#
#...o
OFfF.
* glacial stall hot_soup roof=gable over=1 stone job=butcher:cook top=brown_carpet;pumpkin
O#h#O
#r.J#
#...D
OFfFO
* glacial store cold_store roof=steep over=1 feat=bank z=packed_ice;snow_block
O#####O
#z.z.z#
#z...z#
OR...RO
#C....#
O##D##O
 #...#
 O#D#O
* glacial store sled_shed roof=lean over=1 stone y=spruce_slab[type=bottom] z=packed_ice
O#####O
#R.z.R#
#..yy.#
o..yy.o
o,,,,,o
* glacial hall longhall h=4 roof=steep over=1 feat=bank job=librarian:elder
O###W###O
#s..J..s#
#...c...#
O.tc.ct.O
W.tc.ct.W
#.t...t.#
O.tchct.O
W.tc.ct.W
#.......#
O.......O
W...-...W
O###GG##O
 #r...r#
 O##D##O
  oe,,o 

* volcanic home vaulted roof=vault stone feat=buttress,shade h=3
O#W#W#O
#B.r.B#
#b...b#
O.....O
W..tc.W
#h..c.#
O##D##O
* volcanic home stepped roof=flat feat=buttress,shade
O#W#O#W#O
#B.r#..h#
#b..#tc.W
O#D##...#
W......r#
#1234...W
O##W##D#O
--
O#W#O____
#B..D____
#b..#____
O#W#O____
_________
_    ____
_________
* volcanic home court roof=flat feat=shade
O#W#O#W#O
#BB.#htc#
#bb.D...#
O##DO##DO
#v.+D,,,o
#p..#mr.#
O#D#O#W#O
* volcanic work forge h=5 roof=vault stone tall feat=buttress job=armorer:armorer fire=blast_furnace[facing=@F,lit=true] y=anvil[facing=@F] z=iron_bars
O#H#O#H#O
#........
#..y...x#
OJ.....xO
W...y...W
#r......#
O.......O
#m..z..R#
O#GGG#W#O
* volcanic work tool_shop h=4 roof=flat feat=buttress,shade job=toolsmith:toolsmith fire=furnace[facing=@F,lit=true]
O#W#W#H#O
#J...y..#
#......x#
O.FFFF.xO
W.......W
#z.m...r#
O#W#GG##O
* volcanic work assay h=4 roof=vault stone feat=buttress job=mason:prospector x=tuff;basalt[axis=y] y=raw_copper_block z=raw_iron_block top=potted_red_mushroom;raw_copper_block
O##W##O
#Jx.xh#
#....x#
O.FfF.O
W.....W
#R.s.m#
O#D##WO
* volcanic stall slag_market roof=flat stone job=weaponsmith:cutler top=iron_bars;lantern
O###O
#J.r#
O....
FFfF.
* volcanic stall ember_kitchen roof=vault stone job=butcher:cook top=red_carpet;pumpkin
O#h#O
#r.J#
o....
oFfF.
* volcanic store ore_shed roof=vault stone feat=buttress x=tuff;blackstone z=basalt[axis=y];raw_iron_block
O#####O
#x...z#
#x...z#
O.....O
#R.r.R#
O#GGG#O
* volcanic store coal_vault roof=flat feat=buttress x=coal_block z=coal_block
O###O
#xRx#
#...#
#R.C#
O#D#O
* volcanic hall moot h=5 roof=vault stone tall feat=buttress job=librarian:warden
O##W#H#W##O
#s...J...s#
#..c.c.c..#
O.........O
W.........W
#..tc.ct..#
O..tc.ct..O
W..tc.ct..W
#.........#
O###GGG###O
o,,,,,,,,,o
o_________o
o_e_____v_o

* desert home court roof=flat feat=shade band=cyan_terracotta h=4 h2=3
O#W#O#W#O
#B.r#.h.#
#b..#..tcW
O#D#O#D#O
#_____,,o
W__u__,,D
#_____,,o
O##D##W#O
* desert home stepped roof=flat feat=shade band=light_blue_terracotta h=4
O#W##W#O
#Rr....#
W....5h#
#.tc.4.W
#..c.3.#
#p...2.#
W....1.#
O#D##W#O
--
O#W#O___
#B..D___
#b..#___
#v..#___
O#W#O___
________
________
________
* desert home row_house roof=flat h=4 feat=shade band=orange_terracotta
O##W#O
#B..b#
#b..B#
O#D##O
#....#
#htc.#
W...rW
O#D##O
* desert work pottery h=4 roof=flat feat=shade band=orange_terracotta job=mason:potter y=clay x=clay z=decorated_pot[facing=@F] fire=furnace[facing=@F,lit=true]
O#W#W#H#O
#J..y...#
W..y...x#
#z.....x#
O#D#GGG#O
#z____x_#
#_y_u_y_#
#z______#
O###D###O
* desert work glasshouse h=4 roof=flat tall feat=shade band=cyan_terracotta job=cleric:glassworker x=sand z=cyan_stained_glass;light_blue_stained_glass;orange_stained_glass fire=blast_furnace[facing=@F,lit=true]
O#H#W#W#O
#...y..J#
#x.....z#
Ox.FFF.zO
W.......W
#r.m...z#
O#W#GG#WO
* desert work survey_tower h2=4 roof=flat feat=shade band=blue_terracotta job=cartographer:surveyor
O#W#W#O
#s....#
W.tc.4#
#..c.3#
#r...2W
#p...1#
O#D##WO
--
O#W#W#O
#J....#
W.T...#
#.....#
W.s.T.W
#.v...#
O#W#W#O
* desert stall arcade roof=flat stone band=orange_terracotta job=farmer:date_seller top=melon;decorated_pot[facing=@F]
O###O
#J.r#
o...,
oFfF,
,,,,,
* desert stall glass roof=cloth over=0 job=cleric:glass_seller top=cyan_stained_glass;orange_stained_glass
o.R.o
.J...
F...F
oFfFo
* desert store granary roof=flat h=4 band=yellow_terracotta z=hay_block[axis=y] x=hay_block[axis=@U]
O#####O
#z.x.z#
#z...z#
#R...R#
O#GGG#O
* desert store jar_cellar roof=flat stone
O###O
#pwp#
#...#
#p.C#
O#D#O
* desert hall cistern_hall h=5 roof=flat stone tall band=cyan_terracotta job=librarian:water_warden
O#W#W#W#W#O
#s..J....s#
#.........#
O..uuuuu..O
W..uuuuu..W
#..uuuuu..#
O..uuuuu..O
W.........W
#.tc...ct.#
O#W#GGG#W#O
o,,,,,,,,,o
o__e______o
* highland home croft roof=gable over=1 stone feat=boxes
O#W###O
#B.r.h#
#b....#
W..tc.W
#B..c.#
#bs..m#
O##D##O
* highland home jetty roof=gable over=1 feat=buttress
O#W#W#O
#Rr..1#
#h...2#
W.tc.3W
#..c.4#
#.....#
O#WD##O
--
O#W#W#O
#B.v..#
#b....#
WB....W
#b.s..#
#.....#
O#W#W#O
* highland home byre roof=gable-u over=1
O#W##O###O
#B..h#a.a#
#b...D...#
Wtc..#...G
#c...#w.aG
O#WD#O##=O
* highland work weaver roof=gable over=1 job=shepherd:shepherd x=white_wool;light_gray_wool;brown_wool z=brown_carpet y=light_gray_carpet
O#W#W#O
#x.x.1#
#a...2#
W....3W
#z...4#
#.....#
O#D#GGO
--
O#W#W#O
#J....#
W..yy.#
#.....W
#T.s.r#
#.....#
O#W#W#O
* highland work mason_yard roof=lean over=1 stone job=mason:mason x=granite;polished_granite y=polished_granite z=granite_slab[type=double];tuff_bricks
O#######O
#x.....J#
#x..y...#
O...y..mO
o,,,,,,,o
__x___z__
__x___z__
* highland work quarry_shed h=4 roof=gable over=1 stone job=toolsmith:quarry_worker x=granite;tuff z=polished_tuff y=chain[axis=y]
O#W#W#O
#J.m.R#
W.....#
O.....O
#x...z#
#x...z#
O#GGG#O
o,,,,,o
* highland stall cheese roof=lean over=1 stone job=farmer:cheesemonger top=yellow_carpet;potted_azure_bluet
O###O
#r.J#
#....
OFfFo
* highland stall wool roof=cloth over=0 job=shepherd:wool_trader top=white_wool;brown_wool
OR#RO
J...o
F....
oFfF.
* highland store lower_store roof=gable over=1 stone
O#W#W#O
#RR.RR#
#.....#
O.....O
#r..xx#
O#GGG#O
* highland store root_cellar roof=lean over=1 stone feat=bank
O###O
#RwR#
#...#
#r.C#
O#D#O
* highland hall guild_hall h=4 h2=3 roof=gable over=1 tall low=gable feat=buttress job=mason:guild_master,librarian:clerk
O##W#h#W##O
#J.......1#
W..tccct.2#
O..ttttt.3O
W..tccct.4W
#........5#
O.........O
W.r..-..r.W
O###GGG###O
o,,,,,,,,,o
o,,,,,,,e,o
--
O##W###W##O
#s.K......#
W...c..s..#
O.T....s..O
W.........W
#Bb.....v.#
W.........W
O#W#W#W#W#O
* crystal home niche roof=vault stone over=0
O#W#W#O
#B.v.r#
#b...h#
W.tc..W
#....s#
O##D##O
* crystal home round roof=hip over=1
 O#W#O 
O#B.B#O
#.b.b.#
W..-..W
#hc..r#
O#t..#O
 O#D#O 
* crystal home shelf roof=steep over=1 h=3
O#W##W##O
#Bb.#h.r#
W...D...#
#Bb.#.tcW
O###O.c.#
o,,,D...#
o==,O#W#O
* crystal work cutter h=4 roof=monitor over=1 tall job=mason:gem_cutter x=calcite;smooth_basalt y=amethyst_block z=amethyst_block top=potted_azalea_bush;amethyst_block
O##W#W##O
#J.x.x.m#
W.......W
O.FFfFF.O
#z.....z#
Ws.....r#
O#W#GG##O
* crystal work brewery h=4 roof=vault job=cleric:brewer x=barrel[facing=up];water_cauldron[level=3] top=potted_brown_mushroom;potted_red_mushroom
O#W#h#W#O
#J.x.x.s#
#.......#
OFFf....O
W...c.c.W
#R..t.t.#
O##D##W#O
* crystal work assay_desk h=4 roof=monitor-u over=1 job=cartographer:mineral_surveyor x=raw_copper_block;tuff;calcite z=amethyst_block;smooth_basalt
O##W##O
#Jx.xs#
W.....#
#z.T.sW
#z..c.#
O#D#W#O
* crystal stall prisms roof=flat stone job=mason:lapidary top=amethyst_block;purple_stained_glass
O###O
#J.r#
o....
oFfF.
* crystal stall mushrooms roof=low over=1 stone job=farmer:mushroom_grower top=potted_red_mushroom;potted_brown_mushroom
O###O
#r.J#
o....
FfFF.
* crystal store sample_store roof=vault z=amethyst_block;calcite x=smooth_basalt;tuff
O#W#W#O
#zRzRz#
#.....#
O.....O
#x.C.x#
O#GGG#O
* crystal store wash_house roof=low over=1 stone
O#####O
#wwwww#
o.....o
#r...R#
O#D###O
* crystal hall light_well h=5 roof=vault tall stone job=librarian:keeper
O##W#W#W##O
#s..J.....#
#s...c...s#
O..g...g..O
W.gg...gg.W
#.........#
O.tc.-.ct.O
W.tc.-.ct.W
#....-....#
O###GGG###O
o,,,,,,,,,o
o__e______o
""";
    private static final Map<Setting, List<Plan>> ALL = read();
    private static Map<Setting, List<Plan>> read() {
        Map<Setting, List<Plan>> m = new EnumMap<>(Setting.class); for (Setting s : Setting.values()) m.put(s, new ArrayList<>());
        for (String part : TEXT.split("\n\\* |^\\* ")) {
            if (part.isBlank()) continue; String[] l = part.split("\n", -1); String[] head = l[0].trim().split("\\s+", 4); List<String> low = new ArrayList<>(), up = new ArrayList<>(); boolean top = false; int n = l.length; while (n > 1 && l[n - 1].isEmpty()) n--;
            for (int i = 1; i < n; i++) if (l[i].equals("--")) top = true; else (top ? up : low).add(l[i].equals("/") ? "" : l[i]);
            if (!up.isEmpty()) while (up.size() < low.size() && !(head.length > 3 && head[3].contains("loft"))) up.add("");
            Setting k = Setting.valueOf(head[0].toUpperCase(Locale.ROOT)); m.get(k).add(new Plan(k, Plan.Use.valueOf(head[1].toUpperCase(Locale.ROOT)), head[2], head.length > 3 ? head[3] : "", low, up));
        }
        m.replaceAll((k, v) -> List.copyOf(v)); return Collections.unmodifiableMap(m);
    }
    public static List<Plan> of(Setting s) { return ALL.get(s); }
    public static List<Plan> of(Setting s, Plan.Use u) { return ALL.get(s).stream().filter(p -> p.use == u).toList(); }
    public static Plan get(Setting s, String name) { for (Plan p : ALL.get(s)) if (p.name.equals(name)) return p; throw new IllegalArgumentException(s + " has no plan " + name); }
}
