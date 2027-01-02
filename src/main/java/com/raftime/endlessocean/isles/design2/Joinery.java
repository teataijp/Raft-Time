package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Exact blocks: a bench to build at in any of four directions, and the last pass that joins fences, walls and panes, turns stair corners and lets water into what stands in it. */
final class Joinery {
    private Joinery() {}
    static final String[] FACE = {"east", "south", "west", "north"}; static final int[] DX = {1, 0, -1, 0}, DZ = {0, 1, 0, -1};
    /** Compass direction nearest to a vector: 0 east, 1 south, 2 west, 3 north. */
    static int face(double dx, double dz) { return Math.abs(dx) >= Math.abs(dz) ? dx >= 0 ? 0 : 2 : dz >= 0 ? 1 : 3; }
    static double mid(double v) { return Math.floor(v) + .5; }

    /** One exact block. The id may leave out "minecraft:". */
    static void set(Volume I, double x, double y, double z, String state) { String s = state.indexOf(':') < 0 ? "minecraft:" + state : state; if (inside(I, x, y, z)) I.block(x, y, z, s, look(s)); }
    static boolean inside(Volume I, double x, double y, double z) { return I.inside(x, z) && y + I.sea >= 0 && y + I.sea < I.ny; }
    static int index(Volume I, double x, double y, double z) { return ((int) Math.floor(z + I.nz / 2.) * I.nx + (int) Math.floor(x + I.nx / 2.)) * I.ny + (int) (y + I.sea); }
    static int mat(Volume I, double x, double y, double z) { return inside(I, x, y, z) ? I.v[index(I, x, y, z)] : 0; }
    static int kind(Volume I, double x, double y, double z) { return Mat.kind(mat(I, x, y, z)); }
    static boolean solid(Volume I, double x, double y, double z) { int k = kind(I, x, y, z); return k == 1 || k == 3; }

    /** Material that stands in for a block in checks and plans: something one can walk through is leafy, light glows, the rest is solid. */
    static Mat look(String s) {
        String n = id(s); if (n.equals("lantern")) return LANTERN; if (n.equals("soul_lantern")) return SOUL_FIRE; if (n.endsWith("torch")) return TORCH; if (n.equals("chest")) return CHEST;
        if (n.endsWith("_door") || n.endsWith("carpet") || n.endsWith("_button") || n.endsWith("sign") || n.endsWith("banner") || n.equals("ladder") || n.equals("vine") || n.equals("lily_pad") || n.equals("hanging_roots") || n.equals("chain") || n.endsWith("pressure_plate") || n.startsWith("potted_") || n.equals("flower_pot") || n.endsWith("candle") || n.equals("end_rod") || PLANT.contains(n) || n.endsWith("_fence_gate") || n.endsWith("_trapdoor") && s.contains("open=true") || n.equals("cobweb")) return VINE;
        if (n.equals("water")) return WATER; if (n.contains("deepslate")) return BRICK_DEEP; if (n.contains("cherry") && !n.contains("log")) return PLANKS_RED; if (n.contains("dark_oak") || n.contains("spruce")) return n.contains("log") || n.contains("wood") ? LOG_DARK : PLANKS_DARK; if (n.endsWith("log") || n.endsWith("wood")) return LOG; if (n.contains("stone") || n.contains("tuff") || n.contains("andesite") || n.contains("brick")) return BRICK; if (n.endsWith("campfire") || n.equals("sea_lantern") || n.equals("shroomlight")) return SEA_LANTERN; return PLANKS;
    }
    private static final Set<String> PLANT = Set.of("short_grass", "dry_grass", "fern", "poppy", "dandelion", "azure_bluet", "oxeye_daisy", "cornflower", "blue_orchid", "pink_petals", "brown_mushroom", "red_mushroom", "sugar_cane", "mangrove_propagule", "wheat", "carrots", "potatoes", "beetroots", "melon_stem", "pumpkin_stem", "sweet_berry_bush", "small_dripleaf", "big_dripleaf", "cave_vines", "cave_vines_plant", "moss_carpet", "glow_lichen", "seagrass", "kelp", "string", "spore_blossom");
    static String id(String s) { int a = s.indexOf(':') + 1, b = s.indexOf('['); return s.substring(a, b < 0 ? s.length() : b); }
    static String get(String s, String key, String or) { int a = s.indexOf(key + "="); while (a > 0 && s.charAt(a - 1) != '[' && s.charAt(a - 1) != ',') a = s.indexOf(key + "=", a + 1); if (a < 0) return or; a += key.length() + 1; int b = a; while (b < s.length() && s.charAt(b) != ',' && s.charAt(b) != ']') b++; return s.substring(a, b); }

    /** A place to build at: a runs to the right, b away from the front, y up. turn 0: the front looks south, and each step turns a quarter clockwise seen from above. States are written for turn 0. */
    static final class Bench {
        final Volume I; final double x, y, z; final int t;
        Bench(Volume I, double x, double y, double z, int turn) { this.I = I; this.x = mid(x); this.y = y; this.z = mid(z); t = Math.floorMod(turn, 4); }
        /** The front looks along (dx, dz). */
        static Bench facing(Volume I, double x, double y, double z, double dx, double dz) { return new Bench(I, x, y, z, face(dx, dz) - 1); }
        double wx(double a, double b) { return x + switch (t) { case 0 -> a; case 1 -> b; case 2 -> -a; default -> -b; }; }
        double wz(double a, double b) { return z + switch (t) { case 0 -> -b; case 1 -> a; case 2 -> b; default -> -a; }; }
        void put(double a, double q, double b, String s) { set(I, wx(a, b), y + q, wz(a, b), turn(s, t)); }
        void mat(double a, double q, double b, Mat m) { I.put(wx(a, b), y + q, wz(a, b), m); }
        void air(double a, double q, double b) { I.put(wx(a, b), y + q, wz(a, b), AIR); I.blocks.remove(index(I, wx(a, b), y + q, wz(a, b))); }
        void fill(int a0, int q0, int b0, int a1, int q1, int b1, String s) { for (int a = Math.min(a0, a1); a <= Math.max(a0, a1); a++) for (int q = Math.min(q0, q1); q <= Math.max(q0, q1); q++) for (int b = Math.min(b0, b1); b <= Math.max(b0, b1); b++) if (s == null) air(a, q, b); else put(a, q, b, s); }
        int ground(double a, double b) { return I.at(wx(a, b), wz(a, b)); }
        /** Carries a column of masonry from under the floor to firm ground. */
        void foot(double a, double b, String s, int most) { for (int q = -1; q > -most && (!solid(I, wx(a, b), y + q, wz(a, b))); q--) put(a, q, b, s); }
    }
    private static final String[] RING = {"south", "west", "north", "east"};
    /** Turns directions and log axes in a state by quarter turns clockwise. */
    static String turn(String s, int t) {
        if (t == 0 || s.indexOf('[') < 0) return s; String f = get(s, "facing", null); if (f != null && !f.equals("up") && !f.equals("down")) { int i = 0; while (!RING[i].equals(f)) i++; s = s.replace("facing=" + f, "facing=" + RING[(i + t) & 3]); }
        if ((t & 1) == 1) { if (s.contains("axis=x")) s = s.replace("axis=x", "axis=z"); else if (s.contains("axis=z")) s = s.replace("axis=z", "axis=x"); } return s;
    }

    /** Joins what the game joins by itself only when a player places it. Call once, after everything stands. */
    static void finish(Volume I) {
        List<Integer> keys = new ArrayList<>(I.blocks.keySet()); int ny = I.ny, nx = I.nx; int[] step = {ny, ny * nx, -ny, -ny * nx}; Map<Integer, String> now = new HashMap<>();
        for (int k : keys) {
            String s = I.blocks.get(k), n = id(s); int m = I.v[k]; if (m == 0) { I.blocks.remove(k); continue; }
            boolean fence = n.endsWith("_fence"), wall = n.endsWith("_wall"), pane = n.equals("iron_bars") || n.endsWith("glass_pane"), stair = n.endsWith("_stairs"); String r = s;
            if (fence || wall || pane) {
                StringBuilder b = new StringBuilder("minecraft:" + n + "["); int arms = 0, on = 0; for (int d = 0; d < 4; d++) { boolean j = joins(I, k + step[d], n, d); if (j) { arms++; on |= 1 << d; } b.append(FACE[d]).append('=').append(wall ? j ? covered(I, k + 1) ? "tall" : "low" : "none" : j ? "true" : "false").append(','); }
                if (wall) b.append("up=").append(!(on == 5 || on == 10) || covered(I, k + 1) && !id(I.blocks.getOrDefault(k + 1, "")).endsWith("_wall")).append(','); r = b.append("waterlogged=").append(wet(I, k)).append(']').toString();
            } else if (stair) {
                String f = get(s, "facing", "north"), h = get(s, "half", "bottom"); int d = 0; while (!FACE[d].equals(f)) d++; String shape = "straight", o = stairAt(I, k + step[d], h);
                if (o != null && (dir(o) & 1) != (d & 1) && free(I, k + step[(dir(o) + 2) & 3], f, h)) shape = dir(o) == ((d + 3) & 3) ? "outer_left" : "outer_right"; else { o = stairAt(I, k + step[(d + 2) & 3], h); if (o != null && (dir(o) & 1) != (d & 1) && free(I, k + step[dir(o)], f, h)) shape = dir(o) == ((d + 3) & 3) ? "inner_left" : "inner_right"; }
                r = "minecraft:" + n + "[facing=" + f + ",half=" + h + ",shape=" + shape + ",waterlogged=" + wet(I, k) + "]";
            } else if ((n.endsWith("_slab") && !s.contains("type=double") || n.endsWith("_trapdoor") || n.equals("chain") || n.equals("ladder") || n.endsWith("lantern") && !n.equals("sea_lantern") || n.equals("mangrove_roots") || n.endsWith("sign")) && wet(I, k)) r = s.indexOf('[') < 0 ? s + "[waterlogged=true]" : s.contains("waterlogged") ? s : s.replace("]", ",waterlogged=true]");
            if (!r.equals(s)) now.put(k, r);
        }
        I.blocks.putAll(now);
        // a collar, rail or beam end whose neighbours were cut away by something built later goes too
        for (int k : keys) { String s = I.blocks.get(k); if (s == null || k % ny == 0 || k % ny == ny - 1 || Mat.kind(I.v[k]) == 2) continue; /* water among water is no loose end */ boolean held = false; for (int d : new int[]{1, -1, ny, -ny, ny * nx, -ny * nx}) { int e = k + d; if (e >= 0 && e < I.v.length && I.v[e] != 0 && Mat.kind(I.v[e]) != 2) held = true; } if (!held) { I.blocks.remove(k); I.v[k] = AIR.id; } }
    }
    /** Whether the block stands in still water: some of it at a side or above, below the level of the sea. */
    private static boolean wet(Volume I, int k) { int y = k % I.ny; if (y >= I.sea) return false; int c = k / I.ny, x = c % I.nx; if (I.v[k + 1] == WATER.id) return true; return x > 0 && I.v[k - I.ny] == WATER.id || x < I.nx - 1 && I.v[k + I.ny] == WATER.id || c >= I.nx && I.v[k - I.ny * I.nx] == WATER.id || c < I.n2 - I.nx && I.v[k + I.ny * I.nx] == WATER.id; }
    private static boolean covered(Volume I, int k) { int q = Mat.kind(I.v[k]); if (q != 1 && q != 3) return false; String s = I.blocks.get(k); return s == null || !id(s).endsWith("_fence") && !id(s).endsWith("lantern"); }
    private static boolean joins(Volume I, int k, String n, int d) {
        if (k < 0 || k >= I.v.length) return false; int q = Mat.kind(I.v[k]); String s = I.blocks.get(k); if (s == null) return (q == 1 || q == 3) && I.v[k] != LANTERN.id && I.v[k] != TORCH.id && I.v[k] != CHEST.id; String o = id(s);
        if (o.endsWith("_fence")) return n.endsWith("_fence"); if (o.endsWith("_fence_gate")) return !n.endsWith("bars") && !n.endsWith("pane") && (get(s, "facing", "north").matches("north|south") ? (d & 1) == 0 : (d & 1) == 1); if (o.endsWith("_wall") || o.equals("iron_bars") || o.endsWith("pane")) return !n.endsWith("_fence");
        if (o.endsWith("_stairs")) return get(s, "facing", "").equals(FACE[(d + 2) & 3]); return q == 1 && FULL(o);
    }
    static boolean FULL(String o) { return !(o.endsWith("_slab") || o.endsWith("_trapdoor") || o.endsWith("_stairs") || o.endsWith("_bed") || o.endsWith("lantern") && !o.equals("sea_lantern") || o.endsWith("campfire") || o.equals("lectern") || o.endsWith("anvil") || o.equals("grindstone") || o.equals("stonecutter") || o.equals("bell") || o.equals("brewing_stand") || o.endsWith("cauldron") || o.equals("scaffolding") || o.equals("decorated_pot") || o.endsWith("_fence") || o.endsWith("_wall") || o.equals("iron_bars") || o.endsWith("pane") || o.endsWith("leaves") || o.equals("lightning_rod")); }
    private static String stairAt(Volume I, int k, String half) { if (k < 0 || k >= I.v.length) return null; String s = I.blocks.get(k); return s != null && id(s).endsWith("_stairs") && get(s, "half", "bottom").equals(half) ? s : null; }
    private static int dir(String s) { String f = get(s, "facing", "north"); int d = 0; while (!FACE[d].equals(f)) d++; return d; }
    private static boolean free(Volume I, int k, String f, String h) { String s = stairAt(I, k, h); return s == null || !get(s, "facing", "").equals(f); }

    /** A lamp on a bracket: a post of fence, an arm, a lantern on two links. Stands on the ground at (x, z). */
    static void lampPost(Volume I, double x, double y, double z, String wood, double dx, double dz) {
        int d = face(dx, dz); set(I, x, y - 1, z, "minecraft:cobblestone"); set(I, x, y, z, "minecraft:cobblestone_wall"); for (int q = 1; q < 4; q++) set(I, x, y + q, z, wood + "_fence"); set(I, x + DX[d], y + 3, z + DZ[d], wood + "_fence"); set(I, x + DX[d], y + 2, z + DZ[d], "lantern[hanging=true]"); set(I, x, y + 4, z, wood + "_slab[type=bottom]");
    }
}
