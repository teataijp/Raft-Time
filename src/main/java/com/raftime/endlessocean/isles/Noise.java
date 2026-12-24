package com.raftime.endlessocean.isles;

/** Small deterministic value noise. Pure functions of position and seed, so every chunk and every thread agrees. */
final class Noise {
    private Noise() {}
    static long mix(long a, long b, long c) { long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + c * 0x165667B19E3779F9L; h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; return h ^ h >>> 32; }
    private static double at(long x, long z, long s) { return (mix(x, z, s) >>> 11) * 0x1.0p-53; }
    private static double f(double t) { return t * t * (3 - 2 * t); }
    static double value(double x, double z, long s) {
        double fx = Math.floor(x), fz = Math.floor(z); long ix = (long) fx, iz = (long) fz; double u = f(x - fx), v = f(z - fz);
        double a = at(ix, iz, s), b = at(ix + 1, iz, s), c = at(ix, iz + 1, s), d = at(ix + 1, iz + 1, s);
        return (a + (b - a) * u) * (1 - v) + (c + (d - c) * u) * v;
    }
    /** -1..1; divide positions by the size of a feature in blocks first. */
    static double fbm(double x, double z, long s, int oct) {
        double t = 0, a = 0.5, n = 0, k = 1;
        for (int i = 0; i < oct; i++) { t += a * value(x * k, z * k, s + i * 17L); n += a; a *= 0.5; k *= 2; }
        return t / n * 2 - 1;
    }
    static double fbm(double x, double z, long s) { return fbm(x, z, s, 4); }
    static double ridge(double x, double z, long s, int oct) { return 1 - Math.abs(fbm(x, z, s, oct)) * 2; }
    /** Cheap 3D noise, -1..1, for undercut cliffs. */
    static double three(double x, double y, double z, long s) {
        double fy = Math.floor(y), v = f(y - fy); long iy = (long) fy;
        return (value(x, z, mix(iy, s, 7)) * (1 - v) + value(x, z, mix(iy + 1, s, 7)) * v) * 2 - 1;
    }
    static double smooth(double a, double b, double x) { double t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); }
    static double clamp(double v, double a, double b) { return v < a ? a : Math.min(v, b); }
}
