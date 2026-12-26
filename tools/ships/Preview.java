import com.raftime.endlessocean.ship.ShipPlans;
import com.raftime.endlessocean.ship.ShipPlans.*;
import java.util.*;

/** Prints a plan for preview.py and measures it: weight, draught, speed, footing, fields of fire. Run by preview.py. */
public class Preview {
    static boolean thin(String s) { return s.contains("fence") || s.contains("lantern") || s.contains("carpet") || s.contains("trapdoor") || s.contains("pressure") || s.contains("rudder") || s.contains("pane"); }
    static boolean empty(String s) { return s == null || s.contains("carpet") || s.contains("pressure"); }
    static double mass(String s) {
        if (s.contains("grand_sail")) return 1.5; if (s.contains("large_sail")) return 1; if (s.contains("medium_sail")) return .6; if (s.contains("cannon")) return 3; if (s.contains("anchor")) return 2; if (s.contains("raft_core")) return 1; if (s.contains("wool") || s.contains("carpet") || s.contains("hay")) return .25;
        if (s.contains("copper") || s.contains("iron")) return 2; return .5;
    }
    public static void main(String[] a) {
        boolean dump = a.length > 3; for (String type : a[0].split(",")) for (String level : a[1].split(",")) for (String seed : a[2].split(",")) one(ShipPlans.draw(Type.valueOf(type), Integer.parseInt(level), Long.parseLong(seed)), dump);
    }
    static void one(Plan p, boolean dump) {
        Map<P, String> b = p.blocks; if (dump) b.forEach((q, s) -> System.out.println("B " + q.x() + " " + q.y() + " " + q.z() + " " + s));
        double m = 0, pull = 0; for (String s : b.values()) { m += mass(s); if (s.endsWith("part=0]")) pull += s.contains("grand") ? 20 : s.contains("large") ? 9 : 3.5; }
        // columns as HullProfile sees them
        Map<Long, Integer> col = new HashMap<>(); for (P q : b.keySet()) if (!thin(b.get(q))) col.merge((long) q.x() << 32 ^ (q.z() & 0xffffffffL), q.y(), Math::min);
        double lo = 0, hi = 20; for (int i = 0; i < 40; i++) { double d = (lo + hi) / 2, f = 0; for (int c : col.values()) f += Math.max(0, Math.min(p.deckY + 1, d) - c); if (f < m) lo = d; else hi = d; }
        double x = Math.sqrt(pull * 123 / Math.pow(m * 2, 2 / 3.0)), v = Math.pow(Math.pow(x, -6) + Math.pow(12, -6), -1 / 6.0);
        // footing: every open place on deck, and the way between them
        Set<P> feet = new HashSet<>(); for (P q : b.keySet()) { P f = new P(q.x(), q.y() + 1, q.z()); if (!empty(b.get(q)) && empty(b.get(f)) && empty(b.get(new P(q.x(), q.y() + 2, q.z())))) feet.add(f); }
        P start = p.guns.isEmpty() ? p.helmStand : p.guns.get(0).stand(); Set<P> on = new HashSet<>(List.of(start)); ArrayDeque<P> q = new ArrayDeque<>(on);
        while (!q.isEmpty()) { P c = q.poll(); for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int h : new int[]{0, 1, -1}) { P n = new P(c.x() + d[0], c.y() + h, c.z() + d[1]); if (feet.contains(n)) { if (on.add(n)) q.add(n); break; } } }
        List<String> bad = new ArrayList<>(); if (!feet.contains(start)) bad.add("no footing at the first gun");
        for (Gun g : p.guns) { if (!on.contains(g.stand())) bad.add("gun out of reach " + g); int dx = g.side() == Side.PORT ? 1 : g.side() == Side.STARBOARD ? -1 : 0, dz = g.side() == Side.BOW ? 1 : 0; for (int i = 1; i < 14; i++) for (int h = 0; h < 2; h++) { String o = b.get(new P(g.gun().x() + dx * i, g.gun().y() + h, g.gun().z() + dz * i)); if (o != null) bad.add("gun blocked by " + o + " " + g); } }
        if (!on.contains(p.helmStand)) bad.add("helm out of reach"); if (!on.contains(p.captain)) bad.add("captain out of reach " + p.captain); long hold = on.stream().filter(f -> f.y() < p.deckY).count(); if (hold < 10) bad.add("hold out of reach " + hold); long loose = p.deck.stream().filter(f -> !on.contains(f)).count(); if (loose > 0) bad.add(loose + " deck places cut off");
        for (var c : p.chests) { boolean near = false; for (P f : on) near |= Math.abs(f.x() - c.pos().x()) + Math.abs(f.y() - c.pos().y()) + Math.abs(f.z() - c.pos().z()) <= 3; if (!near) bad.add("chest out of reach " + c); }
        System.out.printf(Locale.ROOT, "%s level %d seed %d: %d long, %d blocks, weight %.0f, draught %.1f of %d, pull %.1f, %.1f blocks/s, %d guns, %d chests, %d deck places, %d in the hold, %s%n", p.type, p.level, p.seed, p.stern + p.bow + 1, b.size(), m * 2, lo, p.deckY + 1, pull, v, p.guns.size(), p.chests.size(), p.deck.size(), hold, bad.isEmpty() ? "ok" : "BAD " + bad);
    }
}
