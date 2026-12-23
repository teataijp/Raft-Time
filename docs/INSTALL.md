# Installation
Every player **and** the server need the same files in `mods`.

| File | Version tested | Where |
|---|---|---|
| NeoForge | 21.1.267 (21.1.228 or newer needed) | neoforged.net |
| endlessocean-neoforge-1.21.1-1.4.0.jar | 1.4.0 | this project |
| Sable | 2.0.7 | modrinth.com/mod/sable |
| L_Ender's Cataclysm | 3.33 | supplied |
| Ben's Sharks | 1.2.6 | supplied |
| GeckoLib | 4.9.6 | modrinth.com/mod/geckolib |
| Curios API | 9.6.1 | modrinth.com/mod/curios |
| Lionfish API | 3.1 | modrinth.com/mod/lionfish-api |

**Single player or LAN:** Create New World, World tab, World Type **Endless Ocean**, cheats on.
**Dedicated server:** set `level-type=endlessocean\:endless_ocean` in `server.properties` before the first start, and op the moderator.
Everyone waits on the platform. The moderator runs `/raft start`.

**Updating from 1.0.0 or 1.1.0:** replace the old jar on the server and for every player at the same time; versions cannot be mixed. Existing worlds keep their run, ship and inventories.
Settings renamed since then start at their new defaults: sail speeds and `impactDamageSpeed` in 1.2, `floatingItemsMin`, `floatingItemsMax` and `islandSpacing` in 1.1.
Island spacing changed after 1.0.0. To keep islands whole at the edge of the explored area in a world made with 1.0.0, set `islandSpacing` to 430 (or your old `islandCell` value) before opening it.

Gameplay settings: `config/endlessocean-common.toml`. The server's file decides, except `boatSpeed` and `rudderDegrees`, which each player's own file sets. Lists need decimal points (`45.0`, not `45`).
Sound volumes and graphics: Mods, Endless Ocean, Config. The ship no longer creaks; the "Ship damage" volume covers crashes and hits.
If Sodium is installed, Sable requires 0.8.14-beta.3 or newer. Shader packs replace the water pipeline and are not supported; set `renderWaves` to false when using one.
