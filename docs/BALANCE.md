# Balancing
## Ships (2.0)
Speed in blocks per second, by ship blocks (weight divided by 0.5) and sails:

| Ship blocks | 1 small | 4 small | 2 medium | 2 large | 4 grand |
|---|---|---|---|---|---|
| 15 | 4.5 | 8.8 | 10.6 | 11.9 | |
| 50 | 3.0 | 6.0 | 7.9 | 11.0 | |
| 180 | 2.0 | 3.9 | 5.2 | 8.2 | 11.8 |
| 700 | 1.2 | 2.5 | 3.3 | 5.3 | 10.3 |
| 2500 | 0.8 | 1.6 | 2.2 | 3.5 | 7.2 |

With x = sqrt(pull * 123 / blocks^(2/3)), the speed is (x^-6 + 12^-6)^(-1/6). The wind moves the pull by up to 15% either way (`windShift`).
The forces are in `ship/Motion.java`, which needs no Minecraft and can be run alone to try other numbers.

## Upgrade papers and gold coins
| Paper | Each | At most | Counts for |
|---|---|---|---|
| Speed | +2.5% (`speedPaper`) | 100, so 3.5 times (`speedPapersMost`); for now at most 25 of them work (`calmSpeedPapers`, 0 to 25), 1.63 times | pace; the rate of turn grows with its root |
| Cannon damage | +5% (`cannonPaper`) | no limit | every gun mounted on the ship |
| Hull | +5% (`hullPaper`) | no limit | what each block bears |
| Crew | +5% (`crewPaper`) | no limit | health and blows of signed-on Echoes, not of players |

All linear, for players' ships only. In high waves no ship does more than about 12 blocks a second, papers or not: faster, her hull leaves the water.
What the papers add comes off by about 6 blocks a second every second before sea that is not loaded, never below the speed she has without them. Before a shore she would touch she slows to about 2 blocks a second; aground, she slips back into deep water with the sails in and somebody at the wheel. At the very edge of the loaded sea every ship waits, with papers or without.
Coins: about one chest in three (`coinChance`), 1 to 3 (`coinMin`, `coinMax`), never in what trials pay. One gold block and eight ingots make one.

## Enemy ships

Looks, guns and sails change at levels 4, 8 and 13 (`ship/ShipPlans`). Every block bears 0.6 times the usual at level 1 and 2.5 times at level 20 (`EnemyYard.toughness`).

| | Length | Blocks | Guns by band | Speed, blocks per second |
|---|---|---|---|---|
| Cargo carrier | 37 to 41 | 1,680 to 1,830 | 2, 2, 4, 6 | 3.6 to 5.0 |
| Battle ship | 35 to 39 | 1,365 to 1,520 | 4, 8, 10, 12 | 4.5 to 6.0 |
| Fighter | 20 to 22 | 420 to 475 | 2, 3, 4, 4 | 5.8 to 6.8 |

### Pirates in a fight
Level: `1 + (distance from spawn - 500) / 700`, give or take one. By level, 1 / 5 / 10 / 20: damage of a shot to a hull 0.35 / 0.71 / 1.16 / 2.06 of a player's cannon; most a direct hit takes from a person 3 / 4.4 / 6.1 / 9.6 before armour; health of the crew 0.59 / 0.95 / 1.4 / 2.3 and their blows 0.53 / 0.83 / 1.2 / 1.95 of the creature's own; planks 0.6 / 0.8 / 1.05 / 1.55 (`Raiders.tough`, which replaces the yard's value). The first levels have hulls that give way sooner still: 1.7 / 1.5 / 1.3 / 1.1 times the loss at levels 1 to 4. Hands: fighter 2 to 6, carrier 3 to 7, battleship 4 to 10.

Measured by `test/RaiderTest`: one captain serves all guns alone, does not steer and mends nothing, so these times are the worst case for the player. One run each; expect a third more or less.

| Ship | Against | Result |
|---|---|---|
| Raft, 1 cannon | Fighter 1 | sunk after 99 s |
| Raft, 1 cannon | Carrier 1 | sunk after about 230 s, three light hits on the captain |
| Raft, 1 cannon | Battleship 1 | sunk after 284 s |
| Sloop, 2 cannons | Fighter 5 | sunk after 156 s |
| Sloop, 4 cannons | Battleship 5 | sunk after 172 s, boarded meanwhile |
| Sloop, 4 cannons | Carrier 7 | sunk after 167 s |
| Ship, 6 cannons | Battleship 10 | usually sunk after about 190 s, with 60 to 100 blocks lost; twice the player went down |
| Ship, 6 cannons | Fighter 15 | sunk after 131 s |
| Ship, 6 cannons | Battleship 20 | the player mostly goes down after about 210 s |

Cannonballs do not break the chests of a pirate, so her loot always reaches the seabed with her. No pirate comes within 340 blocks of the End temple's shore.

## Crates and nets (2.0)
One crate every 20 to 30 minutes under way (`crateMinMinutes`, `crateMaxMinutes`; time at rest or at anchor does not count), and one catch per net every four minutes (`netMinutes`), for at most four nets a ship. `python3 tools/simulate_economy.py` rolls the game's own loot tables; its share of time spent sailing and of crates missed are assumptions:
```
2 hours of play, 55% of it under way, four nets: 1.5 crates opened (none in 5% of sessions, most 3)
Crates: planks 86.0, iron_nugget 30.3, logs 18.4, white_wool 18.3, iron_ingot 18.3, foundation 13.6, rope 9.9, bolt 3.7, experience_bottle 3.6, * treasures 3.1, copper_ingot 2.6, cannonball 2.4, reinforced_foundation 2.3, coal 2.2, diamond 1.9, chain 1.4, harpoon 1.0, nautilus_shell 0.7, enchanted_book 0.6, rope_coil 0.6, lantern 0.5, sail 0.4, repair_hammer 0.4, netherite_scrap 0.4, echo_shard 0.3, sponge 0.3, explosive_round 0.3, trident 0.2, heart_of_the_sea 0.2, shulker_shell 0.2
Nets: kelp 22.0, cod 19.8, stick 17.4, salmon 10.5, planks 4.0, string 3.9, tropical_fish 2.0, pufferfish 1.3, logs 1.3
```
A crate holds two treasures on average. In the pack its table also offers small amounts of allthemodium, vibranium, unobtainium, enderium, refined obsidian and glowstone, platinum and iridium, by common tag.
Loose items, floating barrels and chests, and derelict ships are gone. Rope can be made from kelp or vines, so a first ship needs neither spiders nor luck.

Everything below describes the 1.x adventure. Its frame odds, sail speeds, island spacing and chances for legendary finds are not in 2.x.

The figures came from an older `tools/simulate_economy.py` (4,000 simulated voyages per row; its travel and search times are assumptions, not recorded play).

```
Brief odds                         to 12 frames: median 277 min, fast 10% 211, slow 10% 357 | distance 35821 | islands 10 wrecks 53
islands 35/50/60                   to 12 frames: median 187 min, fast 10% 151, slow 10% 230 | distance 23770 | islands 7 wrecks 36
islands 45/60/65                   to 12 frames: median 168 min, fast 10% 138, slow 10% 207 | distance 21189 | islands 6 wrecks 32
steeper outer                      to 12 frames: median 161 min, fast 10% 133, slow 10% 195 | distance 20218 | islands 6 wrecks 31
```
**Chosen:** wrecks 0.5 / 15 / 35 / 40 %, islands 2 / 45 / 60 / 65 % at 3,000 / 5,000 / 10,000 / 20,000 blocks. Barrels and chests keep the brief's odds. This is the `islands 45/60/65` row: a median of 168 minutes to 12 frames, 138 to 207 for the middle 80% of voyages, about 21,200 blocks from the start. The brief's table takes a median of 277 minutes.
The simulation sails at 3.4 blocks per second. That is mostly two sails.
**Sails (1.2):** 2.8 / 3.6 / 4.0 / 4.4 blocks per second for one to four open sails (was 7 / 9 / 10 / 11). At 3.6, 1,000 straight blocks take about 4.6 minutes and the gap between islands sighted about 13.5. Paddles alone reach 3.6. Collisions damage the ship above 2.4 blocks per second (was 5).
**Legendary finds (1.2):** 12 named items and the Tidal Heart. Chance per chest, by distance from the first spawn:

| Chest | Below 4,000 | Just past 4,000 | From 10,000 |
|---|---|---|---|
| Main island chest | 5% | 30% | 45% |
| Other island chests | 1% | 6% | 10% |
| Main wreck chest | 3% | 18% | 28% |
| Other wreck chests | 0.5% | 4% | 7% |

Between 4,000 and 10,000 blocks the chance rises evenly. Derelicts use the wreck rates. Floating barrels, crates and chests have none.
A find is a Tidal Heart about 30% of the time, otherwise one of Tidebreaker, Stormcaller, Gale, Broadside, Reefsplitter, Mastfeller, Diver's Crown, Hullplate, Undertow, Wavewalkers, Old Faithful or The Long Arm. Each heart adds two hearts, up to 20 (`maxExtraHearts`).
**Nets (1.2):** one container and four loose finds each, drawn in from about 2.6 blocks.
**Leviathan (1.2):** stays within 50 blocks of the ship (`leashBlocks`), ignores players further from the ship than that, and never heals.
**Leviathan (1.3):** twice its normal size (`leviathanSize`): main hit box 9 by 6 blocks, with head, tail, reach and grip to match. Health, damage and the 50 block limit are unchanged. The limit is measured to the middle of its body, so its head or tail can stick out further.
Version 1.1, by request: 5 to 7 drifting items around the ship (was 15 to 25), Eyes of Ender half as likely in every loot table (pearls and blaze powder unchanged), Blue Sharks twice their size.
Islands: `islandSpacing` is 960, about 2,900 blocks of straight sailing between islands sighted (was about 580). Sightings fall with the square of the spacing, so a literal 5x gap (2150) would mean one island about every 14,600 blocks.
Waves push only while the sea outside stands higher than the side it crosses. Speed builds up at 8% per tick toward 0.5 blocks per tick for rogue waves and at most 0.26 for storm swell, then fades.

## Storms (1.4)
| | Before | Now |
|---|---|---|
| Storm waves | 3 to 6 blocks | 6 to 11 |
| Rogue waves | 8 to 12 | 14 to 20 |
| Leviathan fight | 4.2 | 5 |
| Deck tilt at full storm | 16 degrees | 22 |

Threats, each heard first: **wave slams** (bow into the waves takes a third; reinforced foundation is immune), **gusts** (can tear open sails, furled ones are safe; crouch or take shelter), **lightning** (2.5 seconds of crackling at the highest point; a lightning rod within 24 blocks prevents all damage). `stormDamage = 0` turns all of it off. Nothing hurts the ship while nobody is aboard.

Expected loss per storm from a simulation of 40 storms per row, without repairs:

| Ship | Hull points lost | Blocks broken (average / most) | Sails lost |
|---|---|---|---|
| 3x3, one sail open, side to the waves | 90 | 0 / 0 | 0.9 |
| 3x3, furled, bow to the waves | 119 (lightning) | 0 / 0 | 0 |
| 7x14, two sails open, side to the waves | 546 | 1.3 / 6 | 1.0 |
| 7x14, furled, bow to the waves, lightning rod | 188 | 0 / 0 | 0 |

**Sharks (1.4):** see swimmers from 48 blocks (was 26), circle for 2 to 4 seconds, bite for 3 hearts (was 2) and return for up to three bites. They give up when the swimmer gets out or when badly hurt.
Cataclysm's own rules are untouched: 400 health and at most 20 damage per hit, so a 35 HP cannonball counts for 20 against the Leviathan. Its distance limit does not apply to mounted weapons, which would otherwise do nothing beyond 57 blocks.
