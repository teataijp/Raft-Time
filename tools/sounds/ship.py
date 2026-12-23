"""Ship, weapon and tool foley for Endless Ocean. python3 tools/sounds/ship.py [name ...]   (names: sail, sail_2, cannon ...)
Every sound is layered: a transient, a body made of damped modes, detail made of many small grains, and a tail."""
import sys
import numpy as np
from scipy.signal import fftconvolve, istft
from lib import MANIFEST, SR, at, bp, hp, ir, lp, noise, rng, save, sm, soft, t, wander

PRE = .006                                                                      # save() fades the first 4 ms, so hits start after it
TAU = 2 * np.pi

# ---------------------------------------------------------------- building blocks
def zeros(d): return np.zeros(int(SR * d))
def unit(x): return x / (np.max(np.abs(x)) + 1e-12)
def modes(r, d, fs, ks, gs, attack=.0006, bend=0.0):
    """Damped inharmonic partials: frequencies, decay rates (1/s) and gains. bend: starting pitch excess that relaxes at once, as a hard hit does."""
    x = t(d); y = np.zeros(len(x)); b = bend * (1 - np.exp(-x * 60)) / 60
    for f, k, g in zip(fs, ks, gs): y += g * np.exp(-x * k) * np.sin(TAU * f * (x + b) + r.uniform(0, .6))
    return y * (1 - np.exp(-x / attack)) * (1 - (x / d) ** 6)
def wood(r, f0, d=.25, damp=1.0, bright=.5, n=9):
    """A block or plank of oak: bar-like inharmonic modes, heavily damped, with the higher ones dying first. The lowest is held back and a contact noise
    goes on top, or it would sound like a drum."""
    ratio = np.array([1, 1.58, 2.24, 2.92, 3.6, 4.7, 5.9, 7.3, 9.1])[:n] * r.normal(1, .035, n); f = f0 * ratio
    g = bright ** np.arange(n) ** .85 * r.uniform(.6, 1.2, n); g[:2] *= .5, .85; x = t(d)
    touch = bp(r.normal(size=len(x)), 1.6 * f0, min(11 * f0, 6500), 1) * np.exp(-x * damp * (60 + f0 * .12)) * (1 - np.exp(-x / .0008))
    return unit(unit(modes(r, d, f, damp * (24 + f * .05), g, bend=.02)) + .45 * unit(touch) * (.4 + bright))
def iron(r, f0, d=.3, ring=1.0, tilt=.75, n=11):
    """A thick piece of iron: dense inharmonic modes that are held by something, so it clanks and does not ring like a bell."""
    f = f0 * np.array([1, 1.37, 1.93, 2.41, 2.76, 3.52, 4.11, 5.03, 5.87, 6.9, 8.2])[:n] * r.normal(1, .04, n); k = (26 + f * .011) / ring
    g = tilt ** np.arange(n) * r.uniform(.35, 1.1, n); keep = f < 9500
    return unit(modes(r, d, f[keep], k[keep], g[keep], attack=.0004))
def thump(r, f0, f1, d, k, glide=22):
    """A low blow whose pitch falls, with its own quiet harmonics so small speakers keep it."""
    x = t(d); p = TAU * np.cumsum(f1 + (f0 - f1) * np.exp(-x * glide)) / SR
    y = np.sin(p) + .32 * np.sin(2.13 * p + .4) * np.exp(-x * k * .8) + .16 * np.sin(3.37 * p + 1) * np.exp(-x * k * 1.6)
    return y * np.exp(-x * k) * sm(x, 0, .004) * (1 - (x / d) ** 6)
def burst(r, d, lo, hi, a, k, colour=1.0):
    x = t(d); return bp(noise(r, d + .05, colour)[:len(x)], lo, hi) * np.minimum(1, x / a) * np.exp(-x * k)
def moving(r, d, gain, colour=1.0, size=512):
    """Noise through a filter that moves. gain(time grid, frequency grid) gives dB. Deviation 1."""
    n = int(SR * d); hop = size // 4; m = n // hop + 6; f = np.fft.rfftfreq(size, 1 / SR); tt = np.arange(m) * hop / SR
    z = (r.normal(size=(len(f), m)) + 1j * r.normal(size=(len(f), m))) * np.maximum(f, 60)[:, None] ** (-colour / 2)
    T, F = np.meshgrid(tt, np.maximum(f, 30)); z *= 10 ** (np.clip(gain(T, F), -90, 40) / 20)
    y = istft(z, SR, nperseg=size, noverlap=size - hop)[1][:n]; return y / np.std(y)
def bump(F, fc, up, down):
    """dB skirt round fc: up dB per octave below it, down dB per octave above it."""
    o = np.log2(F / fc); return np.where(o < 0, o * up, -o * down)
def bubble(r, f, rise=.08):
    k = .043 * f + .0014 * f ** 1.5; x = t(min(5.5 / k, .35)); ph = TAU * f * (x + rise * k * x * x / 2)
    return np.sin(ph) * np.exp(-x * k) * sm(x, 0, min(.0025, .8 / f))
def bubbles(r, y, times, lo, hi, g, small=1.3):
    """A swarm: sizes follow a power law, so small bubbles are many and quiet."""
    for s in times:
        f = lo * (hi / lo) ** (r.random() ** (1 / small)); at(y, bubble(r, f, r.uniform(.01, .06)), s, g * (lo / f) ** .55 * r.lognormal(0, .55))
def swarm(r, d, times, amps, lo, hi, k=(250, 1100), kinds=16, tone=.5):
    """Many tiny breaks or knocks. Each kind is a short resonant grain; the hits are scattered on them and convolved, so thousands are cheap."""
    n = int(SR * d); y = np.zeros(n); times = np.asarray(times); amps = np.asarray(amps); ok = (times >= 0) & (times < d - .002); times, amps = times[ok], amps[ok]
    kind = r.integers(0, kinds, len(times)); g = t(.05)
    for i in range(kinds):
        f = lo * (hi / lo) ** ((i + r.random()) / kinds); q = np.exp(-g * r.uniform(*k)) * (1 - np.exp(-g * 5000))
        ker = (tone * np.sin(TAU * f * g + r.uniform(0, 6)) + (1 - tone) * unit(bp(r.normal(size=len(g)), f * .6, min(f * 1.7, 16000), 1))) * q
        tr = np.zeros(n); m = kind == i; np.add.at(tr, (times[m] * SR).astype(int), amps[m] * r.choice([-1, 1], m.sum())); y += fftconvolve(tr, ker)[:n] * (lo / f) ** .25
    return y
def events(r, d, rate, start=0.0, jitter=1.0):
    """Uneven event times whose density follows rate(time) per second. jitter 1 is fully random; lower keeps gaps more even."""
    x = np.arange(0, d, .001); c = np.cumsum(rate(x)) * .001; k = 1 / jitter ** 2; m = int(c[-1] * 1.5 + 12)
    u = np.cumsum(r.gamma(k, 1 / k, m)); u = u[u < c[-1]]; return start + np.interp(u, c, x)
def heavy(r, n, s=.8): return r.lognormal(0, s, n)
def finish(x, d, tail=.25, low=35, high=15000, drive=0.0, pres=0.0):
    """Trim to length, clear rumble and hiss, let the tail reach silence by itself. pres lifts everything above the boom, for small speakers."""
    n = int(round(SR * d)); x = np.concatenate([x, np.zeros(max(0, n - len(x)))])[:n]; x = lp(hp(x, low), high)
    if pres: x = x + pres * hp(x, 550, 1)
    if drive: x = soft(unit(x), drive)
    q = int(SR * tail); x[-q:] *= np.cos(np.linspace(0, np.pi / 2, q)) ** 2; return x
def room(r, x, d, dark, mix):
    """A touch of open deck round the sound. Early and dark, never a hall."""
    w = fftconvolve(x, ir(r, d, dark))[:len(x)]; return x + w / (np.std(w) + 1e-9) * np.std(x) * mix

# ---------------------------------------------------------------- sail and gear
def flop(r, size, d=.4):
    """One fold of heavy canvas catching the air: a soft-edged whump, the cloth body, and crumple on top. size 0..1"""
    k = 17 - 7 * size; a = r.uniform(.006, .014); f = r.uniform(105, 150) * (1.25 - .45 * size)
    y = burst(r, d, f * .6, f * 2.4, a, k, 0) * 1.5 + burst(r, d, 260, 1100, a * .6, k * 1.5) * 1.1 + burst(r, d, 900, 4200, .003, k * 2.6) * .5
    n = int(130 + 240 * size); s = a * .5 + r.exponential(.045 + .04 * size, n); return y + swarm(r, d, s, heavy(r, n, .7) * np.exp(-s * 9) * .16, 700, 4800, (350, 1300), tone=.2)
def sail(r, k, d):
    y = zeros(d)
    if k == 1: ts = [.03, .19, .32, .47, .575, .70, .98, 1.17, 1.41]; gs = [.35, .3, .45, .4, .55, .5, 1, .32, .2]       # drops open, then fills
    elif k == 2: ts = [.02, .24, .40, .66, .80, 1.06, 1.33]; gs = [.75, .5, .8, .45, .6, .35, .22]                       # gathered in armfuls
    else: ts = [.10, .36, .46, .62, .74, .97, 1.12, 1.36]; gs = [.45, 1, .4, .55, .32, .38, .2, .15]                       # one gust takes it early
    for s, g in zip(ts, gs): g *= r.uniform(.85, 1.15); at(y, flop(r, min(1, g)), max(PRE, s + r.normal(0, .012)), g)
    e = np.interp(t(d), [0, .15, ts[int(np.argmax(gs))], 1.45, d], [.2, .7, 1, .3, 0]); w = 2 ** (.45 * wander(r, d, 7))
    y += moving(r, d, lambda T, F: bump(F, 420 + 500 * np.interp(T, t(d), e), 7, 6)) * e * w * .9 / 8                       # air moving over the cloth
    s = events(r, d - .2, lambda x: 420 * np.interp(x, t(d), e)); y += swarm(r, d, s, heavy(r, len(s)) * .05, 600, 3800, (300, 1200), tone=.15)
    return finish(room(r, y, .3, 2200, .2), d, .35, 50, 10000)

def sail_tear(r, k, d):
    """Cloth tears thread by thread: thousands of snaps in runs, faster and higher as the rip speeds up, with the sheet as a sounding board."""
    y = zeros(d); x = t(d); end = 1.12 if k == 1 else 1.02
    pts = ([0, .05, .28, .36, .75, 1.0, end], [.5, .35, .6, .2, .75, 1, 0]) if k == 1 else ([0, .2, .27, .5, .56, .62, .9, end], [.3, .8, .4, .7, .15, .75, 1, 0])
    speed = np.interp(x, *pts) * 2 ** (.5 * wander(r, d, 16)); speed[x > end] = 0
    s = PRE + events(r, d - .05, lambda q: 1700 * np.interp(q, x, speed), jitter=1); v = np.interp(s, x, speed); a = heavy(r, len(s), .95) * (.25 + v)
    hot = r.random(len(s)) < .35 + .3 * v
    y += swarm(r, d, s[~hot], a[~hot], 420, 1700, (260, 800), tone=.35) * .85 + swarm(r, d, s[hot], a[hot], 1500, 6200, (700, 2200), tone=.2) * .7
    y = soft(unit(y), 2.2) * 1.25; y += moving(r, d, lambda T, F: bump(F, 500 + 1100 * np.interp(T, x, speed), 6, 7)) * speed / 12 * .5
    at(y, flop(r, .5), PRE, .5)                                                                                             # the seam gives way
    at(y, flop(r, .8), end - .02, .75); at(y, flop(r, .35), end + r.uniform(.17, .22), .3)                                  # the loose half drops
    return finish(room(r, y, .25, 2600, .2), d, .25, 60, 10500, 1.1)

def anchor_chain(r, k, d):
    y = zeros(d); x = t(d); stop = 2.45 if k == 1 else 2.3
    rate = lambda q: np.interp(q, [0, .25, .9, 1.7, stop - .1, stop], [7, 13, 25, 23, 12, 7] if k == 1 else [10, 20, 27, 18, 21, 8])
    links = [iron(r, r.uniform(420, 760), .22, r.uniform(.8, 1.5), .8) for _ in range(26)]; knocks = [wood(r, r.uniform(120, 210), .2, .9, .5) for _ in range(9)]
    s = PRE + events(r, stop, rate, jitter=.55); lump = 2 ** (.6 * wander(r, d, 5))
    for i in s:
        g = r.lognormal(0, .45) * lump[int(i * SR)]; at(y, links[r.integers(26)], i, g * .75)
        if r.random() < .75: at(y, links[r.integers(26)], i + r.uniform(.008, .03), g * .27)                                  # the next link turns over
        at(y, knocks[r.integers(9)], i + .001, g * r.uniform(.15, .4))
    run = np.interp(x, [0, .3, 1, stop - .1, stop + .05, d], [.3, .7, 1, .7, 0, 0]) * lump
    y += bp(noise(r, d, 1), 90, 420) * run * .16 + bp(noise(r, d, .6), 700, 3000) * run * .08                               # chain dragging over the lip
    q = PRE + events(r, stop, lambda q: rate(q) * 9); y += swarm(r, d, q, heavy(r, len(q)) * np.interp(q, x, run) * .09, 900, 5200, (150, 500), tone=.6)
    at(y, thump(r, 130, 78, .4, 13), stop, 1.1); at(y, iron(r, 330, .4, 1.3, .8), stop, .95); at(y, wood(r, 135, .3), stop, .9)
    for g, o in ((.32, .13), (.2, .24), (.1, .41)): at(y, links[r.integers(26)], stop + o * r.uniform(.85, 1.2), g)
    return finish(room(r, lp(y, 7500, 1), .35, 2400, .22), d, .4, 45, 10000, 1.2, .8)

def paddle(r, k, d):
    """Blade in, the pocket of air it drags down, the push, then it lifts and drips."""
    y = zeros(d); x = t(d); f = r.uniform(.85, 1.2); lift = r.uniform(.60, .70)
    y += np.pad(burst(r, .3, 220 * f, 1500, .009, 26), (int(PRE * SR), len(x)))[:len(x)] * .8                                # soft slap
    for _ in range(r.integers(2, 5)): at(y, bubble(r, r.uniform(210, 430) * f, r.uniform(.03, .08)), r.uniform(.03, .14), r.uniform(.25, .5))
    push = sm(x, .02, .2) * (1 - sm(x, .32, lift + .08)) * 2 ** (.4 * wander(r, d, 9)); c = 520 * f
    y += moving(r, d, lambda T, F: bump(F, c * (1.15 - .55 * sm(T, .1, .6)), 8, 8)) * push / 9
    s = np.concatenate([.01 + r.exponential(.07, 70), r.uniform(.08, lift, 90)]); bubbles(r, y, s, 330, 2600, .15)
    out = sm(x, lift - .06, lift) * np.exp(-np.maximum(0, x - lift) * 13); y += moving(r, d, lambda T, F: bump(F, 900 * f, 7, 7)) * out / 22
    s = lift + r.exponential(.14, r.integers(34, 48)); bubbles(r, y, s[s < d - .06], 700, 3400, .13, .9)
    return finish(room(r, y, .2, 2500, .12), d, .22, 90, 7000)

def wheel(r, k, d):
    """Greased oak in a bronze bearing: blunt knocks as it takes up the play, and a dry low rub with no pitch."""
    y = zeros(d); x = t(d); f = r.uniform(.92, 1.1)
    for s, g in ([(.01, .9), (.27, .45), (.33, .28), (.55, .5)], [(.03, .55), (.21, .9), (.49, .38)], [(.01, .6), (.13, .35), (.38, .85), (.60, .25)])[k - 1]:
        at(y, lp(wood(r, r.uniform(150, 215) * f, .22, 1.15, .45), 1700), s, g); at(y, burst(r, .06, 250, 1300, .002, 90), s, g * .35); at(y, thump(r, 105, 80, .14, 34), s, g * .4)
    rub = np.interp(x, [0, .08, .3, .6, d], [0, .8, 1, .7, 0]) * 2 ** (.7 * wander(r, d, 11)); y += bp(noise(r, d, 1), 190, 1100, 1) * rub * .1
    s = events(r, d - .1, lambda q: 330 * np.interp(q, x, rub)); y += swarm(r, d, s, heavy(r, len(s), .6) * .022, 300, 1700, (300, 900), tone=.25)
    return finish(y, d, .15, 60, 5000)

# ---------------------------------------------------------------- weapons
def cannon(r, k, d):
    y = zeros(d); x = t(d); u = np.maximum(0, x - PRE); on = x >= PRE; f = (1, .93, 1.07)[k - 1]
    crack = np.exp(-u * 75) * on * hp(noise(r, d, .5), 500) * .8 + np.exp(-u * 420) * on * noise(r, d, .2) * .7                                 # powder crack
    blow = np.zeros(len(x)); at(blow, thump(r, 150 * f, 41 * f, 1.4, 4.6, 16), PRE, 1.5); at(blow, thump(r, 260 * f, 92 * f, .7, 9.5, 24), PRE, .9)   # chest
    fire = moving(r, d, lambda T, F: -9 * np.maximum(0, np.log2(F / (150 + 4200 * np.exp(-np.maximum(0, T - PRE) * 9)))) + 6, 1.1)
    gas = 2 ** (.35 * wander(r, d, 18)); y += fire / np.std(fire[:SR // 2]) * on * np.exp(-u * 5.2) * gas * .75
    y = soft((y + crack + blow) / 1.5, 2.0)                                                                                 # close air overload, rounds the peak
    s = .11 + r.uniform(0, .03); at(y, wood(r, 92 * f, .4, .7, .6), s, .26); at(y, iron(r, 380, .25, .9), s + .012, .07); at(y, wood(r, 128 * f, .3), s + r.uniform(.13, .2), .16)  # carriage recoils
    n = 60; q = s + r.exponential(.12, n); y += swarm(r, d, q, heavy(r, n) * .025, 240, 1500, (90, 260), tone=.7)
    # Over water the sound comes back from swell after swell, later ones darker and smeared.
    dry = y[:int(.45 * SR)] * np.exp(-t(.45) * 8); roll = np.zeros(len(x))
    for i, s in enumerate(np.sort(r.uniform(.16, 2.7, 26))):
        w = fftconvolve(dry, r.normal(size=int(SR * (.05 + .10 * s))) * np.hanning(int(SR * (.05 + .10 * s))))
        w = lp(w, 2300 * np.exp(-s * .85) + 210, 1); at(roll, w / np.max(np.abs(w)), s, np.exp(-s * 1.05) * r.uniform(.4, 1.1))
    bed = moving(r, d, lambda T, F: -7 * np.maximum(0, np.log2(F / (240 + 1100 * np.exp(-T * 1.6)))), 1.0)
    swell = 2 ** (.7 * wander(r, d, 2.6)) * sm(x, .05, .5) * np.exp(-x * 1.35); y += roll * .55 + hp(bed / np.std(bed), 55) * swell * .40
    return finish(y, d, 1.0, 28, 13000, 1.5, .5)

def harpoon(r, k, d):
    y = zeros(d); x = t(d); f = r.uniform(.92, 1.1); s = PRE
    at(y, thump(r, 210 * f, 88 * f, .35, 17), s, 1.0); at(y, wood(r, 165 * f, .3, .9, .6), s, .6); at(y, burst(r, .12, 500, 6500, .0015, 55, .4), s, .8)
    at(y, iron(r, 610 * f, .45, 1.7, .86), s + .002, .5); at(y, iron(r, 960 * f, .3, 1.2, .8), s + r.uniform(.018, .03), .22)       # rail and spear
    fly = sm(x, .01, .05) * np.exp(-x * 5.5); y += moving(r, d, lambda T, F: bump(F, 380 + 2100 * np.exp(-T * 6), 7, 6)) * fly / 4
    # Rope leaves the tub coil by coil. Loops slap the rim, unevenly, slower as the line loses way.
    rope = np.interp(x, [0, .06, .2, .8, 1.35, d], [0, .5, 1, .55, .08, 0]) * 2 ** (.5 * wander(r, d, 14))
    for q in .05 + events(r, 1.2, lambda z: 27 * np.exp(-z * .9), jitter=.6):
        g = np.interp(q, x, rope) * r.uniform(.4, 1.1); at(y, burst(r, .09, r.uniform(240, 420), r.uniform(1400, 2900), .006, r.uniform(45, 80)), q, g * .75); at(y, wood(r, r.uniform(210, 340), .1, 1.6, .4), q, g * .13)
    y += moving(r, d, lambda T, F: bump(F, 1500 - 700 * sm(T, .1, 1.2), 6, 7)) * rope / 13
    q = events(r, 1.3, lambda z: 900 * np.interp(z, x, rope)); y += swarm(r, d, q, heavy(r, len(q)) * .03, 700, 4200, (400, 1400), tone=.15)
    return finish(room(r, y, .4, 2000, .2), d, .35, 45, 11000, 1.6, .4)

def ballista(r, k, d):
    y = zeros(d); f = (1, .92, 1.08)[k - 1] * r.uniform(.98, 1.02); s = PRE
    q = t(.55); fs = 74 * f; y0 = np.zeros(len(q))                                                                         # the cord: thick, slack at once, so it thuds more than it sings
    for n in range(1, 15):
        fn = fs * n * np.sqrt(1 + .006 * n * n) * r.normal(1, .012); y0 += np.sin(TAU * fn * (q + .10 * (1 - np.exp(-q * 30)) / 30) + r.uniform(0, 6)) * np.exp(-q * (9 + 4.2 * n)) / n ** .85 * abs(np.sin(n * .9 + .3))
    at(y, y0 * sm(q, 0, .003), s, .62); at(y, burst(r, .1, 700, 5500, .001, 70, .6), s, .8)
    at(y, thump(r, 165 * f, 68 * f, .5, 12), s + .004, 1.0)
    at(y, wood(r, 108 * f, .45, .7, .68), s + .006, .85); at(y, wood(r, 176 * f, .3, .9, .6), s + r.uniform(.014, .022), .55)          # both arms hit their stops
    x = t(d); fly = sm(x, .02, .06) * np.exp(-x * 4.6); y += moving(r, d, lambda T, F: bump(F, 260 + 1300 * np.exp(-T * 5), 7, 6)) * fly / 4.5
    for o in np.cumsum(r.uniform(.06, .16, 6)) + .06: at(y, wood(r, r.uniform(150, 300) * f, .16, 1.2, .5), o, .42 * np.exp(-o * 3.2) * r.uniform(.6, 1.2))   # frame settles
    n = 70; z = .02 + .75 * r.beta(1, 5, n); y += swarm(r, d, z, heavy(r, n) * .05, 350, 2400, (120, 420), tone=.6)
    return finish(room(r, y, .8, 1500, .32), d, .5, 42, 10000, 1.7, .6)

def reload(r, k, d):
    y = zeros(d); x = t(d); end = (.70, .64, .76)[k - 1]; f = r.uniform(.93, 1.08)
    slide = np.interp(x, [0, .06, end * .5, end - .05, end, d], [0, .5, .8, 1, 0, 0]) * 2 ** (.5 * wander(r, d, 12))
    y += bp(noise(r, d, 1), 230, 1500, 1) * slide * .10; q = events(r, end, lambda z: 600 * np.interp(z, x, slide)); y += swarm(r, d, q, heavy(r, len(q)) * .026, 500, 3200, (250, 800), tone=.35)
    for s, g in ([(.02, .5), (.31, .3), (.42, .22)], [(.01, .4), (.17, .35), (.45, .3)], [(.03, .55), (.24, .22), (.55, .34)])[k - 1]:   # lever, pawl
        at(y, iron(r, r.uniform(640, 900) * f, .16, .7, .7), s, g * .8); at(y, wood(r, r.uniform(210, 300), .15, 1.2), s, g)
    at(y, thump(r, 170 * f, 92 * f, .25, 22), end, .95); at(y, wood(r, 150 * f, .3, .9, .6), end, .9); at(y, iron(r, 470 * f, .3, 1.0, .74), end + .002, .55); at(y, burst(r, .05, 500, 4200, .001, 110), end, .5)
    at(y, iron(r, 720 * f, .15, .7, .7), end + r.uniform(.05, .08), .16)
    return finish(room(r, lp(y, 6500, 1), .22, 2200, .15), d, .22, 55, 9000, 1.5, .6)

# ---------------------------------------------------------------- hits
def snap(r, f, size):
    """Timber breaking: a hard edge, a very short run of fibres letting go, and the plank answering."""
    d = .3; y = burst(r, d, 700, 7000, .0008, 95, .5) * .7 + wood(r, f, d, .9, .72) * .85; n = int(30 + 90 * size)
    s = r.exponential(.012 + .022 * size, n); return y + swarm(r, d, s, heavy(r, n, .9) * np.exp(-s * 16) * .3, 600, 5200, (300, 1300), tone=.35)
def crash(r, k, d):
    y = zeros(d); f = r.uniform(.9, 1.12); s = PRE
    at(y, thump(r, 125 * f, 49 * f, .9, 7.5), s, 1.15); at(y, burst(r, .5, 70, 420, .004, 11), s, 1.0); at(y, wood(r, 96 * f, .5, .6, .72), s, .8); at(y, snap(r, 230 * f, 1), s + .002, .8)
    late = np.sort(.03 + r.gamma(1.4, .13, r.integers(7, 11)))
    for q in late: at(y, snap(r, r.uniform(190, 520) * f, r.random()), q, r.uniform(.4, .95) * np.exp(-q * 1.9))                           # cracks run along the plank
    if k in (2, 4): at(y, thump(r, 110, 60, .5, 11), late[2] + .05, .5); at(y, snap(r, 170 * f, 1), late[2] + .05, .6)                  # and a second one lets go
    n = 900; q = PRE + np.concatenate([r.exponential(.26, n), late[r.integers(len(late), size=400)] + r.exponential(.03, 400)])
    y += swarm(r, d, q, heavy(r, len(q), .95) * np.exp(-q * 1.9) * .13, 450, 5600, (180, 900), tone=.4)                                 # splinters
    for _ in range(r.integers(18, 27)):                                                                                                 # bits land and bounce
        q = .28 + 1.5 * r.beta(1.2, 1.9); g = .34 * np.exp(-(q - .28) * 1.3) * r.lognormal(0, .4); w = r.uniform(260, 780); gap = r.uniform(.05, .11)
        for b in range(r.integers(1, 4)): at(y, wood(r, w * r.normal(1, .03), .12, 1.3, .55), q, g); q += gap; gap *= .62; g *= .5
    return finish(room(r, y, 1.1, 1500, .3), d, .6, 38, 11000, 1.9, .6)

def hammer(r, k, d):
    """Mostly oak, with only a small ping. The nail sits deeper in each take, so the pitch creeps up."""
    y = zeros(d); f = (1, 1.06, .95, 1.11, 1.02)[k - 1]; s = PRE; p = r.uniform(.8, 1.2)
    at(y, wood(r, 205 * f, .3, .85, .62), s, 1.0); at(y, thump(r, 170 * f, 105 * f, .2, 32), s, .36); at(y, burst(r, .05, 500, 3800, .0012, 130), s, .5)
    at(y, iron(r, 1150 * f, .16, .75, .62, 7), s, .42 * p); at(y, modes(r, .12, np.array([2350, 3320, 4480]) * f * r.normal(1, .02, 3), [65, 85, 120], [1, .6, .3]), s + .001, .13 * p)
    n = 22; q = s + r.exponential(.02, n); y += swarm(r, d, q, heavy(r, n) * .05, 400, 2200, (250, 700), tone=.4)
    if r.random() < .6: at(y, wood(r, 330 * f, .1, 1.5, .5), s + r.uniform(.06, .09), .08)                                               # the board bounces
    return finish(room(r, lp(y, 6000, 1), .2, 1800, .14), d, .18, 70, 9000, 1.2, .7)

def hook_throw(r, k, d):
    y = zeros(d); x = t(d); ts = ([.05, .19, .30, .40, .50], [.07, .22, .345, .455], [.04, .15, .26, .35, .45, .53])[k - 1]; away = np.exp(-x * 2.6)
    for i, s in enumerate(ts):                                                                                                         # each turn of the hook is one swish, dying as it leaves
        w = r.uniform(.045, .065); s += r.normal(0, .008); c = (1150 - 110 * i) * r.uniform(.85, 1.15); g = (.55 if i == 0 else 1) * np.exp(-i * .28) * r.uniform(.85, 1.15)
        e = np.exp(-((x - s) / np.where(x < s, w, w * .75)) ** 2); y += moving(r, d, lambda T, F: bump(F, c * (.65 + .5 * np.exp(-((T - s) / w) ** 2)), 8, 7)) * e * g / 6
    y += moving(r, d, lambda T, F: bump(F, 480, 7, 6)) * sm(x, 0, .06) * away / 13                                                        # line running
    s = events(r, d - .1, lambda q: 330 * np.exp(-q * 2)); y += swarm(r, d, s, heavy(r, len(s), .6) * .02, 500, 2800, (400, 1200), tone=.15)
    for s in (.012, .012 + r.uniform(.03, .06)): at(y, iron(r, r.uniform(800, 1050), .12, .6, .65), s, .10)
    return finish(y, d, .2, 90, 8000)

def hook_hit(r, k, d):
    y = zeros(d); f = (1, 1.12, .9, 1.04)[k - 1]; s = PRE
    at(y, wood(r, 225 * f, .3, .95, .62), s, .95); at(y, thump(r, 190 * f, 98 * f, .22, 28), s, .45); at(y, iron(r, r.uniform(680, 860) * f, .25, 1.0, .72), s, .42); at(y, burst(r, .06, 600, 5000, .001, 95), s, .55)
    n = 85; q = s + .004 + r.exponential(.028, n); y += swarm(r, d, q, heavy(r, n, .9) * .13, 500, 3600, (250, 900), tone=.35)            # the point bites
    o = r.uniform(.07, .13); at(y, wood(r, 300 * f, .15, 1.3), o, .22); at(y, iron(r, 930 * f, .14, .7, .65), o + .004, .10)               # shank rocks over
    at(y, burst(r, .2, 220, 1300, .02, 22), o + .03, .16)                                                                              # line comes taut
    return finish(room(r, lp(y, 6500, 1), .22, 2000, .15), d, .2, 65, 9000, 1.4, .5)

def reel(r, k, d):
    """One soft pull. No hard edge anywhere: it plays every 0.4 s, so it must blur into the next one."""
    y = zeros(d); x = t(d); c = r.uniform(.14, .19); e = np.exp(-((x - c) / np.where(x < c, .075, .115)) ** 2) * 2 ** (.4 * wander(r, d, 16)); f = r.uniform(.88, 1.14)
    y += moving(r, d, lambda T, F: bump(F, (430 + 230 * sm(T, .02, .22)) * f, 7, 8)) * e / 6
    s = events(r, d, lambda q: 650 * np.interp(q, x, e)); y += swarm(r, d, s, heavy(r, len(s), .5) * .035, 350, 1900, (300, 900), tone=.2)     # strands over the rail
    at(y, lp(burst(r, .15, 120, 420, .018, 30), 600), r.uniform(.03, .05), .35)                                                          # palm closes
    bubbles(r, y, c + r.uniform(-.05, .17, r.integers(5, 10)), 480, 1500, .10, 1.0)                                                      # water wrung out
    return finish(y, d, .14, 100, 4500)

def net(r, k, d):
    y = zeros(d); x = t(d); f = r.uniform(.9, 1.12); s = (.03, .05, .02)[k - 1]
    at(y, burst(r, .4, 100 * f, 480 * f, .016, 14), s, .95); at(y, burst(r, .3, 350, 1900, .012, 20), s + .01, .7); at(y, thump(r, 135 * f, 85 * f, .3, 17), s, .45)   # load comes on
    n = 170; q = s + r.gamma(1.6, .045, n); y += swarm(r, d, q, heavy(r, n, .6) * np.exp(-q * 4) * .09, 380, 2300, (250, 800), tone=.3)       # knots tighten
    drain = sm(x, s, s + .12) * np.exp(-np.maximum(0, x - s - .1) * 4.6) * 2 ** (.4 * wander(r, d, 12)); y += moving(r, d, lambda T, F: bump(F, (1500 - 600 * sm(T, .1, .8)) * f, 6, 7)) * drain / 13
    q = s + .03 + r.exponential(.2, 260); bubbles(r, y, q[q < d - .04], 420, 3600, .13)
    q = s + .3 + r.exponential(.2, 22); bubbles(r, y, q[q < d - .08], 620, 2200, .11, 1.0)
    return finish(room(r, y, .2, 2400, .12), d, .25, 70, 8000)

MAKE = dict(sail=sail, sail_tear=sail_tear, anchor_chain=anchor_chain, paddle=paddle, wheel=wheel, cannon=cannon, harpoon=harpoon, ballista=ballista, reload=reload, crash=crash,
            hammer=hammer, hook_throw=hook_throw, hook_hit=hook_hit, reel=reel, net=net)
# Peak minus loudest 400 ms, in dB. Files are levelled by peak, so without this one sharp take would play quieter than its siblings.
CREST = dict(sail=14.4, sail_tear=13.8, anchor_chain=12.4, paddle=12.7, wheel=15.2, cannon=9.2, harpoon=11.6, ballista=12.6, reload=14.6, crash=10.4, hammer=17.6, hook_throw=12.6, hook_hit=16.8, reel=14.7, net=14.2)
def crest(x):
    y = hp(x, 60) + .6 * hp(x, 1500); w = min(int(.4 * SR), len(y)); c = np.concatenate([[0], np.cumsum(y ** 2)]); return 20 * np.log10(np.max(np.abs(x)) / np.sqrt(np.max(c[w:] - c[:-w]) / w))
def settle(x, want):
    """Rounds the peaks just enough to reach the event's crest."""
    x = unit(x); lo, hi = .01, 5.0
    if crest(x) <= want: return x
    for _ in range(14): m = (lo + hi) / 2; lo, hi = (m, hi) if crest(soft(x, m)) > want else (lo, m)
    return soft(x, hi)
def main(want):                                                                 # cannon and crash sit a little lower: the encoder overshoots on them
    for ev, make in MAKE.items():
        m = MANIFEST[ev]
        for k in range(1, m['takes'] + 1):
            name = f'{ev}_{k}' if m['takes'] > 1 else ev
            if not want or ev in want or name in want: save(name, settle(make(rng(name), k, m['seconds']), CREST[ev]), -1.6 if ev in ('cannon', 'crash') else None)
if __name__ == '__main__': main(sys.argv[1:])
