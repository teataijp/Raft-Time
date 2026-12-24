package com.raftime.endlessocean.isles.build;

/**
 * The random generator the designs were drawn with (numpy's default_rng: SeedSequence, PCG64), draw for draw.
 * Make the same calls in the same order as the Python and you get the very same island.
 */
public final class Rng {
    private long hi, lo, incHi, incLo; private boolean half; private int kept;

    public Rng(long seed) {
        int n = (seed >>> 32) != 0 ? 2 : 1, h = 0x43b0d7e5; int[] e = {(int) seed, (int) (seed >>> 32)}, pool = new int[4]; int[] hc = {h};
        for (int i = 0; i < 4; i++) pool[i] = hash(i < n ? e[i] : 0, hc);
        for (int a = 0; a < 4; a++) for (int b = 0; b < 4; b++) if (a != b) pool[b] = mix(pool[b], hash(pool[a], hc));
        int[] st = new int[8]; h = 0x8b51f9dd; for (int i = 0; i < 8; i++) { int v = pool[i & 3] ^ h; h *= 0x58f38ded; v *= h; st[i] = v ^ v >>> 16; }
        long[] s = new long[4]; for (int i = 0; i < 4; i++) s[i] = st[2 * i] & 0xffffffffL | (long) st[2 * i + 1] << 32;
        incHi = s[2] << 1 | s[3] >>> 63; incLo = s[3] << 1 | 1; step(); long l = lo + s[1]; hi += s[0] + (Long.compareUnsigned(l, lo) < 0 ? 1 : 0); lo = l; step();
    }
    private static int hash(int v, int[] h) { v ^= h[0]; h[0] *= 0x931e8875; v *= h[0]; return v ^ v >>> 16; }
    private static int mix(int a, int b) { int r = a * 0xca01f9dd - b * 0x4973f715; return r ^ r >>> 16; }
    private void step() {
        final long mh = 2549297995355413924L, ml = 4865540595714422341L; long h = Math.unsignedMultiplyHigh(lo, ml) + hi * ml + lo * mh, l = lo * ml;
        lo = l + incLo; hi = h + incHi + (Long.compareUnsigned(lo, l) < 0 ? 1 : 0);
    }
    public long nextLong() { step(); return Long.rotateRight(hi ^ lo, (int) (hi >>> 58)); }
    private int next32() { if (half) { half = false; return kept; } long v = nextLong(); half = true; kept = (int) (v >>> 32); return (int) v; }

    /** 0 up to but not including 1. */
    public double random() { return (nextLong() >>> 11) * 0x1.0p-53; }
    /** One draw per element, like r.random(shape). */
    public double[] random(int n) { double[] a = new double[n]; for (int i = 0; i < n; i++) a[i] = random(); return a; }
    /** r.random(dtype=float32). */
    public float randomF() { return (next32() >>> 8) * 0x1.0p-24f; }
    public double uniform(double a, double b) { return a + (b - a) * random(); }
    public double[] uniform(double a, double b, int n) { double[] v = new double[n]; for (int i = 0; i < n; i++) v[i] = uniform(a, b); return v; }
    private int below(int n) { // 0..n-1
        if (n <= 1) return 0; long m = (next32() & 0xffffffffL) * n; long left = m & 0xffffffffL;
        if (left < n) { long t = (0x100000000L - n) % n; while (left < t) { m = (next32() & 0xffffffffL) * n; left = m & 0xffffffffL; } }
        return (int) (m >>> 32);
    }
    private int upTo(int max) { if (max <= 0) return 0; int m = -1 >>> Integer.numberOfLeadingZeros(max), v; do v = next32() & m; while (v > max); return v; } // numpy shuffles with this one
    public int integers(int n) { return below(n); }
    /** a up to but not including b. */
    public int integers(int a, int b) { return a + below(b - a); }
    public int[] integers(int a, int b, int n) { int[] v = new int[n]; for (int i = 0; i < n; i++) v[i] = integers(a, b); return v; }
    public int choice(int... v) { return v[below(v.length)]; }
    public double choice(double... v) { return v[below(v.length)]; }
    @SafeVarargs public final <T> T pick(T... v) { return v[below(v.length)]; }
    public <T> T pick(java.util.List<T> v) { return v.get(below(v.size())); }
    public void shuffle(int[] a) { for (int i = a.length - 1; i > 0; i--) { int j = upTo(i), t = a[i]; a[i] = a[j]; a[j] = t; } }
    public <T> void shuffle(java.util.List<T> a) { for (int i = a.size() - 1; i > 0; i--) java.util.Collections.swap(a, i, upTo(i)); }
    public int[] permutation(int n) { int[] a = new int[n]; for (int i = 0; i < n; i++) a[i] = i; shuffle(a); return a; }

    private static final double R = 3.6541528853610088, IR = 0.27366123732975828; private static final long[] KI = new long[256]; private static final double[] WI = new double[256], FI = new double[256];
    static {
        double v = 0.00492867323399, two = 0x1.0p52, f = Math.exp(-.5 * R * R), x = R; WI[255] = R / two; FI[255] = f; KI[0] = (long) (R * f / v * two); WI[0] = v / f / two; FI[0] = 1; KI[1] = 0;
        for (int i = 254; i >= 1; i--) { double p = x; x = Math.sqrt(-2 * Math.log(v / p + Math.exp(-.5 * p * p))); KI[i + 1] = (long) (x / p * two); WI[i] = x / two; FI[i] = Math.exp(-.5 * x * x); }
    }
    public double normal() {
        for (;;) {
            long r = nextLong(); int i = (int) (r & 255); r >>>= 8; boolean neg = (r & 1) != 0; long a = r >>> 1 & 0xfffffffffffffL; double x = a * WI[i]; if (neg) x = -x; if (a < KI[i]) return x;
            if (i == 0) for (;;) { double xx = -IR * Math.log1p(-random()), yy = -Math.log1p(-random()); if (yy + yy > xx * xx) return (a >>> 8 & 1) != 0 ? -(R + xx) : R + xx; }
            if ((FI[i - 1] - FI[i]) * random() + FI[i] < Math.exp(-.5 * x * x)) return x;
        }
    }
    public double normal(double mean, double sd) { return mean + sd * normal(); }
    private double gamma(double shape) {
        double b = shape - 1 / 3., c = 1 / Math.sqrt(9 * b);
        for (;;) { double x, v; do { x = normal(); v = 1 + c * x; } while (v <= 0); v = v * v * v; double u = random(); if (u < 1 - .0331 * x * x * x * x || Math.log(u) < .5 * x * x + b * (1 - v + Math.log(v))) return b * v; }
    }
    /** n shares that add up to 1; larger alpha makes them more even. alpha at least 1. */
    public double[] dirichlet(int n, double alpha) { double[] a = new double[n]; double s = 0; for (int i = 0; i < n; i++) s += a[i] = gamma(alpha); for (int i = 0; i < n; i++) a[i] *= 1 / s; return a; }
}
