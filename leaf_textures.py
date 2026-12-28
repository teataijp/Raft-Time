#!/usr/bin/env python3
"""autumn_leaves and golden_leaves of Endless Ocean, two variants each: python3 tools/leaf_textures.py OUT_FOLDER
Drawn from nothing but this script (needs Pillow). Small leaves of six shapes are stamped on a 16x16 field that wraps on all sides.
Leaves that lie across the border are the same in both variants, so any mix of the two fits edge to edge."""
import os, random, sys
from PIL import Image

SHAPES = [[(0,0),(1,0),(0,1),(1,1),(2,1),(1,2),(2,2)], [(1,0),(0,1),(1,1),(2,1),(1,2)], [(0,0),(1,0),(1,1),(2,1)], [(1,0),(2,0),(0,1),(1,1)], [(0,0),(0,1),(1,1),(1,0)], [(1,0),(2,0),(0,1),(1,1),(2,1),(3,1)]]
# colour families: light, middle, deep, dark; share of the leaves
KINDS = {
    'autumn_leaves': (0xCE6C26, 0x7A3515, [(('F29A44','DB7A2C','B95A1C','8C3E16'),6), (('E8703A','C9502A','A03A20','742614'),4), (('EEA446','E3923A','C06A22','8E4818'),2), (('BC6434','9C4826','78331C','582412'),2)]),
    'golden_leaves': (0xDEAC34, 0x86621C, [(('F6D458','E8BA3E','C08A24','845C18'),6), (('F5D568','ECC44C','D2A034','A0762A'),4), (('E6BE46','C8942C','9C6C1C','6E4C14'),2), (('C6BE4C','A6A038','80802C','5E5E22'),1)])}
rgb = lambda v: tuple(int(v[i:i+2],16) for i in (0,2,4)) if isinstance(v,str) else (v>>16&255, v>>8&255, v&255)
N8 = [(a,b) for a in (-1,0,1) for b in (-1,0,1) if a or b]

def stamp(g, leaf):
    cells, fam, tone = leaf
    for i,(x,y) in enumerate(cells): g[(x%16,y%16)] = (fam, min(3, tone + (i%3==2)))
def leaf(r, fams, x, y):
    s = r.choice(SHAPES); fx, fy, t = r.random()<.5, r.random()<.5, r.random()<.5     # turned every way: no side has the light
    c = [((3-a if fx else a), (2-b if fy else b)) for a,b in s]; c = [(b,a) for a,b in c] if t else c
    r.shuffle(c); return [(x+a,y+b) for a,b in c], r.choices(range(len(fams)), [w for _,w in fams])[0], r.choices((0,1,2),(3,5,3))[0]
def across(l): return any(not 0<=v<16 for p in l[0] for v in p)
def field(r, fams, edge, filled):
    g = {}; n = 0
    while len(g) < filled and n < 900:
        l = leaf(r, fams, r.randrange(-2,16), r.randrange(-2,16)); n += 1
        if not across(l): stamp(g, l)
        for e in edge[:] if n%6==0 else []: stamp(g, e)
    for e in edge: stamp(g, e)
    return g
def judge(g, pal):
    see = lambda p, w, o: sum(a*v for a,v in zip(w, pal[g[p][0]][g[p][1]])) if p in g else o
    sp = lambda v: max(v)-min(v); bad = 0
    for w,o in (((.3,.59,.11),45), ((.6,-.6,0),40)):                            # once for light, once for red against yellow
        m = [[see((x,y),w,o) for x in range(16)] for y in range(16)]
        soft = [sum(m[(y+b)%16][(x+a)%16] for a in range(5) for b in range(5))/25 for y in range(0,16,2) for x in range(0,16,2)]    # no blotch
        rows = [sum(q)/16 for q in m]; cols = [sum(q[x] for q in m)/16 for x in range(16)]; two = lambda v: [(v[i]+v[(i+1)%16])/2 for i in range(16)]    # no stripe that would show the grid
        bad += 2*sp(soft) + 2*sp(two(rows)) + 2*sp(two(cols)) + sp(rows) + sp(cols); m0 = m0 if w[0]>.5 else m
    m = m0; open_ = [sum((x,y) not in g for x in range(16)) for y in range(16)] + [sum((x,y) not in g for y in range(16)) for x in range(16)]; bad += 5*sp(open_)
    bad += 14*sum(all(((x+a*k)%16,(y+b*k)%16) not in g for k in range(4)) for x in range(16) for y in range(16) for a,b in ((1,0),(0,1)))    # no straight slits
    lone = sum(m[y][x] - max(m[(y+b)%16][(x+a)%16] for a,b in N8) > 28 for y in range(16) for x in range(16))                        # no single bright pixel
    seen, big, one = set(), 0, 0
    for p in ((x,y) for x in range(16) for y in range(16)):
        if p in g or p in seen: continue
        st = [p]; seen.add(p); k = 0
        while st:
            u = st.pop(); k += 1
            for a,b in ((1,0),(-1,0),(0,1),(0,-1)):
                v = ((u[0]+a)%16,(u[1]+b)%16)
                if v not in g and v not in seen: seen.add(v); st.append(v)
        big = max(big,k); one += k==1
    return bad + 5*max(0,big-7) + 1.5*one + 12*lone
def make(name):
    mean, under, fams = KINDS[name]; mean, under = rgb(mean), rgb(under); pal = [[rgb(c) for c in f] for f,_ in fams]; R = random.Random(name); out = []; edge = None; best = None
    for t in range(1500):                                                       # the first variant also settles the border
        r = random.Random('%s %d'%(name,t)); e = [l for l in (leaf(r, fams, *r.choice(((r.randrange(16),r.choice((-1,14))),(r.choice((-1,14)),r.randrange(16))))) for _ in range(8)) if across(l)]
        g = field(r, fams, e, 194); s = judge(g, pal)
        if best is None or s < best[0]: best = (s,g,e)
    out.append(best); edge = best[2]; best = None
    for t in range(1500):
        r = random.Random('%s b %d'%(name,t)); g = field(r, fams, edge, 194); s = judge(g, pal)
        if best is None or s < best[0]: best = (s,g,edge)
    out.append(best); px = [[pal[f][c] for f,c in b[1].values()] for b in out]; allp = px[0]+px[1]; k = [mean[i]/(sum(p[i] for p in allp)/len(allp)) for i in range(3)]    # both variants get the same small shift to the wanted mean
    ims = []
    for b in out:
        im = Image.new('RGBA',(16,16),(*under,0)); [im.putpixel(p,(*[min(255,round(v*q)) for v,q in zip(pal[f][c],k)],255)) for p,(f,c) in b[1].items()]; ims.append(im)
    return ims
if __name__ == '__main__':
    o = sys.argv[1] if len(sys.argv)>1 else '.'; os.makedirs(o, exist_ok=True)
    for n in KINDS:
        for i,im in enumerate(make(n)): im.save('%s/%s_%d.png'%(o,n,i))
