package com.raftime.endlessocean.isles;

import net.minecraft.util.RandomSource;
import java.util.*;
import static com.raftime.endlessocean.isles.Noise.*;

/** One island: where it is, how it is bent, stretched and leaned, and the climate that decides which of the pack's biomes grow on it. */
public final class Isle {
    public final IsleType type; public final int x, z; public final double radius; final long seed;
    /** Climate targets the pack's biomes are chosen by. On huge islands they drift from place to place. */
    final double temp, humid; final int side; final boolean mushroom; private final Mood mood;
    /** What kind of country an island is, for biomes that ask for more than warmth and rain: swamps, windswept hills, high meadows. */
    enum Mood { CALM, WINDSWEPT, SWAMP, HIGHLAND }
    private final Shapes.Height shape; private final double cos, sin, sx, warp, fold, lean, lx, lz; private final boolean bite; private final double bx, bz, br;
    private volatile List<Site> sites;

    /** Flat ground for a structure; room is the distance to the nearest edge or slope. */
    public record Site(int x, int z, int room) {}

    private static final double[] T = {-.72, -.3, 0, .36, .78}, H = {-.65, -.22, 0, .2, .62};

    Isle(IsleType type, int x, int z, long seed, boolean start) {
        this.type = type; this.x = x; this.z = z; this.seed = seed;
        RandomSource r = RandomSource.create(seed); radius = start ? 128 : Shapes.u(r, type.min, type.max);
        double a = start ? 0 : Shapes.u(r, 0, Math.PI * 2); cos = Math.cos(a); sin = Math.sin(a); sx = Math.sqrt(start ? 1.05 : Shapes.u(r, 1, 1.45)); fold = Math.max(14, radius * .38);
        boolean crisp = switch (type) { case SEA_STACKS, GLACIER_SHARDS, SHATTERED_CROWN, HANGING_ISLES, SUNDERED_GEODE, THE_MAW -> true; default -> false; };
        warp = radius * Shapes.u(r, .12, .24) * (crisp ? .35 : 1); lean = Shapes.u(r, 0, .3); double la = Shapes.u(r, 0, 6.283); lx = Math.cos(la); lz = Math.sin(la);
        bite = !start && r.nextFloat() < .35f && switch (type) { case CORAL_ATOLL, TIDELANDS, SEA_STACKS, HANGING_ISLES, STEPPING_STONES, SUNDERED_GEODE -> false; default -> true; };
        double ba = Shapes.u(r, 0, 6.283), bq = Shapes.u(r, .8, 1.1) * radius; bx = bq * Math.cos(ba); bz = bq * Math.sin(ba); br = Shapes.u(r, .25, .5) * radius;
        int t = r.nextInt(5), h = r.nextInt(5); side = r.nextBoolean() ? 1 : -1;
        switch (type) { case GLACIER_SHARDS -> t = 0; case MANGROVE_MAZE -> { t = 3 + r.nextInt(2); h = 3 + r.nextInt(2); } case CORAL_ATOLL -> t = 2 + r.nextInt(3); case TERRACES -> { if (r.nextFloat() < .4f) { t = 4; h = r.nextInt(2); } } default -> {} }
        if (start) { t = 2; h = 3; }
        double q = (mix(seed, 5, 9) >>> 11) * 0x1.0p-53; mood = start || type == IsleType.MANGROVE_MAZE || type == IsleType.CORAL_ATOLL ? Mood.CALM : mood(q);
        if (mood == Mood.SWAMP && type.group < 3) t = 1 + (int) (mix(seed, 6, 9) >>> 63);
        temp = T[t] + Shapes.u(r, -.05, .05); humid = H[h] + Shapes.u(r, -.05, .05); mushroom = !start && type.group < 2 && r.nextFloat() < .06f;
        shape = type.maker.make(radius, r, seed);
    }

    double reach() { return radius * 1.35; }
    double far(double wx, double wz) { double dx = wx - x, dz = wz - z; return Math.sqrt(dx * dx + dz * dz) / radius; }

    /** Height above the sea, meeting the given seabed at the island's edge. */
    double height(double wx, double wz, double bed) {
        double X = wx - x, Z = wz - z, d = Math.sqrt(X * X + Z * Z) / radius; if (d >= 1.35) return bed;
        double px = (X * cos - Z * sin) * sx, pz = (X * sin + Z * cos) / sx, ox = warp * fbm(px / fold, pz / fold, seed + 91), oz = warp * fbm(px / fold + 40, pz / fold, seed + 92);
        double h = shape.at(px + ox, pz + oz);
        if (h > 0) h *= 1 + lean * (X * lx + Z * lz) / radius;
        if (bite) h = Math.min(h, -8 + (Math.sqrt((X - bx) * (X - bx) + (Z - bz) * (Z - bz)) + .5 * ox + .35 * br * fbm(X / (br * .45), Z / (br * .45), seed + 61) - br) * 1.6);
        h = Math.max(h, Math.min(bed, -14)); double k = smooth(1, 1.32, d); return h * (1 - k) + bed * k + .8 * fbm(X / 9, Z / 9, seed + 7, 2) * (1 - k);
    }

    double temp(double wx, double wz) { return type.group < 3 ? temp : clamp(temp + 1.1 * fbm(wx / 260, wz / 260, seed + 11, 2), -1, 1); }
    double humid(double wx, double wz) { return type.group < 3 ? humid : clamp(humid + 1.2 * fbm(wx / 210, wz / 210, seed + 12, 2), -1, 1); }
    private static Mood mood(double q) { return q < .14 ? Mood.WINDSWEPT : q < .28 ? Mood.SWAMP : q < .46 ? Mood.HIGHLAND : Mood.CALM; }
    Mood mood(double wx, double wz) { return type.group < 3 ? mood : mood(clamp(.5 + 1.1 * fbm(wx / 280, wz / 280, seed + 15, 2), 0, .999)); }
    int side(double wx, double wz) { return type.group < 3 ? side : fbm(wx / 240, wz / 240, seed + 13, 2) > 0 ? 1 : -1; }

    /** Flat places, widest first, far enough apart that two structures do not meet. */
    public List<Site> sites(Atlas atlas) {
        List<Site> got = sites; if (got != null) return got;
        List<Site> all = new ArrayList<>(); int step = type.group == 3 ? 24 : 12, n = (int) (radius * 1.05 / step);
        if (type.sites > 0) for (int i = -n; i <= n; i++) for (int k = -n; k <= n; k++) {
            int px = x + i * step, pz = z + k * step; double c = atlas.ground(px, pz) - Atlas.SEA; if (c < 1.5 || c > 75) continue;
            int room = 0; rings: for (int q = 8; q <= 56; q += 8) { for (int a = 0; a < 12; a++) { double g = atlas.ground(px + (int) (q * Math.cos(a * .5236)), pz + (int) (q * Math.sin(a * .5236))) - Atlas.SEA; if (g < .5 || Math.abs(g - c) > 2 + q * .12) break rings; } room = q; }
            if (room >= 16) all.add(new Site(px, pz, room));
        }
        all.sort(Comparator.comparingInt((Site q) -> -q.room).thenComparingLong(q -> mix(q.x, q.z, seed))); List<Site> out = new ArrayList<>();
        for (Site q : all) { if (out.size() >= type.sites) break; boolean ok = true; for (Site o : out) if (Math.hypot(o.x - q.x, o.z - q.z) < 40 + o.room + q.room) { ok = false; break; } if (ok) out.add(q); }
        return sites = List.copyOf(out);
    }
}
