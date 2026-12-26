"""Draws the plans of the enemy ships without the game. Usage: python3 tools/ships/preview.py OUT.png [type,level,seed,yaw,pitch[,cut]] ...
Needs numpy, Pillow, a JDK and the voxel renderer of the design studio (STUDIO, default /home/claude/studio, not part of the mod)."""
import os,sys,subprocess,re,ctypes,numpy as np
from PIL import Image,ImageDraw,ImageFont
HERE=os.path.dirname(os.path.abspath(__file__)); ROOT=os.path.join(HERE,'..','..'); ST=os.environ.get('STUDIO','/home/claude/studio'); L=ctypes.CDLL(ST+'/vox.so'); P=lambda a:a.ctypes.data_as(ctypes.c_void_p); fl=ctypes.c_float
OUT='/tmp/plans'; os.makedirs(OUT,exist_ok=True); N=4
subprocess.run(['javac','-d',OUT,ROOT+'/src/main/java/com/raftime/endlessocean/ship/ShipPlans.java',HERE+'/Preview.java'],check=True,stderr=subprocess.DEVNULL)
WOOD=dict(oak=(162,130,78),spruce=(114,84,48),birch=(192,175,121),jungle=(160,115,80),acacia=(168,90,50),dark_oak=(66,43,20),mangrove=(117,54,48),cherry=(226,178,172))
WOOL=dict(yellow=(248,197,39),green=(84,109,27),orange=(240,118,19),white=(233,236,236),red=(160,39,34),black=(20,21,25),light_blue=(58,175,217),blue=(53,57,157),cyan=(21,137,145),brown=(114,71,40),gray=(62,68,71))
pal=[(0,0,0)]; kind=[0]; ids={}
def mat(c,k=1):
    key=(tuple(c),k)
    if key not in ids: ids[key]=len(pal); pal.append(tuple(v/255 for v in c)); kind.append(k)
    return ids[key]
W_=mat((40,100,170),2)
def shape(s):
    """sub-voxels of one block as an NxNxN array [x,y,z] of materials"""
    a=np.zeros((N,N,N),int); n=s.split('[')[0].replace('endlessocean:',''); pr=dict(q.split('=') for q in re.findall(r'(\w+=\w+)',s)); f=pr.get('facing')
    wood=next((w for w in sorted(WOOD,key=len,reverse=True) if n.replace('stripped_','').startswith(w)),None); c=WOOD.get(wood,(161,125,103) if 'exposed_cut' in n else (82,162,132) if 'cut_copper' in n else (128,128,128))
    if n.startswith('stripped'): c=tuple(min(255,int(v*1.18)) for v in c)
    def full(col,lines=True):
        for y in range(N): a[:,y,:]=mat(tuple(int(v*(.80 if lines and y==0 else 1)) for v in col))
    if n.endswith('_planks') or n.endswith('_log'): full(c)
    elif n.endswith('_stairs'):
        full(c); top=pr['half']=='top'; y=slice(0,2) if top else slice(2,4); h=slice(0,2),slice(2,4)
        if f=='north': a[:,y,h[1]]=0
        if f=='south': a[:,y,h[0]]=0
        if f=='west': a[h[1],y,:]=0
        if f=='east': a[h[0],y,:]=0
    elif n.endswith('_slab'): full(c); a[:,(slice(0,2) if pr['type']=='top' else slice(2,4)),:]=0
    elif n.endswith('_fence'): a[1:3,:,1:3]=mat(c)
    elif n.endswith('_trapdoor'):
        q=mat(c if wood else (190,190,190))
        if pr['open']=='true':
            if f=='east': a[0,:,:]=q
            if f=='west': a[3,:,:]=q
            if f=='south': a[:,:,0]=q
            if f=='north': a[:,:,3]=q
        else: a[:,3 if pr['half']=='top' else 0,:]=q; a[1::2,:,1::2]*=0 if False else 1
    elif n.endswith('_wool'): full(WOOL[n[:-5]],False)
    elif n.endswith('_carpet'): a[:,0,:]=mat(WOOL[n[:-7]])
    elif 'pane' in n: a[1:3,:,1:3]=mat((250,214,120),3); a[:,:,1:3]=mat((250,214,120),3)
    elif n=='lantern': a[1:3,0:3,1:3]=mat((255,200,110),3)
    elif n=='cannon':
        q=mat((58,60,68)); a[1:3,1:3,1:3]=q
        if f in('east','west'): a[:,1:3,1:3]=q
        else: a[1:3,1:3,:]=q
        a[0:4,0,0:4]=mat((92,62,38))
    elif n in('large_sail','medium_sail','grand_sail'): a[1:3,:,1:3]=mat((92,62,38)); a[0:4,0 if int(pr['part'])%3 else 1,0:4]=0
    elif n=='anchor': a[1:3,0:3,1:3]=mat((90,92,100))
    elif n=='rudder': a[1:3,:,:]=mat((120,86,52))
    elif n=='ship_wheel': a[:,1:4,1]=mat((130,92,54))
    elif n=='chest': a[:,0:3,:]=mat((170,120,50))
    elif n=='barrel': full((128,94,54))
    elif n=='hay_block': full((186,160,40),False)
    elif n=='composter': full((130,92,56))
    elif n=='bookshelf': full((150,110,70))
    elif n=='raft_core': full((230,190,90))
    elif 'exposed_cut_copper' in n: full((161,125,103))
    elif 'cut_copper' in n: full((82,162,132))
    elif 'pressure' in n: a[1:3,0,1:3]=mat(WOOD['oak'])
    else: print('unknown',s); full((255,0,255))
    return a
RIG=dict(medium=[(8.7,2.55,2.4,3.0),(5.85,2.7,3.15,3.5)],grand=[(19.7,2.95,3.2,4.3),(16.55,3.5,4.7,5.8),(12.85,3.8,6.2,7.3),(8.85,3.7,7.6,8.4)],large=[(13.7,2.65,2.8,3.7),(10.85,2.9,4.0,4.8),(7.75,3.55,5.0,5.6)])
def ship(t,l,s,cut=False):
    o=subprocess.run(['java','-cp',OUT,'Preview',t,str(l),str(s),'dump'],capture_output=True,text=True).stdout.splitlines(); print(o[-1])
    B=[(int(a),int(b),int(c),d) for a,b,c,d in (q[2:].split(' ',3) for q in o if q.startswith('B '))]; mx=9; z0=min(q[2] for q in B)-4; z1=max(q[2] for q in B)+5; ny=max(q[1] for q in B)+3; sink=4
    draught=float(re.search(r'draught ([\d.]+)',o[-1])[1]); v=np.zeros(((z1-z0)*N,(2*mx+1)*N,(ny+sink)*N),np.uint8); sea=int(round((sink+draught)*N)); cache={}
    if not cut: v[:,:,:sea]=W_
    else: sea=0
    for x,y,z,st in B:
        if cut and x>0 and not(cut==2): continue
        if st not in cache: cache[st]=shape(st)
        a=cache[st].transpose(2,0,1); q=v[(z-z0)*N:(z-z0+1)*N,(x+mx)*N:(x+mx+1)*N,(y+sink)*N:(y+sink+1)*N]; q[a>0]=a[a>0]
        if st.endswith('part=0]') and not cut:
            cloth=mat((228,217,190)); yard=mat((150,108,64))
            for top,drop,wa,wb in RIG[re.search('large|medium|grand',st)[0]]:
                for i in range(int(drop*N)+1):
                    k=i/(drop*N); hw=wa+(wb-wa)*k; belly=.35+1.0*np.sin(min(1,k*1.08)*np.pi)
                    for j in range(int(-hw*N),int(hw*N)+1):
                        d=belly*np.sin((j/(hw*N)+1)/2*np.pi); Z=int((z-z0+.5+.35+d)*N); Y=int((y+sink+top)*N)-i; X=int((x+mx+.5)*N)+j; v[Z,X,Y]=cloth
                v[int((z-z0+.7)*N),int((x+mx+.5-wa-.35)*N):int((x+mx+.5+wa+.35)*N),int((y+sink+top)*N)+1]=yard
    if not cut: # nothing of the sea inside the hull
        dry=np.zeros(v.shape[:2],bool)
    return v,sea,(z0,z1),draught,sink,ny
def shot(t,l,s,yaw,pitch,W=960,H=640,cut=False,light='day'):
    v,sea,(z0,z1),dr,sink,ny=ship(t,l,s,cut); pad=60; big=np.zeros((v.shape[0]+2*pad,v.shape[1]+4*pad,v.shape[2]),np.uint8); big[:,:,:sea]=W_; big[pad:-pad,2*pad:-2*pad]=v; v=np.ascontiguousarray(big)
    sys.path.insert(0,ST); import kit; su,sc,ac,dp,sh,cl=kit.Isle.LIGHT[light]; y,p=np.radians(yaw),np.radians(pitch); cy,sy=np.cos(y),np.sin(y); sun=np.array(su,np.float32); sun/=np.linalg.norm(sun)
    sw=np.array([-abs(sun[0])*cy-sy*sun[2],sun[1],-abs(sun[0])*sy+cy*sun[2]],np.float32); ss=2; nz,nx,Ny=v.shape; f=min(W*ss/((z1-z0)*N*abs(sy)+18*N*abs(cy)+20),H*ss/((ny-2)*N*np.cos(p)+((z1-z0)*abs(cy)+18*abs(sy))*N*np.sin(p)))*.98
    out=np.empty((H*ss,W*ss,3),np.uint8); q=[np.array(a,np.float32) for a in(dp,sh,sc,ac)]; PA=np.array(pal,np.float32); K=np.array(kind,np.uint8)
    L.render(nx,Ny,nz,sea if sea else 1,P(v),P(PA),P(K),P(out),W*ss,H*ss,fl(y),fl(p),fl(nx/2),fl((sink+(ny)*(.44 if not cut else .25))*N),fl(nz/2),fl(f),P(sw),P(q[0]),P(q[1]),P(q[2]),P(q[3]),fl(cl*N),1 if light!='day' else 0)
    im=Image.fromarray(out).resize((W,H),Image.BOX); d=ImageDraw.Draw(im); d.text((10,8),f'{t.lower()} level {l} seed {s}',fill=(255,255,255),font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',18)); return im
if __name__=='__main__':
    ims=[]
    for a in sys.argv[2:]:
        q=a.split(','); ims.append(shot(q[0],int(q[1]),int(q[2]),float(q[3]),float(q[4]),cut=int(q[5]) if len(q)>5 else False))
    c=min(3,len(ims)) if len(ims)!=4 else 2; r=-(-len(ims)//c); S=Image.new('RGB',(c*960,r*640)); [S.paste(m,(i%c*960,i//c*640)) for i,m in enumerate(ims)]; S.save(sys.argv[1])
