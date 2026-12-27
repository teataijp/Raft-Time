package com.raftime.endlessocean.ship;

/**
 * The forces on one hull, free of Minecraft and Sable so that it can be run and tuned on its own: buoyancy of every hull
 * column against the waves, weight at the real centre of mass, keel drag, sail thrust, rudder, anchor cable and water in
 * the hold. Lengths are blocks, times seconds. Mass is Sable's; one cubic block of water displaced carries a mass of 1.
 */
public final class Motion {
    public static final double G = 11, TOP = 12, BLOCK = 0.5;
    /** Share of its volume a soaked plank still carries: less than its weight, so a flooded wooden hull goes down. */
    private static final double SOAKED = 0.3;

    /** The hull at rest in its own axes. Offsets are from the centre of mass. */
    public static final class Hull {
        public int n;
        /** Per column: centre, underside, height up to where water would come over the rim, and how much of that is solid. */
        public float[] x, z, low, high, solid;
        public double mass = 1, ix = 1, iy = 1, iz = 1, length = 1, beam = 1, reach = 1, fx, fz = 1;
        /** Room for water in the hold, and its middle. */
        public double hold, holdX, holdZ;
        /** Middle of the water she displaces at rest. Lift is measured from here, so that she lies level however her cargo is stowed, as if ballasted. */
        public double trimX, trimZ;
        public void trim() {
            double lo = 0, hi = 0; for (int c = 0; c < n; c++) hi = Math.max(hi, high[c]); double least = 1e9; for (int c = 0; c < n; c++) least = Math.min(least, low[c]);
            hi += 64; for (int i = 0; i < 40; i++) { double d = (lo + hi) / 2, f = 0; for (int c = 0; c < n; c++) f += Math.max(0, Math.min(high[c], least + d - low[c])); if (f < mass) lo = d; else hi = d; }
            double f = 0, fx = 0, fz = 0; for (int c = 0; c < n; c++) { double d = Math.max(0, Math.min(high[c], least + hi - low[c])); f += d; fx += d * x[c]; fz += d * z[c]; }
            trimX = f > 0 ? fx / f : 0; trimZ = f > 0 ? fz / f : 0;
        }
        /** Ship blocks as the speed table counts them: by weight. */
        public double blocks(double water) { return Math.max(4, (mass + water) / BLOCK); }
    }

    /** How many times faster than an ordinary ship she is, 1 to 3.5: upgrade papers. Sails pull by its square and the ceiling rises with it, so that every ship of the speed table gains the same share. */
    public double quick = 1;
    /** The fastest this sea lets her go. */
    public double ceiling = 1e9;
    public double top() { return Math.min(TOP * quick, ceiling); }
    /** How fast a hull can go over waves this high before it leaves the water at every crest. Never less than ships without papers have always done. */
    public static double calm(double waves) { return Math.max(TOP, 42 / Math.sqrt(Math.max(0.05, waves)) - 6); }

    /** Held at the end of the loaded sea with her sails set, she still answers her helm, as if she had this share of full way on: 0 to 1. */
    public double pivot;

    public interface Sea { double at(double x, double z); }

    // ---- what the crew and the weather do, set from outside
    public double thrust, dragScale = 0.1, side, sideHeight, turnRate = Math.toRadians(16), rudder, currentX, currentZ, lift = 1;
    /** Water aboard, where it lies, and how far the timbers have soaked. */
    public double water, waterX, waterZ, soak; public boolean sinking;
    /** The cable: where it leaves the ship (hull axes), where the iron lies (world), its length and what the seabed holds. */
    public boolean cable; public double winchX, winchY, winchZ, ironX, ironZ, length = 10, grip = 250;
    // ---- state, world axes, at the centre of mass
    public double vx, vy, vz, wx, wy, wz;
    // ---- results of the last step
    public double tension, dragged, wet, ahead, leeway, sea = Double.NaN, line, tilt;
    /** Part of the last step's hull lay over ground instead of water. */
    public boolean ashore;
    private double lastMean = Double.NaN, lastSx, lastSz;
    private final double[] grid = new double[49];

    public void forget() { lastMean = Double.NaN; }

    /** Speed that a number of ship blocks reaches under this much sail. */
    public static double cruise(double blocks, double power) {
        if (power <= 0) return 0;
        double x = Math.sqrt(power * 123 / Math.pow(blocks, 2 / 3.0)); return Math.pow(Math.pow(x, -6) + Math.pow(TOP, -6), -1 / 6.0);
    }
    /** The inverse of the ceiling in cruise: the speed the water thinks the ship is making. */
    private double felt(double v) { double top = top(); v = Math.min(Math.abs(v), top * 0.997); return v < 1e-3 ? v : Math.pow(Math.pow(v, -6) - Math.pow(top, -6), -1 / 6.0); }
    public double push(double power) { return dragScale * 123 * power; }

    /**
     * One physics step. r is the rotation matrix, row by row, from hull to world axes; p the centre of mass in the world.
     * maxSlope limits how steep a sea the hull follows.
     */
    public void step(Hull h, double px, double py, double pz, double[] r, Sea surface, double maxSlope, double dt) {
        double m = h.mass, total = m + water, ax = 0, ay = -G, az = 0, tx = 0, ty = 0, tz = 0;
        // ---- the sea around the hull, sampled on a lattice that covers it
        int q = h.reach < 10 ? 5 : 7; double span = Math.max(h.reach, 1.5), cell = 2 * span / (q - 1), mean = 0, sx = 0, sz = 0, sxx = 0; int seen = 0;
        for (int i = 0; i < q; i++) for (int k = 0; k < q; k++) {
            double dx = -span + i * cell, dz = -span + k * cell, s = surface.at(px + dx, pz + dz); grid[i * q + k] = s;
            if (s > -1e6) { mean += s; sx += s * dx; sz += s * dz; seen++; } sxx += dx * dx;
        }
        wet = 0; line = Double.NaN; ashore = seen > 0 && seen < q * q;
        if (seen > 0) {
            mean /= seen;
            // over a beach or beside a rock the water goes on as if it lay there, or a hull half over land would tip toward it
            if (seen < q * q) for (int i = 0; i < q * q; i++) if (grid[i] < -1e6) grid[i] = mean;
            if (seen == q * q) { sx /= sxx; sz /= sxx; } else { sx = 0; sz = 0; }
            double slope = Math.hypot(sx, sz), flat = slope > maxSlope ? maxSlope / slope : 1;
            boolean first = Double.isNaN(lastMean); double rise = first ? 0 : clamp((mean - lastMean) / dt, 12), tiltX = first ? 0 : (sz * flat - lastSz) / dt, tiltZ = first ? 0 : -(sx * flat - lastSx) / dt;
            lastMean = mean; lastSx = sx * flat; lastSz = sz * flat; sea = mean;
            double fy = 0, up = Math.max(0.3, r[4]); int under = 0; double kx = 0, kz = 0, mx = r[0] * h.trimX + r[2] * h.trimZ, mz = r[6] * h.trimX + r[8] * h.trimZ;
            for (int c = 0; c < h.n; c++) {
                double x = r[0] * h.x[c] + r[1] * h.low[c] + r[2] * h.z[c], y = r[3] * h.x[c] + r[4] * h.low[c] + r[5] * h.z[c], z = r[6] * h.x[c] + r[7] * h.low[c] + r[8] * h.z[c];
                double gx = clamp01((x + span) / (2 * span)) * (q - 1), gz = clamp01((z + span) / (2 * span)) * (q - 1); int i = Math.min(q - 2, (int) gx), k = Math.min(q - 2, (int) gz); gx -= i; gz -= k;
                double a = grid[i * q + k], b = grid[i * q + k + 1], e = grid[i * q + q + k], f = grid[i * q + q + k + 1];
                if (Math.min(Math.min(a, b), Math.min(e, f)) < -1e6) continue;
                double s = (a * (1 - gz) + b * gz) * (1 - gx) + (e * (1 - gz) + f * gz) * gx; if (flat < 1) s = mean + (s - mean) * flat;
                double d = (s - py - y) / up; if (d <= 0) continue;
                under++; double high = Math.max(0.05, h.high[c]); d = Math.min(d, high);
                double body = h.solid[c] / high, carries = body * (1 - (1 - SOAKED) * soak) + (1 - body), F = G * lift * carries * d;
                fy += F;
                // the height of the mast and cargo over the keel is left out on purpose: narrow rafts would be top-heavy and lie on their side
                tx -= (z - r[7] * h.low[c] - mz) * F; tz += (x - r[1] * h.low[c] - mx) * F; kx += z * z; kz += x * x;
            }
            wet = h.n == 0 ? 0 : under / (double) h.n;
            // water aboard is weight on whichever side it has run to
            if (water > 0) { double W = water * G, x = r[0] * waterX + r[2] * waterZ, z = r[6] * waterX + r[8] * waterZ; fy -= W; tx += z * W; tz -= x * W; }
            ay += fy / m;
            if (under > 0) {
                double heave = Math.sqrt(G * lift * under / total), damp = 1.5 * heave;
                ay -= damp * (vy - (sinking ? -1 : rise)) * Math.min(1, wet * 1.5) / (1 + damp * dt);
                double rx = 2.4 * Math.sqrt(G * lift * kx / (h.ix + 1)), rz = 2.4 * Math.sqrt(G * lift * kz / (h.iz + 1));
                tx -= rx * h.ix * (wx - tiltX) / (1 + rx * dt); tz -= rz * h.iz * (wz - tiltZ) / (1 + rz * dt);
            }
            line = mean - py;
        } else { lastMean = Double.NaN; sea = Double.NaN; }

        // ---- keel and sails, along and across the ship
        double fx = r[0] * h.fx + r[2] * h.fz, fz = r[6] * h.fx + r[8] * h.fz, fl = Math.max(1e-6, Math.hypot(fx, fz)); fx /= fl; fz /= fl; double cx = -fz, cz = fx; // c points to starboard
        double u = (vx - currentX) * fx + (vz - currentZ) * fz, v = (vx - currentX) * cx + (vz - currentZ) * cz; ahead = u; leeway = v;
        double B = h.blocks(water), x = felt(u), drag = dragScale * Math.cbrt(B * B) * x * x / total;
        if (thrust <= 0) drag += 0.06 * Math.abs(u); // nothing pulls: the last way comes off her in good time
        double du = thrust / total - Math.signum(u) * Math.min(drag * wet, Math.abs(u) * 0.3 / dt), beam = Math.max(3, h.beam);
        double dv = -Math.signum(v) * Math.min((v * v + Math.abs(v)) * 1.1 / Math.pow(beam / 5, 0.35) * wet, Math.abs(v) * 0.5 / dt);
        // furled and riding to her anchor, a ship loses her way in a few seconds instead of circling
        if (cable && thrust <= 0) { double ease = 0.4 * Math.min(1, grip / (total * 4)); du -= u * ease; dv -= v * ease; }
        ax += fx * du + cx * dv; az += fz * du + cz * dv;
        // wind on the sails heels her: side is a force to starboard, high up
        ax += cx * side * 0.15 / total; az += cz * side * 0.15 / total; tx += cz * side * sideHeight * 0.35; tz -= cx * side * sideHeight * 0.35;

        // ---- the cable: slack, or a stiff spring that the seabed only holds so far
        tension = 0; boolean taut = false;
        if (cable) {
            double bx = r[0] * winchX + r[1] * winchY + r[2] * winchZ, bz = r[6] * winchX + r[7] * winchY + r[8] * winchZ, dx = ironX - px - bx, dz = ironZ - pz - bz, d = Math.hypot(dx, dz);
            if (d > length) {
                taut = true; dx /= d; dz /= d; double hx = vx + wy * bz, hz = vz - wy * bx, T = Math.max(0, total * 1.6 * (d - length) - total * 0.9 * (hx * dx + hz * dz));
                if (T > grip) { double slip = Math.min((T - grip) / (total * 1.6) * 0.25, 8 * dt); ironX -= dx * slip; ironZ -= dz * slip; dragged += slip; T = grip; }
                tension = T; ax += dx * T / total; az += dz * T / total; ty += bz * dx * T - bx * dz * T;
                // part of the pull heels the ship over, as it leaves her low on one side
                tx += dz * T * 0.4; tz -= dx * T * 0.4;
            }
        }
        // ---- rudder and the hull's own resistance to turning
        double flow = Math.abs(u) < 2.5 * pivot ? pivot : clamp(u / 2.5, 1), nimble = Math.min(1.25, Math.sqrt(16 / (h.length + 6))) * Math.sqrt(quick), lag = 0.6 + h.length / 25, want = -rudder * flow * turnRate * nimble;
        want = clamp(want, 18 / Math.max(1, Math.abs(u))); // nor so sharply that it throws people about
        double yaw = ty / (h.iy * 1.6) + (want - wy) / lag * (taut ? 0.15 : 1);

        // ---- turn torques into motion about the hull's own axes, and keep decks under people's feet
        double lx = (r[0] * tx + r[6] * tz) / (h.ix * 1.3), ly = (r[1] * tx + r[7] * tz) / (h.iy * 1.6), lz = (r[2] * tx + r[8] * tz) / (h.iz * 1.3);
        double wdx = r[0] * lx + r[1] * ly + r[2] * lz, wdz = r[6] * lx + r[7] * ly + r[8] * lz;
        // beyond a healthy lean the hull's shape resists far more than its flat bottom does
        double nx = r[1] + (seen > 0 ? lastSx : 0), nz = r[7] + (seen > 0 ? lastSz : 0), over = Math.hypot(nx, nz), most = sinking ? 0.6 : 0.24; tilt = Math.asin(Math.min(1, Math.hypot(r[1], r[7])));
        if (over > most) { double k = 45 * (over - most) / over; wdx -= nz * k; wdz += nx * k; }
        // no part of the deck may drop away faster than people fall (32 blocks/s2), or a steep crest throws them off
        double gain = Math.max(0.35, 8 / Math.max(3, h.reach)), turn = Math.hypot(wdx, wdz); if (turn > gain) { wdx *= gain / turn; wdz *= gain / turn; }
        // nor may a steep sea stand the ship on end
        double lean = Math.hypot(r[1], r[7]), limit = sinking ? 0.7 : Math.max(0.2, maxSlope + 0.06); if (lean > limit) { double k = Math.min(gain, 60 * (lean - limit)) / lean; wdx -= r[7] * k; wdz += r[1] * k; }
        ay = Math.max(-15, Math.min(45, ay));

        vx += ax * dt; vy += ay * dt; vz += az * dt; wx += wdx * dt; wy += yaw * dt; wz += wdz * dt;
        double w = Math.hypot(wx, wz); if (w > 1) { wx /= w; wz /= w; } wy = clamp(wy, 1.6); vy = clamp(vy, sinking ? 2.2 : 14);
        double rel = Math.hypot(vx - currentX, vz - currentZ); if (rel > top()) { vx = currentX + (vx - currentX) * top() / rel; vz = currentZ + (vz - currentZ) * top() / rel; }
        if (!Double.isFinite(vx + vy + vz + wx + wy + wz)) vx = vy = vz = wx = wy = wz = 0;
    }

    static double clamp(double v, double m) { return Math.max(-m, Math.min(m, v)); }
    private static double clamp01(double v) { return Math.max(0, Math.min(1, v)); }
}
