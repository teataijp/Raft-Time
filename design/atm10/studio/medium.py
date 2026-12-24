"""Medium islands: Volcano, The Maw, Terraces, Split Canyon, Stepping Stones, Violet Hollow. Every function takes a seed and returns an Isle
with .cam (yaw,pitch,zoom,light,at) for its best picture, .pal (palette name) and .fx (particle plumes drawn over the picture only)."""
from kit import *
from kit import _h
from PIL import ImageFilter
from scipy import ndimage as nd
import sys,math
TAU=2*math.pi;ROCK=('stone','andesite','tuff','deepslate','calcite','dripstone','basalt','blackstone','sandstone','terracotta','terracotta_orange','terracotta_yellow','terracotta_white','terracotta_brown','gravel','granite')
ROCK=tuple(a for a in ROCK if a in ID)
class Is(Isle):
    LIGHT=dict(Isle.LIGHT) # sun moved to the front left of the camera so the faces we look at are lit
    LIGHT['day']=((.62,.66,-.30),)+Isle.LIGHT['day'][1:];LIGHT['sunset']=((.80,.38,-.22),)+Isle.LIGHT['sunset'][1:];LIGHT['storm']=((.55,.75,-.25),)+Isle.LIGHT['storm'][1:];LIGHT['night']=((.50,.72,-.32),)+Isle.LIGHT['night'][1:]
    fx=()
    def box(s,x0,y0,z0,x1,y1,z1,mat,hollow=False,over=True):
        if max(abs(x0),abs(x1))<s.nx/2-1 and max(abs(z0),abs(z1))<s.nz/2-1: Isle.box(s,x0,y0,z0,x1,y1,z1,mat,hollow,over) # kit wraps boxes that leave the grid
def loc(I,a): c,s=math.cos(a),math.sin(a);return I.X*c+I.Z*s,-I.X*s+I.Z*c
def wor(a,u,w): c,s=math.cos(a),math.sin(a);return u*c-w*s,u*s+w*c
def pol(t,r): return math.cos(t)*r,math.sin(t)*r
def adiff(a,b): return np.abs((np.asarray(a)-b+math.pi)%TAU-math.pi)
def face(t,off=0): return math.degrees(t)+90+off
def warp(I,k,amp,s): return I.X+amp*fbm(I.X/k,I.Z/k,I.seed*7+s),I.Z+amp*fbm(I.X/k,I.Z/k,I.seed*7+s+50)
def ang(I,th,f,s,o=3): return fbm(np.cos(th)*f+9.3,np.sin(th)*f+4.1,I.seed*13+s,o)
def samp(I,h,x,z): return h[np.clip((np.asarray(z)+I.nz/2).astype(int),0,I.nz-1),np.clip((np.asarray(x)+I.nx/2).astype(int),0,I.nx-1)]
def dense(pts,step=3):
    p=np.asarray(pts,float);d=np.r_[0,np.cumsum(np.hypot(*np.diff(p[:,:2],axis=0).T))];n=max(2,int(d[-1]/step));t=np.linspace(0,d[-1],n+1);return np.stack([np.interp(t,d,p[:,i]) for i in range(p.shape[1])],1)
def curve(pts,step=3):
    "smooth curve through points"
    p=np.asarray(pts,float)
    for _ in range(3): q=np.empty((2*len(p)-2,p.shape[1]));q[0::2]=p[:-1]*.75+p[1:]*.25;q[1::2]=p[:-1]*.25+p[1:]*.75;p=np.r_[p[:1],q,p[-1:]]
    return dense(p,step)
def trail(I,h,pts,w=3,soft=3,hs=None,smooth=4,mono=False):
    "cut and fill a graded route into a height field. returns h, on-route mask"
    p=curve(pts);q=samp(I,h,p[:,0],p[:,1]) if hs is None else np.interp(np.linspace(0,1,len(p)),np.linspace(0,1,len(hs)),hs)
    if hs is None: q=nd.gaussian_filter1d(q,smooth,mode='nearest')
    if mono:q=np.maximum.accumulate(q)
    st=np.r_[0,np.cumsum(np.hypot(*np.diff(p[:,:2],axis=0).T))];q=(q[None]+.8*np.abs(st[:,None]-st[None])).min(1) # never steeper than a player can walk
    d,t=seg(I.X,I.Z,p);H=np.interp(t,np.linspace(0,1,len(p)),q);k=1-sm(w/2,w/2+soft,d);return h*(1-k)+H*k,d<w/2+.3
def river(I,h,pts,w,w2=None,soft=4,drop=None,end=None):
    "monotone channel. returns h with the bed cut, and (mask, level) for pour()"
    p=curve(pts);q=np.minimum.accumulate(nd.gaussian_filter1d(samp(I,h,p[:,0],p[:,1]),1.5,mode='nearest'))-(1 if drop is None else drop)
    if end is not None:q=np.maximum(q,end)
    d,t=seg(I.X,I.Z,p);L=np.round(np.interp(t,np.linspace(0,1,len(p)),q));W=(w+((w2 or w)-w)*t)/2;k=1-sm(W+1,W+1+soft,d)
    g=np.where(d<W+1.6,np.maximum(h*(1-k)+L*k,L),np.minimum(h,L+(d-W)*1.6+1));g=np.where((h<L-1)&(h>0),np.maximum(h,L-(d-W)*1.5),np.where(h<=0,h,g));m_=(d<W)&(h>-1.2);return np.where(m_,L-1,g),(m_,L)
def pour(I,ch,mat,deep=1):
    "fill a river channel; where it steps down the face becomes a fall"
    k,L=ch;Lm=np.where(k,L,999);lo=np.minimum(np.where(k,L,999),nd.minimum_filter(Lm,3));z,x=np.nonzero(k)
    for a,b in zip(z,x): I.v[a,b,max(1,int(min(lo[a,b],L[a,b]-deep)+I.sea)):int(L[a,b]+I.sea)]=m(mat)
    if mat=='water':
        for a,b in zip(z,x):
            y=int(min(lo[a,b],L[a,b]-deep)+I.sea)-1
            if y>1 and KIND[I.v[a,b,y]]==1: I.v[a,b,y]=m('clay')
def tidy(I,least=400):
    "drop floating crumbs"
    k=np.isin(KIND[I.v],(1,3));l,n=nd.label(k)
    if n>1:
        c=np.bincount(l.ravel());bad=c<least;bad[0]=False;I.v[bad[l]]=0
def dips(I,mats,a,dip,wob=3,only='stone',seed=3,thick=1.):
    "tilted strata: mats is a list of (name, thickness)"
    u,_=loc(I,a);T=np.repeat([m(n) for n,_ in mats],[max(1,round(t*thick)) for _,t in mats]).astype(np.uint8);k=np.floor(I.Y+(u*dip+fbm(I.X/50,I.Z/50,I.seed+seed)*wob)[...,None]).astype(int)%len(T);I.v=np.where(I.v==m(only),T[k],I.v)
def surf(I,f=None): f=I.floor() if f is None else f;return np.take_along_axis(I.v,f[...,None],2)[...,0]
def setsurf(I,mask,mat,depth=1):
    f=I.floor();z,x=np.nonzero(mask)
    for d in range(depth): I.v[z,x,np.maximum(f[z,x]-d,1)]=m(mat)
def plant(I,kinds,density,where=None,gap=4,lo=2,hi=999,size=(.85,1.2),steep=2,on=None):
    "trees with spacing; never on cliffs or in water"
    f=I.floor();hh=f-I.sea+1;rng=nd.maximum_filter(f,3)-nd.minimum_filter(f,3);p=density*(1. if where is None else where);top=surf(I,f);wet=nd.maximum_filter(np.take_along_axis(I.v,np.minimum(f+1,I.ny-1)[...,None],2)[...,0]==m(I.fluid),3)
    k=(I.r.random(f.shape)<p)&(hh>=lo)&(hh<=hi)&(rng<=steep)&~wet&np.isin(top,[m(a) for a in (on or ('grass','grass_lush','grass_dry','grass_cold','grass_cherry','grass_dark','podzol','moss','snow','mycelium','dirt','red_sand','sand'))])
    occ=np.zeros((I.nz//gap+2,I.nx//gap+2),bool);C=np.argwhere(k);I.r.shuffle(C);ks=[kinds] if isinstance(kinds,str) else kinds
    for z,x in C:
        a,b=z//gap+1,x//gap+1
        if occ[a-1:a+2,b-1:b+2].sum()>(1 if gap>3 else 3) or occ[a,b]:continue
        occ[a,b]=True;I.tree(x-I.nx/2+.5,z-I.nz/2+.5,ks[I.r.integers(len(ks))],I.r.uniform(*size))
def talus(I,density,mats,size=(1.2,3.2),where=None,cl=11,rad=6,lo=-3):
    "fallen boulders at the feet of cliffs"
    f=I.floor();hh=f-I.sea+1;hi=nd.maximum_filter(f,2*rad+1)-f;rng=nd.maximum_filter(f,3)-f;k=(hi>cl)&(rng<4)&(hh>=lo)&(I.r.random(f.shape)<density*(1. if where is None else where))
    for z,x in np.argwhere(k): q=I.r.uniform(*size)*I.r.uniform(.6,1);I.ball(x-I.nx/2+.5,hh[z,x]+q*.2,z-I.nz/2+.5,q,mats[I.r.integers(len(mats))],q*I.r.uniform(.6,.9))
def vines(I,density,box=None,ln=(3,9),lamp=0.,mat='vine',where=None,lo=4):
    "hang plants down cliff edges: columns next to a much lower neighbour"
    f=I.floor()
    for dz,dx in((0,1),(0,-1),(1,0),(-1,0)):
        n=np.roll(f,(-dz,-dx),(0,1));k=(f-n>7)&(f-I.sea>lo)&(I.r.random(f.shape)<density*(1. if where is None else where));k[:2]=k[-2:]=0;k[:,:2]=k[:,-2:]=0
        for z,x in np.argwhere(k):
            L=int(I.r.integers(*ln))
            for q in range(L):
                y=f[z,x]-q
                if y<=n[z,x]+1 or y<=I.sea+1 or I.v[z+dz,x+dx,y]!=0:break
                I.v[z+dz,x+dx,y]=m(mat)
            else:
                if I.r.random()<lamp: I.v[z+dz,x+dx,y]=m('lantern')
def coral(I,d=.05,where=None,mats=('coral_pink','coral_yellow','coral_blue','kelp','kelp')): I.scatter(list(mats),d,under=True,height=(1,4),where=where)
def chest(I,x,y,z): I.put(x,y,z,'chest');I.put(x+1,y,z,'lantern')
def plume(I,im,x,y,z,h,w,col,al,dx=.5,seed=0):
    "steam or smoke: game particles, painted over the picture"
    r=np.random.default_rng(seed);S=im.width/1000;u,v=I.project(x,y,z);k=I._cam[5];M=Image.new('L',im.size,0);d=ImageDraw.Draw(M);n=26
    for i in range(n):
        t=i/n;q=w*k*(.35+1.1*t)*r.uniform(.7,1.2);a=u+dx*h*k*t**1.4+r.normal(0,w*k*.3*(.4+t));b=v-h*k*t;L=Image.new('L',im.size,0);ImageDraw.Draw(L).ellipse((a-q,b-q*.8,a+q,b+q*.8),fill=int(al*(1-t)**.8));M=Image.fromarray(np.maximum(np.asarray(M),(np.asarray(M)*.75+np.asarray(L)).clip(0,al).astype(np.uint8)))
    M=M.filter(ImageFilter.GaussianBlur(5*S+w*k*.12));return Image.composite(Image.new('RGB',im.size,col),im,M)
def photo(I,W=1000,H=660,**kw):
    c=dict(yaw=35,pitch=30,light='day',zoom=1.,at=(0,None,0));c.update(I.cam);c.update(kw);yw=math.radians(c['yaw']);c['zoom']*=(I.nx*abs(math.cos(yw))+I.nz*abs(math.sin(yw)))/(1.29*max(I.nx,I.nz));im=I.shot(W,H,**c)
    for i,p in enumerate(I.fx): im=plume(I,im,*p,seed=i+I.seed)
    return im
CORR=('stone','andesite','tuff','deepslate','basalt','blackstone')

# ------------------------------------------------------------------ 1 VOLCANO
def volcano(seed=1):
    n=280;I=Is(n,150,seed,sea=24);r=I.r;X,Z=I.X,I.Z;pal=['tropical','savanna','frozen'][(seed-1)%3];I.pal=pal
    a=r.uniform(0,TAU);wind=a+math.pi+r.uniform(-.45,.45);I.wind=wind;Hr=r.uniform(84,102);Cr=r.uniform(100,110);rc=r.uniform(19,25);k=r.uniform(1.9,2.4)
    wx,wz=warp(I,30,7,1);rr=np.hypot(wx,wz);th=np.arctan2(wz,wx);C=Cr*(1+.13*np.cos(th-wind)+.20*ang(I,th,1.1,2));q=rr/C
    E=lambda t:(np.exp(-t*k)-math.exp(-k))/(1-math.exp(-k));top=Hr/E(rc/Cr);h=3+top*E(np.minimum(q,1))
    bar=np.abs(ang(I,th+rr/260,4.2,3,2));h-=(1-sm(0,.30,bar))*9*sm(.24,.4,q)*(1-sm(.72,.95,q));h+=3*fbm(X/16,Z/16,seed+4)*sm(.2,.5,q)
    # weather-side sea cliffs, seabed
    side=a+r.choice([-1,1])*r.uniform(1.2,1.6);cl=1-sm(.35,.75,adiff(th,side));h+=cl*13*sm(.6,.9,q);h=np.where(q<1,h,3-20*sm(1,1.34,q)+cl*0);h=np.where(q>1,np.minimum(h,2-26*(q-1)*3),h)
    # crater, open toward a
    Lf=Hr*r.uniform(.56,.66);u,w=loc(I,a);rim=Hr*(1+.10*ang(I,th,2.2,6)-.10*np.cos(th-a));cr=np.hypot(wx,wz);h=np.where(cr<rc*1.6,np.minimum(h,rim),h);h+=(3.5*fbm(X/8,Z/8,seed+61)+5*np.maximum(0,ridge(X/15,Z/15,seed+62)-.45))*sm(.62,.35,q);inside=Lf-2+(np.maximum(cr-rc*.62,0)/(rc*.38))**1.5*(Hr-Lf);h=np.where(cr<rc*1.25,np.minimum(h,inside),h)
    bend=r.uniform(6,14)*r.choice([-1,1]);wm=bend*np.sin(np.clip(u/Cr,0,1)*5.2);chute=Lf+2-(Lf-1)*sm(0,1,np.clip(u/(Cr*1.0),0,1)**.72);hw=8+9*np.clip(u/Cr,0,1);h=np.where(u>0,np.minimum(h,chute+np.maximum(0,np.abs(w-wm)-hw)*1.45+1.5*fbm(X/9,Z/9,seed+8)),h)
    # lava delta
    cu=float(samp(I,C,*pol(a,Cr*.9)));dx,dz=wor(a,cu*.93,float(bend*math.sin(5.2*.93)));dr=np.hypot(X-dx,Z-dz);dt=np.arctan2(Z-dz,X-dx);fan=r.uniform(30,38)*(1+.30*ang(I,dt,2.6,9,2));delta=(dr<fan)&(q>.6);h=np.where(delta,np.maximum(h,2.6+2.2*sm(1,.3,dr/fan)+1.2*fbm(X/6,Z/6,seed+3)),h)
    # cinder cone, lee shelf, bay
    ca=a+r.choice([-1,1])*r.uniform(1.0,1.35);cx,cz=pol(ca,Cr*.60);cq=np.hypot(X-cx,Z-cz);cw=r.uniform(17,21);b0=float(samp(I,h,cx,cz));cone=b0+4+np.minimum((cw-cq)*.85,(cq-1)*1.1+1)-5*sm(.5,1.3,cq/cw)*(1-sm(0,.3,np.abs(ang(I,np.arctan2(Z-cz,X-cx),3,44,2))));cin=(cone>h)&(cq<cw*1.9);h=np.where(cin,cone,h)
    sx,sz=pol(wind,Cr*.80);sq=np.hypot(X-sx+4*fbm(X/14,Z/14,5),Z-sz);sr=r.uniform(20,24);sh=float(r.integers(9,14));kk=1-sm(sr,sr+11,sq);h=h*(1-kk)+(sh+.8*fbm(X/20,Z/20,7))*kk
    ba=wind+r.choice([-1,1])*r.uniform(.42,.6);bx,bz=pol(ba,float(samp(I,C,*pol(ba,Cr*.9)))*1.04);bq=np.hypot(X-bx,Z-bz);h=np.where(bq<30,np.minimum(h,(bq-17)*.32),h)
    # climb: bay, shelf, up the lee flank to the rim beside the breach
    s=1 if (wind-ba+math.pi)%TAU-math.pi>0 else -1;P=[(bx*.86,bz*.86),(sx,sz)]
    for i in range(1,9): t=i/8;P.append(pol(wind+s*(2.0*t),Cr*(.70-.42*t**.9)))
    h,tr=trail(I,h,P,3.4,3,smooth=5)
    kk=1-sm(sr-5,sr,sq);h=h*(1-kk)+(sh+.4*fbm(X/20,Z/20,7))*kk;sp=[pol(wind-s*.25,Cr*.60),pol(wind-s*.35,Cr*.72),pol(wind-s*.22,Cr*.92),pol(wind-s*.15,Cr*1.2)];h,cr1=river(I,h,sp,3,5,end=0)
    # lava courses
    main=[wor(a,t*cu*.95,float(bend*math.sin(min(t*cu*.95/Cr,1)*5.2))) for t in np.linspace(.12,1,10)];h,lv=river(I,h,main,6,8,soft=2,end=3);arms=[]
    for j in np.linspace(-.75,.75,3)+r.uniform(-.15,.15,3): e=pol(a+j,fan.mean()*1.35);m1=pol(a+j*.6,fan.mean()*.55);h,c=river(I,h,[main[-1],(dx+m1[0],dz+m1[1]),(dx+e[0],dz+e[1])],4.5,3.2,soft=2,end=1);c=(c[0]&(delta|(dr<8)),c[1]);arms.append((c,(dx+m1[0]*1.75,dz+m1[1]*1.75)))
    I.ground(h);N=I.noise3(15,7,15,3,5);I.v[(N>.40)&(I.v==m('stone'))&(I.Y>I.sea+4)&((q>.5)&(cl>.2))[...,None]]=0
    dips(I,[('stone',4),('andesite',2),('basalt',3),('tuff',3),('deepslate',2)],a,.0,9)
    # hidden lava tube from the edge of the delta to a chamber
    ta=a+r.choice([-1,1])*r.uniform(.42,.5);e=pol(ta,float(samp(I,C,*pol(ta,Cr*.95)))*1.02);mm=pol(ta+.12,Cr*.74);c=pol(ta+.05,Cr*.52);I.tube([(e[0],2,e[1]),(mm[0],5,mm[1]),(c[0],8,c[1])],[4.2,3.4,4],None);I.ball(c[0],10,c[1],10,'obsidian',7);I.ball(c[0],10,c[1],8.5,None,5.5)
    tidy(I)
    cold=1-sm(-.25,.45,.62*np.cos(th-wind)+.5*fbm(X/20,Z/20,seed+11)-.55*sm(.45,.95,1-q)+.05);green=cold<.5
    G=dict(tropical='grass_lush',savanna='grass_dry',frozen='grass_cold')[pal];ash=np.where(fbm(X/9,Z/9,seed+21)>.12,m('gravel'),np.where(fbm(X/12,Z/12,seed+22)>-.1,m('tuff'),m('basalt')));ash=np.where(h>Hr*.72,np.where(fbm(X/7,Z/7,seed+23)>0,m('dripstone'),m('basalt')),ash);T=np.where(green,m(G),ash)
    T=np.where(cin,np.where(fbm(X/6,Z/6,3)>.2,m('dripstone'),m('terracotta_brown')),T);T=np.where(delta|((u>0)&(np.abs(w-wm)<hw*1.15)),np.where(fbm(X/5,Z/5,seed+31)>.05,m('blackstone'),m('basalt')),T)
    if pal=='frozen':T=np.where((h>30+8*fbm(X/14,Z/14,9))&~cin&(adiff(th,a)>.45)&(cr>rc),m('snow'),T)
    lee=(cold<.5)&(np.hypot(X-dx,Z-dz)>60)
    I.skin(T.astype(np.uint8),'dirt' if 0 else 'tuff',2,on=CORR,beach=None,bed='gravel',max_slope=2.0 if pal!='frozen' else 2.4)
    f=I.floor();hh=f-I.sea+1;I.v[np.nonzero((hh>0)&(hh<=2)&~delta)+(f[(hh>0)&(hh<=2)&~delta],)]=m('sand' if pal=='savanna' else 'blackstone')
    I.path(curve(P),2.6,'path');lake=cr<rc*.80;f=I.floor();fl_=lake&(f-I.sea+1<=Lf)&(u<rc*.9);z,x=np.nonzero(fl_)
    for y in range(int(Lf)-3,int(Lf)+1): I.v[z,x,I.sea+y-1]=m('lava')
    I.v[(cr<rc*.8)&(fbm(X/4,Z/4,seed+5)>.42)&fl_,I.sea+int(Lf)-1]=m('blackstone')
    pour(I,lv,'lava');[pour(I,c,'lava') for c,_ in arms];hot=nd.binary_dilation(lv[0],iterations=2)&~lv[0];setsurf(I,hot&(fbm(X/3,Z/3,2)>.15),'magma')
    y=int(I.at(cx,cz));I.solid((cq<3.6)[...,None]&(I.Y<I.sea+y+1)&(I.Y>=I.sea+y-1),'lava')
    I.flood();pour(I,cr1,'water');chest(I,c[0]+4,5,c[1]);I.put(c[0]-4,6,c[1],'magma')
    away=1-nd.binary_dilation(lv[0]|cin,iterations=7);T=dict(tropical=(['jungle','jungle','palm','oak'],.05,4),savanna=(['acacia','acacia','oak'],.022,6),frozen=(['pine'],.05,3))[pal]
    shelf=np.hypot(X-sx,Z-sz)>14;notr=1-nd.binary_dilation(tr,iterations=2);plant(I,T[0],T[1],away*lee*shelf*notr*sm(1.0,.4,h/(Hr*.62)),T[2],3,Hr*.62,steep=3);plant(I,'bush',.05,away*lee*notr,2,3,Hr*.75,steep=4)
    if pal=='tropical':coral(I,.04,where=(adiff(th,a)>.9)*1.)
    talus(I,.012,['basalt','andesite','blackstone'],where=cl)
    I.raft(*pol(ba,Cr*1.13));I.fx=[(0,Lf,0,38,10,(120,112,112),120,.55)]+[(p[0],1,p[1],24,6,(238,240,242),150,.35) for _,p in arms]
    I.cam=dict(yaw=face(a,r.choice([-1,1])*r.uniform(24,34)),pitch=25,light='sunset' if pal!='frozen' else 'day',zoom=1.27,at=(0,24,0))
    for p,t in[((bx*.9,bz*.9),'Landing: lee bay'),((sx,sz),'Building shelf'),(pol(wind+s*1.2,Cr*.45),'Rim trail'),((0,0),'Lava lake'),((cx,cz),'Cinder cone'),((dx,dz),'Lava delta'),(e,'Secret: lava tube')]:I.label(*p,t)
    return I

# ------------------------------------------------------------------ 2 THE MAW
def maw(seed=1):
    n=240;I=Is(n,118,seed,sea=26);r=I.r;X,Z=I.X,I.Z;pal=['jungle','blossom','gold birch','dark pine'][(seed-1)%4];I.pal=pal
    a=r.uniform(0,TAU);u,w=loc(I,a);Cr=r.uniform(86,93);lo=r.uniform(21,25);hi=r.uniform(50,60);R0=r.uniform(29,34);hu=r.uniform(2,10)
    wx,wz=warp(I,26,8,1);rr=np.hypot(wx,wz);th=np.arctan2(wz,wx);C=Cr*(1+.22*ang(I,th,1.2,2)+.05*np.cos(2*(th-a)));q=rr/C
    P=lo+(hi-lo)*sm(.75,-.8,u/Cr)+3*fbm(X/28,Z/28,seed+3);ra=a+r.choice([-1,1])*r.uniform(1.25,1.6);ramp=1-sm(.30,.62,adiff(th,ra))
    flute=.035*ang(I,th,9,5,2);edge=.86+flute;h=np.where(q<edge,P,np.where(q<edge+.09,P-(P*.45)*sm(edge,edge+.03,q)-P*.45*sm(edge+.045,edge+.085,q),3.5));h=np.where(q>=edge+.09,3.5-3.5*sm(edge+.09,1,q),h);g=3+(P-3)*sm(1.0,.50,q)**.9;h=h*(1-ramp)+np.minimum(h*0+P,g)*ramp;h=np.where(q>1,-24*sm(1,1.3,q),h)
    hx,hz=wor(a,-hu,r.uniform(-5,5));X2,Z2=X-hx,Z-hz;ph=np.arctan2(Z2,X2);hr=np.hypot(X2,Z2)
    fa=ra+(.62 if (ra-a+math.pi)%TAU-math.pi>0 else -.62)*.55;ft=[pol(fa,Cr*.66)];sq=np.hypot(X-ft[0][0],Z-ft[0][1])*(1+.34*fbm(X/13,Z/13,seed+71));fr=float(samp(I,h,*ft[0]));k=1-sm(15,24,sq);h=h*(1-k)+fr*k
    base=pol(ra,Cr*1.0);lip=pol(a,1);l0=(hx+math.cos(a)*(R0+13),hz+math.sin(a)*(R0+13));am=(ra+a)/2 if abs(ra-a)<4 else ra;P1=[base,pol(ra,Cr*.74),pol(ra*.6+a*.4,Cr*.66),l0]
    h,tr=trail(I,h,P1,3.4,3,smooth=6)
    kf=1-sm(14,21,sq);h=h*(1-kf)+fr*kf;falls=[a+math.pi+j for j in(-.75+r.uniform(-.15,.15),.1+r.uniform(-.2,.2),.95+r.uniform(-.15,.15))][:int(r.integers(2,4))];ch=[];spr=[]
    for t in falls:
        s0=(hx+math.cos(t)*(R0+26),hz+math.sin(t)*(R0+26));mid=(hx+math.cos(t+.14)*(R0+18),hz+math.sin(t+.14)*(R0+18));e=(hx+math.cos(t)*(R0+2),hz+math.sin(t)*(R0+2));h,c=river(I,h,[s0,mid,e],5,4,soft=3);ch.append(c);spr.append(s0)
    I.ground(h);N=I.noise3(13,9,13,3,5)
    # the hole: a bell with one ledge winding down it
    fr0=float(samp(I,h,*l0));Rb=R0*(1+.16*ang(I,ph,1.3,40,2));sgn=int(r.choice([-1,1]));f0=(sgn*(ph-a))%TAU/TAU;D=(fr0-1)/.93;led=fr0-D*f0;lw=5.5+1.6*ang(I,ph,3,41,2);y=I.Y-I.sea
    RY=(Rb[...,None]+np.where(y[None,None]>=led[...,None],lw[...,None],0)+2.2*N+np.where(y[None,None]<np.minimum(led[...,None]-2,12),1.5,0)+np.maximum(0,y-22)[None,None]*.10);hole=(hr[...,None]<RY)&(y>=0);I.v[hole]=0
    lk=np.where(hr<Rb+2,-9*sm(1,.55,hr/Rb)+2.4*sm(.80,1.0,hr/Rb),99);shore=adiff(ph,a)>.55;lk=np.where((hr<Rb+2)&~shore,-7,lk);low=(I.Y>=np.round(lk+I.sea)[...,None])&(I.Y<I.sea+1)&(hr<Rb+2)[...,None];I.v[low]=0
    # sea tunnel with a toothed mouth
    mouth=(math.cos(a)*(float(samp(I,C,*pol(a,Cr*.9)))+11),math.sin(a)*(float(samp(I,C,*pol(a,Cr*.9)))+11));inn=(hx+math.cos(a)*(R0-6),hz+math.sin(a)*(R0-6));mu,mw=(math.cos(a),math.sin(a)),(-math.sin(a),math.cos(a));mid=((mouth[0]+inn[0])/2+mw[0]*4,(mouth[1]+inn[1])/2+mw[1]*4);Lc=curve([inn,mid,mouth],4);d,t=seg(X,Z,Lc);t=np.where(hr<R0-6,2,t);Wd=9.4+5*sm(.55,1,t);roof=(14+3*sm(.55,1,t));yy=y[None,None]
    I.v[(t<=1)[...,None]&(d[...,None]<Wd[...,None]*np.sqrt(np.clip(1-(np.maximum(yy,0)/roof[...,None])**2,0,1))+.8*N)&(yy>=-8)]=0
    cut=(d<14)&(u>Cr*.97)
    for j in range(7):
        s=(j-3)/3.4;p=(mouth[0]-mu[0]*15+mw[0]*s*12,mouth[1]-mu[1]*15+mw[1]*s*12);ry=14*math.sqrt(1-s*s*.95);I.cyl(p[0],max(11.5 if abs(s)<.5 else 3,ry-r.uniform(4,8)*(1-.25*abs(s))),ry+3,p[1],.5,'stone',2.4)
    # caves off the floor, hidden room behind the widest fall
    caves=[]
    for j in range(int(r.integers(3,5))):
        t=a+math.pi+(j-1.5)*.95+r.uniform(-.2,.2)+.45;p=lambda R,y,dt=0:(hx+math.cos(t+dt)*R,y,hz+math.sin(t+dt)*R);I.tube([p(R0-1,3),p(R0+10,4),p(R0+20,3,.2)],[4.6,3.4,2.6],None);q0=p(R0+20,4,.2);I.ball(*q0,6,None,4.5);caves.append((t,q0));I.put(q0[0],0,q0[2],'shroomlight');I.put(q0[0]+2,1,q0[2]+2,'shroomlight')
    t=falls[0];yl=float(fr0-D*((sgn*(t-a))%TAU/TAU));sec=(hx+math.cos(t)*(R0+17),yl+3,hz+math.sin(t)*(R0+17));I.tube([(hx+math.cos(t)*(R0+3),yl+2,hz+math.sin(t)*(R0+3)),sec],2.4,None);I.ball(*sec,6.5,'calcite',5);I.ball(*sec,5.4,None,4)
    for (k_,L),t in zip(ch,falls):
        Le=float(L[k_].min());I.tube([(hx+math.cos(t)*(R0+9),Le-3.5,hz+math.sin(t)*(R0+9)),(hx+math.cos(t)*(R0-1),Le-3,hz+math.sin(t)*(R0-1))],[3.5,2.2],'stone',over=False)
    dips(I,[('stone',5),('andesite',2),('stone',3),('tuff',2),('calcite',1),('stone',4),('deepslate',1)],a,.10,5);tidy(I)
    G,TK=dict(jungle=('grass_lush',['jungle','jungle','oak']),blossom=('grass_cherry',['cherry','cherry','birch'])).get(pal) or {'gold birch':('grass',['gold','gold','autumn','birch']),'dark pine':('grass_dark',['pine','pine','oak'])}[pal]
    inh=hr<Rb+lw+2;TT=np.where(inh,m('moss'),np.where((fbm(X/11,Z/11,seed+9)>.38),m('podzol' if pal!='blossom' else 'moss'),m(G)));I.skin(TT.astype(np.uint8),'dirt',3,on=CORR+('calcite',),max_slope=1.6)
    I.path(curve(P1),2.6,'path');I.flood()
    ph2=np.linspace(.02,.93,60)*TAU
    for (k_,L),t in zip(ch,falls):
        pour(I,(k_,L),'water');Le=int(L[k_].min());R=R0-1.8;px,pz=hx+math.cos(t)*R,hz+math.sin(t)*R
        for s in np.arange(0,9,.5): 
            for g_ in np.arange(-1.6,1.7,.5): I.put(px+math.cos(t)*s-math.sin(t)*g_,Le-1,pz+math.sin(t)*s+math.cos(t)*g_,'water')
        I.waterfall(px,pz,Le-1,math.cos(t),math.sin(t),4);I.waterfall(px-math.cos(t),pz-math.sin(t),Le-1,math.cos(t),math.sin(t),3)
    # payoff: lit islet tree in the lake
    ix,iz=hx-math.cos(a)*3,hz-math.sin(a)*3;I.cyl(ix,-9,1,iz,9,'stone',5.5);I.cyl(ix,1,1,iz,5.4,'moss');lk=np.argwhere((hr<Rb-2)&(hr>7)&(r.random(hr.shape)<.045))
    f=I.floor()
    for z,x in lk:
        if f[z,x]<I.sea-1:I.v[z,x,min(f[z,x]+1,I.sea-2)]=m('sea_lantern')
    I.tree(ix,iz,{'jungle':'cherry','blossom':'gold','gold birch':'cherry','dark pine':'autumn'}[pal],1.9)
    for t in np.linspace(0,TAU,9)[:-1]: I.put(ix+4.2*math.cos(t),2,iz+4.2*math.sin(t),'lantern')
    chest(I,sec[0],int(sec[1]-3),sec[2]);vines(I,.10,ln=(4,14),lamp=.35,where=(hr<Rb+lw+6)*1.);vines(I,.03,where=(hr>Rb+12)*1.,ln=(3,8))
    clear=(sq>17)&(hr>Rb+lw+4)&~nd.binary_dilation(tr,iterations=2);plant(I,TK,.05,clear*sm(-.5,.35,fbm(X/24,Z/24,seed+30)),4,5,steep=2);plant(I,'bush',.03,(hr>Rb+lw+2)*np.where(sq<18,.15,1.),2,3,steep=3);plant(I,'bush',.05,(hr<Rb+2)*1.,2,2,steep=3,size=(.6,.9))
    talus(I,.02,['stone','andesite','tuff'],where=(rr>50)*1.,lo=-2);coral(I,.03,where=(rr>60)*1.)
    rk=min(1,(n/2-6)/max(abs(mouth[0]+mu[0]*12),abs(mouth[1]+mu[1]*12)));I.raft((mouth[0]+mu[0]*12)*rk,(mouth[1]+mu[1]*12)*rk,7,5);I.cam=dict(yaw=face(a,r.choice([-1,1])*r.uniform(14,24)),pitch=37,light='day',zoom=1.17,at=(0,21,0))
    for p,t in[(base,'Landing: green ramp'),(ft[0],'Building meadow'),(l0,'Ledge path begins'),((ix,iz),'Lit lake and tree'),(mouth,'Sea tunnel'),((caves[0][1][0],caves[0][1][2]),'Cave mouth'),((sec[0],sec[2]),'Secret: behind the fall')]:I.label(*p,t)
    return I

# ------------------------------------------------------------------ 3 TERRACES
def terraces(seed=1):
    n=280;I=Is(n,136,seed,sea=22);r=I.r;X,Z=I.X,I.Z;pal=['jade paddies','painted badlands','harvest gold','blossom'][(seed-1)%4];I.pal=pal;dry=pal=='painted badlands'
    a=r.uniform(0,TAU);u,w=loc(I,a);Cr=r.uniform(112,120);Ht=r.uniform(44,54);step=7 if dry else r.choice([3,4]);wx,wz=warp(I,34,9,1);rr=np.hypot(wx,wz);th=np.arctan2(wz,wx)
    C=Cr*(1+.22*ang(I,th,1.3,2)-.24*np.exp(-(adiff(th,a)/.42)**2));q=rr/C;bend=r.uniform(8,16)*r.choice([-1,1]);wc=bend*np.sin(u/42+.6)
    F=Ht*np.clip(1-q,0,1)**.80+4*fbm(X/30,Z/30,seed+3);bowl=np.exp(-((w-wc)/(15+.32*np.clip(u+45,0,200)))**2)*sm(-58,-10,u);F=F-(F-1)*.80*bowl;F=np.where(q<1,np.maximum(F,1),0);F=np.where((q<.955+.03*fbm(X/9,Z/9,2))&(adiff(th,a)>.38),np.maximum(F,step+.2),F)
    # treads with sloping feet under steep risers
    big=np.floor(F/step);fr=F/step-big;tal=.0 if not dry else .22;h=big*step+step*tal*(sm(.55,1,fr)) +2;h=np.where(q<1,h,2-23*sm(1,1.30,q));coast=(q<1)&(big<1);h=np.where(coast,1+2*sm(1,.93,q),h)
    # caprock mesas behind the bowl
    M=[];nm=int(r.integers(3,5));order=r.permutation(nm)
    for j in range(nm):
        t=a+math.pi+(j-(nm-1)/2)*r.uniform(.85,1.05);d=Cr*r.uniform(.36,.52);mx,mz=pol(t,d);R=(25,19,15,12)[int(order[j])]*r.uniform(.92,1.1);g=float(samp(I,h,mx,mz));top=g+(35,24,19,12)[int(order[j])]*r.uniform(.9,1.1);M.append((R,mx,mz,g,top))
        dq=np.hypot(X-mx,(Z-mz)*r.uniform(.8,1.2));mt=np.arctan2(Z-mz,X-mx);Rm=R*(1+.26*ang(I,mt+j,1.6,20+j,2));joint=np.abs(ang(I,mt,5,30+j,2));dd=dq-Rm+5*(1-sm(0,.16,joint));hc=np.where(dd<0,top+1.2*fbm(X/9,Z/9,j),np.where(dd<2.2,top-(top-g)*.42,g+(top-g)*.40*np.clip(1-(dd-2.2)/11,0,1)));h=np.maximum(h,np.where(dd<14,hc,-99))
        for _ in range(int(r.integers(1,4))): # hoodoos split from the cap
            t2=r.uniform(0,TAU);px,pz=mx+math.cos(t2)*(R+9),mz+math.sin(t2)*(R+9);dp=np.hypot(X-px,Z-pz);h=np.where((dp<r.uniform(2.2,3.6))&(q<.9),np.maximum(h,g+(top-g)*r.uniform(.45,.8)),h)
    M.sort(key=lambda b:-b[0]);R,mx,mz,g,top=M[0];mt=math.atan2(-mz,-mx)
    # building shelf on the shoulder of the bowl
    s=int(r.choice([-1,1]));fx_,fz_=wor(a,Cr*.18,s*Cr*.52);fq=np.hypot(X-fx_+3*fbm(X/12,Z/12,3),Z-fz_);fh=round(float(np.percentile(h[fq<19],30))/step)*step+2;fe=fq+7*ang(I,np.arctan2(Z-fz_,X-fx_),2.1,77,2)+2.5*fbm(X/6,Z/6,9);h=np.where(fe<20,np.where(h>fh,np.maximum(fh,h-np.floor(np.clip(20-fe,0,9)/1.5)*3),fh),h)
    # stream out of a spring cave in the tallest mesa, down the bowl
    src=(mx+math.cos(mt)*(R+4),mz+math.sin(mt)*(R+4));uu=float(src[0]*math.cos(a)+src[1]*math.sin(a));pts=[src]+[wor(a,t,bend*math.sin(t/42+.6)) for t in np.linspace(uu+22,Cr*1.02,8)];h,ch=river(I,h,pts,3.2,7,soft=2,end=0)
    # rock stair: bay, shelf, mesa foot, once round the mesa to the top
    b0=wor(a,Cr*.74,bend*math.sin(Cr*.74/42+.6)+s*15);P1=[b0,wor(a,Cr*.42,s*Cr*.33),(fx_,fz_),wor(a,-Cr*.12,s*Cr*.42)];t0=math.atan2(P1[-1][1]-mz,P1[-1][0]-mx);df=(t0-mt+math.pi)%TAU-math.pi;t0=mt+math.copysign(.95,df);P1.append((mx+math.cos(t0)*(R+13),mz+math.sin(t0)*(R+13)));h,t1=trail(I,h,P1,3.6,1.5,smooth=2)
    df=(t0-mt+math.pi)%TAU-math.pi;ss=-1 if df>0 else 1;arc=4.3;ww=np.linspace(0,1,14);P2=[(mx+math.cos(t0-ss*k*arc)*(R+13-11*k**.7),mz+math.sin(t0-ss*k*arc)*(R+13-11*k**.7)) for k in ww]+[(mx,mz)];e0=float(samp(I,h,*P2[0]));h,t2=trail(I,h,P2,2.6,1.2,hs=np.r_[e0+(top-e0)*ww,top]);tr=t1|t2
    h=np.where(ch[0],np.minimum(h,ch[1]-1),h);I.ground(h)
    # paddies: level pools held by turf bunds
    lev=np.round(h);mes=np.zeros(h.shape,bool)
    for R_,x_,z_,g_,_ in M: mes|=np.hypot(X-x_,Z-z_)<R_+14
    out=np.zeros(h.shape);inn=np.zeros(h.shape)
    for L in np.unique(lev[(lev>2)&(q<1)]): k=lev==L;e=nd.distance_transform_edt(lev>=L);i_=nd.distance_transform_edt(lev<=L);out[k]=e[k];inn[k]=i_[k]
    cell=th*rr/(12 if not dry else 17)+lev*.37+.15*fbm(X/8,Z/8,4);cid=np.floor(cell);cf=cell-cid;div=(cf<.12);kind=_h(cid+200,lev+50,seed)
    ok=(q<.93)&(lev>2)&~mes&~tr&~nd.binary_dilation(ch[0],iterations=2)&(fq>18)&(out>1.9)&(inn>1.3)&~div;wetz=np.exp(-((w-wc)/(38 if not dry else 26))**2)+.35*fbm(X/40,Z/40,6);wat=ok&(kind<(.62 if not dry else .8))&(wetz>(.02 if not dry else .30));crop=ok&~wat&(wetz>.05)&(kind<.9)&(not dry)
    for _ in range(6):
        f=np.where(wat,lev-1,lev);lo=nd.minimum_filter(np.where(wat,99,lev),footprint=[[0,1,0],[1,1,1],[0,1,0]]);bad=wat&(lo<lev)
        if not bad.any():break
        wat&=~bad
    l,c=nd.label(wat);sz=np.bincount(l.ravel());wat&=sz[l]>=9
    ST=dict(zip(['jade paddies','painted badlands','harvest gold','blossom'],[[('stone',3),('calcite',1),('andesite',3),('tuff',2),('calcite',2),('stone',4)],[('terracotta_orange',4),('terracotta',2),('terracotta_white',1),('terracotta_yellow',2),('terracotta',3),('terracotta_brown',1),('terracotta_orange',3),('terracotta_white',2)],[('sandstone',4),('terracotta_yellow',2),('sandstone',2),('dripstone',2),('terracotta_white',2)],[('calcite',3),('andesite',2),('stone',3),('terracotta_white',2),('andesite',1)]]))[pal]
    dips(I,ST,a,.03,4)
    # spring cave
    I.tube([(src[0]+math.cos(mt)*4,ch[1][ch[0]].max()+2,src[1]+math.sin(mt)*4),(mx+math.cos(mt)*4,ch[1][ch[0]].max()+3,mz+math.sin(mt)*4)],[3.4,3],None);cy=float(ch[1][ch[0]].max())+4;I.ball(mx,cy,mz,9,None,5.5);tidy(I)
    G,TK,dn=dict(zip(['jade paddies','painted badlands','harvest gold','blossom'],[('grass_lush',['jungle','oak','palm'],.03),('red_sand',['acacia','dead','acacia'],.006),('grass_dry',['autumn','gold','gold'],.022),('grass_cherry',['cherry','cherry','birch'],.028)]))[pal]
    on=tuple(set(CORR+tuple(a_ for a_,_ in ST)));T=np.full(h.shape,m(G),np.uint8)
    if dry:T=np.where(fbm(X/15,Z/15,seed+9)>.25,m('terracotta_orange'),T);T=np.where((bowl>.5)&(fbm(X/8,Z/8,seed+7)>-.1)&(lev>2),m('grass_dry'),T)
    I.skin(T.astype(np.uint8),'dirt' if not dry else 'red_sand',2,on=on,beach='sand' if not dry else 'red_sand',max_slope=2.6 if not dry else 3.2,bed='sand' if not dry else 'red_sand')
    f=I.floor();z,x=np.nonzero(wat);I.v[z,x,f[z,x]]=m('water');I.v[z,x,f[z,x]-1]=m('water');I.v[z,x,f[z,x]-2]=m('prismarine');rimm=nd.binary_dilation(wat,iterations=1)&~wat
    if dry:setsurf(I,rimm&(lev>2),'calcite')
    sp=wat&(kind<.17)&(r.random(wat.shape)<.35)&(not dry);z,x=np.nonzero(sp);I.v[z,x,f[z,x]+1]=m('bamboo');z,x=np.nonzero(crop);I.v[z,x,f[z,x]+1]=m('wheat' if pal!='blossom' else 'flowers');I.v[z,x,f[z,x]]=m('dirt')
    setsurf(I,t1&~wat,'path' if not dry else 'terracotta_white');setsurf(I,t2&~wat&(h<top-1)&(fbm(X/3,Z/3,5)>-.35),'gravel' if not dry else 'terracotta_white');pour(I,ch,'water');I.flood();I.sdf(lambda x,y,z:np.hypot(x-mx,z-mz)-4,'water',mx-5,mx+5,cy-6,cy-5,mz-5,mz+5);chest(I,mx-5,int(cy-4),mz)
    cl=~nd.binary_dilation(wat|crop|tr|ch[0],iterations=2)&(fq>16);plant(I,TK,dn,cl*sm(-.35,.4,fbm(X/22,Z/22,seed+2)),4,3,steep=2);plant(I,'bush',.02,cl*1.,3,3,steep=2,size=(.6,1.));vines(I,.03 if not dry else .008,ln=(2,6));talus(I,.02,[b for b,_ in ST[:3]],cl=14,where=mes*1.);coral(I,.03)
    lx,lz=wor(a,Cr*.98,bend*math.sin(Cr/42+.6)+s*9);I.raft(lx,lz);I.cam=dict(yaw=face(a,r.choice([-1,1])*r.uniform(8,20)),pitch=32,light='day',zoom=1.27,at=(0,16,0))
    for p,t in[(b0,'Landing: stream mouth'),((fx_,fz_),'Building shelf'),(wor(a,Cr*.25,bend*math.sin(Cr*.25/42+.6)),'Pools and falls'),((M[1][1],M[1][2]),'Second mesa'),((mx+math.cos(mt+.5)*(R-2),mz+math.sin(mt+.5)*(R-2)),'High mesa'),(src,'Secret: spring cave')]:I.label(*p,t)
    return I

# ------------------------------------------------------------------ 4 SPLIT CANYON
def leaner(I,x,z,dx,dz,lg,lf,L=7,q=3.):
    "a tree growing out over a cliff edge"
    y=I.at(x,z);e=(x+dx*L,y+L*.55,z+dz*L);I.tube([(x-dx*2,y-1.5,z-dz*2),(x+dx*L*.5,y+L*.15,z+dz*L*.5),e],[1.2,.9,.6],lg)
    for _ in range(3):
        a=I.r.uniform(0,TAU);I.ball(e[0]+math.cos(a)*q*.6,e[1]+I.r.uniform(-.3,1),e[2]+math.sin(a)*q*.6,q*I.r.uniform(.8,1.1),lf,q*.62,False)
    for _ in range(7):
        a,b=I.r.uniform(0,TAU),I.r.uniform(.4,1.3)*q
        for k in range(int(I.r.integers(3,8))): I.put(e[0]+math.cos(a)*b,e[1]-1-k,e[2]+math.sin(a)*b,'vine',False)
def split_canyon(seed=1):
    n=290;I=Is(n,122,seed,sea=24);r=I.r;X,Z=I.X,I.Z;pal=['autumn','savanna','jungle','taiga'][(seed-1)%4];I.pal=pal
    a=r.uniform(0,TAU);u,w0=loc(I,a);A1,A2=r.uniform(9,15),r.uniform(3,6);p1=r.uniform(0,TAU);L1=r.uniform(30,38);WC=lambda t:A1*np.sin(t/L1+p1)+A2*np.sin(t/13+p1*2);w=w0-WC(u);sd=int(r.choice([-1,1]));w=w*sd;W=lambda t,k:wor(a,t,k*sd+float(WC(t)))
    wx,wz=warp(I,32,9,1);rr=np.hypot(wx,wz);th=np.arctan2(wz,wx);Cr=r.uniform(116,124);C=Cr*(1+.20*ang(I,th,1.4,2)-.09*np.cos(2*(th-a)));q=rr/C
    HA,HB=r.uniform(50,60),r.uniform(31,37);A=w>0;dw=np.abs(w);side=np.where(A,HA,HB);bump=1+.17*fbm(X/34,Z/34,seed+4)
    cf=ang(I,th,2.3,61,3);ed=np.where(A,.50,.60)+.34*sm(-.05,.35,cf);prof=(.42+.58*sm(ed,ed-.42,q))*sm(1.0,ed,q)**.8;bay=np.exp(-(adiff(th,a+sd*r.uniform(1.2,1.9))/.30)**2);endc=np.exp(-(dw/40)**2);prof=np.maximum(prof,endc*np.where(q<.93+.05*fbm(X/9,Z/9,4),.86,0));h=3+(side*bump-3)*prof
    # soft benches so the plateaus read as bedded rock, not a dome
    bs=9.;t_=h/bs;fr=t_-np.floor(t_);hb_=(np.floor(t_)+sm(.30,.72,fr)*.92+.08*fr)*bs;bk=sm(.05,.35,fbm(X/26,Z/26,seed+15));h=h*(1-bk)+hb_*bk+1.6*fbm(X/11,Z/11,seed+16)*sm(6,14,h);h=np.where(q<1,np.maximum(h,1),2-26*sm(1,1.28,q));u8=wor(a,float(r.uniform(-.3,.3)*Cr),0);bp=wor(a+sd*r.uniform(1.3,1.85),Cr*1.04,0);bd=np.hypot(X-bp[0],Z-bp[1])*(1+.25*np.cos(2*np.arctan2(Z-bp[1],X-bp[0])+seed));h=np.minimum(h,(bd-24+15*fbm(X/20,Z/20,4)+5*fbm(X/7,Z/7,5))*.6)
    # building ground on the low half
    fu=r.uniform(-.25,.25)*Cr;fx_,fz_=W(fu,-r.uniform(50,56));fq=np.hypot(X-fx_+4*fbm(X/13,Z/13,3),Z-fz_);fh=float(samp(I,h,fx_,fz_));k=1-sm(19,30,fq);h=h*(1-k)+fh*k
    # tributary gorge on the low side: a pocket beach and the way up
    gu=fu+r.choice([-1,1])*r.uniform(34,44);g=1.2+np.maximum(-w-19,0)*.62+np.maximum(0,np.abs(u-gu-4*np.sin(w/9))-6)*2.3;h=np.where(w<0,np.minimum(h,np.maximum(g,1.2)),h)
    pr=[W(gu,-18),W(gu,-36),W(gu*.6+fu*.4,-58),(fx_,fz_)];h,tr=trail(I,h,pr,3.4,2,smooth=4)
    # stream on the high side falling into the strait
    ru=r.uniform(-.3,.3)*Cr;h,ch=river(I,h,[W(ru+16,50),W(ru+6,32),W(ru,22),W(ru,11)],3,4,soft=3);h0=h.copy()
    N=None;I.ground(h);N=I.noise3(17,8,17,3,5);y=(I.Y-I.sea)[None,None];hw=r.uniform(13,16)+3.5*fbm(u/19,np.sign(w)*3+0*u,seed+6)+0*u
    led=np.where((y>14)&(y<19),0,0);wid=hw[...,None]+np.maximum(y,0)*.05+2.6*N+2.2*(np.mod(y+2*fbm(X/40,Z/40,8)[...,None],11)<4)-1.5*(np.mod(y,17)<3)
    I.v[(dw[...,None]<wid)&(y>=-11)]=0
    # bridges
    nb=int(r.integers(2,4));bu=np.sort(np.linspace(-.46,.46,nb)+r.uniform(-.07,.07,nb))*Cr
    if abs(bu-ru).min()<13: bu=bu+np.where(np.abs(bu-ru)<13,np.where(bu>ru,14,-14),0)
    broken=int(r.integers(0,nb)) if nb==3 else -1;BR=[]
    for j,b in enumerate(bu):
        hb=float(samp(I,h0,*W(b,-18)));ha=float(samp(I,h0,*W(b,18)));tA=min(ha,hb+r.uniform(3,8));bw=r.uniform(4.2,6.5);R=hw.mean()+7;b_u=b+4*np.sin(w/11+j);v=np.clip(w/R,-1.3,1.3);tp=np.round(hb+(tA-hb)*sm(-1,1,v)+3.2*np.cos(v*1.5)-2.4*(np.abs(u-b_u)/(bw*(1+.35*np.abs(v)**2)))**2+1.0*fbm(X/4,Z/4,j+9));und=tp-3.5-r.uniform(12,17)*np.abs(v)**2.3-2*fbm(X/7,Z/7,j);on=(np.abs(u-b_u)<bw*(1+.35*np.abs(v)**2)+1.3*fbm(X/6,Z/6,j+4))&(dw<R+4)
        if j==broken:on&=(w<-3+2*fbm(X/4,Z/4,1))|(w>5+2*fbm(X/4,Z/4,2))
        und=np.maximum(und,0);I.v[on[...,None]&(y<tp[...,None])&(y>=und[...,None]+1.8*N)&(I.v==0)]=m('stone');BR.append((b,tp))
        cutb=(np.abs(u-b_u)<3)&(w>R-4)&(w<R+18);z,x=np.nonzero(cutb) # cut a way from the bridge up on to the high half
        for zz,xx in zip(z,x):
            t=int(tA+(w[zz,xx]-R+4)*.8);t=min(t,int(h0[zz,xx]));I.v[zz,xx,t+I.sea:t+I.sea+(5 if h0[zz,xx]-t>9 else 60)]=0
        if j==broken:
            for _ in range(7): c=W(b+r.uniform(-6,6),r.uniform(-5,5));I.ball(c[0],r.uniform(-6,-2),c[1],r.uniform(2,3.6),'stone',r.uniform(2,3))
    # caves: a boat grotto on the high side, dry holes higher up
    cu=float(bu[0]+bu[1])/2+r.uniform(-5,5);p=[W(cu,10),W(cu+4,27),W(cu+9,43)];I.tube([(p[0][0],1,p[0][1]),(p[1][0],1,p[1][1]),(p[2][0],2,p[2][1])],[11,11,11],None);e_=W(cu+11,51);I.ball(p[2][0],2,p[2][1],15,None,12);I.cyl(e_[0],-9,0,e_[1],8,'stone',6)
    for j in range(int(r.integers(4,7))):
        t=r.uniform(-.7,.7)*Cr;k=r.choice([-1,1]);yy=r.uniform(3,10) if r.random()<.5 else r.uniform(16,26);e0,e1,e2=W(t,k*12),W(t+3,k*23),W(t+9,k*31);I.tube([(e0[0],yy,e0[1]),(e1[0],yy,e1[1]),(e2[0],yy-1,e2[1])],[r.uniform(3,4.6),2.8,2.2],None)
    ST,G,TK,dn=dict(zip(['autumn','savanna','jungle','taiga'],[([('stone',5),('andesite',2),('tuff',3),('stone',3),('dripstone',2)],'grass',['autumn','autumn','gold','oak'],.045),([('sandstone',4),('terracotta_yellow',2),('terracotta',2),('sandstone',3),('terracotta_white',1),('terracotta_orange',3)],'grass_dry',['acacia','acacia','oak'],.016),([('stone',4),('tuff',3),('andesite',2),('deepslate',1),('stone',3)],'grass_lush',['jungle','oak','jungle'],.04),([('deepslate',4),('stone',3),('calcite',1),('andesite',3),('deepslate',2)],'grass_cold',['pine','pine','birch'],.05)]))[pal]
    dips(I,ST,a+r.uniform(-.6,.6),r.uniform(.10,.24)*r.choice([-1,1]),4);tidy(I);on=tuple(set(CORR+tuple(k for k,_ in ST)));T=np.where(fbm(X/13,Z/13,seed+9)>.36,m('podzol' if pal in('autumn','taiga') else 'moss' if pal=='jungle' else 'red_sand'),m(G))
    if pal=='taiga':T=np.where(h>40+6*fbm(X/12,Z/12,3),m('snow'),T)
    I.skin(T.astype(np.uint8),'dirt',3,on=on,max_slope=2.2,bed='gravel' if pal=='taiga' else 'sand');I.path(curve(pr),2.6,'path' if pal!='savanna' else 'terracotta_white')
    pour(I,ch,'water');I.flood();e=W(ru,0);Le=int(ch[1][ch[0]].min());K=float(hw.mean())
    for s in np.arange(-3,12,.5):
        for g_ in np.arange(-1.7,1.8,.5): c=W(ru+g_,K-3+s);I.put(c[0],Le-1,c[1],'water',False)
    for g_ in np.arange(-2,2.1,.5):
        for s in(-3,-4):
            c=W(ru+g_,K+s)
            for yy in range(0,Le): I.put(c[0],yy,c[1],'water',False)
    cl=~nd.binary_dilation(tr|ch[0],iterations=2)&(fq>17)&(dw>19);clump=sm(-.35,.35,fbm(X/22,Z/22,seed+12));plant(I,TK,dn,cl*clump*np.where(q>.85,.5,1),4,3,steep=2);plant(I,'bush',.02,cl*1.,3,3,steep=2)
    lg,lf={'autumn':('log','leaves_autumn'),'savanna':('log','leaves_acacia'),'jungle':('log','leaves_jungle'),'taiga':('log_dark','leaves_pine')}[pal];nb_=0
    for _ in range(60):
        t,k=r.uniform(-.75,.75)*Cr,r.choice([-1,1])
        if nb_>=11 or abs(t-ru)<8 or min(abs(bu-t))<10 or (k<0 and abs(t-gu)<13):continue
        for d in np.arange(25,10,-1.): # step out to the lip
            if I.at(*W(t,k*(d-1)))<I.at(*W(t,k*d))-8:
                if I.at(*W(t,k*d))>18: x0,z0=W(t,k*d);x1,z1=W(t,k*(d-4));l=math.hypot(x1-x0,z1-z0);leaner(I,x0,z0,(x1-x0)/l,(z1-z0)/l,lg,lf,r.uniform(5,8),r.uniform(2.4,3.3));nb_+=1
                break
    vines(I,.05 if pal!='savanna' else .02,ln=(3,12),where=(dw<28)*1.);talus(I,.02,[k for k,_ in ST[:3]],where=(dw>25)*1.);coral(I,.03 if pal!='taiga' else .0,where=(q>1)*1.)
    c=e_;chest(I,c[0],1,c[1]);I.put(c[0]-3,1,c[1]+1,'shroomlight');I.put(c[0]+2,1,c[1]-3,'shroomlight')
    x0,z0=W(Cr*.62,0);I.raft(x0,z0);I.cam=dict(yaw=face(a,sd*r.uniform(3,9)),pitch=36,light='day',zoom=1.27,at=(0,14,0))
    for q_,t in[(W(gu,-20),'Landing: pocket beach'),((fx_,fz_),'Building meadow'),(W(bu[0],0),'Rock bridge'),(W(bu[-1],0),'Far bridge'),(W(ru,20),'Hanging falls'),(W(cu,46),'Secret: boat grotto'),(W(Cr*.2,60),'High half')]:I.label(*q_,t)
    return I

# ------------------------------------------------------------------ 5 STEPPING STONES
def stepping_stones(seed=1):
    n,nz=290,260;I=Is(n,110,seed,sea=28,nz=nz);r=I.r;X,Z=I.X,I.Z;pal=['heath','sun coast','blossom','moor'][(seed-1)%4];I.pal=pal
    a=r.uniform(-.32,.32)+(math.pi if r.random()<.5 else 0);u,w=loc(I,a);Aw=r.uniform(38,54)*r.choice([-1,1]);ph=r.uniform(-.5,.5);S=lambda t:Aw*math.sin(t/125*2.9+ph);K=int(r.integers(6,9))
    da=a+math.pi/2*(1 if r.random()<.5 else -1)+r.uniform(-.35,.35);v,vt=loc(I,da) # scarp faces da, beds dip the other way
    wx,wz=I.X+5*fbm(X/14,Z/14,seed*7),I.Z+5*fbm(X/14,Z/14,seed*7+50);U,V=wx*math.cos(a)+wz*math.sin(a),-wx*math.sin(a)+wz*math.cos(a)
    ts=[-126];sizes=[]
    for j in range(K): sizes.append((6+10*(j/(K-1))**1.3)*r.uniform(.78,1.25))
    room=126+126-70-2*sum(sizes)*.80;gap=r.uniform(.6,1.4,K);gap=gap/gap.sum()*max(room,30);t=-126.;cs=[]
    for R,g in zip(sizes,gap): t+=R*.8+g/2;cs.append((t,S(t)+r.uniform(-7,7),R));t+=R*.8+g/2
    HR=r.uniform(38,42);hc=(88,S(88)*.8,HR);HH=r.uniform(42,50);sp,pp=seg(U,V,[(c[0],c[1]) for c in cs]+[hc[:2]]);h=-27+23.5*(1-sm(14,46,sp+6*fbm(X/20,Z/20,seed+3)))
    B=[]
    for _ in range(int(r.integers(9,15))): # stray skerries off the line
        j=r.integers(0,K);e=wor(a,cs[j][0]+r.uniform(-16,16),cs[j][1]+r.choice([-1,1])*r.uniform(20,40));q_=np.hypot(wx-e[0],wz-e[1])/r.uniform(2.5,6);top_=r.uniform(-1,6);h=np.maximum(h,np.where(q_<1,top_-1.5*q_,-1.5-26*sm(1,5,q_)))
    for j,(cu,cw,R) in enumerate(cs+[hc]):
        big=j==K;x0,z0=wor(a,cu,cw);dx,dz=wx-x0,wz-z0;vv=dx*math.cos(da)+dz*math.sin(da);tt=-dx*math.sin(da)+dz*math.cos(da);el=r.uniform(1.0,1.45) if not big else 1.05;tt=tt/el;rad=np.hypot(vv,tt);t_=np.arctan2(tt,vv);Rm=R*(1+.24*ang(I,t_+j,1.7,j,2));qq=rad/Rm;Hj=HH if big else R*r.choice([.45,.8,1.0,1.35])*r.uniform(.9,1.1)+2
        crest=.52;pv=np.clip((vv/Rm+1)/(1+crest),0,1)**(.85 if big else 1.05);shp=2.2+(Hj-2)*pv*(1-.55*np.clip(np.abs(tt)/Rm,0,1)**2);sc=sm(1.0,.90,qq) # cliff on the scarp edge, slope on the lee
        crk=1+.16*ang(I,t_,4,70+j,2)+(.10*(1-sm(0,.22,np.abs(ang(I,t_,3.2,90+j,2)))) if big else 0);qq=qq*crk;isl=np.where(vv/Rm>-.15,np.where(qq<.96,shp,-3-25*sm(1,1.7,qq)),np.where(qq<1,1+(shp-1)*sm(1,.72,qq),1-29*sm(1,2.1,qq)));h=np.maximum(h,isl);B.append((x0,z0,Rm,Hj,qq,vv,R))
    # building ground on the headland's back
    hx,hz,Rm,_,hq,hv,_=B[-1];fx_,fz_=hx-math.cos(da)*HR*.20,hz-math.sin(da)*HR*.20;fq=np.hypot(X-fx_+3*fbm(X/11,Z/11,3),Z-fz_);fh=float(samp(I,h,fx_,fz_));k=1-sm(16,22,fq);h=h*(1-k)+fh*k
    # bars and shallows between
    line=[(c[0],c[1]) for c in cs]+[(hc[0],hc[1])];gaps=[]
    for j in range(K):
        (u0,w0),(u1,w1)=line[j],line[j+1];md=((u0+u1)/2+r.uniform(-3,3),(w0+w1)/2+r.uniform(-9,9));d,p=seg(U,V,curve([(u0,w0),md,(u1,w1)],4));dry=r.random()<.58;lvl=1.9 if dry else -1.4;bw=r.uniform(3.5,6.5);bar=lvl-np.maximum(d-bw,0)**1.25*.30;h=np.maximum(h,np.where(d<30,bar,-99));gaps.append((dry,u0,w0,u1,w1,md))
    way=[wor(a,*g) for g in line[1:-1]]
    h,tr=trail(I,h,[wor(a,*line[-2]),(hx-math.cos(da)*HR*.75,hz-math.sin(da)*HR*.75),(fx_,fz_),(hx+math.cos(da)*HR*.42,hz+math.sin(da)*HR*.42)],3.4,3,smooth=4);k=1-sm(16,21,fq);h=h*(1-k)+fh*k
    I.ground(h);N=I.noise3(13,8,13,3,5)
    dipm=.42;bed=np.mod(I.Y-I.sea+(v*(-dipm)+2.5*fbm(X/45,Z/45,seed+2))[...,None],9)
    # hard beds stand out as fins on the scarps
    f=np.round(h)[...,None];dv=nd.distance_transform_edt(h>0)[...,None];I.v[(dv<1.6+2.2*np.clip(N+.35,0,1))&(bed<2.2+2*N)&(N>-.05)&(I.Y>I.sea)&(I.Y<f+I.sea-2)&(f>6)]=0
    # keyhole arch through the prow, stack beyond
    da2=da;ax,az=hx+math.cos(a)*HR*.80,hz+math.sin(a)*HR*.80;I.sdf(lambda x,y,z:np.hypot(((x-ax)*math.cos(a)+(z-az)*math.sin(a))/6.5,(y-2)/19)-1-.12*np.sin(y/3),None,ax-60,ax+60,0,24,az-60,az+60)
    sx,sz=hx+math.cos(a)*HR*.35+math.cos(da)*HR*1.32,hz+math.sin(a)*HR*.35+math.sin(da)*HR*1.32;I.sdf(lambda x,y,z:np.hypot(x-sx+y*.06,z-sz)-(7.5-.10*y+1.3*np.sin(np.arctan2(z-sz,x-sx)*3+y/6)+1.0*np.sin(y*.7)),'stone',sx-14,sx+14,-18,HH*r.uniform(.55,.75),sz-14,sz+14)
    # blowhole grotto in a middle islet
    gi=max(range(K-3,K),key=lambda j:B[j][6]);gx,gz=B[gi][0],B[gi][1];gh=float(samp(I,h,gx,gz));I.ball(gx,1,gz,min(B[gi][6]*.62,11),None,max(4,min(gh-3,8)));I.cyl(gx,1,gh+3,gz,2.6,None);ex=(gx+math.cos(da)*B[gi][6]*1.4,gz+math.sin(da)*B[gi][6]*1.4);I.tube([(gx,0,gz),(ex[0],0,ex[1])],[3.2,3.8],None)
    ST=dict(zip(['heath','sun coast','blossom','moor'],[[('stone',3),('andesite',2),('deepslate',1),('stone',2),('calcite',1)],[('sandstone',4),('terracotta_yellow',2),('sandstone',2),('terracotta_white',1)],[('calcite',3),('stone',2),('andesite',3),('calcite',1)],[('deepslate',3),('tuff',2),('stone',2),('basalt',2)]]))[pal]
    u2,_=loc(I,da);T=np.repeat([m(x) for x,_ in ST],[y for _,y in ST]).astype(np.uint8);kk=np.floor(I.Y-I.sea+(v*(-dipm)+2.5*fbm(X/45,Z/45,seed+2))[...,None]).astype(int)%9 if sum(y for _,y in ST)==9 else 0;I.v=np.where(I.v==m('stone'),T[kk],I.v);tidy(I,300)
    G,TK=dict(zip(['heath','sun coast','blossom','moor'],[('grass_cold',['pine','birch']),('grass_dry',['palm','palm','acacia']),('grass_cherry',['cherry','birch']),('grass_dark',['pine','dead'])]))[pal];on=tuple(set(CORR+tuple(x for x,_ in ST)));T=np.full(X.shape,m(G),np.uint8);T=np.where(fbm(X/8,Z/8,seed+5)>.42,m('moss' if pal!='sun coast' else 'sand'),T)
    I.skin(T.astype(np.uint8),'dirt',2,on=on,max_slope=1.9,beach_h=2);I.flood();setsurf(I,tr&(h>2),'path')
    # flat rocks to hop where the bar is drowned
    for d,u0,w0,u1,w1,md in gaps:
        if d:continue
        for p in curve([(u0,w0),md,(u1,w1)],4.2):
            x,z=wor(a,p[0]+r.uniform(-.8,.8),p[1]+r.uniform(-.8,.8))
            if I.at(x,z)<=0: I.cyl(x,-7,int(r.integers(0,2)),z,r.uniform(1.5,2.1),ST[0][0],r.uniform(1.1,1.6))
    lee=~nd.binary_dilation(tr,iterations=2)&(fq>13);plant(I,TK,.022,lee*sm(-.2,.4,fbm(X/16,Z/16,seed+6)),4,4,steep=2);plant(I,'bush',.035,lee*1.,2,3,steep=2,size=(.5,.9));I.scatter(['flowers'],.05,where=sm(.1,.4,fbm(X/12,Z/12,seed+8)),min_h=4,max_slope=1,on=(G,))
    talus(I,.035,[x for x,_ in ST[:2]],cl=8,where=(h<4)*1.,size=(1,2.6));coral(I,.05 if pal not in('moor',) else .02,where=(h>-9)*1.);chest(I,gx+math.cos(a)*5,I.at(gx+math.cos(a)*5,gz+math.sin(a)*5) if I.at(gx+math.cos(a)*5,gz+math.sin(a)*5)<3 else 0,gz+math.sin(a)*5);I.put(gx-3,-4,gz,'sea_lantern');I.put(gx,-4,gz+3,'sea_lantern')
    lx,lz=wor(a,cs[0][0]+4,cs[0][1]+18);I.raft(lx,lz);side=1 if math.sin(da-a-math.pi)>0 else -1;I.cam=dict(yaw=face(a+math.pi,side*r.uniform(38,50)),pitch=31,light='day',zoom=1.36,at=(0,8,0))
    for p,t in[(wor(a,cs[0][0],cs[0][1]),'Landing: first skerry'),(wor(a,*gaps[1][5]) ,'Bar or stepping rocks'),((gx,gz),'Secret: blowhole grotto'),((fx_,fz_),'Building ground'),((ax,az),'Keyhole arch'),((hx+math.cos(da)*HR*.5,hz+math.sin(da)*HR*.5),'Headland lookout'),((sx,sz),'Stack')]:I.label(*p,t)
    return I

# ------------------------------------------------------------------ 6 THE SUNDERED GEODE
def crystal(I,p,d,L,R,mats):
    "six sided prism with a pointed end, growing from p along d; facets take turns through mats"
    p=np.asarray(p,float);d=np.asarray(d,float);d/=np.linalg.norm(d);e=np.cross(d,[.3,1,.2]);e/=np.linalg.norm(e);g=np.cross(d,e);q=L+R+2;lo,hi=np.minimum(p,p+d*L)-R-2,np.maximum(p,p+d*L)+R+2
    i0,i1=max(0,int(lo[2]+I.nz/2)),min(I.nz,int(hi[2]+I.nz/2)+1);j0,j1=max(0,int(lo[0]+I.nx/2)),min(I.nx,int(hi[0]+I.nx/2)+1);k0,k1=max(1,int(lo[1]+I.sea)),min(I.ny,int(hi[1]+I.sea)+1)
    if i0>=i1 or j0>=j1 or k0>=k1:return
    z,x,y=np.meshgrid(np.arange(i0,i1)-I.nz/2+.5,np.arange(j0,j1)-I.nx/2+.5,np.arange(k0,k1)-I.sea+.5,indexing='ij');x,y,z=x-p[0],y-p[1],z-p[2];t=x*d[0]+y*d[1]+z*d[2];A=x*e[0]+y*e[1]+z*e[2];B=x*g[0]+y*g[1]+z*g[2]
    an=np.arctan2(B,A);k=np.floor((an+math.pi)/TAU*6).astype(int)%6;hx_=np.hypot(A,B)*np.cos((an+math.pi)%(TAU/6)-TAU/12);rad=np.minimum(R,(L-t)/1.5);M=(hx_<rad)&(t>-1)&(t<L);S=I.v[i0:i1,j0:j1,k0:k1];S[M]=np.array([m(mats[c%len(mats)]) for c in range(6)],np.uint8)[k][M]
def geode(seed=1):
    n=236;I=Is(n,128,seed,sea=22);r=I.r;X,Z=I.X,I.Z
    pal=['amethyst','citrine','ice diamond','sea jade'][(seed-1)%4];I.pal=pal
    CM,BA,G,TK=dict(zip(['amethyst','citrine','ice diamond','sea jade'],[(['purpur','amethyst','purpur','purpur','amethyst','purpur'],['calcite','terracotta_white','purpur','calcite','andesite'],'grass',['birch','oak','cherry']),(['gold','terracotta_yellow','gold','glowstone','terracotta_yellow','gold'],['calcite','terracotta_yellow','sandstone','terracotta_orange','calcite'],'grass_dry',['acacia','gold','oak']),(['diamond','packed_ice','blue_ice'],['calcite','packed_ice','quartz','blue_ice','calcite'],'grass_cold',['pine','pine','birch']),(['prismarine_brick','verdigris','prismarine_brick','sea_lantern','verdigris','prismarine'],['calcite','prismarine','quartz','prismarine_dark','calcite'],'grass_lush',['jungle','palm','oak'])]))[pal]
    lamp={'amethyst':'amethyst','citrine':'glowstone','ice diamond':'sea_lantern','sea jade':'sea_lantern'}[pal];a=r.uniform(0,TAU);u,w=loc(I,a);Cr=r.uniform(88,94);wx,wz=warp(I,28,8,1);rr=np.hypot(wx,wz);th=np.arctan2(wz,wx);C=Cr*(1+.20*ang(I,th,1.4,2));bay=np.exp(-(adiff(th,a)/.38)**2);C=C*(1-.12*bay);q=rr/C
    gu=-r.uniform(14,22);gx,gz=wor(a,gu,r.uniform(-7,7));Rx,Ry,Rz=r.uniform(47,53),r.uniform(56,66),r.uniform(43,50);cy=r.uniform(9,14);tilt=r.uniform(-.16,.16);gu_,gw_=loc(I,a);gu_=gu_-gu;gw_=gw_-(gx*-math.sin(a)+gz*math.cos(a));y=(I.Y-I.sea+.5)[None,None]
    gr=np.sqrt((gu_/Rx)**2+(gw_/Rz)**2);h=3+7*sm(1,.55,q)+2.5*fbm(X/20,Z/20,seed+3)*sm(1,.8,q)
    bank=sm(1.55,.98,gr+.10*fbm(X/14,Z/14,seed+4))*(9+22*sm(-.1,-.9,np.cos(np.arctan2(gw_,gu_))));h=h+bank;h=h*(1-bay*sm(20,60,gu_)*.0);h=np.where(q<1,h,2-24*sm(1,1.3,q))
    wsd=int(r.choice([-1,1]));fa=a+wsd*r.uniform(1.45,1.75);fx_,fz_=pol(fa,Cr*.70);fq=np.hypot(X-fx_+3*fbm(X/11,Z/11,3),Z-fz_);k=1-sm(16,25,fq);h=h*(1-k)+7*k
    # inlet that reaches the mouth of the geode
    ip=[wor(a,Cr*1.15,r.uniform(-8,8)),wor(a,Cr*.72,r.uniform(-9,9)),wor(a,gu+Rx*.62,0)];d,t=seg(X,Z,curve(ip));iw=13-7*t;h=np.minimum(h,np.maximum(-6,-6+np.maximum(d-iw+4+6*fbm(X/11,Z/11,seed+19),0)*(.62+.3*fbm(X/19,Z/19,seed+18))));I.ground(h);N=I.noise3(18,14,18,3,5)
    U=gu_[...,None]-tilt*(y-cy);V=gw_[...,None];ry=(y-cy)/Ry;D=np.sqrt((U/Rx)**2+(V/Rz)**2+ry**2);D=D+.050*N;dep=(1-D)*50 # blocks below the skin
    Vz=V/9+seed;tri=np.abs(Vz-np.floor(Vz)-.5)*2;zig=5*tri+4*np.abs(((y/13+V/31)%1)-.5)*2+5*N;front=U-(16-.30*(y-cy)+zig) # broken face, leaning out at the top
    cw=6*np.sin(y/9+seed)+3*np.sin(y/4.3);crack=(np.abs(V-cw-.12*U*wsd)<1.2+.022*np.maximum(y,0)+1.0*N)&(y>17)&(U>-2) # split running back over the crown
    th_=16+3*N;shell=(dep>0)&(dep<th_)&(y>-8);keep=shell&(front<0)&~crack
    cave=(dep>=th_)&(front<1e9)&(y>=3.0);I.v[cave|((dep>0)&(front>=0)&(y>=np.maximum(h,0)[...,None]+1))]=0
    L=np.select([dep<7.5,dep<9.3,dep<10.8,dep<12.2,dep<13.2,dep<14.2],[m('stone')]+[m(b) for b in BA],m(CM[0])).astype(np.uint8);o=keep&((y>h[...,None]*0-6));I.v[o]=L[o]
    # floor: crystal pool and beach inside
    fl=gr<.68;I.v[fl[...,None]&(y>3)&(y<4)&(dep>=th_)]=0
    pool=np.hypot((gu_-Rx*.02)/(Rx*.40),gw_/(Rz*.36))+.16*fbm(X/8,Z/8,7);fh=np.where(pool<1,-5+4*pool**2,2.0+1.5*np.clip(pool-1,0,1));ins=(gr<.72)&(gu_<18);z,x=np.nonzero(ins)
    for a_,b_ in zip(z,x):
        if D[a_,b_,I.sea+4]<.72: f_=int(round(fh[a_,b_]));I.v[a_,b_,I.sea+f_:I.sea+5]=0;I.v[a_,b_,I.sea+f_-1]=m('calcite' if pool[a_,b_]>=1 else CM[0])
    ch=(np.abs(gw_-2*np.sin(gu_/6))<6)&(gu_>4)&(gu_<Rx*.75);I.v[ch[...,None]&(y>-4)&(y<5)]=0 # raft channel into the pool
    # ledge climbing the agate wall to a window, then a notch over the shell to the crown
    ph=np.arctan2(V,U);s=wsd;t0=1.05;f0=((ph*s-t0)%TAU);span=TAU-2*t0-.9;yl=2+f0/span*30;ok=(f0<span)&(front<-3);led=ok&(dep>12.5)&(dep<23+2*N)&(y<=yl)&(y>yl-2.2-np.maximum(0,(20-dep))*.5);I.v[led]=m('calcite');I.v[ok&(dep>11.5)&(dep<24)&(y>yl)&(y<yl+5)]=0
    wa=s*(t0+span);yw=32.;fr=math.sqrt(max(.05,1-((yw-cy)/Ry)**2));P=lambda k,yy,da=0.:wor(a,gu+tilt*(yy-cy)+math.cos(wa+da)*Rx*fr*k,(gx*-math.sin(a)+gz*math.cos(a))+math.sin(wa+da)*Rz*fr*k)
    c0,c1=P(.60,yw),P(1.12,yw);I.tube([(c0[0],yw+2,c0[1]),(c1[0],yw+2.6,c1[1])],[3,3.4],None)
    g0=((ph*-s+wa*s)%TAU);sp2=2.6;y2=yw+(g0/sp2)*(Ry+cy-yw-6);n2=(g0<sp2)&(dep>-4)&(dep<5.2)&(y>y2)&(y<y2+5);I.v[n2&(I.v!=0)]=0
    top_=np.array(gu),
    # the piece that fell: a cup lying in the bay, layers and crystals showing
    pu,pw=Cr*r.uniform(.62,.72),-wsd*r.uniform(24,32);px,pz=wor(a,pu,pw);Rp=r.uniform(17,21);py=r.uniform(9,12);ta=a-wsd*r.uniform(.1,.7);nx,nz_=math.cos(ta)*.72,math.sin(ta)*.72;dx,dy,dz=X[...,None]-px,y-py,Z[...,None]-pz;dd=np.sqrt(dx**2+(dy*1.05)**2+dz**2)+1.3*N;cutp=dy*.9+dx*nx+dz*nz_+3*np.abs(((np.arctan2(dz,dx)*4)%1)-.5)*2
    dp=(Rp-dd);k=(dp>0)&(cutp<2);Lp=np.select([dp<3.5,dp<4.6,dp<5.6,dp<6.6],[m('stone'),m(BA[0]),m(BA[1]),m(BA[2])],m(CM[0])).astype(np.uint8);I.v[k&(dp<7.6)]=Lp[k&(dp<7.6)];I.v[k&(dp>=7.6)]=0;I.v[(dp>0)&(cutp>=2)&(y>0)]=0
    wv=wor(a,2,wsd*(Rp+9));I.tube([(px,1,pz),(px+wv[0],1,pz+wv[1])],[2.6,3.6],None) # tide gap toward the inlet
    dips(I,[('stone',4),('andesite',2),('tuff',3),('deepslate',1),('stone',3)],a,.2,6);tidy(I,250)
    # crystals: great, middle, small, all pointing at the heart
    cs=0;rngs=[(4,(24,33),(4.2,5.6)),(16,(12,19),(2.4,3.4)),(60,(5,10),(1.2,2.0))];big=[]
    for cnt,Lr,Rr in rngs:
        for _ in range(cnt):
            for _t in range(12):
                p_=r.uniform(1.0,TAU-1.0);el=r.uniform(-.12,.95) if Lr[0]<20 else r.uniform(-.10,.30);yy=cy+Ry*.68*math.sin(el);if_=math.cos(el)*.70;U0,V0=Rx*if_*math.cos(p_),Rz*if_*math.sin(p_);on_led=abs(yy-(2+((p_*s-t0)%TAU)/span*30))<(5 if Lr[0]<20 else 7) and (p_*s-t0)%TAU<span
                if yy<3 or (on_led) or U0>4:continue
                pp=wor(a,gu+U0+tilt*(yy-cy),(gx*-math.sin(a)+gz*math.cos(a))+V0);tgt=wor(a,gu+6,(gx*-math.sin(a)+gz*math.cos(a)));dv=np.array([tgt[0]-pp[0],cy+14-yy,tgt[1]-pp[1]])+r.normal(0,9,3);crystal(I,(pp[0],yy,pp[1]),dv,r.uniform(*Lr),r.uniform(*Rr),CM);break
    for j in range(int(r.integers(5,8))): # clusters standing on the floor
        t=r.uniform(.8,TAU-.8);c=wor(a,gu+Rx*.52*math.cos(t),(gx*-math.sin(a)+gz*math.cos(a))+Rz*.50*math.sin(t))
        for k in range(4): crystal(I,(c[0]+r.uniform(-2,2),0,c[1]+r.uniform(-2,2)),(r.normal(0,.35),1,r.normal(0,.35)),r.uniform(7,20)*(1 if k else 1.3),r.uniform(1.4,3.0),CM)
    for j in range(9): t=r.uniform(0,TAU);crystal(I,(px+math.cos(t)*Rp*.5,py-Rp*.45,pz+math.sin(t)*Rp*.5),(-math.cos(t)*.5,1.2,-math.sin(t)*.5),r.uniform(6,13),r.uniform(1.2,2.4),CM)
    f=I.floor()
    for _ in range(int(r.integers(8,13))): # shards thrown over the beach
        c=wor(a,r.uniform(.45,.95)*Cr,r.uniform(-50,50));yy=I.at(*c)
        if -5<yy<14 and math.hypot(c[0]-px,c[1]-pz)>Rp+3 and math.hypot(c[0]-fx_,c[1]-fz_)>20: crystal(I,(c[0],yy-2,c[1]),(r.normal(0,.8),1,r.normal(0,.8)),r.uniform(5,12),r.uniform(1.2,2.6),CM)
    # secret: an unbroken little geode half buried in the bank behind
    ea=a+math.pi+r.uniform(-.7,.7);ex,ez=pol(ea,Cr*.84);ey=I.at(ex,ez)-3;I.ball(ex,ey,ez,8.5,'basalt',8);I.ball(ex,ey,ez,6.4,'calcite',5.9);I.ball(ex,ey,ez,5.6,CM[0],5.1);I.ball(ex,ey,ez,4.6,None,4.1);oe=pol(ea,Cr*.84+9);I.tube([(ex,ey-1,ez),(oe[0],ey-1,oe[1])],1.5,None);chest(I,ex,int(ey-4),ez)
    pb=wor(a,Cr*.60,wsd*20);P1=[pb,(fx_,fz_)] ;T=np.where(fbm(X/12,Z/12,seed+9)>.35,m('moss'),m(G)).astype(np.uint8)
    outw=~((gr<1.0)&(gu_<28)&(I.floor()<I.sea+8))&(np.hypot(X-px,Z-pz)>Rp+1);I.skin(T,'dirt',2,where=outw,on=CORR,max_slope=1.7);I.path(curve(P1),2.6);
    I.flood();k=(pool<.95)&ins&(r.random(pool.shape)<.035);f=I.floor();z,x=np.nonzero(k)
    for a_,b_ in zip(z,x):
        if f[a_,b_]<I.sea-2:I.v[a_,b_,f[a_,b_]+1]=m(lamp)
    ff=I.floor();cr_=np.unravel_index(np.argmax(np.where((gr<.9)&(nd.maximum_filter(ff,5)-nd.minimum_filter(ff,5)<4),ff,0)),X.shape)
    cl=(fq>16)&(gr>.0);f=I.floor();inside=(gr<.8)&(f-I.sea<20);plant(I,TK,.024,sm(-.4,.3,fbm(X/18,Z/18,seed+14))*(cl&~inside&(np.hypot(X-px,Z-pz)>Rp+3)&(np.hypot(X-ex,Z-ez)>10)),4,3,steep=2,size=(.7,1.05));plant(I,'bush',.012,(cl&~inside&(np.hypot(X-px,Z-pz)>Rp+1))*1.,2,3,steep=3,size=(.6,1.));vines(I,.03,ln=(3,9),where=(gr>.5)*1.);talus(I,.012,['stone','andesite','basalt'],where=((gr>.95)&(q<1.05))*1.);coral(I,.03,where=(q>1)*1.)
    rx,rz=wor(a,Cr*1.02,0);I.raft(rx,rz);I.cam=dict(yaw=face(a,-wsd*r.uniform(10,20)),pitch=27,light='day',zoom=1.22,at=(0,18,0))
    for p,t in[(pb,'Landing: inlet beach'),((fx_,fz_),'Building meadow'),((px,pz),'Fallen shell'),(wor(a,gu+4,0),'Crystal pool'),((float(X[cr_]),float(Z[cr_])),'Crown lookout'),(c1,'Window'),((ex,ez),'Secret: unbroken geode')]:I.label(*p,t)
    return I
# name, function, best seed, two sibling seeds
ALL=[('Volcano',volcano,1,(2,3)),('The Maw',maw,2,(3,4)),('Terraces',terraces,1,(2,4)),('Split Canyon',split_canyon,2,(3,4)),('Stepping Stones',stepping_stones,2,(3,4)),('The Sundered Geode',geode,1,(2,3))]
def main():
    H,P,S=[],[],[]
    for name,fn,b,sibs in ALL:
        I=fn(b);H.append(titled(photo(I),name,f'{I.pal}, {I.nx} x {I.nz} blocks'));P.append(plan(I,700,title=name))
        for k in sibs: J=fn(k);S.append(titled(photo(J,600,400),name,f'{J.pal}, seed {k}'))
        print(name,flush=True)
    h=max(p.height for p in P)
    for i,p in enumerate(P):
        if p.height<h: q=Image.new('RGB',(700,h),(12,20,30));q.paste(p,(0,0));P[i]=q
    grid(H,3,'medium_hero.png');grid(P,3,'medium_plans.png');grid(S,4,'medium_seeds.png')
if __name__=='__main__' and len(sys.argv)>1:
    import time;fn,seeds=sys.argv[1],[int(a) for a in sys.argv[2].split(',')];ims=[]
    for s in seeds:
        t=time.time();I=globals()[fn](s);t1=time.time();ims+=[titled(photo(I),fn,f'{I.pal} seed {s}')];print(s,round(t1-t,1),round(time.time()-t1,1),I.cam)
        if 'p' in sys.argv[3:]:ims+=[plan(I,660)]
    w=min(len(ims),2);grid(ims,w,f'/tmp/{fn}.png')
elif __name__=='__main__': main()
