package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.Ground.*;

/** What the grand islands 91-96 share: ground made from the owner's plan, level places, trails long enough for their climb, stone bridges and shafts. */
final class Vast {
    private Vast() {}
    /** The plan as land: relief of the sketch on a coast broken in the large, d = blocks from the shore (+ on land). Nothing comes nearer than margin to the edge of the grid. */
    record Base(double[] rel, double[] d, boolean[] land) {}
    static Base base(LargeKit I, Sketch K, double amp, int margin) {
        long s = I.seed; double[] rel = I.field((x, z, c) -> K.at(x + amp * fbm(x / 70, z / 70, s + 1, 4), z + amp * fbm(x / 70, z / 70, s + 2, 4))); boolean[] land = land(I, (x, z, c) -> rel[c] > .05 && I.nx / 2. - margin - Math.max(Math.abs(x), Math.abs(z)) + 9 * fbm(x / 30, z / 30, s + 3, 2) > 0, 400); return new Base(rel, I.gau(I.sdist(land), 1.5), land);
    }
    /** Height of a mountain range along (x, z) points with a height at each: ridges between summits hang by sag, flanks fall away over wide blocks. */
    static double[] range(LargeKit I, double[][] p, double[] hi, double wide, double sag) {
        Volume.Line l = I.seg(p); int k = p.length; return I.field((x, z, c) -> { double e = clip(1 - l.d()[c] / (wide * (1 + .25 * fbm(x / 62, z / 62, I.seed + 4, 2))), 0, 1); if (e <= 0) return 0; double t = l.t()[c] * (k - 1); int i = clip((int) t, 0, k - 2); double q = t - i; return (hi[i] * (1 - q) + hi[i + 1] * q) * (1 - sag * 4 * q * (1 - q)) * Math.pow(e, 1.15); });
    }

    /** The flattest free circle of radius R among places where ok holds everywhere; keeps gap from those in taken and joins them. Null when there is no room. */
    static double[] plain(LargeKit I, double[] h, Volume.Test ok, double R, double gap, List<double[]> taken) {
        int step = Math.max(5, (int) (R / 6)); double[] best = null, room = I.edt(I.mask(ok)); double bs = 1e9; for (int j = step; j < I.nz; j += step) for (int i = step; i < I.nx; i += step) { int c = j * I.nx + i; if (room[c] < R) continue; double x = I.X[c], z = I.Z[c]; boolean free = true; for (double[] t : taken) if (hypot(x - t[0], z - t[1]) < R + t[2] + gap) { free = false; break; } if (!free) continue; double lo = 1e9, hi = -1e9; for (int a = 0; a < 16; a++) { double q = R * (a % 2 == 0 ? .95 : .55), w = h[I.lcell(x + q * Math.cos(a * .3927), z + q * Math.sin(a * .3927))]; lo = Math.min(lo, w); hi = Math.max(hi, w); } double s = hi - lo + 14 * hash(i, j, I.seed + 77); if (s < bs) { bs = s; best = v(x, z, R); } }
        if (best != null) taken.add(best); return best;
    }
    /** Levels a place and eases it into the land around. */
    static void level(LargeKit I, double[] h, double[] p, double lo, double hi, Volume.Test may) {
        double sum = 0; int n = 0; for (int a = -12; a < 13; a += 3) for (int b = -12; b < 13; b += 3) { sum += h[I.lcell(p[0] + a, p[1] + b)]; n++; } double lv = clip(sum / n, lo, hi), R = p[2]; long s = I.seed + (long) (p[0] * 7 + p[1]);
        I.edit(h, (w, x, z, c) -> { if (w <= 0) return w; double q = hypot(x - p[0], z - p[1]); if (q > R * 2 + 60 || !may.at(x, z, c)) return w; q += R * .16 * (fbm(x / R, z / R, s, 3) - .6) - R; double t = lv + .5 * fbm(x / 17, z / 17, s + 5, 2), e = Math.max(q, 0); return clip(w, t - e * .55 - e * e * .02, t + e * .55 + e * e * .02); });
    }
    /** Weather side of the coast, 0..1. */
    static double[] expo(LargeKit I, double[] d, double wd, double a, double b, long s) { double[] g = I.gau(d, 7), gx = I.gradX(g), gz = I.gradZ(g); double c = Math.cos(wd), n = Math.sin(wd); return I.field((x, z, i) -> sm(a, b, -(gx[i] * c + gz[i] * n) / (hypot(gx[i], gz[i]) + 1e-6) + .35 * fbm(x / 40, z / 40, s, 2))); }
    /** Cliffs on the weather side, beaches elsewhere. */
    static void shores(LargeKit I, double[] h, double[] d, double[] ex, double high) { long s = I.seed; I.edit(h, (w, x, z, c) -> { if (w <= 0) return w; double q = d[c]; w = Math.max(w, (high + high * .6 * fbm(x / 40, z / 40, s + 7, 3)) * ex[c] * sm(40, 3, q) * sm(.5, 4, q)); if (ex[c] < .4) w = Math.min(w, .9 + q * .4 + Math.pow(Math.max(q - 14, 0), 1.35) * .5); return w; }); }
    /** A trail shaped into the height field, bent farther round until each leg is long enough for its climb. avoid = extra cost per column or null. */
    static LargeKit.Trail climb(LargeKit I, double[] h, double[][] pts, double w, double[] avoid) {
        double k = 5; LargeKit.Trail t = null; for (int i = 0; i < 4; i++, k *= 1.9) { t = I.trail(h, pts, w, k, 13, .5, avoid, 1.5); double[][] l = t.line(); double L = 0, up = 0; for (int j = 1; j < l.length; j++) L += hypot(l[j][0] - l[j - 1][0], l[j][1] - l[j - 1][1]); for (int j = 1; j < pts.length; j++) up += Math.abs(Math.max(at(I, h, pts[j]), 1) - Math.max(at(I, h, pts[j - 1]), 1)); if (up < L * .62) break; } return t;
    }
    /** The road itself, laid when the rock stands: along a trail's line, half a block apart. */
    static List<double[]> lay(LargeKit I, double[][] line, double y0, double y1, double half, Paving m) { List<double[]> p = new ArrayList<>(); for (int i = 0; i < line.length; i += 3) p.add(line[i]); if (p.get(p.size() - 1) != line[line.length - 1]) p.add(line[line.length - 1]); List<double[]> r = overland(I, p.toArray(double[][]::new), .5, y0, y1); way(I, r, half, m); return r; }

    /** A stone bridge of round arches from a to b (x, y of the feet, z): piers with cutwaters down to the bed, a parapet, lamps on the piers. half = half width of the road. */
    static List<double[]> arches(LargeKit I, double[] a, double[] b, int half, double rise, double span, String block, String slab, String wall, String trim) {
        double L = hypot(b[0] - a[0], b[2] - a[2]), ux = (b[0] - a[0]) / L, uz = (b[2] - a[2]) / L; int n = Math.max(1, (int) Math.round(L / span)); double sp = L / n, open = sp / 2 - 1.6; List<double[]> P = new ArrayList<>(); for (double t = 0; t <= L; t += .5) P.add(v(a[0] + ux * t, a[1] + (b[1] - a[1]) * t / L + rise * Math.sin(Math.PI * t / L), a[2] + uz * t)); if (I.keep == null) I.keep = new boolean[I.n2];
        for (int c = 0; c < I.n2; c++) { double x = I.X[c] - a[0], z = I.Z[c] - a[2]; if (Math.abs(x) > L + 9 || Math.abs(z) > L + 9) continue; double t = x * ux + z * uz, w = Math.abs(-x * uz + z * ux); if (t < -3 || t > L + 3 || w > half + 4) continue;
            double s = clip(t / L, 0, 1), y = a[1] + (b[1] - a[1]) * s + rise * Math.sin(Math.PI * s), m = mod(t, sp), in = Math.abs(m - sp / 2), pier = Math.min(m, sp - m); int top = (int) Math.floor(y + .01), f = I.floor(c) - I.sea; boolean deck = w <= half + 1, foot = pier < 1.7 && w <= half + 3 - pier || t < 0 || t > L, arch = in < open && t > 0 && t < L; double vault = arch ? top - 2.4 - open * .75 * (1 - Math.sqrt(1 - in * in / open / open)) : -99; if (!deck && !foot) continue;
            for (int k = deck ? top - 1 : Math.min(top - 4, 3); k > -I.sea; k--) { if (arch && !foot && k <= vault) break; if (k < f - 1 && k < top - 2) break; Joinery.set(I, I.X[c], k, I.Z[c], pier < 1.7 && (k == top - 3 || k == 3 || k == -1) || arch && k <= vault + 1.4 && w > half ? trim : block); }
            if (!deck) continue; I.keep[c] = true; boolean up = y - top >= .5; for (int k = top; k < top + 5; k++) Spans.clear(I, I.X[c], k, I.Z[c]); if (w > half) { boolean post = pier < .8 && t > 2 && t < L - 2; Joinery.set(I, I.X[c], top, I.Z[c], post ? trim : wall); if (up || post) Joinery.set(I, I.X[c], top + 1, I.Z[c], post ? trim : wall); if (post) Joinery.set(I, I.X[c], top + 2, I.Z[c], "lantern[hanging=false]"); } else if (up) Joinery.set(I, I.X[c], top, I.Z[c], slab + "[type=bottom]"); }
        return P;
    }
    /** A ledge that winds down inside a round shaft from the rim to the floor; returns its points. */
    static List<double[]> shaft(LargeKit I, double x, double z, double R, double top, double floor, double a0, int dir, Paving m) { double r = R - 1.6, turn = (top - floor) / .46 / r; int n = (int) (turn * r * 2); List<double[]> p = new ArrayList<>(); for (int i = 8; i > 0; i--) p.add(v(x + Math.cos(a0) * (r + i * .5), top, z + Math.sin(a0) * (r + i * .5))); for (int i = 0; i <= n; i++) { double a = a0 + dir * turn * i / n; p.add(v(x + Math.cos(a) * r, top + (floor - top) * i / n, z + Math.sin(a) * r)); } way(I, p, 1.5, m); return p; }
    /** Sea cave in the nearest cliff: passage and round chamber. Returns the middle or null. */
    static double[] seaCave(LargeKit I, double[] h, double x, double z, double r) {
        double bx = 0, bz = 0; int bd = 999; for (int a = 0; a < 48; a++) { double c = Math.cos(a * .1309), s = Math.sin(a * .1309); for (int q = 4; q < Math.min(bd, 90); q++) if (h[I.lcell(x + c * q, z + s * q)] < -1.5 && h[I.lcell(x + c * (q + 6), z + s * (q + 6))] < -2) { bd = q; bx = c; bz = s; break; } } if (bd > 70) return null;
        double in = Math.max(bd - 17 - r, 0), cx = x + bx * in, cz = z + bz * in, mx = x + bx * (bd - 9), mz = z + bz * (bd - 9); I.ball(cx, 2.5, cz, r, null, Math.min(r * .8, 7)); I.tube(new double[][]{{x + bx * (bd + 6), 1, z + bz * (bd + 6)}, {mx - bz * 4, 1.2, mz + bx * 4}, {cx, 2, cz}}, v(4, 3.2, 4), null); return v(cx, cz, bx, bz);
    }
    /** Relief of the climate map from the height of plain land. */
    static double relief(double h) { return h < 3 ? -.5 * sm(3.2, 1.5, h) : h < 18 ? 0 : h < 34 ? .45 * sm(18, 34, h) : .45 + .55 * sm(34, 78, h); }
    /** A lamp post with a small roof where ways part: stone foot, four posts, a hipped cap, the lantern on a chain below it. */
    static void shrine(LargeKit I, double x, double z, String post, String roof, String foot) {
        double X = Joinery.mid(x), Z = Joinery.mid(z); int y = bare(I, X, Z); for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) { for (int k = 0; k < 7; k++) Spans.clear(I, X + a, y + k, Z + b); int m = Math.max(Math.abs(a), Math.abs(b)); if (m < 2) for (int k = -1; k > -4; k--) Joinery.set(I, X + a, y + k, Z + b, foot); if (Math.abs(a) == 1 && Math.abs(b) == 1) for (int k = 0; k < 4; k++) Joinery.set(I, X + a, y + k, Z + b, k == 0 ? foot : post); if (m == 2) Joinery.set(I, X + a, y + 4, Z + b, roof + "_stairs[facing=" + (Math.abs(a) >= Math.abs(b) ? a > 0 ? "west" : "east" : b > 0 ? "north" : "south") + "]"); else { Joinery.set(I, X + a, y + 4, Z + b, roof + "_planks"); Joinery.set(I, X + a, y + 5, Z + b, m == 0 ? roof + "_planks" : roof + "_slab[type=bottom]"); } }
        Joinery.set(I, X, y + 3, Z, "chain[axis=y]"); Joinery.set(I, X, y + 2, Z, "lantern[hanging=true]"); I.clear(X, Z, 4);
    }
    /** A camera for the drawing board. */
    static void cam(LargeKit I, String n, double[] eye, double[] aim) { I.label(eye[0], eye[2], "eye: " + n, (int) Math.floor(eye[1])); I.label(aim[0], aim[2], "aim: " + n, (int) Math.floor(aim[1])); }
    /** Where one stands in a hollow, looked for downward from a height inside it. */
    static int under(LargeKit I, double x, double z, int from) { int y = from; while (y > -6 && !Joinery.solid(I, x, y - 1, z)) y--; return y; }
    /** Finishes a village that is not the landing: its walks start at the island's quay, and no ship is asked to sail to it. */
    static List<Volume.Need> inland(LargeKit I, Settlement s, String name) { int a = I.anchors.size(), n = I.needs.size(); s.finish(name); for (int i = I.anchors.size() - 1; i >= a; i--) if (I.anchors.get(i).kind().equals(Anchor.LANDING)) I.anchors.remove(i); List<Volume.Need> w = new ArrayList<>(I.needs.subList(n, I.needs.size())); I.needs.subList(n, I.needs.size()).clear(); w.removeIf(Volume.Need::sail); Port.hold(I, s); return w; }
    static void walks(LargeKit I, List<Volume.Need> w, double[] from) { for (Volume.Need q : w) I.mustWalk(q.name(), from[0], from[1], q.bx(), q.by(), q.bz(), q.r()); }
    /** An islet put into water stands on the bottom: whatever sand or gravel hangs within r of a place goes down to the bed. */
    static void foot(LargeKit I, double x, double z, double r) { for (double a = -r; a <= r; a++) for (double b = -r; b <= r; b++) { if (hypot(a, b) > r) continue; int c = I.cell(x + a, z + b), y = I.sea + 6; if (c < 0) continue; while (y > 1 && I.get(c, y) != SAND.id && I.get(c, y) != GRAVEL.id) y--; int m = I.get(c, y); if (y < 2) continue; while (y > 1 && I.get(c, y) == m) y--; for (; y > 0 && I.get(c, y) == I.fluid.id; y--) I.set(c, y, y % 3 == 0 ? STONE : Mat.of(m)); } }
    /** Where a road runs over the trodden lane of a village the lane under it is plain earth. */
    static void lanes(LargeKit I) {
        for (int i = 1; i < I.v.length - 1; i++) if (I.v[i] == PATH.id && (Mat.kind(I.v[i + 1] & 255) & 1) == 1 && !I.blocks.containsKey(i)) I.v[i] = DIRT.id;
        for (Map.Entry<Integer, String> q : I.blocks.entrySet()) if (q.getValue().endsWith("dirt_path") && (Mat.kind(I.v[q.getKey() + 1] & 255) & 1) == 1) { q.setValue("minecraft:dirt"); I.v[q.getKey()] = DIRT.id; }
    }
    /** Flat wet edges: where a bank stands one block above the sea its first row goes down to the water's level, so that whoever swims there can walk out. */
    static void strand(LargeKit I, boolean[] where) {
        int S = I.sea; int[] f = I.floor(), D = {1, -1, I.nx, -I.nx}; for (int c = I.nx; c < I.n2 - I.nx; c++) { if (!where[c] || f[c] != S || I.tag[c * I.ny + S] == Volume.BUILT || I.get(c, S + 1) != 0 || Mat.kind(I.get(c, S - 1)) != 1) continue; boolean wet = false; for (int d : D) wet |= f[c + d] < S && I.get(c + d, S - 1) == I.fluid.id && I.get(c + d, S) == 0; if (!wet) continue; int m = I.get(c, S); I.set(c, S, AIR); I.set(c, S - 1, Mat.of(m)); I.blocks.remove(c * I.ny + S); I.blocks.remove(c * I.ny + S - 1); }
    }
}
