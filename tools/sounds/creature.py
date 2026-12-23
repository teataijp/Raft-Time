#!/usr/bin/env python3
"""The Leviathan: voice (roar, warning, call), body in water (splash) and jaws (bite). Everything is synthesised.

The voice is a source and filter model, not an oscillator. Each throat is a train of separate glottal pulses, each with its own
length, strength, closing speed and sometimes a second flap. Breath is noise let through by the same pulses. Both pass through
the moving resonances of a vocal tract several metres long, then a chest, then open sea.
Run: python3 tools/sounds/creature.py [names]"""
import sys
import numpy as np
from scipy.interpolate import PchipInterpolator
from scipy.ndimage import maximum_filter1d
from scipy.signal import fftconvolve
import lib as L
SR = L.SR

def curve(d, pts):
    """Smooth control curve through (seconds, value) points; holds the end values."""
    x, y = zip(*pts); u = L.t(d); return PchipInterpolator(x, y)(np.clip(u, x[0], x[-1]))
def unit(x): return x / (np.sqrt(np.mean(x ** 2)) + 1e-12)
def slow(r, d, hz): return L.wander(r, d + 1, hz)[:int(SR * d)]                                 # not circular: ends differ
def limit(x, ratio, ms=9):
    """Look-ahead gain riding: lowers peaks above ratio * peak without bending the wave, so it adds no buzz."""
    n = int(SR * ms / 1000) | 1; thr = ratio * np.max(np.abs(x)); e = maximum_filter1d(np.abs(x), 2 * n + 1); g = np.minimum(1, thr / (e + 1e-12))
    w = np.hanning(n + 2)[1:-1]; return x * np.convolve(np.pad(g, n // 2, 'edge'), w / w.sum(), 'valid')

def settle(x, target):
    """Same size every take: finds the gain riding that puts the loudest 0.4 s at target dB below the peak."""
    lo, hi = .25, 1.; n = int(SR * .4)
    for _ in range(9):
        m = (lo + hi) / 2; y = limit(x, m, 6); w = np.cumsum(np.concatenate([[0], y ** 2])); v = L.db(np.sqrt(np.max(w[n:] - w[:-n]) / n) / np.max(np.abs(y)))
        lo, hi = (lo, m) if v < target else (m, hi)
    return y

# ---- voice ----
def glottis(r, d, f0, amp, chaos, jitter=.03, shimmer=.16, sub=.3, close=(.0035, .007)):
    """One throat. Returns (pulses, gate): the pressure pulses, and the opening that lets breath through.
    chaos (0..1 curve) adds jitter, period doubling and second flaps, as in a real roar."""
    n = int(SR * d); y = np.zeros(n + SR); gate = np.zeros(n + SR); s, k, drift, alt = r.random() * .02, 0, 0., 0.
    while s < d - .01:
        i = int(s * SR); c = chaos[i]; a = amp[i]; T = 1 / f0[i]
        drift = .8 * drift + r.normal() * jitter * (.5 + 1.6 * c); alt = np.clip(.93 * alt + r.normal() * .22, -1, 1)
        flip = (1 if k % 2 else -1) * alt * sub * (.25 + c)                                      # period doubling that comes and goes
        T *= np.clip(1 + drift + .45 * flip, .55, 1.8); g = a * max(.08, 1 + flip + r.normal() * shimmer * (.6 + c))
        if a > .003:
            op = T * r.uniform(.42, .62); cl = r.uniform(*close) * (1.5 - .5 * min(1, a)); no, nc = max(8, int(op * SR)), max(8, int(min(cl, op * .9) * SR))
            up = np.sin(np.linspace(0, np.pi, no)) ** 2 / no; dn = np.sin(np.linspace(0, np.pi, nc)) ** 2 / nc   # flow rises slowly, stops fast, both with soft edges
            p = np.zeros(no + nc); p[:no] += up; p[no - nc // 3:no - nc // 3 + nc] -= dn; p -= p.mean() * np.hanning(len(p)) * 2
            y[i:i + len(p)] += p * g * nc
            if r.random() < .15 + .5 * c:
                j = i + int(T * SR * r.uniform(.25, .8)); q = np.hanning(int(SR * r.uniform(.003, .009))); q = q * np.sin(np.linspace(0, 2 * np.pi, len(q))); y[j:j + len(q)] -= q * g * r.uniform(.15, .6)
            w = np.hanning(int((op + cl) * SR * 1.25)) ** .8; gate[i:i + len(w)] += w * g
        s += T; k += 1
    return y[:n], gate[:n]
def tract(x, formants, size=4096, hop=512):
    """Moving vocal tract. formants: list of (Hz curve, bandwidth Hz, gain). Complex resonances, so they ring after each pulse as a body does."""
    n = len(x); p = np.concatenate([np.zeros(size), x, np.zeros(size)]); w = np.hanning(size + 1)[:-1]; m = (len(p) - size) // hop; out = np.zeros(len(p) + size)
    f = np.maximum(np.fft.rfftfreq(2 * size, 1 / SR), 1)[None]
    for b in range(0, m, 64):
        i = np.arange(b, min(b + 64, m)); X = np.fft.rfft(p[i[:, None] * hop + np.arange(size)] * w, 2 * size, axis=1); c = np.clip(i * hop - size // 2, 0, n - 1); H = 0
        for k, (F, bw, g) in enumerate(formants):
            Fc = np.broadcast_to(F, n)[c][:, None]; gc = np.broadcast_to(g, n)[c][:, None]; H = H + (-1) ** k * gc / (1 + 1j * (f * f - Fc * Fc) / (bw * f))
        Y = np.fft.irfft(X * H, 2 * size, axis=1)
        for a, q in zip(i, Y): out[a * hop:a * hop + 2 * size] += q
    return out[size:size + n] * hop / size * 2
def sea(r, x, d, tail=2.6, mix=.35, dark=1800, scatter=70):
    """Open water: scattered echoes off moving swell, then a long, dark, dense tail. No walls, so no room ring."""
    n = int(SR * tail); u = np.arange(n) / SR; h = np.zeros(n)
    s = .018 + r.random(scatter) ** 1.6 * .75; h[(s * SR).astype(int)] += r.normal(size=scatter) * np.exp(-s * 3.2); h = L.lp(h, dark * 1.5, 1); h /= np.sqrt(np.sum(h ** 2))
    a = L.lp(r.normal(size=n), dark, 1) * np.exp(-u * 6 / tail) * L.sm(u, .02, .3); b = L.lp(r.normal(size=n), 380) * np.exp(-u * 4.2 / tail) * L.sm(u, .03, .4)
    h = h * .7 + a / np.sqrt(np.sum(a ** 2)) * .6 + b / np.sqrt(np.sum(b ** 2)) * .7; h *= 1 - L.sm(u, tail * .75, tail)
    m = int(SR * d); y = np.zeros(m); L.at(y, x, 0); w = fftconvolve(L.hp(y, 45), h)[:m]; i = np.arange(m)
    w = sum(np.interp(i - SR * .012 - SR * .0035 * slow(r, d, .7), i, w) for _ in range(3)) / 1.9; return y + w * mix       # the swell moves the echoes, so no pitch hangs in the tail

# ---- water and flesh ----
def bubbles(r, d, times, radius, gain, rise=.12, damp=1.0):
    """Swarm of bubbles: damped sines near 3.26 / radius Hz that rise as they reach the surface."""
    y = np.zeros(int(SR * d))
    for s, a, g in zip(times, radius, gain):
        f = 3.26 / a; k = (.014 * f + 7 + 1.1e-5 * f * f) * damp; u = np.arange(int(SR * min(.35, 5 / k))) / SR
        if 0 <= s < d: L.at(y, np.sin(2 * np.pi * f * u * (1 + rise * u * k * .25)) * np.exp(-u * k) * np.minimum(1, u * f * 1.2), s, g)
    return y
def flaps(r, d, times, gains, lo=140, hi=900):
    """Wet folds slapping open: a short dull burst with a couple of small bubbles behind it."""
    y = np.zeros(int(SR * d))
    for s, g in zip(times, gains):
        if not 0 <= s < d - .02: continue
        k = r.uniform(.018, .06); u = L.t(k * 3); c = np.exp(r.uniform(np.log(lo), np.log(hi))); b = L.bp(r.normal(size=len(u)), c * .6, c * 1.5, 2) * (1 - np.exp(-u * 700)) ** 2 * np.exp(-u / k * 2.2)
        L.at(y, b / (np.std(b) + 1e-9), s, g * .5)
        for _ in range(r.integers(1, 4)): L.at(y, bubbles(r, .12, [0], [3.26 / r.uniform(260, 1100)], [1.]), min(d - .02, s + r.random() * .05), g * r.uniform(.2, .7))
    return y
def swell_noise(r, d, pts, colour, e): return L.shape(L.noise(r, d, colour), pts) * e

def roar(name):
    k = int(name[-1]); r = L.rng(name); d = 8.; u = L.t(d)
    # what the animal does in each take: one long bellow; two heaves; a rise that breaks apart
    P = {1: dict(f=[(0, 31), (.5, 44), (1.3, 57), (2.6, 50), (3.9, 36), (5.2, 23)], a=[(0, 0), (.12, .1), (.45, .5), (1.1, 1), (2.7, .9), (3.8, .5), (4.9, .14), (5.4, 0)], o=[(0, .05), (.7, .6), (1.4, 1), (2.8, .8), (4.2, .3), (5.4, .05)], c=[(0, .7), (.6, .3), (1.5, .8), (2.6, .45), (4, .8), (5.3, 1)]),
         2: dict(f=[(0, 36), (.35, 50), (.95, 46), (1.45, 34), (1.95, 53), (2.7, 60), (3.8, 41), (5.1, 25)], a=[(0, 0), (.08, .15), (.35, .8), (.85, .7), (1.4, .16), (1.8, .75), (2.4, 1), (3.5, .7), (4.6, .2), (5.3, 0)], o=[(0, .1), (.4, .65), (.9, .5), (1.4, .1), (2.1, .85), (2.7, 1), (4, .35), (5.3, .05)], c=[(0, .8), (.5, .5), (1.4, 1), (2, .4), (2.8, .9), (4.2, .7), (5.2, 1)]),
         3: dict(f=[(0, 26), (.8, 33), (1.8, 49), (2.7, 66), (3.2, 47), (4.2, 39), (5.5, 21)], a=[(0, 0), (.15, .22), (.8, .5), (1.9, .85), (2.7, 1), (3.3, .72), (4.1, .6), (5, .16), (5.6, 0)], o=[(0, .02), (1, .25), (2, .7), (2.8, 1), (3.5, .7), (4.6, .3), (5.6, .02)], c=[(0, 1), (.9, .7), (1.9, .35), (2.8, 1), (3.6, .9), (5.5, 1)])}[k]
    f0, a, o, c = (curve(d, P[q]) for q in 'faoc'); a = a * np.clip(1 + .13 * slow(r, d, 5) + .1 * slow(r, d, 11), .3, 2); f0 = f0 * 1.4 * (1 + .03 * slow(r, d, 3)); c = c * np.clip(.62 + .3 * slow(r, d, 1.6), .1, 1.2)
    voice = np.zeros(len(u)); gate = np.zeros(len(u))
    for ratio, g in ((1, 1.), (1.035, .42), (.505, .5)):                                       # three throats, never quite together, one an octave under
        p, q = glottis(r, d, f0 * ratio * (1 + .012 * slow(r, d, 1.3)), a * np.clip(1 + .25 * slow(r, d, 2), .2, 2), c, jitter=.02, close=(.0022, .0042)); voice += p * g; gate += q * g
    tear, tq = glottis(r, d, f0 * 3.7 * (1 + .09 * slow(r, d, 5)), a * L.sm(o, .45, 1), np.clip(c + .4, 0, 1), jitter=.075, shimmer=.4, sub=.45, close=(.0012, .0026))  # the strained top, near noise
    gate = gate / (np.percentile(gate, 98) + 1e-9); breath = L.noise(r, d, .55) * (gate * .85 + a * .22)
    m = 1 + .035 * slow(r, d, 2.5)
    F = [((85 + 95 * o) * m, 60, .8), ((210 + 330 * o) * m, 100, 1.9), ((430 + 520 * o) / m, 160, 1.2 + 1.8 * o), ((900 + 650 * o) * m, 270, .5 + 1.4 * o), ((1700 + 700 * o) / m, 420, .1 + .45 * o), ((2900 + 400 * o), 800, .04 + .2 * o)]   # a jaw opening: everything climbs and brightens
    v = unit(tract(unit(voice), F)); b = unit(tract(unit(breath), [(q[0] * 1.04, q[1] * 1.5, q[2] * z) for q, z in zip(F, (.7, 1, 1.15, 1.2, 1.2, 1.1))])); h = unit(tract(unit(tear) + .5 * unit(L.noise(r, d, .3) * tq), [(q[0], q[1] * 1.2, z) for q, z in zip(F[2:], (.8, 1, .55, .2))]))
    chest = unit(tract(unit(voice) + .3 * unit(breath), [(58 + 5 * o, 26, 1), (91, 30, .8), (137, 45, .5)]))
    end = P['a'][-1][0]; ts = np.concatenate([r.random(7) * .5, end - 1.5 + r.random(16) * 2]); wet = flaps(r, d, ts, r.uniform(.25, 1, len(ts)))
    sigh = swell_noise(r, d, [(60, -18), (180, -3), (420, 0), (900, -5), (2200, -14), (7000, -32)], .8, curve(d, [(0, 0), (end - 1.6, 0), (end - .5, 1), (end + .3, .5), (end + 1.4, 0)]) * np.clip(1 + .3 * slow(r, d, 7), 0, 2))
    n = 260; ts = r.uniform(.4, 6.8, n); drips = bubbles(r, d, ts, 3.26 / np.exp(r.normal(np.log(1100), .5, n)), r.exponential(1, n) * np.interp(ts, [.4, 2, 5, 6.8], [.3, 1, .5, .05]))
    y = v * 1.1 + b * .42 + h * .34 + chest * .42 + wet * .16 + sigh * .13 + drips * .035
    y = limit(y, .5); y = sea(r, y, d, 3.0, .34, 1700); return L.hp(y, 26) * (1 - L.sm(u, 6.6, 7.95))

def warning(name):
    k = int(name[-1]); r = L.rng(name); d = 4.; u = L.t(d)
    f, a = {1: ([(0, 40), (1.2, 52), (2.3, 78), (2.9, 70), (3.3, 58)], [(0, 0), (.5, .3), (1.5, .7), (2.4, 1), (2.9, .5), (3.4, 0)]),
            2: ([(0, 58), (.7, 47), (1.6, 60), (2.5, 88), (3.2, 80)], [(0, 0), (.35, .4), (.9, .42), (1.8, .8), (2.6, 1), (3.0, .4), (3.4, 0)]),
            3: ([(0, 35), (1.6, 41), (2.4, 63), (3.0, 71), (3.4, 50)], [(0, 0), (.7, .4), (1.8, .75), (2.6, 1), (3.1, .45), (3.5, 0)])}[k]
    f0 = curve(d, f) * (1 + .02 * slow(r, d, 4)); a = curve(d, a) * np.clip(1 + .12 * slow(r, d, 5), .3, 2); c = np.clip(.3 + .2 * slow(r, d, 2), 0, .8); v = np.zeros(len(u)); g = np.zeros(len(u))
    for ratio, z in ((1, 1.), (1.04, .7), (1.52, .22)): p, q = glottis(r, d, f0 * ratio * (1 + .015 * slow(r, d, 1.5)), a, c, jitter=.02, shimmer=.12, sub=.22, close=(.006, .011)); v += p * z; g += q * z
    o = a; F = [(90 + 60 * o, 55, 1.), (180 + 200 * o, 80, 1.1), (370 + 270 * o, 130, 1.1), (720 + 180 * o, 220, .22)]
    v = unit(tract(unit(v), F)); b = unit(tract(unit(L.noise(r, d, 1.) * (g / g.max() + a * .3)), F))
    push = swell_noise(r, d, [(28, -14), (55, 0), (130, -2), (320, -9), (900, -24), (4000, -50)], 1., curve(d, [(0, 0), (1.2, .35), (2.6, 1), (3.1, .5), (4, 0)]) * np.clip(1 + .2 * slow(r, d, 4), 0, 2))   # water shoved ahead of it
    n = 420; ts = 4 * r.beta(3.2, 1.9, n) - .1; bub = bubbles(r, d, ts, 3.26 / np.exp(r.normal(np.log(360), .45, n)), r.exponential(1, n), .2)
    y = v + b * .4 + unit(push) * .42 + unit(bub) * .22; y = L.lp(y, 950, 1); y = sea(r, limit(y, .55), d, 1.8, .4, 700); return L.hp(y, 28) * (1 - L.sm(u, 3.1, 3.97))

def call(name):
    k = int(name[-1]); r = L.rng(name); d = 9.; u = L.t(d)
    f, a = {1: ([(0, 92), (1.4, 128), (2.6, 119), (4.6, 74)], [(0, 0), (1.3, .8), (2.2, 1), (3.6, .5), (4.9, 0)]),
            2: ([(0, 141), (1., 124), (2.1, 88), (2.8, 84), (3.7, 109), (5.4, 71)], [(0, 0), (.8, .8), (1.9, .55), (2.6, .16), (3.6, .85), (4.5, .5), (5.6, 0)]),
            3: ([(0, 70), (1.7, 83), (3.3, 131), (4.0, 148), (5., 118)], [(0, 0), (1.4, .5), (3., .9), (3.9, .75), (5.2, 0)]),
            4: ([(0, 112), (1.8, 86), (3.4, 66), (5.2, 52)], [(0, 0), (1.1, 1), (2.6, .75), (4.2, .5), (5.5, 0)])}[k]
    f0 = curve(d, f) * (1 + .016 * slow(r, d, 3.5) + .012 * slow(r, d, .9)); a = curve(d, a) * np.clip(1 + .14 * slow(r, d, 2.7), .3, 2); c = np.clip(.16 + .22 * slow(r, d, .8), 0, .75); v = np.zeros(len(u)); g = np.zeros(len(u))
    for ratio, z in ((1, 1.), (1.012, .5), (.502, .32)): p, q = glottis(r, d, f0 * ratio * (1 + .012 * slow(r, d, 1.1)), a, c, jitter=.011, shimmer=.09, sub=.16, close=(.004, .007)); v += p * z; g += q * z
    o = np.clip(a, 0, 1) * np.clip(.8 + .2 * slow(r, d, .7), .3, 1.2); F = [(105 + 45 * o, 60, 1.), (215 + 120 * o, 75, 1.35), (400 + 130 * o, 120, .7), (760, 260, .08)]
    v = unit(tract(unit(v), F)); b = unit(tract(unit(L.noise(r, d, .8) * (.5 * g / g.max() + a * .5)), F))
    deep = swell_noise(r, d, [(30, -12), (70, 0), (160, -5), (420, -18), (1500, -45)], 1., curve(d, [(0, 0), (1.5, .8), (4, 1), (6.5, .4), (8.8, 0)]))
    y = L.lp(L.lp(v + b * .42, 620, 1), 1100); y = sea(r, limit(y, .6), d, 3.8, .85, 480, 40) + unit(deep) * .07; return L.hp(y, 32) * (1 - L.sm(u, 6.6, 8.95))

def splash(name):
    k = int(name[-1]); r = L.rng(name); d = 5.; u = L.t(d); y = np.zeros(len(u))
    hit, boom, fall, hiss = {1: ([0.03, .13, .31], 1., (1.15, .5), 1.), 2: ([.03, .2, .27, .52], .85, (1.45, .62), 1.15), 3: ([.03, .09], 1.25, (.9, .42), .85)}[k]   # flat slap; rolling, in pieces; one deep plunge
    for i, s in enumerate(hit):                                                                 # flesh and hull-sized body on water
        e = L.t(1.3); f1 = r.uniform(44, 58); ph = 2 * np.pi * np.cumsum(f1 * (1 + 1.1 * np.exp(-e * 16)) * (1 + .03 * slow(r, 1.3, 9))) / SR; g = boom * (1 if i == 0 else r.uniform(.4, .75))
        L.at(y, (np.sin(ph) * np.exp(-e * 5) + .5 * np.sin(ph * 1.83 + 1) * np.exp(-e * 8)) * (1 - np.exp(-e * 160)), s, g * 1.7)
        L.at(y, unit(L.lp(r.normal(size=len(e)), r.uniform(260, 420), 1) * (1 - np.exp(-e * 220)) * np.exp(-e * 7)), s, g * .55)
        L.at(y, unit(L.bp(r.normal(size=len(e)), 300, r.uniform(1800, 3000), 1) * (1 - np.exp(-e * 260)) * np.exp(-e * 13)), s, g * .32)
    s0 = .34 + .1 * k; e = L.t(1.4); L.at(y, unit(L.lp(r.normal(size=len(e)), 170) * np.sin(np.pi * np.clip(e / 1.3, 0, 1)) ** 2), s0, .4 * boom)     # the hole it left closing
    rough = lambda hz: np.clip(1 + .3 * slow(r, d, hz) + .18 * slow(r, d, hz * 3.1), .15, 2.5)
    body = swell_noise(r, d, [(50, -14), (150, -4), (400, 0), (1300, -5), (3500, -14), (9000, -28), (16000, -45)], .7, L.sm(u, .01, .2) * np.exp(-u * 1.15) * rough(6))
    veil = swell_noise(r, d, [(300, -30), (900, -8), (2200, 0), (5000, -5), (9000, -13), (16000, -28)], .5, hiss * (L.sm(u, .04, .5) * np.exp(-u * 1.3) + .45 * np.exp(-((u - fall[0] - .4) / .7) ** 2)) * rough(9))
    arc = np.clip(1 - .55 * L.sm(u, .3, .55) + .4 * np.exp(-((u - fall[0]) / fall[1]) ** 2), 0, 1); y *= 2.1; y += body * .42 * arc + veil * .13
    n = 5200; ts = np.concatenate([.03 + r.exponential(.45, n // 2), r.normal(*fall, n // 2)]); ts += np.interp(ts, [0, 5], [0, 1.]) * r.exponential(.25, n); f = np.exp(r.normal(np.log(620), .72, n)); f = np.clip(f, 90, 6000)
    late = 1 - L.sm(ts, 2.2, 3.6); early = np.where(ts < .6, 1., .75)
    y += unit(bubbles(r, d, ts, 3.26 / f, np.minimum(r.exponential(1, n), 3.5) * (500 / f) ** .12 * late * early, .15)) * .3
    m = 46; ts = r.normal(fall[0] + .1, fall[1] * 1.1, m)                                         # heavy lumps of water dropping back
    for s in ts[ts > .3]:
        q = r.uniform(.12, .35); e = L.t(q); c = np.exp(r.uniform(np.log(180), np.log(1100))); L.at(y, unit(L.bp(r.normal(size=len(e)), c * .5, c * 2, 2) * (1 - np.exp(-e * 120)) ** 2 * np.exp(-e / q * 5)), s, min(.4, r.exponential(.13)) * float(1 - L.sm(s, 2, 3.4)))
    y = L.lp(y, 9500, 1); y = sea(r, limit(y, .6), d, 2.4, .3, 2200); return L.hp(y, 28) * (1 - L.sm(u, 3.4, 4.97))

def bite(name):
    k = int(name[-1]); r = L.rng(name); d = 1.6; u = L.t(d); y = np.zeros(len(u)); s0 = .075
    weight, bones, second = {1: (1., 13, 0), 2: (1.2, 9, .17), 3: (.9, 18, .09)}[k]              # clean snap; heavy, then a grind shut; many teeth
    def tooth(s, g):
        e = L.t(.16); b = np.exp(r.uniform(np.log(210), np.log(620))); q = np.zeros(len(e))
        for m in (1, 1.63, 2.41, 3.37, 4.9): q += np.sin(2 * np.pi * b * m * r.uniform(.95, 1.05) * e + r.random() * 6) * np.exp(-e * (48 + 34 * m) * r.uniform(.8, 1.3)) / m ** .9
        c = L.bp(r.normal(size=len(e)), 500, 3200, 1) * np.exp(-e * 190); L.at(y, (q + c * .8) * (1 - np.exp(-e * 2600)), s, g)
    L.at(y, unit(L.bp(r.normal(size=int(SR * .09)), 200, 1300, 1) * np.linspace(0, 1, int(SR * .09)) ** 2.5), 0, .1)     # air squeezed out
    for s in s0 + np.abs(r.normal(0, .016, bones)): tooth(s, r.uniform(.4, 1.1))
    if second:
        for s in s0 + second + np.abs(r.normal(0, .03, bones // 2)): tooth(s, r.uniform(.2, .55))
    e = L.t(.8); ph = 2 * np.pi * np.cumsum(r.uniform(50, 60) * (1 + 1.3 * np.exp(-e * 26))) / SR; L.at(y, (np.sin(ph) * np.exp(-e * 9) + .55 * np.sin(ph * 2.13) * np.exp(-e * 14)) * (1 - np.exp(-e * 300)), s0, 1.5 * weight)
    L.at(y, unit(L.lp(r.normal(size=len(e)), 330, 1) * np.exp(-e * 15) * (1 - np.exp(-e * 400))), s0, .5 * weight)
    ts = s0 + r.exponential(.13, 22); y += flaps(r, d, ts, r.uniform(.15, .7, 22) * np.exp(-(ts - s0) * 3), 200, 1500) * .9
    n = 240; ts = s0 + .01 + r.exponential(.12, n); f = np.exp(r.normal(np.log(760), .5, n)); y += unit(bubbles(r, d, ts, 3.26 / f, np.minimum(r.exponential(1, n), 2.5) * np.exp(-(ts - s0) * 3))) * .16
    ts = s0 + .03 + np.sort(r.exponential(.09, 26)); y += flaps(r, d, ts, r.uniform(.1, .5, 26), 500, 2400) * .3                                          # splinters and gristle
    f0 = curve(d, [(0, 62), (.5, 44), (1.2, 28)]); a = curve(d, [(0, 0), (.13, 0), (.28, 1), (.7, .4), (1.15, 0)]); p, q = glottis(r, d, f0, a, np.full(len(u), .8)); F = [(120, 60, 1), (300, 110, .8), (560, 180, .5), (1000, 320, .2)]
    y += unit(tract(unit(p) + .9 * unit(L.noise(r, d, .7) * q), F)) * .1                                                                              # a grunt behind the teeth
    return L.hp(sea(r, limit(y, .6, 4), d, 1.0, .16, 1500), 30) * (1 - L.sm(u, 1.05, 1.58))

MAKE = dict(boss_roar=roar, boss_warning=warning, boss_call=call, boss_splash=splash, boss_bite=bite)
LOUD = dict(boss_roar=-10.6, boss_warning=-9.6, boss_call=-10, boss_splash=-11.6, boss_bite=-13.6)
if __name__ == '__main__':
    names = [f'{e}_{i + 1}' for e in MAKE for i in range(L.MANIFEST[e]['takes'])]
    for name in sys.argv[1:] or names: e = name.rsplit('_', 1)[0]; L.save(name, settle(MAKE[e](name), LOUD[e])); print(name, flush=True)
