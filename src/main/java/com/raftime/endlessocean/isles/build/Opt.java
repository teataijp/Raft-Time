package com.raftime.endlessocean.isles.build;

/** Optional arguments of skin, forest, scatter and plant, under the names the Python kit uses. Unset values keep the kit's defaults. */
public final class Opt {
    Volume.Cell where; boolean[] on; Mat under = Mat.DIRT, beach = Mat.SAND, bed = Mat.SAND; int depth = 3; Integer lo, hi; double beachH = 2; Double slope;
    double s0 = .8, s1 = 1.25; int h0 = 1, h1 = 2, gap = 4, flat = 3; boolean sea;
    public static Opt o() { return new Opt(); }
    /** 0..1 per cell: likelihood for plants, more than 0 = yes for skin. */
    public Opt where(Volume.Cell f) { where = f; return this; }
    public Opt where(double[] f) { return where((x, z, c) -> f[c]); }
    public Opt where(boolean[] f) { return where((x, z, c) -> f[c] ? 1 : 0); }
    /** Only on these ground materials. */
    public Opt on(Mat... m) { on = Mat.set(m); return this; }
    public Opt under(Mat m) { under = m; return this; }
    public Opt depth(int d) { depth = d; return this; }
    /** null = no beach. */
    public Opt beach(Mat m) { beach = m; return this; }
    public Opt beachH(double h) { beachH = h; return this; }
    /** null = leave the seabed alone. */
    public Opt bed(Mat m) { bed = m; return this; }
    public Opt slope(double s) { slope = s; return this; }
    /** Lowest and highest ground, in blocks above the sea. */
    public Opt lo(int h) { lo = h; return this; }
    public Opt hi(int h) { hi = h; return this; }
    public Opt size(double a, double b) { s0 = a; s1 = b; return this; }
    /** Stack height: exactly n, or a up to but not including b. */
    public Opt height(int n) { h0 = n; h1 = n + 1; tall = false; return this; }
    public Opt height(int a, int b) { h0 = a; h1 = b; tall = true; return this; }
    boolean tall;
    /** On the seabed instead of on land (scatter's under=True). */
    public Opt sea() { sea = true; return this; }
    public Opt gap(int g) { gap = g; return this; }
    /** Largest height difference among neighbours (plant). */
    public Opt flat(int f) { flat = f; return this; }
}
