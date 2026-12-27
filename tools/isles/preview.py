"""Look at a Java island design next to the approved Python one.
  preview.py CrescentBay 1 small.crescent_bay     builds both with seed 1, writes /tmp/isles/WORKTREE/CrescentBay_1.png, says how many blocks differ
  preview.py CrescentBay 1                        only the Java one
  preview.py --file island.vol out.png            a volume file (also the ones the server test dumps)
  preview.py --sheet GlacierShards out.jpg [seeds=1,2,3]   contact sheet, one row per seed: chart, overview, from the deck on the way in, at player height on the landing; plus one row with the views the design names itself ("eye: x", "aim: x")
Options after them: yaw=30 pitch=25 zoom=1.2 light=sunset at=x,y,z  game (hide what the game will not get from us)
STUDIO (default /home/claude/studio) holds kit.py and vox.so."""
import os,sys,subprocess,struct,importlib,gzip,numpy as np
# every worktree has its own folder, so several people can work at once
HERE=os.path.dirname(os.path.abspath(__file__));ROOT=os.path.dirname(os.path.dirname(HERE));TMP='/tmp/isles/'+os.path.basename(ROOT);sys.path.insert(0,os.environ.get('STUDIO','/home/claude/studio'))
from kit import *;from kit import _L
# materials only the Java kit has
for n,c in dict(honeycomb=(229,148,29),glass_blue=(156,200,236)).items(): NAMES.append(n);PAL=np.vstack([PAL,np.array([c],np.float32)/255]).astype(np.float32);KIND=np.append(KIND,np.uint8(1))
PAL=PAL.copy();KIND=KIND.copy();KIND[NAMES.index('amethyst')]=1   # it gives no light in the game
# What the game tints by the place it grows in. All six grasses of a design are one block and look alike on an island; of the leaves only these are tinted, the rest have their colour in the texture.
GRASSY=('grass','grass_lush','grass_dry','grass_cold','grass_cherry','grass_dark');LEAFY=('leaves','leaves_jungle','leaves_acacia','vine')
def tint(temp,humid):
    "grass and foliage colour of a usual biome of the game for the climate an island asks for; the pack's own biomes may differ"
    t,r=(0.,.5) if temp<-.45 else (.25,.8) if temp<-.15 else (.75,.6 if humid<.1 else .8) if temp<.2 else ((2.,0.) if humid<.1 else (.95,.9)) if temp<.55 else (2.,0.)
    t=min(1.,t);r=min(1.,r)*t;mix=lambda dry,cold,wet:np.array(dry)*(t-r)+np.array(cold)*(1-t)+np.array(wet)*r   # corners of the two colour triangles
    return mix((191,183,85),(128,180,151),(71,205,51))/255,mix((174,164,42),(96,161,123),(26,191,0))/255
def climate(L):
    q=next((l for l in L if l.startswith('climate=')),'climate=0 0.2')[8:].split();g,f=tint(float(q[0]),float(q[1]))
    for n in GRASSY: PAL[NAMES.index(n)]=g*.58          # the textures under the tint are grey, a little over half as bright as white
    for n in LEAFY: PAL[NAMES.index(n)]=f*.56
    PAL[NAMES.index('leaves_pine')]=np.array([97,153,97])/255*.5;PAL[NAMES.index('leaves_pale')]=np.array([90,115,44])/255   # spruce has one tint everywhere, azalea none
    return g*.58,f*.56
LT=dict(day=((.62,.66,.30),)+Isle.LIGHT['day'][1:],sunset=((.80,.38,.24),)+Isle.LIGHT['sunset'][1:],storm=((.55,.75,.30),)+Isle.LIGHT['storm'][1:],night=((.50,.72,.32),)+Isle.LIGHT['night'][1:],nether=Isle.LIGHT['nether'],cold=((.66,.50,.50),(1.10,1.02,.98),(.50,.60,.78),(.04,.15,.27),(.16,.46,.54),4.2));LT['morning']=LT['day']
def shot(v,sea,W=1000,H=660,yaw=0,pitch=28,light='day',zoom=1.,at=(0,None,0),ss=2,**_):
    "camera that is not mirrored: yaw 0 looks north from the south with east on the right, light from the upper left behind the viewer"
    nz,nx,ny=v.shape;v=np.ascontiguousarray(v);su,sc,ac,dp,sh,cl=LT[light];y,p=np.radians(yaw+180),np.radians(pitch);c,q=np.cos(y),np.sin(y);w=(nx+nz)*(.61 if pitch<80 else .5);sw=np.array([su[0]*c+su[2]*q,su[1],su[0]*q-su[2]*c],np.float32);sw/=np.linalg.norm(sw)
    out=np.empty((H*ss,W*ss,3),np.uint8);f=W*ss/w*zoom;h=np.empty((nz,nx),np.int16);_L.floor_(nx,ny,nz,P(v),P(KIND),P(h));cy=sea+(h.max()-sea)*.32 if at[1] is None else at[1]+sea;k=[np.array(e,np.float32) for e in(dp,sh,sc,ac)]
    _L.render(nx,ny,nz,sea,P(v),P(PAL),P(KIND),P(out),W*ss,H*ss,fl(y),fl(p),fl(at[0]+nx/2),fl(cy),fl(at[2]+nz/2),fl(f),P(sw),P(k[0]),P(k[1]),P(k[2]),P(k[3]),fl(cl),1 if light in('night','storm','nether') else 0)
    return Image.fromarray(out[:,::-1]).resize((W,H),Image.BOX)
def load(fn):
    "reads a volume; from here on the pictures have the colours of its climate"
    b=open(fn,'rb').read();b=gzip.decompress(b) if b[:2]==b'\x1f\x8b' else b;n=struct.unpack('>i',b[:4])[0];L=b[4:4+n].decode().split('\n');climate(L);h=L[0].split();nx,nz,ny,sea=map(int,h[:4]);s=nx*nz*ny;v=np.frombuffer(b,np.uint8,s,4+n).reshape(nz,nx,ny);t=np.frombuffer(b,np.uint8,s,4+n+s).reshape(nz,nx,ny) if len(b)>=4+n+2*s else None
    y=float(h[8]);return v,t,sea,dict(yaw=float(h[4]),pitch=float(h[5]),zoom=float(h[6]),at=(float(h[7]),None if y!=y else y,float(h[9])),light=h[10]),L
def opts(a,view):
    for o in a:
        if '=' in o:
            k,x=o.split('=');view[k]=x if k=='light' else tuple(map(float,x.split(','))) if k=='at' else float(x)
    return view
def java(name,seed,out):
    c=TMP+'/classes';os.makedirs(c,exist_ok=True);d=ROOT+'/src/main/java/com/raftime/endlessocean/isles/';subprocess.run(['javac','-nowarn','-d',c]+[d+s+'/'+f for s in('build','design','design2') if os.path.isdir(d+s) for f in os.listdir(d+s) if f.endswith('.java')],check=True,stderr=None)
    subprocess.run(['java','-Xmx3g','-cp',c,'com.raftime.endlessocean.isles.build.Preview',name,str(seed),out],check=True)
def sheet(name,out,seeds=(1,2,3)):
    sys.modules.setdefault('preview',sys.modules[__name__]);import view as V;os.makedirs(TMP,exist_ok=True);rows=[];S=(620,400)
    for n in seeds:
        f=TMP+f'/{name}_{n}.vol';java(name,n,f);I=V.load(f);v,_,sea,cam,L=load(f);A=[l.split('|') for l in L[1:] if l.count('|')>3];xyz=lambda a:tuple(map(float,a[1:4]))
        z,x=np.unravel_index(np.argmax(np.where(np.isin(KIND[v],(1,3)),np.arange(I.ny),0).max(2)),v.shape[:2]);peak=(x-I.nx/2,float(np.where(np.isin(KIND[v[z,x]],(1,3)))[0].max()-sea),z-I.nz/2)
        land=next((xyz(a) for a in A if a[0]=='landing'),None) or next((xyz(a) for a in A if a[0] in('mooring','spawn')),None)
        if land is None: land=(0.,2.,I.nz*.4)
        hard=np.isin(KIND[v],(1,3))
        def free(x,z,y,b,far):
            "blocks one can see from a place along a compass bearing (0 = north) before something solid is in the way"
            for q in range(2,int(far)):
                i,k=int(x+q*np.sin(b)+I.nx/2),int(z-q*np.cos(b)+I.nz/2)
                if not(0<=i<I.nx and 0<=k<I.nz): return far
                if hard[k,i,int(np.clip(y+sea,0,I.ny-1))]: return q
            return far
        # a ship comes in over open water: the bearing from the landing that stays clear longest, the more seaward one of equals
        out_=np.arctan2(land[0],-land[2]);B=[k*np.pi/12 for k in range(24)];R=max(I.nx,I.nz)*.75;b=max(B,key=lambda b:(free(land[0],land[2],1,b,R),np.cos(b-out_)));D=min(R,I.nx*.55);deck=(land[0]+D*np.sin(b),6.,land[2]-D*np.cos(b));aim=(land[0]*.5,peak[1]*.4,land[2]*.5)
        cx,cz=int(np.clip(land[0]+I.nx/2,1,I.nx-2)),int(np.clip(land[2]+I.nz/2,1,I.nz-2));y=int(land[1])+sea
        while y<I.ny-3 and hard[cz,cx,y]: y+=1
        foot=(land[0],y-sea+1.62,land[2]);h=y-sea+3;inl=np.arctan2(peak[0]-land[0],land[2]-peak[2]);b=max([q for q in B if np.cos(q-inl)>.3],key=lambda q:(min(40,free(land[0],land[2],h,q,60)),np.cos(q-inl)));to=(foot[0]+20*np.sin(b),foot[1]+3.5,foot[2]-20*np.cos(b))
        rows+=[titled(shot(v,sea,W=S[0],H=S[1],yaw=0,pitch=89,light=cam['light'],zoom=.62),f'{name}, seed {n}','chart, north up'),titled(shot(v,sea,W=S[0],H=S[1],**cam),'overview'),titled(I.shot(deck,aim,W=S[0],H=S[1],fov=70),'from the deck',f'{D:.0f} blocks off the landing'),titled(I.shot(foot,to,W=S[0],H=S[1],fov=75),'player height','on the landing')]
        if n==seeds[0]: first=I
    own=sorted(k[5:] for k in first.labels if k.startswith('eye: ') and 'aim: '+k[5:] in first.labels)[:8]
    for k in own: e,a=first.labels['eye: '+k],first.labels['aim: '+k];rows.append(titled(first.shot((e[0],e[1]+1.62,e[2]),a,W=S[0],H=S[1]),k,f'seed {seeds[0]}'))
    if os.path.dirname(out): os.makedirs(os.path.dirname(out),exist_ok=True)
    grid(rows,4).save(out,quality=90);print(out,f'{len(seeds)} seeds, {len(own)} views of its own')
if __name__=='__main__':
    a=sys.argv[1:]
    if a[0]=='--file': v,t,sea,view,_=load(a[1]);shot(v,sea,**opts(a[3:],view)).save(a[2]);sys.exit()
    if a[0]=='--sheet': sheet(a[1],a[2],[int(x) for o in a[3:] if o.startswith('seeds=') for x in o[6:].split(',')] or [1,2,3]);sys.exit()
    name,seed=a[0],int(a[1]);out=TMP+f'/{name}_{seed}.vol';os.makedirs(TMP,exist_ok=True);java(name,seed,out);v,t,sea,view,L=load(out);view=opts(a[2:],view);w=v
    if 'game' in a: w=v.copy();k=t==2;w[k]=0;k[:,:,sea:]=False;w[k]=m('water')
    ims=[titled(shot(w,sea,**view),f'{name} {seed}','Java'+(', as placed' if 'game' in a else ''))]
    if len(a)>2 and '.' in a[2] and '=' not in a[2]:
        mod,fn=a[2].split('.');I=getattr(importlib.import_module(mod),fn)(seed);ims.append(titled(shot(np.ascontiguousarray(I.v),I.sea,**view),f'{fn} {seed}','Python original'))
        if I.v.shape==v.shape:
            d=I.v!=v;print('blocks that differ: %d of %d non-air (%.2f%%)'%(d.sum(),(I.v>0).sum(),100*d.sum()/(I.v>0).sum()));z,x,y=np.nonzero(d)
            if len(z):
                c=np.bincount(I.v[d].astype(int)*256+v[d]);print('  Python -> Java, most common:',', '.join(f'{NAMES[i//256]}->{NAMES[i%256]} {c[i]}' for i in np.argsort(-c)[:8] if c[i]));print('  around x %d..%d z %d..%d y %d..%d'%(x.min()-I.nx//2,x.max()-I.nx//2,z.min()-I.nz//2,z.max()-I.nz//2,y.min()-sea,y.max()-sea))
        else: print('sizes differ',I.v.shape,v.shape)
    grid(ims,2,TMP+f'/{name}_{seed}.png');print(TMP+f'/{name}_{seed}.png')
