"""One round of the integration line atm10-isles: merges what the design leads have pushed. tools/isles/round.py [branches...]
Files every branch has its own version of (list of tests, pack run) stay ours. The lines of Layouts.register() are collected from all branches, each number from the lead who owns it, and set with the right commas.
Anything else that clashes stops the round for a person."""
import re,subprocess,sys,os
os.chdir(subprocess.check_output(['git','rev-parse','--show-toplevel'],text=True).strip())
def git(*a,ok=True):
    r=subprocess.run(['git',*a],text=True,capture_output=True)
    if ok and r.returncode: sys.exit(' '.join(a)+'\n'+r.stdout+r.stderr)
    return r.stdout
OWN={'medium':range(47,59),'small':range(1,47),'small2':range(27,47),'large':range(71,101),'temples':range(101,113),'nether':[*range(59,71),*range(113,125),148]}
for b,n in {'small':range(125,133),'medium':[*range(133,141),151],'large':range(141,148),'temples':[149]}.items(): OWN[b]=[*OWN[b],*n]
OURS=['ci/tests.txt','.github/pack-run','.github/client-run','.github/audit-run','gradle.properties'];L='src/main/java/com/raftime/endlessocean/isles/Layouts.java'
LINE=re.compile(r'^\s*(of\((\d+), "(\w+)".*?\)(?:\.with\w+\([^)]*\))*),?\s*(?://.*)?$');SEC=[(1,'skerries 1-20'),(21,'small 21-46'),(47,'medium 47-70'),(71,'large and grand 71-100'),(101,'trials 101-112'),(113,'End Portals 113-116 and Nether 117-124'),(125,'the owner\'s extra islands 125-150 and the market 151')]
def lines(ref):
    s=git('show',ref+':'+L,ok=False);out={}
    for l in s.split('\n'):
        m=LINE.match(l)
        if m: out[int(m[2])]=m[1]
    return out
def weave(refs):
    all_=lines('HEAD')
    for b,ref in refs.items():
        for n,l in lines(ref).items():
            if n in OWN.get(b,()) or n not in all_: all_[n]=l
    s=open(L).read();i=s.index('List<Layout> register() {');a=s.index('return List.of(',i);e=s.index('\n        );',a);t='return List.of(\n';last=max(all_)
    for k,(first,name) in enumerate(SEC):
        end=SEC[k+1][0] if k+1<len(SEC) else 999;t+=('\n' if k else '')+f'            // ---- {name}\n'+''.join(f'            {all_[n]}{"" if n==last else ","}\n' for n in sorted(all_) if first<=n<end)
    open(L,'w').write(s[:a]+t.rstrip('\n')+s[e:]);return all_
if __name__=='__main__':
    if git('status','--porcelain').strip(): sys.exit('commit or put away your own changes first: a merge would swallow them')
    git('fetch','-q','origin','+refs/heads/atm10*:refs/remotes/origin/atm10*');refs={}
    for b in sys.argv[1:] or ['medium','small','large','temples','nether','small2']:
        here=b.endswith('+');b=b.rstrip('+');r=('' if here else 'origin/')+'atm10-'+b # a + takes the branch as it stands in the leads' worktrees, not pushed yet
        if not git('rev-parse','-q','--verify',r,ok=False): print(b,'has nothing pushed');continue
        refs[b]=r;n=git('rev-list','--count','HEAD..'+r).strip()
        if n=='0': print(b,'nothing new');continue
        git('merge','--no-commit','--no-ff',r,ok=False);bad=set(l.split('\t')[1] for l in git('ls-files','-u').split('\n') if l)
        for f in OURS: git('checkout','HEAD','--',f,ok=False);bad.discard(f)
        if L in bad: git('checkout','--ours','--',L);bad.discard(L)
        if bad: sys.exit(f'{b}: clashes in {sorted(bad)}; resolve, commit and start again')
        weave(refs);git('add','-A');git('commit','-qm',f'Merge atm10-{b}');print(b,n,'commits',git('log','-1','--format=%h',r).strip())
    k=weave(refs)
    if git('status','--porcelain',L).strip(): git('commit','-qm','Register of layouts woven together','--',L)
    print(len(k),'of 151 registered:',' '.join(map(str,sorted(k))))
