"""Runs the pack server for the tests.

pack_run.py boot DIR LOG SECONDS [stop]   one boot; with 'stop' the server is asked to stop once it is up. Mods that turn out to be client only are set aside and the boot is tried again.
pack_run.py mixins DIR OUT                which of the pack's mixins touch the classes ours touch
pack_run.py summary DIR                   one page with everything that matters, summary.txt
pack_run.py compare DIR                   the ocean's tables beside the plain pack's, as gaps.txt
"""
import glob, json, os, re, shutil, subprocess, sys, threading, time, zipfile

def say(*a):
    print(*a, flush=True); print(*a, file=open('/tmp/o/boots.txt', 'a'))

CUT = '/tmp/pack-cut' # left behind by a start that ran out of time

# console commands for a server without any test switch: land and sea of both oceans kept loaded, storms and all
SOAK = ['forceload add -96 -96 95 95', 'execute in minecraft:the_nether run forceload add -64 -64 63 63', 'list', 'time set night', 'weather thunder 6000', 'locate structure #minecraft:village', 'locate structure minecraft:monument', 'tick query']
if os.environ.get('SAY'): SOAK = os.environ['SAY'].split(';')

def once(d, log, secs, stop, soak=0):
    reports = set(glob.glob(d + '/crash-reports/*'))
    left = int(os.environ.get('DEADLINE', time.time() + 1e6)) - time.time()
    if left < 260: say('SKIPPED', os.path.basename(log), 'no time left on this machine'); return True
    secs = min(secs, left)
    if '-again' in log and os.path.exists(CUT): say('SKIPPED', os.path.basename(log), 'the start before it ran out of time, so there is nothing to look at'); return True
    if os.path.exists(CUT): os.remove(CUT)
    t0 = time.time(); p = subprocess.Popen(['./run.sh', 'nogui'], cwd=d, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, start_new_session=True)
    st = {'up': None, 'mem': 0, 'last': t0}; end = t0 + secs
    def rss():
        n = 0
        for q in subprocess.run(['pgrep', '-g', str(p.pid), 'java'], capture_output=True, text=True).stdout.split():
            try: n += sum(int(x) for x in re.findall(r'Vm(?:RSS|Swap):\s+(\d+)', open(f'/proc/{q}/status').read()))
            except OSError: pass
        return n >> 10
    def dump():
        for q in subprocess.run(['pgrep', '-f', 'java.*nogui'], capture_output=True, text=True).stdout.split():
            with open(log + '.jstack', 'ab') as f: subprocess.run(['jstack', q], stdout=f, stderr=subprocess.DEVNULL)
    def watch():
        while p.poll() is None:
            st['mem'] = max(st['mem'], rss())
            if time.time() - st['last'] > 240: st['last'] = time.time(); dump(); print('silent for four minutes', flush=True)
            if time.time() > end - 100 and not st.get('d'):
                # out of time: ask it to stop, so that the world is saved, and say that this boot did not finish
                st['d'] = 1; dump(); open(CUT, 'w').write(log); print('OUT OF TIME, stopping', log, flush=True)
                try: p.stdin.write(b'stop\n'); p.stdin.flush()
                except OSError: pass
            if time.time() > end: print('TIMEOUT', log, flush=True); os.killpg(p.pid, 9); return
            if soak and st['up'] and not st.get('asked'):
                if not st.get('told'):
                    st['told'] = 1
                    for c in SOAK: p.stdin.write((c + '\n').encode())
                    p.stdin.flush()
                if time.time() - t0 - st['up'] > soak: st['asked'] = time.time(); p.stdin.write(b'stop\n'); p.stdin.flush()
            time.sleep(3)
    threading.Thread(target=watch, daemon=True).start()
    with open(log, 'wb') as f:
        for l in p.stdout:
            f.write(l); f.flush(); st['last'] = time.time()
            if st['up'] is None and b'Done (' in l:
                st['up'] = time.time() - t0; print(f'up after {st["up"]:.0f} s', flush=True)
                if stop: p.stdin.write(b'stop\n'); p.stdin.flush()
            if re.search(rb'TEST\] (FAIL|DONE)', l): print(l.decode('utf8', 'replace').strip()[-400:], flush=True)
    p.wait(); say(os.path.basename(log), 'exit', p.returncode, f'after {time.time() - t0:.0f} s, up after {st["up"] or -1:.0f} s, at most {st["mem"]} MB of memory')
    if soak:
        t = open(log, errors='replace').read(); new = set(glob.glob(d + '/crash-reports/*')) - reports; res = []
        def check(n, ok, why): res.append(ok); s = f"[SOAKTEST] {'ok  ' if ok else 'FAIL'} {n}: {why}"; print(s, flush=True); print(s, file=open(log, 'a'))
        check('server came up without a test switch', st['up'] is not None, f"{st['up'] or -1:.0f} s"); check('it ran and stopped cleanly', p.returncode == 0 and 'All dimensions are saved' in t, f'exit {p.returncode}, stopping took {time.time() - st.get("asked", time.time()):.0f} s'); check('no crash report', not new, ' '.join(new)); check('no error names us', not re.search(r'(?m)^.*(ERROR|FATAL).*(raftime|endlessocean|Isles).*$|^\s+at com\.raftime', t), '')
        s = f'[SOAKTEST] DONE {len(res)} checks, {res.count(False)} failed'; print(s, flush=True); print(s, file=open(log, 'a')); return st['up'] is not None

def culprit(d, log):
    """Jars to set aside: those that the loader blames for touching the client's classes."""
    t = open(log, errors='replace').read()
    for c in sorted(glob.glob(d + '/crash-reports/*.txt'), key=os.path.getmtime)[-1:]: t += open(c, errors='replace').read()
    bad = set()
    if re.search(r'invalid dist DEDICATED_SERVER|net/minecraft/client|net\.minecraft\.client|org/lwjgl', t):
        bad |= set(re.findall(r'\(([a-z0-9_]+)\) (?:has failed to load|encountered an error)', t)) | set(re.findall(r'Mod(?: ID)?: ([a-z0-9_]+)', t)) | set(re.findall(r'modid (\w+) encountered', t))
    return {m for m in bad if m not in ('minecraft', 'neoforge', 'endlessocean')}

def boot(d, log, secs, stop):
    for n in range(8):
        if once(d, log, secs, stop): return 0
        if not stop: return 1
        shutil.copy(log, f'{log}.try{n}'); bad = culprit(d, log); hit = []
        for j in glob.glob(d + '/mods/*.jar'):
            try: ids = re.findall(r'modId\s*=\s*"([^"]+)"', zipfile.ZipFile(j).read('META-INF/neoforge.mods.toml').decode('utf8', 'replace').split('[[dependencies')[0])
            except Exception: continue
            if set(ids) & bad: hit.append(j)
        print('did not come up; blamed', sorted(bad), 'set aside', [os.path.basename(h) for h in hit], flush=True)
        if not hit: return 1
        os.makedirs(d + '/aside', exist_ok=True); [shutil.move(h, d + '/aside/') for h in hit]
    return 1

def mixins(d, out):
    """Mixin targets are plain names in a class file, so a search of the bytes is enough to find who else touches our targets."""
    ours, cfg = {}, None; me = glob.glob(d + '/mods/endlessocean*.jar')[0]; z = zipfile.ZipFile(me)
    for n in z.namelist():
        if '/mixin/' in n and n.endswith('.class'):
            b = z.read(n); ours[os.path.basename(n)[:-6]] = b
    names = ['net/minecraft/world/level/chunk/ChunkGenerator', 'net/minecraft/server/level/ChunkMap', 'net/minecraft/world/level/levelgen/RandomState', 'net/minecraft/world/level/levelgen/NoiseBasedChunkGenerator', 'net/minecraft/world/level/levelgen/NoiseGeneratorSettings', 'net/minecraft/world/level/levelgen/NoiseRouterData', 'net/minecraft/world/level/levelgen/NoiseChunk', 'net/minecraft/world/level/biome/MultiNoiseBiomeSource', 'net/minecraft/world/level/biome/BiomeSource', 'net/minecraft/world/level/biome/Climate', 'net/minecraft/world/level/levelgen/structure/StructureStart', 'net/minecraft/world/level/levelgen/structure/Structure', 'net/minecraft/world/level/levelgen/structure/StructureCheck', 'net/minecraft/world/level/levelgen/Beardifier', 'net/minecraft/world/level/levelgen/Aquifer', 'net/minecraft/world/entity/vehicle/Boat', 'net/minecraft/world/entity/Entity', 'net/minecraft/world/entity/LivingEntity', 'net/minecraft/server/level/ServerChunkCache', 'net/minecraft/server/level/ServerLevel']
    rows = []
    for j in sorted(glob.glob(d + '/mods/*.jar')):
        jars = [(os.path.basename(j), zipfile.ZipFile(j))]
        for n in jars[0][1].namelist():
            if n.startswith('META-INF/jarjar/') and n.endswith('.jar'):
                import io; jars.append((os.path.basename(j) + '!' + os.path.basename(n), zipfile.ZipFile(io.BytesIO(jars[0][1].read(n)))))
        for nm, z in jars:
            for c in [n for n in z.namelist() if n.endswith('mixins.json')]:
                try: m = json.loads(re.sub(r'(?m)^\s*//.*$', '', z.read(c).decode('utf-8-sig')))
                except Exception: continue
                for q in (m.get('mixins') or []) + (m.get('server') or []):
                    p = m.get('package', '').replace('.', '/') + '/' + q.replace('.', '/') + '.class'
                    try: b = z.read(p)
                    except KeyError: continue
                    i = b.find(b'Lorg/spongepowered/asm/mixin/Mixin;')
                    for t in names:
                        # the annotation's target is stored as its own constant, a descriptor or a dotted name
                        k = [b'\x01' + len(s).to_bytes(2, 'big') + s for s in (b'L' + t.encode() + b';', t.replace('/', '.').encode())]
                        if any(s in b for s in k) and (t.rsplit('/', 1)[1].lower() in q.lower() or any(s in b[i:i + 400] for s in k)): rows.append((t.rsplit('/', 1)[1], nm, q, m.get('priority', '')))
    with open(out, 'w') as f:
        for r in sorted(set(rows)): f.write('\t'.join(map(str, r)) + '\n')
    print('mixins that share a target with ours or with world generation:', len(set(rows)))

def compare(d):
    """Reads base-*.tsv and ocean-*.tsv in DIR and writes what the ocean lacks."""
    import csv
    def t(n):
        try: return list(csv.DictReader(open(f'{d}/{n}.tsv'), delimiter='\t'))
        except FileNotFoundError: return []
    i = int; o = open(d + '/gaps.txt', 'w'); w = lambda *a: print(*a, file=o)
    B = {r['biome']: r for r in t('base-biomes')}; O = {r['biome']: r for r in t('ocean-biomes')}
    w('BIOMES as shares of the samples in each layer, per 10,000: land, caves, deep; ocean against the plain pack')
    for k in sorted(O):
        if k == 'ALL': continue
        f = lambda T, c: round(1e4 * i(T.get(k, {}).get(c, 0)) / max(1, i(T.get('ALL', {}).get(c, 1))))
        w(f"{k:45}", *(f"{f(O, c):5} {f(B, c):5} |" for c in ('land', 'caves', 'deep')), 'seabed', f(O, 'seabed'), '' if any(i(O[k][c]) for c in ('land', 'seabed', 'caves', 'deep')) else 'MISSING')
    B = {r['structure']: r for r in t('base-structures')}; w('\nSTRUCTURES never made on a sampled site or at a sampled place of the ocean')
    for r in t('ocean-structures'):
        b = B.get(r['structure'], {})
        if i(r['onSites']) + i(r['elsewhere']) == 0: w(f"{r['structure']:60} biomes {r['biomes']:>3} sites that fit {r['sitesFit']:>4} offered {r['offered']:>4} places tried {r['tries']:>4} | plain pack {b.get('elsewhere')} of {b.get('tries')}")
    w('\nBLOCKS that count as ore, per million blocks of stone below and above zero: island, seabed, plain pack')
    Z = {}
    for r in t('ocean-blocks') + t('base-blocks'):
        if r['ore'] == 'true': Z.setdefault(r['block'], {})[r['kind']] = tuple(round(1e6 * i(r[c]) / max(1, i(r['stone' + c[0].upper() + c[1:]]))) for c in ('below0', 'above0'))
    for k in sorted(Z): w(f'{k:55}', *(f"{n} {Z[k].get(n, (0, 0))[0]:6} {Z[k].get(n, (0, 0))[1]:6} |" for n in ('island', 'seabed', 'plain')))

def summary(d):
    o = open(d + '/summary.txt', 'w'); w = lambda *a: print(*a, file=o); rd = lambda n: open(d + '/' + n, errors='replace').read() if os.path.exists(d + '/' + n) else ''
    w(rd('boots.txt')); w('mods set aside as client only:', ' '.join(rd('mods-set-aside.txt').split()) or 'none')
    for f in sorted(glob.glob(d + '/[0-9]*-*.log')):
        t = open(f, errors='replace').read(); w('\n=====', os.path.basename(f))
        for l in t.splitlines():
            if re.search(r'TEST\]|PACKREPORT\]', l) and 'patch' not in l: w(re.sub(r'^.*?(\[[A-Z]+(TEST|REPORT)\])', r'\1', l)[:1800])
        ms = [(int(m[2]), m[1], int(m[3])) for m in re.finditer(r'drew (\w+) at .*? in (\d+) ms, (\d+) KB', t)]
        if ms:
            w(f'islands drawn: {len(ms)}, {sum(m[0] for m in ms) / len(ms):.0f} ms each, slowest {max(ms)}, {sum(m[2] for m in ms) / len(ms):.0f} KB each')
            for k in sorted({m[1] for m in ms}): v = [m[0] for m in ms if m[1] == k]; w('  ', k, len(v), 'drawn,', sum(v) // len(v), 'ms')
        bad = [l for l in t.splitlines() if re.search(r'raftime|endlessocean|Isles\]|eo\$', l) and re.search(r'ERROR|WARN|FATAL|Exception|^\s+at ', l)]
        w('lines of trouble that name us:', len(bad)); [w('  ', l[:260]) for l in list(dict.fromkeys(bad))[:14]]
        if not re.search(r'TEST\] DONE', t) and '-pack-alone' not in f: w('NO RESULT; last error lines:'); [w('  ', l[:260]) for l in [l for l in t.splitlines() if re.search(r'ERROR|FATAL|Exception|Caused by|Mixin', l)][-25:]]
    g = rd('gaps.txt') if os.path.exists(d + '/ocean-biomes.tsv') else ''; w('\n===== gaps (whole list in gaps.txt)'); w(g[g.find('STRUCTURES'):g.find('BLOCKS')]); w('\n'.join(l for l in g.splitlines() if l.endswith('MISSING')))

a = sys.argv
if a[1] == 'soak': once(a[2], a[3], int(a[4]), False, int(a[5]))
elif a[1] == 'boot': sys.exit(boot(a[2], a[3], int(a[4]), 'stop' in a[5:]))
elif a[1] == 'mixins': mixins(a[2], a[3])
elif a[1] == 'compare': compare(a[2])
elif a[1] == 'summary': summary(a[2])
