"""Nether islands and the End temple. Every function name(seed) returns a kit Isle with I.face (approach direction, radians) and I.pal."""
from kit import *
from kit import PAL,KIND
from scipy import ndimage as nd
import sys
TAU=2*np.pi
# ---------------------------------------------------------------- helpers
def new(n,ny,seed,pal,sea=16,**k):
    I=Isle(n,ny,seed,sea=sea,**dict(dict(fluid='lava',bed='netherrack'),**k));I.pal=pal[(seed-1)%len(pal)];I.face=I.r.uniform(0,TAU);I.hand=1;return I
def uv(I,a=None): a=I.face if a is None else a;c,s=np.cos(a),np.sin(a);return I.X*c+I.Z*s,-I.X*s+I.Z*c       # u toward the approach, w across
def xz(I,u,w,a=None): a=I.face if a is None else a;c,s=np.cos(a),np.sin(a);return u*c-w*s,u*s+w*c
def samp(I,h,x,z): return float(h[int(np.clip(z+I.nz/2,0,I.nz-1)),int(np.clip(x+I.nx/2,0,I.nx-1))])
def vor(I,s,seed=0):
    "jittered cells of about s blocks: centre x, centre z, random 0..1, distance to the cell border"
    gx,gz=np.floor(I.X/s),np.floor(I.Z/s);b1=np.full(I.X.shape,1e9);b2=b1.copy();cx=b1*0;cz=b1*0;rd=b1*0
    for i in(-1,0,1):
        for j in(-1,0,1):
            a,b=gx+i,gz+j;px=(a+.15+.7*_h2(a,b,I.seed+seed))*s;pz=(b+.15+.7*_h2(a,b,I.seed+seed+50))*s;d=np.hypot(I.X-px,I.Z-pz);k=d<b1
            b2=np.where(k,b1,np.minimum(b2,d));b1=np.where(k,d,b1);cx=np.where(k,px,cx);cz=np.where(k,pz,cz);rd=np.where(k,_h2(a,b,I.seed+seed+99),rd)
    return cx,cz,rd,b2-b1
def _h2(a,b,s):
    from kit import _h
    return _h(a.astype(np.int64),b.astype(np.int64),int(s))
def land(I,h,mat='netherrack',amp=1.3,s=(13,8,13),seed=9,oct=3):
    "solid ground from a height map, with real overhangs and ledges where it is steep"
    N=I.noise3(*s,oct,seed);g=nd.gaussian_filter(h,1.2);gz,gx=np.gradient(g);k=(amp*np.clip(np.hypot(gx,gz)-.7,0,5)*1.6).astype(np.float32)
    N*=k[...,None];N+=h.astype(np.float32)[...,None];I.v[(N>(I.Y-I.sea).astype(np.float32))&(I.v==0)]=m(mat)
def undercut(I,amt,h=8):
    "waves of lava eat the foot of the cliffs: amt = 2D blocks of notch depth"
    s=(KIND[I.v[:,:,I.sea]]==1);d=nd.distance_transform_edt(s);f=I.floor()-I.sea+1
    for y in range(0,h): I.v[(d<amt*(1-((y-h*.35)/(h*.68))**2))&(f>h+3)&s,I.sea+y]=0
def clean(I):
    "drop floating crumbs"
    s=np.isin(KIND[I.v],(1,3))&(I.v!=m('lava'));l,n=nd.label(s);b=np.unique(l[:,:,0]);I.v[s&~np.isin(l,b)]=0
def bands(I,cum,on='netherrack',seed=3,wob=5,fold=70):
    "geological column: cum = [(material, thickness)...] repeated upwards, gently folded"
    mats=np.concatenate([[m(a)]*t for a,t in cum]).astype(np.uint8);w=(fbm(I.X/fold,I.Z/fold,I.seed+seed,3)*wob+.8*fbm(I.X/5,I.Z/5,I.seed+seed+1,2))[...,None]
    k=np.floor(I.Y+w).astype(int)%len(mats);q=I.v==m(on);I.v[q]=mats[k][q]
def ids(I,base,*lay):
    "2D top map: base then (material, mask) layers"
    T=np.full(I.X.shape,m(base),np.uint8)
    for a,k in lay:T[k]=m(a)
    return T
ROCK=('netherrack','blackstone','basalt','brick_red','brick_nether','deepslate','tuff','terracotta_brown','mud','soul_sand','warped_stem','obsidian','brick_deep')
def curve(pts,k=6):
    "smooth curve through 2D or 3D points"
    p=np.array(pts,float);q=np.vstack([2*p[0]-p[1],p,2*p[-1]-p[-2]]);o=[]
    for i in range(1,len(q)-2):
        for t in np.arange(k)/k: a,b,c,d=q[i-1:i+3];o.append(.5*(2*b+(c-a)*t+(2*a-5*b+4*c-d)*t*t+(3*b-a-3*c+d)*t**3))
    return [tuple(v) for v in o]+[tuple(p[-1])]
def road(h,I,pts,w=4,soft=6):
    "grade a walkable shelf into a height map along (x,z,y) points"
    p=np.array(curve(pts),float);d,t=seg(I.X,I.Z,[tuple(q[:2]) for q in p]);y=np.interp(t,np.linspace(0,1,len(p)),p[:,2]);k=sm(w/2+soft,w/2,d);return h*(1-k)+y*k
def flat(h,I,x,z,r,y,soft=12,rough=.5):
    d=np.hypot(I.X-x,I.Z-z)+r*.22*fbm(I.X/15,I.Z/15,I.seed+41,3);k=sm(r+soft,r,d);return h*(1-k)+(y+rough*fbm(I.X/14,I.Z/14,I.seed+42,2))*k
def top(I,mask,mat,depth=1,min_y=0):
    f=I.floor();z,x=np.nonzero(mask&(f>=I.sea+min_y))
    D=np.broadcast_to(depth,mask.shape)[z,x]
    for q in range(int(D.max()) if len(D) else 0): k=(D>q)&(f[z,x]-q>0);I.v[z[k],x[k],f[z,x][k]-q]=m(mat)
def glow(I,mat='magma',p=.02,where=None,lo=0,hi=8):
    "embers in the rock face just above the lava line"
    f=I.floor();S=I.v;e=np.zeros(S.shape,bool);a=S==0;e[1:]|=a[:-1];e[:-1]|=a[1:];e[:,1:]|=a[:,:-1];e[:,:-1]|=a[:,1:]
    k=e&np.isin(KIND[S],(1,))&(I.Y>=I.sea+lo)&(I.Y<I.sea+hi)&(I.r.random(S.shape,np.float32)<p*np.clip(1-(I.Y-I.sea-lo)/(hi-lo),0,1))
    if where is not None:k&=(np.asarray(where)>0)[...,None]
    S[k]=m(mat)
def ship(I,x,z,a=0,L=11,sail='wool_red'):
    "player-built obsidian ship for scale, bow along angle a"
    c,s=np.cos(a),np.sin(a);f=lambda g:(lambda X,Y,Z:g((X-x)*c+(Z-z)*s,Y,-(X-x)*s+(Z-z)*c));B=(x-L-3,x+L+3,-1,16,z-L-3,z+L+3)
    hull=lambda u,y,w:np.maximum(np.abs(w)-3.6*np.sqrt(np.clip(1-(np.abs(u)/L)**2.6,0,1))-.05*y,np.abs(y-.9-2*(np.abs(u)/L)**4)-1.6)
    I.sdf(f(hull),'obsidian',*B);I.sdf(f(lambda u,y,w:np.maximum(np.maximum(np.abs(w)-2.6*np.sqrt(np.clip(1-(np.abs(u)/(L-1.2))**2.6,0,1)),y-6),1.9-y)),None,*B);I.sdf(f(lambda u,y,w:np.maximum(np.abs(w)-2.5*np.sqrt(np.clip(1-(np.abs(u)/(L-1.2))**2.6,0,1)),np.abs(y-1.4)-.6)),'planks_dark',*B)
    for q in(-L*.36,L*.34): I.sdf(f(lambda u,y,w:np.maximum(np.hypot(u-q,w)-.7,np.abs(y-7)-6)),'crimson_stem',*B);I.sdf(f(lambda u,y,w:np.maximum(np.maximum(np.abs(u-q-1.6+.09*w*w)-.62,np.abs(w)-3.9),np.abs(y-8)-3.6)),sail,*B)
def fungus(I,x,z,H,R,stem='crimson_stem',cap='crimson_cap',spot='wool_red',lean=(0,0),roots=7,dome=.42,strands=26,light='shroomlight'):
    "giant fungus: buttressed bending trunk, broad cap with gills, hanging strands and lamps"
    r=I.r;y0=I.at(x,z);t=np.linspace(0,1,9);lx,lz=lean;px=x+lx*t**1.8;pz=z+lz*t**1.8;tr=max(1.4,R*.105)
    I.tube(np.c_[px,y0-4+(H+4)*t,pz],tr*(1+1.1*(1-t)**3),stem)
    for k in range(roots):
        a=k/roots*TAU+r.uniform(-.3,.3);l=tr*r.uniform(2.6,4.4);ex,ez=x+np.cos(a)*l,z+np.sin(a)*l;I.tube([(x,y0+tr*2.6,z),(x+np.cos(a)*l*.5,y0+tr*.8,z+np.sin(a)*l*.5),(ex,I.at(ex,ez)-1.5,ez)],[tr*.6,tr*.5,tr*.3],stem)
    cx,cz,cy=px[-1],pz[-1],y0+H;Hc=R*dome;ph=r.uniform(0,TAU,3);G=max(10,int(R*1.1));tilt=np.array([lx,lz])/(H+1)*.25
    def rad(a): return R*(1+.09*np.sin(3*a+ph[0])+.05*np.sin(5*a+ph[1])+.03*np.sin(9*a+ph[2]))
    def f(X,Y,Z):
        dx,dz=X-cx,Z-cz;a=np.arctan2(dz,dx);q=np.hypot(dx,dz)/rad(a);y=Y-cy+tilt[0]*dx+tilt[1]*dz;u=np.sqrt(np.clip(1-q*q,0,1));hi=Hc*u**.8-1;lo=Hc*.5*(1-q**2.2)-2.2-Hc*.22*q**5-(1.2*(np.sin(a*G)>.2))*(q>.2)
        return np.where((q<1)&(y<hi)&(y>lo),-1.,1.)
    M=R*1.25;I.sdf(f,cap,cx-M,cx+M,cy-Hc,cy+Hc*1.6,cz-M,cz+M,False)
    b=I.v[max(0,int(cz-M+I.nz/2)):int(cz+M+I.nz/2),max(0,int(cx-M+I.nx/2)):int(cx+M+I.nx/2)];k=b==m(cap);up=np.zeros(k.shape,bool);up[...,1:]=b[...,:-1]==0
    X,Z=np.meshgrid(np.arange(b.shape[1]),np.arange(b.shape[0]));pt=(fbm(X/max(3,R*.16),Z/max(3,R*.16),I.seed+int(x)+7,2)>.5)[...,None];tpv=k.copy();tpv[...,:-1]&=b[...,1:]==0;b[tpv&pt]=m(spot)
    b[k&up&(r.random(k.shape)<.035)]=m(light)
    for _ in range(strands):
        a=r.uniform(0,TAU);q=r.uniform(.55,.97)*rad(a);sx,sz=cx+np.cos(a)*q,cz+np.sin(a)*q;ii,jj=int(sz+I.nz/2),int(sx+I.nx/2)
        if not(0<=ii<I.nz and 0<=jj<I.nx):continue
        y=np.nonzero(I.v[ii,jj]==m(cap))[0]
        if len(y):
            for q in range(1,int(r.uniform(.1,.42)*H)):
                if y[0]-q>I.sea and I.v[ii,jj,y[0]-q]==0:I.v[ii,jj,y[0]-q]=m(cap)
    return cx,cy,cz
def pier(I,x,z,a,n=16,w=5,mat='obsidian',lamp='lantern',y=1):
    "obsidian quay on blackstone piles running out along angle a"
    c,s=np.cos(a),np.sin(a);I.sdf(lambda X,Y,Z:np.maximum(np.maximum(np.abs((X-x)*c+(Z-z)*s-n/2)-n/2,np.abs(-(X-x)*s+(Z-z)*c)-w/2),np.abs(Y-y-.5)-.55),mat,x-n-w,x+n+w,-1,y+2,z-n-w,z+n+w)
    for i in range(2,n+1,5):
        for k in(-w/2,w/2):
            px,pz=x+c*i-s*k,z+s*i+c*k;I.box(px,-9,pz,px,y+2,pz,'blackstone');I.put(px,y+3,pz,lamp)
def yaw(I,off=0): return np.degrees(np.arctan2(np.cos(I.face),-np.sin(I.face)))+off
SP=[m('coral_red'),m('coral_blue'),m('coral_yellow'),m('coral_pink')]
def look(I,W,H,off=0,pitch=27,zoom=1.,at=None,light='nether',ss=2,absyaw=None,planw=None,title=''):
    "shot() with the open lava shaded: white-hot at the shore, cooling plates further out, matched to the endless sea at the edge"
    v0=I.v
    if at is None or len(at)==1:
        g=I.v[:,:,I.sea];k=np.isin(KIND[g],(1,3,4));ug,wg=uv(I,np.radians(yaw(I,off)-90));q=[np.percentile(a[k],(1,99)).mean() for a in(ug,wg)];x_,z_=xz(I,q[0]+6,q[1],np.radians(yaw(I,off)-90));at=(x_,at[0] if at else None,z_)
    if I.fluid=='lava':
        s=I.sea-1;v=v0.copy();L=v[:,:,s]==m('lava');L&=v[:,:,s+1]==0;d=nd.distance_transform_edt(L);ed=np.minimum(np.minimum(I.X+I.nx/2,I.nx/2-I.X),np.minimum(I.Z+I.nz/2,I.nz/2-I.Z))
        n=fbm(I.X/19,I.Z/19,I.seed+5,3);c=d+13*n;_,_,rd,e=vor(I,13,321);far=(ed<5+8*fbm(I.X/7,I.Z/7,3,2)+6)
        o=v[:,:,s];o[L&(c>4)]=SP[3];o[L&(c>11)]=SP[2];o[L&(c>21)]=SP[1];o[L&(c>11)&(e<1.1)&~far&(rd<.6)]=SP[2];o[L&(c>18)&(e>3.4)&(rd>.8)&~far]=SP[0];o[L&far]=SP[1];I.v=v
    su,am=getattr(I,'mood',((1.18,.80,.62),(.74,.50,.46)));dp=(.85,.28,.03);I.LIGHT=dict(Isle.LIGHT,nether=((.50,.66,.46),su,am,dp,(1.,.55,.12),5.),storm=((.45,.70,.40),(.80,.86,1.0),(.50,.55,.66),(.035,.085,.13),(.13,.27,.31),5.));eb=np.array([dp[i]*.88+.1*(am[i]+.4*su[i]) for i in range(3)])/1.02
    P0,K0=PAL.copy(),KIND.copy()
    if I.fluid=='lava':
        for q,c in zip(SP,(eb*(.80,.72,.75),eb,eb*.55+np.array((.97,.45,.095))*.45,(.97,.45,.095))):PAL[q]=c;KIND[q]=3
    try: im=plan(I,planw,light=light,title=title) if planw else I.shot(W,H,yaw=yaw(I,off) if absyaw is None else absyaw,pitch=pitch,light=light,zoom=zoom,at=at,ss=ss)
    finally: PAL[:]=P0;KIND[:]=K0;I.v=v0
    return im
# ---------------------------------------------------------------- 1
def basalt_spires(seed=1,n=200):
    "banks of organ-pipe columns around one enormous radiating fan"
    I=new(n,125,seed,[('Grey basalt','basalt','deepslate','tuff',None),('Black glass','blackstone','obsidian','basalt','magma'),('Crimson-capped','basalt','blackstone','deepslate','crimson'),('Soul ash','deepslate','basalt','mud','soul_sand')]);r=I.r;A=I.pal;U,W=uv(I)
    cx,cz,rd,e=vor(I,4.6);c,s=np.cos(I.face),np.sin(I.face);cu,cw=cx*c+cz*s,-cx*s+cz*c;wob=fbm(cx/20,cz/20,seed+1,3)
    bend=r.uniform(.004,.008)*r.choice([-1,1]);nb=int(r.integers(5,8));banks=[]
    ws=np.linspace(-70,70,nb)+r.uniform(-5,5,nb)
    main=int(np.argmin(np.abs(ws)))
    h=np.full(I.X.shape,-14.)
    floor=3.5+3*wob-26*sm(.72,1.12,np.hypot((cu+4)/50,cw/80)+.28*wob);h=np.maximum(h,np.round(floor+2.4*(rd-.5)))
    for i,w0 in enumerate(ws):
        if i==main: continue
        u0=bend*w0*w0-16+r.uniform(-9,9);R=r.uniform(13,19);H=r.uniform(26,62)*(1.15 if abs(i-main)==1 else .8);banks.append((u0,w0,R,H));q=np.hypot(cu-u0,(cw-w0)*r.uniform(.85,1.15))/R
        prof=np.where(q<.42,1,np.clip(1-(np.maximum(q-.42,0)/.72)**.8,0,1));k=prof*H+(rd-.5)*H*.30*(q<1.05);h=np.where(q<1.12,np.maximum(h,np.round(k)),h)
    # low organ floor in front: the building shelf
    fu,fw=r.uniform(16,24),r.uniform(-22,22);q=np.hypot(cu-fu,cw-fw);h=np.where(q<21,7+(rd>.82)*1.,h)
    I.ground(h,'basalt');f=I.floor()
    pick=np.where(rd*7%1<.55,m(A[1]),np.where(rd*7%1<.82,m(A[2]),m(A[3]))).astype(np.uint8);I.v=np.where(I.v==m('basalt'),pick[...,None],I.v)
    # the fan: columns splayed from a focus below the lava, curling slightly
    fu0=-14+r.uniform(-5,5);w0=ws[main];La=r.uniform(78,92);foc=-16;nl=5;sp=r.uniform(.78,.95);nc=int(sp*2*La/5.6);tl=r.choice([-1,1])*r.uniform(.12,.3);lens=La*(.62+.38*np.cos(np.linspace(-1.5,1.5,nc+1)+tl))[:,None]*np.array([.80,.93,1,.86,.55])[:nl]*r.uniform(.84,1.04,(nc+1,nl));curl=r.uniform(-.22,.22);mt=r.random((nc+1,nl))
    x0,z0=xz(I,fu0,w0);cc,ss=c,s
    def fan(X,Y,Z,want=None):
        u=(X-x0)*cc+(Z-z0)*ss;w=-(X-x0)*ss+(Z-z0)*cc;y=Y-foc;R=np.hypot(w,y);t=np.arctan2(w,y)-tl+curl*(R/La)**2;g=(t+sp)/(2*sp)*nc;k=np.round(g);ok=(k>=0)&(k<=nc);k=np.clip(k,0,nc).astype(int);fr=np.abs(g-k);l=np.clip(np.round((u+9)/4.4),0,nl-1).astype(int);fl_=np.abs((u+9)/4.4-l)
        ins=ok&(R<lens[k,l])&(np.maximum(fr*2,fl_*2)+.5*np.minimum(fr*2,fl_*2)<1.32-(.22*(R>La*.35)))&(np.abs(u)<11.5)
        if want is not None:ins&=(mt[k,l]>=want[0])&(mt[k,l]<want[1])
        return np.where(ins,-1.,1.)
    B=(x0-n,x0+n,-16,La,z0-n,z0+n)
    for mat,wt in((A[1],(0,.62)),(A[2],(.62,.86)),(A[3],(.86,1.1))): I.sdf(lambda X,Y,Z:fan(X,Y,Z,wt),mat,*B)
    I.flood();clean(I)
    f=I.floor();hh=f-I.sea+1
    if A[4]: top(I,(hh>9)&(rd>(.35 if A[4]!='magma' else .93)),A[4])
    # cooled-rock bridges, from bank to bank through the fan
    P=sorted(banks,key=lambda b:b[1]);j=[(P[i],P[i+1]) for i in range(len(P)-1)]
    for a,b in j:
        y=min(a[3],b[3])*r.uniform(.5,.72);t=np.linspace(-.0,1,12);rise=r.uniform(3,8);pts=[(*xz(I,a[0]+(b[0]-a[0])*q,a[1]+(b[1]-a[1])*q),y+rise*4*q*(1-q)) for q in t]
        for o in(-1.4,1.4): I.tube([(p[0]+c*o,p[2],p[1]+s*o) for p in pts],[3.4]*2+[2.1]*8+[3.4]*2,A[2])
        for q in(4,6,7): 
            if r.random()<.6: p=pts[q];I.tube([(p[0],p[2]-1,p[1]),(p[0],p[2]-r.uniform(5,11),p[1])],[1.5,.5],A[2])
    # heart of the fan: ember chamber, hidden behind the front row
    hx,hz=xz(I,fu0+3,w0);I.ball(hx,7,hz,6,None,5);I.sdf(lambda X,Y,Z:np.hypot(X-hx,Z-hz)-5.4+(Y>2)*9,'magma',hx-6,hx+6,0,2,hz-6,hz+6);ex,ez=xz(I,fu0+22,w0+4);I.tube([(hx,5,hz),(ex,6,ez)],2.1,None);hq=xz(I,fu0,w0-3);I.put(hq[0],2,hq[1],'chest')
    k=(e<.9)&(fbm(I.X/12,I.Z/12,seed+31,2)>.35);f=I.floor();z,x=np.nonzero(k&(f-I.sea+1<7)&(f>=I.sea));I.v[z,x,f[z,x]]=m('magma')
    b=max(banks,key=lambda q:q[3]);gx,gz=xz(I,b[0]+b[2]*.62,b[1]);I.waterfall(gx,gz,b[3]*.6,c,s,3,None,0)
    lx,lz=xz(I,fu+30,fw);pier(I,*xz(I,fu+15,fw),I.face,22);ship(I,*xz(I,fu+44,fw+9),I.face+1.3)
    I.label(lx,lz,'Landing',2);I.label(*xz(I,fu,fw),'Organ floor (building shelf)');I.label(x0,z0,'The Fan',70);I.label(hx,hz,'Secret: ember heart',5);a=j[-1];I.label(*xz(I,(a[0][0]+a[1][0])/2,(a[0][1]+a[1][1])/2),'Cooled-rock bridge');I.label(gx,gz,'Lava spill',20);return I
# ---------------------------------------------------------------- 2
def crimson_bay(seed=1,n=220):
    "a hooked crescent with one gigantic fungus shading a calm bay"
    I=new(n,125,seed,[('Deep crimson','crimson','netherrack','crimson_cap','crimson_stem','wool_red'),('Old growth on blackstone','crimson','blackstone','crimson_cap','crimson_stem','shroomlight'),('Warped seep','warped','netherrack','warped_cap','warped_stem','prismarine')]);r=I.r;A=I.pal[1:];hand=I.hand=r.choice([-1,1]);U,W=uv(I);W=W*hand
    u=U+11*fbm(I.X/34,I.Z/34,seed+1,3)+4;w=W+11*fbm(I.X/34,I.Z/34,seed+2,3);rr=np.hypot(u,w*r.uniform(.86,.98));ph=np.arctan2(w,u);back=(1-np.cos(ph))/2       # 0 at the mouth, 1 at the back
    lng=np.where(ph>0,r.uniform(.42,.62),r.uniform(.85,1.05));tip=sm(lng-.18,lng+.55,np.abs(ph));Rc=r.uniform(54,60);T=6+(30+7*fbm(I.X/40,I.Z/40,seed+3,2))*tip**.8*(.72+.28*back);t=(rr-Rc)/T
    H=5+(r.uniform(34,44)*back**1.3+9*ridge(I.X/42,I.Z/42,seed+4,3))*tip;shelf=3+2.2*tip+1.2*fbm(I.X/16,I.Z/16,seed+6,3);inn=shelf+(H-shelf)*sm(-.55,.45,t)**1.25
    h=np.where(tip>.02,inn,-12)*1.;out=sm(1.1,.78,t+.16*fbm(I.X/11,I.Z/11,seed+7,3));inner=sm(-1.5,-1.12,t+.1*fbm(I.X/14,I.Z/14,seed+8,3));k=out*inner*sm(0,.16,tip);h=-14+(h+14)*k
    # fungus foot: a broad flat on the back shelf, and the climb along the long arm
    P=lambda a,q:xz(I,Rc*q*np.cos(a)-4,hand*Rc*q*np.sin(a));ft=np.pi*r.uniform(.86,.95)*r.choice([-1,1]);fx,fz=P(ft,.76);h=flat(h,I,fx,fz,17,8,10)
    a0=-1.35;L=P(a0,.80);way=[(*P(a0,.82),3),(*P(-1.8,.84),5),(*P(-2.3,.83),7),(fx,fz,8),(*P(2.35,1.0),16),(*P(1.95,1.12),26*.8),(*P(1.62,1.12),24*.8)];h=road(h,I,way,4,5)
    land(I,h,A[1]);undercut(I,5.5*sm(.35,.8,back)*(1+.5*fbm(I.X/20,I.Z/20,seed+11,2)),9);bands(I,[(A[1],5),('netherrack',4),('blackstone',1),('netherrack',6),('brick_red',2)],A[1]);clean(I)
    n1=fbm(I.X/17,I.Z/17,seed+12,3);I.skin(ids(I,A[0],('netherrack',n1>.38),('blackstone',n1<-.55)),'netherrack',2,on=ROCK,beach='blackstone',beach_h=1,bed=None,max_slope=1.6);I.flood();glow(I,'magma',.10,hi=6)
    pts=[p[:2] for p in way];I.path(curve(pts),3,'soul_sand')
    dx,dz=xz(I,1,0);cl=ft>0
    tr=(np.hypot(I.X-fx,I.Z-fz)>13)&(seg(I.X,I.Z,pts)[0]>3.5)
    ca=fungus(I,fx,fz,r.uniform(64,72),r.uniform(33,38),A[3],A[2],A[4],lean=(dx*24,dz*24),strands=46,dome=.34)
    for q in range(int(r.integers(2,4))):
        a=np.pi+r.uniform(-1.9,1.9);x,z=P(a,r.uniform(1.0,1.25))
        if I.at(x,z)>4 and np.hypot(x-fx,z-fz)>30: fungus(I,x,z,r.uniform(20,32),r.uniform(12,17),A[3],A[2],A[4],strands=10,roots=5)
    kind='warped' if A[0]=='warped' else 'crimson';den=sm(-.1,.4,fbm(I.X/24,I.Z/24,seed+15,2));I.forest(kind,.03,where=den*tr,min_h=3,size=(.7,1.3));I.scatter([A[2],A[4]],.05,where=tr*1.,min_h=2,max_slope=1.3,on=(A[0],))
    # secret: a hollow through the ridge behind the trunk, opening on the weather cliff
    bx,bz=P(ft,1.55);I.tube([(fx+(bx-fx)*.16,10,fz+(bz-fz)*.16),(fx+(bx-fx)*.6,12,fz+(bz-fz)*.6),(bx,13,bz)],[2.4,5.5,3],None);sx,sz=fx+(bx-fx)*.6,fz+(bz-fz)*.6;I.put(sx,I.at(sx,sz) if 0 else 7,sz,'chest')
    ia=np.arctan2(-L[1],-L[0]);pier(I,*P(a0,.72),ia,15);ship(I,*xz(I,8,-hand*14),I.face+2.4);ship(I,*xz(I,74,hand*4),I.face+3.0)
    I.label(*P(a0,.62),'Obsidian landing',2);I.label(*P(-2.0,.84),'Shore path');I.label(fx,fz,'Great fungus court',60);I.label(*P(1.85,1.12),'Ridge lookout');I.label(sx,sz,'Secret: root hollow');I.label(*xz(I,14,0),'Sheltered bay',0);return I
# ---------------------------------------------------------------- 3
def warped_crown(seed=1,n=250):
    "a ring of leaning slabs, like something broke out from below, around a still glowing spring"
    I=new(n,130,seed,[('Warped','warped','netherrack','warped','warped_cap'),('Verdigris and black','warped','blackstone','warped','warped_cap'),('Mixed bloom','warped','netherrack','mixed','crimson_cap')]);r=I.r;A=I.pal[1:];U,W=uv(I)
    wx,wz=I.X+9*fbm(I.X/30,I.Z/30,seed+1,3),I.Z+9*fbm(I.X/30,I.Z/30,seed+2,3);rr=np.hypot(wx,wz);R0=r.uniform(66,74)
    ns=int(r.integers(6,9));gap=r.uniform(.62,.85);wd=r.uniform(.6,1.4,ns);wd=wd/wd.sum()*(TAU-gap);ang=I.face+gap/2+np.cumsum(wd)-wd/2;hs=r.uniform(34,64,ns);k=int(r.integers(ns//2-1,ns//2+2));hs[k]=r.uniform(76,88);hs[(k+2)%ns]*=1.2
    da=np.abs((np.arctan2(I.Z,I.X)-I.face+np.pi)%TAU-np.pi)
    h=5.5+3.2*fbm(I.X/22,I.Z/22,seed+3,3)+5*sm(20,60,rr);h=np.where(rr<R0*1.35,h,-14);edge=sm(R0*1.08,R0*.90,rr+9*fbm(I.X/12,I.Z/12,seed+4,3));h=-14+(h+14)*edge
    inlet=sm(.30,.16,da*(rr/60)+.10*fbm(I.X/10,I.Z/10,seed+8,2))*sm(27,34,rr);h=h*(1-inlet)-10*inlet      # the way in for ships
    ca=[]
    for _ in range(int(r.integers(1,3))):                                                                   # one or two torn lava channels between slabs
        i=int(r.integers(1,ns));b=ang[i]-wd[i]/2;q=[(np.cos(b+g)*R,np.sin(b+g)*R) for R,g in((40,.12),(62,0),(100,-.05))];d,_=seg(I.X,I.Z,q);z=sm(9,4,d+4*fbm(I.X/9,I.Z/9,seed+9,2));h=h*(1-z)-9*z
    pq=np.hypot(I.X+7*fbm(I.X/16,I.Z/16,seed+5,3),I.Z+7*fbm(I.X/16,I.Z/16,seed+6,3))/r.uniform(17,21);h=np.where(pq<1.28,np.maximum(h,4.6),h);h=np.where(pq<1,1-3*(1-pq),h)
    land(I,h,A[1])
    tops=[]
    for i in range(ns):
        a=ang[i];ca,sa=np.cos(a),np.sin(a);R=R0*r.uniform(.92,1.12);H=hs[i];b=r.uniform(12,17)*(.8+H/200);tw=wd[i]*R*.5*r.uniform(.72,.92);ln=r.uniform(.16,.38);tl=r.uniform(-.55,.55);sl=r.uniform(.5,.95);sk=r.uniform(-.25,.25);sd=int(r.integers(1e6));tops.append((a,R,H,ln))
        def f(X,Y,Z):
            y=np.maximum(Y,-6);p=X*ca+Z*sa-R-ln*y*(1+.004*y);t=-X*sa+Z*ca-sk*y;tp=1-.30*np.clip(y/H,0,1);nn=fbm(t/11+y/23,p/11-y/17,sd,3);n2=fbm((X+Y*.3)/4,(Z-Y*.3)/4,sd+5,2);A_,B_=np.abs(t)/(tw*tp),np.abs(p)/(b*tp)
            q=np.maximum(np.maximum(A_,B_),(A_+B_)*.70)-1+.20*nn+.07*n2+.35*sm(7,-4,Y)*-1;flute=.05*np.sin(t*.9+3*nn);return np.maximum((q+flute)*b,(Y-(H*.86+sl*p*-1+tl*t+5*nn))*.7)
        M=max(tw,b)*1.5+ln*H*1.3+8;x,z=ca*(R+ln*H/2),sa*(R+ln*H/2);I.sdf(f,A[1],x-M,x+M,-16,min(H+34,113),z-M,z+M)
    undercut(I,4*(rr>R0*.8),8)
    bands(I,[(A[1],9),('netherrack',2),(A[1],5),('warped_stem',1),(A[1],6),('basalt' if A[1]=='blackstone' else 'blackstone',2)],A[1],wob=8);clean(I)
    n1=fbm(I.X/15,I.Z/15,seed+12,3);mix=(fbm(I.X/38,I.Z/38,seed+13,2)>.05) if A[2]=='mixed' else np.zeros(U.shape,bool)
    I.skin(ids(I,'warped',('crimson',mix),('netherrack',n1>.42),('soul_sand',n1<-.5)),'netherrack',2,on=ROCK,beach='blackstone',beach_h=1,bed=None,max_slope=1.9);I.flood();glow(I,'magma',.08,hi=5)
    # the spring
    P=(pq<1);ring=np.sin(pq*13+3*fbm(I.X/9,I.Z/9,seed+20,2));yy=I.sea+3
    for z,x in np.argwhere(P): I.v[z,x,1:yy]=m('netherrack');I.v[z,x,yy:]=0
    I.v[P,yy]=np.where(ring[P]>.72,m('sea_lantern'),np.where(pq[P]>.86,m('portal'),m('soul_fire')));rim=(pq>=1)&(pq<1.13);top(I,rim,'prismarine_dark')
    # a thread of the same light falling from the tallest slab
    a,R,H,ln=tops[k];q=R*.62
    while I.at(np.cos(a)*q,np.sin(a)*q)<H*.45 and q<R*1.5:q+=1
    yt=I.at(np.cos(a)*q,np.sin(a)*q);gx,gz=np.cos(a)*(q-1),np.sin(a)*(q-1);I.waterfall(gx,gz,yt,-np.cos(a),-np.sin(a),3,'soul_fire',2)
    st=[(gx,gz)]+[(np.cos(a+g)*q0,np.sin(a+g)*q0) for q0,g in((44,.16),(33,-.05),(20,0))];d,_=seg(I.X,I.Z,st);top(I,(d<1.3)&(rr<R0),'soul_fire')
    keep=(pq>1.2)&(d>3)&(da>.2);I.forest('warped',.022,where=keep*sm(-.2,.3,fbm(I.X/26,I.Z/26,seed+16,2))*~mix,min_h=4,size=(.8,1.5),max_slope=1.6);I.forest('crimson',.02,where=keep*mix*1.,min_h=4,max_slope=1.5);I.scatter(['warped_cap','warped_cap','soul_fire'],.045,where=keep*1.,min_h=2,max_slope=1.6,on=('warped',))
    for g in(-.75,.8,2.2): fungus(I,np.cos(I.face+np.pi+g)*36,np.sin(I.face+np.pi+g)*36,r.uniform(17,25),r.uniform(9,13),'warped_stem','warped_cap','prismarine',strands=8,roots=5)
    p2=[xz(I,33,0),xz(I,26,6),(np.cos(I.face+1)*28,np.sin(I.face+1)*28),(np.cos(I.face+1.9)*34,np.sin(I.face+1.9)*34)];I.path(curve(p2),3,'soul_sand')
    pier(I,*xz(I,29,0),I.face,13);ship(I,*xz(I,54,2),I.face+3.2);j=int(np.argmin(np.where(np.arange(ns)==k,99,hs)));sx,sz=np.cos(ang[(k+1)%ns])*R0*.8,np.sin(ang[(k+1)%ns])*R0*.8;I.tube([(sx*.93,8,sz*.93),(sx*1.2,9,sz*1.2)],3.4,None);I.put(sx*1.16,6,sz*1.16,'chest')
    I.label(*xz(I,40,0),'Ship gap and landing',2);I.label(0,0,'The still spring',4);I.label(np.cos(a)*R,np.sin(a)*R,'Tallest slab, light-fall',H*.9);I.label(np.cos(ang[j])*R0,np.sin(ang[j])*R0,'Low slab: climbable top');I.label(sx*1.1,sz*1.1,'Secret: cave in the slab');return I
# ---------------------------------------------------------------- 4
def trace(I,h,x,z,a,n=60,step=3,pull=.5,w=0):
    "a downhill course from (x,z), biased along angle a, ending in the sea"
    g=nd.gaussian_filter(h,3);gz,gx=np.gradient(g);p=[(x,z)];dx,dz=np.cos(a),np.sin(a)
    for i in range(n):
        sx,sz=-samp(I,gx,x,z),-samp(I,gz,x,z);l=np.hypot(sx,sz)+1e-6;q=w*np.sin(i/3.1+x);ex=sx/l+pull*(np.cos(a)-np.sin(a)*q)+dx*.7;ez=sz/l+pull*(np.sin(a)+np.cos(a)*q)+dz*.7;l=np.hypot(ex,ez);dx,dz=ex/l,ez/l;x+=dx*step;z+=dz*step;p.append((x,z))
        if samp(I,h,x,z)<-3 or abs(x)>I.nx/2-4 or abs(z)>I.nz/2-4:break
    return p
def lava_run(I,mask,depth=2,mat='lava'):
    "surface flow that also covers the steps it falls over"
    f=I.floor();sl=nd.maximum_filter(f,3)-nd.minimum_filter(f,3);top(I,mask,mat,np.clip(sl+depth,depth,40),0)
def magma_peak(seed=1,n=260):
    "a breached volcano: burning coast on one side, one quiet harbour on the other"
    I=new(n,155,seed,[('Black slag','blackstone','basalt','deepslate','crimson'),('Red cinder','netherrack','terracotta_brown','brick_red','crimson'),('Pale ash','tuff','basalt','gravel','warped')],sea=14);r=I.r;A=I.pal;hand=I.hand=r.choice([-1,1]);act=I.face+hand*r.uniform(1.9,2.3);U,W=uv(I);W=W*hand
    x0,z0=np.cos(act)*16-np.cos(I.face)*8,np.sin(act)*16-np.sin(I.face)*8;X,Z=I.X-x0+5*fbm(I.X/30,I.Z/30,seed+1,3),I.Z-z0+5*fbm(I.X/30,I.Z/30,seed+2,3);R=np.hypot(X,Z);ph=np.arctan2(Z,X);da=np.abs((ph-act+np.pi)%TAU-np.pi)
    H=r.uniform(104,120);Rb=90+9*fbm(np.cos(ph)*1.6,np.sin(ph)*1.6,seed+3,3)+10*np.cos(ph-I.face)-8*sm(1.1,.4,da);cr=r.uniform(12,15)
    q=np.clip(R/Rb,0,1.6);h=4+(H-4)*np.clip(1-q,0,1)**r.uniform(1.5,1.8)*1.12;gul=ridge(np.cos(ph)*3.4+R/160,np.sin(ph)*3.4,seed+4,3);h=h-13*sm(.1,.35,q)*sm(.95,.55,q)*sm(.35,.95,gul)*(.6+.4*(da>1))+2.2*fbm(I.X/11,I.Z/11,seed+5,3)*sm(.05,.3,q)
    pr=sm(.5,.3,da+.15*fbm(R/14,ph,seed+6,2));lip=R-cr;rim=h[(np.abs(lip)<2)].mean()-2;hc=rim+5*fbm(np.cos(ph)*2.2,np.sin(ph)*2.2,seed+7,3)+7*np.cos(ph-act-np.pi)-10*pr;h=np.where(lip<9,np.minimum(h,hc+0*h),h);h=np.where(lip<0,np.maximum(hc+lip*3.2,rim-14),h);lake=rim-10
    # active coast is cut into high cliffs; the quiet side runs out into flats
    cl=sm(1.35,.8,da);cliff=16*cl;h=np.maximum(h,(cliff+2*fbm(I.X/14,I.Z/14,seed+8,2))*(q<1));h=-14+(h+14)*sm(1.03,.95,q+.05*fbm(I.X/9,I.Z/9,seed+9,2))
    # parasite cone and building shelf
    aa=I.face+hand*(-.75);px,pz=np.cos(aa)*66+x0*.3,np.sin(aa)*66+z0*.3;d=np.hypot(I.X-px,I.Z-pz)+2*fbm(I.X/9,I.Z/9,seed+10,2);ph2=r.uniform(20,27);h=np.maximum(h,np.where(d<5,ph2-6+d*.6,ph2-(d-5)*1.0))
    sx,sz=xz(I,62,hand*20);h=flat(h,I,sx,sz,20,6,12)
    def P(a,rad): return x0+np.cos(a)*rad,z0+np.sin(a)*rad
    b=I.face+hand*.32;S=[(*xz(I,86,hand*24),2.5),(sx,sz,6)]
    for i,(g,rad) in enumerate(((.55,60),(.95,46),(.35,41),(-.35,37),(-.55,28),(.25,23.5),(.85,21),(1.2,cr+3.5))): x,z=P(I.face+hand*g,rad);S.append((x,z,0))
    k=[samp(I,nd.gaussian_filter(h,3),x,z) for x,z,_ in S];y=np.maximum.accumulate(np.linspace(0,1,len(S))**1.2*0+np.array(k));S=[(x,z,v) for (x,z,_),v in zip(S,[2.5,6,*y[2:-1],rim-1])];h=road(h,I,S,3.4,4)
    # lava courses from the breach
    runs=[];ns=int(r.integers(2,5));mk=np.zeros(h.shape,bool);lev=np.zeros(h.shape)
    for i in range(ns):
        o=(i-(ns-1)/2)*r.uniform(.42,.6);x,z=P(act+o*.35,cr-3);p=trace(I,h,x,z,act+o*1.15,60,3,1.1,.35);runs.append(p);d,t=seg(I.X,I.Z,p);w=2.0+2.6*t+(i==ns//2)*1.4+.9*fbm(I.X/8,I.Z/8,seed+11+i,2);mk|=d<w;lev=np.maximum(lev,sm(w+5,w,d))
    h=np.where(mk&(h>2),h-2.2,h+1.5*lev*(~mk)*(h>4))
    land(I,h,A[1],1.15);clean(I);sk=fbm(np.cos(ph)*7+R/90,np.sin(ph)*7,seed+21,3)+.35*fbm(I.X/7,I.Z/7,seed+22,2);k3=I.v==m(A[1]);wh=np.where(sk>.34,m(A[3]),np.where(sk>.02,m(A[2]),m(A[1]))).astype(np.uint8);I.v=np.where(k3,wh[...,None],I.v)
    n1=fbm(I.X/16,I.Z/16,seed+12,3);f=I.floor();hh=f-I.sea+1;quiet=da>1.35;low=hh<26+8*n1
    ash=ids(I,A[2],(A[3],n1>.22),('gravel',(n1<-.45)&(hh<60)),(A[4],quiet&low&(n1>-.3)));I.skin(ash,A[1],1,on=ROCK+('gravel',),beach='blackstone',beach_h=2,bed=None,max_slope=1.25)
    lava_run(I,mk&(hh>0));f=I.floor()
    L=(R<cr)&(f-I.sea<lake)
    for y in range(int(lake)-8,int(lake)+1): I.v[L&(I.v[:,:,I.sea+y]==0),I.sea+y]=m('lava')
    I.flood();edge=nd.binary_dilation(mk,iterations=2)&~mk;top(I,edge&(I.r.random(h.shape)<.55),'magma');top(I,edge&(I.r.random(h.shape)<.3),'obsidian');glow(I,'magma',.10,where=da<1.4,hi=14);glow(I,'magma',.06,where=(R<cr+6)*1.,lo=int(rim)-14,hi=int(rim)+8)
    d,_=seg(I.X,I.Z,runs[ns//2]);cr_=(ridge(I.X/20,I.Z/20,seed+30,2)>.93)&(da<1.1)&(hh>8);top(I,cr_,'magma')
    pts=[p[:2] for p in S];I.path(curve(pts),3,'soul_sand');away=seg(I.X,I.Z,pts)[0]>3;open_=np.hypot(I.X-sx,I.Z-sz)>17
    I.forest('warped' if A[4]=='warped' else 'crimson',.022,where=quiet*away*open_*sm(-.1,.3,n1)*1.,on=(A[4],),size=(.7,1.2))
    for i in range(26):
        a=act+r.uniform(-1.2,1.2)*(1 if i<16 else 2.4);q_=r.uniform(.45,.9);x,z=P(a,q_*85);y=I.at(x,z)
        if y>3: s=r.uniform(1,2.6);I.ball(x,y+s*.3,z,s,A[2] if i%3 else 'obsidian',over=False)
    # lava tube: a drained vein from the quiet slope into the crater wall
    ta=I.face-hand*.12;q0=P(ta,50);y0=I.at(*q0);tx,tz=P(ta,30);I.tube([(*q0,0)[0:1]+(y0+1,)+(q0[1],),(tx,y0+3,tz),(P(ta+.2,18)[0],y0+6,P(ta+.2,18)[1])],[2.6,3.4,5],None);cxx,czz=P(ta+.2,18);I.put(cxx,y0+2,czz,'chest')
    lx,lz=xz(I,84,hand*24);pier(I,*xz(I,88,hand*24),I.face,14);ship(I,*xz(I,108,hand*14),I.face+2.8)
    I.label(lx,lz,'Quiet harbour',2);I.label(sx,sz,'Ash flat (building shelf)');I.label(*P(I.face-hand*.35,37),'Switchback climb');I.label(*P(0,0),'Crater lake',rim-10);I.label(*q0,'Secret: drained lava tube');e_=runs[ns//2][-4];I.label(*e_,'Lava falls push ships off',12);I.label(px,pz,'Parasite cone');return I
# ---------------------------------------------------------------- 5
def the_rift(seed=1,n=250):
    "one island torn in two; the walls would still fit together"
    I=new(n,125,seed,[('Crimson against warped','crimson','warped','netherrack','netherrack'),('Crimson against soul sand','crimson','soul_sand','netherrack','deepslate'),('Warped against basalt','warped','basalt','netherrack','blackstone')]);r=I.r;A=I.pal;U,W=uv(I);p1,p2=r.uniform(0,TAU,2)
    amp=r.uniform(7,12);C=lambda u:amp*np.sin(u/r1+p1)+5*np.sin(u/13+p2);r1=r.uniform(28,38);side0=W-C(U);side=np.where(side0>0,1,-1);ad=np.abs(side0);sh=r.uniform(7,14)*r.choice([-1,1])
    u=U+side*sh+10*fbm(I.X/32,I.Z/32,seed+1,3);w=np.abs(W)-6;w=w+9*fbm(I.X/30,I.Z/30,seed+2,3);S=side>0
    gw=7.5+np.where(U>-40,sm(-40,95,U)*13,0)+1.6*fbm(U/7,side*0+W*0,seed+3,2);q=np.hypot(u/96,w/np.where(S,r.uniform(78,90),r.uniform(68,80)))+.12*fbm(I.X/22,I.Z/22,seed+4,3)
    HA,HB=r.uniform(50,62),r.uniform(36,46);H=np.where(S,HA,HB);env=np.clip(1-(U+18)**2/105**2,0,1)**.6;lift=np.exp(-(ad/np.where(S,30,36))**1.6);st=9.;x_=(5+H*lift*env+6*fbm(I.X/24,I.Z/24,seed+5,3))/st;fr=x_-np.floor(x_);h=st*(np.floor(x_)+sm(.45,1,fr))*.75+x_*st*.25;h=np.maximum(h,4+2*fbm(I.X/15,I.Z/15,seed+6,2))
    h=-14+(h+14)*sm(1.04,.93,q);cut=sm(gw,gw+2.2,ad);hd=r.uniform(26,31);uh=-46+r.uniform(-6,6)
    fl_=np.where(U<uh,hd+2*fbm(I.X/9,I.Z/9,seed+7,2),-12);inside=np.where((q<1)|(U>uh),1,0);h=np.where(inside==1,np.minimum(h,np.maximum(fl_,0)*(fl_>0)+fl_*(fl_<0)+cut*(h-fl_)),h)
    # shelves
    sa=xz(I,8,58);sb=xz(I,20,-56);h=flat(h,I,*sa,17,6,10);h=flat(h,I,*sb,17,6,10)
    way=[(*xz(I,66,-34),3),(*sb,6),(*xz(I,-14,-58),12),(*xz(I,-34,-44),22),(*xz(I,-20,C(-20)-22),HB*.80),(*xz(I,6,C(6)-16),HB*.85)];h=road(h,I,way,4,4)
    land(I,h,A[3],1.2);S3=S[...,None];k=I.v==m(A[3]);I.v[k&~S3]=m(A[4]);v=I.v.copy();bands(I,[('netherrack',5),('brick_red',1),('netherrack',4),('blackstone',2),('crimson',1)],A[3],wob=4)
    if A[4]!='netherrack': bands(I,[(A[4],4),('netherrack',2),(A[4],5),('blackstone',1)],A[4],seed=3,wob=4)
    clean(I);n1=fbm(I.X/15,I.Z/15,seed+12,3);T=np.where(S,m(A[1]),m(A[2])).astype(np.uint8);T[(n1>.45)]=m('netherrack');T[(n1<-.5)]=m('blackstone');I.skin(T,'netherrack',2,on=ROCK+('crimson',),beach='blackstone',beach_h=1,bed=None,max_slope=1.5)
    # lava: head pool, falls, gorge floor
    run=(ad<gw*.62)&(U<uh+1)&(U>uh-26);f=I.floor()
    for z,x in np.argwhere(run&(q<1)): I.v[z,x,I.sea+int(hd)-2:I.sea+int(hd)]=m('lava');I.v[z,x,I.sea+int(hd):I.sea+int(hd)+3]=0
    for o in np.arange(-1,1.01,.5):
        for uu in(uh+1.5,uh+2.5): x,z=xz(I,uu,C(uh)+o*gw.mean()*.42);c,s=np.cos(I.face),np.sin(I.face);I.waterfall(x,z,hd-1-(uu>uh+2)*2,c,s,3,None,-2)
    I.flood();glow(I,'magma',.13,where=(ad<gw+5)*1.,hi=22);glow(I,'magma',.05,hi=5)
    # stretched strands of rock still joining the halves
    ns=int(r.integers(7,11));us=np.linspace(uh+16,58,ns)+r.uniform(-4,4,ns);best=None
    for i,u0 in enumerate(us):
        g=7.5+sm(-40,95,u0)*13;du=2*sh*.35;c0=C(u0);la,lb=xz(I,u0+du,c0+g+3),xz(I,u0-du,c0-g-3);ya,yb=I.at(*la),I.at(*lb);y1=min(ya,yb)*r.uniform(.45,.97)
        if y1<12: continue
        t=np.linspace(0,1,15);thin=r.uniform(.9,1.9);R=thin+r.uniform(3,4.6)*np.abs(2*t-1)**2.2;y=y1-2+r.uniform(-3,3)*(2*t-1)-r.uniform(3,9)*4*t*(1-t)*.6;pts=np.c_[la[0]+(lb[0]-la[0])*t,y,la[1]+(lb[1]-la[1])*t]
        snap=r.random()<.3 and best is not None
        for a,b in(((0,5),(9,15)) if snap else ((0,15),)):
            Q=pts[a:b].copy();RR=R[a:b].copy()
            if snap:
                e=np.linspace(0,1,len(Q))**2*7;Q[:,1]-=e if a==0 else e[::-1];RR[-1 if a==0 else 0]=.6
            half=len(Q)//2;ma,mb=('crimson_stem' if A[1]=='crimson' else 'netherrack'),('warped_stem' if A[2]=='warped' else A[4]);I.tube(Q[:half+1],RR[:half+1],ma if a==0 else mb,False);I.tube(Q[half:],RR[half:],mb if a or not snap else ma,False)
        if not snap and (best is None or thin>best[0]): best=(thin,(la[0]+lb[0])/2,(la[1]+lb[1])/2,y1-6)
    pts=[p[:2] for p in way];I.path(curve(pts),3,'path' if 0 else 'gravel');aw=(seg(I.X,I.Z,pts)[0]>3)&(np.hypot(I.X-sa[0],I.Z-sa[1])>14)&(np.hypot(I.X-sb[0],I.Z-sb[1])>14)&(ad>gw+3);den=sm(-.25,.3,fbm(I.X/24,I.Z/24,seed+16,2))
    for nm,msk in((A[1],S),(A[2],~S)):
        if nm in('crimson','warped'): I.forest(nm,.03,where=den*aw*msk,min_h=4,size=(.8,1.45),on=(nm,));I.scatter([nm+'_cap'],.05,where=aw*msk*1.,min_h=2,max_slope=1.4,on=(nm,))
        else: I.scatter(['soul_fire'],.006,where=aw*msk*1.,min_h=3,max_slope=1,on=(nm,));I.scatter(['basalt','blackstone'],.01,where=aw*msk*1.,height=(1,5),max_slope=1.2)
    for s_,nm in((1,A[1]),(-1,A[2])):
        if nm in('crimson','warped'):
            for _ in range(2): x,z=xz(I,r.uniform(-30,40),s_*r.uniform(38,60));fungus(I,x,z,r.uniform(18,27),r.uniform(10,14),nm+'_stem',nm+'_cap','wool_red' if nm=='crimson' else 'prismarine',strands=8,roots=5)
    x,z=xz(I,uh+8,C(uh+8)+9);ex,ez=xz(I,uh+4,C(uh+4)+17);I.tube([(x,5,z),(ex,5,ez)],3,None);I.put(ex,2,ez,'chest')
    lp=xz(I,68,-36);pier(I,*xz(I,74,-34),I.face+.0,13);ship(I,*xz(I,62,C(62)+0),I.face+3.14);ship(I,*xz(I,104,-20),I.face+2.6)
    I.label(*lp,'Landing',2);I.label(*sb,'Lower shelf (building ground)');I.label(*xz(I,-34,-44),'Climb behind the lip');I.label(best[1],best[2],'Crossing strand',best[3]);I.label(*xz(I,uh,C(uh)),'Head falls',hd);I.label(ex,ez,'Secret: cave beside the falls',4);I.label(*xz(I,10,C(10)+22),'High lip',HA*.8);return I
# ---------------------------------------------------------------- 6
def soul_terraces(seed=1,n=250):
    "wide silent steps of soul sand with tilted pillars wading out of the lava"
    I=new(n,95,seed,[('Soul sand and basalt','soul_sand','mud','basalt','deepslate',None),('Ashen','mud','gravel','tuff','andesite',None),('Warped fringe','soul_sand','mud','blackstone','basalt','warped')]);r=I.r;A=I.pal;hand=I.hand=r.choice([-1,1]);U,W=uv(I);W=W*hand
    x,z=I.X+14*fbm(I.X/38,I.Z/38,seed+1,3),I.Z+14*fbm(I.X/38,I.Z/38,seed+2,3);u,w=uv(I)[0]+14*fbm(I.X/38,I.Z/38,seed+1,3),W+14*fbm(I.X/38,I.Z/38,seed+2,3);q=np.hypot((u+2)/94,w/104)+.10*fbm(I.X/20,I.Z/20,seed+3,3)
    I.mood=((.98,.80,.74),(.62,.52,.60));ht=r.uniform(44,54);pu,pw=-44+r.uniform(-8,8),r.uniform(18,40);d=np.hypot((u-pu)*.92,(w-pw)*.72);b=ht*np.clip(1-(d/118),0,1)**1.25+5*fbm(I.X/46,I.Z/46,seed+4,2)
    bu,bw=30+r.uniform(-6,6),-20+r.uniform(-14,6);bow=np.exp(-(np.hypot(u-bu,(w-bw)*.75)/34)**2.2);b=b*(1-.62*bow);n0=int(r.integers(6,9));st=ht/n0;t=b/st+.35*fbm(I.X/26,I.Z/26,seed+5,3);k=np.floor(t);fr=t-k
    h=3.5+st*(k+sm(.80,.98,fr)+.13*fr)*.96+.8*fbm(I.X/8,I.Z/8,seed+6,2);h=np.maximum(h,3);rag=sm(1.02,.95,q);h=-14+(h+14)*rag
    # sunken court at the head of the steps
    hx,hz=xz(I,pu+2,hand*pw);hd=np.hypot(I.X-hx,I.Z-hz)+4*fbm(I.X/13,I.Z/13,seed+7,3);cap=ht*.9;h=np.where(hd<23,np.maximum(h,cap),h);h=h-7*sm(14,10,hd)
    way=[(*xz(I,86,hand*-22),3),(*xz(I,58,hand*-24),5),(*xz(I,24,hand*-20),8),(*xz(I,-2,hand*-34),14),(*xz(I,-30,hand*-22),ht*.5),(*xz(I,-20,hand*8),ht*.68),(hx+(-hx+0)*.25,hz*.75,cap-1),(hx,hz,cap-7)];h=road(h,I,way,5,3)
    land(I,h,A[4] if 0 else A[3],.9,(11,5,11));undercut(I,3.5*(u<0),6);bands(I,[(A[3],3),(A[4],2),('netherrack',1),(A[3],2)],A[3],wob=2);clean(I)
    n1=fbm(I.X/13+I.Z/40,I.Z/22,seed+12,3);f=I.floor();hh=f-I.sea+1;edge=nd.maximum_filter(f,5)-f;T=ids(I,A[1],(A[2],n1>.18),('gravel',(edge>3)&(n1>-.2)),(A[3],n1<-.58))
    if A[5]: T[(hh<14)&(fbm(I.X/24,I.Z/24,seed+13,2)>.12)]=m(A[5])
    I.skin(T,'soul_sand',2,on=ROCK+('andesite',),beach='gravel',beach_h=1,bed=None,max_slope=1.6);I.flood();glow(I,'magma',.05,hi=3)
    # drowned pillars: two wandering files, taller at sea, sinking as they come ashore
    def pillar(x,z,H,R,a,ln,sink=8):
        y=I.at(x,z);dx,dz=np.cos(a)*ln,np.sin(a)*ln;tl=r.uniform(-1.3,1.3);t2=r.uniform(-1.3,1.3);S=int(r.integers(5,8));pz_=r.uniform(0,6)
        def f(X,Y,Z):
            v=Y-y;p,q=X-x-dx*v,Z-z-dz*v;g=np.arctan2(q,p)+pz_;rad=np.hypot(p,q)*(np.cos((g%(TAU/S))-np.pi/S))/np.cos(np.pi/S)*1.06;er=.9*fbm(X/4+Y/5,Z/4-Y/6,seed+9,2);return np.maximum(rad-R*(1+.0*v+.22*sm(4,-2,v))+er-1.1*sm(3,-3,v),v-H-tl*p-t2*q)
        M=R*2+abs(ln)*H+4;I.sdf(f,A[3],x-M,x+M,y-sink,y+H+R*2,z-M,z+M);
        for i in range(int(r.integers(1,4))): g=r.uniform(0,TAU);s=r.uniform(1,2);e=R+r.uniform(1,4);xx,zz=x+np.cos(g)*e,z+np.sin(g)*e;I.ball(xx,max(I.at(xx,zz),-2)+s*.2,zz,s,A[4],over=False)
    np_=int(r.integers(6,9))
    for s_ in(-1,1):
        for i in range(np_):
            tt=i/(np_-1);uu=106-tt*96;ww=-22+s_*(17+5*np.sin(i*1.3+seed))+r.uniform(-3,3);x,z=xz(I,uu,hand*ww)
            if r.random()<.14: continue
            H=(30-17*tt)*r.uniform(.45,1.2)+(10 if I.at(x,z)<1 else 0);pillar(x,z,H,r.uniform(3.4,5.4),r.uniform(0,TAU),r.uniform(.05,.36)*(1.3-tt))
    for i in range(int(r.integers(7,12))):
        g=r.uniform(0,TAU);x,z=np.cos(g)*r.uniform(88,112),np.sin(g)*r.uniform(88,112)
        if np.cos(g-I.face)<.75 and I.at(x,z)<8: pillar(x,z,r.uniform(6,30),r.uniform(2.6,4.2),r.uniform(0,TAU),r.uniform(0,.3))
    ring=int(r.integers(7,10))
    for i in range(ring):
        g=i/ring*TAU+.2;x,z=hx+np.cos(g)*19,hz+np.sin(g)*19
        if seg(np.array(x),np.array(z),[p[:2] for p in way])[0]>6: pillar(x,z,r.uniform(9,24),r.uniform(2.4,3.2),g+np.pi,r.uniform(.02,.16))
    f=I.floor();fire=(ridge(I.X/30,I.Z/30,seed+20,2)>.84)&(nd.maximum_filter(f,7)-f>3);pts=[p[:2] for p in way];aw=seg(I.X,I.Z,pts)[0]>3;I.scatter('soul_fire',.30,where=fire*aw*1.,min_h=3,max_slope=1.6);I.scatter('soul_fire',.0022,where=aw*1.,min_h=3,max_slope=1.2)
    I.path(curve(pts),3,'gravel' if A[1]!='mud' else 'soul_sand')
    k=(hd<5.5);top(I,k,'soul_fire');k=(hd>=5.5)&(hd<7);top(I,k,'blackstone')
    for i in range(6): g=i/6*TAU;I.put(hx+np.cos(g)*10,I.at(hx+np.cos(g)*10,hz+np.sin(g)*10),hz+np.sin(g)*10,'soul_fire')
    if A[5]: I.forest('warped',.02,min_h=3,on=('warped',),where=aw*1.)
    I.forest('dead',.0009,where=aw*(hd>26)*1.,min_h=5,size=(.9,1.5))
    sx,sz=xz(I,pu-26,hand*pw);I.tube([(hx,cap-13,hz),((hx+sx)/2,cap-15,(hz+sz)/2),(sx,cap-17,sz)],[5,3,2.5],None);I.tube([(hx,cap-13,hz),(hx,cap-7,hz)] if 0 else [(sx,cap-17,sz),(*xz(I,pu-72,hand*pw),0)[:1]+(cap-18,)+(xz(I,pu-72,hand*pw)[1],)],2.5,None);I.put(hx+3,I.sea*0+cap-17,hz,'chest')
    pier(I,*xz(I,86,hand*-22),I.face,13);ship(I,*xz(I,116,hand*-14),I.face+2.9)
    I.label(*xz(I,84,hand*-22),'Landing between the pillars',2);I.label(*xz(I,30,hand*-20),'Wading pillars');I.label(*xz(I,20,hand*34),'Wide steps (building ground)');I.label(*xz(I,-30,hand*-22),'Turning stair');I.label(hx,hz,'Payoff: sunken fire court');I.label(sx,sz,'Secret: crypt below the court',cap-10);return I
# ---------------------------------------------------------------- 8
def stilled_wave(seed=1,n=230):
    "a breaker of lava that froze to obsidian in the act of curling over; ships land inside the curl"
    I=new(n,130,seed,[('Obsidian and ember','obsidian','blackstone','basalt','magma','crimson'),('Red slag','brick_red','netherrack','terracotta_brown','magma','crimson'),('Soul glass','deepslate','obsidian','basalt','soul_fire','warped')]);r=I.r;A=I.pal;hand=I.hand=r.choice([-1,1]);U,W=uv(I);W=W*hand
    L=r.uniform(88,98);Hm=r.uniform(80,94);bow=r.uniform(.0012,.0024);pk=r.uniform(26,44);we=pk+r.uniform(8,14);tp=r.uniform(1.5,2.0);rib=r.uniform(4.5,6);sd=seed+7;drop=r.uniform(.56,.66)
    # back of the wave: long ripples, shelf at the rear
    u=U+bow*W*W*1.1-8;t=np.where(W>pk,0,(pk-W)/(L+pk));br=sm(we+3,we-1,W+4*fbm(U/9,W*0,seed+31,3))
    Hw=.01+br*Hm*np.clip(1-t**tp,0,1)**.95*(1+.06*fbm(W/11,W*0,sd,2));ub=-u;bk=np.clip(1-ub/(20+Hw*.95),0,1);hb=np.where(ub>0,(Hw-1)*bk**1.55,0)+(3+2.2*fbm(I.X/18,I.Z/18,seed+2,3));swl=2.2*np.sin(ub/6.5+2.5*fbm(I.X/30,I.Z/30,seed+3,2))*sm(0,20,ub)*bk;hb=hb+swl
    ed=np.hypot((U+18)/80,W/98)+.12*fbm(I.X/22,I.Z/22,seed+4,3);floor=3+1.8*fbm(I.X/14,I.Z/14,seed+5,3);h=np.where(ub>0,np.maximum(hb,floor),floor);h=-14+(h+14)*sm(1.02,.94,ed)
    bay=sm(38,48,u-10*fbm(I.X/16,I.Z/16,seed+6,2)+.0009*W*W);h=h*(1-bay)-14*bay
    ry=xz(I,-62,hand*(pk*.3+6));h=flat(h,I,*ry,18,8,12);land(I,h,A[2],.9)
    # the breaking crest, solved section by section across the wave
    c,s=np.cos(I.face),np.sin(I.face);N=int(4*L)
    foam={'obsidian':'tuff','brick_red':'terracotta_white','deepslate':'calcite'}[A[1]]
    C={}
    def crest(X,Y,Z,mode=None):
        if not C: C.update(profile(X,Y,Z))
        return C[mode]
    def profile(X,Y,Z):
        o={}
        uu=X*c+Z*s;ww=(-X*s+Z*c)*hand;uu=uu+bow*ww*ww*1.1-8;tt=np.where(ww>pk,0,(pk-ww)/(L+pk));w1=fbm(ww/11,ww*0,sd,2);H=Hm*np.clip(1-tt**tp,0,1)**.95*(1+.06*w1)+.01
        fin=.5+.5*np.sin(ww/rib+3*fbm(ww/19,ww*0,sd+3,2));reach=H*(.74+.10*w1+.12*fin**2);lipy=H*(drop+.15*(1-fin)+.05*w1)                 # fingers of the falling lip
        a=np.clip(uu/reach,-1,1);out=np.where(uu<0,H*np.clip(1+uu/(20+H*.95),0,1)**1.55,lipy+(H-lipy)*np.sqrt(np.clip(1-np.abs(a)**2.3,0,1)))       # top skin
        bu,bv=reach*.34,H*.39;ru,rv=reach*.58+1.2*np.sin(Y/3.1+fin),H*.45+.8*fin;q=np.hypot((uu-bu)/ru,(Y-bv)/rv);inn=q-1                              # barrel
        flow=1.1*np.sin(2.2*np.arctan2(Y-bv,uu-bu)*4+ww/3.4+4*fbm(ww/16,Y/20,sd+9,2));d=np.maximum(Y-out,-(inn*np.minimum(ru,rv)+flow*.8))
        d=np.maximum(d,uu-reach);d=np.where((uu>bu)&(Y<lipy-2*fin),9,d);d=np.where(uu<-34,9,d)
        d=np.maximum(d,ww-we-4*fbm(uu/8,Y/8,sd+20,3))
        d=np.where(H<5,9,d);wv=fbm(uu/14,ww/14,sd+22,2);o[None]=d;o['layer']=np.where(np.sin(q*24+1.5*wv)>.25,d,9)
        o['core']=np.where((np.abs(np.sin(q*12+.75*wv+.8))<.10)&(ww>we-7)&(uu>-20),d,9);o['barrel']=np.where((H>6)&(uu<bu+3)&(Y>5),inn*np.minimum(ru,rv)+flow*.8,9);o['foam']=np.where(uu>reach*(.90+.06*fin),d,9);return o
    B=(-n/2,n/2,-6,Hm*1.12,-n/2,n/2);I.sdf(crest,A[1],*B);I.sdf(lambda *q:crest(*q,'barrel'),None,*B);I.sdf(lambda *q:crest(*q,'layer'),A[3],*B);I.sdf(lambda *q:crest(*q,'core'),A[4],*B);I.sdf(lambda *q:crest(*q,'foam'),foam,*B)
    clean(I)
    # ember seams that still glow in the glass, strongest inside the curl
    f3=I.v;e=np.zeros(f3.shape,bool);ai=f3==0;e[1:]|=ai[:-1];e[:-1]|=ai[1:];e[:,1:]|=ai[:,:-1];e[:,:-1]|=ai[:,1:];e[...,1:]|=ai[...,:-1]
    zi,xi,yi=np.nonzero(e&(I.Y>I.sea+2)&np.isin(f3,[m(A[1]),m(A[2])])&(u>-14)[...,None]);ww=W[zi,xi];yy=yi-I.sea;q=np.abs(fbm((ww+3.2*np.sin(yy/8.+ww/17))/12,yy/60.,seed+11,2));inside_=u[zi,xi]<6
    k=(q<np.where(yy<Hm*.55,.042,.018))&(fbm(ww/20,yy/14.,seed+12,2)>-.15);I.v[zi[k],xi[k],yi[k]]=m(A[4])
    f=I.floor();hh=f-I.sea+1;n1=fbm(I.X/15,I.Z/15,seed+13,3);under=(np.take_along_axis(I.v,np.clip(I.sea+8+0*f[...,None],0,I.ny-1),2)[...,0]==0)&(u>0)
    I.skin(ids(I,A[3],(A[5],(u<-26-10*n1)&(n1>-.35)),('gravel',(n1>.35)&(hh<9)),('blackstone',n1<-.5)),A[2],1,where=(u<-14)|(hh<12),on=ROCK,beach='blackstone',beach_h=1,bed=None,max_slope=1.3)
    for i in range(int(r.integers(9,15))):
        x,z=xz(I,r.uniform(-30,34),hand*(we+r.uniform(5,26)));q=r.uniform(1.5,5);y=I.at(x,z)
        if y>1:I.ball(x,y+q*.2,z,q,A[1] if i%2 else A[2],over=False)
    # the floor under the curl
    y=I.sea+1
    fl_=h.round().astype(int)+I.sea-1
    zz,xx=np.nonzero((u>-6)&(u<40)&(h>1));vv=np.where(n1[zz,xx]>.1,m('gravel'),m('soul_sand'));o=fl_[zz,xx];I.v[zz,xx,o]=np.where(I.v[zz,xx,o]!=0,vv,0)
    I.flood();glow(I,'magma',.07,hi=5)
    for i in range(int(r.integers(8,13))):                                                                    # frozen spray thrown ahead of the wave
        ww=r.uniform(-.75,.75)*L;x,z=xz(I,r.uniform(44,70)-bow*ww*ww,hand*ww);hgt=r.uniform(3,13);R=r.uniform(1.6,3.6);I.tube([(x,-8,z),(x+c*hgt*.2,hgt*.6,z+s*hgt*.2),(x+c*hgt*.55,hgt,z+s*hgt*.55)],[R,R*.7,.5],A[1])
    way=[xz(I,38-bow*pk*pk,hand*pk),xz(I,24-bow*pk*pk,hand*pk),xz(I,14,hand*(we+13)),xz(I,-20,hand*(we+17)),xz(I,-46,hand*(we+8)),ry,xz(I,-36,hand*(pk+6)),xz(I,-14-bow*pk*pk,hand*pk)];I.path(curve(way),3,'soul_sand')
    aw=(seg(I.X,I.Z,way)[0]>3)&(np.hypot(I.X-ry[0],I.Z-ry[1])>16)
    I.forest('warped' if A[5]=='warped' else 'crimson',.022,where=aw*(u<-20)*1.,on=(A[5],),min_h=3,size=(.7,1.2),max_h=26)
    for i in range(9):
        ww=pk+(i-4)*13;x,z=xz(I,8-bow*ww*ww+r.uniform(-3,3),hand*ww);yy=int(np.interp(0,[0,1],[0,1])+samp(I,h,x,z))
        if yy>1: I.put(x,yy,z,'blackstone');I.put(x,yy+1,z,'soul_fire' if A[4]=='soul_fire' else 'shroomlight')
    hx,hz=xz(I,-9-bow*(pk-22)**2,hand*(pk-22));I.tube([(*xz(I,6-bow*(pk-22)**2,hand*(pk-22)),0)[:1]+(5,)+(xz(I,6-bow*(pk-22)**2,hand*(pk-22))[1],),(hx,6,hz)],[2.2,6],None);I.put(hx,2,hz,'chest')
    lx,lz=xz(I,38-bow*pk*pk,hand*pk);pier(I,*xz(I,34-bow*pk*pk,hand*pk),I.face,18);ship(I,*xz(I,50-bow*pk*pk,hand*(pk+14)),I.face+3.0);ship(I,*xz(I,92,hand*(pk-30)),I.face+2.7)
    I.label(lx,lz,'Landing under the curl',2);I.label(*xz(I,10,hand*pk),'The breaking crest',Hm*.8);I.label(*xz(I,-14,hand*(we+16)),'Round the broken end');I.label(*ry,'Back shelf (building ground)');I.label(*xz(I,-14-bow*pk*pk,hand*pk),'Crest walk, 80 up',Hm*.9);I.label(hx,hz,'Secret: ember pocket',5);return I
# ---------------------------------------------------------------- 7
def _fortress(I,x,z,yd,k=0,L=34):
    "massing stand-in for the pack's fortress: decks and towers on tall piers"
    r=I.r
    def deck(x0,z0,x1,z1):
        a,b=min(x0,x1)-2,min(z0,z1)-2;c,d=max(x0,x1)+2,max(z0,z1)+2;I.box(a,yd,b,c,yd+1,d,'brick_nether');I.box(a,yd+2,b,c,yd+3,d,'brick_red',True);I.box(a+1,yd+2,b+1,c-1,yd+5,d-1,None or 'air');n=max(abs(x1-x0),abs(z1-z0))
        for q in range(0,int(n)+1,11):
            px,pz=x0+np.sign(x1-x0)*q,z0+np.sign(z1-z0)*q;y=max(I.at(px,pz) if I.at(px,pz)<yd-1 else yd-6,-9)
            for o in(-2,2):
                qx,qz=(px,pz+o) if x0!=x1 else (px+o,pz);I.box(qx,-10 if y<1 else y-3,qz,qx+(1 if x0!=x1 else 0),yd,qz+(0 if x0!=x1 else 1),'brick_nether')
            for o in(-1,1):
                qx,qz=(px+o*3,pz) if x0!=x1 else (px,pz+o*3);I.box(qx-1,yd-3,qz-1,qx+1,yd-1,qz+1,'brick_nether',over=False)
    deck(x-L,z,x+L,z);deck(x,z-L*.8,x,z+L*.8);deck(x+L*.6,z,x+L*.6,z-L*.7)
    for tx,tz,h,w in((x,z,15,6),(x-L,z,10,5),(x+L,z,9,5),(x,z+L*.8,12,5),(x+L*.6,z-L*.7,8,5)):
        I.box(tx-w,yd-2,tz-w,tx+w,yd+h,tz+w,'brick_nether');I.box(tx-w+1,yd-4,tz-w+1,tx+w-1,yd-3,tz+w-1,'brick_red')
        for a in(-w,w-2):
            for b in(-w,w-2): I.box(tx+a,-10,tz+b,tx+a+2,yd,tz+b+2,'brick_nether')
        I.box(tx-w-1,yd+h,tz-w-1,tx+w+1,yd+h+1,tz+w+1,'brick_red');I.box(tx-w+1,yd+h+2,tz-w+1,tx+w-1,yd+h+3,tz+w-1,'brick_nether')
        for a in range(-w-1,w+2,3):
            for q in((a,-w-1),(a,w+1),(-w-1,a),(w+1,a)): I.box(tx+q[0],yd+h+2,tz+q[1],tx+q[0],yd+h+3,tz+q[1],'brick_nether')
        for a in(-2,2):
            for q in((a,-w),(a,w),(-w,a),(w,a)): I.box(tx+q[0],yd+4,tz+q[1],tx+q[0],yd+7,tz+q[1],'lantern')
def _bastion(I,x,z,y):
    "massing stand-in for the pack's bastion"
    I.box(x-17,y-5,z-14,x+17,y+9,z+14,'brick_black',True);I.box(x-17,y-5,z-14,x+17,y-1,z+14,'blackstone');I.box(x-3,y,z-14,x+3,y+6,z-14,'air')
    for a,b,h in((-17,-14,15),(17,-14,13),(-17,14,17),(17,14,14)): I.box(x+a-4,y-6,z+b-4,x+a+4,y+h,z+b+4,'brick_black');I.box(x+a-5,y+h,z+b-5,x+a+5,y+h+1,z+b+5,'blackstone')
    I.box(x-7,y,z-2,x+7,y+18,z+9,'brick_black');I.box(x-8,y+18,z-3,x+8,y+19,z+10,'blackstone');I.box(x-3,y+20,z+1,x+3,y+20,z+6,'gold');I.box(x-1,y+8,z-2,x+1,y+13,z-2,'lantern')
    for a in range(-15,16,3): I.box(x+a,y+10,z-14,x+a,y+11,z-14,'brick_black');I.box(x+a,y+10,z+14,x+a,y+11,z+14,'brick_black')
def nether_mainland(seed=1,n=420,structures=True):
    "a continent: five biomes around a lava-crowned table mountain"
    I=new(n,118,seed,[('Five biomes, red rock','netherrack','blackstone','brick_red'),('Five biomes, black rock','blackstone','netherrack','basalt'),('Five biomes, brown rock','terracotta_brown','netherrack','blackstone')],sea=12);r=I.r;A=I.pal;hand=I.hand=r.choice([-1,1]);U,W=uv(I);W=W*hand
    wx,wz=I.X+26*fbm(I.X/70,I.Z/70,seed+1,4),I.Z+26*fbm(I.X/70,I.Z/70,seed+2,4)
    ff=np.zeros(U.shape);nb=int(r.integers(5,8))
    for i in range(nb):
        g=I.face+i/nb*TAU+r.uniform(-.35,.35);R=r.uniform(84,112);cx,cz=np.cos(g)*R,np.sin(g)*R;ff=np.maximum(ff,1.25-np.hypot(wx-cx,wz-cz)/r.uniform(62,86))
    ff=np.maximum(ff,1.5-np.hypot(wx,wz)/90)
    ff=ff-1.3*np.exp(-((np.hypot(I.X-xz(I,196,0)[0],I.Z-xz(I,196,0)[1]))/62)**2)                                 # the great front harbour
    h=5+3*sm(.25,.9,ff)+2.6*fbm(I.X/30,I.Z/30,seed+3,4)
    tu,tw=-28+r.uniform(-10,10),hand*0+r.uniform(-18,18);tx,tz=xz(I,tu,hand*tw);dt=np.hypot((wx-tx),(wz-tz)*r.uniform(1.0,1.25));Ht=r.uniform(60,70)
    m1=sm(82,66,dt+9*ridge(I.X/33,I.Z/33,seed+4,3));m2=sm(58,49,dt+9*ridge(I.X/27,I.Z/27,seed+5,3));m3=sm(36,30,dt+6*fbm(I.X/17,I.Z/17,seed+6,3));h=h+14*m1+(Ht*.52-14)*m2+(Ht*.48)*m3+3*fbm(I.X/15,I.Z/15,seed+7,3)*m1;lk=np.hypot(I.X-tx,I.Z-tz)+4*fbm(I.X/10,I.Z/10,seed+8,2);lakeY=np.round(Ht-1);h=np.where(lk<19,lakeY+2*sm(13,17,lk)-6*sm(13,10,lk),h)
    # biome sectors around the mountain
    order=r.permutation(5);ps=[(np.cos(I.face+i/5*TAU+.4)*112,np.sin(I.face+i/5*TAU+.4)*112) for i in range(5)];D=np.stack([np.hypot(wx-a+10*fbm(I.X/20,I.Z/20,seed+40,2),wz-b) for a,b in ps]);B=np.array(order)[D.argmin(0)];c5=lambda b:ps[int(np.where(order==b)[0][0])]     # 0 crimson 1 warped 2 delta 3 soul 4 wastes
    cx,cz,rd,e=vor(I,6);pch=fbm(cx/24,cz/24,seed+20,3);dl=(B==2)&(ff>.28)&(m1<.3);h=np.where(dl,np.round(5+15*sm(.0,.55,pch)*(.5+rd)+3*rd-9*(pch<-.22)),h)
    sl_=(B==3)&(m1<.4);h=np.where(sl_,3+7*np.floor(1.6+1.6*fbm(I.X/42,I.Z/42,seed+21,2)+.0)*.8+1.4*fbm(I.X/9,I.Z/26,seed+22,2),h);h=np.where((B==4)&(m1<.4),h+7*sm(.55,.8,ridge(I.X/40,I.Z/40,seed+23,3)),h)
    # rivers from the crown lake
    runs=[];mk=np.zeros(U.shape,bool);bk=np.zeros(U.shape);nr=int(r.integers(2,4))
    for i,g in enumerate([I.face+hand*.22,I.face+hand*2.3,I.face-hand*1.9][:nr]):
        x,z=tx+np.cos(g)*11,tz+np.sin(g)*11;p=trace(I,h,x,z,g,90,4,1.3,.55);p=curve(p[::3],4);runs.append(p);d,t=seg(I.X,I.Z,p);w=3+5*t+1.3*fbm(I.X/11,I.Z/11,seed+24+i,2);mk|=d<w;bk=np.maximum(bk,sm(w+11,w,d)*(dt>30))
    h=np.where(ff>.15,h*(1-.55*bk*(1-m2))+.55*bk*(1-m2)*2.5,h);h=np.where(mk,h-1.5,h)
    cs=sm(.17,.23,ff+.05*fbm(I.X/14,I.Z/14,seed+9,3));h=-10+(h+10)*cs
    # building shelves: fortress over the harbour shallows, bastion on a dry plain, each on its own ground
    fx,fz=xz(I,104,hand*58);bx,bz=xz(I,60,hand*-104);h=np.where(np.hypot(I.X-fx,I.Z-fz)<30,np.maximum(h,1.5),h);h=flat(h,I,fx,fz,28,7,14);h=flat(h,I,bx,bz,29,9,12)
    gx,gz=xz(I,-118,hand*30);h=flat(h,I,gx,gz,26,8,12)
    land(I,h,A[1],1.25,(15,8,15));f=I.floor();bands(I,[(A[1],8),(A[3],2),(A[1],5),(A[2],1),(A[1],7),(A[3],3)],A[1],wob=8);k=I.v==m(A[1])
    n1=fbm(I.X/19,I.Z/19,seed+12,3);T=ids(I,'crimson',('warped',B==1),('basalt',B==2),('soul_sand',B==3),('netherrack',B==4),('blackstone',(B==2)&(rd>.7)),('mud',(B==3)&(n1>.25)),('gravel',(B==4)&(n1>.35)),('netherrack',(B<2)&(n1>.45)),('soul_sand',(B==4)&(n1<-.5)));T[(m2>.6)&(B!=1)&(B!=0)]=m('basalt')
    I.skin(T,'netherrack',2,on=ROCK,beach='blackstone',beach_h=1,bed=None,max_slope=1.5);z,x=np.nonzero(dl)
    q=I.v[z,x];b_=np.isin(q,[m(a) for a in('netherrack',A[1],A[2],A[3],'brick_red')]);q[b_]=np.broadcast_to(np.where(rd[z,x]>.7,m('blackstone'),m('basalt'))[:,None],q.shape)[b_];I.v[z,x]=q
    f=I.floor();lava_run(I,mk&(f>=I.sea)&(lk>11));L=lk<14
    for y in range(int(lakeY)-7,int(lakeY)): I.v[L&(I.v[:,:,I.sea+y]==0),I.sea+y]=m('lava')
    I.flood();clean(I);edge=nd.binary_dilation(mk,iterations=2)&~mk;top(I,edge&(I.r.random(h.shape)<.4),'magma');glow(I,'magma',.05,hi=5)
    aw=(np.hypot(I.X-fx,I.Z-fz)>33)&(np.hypot(I.X-bx,I.Z-bz)>31)&(np.hypot(I.X-gx,I.Z-gz)>25)&~nd.binary_dilation(mk,iterations=4);den=sm(-.2,.3,fbm(I.X/30,I.Z/30,seed+16,3))
    I.forest('crimson',.02,where=den*aw*(B==0),min_h=3,on=('crimson',),size=(.8,1.5));I.forest('warped',.02,where=den*aw*(B==1),min_h=3,on=('warped',),size=(.8,1.5));I.scatter('soul_fire',.006,where=aw*(B==3)*1.,min_h=3,max_slope=1.2);I.forest('dead',.0008,where=aw*(B==3)*1.,min_h=3,size=(1,1.7))
    I.scatter(['blackstone','basalt'],.004,where=aw*(B==4)*1.,height=(1,4),max_slope=1.2);I.scatter('magma',.05,where=(B==2)*(e<.8)*(pch<0)*1.,height=1) if 0 else None
    for b,st,cp,sp in((0,'crimson_stem','crimson_cap','wool_red'),(1,'warped_stem','warped_cap','prismarine')):
        px,pz=c5(b)
        for i in range(int(r.integers(4,7))):
            x,z=px+r.uniform(-42,42),pz+r.uniform(-42,42);y=I.at(x,z)
            if 3<y<24 and aw[int(z+n/2),int(x+n/2)]: s=r.uniform(.8,1.35);fungus(I,x,z,28*s,17*s,st,cp,sp,strands=10,roots=5)
    dx,dz=c5(2)
    for i in range(int(r.integers(5,9))):
        x,z=dx+r.uniform(-45,45),dz+r.uniform(-45,45)
        if I.at(x,z)>2: s=r.uniform(3,6);H=r.uniform(14,38);I.cyl(x,-6,I.at(x,z)+H,z,s,'basalt',s*.55)
    if structures: _fortress(I,fx,fz,24);_bastion(I,bx,bz,9)
    lx,lz=xz(I,150,0)
    q=150
    while q>30 and I.at(*xz(I,q,-6*hand))<1:q-=2
    lx,lz=xz(I,q,-6*hand);pier(I,lx,lz,I.face,18);ship(I,*xz(I,min(q+34,170),hand*6),I.face+2.6);ship(I,*xz(I,178,hand*-30),I.face+3.3)
    cvx,cvz=xz(I,tu+30,hand*tw-14);k=runs[0][len(runs[0])//4]
    a=np.array([tx,tz]);kk=np.array(k);dr=(kk-a)/np.linalg.norm(kk-a);s1=a+dr*40;y=I.at(*s1);I.tube([(s1[0]+dr[0]*6,20,s1[1]+dr[1]*6),(s1[0]-dr[0]*12,20,s1[1]-dr[1]*12)],[3,5],None);I.put(s1[0]-dr[0]*12,16,s1[1]-dr[1]*12,'chest')
    I.label(lx,lz,'Harbour landing',2);I.label(fx,fz,'Fortress shelf',44);I.label(bx,bz,'Bastion shelf',30);I.label(gx,gz,'Free building shelf');I.label(tx,tz,'Payoff: crown lake',lakeY);I.label(*(a+dr*62),'River of falls');I.label(s1[0],s1[1],'Secret: hall behind the falls',20);return I
# ---------------------------------------------------------------- 9
def end_temple(seed=1,n=260,boss=True):
    "a closed black bud of seven leaning monoliths over the End portal, inside a ring sea"
    pal=[('Black rock, green light','blackstone','deepslate','basalt','portal','end_stone'),('Slate, violet light','deepslate','blackstone','tuff','amethyst','purpur'),('Sea-worn, pale light','blackstone','deepslate','prismarine_dark','sea_lantern','quartz')]
    I=Isle(n,170,seed,sea=34,bed='deepslate');I.pal=pal[(seed-1)%3];I.hand=1;I.face=-np.pi/2;r=I.r;A=I.pal;X,Z=I.X,I.Z;U=-Z;W=X;R=np.hypot(X,Z);ph=np.arctan2(W,U)          # ph 0 = front
    wx,wz=X+7*fbm(X/26,Z/26,seed+1,3),Z+7*fbm(X/26,Z/26,seed+2,3);rr=np.hypot(wx,wz);cx,cz,rd,e=vor(I,5);cr=np.hypot(cx,cz);lift=fbm(cx/22,cz/22,seed+3,3)
    F=33.                                                                                                        # temple floor above the sea
    ri=r.uniform(60,66);h=np.full(X.shape,-33.);skirt=sm(ri+4,41,cr+9*lift);k=(-14+(F+14)*skirt**1.0)+(rd-.5)*7*sm(.02,.3,skirt)*sm(1,.8,skirt);h=np.maximum(h,np.where(cr<ri+8+8*lift,np.round(k),-33+20*sm(ri+26,ri+4,cr)))
    ang=np.arctan2(cx,-cz);spur=np.maximum(np.abs(cx)-23-5*lift,0)/11;hs=np.interp(-cz,[36,86,98],[F-1,3,-6]);h=np.where((-cz>30)&(-cz<100),np.maximum(h,np.round(hs-26*spur**1.3+(rd-.5)*4*(spur>0))),h)
    I.ground(h,A[1]);N=int(r.choice([7,7,9]));tw=r.choice([-1,1])*r.uniform(.28,.5);Ho=r.uniform(100,116,N);kt=int(r.integers(2,N-2));Ho[kt]=r.uniform(124,130);Ho[0],Ho[-1]=r.uniform(100,110),r.uniform(100,110);R0=r.uniform(33,36);yb=-6.;flick=r.uniform(3,13,N);sd=seed+60
    def bud(x,y,z,mode='petal'):
        f=np.arctan2(x,-z);q=np.hypot(x,z);s0=np.clip((y-20)/110,0,1);g=(f-tw*s0**1.3)%TAU;i=np.clip(np.floor(g/TAU*N),0,N-1).astype(int);H=Ho[i]-yb;s=np.clip((y-yb)/H,0,1);prof=(1+.85*s)*np.clip(1-s**1.9,0,1)**.8;th=11*(1-.55*s);off=np.where(i%2==0,2.4,-1.6)*(1-s);rc=R0*prof+off+flick[i]*sm(.62,1,s)
        if mode=='in': return np.where((q<rc-th*.5)&(y<Ho[i]*.86),-1.,1.)
        t=(g-(i+.5)*TAU/N)*np.maximum(q,4);hw=np.pi/N*np.maximum(q,4)-(1.15+.9*(1-s))
        rid=.9*np.abs(np.sin(t*.62+i))+1.4*fbm(t/9+i*7,y/26,sd,3)+.8*np.clip(1-np.abs(t)/np.maximum(hw,1),0,1)*3
        d=np.maximum(np.abs(q-rc)-th/2-np.where(q>rc,rid-1.2,0),np.abs(t)-hw-.5*fbm(y/7,t*0+i,sd+4,2));d=np.maximum(d,y-Ho[i]+4+np.abs(t)*1.1)
        if mode=='glow': return np.where((q>=rc-th*.5-.2)&(q<rc-th*.5+5)&(np.abs(t)>=hw-.5)&(y>F+2)&(y<F+52),-1.,1.)
        if mode=='liner': return np.where((q>=rc-th*.5-.8-4.5*(np.abs(t)>hw-1.2)*sm(.5,.7,s))&(q<rc-th*.5+5)&(y>F-4)&(y<F+52),-1.,1.)
        if mode=='lid': return np.where((q<rc-th*.5+3)&(np.abs(y-F-50.5)<1.6),-1.,1.)
        if mode=='seam': return np.where((np.abs(t)>=hw-.8)&(np.abs(q-rc+1.2)<th*.16)&(s<.93)&(y>F+2),-1.,1.)
        return d
    B=(-64,64,-4,133,-64,64);I.sdf(lambda *q:bud(*q),A[1],*B);I.sdf(lambda *q:bud(*q,'seam'),A[4],*B,over=False);I.sdf(lambda *q:bud(*q,'in'),None,-60,60,F+1,125,-60,60);I.sdf(lambda *q:bud(*q,'glow'),A[4],*B,over=False);I.sdf(lambda *q:bud(*q,'liner'),A[1],*B,over=False)
    # paint: vertical ribs of three dark rocks, no bands
    ra=fbm(np.sin(ph)*9+R*0,np.cos(ph)*9,seed+9,3)[...,None]+.0;pk=np.where(ra>.28,m(A[3]),np.where(ra>-.05,m(A[2]),m(A[1])));q=I.v==m(A[1]);I.v=np.where(q,pk.astype(np.uint8),I.v);clean(I)
    # outer reef: broken teeth leaning over the ring sea, thickest to windward, open toward the stair
    wind=r.uniform(-.9,.9)+np.pi;nt=int(r.integers(46,60))
    for i in range(nt):
        a=(i+r.uniform(-.4,.4))/nt*TAU;da=np.abs((a+np.pi)%TAU-np.pi);lw=np.cos(a-wind)*.5+.5
        if da<.30 or r.random()<.30*(1-lw)+.10*(np.sin(a*3+seed)>.4): continue
        rad=109+7*np.sin(a*2+seed)+r.uniform(-5,5);H=(10+34*lw**1.3)*r.uniform(.4,1.15);w=r.uniform(4,7.5)*(.7+.5*lw);x,z=np.sin(a)*rad,-np.cos(a)*rad;tx,tz=np.sin(a+r.uniform(-.06,.06))*(rad-H*.45),-np.cos(a)*(rad-H*.45);mt=A[1+int(r.integers(0,3))];I.tube([(x*1.05,-34,z*1.05),(x,-3,z),(x*.6+tx*.4,H*.55,z*.6+tz*.4),(tx,H,tz)],[w*1.9,w*1.15,w*.75,.8],mt)
    f=I.floor();hh=f-I.sea+1;n1=fbm(X/9,Z/9,seed+12,3);I.skin(ids(I,A[2],(A[3],n1>.15),('gravel',(n1<-.45))),A[1],1,where=(R>40),on=ROCK+('prismarine_dark',),beach=A[2],beach_h=2,bed='gravel',max_slope=1.6)
    # ------------ architecture
    T=A[5];mas,dk='brick_deep','brick_black'
    fw=lambda u:np.interp(u,[41,84],[8,13]);ft=[(84,2),(70,11),(66,11),(54,21),(50,21),(41,F)]
    for u in range(38,92):
        y=int(round(np.interp(u,[a for a,_ in ft][::-1],[b for _,b in ft][::-1])));w=int(round(fw(u)));land_=u>=84 or 66<=u<=70 or 50<=u<=54 or u<=41
        I.box(-w-3,y+1,-u,w+3,y+34,-u,'air');I.box(-w-3,-16,-u,w+3,y-1,-u,mas);I.box(-w,y,-u,w,y,-u,'brick' if land_ else ('andesite' if u%2 else 'brick'));I.box(-1,y,-u,1,y,-u,T)
        for s_ in(-1,1): I.box(s_*(w+1),y-2,-u,s_*(w+3),y+(3 if u<84 else 1),-u,dk);I.box(s_*(w+1),y+(4 if u<84 else 2),-u,s_*(w+3),y+(4 if u<84 else 2),-u,mas)
    for i,u in enumerate((84,68,52)):                                                                             # pylons grow with the climb
        w=int(round(fw(u)))+5;y=I.at(0,-u);hp=[17,22,28][i]
        for s_ in(-1,1):
            for q in range(-12,hp+1): g=4-int(2.2*max(q,0)/hp);lean=int(max(q,0)**1.5/60);I.box(s_*(w+lean*0)-g+1,y+q,-u-g+1,s_*w+g-1,y+q,-u+g-1,dk if q%7 else mas)
            I.box(s_*w-2,y+hp+1,-u-2,s_*w+2,y+hp+1,-u+2,T);I.box(s_*w-1,y+hp+2,-u-1,s_*w+1,y+hp+4,-u+1,A[4]);I.box(s_*w,y+4,-u-3,s_*w,y+hp-4,-u-3,A[4])
    for i in range(4): I.box(-19+i,1-i*1,-92-i*2,19-i,1-i,-84,mas)                                                # quay steps running into the sea
    I.box(-19,1,-93,19,1,-84,mas);I.box(-20,2,-93,-18,3,-91,dk);I.box(18,2,-93,20,3,-91,dk);I.box(-19,4,-92,-19,5,-92,A[4]);I.box(19,4,-92,19,5,-92,A[4])
    # the sealed gate
    gz=-41;gh=36
    def gate(x,y,z): v=y-F;return np.maximum(np.maximum(np.abs(x)-15+.16*v,v-gh-4+.25*np.abs(x)),np.abs(z-gz-2)-5.)
    I.sdf(gate,mas,-18,18,F-3,F+gh+6,gz-4,gz+10)
    arch=lambda x,y,g:np.maximum(np.abs(x)-(8.5-g),(y-F)-(30-g)+np.abs(x)*.95)
    I.sdf(lambda x,y,z:np.maximum(arch(x,y,-1.6),-(arch(x,y,0))),T,-12,12,F+1,F+gh,gz-3,gz-1);I.sdf(lambda x,y,z:arch(x,y,0),None,-10,10,F+1,F+gh,gz-3,gz-.5);I.sdf(lambda x,y,z:arch(x,y,0),dk,-10,10,F+1,F+gh,gz,gz+2)
    I.box(0,F+1,gz-1,0,F+29,gz+1,A[4])
    for y in(7,14,21): I.box(-7,F+y,gz-1,7,F+y+1,gz-1,T);I.box(-1,F+y-1,gz-2,1,F+y+2,gz-2,A[4] if y!=14 else T)      # three locks across the leaves
    I.sdf(lambda x,y,z:arch(x,y,1.5),None,-10,10,F+1,F+gh,gz+3,-22)                                                # passage behind the doors
    # ------------ portal hall
    fr=np.hypot(X,Z);pt=np.where(fr<30,1,0);ii,jj=np.nonzero((fr<31)&(I.v[:,:,I.sea+int(F)]!=0));sec=np.floor(((np.arctan2(X,-Z))%TAU)/TAU*N*2);tile=np.where((np.abs(fr-22)<1.1),m(A[4]),np.where((np.abs(fr-26)<.8)|(np.abs(fr-13.5)<.7),m(T),np.where((np.floor(fr/3)+sec)%2==0,m(mas),m(dk))));hallm=(fr<31)
    y0=int(F)+I.sea;I.v[hallm,y0]=tile[hallm];I.v[hallm,y0-1]=m(mas)
    for i in range(N):
        a=(i+.5)*TAU/N+0;x,z=np.sin(a)*25,-np.cos(a)*25
        if np.cos(a)>.93: continue
        I.tube([(x,F,z),(x*1.0,F+22,z*1.0),(x*.80,F+36,z*.80),(np.sin(a+tw*.4)*8,F+46,-np.cos(a+tw*.4)*8)],[2.9,2.0,1.7,1.5],mas);I.cyl(x,F+1,F+3,z,4,dk);I.cyl(x,F+19,F+20,z,3.2,T);I.put(np.sin(a)*21,F+1,-np.cos(a)*21,A[4])
    I.sdf(lambda x,y,z:np.maximum(np.abs(np.hypot(x,z)-8.5)-1.6,np.abs(y-F-46)-1.6),T,-12,12,F+43,F+49,-12,12);I.sdf(lambda x,y,z:np.maximum(np.abs(np.hypot(x,z)-6.5)-.6,np.abs(y-F-45)-1),A[4],-9,9,F+42,F+48,-9,9)
    I.sdf(lambda *q:bud(*q,'lid'),A[1],-50,50,F+48,F+53,-50,50,False);I.sdf(lambda x,y,z:np.hypot(x,z)-5.5,A[4],-7,7,F+48,F+48,-7,7)      # rock lid with a glowing lens: no way in from above
    for i in range(5): w=11-i*1.6;I.sdf(lambda x,y,z:np.maximum(np.maximum(np.abs(x),np.abs(z)),(np.abs(x)+np.abs(z))*.72)-w,mas if i%2 else 'brick',-12,12,F+1+i,F+1+i,-12,12)
    yp=int(F)+6;I.box(-3,yp-1,-3,3,yp-1,3,mas);I.box(-2,yp,-2,2,yp,2,'end_stone');I.box(-1,yp,-1,1,yp,1,'portal')
    for a in(-2,2):
        for b in(-1,0,1): I.put(a,yp+1,b,'verdigris');I.put(b,yp+1,a,'verdigris')
    for sx in(-1,1):
        for sz in(-1,1): I.tube([(sx*7,F+3,sz*7),(sx*7.4,F+13,sz*7.4),(sx*5.2,F+19,sz*5.2)],[1.5,1.1,.5],T)
    # secret: drowned postern, a flooded stair from the lee shore up beneath the dais
    a=np.pi+r.choice([-1,1])*r.uniform(.5,1.1);px=[(np.sin(a)*q,y,-np.cos(a)*q) for q,y in((66,-7),(48,-5),(32,4),(18,15),(6,19))];I.tube(px,[3.4,2.6,2.6,2.6,5.5],None);I.sdf(lambda x,y,z:np.maximum(np.hypot(x-px[-1][0],z-px[-1][2])-4.5,np.abs(y-14.5)-.6),A[4],-12,12,13,16,-12,12);I.put(px[-1][0]+3,15,px[-1][2],'chest')
    I.flood()
    if boss:                                                                                                      # scale model of the ring-sea boss
        sg=r.choice([-1,1]);a0=sg*r.uniform(.62,.8);t=np.linspace(0,1,130);aa=a0+sg*t*3.1;rad=87+3*np.sin(t*9);nk=np.clip(1-t/.10,0,1);yy=-3+11.5*np.sin(t*TAU*3.1+.2)*(1-.45*t)+21*nk**.8;rad=rad+5*nk;P3=np.c_[np.sin(aa)*rad,yy,-np.cos(aa)*rad];wd=1.0+5.2*np.clip(1-t,0,1)**.55*sm(-.05,.12,t+.03)
        I.tube(P3,wd,'deepslate',False);I.tube(P3-[0,1.6,0],wd*.9,'prismarine_dark',False)
        for i in range(8,122,3): I.tube([P3[i]+[0,wd[i]*.6,0],P3[i]+[0,wd[i]*1.8,0]],[1.4,.4],'prismarine_dark',False)
        h0=P3[0];w0=np.array([-np.cos(aa[0])*sg,0,-np.sin(aa[0])*sg]);w0=w0*.75-np.array([h0[0],0,h0[2]])/90*.0;pr=np.array([w0[2],0,-w0[0]])
        I.tube([h0,h0+w0*8+[0,1.5,0],h0+w0*17+[0,-1,0]],[4.6,5.2,2.2],'deepslate');I.tube([h0+w0*2+[0,-3,0],h0+w0*15+[0,-7.5,0]],[3,1.5],'prismarine_dark')
        for q in(-1,1):
            I.ball(*(h0+w0*9+pr*4.3*q+[0,3,0]),1.5,A[4]);I.tube([h0+w0*5+pr*3*q+[0,4,0],h0-w0*7+pr*6*q+[0,10,0]],[1.8,.5],'blackstone')
    ship(I,0,-122,np.pi/2,sail='wool_white');I.label(0,-112,'Gap in the reef',0);I.label(0,-88,'Quay',2);I.label(0,-62,'Monumental stair, three flights',22);I.label(0,-41,'Sealed gate',60);I.label(0,0,'End portal hall',120);I.label(np.sin(-1.9)*86,-np.cos(-1.9)*86,'Ring sea: Leviathan',0);I.label(px[0][0],px[0][2],'Secret: drowned postern',0)
    k=int(r.integers(0,4)) if seed>1 else 0
    if k: I.v=np.ascontiguousarray(np.rot90(I.v,k,(0,1)));c,s=[(1,0),(0,1),(-1,0),(0,-1)][k];I.labels=[((x*c+z*s),y,(-x*s+z*c),t) for x,y,z,t in I.labels];fx,fz=0*c-1*s,-1*c;I.face=np.arctan2(fz,fx)
    I.turn=k;return I

# ---------------------------------------------------------------- pictures
SET=[('basalt_spires','Basalt Spires',(1,2,3),dict(off=12,pitch=24,zoom=1.2)),('crimson_bay','Crimson Bay',(1,2,3),dict(off=22,pitch=29,zoom=1.15)),('warped_crown','Warped Crown',(2,1,3),dict(off=-10,pitch=32,zoom=1.0,at=(36,))),
 ('magma_peak','Magma Peak',(1,2,3),dict(off=lambda I:I.hand*52,pitch=27,zoom=1.3)),('the_rift','The Rift',(1,2,3),dict(off=0,pitch=33,zoom=1.1)),('soul_terraces','Soul Terraces',(1,2,3),dict(off=20,pitch=32,zoom=1.2)),
 ('nether_mainland','Nether Mainland',(2,1,3),dict(off=8,pitch=32,zoom=1.2)),('stilled_wave','The Stilled Wave',(1,2,3),dict(off=lambda I:I.hand*60,pitch=20,zoom=1.32)),('end_temple','The End Temple',(1,2,3),dict(off=-14,pitch=18,zoom=1.2,at=(47,),light='storm'))]
def view(I,W,H,o,**k): return look(I,W,H,**{**{a:(b(I) if callable(b) else b) for a,b in o.items()},**k})
def cutaway(I):
    "slice along the stair axis (seed 1 orientation)"
    v=I.v;I.v=v.copy();I.v[:,I.nx//2+3:,I.sea+1:]=0;c=look(I,1000,660,light='storm',absyaw=78,pitch=25,zoom=2.05,at=(0,54,-24));I.v=v;return c
def main():
    hero,plans,seeds=[],[],[]
    for f,t,sd,o in SET:
        for i,q in enumerate(sd):
            I=globals()[f](q);sub='%s  -  %d blocks wide'%(I.pal[0],I.nx)
            if i==0:
                hero.append(titled(view(I,1000,660,o),t,sub));p=look(I,700,700,planw=700,title=t,light=o.get('light','nether'));plans.append(p)
                if f=='end_temple':
                    E=[titled(view(I,1000,660,o),'The approach',sub),titled(view(I,1000,660,dict(off=26,pitch=42,zoom=1.05,at=(26,),light='storm')),'From above','ring sea, reef, stair and gate'),titled(cutaway(I),'Cutaway','stair, sealed gate, portal hall, hidden vault')];grid(E,3,'nether_end_temple.png')
            else: seeds.append(titled(view(I,600,400,o),t,'seed %d: %s'%(q,I.pal[0])))
            print(f,q,flush=True)
    grid(hero,3,'nether_hero.png');grid(plans,3,'nether_plans.png');grid(seeds,4,'nether_seeds.png')
if __name__=='__main__': main()
