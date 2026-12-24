"""Helpers for the CLUSTERS AND CONTINENTS set: drainage and erosion, graded trails, rivers, bedded cliffs, dressing, tree stamps, small built things."""
from kit import *
from kit import _h
from scipy import ndimage as nd
G=ctypes.CDLL(os.path.dirname(os.path.abspath(__file__))+'/large_native.so');G.walk.restype=ctypes.c_int;G.settle.restype=ctypes.c_int
F=lambda a:np.ascontiguousarray(a,np.float32)
gau=lambda a,s:nd.gaussian_filter(np.asarray(a,np.float32),s,mode='nearest')
LIGHTS=dict(day=((-.62,.60,-.46),(1.16,1.05,.90),(.50,.58,.70),(.05,.19,.35),(.18,.58,.60),4.6),morning=((-.80,.42,-.34),(1.30,1.02,.72),(.46,.52,.68),(.05,.17,.33),(.22,.56,.58),5.),sunset=((-.86,.32,-.26),(1.50,.88,.50),(.44,.42,.60),(.07,.15,.30),(.30,.46,.52),4.4),storm=((-.55,.70,-.42),(.62,.65,.76),(.42,.47,.58),(.04,.10,.16),(.12,.27,.31),4.0),cold=((-.66,.50,-.50),(1.10,1.02,.98),(.50,.60,.78),(.04,.15,.27),(.16,.46,.54),4.2))
def lights():
    # x is flipped by the kit (always -|x|); z negative puts the sun behind the camera's left shoulder
    return {k:((abs(v[0][0]),v[0][1],v[0][2]),)+v[1:] for k,v in LIGHTS.items()}
ROCK=dict(grey=[('stone',5),('andesite',2),('stone',3),('tuff',2),('stone',6),('andesite',4)],slate=[('deepslate',4),('tuff',2),('deepslate',3),('basalt',2),('andesite',2),('deepslate',5)],chalk=[('calcite',5),('bone',2),('calcite',4),('andesite',1),('calcite',6),('terracotta_white',2)],warm=[('sandstone',4),('terracotta_white',3),('sandstone',3),('terracotta',2),('sandstone',6),('terracotta_orange',2)],umber=[('dripstone',5),('tuff',2),('dripstone',3),('terracotta_brown',1),('dripstone',5),('andesite',2)],red=[('terracotta',5),('terracotta_orange',3),('red_sand',2),('terracotta',4),('terracotta_white',1),('terracotta_brown',2)],basalt=[('basalt',6),('blackstone',2),('basalt',4),('deepslate',3),('basalt',5),('tuff',2)])
ROCKS=sorted({a for v in ROCK.values() for a,_ in v}|{'stone','gravel'})
def bands(kind,r):
    "256 layers of rock and how easily each is cut back"
    L=ROCK[kind];b=[];s=[];i=0
    while len(b)<256:
        a,t=L[i%len(L)];t=max(1,int(round(t*r.uniform(.6,1.7))));q=r.uniform(0,.35) if i%3 else r.uniform(.6,1.25);b+=[m(a)]*t;s+=[q]*t;i+=1
    return np.array(b[:256],np.uint8),F(nd.uniform_filter1d(np.array(s[:256]),2))
class Frame:
    "a turned (and perhaps mirrored) set of axes, so that no layout is tied to north"
    def __init__(s,I,th=None):
        s.I=I;s.th=I.r.uniform(0,2*np.pi) if th is None else th;s.f=1 if I.r.random()<.5 else -1;c,n=np.cos(s.th),np.sin(s.th);s.U=I.X*c+I.Z*n;s.V=(-I.X*n+I.Z*c)*s.f
    warp=None
    def _w(s,u,v): c,n=np.cos(s.th),np.sin(s.th);v=v*s.f;return u*c-v*n,u*n+v*c
    def w(s,u,v,k=None):
        "local to grid coordinates. If the outline was drawn on warped axes, places (not short direction vectors) are moved with it"
        if s.warp is None or np.hypot(u,v)<3:return s._w(u,v)
        wx,wz,g=s.warp;g=g if k is None else k;a,b=u,v
        for _ in range(6):c=cell(s.I,*s._w(a,b));a,b=.5*a+.5*(u-g*wx[c]),.5*b+.5*(v-g*wz[c])
        return s._w(a,b)
    def yaw(s,a):
        "camera yaw that looks at the island from local direction a (degrees)"
        x,z=s.w(np.cos(np.radians(a)),np.sin(np.radians(a)));return np.degrees(np.arctan2(z,x))+90
def sdist(mask): return nd.distance_transform_edt(mask)-nd.distance_transform_edt(~mask)
def smin(a,b,k): h=np.clip(.5+.5*(b-a)/k,0,1);return b*(1-h)+a*h-k*h*(1-h)
def smax(a,b,k): return -smin(-a,-b,k)
def seabed(d,depth=22,shelf=16,I=None):
    "height of the sea floor from distance to shore (d<0 outside)"
    q=-d;n=0 if I is None else 5*fbm(I.X/26,I.Z/26,I.seed+61);q=np.maximum(q+n*sm(3,14,q),0);return -(1+3.2*sm(0,shelf*.8,q)+(depth-4.2)*sm(shelf*.7,shelf*2.6,q))
def grow(I,h,up,K=.1,talus=1.3,iters=40,dt=2.,fill=.6,rough=.5,sub=2):
    "let rain cut the height field: uplift against stream power on a coarser grid, then bring it back with fine detail"
    a=F(nd.zoom(h,1/sub,order=1)) if sub>1 else F(h).copy();N=a.shape;S=lambda q:F(nd.zoom(np.broadcast_to(q,h.shape),1/sub,order=1)) if sub>1 else F(np.broadcast_to(q,h.shape))
    X=nd.zoom(I.X,1/sub,order=1) if sub>1 else I.X;Z=nd.zoom(I.Z,1/sub,order=1) if sub>1 else I.Z;k=S(K)*np.exp(rough*1.4*fbm(X/30,Z/30,I.seed+301,3)).astype(np.float32);a=F(a+.6*(a>0)*fbm(X/7,Z/7,I.seed+302,3));k=F(k);T=S(talus);U=S(up)
    G.erode(N[1],N[0],fl(sub),P(a),P(U),P(k),P(T),int(iters),fl(dt),fl(fill))
    if sub>1:
        b=nd.zoom(gau(a,.6),[h.shape[0]/N[0],h.shape[1]/N[1]],order=1);b=gau(b,.8)
    else:b=gau(a,.7)
    g=np.hypot(*np.gradient(b));b=b+np.clip(g,0,1.5)*1.6*fbm(I.X/6,I.Z/6,I.seed+303,3);return np.where(h>0,np.maximum(b,.6),h)
def drainage(h):
    f=np.empty(h.shape,np.float32);A=np.empty(h.shape,np.float32);rc=np.empty(h.shape,np.int32);H=F(h);G.flow(h.shape[1],h.shape[0],P(H),P(f),P(rc),P(A));return f,rc,A
def cell(I,x,z): return int(np.clip(z+I.nz/2,1,I.nz-2)),int(np.clip(x+I.nx/2,1,I.nx-2))
def soft_line(c,n,w):
    "smooth a list of cells into a line, keeping the ends"
    c=np.array(c,float);k=min(w,len(c)//3*2+1)
    if k<3:return c
    p=np.vstack([2*c[0]-c[1:k//2+1][::-1],c,2*c[-1]-c[-k//2:-1][::-1]]);s=np.stack([np.convolve(p[:,i],np.ones(k)/k,'same') for i in(0,1)],1)[k//2:k//2+len(c)];s[0]=c[0];s[-1]=c[-1];return s
def nearest(I,line,vals):
    "distance to a line of cells and the value carried by its nearest point"
    M=np.ones((I.nz,I.nx),bool);V=np.zeros((I.nz,I.nx),np.float32);t=np.linspace(0,len(line)-1,len(line)*3);L=np.stack([np.interp(t,np.arange(len(line)),line[:,i]) for i in(0,1)],1);v=np.interp(t,np.arange(len(line)),vals);i=np.clip(np.round(L[:,0]).astype(int),0,I.nz-1);j=np.clip(np.round(L[:,1]).astype(int),0,I.nx-1);M[i,j]=False;V[i[::-1],j[::-1]]=v[::-1]
    d,(a,b)=nd.distance_transform_edt(M,return_indices=True);return d.astype(np.float32),V[a,b]
class River:
    "follow the drainage from a source to the sea, then cut a channel with a floodplain; keeps water levels for laying water later"
    def __init__(s): s.W=None
    def run(s,I,h,src,w=(1.5,4),depth=(1,3),valley=.35,meander=0,smooth=13,guide=None):
        "guide: optional surface that decides the course (the channel is still cut into h)"
        if s.W is None:s.W=np.full(h.shape,-99.,np.float32);s.lines=[];s.D=np.full(h.shape,999.,np.float32)
        f,rc,A=drainage(np.where(s.W>-99,np.minimum(h,s.W-.5),h) if guide is None else guide);i,j=cell(I,*src);k=i*I.nx+j;c=[]
        while len(c)<3000:
            c.append((k//I.nx,k%I.nx))
            if rc.flat[k]==k or h.flat[k]<=0 or (s.W.flat[k]>-99):break
            k=rc.flat[k]
        end=s.W.flat[k] if s.W.flat[k]>-99 else 0
        L=soft_line(c,I.nx,smooth);n=len(L)
        if n<8:return h
        lev=np.minimum.accumulate(np.array([h[a] for a in c])-1);lev=np.maximum(np.minimum.accumulate(nd.gaussian_filter1d(lev,3)),end)
        if meander:
            t=np.gradient(L,axis=0);t/=np.hypot(t[:,0],t[:,1])[:,None]+1e-6;fl_=1-sm(.04,.22,-np.gradient(nd.gaussian_filter1d(lev,8)));e=np.minimum(np.arange(n),np.arange(n)[::-1])/25.;q=np.arange(n);L=L+np.stack([-t[:,1],t[:,0]],1)*(meander*np.sin(q/12.+2*np.sin(q/31.+I.seed))*fl_*np.clip(e,0,1))[:,None]
        lev=np.where(lev<.6,0,np.round(lev));p=np.arange(n)/n;wd=w[0]+(w[1]-w[0])*p**.8;d,lv=nearest(I,L,lev);_,ww=nearest(I,L,wd);_,dd=nearest(I,L,depth[0]+(depth[1]-depth[0])*p)
        d=d+.8*fbm(I.X/7,I.Z/7,I.seed+311,2);land=h>0;t=np.maximum(d-ww-1.5,0);cut=lv+.8+t*valley+t*t*.012;h2=np.where(land,smin(h,cut,3) if valley<1 else np.minimum(h,cut),h);h2=np.where(land&(d<ww+2.6)&(lv>0),np.maximum(np.minimum(h2,lv+1.2),lv),h2);ch=d<ww;h2=np.where(ch,np.minimum(h2,lv-1-dd*np.sqrt(np.clip(1-(d/np.maximum(ww,.5))**2,0,1))),h2)
        s.W=np.where(ch&(lv>0)&(s.W<-90),lv,s.W);s.D=np.minimum(s.D,np.where(lv>=0,d-ww,999));s.lines.append((L-np.array([I.nz/2,I.nx/2]),lev));return h2
    def lake(s,I,h,x,z,r,level,depth=5,wob=.25):
        if s.W is None:s.W=np.full(h.shape,-99.,np.float32);s.lines=[];s.D=np.full(h.shape,999.,np.float32)
        q=np.hypot(I.X-x,I.Z-z)/r+wob*fbm(I.X/r,I.Z/r,I.seed+312,3);k=q<1;h2=np.where(q<1.7,np.minimum(h,level+.8+np.maximum(q-1.12,0)*r*.9),h);h2=np.where((q>=1)&(q<1.25),np.maximum(h2,level+.6),h2);h2=np.where(k,level-1-depth*np.clip(1-q,0,1)**.7,h2);s.W=np.where(k,level,s.W);s.D=np.minimum(s.D,(q-1)*r);return h2
def trail(I,h,pts,w=3,k=5,smooth=9,grade=.55,avoid=None,cut=1.6):
    "graded path between points: least effort line over the ground, then a bench cut and filled to a walkable slope. returns new h, line in centred x,z, distance field"
    H=F(gau(h,1.2));E=F(np.where(h<.8,14.,0)+(0 if avoid is None else avoid));out=np.empty(h.size,np.int32);C=[]
    for a,b in zip(pts[:-1],pts[1:]):
        i,j=cell(I,*a),cell(I,*b);n=G.walk(I.nx,I.nz,P(H),P(E),fl(k),i[0]*I.nx+i[1],j[0]*I.nx+j[1],P(out));q=out[:n][::-1];C+=[(int(t)//I.nx,int(t)%I.nx) for t in q][(1 if C else 0):]
    L=soft_line(C,I.nx,smooth);y=np.array([H[a] for a in C]);y=nd.gaussian_filter1d(np.maximum(y,1.2),4,mode='nearest')
    lo=y.copy();up=y.copy()
    for i in range(1,len(y)): lo[i]=min(lo[i],lo[i-1]+grade);up[i]=max(up[i],up[i-1]-grade)
    for i in range(len(y)-2,-1,-1): lo[i]=min(lo[i],lo[i+1]+grade);up[i]=max(up[i],up[i+1]-grade)
    y=.72*lo+.28*up # cut more than fill
    d,v=nearest(I,L,y);t=np.maximum(d-w/2-.6,0);land=h>-1.5;h2=np.where(land&(d<14),np.clip(h,v-t*1.3-.2*(t>0),v+t*cut),h);return h2,[(b-I.nx/2,a-I.nz/2) for a,b in L],d
def pad(I,h,x,z,r,level=None,soft=8):
    "ease the ground toward one level around a point"
    q=np.hypot(I.X-x,I.Z-z)+r*.25*fbm(I.X/r,I.Z/r,I.seed+int(x*7+z),3);level=float(gau(h,2)[cell(I,x,z)]) if level is None else level;k=1-sm(r,r+soft,q);return np.where(h>-1,h*(1-k)+level*k,h)
def shelf(I,h,x,z,r,level,fill=1.5):
    "a level terrace, cut into the hill on one side and carried on its own talus on the other"
    q=np.hypot(I.X-x,I.Z-z)+r*.22*fbm(I.X/r,I.Z/r,I.seed+int(x*7+z),3);top=level+.7*fbm(I.X/14,I.Z/14,I.seed+431,2);h=np.maximum(h,top-np.maximum(q-r,0)*fill);return np.where(q<r+9,np.minimum(h,top+np.maximum(q-r-.5,0)**1.3*2.6),h)
def build(I,h,rock='grey',amp=3.,lean=None,dip=.05,R=None,trails=(),notch=2.5,start=(.9,2.1),smooth=1.6):
    "height field to rock, with bedding, undercuts and lean, then water"
    r=np.random.default_rng(I.seed+5);b,so=bands(rock,r);g=gau(h,smooth);gz,gx=np.gradient(g);s=np.hypot(gx,gz)+1e-6;A=amp*sm(start[0],start[1],nd.maximum_filter(s,5));
    for d in trails:A=A*sm(3,7,d)
    if R is not None and R.W is not None:A=A*sm(2,6,R.D)
    a=r.uniform(0,6.28);bed=(I.X*np.cos(a)+I.Z*np.sin(a))*dip+3.5*fbm(I.X/70,I.Z/70,I.seed+7,3);lx,lz=(np.zeros(h.shape),)*2 if lean is None else lean;v=np.ascontiguousarray(I.v)
    G.rock_fill(I.nx,I.ny,I.nz,I.sea,P(v),P(F(h)),P(F(-gx/s)),P(F(-gz/s)),P(F(A)),P(F(lx)),P(F(lz)),P(F(bed)),P(b),P(so),fl(notch),ctypes.c_uint32(I.seed));I.v=v;I._bed=(bed,b,so)
def unlean(I,d,lx,lz):
    "carry a field drawn on the upright plan up to the leaning surface"
    y=np.maximum(I.floor()-I.sea+1,0);i,j=np.mgrid[0:I.nz,0:I.nx];return nd.map_coordinates(d,[i-lz*y,j-lx*y],order=1,mode='nearest')
def rebed(I):
    "repaint plain stone with the same beds as build()"
    bed,b,so=I._bed;k=np.floor(I.Y+bed[...,None]).astype(np.int16)%256;I.v=np.where(I.v==m('stone'),b[k],I.v)
def beds(I,rock,dip=.05):
    r=np.random.default_rng(I.seed+5);b,so=bands(rock,r);a=r.uniform(0,6.28);I._bed=((I.X*np.cos(a)+I.Z*np.sin(a))*dip+3.5*fbm(I.X/70,I.Z/70,I.seed+7,3),b,so)
def tidy(I): v=np.ascontiguousarray(I.v);k=G.settle(I.nx,I.ny,I.nz,P(v));I.v=v;return k
def two(I,a,b,size=18,cut=.12,s=0):
    "patches of a second ground cover"
    n=fbm(I.X/size,I.Z/size,I.seed+401+s,4)+.18*(_rand(I,s)-.5);return np.where(n>cut,m(b),m(a)).astype(np.uint8)
def _rand(I,s): return np.random.default_rng(I.seed*13+s).random((I.nz,I.nx))
def dress(I,top,under='dirt',beach='sand',shingle='gravel',snow=None,scree=True,cliff=1.3,R=None,trails=(),pathmat='path',weather=None,beach_h=2.4,beach_w=9,bed='sand',ledge='moss',deep='gravel',expo=None):
    "cover the ground: soil by slope, ledge growth, talus, beaches in the lee, shingle on the weather side, river beds, paths. top may be an id array"
    bed='gravel' if beach=='gravel' else bed;v=I.v;f=I.floor();hh=f-I.sea+1;g=gau(f,1.1);gz,gx=np.gradient(g);sl=np.hypot(gx,gz);j=.35*fbm(I.X/9,I.Z/9,I.seed+411,3);T=top if isinstance(top,np.ndarray) else np.full(f.shape,m(top),np.uint8);T=T.copy();U=np.full(f.shape,m(under) if isinstance(under,str) else 0,np.uint8) if isinstance(under,str) else under.copy()
    rnd=_rand(I,9);land=hh>0;D=nd.distance_transform_edt(land);near=nd.maximum_filter(g,9)-g;c=cliff+j;keep=land&(sl<c)
    led=land&~keep&(sl<c+1.3)&(fbm(I.X/6,I.Z/6,I.seed+412,3)+.25*(rnd-.5)>.12)
    if scree:k=keep&(sl>.72+j*.5)&(near>5.5)&(rnd<.8);T[k]=np.where(rnd[k]<.45,m('gravel'),np.where(rnd[k]<.6,m('andesite'),m('stone')));U[k]=m('gravel')
    if snow is not None:
        S=hh+7*fbm(I.X/20,I.Z/20,I.seed+413,3)>snow;S2=hh+7*fbm(I.X/20,I.Z/20,I.seed+413,3)>snow-7;k=land&S&(sl<c+.55);keep|=k;T[k]=m('snow');U[k]=m('snow');k=keep&S2&~S&(rnd<.45);T[k]=m('snow')
    bn=np.clip(.62+1.5*fbm(I.X/38,I.Z/38,I.seed+415,3),.12,1.5);b=keep&(hh<=beach_h+1.2*j)&(D<beach_w*bn)&(sl<.9);ex=np.zeros(f.shape) if expo is None else expo;T[b]=np.where(ex[b]+.5*j[b]>.55,m(shingle),m(beach));U[b]=T[b]
    if R is not None and R.W is not None:
        k=keep&(R.D<1.6)&(R.D>-90);T[k&(rnd<.6)]=m('gravel');
    zz,xx=np.nonzero(keep|led)
    for d in range(4):
        y=f[zz,xx]-d;ok=(y>0)&~(led[zz,xx]&(d>0));z,x,q=zz[ok],xx[ok],y[ok];g_=v[z,x,q]>0;z,x,q=z[g_],x[g_],q[g_];v[z,x,q]=np.where(led[z,x],m(ledge),T[z,x] if d==0 else U[z,x])
    uw=~land;zz,xx=np.nonzero(uw&(sl<1.6));dp=hh[zz,xx];n=fbm(I.X/14,I.Z/14,I.seed+414,3)[zz,xx];M=np.where(dp<-16,m('mud'),np.where((dp<-9)&(n>-.1),m(deep),np.where(n>.42,m('gravel'),m(bed))));v[zz,xx,f[zz,xx]]=M;k=f[zz,xx]>1;v[zz[k],xx[k],f[zz,xx][k]-1]=M[k]
    if R is not None and R.W is not None:
        k=(R.W>-99);zz,xx=np.nonzero(k);v[zz,xx,f[zz,xx]]=np.where(rnd[zz,xx]<.5,m('clay'),m('gravel'))
    for d in trails:
        k=(d<1.7+.5*j)&land&(sl<2.4)&((R is None or R.W is None) or (R.W<-90 if R is not None and R.W is not None else True));zz,xx=np.nonzero(k&(rnd<.93));v[zz,xx,f[zz,xx]]=m(pathmat)
    I._sl=sl;I._f=f
def lay_water(I,R=None):
    "sea, rivers and lakes; where a river steps down more than one block a fall is hung"
    I.flood()
    if R is None or R.W is None:return
    W=np.where(R.W>-99,np.round(R.W)+I.sea,0).astype(int);zz,xx=np.nonzero(W>0);f=I.floor();hi=nd.maximum_filter(W,3)
    for z,x in zip(zz,xx):
        c=I.v[z,x];lo=f[z,x]+1
        if W[z,x]>lo:c[lo:W[z,x]]=m('water')
        if hi[z,x]>W[z,x]+1:
            q=c[max(lo,W[z,x]):hi[z,x]];q[q==0]=m('packed_ice') if (x*7+z*3)%5<2 else m('ice')
_ST={}
def stamps(kind,size,var=5):
    k=(kind,round(size,1))
    if k not in _ST:
        L=[]
        for i in range(var):
            J=Isle(31,64,1000+i*7+hash_(kind),sea=2);J.v[:,:,:3]=1;J.tree(0,0,kind,size);z,x,y=np.nonzero(J.v[:,:,3:]);L.append((z-15,x-15,y,J.v[z,x,y+3]))
        _ST[k]=L
    return _ST[k]
def hash_(s): return sum(ord(c)*(i+1) for i,c in enumerate(s))
def stand(I,x,z,kind,size=1.,over=False):
    "set one tree"
    L=stamps(kind,size);dz,dx,dy,mt=L[I.r.integers(len(L))];y=I.at(x,z)+I.sea;i,j=cell(I,x,z);a,b,c=dz+i,dx+j,dy+y;k=(a>=0)&(a<I.nz)&(b>=0)&(b<I.nx)&(c<I.ny);a,b,c,mt=a[k],b[k],c[k],mt[k];o=(I.v[a,b,c]==0)|((KIND[I.v[a,b,c]]==4)&(KIND[mt]==1));I.v[a[o],b[o],c[o]]=mt[o]
def woods(I,kinds,density,where=None,min_h=3,max_h=999,gap=3,size=(.8,1.2),slope=.95,on=None,edge=6,clump=.0):
    "trees with room between them; density per block; where = 0..1 map; thins toward the top of its range"
    f=I._f;hh=f-I.sea+1;p=np.full(f.shape,float(density))*(1 if where is None else where)*np.clip((max_h-hh)/edge,0,1)
    if clump:p=p*sm(-clump,clump,fbm(I.X/16,I.Z/16,I.seed+421,3)+.05)
    top=np.take_along_axis(I.v,f[...,None],2)[...,0];p=np.where((hh>=min_h)&(I._sl<slope)&~np.isin(top,[m(a) for a in('path','gravel','clay','planks','brick','sand','brick_mossy','cobble') if a in ID]+([] if on is None else [])),p,0)
    if on is not None:p=np.where(np.isin(top,[m(a) for a in on]),p,0)
    if hasattr(I,'_keep'):p=np.where(I._keep,0,p)
    c=np.argwhere(I.r.random(f.shape)<p);I.r.shuffle(c);occ=I.__dict__.setdefault('_occ',np.zeros(f.shape,bool));ks=[kinds] if isinstance(kinds,str) else list(kinds);n=0
    for z,x in c:
        if occ[z,x]:continue
        s=round(float(I.r.uniform(*size)),1);stand(I,x-I.nx/2+.5,z-I.nz/2+.5,ks[I.r.integers(len(ks))],s);g=int(round(gap*s));occ[max(z-g,0):z+g+1,max(x-g,0):x+g+1]=True;n+=1
    return n
def clear(I,x,z,r):
    k=I.__dict__.setdefault('_keep',np.zeros((I.nz,I.nx),bool));k|=np.hypot(I.X-x,I.Z-z)<r
def boulders(I,n,where,mat,size=(1.2,3.2)):
    c=np.argwhere(where)
    if len(c)==0:return
    for z,x in c[I.r.integers(len(c),size=n)]:
        a,b=x-I.nx/2,z-I.nz/2;q=I.r.uniform(*size);I.ball(a,I.at(a,b)+q*.15,b,q,mat if isinstance(mat,str) else mat[I.r.integers(len(mat))],q*I.r.uniform(.6,.95))
def calm(h): 
    "remove one-block needles and slots from land"
    return np.where(h>0,np.minimum(h,nd.grey_opening(h,3)+.8),h)
def outline(I,A,B,R,seed,wob=.24,bays=2,el=1.,detail=11):
    "a coast: distance-like field (positive inside, in blocks) from a lobed outline with bitten bays"
    r=I.r;th=np.arctan2(B*el,A);rad=np.hypot(A,B*el);c,s=np.cos(th),np.sin(th);rr=R*(1+wob*fbm(c*1.6+9,s*1.6+9,seed+500,3)+.5*wob*fbm(c*4+9,s*4+9,seed+501,2));f=rr-rad+detail*fbm(I.X/34,I.Z/34,seed+502,4);L=[]
    a0=r.uniform(0,6.28)
    for k in range(bays):
        a=a0+k/bays*6.28+r.uniform(-.5,.5);q=R*r.uniform(.98,1.10);bx,bz=np.cos(a)*q,np.sin(a)*q/el;br=R*r.uniform(.22,.34);f=smin(f,np.hypot(A-bx,B-bz)-br+5*fbm(I.X/17,I.Z/17,seed+510+k,3),7);L.append((bx,bz,br,a))
    return f,L
def bridge_deck(I,a,b,w=2,mat='planks_dark',rail='log_dark',arch=2):
    "a low humped timber or stone bridge between two bank points"
    L=np.hypot(b[0]-a[0],b[1]-a[1]);u=((b[0]-a[0])/L,(b[1]-a[1])/L);ya,yb=I.at(*a)-1,I.at(*b)-1
    for i in np.arange(0,L+.1,.5):
        t=i/L;y=round(ya+(yb-ya)*t+arch*4*t*(1-t));x,z=a[0]+u[0]*i,a[1]+u[1]*i
        for k in np.arange(-w,w+.1,.5):I.put(x-u[1]*k,y,z+u[0]*k,mat)
        for k in(-w,w):I.put(x-u[1]*k,y+1,z+u[0]*k,rail)
        if int(i)%7==3 and i==int(i):
            for k in(-w,w):
                for q in range(-5,0):I.put(x-u[1]*k,y+q,z+u[0]*k,rail)
# ---- small built things
def ropebridge(I,a,b,sag=.09,w=1.6,deck='planks',rope='log_dark'):
    "a,b = (x,y,z) of the deck ends"
    a,b=np.array(a,float),np.array(b,float);L=np.hypot(*(b-a)[[0,2]]);u=(b-a)/L;n=(-u[2],u[0]);N=int(L*2)
    for i in range(N+1):
        t=i/N;x,y,z=a+(b-a)*t;y=y-4*L*sag*t*(1-t)
        for k in np.arange(-w,w+.01,.5):
            if abs(k)<w-.4:
                if (i//2)%9!=5 or abs(k)<.6:I.put(x+n[0]*k,round(y),z+n[1]*k,deck)
        for k in(-w-.3,w+.3):I.put(x+n[0]*k,round(y)+1,z+n[1]*k,rope,False)
    for p in(a,b):
        for k in(-w-.3,w+.3):
            for y in range(-1,4):I.put(p[0]+n[0]*k,round(p[1])+y,p[2]+n[1]*k,rope)
            I.put(p[0]+n[0]*k,round(p[1])+4,p[2]+n[1]*k,'lantern')
def tower(I,x,z,r=4,h=16,mat='brick',fire='lantern',ruin=.0,roof=None):
    y=min(I.at(x+a,z+b) for a in(-r,0,r) for b in(-r,0,r));I.cyl(x,y-4,y+h,z,r+.9,mat,r);I.cyl(x,y+1,y+h+1,z,r-1.2,None);I.cyl(x,y+h-1,y+h,z,r+1.7,mat);I.cyl(x,y+h+1,y+h+1,z,r+1.7,mat,hollow=1)
    for q in range(8):
        t=q/8*6.283;I.put(x+np.cos(t)*(r+1.2),y+h+2,z+np.sin(t)*(r+1.2),mat)
    if ruin:I.crumble((x-r-3,y+h*.35,z-r-3,x+r+3,y+h+3,z+r+3),ruin)
    if fire:I.ball(x,y+h+1.5,z,1.6,fire)
    if roof:
        for k in range(4):
            t=k/4*6.283+.78;I.box(x+np.cos(t)*r*.8,y+h+1,z+np.sin(t)*r*.8,x+np.cos(t)*r*.8,y+h+5,z+np.sin(t)*r*.8,'log_dark')
        I.cyl(x,y+h+6,y+h+6+r*1.4,z,r+2,roof,.6)
    return y+h
def hut(I,x,z,w=7,l=9,roof='planks_dark',wall='planks',base='brick',turn=False):
    if turn:w,l=l,w
    y=int(np.median([I.at(x+a,z+b) for a in(-w//2,0,w//2) for b in(-l//2,0,l//2)]));I.box(x-w//2,y-4,z-l//2,x+w//2,y,z+l//2,base);I.box(x-w//2,y+1,z-l//2,x+w//2,y+4,z+l//2,wall,hollow=True);I.box(x-w//2+1,y+1,z-l//2+1,x+w//2-1,y+4,z+l//2-1,'planks');I.box(x-w//2+1,y+1,z-l//2+1,x+w//2-1,y+4,z+l//2-1,'planks')
    ax=w if not turn else l
    for i in range(ax//2+2):
        if turn:I.box(x-w//2-1,y+5+i,z-l//2-1+i,x+w//2+1,y+5+i,z+l//2+1-i,roof)
        else:I.box(x-w//2-1+i,y+5+i,z-l//2-1,x+w//2+1-i,y+5+i,z+l//2+1,roof)
    for s in(-1,1):
        I.put(x+s*(w//2),y+2,z,'lantern');I.put(x,y+2,z+s*(l//2),'lantern')
    I.box(x+w//4,y+5,z+l//4,x+w//4,y+9,z+l//4,'brick')
def cairn(I,x,z,s=1.):
    y=I.at(x,z)
    for i,q in enumerate((1.6,1.3,.9,.6)): I.ball(x,y+i*1.4*s,z,q*s,'andesite' if i%2 else 'stone',.9*s)
def henge(I,x,z,r=8,n=8,mat='brick_mossy',h=5,core='lantern',fall=.25):
    y=I.at(x,z)
    for k in range(n):
        t=k/n*6.283+.2;a,b=x+np.cos(t)*r,z+np.sin(t)*r;q=h if I.r.random()>fall else 2;I.box(a-.5,I.at(a,b)-2,b-.5,a+.5,I.at(a,b)+q-1,b+.5,mat)
        if q==h and k%2==0:
            u=(k+1)/n*6.283+.2;I.tube([(a,y+h,b),(x+np.cos(u)*r,y+h,z+np.sin(u)*r)],1.,mat)
    I.cyl(x,y-1,y,z,3,mat);I.cyl(x,y+1,y+1,z,1.7,mat);I.put(x,y+2,z,core)
def chest(I,x,y,z): I.put(x,y,z,'chest');I.put(x+1,y,z,'lantern')
def pier(I,x,z,dx,dz,n=16,w=4):
    "pier from the shore out to open water, starting where the ground is one block high"
    q=np.hypot(dx,dz);dx,dz=dx/q,dz/q
    for _ in range(60):
        if I.at(x,z)<=1:break
        x+=dx;z+=dz
    x-=dx*2;z-=dz*2;I.dock(x,z,dx,dz,n,w);return x+dx*n,z+dz*n
def shore(I,h,x,z,dx,dz,step=1.,lim=300):
    "walk from a point in a direction until the sea starts"
    for i in range(lim):
        if h[cell(I,x,z)]<=0.3:return x,z
        x+=dx*step;z+=dz*step
    return x,z
def reef(I,d=.03,warm=True):
    f=I._f
    if warm:I.scatter(['coral_pink','coral_yellow','coral_blue','coral_red','kelp'],d,where=(f>I.sea-12)*sm(-.05,.3,fbm(I.X/13,I.Z/13,I.seed+431,3)),under=True,height=(1,4))
    I.scatter('kelp',d*1.2,where=(f>I.sea-17)*(f<I.sea-5)*sm(.05,.35,fbm(I.X/11,I.Z/11,I.seed+432,3)),under=True,height=(3,8))
def sweep(I,small=40):
    "take away anything left hanging in the air"
    la,n=nd.label((KIND[I.v]!=0)&(KIND[I.v]!=2),np.ones((3,3,3)));bc=np.bincount(la.ravel());k=(bc[la]<small)&(la>0);below=I.Y<I.sea;I.v[k]=0;I.v[(k&below)]=m('water')
def view(I,yaw,pitch=28,light='day',fill=.9,up=0.,W=1000,H=660):
    "camera that frames all land for a W x H picture; up shifts the island down the frame (more sky side), as a share of H"
    sweep(I);I.LIGHT=lights();f=I.floor();z,x=np.nonzero(f>=I.sea);y=f[z,x]-I.sea;a=x-I.nx/2;c=z-I.nz/2;q,p=np.radians(yaw),np.radians(pitch);u=a*np.cos(q)+c*np.sin(q);v=-a*np.sin(q)*np.sin(p)+y*np.cos(p)+c*np.cos(q)*np.sin(p);u0,u1=np.percentile(u,[.2,99.8]);v0,v1=v.min(),np.max(v)+7
    s=min(W*fill/(u1-u0),H*(fill-.04)/(v1-v0));w=I.nx*abs(np.cos(q))+I.nz*abs(np.sin(q));um=(u0+u1)/2;vm=((v0+v1)/2+up*H/s)/np.sin(p);I.view=dict(yaw=yaw,pitch=pitch,light=light,zoom=s*w/W,at=(um*np.cos(q)-vm*np.sin(q),0,um*np.sin(q)+vm*np.cos(q)))
