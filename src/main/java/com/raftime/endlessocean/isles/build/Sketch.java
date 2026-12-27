package com.raftime.endlessocean.isles.build;

import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/**
 * The owner's plan of an island (docs/atm10/isles2/register.json) laid over a volume. A stroke "RH.PPQQ" raises land of radius R and height H along points of a 0..9 grid
 * (x then z), "xW.PPQQ" takes a channel away. The whole plan is fitted to the span in blocks, optionally mirrored and turned, and its points shifted a little by the seed.
 * This is the drawing to start from, not the finished ground: build cliffs, shelves, caves and roofs on top of it.
 */
public final class Sketch {
    private record Stroke(boolean cut, double r, double h, double[][] p) {}
    private final List<Stroke> strokes = new ArrayList<>(); private final double k, cx, cz, cos, sin, flip, jitter; private final long seed;

    /** shift = how far points move, in parts of the span (0.05 .. 0.12 for coasts, 0 where a sightline or support must stay). turn in radians. */
    public Sketch(String plan, double span, long seed, double shift, boolean mirror, double turn) {
        this.seed = seed; jitter = shift * 10; flip = mirror ? -1 : 1; cos = Math.cos(turn); sin = Math.sin(turn);
        for (String s : plan.trim().split("\\s+")) {
            int dot = s.indexOf('.'); boolean cut = s.charAt(0) == 'x'; double[][] p = points(s.substring(dot + 1));
            strokes.add(cut ? new Stroke(true, .365 * Integer.parseInt(s.substring(1, dot)), 0, p) : new Stroke(false, .5 * (s.charAt(0) - '0'), s.charAt(1) - '0', p));
        }
        double x0 = 99, x1 = -99, z0 = 99, z1 = -99; for (double x = -3; x <= 12.5; x += .1) for (double z = -3; z <= 12.5; z += .1) if (plan(x, z) > 0) { x0 = Math.min(x0, x); x1 = Math.max(x1, x); z0 = Math.min(z0, z); z1 = Math.max(z1, z); }
        k = span / Math.max(x1 - x0, z1 - z0); cx = (x0 + x1) / 2; cz = (z0 + z1) / 2;
    }
    public Sketch(String plan, double span, long seed) { this(plan, span, seed, .05, hash(seed, 7, 41) < .5, 0); }

    private double[][] points(String s) { double[][] p = new double[s.length() / 2][]; for (int i = 0; i < p.length; i++) p[i] = shifted(s.charAt(2 * i) - '0', s.charAt(2 * i + 1) - '0'); return p; }
    /** The same grid point always moves the same way, so strokes that meet still meet. */
    private double[] shifted(int x, int z) { return new double[]{x + jitter * (hash(x, z, seed * 31 + 5) - .5), z + jitter * (hash(x, z, seed * 31 + 6) - .5)}; }

    /** Relief in grid coordinates. */
    private double plan(double x, double z) {
        double h = -9; for (Stroke s : strokes) {
            double d = s.p.length == 1 ? hypot(x - s.p[0][0], z - s.p[0][1]) : dist(x, z, s.p);
            if (s.cut) { if (d < s.r) h = Math.min(h, 2 * (d / s.r - 1)); } else h = Math.max(h, s.h * (1 - d / s.r));
        } return h;
    }
    /** Relief at a place on the island (centred blocks), in the plan's own height units: 0 is the shore, up to about 9 at the highest crest, below 0 the sea floor falling away. */
    public double at(double x, double z) { double a = (x * cos + z * sin) * flip, b = -x * sin + z * cos; return plan(a / k + cx, b / k + cz); }
    /** One value per column of the volume. */
    public double[] field(Volume v) { return v.field((x, z, c) -> at(x, z)); }
    /** A grid point "26" as centred blocks, for landings, landmarks and routes. */
    public double[] spot(String pp) { double[] p = shifted(pp.charAt(0) - '0', pp.charAt(1) - '0'); return place(p); }
    /** Several grid points "263545" as a line in centred blocks. */
    public double[][] line(String pts) { double[][] p = points(pts); for (int i = 0; i < p.length; i++) p[i] = place(p[i]); return p; }
    /** Any place of the drafting grid, fractions allowed, not shifted by the seed: for authored controls between the plan's own points. */
    public double[] point(double x, double z) { return place(new double[]{x, z}); }
    /** The other way: grid coordinates of centred blocks. */
    public double[] grid(double x, double z) { return new double[]{(x * cos + z * sin) * flip / k + cx, (-x * sin + z * cos) / k + cz}; }
    private double[] place(double[] p) { double a = (p[0] - cx) * k * flip, b = (p[1] - cz) * k; return new double[]{a * cos - b * sin, a * sin + b * cos}; }
    /** Blocks per grid unit. */
    public double unit() { return k; }
}
