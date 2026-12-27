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
    record Loop(int ticks, Key[] keys) {}
    private static final Map<String, Loop> LOOPS = new HashMap<>();
    private static void move(String names, String keys) {
        List<Key> out = new ArrayList<>(); out.add(new Key(0, new float[N])); out.addAll(keys(keys));
        out.add(new Key(1, new float[N])); for (String n : names.split(" ")) MOVES.put(n, out.toArray(Key[]::new));
    }
    private static List<Key> keys(String keys) {
        List<Key> out = new ArrayList<>(); for (String k : keys.split(";")) { String[] w = k.trim().split("\\s+"); float[] v = new float[N]; for (int i = 1; i < w.length; i++) v[PARTS.indexOf(w[i].charAt(0)) * AXES.length() + AXES.indexOf(w[i].charAt(1))] = Float.parseFloat(w[i].substring(2)); out.add(new Key(Float.parseFloat(w[0]), v)); }
        return out;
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
        // ship's work: whole postures from arms that hang straight down, both hands free, round and round
        loop("wheel", 90, "0 Wx-66 Wy8 Wz6 Fx-22 Ox-66 Oy8 Oz6 Gx-22 Bx6 Hx4 Lx-3 Mx6 Kx5; .25 Wx-94 Wy12 Wz10 Fx-10 Ox-42 Oy6 Oz10 Gx-34 Bx6 By6 Bz3 Hx4 Hy-5 Lx-3 Mx6 Kx5; .5 Wx-66 Wy8 Wz6 Fx-22 Ox-66 Oy8 Oz6 Gx-22 Bx6 Hx4 Lx-3 Mx6 Kx5; .75 Wx-42 Wy6 Wz10 Fx-34 Ox-94 Oy12 Oz10 Gx-10 Bx6 By-6 Bz-3 Hx4 Hy5 Lx-3 Mx6 Kx5");
        loop("haul", 44, "0 Wx-98 Wy14 Fx-20 Ox-112 Oy16 Gx-10 Bx16 Hx-8 Lx-26 Mx50 Kx16 Rf2 Ru-1; .42 Wx-44 Wy12 Fx-74 Ox-60 Oy14 Gx-64 Bx-20 Hx10 Lx-36 Mx58 Kx26 Rf-2 Ru-2.2; .55 Wx-44 Wy12 Fx-74 Ox-60 Oy14 Gx-64 Bx-18 Hx10 Lx-36 Mx58 Kx26 Rf-2 Ru-2.2; .78 Wx-106 Wy14 Fx-16 Ox-60 Oy14 Gx-62 Bx4 Hx0 Lx-30 Mx52 Kx20 Ru-1.4");
        loop("mend", 24, "0 Wx-120 Wz8 Fx-36 Ox-48 Oy10 Gx-34 Bx24 Hx-4 Lx-58 Mx52 Kx64 Ru-3.6; .35 Wx-138 Wz8 Fx-44 Ox-48 Oy10 Gx-34 Bx20 Hx-2 Lx-58 Mx52 Kx64 Ru-3.6; .5 Wx-46 Wy12 Fx-14 Ox-48 Oy10 Gx-34 Bx32 Hx-8 Lx-58 Mx52 Kx64 Ru-3.6; .62 Wx-56 Wy12 Fx-20 Ox-48 Oy10 Gx-34 Bx30 Hx-8 Lx-58 Mx52 Kx64 Ru-3.6");
        loop("lookout", 160, "0 Ox-116 Oy34 Oz4 Gx-78 Bx4 Hx-4 Hy-30 By-12 Lx-4 Mx10 Kx4; .08 Ox-116 Oy34 Oz4 Gx-78 Bx4 Hx-4 Hy-30 By-12 Lx-4 Mx10 Kx4; .5 Ox-116 Oy34 Oz4 Gx-78 Bx4 Hx-4 Hy30 By12 Lx-4 Mx10 Kx4; .58 Ox-116 Oy34 Oz4 Gx-78 Bx4 Hx-4 Hy30 By12 Lx-4 Mx10 Kx4");
        loop("fire", 28, "0 Ox-30 Gx-40 Wx-20 Wz10 Bx8 Lx-10 Mx14 Kx10; .3 Wx-74 Wy6 Fx-8 Ox-100 Oy20 Oz8 Gx-100 Bx16 Hx6 Lx-22 Mx20 Kx20 Ru-.8 Rf1; .5 Wx-74 Wy6 Fx-8 Ox-100 Oy20 Oz8 Gx-100 Bx16 Hx6 Lx-22 Mx20 Kx20 Ru-.8 Rf1; .62 Wx-34 Wz16 Fx-40 Ox-110 Oy22 Oz8 Gx-110 Bx-10 Hx10 Lx-6 Mx16 Kx14 Rf-1.6; .82 Wx-24 Wz12 Fx-30 Ox-60 Oy10 Gx-50 Bx0 Lx-6 Mx14 Kx10 Rf-.6");
        // at home: how they stand, sleep, and do the work of a trade
        loop("stand", 100, "0 Wx-3 Wz5 Fx-9 Ox-3 Oz5 Gx-9");
        loop("sleep", 100, "0 Wz4 Oz4");
        loop("hammer", 26, "0 Wx-96 Wz6 Fx-40 Ox-46 Oy14 Gx-38 Bx8 Hx10; .35 Wx-128 Wz6 Fx-50 Ox-46 Oy14 Gx-38 Bx2 Hx8; .5 Wx-44 Wy10 Fx-30 Ox-46 Oy14 Gx-38 Bx14 Hx14; .64 Wx-54 Wy10 Fx-34 Ox-46 Oy14 Gx-38 Bx12 Hx13");
        loop("study", 120, "0 Wx-44 Wy16 Fx-58 Ox-48 Oy16 Gx-54 Bx4 Hx22 Hy-6; .4 Wx-46 Wy16 Fx-60 Ox-48 Oy16 Gx-54 Bx4 Hx24 Hy6; .5 Wx-58 Wy26 Fx-50 Ox-48 Oy16 Gx-54 Bx5 Hx22 Hy2; .6 Wx-44 Wy16 Fx-58 Ox-48 Oy16 Gx-54 Bx4 Hx22 Hy-6");
        loop("tend", 48, "0 Wx-52 Wy6 Fx-30 Ox-44 Oy8 Gx-34 Bx12 Hx12; .3 Wx-66 Wy18 Fx-22 Ox-40 Oy4 Gx-44 Bx15 By5 Hx12; .6 Wx-46 Wy4 Fx-40 Ox-64 Oy18 Gx-20 Bx15 By-5 Hx12");
        move("hurt", ".3 Bx-14 Hx-10 Wx16 Ox18 Rf-1");
    }
    private static void loop(String name, int ticks, String keys) { List<Key> out = keys(keys); out.add(new Key(1, out.get(0).v)); LOOPS.put(name, new Loop(ticks, out.toArray(Key[]::new))); }
    static boolean work(String move) { return LOOPS.containsKey(move); }
    static int period(String work) { return LOOPS.get(work).ticks; }
    /** A posture of work at a share of its round, 0 to 1, weighed. */
    static void work(String name, float t, float weight, float[] to) { blend(LOOPS.get(name).keys, t, weight, to); }
    static boolean knows(String move) { return MOVES.containsKey(move) || work(move); }
    /** Adds a movement at a share of its time, 0 to 1. */
    static void add(String move, float t, float[] to) {
        Key[] k = MOVES.get(move); if (k != null && t >= 0 && t < 1) blend(k, t, 1, to);
    }
    private static void blend(Key[] k, float t, float weight, float[] to) {
        int i = 1; while (i < k.length - 1 && k[i].t < t) i++; Key a = k[i - 1], b = k[i]; float s = Math.clamp((t - a.t) / Math.max(1e-4f, b.t - a.t), 0, 1); s = s * s * (3 - 2 * s); for (int j = 0; j < N; j++) to[j] += (a.v[j] + (b.v[j] - a.v[j]) * s) * weight;
    }
}
