"""The 180 skills of the 60 pirate Echoes, as data on some thirty building blocks. `python3 tools/echoes/skills.py` writes
the file the game reads (data/endlessocean/echo_skills.json) and the table docs/atm10/echoes/SKILLS.md; both sides and the test
use nothing else. Damage is (percent of the attack value, percent more per level); times are seconds; lengths are blocks."""
import json, os, re, sys, collections
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')

# block: what it does, its parameters, how it looks in general, how it sounds in general
BLOCKS = collections.OrderedDict([
 # ---- active: how an effect gets to where it acts
 ('wave',  ('a', 'A front that rolls forward and strikes each enemy once as it passes', 'length width speed', 'curved sheet of cubes with a bright crest', 'water, brush')),
 ('line',  ('a', 'A straight strip, all at once or as a cut that follows a moment later', 'length width delay', 'thin line of light, then the cut', 'blade, ink, beam')),
 ('cone',  ('a', 'A fan in front', 'length angle', 'widening rings, splinters or light', 'horn, lamp, glass')),
 ('ring',  ('a', 'A circle round the Echo or round the target, once or in beats', 'radius at beats every', 'ring of cubes running outward', 'bell, drum, rope, water')),
 ('shot',  ('a', 'One aimed shot, with a burst or straight through everybody in line', 'range width burst pierce', 'line of aim, flash, trail', 'gun, water jet')),
 ('rain',  ('a', 'Several strikes, one after another, at one place or at several enemies', 'range count every spread burst', 'things that fall or fly in: mines, planets, gulls, rockets, sandbags, arrows, shots', 'whistle and impact of its kind')),
 ('chain', ('a', 'Jumps from enemy to enemy', 'range jumps', 'forked line of light', 'crackle')),
 ('swarm', ('a', 'Many small ones that look for enemies by themselves for a while', 'count radius seconds bites', 'fish, paper boats, jellyfish of light', 'paper, soft bell')),
 ('dash',  ('a', 'The Echo crosses the field, or appears behind the target', 'length side hits through', 'speed lines and an after-image of cubes', 'whoosh of its kind')),
 ('leap',  ('a', 'Jumps or swings to the target and lands with a blow', 'range high burst', 'spiral or lines behind it, ring on landing', 'whoosh, impact')),
 ('drag',  ('a', 'Draws enemies along for a moment: to the Echo, or to a far edge', 'radius to distance seconds', 'arcs, hooks or drifting light towards the goal', 'hum, rope')),
 ('zone',  ('a', 'A place that stays for a while and acts on whoever is in it; it sails along with a ship', 'radius shape seconds every', 'the pattern on the ground: flowers, salt, chessboard, seam, fog, flag', 'bed that fades out')),
 ('wall',  ('a', 'A wall of light: stops projectiles, or people too. Never blocks of the world', 'width high seconds bent people', 'coral, planks, two walls of red light', 'coral or wood')),
 ('rally', ('a', 'Heals and strengthens allies at once', 'radius', 'rising lights on each ally', 'warm chord of its kind')),
 ('stance',('a', 'A moment of the Echo itself: aiming, guarding, out of reach or untouchable', 'seconds kind', 'gathering cubes', 'wind-up')),
 # ---- passive: when something small happens
 ('gift',  ('p', 'Allies near by have a better value of some kind', 'radius stats when', 'a faint mark at the feet every few seconds', 'none')),
 ('trait', ('p', 'The Echo itself has a better value, always or in a certain state', 'stats when', 'none or a shimmer', 'none')),
 ('nth',   ('p', 'Every so many hits does something more', 'every effect', 'small burst in its colour', 'accent')),
 ('touch', ('p', 'Every hit leaves something on the target', 'effect chance stacks', 'tinted cubes on the target', 'none')),
 ('guard', ('p', 'Blocks, dodges or turns aside an attack', 'chance pause what answer', 'flash of a shield or an after-image', 'block')),
 ('ward',  ('p', 'Takes less damage of a kind or in a certain state', 'percent of when', 'none', 'none')),
 ('edge',  ('p', 'Deals more damage in a certain state', 'percent when', 'brighter hit', 'none')),
 ('answer',('p', 'Something happens to whoever hits the Echo, or to the Echo itself', 'effect pause', 'spark, sting or a puff', 'of its kind')),
 ('kill',  ('p', 'Something happens after a kill', 'effect', 'a puff in its colour', 'none')),
 ('build', ('p', 'Grows step by step and is lost again', 'step most by lost', 'none', 'none')),
 ('mark',  ('p', 'Marks an enemy so that everybody aboard strikes it harder', 'percent seconds times', 'a mark over its head', 'tick')),
 ('care',  ('p', 'Looks after allies near by every few seconds', 'radius every what', 'one light rising from the ally', 'none')),
 ('rescue',('p', 'Saves an ally at the last moment', 'what pause radius', 'line of light between the two', 'chime')),
 ('legs',  ('p', 'Another way to move', 'what', 'small trail', 'none')),
 ('orbit', ('p', 'Things that circle the Echo: they hurt whoever is close, or catch hits', 'count what radius back', 'planets, paper boats, pawns', 'of its kind')),
])
SPECIAL = {'rewind': 'Rewind needs a memory of the health lost in the last four seconds', 'gather': 'Crescendo lets the shots of six seconds hang and sends them all at once', 'guns': "Fire on My Mark also fires the ship's own guns", 'copy': 'Improvise borrows a passive from another Echo', 'swap': 'Castling changes places with an ally'}

COLOURS = {}
def colours(**k): COLOURS.update({a.replace('_', ' '): b for a, b in k.items()})
colours(orange='ff8a2b', teal='2fd6c6', white='f4fbff', indigo='4a4ec9', lavender='b9a2f2', mint='8ff0c6', moss_green='7fa54a', brass='ffd56a', black='3a2f45', magenta='ff3fb4', yellow='ffe24a', pink='ff8fc8', burgundy='c2304a', gold='ffcf4d', cream='fff0cf', tomato_red='ff5a3c', violet='8a4dff', electric_yellow='fff14a', sky_blue='7fd0ff', signal_red='ff4538', deep_teal='2aa79a', red='ff4a4a', blue='4aa0ff', navy='4465c8', ghost_blue='9fd8ff', coral='ff8c74', aqua='5ff0e4', leaf_green='7fdc5a', crimson='f0325a', copper_orange='f08a3c', cyan='4af0ff', pearl='ffeef2', bottle_green='4fc08a', cork='e0b07a', paper_white='fbfaf0', vermilion='ff5632', mustard='e8bc3a', plum='a45ac8', charcoal='5a6070', lime='b8f53c', sunshine_yellow='ffdc3c', turquoise='3cdcd2', coral_rose='ff9aa0', navy_stripes='4c6fc4', midnight_blue='4450c0', parchment='f0dfb4', ink_blue='3c78ff', cobalt='3c6cf0', ice_white='dcf6ff', wine_red='c83c5a', amber='ffb43c', salmon='ff9c84', bronze='d8a050', slate_blue='7c94c8', ivory='fff6e0', flame_orange='ff7a28', post_blue='4a86f0', sea_rose='f094b4', copper='f09058', sea_green='50c8a0', fuchsia='ff4adc', curtain_red='d8304a', petrol='3c98a8', honey='ffbe3c', sawdust_yellow='f0cf7c', every_colour='ff7ab8', emerald='3cd88c', silver='dfe8f0', crab_orange='ff7c40', olive='a8b04c', dark_teal='3c9c9c', candle_yellow='ffe08a', cherry_red='f03c4c', sunrise_coral='ffa078', aqua_glow='5cf4f0', white_and_crimson='fff0ec', gold_glow='ffd24a', smoke_violet='9a7cc8', lilac_glow='d8a8ff', slate='8494a8', coral_glow='ff9484', azure='4ab4ff', graphite_and_white='dfe6ea', lime_glow='c0ff48', lilac_and_white='e4d0ff', rose_glow='ff9ccc', rust_and_graphite='c8643c', molten_orange='ff9c30', moss_and_bone='b8c490', pale_green_glow='c8ffa8', steel_and_navy='6c94c8', crimson_glow='ff3c3c')

ECHOES = collections.OrderedDict()
def dmg(p, l=0): return [p, l]
def A(cd, *steps, look=(), sound='', act='swing', use='foe', reach=None, special=None, **k): return dict(kind='active', cooldown=cd, steps=list(steps), look=list(look), sound=sound, act=act, use=use, **({'reach': reach} if reach else {}), **({'special': special} if special else {}), **k)
def P(*steps, special=None): return dict(kind='passive', steps=list(steps), **({'special': special} if special else {}))
def B(do, **k): assert do in BLOCKS or do in SPECIAL, do; return dict(do=do, **k)
def echo(key, basic, a, p, q): ECHOES[key] = dict(basic=basic, skills=[a, p, q])
# a layer of a look: shape, colour (0 and 1 the Echo's own, 2 white, 3 dark), when it begins and how long it stays, and what the shape needs
def L(s, c=0, at=0, t=.6, **k): return dict(s=s, c=c, at=at, t=t, **k)
melee = dict(kind='melee')
def gun(range, speed=3.2, fig='shot', every=0): return dict(kind='shot', range=range, speed=speed, fig=fig)
def toss(range, fig): return dict(kind='toss', range=range, speed=1.1, fig=fig)

# 1..10
echo('brin_tallow', melee,
 A(12, B('wave', length=10, width=6, speed=14, hit=dict(dmg=dmg(140, 1), push=3)), look=[L('crescent', 1, t=.8, r=3.2, go=10, h=2.4), L('crescent', 2, .05, .75, r=3.4, go=10, h=.7, up=2), L('spray', 2, .1, .9, n=40, go=10), L('burst', 1, .75, .6, n=30, ahead=10)], sound='water'),
 P(B('edge', percent=40, when='first')),
 P(B('trait', stats=dict(swim=100)), B('care', radius=5, every=1, what='air')))
echo('maelis_quill', melee,
 A(14, B('stance', seconds=1, kind='still'), B('line', at=1, length=9, width=1.6, hit=dict(dmg=dmg(160, 1.2))), look=[L('disc', 1, t=1.6, r=4, flat=1), L('ring', 2, .1, .9, r=4), L('beam', 2, .8, .35, go=9, w=.06), L('slash', 2, 1.0, .35, go=9, h=2.2), L('spray', 1, 1.05, .6, n=24, go=9)], sound='glass', act='draw'),
 P(B('trait', stats=dict(reach=1.5))),
 P(B('guard', what='any', pause=8, how='dodge', answer=60)))
echo('odo_fenwick', gun(16),
 A(16, B('stance', seconds=2, kind='aim'), B('shot', at=2, range=40, width=.7, hit=dict(dmg=dmg(220, 1.5))), look=[L('sight', 1, t=2, go=40), L('beam', 2, 2, .4, go=40, w=.1), L('beam', 1, 2, .6, go=40, w=.04), L('stars', 0, 2.05, .9, n=8, r=1.6, end=1)], sound='shot', act='aim', reach=40),
 P(B('edge', ignore=30, when='still3')),
 P(B('answer', hop=5, pause=10, when='melee')))
echo('bram_ostrel', melee,
 A(14, B('cone', length=10, angle=60, hit=dict(taunt=4, weaken=[20, 4])), look=[L('fan', 1, t=1.4, go=10, angle=60, h=2.6), L('fan', 2, .1, 1.1, go=10, angle=34, h=1.6), L('motes', 1, .1, 1.6, n=30, go=10)], sound='lamp', act='brace'),
 P(B('ward', percent=35, of='front')),
 P(B('gift', radius=3, stats=dict(missile_ward=20), when='behind')))
echo('corvane_sill', melee,
 A(13, B('stance', seconds=.35, kind='windup'), B('ring', at=.35, on='foe', radius=2.5, hit=dict(dmg=dmg(130, 1))), B('dash', at=.35, through=1, length=5, blink=1), look=[L('ring', 1, 0, .8, r=2.5, end=1, draw=1), L('ring', 1, .35, .5, r=3.2, end=1, out=1), L('beam', 1, .3, .3, go=0, w=.12), L('burst', 0, .4, .6, n=26, end=1)], sound='blade'),
 P(B('nth', every=3, twice=60)),
 P(B('kill', hide=3, pause=15)))
echo('nim_saltwhistle', toss(11, 'mine'),
 A(14, B('rain', range=14, count=3, every=.35, delay=.6, spread=0, hit=dict(dmg=dmg(60, .6)), burst=3), look=[L('figure', 0, 0, .6, fig='mine', path='lob', size=1.4), L('figure', 1, .6, 1.05, fig='mine', path='hop', size=1.5, end=1)] + [L('ring', c, .6 + k * .35, .5, r=3, out=1, end=1, up=.6) for k, c in enumerate((1, 0, 2))] + [L('burst', c, .6 + k * .35, .8, n=26, end=1) for k, c in enumerate((1, 0, 2))], sound='pop', act='throw', reach=14),
 P(B('nth', every=4, of='throw', mine=dmg(60, 0))),
 P(B('gift', radius=6, stats=dict(blast_ward=40), self=1)))
echo('ilse_marrow', dict(kind='melee'),
 A(18, B('rally', radius=8, stats=dict(attack=20, steady=1), seconds=[6, .04]), look=[L('wheel', 0, t=1.6, r=2.2, up=1.6), L('rose', 1, .2, 2, r=8), L('ring', 1, .2, .8, r=8, out=1), L('rise', 1, .4, 1.4, n=6, each=1)], sound='wheel_turn', act='rally', use='fight'),
 P(B('nth', every=4, shot=12, power=150)),
 P(B('rescue', what='fall', pause=60, radius=8)))
echo('tobin_reyl', melee,
 A(18, B('rally', radius=6, heal=[4, .05]), B('ring', radius=6, hit=dict(burn=3)), look=[L('sweep', 1, 0, .6, r=2.4, up=1.6), L('ring', 1, .2, .7, r=6, out=1), L('drops', 1, .3, 1, n=46, r=6), L('rise', 2, .5, 1.2, n=5, each=1)], sound='soup', act='swing', use='hurt'),
 P(B('gift', radius=6, stats=dict(hunger=50), self=0)),
 P(B('guard', what='front', chance=25, how='block')))
echo('ivo_galewright', melee,
 A(14, B('chain', range=12, jumps=3, hop=6, hit=dict(dmg=dmg(110, 1), stun=1)), look=[L('mist', 0, 0, 1, r=3, n=14), L('bolt', 1, .1, .5, links=1), L('bolt', 2, .15, .3, links=1), L('burst', 1, .15, .5, n=10, each=1)], sound='crackle', act='raise', reach=12),
 P(B('answer', hit=dict(slow=[30, 2]))),
 P(B('gift', radius=8, stats=dict(speed=10), when='rain', self=1)))
echo('mirelle_tock', melee,
 A(20, B('rewind', radius=6, percent=40, seconds=4), B('rally', radius=0, hull=[20, .3]), look=[L('hours', 0, 0, 1.6, r=6, n=12, spin=-1), L('hand', 1, 0, 1.4, r=5, spin=-2), L('hand', 2, 0, 1.4, r=3.2, spin=-6), L('rise', 0, .5, 1.2, n=6, each=1)], sound='clock', act='raise', use='hurt', special='rewind'),
 P(B('trait', stats=dict(reach=1)), B('nth', every=12, power=250)),
 P(B('kill', haste=5, seconds=10, most=5)))
# 11..20
echo('renna_kite', melee,
 A(11, B('leap', range=12, high=5, burst=3, hit=dict(dmg=dmg(120, 1))), look=[L('figure', 0, 0, .8, fig='kite', path='rider', size=1.3), L('spiral', 0, .1, .8, r=1.2, turns=3, path='rider'), L('spiral', 1, .1, .8, r=1.2, turns=3, half=1, path='rider'), L('ring', 1, .8, .5, r=3, out=1, end=1)], sound='canvas', act='leap', reach=12),
 P(B('edge', percent=0, when='first', speed=15, seconds=5)),
 P(B('trait', stats=dict(reach=1.5)), B('touch', hit=dict(slow=[20, 2]))))
echo('harlan_deepwell', dict(kind='shot', range=8, speed=1.2, fig='page'),
 A(16, B('swarm', count=12, radius=6, seconds=8, bites=1, hit=dict(dmg=dmg(15, .2))), look=[L('figure', 2, 0, 8, fig='fish', path='circle', n=12, r=2.6, size=.6, follow=1), L('ring', 0, 0, .8, r=6, out=1), L('motes', 0, .1, 2, n=20, r=3)], sound='paper', act='read', reach=8),
 P(B('mark', percent=10, seconds=5)),
 P(B('gift', radius=8, stats=dict(xp=15), self=0)))
echo('tilda_fray', melee,
 A(12, B('ring', radius=3, ahead=1.5, twin='tam_fray', hit=dict(dmg=dmg(150, 1), push=1)), look=[L('ring', 0, 0, .45, r=3, ahead=1.5, stand=1, out=1), L('ring', 2, .08, .45, r=2.4, ahead=1.5, stand=1, out=1), L('burst', 0, .2, .7, n=34, ahead=1.5)], sound='punch', act='punch'),
 P(B('nth', every=3, sure=1, hit=dict(push=3))),
 P(B('trait', stats=dict(ward=10), when='twin', twin='tam_fray')))
echo('tam_fray', melee,
 A(12, B('drag', radius=6, to='self', distance=3, seconds=.35), B('ring', at=.4, radius=3, ahead=1.5, twin='tilda_fray', hit=dict(dmg=dmg(130, 1))), look=[L('ring', 0, 0, .4, r=6, out=-1), L('ring', 0, .4, .45, r=3, ahead=1.5, stand=1, out=1), L('ring', 2, .48, .4, r=2.4, ahead=1.5, stand=1, out=1), L('burst', 0, .5, .7, n=34, ahead=1.5)], sound='punch', act='punch'),
 P(B('mark', percent=25, seconds=10, times=1, when='first')),
 P(B('trait', stats=dict(haste=10), when='twin', twin='tilda_fray')))
echo('quennel_ash', melee,
 A(14, B('ring', radius=16, hit=dict(reveal=8)), B('dash', at=.3, length=8, ghost=1, hit=dict(dmg=dmg(100, 1))), look=[L('rose', 1, 0, 2.4, r=8), L('ring', 1, 0, 1, r=16, out=1), L('ghosts', 1, .3, .9, n=5, go=8), L('motes', 1, .3, 1.4, n=24, go=8)], sound='lamp', act='glide'),
 P(B('guard', what='any', chance=25, how='pass')),
 P(B('care', radius=8, every=4, what='sight')))
echo('dorrit_vane', melee,
 A(14, B('ring', on='foe', radius=2.5, hit=dict(dmg=dmg(100, 1), hold=3)), look=[L('ring', 1, 0, 3, r=2.5, end=1, h=1.1, spin=3), L('ring', 2, .1, 2.9, r=2.6, end=1, h=.3, up=1.1, spin=3), L('spray', 2, 0, .8, n=30, end=1), L('figure', 0, 0, .8, fig='manta', path='round', r=2.8, end=1)], sound='water', act='throw', reach=8),
 P(B('legs', what='water')),
 P(B('nth', every=4, hit=dict(pull=2))))
echo('basil_cutwater', dict(kind='shot', range=11, speed=1.6, fig='drop'),
 A(15, B('shot', range=14, width=.8, burst=2, hit=dict(dmg=dmg(130, 1), slow=[40, 4])), B('zone', at=.4, on='end', radius=2.5, seconds=5, every=1, ally=dict(heal=[1, 0])), look=[L('beam', 0, 0, .5, go=0, w=.35), L('beam', 2, 0, .4, go=0, w=.15), L('spray', 2, .1, .8, n=26, end=1), L('flowers', 1, .4, 5, n=22, r=2.5, end=1), L('ring', 1, .4, .6, r=2.5, out=1, end=1)], sound='jet', act='aim', reach=14),
 P(B('gift', radius=8, stats=dict(haste=8), self=0)),
 P(B('trait', stats=dict(steady=1), when='still')))
echo('caspar_bellweather', dict(kind='wave', range=5, fig='note'),
 A(18, B('cone', length=9, angle=70, hit=dict(stun=1.5, noise=1), ally=dict(stats=dict(haste=20), seconds=[8, 0])), look=[L('hoops', 1, 0, 1, go=9, n=5, grow=1), L('hoops', 0, .12, 1, go=9, n=4, grow=1), L('notes', 2, .1, 1.6, n=9, go=9)], sound='horn', act='sing'),
 P(B('trait', stats=dict(reach=0))),
 P(B('kill', of='ally', radius=12, cooldown=1)))
echo('oriel_pike', melee,
 A(14, B('drag', radius=8, to='self', distance=8, seconds=.6, metal=2), B('ring', at=.7, radius=3, hit=dict(dmg=dmg(130, 1))), look=[L('bolt', 1, 0, .6, links=1), L('hoops', 1, 0, .6, go=6, n=4, grow=-1), L('ring', 1, 0, .6, r=8, out=-1), L('burst', 0, .7, .6, n=30, ahead=1.5), L('ring', 0, .7, .4, r=3, out=1)], sound='magnet', act='brace'),
 P(B('build', stat='haste', step=2, most=20, by='hit', lost=5)),
 P(B('care', radius=6, every=5, what='armor', amount=1)))
echo('fennimore_reef', melee,
 A(16, B('wall', width=7, high=3, seconds=6, bent=1, missiles=1, hit=dict(dmg=dmg(80, 1))), look=[L('wall', 0, 0, 6, fig='coral', w=7, h=3, bent=1), L('burst', 1, .1, .8, n=30, ahead=2), L('rise', 1, 5.6, 1.2, n=26, r=3)], sound='coral', act='brace'),
 P(B('build', stat='armor', step=1, most=5, by='fight', every=10, lost=10)),
 P(B('care', radius=4, every=3, what='heal', amount=.5)))
# 21..30
echo('una_drift', dict(kind='toss', range=10, speed=1.1, fig='cork'),
 A(16, B('rain', range=14, count=5, every=.3, delay=.9, spread=1.5, hit=dict(dmg=dmg(40, .4)), burst=2), look=[L('figure', 0, 0, 3, fig='ship', path='pass', size=2.6), L('mist', 0, 0, 1.4, n=16, r=3), L('sparks', 1, .9, 1.6, n=5, every=.3), L('burst', 0, .95, 1.6, n=12, strikes=1), L('motes', 0, .2, 3, n=26, go=14)], sound='broadside', act='throw', reach=14),
 P(B('guard', what='missile', chance=25, how='block')),
 P(B('care', radius=0, every=2, what='heal', amount=1, when='wet', self=1)))
echo('jory_flint', dict(kind='toss', range=10, speed=1.4, fig='boat'),
 A(13, B('swarm', count=7, radius=14, seconds=2.4, bites=1, targets=3, line=1, hit=dict(dmg=dmg(30, .3))), look=[L('figure', 0, 0, 2.6, fig='boat', path='line', n=7, size=1), L('spray', 2, .2, 2.2, n=36, go=14), L('figure', 1, 0, .8, fig='flag', path='above', size=.8)], sound='paper', act='signal', reach=14),
 P(B('orbit', count=2, what='missile', radius=1.2, back=6, fig='boat')),
 P(B('gift', radius=8, stats=dict(weaken=8), on='foe')))
echo('mab_thistledown', gun(14, 2.6, 'yarn'),
 A(14, B('shot', range=16, width=.8, burst=2.5, hit=dict(dmg=dmg(170, 1.2), hold=2)), look=[L('figure', 0, 0, .35, fig='yarn', path='fly', size=1.1), L('beam', 1, .05, .5, go=0, w=.05), L('web', 1, .35, 2, r=2.5, end=1), L('web', 0, .35, 2, r=2.3, end=1, half=1), L('burst', 0, .35, .7, n=26, end=1)], sound='shot', act='aim', reach=16),
 P(B('edge', percent=25, when='far10')),
 P(B('gift', radius=6, stats=dict(cold_ward=25, warm=1), self=1)))
echo('silvan_rook', melee,
 A(12, B('stance', seconds=1.5, kind='guard'), B('dash', at=1.5, length=6, through=1, hit=dict(dmg=dmg(170, 1.2))), look=[L('umbrella', 0, 0, 1.5, r=1.4), L('umbrella', 1, 0, 1.5, r=1.4, half=1), L('beam', 1, 1.5, .55, go=0, w=.1), L('ghosts', 1, 1.5, .5, n=3, go=6)], sound='blade', act='guard', reach=5),
 P(B('edge', percent=20, when='alone')),
 P(B('guard', what='missile', chance=30, how='turn')))
echo('kit_larkspur', melee,
 A(10, B('leap', range=14, high=4, burst=1.5, hit=dict(dmg=dmg(120, 1), push=4)), look=[L('rope', 1, 0, .7, w=.06), L('rope', 0, 0, .7, w=.06, side=1), L('spiral', 0, .1, .7, r=.9, turns=3, path='rider'), L('burst', 1, .7, .6, n=22, end=1)], sound='reel', act='leap', reach=14),
 P(B('legs', what='nofall'), B('edge', percent=25, when='air')),
 P(B('nth', every=5, hit=dict(pull=6))))
echo('thea_brine', dict(kind='toss', range=8, speed=1.1, fig='flask'),
 A(20, B('zone', radius=6, seconds=6, every=1, ally=dict(heal=[1, .01], cleanse=1)), look=[L('crystals', 1, 0, 6, r=6, n=18, spin=.3), L('ring', 2, 0, .8, r=6, out=1), L('drops', 2, .6, 5.2, n=60, r=6)], sound='crystal', act='raise', use='hurt'),
 P(B('touch', hit=dict(expose=[15, 4]))),
 P(B('gift', radius=6, stats=dict(potion=25), self=0)))
echo('garrick_bolt', melee,
 A(18, B('ring', radius=6, beats=4, every=1, hit=dict(dmg=dmg(35, .4), noise=1), last=dict(lift=.5)), B('rally', radius=6, stats=dict(speed=15, haste=15), seconds=[8, 0]), look=[L('ring', 0, k, .7, r=6, out=1, h=.3 + .2 * k) for k in range(4)] + [L('burst', 0, 3, .8, n=30, r=5), L('notes', 2, 0, 4, n=10, r=3)], sound='drum', act='drum'),
 P(B('mark', percent=10, seconds=1, when='same')),
 P(B('trait', stats=dict(stunned=50))))
echo('nella_coil', melee,
 A(15, B('ring', radius=7, most=5, hit=dict(dmg=dmg(90, 1), hold=[2.5, .01])), look=[L('knot', 1, 0, .9, r=7), L('rope', 1, .1, 2.6, w=.09, links=1), L('ring', 1, .5, 2, r=.8, each=1, h=.3, up=.6), L('ring', 1, .7, 1.8, r=.8, each=1, h=.3, up=1.1)], sound='rope', act='throw', reach=7),
 P(B('nth', every=4, shot=8, power=100, hit=dict(stun=.5))),
 P(B('gift', radius=6, stats=dict(steady=1), when='aboard', self=1)))
echo('cass_orrery', dict(kind='shot', range=9, speed=1.6, fig='planet'),
 A(16, B('rain', range=12, count=1, every=0, delay=.9, spread=0, hit=dict(dmg=dmg(190, 1.4)), burst=3), look=[L('night', 0, 0, 1.2, r=6), L('orbits', 1, 0, .7, r=2.5, n=5)] + [L('figure', k % 3, .45 + k * .07, .45, fig='planet', path='fall', size=1.1 - k * .12) for k in range(5)] + [L('ring', 1, .9, .6, r=3, out=1, end=1), L('stars', 2, .9, 1, n=12, r=3, end=1)], sound='star', act='raise', reach=12),
 P(B('orbit', count=5, what='hurt', radius=2.5, hit=dict(dmg=dmg(25, 0)), every=1, fig='planet')),
 P(B('edge', percent=15, when='night')))
echo('wilder_moss', melee,
 A(12, B('line', length=10, width=2, hit=dict(dmg=dmg(130, 1), slow=[50, 3])), look=[L('coast', 1, 0, 1.6, go=10, h=1.3), L('beam', 1, 0, .5, go=10, w=.12), L('spray', 1, .15, .9, n=26, go=10), L('marks', 0, .2, 1.6, n=6, go=10)], sound='ink', act='swing'),
 P(B('trait', stats=dict(reach=1.5)), B('touch', hit=dict(expose=[5, 6]), stacks=4)),
 P(B('gift', radius=8, stats=dict(speed=8), self=0)))
# 31..40
echo('briony_hask', melee,
 A(13, B('dash', length=9, hits=1, hit=dict(dmg=dmg(110, 1), freeze=1.5)), look=[L('wall', 1, .05, 5, fig='ice', go=9, h=1.7, along=1), L('ghosts', 0, 0, .5, n=4, go=9), L('burst', 1, .1, .8, n=34, go=9)], sound='ice', act='charge', reach=9),
 P(B('answer', when='bump', hit=dict(shove=2))),
 P(B('ward', percent=30, of='front', when='moving')))
echo('evander_locke', dict(kind='shot', range=16, speed=2.4, fig='bow'),
 A(16, B('gather', seconds=6, most=8, hit=dict(dmg=dmg(35, .4))), look=[L('notes', 1, 0, 6, n=8, r=2.2, up=1.8, follow=1), L('ring', 0, 0, .8, r=2.4, out=1)], sound='strings', act='play', reach=16, special='gather'),
 P(B('trait', stats=dict(steady_aim=1))),
 P(B('nth', every=4, jump=5)))
echo('posy_grimm', melee,
 A(12, B('drag', radius=4, to='self', distance=3, seconds=.25), B('ring', at=.3, radius=4, hit=dict(dmg=dmg(140, 1))), look=[L('figure', 1, 0, .9, fig='bigfish', path='behind', size=2.2), L('sweep', 1, .25, .45, r=4, up=1), L('sweep', 2, .28, .4, r=3.6, up=1), L('spray', 2, .3, .7, n=26, r=3)], sound='blade', act='swing'),
 P(B('build', stat='next', step=6, most=60, by='patience')),
 P(B('touch', chance=30, hit=dict(bleed=4))))
echo('toller_grey', melee,
 A(15, B('ring', at=.4, radius=4, hit=dict(dmg=dmg(170, 1.2), stun=1, noise=1)), look=[L('ring', 0, 0, .4, r=1.4, out=1, h=.3), L('ring', 0, .4, .8, r=4, out=1, h=.8), L('ring', 1, .5, .8, r=4.6, out=1, h=.2), L('burst', 0, .4, .8, n=36, r=3.4)], sound='bell', act='slam'),
 P(B('touch', echo=25)),
 P(B('trait', stats=dict(deaf=1))))
echo('juniper_wells', melee,
 A(12, B('dash', length=10, hits=5, hit=dict(dmg=dmg(35, .4))), look=[L('prop', 1, 0, .8, r=1.6, path='rider', spin=14), L('ghosts', 0, 0, .7, n=5, go=10), L('hoops', 1, .1, .7, go=10, n=4)], sound='engine', act='charge', reach=10),
 P(B('nth', every=3, gust=3)),
 P(B('legs', what='glide', jump=100)))
echo('finch_arbor', dict(kind='shot', range=15, speed=2.2, fig='letter', turns=1),
 A(17, B('rain', range=15, count=20, every=.2, delay=.5, spread=4, whole=1, hit=dict(dmg=dmg(180, 1.4)), burst=1.6), look=[L('figure', 2, 0, 4.6, fig='gull', path='dive', n=20, r=4, size=.9, end=1), L('ring', 1, 0, 4.4, r=4, end=1), L('figure', 1, .5, 4.3, fig='letter', path='flutter', n=16, r=4, size=.6, end=1)], sound='gull', act='signal', reach=15),
 P(B('trait', stats=dict(returns=1))),
 P(B('build', stat='stamp', step=1, most=5, by='hits', power=60)))
echo('calla_reed', dict(kind='shot', range=8, speed=1.3, fig='drop'),
 A(16, B('ring', radius=6, hit=dict(lift=2)), B('ring', at=2.2, radius=6.5, hit=dict(dmg=dmg(120, 1))), look=[L('moon', 1, 0, 2.4, r=1.3, up=3.8), L('column', 0, 0, 2.2, r=6, h=2.6), L('ring', 1, 0, 2.2, r=6, h=.6), L('ring', 0, 2.2, .7, r=6.5, out=1, h=.8), L('spray', 2, 2.2, .9, n=50, r=5)], sound='tide', act='raise', reach=6),
 P(B('gift', radius=5, stats=dict(slow=20), on='foe')),
 P(B('gift', radius=8, stats=dict(wade=1), self=1)))
echo('orson_keel', melee,
 A(14, B('ring', on='foe', radius=1, most=1, hit=dict(hold=2)), B('ring', at=2, on='foe', radius=3, hit=dict(dmg=dmg(150, 1))), look=[L('globe', 1, 0, 2, r=1.6, end=1, grow=-1), L('claws', 0, 0, 2, r=1.9, end=1), L('burst', 1, 2, .8, n=44, end=1), L('ring', 1, 2, .6, r=3, out=1, end=1)], sound='pressure', act='grab', reach=4),
 P(B('ward', percent=20, of='any'), B('ward', percent=20, of='any', when='under')),
 P(B('care', radius=6, every=1, what='air', self=1)))
echo('ashby_crane', gun(15, 2.4, 'rocket'),
 A(16, B('rain', range=18, count=3, every=.5, delay=.6, spread=1, hit=dict(dmg=dmg(65, .6)), burst=3), B('rally', at=1.8, radius=18, stats=dict(attack=10), seconds=[8, 0]), look=[L('figure', 1, k * .5, .6, fig='rocket', path='lob', size=.8, i=k) for k in range(3)] + [L('firework', (1, 0, 2)[k], .6 + k * .5, 1.2, n=40, r=3, strike=k) for k in range(3)] + [L('word', 1, 1.4, 2.4, up=7)], sound='firework', act='aim', reach=18),
 P(B('answer', when='near3', hide=2, pause=12)),
 P(B('nth', every=2, same=1, more=20)))
echo('merritt_vale', melee,
 A(14, B('ring', on='foe', radius=4, hit=dict(hold=2)), B('ring', at=.4, on='foe', radius=4, beats=6, every=.27, hit=dict(dmg=dmg(25, .3))), look=[L('spot', 1, 0, 2.4, r=4, end=1), L('figure', 2, .2, 2, fig='sword', path='strike', n=3, r=3, size=1.2, end=1), L('curtain', 0, 2, .9, r=4, end=1)], sound='curtain', act='signal', reach=9),
 P(B('copy', half=1), special='copy'),
 P(B('nth', chance=15, twice=100)))
# 41..50
echo('selwyn_tarr', dict(kind='shot', range=9, speed=1.4, fig='pawn'),
 A(16, B('zone', on='foe', shape='square', radius=3.5, seconds=6, every=.1, foe=dict(slow=[50, .5]), step=dict(dmg=dmg(30, .4)), most=8), look=[L('board', 1, 0, 6, r=3.5, end=1), L('ring', 0, 0, .7, r=3.6, end=1, square=1, h=.5), L('figure', 1, .1, 5.8, fig='pawn', path='corners', n=4, r=3.5, size=.9, end=1)], sound='wood', act='signal', reach=9),
 P(B('orbit', count=3, what='hit', radius=6, back=20, fig='pawn')),
 P(B('swap', below=20, pause=20, radius=16), special='swap'))
echo('elia_harrow', melee,
 A(20, B('rally', radius=7, heal=[5, .05], over=5), B('ring', radius=7, hit=dict(slow=[40, 5])), look=[L('figure', 1, 0, 4.6, fig='bee', path='spiral', n=26, r=3.4, size=.5), L('spiral', 0, 0, 1.6, r=3.5, turns=2.5), L('ring', 0, .3, 1, r=7, out=1), L('rise', 0, .5, 3.5, n=5, each=1)], sound='bees', act='raise', use='hurt'),
 P(B('answer', radius=5, of='allies', hit=dict(sting=[20, 3]))),
 P(B('gift', radius=4, stats=dict(tired=10), on='foe')))
echo('rusk_calder', melee,
 A(18, B('wall', width=5, high=3, seconds=8, people=1, missiles=1, ashore=1), B('rally', radius=0, hull=[40, .5]), look=[L('wall', 1, 0, 8, fig='planks', w=5, h=3, ground='land'), L('figure', 1, 0, .7, fig='plank', path='gather', n=12, r=4, size=1, ground='land'), L('burst', 1, .4, .7, n=16, ahead=2, ground='land'),
  L('figure', 1, 0, 1.6, fig='plank', path='circle', n=8, r=2.4, size=1, ground='ship'), L('ring', 1, .2, 1.2, r=5, out=1, ground='ship'), L('rise', 0, .4, 1.4, n=16, r=4, ground='ship')], sound='planks', act='brace', use='wall'),
 P(B('edge', ignore=20)),
 P(B('gift', radius=8, stats=dict(timber=50), self=0)))
echo('ione_fable', melee,
 A(13, B('wave', length=9, width=5, speed=12, hit=dict(dmg=dmg(130, 1), slip=1.5)), look=[L('crescent', c, k * .04, .85, r=2.7, go=9, h=.55, up=k * .5) for k, c in enumerate((4, 5, 6, 7))] + [L('spray', 2, .1, .9, n=40, go=9), L('blots', 4, .2, 2.4, n=18, go=9)], sound='brush', act='swing'),
 P(B('touch', turn=[dict(burn=2), dict(slow=[30, 2]), dict(self_heal=1)])),
 P(B('trait', stats=dict(sweep=3.5))))
echo('kellan_wray', melee,
 A(11, B('dash', length=14, hits=1, again=3, hit=dict(dmg=dmg(110, 1))), look=[L('beam', 1, 0, .9, go=14, w=.14), L('beam', 2, 0, .6, go=14, w=.05), L('ghosts', 1, .05, .6, n=7, go=14), L('burst', 1, .3, .6, n=20, ahead=14)], sound='jetstart', act='charge', reach=14),
 P(B('gift', radius=8, stats=dict(speed=10), when='behind', self=0)),
 P(B('build', stat='speed', step=2, most=20, by='run', lost=1)))
echo('damaris_holt', melee,
 A(18, B('zone', radius=7, seconds=8, every=.5, ally=dict(stats=dict(ward=20, steady=1)), line=dict(dmg=dmg(90, 1)), most=2), look=[L('figure', 0, 0, 8, fig='banner', path='plant', size=2.4), L('beam', 0, 0, 8, go=7, w=.1, cross=1, up=.1), L('ring', 0, 0, .9, r=7, out=1), L('rise', 0, .3, 1.6, n=6, each=1)], sound='flag', act='plant', use='fight'),
 P(B('trait', stats=dict(reach=1.5, second=1))),
 P(B('gift', radius=8, stats=dict(damage=15), when='early', self=0)))
echo('pim_nettle', melee,
 A(13, B('dash', length=10, side=1, hits=6, safe=1, hit=dict(dmg=dmg(25, .3))), look=[L('figure', 0, 0, .9, fig='crab', path='rider', size=1.6, spin=12), L('ghosts', 0, 0, .8, n=4, go=10, side=1), L('spray', 1, .1, .9, n=26, go=10, side=1)], sound='steam', act='spin', reach=5),
 P(B('legs', what='climb'), B('trait', stats=dict(steady=1, sure=1))),
 P(B('care', radius=6, every=4, what='armor', amount=1)))
echo('sorrel_knox', dict(kind='shot', range=16, speed=2.6, fig='flame', lamp=20),
 A(16, B('zone', on='foe', radius=16, seconds=8, every=1, foe=dict(reveal=1.5), first=dict(blind=2)), B('rain', at=.7, range=16, count=5, every=.2, delay=.4, spread=2, seek=1, hit=dict(dmg=dmg(40, .4)), burst=1.4), look=[L('beam', 1, 0, .5, go=0, w=.1, sky=1), L('sun', 1, .4, 7.4, r=1.5, up=12, end=1), L('ring', 1, .4, 1, r=8, out=1, end=1), L('figure', 1, .7, 1.3, fig='arrow', path='rain', n=5, r=2, size=1, end=1)], sound='lamp', act='aim', reach=16),
 P(B('trait', stats=dict(haste=20), when='dark')),
 P(B('trait', stats=dict(lamps=20))))
echo('hollis_grand', toss(10, 'bag'),
 A(15, B('stance', seconds=2, kind='away', high=8), B('rain', at=.4, on='near', range=10, count=6, every=.25, delay=.4, spread=4, seek=1, hit=dict(dmg=dmg(35, .4), stun=.5), burst=2), look=[L('figure', 0, 0, 2, fig='balloon', path='rider', size=1.6), L('figure', 1, .4, 1.8, fig='bag', path='rain', n=6, r=4, size=1), L('burst', 1, .8, 1.5, n=12, strikes=1), L('ring', 0, 2, .6, r=3, out=1)], sound='bags', act='rise', reach=5),
 P(B('legs', what='nofall'), B('legs', what='water', slow=50)),
 P(B('nth', every=3, of='throw', power=150, hit=dict(push=3))))
echo('wren_everly', melee,
 A(18, B('line', length=16, width=1.8, hit=dict(dmg=dmg(180, 1.4)), ally=dict(heal=[3, 0])), look=[L('wings', 1, 0, 1.1, r=2.2), L('sunrise', 1, 0, 1.1, r=2, back=1), L('beam', 1, .25, .7, go=16, w=.6), L('beam', 2, .25, .6, go=16, w=.28), L('motes', 1, .3, 1.4, n=40, go=16)], sound='choir', act='thrust', reach=16),
 P(B('legs', what='glide', jump=50)),
 P(B('trait', stats=dict(haste=20), when='early10')))
# 51..60
echo('maris_lanternby', melee,
 A(15, B('drag', radius=8, to='self', distance=8, seconds=2.5, slowly=1), B('ring', at=2.6, radius=3, hit=dict(dmg=dmg(130, 1))), look=[L('night', 0, 0, 2.6, r=8), L('lure', 1, 0, 2.6, up=2.6), L('ring', 1, 0, 2.6, r=8, out=-1, beats=3), L('sweep', 1, 2.6, .45, r=3.2, up=1), L('sweep', 2, 2.63, .4, r=2.8, up=1)], sound='deep', act='lure'),
 P(B('touch', hit=dict(slow=[8, 4]), stacks=5)),
 P(B('gift', radius=6, stats=dict(expose=8), on='foe'), B('care', radius=0, every=4, what='sight', self=1)))
echo('lucerne_hale', gun(15, 3, 'shell'),
 A(16, B('stance', seconds=.5, kind='aim'), B('shot', at=.5, range=18, width=.8, burst=3, hit=dict(dmg=dmg(170, 1.3))), B('guns', at=.5, range=60), look=[L('figure', 0, 0, 1.2, fig='pennants', path='above', size=1.4), L('sight', 1, 0, .5, go=0, w=.08), L('beam', 1, .5, .35, go=0, w=.3), L('burst', 1, .55, .9, n=44, end=1), L('ring', 1, .55, .7, r=3, out=1, end=1), L('ring', 0, .55, .7, r=2.2, out=1, end=1, stand=1)], sound='broadside', act='signal', reach=18, special='guns'),
 P(B('nth', every=2, same=1, more=25)),
 P(B('gift', radius=8, stats=dict(haste=6), self=0)))
echo('leander_glass', melee,
 A(14, B('cone', length=8, angle=70, hit=dict(dmg=dmg(150, 1.1)), each=dict(absorb=2, seconds=6), most=5), look=[L('shards', 1, 0, .9, n=40, go=8, angle=70, back=1), L('shards', 2, .05, .9, n=14, go=8, angle=70, back=1), L('sweep', 1, .9, .3, r=1.6, up=1.2)], sound='glass', act='swing'),
 P(B('edge', chance=15, ignore=100)),
 P(B('guard', what='magic', chance=100, how='return', part=40)))
echo('tamsin_gale', dict(kind='shot', range=8, speed=1.5, fig='puff'),
 A(19, B('zone', radius=9, seconds=8, every=.5, follow=1, ally=dict(stats=dict(speed=20, missile_speed=30)), foe=dict(short=1)), look=[L('hoops', 1, 0, 1.6, n=5, sky=1, grow=1), L('ring', 1, 0, 1, r=9, out=1), L('ring', 0, .3, 1, r=9, out=1, up=.8), L('ribbons', 2, .2, 7.6, n=8, r=6, follow=1)], sound='organ', act='play', use='fight'),
 P(B('nth', every=4, hit=dict(push=4))),
 P(B('gift', radius=6, stats=dict(ground=1), on='foe')))
echo('corin_pell', dict(kind='toss', range=9, speed=1.5, fig='lifebelt', back=60),
 A(11, B('leap', range=12, high=10, burst=3, plumb=1, hit=dict(dmg=dmg(140, 1))), look=[L('spiral', 0, 0, .7, r=1.3, turns=4, h=10), L('beam', 0, .75, .4, go=0, w=.35, down=1), L('ring', 0, 1, .6, r=3, out=1, end=1, h=.7), L('spray', 2, 1, .9, n=40, end=1), L('figure', 1, 1.2, .5, fig='lifebelt', path='return', size=1)], sound='plunge', act='leap', reach=12),
 P(B('trait', stats=dict(comes_back=60))),
 P(B('rescue', what='water', pause=20, radius=20)))
echo('kestrel_dray', gun(17, 3.6, 'tracer'),
 A(16, B('stance', seconds=1.5, kind='aim'), B('shot', at=1.5, range=40, width=.8, pierce=1, hit=dict(dmg=dmg(200, 1.4))), look=[L('ring', 1, 0, 1.5, r=1.2, end=1, out=-1, stand=1, beats=3), L('sight', 1, 0, 1.5, go=40), L('beam', 1, 1.5, .5, go=40, w=.16), L('beam', 2, 1.5, .35, go=40, w=.07), L('hoops', 1, 1.5, .6, go=12, n=3)], sound='radio', act='aim', reach=40),
 P(B('mark', percent=0, seconds=5, reveal=1, of='allies', radius=16)),
 P(B('gift', radius=10, stats=dict(cooldown=6), self=0)))
echo('nerida_bloom', dict(kind='toss', range=8, speed=.9, fig='jelly'),
 A(17, B('swarm', count=12, radius=8, seconds=10, bites=1, drift=1, hit=dict(dmg=dmg(20, .3), slow=[30, 2])), look=[L('figure', k, 0, 10, fig='jelly', path='drift', n=6, r=8, size=.8, i=k) for k in (0, 1)] + [L('motes', 1, 0, 3, n=40, r=6), L('ring', 1, 0, 1.2, r=8, out=1)], sound='bloom', act='raise', reach=8),
 P(B('answer', when='melee', hit=dict(dmg=dmg(15, 0)))),
 P(B('edge', percent=10, when='known')))
echo('tansy_rivet', melee,
 A(17, B('zone', shape='line', radius=8, seconds=5, every=1, foe=dict(dmg=dmg(30, .4))), B('rally', radius=0, hull=[50, .5]), look=[L('seam', 1, 0, 5, go=8, w=.14), L('beam', 2, 0, .5, go=8, w=.08), L('sparks', 1, 0, 4.6, n=60, go=8)], sound='torch', act='swing'),
 P(B('touch', hit=dict(burn=2))),
 P(B('ward', percent=50, of='fire'), B('ward', percent=50, of='blast')))
echo('everard_moth', melee,
 A(16, B('zone', radius=7, seconds=5, every=1, foe=dict(), fog=1), B('drag', at=.8, radius=7, most=4, to='edge', distance=7, seconds=.7, hit=dict(dmg=dmg(120, 1))), look=[L('mist', 1, 0, 5, r=7, n=46), L('figure', 1, .4, 1.6, fig='lamp', path='round', r=3.5, size=1), L('rope', 0, .8, .7, w=.07, links=1)], sound='fog', act='pole', reach=7),
 P(B('trait', stats=dict(reach=2))),
 P(B('ward', percent=15, of='any', when='gloom')))
echo('octavia_sterne', melee,
 A(16, B('drag', radius=8, to='middle', distance=8, seconds=.5, box=[8, 3]), B('line', at=.55, length=8, width=6, hit=dict(dmg=dmg(120, 1), hold=1.5)), look=[L('jaws', 1, 0, .6, go=8, w=8, h=3), L('jaws', 1, .55, 1.5, go=8, w=0, h=3, shut=1), L('burst', 1, .55, .8, n=40, ahead=4), L('beam', 2, .55, .4, go=8, w=.1)], sound='jaws', act='slam', reach=8),
 P(B('answer', radius=5, of='allies', back=25)),
 P(B('ward', percent=25, of='any', when='still')))

ISSUES = [  # skill, what does not work as written, what is built instead
 ('all stuns and holds', 'Twelve Echoes could hold one enemy for ever', 'After a hold an enemy cannot be held again for twice as long; bosses (over 150 health or tagged as such) are never held, lifted, pulled or pushed, only slowed by half'),
 ('all gifts to allies', 'Seven gifts of attack speed on one deck would add up to a doubling', 'Of gifts of the same skill the best one counts; together at most 40 % attack and attack speed, 30 % speed, 50 % less damage'),
 ('all enemies', '"All enemies in it" also means sheep, villagers, pets and other people', 'Enemies are monsters, whoever fights the Echo or its owner, and people and crews only where the rules for PvP and ships allow it'),
 ('Rewind, Lay the Keel, Seal the Hull', 'Three menders at once make a hull immortal, and holes would close for nothing', 'They mend worn blocks; a missing block still needs planks. One ship takes at most 200 points in 20 s from skills'),
 ('High Reef, Lay the Keel, Cold Open', 'Walls without blocks cannot stop a ship or a cannonball', 'They stop arrows, shots of Echoes and, for Lay the Keel, people and animals, not ship weapons, bosses or friends'),
 ('Fire on My Mark', "A ship's cannons do harm hulls", 'Guns that are loaded, unmanned or manned by the crew and bear on the target fire, by the same rules as ever; at most four at once'),
 ('All Is Well, Lamp Post', 'A mod cannot light a place without putting blocks there', 'Enemies glow, allies get night vision, a sun or a lamp of light is drawn; the ground itself stays dark without a shader pack'),
 ('Follow the Lamp, Own Light', 'Echoes see in the dark anyway', 'Night vision for players near by'),
 ('Dead Reckoning, Triangulate', 'The glow through walls is seen by everybody, enemies as well', 'Left so: it is the game\'s own outline'),
 ('Read It Aloud', 'A word only friends can read', 'Built: the word is sent to friends only; the others see plain fireworks'),
 ('By Decree', 'All fluids', 'Water only. Lava keeps its slowness, or crews would wade into it'),
 ('Not One Sailor', 'Would also undo /kill and the void', 'Works before a totem is used, never against /kill and the void'),
 ('Castling, Hold On', 'Moving a player without asking', 'The change happens only when both spots have room and firm ground; people who fly, ride or steer are left alone'),
 ('Improvise', 'Some passives cannot be halved (gliding, breathing)', 'Copies numbers only: gifts, wards, edges and values; of the others it takes nothing'),
 ('Field Notes', 'Needs a memory over many days', 'Remembers up to 40 kinds, kept with the Echo'),
 ('Smells Good, Well Read, Preserved, Good Timber', 'Echoes have no hunger, experience or tools', 'These help players only'),
 ('Return to Sender, Overdue, Bloom', 'Twenty gulls, twelve fish and twelve jellyfish as creatures would weigh on the server', 'They are drawn by the client; the server only counts bites'),
 ('Full Organ', '"Enemies\' projectiles fall short" for cannons too', 'Arrows and the like lose half their speed; ship weapons are left alone'),
 ('Drop Everything, leaps and dashes', 'On a sailing ship the Echo would come down in the sea', 'All ways, places and falls are counted on the deck when the Echo stands on a ship'),
]

NAMES = json.load(open(os.path.join(ROOT, 'tools/echoes/names.json')))
# What players read has to say what the game does. Where the first draft promised something else, this is the text that counts.
def new(skill, *changes): CHANGES[skill] = changes
CHANGES = {}
MEND = ' Skills mend at most 200 hull in 20s for one ship; missing blocks stay missing.'
new('Rewind', ('regains (20 + level × 0.3) hull.', 'regains (20 + level × 0.3) hull.' + MEND))
new('Lay the Keel', ('that stops everything;', 'that stops arrows, shots of Echoes and enemies, but no cannonballs;'), ('hull instead.', 'hull instead.' + MEND))
new('Seal the Hull', ('hull. Sets', 'hull.' + MEND + ' Sets'))
new('High Reef', ('stops projectiles for 6s', 'stops arrows and shots of Echoes for 6s'))
new('All Is Well', ('Lights up 16 blocks for 8s: enemies in it are visible to all and blinded for 2s;', 'A sun hangs in the sky for 8s: enemies within 16 blocks glow for all to see and are blinded for 2s;'), ('fall on them.', 'fall on them. The ground itself stays dark.'))
new('Lamp Post', None, 'Arrows that miss leave a glow for 20s. It marks the place but does not light the ground.')
new('Follow the Lamp', None, 'Players of her crew within 8 blocks see in the dark.')
new('Smells Good', ('Allies', 'Friendly players')); new('Well Read', ('Allies', 'Friendly players')); new('Preserved', ('Effects of potions on allies', 'Good effects of potions on friendly players'))
new('Good Timber', ('of allies', 'of friendly players')); new('By Decree', ('Fluids never slow', 'Water never slows'))
new('Not One Sailor', ('left with 1 health.', 'left with 1 health, before a totem is used. Does not help against the void.'))
new('Castling', ('below 20% health.', 'below 20% health when an enemy is near and both stand on firm ground.'))
new('Improvise', None, 'Copies one passive skill of the nearest allied Echo at half strength, if it is about damage, speed or protection.')
new('Full Organ', ('enemies’ projectiles fall short.', 'enemies’ arrows fly half as fast. Ship weapons are not affected.'))
new('Fire on My Mark', ('A ship’s cannons fire along at the same target.', 'Aboard, up to four loaded guns that bear on the target fire along.'))
new('Field Notes', ('that she has fought before', 'that she has beaten before'), ('10% more.', '10% more. She remembers 40 kinds.'))
new('Drop Everything', ('six bags fall within 5 blocks,', 'six bags fall on enemies within 5 blocks,')); new('Read It Aloud', ('Allies who see it gain', 'Allies within 18 blocks gain')); new('Prop Wash', ('light enemies away', 'enemies with up to 40 health away')); new('Triangulate', ('show through walls for 5s', 'glow through walls for 5s, for everybody to see'))
RULES = 'The level counts up to 100. Bosses cannot be held, stunned, pushed or lifted, and are slowed by half as much. After a hold or stun an enemy is free for twice as long. Skills of allies together give at most 40% attack damage and attack speed, 30% speed and 50% protection; the same skill counts once.'
def reword():
    done = set()
    for n in NAMES.values():
        for m in n['skills']:
            c = CHANGES.get(m['name'])
            if not c: continue
            done.add(m['name'])
            if c[0] is None: m['text'] = c[1]; continue
            for a, b in c: assert a in m['text'], (m['name'], a, m['text']); m['text'] = m['text'].replace(a, b)
    assert done == set(CHANGES), set(CHANGES) - done
reword()
# keys for the language file: endlessocean.skill.<echo>.<0..2>.name and .text
def texts(): return {'endlessocean.skill.rules': RULES, **{f'endlessocean.skill.{k}.{i}.{w}': m[v] for k in ECHOES for i, m in enumerate(NAMES[k]['skills']) for w, v in (('name', 'name'), ('text', 'text'))}}
def check():
    assert len(ECHOES) == 60, len(ECHOES)
    for k, e in ECHOES.items():
        assert k in NAMES, k; n = NAMES[k]; assert len(e['skills']) == 3 == len(n['skills'])
        for s, m in zip(e['skills'], n['skills']):
            assert s['kind'] == m['kind'], (k, m['name']); s['id'] = re.sub(r"[^a-z0-9]+", '_', m['name'].lower().replace("’", '').replace("'", '')).strip('_')
            t = m['text']; c = re.search(r'Cooldown: (?:once )?(\d+)s', t)
            if s['kind'] == 'active': assert c and int(c[1]) == s['cooldown'], (k, t)
            # every damage formula of the text has to be in the data
            for p, l in re.findall(r'\((\d+)% \+ level × ([\d.]+)%\)', t): assert f'[{p}, {l}]' in json.dumps(s).replace('.0]', ']'), (k, m['name'], p, l, json.dumps(s['steps']))
def data():
    out = collections.OrderedDict()
    for k, e in ECHOES.items():
        cs = [COLOURS[c.lower()] for c in NAMES[k]['colours']]; out[k] = dict(name=NAMES[k]['name'], colours=cs, basic=e['basic'], skills=[dict(id=s['id'], **{a: b for a, b in s.items() if a != 'id'}) for s in e['skills']])
    return out
def table():
    users = collections.OrderedDict((b, []) for b in BLOCKS); special = []
    for k, e in ECHOES.items():
        for s, m in zip(e['skills'], NAMES[k]['skills']):
            for d in dict.fromkeys(x['do'] for x in s['steps']):
                if d in users: users[d].append(m['name'])
            if s.get('special'): special.append((m['name'], NAMES[k]['name'], SPECIAL[s['special']]))
    L_ = ['# The skills of the pirate Echoes', '', 'Written by `tools/echoes/skills.py`; change the data there, not here. 180 skills, %d building blocks (15 for active skills, 15 for passive ones), %d skills with a piece of their own. Many skills use two blocks.' % (len(BLOCKS), len(special)), '',
          '## Building blocks', '| Block | What it does | Parameters | Look | Sound | Skills | Used by |', '|---|---|---|---|---|---|---|']
    for b, (kind, what, par, look, snd) in BLOCKS.items(): L_.append(f"| `{b}` {'active' if kind == 'a' else 'passive'} | {what} | {par.replace(' ', ', ')} | {look} | {snd} | {len(users[b])} | {', '.join(users[b])} |")
    L_ += ['', '**On a hit** any block can carry: damage, push, pull, stun, hold, freeze, slip, lift, slow, burn, bleed, sting, weaker blows, more damage taken, blind, taunt, glow. **On allies:** health, better values for a time, end of harmful effects, extra hearts, mended hull.', '',
           '## A piece of their own', '| Skill | Echo | Why |', '|---|---|---|'] + [f'| {a} | {b} | {c} |' for a, b, c in special] + ['', 'Every active skill has a look of its own, put together in the data from %d shapes and %d small figures, all made of glowing cubes' % (len({l['s'] for e in data().values() for s in e['skills'] for l in s.get('look', [])}), len({l.get('fig') for e in data().values() for s in e['skills'] for l in s.get('look', [])} - {None})) + '.', '',
           '## Rules for all', RULES, '', '## What cannot be built as written', 'The texts in the game say what was built.', '', '| Skills | Trouble | Built instead |', '|---|---|---|'] + [f'| {a} | {b} | {c} |' for a, b, c in ISSUES] + ['', '## All skills', '| No. | Echo | Skill | Blocks | Sound | Text |', '|---|---|---|---|---|---|']
    for i, (k, e) in enumerate(ECHOES.items(), 1):
        for s, m in zip(e['skills'], NAMES[k]['skills']): L_.append(f"| {i} | {NAMES[k]['name']} | **{m['name']}** ({s['kind']}) | {', '.join(dict.fromkeys(x['do'] for x in s['steps']))} | {s.get('sound', '')} | {m['text']} |")
    return '\n'.join(L_) + '\n', users
if __name__ == '__main__':
    check(); d = data(); p = os.path.join(ROOT, 'src/main/resources/data/endlessocean/echo_skills.json'); os.makedirs(os.path.dirname(p), exist_ok=True); open(p, 'w').write('{\n' + ',\n'.join(json.dumps(k) + ':' + json.dumps(v, ensure_ascii=False, separators=(',', ':')) for k, v in d.items()) + '\n}\n')
    t, u = table(); q = os.path.join(ROOT, 'docs/atm10/echoes/SKILLS.md'); os.makedirs(os.path.dirname(q), exist_ok=True); open(q, 'w').write(t)
    print({b: len(x) for b, x in u.items()}); print(len(json.dumps(d)), 'bytes;', len({l['s'] for e in d.values() for s in e['skills'] for l in s.get('look', [])}), 'shapes;', len({l.get('fig') for e in d.values() for s in e['skills'] for l in s.get('look', [])} - {None}), 'figures;', sorted({s['sound'] for e in d.values() for s in e['skills'] if s.get('sound')}))
