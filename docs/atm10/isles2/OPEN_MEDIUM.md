# Medium islands and villages: where the work stopped

## Residents and house kit (after f34015df)
- 672778da: 0 rescues in mangrove and glacial, 1 in highland, but 3 of 58 people never got to work on the first day. Not released.
- After it, NOT yet run on a server: people are led to the last bend of their way instead of "within 5 blocks" (that was measured through walls); ways no longer lead over barrels, tables and other furniture (`Feet.GOODS`). The kit's own check is clean in 24 of 24 combinations. Next step: one CI run with `settle` and `exchange`; wanted are 0 never at work, 0 never asleep, 0 rescues in mangrove and glacial.
- Of the desert glass seller it is not known whether this is enough. `SettlementTest` now prints bend, path and target of everybody who never came to work.

## 133 to 140, all on HELD until the reviewer has accepted them
| No | State |
|---|---|
| 133 The High Stilts | Accepted by the reviewer at a0faa938. |
| 134 Lavender Steps | Plots in bloom, cut, at rest or olive groves; outcrops, walls, hives, a stepped way from the shelf to the top. Every step is one high now. |
| 135 The Broken Dam | The crest stays clear of the hillside, the picture from the crest is right. |
| 136 The Salt Caravan | Drawn: pans like a chequerboard, cones, wagons with sails, the great heap with a way round it and a hollow inside. |
| 137 The Mirror Tarns | Drawn: seven lakes, seven cairns, an eighth mirror in the dark. |
| 138 The Rope Towers | Drawn: three towers, three hanging bridges, lifts that do not move, a store under the second tower. People may live far from their work: wants a settle run. |
| 139 Umbrella Pines | Drawn: cape, arcade running into the hill, round house on the cliff. |
| 140 Vineyard Crater | Drawn: eight rings of vines, village round the press, cellar in the lava tube. |

None of 134 to 140 has been on a server since these drawings.

## To know
- `mangrove_leaves` (Mat.LEAVES_AUTUMN) are orange in our previews; the game should tint them with the foliage colour of the biome, that is green. Not checked in the game. It concerns every design with autumn trees.
- `.github/workflows/atm.yml` and `ci/tests.txt` on atm10-medium run only the medium lead's own tests. They are not for the line.
- Known audit faults, one seed in 32 each: 047 seed 1004, 048 seed 1017, 052 seed 1006. Also SpiralArms seed 4 (overhang at -37 42 -6).
- `Mat.BAMBOO` counts as leaves: `sweep()` takes solid blocks that stand on it. Use PLANKS for roofs of bamboo.
- The pile of a lane railing used to stand in place of the ladder at the head of a quay wherever the column number was a multiple of four; `Settlement.trimLanes` leaves the ladder now. New chunks of every village with a quay gain it.
