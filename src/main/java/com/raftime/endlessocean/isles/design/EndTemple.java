package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.*;

/**
 * The End Temple: a closed black bud of seven or nine leaning monoliths over the End portal, inside a ring sea. Port of nether.py end_temple.
 * Drawn with its stair to the north, then turned as a whole. Hooks for the encounter: "turn" (quarter turns in r), "gate", "hall", "portal", "quay".
 */
public final class EndTemple implements Blueprint {
    private record P(String n, Mat a, Mat b, Mat c, Mat glow, Mat trim) {}
    private static final P[] PAL = {new P("Black rock, green light", BLACKSTONE, DEEPSLATE, BASALT, PORTAL, END_STONE), new P("Slate, violet light", DEEPSLATE, BLACKSTONE, TUFF, AMETHYST, PURPUR), new P("Sea-worn, pale light", BLACKSTONE, DEEPSLATE, PRISMARINE_DARK, SEA_LANTERN, QUARTZ)};
    /** Floor of the hall above the sea, and where the middle of the doors stands before turning. */
    public static final int FLOOR = 33, GATE_Z = -41, HIGH = 170, SEA = 34;
    /** Negative inside the pointed arch of the gate: across from its middle, up from the floor, how much narrower. */
    public static double arch(double across, double up, double g) { return Math.max(Math.abs(across) - (8.5 - g), up - (30 - g) + Math.abs(across) * .95); }

    /** The petals. ask() fills in where a point lies in them. */
    private static final class Bud {
        final int N; final double tw, R0; final double[] Ho, flick; final long sd; double q, H, s, th, rc, t, hw, at; int i;
        Bud(int N, double tw, double R0, double[] Ho, double[] flick, long sd) { this.N = N; this.tw = tw; this.R0 = R0; this.Ho = Ho; this.flick = flick; this.sd = sd; }
        void ask(double x, double y, double z) {
            q = hypot(x, z); double g = mod(Math.atan2(x, -z) - tw * Math.pow(clip((y - 20) / 110, 0, 1), 1.3), TAU); i = clip((int) Math.floor(g / TAU * N), 0, N - 1); H = Ho[i]; s = clip((y + 6) / (H + 6), 0, 1); th = 11 * (1 - .55 * s);
            rc = R0 * (1 + .85 * s) * Math.pow(clip(1 - Math.pow(s, 1.9), 0, 1), .8) + (i % 2 == 0 ? 2.4 : -1.6) * (1 - s) + flick[i] * sm(.62, 1, s); double m = Math.max(q, 4); t = (g - (i + .5) * TAU / N) * m; hw = Math.PI / N * m - (1.15 + .9 * (1 - s)); at = Math.abs(t);
        }
        boolean petal(double y) {
            if (Math.abs(q - rc) > th / 2 + 6 || at > hw + .6 || y - H + 4 + at * 1.1 >= 0) return false; double d = Math.abs(q - rc) - th / 2; if (q > rc) d -= .9 * Math.abs(Math.sin(t * .62 + i)) + 1.4 * fbm(t / 9 + i * 7, y / 26, sd, 3) + .8 * clip(1 - at / Math.max(hw, 1), 0, 1) * 3 - 1.2;
            return d < 0 && at - hw - .5 * fbm(y / 7, i, sd + 4, 2) < 0;
        }
    }

    @Override public Volume build(long seed) {
        final int n = 260, S = SEA; NetherKit I = new NetherKit(n, HIGH, seed, S, WATER, DEEPSLATE); I.light = "storm"; I.face = -Math.PI / 2; I.axes(); Rng r = I.r; P A = PAL[mod((int) seed - 1, 3)]; I.pal = A.n; double[] R = I.field((x, z, c) -> hypot(x, z)); final double F = FLOOR;
        NetherKit.Cells V = I.vor(5, 0); double[] rd = V.rd(); double ri = r.uniform(60, 66);
        double[] h = I.field((x, z, c) -> {
            double cx = V.x()[c], cz = V.z()[c], cr = hypot(cx, cz), lift = fbm(cx / 22, cz / 22, seed + 3, 3), sk = sm(ri + 4, 41, cr + 9 * lift), v = Math.max(-33, cr < ri + 8 + 8 * lift ? Math.rint(-14 + (F + 14) * sk + (rd[c] - .5) * 7 * sm(.02, .3, sk) * sm(1, .8, sk)) : -33 + 18 * sm(ri + 17, ri + 2, cr));
            if (-cz > 30 && -cz < 100) { double sp = Math.max(Math.abs(cx) - 23 - 5 * lift, 0) / 11; v = Math.max(v, Math.rint(interp(-cz, new double[]{36, 86, 98}, new double[]{F - 1, 3, -6}) - 26 * Math.pow(sp, 1.3) + (sp > 0 ? (rd[c] - .5) * 4 : 0))); } return v; });
        I.ground(h, A.a); int N = r.choice(7, 7, 9); double tw = r.choice(-1, 1) * r.uniform(.28, .5); double[] Ho = r.uniform(100, 116, N); int kt = r.integers(2, N - 2); Ho[kt] = r.uniform(124, 130); Ho[0] = r.uniform(100, 110); Ho[N - 1] = r.uniform(100, 110); double R0 = r.uniform(33, 36); Bud B = new Bud(N, tw, R0, Ho, r.uniform(3, 13, N), seed + 60);
        for (int i = 66; i < 195; i++) for (int j = 66; j < 195; j++) { double x = j - n / 2. + .5, z = i - n / 2. + .5; int c = i * n + j; if (hypot(x, z) > 72) continue;
            for (int k = S - 4; k <= S + 133; k++) {
                double y = k - S + .5; B.ask(x, y, z); int was = I.get(c, k), m = was; double in = B.rc - B.th * .5; if (B.petal(y)) m = A.a.id; if (m == 0 && B.at >= B.hw - .8 && Math.abs(B.q - B.rc + 1.2) < B.th * .16 && B.s < .93 && y > F + 2) m = A.glow.id;
                if (i >= 70 && i < 191 && j >= 70 && j < 191 && k >= S + 34 && k < S + 126 && B.q < in && y < B.H * .86) m = 0; if (m == 0 && B.q < in + 5 && y < F + 52) { if (B.q >= in - .2 && B.at >= B.hw - .5 && y > F + 2) m = A.glow.id; else if (y > F - 4 && B.q >= in - .8 - (B.at > B.hw - 1.2 ? 4.5 * sm(.5, .7, B.s) : 0)) m = A.a.id; }
                if (m != was) I.set(c, k, Mat.of(m)); } }
        // vertical ribs of three dark rocks, no bands
        double[] ra = I.field((x, z, c) -> { double ph = Math.atan2(x, -z); return fbm(Math.sin(ph) * 9, Math.cos(ph) * 9, seed + 9, 3); }); I.paint((c, y, m) -> m != A.a.id ? null : ra[c] > .28 ? A.c : ra[c] > -.05 ? A.b : null); I.clean();
        // broken teeth at the foot of the rock, thickest to windward, open toward the stair. None stand further out: the sea around it belongs to its guardian, deep and open
        double wind = r.uniform(-.9, .9) + Math.PI; int nt = r.integers(46, 60); Mat[] rk = {A.a, A.b, A.c};
        for (int i = 0; i < nt; i++) {
            double a = (i + r.uniform(-.4, .4)) / nt * TAU, da = Math.abs(mod(a + Math.PI, TAU) - Math.PI), lw = Math.cos(a - wind) * .5 + .5; if (da < .30 || r.random() < .30 * (1 - lw) + (Math.sin(a * 3 + seed) > .4 ? .10 : 0)) continue;
            double rad = 79 + 3 * Math.sin(a * 2 + seed) + r.uniform(-3, 3), H = (10 + 34 * Math.pow(lw, 1.3)) * r.uniform(.4, 1.15), w = r.uniform(3, 5.2) * (.7 + .5 * lw), x = Math.sin(a) * rad, z = -Math.cos(a) * rad, tx = Math.sin(a + r.uniform(-.06, .06)) * (rad - H * .45), tz = -Math.cos(a) * (rad - H * .45);
            I.tube(new double[][]{{x * 1.02, -34, z * 1.02}, {x, -3, z}, {x * .6 + tx * .4, H * .55, z * .6 + tz * .4}, {tx, H, tz}}, new double[]{w * 1.4, w * 1.1, w * .75, .8}, rk[r.integers(0, 3)]);
        }
        double[] n1 = I.noise(9, seed + 12, 3); I.skin(I.lay(I.lay(I.ids(A.b), A.c, (x, z, c) -> n1[c] > .15), GRAVEL, (x, z, c) -> n1[c] < -.45), I.skinned(PRISMARINE_DARK).under(A.a).depth(1).where((x, z, c) -> R[c] > 40 ? 1 : 0).beach(A.b).beachH(2).bed(GRAVEL).slope(1.6));
        I.built(() -> stair(I, A)); I.built(() -> gate(I, A)); I.built(() -> hall(I, A, B));
        // secret: a drowned postern, a flooded stair from the lee shore up to a vault beneath the dais (never into the hall)
        double a = Math.PI + r.choice(-1, 1) * r.uniform(.5, 1.1); double[][] q = {{66, -7}, {48, -5}, {32, 4}, {18, 15}, {6, 19}}, px = new double[5][]; for (int i = 0; i < 5; i++) px[i] = new double[]{Math.sin(a) * q[i][0], q[i][1], -Math.cos(a) * q[i][0]};
        I.built(() -> { I.tube(px, new double[]{3.4, 2.6, 2.6, 2.6, 5.5}, null); I.sdf((x, y, z) -> Math.max(hypot(x - px[4][0], z - px[4][2]) - 4.5, Math.abs(y - 14.5) - .6), A.glow, -12, 12, 13, 16, -12, 12); }); I.chest(px[4][0] + 3, 15, px[4][2], "secret"); I.secret(px[4][0], 15, px[4][2]);
        I.flood(); I.label(0, -112, "The guardian's sea", 0); I.label(0, -88, "Quay", 2); I.label(0, -62, "Monumental stair, three flights", 22); I.label(0, -41, "Sealed gate", 60); I.label(0, 0, "End portal hall", 120); I.label(px[0][0], px[0][2], "Secret: drowned postern", 0);
        I.hook("gate", .5, FLOOR + 1, GATE_Z + .5, 9); I.hook("hall", .5, FLOOR + 1, .5, 30); I.hook("portal", .5, FLOOR + 7, .5, 2); I.hook("quay", .5, 2, -87.5, 8); I.landing(.5, -87.5, 10); I.protect(-66, -34, -96, 66, 137, 66);
        I.mustWalk("quay to the gate", .5, -87.5, .5, FLOOR + 1, -46.5, 4); I.mustSail("over the open sea to the quay", .5, -98, 8);
        int k = seed > 1 ? r.integers(0, 4) : 0; I.turn(k); I.hook("turn", 0, 0, 0, k); light(I); frames(I, k); return I;
    }
    /** The blocks of the doors with their locks, in the unturned drawing: across from the middle, up from the floor, along the way in. The game clears them when the guardian is dead. */
    public static boolean door(double x, double up, double z) { return z > GATE_Z - 3 && z < GATE_Z + 3 && up > 0 && up < 36 && arch(x, up, 0) < 0; }
    /** Light that is light: the seams glow green, violet or pale. */
    private static void light(NetherKit I) { for (int c = 0; c < I.n2; c++) for (int y = 1; y < I.ny; y++) { int m = I.get(c, y); if (m == PORTAL.id) I.block(c, y, "minecraft:verdant_froglight", PORTAL); else if (m == AMETHYST.id) I.block(c, y, "minecraft:pearlescent_froglight", AMETHYST); } }
    /** Twelve empty frames that look at the middle, the way the game wants a working portal, over a dark well. */
    private static void frames(NetherKit I, int k) {
        String[] face = {"south", "west", "north", "east"}; int y = FLOOR + 7; // side 0 = north of the middle
        for (int s = 0; s < 4; s++) for (int b = -1; b < 2; b++) I.block(s == 1 ? 2.5 + mx(k) : s == 3 ? -1.5 + mx(k) : b + .5 + mx(k), y, s == 0 ? -1.5 + mz(k) : s == 2 ? 2.5 + mz(k) : b + .5 + mz(k), "minecraft:end_portal_frame[eye=false,facing=" + face[s] + "]", VERDIGRIS);
        I.built(() -> { for (int a = -1; a < 2; a++) for (int b = -1; b < 2; b++) { I.block(a + .5 + mx(k), y - 1, b + .5 + mz(k), "minecraft:crying_obsidian", OBSIDIAN); I.set(I.cell(a + .5 + mx(k), b + .5 + mz(k)), y + SEA, AIR); } });
    }
    /** The grid is even, so its middle cell moves by one when the island is turned. */
    private static double mx(int k) { return k == 2 || k == 3 ? -1 : 0; }
    private static double mz(int k) { return k == 1 || k == 2 ? -1 : 0; }

    private static final double[] SU = {43, 55, 58, 69, 72, 84}, SY = {FLOOR, 21, 21, 11, 11, 2};
    private static int wide(int u) { return (int) Math.rint(interp(u, new double[]{41, 84}, new double[]{8, 13})); }
    private static void stair(NetherKit I, P A) {
        Mat mas = BRICK_DEEP, dk = BRICK_BLACK;
        for (int u = 38; u < 92; u++) {
            int y = (int) Math.rint(interp(u, SU, SY)), w = wide(u); boolean land = u >= 84 || u >= 69 && u <= 72 || u >= 55 && u <= 58 || u <= 43;
            I.box(-w - 3, y + 1, -u, w + 3, y + 34, -u, AIR); I.box(-w - 3, -16, -u, w + 3, y - 1, -u, mas); I.box(-w, y, -u, w, y, -u, land ? BRICK : u % 2 != 0 ? ANDESITE : BRICK); I.box(-1, y, -u, 1, y, -u, A.trim);
            for (int s = -1; s < 2; s += 2) { I.box(s * (w + 1), y - 2, -u, s * (w + 3), y + (u < 84 ? 3 : 1), -u, dk); I.box(s * (w + 1), y + (u < 84 ? 4 : 2), -u, s * (w + 3), y + (u < 84 ? 4 : 2), -u, mas); }
        }
        // pylons grow with the climb
        int[] us = {84, 68, 52}, hs = {17, 22, 28};
        for (int i = 0; i < 3; i++) { int u = us[i], w = wide(u) + 5, y = I.at(0, -u), hp = hs[i]; for (int s = -1; s < 2; s += 2) {
            for (int q = -12; q <= hp; q++) { int g = 4 - (int) (2.2 * Math.max(q, 0) / hp); I.box(s * w - g + 1, y + q, -u - g + 1, s * w + g - 1, y + q, -u + g - 1, q % 7 != 0 ? dk : mas); }
            I.box(s * w - 2, y + hp + 1, -u - 2, s * w + 2, y + hp + 1, -u + 2, A.trim); I.box(s * w - 1, y + hp + 2, -u - 1, s * w + 1, y + hp + 4, -u + 1, A.glow); I.box(s * w, y + 4, -u - 3, s * w, y + hp - 4, -u - 3, A.glow); } }
        // quay steps running into the sea
        for (int i = 0; i < 4; i++) I.box(-19 + i, 1 - i, -92 - i * 2, 19 - i, 1 - i, -84, mas); I.box(-19, 1, -93, 19, 1, -84, mas); I.box(-20, 2, -93, -18, 3, -91, dk); I.box(18, 2, -93, 20, 3, -91, dk); I.box(-19, 4, -92, -19, 5, -92, A.glow); I.box(19, 4, -92, 19, 5, -92, A.glow);
    }
    private static void gate(NetherKit I, P A) {
        final int gz = GATE_Z, gh = 36, F = FLOOR; Mat dk = BRICK_BLACK;
        I.sdf((x, y, z) -> { double v = y - F; return Math.max(Math.max(Math.abs(x) - 15 + .16 * v, v - gh - 4 + .25 * Math.abs(x)), Math.abs(z - gz - 2) - 5.); }, BRICK_DEEP, -18, 18, F - 3, F + gh + 6, gz - 4, gz + 10);
        I.sdf((x, y, z) -> Math.max(arch(x, y - F, -1.6), -arch(x, y - F, 0)), A.trim, -12, 12, F + 1, F + gh, gz - 3, gz - 1); I.sdf((x, y, z) -> arch(x, y - F, 0), null, -10, 10, F + 1, F + gh, gz - 3, gz - .5); I.sdf((x, y, z) -> arch(x, y - F, 0), dk, -10, 10, F + 1, F + gh, gz, gz + 2);
        I.box(0, F + 1, gz - 1, 0, F + 29, gz + 1, A.glow); for (int y = 7; y < 22; y += 7) { I.box(-7, F + y, gz - 1, 7, F + y + 1, gz - 1, A.trim); I.box(-1, F + y - 1, gz - 2, 1, F + y + 2, gz - 2, y != 14 ? A.glow : A.trim); } // three locks across the leaves
        I.sdf((x, y, z) -> arch(x, y - F, 1.5), null, -10, 10, F + 1, F + gh, gz + 3, -22); // passage behind the doors
    }
    private static void hall(NetherKit I, P A, Bud B) {
        final int F = FLOOR, y0 = F + SEA, N = B.N; Mat mas = BRICK_DEEP, dk = BRICK_BLACK;
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c], fr = hypot(x, z); if (fr >= 31) continue; double sec = Math.floor(mod(Math.atan2(x, -z), TAU) / TAU * N * 2); I.set(c, y0, Math.abs(fr - 22) < 1.1 ? A.glow : Math.abs(fr - 26) < .8 || Math.abs(fr - 13.5) < .7 ? A.trim : (Math.floor(fr / 3) + sec) % 2 == 0 ? mas : dk); I.set(c, y0 - 1, mas); }
        for (int i = 0; i < N; i++) {
            double a = (i + .5) * TAU / N, x = Math.sin(a) * 25, z = -Math.cos(a) * 25; if (Math.cos(a) > .93) continue;
            I.tube(new double[][]{{x, F, z}, {x, F + 22, z}, {x * .80, F + 36, z * .80}, {Math.sin(a + B.tw * .4) * 8, F + 46, -Math.cos(a + B.tw * .4) * 8}}, new double[]{2.9, 2.0, 1.7, 1.5}, mas); I.cyl(x, F + 1, F + 3, z, 4, dk); I.cyl(x, F + 19, F + 20, z, 3.2, A.trim); I.put(Math.sin(a) * 21, F + 1, -Math.cos(a) * 21, A.glow);
        }
        I.sdf((x, y, z) -> Math.max(Math.abs(hypot(x, z) - 8.5) - 1.6, Math.abs(y - F - 46) - 1.6), A.trim, -12, 12, F + 43, F + 49, -12, 12); I.sdf((x, y, z) -> Math.max(Math.abs(hypot(x, z) - 6.5) - .6, Math.abs(y - F - 45) - 1), A.glow, -9, 9, F + 42, F + 48, -9, 9);
        // rock lid with a glowing lens: no way in from above
        I.sdf((x, y, z) -> { if (Math.abs(y - F - 50.5) >= 1.6) return 1; B.ask(x, y, z); return B.q < B.rc - B.th * .5 + 3 ? -1 : 1; }, A.a, -50, 50, F + 48, F + 53, -50, 50, false); I.sdf((x, y, z) -> hypot(x, z) - 5.5, A.glow, -7, 7, F + 48, F + 48, -7, 7);
        for (int i = 0; i < 5; i++) { double w = 16.5 - i * 2.6; I.sdf((x, y, z) -> Math.max(Math.max(Math.abs(x), Math.abs(z)), (Math.abs(x) + Math.abs(z)) * .72) - w, i % 2 != 0 ? mas : BRICK, -18, 18, F + 1 + i, F + 1 + i, -18, 18); }
        int yp = F + 6; I.box(-3, yp - 1, -3, 3, yp - 1, 3, mas); I.box(-2, yp, -2, 2, yp, 2, END_STONE); I.box(-1, yp, -1, 1, yp, 1, PORTAL); for (int a = -2; a < 3; a += 4) for (int b = -1; b < 2; b++) { I.put(a, yp + 1, b, VERDIGRIS); I.put(b, yp + 1, a, VERDIGRIS); }
        for (int sx = -1; sx < 2; sx += 2) for (int sz = -1; sz < 2; sz += 2) { // four great horns lean over the portal and hold a ring of light above it, so it rules the hall
            I.tube(new double[][]{{sx * 9.5, F + 2, sz * 9.5}, {sx * 11.5, F + 13, sz * 11.5}, {sx * 9.5, F + 23, sz * 9.5}, {sx * 5, F + 30, sz * 5}}, new double[]{2.7, 2.1, 1.4, .6}, A.trim); I.ball(sx * 4.6 + .5, F + 30.5, sz * 4.6 + .5, 1.3, A.glow); I.ball(sx * 9.5, F + 6, sz * 9.5, 3.1, BRICK_BLACK, 2.2); }
        I.sdf((x, y, z) -> Math.hypot(hypot(x - .5, z - .5) - 6.6, y - F - 25) - 1.25, BRICK_DEEP, -10, 11, F + 22, F + 28, -10, 11); I.sdf((x, y, z) -> Math.hypot(hypot(x - .5, z - .5) - 6.1, y - F - 24.4) - .9, A.glow, -10, 11, F + 22, F + 28, -10, 11);
        for (int a = -10; a < 11; a += 20) for (int b = -10; b < 11; b += 20) { I.box(a, F + 4, b * .2, a, F + 5, b * .2, A.glow); I.box(b * .2, F + 4, a, b * .2, F + 5, a, A.glow); }
    }
}
