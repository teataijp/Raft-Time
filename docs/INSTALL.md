# Installation
Every player **and** the server need the same files in `mods`.

| File | Version tested | Where |
|---|---|---|
| NeoForge | 21.1.267 (21.1.228 or newer needed) | neoforged.net |
| endlessocean-neoforge-1.21.1-1.1.0.jar | 1.1.0 | this project |
| Sable | 2.0.7 | modrinth.com/mod/sable |
| L_Ender's Cataclysm | 3.33 | supplied |
| Ben's Sharks | 1.2.6 | supplied |
| GeckoLib | 4.9.6 | modrinth.com/mod/geckolib |
| Curios API | 9.6.1 | modrinth.com/mod/curios |
| Lionfish API | 3.1 | modrinth.com/mod/lionfish-api |

**Single player or LAN:** Create New World, World tab, World Type **Endless Ocean**, cheats on.
**Dedicated server:** set `level-type=endlessocean\:endless_ocean` in `server.properties` before the first start, and op the moderator.
Everyone waits on the platform. The moderator runs `/raft start`.

Gameplay settings: `config/endlessocean-common.toml`. Sound volumes and graphics: Mods, Endless Ocean, Config.
If Sodium is installed, Sable requires 0.8.14-beta.3 or newer. Shader packs replace the water pipeline and are not supported; set `renderWaves` to false when using one.
