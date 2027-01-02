# Installing Endless Ocean 2 in ATM10 Aeronautics
Endless Ocean 2 turns the overworld of **new** worlds in All the Mods 10: Aeronautics (ATM10A, tested against 0.8.0) into an ocean of islands with ships. It replaces Endless Ocean 1.x, which was a mod of its own with a fixed adventure.

**Good to know first**
* Only new worlds become an ocean. Worlds you already have open as before and are left alone.
* Worlds made with Endless Ocean 1.x do not work with 2.x. Keep the old jar and a separate instance if you still want to play them.
* Everybody who plays together needs the same files: every player, and the server.

## What to add
The pack already has everything else. You add two files to its `mods` folder:

| File | From |
|---|---|
| `endlessocean-atm10a-1.21.1-2.x.jar` | this project |
| Ben's Sharks for NeoForge 1.21.1, version 1.2.6 or newer | modrinth.com/mod/bens-sharks |

These are needed too, and **ship with ATM10A 0.8.0**, so do not download them again:

| Mod | Version in the pack | Oldest that works |
|---|---|---|
| NeoForge | 21.1.250 | 21.1.228 |
| Sable | 2.0.6 | 2.0.5 |
| L_Ender's Cataclysm | 3.33 | 3.33 |
| GeckoLib | 4.9.3 | 4.7 |
| Lionfish API, Curios (Cataclysm needs them) | 3.1, 9.5.1 | |

## Single player, step by step
1. In your launcher, open the ATM10A profile and choose **Open Folder**. Go into `mods`.
2. If a file called `endlessocean-neoforge-1.21.1-1...jar` is there, delete it. If `config/endlessocean-common.toml` is left from 1.x, delete that too; it is written anew.
3. Put the two files from the first table into `mods`.
4. Start the game. Choose **Singleplayer**, then **Create New World**. Leave the world type as the pack sets it and choose no special ocean type: the ocean comes by itself. The first start takes longer than usual.
5. You stand on the beach of Crescent Bay, in the middle of the map. Craft a **Raft Core**, use it on open water, and build outward from it.

To play with friends over LAN or with a world-sharing mod, they add the same two files.

## Server
1. Stop the server and put the same two files into its `mods` folder.
2. The ocean needs a new world. Move the old `world` folder away, or give `level-name` in `server.properties` a new name. Leave `level-type` as the pack has it; `endlessocean\:endless_ocean` from 1.x no longer exists.
3. Start it. Every player adds the two files to their own game as well.

`allow-flight` may stay `false`: people standing on moving ships are not thrown out for flying.

## Did it work?
* The server log, or `logs/latest.log`, says `[Isles] the overworld is an ocean of islands`.
* If it says `this world already existed without islands`, you opened an old world. Create a new one.
* If the game stops with a list of missing mods, Ben's Sharks is most likely the one: see the first table.

## Settings
* Rules of the game: `config/endlessocean-common.toml`. On a server, the server's file decides, except `rudderDegrees`, which only changes how the rudder looks on your own screen. Numbers with decimals need the point (`45.0`, not `45`).
* Sound volumes and graphics: **Mods**, **Endless Ocean**, **Config**.
* The moving sea is the game's own water, so texture packs and shader packs treat it like any other water. Waves run over open sea only; caves, shores, rivers, roofed water and water you place stay as they are. `waveRange` sets how many chunks away waves are drawn (8 to begin with; lower is faster). `renderWaves` off leaves all water still on screen; ships ride the waves all the same.

## Updating from one 2.x to the next
Replace the jar for the server and all players at the same time; versions cannot be mixed. Make a copy of your world first.

### A world from 2.0 in 2.1
Copy the world folder before you start 2.1 for the first time. The way back is that copy: a world that 2.1 has opened should not be opened with 2.0 again.

* The first start sorts the ocean once, in the overworld and the Nether. Every island somebody may have seen stays where it is, with its design, its chests and your buildings: those with a visited chunk on or around them, those a map was handed out for, the start and the End temple.
* All water nobody has seen gets the new islands. They lie closer together than before (distances are 15 percent shorter), and more of them have a village.
* Along the edge of what you have explored some places stay empty, so that no new island stands on or right beside an old one. There the sea is a little wider than elsewhere.
* Chunks that exist are not changed. An old island therefore does not turn into its new version, and buildings and things that are new in 2.1 are found in new waters only.
* Maps that draw far land in advance or from memory, and waypoints you set by hand on islands you only saw from afar, may show islands that are no longer there. Clear the far view's data for this world if it shows land where there is none.
* Treasure maps drawn before 2.1.0-beta.1.2 often led to nothing. Where nobody has been yet, the chest will be there now; at places already visited the map stays without one. Old woodland maps stay as they are.
* What was decided is written to `endlessocean/isles/<dimension>/layouts.txt` in the world folder, and what stood there before to `layouts-before-2.1.txt`. Do not edit or delete these files.

### New rules in 2.1.0
* **Coming back after death:** on the ship of your own or your team's you were last aboard. When she is stored, sunk or gone, at your bed. Off with `respawnOnShip`.
* **Graves and dropped things** of those who die aboard or at sea come to the deck of their ship, or to the surface when there is none. Mods that set a grave where the player died are followed; GraveStone Mod, You're in Grave Danger and Corpse were tried. Off with `gravesOnShip`.
* **Anchors** hold by the weight of the ship and bite a quarter of a second after the order, at any speed.
* **Sea serpents** of Ice and Fire: one in five of those that new sea would bring. Chunks that exist keep theirs.
* Your `config/endlessocean-common.toml` is brought up to date once: a number that is still the old default (`seaSerpentShare` 0.5, `anchorDropTicks` 30, `anchorRaiseTicks` 100) gets the new one, and everything you changed stays.

### Known limits of 2.1.0
* Treasure maps: each map leads to a buried chest, and each chest is given out once. The more maps come from one and the same spot, the farther away the next chest lies. In rare cases no chest is found in time, and the map chest then holds two nautilus shells instead.
* With many speed papers a ship outruns the making of new sea on slow computers. She then settles to the pace at which the sea comes. On water that has been sailed before she makes her full speed.
* The Explorer's Compass may not find buildings that stand on islands, such as villages, the Dark Temple and most dungeons of Cataclysm. It searches where the game itself would have put them, and we place them on islands instead. Use `/locate structure` with the building's name, for example `/locate structure cataclysm:cursed_pyramid`. That command needs cheats or operator rights.
* Ruins and wrecks of other mods stand in the open sea too. A fast ship that runs into one takes damage. Now and then a blow there opens her below the water, and without repair she sinks.
* On a server that is more than three seconds behind, in a storm and in sea that is only just being made, an animal on deck can stand frozen and be left behind when the ship sails on. This was so before 2.1.0 too. Lead animals ashore, or wait out the storm.

## Echoes of the sea and the Echo Warrior mod
Sixty Echoes of our own join the Echo Warrior mod, version 0.6.x. Without that mod, or with a version they do not know, they sleep: the log says so in one line, operators are told when they join, and everything else in Endless Ocean works as usual.

Before you remove or change Echo Warrior in a world where people use them:
* Relics lying in chests or pockets, and Echoes standing in the world, are kept with all they have learnt and wake when a fitting version is back.
* **Relics inside a summoner are lost.** The summoner belongs to Echo Warrior, and a world opened without that mod forgets its items together with what is in them. Take relics out of summoners first, and out of the berths of ships as well.
* Keep a copy of the world, as with any change of mods.
