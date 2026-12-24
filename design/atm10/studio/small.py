"""SMALL ISLANDS: tidelands, sea_stacks, coral_atoll, mangrove_maze, glacier_shards, crescent_bay. Each is name(seed)->Isle.
Every island is laid out in a local frame (u right, w toward the hero camera) turned by a seeded angle."""
from kit import *
from kit import _L
try: from scipy import ndimage as nd
except ImportError: nd=None
TAU=2*np.pi
class Is(Isle):
    """Isle with a corrected camera: yaw 0 stands in the south looking north with east on the right, sun from the upper left behind the viewer.
    (kit.shot looks the other way round, mirrored and against the light.)"""
    def shot(s,W=1200,H=800,yaw=35,pitch=30,light='day',zoom=1.,at=(0,None,0),ss=2):
        v=np.ascontiguousarray(s.v);su,sc,ac,dp,sh,cl=s.LIGHT[light];y,p=np.radians(yaw+180),np.radians(pitch);c,q=np.cos(y),np.sin(y);w=(s.nx+s.nz)*(.61 if pitch<80 else .5)
        a=abs(su[0]);b=max(su[2],.34);sw=np.array([a*c+b*q,su[1],a*q-b*c],np.float32);sw/=np.linalg.norm(sw);out=np.empty((H*ss,W*ss,3),np.uint8);f=float(W*ss/w*zoom)
        cy=s.sea+(s.floor().max()-s.sea)*.32 if at[1] is None else at[1]+s.sea;k=[np.array(e,np.float32) for e in(dp,sh,sc,ac)]
        _L.render(s.nx,s.ny,s.nz,s.sea,P(v),P(PAL),P(KIND),P(out),W*ss,H*ss,fl(y),fl(p),fl(at[0]+s.nx/2),fl(cy),fl(at[2]+s.nz/2),fl(f),P(sw),P(k[0]),P(k[1]),P(k[2]),P(k[3]),fl(cl),1 if light in('night','storm','nether') else 0)
        s._cam=(y,p,at[0]+s.nx/2,cy,at[2]+s.nz/2,f/ss,W,H);return Image.fromarray(out[:,::-1]).resize((W,H),Image.BOX)
    def project(s,x,y,z):
        yw,p,cx,cy,cz,f,W,H=s._cam;a,b,c=x+s.nx/2-cx,y+s.sea-cy,z+s.nz/2-cz;u=a*np.cos(yw)+c*np.sin(yw);v=-a*np.sin(yw)*np.sin(p)+b*np.cos(p)+c*np.cos(yw)*np.sin(p);return W/2-u*f,H/2-v*f
def start(n,ny,seed,sea,**k):
    I=Is(n,ny,seed,sea=sea,**k);a=I.r.uniform(-np.pi,np.pi);c,s=np.cos(a),np.sin(a);I.ang=np.degrees(a)
    I.U=I.X*c+I.Z*s;I.W=-I.X*s+I.Z*c;I.w=lambda u,w:(u*c-w*s,u*s+w*c);I.view=dict(yaw=I.ang,pitch=28,light='day',zoom=1.1);return I
def wpts(I,p): return [I.w(*q) for q in p]
def lab(I,p,t,y=None): I.label(*I.w(*p),t,y)
def curve(pts,k=8):
    "smooth a polyline (Catmull-Rom); works for 2D or 3D points"
    p=np.asarray(pts,float);p=np.vstack([2*p[0]-p[1],p,2*p[-1]-p[-2]]);o=[]
    for i in range(1,len(p)-2):
        for t in np.arange(k)/k:o.append(.5*(2*p[i]+(p[i+1]-p[i-1])*t+(2*p[i-1]-5*p[i]+4*p[i+1]-p[i+2])*t*t+(3*p[i]-p[i-1]-3*p[i+1]+p[i+2])*t**3))
    return [tuple(q) for q in o]+[tuple(p[-2])]
def shelf(I,h,a=.80,b=.97,deep=None):
    "let the seabed fall away before the edge of the grid, along a ragged line"
    q=np.maximum(np.hypot(I.X/(I.nx/2),I.Z/(I.nz/2)),0)+.07*fbm(I.X/24,I.Z/24,I.seed+900,3);t=sm(a,b,q);return h*(1-t)+t*(-(I.sea-2) if deep is None else deep)
def relief(f,k=5): return nd.maximum_filter(f,k)-nd.minimum_filter(f,k)
def plant(I,kinds,density,where=None,lo=2,hi=999,flat=3,gap=4,size=(.85,1.25),on=None):
    "trees with real spacing, never on cliffs, water or structures"
    f=I.floor();h=f-I.sea+1;ok=(h>=lo)&(h<=hi)&(relief(f,3)<=flat);top=np.take_along_axis(I.v,f[...,None],2)[...,0];ab=np.take_along_axis(I.v,np.minimum(f+1,I.ny-1)[...,None],2)[...,0]
    ok&=np.isin(top,[m(a) for a in (on or('grass','grass_lush','grass_dry','grass_cold','grass_cherry','grass_dark','podzol','moss','sand','red_sand','dirt','mud','snow','mycelium'))])&(ab==0)
    p=density*(1. if where is None else where);c=np.argwhere(ok&(I.r.random(f.shape)<p));I.r.shuffle(c);used=np.zeros(f.shape,bool);ks=[kinds] if isinstance(kinds,str) else kinds;n=0
    for z,x in c:
        if used[z,x] or min(z,x)<6 or z>I.nz-7 or x>I.nx-7:continue
        used[max(0,z-gap):z+gap+1,max(0,x-gap):x+gap+1]=1;I.tree(x-I.nx/2+.5,z-I.nz/2+.5,ks[I.r.integers(len(ks))],I.r.uniform(*size));n+=1
    return n
def rock(I,x,y,z,r,mat='stone',ry=None,over=True):
    ry=ry or r*.75;s=int(I.r.integers(1e6));a,b,c=I.r.uniform(.8,1.2,3)
    I.sdf(lambda X,Y,Z:np.sqrt(((X-x)/r/a)**2+((Y-y)/ry)**2+((Z-z)/r/c)**2)+.28*(vn(X/2.7+Y*.31,Z/2.7-Y*.27,s)-.5)*2-1,mat,x-r*1.6,x+r*1.6,y-ry*1.4,y+ry*1.4,z-r*1.6,z+r*1.6,over)
def tops(I):
    f=I.floor();return f,np.take_along_axis(I.v,f[...,None],2)[...,0]
def patch(I,mat,mask):
    "repaint the surface block where mask"
    f=I.floor();z,x=np.nonzero(mask);I.v[z,x,f[z,x]]=m(mat)
def stream(I,h,pts,levels,w=2.):
    "cut a stream with stepped pools into height h. returns h, water mask, water level (top water block index above sea)"
    d,p=seg(I.X,I.Z,pts);L=np.floor(np.interp(p,np.linspace(0,1,len(levels)),levels));ww=w+.7*fbm(I.X/6,I.Z/6,I.seed+50,2);wet=(d<ww)&(L>=0);bank=(d<ww+2.2)&~wet&(L>=0)
    h=np.where(wet,L-1-(d<ww*.5),h);h=np.where(bank,np.maximum(h,L+1),h);near=(d<ww+9)&~wet&~bank&(L>=0);t=np.clip((d-ww-2.2)/7,0,1);h=np.where(near&(h>L+1),L+1+(h-L-1)*sm(0,1,t),h);return h,wet,L
def pour(I,wet,L,fluid='water'):
    z,x=np.nonzero(wet)
    f=I.floor()
    for i,j in zip(z,x):
        k=int(L[i,j])+I.sea;a=I.v[i,j,f[i,j]+1:k+1];a[KIND[a]!=1]=m(fluid)
        # falls: hang water down the step below
    lo=nd.minimum_filter(np.where(wet,L,99),3)
    for i,j in np.argwhere(wet&(lo<L)):
        for di,dj in((0,1),(1,0),(0,-1),(-1,0)):
            a,b=i+di,j+dj
            if wet[a,b] and L[a,b]<L[i,j]: q=I.v[a,b,int(L[a,b])+I.sea+1:int(L[i,j])+I.sea+1];q[q==0]=m(fluid)

# ------------------------------------------------------------------ 1
TIDE=[dict(n='gold sand',sand='sand',wet='sandstone',mud='clay',gr='grass_dry',rk=['stone','andesite','tuff'],light='day'),
      dict(n='grey mudflat, storm',sand='gravel',wet='mud',mud='clay',gr='grass_cold',rk=['basalt','blackstone','deepslate'],light='storm'),
      dict(n='red sand, sunset',sand='red_sand',wet='terracotta_orange',mud='terracotta_brown',gr='grass_dry',rk=['terracotta','terracotta_white','terracotta_brown'],light='sunset')]
def tidelands(seed=1,n=180):
    I=start(n,72,seed,26);r=I.r;P_=TIDE[seed%3];I.pal=P_['n'];U,W=I.U,I.W;S=n/180;sd=seed*7
    wu=U+9*fbm(I.X/34,I.Z/34,sd+1,3);ww=W+9*fbm(I.X/34,I.Z/34,sd+2,3)
    # broad tidal apron: a long teardrop laid down by the current
    q=np.hypot(wu/(80*S),ww/(56*S));h=-1.6-11*sm(.72,1.12,q)-1.2*fbm(U/16,W/16,sd+3,3)
    # braided bars: sinuous tapered ribbons that split and rejoin downstream
    nb=int(r.integers(5,8));bars=[]
    for i in range(nb):
        w0=(i/(nb-1)-.5)*78*S+r.uniform(-4,4);l=(66-abs(w0)*.62)*S*r.uniform(.72,1.05);u0=r.uniform(-12,12);ph=r.uniform(0,TAU);am=r.uniform(5,9)
        pts=[(u0+l*t,w0*(1-.25*t)+am*np.sin(2.6*t+ph)) for t in np.linspace(-1,1,14)];d,p=seg(wu,ww,pts);wd=r.uniform(5,8)*S*np.sin(np.pi*np.clip(p,.02,.98))**.6*(1+.45*fbm(U/13,W/13,sd+9+i,2));k=1-d/np.maximum(wd,.5);hh=np.where(k>0,.2+2.2*np.clip(k,0,1)**.8,np.where(k>-1,-2.2+2.2*(k+1),-99));h=np.maximum(h,hh);bars.append(pts)
    # the big flat bar that carries the dune
    du,dw=r.uniform(-20,-6),r.uniform(-14,-4);dd=np.hypot((wu-du)/34,(ww-dw)/21)/S;h=np.maximum(h,np.where(dd<1,.6+3.0*np.maximum(1-dd,0)**.6,-99))
    # channels cut through it all (3-4 deep, 8-10 wide: raft roads)
    ch=[]
    for i in range(int(r.integers(2,4))):
        u0=r.uniform(-46,46) if i else du+r.uniform(36,44);k=r.uniform(-14,14);pts=curve([(u0+k*t+10*np.sin(3*t+i*2),62*t) for t in np.linspace(-1,1,7)],4);d,p=seg(wu*.35+U*.65,ww*.35+W*.65,pts);keep=dd>1.02
        h=np.where((d<8)&keep,np.minimum(h,-4+3.6*sm(3.2,8,d)),h);ch.append(pts)
    # tidal pools: shallow bowls with a raised lip on the bars
    pools=0
    for _ in range(60):
        a,b=r.uniform(-62,62),r.uniform(-42,42);i,j=(int(c+n/2) for c in I.w(a,b)[::-1]);R=r.uniform(3,6.5)
        if not(0<i<n and 0<j<n) or not 1.2<h[i,j]<3.4 or np.hypot(a-du,b-dw)<13:continue
        d=np.hypot(U-a,(W-b)*1.5)/R+.22*fbm(U/4,W/4,sd+40,2);h=np.where(d<1,-1.4+1.6*d*d,np.where((d<1.45)&(h>.3),np.maximum(h,1.6),h));pools+=1
        if pools>9:break
    # sand ripples on wet flats, one block high
    rip=np.sin((U*.55+W+5*fbm(U/14,W/14,sd+5,2))/1.75);h=np.where((h>.4)&(h<1.9),h+.35*rip,h)
    # crescent dune: gentle windward back, steep slip face, horns downwind
    H=r.uniform(10,14);a=wu*.3+U*.7-du;b=(ww*.3+W*.7-dw);bow=a+.022*b*b;pr=np.where(bow<0,sm(-27,0,bow)**1.15,1-sm(0,10,bow))*np.clip(1-(b/23)**2,0,1)**1.3
    sec=.42*np.where(bow<-9,sm(-24,-9,bow),1-sm(-9,-2,bow))*np.clip(1-((b-12)/9)**2,0,1);dune=2+H*np.maximum(pr,sec);h=np.where((pr>.02)|(sec>.02),np.maximum(h,dune),h)
    h=shelf(I,h,.86,1.02);I.ground(h,'stone');I.strata(P_['rk'],2,3);top=np.where((h<1.6),m(P_['wet']),m(P_['sand']));gn=fbm(U/7,W/7,sd+6,3);top=np.where((h>5)&(gn+.05*(3-bow)*(bow>-4)-.35*(bow>1)-.05*np.abs(b)*(np.abs(b)>9)*.5>-.05),m(P_['gr']),top);on=tuple(set(P_['rk']+['stone']))
    I.skin(top.astype(np.uint8),P_['sand'],4,on=on,beach=None,max_slope=9,bed=P_['sand']);f=I.floor();patch(I,P_['mud'],(f<I.sea-1)&(f>I.sea-6)&(fbm(U/9,W/9,sd+8,3)>.24))
    # storm-side skerries: dark rock teeth at the seaward end
    kn=int(r.integers(5,9));su=(-1)**int(r.integers(2))
    for i in range(kn):
        a=su*(64+r.uniform(-9,8))*S;b=(i/(kn-1)-.5)*54+r.uniform(-3,3);R=r.uniform(2,4.6);x,z=I.w(a,b);y=I.at(x,z);rock(I,x,min(y,0)+R*.3,z,R,P_['rk'][i%3],R*r.uniform(.9,1.5))
    I.flood()
    # stranded ship: keel, curved ribs, one side planked, broken leaning mast
    bi=max((b for b in bars),key=lambda b:min(np.hypot(p[0]-du,p[1]-dw) for p in b[4:10])*(b[7][1]>dw)+r.uniform(0,6));wu0,ww0=bi[7];tw=r.uniform(-.35,.35);cw,sw=np.cos(tw),np.sin(tw);L=r.uniform(15,19)
    G=lambda t,s_,y:(*[*I.w(wu0+t*cw-s_*sw,ww0+t*sw+s_*cw)][:1],y,I.w(wu0+t*cw-s_*sw,ww0+t*sw+s_*cw)[1])
    lean=.24
    for t in np.arange(-L,L+1,.5):
        f_=np.sqrt(max(0,1-(t/L)**2));I.put(*G(t,0,1),'log_dark')
        for g in np.linspace(.15,1.05,12):      # planked near side, broken away toward the bow
            if t<L*.55-6*g+2*np.sin(t*1.7) and f_>.25: s_=6.2*f_*np.sin(g*1.75);y=.8+4.9*(1-np.cos(g*1.75))*(.5+.5*f_);I.put(*G(t,-s_+lean*y,y),'planks' if (int(y)+int(t/5))%4 else 'planks_dark')
    for t in np.arange(-L+2,L-.5,4.6):
        f_=np.sqrt(max(0,1-(t/L)**2))
        for sgn in(-1,1):
            hi=1.12+r.uniform(-.25,.12);ph=[2.25*hi*e for e in np.linspace(0,1,9)];pts=[G(t,sgn*6.2*f_*np.sin(e)+lean*4.8*(1-np.cos(e)),.6+4.9*(1-np.cos(e))*(.5+.5*f_)) for e in ph];I.tube(pts,.6,'log_dark')
    I.tube([G(-L,0,1),G(-L-3,1,5),G(-L-4,1.6,9)],.8,'log_dark');I.tube([G(-3,0,1),G(-6,5,17)],.8,'log');I.tube([G(-8.6,1.6,11),G(-2,7,12.4)],.5,'log_dark')
    for k in np.arange(0,.7,.06):
        for y in range(int(2+5*(1-k)+1.5*np.sin(k*17))): I.put(*G(-8.4+6.2*k,1.8+5*k,11-y),'wool_white',False)
    I.put(*G(-L+4,1,2),'chest')
    # driftwood and beach grass
    for _ in range(26):
        a,b=r.uniform(-60,60),r.uniform(-42,42);x,z=I.w(a,b);y=I.at(x,z)
        if 1<=y<=4 and np.hypot(a-wu0,b-ww0)>12: q=r.uniform(0,TAU);l=r.uniform(2,4.5);I.tube([(x,y+.5,z),(x+l*np.cos(q),y+.9,z+l*np.sin(q))],.5,'log_pale' if r.random()<.6 else 'log')
    I.scatter('wheat' if P_['gr']=='grass_dry' else 'leaves_pale',.16,min_h=5,on=[P_['gr']]);I.scatter('kelp',.22,where=(fbm(U/10,W/10,sd+30,2)>.45),under=True,height=(1,3));I.scatter('wheat',.05,where=gn>.2,min_h=2,max_h=5)
    wd_=nd.maximum_filter(I.floor()-I.sea+1,9)
    co=np.abs(np.hypot(U-wu0,W-ww0)-27)+(wd_>-2)*999+np.maximum(np.hypot(U,W)-60,0)*4-W*.25;i,j=np.unravel_index(np.argmin(co),co.shape);c=(U[i,j],W[i,j]);I.raft(*I.w(*c))
    lab(I,c,'Landing: sail the deep channel');lab(I,(wu0,ww0),'Stranded wreck',8);lab(I,(du,dw),'Dune lookout');lab(I,(su*64,0),'Skerries on the storm side');lab(I,(du-24,dw+8),'Flat bar, dry at every tide');lab(I,(wu0-L+4,ww0),'Secret: chest under the stern',2)
    I.view=dict(yaw=I.ang+r.uniform(-14,14),pitch=27,light=P_['light'],zoom=1.42,at=(*I.w(0,2)[:1],3,I.w(0,2)[1]));return I

# ------------------------------------------------------------------ 2
STACK=[dict(n='grey sandstone and heather',b=['stone','andesite','stone','tuff'],hard='andesite',gr='grass_lush',tr=['pine','bush'],fl=['flowers','flowers'],light='day'),
       dict(n='white chalk',b=['calcite','calcite','terracotta_white','calcite','andesite'],hard='calcite',gr='grass',tr=['oak','bush'],fl=['flowers'],light='day'),
       dict(n='red desert rock, sunset',b=['terracotta','terracotta_orange','terracotta_white','terracotta','terracotta_brown'],hard='terracotta_orange',gr='grass_dry',tr=['acacia','bush'],fl=['wheat'],light='sunset'),
       dict(n='black basalt, storm',b=['basalt','deepslate','basalt','tuff'],hard='basalt',gr='moss',tr=['dead','bush'],fl=['leaves_pale'],light='storm')]
def sea_stacks(seed=1,n=150):
    I=start(n,140,seed,26);r=I.r;P_=STACK[(seed-1)%4];I.pal=P_['n'];U,W=I.U,I.W;sd=seed*13;nys=I.ny
    # the stacks are what is left of one headland: a bent line of remnants, tallest inland
    Hm=r.uniform(60,82);k=int(r.integers(6,9));bend=r.uniform(-.0045,.0045);side=1 if r.random()<.5 else -1
    st=[(side*-23,-6,r.uniform(15,18),Hm)]
    st.append((side*17,r.uniform(-6,4),r.uniform(10.5,12.5),Hm*r.uniform(.86,.94)))        # bridge partner
    arch=(side*46,r.uniform(-4,8),r.uniform(25,33))
    for i in range(k-2):
        for _ in range(60):
            a=side*r.uniform(-60,40);b=r.uniform(-34,40)+bend*a*a;R=r.uniform(4.5,9.5)
            if all(np.hypot(a-q[0],b-q[1])>R+q[2]+r.uniform(5,9) for q in st) and np.hypot(a-arch[0],b-arch[1])>R+23 and np.hypot(a,b)<n*.43 and not(b>4 and abs(a+side*23)<R+9): st.append((a,b,R,(14+R*3.3)*r.uniform(.7,1.35)));break
    # wave-cut platform and seabed
    d=np.min([np.hypot(U-a,W-b)-R for a,b,R,_ in st]+[np.hypot((U-arch[0])/1.7,W-arch[1])-7],0)+4*fbm(U/11,W/11,sd,3)
    h=-1.4-1.9*sm(0,5,d)-3*sm(4,10,d)-11*sm(9,24,d)+1.2*fbm(U/7,W/7,sd+2,2);h=shelf(I,h,.82,1.);I.ground(h)
    band=np.zeros(nys);y=0;g=np.random.default_rng(seed+5)
    while y<nys:
        t=int(g.integers(3,8));band[y:y+t]=g.choice([-1.6,-.7,0,.5,1.3]);y+=t
    band[I.sea-3:I.sea+5]=0
    def body(a,b,R,H,ex=1.,rot=0.,tap=.16,seedk=0):
        x0,z0=I.w(a,b);lx,lz=r.uniform(-.05,.05,2);ca,sa=np.cos(rot),np.sin(rot);p=r.uniform(0,TAU,4);tilt=r.uniform(-.16,.16,2);nf=int(r.integers(4,7))
        def f(X,Y,Z):
            x=X-x0-lx*np.maximum(Y,0);z=Z-z0-lz*np.maximum(Y,0);u=(x*ca+z*sa)/ex;v=-x*sa+z*ca;q=np.hypot(u,v);th=np.arctan2(v,u);iy=np.clip((Y+I.sea).astype(int),0,nys-1);t=np.clip(Y/H,0,1)
            col=np.abs(np.sin(th*nf/2+p[0]+.5*np.sin(Y/19+p[2])))    # vertical joints: rounded buttresses split by sharp gullies
            rr=R*(1.0-tap*t+.10*np.sin(2*th+p[1])+.05*np.sin(3*th+p[3]))+R*.17*(col**.55-.75)*(1.2-.4*t)+band[iy]*(.45+R*.045)
            rr-=(2.6+R*.1)*np.exp(-((Y-2.2)/2.6)**2);rr+=2.2*np.exp(-((Y+3)/2.5)**2)+(5+R*.2)*sm(7,-1,Y-0)*0
            rr+=1.1*(vn(X/3.3+Y*.21,Z/3.3-Y*.17,sd+seedk)-.5)*2
            top=H+tilt[0]*x+tilt[1]*z+2.4*(vn(X/7,Z/7,sd+9+seedk)-.5)*2;return np.maximum(q-rr,Y-top)
        I.sdf(f,'stone',x0-R*ex*1.6-6,x0+R*ex*1.6+6,-18,H+8,z0-R*ex*1.6-6,z0+R*ex*1.6+6);return x0,z0,lx,lz
    foot=[]
    for i,(a,b,R,H) in enumerate(st): foot.append(body(a,b,R,H,ex=r.uniform(1,1.22),rot=r.uniform(0,3.1),seedk=i))
    # the arch: a thin fin of the old headland with its heart punched out, long axis across the view
    aa=np.radians(I.ang)+r.uniform(-.2,.2);ax,az=I.w(arch[0],arch[1]);body(arch[0],arch[1],8.5,arch[2],ex=2.05,rot=aa,tap=.10,seedk=40)
    ca,sa=np.cos(aa),np.sin(aa);aw,ah=r.uniform(8.5,10.5),arch[2]*r.uniform(.56,.64);sh=r.uniform(-2,2)
    I.sdf(lambda X,Y,Z:np.hypot(((X-ax)*ca+(Z-az)*sa-sh)/(aw*(1-.12*np.sin(Y/5))),np.maximum(Y+1,0)/ah)-1+.08*(vn(X/3+Y/4,Z/3,sd+3)-.5),None,ax-30,ax+30,-3,ah+4,az-30,az+30)
    # a stair of ledges winding up the main stack (3 wide, 4 high, one step per ~2 blocks)
    a,b,R,H=st[0];x0,z0,lx,lz=foot[0];cen=lambda y:(x0+lx*max(y,0),z0+lz*max(y,0));toward=np.arctan2(I.w(0,1)[1],I.w(0,1)[0]);sp=-1 if r.random()<.5 else 1;turns=(H-4)/ (2*np.pi*R*.95)/.62;sols=np.isin(I.v,[m('stone')])
    pa=np.arange(0,turns*TAU,.5/R);rp=R*.93;Yt=lambda t:2+(H-3)*t/(turns*TAU);cut=[];lay=[]
    es=np.arange(R*.45,R*1.7,.5);E=[]
    for t in pa:
        y=int(round(Yt(t)));th=toward+sp*(t+.2);cx,cz=cen(y);xi=np.clip((cx+np.cos(th)*es+n/2).astype(int),0,n-1);zi=np.clip((cz+np.sin(th)*es+n/2).astype(int),0,n-1);s_=np.nonzero(sols[zi,xi,min(y+I.sea+1,nys-1)])[0];E.append(es[s_[-1]] if len(s_) else np.nan)
    E=np.array(E);E=np.where(np.isnan(E),np.nanmedian(E),E);E=nd.uniform_filter1d(nd.median_filter(np.minimum(E,R*1.35),9),9);steps=[(t,Yt(t),e) for t,e in zip(pa,E)]
    t=pa[-1]
    for q in np.arange(0,R*.75,.5): steps.append((t,Yt(t)+q*.9,E[-1]-q))         # last steps climb inward onto the summit
    f0=I.floor()-I.sea+1;cut=[];lay=[]
    for t,yy,e in steps:
        y=int(round(yy));th=toward+sp*(t+.2);cx,cz=cen(y);dx,dz=np.cos(th),np.sin(th);iy=y+I.sea
        if t==pa[-1] and f0[int(cz+dz*e+n/2),int(cx+dx*e+n/2)]<=y: break
        for w_ in(np.arange(-1.2,1.3,.5) if t==pa[-1] else (0,)):
            for o in np.arange(-3.2,3,.5): cut.append((int(cx+dx*(e+o)-dz*w_+n/2),int(cz+dz*(e+o)+dx*w_+n/2),iy))
            for o in np.arange(-3.7,.6,.5): lay.append((int(cx+dx*(e+o)-dz*w_+n/2),int(cz+dz*(e+o)+dx*w_+n/2),iy))
    for X,Z,y in cut:
        if y+5<nys: I.v[Z,X,y:y+5]=0
    for X,Z,y in lay:
        c=I.v[Z,X,y-3:y];c[c==0]=m('stone');I.v[Z,X,y-1]=m('gravel')
    # rock falls at the feet, and the lee landing: a shingle spit reaching the stair foot
    for (a1,b1,R1,H1) in st+[(arch[0],arch[1],15,20)]:
        for _ in range(int(R1*.8)): q=r.uniform(0,TAU);e=R1*r.uniform(.95,1.35)+1;x,z=I.w(a1+e*np.cos(q),b1+e*np.sin(q));rock(I,x,r.uniform(-2.5,.3),z,r.uniform(1.2,3.1))
    I.sdf(lambda X,Y,Z:np.maximum(np.abs((X-ax)*ca+(Z-az)*sa-sh)-aw*.72-.12*Y,np.abs(-(X-ax)*sa+(Z-az)*ca)-15),None,ax-30,ax+30,-4,3,az-30,az+30)
    I.strata(P_['b'],3,5);dl=np.hypot((U-a)/1.4,W-(b+R+5))+2.2*fbm(U/6,W/6,sd+20,2);g0=(dl<21);zz,xx=np.nonzero(g0)
    for z,x in zip(zz,xx):
        t=int(np.clip(3.4-dl[z,x]*.42,-9,2))+I.sea;c=I.v[z,x,:t];c[c==0]=m('stone');
        if I.v[z,x,t]==0 and I.v[z,x,t-1]==m('stone'):I.v[z,x,t-1]=m('gravel')
    I.box(*I.w(a,b+R+1),1,1,1,1,1,1,'stone') if 0 else None
    f=I.floor();hh=f-I.sea+1;on=tuple(set(P_['b']+['stone']));I.skin(P_['gr'],'dirt',2,where=hh>7,on=on,beach=None,max_slope=1.5,bed=None);I.skin('gravel','gravel',2,where=hh<=0,on=on,beach=None,max_slope=1.6,bed='gravel')
    # guano streaks, nests, vines on the ledges
    f,tp=tops(I);hh=f-I.sea+1;edge=(relief(f,3)>6)&(hh>9);
    for z,x in np.argwhere(edge&(r.random(f.shape)<.10)):
        for q in range(int(r.integers(2,6))):
            y=f[z,x]-q
            if KIND[I.v[z,x,y]]==1 and r.random()<.8:I.v[z,x,y]=m('bone' if P_['b'][0]!='calcite' else 'moss')
    f,tp=tops(I);hh=f-I.sea+1;flat=(relief(f,3)<=1)&(hh>12);c=np.argwhere(flat&(r.random(f.shape)<.02))[:9]
    for z,x in c:
        x_,z_=x-n/2+.5,z-n/2+.5;y=hh[z,x]
        for dx in(-1,0,1):
            for dz in(-1,0,1): I.put(x_+dx,y,z_+dz,'wheat' if dx or dz else 'bone',False)
    # sea cave bored into the back of the main stack: the hidden thing
    bx,bz=I.w(a,b-R-6);mx,mz=I.w(a,b);I.tube([(bx,1,bz),((bx+mx)/2,2,(bz+mz)/2),(mx,3,mz)],[3.6,3.2,4.4],None);I.put(mx,-1,mz,'amethyst')
    for _ in range(22):
        q=r.uniform(0,TAU);e=r.uniform(3.6,4.8);x,z=mx+e*np.cos(q),mz+e*np.sin(q);y=r.uniform(1,7);I.put(x,y,z,'amethyst')
    I.flood()
    # rope bridge between the two tallest tops
    A,B=st[0],st[1];xa,za=I.w(A[0],A[1]);xb,zb=I.w(B[0],B[1]);xa+=foot[0][2]*A[3];za+=foot[0][3]*A[3];xb+=foot[1][2]*B[3];zb+=foot[1][3]*B[3];L=np.hypot(xb-xa,zb-za);dx,dz=(xb-xa)/L,(zb-za)/L;ea=next((e for e in np.arange(3,L,.5) if I.at(xa+dx*e,za+dz*e)<A[3]-9),L*.35);eb=next((e for e in np.arange(3,L,.5) if I.at(xb-dx*e,zb-dz*e)<B[3]-7),L*.3)
    pa_=(xa+dx*(ea-1.5),za+dz*(ea-1.5));pb=(xb-dx*(eb-1.5),zb-dz*(eb-1.5));ya,yb=I.at(*pa_),I.at(*pb);N=int(np.hypot(pb[0]-pa_[0],pb[1]-pa_[1])*2)+1;sag=1.5+.07*N
    for i in range(N+1):
        t=i/N;x=pa_[0]+(pb[0]-pa_[0])*t;z=pa_[1]+(pb[1]-pa_[1])*t;y=round(ya-1+(yb-ya)*t-sag*4*t*(1-t))
        for o in(-1,-.5,0,.5,1): I.put(x-dz*o,y,z+dx*o,'planks' if (i//2)%5 else 'planks_dark')
        for o in(-1.7,1.7):
            if i%2==0:I.put(x-dz*o,y+2,z+dx*o,'log',False)
            if i%8==0:I.put(x-dz*o,y+1,z+dx*o,'log',False)
    for q,y in((pa_,ya),(pb,yb)):
        for o in(-2,2):
            for k_ in range(-1,4): I.put(q[0]-dz*o,y+k_,q[1]+dx*o,'log_dark')
            I.put(q[0]-dz*o,y+4,q[1]+dx*o,'lantern')
    plant(I,P_['tr'],.05,lo=12,flat=3,gap=3,size=(.7,1.0),on=[P_['gr']]);I.scatter(P_['fl'],.07,min_h=12,on=[P_['gr']]);I.scatter('kelp',.05,under=True,height=(2,6))
    # ivy hanging from the grassy brows
    f,tp=tops(I);hh=f-I.sea+1
    for z,x in np.argwhere((relief(f,3)>6)&(tp==m(P_['gr']))&(r.random(f.shape)<.3)):
        for dz_,dx_ in((0,1),(1,0),(0,-1),(-1,0)):
            Zz,Xx=z+dz_,x+dx_
            if 0<=Zz<n and 0<=Xx<n and f[Zz,Xx]<f[z,x]-5:
                c=I.v[Zz,Xx,f[z,x]-int(r.integers(2,8)):f[z,x]+1];c[c==0]=m('vine');break
    rp_=(a+2,b+R+22);I.raft(*I.w(*rp_))
    lab(I,(a,b+R+7),'Landing: shingle in the lee');lab(I,(a-side*R,b+3),'Ledge stair winds up',20);lab(I,(a,b),'High lookout');lab(I,((A[0]+B[0])/2+side*4,(A[1]+B[1])/2),'Rope bridge',int(B[3]));lab(I,arch[:2],'Sea arch: sail through');lab(I,(a,b-R),'Secret: crystal sea cave',2)
    I.view=dict(yaw=I.ang+side*r.uniform(4,14),pitch=24,light=P_['light'],zoom=.88,at=(I.w(side*6,0)[0],Hm*.47,I.w(side*6,0)[1]));return I

# ------------------------------------------------------------------ 3
ATOL=[dict(n='white sand and palms',sand='sand',gr='grass_lush',rk='calcite',tr=['palm','palm','palm','bush'],light='day'),
      dict(n='dry coral rag, sunset',sand='sandstone',gr='grass_dry',rk='terracotta_white',tr=['palm','acacia','bush'],light='sunset'),
      dict(n='jungle motus',sand='sand',gr='grass',rk='andesite',tr=['palm','jungle','palm','bush'],light='day')]
CORAL=['coral_pink','coral_blue','coral_yellow','coral_red']
def coral_atoll(seed=1,n=230):
    I=start(n,92,seed,44);r=I.r;P_=ATOL[(seed-1)%3];I.pal=P_['n'];U,W=I.U,I.W;sd=seed*17
    wu=U+10*fbm(I.X/30,I.Z/30,sd+1,3);ww=W+10*fbm(I.X/30,I.Z/30,sd+2,3);th=np.arctan2(ww*1.22,wu);q=np.hypot(wu,ww*1.22)
    p=r.uniform(0,TAU,4);wa=np.pi*r.uniform(.42,.75)*(1 if r.random()<.5 else -1)-(np.pi/2) # windward direction
    wa=-np.pi/2+r.uniform(-.7,.7);kid=r.uniform(.10,.2);R0=n*.325*(1+kid*np.cos(2*th+p[0])*.6+.10*np.cos(3*th+p[1])+.05*np.cos(5*th+p[2])-.16*np.exp(-((np.angle(np.exp(1j*(th-wa-2.3))))/.35)**2))
    e=q-R0;dw=np.abs(np.angle(np.exp(1j*(th-wa))));wind=sm(2.5,.4,dw)                    # 1 on the windward side
    # reef platform: steep outside, crest just awash, gentle sand apron into the lagoon
    lag=-7.5-2.5*fbm(U/22,W/22,sd+3,3)
    rim=-1.3+.7*fbm(U/8,W/8,sd+4,2);out=rim-42*sm(9,33,e)-2.2*sm(6,11,e);inn=rim+(lag-rim)*sm(4,26+8*wind,-e);h=np.where(e>0,out,inn)
    # spur and groove on the outer reef face
    h=h-np.where((e>7)&(e<22),2.6*np.clip(np.sin(th*52+3*fbm(U/14,W/14,sd+6,2)),0,1),0)
    # motus: islets of very different length, big ones upwind, sand cays downwind
    cs=[];a=wa+r.uniform(-.2,.2);first=True
    while a<wa+TAU-.35:
        dd=abs(np.angle(np.exp(1j*(a-wa))));l=(r.uniform(.42,.60) if first else r.uniform(.10,.36)*(1.15-.24*dd));cs.append((a+(0 if first else l),l,r.uniform(9,12)*(1.75 if first else 1.12-.22*dd),first));a+=(l if first else 2*l)+r.uniform(.10,.30)+.09*dd;first=False
    land=np.zeros(U.shape)
    for c,l,wd,f_ in cs:
        t=np.angle(np.exp(1j*(th-c)))/l;off=-3+3.5*np.sin(c*3);g=1-(np.abs(t)**2.6+((e-off+3*t*t*l*6)/wd)**2)+.42*fbm(U/11,W/11,sd+7,3);land=np.maximum(land,np.where(g>0,g*(1.35 if f_ else 1),0))
        h=np.maximum(h,np.where(g>-.9,-2.4+2.4*np.clip(g+.9,0,.9)/.9,-99))
    h=np.where(land>0,np.maximum(h,.4+4.4*np.clip(land,0,1)**.75),h)
    # the pass: one deep ship channel through the lee rim
    pa=wa+np.pi+r.uniform(-.5,.5);pd=np.abs(np.angle(np.exp(1j*(th-pa))))*q;h=np.where(e>-34,np.minimum(h,-9+10*sm(5,13,pd)+np.maximum(pd-13,0)*.7),h)
    # blue hole: a collapsed cave in the lagoon floor
    ba=r.uniform(0,TAU);bu,bw=r.uniform(8,17)*np.cos(ba),r.uniform(6,12)*np.sin(ba);bR=r.uniform(14,18);bd=np.hypot((U-bu)*r.uniform(.9,1.1),W-bw)+4.5*fbm(U/13,W/13,sd+8,3)+1.2*fbm(U/5,W/5,sd+18,2);h=np.where(bd<bR+9,np.maximum(h,-1.6-5*sm(1.5,9,np.abs(bd-bR-1.5))),h);h=np.where(bd<bR,-3-39*sm(0,2.6,bR-bd)**.6,h)
    h=shelf(I,h,.88,1.0)
    I.ground(h,P_['rk'] if P_['rk']!='andesite' else 'stone');rk=P_['rk'] if P_['rk']!='andesite' else 'stone'
    # makatea: a raised knob of old reef on the biggest motu, undercut by waves
    c0,l0=cs[0][0]+cs[0][1]*r.choice([-.66,.66]),cs[0][1];k=np.argmin(np.abs(np.angle(np.exp(1j*(th-c0))))*60+np.abs(e+0));kz,kx=np.unravel_index(k,th.shape);kx,kz=kx-n/2+.5,kz-n/2+.5;KH=r.uniform(17,23)
    for dx,dz,R,H in[(0,0,9.5,KH)]+[(r.uniform(-11,11),r.uniform(-11,11),r.uniform(5,7.5),KH*r.uniform(.4,.72)) for _ in range(3)]:
        I.sdf(lambda X,Y,Z:np.maximum(np.hypot(X-kx-dx,Z-kz-dz)-(R*(1-.16*np.clip(Y/H,0,1)**3)-3.1*np.exp(-((Y-4.4)/1.9)**2)+3.2*(vn(X/4+Y*.15,Z/4,sd+31)-.5)+1.3*np.sin(Y*1.25)),Y-H-3*(vn(X/5,Z/5,sd+32)-.5)),rk,kx+dx-16,kx+dx+16,-3,H+3,kz+dz-16,kz+dz+16)
    f=I.floor();hh=f-I.sea+1;I.skin(P_['gr'],P_['sand'],3,on=(rk,),beach=P_['sand'],beach_h=2,max_slope=1.6,bed=P_['sand'],where=(hh>-14)&((bd>bR+1)))
    # living reef: colour along the crest, bommies in the lagoon that stop one block under the surface
    f=I.floor();hh=f-I.sea+1;cn=fbm(U/6,W/6,sd+9,2);cr=(hh<=-1)&(hh>-9)&(e>1)&(e<16)&(cn>-.12)
    for i,cc in enumerate(CORAL):
        k=cr&((np.floor((vn(U/5,W/5,sd+20)*4))%4)==i)&(r.random(f.shape)<.62);patch(I,cc,k)
    nb=0
    for _ in range(400):
        a,b=r.uniform(-80,80,2);x,z=I.w(a,b);i,j=int(z+n/2),int(x+n/2)
        if not(0<=i<n and 0<=j<n) or not(-12<h[i,j]<-4.2) or e[i,j]>-9 or bd[i,j]<bR+5 or pd[i,j]<11:continue
        R=r.uniform(1.6,4.6);y0=h[i,j];ty=min(-1.6,y0+R*r.uniform(1,1.7));cc=CORAL[r.integers(4)];I.sdf(lambda X,Y,Z:np.hypot(X-x,Z-z)+1.6*(vn(X/2.2+Y,Z/2.2,sd+nb)-.5)-R*(.62+.5*np.clip((Y-y0)/(ty-y0),0,1)**2),rk,x-R*1.5,x+R*1.5,y0-1,ty,z-R*1.5,z+R*1.5)
        I.sdf(lambda X,Y,Z:np.where(vn(X*.9+Y*2,Z*.9,sd+nb+7)>.42,np.hypot(X-x,Z-z)-R*1.35,9),cc,x-R*1.5,x+R*1.5,ty-1.2,ty,z-R*1.5,z+R*1.5,False);nb+=1
        if nb>=44:break
    k=(np.abs(bd-bR-2)<2.6)&(r.random(f.shape)<.6)&(fbm(U/9,W/9,sd+19,2)>-.05);f=I.floor()
    for i,cc in enumerate(CORAL): patch(I,cc,k&((np.floor(vn(U/4,W/4,sd+21)*4)%4)==i)&(f<I.sea-1))
    # drowned passage from the hole to the open sea
    aa=np.arctan2(bw,bu)+r.uniform(-.4,.4);I.tube([(*I.w(bu,bw)[:1],-20,I.w(bu,bw)[1]),(I.w(bu+34*np.cos(aa),bw+34*np.sin(aa))[0],-17,I.w(bu+34*np.cos(aa),bw+34*np.sin(aa))[1]),(I.w(bu+112*np.cos(aa),bw+112*np.sin(aa))[0],-26,I.w(bu+112*np.cos(aa),bw+112*np.sin(aa))[1])],3.4,None)
    I.flood();f=I.floor();hh=f-I.sea+1
    plant(I,P_['tr'],.10,where=sm(-.35,.35,fbm(U/12,W/12,sd+11,2)+.25),lo=3,flat=2,gap=3,size=(.85,1.35));I.scatter('bush' if 0 else 'leaves',.02,min_h=3,on=[P_['gr']]);I.scatter('kelp',.01,where=(bd>bR),under=True,height=(1,3))
    # fisher's perch: a stilt platform over the lagoon, reached by planks from the big motu
    c=cs[0][0]-np.sign(c0-cs[0][0])*l0*.35;ring=[(np.abs(np.angle(np.exp(1j*(th-c))))<.03)&(h>0)][0];zz,xx=np.nonzero(ring);k=np.argmin(e[zz,xx]) if len(zz) else None
    if k is not None:
        x0,z0=xx[k]-n/2+.5,zz[k]-n/2+.5;l=np.hypot(x0,z0);dx,dz=-x0/l,-z0/l;x0-=dx*2;z0-=dz*2
        for i in range(0,20):
            for o in(-1,0,1): I.put(x0+dx*i-dz*o,2,z0+dz*i+dx*o,'planks')
            if i%5==4:
                for o in(-1,1):
                    for y in range(-9,2): I.put(x0+dx*i-dz*o,y,z0+dz*i+dx*o,'log',False)
        X0,Z0=x0+dx*23,z0+dz*23;I.box(X0-4,2,Z0-4,X0+4,2,Z0+4,'planks')
        for a in(-4,4):
            for b in(-4,4):
                for y in range(-10,7): I.put(X0+a,y,Z0+b,'log',False)
        for a in range(-5,6):
            for b in range(-5,6): I.put(X0+a,7+(5-max(abs(a),abs(b)))//2,Z0+b,'wheat')
        I.box(X0-2,3,Z0-2,X0+1,4,Z0-2,'planks_dark');I.put(X0+3,3,Z0+3,'lantern');I.label(X0,Z0,"Fisher's perch",6)
    pu=[(R0.mean())*np.cos(pa),(R0.mean())*np.sin(pa)/1.22];I.raft(*I.w(pu[0]*.95,pu[1]*.95));lab(I,(pu[0]*.95,pu[1]*.95),'Landing: the lee pass',0);I.label(kx,kz,'Raised reef knob, lookout');mu=(R0.mean()*np.cos(cs[0][0]),R0.mean()*np.sin(cs[0][0])/1.22);lab(I,mu,'Main motu: flat palm ground');lab(I,(bu,bw),'Blue hole, 40 deep',0);lab(I,(bu+46*np.cos(aa),bw+46*np.sin(aa)),'Secret: drowned passage out',0);lab(I,(-20,34),'Reef heads',0)
    I.view=dict(yaw=I.ang+r.uniform(-12,12),pitch=33,light=P_['light'],zoom=1.18,at=(0,2,0));return I

# ------------------------------------------------------------------ 4
MANG=[dict(n='green swamp',gr='moss',lf='leaves',lf2='leaves_acacia',ml='leaves_jungle',vine='vine',lg='log_dark',mud='mud',light='day'),
      dict(n='autumn swamp, sunset',gr='podzol',lf='leaves_autumn',lf2='leaves_acacia',ml='leaves_gold',vine='leaves_acacia',lg='log_dark',mud='mud',light='sunset'),
      dict(n='pale ghost swamp, storm',gr='grass_cold',lf='leaves_acacia',lf2='leaves_pine',ml='leaves_pale',vine='leaves_pale',lg='log_pale',mud='clay',light='storm')]
def mangrove(I,x,z,lg,lf,size=1.,vine='vine'):
    "stilt-root mangrove: arching prop roots down to the water, low spreading crown"
    r=I.r;g=max(I.at(x,z),-3);b=g+int(r.integers(2,5));h=b+int(r.integers(5,9)*size);k=int(r.integers(5,8));a0=r.uniform(0,TAU)
    for i in range(k):
        q=a0+i/k*TAU+r.uniform(-.25,.25);L=r.uniform(2.6,4.4)*size
        I.tube([(x,b+1,z),(x+np.cos(q)*L*.6,b,z+np.sin(q)*L*.6),(x+np.cos(q)*L,g-2.5,z+np.sin(q)*L)],.45,lg,False)
    lx,lz=r.uniform(-1.5,1.5,2)
    I.tube([(x,b,z),(x+lx*.4,(b+h)/2,z+lz*.4),(x+lx,h,z+lz)],.62*size,lg)
    for i in range(int(r.integers(3,5))):
        q=r.uniform(0,TAU);d=r.uniform(1.2,2.8)*size;I.ball(x+lx+np.cos(q)*d,h+r.uniform(-.8,1.2),z+lz+np.sin(q)*d,r.uniform(2.3,3.3)*size,lf,r.uniform(1.3,1.9)*size,False)
    for _ in range(3):
        q=r.uniform(0,TAU);e=3*size
        for y in range(int(r.integers(2,5))): I.put(x+lx+np.cos(q)*e,h-1-y,z+lz+np.sin(q)*e,vine,False)
def mangrove_maze(seed=1,n=220):
    I=start(n,84,seed,24);r=I.r;P_=MANG[(seed-1)%3];I.pal=P_['n'];U,W=I.U,I.W;sd=seed*19
    wu=U+13*fbm(I.X/38,I.Z/38,sd+1,3)+3.5*fbm(I.X/11,I.Z/11,sd+3,2);ww=W+13*fbm(I.X/38,I.Z/38,sd+2,3)+3.5*fbm(I.X/11,I.Z/11,sd+4,2)
    ex=r.uniform(1.08,1.3);bay=r.uniform(-.5,.5);q=np.hypot(wu/ex,ww)/(n*.335);q=q+.13*np.sin(3*np.arctan2(ww,wu)+r.uniform(0,TAU))+.10*fbm(U/26,W/26,sd+5,2)
    # heart of the swamp and the mother tree
    cu,cw=r.uniform(-14,14),r.uniform(-16,2);CR=r.uniform(20,24)
    # islets: warped cells, each one shrunk by the channels between them
    s0=r.uniform(27,32);P0=[]
    for i in range(-5,6):
        for j in range(-5,6): P0.append(((i+.5*(j%2)+r.uniform(-.33,.33))*s0,(j*.88+r.uniform(-.33,.33))*s0))
    P0=[p for p in P0 if np.hypot(p[0]-cu,p[1]-cw)>CR*.9];D=np.full(U.shape,1e9);D2=D.copy();C=np.zeros(U.shape,int)
    for i,(a,b) in enumerate(P0): d=np.hypot(wu-a,ww-b);k=d<D;D2=np.where(k,D,np.minimum(D2,d));C=np.where(k,i,C);D=np.where(k,d,D)
    edge=(D2-D)/2;hc=r.uniform(1.4,3.0,len(P0))[C];wid=r.uniform(3.6,4.9)
    h=np.where(edge>wid,np.minimum(.5+(edge-wid)*.5,hc)+.5*fbm(U/6,W/6,sd+6,2),-3.4+3.8*sm(wid-3.2,wid,edge))
    # some channels silted up: blind alleys (one in four) - never on the true route
    ang=r.uniform(-.35,.35);ent=(cu+(n*.36*ex)*np.sin(ang)*.8,cw+n*.40*np.cos(ang)+6);rt=[ent];m_=int(r.integers(4,6));sg=1 if r.random()<.5 else -1
    for i in range(1,m_): t=i/m_;rt.append((ent[0]+(cu-ent[0])*t+sg*(-1)**i*r.uniform(15,24),ent[1]+(cw+CR-ent[1])*t))
    rt.append((cu,cw+CR-4));rt.append((cu,cw));rt=curve(rt,6);bk=curve([(cu,cw),(cu-sg*30,cw-10),(cu-sg*44,cw-30),(cu-sg*50,cw-64)],6);sea_=[(rt[0][0]*1.25,n*.56)]+rt;bk2=bk+[(bk[-1][0]*1.2,-n*.56)]
    silt=(vn(C*.37,C*.71,sd+8)<.30);h=np.where((edge<=wid)&(fbm(U/17,W/17,sd+9,2)>.30),np.maximum(h,-.6),h)
    d1,p1=seg(U+2.5*fbm(U/9,W/9,sd+10,2),W+2.5*fbm(U/9,W/9,sd+11,2),sea_);d2,_=seg(U+2.5*fbm(U/9,W/9,sd+10,2),W,bk2);dr=np.minimum(d1,d2+.8);h=np.minimum(h,-4+5*sm(4.4,8,dr)+np.where(dr>8,99,0))
    dc=np.hypot(U-cu,(W-cw)*1.1)+3.2*fbm(U/9,W/9,sd+12,3);h=np.where(dc<CR,-3.8+4.2*sm(CR-6,CR,dc),h);inner=dc<CR
    # one dry hummock big enough to build on
    hu,hw=cu+sg*r.uniform(44,52),cw+r.uniform(-14,10);dh=np.hypot((U-hu)/1.15,W-hw)+3*fbm(U/11,W/11,sd+13,3);h=np.where((dh<21)&(dr>6),np.maximum(h,np.minimum(1+(21-dh)*.6,5+.8*fbm(U/14,W/14,sd+14,2))),h)
    # out to sea: mud fingers, then the shelf
    lim=sm(.97,1.10,q);h=h*(1-lim)+lim*np.minimum(h,-1.2-13*sm(1.05,1.5,q));h=np.minimum(h,-4+5*sm(5.4,9,dr)+np.where(dr>9,99,0));h=shelf(I,h,.90,1.02);I.ground(h);I.strata(['stone','tuff'],3,3)
    mix=fbm(U/7,W/7,sd+15,3);top=np.where((h>2.2-.9*mix),m(P_['gr']),m(P_['mud']));top=np.where(dh<15,m('grass' if P_['n']!='pale ghost swamp, storm' else 'grass_cold'),top);I.skin(top.astype(np.uint8),'mud',4,on=('stone','tuff'),beach=None,max_slope=3,bed='mud');f=I.floor();patch(I,'dirt',(f<I.sea)&(fbm(U/8,W/8,sd+16,2)>.15));patch(I,'gravel',(f<I.sea-2)&(dr<3.5)&(fbm(U/5,W/5,sd+17,2)>.1));I.flood()
    # mother tree: hollow, straddling the pool on arched roots a raft can sail under
    lg,lf,lf2=P_['lg'],P_['ml'],P_['ml'];w=lambda a,b,y:(I.w(cu+a,cw+b)[0],y,I.w(cu+a,cw+b)[1]);MH=r.uniform(38,48);kr=int(r.integers(7,10));a0=np.pi/2+np.pi/kr
    for i in range(kr):
        q=a0+i/kr*TAU+r.uniform(-.1,.1);L=r.uniform(14,18);y0=r.uniform(12,15);I.tube([w(2*np.cos(q),2*np.sin(q),y0+2),w(L*.45*np.cos(q),L*.45*np.sin(q),y0-1),w(L*.78*np.cos(q+.08),L*.78*np.sin(q+.08),y0*.52),w(L*np.cos(q+.12),L*np.sin(q+.12),-5)],[2.6,1.9,1.5,1.2],lg)
    tl=r.uniform(-4,4,2);I.tube([w(0,0,11),w(tl[0]*.3,tl[1]*.3,MH*.6),w(tl[0],tl[1],MH)],[5.4,3.9,3.0],lg);nb=int(r.integers(6,9))
    for i in range(nb):
        q=i/nb*TAU+r.uniform(-.3,.3);L=r.uniform(11,18);y=MH*r.uniform(.72,.98);I.tube([w(tl[0]*.8,tl[1]*.8,y-6),w(tl[0]+L*.5*np.cos(q),tl[1]+L*.5*np.sin(q),y),w(tl[0]+L*np.cos(q),tl[1]+L*np.sin(q),y+3)],[1.7,1.2,.8],lg)
        for _ in range(4): e=L*r.uniform(.6,1.15);qq=q+r.uniform(-.3,.3);c=w(tl[0]+e*np.cos(qq),tl[1]+e*np.sin(qq),y+r.uniform(2,6));I.ball(*c,r.uniform(4,6.5),lf if r.random()<.75 else lf2,r.uniform(2,3.2),False)
        for _ in range(7):
            e=L*r.uniform(.4,1.2);qq=q+r.uniform(-.35,.35);c=w(tl[0]+e*np.cos(qq),tl[1]+e*np.sin(qq),y+1)
            for k in range(int(r.integers(5,15))): I.put(c[0],c[1]-k,c[2],P_['vine'],False)
    for _ in range(5): q=r.uniform(0,TAU);e=r.uniform(0,6);c=w(tl[0]+e*np.cos(q),tl[1]+e*np.sin(q),MH+r.uniform(3,6));I.ball(*c,r.uniform(5,7),lf,r.uniform(2.5,3.5),False)
    # shrine-like hollow in the trunk with glowing fruit
    I.ball(*w(0,2,14),3.4,None,3);I.put(*w(0,0,12),'chest')
    for _ in range(16): q=r.uniform(0,TAU);e=r.uniform(4,12);I.put(*w(e*np.cos(q),e*np.sin(q),r.uniform(9,16)),'glowstone',False)
    lf,lf2=P_['lf'],P_['lf2']
    # the swamp itself: dense on the banks, open over the route
    f=I.floor();hh=f-I.sea+1;ok=(hh>=0)&(hh<=4)&(dr>9.6)&(dc>CR+3)&(dh>17);c=np.argwhere(ok&(r.random(f.shape)<.12));r.shuffle(c);used=np.zeros(f.shape,bool);thin=fbm(U/20,W/20,sd+18,2)
    for z,x in c:
        g=4 if thin[z,x]>-.25 else 7
        if used[z,x] or min(z,x)<8 or max(z,x)>n-9:continue
        used[z-g:z+g+1,x-g:x+g+1]=1;mangrove(I,x-n/2+.5,z-n/2+.5,lg,lf if r.random()<.85 else lf2,r.uniform(.8,1.3),P_['vine'])
    plant(I,'oak' if P_['lf']=='leaves' else 'gold' if P_['lf']=='leaves_autumn' else 'pale',.05,where=(dh>13)&(dh<20),lo=3,gap=5);I.scatter('leaves_acacia',.05,where=dh>14,min_h=1,max_h=4);I.scatter('kelp',.04,where=dr>5,under=True,height=(1,3))
    for i in(3,9,15):                      # lantern stakes mark the true channel
        if i<len(rt)-6:
            a,b=rt[i];x,z=I.w(a+7,b);y0=max(I.at(x,z)-1,-5)
            for y in range(int(y0),4): I.put(x,y,z,'log_pale' if lg!='log_pale' else 'log_dark')
            I.put(x,4,z,'lantern')
    I.raft(*I.w(rt[0][0],rt[0][1]-3));lab(I,(rt[0][0],rt[0][1]-3),'Landing: channel mouth',0);lab(I,rt[len(rt)//3],'Lantern stakes mark the way',0);lab(I,(cu,cw),'Mother tree over the hidden pool',int(MH));lab(I,(hu,hw),'Dry hummock: build here');lab(I,bk[len(bk)//2+2],'Back way out',0);lab(I,(cu,cw-6),'Secret: hollow in the trunk',14)
    I.route=rt;I.view=dict(yaw=I.ang+r.uniform(-10,10),pitch=31,light=P_['light'],zoom=1.08,at=(I.w(0,2)[0],10,I.w(0,2)[1]));return I

# ------------------------------------------------------------------ 5
GLAC=[dict(n='clean blue ice',b=['packed_ice','ice','packed_ice','snow','ice'],top='snow',light='day',core='stone'),
      dict(n='ash-banded ice, sunset',b=['packed_ice','ice','tuff','ice','snow','packed_ice'],top='snow',light='sunset',core='basalt'),
      dict(n='deep blue ice, night',b=['packed_ice','blue_ice','packed_ice','ice'],top='snow',light='night',core='deepslate')]
def glacier_shards(seed=1,n=210):
    I=start(n,112,seed,34);r=I.r;P_=GLAC[(seed-1)%3];I.pal=P_['n'];U,W=I.U,I.W;sd=seed*23;sg=1 if r.random()<.5 else -1
    wu=U+5*fbm(I.X/26,I.Z/26,sd+1,3)+1.3*fbm(I.X/5,I.Z/5,sd+30,2);ww=W+5*fbm(I.X/26,I.Z/26,sd+2,3)+1.3*fbm(I.X/5,I.Z/5,sd+31,2)
    # main berg behind, one great flat plate beside it, shards calving away toward the viewer
    mu,mw=sg*-20,-26;fu,fw=sg*34,-14;P0=[(mu,mw),(fu,fw)];tries=0
    while len(P0)<int(14+seed%3*2) and tries<900:
        tries+=1;a,b=r.uniform(-88,88),r.uniform(-74,84);dd=np.hypot(a-mu,b-mw);need=19+.05*dd
        if np.hypot(a/88,(b-2)/80)<1 and min(np.hypot(a-p[0],b-p[1]) for p in P0)>need and dd>33 and not(abs(a-mu-sg*4)<22 and b>mw-64 and b<mw+62) and np.hypot(a-fu,b-fw)>31:P0.append((a,b))
    N=len(P0);wt=np.array([13.,10.]+[r.uniform(-4,3) for _ in range(N-2)]);D=np.full(U.shape,1e9);D2=D.copy();C=np.zeros(U.shape,int)
    st=[(r.uniform(.85,1.2),r.uniform(0,np.pi)) for _ in P0]
    for i,(a,b) in enumerate(P0):
        e,t=st[i];u,v=wu-a,ww-b;d=np.hypot((u*np.cos(t)+v*np.sin(t))*e,(-u*np.sin(t)+v*np.cos(t))/e)-wt[i];k=d<D;D2=np.where(k,D,np.minimum(D2,d));C=np.where(k,i,C);D=np.where(k,d,D)
    cu=np.array([p[0] for p in P0])[C];cw=np.array([p[1] for p in P0])[C];far=np.hypot(cu-mu,cw-mw);gap=1.4+far*.055+1.2*fbm(U/15,W/15,sd+3,2)
    rad=np.array([99,99]+[r.uniform(9,17) for _ in range(N-2)])[C];inb=np.minimum((D2-D)/2-gap,rad-(D+wt[C]))
    inb=np.where(C==0,np.minimum(inb,31+3*fbm(U/8,W/8,sd+4,2)-np.hypot((wu-mu)*.95,(ww-mw)*1.12)),inb);inb=np.where(C==1,np.minimum(inb,30+3*fbm(U/8,W/8,sd+4,2)-np.hypot((wu-fu)*.92,(ww-fw)*1.0)),inb)
    H=r.uniform(44,56);base=np.array([H*.52,r.uniform(11,14)]+[max(4,r.uniform(8,24)*(1-.0045*np.hypot(p[0]-mu,p[1]-mw))) for p in P0[2:]])
    tx=r.uniform(-.30,.30,N);tz=r.uniform(-.30,.30,N);tx[0]=sg*-r.uniform(.78,.95);tz[0]=r.uniform(.18,.34);tx[1]=r.uniform(-.03,.03);tz[1]=.03
    top=base[C]+tx[C]*(U-cu)+tz[C]*(W-cw)+1.1*fbm(U/13,W/13,sd+5,3)*np.where(C==1,.4,1.6);top=np.where(C==0,np.minimum(top,H+3*fbm(U/6,W/6,sd+6,2)),top)
    # sastrugi and stepped fracture terraces on the main berg
    q=np.floor(top/7)*7;top=np.where(C==0,top*.45+.55*(q+7*sm(.55,1,(top-q)/7)),top);top=np.maximum(top,2.4)
    # plate mask in 3D: waterline notch, slightly flaring foot, facetted sides
    bed=-15-14*sm(.55,1.0,np.hypot(U/n*2,W/n*2))+3*fbm(U/20,W/20,sd+7,3);h=shelf(I,bed,.86,1.);I.ground(h,P_['core'])
    Y=(I.Y-I.sea).astype(np.float32);fac=(vn(U/4.5,W/4.5,sd+8)-.5)*2.6
    prof=-2.6*np.exp(-((Y-1.0)/1.7)**2)+3.5*sm(-1,-7,Y)-.045*np.maximum(Y,0)+.7*np.sin(Y*.9);M=((inb+fac)[...,None]+prof>0)&(Y<np.round(top)[...,None])&(Y>-30);I.v[M&(I.v==0)]=m('packed_ice')
    # strata tilt with each plate so the calving reads
    lay=(Y+20-(tx[C]*(U-cu)+tz[C]*(W-cw))[...,None]+2*fbm(U/30,W/30,sd+9,2)[...,None])/3.2;idx=np.floor(lay).astype(int)%len(P_['b']);ice=I.v==m('packed_ice');I.v=np.where(ice,np.array([m(a) for a in P_['b']],np.uint8)[idx],I.v)
    I.v=np.where(ice&(Y<4)&(Y>-9),np.uint8(m('blue_ice')),I.v)
    # crevasses: zigzag wedge cuts, blue inside
    def crev(pts,w,depth):
        d,p=seg(U+2*fbm(U/5,W/5,sd+40,2),W+2*fbm(U/5,W/5,sd+41,2),pts);t=np.sin(np.pi*np.clip(p,0,1))**.5;f=I.floor()-I.sea+1;ice_=np.isin(I.v,[m(a) for a in set(P_['b']+['blue_ice'])]);near=d<w*t+2.6
        z,x=np.nonzero(near&(f>3));fl_=np.maximum(f[z,x]-depth*t[z,x],1);yy=Y[None,:];wd=(w*t[z,x])[:,None]*np.clip((yy-fl_[:,None])/(f[z,x]-fl_+.1)[:,None],0,1)**.7;c=I.v[z,x];solid=ice_[z,x];cut=(d[z,x][:,None]<wd)&(yy>fl_[:,None]);wall=solid&(d[z,x][:,None]<wd+1.7)&(yy>fl_[:,None]-2)&(yy<f[z,x][:,None]-1.5);c[wall]=m('blue_ice');c[cut&solid]=0;I.v[z,x]=c
    a=r.uniform(-.5,.5)
    crev(curve([(mu-sg*4+14*k*np.sin(a)+3*(-1)**i,mw+34*k) for i,k in enumerate(np.linspace(-1,1,6))],3),2.6,H*.42)
    crev(curve([(fu+30*k,fw-7+4*(-1)**i+sg*5*k) for i,k in enumerate(np.linspace(-.95,.35,5))],3),1.7,9);crev(curve([(mu+sg*13+3*(-1)**i,mw+30*k) for i,k in enumerate(np.linspace(-1,1,6))],3),1.6,14)
    # snow on every top, bare ice where steep
    f,tp=tops(I);hh=f-I.sea+1;k=(hh>3)&(relief(f,3)<=5)&np.isin(tp,[m(a) for a in set(P_['b']+['blue_ice'])])&(fbm(U/6,W/6,sd+10,2)>-.42);z,x=np.nonzero(k);
    for d in range(2):I.v[z,x,f[z,x]-d]=m(P_['top'])
    # walk-through tunnel under the main berg, from the front pool to the back, lit by glow ice
    tp_=curve([(mu+sg*3,mw+42),(mu+sg*2,mw+22),(mu-sg*5,mw+4),(mu+sg*1,mw-14),(mu+sg*4,mw-40)],5);T=[(I.w(*p)[0],4.6+1.2*np.sin(i*.5),I.w(*p)[1]) for i,p in enumerate(tp_)];I.tube(T,[7.4]*len(T),None);f_=[(p[0],-1.6,p[2]) for p in T]
    ice_ids=[m(a) for a in set(P_['b']+['blue_ice'])];dt,pt=seg(U,W,tp_);z,x=np.nonzero(dt<10.5);c=I.v[z,x];yy=Y[None,:]+.5;k=np.isin(c,ice_ids)&(np.hypot(dt[z,x][:,None],yy-3.6)<9.4);c[k]=m('blue_ice')
    fl0=(dt[z,x][:,None]<3.2)&(Y[None,:]<=0)&(Y[None,:]>-3)&(inb[z,x][:,None]>-3);c[fl0&(c==0)]=m('packed_ice');I.v[z,x]=c
    for i in range(3,len(T)-3,3):
        for s_ in(-1,1): I.ball(T[i][0]+s_*5.5,6+2*(i%2),T[i][2]+s_*2,1.1,'sea_lantern')
    # frozen chamber off the tunnel: the secret
    kx,kz=I.w(mu-sg*17,mw+2);mx,mz=I.w(mu-sg*5,mw+4);I.ball(kx,5,kz,6.5,None,5);I.tube([(mx,3,mz),(kx,3,kz)],2.3,None);I.tube([(mx,-1,mz),(kx,-1,kz)],1.7,'packed_ice');I.ball(kx,-1.5,kz,6,'packed_ice',2)
    for _ in range(26): q=r.uniform(0,TAU);e=r.uniform(3,6.2);x_,z_=kx+e*np.cos(q),kz+e*np.sin(q);g=r.integers(1,4);[I.put(x_,y,z_,'amethyst') for y in range(1,1+g)]
    I.put(kx,1,kz,'chest')
    # brash ice, each piece awash in the water
    I.flood();nb=0
    for _ in range(500):
        a,b=r.uniform(-92,92),r.uniform(-60,94);x,z=I.w(a,b);i,j=int(z+n/2),int(x+n/2)
        if 4<i<n-5 and 4<j<n-5 and np.hypot(a,b)<n*.45 and (I.v[max(i-5,0):i+6,max(j-5,0):j+6,I.sea-1]==m('water')).all():
            R=r.uniform(1.1,3.4);rock(I,x,-.6,z,R,'packed_ice' if r.random()<.6 else 'ice',R*.62,False);zz,xx=np.ogrid[0:n,0:n];kk=(np.hypot(zz-i,xx-j)<R*1.4);s_=I.v[...,I.sea-1][kk]
            for y in(-2,-1):q=I.v[...,I.sea+y];q[(np.hypot(zz-i,xx-j)<R*.95)&(q==m('water'))]=m('blue_ice')
            nb+=1
        if nb>=30:break
    # pressure spires on the plate and a few frozen pines sheltered beside the berg
    for _ in range(int(r.integers(5,9))):
        a,b=mu+sg*r.uniform(-24,24),mw+r.uniform(-22,20);x,z=I.w(a,b);y=I.at(x,z)
        if y>8 and relief(I.floor()[int(z+n/2)-2:int(z+n/2)+3,int(x+n/2)-2:int(x+n/2)+3],3).max()<6:g=r.uniform(4,9);I.cyl(x,y-2,y+g,z,r.uniform(1.4,2.4),'packed_ice',.3)
    k=plant(I,'pine',.02,where=(np.hypot(U-fu,W-fw)>12)&(C==1)&(inb>5),lo=8,flat=2,gap=5,size=(.55,.85),on=['snow'])
    ap=(mu+sg*3,mw+50);I.raft(*I.w(ap[0]+sg*4,ap[1]+2));lab(I,ap,'Landing: brash-ice pool',0);lab(I,(mu+sg*2,mw+24),'Ice tunnel mouth',4);lab(I,(mu-sg*17,mw-6),'Tilted main berg, high lip');lab(I,(fu,fw),'Great flat plate');lab(I,(mu-sg*4,mw+12),'Blue crevasse');lab(I,(mu-sg*17,mw+6),'Secret: frozen chamber',5)
    I.view=dict(yaw=I.ang+sg*r.uniform(2,12),pitch=27,light=P_['light'],zoom=1.2,at=(I.w(0,6)[0],10,I.w(0,6)[1]));return I

# ------------------------------------------------------------------ 6
CRES=[dict(n='oak and birch meadow',gr='grass',gr2='grass_lush',tr=['oak','oak','birch'],hi=['pine','oak'],sand='sand',b=['stone','stone','andesite','stone','tuff'],hero='oak',light='day'),
      dict(n='cherry blossom',gr='grass_cherry',gr2='grass',tr=['cherry','cherry','birch'],hi=['cherry','pine'],sand='sand',b=['stone','andesite','stone','calcite'],hero='cherry',light='day'),
      dict(n='autumn wood, sunset',gr='grass_dry',gr2='grass',tr=['autumn','gold','autumn','oak'],hi=['pine','autumn'],sand='sand',b=['stone','tuff','stone','andesite'],hero='autumn',light='sunset'),
      dict(n='palm and jungle',gr='grass_lush',gr2='moss',tr=['jungle','palm','jungle'],hi=['jungle','bush'],sand='sand',b=['sandstone','stone','terracotta_white','stone'],hero='jungle',light='day')]
def crescent_bay(seed=1,n=230):
    I=start(n,104,seed,26);r=I.r;P_=CRES[(seed-1)%4];I.pal=P_['n'];sg=1 if r.random()<.5 else -1;U,W=I.U*sg,I.W;w=lambda u,v:I.w(u*sg,v);sd=seed*29
    wu=U+9*fbm(I.X/32,I.Z/32,sd+1,3)+1.5*fbm(I.X/8,I.Z/8,sd+3,2);ww=W+9*fbm(I.X/32,I.Z/32,sd+2,3)+1.5*fbm(I.X/8,I.Z/8,sd+4,2)
    # outer coast: lumpy, not round. bay: an egg bitten out of the front
    p=r.uniform(0,TAU,3);th=np.arctan2(ww+4,wu);Ro=n*.385*(1+.07*np.cos(2*th+p[0])+.06*np.cos(3*th+p[1])+.035*np.cos(5*th+p[2]));do=Ro-np.hypot(wu*.96,(ww+4)*1.04)
    bv=r.uniform(26,34);ba,bb=r.uniform(33,39),r.uniform(36,42);mouth=r.uniform(.30,.55);nar=1-mouth*.0*ww
    bq=np.hypot(wu/(ba*(1-.18*sm(20,60,ww-bv+20))),(ww-bv)/bb);db=(bq-1)*36;db=np.where(ww>bv,np.minimum(db,np.abs(wu+4)-ba*.80+6*sm(0,40,ww-bv)),db)
    # land = away from the bay and inside the coast
    lee=sm(-.2,.8,ww/60)                                                       # 1 on the sheltered side
    beach=.35+.27*np.clip(db,0,10);mead=beach+np.clip(db-10,0,14)*.16;hill=mead+np.maximum(db-36,0)*(.62+.2*fbm(U/30,W/30,sd+5,2))
    cap=15+13*np.exp(-((wu-26)/34)**2)*sm(20,-40,ww)+5*fbm(U/24,W/24,sd+6,3)+3*fbm(U/9,W/9,sd+7,2);inn=np.minimum(hill,cap)
    cl=1.9*(1-lee)+.34*lee;rough=1+.7*fbm(U/9,W/9,sd+8,3);outp=np.where(do>0,.4+do*cl*rough,-1);h=np.where((do>0)&(db>0),np.minimum(inn,outp+0),0)
    sea_b=-.4-.17*np.clip(-db,0,60);sea_o=-.6-.42*np.clip(-do,0,8)*(1+1.4*(1-lee))-.55*np.clip(-do-8,0,60);h=np.where((do>0)&(db>0),h,np.where(do<=0,np.minimum(sea_o,np.where(db<0,sea_b,0)),sea_b));h=np.maximum(h,-24)
    # flat meadow on the right: enough room for a village-size structure
    fu,fw=r.uniform(-8,8),-24+r.uniform(-5,0);mf=np.hypot((U-fu)/1.7,W-fw);k=1-sm(18,29,mf);lv=4.;h=np.where((db>6)&(do>12),h*(1-k)+k*(lv+.5*fbm(U/15,W/15,sd+9,2)),h)
    # cliff lookout on the left headland: ramp behind, sheer to bay and sea
    lu,lw=-r.uniform(55,60),r.uniform(14,24);LH=r.uniform(33,42);du,dw=U-lu+3*fbm(U/7,W/7,sd+10,2),W-lw+3*fbm(U/7,W/7,sd+11,2);an_=np.arctan2(dw,du);back=np.clip((-dw+.35*du)/(np.hypot(du,dw)+.1),-1,1);dl=np.hypot(du,dw*.9);dl=dl*(1+(.10*np.sin(9*an_+3*np.sin(2*an_+p[0]))+.05*np.sin(17*an_+p[1]))*sm(.8,.3,back));st=np.where(back>.35,.75,3.6);st=.70+3.2*sm(.80,.25,back);lk=LH+.8*fbm(U/6,W/6,sd+12,2)-np.maximum(dl-10,0)*st;tz=np.floor((lk+3*fbm(U/6,W/6,sd+33,2))/8)*8;lk=np.where((back<.8)&(dl>10.5)&(lk>2),tz+8*sm(.45,.95,(lk-tz)/8)*.95,lk);foot=(do>-5);h=np.where(foot|(lk>8),np.maximum(h,np.where(lk>0,lk,-99)),h)
    # low right headland: rocky steps, so the two horns differ
    ru,rw=r.uniform(60,66),r.uniform(26,34);dr=np.hypot((U-ru)/1.1,(W-rw)/1.5)+3*fbm(U/7,W/7,sd+13,3);h=np.maximum(h,np.where((dr<17)&(db>-4+3*np.sin(U*.7)),np.minimum(9+3*fbm(U/5,W/5,sd+14,2),(17-dr)*1.5-1),-99))
    # stream: spring on the hill, falls to a pool, wanders over the meadow into the bay
    a=r.uniform(12,24);sp=[(a+10,-66),(a+4,-54),(a+6,-46),(a-6,-34),(a+2,-24),(a-9,-15),(a-7,bv-bb+4),(a-11,bv-bb+16)];sp=curve(sp,5);hm=nd.minimum_filter(h,7);h0=[hm[int(np.clip(w(*q)[1]+n/2,0,n-1)),int(np.clip(w(*q)[0]+n/2,0,n-1))] for q in sp];lev=[];cur=99
    for v in h0: cur=min(cur,max(np.floor(v)-1,-1));lev.append(cur)
    lev=[max(x,0) if v>.9 else x for x,v in zip(lev,h0)];lev=list(np.minimum.accumulate(lev));h,wet,L=stream(I,h,[w(*q) for q in sp],lev,2.1);wet&=h>-1.5
    h=shelf(I,h,.88,1.0);I.ground(h)
    # weather side: notch, overhang and gullies in the outer cliffs
    f=I.floor();hh=f-I.sea+1;out_=(hh<=0)|(I.X**2<0);dist=nd.distance_transform_edt(~((hh<=0)&(do<14)));cut=(dist>0)&(hh>9)
    for y in range(0,5): k=cut&(dist<(3.4-abs(y-1.6)*.9+1.0*fbm(U/5,W/5,sd+15,2)));I.v[k,I.sea+y]=0
    N=I.noise3(9,5,9,2,8);k=(N>.30)&(I.v==m('stone'))&(I.Y>I.sea+4)&((dist<7)&(hh>10))[...,None];tpk=(I.Y[None,None,:]>(f-3)[...,None]);I.v[k&~tpk]=0;del N
    I.strata(P_['b'],3,5);on=tuple(set(P_['b']+['stone']))
    f=I.floor();hh=f-I.sea+1;gm=fbm(U/16,W/16,sd+16,3);T=np.where(gm>.12,m(P_['gr2']),m(P_['gr']));be=(db<11+2.5*fbm(U/8,W/8,sd+17,2))&(db>-2);T=np.where(be&(hh<=4),m(P_['sand']),T);T=np.where(wet,m('gravel'),T).astype(np.uint8)
    I.skin(T,'dirt',3,on=on,beach=P_['sand'],beach_h=1,max_slope=1.45,bed='sand');f=I.floor();patch(I,'gravel',(f<I.sea-1)&(gm>.34));I.flood();pour(I,wet,L)
    # talus under the cliffs, skerries off the weather coast
    dist2=dist;c=np.argwhere((dist<1.5)&(dist>0)&(hh>8));r.shuffle(c)
    for z,x in c[:30]:rock(I,x-n/2+r.uniform(-2,2),r.uniform(-1.2,.6),z-n/2+r.uniform(-2,2),r.uniform(1.2,2.9),P_['b'][r.integers(len(P_['b']))])
    for _ in range(4):
        q=-np.pi/2+r.uniform(-1.3,1.3);e=n*.385+r.uniform(5,11);x,z=w(e*np.cos(q),e*np.sin(q)-4);R=r.uniform(2.5,4.6);rock(I,x,0,z,R,'stone',R*1.7)
    # starter mine: a mouth in the foot of the lookout cliff facing the beach, coal and iron showing beside it
    f=I.floor();hh=f-I.sea+1;tgt=None;a_=np.array(w(lu,lw));bay=np.array(w(-4,bv-6));
    for ofs in np.linspace(-10,14,17):
        s0=np.array(w(lu,lw-ofs));g=(np.array(w(-2,lw-ofs-4))-s0);g/=np.linalg.norm(g);hs=[I.at(*(s0+g*e)) for e in range(4,48)]
        for e in range(4,40):
            if hs[e]<=4 and hs[e]>=1 and hs[max(e-7,0)]>=11:
                sc=hs[max(e-7,0)]-abs(ofs)*1.2-14*(min(hs[e+1:e+6])<1)
                if tgt is None or sc>tgt[0]:tgt=(sc,s0+g*(e+4),-g,hs[e])
                break
    if tgt is None:tgt=(0,a_+np.array(w(1,0))*18,-np.array(w(1,0)),2)
    _,m0,g,y0=tgt;cam=np.array(w(0,1));o_=-g*.65+cam*.6;g=-o_/np.linalg.norm(o_);pr=np.array([-g[1],g[0]]);y0=max(min(y0,3),1);c0=m0+g*8;BR=r.uniform(9.5,11.5);I.sdf(lambda X,Y,Z:np.sqrt(((X-c0[0])*pr[0]+(Z-c0[1])*pr[1])**2/1.35+((X-c0[0])*g[0]+(Z-c0[1])*g[1])**2*1.5+(np.maximum(Y-2,0)*.80)**2)-BR+4*(vn(X/4+Y*.12,Z/4-Y*.1,sd+61)-.5)+.9*np.sin(Y*1.1),'stone',c0[0]-18,c0[0]+18,-2,18,c0[1]-18,c0[1]+18);I.strata(P_['b'],3,5);C_=[(m0+g*e+pr*(3*np.sin(e/7)),y0+2.6-(max(e-14,0)*.3)) for e in(-6,2,11,20,29)];I.tube([(q[0],y,q[1]) for q,y in C_],[5.8,5.4,3.8,3.0,4.6],None)
    for e in np.arange(-7,17,.5):
        for z in np.arange(-2.5,3,.5):
            x_,z_=m0+g*e+pr*(3*np.sin(e/7)+z);k=I.at(x_,z_) if e<-2 else 0
            if k<=y0: I.put(x_,y0-1,z_,'gravel');I.put(x_,y0-2,z_,'stone',False)
    seen=I.v[...,1:].copy();exp_=np.zeros(I.v.shape,bool);air=(KIND[I.v]==0);exp_[1:]|=air[:-1];exp_[:-1]|=air[1:];exp_[:,1:]|=air[:,:-1];exp_[:,:-1]|=air[:,1:]
    ex_=np.argwhere(exp_&np.isin(I.v,[m(a) for a in on])&(I.Y>=I.sea+y0-1)&(I.Y<I.sea+y0+15)&(np.hypot(I.X-m0[0],I.Z-m0[1])<17)[...,None])
    for i in range(min(9,len(ex_))):                                        # veins: small clusters, only on exposed rock by the mouth
        o=ex_[r.integers(len(ex_))];mm=['blackstone','blackstone','terracotta_orange'][i%3];k=ex_[np.abs(ex_-o).sum(1)<=r.integers(2,4)];I.v[k[:,0],k[:,1],k[:,2]]=m(mm)
    I.put(*(lambda q:(q[0],y0+1,q[1]))(m0+g*8+pr*2.2),'torch',False)
    # worn track: beach, meadow edge, ramp, lookout
    tr=curve([(-14,bv-bb+2),(-30,-20),(lu+16,-26),(lu+3,-22),(lu+4,lw-14),(lu,lw)],6);I.path([w(*q) for q in tr],2.6,'path');f=I.floor();patch(I,P_['sand'],be&(f<I.sea+2)&(f>=I.sea)&~wet)
    # hero tree on the lookout with a ring of stones, then woods
    hx,hz=w(lu-1,lw-1);I.tree(hx,hz,P_['hero'],1.75);ptd,_=seg(U,W,tr);sd_,_=seg(U,W,sp)
    for q in np.linspace(0,TAU,7)[:-1]: x,z=hx+7*np.cos(q),hz+7*np.sin(q);I.put(x,I.at(x,z),z,'andesite')
    open_=(ptd>4)&(sd_>4.5)&(mf>21)&(db>13)&(np.hypot(U-lu,W-lw)>13);mine=np.hypot(I.X-m0[0],I.Z-m0[1])>14;tb=np.array(m0)-g*24;mine&=seg(I.X,I.Z,[tuple(m0),tuple(tb)])[0]>8;dens=sm(-.22,.25,fbm(U/21,W/21,sd+18,3)+.04)
    plant(I,P_['tr'],.09,where=dens*open_*mine,lo=3,hi=17,flat=3,gap=4);plant(I,P_['hi'],.05,where=dens*open_*mine,lo=16,flat=4,gap=4,size=(.8,1.1));plant(I,P_['tr'],.004,where=(mf<18)&(ptd>4)&(sd_>4)&(db>14),lo=3,gap=8)
    plant(I,'palm' if P_['hero']!='autumn' else 'bush',.012,where=(db>6)&(db<12)&(sd_>5)&mine,lo=1,hi=4,gap=6,on=[P_['sand']])
    I.scatter('leaves',.025,where=open_,min_h=4,max_h=30,on=[P_['gr'],P_['gr2']],max_slope=1.5);I.scatter(['flowers','wheat','flowers'],.10,where=(fbm(U/7,W/7,sd+19,2)>.18)&(sd_>4)&(ptd>2.5),min_h=3,max_h=8,on=[P_['gr'],P_['gr2']]);I.scatter('bamboo',.25,where=(sd_>2.6)&(sd_<4.6)&(W>-34),min_h=2,max_h=6,height=(1,3));I.scatter(['coral_pink','coral_yellow','kelp','kelp'],.06,where=(gm<-.1)&(do<8),under=True,height=(1,3))
    f,tp=tops(I);hh=f-I.sea+1;ck=(np.hypot(U-lu,W-lw)<30)&(hh>7)&np.isin(tp,[m(a) for a in on])&(relief(f,3)>=3)
    for z,x in np.argwhere(ck&(I.r.random(f.shape)<.05)):I.ball(x-n/2+.5,hh[z,x],z-n/2+.5,r.uniform(1,1.9),'leaves',1,False)
    # driftwood on the sand and the first raft, half built at the waterline
    for _ in range(9):
        a_,b_=r.uniform(-34,34),bv-bb+r.uniform(-8,4);x,z=w(a_,b_);y=I.at(x,z)
        if 1<=y<=3:q=r.uniform(0,TAU);l=r.uniform(2,4);I.tube([(x,y+.5,z),(x+l*np.cos(q),y+.6,z+l*np.sin(q))],.5,'log')
    ru_,rw_=r.uniform(-6,2),bv-bb+13;x,z=w(ru_,rw_);I.raft(x,z)
    lab(I,(ru_,rw_),'First raft floats here',0);lab(I,(-18,bv-bb-3),'Gentle beach, spawn');I.label(m0[0],m0[1],'Cave mouth, coal and iron',y0+2);I.cave=(m0,g);lab(I,(lu*sg*sg,lw) if sg>0 else (-lu*-1*-1,lw),'Cliff lookout') if 0 else I.label(*w(lu,lw),'Cliff lookout, hero tree',int(LH));I.label(*w(fu,fw),'Flat meadow for the first base');I.label(*w(*sp[12]),'Stream and falls');I.label(*w(ru,rw),'Low rocky horn');I.sp=sp
    I.view=dict(yaw=I.ang+sg*-r.uniform(4,12),pitch=31,light=P_['light'],zoom=1.2,at=(I.w(0,0)[0],8,I.w(0,0)[1]));return I
ISL=[(tidelands,'Tidelands',(3,1,2)),(sea_stacks,'Sea Stacks',(1,3,2)),(coral_atoll,'Coral Atoll',(1,2,3)),(mangrove_maze,'Mangrove Maze',(1,2,3)),(glacier_shards,'Glacier Shards',(1,2,3)),(crescent_bay,'Crescent Bay',(1,2,3))]
def check(I):
    "largest dry square with at most 3 blocks of relief, and floating single blocks"
    v=I.v;I.v=np.where(np.isin(v,[ID[a] for a in ID if a.startswith('log')]),0,v);f=I.floor();I.v=v;h=f-I.sea+1;b=0
    for k in range(9,61,2):
        if ((relief(f,k)<=3)&(nd.minimum_filter(h,k)>=1)).any(): b=k
    return b,int(h.max()),int((h>=1).sum())
def main():
    H,PL,S=[],[],[]
    for f,t,sd in ISL:
        for i,q in enumerate(sd):
            I=f(q);sub=f'{I.pal} \u00b7 {I.nx} x {I.nz}';print(t,q,'flat square, peak, dry columns:',check(I),flush=True)
            if i==0: H.append(titled(I.shot(1000,660,**I.view),t,sub));PL.append(plan(I,700,title=t))
            else: S.append(titled(I.shot(600,400,**I.view),t,f'seed {q} \u00b7 {I.pal}'))
    h=max(p.height for p in PL);PL=[p if p.height==h else p.resize((700,h)) for p in PL];grid(H,3,'small_hero.png');grid(PL,3,'small_plans.png');grid(S,4,'small_seeds.png')
if __name__=='__main__':
    import sys,time
    if len(sys.argv)<2: main()
    for nm,sd in [a.split(':') for a in sys.argv[1:]]:
        I=globals()[nm](int(sd));titled(I.shot(1000,660,**I.view),nm,f'{I.pal} \u00b7 {I.nx}').save(f'small_t_{nm}_{sd}.png')
