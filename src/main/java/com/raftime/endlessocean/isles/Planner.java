package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.Layout.Kind;
import java.util.*;
import java.util.stream.Collectors;
import static com.raftime.endlessocean.isles.Noise.mix;

/**
 * Decides what stands on a place, after the chart has decided that there is one. A pure function of the world seed, the place, the layouts this world knows and the
 * layouts kept from earlier versions (pins): no order of visits, no thread and no restart changes an answer. It never moves, adds or removes a place.
 */
final class Planner {
    /** One ordinary place in twelve carries a trial, whichever kinds of trial there are. */
    static final double TRIAL = 1 / 12.;
    /** Part of the smallest places that become skerries once all twenty exist, and how often a place of a class shows an extreme skyline: together about one island in a hundred. */
    private static final double SKERRY = .22, RARE_LARGE = .03, RARE_GRAND = .08, RARE_ELSE = .003;
    /** Islands with a village come up this many times as often as by mere number of designs, whichever and however many a class has. */
    private static final double PEOPLE = 4 / 3.;
    /** Part of the medium places far out that carry the market: with 29 places of a hundred of that kind about one in forty of all. */
    private static final double MARKET = 1 / 11.7; private static final int MARKET_NEAR = 2500;
    /** Open sea kept between two shores, and how far a shore may lie outside the place's old bounds where there is more sea than that. */
    static final int SEA_BETWEEN = 354, SLACK = 45, SLOPE = 48; private static final int NEIGHBOURS = 2600, DECK = 14000, FAR_TRIALS = 5000, SAFE = 1000;

    private final Atlas atlas; private final long seed; final Layouts all; final boolean legacy; final Set<String> known; final Map<String, String> pins; private final Map<String, String> forced = new HashMap<>();
    private final EnumMap<Kind, List<Layout>> pool = new EnumMap<>(Kind.class); private final Map<Integer, Layout> newest = new HashMap<>(); private volatile Map<Isle, Layout> deck;
    /** Per layout, see share(): asked for with every choice. */ private final Map<Layout, Double> shares = new IdentityHashMap<>();

    /** known = keys this world may use; null = a world of 2.0, where every place carries the design it was made for. */
    Planner(Atlas a, Layouts all, Collection<String> known, Map<String, String> pins) { this(a, all, known, pins, Ledger.RULE); }
    /** rule = of which release the lists of villages and of let-go designs are, see Layouts.peopled. */
    Planner(Atlas a, Layouts all, Collection<String> known, Map<String, String> pins, int rule) {
        people = Layouts.peopled(rule); retired = Layouts.retired(rule);
        atlas = a; seed = mix(a.seed, 0x2101, 77); this.all = all; legacy = known == null; this.known = legacy ? Set.of() : Set.copyOf(known); this.pins = Map.copyOf(pins);
        for (Layout l : all.all()) if (l.no() > 0 && (l.gen() == 1 && (legacy || !retired.contains(l.no())) || this.known.contains(l.key()))) newest.merge(l.no(), l, (x, y) -> x.gen() >= y.gen() ? x : y);
        for (Kind k : Kind.values()) pool.put(k, newest.values().stream().filter(l -> l.kind() == k).filter(l -> l.no() != Layouts.MARKET).sorted(Comparator.comparingInt(Layout::no)).toList());
        for (Layout l : all.all()) shares.put(l, share(l));
        String f = System.getProperty("endlessocean.layout", ""); if (!f.isBlank() && !legacy) for (String key : f.split(",")) force(key.trim());
    }
    /** For tests: the nearest free place a layout fits on gets it. */
    private void force(String key) {
        Layout l = all.get(key); if (l == null) { Isles.LOG.warn("[Isles] no layout is called {}", key); return; } if (l.kind() == Kind.PORTAL) { if (atlas.temple() != null && !pins.containsKey(atlas.temple().id())) forced.put(atlas.temple().id(), key); return; }
        if (l.kind() == Kind.NETHER) { atlas.near(0, 0, 30000).stream().filter(i -> i != atlas.start() && i.place.name().equalsIgnoreCase(l.key()) && !pins.containsKey(i.id())).min(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))).ifPresent(i -> { forced.put(i.id(), key); Isles.LOG.info("[Isles] {} stands at {} {} in the Nether for a test", key, i.x, i.z); }); return; } // only on a place of its own kind, and those are only there
        boolean grand = l.kind() == Kind.GRAND;
        atlas.near(0, 0, 30000).stream().filter(i -> !special(i) && !pins.containsKey(i.id()) && !forced.containsKey(i.id()) && (i.place.group == 3) == grand && fits(i, l)).min(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))).ifPresentOrElse(i -> { forced.put(i.id(), key); Isles.LOG.info("[Isles] {} stands at {} {} for a test", key, i.x, i.z); }, () -> Isles.LOG.warn("[Isles] no place fits {}", key));
    }

    private final Set<Integer> people, retired; private boolean lives(Layout l) { return l.gen() > 1 && people.contains(l.no()); }

    // ------------------------------------------------------------ the decision
    Layout choose(Isle i) {
        Layout own = own(i), l; String pin = pins.get(i.id()); if (pin == null) pin = forced.get(i.id());
        if (pin != null) { l = all.get(pin); if (l != null) return l; Isles.LOG.warn("[Isles] {} was drawn as {}, which this version does not know", i.id(), pin); return own; }
        if (legacy || i.place == IsleType.PROVING_GROUND || i.place == IsleType.SETTLEMENT_GROUND) return own;
        if (i == atlas.temple()) return ranked(i, pool.get(Kind.PORTAL).stream().filter(q -> fits(i, q)).toList(), 4).stream().findFirst().orElse(own);
        if (i == atlas.start() || i.place.group > 5) { l = newest.get(own.no()); return l != null ? l : home(i, own); }
        if (trial(i)) return kindOfTrial(i, own);
        if (market(i)) return newest.get(Layouts.MARKET);
        Kind k = kind(i); List<Layout> ok = pool.get(k).stream().filter(q -> fits(i, q)).toList(); boolean haven = atlas.haven(i) && ok.stream().anyMatch(q -> lives(q) && !q.rare()); if (haven) ok = ok.stream().filter(q -> lives(q) && !q.rare()).toList(); boolean rare = roll(i, 5) < rare(k) && ok.stream().anyMatch(Layout::rare); List<Layout> set = ok.stream().filter(q -> q.rare() == rare).toList(); if (set.isEmpty()) set = ok; if (set.isEmpty()) return home(i, own);
        double f = set.stream().filter(this::lives).count() / (double) set.size(), more = Math.min(Math.max(f, .9), f * PEOPLE); if (f > 0 && f < 1 && roll(i, 7) < (more - f) / (1 - f)) set = set.stream().filter(this::lives).toList();
        Set<Integer> taken = new HashSet<>(); for (Isle n : elders(i, NEIGHBOURS)) if (!trial(n) && kind(n) == k) taken.add(n.plan().no()); List<Layout> r = ranked(i, set, 6);
        for (Layout q : r) if (!taken.contains(q.no())) return q; return r.get(0);
    }
    /** The design a place was made for. */
    Layout own(Isle i) { return all.get("old/" + i.place.name().toLowerCase(Locale.ROOT)); }
    /** Something that surely fits: its own design, or for the place of an old temple the smallest island. */
    private Layout home(Isle i, Layout own) { if (retired.contains(own.no())) return ranked(i, pool.get(own.kind() == Kind.NETHER ? Kind.NETHER : Kind.LARGE).stream().filter(q -> !q.rare() && fits(i, q)).toList(), 6).stream().findFirst().orElse(own); return own.kind() != Kind.TRIAL ? own : pool.get(Kind.SMALL).stream().min(Comparator.comparingInt(Layout::span)).orElse(own); }
    private boolean special(Isle i) { return i == atlas.start() || i == atlas.temple() || i.place.group > 5; }
    private static double rare(Kind k) { return k == Kind.LARGE ? RARE_LARGE : k == Kind.GRAND ? RARE_GRAND : RARE_ELSE; }
    /**
     * The market never takes the place of the start, a trial or the first village. The one everybody can count on stands on the nearest medium place (a large one, if there is no other
     * within 2,500 blocks) that nobody has seen, or where an earlier session already put it; farther out it comes by lot.
     */
    private boolean market(Isle i) {
        Layout m = newest.get(Layouts.MARKET); if (m == null || atlas.sea.allSurface() || atlas.start() == null || !stall(i, m)) return false; if (i.place.group == 1 && Math.hypot(i.x, i.z) > MARKET_NEAR && roll(i, 8) < MARKET) return true; return i == certain(m);
    }
    private boolean stall(Isle i, Layout m) { return (i.place.group == 1 || i.place.group == 2 && !atlas.haven(i)) && !special(i) && !trial(i) && (m.key().equals(pins.getOrDefault(i.id(), m.key())) && !forced.containsKey(i.id())) && fits(i, m); }
    private volatile Isle sure;
    private Isle certain(Layout m) {
        Isle s = sure; if (s != null) return s; for (int far = MARKET_NEAR, g = 1; far < 41000; far = g == 2 ? far * 2 : far, g = 3 - g) { int group = g; s = atlas.near(0, 0, far).stream().filter(i -> i.place.group == group && stall(i, m)).min(Comparator.comparingDouble((Isle i) -> Math.hypot(i.x, i.z)).thenComparing(Isle::id)).orElse(null); if (s != null) return sure = s; } return null;
    }
    /** Class of an ordinary place. The places of the old temples are of the small class now. */
    Kind kind(Isle i) { return switch (i.place.group) { case 1 -> Kind.MEDIUM; case 2 -> Kind.LARGE; case 3 -> Kind.GRAND; default -> roll(i, 3) < SKERRY * Math.min(1, pool.get(Kind.SKERRY).size() / 12.) ? Kind.SKERRY : Kind.SMALL; }; }

    // ------------------------------------------------------------ trials
    /** Why a place takes no part in the draw for trials, or null when it does. */
    String barred(Isle i) {
        if (i == atlas.start()) return "start"; if (i == atlas.temple()) return "end portal"; if (i.place.group > 5) return "other"; if (i.place.group == 3) return "grand, kept for great structures"; if (Math.hypot(i.x, i.z) < SAFE) return "within 1,000 blocks of the start";
        return pool.get(Kind.TRIAL).stream().anyMatch(q -> fits(i, q)) ? null : "no trial fits";
    }
    boolean trial(Isle i) {
        String p = pins.get(i.id()); if (p == null) p = forced.get(i.id()); if (p != null) { Layout l = all.get(p); return l != null && l.kind() == Kind.TRIAL; }
        return legacy ? i.place.group == 4 || i.place.group == 5 : roll(i, 1) < TRIAL && barred(i) == null;
    }
    /** Near the start the kinds are dealt out from the middle outward, so that every kind comes up before any comes twice too often; farther out by lot, unlike the trials around. */
    private Layout kindOfTrial(Isle i, Layout own) {
        Map<Isle, Layout> d = deck; if (d == null) deck = d = deal(); Layout l = d.get(i); if (l != null) return l;
        List<Layout> r = ranked(i, pool.get(Kind.TRIAL).stream().filter(q -> fits(i, q)).toList(), 2); Set<Integer> taken = new HashSet<>(); for (Isle n : elders(i, FAR_TRIALS)) if (trial(n)) taken.add(n.plan().no());
        for (Layout q : r) if (!taken.contains(q.no())) return q; return r.isEmpty() ? own : r.get(0);
    }
    private Map<Isle, Layout> deal() {
        Map<Isle, Layout> d = new IdentityHashMap<>(); Map<Integer, Integer> used = new HashMap<>(); List<Isle> t = atlas.near(0, 0, DECK).stream().filter(this::trial).sorted(Comparator.comparingDouble((Isle i) -> Math.hypot(i.x, i.z)).thenComparing(Isle::id)).toList();
        for (Isle i : t) { String p = pins.getOrDefault(i.id(), forced.get(i.id())); Layout l = p != null ? all.get(p) : null;
            if (l == null) { int n = used.values().stream().mapToInt(Integer::intValue).sum() / Math.max(1, pool.get(Kind.TRIAL).size()); l = pool.get(Kind.TRIAL).stream().filter(q -> fits(i, q)).min(Comparator.comparingInt((Layout q) -> used.getOrDefault(q.no(), 0)).thenComparingLong(q -> mix(seed + 9, q.no(), n))).orElse(null); }
            if (l == null) continue; used.merge(l.no(), 1, Integer::sum); d.put(i, l); }
        return d;
    }

    // ------------------------------------------------------------ room and lots
    /** How far a shore may reach beyond the old bounds of the place on every side: never so far that two shores come closer than SEA_BETWEEN, whatever the neighbour carries. */
    int slack(Isle i) { int s = i.slack; if (s >= 0) return s; double gap = 1e9; for (Isle n : atlas.near(i.x, i.z, 1700)) if (n != i) gap = Math.min(gap, Math.hypot(n.x - i.x, n.z - i.z) - i.place.size / 2. - n.place.size / 2.); return i.slack = Math.max(0, Math.min(SLACK, (int) ((gap - SEA_BETWEEN * atlas.grid().k()) / 2))); }
    boolean fits(Isle i, Layout l) { int room = i.place.size + 2 * slack(i); return l.span() <= i.place.size || l.span() <= room && l.size() <= room + SLOPE; }
    private double roll(Isle i, int stream) { return (mix(seed + stream, i.x, i.z) >>> 11) * 0x1.0p-53; }
    /** A lot for every layout. Those that fit on few places of their class get a better one, so that each has its chance somewhere. */
    private List<Layout> ranked(Isle i, List<Layout> set, int stream) {
        Map<Layout, Double> lot = new IdentityHashMap<>(); for (Layout l : set) lot.put(l, -Math.log(1 - (mix(seed + stream, mix(7, i.x, i.z), l.no()) >>> 11) * 0x1.0p-53) * shares.get(l)); return set.stream().sorted(Comparator.comparingDouble(lot::get)).collect(Collectors.toList());
    }
    private static double share(Layout l) { if (l.kind() == Kind.PORTAL) return 1; int[] g = switch (l.kind()) { case MEDIUM -> new int[]{1}; case LARGE -> new int[]{2}; case GRAND -> new int[]{3}; case TRIAL -> new int[]{0, 1, 2, 4, 5}; default -> new int[]{0, 4, 5}; }; int n = 0, ok = 0; for (int q : g) for (IsleType t : IsleType.GROUPS[q]) { n++; if (l.span() <= t.size + 2 * SLACK) ok++; } return Math.max(.1, ok / (double) Math.max(1, n)); }
    /** Neighbours that choose first. The order is fixed by lot, so asking them can never lead back here. */
    private List<Isle> elders(Isle i, int reach) { List<Isle> l = new ArrayList<>(); for (Isle n : atlas.near(i.x, i.z, reach)) if (n != i && !special(n) && (turn(n) > turn(i) || turn(n) == turn(i) && n.id().compareTo(i.id()) > 0)) l.add(n); return l; }
    private long turn(Isle i) { return mix(seed + 8, i.x, i.z); }
}
