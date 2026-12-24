"""Fetches All the Mods 10 Aeronautics for testing on the CI machine only. Nothing fetched is ever published.

fetch_pack.py CACHE SERVER   downloads the pack (kept in CACHE) and lays out its server side in SERVER
"""
import concurrent.futures as cf, io, json, os, re, shutil, sys, time, tomllib, urllib.parse, urllib.request, zipfile
PACK, FILE = 1644918, 9366703
UA = {'User-Agent': 'Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36', 'Accept': '*/*'}
HERE = os.path.dirname(os.path.abspath(__file__))

def get(u, tries=4):
    for n in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(u, headers=UA), timeout=180) as r: return r.geturl(), r.read()
        except Exception as e:
            if n == tries - 1: raise
            time.sleep(2 + 5 * n)

def fetch(pid, fid, into):
    """One CurseForge file, named after itself; a finished download leaves a note so that the next run skips it."""
    note = f'{into}/{fid}.name'
    if os.path.exists(note):
        p = f'{into}/{open(note).read()}'
        if os.path.exists(p): return p
    url, b = get(f'https://www.curseforge.com/api/v1/mods/{pid}/files/{fid}/download')
    name = os.path.basename(urllib.parse.unquote(urllib.parse.urlparse(url).path))
    if b[:2] != b'PK': raise IOError(f'{pid}/{fid} is not an archive: {b[:60]!r} from {url}')
    if not name.endswith(('.jar', '.zip')): name = f'{fid}.jar'
    p = f'{into}/{name}'; open(p + '.part', 'wb').write(b); os.replace(p + '.part', p); open(note, 'w').write(name); return p

def unpack(z, prefix, to):
    for n in z.namelist():
        if not n.startswith(prefix) or n.endswith('/'): continue
        p = os.path.normpath(os.path.join(to, n[len(prefix):]))
        if not p.startswith(os.path.normpath(to) + os.sep): continue
        os.makedirs(os.path.dirname(p), exist_ok=True); open(p, 'wb').write(z.read(n))

def ids(jar):
    try:
        t = tomllib.loads(zipfile.ZipFile(jar).read('META-INF/neoforge.mods.toml').decode('utf-8-sig', 'replace')); return [m['modId'] for m in t.get('mods', [])]
    except Exception: return []

def server_pack(cache):
    """The pack's own server download, when it has one: the best word on which mods belong on a server."""
    for u in (f'https://www.curseforge.com/api/v1/mods/{PACK}/files/{FILE}/additional-files', f'https://www.curseforge.com/api/v1/mods/{PACK}/files/{FILE}'):
        try: r = json.loads(get(u, 2)[1])
        except Exception as e: print('  no answer from', u, e); continue
        print('  ', u, json.dumps(r)[:700]); d = r.get('data') or []; d = d if isinstance(d, list) else [d]
        for f in d:
            i = f.get('id') if f.get('id') != FILE else f.get('serverPackFileId') or f.get('additionalServerPackFilesId')
            if i:
                try: return fetch(PACK, i, cache)
                except Exception as e: print('   server pack not fetched', e)
    return None

def main(cache, server):
    os.makedirs(cache, exist_ok=True); os.makedirs(server + '/mods', exist_ok=True)
    z = zipfile.ZipFile(fetch(PACK, FILE, cache)); m = json.loads(z.read('manifest.json')); print('pack', m['name'], m['version'], m['minecraft'], len(m['files']), 'files')
    got, bad = [], []
    def one(f):
        try: return f, fetch(f['projectID'], f['fileID'], cache), None
        except Exception as e: return f, None, str(e)
    with cf.ThreadPoolExecutor(12) as ex:
        for f, p, e in ex.map(one, m['files']): (got.append(p) if p else bad.append((f, e)))
    print('downloaded', len(got), 'missing', len(bad)); [print('  MISSING', f['projectID'], f['fileID'], e) for f, e in bad]
    s = server_pack(cache); over = m.get('overrides', 'overrides')
    unpack(z, over + '/', server); keep = None
    if s:
        sz = zipfile.ZipFile(s); names = [n for n in sz.namelist() if re.search(r'(^|/)mods/[^/]+\.jar$', n)]
        print('server pack', os.path.basename(s), len(sz.namelist()), 'entries', len(names), 'mods'); print('  top level', sorted({n.split('/')[0] for n in sz.namelist()})[:40])
        if len(names) > 100: keep = {os.path.basename(n) for n in names}
        for n in sz.namelist():
            if re.search(r'(^|/)(user_jvm_args\.txt|startserver\.sh|variables\.txt)$', n): print('--', n); print(sz.read(n).decode('utf-8', 'replace')[:1500])
    left, put = [], 0
    drop = {l.split('#')[0].strip() for l in open(HERE + '/pack-client-only.txt')} - {''}
    for p in got:
        n = os.path.basename(p)
        if n.endswith('.zip'): left.append((n, 'not a mod (resource or shader pack)')); continue
        mods = ids(p)
        if keep is not None and n not in keep: left.append((n, 'not in the server pack')); continue
        if set(mods) & drop: left.append((n, 'client only')); continue
        os.link(p, f'{server}/mods/{n}') if not os.path.exists(f'{server}/mods/{n}') else None; put += 1
    if keep: print('in the server pack but not in the manifest:', sorted(keep - {os.path.basename(p) for p in got}))
    print('server mods', put, 'left out', len(left)); [print('  LEFT OUT', n, '-', w) for n, w in sorted(left)]

if __name__ == '__main__': main(sys.argv[1], sys.argv[2])
