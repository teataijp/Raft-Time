package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.*;

/**
 * 117 Basalt Spires. Ranks of leaning columns stand round a broad blackstone floor like the pipes of an organ, and a narrow lava spill burns behind the tallest. A bridge of fused basalt
 * leads from the floor to the far bank; from there a red seam runs back behind the pipes into the ember heart under them.
 */
public final class BasaltSpires implements Blueprint {
    private static final String PLAN = "33.264565 25.4523 27.4532 29.4552 26.4573 16.75 14.17";
    private static final int FLOOR = 6, S = HellKit.SEA;
    /** Middle of the fan; the ranks stand on circles round it, the higher the farther. */
    private static final double OZ = 12; private static final double[] RANK = {31, 38.5, 46.5, 55};
    private static final class Kit extends HellKit { Kit(long seed) { super(252, seed); } }
    private record Tone(String n, Mat a, Mat b, Mat tip) {}
    private static final Tone[] TONES = {new Tone("black", BASALT, BLACKSTONE, null), new Tone("ash", DEEPSLATE, BASALT, SOUL_SAND), new Tone("ember", BLACKSTONE, BASALT, MAGMA), new Tone("grey", BASALT, DEEPSLATE, TUFF)};

    /** Bearing from the middle of the fan: 0 is north, straight behind the floor. */
    private static double bearing(double x, double z) { return Math.atan2(x, OZ - z); }

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; Tone T = TONES[r.integers(0, 4)]; I.pal = T.n; I.plan(PLAN, 200, "26"); int b = r.random() < .5 ? -1 : 1; double half = r.uniform(1.45, 1.8), peak = -b * r.uniform(.1, .75), lean = r.uniform(.1, .2), curl = r.uniform(-.0035, .0035), steep = r.uniform(.75, 1.05); double[] rd = I.hex.rd();
        double hx = 46 * Math.sin(peak), hz = OZ - 46 * Math.cos(peak); double[] far = {b * 66, 44}, site = {-b * 62, 46};
        double slot = peak - b * .27, sa = slot, sx = Math.sin(sa), sz = -Math.cos(sa); // bearing of the spill
        double[] h = I.field((x, z, c) -> {
            double X = I.hex.x()[c], Z = I.hex.z()[c], q = I.col(I.coast, c), R = hypot(X, Z - OZ), a = Math.abs(bearing(X, Z)), j = rd[c]; double v = q > 0 ? 2 + 3 * sm(0, 1.2, q) + 4.5 * j * j : -2 - 13 * sm(0, -.5, q);
            // the cooled fan: one great plate under floor and pipes that steps down to the lava in broad rings
            double e = R - (a < half + .12 ? 66 : 37) - 5 * fbm(X / 18, Z / 18, seed + 5, 2); if (e < 26) v = Math.max(v, e < 0 ? FLOOR - 1 : FLOOR - 1 - Math.floor(e / 4.5) * 3 - 2 * j);
            // the back wall the spill comes from, in uneven columns
            double u = X * sx + (Z - OZ) * sz, w = X * sz * -1 + (Z - OZ) * sx, d = hypot(Math.max(0, Math.abs(u - 85) - 7), Math.max(0, Math.abs(w) - 19) * .7); if (d < 24) v = Math.max(v, 54 * steep - d * 2.4 - 15 * j);
            for (double[] f : new double[][]{{far[0], far[1], 19, 11}, {site[0], site[1], 22, 7}}) { double t = hypot(X - f[0], Z - f[1]) + 5 * fbm(X / 14, Z / 14, seed + 6, 2); if (t < f[2] + 14) v = Math.max(v, t < f[2] ? f[3] - 1 : f[3] - 1 - (t - f[2]) * 1.1 - 2.5 * j); }
            // the back of the bridge bank stays joined to the fan north of the channel
            double t = hypot(Math.max(0, Math.abs(X - b * 68) - 7), Math.max(0, Math.abs(Z - 8) - 30)); if (t < 14) v = Math.max(v, 8 - t * .9 - 3 * j);
            double ch = dist(X, Z, new double[][]{{b * 34, 96}, {b * 41, 62}, {b * 47, 34}, {b * 52, 24}}); if (ch < 14) v = Math.min(v, ch < 7.5 ? -11 : -11 + (ch - 7.5) * 3.2); // the channel under the bridge
            if (Math.abs(x) < 15 && z > 40 && z < 84) v = Math.max(v, z < 58 ? FLOOR - 1 : 1); if (z > 83 && Math.abs(x) < 44) v = Math.min(v, DEEP(z, x)); return I.rim(v, x, z); });
        double[][] seam = {{far[0], far[1] - 4, 11}, {b * 70, 26, 9}, {b * 72, 2, 8}, {b * 68, -24, 8}, {b * 58, -44, 8}}; List<double[]> way = new ArrayList<>(List.of(seam)); double a0 = bearing(b * 58, -44), a1 = peak + b * .34; for (double t = .12; t <= 1; t += .11) { double a = a0 + (a1 - a0) * t, R = hypot(58, 56) + (64.5 - hypot(58, 56)) * Math.min(1, t * 1.6); way.add(new double[]{Math.sin(a) * R, OZ - Math.cos(a) * R, 8}); }
        double[][] path = way.toArray(double[][]::new); I.road(h, path, 6, 4); I.ground(h, T.a);
        I.paint((c, y, m) -> m == T.a.id ? rd[c] * 7 % 1 < .3 ? T.b : y - S < 1 && rd[c] > .6 ? OBSIDIAN : null : null);
        pipes(I, T, half, peak, lean, curl, slot, far, b); I.sea(); spill(I, sx, sz, b);
        floor(I); bridge(I, T, b, far); heart(I, hx, hz, peak, a1, path, b, lean, curl);
        // the seam: a thread of magma in the middle of the way back, broken here and there
        double[][] line = spline(path, 6); I.built(() -> { for (double[] p : line) if (fbm(p[0] / 7, p[1] / 7, seed + 77, 2) > -.35) { int c = I.cell(p[0], p[1]), y = I.floor(c); if (y >= S) I.set(c, y, MAGMA); } });
        I.quay(72, 84, 14, BLACKSTONE, BRICK_BLACK); I.stairs(0, 72, 2, -1, 4, 6, HellKit.BB, BRICK_BLACK, BLACKSTONE, BASALT); I.pave(-6, 46, 5, 67, FLOOR, BLACKSTONE, BRICK_BLACK, BLACKSTONE, 8);
        I.post(far[0] + b * 7, far[1] - 5, BASALT); I.post(b * 66, 6, BASALT); int fy = I.at(far[0] + b * 4, far[1] + 3); I.chest(far[0] + b * 4, fy, far[1] + 3, "main");
        I.site(site[0], site[1], 18); I.mood(0, 0, DELTA); I.label(0, 80, "Quay", 3); I.label(0, 24, "Organ floor", FLOOR + 1); I.label(far[0], far[1], "Far bank", 11); I.label(hx, hz, "Ember heart", 4); I.label(site[0], site[1], "Building shelf", 8); I.label(hx * 1.2, hz * 1.2, "The tallest rank", 60);
        I.mustWalk("quay to the organ floor", 0, 79, 0, FLOOR + 1, 24, 4); I.mustWalk("floor to the far bank", 0, 24, far[0], 11, far[1], 5); I.mustWalk("along the seam to the ember heart", far[0], far[1], hx, 3, hz, 4);
        I.close(r.integers(0, 4)); return I;
    }
    private static double DEEP(double z, double x) { return -13 + 10 * sm(26, 44, Math.abs(x)) * sm(96, 84, z); }

    private static double top(double n, int k, double o, long s) { double t = (14 + 17 * k + (k == 3 ? 7 : 0)) * (1 - .62 * Math.pow(Math.min(1.2, Math.abs(o)), 1.25)) + 9 * (hash((long) n, k, s + 5) - .5); if (k < 2) t *= .55 + .95 * hash((long) Math.floor((n + 1) / 3), k, s + 15); return hash((long) n, k, s + 6) < .09 ? t * .55 : t; }
    /** Number of the pipe a place belongs to. */
    private static int pipe(double x, double y, double z, double lean, double curl) { double q = y + 8, r = hypot(x, z - OZ), g = r - lean * q * (1 + q * .004); int k = 0; for (int i = 1; i < 4; i++) if (Math.abs(g - RANK[i]) < Math.abs(g - RANK[k])) k = i; return k * 1000 + (int) Math.rint((bearing(x, z) + curl * q) * RANK[k] / (6.4 + k * .35)); }
    /** Four ranks of pipes, each column its own height, highest at one bearing and falling away to both sides; a few are missing, and through those gaps the spill shows. */
    private static void pipes(Kit I, Tone T, double half, double peak, double lean, double curl, double slot, double[] far, int b) {
        double[][] deck = {{b * 20, 30}, {far[0], far[1]}};
        long s = I.seed; I.sdf((x, y, z) -> {
            double q = y + 8, r = hypot(x, z - OZ), g = r - lean * q * (1 + q * .004); int k = 0; for (int i = 1; i < 4; i++) if (Math.abs(g - RANK[i]) < Math.abs(g - RANK[k])) k = i; if (Math.abs(g - RANK[k]) > 4) return 1; double w = 6.4 + k * .35, a = bearing(x, z) + curl * q, n = Math.rint(a * RANK[k] / w), at = n * w / RANK[k]; if (Math.abs(at) > half) return 1;
            double e = hash((long) n, k, s + 3); if (e < .07 && k != 2 || Math.abs(at - peak) * RANK[k] < 5.5 && k < 2 || Math.abs(at - slot) * RANK[k] < 3.3) return 1; double foot = RANK[k] + lean * 14; if (dist(Math.sin(at) * foot, OZ - Math.cos(at) * foot, deck) < 11) return 1; double u = (a - at) * RANK[k], v = g - RANK[k], hexa = Math.max(Math.abs(u), Math.abs(u) * .5 + Math.abs(v) * .87); double top = top(n, k, (at - peak) / half, s);
            if (y > top - .8 * hash((long) Math.floor(x), (long) Math.floor(z), s)) return 1; double thick = 2.55 + 1.15 * hash((long) Math.floor((n + 1) / 3), k, s + 13) + (hash((long) n, k, s + 14) < .16 ? .9 : 0); return hexa - (y > top - 2 ? thick - .7 : thick); }, T.a(), -110, 110, -14, 84, -110, 110);
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c]; if (hypot(x, z - OZ) < 27) continue; double r0 = hypot(x, z - OZ), a = bearing(x, z); int top = -1; for (int y = I.ny - 1; y > S; y--) if (I.is(c, y, T.a())) { if (top < 0) top = y; double q = y - S + 8, g = r0 - lean * q * (1 + q * .004); int k = 0; for (int i = 1; i < 4; i++) if (Math.abs(g - RANK[i]) < Math.abs(g - RANK[k])) k = i; if (y - S < FLOOR || Math.abs(g - RANK[k]) > 4) continue; double w = 6.4 + k * .35, n = Math.rint((a + curl * q) * RANK[k] / w), e = hash((long) n, k, s + 9); if (e < .3) I.set(c, y, T.b()); else if (e > .84) I.block(c, y, "minecraft:polished_basalt[axis=y]", BASALT); if (T.tip() != null && y - S > 12 && y - S > top(n, k, (n * w / RANK[k] - peak) / half, s) - (T.tip() == MAGMA ? 1.6 : 3) && hash((long) n, k, s + 11) < (T.tip() == MAGMA ? .25 : .8)) I.set(c, y, T.tip()); } }
    }
    /** The spill leaves a notch in the back wall, falls behind the tallest rank and runs off to the lee side in a bed of its own. */
    private static void spill(Kit I, double sx, double sz, int b) {
        double lx = sx * 78, lz = OZ + sz * 78; int top = I.at(sx * 86, OZ + sz * 86) - 1; double px = -sz, pz = sx; List<double[]> run = new ArrayList<>(); double a = Math.atan2(sx, -sz); for (int i = 0; i <= 16; i++) { double q = a - b * .055 * i, R = 71 + i * 2.6; run.add(new double[]{Math.sin(q) * R, OZ - Math.cos(q) * R}); }
        double[][] bed = run.toArray(double[][]::new); int[] f = I.floor(); for (int c = 0; c < I.n2; c++) { double d = dist(I.X[c], I.Z[c], bed); if (d > 5 || hypot(I.X[c], I.Z[c] - OZ) < 67 || f[c] - S < 1) continue; if (d < 2.6) { for (int y = 2; y < 60; y++) if (hypot(I.X[c], I.Z[c] - OZ) < 77 || y > 6) I.set(c, y + S, AIR); for (int y = -3; y < 2; y++) I.set(c, y + S, y < -1 ? BLACKSTONE : LAVA); } else for (int y = -2; y < 4; y++) I.set(c, y + S, y == 3 && I.hex.rd()[c] > .5 ? MAGMA : BLACKSTONE); }
        for (int y = 2; y <= top; y++) for (double k = -2.4; k <= 2.4; k += .5) for (int d = -1; d < 14; d++) { double x = sx * (78 + d) + px * k, z = OZ + sz * (78 + d) + pz * k; int c = I.cell(x, z); if (y == top && d > 0) { I.set(c, y + S, LAVA); for (int q = 1; q < 24; q++) if (y + q + S < I.ny) I.set(c, y + q + S, AIR); I.set(c, y - 1 + S, BLACKSTONE); } else if (d <= 0) I.set(c, y + S, LAVA); else if (d == 1 && Mat.kind(I.get(c, y + S)) != 1) I.set(c, y + S, BLACKSTONE); }
        I.hook("falls", lx, 0, lz, 6);
    }
    /** The floor: worn rings of blackstone round a sunken brazier, the joints running out like the keys of an instrument. */
    private static void floor(Kit I) {
        I.built(() -> { for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c] - OZ, q = hypot(x, z); if (q > 27.4) continue; for (int y = 1; y < 6; y++) I.set(c, FLOOR + y + S, AIR); for (int y = 1; y < 4; y++) I.set(c, FLOOR - y + S, BLACKSTONE); double a = Math.atan2(x, z) / TAU * 24; boolean key = Math.abs(a - Math.rint(a)) * TAU / 24 * q < .55; int ring = (int) (q / 5.4); I.set(c, FLOOR + S, Math.abs(q - 27) < .8 || Math.abs(q - 16.2) < .5 ? BRICK_BLACK : key && q > 6 ? BASALT : (ring & 1) == 0 ? BLACKSTONE : BRICK_BLACK); if (q < 3) { I.set(c, FLOOR + S, q < 2 ? MAGMA : OBSIDIAN); } if (q >= 3 && q < 4.2) I.block(c, FLOOR + 1 + S, HellKit.BB + "_slab[type=bottom]", BRICK_BLACK); } });
    }
    /** One thick arch keyed into both banks, its underside stepping in three courses. */
    private static void bridge(Kit I, Tone T, int b, double[] far) {
        double x0 = b * 20, z0 = 30, dx = far[0] - x0, dz = far[1] - z0, L = hypot(dx, dz), ux = dx / L, uz = dz / L; double[][] p = new double[25][]; for (int i = 0; i < 25; i++) { double t = i / 24.; p[i] = new double[]{x0 + dx * t, z0 + dz * t, FLOOR + 1 + (11 - FLOOR - 1) * sm(0, 1, t) + 5.4 * 4 * t * (1 - t)}; }
        I.built(() -> { for (int c = 0; c < I.n2; c++) { double x = I.X[c] - x0, z = I.Z[c] - z0, u = x * ux + z * uz, w = Math.abs(x * uz - z * ux), t = u / L; if (t < 0 || t > 1 || w > 5) continue; int top = (int) Math.rint(FLOOR + (10 - FLOOR) * sm(0, 1, t) + 21.6 * t * (1 - t)); double o = Math.abs(t - .47) * 2.4; int thick = (int) Math.rint(3.4 + 7 * o * o); if (w < 3.4) for (int y = 1; y < 6; y++) I.set(c, top + y + S, AIR);
            for (int y = 0; y < thick; y++) { double lim = y < thick - 3 ? 4.6 : y < thick - 2 ? 3.8 : y < thick - 1 ? 2.8 : 1.8; if (w < lim || y == 0 && w < 4.6) I.set(c, top - y + S, y == 0 && w < 2.4 ? BLACKSTONE : y >= thick - 3 ? T.b() : T.a()); } if (w >= 3.6 && w < 4.6 && Math.floorMod((int) Math.floor(u), 4) != 0) I.set(c, top + 1 + S, T.a()); } });
    }
    /** The heart: a low vault of embers under the tallest pipes. A grille of basalt bars lets its glow out over the floor; the way in is the seam at its side. */
    private static void heart(Kit I, double hx, double hz, double peak, double a1, double[][] path, int b, double lean, double curl) {
        double sx = Math.sin(peak), sz = -Math.cos(peak); double[] in = path[path.length - 1];
        I.built(() -> { I.sdf((x, y, z) -> Math.max(Math.sqrt((x - hx) * (x - hx) + (z - hz) * (z - hz) + (y - 4) * (y - 4) * 2.6) - 10, 0 - y), BLACKSTONE, hx - 11, hx + 11, 0, 12, hz - 11, hz + 11); I.sdf((x, y, z) -> Math.max(Math.sqrt((x - hx) * (x - hx) + (z - hz) * (z - hz) + (y - 3) * (y - 3) * 2.6) - 7.6, 3 - y - .01), null, hx - 9, hx + 9, 3, 10, hz - 9, hz + 9);
            I.tube(new double[][]{{in[0], 9, in[1]}, {in[0] * .55 + hx * .45, 6.5, in[1] * .55 + hz * .45}, {hx, 5, hz}}, new double[]{2.4, 2.2, 2.4}, null); double[][] fl = {{in[0], in[1], 8}, {in[0] * .55 + hx * .45, in[1] * .55 + hz * .45, 5}, {hx, hz, 3}}; I.trail(fl, 3.2, BLACKSTONE, BLACKSTONE, 2);
            for (int c = 0; c < I.n2; c++) { double x = I.X[c] - hx, z = I.Z[c] - hz, q = hypot(x, z); if (q < 7.4) I.set(c, 2 + S, q > 5.8 || Math.abs(fbm(x / 4, z / 4, I.seed + 88, 2)) < .13 ? MAGMA : BLACKSTONE);
                double u = I.X[c] * sx + (I.Z[c] - OZ) * sz, w = Math.abs(I.X[c] * sz - (I.Z[c] - OZ) * sx); if (u > 26.6 && u < 41 && w < 5.2) { for (int y = FLOOR + 1; y < (u < 35 ? FLOOR + 10 : FLOOR + 5); y++) I.set(c, y + S, y == FLOOR + 4 && w > 4 && u > 35 ? BASALT : AIR); if (u < 37) I.set(c, FLOOR + S, w < 1 && u > 28 ? MAGMA : BLACKSTONE); if (u > 35.6 && u < 36.8) for (int y = FLOOR + 1; y < FLOOR + 5; y++) if (Math.floorMod((int) Math.floor(w * 1.0001), 2) == 0) I.block(c, y + S, "minecraft:polished_basalt[axis=y]", BASALT); if (u > 38) for (int y = 3; y < FLOOR + 1; y++) I.set(c, y + S, AIR); } } });
        Set<Integer> borne = new HashSet<>();
        // a thick lintel over the grille and the vault of the heart carry the pipes above them
        for (int c = 0; c < I.n2; c++) { double u = I.X[c] * sx + (I.Z[c] - OZ) * sz, w = Math.abs(I.X[c] * sz - (I.Z[c] - OZ) * sx), q = hypot(I.X[c] - hx, I.Z[c] - hz); int C = c; boolean lintel = u > 34.6 && u < 43 && w < 8; if (lintel) I.built(() -> { for (int y = FLOOR + 5; y < FLOOR + 9; y++) I.set(C, y + S, BLACKSTONE); if (w >= 5.2) for (int y = -2; y < FLOOR + 5; y++) if (I.get(C, y + S) == 0 && hypot(I.X[C] - hx, I.Z[C] - hz) > 8) I.set(C, y + S, BLACKSTONE); }); if (lintel || q < 14 || u > 26 && u < 43 && w < 9 || dist(I.X[c], I.Z[c], new double[][]{{hx, hz}, {in[0], in[1]}}) < 6) for (int y = 1; y < I.ny - S; y++) if (I.get(c, y + S) != 0) { I.tag[c * I.ny + y + S] = Volume.BUILT; if (y > FLOOR + 3 && y < FLOOR + 14) borne.add(pipe(I.X[c], y, I.Z[c], lean, curl)); } }
        for (int c = 0; c < I.n2; c++) if (hypot(I.X[c], I.Z[c] - OZ) > 27) for (int y = FLOOR + 1; y < I.ny - S; y++) if (I.get(c, y + S) != 0 && borne.contains(pipe(I.X[c], y, I.Z[c], lean, curl))) I.tag[c * I.ny + y + S] = Volume.BUILT;
        I.chest(hx + sx * 5, 3, hz + sz * 5, "secret"); I.secret(hx, 3, hz);
    }
}
