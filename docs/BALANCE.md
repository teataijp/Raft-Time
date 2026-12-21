# Balancing
Reproduce with `python3 tools/simulate_economy.py` (4,000 simulated voyages per row; its travel and search times are assumptions, not recorded play).

```
Brief odds                         to 12 frames: median 140 min, fast 10% 114, slow 10% 173 | distance 23451 | islands 30 wrecks 30
islands 35/50/60                   to 12 frames: median 100 min, fast 10% 84, slow 10% 117 | distance 16089 | islands 21 wrecks 20
islands 45/60/65                   to 12 frames: median 91 min, fast 10% 77, slow 10% 107 | distance 14420 | islands 19 wrecks 18
steeper outer                      to 12 frames: median 89 min, fast 10% 76, slow 10% 104 | distance 14268 | islands 18 wrecks 18
```
**Chosen:** wrecks 0.5 / 15 / 35 / 40 %, islands 2 / 45 / 60 / 65 % at 3,000 / 5,000 / 10,000 / 20,000 blocks. Barrels and chests keep the brief's odds. The brief's table needed about 140 minutes for frames alone.
Changes from suggested values, all in the config: island cells are 430 blocks, which gives about 580 blocks between islands sighted on a straight route.
Cataclysm's own rules are untouched: 400 health and at most 20 damage per hit, so a 35 HP cannonball counts for 20 against the Leviathan. Its distance limit does not apply to mounted weapons, which would otherwise do nothing beyond 57 blocks.
