"""The voices of the pirate Echoes' skills: 50 short sounds. python3 tools/sounds/skill.py [name ...]   (names without skill_: water, bell ...)
Struck things are sums of decaying partials, strings are plucked delay lines, breath and water are shaped noise. No samples, no square waves."""
import sys
from lib import *

def whoosh(r, d, a, b, peak=.4, wide=.5, colour=.5):
    """Air whose pitch slides from a to b Hz and swells once."""
    n = int(SR * d); x = np.arange(n) / n; y = np.zeros(n); fs = np.geomspace(min(a, b) * .7, max(a, b) * 1.4, 14); c = np.exp(np.interp(x, [0, 1], np.log([a, b])))
    for lo, hi in zip(fs[:-1], fs[1:]): y += bp(noise(r, d, colour)[:n], lo, min(hi, 19000), 1) * np.exp(-(np.log(np.sqrt(lo * hi) / c) / wide) ** 2)
    e = np.where(x < peak, sm(x, 0, peak), 1 - sm(x, peak, 1)); return y / (np.std(y) + 1e-9) * e * .3
def modes(d, f, ratios, amps, decay, r=None, bright=1.0):
    """Something struck: each partial rings and dies by itself, the high ones sooner."""
    x = t(d); y = np.zeros(len(x))
    for k, (q, a) in enumerate(zip(ratios, amps)):
        if f * q < 17000: y += a * np.sin(2 * np.pi * f * q * x + (r.uniform(0, 6.28) if r is not None else 0)) * np.exp(-x * decay * (1 + .35 * k * bright))
    return y * np.minimum(1, x / .0015)
BELL = [.5, 1, 1.19, 1.5, 2, 2.51, 2.66, 3.01, 4.16, 5.43]; BELLA = [.55, 1, .5, .3, .7, .25, .3, .2, .15, .1]
GLASS = [1, 2.32, 4.25, 6.63, 9.38]; WOOD = [1, 2.57, 4.9, 7.3]
def bell(d, f, k=1.6): return modes(d, f, BELL, BELLA, k)
def glass(d, f, k=5): return modes(d, f, GLASS, [1, .6, .35, .2, .1], k)
def wood(d, f, k=28): return modes(d, f, WOOD, [1, .5, .25, .12], k)
def pluck(r, d, f, damp=.996, bright=5000):
    """A plucked string: a burst of noise that runs round a delay line and grows duller."""
    n = int(SR * d); p = int(SR / f); b = lp(r.normal(size=p * 3), bright)[-p:]; y = np.zeros(n); y[:p] = b; last = b
    for i in range(p, n, p): cur = damp * .5 * (last + np.roll(last, 1)); m = min(p, n - i); y[i:i + m] = cur[:m]; last = cur
    return y / (np.max(np.abs(y)) + 1e-9)
def blown(d, f, amps, vib=0, rise=.05, r=None, breath=0):
    """A wind instrument: a few harmonics with a soft start; f may slide."""
    x = t(d); f = np.broadcast_to(f, x.shape) * (1 + vib * np.sin(2 * np.pi * 5.2 * x) * sm(x, .15, .5)); ph = 2 * np.pi * np.cumsum(f) / SR; y = sum(a * np.sin(ph * (k + 1)) * np.minimum(1, x / (rise * (1 + .5 * k))) for k, a in enumerate(amps) if np.max(f) * (k + 1) < 16000)
    if breath: y = y + breath * bp(noise(r, d)[:len(x)], 800, 5000) * np.minimum(1, x / rise)
    return y * (1 - sm(x, d * .65, d))
BRASS = [1, .8, .62, .45, .3, .2, .13, .08]; PIPE = [1, .45, .2, .28, .06, .1]; FLUTE = [1, .22, .08, .03]
def voice(d, f, r, vowel=((650, 1), (1080, .5), (2650, .18))):
    """A choir on one note: several singers a hair apart, coloured by the mouth."""
    x = t(d); y = np.zeros(len(x))
    for s in range(5):
        g = f * (1 + r.uniform(-.006, .006)) * (1 + .005 * np.sin(2 * np.pi * r.uniform(4.6, 5.8) * x + r.uniform(0, 6))); ph = 2 * np.pi * np.cumsum(g) / SR
        for k in range(1, 22):
            if f * k > 6000: break
            y += np.sin(ph * k + r.uniform(0, 6)) / k ** .6 * sum(a * np.exp(-((f * k - v) / (v * .16)) ** 2) for v, a in vowel) + (np.sin(ph) * .05 if k == 1 else 0)
    return y / np.max(np.abs(y)) * sm(x, 0, d * .25) * (1 - sm(x, d * .55, d))
def thump(d, f, k=9, drop=1.6): x = t(d); ph = 2 * np.pi * np.cumsum(f * (1 + drop * np.exp(-x * 28))) / SR; return np.sin(ph) * np.exp(-x * k) * np.minimum(1, x / .002)
def crack(r, d, a, b, k): return bp(noise(r, d), a, b) * env(d, .0008, k) * .35
def splash(r, d, big=1.0):
    y = bp(noise(r, d, .8), 180 / big, 5200) * env(d, .012, 4.2 / big) * .4; x = t(d)
    for _ in range(int(26 * big)): f = r.uniform(420, 2300); s = r.uniform(.02, d * .7); q = r.uniform(.02, .06); u = t(q); at(y, np.sin(2 * np.pi * f * (1 + u * r.uniform(2, 7)) * u) * np.sin(np.pi * u / q) ** 2, s, r.uniform(.04, .14) * np.exp(-s * 1.4))
    return y * (1 - sm(x, d * .45, d))
def grains(r, d, n, make, spread=1.0, soft=.5):
    y = np.zeros(int(SR * d))
    for s in np.sort(r.beta(1, 1.6, n)) * d * spread: at(y, make(), s, r.uniform(soft, 1))
    return y
def mix(d, *parts):
    y = np.zeros(int(SR * d))
    for s, g, x in parts: at(y, x, s, g)
    return y
def room(r, y, d=.9, wet=.22, dark=3800): z = space(y, ir(r, d, dark), wet); return z[:len(y) + int(SR * d * .5)]
def flutter(r, d, hz, lo, hi): x = t(d); return bp(noise(r, d), lo, hi) * (.35 + .65 * np.sin(np.pi * np.cumsum(hz * (1 + .3 * wander(r, d, 3))) / SR) ** 8) * .4

S = {}
def s(f): S[f.__name__.strip('_')] = f; return f
@s
def water(r): return mix(1.5, (0, .9, whoosh(r, 1.1, 260, 1500, .45, .7, .9)), (.32, 1, splash(r, 1.15, 1.2)), (.35, .5, thump(.5, 62)))
@s
def glass_(r): return room(r, mix(1.7, (0, .16, blown(1.0, 880, FLUTE, .004, .4)), (.98, 1, whoosh(r, .22, 5200, 1400, .15, .5, 0)), (1.0, .55, glass(.7, 1660)), (1.04, .3, glass(.6, 2490, 7))), .8, .25, 7000)
@s
def shot(r): return room(r, mix(.9, (0, 1, crack(r, .5, 300, 9000, 22)), (0, .9, thump(.4, 78, 14)), (.01, .4, whoosh(r, .5, 2600, 500, .1, .6))), 1.2, .3, 3000)
@s
def lamp(r): return room(r, mix(1.4, (0, .5, wood(.2, 900, 40)), (.06, .5, whoosh(r, .7, 500, 2400, .3, .7)), (.1, .4, blown(1.2, 392, [1, .3, .15, .08], .003, .2)), (.1, .28, blown(1.2, 587, [1, .25, .1], .003, .3))), 1.0, .3)
@s
def blade(r): return mix(.8, (0, .8, whoosh(r, .34, 1400, 5200, .5, .4, 0)), (.2, .22, modes(.6, 2930, [1, 1.51, 2.27, 3.1], [1, .7, .5, .3], 9, r)), (.18, .35, whoosh(r, .3, 6000, 1500, .15, .5, 0)))
@s
def pop(r): return room(r, mix(1.6, *[(k * .35, 1, mix(.4, (0, 1, thump(.3, 130 + 40 * k, 16, 2.5)), (0, .5, crack(r, .25, 700, 8000, 26)), (.02, .3, glass(.35, 1500 + 420 * k, 13)))) for k in range(3)]), .7, .2)
@s
def wheel_turn(r): return room(r, mix(1.5, *[(.02 + k * .085 * (1 + k * .09), .55, wood(.15, 520 + r.uniform(-60, 60), 46)) for k in range(8)], (.1, .16, bp(noise(r, 1.0, 1), 160, 900) * .5 * (1 - sm(t(1.0), .5, 1))), (.62, .55, bell(.85, 523, 5))), .8, .22)
@s
def soup(r): return mix(1.5, (0, .35, whoosh(r, .5, 400, 1100, .5, .6, 1)), (.12, .7, splash(r, .8, .7)), (.3, 1, grains(r, 1.0, 16, lambda: (lambda u, f: np.sin(2 * np.pi * f * (1 + 6 * u) * u) * np.sin(np.pi * u / .07) ** 2)(t(.07), r.uniform(180, 420)), .8) * .5), (.25, .2, bp(noise(r, 1.1), 3500, 9000) * env(1.1, .1, 2.6) * .4))
@s
def crackle(r): return room(r, mix(1.1, (0, 1, crack(r, .35, 900, 12000, 16)), (0, .7, thump(.5, 70, 9)), (.02, .9, grains(r, .8, 60, lambda: crack(r, .02, 1500, 14000, 240), .8)), (.09, .6, crack(r, .3, 1300, 12000, 20)), (.17, .4, crack(r, .3, 1800, 12000, 24))), 1.4, .3, 4500)
@s
def clock(r): return room(r, mix(1.7, *[(.02 + k * (.19 - k * .012), .6, wood(.08, 1900 if k % 2 else 1500, 90)) for k in range(7)], (1.02, .6, bell(.65, 659, 5)), (0, .3, (whoosh(r, 1.0, 600, 3400, .9, .5, .3)))), .9, .22, 6000)
@s
def canvas(r): return mix(1.1, (0, .7, flutter(r, .7, 17, 220, 3800)), (0, .7, whoosh(r, .8, 350, 1500, .5, .6, .7)), (.74, .7, thump(.3, 88, 14)), (.74, .3, crack(r, .2, 300, 3000, 24)))
@s
def paper(r): return mix(1.2, (0, .8, grains(r, 1.1, 34, lambda: bp(noise(r, .06), 1400, 9500) * env(.06, .006, 60) * .5, .95)), (0, .3, flutter(r, 1.0, 13, 900, 6000)), (.1, .16, glass(1.0, 988, 5)))
@s
def punch(r): return mix(.7, (0, .5, whoosh(r, .2, 500, 1700, .8, .5, .6)), (.14, 1, thump(.45, 66, 11, 2)), (.14, .6, crack(r, .16, 200, 3600, 34)), (.145, .25, wood(.2, 260, 24)))
@s
def magnet(r): x = t(.75); return mix(1.3, (0, .4, np.sin(2 * np.pi * np.cumsum(np.interp(x, [0, .7], [55, 170])) / SR) * sm(x, 0, .6) * (1 + .4 * np.sin(2 * np.pi * 23 * x))), (0, .22, np.sin(2 * np.pi * np.cumsum(np.interp(x, [0, .7], [165, 512])) / SR) * sm(x, 0, .7)), (.7, .8, modes(.6, 410, [1, 1.7, 2.6, 3.9, 5.3], [1, .7, .5, .35, .2], 9, r)), (.7, .8, thump(.4, 72, 12)))
@s
def horn(r): return room(r, mix(1.4, (0, .6, blown(1.1, np.interp(t(1.1), [0, .08], [210, 220]), BRASS, .004, .04, r, .04)), (.02, .4, blown(1.08, 330, BRASS, .004, .05)), (.05, .25, blown(1.0, 440, BRASS[:5], .005, .06))), 1.5, .3, 3200)
@s
def jet(r): return mix(1.1, (0, 1, bp(noise(r, .7, .4), 500, 7500) * np.interp(t(.7), [0, .04, .45, .7], [0, 1, .8, 0]) * .34), (0, .4, whoosh(r, .4, 900, 2600, .2, .5)), (.28, .7, splash(r, .8, .9)))
@s
def coral(r): return room(r, mix(1.3, (0, .8, grains(r, .8, 30, lambda: wood(.09, r.uniform(700, 2400), 70), .7) * .7), (0, .5, thump(.6, 54, 6, .4)), (.05, .3, splash(r, .8, .6)), (.45, .22, glass(.8, 1319, 6))), .8, .2)
@s
def broadside(r): return room(r, mix(2.4, *[(.02 + k * .3 + r.uniform(-.03, .03), .9, mix(.8, (0, 1, thump(.7, 52, 7, 2.2)), (0, .6, crack(r, .5, 120, 4200, 11)), (.02, .3, lp(noise(r, .7, 1), 700) * env(.7, .01, 6) * .4))) for k in range(5)]), 1.8, .35, 1800)
@s
def steam(r): return mix(1.1, *[(k * .11, .55, bp(noise(r, .1), 1800, 9000) * env(.1, .008, 34) * .5) for k in range(7)], *[(.03 + k * .11, .5, wood(.08, 620 + 90 * (k % 2), 60)) for k in range(7)])
@s
def reel(r): return mix(1.0, *[(.008 * k + .0016 * k * k * .25, .34, wood(.03, 2500, 160)) for k in range(38)], (0, .6, whoosh(r, .75, 450, 1900, .6, .5, .5)), (.66, .6, thump(.3, 92, 14)))
@s
def crystal(r): return room(r, mix(2.0, *[(k * .13, .5 * (1 - k * .07), glass(1.4, f, 3.6)) for k, f in enumerate([1047, 1319, 1568, 2093, 2637, 3136])], (0, .1, bp(noise(r, 1.6), 5000, 12000) * sm(t(1.6), 0, .6) * (1 - sm(t(1.6), .8, 1.6)) * .4)), 1.6, .35, 8000)
@s
def drum(r): d = lambda f, g: mix(.6, (0, g, thump(.55, f, 8, .8)), (0, g * .35, bp(noise(r, .3), 250, 2500) * env(.3, .001, 26) * .5)); return room(r, mix(4.0, *[(k, 1, d(74, 1)) for k in range(3)], *[(k + .5, .55, d(110, .8)) for k in range(3)], *[(k + .75, .4, d(140, .6)) for k in range(3)], (3, 1.25, d(58, 1.1)), (3.0, .5, d(110, 1))), 1.0, .22, 2600)
@s
def rope(r): return mix(1.0, (0, .8, whoosh(r, .5, 700, 1700, .55, .4, .5)), (.4, .6, grains(r, .5, 26, lambda: bp(noise(r, .03), 500, 2600) * env(.03, .002, 90) * .6, .9)), (.42, .5, thump(.25, 105, 16)), (.5, .35, bp(noise(r, .4, .5), 260, 900) * np.sin(np.pi * t(.4) / .4) * .4))
@s
def star(r): return room(r, mix(1.9, *[(.05 + k * .12, .3, glass(.9, 2349 * 2 ** (-k * 2 / 12), 6)) for k in range(6)], (.35, .5, whoosh(r, .6, 4200, 260, .85, .5, .6)), (.9, 1, thump(.8, 48, 6)), (.9, .4, crack(r, .4, 200, 5000, 14)), (.92, .4, bell(1.0, 392, 4))), 1.7, .32, 5000)
@s
def ink(r): return mix(.9, (0, .8, bp(noise(r, .5, .3), 1500, 6500) * (.5 + .5 * np.abs(np.sin(2 * np.pi * 9 * t(.5)))) * sm(t(.5), 0, .1) * (1 - sm(t(.5), .3, .5)) * .4), (.2, .7, splash(r, .6, .5)))
@s
def ice(r): return room(r, mix(1.3, (0, .8, whoosh(r, .5, 700, 2800, .3, .6, .2)), (.12, .9, grains(r, .8, 46, lambda: glass(.12, r.uniform(1800, 5600), 32), .8) * .5), (.1, .7, crack(r, .3, 600, 9000, 16)), (.1, .4, thump(.4, 84, 11))), 1.0, .25, 9000)
@s
def strings(r): return room(r, mix(2.0, *[(k * .06, .6, pluck(r, 1.7, f, .997)) for k, f in enumerate([196, 247, 294, 370, 440])], (.1, .14, voice(1.8, 294, r))), 1.5, .3, 5000)
@s
def bell_(r): return room(r, mix(3.0, (.38, 1, bell(2.6, 131, 1.5)), (.38, .5, bell(2.2, 262, 2)), (.38, .5, thump(.6, 58, 7)), (.38, .25, crack(r, .1, 1000, 6000, 60)), (0, .4, whoosh(r, .4, 300, 900, .8, .5, .7))), 2.2, .3, 2600)
@s
def engine(r): x = t(1.2); f = np.interp(x, [0, .3, .9, 1.2], [38, 86, 92, 60]); p = np.cumsum(f) / SR; y = sum(np.sin(2 * np.pi * p * k) / k ** .8 for k in range(1, 14)) * .25; return mix(1.3, (0, .7, y * np.interp(x, [0, .08, .9, 1.2], [0, 1, .8, 0])), (0, .5, lp(noise(r, 1.2, .7), 2600) * (.4 + .6 * np.sin(np.pi * p) ** 4) * np.interp(x, [0, .1, .9, 1.2], [0, 1, .7, 0]) * .4), (.1, .4, whoosh(r, 1.0, 500, 1300, .5, .6)))
@s
def gull(r):
    def cry(f, d): x = t(d); g = f * np.interp(x / d, [0, .18, .6, 1], [.78, 1.12, 1, .7]); return blown(d, g, [1, .7, .5, .3, .15], .01, .02) * (.8 + .2 * np.sin(2 * np.pi * 41 * x))
    return room(r, mix(2.8, *[(a, g, cry(f, d)) for a, g, f, d in [(0, .7, 1150, .34), (.33, .6, 1240, .26), (.62, .5, 1190, .22), (.8, .45, 1450, .4), (1.3, .6, 1080, .36), (1.62, .5, 1300, .24), (1.95, .4, 1220, .3)]], *[(.3 + k * .27, .22, flutter(r, .22, 20, 400, 3000)) for k in range(8)]), 1.2, .22, 5000)
@s
def tide(r): return mix(3.0, (0, .8, whoosh(r, 2.2, 160, 900, .75, .8, 1.1)), (.2, .16, blown(1.9, np.interp(t(1.9), [0, 1.9], [220, 330]), FLUTE, .006, .6)), (2.12, 1, splash(r, .85, 1.6)), (2.12, .8, thump(.7, 50, 7)))
@s
def pressure(r): x = t(2.0); return mix(2.7, (0, .7, np.sin(2 * np.pi * np.cumsum(np.interp(x, [0, 2], [42, 88])) / SR) * sm(x, 0, 1.8)), (0, .5, grains(r, 1.9, 14, lambda: modes(.25, r.uniform(240, 700), [1, 1.6, 2.7], [1, .5, .3], 22, r), 1.0) * .4), (0, .3, lp(noise(r, 2.0, 1), 500) * sm(x, 0, 2) * .4), (2.0, 1, thump(.65, 60, 8, 2.4)), (2.0, .7, splash(r, .65, 1.1)))
@s
def firework(r): return room(r, mix(2.6, *[(k * .5, 1, mix(1.4, (0, .22, blown(.5, np.interp(t(.5), [0, .5], [900, 2300]), FLUTE, 0, .03)), (0, .25, whoosh(r, .5, 1500, 4200, .7, .4, 0)), (.58, .9, thump(.5, 84, 10)), (.58, .5, crack(r, .3, 400, 7000, 18)), (.62, .5, grains(r, .7, 40, lambda: crack(r, .015, 2500, 12000, 300), .9)))) for k in range(3)]), 1.5, .28, 4000)
@s
def curtain(r): return room(r, mix(2.7, (0, .5, whoosh(r, .5, 500, 1200, .5, .6, .8)), *[(.38 + k * .27, .55, mix(.35, (0, .7, whoosh(r, .16, 2200, 6000, .5, .4, 0)), (.08, .28, modes(.25, 2600 + 180 * k, [1, 1.5, 2.3], [1, .6, .4], 18, r)))) for k in range(6)], (2.0, .8, whoosh(r, .6, 1500, 300, .3, .7, 1)), (2.2, .5, thump(.4, 70, 12))), .9, .22)
@s
def wood_(r): return room(r, mix(1.2, *[(k * .07, .6, wood(.2, f, 30)) for k, f in enumerate([420, 470, 420, 530])], (.42, 1, wood(.4, 300, 16)), (.42, .5, thump(.3, 96, 15))), .7, .2)
@s
def bees(r): x = t(1.9); y = sum(np.sin(2 * np.pi * np.cumsum(f * (1 + .03 * wander(r, 1.9, 6))) / SR + r.uniform(0, 6)) * (.6 + .4 * wander(r, 1.9, 2)) / (1 + j) for f in [214, 223, 231, 246] for j in [0] ) + .5 * sum(np.sin(2 * np.pi * np.cumsum(2 * f * (1 + .03 * wander(r, 1.9, 6))) / SR) for f in [214, 223, 231, 246]); return room(r, mix(2.0, (0, .22, y * sm(x, 0, .4) * (1 - sm(x, 1.1, 1.9))), (.15, .3, voice(1.7, 330, r)), (.3, .16, glass(1.4, 1319, 4))), 1.2, .25)
@s
def planks(r): return room(r, mix(1.2, *[(.04 + k * .085, .7 + .04 * k, mix(.25, (0, 1, wood(.2, r.uniform(210, 360), 24)), (0, .3, crack(r, .08, 400, 3500, 50)))) for k in range(7)], (.7, 1, wood(.4, 170, 14)), (.7, .7, thump(.4, 74, 12))), .7, .2, 3000)
@s
def brush(r): return mix(1.1, (0, .9, bp(noise(r, .8, .4), 700, 5200) * (.6 + .4 * np.sin(2 * np.pi * 7 * t(.8)) ** 2) * np.sin(np.pi * t(.8) / .8) ** .7 * .36), (.3, .7, splash(r, .8, .8)), (.05, .14, glass(.9, 1175, 5)), (.16, .14, glass(.9, 1568, 5)))
@s
def jetstart(r): return mix(1.2, (0, .5, whoosh(r, .9, 300, 4600, .42, .5, .2)), (.12, .7, whoosh(r, .8, 3000, 380, .25, .6, .4)), (.05, .7, thump(.4, 72, 11)), (.02, .3, crack(r, .2, 700, 6000, 26)))
@s
def flag(r): return room(r, mix(1.6, (0, .7, thump(.35, 82, 14)), (0, .5, wood(.3, 240, 20)), (.08, .8, flutter(r, 1.2, 11, 180, 3000)), (.1, .3, blown(1.0, 294, BRASS[:5], .004, .06)), (.28, .3, blown(.95, 440, BRASS[:5], .004, .06))), 1.3, .28, 3200)
@s
def bags(r): return mix(2.0, (0, .4, whoosh(r, .9, 300, 1100, .5, .6, .8)), *[(.4 + k * .25, .85, mix(.35, (0, 1, thump(.3, 70 + r.uniform(-6, 6), 16)), (0, .5, lp(noise(r, .25, .6), 1800) * env(.25, .003, 22) * .5))) for k in range(6)])
@s
def choir(r): return room(r, mix(2.1, *[(0, .3, voice(2.0, f, r)) for f in [262, 330, 392, 523]], (.24, .5, whoosh(r, .9, 900, 4200, .25, .6, .2)), (.24, .3, bell(1.3, 1047, 3.5))), 2.0, .38, 5200)
@s
def deep(r): x = t(2.6); f = 74 * (1 + .12 * np.sin(2 * np.pi * .55 * x)); y = np.sin(2 * np.pi * np.cumsum(f) / SR) + .4 * np.sin(4 * np.pi * np.cumsum(f) / SR); return room(r, mix(3.2, (0, .5, y * sm(x, 0, .8) * (1 - sm(x, 2, 2.6))), *[(.2 + k * .8, .2, glass(1.2, 740 * (1 if k % 2 else 1.122), 3)) for k in range(3)], (2.55, .7, whoosh(r, .45, 900, 3600, .4, .5, .1)), (2.62, .3, thump(.3, 80, 14))), 2.0, .35, 2400)
@s
def organ(r): return room(r, mix(2.6, *[(0, g, blown(2.3, f, PIPE, .002, .09, r, .015)) for f, g in [(131, .5), (196, .34), (262, .34), (330, .28), (523, .14)]], (.1, .35, whoosh(r, 2.0, 400, 1500, .4, .7, .6))), 2.2, .35, 3600)
@s
def plunge(r): return mix(1.9, (0, .7, whoosh(r, .7, 350, 2000, .7, .5, .4)), (.62, .5, whoosh(r, .45, 2600, 300, .7, .5, .4)), (1.0, 1, splash(r, .9, 1.7)), (1.0, .9, thump(.7, 54, 7, 2)))
@s
def radio(r): x = t(1.45); beep = lambda f, d: np.sin(2 * np.pi * f * t(d)) * np.sin(np.pi * t(d) / d) ** .3; return room(r, mix(2.4, (0, .3, bp(noise(r, 1.45), 900, 3200) * (.3 + .3 * sm(x, .9, 1.4)) * .4), *[(a, .2, beep(f, .09)) for a, f in [(.1, 1175), (.24, 1175), (.38, 1568), (.8, 1175), (.94, 1568), (1.2, 1976)]], (1.5, 1, crack(r, .5, 250, 9000, 18)), (1.5, .9, thump(.5, 62, 10, 2.4)), (1.52, .4, whoosh(r, .6, 3600, 500, .1, .5))), 1.6, .3, 3200)
@s
def bloom(r): return room(r, mix(2.4, *[(k * .17, .34, modes(1.4, f, [1, 2.01, 3.02], [1, .25, .08], 3.4)) for k, f in enumerate([523, 659, 784, 988, 1175, 988, 1319])], (0, .3, whoosh(r, 1.6, 300, 900, .5, .7, 1)), (.2, .5, grains(r, 1.6, 12, lambda: (lambda u, f: np.sin(2 * np.pi * f * (1 + 5 * u) * u) * np.sin(np.pi * u / .06) ** 2)(t(.06), r.uniform(500, 1100)), .9) * .3)), 1.7, .33, 5000)
@s
def torch(r): return mix(1.8, (0, .5, crack(r, .1, 1500, 9000, 60)), (.05, .8, bp(noise(r, 1.6, .2), 1300, 9500) * (.7 + .3 * wander(r, 1.6, 12)) * np.interp(t(1.6), [0, .1, 1.0, 1.6], [0, 1, .7, 0]) * .28), (.05, .3, lp(noise(r, 1.6, 1), 300) * np.interp(t(1.6), [0, .1, 1.0, 1.6], [0, 1, .7, 0]) * .5), (.1, .7, grains(r, 1.4, 50, lambda: crack(r, .02, 2500, 13000, 240), .9)))
@s
def fog(r): return room(r, mix(2.6, (0, .55, blown(1.7, np.interp(t(1.7), [0, .15, 1.7], [104, 110, 108]), [1, .75, .5, .3, .16, .08], .003, .18)), (0, .35, whoosh(r, 2.0, 220, 600, .4, .8, 1.1)), (.85, .5, whoosh(r, .5, 500, 1500, .5, .5, .5)), (1.2, .35, wood(.2, 380, 26))), 2.2, .4, 1500)
@s
def jaws(r): return room(r, mix(1.6, (0, .6, whoosh(r, .6, 200, 1100, .85, .5, .9)), (0, .4, lp(noise(r, .6, 1), 260) * sm(t(.6), 0, .55) * .6), (.56, 1, thump(.7, 48, 7, 2.4)), (.56, .7, modes(.7, 196, [1, 1.62, 2.5, 3.7, 5.1], [1, .7, .5, .3, .2], 9, r)), (.56, .6, crack(r, .3, 250, 5000, 20))), 1.3, .28, 2600)

USE = dict(water='Water rushes', glass='A pane sings and parts', shot='An aimed shot', lamp='A lamp flares up', blade='A blade whistles', pop='A mine goes off', wheel_turn='A wheel is turned', soup='Something boils over', crackle='Lightning jumps', clock='A clock runs backwards', canvas='Canvas catches the wind', paper='Paper rustles', punch='A heavy blow', magnet='Metal is drawn along', horn='A horn is blown', jet='A jet of water', coral='Coral grows', broadside='Distant guns', steam='Something scuttles', reel='A reel runs out', crystal='Salt crystals ring', drum='A drum beats', rope='Rope tightens', star='A star comes down', ink='Ink is spilled', ice='Ice breaks', strings='Strings are plucked', bell='A ship\'s bell tolls', engine='An engine roars', gull='Gulls dive', tide='The tide rises', pressure='Something is crushed', firework='Fireworks burst', curtain='The curtain falls', wood='A piece is moved', bees='Bees hum', planks='Planks are nailed up', brush='A wet brush stroke', jetstart='Someone dashes past', flag='A flag is planted', bags='Sandbags drop', choir='Voices at daybreak', deep='A call from the deep', organ='An organ plays', plunge='Someone plunges down', radio='A radio crackles', bloom='Jellyfish drift', torch='A torch hisses', fog='A foghorn', jaws='Walls slam shut')
def render(n): return S[n](rng('skill_' + n))
if __name__ == '__main__':
    names = sys.argv[1:] or list(S); assert set(S) == set(USE), set(S) ^ set(USE)
    p = os.path.join(HERE, 'manifest.json'); m = json.load(open(p))
    for n in S: m['skill_' + n] = dict(loop=False, seconds=0, channels=1, level=-3, takes=1, owner='skill', use='an Echo\'s skill: ' + USE[n].lower(), q=3, range=32, subtitle=USE[n])
    MANIFEST.update(m)
    for n in names:
        # all about equally loud: by the loudest 400 ms, with the peak never above -2 dB
        x = render(n); m['skill_' + n]['seconds'] = round(len(x) / SR, 1); x = soft(x / np.max(np.abs(x)), 1.4); w = int(SR * .4); p2 = np.convolve(loudness(x) ** 2, np.ones(w) / w)[::200].max(); gain = -15 - 10 * np.log10(p2); save('skill_' + n, x, min(-2, 20 * np.log10(np.max(np.abs(x))) + gain))
    json.dump(m, open(p, 'w'), indent=1, ensure_ascii=False)
