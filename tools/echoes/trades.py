"""What the Echoes ask for when they live in a village. `python3 tools/echoes/trades.py` checks the 60 quests, writes data/endlessocean/echoes/quests.json
and market.json with their texts and prints the table of quests, or with the word "market" that of the market traders. A quest: the item that wins this person's Echo, how many, and what they say about it. Only items of
the game itself or of our own mod, no item twice, never more than one stack, no components: any goat horn, any filled map, any signed book will do.
effort: 1 at home, 2 a search or a small farm, 3 a journey."""
import json, os, sys
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'); E = 'endlessocean:'
# echo: item, count, effort, how to come by it, the line
QUESTS = {
 'brin_tallow': ('turtle_helmet', 1, 2, 'five scutes of young turtles', 'For the ones who go under before I get there.'),
 'maelis_quill': ('chiseled_bookshelf', 4, 1, 'planks and slabs', 'My cabin has room for four more shelves. It has no room for noise.'),
 'odo_fenwick': ('phantom_membrane', 6, 2, 'phantoms, after nights without sleep', 'They only come to people who never sleep. I would like to know how that feels.'),
 'bram_ostrel': ('sea_lantern', 8, 3, 'ocean monument, or prismarine from guardians', 'Eight of them, and no gull has to fly home in the dark again.'),
 'corvane_sill': ('glow_ink_sac', 12, 2, 'glow squid in dark water', 'A note ought to be legible at midnight. You need not say who brought it.'),
 'nim_saltwhistle': ('tnt', 16, 2, 'gunpowder and sand', 'Sixteen! I already have the names. The last one is called Gerald.'),
 'ilse_marrow': ('name_tag', 3, 2, 'chests, fishing, librarians', 'Three ships, three names. I want them written on something that floats.'),
 'tobin_reyl': ('rabbit_stew', 1, 1, 'rabbit, carrot, potato, mushroom, bowl', 'All these years I have cooked for others. Today you cook for me.'),
 'ivo_galewright': ('lightning_rod', 8, 1, 'copper', 'The palace had none, for fear of inviting the weather in. I should like to invite it.'),
 'mirelle_tock': ('clock', 11, 2, 'gold and redstone', 'Eleven clocks, please. One of them is bound to agree with me.'),
 'renna_kite': ('slime_ball', 16, 2, 'slimes', 'For my next landing. Do not ask about the last one.'),
 'harlan_deepwell': ('lectern', 3, 1, 'bookshelves and slabs', 'Three went down with the reading room. The borrower knows who he is.'),
 'tilda_fray': ('armadillo_scute', 6, 2, 'armadillos of the savanna', 'Three to pad my fist, three for Tam. He will say he did not need them.'),
 'tam_fray': ('target', 3, 1, 'hay and redstone', 'The plan has three steps, and at every step my sister must have something to hit.'),
 'quennel_ash': ('soul_lantern', 2, 1, 'soul sand or soul soil, iron', 'Some are still walking home along the bottom. One light for this end of the way, one for the other.'),
 'dorrit_vane': ('saddle', 1, 2, 'chests, fishing, leatherworkers', 'Pancake threw the last one. We are both a little sorry about it.'),
 'basil_cutwater': ('torchflower', 1, 3, 'seeds that a sniffer digs up', 'Forty battles won, and this is the one flower that has beaten me.'),
 'caspar_bellweather': ('goat_horn', 1, 3, 'a goat that rams something hard', 'They tell me a goat can hold a note longer than I can. Bring me the evidence.'),
 'oriel_pike': ('sticky_piston', 8, 1, 'iron, redstone and slime', 'The engine on my back is lonely. I am building it a cousin.'),
 'fennimore_reef': ('brain_coral_block', 4, 3, 'warm sea, with silk touch', 'The neighbours are having children. They will need somewhere to live.'),
 'una_drift': ('heart_of_the_sea', 1, 3, 'buried treasure', 'I woke on a beach with nothing but a bottle. I believe I dropped this on the way.'),
 'jory_flint': ('filled_map', 1, 1, 'paper and a compass, then a walk', 'A chart with something on it. Any sea will do, I am only going to fold it.'),
 'mab_thistledown': ('pink_wool', 32, 1, 'sheep and pink dye', 'The next crew is a large one, dear, and it gets so cold down there.'),
 'silvan_rook': ('cake', 1, 1, 'milk, sugar, egg, wheat', 'One does not take over a ship empty-handed.'),
 'kit_larkspur': ('lead', 6, 2, 'string and slime', 'Six good lines. If it holds a horse, it holds me.'),
 'thea_brine': ('ghast_tear', 4, 3, 'ghasts of the nether', 'I hold the patent on tears. These four may prove me wrong, so I had better keep them.'),
 'garrick_bolt': ('note_block', 12, 1, 'planks and redstone', 'Put one on stone and it is a drum. Put twelve on stone and it is Tuesday!'),
 'nella_coil': (E + 'rope', 32, 1, 'our own rope', 'Thirty-two lengths. I shall know if one is short, and so will the knot.'),
 'cass_orrery': ('spyglass', 1, 2, 'amethyst and copper', 'My old one stops at four million. Quickly, please, I am holding the number.'),
 'wilder_moss': ('compass', 5, 1, 'iron and redstone', 'Four have led me here so far. Perhaps the fifth one knows the way out.'),
 'briony_hask': ('blue_ice', 8, 3, 'icebergs, or a great deal of ice', 'Lovely weather, is it not? Eight blocks, properly blue. I miss home.'),
 'evander_locke': ('music_disc_strad', 1, 3, 'a creeper shot by a skeleton', 'We played that one while the water came in. I never heard how it ends.'),
 'posy_grimm': ('tropical_fish_bucket', 1, 2, 'a bucket in a warm sea', 'That will not be him. Bring it alive anyway. It may have seen something.'),
 'toller_grey': ('bell', 1, 2, 'villages, or an armourer', 'Bring me one that somebody else has cast. Stand on my good side while I say what is wrong with it.'),
 'juniper_wells': ('firework_rocket', 32, 2, 'paper and gunpowder', 'I have kept the propeller. What I need now is something to push it.'),
 'finch_arbor': ('honeycomb', 16, 2, 'bee nests and shears', 'Sealing wax. No seal, no letter, and no letter is ever late with me.'),
 'calla_reed': ('prismarine_crystals', 16, 3, 'guardians and sea lanterns', 'Both oceans have paid their taxes. The moon has not. You may pay on its behalf.'),
 'orson_keel': ('sponge', 1, 3, 'elder guardians, or a room of a monument', 'Nine years below, and what I missed was being dry behind the ears.'),
 'ashby_crane': ('firework_star', 6, 2, 'gunpowder and dye', 'Six stars, any colour. Please do not ask me to read you what they are for.'),
 'merritt_vale': ('armor_stand', 4, 1, 'sticks and a smooth stone slab', 'A front row that never coughs. I know their lines as well, they have none.'),
 'selwyn_tarr': ('chiseled_quartz_block', 16, 2, 'quartz of the nether', 'I need white pieces. The sea has had all the black ones for years.'),
 'elia_harrow': ('flowering_azalea', 8, 2, 'lush caves, or azalea leaves', 'The third hive finds the roses beneath it. I gave my word that I would ask.'),
 'rusk_calder': ('mangrove_log', 32, 2, 'mangrove swamp', 'For ship forty-one. I want a wood that is used to standing in water.'),
 'ione_fable': ('axolotl_bucket', 1, 3, 'a bucket in a lush cave', 'They all bring me blue. I hear there is a pink that swims, and I must see it move.'),
 'kellan_wray': ('golden_carrot', 16, 1, 'gold nuggets and carrots', 'The horse that beat me ate these. By a nose! And what a nose.'),
 'damaris_holt': ('green_banner', 2, 1, 'green wool and a stick', 'Two flags, plain green. The silver sea I put on myself, it is my country.'),
 'pim_nettle': ('cobweb', 8, 2, 'mineshafts, with shears', 'Associates with eight legs make this without any training. Eight samples, please!'),
 'sorrel_knox': ('ochre_froglight', 4, 3, 'a temperate frog and small magma cubes', 'A lamp that burns without oil, and they say it comes out of a frog. All is well, then.'),
 'hollis_grand': ('bread', 32, 1, 'wheat', 'I only went out for bread. If I come home now, it had better be a lot of bread.'),
 'wren_everly': ('sunflower', 16, 2, 'sunflower plains', 'They turn to the sun once it is up. I get it up. I should like to compare notes.'),
 'maris_lanternby': ('nautilus_shell', 4, 2, 'the drowned, fishing, wandering traders', 'Those at the bottom write back on shells. I am four letters behind.'),
 'lucerne_hale': (E + 'cannonball', 32, 1, 'our own cannon balls', 'Thirty-two. Round. Now.'),
 'leander_glass': ('tinted_glass', 8, 2, 'amethyst and glass', 'Eight panes, without a scratch. I shall hold them to the light. That is the joke.'),
 'tamsin_gale': ('breeze_rod', 4, 3, 'breezes in a trial chamber', 'The sky has asked for something in a higher register. Four pipes ought to reach it.'),
 'corin_pell': ('magma_block', 16, 2, 'the nether or the sea floor', 'I jump, the water drags its feet. Lay these below and it pulls. Half the credit is yours.'),
 'kestrel_dray': ('echo_shard', 2, 3, 'an ancient city', 'There is a voice in them that I do not know. That has never happened before. Over.'),
 'nerida_bloom': ('tadpole_bucket', 1, 2, 'frogs of a swamp and a bucket', 'For labelling. Do hurry, by Thursday the label will be wrong.'),
 'tansy_rivet': ('netherite_scrap', 2, 3, 'ancient debris of the nether', 'Enough for one seam. The sea can try to read that one as long as it likes.'),
 'everard_moth': ('written_book', 1, 1, 'a book and quill, signed', 'No fare. Write me a story and put your name to it. Short will do, it is a short crossing.'),
 'octavia_sterne': ('chain', 24, 1, 'iron', 'To close the strait at night. Say please when you hand them over, and I will say thank you.'),
}
SINGLE = {'turtle_helmet', 'rabbit_stew', 'saddle', 'goat_horn', 'cake', 'spyglass', 'music_disc_strad', 'tropical_fish_bucket', 'axolotl_bucket', 'tadpole_bucket'}; SIXTEEN = {'armor_stand', 'green_banner', 'written_book'}
def full(i): return i if ':' in i else 'minecraft:' + i
def check():
    names = json.load(open(os.path.join(ROOT, 'tools/echoes/names.json'))); assert set(QUESTS) == set(names), set(QUESTS) ^ set(names); items = [q[0] for q in QUESTS.values()]; assert len(set(items)) == 60, [i for i in items if items.count(i) > 1]
    assert len({q[4] for q in QUESTS.values()}) == 60
    for k, (i, n, e, how, line) in QUESTS.items(): assert 1 <= n <= (1 if i in SINGLE else 16 if i in SIXTEEN else 64) and e in (1, 2, 3) and how and line[-1] in '.?!' and len(line) <= 110, (k, len(line))
    return names

# ---------------------------------------------------------------- the market island
# title: (job of the game, whose work block they use; name over the head; wares). A ware is (pay, get, stock): pay is one or two of (item, count), get is
# (item, count, what is special about it). stock is how often it can be bought before they restock. Prices never move. Masters from the first day, strong
# wares, never endless. No legendary things, no Tidal Hearts, nothing from the trials, and no enchantment above what the game allows.
e = lambda n: ('emerald', n); d = lambda n: ('diamond', n); c = lambda n: (E + 'gold_coin', n)
def book(price, stock=3, **k): return ([e(price), ('book', 1)], ('enchanted_book', 1, dict(ench=k)), stock)
def gear(pay, item, stock=2, **k): return (pay, (item, 1, dict(ench=k)), stock)
def ware(pay, item, n=1, stock=8, **k): return (pay, (item, n, k), stock)
def paper(kind, price): return ([c(price)], (E + 'upgrade_' + kind, 1, {}), 6)
COINS = ([('gold_ingot', 22)], (E + 'gold_coin', 1, {}), 16)          # dearer than making one oneself (17 ingots), but no work
MARKET = {
 'grand_librarian': ('librarian', 'Grand Librarian', [book(38, mending=1), book(24, unbreaking=3), book(34, efficiency=5), book(36, fortune=3), book(30, silk_touch=1), ware([e(12)], 'experience_bottle', 8)]),
 'book_captain': ('librarian', 'Keeper of Battle Books', [book(34, sharpness=5), book(32, protection=4), book(34, power=5), book(30, looting=3), book(26, feather_falling=4), book(28, infinity=1)]),
 'sea_scribe': ('cartographer', 'Scribe of the Deep', [book(24, respiration=3), book(24, depth_strider=3), book(18, aqua_affinity=1), book(28, riptide=3), book(26, loyalty=3), book(28, impaling=5)]),
 'master_swordsmith': ('weaponsmith', 'Master Swordsmith', [gear([e(40), d(3)], 'diamond_sword', sharpness=5, unbreaking=3, looting=3), gear([e(40), d(4)], 'diamond_axe', sharpness=5, efficiency=5, unbreaking=3), gear([e(44), d(6)], 'trident', 1, loyalty=3, channeling=1, unbreaking=3), gear([e(64), d(20)], 'netherite_sword', 1, sharpness=5, unbreaking=3, sweeping_edge=3)]),
 'master_armourer': ('armorer', 'Master Armourer', [gear([e(34), d(5)], 'diamond_helmet', protection=4, unbreaking=3, respiration=3), gear([e(42), d(8)], 'diamond_chestplate', protection=4, unbreaking=3), gear([e(40), d(7)], 'diamond_leggings', protection=4, unbreaking=3), gear([e(34), d(4)], 'diamond_boots', protection=4, unbreaking=3, feather_falling=4), gear([e(64), d(24)], 'netherite_chestplate', 1, protection=4, unbreaking=3)]),
 'master_toolmaker': ('toolsmith', 'Master Toolmaker', [gear([e(42), d(3)], 'diamond_pickaxe', efficiency=5, unbreaking=3, fortune=3), gear([e(40), d(3)], 'diamond_pickaxe', efficiency=5, unbreaking=3, silk_touch=1), gear([e(32), d(1)], 'diamond_shovel', efficiency=5, unbreaking=3), gear([e(64), d(20)], 'netherite_pickaxe', 1, efficiency=5, unbreaking=3), ware([e(16)], E + 'repair_hammer', stock=4)]),
 'master_bowyer': ('fletcher', 'Master Bowyer', [gear([e(38)], 'bow', power=5, unbreaking=3, punch=2), gear([e(36)], 'crossbow', quick_charge=3, piercing=4, unbreaking=3), ware([e(6)], 'spectral_arrow', 16), ware([e(8)], 'firework_rocket', 16, 12, flight=3)]),
 'netherite_factor': ('armorer', 'Netherite Factor', [ware([e(26)], 'netherite_scrap', stock=4), ware([e(64), d(10)], 'netherite_ingot', stock=2), ware([e(48), d(8)], 'netherite_upgrade_smithing_template', stock=1), ware([e(30), d(2)], 'ancient_debris', stock=3)]),
 'apothecary': ('cleric', 'Apothecary', [ware([e(14)], 'golden_apple', 2), ware([e(9)], 'potion', potion='strong_healing'), ware([e(10)], 'potion', potion='long_fire_resistance'), ware([e(12)], 'potion', potion='strong_strength'), ware([e(10)], 'potion', potion='long_water_breathing'), ware([e(10)], 'potion', potion='long_slow_falling')]),
 'far_trader': ('cartographer', 'Trader from Afar', [ware([e(22), d(1)], 'shulker_shell', stock=6), ware([e(9)], 'ender_pearl', 4), ware([e(12)], 'blaze_rod', 4), ware([e(16)], 'nautilus_shell', 2, 4), ware([e(20)], 'breeze_rod', 2, 4)]),
 'powder_master': ('weaponsmith', 'Master of Powder', [ware([e(8)], E + 'cannonball', 16, 12), ware([e(14)], E + 'explosive_round', 8), ware([e(12)], E + 'incendiary_round', 8), ware([e(10)], E + 'scatter_round', 8), ware([e(14)], E + 'reinforced_harpoon', 8), ware([e(36)], E + 'cannon', stock=2)]),
 'sail_loft': ('shepherd', 'Keeper of the Sail Loft', [ware([e(26)], E + 'large_sail', stock=4), ware([e(44)], E + 'grand_sail', stock=2), ware([e(6)], E + 'rope', 16, 12), ware([e(10)], E + 'reinforced_foundation', 8), ware([e(18)], E + 'anchor', stock=2)]),
 'hook_maker': ('fisherman', 'Maker of Hooks and Nets', [ware([e(30), d(3)], E + 'diamond_hook', stock=2), ware([e(16)], E + 'collection_net', stock=4), gear([e(32)], 'fishing_rod', luck_of_the_sea=3, lure=3, unbreaking=3), ware([e(12)], 'name_tag', 1, 4), ware([e(8)], 'lead', 4)]),
 'victualler': ('butcher', 'Victualler', [ware([e(8)], 'golden_carrot', 16), ware([e(6)], 'cooked_beef', 16, 12), ware([e(7)], 'pumpkin_pie', 16), ware([e(10)], 'honey_bottle', 8), ware([e(12)], 'saddle', stock=2)]),
 'coin_speed': ('librarian', 'Coin Trader of the Winds', [paper('speed', 5), COINS, ware([c(3)], E + 'grand_sail', stock=4), ware([c(1)], 'firework_rocket', 32, flight=3)]),
 'coin_guns': ('weaponsmith', 'Coin Trader of the Guns', [paper('cannon_damage', 4), COINS, ware([c(2)], E + 'explosive_round', 16), ware([c(4)], E + 'cannon', stock=4)]),
 'coin_hull': ('mason', 'Coin Trader of the Yards', [paper('hull', 4), COINS, ware([c(1)], E + 'reinforced_foundation', 16), ware([c(2)], E + 'repair_hammer', stock=4)]),
 'coin_crew': ('armorer', 'Coin Trader of the Crews', [paper('crew', 4), COINS, ware([c(2)], 'golden_apple', 4), ware([c(3)], 'shulker_shell', 2, 4)]),
}
PAPERS = ['speed', 'cannon_damage', 'hull', 'crew']; TRAVELLING = [([c(q)], (E + 'upgrade_' + k, 1, {}), 2) for k, q in zip(PAPERS, (6, 5, 5, 5))]
TOP = dict(mending=1, unbreaking=3, efficiency=5, fortune=3, silk_touch=1, sharpness=5, protection=4, power=5, looting=3, feather_falling=4, infinity=1, respiration=3, depth_strider=3, aqua_affinity=1, riptide=3, loyalty=3, impaling=5, channeling=1, sweeping_edge=3, quick_charge=3, piercing=4, punch=2, luck_of_the_sea=3, lure=3)
NEVER = [E + 'tidal_heart', E + 'netherite_hull', 'elytra', 'enchanted_golden_apple', 'mace', 'heavy_core', 'dragon_egg', 'nether_star']
def coin(t): return t.startswith('coin_')
def market_check():
    assert 14 <= len(MARKET) <= 18 and sum(map(coin, MARKET)) == 4
    for t, (job, name, wares) in MARKET.items():
        assert 3 <= len(wares) <= 7, t; assert any(E + 'upgrade_' in g[0] for _, g, _ in wares) == coin(t), t
        for pay, (item, n, k), stock in wares:
            assert 1 <= len(pay) <= 2 and all(1 <= x[1] <= 64 for x in pay) and 1 <= stock <= 16 and 1 <= n <= 64 and item not in NEVER and not item.endswith('_relic'), (t, item)
            assert all(TOP[x] >= y for x, y in k.get('ench', {}).items()), (t, item)
def cell(x): return {'item': full(x[0]), 'count': x[1]}
def offer(w): pay, (item, n, k), stock = w; return {'pay': [cell(x) for x in pay], 'get': dict(cell((item, n)), **k), 'stock': stock}
def market(): return {'traders': {t: {'job': job, 'role': 'coin' if coin(t) else 'high', 'wares': [offer(w) for w in wares]} for t, (job, _, wares) in MARKET.items()}, 'travelling': [offer(w) for w in TRAVELLING]}
def market_table():
    say = lambda i: i.replace(E, '').replace('minecraft:', '').replace('_', ' '); o = ['| Trader | Works as | Sells (price, stock) |', '|---|---|---|']
    for t, (job, name, wares) in MARKET.items(): o.append(f"| {name} (`{t}`) | {job} | " + '; '.join(f"{n} {say(i)}{' ' + ', '.join(x.replace('_', ' ') + ' ' + str(y) for x, y in k['ench'].items()) if 'ench' in k else ''}{' ' + say(k['potion']) if 'potion' in k else ''} for " + ' + '.join(f'{q} {say(x)}' for x, q in pay) + f' (x{stock})' for pay, (i, n, k), stock in wares) + ' |')
    return '\n'.join(o)
if __name__ == '__main__':
    n = check(); market_check(); p = os.path.join(ROOT, 'src/main/resources/data/endlessocean/echoes/quests.json'); os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, 'w').write('{\n' + ',\n'.join(f' {json.dumps(k)}: ' + json.dumps({'item': full(QUESTS[k][0]), 'count': QUESTS[k][1]}) for k in n) + '\n}\n')
    json.dump({f'endlessocean.quest.{k}': QUESTS[k][4] for k in n}, open(os.path.join(ROOT, 'tools/echoes/lang_quests.json'), 'w'), indent=1, ensure_ascii=False)
    open(os.path.join(os.path.dirname(p), 'market.json'), 'w').write(json.dumps(market(), indent=1) + '\n')
    json.dump({**{f'resident.endlessocean.{t}': v[1] for t, v in MARKET.items()}, 'endlessocean.trader.travelling': 'Travelling Coin Trader'}, open(os.path.join(ROOT, 'tools/echoes/lang_market.json'), 'w'), indent=1, ensure_ascii=False)
    if 'market' in sys.argv: print(market_table()); sys.exit()
    print('| No. | Person | Item | Count | Effort | From | Line |\n|---|---|---|---|---|---|---|')
    for j, k in enumerate(n, 1): i, c, e, how, line = QUESTS[k]; print(f"| {j} | {n[k]['name']} | {full(i).replace('minecraft:', '')} | {c} | {e} | {how} | {line} |")
    print({e: sum(q[2] == e for q in QUESTS.values()) for e in (1, 2, 3)}, file=sys.stderr)
