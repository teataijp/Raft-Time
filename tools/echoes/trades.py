"""What the Echoes ask for when they live in a village. `python3 tools/echoes/trades.py` checks the 60 quests, writes data/endlessocean/echoes/quests.json
and tools/echoes/lang_quests.json and prints the table. A quest: the item that wins this person's Echo, how many, and what they say about it. Only items of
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
 'quennel_ash': ('recovery_compass', 1, 3, 'a compass and echo shards of an ancient city', 'It points to where one went down. I know the place. I would like to see it pointed out.'),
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
 'orson_keel': ('sponge', 3, 3, 'elder guardians, or a room of a monument', 'Nine years below, and what I missed was being dry behind the ears.'),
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
if __name__ == '__main__':
    n = check(); p = os.path.join(ROOT, 'src/main/resources/data/endlessocean/echoes/quests.json'); os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, 'w').write('{\n' + ',\n'.join(f' {json.dumps(k)}: ' + json.dumps({'item': full(QUESTS[k][0]), 'count': QUESTS[k][1]}) for k in n) + '\n}\n')
    json.dump({f'endlessocean.quest.{k}': QUESTS[k][4] for k in n}, open(os.path.join(ROOT, 'tools/echoes/lang_quests.json'), 'w'), indent=1, ensure_ascii=False)
    print('| No. | Person | Item | Count | Effort | From | Line |\n|---|---|---|---|---|---|---|')
    for j, k in enumerate(n, 1): i, c, e, how, line = QUESTS[k]; print(f"| {j} | {n[k]['name']} | {full(i).replace('minecraft:', '')} | {c} | {e} | {how} | {line} |")
    print({e: sum(q[2] == e for q in QUESTS.values()) for e in (1, 2, 3)}, file=sys.stderr)
