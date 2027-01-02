# Large islands: open points (atm10-large, work paused for the release)

Nothing here has to go into the release. 084, 097 and 141-147 stay on HELD. 144-147 are not in Layouts yet.
No game test was run for any of 084, 097, 141-147: a held design is not placed in worlds.
The last commit on this branch compiles with the kit but was only checked on a few seeds (see below), not over 32.

## Before they come off HELD
- All: 32 seeds again with the new Escape rule of the engine lead, then reviewer E, then the game test.
- 084 The Iron Orchard: the road from the landing went through a house (seed 5). It now keeps away from houses. Nine seeds clean (1-5, 1001-1003, 1018). Not seen again by the reviewer.
- 097 The Walking Forest: water pits without a way out wait for the new Escape rule. House at -29 8 -158, seed 1: roots cleared, place not looked at.
- 141 The Ladder City: OPEN, seed 8: the stricter check says no house of one or more upper streets can be reached without dropping down somewhere. Look at the stairs there first. Rungs in the harbour now 3 to 5 sets on the ten seeds counted.
- 142 Canal Row: seed 1032 has one door against a neighbour's wall (39 5 20).
- 143 The Marble Stairs: 32 of 32 before the bays in the yard walls, seven seeds after.
- 144 The Polder: 32 of 32 before the dike was made uneven, since then two seeds.
- 145 Thunder Ring: 29 of 32; the needle was thickened and those three seeds are clean, then the gate was rounded, one seed built since.
- 146 The Spice Coast: 32 of 32 before the orchard was added, three seeds since. Needs the blocks autumn_leaves and golden_leaves.
- 147 The Fallen Moon: 32 of 32 before the veins in the split were drawn, two seeds built since. A good picture of the light inside is still missing.

## Released or nearly released designs changed on this branch
- 073 Spiral Arms: sailing lane open on every seed, breach in the watch post. Must pass savecheck before it is merged. Seed 4 still has a thin neck of rock at -37 42 -6.
- 076 Nightbloom Basin: steps out of the pool, no water slots, stairs without high steps. Clean on seeds 1, 3, 1001 with the last change. The stilt hut has one door leaf in an opening two wide (kit).
- 082 Hanging Isles: seed 1025 has a thin hold under water at 29 -5 -118.
- 090 The Flooded Theatre: chests win over paving laid later (Tidy).
- Shared by all my designs: Tidy, Ground, Port, Doorway.

## Learned
- A clean audit is not proof. My own tool showed only must-findings, doors, rooms and chests, and hid "no way back out" when it was only a look.
- A house whose doorway was built over has no door block, so no check named it. Doorway.homes now asks for every house whether one walks in without a drop.
- Count what was placed (rungs, doors) in the finished drawing, not while placing.
- mustPass (engine lead) should be used for the trunk stair of 097 and the bridges of 142.
