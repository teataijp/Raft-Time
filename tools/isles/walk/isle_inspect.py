#!/usr/bin/env python3
"""Asks the finished block grid of an island what a player would ask. See README.md."""
import os,sys,re,subprocess,glob
HERE=os.path.dirname(os.path.abspath(__file__));P='com/raftime/endlessocean/isles/'
def main():
    a=[x for x in sys.argv[1:] if '=' not in x];o=dict(x.split('=',1) for x in sys.argv[1:] if '=' in x);src=o.get('src','/home/claude/wt/isles');who=o.get('who','x');sev=int(o.get('sev',3));tmp=f'/tmp/isles/review-{who}/'+os.path.basename(src.rstrip('/'));os.makedirs(tmp+'/classes',exist_ok=True)
    J=src+'/src/main/java/'+P;srcs=[f for d in('build','design','design2') for f in glob.glob(J+d+'/*.java')]
    stamp=tmp+'/stamp';new=max(map(os.path.getmtime,srcs+[HERE+'/Many.java']))
    if o.get('reuse')=='1': pass
    elif not os.path.exists(stamp) or os.path.getmtime(stamp)<new or o.get('build')=='1':
        subprocess.run(['nice','-n','15','javac','-nowarn','-d',tmp+'/classes',HERE+'/Many.java',*srcs],check=True);open(stamp,'w').close()
        with open(tmp+'/mats.txt','w') as f:
            for m in re.finditer(r'\b([A-Z_]+)\(0x([0-9A-Fa-f]{6}),\s*(\d),\s*\'(.)\',\s*"(?:\w+:)?([a-z_]+)"\)',open(J+'build/Mat.java').read()): f.write(f'{m[1]} {m[3]} {m[2]} {m[5]}\n')
    exe=HERE+'/walk'
    if not os.path.exists(exe) or os.path.getmtime(exe)<os.path.getmtime(HERE+'/walk.cpp'): t=exe+str(os.getpid());subprocess.run(['g++','-O3','-march=native','-w','-std=c++17','-o',t,HERE+'/walk.cpp'],check=True);os.replace(t,exe)
    seeds=[int(s) for s in o.get('seeds','1,2,3').split(',')];rows=[]
    vol=lambda n,s: n if n.endswith('.vol') else f"{tmp}/{n.replace('.','_')}_{s}.vol"
    cls=lambda n: n if n.count('.')>2 else P.replace('/','.')+n if '.' in n else n
    jobs=[(n,s) for n in a if not n.endswith('.vol') for s in seeds]
    if o.get('reuse')=='1': # the .vol files of an earlier call, nothing is built
        for n,s in jobs: judge(n,s,vol(n,s),exe,tmp,sev,o,rows,src)
        jobs=[]
    for i in range(0,len(jobs),12): # a dozen to a Java run
        g=jobs[i:i+12]
        for n,s in g:
            if os.path.exists(vol(n,s)): os.remove(vol(n,s))
        r=subprocess.run(['nice','-n','15','java',o.get('heap','-Xmx2g'),'-cp',tmp+'/classes','Many',*[x for n,s in g for x in(cls(n),str(s),vol(n,s))]],capture_output=True,text=True)
        for l in r.stdout.splitlines():
            if 'FAILS' in l or not l.endswith('[]'): print(l)
        for n,s in g: judge(n,s,vol(n,s),exe,tmp,sev,o,rows,src)
    for n in a:
        if n.endswith('.vol'): judge(n,'-',n,exe,tmp,sev,o,rows,src)
    if 'out' in o:
        with open(o['out'],'a') as f: f.writelines('\t'.join(r)+'\n' for r in rows)
def judge(name,s,vol,exe,tmp,sev,o,rows,src):
    if not os.path.exists(vol): print(name,s,'was not built');return
    r=subprocess.run(['nice','-n','15',exe,vol,tmp+'/mats.txt'],capture_output=True,text=True)
    if r.returncode: print(name,s,'tool failed',r.returncode,r.stderr);return
    F=[l.split('\t') for l in r.stdout.splitlines()];F=[f for f in F if int(f[1])<=sev];F.sort(key=lambda f:(int(f[1]),f[0]));print(f'== {name} seed {s}: {len(F)} findings');n={};most=int(o.get('most',8))
    for f in F:
        key=(f[0],f[1],f[6][:14]);n[key]=n.get(key,0)+1
        if n[key]<=most: print(f"  {f[0]} sev{f[1]} at {f[2]} {f[3]} {f[4]} ({f[5]}): {f[6]}")
    for q,c in n.items():
        if c>most: print(f'  ... {q[0]} sev{q[1]} "{q[2]}": {c} in all')
    rows+=[[name,str(s)]+f for f in F];sys.stdout.flush()
    if 'pic' in o: os.makedirs(o.get('to',tmp),exist_ok=True);picture(vol,F[:int(o['pic'])],f"{o.get('to',tmp)}/{os.path.basename(name).replace('.','_')}_{s}",src)
def picture(vol,F,to,src):
    sys.path.insert(0,src+'/tools/isles');import view,numpy as np,math;V=view.load(vol);solid=np.isin(V.v,[i for i,k in enumerate(view.pv.KIND) if k in(1,3)])&(V.tag!=2)
    for n,f in enumerate(F):
        x,y,z=map(float,f[2:5]);t=np.array([x+.5,y+.5,z+.5]);best=None
        for d in(14,9,22):
            for p in(35,55,20,75):
                for k in range(8):
                    b=k*math.pi/4+.3;w=np.array([math.cos(b)*math.cos(math.radians(p)),math.sin(math.radians(p)),math.sin(b)*math.cos(math.radians(p))]);free=0
                    for q in range(1,d+1):
                        c=t+w*q;i,j,h=int(c[0]+V.nx/2),int(c[2]+V.nz/2),int(c[1]+V.sea)
                        if not(0<=i<V.nx and 0<=j<V.nz and 0<=h<V.ny) or not solid[j,i,h]: free+=1
                    if best is None or free/d>best[0]+.02: best=(free/d,t+w*d)
        V.shot(tuple(best[1]),tuple(t),W=640,H=400,light='day').save(f'{to}_{f[0]}_{n+1}.jpg',quality=85)
if __name__=='__main__': main()
