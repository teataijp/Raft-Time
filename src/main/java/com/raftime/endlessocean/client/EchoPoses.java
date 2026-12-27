package com.raftime.endlessocean.client;

import java.util.*;

/**
 * How our Echoes move. They stand as they were drawn, weapon in hand. A movement turns whole limbs from there, in the frame of whatever
 * they hang on, so that a weapon keeps its place in the hand. Movements are written for the hand that holds it and mirrored for the other.
 *
 * A line is a list of moments: share of the time, then turns in degrees. W and F are the arm and forearm with the weapon, O and G the other
 * ones, B the body, H the head, L both thighs, K both shins, M the thigh on the weapon's side, R the whole figure; x bends (minus lifts an arm
 * forward), y turns (plus: toward the weapon's side), z spreads; u lifts and f pushes forward, in sixteenths of a block;
 * p of the weapon arm is how far the weapon is brought to point ahead, 0 to 1, wherever it was drawn to point.
 */
final class EchoPoses {
    private EchoPoses() {}
    static final String PARTS = "WFOGBHLKMR", AXES = "xyzufp"; static final int N = PARTS.length() * AXES.length();
    private record Key(float t, float[] v) {}
    private static final Map<String, Key[]> MOVES = new HashMap<>();
    private static void move(String names, String keys) {
        List<Key> out = new ArrayList<>(); out.add(new Key(0, new float[N]));
        for (String k : keys.split(";")) { String[] w = k.trim().split("\\s+"); float[] v = new float[N]; for (int i = 1; i < w.length; i++) v[PARTS.indexOf(w[i].charAt(0)) * AXES.length() + AXES.indexOf(w[i].charAt(1))] = Float.parseFloat(w[i].substring(2)); out.add(new Key(Float.parseFloat(w[0]), v)); }
        out.add(new Key(1, new float[N])); for (String n : names.split(" ")) MOVES.put(n, out.toArray(Key[]::new));
    }
    static {
        move("swing", ".3 Wx-75 Wy35 Fx-25 By28 Hy-20 Mx14; .48 Wx-10 Wy-50 Wp.7 By-34 Bx10 Hy20 Rf1 Mx-20 Kx12; .7 Wx-8 Wy-40 Wp.4 By-22 Bx6 Hy12 Mx-12 Kx8");
        move("slam", ".38 Wx-140 Ox-120 Fx-20 Bx-14 Hx10 Ru1 Lx6; .55 Wx15 Wp1 Ox-30 Bx30 Hx-16 Ru-1.5 Lx-16 Kx30; .75 Wx15 Wp1 Ox-28 Bx26 Hx-14 Ru-1.2 Lx-14 Kx26");
        move("thrust pole", ".32 By30 Hy-24 Wp1 Wf-4 Mx14; .48 By-26 Hy20 Wp1 Wf7 Bx10 Rf2 Mx-26 Kx14; .66 By-18 Hy14 Wp.9 Wf4 Bx7 Rf1 Mx-18 Kx10");
        move("punch", ".28 By24 Hy-18 Wx12 Fx-50; .45 By-30 Hy22 Wx-78 Fx10 Wf3 Bx8 Mx-18 Kx10; .6 By-12 Ox-60 Fx-30");
        move("aim brace", ".2 Wp1 Ox-50 Oy-30 Gx-20 By22 Hy-18 Bx4 Mx12 Lx-6 Kx10; .62 Wp1 Ox-50 Oy-30 Gx-20 By22 Hy-18 Bx4 Mx12 Lx-6 Kx10; .68 Wp1 Wx-14 Ox-58 Oy-30 Gx-20 Wf-3 By24 Hy-18 Bx-8 Rf-1.2 Mx16 Lx-6 Kx12; .84 Wp1 Ox-50 Oy-30 Gx-20 By20 Hy-16 Bx2 Mx10");
        move("draw", ".45 Wx-40 Ox-55 Oy30 Gx-60 By22 Hy-18; .68 Wx-42 Ox-55 Oy48 Gx-85 By26 Hy-20; .74 Wx-38 Ox-40 Oy70 Gx-20 By16 Hy-14");
        move("throw", ".36 Wx-150 Wy20 Fx-40 By30 Hy-20 Bx-10; .52 Wx-40 Wy-20 By-28 Hy18 Bx16 Rf1 Mx-16; .7 Wx-14 By-16 Bx10");
        move("rally raise signal rise", ".25 Wx-120 Wz8 Hx-12 Bx-6; .7 Wx-130 Wz8 Hx-14 Bx-7");
        move("leap", ".18 Lx-24 Kx44 Ru-2.4 Bx18 Wx20 Ox20; .42 Lx-42 Kx50 Ru3 Bx14 Wx-60 Ox-30; .72 Lx-20 Kx24 Ru1 Bx22 Wx-90; .85 Lx-26 Kx46 Ru-2.4 Bx24 Wx-20");
        move("glide", ".2 Bx20 Lx24 Kx10 Wx30 Ox30 Oz20 Ru1; .8 Bx22 Lx26 Kx12 Wx30 Ox30 Oz20 Ru1");
        move("read play", ".2 Ox-52 Oy-18 Gx-46 Hx16 Wx-22 Fx-24; .5 Ox-54 Oy-14 Gx-52 Hx18 Hy6 Wx-26 Fx-30; .8 Ox-52 Oy-18 Gx-46 Hx16 Wx-22 Fx-24");
        move("sing", ".25 Ox-70 Oy20 Oz24 Hx-10 Bx-6; .6 Ox-86 Oy30 Oz34 Hx-16 Bx-8 Wx-20; .85 Ox-60 Oy20 Oz20 Hx-8");
        move("charge", ".2 Bx26 Hx-18 Wp.8 Ox-20 Mx-30 Kx20 Rf1; .8 Bx28 Hx-20 Wp.8 Ox-20 Mx-34 Kx22 Rf1");
        move("grab lure", ".35 Ox-80 Oy-10 Bx10 Rf1 Hx4; .55 Ox-84 Gx-20 Bx12; .75 Ox-30 Gx-70 Bx-10 Rf-1");
        move("plant", ".35 Wx-70 Fx-20 Bx-6 Ru.6; .55 Wx-16 Bx22 Lx-30 Kx54 Ru-3 Hx-12; .8 Wx-16 Bx20 Lx-28 Kx50 Ru-2.8 Hx-10");
        move("spin", ".15 Wx-46 Wz20 Ox-30 Oz24 Ry30; .8 Wx-50 Wz24 Ox-34 Oz28 Ry-690; .999 Ry-720");
        move("guard", ".15 Wx-48 Wy-30 Fx-30 Ox-40 Oy-20 Bx8 Lx-14 Kx26 Ru-1.2; .85 Wx-48 Wy-30 Fx-30 Ox-40 Oy-20 Bx8 Lx-14 Kx26 Ru-1.2");
        move("drum", ".12 Wx-60; .25 Wx-16 Ox-60 Bx4; .37 Wx-60 Ox-16; .5 Wx-16 Ox-60 Bx4; .62 Wx-60 Ox-16; .75 Wx-16 Ox-60 Bx4; .87 Wx-50 Ox-16");
        // ship's work
        move("fire", ".25 Ox-70 Oy-10 Bx10 Rf1 Hx-4; .5 Ox-20 Bx-8 Rf-1.4 Hx-8; .7 Ox-10 Bx-4");
        move("mend", ".15 Bx24 Lx-34 Kx62 Ru-3.4 Hx-6 Ox-110 Gx-20; .38 Bx30 Lx-34 Kx62 Ru-3.4 Ox-40; .55 Bx24 Lx-34 Kx62 Ru-3.4 Ox-110 Gx-20; .78 Bx30 Lx-34 Kx62 Ru-3.4 Ox-40");
        move("lookout", ".12 Ox-118 Oy-34 Gx-84 Bx6 Hx-6 Hy10; .5 Ox-118 Oy-34 Gx-84 Bx6 Hx-6 Hy-24; .88 Ox-118 Oy-34 Gx-84 Bx6 Hx-6 Hy20");
        move("haul", ".12 Ox-130 Wx-60 Bx-4; .3 Ox-50 Gx-60 Wx-20 Bx10 Kx14 Lx-8; .42 Ox-130 Wx-60 Bx-4; .6 Ox-50 Gx-60 Wx-20 Bx10 Kx14 Lx-8; .72 Ox-130 Wx-60 Bx-4; .9 Ox-50 Gx-60 Wx-20 Bx10 Kx14 Lx-8");
        move("wheel", ".2 Ox-62 Oy-14 Bx4; .5 Ox-70 Oy-30 Bx4 By-6; .8 Ox-62 Oy-14 Bx4");
        move("hurt", ".3 Bx-14 Hx-10 Wx16 Ox18 Rf-1");
    }
    static boolean knows(String move) { return MOVES.containsKey(move); }
    /** Adds a movement at a share of its time, 0 to 1. */
    static void add(String move, float t, float[] to) {
        Key[] k = MOVES.get(move); if (k == null || t < 0 || t >= 1) return; int i = 1; while (i < k.length - 1 && k[i].t < t) i++; Key a = k[i - 1], b = k[i]; float s = Math.clamp((t - a.t) / Math.max(1e-4f, b.t - a.t), 0, 1); s = s * s * (3 - 2 * s); for (int j = 0; j < N; j++) to[j] += a.v[j] + (b.v[j] - a.v[j]) * s;
    }
}
