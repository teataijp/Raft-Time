# Plan for 2.2.0, the island makeover
State of 1 January 2027. Base: 2.1.0 = fcbcd2b7, as released. Line: wip/220; a push there starts nothing. Runs are started by the engine lead only.

## In already
* aaca2738: animals asleep on deck in a high sea stay counted, so the ship waits for them. Never compiled, never run.

## Order of merging
Each branch comes only when a reviewer has passed it, and only what was passed. Tried in memory with today's heads: everything merges, one conflict.
1. **large** (180f88a8) first: it brings the Escape rule, by which all others are judged. Designs 097, 142, 084, 076, 073 and others; 144 to 147 when registered.
2. **small** (bc235cda): 040, 046 and others.
3. **medium** (051016aa): new designs 134 to 140, held.
4. **nether** (b37b561b): lava kills in the audit, 148 and 150 new, 121, 122. Conflict with medium in `Layouts.java` only, the list HELD: take both lists together.
5. **temples** (b5e4dd6a): 098, 099 and others.
After every merge, here: audit of the changed designs on 4 seeds, then savecheck against fcbcd2b7, 115755f3 and bf907116. Seen islands changed must be 0, or the merge goes back.

## What comes off HELD
A number leaves HELD with a reviewer's yes for that design, one commit per decision, naming the reviewer.
* Held in 2.1.0: 013, 024, 027, 030, 031, 034, 040, 042, 044, 068, 076, 084, 090, 097, 100, 115, 133, 141, 142, 143, 149.
* Held by the branches besides: 093, 095, 096, 148, 150 (nether), 134 to 140 (medium).
* No yes, no change: what is still held when we freeze stays held, and 2.2.0 goes out without it.

## Before the round
* Audit here: all designs, 32 seeds, and the walk over the islands once, with lava deadly.
* One small run, one or two machines: compile, ground, deck, ships, isles, and the drawing tests of designs taken off HELD. About 60 minutes.
* Open, to be decided: softer blows on ground between 3 and 8 blocks a second (proposal of the ships lead). If yes, it belongs into this small run, with the medium and the large hull in `ground`.

## The one round
| Part | What | Minutes, estimated |
|---|---|---|
| plain | all of `ci/tests.txt`, the 21 drawing tests and the temples left out of 2.1.0 included | 520 |
| pack | from21 (new: a world of 2.1.0), ships, aground, isles, big, nether, temples, loot, world, plain, respawn | 190 |
| client | one picture walk over changed islands, film once | 30 |
| audit, savecheck | here | 0 |
| reserve | repeats of red parts only | 80 |
With the small run about 880 minutes. 2.1.0 took 569 for everything; its plain part took a tenth longer than planned.
To make it cheaper: drawing tests only for designs that changed. That saves up to 150 minutes.
