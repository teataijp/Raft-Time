"""Island design kit. World axes: x east, z south, y up. SEA = first air layer above the water (top water block is SEA-1).
An island is a uint8 array I.v[z,x,y] of material ids. Build with the methods of Isle, then sheet()/plan()/hero()."""
import numpy as np,ctypes,os
from PIL import Image,ImageDraw,ImageFont
_d=os.path.dirname(os.path.abspath(__file__));_L=ctypes.CDLL(_d+'/vox.so');P=lambda a:a.ctypes.data_as(ctypes.c_void_p);fl=ctypes.c_float
FONT=lambda s,b=1:ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans%s.ttf'%('-Bold' if b else ''),s)
# name:(rgb,kind) kind 1 solid 2 fluid 3 glowing 4 leafy
MATS=dict(air=((0,0,0),0),stone=((128,128,126),1),andesite=((138,140,138),1),deepslate=((78,78,84),1),tuff=((108,110,102),1),calcite=((224,226,220),1),dripstone=((134,107,92),1),basalt=((80,80,88),1),blackstone=((48,42,52),1),obsidian=((26,20,40),1),magma=((214,92,24),3),lava=((255,126,24),3),
 sand=((226,212,160),1),sandstone=((216,200,148),1),red_sand=((196,106,44),1),terracotta=((170,98,68),1),terracotta_orange=((178,92,44),1),terracotta_yellow=((196,142,54),1),terracotta_white=((214,184,164),1),terracotta_brown=((92,62,44),1),mud=((66,62,66),1),clay=((160,166,180),1),gravel=((134,128,126),1),dirt=((134,96,66),1),podzol=((112,82,42),1),path=((156,130,74),1),moss=((92,116,46),1),mycelium=((118,104,110),1),
 grass=((110,160,70),1),grass_lush=((78,158,48),1),grass_dry=((184,172,88),1),grass_cold=((134,166,126),1),grass_cherry=((140,194,98),1),grass_dark=((74,112,54),1),snow=((242,247,250),1),ice=((160,192,248),1),packed_ice=((140,178,244),1),blue_ice=((112,164,250),1),
 log=((104,82,50),1),log_dark=((60,44,28),1),log_pale=((212,208,196),1),log_cherry=((62,38,44),1),planks=((166,132,80),1),planks_dark=((72,50,28),1),planks_red=((118,54,48),1),leaves=((62,122,42),4),leaves_jungle=((44,134,30),4),leaves_pine=((44,84,54),4),leaves_cherry=((240,172,202),4),leaves_autumn=((206,108,38),4),leaves_gold=((222,172,52),4),leaves_acacia=((126,140,52),4),leaves_pale=((178,186,168),4),bamboo=((116,160,50),4),flowers=((230,96,96),4),wheat=((214,186,84),4),vine=((58,110,36),4),
 water=((40,100,170),2),coral_pink=((226,92,158),1),coral_blue=((52,92,216),1),coral_yellow=((232,206,64),1),coral_red=((190,42,48),1),kelp=((66,118,44),4),prismarine=((98,166,150),1),prismarine_dark=((52,92,78),1),prismarine_brick=((106,180,166),1),sea_lantern=((190,232,224),3),
 brick=((126,124,122),1),brick_mossy=((106,122,94),1),brick_deep=((68,68,74),1),brick_black=((52,46,58),1),brick_nether=((50,24,30),1),brick_red=((92,14,18),1),brick_end=((222,228,166),1),purpur=((172,126,172),1),quartz=((238,232,224),1),gold=((250,210,64),1),copper=((192,108,80),1),verdigris=((84,166,136),1),iron=((222,222,222),1),diamond=((108,236,226),1),amethyst=((146,104,204),3),glowstone=((255,214,130),3),lantern=((255,190,96),3),soul_fire=((86,224,232),3),portal=((40,232,190),3),torch=((255,200,92),3),bone=((228,224,204),1),wool_white=((234,236,236),1),wool_red=((164,40,36),1),wool_blue=((54,60,160),1),chest=((176,118,40),1),
 netherrack=((114,50,50),1),crimson=((148,28,32),1),warped=((26,122,112),1),crimson_cap=((130,6,8),4),warped_cap=((22,136,134),4),shroomlight=((250,156,78),3),crimson_stem=((100,44,68),1),warped_stem=((52,108,106),1),soul_sand=((84,64,52),1),end_stone=((222,224,168),1))
NAMES=list(MATS);ID={n:i for i,n in enumerate(NAMES)};PAL=np.array([[c/255*1.0 for c in MATS[n][0]] for n in NAMES],np.float32);KIND=np.array([MATS[n][1] for n in NAMES],np.uint8)
def m(n): return ID[n]
def _h(ix,iz,s):
    a=(ix.astype(np.int64)*374761393+iz.astype(np.int64)*668265263+int(s)*2246822519)&0xffffffff;a=((a^(a>>13))*1274126177)&0xffffffff;a^=a>>16;a=(a*2654435761)&0xffffffff;return (a^(a>>15))/4294967296.
def vn(x,z,s):
    ix=np.floor(x);iz=np.floor(z);fx=x-ix;fz=z-iz;fx=fx*fx*(3-2*fx);fz=fz*fz*(3-2*fz);ix=ix.astype(np.int64);iz=iz.astype(np.int64)
    return (_h(ix,iz,s)*(1-fx)+_h(ix+1,iz,s)*fx)*(1-fz)+(_h(ix,iz+1,s)*(1-fx)+_h(ix+1,iz+1,s)*fx)*fz
def fbm(x,z,s,o=4):
    "2D noise, -1..1. Divide x,z by the feature size in blocks first."
    t=0;a=.5;n=0
    for i in range(o): t=t+a*vn(x*2**i,z*2**i,s+i*17);n+=a;a*=.5
    return t/n*2-1
def ridge(x,z,s,o=4): return 1-np.abs(fbm(x,z,s,o))*2
def sm(a,b,x): t=np.clip((x-a)/(b-a),0,1);return t*t*(3-2*t)
def seg(x,z,pts):
    "distance to a polyline and position 0..1 along it"
    d=np.full(np.shape(x),1e9);p=np.zeros(np.shape(x));n=len(pts)-1
    for i in range(n):
        ax,az=pts[i];bx,bz=pts[i+1];ux,uz=bx-ax,bz-az;t=np.clip(((x-ax)*ux+(z-az)*uz)/(ux*ux+uz*uz+1e-9),0,1);q=np.hypot(x-ax-t*ux,z-az-t*uz);k=q<d;d=np.where(k,q,d);p=np.where(k,(i+t)/n,p)
    return d,p
class Isle:
    def __init__(s,n,ny,seed,sea=24,nz=None,fluid='water',bed='sand'):
        "n x nz columns, ny tall. Origin of X,Z (2D coordinate arrays, shape [z,x]) is the centre. sea = depth of water layers below the surface."
        s.nx=n;s.nz=nz or n;s.ny=ny;s.sea=sea;s.seed=seed;s.r=np.random.default_rng(seed);s.v=np.zeros((s.nz,s.nx,ny),np.uint8);s.fluid=fluid;s.v[:,:,0]=m(bed)
        s.X,s.Z=np.meshgrid(np.arange(s.nx)-s.nx/2+.5,np.arange(s.nz)-s.nz/2+.5);s.Y=np.arange(ny);s.labels=[]
    def noise3(s,sx,sy,sz,o=3,seed=0):
        "3D noise -1..1 shape [z,x,y]; sx,sy,sz feature sizes in blocks (small sy = strata, large sy = columns)"
        a=np.empty((s.nz,s.nx,s.ny),np.float32);_L.fbm3(P(a),s.nx,s.ny,s.nz,fl(sx),fl(sy),fl(sz),o,ctypes.c_uint32(s.seed*31+seed),fl(1000),fl(0),fl(1000));return a
    def ground(s,h,mat='stone'):
        "h: 2D height in blocks above sea level (negative = seabed). Fills solid up to it."
        t=np.clip(np.round(h+s.sea),1,s.ny-1)[...,None];s.v=np.where((s.Y<t)&(s.v==0),np.uint8(m(mat)),s.v)
    def solid(s,mask,mat='stone'): s.v[mask]=m(mat)
    def carve(s,mask): s.v[mask]=0
    def strata(s,mats,thick=3,wob=4,only='stone',seed=3):
        "repaint a material in wavy horizontal bands"
        w=(fbm(s.X/60,s.Z/60,s.seed+seed)*wob)[...,None];k=(np.floor((s.Y+w)/thick).astype(int))%len(mats);s.v=np.where(s.v==m(only),np.array([m(a) for a in mats],np.uint8)[k],s.v)
    def floor(s):
        "2D: y index of highest solid block (ignores fluid and leaves); int array"
        h=np.empty((s.nz,s.nx),np.int16);v=np.ascontiguousarray(s.v);_L.floor_(s.nx,s.ny,s.nz,P(v),P(KIND),P(h));return h.astype(int)
    def slope(s,h=None):
        h=s.floor() if h is None else h;gz,gx=np.gradient(h.astype(float));return np.hypot(gx,gz)
    def skin(s,top,under='dirt',depth=3,where=None,on=('stone',),beach='sand',beach_h=2,max_slope=1.4,bed='sand'):
        "cover exposed ground: top material on gentle slopes, beach near sea level, bed under water. top may be a 2D array of ids."
        f=s.floor();sl=s.slope(f);T=np.where(True,top if isinstance(top,np.ndarray) else m(top),0).astype(np.uint8)*np.ones(f.shape,np.uint8);w=np.ones(f.shape,bool) if where is None else where;ok=np.isin(np.take_along_axis(s.v,f[...,None],2)[...,0],[m(a) for a in on])&w
        hh=f-s.sea+1;land=ok&(hh>0)&(sl<max_slope);b=land&(hh<=beach_h)&(beach is not None);uw=ok&(hh<=0)&(bed is not None);zz,xx=np.nonzero(land|uw)
        for d in range(depth):
            y=f[zz,xx]-d;k=y>0;z1,x1,y1=zz[k],xx[k],y[k];val=np.where(uw[z1,x1],m(bed or 'sand'),np.where(b[z1,x1],m(beach or 'sand'),T[z1,x1] if d==0 else m(under)));g=np.isin(s.v[z1,x1,y1],[m(a) for a in on]);s.v[z1[g],x1[g],y1[g]]=val[g]
    def flood(s,level=None):
        "fill air at or below sea level with the fluid. Call after terrain, before planting."
        s.v[(s.v==0)&(s.Y<(s.sea if level is None else s.sea+level))]=m(s.fluid)
    def put(s,x,y,z,mat,over=True):
        "x,z centred coordinates, y above sea (0 = first block above water)"
        i,j,k=int(np.floor(z+s.nz/2)),int(np.floor(x+s.nx/2)),int(y+s.sea)
        if 0<=i<s.nz and 0<=j<s.nx and 0<=k<s.ny and (over or KIND[s.v[i,j,k]] in(0,4)): s.v[i,j,k]=m(mat)
    def at(s,x,z):
        "height above sea of the ground surface at a point: y where a new block would stand"
        i,j=int(np.clip(z+s.nz/2,0,s.nz-1)),int(np.clip(x+s.nx/2,0,s.nx-1));c=s.v[i,j];k=KIND[c];y=np.nonzero((k==1)|(k==3))[0];return int(y.max())+1-s.sea if len(y) else -s.sea
    def box(s,x0,y0,z0,x1,y1,z1,mat,hollow=False,over=True):
        "inclusive block box; hollow keeps only the shell"
        a=lambda v,n:int(np.floor(v+n/2));i0,i1=sorted((a(z0,s.nz),a(z1,s.nz)));j0,j1=sorted((a(x0,s.nx),a(x1,s.nx)));k0,k1=sorted((int(y0+s.sea),int(y1+s.sea)));I0,J0,K0=max(i0,0),max(j0,0),max(k0,0);S=s.v[I0:i1+1,J0:j1+1,K0:k1+1]
        if S.size==0:return
        M=np.ones(S.shape,bool)
        if hollow: zi,xi,yi=np.ogrid[I0:I0+S.shape[0],J0:J0+S.shape[1],K0:K0+S.shape[2]];M=(zi==i0)|(zi==i1)|(xi==j0)|(xi==j1)|(yi==k0)|(yi==k1)
        if not over:M=M&(np.isin(KIND[S],(0,2,4)))
        S[M]=m(mat)
    def sdf(s,f,mat,x0,x1,y0,y1,z0,z1,over=True):
        "fill where f(x,y,z)<0 inside bounds (centred x,z; y above sea). mat None carves air"
        i0,i1=max(0,int(z0+s.nz/2)),min(s.nz,int(z1+s.nz/2)+1);j0,j1=max(0,int(x0+s.nx/2)),min(s.nx,int(x1+s.nx/2)+1);k0,k1=max(0,int(y0+s.sea)),min(s.ny,int(y1+s.sea)+1)
        if i0>=i1 or j0>=j1 or k0>=k1:return
        z,x,y=np.meshgrid(np.arange(i0,i1)-s.nz/2+.5,np.arange(j0,j1)-s.nx/2+.5,np.arange(k0,k1)-s.sea+.5,indexing='ij');M=f(x,y,z)<0;S=s.v[i0:i1,j0:j1,k0:k1]
        if not over:M&=S==0
        S[M]=0 if mat is None else m(mat)
    def cyl(s,x,y0,y1,z,r,mat,r2=None,hollow=0,over=True):
        "vertical cylinder or cone (r at bottom, r2 at top); hollow = wall thickness"
        r2=r if r2 is None else r2;R=max(r,r2)+1
        def f(a,b,c):
            q=np.hypot(a-x-.0,c-z-.0);rr=r+(r2-r)*(b-y0)/(y1-y0+1e-6);d=q-rr
            return np.where((b<y0)|(b>y1+1),9,np.maximum(d,-(d+hollow)) if hollow else d)
        s.sdf(f,mat,x-R,x+R,y0,y1+1,z-R,z+R,over)
    def ball(s,x,y,z,r,mat,ry=None,over=True): ry=ry or r;s.sdf(lambda a,b,c:np.sqrt(((a-x)/r)**2+((b-y)/ry)**2+((c-z)/r)**2)-1,mat,x-r-1,x+r+1,y-ry-1,y+ry+1,z-r-1,z+r+1,over)
    def tube(s,pts,r,mat,over=True):
        "round tube along 3D points (x,y,z); r a number or one per point. mat None carves a tunnel"
        pts=np.asarray(pts,float);R=np.broadcast_to(np.asarray(r,float),(len(pts),))
        for a,b,ra,rb in zip(pts[:-1],pts[1:],R[:-1],R[1:]):
            u=b-a;L=u@u+1e-9;q=max(ra,rb)+1
            def f(x,y,z):
                t=np.clip(((x-a[0])*u[0]+(y-a[1])*u[1]+(z-a[2])*u[2])/L,0,1);return np.sqrt((x-a[0]-t*u[0])**2+(y-a[1]-t*u[1])**2+(z-a[2]-t*u[2])**2)-(ra+(rb-ra)*t)
            lo,hi=np.minimum(a,b)-q,np.maximum(a,b)+q;s.sdf(f,mat,lo[0],hi[0],lo[1],hi[1],lo[2],hi[2],over)
    def path(s,pts,w,mat='path',on=None):
        "paint a walkway on the ground surface along 2D points"
        d,_=seg(s.X,s.Z,pts);f=s.floor();k=(d<w/2+.35*fbm(s.X/3,s.Z/3,s.seed+77,2))&(f>=s.sea);z,x=np.nonzero(k);s.v[z,x,f[z,x]]=m(mat)
    def tree(s,x,z,kind='oak',size=1.):
        "kinds: oak birch jungle palm pine cherry autumn gold acacia mangrove dead pale crimson warped bush"
        y=s.at(x,z);r=s.r
        if y<1 and kind!='mangrove':return
        L={'oak':('log','leaves'),'birch':('log_pale','leaves'),'jungle':('log','leaves_jungle'),'cherry':('log_cherry','leaves_cherry'),'autumn':('log','leaves_autumn'),'gold':('log_pale','leaves_gold'),'acacia':('log','leaves_acacia'),'mangrove':('log_dark','leaves_jungle'),'dead':('log_pale',None),'pale':('log_pale','leaves_pale'),'crimson':('crimson_stem','crimson_cap'),'warped':('warped_stem','warped_cap'),'pine':('log_dark','leaves_pine'),'palm':('log','leaves_jungle'),'bush':(None,'leaves')}[kind];lg,lf=L
        if kind=='bush': s.ball(x+.5,y+.4,z+.5,1.6*size,lf,1.3*size,False);return
        if kind=='palm':
            h=int(r.integers(6,11)*size);a=r.uniform(0,6.28);b=r.uniform(1,3.5);tx,tz=x,z
            for i in range(h): tx=x+np.cos(a)*b*(i/h)**2;tz=z+np.sin(a)*b*(i/h)**2;s.put(tx,y+i,tz,lg)
            for k in range(7):
                q=k/7*6.28+a
                for i in range(1,5): s.put(tx+np.cos(q)*i,y+h+(0 if i<3 else -1 if i==3 else -2),tz+np.sin(q)*i,lf,False)
            s.put(tx,y+h,tz,lf);return
        if kind=='pine':
            h=int(r.integers(9,17)*size)
            for i in range(h): s.put(x,y+i,z,lg)
            for i in range(2,h+2):
                q=(h+2-i)/(h)*3.4*size*(1 if i%3 else .62)
                for a in range(-4,5):
                    for b in range(-4,5):
                        if a*a+b*b<=q*q: s.put(x+a,y+i,z+b,lf,False)
            return
        if kind=='acacia':
            h=int(r.integers(5,8)*size);a=r.uniform(0,6.28)
            for i in range(h): s.put(x+np.cos(a)*max(0,i-2)*.6,y+i,z+np.sin(a)*max(0,i-2)*.6,lg)
            tx,tz=x+np.cos(a)*max(0,h-3)*.6,z+np.sin(a)*max(0,h-3)*.6;s.ball(tx,y+h+.6,tz,4.2*size,lf,1.2,False);return
        if kind=='mangrove':
            y=max(y,-3);h=int(r.integers(6,10)*size)
            for k in range(5):
                q=k/5*6.28+r.uniform(0,1);s.tube([(x,3,z),(x+np.cos(q)*3,-2,z+np.sin(q)*3)],.55,lg)
            for i in range(2,h): s.put(x,i,z,lg)
            s.ball(x+.5,h+.5,z+.5,3.6*size,lf,2.4*size,False);return
        h=int(r.integers(5,8)*size) if kind!='jungle' else int(r.integers(10,18)*size)
        w=1 if size<1.6 and kind!='jungle' else 1.4*size**.5
        if w>1: s.tube([(x,y-1,z),(x,y+h,z)],w,lg)
        else:
            for i in range(h): s.put(x,y+i,z,lg)
        if kind=='dead':
            for k in range(4): q=k*1.57+r.uniform(0,1);s.tube([(x,y+h*.6+k*.4,z),(x+np.cos(q)*3*size,y+h+k*.4,z+np.sin(q)*3*size)],.5,lg)
            return
        n=4 if kind in('cherry','jungle') or size>1.4 else 2;q=(2.7 if kind!='jungle' else 3.6)*size
        if kind in('crimson','warped'): s.ball(x+.5,y+h,z+.5,3.2*size,lf,2.2*size,False);s.put(x+2,y+h-2,z,'shroomlight',False);return
        for k in range(n): a=k/n*6.28+r.uniform(0,1.5);s.ball(x+.5+np.cos(a)*q*.55,y+h+r.uniform(-.6,1),z+.5+np.sin(a)*q*.55,q*r.uniform(.8,1),lf,q*r.uniform(.6,.75),False)
    def forest(s,kind,density,where=None,min_h=3,max_h=999,max_slope=1.2,size=(.8,1.25),on=None):
        "density: trees per block of ground (0.01 open, 0.03 forest). kind: name or list. where: 2D mask/probability 0..1"
        f=s.floor();sl=s.slope(f);hh=f-s.sea+1;p=density*(1. if where is None else where);k=(s.r.random(f.shape)<p)&(hh>=min_h)&(hh<=max_h)&(sl<max_slope)
        if on is not None:k&=np.isin(np.take_along_axis(s.v,f[...,None],2)[...,0],[m(a) for a in on])
        ks=[kind] if isinstance(kind,str) else kind
        for z,x in np.argwhere(k): s.tree(x-s.nx/2+.5,z-s.nz/2+.5,ks[s.r.integers(len(ks))],s.r.uniform(*size))
    def scatter(s,mat,density,where=None,min_h=1,max_h=999,height=1,max_slope=9,under=False,on=None):
        "single blocks standing on the ground (flowers, coral, rocks); under=True for the seabed"
        f=s.floor();hh=f-s.sea+1;p=density*(1. if where is None else where);k=(s.r.random(f.shape)<p)&(s.slope(f)<max_slope)&((hh<-1) if under else (hh>=min_h)&(hh<=max_h))
        if on is not None:k&=np.isin(np.take_along_axis(s.v,f[...,None],2)[...,0],[m(a) for a in on])
        for z,x in np.argwhere(k):
            for q in range(height if isinstance(height,int) else s.r.integers(*height)):
                y=f[z,x]+1+q
                if y<s.ny and (not under or y<s.sea-1): s.v[z,x,y]=m(mat if isinstance(mat,str) else mat[s.r.integers(len(mat))])
    def waterfall(s,x,z,y_top,dx,dz,w=3,mat=None,y_bot=0):
        "a sheet of fluid falling from (x,z) at y_top (above sea) down to y_bot, facing direction dx,dz"
        px,pz=-dz,dx
        for k in np.arange(-w/2,w/2,.5):
            for y in range(int(y_bot),int(y_top)+1): s.put(x+px*k,y,z+pz*k,mat or s.fluid,False)
    def dock(s,x,z,dx,dz,n=14,w=3):
        "wooden pier starting on the shore at (x,z) and running n blocks out along (dx,dz)"
        px,pz=-dz,dx
        for i in range(n):
            for k in range(-(w//2),w//2+1): s.put(x+dx*i+px*k,1,z+dz*i+pz*k,'planks')
            if i%4==1:
                for k in(-(w//2),w//2):
                    for y in range(-8,3): s.put(x+dx*i+px*k,y,z+dz*i+pz*k,'log_dark')
                    if i%8==5:s.put(x+dx*i+px*k,3,z+dz*i+pz*k,'lantern')
    def raft(s,x,z,l=7,w=5):
        "a small player raft for scale"
        s.box(x-l//2,0,z-w//2,x+l//2,0,z+w//2,'planks');s.box(x,1,z,x,8,z,'log_dark')
        for y in range(3,8): s.box(x,y,z-2,x,y,z+2,'wool_white')
    def person(s,x,z,y=None): y=s.at(x,z) if y is None else y;s.put(x,y,z,'wool_blue');s.put(x,y+1,z,'planks')
    def crumble(s,box,amount=.12,only=None):
        "randomly break a structure: box=(x0,y0,z0,x1,y1,z1); more loss higher up"
        x0,y0,z0,x1,y1,z1=box;i0,i1=int(z0+s.nz/2),int(z1+s.nz/2)+1;j0,j1=int(x0+s.nx/2),int(x1+s.nx/2)+1;k0,k1=int(y0+s.sea),int(y1+s.sea)+1;S=s.v[max(i0,0):i1,max(j0,0):j1,max(k0,0):k1];t=np.linspace(0,1,S.shape[2])**1.5;n=s.r.random(S.shape[:2]);n2=s.r.random(S.shape);M=(n2*.5+n[...,None]*.5<amount*2*t)
        if only:M&=np.isin(S,[m(a) for a in only])
        S[M]=0
    def label(s,x,z,text,y=None): s.labels.append((x,s.at(x,z) if y is None else y,z,text))
    # ---- pictures
    LIGHT=dict(day=((.52,.62,.42),(1.12,1.03,.90),(.50,.58,.70),(.055,.20,.36),(.20,.60,.62),4.6),sunset=((.72,.34,.30),(1.45,.88,.50),(.42,.40,.58),(.07,.15,.30),(.30,.48,.55),7.),storm=((.45,.75,.35),(.52,.55,.66),(.42,.46,.58),(.04,.10,.16),(.12,.26,.30),6.),night=((.40,.72,.42),(.34,.42,.66),(.24,.28,.44),(.02,.06,.14),(.08,.24,.32),7.),nether=((.45,.70,.40),(1.02,.62,.44),(.62,.36,.32),(.85,.28,.03),(1.,.55,.12),5.))
    def shot(s,W=1200,H=800,yaw=35,pitch=30,light='day',zoom=1.,at=(0,None,0),ss=2):
        "beauty render. yaw: degrees clockwise, 0 looks north from the south. at: look-at (x,y above sea,z)"
        v=np.ascontiguousarray(s.v);su,sc,ac,dp,sh,cl=s.LIGHT[light];y,p=np.radians(yaw),np.radians(pitch);w=(s.nx*abs(np.cos(y))+s.nz*abs(np.sin(y)));sun=np.array(su,np.float32);sun/=np.linalg.norm(sun);cy,sy=np.cos(y),np.sin(y)
        sw=np.array([sun[0]*cy-(-sun[2])*sy*1.,sun[1],sun[0]*sy+(-sun[2])*cy],np.float32) # sun turns with the camera: always from the upper left front
        sw=np.array([-abs(sun[0])*cy-sy*sun[2],sun[1],-abs(sun[0])*sy+cy*sun[2]],np.float32)
        out=np.empty((H*ss,W*ss,3),np.uint8);A=lambda q:P(np.array(q,np.float32));f=float(W*ss/w*zoom*1.0);cyy=s.sea+(s.floor().max()-s.sea)*.32 if at[1] is None else at[1]+s.sea
        q=[np.array(a,np.float32) for a in(dp,sh,sc,ac)]
        _L.render(s.nx,s.ny,s.nz,s.sea,P(v),P(PAL),P(KIND),P(out),W*ss,H*ss,fl(y),fl(p),fl(at[0]+s.nx/2),fl(cyy),fl(at[2]+s.nz/2),fl(f),P(sw),P(q[0]),P(q[1]),P(q[2]),P(q[3]),fl(cl),1 if light in('night','storm','nether') else 0)
        im=Image.fromarray(out).resize((W,H),Image.BOX);s._cam=(y,p,at[0]+s.nx/2,cyy,at[2]+s.nz/2,f/ss,W,H);return im
    def project(s,x,y,z):
        "pixel of a world point in the last shot"
        yw,p,cx,cy,cz,f,W,H=s._cam;a,b,c=x+s.nx/2-cx,y+s.sea-cy,z+s.nz/2-cz;u=a*np.cos(yw)+c*np.sin(yw);v=-a*np.sin(yw)*np.sin(p)*-1*-1+b*np.cos(p)+c*np.cos(yw)*np.sin(p)*1;v=a*(-np.sin(yw)*np.sin(p))+b*np.cos(p)+c*(np.cos(yw)*np.sin(p));return W/2+u*f,H/2-v*f
def tag(d,x,y,t,size=17,fg=(245,245,240)):
    w=d.textlength(t,font=FONT(size));d.rectangle((x,y,x+w+16,y+size+12),fill=(12,20,30));d.text((x+8,y+5),t,font=FONT(size),fill=fg);return w+16
def titled(im,title,sub=None):
    d=ImageDraw.Draw(im);tag(d,0,0,title,22);
    if sub:
        w=d.textlength(sub,font=FONT(15,0));d.rectangle((0,34,w+16,60),fill=(12,20,30));d.text((8,38),sub,font=FONT(15,0),fill=(205,218,226))
    return im
def plan(I,W=800,light='day',title='Plan'):
    "annotated top-down plot using I.labels"
    im=I.shot(W,int(W*I.nz/I.nx),yaw=0,pitch=89,light=light,at=(0,0,0));d=ImageDraw.Draw(im);used=[]
    for i,(x,y,z,t) in enumerate(I.labels):
        u,v=I.project(x,y,z);w=d.textlength(t,font=FONT(14))+12;tx=min(max(u+14,4),W-w-4);ty=min(max(v-30,30),im.height-26)
        while any(abs(ty-b)<24 and tx<a+c+4 and a<tx+w+4 for a,b,c in used): ty+=25
        used.append((tx,ty,w));d.line((u,v,tx+6,ty+11),fill=(255,255,255),width=2);d.ellipse((u-4,v-4,u+4,v+4),fill=(255,214,80));d.rectangle((tx,ty,tx+w,ty+22),fill=(12,20,30));d.text((tx+6,ty+3),t,font=FONT(14),fill=(245,245,240))
    s=W/I.nx;d.rectangle((8,im.height-34,8+50*s+16,im.height-8),fill=(12,20,30));d.line((16,im.height-14,16+50*s,im.height-14),fill='white',width=3);d.text((16,im.height-32),'50 blocks',font=FONT(12),fill='white');return titled(im,title)
def grid(ims,cols,path=None,gap=8):
    w,h=ims[0].size;rows=-(-len(ims)//cols);S=Image.new('RGB',(cols*w+(cols-1)*gap,rows*h+(rows-1)*gap),(12,20,30))
    for i,a in enumerate(ims):S.paste(a if a.size==(w,h) else a.resize((w,h)),((i%cols)*(w+gap),(i//cols)*(h+gap)))
    if path:S.save(path)
    return S
