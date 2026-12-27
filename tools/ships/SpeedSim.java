import com.raftime.endlessocean.ship.Motion;
import java.util.*;

/** Ships with speed papers without the game: javac -d /tmp/sp src/main/java/com/raftime/endlessocean/ship/Motion.java tools/ships/SpeedSim.java && java -cp /tmp/sp SpeedSim */
public class SpeedSim {
    static int bad; static void check(String n, boolean ok, String d) { if (!ok) bad++; System.out.println((ok ? "ok   " : "FAIL ") + n + ": " + d); }
    static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    static Motion.Hull hull(int len, int wide, double high, double mass) {
        Motion.Hull h = new Motion.Hull(); int n = len * wide; h.x = new float[n]; h.z = new float[n]; h.low = new float[n]; h.high = new float[n]; h.solid = new float[n];
        for (int x = 0; x < wide; x++) for (int z = 0; z < len; z++) { int i = h.n++; h.x[i] = x - (wide - 1) / 2f; h.z[i] = z - (len - 1) / 2f; h.low[i] = -1; h.high[i] = (float) high; h.solid[i] = 1; }
        h.mass = mass; h.ix = mass * len * len / 12.; h.iz = mass * wide * wide / 12.; h.iy = h.ix + h.iz; h.length = len; h.beam = wide; h.reach = Math.hypot(len, wide) / 2; h.trim(); return h;
    }
    /** px py pz and the turning matrix, stepped like the game does. */
    static double[] p; static double[] r;
    static void reset(Motion.Hull h) { p = new double[]{0, 62.9, 0}; r = new double[]{1, 0, 0, 0, 1, 0, 0, 0, 1}; }
    static void go(Motion m, double dt) {
        p[0] += m.vx * dt; p[1] += m.vy * dt; p[2] += m.vz * dt; double[] w = {m.wx * dt, m.wy * dt, m.wz * dt}; double a = Math.sqrt(w[0] * w[0] + w[1] * w[1] + w[2] * w[2]); if (a < 1e-12) return; double x = w[0] / a, y = w[1] / a, z = w[2] / a, c = Math.cos(a), s = Math.sin(a), t = 1 - c;
        double[] q = {t * x * x + c, t * x * y - s * z, t * x * z + s * y, t * x * y + s * z, t * y * y + c, t * y * z - s * x, t * x * z - s * y, t * y * z + s * x, t * z * z + c}, o = new double[9]; for (int i = 0; i < 3; i++) for (int k = 0; k < 3; k++) for (int j = 0; j < 3; j++) o[i * 3 + k] += q[i * 3 + j] * r[j * 3 + k]; r = o;
    }
    public static void main(String[] a) {
        Object[][] ships = {{"raft, 1 small sail", hull(5, 3, 1, 7.5), 1.}, {"sloop, 2 medium", hull(15, 7, 3, 90), 7.}, {"ship, 2 large", hull(27, 11, 5, 350), 18.}, {"galleon, 4 grand", hull(48, 17, 8, 1250), 80.}};
        double dt = 1 / 40.; for (Object[] s : ships) { double base = 0, circle = 0, jerk = 0, lean = 0;
            for (int n : new int[]{0, 25, 50, 100}) {
                double k = 1 + .025 * n; Motion m = new Motion(); Motion.Hull h = (Motion.Hull) s[1]; double power = (double) s[2]; reset(h); m.quick = k; m.thrust = m.push(power) * k * k;
                for (int i = 0; i < 4800; i++) { m.step(h, p[0], p[1], p[2], r, (X, Z) -> 63, .3, dt); go(m, dt); } double v = m.ahead, want = Motion.cruise(h.blocks(0), power) * k;
                // hard over: the circle, and the push sideways people feel
                m.rudder = 1; for (int i = 0; i < 1200; i++) { m.step(h, p[0], p[1], p[2], r, (X, Z) -> 63, .3, dt); go(m, dt); } double turn = Math.abs(m.wy), rad = Math.hypot(m.vx, m.vz) / turn, side = Math.hypot(m.vx, m.vz) * turn, slow = m.ahead;
                // straight into two seas, 60 long, at 6 blocks a second: a fair day's and a heavy one, with the ceiling the game sets for each
                double down = 0, up = 0, tilt = 0, went = 0; int out = 0; StringBuilder seas = new StringBuilder(); for (double high : new double[]{.6, 5}) { reset(h); m = new Motion(); m.quick = k; m.ceiling = Motion.calm(high); m.thrust = m.push(power) * k * k; double t = 0, vy = 0; for (int i = 0; i < 6000; i++) { double T = t; m.step(h, p[0], p[1], p[2], r, (X, Z) -> 63 + high / 2 * Math.sin((Z + 6 * T) * Math.PI / 30), .3, dt); go(m, dt); t += dt; if (i > 2000) { double g = (m.vy - vy) / dt; down = Math.min(down, g); up = Math.max(up, g); tilt = Math.max(tilt, Math.toDegrees(m.tilt)); if (m.wet < .2) out++; } vy = m.vy; } seas.append(f(m.ahead)).append(high < 1 ? " in small waves and " : " in big ones"); }
                // sails down: how far she runs on
                reset(h); m = new Motion(); m.quick = k; m.vz = v; double run = 0; for (int i = 0; i < 2400; i++) { m.step(h, p[0], p[1], p[2], r, (X, Z) -> 63, .3, dt); go(m, dt); run = p[2]; if (m.ahead < .5) break; }
                if (n == 0) { base = v; circle = rad; lean = tilt; }
                check(s[0] + ", " + n + " papers", Math.abs(v - want) < .05 * want && Math.abs(v / base - k) < .02 && rad < circle * 3 && side < 18.5 && down > -15.1 && tilt < Math.max(20, lean + 6) && out < 400 && Double.isFinite(run), f(v) + " blocks a second (table " + f(want) + ", x" + f(v / base) + "), circle " + f(rad) + " at " + f(slow) + " with " + f(side) + " sideways, in waves " + f(down) + " to " + f(up) + ", lean " + f(tilt) + ", out of the water " + out + " of 4000 steps, runs on " + f(run));
            }
        }
        System.out.println(bad + " failed"); System.exit(bad == 0 ? 0 : 1);
    }
}
