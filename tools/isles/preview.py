"""Look at a Java island design next to the approved Python one.
  preview.py CrescentBay 1 small.crescent_bay     builds both with seed 1, writes /tmp/isles/WORKTREE/CrescentBay_1.png, says how many blocks differ
  preview.py CrescentBay 1                        only the Java one
  preview.py --file island.vol out.png            a volume file (also the ones the server test dumps)
Options after them: yaw=30 pitch=25 zoom=1.2 light=sunset at=x,y,z  game (hide what the game will not get from us)
STUDIO (default /home/claude/studio) holds kit.py and vox.so."""
import os,sys,subprocess,struct,importlib,gzip,numpy as np
# every worktree has its own folder, so several people can work at once
HERE=os.path.dirname(os.path.abspath(__file__));ROOT=os.path.dirname(os.path.dirname(HERE));TMP='/tmp/isles/'+os.path.basename(ROOT);sys.path.insert(0,os.environ.get('STUDIO','/home/claude/studio'))
from kit import *;from kit import _L
# materials only the Java kit has
for n,c in dict(honeycomb=(229,148,29),glass_blue=(156,200,236)).items(): NAMES.append(n);PAL=np.vstack([PAL,np.array([c],np.float32)/255]).astype(np.float32);KIND=np.append(KIND,np.uint8(1))
LT=dict(day=((.62,.66,.30),)+Isle.LIGHT['day'][1:],sunset=((.80,.38,.24),)+Isle.LIGHT['sunset'][1:],storm=((.55,.75,.30),)+Isle.LIGHT['storm'][1:],night=((.50,.72,.32),)+Isle.LIGHT['night'][1:],nether=Isle.LIGHT['nether'],cold=((.66,.50,.50),(1.10,1.02,.98),(.50,.60,.78),(.04,.15,.27),(.16,.46,.54),4.2));LT['morning']=LT['day']
def shot(v,sea,W=1000,H=660,yaw=0,pitch=28,light='day',zoom=1.,at=(0,None,0),ss=2,**_):
    "camera that is not mirrored: yaw 0 looks north from the south with east on the right, light from the upper left behind the viewer"
    nz,nx,ny=v.shape;v=np.ascontiguousarray(v);su,sc,ac,dp,sh,cl=LT[light];y,p=np.radians(yaw+180),np.radians(pitch);c,q=np.cos(y),np.sin(y);w=(nx+nz)*(.61 if pitch<80 else .5);sw=np.array([su[0]*c+su[2]*q,su[1],su[0]*q-su[2]*c],np.float32);sw/=np.linalg.norm(sw)
    out=np.empty((H*ss,W*ss,3),np.uint8);f=W*ss/w*zoom;h=np.empty((nz,nx),np.int16);_L.floor_(nx,ny,nz,P(v),P(KIND),P(h));cy=sea+(h.max()-sea)*.32 if at[1] is None else at[1]+sea;k=[np.array(e,np.float32) for e in(dp,sh,sc,ac)]
    _L.render(nx,ny,nz,sea,P(v),P(PAL),P(KIND),P(out),W*ss,H*ss,fl(y),fl(p),fl(at[0]+nx/2),fl(cy),fl(at[2]+nz/2),fl(f),P(sw),P(k[0]),P(k[1]),P(k[2]),P(k[3]),fl(cl),1 if light in('night','storm','nether') else 0)
    return Image.fromarray(out[:,::-1]).resize((W,H),Image.BOX)
def load(fn):
    b=open(fn,'rb').read();b=gzip.decompress(b) if b[:2]==b'\x1f\x8b' else b;n=struct.unpack('>i',b[:4])[0];L=b[4:4+n].decode().split('\n');h=L[0].split();nx,nz,ny,sea=map(int,h[:4]);s=nx*nz*ny;v=np.frombuffer(b,np.uint8,s,4+n).reshape(nz,nx,ny);t=np.frombuffer(b,np.uint8,s,4+n+s).reshape(nz,nx,ny) if len(b)>=4+n+2*s else None
    y=float(h[8]);return v,t,sea,dict(yaw=float(h[4]),pitch=float(h[5]),zoom=float(h[6]),at=(float(h[7]),None if y!=y else y,float(h[9])),light=h[10]),L
def opts(a,view):
    for o in a:
        if '=' in o:
            k,x=o.split('=');view[k]=x if k=='light' else tuple(map(float,x.split(','))) if k=='at' else float(x)
    return view
def java(name,seed,out):
    c=TMP+'/classes';os.makedirs(c,exist_ok=True);d=ROOT+'/src/main/java/com/raftime/endlessocean/isles/';subprocess.run(['javac','-nowarn','-d',c]+[d+s+'/'+f for s in('build','design') for f in os.listdir(d+s) if f.endswith('.java')],check=True,stderr=None)
    subprocess.run(['java','-Xmx3g','-cp',c,'com.raftime.endlessocean.isles.build.Preview',name,str(seed),out],check=True)
if __name__=='__main__':
    a=sys.argv[1:]
    if a[0]=='--file': v,t,sea,view,_=load(a[1]);shot(v,sea,**opts(a[3:],view)).save(a[2]);sys.exit()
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
