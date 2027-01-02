# Test matrix and known issues
## Version 2.x, ships
`ci/tests.txt` starts a server in the ocean world, runs `test/ShipTest`, and starts it again on the same world. Covered: launching on sea, lake and lava, speeds of ships from 20 to 2,742 blocks against the table, rudder, anchors (halt, swing, drag, release), lean, guns and recoil, crew work, nets, ramming, storm waves, holes, patching, sinking, the wreck and its cargo, ownership, derelicts, and everything saved.
`test/PortTest` (`-Dt.porttest=true`) covers the Port Bench: a ship of 834 blocks with chests, sign, frame, gun, damage and netherite hull stored and summoned with every block and item compared; berths measured block by block; a crowded bay; a ship called from 2,600 blocks away; two benches at once; refusals; a file that cannot be written; a bench without a berth; the Nether and back; and a second start on a world where a stored ship was also still at sea. In the pack the same with twelve block entities of other mods aboard.

`test/EnemyTest` (`-Dt.enemytest=true`) covers the enemy ships as things that float: each class at levels 1, 5, 10 and 16 is built a little every tick (time per step and per server tick printed) and compared with her plan block by block; lies level and dry; speeds, turning, every post reachable on foot, every gun bearing; a storm; sinking into a wreck; the Port Bench refusing her; and what each class costs a tick. `tools/ships/preview.py` draws and measures the plans without the game.
`ci/tests.txt` starts a server in the ocean world, runs `test/ShipTest`, and starts it again on the same world. Covered: launching on sea, lake and lava, speeds of ships from 20 to 2,742 blocks against the table, rudder, anchors (halt, swing, drag, release), lean, guns and recoil, crew work, nets, ramming, storm waves, holes, patching, sinking, the wreck and its cargo, ownership, and everything saved.
`test/SalvageTest`, also started twice: leftovers of older versions, a long run without anything loose, how often crates come, what is in them, a ship at 12 blocks a second meeting one, opening, emptying, sinking, breaking, hook, nets, and whether a first ship can be made on the start island without mobs or chests.
Not covered there: FTB Teams, storm damage, rescue and coming back aboard after a ship has moved, the Leviathan.

## Version 2.x, does an enemy ship hit?
`test/CrewTest` with `-Dt.crewtest.fights=N` (about 30 in half an hour) repeats its fight between a battleship of level 5 and a crew of three, every other time with our guns empty, and tells of every shot of hers how near it was seen to our hull. In 61 fights of 2.1.0-beta.1.1 and 63 of 2.1.0 she fired 3 to 15 shots each, 30 and 27 in a hundred were seen inside our hull (chance: p = .28), and she hurt our ship in every single one, 11 fights without such a ball included: a ball flies three blocks a tick and is seen once a tick. So the check is that our hull is hurt at any moment of the fight, not at its end, when the crew has mended it. `-Dt.crewtest.blank=true` lets her balls vanish, and that check has to fail.

## Version 2.x, anchors
`tools/ships/anchor.sh all` sails hulls from 15 to 2,500 blocks without the game, with no papers and with 100, the winch forward, amidships and aft, and sets the rule of 2.0 against today's: when the pull is felt, how long she takes to lie still, how far she runs on, how fast and how wide she comes round, what raising gives, an hour of storm, several winches, other settings. `anchor.sh again` lets go a second time from a ship that is still turning. `test/UpgradeTest` with `-Dt.upgradetest.only=anchor` does it in the world with a player, cows and a loose thing on deck; `test/ShipTest` with ships of 15, 50 and 700 blocks.
Not covered: what the chain looks like (client scene `anchor`), a ship of 2,500 blocks in the world.

## Version 2.x, a raft against the smallest pirate
`test/RaiderTest` with `-Dt.raidertest.duel=N` fights N times a lone captain on a raft against a FIGHTER of level 1 and tells what happened to a raft that is lost. Up to 2.1.0-beta.1.1 the fighter ran into the raft in 38 of 100 fights and pressed 3 of 140 rafts under, whole as they were; since then in none of 100. `-Dt.raidertest.foe=WARSHIP` or `CARRIER` for the other two. `-Dt.raidertest.beside=true` lays all three against a raft, along and bow on, and sees them get off; and breaks a raft and a small boat, alone, with a pirate held against them and just touched by one, and sees them go down.

## Version 2.x, autumn woods
Where a design draws orange or golden trees, `build/Grove` plants the whole wood round them as drawn (elsewhere drawn woods are only pictures, the biome grows its own), and `mixin/GroveMixin` keeps the trees of the pack out of there while the world is made. Islands already drawn keep their look.
`test/LeafTest` (`-Dt.leaftest=true`) covers the two leaves and the dry grass as blocks and drawings of older versions. `test/GroveTest` (`-Dt.grovetest=true` with `-Dt.layout`) makes such islands to the end: trees as drawn, on ground, no leaf that can decay, no other trees among them, saplings grow; `-Dt.nogrove=true` makes the same islands without our trees, to compare places taken by buildings and lairs. Pack parts `grove` and `grovenone`. Drawings without a world: `tools/isles/gloom.sh grove`.

## Version 2.x, coins, papers and the tab "Ship upgrades"
`tools/ships/SpeedSim.java` tries the speeds without the game. `test/UpgradeTest` (`-Dt.upgradetest=true`, started twice; `-Dt.upgradetest.only=sailing` for a part) covers coins in chests, the recipe, every way of putting papers in and taking them out with thousands of wild clicks, what each paper does, papers in the wreck, saving, and ships at 0, 25 and 100 speed papers (`-Dt.upgradetest.hold=25` lets only 25 work): straight on, hard over, a jump, a storm, a cliff, a wall, a shoal, a beach, with cows, a signed-on hand and a stand-in player on deck.
Pack parts `upgrades`, `papers`, `fast`, `aground`; `calm25` to `calm100` make the sea first and so measure the ship and not how fast the machine makes chunks. The pack's test machine has two cores: in new sea it stops ships with and without papers. Client scene `upgrades`: the tab with real clicks at interface sizes 1 to 4 in windows of 1280x720 and 854x480.
Animals used to wander on deck up to 6 blocks: hands of the crew pushed them out of their way. On a deck an Echo now steps aside and moves nobody (`GiveWayMixin`); the test runs with and without it. In the pack a sea serpent beside the ship, and cows the pack never lets into the world, looked like animals lost by the ship.
Not covered: boarding at speed, two real clients on one fast ship, a real graphics card. On the slow test client an island came into sight only after the ship had run onto it at 30 blocks a second.

## Version 2.x, grappling hooks
`tools/grapple/SwingSim.java` tries the rope maths without the game: swings keep their height, a moving hold changes nothing, 20,000 ticks of random keys. `test/GrappleTest` (-Dt.grappletest=true) moves a stand-in player with the code of the real client and reports every step with real movement packets: four hooks up a 20 block cliff, swing, letting out rope, leap, a hitch of 12 steps in one tick, the server's limits, a crate, a ship under sail, out of the water onto her deck, fall damage. The `temple` test throws a hook at the sealed End temple. Client scene: `grapple`.

## Version 2.x, a real client
`.github/client-run` lists the runs, `test/ClientDemo` holds the scenes. A server with `allow-flight=false` and one real client, drawn without a graphics card at 1 to 6 frames a second; pictures were looked at one by one.
* Looked at: Crescent Bay, Hanging Isles, ships under all four sails, anchor thrown and ship swinging round it, five open hulls side by side, a hold filling, sinking, the wreck, storm and rogue wave, paddle, hooks, hands on the wheel, hammer, a leaning deck, a hulled ship on lava. Most of it also with Sodium and Iris (no shader pack) at the pack's versions and Sable 2.0.6, and in single player.
* Sea compared side by side with the game's own water, plain, with Sodium, with Complementary Reimagined and Unbound r5.10.1 and with BSL 10.1.10 (Iris 1.8.14-beta.1, default settings, fetched for the run only): from the air, low, beach, caves, a quay with a spring, a waterfall, under water, storm, night, horizon, six open hulls, a flooded hold, the Nether's lava.
* Fast sailing with a far view (scene `sail`): five legs at 12 blocks a second with render distance 16, eyes 8, 41 and 77 blocks above the sea, one leg with a slow server, back over chunks that had left. The depth of every sixth frame is read back, and every line of sight that meets built open sea must hit water; with a shader pack the pictures are looked at instead.
* Chunks ahead of a fast ship on the whole pack server (part `sail`, `test/SailTest`): new chunks a second, how many lie ready ahead, and who spends the time.
* A survival player on ships of 39, 261 and 820 blocks under way: no kick; 0.02 blocks of drift in 30 seconds, 0.03 while an anchor swings the ship round, 0.17 in a storm of 8 blocks. Jumping and walking work.
* 410 models and textures, 42 sound events with 107 files and all names: none missing. The sound layers follow calm, sailing, storm, diving and the beach with four ships about. The recording has no square waves (peak at least 5 times the average level in every file) and there is no creaking.
* The same player on a server that needs 150 or 250 ms a tick and stands still for 1.5 seconds now and then, at up to 10 blocks a second: never more than 0.02 blocks from their place.
* Creatures on deck used to be left behind where the server could not make the sea fast enough: the ground under them stopped ticking and the ship sailed on. Ships with somebody aboard now ask for the sea ahead and wait at its edge (`test/DeckTest`, also in the whole pack). On a slow server that can be a stop of many seconds; a message says so.
* Paddles, recoil and gusts were undone one step later and counted as collisions since the ships were rewritten. Fixed, and tested some ticks after the push.
* Crew with Echo Warrior: signing on by right click, four hands at work on a moving deck, pointing at an enemy ship with the middle mouse button, boarding, the mark, warning effects. Pick block still works on near blocks. Pictures of two temples, the End temple in its storm and the lava ocean from a ship.
* Cost on the test machine per tick, one ship: 94 blocks 0.1 ms ours and 3 ms Sable and the game; 965 blocks 0.1 and 5; 2,701 blocks 0.15 and 14. A dozen holes at once cost a single tick of 10 to 20 ms.
* The view from the helm: `test/HelmCheck` tries its framing by numbers on ships of 3 to 60 blocks (in the game's absence too, see the class), `helm_*` scenes in `test/ClientDemo` take the wheel with a real click and film hands and camera, look round, zoom, steer, sail through a storm, lie under cliffs, and end the view by letting go, a hard blow, death and sinking.
* The composed music: the joins of all six loops, the draw of the pirate songs and the change to the second part of Great Exit are compared sample by sample with the files (`./gradlew musicTest`). A real client played a whole voyage (on and off the raft, 30 blocks out, pirates, a wild Leviathan, the guardian, slider at 0, pause); in its recorded sound Great Exit runs through its loops into the second part without one sample missing.
* Not run: a real graphics card and its frame rate, more than one real client, bad connections, the whole pack with a client, the Leviathan on screen, listening by a person.
* Open: with Sodium, Iris and Sable 2.0.6 the view is not tinted while the eyes are under the water of a flooded hold. The water itself is drawn, and the tint works without them.
* On a very slow computer a ship can stay unseen for some seconds after it comes into sight, because the game builds chunks in the order they came.

The sections below describe the 1.x adventure and its old tests.

## Version 2.x, Echoes of the sea
| Test (`ci/tests.txt`) | What it checks |
|---|---|
| `crew60` | With Echo Warrior: each of the sixty is called, follows, fights, uses the active skill, learns, is saved, goes home and comes again; relics in chests, none in what trials pay; far players do not make the mod's archer load the world |
| `crew60none` | Without it: relics and Echoes sleep and keep every line of their data |
| `trip1`, `trip2`, `trip3` | One world with the mod, without it, with it again |
| `crewsours` | The crew test with six of ours as hands |
| `skills` | All 180 skills by themselves |
| `people`, `peoplenone` | Who lives in which bed, all 60 quests played through (paid, once, closed while carried, open again after a loss), bite and cure, 5,000 brushed blocks, a dig site on the spawn island; the same without Echo Warrior |
| `gaze` | Four kinds of Echo Warrior's own people aboard: tick time and chunks while the captain looks about |

Client scenes `echoes` (all sixty; with `-Dt.echoes.skills=true` their active skills, with `-Dt.echoes.work=true` the five postures of ship's work) and `gaze`.
Not covered: help from an ally when one of them goes down, sitting and swimming (never looked at in a picture), the cost for a real graphics card.

## Version 1.4.0
Built from commit `7a01a88`, SHA-256 `c5e8cdca995de757c90f46d41ac8e2342a2b21305c3362d52b6b6ac7c4cf3dd9`.
* This build: 122 checks on 2 new worlds and 12 checks on 4 restarts, no failures, clean shutdowns. The build before the final mix and shark tuning (`ceeefc6`): 122 checks on 8 new worlds and 12 checks on 64 restarts, no failures. New checks: storm curve, rogue wave damage, lightning, lightning rod, shelter, gusts on open and furled sails.
* Two real clients (`ceeefc6`): start to credits.
* The sound output of a real client was recorded through 18 scenes and measured. Average level in dB: beach -25, middle of a desert island -43, cellar there -51; calm deck -27, shut cabin -30 with the highs gone, open door in between; storm deck -19 to -22, storm cabin -25. No clipping.
* Found and fixed while testing: the storm bed buried thunder and the Leviathan; muffling took about 8 seconds to follow a player indoors, now about 3.
* Not run: listening by a person, Sound Physics Remastered, Sodium, a full natural storm played by people, a world from 1.3 continued in 1.4. Falling overboard in a storm happens on an open deck (3 times in 75 seconds in the recording).

## Version 1.3.0
Built from commit `54cdcec`, SHA-256 `85bbc0029fe84782b4139c6420d3f6abd26d606ac7a0d061dc2e78a221a7fda3`.
* 114 checks on 10 new worlds and 12 checks on 68 restarts: no failures, all shutdowns clean. New checks: the Leviathan's body, head and tail boxes at twice the size, boxes following it through a leap, a respawned player on deck.
* Two real clients on the same build: start to credits, including a death and respawn on a moving ship, and pictures of the Leviathan leaping over the ship.
* Found and fixed while testing: a respawned player spent about a second at the world spawn before arriving on deck; a slow client could be kicked for flying while standing on the ship.
* Not run: a fight fought by people at the new size, Sodium, a fight saved in 1.2 and continued in 1.3.

## Version 1.2.0
Built from commit `962d5da`, SHA-256 `79d438a51aca42190c5c667bde28dc39d89cdcc25cf2709b66b7391014865b78`.
* 110 checks on 10 new worlds and 12 checks on 68 restarts: no failures, all shutdowns clean. New checks cover nets (one container and four loose finds, on a moving ship, emptied by a click, no hole in the water), sail speed, legendary odds and enchantments, Tidal Hearts through death, the Leviathan's 50 block limit and health.
* Two real clients (build `8ca4df1`; since then only the boarding wait below changed): completed start to credits. Pictures checked of the paddle stroke, the rope in hand and both hands on the wheel in first and third person, and loaded nets in the water.
* Found and fixed while testing: a returning player was given up on after 400 ticks if the ship had not loaded yet; loose finds could ride along in a damaged bow.
* Not run: Sodium, worlds made in 1.0.0 or 1.1.0, a full human playthrough at the new sailing speed. Nobody has listened to the reworked Leviathan warning, roar and splash.

## Version 1.1.0
Built from commit `d011dc1`, SHA-256 `8de231ed60623d209f9793e1f057185f91c91ad190ca62ee357d2099131f9bb6`.
* 96 checks on 10 new worlds and 12 checks on 20 restarts: no failures, all shutdowns clean. New checks cover items on, in, under and ahead of the hull, wrecks against the hull, wave drag, shark size and island spacing.
* Two real clients (build `4a03837`, same game code): completed start to credits. Paddle seen in first and third person, at rest and paddling. A rogue wave dragged a player about 5.5 blocks along the deck.
* Unexplained: in 1 of 22 new-world test runs of 1.1 one animal was left behind while sailing straight. The same world passed on the next run and the cause was not found; probably chunk loading at test speed. The tests run at up to 10 times normal speed.
* Not run: a real player steering into wrecks, and a full playthrough with the new pacing.

## Version 1.0.0
Tested jar: built from commit `0a4f391`, SHA-256 `6f1ec388b4e4700f2ea2889f87d330176c7ab343fe0f32eb175e334f0e5730d3`.
NeoForge 21.1.267, Sable 2.0.7, Cataclysm 3.33, Ben's Sharks 1.2.6, GeckoLib 4.9.6, Lionfish API 3.1, Curios 9.6.1.

## Passed
| What | How | Result |
|---|---|---|
| 90 gameplay checks, new world | scripted players on a real server; dev server, production server and 8 other seeds | 10 of 10 boots, 0 failures |
| 12 restart checks | same worlds started again: ship, position, blocks, chest, damage, anchor, nets, deck spot, finished run, safe fallback spot | 20 of 20 boots, 0 failures |
| Clean shutdown | every boot above reaches the final save | 30 of 30 |
| Two real clients | start, sailing, jumping, storm, islands, wreck, boss, gate, credits | completed; standing players moved about 0.03 blocks relative to the deck or less until storm waves swept one overboard, as designed |
| Ship cost | about 3,100 blocks | 6 to 9 ms per tick |

The 90 checks cover the deck, jumping while turning, sails, rudder, anchor, rowing, furnace, hopper and piston aboard, splitting, repair,
nets, hook, weapons, waves, sweeping and shelter, shore and hull damage, air inside hulls, rescue, derelicts, frame odds, the End ring,
the Leviathan (rise, breach, beams, death), the gate and the credits. Scripted players do not send real mouse or keyboard input.

## Failed
None on the tested jar.

## Not run
* More than two real clients, and any simulated latency or packet loss.
* Frame rate and look on a real graphics card. Test clients used software rendering at 2 to 9 fps.
* Real mouse and keyboard use of the wheel, weapons and hook.
* Sound by ear (test machines have no audio device).
* Single player and LAN world creation, Sodium, shader packs.
* A full human playthrough. Pacing (median 91 minutes to 12 frames) is from a simulation only.
* Logging out mid-storm or mid-boss with a real client; reconnecting 5,000 blocks out.
* A ring built on land; shark behaviour over a long session.

## Not implemented or partial
* Hands do not visibly grip and turn the wheel.
* Surface beams are Cataclysm's own beam attacks, adapted to ships. There is no additional custom beam move.

## Found and fixed during testing
* Restarting a world with a started voyage crashed.
* The server could hang while stopping, before the last save (3 of 24 boots before the fix, 0 of 48 and 0 of 30 after).
* Leviathan beams deleted hull blocks outright, could remove the core, and missed players behind the hit.
* A returning player could be put back above a hole made while they were away.
* Jumping on a moving deck left the player behind.

## Known issues
* Ben's Sharks and GeckoLib log "Unable to parse animation" at startup. This comes from the shark mod's files.
* Sable updates may break this mod. Keep 2.0.7.

## Reproducing
`./gradlew runServer -Dselftest=true` runs the checks (a second run on the same world runs the restart checks). (Both belong to 1.x and are gone.)
If something goes wrong in play, keep `logs/latest.log` and the world folder, and note the last `/raft` command used.

## Soft grounding

`groundtest`, pack part `ground`: hulls of 9, 15 and 28 blocks without papers run onto a shoal, a pillar and a cliff at 2.5 blocks a second, in the pack onto its own ocean pillar and wreck instead, and are pressed against it for 15 seconds more. No block may be lost and no hole made. At 9 blocks a second a cliff must break timber. The limit is `softTouchSpeed` in the config (3 blocks a second, 0 switches it off); between it and 2 blocks a second more a blow reaches its full force, and the blocks it may break grow from one to all at 8 blocks a second (`ship/Knock`; `tools/ships/knock.sh` counts it out without the game). Knocks less than ten seconds apart are one grounding and cost no more than the hardest of them. Hulls of 15 and 28 blocks are also run at 4, 5 and 8 blocks a second straight onto a cliff and along a reef at 25 degrees to their course, in the pack at 4 onto its wreck; every blow is reported as speed:blocks broken. Onto the pillar they come at 4, 5 and 9; whoever came straight at 4 must still be afloat 90 seconds after the first touch, at 5 after 15. Blows of other ships, shots and beasts are not touched by it.

Not covered: lava ships in the Nether, a ship that is already worn or holed, seas in a storm.
