# Commands
`/ship` speaks about the ship you stand on, or the nearest one within 200 blocks. Lines marked * need operator rights.

| Command | Effect |
|---|---|
| `/ship info` | Weight, sails, speed now and possible, lean, water, holes, damage, anchor |
| `/ship list` | Your ships and those of your team; operators see all |
| `/ship name <name>` | Names your ship. A name tag used on the raft core does the same |
| `/ship launch` * | A new raft beside you |
| `/ship hole` * | Knocks out the ship block you stand on |
| `/ship flood <0 to 1>` * | Fills that share of the hold |
| `/ship sink` * | Sends the ship down |
| `/ship repair` * | Mends all damaged blocks and pumps the hold dry. Missing blocks stay missing |
| `/ship give <player>` * | Changes the owner |
| `/ship board` * | Puts you on deck |
| `/ship derelict` * | A drifting derelict ahead of you |
| `/raft storm`, `/raft calm` * | Starts or ends a natural storm |
| `/raft wave [height]` * | Rogue wave of 2 to 25 blocks (16 if left out), only during a natural storm |
| `/raft lightning`, `/raft gust` * | A strike aimed at the ship, with its warning; one gust of wind |
| `/raft boss`, `/raft boss end` * | Starts or ends the Leviathan fight |
| `/raft debug` * | Sea, wind, schedule, number of ships, tick time and the ships' share of it |
| `/temple find <name>`, `/temple go <name>` * | Where the nearest temple of that kind lies; takes you to its landing |
| `/temple state`, `/temple win`, `/temple reset` * | How far the temple you stand at has been played; ends its trial; forgets it |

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
* **Owner:** whoever launched it, with their FTB team, or their vanilla team where that mod is missing. Others cannot use its wheel, sails, anchor and weapons.
* **Sails:** small (5 high, pull 1), medium (9, 3.5), large (14, 9), grand (20, 20). Every block counts by its weight; a plank weighs 0.5. Nothing sails faster than 12 blocks per second.
* **Lean:** weight on one side and wind in tall sails lean the ship. Heavy cargo belongs low and in the middle.
* **Anchor:** it flies to the side the wheel is turned to. Furl the sails to stop. Let it go at speed to swing round it, and raise it during the swing to leave in a new direction. A ship too heavy for one anchor drags it; up to four winches add up.
* **Holes** below the water line let the sea in until they are closed with a block. Then the hold empties by itself, faster with more people aboard. A full ship sinks and stays on the seabed as a wreck, with its chests.
* **Nobody aboard:** sails furl and the ship stays where it is. Weather and creatures do no damage unless one of its own people is aboard. Other players always can.

# Controls
Hook: hold to charge, release to throw, hold to reel, release to pause, sneak and right-click to retract. Paddle: hold right-click beside the water. Wheel and weapons: right-click to take, A/D or mouse to aim, left-click to fire, Shift to leave. B accepts the return offer after 60 seconds adrift, more than 50 blocks from the ship.
Collection net: finds drifting within about 2.6 blocks are drawn in. Each net holds one barrel, crate or chest and four loose finds. Right-click the net to take everything.
Tidal Heart: hold right-click to use it. It adds two hearts that survive death, up to 20 extra hearts per player.
