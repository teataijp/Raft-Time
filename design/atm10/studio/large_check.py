"sanity checks: sailing room for a 7x5 raft with a 9 high mast, flat ground, stray blocks"
import sys,numpy as np,large as L
from kit import *
from scipy import ndimage as nd
tgt={'Shattered Crown':'Landing','Hanging Isles':'Sail-through','Spiral Arms':'Landing','The Spine':'Landing','Continent':'Landing','Fjordland':'Landing','Inland Sea':'Landing','Dragon Mountains':'Landing'}
for name,f in L.ISLANDS:
    if len(sys.argv)>2 and sys.argv[2] not in name:continue
    for s in map(int,sys.argv[1].split(',')):
        I=f(s);v=I.v;K=KIND[v];w=(v[:,:,I.sea-2:I.sea]==m('water')).all(2)&(v[:,:,I.sea:I.sea+9]==0).all(2);r=nd.distance_transform_edt(np.pad(w,1,constant_values=True))[1:-1,1:-1]>3.5;lab,_=nd.label(r);x,z=[(a[0],a[2]) for a in I.labels if a[3].startswith(tgt[name])][0];i,j=int(z+I.nz/2),int(x+I.nx/2);S=lab[max(i-16,0):i+17,max(j-16,0):j+17];ok=(S==lab[0,0]).any()
        g=I.floor();t=I._f.astype(int);land=t>=I.sea;spread=nd.maximum_filter(t,25)-nd.minimum_filter(t,25);sl=nd.maximum_filter(g,3)-nd.minimum_filter(g,3)
        sol=(K==1)|(K==3)|(K==4);la,n=nd.label(sol,np.ones((3,3,3)));bc=np.bincount(la.ravel());stray=int(bc[1:].size-1)
        wet=int(((K[:,:,1:]==1)&np.isin(v[:,:,1:],[m(a) for a in('log','log_dark','log_pale','log_cherry')])&(v[:,:,:-1]==m('water')))[:,:,I.sea:].sum())
        print(f'{name:17s} s{s} {I.pal:10s} top {g.max()-I.sea+1:3d} raft reaches: {ok}  25x25 spots within 4 blocks of level: {int((land&(spread<=4)).sum()):5d}  loose clumps {stray} (sizes {sorted(bc[1:])[:-1][-4:]}) logs over water {wet} land {int(land.sum())}',flush=True)
