from small import *
Is.raft=lambda *a,**k:None
def walk(I,s,goal,r=5):
    K=KIND[I.v];sol=(K==1)|(K==3);op=~sol;st=np.zeros(sol.shape,bool);st[:,:,1:-1]=sol[:,:,:-2]&op[:,:,1:-1]&op[:,:,2:];wt=K==2;st[:,:,1:]&=~wt[:,:,1:]
    X,Z=I.X[...,None],I.Z[...,None];Y=I.Y-I.sea;a=st&(np.hypot(X-s[0],Z-s[1])<6)&(Y<9);seen=a.copy()
    for _ in range(900):
        n=np.zeros_like(a);b=np.zeros_like(a)
        for dy in(1,0,-1,-2):b|=np.roll(a,dy,2)
        n[1:]|=b[:-1];n[:-1]|=b[1:];n[:,1:]|=b[:,:-1];n[:,:-1]|=b[:,1:];a=n&st&~seen
        if not a.any():break
        seen|=a
    g=np.hypot(X-goal[0],Z-goal[1])<r;return int((np.where(seen&g,Y,99)).min()),int((np.where(seen&g,Y,-99)).max()),int((np.where(st&g,Y,-99)).max())
def sail(I,s,goal,wid=5,air=4):
    K=KIND[I.v];bad=~np.isin(K[:,:,I.sea-2:I.sea],(2,4)).all(2)|((K[:,:,I.sea:I.sea+air]==1)|(K[:,:,I.sea:I.sea+air]==3)).any(2);ok=~nd.binary_dilation(bad,np.ones((wid,wid)));L,_=nd.label(ok)
    c=lambda p:set(np.unique(L[np.hypot(I.X-p[0],I.Z-p[1])<7]))-{0}
    return bool(c(s)&c(goal))
if __name__=='__main__':
    for sd in(1,2,3,4,5,6):
        P2=lambda I,k:next((l[0],l[2]) for l in I.labels if k in l[3])
        I=sea_stacks(sd);print(sd,'stacks stair reach/top',walk(I,P2(I,'Landing'),P2(I,'High')),'cross bridge',walk(I,P2(I,'Landing'),P2(I,'Rope'),4),'cave by raft3',walk(I,P2(I,'crystal'),P2(I,'High'),4),'arch',sail(I,I.w(0,72),P2(I,'arch'),5))
        I=mangrove_maze(sd);print('  maze to pool',sail(I,I.w(0,107),P2(I,'Mother')),'back out',sail(I,P2(I,'Mother'),I.w(0,-107)),end='')
        I=coral_atoll(sd);print('  atoll pass',sail(I,(P2(I,'Landing')[0]*1.35,P2(I,'Landing')[1]*1.35),P2(I,'Blue')),'flat',check(I)[0],end='')
        I=tidelands(sd);print('  tide',sail(I,P2(I,'Landing'),I.w(0,82)),check(I)[0]);
        I=crescent_bay(sd);b=P2(I,'beach');print('  bay lookout',walk(I,b,P2(I,'lookout')),'cave',walk(I,b,tuple(I.cave[0]+I.cave[1]*16),4),'raft out',sail(I,P2(I,'raft'),I.w(0,100)),check(I)[0],end='')
        I=glacier_shards(sd);print('  glacier tunnel walk',walk(I,P2(I,'tunnel'),P2(I,'chamber'),3),check(I)[0])
