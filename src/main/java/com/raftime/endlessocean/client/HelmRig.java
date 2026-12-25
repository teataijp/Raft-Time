package com.raftime.endlessocean.client;

import java.util.Arrays;

/**
 * The bird's-eye camera of the helm, without any Minecraft in it, so that it can be tried on ships of every size by itself
 * (test/HelmCheck). It works in the ship's own level frame: x to starboard, y up, z ahead, seen from the raft core.
 * The camera is placed so that the outline of the ship just fits a window in the lower part of the picture; the sea ahead gets the rest.
 */
public final class HelmRig {
    /** Where the ship ends on the screen, as shares of the way from the middle to the edge. Below her lies the hotbar. */
    static final double TOP = 0.38, BOTTOM = 0.74, SIDE = 0.80;
    /** The view is never flatter by itself than LOW nor steeper than HIGH; players may look anywhere between LOWEST and STEEPEST. */
    static final double LOW = 34, HIGH = 48, LOWEST = 3, STEEPEST = 86, NEAREST = 7.5;
    public static final double ZOOM_MIN = 0.3, ZOOM_MAX = 2.2;

    /** What the world around looks like to the camera. */
    public interface World {
        boolean solid(int x, int y, int z);
        /** Height of the sea a number of seconds from now, or something very low where there is none. */
        double sea(double x, double z, double in);
        /** No wave is higher than this. */
        double crest();
    }

    // ---------------------------------------------------------------- the outline of a ship

    /** The points of a ship that can touch the edge of a picture: per slice across, the outermost corners in eight directions. */
    public static final class Shape {
        private static final int SLICES = 16, WAYS = 8; private static final double[] WX = {1, -1, 0, 0, 1, 1, -1, -1}, WY = {0, 0, 1, -1, 1, -1, 1, -1};
        private final double from, step; private final double[] best = new double[SLICES * WAYS * 3], score = new double[SLICES * WAYS];
        /** Points as x, y, z. */
        double[] p = new double[0]; public double x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9, z0 = 1e9, z1 = -1e9;
        /** Cloth that hides what lies behind it: x, height of its foot, height of its head, z. */
        double[] cloth = new double[0];
        /** The helmsman's head, and the middle height of what is no mast. */
        public double helmX, helmY = 2, helmZ, deck = 1;
        public Shape(double from, double to) { this.from = from; step = Math.max(1e-6, (to - from) / SLICES); Arrays.fill(score, -1e18); }
        public void add(double x, double y, double z) {
            int s = Math.max(0, Math.min(SLICES - 1, (int) ((z - from) / step)));
            for (int w = 0; w < WAYS; w++) { int i = s * WAYS + w; double v = x * WX[w] + y * WY[w]; if (v <= score[i]) continue; score[i] = v; best[i * 3] = x; best[i * 3 + 1] = y; best[i * 3 + 2] = z; }
            x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y); z0 = Math.min(z0, z); z1 = Math.max(z1, z);
        }
        public void box(double ax, double ay, double az, double bx, double by, double bz) { for (int i = 0; i < 8; i++) add((i & 1) == 0 ? ax : bx, (i & 2) == 0 ? ay : by, (i & 4) == 0 ? az : bz); }
        /** A mast with cloth on it. Call once all else has been added; the points of older sails are replaced. */
        public Shape finish(double[] sails, double[] ends) {
            int n = 0; for (double s : score) if (s > -1e17) n++; double[] q = new double[(n + ends.length / 3) * 3]; int k = 0;
            for (int i = 0; i < score.length; i++) if (score[i] > -1e17) { q[k++] = best[i * 3]; q[k++] = best[i * 3 + 1]; q[k++] = best[i * 3 + 2]; }
            System.arraycopy(ends, 0, q, k, ends.length); p = q; cloth = sails; return this;
        }
        boolean empty() { return p.length == 0; }
        public double length() { return z1 - z0; }
        public double[] outline() { return p; }
        public int sails() { return cloth.length / 4; }
    }

    // ---------------------------------------------------------------- framing

    /** Camera place in the axes of the view (right, up, forward) that lets the outline just fit. Exact: each side of the picture is a straight limit. */
    static void fit(Shape s, double orbit, double pitch, double tanV, double tanH, double[] out) {
        double so = Math.sin(orbit), co = Math.cos(orbit), sp = Math.sin(pitch), cp = Math.cos(pitch), t = TOP * tanV, b = BOTTOM * tanV, w = SIDE * tanH, up = -1e18, low = 1e18, right = -1e18, left = 1e18; double[] p = s.p;
        for (int i = 0; i < p.length; i += 3) {
            double h = p[i] * so + p[i + 2] * co, x = p[i] * co - p[i + 2] * so, y = p[i + 1] * cp + h * sp, z = h * cp - p[i + 1] * sp;
            up = Math.max(up, y - t * z); low = Math.min(low, y + b * z); right = Math.max(right, x - w * z); left = Math.min(left, x + w * z);
        }
        double z = Math.min((low - up) / (t + b), (left - right) / (2 * w)), a = up + t * z, c = low - b * z;
        out[0] = (right + left) / 2; out[1] = a + (c - a) * 0.6; out[2] = z;
    }
    /** The same place in the axes of the ship, moved away from the middle of the ship by a factor. */
    private static void place(Shape s, double orbit, double pitch, double[] v, double k, double close, double most, double[] out) {
        double so = Math.sin(orbit), co = Math.cos(orbit), sp = Math.sin(pitch), cp = Math.cos(pitch), h = v[1] * sp + v[2] * cp;
        double cx = (s.x0 + s.x1) / 2, cy = (s.y0 + s.y1) / 2, cz = (s.z0 + s.z1) / 2, x = v[0] * co + h * so - cx, y = v[1] * cp - v[2] * sp - cy, z = -v[0] * so + h * co - cz, d = Math.sqrt(x * x + y * y + z * z);
        k = Math.min(Math.max(k, NEAREST / d), Math.max(NEAREST, most) / d);
        out[0] = cx + (s.helmX - cx) * close + x * k; out[1] = cy + (s.helmY - cy) * close + y * k; out[2] = cz + (s.helmZ - cz) * close + z * k;
    }

    /** The flattest view, from right behind, that still shows the sea ahead over the tops of the set sails. */
    static double level(Shape s, double tanV, double tanH, double sea, double k, double most) {
        if (over(s, LOW, tanV, tanH, sea, k, most)) return LOW; double lo = LOW, hi = HIGH; for (int i = 0; i < 7; i++) { double m = (lo + hi) / 2; if (over(s, m, tanV, tanH, sea, k, most)) hi = m; else lo = m; } return hi;
    }
    /** How far ahead of the bow the sea comes into sight over the highest cloth. */
    static double blind(Shape s, double pitch, double tanV, double tanH, double sea, double k, double most) {
        double[] v = new double[3], c = new double[3]; fit(s, 0, Math.toRadians(pitch), tanV, tanH, v); place(s, 0, Math.toRadians(pitch), v, k, 0, most, c); double far = 0;
        for (int i = 0; i < s.cloth.length; i += 4) { double y = s.cloth[i + 2], z = s.cloth[i + 3]; if (c[1] <= y + 0.1) return 1e9; far = Math.max(far, z + (y - sea) * (z - c[2]) / (c[1] - y) - s.z1); }
        return far;
    }
    private static boolean over(Shape s, double pitch, double tanV, double tanH, double sea, double k, double most) { return s.cloth.length == 0 || blind(s, pitch, tanV, tanH, sea, k, most) <= 24 + 0.9 * s.length(); }

    // ---------------------------------------------------------------- springs

    /** Glides to its goal without overshooting, exact for steps of any length. */
    static final class Spring {
        double x, v; private double was; private boolean set;
        void snap(double to) { x = was = to; v = 0; set = true; }
        double to(double goal, double w, double dt) {
            if (!set) snap(goal); double e = x - goal, q = Math.exp(-w * dt), n = (v + w * e) * dt; x = goal + (e + n) * q; v = (v - w * n) * q; return x;
        }
        /** For a goal that moves: keeps up with steady speed without falling behind, and filters what trembles. */
        double follow(double goal, double w, double dt) {
            if (!set) snap(goal); if (dt < 1e-6) return x; double u = (goal - was) / dt, e = x - was, r = v - u, q = Math.exp(-w * dt), n = (r + w * e) * dt; x = goal + (e + n) * q; v = u + (r - w * n) * q; was = goal; return x;
        }
    }
    static double wrap(double deg) { deg %= 360; return deg >= 180 ? deg - 360 : deg < -180 ? deg + 360 : deg; }

    // ---------------------------------------------------------------- the moving camera

    /** Set before every step: the raft core in the world, bearing of the bow as a yaw in degrees, speed, size of the picture, wishes of the player. */
    public double coreX, coreY, coreZ, shipYaw, speed, fov = 70, aspect = 16 / 9.0, sea = 62.9, most = 1e9, factor = 1; public boolean steering, recentre = true, calm; public Shape shape; public World world;
    /** The result: place in the world, yaw and pitch in degrees. */
    public double x, y, z, yaw, pitch;
    /** Player's own: turned away from the stern, tilted against the best view, and closer or further. */
    public double orbit, tilt, zoom = 1;

    private final Spring ax = new Spring(), ay = new Spring(), az = new Spring(), head = new Spring(), right = new Spring(), up = new Spring(), ahead = new Spring(), best = new Spring(), fast = new Spring(), near = new Spring(), lift = new Spring(), pull = new Spring(), guard = new Spring(), swell = new Spring(), back = new Spring();
    private double turned, untouched, held, since, goal = LOW, liftTo, pullTo = 1, keep; private boolean fresh = true, homing; private Shape built;
    private final double[] v = new double[3], c = new double[3], t = new double[3];

    public void reset() { fresh = true; orbit = tilt = 0; homing = false; }
    /** What the mouse does. */
    public void look(double yaw, double pitch) { orbit += yaw; tilt += pitch; untouched = 0; homing = false; }
    public void scroll(double steps) { zoom = Math.max(ZOOM_MIN, Math.min(ZOOM_MAX, zoom * Math.exp(-0.13 * steps))); }

    public void step(double dt) {
        if (shape == null || shape.empty()) return; Shape s = shape; dt = Math.min(dt, 0.5);
        if (fresh || Math.abs(coreX - ax.was) + Math.abs(coreZ - az.was) + Math.abs(coreY - ay.x) > 24) { ax.snap(coreX); az.snap(coreZ); ay.snap(coreY); turned = shipYaw; head.snap(shipYaw); fast.snap(Math.min(1, Math.abs(speed) / 12)); guard.snap(1); swell.snap(0); lift.snap(0); pull.snap(1); liftTo = 0; pullTo = 1; since = 1; }
        // an anchor that sails along with the ship: exactly at her speed, but without the small jolts of the network
        double w = 9; double px = ax.follow(coreX, w, dt), pz = az.follow(coreZ, w, dt);
        turned += wrap(shipYaw - turned); double yawNow = calm ? head.follow(turned, 6, dt) : head.to(turned, 3, dt);
        double run = fast.to(Math.min(1, Math.abs(speed) / 12), 0.8, dt), tanV = Math.tan(Math.toRadians(Math.max(40, Math.min(100, fov)) / 2)), tanH = tanV * aspect; near.to(Math.log(zoom), 9, dt);
        double out = factor * (calm ? 1 : 1 + 0.13 * run), k = out * Math.exp(near.x), close = zoomed(Math.exp(near.x));

        // back behind the ship once the wheel has been worked for a moment
        untouched += dt; held = steering ? held + dt : 0; if (recentre && held > 0.5 && untouched > 1.2 && !homing && orbit != 0) { homing = true; back.snap(wrap(orbit)); }
        if (homing) { orbit = back.to(0, 1.7, dt); if (Math.abs(orbit) < 0.05) { orbit = 0; homing = false; } }

        since += dt; boolean look = since >= 0.05; if (look) goal = level(s, tanV, tanH, sea - ay.x, out, most);
        if (fresh) best.snap(goal); double auto = best.to(goal, 1.6, dt); tilt = Math.max(LOWEST - auto, Math.min(STEEPEST - auto, tilt)); double own = auto + tilt, turn = Math.toRadians(orbit + yawNow - turned);
        if (look) { clear(s, turn, own, tanV, tanH, k, close, px, pz); keep = Math.max(0, keep - since); since = 0; }
        lift.to(liftTo, liftTo > lift.x ? 4.5 : 1.3, dt); pull.to(pullTo, pullTo < pull.x ? 4.5 : 1.3, dt); double p = Math.min(Math.max(own, STEEPEST), own + lift.x);

        fit(s, turn, Math.toRadians(p), tanV, tanH, v); place(s, turn, Math.toRadians(p), v, k * pull.x, close, most, c);
        // looking round is followed at once; a ship that has changed is not: what the view would jump by is let out slowly
        if (fresh || built == null) { right.snap(0); up.snap(0); ahead.snap(0); } else if (built != s) { fit(built, turn, Math.toRadians(p), tanV, tanH, v); place(built, turn, Math.toRadians(p), v, k * pull.x, close, most, t); right.x += t[0] - c[0]; up.x += t[1] - c[1]; ahead.x += t[2] - c[2]; }
        built = s; c[0] += right.to(0, 2.5, dt); c[1] += up.to(0, 2.5, dt); c[2] += ahead.to(0, 2.5, dt);

        // only the slow heave is followed, but a small raft on high waves never leaves the picture
        double slow = ay.to(coreY, calm ? 0.35 : 0.7, dt), size = Math.sqrt(sq(c[0] - mid(s.x0, s.x1)) + sq(c[1] - mid(s.y0, s.y1)) + sq(c[2] - mid(s.z0, s.z1))), leash = 0.4 + 0.07 * size, py = coreY - leash * Math.tanh((coreY - slow) / leash);
        world(c, px, py, pz, c); target(s, 0, t); world(t, px, py, pz, t);
        // last of all the view must not pass through anything, whatever was planned
        double free = free(t, c), len = dist(t, c); if (free < len) { double g = Math.max(0.1, (free - 0.7) / len); if (g < guard.x) guard.snap(g); else guard.to(g, 2, dt); } else guard.to(1, 2, dt);
        for (int i = 0; i < 3; i++) c[i] = t[i] + (c[i] - t[i]) * Math.min(1, guard.x);
        if (world != null && world.crest() > c[1] - 2) {
            double top = -1e9; for (int i = 0; i < 4; i++) top = Math.max(top, world.sea(c[0], c[2], i * 0.5)); double need = Math.max(0, top + 1.8 - c[1]); swell.to(need, need > swell.x ? 5 : 1, dt); c[1] = Math.max(c[1] + swell.x, world.sea(c[0], c[2], 0) + 0.9);
        } else c[1] += swell.to(0, 1, dt);
        x = c[0]; y = c[1]; z = c[2]; yaw = yawNow + orbit; pitch = p; fresh = false;
    }
    private static double zoomed(double z) { double q = Math.max(0, Math.min(1, (1 - z) / (1 - ZOOM_MIN))); return q * q * (3 - 2 * q); }
    private static double sq(double a) { return a * a; } private static double mid(double a, double b) { return (a + b) / 2; }
    private static double dist(double[] a, double[] b) { return Math.sqrt(sq(a[0] - b[0]) + sq(a[1] - b[1]) + sq(a[2] - b[2])); }
    /** From the axes of the ship to the world. */
    private void world(double[] q, double px, double py, double pz, double[] out) { double a = Math.toRadians(turned), s = Math.sin(a), k = Math.cos(a), x = q[0], z = q[2]; out[0] = px - k * x - s * z; out[1] = py + q[1]; out[2] = pz - s * x + k * z; }

    // ---------------------------------------------------------------- cliffs, roofs and waves

    private static final double[] LIFTS = {0, 5, 11, 18, 26, 35, 45, 56}, PULLS = {1, 0.8, 0.62, 0.45, 0.32, 0.2}, WEIGHT = {0.5, 0.18, 0.18, 0.14}; private static final int[] ORDER = new int[LIFTS.length * PULLS.length];
    static { Integer[] o = new Integer[ORDER.length]; for (int i = 0; i < o.length; i++) o[i] = i; Arrays.sort(o, (a, b) -> Double.compare(plain(a), plain(b))); for (int i = 0; i < o.length; i++) ORDER[i] = o[i]; }
    /** What a way out costs by itself: it is better to look down more steeply than to come much closer. */
    private static double plain(int i) { return LIFTS[i % LIFTS.length] / 60 + (1 - PULLS[i / LIFTS.length]) * 1.7; }

    /** Parts of the ship that ought to be seen: the middle of her deck, stern, bow, and the tops of the masts. */
    private static void target(Shape s, int i, double[] out) { out[0] = mid(s.x0, s.x1); out[1] = i == 3 ? s.y1 - 1 : Math.min(s.deck + 1.6, s.y1 + 1); out[2] = i == 1 ? s.z0 + 0.15 * s.length() : i == 2 ? s.z1 - 0.15 * s.length() : mid(s.z0, s.z1); }

    /** Looks for the cheapest camera from which the ship is seen, now and where she will be in a moment. */
    private void clear(Shape s, double turn, double own, double tanV, double tanH, double k, double close, double px, double pz) {
        if (world == null) { liftTo = 0; pullTo = 1; return; } double least = 1e9; int pick = 0; double fx = -Math.sin(Math.toRadians(turned)) * speed, fz = Math.cos(Math.toRadians(turned)) * speed;
        for (int i : ORDER) {
            double cost = plain(i); if (cost >= least) break; double l = LIFTS[i % LIFTS.length], p = Math.min(Math.max(own, STEEPEST), own + l); if (l > 0 && p - own < l - 6) continue;
            fit(s, turn, Math.toRadians(p), tanV, tanH, v); place(s, turn, Math.toRadians(p), v, k * PULLS[i / LIFTS.length], close, most, c); double cx = c[0], cy = c[1], cz = c[2];
            for (int when = 0; when < 2 && cost < least; when++) {
                double q = when == 0 ? 0 : 1; c[0] = cx; c[1] = cy; c[2] = cz; world(c, px + fx * q, ay.x, pz + fz * q, c); cost += hidden(s, px + fx * q, pz + fz * q) * (when == 0 ? 1 : 0.7);
            }
            if (cost < least) { least = cost; pick = i; }
        }
        double l = LIFTS[pick % LIFTS.length], f = PULLS[pick / LIFTS.length];
        // a way out is taken at once and given up only after a while, or passing trees would rock the view
        if (l > liftTo || f < pullTo) { liftTo = Math.max(l, f < pullTo ? l : liftTo); pullTo = f; keep = 0.8; } else if (keep <= 0 && (l < liftTo || f > pullTo)) { liftTo = l; pullTo = f; } else if (l == liftTo && f == pullTo) keep = Math.max(keep, 0.4);
    }
    /** How badly the ship is seen from c: 0 is well. */
    private double hidden(Shape s, double px, double pz) {
        double bad = 0, crest = world.crest(); int bx = (int) Math.floor(c[0]), by = (int) Math.floor(c[1]), bz = (int) Math.floor(c[2]); for (int i = 0; i < 7; i++) if (world.solid(bx + (i == 1 ? 1 : i == 2 ? -1 : 0), by + (i == 3 ? 1 : i == 4 ? -1 : 0), bz + (i == 5 ? 1 : i == 6 ? -1 : 0))) return 8;
        if (c[1] < crest + 2) for (int i = 0; i < 3; i++) if (world.sea(c[0], c[2], i * 0.7) + 1.8 > c[1]) return 6;
        for (int i = 0; i < 4; i++) {
            target(s, i, t); world(t, px, ay.x, pz, t); double d = dist(t, c); if (free(t, c) < d) { bad += WEIGHT[i]; continue; } if (i > 0 || crest < Math.min(t[1], c[1])) continue;
            for (int n = 1; n < 6; n++) { double q = n / 6.0; if (world.sea(t[0] + (c[0] - t[0]) * q, t[2] + (c[2] - t[2]) * q, 0) + 0.3 > t[1] + (c[1] - t[1]) * q) { bad += WEIGHT[i]; break; } }
        }
        return bad * 3.5;
    }
    /** How far one can see from a towards b. A block that holds a itself is looked through: a ship may lie under a jetty. */
    private double free(double[] a, double[] b) {
        double len = dist(a, b); if (world == null || len < 1e-6) return len; double dx = (b[0] - a[0]) / len, dy = (b[1] - a[1]) / len, dz = (b[2] - a[2]) / len; int x = (int) Math.floor(a[0]), y = (int) Math.floor(a[1]), z = (int) Math.floor(a[2]), sx = dx < 0 ? -1 : 1, sy = dy < 0 ? -1 : 1, sz = dz < 0 ? -1 : 1;
        double gx = dx == 0 ? 1e18 : 1 / Math.abs(dx), gy = dy == 0 ? 1e18 : 1 / Math.abs(dy), gz = dz == 0 ? 1e18 : 1 / Math.abs(dz), tx = dx == 0 ? 1e18 : (dx > 0 ? x + 1 - a[0] : a[0] - x) * gx, ty = dy == 0 ? 1e18 : (dy > 0 ? y + 1 - a[1] : a[1] - y) * gy, tz = dz == 0 ? 1e18 : (dz > 0 ? z + 1 - a[2] : a[2] - z) * gz; boolean out = !world.solid(x, y, z);
        while (true) {
            double at; if (tx <= ty && tx <= tz) { at = tx; x += sx; tx += gx; } else if (ty <= tz) { at = ty; y += sy; ty += gy; } else { at = tz; z += sz; tz += gz; } if (at >= len) return len;
            boolean hit = world.solid(x, y, z); if (hit && out) return at; if (!hit) out = true;
        }
    }
    /** Share of the ship's landmarks that are seen from where the camera is now; for the tests. */
    public double seen() { double n = 0; for (int i = 0; i < 4; i++) { target(shape, i, t); world(t, ax.x, ay.x, az.x, t); c[0] = x; c[1] = y; c[2] = z; if (free(t, c) >= dist(t, c)) n += WEIGHT[i]; } return n; }
    /** Distance to the middle of the ship, and how far ahead of her bow the cloth hides the sea; for the tests. */
    public double away() { c[0] = mid(shape.x0, shape.x1); c[1] = mid(shape.y0, shape.y1); c[2] = mid(shape.z0, shape.z1); world(c, ax.x, coreY, az.x, c); t[0] = x; t[1] = y; t[2] = z; return dist(c, t); }
    public double blind() { double v = Math.tan(Math.toRadians(fov / 2)); return blind(shape, pitch, v, v * aspect, sea - coreY, factor, most); }
    /** Where a point of the ship appears: -1 to 1 across and up. Null behind the camera. */
    public double[] screen(double sx, double sy, double sz) {
        t[0] = sx; t[1] = sy; t[2] = sz; world(t, coreX, coreY, coreZ, t); double a = Math.toRadians(yaw), p = Math.toRadians(pitch), dx = t[0] - x, dy = t[1] - y, dz = t[2] - z, h = -dx * Math.sin(a) + dz * Math.cos(a), r = -dx * Math.cos(a) - dz * Math.sin(a), f = h * Math.cos(p) - dy * Math.sin(p), u = dy * Math.cos(p) + h * Math.sin(p), v = Math.tan(Math.toRadians(fov / 2));
        return f <= 0.05 ? null : new double[]{r / f / v / aspect, u / f / v};
    }

    // ---------------------------------------------------------------- from the eye to the bird and back

    static double ease(double p) { p = Math.max(0, Math.min(1, p)); return p * p * p * (p * (p * 6 - 15) + 10); }
    /** x, y, z, yaw, pitch, roll part of the way. It rises a little earlier than it draws back, so that it clears the helmsman's head and the rail. */
    static double[] blend(double[] a, double[] b, double p) {
        double s = ease(p), h = ease(Math.min(1, p * 1.18)); return new double[]{a[0] + (b[0] - a[0]) * s, a[1] + (b[1] - a[1]) * h, a[2] + (b[2] - a[2]) * s, a[3] + wrap(b[3] - a[3]) * s, a[4] + (b[4] - a[4]) * s, a[5] * (1 - s)};
    }
}
