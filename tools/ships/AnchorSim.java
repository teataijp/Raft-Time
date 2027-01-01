import com.raftime.endlessocean.ship.*;
import java.util.*;

/** Anchors without the game, the rule of before (Motion of 79ee8c3f as MotionOld) against this one: tools/ships/anchor.sh */
public class AnchorSim {
    static String f(double v) { return String.format(Locale.ROOT, "%.1f", v); }
    static final double DT = 1 / 40.;
    record Ship(String name, int len, int wide, double high, double mass, double power) {}
    static final Ship[] SHIPS = {new Ship("raft 15 blocks", 5, 3, 1, 7.5, 1), new Ship("sloop 180", 15, 7, 3, 90, 7), new Ship("ship 700", 27, 11, 5, 350, 18), new Ship("galleon 1500", 40, 15, 7, 750, 45), new Ship("flagship 2500", 48, 17, 8, 1250, 80), new Ship("raft, 4 sails", 5, 3, 1, 7.5, 4), new Ship("flagship, all sail", 48, 17, 8, 1250, 240)};
    /** One ship at sea, old rule or new. */
    static final class Run {
        final boolean old; final Ship s; final Motion a = new Motion(); final MotionOld b = new MotionOld(); final Motion.Hull h; final MotionOld.Hull o; double t, quick, wave, hold = 250; int winches = 1; double wx, wz; /** 1: thrown to starboard of these axes, -1: to the other side. */ int flip = 1; // the winch
        double[] p = {0, 62.9, 0}, r = {1, 0, 0, 0, 1, 0, 0, 0, 1}; double vx, vy, vz, wy, tension, tilt, ironX, ironZ;
        Run(boolean old, Ship s, double quick, double at) {
            this.old = old; this.s = s; this.quick = quick; h = new Motion.Hull(); o = new MotionOld.Hull(); int n = s.len * s.wide; h.x = new float[n]; h.z = new float[n]; h.low = new float[n]; h.high = new float[n]; h.solid = new float[n];
            for (int x = 0; x < s.wide; x++) for (int z = 0; z < s.len; z++) { int i = h.n++; h.x[i] = x - (s.wide - 1) / 2f; h.z[i] = z - (s.len - 1) / 2f; h.low[i] = -1; h.high[i] = (float) s.high; h.solid[i] = 1; }
            h.mass = s.mass; h.ix = s.mass * s.len * s.len / 12.; h.iz = s.mass * s.wide * s.wide / 12.; h.iy = h.ix + h.iz; h.length = s.len; h.beam = s.wide; h.reach = Math.hypot(s.len, s.wide) / 2; h.trim();
            o.n = h.n; o.x = h.x; o.z = h.z; o.low = h.low; o.high = h.high; o.solid = h.solid; o.mass = h.mass; o.ix = h.ix; o.iy = h.iy; o.iz = h.iz; o.length = h.length; o.beam = h.beam; o.reach = h.reach; o.trim(); a.quick = b.quick = quick; wx = s.wide / 2.; wz = at * s.len / 2.;
        }
        void sails(boolean on) { if (old) b.thrust = on ? b.push(s.power) * quick * quick : 0; else a.thrust = on ? a.push(s.power) * quick * quick : 0; }
        void step() {
            double T = t; Motion.Sea sea = (X, Z) -> 63 + wave / 2 * Math.sin((Z + .4 * X + 6 * T) * Math.PI / 30); double[] w;
            if (old) { b.step(o, p[0], p[1], p[2], r, sea::at, .3, DT); vx = b.vx; vy = b.vy; vz = b.vz; wy = b.wy; tension = b.tension; tilt = b.tilt; ironX = b.ironX; ironZ = b.ironZ; w = new double[]{b.wx * DT, b.wy * DT, b.wz * DT}; } else { a.step(h, p[0], p[1], p[2], r, sea, .3, DT); vx = a.vx; vy = a.vy; vz = a.vz; wy = a.wy; tension = a.tension; tilt = a.tilt; ironX = a.ironX; ironZ = a.ironZ; w = new double[]{a.wx * DT, a.wy * DT, a.wz * DT}; }
            p[0] += vx * DT; p[1] += vy * DT; p[2] += vz * DT; t += DT; double k = Math.sqrt(w[0] * w[0] + w[1] * w[1] + w[2] * w[2]); if (k < 1e-12) return;
            double x = w[0] / k, y = w[1] / k, z = w[2] / k, c = Math.cos(k), q = Math.sin(k), u = 1 - c; double[] m = {u * x * x + c, u * x * y - q * z, u * x * z + q * y, u * x * y + q * z, u * y * y + c, u * y * z - q * x, u * x * z - q * y, u * y * z + q * x, u * z * z + c}, n = new double[9]; for (int i = 0; i < 3; i++) for (int e = 0; e < 3; e++) for (int j = 0; j < 3; j++) n[i * 3 + e] += m[i * 3 + j] * r[j * 3 + e]; r = n;
        }
        double yaw() { return Math.atan2(r[2], r[8]); } double speed() { return Math.hypot(vx, vz); }
        double[] winch() { return new double[]{p[0] + r[0] * wx + r[2] * wz, p[2] + r[6] * wx + r[8] * wz}; }
        /** The order is given, as in ShipControl. Gives the ticks until the iron bites. */
        int letGo() {
            double way = speed(), fx = r[2], fz = r[8], l = Math.hypot(fx, fz), sx = r[0] * flip, sz = r[6] * flip; fx /= l; fz /= l; double[] w = winch(); double side, lead; int fall; if (!old) { double aft = Math.max(0, -wz); w[0] += fx * aft; w[1] += fz * aft; }
            if (old) { fall = 30; side = Math.min(9, 1.5 + 1.2 * way); lead = way * (.8 + fall / 20.); b.length = Math.min(16, 6 + 1.4 * way); b.grip = hold * winches * quick * quick; } else { fall = 5; side = Cable.side(way, s.len); lead = way * fall / 20.; a.length = side; a.longest = Cable.longest(a.top(), s.len); a.hold = Cable.hold(hold, winches); }
            a.ironX = b.ironX = ironX = w[0] + sx * side + fx * lead; a.ironZ = b.ironZ = ironZ = w[1] + sz * side + fz * lead; return fall;
        }
        void bite(boolean on) { a.cable = b.cable = on; if (on) { a.winchX = b.winchX = wx; a.winchY = b.winchY = 1; a.winchZ = b.winchZ = wz; } }
        void crew() { if (old) { if (Math.abs(b.ahead) < .8 && b.tension < 40 && b.length > 6) b.length -= .04; } else if (a.cable && speed() < .8 && a.slack > .3) a.length -= Math.min(.1, a.slack); }
        void cruise() { sails(true); for (int i = 0; i < 4800; i++) step(); }
    }
    static final int SUB = 2; static double turn(double a, double b) { return Math.atan2(Math.sin(a - b), Math.cos(a - b)); }
    static String[] halt(boolean old, Ship s, double quick, double at, int winches, double hold) {
        Run x = new Run(old, s, quick, at); x.winches = winches; x.hold = hold; x.cruise(); double v0 = x.speed(); x.sails(false); double[] p0 = x.p.clone(); int fall = x.letGo(); double hard = 0, rest = -1, far = 0, back = 0, lean = 0, felt = -1, drift = 0; double[] home = null; double vx = x.vx, vz = x.vz;
        Run free = new Run(old, s, quick, at); free.cruise(); free.sails(false);
        for (int i = 0; i < 2400; i++) { if (i == fall * SUB) x.bite(true); x.wave = free.wave = .6 * Math.min(1, i / 200.); x.step(); free.step(); if (i % SUB == 0) x.crew();
            hard = Math.max(hard, Math.hypot(x.vx - vx, x.vz - vz) / DT); vx = x.vx; vz = x.vz; lean = Math.max(lean, Math.toDegrees(x.tilt)); if (felt < 0 && Math.hypot(free.vx - x.vx, free.vz - x.vz) + 3 * Math.abs(x.wy - free.wy) > .1) felt = (i + 1) * DT;
            double d = Math.hypot(x.p[0] - p0[0], x.p[2] - p0[2]); far = Math.max(far, d); if (x.speed() > .5) { rest = -1; home = null; } else if (rest < 0) { rest = (i + 1) * DT; home = x.p.clone(); } if (home != null) drift = Math.max(drift, Math.hypot(x.p[0] - home[0], x.p[2] - home[2])); back = far - d; }
        return new String[]{f(v0), felt < 0 ? "never" : String.format(Locale.ROOT, "%.2f", felt), rest < 0 ? ">60" : f(rest), f(far), f(far / s.len), f(hard), f(back), f(drift), f(lean)};
    }
    static String[] swing(boolean old, Ship s, double quick, double at, int winches) {
        Run x = new Run(old, s, quick, at); x.winches = winches; x.cruise(); double v0 = x.speed(), yaw = x.yaw(), turned = 0, hard = 0, tip = 0, lean = 0, slow = 1e9, t90 = -1, vx = x.vx, vz = x.vz; int fall = x.letGo(); double ix = x.ironX, iz = x.ironZ;
        for (int i = 0; i < 400 + fall * SUB; i++) { if (i == fall * SUB) x.bite(true); x.step(); if (i % SUB == 0) x.crew(); turned += turn(x.yaw(), yaw); yaw = x.yaw(); if (t90 < 0 && Math.abs(turned) > Math.PI / 2) t90 = (i + 1) * DT; hard = Math.max(hard, Math.hypot(x.vx - vx, x.vz - vz) / DT); vx = x.vx; vz = x.vz; tip = Math.max(tip, x.wy * x.wy * s.len / 2); lean = Math.max(lean, Math.toDegrees(x.tilt)); slow = Math.min(slow, x.speed()); }
        double R = Math.abs(x.wy) > .02 ? x.speed() / Math.abs(x.wy) : 999, slid = Math.hypot(x.ironX - ix, x.ironZ - iz);
        x = new Run(old, s, quick, at); x.winches = winches; x.cruise(); yaw = x.yaw(); double q = 0; fall = x.letGo(); for (int i = 0; i < 1000 && Math.abs(q) < 1.25; i++) { if (i == fall * SUB) x.bite(true); x.step(); q += turn(x.yaw(), yaw); yaw = x.yaw(); } boolean round = Math.abs(q) >= 1.25; double vr = x.speed(), yr = q; x.bite(false); for (int k = 0; k < 120; k++) { x.step(); q += turn(x.yaw(), yaw); yaw = x.yaw(); }
        double skid = Math.toDegrees(Math.abs(turn(Math.atan2(x.vx, x.vz), yaw)));
        return new String[]{f(v0), f(Math.toDegrees(Math.abs(turned))), t90 < 0 ? ">10" : f(t90), R > 500 ? "-" : f(R), f(slid), f(hard), f(tip), f(lean), f(slow), round ? f(vr) + "/" + f(x.speed()) : "-", round ? f(Math.toDegrees(Math.abs(q - yr))) : "-", round ? f(skid) : "-"};
    }
    static String storm(boolean old, Ship s) {
        Run x = new Run(old, s, 1, 0); int fall = x.letGo(); for (int i = 0; i < fall * SUB; i++) x.step(); x.bite(true); x.wave = 5; for (int i = 0; i < 1200; i++) x.step(); double[] p = x.p.clone(); double far = 0; for (int i = 0; i < 40 * 3600; i++) { x.step(); if (i % SUB == 0) x.crew(); far = Math.max(far, Math.hypot(x.p[0] - p[0], x.p[2] - p[2])); } p = x.p.clone(); for (int i = 0; i < 40 * 600; i++) { if (old) x.b.vx += .5 * DT; else x.a.vx += .5 * DT; x.step(); } return f(far) + " / " + f(Math.hypot(x.p[0] - p[0], x.p[2] - p[2]));
    }
    static void held(Run x, double cap) { double v = Math.hypot(x.a.vx, x.a.vz); if (v > cap) { x.a.vx *= cap / v; x.a.vz *= cap / v; } }
    /** Let go, ten seconds round, raised, and let go again after six ticks: how many ticks until she feels it again, for a winch on the side she turns to and on the other. */
    static String again(Ship s, double quick, double at, int port, double cap) { // cap: the sea ahead is not there yet and lets her go no faster
        Run x = new Run(false, s, quick, at); x.cruise(); int fall = x.letGo(); for (int i = 0; i < 400; i++) { if (i == fall * SUB) x.bite(true); x.step(); held(x, cap); } double spin = Math.toDegrees(x.wy), v = x.speed(); x.bite(false); for (int i = 0; i < 6 * SUB; i++) x.step(); held(x, cap); if (port < 0) x.wx = -x.wx; x.flip = port; x.letGo(); int first = -1, most = 0, quiet = 0; double turned = 0, yaw = x.yaw(), hard = 0;
        for (int i = 0; i < 400; i++) { if (i == fall * SUB) x.bite(true); x.step(); held(x, cap); turned += turn(x.yaw(), yaw); yaw = x.yaw(); if (i >= fall * SUB) { if (x.tension > 0) { if (first < 0) first = (i + 1) / SUB; quiet = 0; } else most = Math.max(most, ++quiet); hard = Math.max(hard, x.tension / s.mass); } }
        return s.name + ", " + f((quick - 1) / .025) + " papers" + (port < 0 ? ", other side" : "") + ": " + f(v) + " blocks a second, " + f(spin) + " degrees a second; pull again after " + first + " ticks, longest without " + most / SUB + ", hardest " + f(hard) + ", turned " + f(Math.toDegrees(turned)) + " in 10 s";
    }
    static void row(String n, String[] o, String[] w) { StringBuilder b = new StringBuilder("| " + n); for (int i = 0; i < o.length; i++) b.append(" | ").append(i == 0 ? w[i] : o[i] + " → " + w[i]); System.out.println(b + " |"); }
    public static void main(String[] a) {
        if (a.length > 0 && a[0].equals("again")) { for (Ship s : new Ship[]{SHIPS[0], SHIPS[1], SHIPS[4], SHIPS[5], new Ship("test ship", 15, 7, 3, 75, 40)}) for (double q : new double[]{1, 3.5}) for (double at : new double[]{.3, -.9}) for (int o : new int[]{1, -1}) System.out.println((at > 0 ? "forward " : "aft     ") + again(s, q, at, o, 1e9) + (q > 1 ? "\n        where the sea holds her at 12: " + again(s, q, at, o, 12) : "")); return; }
        double[] ats = {0, .7, -.7}; String[] where = {"amidships", "at the bow", "at the stern"}; boolean all = a.length > 0;
        for (int w = 0; w < (all ? 3 : 1); w++) { System.out.println("\nSAILS FURLED, winch " + where[w] + "\n| ship, papers | speed | first felt s | at rest after s | run | run in lengths | hardest slowing | runs back | wanders | lean |"); for (Ship s : SHIPS) for (int n : new int[]{0, 100}) row(s.name + ", " + n, halt(true, s, 1 + .025 * n, ats[w], 1, 250), halt(false, s, 1 + .025 * n, ats[w], 1, 250)); }
        for (int w = 0; w < (all ? 3 : 1); w++) { System.out.println("\nSAILS OPEN, winch " + where[w] + "\n| ship, papers | speed | turned in 10 s | quarter turn after s | radius | iron slid | hardest pull | at her ends | lean | slowest | raised: speed then/3 s on | turns on by | skids |"); for (Ship s : SHIPS) for (int n : new int[]{0, 100}) row(s.name + ", " + n, swing(true, s, 1 + .025 * n, ats[w], 1), swing(false, s, 1 + .025 * n, ats[w], 1)); }
        if (all) { System.out.println("\nSETTING AND WINCHES, new rule, furled, 100 papers: at rest after s / run"); for (Ship s : new Ship[]{SHIPS[0], SHIPS[4]}) { StringBuilder b = new StringBuilder(s.name); for (double h : new double[]{100, 250, 500, 1000}) { String[] q = halt(false, s, 3.5, 0, 1, h); b.append("; setting ").append(h).append(" ").append(q[2]).append("/").append(q[3]); } for (int k : new int[]{2, 4}) { String[] q = halt(false, s, 3.5, 0, k, 250); b.append("; ").append(k).append(" winches ").append(q[2]).append("/").append(q[3]); } System.out.println(b); }
            System.out.println("\nAN HOUR OF STORM: drift / after ten more minutes of a steady pull"); for (Ship s : SHIPS) System.out.println("| " + s.name + " | " + storm(true, s) + " → " + storm(false, s) + " |"); }
    }
}
