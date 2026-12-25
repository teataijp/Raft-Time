#!/usr/bin/env python3
"""What an hour at sea brings a crew in 2.x, rolled from the loot tables the game itself uses. Run from the project root.
The assumptions about play are in P; they are guesses, not recorded play. Measure real play and change them there."""
import json, random, statistics as S
D = 'src/main/resources/data/endlessocean/loot_table/'
P = dict(crate_minutes=(20, 30), crates_missed=.25,   # crateMinMinutes, crateMaxMinutes; share of crates sailed past unseen
         net_minutes=4, nets=4,                        # netMinutes; more than four nets catch no more than four
         under_way=.55,                                # share of a session spent sailing; the rest is islands, building, fights
         hours=2)
def load(p): return json.load(open(D + p.split(':')[-1] + '.json'))
def num(v, r): return v if isinstance(v, (int, float)) else r.randint(int(v['min']), int(v['max']))
def roll(t, r, out, rare=False):
    for pool in load(t)['pools'] if isinstance(t, str) else t['pools']:
        # without the pack its tags are empty, and entries of an empty tag do not exist
        e = [x for x in pool['entries'] if x['type'] != 'minecraft:tag']
        for _ in range(num(pool['rolls'], r)):
            x = r.choices(e, [q.get('weight', 1) for q in e])[0]
            if x['type'] == 'minecraft:empty': continue
            if x['type'] == 'minecraft:loot_table': roll(x['value'], r, out, True); continue
            n = 1
            for f in x.get('functions', []):
                if f['function'] == 'minecraft:set_count': n = num(f['count'], r)
            k = x['name'].split(':')[1]; k = 'planks' if k.endswith('_planks') else 'logs' if k.endswith('_log') else k
            out[k] = out.get(k, 0) + n
            if rare: out['* treasures'] = out.get('* treasures', 0) + 1
def session(r):
    out = {}; sail = P['hours'] * 60 * P['under_way']; t = r.uniform(*P['crate_minutes']); crates = 0
    while t < sail:
        if r.random() > P['crates_missed']: crates += 1; roll('floating/crate', r, out)
        t += r.uniform(*P['crate_minutes'])
    haul = {}
    for _ in range(int(sail * 60 / 5)):
        for _ in range(P['nets']):
            if r.random() < 5 / 60 / P['net_minutes']: roll('gameplay/net', r, haul)
    return crates, out, haul
if __name__ == '__main__':
    r = random.Random(1); x = [session(r) for _ in range(2000)]; c = [a for a, _, _ in x]
    print(f"{P['hours']} hours of play, {P['under_way']:.0%} of it under way, four nets: {S.mean(c):.1f} crates opened (none in {sum(a == 0 for a in c) / len(c):.0%} of sessions, most {max(c)})")
    for name, i in (('Crates', 1), ('Nets', 2)):
        keys = {k for a in x for k in a[i]}; m = {k: S.mean(a[i].get(k, 0) for a in x) for k in keys}
        print(name + ': ' + ', '.join(f'{k} {v:.1f}' for k, v in sorted(m.items(), key=lambda q: -q[1]) if v >= .15))
