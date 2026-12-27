"""Fetches mods from Modrinth with everything they need, for one recording on the CI machine. Never committed, never republished.
fetch_film.py mods DIR SLUG...      newest NeoForge 1.21.1 version of each, and of each library it requires
fetch_film.py profile PACK.zip NAME writes the options of a shader pack's profile beside it"""
import hashlib, json, os, re, sys, urllib.parse, urllib.request, zipfile
get = lambda u: urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'mod-test-ci'}), timeout=120).read()
if sys.argv[1] == 'mods':
    d = sys.argv[2]; os.makedirs(d, exist_ok=True); todo = list(sys.argv[3:]); seen = {'8BmcQJ2H'} # GeckoLib is here already
    while todo:
        p = todo.pop(0); q = urllib.parse.urlencode({'loaders': '["neoforge"]', 'game_versions': '["1.21.1"]'}); v = json.loads(get(f'https://api.modrinth.com/v2/project/{p}/version?{q}'))
        if not v or v[0]['project_id'] in seen: continue
        v = v[0]; seen.add(v['project_id']); f = next((f for f in v['files'] if f['primary']), v['files'][0]); b = get(f['url']); assert hashlib.sha1(b).hexdigest() == f['hashes']['sha1']
        open(os.path.join(d, os.path.basename(f['filename'])), 'wb').write(b); print(p, v['version_number'], f['filename'], len(b)); todo += [x['project_id'] for x in v['dependencies'] if x['dependency_type'] == 'required' and x['project_id']]
else:
    z = zipfile.ZipFile(sys.argv[2]); s = z.read(next(n for n in z.namelist() if n.endswith('shaders/shaders.properties'))).decode('utf8', 'replace').replace('\\\r\n', ' ').replace('\\\n', ' ')
    for n in z.namelist():
        if n.endswith('lib/common.glsl'): print('settings', re.findall(r'#define ((?:LIGHTSHAFT|UNDERWATER|WATER)\w*) +([-\d.]+)[ \t]*(?://\[?([-\d. ]+))?', z.read(n).decode('utf8', 'replace')))
    prof = {m[1]: m[2].split() for m in re.finditer(r'^\s*profile\.(\w+)\s*=\s*(.*)$', s, re.M)}; print('profiles', list(prof)); out = {}
    def put(n):
        for o in prof[n]:
            if o.startswith('profile.'): put(o[8:])
            elif o.startswith('!'): out[o[1:]] = 'false'
            elif '=' in o or ':' in o: k, x = re.split('[=:]', o, maxsplit=1); out[k] = x
            else: out[o] = 'true'
    put(sys.argv[3]); 
    for a in sys.argv[4:]: k, x = a.split('='); out[k] = x
    open(sys.argv[2] + '.txt', 'w').write(''.join(f'{k}={x}\n' for k, x in out.items())); print(out)
