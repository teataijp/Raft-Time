# isle_inspect: ask an island what a player would ask (first version; reviewer A keeps improving it)
    python3 /home/claude/out/review/tools/isle_inspect.py Candlewick GullsNeedle who=b seeds=1,2,3 src=/home/claude/wt/isles
* `who` = your letter (own folder /tmp/isles/review-LETTER, so nobody disturbs anybody). `src` = worktree to read (it is only read). A name takes design2 first; `design.BroadsideBastion` takes the old one. A .vol file works too.
* `sev=4` shows the "only have a look" ones too, `most=8` lines per sort, `out=FILE.tsv` appends all findings, `pic=5 to=FOLDER` one 640x400 picture for each of the first five findings of a seed.
* `reuse=1` judges the .vol files of your last call again without building (after a change of the tool, or for `pic=`).
* Coordinates: x z centred, y above the sea, exactly as in check.sh and view.py (`eye= look=`). The .vol files stay in your folder: use them with tools/isles/view.py.
* Speed: about a second per small island on a free core. The first call compiles; it does so again only when a source file changes.

What it means (severity is a guess, YOU judge with a picture; a finding is a place to look, not a verdict):
* A1 stairs with fewer than 24 blocks of ground beyond one end and nothing worth coming for; ladders with no way off. Roofs are left out when nobody can walk onto them; a low roof can still show up.
* A2 boats with a mast and sail whose hull or sail touches wall or rock; leaves in buildings; soil on the floor of a built room. NOT seen: boats without a sail, house in house, roof through roof. Look yourself.
* A3 real door blocks and glass. Openings without a door show up only through A1 and A7.
* A4 pieces joined to nothing, or only by corners; single built blocks on soil. Deliberately floating isles are reported too.
* A5 decks over water with no ground within a step. A6 square pits open to the sky; straight upright faces of bare soil or rock 9 wide, 3 high or more.
* A7 closed rooms, chests, signs nobody reaches. Movement: steps of 1, falls of 3, swimming, ladders, all doors open. A secret behind a wall to be broken is meant so.
* B share of wall blocks standing alone in a very different colour (the speckle in the owner's first picture).
Plants of the preview (tag WILD) are ignored, the game does not place them. The pack may heap or cut ground later: not seen here.
Drifting ice, crust on lava and boulders in the sea are often meant so.
Version 2 (Dec 27), what severity 1 means now:
* A1 real stair blocks, or five or more wide steps of one worked stone cut into other ground, whose LOWER end is shut in. An upper end without ground, roofs, living wood, steps one wide and steps of the same rock as the walls round them are 2 to 4.
* A6 pit: only a full rectangle, 3 by 3 or 12 blocks at least, 4 deep, upright walls, level turf round it. Other hollows are 4. Sawn face: one flat plane 30 wide and 8 high on average that reaches above the water; 25 by 6 is 2. Below the water it is measured too.
* A7 boxes between hooks NAME.a and NAME.b (F.span) count as open, since a trial opens them. A place within 9 blocks of a chest or anchor called "secret" is 3. "Furnished" means chest, barrel, bed, table, furnace, shelf or ladder. Jumps over one or two empty blocks are counted.
* Nether: the lava joined to the edge of the grid carries a ship as water does; lava pools do not.
* A4 drift ice, sand and rock at the water line, leaves alone and single lamps are 2 or 3.
Proof: the old Broadside Bastion, found on the first run: stairs "lower end leads nowhere, closed in by walls or soil" and "boat stuck in stone".
* `python3 look.py OUT.jpg FILE.vol@x,y,z@x,y,z:35 ...` makes one sheet of the places you name (`:35` = distance), each from its freest side.
