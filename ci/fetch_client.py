"""Fetches client mods and shader packs from Modrinth for one test run on the CI machine. Never committed, never republished.

fetch_client.py DIR NAME...   sodium and iris in the versions of the pack; any other name is a shader pack, newest release for 1.21.1
"""
import hashlib, json, os, sys, urllib.request
PINNED = {'sodium': '1757289be21ed18db5b0d90703fa3db1b2de5693', 'iris': '1bd129cf7bce65d6b1c0543045f0620c98a0f885'}
get = lambda u: urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'mod-test-ci'}), timeout=90).read()
to = sys.argv[1]; os.makedirs(to, exist_ok=True)
for n in sys.argv[2:]:
    if n in PINNED: v = json.loads(get('https://api.modrinth.com/v2/version_file/' + PINNED[n])); f = next(f for f in v['files'] if f['hashes']['sha1'] == PINNED[n])
    else:
        all = json.loads(get(f'https://api.modrinth.com/v2/project/{n}/version')); fit = [v for v in all if '1.21.1' in v['game_versions'] and v['version_type'] == 'release'] or all
        v = fit[0]; f = next((f for f in v['files'] if f['primary']), v['files'][0])
    b = get(f['url']); assert hashlib.sha1(b).hexdigest() == f['hashes']['sha1'], n
    name = f['filename'] if n in PINNED else n + '.zip'; open(os.path.join(to, name), 'wb').write(b); print(n, v['version_number'], f['filename'], len(b))
