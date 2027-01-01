# Medium islands and villages: where the work stopped

## Residents and house kit (after f34015df)
- 672778da: 0 rescues in mangrove and glacial, 1 in highland, but 3 of 58 people never got to work on the first day. Not released.
- After it, NOT yet run on a server: people are led to the last bend of their way instead of "within 5 blocks" (that was measured through walls); ways no longer lead over barrels, tables and other furniture (`Feet.GOODS`). The kit's own check is clean in 24 of 24 combinations. Next step: one CI run with `settle` and `exchange`; wanted are 0 never at work, 0 never asleep, 0 rescues in mangrove and glacial.
- Of the desert glass seller it is not known whether this is enough. `SettlementTest` now prints bend, path and target of everybody who never came to work.

## 133 to 140, all on HELD, none reviewed
| No | State |
|---|---|
| 133 The High Stilts | Reviewer B's five points on 78ed3474 repaired: lanterns of the white hut hold, ladders from the low lane to the flats and into the water at the pier, braces joined, no stone pad under the chests, racks apart and with fish. Audit 64 of 64 (seeds 1-32, 1001-1032). Waits for the second look. No server test since the flats were added. |
| 134 Lavender Steps | Audit 32 of 32 on seeds 1-32; the run on 1001-1032 ended without a result. Server test passed. Wanted: fallow plots, a path up through the rows, walls and olive trees between them, beehives. The plant is allium. |
| 135 The Broken Dam | Shore lines gathered into bands. Before that change 63 of 64 (seed 1019: overhang at -7 5 28), after it seeds 1-3 only. The viewpoint "from the crest" lies inside the rock. No server test. |
| 136 The Salt Caravan | Planned, no code: flat white crust, a chequerboard of pans, cones, wagons with sails on the causeway, one great heap with a way round it and a hollow inside. |
| 137 to 140 | Not begun. |

## To know
- `mangrove_leaves` (Mat.LEAVES_AUTUMN) are orange in our previews; the game should tint them with the foliage colour of the biome, that is green. Not checked in the game. It concerns every design with autumn trees.
- `.github/workflows/atm.yml` and `ci/tests.txt` on atm10-medium run only the medium lead's own tests. They are not for the line.
- Known audit faults, one seed in 32 each: 047 seed 1004, 048 seed 1017, 052 seed 1006. Also SpiralArms seed 4 (overhang at -37 42 -6).
- `Mat.BAMBOO` counts as leaves: `sweep()` takes solid blocks that stand on it. Use PLANKS for roofs of bamboo.
- The pile of a lane railing used to stand in place of the ladder at the head of a quay wherever the column number was a multiple of four; `Settlement.trimLanes` leaves the ladder now. New chunks of every village with a quay gain it.
