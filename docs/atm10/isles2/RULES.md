# Island overhaul (2.1): rules for the design team
The owner's brief is the authority: `/mnt/user-data/uploads/e0ad0219-Endless-Ocean-Island-Master-Prompt.md` (sections 3-6 for every island, 7-8 trials, 9 End, 10 Nether, 13 how to read plans, 14 your cards). `register.json` here holds every card as data. Read `docs/atm10/TEAM.md` and `PORTING.md` too. The owner ordered this work; where brief and older plans differ, the brief wins. Reference build is 2.0.0-beta.5, not beta 4.

## How it fits together
* **Places do not change.** `IsleType`, `Sea`, `Atlas` decide where an island is and what it is for, exactly as today. A *layout* is chosen for that place afterwards, with its own random stream. More layouts never mean more islands. Engine lead owns this (`isles/*.java`, `isles/build/*`).
* **Old worlds keep their islands.** Existing design classes stay untouched as generation 1. Every new or rebuilt design is a new class in `isles/design2/` named after its key in CamelCase (`GlacierShards`, `TheLastMooring`), `implements Blueprint`. Shared village and detail parts go into kits there; copy what you need from old kits, do not edit the old ones.
* Until the engine lead's registry is merged, work with the picture tool only. After that each class is registered in one line: number, key, span, grid width, class of size, setting.
* Start the ground from `build/Sketch`: `new Sketch(strokes, span, seed)`, `.field(I)`, `.spot("26")`, `.line("2635")`. Grid width = span plus at least 24 blocks each side for the slope under water.

## What counts as done, per island
1. Its own silhouette, landmark, route, secret and seed variation as the card says. No copied mound, no palette swap, no empty shell.
2. Exact blocks where the card names them (stairs, slabs, trapdoors, chains, stained glass): `I.block(x, y, z, "minecraft:...", MAT)`. Only vanilla ids or ids checked in the pack.
3. Everything is held up: rock down to the seabed, lamps by a real bracket, chain or niche, trees rooted. `Check` must pass on 32 seeds with no loose or unsupported parts.
4. `mustSail` to the landing, `mustWalk` to landmark, secret and back; low and high tide.
5. Looked at with your own eyes: overview, approach from the deck, player height, and at least three seeds beside each other. Fix what looks wrong before showing it. Send contact sheets to `/home/claude/out/isles2/NNN_key.jpg`.
6. Chests are ordinary chests with a loot table (Lootr takes over). Legendary items only through the engine's one bonus path.
7. Build time under 3 s (grand: 8 s), no static mutable state, pure function of the seed.
Original work only. Two CPU cores are shared by everybody: `nice` your renders. Report plainly what is not finished.
