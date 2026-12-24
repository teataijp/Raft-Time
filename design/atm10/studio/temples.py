"""Temple islands. One lost sea-faring people, the Tidewrights, built all seven. Shared motifs:
 tideline  - every building wears a dark prismarine course at the same height above the sea
 crest     - an anchor whose arms are two breaking waves, in verdigris and gold
 prow horn - roofs, gates and piers end in upturned ship prows of verdigris with a gold tip
 moon gate - round doorways;  hook lamp - sea lantern hung from a bent copper post"""
from kit import *
from scipy.ndimage import distance_transform_edt as edt,gaussian_filter as gauss
import sys,time
pi=np.pi;TL=5
_D=Isle.LIGHT['day'];Isle.LIGHT=dict(Isle.LIGHT,day=_D[:5]+(3.7,),sunset=((.72,.34,.30),(1.55,.95,.56),(.54,.50,.64),(.07,.17,.31),(.28,.50,.55),4.),storm=((.45,.75,.35),(.74,.78,.90),(.46,.50,.62),(.04,.11,.17),(.12,.28,.32),3.8),dusk=((.50,.62,.45),(.70,.62,.72),(.40,.40,.58),(.03,.08,.17),(.12,.30,.38),4.2))
# ---------------------------------------------------------------- palettes: natural side
PALS=dict(
 lush=dict(top='grass_lush',tr=['jungle','palm','jungle'],shore='palm',beach='sand',rock=['andesite','stone','andesite','calcite','stone','andesite','tuff'],n='jungle'),
 temperate=dict(top='grass',tr=['oak','oak','birch'],shore='bush',beach='sand',rock=['stone','andesite','stone','stone','gravel'],n='forest'),
 cherry=dict(top='grass_cherry',tr=['cherry','cherry','birch'],shore='bush',beach='sand',rock=['calcite','stone','calcite','andesite','calcite'],n='cherry grove'),
 autumn=dict(top='grass',tr=['autumn','gold','autumn'],shore='bush',beach='gravel',rock=['andesite','stone','tuff','stone'],n='autumn wood'),
 savanna=dict(top='grass_dry',tr=['acacia'],shore='palm',beach='sand',rock=['terracotta','terracotta_orange','sandstone','terracotta','terracotta_white'],n='savanna'),
 cold=dict(top='snow',tr=['pine'],shore='bush',beach='gravel',rock=['stone','andesite','stone','deepslate'],n='snowy pines'),
 taiga=dict(top='grass_cold',tr=['pine','pine','birch'],shore='bush',beach='gravel',rock=['andesite','stone','tuff','deepslate'],n='taiga'),
 storm=dict(top='grass_dark',tr=['pine','dead'],shore='bush',beach='gravel',rock=['basalt','basalt','deepslate','basalt','tuff'],n='storm heath'),
 ash=dict(top='gravel',tr=['dead'],shore='bush',beach='gravel',rock=['basalt','blackstone','deepslate','basalt'],n='ash waste'),
 pale=dict(top='grass_cold',tr=['pale','dead'],shore='bush',beach='sand',rock=['calcite','tuff','andesite','calcite'],n='pale wood'),
 desert=dict(top='sand',tr=['palm','acacia'],shore='palm',beach='sand',rock=['sandstone','sandstone','terracotta_white','sandstone','terracotta_yellow'],n='desert'),
 mangrove=dict(top='grass_dark',tr=['mangrove','jungle'],shore='palm',beach='mud',rock=['tuff','stone','mud','stone'],n='mangrove'))
WALLS=dict(pale=('quartz','calcite','prismarine_brick'),sand=('sandstone','calcite','prismarine_brick'),grey=('brick','andesite','brick_mossy'),deep=('brick_deep','deepslate','brick'),black=('brick_black','blackstone','brick_deep'),clay=('terracotta_white','sandstone','terracotta'))
# ---------------------------------------------------------------- terrain helpers
def wobble(I,a=8,b=22,k=0): return a*fbm(I.X/b,I.Z/b,I.seed+k+1)+a*.25*fbm(I.X/7,I.Z/7,I.seed+k+5,2),a*fbm(I.X/b,I.Z/b,I.seed+k+2)+a*.25*fbm(I.X/7,I.Z/7,I.seed+k+6,2)
def ell(x,z,cx,cz,rx,rz,a=0):
    u=(x-cx)*np.cos(a)+(z-cz)*np.sin(a);v=-(x-cx)*np.sin(a)+(z-cz)*np.cos(a);return (np.hypot(u/rx,v/rz)-1)*min(rx,rz)
def smin(a,b,k=8.): h=np.clip(.5+.5*(b-a)/k,0,1);return b*(1-h)+a*h-k*h*(1-h)
def sdist(f): i=f<0;return gauss(edt(i)-edt(~i),.8)            # + inland, - at sea, in blocks
def profile(I,d,H,W,out=.8,shelf=5,rough=1.5):
    "H plateau height, W width of the shore ramp (small = cliff), out = seabed slope; all may be arrays"
    n=fbm(I.X/20,I.Z/20,I.seed+11);l=.9+H*sm(0,1,np.clip(d/W,0,1)**.85*.999)+rough*n*np.clip(d/9,0,1)
    b=-(1.2+np.maximum(-d-shelf,0)*out+np.maximum(-d,0)*.12)+1.2*fbm(I.X/9,I.Z/9,I.seed+12)*np.clip(-d/5,0,1);return np.where(d>0,l,np.maximum(b,2-I.sea))
def steps(h,s=5,k=.75,lo=4): t=(h-lo)/s;f=np.floor(t);q=lo+s*(f+sm(.55,1,t-f));return np.where(h>lo,h*(1-k)+q*k,h)
def flat(I,h,x,z,r,y,b=10,amt=1):
    e=np.hypot(I.X-x+3*fbm(I.X/14,I.Z/14,I.seed+31),I.Z-z+3*fbm(I.X/14,I.Z/14,I.seed+32));k=(1-sm(r,r+b,e))*amt;return h*(1-k)+y*k
def erode(I,d,where,top=30,amt=.27,s=(13,6,13)):
    "sea-cut notch at the waterline and broken cliff faces where `where` (2D 0..1) says so"
    N=I.noise3(*s,3,9);e=d[...,None];w=where[...,None];y=I.Y-I.sea
    notch=(e>-1)&(e<(1.5+5*w+4*N)*np.clip(1-abs(y-1.5)/4.5,0,1))&(w>.35)&(y>-3)&(y<6)
    face=(N>amt+.05*e/3)&(e<9)&(y>3)&(w>.3);I.v[(notch|face)&(I.v==m('stone'))&(I.Y>2)]=0
def talus(I,d,where,n=60,r=(1,3.2)):
    k=np.argwhere((d<1)&(d>-9)&(where>.45))
    if len(k):
        for i,j in k[I.r.integers(len(k),size=n)]: q=I.r.uniform(*r);x,z=I.X[0,j],I.Z[i,0];I.ball(x,max(I.at(x,z),-3)-.2*q,z,q,'stone',q*.75)
def stacks(I,pts):
    for x,z,r,h in pts:
        a=I.r.uniform(0,6);lx,lz=I.r.uniform(-.12,.12,2);f=lambda u,y,v:np.hypot(u-x-lx*y,v-z-lz*y)-(r*(1.05-.35*np.clip(y/h,0,1))+r*.22*np.sin(np.arctan2(v-z,u-x)*3+a+y/5)-1.2*np.exp(-(y-1)**2/5)+np.maximum(0,-y)*.35)
        I.sdf(f,'stone',x-r*3,x+r*3,1-I.sea,h,z-r*3,z+r*3)
def clothe(I,p,depth=3,max_slope=1.5,top=None,beach_h=2):
    rk=list(dict.fromkeys(p['rock']));I.strata(p['rock'],3,6);I.skin(top or p['top'],on=[a for a in rk],beach=p['beach'],beach_h=beach_h,depth=depth,max_slope=max_slope,bed='sand' if p['beach']!='mud' else 'mud')
def plant(I,p,dens,keep,min_h=3,max_h=60,bush=.02,flowers=.012):
    "keep: 2D 0..1 mask where plants may stand"
    t=sm(-.25,.35,fbm(I.X/26,I.Z/26,I.seed+41));f=I.floor()-I.sea;hi=1-sm(max_h*.55,max_h,f);K=[p['top'],'moss','podzol']
    I.forest(p['tr'],dens,keep*t*hi,min_h,max_h,on=K);I.forest('bush',bush,keep*(.35+.65*t),min_h,on=K);I.forest(p['shore'],dens*.45,keep,2,4,.8,on=K+[p['beach']])
    if flowers and p['top'] in('grass','grass_lush','grass_cherry','grass_cold'): I.scatter('flowers',flowers,keep*sm(0,.4,fbm(I.X/11,I.Z/11,I.seed+42)),3,max_h,max_slope=1,on=[p['top']])
def reefs(I,where=1.,dens=.05): I.scatter(['coral_pink','coral_yellow','coral_blue','coral_red','kelp','kelp'],dens,where*sm(-.05,.4,fbm(I.X/13,I.Z/13,I.seed+51)),under=True,height=(1,4))
def cascade(I,x,z,a,L=60,w=3,mat='water',wob=2.,stop=0):
    "a stream sunk one block into the ground that follows direction a and drops as falls wherever the ground drops, until the sea"
    ph=I.r.uniform(0,6);f=I.floor()-I.sea+1;prev={};
    for t in np.arange(0,L,.5):
        b=wob*(np.sin(t/7+ph)-np.sin(ph))
        for k in np.arange(-(w-1)/2,w/2,.5):
            u,v=x+np.cos(a)*t-np.sin(a)*(b+k),z+np.sin(a)*t+np.cos(a)*(b+k);i,j=int(v+I.nz/2),int(u+I.nx/2)
            if not(0<=i<I.nz and 0<=j<I.nx):continue
            y=min(int(f[i,j]),prev.get(k,999))
            if f[i,j]>stop: I.v[i,j,I.sea+y-1:I.sea+y+4]=0;I.v[i,j,I.sea+y-1]=m(mat)
            p=prev.get(k)
            if p is not None and p-y>1: I.v[i,j,I.sea+max(y,stop)-1:I.sea+p]=m(mat)
            prev[k]=y
def yaw_from(a,off=0): "camera yaw so that we look from world angle a (x=cos,z=sin)";return np.degrees(np.arctan2(np.cos(a),-np.sin(a)))+off
# ---------------------------------------------------------------- building frame: local u (right), v (forward/front is +v), turned by quarter turns
class Fr:
    def __init__(s,I,x,z,y=0,q=0): s.I=I;s.x=np.floor(x)+.5;s.z=np.floor(z)+.5;s.y=int(round(y));s.q=q%4;s.c=[1,0,-1,0][s.q];s.s=[0,1,0,-1][s.q];s.a=s.q*pi/2
    def P(s,u,v): return s.x+u*s.c-v*s.s,s.z+u*s.s+v*s.c
    def L(s,x,z): x,z=x-s.x,z-s.z;return x*s.c+z*s.s,-x*s.s+z*s.c
    def box(s,u0,y0,v0,u1,y1,v1,mat,hollow=False,over=True): a,b=s.P(u0,v0);c,d=s.P(u1,v1);s.I.box(a,y0+s.y,b,c,y1+s.y,d,mat,hollow,over)
    def air(s,*a): s.box(*a,'air')
    def put(s,u,y,v,mat,over=True): a,b=s.P(u,v);s.I.put(a,y+s.y,b,mat,over)
    def cyl(s,u,y0,y1,v,r,mat,r2=None,hollow=0,over=True): a,b=s.P(u,v);s.I.cyl(a,y0+s.y,y1+s.y,b,r,mat,r2,hollow,over)
    def ball(s,u,y,v,r,mat,ry=None,over=True): a,b=s.P(u,v);s.I.ball(a,y+s.y,b,r,mat,ry,over)
    def tube(s,pts,r,mat,over=True): s.I.tube([(*s.P(p[0],p[2]),p[1]+s.y) if 0 else (s.P(p[0],p[2])[0],p[1]+s.y,s.P(p[0],p[2])[1]) for p in pts],r,mat,over)
    def sdf(s,f,mat,u0,u1,y0,y1,v0,v1,over=True):
        a,b=s.P(u0,v0);c,d=s.P(u1,v1);s.I.sdf(lambda x,y,z:f(*(lambda q:(q[0],y-s.y,q[1]))(s.L(x,z))),mat,min(a,c),max(a,c),y0+s.y,y1+s.y,min(b,d),max(b,d),over)
    def at(s,u,v): return s.I.at(*s.P(u,v))-s.y
    def label(s,u,v,t,y=None): x,z=s.P(u,v);s.I.label(x,z,t,None if y is None else y+s.y)
CREST=["....G....","...G.G...","....V....","..VVVVV..","....V....","....V....","V...V...V","VV..V..VV","VVV.V.VVV",".VVVVVVV.","...VVV..."]
def crest(F,u,y,v,axis='v',k=1,mats=('verdigris','gold')):
    "the wave-anchor, drawn on a wall facing local +/-v (axis v) or +/-u (axis u); (u,y,v)=bottom centre"
    for j,row in enumerate(CREST[::-1]):
        for i,c in enumerate(row):
            if c!='.':
                for a in range(k):
                    for b in range(k):
                        w=(i-4)*k+a;F.put(u+(w if axis=='v' else 0),y+j*k+b,v+(w if axis=='u' else 0),mats[c=='G'])
def horn(F,u,y,v,du,dv,l=5,h=6,r=1.1,mat='verdigris'):
    p=[(u+du*l*t,y+h*t**2.2,v+dv*l*t) for t in np.linspace(0,1,7)];F.tube(p,np.linspace(r,.55,7),mat);F.put(*[p[-1][0],p[-1][1]+1,p[-1][2]],'gold')
def lamp(F,u,v,du=1,dv=0,h=5,y=None,mat='verdigris'):
    y=F.at(u,v) if y is None else y;F.box(u,y-1,v,u,y,v,'prismarine_dark');F.box(u,y+1,v,u,y+h,v,mat);F.put(u+du,y+h,v+dv,mat);F.put(u+2*du,y+h,v+2*dv,mat);F.put(u+2*du,y+h-1,v+2*dv,'sea_lantern')
def pillar(F,u,v,y0,h,r=1.3,mat='quartz',trim='verdigris',keep=1.):
    H=max(2,int(h*keep));F.cyl(u,y0,y0+1,v,r+.9,mat);F.cyl(u,y0+2,y0+H-1,v,r,mat)
    if keep>=1: F.cyl(u,y0+h-2,y0+h-2,v,r+.4,trim);F.cyl(u,y0+h-1,y0+h-1,v,r+.9,mat)
def moongate(F,u,v,y,r,th=2,mat='quartz',trim='verdigris',ax='v',fl=0,horns=True):
    "free-standing round gate, opening radius r, centre r-1 above y"
    c=y+r-1;g=(lambda a,b,e:(a-u,e-v)) if ax=='v' else (lambda a,b,e:(e-v,a-u));R=r+5
    b=(u-R,u+R,y-3,c+R,v-R,v+R)
    def f(a,h,e): p,q=g(a,h,e);k=np.hypot(p,h-c-.5);return np.maximum(np.maximum(k-(r+2.6),-(k-r)),np.abs(q)-th-.4)
    F.sdf(f,mat,*b)
    def f2(a,h,e): p,q=g(a,h,e);k=np.hypot(p,h-c-.5);return np.maximum(np.maximum(k-(r+.9),-(k-r)),np.abs(q)-th-1.3)
    F.sdf(f2,trim,*b)
    def f3(a,h,e): p,q=g(a,h,e);return np.maximum(np.maximum(np.abs(p)-(r+3.4),np.abs(h-y+.5)-1.6+fl),np.abs(q)-th-1.6)
    F.sdf(f3,mat,*b)
    if horns:
        for s in(-1,1):
            a=.95;p=(r+2)*np.cos(a)*s;yy=c+(r+2)*np.sin(a)
            if ax=='v': horn(F,u+p,yy,v,s,0,r*.7,r*.75,1.4,trim)
            else: horn(F,u,yy,v+p,0,s,r*.7,r*.75,1.4,trim)
def tideline(I,mats,mask=None,y=TL):
    S=I.v[:,:,I.sea+y];k=np.isin(S,[m(a) for a in mats]);S[k if mask is None else k&mask]=m('prismarine_dark')
def age(I,mask,mats,p=.2,to=('moss','brick_mossy','vine'),lo=0,hi=60):
    "moss, vines and stains on masonry inside a 2D mask"
    lo,hi=int(lo),int(hi);k=np.zeros(I.v.shape,bool);k[:,:,I.sea+lo:I.sea+hi]=(np.isin(I.v[:,:,I.sea+lo:I.sea+hi],[m(a) for a in mats])&mask[...,None]);n=fbm(I.X/6,I.Z/6,I.seed+61);k&=(I.r.random(k.shape)<p*np.clip(1+1.6*n,0,2)[...,None]);T=np.array([m(a) for a in to],np.uint8);I.v[k]=T[I.r.integers(len(T),size=int(k.sum()))]
def disc(I,x,z,r): return np.hypot(I.X-x,I.Z-z)<r
def ruinate(I,x,z,r,y0,y1,amt,mats,s=9,low=.15):
    "remove coherent bites of masonry, more towards the top; then drop pieces with nothing under or beside them"
    N=fbm(I.X/s,I.Z/s,I.seed+71)[...,None]+.35*fbm((I.X+I.Z)/4,(I.X-I.Z)/4,I.seed+72,2)[...,None];t=np.clip((I.Y-I.sea-y0)/(y1-y0),0,1);k=(N>1.05-amt*(low+(1.3-low)*t))&disc(I,x,z,r)[...,None]&(I.Y>=I.sea+y0)&np.isin(I.v,[m(a) for a in mats]);I.v[k]=0
def drop_floaters(I,min_y=1):
    "delete small bits not connected to the island"
    from scipy.ndimage import label
    k=np.isin(KIND[I.v],(1,3,4));L,n=label(k,np.ones((3,3,3)))
    if n>1: b=L[I.nz//2,I.nx//2,0];g=(L!=b)&(L>0);g[:,:,:I.sea+min_y]=False;I.v[g]=0
def cutaway(I,F,yaw,pitch,cu=0,depth=-12,half=40,W=700,H=500,zoom=2.,look=6,light='day',front=14,axis_v=True,shift=0,run=None):
    "picture with the half facing the camera sliced away along the frame's own axis"
    J=object.__new__(Isle);J.__dict__.update(I.__dict__);J.v=I.v.copy();a=np.radians(yaw);cam=np.array([np.sin(a),-np.cos(a)]);U=np.array(F.P(1,0))-np.array(F.P(0,0));V=np.array(F.P(0,1))-np.array(F.P(0,0))
    cand=[U,-U,V,-V];n=max(cand,key=lambda q:q@cam);x,z=I.X-F.x,I.Z-F.z;g=x*n[0]+z*n[1]-cu;l=np.abs(-x*n[1]+z*n[0]);y=I.Y-I.sea-F.y
    J.v[((g>.4)&(l<half))[...,None]&(y>=depth+np.maximum(0,g-front)[...,None]*np.tan(np.radians(pitch))*.95)]=0
    drop_floaters(J);return J.shot(W,H,yaw,pitch,light,zoom,at=(F.x,F.y+look,F.z))
# ================================================================ 1 HEART OF THE TIDE
def heart_of_the_tide(seed=1,pal=None,n=216):
    r=np.random.default_rng(seed*7+1);pal=pal or['cherry','lush','desert','autumn'][seed%4];p=PALS[pal];I=Isle(n,112,seed,sea=20);X,Z=I.X,I.Z;I.pal=pal
    M=WALLS['pale' if pal!='desert' else 'sand'];q=int(r.integers(4));op=q*pi/2+pi/2;ang=op+r.uniform(-.3,.3);co,so=np.cos(op),np.sin(op)       # basin opens to `op`; frame front (+v) is op
    Rt=int(r.integers(17,22));Rb=Rt+r.uniform(15,20);H=r.uniform(30,42);span=r.uniform(2.0,2.5);wx,wz=wobble(I,7,24)
    hx,hz=co*8,so*8;xx,zz=X-hx+wx,Z-hz+wz;rad=np.hypot(xx,zz);th=(np.arctan2(zz,xx)-ang-pi+pi)%(2*pi)-pi;th=np.angle(np.exp(1j*(np.arctan2(zz,xx)-ang-pi)))     # 0 at the back of the bay
    skew=r.uniform(-.5,.5);back=np.clip(1-np.abs(th-skew*.4)/span,0,1);wid=6+17*sm(0,.8,back)*(1+.18*fbm(X/30,Z/30,seed+3));f=np.abs(rad-Rb-15)-wid;f=np.where(np.abs(th)>span,np.maximum(f,(np.abs(th)-span)*rad-6),f)
    side=1 if r.random()<.5 else -1;ma=ang+pi+side*r.uniform(1.0,1.35);mx,mz=hx+np.cos(ma)*(Rb+20),hz+np.sin(ma)*(Rb+20);f=smin(f,ell(X+wx,Z+wz,mx,mz,24,20,ma),8);f=np.maximum(f,Rb-7-rad)
    d=sdist(f);outer=sm(Rb+8,Rb+20,rad);hh=5+(H-5)*sm(.12,.95,back)
    h=profile(I,d,hh,5+5*sm(-.3,.4,fbm(X/16,Z/16,seed+9)),rough=2.2);h=steps(h,8,.6);h=flat(I,h,mx,mz,15,6,9)
    lag=rad<Rb+6;h=np.where((d<=0)&lag,np.maximum(h,-5.5-1.2*fbm(X/10,Z/10,seed+8)),h);h=flat(I,h,hx,hz,Rt+4,-7,5)
    I.ground(h);erode(I,d,outer*sm(.2,.5,back));talus(I,d,outer,40)
    for k in range(int(r.integers(2,5))):
        a=ang+(1 if k%2 else -1)*r.uniform(.55,.8);R=Rb+r.uniform(12,34);stacks(I,[(hx+np.cos(a)*R,hz+np.sin(a)*R,r.uniform(3,5.5),r.uniform(8,20))])
    clothe(I,p);I.flood()
    # --- temple
    F=Fr(I,hx,hz,0,(q)%4);F=Fr(I,hx,hz,0,[0,1,2,3][q]);W,W2,W3=M
    for R,a,b in((Rt+9,-20,-3),(Rt+7,-3,-2),(Rt+5,-2,-1),(Rt+3,-1,1),(Rt+1,1,2)): F.cyl(0,a,b,0,R,W2)
    F.cyl(0,2,2,0,Rt+1,W);N=int(r.choice([8,12,16]));dr=int(r.integers(9,13));Ri=Rt-3;nd=N;ruin=r.uniform(.25,.75)
    fl=2
    F.cyl(0,-9,fl+1,0,Ri-1,'air')                                                     # the tide well
    for k in range(5): F.cyl(0,-9,-7+k*2,0,Ri-1,W2 if k%2 else W3,hollow=5.5-k*1.1)
    F.cyl(0,-10,-9,0,Ri,'sea_lantern' if 0 else W3)
    for k in range(16): a=k/16*2*pi;F.put((Ri-6.5)*np.cos(a),-8,(Ri-6.5)*np.sin(a),'sea_lantern');F.put((Ri-2)*np.cos(a),-1,(Ri-2)*np.sin(a),'sea_lantern')
    lev=I.sea-2+0;S=I.v;kk=disc(I,F.x,F.z,Ri-1)[...,None]&(I.Y<lev)&(S==0);S[kk]=m('water')
    F.cyl(0,-9,1,0,2.2,W2);F.cyl(0,2,3,0,3.9,W);F.cyl(0,4,4,0,2.4,'gold')            # pedestal
    for a in range(4):
        c,s=[(1,0),(0,1),(-1,0),(0,-1)][a];F.box(c*3+s,2,s*3+c,c*Ri-s,2,s*Ri-c,W)
        for g in(1,): F.put(c*2+0,5,s*2,'gold');F.put(c*2,6,s*2,'gold')
    F.ball(0,7,0,1.6,'coral_red',1.9);F.put(0,9,0,'sea_lantern')
    # drum with arched openings, colonnade, entablature
    def drum(u,y,v): a=np.arctan2(v,u);k=np.abs((a*nd/(2*pi)+.5)%1-.5)*2*pi/nd*Rt;R=np.hypot(u,v);half=pi*Rt/nd*.62;o=np.hypot(k,np.maximum(y-(dr-2-half),0))-half;return np.maximum(np.maximum(R-Rt+2.,Ri-R),-o)
    F.sdf(drum,W,-Rt,Rt,fl+1,dr+2,-Rt,Rt)
    for k in range(N):
        a=(k+.5)/N*2*pi;pillar(F,Rt*np.cos(a),Rt*np.sin(a),fl+1,dr,1.2,W)
    F.cyl(0,fl+dr+1,fl+dr+1,0,Rt+1.6,W,hollow=6);F.cyl(0,fl+dr+2,fl+dr+2,0,Rt+2.4,'verdigris',hollow=6);F.cyl(0,fl+dr+3,fl+dr+3,0,Rt+.6,W,hollow=5)
    y0=fl+dr+4;kd=r.uniform(.72,1.25);Rd=Rt-1.5;Hd=Rd*kd;ribs=N if N<16 else 8
    def dome(t,e,only):
        def g(u,y,v):
            R=np.sqrt(u*u+v*v+((y-y0)/kd)**2);a=np.arctan2(v,u);k=np.abs((a*ribs/(2*pi))%1-.5)*2*pi/ribs*np.hypot(u,v);s=np.maximum(R-Rd-e,Rd-t-R);s=np.maximum(s,y0-y)
            if only=='rib': s=np.maximum(s,(pi/ribs*np.hypot(u,v)-k)-1.1)
            if only=='band': s=np.maximum(s,np.abs((y-y0)/Hd-.42)*Hd-.8)
            return np.maximum(s,3.4-np.hypot(u,v)+0*y)
        return g
    b=(-Rt-3,Rt+3,y0-1,y0+Hd+4,-Rt-3,Rt+3);dm=[W3,W2,W3,W][int(r.integers(4))];F.sdf(dome(1.8,0,''),dm,*b)
    nn=fbm(X/8,Z/8,seed+91)[...,None];sh=np.zeros(1);
    holes=(nn>.60-ruin*.62)&disc(I,F.x,F.z,Rt)[...,None]&(I.v==m(dm))&(I.Y>I.sea+y0+1);I.v[holes]=0
    F.sdf(dome(2,1.0,'rib'),'verdigris',*b);F.sdf(dome(2,1.0,'band'),W,*b)
    yt=y0+int(Hd);F.cyl(0,yt-1,yt,0,4.6,'verdigris',hollow=1.8)                         # lantern cupola
    for k in range(8): a=k/8*2*pi;F.box(round(3.4*np.cos(a)),yt+1,round(3.4*np.sin(a)),round(3.4*np.cos(a)),yt+4,round(3.4*np.sin(a)),W)
    F.cyl(0,yt+5,yt+5,0,4.6,'verdigris');F.cyl(0,yt+6,yt+9,0,3.6,'verdigris',.8);F.cyl(0,yt+10,yt+13,0,.6,'gold');F.cyl(0,yt+1,yt+3,0,1.3,'sea_lantern')
    for k in range(4): a=k*pi/2+pi/4;horn(F,(Rt+1)*np.cos(a),fl+dr+3,(Rt+1)*np.sin(a),np.cos(a),np.sin(a),5,7,1.2)
    # sea stairs and front gate, two piers, side tide bells
    F.box(-5,-3,Rt,5,0,Rt+15,W2);F.box(-4,1,Rt,4,1,Rt+7,W)
    moongate(F,0,Rt+9,1,5.4,1,W,ax='v',fl=1)
    for s in(-1,1): lamp(F,s*5,Rt+14,s,0,5,1);F.box(s*4,1,Rt+10,s*5,1,Rt+15,W)
    nb=int(r.integers(1,4))*2
    for k in range(nb):
        t=(k//2+1)/(nb//2+1);a=pi/2+(1 if k%2 else -1)*(.55+1.5*t*.9);R=Rt+13;u,v=R*np.cos(a),R*np.sin(a);F.cyl(u,-18,0,v,4.6,W2);F.cyl(u,1,1,v,4,W)
        F.tube([(u*.72,.3,v*.72),(u,.3,v)],1.4,W2);kp=1 if r.random()>ruin*.5 else r.uniform(.3,.7)
        for g in range(4): aa=g*pi/2+pi/4+a;F.cyl(u+3*np.cos(aa),2,int(2+7*kp),v+3*np.sin(aa),.8,W)
        if kp==1: F.cyl(u,10,10,v,4.4,W);F.cyl(u,11,15,v,4.2,'verdigris',.6);F.cyl(u,16,17,v,.6,'gold');F.cyl(u,6,8,v,1.5,'copper');F.put(u,9,v,'gold')
    # aqueduct from the back cliff into the temple: this is what makes the tide
    a0=max(6,int(fl+dr+3));L=Rt-2
    F.box(-2,a0-2,-Rb-16,2,a0-1,-Rt+1,W,over=False);F.box(-2,a0,-Rb-16,-2,a0,-Rt+1,W,over=False);F.box(2,a0,-Rb-16,2,a0,-Rt+1,W,over=False)
    s=int(r.integers(8,11))
    for v in range(Rt+5,int(Rb+16),s):
        F.box(-2,-9,-v-1,2,a0-3,-v+1,W,over=False)
        for g in(-1,1): F.box(-2,a0-3,-v+g*2,2,a0-3,-v+g*2,W,over=False);F.box(-2,a0-4,-v+g*2,2,a0-4,-v+g*2,W,over=False)
    u_,v_=F.L(X,Z);hv=next((v for v in range(Rt+6,int(Rb+20)) if F.at(0,-v)>a0+4),int(Rb+8));k=(np.abs(u_)<1.6)&(v_<-Rt+2)&(v_>-hv-2);S=I.v[:,:,I.sea+a0:I.sea+a0+7];S[k]=np.where(np.arange(7)[None]<1,m('water'),0)
    top=max(F.at(0,-hv-5),a0+4);k=(np.abs(u_+1.5*np.sin(v_/4))<2)&(v_<-hv-2)&(v_>-hv-18)
    for i,j in np.argwhere(k): y=I.at(X[0,j],Z[i,0]);I.put(X[0,j],y-1,Z[i,0],'water') if y>a0+3 else 0
    for u in(-1,0,1):
        for y in range(a0+1,top): F.put(u,y,-hv-1,'water')
        F.air(u,a0+1,-hv,u,top+2,-hv)
    for u in(-1,0,1): F.box(u,-2,-Ri+1,u,a0-1,-Ri+1,'water');F.box(u,a0-1,-Rt-1,u,a0-1,-Ri+1,'water')
    for s_ in(-1,1):
        a=op+pi+s_*r.uniform(.5,.75);R=Rb+22;cascade(I,hx+np.cos(a)*R,hz+np.sin(a)*R,a+pi,32,int(r.integers(2,5)))
    Rg=Rt+1.5;F.sdf(lambda u,y,v:np.maximum(np.abs(np.hypot(u,v)-Rg)-1.6,np.abs(y+5.5)-2),None,-Rt-5,Rt+5,-9,-3,-Rt-5,Rt+5)   # low-tide gallery
    F.box(-Rg,-7,-1,-Ri+2,-5,1,'air');F.box(Ri-2,-7,-1,Rg,-5,1,'air');F.put(0,-7,-Rg,'chest')
    for k in range(12): F.put(Rg*np.cos(k*pi/6+.2),-3,Rg*np.sin(k*pi/6+.2),'sea_lantern')
    # back stair from the meadow: a lamp-lit path round the bay to the aqueduct head
    walls=[W,W2,W3];near=disc(I,F.x,F.z,Rt+20);tideline(I,[W],near,y=TL+1);age(I,near,[W,W2],.05+.07*ruin,('moss','vine','moss'),0,9)
    ab=np.linspace(ma,ang+pi,9);pth=[(hx+np.cos(a)*(Rb+17+2*np.sin(3*a)),hz+np.sin(a)*(Rb+17+2*np.sin(3*a))) for a in ab];I.path(pth,4)
    keep=(1-sm(-3,0,-(seg(X,Z,pth)[0]-4)))*(np.hypot(X-F.x,Z-F.z)>Rt+17)*(np.abs(F.L(X,Z)[0])>5)*(np.hypot(X-mx,Z-mz)>12)
    plant(I,p,.022,keep);reefs(I,(np.hypot(X-F.x,Z-F.z)>Rt+9)*1.,.07)
    G=Fr(I,0,0)
    for i in(1,3,5): x,z=pth[i];lamp(G,x+3,z,-1,0,4)
    lx,lz=mx+np.cos(ma)*21,mz+np.sin(ma)*21
    I.label(mx,mz,'Meadow landing');I.label(*pth[5],'Lamp path');F.label(0,-Rb-10,'Spring + aqueduct');F.label(0,Rt+12,'Moon gate (by raft)');F.label(0,0,'Tidal Heart',y0);F.label(-Rt-1 if side>0 else Rt+1,-3,'SECRET: low-tide gallery',1)
    rx,rz=F.P(0,Rt+24);I.raft(rx,rz);I.yaw=yaw_from(op,24*side);I.F=F;I.sub=f"{p['n']} / {W}, verdigris";I.cut=dict(depth=-11,half=Rt+8,zoom=n/62,look=8);return I
# ================================================================ 2 STORMSPIRE
def bolt(I,x,y,z,seed=0):
    "picture only: a lightning strike"
    r=np.random.default_rng(seed);p=[(x,y,z)]
    while p[-1][1]<I.ny-I.sea-1: a=p[-1];p.append((a[0]+r.uniform(-6,6),a[1]+r.uniform(5,9),a[2]+r.uniform(-6,6)))
    I.tube(p,.75,'sea_lantern');k=len(p)//3;b=p[k];q=[b]
    for _ in range(4): a=q[-1];q.append((a[0]+r.uniform(1,7),a[1]-r.uniform(3,6),a[2]+r.uniform(-4,4)))
    I.tube(q,.5,'sea_lantern')
def stormspire(seed=1,pal=None,n=180):
    r=np.random.default_rng(seed*7+2);pal=pal or['storm','cold','taiga','ash'][(seed-1)%4];p=PALS[pal];I=Isle(n,170,seed,sea=26);X,Z=I.X,I.Z;I.pal=pal
    W,W2,W3={'storm':('brick','andesite','brick_deep'),'cold':('quartz','calcite','brick'),'taiga':('sandstone','calcite','brick'),'ash':('brick_deep','deepslate','brick_black')}[pal]
    q=int(r.integers(4));lee=q*pi/2+pi/2;c,s=np.cos(lee),np.sin(lee);wx,wz=wobble(I,6,20)                      # frame front looks to the lee landing
    U=-(X*s-Z*c);V=X*c+Z*s;R=r.uniform(33,40);el=r.uniform(.85,1.2);H=r.uniform(34,45)
    f=ell(X+wx,Z+wz,-c*10,-s*10,R,R*el,lee);f=smin(f,ell(X+wx,Z+wz,c*30+s*r.uniform(-14,14),s*30-c*r.uniform(-14,14),32,26,lee),12)
    d=sdist(f)
    # columnar basalt: a jittered cell pattern, each column one flat-topped height
    cs=r.uniform(4.2,5.6);gx,gz=np.floor(X/cs),np.floor(Z/cs);best=np.full(X.shape,1e9);bx=np.zeros(X.shape);bz=np.zeros(X.shape);bh=np.zeros(X.shape)
    for i in(-1,0,1):
        for j in(-1,0,1):
            a,b=gx+i,gz+j;px=(a+.5+.42*(_h_(a,b,seed)-.5)*2)*cs;pz=(b+.5+.42*(_h_(a,b,seed+9)-.5)*2)*cs;e=np.hypot(X-px,Z-pz);k=e<best;best=np.where(k,e,best);bx=np.where(k,px,bx);bz=np.where(k,pz,bz);bh=np.where(k,_h_(a,b,seed+5),bh)
    dd=d[np.clip((bz+I.nz/2).astype(int),0,I.nz-1),np.clip((bx+I.nx/2).astype(int),0,I.nx-1)];vv=bx*c+bz*s
    crag=H*sm(26,-22,vv)*sm(-1,9+5*sm(-20,25,vv),dd-1)**.8+3*bh+1.2;low=profile(I,d,7+0*d,16)
    h=np.where((d>0)|(dd>1),np.maximum(low,np.where(dd>0,crag*(.93+.14*bh),-9)),profile(I,d,0*d+5,8,out=.9,shelf=3));h=np.where((dd<=1)&(d<=0)&(d>-12),np.maximum(h,-9+8*bh+d*.7),h)
    tx,tz=-c*r.uniform(12,18),-s*r.uniform(12,18);T=H*.93;h=flat(I,h,tx,tz,15,T,6);mx,mz=c*34,s*34;h=flat(I,h,mx,mz,18,5,8)
    # switchback stair cut in the lee face
    F=Fr(I,tx,tz,round(T),q);sw=[];fx,fz=F.L(mx,mz);turns=int(r.integers(4,6));sd=1 if r.random()<.5 else -1
    for k in range(turns+1): t=k/turns;v=fz*(1-t)*1.0+12*t;sw.append((*F.P(sd*(18-6*t)*(1 if k%2 else -1)*(0 if k==0 else 1)*(0 if k==turns else 1),v if k else fz),))
    ds,ps=seg(X,Z,sw);sh=5+(T-5)*ps;k=1-sm(1.8,3.6,ds);h=np.where(d>2,h*(1-k)+sh*k,h)
    I.ground(h);talus(I,d,sm(10,-10,V),70,(1,3));k_=[(tx-c*r.uniform(38,50)+s*b,tz-s*r.uniform(38,50)-c*b,r.uniform(3,5),r.uniform(12,34)) for b in r.uniform(-32,32,int(r.integers(2,5)))];stacks(I,k_)
    I.strata(p['rock'],7,2);rk=list(dict.fromkeys(p['rock']));I.skin(p['top'],on=rk,beach=p['beach'],max_slope=1.6,depth=2);I.flood()
    for i,j in np.argwhere((ds<1.6)&(d>2)): y=I.at(X[0,j],Z[i,0]);I.put(X[0,j],y-1,Z[i,0],W2)
    # --- the tower: tapering, sides count varies, broken crown
    sd_=int(r.choice([6,8,12]));Rb=r.uniform(9.5,11.5);Ht=int(r.uniform(57,72));tp=r.uniform(.52,.64);F.cyl(0,-14,-1,0,16,W2,over=False);F.cyl(0,0,0,0,15,W);F.cyl(0,1,1,0,13.6,W2)
    def poly(u,v): a=np.arctan2(v,u);k=pi/sd_;return np.hypot(u,v)*np.cos((a%(2*k))-k)
    rr=lambda y:Rb*(1-(1-tp)*np.clip(y/Ht,0,1)**.8)+1.8*np.exp(-y/5)
    lean=r.uniform(-.045,.045,2);brk=r.uniform(0,6.28);dmg=r.uniform(.28,.62)
    ax=lambda y:(lean[0]*y,lean[1]*y)
    def top(u,v): a=np.arctan2(v,u);return Ht*(1-dmg*sm(-.35,.9,np.cos(a-brk)))+4*np.sin(a*5+seed)+2*np.sin(a*11)
    def shell(u,y,v): u,v=u-ax(y)[0],v-ax(y)[1];g=poly(u,v);return np.maximum(np.maximum(g-rr(y),rr(y)-2.2-g),np.maximum(y-top(u,v),-y))
    b=(-18,18,0,Ht+7,-18,18);F.sdf(shell,W,*b)
    F.sdf(lambda u,y,v:np.maximum(shell(u,y,v),np.abs((y%13)-1)-1.0),W3,*b)
    def rib(u,y,v): u,v=u-ax(y)[0],v-ax(y)[1];a=np.arctan2(v,u);k=pi/sd_;e=np.abs((a%(2*k))-0);e=np.minimum(e,2*k-e)*np.hypot(u,v);R=np.hypot(u,v);return np.maximum(np.maximum(e-1.1,np.abs(R-rr(y)/np.cos(k)-.3)-1.2),np.maximum(y-top(u,v)-2,-y))
    F.sdf(rib,W2,*b)
    def slit(u,y,v): u,v=u-ax(y)[0],v-ax(y)[1];a=np.arctan2(v,u);k=pi/sd_;e=np.abs((a%(2*k))-k)*np.hypot(u,v);yy=y%13;return np.maximum(np.maximum(e-1.0,np.abs(yy-7)-3),8-y)
    F.sdf(slit,None,*b)
    for y in range(13,int(Ht*(1-dmg))-2,13): a,b_=ax(y);F.cyl(a,y-1,y-1,b_,rr(y)-1.5,'planks_dark' if y%26 else W2);F.sdf(lambda u,h_,v:np.hypot(u-a-3,v-b_)-2.2,None,-12,12,y-1,y-1,-12,12);F.put(a,y,b_,'lantern')
    # inner spiral stair
    ang=np.arange(0,Ht*(1-dmg*.5)*9)
    for t in np.arange(0,int(Ht*.85),.12):
        a=t*.36;x_,z_=ax(t);R=rr(t)-3.3
        for e in(0,1.,1.8): F.put(x_+(R-e)*np.cos(a),int(t),z_+(R-e)*np.sin(a),W2,False)
    # copper hoops on arms, tilted; rods on every hoop
    nh=int(r.integers(3,5));hoops=[]
    for k in range(nh):
        y=Ht*(.30+.62*k/(nh-1));Rh=rr(y)+r.uniform(4.5,6.5)+(nh-k)*1.0;a0=r.uniform(0,6.28);tl=r.uniform(.05,.28);gap=r.uniform(-.2,1.4)*(1 if k%2 else .3);ga=r.uniform(0,6.28);x_,z_=ax(y)
        pt=lambda a:(x_+Rh*np.cos(a),y+tl*Rh*np.cos(a-a0),z_+Rh*np.sin(a));aa=np.linspace(ga+max(gap,0)/2,ga+2*pi-max(gap,0)/2,40);F.tube([pt(a) for a in aa],.95,'copper' if k%2==0 else 'verdigris')
        for j in range(4):
            a=ga+pi+(j-1.5)*1.45;e=pt(a);hit=Ht if 1 else 0;ri=rr(y);F.tube([(x_+(ri-1.5)*np.cos(a),min(y,e[1])-2,z_+(ri-1.5)*np.sin(a)),e],.7,'verdigris');F.box(e[0],e[1],e[2],e[0],e[1]+5,e[2],'copper');F.put(e[0],e[1]+6,e[2],'gold')
        hoops.append(y)
    # storm altar on the highest whole floor and mast
    a=brk+pi;yt=int(Ht-3);x_,z_=ax(yt);mu,mv=x_+(rr(yt)-1)*np.cos(a),z_+(rr(yt)-1)*np.sin(a);F.tube([(mu,yt-8,mv),(mu,yt+15,mv)],[1.4,.6],'copper');F.box(mu,yt+15,mv,mu,yt+20,mv,'gold')
    for j in range(3): F.tube([(mu-3+j,yt+5+3*j,mv),(mu+3-j,yt+5+3*j,mv)],.5,'verdigris');F.tube([(mu,yt+5+3*j,mv-3+j),(mu,yt+5+3*j,mv+3-j)],.5,'verdigris')
    I.tip=F.P(mu,mv)[0],F.y+yt+20,F.P(mu,mv)[1]
    yf=(int(Ht*(1-dmg))-3)//13*13;x_,z_=ax(yf);F.cyl(x_,yf,yf,z_,2.4,W3);F.box(x_,yf+1,z_,x_,yf+1,z_,'gold');F.box(x_,yf+2,z_,x_,yf+6,z_,'prismarine');F.box(x_-1,yf+5,z_,x_+1,yf+5,z_,'gold');I.alt=(x_,yf,z_)
    # door with crest, forecourt rods, fallen crown lying down the lee slope
    F.box(-2,2,rr(0)-4,2,6,rr(0)+4,'air');moongate(F,0,rr(0)+2,2,3.4,1,W,'copper',fl=1);
    nr=int(r.integers(4,8))
    for k in range(nr):
        a=(k+.5)/nr*2*pi+pi/2;R=13.6;u,v=R*np.cos(a),R*np.sin(a);kp=r.uniform(.4,1) if r.random()<.4 else 1;pillar(F,u,v,0,7,1.2,W,'copper',kp)
        if kp==1: F.box(u,7,v,u,13,v,'copper');F.put(u,14,v,'gold')
    cu,cv=-sd*r.uniform(9,13),fz-r.uniform(-4,3);gy=F.at(cu,cv);fr=rr(Ht)+.6;l=r.uniform(6,8);t_=r.uniform(-.5,.5);e=np.array([np.cos(t_),r.uniform(-.12,.12),np.sin(t_)]);o=np.array([cu,gy+fr*.42,cv]);F.tube([o-e*l,o+e*l],fr,W);F.tube([o-e*(l+fr),o+e*(l+fr)],fr-1.9,None)
    for w_ in(-.75,.0,.75): F.sdf(lambda u,y,v:(lambda t,R:np.maximum(np.abs(t-w_*l)-.8,np.abs(R-fr-.2)-.9))((u-o[0])*e[0]+(y-o[1])*e[1]+(v-o[2])*e[2],np.sqrt(np.maximum((u-o[0])**2+(y-o[1])**2+(v-o[2])**2-((u-o[0])*e[0]+(y-o[1])*e[1]+(v-o[2])*e[2])**2,0))),W3 if w_ else 'copper',cu-18,cu+18,gy-2,gy+20,cv-18,cv+18)
    F.sdf(lambda u,y,v:np.maximum(np.hypot(u-cu,v-cv)-14,y-gy+.1),p['top'],cu-14,cu+14,gy-1,gy,cv-14,cv+14,False)
    # wild rods across the crag
    f=I.floor()-I.sea;kk=np.argwhere((f>12)&(np.hypot(X-tx,Z-tz)>20)&(d>5)&(ds>5));
    for i,j in kk[r.integers(len(kk),size=int(r.integers(4,8)))]: x_,z_=X[0,j],Z[i,0];y=I.at(x_,z_);g=int(r.integers(6,12));I.box(x_,y-1,z_,x_,y+g,z_,'copper');I.box(x_-1,y+g-2,z_,x_+1,y+g-2,z_,'verdigris');I.put(x_,y+g+1,z_,'gold')
    near=disc(I,tx,tz,17);tideline(I,[W],near,y=F.y+TL);age(I,near,[W,W2],.05,('moss','brick_mossy') if pal!='cold' else ('snow','moss'),F.y,F.y+20)
    keep=(ds>4)*(np.hypot(X-tx,Z-tz)>19)*(np.hypot(X-mx,Z-mz)>12)*1.;plant(I,p,.02,keep,max_h=48);reefs(I,1.,.03)
    G=Fr(I,0,0);[lamp(G,x_,z_,1,0,4,mat='copper') for x_,z_ in sw[1:-1]]
    D=Fr(I,*F.P(0,fz+12),0,q);I.dock(D.x,D.z,round(c),round(s),16);I.raft(D.x+c*20+s*7,D.z+s*20-c*7)
    F.label(0,fz,'Lee landing + heath');I.label(*sw[2],'Column stair');F.label(cu,cv,'Fallen crown (shelter)');F.label(0,0,'Storm altar',yf);I.label(I.tip[0],I.tip[2],'Mast: ring the hoops',I.tip[1]);x_,z_=tx-c*24,tz-s*24;I.label(x_,z_,'SECRET: hermit cave, sea side')
    # hidden cave on the weather face, joined to the tower cellar
    I.tube([(tx-c*34,F.y*.45,tz-s*34),(tx-c*20,F.y*.45,tz-s*20),(tx-c*6,F.y*.45+2,tz-s*6)],[4,3.2,2.2],None);I.put(tx-c*8,F.y*.45,tz-s*8,'chest');I.put(tx-c*12,F.y*.45+1,tz-s*12,'lantern')
    I.yaw=yaw_from(lee,-34*sd);I.F=F;I.light='storm';I.pitch=24;I.zoom=1.0;I.look=(F.y+Ht)*.46;I.sub=f"{p['n']} / {W}, copper";I.cut=dict(depth=0,half=22,zoom=n/72,look=yf*.9+3,light='storm');return I
def _h_(a,b,s): return kit_h(a.astype(np.int64),b.astype(np.int64),s)
from kit import _h as kit_h
# ================================================================ 3 THE DROWNED FOUNDRY
def gantry(F,v,w,h,y0=-16,mat='log_dark',arm=6,hook=8):
    for s in(-1,1):
        F.tube([(s*(w+3),y0,v-3),(s*w,h,v)],1.,mat);F.tube([(s*(w+3),y0,v+3),(s*w,h,v)],1.,mat);F.tube([(s*(w+1.5),h*.45,v-1.6),(s*(w+1.5),h*.45,v+1.6)],.6,mat);horn(F,s*(w+1),h,v,s,0,arm,5,1.2)
    F.box(-w-1,h,v-1,w+1,h+1,v+1,mat);F.box(-w-1,h+2,v,w+1,h+2,v,'verdigris');F.box(0,h-hook,v,0,h-1,v,'iron');F.box(-1,h-hook-1,v,1,h-hook-1,v,'copper')
def drowned_foundry(seed=1,pal=None,n=212):
    r=np.random.default_rng(seed*7+3);pal=pal or['ash','savanna','cold','storm'][(seed-1)%4];p=PALS[pal];I=Isle(n,118,seed,sea=22);X,Z=I.X,I.Z;I.pal=pal
    W,W2,W3={'ash':('brick_deep','deepslate','brick'),'savanna':('terracotta_white','sandstone','brick'),'cold':('brick','andesite','brick_deep'),'storm':('brick','andesite','brick_deep')}[pal]
    q=int(r.integers(4));F=Fr(I,0,0,0,q);U,V=F.L(X,Z);sd=1 if r.random()<.5 else -1;wx,wz=wobble(I,8,24);u,v=U+wx,V+wz
    hw=int(r.integers(22,29));Hk=r.uniform(26,36);vu=sd*r.uniform(10,26);vv=-r.uniform(50,56);sink=-sd                                          # the -sd end of the yard has sunk
    f=np.maximum(np.maximum(u*sd-hw-22,-u*sd-hw-1),np.maximum(-v-52,v-19));f=smin(f,ell(u,v,vu,vv+2,38,26),14);f=smin(f,ell(u,v,sd*(hw+18),-6,24,30),10);d=sdist(f)
    e=np.hypot(U-vu+wx*.8,(V-vv)*1.05+wz*.8);cone=Hk*np.clip(1-e/46,0,1)**1.35*1.25;cr=r.uniform(6,8.5)
    h=profile(I,d,np.maximum(4.,cone),8,rough=1.2);h=np.where((d>0)&(cone>4),np.maximum(h,(cone+2.5*ridge(X/14,Z/14,seed+4,3)*np.clip((cone-4)/8,0,1))*np.clip(d/5,0,1)),h);h=steps(h,6,.45,8)
    yard=(np.abs(U)<hw+12)&(V>-30)&(V<16);h=np.where(yard&(d>0),5.,h);h=np.where((V>14)&(V<74)&(np.abs(U)<hw+18),np.minimum(h,np.maximum(3.5-(V-14)*.42,-19)),h)
    h=np.where(e<cr+3,np.minimum(h,Hk-3),h);h=flat(I,h,*F.P(sd*(hw+20),-4),13,5,6);dip=sm(hw*.35,hw+4,-sd*U)*sm(-42,-18,V+6*fbm(X/15,Z/15,seed+6))*8;h=np.where(d>-2,h-dip,h)
    I.ground(h);back=sm(5,-45,V);erode(I,d,back);talus(I,d,back,45);R_=[(*F.P(vu+a,vv-r.uniform(30,40)),r.uniform(3,5),r.uniform(7,20)) for a in r.uniform(-34,34,int(r.integers(2,5)))];stacks(I,R_)
    clothe(I,p,max_slope=1.6);cx,cz=F.P(vu,vv);I.cyl(cx,Hk-9,Hk+12,cz,cr,'air');I.cyl(cx,Hk-10,Hk-6,cz,cr+1.5,'lava');I.cyl(cx,Hk-11,Hk-11,cz,cr+3,'blackstone')
    I.v[(I.v==m(p['top']))&((e<cr+9+3*fbm(X/6,Z/6,seed+7))[...,None])]=m('blackstone')
    I.flood()
    # lava race: crater -> hall -> yard -> sea
    vh0,vh1=-26,-4;ul=int(round(vu*.35));pts=[(vu,vv+cr-1),(vu*.8,-40),(ul,vh0-1)]
    ds,ps=seg(U,V,pts);k=(ds<2.6)&(V>vv+cr-2);fl=I.floor()-I.sea+1;yl=np.round(Hk-7-(Hk-7-13)*sm(0,.92,ps)).astype(int)
    for i,j in np.argwhere(k):
        y=I.sea+yl[i,j]
        if ds[i,j]<1.3: I.v[i,j,1:y]=np.where(I.v[i,j,1:y]==0,m(W2) if (yl[i,j]-fl[i,j]<4 or int(ps[i,j]*40)%5==0) else 0,I.v[i,j,1:y]);I.v[i,j,y-2]=m(W);I.v[i,j,y-1]=m('lava');I.v[i,j,y:y+6]=0
        else: I.v[i,j,y-2:y+1]=m(W);I.v[i,j,y+1:y+6]=0
    # --- hall with a saw-tooth roof (bays = seed), end bay sunk
    hh=int(r.integers(13,17));bay=int(r.integers(8,11));nb=2*hw//bay;hw=nb*bay//2;F.box(-hw,5,vh0,hw,5+hh+10,vh1,'air');F.box(-hw-2,-12,vh0-2,hw+2,4,vh1+2,W2);F.box(-hw-1,4,vh0-1,hw+1,4,vh1+1,W)
    F.box(-hw,5,vh0,hw,5+hh,vh0+1,W);F.box(-hw,5,vh1-1,hw,5+hh,vh1,W);F.box(-hw,5,vh0,-hw+1,5+hh,vh1,W);F.box(hw-1,5,vh0,hw,5+hh,vh1,W)
    for b in range(nb+1):
        x=-hw+b*bay
        for v_ in(vh0-1,vh1+1): F.box(x-1,4,v_-1,x+1,5+hh+1,v_+1,W3);F.box(x-1,5+hh+2,v_,x+1,5+hh+2,v_,'verdigris')
        if b<nb:
            for t in range(bay): F.box(x+t,5+hh+1,vh0,x+t,5+hh+1+int(t*.8),vh0+1,W);F.box(x+t,5+hh+1,vh1-1,x+t,5+hh+1+int(t*.8),vh1,W);F.box(x+t,5+hh+1+int(t*.8),vh0-1,x+t,5+hh+2+int(t*.8),vh1+1,'verdigris' if t%4 else 'copper')
            F.box(x+bay-1,5+hh,vh0+2,x+bay-1,5+hh+int(bay*.8)-1,vh1-2,W3)
            for z_ in range(vh0+4,vh1-3,4): F.box(x+bay-1,5+hh+1,z_,x+bay-1,5+hh+int(bay*.8)-2,z_+1,'glowstone')
            c=x+bay//2;o=abs(c)<bay
            F.sdf(lambda a,y,z:np.maximum(np.hypot(a-c-.0,np.maximum(y-(11 if o else 10),0))-(2.6),5-y),None,x+1,x+bay-1,5,17,vh1-1,vh1+1)
            if r.random()<.6: F.sdf(lambda a,y,z:np.maximum(np.hypot(a-c,np.maximum(y-11,0))-2,8-y),None,x+1,x+bay-1,5,17,vh0-1,vh0+1)
    # chimneys
    nc=int(r.integers(3,6));bk=int(r.integers(nc))
    for k in range(nc):
        x=-hw+6+(2*hw-12)*k/(nc-1);Hc=int(r.uniform(34,50)*(1.12 if k==nc//2 else 1));R=r.uniform(3.2,4.4);kp=Hc if k!=bk else int(Hc*.55);v_=vh0-6;x+=(0 if abs(x-ul)>7 else 8*np.sign(x-ul+.1));F.box(x-R-2,-10,v_-R-2,x+R+2,9,v_+R+2,W2);F.cyl(x,9,kp,v_,R+.8,W,R*.7+.6)
        for y in range(16,kp-2,9): F.cyl(x,y,y,v_,R+1.4-.5*y/Hc,'copper' if (y//9)%2 else 'verdigris')
        if k!=bk:
            F.cyl(x,Hc-2,Hc+1,v_,R+.6,W3);F.cyl(x,Hc-4,Hc+3,v_,R-1.4,'air');F.cyl(x,Hc-5,Hc-3,v_,R-1.2,'magma')
            for g in range(4): horn(F,x+R*[1,0,-1,0][g],Hc+1,v_+R*[0,1,0,-1][g],[1,0,-1,0][g],[0,1,0,-1][g],3,5,1.,'copper')
        else: F.sdf(lambda a,y,z:np.where(y>kp-7+4*np.sin(a*1.3+z)+2*np.cos(z*2),-1,1),None,x-8,x+8,kp-9,kp+3,v_-8,v_+8);F.tube([(x-R-9,F.at(x-R-9,v_-9)+2,v_-9),(x-R-9-10*sd*0-3,F.at(x-R-9,v_-9)+3,v_-20)],R*.8,W)
    # inside: crucible, trip hammers, the great anvil
    F.box(-hw+2,4,vh0+2,hw-2,4,vh1-2,W3);vc=(vh0+vh1)//2;F.cyl(ul,5,7,vh0+7,5.2,'blackstone');F.cyl(ul,6,8,vh0+7,3.8,'lava');F.box(ul-1,8,vh0-1,ul+1,14,vh0+3,'air');F.box(ul,9,vh0+3,ul,13,vh0+3,'lava');F.box(ul-1,13,vh0-1,ul+1,13,vh0+3,W);F.box(ul,14,vh0-1,ul,14,vh0+3,'lava')
    ua=ul+int(sd*bay);F.box(ua-3,5,vc-2,ua+3,5,vc+2,'blackstone');F.box(ua-1,6,vc-1,ua+1,7,vc+1,'iron');F.box(ua-3,8,vc-1,ua+3,9,vc+1,'iron');F.box(ua-5,9,vc,ua-4,9,vc,'iron');F.box(ua-1,10,vc,ua+1,12,vc,'copper');F.put(ua,13,vc,'gold');F.put(ua-2,10,vc,'gold')
    for b in range(1,nb):
        x=-hw+b*bay
        if abs(x-ul)>5 and abs(x-ua)>4: F.box(x,5,vc-6,x,5+hh,vc-6,'log_dark');F.box(x,5,vc+6,x,5+hh,vc+6,'log_dark');F.box(x,12,vc-6,x,12,vc+6,'log_dark');F.box(x,8,vc,x,12,vc,'log_dark');F.box(x-1,6,vc-1,x+1,8,vc+1,'iron');F.box(x-1,5,vc-1,x+1,5,vc+1,'blackstone')
        F.put(x,5+hh-1,vc,'lantern')
    # lava runnels from the hall through the yard, quenching at the sea
    for v_ in range(vh1-3,19): F.box(ul-2,3,v_,ul+2,4,v_,W);F.box(ul,4,v_,ul,4,v_,'lava');F.box(ul-1,5,v_,ul+1,8,v_,'air') if v_<=vh1+1 else 0
    F.box(ul-2,-6,17,ul+2,4,19,W);F.box(ul,-1,20,ul,4,20,'lava');F.sdf(lambda a,y,z:np.hypot((a-ul)/7,(z-22)/6)+y/3-.6+.25*np.sin(a*1.7)+.2*np.sin(z*2.1),'obsidian',ul-10,ul+10,-12,1,14,32);F.put(ul,0,21,'magma');F.box(ul-1,0,20,ul+1,0,22,'magma')
    # --- slipways and the giant hull
    L=r.uniform(50,62);B=r.uniform(9,11.5);D=r.uniform(13,16);us=ul+sd*int(B+8);u2=ul-sd*int(r.integers(11,14));sl=.2
    def slip(uc,w,v0,v1,s0):
        F.sdf(lambda a,y,z:np.maximum(np.abs(a-uc)-w,np.maximum(y-(5-(z-v0)*s0),np.maximum(v0-z,z-v1))),W2,uc-w-1,uc+w+1,-20,8,v0,v1)
        F.sdf(lambda a,y,z:np.maximum(np.abs(np.abs(a-uc)-w+1)-1.1,np.maximum(y-(6.5-(z-v0)*s0),np.maximum(v0-z,z-v1))),W,uc-w-1,uc+w+1,-20,9,v0,v1)
        for z in range(int(v0)+3,int(v1),4): y=int(5-(z-v0)*s0);F.box(uc-w+2,y,z,uc+w-2,y,z,'log')
    slip(us,B+2,0,L+10,sl);slip(u2,6,4,40,.3)
    v0=4;prog=r.uniform(.35,.75);inv=r.random()<.3
    def hull(a,y,z,mode):
        t=(z-v0)/L;t=1-t if inv else t;y=y-(7-(z-v0)*sl);b=B*np.clip(1-np.abs((t-.42)/.62)**2.4,0,1);sheer=D+7*np.abs(t-.45)**2*4;yy=np.clip(y/D,0,1.3);w=b*(yy**.45)*(.85+.15*yy);x=np.abs(a-us);sh=np.maximum(np.abs(x-w+.6)-1.0,np.maximum(np.abs(t-.5)-.52,-y))
        if mode=='rib': return np.maximum(np.maximum(sh-.4,(z%5)-1.0),y-sheer-1.5*np.sin(t*23+np.sign(a-us))*2)
        if mode=='plank': return np.maximum(sh,y-np.where((a-us)*sd<0,.62,1.0)*sheer*np.clip(prog*2.1-t*1.0+.12*np.sin(t*31),.1,1))
        if mode=='plate': return np.maximum(sh,y-.38*D*np.clip(prog*2.3-t*1.1,.0,1)-.8*np.sin(t*40))
        if mode=='keel': return np.maximum(np.maximum(x-1.1,np.abs(y+1)-1.2),np.abs(t-.5)-.54)
        if mode=='beam': return np.maximum(np.maximum(x-w,np.abs(y-.62*D)-.6),np.maximum((z%8)-1.0,np.abs(t-.42)-.44))
        if mode=='stem': return np.maximum(np.maximum(x-1.1,np.abs(np.abs(t-.5)-.53)*L-1.4-np.clip(y,0,30)*.05),np.maximum(-y,y-sheer-5))
    b=(us-B-2,us+B+2,-14,40,v0-4,v0+L+4)
    for md,mt in(('rib','log'),('plank','planks'),('plate','copper'),('keel','log_dark'),('beam','planks'),('stem','log_dark')): F.sdf(lambda a,y,z:hull(a,y,z,md),mt,*b)
    G=Fr(I,*F.P(us,0),0,q);ng=int(r.integers(2,4))
    for k in range(ng): gantry(G,int(v0+L*(.18+.68*k/(ng-1))),int(B+4),int(D+19-(k*L*.12)),hook=int(r.integers(5,12)))
    G2=Fr(I,*F.P(u2,0),0,q);G2.sdf(lambda a,y,z:np.abs(np.hypot(a,(y+1-(28-z)*.1)*1.0)-5.2)-.9+np.maximum(0,(z%4)-1.4)*3+np.maximum(0,np.abs(z-28)-11)*5,'log_dark',-8,8,-10,9,14,44)   # a small sunk hull on the second slip
    near=(np.abs(U)<hw+6)&(V>-36)&(V<2)
    if True: # the sunk end: roof and wall broken away, sea inside
        N=fbm(U/7,V/7,seed+66)[...,None];es=(-sd*U)[...,None];S=I.v;k=((V>vh0-2)[...,None])&(es>hw*.62+np.clip(I.sea+24-I.Y,-4,40)*.35+5*N)&near[...,None]&(I.Y>I.sea+3)&np.isin(S,[m(a) for a in(W,W3,'verdigris','copper','glowstone','lantern','log_dark')]);S[k]=0;k=(es>hw*.55+3*N)&(es<hw-1.5)&((V>vh0+1)&(V<vh1-1))[...,None]&(I.Y>I.sea-7);k&=I.Y<I.sea+5+0*I.Y;k&=((es-hw*.55)*.8>(I.sea+5-I.Y));S[k]=np.where((I.Y<I.sea)*np.ones(S.shape,bool)[k.any() and slice(None)],m('water'),0)[k]
    crest(F,ul,8+hh-9 if hh>14 else 7+hh-6,vh1+1)
    tideline(I,[W],disc(I,*F.P(0,-10),hw+20),y=TL+2);age(I,near,[W,W2],.05,('moss','brick_mossy','gravel') if pal not in('ash','cold') else ('gravel','magma','gravel'),0,12)
    keep=((np.abs(U)>hw+9)|(V<-40))*(e>cr+12)*(ds>4)*(np.hypot(U-sd*(hw+20),V+4)>12)*(V<18)*1.;plant(I,p,.014,keep,max_h=26);reefs(I,(V<10)*1.,.03)
    if pal in('ash','storm'): I.scatter('magma',.02,(e<cr+14)*1.,4)
    lx,lz=F.P(sd*(hw+38),2);D_=Fr(I,*F.P(sd*(hw+36),6),0,q);dx,dz=F.P(1,0)[0]-F.P(0,0)[0],F.P(1,0)[1]-F.P(0,0)[1];sx,sz=F.P(sd*(hw+20),-4)
    k=next((t for t in range(10,40) if I.at(sx+dx*sd*t,sz+dz*sd*t)<1),30);I.dock(sx+dx*sd*(k-2),sz+dz*sd*(k-2),dx*sd,dz*sd,13);I.raft(sx+dx*sd*(k+5)+dz*7,sz+dz*sd*(k+5)+dx*7)
    F.label(sd*(hw+20),-4,'Yard landing');F.label(us,L*.6,'The unfinished hull');F.label(ul,vh0+8,'Crucible + great anvil',30);F.label(vu,vv,'Vent');F.label(-sd*hw*.8,-14,'Drowned bay');F.label(u2,30,'SECRET: sunk hull hold')
    G2.box(-1,-6,24,1,-5,24,'chest')
    I.yaw=yaw_from(F.a+pi/2,-32*sd);I.F=Fr(I,*F.P(0,0),0,q);I.light='sunset';I.pitch=30;I.zoom=1.3;I.look=15;I.sub=f"{p['n']} / {W}, copper";I.cut=dict(cu=vc,depth=5,half=70,zoom=n/76,look=12,light='sunset',front=300);I.cutF=Fr(I,*F.P(ul*.5,vc),0,q);I.cut['cu']=0;return I
# ================================================================ 4 THE DIVER'S WELL
def divers_well(seed=1,pal=None,n=184):
    r=np.random.default_rng(seed*7+4);pal=pal or['temperate','mangrove','pale','lush'][(seed-1)%4];p=PALS[pal];I=Isle(n,128,seed,sea=60);X,Z=I.X,I.Z;I.pal=pal
    W,W2,W3={'temperate':('prismarine_brick','andesite','calcite'),'mangrove':('sandstone','calcite','brick_mossy'),'pale':('brick','andesite','prismarine_brick'),'lush':('quartz','calcite','prismarine_brick')}[pal]
    q=int(r.integers(4));op=q*pi/2+pi/2;c,s=np.cos(op),np.sin(op);wx,wz=wobble(I,8,24);sd=1 if r.random()<.5 else -1
    Rs=int(r.integers(17,22));Hc=r.uniform(17,26);wind=op+pi+sd*r.uniform(.2,.9)
    f=ell(X+wx,Z+wz,0,0,Rs+30,Rs+24,wind);lx,lz=c*16+s*sd*40,s*16-c*sd*40;f=smin(f,ell(X+wx,Z+wz,lx,lz,27,22,r.uniform(0,3)),12);f=smin(f,ell(X+wx,Z+wz,c*34-s*sd*22,s*34+c*sd*22,20,17),8);d=sdist(f)
    R_=np.hypot(X,Z);t=(X*np.cos(wind)+Z*np.sin(wind))/(Rs+28);rim=sm(.05,.95,t+.18*fbm(X/20,Z/20,seed+5));h=profile(I,d,5+(Hc-3)*rim,14-10*rim,out=1.5,shelf=7,rough=2);h=steps(h,5,.65);h=flat(I,h,lx,lz,14,5,8);h=np.where(R_<Rs+13,h*sm(Rs+5,Rs+15,R_)+5*(1-sm(Rs+5,Rs+15,R_)),h)
    # blue eyes: smaller natural sinks full of sea water
    eyes=[]
    for k in range(int(r.integers(2,5))):
        for _ in range(60):
            a=r.uniform(0,6.28);R=r.uniform(Rs+17,Rs+36);x,z=np.cos(a)*R,np.sin(a)*R;g=r.uniform(4,7.5);i,j=int(z+I.nz/2),int(x+I.nx/2)
            if d[i,j]>g+4 and np.hypot(x-lx,z-lz)>g+15 and h[i,j]<12 and abs(-x*s+z*c)>9 and all(np.hypot(x-a_,z-b_)>g+c_+3 for a_,b_,c_ in eyes): eyes.append((x,z,g));break
    for x,z,g in eyes: e=np.hypot(X-x+wx*.35,Z-z+wz*.35);h=np.where(e<g+3,np.where(e<g,-14,np.minimum(h,1+1.3*(e-g))),h)
    I.ground(h);erode(I,d,sm(.2,.7,rim),s=(12,5,12));talus(I,d,rim,40);stacks(I,[(np.cos(wind+a)*(Rs+r.uniform(38,46)),np.sin(wind+a)*(Rs+r.uniform(36,44)),r.uniform(3,5),r.uniform(8,20)) for a in r.uniform(-.7,.7,int(r.integers(1,4)))])
    clothe(I,p);I.flood()
    F=Fr(I,0,0,5,q);Db=int(r.integers(44,51));ng=int(r.integers(4,7));pitch=(Db-12)/ng;wl=int(-Db*r.uniform(.52,.68));tw=1 if r.random()<.5 else -1       # y in frame: 0 = paving, -Db = hall floor
    rs=lambda y:np.where(y>-Db+13,Rs-(Rs-10)*np.clip(-y/(Db-13),0,1)**1.2,9.)
    A=np.arctan2(Z,X);
    F.sdf(lambda u,y,v:np.hypot(u,v)-rs(y)-1.5-1.8*np.sin(np.arctan2(v,u)*3+y/6)*0-2,W2,-Rs-6,Rs+6,-Db+10,-1,-Rs-6,Rs+6);F.sdf(lambda u,y,v:np.hypot(u,v)-rs(y),None,-Rs-4,Rs+4,-Db+8,20,-Rs-4,Rs+4)
    Rh=r.uniform(20,24);hs=(Db-9);F.sdf(lambda u,y,v:np.sqrt(u*u+v*v+(np.maximum(y+hs-4,0)*1.75)**2+(np.minimum(y+hs-4,0)*.3)**2)-Rh-2.5,W2,-28,28,-Db-3,-Db+20,-28,28,True)
    F.sdf(lambda u,y,v:np.maximum(np.sqrt(u*u+v*v+(np.maximum(y+hs-4,0)*1.75)**2)-Rh,-Db-y),None,-28,28,-Db,-Db+20,-28,28);F.sdf(lambda u,y,v:np.hypot(u,v)-9,None,-10,10,-Db+6,-Db+18,-10,10)
    # galleries: ledge, arcade cut back into the rock, rail; a stair round the wall links them
    lev=[-int(round(pitch*(k+1))) for k in range(ng)]
    for i,y0 in enumerate(lev):
        Ro=float(rs(y0));N=int(r.choice([8,10,12,14]))
        F.sdf(lambda u,y,v:np.maximum(np.maximum(np.hypot(u,v)-Ro-6.5,Ro-1-np.hypot(u,v)),np.maximum(y0-y,y-y0-5.2)),None,-Ro-8,Ro+8,y0,y0+6,-Ro-8,Ro+8)
        F.cyl(0,y0-1,y0-1,0,Ro+7,W,hollow=10.2);F.cyl(0,y0-2,y0-2,0,Ro+6,W3 if i%2 else W,hollow=8.6);F.cyl(0,y0-1,y0-1,0,Ro-2.4,'verdigris',hollow=.9)
        F.cyl(0,y0+5,y0+5,0,Ro+2,W,hollow=2.4)
        for k in range(N): a=k/N*2*pi+i*.3;F.box(round((Ro+.6)*np.cos(a)),y0,round((Ro+.6)*np.sin(a)),round((Ro+.6)*np.cos(a)),y0+4,round((Ro+.6)*np.sin(a)),W);F.put(round((Ro+5.5)*np.cos(a+pi/N)),y0+1,round((Ro+5.5)*np.sin(a+pi/N)),'sea_lantern' if k%2 else W2)
    F.sdf(lambda u,y,v:np.maximum(np.abs(np.hypot(u,v)-rs(y)+1.6)-1.9,np.abs((((np.arctan2(v,u)*tw/(2*pi)-y/pitch)+.5)%1-.5)*pitch)-.55),W,-Rs-1,Rs+1,-Db+13,-1,-Rs-1,Rs+1)
    F.sdf(lambda u,y,v:np.maximum(np.abs(np.hypot(u,v)-rs(y)+1.6)-1.9,np.abs((((np.arctan2(v,u)*tw/(2*pi)-(y-2.4)/pitch)+.5)%1-.5)*pitch)-1.7),None,-Rs-1,Rs+1,-Db+13,0,-Rs-1,Rs+1)
    # drowned hall
    F.cyl(0,-Db-1,-Db-1,0,Rh+1,W);nh=int(r.choice([6,8,10]))
    for k in range(nh):
        a=(k+.5)/nh*2*pi;x,z=(Rh-6)*np.cos(a),(Rh-6)*np.sin(a);pillar(F,x,z,-Db,10,1.4,W,'verdigris');F.put(round((Rh-3)*np.cos(a+pi/nh)),-Db+1,round((Rh-3)*np.sin(a+pi/nh)),'sea_lantern')
    for k in range(3): F.cyl(0,-Db+k,-Db+k,0,7-k*1.6,W if k%2==0 else W3)
    F.box(0,-Db+3,0,0,-Db+4,0,'gold');F.cyl(0,-Db+5,-Db+6,0,1.6,'copper');F.put(0,-Db+7,0,'sea_lantern')
    for a in range(4): F.put([2,0,-2,0][a],-Db+3,[0,2,0,-2][a],'gold')
    k=((R_<Rh+3)[...,None])&(I.Y<I.sea+5+wl)&(I.Y>=I.sea+5-Db)&(I.v==0);I.v[k]=m('water')
    nf=int(r.integers(2,4))
    for k in range(nf):
        a=r.uniform(0,6.28);Ro=float(rs(-5));x,z=(Ro+2)*np.cos(a),(Ro+2)*np.sin(a)
        for e in(-.5,.5,1.5):
            for y in range(wl,-5): R=float(rs(-6))-2.2;F.put(R*np.cos(a)-e*np.sin(a),y,R*np.sin(a)+e*np.cos(a),'water') if abs(y)%1==0 else 0
        F.tube([(x*1.25,-4,z*1.25),(x*.9,-5,z*.9)],1.6,'verdigris');F.tube([(x*1.25,-4,z*1.25),(x*.86,-5,z*.86)],.8,'water')
    # secret side passage into the nearest blue eye
    if eyes: x,z,g=eyes[0];a,b=F.L(x,z);y=-13;R=np.hypot(a,b);I.tube([(*F.P(a*(Rs-4)/R,b*(Rs-4)/R)[:1],F.y+y,F.P(a*(Rs-4)/R,b*(Rs-4)/R)[1]),(x,F.y+y-1,z)],1.8,None);I.v[(I.v==0)&(I.Y<I.sea)&(np.hypot(X-x,Z-z)<g+3)[...,None]]=m('water')
    # surface: paving, broken ring colonnade, tripod of ship ribs with the bell
    F.cyl(0,-1,-1,0,Rs+7,W,hollow=7.5);F.cyl(0,0,3,0,Rs+7,'air',hollow=7);F.cyl(0,0,0,0,Rs+1.4,W2,hollow=1.4);N=int(r.choice([12,14,16,18]));ru=r.uniform(.15,.5);ok=[]
    for k in range(N):
        a=(k+.5)/N*2*pi
        if abs(np.angle(np.exp(1j*(a-pi/2))))<.32: ok.append(0);F.box(round((Rs+1)*np.cos(a))-1,0,round((Rs+1)*np.sin(a))-1,round((Rs+1)*np.cos(a))+1,0,round((Rs+1)*np.sin(a))+1,W);continue
        kp=1 if r.random()>ru else r.uniform(.3,.7);ok.append(kp==1);pillar(F,(Rs+5)*np.cos(a),(Rs+5)*np.sin(a),0,9,1.1,W,'verdigris',kp)
    for k in range(N):
        if ok[k] and ok[(k+1)%N]:
            a0,a1=(k+.5)/N*2*pi,(k+1.5)/N*2*pi;F.sdf(lambda u,y,v:np.maximum(np.maximum(np.abs(np.hypot(u,v)-Rs-5)-1.4,np.abs(y-9.9)-1),(lambda da:np.abs(da)-pi/N-.03)(np.angle(np.exp(1j*(np.arctan2(v,u)-(a0+a1)/2))))),W,-Rs-7,Rs+7,8,12,-Rs-7,Rs+7)
    nr=int(r.integers(3,6));Ht=r.uniform(38,48);cx=r.uniform(-2,2);o0=r.uniform(0,2);bk=int(r.integers(nr)) if r.random()<.6 else -1
    for k in range(nr):
        a=pi/2+(k+.5)/nr*2*pi;Rt=Rs+10;P_=[(Rt*np.cos(a)*np.cos(t*pi/2)**.75*(1+.12*np.sin(t*pi)),Ht*np.sin(t*pi/2)**.9,Rt*np.sin(a)*np.cos(t*pi/2)**.75*(1+.12*np.sin(t*pi))) for t in np.linspace(0,1 if k!=bk else .55,16)];F.tube(P_,np.linspace(2.5,1.3,16),'log_dark' if pal!='lush' else W);F.tube([(x*1.03,y+1.4,z*1.03) for x,y,z in P_],np.linspace(1.2,.7,16),'verdigris');F.cyl(Rt*np.cos(a),-6,2,Rt*np.sin(a),4,W2);F.cyl(Rt*np.cos(a),3,3,Rt*np.sin(a),3.4,'verdigris')
    F.ball(0,Ht,0,3.4,'verdigris',2.4);F.box(0,Ht+2,0,0,Ht+8,0,'gold')
    for k in range(4): horn(F,[1,0,-1,0][k]*2,Ht+1,[0,1,0,-1][k]*2,[1,0,-1,0][k],[0,1,0,-1][k],4,5,1)
    yb=r.uniform(9,16);F.box(0,yb+9,0,0,Ht-1,0,'iron');F.cyl(0,yb,yb+5,0,4.6,'copper',3.8,hollow=1.4);F.ball(0,yb+6,0,3.9,'copper',3.6);F.cyl(0,yb-1,yb-1,0,5.3,'verdigris',hollow=2);F.cyl(0,yb+3,yb+3,0,4.9,'gold',hollow=1.2);F.cyl(0,yb+1,yb+2,0,1.2,'sea_lantern')
    for a in range(4): F.cyl([4,0,-4,0][a],yb+5,yb+6,[0,4,0,-4][a],1.2,'sea_lantern')
    moongate(F,0,Rs+12,0,4.4,1,W,fl=1);k=next((t for t in range(Rs+14,95) if F.at(0,t)<-4),70);pts=[F.P(0,Rs+13),F.P(2*sd,(Rs+k)/2),F.P(0,k-2)];I.path(pts,4)
    I.dock(*F.P(0,k-2),round(c),round(s),16);I.raft(*F.P(7*sd,k+13));mp=[F.P(sd*3,Rs+16),(lx*.8+c*8,lz*.8+s*8),(lx,lz)];I.path(mp,3)
    near=disc(I,0,0,Rs+16);tideline(I,[W],near,y=F.y+TL-1);age(I,near,[W,W2],.07,('moss','vine','moss'),F.y-Db*.4,F.y+12)
    ds=np.minimum(seg(X,Z,pts)[0],seg(X,Z,mp)[0]);keep=(R_>Rs+15)*(ds>4)*(np.hypot(X-lx,Z-lz)>12)*1.
    for x,z,g in eyes: keep=keep*(np.hypot(X-x,Z-z)>g+4)
    plant(I,p,.042,keep);reefs(I,1.,.05);G=Fr(I,0,0)
    for x,z in(pts[1],mp[1]): lamp(G,x+3,z,-1,0,4)
    F.label(0,k,'Landing pier');I.label(lx,lz,'Pasture (flat ground)');F.label(0,Rs+12,'Moon gate + ring');F.label(0,0,"Diver's bell over the shaft",Ht)
    if eyes: I.label(eyes[0][0],eyes[0][1],'SECRET: blue eye tunnel')
    F.label(-Rs*.7,-6,'Galleries going down',0)
    I.yaw=yaw_from(op,26*sd);I.F=F;I.pitch=30;I.zoom=1.32;I.look=12;I.sub=f"{p['n']} / {W}, {'dark timber' if pal!='lush' else 'stone ribs'}, copper bell";I.cut=dict(depth=-Db-1,half=Rh+4,zoom=n/112,look=-Db*.42,front=9);I.cutp=43;return I
# ================================================================ 5 THE CAUSEWAY
def causeway(seed=1,pal=None,n=236):
    r=np.random.default_rng(seed*7+5);pal=pal or['lush','cherry','taiga','desert'][(seed-1)%4];p=PALS[pal];I=Isle(n,122,seed,sea=22);X,Z=I.X,I.Z;I.pal=pal
    W,W2,W3={'lush':('sandstone','calcite','prismarine_brick'),'cherry':('quartz','calcite','prismarine_brick'),'taiga':('brick','andesite','brick_deep'),'desert':('terracotta_white','sandstone','terracotta')}[pal]
    q=int(r.integers(4));dr=q*pi/2+pi/4*(1 if r.random()<.5 else -1)+r.uniform(-.2,.2);c,s=np.cos(dr),np.sin(dr);wx,wz=wobble(I,7,22);L=r.uniform(80,90)
    P=lambda t,o:(c*t-s*o,s*t+c*o);U=X*c+Z*s;V=-X*s+Z*c;bend=r.uniform(18,34)*(1 if r.random()<.5 else -1);S2=r.random()<.45;q=int(np.round((dr+pi/2)/(pi/2)))%4 # shrine faces back down the causeway
    line=lambda t:bend*(np.sin(pi*t) if not S2 else .75*np.sin(2*pi*t));ax,az=P(-L,line(0));bx,bz=P(L*.80,line(1))
    f=ell(X+wx,Z+wz,ax,az,r.uniform(27,31),r.uniform(23,27),dr+r.uniform(-.5,.5));ex,ez=P(-L+14,-np.sign(bend)*26);f=smin(f,ell(X+wx,Z+wz,ex,ez,15,11,r.uniform(0,3)),9)
    Rm=r.uniform(25,30);Hm=r.uniform(26,38);g=ell(X+wx,Z+wz,bx,bz,Rm,Rm*r.uniform(.82,1.),dr);g=smin(g,ell(X+wx,Z+wz,*P(L*.8+4,line(1)-np.sign(bend)*26),13,10,dr),8)
    d=sdist(f);dm=sdist(g);h=profile(I,d,6+0*d,13);h=flat(I,h,ax,az,14,5,8);tl=np.clip((U-L*.8)/Rm,-1,1);hm=profile(I,dm,Hm*(.93+.1*tl)+2.5*fbm(X/14,Z/14,seed+3),3.5+4*np.clip(fbm(X/18,Z/18,seed+4),0,1),out=1.1,shelf=2,rough=2.5);hm=steps(hm,8,.55);low=sm(9,20,np.hypot(X-P(L*.8+4,line(1)-np.sign(bend)*26)[0],Z-P(L*.8+4,line(1)-np.sign(bend)*26)[1]));hm=np.where(dm>0,hm*low+(4+(hm-4)*.18)*(1-low),hm)
    hm=flat(I,hm,bx,bz,13,int(Hm),5,);h=np.maximum(h,hm)
    # natural stacks the builders used as footings
    nt=int(r.integers(6,9));ts=[(k+1)/(nt+1) for k in range(nt)];foot=[]
    A=np.array([ax,az]);t0,t1=-L+24,L*.8-Rm-5
    pos=[P(t0+(t1-t0)*k/(nt-1),line(.12+.80*k/(nt-1))+r.uniform(-3,3)) for k in range(nt)]
    for x,z in pos: h=np.maximum(h,-3.5-.62*np.maximum(np.hypot(X-x,Z-z)-4,0)+1.5*fbm(X/7,Z/7,seed+15))
    h=np.maximum(h,2-I.sea);I.ground(h);erode(I,dm,(dm>-3)*1.*low,s=(12,6,12));talus(I,dm,(dm>-9)*low,45)
    rocks=[k for k in range(1,nt-1) if r.random()<.42];stacks(I,[(*pos[k],r.uniform(6,8),4+(Hm-9)*(k/(nt-1))**1.1) for k in rocks]);stacks(I,[(*P(r.uniform(-20,L*.9),np.sign(bend)*-r.uniform(30,52)),r.uniform(3,6),r.uniform(6,24)) for _ in range(int(r.integers(2,5)))])
    # sea arch through the shrine mesa
    ap=r.uniform(6,8);oa=r.uniform(-4,4);v_=V-line(1)*1.;I.sdf(lambda x,y,z:np.hypot((x-bx)*c+(z-bz)*s-Rm*.35-oa,(y)*.62)-ap-1.5*np.sin((-(x-bx)*s+(z-bz)*c)/8),None,bx-50,bx+50,-7,16,bz-50,bz+50)
    clothe(I,p);I.flood()
    # --- broken stepping towers: height climbs to the shrine; every other one is easier; arches survive between some
    tops=[];G=Fr(I,0,0)
    for k,(x,z) in enumerate(pos):
        t=k/(nt-1);T=int(5+(Hm-4)*t**.9+r.uniform(-2.5,2.5));R=r.uniform(3.6,5.2);tops.append((x,z,T,R));B=I.at(x,z);kind=int(r.integers(3)) if 0<k<nt-1 else 0;B=min(B,T-3)
        if k in rocks: T=max(T,B+4);tops[-1]=(x,z,T,R)
        F=Fr(I,x,z,0,int(r.integers(4)));lnx,lnz=r.uniform(-.09,.09,2)*(k not in(0,nt-1));f=lambda u,y,v:np.maximum(np.hypot(u-lnx*(y-B),v-lnz*(y-B))*np.where(kind==1,np.maximum(np.abs(np.cos(np.arctan2(v,u))),np.abs(np.sin(np.arctan2(v,u)))),1)-(R+2.0*np.minimum(np.exp(-(y-min(B,0)-1)/3.),1.4)+.9*(np.abs(y-T+1)<1)),y-T)
        F.sdf(f,W,-14,14,-I.sea+1,T,-14,14);F.sdf(lambda u,y,v:np.maximum(f(u,y,v)-.4,np.abs((y-T)%8-4)-.9),W3 if k%2 else W2,-14,14,max(B,1),T-2,-14,14)
        ox,oz=lnx*(T-B),lnz*(T-B);tops[-1]=(x+ox if F.q==0 else F.P(ox,oz)[0],z+oz if F.q==0 else F.P(ox,oz)[1],T,R)
        H_=Fr(I,tops[-1][0],tops[-1][1],T,int(r.integers(4)));easy=k%2==0
        if r.random()<.62 or k==0:      # arched gate stump left on top: something to hook
            hh=int(r.integers(6,10));H_.box(-3,0,0,-2,hh,1,W);H_.box(2,0,0,3,hh if r.random()<.6 else hh-3,1,W);H_.box(-4,hh+1,0,3 if r.random()<.6 else -1,hh+2,1,W2);H_.put(-4,hh+3,0,'verdigris');horn(H_,-3,hh+2,.5,-1,0,4,4,.9);H_.put(-2,hh,1,'sea_lantern')
        else: H_.box(0,0,0,0,7,0,'verdigris');H_.tube([(0,7,0),(3,8.6,0),(4.4,7,0),(3.6,5.2,0)],.6,'copper');H_.put(1,7,0,'gold')
        N=fbm(X/2.3,Z/2.3,seed+k)[...,None];kk=(N>.18)&disc(I,tops[-1][0],tops[-1][1],R+2)[...,None]&(I.Y>=I.sea+T-3)&(I.Y<I.sea+T)&(np.hypot(X-tops[-1][0],Z-tops[-1][1])>R*.72)[...,None]&np.isin(I.v,[m(a) for a in(W,W2,W3)]);I.v[kk]=0
        if r.random()<.35 and k not in(0,nt-1): a=r.uniform(0,6.28);zz=I.at(x+np.cos(a)*11,z+np.sin(a)*11);I.tube([(x+np.cos(a)*(R+5),zz+2,z+np.sin(a)*(R+5)),(x+np.cos(a)*(R+14),zz+1.5,z+np.sin(a)*(R+14))],R*.62,W)
    arch=0
    for k in range(nt-1):
        (x0,z0,T0,R0),(x1,z1,T1,R1)=tops[k],tops[k+1];D=np.hypot(x1-x0,z1-z0);e=((x1-x0)/D,(z1-z0)/D);whole=r.random()<.30 and arch<3;arch+=whole
        def fa(x,y,z):
            t=(x-x0)*e[0]+(z-z0)*e[1];w=np.abs(-(x-x0)*e[1]+(z-z0)*e[0]);u=t/D;yt=T0+(T1-T0)*u;ys=np.minimum(T0,T1)-1-.36*D+(.36*D+(yt-min(T0,T1)))*np.sqrt(np.clip(1-(2*u-1)**2,0,1))-1.6;br=np.where(whole,9,np.minimum(np.abs(u-.5)*D-(.5*D-R0-3.2-1.6*np.sin(y*1.1+k)),9));return np.maximum(np.maximum(w-1.9,np.maximum(y-yt,ys-y)),np.maximum(np.where(whole,-1,-br),np.abs(u-.5)-.5))
        lo=min(T0,T1)-.4*D-3;I.sdf(fa,W,min(x0,x1)-4,max(x0,x1)+4,lo,max(T0,T1)+1,min(z0,z1)-4,max(z0,z1)+4)
        if whole: lampk=.5;G.put(x0+e[0]*D*.5-e[1]*2-G.x,int((T0+T1)/2),z0+e[1]*D*.5+e[0]*2-G.z,'sea_lantern')
        if whole and k: M_=Fr(I,x0+e[0]*D*.5,z0+e[1]*D*.5,int((T0+T1)/2))
    # start stair on the landing isle, two hooks to practise on
    x,z,T0,R0=tops[0];ux,uz=x-ax,z-az;D=np.hypot(ux,uz);e=(ux/D,uz/D)
    for t in np.arange(8,D-R0+2,.5):
        y=int(1+I.at(ax+e[0]*8,az+e[1]*8)+(T0-I.at(ax+e[0]*8,az+e[1]*8))*(t-8)/(D-R0-6));y=min(y,T0)
        for w in np.arange(-2,2.5,.5): I.box(ax+e[0]*t-e[1]*w,-5,az+e[1]*t+e[0]*w,ax+e[0]*t-e[1]*w,y-1,az+e[1]*t+e[0]*w,W if int(t)%4 else W3,over=False)
    # --- gate shrine
    F=Fr(I,bx,bz,int(Hm),q);F.cyl(0,-8,-1,0,14.5,W2,over=False);F.cyl(0,0,0,0,13,W);F.cyl(0,1,1,0,11,W2);F.cyl(0,2,2,0,9,W);rg=float(r.uniform(8.5,11.5));moongate(F,0,0,3,rg,2,W,fl=0)
    F.box(-4,1,8,4,1,15,W);F.box(-3,2,6,3,2,11,W);F.cyl(0,3,3,-5,2.6,W2);F.box(-1,4,-5,1,4,-5,'gold');F.put(0,5,-5,'copper');F.tube([(0,3+2*rg+3,0),(0,3+2*rg+7,0)],.7,'gold');crest(F,0,3+2*rg-9 if 0 else 0,0) if 0 else None
    nc=int(r.integers(2,5))*2
    for k in range(nc):
        a=-pi/2+(k-(nc-1)/2)*(2.6/nc);kp=1 if r.random()<.6 else r.uniform(.4,.8);pillar(F,11.4*np.cos(a),11.4*np.sin(a),1,11,1.1,W,'verdigris',kp)
    for s_ in(-1,1): F.box(s_*8,1,9,s_*8,2,9,W3);F.put(s_*8,3,9,'sea_lantern');F.cyl(s_*(rg+5),0,5,4,1.6,W);F.cyl(s_*(rg+5),6,6,4,2.2,'verdigris');F.put(s_*(rg+5),7,4,'sea_lantern')
    xx,zz=P(L*.8+4,line(1)-np.sign(bend)*26);a=np.arctan2(bz-zz,bx-xx)
    for s_ in(-1,1): qx,qz=P(L*.8-Rm*.35,line(1)+s_*Rm*.55);cascade(I,qx,qz,dr+pi+s_*.35,34,int(r.integers(2,4)),wob=1.)
    near=np.zeros(X.shape,bool)
    for x,z,T,R in tops: near|=disc(I,x,z,R+4)
    tideline(I,[W,W2,W3],near,y=TL-2);age(I,near,[W,W2],.10,('moss','vine','moss') if pal!='desert' else ('sandstone','sand','calcite'),0,40);age(I,disc(I,bx,bz,15),[W,W2],.06,('moss','moss','vine') if pal!='desert' else ('sandstone','sand','calcite'),Hm,Hm+8)
    sg=seg(X,Z,[(ax,az),(tops[0][0],tops[0][1])])[0];keep=(sg>4)*(np.hypot(X-bx,Z-bz)>19)*(np.hypot(X-ax,Z-az)>11)*(~near)*1.;plant(I,p,.04,keep,max_h=60);reefs(I,1.,.05)
    sx,sz=ax-c*20,az-s*20;fr=Fr(I,0,0);k=next((t for t in range(10,50) if I.at(ax-c*t,az-s*t)<1),30);cs=[(1,0),(0,1),(-1,0),(0,-1)];di=max(cs,key=lambda w:-(w[0]*c+w[1]*s));k2=next((t for t in range(6,60) if I.at(ax+di[0]*t,az+di[1]*t)<1),30)
    I.dock(ax+di[0]*(k2-2),az+di[1]*(k2-2),*di,14);I.raft(ax+di[0]*(k2+6)+di[1]*7,az+di[1]*(k2+6)+di[0]*7);mid=tops[nt//2]
    I.label(ax,az,'Landing isle');I.label(tops[0][0],tops[0][1],'First hook tower');I.label(mid[0],mid[1],'Falling-behind-the-tide gaps' if 0 else 'Broken spans: grapple or jump');I.label(tops[-1][0],tops[-1][1],'Last leap');I.label(bx,bz,'Gate shrine',int(Hm)+20);I.label(*P(L*.8+4,line(1)-np.sign(bend)*26),'Back ledge (way down)');I.label(*P(L*.8+Rm*.35+ap,line(1)),'SECRET: sea-arch grotto under it',2)
    I.put(*[(lambda w:(w[0]))(P(L*.8+Rm*.35+ap,line(1)))][0:1],1,P(L*.8+Rm*.35+ap,line(1))[1],'chest')
    I.yaw=yaw_from(F.a+pi/2-np.sign((dr-F.a-pi/2)%(2*pi)-pi+pi if 0 else np.angle(np.exp(1j*(dr+pi-F.a-pi/2))))*.45);I.F=F;I.light='sunset';I.pitch=27;I.zoom=1.36;I.look=18;I.sub=f"{p['n']} / {W}, verdigris";I.cut=dict(depth=999,zoom=n/84,look=2,light='sunset');return I
# ================================================================ 6 REEF VAULT
def coral_tree(I,x,y,z,s,mat,r):
    for k in range(int(r.integers(4,8))):
        a=r.uniform(0,6.28);p=[(x,y-1,z)]
        for j in range(4): a+=r.uniform(-.6,.6);b=p[-1];p.append((b[0]+np.cos(a)*s*.22*(1.3-.2*j),b[1]+s*.27,b[2]+np.sin(a)*s*.22*(1.3-.2*j)))
        I.tube(p,[s*.13+.35,s*.11+.3,s*.08+.3,.6,.5],mat)
        I.ball(*p[-1],.7+s*.06,mat)
def reef_vault(seed=1,pal=None,n=208):
    r=np.random.default_rng(seed*7+6);pal=pal or['lush','mangrove','desert','cherry'][(seed-1)%4];p=PALS[pal];I=Isle(n,92,seed,sea=20);X,Z=I.X,I.Z;I.pal=pal
    cor={'lush':['coral_pink','coral_yellow','coral_blue'],'mangrove':['coral_yellow','coral_red','coral_pink'],'desert':['coral_blue','coral_pink','coral_blue'],'cherry':['coral_red','coral_pink','coral_yellow']}[pal];W,W2,W3=('quartz','sandstone','prismarine_brick') if pal!='mangrove' else('sandstone','calcite','brick_mossy')
    q=int(r.integers(4));F=Fr(I,0,0,0,q);U,V=F.L(X,Z);op=F.a+pi/2;sd=1 if r.random()<.5 else -1;wx,wz=wobble(I,8,24);F=Fr(I,*F.P(0,-6),0,q)
    # a drowned lagoon: one real island behind, broken sand cays round the rest
    R0=r.uniform(58,66);A=np.arctan2(V+wz,U+wx);RR=np.hypot((U+wx)/r.uniform(1.0,1.14),V+wz);mainA=-pi/2+sd*r.uniform(.25,.8);da=lambda a:np.angle(np.exp(1j*(A-a)))
    f=np.full(X.shape,60.);ma=(R0*np.cos(mainA),R0*np.sin(mainA));f=smin(f,ell(U+wx,V+wz,ma[0]*.93,ma[1]*.93,38,24,mainA+pi/2),8);cays=[]
    for k in range(int(r.integers(3,6))):
        a=mainA+sd*(-1)**k*(1.25+.55*(k//2)+r.uniform(-.1,.2));l=r.uniform(12,21)*(1-.12*k);u,v=R0*np.cos(a),R0*np.sin(a)
        if abs(np.angle(np.exp(1j*(a-pi/2))))<.42:continue
        cays.append((u,v,l));f=smin(f,ell(U+wx,V+wz,u,v,l,r.uniform(5,9),a+pi/2+r.uniform(-.2,.2)),7)
    d=sdist(f);hill=ell(U+wx,V+wz,ma[0]*1.1,ma[1]*1.1,26,15,mainA+pi/2);Hh=r.uniform(11,18)
    h=profile(I,d,3.5+Hh*sm(4,-13,hill),12,out=1.,shelf=4);h=steps(h,5,.5,4);rim=np.abs(RR-R0)-7-3*fbm(X/12,Z/12,seed+4);reef=-2.2-1.0*np.maximum(rim,0)+1.6*fbm(X/8,Z/8,seed+5);lag=-5.5-3.*sm(R0-8,R0-26,RR)+1.2*fbm(X/11,Z/11,seed+6);pas=np.abs(da(pi/2+sd*.12))*RR-9;h=np.where(d<=0,np.maximum(h,np.where(RR<R0,np.maximum(lag,np.where(pas>0,reef,-9)),np.where(pas>0,reef,-9-np.maximum(RR-R0,0)))),h);h=np.maximum(h,2-I.sea)
    h=flat(I,h,*Fr(I,0,0,0,q).P(ma[0]*.9,ma[1]*.9),14,4,6);I.ground(h);clothe(I,p,beach_h=3);I.flood()
    O=Fr(I,0,0,0,q)
    # --- vault: a giant clam built of tidal stone, hinge at the back, mouth to the pass
    R=r.uniform(29,35);Nr=int(r.choice([9,11,13]));opn=r.uniform(1.62,1.85);sp=r.uniform(1.18,1.36);hv=-R*.34;bl=r.uniform(.30,.40);ruin=r.uniform(.2,.7)
    def fan(u,v): du,dv=u,v-hv;ph=np.arctan2(du,dv);rho=np.hypot(du,dv);return ph,rho,R*(1.02-.10*(ph/sp)**2)*(1+.045*np.cos(ph/sp*pi*Nr*1.0))
    def valve(sg,t):
        def g(u,y,v):
            # upper valve rises along v; use distance along ground projected by the opening angle
            c_,s_=(np.cos(opn),np.sin(opn)) if sg>0 else (1,0);w=(v-hv)*c_+(y-1)*s_*1.0 if sg>0 else v-hv;hgt=-(v-hv)*s_+(y-1)*c_ if sg>0 else -(y-2.5);ph=np.arctan2(u,w);rho=np.hypot(u,w);Rm=R*(1.02-.12*(ph/sp)**2)*(1+.05*np.cos(ph/sp*pi*Nr));x=np.clip(rho/Rm,0,1)
            dome=R*(bl*.8 if sg>0 else .16)*np.sin(pi*np.clip(x,0,1)**.8)**.8*(1-.35*(ph/sp)**2)+(1.25*np.cos(ph/sp*pi*Nr) if sg>0 else .5)*np.clip(x*2,0,1);return np.maximum(np.maximum(np.abs(hgt-dome)-t,rho-Rm),np.abs(ph)-sp),x,ph
        return g
    up=valve(1,1.5);lo=valve(-1,1.5);b=(-R-4,R+4,-14,R+16,hv-R*.75,R+10)
    F.sdf(lambda u,y,v:np.maximum(np.maximum(np.hypot(u,(v-hv-R*.42)*1.05)-R*.80,y-1),-y-16),W2,-R-3,R+3,-17,1,hv-4,R+10)
    F.sdf(lambda u,y,v:lo(u,y,v)[0],W2,*b)
    F.sdf(lambda u,y,v:up(u,y,v)[0],W,*b)
    def rb(u,y,v,o,w): g,x,ph=up(u,y,v);return np.maximum(g-.25,np.abs((ph/sp*Nr/2+o)%1-.5)-w*(1.25-.5*x))
    F.sdf(lambda u,y,v:rb(u,y,v,0,.115),cor[0],*b)
    for e,w,mt in((.50,.030,W3),(.74,.030,W3),(.95,.05,'verdigris')): F.sdf(lambda u,y,v:np.maximum(up(u,y,v)[0]-.3,np.abs(up(u,y,v)[1]-e)-w),mt,*b)
    N=fbm(X/7,Z/7,seed+77)[...,None]+.3*fbm((X+Z)/5,(I.X-Z)/5,seed+78)[...,None];k=(N>.98-ruin*.62)&(I.Y>I.sea+10+8*(1-ruin))&disc(I,F.x,F.z,R+20)[...,None]&np.isin(I.v,[m(a) for a in(W,W3,cor[0],'verdigris')]);I.v[k]=0
    # floor, ribs of columns holding the lip, round strongroom with the pearl
    F.sdf(lambda u,y,v:np.maximum(np.hypot(u,(v-hv-R*.45)*1.0)-R*.66,np.abs(y-1.5)-.6),W2,-R,R,1,2,hv,R+8)
    zc=hv+R*.47;rv=r.uniform(6.5,8.2);F.cyl(0,-13,-1,zc,rv+2.2,W3);F.cyl(0,-12,1,zc,rv,'air');
    for k in range(3): F.cyl(0,-12+k*4,-12+k*4,zc,rv,W,hollow=1.6)
    F.cyl(0,1,3,zc,rv+1.5,W,hollow=1.6)
    kk=disc(I,*F.P(0,zc),rv)[...,None]&(I.Y<I.sea-7)&(I.Y>I.sea-13)&(I.v==0);I.v[kk]=m('water');F.cyl(0,-12,-7,zc,2.4,W);F.cyl(0,-6,-6,zc,3,'gold');F.ball(0,-3,zc,2.3,'sea_lantern')
    for k in range(6): a=k/6*2*pi;F.box(round((rv-1)*np.cos(a)),-11,zc+(rv-1)*np.sin(a),round((rv-1)*np.cos(a)),-10,zc+(rv-1)*np.sin(a),'sea_lantern')
    F.sdf(lambda u,y,v:np.maximum(np.abs(np.hypot(u,v-zc)-rv+1)-1.1,np.abs(((np.arctan2(v-zc,u)/(2*pi)-y/12.+.5)%1)-.5)*12-.6),W2,-rv-1,rv+1,-11,2,zc-rv-1,zc+rv+1)
    nc=int(r.integers(2,4))*2
    for k in range(nc):
        a=((k+.5)/nc-.5)*2*sp*.98;u,v=R*.56*np.sin(a),hv+R*.12+R*.60*np.cos(a);hh=9;pillar(F,u,v,2,hh,1.3,W,'verdigris',1 if r.random()>.3*ruin else .5);F.put(u,3,v+3,'sea_lantern')
    F.cyl(0,3,3,zc,rv+.4,'verdigris');F.cyl(0,3,3,zc,3.6,'gold',hollow=1);F.cyl(0,4,4,zc,2.6,W);F.ball(0,7,zc,3,'sea_lantern')
    for k in range(4): F.tube([(3.4*np.cos(k*pi/2+.78),3,zc+3.4*np.sin(k*pi/2+.78)),(3.6*np.cos(k*pi/2+.78),7,zc+3.6*np.sin(k*pi/2+.78))],.6,'gold')
    F.cyl(0,-4,5,hv,4.4,W2);F.cyl(0,6,6,hv,5,'verdigris');F.ball(0,7,hv,3.4,'verdigris',3)
    for s_ in(-1,1): F.tube([(s_*2,4,hv),(s_*11,4,hv+3)],[3.6,2.2],W2);horn(F,s_*10,4,hv+3,s_,-.3,6,9,1.6)
    crest(F,0,-0+3,hv+R*.18) if 0 else None
    # fishing terraces fan out of the mouth, each a step lower, with rod-perches
    nt=int(r.integers(4,7));vm=hv+R*.98
    for k in range(nt):
        w=R*(.62-.055*k)*(1+.2*np.sin(k*2.1+seed));v0=vm+k*4-5;y=1-(k+1)//2 if k<4 else -1-(k-4)//2;o=sd*2.2*np.sin(k*1.3);F.sdf(lambda u,yy,v:np.maximum(np.maximum(np.abs(u-o)-w+.016*(v-v0)**2,np.abs(v-v0-2)-2.6),np.maximum(yy-y-1,-15-yy)),W2 if k%2 else W3,-R-4,R+4,-15,y+1,v0-4,v0+8)
        for s_ in(-1,1):
            if r.random()<.75: u=o+s_*(w-2);F.box(u,y+1,v0+2,u,y+2,v0+2,W3);F.put(u,y+3,v0+2,'sea_lantern');F.tube([(u+s_,y+1,v0+2),(u+s_*7,y+2,v0+4)],.6,'planks')
    y=0;[F.box(u,-9,vm+nt*4-4,u,2,vm+nt*4-4,'verdigris') for u in(-4,4)]
    # coral takes it back: on the shell, round the plinth, along the reef
    shell=np.argwhere(disc(I,F.x,F.z,R+4)&(I.floor()-I.sea>4)&(I.floor()-I.sea<18));
    for i,j in shell[r.integers(len(shell),size=int(4+12*ruin))]:
        x,z=X[0,j],Z[i,0];coral_tree(I,x,I.at(x,z),z,r.uniform(2.2,5.5),cor[r.integers(3)],r)
    for k in range(int(r.integers(9,15))):
        a=r.uniform(0,6.28);R1=r.uniform(R*.95,R+11);u,v=R1*np.cos(a),R1*np.sin(a)
        if v>-R*.35 and abs(u)<R*.9 or v>R*.5:continue
        x,z=F.P(u,v);coral_tree(I,x,I.at(x,z),z,r.uniform(7,13),cor[r.integers(3)],r)
    for k in range(int(r.integers(12,20))):
        a=r.uniform(0,6.28);R1=R0+r.uniform(-7,7);x,z=O.P(R1*np.cos(a),R1*np.sin(a))
        if -6<I.at(x,z)<0 and abs(np.angle(np.exp(1j*(a-pi/2))))>.35: coral_tree(I,x,I.at(x,z),z,r.uniform(5,11),cor[r.integers(3)],r)
    k=(I.v==0)&(I.Y<I.sea)&(~disc(I,*F.P(0,zc),rv+1.5))[...,None]&(np.hypot(X-F.x,Z-F.z)>rv+4)[...,None];I.v[k]=m('water')
    age(I,disc(I,F.x,F.z,R+10),[W,W2],.05+.08*ruin,(cor[0],'moss',cor[1],'moss'),-3,30);tideline(I,[W,W2],disc(I,F.x,F.z,R+3),y=TL-1)
    mx,mz=O.P(ma[0]*.9,ma[1]*.9);keep=(np.hypot(X-mx,Z-mz)>11)*(np.hypot(X-F.x,Z-F.z)>R+8)*1.;plant(I,p,.045,keep);reefs(I,sm(R0+16,R0+4,np.hypot(X,Z))*(np.hypot(X-F.x,Z-F.z)>R+2),.14)
    a=np.arctan2(mz-F.z,mx-F.x);L_=Fr(I,0,0,0,0);D=np.hypot(mx-F.x,mz-F.z);hop=[]
    for t in np.arange(R*.8,D-14,5.5): x,z=F.x+np.cos(a)*t+2*np.sin(t),F.z+np.sin(a)*t+2*np.cos(t);I.cyl(x,-12,0,z,2.2,W2);hop.append((x,z))
    lamp(L_,mx,mz,1,0,5);x,z=O.P(sd*3,R0+6);I.raft(*O.P(sd*8,R0-14))
    O.label(sd*.12*-R0,R0,'Pass (sail in)');I.label(mx,mz,'Palm isle landing' if p['shore']=='palm' else 'Wooded isle landing')
    if hop: I.label(*hop[len(hop)//2],'Stepping stones')
    F.label(0,vm+nt*2,'Fishing terraces');F.label(0,zc,'Strongroom under the pearl',8);F.label(0,hv,'Hinge')
    x,z=F.P(-sd*(rv+5),zc);I.box(x-1,-9,z-1,x+1,-6,z+1,'air');I.put(x,-9,z,'chest');I.label(*F.P(-sd*(R*.75),zc-3),'SECRET: brine closet, mine in',3)
    I.yaw=yaw_from(op,-30*sd);I.F=Fr(I,*F.P(0,zc),0,q);I.pitch=29;I.zoom=1.32;I.look=5;I.sub=f"{p['n']} / {W}, {cor[0].replace('_',' ')}";I.cut=dict(depth=-13,half=R+4,zoom=n/76,look=6,front=16);return I
# ================================================================ 7 BROADSIDE BASTION
def cannon(F,u,y,v,a,l=5): F.tube([(u-np.cos(a),y+.5,v-np.sin(a)),(u+np.cos(a)*l,y+.7,v+np.sin(a)*l)],.95,'blackstone');F.tube([(u+np.cos(a)*(l-.6),y+.7,v+np.sin(a)*(l-.6)),(u+np.cos(a)*l,y+.7,v+np.sin(a)*l)],1.25,'copper')
def broadside_bastion(seed=1,pal=None,n=224):
    r=np.random.default_rng(seed*7+7);pal=pal or['temperate','autumn','savanna','cold'][(seed-1)%4];p=PALS[pal];I=Isle(n,104,seed,sea=22);X,Z=I.X,I.Z;I.pal=pal
    W,W2,W3={'temperate':('brick','andesite','brick_deep'),'autumn':('sandstone','andesite','brick'),'savanna':('terracotta','terracotta_orange','sandstone'),'cold':('brick_deep','deepslate','brick')}[pal];ban={'temperate':'wool_blue','autumn':'wool_red','savanna':'wool_white','cold':'wool_red'}[pal]
    q=int(r.integers(4));F0=Fr(I,0,0,0,q);U,V=F0.L(X,Z);sd=1 if r.random()<.5 else -1;wx,wz=wobble(I,8,25);py=int(r.integers(8,12));fv=-16
    npt=int(r.choice([4,5,5,6]));R=r.uniform(29,33);tip=R*r.uniform(1.34,1.5);a0=-pi/2+pi/npt*(1 if npt%2==0 else 0) if 0 else pi/2+pi/npt   # a curtain wall with the gate faces the harbour
    f=ell(U+wx,V+wz,0,fv,tip+13,tip+8);mu,mv=sd*r.uniform(44,50),r.uniform(6,20);f=smin(f,ell(U+wx,V+wz,mu,mv,28,24),10);f=smin(f,ell(U+wx,V+wz,-sd*r.uniform(38,46),fv-r.uniform(10,26),20,24),9);d=sdist(f)
    wea=sm(6,-30,V-.0*U);hr=r.uniform(5,14);h=profile(I,d,py+0*d,4+13*(1-wea),rough=1.);h=steps(h,4,.5,3);far=sm(tip-2,tip+14,np.hypot(U,V-fv));h=np.where(d>0,h+hr*far*wea*sm(3,12,d)*(.6+.8*np.clip(fbm(X/18,Z/18,seed+4)+.3,0,1)),h);x,z=F0.P(mu,mv);h=flat(I,h,x,z,15,5,9)
    ph=np.hypot(U,V-fv);h=np.where((ph<tip+3)&(d>0),h*(1-sm(tip+3,tip-6,ph))+py*sm(tip+3,tip-6,ph),h)
    hb=(np.abs(U)<21)&(V>tip*.86+fv+6);hv0=int(tip*.86+fv+7);k=sm(23,17,np.abs(U))*sm(hv0-5,hv0+1,V);h=np.where(k>.02,np.minimum(h,h*(1-k)-7*k),h)
    I.ground(h);erode(I,d,wea,s=(13,6,13));talus(I,d,wea,60);stacks(I,[(*F0.P(a,-r.uniform(72,86)),r.uniform(3,6),r.uniform(8,24)) for a in r.uniform(-50,50,int(r.integers(2,5)))])
    clothe(I,p);I.flood()
    F=Fr(I,*F0.P(0,fv),py,q);wh=int(r.integers(9,12));th=5.
    def star(u,v,off=0.):
        a=np.arctan2(v,u);R_=np.hypot(u,v);k=2*pi/npt;c=np.floor((a-a0)/k+.5);b=(a-a0)-c*k      # b: angle from the nearest point of the star
        poly=R_*np.cos(((a-a0)%k)-k/2)-R*np.cos(pi/npt)*1.02;x,t=R_*np.cos(b),np.abs(R_*np.sin(b));al=.62;kite=np.maximum((x-tip)*np.sin(al)+t*np.cos(al),np.maximum(t-tip*.235-(tip*.80-x)*.12,tip*.45-x));return np.minimum(poly,kite)-off
    B=(-tip-9,tip+9,-py-8,wh+5,-tip-9,tip+9)
    F.sdf(lambda u,y,v:np.maximum(star(u,v)-np.clip(wh*.7-y,-9,wh*.7+3)*.22-.3,y-wh),W,*B)                       # battered wall, solid
    F.sdf(lambda u,y,v:np.maximum(star(u,v)-np.clip(wh*.7-y,-9,wh*.7+3)*.22-.3,y+1.),W2,*B)
    F.sdf(lambda u,y,v:np.maximum(np.abs(star(u,v)-.4)-1.,np.abs(y-wh+2.5)-.6),W2,*B)                               # cordon
    F.sdf(lambda u,y,v:np.maximum(np.maximum(star(u,v),-star(u,v)-1.9),np.maximum(wh-y,y-wh-np.where(((u*1.0+v*1.0)%5)<2.6,2.2,1.0))),W,*B)  # parapet
    F.sdf(lambda u,y,v:np.maximum(star(u,v)+th,-y),None,-tip,tip,0,wh+6,-tip,tip)                                       # hollow court
    F.sdf(lambda u,y,v:np.maximum(star(u,v)+th,np.abs(y+.5)-.6),'path' if pal!='cold' else 'gravel',-tip,tip,-1,0,-tip,tip);F.sdf(lambda u,y,v:np.maximum(np.maximum(star(u,v)+th,np.abs(y+.5)-.6),np.abs(np.hypot(u,v)-R*.62)-1.2),W2,-tip,tip,-1,0,-tip,tip)
    keepfill=[]
    can=0
    for k in range(npt):
        a=a0+k*2*pi/npt;ca,sa=np.cos(a),np.sin(a)
        # bastion: raised gun deck, ramp from the court, turret at the tip, guns on both faces
        F.sdf(lambda u,y,v:np.maximum(np.maximum(star(u,v)+1.8,tip*.60-(u*ca+v*sa)),np.maximum(y-wh+2,-y)),W2,-tip,tip,0,wh,-tip,tip)
        F.sdf(lambda u,y,v:np.maximum(np.maximum(np.abs(-u*sa+v*ca)-2.2,np.abs((u*ca+v*sa)-tip*.45)-tip*.16),np.maximum(-y,y-((u*ca+v*sa)-tip*.29)/(tip*.31)*(wh-2))),W2,-tip,tip,0,wh,-tip,tip)
        u,v=(tip-2.6)*ca,(tip-2.6)*sa;F.cyl(u,wh-6,wh+3,v,2.6,W,3.);F.cyl(u,wh+4,wh+4,v,3.6,W2);F.cyl(u,wh+5,wh+8,v,3.2,'verdigris',.6);F.box(u,wh+9,v,u,wh+10,v,'gold')
        for s_ in(-1,1):
            for j in range(3):
                x=tip*(.93-.105*j-.05);t=(tip-x)*np.tan(.62)*1.0-0;b=a+s_*(pi/2-.62);cu=x*ca-s_*t*sa;cv=x*sa+s_*t*ca
                if j<2: g=lambda y,l:F.tube([(cu-3*np.cos(b),y,cv-3*np.sin(b)),(cu+2.4*np.cos(b),y,cv+2.4*np.sin(b))],l,None);g(wh+.5,1.25);cannon(F,cu-1.4*np.cos(b),wh-1,cv-1.4*np.sin(b),b,4);can+=1
        # curtain between this point and the next: embrasures with guns, banner
        b=a+pi/npt;rc=R*np.cos(pi/npt)*1.02;gate=abs(np.angle(np.exp(1j*(b-pi/2))))<.1;half=R*np.sin(pi/npt)-tip*.235;ng=0 if gate else max(1,int(half//4))
        for j in range(-ng,ng+1):
            if gate:break
            o=j*6.;cu,cv=rc*np.cos(b)-o*np.sin(b),rc*np.sin(b)+o*np.cos(b)
            if abs(o)>half-1:continue
            F.tube([(cu-6*np.cos(b),4.5,cv-6*np.sin(b)),(cu+3*np.cos(b),4.5,cv+3*np.sin(b))],1.45,None);cannon(F,cu-1*np.cos(b),4,cv-1*np.sin(b),b,4);can+=1
    # sea gate in the harbour curtain
    rc=int(R*np.cos(pi/npt)*1.02);F.box(-7,-1,rc-6,7,wh+3,rc+2,W);F.box(-8,wh+4,rc-7,8,wh+4,rc+3,W2);F.sdf(lambda u,y,v:np.maximum(np.hypot(u,np.maximum(y-4,0))-3.4,-y),None,-4,4,0,9,rc-8,rc+4);F.sdf(lambda u,y,v:np.maximum(np.abs(np.hypot(u,np.maximum(y-4,0))-4)-.8,-y),'verdigris',-6,6,0,10,rc+2,rc+3.5)
    for s_ in(-1,1): F.cyl(s_*8,-3,wh+5,rc-1,3.4,W);F.cyl(s_*8,wh+6,wh+6,rc-1,4.2,W2);F.cyl(s_*8,wh+7,wh+12,rc-1,3.8,'verdigris',.6);F.box(s_*8,2,rc+3,s_*8,wh+2,rc+3,ban);F.put(s_*5,3,rc+3,'lantern')
    crest(F,0,wh-1 if 0 else wh+5,rc+3) if wh<30 else None
    # keep: stacked drums/prisms, beacon, banners
    ks=int(r.choice([4,npt,8,16]));Hk=int(r.uniform(28,38));Rk=r.uniform(9,11);tiers=int(r.integers(2,4));poly=lambda u,v:np.hypot(u,v)*np.cos((np.arctan2(v,u)%(2*pi/ks))-pi/ks);y=0;kv=-R*.12
    for t in range(tiers):
        h_=int(Hk/tiers*(1.15 if t==0 else .92));Rt=Rk*(1-.22*t);F.sdf(lambda u,yy,v:np.maximum(np.maximum(poly(u,v-kv)-Rt-1.6*np.exp(-(yy-y)/2.5),Rt-2-poly(u,v-kv) if 1 else 0),np.maximum(y-yy,yy-y-h_)),W,-16,16,y,y+h_,kv-16,kv+16)
        F.sdf(lambda u,yy,v:np.maximum(poly(u,v-kv)-Rt+1.9,np.abs(yy-y-.5)-.5),'planks_dark' if t else W2,-16,16,y,y+1,kv-16,kv+16);F.sdf(lambda u,yy,v:np.maximum(np.maximum(poly(u,v-kv)-Rt-1.4,Rt-1.4-poly(u,v-kv)),np.abs(yy-y-h_-.5)-.5),W2,-16,16,y+h_,y+h_+1,kv-16,kv+16)
        F.sdf(lambda u,yy,v:np.maximum(np.maximum(np.maximum(poly(u,v-kv)-Rt-1.4,Rt+.2-poly(u,v-kv)),(np.floor(u)+np.floor(v))%4-1.5),np.abs(yy-y-h_-1.6)-.6),W,-16,16,y+h_+1,y+h_+2,kv-16,kv+16)
        for j in range(8):
            a=j*pi/4+pi/8;F.tube([((Rt-3)*np.cos(a),y+h_*.55,kv+(Rt-3)*np.sin(a)),((Rt+3)*np.cos(a),y+h_*.55,kv+(Rt+3)*np.sin(a))],.9,None)
        F.sdf(lambda u,yy,v:np.maximum(np.maximum(np.abs(u)-1.6,np.abs(v-kv-Rt-.6)-.6),np.abs(yy-y-h_*.55)-h_*.33),ban,-3,3,y,y+h_,kv+Rt-3,kv+Rt+3) if t else 0
        y+=h_
    F.sdf(lambda u,yy,v:np.maximum(poly(u,v-kv)-Rt+1.9,np.abs(yy-y-.5)-.5),W2,-16,16,y,y+1,kv-16,kv+16);F.sdf(lambda u,yy,v:np.maximum(np.hypot(u,np.maximum(yy-4,0))-2.2,-yy),None,-3,3,1,7,kv+Rk-4,kv+Rk+4)
    for j in range(4): a=j*pi/2+pi/4;horn(F,(Rt)*np.cos(a),y+1,kv+(Rt)*np.sin(a),np.cos(a),np.sin(a),4,7,1.2);F.cyl(2.6*np.cos(a),y+1,y+5,kv+2.6*np.sin(a),.7,W)
    F.cyl(0,y+1,y+2,kv,2,'copper');F.cyl(0,y+3,y+4,kv,1.3,'glowstone');F.cyl(0,y+6,y+6,kv,4,'verdigris');F.cyl(0,y+7,y+10,kv,3.2,'verdigris',.5);F.box(0,y+11,kv,0,y+13,kv,'gold');I.ktop=y
    F.box(-2,1,kv-2,2,1,kv+2,W2);F.box(-1,2,kv,1,2,kv,'gold');F.box(0,3,kv,0,6,kv,'iron');F.box(-1,5,kv,1,5,kv,'gold')             # blade stood in its rack
    # barracks along the inner walls
    for k in range(npt):
        b=a0+(k+.5)*2*pi/npt
        if abs(np.angle(np.exp(1j*(b-pi/2))))<.1 or r.random()<.25:continue
        rr_=R*np.cos(pi/npt)-th-3.4;ln=R*np.sin(pi/npt)*.52;g=lambda u,v:(u*np.cos(b)+v*np.sin(b)-rr_,-u*np.sin(b)+v*np.cos(b));bb=(-R-4,R+4,0,12,-R-4,R+4);wr=r.random()<.3
        F.sdf(lambda u,y_,v:np.maximum(np.maximum(np.abs(g(u,v)[0])-3.2,np.abs(g(u,v)[1])-ln),np.maximum(-y_,y_-4.6)),W2,*bb);F.sdf(lambda u,y_,v:np.maximum(np.maximum(np.abs(g(u,v)[0])-2.1,np.abs(g(u,v)[1])-ln+1.1),np.maximum(-y_,y_-12)),None,*bb)
        if not wr: F.sdf(lambda u,y_,v:np.maximum(np.maximum(np.abs(g(u,v)[0])*.9+y_-8.2,3.6-np.abs(g(u,v)[0])*.9-y_+3.2),np.maximum(np.abs(g(u,v)[1])-ln-1,4.2-y_)),'planks_red',*bb)
        o=-3.2;F.tube([((rr_-4.6)*np.cos(b),1.5,(rr_-4.6)*np.sin(b)),((rr_-1)*np.cos(b),1.5,(rr_-1)*np.sin(b))],1.2,None)
    for k in range(int(r.integers(5,10))):
        a=r.uniform(0,6.28);q_=r.uniform(Rk+4,R*.6);u,v=q_*np.cos(a),q_*np.sin(a)
        if abs(u)>4: F.box(u,0,v,u+1,int(r.integers(0,2)),v+1,['planks','planks_dark','copper'][r.integers(3)])
    # --- walled harbour: curved moles, chain towers, quay
    O=Fr(I,*F0.P(0,0),0,q);La=int(r.integers(34,42));gap=r.uniform(8,10);hw=22;tw=[]
    for s_ in(-1,1):
        pt=[(s_*(hw+1),hv0-9)]+[(s_*(hw+1-(hw-gap)*sm(.45,1.,t)+3*np.sin(t*pi)),hv0-9+La*t) for t in np.linspace(.12,1,12)];dm_,pm=seg(U,V,pt);zz,xx=np.nonzero(dm_<4.4)
        brk=.35+.3*r.random();gone=(np.abs(pm-brk)<.05*(1 if s_==sd else 0)+.0)
        for i,j in zip(zz,xx):
            t=dm_[i,j];tp=I.sea+3
            if gone[i,j]: tp=I.sea-1-int(3*vn(np.array(X[0,j]/3),np.array(Z[i,0]/3),seed))
            c=I.v[i,j,:tp];c[(KIND[c]!=1)]=m(W2)
            if not gone[i,j] and t>3.: I.v[i,j,tp]=m(W);I.v[i,j,tp+1]=m(W) if (int(pm[i,j]*La)//2)%2 else 0
        u,v=pt[-1];tw.append((u,v));O.cyl(u,-18,9,v,5.4,W,4.6);O.cyl(u,10,10,v,5.6,W2);O.cyl(u,11,12,v,5.4,W,hollow=1.2);O.cyl(u,11,15,v,2.2,W2);O.put(u,16,v,'lantern');O.cyl(u,17,20,v,3,'verdigris',.6);O.cyl(u,16,16,v,1.,'lantern')
        for a in(pi/2,pi/2-s_*pi/2): cannon(O,u+3.8*np.cos(a),5,v+3.8*np.sin(a),a,4)
        horn(O,u,9,v+4,0,1,6,6,1.3)
    (u0,v0_),(u1,v1_)=tw;O.tube([(u0+(u1-u0)*t,4-4.6*np.sin(pi*t),v0_+(v1_-v0_)*t) for t in np.linspace(0,.5 if r.random()<.5 else 1,14)],.6,'iron')
    O.box(-hw,-12,hv0-7,hw,2,hv0-2,W2);O.box(-hw,2,hv0-7,hw,2,hv0-3,W);k=hv0-7-(rc+fv+2)
    for i in range(max(k,1)+1): yy=int(round(py+(2-py)*np.clip((i)/max(k-1,1),0,1)));vv=rc+fv+2+i;O.box(-4,-4,vv,4,yy,vv,W2);O.box(-4,yy+1,vv,4,yy+7,vv,'air') if i>1 else 0
    for s_ in(-1,1):
        for i in range(12): O.box(s_*9-1,1,hv0-2+i,s_*9+1,1,hv0-2+i,'planks');(O.box(s_*9-1,-9,hv0-2+i,s_*9-1,2,hv0-2+i,'log_dark') if i%4==3 else 0)
        O.put(s_*9-1,3,hv0+9,'lantern')
    # an Echo gunboat on its mooring
    bu,bv=sd*14.5,hv0+13
    O.sdf(lambda u,y,v:np.maximum(np.maximum(np.abs(u-bu)-3.6*np.clip(1-np.abs((v-bv)/9.5)**2.4,0,1)*(.75+.1*np.clip(y,0,3)),y-2-2*np.abs((v-bv)/9)**3),-y-1.5),'planks_dark',bu-5,bu+5,-2,6,bv-10,bv+10);O.sdf(lambda u,y,v:np.maximum(np.abs(u-bu)-2.2*np.clip(1-np.abs((v-bv)/8.4)**2.4,0,1),1.-y),None,bu-5,bu+5,1,6,bv-9,bv+9);O.box(bu,1,bv,bu,15,bv,'log_dark')
    O.sdf(lambda u,y,v:np.maximum(np.abs(u-bu)-4.5+.12*(y-4),np.maximum(np.abs(v-bv-1-1.6*np.sin((y-4)/9*pi))-.6,np.abs(y-8.5)-4.5)),ban,bu-6,bu+6,4,13,bv-3,bv+5)
    # ruin, tideline, age
    ru=r.uniform(.15,.6);cr=r.uniform(0,6.28);cx,cz=F.P(R*np.cos(cr),R*np.sin(cr));cr_ok=abs(np.angle(np.exp(1j*(cr-pi/2))))>.7
    if cr_ok:
        e=np.hypot(X-cx,Z-cz)[...,None];k=(e<11*ru+4+2*fbm(X/4,Z/4,seed+9)[...,None]-.0*I.Y)&(I.Y>I.sea+py+wh*(1-ru*1.3)+e*.55)&(I.Y<I.sea+py+wh+13);I.v[k]=0
        for _ in range(26): a=r.uniform(0,6.28);q_=r.uniform(2,10);x,z=cx+q_*np.cos(a),cz+q_*np.sin(a);yy=I.at(x,z);I.ball(x,yy,z,r.uniform(.8,1.7),W)
    near=disc(I,F.x,F.z,tip+8);tideline(I,[W,W2],near,y=py+2);age(I,near,[W,W2],.05+.05*ru,('moss','brick_mossy','vine') if pal!='cold' else ('snow','moss','snow'),py,py+wh+2)
    gx,gz=O.P(mu,mv);rp=[(gx,gz),O.P(sd*30,hv0-8),O.P(sd*22,hv0-5)];I.path(rp,4)
    keep=(star(*F.L(X,Z))>7)*(np.hypot(X-gx,Z-gz)>13)*(seg(X,Z,rp)[0]>4)*(~((np.abs(U)<hw+6)&(V>hv0-22)))*1.;plant(I,p,.035,keep);reefs(I,(np.abs(U)>30)*1.,.05)
    G=Fr(I,0,0);lamp(G,rp[1][0]+3,rp[1][1],1,0,4)
    ex,ez=O.P(0,hv0+La+4);I.raft(ex,ez)
    # powder store under the keep, and a sally port below the weather wall
    F.box(-6,-7,kv-6,6,-3,kv+6,'air');F.box(-7,-8,kv-7,7,-8,kv+7,W2);F.box(3,-7,kv-4,5,-6,kv+4,'planks');F.put(-5,-7,kv,'chest');F.put(0,-4,kv-5,'lantern');F.box(5,-7,kv+5,5,0,kv+5,'verdigris')
    k=next((t for t in range(int(R),110) if F.at(0,-t)+py<2),100);F.tube([(0,-5,kv-5),(0,-6,-R),(0,2-py,-k-1)],1.7,None);F.put(2,-7,kv-6,'lantern')
    F.label(0,kv,'Keep: Tidebreaker',y);F.label(tip*np.cos(a0),tip*np.sin(a0),'Gun bastion',wh);O.label(0,hv0+La-14,'Harbour chain');I.label(gx,gz,'Quiet cove landing');O.label(0,hv0-5,'Quay + sea gate');x,z=F.P(0,-k);I.label(x,z,'SECRET: sally port')
    if cr_ok: I.label(cx,cz,'Breach in the wall')
    I.yaw=yaw_from(F.a+pi/2,-27*sd);I.F=Fr(I,*F.P(0,kv),py,q);I.pitch=33;I.zoom=1.32;I.look=10;I.light='day';I.sub=f"{p['n']} / {W.replace('_',' ')}, {ban.replace('wool_','')} banners";I.cut=dict(depth=-8,half=15,zoom=n/84,look=12,front=9);return I
# ================================================================ pictures
SET=[('Heart of the Tide',heart_of_the_tide,2,(4,3),'half cut away: Tidal Heart on its pedestal, tide well, low-tide gallery'),
 ('Stormspire',stormspire,1,(2,4),'half cut away: inner stair and the storm altar'),
 ('The Drowned Foundry',drowned_foundry,2,(6,3),'front cut away: crucible, trip hammers, great anvil'),
 ("The Diver's Well",divers_well,5,(2,3),'half cut away: galleries, water line, drowned hall'),
 ('The Causeway',causeway,6,(4,3),'close view, nothing cut: gate shrine and the last leap'),
 ('Reef Vault',reef_vault,5,(6,3),'half cut away: strongroom under the pearl lid'),
 ('Broadside Bastion',broadside_bastion,2,(4,3),'half cut away: keep, sword rack, powder store')]
def picture(I,W,H,**k):
    f=I.floor()>=I.sea+1;x,z=I.X[f],I.Z[f];return I.shot(W,H,I.yaw,getattr(I,'pitch',28),getattr(I,'light','day'),getattr(I,'zoom',1.3),at=((x.min()+x.max())/2,getattr(I,'look',None),(z.min()+z.max())/2),**k)
def build(f,s): I=f(s);drop_floaters(I);return I
def main():
    np.seterr(over='ignore');he,pl,se,cu=[],[],[],[]
    for name,f,s,more,note in SET:
        t=time.time();I=build(f,s);pl.append(plan(I,700,title=name))
        cu.append(titled(cutaway(I,getattr(I,'cutF',I.F),I.yaw,getattr(I,'cutp',getattr(I,'pitch',28)),W=700,H=500,**I.cut),name,note))
        if hasattr(I,'tip'): bolt(I,*I.tip[:1],I.tip[1],I.tip[2],s)
        he.append(titled(picture(I,1000,660),name,f'{I.sub} / {I.nx}'.replace('_',' ')+f' x {I.nz} blocks'))
        for q in more: J=build(f,q);se.append(titled(picture(J,600,400),name,f'seed {q}: {J.sub}'.replace('_',' ')))
        print(name,round(time.time()-t,1),flush=True)
    grid(he,3,'temples_hero.png');grid(pl,3,'temples_plans.png');grid(se,4,'temples_seeds.png');grid(cu,3,'temples_cutaway.png')
if __name__=='__main__': main()
