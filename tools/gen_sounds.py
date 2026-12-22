#!/usr/bin/env python3
"""Synthesises every Endless Ocean sound from scratch. Needs numpy, scipy and ffmpeg with libvorbis."""
import numpy as np, os, subprocess, tempfile
from scipy.signal import butter, sosfilt
from scipy.io import wavfile
SR=44100; OUT='src/main/resources/assets/endlessocean/sounds/'; r=np.random.default_rng(7); os.makedirs(OUT,exist_ok=True)
t=lambda d:np.arange(int(SR*d))/SR
def bp(x,a,b): return sosfilt(butter(2,[a,b],'band',fs=SR,output='sos'),x)
def lp(x,a): return sosfilt(butter(2,a,'low',fs=SR,output='sos'),x)
n=lambda d:r.normal(0,1,int(SR*d))
def env(d,a,k): x=t(d); return np.minimum(1,x/a)*np.exp(-x*k)
def loop(x,f=1.5):
    k=int(SR*f); w=np.linspace(0,1,k); y=x[:-k].copy(); y[:k]=y[:k]*np.sqrt(w)+x[-k:]*np.sqrt(1-w); return y
def save(name,x,peak=.8):
    x=x/np.max(np.abs(x))*peak; f=tempfile.mktemp('.wav'); wavfile.write(f,SR,(x*32767).astype('int16')); subprocess.run(['ffmpeg','-y','-loglevel','error','-i',f,'-ac','1','-c:a','libvorbis','-q:a','4',OUT+name+'.ogg'],check=True); os.remove(f)
def at(y,x,s): i=int(s*SR); m=min(len(x),len(y)-i); y[i:i+m]+=x[:m]
def swell(d,p,ph=0): return .5+.5*np.sin(2*np.pi*t(d)/p+ph)
d=17.5
save('ocean_ambience',loop(lp(n(d),500)*(.5+.5*swell(d,8))+bp(n(d),700,2200)*.12*swell(d,5.33,1)),.6)
save('waves',loop(bp(n(d),180,1400)*swell(d,4)**3+bp(n(d),1500,6000)*.4*swell(d,4,-.6)**6+lp(n(d),160)*swell(d,8)*.7),.75)
x=lp(n(d),220)*(.6+.4*swell(d,3.2))+bp(n(d),350,900)*.6*swell(d,5.3,1)**2+bp(n(d),2500,9000)*.22
for s in (3,9.5): at(x,lp(n(4),110)*env(4,.05,1.1)*5,s)
save('storm',loop(x),.85)
save('rogue_wave',(lp(n(4),140)*1.6+bp(n(4),200,900)*.5)*np.sin(np.pi*t(4)/4)**1.5)
x=np.zeros(int(SR*1.5))
for s in (0,.16,.3,.52): at(x,bp(n(.5),200,2400)*env(.5,.012,11),s)
save('sail',x)
def clank(f,k=18,d=.35): u=t(d); return sum(np.sin(2*np.pi*f*m*u)*np.exp(-u*k*(1+i*.4)) for i,m in enumerate((1,1.51,2.32,3.77)))
x=np.zeros(int(SR*2.2))
for i in range(17): at(x,clank(620+r.random()*500,26)*(.5+.5*r.random()),i*.115)
save('anchor_chain',x,.6)
save('paddle',bp(n(.7),250,2600)*env(.7,.05,7)+lp(n(.7),300)*env(.7,.03,9),.7)
save('wheel',bp(n(.3),300,1500)*env(.3,.01,16)+clank(240,30,.3)*.3,.5)
save('cannon',lp(n(2.6),170)*env(2.6,.002,2.6)*4+bp(n(2.6),300,3500)*env(2.6,.001,9)*1.6+np.sin(2*np.pi*(38*t(2.6)+30*(1-np.exp(-t(2.6)*9))/9))*env(2.6,.002,4)*3,.98)
save('harpoon',clank(300,15,.7)+bp(n(.7),500,5000)*env(.7,.004,10),.8); save('ballista',np.sin(2*np.pi*92*t(.7))*env(.7,.002,8)+bp(n(.7),900,6000)*env(.7,.002,20)*.6,.8)
x=np.zeros(int(SR*.6)); at(x,clank(420,30),0); at(x,clank(560,24),.17); save('reload',x,.6)
x=np.zeros(int(SR*1.4))
for i in range(12): at(x,bp(n(.25),150,2600)*env(.25,.001,26),r.random()*.35)
save('crash',x+lp(n(1.4),200)*env(1.4,.002,6)*2,.95)
save('hammer',clank(880,24,.4)*.5+bp(n(.4),200,900)*env(.4,.001,32),.75)
save('hook_throw',bp(n(.5),400,2600)*np.sin(np.pi*t(.5)/.5)**2,.55); save('hook_hit',bp(n(.35),180,1200)*env(.35,.001,22)+clank(500,30)*.3,.7)
x=np.zeros(int(SR*.3)); [at(x,bp(n(.05),900,4000)*env(.05,.001,70),i*.07) for i in range(4)]; save('reel',x,.4)
save('net',bp(n(.6),250,1800)*env(.6,.03,8),.6)
# the creature: a low voice of a few soft, unsteady harmonics under a lot of breath. No clipping: driven hard it turns into a square wave buzz
def wander(d,a): x=lp(n(d+1),a)[SR:]; return x/np.std(x)
def voice(d,f0,growl):
    u=t(d); f=f0*(1+.45*np.sin(np.pi*u/d)+.035*wander(d,5)); ph=np.cumsum(f)/SR
    y=sum(np.sin(2*np.pi*ph*k+k*k)/k**1.25*(1+.35*wander(d,3)) for k in range(1,9)); y*=np.maximum(.1,1+growl*wander(d,28))
    a=bp(n(d),90,420)*(1+growl*wander(d,28)); c=bp(n(d),350,1500)
    return (y/np.std(y)+a/np.std(a)*.9+c/np.std(c)*.3)*np.sin(np.pi*u/d)**1.2
y=lp(voice(5.5,58,.45),1800); e=np.zeros(int(SR*7)); at(e,y,0); at(e,lp(y,900)*.35,.42); at(e,lp(y,600)*.2,.9); save('boss_roar',e,.88)
save('boss_warning',lp(voice(2.4,72,.2),1100),.7); save('boss_splash',lp(n(3.2),260)*env(3.2,.02,1.8)*2.2+bp(n(3.2),400,5000)*env(3.2,.05,2.6),.85)
