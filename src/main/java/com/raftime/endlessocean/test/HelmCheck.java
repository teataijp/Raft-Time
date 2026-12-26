package com.raftime.endlessocean.test;

import com.raftime.endlessocean.client.HelmRig;
import com.raftime.endlessocean.client.HelmRig.*;

import java.util.*;

/** Tries the helm's camera by numbers on ships from a raft to a grand ship. Needs no game: `javac client/HelmRig.java test/HelmCheck.java`, then run main. The ship test runs it too. */
public final class HelmCheck {
    private HelmCheck() {}
    private static int checks, failed; private static StringBuilder log;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; log.append("[XTEST] ").append(ok ? "ok   " : "FAIL ").append(n).append(": ").append(d).append('\n'); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }

    /** Open sea with waves of a height, and boxes of rock as x0 y0 z0 x1 y1 z1. */
    static final class Place implements World {
        final double high; final int[][] rock; double now; Place(double high, int[]... rock) { this.high = high; this.rock = rock; }
        public boolean solid(int x, int y, int z) { for (int[] r : rock) if (x >= r[0] && x < r[3] && y >= r[1] && y < r[4] && z >= r[2] && z < r[5]) return true; return false; }
        public double sea(double x, double z, double in) { return 62.9 + high / 2 * Math.sin((x * 0.6 + z * 0.8) * 2 * Math.PI / 70 - (now + in) * 0.95); }
        public double waves() { return high; }
        public double rest() { return 62.9; }
        public double crest() { return 62.9 + high / 2; }
    }

    /** Length, beam, height of the deck, masts as z and size, open or not. */
    static Shape ship(int len, int beam, int deck, int[][] masts, double open) {
        double[][] top = {{4.72, 2.07, 2.35, 1.0}, {8.7, 2.3, 3.5, 1.5}, {13.7, 2.8, 5.6, 1.6}, {19.7, 3.2, 8.4, 1.8}}; double z0 = -(len / 2); Shape s = new Shape(z0, z0 + len);
        for (int z = 0; z < len; z++) { double u = (z + .5) / len, h = Math.round((u < .6 ? 1 : Math.sqrt(Math.max(0, 1 - Math.pow((u - .6) / .44, 2)))) * beam / 2.0 - .5) + .5; s.box(-h, 0, z0 + z, h, Math.max(1, deck), z0 + z + 1); }
        double[] ends = new double[masts.length * 12];
        for (int i = 0; i < masts.length; i++) { double[] q = top[masts[i][1]]; double z = masts[i][0], y = Math.max(1, deck); s.box(-.3, y, z - .3, .3, y + new int[]{5, 9, 14, 20}[masts[i][1]], z + .3); double foot = y + q[0] - (q[0] - q[3]) * open, head = y + q[0], w = q[1] + (q[2] - q[1]) * open; double[] e = {-q[1], head, z, q[1], head, z, -w, foot, z, w, foot, z}; System.arraycopy(e, 0, ends, i * 12, 12); }
        s.deck = Math.max(1, deck); return s.finish(ends);
    }
    private static final Object[][] SHIPS = {{"raft of 3", 3, 3, 0, new int[][]{}}, {"raft of 5", 5, 5, 0, new int[][]{{1, 0}}}, {"small ship of 9", 9, 5, 1, new int[][]{{1, 0}}}, {"sloop of 15", 15, 7, 3, new int[][]{{3, 1}}}, {"broad barge of 14", 14, 15, 2, new int[][]{{0, 1}}}, {"brig of 27", 27, 11, 5, new int[][]{{6, 2}, {-5, 2}}}, {"longship of 40", 40, 5, 2, new int[][]{{0, 2}}}, {"grand ship of 48", 48, 17, 8, new int[][]{{-16, 3}, {-4, 3}, {10, 3}}}, {"grand ship of 60", 60, 19, 9, new int[][]{{-20, 3}, {-2, 3}, {16, 3}}}, {"tower raft", 5, 5, 0, new int[][]{{0, 3}}}};

    static HelmRig rig(Shape s, World w) { HelmRig r = new HelmRig(); r.shape = s; r.world = w; r.coreY = 62; r.helmY = s.deck + 1.6; r.helmZ = s.z0 + 1.5; return r; }
    private static void run(HelmRig r, double seconds) { for (int i = 0; i < seconds * 60; i++) r.step(1 / 60.0); }
    /** Screen box of a ship: left, right, bottom, top. */
    static double[] box(HelmRig r, double[] pts) { double[] b = {9, -9, 9, -9}; for (int i = 0; i < pts.length; i += 3) { double[] q = r.screen(pts[i], pts[i + 1], pts[i + 2]); if (q == null) return new double[]{-9, 9, -9, 9}; b[0] = Math.min(b[0], q[0]); b[1] = Math.max(b[1], q[0]); b[2] = Math.min(b[2], q[1]); b[3] = Math.max(b[3], q[1]); } return b; }
    static double[] corners(Object[] o, double open) { Shape s = ship((int) o[1], (int) o[2], (int) o[3], (int[][]) o[4], open); return s.outline(); }

    public static String all() {
        log = new StringBuilder(); checks = failed = 0; Place calm = new Place(.4);
        for (Object[] o : SHIPS) for (double open : new double[]{0, 1}) {
            Shape s = ship((int) o[1], (int) o[2], (int) o[3], (int[][]) o[4], open); String n = o[0] + (open > 0 ? ", sails set" : ", sails furled"); if (open > 0 && ((int[][]) o[4]).length == 0) continue; double worst = 1;
            for (double[] pic : new double[][]{{70, 16 / 9.0}, {90, 16 / 9.0}, {70, 4 / 3.0}, {60, 21 / 9.0}}) {
                HelmRig r = rig(s, calm); r.fov = pic[0]; r.aspect = pic[1]; run(r, 4); double[] b = box(r, s.outline()); boolean near = r.away() <= 7.1; worst = Math.min(worst, Math.min(.9 - Math.max(-b[0], b[1]), Math.min(.8 + b[2], .66 - b[3])));
                if (pic[0] == 70 && pic[1] > 1.5) { double sky = r.horizon(); check(n, sky > .22 && sky < .42 && (b[2] < -.55 || near) && b[2] > -.8 && (b[2] + b[3]) / 2 < sky - .2 && (b[3] - b[2] > .6 || near), "from " + f(50 - b[3] * 50) + "% to " + f(50 - b[2] * 50) + "% of the way down, " + f((b[1] - b[0]) * 50) + "% of the width, horizon at " + f(50 - sky * 50) + "%; " + f(r.away()) + " blocks away, " + f(r.y - 63) + " above the sea, looks down " + f(r.pitch) + " degrees"); }
            }
            check(n + " stays in the picture", worst > -.001, "margin " + f(worst));
            // all the way round, at every tilt
            HelmRig r = rig(s, calm); run(r, 1); double most = 0; boolean wet = false; for (int a = 0; a < 720; a++) { r.look(1, a < 360 ? .18 : -.2); r.step(1 / 60.0); double[] b = box(r, s.outline()); most = Math.max(most, Math.max(Math.max(-b[0], b[1]), Math.max(-b[2], b[3]))); wet |= r.y < 63.5; } check(n + " while looking round", most < 1.0 && !wet, "furthest point " + f(most) + (wet ? ", under water" : ""));
        }
        drive(); steady(); zoom(); cliffs(); storm(); changes();
        return log + "[XTEST] helm camera: " + checks + " checks, " + failed + " failed\n";
    }
    public static int failures() { return failed; }
    public static int count() { return checks; }

    /**
     * The ship as Sable draws her: the server sends a place each tick, the client looks one and a half ticks into the past, estimates the server's pace, and
     * draws a straight line between two of its own ticks. Counted is how far the ship moves on a screen of 1080 lines from one frame to the next.
     */
    private static void drive() {
        String[] how = {"straight on", "in a turn", "in a swell of 3", "in a storm of 9"}; double[] high = {.4, .4, 3, 9};
        for (Object[] o : new Object[][]{SHIPS[1], SHIPS[3], SHIPS[8]}) for (int k = 0; k < 4; k++) {
            StringBuilder all = new StringBuilder(); double worst = 0, jolts = 0;
            for (int stumble = 0; stumble < 2; stumble++) for (int fps : new int[]{60, 144, 0}) {
                Random q = new Random(7); Place w = new Place(high[k]); Shape s = ship((int) o[1], (int) o[2], (int) o[3], (int[][]) o[4], 1); HelmRig r = rig(s, w); double len = (int) o[1], soft = Math.exp(-len / 45);
                List<double[]> sent = new ArrayList<>(); double sv = 0, sx = 0, sz = 0, syaw = 0, server = 0, client = 0, now = 0, pointer = 0, pace = 1, gap = 50, x = 0, y = 0, z = 0; double[] was = null, is = null, at = null; double jump = 0, jolt = 0, lx = 0, ly = 0;
                for (int n = 0; now < 40; n++) {
                    double dt = fps > 0 ? 1.0 / fps : .004 + q.nextDouble() * .03; now += dt;
                    while (server <= now) { double ms = stumble == 0 ? 50 : 50 + q.nextDouble() * 70; gap = ms; server += ms / 1000; sv += 1; double turn = k == 1 && now > 20 ? .8 : 0; syaw += turn; sx -= Math.sin(Math.toRadians(syaw)) * .6; sz += Math.cos(Math.toRadians(syaw)) * .6; w.now = sv / 20; sent.add(new double[]{sv, sx, 62 + (w.sea(sx, sz, 0) - 62.9) * soft, sz, syaw + (high[k] > 1 ? 2 * Math.sin(sv / 40) : 0)}); if (sent.size() > 60) sent.remove(0); }
                    while (client <= now) { client += .05; pace += (50 / gap - pace) * .05; pointer = Math.max(sv - 1.5, Math.min(sv + 1.5, pointer + pace)); double want = pointer - 1.5; double[] a = sent.get(0), b = a; for (double[] e : sent) if (e[0] <= want) a = e; else { b = e; break; } if (b[0] <= a[0]) b = a; double f = b == a ? 0 : (want - a[0]) / (b[0] - a[0]); double[] p = new double[5]; for (int i = 0; i < 5; i++) p[i] = a[i] + (b[i] - a[i]) * Math.max(0, Math.min(1, f)); was = is == null ? p : is; is = p; }
                    double pt = 1 - (client - now) / .05; at = new double[5]; for (int i = 1; i < 5; i++) at[i] = was[i] + (is[i] - was[i]) * pt; r.coreX = at[1]; r.coreY = at[2]; r.coreZ = at[3]; r.shipYaw = at[4]; r.speed = 12; r.step(dt);
                    double[] c = r.screen(0, s.deck, (s.z0 + s.z1) / 2); if (c == null) { jump = 1e4; break; } double px = c[0] * 540 * r.aspect, py = c[1] * 540; if (now > 12) { double mx = px - x, my = py - y; jump = Math.max(jump, Math.hypot(mx, my)); if (z > 0) jolt = Math.max(jolt, Math.hypot(mx / dt - lx, my / dt - ly) / 60); lx = mx / dt; ly = my / dt; z = 1; } x = px; y = py;
                }
                all.append(stumble == 0 ? "" : "uneven ticks ").append(fps > 0 ? fps + " fps " : "uneven frames ").append(f(jump)).append(", "); worst = Math.max(worst, jump); jolts = Math.max(jolts, jolt);
            }
            check(o[0] + " at 12 blocks a second " + how[k], worst < (k < 2 ? .05 : 6) && jolts < (k < 2 ? .05 : 2.5), "pixels from frame to frame: " + all + "sharpest change of that speed " + f(jolts));
        }
    }
    /** Twelve blocks a second with the uneven steps of the network, and a turn. */
    private static void steady() {
        for (Object[] o : new Object[][]{SHIPS[1], SHIPS[5], SHIPS[8]}) {
            Shape s = ship((int) o[1], (int) o[2], (int) o[3], (int[][]) o[4], 1); HelmRig r = rig(s, new Place(.4)); r.speed = 12; Random q = new Random(4); double at = 0, jolt = 0, drift = 0, lag = 0, px = 0, pv = 0, rough = 0, tx = 0, tv = 0; double[] tick = new double[2000]; for (int i = 1; i < tick.length; i++) tick[i] = i * .6 + (q.nextDouble() - .5) * .06;
            for (int i = 0; i < 60 * 30; i++) {
                double t = i / 60.0 * 20; int k = (int) t; at = tick[k] + (tick[k + 1] - tick[k]) * (t - k); r.coreZ = at; r.step(1 / 60.0); double v = r.z - px, w = at - tx; px = r.z; tx = at; if (i > 600) { jolt = Math.max(jolt, Math.abs(v - pv)); rough = Math.max(rough, Math.abs(w - tv)); double[] c = r.screen(0, s.deck, 0); drift = Math.max(drift, Math.abs(c[1] - lag)); lag = c[1]; } else if (i == 600) lag = r.screen(0, s.deck, 0)[1]; pv = v; tv = w;
            }
            check(o[0] + " at 12 blocks a second", drift * 360 < 0.05, "on a ship that is drawn with jolts of " + f(rough * 1000) + " mm the camera makes the same, " + f(jolt * 1000) + "; she moves at most " + f(drift * 360) + " pixels a frame on a screen of 720");
            // a full turn of the wheel: the view follows late and swings in without passing over
            double most = 0, over = 0; for (int i = 0; i < 60 * 10; i++) { double yaw = Math.min(i / 60.0, 5) * 16; r.shipYaw = yaw; r.coreZ += .2; r.step(1 / 60.0); most = Math.max(most, yaw - r.yaw); over = Math.max(over, r.yaw - yaw); } check(o[0] + " in a turn", most > 4 && most < 16 && over < .3 && Math.abs(r.yaw - 80) < .5, "trails by up to " + f(most) + " degrees, passes by " + f(over));
            // the same bend at 2, 30 and 240 frames a second ends in the same view
            double[] late = new double[3]; for (int m = 0; m < 3; m++) { int fps = new int[]{2, 30, 240}[m]; HelmRig a = rig(s, new Place(.4)); for (int i = 0; i <= 4 * fps; i++) { a.shipYaw = i * 16.0 / fps; a.step(1.0 / fps); } late[m] = a.shipYaw - a.yaw; } check(o[0] + " turns alike at any frame rate", Math.abs(late[0] - late[2]) < .5 && Math.abs(late[1] - late[2]) < .5, "behind by " + f(late[0]) + ", " + f(late[1]) + " and " + f(late[2]) + " degrees at 2, 30 and 240 frames a second");
            // long and uneven frames must not shake it either
            double last = r.z, bad = 0; r.coreZ = 0; r.reset(); for (int i = 0; i < 400; i++) { double dt = i % 7 == 0 ? .3 : .05; r.coreZ += 12 * dt; r.step(dt); if (i > 100) bad = Math.max(bad, Math.abs(r.z - last - 12 * dt)); last = r.z; } check(o[0] + " with uneven frames", bad < .25, "off by " + f(bad) + " blocks");
        }
    }
    private static void zoom() {
for (Object[] o : new Object[][]{SHIPS[1], SHIPS[3], SHIPS[5], SHIPS[8]}) {
            Shape s = ship((int) o[1], (int) o[2], (int) o[3], (int[][]) o[4], 1); HelmRig r = rig(s, new Place(.4)); run(r, 3); double mid = r.away(), last = r.away(), jump = 0; for (int i = 0; i < 25; i++) r.scroll(1); for (int i = 0; i < 240; i++) { double a = r.y, b = r.z; r.step(1 / 60.0); jump = Math.max(jump, Math.hypot(r.y - a, r.z - b)); }
            double back = r.helmZ - r.z, up = r.y - r.coreY - r.helmY; double[] h = r.screen(0, r.helmY, r.helmZ); for (int i = 0; i < 50; i++) r.scroll(-1); run(r, 3);
            check(o[0] + ", the wheel of the mouse", back > 2.4 && back < 4 && up > .2 && up < 2 && h != null && h[1] > -.6 && h[1] < 0 && r.away() > mid * 2, "close: " + f(back) + " behind the helmsman's head and " + f(up) + " above it, head at " + f(h == null ? 9 : h[1]) + "; whole ship " + f(mid) + ", furthest " + f(r.away()) + " blocks; at most " + f(jump) + " blocks a frame on the way in");
            for (int i = 0; i < 25; i++) r.scroll(1); run(r, 3); double off = 0; for (int i = 0; i < 600; i++) { r.shipYaw = 20 * Math.sin(i / 90.0); r.coreZ = i * .1; r.coreY = 62 + 3 * Math.sin(i / 60.0); r.step(1 / 60.0); h = r.screen(0, r.helmY, r.helmZ); off = Math.max(off, h == null ? 9 : Math.max(Math.abs(h[0]), Math.abs(h[1]))); } check(o[0] + ", close by in the swell", off < .75, "the helmsman's head gets no further than " + f(off) + " from the middle");
        }
        Shape s = ship(48, 17, 8, new int[][]{{-16, 3}, {-4, 3}, {10, 3}}, 1); HelmRig r = rig(s, new Place(.4)); run(r, 2); r.look(120, 0); run(r, 6); double kept = r.orbit; r.steering = true; run(r, 5); check("the view returns behind the ship while steering", Math.abs(kept - 120) < 1e-6 && Math.abs(r.orbit) < 2, "from " + f(kept) + " to " + f(r.orbit)); r.recentre = false; r.look(90, 0); run(r, 5); check("unless that is switched off", Math.abs(r.orbit - 90) < 2, f(r.orbit)); r = rig(s, new Place(.4)); r.most = 40; run(r, 3); check("never further than the world is drawn", r.away() <= 40.5, f(r.away()));
    }
    private static void cliffs() {
        for (Object[] o : new Object[][]{SHIPS[1], SHIPS[3], SHIPS[5], SHIPS[8]}) {
            Shape s = ship((int) o[1], (int) o[2], (int) o[3], (int[][]) o[4], 1); int len = (int) o[1], b = (int) o[2], roof = 62 + (int) Math.ceil(s.y1) + 3;
            // a wall astern, a wall alongside while looking from there, a stack to sail past, and an arch to sail under
            int[][][] all = {{{-90, 40, -len / 2 - 10, 90, 130, -len / 2 - 4}}, {{b / 2 + 3, 40, -200, b / 2 + 40, 110, 300}}, {{b / 2 + 3, 40, 40, b / 2 + 12, 120, 52}}, {{-60, roof, 30, 60, roof + 40, 30 + len}, {-60, 40, 30, -b / 2 - 5, roof, 30 + len}, {b / 2 + 5, 40, 30, 60, roof, 30 + len}}}; String[] name = {"a cliff astern", "a cliff alongside", "sailing past a stack", "sailing under an arch"};
            for (int k = 0; k < 4; k++) {
                HelmRig r = rig(s, new Place(.4, all[k])); HelmRig plain = rig(s, new Place(.4)); double blind = 1; if (k == 1 || k == 2) { double a = k == 1 ? 90 : 50; r.look(a, 0); plain.look(a, 0); } double least = 1, sum = 0, jump = 0, at = 0; boolean in = false; double[] p = null; int n = 0;
                for (int i = 0; i < 60 * (k < 2 ? 5 : 30); i++) { if (k > 1) { plain.speed = r.speed = 6; at += .1; plain.coreZ = r.coreZ = at; } r.step(1 / 60.0); plain.step(1 / 60.0); World none = plain.world; plain.world = r.world; if (i > 60) blind = Math.min(blind, plain.seen()); plain.world = none; int bx = (int) Math.floor(r.x), by = (int) Math.floor(r.y), bz = (int) Math.floor(r.z); in |= r.world.solid(bx, by, bz); double q = r.seen(); if (i > 60) { least = Math.min(least, q); sum += q; n++; if (p != null) jump = Math.max(jump, Math.sqrt(Math.pow(r.x - p[0], 2) + Math.pow(r.y - p[1], 2) + Math.pow(r.z - p[2] - (k > 1 ? .1 : 0), 2))); } p = new double[]{r.x, r.y, r.z}; }
                check(o[0] + ", " + name[k], !in && least >= .5 && sum / n > .85 && (blind < .9 || k == 3), "seen " + f(sum / n * 100) + "% on average, at least " + f(least * 100) + "%" + (in ? ", INSIDE the rock" : "") + "; a plain camera would fall to " + f(blind * 100) + "%; quickest move " + f(jump) + " blocks a frame, ends " + f(r.away()) + " away, down " + f(r.pitch));
            }
        }
    }
    private static void storm() {
        for (Object[] o : new Object[][]{SHIPS[0], SHIPS[1], SHIPS[3], SHIPS[8]}) for (double high : new double[]{3, 11}) {
            Shape s = ship((int) o[1], (int) o[2], (int) o[3], (int[][]) o[4], 0); Place w = new Place(high); HelmRig r = rig(s, w); double low = 99, out = 0, last = 0, move = 0; String why = "";
            for (int i = 0; i < 60 * 40; i++) { w.now = i / 60.0; r.coreZ = i * .1; r.speed = 6; r.coreY = w.sea(0, r.coreZ, 0) - .9; r.step(1 / 60.0); low = Math.min(low, r.y - w.sea(r.x, r.z, 0)); double[] b = box(r, s.outline()); if (i > 120) { out = Math.max(out, Math.max(Math.max(-b[0], b[1]), Math.max(-b[2], b[3]))); if (Math.abs(r.y - last) > move) { move = Math.abs(r.y - last); why = "t " + f(i / 60.0) + " y " + f(r.y) + " core " + f(r.coreY) + " pitch " + f(r.pitch) + " away " + f(r.away()); } } last = r.y; }
            if (System.getProperty("why") != null) log.append(why).append('\n'); check(o[0] + " on waves of " + f(high), low > .85 && out < 1.05, "at least " + f(low) + " above the water, furthest point of the ship at " + f(out) + ", heave " + f(move * 60) + " blocks a second at most");
        }
    }
    /** Sails going up and blocks being added move the view gently. */
    private static void changes() {
        int[][] m = {{6, 2}, {-5, 2}}; HelmRig r = rig(ship(27, 11, 5, m, 0), new Place(.4)); run(r, 3); double a = r.pitch, d = r.away(), q = 0, l = r.y; for (int i = 0; i < 600; i++) { r.shape = ship(27, 11, 5, m, Math.min(1, i / 60.0)); r.step(1 / 60.0); q = Math.max(q, Math.abs(r.y - l)); l = r.y; } check("setting sail", q * 60 < 12, "down " + f(a) + " to " + f(r.pitch) + ", away " + f(d) + " to " + f(r.away()) + ", at most " + f(q * 60) + " blocks a second");
        d = r.away(); q = 0; l = r.y; for (int i = 0; i < 600; i++) { if (i == 10) r.shape = ship(40, 15, 6, new int[][]{{6, 3}, {-8, 3}}, 1); r.step(1 / 60.0); q = Math.max(q, Math.abs(r.y - l)); l = r.y; } check("a bigger ship all at once", q * 60 < 45 && r.away() > d + 5, "away " + f(d) + " to " + f(r.away()) + ", at most " + f(q * 60) + " blocks a second");
    }
    public static void main(String[] a) { System.out.print(all()); }
}
