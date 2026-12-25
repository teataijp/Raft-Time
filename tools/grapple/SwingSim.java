import com.raftime.endlessocean.grapple.Swing;
import java.util.*;

/** Tries the rope maths at 20 ticks a second: javac -d /tmp/sw src/main/java/com/raftime/endlessocean/grapple/Swing.java tools/grapple/SwingSim.java && java -cp /tmp/sw SwingSim */
public class SwingSim {
    static int bad; static void check(String n, boolean ok, String d) { if (!ok) bad++; System.out.println((ok ? "ok   " : "FAIL ") + n + ": " + d); }
    static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    static final String[] NAME = {"wooden", "iron", "diamond", "Long Arm"}; static final Swing.Rig[] RIG = {new Swing.Rig(26, .55, .028), new Swing.Rig(36, .72, .034), new Swing.Rig(46, .9, .04), new Swing.Rig(62, 1.15, .048)};
    static Swing at(double len, double deg) { Swing s = new Swing(); s.length = len; double a = Math.toRadians(deg); s.x = Math.sin(a) * len; s.y = -Math.cos(a) * len; return s; }
    static void go(Swing s) { s.x += s.vx; s.y += s.vy; s.z += s.vz; s.ax += s.avx; s.ay += s.avy; s.az += s.avz; }
    static double dist(Swing s) { return Math.sqrt((s.x - s.ax) * (s.x - s.ax) + (s.y - s.ay) * (s.y - s.ay) + (s.z - s.az) * (s.z - s.az)); }
    static double speed(Swing s) { return Math.sqrt(Math.pow(s.vx - s.avx, 2) + Math.pow(s.vy - s.avy, 2) + Math.pow(s.vz - s.avz, 2)); }

    public static void main(String[] q) {
        for (double len : new double[]{3, 8, 20}) for (double deg : new double[]{30, 80}) {
            Swing s = at(len, deg); double top = s.y, worst = 0, best = -99, fast = 0, late = -99; int cross = 0; double px = s.x;
            for (int i = 0; i < 400; i++) { s.step(RIG[3], false, false, 0, 0, false); go(s); worst = Math.max(worst, dist(s) - len); best = Math.max(best, s.y); fast = Math.max(fast, speed(s)); if (i > 320) late = Math.max(late, s.y); if (px * s.x < 0) cross++; px = s.x; }
            check("pendulum " + len + " blocks from " + deg + " degrees", worst < .02 + 1e-6 && best < top + .25 && late > -len + .05 && late <= best, "stretch " + f(worst) + ", start " + f(top) + ", highest " + f(best) + ", after 16 s " + f(late) + ", fastest " + f(fast) + ", crossings " + cross);
        }
        // the same swing under a ship at 12 blocks a second, and one that turns and speeds up
        Swing a = at(10, 50), b = at(10, 50); b.avx = .6; b.avz = .1; b.vx = .6; b.vz = .1; double off = 0; for (int i = 0; i < 300; i++) { a.step(RIG[1], false, false, 0, 0, false); b.step(RIG[1], false, false, 0, 0, false); go(a); go(b); off = Math.max(off, Math.abs(a.x - (b.x - b.ax)) + Math.abs(a.y - b.y)); } check("a swing under a sailing ship is the same", off < 1e-6, off + "");
        Swing c = at(12, 5); double wide = 0, str = 0; for (int i = 0; i < 1200; i++) { double w = i * .02; c.avx = .6 * Math.sin(w); c.avz = .6 * Math.cos(w); c.avy = .12 * Math.cos(i * .08); c.step(RIG[1], false, false, 0, 0, false); go(c); wide = Math.max(wide, speed(c)); str = Math.max(str, dist(c) - 12); } check("anchor on a pitching ship that turns", wide < RIG[1].top() + 1e-6 && str < .3, "fastest " + f(wide) + ", stretch " + f(str));
        Swing j = at(12, 10); double back = 0; for (int i = 0; i < 200; i++) { if (i == 50) j.ax += 6; j.step(RIG[1], false, false, 0, 0, false); go(j); if (i > 90) back = Math.max(back, dist(j) - 12); } check("an anchor that jumps six blocks", back < .3 && speed(j) < RIG[1].top() + 1e-6, "stretch afterwards " + f(back));
        for (int k = 0; k < 4; k++) {
            // up a cliff of 20 blocks, from standing five blocks away
            Swing s = new Swing(); s.x = 5; s.y = -20; s.length = Math.hypot(5, 20); s.vy = .36; int t = 0; double most = 0; while (dist(s) > Swing.STOP && t < 300) { s.step(RIG[k], true, false, 0, 0, false); go(s); if (s.x < .3) { s.x = .3; s.vx = Math.max(0, s.vx); } most = Math.max(most, speed(s)); t++; } check(NAME[k] + " reels up 20 blocks", t < 80, t + " ticks, up to " + f(most * 20) + " blocks a second, limit " + f(RIG[k].top() * 20));
            // from rest, leaning with the swing
            Swing w = at(12, 2); double high = -12; int when = 0; for (int i = 0; i < 400; i++) { w.step(RIG[k], false, false, Math.signum(w.vx == 0 ? 1 : w.vx), 0, false); go(w); if (w.y > high + .01) { high = w.y; when = i; } } check(NAME[k] + " swings up by leaning", high > -8 && speed(w) <= RIG[k].top() + 1e-9, "from -12 to " + f(high) + " in " + when + " ticks");
            // twelve blocks of rope, from level with the hook, winding in on the way down and letting go 35 degrees up the far side
            Swing r = at(12, -85); boolean let = false; int n = 0; double v0 = 0; for (; n < 200; n++) { double ang = Math.toDegrees(Math.atan2(r.x, -r.y)); if (ang > 35) { v0 = Math.hypot(r.vx, r.vz); r.leap(1, 0); let = true; break; } r.step(RIG[k], ang > -50 && ang < -10, false, 1, 0, false); go(r); } double x0 = r.x, y0 = r.y; int air = 0; while (r.y > -14 && air++ < 300) { r.fly(1, 0); go(r); }
            check(NAME[k] + " swing and leap", let && r.x - x0 > 14, "let go at " + f(v0 * 20) + " blocks a second, flew " + f(r.x - x0) + " blocks in " + air + " ticks, from " + f(y0));
        }
        // a fall caught by the rope keeps its speed as swing
        Swing e = new Swing(); e.length = 14; e.x = 6; e.y = -2; boolean caught = false; double in = 0, on = 0; for (int i = 0; i < 100 && !caught; i++) { in = speed(e); e.step(RIG[2], false, false, 0, 0, false); go(e); if (e.taut) { caught = true; on = speed(e); } } check("a caught fall keeps most of its speed", caught && on > in * .6 && on <= in + .09, f(in) + " to " + f(on));
        Swing u = new Swing(); u.y = -20; u.length = 20; u.x = 3; Random g = new Random(4); boolean ok = true; for (int i = 0; i < 20000; i++) { if (i % 40 == 0) { u.avx = g.nextGaussian() * .4; u.avy = g.nextGaussian() * .2; u.avz = g.nextGaussian() * .4; } u.step(RIG[g.nextInt(4)], g.nextInt(3) == 0, g.nextInt(3) == 0, g.nextDouble() * 1.4 - .7, g.nextDouble() * 1.4 - .7, g.nextInt(5) == 0); go(u); ok &= Double.isFinite(u.x + u.vx) && speed(u) < 2.2; } check("20,000 ticks of random keys stay finite", ok, "distance " + f(dist(u)) + " of " + f(u.length));
        System.out.println(bad + " failed"); System.exit(bad == 0 ? 0 : 1);
    }
}
