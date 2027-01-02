package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.design2.Ground.*;

/** Where a ship lands on a large island: a level shelf on the shore, deep water before it, a quay, and the village round the way inland. */
final class Port {
    final double[] pad; final int d; final double qx, qz; double[] q0, pr; Settlement s; /** The island's own road from the exit on, if there is one already: no house goes up on it. */ List<double[]> road = List.of();
    private Port(double[] pad, int d) { this.pad = pad; this.d = d; qx = Joinery.DX[d]; qz = Joinery.DZ[d]; }
    /** Levels the shelf in a height field, on the shore near a place, looking away from (cx, cz). wide = half its length. Call dredge() once the sea floor is in. */
    /** In a bay the shore is the first one with open water before it; on an open coast the last land within reach. */
    private boolean bay; private static double[] edge(LargeKit I, double[] h, double[] p, double qx, double qz, boolean bay) { if (!bay) return outer(I, h, p, qx, qz); double x = p[0], z = p[1]; for (int g = 0, wet = 0; g < 95; g++) { x += qx; z += qz; wet = (h == null ? I.at(x, z) - 1 : at(I, h, new double[]{x, z})) > .4 ? 0 : wet + 1; if (wet == 14) return v(x - qx * 13, z - qz * 13); } return outer(I, h, p, qx, qz); }
    static Port shelf(LargeKit I, double[] h, double[] near, double cx, double cz, double wide, double level) { return shelf(I, h, near, cx, cz, wide, level, false); }
    static Port shelf(LargeKit I, double[] h, double[] near, double cx, double cz, double wide, double level, boolean bay) {
        int d = Joinery.face(near[0] - cx, near[1] - cz); double[] from = near.clone(); double qx = Joinery.DX[d], qz = Joinery.DZ[d]; for (int i = 0; i < 90 && at(I, h, from) < .5; i++) { from[0] -= qx; from[1] -= qz; } double[] sh = edge(I, h, from, qx, qz, bay); Port p = new Port(v(sh[0] - qx * 27, sh[1] - qz * 27), d); p.bay = bay; for (double o = -wide; o <= wide; o += 13) set(h, I.pad(h, p.pad[0] - qz * o, p.pad[1] + qx * o, 14, level, 10)); return p;
    }
    private final List<double[][]> past = new ArrayList<>();
    /** The island's own roads near the port: no house stands on them. Call before build. */
    Port past(List<LargeKit.Trail> roads) { for (LargeKit.Trail t : roads) past.add(t.line()); return this; }
    void dredge(LargeKit I, double[] h) { rim(I, h); roadstead(I, h, pad, qx, qz, 17); }
    /** Quay, main lane from it over the shelf toward exit (where the island's own road takes over), a cross lane, and the houses. */
    Port build(LargeKit I, Setting k, long seed, Mat turf, double[] exit, double wide, int homes, int works, int stalls, int stores, int halls, String name) {
        s = new Settlement(I, k, seed).turf(turf); q0 = edge(I, null, pad, qx, qz, bay); q0[0] = Joinery.mid(q0[0] - qx * 2); q0[1] = Joinery.mid(q0[1] - qz * 2); s.quay(q0[0], q0[1], (int) qx, (int) qz, 9); s.lane(s.route(q0[0] - qx, q0[1] - qz, pad[0], pad[1]), 3.2); s.reserve(exit[0], exit[1], 4.5); for (int i = 0; i < road.size(); i += 4) if (hypot(road.get(i)[0] - exit[0], road.get(i)[2] - exit[1]) > 5) s.reserve(road.get(i)[0], road.get(i)[2], 3.6); s.lane(s.route(pad[0], pad[1], exit[0], exit[1]), 3.2);
        for (int g = -1; g < 2; g += 2) { double[] e = v(pad[0] - qz * wide * g, pad[1] + qx * wide * g); if (I.at(e[0], e[1]) > 1) s.lane(s.route(pad[0], pad[1], e[0], e[1]), 3.2); } for (double[][] l : past) for (int i = 0; i < l.length; i += 2) if (hypot(l[i][0] - pad[0], l[i][1] - pad[1]) < 150) s.reserve(l[i][0], l[i][1], 4); s.settle(homes, works, stalls, stores, halls); s.finish(name); hold(I, s); pr = v(q0[0] + qx * 11, q0[1] + qz * 11); I.raft(pr[0] + qx * 8 - qz * 8, pr[1] + qz * 8 + qx * 8); return this;
    }
    /** Keeps woods off what a village uses. */
    static void hold(LargeKit I, Settlement s) { if (I.keep == null) I.keep = new boolean[I.n2]; for (int c = 0; c < I.n2; c++) if (!s.free(c)) I.keep[c] = true; }
    /** A road over open ground from a to b that goes round steep places, in the given paving; returns its points. */
    static List<double[]> road(LargeKit I, double[] a, double[] b, double from, double to, double half, Paving m, double grade) {
        double[][] rt = new Settlement(I, Setting.TEMPERATE, I.seed + 9).route(a[0], a[1], b[0], b[1]); List<double[]> p = new ArrayList<>(); for (int i = 0; i < rt.length; i += 2) p.add(rt[i]); if (p.get(p.size() - 1) != rt[rt.length - 1]) p.add(rt[rt.length - 1]); if (p.size() < 3) p.add(1, v((a[0] + b[0]) / 2, (a[1] + b[1]) / 2)); List<double[]> r = overland(I, spline(p.toArray(double[][]::new), 4), grade, from, to); way(I, r, half, m); return r;
    }
    /** The same, but it keeps three blocks away from the houses of a village. */
    static List<double[]> road(LargeKit I, Settlement s, double[] a, double[] b, double from, double to, double half, Paving m, double grade) {
        double[] near = I.edt((x, z, c) -> s.lane(c) || s.free(c)); float[] h = new float[I.n2], e = new float[I.n2]; for (int c = 0; c < I.n2; c++) { int g = s.w.ground(c); h[c] = g; e[c] = s.lane(c) ? 0 : near[c] < .5 ? 400 : near[c] < 4 ? 40 : g < 1 ? 60 : 0; } int[] q = Terrain.walk(I.nx, I.nz, h, e, 2.2f, I.cell(a[0], a[1]), I.cell(b[0], b[1])); List<double[]> p = new ArrayList<>(); for (int i = 0; i < q.length; i += 6) p.add(v(I.X[q[i]], I.Z[q[i]])); p.add(b); if (p.size() < 3) p.add(1, v((a[0] + b[0]) / 2, (a[1] + b[1]) / 2)); List<double[]> r = overland(I, spline(p.toArray(double[][]::new), 4), grade, from, to); way(I, r, half, m); return r;
    }
    /** Lamps on short pillars beside a road. */
    static void lamps(LargeKit I, List<double[]> road, int every, double off, String pillar, String cap) {
        for (int i = every / 2; i < road.size() - 12; i += every) for (int g = -1, done = 0; g < 2 && done == 0; g += 2) { double[] a = road.get(Math.max(0, i - 2)), b = road.get(i + 2), u = unit(b[0] - a[0], b[2] - a[2]); double x = Joinery.mid(road.get(i)[0] - u[1] * off * g), z = Joinery.mid(road.get(i)[2] + u[0] * off * g); int y = I.at(x, z); if (y < 1 || Math.abs(y - road.get(i)[1]) > 2.5) continue; for (int q = -2; q < 2; q++) Joinery.set(I, x, y + q, z, pillar); Joinery.set(I, x, y + 2, z, cap); Joinery.set(I, x, y + 3, z, "lantern[hanging=false]"); done = 1; } }
}
