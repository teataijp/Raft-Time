"""Lays out the server of All the Mods 10 Aeronautics 0.8.0 for testing, on the CI machine only. Nothing fetched is ever published.

fetch_pack.py SERVER   the pack's own server download (its mods, configs and scripts exactly as the makers ship them)
"""
import json, os, re, sys, time, urllib.request, zipfile
PACK, CLIENT, SERVER = 1644918, 9366703, 9366712
UA = {'User-Agent': 'Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36', 'Accept': '*/*'}

def get(fid, to):
    for n in range(5):
        try:
            with urllib.request.urlopen(urllib.request.Request(f'https://www.curseforge.com/api/v1/mods/{PACK}/files/{fid}/download', headers=UA), timeout=180) as r, open(to, 'wb') as f:
                while b := r.read(1 << 20): f.write(b)
            return zipfile.ZipFile(to)
        except Exception as e:
            if n == 4: raise
            print('again after', e); time.sleep(5 + 10 * n)

to = os.path.normpath(sys.argv[1]); os.makedirs(to, exist_ok=True)
c = get(CLIENT, '/tmp/client.zip'); m = json.loads(c.read('manifest.json')); s = get(SERVER, '/tmp/server.zip')
print('pack', m['name'], m['version'], m['minecraft'], 'client files', len(m['files']))
for n in s.namelist():
    p = os.path.normpath(os.path.join(to, n))
    if n.endswith('/') or not p.startswith(to + os.sep): continue
    os.makedirs(os.path.dirname(p), exist_ok=True); open(p, 'wb').write(s.read(n))
mods = sorted(f for f in os.listdir(to + '/mods') if f.endswith('.jar')); print('server mods', len(mods)); print('\n'.join('  ' + x for x in mods))
os.remove('/tmp/client.zip'); os.remove('/tmp/server.zip')
