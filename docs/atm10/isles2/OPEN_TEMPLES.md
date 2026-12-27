# Temples lead: open points when island work was paused

Last commit with CI results: fd47b351. The five designs below were also checked at 54ebcb3f / ce26a3a4.

## Ready, still in HELD (the engine lead takes them off)
098, 099, 100, 115, 116: audit 32/32 on seeds 1-32 and 1001-1032. Slowest build 7.8 s. Game tests: 098-100 with 38 checks each, 115 and 116 with 35 each, 0 failed.

## To repair
- 100, severity 2: post and roof end of the roofed bridge are drawn into the house at its foot (seed 2 at 15 5 222, seed 3 at 24 5 239, seed 1001 at 231 6 45). Reserve the foot with its eaves before settle().
- 100, severity 3: bare stone plate, 7 by 9, in the lawn (seed 1 at 218 5 29).
- 098, severity 2: open hole in two flat roofs. It is the open court of the kit's plan "home court"; the kit lead decides.
- 142 canal_row (large lead, HELD): 25/32 and 25/32, mostly potted ferns on bottom slabs.

## 149 The Great Meander: a draft, keep it in HELD
Audit 32/32 on both ranges, game test 38 checks, 0 failed. Not reviewed by D. Open:
- slowest build 9.0 s, the limit is 8;
- light calcite blocks scattered over dark walls (seed 1001 at -126 5 326, seed 1002 at 309 7 192, seed 1003 at -144 11 243);
- picture sheet not made; only seed 1 was looked at closely, seeds 2, 3 and 18 as maps.

## Changed shared files, not run on all designs from this branch
build/: Escape, Flow, Lamps, Check, LargeKit. design2/: Masonry, Feet, Settlement (`around`).
All but Escape are meant to change speed only; compared with the old code on 5 to 28 islands each, identical. Settlement.around is used by 149 alone.
Escape does change islands: ladders where no bank or rubble works, up to four rounds.

## Repaired, waiting for a second look by D
101 wall beside the channel (8c85b3d8), 108 trench beside the path (423b5a71), 098/100 single light blocks (1f9b9fe5).
