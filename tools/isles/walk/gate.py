#!/usr/bin/env python3
"""Reviewer's walk over all designs, for CI. gate.py run SHARD SHARDS SEEDS OUT.tsv   inspects this machine's share, new designs and those of 2.0
gate.py judge FILE.tsv...   fails when a design worlds may use (registered and not in Layouts.HELD) has a finding of severity 1 that accepted.tsv does not know. A6 (pits and
sawn faces) is only listed for now: it takes hundreds of natural hollows for pits."""
import os,re,subprocess,sys,collections
HERE=os.path.dirname(os.path.abspath(__file__));ROOT=os.path.abspath(HERE+'/../../..');J=ROOT+'/src/main/java/com/raftime/endlessocean/isles/'
def designs():
    s=open(J+'Layouts.java').read();held={int(n) for n in re.search(r'HELD = Set\.of\(([^)]*)\)',s)[1].replace(' ','').split(',') if n};out={}
    for l in s.split('\n'):
        m=re.match(r'\s*of\((\d+), "(\w+)".*new (?:[\w.]+\.)?(\w+)\(\)\)',l)
        if m: out['design2.'+m[3]]=(int(m[1]),m[2],int(m[1]) in held)
    return out
if sys.argv[1]=='run':
    shard,of,seeds,out=int(sys.argv[2]),int(sys.argv[3]),sys.argv[4],sys.argv[5];D=list(designs());t=open(J+'IsleType.java').read()
    D+=['design.'+c for c in dict.fromkeys(re.findall(r'\(\d+, \d, \d, new (\w+)\(',t)) if c!='ProvingGround' and os.path.exists(J+f'design/{c}.java')]
    open(out,'a').close()
    for n in D[shard::of]: subprocess.run([sys.executable,HERE+'/isle_inspect.py',n,'who=ci','src='+ROOT,'seeds='+seeds,'sev=3','most=3','heap=-Xmx5g','out='+out])
else:
    D=designs();ok=[l.rstrip('\n').split('\t') for l in open(HERE+'/accepted.tsv') if l.strip() and l[0]!='#'];bad=collections.OrderedDict()
    for f in sys.argv[2:]:
        for l in open(f):
            c=l.rstrip('\n').split('\t')
            if c[3]!='1' or c[2]=='A6' or c[0] in D and D[c[0]][2] or any(a[0]==c[0] and a[1] in('*',c[2]) for a in ok): continue
            bad.setdefault((c[0],c[2]),[]).append(c)
    for (d,k),v in bad.items(): print(f'{d}\t{k}\t{len(v)}\tseed {v[0][1]} at {" ".join(v[0][4:7])}: {v[0][-1]}')
    print(len({d for d,_ in bad}),'designs in use or of 2.0 have findings of severity 1');sys.exit(any(d in D for d,_ in bad))
