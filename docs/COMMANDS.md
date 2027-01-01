# Commands
`/ship` speaks about the ship you stand on, or the nearest one within 200 blocks. Lines marked * need operator rights.

| Command | Effect |
|---|---|
| `/ship info` | Weight, sails, speed now and possible, lean, water, holes, damage, anchor |
| `/ship list` | Your ships and those of your team; operators see all |
| `/ship name <name>` | Names your ship. A name tag used on the raft core does the same |
| `/ship store` *, `/ship summon <name>` * | Gives that order at a Port Bench you stand by |
| `/ship fit` *, `/ship strip` * | Fits the Netherite Reinforced Hull in your hand to the ship; takes it off |
| `/ship launch` * | A new raft beside you |
| `/ship hole` * | Knocks out the ship block you stand on |
| `/ship flood <0 to 1>` * | Fills that share of the hold |
| `/ship sink` * | Sends the ship down |
| `/ship repair` * | Mends all damaged blocks and pumps the hold dry. Missing blocks stay missing |
| `/ship give <player>` * | Changes the owner |
| `/ship board` * | Puts you on deck |
| `/ship crew` | Who is signed on, and what each of them is doing |
| `/ship pirate <carrier, warship or fighter> [level]` | Operators: sends a pirate ship to the horizon of your ship |
| `/ship recall` | Calls the crew back to the ship |
| `/raft storm`, `/raft calm` * | Starts or ends a natural storm |
| `/raft wave [height]` * | Rogue wave of 2 to 25 blocks (16 if left out), only during a natural storm |
| `/raft lightning`, `/raft gust` * | A strike aimed at the ship, with its warning; one gust of wind |
| `/raft crate` * | A full floating crate 14 blocks ahead of you, if there is open sea |
| `/raft boss`, `/raft boss end` * | Starts or ends the Leviathan fight |
| `/raft debug` * | Sea, wind, schedule, number of ships, tick time and the ships' share of it |
| `/temple find <name>`, `/temple go <name>` * | Where the nearest temple of that kind lies; takes you to its landing |
| `/temple state`, `/temple win`, `/temple reset` * | How far the temple you stand at has been played; ends its trial; forgets it |
| `/echoes give <name or all> [player]` * | The relic of one of the sixty Echoes of the sea, or of all of them |

# Temples
Every temple's trial is shared by everyone there and saved with the world. The chest appears when it is done; with Lootr each player gets their own loot from it.
* **Heart of the Tide:** touch three seals, one each at low, middle and high water. The tide in the well turns by itself in about three minutes.
* **Stormspire:** ring the bells on the copper hoops from the lowest up. A ring of sparks on the ground warns two seconds before lightning strikes there. Iron, gold, chain and netherite armour draws it and makes it worse. Indoors is safe.
* **Drowned Foundry:** open the sluice on the slope above the hall, then light the lamp in every hammer's block while the iron is up. It rattles before it falls.
* **Diver's Well:** swim down and visit three copper bells full of air.
* **Causeway:** stand on every tower in turn. All leaps can be jumped; a thrown hook also holds on the old copper and pulls you to it.
* **Reef Vault:** the hatch opens at low water. A Brine Key fished from the terraces opens it for good, and digging in works too. A lamp inside lets you out.
* **Broadside Bastion:** entering the court wakes the garrison. When two or fewer are left the captain comes out, and the chest opens when the captain falls.

# Ships
* **Launch:** use a raft core on open water, or on the shore beside it. It needs a patch three blocks wide. The bow points where you look. Build outward with foundations or any other blocks. Crouch and click the core with an empty hand to take a bare raft of nine blocks out again.
* **Port Bench:** paper, ink, a feather, a compass and planks. Its ledger lists your ships and those of your team, wherever they are. *Store* takes a ship out of the world with everything in and on her blocks; animals, Echoes, boats and things lying on deck are set down by the bench, and anyone who had left the game aboard comes back there. *Summon* brings a stored ship, or one at sea anywhere, to the nearest open water with ten blocks of room around her and two below, at anchor with her bow to the open sea, under a light that only the caller sees. What stands on deck comes along when she is only moved.
  It is refused while people are aboard, within 30 seconds of a fight, while she sinks, while a machine joins her to something else, and from a bench on a ship. A hull with burnable blocks at its outside cannot be called to the Nether. `berthReach` and `calmSeconds` in the config set how far a berth is looked for and the wait.
* **Netherite Reinforced Hull:** a netherite block, four diamond blocks and four logs. One per ship, in the ship's menu. Running aground, ramming, waves, gusts and lightning no longer harm her blocks; cannon, creatures and explosions still do. It shows as a dark strake around the ship. A sunk ship leaves it on the wreck.
* **Owner:** whoever launched it, with their FTB team, or their vanilla team where that mod is missing. Others cannot use its wheel, sails, anchor and weapons.
* **Sails:** small (5 high, pull 1), medium (9, 3.5), large (14, 9), grand (20, 20). Every block counts by its weight; a plank weighs 0.5. Nothing sails faster than 12 blocks per second.
* **Lean:** weight on one side and wind in tall sails lean the ship. Heavy cargo belongs low and in the middle.
* **Anchor:** it flies to the side the wheel is turned to. Furl the sails to stop. Let it go at speed to swing round it, and raise it during the swing to leave in a new direction. A ship too heavy for one anchor drags it; up to four winches add up.
* **Holes** below the water line let the sea in until they are closed with a block. Then the hold empties by itself, faster with more people aboard. A full ship sinks and stays on the seabed as a wreck, with its chests.
* **Nobody aboard:** sails furl and the ship stays where it is. Weather and creatures do no damage unless one of its own people is aboard. Other players always can.

# Controls
Hook: hold to charge, release to throw, hold to reel, release to pause, sneak and right-click to retract. Paddle: hold right-click beside the water. Wheel and weapons: right-click to take, A/D or mouse to aim, left-click to fire, Shift to leave. B accepts the return offer after 60 seconds adrift, more than 50 blocks from the ship.
Collection net: hang it at the water line and sail. Each net catches fish, kelp, driftwood or, seldom, string about every four minutes and keeps up to nine stacks; more than four nets catch no more than four. Right-click it to take everything, or empty it with a hopper. A floating crate that touches a net is held beside the ship: with the net empty, right-click opens the crate, and crouching with empty hands casts it off.
Rope and string: six kelp or vines make a rope, and a rope comes apart into three string.
Tidal Heart: hold right-click to use it. It adds two hearts that survive death, up to 20 extra hearts per player.

# Orders at the wheel

* **Hold R at a ship's wheel** (key "Orders at the Ship's Wheel") for the action wheel: point with the mouse and let go, or tap R and click. The middle, the right button and Escape cancel. The ship is steered meanwhile. Only at the wheel does the key belong to this mod; whatever else uses R works everywhere else.
* **Ship menu:** the state of the ship, one place for a Netherite Reinforced Hull, and with Echo Warrior a berth for each Echo Summoner. Putting a summoner in calls its Echo on deck and signs it on, within a second, and a hand of the ship needs no fuel; taking it out sends the Echo home. Right-click a berth for the Echo's own window. A fallen Echo returns by itself after half a minute (`berthRecoverySeconds`), or later if the server has set a longer time in Echo Warrior. A summoner without a relic calls nobody; the chat says so. Numbers in locked berths say how many blocks the ship needs.
* Only the ship's owner and team change the crew, and only an Echo's owner takes its summoner. The ship's people can send somebody else's Echo home with a click. When a ship sinks or is taken apart, the summoners go back to their owners, at the next login if need be.
* **Focus repairs:** all hands leave guns and boarding, close holes and mend. Only when nothing is left to mend, or no material, do they turn on intruders. **Free duties** ends it. Both appear when there are Echoes aboard, and the order is kept.
# Floating crates
* Every 20 to 30 minutes of sailing a crate two blocks wide drifts on the open sea ahead of your ship, a little beside your course. Look for circling gulls by day and a lantern by night. A ship at rest never gets one, and there are none near land.
* It opens with a right click like a chest, for everybody at once. Whoever comes first gets the things: with Lootr too, one crate has one inventory.
* Inside: planks, logs, iron, nuggets, rope, foundations and wool every time, now and then a hammer, a sail or ammunition, and one to three treasures. Legendary finds and Tidal Hearts are only on islands.
* A crate cannot harm or slow a ship, and ships, shots and storms cannot harm it. A hook pulls it to you and opens it. Emptied, it sinks. Broken by hand, it drops what it holds.
* Settings: `floatingCrates`, `crateMinMinutes`, `crateMaxMinutes` and `netMinutes` in `endlessocean-common.toml`.

# Creatures of other mods
* **Sea serpents** of Ice and Fire Community Edition: of those that new ocean would bring, one in five comes. `seaSerpentShare` in `endlessocean-common.toml` (0.2; 1 leaves them as that mod has them, 0 keeps them all away). A config file that still holds the older default of 0.5 is changed to 0.2 once; any other number stays. It counts for chunks made from now on. Serpents that are there stay, and summoned or bred ones and those from eggs and spawners always come.

# Crews and pirates
* **Signing on (needs the Echo Warrior mod):** right-click your Echo aboard your ship with an empty hand. Do it again to let it go. Room grows with the ship: 2 on a bare raft, 6 at about 180 blocks, 12 at 700.
* **Work:** the crew closes holes, serves the guns and mends damage by itself, with planks, iron and rounds from the ship's chests. Without materials it does nothing. Whoever goes overboard comes back.
* **Boarding:** point at an enemy ship and press the pick block key (middle mouse). Your team sees a mark over her. Within 7 blocks the crew jumps across and fights. It returns when her deck is clear, when the ships part, or when you point at her again.
* **Fights between players** need PvP on the server and depend on "PvP style" in Echo Warrior: *Cooperation* means crews never fight people; *Brief retaliation* (the mod's default) means they fire back and defend, but do not fight other Echoes; *Conflict* allows full boarding. Ships of one team never harm each other.
* **Pirates** sail the open sea outside the first 500 blocks around the start island: large *carriers* with few guns and the best cargo, *battleships* with broadsides and boarders, and small quick *fighters*. They follow their own course until a ship with people aboard comes within reach (carrier 60, battleship 90, fighter 110 blocks). Then a horn sounds, and about eight seconds later the first shots may fall. Guns hiss before they fire, and sparks on the water show where the ball lands. They never attack a ship none of whose owners is aboard, and give up when you get well away.
* **Levels** run from 1 near the start to 20, one more about every 700 blocks. Level means more damage, a larger and stronger crew and tougher planks, and better loot. Point the crosshair at a pirate (up to 170 blocks, also from the bird's-eye view) to see her class, her level and what is left of her hull. The badge is green for easy prey, yellow for a match, orange for dangerous and red for deadly, measured against the ship you stand on.
* A pirate goes down when her bar is empty, when she fills with water, or 45 seconds after the last of her crew has fallen. The wreck keeps her chests.