package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Ground work shared by the large and grand islands: stacks, arches, ledge paths, building sites, fairways. */
final class Ground {
    private Ground() {}
    static double[] v(double... a) { return a; }
    static void set(double[] h, double[] n) { System.arraycopy(n, 0, h, 0, h.length); }
    static double[] unit(double x, double z) { double q = hypot(x, z) + 1e-12; return new double[]{x / q, z / q}; }
    static double at(LargeKit I, double[] h, double[] p) { return h[I.lcell(p[0], p[1])]; }
    static Volume.Cell patchy(long s, double size, double a, double b) { return (x, z, c) -> sm(a, b, fbm(x / size, z / size, s, 3)); }
    static boolean[] land(LargeKit I, Volume.Test t, int least) { boolean[] m = I.mask(t); int[] cnt = {0}, l = label(m, I.nx, I.nz, false, cnt), n = new int[cnt[0] + 1]; for (int q : l) n[q]++; for (int c = 0; c < m.length; c++) m[c] = l[c] > 0 && n[l[c]] > least; return m; }

    // ---------------------------------------------------------------- stacks
    /** A sea stack: centre, height above the sea, radius of the crown, of the waist, at the waterline and of the foot on the sea floor; knee = part of the height where it is narrowest, flare = how suddenly it widens above (1 even, 2.5 late); id sets its own noise. */
    record Stack(double x, double z, double H, double crown, double waist, double base, double foot, double leanX, double leanZ, double knee, double flare, int id) {
        /** Mean radius at a height. */
        double radius(double y) {
            if (y < 0) { double t = clip(-y / 24, 0, 1); return base + (foot - base) * Math.pow(t, 1.15); }
            double w = knee * H; if (y < w) return waist + (base - waist) * Math.pow(1 - y / w, 1.7); double t = clip((y - w) / (.84 * H - w), 0, 1); return waist + (crown - waist) * Math.pow(t, flare);
        }
        double cx(double y) { return x + leanX * Math.max(y, 0); } double cz(double y) { return z + leanZ * Math.max(y, 0); }
    }
    /** Rock of a stack, in plain stone for rebed(): beds of hard and soft rock, upright joints, a notch at the waterline, a domed crown. beds() or build() must have run. */
    static void stack(LargeKit I, Stack s) {
        long sd = I.seed + 900 + s.id * 37; double p2 = hash(s.id, 2, sd) * 6.28, p3 = hash(s.id, 3, sd) * 6.28, a2 = .10 + .09 * hash(s.id, 4, sd); double R = Math.max(s.foot, s.crown) * 1.3 + 6;
        I.sdf((x, y, z) -> {
            double A = x - s.cx(y), C = z - s.cz(y), rr = hypot(A, C), r0 = s.radius(y); if (rr > r0 * 1.34 + 6) return 9; boolean top = y > s.H - 9; if (!top && rr < r0 * .62 - 6) return -9;
            double th = Math.atan2(C, A), co = Math.cos(th), si = Math.sin(th); double bulge = 1 + a2 * Math.cos(2 * th + p2 + y / 70) + .08 * Math.cos(3 * th + p3 - y / 40);
            double joint = fbm(co * r0 / 7 + 40, si * r0 / 7 + y / 60, sd, 2), cleft = Math.abs(fbm(co * r0 / 13 + 9, si * r0 / 13 + y / 90, sd + 5, 2)); int b = Math.floorMod((int) Math.floor(y + I.sea + I.bed[I.cell(x, z)]), 256);
            double k = y < 0 ? .35 : 1, r = r0 * bulge + k * (2.3 * joint - 3.6 * sm(.10, .0, cleft) - 2.6 * I.soft[b] + .9) + 1.1 * fbm(x / 4 + y / 9, z / 4 - y / 7, sd + 9, 2); if (y > -3 && y < 5) { double q = (y - 1) / 2.6; r -= 2.6 * Math.exp(-q * q); }
            if (!top) return rr - r; double crest = crest(s, x, z, sd); return Math.max(rr - r, y - crest);
        }, STONE, s.x - R - Math.abs(s.leanX) * s.H, s.x + R + Math.abs(s.leanX) * s.H, -I.sea, s.H + 6, s.z - R - Math.abs(s.leanZ) * s.H, s.z + R + Math.abs(s.leanZ) * s.H);
    }
    private static double crest(Stack s, double x, double z, long sd) { double q = hypot(x - s.cx(s.H), z - s.cz(s.H)) / s.crown; double a = hash(s.id, 9, sd) * 6.28; return s.H + 3.4 * ((x - s.cx(s.H)) * Math.cos(a) + (z - s.cz(s.H)) * Math.sin(a)) / s.crown + 2.6 * (.25 + .75 * sm(.3, .75, q)) * fbm(x / 13, z / 13, sd + 12, 3) - 5.5 * sm(.62, 1.12, q) + 1.4 * sm(.5, 0, q); }
    /** Distance from the axis to the outside of the rock at a height, looking along an angle. */
    static double skin(LargeKit I, Stack s, double y, double th) { double c = Math.cos(th), n = Math.sin(th), r = s.radius(y) * 1.4 + 6; for (; r > 1; r -= .5) if (Joinery.solid(I, s.cx(y) + c * r, y, s.cz(y) + n * r)) return r; return 1; }

    /** Broken half of a natural arch: an arm that grows out of a crown, thick at the shoulder, thin and torn at the end. from = (x, y, z) on the rim, (dx, dz) outward. Returns the end of its walkable top. */
    static double[] stump(LargeKit I, double[] from, double dx, double dz, double len, double drop, double shoulder, double wide) {
        double[] u = unit(dx, dz); long sd = I.seed + 1700 + (long) (from[0] * 3 + from[2]); I.sdf((x, y, z) -> {
            double a = (x - from[0]) * u[0] + (z - from[2]) * u[1], w = Math.abs(-(x - from[0]) * u[1] + (z - from[2]) * u[0]); if (a < -14 || a > len + 4 || w > wide * 1.8 + 3) return 9; double t = clip(a / len, 0, 1), top = from[1] - drop * t + .9 * fbm(x / 8, z / 8, sd, 2), thick = 4.2 + (shoulder - 4.2) * Math.pow(1 - t, 2.1), under = top - thick - 1.4 * fbm(x / 5, z / 5, sd + 1, 2);
            double W = wide * (1 + .7 * Math.pow(1 - t, 2)) + 1.3 * fbm(a / 6, y / 5, sd + 2, 2) - Math.max(0, top - y - 3) * .16, end = a - len - 3.4 * fbm(w / 3 + 5, y / 3, sd + 3, 2) + Math.max(0, top - y) * .35; return Math.max(Math.max(Math.max(y - top, under - y), w - W), end);
        }, STONE, from[0] - len - 22, from[0] + len + 22, from[1] - shoulder - 22, from[1] + 4, from[2] - len - 22, from[2] + len + 22); return v(from[0] + u[0] * (len - 5), from[1] - drop * (len - 5) / len, from[2] + u[1] * (len - 5));
    }
    /** Rock wall from a to b (x, z) with a sea arch through it. High ends ha and hb, clear half width and height of the opening, whose middle lies at part mid of the way. */
    static void seaArch(LargeKit I, double[] a, double[] b, double ha, double hb, double mid, double half, double high) {
        double L = hypot(b[0] - a[0], b[1] - a[1]), ux = (b[0] - a[0]) / L, uz = (b[1] - a[1]) / L; long sd = I.seed + 2100; double R = 26;
        I.sdf((x, y, z) -> {
            double q = (x - a[0]) * ux + (z - a[1]) * uz, w = -(x - a[0]) * uz + (z - a[1]) * ux + 4 * fbm(q / 26, .5, sd, 2); if (q < -8 || q > L + 8 || Math.abs(w) > 24) return 9; double t = clip(q / L, 0, 1), o = (q - mid * L) / half, top = ha + (hb - ha) * t + 2.2 * Math.exp(-o * o) + 2.4 * fbm(x / 9, z / 9, sd + 1, 3), W = 4.6 + 4.4 * Math.min(1, o * o * .35) + Math.max(0, 9 - y) * .42 + 1.8 * fbm(q / 7, y / 9, sd + 2, 3) - 1.2 * I.soft[Math.floorMod((int) Math.floor(y + I.sea + I.bed[I.cell(x, z)]), 256)];
            double side = w > 0 ? 0 : 40, shelf = top * (.40 + .16 * fbm(q / 19, side, sd + 5, 2)), far = Math.min(1, o * o * .5); W += far * (7.5 * fbm(q / 17, side + y / 40., sd + 4, 2) + 5.2 * sm(shelf + 1, shelf - 1, y) - 2.6 * sm(5.5, 3, y) * sm(-3, 0, y) - 3.2 * sm(.25, .6, fbm(q / 9, side + 7, sd + 6, 2)));
            for (int i = 0; i < 2; i++) { double cq = L * (i == 0 ? .16 : .86) + 5 * (hash(i, 3, sd) - .5), cy = 3 + 5 * hash(i, 4, sd), e1 = (q - cq) / 7.5, e2 = (y - cy) / (6. + i), e3 = (Math.abs(w) - W - 1) / 8; if (e1 * e1 + e2 * e2 + e3 * e3 < 1 + .5 * fbm(q / 3, y / 3., sd + 8, 2)) return 9; }
            double rock = Math.max(Math.abs(w) - W, y - top), n = 1.2 * fbm(q / 5, y / 5 + w / 9, sd + 3, 2), e = Math.abs(o) + n / half, f = (y + 9) / (high + 9); double hole = f < 0 ? 1 - Math.max(0, 1 - e) : Math.pow(e, 2.4) + Math.pow(f, 2.4) - 1; return hole < 0 && y > -9 ? 9 : rock;
        }, STONE, Math.min(a[0], b[0]) - R, Math.max(a[0], b[0]) + R, -I.sea, Math.max(ha, hb) + 7, Math.min(a[1], b[1]) - R, Math.max(a[1], b[1]) + R);
    }

    // ---------------------------------------------------------------- paths
    /** What a path is made of: full block, slab, block underneath. Two of each so it does not look printed. */
    record Paving(String[] full, String[] slab, Mat under) {}
    static final Paving ROCK = new Paving(new String[]{"stone_bricks", "stone_bricks", "stone_bricks", "cracked_stone_bricks", "mossy_stone_bricks", "stone_bricks"}, new String[]{"stone_brick_slab", "stone_brick_slab", "stone_brick_slab", "stone_brick_slab", "mossy_stone_brick_slab", "stone_brick_slab"}, STONE);
    /**
     * Lays a walkable way along (x, y, z) points, y = height of the feet: rises by half blocks on slabs, clears three blocks above, carries itself on two courses of rock, and corbels back to the wall where the ground falls away.
     * Points should be about half a block apart and rise at most one block per block.
     */
    static void way(LargeKit I, List<double[]> P, double half, Paving m) {
        if (I.keep == null) I.keep = new boolean[I.n2]; Map<Integer, List<double[]>> near = new LinkedHashMap<>(); int r = (int) Math.ceil(half) + 1;
        for (double[] p : P) for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) { double x = Math.floor(p[0]) + .5 + a, z = Math.floor(p[2]) + .5 + b, d = hypot(x - p[0], z - p[2]); if (d > half || !I.inside(x, z)) continue; int c = I.cell(x, z); List<double[]> o = near.computeIfAbsent(c, q -> new ArrayList<>(2)); boolean add = true; for (int e = o.size() - 1; e >= 0; e--) if (Math.abs(o.get(e)[1] - p[1]) < 6) { if (o.get(e)[0] <= d) add = false; else o.remove(e); } if (add) o.add(v(d, p[1])); }
        for (int pass = 0; pass < 2; pass++) for (var u : near.entrySet()) for (double[] o : u.getValue()) {
            int c = u.getKey(), h2 = (int) Math.rint(o[1] * 2), y = Math.floorDiv(h2, 2); boolean slab = (h2 & 1) == 1; double x = I.X[c], z = I.Z[c]; I.keep[c] = true; int e = (int) (hash(c, y, I.seed + 5) * m.full.length);
            if (pass == 0) { for (int q = -1; q >= -2; q--) if (Joinery.kind(I, x, y + q, z) != 1 || q == -1) if (q == -1) Joinery.set(I, x, y - 1, z, m.full[e]); else I.put(x, y + q, z, m.under); if (slab) Joinery.set(I, x, y, z, m.slab[e] + "[type=bottom]"); if (o[0] < half - .9) for (int q = -3; q > -6; q--) if (Joinery.kind(I, x, y + q, z) != 1) I.put(x, y + q, z, m.under); }
            else for (int q = slab ? 1 : 0; q < 4 + (o[0] < half - .8 ? 1 : 0); q++) { int i = Joinery.index(I, x, y + q, z), k = Mat.kind(I.v[i]); if ((k == 1 || k == 4 || k == 3) && !(I.tag[i] == Volume.BUILT && I.blocks.containsKey(i) && isWay(I.blocks.get(i), m))) { I.v[i] = 0; I.blocks.remove(i); } }
        }
    }
    private static boolean isWay(String s, Paving m) { String n = Joinery.id(s); for (String q : m.full) if (n.equals(q)) return true; for (String q : m.slab) if (n.equals(q)) return true; return false; }
    /** A ledge wound round a stack from (angle a0, height y0) up to its crown. dir = +1 or -1. Returns the points, ending on the crown. */
    static List<double[]> ledge(LargeKit I, Stack s, double a0, double y0, int dir, double grade) {
        List<double[]> P = new ArrayList<>(); double th = a0, y = y0, r = skin(I, s, y0, a0) + .1;
        for (int i = 0; i < 900; i++) { double x = s.cx(y) + Math.cos(th) * r, z = s.cz(y) + Math.sin(th) * r; P.add(v(x, y, z)); int top = I.at(x, z); if (y > s.H * .8 && y >= top - .3) break; double want = 0; for (double e = -.2; e < .25; e += .1) want += skin(I, s, y, th + dir * (e + .12)) / 5; want = clip(want + .1, s.waist * .7, s.crown * .86); r += clip(want - r, -.28, .28); double st = .5 / Math.max(r, 4); th += dir * st; y += .5 * grade; }
        // on over the crown, falling in with the ground
        double[] e = P.get(P.size() - 1); double h = e[1]; for (int i = 1; i < 26; i++) { double q = i * .5, x = e[0] + (s.cx(s.H) - e[0]) / hypot(s.cx(s.H) - e[0], s.cz(s.H) - e[2]) * q, z = e[2] + (s.cz(s.H) - e[2]) / hypot(s.cx(s.H) - e[0], s.cz(s.H) - e[2]) * q; h += clip(I.at(x, z) - h, -.45, .45); P.add(v(x, h, z)); }
        return P;
    }
    /** Points half a block apart along (x, z), each at the height of the ground but never steeper than grade; ends keep the ground's height. */
    static List<double[]> overland(LargeKit I, double[][] line, double grade) { return overland(I, line, grade, Double.NaN, Double.NaN); }
    /** Height of the ground under trees: leaves, limbs and roots do not count. */
    static int bare(LargeKit I, double x, double z) { int y = I.at(x, z); while (y > -I.sea + 1) { int m = Joinery.mat(I, x, y - 1, z); if (Mat.kind(m) == 1 && m != LOG_CHERRY.id && m != LOG.id && m != LOG_DARK.id) return y; y--; } return y; }
    /** Height at which one stands in a column, nearest to y: under an overhang too. */
    static double stand(LargeKit I, double x, double z, double y) { int top = bare(I, x, z); if (!(y == y)) return top; double b = top, d = Math.abs(top - y); for (int k = (int) y + 14; k > y - 14; k--) if (Joinery.solid(I, x, k - 1, z) && !Joinery.solid(I, x, k, z) && !Joinery.solid(I, x, k + 1, z) && Math.abs(k - y) < d) { d = Math.abs(k - y); b = k; } return b; }
    /** The same with the height at both ends given (NaN = top of the ground). */
    static List<double[]> overland(LargeKit I, double[][] line, double grade, double from, double to) {
        List<double[]> P = new ArrayList<>(); for (int i = 0; i + 1 < line.length; i++) { double[] a = line[i], b = line[i + 1]; int n = Math.max(1, (int) Math.ceil(hypot(b[0] - a[0], b[1] - a[1]) * 2)); for (int j = 0; j < n; j++) P.add(v(a[0] + (b[0] - a[0]) * j / n, 0, a[1] + (b[1] - a[1]) * j / n)); } double[] l = line[line.length - 1]; P.add(v(l[0], 0, l[1]));
        int n = P.size(); double[] y = new double[n]; double ref = from; for (int i = 0; i < n; i++) { double t = i / (n - 1.); y[i] = Math.max(stand(I, P.get(i)[0], P.get(i)[2], to == to ? (from == from ? from : I.at(P.get(0)[0], P.get(0)[2])) * (1 - t) + to * t : ref), 1); if (ref == ref) ref = y[i]; } if (from == from) y[0] = from; if (to == to) y[n - 1] = to; double y0 = y[0], y1 = y[n - 1]; y = gauss1(y, 3, true); y[0] = y0; y[n - 1] = y1; double[] lo = y.clone(), up = y.clone(), s = new double[n]; for (int i = 1; i < n; i++) s[i] = s[i - 1] + hypot(P.get(i)[0] - P.get(i - 1)[0], P.get(i)[2] - P.get(i - 1)[2]); double g = clip(Math.max(grade, Math.abs(y1 - y0) / Math.max(s[n - 1] - 2, 1) * 1.15), .1, .98);
        for (int i = 1; i < n; i++) { double e = g * (s[i] - s[i - 1]); lo[i] = Math.min(lo[i], lo[i - 1] + e); up[i] = Math.max(up[i], up[i - 1] - e); } for (int i = n - 2; i >= 0; i--) { double e = g * (s[i + 1] - s[i]); lo[i] = Math.min(lo[i], lo[i + 1] + e); up[i] = Math.max(up[i], up[i + 1] - e); }
        for (int i = 0; i < n; i++) P.get(i)[1] = clip(clip(.5 * lo[i] + .5 * up[i], y1 - g * (s[n - 1] - s[i]), y1 + g * (s[n - 1] - s[i])), y0 - g * s[i], y0 + g * s[i]); return P;
    }

    /** Walks the middle of a finished way cell by cell; where a step is higher than one block or the head would hit something, floor and head room are put right there. Returns how many places. */
    static int mend(LargeKit I, List<double[]> P, String block) {
        List<int[]> l = new ArrayList<>(); for (double[] p : P) { int c = I.cell(p[0], p[2]), y = (int) Math.rint(p[1]); if (!l.isEmpty()) { int[] o = l.get(l.size() - 1); if (o[0] == c) continue; int dx = c % I.nx - o[0] % I.nx, dz = c / I.nx - o[0] / I.nx; if (dx != 0 && dz != 0) l.add(new int[]{o[0] + dx, 0, y}); } l.add(new int[]{c, 0, y}); }
        for (int[] q : l) { int b = 99; for (int k = -3; k <= 3; k++) { int i = q[0] * I.ny + I.sea + q[2] + k; if (Mat.kind(I.v[i - 1]) % 2 == 1 && Mat.kind(I.v[i]) % 2 == 0 && Mat.kind(I.v[i + 1]) % 2 == 0 && Math.abs(k) < Math.abs(b)) b = k; } q[1] = b == 99 ? -999 : q[2] + b; }
        int n = 0; for (int i = 1; i < l.size(); i++) { int[] a = l.get(i - 1), b = l.get(i); int hi = Math.max(a[1], b[1]) + I.sea; if (a[1] > -999 && b[1] > -999 && Math.abs(a[1] - b[1]) < 2 && Mat.kind(I.v[a[0] * I.ny + hi + 1]) % 2 == 0 && Mat.kind(I.v[b[0] * I.ny + hi + 1]) % 2 == 0) continue; n++;
            int u = Math.max(0, i - 4), w = Math.min(l.size() - 1, i + 3), prev = l.get(u)[1] > -999 ? l.get(u)[1] : l.get(u)[2]; for (int j = u; j <= w; j++) { int[] q = l.get(j); int left = w - j, end = l.get(w)[1] > -999 ? l.get(w)[1] : l.get(w)[2], y = (int) clip(j == u ? prev : q[2], Math.max(prev - 1, end - left), Math.min(prev + 1, end + left)); prev = y; int e = q[0] * I.ny + I.sea + y; double x = I.X[q[0]], z = I.Z[q[0]]; if (Mat.kind(I.v[e - 1]) % 2 == 0) Joinery.set(I, x, y - 1, z, block); for (int k = 0; k < 4; k++) if (Mat.kind(I.v[e + k]) % 2 == 1) { I.v[e + k] = 0; I.tag[e + k] = Volume.BUILT; I.blocks.remove(e + k); } q[1] = y; } }
        return n;
    }

    /** Lamps in niches of the rock beside a way, one every so many blocks, on whichever side has rock. */
    static void niches(LargeKit I, List<double[]> P, double off, int every) { for (int i = every; i < P.size() - 8; i += every * 2) for (int j = i, done = 0; j < i + every && j < P.size() - 2 && done == 0; j++) for (int g = -1; g < 2 && done == 0; g += 2) { double[] p = P.get(j), a = P.get(j - 2), b = P.get(j + 2), u = unit(b[0] - a[0], b[2] - a[2]); for (double q = off; q < off + 2 && done == 0; q += .5) { double x = Joinery.mid(p[0] - u[1] * q * g), z = Joinery.mid(p[2] + u[0] * q * g), y = Math.ceil(p[1]) + 1; if (Joinery.mat(I, p[0] - u[1] * (q - 1) * g, y, p[2] + u[0] * (q - 1) * g) != 0) break; if (Joinery.solid(I, x, y, z) && Joinery.solid(I, x, y + 1, z) && Joinery.solid(I, x, y - 1, z) && Joinery.solid(I, p[0] - u[1] * (q + 1.2) * g, y, p[2] + u[0] * (q + 1.2) * g)) { Joinery.set(I, x, y, z, "lantern[hanging=false]"); done = 1; } else if (Joinery.solid(I, x, y, z)) break; } } }
    /** Posts with a rope between them on the open side of a way, every step blocks, where the drop is deeper than three. */
    static void handrail(LargeKit I, List<double[]> P, double off, int step, String post, String rope) {
        final boolean wood = post.endsWith("_fence"); for (int g = -1; g < 2; g += 2) { int[] was = null; for (int i = 2; i < P.size() - 2; i++) {
            double[] p = P.get(i), a = P.get(i - 2), b = P.get(i + 2), u = unit(b[0] - a[0], b[2] - a[2]); double x = Joinery.mid(p[0] - u[1] * off * g), z = Joinery.mid(p[2] + u[0] * off * g); int[] at = {(int) Math.floor(x), (int) Math.floor(z)}; if (was != null && was[0] == at[0] && was[1] == at[1]) continue;
            int y = (int) Math.ceil(p[1] - .01); boolean drop = true; double ox = p[0] - u[1] * (off + 1.6) * g, oz = p[2] + u[0] * (off + 1.6) * g; for (int k = 1; k < 4; k++) if (Joinery.solid(I, ox, y - k, oz)) drop = false; if (!drop || Joinery.solid(I, x, y, z) || Joinery.solid(I, ox, y, oz)) { was = null; continue; }
            for (int k = 1; k < 3; k++) if (!Joinery.solid(I, x, y - k, z)) Joinery.set(I, x, y - k, z, k == 1 ? wood ? "mangrove_planks" : "stone_bricks" : (wood ? "mangrove_stairs[facing=" : "stone_brick_stairs[facing=") + Joinery.FACE[Joinery.face(p[0] - x, p[2] - z)] + ",half=top]"); if (was != null && Math.abs(was[0] - at[0]) + Math.abs(was[1] - at[1]) == 2 && !Joinery.solid(I, was[0] + .5, y, at[1] + .5) && Joinery.solid(I, was[0] + .5, y - 1, at[1] + .5)) Joinery.set(I, was[0] + .5, y, at[1] + .5, post); Joinery.set(I, x, y, z, post); was = at;
        } }
    }

    // ---------------------------------------------------------------- places for the pack, fairways
    /** No land reaches the rim of the drawing: whatever comes near it falls to the sea floor along an uneven shore. Call when the height field is finished. */
    static void rim(LargeKit I, double[] h) {
        long sd = I.seed + 3300; int hx = I.nx / 2, hz = I.nz / 2; for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], q = Math.min(hx - Math.abs(x), hz - Math.abs(z)); if (q > 70 || h[c] < -9) continue; double m = q - 19 + 7 * fbm(x / 23, z / 23, sd, 3); h[c] = Math.min(h[c], m > 0 ? 1 + m * .95 : Math.max(-12, m * .75)); }
    }
    /** Lets a swimmer out of the water: round (x, z) the natural shore rises from the water's level by one block for every block of way. Built things stay as they are. */
    static void shoal(LargeKit I, double x, double z, double R) {
        int[] d = new int[I.n2], q = new int[I.n2]; Arrays.fill(d, 99); int b = 0; int s = I.sea, ny = I.ny; for (int c = 0; c < I.n2; c++) if (hypot(I.X[c] - x, I.Z[c] - z) < R && I.v[c * ny + s - 1] == I.fluid.id && Mat.kind(I.v[c * ny + s]) != 1) { d[c] = 0; q[b++] = c; }
        for (int a = 0; a < b; a++) { int c = q[a]; if (d[c] >= 4) continue; for (int e : new int[]{c + 1, c - 1, c + I.nx, c - I.nx}) { if (e < 0 || e >= I.n2 || d[e] < 99 || hypot(I.X[e] - x, I.Z[e] - z) >= R || Mat.kind(I.v[e * ny + s + 4]) == 1) continue; int k = e * ny + s + d[c]; d[e] = d[c] + 1; q[b++] = e; for (int y = 0; y < 4; y++) { int i = k + y; if (I.v[i] != 0 && Mat.kind(I.v[i]) == 1 && !I.blocks.containsKey(i) && I.v[i] != CHEST.id && Mat.kind(I.v[i + 4 - y]) != 1) I.v[i] = 0; } } }
    }
    /** Rungs by which a swimmer comes up a wall: from (x, z) the wall is looked for in direction f; hi = feet on top of it. */
    static boolean rungs(LargeKit I, double x, double z, int f, int hi) {
        double fx = Joinery.DX[f], fz = Joinery.DZ[f]; x = Joinery.mid(x); z = Joinery.mid(z); for (int n = 0; n < 12 && !Joinery.solid(I, x + fx, -1, z + fz); n++) { x += fx; z += fz; } for (int y = -2; y < hi; y++) if (!Joinery.solid(I, x + fx, y, z + fz) || Joinery.solid(I, x, y, z)) return false; for (int y = hi; y < hi + 2; y++) if (Joinery.solid(I, x, y, z) || Joinery.solid(I, x + fx, y, z + fz) && !I.blocks.getOrDefault(Joinery.index(I, x + fx, y, z + fz), "").contains("_wall")) return false; if (Joinery.mat(I, x, -1, z) != I.fluid.id) return false;
        for (int y = -2; y < hi; y++) Joinery.set(I, x, y, z, "ladder[facing=" + Joinery.FACE[f + 2 & 3] + (y < 0 ? ",waterlogged=true]" : "]")); for (int y = hi; y < hi + 2; y++) Spans.clear(I, x + fx, y, z + fz); return true;
    }
    /** Declares level ground for the pack's structures, widest first; wanted places are asked first. Returns how many were found. */
    static int sites(LargeKit I, int most, int least, List<double[]> wanted) {
        final int[] f = I.floor(); boolean[] bad = I.mask((x, z, c) -> f[c] < I.sea || I.keep != null && I.keep[c]);
        for (double[] b : I.boxes) if (b[4] > 0) for (int c = 0; c < I.n2; c++) if (I.X[c] > b[0] - 2 && I.X[c] < b[3] + 2 && I.Z[c] > b[2] - 2 && I.Z[c] < b[5] + 2) bad[c] = true;
        boolean[] good = new boolean[I.n2]; for (int c = 0; c < I.n2; c++) good[c] = !bad[c]; double[] free = I.edt(good); List<int[]> all = new ArrayList<>(); int step = I.nx > 450 ? 6 : 4;
        for (double[] w : wanted) all.add(room(I, f, free, I.lcell(w[0], w[1]))); for (int j = step; j < I.nz - step; j += step) for (int i = step; i < I.nx - step; i += step) { int c = j * I.nx + i; if (free[c] >= least && f[c] > I.sea) { int[] q = room(I, f, free, c); if (q[1] >= least) all.add(q); } }
        int k = wanted.size(); all.subList(k, all.size()).sort((a, b) -> b[1] != a[1] ? b[1] - a[1] : a[0] - b[0]); List<int[]> out = new ArrayList<>();
        for (int[] q : all) { if (out.size() >= most) break; if (q[1] < least) continue; boolean ok = true; for (int[] o : out) if (hypot(I.X[o[0]] - I.X[q[0]], I.Z[o[0]] - I.Z[q[0]]) < o[1] + q[1] + 4) { ok = false; break; } if (ok) out.add(q); }
        for (int[] q : out) I.site(I.X[q[0]], I.Z[q[0]], q[1]); return out.size();
    }
    private static int[] room(LargeKit I, int[] f, double[] free, int c) { int got = 0; double x = I.X[c], z = I.Z[c]; for (int q = 4; q <= 72 && q <= free[c]; q += 4) { int off = 0; for (int a = 0; a < 24; a++) if (Math.abs(f[I.lcell(x + q * Math.cos(a * .2618), z + q * Math.sin(a * .2618))] - f[c]) > 2 + q * .05) off++; if (off > 1) break; got = q; } return new int[]{c, got}; }
    /** Reef, kelp and rubble stay four blocks below the surface wherever the sea floor is deeper, so rafts pass over them. */
    static void draft(LargeKit I) { for (int c = 0; c < I.n2; c++) if (I.f[c] < I.sea - 4) for (int y = I.sea - 4; y < I.sea; y++) if (I.get(c, y) != 0 && I.tag[c * I.ny + y] != Volume.BUILT && I.get(c, y) != WATER.id) I.set(c, y, WATER); }
    /** Outermost shore seen from p along (dx, dz), at most 95 blocks away: inlets on the way do not count. */
    static double[] outer(LargeKit I, double[] h, double[] p, double dx, double dz) { double x = p[0], z = p[1], ox = x, oz = z; for (int g = 0; g < 95 && I.inside(x + dx * 14, z + dz * 14); g++) { x += dx; z += dz; if ((h == null ? I.at(x, z) - 1 : at(I, h, new double[]{x, z})) > .4) { ox = x; oz = z; } } return v(ox + dx, oz + dz); }
    /** Deep water in front of a landing, from the shore at p straight out along (dx, dz) to the edge of the grid. Works on heights, before the rock is built. */
    static void roadstead(LargeKit I, double[] h, double[] p, double dx, double dz, double half) {
        double[] q0 = outer(I, h, p, dx, dz); double x = q0[0], z = q0[1]; final double sx = x, sz = z; long sd = I.seed + 53;
        I.edit(h, (q, X, Z, c) -> { double o = (X - sx) * dx + (Z - sz) * dz, w = Math.abs((X - sx) * dz - (Z - sz) * dx); return o > 1 && w < half + 9 ? Math.min(q, Math.max(-6.5, -.6 - (o - 1) * .75) + Math.max(0, w - half + 4 * fbm(X / 11, Z / 11, sd, 2)) * .85) : q; });
    }
}
