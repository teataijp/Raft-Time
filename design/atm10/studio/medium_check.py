"walk and sail tests: can a player walk or swim (1 block steps) between the labels, can a 7x5 raft with a 9 tall mast sail in"
import medium as M,numpy as np,sys
from kit import *
from scipy.sparse import coo_matrix;from scipy.sparse.csgraph import connected_components;from scipy import ndimage as nd
for name,fn,b,sib in M.ALL:
    if len(sys.argv)>1 and sys.argv[1] not in name:continue
    for sd in (1,2,3,4):
        I=fn(sd);K=KIND[I.v];sol=(K==1);base_=sol|(I.v==m('water'));op=~np.isin(K,(1,3))&(I.v!=m('water'))
        st=np.zeros_like(sol);st[:,:,1:-1]=base_[:,:,:-2]&op[:,:,1:-1]&op[:,:,2:];idx=np.full(st.shape,-1,np.int32);n=st.sum();idx[st]=np.arange(n);A=[]
        for ax in(0,1):
            for dy in(-1,0,1):
                a=idx[:-1] if ax==0 else idx[:,:-1];c=idx[1:] if ax==0 else idx[:,1:]
                a=a[...,max(0,-dy):I.ny-max(0,dy)];c=c[...,max(0,dy):I.ny-max(0,-dy)];k=(a>=0)&(c>=0);A.append(np.stack([a[k],c[k]]))
        A=np.concatenate(A,1);_,L=connected_components(coo_matrix((np.ones(A.shape[1],bool),A),shape=(n,n)),False);P=np.argwhere(st)
        def comps(x,z,y,r=5):
            q=(abs(P[:,1]-I.nx/2-x)<r)&(abs(P[:,0]-I.nz/2-z)<r)&(abs(P[:,2]-I.sea-y)<6);return np.unique(L[q])
        base=comps(I.labels[0][0],I.labels[0][2],I.labels[0][1]);big=base[np.argmax([(L==c).sum() for c in base[:30]])] if len(base) else -1
        out=[]
        for x,y,z,t in I.labels[1:]: out.append(t.split(':')[-1].strip()[:16]+('+' if big in comps(x,z,y) else '-'))
        w=(I.v[:,:,I.sea-1]==m('water'))&np.all(op[:,:,I.sea:I.sea+9],2)&(I.v[:,:,I.sea-2]==m('water'));e=nd.binary_erosion(w,np.ones((7,7)),border_value=1);l,_=nd.label(e);o=l==l[2,2];o=nd.binary_dilation(o,np.ones((7,7)))
        def sail(x,z,r=3): i,j=int(z+I.nz/2),int(x+I.nx/2);return bool(o[max(0,i-r):i+r+1,max(0,j-r):j+r+1].any())
        flat=[];f=I.floor();rng=nd.maximum_filter(f,25)-nd.minimum_filter(f,25);print(name,sd,'land h',f.max()-I.sea+1,'| walk',out,'| sail',[t.split(':')[-1].strip()[:14] for x,y,z,t in I.labels if sail(x,z,12)],'| flattest 25x25 range',int(rng[(f>=I.sea+1)].min()),flush=True)
