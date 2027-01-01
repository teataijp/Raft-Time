"""Fetches client mods and shader packs from Modrinth for one test run on the CI machine. Never committed, never republished.

fetch_client.py DIR NAME...   sodium and iris in the versions of the pack; any other name is a shader pack, newest release for 1.21.1
fetch_client.py DIR pack all|ID,ID...   the pack's own jars (ci/pack-mods.json) as far as Modrinth has the very same file, or only these and what they need
"""
import hashlib, json, os, sys, urllib.request
PINNED = {'sodium': '1757289be21ed18db5b0d90703fa3db1b2de5693', 'iris': '1bd129cf7bce65d6b1c0543045f0620c98a0f885'}
get = lambda u: urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'mod-test-ci'}), timeout=90).read()
to = sys.argv[1]; os.makedirs(to, exist_ok=True)
def pack(want):
    import io, re, tomllib, zipfile
    HERE = {'sable', 'cataclysm', 'benssharks', 'geckolib', 'lionfishapi', 'curios', 'echo_warrior', 'endlessocean', 'minecraft', 'neoforge', 'java', 'fml', 'javafml'} # the development run brings these itself
    here = os.path.dirname(os.path.abspath(__file__)); L = json.load(open(here + '/pack-mods.json')); known = {}
    for i in range(0, len(L), 100): known |= json.loads(urllib.request.urlopen(urllib.request.Request('https://api.modrinth.com/v2/version_files', data=json.dumps({'hashes': [m['sha1'] for m in L[i:i + 100]], 'algorithm': 'sha1'}).encode(), headers={'User-Agent': 'mod-test-ci', 'Content-Type': 'application/json'}), timeout=90).read())
    def read(b): # ids it brings, nested ones too, and ids it cannot do without
        ids, need = set(), set(); z = zipfile.ZipFile(io.BytesIO(b))
        for n in z.namelist():
            if n == 'META-INF/neoforge.mods.toml':
                try: t = tomllib.loads(z.read(n).decode('utf8', 'replace'))
                except tomllib.TOMLDecodeError as x: print('unreadable', x); continue
                ids |= {m['modId'] for m in t.get('mods', []) if 'modId' in m}; need |= {t['modLoader']} - {'javafml', 'lowcodefml'} if t.get('modLoader') else set()
                D = t.get('dependencies', {}); D = D if isinstance(D, list) else [x for d in D.values() if isinstance(d, list) for x in d]; need |= {x['modId'] for x in D if isinstance(x, dict) and 'modId' in x and str(x.get('type', 'required')).lower() == 'required' and x.get('mandatory', True)}
            elif n.startswith('META-INF/jarjar/') and n.endswith('.jar'): i, _ = read(z.read(n)); ids |= i
        need -= ids; return ids, need
    J = {}
    for m in L:
        v = known.get(m['sha1']); 
        if not v or m['id'] in HERE: continue
        f = next(f for f in v['files'] if f['hashes']['sha1'] == m['sha1']); b = get(f['url']); assert hashlib.sha1(b).hexdigest() == m['sha1']; i, n = read(b); J[m['jar']] = (i | {m['id'] or m['jar'].split('-')[0].lower()}, n); open(os.path.join(to, os.path.basename(m['jar'])), 'wb').write(b)
    print(len(L), 'in the pack,', len(J), 'fetched; not on Modrinth:', ' '.join(str(m['id']) for m in L if m['sha1'] not in known))
    def drop(j, why): print('left out', j, why); os.remove(os.path.join(to, os.path.basename(j))); del J[j]
    while True:
        have = HERE.union(*(i for i, _ in J.values())); bad = [(j, n - have) for j, (_, n) in J.items() if n - have]
        if not bad: break
        for j, w in bad: drop(j, 'needs ' + ' '.join(w))
    if want != 'all':
        keep, todo = set(), want.split(',')
        while todo:
            w = todo.pop(); f = [j for j, (i, _) in J.items() if w in i]
            if not f and w not in HERE: print('no', w)
            for j in f[:1]:
                if j not in keep: keep.add(j); todo += J[j][1]
        for j in [j for j in J if j not in keep]: os.remove(os.path.join(to, os.path.basename(j))); del J[j]
    print('mods in this run', len(J)); print('\n'.join('  ' + j for j in J))
if sys.argv[2] == 'pack': pack(sys.argv[3]); sys.exit()
for n in sys.argv[2:]:
    if n in PINNED: v = json.loads(get('https://api.modrinth.com/v2/version_file/' + PINNED[n])); f = next(f for f in v['files'] if f['hashes']['sha1'] == PINNED[n])
    else:
        all = json.loads(get(f'https://api.modrinth.com/v2/project/{n}/version')); fit = [v for v in all if '1.21.1' in v['game_versions'] and v['version_type'] == 'release'] or all
        v = fit[0]; f = next((f for f in v['files'] if f['primary']), v['files'][0])
    b = get(f['url']); assert hashlib.sha1(b).hexdigest() == f['hashes']['sha1'], n
    name = f['filename'] if n in PINNED else n + '.zip'; open(os.path.join(to, name), 'wb').write(b); print(n, v['version_number'], f['filename'], len(b))
