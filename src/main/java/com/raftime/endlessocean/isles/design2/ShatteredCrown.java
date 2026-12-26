package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.Ground.*;

/**
 * 071 Shattered Crown: teeth of rock on a broken ring lean over a lagoon. From the quay and the ring of stones on the inner shelf a ledge climbs under the teeth, crosses the missing piece of
 * the rim on a rope bridge and ends at a light behind orange glass, in a notch of the highest tooth. A sea cave runs through the wall behind.
 */
public final class ShatteredCrown implements Blueprint {
    private static final String PLAN = "35.263342 38.526374 24.7677 23.37 24.15 x2.4855";
    private record P(String n, String rock, Mat tooth, Mat tooth2, Mat ridge, Mat g, Mat g2, String[] trees, String copper, double temp, double humid, double snow, String light) {}
    private static final P[] PAL = {
        new P("heather", "grey", ANDESITE, STONE, TUFF, GRASS, GRASS_COLD, new String[]{"pine", "birch"}, "waxed_exposed_cut_copper", -.1, .1, Double.NaN, "day"),
        new P("slate", "slate", DEEPSLATE, BASALT, TUFF, GRASS_COLD, MOSS, new String[]{"pine"}, "waxed_oxidized_cut_copper", -.35, .2, 58, "cold"),
        new P("rust", "umber", TERRACOTTA_BROWN, DRIPSTONE, GRANITE(), GRASS_DRY, GRASS, new String[]{"autumn", "gold"}, "waxed_weathered_cut_copper", .05, -.1, Double.NaN, "sunset")};
    private static Mat GRANITE() { return TUFF; }

    @Override public Volume build(long seed) {
        final int n = 398; LargeKit I = new LargeKit(n, 24 + 116, seed, 24); Rng r = I.r; P p = PAL[mod((int) seed, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid;
        final Sketch K = new Sketch(PLAN, 344, seed, .06, r.random() < .5, r.integers(4) * Math.PI / 2); double[] mid = K.spot("45"); Rim R = new Rim(K.line("372633425263747677"), mid[0], mid[1]); R.field(I, 46);
        // the crown: a ridge all round, teeth of uneven height upon it, one piece missing on one side of the highest
        final double top = R.near(K.spot("52")[0], K.spot("52")[1]); final boolean west = r.random() < .5; final double gap = top + (west ? -1 : 1) * r.uniform(72, 84), hw = r.uniform(17, 22); final int dir = west ? 1 : -1; // dir: along the line from the shelf toward the light
        List<double[]> teeth = new ArrayList<>(); teeth.add(v(top, r.uniform(82, 92), r.uniform(17, 20))); for (int g = -1; g < 2; g += 2) for (double u = top + g * r.uniform(30, 35); u > 4 && u < R.n - 4; u += g * r.uniform(23, 36)) teeth.add(v(u, r.uniform(40, 70) * (1 - .25 * Math.abs(u - top) / R.n), r.uniform(12, 18)));
        final double[] H = new double[R.n]; for (int i = 0; i < R.n; i++) { double e = Math.min(1, Math.min(i, R.n - 1 - i) / 24.), h = (24 + 5 * fbm(i / 17., 1, seed + 1, 2)) * Math.sqrt(e); for (double[] t : teeth) { double q = (i - t[0]) / t[2] + .25 * fbm(i / 7., t[0], seed + 2, 2); if (Math.abs(q) < 1) h = Math.max(h, t[1] * (1 - Math.pow(Math.abs(q), 2.6)) * (.55 + .45 * e) + 3.5 * (hash((long) Math.floor(i / 5.), 3, seed) - .5)); } double g = Math.abs(i - gap); if (g < hw + 26) h = g < hw ? -99 : Math.max(h, 41); H[i] = h; }
        final double lean = r.uniform(.22, .30);
        // low ground: a shelf inside the rim with the quay, foothills outside, the lagoon between
        double[] rel = K.field(I), land = K.spot("36"), inner = unit(mid[0] - land[0], mid[1] - land[1]); double sh = R.near(land[0], land[1]) , shelfU = west ? Math.min(sh, gap - hw - 70) : Math.max(sh, gap + hw + 70); shelfU = clip(shelfU, 34, R.n - 35); double[] shelf = R.at(shelfU, -30), sw = R.at(shelfU, -60);
        double[] in = unit(sw[0] - shelf[0], sw[1] - shelf[1]); double[] ds = I.field((x, z, c) -> hypot(x - shelf[0], z - shelf[1]) + 7 * fbm(x / 17, z / 17, seed + 4, 3));
        double[] h = I.field((x, z, c) -> { double o = R.s[c] > 900 ? 60 : Math.abs(R.s[c]) - 13, e = R.s[c] > 900 ? 0 : H[(int) R.u[c]] < 0 ? 0 : 1, f = -o * .55 * (1 + .4 * fbm(x / 13, z / 13, seed + 5, 3)) + 3 * e; double q = ds[c] < 43 ? Math.min(6.5, 1 + (43 - ds[c]) * .42) + 2 * fbm(x / 15, z / 15, seed + 6, 2) * sm(43, 25, ds[c]) : -99; if (e == 0) f = Math.min(f, -3); return Math.max(f, q); });
        double[] mouth = I.seg(new double[][]{{mid[0], mid[1]}, {K.spot("48")[0] * 1.9 - mid[0] * .9, K.spot("48")[1] * 1.9 - mid[1] * .9}}).d(); double[] sea = I.edt((x, z, c) -> h[c] <= 0), sb = I.seabed(I.field((x, z, c) -> -sea[c]), 24, 11); I.edit(h, (q, x, z, c) -> { q = q > 0 ? q : hypot(x - mid[0], z - mid[1]) < 105 ? Math.max(sb[c], -9) : sb[c]; return mouth[c] < 15 && ds[c] > 40 && (R.s[c] > 900 || R.s[c] < 25 || true) && !(R.s[c] < 900 && H[(int) R.u[c]] > 0 && Math.abs(R.s[c]) < 20) ? Math.min(q, -7) : q; });
        I.build(h, p.rock, new LargeKit.Rock().amp(1.6).dip(.06).notch(1.5)); crown(I, R, H, lean, p);

        // the way: from the shelf along the inner face of the teeth, half cut into the rock
        final double uG0 = gap - dir * (hw + 5), uG1 = gap + dir * (hw + 5), Y1 = 31, Y2 = 45; double u0 = shelfU, y0 = 7, len = Math.abs(uG0 - u0); if (len < 60) { u0 = clip(uG0 - dir * 62, 14, R.n - 15); len = Math.abs(uG0 - u0); }
        List<double[]> up = face(I, R, lean, u0, uG0, y0, Y1, 2, 9), on = face(I, R, lean, uG1, top - dir * 7, Y1, Y2, 8, 2);
        // the notch in the highest tooth and the cave through the wall
        double[] nt = R.at(top, -lean * Y2), nd = in(R, top); { double[] e = on.get(on.size() - 1), t = v(nt[0] + nd[0] * 4.5, Y2, nt[1] + nd[1] * 4.5); int m = (int) (hypot(t[0] - e[0], t[2] - e[2]) * 2) + 1; for (int i = 1; i <= m; i++) on.add(v(e[0] + (t[0] - e[0]) * i / m, Y2, e[2] + (t[2] - e[2]) * i / m)); } notch(I, R, top, nt, Y2); double uc = top + dir * r.uniform(34, 46); uc = clip(uc, 30, R.n - 31); double[] c0 = R.at(uc, 2), cOut = R.at(uc, 44), cIn = R.at(uc, -40); I.ball(c0[0], 2, c0[1], 11, null, 8); I.tube(new double[][]{{cOut[0], 0, cOut[1]}, {R.at(uc + 6, 20)[0], .5, R.at(uc + 6, 20)[1]}, {c0[0], 1, c0[1]}}, v(6, 5, 6), null); I.tube(new double[][]{{c0[0], 0, c0[1]}, {R.at(uc - 5, -20)[0], .5, R.at(uc - 5, -20)[1]}, {cIn[0], 0, cIn[1]}}, v(4, 3.4, 4), null);
        I.rebed(); I.tidy(); I.dress(I.two(p.g, p.g2, 14, .1, 0), new LargeKit.Dress().ledge(p.g).scree(true).snow(p.snow).cliff(1.5).beach(GRAVEL).shingle(GRAVEL)); I.flood();
        way(I, up, 2.1, ROCK); way(I, on, 2.1, ROCK); handrail(I, up, 1.9, 6, "stone_brick_wall", null); handrail(I, on, 1.9, 6, "stone_brick_wall", null); niches(I, up, 2, 13); niches(I, on, 2, 13);

        // quay, village and the ring of stones on the shelf
        Settlement s = new Settlement(I, Setting.HIGHLAND, seed).turf(p.g); int qd = Joinery.face(in[0], in[1]); double qx = Joinery.DX[qd], qz = Joinery.DZ[qd]; double[] st = v(shelf[0], shelf[1]), foot = up.get(0); double[] ring = v(shelf[0] - in[1] * 20 * dir, shelf[1] + in[0] * 20 * dir); double[] rA = R.at(shelfU - dir * 26, -31); ring[0] = rA[0]; ring[1] = rA[1];
        double[] q0 = st.clone(); while (I.at(q0[0], q0[1]) > 1 && I.inside(q0[0] + qx * 3, q0[1] + qz * 3)) { q0[0] += qx; q0[1] += qz; } q0[0] = Joinery.mid(q0[0] - qx * 2); q0[1] = Joinery.mid(q0[1] - qz * 2); s.reserve(ring[0], ring[1], 12.5); s.quay(q0[0], q0[1], (int) qx, (int) qz, 9); for (int i = 0; i < 16; i += 4) s.reserve(up.get(i)[0], up.get(i)[2], 3.5);
        s.lane(s.route(q0[0] - qx, q0[1] - qz, st[0], st[1]), 3); s.lane(s.route(st[0], st[1], foot[0] + in[0] * 5, foot[2] + in[1] * 5), 3); double[] far = R.at(shelfU - dir * 12, -34), far2 = R.at(shelfU + dir * 24, -36); if (I.at(far[0], far[1]) > 2) s.lane(s.route(st[0], st[1], far[0], far[1]), 3); if (I.at(far2[0], far2[1]) > 2) s.lane(s.route(st[0], st[1], far2[0], far2[1]), 3); s.settle(4, 2, 1, 1, 0);
        way(I, overland(I, new double[][]{{foot[0] + in[0] * 5, foot[2] + in[1] * 5}, {foot[0], foot[2]}}, .6, Double.NaN, foot[1]), 1.8, ROCK); int tall = stones(I, r, ring[0], ring[1], R, shelfU - dir * 26, lean, p); s.finish("shelf village"); for (int c = 0; c < I.n2; c++) if (!s.free(c)) { if (I.keep == null) I.keep = new boolean[I.n2]; I.keep[c] = true; }

        double[] A = up.get(up.size() - 1), B = on.get(0); List<double[]> bridge = Spans.hang(I, v(A[0], A[1], A[2]), v(B[0], B[1], B[2]), 4.5, new Spans.Style("spruce", "stripped_spruce_log", "dark_oak_fence", "polished_andesite"));
        beacon(I, nt, Y2, in(R, top), p.copper);
        // cave: a bank to climb out on, and the chest behind it
        I.ball(c0[0], -2.2, c0[1], 5, GRAVEL, 2.6); double[] hold = v(Joinery.mid(c0[0]), Joinery.mid(c0[1])); int cy = 4; while (cy > -3 && !Joinery.solid(I, hold[0], cy - 1, hold[1])) cy--; I.chest(hold[0], cy, hold[1], "secret"); I.secret(hold[0], cy, hold[1]); glow(I, r, c0[0], c0[1], 9); I.protect(c0[0] - 13, -7, c0[1] - 13, c0[0] + 13, 12, c0[1] + 13);
        I.f = I.floor(); I.sl = I.slope(I.gau(Volume.real(I.f), 1.1)); I.woods(p.trees, .02, LargeKit.t().lo(4).hi(60).slope(1.1), 8, .3); I.woods("bush", .014, LargeKit.t().lo(3).gap(1).slope(1.5)); I.reef(.04, false); draft(I); Joinery.finish(I); Tidy.loose(I);
        double[] pr = v(q0[0] + qx * 10, q0[1] + qz * 10); I.raft(pr[0] + qx * 8 - qz * 8, pr[1] + qz * 8 + qx * 8);
        I.label(pr[0], pr[1], "Landing: inner quay"); I.label(st[0], st[1], "Shelf village"); I.label(ring[0], ring[1], "Ring of stones"); double[] h1 = up.get(up.size() / 2); I.label(h1[0], h1[2], "Ledge under the teeth", (int) h1[1]); double[] bm = bridge.get(bridge.size() / 2); I.label(bm[0], bm[2], "Rope bridge", (int) bm[1]); I.label(nt[0], nt[1], "Payoff: the light in the crown", (int) Y2); I.label(c0[0], c0[1], "Secret: sea cave", 3); I.label(cOut[0], cOut[1], "Outer cave mouth", 1);
        double yaw = Math.toDegrees(Math.atan2(nt[1] - mid[1], nt[0] - mid[0])) + 90; I.view(yaw, 26, p.light, .95); sites(I, 3, 12, List.of()); I.mustSail("into the lagoon", pr[0], pr[1], 12); double[] e1 = up.get(up.size() - 4); I.mustWalk("quay to the ledge", pr[0], pr[1], e1[0], e1[1], e1[2], 3); I.mustWalk("over the bridge to the light", pr[0], pr[1], nt[0], Y2, nt[1], 5); I.mustWalk("ring of stones", pr[0], pr[1], ring[0], ring[1], 6); I.mustWalk("swim into the sea cave", pr[0], pr[1], hold[0], cy, hold[1], 4); Tidy.origins(I); { List<double[]> all = new ArrayList<>(up); all.addAll(on); Volume.Need q = I.needs.get(I.needs.size() - 1); Tidy.trace(I, q.ax(), q.az(), all); }
        if (Boolean.getBoolean("faults")) System.out.println(s.houses.size() + " houses " + s.faults); return I;
    }
    private static double[] in(Rim R, double u) { double[] a = R.at(u, 0), b = R.at(u, -10); return unit(b[0] - a[0], b[1] - a[1]); }
    /** Half thickness of the wall at a height; teeth thin out toward their tips. */
    private static double thick(double y, double H) { return 7.5 + 9 * Math.exp(-Math.max(y, -4) / 9) + 2.2 * (1 - sm(0, H, y)) - 4.5 * sm(.55, 1, y / Math.max(H, 1)); }
    /** The leaning wall itself: bedding planes tilt with it, blocks have dropped out along joints. */
    private static void crown(LargeKit I, Rim R, double[] H, double lean, P p) {
        long sd = I.seed + 90; for (int c = 0; c < I.n2; c++) { if (R.s[c] > 900) continue; double s = R.s[c], u = R.u[c], x = I.X[c], z = I.Z[c]; double hh = H[(int) u]; if (hh < 0) { hh = -4 + 5 * fbm(x / 7, z / 7, sd, 3); if (Math.abs(s) > 16) continue; } double joint = 1.5 * (hash((long) Math.floor((u + .35 * s) / 6), 5, sd) - .5);
            for (int y = -I.sea + 2; y < Math.min(hh, 114); y++) { double w = s + lean * Math.max(y, 0) + 2.6 * fbm(u / 19, y / 23., sd + 1, 3), t = thick(y, hh) + joint * sm(4, 14, y) + 1.4 * fbm(u / 6, y / 5., sd + 2, 2) + 1.1 * Math.floor(2.5 * fbm(y / 8. + s / 30, u / 60, sd + 3, 2)); if (y < 0) t += -y * 1.1; if (Math.abs(w) > t) continue; double b = fbm(u / 26, y / 6. + s / 9, sd + 4, 2); boolean low = y < 22 + 8 * fbm(u / 14, 2, sd + 5, 2); I.set(c, y + I.sea, low ? b > .15 ? STONE : p.ridge : b > .22 ? p.tooth2 : b < -.35 ? p.ridge : p.tooth); } }
    }
    /** Points of a ledge along the inner face from u0 to u1, rising from y0 to y1. */
    private static List<double[]> face(LargeKit I, Rim R, double lean, double u0, double u1, double y0, double y1, double flat0, double flat1) {
        double L = Math.abs(u1 - u0); List<double[]> P = new ArrayList<>(); int n = (int) (Math.abs(u1 - u0) * 2.2); double o = 0; for (int i = 0; i <= n; i++) { double t = i / (double) n, y = y0 + (y1 - y0) * clip((t * L - flat0) / (L - flat0 - flat1), 0, 1), u = u0 + (u1 - u0) * t, want = -lean * y - thick(y, 60) + 1.2; double[] a = R.at(u, 0); double s = want - 7; double[] q = R.at(u, s); while (s < want + 8 && !Joinery.solid(I, q[0], y + 1, q[1])) { s += .5; q = R.at(u, s); } double w = clip(s + .8, want - 5, want + 6); o = i == 0 ? w : o + clip(w - o, -.22, .22); q = R.at(u, o); P.add(v(q[0], y, q[1])); } return P;
    }
    /** An opening through the tooth, wide enough to walk about in, and a sill before it. */
    private static void notch(LargeKit I, Rim R, double u, double[] q, double y) { double[] d = in(R, u); for (int c = 0; c < I.n2; c++) { double x = I.X[c] - q[0], z = I.Z[c] - q[1]; if (hypot(x, z) > 30) continue; double a = x * d[0] + z * d[1], w = Math.abs(-x * d[1] + z * d[0]); double half = 6.5 + .8 * fbm(a / 4, w / 4, I.seed + 97, 2); if (w < half && Math.abs(a) < 26) for (int h = 0; h < 11 - w * w * .10; h++) I.set(c, (int) y + h + I.sea, AIR); if (w < half + 2 && a > -8 && a < 11) for (int h = 1; h < 7 - Math.max(0, a - 3) * .7; h++) if (I.get(c, (int) y - h + I.sea) == 0) I.set(c, (int) y - h + I.sea, STONE); } }
    /** Recessed light behind orange glass in a stepped copper surround, seen from both sides of the wall. */
    private static void beacon(LargeKit I, double[] q, double y, double[] d, String cu) {
        Joinery.Bench B = Joinery.Bench.facing(I, q[0], y, q[1], d[0], d[1]); for (int a = -3; a <= 3; a++) for (int b = -2; b <= 3; b++) { if (!Joinery.solid(I, B.wx(a, b), y - 1, B.wz(a, b)) || true) B.put(a, -1, b, Math.abs(a) == 3 || b == -2 || b == 3 ? "polished_andesite" : "stone_bricks"); }
        for (int q1 = 0; q1 < 8; q1++) for (int a = -3; a <= 3; a++) { int e = Math.max(Math.abs(a), Math.abs(q1 - 4)); if (q1 == 0) { B.put(a, 0, 1, "polished_andesite"); if (Math.abs(a) < 3) { B.put(a, 0, 0, "stone_brick_stairs[facing=north,half=bottom]"); B.put(a, 0, 2, "stone_brick_stairs[facing=south,half=bottom]"); } continue; } if (e == 0 || e == 1) { B.put(a, q1, 1, "shroomlight"); B.put(a, q1, 0, "orange_stained_glass"); B.put(a, q1, 2, "orange_stained_glass"); } else if (e == 2) { for (int b = 0; b < 3; b++) B.put(a, q1, b, cu); } else if (e == 3 && (Math.abs(a) < 3 || Math.abs(q1 - 4) < 3)) B.put(a, q1, 1, cu); }
        for (int a = -1; a <= 1; a++) B.put(a, 8, 1, cu + "_slab[type=bottom]"); I.chest(B.wx(3, 0), (int) y, B.wz(3, 0), "main"); B.put(-3, 0, 0, "barrel[facing=up]"); B.put(-3, 1, 0, "lantern[hanging=false]"); I.protect(q[0] - 9, y - 3, q[1] - 9, q[0] + 9, y + 12, q[1] + 9);
    }
    /** Ring of standing stones on trodden ground, the tallest toward the wall; above it a window cut right through the rock. */
    private static int stones(LargeKit I, Rng r, double x, double z, Rim R, double u, double lean, P p) {
        double[] d = in(R, u); double a0 = Math.atan2(-d[1], -d[0]); for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) if (hypot(a, b) < 4.4) { double px = Joinery.mid(x) + a, pz = Joinery.mid(z) + b; int g = I.at(px, pz); Joinery.set(I, px, g - 1, pz, hypot(a, b) < 1.5 ? "smooth_stone" : hash(a, b, I.seed) < .4 ? "mossy_cobblestone" : "gravel"); }
        int n = 9, tall = 0; for (int i = 0; i < n; i++) { double a = a0 + i * TAU / n, q = 8.5; int H = i == 0 ? 8 : 4 + r.integers(3); double px = Joinery.mid(x + Math.cos(a) * q), pz = Joinery.mid(z + Math.sin(a) * q); int g = Math.min(I.at(px, pz), Math.min(I.at(px + 1, pz), I.at(px, pz + 1))); boolean fallen = i == 4 || i == 7 && r.random() < .5; int fx = Joinery.face(Math.cos(a), Math.sin(a)); if (fallen) { for (int e = 0; e < H; e++) for (int w = 0; w < 2; w++) { double ox = px + Joinery.DX[fx] * -e + Math.abs(Joinery.DZ[fx]) * w, oz = pz + Joinery.DZ[fx] * -e + Math.abs(Joinery.DX[fx]) * w; int og = I.at(ox, oz); if (Math.abs(og - g) < 3) Joinery.set(I, ox, og, oz, e % 3 == 1 ? "mossy_cobblestone" : "andesite"); } continue; }
            for (int y = -2; y < H; y++) for (int e = 0; e < 2; e++) for (int w = 0; w < 2; w++) { if (y == H - 1 && (e + w == 2 || i % 2 == 0 && e + w == 0)) continue; Joinery.set(I, px + e, g + y, pz + w, hash(i * 7 + e, y + w * 3, I.seed + 5) < .25 ? "tuff" : y < 1 ? "mossy_cobblestone" : "andesite"); } tall = Math.max(tall, g + H); }
        double[] a = R.at(u, -40), b = R.at(u, 30); I.tube(new double[][]{{a[0], 16, a[1]}, {b[0], 18, b[1]}}, v(1.9, 2.1), null); I.clear(x, z, 13); return tall;
    }
    /** Light in a cave: glow berries from the roof and shroomlight in cracks. */
    static void glow(LargeKit I, Rng r, double x, double z, double R) { for (int i = 0; i < 26; i++) { double a = r.uniform(0, 6.28), q = R * Math.sqrt(r.random()), px = Joinery.mid(x + Math.cos(a) * q), pz = Joinery.mid(z + Math.sin(a) * q); int y = 4; while (y < 16 && !Joinery.solid(I, px, y, pz)) y++; if (y > 15 || Joinery.mat(I, px, y - 1, pz) != 0 || !Joinery.solid(I, px, y + 1, pz)) continue; if (i % 5 == 0) { Joinery.set(I, px, y, pz, "shroomlight"); continue; } int len = r.integers(1, 4); for (int k = 1; k <= len && y - k > 3; k++) if (Joinery.mat(I, px, y - k, pz) == 0) Joinery.set(I, px, y - k, pz, k == len || y - k == 4 ? "cave_vines[berries=true,age=25]" : "cave_vines_plant[berries=" + (k % 2 == 1) + "]"); } }
}
