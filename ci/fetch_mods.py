"""Fetches mods from Modrinth for one test on the CI machine, with the mods they cannot do without. Never committed, never republished, never in our jar.

fetch_mods.py DIR NAME...   NAME is a Modrinth project, or project:VERSION-ID for one certain file. Newest release for NeoForge 1.21.1 otherwise; its version and fingerprint are printed.
"""
import hashlib, json, os, sys, urllib.parse, urllib.request
API = 'https://api.modrinth.com/v2/'; get = lambda u: urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'mod-test-ci'}), timeout=90).read()
to = sys.argv[1]; os.makedirs(to, exist_ok=True); have = set(); todo = list(sys.argv[2:])
HERE = {'geckolib', 'curios', 'sable', 'l_enders-cataclysm', 'lionfish-api', 'bens-sharks'} # the development run brings these itself
while todo:
    n, _, v = todo.pop(0).partition(':'); p = json.loads(get(API + 'project/' + n))
    if p['id'] in have or p['slug'] in HERE: continue
    if v: V = json.loads(get(API + 'version/' + v))
    else:
        L = json.loads(get(API + f"project/{n}/version?" + urllib.parse.urlencode({'loaders': '["neoforge"]', 'game_versions': '["1.21.1"]'})))
        if not L: sys.exit(f'{n}: no file for NeoForge 1.21.1')
        V = next((x for x in L if x['version_type'] == 'release'), L[0])
    have.add(V['project_id']); f = next((f for f in V['files'] if f['primary']), V['files'][0]); b = get(f['url']); h = hashlib.sha1(b).hexdigest(); assert h == f['hashes']['sha1'], n
    open(os.path.join(to, os.path.basename(f['filename'])), 'wb').write(b); print('fetched', n, V['version_number'], V['id'], f['filename'], len(b), 'sha1', h)
    for d in V['dependencies']:
        if d['dependency_type'] == 'required' and d.get('project_id') and d['project_id'] not in have: todo.append(d['project_id'] + (':' + d['version_id'] if d.get('version_id') else ''))
