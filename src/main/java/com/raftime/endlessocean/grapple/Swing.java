package com.raftime.endlessocean.grapple;

/**
 * One body on a rope, in blocks and ticks, without any Minecraft in it (tools/grapple/SwingSim.java tries it out).
 * The rope only ever pulls. Its pull acts along the line at the start of the tick, as in the SHAKE method: that way a swing
 * neither gains nor loses height by itself, however few ticks it takes. The end of the rope may move; all drag and the
 * speed limit count from there, so a swing on a sailing ship is the same as on land.
 */
public final class Swing {
    public static final double GRAVITY = 0.08, STOP = 1.5;
    /** The body, its speed, the end of the rope and the speed of that. */
    public double x, y, z, vx, vy, vz, ax, ay, az, avx, avy, avz, length;
    /** How fast the rope comes in right now; it takes a few ticks to get going. */
    public double winding;
    public boolean taut;

    /** What a hook can do: longest rope, blocks wound in per tick, and push of the player's own swinging per tick. */
    public record Rig(double reach, double reel, double swing) {
        /** Fastest a rope of this kind takes anybody. */
        public double top() { return 0.75 + reel * 1.25; }
    }

    /** Works out the speed for the coming tick; the caller moves the body, so walls have their say. ix, iz is where the player leans, at most 1 long. */
    public void step(Rig k, boolean reel, boolean out, double ix, double iz, boolean wet) {
        double wx = vx - avx, wy = vy - avy, wz = vz - avz, drag = wet ? 0.9 : 0.997; wx *= drag; wy *= drag; wz *= drag;
        double nx = x - ax, ny = y - ay, nz = z - az, d = Math.sqrt(nx * nx + ny * ny + nz * nz); if (d > 1e-6) { nx /= d; ny /= d; nz /= d; } else { nx = nz = 0; ny = -1; }
        wy -= wet ? 0.02 : GRAVITY;
        // leaning pushes along the arc. It can build a swing up, but not beyond what the rope is good for
        double along = taut ? ix * nx + iz * nz : 0, px = ix - nx * along, py = -ny * along, pz = iz - nz * along, p = Math.sqrt(px * px + py * py + pz * pz);
        if (p > 1e-6) { double go = (wx * px + wy * py + wz * pz) / p, add = Math.min(k.swing() * p, Math.max(0, k.top() * 0.75 - go)); wx += px / p * add; wy += py / p * add; wz += pz / p * add; }
        if (reel) { winding += (k.reel() - winding) * 0.3; length = Math.max(STOP * 0.6, Math.min(length, d) - winding); } else { winding = 0; if (out) length = Math.min(k.reach(), length + 0.35); }
        // where the body would be, seen from where the end of the rope will be
        double qx = x - ax + wx, qy = y - ay + wy, qz = z - az + wz, q2 = qx * qx + qy * qy + qz * qz; boolean was = taut; taut = q2 > length * length;
        if (taut) {
            double before = Math.sqrt(wx * wx + wy * wy + wz * wz), b = qx * nx + qy * ny + qz * nz, disc = b * b - q2 + length * length, s = disc < 0 ? Math.sqrt(q2) - length : b - Math.sqrt(disc);
            s = Math.min(s, 1.2); // a ship that jumps after a hiccup does not take the arm off
            wx -= nx * s; wy -= ny * s; wz -= nz * s;
            // a fall caught by the rope turns into swing instead of being lost
            if (!was && !reel) { double r = wx * nx + wy * ny + wz * nz, tx = wx - nx * r, ty = wy - ny * r, tz = wz - nz * r, t = Math.sqrt(tx * tx + ty * ty + tz * tz), more = Math.min(Math.sqrt(Math.max(0, before * before * 0.81 - r * r)), t * 2.5); if (r > 0.1) taut = false; /* the last of the slack: caught next tick */ else if (t > 0.1 && more > t) { double f = more / t - 1; wx += tx * f; wy += ty * f; wz += tz * f; } }
        }
        double speed = Math.sqrt(wx * wx + wy * wy + wz * wz), top = k.top(); if (speed > top) { double f = top / speed; wx *= f; wy *= f; wz *= f; }
        vx = wx + avx; vy = wy + avy; vz = wz + avz;
    }

    /** One tick in the air after letting go: the speed gained is kept far better than after an ordinary jump. */
    public void fly(double ix, double iz) {
        double h = Math.hypot(vx, vz), nx = vx + ix * 0.03, nz = vz + iz * 0.03, m = Math.hypot(nx, nz), most = Math.max(h, 0.36); if (m > most) { nx *= most / m; nz *= most / m; }
        vx = nx * 0.988; vz = nz * 0.988; vy = (vy - GRAVITY) * 0.98;
    }

    /** Letting go with a jump: a little forward and up on top of the speed there is. */
    public void leap(double ix, double iz) {
        double wx = vx - avx, wz = vz - avz, h = Math.hypot(wx, wz); if (h > 0.15) { ix = wx / h; iz = wz / h; }
        vx += ix * 0.14; vz += iz * 0.14; double up = vy - avy; vy = avy + (up < 0 ? up * 0.6 : up) + 0.3;
    }

    /** Height of a free fall that ends at this speed, in blocks: what a landing is worth. */
    public static double drop(double down) { return down <= 0 ? 0 : down * down / (2 * GRAVITY) * (1 + down * 0.17); }
}
