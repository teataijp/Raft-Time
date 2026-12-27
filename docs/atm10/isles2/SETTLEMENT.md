# How to put a village on an island

`isles/design2/Settlement` builds the lanes, houses, yards, pier, lamps, bell and people. Do your ground, skin and `flood()` first, the village after that, preview trees last.

```java
// Settlement is not the Setting of Layouts: use design2.Setting (TEMPERATE, TROPICAL, MANGROVE, GLACIAL, VOLCANIC, DESERT, HIGHLAND, CRYSTAL)
Settlement v = new Settlement(I, Setting.HIGHLAND, seed).turf(Mat.GRASS_COLD);   // .deck(3) = boardwalks at one height, for mud and water
v.reserve(x, z, 9);                    // ground you keep for yourself: your landmark, a pool, a stair
v.quay(shoreX, shoreZ, 0, 1, 11);      // first of all; from the shore out along one of the four main directions; becomes the landing
v.lane(new double[][]{{...}, {...}}, 3.4);         // main street, starting at the pier; then side lanes that start ON a lane
v.lane(v.route(ax, az, bx, bz), 3);    // the same, but round steep ground
v.place("name of a plan", x, z, 2);    // a house where you want it; front 0 = -z, 1 = +x, 2 = +z, 3 = -x (optional)
v.settle(6, 4, 2, 2, 1);               // homes, workshops, stalls, stores, halls; adds homes until everybody has a bed
v.landmark(x, z, 2); v.finish("");     // the bell, the people and the routes are made here
if (!v.faults.isEmpty()) ...           // must be empty on every seed of the audit
```
`.wear(House.Wear.ABANDONED)` or `RUINED` gives empty places. `.bare()` leaves the ground between the houses to you.

## What we learned from the residents
1. **They walk by the game's rules.** One block up, at most three down, two blocks of headroom, 64 blocks of sight. A step up needs three free blocks above the lower step. Never change a lane, a doorstep or a roof edge after `finish()`: the routes are written there.
2. **Doors.** A shut door counts as a wall when it is the *target* of a walk. Never put a marker, a bend or a work place into a doorway. Keep the cell in front of a door and the one behind it free: no carpet, pot, lamp or stair.
3. **Railings.** A railing with a block, barrel or stair beside it gets climbed, and whoever stands on it does not come down. Keep railings clear on both sides. Leave no gap between a deck and a house: people fall through it.
4. **Water edges.** No open water beside a door or a bed. Next to lanes the bank must rise in steps of one, so that whoever falls in can walk out again. Lanes over water are at least three wide, two in the narrowest place.
5. **Several heights** (stilts, terraces, towers): join them with lanes that climb one step in two blocks. Ladders, lifts and rope bridges with gaps are for players only; every home and work place also needs a walkable way.
6. **Two villages on one island** each need their own `Settlement` object with its own bell; people take the nearest one.
7. **Lights.** Lanterns stand on a block or hang from one. Glowing blocks sit in a wall, floor or post, never alone in leaves or air.

## Before you hand it in
- `tools/isles/settle.py check 1 32` checks the kit itself. For your island run the usual audit; it includes the ways from the landing to the doors, and `v.faults` covers beds, work and bell. Throw or print when it is not empty.
- `-Dt.settletest=true` tests the eight sample villages in the game: work, sleep, water, rescues (fewer than one per village and day). It does not test your island. After the first server test, look there for people at night and at noon.
- A village needs about 90 x 70 blocks of fairly even ground and takes about 0.5 s to build.
