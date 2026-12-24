# ATM10A build: how the team works
Product: Endless Ocean for All the Mods 10 Aeronautics (ATM10A 0.8.0, NeoForge 21.1.250, Java 21, Sable 2.0.6, Cataclysm 3.33). Mod id stays `endlessocean`, package `com.raftime.endlessocean`, version 2.x, integration branch `atm10`. The approved plan is summarised below. The overseer merges, runs the full pack and talks to the owner; specialists report to the overseer.

## Approved plan
* New worlds become an ocean automatically; existing worlds are never touched. No raft is given. Start on Crescent Bay at 0,0. The pack's ores, caves, biomes and structures stay. Full-depth caves and deep dark below the seabed. Islands about 900 blocks apart, huge ones rare.
* 20 overworld island designs, 7 item temples, 8 Nether islands, the End temple (design/atm10 on branch `atm10-plan`; working copy in /home/claude/studio, pictures `*_hero.png`, `*_plans.png`). They are generative: every seed differs.
* Custom items (Tidal Heart and the 11 legendaries) come only from chests on islands: always in their temple, sometimes in other island chests, never wrecks, barrels or nets. The pack has Lootr, so chests must be ordinary vanilla chests/barrels with a loot table set (`setLootTable`), nothing hand-filled; no claim system.
* Ships: many per world. Raft core crafted and placed at the waterline, built outward. Owner = FTB team when FTB Teams is present, else the player. Top speed 12 blocks/s, lower with weight; every block counts by its Sable mass. Sails: small 5 high (power 1), medium 9 (3.5), large 14 (9), grand 20 (20). Hull drag low forward, high sideways; lean from uneven load and wind; ramming by momentum; cannon recoil. Anchor is thrown to the side you steer toward and is a real cable: halts slow ships, swings fast ones round (centripetal), whip turn when raised mid-swing, drags when the ship is too heavy (reference simulation: /home/claude/preview/anchor.py). Holes below the waterline flood the ship: it settles, leans, slows, and sinks if not patched. A sunk ship rests on the seabed as a wreck with its contents, lootable by anyone.
* Nether: open lava ocean with islands; obsidian ships with sails, weapons and crews. Vanilla/lava boats and airships are allowed, no limits.
* Echo Warrior mod (jar /mnt/user-data/uploads/9936e573-echo-warrior-neoforge-1.21.1-0.6.1.jar, optional dependency, do not copy its assets or code): Echoes summoned aboard become crew: man the nearest free weapon, load it from the ship's chests, fire at enemy ships; repair holes and damaged blocks with materials from the ship's chests; boarding: middle mouse button on an enemy ship marks it, Echoes jump across when close enough and fight Echoes and players aboard, returning when clear or when the own ship is marked. Middle-click on near blocks still picks blocks. Crew size grows with the ship, 2 to about 12.
* Ghost ships crewed by hostile Echoes sail the open ocean. Only other players' ships may attack a ship whose owners are offline; ghosts and creatures may not. Beaten ships sink.
* Leviathan guards the End temple (permanent storm), must be beaten before the temple opens, drops nothing. The temple's blocks cannot be mined until then. Eyes of Ender are crafted normally. No credits. Cataclysm's own Leviathan elsewhere is unchanged.
* Ben's Sharks stays a required mod (the owner adds it).

## Rules
1. Work only in your own git worktree and branch `atm10-<name>` (commands below). Touch only files you own; to change a shared file keep it to the few lines needed and list them in your report. Never push to `main`, `atm10` or others' branches, never force-push, never touch `build-output`, releases, or the owner's computer.
2. Minecraft does not compile on this machine. Pushing your branch runs CI (`.github/workflows/atm.yml`): compile plus the server tests in `ci/tests.txt`; edit that list on your branch to run the tests you need (keep each run short). Fetch results: `/home/claude/tools/atm.sh <branch> <polls> <worktree path>`; output lands in /home/claude/out/<branch>. A run takes 5 to 15 minutes, so batch your work and read code twice before pushing. Pure Java without Minecraft classes can be compiled and tried locally with javac (see /tmp/jt for a stub of RandomSource).
3. No Minecraft source is available; use your knowledge of 1.21.1 Mojang names and read CI errors. `javap` on jars works.
4. Tests are part of the work: add a server test class in `test/` printing `[XTEST] ok|FAIL name: detail` and `[XTEST] DONE n checks, m failed`, enabled by `-Dt.xtest=true`. Say honestly what no test covers.
5. Two shared CPU cores: no long local loops, `nice` heavy renders. Commit small, clear messages, end them with nothing extra.
6. Original art, sound and code only. Sable's makers ask AI tools not to contribute to Sable: only use its public API, never bundle or patch its files. Do not redistribute other mods' files (nothing from the pack may be committed or published).
7. Performance is a feature: the pack is heavy. No per-tick world scans, no unbounded maps, thread-safe world generation (it runs on many threads).
8. Style: compact Java like the existing code, short comments that say why, plain English player texts, lang/models/loot generated by `tools/gen_assets.py`.
9. Final report to the overseer: what works (with test evidence), what does not, shared files touched, config keys, risks. Under 500 words.

## Setup for each specialist
    git -C /home/claude/raft-time worktree add /home/claude/wt/<name> -b atm10-<name> atm10
    cd /home/claude/wt/<name>      # then commit and: git push -u origin atm10-<name>
