import numpy as np
from PIL import Image,ImageDraw,ImageFont
F=lambda s,b=1:ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans%s.ttf'%('-Bold' if b else ''),s)
def run(l,w,v0,thrust,hold,cut=None,T=40,cable=14,side=1,drop=1.0,reach=9,ahead=5,rud=0):
    m=l*w*1.;I=m*(l*l+w*w)/12*1.6;kf=.030*w*w**.35;ks=.62*l;dt=.01;x=np.zeros(2);v=np.array([v0,0.]);a=0.;om=0.;anc=None;released=False;P=[];A=[];info=dict(drag=0,peak=0)
    sail=thrust*(kf*v0*v0+.03*m*v0*.2)
    for i in range(int(T/dt)):
        t=i*dt;f=np.array([np.cos(a),np.sin(a)]);s=np.array([-f[1],f[0]]);u,q=v@f,v@s
        Fo=f*(-kf*u*abs(u)-.03*m*u*.2+(sail))+s*(-ks*q*abs(q)-.35*ks*q);to=-.10*ks*l*l/12*om*(1+2*abs(om)*l/2)-.10*ks*l*u*q*1.0-(I*1.6*om+I*1.0*(a-side*np.pi) if released else 0)
        b=f*(l/2-1)+s*side*(w/2);W=x+b
        if anc is None and t>=drop: anc=W+s*side*reach+f*ahead
        released=released or (cut is not None and a*side>=np.radians(cut))
        if not released and anc is not None and (cut is None or a*side<np.radians(cut)):
            r=anc-W;d=np.hypot(*r)
            if d>cable:
                n=r/d;vb=v+om*np.array([-b[1],b[0]]);Tn=max(0,m*1.6*(d-cable)-m*.9*(vb@n));info['peak']=max(info['peak'],Tn)
                if Tn>hold: anc=anc-n*min((Tn-hold)/m*.02,1)*dt*6; info['drag']+=min((Tn-hold)/m*.02,1)*dt*6; Tn=hold
                Fo=Fo+n*Tn;to+=b[0]*n[1]*Tn-b[1]*n[0]*Tn
        v=v+Fo/m*dt;om+=to/I*dt;x=x+v*dt;a+=om*dt
        if i%10==0:P.append((t,*x,a,np.hypot(*v),om));A.append(None if anc is None else (anc.copy(),not released))
    return np.array(P),A,info
def draw(P,A,l,w,title,sub,sc,W=560,H=470,ox=60,oy=None,every=20):
    im=Image.new('RGB',(W,H),(22,66,104));d=ImageDraw.Draw(im);oy=oy or H*.45;q=lambda p:(ox+p[0]*sc,oy+p[1]*sc)
    d.line([q(p[1:3]) for p in P],fill=(150,205,225),width=2)
    an=[a for a in A if a]
    if an: d.line([q(an[0][0]),q(an[-1][0])],fill=(240,190,80),width=3)
    for i in range(0,len(P),every):
        t,x,y,a,_,_=P[i];k=i/len(P);c,s=np.cos(a),np.sin(a);poly=[(x+c*i1-s*j1,y+s*i1+c*j1) for i1,j1 in((-l/2,-w/2),(l/2-w*.35,-w/2),(l/2,0),(l/2-w*.35,w/2),(-l/2,w/2))]
        if A[i] and A[i][1] and i%(every*2)==0: b=(x+c*(l/2-1)-s*w/2,y+s*(l/2-1)+c*w/2);d.line([q(b),q(A[i][0])],fill=(232,222,190),width=1)
        d.polygon([q(p) for p in poly],fill=(int(110+90*k),int(76+60*k),int(46+30*k)),outline=(245,235,210))
    if an: X=q(an[-1][0]);d.ellipse((X[0]-6,X[1]-6,X[0]+6,X[1]+6),fill=(240,190,80))
    d.rectangle((0,0,W,54),fill=(12,20,30));d.text((10,6),title,font=F(18),fill='white');d.text((10,31),sub,font=F(14,0),fill=(200,215,225));return im
R=[]
def go(tag,l,w,*a,**k):
    P,A,i=run(l,w,*a,**k);T=[r is not None and r[1] for r in A];print(tag,'speed',P[::20,4].round(1),'heading',np.degrees(P[::20,3]).round(),'drag %.0f'%i['drag'],'max accel %.1f'%(i['peak']/(l*w)));return P,A
P,A=go('halt',9,5,2.2,0,1e9,T=26,reach=1.5,ahead=1,cable=9);R.append(draw(P,A,9,5,'1. Sails furled, slow: eases to a halt','The cable tightens and holds the ship',9,oy=230,every=25))
P,A=go('swing',14,7,6,1,1e9,T=17);R.append(draw(P,A,14,7,'2. Sails open, fast: swings around','Momentum carries the ship round the anchor',7.2,ox=50,oy=150,every=13))
P,A=go('sling',14,7,6,1,1e9,T=27,cut=140);R.append(draw(P,A,14,7,'3. Raise it mid-swing: whip turn','Let go, steer straight, and sail back the other way',6.6,ox=95,oy=150,every=15))
P,A=go('drag',26,11,6,1,26*11*.75,T=17);R.append(draw(P,A,26,11,'4. Too heavy: the anchor drags','It bends the course and plows the seabed',4.6,ox=60,oy=170,every=17))
S=Image.new('RGB',(560*4+24,470),(12,20,30));[S.paste(x,(k*568,0)) for k,x in enumerate(R)];S.save('anchor.png')
