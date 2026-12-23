"""Water: the open sea, the shore, the hull and single waves. Usage: python3 tools/sounds/ocean.py [event or file name ...]

Everything here is made of two things. The slow body of the water is a bank of noise bands, each with its own envelope and
its own lumpy texture, so the colour of a wave moves while it breaks. The detail is swarms of real bubbles and drops: thousands
of short damped sines whose pitch, ringing time and loudness all follow from a random radius."""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from lib import *

# ---------------------------------------------------------------- noise bands
FC = np.geomspace(35, 14000, 16); STEP = np.log(FC[1] / FC[0]); K = len(FC)
HOP = 63                                                       # samples per control step (700 a second)
OCT = np.clip(np.log2(FC / 100) / 6.5, 0, 1)                   # 0 for the lowest bands, 1 for the highest

def gains(pts): return 10 ** (np.interp(np.log(FC), np.log([p[0] for p in pts]), [p[1] for p in pts]) / 20)
class Pool:
    """Circular band noise and texture. Waves take slices from random places, so no two share the same noise."""
    def __init__(self, r, d, stereo=True, lump=.42):
        self.n = n = int(SR * d); f = np.maximum(np.fft.rfftfreq(n, 1 / SR), 1); self.r = r; self.d = d
        lf = np.log(f); self.x = np.zeros((2 if stereo else 1, K, n), 'f4')
        for k in range(K):
            i = np.flatnonzero(np.abs(lf - np.log(FC[k])) < STEP); w = np.cos((lf[i] - np.log(FC[k])) / STEP * np.pi / 2) / np.sqrt(f[i])
            for c in range(len(self.x)):
                s = np.zeros(len(f), complex); s[i] = w * (r.normal(size=len(i)) + 1j * r.normal(size=len(i))); y = np.fft.irfft(s, n); self.x[c, k] = y / np.std(y)
        # lumps: low bands heave slowly, high bands flicker; each band is the sum of a slow, a middle and a quick curve
        self.m = m = n // HOP; tx = np.zeros((K, m))
        for k in range(K):
            for hz, g in ((1.3, .55), (4 + 5 * OCT[k], .6), (13 + 22 * OCT[k], .6 * OCT[k] ** .5)): tx[k] += g * curve(r, m, hz)
        tx = np.exp(lump * tx); self.tx = tx / np.sqrt(np.mean(tx ** 2, 1, keepdims=True))
    def play(self, e, rho=.35, pos=0.0, start=None, texture=1.0):
        """e: K x m control gains. rho: how alike left and right are. pos: pan, a number or a control curve. Bass stays in the middle."""
        m = e.shape[1]; n = m * HOP; s = self.r.integers(self.n) if start is None else start; i = (np.arange(n) + s) % self.n
        o = self.r.integers(self.m) if start is None else 0; j = (np.arange(m) + o) % self.m
        a, b = np.arange(n) / HOP, np.arange(m + 1); st = len(self.x) == 2; y = np.zeros((n, 2) if st else n)
        p = np.broadcast_to(np.asarray(pos, float), m); th = (np.clip(p, -1, 1) + 1) * np.pi / 4
        for k in range(K):
            g = e[k] * self.tx[k, j] ** texture
            if g.max() < 1e-5: continue
            last = g[:1] if start is not None and n == self.n else g[-1:]      # a full length bed closes on itself
            up = lambda q, z: np.interp(a, b, np.concatenate([q, z]))
            if not st: y += up(g, last) * self.x[0, k, i]; continue
            w = float(sm(np.log(FC[k]), np.log(130), np.log(420))); rk = 1 - (1 - rho) * w; u = np.pi / 4 + (th - np.pi / 4) * w; A = self.x[0, k, i]
            for c, h in enumerate((np.cos(u), np.sin(u))):
                q = g * h * np.sqrt(2); z = q[:1] if start is not None and n == self.n else q[-1:]
                y[:, c] += up(q, z) * (A if c == 0 else rk * A + np.sqrt(1 - rk * rk) * self.x[1, k, i])
        return y
def curve(r, m, hz, rate=SR / HOP):
    """Circular random control curve with a soft top end, mean 0, deviation 1."""
    f = np.fft.rfftfreq(m, 1 / rate); s = (r.normal(size=len(f)) + 1j * r.normal(size=len(f))) * np.exp(-(f / hz) ** 2); s[0] = 0
    y = np.fft.irfft(s, m); return y / np.std(y)
def smooth(e, s):
    n = max(3, int(s * SR / HOP) | 1); w = np.hanning(n + 2)[1:-1]; p = n // 2; q = np.pad(e, ((0, 0), (p, p)), 'edge')
    return np.stack([np.convolve(v, w / w.sum(), 'valid') for v in q])
def swell(T, tp, pts, rise=(1.6, .4), lag=(-.12, .1), tau=(.6, 1.1), tail=(.12, .3), long=3.2, round_=.05, power=2.0):
    """Control gains of one wave. Each pair runs from the lowest band to the highest: rise before the peak, lag of the peak, decay after it."""
    m = int(T * SR) // HOP; x = np.arange(m) * HOP / SR; mix = lambda p: (p[0] + (p[1] - p[0]) * OCT)[:, None]
    u = x[None] - tp - mix(lag); up = np.clip(1 + u / mix(rise), 0, 1) ** power; q = mix(tail); v = np.maximum(u, 0) / mix(tau)
    e = np.where(u < 0, up, (1 - q) * np.exp(-v) + q * np.exp(-v / long)) * np.minimum(1, (x[-1] - x) / (.22 * T)) ** 1.5
    return smooth(e, round_) * gains(pts)[:, None]

# ---------------------------------------------------------------- bubbles and drops
def swarm(y, s, f, damp, amp, chirp=0.0, pos=None, loop=False):
    """Adds many damped sines to y. Arrays: start (s), pitch (Hz), damping (1/s), level, rise in pitch (1/s), pan."""
    N = len(y); st = y.ndim == 2; o = np.argsort(damp); s, f, damp, amp = s[o], f[o], damp[o], amp[o]; chirp = np.broadcast_to(chirp, len(o))[o]
    if st: a = (np.clip(np.broadcast_to(0. if pos is None else pos, len(o))[o] * sm(f, 150, 500), -1, 1) + 1) * np.pi / 4; gl, gr = np.cos(a), np.sin(a)
    for c in range(0, len(o), 400):
        q = slice(c, c + 400); n = int(min(6.2 / damp[q][0], 1.2) * SR) + 2; x = np.arange(n, dtype='f4')[None] / SR; col = lambda v: v[q][:, None].astype('f4')
        F = col(f); w = np.sin(2 * np.pi * F * (x + .5 * col(chirp) * x * x)) * np.exp(-col(damp) * x) * np.minimum(1, x * F * 1.5) * np.minimum(1, (n / SR - x) * 400) * col(amp)
        i = (s[q] * SR).astype(int)[:, None] + np.arange(n)[None]
        if loop: i %= N
        else: w = w * (i < N); i = np.minimum(i, N - 1)
        if st:
            for ch, g in ((0, gl), (1, gr)): y[:, ch] += np.bincount(i.ravel(), (w * g[q][:, None]).ravel(), N)
        else: y += np.bincount(i.ravel(), w.ravel(), N)
def radii(r, n, lo, hi, slope):
    """Radii in millimetres from a power law."""
    k = 1 - slope; u = r.random(n); return (lo ** k + u * (hi ** k - lo ** k)) ** (1 / k)
def calmly(r, n, dev): return np.exp(np.clip(r.normal(size=n), -2, 1.25) * dev)             # uneven levels without freak loud ones
def under(s, e, T, p=.6): return (np.interp(s, np.linspace(0, T, len(e)), e) / e.max()) ** p   # level that follows the wave: late bubbles are small and faint
def bubbles(r, y, s, lo=.45, hi=8, slope=2.2, g=1.0, size=1.1, pos=None, loop=False, ring=1.0, up=.09):
    """Bubbles by radius: pitch 3.26/r, damping from thermal and radiation losses, bigger is louder, some rise as they reach the surface."""
    n = len(s); a = radii(r, n, lo, hi, slope); a = np.where(np.ndim(g) > 0, lo + (a - lo) * np.clip(np.asarray(g) * 1.4, 0, 1), a); m = a / 1000; d = (.13 / m + .0072 * m ** -1.5) / ring
    amp = g * a ** size * calmly(r, n, .7) * np.where(r.random(n) < .5, -1, 1)
    swarm(y, s, 3260 / a * np.exp(r.normal(size=n) * .03), d, amp, r.random(n) ** 3 * up * d, pos, loop)
def drops(r, y, s, lo=1200, hi=7500, g=1.0, pos=None, loop=False, tight=1.0):
    """Drops landing: ticks a few cycles long, so they have a colour but no note."""
    n = len(s); f = np.exp(r.uniform(np.log(lo), np.log(hi), n)); swarm(y, s, f, f * r.uniform(.55, 1.3, n) * tight, g * (f / 2000) ** -.7 * calmly(r, n, .75) * np.where(r.random(n) < .5, -1, 1), 0., pos, loop)
def when(r, n, e, T):
    """n random times that crowd where the curve e is high."""
    c = np.cumsum(np.maximum(e, 0) + 1e-9); return np.interp(r.random(n) * c[-1], c, np.linspace(0, T, len(e)))
def ring_add(y, x, s): i = (np.arange(len(x)) + int(s * SR)) % len(y); y[i] += x      # x is shorter than y, so no index repeats
def rms(x): return np.sqrt(np.mean(x ** 2))

# ---------------------------------------------------------------- the open sea
def breaker(r, p, T, size, near, pos, pts):
    """One crest turning over in stereo. near 0 is a dull rumble far off, 1 is beside the ship. The crest peels sideways as it breaks."""
    tp = T * r.uniform(.3, .42); far = 1 - near
    pts = [(f, g - far * 9 * max(0, np.log2(f / 500)) / 3 - (1 - size) * 5 * max(0, np.log2(160 / f)) + 3.5 * max(0, near - .4) * np.clip(np.log2(f / 900), 0, 2)) for f, g in pts]
    e = swell(T, tp, pts, (tp * .95, tp * (.42 + .3 * far)), (-.35 * size, .12), (T * .13, T * .17), (.15, .3), 2.6, .12 + .25 * far, 2.2)
    m = e.shape[1]; q = np.linspace(-1, 1, m); peel = np.clip(pos + r.choice([-1, 1]) * r.uniform(.12, .4) * near * q, -.85, .85)
    x = p.play(e, .3 + .3 * far, peel); g = size * (.35 + .65 * near); x *= g
    if near > .25:
        v = e[8] ** 1.3; n = int(1900 * near * size * T / 6); s = when(r, n, v, T); w = np.interp(s, np.linspace(0, T, m), peel)
        z = np.zeros_like(x); bubbles(r, z, s, .5, 6 + 5 * size, 2.0, under(s, v, T), pos=w + r.normal(size=n) * .35)
        s = when(r, n // 2, np.roll(v, m // 25), T); drops(r, z, s, 1300, 6000, 1.3 * under(s, v, T, .4), r.normal(size=len(s)) * .4 + np.interp(s, np.linspace(0, T, m), peel))
        x += z / rms(z) * rms(x) * .34 * near
    return x
def sea(name, d, pts, bed, move, waves, laps, brk):
    """A bed that breathes in several unrelated ways, waves breaking over it, and small water close by."""
    r = rng(name); p = Pool(r, d); m = p.n // HOP; assert p.n % HOP == 0
    breath = np.stack([curve(r, m, .16) for _ in range(5)]); mix = np.stack([np.interp(np.arange(K), np.linspace(0, K - 1, 5), np.eye(5)[i]) for i in range(5)], 1)
    e = np.exp(move * (mix @ breath + .5 * curve(r, m, .1))) * gains(pts)[:, None]
    y = p.play(e, .3, .22 * curve(r, m, .12), start=0); y *= bed / rms(y)
    z = np.zeros_like(y)
    for s, T, size, near, pos in waves(r): ring_add(z, breaker(r, p, T, size, near, pos, brk), s)
    y += z / rms(z) * np.sqrt(max(1 - bed ** 2, .05)); z = np.zeros_like(y)
    for _ in range(laps[0]):                                    # laps: a small fold of water: a puff of noise and a handful of bubbles
        s = r.random() * d; n = int(r.integers(14, 50)); L = r.uniform(.12, .5); c = r.uniform(-.8, .8); g = float(calmly(r, 1, .35)[0])
        bubbles(r, z, (s + r.gamma(2.2, L / 3, n)) % d, .8, 5.5, 1.9, g * .5, pos=c + r.normal(size=n) * .15, loop=True)
        T = r.uniform(.5, 1.1); ring_add(z, p.play(swell(T, T * .3, [(60, -40), (250, -8), (700, 0), (1800, -5), (5000, -18), (12000, -40)], (T * .28, T * .2), (0, .03), (T * .16, T * .14), (.1, .2), 2, .05), .5, c) * g * .8, s)
    y += z / rms(z) * laps[1]
    n = int(d * laps[2]); z = np.zeros_like(y); bubbles(r, z, when(r, n, np.exp(.9 * curve(r, m, .5)), d) % d, .5, 4, 2.3, pos=r.uniform(-.9, .9, n), loop=True); y += z / rms(z) * laps[3]
    return y
def spread(r, n, d):
    """n times around the loop, uneven but without bunching."""
    return (np.arange(n) + r.uniform(-.36, .36, n)) * d / n + r.random() * d
def sides(r, n): return np.where(np.arange(n) % 2, 1, -1) * r.uniform(.1, .75, n)

SEA_TOP = [(5000, -16), (9000, -24), (14000, -36)]
def sea_calm():
    def waves(r): n = 7; return zip(spread(r, n, 24), r.uniform(6, 9, n), r.uniform(.45, .8, n), r.uniform(.1, .45, n), sides(r, n))
    return sea('sea_calm', 24, [(35, -9), (80, -3), (220, 0), (600, -3.5), (1800, -10)] + [(f, g - 2) for f, g in SEA_TOP], .72, .30, waves, (26, .30, 45, .10), [(35, -14), (100, -4), (260, 0), (700, -2), (1800, -8)] + SEA_TOP)
def sea_rough():
    def waves(r): n = 11; return zip(spread(r, n, 24), r.uniform(5, 8, n), r.uniform(.55, 1, n), np.tile([.9, .35, .65, .2], 3)[:n], sides(r, n))
    return sea('sea_rough', 24, [(35, -4), (80, 0), (220, 0), (600, -3), (1800, -9)] + SEA_TOP, .66, .26, waves, (22, .16, 80, .08), [(35, -7), (100, 0), (260, 0), (700, -1), (1800, -5)] + [(f, g + 2.5) for f, g in SEA_TOP])
def sea_storm():
    def waves(r): n = 14; return zip(spread(r, n, 24), r.uniform(6, 10, n), r.uniform(.7, 1.1, n), np.tile([1, .2, .6, .3, .8], 3)[:n], sides(r, n))
    return sea('sea_storm', 24, [(35, 0), (80, 3), (220, 1), (600, -2.5), (1800, -8)] + [(f, g + 1.5) for f, g in SEA_TOP], .70, .24, waves, (18, .09, 120, .07), [(35, -1), (90, 3), (260, 1), (700, 0), (1800, -4)] + [(f, g + 3.5) for f, g in SEA_TOP])

DARK = [(30, -8), (60, 0), (300, 0), (500, -4), (700, -11), (850, -26), (950, -50), (1100, -80), (20000, -90)]
def knock(r, T, hz, damp, jitter=.05):
    """Water against planks: a soft push that wakes a few broad, short wooden modes."""
    n = int(T * SR); x = np.zeros(n); k = len(hz); f = np.array(hz) * np.exp(r.normal(size=k) * jitter)
    push = noise(r, .09) * np.hanning(int(SR * .09)) ** 2; swarm(x, r.uniform(0, .012, k), f, np.array(damp) * r.uniform(.8, 1.25, k), r.uniform(.4, 1, k) * np.where(r.random(k) < .5, -1, 1))
    return fftconvolve(x, push)[:n]
def sea_inside():
    r = rng('sea_inside'); d = 24; p = Pool(r, d); m = p.n // HOP; pts = [(35, -2), (70, 2), (160, 2), (300, 0), (600, -5), (900, -14), (1300, -60)]
    e = np.exp(.27 * np.stack([curve(r, m, .15 + .01 * k) * .5 for k in range(K)]) + .22 * curve(r, m, .12)) * gains(pts)[:, None]
    y = p.play(e, .3, .2 * curve(r, m, .12), start=0); y *= .75 / rms(y); z = np.zeros_like(y); n = 9
    for s, T, a, c in zip(spread(r, n, d), r.uniform(5, 8, n), r.uniform(.6, 1, n), sides(r, n)): ring_add(z, breaker(r, p, T, a, .24, c, pts), s)
    y += z / rms(z) * .55; z = np.zeros_like(y)
    for s in spread(r, 19, d) + r.normal(size=19) * .4:                             # slaps on the planks, each with water sucking away after it
        c = r.uniform(-.7, .7); g = float(calmly(r, 1, .3)[0]); x = knock(r, .7, [88, 131, 187, 262, 371, 505], [22, 26, 30, 36, 45, 60]); x = x / np.abs(x).max()
        ring_add(z, pan(x, c * .6) * g * .5, s % d); T = r.uniform(.6, 1.2); ring_add(z, p.play(swell(T, .12, [(60, -20), (200, 0), (600, -3), (1000, -12), (2000, -60)], (.1, .08), (0, .02), (.14, .16), (.2, .3), 2.5, .05), .5, c) * g * .4, (s - .1) % d)
        n = int(r.integers(6, 22)); bubbles(r, z, (s + .1 + r.gamma(2, .16, n)) % d, 4.2, 15, 1.3, g * .012, pos=c + r.normal(size=n) * .2, loop=True, ring=.7)
    y += z / rms(z) * .33; n = 260; z = np.zeros_like(y); bubbles(r, z, when(r, n, np.exp(1.3 * curve(r, m, .45)), d) % d, 4.2, 14, 1.6, pos=r.uniform(-.8, .8, n), loop=True, ring=.7); y += z / rms(z) * .16
    return np.stack([shape(y[:, c], DARK) for c in (0, 1)], 1)

# ---------------------------------------------------------------- shore, hull, under water
def shore_surf():
    r = rng('shore_surf'); d = 24; p = Pool(r, d, False); m = p.n // HOP
    y = p.play(np.exp(.25 * np.stack([curve(r, m, .2) for _ in range(K)])) * gains([(35, -12), (90, -2), (250, 0), (700, -5), (2000, -12), (6000, -20), (14000, -38)])[:, None], start=0); y *= .2 / rms(y)
    for s, a, T, folds, br, hs in ((1.3, 1.0, 11.5, 2, 0, 1), (8.2, .74, 10.5, 4, 3, 1.3), (17.1, .9, 12.0, 1, -2, .8)):          # 6.9, 8.9 and 8.2 s apart; folding, brightness and hiss differ
        z = np.zeros(int(T * SR) // HOP * HOP); tp = r.uniform(2.3, 2.8)
        z += p.play(swell(T, tp, [(35, -12), (80, 0), (220, 3), (600, 1), (1500, -3 + br), (4000, -10 + br), (8000, -18 + br), (14000, -32)], (2.2, .5), (-.3, .12), (.55 - .05 * br, .75 - .05 * br), (.1, .25), 2.6, .14))
        for _ in range(folds):                                                      # the crest folds over in pieces along the beach
            z += p.play(swell(T, tp + r.uniform(.25, 1.5), [(35, -30), (110, -3), (300, 0), (900, -2), (2500, -7), (6000, -15), (14000, -34)], (.35, .22), (-.05, .05), (.3, .45), (.1, .2), 2.5, .07)) * r.uniform(.35, .65)
        wash = tp + r.uniform(1.3, 1.8); z += p.play(swell(T, wash, [(35, -50), (200, -16), (600, -5), (1500, -3), (4000, -6), (8000, -12), (14000, -28)], (1.4, 1.3), (-.1, .1), (.8, 1.0), (.1, .15), 2, .3)) * .42
        back = wash + r.uniform(1.5, 2.1); hiss = swell(T, back, [(35, -60), (400, -22), (1200, -9), (3000, -3), (6000, -5), (10000, -12), (14000, -24)], (1.7, 1.5), (-.4, .3), (1.0, 1.4), (.1, .2), 2, .4); z += p.play(hiss) * .34 * hs
        body = swell(T, tp + .15, [(30, 0), (14000, 0)], (.6, .5), (0, 0), (.9, .9), (.35, .35), 3, .1)[8]; b = np.zeros_like(z)
        q = when(r, int(5200 * a), body, T); bubbles(r, b, q, .45, 10, 2.0, under(q, body, T)); q = when(r, 1600, body, T); drops(r, b, q, 1300, 6500, 1.2 * under(q, body, T)); z += b / rms(b) * rms(z) * .36
        b = np.zeros_like(z); drops(r, b, when(r, 5200, hiss[11] ** 1.4, T), 2200, 8500, 1.0); bubbles(r, b, when(r, 1800, hiss[11], T), .4, 1.6, 2.2, .8); z += b / rms(b) * rms(z) * .2 * hs   # sand grains and foam drying
        ring_add(y, z * a * .9, (s - tp) % d)
    return y
def hull_wash():
    r = rng('hull_wash'); d = 16; n = int(SR * d); p = Pool(r, d, lump=.5); m = n // HOP
    pts = [(35, -12), (90, -4), (200, 0), (450, 0), (1000, -2.5), (2200, -6), (5000, -13), (9000, -21), (14000, -34)]
    e = np.exp(.2 * np.stack([curve(r, m, .5) for _ in range(K)]) + .16 * curve(r, m, .3)) * gains(pts)[:, None]; y = np.zeros((n, 2)); x = p.play(e, .25, .2 * curve(r, m, .2), start=0); y[:len(x)] += x; y /= rms(y)
    if len(x) < n: raise SystemExit('hull_wash bed must fill the loop')
    z = np.zeros_like(y)
    for s in spread(r, 15, d):                                                      # the bow throwing water aside, never twice the same
        T = r.uniform(1.8, 3.4); c = r.choice([-1, 1]) * r.uniform(.2, .7); a = np.exp(r.normal() * .3)
        ring_add(z, p.play(swell(T, T * .38, [(60, -14), (180, 0), (500, 0), (1300, -3), (3500, -9), (8000, -18), (14000, -36)], (T * .34, T * .22), (-.08, .06), (T * .18, T * .2), (.1, .2), 2, .12), .3, c) * a, s % d)
    y += z / rms(z) * .62; dens = np.exp(.5 * curve(r, m, .8) + .3 * curve(r, m, 3)); k = 13000; z = np.zeros_like(y)
    bubbles(r, z, when(r, k, dens, d) % d, .5, 7, 2.1, pos=r.choice([-1, 1], k) * r.beta(2, 2, k), loop=True); y += z / rms(z) * .42; k = 4500; z = np.zeros_like(y)
    drops(r, z, when(r, k, np.roll(dens, m // 9), d) % d, 1300, 6000, pos=r.uniform(-.9, .9, k), loop=True); y += z / rms(z) * .15
    return y
def underwater():
    r = rng('underwater'); d = 24; p = Pool(r, d, lump=.26); m = p.n // HOP; pts = [(35, 0), (70, 3), (140, 2), (300, -2), (600, -10), (1200, -21), (2500, -36), (5000, -60)]
    tilt = curve(r, m, .1); e = np.exp(.24 * np.stack([curve(r, m, .13) for _ in range(K)]) + .5 * OCT[:, None] * tilt + .16 * curve(r, m, .17)) * gains(pts)[:, None]
    y = p.play(e, .35, .3 * curve(r, m, .09), start=0); y /= rms(y); z = np.zeros_like(y)
    for s, T in zip(spread(r, 5, d), r.uniform(7, 10, 5)):                          # slow masses of water passing by
        q = r.choice([-1, 1]) * np.linspace(-.7, .7, int(T * SR) // HOP); ring_add(z, p.play(swell(T, T * .48, [(35, -6), (110, 0), (260, 1), (520, -5), (1000, -17), (2500, -45)], (T * .46, T * .42), (0, 0), (T * .2, T * .16), (0, 0), 2, .5), .4, q), s % d)
    y += z / rms(z) * .5; z = np.zeros_like(y)
    for s in spread(r, 7, d):                                                       # a few bubbles wobbling up past the ears
        k = int(r.integers(3, 13)); c = r.uniform(-.7, .7); g = np.exp(r.normal() * .4); w = np.cumsum(r.gamma(1.6, .055, k)); a = np.sort(radii(r, k, 3.2, 13, 1.4))[::-1] * np.exp(r.normal(size=k) * .2)
        swarm(z, (s + w) % d, 3260 / a, 24 + 60 / a, g * a ** .6 * np.exp(r.normal(size=k) * .5), r.uniform(.4, 2.6, k), c + np.linspace(0, r.normal() * .3, k), True)
    z = np.stack([shape(z[:, c], [(100, -6), (250, 0), (700, 0), (1400, -14), (3000, -40), (20000, -80)]) for c in (0, 1)], 1); y += z / rms(z) * .18
    return y

# ---------------------------------------------------------------- single waves
def wave_break(take):
    r = rng(f'wave_break_{take}'); T = 3.5; p = Pool(r, 12, False); size = [.8, 1, .6, .9, .7][take - 1]; tp = [.62, .85, .5, .72, .95][take - 1]; hz = 1.25 - .45 * size
    tone = lambda pts: [(f * hz, g) for f, g in pts]
    x = p.play(swell(T, tp, tone([(35, -14), (90, -2), (220, 2), (550, 1), (1300, -2), (3500, -8), (8000, -17), (14000, -32)]), (tp * .95, tp * .5), (-.1, .06), (.32 * size + .1, .4), (.1, .2), 3, .05))
    n = len(x); t0 = tp
    for _ in range(int(r.integers(2, 5))):                                          # the crest does not fall all at once
        t0 += r.uniform(.09, .34); a = r.uniform(.3, .75); x += a * p.play(swell(T, t0, tone([(35, -40), (120, -4), (300, 0), (900, 0), (2500, -5), (6000, -13), (14000, -34)]), (.13, .09), (0, .02), (.16, .24), (.1, .2), 2.8, .03))
    fizz = swell(T, tp + .5, [(35, -60), (700, -18), (1800, -6), (4500, -3), (8000, -8), (14000, -24)], (.45, .4), (0, .1), (.6, .8), (.2, .3), 2, .1); x += .2 * p.play(fizz); b = np.zeros(len(x)); q = when(r, 2600, fizz[11], T); bubbles(r, b, q, .4, 1.6, 2.0, under(q, fizz[11], T)); x += b / rms(b) * rms(x) * .13     # foam seething after the break
    body = swell(T, tp + .06, [(30, 0), (14000, 0)], (.28, .28), (0, 0), (.45, .45), (.28, .28), 3, .05)[0]; b = np.zeros(n)
    q = when(r, int(6000 * size), body, T); bubbles(r, b, q, .45, 12 * size + 2, 1.95, under(q, body, T)); q = when(r, 2600, body, T); drops(r, b, q, 1200, 6500, 1.3 * under(q, body, T)); x += b / rms(b) * rms(x) * r.uniform(.42, .55)
    b = np.zeros(n); k = int(r.integers(14, 30)); bubbles(r, b, tp + r.gamma(2, .11, k), 5, 17, 1.2, ring=.7); x += b / rms(b) * rms(x) * .24     # the big pockets of air under the crest
    return x
def wave_slam(take):
    r = rng(f'wave_slam_{take}'); T = 3.0; p = Pool(r, 12, False); hz = [1, .88, 1.1, .95][take - 1]; wet = [1, 1.15, .8, 1.3][take - 1]; t0 = .05; n = int(T * SR) // HOP * HOP; x = np.zeros(n)
    k = knock(r, 1.1, np.array([47, 71, 104, 149, 213, 306, 437, 610]) * hz, [7, 9, 12, 16, 21, 28, 38, 52]); at(x, k / np.abs(k).max(), t0 - .03, 1.0)
    th = p.play(swell(T, t0 + .025, [(35, 0), (70, 5), (140, 4), (300, 1), (700, -5), (1500, -14), (4000, -28), (14000, -50)], (.05, .03), (0, 0), (.26, .07), (.1, .1), 2.2, .012), texture=.5); x += th / np.abs(th).max() * 1.05
    for i in range(3):                                                              # the wall of water folding on itself up the side
        s = t0 + r.uniform(.11, .15) + i * r.uniform(.09, .2); c = p.play(swell(T, s, [(35, -30), (110, -6), (300, 0), (900, 0), (2400, -4), (6000, -11), (14000, -30)], (.07, .05), (0, .03), (.22, .28), (.12, .2), 3, .025)); x += c / np.abs(c).max() * wet * [.55, .46, .34][i] * r.uniform(.8, 1.2)
    b = np.zeros(n); body = swell(T, t0 + .2, [(30, 0), (14000, 0)], (.12, .12), (0, 0), (.4, .4), (.2, .2), 3, .04)[0]; q = when(r, 5600, body, T); bubbles(r, b, q, .45, 12, 1.95, under(q, body, T)); x += b / rms(b) * rms(x) * .36
    fall = swell(T, r.uniform(.75, 1.0), [(30, 0), (14000, 0)], (.6, .6), (0, 0), (.6, .6), (.25, .25), 2.5, .1)[0] * np.exp(.22 * curve(r, n // HOP, 4)); b = np.zeros(n)
    q = when(r, int(3800 * wet), fall, T); drops(r, b, q, 900, 6000, under(q, fall, T, .5)); q = when(r, 520, fall, T); swarm(b, q, np.exp(r.uniform(np.log(190), np.log(720), 520)), r.uniform(80, 190, 520), 1.7 * calmly(r, 520, .7) * under(q, fall, T, .5))   # spray ticking and patting on planks
    x += b / rms(b) * .048 * wet; b = np.zeros(n); run = np.roll(fall, int(.35 * SR / HOP)) * (np.arange(n // HOP) > .8 * SR / HOP); q = when(r, 750, run, T); bubbles(r, b, q, 1.0, 6, 1.8, under(q, run, T)); x += b / rms(b) * .035             # running off through the scuppers
    x += .02 * wet * p.play(swell(T, 1.0, [(35, -60), (250, -10), (800, 0), (2500, -4), (6000, -12), (14000, -34)], (.8, .7), (0, 0), (.6, .7), (.2, .2), 2, .2)); return x
def rogue_wave():
    r = rng('rogue_wave'); T = 7.0; p = Pool(r, 20, False, lump=.36); tp = 5.0; m = int(T * SR) // HOP; u = np.arange(m) * HOP / SR
    # the wall comes closer: first only the bottom, then the rushing face, last the torn crest. High bands start later and climb faster.
    e = swell(T, tp, [(35, 0), (70, 5), (150, 4), (350, 1), (800, -2), (2000, -7), (5000, -13), (9000, -21), (14000, -34)], (4.9, 3.4), (-.25, .1), (.6, .55), (.15, .2), 2.4, .3, 1.75) * np.exp(.13 * np.stack([curve(r, m, .9) for _ in range(K)]))
    x = p.play(e); near = np.clip(u / tp, 0, 1) ** 3 * np.exp(-np.maximum(u - tp, 0) / .8)
    for s in (1.7, 2.9, 3.7, 4.35, 4.8, 5.15):                                      # heavy folds tumbling down the face
        s += r.uniform(-.15, .15); x += p.play(swell(T, s, [(35, -8), (90, 1), (220, 2), (600, 0), (1600, -6), (4500, -14), (14000, -36)], (.6, .4), (-.1, .06), (.35, .4), (.1, .2), 2.5, .12)) * (s / tp) ** 2 * r.uniform(.4, .65)
    b = np.zeros(len(x)); q = when(r, 9500, near, T); bubbles(r, b, q, .45, 13, 1.9, under(q, near, T, .8)); q = when(r, 3500, near ** 1.5, T); drops(r, b, q, 1200, 6000, 1.2 * under(q, near, T, .8)); return x + b / rms(b) * rms(x) * .36

MAKE = dict(sea_calm=sea_calm, sea_rough=sea_rough, sea_storm=sea_storm, sea_inside=sea_inside, shore_surf=shore_surf, hull_wash=hull_wash, underwater=underwater, rogue_wave=rogue_wave)
MAKE.update({f'{f.__name__}_{i}': (lambda f=f, i=i: f(i)) for f in (wave_break, wave_slam) for i in range(1, MANIFEST[f.__name__]['takes'] + 1)})
FLOOR = [(12, -60), (24, -14), (34, -2), (45, 0), (11000, 0), (15000, -8), (20000, -30)]
def finish(name, x):
    """Length to the sample, no rumble below hearing, a soft top."""
    m = MANIFEST[name if name in MANIFEST else name.rsplit('_', 1)[0]]; n = int(SR * m['seconds'])
    if m['loop']: assert len(x) == n, (name, len(x), n); return np.stack([shape(x[:, c], FLOOR) for c in (0, 1)], 1) if x.ndim == 2 else shape(x, FLOOR)
    k = SR // 2; x = shape(np.concatenate([np.zeros(k), x[:n], np.zeros(n - min(n, len(x)) + k)]), FLOOR)[k:k + n]; x = x * np.minimum(1, (n - np.arange(n)) / (.35 * SR)) ** 1.5
    w = int(.4 * SR); c = np.cumsum(np.concatenate([[0], x * x])); x = x / np.sqrt(np.max(c[w:] - c[:-w]) / w) * .235; a = np.abs(x)      # same loudness for every take; only the odd peak is rounded
    return np.where(a > .55, np.sign(x) * (.55 + .4 * np.tanh((a - .55) / .4)), x)
if __name__ == '__main__':
    want = sys.argv[1:]
    for name, f in MAKE.items():
        if not want or name in want or name.rsplit('_', 1)[0] in want: save(name, finish(name, f())); print(name, flush=True)
