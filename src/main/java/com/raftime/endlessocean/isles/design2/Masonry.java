package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;

/**
 * Exact blocks on a Volume: writes "spruce_stairs[facing=east]" with a stand-in material that is right for walking and support, then joins fences, walls, panes and stair corners
 * the way the game would, and finds whatever hangs in the air. Columns c = z * nx + x, levels y above the sea (0 = first block over water).
 */
public final class Masonry {
    static final String[] DIR = {"north", "east", "south", "west"}; static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    public final Volume I; /** Every block set through here. */ public final BitSet mine = new BitSet();
    private static final Map<String, Mat> PLAIN = new HashMap<>(); private static final Map<String, Mat> LOOK = new java.util.concurrent.ConcurrentHashMap<>();
    static { for (Mat a : Mat.values()) if (a.kind == 1 || a == Mat.SEA_LANTERN || a == Mat.GLOWSTONE || a == Mat.SHROOMLIGHT || a == Mat.AMETHYST || a == Mat.MAGMA) if (a != Mat.CHEST && a != Mat.PATH && a != Mat.SAND && a != Mat.RED_SAND && a != Mat.GRAVEL && !a.block.endsWith("_log") && !a.name().startsWith("GRASS_")) PLAIN.putIfAbsent(a.block, a); }
    public Masonry(Volume v) { I = v; }

    // ---------------------------------------------------------------- one block
    int i(int c, int y) { return c * I.ny + y + I.sea; }
    boolean in(int c, int y) { return c >= 0 && c < I.n2 && y + I.sea > 0 && y + I.sea < I.ny; }
    /** Neighbour column, or -1 at the edge. */
    int by(int c, int d) { int x = c % I.nx + DX[d], z = c / I.nx + DZ[d]; return x < 0 || z < 0 || x >= I.nx || z >= I.nz ? -1 : z * I.nx + x; }
    Mat mat(int c, int y) { return in(c, y) ? Mat.of(I.get(c, y + I.sea) & 255) : Mat.STONE; }
    /** Full name with properties of what stands here, without the namespace. */
    String at(int c, int y) { if (!in(c, y)) return "stone"; String s = I.blocks.get(i(c, y)); return s != null ? s.startsWith("minecraft:") ? s.substring(10) : s : Mat.of(I.get(c, y + I.sea) & 255).block; }
    static String id(String s) { int b = s.indexOf('['); return b < 0 ? s : s.substring(0, b); }
    static String prop(String s, String k) { int b = s.indexOf(k + "="); if (b < 0) return ""; b += k.length() + 1; int e = b; while (e < s.length() && s.charAt(e) != ',' && s.charAt(e) != ']') e++; return s.substring(b, e); }
    public void set(int c, int y, String s) {
        if (!in(c, y)) return; int k = i(c, y); if (s.equals("air") || s.equals("water")) { I.blocks.remove(k); I.built(() -> I.set(c, y + I.sea, s.equals("air") ? Mat.AIR : Mat.WATER)); mine.clear(k); return; }
        Mat p = s.indexOf('[') < 0 ? PLAIN.get(s) : null; mine.set(k); if (p != null) { I.blocks.remove(k); I.built(() -> I.set(c, y + I.sea, p)); } else I.block(c, y + I.sea, id(s).indexOf(':') > 0 ? s : "minecraft:" + s, look(id(s)));
    }
    /** Only where there is room: air, water or a plant. */
    public void fill(int c, int y, String s) { if (in(c, y) && !hard(c, y)) set(c, y, s); }
    boolean wild(int c, int y) { return in(c, y) && I.tag[i(c, y)] == Volume.WILD; }
    /** Something a foot or a post can rest on. */
    boolean hard(int c, int y) { return !in(c, y) || firm(i(c, y)); }
    private boolean firm(int i) { return (Mat.kind(I.v[i] & 255) & 1) == 1 && I.tag[i] != Volume.WILD; }
    /** Ground of the island itself, not of a building. */
    boolean own(int c, int y) { return in(c, y) && hard(c, y) && !mine.get(i(c, y)); }
    boolean wet(int c, int y) { return mat(c, y) == Mat.WATER; }
    /** Level of the feet on the highest ground here, plants and water left out. */
    public int ground(int c) { return under(c, I.ny - 2 - I.sea); }

    /** The same, looking down from a level: what lies under the eaves. */
    public int under(int c, int y) { if (!in(c, y)) return y + 1; int o = c * I.ny, k = y + I.sea; while (k > 0 && !firm(o + k)) k--; return k - I.sea + 1; }

    /** Stand-in material: kind 4 where one can walk through, 1 where not. */
    static Mat look(String n) {
        return LOOK.computeIfAbsent(n, s -> {
            for (String w : new String[]{"_door", "carpet", "_sign", "banner", "ladder", "torch", "pressure_plate", "button", "cobweb", "vine", "candle", "_sapling", "fern", "grass", "lily", "roots", "lichen", "tulip", "poppy", "daisy", "allium", "orchid", "cornflower", "dandelion", "bush", "wheat", "carrots", "beetroots", "potatoes", "melon_stem", "rail", "tripwire", "scaffolding", "dead_", "azure", "sweet_berry", "torchflower", "kelp", "seagrass", "petals", "propagule", "bell_"}) if (s.contains(w) && !s.equals("grass_block") && !s.equals("mangrove_roots") && !s.equals("muddy_mangrove_roots") && !s.endsWith("azalea_bush")) return Mat.BAMBOO;
            if (s.equals("snow")) return Mat.BAMBOO; if (s.equals("lantern")) return Mat.LANTERN; if (s.equals("soul_lantern")) return Mat.SOUL_FIRE; if (s.equals("chest")) return Mat.CHEST; if (s.contains("leaves")) return Mat.LEAVES;
            if (s.contains("mangrove") || s.contains("acacia") || s.equals("bricks") || s.contains("terracotta")) return Mat.PLANKS_RED; if (s.contains("dark_oak") || s.contains("spruce") || s.contains("mud")) return Mat.PLANKS_DARK; if (s.contains("bamboo") || s.contains("jungle") || s.contains("oak") || s.contains("birch") || s.contains("barrel") || s.contains("hay") || s.contains("table") || s.contains("bee")) return Mat.PLANKS;
            if (s.contains("blackstone") || s.contains("basalt")) return Mat.BRICK_BLACK; if (s.contains("deepslate")) return Mat.BRICK_DEEP; if (s.contains("sandstone") || s.contains("quartz") || s.contains("calcite") || s.contains("diorite")) return Mat.QUARTZ; if (s.contains("copper")) return s.contains("weathered") || s.contains("oxidized") ? Mat.VERDIGRIS : Mat.COPPER;
            if (s.contains("wool") || s.contains("_bed") || s.contains("concrete")) return s.contains("red") || s.contains("orange") ? Mat.WOOL_RED : s.contains("blue") || s.contains("cyan") || s.contains("purple") ? Mat.WOOL_BLUE : Mat.WOOL_WHITE; return Mat.BRICK; });
    }

    // ---------------------------------------------------------------- joints
    private static final String[] PART = {"stairs", "slab", "fence", "_wall", "pane", "bars", "chain", "lantern", "chest", "bed", "pot", "cauldron", "lectern", "bell", "trapdoor", "campfire", "brewing", "stonecutter", "grindstone", "anvil", "composter", "hopper", "rod", "head", "port_bench", "candle", "cake", "conduit", "dirt_path", "farmland", "amethyst_cluster", "amethyst_bud", "lightning", "dripstone", "enchanting", "ladder", "decorated", "roots_", "cactus", "bamboo[", "leaves", "bamboo_sapling", "snow["};
    /** Whether the side of the block at c that looks toward direction d is a full square. */
    boolean square(int c, int y, int d) {
        if (!in(c, y)) return false; String s = at(c, y), n = id(s); if (n.endsWith("_door")) return prop(s, "facing").equals(DIR[d + 2 & 3]); /* a shut door fills the side it was hung on */ if (n.endsWith("_trapdoor")) return prop(s, "open").equals("true") && prop(s, "facing").equals(DIR[d + 2 & 3]); if (!hard(c, y)) return false; if (n.endsWith("_stairs")) return prop(s, "facing").equals(DIR[d]) && !prop(s, "shape").startsWith("outer") || prop(s, "shape").startsWith("inner") && (DIR[d].equals(DIR[(dir(prop(s, "facing")) + (prop(s, "shape").endsWith("left") ? 3 : 1)) & 3]));
        if (n.endsWith("_slab")) return prop(s, "type").equals("double"); if (n.endsWith("_trapdoor")) return false; if (n.contains("cobweb")) return false; for (String p : PART) if ((n + "[").contains(p)) return false; Mat m = mat(c, y); return m != Mat.LANTERN && m != Mat.TORCH && m != Mat.SOUL_FIRE;
    }
    static int dir(String s) { for (int d = 0; d < 4; d++) if (DIR[d].equals(s)) return d; return 0; }
    private static boolean fence(String n) { return n.endsWith("_fence"); }
    private static boolean gate(String s, int d) { return id(s).endsWith("_fence_gate") && (dir(prop(s, "facing")) & 1) != (d & 1); }
    private static boolean pane(String n) { return n.endsWith("_pane") || n.equals("glass_pane") || n.equals("iron_bars"); }
    private static boolean wall(String n) { return n.endsWith("_wall"); }
    /** Joins everything set through here. Call once when all is built. */
    public void join() {
        for (int k = mine.nextSetBit(0); k >= 0; k = mine.nextSetBit(k + 1)) if (at(k / I.ny, k % I.ny - I.sea).matches("lantern\\[hanging=true.*|chain\\[axis=y.*")) { // a lamp needs a block that is whole underneath
            int c = k / I.ny, y = k % I.ny - I.sea + 1; String s = at(c, y), n = id(s); if (n.endsWith("_slab") && prop(s, "type").equals("top") || n.endsWith("_stairs") && half(s).equals("top")) set(c, y, n.replace("_stairs", "_slab") + "[type=double]"); }
        for (int k = mine.nextSetBit(0); k >= 0; k = mine.nextSetBit(k + 1)) { // corners first, fences look at them
            int c = k / I.ny, y = k % I.ny - I.sea; String s = at(c, y), n = id(s); if (n.endsWith("_stairs")) { String t = corner(c, y, s); if (!t.equals("straight")) set(c, y, with(s, "shape", t)); } }
        for (int k = mine.nextSetBit(0); k >= 0; k = mine.nextSetBit(k + 1)) {
            int c = k / I.ny, y = k % I.ny - I.sea; String s = at(c, y), n = id(s); boolean f = fence(n), p = pane(n), w = wall(n); if (!f && !p && !w) continue; StringBuilder b = new StringBuilder(n).append('['); boolean[] on = new boolean[4]; int cnt = 0;
            for (int d = 0; d < 4; d++) { int e = by(c, d); if (e < 0) continue; String t = at(e, y), m = id(t); boolean sq = square(e, y, d + 2 & 3) && !m.contains("leaves") && !m.contains("pumpkin") && !m.equals("melon"); on[d] = f ? sq || fence(m) && !m.startsWith("nether") || gate(t, d) : p ? sq || pane(m) || wall(m) : sq || wall(m) || pane(m) || gate(t, d); if (on[d]) cnt++; }
            if (w) { // a wall is tall where something stands on it, and keeps its post unless it runs straight through
                String over = at(c, y + 1), on2 = id(over); boolean full = hard(c, y + 1); boolean line = cnt == 2 && (on[0] && on[2] || on[1] && on[3]) || cnt == 4; boolean up = !line || full && (!wall(on2) && !id(over).endsWith("_slab") && !solidTop(over) || wall(on2) && post(c, y + 1)); if (line && full && solidTop(over)) up = false;
                for (int d = 0; d < 4; d++) b.append(d > 0 ? "," : "").append(DIR[d]).append('=').append(!on[d] ? "none" : full && (solidTop(over) || wall(on2) && arm(c, y + 1, d)) ? "tall" : "low"); b.append(",up=").append(up);
            } else for (int d = 0; d < 4; d++) b.append(d > 0 ? "," : "").append(DIR[d]).append('=').append(on[d]);
            if (s.contains("waterlogged=true")) b.append(",waterlogged=true"); set(c, y, b.append(']').toString());
        }
    }
    private boolean solidTop(String s) { String n = id(s); for (String p : PART) if ((n + "[").contains(p)) return n.endsWith("_slab") && !prop(s, "type").equals("top") || n.endsWith("_stairs") && !prop(s, "half").equals("top"); return true; }
    private boolean arm(int c, int y, int d) { int e = by(c, d); return e >= 0 && (square(e, y, d + 2 & 3) || wall(id(at(e, y))) || pane(id(at(e, y)))); }
    private boolean post(int c, int y) { boolean a = arm(c, y, 0), b = arm(c, y, 1), e = arm(c, y, 2), f = arm(c, y, 3); return !(a && e && !b && !f || b && f && !a && !e || a && b && e && f) || (wall(id(at(c, y + 1))) ? post(c, y + 1) : hard(c, y + 1) && !id(at(c, y + 1)).endsWith("_slab") && !solidTop(at(c, y + 1))); }
    static String with(String s, String k, String v) { int b = s.indexOf('['); String n = b < 0 ? s + "[" + k + "=" + v + "]" : prop(s, k).isEmpty() ? s.substring(0, s.length() - 1) + "," + k + "=" + v + "]" : s.replaceFirst(k + "=[a-z0-9_]+", k + "=" + v); return n; }
    private String corner(int c, int y, String s) {
        int f = dir(prop(s, "facing")); String h = half(s); int a = by(c, f), b = by(c, f + 2 & 3); String t = a < 0 ? "" : at(a, y); if (stair(t, h)) { int g = dir(prop(t, "facing")); if ((g & 1) != (f & 1) && takes(c, y, f, h, g + 2 & 3)) return g == (f + 3 & 3) ? "outer_left" : "outer_right"; }
        t = b < 0 ? "" : at(b, y); if (stair(t, h)) { int g = dir(prop(t, "facing")); if ((g & 1) != (f & 1) && takes(c, y, f, h, g)) return g == (f + 3 & 3) ? "inner_left" : "inner_right"; } return "straight";
    }
    private static String half(String s) { return prop(s, "half").equals("top") ? "top" : "bottom"; }
    private static boolean stair(String s, String h) { return id(s).endsWith("_stairs") && half(s).equals(h); }
    private boolean takes(int c, int y, int f, String h, int d) { int e = by(c, d); if (e < 0) return true; String t = at(e, y); return !stair(t, h) || dir(prop(t, "facing")) != f; }

    // ---------------------------------------------------------------- support
    /** Blocks set through here that no chain of touching faces joins to the ground, and fixtures without the face they hang on. */
    public List<String> loose() { List<String> bad = new ArrayList<>(); fault(mine, (k, why) -> { int c = k / I.ny; bad.add(id(at(c, k % I.ny - I.sea)) + " " + why + " at " + (c % I.nx - I.nx / 2) + " " + (k % I.ny - I.sea) + " " + (c / I.nx - I.nz / 2)); }); return bad; }
    /** The same for a part of the works, as cells. */
    List<Integer> unheld(BitSet part) { List<Integer> l = new ArrayList<>(); fault(part, (k, why) -> l.add(k)); return l; }
    private void fault(BitSet mine, java.util.function.BiConsumer<Integer, String> bad) {
        BitSet ok = new BitSet(); ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int k = mine.nextSetBit(0); k >= 0; k = mine.nextSetBit(k + 1)) { int c = k / I.ny, y = k % I.ny - I.sea; if (!hard(c, y)) continue; boolean g = own(c, y - 1) && !at(c, y).endsWith("_slab[type=top]"); for (int d = 0; d < 4 && !g; d++) { int e = by(c, d); g = e >= 0 && own(e, y); } if (g) { ok.set(k); q.add(k); } }
        while (!q.isEmpty()) { int k = q.poll(), c = k / I.ny, y = k % I.ny - I.sea; for (int d = 0; d < 6; d++) { int e = d < 4 ? by(c, d) : c, f = d == 4 ? y - 1 : d == 5 ? y + 1 : y; if (e < 0 || !in(e, f) || d == 4 && (at(c, y).endsWith("_slab[type=top]") || at(e, f).endsWith("_slab[type=bottom]")) || d == 5 && (at(c, y).endsWith("_slab[type=bottom]") || at(e, f).endsWith("_slab[type=top]"))) continue; int j = i(e, f); if (mine.get(j) && !ok.get(j) && hard(e, f)) { ok.set(j); q.add(j); } } }
        for (int k = mine.nextSetBit(0); k >= 0; k = mine.nextSetBit(k + 1)) { int c = k / I.ny, y = k % I.ny - I.sea; String s = at(c, y), n = id(s), why = null; if (hard(c, y) && !ok.get(k)) why = "floats";
            else if (n.endsWith("lantern") && !n.startsWith("sea")) { if (prop(s, "hanging").equals("true") ? !hard(c, y + 1) : !hard(c, y - 1)) why = "hangs on nothing"; } else if (n.equals("chain") && !hard(c, y + 1) && prop(s, "axis").matches("|y")) why = "hangs on nothing"; else if (n.contains("carpet") || n.contains("pressure_plate") || n.endsWith("_door") && prop(s, "half").equals("lower") || n.endsWith("candle") || n.startsWith("potted") || n.equals("flower_pot")) { if (!hard(c, y - 1)) why = "stands on nothing"; }
            else if (n.contains("wall_") && !prop(s, "facing").isEmpty() || n.equals("ladder")) { int e = by(c, dir(prop(s, "facing")) + 2 & 3); if (e < 0 || !hard(e, y)) why = "has no wall"; }
            if (why == null && n.endsWith("_door") && !id(at(c, prop(s, "half").equals("lower") ? y + 1 : y - 1)).equals(n)) why = "is half a door"; if (why == null && n.endsWith("_fence_gate") && !hard(c, y - 1)) { boolean on = false; for (int d = 0; d < 4; d++) { int e = by(c, d); on |= e >= 0 && hard(e, y); } if (!on) why = "hangs on nothing"; }
            if (why != null) bad.accept(k, why); }
    }
}
