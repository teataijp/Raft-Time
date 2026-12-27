package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.build.*;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import java.util.*;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicBoolean;
import static com.raftime.endlessocean.isles.Noise.*;

/** One island: where it is, how it is bent, stretched and leaned, and the climate that decides which of the pack's biomes grow on it. */
public final class Isle {
    /** The kind of place the chart made here: it sets where the island lies, how much room it has and what it is called for good. What stands on it is plan(). */
    public final IsleType place; public final int x, z; /** Half the width of the place. */ final double room; final long seed;
    private volatile Layout plan; private final Atlas atlas; /** See Planner.slack. */ volatile int slack = -1;
    /** Climate targets the pack's biomes are chosen by. On huge islands they drift from place to place. */
    final double temp, humid; final int side; final boolean mushroom; private final Mood mood;
    /** What kind of country an island is, for biomes that ask for more than warmth and rain: swamps, windswept hills, high meadows. */
    enum Mood { CALM, WINDSWEPT, SWAMP, HIGHLAND }
    private final Shapes.Height shape; private final double cos, sin, sx, warp, fold, lean, lx, lz; private final boolean bite; private final double bx, bz, br;
    private volatile List<Site> sites; /** Where a creature of Ice and Fire lives (see Lairs), id empty = nowhere; null = not looked for yet. */ volatile Den den; /** See Landmarks. */ volatile List<BlockPos> marks; public record Den(String id, int x, int z, int r, boolean below) {}
    /** Set for drawn islands only; the store fills and clears baked. */
    private final IsleStore store; final Sea sea; volatile Baked baked; FutureTask<Baked> task; final AtomicBoolean wanted = new AtomicBoolean();

    /** Flat ground for a structure; room is the distance to the nearest edge or slope. */
    public record Site(int x, int z, int room) {}

    private static final double[] T = {-.72, -.3, 0, .36, .78}, H = {-.65, -.22, 0, .2, .62};

    Isle(IsleType type, int x, int z, long seed, boolean start, Atlas atlas) {
        this.atlas = atlas; sea = atlas.sea; store = atlas.store; place = type; double radius; this.x = x; this.z = z; this.seed = seed;
        RandomSource r = RandomSource.create(seed); room = radius = Shapes.u(r, type.min, type.max);
        double a = start ? 0 : Shapes.u(r, 0, Math.PI * 2); cos = Math.cos(a); sin = Math.sin(a); sx = Math.sqrt(start ? 1.05 : Shapes.u(r, 1, 1.45)); fold = Math.max(14, radius * .38);
        boolean crisp = switch (type) { case SEA_STACKS, GLACIER_SHARDS, SHATTERED_CROWN, HANGING_ISLES, SUNDERED_GEODE, THE_MAW -> true; default -> false; };
        warp = radius * Shapes.u(r, .12, .24) * (crisp ? .35 : 1); lean = Shapes.u(r, 0, .3); double la = Shapes.u(r, 0, 6.283); lx = Math.cos(la); lz = Math.sin(la);
        bite = !start && r.nextFloat() < .35f && switch (type) { case CORAL_ATOLL, TIDELANDS, SEA_STACKS, HANGING_ISLES, STEPPING_STONES, SUNDERED_GEODE -> false; default -> true; };
        double ba = Shapes.u(r, 0, 6.283), bq = Shapes.u(r, .8, 1.1) * radius; bx = bq * Math.cos(ba); bz = bq * Math.sin(ba); br = Shapes.u(r, .25, .5) * radius;
        int t = r.nextInt(5), h = r.nextInt(5); side = r.nextBoolean() ? 1 : -1;
        switch (type) { case GLACIER_SHARDS -> t = 0; case MANGROVE_MAZE -> { t = 3 + r.nextInt(2); h = 3 + r.nextInt(2); } case CORAL_ATOLL -> t = 2 + r.nextInt(3); case TERRACES -> { if (r.nextFloat() < .4f) { t = 4; h = r.nextInt(2); } } default -> {} }
        if (start) { t = 2; h = 3; }
        double q = (mix(seed, 5, 9) >>> 11) * 0x1.0p-53; mood = start || type.design != null ? Mood.CALM : mood(q);
        if (mood == Mood.SWAMP && type.group < 3) t = 1 + (int) (mix(seed, 6, 9) >>> 63);
        temp = T[t] + Shapes.u(r, -.05, .05); humid = H[h] + Shapes.u(r, -.05, .05); mushroom = !start && type.group < 2 && r.nextFloat() < .06f;
        shape = type.maker == null ? null : type.maker.make(radius, r, seed);
    }

    // ------------------------------------------------------------ what stands here
    /** The layout, chosen when first asked for and always the same (see Planner). */
    public Layout plan() { Layout l = plan; return l != null ? l : (plan = atlas.planner.choose(this)); }
    void forget() { plan = null; slack = -1; den = null; marks = null; }
    /** Another layout after all, for the End temple when its new design cannot be drawn. */
    void settle(Layout l) { plan = l; }
    /** Key of the layout, "" for the islands of 2.0. */
    public String layout() { Layout l = plan(); return l.gen() == 1 ? "" : l.key(); }
    /** What the island is taken for: the kind of its design, IsleType.NEW for designs that came with 2.1. */
    public IsleType type() { return plan().type(); }
    /** Width of the drawing's grid, with its slope under water. */
    public int size() { return plan().size(); }
    /** Half the distance from shore to shore. */
    public double radius() { return plan().span() / 2.; }
    /** 0 small, 1 medium, 2 large, 3 grand, 4 Heart of the Tide, 5 other trials, 6 Nether, 7 huge Nether, 8 set apart. */
    public int group() { return plan().group(); }
    public boolean trial() { return plan().kind() == Layout.Kind.TRIAL; }
    /** Lower-case name of the design, the same for its old and its new form: "stormspire". */
    public String name() { Layout l = plan(); return l.key().substring(l.key().indexOf('/') + 1); }

    // ------------------------------------------------------------ drawn islands
    public boolean drawn() { return plan().design() != null; }
    /** Seed of the n-th try at drawing this island (0 .. 999,999, the numbers the preview tool takes). */
    public long drawing(int n) { Layout l = plan(); return Math.floorMod((l.gen() == 1 ? seed : mix(seed, l.key().hashCode(), 21)) + n * 7919L, 1000000L); }
    /** Height of the sea around it. */
    public int level() { return sea.level(); }
    /** Name that stays the same for the life of the world. */
    public String id() { return place.name().toLowerCase(Locale.ROOT) + "_" + x + "_" + z; }
    @Override public String toString() { return plan().title() + " at " + x + " " + z; }
    /** The finished island, or null for height-map islands. Builds it or waits for it when nobody has yet: a second or two. */
    public Baked baked() { Baked b = baked; return b != null || !drawn() ? b : store.get(this); }
    /** Whether anybody ever drew it, now or before the last restart: then chunks may stand there. */
    public boolean begun() { java.nio.file.Path d = store.dir; return baked != null || d != null && java.nio.file.Files.exists(d.resolve(id() + ".isle")); }
    /** The finished island if it is at hand; never waits. */
    public Baked peek() { return baked; }
    public void prepare() { prepare(0); }
    /** far = how urgent, in blocks: the smallest is drawn first. */
    public void prepare(double far) { if (baked == null && drawn()) store.ahead(this, far); }
    /** Climate the design asked for; kept when the island itself is put away. */
    private volatile double ownTemp = Double.NaN, ownHumid = Double.NaN, ownRelief = Double.NaN; private volatile int variant; private volatile Climate zones;
    void learn(Baked b) { ownTemp = b.temp; ownHumid = b.humid; ownRelief = b.relief; variant = b.variant; zones = b.climate; }
    /** Lie of the land where the design says, else NaN. */
    double relief(double wx, double wz) { Climate c = zones; return c != null ? c.relief(wx - x + 5 * fbm(wx / 11, wz / 11, seed + 15, 2), wz - z + 5 * fbm(wx / 11, wz / 11, seed + 16, 2)) : ownRelief; }
    void touch() { Baked b = baked; if (b != null) store.touch(this, b); }
    /** Whether a drawn island's grid covers a column. */
    public boolean covers(int wx, int wz) { int h = size() / 2; return Math.abs(wx - x) <= h && Math.abs(wz - z) <= h && drawn(); }

    /** Something a design declared, in world coordinates. y is where feet or the block go. */
    public record Place(String kind, BlockPos pos, String arg, double r) {}
    private List<Place> places(Baked b) {
        List<Place> l = new ArrayList<>(); if (b != null) for (Anchor a : b.anchors) l.add(new Place(a.kind(), new BlockPos(x - b.nx / 2 + (int) Math.floor(a.x() + b.nx / 2.), sea.level() + a.y(), z - b.nz / 2 + (int) Math.floor(a.z() + b.nz / 2.)), a.arg(), a.r())); return l;
    }
    /** All of them; waits for the island to be built. */
    public List<Place> places() { return places(baked()); }
    public List<Place> places(String kind) { return places().stream().filter(p -> p.kind.equals(kind)).toList(); }
    /** All of them, or null while the island is not built. Never waits: made for the server thread. */
    public List<Place> placesNow() { Baked b = baked; return b == null ? null : places(b); }

    double reach() { return size() * .71; }
    public double far(double wx, double wz) { double dx = wx - x, dz = wz - z; return Math.sqrt(dx * dx + dz * dz) / radius(); }

    /** Height above the sea, meeting the given seabed at the island's edge. */
    double height(double wx, double wz, double bed) {
        double radius = room, X = wx - x, Z = wz - z, d = Math.sqrt(X * X + Z * Z) / radius; if (d >= 1.35) return bed;
        double px = (X * cos - Z * sin) * sx, pz = (X * sin + Z * cos) / sx, ox = warp * fbm(px / fold, pz / fold, seed + 91), oz = warp * fbm(px / fold + 40, pz / fold, seed + 92);
        double h = shape.at(px + ox, pz + oz);
        if (h > 0) h *= 1 + lean * (X * lx + Z * lz) / radius;
        if (bite) h = Math.min(h, -8 + (Math.sqrt((X - bx) * (X - bx) + (Z - bz) * (Z - bz)) + .5 * ox + .35 * br * fbm(X / (br * .45), Z / (br * .45), seed + 61) - br) * 1.6);
        h = Math.max(h, Math.min(bed, -14)); double k = smooth(1, 1.32, d); return h * (1 - k) + bed * k + .8 * fbm(X / 9, Z / 9, seed + 7, 2) * (1 - k);
    }

    /** The design this place was made for stands here. */
    private boolean home() { Layout l = plan(); return l.gen() == 1 && l.type() == place; }
    double temp(double wx, double wz) { Climate c = zones; if (c != null) return c.temp(wx - x + 5 * fbm(wx / 11, wz / 11, seed + 15, 2), wz - z + 5 * fbm(wx / 11, wz / 11, seed + 16, 2)); if (ownTemp == ownTemp) return ownTemp; double g = place.group < 3 ? temp : clamp(temp + 1.1 * fbm(wx / 260, wz / 260, seed + 11, 2), -1, 1); return home() ? g : plan().setting().temp(g); }
    double humid(double wx, double wz) { Climate c = zones; if (c != null) return c.humid(wx - x + 5 * fbm(wx / 11, wz / 11, seed + 15, 2), wz - z + 5 * fbm(wx / 11, wz / 11, seed + 16, 2)); if (ownHumid == ownHumid) return ownHumid; double g = place.group < 3 ? humid : clamp(humid + 1.2 * fbm(wx / 210, wz / 210, seed + 12, 2), -1, 1); return home() ? g : plan().setting().humid(g); }
    int side(double wx, double wz) { if (variant != 0) return variant; return group() < 3 ? side : fbm(wx / 240, wz / 240, seed + 13, 2) > 0 ? 1 : -1; }

    private static Mood mood(double q) { return q < .14 ? Mood.WINDSWEPT : q < .28 ? Mood.SWAMP : q < .46 ? Mood.HIGHLAND : Mood.CALM; }
    /** Drawn islands say what they are themselves (relief), so they are calm here. */
    Mood mood(double wx, double wz) { return group() < 3 || drawn() ? mood : mood(clamp(.5 + 1.1 * fbm(wx / 280, wz / 280, seed + 15, 2), 0, .999)); }

    /** Flat places, widest first, far enough apart that two structures do not meet. */
    public List<Site> sites(Atlas atlas) {
        List<Site> got = sites; if (got != null) return got;
        Baked drawn = baked(); if (drawn != null) { List<Site> told = new ArrayList<>(); for (Place p : places(drawn)) if (p.kind.equals(Anchor.SITE)) told.add(new Site(p.pos.getX(), p.pos.getZ(), (int) p.r)); if (!told.isEmpty()) return sites = List.copyOf(told); }
        List<Site> all = new ArrayList<>(); int step = group() == 3 ? 24 : 12, want = plan().sites(), n = (int) (radius() * 1.05 / step);
        if (want > 0) for (int i = -n; i <= n; i++) for (int k = -n; k <= n; k++) {
            int px = x + i * step, pz = z + k * step; double c = atlas.ground(px, pz) - sea.level(); if (c < 1.5 || c > 75 || busy(drawn, px, pz)) continue;
            int room = 0; rings: for (int q = 8; q <= 56; q += 8) { for (int a = 0; a < 12; a++) { int ex = px + (int) (q * Math.cos(a * .5236)), ez = pz + (int) (q * Math.sin(a * .5236)); double g = atlas.ground(ex, ez) - sea.level(); if (g < .5 || busy(drawn, ex, ez) || Math.abs(g - c) > 2 + q * .12) break rings; } room = q; }
            if (room >= 16) all.add(new Site(px, pz, room));
        }
        all.sort(Comparator.comparingInt((Site q) -> -q.room).thenComparingLong(q -> mix(q.x, q.z, seed))); List<Site> out = new ArrayList<>();
        for (Site q : all) { if (out.size() >= want) break; boolean ok = true; for (Site o : out) if (Math.hypot(o.x - q.x, o.z - q.z) < 40 + o.room + q.room) { ok = false; break; } if (ok) out.add(q); }
        return sites = List.copyOf(out);
    }
    private boolean busy(Baked b, int wx, int wz) { if (b == null) return false; int c = b.col(wx - x, wz - z); return c < 0 || b.busy(c); }
}
