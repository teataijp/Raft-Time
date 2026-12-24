from nether import *
from kit import KIND
import sys
for f,t,sd,o in SET:
    if len(sys.argv)>1 and f not in sys.argv[1:]: continue
    for q in (1,2,3):
        I=globals()[f](q);v=I.v;air=np.isin(KIND[v],(0,2,4))&(v!=m('lava'));l,n=nd.label(air);out=l[0,0,-1]
        ch=[]
        for z,x,y in np.argwhere(v==m('chest')):
            s=l[max(z-1,0):z+2,max(x-1,0):x+2,y:y+3];ch.append('open' if (s==out).any() else 'SEALED' if s.any() else 'BURIED')
        F=I.floor();h=F-I.sea+1;fl=(h>0)&(nd.maximum_filter(F,3)-nd.minimum_filter(F,3)<=1);d=2*nd.distance_transform_edt(nd.binary_closing(fl,iterations=2)&(h>0)).max()
        ex=''
        if f=='end_temple':
            c=I.sea+45;ex='hall '+('OPEN to outside' if l[I.nz//2+8,I.nx//2+8,c]==out else 'sealed')
            if 'OPEN' in ex:
                a=air[:,:,I.sea+34:I.sea+82].copy();w=nd.label(a)[0];H=w[I.nz//2+8,I.nx//2+8,11];g=np.argwhere((w==H));r_=np.hypot(g[:,0]-I.nz/2,g[:,1]-I.nx/2);e=g[(r_>33)&(r_<37)];ex+=' leaks near (x,z,y) '+str([(int(b-I.nx/2),int(a_-I.nz/2),int(y_+34)) for a_,b,y_ in e[::max(1,len(e)//12)]])
        print(t,q,'chest',ch or 'NONE','flat',round(d),ex,flush=True)
