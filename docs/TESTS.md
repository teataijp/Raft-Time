# Test matrix and known issues
## Version 1.1.0
Built from commit `d011dc1`, SHA-256 `8de231ed60623d209f9793e1f057185f91c91ad190ca62ee357d2099131f9bb6`.
* 96 checks on 10 new worlds and 12 checks on 20 restarts: no failures, all shutdowns clean. New checks cover items on, in, under and ahead of the hull, wrecks against the hull, wave drag, shark size and island spacing.
* Two real clients (build `4a03837`, same game code): completed start to credits. Paddle seen in first and third person, at rest and paddling. A rogue wave dragged a player about 5.5 blocks along the deck.
* Unexplained: in 1 of 22 new-world test runs of 1.1 an animal and a jumping test player were left behind by the ship. The same world passed on the next run and the cause was not found. The tests run at up to 10 times normal speed.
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
`./gradlew runServer -Dselftest=true` runs the checks (a second run on the same world runs the restart checks). On GitHub, changing
`.github/stress-run` or `.github/client-run` starts the eight-seed run or the two-client run.
If something goes wrong in play, keep `logs/latest.log` and the world folder, and note the last `/raft` command used.
