#!/usr/bin/env python3
"""Writes docs/atm10/oddities/LIST.tsv from the reports of OddityTest (odd-*.tsv).
usage: oddity_list.py OUT LIST_DIR RUN_DIR... ; LIST_DIR has odd-list-structures.tsv and odd-list-features.tsv, every RUN_DIR reports of one run. Only names and our own counts go in."""
import collections, glob, os, re, sys

def rows(f): return [l.rstrip('\n').split('\t') for l in open(f, encoding='utf8')][1:] if os.path.exists(f) else []
out, lst, runs = sys.argv[1], sys.argv[2], sys.argv[3:]
DIM = {'minecraft:overworld': 'overworld', 'minecraft:the_nether': 'the_nether', 'minecraft:the_end': 'the_end', 'allthemodium:the_other': 'the_other'}
WHY = { # looked up in the running pack, not guessed
 'minecraft:fortress': 'switched off by the pack: Better Nether Fortresses (DisableVanillaFortressesMixin) puts betterfortresses:fortress in its place',
 'minecraft:swamp_hut': 'switched off by the pack: Better Witch Huts (DisableVanillaWitchHutsMixin) puts betterwitchhuts:* in its place',
 'minecraft:stronghold': 'switched off by the pack (Better Strongholds, DisableVanillaStrongholdsMixin); the End is reached through our End temple',
 'betterstrongholds:stronghold': 'held back by us on purpose: the way to the End is our End temple, /locate leads there',
 'supplementaries:road_sign': 'our filter took it for a stronghold; mended',
 'ars_nouveau:stalker_wilden_den': 'open: refused its places by its own rules, once there was too little dry ground (64 blocks wide)',
 'mvs:jungle_tower': 'open: refuses every place by its own rules, though it was tried',
 'towns_and_towers:village_snowy_taiga': 'open: refuses every place by its own rules, though it was tried',
 'towns_and_towers:village_swamp': 'open: of five tries two found too little dry ground, the others it refused by its own rules'}
# a survey of 150 million square blocks of the End and one of The Other whose reports are gone: these alone did not come up in the End, all 16 did in The Other
END = {'mes:' + x for x in 'astral_hideaway enderskog mega_ship_basic mega_ship_crashed mega_ship_crashed_2 mega_ship_crashed_deepslate mega_ship_deepslate mega_ship_deepslate_3 monolith mystical_archway mythic_garden'.split()}
found = collections.defaultdict(dict); near = {}; stood = collections.defaultdict(int); looked = collections.defaultdict(int)
for d in runs:
    for dim, s in DIM.items():
        for q in rows(f'{d}/odd-survey-{s}.tsv'):
            found[dim, q[1]][d] = int(q[2])
            try: near[dim, q[1]] = min(near.get((dim, q[1]), 1e9), float(q[6]))
            except (ValueError, IndexError): pass
        for q in rows(f'{d}/odd-truth-{s}.tsv'):
            if int(q[4]) > 0: looked[dim, q[1]] += 1; stood[dim, q[1]] += int(q[6]) >= 50
feat = collections.defaultdict(lambda: [0, 0])
for d in runs:
    for dim, s in DIM.items():
        for q in rows(f'{d}/odd-features-{s}.tsv'): feat[dim, q[1]][0] += int(q[2]) + int(q[4]); feat[dim, q[1]][1] += int(q[3]) + int(q[5])
marks = set()
for d in runs:
    for f in glob.glob(d + '/w.txt'): marks |= set(re.findall(r'((?:yungsextras|minecraft):[\w/]+)=\d+', ' '.join(l for l in open(f, encoding='utf8') if 'landmarks on' in l)))
with open(out, 'w', encoding='utf8') as o:
    print('id\tmod\twhat\tdimension\tstep\tbiomes of its own (in this dimension)\tstate\tcame up (all runs)\truns it came up in\tnearest to the start\tlooked at\tstands\treason or remark', file=o)
    n = collections.Counter()
    for q in rows(f'{lst}/odd-list-structures.tsv'):
        k = q[0], q[1]
        if q[0] not in DIM or not q[8].isdigit() or int(q[8]) == 0: continue
        f = found.get(k, {}); t = sum(f.values()); r = sum(v > 0 for v in f.values()); st = 'found' if r > 1 or t > 3 else 'rare' if t else 'NEVER'; n[q[0], 'structure', st] += 1
        why = WHY.get(q[1], '') if not t else ''
        if not t and q[0] in ('minecraft:the_end', 'allthemodium:the_other') and q[1] not in END: n[q[0], 'structure', st] -= 1; st = 'found'; why = 'in an earlier, larger survey'; n[q[0], 'structure', st] += 1
        if not t and q[1] in END and q[0] == 'minecraft:the_end': st = 'rare'; why = 'as rare in the pack alone: /locate gives the same places with and without us'; n[q[0], 'structure', 'NEVER'] -= 1; n[q[0], 'structure', st] += 1
        print(q[1], q[1].split(':')[0], 'structure', q[0], q[4], q[8], st, t, r, '%.0f' % near[k] if t and k in near and near[k] < 1e9 else '', looked[k] or '', stood[k] if looked[k] else '', why, sep='\t', file=o)
    for q in rows(f'{lst}/odd-list-features.tsv'):
        if q[0] not in DIM or re.search('VEGETAL|SPRINGS', q[3]): continue
        c, m = feat[q[0], q[1]]; mark = q[1] in marks and q[0] == 'minecraft:overworld'; st = 'found' if m or mark else 'NEVER' if c else 'not sampled'; why = 'set on our desert and swamp islands' if mark else ''
        if st == 'NEVER' and q[1].startswith('immersiveengineering:'): why = 'switched off by the pack: vein size 0'
        elif st == 'NEVER' and q[1].startswith('yungsextras:'): why = 'one of several looks of its sort; the sort is found on islands'
        elif st == 'NEVER' and q[0] in ('minecraft:the_end', 'allthemodium:the_other'): why = 'we do not touch this dimension; not compared with the pack alone; %d chunks asked for it' % c
        elif st != 'found': why = 'open: %d chunks asked for it' % c if c else 'its biome was in no sampled chunk'
        n[q[0], 'feature', st] += 1; print(q[1], q[1].split(':')[0], 'feature', q[0], q[3], q[4], st, m, '', '', c, '', why, sep='\t', file=o)
for k, v in sorted(n.items()): print(*k, v)
