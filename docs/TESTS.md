# Test matrix and known issues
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
