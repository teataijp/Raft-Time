"""Writes docs/atm10/isles2/COVERAGE.md: what exists of the 151 cards and what was proved about each. [BRANCH=atm10-echovillage] tools/isles/coverage.py [folder of pictures]
Sources, none typed in by hand: register.json, Layouts.java, the audit's table (branch out-audit-BRANCH), the logs of the last CI run (out-BRANCH) and full pack run (out-pack-BRANCH-*), pictures by file name."""
import json,os,re,subprocess,sys,tempfile,glob
R=subprocess.check_output(['git','rev-parse','--show-toplevel'],text=True).strip();os.chdir(R);B=os.environ.get('BRANCH') or subprocess.check_output(['git','branch','--show-current'],text=True).strip();PIC=sys.argv[1] if len(sys.argv)>1 else '/home/claude/out/isles2'
I='src/main/java/com/raftime/endlessocean/isles/'
def fetch(b):
    d=tempfile.mkdtemp();ok=subprocess.run(['git','clone','-q','--depth','1','-b',b,subprocess.check_output(['git','remote','get-url','origin'],text=True).strip(),d+'/o'],capture_output=True).returncode==0
    return d+'/o' if ok else None
def commit(d): return open(d+'/SOURCE_COMMIT.txt').read().strip()[:8] if d and os.path.exists(d+'/SOURCE_COMMIT.txt') else 'none'
reg={int(m[1]):(m[2],m[3].split('.')[-1],'.withRare' in m[0]) for m in re.finditer(r'^\s+of\((\d+), "(\w+)".*?new ([\w.]+)\(.*$',open(I+'Layouts.java').read(),re.M)}
held=set(map(int,re.search(r'HELD = Set.of\(([^)]*)\)',open(I+'Layouts.java').read())[1].split(',')))
A=fetch('out-audit-'+B);audit={}
if A:
    for l in open(A+'/audit.tsv'):
        f=l.rstrip('\n').split('\t')
        if len(f)>16 and not f[1].startswith('old/'): audit[int(f[0])]=f
C=fetch('out-'+B);logs={os.path.basename(p)[:-4]:open(p,errors='replace').read() for p in glob.glob(C+'/*.log')} if C else {}
P=[d for d in (fetch(b.split('refs/heads/')[1]) for b in subprocess.check_output(['git','ls-remote','--heads','origin','out-pack-'+B+'-*'],text=True).split('\n') if b) if d];pack='\n'.join(open(f,errors='replace').read() for d in P for f in glob.glob(d+'/[0-9]*.log'))
def tested(key,text):
    "seen: the island was drawn in a real world; passed: a test of its own ran and nothing about it failed"
    t=key.replace('_',' ');U=re.escape(key.upper());own=re.search(r'TEST\] ok   (?:%s|%s)\b'%(U,re.escape(key)),text,re.I);bad=re.search(r'TEST\] FAIL (?:%s|%s)\b[^\n]*'%(U,re.escape(key)),text,re.I);drew=re.search(r'\] drew %s at'%re.escape(t),text,re.I)
    return 'FAILS' if bad else 'passed' if own else 'drawn' if drew else ''
pics={}
for f in os.listdir(PIC) if os.path.isdir(PIC) else []:
    m=re.match(r'batch_(\d+)(?:_(\d+))?',f) or re.match(r'(\d{3})_',f)
    if m:
        for n in range(int(m[1]),int((m[2] if m.lastindex and m.lastindex>1 and m[2] else m[1]))+1): pics.setdefault(n,f)
ci='\n'.join(logs.values());rows=[];n=dict(reg=0,aud=0,pic=0,ci=0,pack=0)
for c in json.load(open('docs/atm10/isles2/register.json')):
    k=c['no'];r=reg.get(k);a=audit.get(k);what=''
    if r:
        n['reg']+=1;p=I+'design2/'+r[1]+'.java';src=open(p).read() if os.path.exists(p) else '';what='trial' if c['kind']=='trial' else 'settlement' if re.search(r'\bSettlement\b',src) else 'End Portal' if c['kind']=='end' else ''
    au=f'{a[5]} of {a[6]} (seeds {a[4]})' if a else '';full=a and a[5]==a[6];n['aud']+=bool(full);pc=pics.get(k,'');n['pic']+=bool(pc);g=tested(c['key'],ci) if r else '';q=tested(c['key'],pack) if r else '';n['ci']+=g=='passed';n['pack']+=q in('passed','drawn')
    rows.append(f"| {k} | {c['key']} | {c['kind']} | {('held back' if k in held else 'yes')+(', rare' if r[2] else '') if r else ''} | {au} | {(a[12]+' / '+a[13]) if a else ''} | {what} | {pc} | {g} | {q} |")
import statistics as st;cl={}
for a in audit.values(): cl.setdefault(a[2],[]).append(a)
times='\n'.join(f'| {k.lower()} | {len(v)} | {st.median(int(a[12]) for a in v):.0f} | {max(int(a[13]) for a in v)} | {max(int(a[14]) for a in v)} | {st.median(int(a[15]) for a in v):.0f} | {max(int(a[16]) for a in v)} |' for k,v in cl.items())
fail=[f"* {a[1]}: {a[17]}"+(f", {a[10]} failed to build" if a[10]!='0' else '') for _,a in sorted(audit.items()) if a[5]!=a[6]]
open('docs/atm10/isles2/COVERAGE.md','w').write(f'''# Coverage of the 151 cards
Made by `tools/isles/coverage.py`, not by hand. Registered {n['reg']}, of which {len(held&set(reg))} are held back from worlds until they pass, audited without a fault {n['aud']}, with a picture {n['pic']}, with a passed test of their own in the game {n['ci']}, seen in the full pack {n['pack']}.
Audit of {commit(A)}, CI run of {commit(C)}, pack runs of {', '.join(sorted({commit(d) for d in P})) or 'none'}. "passed" = a test of its own ran and nothing about it failed; "drawn" = it only stood in a test world. Times are median / 95% in ms on the CI machine. A picture proves that there is one, not that somebody liked it.

| no | key | class | registered | audit | drawing ms | carries | picture | game test | full pack |
|---|---|---|---|---|---|---|---|---|---|
'''+'\n'.join(rows)+'\n'+f'''
## Times by class, ms on the CI machine
| class | designs | drawing, middle design's median | drawing, slowest design's 95% | longest of all | looking over, median | looking over, 95% |
|---|---|---|---|---|---|---|
{times}
'''+('\n## What the audit still finds\n'+'\n'.join(fail)+'\n' if fail else ''))
print(n,'audit faults:',len(fail))
