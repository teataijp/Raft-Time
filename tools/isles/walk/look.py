#!/usr/bin/env python3
"""One sheet of pictures of named places, each from the side that is freest: look.py OUT.jpg FILE.vol@x,y,z@x,y,z[:dist] FILE2.vol@...   (coordinates as isle_inspect prints them)"""
import os,sys,math,numpy as np
S=os.environ.get('SRC','/home/claude/wt/isles');sys.path.insert(0,S+'/tools/isles');sys.dont_write_bytecode=True
import view
from PIL import Image,ImageDraw
W,H=560,360
def best(V,solid,t,far):
    b0=None
    for d in(far,far*.65,far*1.5):
        for p in(30,50,15,70):
            for k in range(8):
                b=k*math.pi/4+.3;w=np.array([math.cos(b)*math.cos(math.radians(p)),math.sin(math.radians(p)),math.sin(b)*math.cos(math.radians(p))]);free=0;n=int(d)
                for q in range(1,n+1):
                    c=t+w*q;i,j,h=int(c[0]+V.nx/2),int(c[2]+V.nz/2),int(c[1]+V.sea)
                    if h>=V.ny or not(0<=i<V.nx and 0<=j<V.nz) or h>=0 and not solid[j,i,h] and (c[1]>.5): free+=1
                if b0 is None or free/n>b0[0]+.02: b0=(free/n,t+w*d)
    return b0[1]
ims=[]
for a in sys.argv[2:]:
    fn,*P=a.split('@');V=view.load(fn);solid=np.isin(V.v,[i for i,k in enumerate(view.pv.KIND) if k in(1,3)])|np.isin(V.v,[i for i,n in enumerate(view.pv.NAMES) if 'leaves' in n])
    for p in P:
        p,_,d=p.partition(':');t=np.array([float(x)+.5 for x in p.split(',')]);m=V.shot(tuple(best(V,solid,t,float(d or 20))),tuple(t),W=W,H=H,light='day',ss=1);g=ImageDraw.Draw(m);s=os.path.basename(fn)[:-4]+'  '+p;g.rectangle((0,0,7*len(s),14),fill=(0,0,0));g.text((3,2),s,fill=(255,255,255));ims.append(m)
w=min(3,len(ims));h=-(-len(ims)//w);Q=Image.new('RGB',(w*W,h*H))
for i,m in enumerate(ims): Q.paste(m,(i%w*W,i//w*H))
Q.save(sys.argv[1],quality=85)
