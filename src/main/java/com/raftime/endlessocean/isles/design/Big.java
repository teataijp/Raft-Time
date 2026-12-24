package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/** What the clusters and continents share. */
final class Big {
    private Big() {}
    /** h = n, keeping the array so lambdas can go on using it. */
    static void set(double[] h, double[] n) { System.arraycopy(n, 0, h, 0, h.length); }
    static double[] v(double... a) { return a; }
    static double[] unit(double x, double z) { double q = hypot(x, z); return new double[]{x / q, z / q}; }
    /** Height field at a point. */
    static double at(LargeKit I, double[] h, double[] p) { return h[I.lcell(p[0], p[1])]; }
    static double[] xz(LargeKit I, int c) { return new double[]{c % I.nx - I.nx / 2., c / I.nx - I.nz / 2.}; }
    /** Columns where the test holds, in reading order (np.argwhere). */
    static int[] where(LargeKit I, Volume.Test t) { int[] a = new int[I.n2]; int n = 0; for (int c = 0; c < I.n2; c++) if (t.at(I.X[c], I.Z[c], c)) a[n++] = c; return Arrays.copyOf(a, n); }
    /** Land without the crumbs of up to least columns. */
    static boolean[] land(LargeKit I, Volume.Test t, int least) {
        boolean[] m = I.mask(t); int[] cnt = {0}, l = label(m, I.nx, I.nz, false, cnt), n = new int[cnt[0] + 1]; for (int q : l) n[q]++; for (int c = 0; c < m.length; c++) m[c] = l[c] > 0 && n[l[c]] > least; return m;
    }
    /** 0..1: how much a shore faces the weather, which comes from direction wd. */
    static double[] expo(LargeKit I, double[] d, double wd, double a, double b, double k, long s) { double[] g = I.gau(d, 7), gx = I.gradX(g), gz = I.gradZ(g); double c = Math.cos(wd), n = Math.sin(wd); return I.field((x, z, i) -> sm(a, b, -(gx[i] * c + gz[i] * n) / (hypot(gx[i], gz[i]) + 1e-6) + k * fbm(x / 40, z / 40, s, 2))); }
}
