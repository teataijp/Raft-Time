"""Clusters and continents. Every function takes a seed and returns a kit Isle with .view (camera), .pal (palette name) and .labels"""
from large_tools import *
from large_tools import _h
PAL_={}
def pick(I,table,name):
    "choose a palette by seed; consecutive seeds never repeat"
    k=list(table)[I.seed%len(table)];I.pal=k;return table[k]
def shattered_crown(seed=1,n=350):
    I=Isle(n,24+100,seed,sea=24);r=I.r;Fr=Frame(I);U,V,X,Z=Fr.U,Fr.V,I.X,I.Z
    p=pick(I,dict(cherry=dict(rock='grey',g=('grass_cherry','grass_lush'),t=['cherry','cherry','birch'],isle='cherry'),chalk=dict(rock='chalk',g=('grass','grass_lush'),t=['oak','birch'],isle='oak'),amber=dict(rock='umber',g=('grass_dry','grass'),t=['autumn','gold','autumn'],isle='gold'),tropic=dict(rock='basalt',g=('grass_lush','moss'),t=['jungle','palm'],isle='jungle')),'crown')
    k=int(r.integers(6,9));R0=r.uniform(100,110);gap=r.dirichlet(np.ones(k)*9)*(r.uniform(1.25,1.7));span=r.dirichlet(np.ones(k)*7)*(2*np.pi-gap.sum());a=0;big=int(np.argmax(span));H0=r.uniform(66,82)
    h=np.full(X.shape,-99.);lx=np.zeros(X.shape);lz=np.zeros(X.shape);wx=9*fbm(X/34,Z/34,seed+1,3);wz=9*fbm(X/34,Z/34,seed+2,3);S=[];Fr.warp=(wx,wz,1.)
    for i in range(k):
        c=a+span[i]/2;a+=span[i]+gap[i];R=R0*r.uniform(.92,1.07);cx,cz=np.cos(c)*R,np.sin(c)*R;tw=r.uniform(-.28,.28);o=c+tw;ux,uz=np.cos(o),np.sin(o);px,pz=U+wx-cx,V+wz-cz;t=px*ux+pz*uz;s=-px*uz+pz*ux;L=R*np.sin(min(span[i],2.2)/2)*1.02
        s=s-t*t*0-0;s0=s;bend=(np.sqrt(np.maximum(R*R-s*s,(R*.3)**2))-R);t=t-bend
        H=H0*(1. if i==big else r.uniform(.42,.82));T=r.uniform(44,52)*(1. if L>30 else .8);m0=r.uniform(-.35,.35);e=np.abs(s/L-m0)/(1+np.abs(m0));frac=np.floor((s+7*fbm(t/16,s/40,seed+i,2))/r.uniform(10,15));jag=.80+.28*_h(frac,frac*0+i,seed)
        crown=(1-.72*sm(.0,1.05,e))*jag;q=np.clip((t+T-14)/T,0,1.2);bench=r.uniform(.30,.40);f=2.2+5*sm(0,bench,q)+(H*crown-7)*sm(bench*.8,1.0,q)**1.15
        inn=np.minimum(np.minimum(t+T-14,(15-t)),(L-np.abs(s))*1.15+4*fbm(X/11,Z/11,seed+20+i,2));f=np.where(inn>0,f*sm(-1.5,3,np.minimum(15-t,L-np.abs(s)))+0,inn);f=np.where((inn>0),np.maximum(f,.8),f)
        w=f>h;h=np.where(w,f,h);wxz=Fr.w(ux,uz);ln=r.uniform(.16,.30);ok=(t>-T*.55)&(np.abs(s)<L+22)&(t<60);ww=w&ok if i else ok;lx=np.where(ww,wxz[0]*ln,lx);lz=np.where(ww,wxz[1]*ln,lz);S.append(dict(c=c,o=o,R=R,L=L,H=H,T=T,cx=cx,cz=cz,ux=ux,uz=uz))
    a=0;gm=np.zeros(X.shape)
    for i in range(k):
        a+=span[i];c=a+gap[i]/2;a+=gap[i];hw=r.uniform(9.5,13);al=U*np.cos(c)+V*np.sin(c);ac=np.abs(-U*np.sin(c)+V*np.cos(c)+6*fbm(X/18,Z/18,seed+40+i,3));h=np.where((al>R0-62)&(ac<hw)&(al<R0+40),np.minimum(h,-1),h);gm=np.maximum(gm,(al>R0-62)*(al<R0+44)*sm(hw,hw-3,ac))
    # calm lagoon, its isle and a sunken rubble apron
    D=nd.distance_transform_edt(h<=0);rad=np.hypot(U,V);iu,iv=r.uniform(-9,9,2);ir=r.uniform(25,31);el=r.uniform(.75,1.0);iq=np.hypot(U-iu+wx,(V-iv+wz)*el)/ir;hi=np.where(iq<1,1+11*np.clip(1-iq,0,1)**.75*(.8+.5*sm(-.3,.5,(U-iu)/ir)),-99);mound=8*np.exp(-((U-iu-ir*.38)**2+(V-iv)**2)/70.);hi=hi+np.where(iq<1,mound,0);D=np.minimum(D,nd.distance_transform_edt(hi<=0))
    lag=1-sm(R0-38,R0-8,rad);sea_=seabed(-D,22,15,I);sea_=np.where(lag>0,np.maximum(sea_,-(1.2+5.5*sm(0,16,D)))*lag+sea_*(1-lag),sea_);h=np.where(h>0,h,np.where(hi>0,hi,np.minimum(sea_,-5.5*gm)))
    lx,lz=gau(lx,2.5)*1,gau(lz,2.5)*1;lx=np.where(rad<R0-44,0,lx);lz=np.where(rad<R0-44,0,lz)
    B=S[big];P_=lambda b,t,s:Fr.w(b['cx']+b['ux']*t-b['uz']*s,b['cz']+b['uz']*t+b['ux']*s);sd_=r.choice([-1,1]);foot=P_(B,-B['T']+20,-B['L']*.72*sd_);brow=P_(B,-1,.1*sd_*B['L']);fp=P_(B,-B['T']+33,B['L']*.40*sd_);h=np.where(np.hypot(X-fp[0],Z-fp[1])<60,np.where(h>0,shelf(I,h,*fp,20,9.),h),h);h,tl,td=trail(I,h,[foot,P_(B,-B['T']*.5,B['L']*.35*sd_),brow],3,1.4,grade=1.)
    sh=lambda q:(q[0]+lx[cell(I,*q)]*h[cell(I,*q)],q[1]+lz[cell(I,*q)]*h[cell(I,*q)]);brow=sh(brow);foot=sh(foot);build(I,h,p['rock'],amp=3.4,lean=(lx,lz),trails=(td,),dip=.07,notch=3.5)
    # the back door: a sea cave through the tallest shard
    s1=-B['L']*sd_*r.uniform(.25,.4);pts=[(*P_(B,t,s1+4*np.sin(t/9.)),) for t in(34,18,4,-10,-24,-38,-52)];ys=[1,1.5,4,3,1.5,1,1];I.tube([(a_[0],y,a_[1]) for a_,y in zip(pts,ys)],[5,4.5,8,6,4,4,4],None);c0=pts[2]
    tidy(I);td=unlean(I,td,lx,lz);dress(I,two(I,*p['g']),R=None,trails=(td,),ledge='grass_lush' if p['rock']!='umber' else 'grass_dry');I.flood()
    for a_,b_ in((c0,3),):
        I.ball(a_[0]+3,-1,a_[1]+3,4,'gravel',2);chest(I,a_[0]+3,1,a_[1]+3);[I.put(a_[0]+x,7+(x%3),a_[1]+x/2,'amethyst') for x in range(-4,5,2)]
    # built: beacon on the brow, bridge over the narrowest gap, ring of stones on the isle
    y=tower(I,brow[0],brow[1],3.6,13,'brick' if p['rock']!='basalt' else 'brick_deep','lantern',.16);clear(I,*brow,8);ic=Fr.w(iu-ir*.2,iv);henge(I,*ic,7,9);clear(I,*ic,10)
    g=int(np.argmin([gap[i] if i!=big and (i+1)%k!=big else 9 for i in range(k)]));A,Bb=S[g],S[(g+1)%k];best=None
    for da in range(4,40,3):
        for ta in(-22,-14,-6,2):
            a_=P_(A,ta,A['L']-da);b_=P_(Bb,ta,-Bb['L']+da);ya,yb=I.at(*a_),I.at(*b_);d=np.hypot(a_[0]-b_[0],a_[1]-b_[1])
            if min(ya,yb)>9 and abs(ya-yb)<d*.4 and (best is None or d+da<best[0]):best=(d+da,a_,b_,ya,yb)
    if best:ropebridge(I,(best[1][0],best[3],best[1][1]),(best[2][0],best[4],best[2][1]))
    woods(I,p['isle'],.05,where=iq<1,gap=3,min_h=2);woods(I,p['t'],.028,where=iq>1,gap=3,clump=.35,max_h=70,slope=1.0);woods(I,'bush',.02,min_h=3,slope=1.6,gap=1);I.scatter('flowers',.03,where=sm(.1,.3,fbm(X/12,Z/12,seed+50)),min_h=3,on=p['g']);reef(I,.05)
    I.scatter(['stone','andesite'],.03,where=(rad>R0-20)*(I._f>I.sea-9),under=True,height=(1,5))
    lp=Fr.w(iu-ir,iv);dv=Fr.w(-1,.2);e=pier(I,*Fr.w(iu-ir*.6,iv),*dv,14);I.raft(e[0]+dv[0]*8,e[1]+dv[1]*8)
    I.label(*lp,'Landing: lagoon pier');I.label(*ic,'Ring of stones');I.label(*foot,'Bench and foot of the climb');I.label(*fp,'Level bench for structures');I.label(*brow,'Payoff: broken beacon');I.label(c0[0],c0[1],'Secret: back-door sea cave',y=3)
    if best:I.label((best[1][0]+best[2][0])/2,(best[1][1]+best[2][1])/2,'Rope bridge',y=best[3])
    view(I,Fr.yaw(np.degrees(B['c'])+180+r.uniform(-28,28)),31,'day',.94);I.sub=I.pal;return I
def inward(I,x,z,S):
    "step toward the middle of a stack until standing on its top"
    for t in np.linspace(0,.8,20):
        a,b=x+(S[0]-x)*t,z+(S[1]-z)*t
        if I.at(a,b)>S[3]-3.5:break
    return a,b
def hanging_isles(seed=1,n=370):
    I=Isle(n,24+92,seed,sea=24);r=I.r;Fr=Frame(I);U,V,X,Z=Fr.U,Fr.V,I.X,I.Z
    p=pick(I,dict(blossom=dict(rock='grey',g=('grass_cherry','moss'),t=['cherry'],big='cherry',roof='planks_red'),verdant=dict(rock='umber',g=('grass_lush','moss'),t=['jungle','oak'],big='oak',roof='planks_dark'),frost=dict(rock='slate',g=('grass_cold','snow'),t=['pine'],big='pale',roof='planks_dark'),savanna=dict(rock='red',g=('grass_dry','grass'),t=['acacia'],big='acacia',roof='copper')),'hang')
    k=int(r.integers(6,8));c1,c2=r.uniform(26,46)*r.choice([-1,1]),r.uniform(8,20)*r.choice([-1,1]);mid=int(r.integers(2,k-2));q=np.linspace(-1,1,k);rt=r.uniform(9.5,13,k);rt[mid]=r.uniform(25,28);rt[0]=r.uniform(12,14);rt[(mid+2)%k if mid+2<k else 1]=r.uniform(16,18)
    pos=[0.];
    for i in range(1,k):pos.append(pos[-1]+rt[i-1]+rt[i]+r.uniform(22,29))
    pos=np.array(pos);pos=(pos/pos[-1]*2-1)*min(pos[-1]/2,n/2-44);cu=pos;cv=c1*(1-(pos/140)**2)*1.3-c1*.6+c2*np.sin(pos/140*np.pi*1.2);top=r.uniform(52,60);H=np.array([19+(top-19)*sm(0,mid,i)**.8 if i<=mid else top-(i-mid)*r.uniform(5,8) for i in range(k)])+r.uniform(-2,2,k);S=[(*Fr.w(a,b),R,h_) for a,b,R,h_ in zip(cu,cv,rt,H)]
    d0=np.full(X.shape,1e9)
    for x,z,R,h_ in S:d0=np.minimum(d0,np.hypot(X-x,Z-z)-R*1.02)
    # a low foot isle beside the first stack, on the lee side
    a0=np.array(Fr.w(cu[0]-5,cv[0]-np.sign(cv[0]-cv.mean())*25));fq=np.hypot(X-a0[0]+7*fbm(X/20,Z/20,seed+3,3),Z-a0[1]+7*fbm(X/20,Z/20,seed+4,3))/r.uniform(26,30);h=np.where(fq<1,.8+7*np.clip(1-fq,0,1)**.8+(H[0]-4)*sm(16,-4,np.hypot(X-S[0][0],Z-S[0][1])-S[0][2]+2),-99);D=np.minimum(np.maximum(d0,.5),nd.distance_transform_edt(h<=0));h=np.where(h>0,h,seabed(-D,21,8,I));beds(I,p['rock'],.04);bed,_,so=I._bed
    build(I,h,p['rock'],amp=2.4,dip=.04);bed,_,so=I._bed
    def stack(x,z,R,h_,j):
        ph=r.uniform(0,6.28,3);wa=r.uniform(.62,.74);lnx,lnz=r.uniform(-.07,.07,2)
        def f(a,y,c):
            i_=np.clip((c+I.nz/2).astype(int),0,I.nz-1);j_=np.clip((a+I.nx/2).astype(int),0,I.nx-1);b=np.floor(y+I.sea+bed[i_,j_]).astype(int)%256;u=np.clip(y/h_,0,1);A,C=a-x-lnx*y,c-z-lnz*y;t=np.arctan2(C,A);rr=np.hypot(A,C)
            prof=wa+(1-wa)*u**1.7-.10*np.exp(-((y-1)/2.2)**2)+.5*sm(2,-16,y);rad=R*prof*(1+.13*np.sin(2*t+ph[0])+.08*np.sin(3*t+ph[1]+y/19))-so[b]*1.9+1.7*fbm(a/6+y/30,c/6-y/30,seed+70+j,3)
            cap=h_+1.8*fbm(a/9,c/9,seed+71,3)-1.6*sm(.72,1.02,rr/R)-y;return np.maximum(rr-rad,-cap)
        I.sdf(f,'stone',x-R*1.6-8,x+R*1.6+8,-23,h_+4,z-R*1.6-8,z+R*1.6+8)
    for j,(x,z,R,h_) in enumerate(S):stack(x,z,R,h_,j)
    kinds=['arch']*(k-1);br=r.permutation(np.arange(0,k-1))
    for b in br[:max(2,(k-1)//2)]:kinds[b]='bridge'
    stub=[i for i in range(k-1) if kinds[i]=='arch'];broken=stub[int(r.integers(len(stub)))] if len(stub)>2 else -1
    if kinds[mid-1]!='arch':
        kinds[mid-1]='arch'
    if broken==mid-1:broken=-1
    ends=[]
    for i in range(k-1):
        (x0,z0,R0,h0),(x1,z1,R1,h1)=S[i],S[i+1];L=np.hypot(x1-x0,z1-z0);ux,uz=(x1-x0)/L,(z1-z0)/L;ta,tb=R0*.80,L-R1*.80;ends.append((x0+ux*(R0-2.5),z0+uz*(R0-2.5),x1-ux*(R1-2.5),z1-uz*(R1-2.5)))
        if kinds[i]!='arch':continue
        tm,hf=(ta+tb)/2,(tb-ta)/2-1;th=r.uniform(8,11);wd=r.uniform(3.8,5.2);bow=r.uniform(0,2.5);hole=r.uniform(4.5,6.5) if i==broken else 0
        def f(a,y,c):
            u=(a-x0)*ux+(c-z0)*uz;w=-(a-x0)*uz+(c-z0)*ux+3*fbm(u/22,u*0+i,seed+81,2);t=np.clip((u-ta)/(tb-ta),0,1);yt=h0+(h1-h0)*sm(-.1,1.1,t)-1-bow*4*t*(1-t)+.8*fbm(a/7,c/7,seed+82,2);crownv=(h0+h1)/2-bow-th;v=np.clip(1-((u-tm)/hf)**2,0,1);yu=-3+(crownv+3)*v**.45+1.6*fbm(a/5,c/5+y/9,seed+83,2);W=wd+3.5*np.abs(2*t-1)**2+1.4*fbm(a/5+y/7,c/5,seed+84,2)-.12*np.maximum(yt-y,0)*0
            d=np.maximum(np.maximum(y-yt,yu-y),np.abs(w)-W);d=np.where((u<ta-2)|(u>tb+2),9,d);return np.where(np.abs(u-tm)<hole+.25*(yt-y),9,d) if hole else d
        I.sdf(f,'stone',min(x0,x1)-14,max(x0,x1)+14,-3,max(h0,h1)+4,min(z0,z1)-14,max(z0,z1)+14)
    # loose needles beside the line
    for j in range(int(r.integers(3,6))):
        i=int(r.integers(0,k));t=r.uniform(0,6.28);R=S[i][2]*1.3+r.uniform(12,24);x,z=S[i][0]+np.cos(t)*R,S[i][1]+np.sin(t)*R
        if min(np.hypot(x-a,z-b)-c for a,b,c,_ in S)>9 and max(abs(x),abs(z))<n/2-22:stack(x,z,r.uniform(4,6.5),r.uniform(10,30),40+j)
    # secret: a wave-cut chamber inside the widest stack, open to the water on one side
    x,z,R,h_=S[mid];t=Fr.w(0,1);t=np.arctan2(t[1],t[0])+r.uniform(-.4,.4);I.ball(x,3,z,R*.42,None,7);I.tube([(x,1.5,z),(x+np.cos(t)*R*1.3,1.5,z+np.sin(t)*R*1.3)],[4.5,4],None);I.tube([(x+2,8,z),(x-np.cos(t)*R*.4,h_*.55,z-np.sin(t)*R*.4),(x-np.cos(t)*R*.80,h_+3,z-np.sin(t)*R*.80)],[2.2,1.8,2.],None);cave=(x,z)
    # spiral ledge cut into the first stack from the foot isle to its top
    rebed(I);tidy(I);x,z,R,h_=S[0];t0=np.arctan2(a0[1]-z,a0[0]-x);dirn=r.choice([-1,1]);hs_=I.at(x+np.cos(t0)*(R+1),z+np.sin(t0)*(R+1));T_=np.linspace(0,1,260);stp=set()
    for t in T_:
        an=t0+dirn*t*5.0;y=int(round(hs_+(h_-hs_)*t));
        for q_ in np.arange(R*.62,R*1.12+2.5,.5):
            a_,c_=x+np.cos(an)*q_,z+np.sin(an)*q_
            if q_>R*.80 and q_<R*.80+3.2:
                I.put(a_,y-1,c_,'path');I.put(a_,y-2,c_,'stone');I.put(a_,y-3,c_,'stone') if q_<R*.8+2 else 0;stp.add((a_,y-1,c_))
            if q_>R*.80:
                for yy in range(y,min(y+4,int(h_)+3)):
                    I.put(a_,yy,c_,'air')
    rebed(I);tidy(I);snowy=I.pal=='frost';dress(I,two(I,*p['g'],size=12),ledge=p['g'][0] if not snowy else 'snow',scree=False,cliff=1.7);I.flood()
    for y in range(-2,1):I.cyl(cave[0]-R*0-3,y,y,cave[1]-3,3.4,'gravel')
    chest(I,cave[0]-3,1,cave[1]-3);[I.put(cave[0]+np.cos(a)*S[mid][2]*.36,4+int(3*np.sin(a*3)),cave[1]+np.sin(a)*S[mid][2]*.36,'glowstone') for a in np.arange(0,6.2,.7)]
    for i in range(k-1):
        if kinds[i]=='bridge' or i==broken:
            e=ends[i]
            if i==broken:
                (x0,z0,R0,_),(x1,z1,R1,_)=S[i],S[i+1];L=np.hypot(x1-x0,z1-z0);ux,uz=(x1-x0)/L,(z1-z0)/L;c=(R0*.8+L-R1*.8)/2;e=(x0+ux*(c-11),z0+uz*(c-11),x0+ux*(c+11),z0+uz*(c+11))
            else:e=(*inward(I,e[0],e[1],S[i]),*inward(I,e[2],e[3],S[i+1]))
            ropebridge(I,(e[0],I.at(e[0],e[1]),e[1]),(e[2],I.at(e[2],e[3]),e[3]),sag=.07)
    # paths over the tops, pavilion and great tree on the wide stack, look-out at the end
    I._f=I.floor();I._sl=np.hypot(*np.gradient(gau(I._f,1.1)));clear(I,*S[mid][:2],9)
    for i in range(k-1):clear(I,ends[i][0],ends[i][1],4);clear(I,ends[i][2],ends[i][3],4)
    x,z,R,h_=S[mid];gx,gz=Fr.w(0,1);tx,tz=x+gx*R*.35,z+gz*R*.35;stand(I,tx,tz,p['big'],2.9);clear(I,tx,tz,11);y=I.at(x-gx*R*.4,z-gz*R*.4);px_,pz_=x-gx*R*.42,z-gz*R*.42;tower(I,px_,pz_,4,3,'brick_mossy',None,0,p['roof']);clear(I,px_,pz_,8)
    x,z,R,h_=S[-1];tower(I,x,z,3.4,9,'brick','lantern',.12);clear(I,x,z,7)
    woods(I,p['t'],.045,min_h=2,gap=3,size=(.7,1.0),slope=1.1);woods(I,'bush',.03,min_h=2,gap=1,slope=1.5);I.scatter('flowers',.035,min_h=3,on=p['g'],max_slope=1.5)
    # hanging vines under the brows
    f=I._f;e=np.argwhere((I._sl>2.5)&(f>I.sea+12)&(r.random(f.shape)<.22))
    for a_,b_ in e:
        c=I.v[a_,b_];y=f[a_,b_]
        for da,db in((0,1),(1,0),(0,-1),(-1,0)):
            if 0<a_+da<n-1 and 0<b_+db<n-1:
                col=I.v[a_+da,b_+db]
                if col[y]==0:
                    L=int(r.integers(3,13));seg_=col[max(y-L,I.sea+2):y+1];seg_[seg_==0]=m('vine') if not snowy else m('ice');break
    reef(I,.05);dv=np.array(a0)-np.array(S[0][:2]);dv=dv/np.hypot(*dv);e=pier(I,*(np.array(a0)+dv*8),*dv,15);I.raft(e[0]+dv[0]*8,e[1]+dv[1]*8)
    j=[i for i in range(k-1) if kinds[i]=='arch' and i!=broken][0];xm=((S[j][0]+S[j+1][0])/2,(S[j][1]+S[j+1][1])/2);I.raft(*xm)
    I.label(*e,'Landing: foot isle');I.label(x*0+S[0][0],S[0][1],'Ledge path up the first stack');I.label(*xm,'Sail-through arch');b=[i for i in range(k-1) if kinds[i]=='bridge'][0];I.label((ends[b][0]+ends[b][2])/2,(ends[b][1]+ends[b][3])/2,'Rope bridge',y=H[b])
    if broken>=0:I.label((S[broken][0]+S[broken+1][0])/2,(S[broken][1]+S[broken+1][1])/2,'Broken arch',y=H[broken])
    I.label(*S[mid][:2],'Payoff: great tree and pavilion');I.label(cave[0]+6,cave[1]+6,'Secret: chamber under the tree',y=3);I.label(*S[-1][:2],'Look-out')
    view(I,Fr.yaw(90*r.choice([-1,1])+r.uniform(-16,16)),24,'day',.96);return I
def spiral_arms(seed=1,n=360):
    I=Isle(n,24+96,seed,sea=24);r=I.r;Fr=Frame(I);U,V,X,Z=Fr.U,Fr.V,I.X,I.Z
    p=pick(I,dict(tropic=dict(rock='basalt',g=('grass_lush','moss'),t=['jungle','palm'],low=['palm'],led='grass_lush',roof='planks_dark',snow=None),autumn=dict(rock='grey',g=('grass','grass_dry'),t=['autumn','gold','oak'],low=['birch','autumn'],led='moss',roof='planks_red',snow=None),north=dict(rock='slate',g=('grass_cold','podzol'),t=['pine'],low=['pine'],led='snow',roof='planks_dark',snow=52),orchard=dict(rock='chalk',g=('grass_cherry','grass'),t=['cherry','birch','cherry'],low=['cherry','oak'],led='grass_cherry',roof='planks_red',snow=None)),'spiral')
    k=[2,3][int(r.random()<.55)];turn=(r.uniform(.72,.84) if k==2 else r.uniform(.50,.60))*2*np.pi;ra,rb=r.uniform(31,35),r.uniform(130,140);b=np.log(rb/ra)/turn;wx,wz=10*fbm(X/40,Z/40,seed+1,3),10*fbm(X/40,Z/40,seed+2,3);Fr.warp=(wx,wz,1.);A=U+wx;B=V+wz;rad=np.hypot(A,B);th=np.arctan2(B,A);Hp=r.uniform(70,80)
    h=np.full(X.shape,-99.);arms=[]
    for j in range(k):
        q0=j/k*2*np.pi+r.uniform(-.12,.12);tj=turn*(1 if j==0 else r.uniform(.80,1.0));t=np.linspace(-.5,tj,46);R=ra*np.exp(b*t);pts=list(zip(R*np.cos(q0+t),R*np.sin(q0+t)));d,s=seg(A,B,pts);s=np.clip((s*(tj+.5)-.5)/tj,0,1);side=np.sign(rad-ra*np.exp(b*(((th-q0)%(2*np.pi))+0)));phi=((th-q0)%(2*np.pi));best=np.full(X.shape,1e9);sg=np.zeros(X.shape)
        for w_ in(0,1):
            e=rad-ra*np.exp(b*(phi+w_*2*np.pi));u=np.abs(e)<best;best=np.where(u,np.abs(e),best);sg=np.where(u,np.sign(e),sg)
        sd=d*sg;wi=(18-7*s**1.2)*r.uniform(.92,1.1)*(1 if k==2 else .86)*(1+.22*fbm(X/26,Z/26,seed+10+j,2));wo=(12-6*s)*r.uniform(.9,1.1);bay=5*sm(.1,.6,fbm(X/22,Z/22,seed+14+j,2));o=wo-sd;i_=wi-bay+sd;inn=np.minimum(o,i_);inn=np.where(s>=.995,np.minimum(inn,9-d),inn);crest=(r.uniform(34,40)*(1-s)**1.25+r.uniform(9,13)*(1-s**3))*(1+.30*fbm(X/20,Z/20,seed+20+j,3));
        f=np.where(inn>0,1+(crest)*np.clip(i_/(wi+wo*.45),0,1)**1.35*sm(-.5,2.5+4*s,o),-99);h=np.maximum(h,np.where(inn>0,f,-99));arms.append((q0,tj,crest.max()))
    # the peak carries the same curl up to its summit
    ph=k*(th-np.log(np.maximum(rad,4)/ra)/b);sw=.5+.5*np.cos(ph);cone=np.clip(1-rad/r.uniform(41,45),0,1);pk=np.where(cone>0,2+(Hp-4)*cone**1.22*(.80+.20*sw)+9*(sw-.35)*sm(0,.25,cone)*sm(1.,.7,cone)+3*fbm(X/9,Z/9,seed+30,3)*cone,-99);h=np.maximum(h,pk);h=np.where(h>-50,np.maximum(h,.7),h)
    D=nd.distance_transform_edt(h<=0);sea_=seabed(-D,22,13,I);har=sm(rb*1.02,rb*.62,rad);sea_=np.maximum(sea_,-(2.0+9*sm(0,13,D)))*har+sea_*(1-har);h=np.where(h>0,h,sea_)
    h=np.where(h>0,grow(I,h,.9*np.clip(h/Hp,0,1),.035,1.9,14,1.2,.3,.7),h);h=np.where((rad<9)&(h>0),np.maximum(h,Hp*.96-1.3*rad),h)
    pt=lambda j,s,off=0:(lambda t,R:Fr.w((R+off)*np.cos(t),(R+off)*np.sin(t)))(arms[j][0]+arms[j][1]*s,ra*np.exp(b*arms[j][1]*s))
    # harbour flat on the inner side of arm 0, then the walk along the crest and up the curl
    fp=pt(1,.14,-7);h=shelf(I,h,*fp,21,r.uniform(15,18),4.);hs_=.60 if k==2 else .70;hb=pt(0,hs_,-7);chn=[(lambda t,R:(R*np.cos(t),R*np.sin(t)))(arms[0][0]+arms[0][1]*q,ra*np.exp(b*arms[0][1]*q-b*np.pi/k*.92)) for q in np.linspace(hs_-.02,1.3,12)];dc,_=seg(A,B,chn);h=np.where(dc<8.5,np.minimum(h,-4.5),h);h=np.where(dc>9,pad(I,h,*hb,12,3.2,6),h);tip=pt(0,.93,-1);a_=arms[0][0];cur=[Fr.w(R*np.cos(a_+np.log(R/ra)/b),R*np.sin(a_+np.log(R/ra)/b)) for R in(30,22,15,9,5)];h,tl,td=trail(I,h,[tip,pt(0,(hs_+.93)/2,-3),hb,pt(0,.28,-2),pt(0,.08,-1)]+cur[:1],3,3,grade=.8);h,tl2,td2=trail(I,h,cur,3,1.2,grade=1.15,cut=2.5)
    build(I,h,p['rock'],amp=3.0,trails=(td,td2),dip=.06,notch=3.)
    # secret: a water cave at the root of the last arm that runs under the peak
    best=(999,0,0)
    for a_ in np.linspace(0,6.28,72):
        c_,n_=np.cos(a_),np.sin(a_);R_=next((q for q in range(24,110) if h[cell(I,c_*q,n_*q)]<-1.5 and h[cell(I,c_*(q+5),n_*(q+5))]<-1.5),999)
        if R_<best[0]:best=(R_,c_,n_)
    R_,c_,n_=best;c0=(c_*13,n_*13);w1=(c_*(R_+4),n_*(R_+4));q_=(R_+13)/2;I.tube([(w1[0],1.2,w1[1]),(c_*q_-n_*4,1.5,n_*q_+c_*4),(c0[0],3,c0[1])],[4,3.6,6],None);I.ball(c0[0],3,c0[1],11,None,8);tidy(I)
    dress(I,two(I,*p['g']),trails=(td,td2),ledge=p['led'],snow=p['snow']);I.flood();I.ball(c0[0],0,c0[1],5,'gravel',1.6);chest(I,*(c0[0],2,c0[1]));[I.put(c0[0]+np.cos(a)*8,5+int(2*np.sin(3*a)),c0[1]+np.sin(a)*8,'amethyst') for a in np.arange(0,6.2,.5)]
    # harbour: three huts, a pier, moored rafts; lighthouse on the tip; ring at the summit
    clear(I,*hb,13);io=np.array(Fr.w(0,0))-np.array(hb);io=io/np.hypot(*io);e=pier(I,*(np.array(hb)),*io,13,4);sidev=np.array([-io[1],io[0]])
    for s_ in(-1,1):I.raft(e[0]-io[0]*5+sidev[0]*7*s_,e[1]-io[1]*5+sidev[1]*7*s_)
    for t_ in(-11,0,11):
        a,c=np.array(hb)+sidev*t_-io*(3 if t_ else 6)
        if I.at(a,c)>1:hut(I,a,c,7,9,p['roof'],turn=bool(r.integers(2)))
    tower(I,*tip,3.4,15,'brick' if p['rock']!='chalk' else 'quartz','lantern',0,'copper');clear(I,*tip,8);y=max((I.at(a,c),a,c) for a in range(-8,9) for c in range(-8,9));cairn(I,y[1],y[2],1.);sm_=(y[1],y[2])
    if k>2 or True:
        o=pt(1,.9,0);tower(I,*o,2.8,7,'brick_mossy',None,.3)
    woods(I,p['low'],.03,max_h=12,min_h=2,gap=3,clump=.4);woods(I,p['t'],.06,min_h=7,max_h=58,gap=3,clump=.4,slope=1.5);woods(I,'bush',.02,slope=1.6,gap=1);I.scatter('flowers',.03,where=sm(.1,.3,fbm(X/12,Z/12,seed+50)),min_h=3,on=p['g']);reef(I,.05,p['snow'] is None);boulders(I,14,(D>1)&(D<9)&(rad>rb*.5),['stone','andesite'] if p['rock']!='basalt' else 'basalt',(1.2,3))
    I.label(*tip,'Lighthouse on the arm tip');I.label(*e,'Landing: harbour pier');I.label(*pt(0,.28,-2),'Crest walk');I.label(*cur[1],'The curl climbs the peak');I.label(*sm_,'Payoff: summit cairn');I.label(*w1,'Secret: cave under the peak',y=2);I.label(*pt(1,.9,0),'Ruined watch post');I.label(*fp,'Level shoulder')
    view(I,Fr.yaw(np.degrees(arms[0][0]+arms[0][1]*.8)+r.uniform(-15,15)),32,'morning',.94);return I
def the_spine(seed=1,n=370):
    I=Isle(n,24+106,seed,sea=24);r=I.r;Fr=Frame(I);U,V,X,Z=Fr.U,Fr.V,I.X,I.Z
    p=pick(I,dict(alpine=dict(rock='grey',g=('grass_cold','grass'),t=['pine'],snow=46,led='grass_cold',light='cold'),heath=dict(rock='slate',g=('grass_dark','podzol'),t=['pine','dead'],snow=None,led='moss',light='storm'),ember=dict(rock='red',g=('grass_dry','red_sand'),t=['acacia','bush'],snow=None,led='grass_dry',light='sunset'),green=dict(rock='umber',g=('grass_lush','moss'),t=['oak','jungle'],snow=None,led='grass_lush',light='day')),'spine')
    k=int(r.integers(7,9));L=n/2-46;us=np.linspace(-L,L,k)+r.uniform(-7,7,k);amp=r.uniform(16,28);f0=r.uniform(0,6.28);vs=amp*np.sin(us/L*r.uniform(1.6,2.6)+f0)+r.uniform(-6,6,k);vs-=vs.mean();top=int(r.integers(2,k-2));Hk=np.array([1. if i==top else .80-.46*(abs(i-top)-1)/max(top-1,k-2-top,1) for i in range(k)])*r.uniform(90,97);Hk*=np.where(np.arange(k)==top,1,r.uniform(.84,1.08,k));ke=top if r.random()<.5 else top-1
    wx,wz=9*fbm(X/30,Z/30,seed+1,3),9*fbm(X/30,Z/30,seed+2,3);Fr.warp=(wx,wz,1.);A=U+wx;B=V+wz;ridgep=list(zip(us,vs));d,s=seg(A,B,ridgep);t=s*(k-1);i0=np.clip(t.astype(int),0,k-2);fr=t-i0;H1,H2=Hk[i0],Hk[i0+1];saddle=1-.42*4*fr*(1-fr);crest=(H1*(1-fr)+H2*fr)*saddle;kn=(i0==ke);crest=np.where(kn,(H1*(1-fr)+H2*fr)*(1-.16*4*fr*(1-fr)),crest)
    wid=(20+18*np.abs(2*fr-1)**1.0)*(.75+.35*sm(0,.5,np.minimum(s,1-s)*2));wid=np.where(kn,14+20*np.abs(2*fr-1)**2,wid)
    # ribs: spurs that run down from every summit and hold bays between them
    land=wid-d;hh=crest*np.clip(1-d/np.maximum(wid,1),0,1)**.9;ribs=[]
    for i in range(k):
        for sg in(-1,1):
            ln=r.uniform(38,62)*(.62+.45*Hk[i]/Hk.max());an=np.arctan2(*(np.array(ridgep[min(i+1,k-1)])-np.array(ridgep[max(i-1,0)]))[::-1])+sg*np.pi/2+r.uniform(-.35,.35);a=np.array(ridgep[i]);pts=[a+np.array([np.cos(an+q*r.uniform(-.25,.25)),np.sin(an+q*.2)])*ln*q for q in(0,.35,.7,1)];e,q=seg(A,B,pts);w=17*(1-.6*q);land=np.maximum(land,w-e);hh=np.maximum(hh,(Hk[i]*(1-q)**1.35+5*(1-q))*np.clip(1-e/w,0,1)**.8);ribs.append((pts,i,sg,ln))
    # drowned cols: the outer links lie under water
    cutn=[i for i in(0,k-2) if r.random()<.8] or [0]
    for c in cutn:land=np.where((i0==c)&(np.abs(fr-.5)<.5),np.minimum(land,(np.abs(fr-.5)-.17)*60+2*fbm(X/9,Z/9,seed+5,2)),land)
    land=land+3*fbm(X/10,Z/10,seed+6,3);h=np.where(land>0,np.maximum(hh,1+.3*land),-9);sdv=sdist(h>0);h=np.where(h>0,h,seabed(sdv,22,11,I))
    T=1.55+.5*fbm(X/40,Z/40,seed+8,2)+1.3*kn;h=np.where(h>0,.35*h+.65*grow(I,h,1.5*np.clip(hh/80,0,1)**.8,.055,T,34,1.6,.4,.8),h);h=np.where(h>0,np.maximum(h,hh*(.86+.12*fbm(X/8,Z/8,seed+9,3))*sm(11,3,d)),h);h=calm(h)
    q=lambda i:Fr.w(*ridgep[i]);inv=lambda i,f:Fr.w(*(np.array(ridgep[i])*(1-f)+np.array(ridgep[i+1])*f))
    # cove landing in the widest bay on the lee side, trail to the col, along the knife edge to the summit hut
    st=top;far=ke+1 if ke==top else ke;sg=int(r.choice([-1,1]));bay=None
    cols=inv(far,.5) if far<k-2 else inv(far-1 if far-1!=ke else ke,.5);tg=np.array(ridgep[min(far+1,k-1)])-np.array(ridgep[far-1]);tg=tg/np.hypot(*tg);nr=np.array([-tg[1],tg[0]])*sg;cl=np.array(ridgep[far])*.5+np.array(ridgep[min(far+1,k-1)])*.5 if far<k-1 else np.array(ridgep[far]);dv=np.array(Fr.w(*nr));cv=shore(I,h,*Fr.w(*cl),*dv);cv=(cv[0]-dv[0]*7,cv[1]-dv[1]*7);h=pad(I,h,*cv,13,2.6,9);h=np.where((np.hypot(X-cv[0],Z-cv[1])<13)&(h<1),1.4,h)
    h,_,t1=trail(I,h,[cv,Fr.w(*cl),q(far)],3,1.8,grade=.95);h,_,t2=trail(I,h,[q(far),inv(ke,.5),inv(ke,.24 if st==ke else .76)],2.2,.5,grade=.9,cut=2.5);se=inv(ke,.24 if st==ke else .76);dc=np.hypot(A-us[top],B-vs[top]);tooth=Hk[top]*1.03-(2.35+.7*fbm(X/9,Z/9,seed+12,3))*dc;h=calm(np.where((t2>2.5)&(h>0),np.maximum(h,np.minimum(tooth,h+(t2-2.5)*3.2)),h))
    # flat shelf half way for the pack's own structures
    cs=[i for i in range(1,k-1) if i not in(top,far,ke,ke+1)] or [0 if top>k/2 else k-1];ci=max(cs,key=lambda i:abs(i-top));rb_=ribs[ci*2+(1 if sg<0 else 0)][0];fl_=Fr.w(*(np.array(rb_[1])*.35+np.array(rb_[2])*.65));h=np.where(t1>4,shelf(I,h,*fl_,20,float(np.clip(h[cell(I,*fl_)],7,13))),h);dq=dv/np.hypot(*dv);cd,_=seg(X,Z,[(cv[0]+dq[0]*14,cv[1]+dq[1]*14),(cv[0]+dq[0]*85,cv[1]+dq[1]*85)]);h=np.where((cd<8+2*fbm(X/9,Z/9,seed+15,2)),np.minimum(h,-4),h)
    build(I,h,p['rock'],amp=2.7,trails=(t1,t2),dip=.16,notch=3.,start=(1.1,2.4))
    # secret: a tunnel at water level straight through a col
    c=[i for i in range(1,k-2) if i!=ke and i!=far];c=c[int(r.integers(len(c)))] if c else 1;m0=np.array(ridgep[c])*.5+np.array(ridgep[c+1])*.5;tt=np.array(ridgep[c+1])-np.array(ridgep[c]);tt=tt/np.hypot(*tt);nn=np.array([-tt[1],tt[0]]);P3=[(*Fr.w(*(m0+nn*a+tt*3*np.sin(a/9))),) for a in(-58,-30,-12,0,12,30,58)];I.tube([(a[0],1.5,a[1]) for a in P3],[4,4,4.5,7.5,4.5,4,4],None);sc=P3[3]
    tidy(I);dress(I,two(I,*p['g']),trails=(t1,t2),ledge=p['led'],snow=p['snow'],cliff=1.45,beach='gravel' if p['rock'] in('slate','grey') else 'red_sand' if p['rock']=='red' else 'sand',pathmat='path' if p['rock']!='red' else 'terracotta_white');I.flood();I.ball(sc[0],0,sc[1],3.5,'gravel',1.7);chest(I,sc[0],2,sc[1]);[I.put(sc[0]+np.cos(a)*6.5,4,sc[1]+np.sin(a)*6.5,'soul_fire' if p['rock']=='slate' else 'glowstone') for a in np.arange(0,6.2,1.2)]
    yy=(0,*se);tower(I,yy[1],yy[2],3,7,'brick_mossy','lantern',.1);cairn(I,*q(far));clear(I,*cv,8);hut(I,*cv,7,7,'planks_dark','log_dark');dq=dv/np.hypot(*dv);e=pier(I,*cv,*dq,15);I.raft(e[0]+dq[0]*7,e[1]+dq[1]*7)
    tr=.045 if p['rock']!='red' else .012;woods(I,p['t'],tr,min_h=3,max_h=44,gap=2,clump=.4,slope=1.25,size=(.6,1.05));woods(I,'bush',.02,slope=1.5,gap=1,max_h=60)
    boulders(I,26,(sdv<-2)&(sdv>-14)&(cd>12),ROCK[p['rock']][0][0],(1.4,4));reef(I,.04,p['rock'] in('red','umber'))
    I.label(*e,'Landing: shingle cove');I.label(*Fr.w(*cl),'First col');I.label(*q(far),'Cairn');I.label(*inv(ke,.5),'Knife-edge walk');I.label(yy[1],yy[2],'Payoff: summit beacon');I.label(*fl_,'Flat shelf');I.label(*sc,'Secret: tunnel under the col',y=3)
    view(I,Fr.yaw(90*sg+r.uniform(12,30)*r.choice([-1,1])),24,p['light'],.95);return I
def continent(seed=1,n=510):
    I=Isle(n,24+100,seed,sea=24);r=I.r;Fr=Frame(I);U,V,X,Z=Fr.U,Fr.V,I.X,I.Z
    p=pick(I,dict(temperate=dict(rock='grey',wet=['oak','birch'],wetg=('grass','grass_lush'),dry=['acacia'],dryg=('grass_dry','sand'),hill=['pine'],hillg=('grass_cold','podzol'),high=['cherry'],highg=('grass_cherry','grass'),snow=56,light='day'),boreal=dict(rock='slate',wet=['pine','pine','birch'],wetg=('podzol','grass_dark'),dry=['gold','birch'],dryg=('grass_dry','grass'),hill=['pine'],hillg=('grass_cold','snow'),high=['autumn'],highg=('grass_cold','grass_dry'),snow=42,light='cold'),sunland=dict(rock='red',wet=['jungle','oak'],wetg=('grass_lush','moss'),dry=['acacia'],dryg=('red_sand','grass_dry'),hill=['oak','acacia'],hillg=('grass_dry','grass'),high=['gold'],highg=('grass','grass_dry'),snow=None,light='morning')),'continent')
    wx,wz=16*fbm(X/60,Z/60,seed+1,3),16*fbm(X/60,Z/60,seed+2,3);Fr.warp=(wx,wz,1.);A,B=U+wx,V+wz;f,bays=outline(I,A,B,206,seed,.20,int(r.integers(3,5)),r.uniform(1.08,1.25))
    # delta bulge on the +U coast; keep bays off it
    dl=r.uniform(-35,35);mu=165;f=smax(f,62-np.hypot(A-mu+30,(B-dl)*.8)+6*fbm(X/20,Z/20,seed+3,3),12);f=np.minimum(f,n/2-14-np.maximum(np.abs(X),np.abs(Z)));land=f>0;lab,_=nd.label(land);sz=np.bincount(lab.ravel());sz[0]=0;land=(lab>0)&(sz[lab]>60);d=gau(sdist(land),1.5)
    # massif on the far side: a bent range with one lead summit
    mc=-r.uniform(70,88);k=6;vs=np.linspace(-108,108,k)*r.uniform(.8,1);us=mc+r.uniform(-16,16,k)-22*np.cos(vs/70);top=int(r.integers(1,k-1));Hk=np.array([1-.16*abs(i-top) for i in range(k)])*r.uniform(84,94);dm,s=seg(A,B,list(zip(us,vs)));t=s*(k-1);i0=np.clip(t.astype(int),0,k-2);fr=t-i0;cr=(Hk[i0]*(1-fr)+Hk[i0+1]*fr)*(1-.30*4*fr*(1-fr));mt=cr*1.08*np.clip(1-dm/(56+14*fbm(X/40,Z/40,seed+4,2)),0,1)**1.1
    base=1.2+9*sm(2,70,d)+5*sm(-.1,.5,fbm(X/55,Z/55,seed+5,3))*sm(8,40,d)+10*sm(60,-120,A)*sm(5,50,d);hc=np.array([r.uniform(-20,50),r.choice([-1,1])*r.uniform(78,98)]);hl=17*sm(52,30,np.hypot(A-hc[0],B-hc[1]))*sm(4,16,d) # a tableland away from the range
    rv=[(us[top]+34,vs[top]*.6),(-25,vs[top]*.35+r.uniform(-22,22)),(35,dl*.5+r.uniform(-28,28)),(90,dl*.8+r.uniform(-20,20)),(mu-32,dl)];dr,rs=seg(A,B,rv);h=np.where(land,np.maximum(base+hl,mt),0);trough=(26*(1-rs)**2.2+1.2)+np.maximum(dr-5,0)*.11;h=np.where(land,smin(h,np.maximum(trough,1),4),0)
    h=np.where(land,np.maximum(h,.8),0);up=1.35*np.clip(mt/80,0,1)**.75;h=grow(I,h,up,.05*(1+0*h),1.35,34,1.7,.5,.8);h=np.where(land,np.maximum(h,mt*.80*sm(24,4,dm)),h);h=calm(np.where(land,np.maximum(h,.8),0))
    # shores: cliffs where the weather bites, beaches elsewhere
    wd=r.uniform(0,6.28);gz,gx=np.gradient(gau(d,7));g=np.hypot(gx,gz)+1e-6;ex=sm(.25,.8,-(gx*np.cos(wd)+gz*np.sin(wd))/g+.35*fbm(X/40,Z/40,seed+6,2));cl=(13+8*fbm(X/30,Z/30,seed+7,3))*ex*sm(30,3,d)*sm(26,55,np.hypot(A-mu,B-dl));h=np.where(land,np.maximum(h,cl*sm(.5,4,d)),h);h=np.where(land,np.minimum(h,np.where(ex<.4,.8+d*.5+np.maximum(d-16,0)**1.35*.5,999)),h)
    fan=sm(60,34,np.hypot(A-mu+18,(B-dl)*.85));h=np.where(land,h*(1-fan)+(1.0+.9*fbm(X/9,Z/9,seed+8,3))*fan,h)
    R=River();src=Fr.w(rv[0][0],rv[0][1]);lv=float(max(gau(h,3)[cell(I,*src)],26));lk=src;h=R.lake(I,h,*lk,r.uniform(12,16),round(lv),5);rim=Fr.w(rv[0][0]+22,rv[0][1]);h=R.run(I,h,rim,(2,6),(1,4),.10,7,15,np.where(h>0,np.where(dr<14,2+(1-rs)*30+dr*.35,h+40),h));h=np.where(land|(R.W>-99),h,np.minimum(h,0))
    for q in range(2):
        a=Fr.w(mc+r.uniform(30,44),vs[top]*.4+(-1)**q*r.uniform(45,70));h=R.run(I,h,a,(1.2,2.2),(1,2),.22,3,11)
    ap=(mu-40,dl)
    for q in range(3):
        e=(mu+46,dl+(q-1)*r.uniform(38,54));mid=((ap[0]+e[0])/2,(ap[1]+e[1])/2+r.uniform(-9,9));dd,_=seg(A,B,[ap,mid,e]);h=np.where(dd<r.uniform(3,4.6)+1.2*fbm(X/11,Z/11,seed+9+q,2),np.minimum(h,-2.2),h)
    vp=Fr.w(r.uniform(30,60),dl*.5+r.choice([-1,1])*r.uniform(40,50));h=np.where(R.D>9,pad(I,h,*vp,30,float(np.clip(gau(h,6)[cell(I,*vp)],5,11)),16),h);d=gau(sdist((h>0)|(R.W>-99)),1);h=np.where((h>0)|(R.W>-99),h,np.where(R.D<0,h,np.minimum(seabed(d,22,17,I),h)))
    bays=sorted(bays,key=lambda b:abs(b[0]-15)-.4*abs(b[1]));bb=bays[0];b0=np.array(Fr.w(bb[0],bb[1]));cen=np.array(Fr.w(bb[0]*.3,bb[1]*.3));dv=(b0-cen)/np.hypot(*(b0-cen));c0=b0*1.;
    while h[cell(I,*c0)]<=.5 and np.hypot(*c0)>40:c0=c0-dv
    c0=c0-dv*8;h=np.where(R.D>4,pad(I,h,*c0,12,2.6,10),h)
    sm_=Fr.w(us[top],vs[top]);pas=np.array(Fr.w(rv[0][0]+4,rv[0][1]+22));av=np.where(R.D<3,25.,0);h2,_,td=trail(I,h,[c0,vp,Fr.w(-22,rv[1][1]+16),pas],3,5,13,.5,av);h=np.where(R.D>3,h2,h)
    ce=Fr.w(hc[0],hc[1]);cy=float(gau(h,2)[cell(I,*ce)]);h=np.where(np.hypot(X-ce[0],Z-ce[1])<20,np.maximum(h,cy-1),h)
    build(I,h,p['rock'],amp=2.8,R=R,trails=(td,),dip=.05,start=(1.2,2.4));I.cyl(ce[0],-9,cy+6,ce[1],9.5,None,8);I.ball(ce[0],0,ce[1],13,None,9);tidy(I)
    # living zones: river and height are the borders, the range casts a rain shadow
    h0=np.maximum(h,0);sh=np.sign(r.uniform(-1,1));wet=sh*(B-np.interp(A,[a[0] for a in rv],[a[1] for a in rv]))+9*fbm(X/20,Z/20,seed+11,3);dry=(wet<0)&(A>mc+20);far=~dry&(A>-60);T=np.where(dry,two(I,*p['dryg'],size=26,cut=.18),np.where(far,two(I,*p['wetg'],s=1),two(I,*p['hillg'],s=2)));hill=h0+5*fbm(X/18,Z/18,seed+12,3)>21;T=np.where(hill,two(I,*p['hillg'],s=2),T);tb=np.hypot(A-hc[0],B-hc[1])+6*fbm(X/14,Z/14,seed+13,3)<50;T=np.where(tb,two(I,*p['highg'],s=3),T);mead=(R.D+7*fbm(X/22,Z/22,seed+14,3)<30)&~hill&~tb&(R.D>-90)&(A>-70);T=np.where(mead,m('grass'),T);fanz=fan+.25*fbm(X/10,Z/10,seed+15,3)>.5;T=np.where(fanz,np.where(fbm(X/7,Z/7,seed+16,3)>.05,m('mud'),m('moss')),T).astype(np.uint8);Un=np.where(np.isin(T,[m('sand'),m('red_sand')]),m('sandstone' if p['rock']!='red' else 'terracotta'),m('dirt')).astype(np.uint8)
    dress(I,T,Un,R=R,trails=(td,),snow=p['snow'],expo=ex,beach='sand' if p['rock']!='slate' else 'gravel',ledge='moss' if p['rock']!='red' else 'terracotta');lay_water(I,R)
    clear(I,*vp,24);clear(I,*c0,10);clear(I,*lk,17);clear(I,*ce,11)
    nz_=lambda s_,a=.0,b=.3:sm(a,b,fbm(X/30,Z/30,seed+s_,3));zone=lambda q:q.astype(float)
    woods(I,p['wet'],.045,zone(far&~hill&~tb&~mead&~fanz)*nz_(20,-.35,.05),gap=4,min_h=3);woods(I,p['hill'],.045,zone(hill|(~dry&~far))*zone(~tb)*nz_(21,-.3,.1),gap=3,max_h=(p['snow'] or 62)+4,edge=22,slope=1.15);woods(I,p['dry'],.006,zone(dry&~hill&~tb&~mead&~fanz),gap=5);woods(I,p['high'],.035,zone(tb)*nz_(22,-.2,.2),gap=4);woods(I,'mangrove',.03,zone(fanz),gap=4,min_h=1);woods(I,p['wet'],.004,zone(mead),gap=6);woods(I,'bush',.006,min_h=3,gap=1,slope=1.3,max_h=50)
    I.scatter('flowers',.05,where=zone(mead)*nz_(23,.1,.3),on=['grass']);fz=np.hypot(X-vp[0],Z-vp[1]);reef(I,.012)
    # built: landing pier, a bridge where the road meets the river, waystone, tarn shrine, cenote hoard
    e=pier(I,*c0,*dv,18,4);I.raft(e[0]+dv[0]*8,e[1]+dv[1]*8);hut(I,*(c0-dv*3),7,9);L=R.lines[0][0];q=L[int(len(L)*.55)][::-1];tt=L[int(len(L)*.55)+6][::-1]-L[int(len(L)*.55)-6][::-1];tt=tt/np.hypot(*tt);nn=np.array([-tt[1],tt[0]]);bridge_deck(I,tuple(q-nn*8),tuple(q+nn*8),2,arch=3)
    henge(I,*pas,7,8,'brick_mossy' if p['rock']!='slate' else 'brick_deep');cairn(I,*Fr.w(-22,rv[1][1]+16));I.flood();I.ball(ce[0],0,ce[1],3.5,'moss',1.6);chest(I,ce[0],2,ce[1])
    hd=np.argwhere((ex>.7)&(h>9)&(d>5)&(d<12)&(np.hypot(A-mu,B-dl)>90));lt=None
    if len(hd):a=hd[r.integers(len(hd))];lt=(a[1]-n/2,a[0]-n/2);tower(I,*lt,3.6,15,'quartz' if p['rock']!='red' else 'terracotta_white','lantern',0,'copper')
    I.label(*e,'Landing: sheltered bay');I.label(*vp,'Village plain (60 across)');I.label(*q,'River bridge');I.label(*Fr.w(mu,dl),'Delta');I.label(*pas,'Payoff: tarn and stone ring');I.label(*ce,'Secret: sunken pool',y=8);I.label(*sm_,'Lead summit')
    if lt:I.label(*lt,'Lighthouse')
    view(I,Fr.yaw(r.uniform(-40,40)),33,p['light'],.95);return I
def fjordland(seed=1,n=500):
    I=Isle(n,24+110,seed,sea=24);r=I.r;Fr=Frame(I);U,V,X,Z=Fr.U,Fr.V,I.X,I.Z
    p=pick(I,dict(nordic=dict(rock='slate',g=('grass_cold','grass'),low=('grass','grass_lush'),t=['pine'],lt=['birch','pine'],snow=66,light='cold',roof='planks_red'),autumnal=dict(rock='grey',g=('grass_dry','grass_cold'),low=('grass','grass_dry'),t=['pine','gold'],lt=['autumn','gold','birch'],snow=74,light='morning',roof='planks_dark'),temperate=dict(rock='umber',g=('grass_lush','grass_dark'),low=('grass_lush','moss'),t=['pine','oak'],lt=['oak','jungle'],snow=82,light='day',roof='planks_dark')),'fjord')
    wx,wz=13*fbm(X/50,Z/50,seed+1,3),13*fbm(X/50,Z/50,seed+2,3);Fr.warp=(wx,wz,.5);A,B=U+wx,V+wz;f,_=outline(I,A,B,205,seed,.16,0,r.uniform(1.05,1.25),9);f=np.minimum(f,n/2-16-np.maximum(np.abs(X),np.abs(Z)));land=f>0;lab,_n=nd.label(land);sz=np.bincount(lab.ravel());sz[0]=0;land=(lab>0)&(sz[lab]>60);d=gau(sdist(land),1.5)
    wd=0.;out=sm(-120,170,A) # the open sea lies on +U: the plateau tips up toward the back
    # inlets: long, bent, one main arm with a branch, shorter ones beside it
    k=int(r.integers(4,6));fj=[];ys=np.linspace(-118,118,k)+r.uniform(-10,10,k);main=int(np.argmin(np.abs(ys)));W=np.full(X.shape,1e9);FS=np.zeros(X.shape)
    for i in range(k):
        ln=r.uniform(270,310) if i==main else r.uniform(130,215);sg=r.choice([-1,1]);pts=[];x=220.;y=ys[i]*1.15
        m_=9
        for j in range(m_+1):
            t=j/m_;pts.append((x-ln*t,y*(1-.15*t)+sg*(20 if i==main else 13)*np.sin(t*r.uniform(5.6,6.6))*sm(0,.25,t)))
        dd,s=seg(U+.5*wx,V+.5*wz,pts);w=(17 if i==main else 12)*(1-.42*s)+3*fbm(X/24,Z/24,seed+20+i,2);e=dd-w;FS=np.where(e<W,s,FS);W=np.minimum(W,e);fj.append((pts,ln,w))
        if i==main:
            b0=pts[5];sg=-1 if b0[1]>0 else 1;bp=[b0,(b0[0]-22,b0[1]+sg*26),(b0[0]-28,b0[1]+sg*52),(b0[0]-50,b0[1]+sg*68)];br_=bp;dd,s=seg(U+.5*wx,V+.5*wz,bp);e=dd-(10.5-3*s);FS=np.where(e<W,s,FS);W=np.minimum(W,e)
    pl=44+13*(1-out)+6*fbm(X/60,Z/60,seed+3,3);pc=[(-r.uniform(95,130),r.uniform(-70,-20)),(-r.uniform(60,120),r.uniform(30,90)),(r.uniform(-10,40),r.choice([-1,1])*r.uniform(85,110))];pk=0
    for i,(a,b) in enumerate(pc):pk=np.maximum(pk,r.uniform(30,42)*(1.12 if i==0 else .9)*np.clip(1-np.hypot(A-a,(B-b)*.8)/r.uniform(56,72),0,1)**1.1)
    h=np.where(land,pl+pk,0);h=np.where(land,np.minimum(h,3+d*(1.6+1.5*sm(-.1,.4,fbm(X/45,Z/45,seed+4,2)))),0);h=np.where(land,np.minimum(h,np.maximum(W,.1)*2.7+1),h);h=np.where(W<=0,0,h);h=grow(I,h,.35+1.2*np.clip(pk/30,0,1),.016,2.3,24,1.3,.35,.8)
    # clean U-shaped walls: talus foot, sheer face, rounded shoulder
    e=np.maximum(W,0);wall=1+e*.75*(e<5)+(e>=5)*(3.75+(e-5)*(4.2+1.6*fbm(X/26,Z/26,seed+5,2)));wall=np.where(e>17,50+(e-17)*.55,wall);h=np.where(land,np.minimum(h,np.maximum(wall,1)),h);h=np.where(W<=0,-1.,h);h=calm(h);R=River()
    # hanging valleys: streams kept high until the brink
    hang=[];cand=np.argwhere((W>42)&(W<75)&(h>44)&(d>26)&(FS>.12));r.shuffle(cand)
    for a in cand[:4000]:
        c=(a[1]-n/2,a[0]-n/2)
        if len(hang)<6 and all(np.hypot(c[0]-q[0],c[1]-q[1])>62 for q in hang):
            h=R.run(I,h,c,(1.8,3.2),(1,2),.32,3,13);hang.append(c)
    if R.W is None:R.W=np.full(h.shape,-99.,np.float32);R.D=np.full(h.shape,999.,np.float32);R.lines=[]
    # head of the main inlet: river flat with the landing
    hd=np.array(Fr.w(*fj[main][0][-1]));nx_=np.array(Fr.w(*fj[main][0][-2]));dv=nx_-hd;dv=dv/np.hypot(*dv);hc=hd-dv*4;q=np.hypot(X-hc[0],Z-hc[1])+6*fbm(X/14,Z/14,seed+6,3);flat=1.6+np.maximum(q-8,0)*.09;fz=sm(44,32,q)*((W>-3)|(q<16));h=np.where((fz>0)&(R.W<-90),h*(1-fz)+np.minimum(np.maximum(h,flat),flat)*fz,h);h=np.where((q>30)&(q<48)&(h>0),np.minimum(h,flat+np.maximum(q-30,0)*2.6),h)
    land=(h>0)&((W>0)|(q<38));wl=(h>0)|(R.W>-99)
    # a viewpoint on the brink above the main inlet, reached from the head
    jj=6;bp_=np.array(fj[main][0][jj]);side=1 if r.random()<.5 else -1;best=None
    for sg in(side,-side):
        for o in range(24,60,3):
            c=Fr.w(bp_[0],bp_[1]+sg*o);i,j=cell(I,*c)
            if W[i,j]>9 and h[i,j]>30 and best is None:best=c
    lo=best or Fr.w(-60,40);av=np.where(R.D<3,30.,0)+np.where(W<0,30.,0);h2,_,td=trail(I,h,[hc-dv*6,lo],3,2.2,9,.85,av);h=np.where(R.D>2,h2,h);sh_=None
    cand=np.argwhere((W>34)&(d>40)&(h>38)&(h<70));sp=cand[np.argmin(nd.generic_gradient_magnitude(gau(h,9),nd.sobel)[tuple(cand.T)])] if len(cand) else np.array([n//2,n//2]);sp=(sp[1]-n/2,sp[0]-n/2);h=np.where(R.D>5,pad(I,h,*sp,18,None,14),h)
    wat=(h<=0)&(R.W<-90);dw=nd.distance_transform_edt(wat);inl=W<3;h=np.where(wat,np.where(inl&(d>-6),-np.minimum(2+1.5*dw,15),seabed(-dw,22,14,I)),h)
    build(I,h,p['rock'],amp=3.0,R=R,trails=(td,),dip=.10,notch=2.,start=(1.3,2.5));
    # secret: a slot in the wall of the branch leading to a roofless pool
    be=np.array(Fr.w(*br_[-1]));bd=be-np.array(Fr.w(*br_[-2]));bd=bd/np.hypot(*bd);sc=be+bd*30;I.tube([(be[0]-bd[0]*4,2,be[1]-bd[1]*4),(be[0]+bd[0]*14,2.5,be[1]+bd[1]*14),(sc[0],3,sc[1])],[4,3.2,4],None);I.cyl(sc[0],-3,100,sc[1],10,None,15);tidy(I)
    low=h+5*fbm(X/20,Z/20,seed+7,3)<22;T=np.where(low,two(I,*p['low'],s=1),two(I,*p['g'],size=24));dress(I,T,R=R,trails=(td,),snow=p['snow'],beach='gravel',cliff=1.6,ledge='moss' if p['rock']!='grey' else 'grass_dry');lay_water(I,R);I.flood()
    I.ball(sc[0],0,sc[1],5,'moss',1.7);chest(I,sc[0]-1,2,sc[1]);I.waterfall(sc[0]+bd[0]*9,sc[1]+bd[1]*9,30,-bd[0],-bd[1],3,'ice',0)
    clear(I,*hc,13);clear(I,*lo,8);clear(I,*sp,15);nr=np.array([-dv[1],dv[0]])
    for t_ in(-14,0,14):
        a=hc+nr*t_-dv*(4 if t_ else 13);
        if 1<I.at(*a)<8:hut(I,*a,7,9,p['roof'],turn=bool(r.integers(2)))
    e=pier(I,*hc,*dv,16,4);I.raft(e[0]+dv[0]*7,e[1]+dv[1]*7);m1=np.array(Fr.w(*fj[main][0][3]));I.raft(*m1);tower(I,*lo,3.2,9,'brick','lantern',.08)
    nz_=lambda s_,a,b:sm(a,b,fbm(X/28,Z/28,seed+s_,3));woods(I,p['lt'],.045,low*nz_(30,-.4,.0),gap=3,min_h=3,slope=1.2);woods(I,p['t'],.045,(~low)*nz_(31,-.15,.2),gap=3,max_h=p['snow']+4,edge=20,slope=1.1);woods(I,'bush',.006,gap=1,slope=1.4);I.scatter('flowers',.02,where=nz_(32,.1,.3),on=p['g']+p['low'],max_h=60);reef(I,.012,False)
    mth=np.array(Fr.w(*fj[main][0][1]));I.label(*mth,'Mouth of the main fjord',y=1);I.label(*e,'Landing: village flat at the head');I.label(*lo,'Payoff: brink tower');I.label(*sp,'Plateau for big structures');I.label(*sc,'Secret: hidden pool',y=4)
    ln_=[q for q in R.lines if W[cell(I,q[0][-1][1],q[0][-1][0])]<4] or R.lines
    if ln_:g=ln_[0][0][-1];I.label(g[1],g[0],'Hanging-valley fall')
    view(I,Fr.yaw(r.uniform(-24,24)),36,p['light'],.95);return I
def inland_sea(seed=1,n=520):
    I=Isle(n,24+92,seed,sea=24);r=I.r;Fr=Frame(I);U,V,X,Z=Fr.U,Fr.V,I.X,I.Z
    p=pick(I,dict(autumn=dict(rock='grey',sec=[(('grass','grass_dry'),['autumn','gold','autumn'],.035),(('grass_dark','podzol'),['pine','autumn'],.045),(('grass_dry','grass'),['gold','birch'],.012),(('grass','grass_lush'),['oak','birch'],.03)],isle='cherry',ig=('grass_cherry','moss'),light='morning',roof='planks_dark'),south=dict(rock='chalk',sec=[(('grass_lush','grass'),['oak','jungle'],.04),(('grass_dry','sand'),['acacia'],.008),(('grass','grass_lush'),['oak','birch'],.02),(('grass_cherry','grass'),['cherry'],.03)],isle='palm',ig=('grass_lush','moss'),light='day',roof='planks_red'),winter=dict(rock='slate',sec=[(('snow','grass_cold'),['pine'],.03),(('grass_cold','podzol'),['pine','pine','birch'],.045),(('snow','ice'),['pine','dead'],.006),(('grass_cold','grass_dark'),['pine'],.03)],isle='pale',ig=('grass_cold','snow'),light='cold',roof='planks_red')),'inland')
    wx,wz=17*fbm(X/62,Z/62,seed+1,3),17*fbm(X/62,Z/62,seed+2,3);Fr.warp=(wx,wz,1.);A,B=U+wx,V+wz;f,_=outline(I,A,B,214,seed,.13,int(r.integers(2,4)),r.uniform(1.03,1.16));f=np.minimum(f,n/2-15-np.maximum(np.abs(X),np.abs(Z)));iu,iv=r.uniform(4,26),r.uniform(-18,18);th=np.arctan2(B-iv,A-iu);ri=np.hypot(A-iu,(B-iv)*r.uniform(.86,1.12));rin=r.uniform(90,102)*(1+.22*fbm(np.cos(th)*1.7+3,np.sin(th)*1.7+3,seed+3,3)+.10*fbm(np.cos(th)*5,np.sin(th)*5,seed+4,2));g=ri-rin
    # the strait lies on +U and doglegs once
    sy=r.uniform(-16,16);bend=r.choice([-1,1])*r.uniform(10,20);pts=[(iu+50,iv),(iu+95,sy+bend),(165,sy-bend*.7),(262,sy)];ds,ss=seg(U+.35*wx,V+.35*wz,pts);sw=r.uniform(12,15)+4*fbm(X/20,Z/20,seed+5,2);st=ds-sw;land=(f>0)&(g>0)&(st>0);lab,_n=nd.label(land);sz=np.bincount(lab.ravel());sz[0]=0;land=(lab>0)&(sz[lab]>80);d=gau(sdist(land),1.4)
    back=sm(60,-150,A);thk=gau(d,12);h=1.+7*sm(2,45,d)+7*sm(-.15,.5,fbm(X/50,Z/50,seed+6,3))*sm(6,34,d);an=np.arctan2(B,A);k=6;pk=np.zeros(X.shape);lead=r.uniform(-.5,.5)
    for i in range(k):
        a=np.pi+lead+(i-(k-1)/2)*r.uniform(.36,.46);q=r.uniform(150,166);c=(np.cos(a)*q,np.sin(a)*q);Hh=r.uniform(38,50)*(1.45 if i==k//2 else 1.);pk=np.maximum(pk,Hh*np.clip(1-np.hypot(A-c[0],B-c[1])/r.uniform(46,58),0,1)**1.12)
        if i==k//2:sumt=c
    gate=np.zeros(X.shape);gp=[]
    for sg,u_ in((-1,r.uniform(150,168)),(1,r.uniform(162,176))):
        cy_=np.interp(u_,[a[0] for a in pts],[a[1] for a in pts])+sg*34;gate=np.maximum(gate,r.uniform(36,44)*np.clip(1.25-np.hypot((A-u_)*.75,B-cy_)/44,0,1)**.8);gp.append((u_,cy_))
    h=np.where(land,h+pk,0);h=grow(I,h,1.25*np.clip(pk/45,0,1)**.8,.055,1.25,30,1.6,.5,.8);h=np.where(land,np.maximum(h,gate*sm(0,9,d)*(1+.12*fbm(X/14,Z/14,seed+7,3))),0);wd=r.uniform(0,6.28);gz,gx=np.gradient(gau(d,7));gg=np.hypot(gx,gz)+1e-6;ex=sm(.2,.8,-(gx*np.cos(wd)+gz*np.sin(wd))/gg+.4*fbm(X/40,Z/40,seed+8,2))*(g>45);h=np.where(land,np.maximum(h,(15+8*fbm(X/28,Z/28,seed+9,3))*ex*sm(28,3,d)*sm(.5,4,d)),h);h=np.where(land&(gate<8)&(ex<.4),np.minimum(h,.8+d*.45+np.maximum(d-14,0)**1.3*.5),h);h=calm(np.where(land,np.maximum(h,.8),0))
    R=River();ns=0;cand=np.argwhere((h>16)&(d>26)&(A<40));r.shuffle(cand);hs=[]
    for a in cand[:4000]:
        c=(a[1]-n/2,a[0]-n/2)
        if ns<4 and all(np.hypot(c[0]-q[0],c[1]-q[1])>85 for q in hs):h=R.run(I,h,c,(1.4,4),(1,3),.16,5,13);hs.append(c);ns+=1
    if R.W is None:R.W=np.full(h.shape,-99.,np.float32);R.D=np.full(h.shape,999.,np.float32);R.lines=[]
    # the isle in the middle: a broken plug with a terrace and a temple court on its crown
    ic=(iu+r.uniform(-14,14),iv+r.uniform(-14,14));ir=r.uniform(34,42);u_,v_=U-ic[0]+.6*wx,V-ic[1]+.6*wz;q=np.hypot(u_,v_*r.uniform(.85,1.2))/ir+.14*fbm(X/15,Z/15,seed+10,3);tl=(u_*np.cos(wd)+v_*np.sin(wd))/ir;ih=np.where(q<1,1+5*sm(1,.72,q)+(15+5*tl)*sm(.74,.60,q)+(13+4*tl)*sm(.46,.36,q)+2*fbm(X/11,Z/11,seed+11,3),0);h=np.where(q<1,np.maximum(ih,.9),h);Iq=q;ctr=Fr.w(ic[0]-.0,ic[1]);h=pad(I,h,*ctr,10,float(gau(h,2)[cell(I,*ctr)]),4)
    # flats, harbour on the inner shore, road over the back hills, second way in
    vp=None;cand=np.argwhere((d>36)&(h<16)&(R.D>34)&(gate<4));vp=cand[r.integers(len(cand))] if len(cand) else np.array([n//2+150,n//2]);vp=(vp[1]-n/2,vp[0]-n/2);h=np.where(R.D>8,pad(I,h,*vp,28,float(np.clip(gau(h,6)[cell(I,*vp)],5,12)),14),h)
    ha=np.pi+lead+r.choice([-1,1])*r.uniform(.5,.9);hv=np.array(Fr.w(np.cos(ha),np.sin(ha)));c0=np.array(Fr.w(iu,iv))+hv*62
    while h[cell(I,*c0)]<=.5 and np.hypot(*c0)<n*.45:c0=c0+hv
    c0=c0+hv*8;h=np.where(R.D>3,pad(I,h,*c0,13,2.8,10),h);av=np.where(R.D<3,25.,0);sq=np.array(sumt);tv=Fr.w(*(sq*.97));h2,_,td=trail(I,h,[c0,tv],3,3.5,11,.75,av);h=np.where(R.D>2,h2,h);piers=-hv
    a0=np.array(Fr.w(*(np.array(ic)+np.array([ir*.86,0]))));h2,_,t2=trail(I,h,[a0,ctr],3,1.2,7,1.,None);h=np.where(Iq<1.05,h2,h)
    wat=(h<=0)&(R.W<-90);h=np.where((h<=0)&(R.W<-90)&land&(R.D>1),.8,h);wat=(h<=0)&(R.W<-90);dw=nd.distance_transform_edt(wat|(R.W>-99));inn=(g<8)&(f>0);h=np.where(wat,np.where(inn,-(1.5+13*sm(0,30,dw+4*fbm(X/20,Z/20,seed+12,3))),seabed(-dw,22,16,I)),h);h=np.where((st<-1)&(f>-12),np.minimum(h,-1-np.minimum(-st*1.1,9)),h)
    # smugglers' way: a flooded tunnel through the thinnest part of the ring
    bst=None
    for a in np.linspace(.75,5.5,60):
        dvv=np.array(Fr.w(np.cos(a),np.sin(a)));o=np.array(Fr.w(iu,iv));qs=np.arange(50,250);H_=np.array([h[cell(I,*(o+dvv*t))] for t in qs]);w=np.nonzero(H_>0)[0]
        if len(w):
            w0,w1=qs[w[0]],qs[w[-1]]
            hm=np.array([H_[i] for i in range(len(qs)) if w0+14<qs[i]<w1-14]);cost=(w1-w0)+12*(np.sum(hm<11) if len(hm) else 60)
            if w1<236 and (bst is None or cost<bst[0]):bst=(cost,o+dvv*(w0-6),o+dvv*(w1+6))
    P0,P1=bst[1],bst[2];uu=(P1-P0)/np.hypot(*(P1-P0));al=(X-P0[0])*uu[0]+(Z-P0[1])*uu[1];ac=np.abs(-(X-P0[0])*uu[1]+(Z-P0[1])*uu[0]);Lt=np.hypot(*(P1-P0));h=np.where((h>0),np.maximum(h,(14+3*fbm(X/12,Z/12,seed+40,3))*sm(30,13,ac)*sm(8,22,al)*sm(Lt-8,Lt-22,al)),h)
    build(I,h,p['rock'],amp=2.8,R=R,trails=(td,t2),dip=.05,start=(1.2,2.4))
    P0,P1=bst[1],bst[2];uu=(P1-P0)/np.hypot(*(P1-P0));nn=np.array([-uu[1],uu[0]]);T_=np.linspace(0,1,9);I.tube([(*(P0+(P1-P0)*t+nn*7*np.sin(t*9)),) [0:1]+(1.3,)+(*(P0+(P1-P0)*t+nn*7*np.sin(t*9)),)[1:2] for t in T_],[4.5,4,3.6,4,7,4,3.6,4,4.5],None);sc=(P0+P1)/2+nn*7*np.sin(4.5);tidy(I)
    # sectors: four living zones that meet on ridges and rivers
    sec=((an+np.pi)/(2*np.pi)*4+.9*fbm(X/70,Z/70,seed+13,3)+r.uniform(0,4))%4;sec=sec.astype(int);T=np.zeros(X.shape,np.uint8)
    for i,(gs,_,_) in enumerate(p['sec']):T=np.where(sec==i,two(I,*gs,size=26,s=i),T)
    T=np.where(Iq<1.1,two(I,*p['ig'],size=10),T).astype(np.uint8);dress(I,T,R=R,trails=(td,t2),snow=30 if p['rock']=='slate' else 58,expo=ex,beach='sand' if p['rock']!='slate' else 'gravel',ledge='moss');lay_water(I,R);I.flood()
    I.ball(sc[0],-3,sc[1],4.5,'gravel',4.4);chest(I,sc[0],1,sc[1])
    clear(I,*vp,24);clear(I,*c0,13);clear(I,*ctr,11);br='quartz' if p['rock']=='chalk' else 'brick_deep' if p['rock']=='slate' else 'brick'
    for i,(a,b) in enumerate(gp):
        c=Fr.w(a,b);bz=max(((I.at(c[0]+x,c[1]+z),c[0]+x,c[1]+z) for x in range(-12,13,2) for z in range(-12,13,2)));tower(I,bz[1],bz[2],4.2,20,br,'lantern',0 if i else .16);clear(I,bz[1],bz[2],9);gp[i]=bz[1:]
    y=int(np.median([I.at(ctr[0]+x,ctr[1]+z) for x in(-7,0,7) for z in(-7,0,7)]));cx,cz=ctr;I.box(cx-9,y-5,cz-9,cx+9,y-1,cz+9,br);I.box(cx-9,y,cz-9,cx+9,y+14,cz+9,'air');I.v[I.v==m('air')]=0;I.box(cx-7,y,cz-7,cx+7,y,cz+7,br)
    for a in range(-6,7,4):
        for b in range(-6,7,4):
            if abs(a)==6 or abs(b)==6:I.box(cx+a,y+1,cz+b,cx+a,y+6,cz+b,br)
    for q_ in range(4):I.box(cx-8+q_*2,y+7+q_,cz-8+q_*2,cx+8-q_*2,y+7+q_,cz+8-q_*2,'verdigris' if q_%2==0 else br)
    I.box(cx,y+11,cz,cx,y+13,cz,'gold');I.box(cx-1,y+1,cz-1,cx+1,y+2,cz+1,br);I.put(cx,y+3,cz,'soul_fire')
    e=pier(I,*c0,*piers,18,4);I.raft(e[0]+piers[0]*8,e[1]+piers[1]*8);tn=np.array([-hv[1],hv[0]])
    for t_ in(-16,-5,16):
        a=c0+tn*t_+hv*5
        if 1<I.at(*a)<9:hut(I,*a,7,9,p['roof'],turn=bool(r.integers(2)))
    di=np.array(Fr.w(1,0));e2=pier(I,*(np.array(ctr)+di*ir*.7),*di,9);s0=Fr.w(175,np.interp(175,[a[0] for a in pts],[a[1] for a in pts]),.35);I.raft(*s0);cairn(I,*tv)
    nz_=lambda s_,a,b:sm(a,b,fbm(X/30,Z/30,seed+s_,3))
    for i,(_,ks,dn) in enumerate(p['sec']):woods(I,ks,dn,(sec==i)*(Iq>1.1)*(nz_(20+i,-.25,.12) if dn>.02 else 1),gap=4 if dn<.02 else 3,max_h=62,edge=20,slope=1.1)
    woods(I,p['isle'],.03,Iq<1.05,gap=3,min_h=2,size=(.7,1.));woods(I,'bush',.006,gap=1,slope=1.3);I.scatter('flowers',.02,where=nz_(33,.12,.3),max_slope=1,on=['grass','grass_lush','grass_cherry','grass_dry','grass_cold']);reef(I,.010,p['rock']!='slate');I.scatter('kelp',.05,where=(g<0)*nz_(35,.1,.3),under=True,height=(2,6))
    I.label(*s0,'The one strait',y=1);I.label(*gp[0],'Gate towers');I.label(*e,'Landing: inner harbour');I.label(*ctr,'Payoff: temple isle');I.label(*tv,'Summit road over the back hills');I.label(*vp,'Open flat for villages');I.label(*sc,"Secret: smugglers' tunnel",y=3)
    view(I,Fr.yaw(r.uniform(-22,22)),36,p['light'],.95);return I
def dragon_mountains(seed=1,n=510):
    I=Isle(n,22+128,seed,sea=22);r=I.r;Fr=Frame(I);U,V,X,Z=Fr.U,Fr.V,I.X,I.Z
    p=pick(I,dict(frost=dict(rock='slate',g=('grass_cold','podzol'),low=('grass_dark','grass_cold'),t=['pine'],lt=['pine','birch'],snow=50,light='cold',glow='soul_fire'),gold=dict(rock='grey',g=('grass_dry','grass_cold'),low=('grass','grass_dry'),t=['pine','gold'],lt=['autumn','gold','oak'],snow=62,light='sunset',glow='lantern'),jade=dict(rock='basalt',g=('grass_dark','moss'),low=('grass_lush','moss'),t=['pine','oak'],lt=['jungle','oak'],snow=70,light='day',glow='lantern')),'dragon')
    wx,wz=15*fbm(X/55,Z/55,seed+1,3),15*fbm(X/55,Z/55,seed+2,3);Fr.warp=(wx,wz,1.);A,B=U+wx,V+wz;f,_=outline(I,A,B,208,seed,.20,int(r.integers(2,4)),r.uniform(1.0,1.2));f=np.minimum(f,n/2-15-np.maximum(np.abs(X),np.abs(Z)));c0=(-r.uniform(18,38),r.uniform(-14,14));Rc=r.uniform(52,60);gl=[(c0[0]+6,c0[1]),(c0[0]+Rc,c0[1]+r.uniform(-8,8)),(c0[0]+Rc+48,c0[1]+r.choice([-1,1])*r.uniform(18,32)),(150,r.uniform(-20,20)),(205,r.uniform(-14,14))];dg,sg_=seg(A,B,gl);gw=(17-5*sg_+3*fbm(X/20,Z/20,seed+3,2))
    f=np.where((sg_>.80),np.minimum(f,-(210-A)*0+f),f);bay=np.hypot(A-222,B-gl[-1][1])-46;f=smin(f,bay,8);land=f>0;lab,_n=nd.label(land);sz=np.bincount(lab.ravel());sz[0]=0;land=(lab>0)&(sz[lab]>80);d=gau(sdist(land),1.4)
    x,z=A-c0[0],B-c0[1];rad=np.hypot(x,z);th=np.arctan2(z,x);k=int(r.integers(6,9));ha=np.sort((np.arange(k)+r.uniform(.22,.78,k))/k*(2*np.pi-1.5)+.75);HH=r.uniform(86,106,k);lead=int(r.integers(1,k-1));HH[lead]=119;floor_=r.uniform(50,56)
    # spurs radiate from every horn down to the coast, with valleys between them
    spur=np.zeros(X.shape);horn=np.full(X.shape,-99.);lx=np.zeros(X.shape);lz=np.zeros(X.shape)
    for i in range(k):
        a=ha[i];b=a+r.uniform(-.35,.35);ln=r.uniform(95,140);pt=[(c0[0]+np.cos(a)*Rc,c0[1]+np.sin(a)*Rc),(c0[0]+np.cos((a+b)/2)*(Rc+ln*.45),c0[1]+np.sin((a+b)/2)*(Rc+ln*.45)),(c0[0]+np.cos(b)*(Rc+ln),c0[1]+np.sin(b)*(Rc+ln))];e,s=seg(A,B,pt);spur=np.maximum(spur,(HH[i]*.90*(1-s)**1.25+7*(1-s))*np.clip(1-e/(44-14*s),0,1)**1.05)
        ox,oz=A-pt[0][0],B-pt[0][1];q=np.hypot(ox,oz);el=np.arctan2(oz,ox);hn=HH[i]+5-(2.15+.6*np.cos(3*el+i))*q**.97-2.2*fbm(X/7,Z/7,seed+30+i,2);horn=np.maximum(horn,hn);w=(q<30);dr=Fr.w(-np.cos(a),-np.sin(a));L_=.20 if i!=lead else .26;lx=np.where(w&(hn>58),dr[0]*L_,lx);lz=np.where(w&(hn>58),dr[1]*L_,lz)
    dth=np.min([np.abs((th-a+np.pi)%(2*np.pi)-np.pi) for a in ha],0);rim=(64+22*np.cos(np.clip(dth*k*.55,0,np.pi)))*np.exp(-((rad-Rc)/19.)**2);rim=np.where(rad>Rc,(64+22*np.cos(np.clip(dth*k*.55,0,np.pi)))*np.clip(1-(rad-Rc)/118,0,1)**1.5,rim)
    h=np.where(land,1+8*sm(2,60,d)+6*sm(-.1,.5,fbm(X/45,Z/45,seed+4,3))*sm(6,34,d),0);mt=np.maximum(spur,rim);h=np.where(land,h+mt,0);h=np.where(land&(sg_<.97),np.minimum(h,np.maximum(6,58-64*np.clip((sg_-.18)/.8,0,1))+np.maximum(dg-gw,0)*1.6),h);h=np.where(land,np.maximum(h,1),0)
    h=grow(I,h,1.6*np.clip(mt/90,0,1)**.7,.048,1.7,34,1.7,.4,.9);h=np.where(land,np.maximum(h,mt*.90*(rad>Rc-14)*sm(.05,.35,dg/60)),h);h=np.where(land,np.minimum(h,1+d*.6+np.maximum(d-12,0)**1.4*.7),0)
    # the roost: a flat-floored bowl behind the horns, open where the ice leaves it
    bowl=floor_+np.maximum(rad-(Rc-20)-5*fbm(X/16,Z/16,seed+5,3),0)**1.35*.62;h=np.where((rad<Rc)&land,np.where(h<floor_+4,np.clip(h,floor_,None),np.minimum(h,bowl)),h);h=np.where((rad<Rc-16)&land,floor_+1.6*fbm(X/15,Z/15,seed+6,3)+np.maximum(rad-(Rc-24),0)*.5,h);h=np.where(land&(dg>gw+3),np.maximum(h,horn),h)
    # ice: convex tongue in its trough, stepped at the falls, crevassed, calving into the bay
    gs=np.clip((sg_-.10)/.86,0,1);gy=floor_-1-(floor_-9)*(gs**.85)+1.2*np.sin(gs*38);icem=(dg<gw)&(sg_>.10)&(sg_<.985)&(rad>Rc-26);h=np.where(icem&land,gy+2.6*(1-(dg/gw)**2),h);mor=(dg>=gw)&(dg<gw+7)&(sg_>.12)&land&(rad>Rc-10);h=np.where(mor,np.minimum(np.maximum(h,gy-1),gy+2.5+np.maximum(dg-gw-3,0)*1.5),h);h=calm(np.where(land,np.maximum(h,.8),0));crev=icem&((np.abs(np.sin(gs*95+dg*.10+2*fbm(X/13,Z/13,seed+7,2)))<.17))&(fbm(X/12,Z/12,seed+8,2)>-.15);h=np.where(crev,h-6,h)
    lk=Fr.w(c0[0]-12,c0[1]+r.uniform(-9,9));R=River();h=R.lake(I,h,*lk,r.uniform(12,15),round(floor_)-1,3);ns=[];cand=np.argwhere((h>20)&(h<48)&(d>34)&(dg>45)&(rad>Rc+35));r.shuffle(cand)
    for a in cand[:4000]:
        c=(a[1]-n/2,a[0]-n/2)
        if len(ns)<4 and all(np.hypot(c[0]-q[0],c[1]-q[1])>90 for q in ns):h=R.run(I,h,c,(1.2,2.8),(1,2),.25,3,11);ns.append(c)
    # landing beside the ice front, path up the moraine into the roost; village flat in the foothills
    sd=r.choice([-1,1]);v0=np.array(Fr.w(150,gl[3][1]+sd*52));dv=np.array(Fr.w(.85,-sd*.35));dv=dv/np.hypot(*dv);q0=np.array(shore(I,h,*v0,*dv))-dv*9;h=pad(I,h,*q0,12,2.7,9);way=[(gl[2][0]+30,gl[2][1]+sd*27),(gl[1][0]+16,gl[1][1]+sd*25)];ent=Fr.w(c0[0]+Rc-24,c0[1]+sd*19);fm=(rad<Rc-9)&(h<floor_+4)&(R.D>3)&~icem&land;fd=nd.distance_transform_edt(fm)-.02*rad;j_=np.unravel_index(np.argmax(fd),fd.shape);nest=(j_[1]-n/2+.5,j_[0]-n/2+.5);h2,_,td=trail(I,h,[q0,Fr.w(*way[0]),Fr.w(*way[1]),ent,nest],3,2.6,11,.8,np.where(icem,8.,0)+np.where(R.D<2,30.,0));h=np.where(R.D>1,h2,h)
    cand=np.argwhere((d>30)&(h<20)&(R.D>30)&(dg>50));vp=cand[r.integers(len(cand))] if len(cand) else np.array([n//2,n//2+140]);vp=(vp[1]-n/2,vp[0]-n/2);h=np.where(R.D>7,pad(I,h,*vp,24,float(np.clip(gau(h,6)[cell(I,*vp)],5,14)),12),h)
    wat=(h<=0)&(R.W<-90);dw=nd.distance_transform_edt(wat);h=np.where(wat,seabed(-dw,20,14,I),h);build(I,h,p['rock'],amp=3.2,lean=(gau(lx,2),gau(lz,2)),R=R,trails=(td,np.where(icem,0,99)),dip=.09,start=(1.3,2.5))
    # secret: a tunnel from the outer face through the rim to a hoard chamber behind the lead horn
    a=ha[lead]+.5*np.pi/k;ps=[Fr.w(c0[0]+np.cos(a+q*.05)*(Rc+o),c0[1]+np.sin(a+q*.05)*(Rc+o)) for q,o in enumerate((-22,-8,4,18,34,52))];I.tube([(c[0],y,c[1]) for c,y in zip(ps,(floor_+2,floor_+3,floor_+3,floor_+1,floor_-6,floor_-14))],[3,3,8,3,2.6,3],None);sc=ps[2];tidy(I)
    low=h+6*fbm(X/20,Z/20,seed+9,3)<26;T=np.where(low,two(I,*p['low'],s=1),two(I,*p['g'],size=22));T=np.where((rad<Rc-14),np.where(fbm(X/12,Z/12,seed+10,3)>.05,m('snow'),two(I,*p['g'],size=9)),T).astype(np.uint8);dress(I,T,R=R,trails=(td,),snow=p['snow'],beach='gravel',cliff=1.3,ledge='snow' if p['rock']=='slate' else 'moss')
    f_=I._f;zz,xx=np.nonzero(icem&land&(I._f>I.sea-3));c_=crev[zz,xx];n_=fbm(X/9,Z/9,seed+11,2)[zz,xx]
    for q in range(9):
        y=f_[zz,xx]-q;I.v[zz,xx,y]=np.where(c_,m('blue_ice'),np.where(q==0,np.where(n_>-.05,m('snow'),m('packed_ice')),np.where(q<4,m('packed_ice'),m('blue_ice'))))
    lay_water(I,R)
    for _ in range(int(r.integers(9,15))):
        c=Fr.w(r.uniform(196,236),gl[-1][1]+r.uniform(-34,34));q=r.uniform(1.5,5)
        if h[cell(I,*c)]<-3:I.ball(c[0],r.uniform(-1,.5),c[1],q,'packed_ice',q*r.uniform(.6,1.1));I.ball(c[0]+1,q*.45,c[1],q*.7,'snow',q*.35)
    # nests, bones, perches, hoard
    clear(I,*vp,20);clear(I,*q0,10);occ=[]
    fd=np.where((td>4)|(np.hypot(X-nest[0],Z-nest[1])<8),fd,0)
    for i in range(3):
        c=nest
        if i:
            fd=np.where(np.hypot(X-occ[-1][0],Z-occ[-1][1])<15,0,fd);j_=np.unravel_index(np.argmax(fd),fd.shape);c=(j_[1]-n/2+.5,j_[0]-n/2+.5)
            if fd[j_]<4:break
        y=I.at(*c);R_=6 if i==0 else 4.2;I.cyl(c[0],y-1,y+1,c[1],R_,'log_dark',R_+1.4);I.ball(c[0],y+2.6,c[1],R_-.8,None,2.4);[I.ball(c[0]+np.cos(q)*1.9,y+1.6,c[1]+np.sin(q)*1.9,1.35,'bone' if i else 'obsidian',1.8) for q in((0,2.1,4.2) if i==0 else (0,3))];occ.append(c)
    b0=np.array(Fr.w(c0[0]+Rc-30,c0[1]-sd*20));bd=np.array(Fr.w(.75,sd*.4))
    for i in range(9):
        c=b0+bd*(i*2.6-10);y=I.at(*c);I.ball(c[0],y+.6,c[1],1.3,'bone',1.)
        if 1<i<8:
            for s_ in(-1,1):
                nn=np.array([-bd[1],bd[0]])*s_;I.tube([(c[0],y+1,c[1]),(*(c+nn*3.4),)[0:1]+(y+4,)+(*(c+nn*3.4),)[1:2],(*(c+nn*2.2),)[0:1]+(y+7,)+(*(c+nn*2.2),)[1:2]],.6,'bone')
    c=b0+bd*15;I.ball(c[0],I.at(*c)+1.2,c[1],2.6,'bone',1.9);I.ball(sc[0],floor_-2.5,sc[1],5,'gold',2.4);chest(I,sc[0],int(floor_),sc[1])
    e=pier(I,*q0,*dv,16,4);I.raft(e[0]+dv[0]*8,e[1]+dv[1]*8);hut(I,*(q0-dv*4),7,9,'planks_dark','log_dark');wp=Fr.w(*way[0]);cairn(I,*wp);tower(I,*ent,2.6,6,'brick_deep',p['glow'],.1)
    nz_=lambda s_,a,b:sm(a,b,fbm(X/30,Z/30,seed+s_,3));fr_=(dg>gw+4)*(rad>Rc+8);woods(I,p['lt'],.045,low*fr_*nz_(20,-.35,.05),gap=4,min_h=3,slope=1.1);woods(I,p['t'],.045,(~low)*fr_*nz_(21,-.3,.1),gap=3,max_h=p['snow']+6,edge=24,slope=1.3);woods(I,'bush',.005,fr_,gap=1,slope=1.3,max_h=40);reef(I,.008,False);boulders(I,30,mor&(h>4),ROCK[p['rock']][0][0],(1.,2.4))
    I.label(*e,'Landing: beside the ice front');I.label(*wp,'Moraine path');I.label(*Fr.w(*gl[2]),'Glacier and crevasses');I.label(*nest,'Payoff: great nest in the roost');I.label(*lk,'Meltwater tarn');I.label(*sc,'Secret: hoard behind the rim',y=floor_);I.label(*vp,'Foothill flat for structures')
    view(I,Fr.yaw(r.uniform(-24,24)),32,p['light'],.95);return I
ISLANDS=[('Shattered Crown',shattered_crown),('Hanging Isles',hanging_isles),('Spiral Arms',spiral_arms),('The Spine',the_spine),('Continent',continent),('Fjordland',fjordland),('Inland Sea',inland_sea),('Dragon Mountains',dragon_mountains)]
HERO={'Shattered Crown':(0,1,3),'Hanging Isles':(1,0,2),'Spiral Arms':(1,2,3),'The Spine':(2,1,3),'Continent':(0,1,2),'Fjordland':(0,1,2),'Inland Sea':(0,1,2),'Dragon Mountains':(0,1,2)}
def size(I):
    f=I.floor();z,x=np.nonzero(f>=I.sea);return f'{I.pal}, {x.max()-x.min()+1} x {z.max()-z.min()+1} blocks, {f.max()-I.sea+1} high'
if __name__=='__main__':
    import time
    H,Pl,S=[],[],[]
    for name,fn in ISLANDS:
        for i,sd in enumerate(HERO[name]):
            t=time.time();I=fn(sd)
            if i==0:H.append(titled(I.shot(1000,660,ss=2,**I.view),name,size(I)));Pl.append(plan(I,700,title=name))
            else:S.append(titled(I.shot(600,444,ss=2,**{**I.view,'zoom':I.view['zoom']*.93}).crop((0,0,600,400)),name,f'seed {sd}: {size(I)}'))
            print(name,sd,'%.0fs'%(time.time()-t),flush=True)
    grid(H,3,'large_hero.png');grid(Pl,3,'large_plans.png');grid(S,4,'large_seeds.png')
