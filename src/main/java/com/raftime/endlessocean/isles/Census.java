package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.Layout.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * Counts what the charts of many worlds carry: share of trials with its denominator, how often every layout turns up, how close shores come and how many likes stand side by side.
 * Draws nothing. tools/isles/chart.sh runs it without Minecraft; PlaceTest runs it on a server.
 */
public final class Census {
    private Census() {}
    /** Seeds of the parity test and their fingerprints: chart of all places within 30,000 blocks as 2.0.0-beta.5 (188dfbd) makes it. */
    public static long seed(int n) { return n * 7919L * 1000003L; }
    public static long fingerprint(Atlas a) { List<Isle> l = a.near(0, 0, 30000); l.sort(Comparator.comparingInt((Isle i) -> i.x).thenComparingInt(i -> i.z)); long h = 7; for (Isle i : l) h = Noise.mix(h, i.x * 31L + i.id().hashCode(), i.z * 17L + i.seed); return h; }

    /** The whole register as if every design were finished: shapes of the plan, empty drawings. */
    static Layouts promised(Path register) throws Exception {
        List<Layout> l = new ArrayList<>(Layouts.old()); Map<String, Kind> k = Map.of("skerry", Kind.SKERRY, "small", Kind.SMALL, "medium", Kind.MEDIUM, "large", Kind.LARGE, "grand", Kind.GRAND, "trial", Kind.TRIAL, "end", Kind.PORTAL, "nether", Kind.NETHER);
        Matcher m = Pattern.compile("\"no\":\\s*(\\d+),\\s*\"key\":\\s*\"(\\w+)\".*?\"kind\":\\s*\"(\\w+)\",\\s*\"span\":\\s*(\\d+),\\s*\"setting\":\\s*\"(\\w+)\"", Pattern.DOTALL).matcher(Files.readString(register));
        while (m.find()) { int no = Integer.parseInt(m.group(1)), span = Integer.parseInt(m.group(4)); Layout q = Layouts.of(no, m.group(2), span, span + Planner.SLOPE, k.get(m.group(3)), Setting.valueOf(m.group(5).toUpperCase(Locale.ROOT)), s -> null); l.add(RARE.contains(no) ? q.withRare() : q); }
        return new Layouts(l);
    }
    /** What a sample would look like with these as the extreme skylines; the real choice is made in Layouts. */
    private static final Set<Integer> RARE = Set.of(80, 85, 95, 97, 99);

    public record Count(int places, int eligible, int trials, int alike, double least, double nearest, Map<String, Integer> barred, Map<String, Integer> layouts, Map<Kind, Integer> kinds, int rare, int close, int peopled, int first, int market) {
        public double share() { return trials / (double) eligible; }
    }
    public static Count count(int seeds, int reach, Layouts all) { return count(seeds, reach, all, Sea.OVERWORLD.dense()); }
    static Count count(int seeds, int reach, Layouts all, Sea sea) {
        int places = 0, eligible = 0, trials = 0, alike = 0, rare = 0, close = 0, people = 0, first = 0, market = 0; double least = 1e9, sum = 0; Map<String, Integer> barred = new TreeMap<>(), layouts = new TreeMap<>(); Map<Kind, Integer> kinds = new EnumMap<>(Kind.class);
        for (int s = 0; s < seeds; s++) {
            Atlas a = new Atlas(seed(s), sea); a.planner = new Planner(a, all, all.keys(), Map.of());
            double far = 1e9, stall = 1e9;
            for (Isle i : a.near(0, 0, reach)) {
                String why = a.planner.barred(i); if (i != a.start() && i != a.temple()) places++; Layout l = i.plan(); if (why == null) eligible++; else barred.merge(why, 1, Integer::sum); if (i.trial()) trials++; layouts.merge(String.format("%03d %s", l.no(), l.key()), 1, Integer::sum); kinds.merge(l.kind(), 1, Integer::sum); if (l.rare()) rare++; if (l.no() == Layouts.MARKET) stall = Math.min(stall, Math.hypot(i.x, i.z)); if (l.peopled()) { people++; far = Math.min(far, Math.hypot(i.x, i.z)); }
                double near = 1e9; boolean twin = false, two = false; for (Isle n : a.near(i.x, i.z, 2600)) if (n != i) { double d = Math.hypot(n.x - i.x, n.z - i.z); near = Math.min(near, d - i.radius() - n.radius()); twin |= n.plan().no() == l.no(); two |= i.trial() && n.trial() && d < 1500; } least = Math.min(least, near); sum += near; if (twin) alike++; if (two) close++;
            } if (far <= 1500) first++; if (stall <= 2500) market++;
        }
        return new Count(places, eligible, trials, alike, least, sum / Math.max(1, places), barred, layouts, kinds, rare, close, people, first, market);
    }
    /** seeds, reach in blocks and, to see the finished register, the path of register.json. */
    public static void main(String[] a) throws Exception {
        Layouts all = a.length > 2 ? promised(Path.of(a[2])) : Layouts.game(); long t = System.nanoTime(); Count c = count(Integer.parseInt(a[0]), Integer.parseInt(a[1]), all, Boolean.getBoolean("old") ? Sea.OVERWORLD : Sea.OVERWORLD.dense());
        System.out.printf(Locale.ROOT, "%d places on %s charts within %s blocks, %d eligible, %d trials = %.2f%% of the eligible, %.2f%% of all; not eligible %s%n", c.places, a[0], a[1], c.eligible, c.trials, 100 * c.share(), 100. * c.trials / c.places, c.barred);
        System.out.printf(Locale.ROOT, "classes %s, extreme skylines %d (%.2f%%), islands with a twin within 2,600 blocks %d, trials with another within 1,500 %d; shore to shore: least %.0f, nearest on average %.0f; %d ms%n", c.kinds, c.rare, 100. * c.rare / c.places, c.alike, c.close, c.least, c.nearest, (System.nanoTime() - t) / 1000000);
        System.out.printf(Locale.ROOT, "with a village of their own %d = %.2f%% of all places; within 1,500 blocks of the start on %d of %s charts%n", c.peopled, 100. * c.peopled / c.places, c.first, a[0]); System.out.println("the market lies within 2,500 blocks of the start on " + c.market + " charts");
        StringBuilder b = new StringBuilder(); c.layouts.forEach((k, n) -> b.append(k).append(' ').append(n).append(b.length() - b.lastIndexOf("\n") > 150 ? "\n" : " | ")); System.out.println(b);
    }
}
