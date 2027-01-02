package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 115 The King's Keel. A petrified ship lies along a narrow ridge, stern to the approach. Its ribs rise from a double keel and close overhead, nearer and nearer together toward the bow; the aisle
 * between them runs from the stern quay to the bulkhead. Amidships the hull is still whole: a solid stone compartment with the portal on its inner deck. A path under the lee side leads to the bow.
 */
public final class TheKingsKeel implements Blueprint {
    private static final String PLAN = "26.17355472 38.3554 25.4564 23.27";
    /** Aisle floor and inner deck, stern and stem of the hull along z, and the two ends of the whole part. */
    private static final int F = 20, STERN = 98, BOW = -122, AFT = 30, FORE = -30, S = EndKit.SEA;
    private static final class Kit extends EndKit { Kit(long seed) { super(368, 114, seed); } }

    /** Half width of the hull at the wales, and how high its ribs meet over the aisle. */
    private static double beam(double z) { double s = (STERN - z) / (STERN - BOW); return 27 * (.8 + .2 * sm(0, .3, s)) * Math.sqrt(Math.max(0, 1 - Math.pow(Math.max(0, (s - .5) / .5), 2.6))); }
    private static double high(double z) { double s = (STERN - z) / (STERN - BOW); return 52 - 5 * sm(.3, 0, s) - 15 * sm(.62, 1, s); }
    /** Outer half width of the hull at a height over the deck: a full bilge, upright sides, then a long curve in to the ridge beam. */
    private static double side(double q, double z) { double t = q / high(z); if (t > 1) return -1; double w = t < .16 ? .74 + .26 * Math.sin(Math.PI / 2 * clip((t + .12) / .28, 0, 1)) : t < .42 ? 1 : Math.sqrt(Math.max(0, 1 - Math.pow((t - .42) / .58, 2.1))); return beam(z) * w; }

    @Override public Volume build(long seed) {
        Kit I = new Kit(seed); Rng r = I.r; boolean mirror = r.random() < .5; int lee = r.random() < .5 ? -1 : 1; Sketch probe = new Sketch(PLAN, 320, seed, .05, mirror, 0); double[] land = probe.spot("27"); Sketch sk = new Sketch(PLAN, 320, seed, .05, mirror, Math.atan2(land[0], land[1]));
        double dx = -lee * r.uniform(.06, .13), dz = r.uniform(-.05, .05), rake = r.choice(-1, 1) * r.uniform(.04, .42), curl = r.uniform(.25, 1), wreck = r.random(), wild = r.uniform(.8, 1.25), bay = r.uniform(-50, 10), spur = r.uniform(-60, 40); int prow = r.integers(0, 3); // 0 bends back over the deck, 1 reaches out over the shore, 2 broke off long ago
        double[] h = I.shape(sk, r.uniform(40, 54), dx, dz, -.05, (P, rel) -> 3 + 9 * sm(0, 1.4, rel) + (P[0] * lee < 0 ? 16 * wild * sm(.3, 1.8, rel) : 3) + (P[2] - .5) * 9);
        double[][] path = {{lee * 21, 128, 2.4}, {lee * 39, 110, 3.4}, {lee * 46, 78, 6}, {lee * 47, 40, 8}, {lee * 47, 0, 9}, {lee * 45, -36, 11}, {lee * 41, -62, 14}, {lee * 30, -80, 18.4}, {lee * 14, -87, F}};
        I.edit(h, (v, x, z, c) -> { double jag = I.chip.rd()[c], n = fbm(I.chip.x()[c] / 24, I.chip.z()[c] / 24, seed + 37, 2), a = Math.abs(x), end = Math.max(Math.max(z - 100, -128 - z), 0), d = Math.max(a - 27 * (z < -20 ? Math.max(.45, beam(z) / 27) : 1), 0) + end * 1.3 + 7 * n; boolean weather = x * lee < 0;
            // the ridge itself: level under the hull, steep on the weather side with one buttress, stepped down to a shelf on the lee side
            double ridge = d < 1 ? F - 1 : F - 1 - (d - 1) * (weather ? 1.5 : 1.15) - 3 * jag; if (weather) ridge = Math.max(ridge, F + 3 - Math.max(0, hypot((x + lee * 34) * .8, z - spur) - 12) * 1.1 - 2 * jag); if (!weather && a < 58) ridge = Math.max(Math.min(ridge, 40), z > -70 && z < 104 ? 5 + 4 * jag - Math.max(0, a - 50) : -40);
            double rock = d < 12 ? Math.max(ridge, Math.min(v, F - 1 - d * .9)) : Math.max(ridge, v); if (z < -122 && a < 34) rock = Math.min(rock, 24 * sm(24, 34, a) + 4 + 18 * sm(-138, -122, z) - 2 * jag - Math.max(0, a - 12) * .4);
            if (a > 24) { double out = sm(24, 34, a), fore = z + 122 + 14 * n, aft = 137 + 14 * n - z, bank = Math.min(9 - 5 * jag + (fore > 0 ? fore * (.8 + .7 * jag) : fore * .9), 2.5 + 2 * jag + (aft > 0 ? aft * (.75 + .7 * jag) : aft * .9)); if (rock > bank) rock = rock * (1 - out) + bank * out; } // the shoulders beside stem and quay come down in ledges, not along a straight cut
            if (weather) { double q = hypot(x + lee * 78, (z - bay) * .8) + 9 * n; if (q < 26) rock = Math.min(rock, -14 + 20 * sm(12, 26, q)); } // a small sound in the weather shore
            if (z > 97) { double st = z < 99 ? F - 1 : z < 109 ? F - 2 - (z - 99) : z < 113 ? 10 : z < 123 ? 10 - (z - 113) : 1, e = a - (z > 121 ? 18 : 12); if (e < 26) rock = e < 0 ? st - 1 : Math.min(rock, st + e * (.7 + .6 * jag)); if (e < 9) rock = Math.max(rock, (z < 141 ? st - 1 : -33) - Math.max(0, e) * 2.6); if (z > 141) rock = Math.min(rock, a < 48 ? -30 + 10 * sm(26, 48, a) * sm(152, 141, z) : rock); }
            return Math.max(-33, Math.min(rock, -33 + 70 * sm(157, 142, hypot(x, z)))); });
        I.road(h, path, 5, 4); I.beds(h, dx, dz, r.uniform(4, 9), DEEPSLATE, END_STONE, TUFF, BASALT, (x, z, c) -> Math.abs(x) < 30 || z > 90 || (x * lee > 0 && Math.abs(x) < 54));

        List<double[]> ribs = new ArrayList<>(); double step = r.uniform(14.5, 16.5); for (double z = STERN - 6; z > BOW + 12; z -= step, step = Math.max(6.5, step * .915)) ribs.add(new double[]{z, r.random(), r.random()}); int gone = r.integers(1, 4), bow = ribs.size() - r.integers(4, 7);
        I.built(() -> { planks(I, lee); keel(I, curl, prow); ribs(I, ribs, rake, gone, bow, lee, wreck); stern(I); });
        I.built(() -> { whole(I); up(I); aisle(I, ribs, rake); chamber(I); mast(I, lee, r.uniform(16, 38)); hold(I, lee); trailMarks(I, path); });
        I.sea(); I.frames(F + 3);
        I.zone("seal", -28, -S, FORE, 27, F + 32, AFT + 4); I.zone("hall", -15, F - 1, -15, 14, F + 16, 14); I.zone("hall", -4, F - 1, 15, 3, F + 9, AFT - 2);
        I.end(0, F + 1, AFT + 4, 0, 3, 133.5, 152, 187); I.mustWalk("quay to the gate", 0, 133.5, 0, F + 1, AFT + 4.5, 3); I.protect(-40, -S, BOW - 14, 40, 113, 143);
        I.label(0, 133, "Stern quay"); I.label(0, 97, "Sternposts", F + 1); I.label(0, 64, "Ribbed aisle", F + 1); I.label(0, AFT + 4, "Sealed bulkhead", F + 1); I.label(0, 0, "End Portal chamber", F + 3); I.label(lee * 47, 20, "Lee path"); I.label(0, -96, "Royal hold", F + 1);
        I.loose(Volume.kinds(1, 3), false, 0, true); I.last(r.integers(0, 4)); return I;
    }

    /** Sheets of planking that still cling to the frames, high amidships, ragged and low toward the ends and on the lee side. */
    private static void planks(Kit I, int lee) {
        double[] a = I.noise(17, I.seed + 41, 3); for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c]; if (z > STERN - 4 || z < BOW + 4) continue; double w = Math.abs(x); if (w > 30) continue; double mid = sm(62, 30, Math.abs(z)), tear = 6 + 22 * mid + 13 * a[c] + (x * lee < 0 ? 6 : 0) + (z < -66 ? 7 : 0); if (x * lee > 0 && Math.abs(z + 87) < 5) tear = Math.min(tear, -1);
            for (int q = -9; q < tear; q++) { double s = side(q, z); if (w > s || w < s - 1.6) continue; I.set(c, F + q + S, q == 9 || q == 10 ? BRICK_END : (q + 40) % 5 == 0 ? TUFF : DRIPSTONE); } }
    }
    /** Two keel beams side by side the whole length, running together into one stem that climbs over the shore and carries a stone crown. */
    private static void keel(Kit I, double curl, int prow) {
        for (int s = -1; s < 2; s += 2) I.box(s * 4 - 1, F - 4, BOW + 8, s * 4 + 1, F, STERN, END_STONE);
        double top = prow == 2 ? F + 47 : F + 60 + 14 * curl, tip = prow == 1 ? BOW - 15 - 3 * curl : BOW + 4 - 9 * (1 - curl); double[][] p = prow == 1 ? new double[][]{{0, F - 6, BOW + 16}, {0, F + 1, BOW + 1}, {0, F + 17, BOW - 6}, {0, F + 36, BOW - 9}, {0, F + 53, BOW - 12}, {0, top, tip}} : prow == 2 ? new double[][]{{0, F - 6, BOW + 16}, {0, F + 1, BOW + 1}, {0, F + 14, BOW - 9}, {0, F + 26, BOW - 12}, {0, F + 37, BOW - 13}, {0, top, BOW - 12}} : new double[][] {{0, F - 6, BOW + 16}, {0, F + 1, BOW + 1}, {0, F + 17, BOW - 10}, {0, F + 36, BOW - 13 - 2 * curl}, {0, F + 53, BOW - 9 - 2 * curl}, {0, top, tip}}; double[] w = {6.4, 6.8, 6.4, 5.4, 4.4, 3.4}; I.tube(spline(p, 6), widths(w, 6, p.length), END_STONE);
        for (int s = -1; s < 2; s += 2) { double[][] o = new double[p.length][]; for (int k = 0; k < o.length; k++) o[k] = new double[]{s * (w[k] - .6), p[k][1], p[k][2] + 1}; I.tube(spline(o, 6), 1.5, BONE); } // pale cheeks
        // knees behind the stem tie it to the first frames
        for (int s = -1; s < 2; s += 2) I.tube(new double[][]{{s * 2, F + 32, BOW - 9}, {s * 6, F + 26, BOW + 6}, {s * 12, F + 14, BOW + 22}}, new double[]{2.4, 2.2, 1.8}, DRIPSTONE);
        if (prow == 2) for (int c = 0; c < I.n2; c++) if (hypot(I.X[c], I.Z[c] - BOW + 12) < 6) for (int k = 0; k < 7 * hash(c, 3, I.seed); k++) I.set(c, (int) top + 4 - k + S, AIR); // splintered; its crown fell on the foredeck
        double cz = prow == 2 ? BOW + 27 : tip; int y = prow == 2 ? F + 10 : (int) top; I.cyl(0, y - 3, y + 3, cz, 3.6, DRIPSTONE, 6.6); I.cyl(0, y + 3, y + 5, cz, 6.8, GOLD, 7); for (int c = 0; c < I.n2; c++) { double q = hypot(I.X[c], I.Z[c] - cz); if (q > 7 || q < 4.8) continue; double t = mod(Math.atan2(I.X[c], I.Z[c] - cz) / TAU * 5, 1), pt = 9.5 - 17 * Math.abs(t - .5); for (int k = 5; k < 5 + pt; k++) I.set(c, y + k + S, k > 10 ? GOLD : END_STONE); } I.cyl(0, y + 5, y + 6, cz, 2.4, I.lamp.mat()); for (int a = -2; a < 2; a++) for (int b = -2; b < 2; b++) if (hypot(a + .5, b + .5) < 2.4) for (int k = 5; k < 7; k++) I.block(a + .5, y + k, Math.floor(cz) + b + .5, I.lamp.light(), I.lamp.mat());
    }
    private static double[] widths(double[] w, int k, int n) { int m = spline(new double[n][3], k).length; double[] o = new double[m]; for (int i = 0; i < m; i++) { double t = i / (m - 1.) * (n - 1); int a = Math.min(n - 2, (int) t); o[i] = w[a] + (w[a + 1] - w[a]) * (t - a); } return o; }
    /** The frames. Each pair closes over the aisle; a few broke off, and so did stretches of the beam that ties their heads together. */
    private static void ribs(Kit I, List<double[]> ribs, double rake, int gone, int bow, int lee, double wreck) {
        double prev = 0; for (int i = 0; i < ribs.size(); i++) { double z0 = ribs.get(i)[0], n1 = ribs.get(i)[1], n2 = ribs.get(i)[2]; boolean mid = z0 < AFT + 8 && z0 > FORE - 6; double top = high(z0), cutA = i == gone || i == gone + 1 && n2 > .4 ? .42 + .25 * n1 : i == bow ? .4 + .2 * n1 : i == bow + 2 ? .5 + .4 * n1 : 2, fall = z0 < AFT + 8 && z0 > FORE - 6 ? 2 : n1 < wreck * .45 ? .38 + .5 * n2 : 2, cutB = i == gone && n2 > .5 || i == bow + 1 || i == bow ? .45 + .3 * n2 : 2; double tk = clip((i + 1 < ribs.size() ? z0 - ribs.get(i + 1)[0] : 7) * .155, 1.1, 2.5);
            for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], w = Math.abs(x); if (w > 31 || Math.abs(z - z0) > 20) continue; double cut = Math.min(x * lee > 0 ? cutA : cutB, n2 < .5 == x * lee > 0 ? fall : 2); for (int q = -10; q <= top + 1; q++) { double t = Math.max(0, q / top); if (t > cut + .04 * Math.sin(x * 2.3 + z)) break; double e = Math.abs(z - z0 - rake * Math.max(0, q)) - tk * (1.25 - .45 * t); if (e > 0) continue; double s = side(Math.min(q, top - .01), z0), deep = 4.6 - 1.7 * t; if (w > s + 1.3 || w < s - deep && !(q > top - deep)) continue; if (q > top - deep && w > s + 1.3) continue;
                I.set(c, F + q + S, w > s + .2 ? BONE : e > -.8 && t > .1 ? TUFF : END_STONE); } }
            if (i > 0 && cutA > 1 && cutB > 1 && fall > 1 && prev != 0 && hash(i, 3, I.seed) > .28) { double za = prev + rake * high(prev), zb = z0 + rake * top; I.tube(new double[][]{{0, F + high(prev) - 1.5, za}, {0, F + top - 1.5, zb}}, 2.1, DRIPSTONE); } prev = cutA > 1 && cutB > 1 && fall > 1 ? z0 : 0; }
        // two wales a side tie the frames together outside
        for (int s = -1; s < 2; s += 2) for (double t : new double[]{.2, .5}) { double[][] p = new double[ribs.size()][]; for (int i = 0; i < p.length; i++) { double z = ribs.get(i)[0], q = t * high(z); p[i] = new double[]{s * (side(q, z) + .6), F + q, z + rake * q}; } for (int i = 0; i + 1 < p.length; i++) { boolean cutNear = t > .4 && (i >= gone - 1 && i <= gone + 1 || i >= bow - 1 && i <= bow + 2); if (!cutNear && (t < .4 || hash(i, s, I.seed + 7) > .2 + .5 * wreck)) I.tube(new double[][]{p[i], p[i + 1]}, t < .4 ? 1.6 : 1.3, t < .4 ? BONE : DRIPSTONE); } }
    }
    /** Two sternposts with a broken transom arch between them: the front the quay looks at. */
    private static void stern(Kit I) {
        for (int s = -1; s < 2; s += 2) { double[][] p = {{s * 13, F - 12, STERN}, {s * 14, F + 14, STERN + 1}, {s * 18, F + 34, STERN + 4}, {s * 23, F + 53, STERN + 9}}; I.tube(spline(p, 6), widths(new double[]{5, 4.4, 3.6, 2.4}, 6, 4), END_STONE); int e = s; for (int k : new int[]{6, 22}) I.sdf((x, y, z) -> Math.max(hypot(x - e * (13 + k * .12), z - STERN - k * .07) - 5.6, Math.abs(y - F - k) - 1.1), k == 6 ? DRIPSTONE : GOLD, s * 14 - 9, s * 14 + 9, F + k - 2, F + k + 2, STERN - 7, STERN + 9); }
        I.sdf((x, y, z) -> { double q = y - F, a = Math.abs(x), arch = hypot(a * .86, q - 16) - 11.5; return Math.max(Math.max(Math.abs(z - STERN) - 2, a - 15), Math.max(q < 16 ? 11.6 - a : -arch, q - 33 + .035 * a * a)); }, DRIPSTONE, -16, 16, F, F + 34, STERN - 3, STERN + 3);
        I.sdf((x, y, z) -> { double q = y - F, a = Math.abs(x), arch = hypot(a * .86, q - 16); return Math.max(Math.abs(z - STERN) - 2.8, q < 16 ? Math.max(Math.abs(a - 12.6) - 1, 0 - q) : Math.abs(arch - 11.8) - 1.2); }, BONE, -16, 16, F, F + 30, STERN - 4, STERN + 4);
        for (int k = -2; k < 3; k++) { int x = k * 5; I.block(x + .5, F + 30, STERN + 2.5, I.lamp.light(), I.lamp.mat()); }
    }
    /** The part of the hull that never opened: stone from the ridge up to its own deck, with both bulkheads. */
    private static void whole(Kit I) {
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], w = Math.abs(x); if (z > AFT || z < FORE || w > 29) continue; for (int q = -9; q < 28; q++) { double s = side(q, z); if (w > s - 1) continue; I.set(c, F + q + S, q == 27 ? (Math.floorMod((int) Math.floor(x), 4) == 0 ? TUFF : DRIPSTONE) : z > AFT - 2 || z < FORE + 2 ? (q % 7 == 6 ? BRICK_END : DRIPSTONE) : BRICK_DEEP); } double s = side(28, z); if (w < s - .2 && w > s - 2 && Math.floorMod((int) Math.floor(z), 5) < 3) for (int q = 28; q < 30; q++) I.set(c, F + q + S, q == 29 ? BONE : DRIPSTONE); }
        // the king's bulkhead: a pale frame round the door, a crown in relief above it
        I.sdf((x, y, z) -> { double q = y - F, a = Math.abs(x); return Math.max(Math.abs(z - AFT - 1) - 2, Math.max(a - 9.6 + .06 * q, q - 15.5)); }, BRICK_END, -10, 10, F + 1, F + 16, AFT - 1, AFT + 3); I.sdf((x, y, z) -> { double q = y - F, a = Math.abs(x), t = Math.abs(mod(a + 2.5, 5) - 2.5); return Math.max(Math.abs(z - AFT - 1) - 1.4, Math.max(a - 7.6, Math.max(17.5 - q, q - 24.5 + t * 1.8))); }, GOLD, -8, 8, F + 17, F + 26, AFT - 1, AFT + 3);
        for (int s = -1; s < 2; s += 2) { I.niche(s * 13.5, F + 4, AFT - .5, 0, 1); I.niche(s * 17.5, F + 9, AFT - .5, 0, 1); }
    }
    private static void up(Kit I) {
        I.pave(-18, 123, 17, 140, 2, BRICK_DEEP, DEEPSLATE, BRICK_DEEP, 9); for (int x = -18; x < 18; x++) { int c = I.cell(x + .5, 140.5); I.set(c, 2 + S, BRICK_END); for (int y = -30; y < 2; y++) I.set(c, y + S, y < 0 ? PRISMARINE_DARK : BRICK_DEEP); }
        I.flight(0, 123, 2, -1, 9, 9, EndKit.DB, BRICK_DEEP, BRICK_DEEP); I.pave(-9, 109, 8, 113, 11, BRICK_END, BRICK_DEEP, BRICK_DEEP, 9); I.flight(0, 109, 11, -1, 9, 9, EndKit.DB, BRICK_DEEP, BRICK_DEEP);
        for (int s = -1; s < 2; s += 2) { for (int z = 101; z < 123; z++) { int y = z < 109 ? F - (z - 100) : z < 114 ? 11 : 11 - (z - 113); for (int w = 0; w < 3; w++) { int c = I.cell(s * (10.5 + w), z + .5); I.foot(c, y + 2, BRICK_DEEP); I.set(c, y + 2 + S, w == 1 ? END_STONE : DRIPSTONE); for (int k = 3; k < 8; k++) if (I.is(c, y + k + S, DEEPSLATE) || I.is(c, y + k + S, TUFF) || I.is(c, y + k + S, BASALT)) I.set(c, y + k + S, AIR); } }
            for (int[] p : new int[][]{{125, 2, 9}, {111, 11, 8}}) { int px = s < 0 ? -13 : 12, pz = p[0], y = p[1], hh = p[2]; I.sdf((a, b, c) -> Math.max(Math.abs(a - px - .5), Math.abs(c - pz - .5)) - (2.6 - 1.1 * Math.max(0, b - y) / hh), DRIPSTONE, px - 4, px + 5, y - 12, y + hh, pz - 4, pz + 5); I.box(px - 1, y + hh, pz - 1, px + 1, y + hh, pz + 1, GOLD); I.block(px + .5, y + hh + 1, pz + .5, "minecraft:soul_lantern[hanging=false]", SOUL_FIRE); I.niche(px + .5, y + 4, pz + 2.5, 0, 1); }
            for (int k = 0; k < 4; k++) for (int q = 130; q < 135; q++) { int x = s < 0 ? -19 - k : 18 + k, c = I.cell(x + .5, q + .5); I.foot(c, 1 - k, BRICK_DEEP); I.block(x + .5, 1 - k, q + .5, EndKit.DB + "_stairs[facing=" + (s < 0 ? "east" : "west") + ",half=bottom]", BRICK_DEEP); for (int y = 2 - k; y < 5; y++) I.set(c, y + S, y < 0 ? WATER : AIR); } }
    }
    /** Floor of the open aisle: paving between the two keels, ballast stone outside them, a light at the foot of every frame. */
    private static void aisle(Kit I, List<double[]> ribs, double rake) {
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], w = Math.abs(x); boolean aft = z > AFT + 3 && z < STERN + 3; if (!aft && !(z < FORE && z > BOW + 14)) continue; double s = side(1, z); if (w > (z > STERN - 4 ? 9 : s - 2)) continue; int y = F + S; for (int k = -4; k < 0; k++) I.set(c, y + k, DRIPSTONE);
            boolean keel = w > 3 && w < 6; I.set(c, y, keel ? END_STONE : w < 3 ? ((int) Math.floor(z / 2) & 1) == 0 ? BRICK_DEEP : DRIPSTONE : w < 9 ? BRICK_DEEP : hash(c, 5, I.seed) < .3 ? GRAVEL : DRIPSTONE); if (aft && w < 9) for (int k = 1; k < 14; k++) I.set(c, y + k, AIR);
            if (w > 4 && w < 5 && Math.floorMod((int) Math.floor(z), 7) == 3) I.block(c, y, I.lamp.light(), I.lamp.mat()); // lights sunk into the keel from end to end
            for (int k = 1; k < 20; k++) if (I.tag[c * I.ny + y + k] != Volume.BUILT) I.set(c, y + k, AIR); // no rock of the ridge inside the hull
            double heap = w > 11 ? 2.6 * fbm(x / 5, z / 7, I.seed + 55, 2) + (w - 13) * .28 : 0; if (aft) for (int k = 1; k <= heap; k++) if (I.get(c, y + k) == 0) I.set(c, y + k, k == (int) heap ? GRAVEL : TUFF); }
        for (int c = 0; c < I.n2; c++) { double z = I.Z[c], w = Math.abs(I.X[c]); if (z < AFT || z > AFT + 3.9 || w > side(1, z) - 1) continue; for (int k = 0; k > -14; k--) { int y = F + S + k; if (y < 1 || Mat.kind(I.get(c, y)) == 1 && k < -4) break; if (Mat.kind(I.get(c, y)) != 1) I.set(c, y, k == 0 ? BRICK_DEEP : DRIPSTONE); } } // the floor reaches the bulkhead, no slot before it
        for (int i = 0; i < ribs.size(); i++) { double z = ribs.get(i)[0]; if (z < AFT + 9 || z > STERN - 8) continue; for (int s = -1; s < 2; s += 2) { double x = s * 9.5; I.box(x, F + 1, z, x, F + 2, z, BRICK_END); I.block(x, F + 3, Math.floor(z) + .5, I.lamp.light(), I.lamp.mat()); } }
    }
    private static void chamber(Kit I) {
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], q = EndKit.oct(x, z); if (q > 17) continue; for (int y = F + 1; y < F + 16; y++) { double lim = 14.5 - Math.max(0, y - F - 8) * 1.05; if (q < lim) I.set(c, y + S, AIR); else if (q < lim + 1.1 && y > F + 7) I.set(c, y + S, (y & 1) == 0 ? DRIPSTONE : BRICK_DEEP); } if (q < 15) I.set(c, F + S, Math.abs(q - 13) < .6 ? END_STONE : Math.abs(x) > 3 && Math.abs(x) < 6 ? END_STONE : (Math.floorDiv((int) Math.floor(z), 2) & 1) == 0 ? BRICK_DEEP : DRIPSTONE); }
        // frames of the hull show inside as ribs along both walls and over the vault
        for (int z = -10; z <= 10; z += 5) if (z != 0) for (int s = -1; s < 2; s += 2) for (int y = F + 1; y < F + 13; y++) { double lim = 14.5 - Math.max(0, y - F - 8) * 1.05, w = Math.min(lim, (lim / .71) - Math.abs(z + .5)); int x = (int) Math.floor(w) - 1; if (x > 6) for (int k = 0; k < 2; k++) I.set(I.cell(s * (x + k + .5), z + .5), y + S, END_STONE); }
        for (int y = F + 1; y < F + 10; y++) for (int x = -4; x < 4; x++) for (int z = 12; z < AFT + 4; z++) I.set(I.cell(x + .5, z + .5), y + S, y == F + 9 && (x == -4 || x == 3) ? BRICK_END : AIR); for (int x = -4; x < 4; x++) for (int z = 13; z < AFT + 4; z++) I.set(I.cell(x + .5, z + .5), F + S, x == -4 || x == 3 ? END_STONE : BRICK_DEEP);
        for (int z = 17; z < AFT - 3; z += 5) { I.niche(-4.5, F + 3, z + .5, 1, 0); I.niche(4.5, F + 3, z + .5, -1, 0); }
        I.door(-4, F + 1, AFT - 1, 3, F + 9, AFT, DRIPSTONE, BRICK_END);
        I.dais(F, BRICK_DEEP, BRICK_END, "minecraft:end_stone_brick", BRICK_END); for (int k = -1; k < 2; k++) { I.slot(k * 4 + .5, F + 2, F + 8, -14.5, 0, 1, BRICK_END); for (int s = -1; s < 2; s += 2) I.slot(s * 14.5, F + 2, F + 7, k * 5 + (k > 0 ? -2.5 : k < 0 ? 3.5 : .5), -s, 0, BRICK_END); }
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], q = hypot(x, z); if (q > 4.2) continue; int y = F + 14 + S; while (y < F + 20 + S && I.get(c, y) == 0) y++; if (q < 3) I.block(c, y, I.lamp.light(), I.lamp.mat()); else I.set(c, y, GOLD); }
        for (int q = 0; q < 4; q++) { double x = (q & 1) == 0 ? -9.5 : 9.5, z = (q & 2) == 0 ? -9.5 : 9.5; I.box(x, F + 1, z, x, F + 1, z, BRICK_END); I.block(x, F + 2, z, I.lamp.light(), I.lamp.mat()); }
    }
    /** A stump on the whole deck; its upper length fell over the weather side and leans there against the hull. */
    private static void mast(Kit I, int lee, double tall) {
        int y = F + 27; I.cyl(0, y - 3, y + 3, -14, 7, DRIPSTONE, 5.6); I.cyl(0, y + 2, y + tall, -14, 4, END_STONE, 3.2); I.sdf((x, b, z) -> Math.max(hypot(x, z + 14) - 5.2, Math.abs(b - y - 9) - 1), GOLD, -7, 7, y + 7, y + 11, -21, -7);
        for (int c = 0; c < I.n2; c++) if (hypot(I.X[c], I.Z[c] + 14) < 4.4) for (int k = 0; k < 5 * hash(c, 3, I.seed); k++) I.set(c, (int) (y + tall - k) + S, AIR); // splintered head
        double[] a = {-lee * 25, F + 22, 4}, b = {-lee * 76, 0, -12}; I.tube(new double[][]{a, {-lee * 50, 12, -4}, b}, new double[]{3.4, 3, 2.6}, END_STONE); for (int s = -1; s < 2; s += 2) I.tube(new double[][]{{-lee * 50, 12, -4}, {-lee * 53, 7, -4 + s * 17}}, 1.7, DRIPSTONE);
    }
    /** The royal hold under the foredeck, open to whoever follows the lee path round to the breach. */
    private static void hold(Kit I, int lee) {
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], w = Math.abs(x); if (z > -74 || z < -112) continue; double s = side(8, z); if (w < s - 1) { for (int q = 9; q < 11; q++) I.set(c, F + q + S, q == 10 ? ((int) Math.floor(x) & 3) == 0 ? TUFF : DRIPSTONE : DRIPSTONE); for (int q = 1; q < 9; q++) if (w < s - 5 && I.tag[c * I.ny + F + q + S] != Volume.BUILT) I.set(c, F + q + S, AIR); }
            if (z < -75 && z > -77 && w < s) for (int q = 1; q < 9; q++) if (w > 3 || q > 5) I.set(c, F + q + S, DRIPSTONE); }
        for (int z = -90; z < -83; z++) for (int x = 6; x < 32; x++) for (int q = 1; q < 6; q++) { int c = I.cell(lee * (x + .5), z + .5); if (Math.abs(z + 86.5) < 3 || q < 4) I.set(c, F + q + S, AIR); } // the breach
        for (int z = -106; z < -78; z += 7) { int zz = z; for (int s = -1; s < 2; s += 2) if (!(s == lee && Math.abs(z + 87) < 5)) { double w = side(3, z) - 6; if (w > 3) { I.box(s * w, F + 1, z, s * w, F + 8, z, END_STONE); I.block(s * w, F + 5, z, I.lamp.light(), I.lamp.mat()); I.block(s * (w - 2), F + 8, z, "minecraft:soul_lantern[hanging=true]", SOUL_FIRE); } } }
        I.box(-3, F + 1, -109, 2, F + 1, -106, BRICK_END); I.box(-2, F + 2, -109, 1, F + 5, -108, DRIPSTONE); I.box(-1, F + 2, -108, 0, F + 2, -108, GOLD); // a stone seat
        I.chest(.5, F + 2, -106.5, "secret"); I.secret(.5, F + 1, -103.5); I.mustWalk("along the lee shore to the royal hold", 0, 133.5, .5, F + 1, -103.5, 3); I.block(-2.5, F + 2, -106.5, I.lamp.light(), I.lamp.mat()); I.block(2.5, F + 2, -106.5, I.lamp.light(), I.lamp.mat());
    }
    private static void trailMarks(Kit I, double[][] path) { for (int i = 1; i < path.length - 1; i++) { double x = path[i][0] * 1.075, z = path[i][1]; int y = I.at(x, z); if (y > 25) continue; for (int k = -2; k < 3; k++) I.put(x, y + k, z, BRICK_END); I.block(Math.floor(x) + .5, y + 3, Math.floor(z) + .5, "minecraft:soul_lantern[hanging=false]", SOUL_FIRE); } }
}
