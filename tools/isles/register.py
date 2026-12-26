#!/usr/bin/env python3
"""Reads the owner's island brief into docs/atm10/isles2/register.json (all 124 plans), and draws the sketches as one sheet.
usage: register.py BRIEF.md [sheet.png]"""
import re, json, sys, math
CLASS = {'Skerries': 'skerry', 'Small': 'small', 'Medium': 'medium', 'Large': 'large', 'Grand': 'grand', 'Trial temples': 'trial', 'End Portals': 'end', 'Nether': 'nether'}
def parse(path):
    out = []; kind = None; cur = None
    for line in open(path, encoding='utf-8'):
        line = line.rstrip()
        if m := re.match(r'### 14\.\d · (.+?) · (\d+) designs', line): kind = CLASS[m[1]]
        elif m := re.match(r'#### (\d{3}) · (.+)', line):
            key = re.sub(r'_+', '_', re.sub(r'[^a-z0-9]+', '_', m[2].lower().replace('’', ''))).strip('_')
            cur = dict(no=int(m[1]), key=key, name=m[2], kind=kind); out.append(cur)
        elif cur and (m := re.match(r'(\d+) blocks · (.+?) · (New layout|Existing concept rebuilt)', line)): cur.update(span=int(m[1]), setting=m[2], rebuilt=m[3] != 'New layout')
        elif cur and (m := re.match(r'Land near `(\d\d)` · Focus near `(\d\d)` · Strokes `(.+)`', line)): cur.update(land=m[1], focus=m[2], strokes=m[3])
        elif cur and (m := re.match(r'\*\*(Construction|Exploration|Trial|Portal route|Seed variation)\*\* — (.+)', line)): cur[{'Construction': 'build', 'Seed variation': 'vary'}.get(m[1], 'route')] = m[2]
        elif cur and line and not line.startswith(('#', '**')) and 'look' not in cur and 'strokes' in cur: cur['look'] = line
    return out
def height(strokes, x, z):
    """Relief at a point of the 0..9 grid in units of H; below 0 = sea."""
    h = -1.
    for s in strokes.split():
        cut = s[0] == 'x'; head, pts = s.split('.'); P = [(int(pts[i]), int(pts[i + 1])) for i in range(0, len(pts), 2)]; d = 99.
        for a, b in zip(P, P[1:] or P):
            vx, vz = b[0] - a[0], b[1] - a[1]; q = vx * vx + vz * vz; t = 0 if q == 0 else max(0, min(1, ((x - a[0]) * vx + (z - a[1]) * vz) / q)); d = min(d, math.hypot(x - a[0] - t * vx, z - a[1] - t * vz))
        if cut:
            w = .365 * int(head[1:]);  h = min(h, (d / w - 1) * 2) if d < w else h
        else:
            v = int(head[1]) * (1 - d / (.5 * int(head[0]))); h = max(h, v)
    return h
if __name__ == '__main__':
    R = parse(sys.argv[1]); need = 'span setting land focus strokes look build route vary'.split()
    bad = [r['no'] for r in R if any(k not in r for k in need)]; import collections
    print(len(R), 'plans', dict(collections.Counter(r['kind'] for r in R)), 'incomplete:', bad, 'double keys:', len(R) - len({r['key'] for r in R}))
    json.dump(R, open('docs/atm10/isles2/register.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    if len(sys.argv) > 2:
        from PIL import Image, ImageDraw
        W = 118; s = Image.new('RGB', (W * 16, (W + 16) * 8), (18, 28, 40)); g = ImageDraw.Draw(s)
        for i, r in enumerate(R):
            im = Image.new('RGB', (W, W))
            for a in range(W):
                for b in range(W):
                    h = height(r['strokes'], a / W * 10 - .5, b / W * 10 - .5); im.putpixel((a, b), (30, 70, 105) if h <= 0 else (int(70 + 20 * h), int(110 + 13 * h), int(60 + 18 * h)))
            x, y = i % 16 * W, i // 16 * (W + 16); s.paste(im, (x, y)); g.text((x + 2, y + W + 2), f"{r['no']:03d} {r['name'][:16]}", fill=(230, 230, 230))
            for k, c in (('land', (255, 255, 255)), ('focus', (255, 90, 60))):
                px = x + (int(r[k][0]) + .5) * W / 10; py = y + (int(r[k][1]) + .5) * W / 10; g.ellipse((px - 3, py - 3, px + 3, py + 3), fill=c)
        s.save(sys.argv[2])
