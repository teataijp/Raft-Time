"""Shared tools for every Endless Ocean sound. Everything is synthesised; no samples. Needs numpy, scipy and ffmpeg (libvorbis)."""
import json, os, subprocess, tempfile, zlib
import numpy as np
from scipy.io import wavfile
from scipy.signal import butter, fftconvolve, sosfilt, sosfiltfilt
SR = 44100
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(ROOT, 'src/main/resources/assets/endlessocean/sounds')
MANIFEST = json.load(open(os.path.join(HERE, 'manifest.json')))

def rng(name): return np.random.default_rng(zlib.crc32(name.encode()))          # each file has its own fixed seed
def t(d): return np.arange(int(SR * d)) / SR
def sm(x, a, b): u = np.clip((x - a) / (b - a), 0, 1); return u * u * (3 - 2 * u)
def noise(r, d, colour=0.0):
    """Noise with a power slope: 0 white, 1 pink, 2 brown. Circular, so it already loops."""
    n = int(SR * d); f = np.fft.rfftfreq(n, 1 / SR); f[0] = f[1]
    y = np.fft.irfft((r.normal(size=len(f)) + 1j * r.normal(size=len(f))) * np.maximum(f, 20) ** (-colour / 2), n); return y / np.std(y)
def shape(x, pts):
    """Zero phase circular filter from (Hz, dB) points. Keeps loops seamless."""
    n = len(x); f = np.maximum(np.fft.rfftfreq(n, 1 / SR), 1); g = np.interp(np.log(f), np.log([p[0] for p in pts]), [p[1] for p in pts])
    return np.fft.irfft(np.fft.rfft(x) * 10 ** (g / 20), n)
def lp(x, f, o=2): return sosfilt(butter(o, f, 'low', fs=SR, output='sos'), x)
def hp(x, f, o=2): return sosfilt(butter(o, f, 'high', fs=SR, output='sos'), x)
def bp(x, a, b, o=2): return sosfilt(butter(o, [a, b], 'band', fs=SR, output='sos'), x)
def wander(r, d, hz, loop=True):
    """Slow random curve, mean 0 and deviation 1, no faster than hz. Circular when loop is set."""
    n = int(SR * d); k = max(2, int(round(d * hz))); s = np.zeros(n // 2 + 1, complex); m = min(k + 1, len(s)); s[1:m] = r.normal(size=m - 1) + 1j * r.normal(size=m - 1)
    y = np.fft.irfft(s, n); return y / np.std(y)
def env(d, a, k): x = t(d); return np.minimum(1, x / max(a, 1e-4)) * np.exp(-x * k)
def at(y, x, s, g=1.0):
    """Adds x into y at s seconds."""
    i = int(s * SR); m = min(len(x), len(y) - i)
    if m > 0: y[i:i + m] += x[:m] * g
def wrap_at(y, x, s, g=1.0):
    """Like at, but what runs past the end comes back at the start. For loops."""
    i = (np.arange(len(x)) + int(s * SR)) % len(y); np.add.at(y, i, x * g)
def pan(x, p): a = (np.clip(p, -1, 1) + 1) * np.pi / 4; return np.stack([x * np.cos(a), x * np.sin(a)], 1)
def ir(r, d, dark=4000, wide=False):
    """A decaying noise tail to use as a space."""
    f = lambda: lp(noise(r, d), dark) * np.exp(-t(d) * 6.9 / d)
    return np.stack([f(), f()], 1) if wide else f()
def space(x, tail, mix):
    if tail.ndim == 1: w = fftconvolve(x, tail); return np.concatenate([x, np.zeros(len(w) - len(x))]) + w / (np.std(w) + 1e-9) * np.std(x) * mix
    w = np.stack([fftconvolve(x, tail[:, c]) for c in (0, 1)], 1); return np.concatenate([np.stack([x, x], 1), np.zeros((len(w) - len(x), 2))]) + w / (np.std(w) + 1e-9) * np.std(x) * mix
def fade(x, a=.004, b=.03):
    x = x.copy(); n, m = int(SR * a), int(SR * b); w = lambda k: np.sin(np.linspace(0, np.pi / 2, k)) ** 2
    x[:n] = (x[:n].T * w(n)).T; x[-m:] = (x[-m:].T * w(m)[::-1]).T; return x
def soft(x, drive=1.0): return np.tanh(x * drive) / np.tanh(drive)
def db(v): return 20 * np.log10(max(v, 1e-9))
def loudness(x):
    """Rough perceived level in dB: energy after a presence weighting. Loudest 400 ms window for one-shots, whole file for loops is up to the caller."""
    m = x.mean(1) if x.ndim > 1 else x; return hp(m, 60) + .6 * hp(m, 1500)
def save(name, x, level=None):
    """Writes sounds/<name>.ogg. name is <event> or <event>_<n>. Level: loops by overall RMS dBFS, one-shots by peak dBFS, from the manifest unless given."""
    ev = name if name in MANIFEST else name.rsplit('_', 1)[0]; m = MANIFEST[ev]
    assert (x.ndim == 2) == (m['channels'] == 2), f"{name}: manifest wants {m['channels']} channel(s)"
    assert np.isfinite(x).all(), name
    if m['loop']:
        level = m['level'] if level is None else level; x = x - x.mean(0); x = x / np.sqrt(np.mean(x ** 2)) * 10 ** (level / 20)
        pk = np.max(np.abs(x))
        if pk > .89: x = np.where(np.abs(x) > .6, np.sign(x) * (.6 + .29 * np.tanh((np.abs(x) - .6) / .29)), x)
    else:
        level = m['level'] if level is None else level; x = fade(x); x = x / np.max(np.abs(x)) * 10 ** (level / 20)
    f = tempfile.mktemp('.wav'); wavfile.write(f, SR, (x * 32767).astype('int16')); os.makedirs(OUT, exist_ok=True)
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', f, '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', str(m.get('q', 4)), f'{OUT}/{name}.ogg'], check=True); os.remove(f)
def load(name):
    raw = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', f'{OUT}/{name}.ogg', '-f', 'f32le', '-ar', str(SR), '-'], capture_output=True, check=True).stdout
    ev = name if name in MANIFEST else name.rsplit('_', 1)[0]; x = np.frombuffer(raw, 'f4').astype(float); return x.reshape(-1, 2) if MANIFEST[ev]['channels'] == 2 else x
