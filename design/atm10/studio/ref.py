# Worked example: "The Hollow Tooth", a leaning sea-carved horn with an arch, cave and waterfall
from kit import *
def hollow_tooth(seed=1,n=150):
    I=Isle(n,110,seed,sea=18);X,Z=I.X,I.Z;r=I.r;R=n*.40
    wx,wz=8*fbm(X/22,Z/22,seed+1),8*fbm(X/22,Z/22,seed+2);q=np.hypot(X+wx,(Z+wz)*1.15)/R
    I.ground(np.where(q<1,2+7*np.clip(1-q,0,1)**.8*2+2*fbm(X/18,Z/18,seed),-16*sm(1,1.45,q)+1))
    N=I.noise3(16,9,16,3,5);lean=r.uniform(.22,.4)
    I.sdf(lambda x,y,z:0*x+np.hypot(x+16-lean*np.maximum(y,0)-3*np.sin(y/9),z*1.05)-(23-.27*y+4.5*np.sin(np.arctan2(z,x)*3+y/7)),'stone',-60,60,-18,74,-45,45)
    I.sdf(lambda x,y,z:np.hypot(x-6,(y-13)*.8)-11-2*np.sin(z/6),None,-40,40,3,40,-60,60) # the arch
    I.v[(N>.33)&(I.v==m('stone'))&(I.Y>I.sea+3)]=0
    I.strata(['stone','stone','andesite','stone','tuff'],3,6);S=('stone','andesite','tuff')
    I.skin('grass_lush',on=S,beach='sand',bed='sand');I.flood()
    I.forest(['jungle','palm'],.02,max_h=18);I.forest('bush',.03,max_h=80);I.scatter(['coral_pink','coral_yellow','coral_blue','kelp'],.05,under=True,height=(1,4));I.waterfall(4,14,44,0,1,3,None,1)
    I.dock(-46,10,-1,0,14);I.raft(-66,4);I.label(-46,10,'Landing');I.label(6,0,'Arch');return I
if __name__=='__main__':
    I=hollow_tooth();import time;t=time.time();a=titled(I.shot(1000,700,light='day'),'The Hollow Tooth','example');print(time.time()-t);b=plan(I,700);grid([a,b],2,'ref.png')
