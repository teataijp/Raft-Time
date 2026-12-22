#!/usr/bin/env python3
"""Monte Carlo of a crew's voyage to 12 frames. Assumptions are listed in P; measure real play and change them there."""
import random, statistics as S, sys
AT=(3000,5000,10000,20000)
def ch(v,d):
    if d<=AT[0]: return v[0]
    for i in range(1,4):
        if d<=AT[i]: return v[i-1]+(v[i]-v[i-1])*(d-AT[i-1])/(AT[i]-AT[i-1])
    return v[3]
BRIEF=dict(barrel=(.01,.1,.5,1),chest=(.05,.5,2,4),wreck=(.5,5,15,20),island=(2,15,25,30))
P=dict(speed=8.5,          # blocks/s under sail, mostly two sails after the start
 setup=10*60,              # gathering and first ship before leaving the 3,000 block zone in earnest
 island_every=2915,        # blocks between islands sighted within 180 blocks (960 block spacing)
 island_visit=.7, island_time=95,   # share of sighted islands landed on, seconds per landing with the crew split up
 wreck_every=980, wreck_seen=.6, wreck_time=55, side_wreck=.35,  # hulls close to the route, share noticed, dive time, extra wreck found while stopped
 cargo_per_min=.48, chest_share=.15, derelict_every=9*60, derelict_time=60, turn_back=1.12)
def run(T,r,need=12):
    t=P['setup'];d=0;f=0;isl=P['island_every']*r.random();wr=P['wreck_every']*r.random();der=t+r.expovariate(1/P['derelict_every']);n=dict(island=0,wreck=0,cargo=0)
    def roll(k):
        nonlocal f
        if r.random()*100<ch(T[k],d): f+=1
    def wait(s):
        nonlocal t; t+=s
        k=P['cargo_per_min']*s/60; k=int(k)+(r.random()<k%1)
        for _ in range(k): n['cargo']+=1; roll('chest' if r.random()<P['chest_share'] else 'barrel')
    while f<need and t<6*3600:
        d+=P['speed']*10/P['turn_back']; wait(10); isl-=P['speed']*10; wr-=P['speed']*10
        if isl<=0:
            isl=r.gauss(P['island_every'],P['island_every']*.35)
            if r.random()<P['island_visit']: wait(P['island_time']*r.uniform(.6,1.5)); n['island']+=1; roll('island')
        if wr<=0:
            wr=r.expovariate(1/P['wreck_every'])
            if r.random()<P['wreck_seen']: wait(P['wreck_time']*r.uniform(.6,1.6)); n['wreck']+=1; roll('wreck')
        if t>der: der=t+r.expovariate(1/P['derelict_every']); wait(P['derelict_time']); n['wreck']+=1; roll('wreck')
    return t/60,d,n
def show(name,T,N=4000):
    r=random.Random(1); x=[run(T,r) for _ in range(N)]; t=sorted(a[0] for a in x); d=sorted(a[1] for a in x)
    print(f"{name:34s} to 12 frames: median {t[N//2]:.0f} min, fast 10% {t[N//10]:.0f}, slow 10% {t[9*N//10]:.0f} | distance {d[N//2]:.0f} | islands {S.mean(a[2]['island'] for a in x):.0f} wrecks {S.mean(a[2]['wreck'] for a in x):.0f}")
if __name__=='__main__':
    show('Brief odds',BRIEF)
    for n,T in {'islands 35/50/60':dict(BRIEF,wreck=(.5,12,28,35),island=(2,35,50,60)),'islands 45/60/65':dict(BRIEF,wreck=(.5,15,35,40),island=(2,45,60,65)),'steeper outer':dict(barrel=(.01,.2,1,2),chest=(.05,1,4,8),wreck=(.5,15,35,45),island=(2,40,60,70)) }.items(): show(n,T)
