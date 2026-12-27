# Coverage of the 124 cards
Made by `tools/isles/coverage.py`, not by hand. Registered 55, audited without a fault 37, with a picture 57, with a passed test of their own in the game 40, seen in the full pack 42.
Audit of 1fc6dd11, CI run of 34af18a1, pack runs of 34af18a1. "passed" = a test of its own ran and nothing about it failed; "drawn" = it only stood in a test world. Times are median / 95% in ms on the CI machine. A picture proves that there is one, not that somebody liked it.

| no | key | class | registered | audit | drawing ms | carries | picture | game test | full pack |
|---|---|---|---|---|---|---|---|---|---|
| 1 | the_last_mooring | skerry | yes | 32 of 32 (seeds 1001-1032) | 34 / 93 |  | batch_001_005.jpg | passed |  |
| 2 | whalebone_rest | skerry | yes | 32 of 32 (seeds 1001-1032) | 24 / 83 |  | batch_001_005.jpg | passed |  |
| 3 | gulls_needle | skerry | yes | 32 of 32 (seeds 1001-1032) | 53 / 123 |  | batch_001_005.jpg | passed | drawn |
| 4 | sunken_orchard | skerry | yes | 31 of 32 (seeds 1001-1032) | 50 / 95 |  | batch_001_005.jpg | passed | drawn |
| 5 | candlewick | skerry | yes | 32 of 32 (seeds 1001-1032) | 34 / 104 |  | batch_001_005.jpg | passed | drawn |
| 6 | pearl_pocket | skerry | yes | 32 of 32 (seeds 1001-1032) | 29 / 73 |  | batch_006_010.jpg | passed | drawn |
| 7 | torn_pennant | skerry | yes | 32 of 32 (seeds 1001-1032) | 59 / 74 |  | batch_006_010.jpg | passed | drawn |
| 8 | foxfire_cairn | skerry | yes | 31 of 32 (seeds 1001-1032) | 39 / 90 |  | batch_006_010.jpg | passed | drawn |
| 9 | glassfin_shoal | skerry | yes | 32 of 32 (seeds 1001-1032) | 42 / 68 |  | batch_006_010.jpg | passed | drawn |
| 10 | turtleback | skerry | yes | 32 of 32 (seeds 1001-1032) | 41 / 54 |  | batch_006_010.jpg | passed |  |
| 11 | the_brass_ear | skerry | yes | 32 of 32 (seeds 1001-1032) | 34 / 53 |  | batch_011_015.jpg | passed |  |
| 12 | snowmelt_step | skerry | yes | 32 of 32 (seeds 1001-1032) | 52 / 82 |  | batch_011_015.jpg | passed | drawn |
| 13 | the_ships_nail | skerry | yes | 32 of 32 (seeds 1001-1032) | 22 / 46 |  | batch_011_015.jpg | passed | drawn |
| 14 | wishing_stones | skerry | yes | 32 of 32 (seeds 1001-1032) | 30 / 61 |  | batch_011_015.jpg | passed |  |
| 15 | frost_lantern | skerry | yes | 32 of 32 (seeds 1001-1032) | 42 / 56 |  | batch_011_015.jpg | passed |  |
| 16 | salt_lyre | skerry | yes | 32 of 32 (seeds 1001-1032) | 35 / 58 |  | batch_016_020.jpg | passed | drawn |
| 17 | mossbell | skerry | yes | 32 of 32 (seeds 1001-1032) | 29 / 35 |  | batch_016_020.jpg | passed | drawn |
| 18 | kelp_loom | skerry | yes | 32 of 32 (seeds 1001-1032) | 25 / 28 |  | batch_016_020.jpg | passed |  |
| 19 | cinder_rose | skerry | yes | 32 of 32 (seeds 1001-1032) | 42 / 55 |  | batch_016_020.jpg | passed |  |
| 20 | the_blue_hour | skerry | yes | 32 of 32 (seeds 1001-1032) | 65 / 102 |  | batch_016_020.jpg | passed | drawn |
| 21 | tidelands | small | yes | 24 of 32 (seeds 1001-1032) | 126 / 221 |  | batch_021_027.jpg | drawn | drawn |
| 22 | sea_stacks | small | yes | 25 of 32 (seeds 1001-1032) | 176 / 255 |  | batch_021_027.jpg | drawn | drawn |
| 23 | coral_atoll | small | yes | 30 of 32 (seeds 1001-1032) | 191 / 281 |  | batch_021_027.jpg | FAILS | FAILS |
| 24 | mangrove_maze | small | yes | 28 of 32 (seeds 1001-1032) | 225 / 309 |  | batch_021_027.jpg | passed | drawn |
| 25 | glacier_shards | small | yes | 31 of 32 (seeds 1001-1032) | 497 / 978 |  | batch_021_027.jpg | passed | drawn |
| 26 | crescent_bay | small | yes | 32 of 32 (seeds 1001-1032) | 521 / 901 |  | batch_021_027.jpg | passed | passed |
| 27 | inkcap_sound | small | yes | 31 of 32 (seeds 1001-1032) | 99 / 186 |  | batch_021_027.jpg | drawn | drawn |
| 28 | mooncalf_cove | small |  |  |  |  |  |  |  |
| 29 | the_long_kiln | small |  |  |  |  |  |  |  |
| 30 | rootbound_ferry | small |  |  |  |  |  |  |  |
| 31 | crown_of_kites | small |  |  |  |  |  |  |  |
| 32 | the_green_cataract | small |  |  |  |  |  |  |  |
| 33 | opal_quarry | small |  |  |  |  |  |  |  |
| 34 | the_sleeping_forge | small |  |  |  |  |  |  |  |
| 35 | puffin_steps | small |  |  |  |  |  |  |  |
| 36 | the_crooked_library | small |  |  |  |  | batch_036_038.jpg |  |  |
| 37 | sunspoke_flats | small |  |  |  |  | batch_036_038.jpg |  |  |
| 38 | needlewood | small |  |  |  |  | batch_036_038.jpg |  |  |
| 39 | the_coral_choir | small |  |  |  |  |  |  |  |
| 40 | broken_hourglass | small |  |  |  |  |  |  |  |
| 41 | the_winter_garden | small |  |  |  |  |  |  |  |
| 42 | the_black_comb | small |  |  |  |  |  |  |  |
| 43 | tideglass_beacon | small |  |  |  |  |  |  |  |
| 44 | sailmakers_refuge | small |  |  |  |  |  |  |  |
| 45 | white_antlers | small |  |  |  |  |  |  |  |
| 46 | the_crab_pots | small |  |  |  |  |  |  |  |
| 47 | volcano | medium |  |  |  |  |  |  |  |
| 48 | the_maw | medium |  |  |  |  |  |  |  |
| 49 | terraces | medium |  |  |  |  |  |  |  |
| 50 | split_canyon | medium |  |  |  |  |  |  |  |
| 51 | stepping_stones | medium |  |  |  |  |  |  |  |
| 52 | sundered_geode | medium |  |  |  |  |  |  |  |
| 53 | spindrift_throat | medium |  |  |  |  |  |  |  |
| 54 | the_giants_teacup | medium |  |  |  |  |  |  |  |
| 55 | stormsplit_cedar | medium |  |  |  |  |  |  |  |
| 56 | the_red_thread | medium |  |  |  |  |  |  |  |
| 57 | the_painters_delta | medium |  |  |  |  |  |  |  |
| 58 | clockmakers_bluff | medium |  |  |  |  |  |  |  |
| 59 | the_observatory_of_rain | medium | yes | 32 of 32 (seeds 1001-1032) | 1415 / 1968 |  |  | drawn | drawn |
| 60 | brine_cathedral | medium |  |  |  |  |  |  |  |
| 61 | sledbreaker | medium |  |  |  |  |  |  |  |
| 62 | the_glass_forest | medium |  |  |  |  |  |  |  |
| 63 | oyster_parliament | medium |  |  |  |  |  |  |  |
| 64 | pilgrims_burden | medium |  |  |  |  |  |  |  |
| 65 | the_winter_longhouse | medium |  |  |  |  |  |  |  |
| 66 | dragonfly_fen | medium |  |  |  |  |  |  |  |
| 67 | the_ship_grave | medium |  |  |  |  |  |  |  |
| 68 | the_orchard_of_doors | medium |  |  |  |  |  |  |  |
| 69 | scorpion_tail | medium |  |  |  |  |  |  |  |
| 70 | the_hollow_compass | medium |  |  |  |  |  |  |  |
| 71 | shattered_crown | large | yes | 26 of 32 (seeds 1001-1032) | 1320 / 3358 | settlement | batch_071_074.jpg | passed | drawn |
| 72 | hanging_isles | large | yes | 30 of 32 (seeds 1001-1032) | 2413 / 3881 | settlement | 072_hanging_isles.jpg | passed | drawn |
| 73 | spiral_arms | large | yes | 29 of 32 (seeds 1001-1032) | 1197 / 2642 | settlement | batch_071_074.jpg | drawn | FAILS |
| 74 | the_spine | large | yes | 31 of 32 (seeds 1001-1032) | 1437 / 2733 | settlement | batch_071_074.jpg | drawn | drawn |
| 75 | the_porcelain_fleet | large | yes | 22 of 32 (seeds 1001-1032) | 1480 / 2935 | settlement | batch_075_077.jpg |  | drawn |
| 76 | nightbloom_basin | large | yes | 1 of 32 (seeds 1001-1032) | 1594 / 2591 | settlement | batch_075_077.jpg | drawn | drawn |
| 77 | the_sand_organ | large | yes | 15 of 32 (seeds 1001-1032) | 1521 / 2671 | settlement | batch_075_077.jpg | drawn | drawn |
| 78 | gallows_reach | large |  |  |  |  |  |  |  |
| 79 | the_empty_council | large |  |  |  |  |  |  |  |
| 80 | ember_viaduct | large |  |  |  |  |  |  |  |
| 81 | honeycomb_head | large |  |  |  |  |  |  |  |
| 82 | the_running_hills | large |  |  |  |  |  |  |  |
| 83 | arrowfall | large |  |  |  |  |  |  |  |
| 84 | the_iron_orchard | large |  |  |  |  |  |  |  |
| 85 | the_mariners_hands | large |  |  |  |  |  |  |  |
| 86 | mistral_roost | large |  |  |  |  |  |  |  |
| 87 | the_violet_fault | large |  |  |  |  |  |  |  |
| 88 | ricepaper_delta | large |  |  |  |  |  |  |  |
| 89 | the_star_calendar | large |  |  |  |  |  |  |  |
| 90 | the_flooded_theatre | large |  |  |  |  |  |  |  |
| 91 | continent | grand |  |  |  |  |  |  |  |
| 92 | fjordland | grand |  |  |  |  |  |  |  |
| 93 | inland_sea | grand |  |  |  |  |  |  |  |
| 94 | dragon_mountains | grand |  |  |  |  |  |  |  |
| 95 | the_leviathans_wake | grand |  |  |  |  |  |  |  |
| 96 | kingdom_of_the_last_rain | grand |  |  |  |  |  |  |  |
| 97 | the_walking_forest | grand | yes | 24 of 32 (seeds 1001-1032) | 6024 / 8982 | settlement | 097_the_walking_forest.jpg | drawn | drawn |
| 98 | the_red_meridian | grand |  |  |  |  |  |  |  |
| 99 | the_hollow_sky | grand |  |  |  |  |  |  |  |
| 100 | the_city_of_seven_bridges | grand |  |  |  |  |  |  |  |
| 101 | heart_of_the_tide | trial | yes | 30 of 32 (seeds 1001-1032) | 217 / 421 | trial | 101_heart_of_the_tide.jpg | passed | passed |
| 102 | stormspire | trial | yes | 32 of 32 (seeds 1001-1032) | 171 / 381 | trial | 102_stormspire.jpg | passed | passed |
| 103 | drowned_foundry | trial |  |  |  |  |  |  |  |
| 104 | divers_well | trial |  |  |  |  |  |  |  |
| 105 | causeway | trial |  |  |  |  |  |  |  |
| 106 | reef_vault | trial |  |  |  |  |  |  |  |
| 107 | broadside_bastion | trial |  |  |  |  |  |  |  |
| 108 | prism_chapel | trial | yes | 32 of 32 (seeds 1001-1032) | 142 / 243 | trial | 108_prism_chapel.jpg | passed | passed |
| 109 | sowers_stair | trial | yes | 32 of 32 (seeds 1001-1032) | 295 / 475 | trial | 109_sowers_stair.jpg | passed | passed |
| 110 | salt_weighhouse | trial | yes | 32 of 32 (seeds 1001-1032) | 100 / 473 | trial | 110_salt_weighhouse.jpg | passed | passed |
| 111 | moth_archive | trial | yes | 31 of 32 (seeds 1001-1032) | 197 / 381 | trial | 111_moth_archive.jpg | passed | passed |
| 112 | bellows_of_the_sun | trial | yes | 32 of 32 (seeds 1001-1032) | 566 / 757 | trial | 112_bellows_of_the_sun.jpg | passed | passed |
| 113 | end_temple | end | yes | 32 of 32 (seeds 1001-1032) | 1486 / 1741 | End Portal | 113_end_temple.jpg | drawn |  |
| 114 | the_inverted_observatory | end | yes | 32 of 32 (seeds 1001-1032) | 251 / 493 | End Portal | batch_114_115.jpg | drawn |  |
| 115 | the_kings_keel | end | yes | 32 of 32 (seeds 1001-1032) | 331 / 677 | End Portal | batch_114_115.jpg | drawn |  |
| 116 | the_twin_sentinels | end | yes | 32 of 32 (seeds 1001-1032) | 171 / 471 | End Portal | batch_116_117.jpg | drawn | drawn |
| 117 | basalt_spires | nether | yes | 32 of 32 (seeds 1001-1032) | 242 / 370 |  | batch_116_117.jpg | passed | passed |
| 118 | crimson_bay | nether | yes | 32 of 32 (seeds 1001-1032) | 300 / 535 |  | batch_118_119.jpg | passed | passed |
| 119 | warped_crown | nether | yes | 32 of 32 (seeds 1001-1032) | 458 / 651 |  | batch_118_119.jpg | passed | passed |
| 120 | magma_peak | nether | yes | 32 of 32 (seeds 1001-1032) | 436 / 756 |  | batch_120_121.jpg | passed | passed |
| 121 | the_rift | nether | yes | 32 of 32 (seeds 1001-1032) | 487 / 773 |  | batch_120_121.jpg | passed | passed |
| 122 | soul_terraces | nether | yes | 32 of 32 (seeds 1001-1032) | 225 / 366 |  | batch_122_123.jpg | passed | passed |
| 123 | stilled_wave | nether | yes | 32 of 32 (seeds 1001-1032) | 300 / 447 |  | batch_122_123.jpg | passed | passed |
| 124 | nether_mainland | nether | yes | 32 of 32 (seeds 1001-1032) | 943 / 1561 |  | batch_124.jpg | passed | passed |

## Times by class, ms on the CI machine
| class | designs | drawing, middle design's median | drawing, slowest design's 95% | longest of all | looking over, median | looking over, 95% |
|---|---|---|---|---|---|---|
| skerry | 20 | 37 | 123 | 272 | 18 | 104 |
| small | 7 | 191 | 978 | 1442 | 96 | 711 |
| medium | 1 | 1415 | 1968 | 1971 | 327 | 417 |
| large | 7 | 1480 | 3881 | 4575 | 297 | 747 |
| grand | 1 | 6024 | 8982 | 10095 | 1963 | 2344 |
| trial | 7 | 197 | 757 | 1052 | 100 | 291 |
| portal | 4 | 291 | 1741 | 1834 | 242 | 324 |
| nether | 8 | 368 | 1561 | 1688 | 124 | 399 |

## What the audit still finds
* sunken_orchard: {leaves without a branch=1}
* foxfire_cairn: {fixture without hold=1}
* tidelands: {loose=2}
* sea_stacks: {no chest at its mark=2, route walk: crystal cave=5, route walk: look-out=5, route walk: rope bridge=5}
* coral_atoll: {fixture without hold=1, route sail: lee pass to the lagoon=2}
* mangrove_maze: {loose=1, route sail: lane 1=3, route sail: lane 2=1}
* glacier_shards: {route sail: under the crown into the nave=1}
* inkcap_sound: {thin hold of an overhang=1}
* shattered_crown: {lamp without hold=1, route walk: over the bridge to the light=3, route walk: quay to the ledge=1, thin stem=3}
* hanging_isles: {lamp without hold=1, thin hold of an overhang=1}
* spiral_arms: {leaves without a branch=1, no chest at its mark=1, route sail: lane between the arms=1}
* the_spine: {thin stem=1}
* the_porcelain_fleet: {no chest at its mark=4, thin hold of an overhang=7}
* nightbloom_basin: {leaves without a branch=83, thin hold of an overhang=1}
* the_sand_organ: {no chest at its mark=17}
* the_walking_forest: {chain without an anchor=2, fixture without hold=1, half a bed=2, lamp without hold=1, plant on the wrong ground=6}
* heart_of_the_tide: {loose=2}
* moth_archive: {route walk: back way=1}
