#!/usr/bin/env python3
"""Generates every model, texture, Blockbench source, recipe, loot table and data file of Endless Ocean.
Run from the project root: python3 tools/gen_assets.py   (needs numpy and Pillow)"""
import base64, io, json, math, os, random, sys, uuid
import numpy as np
from PIL import Image
R='src/main/resources/'; A=R+'assets/endlessocean/'; D=R+'data/endlessocean/'
def w(p,o):
    os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'w').write(json.dumps(o,indent=1) if not isinstance(o,str) else o)

# ---------------------------------------------------------------- textures
def tex(name,base,fn,size=16,folder='block'):
    rng=np.random.default_rng(abs(hash(name))%2**32 if False else sum(map(ord,name))*7919)
    img=np.zeros((size,size,4),float); img[...,3]=255; img[...,:3]=base
    fn(img,rng); im=Image.fromarray(np.clip(img,0,255).astype('uint8'),'RGBA')
    p=f'{A}textures/{folder}/{name}.png'; os.makedirs(os.path.dirname(p),exist_ok=True); im.save(p); return im
def grain(img,r,k=10): img[...,:3]+=r.normal(0,k,(img.shape[0],img.shape[1],1))
def planks(gap=4,dark=34,nail=False):
    def f(i,r):
        n=i.shape[0]; grain(i,r,5); i[...,:3]+=r.normal(0,7,(n,1,1))
        for y in range(0,n,gap):
            i[y+gap-1,:,:3]-=dark; i[y,:,:3]+=9; x=int(r.integers(2,n-2)); i[y:y+gap-1,x,:3]-=dark*.7; i[y:y+gap,:,:3]+=r.normal(0,8)
            if nail:
                for q in ((x+2)%n,(x-2)%n): i[y+1,q,:3]=(70,62,58)
    return f
def metal(i,r): grain(i,r,5); i[0,:,:3]+=24; i[:,0,:3]+=16; i[-1,:,:3]-=26; i[:,-1,:3]-=20
def rope(i,r):
    grain(i,r,6); n=i.shape[0]
    for y in range(n):
        for x in range(n):
            if (x+y)%4==0: i[y,x,:3]-=38
            elif (x+y)%4==2: i[y,x,:3]+=16
def cloth(i,r):
    grain(i,r,4); i[::2,:,:3]-=5; i[:,::2,:3]-=4
def core(i,r):
    planks(4,30)(i,r); i[0,:,:3]=i[-1,:,:3]=(92,74,40); i[:,0,:3]=i[:,-1,:3]=(92,74,40)
    for (x,y) in ((1,1),(14,1),(1,14),(14,14)): i[y,x,:3]=(226,190,96)
def core_top(i,r):
    core(i,r); c=(58,36,18); hi=(214,166,88)          # carved arrow, pointing to the top edge
    for y in range(3,13):
        i[y,7:9,:3]=c
    for k in range(5): i[3+k,7-k,:3]=c; i[3+k,8+k,:3]=c; i[4+k,7-k,:3]=hi if k else c; i[4+k,8+k,:3]=hi if k else c
def lash(i,r):
    planks(4,30,True)(i,r)
    for x in (2,3,12,13):
        for y in range(16): i[y,x,:3]=(196,164,110) if (x+y)%3 else (138,108,66)
def reinf(i,r):
    planks(4,30)(i,r)
    for s in ((slice(None),slice(0,2)),(slice(None),slice(14,16)),(slice(0,2),slice(None)),(slice(14,16),slice(None))): i[s][...,:3]=(128,132,140); 
    i[1,1,:3]=i[1,14,:3]=i[14,1,:3]=i[14,14,:3]=(200,204,210); grain(i,r,4)
def silver(i,r):
    n=i.shape[0]; yy,xx=np.mgrid[0:n,0:n]; d=(xx+yy)/(2*n-2); i[...,:3]+=(26*np.cos(d*7.5))[...,None]*np.array((1,.8,.7)); grain(i,r,2)   # old glass: one broad sheen, blind spots at the rim
    for _ in range(9): x=int(r.integers(0,n)); y=int(r.choice((0,1,n-2,n-1))); i[y,x,:3]=(96,116,120)
def net(i,r):
    i[...,3]=0
    for y in range(16):
        for x in range(16):
            if (x+y)%5==0 or (x-y)%5==0: i[y,x]=(196,166,112,255) if (x+y)%2 else (150,120,74,255)
def hole(i,r): i[...,:3]=(14,14,17); grain(i,r,2)
def chain(i,r):
    i[...,3]=0
    for y in range(16):
        m=y%8
        for x in range(16):
            on=(m<5 and (x in (4,5,10,11) or (m in(0,4) and 4<=x<=11))) or (m>=4 and x in (7,8))
            if on: v=112+int(r.integers(-10,24)); i[y,x]=(v,v+3,v+9,255)
def fire(i,r): grain(i,r,8); i[4:12:3,:,:3]=(240,130,30)
def band(i,r): metal(i,r); i[6:10,:,:3]=(170,34,28)
def plate(i,r):
    metal(i,r); grain(i,r,3); i[...,:3]+=r.normal(0,4,(4,4,1)).repeat(4,0).repeat(4,1); i[1:15,8,:3]-=16; i[8,1:15,:3]-=16
    for (x,y) in ((2,2),(13,2),(2,13),(13,13),(6,6),(10,10)): i[y,x,:3]=(122,112,112); i[y+1,x,:3]-=18
def parchment(i,r): grain(i,r,4); i[...,:3]+=r.normal(0,5,(4,4,1)).repeat(4,0).repeat(4,1)
def chart(i,r):
    n=i.shape[0]; grain(i,r,3); i[...,:3]+=r.normal(0,4,(8,8,1)).repeat(n//8,0).repeat(n//8,1); ink=(96,66,40); yy,xx=np.mgrid[0:n,0:n]
    i[0,:,:3]=i[-1,:,:3]=i[:,0,:3]=i[:,-1,:3]=(176,142,92); i[2,2:n-2,:3]=i[n-3,2:n-2,:3]=(150,112,70); i[2:n-2,2,:3]=i[2:n-2,n-3,:3]=(150,112,70)
    def isle(cx,cy,a,b_,k):
        d=((xx-cx)/a)**2+((yy-cy)/b_)**2+.22*np.sin(np.arctan2(yy-cy,xx-cx)*k+cx); i[d<1,:3]=(150,160,96); i[(d>=1)&(d<1.55),:3]=ink; i[(d>=2)&(d<2.6)&((xx+yy)%2==0),:3]=(120,156,164)
    isle(8,9,3.6,2.8,3); isle(23,21,4,3.2,4); isle(24,7,1.8,1.5,3)
    for q in range(26):                                                              # the course, dashed, and a cross at its end
        t=q/25; x=int(9+13*t); y=int(13+13*t**2*.6+4*math.sin(t*3)); 
        if q%3: i[min(n-4,y),x,:3]=(170,50,36)
    for q in range(-1,2): i[25+q,10+q,:3]=i[25+q,10-q,:3]=(170,50,36)
    for q in range(-3,4): i[17,16+q-9,:3]=ink; i[17+q,7,:3]=ink                      # a compass rose
    i[14,7,:3]=(170,50,36)
T={}
T['wood']=tex('wood',(150,108,64),planks(4)); T['wood_dark']=tex('wood_dark',(92,62,38),planks(4)); T['wood_light']=tex('wood_light',(190,152,98),planks(8,24))
T['iron']=tex('iron',(120,124,132),metal); T['iron_dark']=tex('iron_dark',(58,60,68),metal); T['brass']=tex('brass',(198,154,66),metal); T['rope']=tex('rope',(194,162,108),rope)
T['cloth']=tex('cloth',(226,214,186),cloth); T['net']=tex('net',(0,0,0),net); T['hole']=tex('hole',(0,0,0),hole); T['diamond']=tex('diamond',(92,214,208),metal); T['fire']=tex('fire',(66,48,44),fire); T['band']=tex('band',(58,60,68),band)
T['parchment']=tex('parchment',(214,190,142),parchment); T['chart']=tex('chart',(222,200,152),chart,32); T['ink']=tex('ink',(24,24,34),hole)
T['mirror']=tex('mirror',(176,204,214),silver); T['netherite']=tex('netherite',(66,60,64),plate)
T['foundation']=tex('foundation',(156,112,66),lash); T['reinforced_foundation']=tex('reinforced_foundation',(128,92,56),reinf); T['core_side']=tex('core_side',(118,78,44),core); T['core_top']=tex('core_top',(134,90,50),core_top)
def board(wet=0):
    # one long weathered board, 32 pixels for 32 units: grey silver on top of brown, dark grain, a knot or two; the lowest row is green from the sea
    def f(i,r):
        grain(i,r,4); n=i.shape[0]; row=r.normal(0,8,(n,1,1)); i[...,:3]+=row
        for _ in range(26):
            y=int(r.integers(n)); x=int(r.integers(n)); l=int(r.integers(5,18)); i[y,[q%n for q in range(x,x+l)],:3]+=r.choice((-26,-18,14))
        for _ in range(3): y,x=r.integers(2,n-3,2); i[y:y+2,x:x+3,:3]-=44; i[y-1,x:x+3,:3]+=10
        if wet:
            m=np.clip(r.normal(.45,.3,(n//4,n//4)).repeat(4,0).repeat(4,1),0,1)[...,None]; i[...,:3]=i[...,:3]*(1-.55*m)+np.array((58,84,58))*.55*m
    return f
def strap(i,r):
    metal(i,r); m=(r.random((8,8)).repeat(2,0).repeat(2,1)>.62)[...,None]; i[...,:3]=np.where(m,i[...,:3]*.55+np.array((126,70,38))*.45,i[...,:3])
    for y in (3,11): i[y:y+2,7:9,:3]=(150,146,142); i[y+1,8,:3]=(52,46,44)
def glow(i,r):
    yy,xx=np.mgrid[0:16,0:16]; k=np.clip(1-np.hypot(xx-7.5,yy-8.5)/9,0,1)[...,None]; i[...,:3]=np.array((236,132,34))*(1-k)+np.array((255,244,184))*k
T['crate_board']=tex('crate_board',(134,116,92),board(),32); T['crate_wet']=tex('crate_wet',(98,84,66),board(1),32); T['crate_dark']=tex('crate_dark',(44,33,25),lambda i,r: grain(i,r,4)); T['crate_band']=tex('crate_band',(74,74,80),strap)
T['crate_red']=tex('crate_red',(178,48,36),cloth); T['crate_glow']=tex('crate_glow',(255,200,90),glow); T['gull']=tex('gull',(240,240,236),lambda i,r: grain(i,r,3)); T['gull_grey']=tex('gull_grey',(176,184,194),lambda i,r: grain(i,r,4)); T['gull_tip']=tex('gull_tip',(44,44,50),lambda i,r: grain(i,r,4))
def sail(i,r):
    n=i.shape[0]; grain(i,r,3)
    for x in range(0,n,16): i[:,x,:3]-=26; i[:,x+1,:3]+=8
    i[:3,:,:3]-=30; i[-3:,:,:3]-=30; yy,xx=np.mgrid[0:n,0:n]; xx=(xx-n/2)*getattr(sail,'wide',1)+n/2; c=np.hypot(xx-n/2,yy-n*.52)
    if not getattr(sail,'mark',True): i[...,:3]+=r.normal(0,4,(n//8,n//8,1)).repeat(8,0).repeat(8,1); return
    s=(c<n*.2)&(c>n*.165); i[s,:3]=(150,44,38)                                   # an anchor in a ring, our own mark
    a=(abs(xx-n/2)<n*.012)&(abs(yy-n*.52)<n*.12)|(abs(yy-n*.45)<n*.012)&(abs(xx-n/2)<n*.055)|((abs(np.hypot(xx-n/2,yy-n*.56)-n*.08)<n*.013)&(yy>n*.58)); i[a,:3]=(150,44,38)
    i[...,:3]+=r.normal(0,4,(n//8,n//8,1)).repeat(8,0).repeat(8,1)
tex('sail',(228,217,190),sail,128,'entity'); 
for _n,_r in (('medium',6.65/2.7),('large',10.6/3.55),('grand',16.0/3.7)): sail.wide=_r; tex('sail_'+_n,(228,217,190),sail,128,'entity')   # the emblem stays round on wider cloth
sail.mark=False; tex('sail_plain',(222,211,184),sail,128,'entity'); tex('rope',(194,162,108),rope,16,'entity'); tex('chain',(0,0,0),chain,16,'entity')

# ---------------------------------------------------------------- models: boxes of (from, to, texture[, rotation])
M={}
def b(x0,y0,z0,x1,y1,z1,t,rot=None): return ((x0,y0,z0),(x1,y1,z1),t,rot)
def R_(axis,ang,o): return dict(angle=ang,axis=axis,origin=list(o))
M['block/sail_base']=[b(5,0,5,11,16,11,'wood_dark'),b(2,0,2,14,3,14,'wood'),b(4,3,4,12,5,12,'iron')]
M['block/sail_mast']=[b(5.5,0,5.5,10.5,16,10.5,'wood_dark'),b(5,7,5,11,9,11,'rope')]
M['block/sail_top']=[b(6,0,6,10,15,10,'wood_dark'),b(-16,9,7,32,12,10,'wood'),b(6.5,15,6.5,9.5,16,9.5,'brass'),b(5,8.5,5.5,11,12.5,11,'rope')]
# taller masts: thicker timber, iron bands, a platform where the lowest yard hangs
for _n,_w in (('medium',4),('large',5),('grand',6)):
    a,z=8-_w,8+_w
    M[f'block/{_n}_sail_base']=[b(a,0,a,z,16,z,'wood_dark'),b(a-2,0,a-2,z+2,4,z+2,'wood'),b(a-1,4,a-1,z+1,6,z+1,'iron'),b(a-.6,12,a-.6,z+.6,13.5,z+.6,'rope')]
    M[f'block/{_n}_sail_mast']=[b(a+.4,0,a+.4,z-.4,16,z-.4,'wood_dark'),b(a,6.5,a,z,9,z,'rope' if _w<6 else 'iron')]
    # the bare mast under the cloth: an iron band with its bolts, and a rope wound round it with a coil hung over a pin
    M[f'block/{_n}_sail_iron']=[b(a+.4,0,a+.4,z-.4,16,z-.4,'wood_dark'),b(a-.5,9,a-.5,z+.5,11.5,z+.5,'iron')]+[b(*q,'brass') for q in ((7.2,9.6,a-1.1,8.8,10.9,a-.5),(7.2,9.6,z+.5,8.8,10.9,z+1.1),(a-1.1,9.6,7.2,a-.5,10.9,8.8),(z+.5,9.6,7.2,z+1.1,10.9,8.8))]
    M[f'block/{_n}_sail_rope']=[b(a+.4,0,a+.4,z-.4,16,z-.4,'wood_dark')]+[b(a-.3-.12*(k%2),2+k*1.6,a-.3-.12*(k%2),z+.3+.12*(k%2),3.5+k*1.6,z+.3+.12*(k%2),'rope') for k in range(4)]+[b(z-.4,11.5,7.4,z+2.4,12.7,8.6,'wood'),b(z+.45,4.6,5.6,z+1.5,12.4,6.8,'rope'),b(z+.45,4.6,9.2,z+1.5,12.4,10.4,'rope'),b(z+.45,3.6,5.6,z+1.5,4.6,10.4,'rope'),b(z+.2,12.7,5.6,z+1.7,13.7,10.4,'rope')]
    M[f'block/{_n}_sail_band']=[b(a+.4,0,a+.4,z-.4,16,z-.4,'wood_dark'),b(a-1,5,a-1,z+1,7,z+1,'iron'),b(a-3,12,a-3,z+3,13.6,z+3,'wood')]
    M[f'block/{_n}_sail_top']=[b(a+1,0,a+1,z-1,15,z-1,'wood_dark'),b(a+.4,9,a+.4,z-.4,11.5,z-.4,'rope'),b(7,15,7,9,16,9,'brass')]
M['part/sail_yard']=[b(0,6.4,6.4,16,9.6,9.6,'wood'),b(1,6,6,2,10,10,'rope'),b(7,6,6,9,10,10,'iron'),b(14,6,6,15,10,10,'rope')]
M['block/ship_wheel']=[b(3,0,3,13,2,13,'wood_dark'),b(5,2,5,11,11,11,'wood'),b(4,11,4,12,13,12,'wood_dark'),b(7,13,3,9,19,9,'wood_dark'),b(7.2,16.2,2,8.8,17.8,9.5,'brass')]
rim=[b(7,1.5,7,9,14.5,8.5,'wood_dark'),b(1.5,7,7,14.5,9,8.5,'wood_dark'),b(6.5,6.5,6.4,9.5,9.5,9,'brass')]
for a in (45,-45): rim.append(b(7.1,1.5,7.1,8.9,14.5,8.4,'wood_dark',R_('z',a,(8,8,8))))
for k in range(4):
    for a in (0,22.5,45,-22.5):
        box=[(5.9,12.4,6.8,10.1,13.6,8.7),(5.9,2.4,6.8,10.1,3.6,8.7),(12.4,5.9,6.8,13.6,10.1,8.7),(2.4,5.9,6.8,3.6,10.1,8.7)][k]; rim.append(b(*box,'wood',R_('z',a,(8,8,8)) if a else None))
for (x,y) in ((7,14.4),(7,-1.4),(14.4,7),(-1.4,7)): rim.append(b(x if x!=7 else 7.2,y if y!=7 else 7.2,7.1,(x+3 if x!=7 else 8.8),(y+3 if y!=7 else 8.8),8.4,'wood_light'))
M['part/wheel_rim']=rim
M['block/rudder']=[b(6,1,13,10,3,16,'iron'),b(6,12,13,10,14,16,'iron'),b(7,-6,13.4,9,16,15,'iron_dark')]
M['part/rudder_blade']=[b(7.1,-16,2,8.9,6,13,'wood'),b(7.2,6,8,8.8,16,13,'wood'),b(6.7,-13,1.5,9.3,-11,13.2,'iron'),b(6.7,2,1.5,9.3,4,13.2,'iron'),b(7.3,-16,-1,8.7,-4,2,'wood_dark')]
M['block/anchor']=[b(1,0,2,15,2,13,'wood_dark'),b(2,2,5,4,12,11.5,'wood'),b(12,2,5,14,12,11.5,'wood'),b(1.8,11.2,9.8,14.2,13.2,11.8,'wood'),b(6,11,10,10,13,20,'iron_dark'),b(7,12,18,9,15,21,'iron'),b(14,6,6,17,8,8,'iron')]
M['part/anchor_drum']=[b(4,5.5,5,12,10.5,10,'rope'),b(4,6,4.5,12,10,10.5,'rope'),b(3.8,7.2,6.5,12.2,8.8,8.1,'iron')]
M['part/anchor_iron']=[b(7,2,7,9,15,9,'iron_dark'),b(4.5,12,7.2,11.5,13.4,8.8,'iron_dark'),b(6.4,15,7.4,9.6,16.4,8.6,'iron'),b(2.5,1,7,13.5,3,9,'iron_dark'),b(1.5,2,7,3.5,6,9,'iron_dark',R_('z',22.5,(2.5,2,8))),b(12.5,2,7,14.5,6,9,'iron_dark',R_('z',-22.5,(13.5,2,8)))]
M['block/collection_net']=[b(0,0,7.9,16,16,8.1,'net'),b(0,0,7.2,1.4,16,8.8,'wood_dark'),b(14.6,0,7.2,16,16,8.8,'wood_dark'),b(0,14.6,7.2,16,16,8.8,'rope'),b(0,0,7.2,16,1.2,8.8,'rope')]
_s=R_('x',22.5,(8,10,15))                                                            # everything on the board leans with it
M['block/port_bench']=[b(1,0,1,3,14.3,3,'wood_dark'),b(13,0,1,15,14.3,3,'wood_dark'),b(1,0,12,3,9,14,'wood_dark'),b(13,0,12,15,9,14,'wood_dark'),b(1.6,3,1.6,14.4,4.4,13.6,'wood'),b(2.6,4.4,1.4,13.4,14,2.4,'wood'),
    b(2.8,6.4,11.8,13.2,9.2,13.4,'wood'),b(7.2,7.3,13.2,8.8,8.5,14,'brass'),b(1.4,6.6,2.8,2.6,9.6,12.2,'wood'),b(13.4,6.6,2.8,14.6,9.6,12.2,'wood'),b(1.5,9.4,2.7,2.5,11.2,8.6,'wood'),b(13.5,9.4,2.7,14.5,11.2,8.6,'wood'),b(1.6,11,2.6,2.4,12.8,5,'wood'),b(13.6,11,2.6,14.4,12.8,5,'wood'),
    b(0,9.2,.6,16,10.6,15.2,'wood_dark',_s),b(.6,10.5,1.4,15.4,10.9,14.2,'wood_light',_s),b(.4,10.6,14.3,15.6,11.7,15.1,'wood_dark',_s),
    b(1.4,10.9,2.6,11.8,11.2,12.4,'chart',_s),b(1.1,10.9,1.7,12.1,12.3,3,'parchment',_s),b(1.1,10.9,12.2,12.1,12.2,13.5,'parchment',_s),b(.6,11.3,2,12.6,11.9,2.6,'wood_dark',_s),b(.6,11.2,12.6,12.6,11.8,13.1,'wood_dark',_s),
    b(12.9,10.9,3.4,15.1,12.7,5.6,'iron_dark',_s),b(13.4,12.7,3.9,14.6,13.2,5.1,'ink',_s),b(13.8,12.6,4.3,14.2,15,4.7,'cloth',_s),b(13.4,14.6,4.2,14.6,19.2,4.8,'cloth',_s),b(13.7,19,4.3,14.3,20.4,4.7,'cloth',_s),
    b(12.8,10.9,9,14.8,11.5,11,'brass',_s),b(13.2,11.5,9.4,14.4,11.7,10.6,'parchment',_s),
    b(3.4,4.4,3.4,4.9,5.9,12.6,'parchment'),b(5.2,4.4,4.2,6.7,5.9,12.9,'parchment'),b(4.3,5.8,3.8,5.8,7.2,12.2,'parchment'),b(9.4,4.4,5,12.6,5.8,10,'band')]
for _p,_a in ((2,45),(3,22.5),(4,0),(5,-22.5)):
    _t=(lambda x0,y0,z0,x1,y1,z1,t,_a=_a: b(x0,y0,z0,x1,y1,z1,t,R_('y',_a,(8,8,8)) if _a else None))
    M[f'block/mirror_{_p}']=[b(4.5,0,4.5,11.5,1.5,11.5,'brass'),b(6,1.5,6,10,2.6,10,'iron_dark'),_t(2,2.6,7,14,3.8,9,'brass'),_t(2,14.6,7,14,15.8,9,'brass'),_t(1.4,2.8,6.8,3,15.6,9.2,'brass'),_t(13,2.8,6.8,14.6,15.6,9.2,'brass'),_t(3,3.8,7.5,13,14.6,8.5,'mirror'),_t(6.8,15.8,7.2,9.2,16.8,8.8,'iron_dark')]
M['block/rope_coil']=[b(2,0,2,14,2,5,'rope'),b(2,0,11,14,2,14,'rope'),b(2,0,5,5,2,11,'rope'),b(11,0,5,14,2,11,'rope'),b(3,2,3,13,4,5.5,'rope'),b(3,2,10.5,13,4,13,'rope'),b(3,2,5.5,5.5,4,10.5,'rope'),b(10.5,2,5.5,13,4,10.5,'rope'),b(4,4,4,12,5.6,6,'rope'),b(4,4,10,12,5.6,12,'rope'),b(4,4,6,6,5.6,10,'rope'),b(10,4,6,12,5.6,10,'rope')]
M['block/cannon']=[b(2,2,1,4,9,14,'wood_dark'),b(12,2,1,14,9,14,'wood_dark'),b(3,3,2,13,5,13,'wood'),b(0.5,0,2,2.5,4,6,'iron_dark'),b(13.5,0,2,15.5,4,6,'iron_dark'),b(0.5,0,9,2.5,4,13,'iron_dark'),b(13.5,0,9,15.5,4,13,'iron_dark')]
M['part/cannon_barrel']=[b(4.5,4.5,-3,11.5,11.5,8,'iron_dark'),b(5,5,8,11,11,20,'iron_dark'),b(4.6,4.6,19,11.4,11.4,22,'iron'),b(6.3,6.3,21.9,9.7,9.7,22.2,'hole'),b(4,4,-4,12,12,-2,'iron'),b(7,7,-7,9,9,-4,'brass'),b(4.2,4.2,7,11.8,11.8,8.6,'brass'),b(2.5,7,5,13.5,9,7,'iron')]
M['block/harpoon_launcher']=[b(3,0,3,13,2,13,'iron_dark'),b(6,2,6,10,9,10,'iron'),b(5,8,5,11,10,11,'brass')]
M['part/harpoon_arm']=[b(6,7,-5,10,9,17,'iron_dark'),b(6,9,-5,7,11,14,'iron'),b(9,9,-5,10,11,14,'iron'),b(3.5,3,-3,12.5,7,2,'rope'),b(3,4,-2,13,6,1,'wood_dark'),b(5.5,4,-9,7,8,-5,'wood'),b(9,4,-9,10.5,8,-5,'wood')]
M['block/ballista']=[b(2,0,2,14,2,14,'wood_dark'),b(6,2,6,10,9,10,'wood'),b(3,2,7,6,4,9,'wood',R_('z',22.5,(6,3,8))),b(10,2,7,13,4,9,'wood',R_('z',-22.5,(10,3,8))),b(5,8,5,11,10,11,'iron')]
M['part/ballista_bow']=[b(6.5,6.5,-9,9.5,9,18,'wood'),b(6,9,-9,7,10,16,'wood_dark'),b(9,9,-9,10,10,16,'wood_dark'),b(-3,6.8,13,7,9.2,15.5,'wood_dark',R_('y',-22.5,(7,8,14))),b(9,6.8,13,19,9.2,15.5,'wood_dark',R_('y',22.5,(9,8,14))),b(-1,8.8,8,17,9.2,8.6,'rope'),b(5.5,6,11,10.5,10.5,14,'iron'),b(3,7,-9,13,8.4,-7.6,'iron')]
# the floating crate, 2 by 2 blocks: boards nailed between dark corner posts, two iron straps, a rope lashed round the other way, buoys at the water line
def crate():
    o=[b(-6,1,-6,22,23,22,'crate_dark'),b(-7.4,0,-7.4,23.4,2,23.4,'wood_dark')]
    for k,y in enumerate((2.4,9.2,16)):
        t='crate_wet' if k==0 else 'crate_board'; e=.25*(k%2)
        for z0,z1 in ((-7.2+e,-5.8),(21.8,23.2-e)): o.append(b(-4.4,y,z0,20.4,y+6.2,z1,t))
        for x0,x1 in ((-7.2+e,-5.8),(21.8,23.2-e)): o.append(b(x0,y,-4.4,x1,y+6.2,20.4,t))
    for x in (-8,20.4):
        for z in (-8,20.4): o.append(b(x,0.4,z,x+3.6,23,z+3.6,'wood_dark'))
    # corner irons, top and bottom
    for x in (-8.4,20):
        for z in (-8.4,20):
            for y in (1.2,19.2): o.append(b(x,y,z,x+4.4,y+3.4,z+4.4,'crate_band'))
    o.append(b(-8.6,23,-8.6,24.6,24.6,24.6,'wood_dark'))
    for k in range(5): o.append(b(-8.2,24.6,-8+k*6.5,24.2,26+.3*(k%2),-8+k*6.5+6,'crate_board'))
    for x in (-1.6,14.6): o.append(b(x,-.3,-8.5,x+3,26.9,24.5,'crate_band'))
    o+=[b(-9.4,-.5,6.7,25.4,27.3,8,'rope'),b(-9.3,-.4,8.4,25.3,27.2,9.7,'rope')]
    o+=[b(6,27,6,10,28.8,10.4,'rope'),b(4.6,27.1,4.4,6.4,28.2,8,'rope'),b(9.6,27.1,8.6,11.4,28.2,12,'rope')]
    # rope beckets on the ends, and two painted buoys where the sea stands
    for x0,x1 in ((-10.2,-8.2),(24.2,26.2)): o+=[b(x0,17,2,x1,18.4,14,'rope'),b(x0+.2,17,1.2,x1-.2,21,2.6,'rope'),b(x0+.2,17,13.4,x1-.2,21,14.8,'rope')]
    for z0 in (-11.6,24.2): o+=[b(5.2,8,z0,10.8,14,z0+3.4,'crate_red'),b(5,10,z0-.2,11,12,z0+3.6,'cloth'),b(7.2,14,z0+.8,8.8,17.4,z0+2.4,'rope')]
    return o
M['part/floating_crate']=crate()
M['part/crate_mast']=[b(7.2,0,7.2,8.8,30,8.8,'wood_dark'),b(6.6,0,6.6,9.4,2,9.4,'crate_band'),b(7.4,17,7.4,8.6,18.4,14.4,'crate_band'),b(6.8,29.4,6.8,9.2,31,9.2,'brass'),b(6.9,14.5,6.9,9.1,16.4,9.1,'rope')]
M['part/crate_lantern']=[b(7.6,13.5,7.6,8.4,16,8.4,'iron_dark'),b(5.4,12,5.4,10.6,13.6,10.6,'crate_band'),b(5.2,5,5.2,10.8,6.4,10.8,'crate_band')]+[b(x,6,z,x+.9,12.4,z+.9,'iron_dark') for x in (5.5,9.6) for z in (5.5,9.6)]
M['part/crate_glow']=[b(6.1,6.4,6.1,9.9,12,9.9,'crate_glow')]
M['part/crate_flag']=[b(0,4.6,7.7,5.6,11.4,8.3,'crate_red')]
M['part/gull_body']=[b(6.4,6.6,3.5,9.6,9,11,'gull'),b(6.9,7,1.2,9.1,8.4,4,'gull'),b(6.7,7.4,10.5,9.3,9.6,13.2,'gull'),b(7.4,7.7,13,8.6,8.5,14.8,'brass')]
for _n,_z in (('gull_wing',0),('gull_wing_left',1)): M['part/'+_n]=[b(0,7.7,5.6 if not _z else 6.2,6,8.4,9.8 if not _z else 10.4,'gull_grey'),b(6,7.75,6 if not _z else 6.8,11,8.3,9.2 if not _z else 10,'gull_grey'),b(11,7.8,6.4 if not _z else 7.6,14.5,8.25,8.4 if not _z else 9.6,'gull_tip')]
def hook(t): return [b(7,2,7,9,11,9,t),b(4,1,7,12,3,9,t),b(2.5,1.5,7,4.5,6,9,t),b(11.5,1.5,7,13.5,6,9,t),b(7,1,4,9,3,12,t),b(7,1.5,2.5,9,6,4.5,t),b(7,1.5,11.5,9,6,13.5,t),b(6.2,10,6.2,9.8,12,9.8,'rope')]
M['part/hook_head']=hook('wood_dark'); M['part/hook_head_iron']=hook('iron'); M['part/hook_head_diamond']=hook('diamond')
def ball(t): return [b(5,5.6,5.6,11,10.4,10.4,t),b(5.6,5,5.6,10.4,11,10.4,t),b(5.6,5.6,5,10.4,10.4,11,t)]
M['part/shot']=ball('iron_dark'); M['part/shot_explosive']=ball('band')+[b(7.5,11,7.5,8.5,13,8.5,'rope')]; M['part/shot_incendiary']=ball('fire')
M['part/harpoon_shaft']=[b(7.4,7.4,-6,8.6,8.6,18,'wood'),b(7.1,7.1,17,8.9,8.9,22,'iron'),b(6,7.5,17,7.4,8.5,19,'iron'),b(8.6,7.5,17,10,8.5,19,'iron'),b(7,7,-6,9,9,-4,'rope')]
M['part/bolt_shaft']=[b(7.5,7.5,-5,8.5,8.5,14,'wood_light'),b(7.1,7.1,13,8.9,8.9,17,'iron'),b(6,7.7,-5,10,8.3,-1,'cloth'),b(7.7,6,-5,8.3,10,-1,'cloth')]
# hand tools
# what is left in the hand while the hook is out: a few turns of rope round the fist and a loose tail
M['item/hook_cast']=[b(6.4,3,6.4,9.6,5,9.6,'rope'),b(6.2,5.2,6.2,9.8,7,9.8,'rope'),b(7.2,7,7.2,8.8,11,8.8,'rope'),b(7.3,-4,7.3,8.7,3,8.7,'rope')]
def tool(head): return [b(7.2,-4,7.2,8.8,11,8.8,'wood'),b(6.6,-3,6.6,9.4,0,9.4,'rope')]+[((x0,y0+9,z0),(x1,y1+9,z1),t,r) for ((x0,y0,z0),(x1,y1,z1),t,r) in head]
M['item/wooden_hook']=tool(hook('wood_dark')); M['item/iron_hook']=tool(hook('iron')); M['item/diamond_hook']=tool(hook('diamond'))
# blade up: a T grip at the bottom, the hand low on the shaft, a tapered blade at the far end
M['item/paddle']=[b(7.2,-11,7.2,8.8,17,8.8,'wood'),b(5.4,-12.5,7,10.6,-10.5,9,'wood_dark'),b(6.8,2,6.8,9.2,5,9.2,'rope'),b(6.8,14.5,6.9,9.2,16.5,9.1,'rope'),b(6.4,16.5,7.4,9.6,18.5,8.6,'wood_light'),b(5.4,18.5,7.5,10.6,28,8.5,'wood_light'),b(6.3,28,7.5,9.7,29.5,8.5,'wood_light'),b(7.6,18,7.2,8.4,27,8.8,'wood')]
M['item/paddle_in_use']=M['item/paddle']
M['item/repair_hammer']=[b(7.2,-4,7.2,8.8,12,8.8,'wood'),b(4,11,6,12,15,10,'iron'),b(2.8,11.5,6.4,4,14.5,9.6,'iron_dark'),b(12,12,6.8,15,14,9.2,'iron_dark'),b(6.8,-3,6.8,9.2,1,9.2,'rope')]
M['item/rope']=[b(3,6,7,13,8,9,'rope'),b(3,4,7,5,11,9,'rope'),b(11,4,7,13,11,9,'rope'),b(3,10,7,13,12,9,'rope'),b(5,7,6.4,7,14,9.6,'rope'),b(4,2,7.2,13,4,8.8,'rope')]
# a piece of a ship's side: three frames, planks, plates that climb from the keel, a diamond wedge on each joint
M['item/netherite_hull']=[b(1,1,6.5,15,3.6,11.5,'wood_dark'),b(2.2,3,6,4,14.6,8.4,'wood_dark'),b(7.1,3,6,8.9,14.6,8.4,'wood_dark'),b(12,3,6,13.8,14.6,8.4,'wood_dark'),b(1.2,13,5.6,14.8,15,8.8,'wood')]+[
    b(1,3.4,8.2,8,7.4,10.6,'netherite'),b(8,3.4,8.2,15,7.4,10.6,'netherite'),b(1.6,7,7.9,14.4,10.4,10,'netherite'),b(1,10,7.6,8,13.4,9.4,'netherite'),b(8,10,7.6,15,13.4,9.4,'netherite'),b(1,1.8,10.4,15,3,12.2,'iron_dark'),
    b(7.2,4.6,10.4,8.8,6.2,11.2,'diamond'),b(3.4,11,9.2,4.8,12.4,10,'diamond'),b(11.2,11,9.2,12.6,12.4,10,'diamond')]
sc=[]
for (x,y,z) in ((5,3,6),(9,3,6),(7,6.4,7),(5,3,9.5),(9,3,9.5)): sc.append(b(x,y,z,x+3.4,y+3.4,z+3.4,'iron_dark'))
M['item/scatter_round']=sc+[b(4,2.4,5.4,13.2,3.4,13.4,'cloth')]
M['item/cannonball']=M['part/shot']; M['item/explosive_round']=M['part/shot_explosive']; M['item/incendiary_round']=M['part/shot_incendiary']
def flat(l): return l
M['item/harpoon']=M['part/harpoon_shaft']; M['item/reinforced_harpoon']=[(a,c,'iron_dark' if t=='wood' else t,r) for a,c,t,r in M['part/harpoon_shaft']]
M['item/bolt']=M['part/bolt_shaft']; M['item/piercing_bolt']=[(a,c,'iron_dark' if t=='wood_light' else 'diamond' if t=='iron' else t,r) for a,c,t,r in M['part/bolt_shaft']]; M['item/explosive_bolt']=M['part/bolt_shaft']+[b(6.4,6.4,8,9.6,9.6,12,'band')]

DISP_TOOL={'thirdperson_righthand':{'rotation':[0,-90,0],'translation':[0,5,1],'scale':[.8]*3},'thirdperson_lefthand':{'rotation':[0,90,0],'translation':[0,5,1],'scale':[.8]*3},'firstperson_righthand':{'rotation':[0,-90,12],'translation':[1,4,0],'scale':[.7]*3},'firstperson_lefthand':{'rotation':[0,90,-12],'translation':[1,4,0],'scale':[.7]*3},'gui':{'rotation':[25,-35,-40],'translation':[0,-1,0],'scale':[.62]*3},'ground':{'translation':[0,2,0],'scale':[.5]*3},'fixed':{'rotation':[0,180,0],'scale':[.7]*3}}
DISP_ROD=json.loads(json.dumps(DISP_TOOL)); DISP_ROD['gui']={'rotation':[20,55,0],'translation':[0,0,0],'scale':[.6]*3}
DISP_BALL=json.loads(json.dumps(DISP_TOOL)); DISP_BALL['gui']={'rotation':[25,35,0],'scale':[1.5]*3}
# these two are bigger than a ball and would spill over the edge of an inventory slot
DISP_COIL=json.loads(json.dumps(DISP_BALL)); DISP_COIL['gui']={'rotation':[25,35,0],'translation':[0,.6,0],'scale':[1.2]*3}
DISP_PILE=json.loads(json.dumps(DISP_BALL)); DISP_PILE['gui']={'rotation':[25,35,0],'translation':[-1.5,3.2,0],'scale':[1.2]*3}
DISP_HULL=json.loads(json.dumps(DISP_BALL)); DISP_HULL['gui']={'rotation':[18,28,0],'translation':[0,0,0],'scale':[.94]*3}; DISP_HULL['firstperson_righthand']={'rotation':[0,20,0],'translation':[1,3,0],'scale':[.5]*3}; DISP_HULL['firstperson_lefthand']={'rotation':[0,-20,0],'translation':[1,3,0],'scale':[.5]*3}
def mirror(d):
    for h in ('thirdperson','firstperson'):
        r=json.loads(json.dumps(d[h+'_righthand'])); r['rotation'][1]*=-1; r['rotation'][2]*=-1; d[h+'_lefthand']=r
    return d
FLAT={'gui':{'rotation':[0,0,-45],'scale':[.48]*3},'ground':{'rotation':[90,0,0],'translation':[0,1,0],'scale':[.5]*3},'fixed':{'rotation':[0,180,45],'scale':[.52]*3}}
# carried with the blade up and forward; while paddling the same model is turned over so the blade meets the water
DISP_PADDLE=mirror({'thirdperson_righthand':{'rotation':[50,0,0],'translation':[0,3,1],'scale':[.85]*3},'firstperson_righthand':{'rotation':[-8,22,-10],'translation':[1.5,1,-1],'scale':[.62]*3},**FLAT})
DISP_PADDLING=mirror({'thirdperson_righthand':{'rotation':[-131,0,0],'translation':[0,2,-1],'scale':[.85]*3},'firstperson_righthand':{'rotation':[180,0,0],'translation':[0,0,0],'scale':[.5]*3},**FLAT})
DISP_BLOCK=None
FACES=('north','east','south','west','up','down')
def uvs(f,t,face,wide=1,x=''):
    if x=='chart': return [0,0,16,16]
    x0,y0,z0=f; x1,y1,z1=t; s={'north':(x1-x0,y1-y0),'south':(x1-x0,y1-y0),'east':(z1-z0,y1-y0),'west':(z1-z0,y1-y0),'up':(x1-x0,z1-z0),'down':(x1-x0,z1-z0)}[face]; s=(s[0]/wide,s[1]/wide) if wide>1 else s   # a picture of 32 pixels covers two blocks
    o=(int(abs(x0*3+z0*5))%8,int(abs(y0*3))%8); u=min(16,s[0]); v=min(16,s[1]); a=min(o[0],16-u); c=min(o[1],16-v); return [round(a,2),round(c,2),round(a+u,2),round(c+v,2)]
# ---- no two visible faces may share a plane: the card cannot tell which is in front and they flicker
def spin(p,r):
    if not r: return p
    a=math.radians(r['angle']); o=r['origin']; i,k={'x':(1,2),'y':(2,0),'z':(0,1)}[r['axis']]; q=[p[n]-o[n] for n in range(3)]; q2=list(q)
    q2[i]=q[i]*math.cos(a)-q[k]*math.sin(a); q2[k]=q[i]*math.sin(a)+q[k]*math.cos(a); return [q2[n]+o[n] for n in range(3)]
def face(f,t,r,ax,hi):
    c=[]; u,v=[n for n in range(3) if n!=ax]
    for (a,d) in ((0,0),(1,0),(1,1),(0,1)):
        p=[0,0,0]; p[ax]=(t if hi else f)[ax]; p[u]=(t if a else f)[u]; p[v]=(t if d else f)[v]; c.append(np.array(spin(p,r)))
    n=np.zeros(3); n[ax]=1 if hi else -1; n=np.array(spin(n+np.array(r['origin']),r))-np.array(r['origin']) if r else n
    return n,c
def overlap(n,a,c):
    ax=[]                                                        # separating axis test inside the shared plane
    for q in (a,c):
        for i in range(4):
            e=q[(i+1)%4]-q[i]; m=np.linalg.norm(e)
            if m>1e-6: ax.append(np.cross(n,e/m))
    for x in ax:
        p=[x@k for k in a]; q=[x@k for k in c]
        if max(p)<=min(q)+.02 or max(q)<=min(p)+.02: return False
    return True
STEP=.05
def separate(boxes):
    B=[[list(f),list(t),x,r] for f,t,x,r in boxes]
    F=[]                                                         # biggest faces keep their place, smaller ones move out a hair
    for i,(f,t,x,r) in enumerate(B):
        if x=='net': continue
        for ax in range(3):
            for hi in (0,1): F.append((i,ax,hi,*face(f,t,r,ax,hi),np.prod([t[k]-f[k] for k in range(3) if k!=ax])))
    F.sort(key=lambda q:-q[5]); done=[]
    for i,ax,hi,n,c,_ in F:
        used=set()
        for i2,n2,c2,lv,d2 in done:
            if i2!=i and n@n2>.9999 and abs(n@c[0]-d2)<.02 and overlap(n,c,c2): used.add(lv)
        lv=0
        while lv in used: lv+=1
        done.append((i,n,c,lv,n@c[0]))
        # at the edge of the block the smaller face steps back instead, so it cannot run into the neighbouring block
        if lv: B[i][hi][ax]+=(1 if hi else -1)*lv*STEP*(-1 if not r and abs(B[i][hi][ax]-(16 if hi else 0))<1e-6 else 1)
    return [(tuple(f),tuple(t),x,r) for f,t,x,r in B]
def clashes(boxes):
    F=[(i,*face(f,t,r,ax,hi)) for i,(f,t,x,r) in enumerate(boxes) if x!='net' for ax in range(3) for hi in (0,1)]
    return sum(1 for a in range(len(F)) for c in range(a) if F[a][0]!=F[c][0] and F[a][1]@F[c][1]>.9999 and abs(F[a][1]@F[a][2][0]-F[c][1]@F[c][2][0])<.02 and overlap(F[a][1],F[a][2],F[c][2]))
FIXED=[0,0]
def model(name,boxes,display=None,particle=None):
    FIXED[0]+=clashes(boxes); boxes=separate(boxes); FIXED[1]+=clashes(boxes)
    used=sorted({q[2] for q in boxes}); els=[]; bb=[]
    for n,(f,t,x,r) in enumerate(boxes):
        fc={k:{'uv':uvs(f,t,k,T[x].width//16,x if k=='up' else ''),'texture':'#'+x} for k in FACES}
        if x=='net': fc={k:{'uv':[0,0,16,16],'texture':'#net'} for k in('north','south')}
        e={'from':[round(q,3) for q in f],'to':[round(q,3) for q in t],'faces':fc}
        if r: e['rotation']=r
        els.append(e)
        bb.append({'name':f'{x}_{n}','box_uv':False,'rescale':False,'locked':False,'from':list(f),'to':list(t),'autouv':0,'color':n%8,'origin':r['origin'] if r else [8,8,8],
                   **({'rotation':[r['angle'] if r['axis']==k else 0 for k in 'xyz']} if r else {}),'faces':{k:({'uv':fc[k]['uv'],'texture':used.index(x)} if k in fc else {'uv':[0,0,0,0],'texture':None}) for k in FACES},'type':'cube','uuid':str(uuid.uuid5(uuid.NAMESPACE_DNS,f'{name}{n}'))})
    js={'ambientocclusion':True,'textures':{**{k:'endlessocean:block/'+k for k in used},'particle':'endlessocean:block/'+(particle or used[0])},'elements':els}
    if any(k=='net' for k in used): js['render_type']='minecraft:cutout'
    if display: js['display']=display
    elif name.startswith('block/'): js={'parent':'minecraft:block/block',**js}
    w(f'{A}models/{name}.json',js)
    def src(k): o=io.BytesIO(); T[k].save(o,'PNG'); return 'data:image/png;base64,'+base64.b64encode(o.getvalue()).decode()
    w(f'art/blockbench/{name.replace("/","_")}.bbmodel',{'meta':{'format_version':'4.10','model_format':'java_block','box_uv':False},'name':name.split('/')[-1],'parent':'','ambientocclusion':True,'front_gui_light':False,'visible_box':[1,1,0],'variable_placeholders':'','variable_placeholder_buttons':[],'unhandled_root_fields':{},'resolution':{'width':16,'height':16},'elements':bb,'outliner':[q['uuid'] for q in bb],
        'textures':[{'path':'','name':k+'.png','folder':'block','namespace':'endlessocean','id':k,'width':T[k].width,'height':T[k].height,'uv_width':16,'uv_height':16,'particle':k==(particle or used[0]),'render_mode':'default','mode':'bitmap','saved':False,'uuid':str(uuid.uuid5(uuid.NAMESPACE_DNS,k)),'source':src(k)} for k in used],'display':display or {}})
for n,x in M.items():
    d=None
    if n.startswith('item/'):
        k=n[5:]; d=DISP_PADDLE if k=='paddle' else DISP_PADDLING if k=='paddle_in_use' else DISP_ROD if 'harpoon' in k or 'bolt' in k else DISP_COIL if k=='rope' else DISP_PILE if k=='scatter_round' else DISP_HULL if k=='netherite_hull' else DISP_BALL if 'round' in k or 'ball' in k else DISP_TOOL
    model(n,x,d)
f=f'{A}models/item/paddle.json'; p=json.load(open(f)); p['gui_light']='front'; p['overrides']=[{'predicate':{'endlessocean:paddling':1},'model':'endlessocean:item/paddle_in_use'}]; w(f,p)
for h in ('wooden_hook','iron_hook','diamond_hook'): f=f'{A}models/item/{h}.json'; p=json.load(open(f)); p['overrides']=[{'predicate':{'endlessocean:cast':1},'model':'endlessocean:item/hook_cast'}]; w(f,p)
cube=lambda t:{'parent':'minecraft:block/cube_all','textures':{'all':'endlessocean:block/'+t}}
w(A+'models/block/foundation.json',cube('foundation')); w(A+'models/block/reinforced_foundation.json',cube('reinforced_foundation'))
w(A+'models/block/raft_core.json',{'parent':'minecraft:block/cube','textures':{'up':'endlessocean:block/core_top','down':'endlessocean:block/core_side','north':'endlessocean:block/core_side','south':'endlessocean:block/core_side','east':'endlessocean:block/core_side','west':'endlessocean:block/core_side','particle':'endlessocean:block/core_side'}})
model_bb=lambda n,t:None
for n in ('foundation','reinforced_foundation'): w(f'art/blockbench/block_{n}.bbmodel',json.loads(json.dumps({'meta':{'format_version':'4.10','model_format':'java_block','box_uv':False},'name':n,'resolution':{'width':16,'height':16},'elements':[{'name':'cube','box_uv':False,'from':[0,0,0],'to':[16,16,16],'origin':[8,8,8],'faces':{k:{'uv':[0,0,16,16],'texture':0} for k in FACES},'type':'cube','uuid':str(uuid.uuid5(uuid.NAMESPACE_DNS,n))}],'outliner':[str(uuid.uuid5(uuid.NAMESPACE_DNS,n))],'textures':[{'name':n+'.png','folder':'block','namespace':'endlessocean','id':'0','source':'data:image/png;base64,'+base64.b64encode(open(f'{A}textures/block/{n}.png','rb').read()).decode()}]})))

# ---------------------------------------------------------------- block states (models face south, +z)
Y={'south':0,'west':90,'north':180,'east':270}
def facing(m,off=0): return {'variants':{f'facing={k}':{'model':'endlessocean:block/'+m,'y':(v+off)%360} for k,v in Y.items()}}
for n in ('port_bench','ship_wheel','rudder','anchor','cannon','harpoon_launcher','ballista','collection_net'): w(f'{A}blockstates/{n}.json',facing(n))
w(A+'blockstates/mirror.json',{'variants':{f'pose={p}':{'model':f'endlessocean:block/mirror_{p if 2<=p<=5 else (p+4)%8}',**({} if 2<=p<=5 else {'y':90})} for p in range(8)}}); w(A+'models/item/mirror.json',{'parent':'endlessocean:block/mirror_2'})
w(A+'blockstates/raft_core.json',facing('raft_core',180))   # the arrow is drawn pointing north
for n in ('foundation','reinforced_foundation','rope_coil'): w(f'{A}blockstates/{n}.json',{'variants':{'':{'model':'endlessocean:block/'+n}}})
for _n,_h,_yards,_bare in (('sail',5,(),{}),('medium_sail',9,(5,),{1:'rope',2:'iron'}),('large_sail',14,(7,10),{1:'rope',2:'iron',4:'iron'}),('grand_sail',20,(8,12,16),{1:'rope',2:'iron',4:'iron',6:'iron'})):
    w(f'{A}blockstates/{_n}.json',{'variants':{f'facing={k},part={p}':{'model':f'endlessocean:block/{_n}_'+('base' if p==0 else 'top' if p>=_h-1 else 'band' if p in _yards else _bare.get(p,'mast')),'y':v} for k,v in Y.items() for p in range(20)}})
for n in ('raft_core','foundation','reinforced_foundation','rope_coil','collection_net'): w(f'{A}models/item/{n}.json',{'parent':'endlessocean:block/'+n})
# block items show the whole machine, moving part included
def merge(n,parts,scale,shift=(0,0,0)):
    el=[]
    for p,(dx,dy,dz) in parts: el+=[((f[0]+dx,f[1]+dy,f[2]+dz),(t[0]+dx,t[1]+dy,t[2]+dz),x,None if not r else {**r,'origin':[r['origin'][0]+dx,r['origin'][1]+dy,r['origin'][2]+dz]}) for f,t,x,r in M[p]]
    c=[(q0,q1,x,r) for q0,q1,x,r in el if all(-16<=v<=32 for v in q0+q1)]
    d={'gui':{'rotation':[28,215,0],'translation':list(shift),'scale':[scale]*3},'ground':{'translation':[0,3,0],'scale':[.3]*3},'fixed':{'scale':[.5]*3},'thirdperson_righthand':{'rotation':[75,45,0],'translation':[0,2.5,0],'scale':[.35]*3},'firstperson_righthand':{'rotation':[0,45,0],'scale':[.35]*3},'firstperson_lefthand':{'rotation':[0,225,0],'scale':[.35]*3}}
    model('item/'+n,c,d)
merge('port_bench',[('block/port_bench',(0,-1,0))],.56,(0,-.4,0)); merge('ship_wheel',[('block/ship_wheel',(0,-3,0)),('part/wheel_rim',(0,5.5,-4.5))],.52,(0,-1,0)); merge('rudder',[('block/rudder',(0,4,0)),('part/rudder_blade',(0,4,0))],.44,(0,1.7,0))
merge('anchor',[('part/anchor_iron',(0,0,0))],.8); merge('cannon',[('block/cannon',(0,0,-4)),('part/cannon_barrel',(0,2,-4))],.5); merge('harpoon_launcher',[('block/harpoon_launcher',(0,0,0)),('part/harpoon_arm',(0,2,-2))],.55); merge('ballista',[('block/ballista',(0,0,0)),('part/ballista_bow',(0,2,-2))],.5)
M['sailcloth']=[b(-4,2,8,20,18,8.6,'cloth'),b(-6,18,7,22,20.5,9.6,'wood'),b(6.6,-10,7,9.4,24,9.6,'wood_dark')]; merge('sail',[('sailcloth',(0,0,0))],.48,(0,.3,0))
M['sailcloth2']=[b(-4,-6,8,20,6,8.6,'cloth'),b(-6,6,7,22,8,9.6,'wood'),b(-1,9.5,8,17,19,8.6,'cloth'),b(-2.5,19,7,18.5,21,9.6,'wood'),b(6.4,-14,7,9.6,25,9.8,'wood_dark')]; merge('medium_sail',[('sailcloth2',(0,0,0))],.44,(0,.3,0))
M['sailcloth3']=[b(-6,-9,8,22,1,8.6,'cloth'),b(-8,1,7,24,3,9.6,'wood'),b(-3,4,8,19,12,8.6,'cloth'),b(-5,12,7,21,14,9.6,'wood'),b(1,15,8,15,21,8.6,'cloth'),b(0,21,7,16,22.6,9.6,'wood'),b(6.2,-15,7,9.8,27,9.8,'wood_dark')]; merge('large_sail',[('sailcloth3',(0,0,0))],.41,(0,.3,0))
M['sailcloth4']=[b(-10,-11,8,26,-3,8.6,'cloth'),b(-12,-3,7,28,-1,9.6,'wood'),b(-7,0,8,23,7,8.6,'cloth'),b(-9,7,7,25,9,9.6,'wood'),b(-3,10,8,19,16,8.6,'cloth'),b(-5,16,7,21,18,9.6,'wood'),b(2,19,8,14,24,8.6,'cloth'),b(1,24,7,15,25.6,9.6,'wood'),b(6,-15,7,10,30,10,'wood_dark')]; merge('grand_sail',[('sailcloth4',(0,0,0))],.37,(0,-.3,0))

# ---------------------------------------------------------------- the heart, drawn pixel by pixel
def heart(i,r):
    i[...,3]=0
    rows=['................','..xxxx....xxxx..','.xxxxxx..xxxxxx.','.xxxxxxxxxxxxxx.','.xxxxxxxxxxxxxx.','.xxxxxxxxxxxxxx.','.xxxxxxxxxxxxxx.','..xxxxxxxxxxxx..','...xxxxxxxxxx...','....xxxxxxxx....','.....xxxxxx.....','......xxxx......','.......xx.......']
    on=lambda x,y: 0<=y<len(rows) and 0<=x<16 and rows[y][x]=='x'
    for y in range(16):
        for x in range(16):
            if not on(x,y): continue
            edge=not all(on(x+a,y+c) for a,c in ((1,0),(-1,0),(0,1),(0,-1)))
            k=1-(x+y)/30; col=np.array((18,70,92)) if edge else np.array((36,150,170))*(.62+.6*k)
            if not edge and (y+int(1.6*math.sin(x*.9)))%4==0: col=np.array((150,238,232))*(.75+.3*k)   # a tide line through it
            i[y,x]=(*np.clip(col,0,255),255)
    for (x,y) in ((3,3),(4,3),(3,4)): i[y,x]=(236,255,252,255)
    for (x,y) in ((8,7),(9,8)): i[y,x]=(214,70,92,255)
tex('tidal_heart',(0,0,0),heart,16,'item'); w(A+'models/item/tidal_heart.json',{'parent':'minecraft:item/generated','textures':{'layer0':'endlessocean:item/tidal_heart'}})

# ---------------------------------------------------------------- coins and papers, drawn by hand: art/upgrades
import shutil
PAPER=['upgrade_speed','upgrade_cannon_damage','upgrade_hull','upgrade_crew']
os.makedirs(A+'textures/gui',exist_ok=True)
for _n in ['gold_coin']+PAPER: shutil.copyfile(f'art/upgrades/item/{_n}.png',f'{A}textures/item/{_n}.png'); w(f'{A}models/item/{_n}.json',{'parent':'minecraft:item/generated','textures':{'layer0':'endlessocean:item/'+_n}})
for _n in ['slot_'+k for k in PAPER]+['tab_ship_upgrades']: shutil.copyfile(f'art/upgrades/gui/{_n}.png',f'{A}textures/gui/{_n}.png')

# ---------------------------------------------------------------- pictures of the action wheel, one letter a pixel; a dark rim is added around them
PIC={'menu':"""
.......g........
.......gww......
....w..gwwww....
...ww..gwwwww...
...www.gwwwwww..
..wwww.gwwwwww..
..wwww.gwwwww...
.wwwww.gwww.....
.......g........
.......g........
bbbbbbbbbbbbbbb.
.bBBBBBBBBBBBb..
..bBBgBBgBBBb...
...bbbbbbbbb....
.s..ss..ss..ss..
s.ss..ss..ss..s.""",'drop':"""
......ggg.......
.....g...g......
.....g...g......
......ggg.......
...wwwwwwwww....
.......s........
.......s........
.......s........
.......s........
.s.....s.....s..
sss....s....sss.
.ss....s....ss..
..ss...s...ss...
...sssssssss....
.....sssss......
.......s........""",'raise':"""
.......w........
......www.......
.....wwwww......
.......w........
......ggg.......
.....g...g......
......ggg.......
...wwwwwwwww....
.......s........
.......s........
.s.....s.....s..
sss....s....sss.
.ss....s....ss..
..sssssssssss...
....sssssss.....
................""",'name':"""
............ww..
...........wwww.
..........wwwws.
.........wwwws..
........wwwws...
.......wwwws....
.......wwws.....
......gwws......
......gs........
.....g..........
.....g..........
....g...........
................
.bb..bbb..bbbb..
b..bb...bb....b.
................""",'repairs':"""
....sssss.......
...sssssss......
..ssswwssss.....
..ss.bb.ssss....
.....bb..sss....
.....bb...s.....
.....bb.........
.....bb.........
.....bb.........
.....bb.........
.....bb.........
................
BBBBBBBBBBBBBBB.
BBgBBBBBBBBBgBB.
bbbbbbbbbbbbbbb.
................""",'free':"""
..b.............
..bgggg...gg....
..bggggggggg....
..bggwggwggg....
..bgggggggg.....
..bggwwwggg.....
..bgggggggggg...
..bggg...gggg...
..b.............
..b.............
..b.............
..b.............
..b.............
..b.............
.bbb............
................"""}
INK=dict(g=(226,186,108),w=(240,235,220),s=(158,172,182),b=(112,76,44),B=(158,112,66))
def pic(name,rows):
    rows=rows.strip('\n').split('\n'); assert len(rows)==16 and all(len(q)==16 for q in rows),(name,[len(q) for q in rows]); on=lambda x,y: 0<=y<16 and 0<=x<16 and rows[y][x]!='.'
    def f(i,r):
        i[...]=0
        for y in range(16):
            for x in range(16):
                if on(x,y): i[y,x]=(*INK[rows[y][x]],255); i[y,x,:3]+=10 if not on(x-1,y-1) else -10 if not on(x+1,y+1) else 0
                elif any(on(x+a,y+c) for a,c in ((1,0),(-1,0),(0,1),(0,-1))): i[y,x]=(12,18,22,200)
    tex(name,(0,0,0),f,folder='gui/orders')
for k,v in PIC.items(): pic(k,v)
# ---------------------------------------------------------------- the ledger of the Port Bench: a sheet of paper on the desk
def ledger():
    r=np.random.default_rng(77); W,H=316,206; g=np.zeros((256,512,4),float)
    def wood(x,y,w_,h_,c,line=5):
        p=np.zeros((h_,w_,3))+c; p+=r.normal(0,3,(h_,w_,1))+r.normal(0,5,(h_,1,1)); p[::line]-=22; g[y:y+h_,x:x+w_,:3]=p; g[y:y+h_,x:x+w_,3]=255
    wood(0,0,W,H,(96,64,38),17); g[:2,:W,:3]=g[H-2:H,:W,:3]=(52,33,19); g[:H,:2,:3]=g[:H,W-2:W,:3]=(52,33,19); g[2,2:W-2,:3]+=26; g[2:H-2,2,:3]+=20
    for x,y in ((5,5),(W-9,5),(5,H-9),(W-9,H-9)): g[y:y+4,x:x+4,:3]=(198,154,66); g[y+3,x:x+4,:3]=(130,96,40); g[y,x,:3]=(240,208,130)
    def sheet(x,y,w_,h_):
        g[y+2:y+h_+2,x+2:x+w_+2,:3]*=.62; k=8; p=np.zeros((h_,w_,3))+(222,200,154); c=r.normal(0,1,(h_//k+2,w_//k+2)); yy,xx=np.mgrid[0:h_,0:w_]; fy,fx=yy/k,xx/k; a,b_=fy.astype(int),fx.astype(int); u,v=(fy-a),(fx-b_)
        s=(c[a,b_]*(1-u)*(1-v)+c[a+1,b_]*u*(1-v)+c[a,b_+1]*(1-u)*v+c[a+1,b_+1]*u*v)[...,None]; p+=s*5+r.normal(0,1.6,(h_,w_,1)); e=np.minimum(np.minimum(xx,w_-1-xx),np.minimum(yy,h_-1-yy))[...,None]; p-=np.clip(7-e,0,7)*(5,6,7)
        on=(e[...,0]>0)|(r.random((h_,w_))<.72); g[y:y+h_,x:x+w_,:3][on]=p[on]
    sheet(9,8,126,190); sheet(138,8,169,190)
    for y in range(29,190,26): g[y,16:128,:3]=g[y,16:128,:3]*.8+np.array((120,84,50))*.2
    g[24,144:301,:3]=(150,112,70); g[96,144:301,:3]=(150,112,70); g[143,144:301,:3]=g[143,144:301,:3]*.8+np.array((120,84,50))*.2
    for x in range(150,298,12): g[27:94,x,:3]=g[27:94,x,:3]*.93+np.array((120,150,160))*.07
    for y in range(33,94,12): g[y,144:301,:3]=g[y,144:301,:3]*.93+np.array((120,150,160))*.07
    # chosen row, the mark of a ship of the team, buttons in three states
    g[40:65,316:432]=(150,104,52,70); g[40:65,316:318]=(156,47,34,255); g[40,316:432]=g[64,316:432]=(110,72,36,110)
    for (cx,cy) in ((319,70),(324,70)): 
        for yy in range(9):
            for xx in range(11):
                X,Y=316+xx-cx,68+yy-cy
                if X*X+Y*Y<=3.2 or (Y>=3 and abs(X)<=2.4-(Y==3)*.8 and Y<=6): g[68+yy,316+xx]=(110,72,36,255)
    for k,c in enumerate(((118,78,44),(146,98,54),(120,102,80))):
        y=80+19*k; wood(316,y,116,18,c,6); g[y,316:432,:3]=g[y+17,316:432,:3]=(52,33,19); g[y:y+18,316,:3]=g[y:y+18,431,:3]=(52,33,19); g[y+1,317:431,:3]+=24
        for x in (319,428): g[y+8:y+10,x-1:x+1,:3]=(198,154,66) if k<2 else (130,116,92)
    p=f'{A}textures/gui/port_bench.png'; os.makedirs(os.path.dirname(p),exist_ok=True); Image.fromarray(np.clip(g,0,255).astype('uint8'),'RGBA').save(p)
ledger()

# ---------------------------------------------------------------- autumn leaves
import leaf_textures   # drawn by the crews' painter, see there
for _n in leaf_textures.KINDS:
    _f=[f'{A}textures/block/{_n}_{_k}.png' for _k in (0,1)]
    if not all(map(os.path.exists,_f)):   # the painter tries many layouts, which takes most of a minute; delete the pictures to have them drawn again
        for _p,_i in zip(_f,leaf_textures.make(_n)): _i.save(_p)
    for _k in (0,1):
        w(f'{A}models/block/{_n}_{_k}.json',{'parent':'minecraft:block/cube_all','render_type':'minecraft:cutout_mipped','textures':{'all':f'endlessocean:block/{_n}_{_k}'}})
    w(f'{A}blockstates/{_n}.json',{'variants':{'':[{'model':f'endlessocean:block/{_n}_{k}'} for k in (0,1)]}})   # both fit each other at every edge as long as nothing is turned
    w(f'{A}models/item/{_n}.json',{'parent':f'endlessocean:block/{_n}_0'})

import dry_grass
_f=[f'{A}textures/block/dry_grass_{k}.png' for k in (0,1)]
for _k,_i in enumerate(dry_grass.make()): _i.save(_f[_k]); w(f'{A}models/block/dry_grass_{_k}.json',{'parent':'minecraft:block/cross','render_type':'minecraft:cutout','textures':{'cross':f'endlessocean:block/dry_grass_{_k}'}})
w(A+'blockstates/dry_grass.json',{'variants':{'':[{'model':f'endlessocean:block/dry_grass_{k}'} for k in (0,1)]}}); w(A+'models/item/dry_grass.json',{'parent':'minecraft:item/generated','textures':{'layer0':'endlessocean:block/dry_grass_0'}})

# ---------------------------------------------------------------- language
L={'itemGroup.endlessocean':'Endless Ocean','key.categories.endlessocean':'Endless Ocean','key.endlessocean.return':'Return to Ship',
'block.endlessocean.raft_core':'Raft Core','block.endlessocean.mirror':'Turning Mirror','block.endlessocean.foundation':'Foundation','block.endlessocean.reinforced_foundation':'Reinforced Foundation','block.endlessocean.sail':'Small Sail','block.endlessocean.medium_sail':'Medium Sail','block.endlessocean.large_sail':'Large Sail','block.endlessocean.grand_sail':'Grand Sail','block.endlessocean.ship_wheel':'Ship Wheel','block.endlessocean.rudder':'Rudder','block.endlessocean.anchor':'Anchor','block.endlessocean.collection_net':'Collection Net','block.endlessocean.autumn_leaves':'Autumn Leaves','block.endlessocean.golden_leaves':'Golden Leaves','block.endlessocean.dry_grass':'Dry Grass','block.endlessocean.rope_coil':'Coil of Rope','block.endlessocean.port_bench':'Port Bench','block.endlessocean.cannon':'Cannon','block.endlessocean.harpoon_launcher':'Harpoon Launcher','block.endlessocean.ballista':'Ballista',
'item.endlessocean.wooden_hook':'Wooden Hook','item.endlessocean.iron_hook':'Iron Hook','item.endlessocean.diamond_hook':'Diamond Hook','item.endlessocean.paddle':'Paddle','item.endlessocean.repair_hammer':'Repair Hammer','item.endlessocean.rope':'Rope','item.endlessocean.netherite_hull':'Netherite Reinforced Hull','item.endlessocean.netherite_hull.desc':'Fits a whole ship. Running aground, ramming, waves and storms no longer damage her','item.endlessocean.tidal_heart':'Tidal Heart','item.endlessocean.tidal_heart.desc':'+%s hearts, forever','item.endlessocean.cannonball':'Cannonball','item.endlessocean.explosive_round':'Explosive Round','item.endlessocean.incendiary_round':'Incendiary Round','item.endlessocean.scatter_round':'Scatter Round','item.endlessocean.harpoon':'Harpoon','item.endlessocean.reinforced_harpoon':'Reinforced Harpoon','item.endlessocean.bolt':'Ballista Bolt','item.endlessocean.piercing_bolt':'Piercing Bolt','item.endlessocean.explosive_bolt':'Explosive Bolt',
'endlessocean.storm.coming':'A storm is coming: furl the sails and turn into the waves','endlessocean.storm.passed':'The storm has passed','endlessocean.place.no_edge':'This has to go at the edge of the ship','endlessocean.heart.gained':'The sea has made you stronger: +%s hearts','endlessocean.heart.full':'Your heart can hold no more of the sea',
'entity.endlessocean.floating_container':'Old Flotsam','entity.endlessocean.debris':'Old Flotsam','entity.endlessocean.hook':'Hook','entity.endlessocean.ship_projectile':'Shot','entity.endlessocean.rift':'Rift','entity.endlessocean.floating_crate':'Floating Crate',
'death.attack.endlessocean.ship_weapon':'%1$s was blown out of the water by %2$s','death.attack.endlessocean.ship_weapon.item':'%1$s was blown out of the water by %2$s using %3$s','death.attack.endlessocean.ship_weapon.player':'%1$s was blown out of the water while fighting %2$s',
'endlessocean.wheel.no_ship':'This wheel only answers aboard your own ship','endlessocean.station.busy':'Someone is already using this','endlessocean.weapon.no_ammo':'No ammunition','endlessocean.hammer.core':'The Raft Core cannot be damaged','endlessocean.hammer.no_material':'You need matching material to repair this',
'endlessocean.helm.sails':'Sails %s of %s','endlessocean.helm.no_sails':'No sails','endlessocean.helm.speed':'%s blocks/s','endlessocean.helm.anchor.up':'Anchor up','endlessocean.helm.anchor.falling':'Anchor away','endlessocean.helm.anchor.holds':'Anchor holds','endlessocean.helm.anchor.rising':'Raising anchor','endlessocean.helm.sound':'Hull sound','endlessocean.helm.leaks':'Holes: %s','endlessocean.helm.flooded':'Flooded %s%%','endlessocean.helm.hint':'%s: own eyes   Mouse wheel: closer or further   %s: let go',
'endlessocean.temple.stirs':'Something huge moves beneath the waves','endlessocean.temple.sealed':'The temple cannot be harmed while its guardian lives','endlessocean.temple.kept_out':'Something in the temple throws you back','endlessocean.temple.wakes':'The guardian of the temple wakes','endlessocean.temple.open':'The guardian is dead. The temple opens',
'endlessocean.hook.hint':'Hold %s to reel in, %s to let out rope, %s to let go','endlessocean.hook.slips':'The hook finds no hold on the sealed temple',
'endlessocean.grave.aboard':'Your grave stands on the deck of %s','endlessocean.grave.aboard.things':'Your things lie on the deck of %s','endlessocean.grave.waits':'Your grave will stand on the deck of %s','endlessocean.grave.waits.things':'Your things will lie on the deck of %s','endlessocean.grave.afloat':'Your grave floats at %s, %s','endlessocean.grave.afloat.things':'Your things float at %s, %s','endlessocean.home.gone':'Your ship is gone','endlessocean.rescue.offer':'Stranded. Press %s to return to your ship',
'endlessocean.core.launched':'A raft is afloat. Build outward from it, and name it with a name tag','endlessocean.core.no_water':'This needs open water close by, three blocks wide','endlessocean.core.no_lava':'This needs open lava close by, three blocks wide','endlessocean.core.on_ship':'There is a ship here already','endlessocean.core.too_big':'Only a bare raft of nine blocks can be taken out of the water',
'endlessocean.place.no_height':'There has to be room for a mast %s blocks tall','endlessocean.ship.not_yours':'%s does not answer to you','endlessocean.ship.unnamed':"%s's ship",'endlessocean.ship.ghost':'Pirate ship','endlessocean.ship.derelict':'Derelict','endlessocean.ship.sinking':'%s is going down!'}
for g,names in {'volume':{'oceanAmbience':'Ocean ambience','waves':'Waves','storms':'Storms','shipDamage':'Ship damage','sailingEquipment':'Sailing equipment','weapons':'Weapons','hooks':'Hooks','bossAudio':'Boss audio'},'music':{'greatExit':'Great Exit','greatExitVolume':'Great Exit volume','pirateBattle':'Pirate Battle','pirateBattleVolume':'Pirate Battle volume','leviathanFight':'Leviathan Fight','leviathanFightVolume':'Leviathan Fight volume'},'graphics':{'renderWaves':'Moving sea','waveRange':'Wave distance (chunks)','cameraRocking':'Camera rocking'},'helm':{'birdsEyeView':"Bird's-eye view at the wheel",'viewDistance':'View distance','viewSeconds':'Way up (seconds)','viewReturns':'Return behind the ship while steering','reduceMotion':'Reduce motion','helmDisplay':'Display at the wheel','lastZoom':'Last zoom','hintsShown':'Times the keys were shown'}}.items():
    L['endlessocean.configuration.'+g]=g.capitalize()
    for k,v in names.items(): L['endlessocean.configuration.'+k]=v
for k in __import__('re').findall(r'(?:defineInRange|push|curve|define)\((?:b, )?"(\w+)"',open('src/main/java/com/raftime/endlessocean/EOConfig.java').read()):
    L.setdefault('endlessocean.configuration.'+k,__import__('re').sub('([A-Z])',lambda m:' '+m[1].lower(),k).capitalize())
CONF=dict(port='Port Bench',berthReach='Search for a berth (blocks)',calmSeconds='Wait after a fight (seconds)',navigation='Sailing',windShift='Effect of the wind on sails',anchorHold='Anchor strength',ramDamage='Ramming damage',recoil='Weapon recoil',flooding='Flooding',floodRate='Water through one hole (blocks per second)',drainRate='Pumping speed (blocks per second)',hearts='Tidal Hearts',rudderDegrees='Largest rudder angle',turnRate='Turning speed',paddlePower='Paddle strength',paddleMaxSpeed='Top speed with paddles',anchorDropTicks='Anchor drop time (ticks)',anchorRaiseTicks='Anchor raise time (ticks)',impactDamageSpeed='Safe collision speed',
 stormMinMinutes='Shortest time between storms (minutes)',stormMaxMinutes='Longest time between storms (minutes)',peakMinSeconds='Shortest storm peak (seconds)',peakMaxSeconds='Longest storm peak (seconds)',rampSeconds='Storm build-up time (seconds)',calmWaveMin='Smallest calm waves',calmWaveMax='Largest calm waves',stormSeaMin='Smallest storm waves',stormSeaMax='Largest storm waves',bossSea='Waves during the Leviathan fight',rogueChance='Rogue wave chance',rogueSeaMin='Smallest rogue wave',rogueSeaMax='Largest rogue wave',
 stormDanger='Storm danger',stormDamage='Storm damage (0 = off)',waveSlamDamage='Wave slam damage',waveSlamMinSeconds='Shortest time between wave slams (seconds)',waveSlamMaxSeconds='Longest time between wave slams (seconds)',gustMinSeconds='Shortest time between gusts (seconds)',gustMaxSeconds='Longest time between gusts (seconds)',sailTearChance='Chance a gust tears an open sail',lightningMinSeconds='Shortest time between strikes on the ship (seconds)',lightningMaxSeconds='Longest time between strikes on the ship (seconds)',lightningHearts='Hearts lost to a direct strike',lightningHullDamage='Lightning damage to the ship',lightningRodRadius='Lightning rod reach (blocks)',
 strandedSeconds='Time before rescue (seconds)',strandedDistance='Distance before rescue (blocks)',respawnOnShip='Respawn on the last ship',gravesOnShip='Graves on the ship',gathering='Crates and nets',floatingCrates='Floating crates',crateMinMinutes='Shortest time under sail between crates (minutes)',crateMaxMinutes='Longest time under sail between crates (minutes)',netMinutes='Time between two catches of one net (minutes)',
 upgrades='Ship upgrades',speedPaper='Each speed paper adds (share)',speedPapersMost='Most speed papers on a ship',cannonPaper='Each cannon paper adds (share)',hullPaper='Each hull paper adds (share)',crewPaper='Each crew paper adds (share)',coins='Gold coins',coinChance='Share of chests with coins',coinMin='Fewest coins in a chest',coinMax='Most coins in a chest',
 grapple='Grappling hooks',hookGrapple='Hooks bite into blocks and ships',hookReach='Rope length (times normal)',hookReelSpeed='Reeling speed (times normal)',hookSwing='Swing strength (times normal)',hints='Hints',hookHint='Show the grapple keys once',
 cannonDamage='Cannon damage',cannonReloadTicks='Cannon reload time (ticks)',harpoonReloadTicks='Harpoon reload time (ticks)',ballistaReloadTicks='Ballista reload time (ticks)',
 boss='Leviathan',breachMinSeconds='Shortest time between surface attacks (seconds)',breachMaxSeconds='Longest time between surface attacks (seconds)',shipHit='Damage to the ship per hit',leviathanSize='Leviathan size (times normal)',leashBlocks='Farthest distance from the ship (blocks)',maxExtraHearts='Most extra hearts per player')
TIPS=dict(floatingCrates='Crates of ship stores and one to three treasures, far out at sea ahead of a ship under way',crateMinMinutes='Only time under way counts. A ship at rest never gets a crate',crateMaxMinutes='Only time under way counts. A ship at rest never gets a crate',netMinutes='Only while the ship moves and the net hangs in the water. 0 turns it off',rudderDegrees='How far the rudder swings to either side, in degrees',anchorDropTicks='20 ticks are one second',anchorRaiseTicks='20 ticks are one second',peakMinSeconds='How long a storm stays at full strength',peakMaxSeconds='How long a storm stays at full strength',rampSeconds='How long a storm takes to reach full strength',calmWaveMin='Wave height in blocks',calmWaveMax='Wave height in blocks',stormSeaMin='Wave height in blocks',stormSeaMax='Wave height in blocks',rogueSeaMin='Wave height in blocks',rogueSeaMax='Wave height in blocks',
 strandedSeconds='How long a player must be away from the ship before they are offered a way back',strandedDistance='How far from the ship a player counts as stranded',gravesOnShip='Graves and dropped things of those who die aboard or at sea come to the deck of their ship, or to the surface if there is none',respawnOnShip='Players who die come back on the last ship of their own or their team they were aboard. If she is stored, sunk or gone, at their bed',greatExit='Music by Derelictive. Builds up while you are on a ship at the spawn island and breaks free once you are 30 blocks out',pirateBattle='Music by Derelictive. One of four pieces, drawn for each battle, plays while an enemy ship is attacking you',leviathanFight='Music by Derelictive. Plays during the fight with the guardian of the End temple',waveRange='How far from you the waves are drawn. Water farther out lies still',
 oceanAmbience='The steady sound of open water',shipDamage='Collisions and breaking planks',sailingEquipment='Sails, anchor, paddles and hammer')
for k,v in CONF.items(): assert 'endlessocean.configuration.'+k in L,k; L['endlessocean.configuration.'+k]=v
for k,v in TIPS.items(): assert 'endlessocean.configuration.'+k in L,k; L['endlessocean.configuration.'+k+'.tooltip']=v
L['endlessocean.configuration.title']='Endless Ocean'
# the Port Bench
L.update({'endlessocean.port.'+k:v for k,v in {'title':'Port Ledger','store':'Store','summon':'Summon','store.hint':'Take her out of the water with all her cargo. Animals and Echoes are set down here','summon.hint':'She will lie at anchor in open water close by, her bow to the sea','none':'No ships yet','none.hint':'Launch a raft with a Raft Core. Every ship you or your team own is entered here',
 'is.stored':'Stored','is.near':'At sea, %s blocks off','is.far':'At sea, %s','size':'%s blocks','size.of':'%s blocks, owned by %s','crew':'Crew of %s','crew.none':'No crew','condition':'Hull %s%%','water':'%s blocks of water','plated':'Netherite hull','no_picture':'Not seen lately',
 'fetching':'Sending word to the ship...','searching':'Looking for a berth... %s blocks out','stored':'%s is stored','arrived':'%s lies at anchor %s blocks to the %s','ashore':'%s has been stored. You were set down at the Port Bench',
 'unknown':'This ship is not yours any more','busy':'There is an order for her already','one_at_a_time':'One order at a time','wait':'The harbour master is still writing','sinking':'She is going down','is_stored':'She is stored already','bench_afloat':'Ships can only be called from a bench on land','no_sea':'There is no sea here','burns':'She would not survive on the lava','too_heavy':'She is too heavy to float here',
 'fighting':'She was in a fight. Wait %s seconds','bench_aboard':'This bench stands on her deck','you_aboard':'Step ashore first','people_aboard':'Still aboard: %s','tied':'A machine joins her to something else. Take it off first','too_far':'Step up to the bench','gone':'','failed':'Something went wrong. She is where she was','unreachable':'No answer from the ship. Go closer to her and try again','no_berth':'There is no open water near here with enough room for her','not_saved':'She could not be written down, so she stays where she is','not_launched':'She could not be launched and stays stored',
 'way.north':'north','way.northeast':'northeast','way.east':'east','way.southeast':'southeast','way.south':'south','way.southwest':'southwest','way.west':'west','way.northwest':'northwest'}.items()})
# crews and enemy ships
L.update({'endlessocean.crew.hint':'Right-click %s with an empty hand to sign it on (%s of %s berths taken)','endlessocean.crew.on':'%s joins the crew (%s of %s)','endlessocean.crew.off':'%s leaves the crew (%s of %s)','endlessocean.crew.full':'All %s berths are taken. A larger ship has room for more',
 'endlessocean.crew.marked':'Marked: %s. The crew will jump across when she is close','endlessocean.crew.marked_only':'Marked: %s','endlessocean.crew.recalled':'The crew is called back','endlessocean.crew.no_ship':'None of your ships is close enough','endlessocean.crew.not_that':'That ship cannot be marked','endlessocean.crew.no_pvp':'This server does not allow fights between players',
 'endlessocean.crew.peace':'%s is marked, but the PvP style set in Echo Warrior keeps Echoes from fighting other people','endlessocean.crew.brief':'%s is marked. With the PvP style set in Echo Warrior, Echoes only strike back once she has attacked you',
 'endlessocean.ship.waiting':'The sea ahead is not there yet. The ship waits for it','endlessocean.ship.aground':'She is aground. Take in the sails and hold the wheel, and she slips back','endlessocean.crew.back':'The crew returns','endlessocean.crew.apart':'The ships are too far apart. The crew returns','endlessocean.crew.clear':'Her deck is clear. The crew returns',
 'endlessocean.enemy.attacks':'%s %s (level %s) sounds the attack!','endlessocean.enemy.wary':'%s %s (level %s) has seen you and runs out her guns','endlessocean.enemy.boarders':'Pirates are coming over the rail!','endlessocean.enemy.beaten':'The %s has lost her crew. She will go down in %s seconds',
 'endlessocean.enemy.carrier':'Pirate Carrier','endlessocean.enemy.warship':'Pirate Battleship','endlessocean.enemy.fighter':'Pirate Fighter','endlessocean.enemy.sailor':'Pirate','endlessocean.enemy.captain':'Pirate Captain',
 'death.attack.endlessocean.ghost_blade':'%1$s was cut down by pirates','death.attack.endlessocean.ghost_blade.player':'%1$s was cut down by pirates'})
# coins, papers and the tab they go into
L.update({'item.endlessocean.gold_coin':'Gold Coin','item.endlessocean.upgrade_speed':'Upgrade Paper: Speed','item.endlessocean.upgrade_cannon_damage':'Upgrade Paper: Cannon Damage','item.endlessocean.upgrade_hull':'Upgrade Paper: Hull','item.endlessocean.upgrade_crew':'Upgrade Paper: Crew',
 'endlessocean.menu.tab.ship':'Ship','endlessocean.menu.tab.upgrades':'Ship upgrades','endlessocean.upgrade.speed':'Speed','endlessocean.upgrade.cannon_damage':'Cannon damage','endlessocean.upgrade.hull':'Hull','endlessocean.upgrade.crew':'Crew',
 'endlessocean.upgrade.speed.desc':'She sails faster in fair weather. A ship takes 100 at most','endlessocean.upgrade.cannon_damage.desc':'All her guns hit harder','endlessocean.upgrade.hull.desc':'Every block of her bears more','endlessocean.upgrade.crew.desc':'The Echoes signed on her have more health and hit harder',
 'endlessocean.upgrade.how':'Goes into the ship menu, under "Ship upgrades"','endlessocean.upgrade.next':'Next paper: +%s%%','endlessocean.upgrade.full':'She takes no more of these','endlessocean.upgrade.paused':'Adds no speed for now','endlessocean.upgrade.held':'Held at +%s%% for now','endlessocean.upgrade.enough':'A ship takes no more than %s speed papers','endlessocean.upgrade.aboard':'%s aboard: +%s%%','endlessocean.upgrade.put':'Put in as many papers as you like','endlessocean.upgrade.take':'Click to take a stack out again','endlessocean.upgrade.not_yours':'Only the owner of the ship can take papers out','endlessocean.upgrade.owner':'Only %s, who owns the ship, can take papers out'})
# the helmsman's orders and the ship's menu
L.update({'key.endlessocean.orders':"Orders at the Ship's Wheel (hold)",'endlessocean.orders.menu':'Ship menu','endlessocean.orders.drop':'Drop anchor','endlessocean.orders.raise':'Raise anchor','endlessocean.orders.no_winch':'No anchor','endlessocean.orders.name':'Name ship','endlessocean.orders.rename':'Rename ship',
 'endlessocean.orders.repairs':'Focus repairs','endlessocean.orders.free':'Free duties','endlessocean.orders.ship':'Your ship','endlessocean.orders.let_go':'Choose','endlessocean.orders.cancel':'Cancel','endlessocean.orders.hint':'Hold %s for orders',
 'endlessocean.name.hint':'A name for her','endlessocean.name.paint':'Paint it on','endlessocean.helm.no_winch':'There is no anchor winch aboard','endlessocean.crew.repairs':'All hands to repairs','endlessocean.crew.free':'All hands to their own duties','endlessocean.crew.nobody':'There is no crew aboard','endlessocean.crew.busy':'Marked: %s. The crew is busy with repairs and stays aboard','endlessocean.crew.berthed':"%s has a berth. Take the summoner out in the ship's menu",
 'endlessocean.menu.title':'Ship','endlessocean.menu.hull':'Hull','endlessocean.menu.water':'Water','endlessocean.menu.holes':'Holes','endlessocean.menu.speed':'Speed','endlessocean.menu.sails':'Sails set','endlessocean.menu.size':'Blocks','endlessocean.menu.weight':'Weight','endlessocean.menu.fitting':'Hull fitting','endlessocean.menu.fitting_empty':'A Netherite Reinforced Hull goes here','endlessocean.menu.crew':'Echo crew','endlessocean.menu.no_echoes':'With the Echo Warrior mod installed, Echoes find their berths here',
 'endlessocean.berth.empty':'Put an Echo Summoner here to bring its Echo aboard','endlessocean.berth.locked':'Opens on a ship of %s blocks','endlessocean.berth.never':'No ship has this many berths','endlessocean.berth.guest':'Signed on without a summoner. Right-click them on deck to sign them off','endlessocean.berth.open':'Right-click for equipment and skills','endlessocean.berth.of':'Belongs to %s','endlessocean.berth.send':'Click to send them home',
 'endlessocean.berth.coming':'On the way','endlessocean.berth.aboard':'Aboard','endlessocean.berth.fallen':'Fallen. Back in %s seconds','endlessocean.berth.resting':'Resting. Summon it from its own window','endlessocean.berth.no_relic':'No relic in this summoner, so no Echo comes. Right-click the berth and put one in','endlessocean.berth.no_fuel':'The summoner needs more fuel','endlessocean.berth.limit':'You have as many Echoes about as Echo Warrior allows','endlessocean.berth.away':'Waits until the ship is in reach','endlessocean.berth.no_room':'Echo Warrior does not let it appear here','endlessocean.berth.why':'%s: %s','endlessocean.berth.relic_alone':'A relic holds the hero, but only a summoner can call it. Put the relic into an Echo Summoner first','endlessocean.berth.full':'All %s berths of this ship are taken. A larger ship has more','endlessocean.berth.returned':'%s Echo Summoners from your ship are back with you'})
_crew=open('src/main/java/com/raftime/endlessocean/crew/CrewConfig.java').read()
for k in __import__('re').findall(r'(?:defineInRange|push|define)\("(\w+)"',_crew): L.setdefault('endlessocean.configuration.'+k,__import__('re').sub('([A-Z])',lambda m:' '+m[1].lower(),k).capitalize())
# the endless loops (sea, waves, storm) stay out of the subtitles, or they would never leave the screen
SND=json.load(open('tools/sounds/manifest.json'))
for k,v in SND.items():
    if 'subtitle' in v: L['subtitles.endlessocean.'+k]=v['subtitle']
sys.path.insert(0,'tools/echoes'); import skills as echo_skills; echo_skills.check(); L.update(echo_skills.texts())
w(A+'lang/en_us.json',L)
MUSIC={'music.great_exit':'great_exit_loop','music.pirate_battle':'pirate_battle','music.leviathan_fight':'leviathan_fight'} # cut by tools/music.py, joined by client/music/Reel
w(A+'sounds.json',{**{k:{'sounds':[{'name':'endlessocean:music/'+f,'stream':True}]} for k,f in MUSIC.items()},**{k:{'sounds':[{'name':f'endlessocean:{k}'+(f'_{n}' if v['takes']>1 else ''),**({} if v['loop'] else {'attenuation_distance':v.get('range',16)})} for n in range(1,v['takes']+1)],**({'subtitle':'subtitles.endlessocean.'+k} if 'subtitle' in v else {})} for k,v in SND.items()}})

# ---------------------------------------------------------------- recipes
E='endlessocean:'
def I(x): return {'tag':x[1:]} if x.startswith('#') else {'item':x if ':' in x else 'minecraft:'+x}
def shapeless(n,ing,count=1,cat='equipment'):
    l=[I(k) for k,c in ing for _ in range(c)]; assert len(l)<=9,n
    w(f'{D}recipe/{n}.json',{'type':'minecraft:crafting_shapeless','category':cat,'ingredients':l,'result':{'id':E+n,'count':count}}); adv(n,ing)
def shaped(n,pat,key,count=1,cat='equipment'):
    w(f'{D}recipe/{n}.json',{'type':'minecraft:crafting_shaped','category':cat,'pattern':pat,'key':{k:I(v) for k,v in key.items()},'result':{'id':E+n,'count':count}}); adv(n,[(v,1) for v in key.values()])
def adv(n,ing):
    f=ing[0][0]; pred={'items':f if f.startswith('#') else (f if ':' in f else 'minecraft:'+f)}
    w(f'{D}advancement/recipes/{n}.json',{'parent':'minecraft:recipes/root','criteria':{'has':{'trigger':'minecraft:inventory_changed','conditions':{'items':[pred]}},'known':{'trigger':'minecraft:recipe_unlocked','conditions':{'recipe':E+n}}},'requirements':[['has','known']],'rewards':{'recipes':[E+n]}})
P='#minecraft:planks'; K='stick'; IR='iron_ingot'; ST='string'; RP=E+'rope'
# the hook fits the 2x2 grid
shapeless('wooden_hook',[(K,2),(P,1),(ST,1)]); shaped('paddle',['PP','PS',' S'],{'P':P,'S':K})
os.remove(f'{D}recipe/paddle.json'); w(f'{D}recipe/paddle.json',{'type':'minecraft:crafting_shapeless','category':'equipment','ingredients':[I(P)]*3+[I(K)]*2,'result':{'id':E+'paddle','count':1}})
shapeless('rope',[(ST,3)],1,'misc'); shapeless('foundation',[(P,4),(ST,2)],1,'building')
# string is hard to come by on a small island: kelp and vines twist into rope as well, and rope comes apart again into the string it takes. Nothing a first ship needs depends on spiders or luck
w(D+'tags/item/rope_fibre.json',{'values':['minecraft:kelp','minecraft:vine','minecraft:weeping_vines','minecraft:twisting_vines']})
def other(n,ing,res,count,unlock): w(f'{D}recipe/{n}.json',{'type':'minecraft:crafting_shapeless','category':'misc','ingredients':ing,'result':{'id':res,'count':count}}); adv(n,[(unlock,1)])
other('rope_from_fibre',[I('#'+E+'rope_fibre')]*6,RP,1,'#'+E+'rope_fibre'); other('string_from_rope',[I(RP)],'minecraft:string',3,RP)
shaped('iron_hook',[' I ','IHI',' R '],{'I':IR,'H':E+'wooden_hook','R':RP}); shaped('diamond_hook',[' D ','DHD',' R '],{'D':'diamond','H':E+'iron_hook','R':RP})
shaped('reinforced_foundation',['IFI'],{'I':IR,'F':E+'foundation'},1,'building')
shaped('collection_net',['KSK','S S','KSK'],{'S':ST,'K':K}); shaped('repair_hammer',['I','I','K'],{'I':IR,'K':K})
w(f'{D}recipe/repair_hammer.json',{'type':'minecraft:crafting_shaped','category':'equipment','pattern':['II','K ','K '],'key':{'I':I(IR),'K':I(K)},'result':{'id':E+'repair_hammer','count':1}})
shaped('raft_core',['LPL','PRP','LPL'],{'L':'#minecraft:logs','P':P,'R':RP},1,'building')
shaped('medium_sail',['WWW','WSW','LRL'],{'W':'#minecraft:wool','S':E+'sail','L':'#minecraft:logs','R':RP}); shaped('large_sail',['WMW','WMW','LIL'],{'W':'#minecraft:wool','M':E+'medium_sail','L':'#minecraft:logs','I':'iron_block'}); shaped('grand_sail',['WMW','WMW','IRI'],{'W':'#minecraft:wool','M':E+'large_sail','R':E+'rope_coil','I':'iron_block'})
shaped('sail',['WWW','WWW','LRL'],{'W':'#minecraft:wool','L':'#minecraft:logs','R':RP}); shaped('ship_wheel',['KKK','PIP','KKK'],{'K':K,'P':P,'I':IR}); shaped('rudder',['IPP','KPP','IKP'],{'I':IR,'P':P,'K':K})
shaped('anchor',['PCP','ICI','III'],{'P':P,'C':'chain','I':IR}); shaped('rope_coil',['RR','RR'],{'R':RP},2,'building')
shaped('cannon',['III','IGI','PIP'],{'I':IR,'G':'gunpowder','P':P}); shaped('harpoon_launcher',['IBI','RIR','PIP'],{'I':IR,'B':'crossbow','R':RP,'P':P}); shaped('ballista',['BIB','SPS','PPP'],{'B':'crossbow','I':IR,'S':ST,'P':P})
shapeless('cannonball',[(IR,3)],4); shapeless('explosive_round',[(E+'cannonball',4),('tnt',1)],4); shapeless('incendiary_round',[(E+'cannonball',4),('coal',2),('gunpowder',1)],4); shapeless('scatter_round',[('iron_nugget',6),('gunpowder',1),('paper',1)],4)
shapeless('bolt',[(K,3),(IR,1),('feather',1)],6); shapeless('piercing_bolt',[(E+'bolt',6),('diamond',1)],6); shapeless('explosive_bolt',[(E+'bolt',4),('gunpowder',2)],4)
shaped('port_bench',['AIF','PCP','P P'],{'A':'paper','I':'ink_sac','F':'feather','P':P,'C':'compass'},1,'building')
shaped('gold_coin',['III','IBI','III'],{'I':'gold_ingot','B':'gold_block'},cat='misc')
w(R+'data/neoforge/loot_modifiers/global_loot_modifiers.json',{'replace':False,'entries':[E+'dug_echo',E+'coins']}); w(D+'loot_modifiers/coins.json',{'type':E+'coins','conditions':[]})
shaped('netherite_hull',['LDL','DND','LDL'],{'L':'#minecraft:logs','D':'diamond_block','N':'netherite_block'})
shapeless('harpoon',[(IR,2),(K,3),(RP,1)],3); shapeless('reinforced_harpoon',[(E+'harpoon',3),(IR,1),('chain',1)],3)

# ---------------------------------------------------------------- loot
def selfdrop(n,cond=None):
    e={'type':'minecraft:item','name':E+n}; p={'rolls':1,'entries':[e],'conditions':[{'condition':'minecraft:survives_explosion'}]}
    if cond: p['conditions'].append(cond)
    w(f'{D}loot_table/blocks/{n}.json',{'type':'minecraft:block','pools':[p]})
for n in ('port_bench','foundation','reinforced_foundation','ship_wheel','rudder','anchor','collection_net','rope_coil','cannon','harpoon_launcher','ballista'): selfdrop(n)
# like the leaves of the game: whole with shears or silk touch, otherwise now and then a sapling of a tree that has such leaves in autumn, and sticks
_cut={'condition':'minecraft:any_of','terms':[{'condition':'minecraft:match_tool','predicate':{'items':'#c:tools/shear'}},{'condition':'minecraft:match_tool','predicate':{'predicates':{'minecraft:enchantments':[{'enchantments':'minecraft:silk_touch','levels':{'min':1}}]}}}]}
w(D+'loot_table/blocks/dry_grass.json',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:alternatives','children':[   # as short grass
    {'type':'minecraft:item','name':E+'dry_grass','conditions':[_cut['terms'][0]]},
    {'type':'minecraft:item','name':'minecraft:wheat_seeds','conditions':[{'condition':'minecraft:random_chance','chance':.125}],'functions':[{'function':'minecraft:apply_bonus','enchantment':'minecraft:fortune','formula':'minecraft:uniform_bonus_count','parameters':{'bonusMultiplier':2}},{'function':'minecraft:explosion_decay'}]}]}]}]})
def _luck(*c): return {'condition':'minecraft:table_bonus','enchantment':'minecraft:fortune','chances':list(c)}
for _n,_s in (('autumn_leaves','oak_sapling'),('golden_leaves','birch_sapling')): w(f'{D}loot_table/blocks/{_n}.json',{'type':'minecraft:block','pools':[
    {'rolls':1,'entries':[{'type':'minecraft:alternatives','children':[{'type':'minecraft:item','name':E+_n,'conditions':[_cut]},{'type':'minecraft:item','name':'minecraft:'+_s,'conditions':[{'condition':'minecraft:survives_explosion'},_luck(.05,.0625,.083333336,.1)]}]}]},
    {'rolls':1,'conditions':[{'condition':'minecraft:inverted','term':_cut}],'entries':[{'type':'minecraft:item','name':'minecraft:stick','conditions':[_luck(.02,.022222223,.025,.033333335,.1)],'functions':[{'function':'minecraft:set_count','count':{'type':'minecraft:uniform','min':1,'max':2}},{'function':'minecraft:explosion_decay'}]}]}]})
for _n in ('sail','medium_sail','large_sail','grand_sail'): w(f'{D}loot_table/blocks/{_n}.json',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':E+_n}]}]})
def it(n,wt,a=1,c=None,ench=False):
    f=[]; 
    if c: f.append({'function':'minecraft:set_count','count':{'type':'minecraft:uniform','min':a,'max':c}})
    if ench: f.append({'function':'minecraft:enchant_with_levels','levels':{'type':'minecraft:uniform','min':8,'max':22}})
    return {'type':'minecraft:item','name':n if ':' in n else 'minecraft:'+n,'weight':wt,**({'functions':f} if f else {})}
def table(p,pools): w(f'{D}loot_table/{p}.json',{'type':'minecraft:chest','pools':[{'rolls':{'type':'minecraft:uniform','min':a,'max':c} if a!=c else a,'entries':e,**({'conditions':k} if k else {})} for a,c,e,k in pools]})
basic=[it('oak_planks',16,3,9),it('stick',12,2,7),it('string',12,2,5),it('white_wool',9,1,4),it('oak_log',10,2,5),it('iron_nugget',8,3,9),it('iron_ingot',8,1,3),it('bread',8,1,3),it('dried_kelp',6,2,5),it('coal',7,1,4),it('leather',4,1,2),it('feather',5,1,3)]
food=[it('bread',10,1,4),it('cooked_cod',9,1,4),it('apple',7,1,3),it('baked_potato',8,1,4),it('carrot',5,1,4),it('potato',5,1,4),it('wheat_seeds',4,1,4),it('golden_apple',1)]
mid=[it('iron_ingot',14,2,6),it('gunpowder',9,1,4),it('chain',6,1,3),it('gold_ingot',5,1,3),it('crossbow',4),it('arrow',6,4,10),it('tnt',3,1,2),it('lantern',4,1,2),it('paper',3,1,4),it('shield',2),it('name_tag',3),it('diamond',2,1,2),it('book',3,1,3),it('lapis_lazuli',3,2,6)]
# doubling every other weight halves the eye's share and leaves the pearl and powder odds alone
eye=lambda e,p,z,n:[it('ender_eye',e,1,2),it('ender_pearl',2*p,1,3),it('blaze_powder',2*z,1,4),{'type':'minecraft:empty','weight':2*n+e}]
# ---- the floating crate: stores for repairs every time, then one to three treasures. Never anything from the legendary table: those finds belong to the islands
def ref(p): return {'type':'minecraft:loot_table','value':E+p}
def tag(n,wt,a=1,c=1): return {'type':'minecraft:tag','name':n,'expand':True,'weight':wt,'functions':[{'function':'minecraft:set_count','count':{'type':'minecraft:uniform','min':a,'max':c}}]}   # nothing at all where no mod fills the tag
def book(wt,**e): return {'type':'minecraft:item','name':'minecraft:enchanted_book','weight':wt,'functions':[{'function':'minecraft:set_enchantments','enchantments':{'minecraft:'+k:v for k,v in e.items()}}]}
one=lambda *e:(1,1,list(e),None)
table('floating/crate',[(2,2,[it('spruce_planks',3,20,36),it('oak_planks',3,20,36),it('dark_oak_planks',2,20,36)],None),one(it('spruce_log',2,8,16),it('oak_log',2,8,16)),one(it('iron_ingot',1,8,16)),one(it('iron_nugget',1,12,28)),one(it(E+'rope',1,4,9)),
 one(it(E+'foundation',3,8,16),it(E+'reinforced_foundation',1,4,8)),one(it('white_wool',1,8,16)),
 (1,2,[it(E+'repair_hammer',3),it(E+'sail',3),it(E+'rope_coil',3,1,2),it('chain',3,2,5),it('copper_ingot',2,6,14),it('lantern',2,1,3),it('coal',2,6,14)],None),
 (1,1,[it(E+'cannonball',4,4,10),it(E+'bolt',4,6,14),it(E+'harpoon',3,2,5),it(E+'explosive_round',1,2,4),{'type':'minecraft:empty','weight':5}],None),(1,3,[ref('floating/crate_treasure')],None)])
discs=['otherside','relic','creator','precipice','pigstep','5','wait','mellohi']
table('floating/crate_treasure',[(1,1,[it('diamond',14,3,7),it('netherite_scrap',9,1,2),it('enchanted_golden_apple',5),it('totem_of_undying',5),it('heart_of_the_sea',6),it('trident',6,ench=True),it('nautilus_shell',7,2,5),it('echo_shard',4,2,5),it('experience_bottle',7,12,24),
 it('diamond_pickaxe',4,ench=True),it('diamond_chestplate',3,ench=True),it('netherite_upgrade_smithing_template',3),it('sponge',4,2,4),it('wither_skeleton_skull',2),it('shulker_shell',4,1,2),
 book(3,mending=1),book(3,fortune=3),book(3,sharpness=5),book(3,efficiency=5),book(3,protection=4),book(3,depth_strider=3),book(2,riptide=3),book(3,unbreaking=3),*[it('music_disc_'+k,1) for k in discs],
 # treasures of the pack by the common tags its mods share
 tag('c:ingots/allthemodium',5,1,2),tag('c:nuggets/vibranium',4,2,5),tag('c:nuggets/unobtainium',3,1,3),tag('c:ingots/enderium',4,2,4),tag('c:ingots/refined_obsidian',4,2,4),tag('c:ingots/refined_glowstone',3,2,5),tag('c:ingots/platinum',3,2,5),tag('c:ingots/iridium',3,1,3)],None)])
# ---- what a net gathers under way, one of these at a time
table('gameplay/net',[(1,1,[it('cod',30),it('salmon',16),it('tropical_fish',3),it('pufferfish',2),it('kelp',22,1,2),it('stick',13,1,3),it('oak_planks',6),it('spruce_log',2),it('string',6)],None)])
# ---- legendary finds: one level past the enchanting table's best, and hearts
def leg(item,name,wt,**ench):
    return {'type':'minecraft:item','name':item if ':' in item else 'minecraft:'+item,'weight':wt,'functions':[{'function':'minecraft:set_enchantments','enchantments':{'minecraft:'+k:v for k,v in ench.items()}},{'function':'minecraft:set_components','components':{'minecraft:rarity':'epic'}},{'function':'minecraft:set_name','target':'item_name','name':{'translate':'endlessocean.legend.'+name}}]}
LEG=[('diamond_sword','tidebreaker','Tidebreaker',9,dict(sharpness=6,looting=4,sweeping_edge=4,unbreaking=4,mending=1)),
 ('trident','stormcaller','Stormcaller',9,dict(impaling=6,loyalty=4,channeling=1,unbreaking=4,mending=1)),
 ('bow','gale','Gale',8,dict(power=6,punch=3,flame=1,infinity=1,unbreaking=4)),
 ('crossbow','broadside','Broadside',6,dict(quick_charge=4,piercing=5,unbreaking=4,mending=1)),
 ('diamond_pickaxe','reefsplitter','Reefsplitter',9,dict(efficiency=6,fortune=4,unbreaking=4,mending=1)),
 ('diamond_axe','mastfeller','Mastfeller',7,dict(efficiency=6,sharpness=6,unbreaking=4,mending=1)),
 ('diamond_helmet','divers_crown',"Diver's Crown",7,dict(protection=5,respiration=4,aqua_affinity=1,unbreaking=4,mending=1)),
 ('diamond_chestplate','hull_plate','Hullplate',7,dict(protection=5,unbreaking=4,mending=1)),
 ('diamond_leggings','undertow','Undertow',6,dict(protection=5,swift_sneak=4,unbreaking=4,mending=1)),
 ('diamond_boots','wavewalkers','Wavewalkers',7,dict(protection=5,feather_falling=5,depth_strider=3,unbreaking=4,mending=1)),
 ('fishing_rod','old_faithful','Old Faithful',5,dict(luck_of_the_sea=4,lure=4,unbreaking=4,mending=1)),
 (E+'diamond_hook','long_arm','The Long Arm',5,dict(unbreaking=4,mending=1))]
lang=json.load(open(A+'lang/en_us.json')); lang.update({'endlessocean.legend.'+k:v for _,k,v,_,_ in LEG}); w(A+'lang/en_us.json',lang)
# ---- temples: what they say. Inscriptions are the Tidewrights' own words, four lines of a sign, about 15 letters each
SIGNS={'heart.gate':['Who comes by sea','comes home.','','The Tidewrights'],'heart.trial':['Three seals:','low water, half,','high water.','Touch them all.'],'heart.secret':['We kept count of','every tide here.','The last one','kept count of us.'],
 'spire.landing':['The sky owes us','a light. We built','a hand to','take it.'],'spire.trial':['Ring the hoops,','lowest first.','Leave iron','at the door.'],
 'foundry.landing':['Nine hulls we','launched. The','tenth was for','all of us.'],'foundry.trial':['Open the sluice','behind the roof.','Light each block','while iron rises.'],'foundry.sluice':['Lift the gate and','keep to the bank.','What runs below','wakes the iron.'],'foundry.secret':['She floated for','one evening.','We drank to her','anyway.'],
 'well.landing':['We dug for sweet','water. The sea','was there','before us.'],'well.trial':['Breathe in the','three bells.','Leave a lamp','in each.'],'well.secret':['Shut the door.','The blue eye','is always','looking in.'],
 'causeway.landing':['They walked to','the shrine dry','shod. Then the','sea leaned in.'],'causeway.trial':['Tower to tower,','none passed by.','A hook holds','on copper.'],'causeway.secret':['All who fell','were washed up','here. We left','them bread.'],
 'reef.landing':['The shell shuts','on greedy hands.','Wait, or','bait a hook.'],'reef.trial':['The lock under','the pearl wants','its key. The','hatch the tide.'],'reef.rods':['Take a rod. The','key lies in the','ring of stakes.','Or go down dry.'],'reef.secret':['Salt for the','long table.','No table now.','Salt remains.'],
 'bastion.landing':['Every gun here','points outward.','That was the','mistake.'],'bastion.trial':['The guard still','stands its watch.','Its captain has','the last word.'],'bastion.guns':['Fire as the board','over the keep','says. Bars in the','floor name a gun.'],'bastion.secret':['Out by the sally','port, if the','walls fall. Tell','the others.']}
SIGNS.update({'prism.landing':['One lamp behind','the ice. We lit','it once. It has','not gone out.'],'prism.trial':['Turn the three.','Where the light','stops, turn','again.'],'prism.secret':['The eye saw us','leave. It shut,','so as not to','see the rest.']})
SIGNS.update({'weigh.landing':['Here the sea was','weighed when it','was dry. Honest','to the grain.'],'weigh.trial':['Count the sacks.','Lay salt against','them till both','pans hang level.'],'weigh.trial2':['Two honest loads','draw the bolt.','A thumb on the','pan draws none.'],
 'weigh.mark1':['','I','',''],'weigh.mark2':['','I I','',''],'weigh.mark4':['','I I I I','',''],'weigh.clear':['','Clear the pan','','']})
SIGNS.update({'moth.landing':['It came to the','lamp we left lit.','We kept it, page','by page.'],'moth.trial':['Pull the cord.','The wings read','first. Then you,','in their order.'],'moth.balcony':['From here one','sees all four.','Call them out to','the hands below.']})
SIGNS.update({'seed.landing':['One seed for the','sea, one for the','hill, one for','whoever comes.'],'seed.trial':['Three bowls want','one seed each.','Set the forks,','then let it go.'],'seed.trial2':['The lever drops','a seed. A bowl','that is full','wants no more.']})
SIGNS.update({'vane.landing':['The wind was here','first. We gave','it a door and','a day of work.'],'vane.trial':['Three vanes. Each','has its hour.','Draw full, wait,','let go.'],'vane.secret':['What the wind','has brought us','lies behind its','own shutters.']})
SAY={'heart.awake':'This seal is awake. Touch it','vane.shoot':'It wants an arrow, not a hand','vane.lent':'The rack lends a bow and a few arrows','vane.enough':'You still have arrows of the shrine','vane.empty':'The rack is empty until tomorrow. Any arrow will do','vane.loan':"Lent by the Shrine",'vane.locked':'The vane locks open. %s of 3','vane.won':'All three vanes stand open. The wind takes the flywheel, and the shutters of the hall draw back.','seed.left':'The gate opens to the left, seen from the granary','seed.right':'The gate opens to the right, seen from the granary','seed.rolling':'A seed is still on its way','seed.blocked':'Something blocks the chute at %s %s %s','seed.taken':'That bowl has its seed. This one goes on the compost, and the hopper is full again','seed.grown':'It sprouts, and a root lets go of the door. %s of 3','seed.won':'Three shoots stand in the bowls. The last root lets go of the granary door.','moth.watch':'Watch the wings','moth.right':'%s of 4 in order','moth.wrong':'Out of order. Begin again, or pull the cord','moth.won':'Four marks, read in order. The panels fold apart.','weigh.laid':'Salt in the pan: %s','weigh.next':'Level. The bolt slides half way, and new sacks are hung on','weigh.won':'Two honest loads. The bolt is drawn, and the safe under the court stands open.','station.lost':'Its place is empty. Crouch here to set it right','station.covered':'Something stands in its place. Crouch here to work it all the same','reward.covered':'What you earned needs a free spot near %s %s %s',
 'prism.reset':'The mirrors swing back to where they were','prism.won':'The eye takes the light, and the iris behind it folds open.',
 'heart.wait_low':'This seal wakes at low water','heart.wait_middle':'This seal wakes when the tide is half way','heart.wait_high':'This seal wakes at high water','heart.won':'The seals burn, and the petals open over the Tidal Heart.',
 'spire.lower_first':'It stays silent. A lower hoop has not been rung','spire.rung':'Hoop %s of %s rings','spire.won':'The spire sings. The storm has struck its altar open.',
 'foundry.cold':'The hammers are cold. Open the sluice above the hall','foundry.hot':'Lava runs into the forge. The hammers wake','foundry.struck':'Hammer %s of %s is lit','foundry.won':'The hammers rest. What they made last lies by the great anvil.',
 'well.won':'Three lamps burn below. The altar in the drowned hall opens.','causeway.tower':'Tower %s of %s','causeway.in_order':'The lamp of an earlier tower is still dark','causeway.won':'Every tower burns. The gate shrine gives up what it kept.',
 'reef.low':'The water falls. The hatch over the strongroom drops open','reef.high':'The water returns and lifts the hatch shut','reef.locked':'A brine-crusted lock. Its key went into the lagoon','reef.key':'Brine Key','reef.rod':'A rod from the rack. Cast near the ring of stakes','reef.rod_enough':'You already have a rod','reef.clue':'A second key lies in the wall, thick with salt','reef.enough':'You already carry a Brine Key','reef.full':'Your hands are full','reef.caught':'Something heavy was on the line','reef.won':'The lock turns. The strongroom stays open.',
 'bastion.manned':'The garrison holds the guns. Its captain has the key to the arms','bastion.gun':'Gun %s of %s is laid to rest','bastion.wrong_gun':'Not in the order of the board. The guns stand ready again','bastion.alarm':'A horn sounds. The garrison is up','bastion.captain':'The captain of the bastion comes out of the keep','bastion.won':'The captain has fallen, and the arms chest stands open in the keep.','captain':'Captain of the Bastion'}
for k,v in SIGNS.items():
    assert len(v)==4 and max(map(len,v))<=17,(k,v)
    lang.update({f'endlessocean.sign.{k}.{i+1}':x for i,x in enumerate(v)})
lang.update({'endlessocean.temple.'+k:v for k,v in SAY.items()}); w(A+'lang/en_us.json',lang)
w(D+'tags/block/hook_holds.json',{'values':['minecraft:'+x for x in('waxed_oxidized_copper','waxed_exposed_copper','waxed_oxidized_copper_bulb')]})
legendary=[leg(i,k,wt,**e) for i,k,_,wt,e in LEG]+[it(E+'tidal_heart',36)]
# custom finds come only from chests on islands, so nothing here refers to this table: the island chests do
table('chests/legendary',[(1,1,legendary,None)])
table('chests/wreck',[(3,5,basic+food,None),(1,3,mid,None),(1,1,eye(4,8,6,45),None)])
war=[it(E+'cannonball',12,2,8),it(E+'bolt',12,3,10),it(E+'harpoon',9,1,4),it(E+'explosive_round',4,1,3),it('gunpowder',8,2,6),it('tnt',4,1,3),it('crossbow',5),it('iron_sword',4,ench=True),it('iron_chestplate',3,ench=True),it('iron_helmet',3,ench=True)]
table('chests/wreck_war',[(3,5,war,None),(1,3,mid,None),(1,1,eye(4,8,6,40),None)])
table('chests/wreck_main',[(2,4,basic+food,None),(2,4,mid,None),(1,1,war,None),(1,2,eye(9,10,8,20),None)])
rich=[it('diamond',6,1,3),it('iron_ingot',10,3,8),it('gold_ingot',7,2,5),it('gunpowder',7,2,5),it('obsidian',4,2,6),it('experience_bottle',5,2,6),it('diamond_pickaxe',2),it('bow',4,ench=True),it('iron_leggings',3,ench=True),it('iron_boots',3,ench=True),it('golden_apple',3),it('blaze_rod',3,1,2),it('brewing_stand',2),it('enchanting_table',1)]
# island chests by tier. The custom finds are always in their own temple and, now and then, in any other island's main or secret chest; nowhere else
legend=lambda ch:(1,1,[{'type':'minecraft:loot_table','value':E+'chests/legendary'}],[{'condition':'minecraft:random_chance','chance':ch}])
side=[(3,5,basic+food,None),(1,2,mid,None),(1,1,eye(4,8,7,45),None)]; grand=[(2,4,mid,None),(2,3,rich,None),(1,2,war,None),(1,2,eye(12,12,9,12),None)]
table('chests/side',side); table('chests/main',grand+[legend(.06)]); table('chests/secret',grand+[legend(.12)])
# temples: one strong piece that is always there, one chance in ten for one legendary of two, and supplies without any gear. The Tidal Heart is the Heart's own and stands apart
gear=lambda item,**e:{'type':'minecraft:item','name':item if ':' in item else 'minecraft:'+item,'weight':1,'functions':[{'function':'minecraft:set_enchantments','enchantments':{'minecraft:'+k:v for k,v in e.items()}}]}
finds={k:leg(i,k,1,**e) for i,k,_,_,e in LEG}
swim=gear('diamond_helmet',protection=4,respiration=3,aqua_affinity=1,unbreaking=3); wade=gear('diamond_boots',protection=4,depth_strider=3,unbreaking=3)
TEMPLES=dict(heart_of_the_tide=([swim,wade],('divers_crown','undertow')),
 stormspire=([gear('bow',power=5,punch=2,flame=1,unbreaking=3),gear('trident',impaling=5,loyalty=3,unbreaking=3)],('stormcaller','gale')),
 drowned_foundry=([gear('diamond_axe',efficiency=5,fortune=3,unbreaking=3),gear('diamond_chestplate',fire_protection=4,unbreaking=3),gear('diamond_leggings',fire_protection=4,unbreaking=3)],('hull_plate','mastfeller')),
 divers_well=([swim,wade],('divers_crown','undertow')),
 causeway=([gear('diamond_boots',protection=4,feather_falling=4,unbreaking=3),gear(E+'diamond_hook',unbreaking=3)],('wavewalkers','long_arm')),
 reef_vault=([gear('diamond_pickaxe',efficiency=5,fortune=3,unbreaking=3),gear('fishing_rod',luck_of_the_sea=3,lure=3,unbreaking=3,mending=1)],('reefsplitter','old_faithful')),
 broadside_bastion=([gear('crossbow',quick_charge=3,piercing=4,unbreaking=3),gear('diamond_sword',sharpness=5,looting=3,sweeping_edge=3,unbreaking=3)],('broadside','tidebreaker')),
 prism_chapel=([gear('diamond_helmet',protection=4,unbreaking=3,mending=1),gear('bow',power=5,infinity=1,unbreaking=3)],('gale','divers_crown')),
 sowers_stair=([gear('diamond_hoe',efficiency=5,fortune=3,unbreaking=3,mending=1),gear('diamond_axe',efficiency=5,silk_touch=1,unbreaking=3)],('mastfeller','reefsplitter')),
 salt_weighhouse=([gear('diamond_shovel',efficiency=5,silk_touch=1,unbreaking=3,mending=1),gear('diamond_pickaxe',efficiency=5,silk_touch=1,unbreaking=3)],('reefsplitter','hull_plate')),
 moth_archive=([gear('diamond_leggings',protection=4,swift_sneak=3,unbreaking=3),gear('diamond_boots',protection=4,feather_falling=4,unbreaking=3)],('wavewalkers','undertow')),
 bellows_of_the_sun=([gear('crossbow',quick_charge=3,piercing=4,unbreaking=3),gear('bow',power=5,punch=2,unbreaking=3)],('broadside','stormcaller')))
supplies=[it('diamond',7,1,3),it('iron_ingot',10,4,9),it('gold_ingot',8,3,7),it('experience_bottle',7,4,10),it('golden_apple',5,1,2),it('obsidian',4,3,8),it('blaze_rod',4,1,3),it('ender_pearl',4,1,3),it('gunpowder',6,3,8),it('arrow',6,12,28),it('lapis_lazuli',5,4,12),it('emerald',5,2,6)]
for t,(sure,ks) in TEMPLES.items():
    table('chests/temple/'+t,[(1,1,sure,None),(1,1,[finds[k] for k in ks],[{'condition':'minecraft:random_chance','chance':.1}])]+([(1,1,[it(E+'tidal_heart',1)],None)] if t=='heart_of_the_tide' else [])+[(4,6,supplies,None)])

# enemy ships pay for the trouble, better with every tier of levels (1 to 3, 4 to 7, 8 to 12, 13 and up); nothing from the legendary table
gem=[[it('iron_ingot',10,2,5),it('gold_ingot',5,1,3),it('emerald',4,1,3)],[it('iron_ingot',8,3,8),it('gold_ingot',7,2,5),it('emerald',6,2,5),it('diamond',3,1,2)],[it('gold_ingot',8,3,8),it('emerald',8,3,8),it('diamond',7,1,4),it('golden_apple',3,1,2)],[it('emerald',8,5,12),it('diamond',9,2,6),it('golden_apple',5,1,3),it('netherite_scrap',3,1,2),it('diamond_chestplate',2,ench=True),it('diamond_sword',2,ench=True),it('totem_of_undying',1)]]
freight=basic+[it('iron_block',2),it('copper_ingot',6,3,9),it('red_wool',4,2,6),it('sugar',5,2,6),it('cocoa_beans',4,2,6),it('honey_bottle',2,1,2)]
for t in range(4):
    table(f'chests/enemy_cargo_{t+1}',[(3+t,5+t,freight,None),(1+t//2,2+t,gem[t],None)]); table(f'chests/enemy_stores_{t+1}',[(3+t//2,5+t//2,food+basic,None),(1,2+t//2,mid,None)]); table(f'chests/enemy_powder_{t+1}',[(3+t,5+t,war,None),(1,1+t//2,mid,None)])
    table(f'chests/enemy_captain_{t+1}',[(1+t//2,2+t,gem[t],None),(1+t//2,2+t//2,rich if t else mid,None),(1,2,[it('name_tag',4),it('spyglass',3),it('compass',4),it('map',4),it('experience_bottle',8,2+2*t,4+4*t),it('music_disc_wait',1)],None),(1,1,eye(4+3*t,6+t,5+t,40-9*t),None)])

# ---------------------------------------------------------------- tags, damage, world
w(R+'data/minecraft/tags/block/mineable/axe.json',{'values':[E+x for x in('port_bench','foundation','reinforced_foundation','sail','medium_sail','large_sail','grand_sail','ship_wheel','rudder','ballista')]}); w(R+'data/minecraft/tags/block/mineable/pickaxe.json',{'values':[E+x for x in('anchor','cannon','harpoon_launcher','mirror')]})
for t in ('block/leaves','item/leaves','block/mineable/hoe'): w(f'{R}data/minecraft/tags/{t}.json',{'values':[E+'autumn_leaves',E+'golden_leaves']})
w(R+'data/neoforge/data_maps/item/compostables.json',{'values':{E+x:{'chance':.3} for x in('autumn_leaves','golden_leaves','dry_grass')}})
for t in ('replaceable','replaceable_by_trees','sword_efficient'): w(f'{R}data/minecraft/tags/block/{t}.json',{'values':[E+'dry_grass']})
for t in ('wither_immune','dragon_immune','features_cannot_replace'): w(f'{R}data/minecraft/tags/block/{t}.json',{'values':[E+'raft_core']})
w(R+'data/minecraft/tags/item/durability_enchantable.json' if False else R+'data/minecraft/tags/item/enchantable/durability.json',{'values':[E+x for x in('wooden_hook','iron_hook','diamond_hook','repair_hammer')]})
w(D+'damage_type/ship_weapon.json',{'message_id':'endlessocean.ship_weapon','exhaustion':0.1,'scaling':'never'})
w(D+'damage_type/ghost_blade.json',{'message_id':'endlessocean.ghost_blade','exhaustion':0.1,'scaling':'never'})
# ---- weights for Sable: the speed table counts a plank (0.5) as one ship block
def weigh(n,ids,mass): w(f'{D}physics_block_properties/{n}.json',{'selector':ids,'priority':1200,'properties':{'sable:mass':mass}})
for n,m in dict(port_bench=1,raft_core=1,foundation=.5,reinforced_foundation=.8,sail=.3,medium_sail=.6,large_sail=1,grand_sail=1.5,ship_wheel=.5,rudder=.5,anchor=2,collection_net=.1,rope_coil=.2,cannon=3,harpoon_launcher=1.5,ballista=1).items(): weigh(n,E+n,float(m))
# ---- the people of the island villages: names of their trades, and the one trade the game does not know
L=json.load(open(A+'lang/en_us.json')); L['entity.minecraft.villager.endlessocean.shipwright']='Shipwright'
for t in 'shipwright boatbuilder sailmaker ferryman fisher fishmonger smoker pearl_diver shell_trader grocer fruit_seller date_seller cheesemonger mushroom_grower beekeeper herbalist brewer trap_maker cook shepherd wool_trader outfitter leatherworker furrier toolsmith quarry_worker armorer cutler mason ice_cutter prospector potter gem_cutter lapidary guild_master glassworker glass_seller cartographer pilot surveyor mineral_surveyor harbour_master factor elder warden water_warden keeper clerk'.split(): L['resident.endlessocean.'+t]={'factor':'Island Factor','keeper':'Light Keeper','warden':'Fire Warden','cook':'Cook'}.get(t,t.replace('_',' ').title())
w(A+'lang/en_us.json',L); w(R+'data/minecraft/tags/point_of_interest_type/acquirable_job_site.json',{'values':[E+'shipwright']})
def shipwright(): # laid over the villager of the climate: a blue headcloth, a dark jacket and a leather apron with a rule in its pocket
    g=np.random.default_rng(77); i=np.zeros((64,64,4))
    def f(x0,y0,x1,y1,c): i[y0:y1,x0:x1,:3]=np.array(c)+g.normal(0,5,(y1-y0,x1-x0,1)); i[y0:y1,x0:x1,3]=255
    f(40,0,48,8,(52,84,122)); f(32,8,64,11,(52,84,122)); f(32,11,64,12,(36,60,92)); f(59,12,61,15,(44,72,106)) # headcloth, its knot behind
    f(16,26,44,38,(46,54,66)); f(22,20,28,26,(46,54,66)); f(0,44,28,62,(46,54,66)); f(6,38,14,44,(46,54,66)) # jacket
    f(23,28,29,38,(134,92,54)); f(7,47,13,61,(134,92,54)); f(0,52,28,53,(78,52,32)); f(8,55,12,58,(110,74,42)); f(10,53,11,57,(222,190,92)) # apron, belt, pocket, rule
    f(44,22,60,34,(46,54,66)); return Image.fromarray(np.clip(i,0,255).astype('uint8'),'RGBA')
for k in ('villager','zombie_villager'): p=f'{A}textures/entity/{k}/profession/shipwright.png'; os.makedirs(os.path.dirname(p),exist_ok=True); shipwright().save(p)
w(R+'pack.mcmeta',{'pack':{'description':'Endless Ocean','pack_format':34}})
print(len(M),'models;',FIXED[0],'flickering face pairs found,',FIXED[1],'left')

# ---- words of the Echoes, each file kept by whoever makes them
import glob
lang=json.load(open(A+'lang/en_us.json'))
for f in sorted(glob.glob('tools/echoes/lang_*.json')): lang.update(json.load(open(f)))
w(A+'lang/en_us.json',lang)

# ---- their relics lie in island chests, wrecks and captains' chests, never in what a trial pays; the function picks somebody the finder lacks
CHANCE={'main':.07,'secret':.12,'side':.02,'wreck':.03,'wreck_main':.06,'wreck_war':.06,**{f'enemy_captain_{t}':c for t,c in ((1,.04),(2,.07),(3,.1),(4,.14))}}
for n,c in CHANCE.items():
    p=f'{D}loot_table/chests/{n}.json'; t=json.load(open(p)); t['pools']=[q for q in t['pools'] if 'any_echo' not in json.dumps(q)]
    t['pools'].append({'rolls':1,'entries':[{'type':'minecraft:item','name':E+'lucerne_hale_relic','functions':[{'function':E+'any_echo'}]}],'conditions':[{'condition':'minecraft:random_chance','chance':c}]}); w(p,t)
