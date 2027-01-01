#!/usr/bin/env python3
"""dry_grass of Endless Ocean, a 16x16 cross plant in two variants: python3 tools/dry_grass.py OUT_FOLDER   (needs Pillow)
Every blade is written down here: foot x, tip x, height, how far it bends (all its bend is near the tip), colour family; back blades first."""
import os, sys
from PIL import Image
rgb = lambda t: tuple(int(t[i:i+2],16) for i in (0,2,4))
# foot, lower, upper, tip
FAM = [[rgb(c) for c in f] for f in (('8A6A32','96722E','A07C34','B08C42'), ('A27C36','B88C38','CFA23E','E2BC5A'), ('B48E48','CCA452','E0BE68','F0D88E'))]
BLADES = [
    [(6,3,8,0),(9,12,9,0),(12,14,5,0),(3,1,5,0),(8,9,12,1),(5,2,11,1),(10,14,10,1),(7,5,9,2),(11,11,7,2)],
    [(9,13,7,0),(5,6,10,0),(2,0,5,0),(13,15,6,0),(7,3,9,1),(10,9,12,1),(8,12,11,1),(4,1,7,2),(6,7,6,2),(11,14,9,2)]]
def make(name='dry_grass'):
    out = []
    for blades in BLADES:
        im = Image.new('RGBA', (16,16), (*rgb('8A6628'),0))
        for foot, tip, high, fam in blades:
            last = foot
            for k in range(high):
                t = k/(high-1); x = round(foot + (tip-foot)*t**1.5); x = max(last-1, min(last+1, x)); last = x      # a blade never tears
                if 0 <= x < 16: im.putpixel((x,15-k), (*FAM[fam][min(3, int(t*3.6+.25))],255))
        out.append(im)
    return out
if __name__ == '__main__':
    o = sys.argv[1] if len(sys.argv) > 1 else '.'; os.makedirs(o, exist_ok=True)
    for i, im in enumerate(make()): im.save('%s/dry_grass_%d.png' % (o,i))
