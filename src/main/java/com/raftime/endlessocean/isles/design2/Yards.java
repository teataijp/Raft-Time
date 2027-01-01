package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/**
 * What lies between the houses: beds of crops, woodpiles, nets, washing, carts, pens, a well and a few trees, as each setting has them. Everything keeps off the lanes, the doors
 * and the eaves, stands on level ground of its own, and gives up its place when there is none.
 */
final class Yards {
    private final Settlement s; private final Masonry w; private final Setting k; private final Volume I; private final Rng r; private final boolean worn; private int o, q, b, y; int laid;
    Yards(Settlement s, Rng r, boolean worn) { this.s = s; w = s.w; k = s.k; I = s.I; this.r = r; this.worn = worn; }

    /** What a setting keeps in its yards; the first is tried most often. */
    private static String[] list(Setting k) {
        return (switch (k) { case TEMPERATE -> "garden garden wood line nets cart crates pen"; case TROPICAL -> "garden nets jars line crates garden cart"; case MANGROVE -> "box nets jars wood line crates box"; case GLACIAL -> "wood rack berries wood ice crates pen";
            case VOLCANIC -> "garden slag cart wood crates ore garden"; case DESERT -> "garden jars line cactus cart crates garden"; case HIGHLAND -> "pen stones garden wood cart line pen"; case CRYSTAL -> "bed crystals crates line bed jars"; }).split(" ");
    }
    void lay() {
        String[] all = list(k); int n = 0; List<House> hs = new ArrayList<>(s.houses); if (!worn && k != Setting.GLACIAL && k != Setting.MANGROVE) for (House h : hs) if (h.p.use == Plan.Use.HALL && near(h, 5, 5, 60)) { well(); break; }
        for (int round = 0; round < 3; round++) for (House h : hs) { String f = all[(n + round) % all.length]; n++; if (worn && r.random() < .55) continue; int[] z = size(f); if (near(h, z[0], z[1], 26)) make(f, z[0], z[1]); }
        if (!k.g("tree").equals("none")) for (House h : hs) for (int i = 0; i < 2; i++) if (r.random() < .62 && near(h, 1, 1, 30)) tree();
    }
    private int[] size(String f) { return switch (f) { case "garden" -> new int[]{r.integers(2) * 2 + 5, 5}; case "bed", "berries", "box" -> new int[]{5, 3}; case "pen" -> new int[]{7, 6}; case "line", "nets", "rack" -> new int[]{5, 1}; case "cart" -> new int[]{3, 4}; case "wood" -> new int[]{4, 2}; case "cactus" -> new int[]{3, 3}; default -> new int[]{3, 2}; }; }

    /** Finds level free ground of U x D cells beside a house and makes it the current place. */
    private boolean near(House h, int U, int D, int tries) {
        for (int t = 0; t < tries; t++) {
            int u = r.integers(h.U + 20) - 10, d = r.integers(h.D + 18) - 8, c = h.c(u, d); if (c < 0) continue; int a = r.integers(4), e = a + 1 & 3, lo = 99, hi = -99, rim = -99; boolean ok = true;
            for (int i = -1; i <= U && ok; i++) for (int j = -1; j <= D && ok; j++) { int x = c % I.nx + Masonry.DX[a] * i + Masonry.DX[e] * j, z = c / I.nx + Masonry.DZ[a] * i + Masonry.DZ[e] * j; if (x < 3 || z < 3 || x >= I.nx - 3 || z >= I.nz - 3) { ok = false; break; } int f = z * I.nx + x; if (s.lane(f) || s.taken(f) && i >= 0 && j >= 0 && i < U && j < D) { ok = false; break; } int g = w.ground(f); if (i < 0 || j < 0 || i == U || j == D) { if (!s.taken(f)) rim = Math.max(rim, g); continue; } if (!s.free(f) || g < 1 || !w.own(f, g - 1)) ok = false; lo = Math.min(lo, g); hi = Math.max(hi, g); }
            if (!ok || hi - lo > 1 || rim > hi) continue; /* nobody is to step over the fence from higher ground */ o = c; q = a; b = e; y = hi; for (int i = 0; i < U; i++) for (int j = 0; j < D; j++) { int f = c(i, j); String top = w.at(f, w.ground(f) - 1); for (int v = w.ground(f); v < y; v++) w.set(f, v, top); for (int v = y; v < y + 4; v++) if (w.wild(f, v)) w.set(f, v, "air"); s.take(f); } laid++; return true;
        }
        return false;
    }
    private int c(int u, int d) { return o + (Masonry.DZ[q] * u + Masonry.DZ[b] * d) * I.nx + Masonry.DX[q] * u + Masonry.DX[b] * d; }
    /** @U and @D are the axes, @u @d @l @f the four sides: along u, along d and against them. */
    private void put(int u, int d, int v, String t) {
        if (t.indexOf('@') >= 0) t = t.replace("@U", (q & 1) == 0 ? "z" : "x").replace("@D", (b & 1) == 0 ? "z" : "x").replace("@u", Masonry.DIR[q]).replace("@d", Masonry.DIR[b]).replace("@l", Masonry.DIR[q + 2 & 3]).replace("@f", Masonry.DIR[b + 2 & 3]); w.set(c(u, d), y + v, t);
    }
    private String log() { return k == Setting.DESERT ? "acacia_log" : k == Setting.VOLCANIC ? "dark_oak_log" : k == Setting.CRYSTAL ? "stripped_birch_log" : k.g("post").endsWith("_log") ? k.g("post") : "spruce_log"; }
    private String fence() { String f = k.g("wood") + "_fence"; return f; }
    private void ring(int U, int D, int gate) { for (int u = 0; u < U; u++) for (int d = 0; d < D; d++) if (u == 0 || d == 0 || u == U - 1 || d == D - 1) { if (worn && !(d == 0 && Math.abs(u - gate) < 2) && r.random() < .3) continue; put(u, d, 0, d == 0 && u == gate ? k.g("wood") + "_fence_gate[facing=@d]" : fence()); } }

    private void make(String f, int U, int D) {
        String wd = k.g("wood"), rail = fence(); switch (f) {
            case "garden" -> { // a fenced field round a well-hole of water
                String[] crop = switch (k) { case TROPICAL -> new String[]{"melon", "potatoes[age=7]"}; case VOLCANIC -> new String[]{"potatoes[age=7]", "beetroots[age=3]"}; case HIGHLAND -> new String[]{"beetroots[age=3]", "carrots[age=7]"}; case DESERT -> new String[]{"wheat[age=7]", "carrots[age=7]"}; default -> new String[]{"wheat[age=7]", "carrots[age=7]", "potatoes[age=5]"}; }; int pick = r.integers(crop.length); ring(U, D, U / 2); if (!worn) put(U / 2, 0, 0, wd + "_fence_gate[facing=@d,open=true]"); /* villagers open no gates: whoever steps over from higher ground must get out again */
                for (int u = 1; u < U - 1; u++) for (int d = 1; d < D - 1; d++) { if (u == U / 2 && d == D / 2) { put(u, d, -1, worn ? "coarse_dirt" : "water"); continue; } String z = crop[(pick + d) % crop.length]; if (worn) { put(u, d, -1, "coarse_dirt"); if (r.random() < .4) put(u, d, 0, k == Setting.DESERT ? "dead_bush" : "fern"); } else if (z.equals("melon") && (u & 1) == 0) { put(u, d, -1, "dirt"); put(u, d, 0, "melon"); } else { put(u, d, -1, "farmland[moisture=7]"); put(u, d, 0, z.equals("melon") ? "melon_stem[age=7]" : z); } } }
            case "box" -> { for (int u = 0; u < U; u++) for (int d = 0; d < D; d++) if (u == 0 || d == 0 || u == U - 1 || d == D - 1) put(u, d, 0, wd + "_planks"); else { put(u, d, 0, "moss_block"); put(u, d, 1, u == 2 ? "blue_orchid" : "fern"); } } // raised above the wet mud
            case "bed" -> { for (int u = 0; u < U; u++) for (int d = 0; d < D; d++) if (u == 0 || d == 0 || u == U - 1 || d == D - 1) put(u, d, 0, "polished_diorite_slab[type=bottom]"); else { put(u, d, -1, "moss_block"); put(u, d, 0, u == 2 ? "flowering_azalea" : u == 1 ? "allium" : "azure_bluet"); } }
            case "berries" -> { ring(U, D, 1); for (int u = 1; u < U - 1; u++) { put(u, 1, -1, "podzol"); put(u, 1, 0, worn ? "fern" : "sweet_berry_bush[age=3]"); } }
            case "pen" -> { ring(U, D, U / 2); put(1, D - 2, 0, "hay_block[axis=@U]"); put(2, D - 2, 0, "hay_block[axis=@U]"); put(1, D - 2, 1, "hay_block[axis=@D]"); put(U - 2, D - 2, 0, worn ? "cauldron" : "water_cauldron[level=3]"); for (int i = 0; i < 6; i++) put(1 + r.integers(U - 2), 1 + r.integers(D - 3), -1, "coarse_dirt"); }
            case "line" -> { // cloth over a rail to dry
                String[] col = k.list("beds"); for (int u = 0; u < U; u++) { put(u, 0, 0, rail); put(u, 0, 1, rail); if (u > 0 && u < U - 1 && !worn) put(u, 0, 2, col[(u + laid) % col.length] + "_carpet"); } } // two rails high: over a single one the game sees a way
            case "nets", "rack" -> { for (int u = 0; u < U; u++) { boolean post = u % 2 == 0; put(u, 0, 0, rail); if (post) { put(u, 0, 1, rail); put(u, 0, 2, wd + "_slab[type=bottom]"); } else { put(u, 0, 2, wd + "_slab[type=bottom]"); put(u, 0, 1, f.equals("nets") || worn ? "cobweb" : "lightning_rod[facing=down]"); } } }
            case "cart" -> { for (int d = 1; d < 3; d++) { put(1, d, 0, wd + "_planks"); put(0, d, 0, wd + "_trapdoor[facing=@l,half=bottom,open=true]"); put(2, d, 0, wd + "_trapdoor[facing=@u,half=bottom,open=true]"); } put(1, 0, 0, rail); put(1, 3, 0, wd + "_stairs[facing=@f]"); String load = switch (k) { case VOLCANIC -> "coal_block"; case HIGHLAND -> "tuff"; case CRYSTAL -> "calcite"; default -> "hay_block[axis=@U]"; }; put(1, 2, 1, load); if (!worn) put(1, 1, 1, "barrel[facing=up]"); }
            case "wood" -> { for (int u = 0; u < U; u++) for (int d = 0; d < D; d++) { put(u, d, 0, log() + "[axis=@D]"); if (u > 0 && u < U - 1) put(u, d, 1, log() + "[axis=@D]"); } if (worn) put(1, 0, 1, "moss_carpet"); }
            case "crates" -> { put(0, 0, 0, "barrel[facing=up]"); put(1, 0, 0, "barrel[facing=@d]"); put(0, 1, 0, wd + "_planks"); if (!worn) put(0, 0, 1, "barrel[facing=@u]"); put(1, 0, 1, wd + "_slab[type=bottom]"); }
            case "jars" -> { for (int u = 0; u < U; u++) if (!worn || u != 1) put(u, 0, 0, "decorated_pot[facing=@d]"); put(1, 1, 0, k == Setting.CRYSTAL ? "potted_azalea_bush" : "flower_pot"); }
            case "cactus" -> { for (int u = 0; u < 3; u++) for (int d = 0; d < 3; d++) { put(u, d, -1, "sand"); if ((u != 1 || d != 1)) continue; put(u, d, 0, "cactus"); put(u, d, 1, "cactus"); } put(0, 0, 0, "dead_bush"); put(2, 2, 0, "dead_bush"); }
            case "slag" -> { String[] z = {"magma_block", "basalt[axis=y]", "blackstone"}; for (int u = 0; u < U; u++) for (int d = 0; d < D; d++) put(u, d, 0, z[1 + r.integers(2)]); put(1, 0, 1, "blackstone"); put(1, 1, 1, "blackstone_slab[type=bottom]"); }
            case "ore" -> { put(0, 0, 0, "raw_copper_block"); put(1, 0, 0, "raw_copper_block"); put(1, 1, 0, "coal_block"); put(2, 1, 0, "tuff"); put(1, 0, 1, "tuff_slab[type=bottom]"); }
            case "stones" -> { for (int u = 0; u < U; u++) for (int d = 0; d < D; d++) put(u, d, 0, (u + d) % 2 == 0 ? "polished_granite" : "stone_bricks"); put(0, 0, 1, "polished_granite"); put(1, 0, 1, "stone_brick_slab[type=bottom]"); }
            case "ice" -> { for (int u = 0; u < U; u++) for (int d = 0; d < D; d++) put(u, d, 0, "packed_ice"); put(0, 0, 1, "packed_ice"); put(1, 0, 1, "packed_ice"); put(2, 1, 1, "spruce_slab[type=bottom]"); }
            case "crystals" -> { put(0, 0, 0, "amethyst_block"); put(1, 0, 0, "amethyst_block"); put(1, 1, 0, "calcite"); put(1, 0, 1, "amethyst_block"); put(1, 0, 2, "amethyst_cluster[facing=up]"); put(0, 0, 1, "amethyst_cluster[facing=up]"); put(1, 1, 1, "large_amethyst_bud[facing=up]"); }
            default -> throw new IllegalArgumentException(f);
        }
    }
    /** A well-head under a small roof, near the hall. */
    private void well() {
        String base = k.g("base"), st = k.g("step"); for (int u = 0; u < 5; u++) for (int d = 0; d < 5; d++) { boolean in = u > 0 && d > 0 && u < 4 && d < 4; if (!in) { if (u != 0 && u != 4 || d != 0 && d != 4) put(u, d, -1, k.g("path2")); continue; } for (int v = -3; v < 0; v++) put(u, d, v, u == 2 && d == 2 && v > -3 ? "water" : base); if (u == 2 && d == 2) put(u, d, 0, "water"); else put(u, d, 0, base); boolean corner = u != 2 && d != 2; if (corner) { put(u, d, 1, fence()); put(u, d, 2, fence()); } put(u, d, 3, u == 2 && d == 2 ? k.g("roofF") : k.g("roof") + "_slab[type=bottom]"); }
        put(2, 2, 4, k.g("roof") + "_slab[type=bottom]"); put(2, 2, 2, "chain[axis=y]"); put(2, 2, 1, k.g("wood") + "_trapdoor[facing=@d,half=bottom,open=false]"); // the lid keeps people out of it
    }
    private void tree() {
        String kind = k.g("tree"); if (kind.equals("dead")) { int h = 3 + r.integers(3); for (int v = 0; v < h; v++) put(0, 0, v, "basalt[axis=y]"); int d = r.integers(4); w.fill(w.by(c(0, 0), d), y + h - 1, "basalt[axis=" + ((d & 1) == 0 ? "z" : "x") + "]"); return; }
        boolean palm = kind.equals("jungle") || kind.equals("acacia"); String log = kind.equals("azalea") ? "oak_log[axis=y]" : kind + "_log[axis=y]", leaf = kind.equals("azalea") ? "flowering_azalea_leaves[persistent=true]" : kind + "_leaves[persistent=true]"; int h = palm ? 6 + r.integers(3) : kind.equals("spruce") ? 7 + r.integers(3) : 4 + r.integers(3);
        put(0, 0, -1, k == Setting.DESERT ? "coarse_dirt" : k == Setting.MANGROVE ? "mud" : "dirt"); for (int v = 0; v < h; v++) put(0, 0, v, log); int at = c(0, 0);
        if (palm) { leaf(at, y + h, leaf); for (int d = 0; d < 4; d++) { int e = at; for (int i = 1; i < 4; i++) { e = w.by(e, d); if (e < 0) break; leaf(e, y + h - (i == 3 ? 1 : 0), leaf); if (i == 2) leaf(e, y + h - 1, leaf); } int g = w.by(at, d); if (g >= 0) leaf(w.by(g, d + 1 & 3), y + h, leaf); } }
        else if (kind.equals("spruce")) { for (int v = 2; v <= h; v++) blob(at, y + v, v == h ? .5 : (h - v) * .32 + ((v & 1) == 0 ? 1.1 : .2), leaf); leaf(at, y + h + 1, leaf); }
        else for (int v = h - 2; v <= h + 1; v++) blob(at, y + v, v == h + 1 ? 1.2 : v == h ? 2.1 : 2.5, leaf);
        for (int u = -2; u <= 2; u++) for (int d = -2; d <= 2; d++) { int e = at + d * I.nx + u; if (e >= 0 && e < I.n2 && !s.lane(e)) s.take(e); }
    }
    private void blob(int at, int v, double rad, String t) { int n = (int) Math.ceil(rad); for (int d = 0; d <= 2 * n; d++) for (int a = -n; a <= n; a++) for (int e = -n; e <= n; e++) if (Math.abs(a) + Math.abs(e) == d && a * a + e * e <= rad * rad + .4) leaf(at + e * I.nx + a, v, t); }
    private boolean holds(int c, int v) { return w.at(c, v).contains("_leaves") || w.at(c, v).contains("_log"); }
    /** Leaves keep out of roofs and hang on a neighbour. */
    private void leaf(int c, int v, String t) { if (c < 0 || c >= I.n2 || s.eave(c)) return; boolean held = holds(c, v - 1) || holds(c, v + 1); for (int d = 0; d < 4; d++) { int e = w.by(c, d); held |= e >= 0 && holds(e, v); } if (held) w.fill(c, v, t); }
}
