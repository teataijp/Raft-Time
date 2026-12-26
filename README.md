# Endless Ocean
An ocean of islands, ships you build block by block, and something enormous underneath. Version 2 is made for the modpack **All the Mods 10: Aeronautics** (Minecraft Java 1.21.1, NeoForge).

* New worlds become an ocean by themselves. You start on the beach of Crescent Bay. The pack's ores, caves, biomes and structures are on and under the islands.
* A raft core on the water starts a ship. Everything you add counts by its weight. Four sizes of sails, a rudder, a wheel, an anchor to swing round on, and weapons.
* Holes below the water line let the sea in. A ship that fills up sinks, and stays on the seabed as a wreck with everything in its chests.
* Storms, rogue waves, pirates, an ocean of lava in the Nether, and the Leviathan guarding the temple of the End.

**To play:** [Installation](docs/INSTALL.md). Version 2 needs a new world, replaces Endless Ocean 1.x, and needs Ben's Sharks added to the pack.
**More:** [Commands, ships and controls](docs/COMMANDS.md) · [Balancing](docs/BALANCE.md) · [What was tested](docs/TESTS.md)

## Music

Great Exit (both parts), the four Pirate Battles and Leviathan Fight are composed by Derelictive. Each pirate battle draws one of the four; everybody aboard hears the same. Great Exit builds up while you are on a ship at the spawn island and opens up once you are 30 blocks off its shore. The music follows the game's Jukebox/Note Blocks slider; each piece can be switched off or made quieter under "music" in `config/endlessocean-client.toml`.

## For developers
* Build with `./gradlew build` (Java 21). The jar appears in `build/libs`.
* Art, data and sounds: `python3 tools/gen_assets.py`, `python3 tools/sounds/{ocean,storm,ship,creature}.py`. Editable Blockbench sources are in `art/blockbench`.
* Server tests: `ci/tests.txt`, run by `.github/workflows/atm.yml` on every push to `atm10` and `atm10-*`. Real clients with pictures: `.github/client-run` and `client.yml`.
* Ships are [Sable](https://github.com/ryanhcode/sable) sub-levels (PolyForm Shield 1.0.0). Sable is used unmodified as a separate download and nothing from it is bundled.
* Music: `python3 tools/music.py FOLDER` cuts and joins the composer's WAV files; `./gradlew musicTest` checks the joins sample by sample.
