# Sixty pirate Echoes inside Echo Warrior 0.6.1

Read from the mod's class files. Nothing of its pictures, models, sounds or texts is used; our code only links against it.

## How the mod defines a warrior
| Part | How | Can it be added from outside? |
|---|---|---|
| Hero | `EchoHeroType1211`, an enum of six: id, health, attack, armor, speed, knockback resistance, attack interval, number of skills | Only by a mixin that adds constants. Everything else asks this enum |
| Relic | `EchoRelicItem1211(Properties, hero)`, public constructor. Level, experience, traits, modes, enabled skills lie in the item's custom data | Yes: 60 items of ours |
| Summoner, menu, binding, fuel, gear, accessories, respawn, level, experience | take any `EchoRelicItem1211` and any `EchoWarriorEntity1211` | Yes, unchanged |
| Entity | `EchoWarriorEntity1211` (interface) over `EquippedEchoMob1211` (public, abstract). The six warriors are final | Yes: one class of ours |
| Creating it | `EchoBindingSystem1211.createHero`, a switch over the six | mixin |
| Tuner (server settings per hero) | map of six ids | mixin: ours answer 1.0. No page for ours in its tuner |
| Summoner screen | skill icons in an array of six and a switch that throws | mixin: we draw our own three icons and tooltips there |
| Compass, archaeology | lead to the mod's own dig sites, which hold its own relics | not joined on purpose: ours are found at sea |
| Tutorial book, knowledge pages | fixed pages for its six | not joined; our data is in the relic's tooltip |

## Mixins (package `mixin.echo`, own config, applied only with Echo Warrior 0.6.x)
1. `EchoHeroType1211`: 60 constants added after the six
2. `EchoBindingSystem1211.createHero`
3. `EchoRelicState1211.activeSkillCharges`, `activeSkillMaximumCharges`, `activeSkillChargeProgress`
4. `TunerConfig.value(String, String)`
5. `LegacyGearPlatform.preview` (client)
6. `SummonerRelicIconProperty1211.selectedRelicIcon` (client)
7. `SummonerScreen1211.renderSkills`, `renderSkillTooltip` (client)

Besides these there is `mixin.GazeMixin`, a guard for four of the mod's own people (archer, aztec, legionary, guandao), who otherwise load every chunk between them and each player of the world, every tick. The sixty do not depend on it.

If the mod is missing or another version, none is applied, and no item or entity of the sixty is registered.

## Ours
* `endlessocean:pirate_echo`, one entity type; which of the sixty it is comes from its relic, is synchronised and saved.
* `endlessocean:<id>_relic`, 60 items. The hero's id is `<id>`.
* `assets/endlessocean/echo_models/<id>.json` and textures: the exporter's `model.json`, `texture.png`, `glow.png`, `portrait.png`, `relic.png` as they are.
* One cast file made from `echoes.json`: attributes, role aboard, weapon family. Read without Minecraft classes, because the enum needs it very early.
* Renderer of ours: free quads baked once for each bone, second pass for the glow. No GeckoLib.

## Seam to the skills (`skill.Caster`, `skill.Skills`)
As proposed by the skills writer, and in addition:
* `boolean enabled(int skill)`: the player can switch each of the three skills off in the mod's screen.
* `boolean hit(LivingEntity target, DamageSource source, float amount)`: all damage goes through it. It calls the mod's `strike`, so that weapons, enchantments, accessories, talents and experience count.
* `Skills.cooldown(caster, n)` from 0 (just used) to 1 (ready), for the screen.
* Level: 1 up to the server's `maxLevel`, 100 by default, up to a million by configuration: percentages per level must not run away.  Attack lies in `Attributes.ATTACK_DAMAGE`, already raised by level, gear and accessories.

## Order of work
1. Lucerne Hale complete: relic, call, follow, fight, screen, crew role, picture, run without the mod.
2. The other nine of 51 to 60, then 1 to 50 sheet by sheet, by data only.
3. Loot, creative tab, command, all tests, full pack, pictures of all sixty, cost of twelve on screen.

## People of the settlements (`echo.People`, `echo.Quests`, `client.Persona`, `client.QuestLine`)
* Residents of our settlements stay `minecraft:villager`. `eoPerson` in their persistent data names one of the sixty; the client gets it in the packet `endlessocean:person` and draws the person instead of the villager. Without our mod they are plain villagers again.
* Who lives where: `People.cast(world seed, island id, places)`. Field 7 of a resident anchor may name the person. Nobody twice on an island.
* Residents of older worlds get their person when a player comes near. Name tags, trade, level, wares and memories are kept. Villagers without the tag `endlessocean.resident` are never touched; children are plain.
* The quest is the last line of the list only while a player trades (`mixin.QuestMixin` on `AbstractVillager`: `setTradingPlayer`, `getOffers`, `addAdditionalSaveData`, `notifyTrade`). Done quests lie in `eoQuestDone` of the villager. Without Echo Warrior there is none.
* `data/endlessocean/echoes/quests.json`: `{"<id>": {"item": "minecraft:anvil", "count": 1}}`, made by `tools/echoes/trades.py`. Words: `endlessocean.quest.<id>`.

## Under the brush (`echo.DugEcho`, a global loot modifier)
In the tables `echo_warrior:archaeology/battlefield_common_*` a find that is no relic becomes one of ours with the chance `digShare` x 7.41 %, so that ours are as likely as the mod's own, which are never replaced. The certain relic of a site stays the mod's.
