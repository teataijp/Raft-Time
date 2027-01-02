# Small islands: open points

State of `atm10-small` on 2027-01-01, drawing code as of efb812d6. Newer than 2.1.0 and not in it.

## Reviewed and accepted
- At efb812d6: 004, 034, 041. At bc235cda: 027, 044, 128, 129, 130, 131, 132. At c8dd644c: 013, 031, 040. At a91ef9b5 or c8dd644c: 026, 030, 042, 125, 126, 127.
- 125-132 are registered here without HELD; the engine lead holds them in his branch. His HELD list counts.

## Checks still to run, after the merge of the common base
- The kit changed after the last clean audit of every island (puddles filled, steps in hollows, half beds taken away, no tree on another's crown; new escape rule 180f88a8). Seeds 1-8 and 1001-1008 of every design whose drawing changed.
- Passed since all of that: 004, 034, 041 (1-8, 1001-1008). Passed before the last change only: 027, 028, 040, 046, 001, 002 (1-8, 1001-1008).
- 125-132 passed 64 of 64 at a91ef9b5, before the new escape rule and the tree rule.
- All other designs: last clean audit at 6a1a1a37 or earlier.
- `tools/isles/savecheck.sh 79ee8c3f` has not been run on this state.
- Nothing here was seen in the game itself.

## Known faults, not blocking
- 041: hollows in the snow without a way out, seed 13 (47..57 9..12 -57..-45), 16 (61..67 5..6 -44..-38), 1006 (-64..-51 10..14 9..23), two small ones on seed 8.
- 127 seed 1008: a shaft one wide under water (0 -4..-1 17).
- 132: bee house with a gap beside its door (seeds 2, 5, 1013); the house kit, with the medium lead.
- 026 seed 1008: side chest on a one-block pillar of earth (20 8 -9).
- 126: stair railings on logs that hang beside the step.
- "Bridge ends at a wall" remarks of 027, 030, 034, 042, 126, 130: nobody has looked at them.
- 033 seed 3: narrow strip between quarry wall and hill.
- 031, 035, 045: small ledges; 031 was found harmless.
- Severity 3 in the review list: 019, 023, 024, 036, 042 (notch at the hut), 044 (islet cut at the grid).
