# Endless Ocean
Nine blocks of wood, one endless ocean, and something enormous underneath it. A cooperative NeoForge mod for Minecraft Java 1.21.1.

* [Installation](docs/INSTALL.md) · [Commands](docs/COMMANDS.md) · [Balancing](docs/BALANCE.md) · [Test matrix and known issues](docs/TESTS.md)
* Build: `./gradlew build` (Java 21). The jar appears in `build/libs`.
* Regenerate art, data and sounds: `python3 tools/gen_assets.py`, `python3 tools/sounds/{ocean,storm,ship,creature}.py`. Editable Blockbench sources are in `art/blockbench`.
* The ship is a [Sable](https://github.com/ryanhcode/sable) sub-level (PolyForm Shield 1.0.0). Sable is used unmodified as a separate download and nothing from it is bundled.
