import com.raftime.endlessocean.ship.Knock;
import java.util.*;

/** What knocks on ground cost a hull, the rule of 2.1.0 against this one: tools/ships/knock.sh. Hulls of planks as ClientDemo.boat builds them. */
public class KnockSim {
    static double half(double u, double w) { return w * (u < .15 ? .72 + u * 1.87 : u < .6 ? 1 : Math.sqrt(Math.max(0, 1 - Math.pow((u - .6) / .44, 2)))); }
    record P(int x, int y, int z) { double to(double a, double b, double c) { return Math.sqrt((x - a) * (x - a) + (y - b) * (y - b) + (z - c) * (z - c)); } }
    static final class Hull {
        final Map<P, Double> worn = new HashMap<>(); final int len, wide, walls; final double mass; int gave, broken, floor; double last = -1e9;
        Hull(int len, int wide, int walls, double mass) {
            this.len = len; this.wide = wide; this.walls = walls; this.mass = mass; Set<Long> in = new HashSet<>(); int z0 = -(len / 2); for (int z = 0; z < len; z++) { int h = (int) Math.round(half((z + .5) / len, wide / 2.) - .5); for (int x = -h; x <= h; x++) in.add((long) x * 1000 + z0 + z); }
            for (long k : in) { int x = (int) Math.round(k / 1000.), z = (int) (k - x * 1000L); boolean edge = !in.contains(k + 1) || !in.contains(k - 1) || !in.contains(k + 1000) || !in.contains(k - 1000); worn.put(new P(x, 0, z), 0.); if (edge) for (int y = 1; y <= walls; y++) worn.put(new P(x, y, z), 0.); else if (!(Math.abs(x) <= 1 && Math.abs(z) <= 1)) worn.put(new P(x, walls - 1, z), 0.); }
        }
        /** ShipDurability.leading */
        P leading(double dx, double dz) { for (double t = Math.max(len, wide) + 2; t > 0; t -= .5) for (int y = 0; y <= walls; y++) { P p = new P((int) Math.floor(.5 + dx * t), y, (int) Math.floor(.5 + dz * t)); if (worn.containsKey(p)) return p; } return new P(0, 0, 0); }
        /** One knock, this fast, from this side (0 is right ahead). Gives how many blocks it broke. */
        int knock(double speed, double from, boolean now, double at) {
            double blow = speed * mass, soft = 3, full = Math.max(0, Math.min(1, (speed - soft) / 2)); int most = now ? Knock.most(speed, blow, soft) : full > 0 ? (int) Math.min(40, 5 + blow / 60) : 0; if (now) { if (at - last > Knock.APART / 20.) gave = 0; last = at; most -= gave; }
            P c = leading(Math.sin(from), Math.cos(from)); if (most <= 0) { for (P p : List.copyOf(worn.keySet())) if (p.to(c.x, c.y, c.z) <= 1.2) worn.put(p, Math.max(worn.get(p), Math.min(25, worn.get(p) + 4 + 3 * speed))); return 0; }
            double R = now ? Knock.radius(blow) : Math.min(4.5, 2 + Math.sqrt(blow) / 25), F = now ? Knock.force(speed, blow, soft) : (8 + 6 * Math.sqrt(blow)) * full; List<P> hit = new ArrayList<>(); for (P p : worn.keySet()) if (p.to(c.x, c.y, c.z) <= R) hit.add(p); hit.sort(Comparator.comparingDouble((P p) -> p.to(c.x, c.y, c.z)).thenComparing(P::y).thenComparing(P::x).thenComparing(P::z)); int n = 0;
            for (P p : hit.subList(0, Math.min(most, hit.size()))) { double w = worn.get(p) + F * Math.max(.15, 1 - p.to(c.x, c.y, c.z) / (R + .5)); if (w >= 50) { worn.remove(p); n++; if (p.y == 0) floor++; } else worn.put(p, w); } gave += n; broken += n; return n;
        }
    }
    static Hull hull(int k) { return k == 0 ? new Hull(9, 5, 2, 45) : k == 1 ? new Hull(15, 7, 3, 146) : new Hull(28, 13, 5, 420); }
    static final String[] NAMES = {"small", "medium", "large"};
    static String one(int k, double v, double deg) { Hull a = hull(k), b = hull(k); double s = v * Math.sin(Math.toRadians(deg)), f = Math.toRadians(90 - deg); a.knock(s, f, false, 0); b.knock(s, f, true, 0); return a.broken + " (" + a.floor + ") → " + b.broken + " (" + b.floor + ")"; }
    /** A minute along a reef: a knock every second or three, each from ahead to abeam of one side, the reef met at 10 to 50 degrees. Mean of many. */
    static String reef(int k, double v, int seconds) { double[] n = new double[4]; int most = 0, runs = 200; for (int r = 0; r < runs; r++) { Random q = new Random(r); Hull a = hull(k), b = hull(k); for (double t = 0; t < seconds; t += 1 + 2 * q.nextDouble()) { double deg = 10 + 40 * q.nextDouble(), s = v * Math.sin(Math.toRadians(deg)), f = Math.toRadians(90 - deg); a.knock(s, f, false, t); b.knock(s, f, true, t); } n[0] += a.broken; n[1] += a.floor; n[2] += b.broken; n[3] += b.floor; most = Math.max(most, b.broken); } return String.format(Locale.ROOT, "%.0f (%.0f) → %.1f (%.1f), at most %d", n[0] / runs, n[1] / runs, n[2] / runs, n[3] / runs, most); }
    public static void main(String[] a) {
        System.out.println("ONE KNOCK, blocks broken (of them in the floor), 2.1.0 → now\n| hull, angle | 3.5 | 4 | 5 | 6 | 7 | 8 | 10 |"); for (int k = 0; k < 3; k++) for (double deg : new double[]{90, 45, 25}) { StringBuilder s = new StringBuilder("| " + NAMES[k] + ", " + (int) deg + " degrees"); for (double v : new double[]{3.5, 4, 5, 6, 7, 8, 10}) s.append(" | ").append(one(k, v, deg)); System.out.println(s + " |"); }
        System.out.println("\nALONG A REEF, a knock every one to three seconds\n| hull, time | 5 | 8 | 12 |"); for (int k = 0; k < 3; k++) for (int t : new int[]{20, 60}) System.out.println("| " + NAMES[k] + ", " + t + " s | " + reef(k, 5, t) + " | " + reef(k, 8, t) + " | " + reef(k, 12, t) + " |");
    }
}
