# The skills of the pirate Echoes

Written by `tools/echoes/skills.py`; change the data there, not here. 180 skills, 30 building blocks (15 for active skills, 15 for passive ones), 5 skills with a piece of their own. Many skills use two blocks.

## Building blocks
| Block | What it does | Parameters | Look | Sound | Skills | Used by |
|---|---|---|---|---|---|---|
| `wave` active | A front that rolls forward and strikes each enemy once as it passes | length, width, speed | curved sheet of cubes with a bright crest | water, brush | 2 | First Wave, Wet Paint |
| `line` active | A straight strip, all at once or as a cut that follows a moment later | length, width, delay | thin line of light, then the cut | blade, ink, beam | 4 | Mirror Line, Here Be Me, Daybreak, Close the Narrows |
| `cone` active | A fan in front | length, angle | widening rings, splinters or light | horn, lamp, glass | 3 | Lights On, Encore, Shatter and Mend |
| `ring` active | A circle round the Echo or round the target, once or in beats | radius, at, beats, every | ring of cubes running outward | bell, drum, rope, water | 16 | Point of No Return, Second Helping, Both Sides, Both Sides, Dead Reckoning, Full Circle, Opposites Attract, Third Deck Solo, Eleven Knots, Strike, Toll, Spring and Neap, Under Pressure, Curtain Call, Honeyflow, Follow Me Down |
| `shot` active | One aimed shot, with a burst or straight through everybody in line | range, width, burst, pierce | line of aim, flash, trail | gun, water jet | 5 | Five More Minutes, Spring Tide, Cast Off, Fire on My Mark, Over and Out |
| `rain` active | Several strikes, one after another, at one place or at several enemies | range, count, every, spread, burst | things that fall or fly in: mines, planets, gulls, rockets, sandbags, arrows, shots | whistle and impact of its kind | 7 | Happy New Year, Pop the Cork, Conjunction, Return to Sender, Read It Aloud, All Is Well, Drop Everything |
| `chain` active | Jumps from enemy to enemy | range, jumps | forked line of light | crackle | 1 | Falling Pressure |
| `swarm` active | Many small ones that look for enemies by themselves for a while | count, radius, seconds, bites | fish, paper boats, jellyfish of light | paper, soft bell | 3 | Overdue, All Ships, Bloom |
| `dash` active | The Echo crosses the field, or appears behind the target | length, side, hits, through | speed lines and an after-image of cubes | whoosh of its kind | 7 | Point of No Return, Dead Reckoning, After You, Cold Open, Contact!, Photo Finish, Sideways |
| `leap` active | Jumps or swings to the target and lands with a blow | range, high, burst | spiral or lines behind it, ring on landing | whoosh, impact | 3 | Catch the Wind, No Net, High Water Mark |
| `drag` active | Draws enemies along for a moment: to the Echo, or to a far edge | radius, to, distance, seconds | arcs, hooks or drifting light towards the goal | hum, rope | 6 | Both Sides, Opposites Attract, Strike, Follow Me Down, To the Other Side, Close the Narrows |
| `zone` active | A place that stays for a while and acts on whoever is in it; it sails along with a ship | radius, shape, seconds, every | the pattern on the ground: flowers, salt, chessboard, seam, fog, flag | bed that fades out | 8 | Spring Tide, Safe to Taste, Check, Hold the Line, All Is Well, Full Organ, Seal the Hull, To the Other Side |
| `wall` active | A wall of light: stops projectiles, or people too. Never blocks of the world | width, high, seconds, bent, people | coral, planks, two walls of red light | coral or wood | 2 | High Reef, Lay the Keel |
| `rally` active | Heals and strengthens allies at once | radius | rising lights on each ally | warm chord of its kind | 8 | Hold Course, Second Helping, Rewind, Third Deck Solo, Read It Aloud, Honeyflow, Lay the Keel, Seal the Hull |
| `stance` active | A moment of the Echo itself: aiming, guarding, out of reach or untouchable | seconds, kind | gathering cubes | wind-up | 7 | Mirror Line, Five More Minutes, Point of No Return, After You, Drop Everything, Fire on My Mark, Over and Out |
| `gift` passive | Allies near by have a better value of some kind | radius, stats, when | a faint mark at the feet every few seconds | none | 21 | Behind Me, Ear Plugs, Smells Good, Tailwind, Well Read, Old Orders, Three Moves Ahead, Wrap Up Warm, Preserved, Well Belayed, Shortcut, Ebb, By Decree, Smoke, Good Timber, Slipstream, Early, Own Light, Clear Signals, Barometer, Open Channel |
| `trait` passive | The Echo itself has a better value, always or in a certain state | stats, when | none or a shimmer | none | 21 | Man Overboard, Long Reach, Long Hand, Slack Line, Other Half, Other Half, Deep Roots, Sound Check, Thick Skinned, Long Strokes, Legato, Deaf in One Ear, Second Delivery, Broad Strokes, Lance Work, Six Legs, Night Shift, Lamp Post, Up Before the Sun, Comes Back, Long Pole |
| `nth` passive | Every so many hits does something more | every, effect | small burst in its colour | accent | 15 | Two Points, Little Sister, Walking Stick, Long Hand, Count to Three, Undertow, Reel In, Monkey’s Fist, Resonance, Prop Wash, Rhyme, Three Hands, Ballast, Ranging Shot, Pedal Note |
| `touch` passive | Every hit leaves something on the target | effect, chance, stacks | tinted cubes on the target | none | 8 | Slack Line, Dry Out, Long Strokes, Barb, Aftersound, Colour Wheel, Pressure, Hot Work |
| `guard` passive | Blocks, dodges or turns aside an attack | chance, pause, what, answer | flash of a shield or an after-image | block | 6 | Still Water, Lid On, Already Sunk, Thick Glass, Rain or Shine, Refraction |
| `ward` passive | Takes less damage of a kind or in a certain state | percent, of, when | none | none | 6 | Shut the Door, Thick Coat, Copper Shell, Mask Down, No Hurry, Fixed Point |
| `edge` passive | Deals more damage in a certain state | percent, when | brighter hit | none | 10 | No Plan Needed, Worked It Out, Special Delivery, Bifocals, Good Manners, Off the Ground, Clear Night, Rip Cut, Clear Edge, Field Notes |
| `answer` passive | Something happens to whoever hits the Echo, or to the Echo itself | effect, pause | spark, sting or a puff | of its kind | 7 | Rude Awakening, Static, Wedge, Stage Fright, Sixty Thousand, Warning Sign, Toll |
| `kill` passive | Something happens after a kill | effect | a puff in its colour | none | 3 | No Return Address, Wound Up, Applause |
| `build` passive | Grows step by step and is lost again | step, most, by, lost | none | none | 5 | Head of Steam, Growth, Patience, Stamped, Warm Up |
| `mark` passive | Marks an enemy so that everybody aboard strikes it harder | percent, seconds, times | a mark over its head | tick | 4 | Footnote, Marked Out, Keep Time, Triangulate |
| `care` passive | Looks after allies near by every few seconds | radius, every, what | one light rising from the ally | none | 8 | Man Overboard, Follow the Lamp, Spare Parts, Good Neighbour, Washed Ashore, Nine Years, Third Hand, Own Light |
| `rescue` passive | Saves an ally at the last moment | what, pause, radius | line of light between the two | chime | 2 | Not One Sailor, Hold On |
| `legs` passive | Another way to move | what | small trail | none | 6 | Pancake, Off the Ground, Altitude, Six Legs, Light on His Feet, Fair Wind |
| `orbit` passive | Things that circle the Echo: they hurt whoever is close, or catch hits | count, what, radius, back | planets, paper boats, pawns | of its kind | 3 | Formation, In Orbit, Pawns |

**On a hit** any block can carry: damage, push, pull, stun, hold, freeze, slip, lift, slow, burn, bleed, sting, weaker blows, more damage taken, blind, taunt, glow. **On allies:** health, better values for a time, end of harmful effects, extra hearts, mended hull.

## A piece of their own
| Skill | Echo | Why |
|---|---|---|
| Rewind | Mirelle Tock | Rewind needs a memory of the health lost in the last four seconds |
| Crescendo | Evander Locke | Crescendo lets the shots of six seconds hang and sends them all at once |
| Improvise | Merritt Vale | Improvise borrows a passive from another Echo |
| Castling | Selwyn Tarr | Castling changes places with an ally |
| Fire on My Mark | Lucerne Hale | Fire on My Mark also fires the ship's own guns |

Every active skill has a look of its own, put together in the data from 56 shapes and 29 small figures, all made of glowing cubes.

## Rules for all
The level counts up to 100. Bosses cannot be held, stunned, pushed or lifted, and are slowed by half as much. After a hold or stun an enemy is free for twice as long. Skills of allies together give at most 40% attack damage and attack speed, 30% speed and 50% protection; the same skill counts once.

## What cannot be built as written
The texts in the game say what was built.

| Skills | Trouble | Built instead |
|---|---|---|
| all stuns and holds | Twelve Echoes could hold one enemy for ever | After a hold an enemy cannot be held again for twice as long; bosses (over 150 health or tagged as such) are never held, lifted, pulled or pushed, only slowed by half |
| all gifts to allies | Seven gifts of attack speed on one deck would add up to a doubling | Of gifts of the same skill the best one counts; together at most 40 % attack and attack speed, 30 % speed, 50 % less damage |
| all enemies | "All enemies in it" also means sheep, villagers, pets and other people | Enemies are monsters, whoever fights the Echo or its owner, and people and crews only where the rules for PvP and ships allow it |
| Rewind, Lay the Keel, Seal the Hull | Three menders at once make a hull immortal, and holes would close for nothing | They mend worn blocks; a missing block still needs planks. One ship takes at most 200 points in 20 s from skills |
| High Reef, Lay the Keel, Cold Open | Walls without blocks cannot stop a ship or a cannonball | They stop arrows, shots of Echoes and, for Lay the Keel, people and animals, not ship weapons, bosses or friends |
| Fire on My Mark | A ship's cannons do harm hulls | Guns that are loaded, unmanned or manned by the crew and bear on the target fire, by the same rules as ever; at most four at once |
| All Is Well, Lamp Post | A mod cannot light a place without putting blocks there | Enemies glow, allies get night vision, a sun or a lamp of light is drawn; the ground itself stays dark without a shader pack |
| Follow the Lamp, Own Light | Echoes see in the dark anyway | Night vision for players near by |
| Dead Reckoning, Triangulate | The glow through walls is seen by everybody, enemies as well | Left so: it is the game's own outline |
| Read It Aloud | A word only friends can read | Built: the word is sent to friends only; the others see plain fireworks |
| By Decree | All fluids | Water only. Lava keeps its slowness, or crews would wade into it |
| Not One Sailor | Would also undo /kill and the void | Works before a totem is used, never against /kill and the void |
| Castling, Hold On | Moving a player without asking | The change happens only when both spots have room and firm ground; people who fly, ride or steer are left alone |
| Improvise | Some passives cannot be halved (gliding, breathing) | Copies numbers only: gifts, wards, edges and values; of the others it takes nothing |
| Field Notes | Needs a memory over many days | Remembers up to 40 kinds, kept with the Echo |
| Smells Good, Well Read, Preserved, Good Timber | Echoes have no hunger, experience or tools | These help players only |
| Return to Sender, Overdue, Bloom | Twenty gulls, twelve fish and twelve jellyfish as creatures would weigh on the server | They are drawn by the client; the server only counts bites |
| Full Organ | "Enemies' projectiles fall short" for cannons too | Arrows and the like lose half their speed; ship weapons are left alone |
| Drop Everything, leaps and dashes | On a sailing ship the Echo would come down in the sea | All ways, places and falls are counted on the deck when the Echo stands on a ship |

## All skills
| No. | Echo | Skill | Blocks | Sound | Text |
|---|---|---|---|---|---|
| 1 | Brin Tallow | **First Wave** (active) | wave | water | Swings a wave 10 blocks forward: (140% + level × 1%) of attack damage and a strong push. Cooldown: 12s. |
| 1 | Brin Tallow | **No Plan Needed** (passive) | edge |  | The first hit on every new enemy deals 40% more damage. |
| 1 | Brin Tallow | **Man Overboard** (passive) | trait, care |  | Swims twice as fast. Allies within 5 blocks of her cannot drown. |
| 2 | Maelis Quill | **Mirror Line** (active) | stance, line | glass | After 1s of standing still she cuts a line 9 blocks long: (160% + level × 1.2%) of attack damage to all on it. Cooldown: 14s. |
| 2 | Maelis Quill | **Long Reach** (passive) | trait |  | Basic attacks reach 1.5 blocks further. |
| 2 | Maelis Quill | **Still Water** (passive) | guard |  | Dodges one attack each 8s and answers with a cut of 60% attack damage. |
| 3 | Odo Fenwick | **Five More Minutes** (active) | stance, shot | shot | Aims for 2s, then one shot up to 40 blocks: (220% + level × 1.5%) of attack damage. Cooldown: 16s. |
| 3 | Odo Fenwick | **Worked It Out** (passive) | edge |  | After 3s without moving, shots ignore 30% of armor. |
| 3 | Odo Fenwick | **Rude Awakening** (passive) | answer |  | When hit in close combat he hops back 5 blocks. Cooldown: 10s. |
| 4 | Bram Ostrel | **Lights On** (active) | cone | lamp | A cone of light 10 blocks long: taunts all enemies in it for 4s and lowers their attack damage by 20%. Cooldown: 14s. |
| 4 | Bram Ostrel | **Shut the Door** (passive) | ward |  | Takes 35% less damage from the front. |
| 4 | Bram Ostrel | **Behind Me** (passive) | gift |  | Allies within 3 blocks behind him take 20% less projectile damage. |
| 5 | Corvane Sill | **Point of No Return** (active) | stance, ring, dash | blade | Marks a circle of 5 blocks, then crosses it in a blink: (130% + level × 1%) of attack damage to all inside. Cooldown: 13s. |
| 5 | Corvane Sill | **Two Points** (passive) | nth |  | Every third attack hits twice, for 60% damage each. |
| 5 | Corvane Sill | **No Return Address** (passive) | kill |  | Turns invisible for 3s after a kill. Cooldown: 15s. |
| 6 | Nim Saltwhistle | **Happy New Year** (active) | rain | pop | Throws the big mine up to 14 blocks: three bursts of (60% + level × 0.6%) attack damage within 3 blocks, no damage to blocks. Cooldown: 14s. |
| 6 | Nim Saltwhistle | **Little Sister** (passive) | nth |  | Every fourth throw also leaves a small mine that goes off under the next enemy. |
| 6 | Nim Saltwhistle | **Ear Plugs** (passive) | gift |  | She and allies within 6 blocks take 40% less explosion damage. |
| 7 | Ilse Marrow | **Hold Course** (active) | rally | wheel_turn | Allies within 8 blocks gain 20% attack damage and cannot be pushed for (6 + level × 0.04)s. Cooldown: 18s. |
| 7 | Ilse Marrow | **Walking Stick** (passive) | nth |  | Every fourth attack is a shot from the cane up to 12 blocks, with 150% damage. |
| 7 | Ilse Marrow | **Not One Sailor** (passive) | rescue |  | Once a minute an ally within 8 blocks who would fall is left with 1 health, before a totem is used. Does not help against the void. |
| 8 | Tobin Reyl | **Second Helping** (active) | rally, ring | soup | Allies within 6 blocks regain (4 + level × 0.05) health, enemies there burn for 3s. Cooldown: 18s. |
| 8 | Tobin Reyl | **Smells Good** (passive) | gift |  | Friendly players within 6 blocks lose hunger half as fast. |
| 8 | Tobin Reyl | **Lid On** (passive) | guard |  | 25% chance to block an attack from the front completely. |
| 9 | Ivo Galewright | **Falling Pressure** (active) | chain | crackle | Lightning strikes a target within 12 blocks and jumps to 3 more: (110% + level × 1%) of attack damage, each stunned for 1s. Starts no fires. Cooldown: 14s. |
| 9 | Ivo Galewright | **Static** (passive) | answer |  | Enemies that hit him are slowed by 30% for 2s. |
| 9 | Ivo Galewright | **Tailwind** (passive) | gift |  | In rain and storm he and allies within 8 blocks are 10% faster. |
| 10 | Mirelle Tock | **Rewind** (active) | rewind, rally | clock | She and allies within 6 blocks get back 40% of the health lost in the last 4s; a ship she stands on regains (20 + level × 0.3) hull. Skills mend at most 200 hull in 20s for one ship; missing blocks stay missing. Cooldown: 20s. |
| 10 | Mirelle Tock | **Long Hand** (passive) | trait, nth |  | Basic attacks reach 1 block further; every twelfth hits for 250% damage. |
| 10 | Mirelle Tock | **Wound Up** (passive) | kill |  | Each kill makes her attack 5% faster for 10s, up to five times. |
| 11 | Renna Kite | **Catch the Wind** (active) | leap | canvas | Leaps up to 12 blocks and lands with (120% + level × 1%) of attack damage within 3 blocks. No fall damage. Cooldown: 11s. |
| 11 | Renna Kite | **Special Delivery** (passive) | edge |  | Moves 15% faster for 5s after hitting a new enemy. |
| 11 | Renna Kite | **Slack Line** (passive) | trait, touch |  | Basic attacks reach 1.5 blocks further and slow the target by 20% for 2s. |
| 12 | Harlan Deepwell | **Overdue** (active) | swarm | paper | Twelve paper fish circle for 8s: each bites an enemy within 6 blocks for (15% + level × 0.2%) of attack damage. Cooldown: 16s. |
| 12 | Harlan Deepwell | **Footnote** (passive) | mark |  | Enemies he has hit take 10% more damage from allies for 5s. |
| 12 | Harlan Deepwell | **Well Read** (passive) | gift |  | Friendly players within 8 blocks gain 15% more experience. |
| 13 | Tilda Fray | **Both Sides** (active) | ring | punch | A blow for (150% + level × 1%) of attack damage in 3 blocks. With Tam within 12 blocks both strike at once and it deals half as much again. Cooldown: 12s. |
| 13 | Tilda Fray | **Count to Three** (passive) | nth |  | Every third hit cannot be dodged and pushes the target 3 blocks. |
| 13 | Tilda Fray | **Other Half** (passive) | trait |  | With Tam near, both take 10% less damage. |
| 14 | Tam Fray | **Both Sides** (active) | drag, ring | punch | Pulls enemies within 6 blocks 3 blocks closer, then a blow for (130% + level × 1%) of attack damage. Shares his twin’s bonus. Cooldown: 12s. |
| 14 | Tam Fray | **Marked Out** (passive) | mark |  | His first hit on an enemy makes the next hit of any ally on it deal 25% more damage. |
| 14 | Tam Fray | **Other Half** (passive) | trait |  | With Tilda near, both attack 10% faster. |
| 15 | Quennel Ash | **Dead Reckoning** (active) | ring, dash | lamp | Reveals all enemies within 16 blocks for 8s; he glides 8 blocks through them for (100% + level × 1%) of attack damage. Cooldown: 14s. |
| 15 | Quennel Ash | **Already Sunk** (passive) | guard |  | 25% chance that a hit passes through him. |
| 15 | Quennel Ash | **Follow the Lamp** (passive) | care |  | Players of her crew within 8 blocks see in the dark. |
| 16 | Dorrit Vane | **Full Circle** (active) | ring | water | A ring of water 5 blocks wide holds all inside for 3s and deals (100% + level × 1%) of attack damage. Cooldown: 14s. |
| 16 | Dorrit Vane | **Pancake** (passive) | legs |  | Glides over water as fast as over land. |
| 16 | Dorrit Vane | **Undertow** (passive) | nth |  | Every fourth hit pulls the target 2 blocks closer. |
| 17 | Basil Cutwater | **Spring Tide** (active) | shot, zone | jet | A jet up to 14 blocks: (130% + level × 1%) of attack damage and slow by 40% for 4s; the flowers it leaves give allies 1 health a second for 5s. Cooldown: 15s. |
| 17 | Basil Cutwater | **Old Orders** (passive) | gift |  | Allies within 8 blocks attack 8% faster. |
| 17 | Basil Cutwater | **Deep Roots** (passive) | trait |  | Cannot be pushed while standing still. |
| 18 | Caspar Bellweather | **Encore** (active) | cone | horn | A cone 9 blocks long stuns enemies for 1.5s; allies in it gain 20% attack speed for 8s. Cooldown: 18s. |
| 18 | Caspar Bellweather | **Sound Check** (passive) | trait |  | Basic attacks are sound waves with 5 blocks reach. |
| 18 | Caspar Bellweather | **Applause** (passive) | kill |  | Each kill by an ally shortens his cooldown by 1s. |
| 19 | Oriel Pike | **Opposites Attract** (active) | drag, ring | magnet | Pulls enemies within 8 blocks to her, those in metal armor twice as fast, then strikes for (130% + level × 1%) of attack damage. Cooldown: 14s. |
| 19 | Oriel Pike | **Head of Steam** (passive) | build |  | Each hit adds 2% attack speed, up to 20%, until 5s without a hit. |
| 19 | Oriel Pike | **Spare Parts** (passive) | care |  | Repairs worn armor of allies within 6 blocks by 1 point every 5s. |
| 20 | Fennimore Reef | **High Reef** (active) | wall | coral | A half circle of coral 3 blocks high stops arrows and shots of Echoes for 6s and deals (80% + level × 1%) of attack damage as it rises. It leaves no blocks behind. Cooldown: 16s. |
| 20 | Fennimore Reef | **Growth** (passive) | build |  | Gains 1 armor each 10s in a fight, up to 5. |
| 20 | Fennimore Reef | **Good Neighbour** (passive) | care |  | Allies within 4 blocks regain 0.5 health each 3s. |
| 21 | Una Drift | **Pop the Cork** (active) | rain | broadside | A ship of light crosses 14 blocks and fires five shots, each (40% + level × 0.4%) of attack damage within 2 blocks, no damage to blocks. Cooldown: 16s. |
| 21 | Una Drift | **Thick Glass** (passive) | guard |  | 25% chance to block a projectile with the bottle. |
| 21 | Una Drift | **Washed Ashore** (passive) | care |  | Regains 1 health every 2s in water or rain. |
| 22 | Jory Flint | **All Ships** (active) | swarm | paper | Seven boats strike up to three targets within 14 blocks, each (30% + level × 0.3%) of attack damage. Cooldown: 13s. |
| 22 | Jory Flint | **Formation** (passive) | orbit |  | Two boats circle him and stop one projectile each 6s. |
| 22 | Jory Flint | **Three Moves Ahead** (passive) | gift |  | Enemies within 8 blocks of him deal 8% less damage. |
| 23 | Mab Thistledown | **Cast Off** (active) | shot | shot | A shot up to 16 blocks: (170% + level × 1.2%) of attack damage within 2.5 blocks, targets are held for 2s. Cooldown: 14s. |
| 23 | Mab Thistledown | **Bifocals** (passive) | edge |  | Shots deal 25% more damage beyond 10 blocks. |
| 23 | Mab Thistledown | **Wrap Up Warm** (passive) | gift |  | Allies within 6 blocks take 25% less damage from cold and are never slowed by it. |
| 24 | Silvan Rook | **After You** (active) | stance, dash | blade | Blocks everything for 1.5s, then a thrust of (170% + level × 1.2%) attack damage through the target. Cooldown: 12s. |
| 24 | Silvan Rook | **Good Manners** (passive) | edge |  | Against a single enemy he deals 20% more damage. |
| 24 | Silvan Rook | **Rain or Shine** (passive) | guard |  | 30% chance to turn projectiles aside. |
| 25 | Kit Larkspur | **No Net** (active) | leap | reel | Swings to a target up to 14 blocks away: (120% + level × 1%) of attack damage and a push of 4 blocks. Cooldown: 10s. |
| 25 | Kit Larkspur | **Off the Ground** (passive) | legs, edge |  | No fall damage; deals 25% more damage from the air. |
| 25 | Kit Larkspur | **Reel In** (passive) | nth |  | Every fifth hit pulls the target close. |
| 26 | Thea Brine | **Safe to Taste** (active) | zone | crystal | A ring of 6 blocks for 6s: allies in it regain 1 health a second (+ level × 0.01), harmful effects end. Cooldown: 20s. |
| 26 | Thea Brine | **Dry Out** (passive) | touch |  | Her hits make enemies take 15% more damage for 4s. |
| 26 | Thea Brine | **Preserved** (passive) | gift |  | Good effects of potions on friendly players within 6 blocks last 25% longer. |
| 27 | Garrick Bolt | **Third Deck Solo** (active) | ring, rally | drum | Four beats in 4s, each (35% + level × 0.4%) of attack damage within 6 blocks; allies gain 15% speed and attack speed for 8s. Cooldown: 18s. |
| 27 | Garrick Bolt | **Keep Time** (passive) | mark |  | Allies who strike within 1s of him deal 10% more damage. |
| 27 | Garrick Bolt | **Thick Skinned** (passive) | trait |  | Stuns on him last half as long. |
| 28 | Nella Coil | **Eleven Knots** (active) | ring | rope | Binds up to 5 enemies within 7 blocks for (2.5 + level × 0.01)s and deals (90% + level × 1%) of attack damage. Cooldown: 15s. |
| 28 | Nella Coil | **Monkey’s Fist** (passive) | nth |  | Every fourth hit is thrown up to 8 blocks and stuns for 0.5s. |
| 28 | Nella Coil | **Well Belayed** (passive) | gift |  | Allies within 6 blocks cannot be pulled or pushed off a ship. |
| 29 | Cass Orrery | **Conjunction** (active) | rain | star | All planets hit one place within 12 blocks: (190% + level × 1.4%) of attack damage within 3 blocks. Cooldown: 16s. |
| 29 | Cass Orrery | **In Orbit** (passive) | orbit |  | The planets hurt enemies within 2.5 blocks for 25% of attack damage each second. |
| 29 | Cass Orrery | **Clear Night** (passive) | edge |  | At night she deals 15% more damage. |
| 30 | Wilder Moss | **Here Be Me** (active) | line | ink | A line of ink 10 blocks long deals (130% + level × 1%) of attack damage and slows by 50% for 3s. Cooldown: 12s. |
| 30 | Wilder Moss | **Long Strokes** (passive) | trait, touch |  | Basic attacks reach 1.5 blocks further and leave ink: 5% more damage taken, up to four times. |
| 30 | Wilder Moss | **Shortcut** (passive) | gift |  | Allies within 8 blocks walk 8% faster. |
| 31 | Briony Hask | **Cold Open** (active) | dash | ice | Rams 9 blocks forward: (110% + level × 1%) of attack damage, enemies are frozen for 1.5s. The ice melts after 5s and changes no blocks. Cooldown: 13s. |
| 31 | Briony Hask | **Wedge** (passive) | answer |  | Enemies she runs into are pushed aside, 2 blocks to each side. |
| 31 | Briony Hask | **Thick Coat** (passive) | ward |  | Takes 30% less damage from the front while moving. |
| 32 | Evander Locke | **Crescendo** (active) | gather | strings | Each shot of the next 6s hangs a note; then all strike the target, each for (35% + level × 0.4%) of attack damage. Cooldown: 16s. |
| 32 | Evander Locke | **Legato** (passive) | trait |  | Shooting on the move costs no accuracy. |
| 32 | Evander Locke | **Resonance** (passive) | nth |  | Every fourth arrow jumps to a second enemy within 5 blocks. |
| 33 | Posy Grimm | **Strike** (active) | drag, ring | blade | A sweep of 4 blocks pulls all enemies to her and deals (140% + level × 1%) of attack damage. Cooldown: 12s. |
| 33 | Posy Grimm | **Patience** (passive) | build |  | Each second without attacking adds 6% damage to the next hit, up to 60%. |
| 33 | Posy Grimm | **Barb** (passive) | touch |  | 30% chance of bleeding for 4s, (1 + attack × 10%) each second. |
| 34 | Toller Grey | **Toll** (active) | ring | bell | Strikes the ground: (170% + level × 1.2%) of attack damage within 4 blocks and stuns for 1s. Cooldown: 15s. |
| 34 | Toller Grey | **Aftersound** (passive) | touch |  | Each hit echoes 1s later for 25% of its damage. |
| 34 | Toller Grey | **Deaf in One Ear** (passive) | trait |  | Cannot be stunned by sound or explosions. |
| 35 | Juniper Wells | **Contact!** (active) | dash | engine | Flies 10 blocks forward through all in the way: five hits of (35% + level × 0.4%) attack damage. Cooldown: 12s. |
| 35 | Juniper Wells | **Prop Wash** (passive) | nth |  | Every third hit blows projectiles and enemies with up to 40 health away. |
| 35 | Juniper Wells | **Altitude** (passive) | legs |  | Jumps twice as high and glides down. |
| 36 | Finch Arbor | **Return to Sender** (active) | rain | gull | Twenty gulls dive on an area of 4 blocks for 4s, in all (180% + level × 1.4%) of attack damage. Cooldown: 17s. |
| 36 | Finch Arbor | **Second Delivery** (passive) | trait |  | A bolt that misses turns round once. |
| 36 | Finch Arbor | **Stamped** (passive) | build |  | Each hit marks the target; at five marks it takes 60% extra damage. |
| 37 | Calla Reed | **Spring and Neap** (active) | ring | tide | Lifts all enemies within 6 blocks for 2s, then drops them: (120% + level × 1%) of attack damage. Cooldown: 16s. |
| 37 | Calla Reed | **Ebb** (passive) | gift |  | Enemies within 5 blocks are 20% slower. |
| 37 | Calla Reed | **By Decree** (passive) | gift |  | Water never slows her or allies within 8 blocks. |
| 38 | Orson Keel | **Under Pressure** (active) | ring | pressure | Holds one enemy for 2s, then bursts: (150% + level × 1%) of attack damage within 3 blocks. Cooldown: 14s. |
| 38 | Orson Keel | **Copper Shell** (passive) | ward |  | Takes 20% less damage; 40% less under water. |
| 38 | Orson Keel | **Nine Years** (passive) | care |  | Breathes under water, and so do allies within 6 blocks. |
| 39 | Ashby Crane | **Read It Aloud** (active) | rain, rally | firework | Three rockets up to 18 blocks, each (65% + level × 0.6%) of attack damage within 3 blocks, no fire and no damage to blocks. Allies within 18 blocks gain 10% attack damage for 8s. Cooldown: 16s. |
| 39 | Ashby Crane | **Stage Fright** (passive) | answer |  | Turns invisible for 2s when an enemy comes within 3 blocks. Cooldown: 12s. |
| 39 | Ashby Crane | **Rhyme** (passive) | nth |  | Every second hit on the same target deals 20% more. |
| 40 | Merritt Vale | **Curtain Call** (active) | ring | curtain | A spotlight of 4 blocks holds enemies for 2s while the swords strike six times, each (25% + level × 0.3%) of attack damage. Cooldown: 14s. |
| 40 | Merritt Vale | **Improvise** (passive) | copy |  | Copies one passive skill of the nearest allied Echo at half strength, if it is about damage, speed or protection. |
| 40 | Merritt Vale | **Three Hands** (passive) | nth |  | 15% chance that a second sword strikes too. |
| 41 | Selwyn Tarr | **Check** (active) | zone | wood | A board of 7 × 7 blocks for 6s: enemies on it can only walk half as fast and take (30% + level × 0.4%) of attack damage for each square they cross. Cooldown: 16s. |
| 41 | Selwyn Tarr | **Pawns** (passive) | orbit |  | Three pawns of light each take one hit for allies within 6 blocks; they return after 20s. |
| 41 | Selwyn Tarr | **Castling** (passive) | swap |  | Swaps places with an ally below 20% health when an enemy is near and both stand on firm ground. Cooldown: 20s. |
| 42 | Elia Harrow | **Honeyflow** (active) | rally, ring | bees | Allies within 7 blocks regain (5 + level × 0.05) health over 5s; enemies there are slowed by 40%. Cooldown: 20s. |
| 42 | Elia Harrow | **Sixty Thousand** (passive) | answer |  | Bees sting whoever hits her or an ally within 5 blocks, for 20% of her attack damage each second, 3s long. |
| 42 | Elia Harrow | **Smoke** (passive) | gift |  | Enemies within 4 blocks attack 10% slower. |
| 43 | Rusk Calder | **Lay the Keel** (active) | wall, rally | planks | Raises a wall of planks 5 blocks wide for 8s that stops arrows, shots of Echoes and enemies, but no cannonballs; aboard, it mends (40 + level × 0.5) hull instead. Skills mend at most 200 hull in 20s for one ship; missing blocks stay missing. The planks vanish afterwards. Cooldown: 18s. |
| 43 | Rusk Calder | **Rip Cut** (passive) | edge |  | Basic attacks ignore 20% of armor. |
| 43 | Rusk Calder | **Good Timber** (passive) | gift |  | Wooden tools and shields of friendly players within 8 blocks wear half as fast. |
| 44 | Ione Fable | **Wet Paint** (active) | wave | brush | A painted wave 9 blocks long and 5 wide: (130% + level × 1%) of attack damage, and enemies slip for 1.5s. Cooldown: 13s. |
| 44 | Ione Fable | **Colour Wheel** (passive) | touch |  | Hits change colour in turn: burn for 2s, slow for 2s, heal her for 1. |
| 44 | Ione Fable | **Broad Strokes** (passive) | trait |  | Basic attacks sweep 3.5 blocks. |
| 45 | Kellan Wray | **Photo Finish** (active) | dash | jetstart | Dashes 14 blocks through all enemies: (110% + level × 1%) of attack damage. Hitting three or more makes it ready again at once, one time. Cooldown: 11s. |
| 45 | Kellan Wray | **Slipstream** (passive) | gift |  | Allies behind him walk 10% faster. |
| 45 | Kellan Wray | **Warm Up** (passive) | build |  | Each second of running adds 2% speed, up to 20%. |
| 46 | Damaris Holt | **Hold the Line** (active) | zone | flag | The flag stands for 8s: allies within 7 blocks take 20% less damage and cannot be pushed; enemies crossing the line take (90% + level × 1%) of attack damage. Cooldown: 18s. |
| 46 | Damaris Holt | **Lance Work** (passive) | trait |  | Basic attacks reach 1.5 blocks further and hit two enemies in a row. |
| 46 | Damaris Holt | **Early** (passive) | gift |  | Allies within 8 blocks deal 15% more damage in the first 5s of a fight. |
| 47 | Pim Nettle | **Sideways** (active) | dash | steam | Scuttles 10 blocks to the side: six hits of (25% + level × 0.3%) attack damage, and he cannot be hurt meanwhile. Cooldown: 13s. |
| 47 | Pim Nettle | **Six Legs** (passive) | legs, trait |  | Cannot be pushed, slowed or tripped; walks over blocks 2 high. |
| 47 | Pim Nettle | **Third Hand** (passive) | care |  | Repairs while he fights: 1 armor point of an ally each 4s. |
| 48 | Sorrel Knox | **All Is Well** (active) | zone, rain | lamp | A sun hangs in the sky for 8s: enemies within 16 blocks glow for all to see and are blinded for 2s; five arrows of (40% + level × 0.4%) attack damage fall on them. The ground itself stays dark. Cooldown: 16s. |
| 48 | Sorrel Knox | **Night Shift** (passive) | trait |  | At night and in caves shoots 20% faster. |
| 48 | Sorrel Knox | **Lamp Post** (passive) | trait |  | Arrows that miss leave a glow for 20s. It marks the place but does not light the ground. |
| 49 | Hollis Grand | **Drop Everything** (active) | stance, rain | bags | Rises for 2s out of reach; six bags fall on enemies within 5 blocks, each (35% + level × 0.4%) of attack damage and a stun of 0.5s. Cooldown: 15s. |
| 49 | Hollis Grand | **Light on His Feet** (passive) | legs |  | Floats: no fall damage, walks over water slowly. |
| 49 | Hollis Grand | **Ballast** (passive) | nth |  | Every third throw is a big bag: 50% more damage and a push of 3 blocks. |
| 50 | Wren Everly | **Daybreak** (active) | line | choir | A beam 16 blocks long: (180% + level × 1.4%) of attack damage; allies it touches regain 3 health. Cooldown: 18s. |
| 50 | Wren Everly | **Fair Wind** (passive) | legs |  | Glides, and jumps half as high again. |
| 50 | Wren Everly | **Up Before the Sun** (passive) | trait |  | For the first 10s of every fight she attacks 20% faster. |
| 51 | Maris Lanternby | **Follow Me Down** (active) | drag, ring | deep | Her lure draws all enemies within 8 blocks to her for 2.5s, then a cut of (130% + level × 1%) attack damage. Cooldown: 15s. |
| 51 | Maris Lanternby | **Pressure** (passive) | touch |  | Each hit slows the target by 8%, up to 40%, for 4s. |
| 51 | Maris Lanternby | **Own Light** (passive) | gift, care |  | Sees in the dark; enemies in her light take 8% more damage. |
| 52 | Lucerne Hale | **Fire on My Mark** (active) | stance, shot, guns | broadside | A shot up to 18 blocks: (170% + level × 1.3%) of attack damage within 3 blocks, no damage to blocks. Aboard, up to four loaded guns that bear on the target fire along. Cooldown: 16s. |
| 52 | Lucerne Hale | **Ranging Shot** (passive) | nth |  | A second shot at the same target deals 25% more damage. |
| 52 | Lucerne Hale | **Clear Signals** (passive) | gift |  | Allies within 8 blocks attack 6% faster. |
| 53 | Leander Glass | **Shatter and Mend** (active) | cone | glass | Splinters fly through all enemies in a cone of 8 blocks: (150% + level × 1.1%) of attack damage; each one hit gives him 1 absorption heart for 6s. Cooldown: 14s. |
| 53 | Leander Glass | **Clear Edge** (passive) | edge |  | 15% chance to ignore armor completely. |
| 53 | Leander Glass | **Refraction** (passive) | guard |  | Beams and magic shots that hit him are sent back at 40% strength. |
| 54 | Tamsin Gale | **Full Organ** (active) | zone | organ | For 8s allies within 9 blocks move 20% faster and their projectiles fly 30% faster; enemies’ arrows fly half as fast. Ship weapons are not affected. Cooldown: 19s. |
| 54 | Tamsin Gale | **Pedal Note** (passive) | nth |  | Every fourth attack is a gust that pushes 4 blocks. |
| 54 | Tamsin Gale | **Barometer** (passive) | gift |  | Enemies that jump or fly near her are pressed to the ground. |
| 55 | Corin Pell | **High Water Mark** (active) | leap | plunge | Leaps up to 10 blocks high and strikes a place within 12 blocks: (140% + level × 1%) of attack damage within 3 blocks. Cooldown: 11s. |
| 55 | Corin Pell | **Comes Back** (passive) | trait |  | The thrown ring hits on its way out and on its way back, the second time for 60%. |
| 55 | Corin Pell | **Hold On** (passive) | rescue |  | Pulls an ally out of deep water or a fall, once each 20s. |
| 56 | Kestrel Dray | **Over and Out** (active) | stance, shot | radio | After 1.5s one shot up to 40 blocks through all in line: (200% + level × 1.4%) of attack damage. Cooldown: 16s. |
| 56 | Kestrel Dray | **Triangulate** (passive) | mark |  | Enemies hit by any ally glow through walls for 5s, for everybody to see. |
| 56 | Kestrel Dray | **Open Channel** (passive) | gift |  | The cooldown of allies within 10 blocks runs 6% faster. |
| 57 | Nerida Bloom | **Bloom** (active) | swarm | bloom | Twelve jellies drift within 8 blocks for 10s; each stings once for (20% + level × 0.3%) of attack damage and slows by 30% for 2s. Cooldown: 17s. |
| 57 | Nerida Bloom | **Warning Sign** (passive) | answer |  | Whoever hits her in close combat is stung for 15% of her attack damage. |
| 57 | Nerida Bloom | **Field Notes** (passive) | edge |  | Against a kind of enemy that she has beaten before she deals 10% more. She remembers 40 kinds. |
| 58 | Tansy Rivet | **Seal the Hull** (active) | zone, rally | torch | A seam 8 blocks long burns for 5s: enemies on it take (30% + level × 0.4%) of attack damage a second; a ship it crosses regains (50 + level × 0.5) hull. Skills mend at most 200 hull in 20s for one ship; missing blocks stay missing. Sets nothing on fire. Cooldown: 17s. |
| 58 | Tansy Rivet | **Hot Work** (passive) | touch |  | Her hits burn for 2s. |
| 58 | Tansy Rivet | **Mask Down** (passive) | ward |  | Takes 50% less damage from fire and explosions. |
| 59 | Everard Moth | **To the Other Side** (active) | zone, drag | fog | Fog of 7 blocks for 5s: he hooks up to four enemies to its far edge and deals (120% + level × 1%) of attack damage. Cooldown: 16s. |
| 59 | Everard Moth | **Long Pole** (passive) | trait |  | Basic attacks reach 2 blocks further. |
| 59 | Everard Moth | **No Hurry** (passive) | ward |  | In fog, rain or at night he takes 15% less damage. |
| 60 | Octavia Sterne | **Close the Narrows** (active) | drag, line | jaws | Two walls of red light close from 8 blocks to the left and right: (120% + level × 1%) of attack damage; enemies caught are held for 1.5s. Cooldown: 16s. |
| 60 | Octavia Sterne | **Toll** (passive) | answer |  | Whoever attacks an ally within 5 blocks takes 25% of that damage back. |
| 60 | Octavia Sterne | **Fixed Point** (passive) | ward |  | Takes 25% less damage while standing still. |
