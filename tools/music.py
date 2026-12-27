"""Cuts the owner's tracks into files that loop without a seam: music.py DIR_WITH_THE_WAVS [NAMES, else all]. Needs numpy and ffmpeg.

Every looping file runs a little past its loop: from END the player goes back to START, where the same bars sound the same because
what rings on from the end of the loop is already in both. The numbers below are the ones in client/music/Reel.java.
"""
import sys, os, wave, subprocess, tempfile, numpy as np
R = 44100; src = sys.argv[1]; out = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/endlessocean/sounds/music'); os.makedirs(out, exist_ok=True)
MORE = 2205  # frames past END, for the blend at the join
def read(n, frames=-1):
    w = wave.open(os.path.join(src, n + '.wav')); assert (w.getnchannels(), w.getsampwidth(), w.getframerate()) == (2, 2, R)
    return np.frombuffer(w.readframes(w.getnframes() if frames < 0 else frames), '<i2').reshape(-1, 2) / 32768.0
only = sys.argv[2:]
def wanted(*n): return not only or any(k in only for k in n)
def write(n, x, gain, title, q=6):
    x = x * 10 ** (gain / 20); f = tempfile.mktemp('.f32'); x.astype('<f4').tofile(f); to = os.path.join(out, n + '.ogg')
    subprocess.run(['ffmpeg', '-nostdin', '-loglevel', 'error', '-y', '-f', 'f32le', '-ar', str(R), '-ac', '2', '-i', f, '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', str(q), '-metadata', 'title=' + title, '-metadata', 'artist=Derelictive', to], check=True)
    os.remove(f); print(n, len(x), 'frames', round(len(x) / R, 3), 's', os.path.getsize(to) // 1024, 'KB')

# Great Exit: 64 beats at 124 to the minute. The file rings on for 75 ms after them; that goes over the first bar of the next pass, fading.
# Both parts keep the same gain, so that the climax is as much louder as it was written.
if wanted('great_exit_loop', 'great_exit'):
    BEATS = round(64 * 60 / 124 * R); START = 4410; a = read('great_exit_1'); b = read('great_exit_2'); assert np.abs(a[:20 * R] - b[:20 * R]).max() < 1e-3, 'the second part no longer opens like the first'
    ring = a[BEATS:]; k = np.linspace(0, 1, len(ring))[:, None]; again = a[:START + MORE].copy(); again[:len(ring)] += ring * np.cos(k * np.pi / 2)
    write('great_exit_loop', np.concatenate([a[:BEATS], again]), -1.7, 'Great Exit (loop)'); print('  START', START, 'END', BEATS + START)
    last = len(b) - int((np.abs(b[::-1]).max(1) > 3e-4).argmax()); write('great_exit', b[:min(len(b), last + R // 2)], -1.7, 'Great Exit')
# Pirate Battle: 252 beats at 95. The first beats lack what rings on from the loop before, so the loop begins ten seconds in. The first 0.42 s are silent.
if wanted('pirate_battle'):
    CUT = 18522; LOOP = 7018862; START = 10 * R; x = read('pirate_battle', CUT + LOOP + START + MORE); write('pirate_battle', x[CUT:], -4.0, 'Pirate Battle'); print('  START', START, 'END', START + LOOP)
# The other three pirate battles come round exactly after LOOP frames (measured on the samples: every pass is the same to the last bit; the fourth
# is half a frame longer, which nobody hears). What rings on from the end of a pass lies over the opening of the next: START is behind that, so the
# clean opening is heard once and never again. CUT: silence before the first sound. The last pass has an ending of its own, which a fight never reaches.
for n, cut, loop, start, gain in ((2, 13230, 3574178, 88200, -4.3), (3, 0, 4821600, 882000, -7.1), (4, 0, 7146461, 396900, -5.4)):
    k = f'pirate_battle_{n}'
    if wanted(k): x = read(k, cut + loop + start + MORE); write(k, x[cut:], gain, f'Pirate Battle {n}', 5); print('  START', start, 'END', start + loop)
# Leviathan Fight: the phrase comes at alternating distances, so two of them make the loop, exactly as the owner's file has them.
if wanted('leviathan_fight'):
    CUT = 205065; LOOP = 11628474; START = 6 * R; x = read('leviathan_fight', CUT + LOOP + START + MORE); write('leviathan_fight', x[CUT:], -5.2, 'Leviathan Fight'); print('  START', START, 'END', START + LOOP)
