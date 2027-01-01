"""What a run on GitHub consists of. Only changing .github/atm-run, pack-run, audit-run or client-run starts one (or "Run workflow" by hand).

plan.py atm            the machines for .github/atm-run as JSON, each with its tests; stops with a message when a name is wrong
plan.py lines NAME...  the lines of ci/tests.txt for these names
plan.py pack           the machines for .github/pack-run as JSON
"""
import json, os, re, sys
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); bare = lambda n: n.lstrip('~+')

def settings(f):
    return dict(re.findall(r'(?m)^(\w+)="?([^"\n]*)"?[ \t]*$', open(f'{ROOT}/.github/{f}').read()))
def tests():
    """Chains: a test and those after it that open its world (+ in front). They stay on one machine, in their order."""
    out = []
    for l in open(f'{ROOT}/ci/tests.txt'):
        l = l.strip()
        if not l or l[0] == '#': continue
        if '+' in l.split()[0][:2]: out[-1].append(l)
        else: out.append([l])
    return out
def atm():
    s = settings('atm-run'); want = s['TESTS'].split(); C = tests(); names = {bare(l.split()[0]): c for c in C for l in c}
    gone = [bare(w[1:]) for w in want if w[0] == '-']; plus = [w for w in want if w[0] != '-']
    bad = [w for w in gone + plus if w != 'all' and bare(w) not in names]
    if bad or not plus: sys.exit('not in ci/tests.txt: ' + ' '.join(bad) if bad else 'no tests named')
    take = []
    for c in C:
        n = [bare(l.split()[0]) for l in c]
        # a test that opens the world of another one brings that one along
        last = max([i for i, x in enumerate(n) if x in map(bare, plus) or 'all' in plus and x not in gone], default=-1)
        if last >= 0: take.append(n[:last + 1])
    M = dict(l.split('\t') for l in open(f'{ROOT}/ci/minutes.tsv').read().splitlines()); cost = lambda c: sum(float(M.get(x, 5)) for x in c)
    k = max(1, min(int(s.get('MACHINES') or 1), len(take))); box = [[0, []] for _ in range(k)]
    for c in sorted(take, key=cost, reverse=True): b = min(box, key=lambda b: b[0]); b[0] += cost(c); b[1] += c
    for i, b in enumerate(box): print(f'machine {i + 1}: about {b[0] + 3:.0f} minutes: {" ".join(b[1])}', file=sys.stderr)
    print(f'in all about {sum(b[0] + 3 for b in box):.0f} minutes', file=sys.stderr)
    if max(b[0] for b in box) > 95: sys.exit('more than 95 minutes on one machine: raise MACHINES')
    return [{'n': i + 1, 'tests': ' '.join(b[1])} for i, b in enumerate(box)]

a = sys.argv
if a[1] == 'atm': print(json.dumps(atm()))
elif a[1] == 'pack': print(json.dumps([' '.join(p.split()) for p in settings('pack-run')['JOBS'].split('|') if p.strip()]))
elif a[1] == 'lines':
    for c in tests():
        for l in c:
            if bare(l.split()[0]) in a[2:]: print(l)
