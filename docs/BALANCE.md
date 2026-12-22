# Balancing
Reproduce with `python3 tools/simulate_economy.py` (4,000 simulated voyages per row; its travel and search times are assumptions, not recorded play).

```
Brief odds                         to 12 frames: median 176 min, fast 10% 136, slow 10% 230 | distance 44777 | islands 12 wrecks 49
islands 35/50/60                   to 12 frames: median 117 min, fast 10% 95, slow 10% 146 | distance 28688 | islands 8 wrecks 31
islands 45/60/65                   to 12 frames: median 106 min, fast 10% 86, slow 10% 130 | distance 25879 | islands 7 wrecks 28
steeper outer                      to 12 frames: median 100 min, fast 10% 83, slow 10% 121 | distance 24058 | islands 7 wrecks 26
```
**Chosen:** wrecks 0.5 / 15 / 35 / 40 %, islands 2 / 45 / 60 / 65 % at 3,000 / 5,000 / 10,000 / 20,000 blocks. Barrels and chests keep the brief's odds. The brief's table needed about 140 minutes for frames alone.
Version 1.1, by request: 5 to 7 drifting items around the ship (was 15 to 25), Eyes of Ender half as likely in every loot table (pearls and blaze powder unchanged), Blue Sharks twice their size.
Islands: `islandSpacing` is 960, about 2,900 blocks of straight sailing between islands sighted (was about 580). Sightings fall with the square of the spacing, so a literal 5x gap (2150) would mean one island about every 14,600 blocks.
Waves push only while the sea outside stands higher than the side it crosses. Speed builds up at 8% per tick toward 0.5 blocks per tick for rogue waves and at most 0.26 for storm swell, then fades.
Cataclysm's own rules are untouched: 400 health and at most 20 damage per hit, so a 35 HP cannonball counts for 20 against the Leviathan. Its distance limit does not apply to mounted weapons, which would otherwise do nothing beyond 57 blocks.
