"""Weather: rain, wind, thunder and the static before a strike. python3 tools/sounds/storm.py [names]"""
import sys
import numpy as np
from scipy import fft as sf
from lib import SR, at, bp, fade, hp, lp, rng, save, shape, sm, t, wander
C = 343.0                                                                       # speed of sound, m/s

# ---------------------------------------------------------------- shared helpers
def lev(x, d): return x / (np.sqrt(np.mean(x ** 2)) + 1e-12) * 10 ** (d / 20)      # set a layer's RMS in dB
def noise2(r, d): n = int(SR * d); return r.normal(size=(n, 2))
def shape2(x, pts): return np.stack([shape(x[:, c], pts) for c in (0, 1)], 1)
def mono_low(x, f=150):
    """Fold the bass to the middle so that the loop survives a mono speaker."""
    m = x.mean(1); s = shape((x[:, 0] - x[:, 1]) / 2, [(20, -60), (f * .8, -40), (f * 1.7, 0), (20000, 0)]); return np.stack([m + s, m - s], 1)
def scatter(n, bank, s, g, p=None, loop=True):
    """Drops thousands of grains: sample times s, gains g, pans p. Each grain picks a random template from the bank (dealt in turn over unsorted times)."""
    m = n if loop else sf.next_fast_len(n + max(map(len, bank)), real=True); ch = 1 if p is None else 2; k = np.arange(len(s)) % len(bank)
    G = [g] if p is None else [g * np.cos((p + 1) * np.pi / 4), g * np.sin((p + 1) * np.pi / 4)]; Y = [0] * ch; i = (np.asarray(s) * 1).astype(int) % m
    for j, b in enumerate(bank):
        q = k == j; B = sf.rfft(np.asarray(b, 'f4'), m)
        for c in range(ch): Y[c] = Y[c] + B * sf.rfft(np.bincount(i[q], G[c][q], m).astype('f4'))
    y = [sf.irfft(v, m)[:n].astype(float) for v in Y]; return y[0] if p is None else np.stack(y, 1)
def when(r, n, rate, curve=None):
    """Random moments (Poisson), denser where curve is high. Never a beat."""
    k = r.poisson(rate * n / SR); s = r.uniform(0, n, k * (1 if curve is None else 4))
    if curve is not None: s = s[r.uniform(0, curve.max(), len(s)) < curve[s.astype(int)]]; s = s[:k]
    r.shuffle(s); return s
def loud(r, k, sig=.7): return np.minimum(np.exp(r.normal(size=k) * sig - sig * sig), 2.6)

# ---------------------------------------------------------------- rain grains
def tick(r, a, b):
    """A drop too far away to hear as more than a speck."""
    f = np.exp(r.uniform(np.log(a), np.log(b))); x = t(.006); return np.sin(2 * np.pi * f * x + r.uniform(0, 6.3)) * np.exp(-x * f / r.uniform(1.2, 3)) * np.minimum(1, x / .00012) * f ** .12
def plip(r, a, b):
    """Impact, then the bubble it drags under: damped sine that rises as it nears the surface."""
    f = np.exp(r.uniform(np.log(a), np.log(b))); x = t(.05); q = r.uniform(5, 11); rise = r.uniform(.02, .12)
    bub = np.sin(2 * np.pi * f * (x + rise * x * x * f / q * .5)) * np.exp(-x * np.pi * f / q) * np.minimum(1, x * f / 1.5)
    y = np.zeros(int(SR * .075)); at(y, bub, r.uniform(.002, .018), r.uniform(.3, 1)); c = r.normal(size=len(x)) * np.exp(-x / r.uniform(.0006, .002)); at(y, lp(c, r.uniform(3000, 8000)), 0, r.uniform(.2, .5)); return y
def splash(r):
    x = t(.07); return bp(r.normal(size=len(x)), r.uniform(500, 1400), r.uniform(3000, 8000), 1) * np.minimum(1, x / .001) * np.exp(-x / r.uniform(.006, .016))
def knock(r, a, b, dull, ring=1.0):
    """A drop on wood: the board's own uneven modes, excited by a soft contact and quickly damped."""
    f = np.exp(r.uniform(np.log(a), np.log(b))); x = t(.16); y = np.zeros(len(x))
    for m, g in zip((1, 1.71, 2.63, 3.9, 5.37), (1, .7, .55, .32, .2)): fm = f * m * r.uniform(.93, 1.07); y += g * r.uniform(.4, 1) * np.sin(2 * np.pi * fm * x + r.uniform(0, .6)) * np.exp(-x * (55 + fm * .085) / ring)
    y += lp(r.normal(size=len(x)), 3800) * np.exp(-x / .0018) * .9; return lp(y * np.minimum(1, x / .0004), dull)
def cloth(r):
    """A drop on stretched canvas: a dull skin thud with a papery edge."""
    x = t(.12); f = r.uniform(130, 330); y = np.sin(2 * np.pi * (f * x + 2.2 * (1 - np.exp(-x / .008)))) * np.exp(-x / r.uniform(.012, .026))
    return y + bp(r.normal(size=len(x)), 500, 2600, 1) * np.exp(-x / r.uniform(.003, .008)) * r.uniform(.5, 1.1)

def bands(x, cs):
    """Splits into smooth overlapping bands which add back up to x."""
    n = len(x); f = np.log(np.maximum(sf.rfftfreq(n, 1 / SR), 1)); X = sf.rfft(x); lc = np.log(cs)
    for i in range(len(cs)): w = np.zeros(len(cs)); w[i] = 1; yield sf.irfft(X * np.interp(f, lc, w), n)
def sheets(r, x, d, depth, fast=.35):
    """Curtains of rain: every part of the spectrum swells by itself, the top the most, and each side by itself."""
    cs = [120, 350, 900, 2200, 5000, 11000]; y = np.zeros_like(x); com = [wander(r, d, .13) for _ in '12']; mid = wander(r, d, .22)
    for c in (0, 1):
        for i, b in enumerate(bands(x[:, c], cs)): y[:, c] += b * 10 ** (depth * (.45 + .11 * i) * (.6 * com[c] + .5 * mid + .35 * wander(r, d, fast + .1 * i)) / 20)
    return y

def rain_light(name):
    r = rng(name); d = 16; n = SR * d; cur = np.exp(.22 * wander(r, d, .3) + .12 * wander(r, d, 1.1))
    bed = sheets(r, shape2(noise2(r, d), [(60, -30), (200, -19), (500, -11), (1200, -4), (2500, 0), (6000, -3), (10000, -10), (16000, -26)]), d, 1.6)
    s = when(r, n, 2600, cur); fine = scatter(n, [tick(r, 1100, 9000) for _ in range(60)], s, loud(r, len(s), .8), r.uniform(-1, 1, len(s)))
    s = when(r, n, 130, cur); near = scatter(n, [plip(r, 750, 4200) for _ in range(110)], s, loud(r, len(s), .85), r.uniform(-1, 1, len(s)))
    s = when(r, n, 45, cur); spl = scatter(n, [splash(r) for _ in range(24)], s, loud(r, len(s), .7), r.uniform(-1, 1, len(s)))
    y = lev(bed, -3) + lev(fine, -3.5) + lev(near, -8) + lev(spl, -11)
    save(name, mono_low(shape2(y, [(40, -30), (90, -6), (200, 2), (1000, 1), (3000, -1), (5000, -2), (8000, -3), (12000, -9), (17000, -26)])))

def rain_heavy(name):
    r = rng(name); d = 20; n = SR * d; cur = np.exp(.3 * wander(r, d, .2) + .15 * wander(r, d, .9))
    bed = sheets(r, shape2(noise2(r, d), [(40, -16), (90, -7), (250, -3), (600, -1), (1500, 0), (3500, -4), (7000, -9), (12000, -18), (17000, -32)]), d, 3.0)
    s = when(r, n, 5200, cur); fine = scatter(n, [tick(r, 700, 7000) for _ in range(60)], s, loud(r, len(s), .8), r.uniform(-1, 1, len(s)))
    s = when(r, n, 520, cur); near = scatter(n, [plip(r, 380, 2600) for _ in range(120)], s, loud(r, len(s), .85), r.uniform(-1, 1, len(s)))
    s = when(r, n, 200, cur); spl = scatter(n, [splash(r) for _ in range(32)], s, loud(r, len(s), .8), r.uniform(-1, 1, len(s)))
    roar = sheets(r, shape2(noise2(r, d), [(30, -20), (70, 0), (160, 0), (400, -6), (900, -18), (3000, -45)]), d, 2.5, .5)
    y = lev(bed, -3) + lev(fine, -7) + lev(near, -8) + lev(spl, -9) + lev(roar, -8); save(name, mono_low(shape2(y, [(25, -30), (50, -3), (100, 0), (5000, -2), (9000, -5), (14000, -14), (18000, -30)])))

def rain_deck(name):
    r = rng(name); d = 16; n = SR * d; cur = np.exp(.3 * wander(r, d, .35) + .2 * wander(r, d, 1.7)); P = lambda k, w=1: r.choice([-w, w], k) * r.uniform(0, 1, k) ** .5
    s = when(r, n, 150, cur); far = scatter(n, [knock(r, 240, 900, 2600) for _ in range(60)], s, loud(r, len(s), .7), P(len(s)))
    s = when(r, n, 26, cur); close = scatter(n, [knock(r, 190, 760, 6500, 1.3) for _ in range(96)], s, loud(r, len(s), .75), P(len(s), .9))
    s = when(r, n, 38, cur); skin = scatter(n, [cloth(r) for _ in range(60)], s, loud(r, len(s), .75), P(len(s)) * .6 + .3)
    s = when(r, n, 55, cur); wet = scatter(n, [splash(r) for _ in range(24)] + [plip(r, 900, 3600) for _ in range(30)], s, loud(r, len(s), .7), P(len(s)))
    s = when(r, n, 1500, cur); fine = scatter(n, [tick(r, 900, 6500) for _ in range(48)], s, loud(r, len(s), .8), P(len(s)))
    bed = sheets(r, shape2(noise2(r, d), [(60, -20), (150, -6), (400, 0), (1200, -3), (3500, -9), (8000, -20), (15000, -40)]), d, 1.8)
    y = lev(far, -6) + lev(close, -4.5) + lev(skin, -7) + lev(wet, -11) + lev(fine, -14) + lev(bed, -11)
    save(name, mono_low(shape2(y, [(40, -30), (90, -4), (180, 0), (3000, 0), (8000, -3), (12000, -9), (17000, -28)])))

def rain_roof(name):
    r = rng(name); d = 16; n = SR * d; cur = np.exp(.28 * wander(r, d, .25) + .16 * wander(r, d, 1.3)); P = lambda k, w=1: r.choice([-w, w], k) * r.uniform(0, 1, k) ** .5
    s = when(r, n, 420, cur); drum = scatter(n, [knock(r, 120, 420, 900, 1.2) for _ in range(130)], s, loud(r, len(s), .75), P(len(s)))
    s = when(r, n, 34, cur); hits = scatter(n, [knock(r, 130, 380, 1700, 1.5) for _ in range(120)], s, loud(r, len(s), .7), P(len(s), .8))
    bed = sheets(r, shape2(noise2(r, d), [(40, -14), (90, -2), (220, 0), (500, -5), (1200, -15), (3000, -28), (7000, -46), (15000, -70)]), d, 2.2)
    y = lev(drum, -4) + lev(hits, -6) + lev(bed, -6)
    s = when(r, n, .8); drip = scatter(n, [plip(r, 520, 1300) for _ in range(20)], s, loud(r, len(s), .4), P(len(s), .7)); y += lev(drip, -29)
    x = t(.45); w = sum(lp(r.normal(size=(2, len(x))), f).T * np.exp(-x * k)[:, None] * g for f, k, g in ((700, 16, 1), (2200, 32, .5))); X = [sf.rfft(y[:, c]) * sf.rfft(w[:, c], n) for c in (0, 1)]
    y = y + lev(np.stack([sf.irfft(v, n) for v in X], 1), -7); save(name, mono_low(shape2(y, [(30, -30), (70, -5), (130, 0), (900, 0), (2500, -4), (6000, -12), (12000, -30), (18000, -50)])))

# ---------------------------------------------------------------- wind
CS = np.geomspace(45, 11000, 13)
def wind(r, x, d, v, fc=260, slope=1.25, power=2.2, detail=1.0):
    """Turbulence: level climbs with speed, and so does the corner of the spectrum, so gusts open up instead of only getting louder. Eddies shake the bands, small ones faster."""
    y = np.zeros(len(x)); lv = np.maximum(v, .05)
    for c, b in zip(CS, bands(x, CS)): y += b * lv ** power * (1 + (c / (fc * lv)) ** 2) ** (-slope / 2) * 10 ** (detail * (1.3 * wander(r, d, .25 * (c / 100) ** .3) + 1.0 * wander(r, d, 1.1 * (c / 100) ** .45)) / 20)
    return y
def airy(r, d, f, bw, loop=True):
    """Noise that has been squeezed around a moving pitch f: a whistle made of breath. bw is its width in Hz, so it has no steady tone in it."""
    n = len(f); F = np.fft.fftfreq(n, 1 / SR); y = 0
    for b, g in ((bw, 1), (bw * 2.6, .75)): z = sf.ifft((r.normal(size=n) + 1j * r.normal(size=n)) * np.exp(-.5 * (F / b) ** 2)); y = y + g * z / np.std(z)
    ph = np.cumsum(f) / SR; ph += (np.round(ph[-1]) - ph[-1]) * np.arange(1, n + 1) / n; return (y * np.exp(2j * np.pi * ph)).real

def speed(r, d, a=.2): v = a * .8 * wander(r, d, .13) + a * .6 * wander(r, d, .3) + a * .4 * wander(r, d, .8); return np.exp(1.3 * a * np.tanh(v / (1.3 * a)))    # bounded: a loop with a hole or a roar in it gives itself away
def wind_low(name):
    r = rng(name); d = 24; com = speed(r, d, .15); y = np.stack([wind(r, r.normal(size=SR * d), d, com * speed(r, d, .09), 260, 1.3, 1.7) for _ in '12'], 1)
    save(name, mono_low(shape2(y, [(25, -30), (45, -8), (80, -4), (160, 0), (500, 0), (1500, -3), (5000, -8), (11000, -20), (17000, -40)])))
def wind_howl(name):
    r = rng(name); d = 24; com = speed(r, d, .15); y = lev(np.stack([wind(r, r.normal(size=SR * d), d, com * speed(r, d, .1), 420, 1.3, 1.8) for _ in '12'], 1), -7); v = np.zeros_like(y)
    for f0, p in ((265, -.2), (350, .7), (440, -.8), (560, .3), (720, -.45), (900, .85), (1180, -.05), (1500, -.9)):
        w = com * speed(r, d, .2); f = f0 * w ** .75 * np.exp(.035 * wander(r, d, 2.2)); g = 10 ** (np.clip(7 * wander(r, d, .22) + 2.5 * wander(r, d, 1.3) - 4, -40, 8) / 20) * w ** 1.6 * (400 / f0) ** .55
        a = airy(r, d, f, 26 + f0 * .075) * g; b = airy(r, d, f * 1.03, 30 + f0 * .09) * g; q = (p + 1) * np.pi / 4; v += np.stack([a * np.cos(q) + .3 * b, a * np.sin(q) + .3 * b], 1)
    y = y + lev(v, -5); save(name, mono_low(shape2(y, [(30, -30), (60, -8), (150, -2), (400, 0), (3000, -2), (7000, -8), (12000, -20), (17000, -40)])))
def wind_inside(name):
    r = rng(name); d = 24; com = speed(r, d, .15); y = lev(np.stack([wind(r, r.normal(size=SR * d), d, com * speed(r, d, .08), 130, 1.8, 1.8) for _ in '12'], 1), -4); v = np.zeros_like(y)
    for f0, p in ((112, 0), (158, -.4), (215, .5), (300, -.7), (410, .6)):
        w = com * speed(r, d, .16); f = f0 * w ** .5 * np.exp(.03 * wander(r, d, 1.2)); g = 10 ** (np.clip(4.5 * wander(r, d, .2) + 2 * wander(r, d, .9) - 2, -30, 7) / 20) * w ** 1.4 * (150 / f0) ** .6
        q = (p + 1) * np.pi / 4; v += np.stack([airy(r, d, f, 14 + f0 * .1) * g * np.cos(q), airy(r, d, f, 14 + f0 * .1) * g * np.sin(q)], 1)
    y = y + lev(v, -4); save(name, mono_low(shape2(y, [(25, -26), (45, -7), (90, -2), (200, 0), (600, -3), (1500, -10), (4000, -28), (12000, -60)]), 170))
def wind_gust(name):
    r = rng(name); d = 5; x = t(d); k = int(name[-1]) - 1; pk = (2.0, 1.75, 2.25, 1.95)[k] ; rise = (.85, .65, 1.0, .75)[k]; fall = (.95, 1.15, .8, .9)[k]
    v = np.where(x < pk, np.exp(-.5 * np.abs((x - pk) / rise) ** 1.7), np.exp(-.5 * np.abs((x - pk) / fall) ** 1.5))
    for s, g, w in ((pk + r.uniform(.6, 1), r.uniform(.08, .2), .28), (pk - r.uniform(.5, .9), r.uniform(.1, .25), .22)): v = v + g * np.exp(-.5 * ((x - s) / w) ** 2)   # second push and forerunner
    v = v * np.exp(.06 * wander(r, d, 1.6) + .04 * wander(r, d, 5)) + .05; y = lev(wind(r, r.normal(size=len(x)), d, v, 480, 1.25, 1.6, 1.0), -4)
    for f0 in np.array([240, 390, 620]) * r.uniform(.85, 1.18, 3): f = f0 * (.62 + .45 * v) * np.exp(.03 * wander(r, d, 3)); y += lev(airy(r, d, f, 24 + f0 * .1) * v ** 2.4 * 10 ** (2.5 * wander(r, d, 1.5) / 20), -13 - f0 / 200)
    y *= sm(x, 0, .35) * (1 - sm(x, 3.9, 5)); save(name, shape(y, [(30, -30), (55, -9), (120, -2), (300, 0), (2500, -2), (6000, -7), (11000, -18), (17000, -40)]))

# ---------------------------------------------------------------- thunder
AIR = ([20, 125, 250, 500, 1000, 2000, 4000, 8000, 16000], [.03, .4, 1.1, 2.8, 5, 9, 23, 77, 260])       # air absorption, dB per km
def causal(H):
    """Minimum phase version of a magnitude response, so that nothing sounds before its shock front."""
    n = 2 * (len(H) - 1); c = sf.irfft(np.log(np.maximum(H, 1e-7)), n); c[1:n // 2] *= 2; c[n // 2 + 1:] = 0; return np.exp(sf.rfft(c))
def crooked(r, p, step, rough):
    """Adds kinks at every scale to a polyline by halving, until the pieces are step metres long."""
    while np.max(np.linalg.norm(np.diff(p, axis=0), axis=1)) > step:
        a, b = p[:-1], p[1:]; L = np.linalg.norm(b - a, axis=1, keepdims=True); m = (a + b) / 2 + r.normal(size=a.shape) * L * rough; q = np.empty((len(p) * 2 - 1, 3)); q[::2] = p; q[1::2] = m; p = q
    return p
def bolt(r, plan, step):
    """The channel. plan is a list of (range from listener in m, metres travelled sideways): stretches of nearly equal range arrive together and make a peal, stretches that run away roll."""
    az = r.uniform(-.3, .3); el = 0.; P = []; last = plan[0][0]
    for R, side in plan:
        turn = side / R * r.choice([-1, 1]); az += turn * .8; el = np.clip(el + abs(turn) * .5 + (R - last) / R * .5, 0, 1.25); last = R; P.append([R * np.cos(el) * np.cos(az), R * np.cos(el) * np.sin(az), R * np.sin(el) + 3])
    main = crooked(r, np.array(P), step, .1); out = [(main, 1.0)]
    for _ in range(r.integers(9, 14)):
        i = int(len(main) * r.beta(1, 1.5) * .95); a = main[i]; L = r.uniform(.08, .3) * plan[-1][0] * .5; u = r.normal(size=3); u /= np.linalg.norm(u); e = a + u * L; e[2] = abs(e[2]); out.append((crooked(r, np.array([a, e]), step, .13), r.uniform(.2, .5)))
    return out
def nwave(T, rise):
    """Shock, linear fall through zero, second shock. rise softens both fronts."""
    x = np.arange(int(SR * (T + 12 * rise) + 8)) / SR - 3 * rise; s = lambda u: .5 * (1 + np.tanh(u / rise)); return s(x) * (1 - s(x - T)) * (1 - 2 * x / T)
def thunder(r, d, plan, T, lead, air, spread, step, strokes):
    """Sums the N-waves of every bit of channel: time by distance, dulled by the air it crossed, with the sea's mirror image, later return strokes, and the echoes of cloud and swell."""
    n = int(SR * d); m = sf.next_fast_len(n + SR, real=True); f = np.maximum(sf.rfftfreq(m, 1 / SR), 1); loss = np.interp(np.log(f), np.log(AIR[0]), AIR[1]); Y = np.zeros(len(f), complex); R0 = None
    ed = np.geomspace(plan[0][0] * .6, plan[-1][0] * 2.2, 11); FAT = (.5, .68, .88, 1.15, 1.5, 2.0); parts = bolt(r, plan, step); lo = np.linalg.norm(parts[0][0], axis=1).min()
    for p, e in parts:
        L = np.linalg.norm(np.diff(p, axis=0), axis=1); k = int(np.clip(L.sum() * 12, 2000, 400000)); u = np.sort(r.uniform(0, L.sum(), k)); c = np.r_[0, np.cumsum(L)]; q = np.stack([np.interp(u, c, p[:, j]) for j in range(3)], 1)
        fat = np.repeat(r.integers(0, len(FAT), k // 60 + 1), 60)[:k]                                                  # and so is its width: one shock length throughout would ring at one pitch
        glow = np.interp(u, np.linspace(0, L.sum(), 40), np.exp(r.normal(size=40) * .35)) * L.sum() / k * e                                 # energy is uneven along the channel
        R = np.linalg.norm(q, axis=1); bounce = np.sqrt(q[:, 0] ** 2 + q[:, 1] ** 2 + (q[:, 2] + 7 + r.normal(size=k) * .6) ** 2) + .4       # reflection off a rough sea
        for a, b in zip(ed[:-1], ed[1:]):
            w = (R >= a) & (R < b)
            if not w.any(): continue
            mid = np.sqrt(a * b); dull = causal(10 ** (-loss * mid / 1000 * air / 20)); S = 0
            for v, wide in enumerate(FAT):
                z = w & (fat == v); tr = np.zeros(m)
                for lag, sg in ((0, 1), *strokes):
                    sg, lag = sg * (r.uniform(.6, 1.2) if lag else 1), lag * r.uniform(.93, 1.07)
                    for Q, g in ((R, 1), (bounce, .5)): i = ((Q[z] - lo) / C + lead + lag) * SR; ok = (i < m) & (i >= 0); tr += np.bincount(i[ok].astype(int), (glow[z] * sg * g * (R[z] / lo) ** -spread)[ok], m)
                S = S + sf.rfft(tr) * sf.rfft(nwave(T * wide * e ** .5 * (mid / 100) ** .12, 4e-5 + mid * 2.5e-8) / wide ** .5, m)
            Y += S * dull
    Y *= causal((np.clip(f, 40, 6000) / 100) ** .5)                                       # a line of point shocks adds up 3 dB per octave too dull: give it back
    return sf.irfft(Y, m)[:n], (Y, m)
def rolling(r, Ym, d, T60, dark, lumps):
    """Echoes from cloud base, squall fronts and swell: a dense tail that loses its top as it goes and comes back in uneven waves."""
    Y, m = Ym; n = int(SR * d); x = t(d); h = np.zeros(n)
    for fc, k in ((dark, 1.7), (dark * .45, 1.15), (dark * .2, .85)): h += lp(r.normal(size=n), fc) * np.exp(-x * 6.9 / T60 * k) * np.sqrt(SR / 2 / fc) * .6
    e = .35 + sum(r.uniform(.6, 1.6) * np.exp(-.5 * ((x - s) / w) ** 2) for s, w in zip(np.cumsum(r.uniform(.4, 1.3, lumps)), r.uniform(.08, .3, lumps))); return sf.irfft(Y * sf.rfft(h * e * sm(x, .02, .12), m), m)[:n]
def follow(y, win):
    k = int(SR * win); e = np.sqrt(np.maximum(sf.irfft(sf.rfft(y ** 2, 2 * len(y)) * np.conj(sf.rfft(np.ones(k) / k, 2 * len(y))), 2 * len(y))[:len(y)], 0)); e = np.r_[np.full(k // 2, e[0]), e][:len(y)]; return e + e.max() * .004
def level_out(y, a, peal=.35):
    """Gentle levelling of the long fall, so the rumble is heard in a game and not only the first crack, while each peal stands a little prouder of the roll around it."""
    e = follow(y, .9); q = follow(y, .09); return y * (e / e.max()) ** -a * np.clip(q / e, .2, 2.5) ** peal
def finish(name, y, d, eq, a, hot, tail, level=None):
    x = t(d); y = level_out(hp(y, 28), a) * sm(x, 0, .02); m = sf.next_fast_len(len(y) + SR, real=True); y = sf.irfft(sf.rfft(y, m) * causal(10 ** (np.interp(np.log(np.maximum(sf.rfftfreq(m, 1 / SR), 1)), np.log([p[0] for p in eq]), [p[1] for p in eq]) / 20)), m)[:len(x)]
    y = y / np.max(np.abs(y)); y = np.tanh(y * hot) / np.tanh(hot); save(name, y * (1 - sm(x, d * tail, d)), level)

NEAR = ([(55, 0), (75, 90), (190, 160), (230, 260), (520, 200), (560, 380), (960, 300), (1010, 460), (1500, 400), (1950, 300)],
        [(70, 0), (80, 120), (330, 180), (360, 320), (700, 260), (1150, 300), (1190, 520), (1800, 300), (2050, 200)],
        [(45, 0), (95, 60), (120, 150), (400, 200), (820, 260), (850, 480), (1300, 300), (1340, 420), (1900, 300)])
MID = ([(700, 0), (740, 330), (1150, 260), (1190, 420), (1750, 300), (1800, 600), (2500, 400), (2560, 600), (3300, 300)],
       [(620, 0), (900, 260), (940, 440), (1500, 300), (2050, 300), (2100, 700), (2800, 400), (3200, 500)],
       [(800, 0), (830, 420), (1400, 300), (1450, 300), (1900, 300), (1940, 560), (2700, 500), (3400, 400)])
FAR = ([(4200, 0), (4600, 600), (4700, 1100), (5400, 700), (5480, 1300), (6400, 900), (7100, 700)],
       [(4000, 0), (4080, 900), (4900, 700), (5600, 700), (5700, 1500), (6900, 700)],
       [(4500, 0), (5200, 700), (5290, 1500), (6100, 800), (6180, 1000), (7300, 900)],
       [(4300, 0), (4500, 700), (5000, 500), (5060, 900), (5700, 700), (5780, 900), (6500, 600), (6560, 900), (7500, 700)])
def tear(r, n, lead):
    """The rip before the blow: hundreds of tiny shocks from the leaders feeling their way down, crowding together as the channel closes."""
    k = r.integers(420, 620); s = lead * (1 - r.beta(1, 2.6, k)) + r.normal(size=k) * .002; s = np.r_[s, lead + r.exponential(.09, 500)]; g = loud(r, len(s), .9) * np.where(s < lead, .12 + .88 * (np.clip(s, 0, lead) / lead) ** 2, np.exp(-(s - lead) / .11))
    return scatter(n, [nwave(np.exp(r.uniform(np.log(.00018), np.log(.0016))), 2.5e-5) for _ in range(40)], np.maximum(s, .001) * SR, g * r.choice([-1, 1], len(s)), loop=False)
def thunder_near(name):
    r = rng(name); d = 7; k = int(name[-1]) - 1; lead = (.12, .07, .15)[k]; y, Y = thunder(r, d, NEAR[k], .0055, lead, 1.0, .75, 2.5, [(.047, .7), (.112, .5)][:1 + k % 2])
    w = rolling(r, Y, d, 6, 1400, 6); y = y / np.max(np.abs(y)); w = w / np.max(np.abs(w)); z = tear(r, len(y), lead); z = z / np.max(np.abs(z)); x = t(d)
    blow = lp(r.normal(size=len(x)), 170) * sm(x, lead, lead + .012) * np.exp(-np.maximum(x - lead, 0) / .22); blow /= np.max(np.abs(blow))
    finish(name, y + .22 * w + .5 * z + .5 * blow, d, [(25, -20), (45, -7), (80, 0), (300, 2), (900, 3), (2500, 4), (5000, 2), (9000, -3), (15000, -15)], .62, 4, .72, -1.6)
def thunder_mid(name):
    r = rng(name); d = 9; k = int(name[-1]) - 1; y, Y = thunder(r, d, MID[k], .0075, .03, 2.0, .9, 5, [(.061, .6), (.15, .45), (.21, .3)][:1 + k])
    w = rolling(r, Y, d, 8, 700, 8); y = y / np.max(np.abs(y)); w = w / np.max(np.abs(w)); y *= .35 + .65 * sm(t(d), 0, .09)
    finish(name, y + .35 * w, d, [(25, -20), (45, -8), (85, 0), (250, 3), (700, 3), (2000, -2), (5000, -14), (12000, -40)], .4, 1.5, .7)
def thunder_far(name):
    r = rng(name); d = 11; k = int(name[-1]) - 1; y, Y = thunder(r, d, FAR[k], .009, .05, 3.0, 1.0, 12, [(.07, .6), (.19, .5)][:1 + k % 2])
    w = rolling(r, Y, d, 10, 300, 9); y = y / np.max(np.abs(y)); w = w / np.max(np.abs(w)); y = (y + .6 * w) * (.15 + .85 * sm(t(d), 0, .5 + .2 * k))
    finish(name, y, d, [(25, -22), (45, -10), (80, 0), (170, 7), (250, 6), (400, -4), (800, -26), (3000, -70)], .3, 1.3, .66)

def lightning_charge(name):
    """Corona: single snaps at first, then avalanches of them, over a rising breath of ionised air."""
    r = rng(name); d = 2.6; n = int(SR * d); x = t(d); k = int(name[-1]) - 1; u = x / d; cur = .015 + u ** (2.4, 1.9)[k] * np.exp(.35 * wander(r, d, 5, False)); ch = lambda a, b: np.exp(r.uniform(np.log(a), np.log(b)))
    def snap(a, b): f = ch(a, b); y = t(.012); return (np.sin(2 * np.pi * f * y + r.uniform(0, 6)) * np.exp(-y * f / r.uniform(.8, 2)) + r.normal(size=len(y)) * np.exp(-y / r.uniform(.0002, .0009)) * .6) * np.minimum(1, y / .00008)
    y = 0
    for i, (a, b) in enumerate(((500, 2200), (1100, 5000), (2200, 9500))): s = when(r, n, 210, cur * np.exp((i - 1) * 2.4 * (u - .6))); y = y + scatter(n, [snap(a, b) for _ in range(40)], s, loud(r, len(s), 1.0) * (.35 + .65 * u[s.astype(int)]), loop=False)
    seeds = when(r, n, 11, cur); s = np.concatenate([a + np.cumsum(r.exponential(r.uniform(.0012, .005), r.integers(8, 40))) * SR for a in seeds]); s = s[s < n - 1]; r.shuffle(s)
    arc = scatter(n, [snap(900, 6500) for _ in range(40)], s, loud(r, len(s), .8) * (.3 + .7 * u[s.astype(int)]), loop=False)
    fizz = hp(lp(r.normal(size=n), 7500), 1300) * cur * (.35 + np.abs(lp(r.normal(size=n), 45)) * 14); air = airy(r, d, 170 * 2 ** (1.5 * u ** 1.5), 70) * u ** 1.6
    y = lev(y, -3) + lev(arc, -7) + lev(fizz, -10) + lev(air, -14); y = shape(np.r_[y, np.zeros(SR // 5)], [(60, -30), (140, -4), (400, 0), (2500, 0), (4000, -3), (6000, -4), (10000, -9), (16000, -24)])[:n]
    y = y / np.max(np.abs(y)); save(name, np.tanh(y * 2) * sm(x, 0, .02))

if __name__ == '__main__':
    from lib import MANIFEST
    todo = [e if m['takes'] == 1 else f'{e}_{i + 1}' for e, m in MANIFEST.items() if m['owner'] == 'storm' for i in range(m['takes'])]; ask = sys.argv[1:]
    for q in todo:
        ev = q if q in MANIFEST else q.rsplit('_', 1)[0]
        if not ask or q in ask or ev in ask: globals()[ev](q); print(q, flush=True)
