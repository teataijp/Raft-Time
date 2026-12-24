package com.raftime.endlessocean.isles;

import net.minecraft.util.RandomSource;
import static com.raftime.endlessocean.isles.Noise.*;

/** Island terrain. Every factory draws its own proportions from the random source, so two islands of a kind are siblings and never copies. */
final class Shapes {
    private Shapes() {}
    /** Ground height in blocks above the sea at a position relative to the island's centre; negative is under water. */
    interface Height { double at(double x, double z); }
    interface Maker { Height make(double r, RandomSource rnd, long seed); }

    static double u(RandomSource r, double a, double b) { return a + (b - a) * r.nextDouble(); }
    private static double coast(double d) { return d > 0 ? d : Math.max(d * 0.9, -14); }
    private static double hyp(double x, double z) { return Math.sqrt(x * x + z * z); }

    /** A wandering line through the island, scaled to fit the radius. */
    static double[][] curve(RandomSource r, double radius, double bend, int n) {
        double a = u(r, 0, Math.PI * 2), k = u(r, -bend, bend), x = 0, z = 0, mx = 0, mz = 0; double[][] p = new double[n][2];
        for (int i = 0; i < n; i++) { p[i][0] = x; p[i][1] = z; mx += x; mz += z; x += Math.cos(a); z += Math.sin(a); a += k / n + r.nextGaussian() * 0.12; }
        double far = 1e-6; for (double[] q : p) { q[0] -= mx / n; q[1] -= mz / n; far = Math.max(far, hyp(q[0], q[1])); }
        for (double[] q : p) { q[0] *= radius / far; q[1] *= radius / far; }
        return p;
    }
    /** Packs distance to a line and position along it (0..1). */
    static double[] seg(double x, double z, double[][] p) {
        double best = 1e18, at = 0; int n = p.length - 1;
        for (int i = 0; i < n; i++) {
            double ux = p[i + 1][0] - p[i][0], uz = p[i + 1][1] - p[i][1], t = clamp(((x - p[i][0]) * ux + (z - p[i][1]) * uz) / (ux * ux + uz * uz + 1e-9), 0, 1);
            double dx = x - p[i][0] - t * ux, dz = z - p[i][1] - t * uz, d = dx * dx + dz * dz;
            if (d < best) { best = d; at = (i + t) / n; }
        }
        return new double[]{Math.sqrt(best), at};
    }

    static Height tidelands(double R, RandomSource r, long s) {
        double a = u(r, 0, Math.PI); int n = 6 + r.nextInt(7); double[][] b = new double[n][7];
        for (double[] q : b) { q[0] = u(r, -.75, .75) * R; q[1] = u(r, -.75, .75) * R; double t = a + r.nextGaussian() * .25; q[2] = Math.cos(t); q[3] = Math.sin(t); q[4] = u(r, .22, .55) * R; q[5] = q[4] * u(r, .16, .34); q[6] = u(r, -.4, .4); }
        return (x, z) -> { double h = -9; for (double[] q : b) { double U = (x - q[0]) * q[2] + (z - q[1]) * q[3], v = -(x - q[0]) * q[3] + (z - q[1]) * q[2] + U * U / q[4] * q[6]; h = Math.max(h, 4 - 9 * Math.min(1.4, hyp(U / q[4], v / q[5]))); } return h; };
    }
    static Height seaStacks(double R, RandomSource r, long s) {
        int n = 9 + r.nextInt(10); double[][] b = new double[n][4];
        for (double[] q : b) { double d = R * Math.sqrt(u(r, 0, .8)), a = u(r, 0, 6.283); q[0] = d * Math.cos(a); q[1] = d * Math.sin(a); q[2] = u(r, 5, 14); q[3] = u(r, 16, 54) * (1 - .4 * d / R); }
        return (x, z) -> { double h = -7 - 4 * smooth(.5, 1, hyp(x, z) / R); for (double[] q : b) { double d = hyp(x - q[0], z - q[1]) - q[2]; h = Math.max(h, d < 0 ? q[3] + 2 * fbm(x / 6, z / 6, s) : q[3] - d * q[3] / 2.2); h = Math.max(h, 2.5 - d * .7); } return h; };
    }
    static Height atoll(double R, RandomSource r, long s) {
        boolean isle = r.nextFloat() < .6f; double ox = u(r, -.25, .25) * R, oz = u(r, -.25, .25) * R, w = u(r, .68, .78);
        return (x, z) -> { double q = hyp(x, z) / R, a = Math.atan2(z, x), gap = fbm(Math.cos(a) * 1.7 + 9, Math.sin(a) * 1.7, s + 5, 2);
            double ring = 5.5 - 60 * Math.abs(q - w) * (1 + .5 * gap) - 9 * smooth(.05, .4, gap), h = Math.max(ring, q < w ? -4 - 3 * fbm(x / 14, z / 14, s) : -12);
            return isle ? Math.max(h, 8 - 60 * hyp(x - ox, z - oz) / R) : h; };
    }
    static Height mangroveMaze(double R, RandomSource r, long s) {
        double cell = u(r, 24, 34), rim = u(r, .5, .65); return (x, z) -> Math.min(3.5 - 14 * smooth(rim, 1, hyp(x, z) / R), -4 + 44 * Math.abs(fbm(x / cell, z / cell, s + 3, 3)));
    }
    static Height glacier(double R, RandomSource r, long s) {
        int n = 16 + r.nextInt(12); double[][] b = new double[n][5];
        for (double[] q : b) { double d = R * Math.sqrt(u(r, 0, 1.2)), a = u(r, 0, 6.283); q[0] = d * Math.cos(a); q[1] = d * Math.sin(a); q[2] = u(r, 4, 34) * Math.max(0, 1 - d / R) + u(r, 2, 6) - (d > R * .92 ? 14 : 0); q[3] = Math.cos(a) * .05; q[4] = Math.sin(a) * .05; }
        return (x, z) -> { double one = 1e9, two = 1e9, top = 0; for (double[] q : b) { double d = hyp(x - q[0], z - q[1]); if (d < one) { two = one; one = d; top = q[2] + x * q[3] + z * q[4]; } else if (d < two) two = d; } return two - one < 2.6 ? -6 : top; };
    }
    static Height crescentBay(double R, RandomSource r, long s) {
        double bay = u(r, .5, .62), hill = u(r, 12, 20); return (x, z) -> { double q = hyp(x, z) / R, land = Math.min(.95 - q, (hyp(x - R * .42, z) / R - bay) * 1.1); return coast(land * 70) * .55 + (land > .12 ? hill * Math.min(1, (land - .12) * 4) * (1 + fbm(x / 30, z / 30, s)) : 0); };
    }
    static Height volcano(double R, RandomSource r, long s) {
        double H = R * u(r, .62, .85), breach = u(r, 0, 6.283), rim = u(r, .13, .18), deep = u(r, 22, 36), top = H * Math.pow(1 - rim, 1.9);
        return (x, z) -> { double q = hyp(x, z) / R, a = Math.atan2(z, x), rib = fbm(Math.cos(a) * 4, Math.sin(a) * 4, s + 2, 3), k = Math.max(0, 1 - q);
            double cone = H * Math.pow(k, 1.9) * (1 + .22 * rib) - 10 * smooth(.86, 1, q) + 4 * (1 - smooth(.6, .95, q));
            double open = Math.max(0, Math.cos(a - breach) - .75) * 4 * smooth(.05, .16, q) * (1 - smooth(.2, .55, q)); cone -= open * top * .35;
            return q < rim ? Math.min(cone, top * .98 - deep * (1 - q * q / (rim * rim))) : cone; };
    }
    static Height maw(double R, RandomSource r, long s) {
        double H = u(r, 22, 38), w = u(r, .26, .38), px = u(r, -.12, .12) * R, pz = u(r, -.12, .12) * R, gate = u(r, 0, 6.283), gx = Math.cos(gate), gz = Math.sin(gate);
        return (x, z) -> { double q = hyp(x, z) / R, p = hyp(x - px, z - pz) / R, top = H + 7 * fbm(x / 34, z / 34, s);
            double hole = p < w + .02 ? -14 + (H + 14) * smooth(w - .05, w + .02, p) + (p < w * .45 ? clamp(20 - 50 * p / w, 0, 14) : 0) : top, h = Math.min(hole, (1 - q) * R * 1.6 - 6);
            double along = x * gx + z * gz, side = Math.abs(-x * gz + z * gx + 8 * fbm(along / 30, 3, s + 8)); return along > 0 && side < 26 ? Math.min(h, -7 + Math.max(0, side - 9) * 5) : h; };
    }
    static Height terraces(double R, RandomSource r, long s) {
        int n = 4 + r.nextInt(3); double step = u(r, 8, 12); return (x, z) -> { double v = (1 - hyp(x, z) / R) * 1.25 + .32 * fbm(x / 60, z / 60, s); if (v <= 0) return v * 30; double t = Math.min(1, v) * n, f = Math.floor(t); return 3 + (f + smooth(.8, 1, t - f)) * step; };
    }
    static Height splitCanyon(double R, RandomSource r, long s) {
        double[][] c = curve(r, R * 1.25, 1.6, 14); double w = R * u(r, .07, .11), lift = u(r, 24, 38), tilt = u(r, -.25, .25);
        return (x, z) -> { double q = hyp(x, z) / R; return Math.min(Math.min(lift + 12 * fbm(x / 50, z / 50, s) + tilt * x * .4, (1 - q) * R * 1.3 - 5), -10 + Math.max(0, seg(x, z, c)[0] - w) * 7); };
    }
    /** A broken shell of rock round a sunken bowl, open to the sea on one side. */
    static Height geode(double R, RandomSource r, long s) {
        double H = u(r, 58, 78), a0 = u(r, 0, 6.283), cx = Math.cos(a0), cz = Math.sin(a0), bowl = u(r, .22, .28);
        return (x, z) -> { double q = hyp(x, z) / R, land = coast((1 - q - .1) * 40) * .45 + 3 * fbm(x / 28, z / 28, s), bx = x + cx * R * .18, bz = z + cz * R * .18, p = hyp(bx, bz) / R, face = (bx * cx + bz * cz) / Math.max(1, hyp(bx, bz));
            double wall = H * smooth(bowl - .02, bowl + .04, p) * (1 - smooth(bowl + .05, bowl + .34, p)) * smooth(.45, -.25, face) * (.85 + .3 * fbm(x / 14, z / 14, s + 4)), h = Math.max(land, wall);
            if (p < bowl) h = Math.min(h, -6 + 10 * smooth(bowl * .7, bowl, p) * smooth(.6, .1, face)); double along = x * cx + z * cz, side = Math.abs(-x * cz + z * cx); return along > -R * .1 && side < 30 ? Math.min(h, -6 + Math.max(0, side - 11) * 1.3) : h; };
    }
    static Height shatteredCrown(double R, RandomSource r, long s) {
        int n = 5 + r.nextInt(5); double[] e = new double[n], T = new double[n], off = new double[n], th = new double[n];
        for (int i = 0; i < n; i++) { e[i] = (i + u(r, -.36, .36)) / n * 2 * Math.PI - Math.PI; T[i] = r.nextFloat() < .22f ? u(r, 4, 10) : u(r, 26, 78); off[i] = u(r, -.07, .07); th[i] = u(r, .08, .18); }
        java.util.Arrays.sort(e); double cut = u(r, 6, 12), mid = u(r, 7, 20), fall = u(r, 38, 60);
        return (x, z) -> { double q = hyp(x, z) / R, a = Math.atan2(z, x), b = a + .1 * fbm(q * 4, a * 2, s), gap = 9; int k = 0;
            for (int i = 0; i < n; i++) { double d = b - e[i]; if (d > 0) k = i + 1; d = Math.abs(Math.atan2(Math.sin(d), Math.cos(d))); gap = Math.min(gap, d); } k %= n; gap *= q * R;
            double wall = T[k] * (.78 + .4 * fbm(x / 22, z / 22, s)) * (1 - smooth(th[k], th[k] + .09, Math.abs(q - .74 - off[k]))); return Math.max(gap > cut && wall > 1.5 ? wall : -7, q < .3 ? mid - fall * q : -9); };
    }
    static Height hangingIsles(double R, RandomSource r, long s) {
        double[][] p = curve(r, R * .92, 2.2, 14), c = new double[7][4]; for (int i = 0; i < 7; i++) { c[i][0] = p[i * 2][0]; c[i][1] = p[i * 2][1]; c[i][2] = u(r, 11, 23); c[i][3] = u(r, 26, 48); }
        return (x, z) -> { double h = -11; for (double[] q : c) { double d = q[2] - hyp(x - q[0], z - q[1]); h = Math.max(h, Math.min(q[3] + 4 * fbm(x / 9, z / 9, s), d * 9 + 3)); } return h; };
    }
    static Height spiralArms(double R, RandomSource r, long s) {
        int n = 2 + r.nextInt(2); double tw = u(r, 4, 6.5) * (r.nextBoolean() ? 1 : -1), pk = u(r, 90, 150);
        return (x, z) -> { double q = hyp(x, z) / R, a = Math.atan2(z, x), c = Math.cos(n * (a - tw * q)); return coast(((c - .35 + .9 * Math.pow(Math.max(0, 1 - q), 2.5)) * 18 + 5 * fbm(x / 30, z / 30, s)) * (1 - smooth(.8, 1, q)) - 9 * smooth(.8, 1, q)) + (q < .3 ? (.3 - q) * pk : 0); };
    }
    static Height spine(double R, RandomSource r, long s) {
        double[][] p = curve(r, R * .9, 1.8, 14); double f = u(r, 9, 14), H = u(r, 70, 92);
        return (x, z) -> { double[] d = seg(x, z, p); double env = Math.max(0, 1 - d[0] / (R * .3)), pk = .45 + .75 * Math.abs(Math.sin(d[1] * f)); return Math.pow(env, 1.25) * H * pk * (.72 + .5 * ridge(x / 45, z / 45, s, 4)) - 15 + 7 * smooth(.3, .8, env); };
    }
    static Height steppingStones(double R, RandomSource r, long s) {
        double[][] p = curve(r, R * .95, 3, 14); return (x, z) -> { double[] d = seg(x, z, p); return clamp(8 - d[0] * .28, -9, 8) + (d[0] < R * .18 ? 18 * fbm(x / 19, z / 19, s, 2) - 3 : -3) + (d[0] < R * .22 ? 34 * smooth(.8, .97, d[1]) * (1 - d[0] / (R * .22)) : 0); };
    }
    static Height continent(double R, RandomSource r, long s) {
        double pk = u(r, 78, 105); return (x, z) -> { double q = hyp(x, z) / R, v = 1 - Math.pow(q, 1.6) + .42 * fbm(x / (R * .45), z / (R * .45), s, 5), b = coast((v - .3) * 70); if (b > 14) b = 14 + (b - 14) * .25;
            double m = smooth(.35, .75, fbm(x / 190 + 7, z / 190, s + 31) * .5 + .5); if (v > .42) b += m * pk * Math.pow(Math.max(0, ridge(x / 90, z / 90, s + 9, 4)), 2) * smooth(.42, .8, v); return b > 4 ? b + 3 * fbm(x / 40, z / 40, s) : b; };
    }
    static Height fjordland(double R, RandomSource r, long s) {
        double top = u(r, 48, 66); return (x, z) -> { double v = (1 - hyp(x, z) / R) * 1.6 + .3 * fbm(x / 110, z / 110, s), c = Math.abs(fbm(x / 170, z / 170, s + 4, 3)); return Math.min(Math.min(v * 60 - 6, top + 24 * fbm(x / 60, z / 60, s)), -14 + c * 330); };
    }
    static Height inlandSea(double R, RandomSource r, long s) {
        double gate = u(r, -3, 3), hill = u(r, .6, .95); return (x, z) -> { double q = hyp(x, z) / R, v = .24 - Math.abs(q - .66) + .13 * fbm(x / 90, z / 90, s), b = coast(v * 95); if (b > 10) b = 10 + (b - 10) * hill; if (b > 3) b += 4 * fbm(x / 35, z / 35, s);
            double a = Math.atan2(z, x) - gate, ch = Math.abs(Math.atan2(Math.sin(a), Math.cos(a))) * q * R; if (q > .4 && ch < 34) b = Math.min(b, -9 + Math.max(ch - 16, 0) * 2); return Math.max(b, 14 - 90 * hyp(x / R - .1, z / R)); };
    }
    static Height dragonMountains(double R, RandomSource r, long s) {
        double H = u(r, 125, 155); return (x, z) -> { double v = clamp(1 - hyp(x, z) / R + .16 * fbm(x / 80, z / 80, s), -.3, 1); return v > 0 ? 3 + Math.pow(v, 1.35) * H * (.45 + .75 * Math.pow(Math.max(0, ridge(x / 95, z / 95, s + 3, 5)), 1.3)) : v * 50; };
    }
}
