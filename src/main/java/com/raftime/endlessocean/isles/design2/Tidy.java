package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;

/** Last hand on a large island: what nothing holds is taken away, by the same rule the audit uses (contact by faces that really touch), and routes start where the sky is open. */
final class Tidy {
    private Tidy() {}
    private static final int ALL = 63; // +x, +z, -x, -z, up, down
    /** Faces with which an exact block reaches its neighbours and can carry them. */
    private static int faces(String s) {
        String n = Joinery.id(s); if (n.endsWith("_fence") || n.endsWith("_wall") || n.equals("iron_bars") || n.endsWith("_pane")) { int m = 48; for (int d = 0; d < 4; d++) { String v = Joinery.get(s, Joinery.FACE[d], "false"); if (!v.equals("false") && !v.equals("none")) m |= 1 << d; } return m; }
        if (n.endsWith("_slab")) return switch (Joinery.get(s, "type", "bottom")) { case "double" -> ALL; case "top" -> 31; default -> 47; };
        if (n.endsWith("_trapdoor")) { if (!Joinery.get(s, "open", "false").equals("true")) return Joinery.get(s, "half", "bottom").equals("top") ? 31 : 47; String f = Joinery.get(s, "facing", "north"); for (int d = 0; d < 4; d++) if (Joinery.FACE[d].equals(f)) return 48 | 1 << (d + 2 & 3); }
        if (n.equals("chain")) return switch (Joinery.get(s, "axis", "y")) { case "x" -> 5; case "z" -> 10; default -> 48; };
        if (n.endsWith("lantern") && !n.equals("sea_lantern") || n.equals("ladder") || n.endsWith("_door") || n.endsWith("carpet") || n.endsWith("candle") || n.startsWith("potted_") || n.endsWith("torch") || n.startsWith("cave_vines") || n.endsWith("_sign") || n.equals("bell")) return 0; return ALL;
    }
    private static boolean bark(String s) { String n = Joinery.id(s); return (n.endsWith("_log") || n.endsWith("_wood")) && !n.startsWith("stripped"); }
    /** Whether a block is of a kind that can lose its hold. */
    private static boolean fixture(String s) { String n = Joinery.id(s); return n.equals("chain") || n.endsWith("lantern") || n.startsWith("cave_vines") || n.startsWith("potted_") || n.equals("flower_pot") || n.endsWith("candle") || n.endsWith("carpet") || n.endsWith("_trapdoor") || n.endsWith("_bed") || n.endsWith("_door") || GREEN.contains(n); }
    /** Takes away solid blocks no chain of faces joins to the ground, then leaves no branch holds. Call after Joinery.finish. Returns how many went. */
    static int loose(LargeKit I) {
        for (Anchor a : I.anchors) if (a.kind().equals(Anchor.CHEST)) { int i = Joinery.index(I, a.x(), a.y(), a.z()); if (I.v[i] == Mat.CHEST.id && I.blocks.get(i) != null && !I.blocks.get(i).contains("chest")) I.blocks.remove(i); } // a chest wins over the paving it was set into
        final int ny = I.ny, nx = I.nx, N = I.v.length; final byte[] v = I.v, tag = I.tag; boolean[] solid = new boolean[256], leaf = new boolean[256]; for (Mat m : Mat.values()) { solid[m.id] = (m.kind == 1 || m.kind == 3) && m != Mat.LAVA && m != Mat.LANTERN && m != Mat.TORCH && m != Mat.SOUL_FIRE; leaf[m.id] = m.block.endsWith("_leaves"); }
        Map<Integer, Integer> odd = new HashMap<>(); Map<String, Integer> seen = new HashMap<>(); BitSet barkAt = new BitSet(N); for (Map.Entry<Integer, String> e : I.blocks.entrySet()) { String t = e.getValue(); Integer f = seen.get(t); if (f == null) seen.put(t, f = faces(t) | (bark(t) ? 64 : 0) | (fixture(t) ? 128 : 0)); if ((f & 63) != ALL) odd.put(e.getKey(), f & 63); if ((f & 64) != 0) barkAt.set(e.getKey()); } BitSet exact = new BitSet(N); for (int k : odd.keySet()) exact.set(k); int[] step = {ny, ny * nx, -ny, -ny * nx, 1, -1}, back = {2, 3, 0, 1, 5, 4}; BitSet held = new BitSet(N); int[] q = new int[1 << 16]; int b = 0, gone = 0;
        java.util.function.IntUnaryOperator face = i -> exact.get(i) ? odd.get(i) : ALL; for (int c = 0; c < I.n2; c++) { int k = c * ny, y = 0; while (y < ny && solid[v[k + y] & 255] && !exact.get(k + y) && tag[k + y] != Volume.WILD) y++; held.set(k, k + y); }
        for (int i = 0; i < N; i++) { if (!solid[v[i] & 255] || held.get(i) || tag[i] == Volume.WILD) continue; int f = face.applyAsInt(i); boolean on = false; for (int d = 0; d < 6 && !on; d++) { int e = i + step[d]; if ((f >> d & 1) == 0 || e < 0 || e >= N || d == 4 && i % ny == ny - 1) continue; on = held.get(e) && (face.applyAsInt(e) >> back[d] & 1) == 1; } if (!on) continue; held.set(i); q[b++] = i;
            while (b > 0) { int j = q[--b], g = face.applyAsInt(j); for (int d = 0; d < 6; d++) { int e = j + step[d]; if ((g >> d & 1) == 0 || e < 0 || e >= N || d == 4 && j % ny == ny - 1 || held.get(e) || !solid[v[e] & 255] || tag[e] == Volume.WILD || (face.applyAsInt(e) >> back[d] & 1) == 0) continue; held.set(e); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = e; } } }
        for (int i = 0; i < N; i++) if (solid[v[i] & 255] && !held.get(i) && tag[i] != Volume.WILD) { String s = I.blocks.get(i); if (s != null && faces(s) == 0) continue; boolean wet = i % ny < I.sea && (v[i + 1] == I.fluid.id || i > ny && v[i - ny] == I.fluid.id || i + ny < N && v[i + ny] == I.fluid.id); v[i] = wet ? I.fluid.id : Mat.AIR.id; tag[i] = Volume.BUILT; I.blocks.remove(i); gone++; }
        // loose ground over a hollow would fall: it turns to stone there
        for (Map.Entry<Integer, String> e : new ArrayList<>(I.blocks.entrySet())) { String t = e.getValue(); if (!t.equals("minecraft:sand") && !t.equals("minecraft:gravel") && !t.equals("minecraft:red_sand")) continue; int i = e.getKey(); v[i] = (t.endsWith("red_sand") ? Mat.RED_SAND : t.endsWith("gravel") ? Mat.GRAVEL : Mat.SAND).id; if (i > 0) { int k = Mat.kind(v[i - 1]); if (k != 1 && k != 3) I.blocks.remove(i); } }
        for (int i = 1; i < N; i++) { int m = v[i]; if (m != Mat.GRAVEL.id && m != Mat.SAND.id && m != Mat.RED_SAND.id || i % ny == 0) continue; int k = Mat.kind(v[i - 1]); if (k != 1 && k != 3) v[i] = m == Mat.GRAVEL.id ? Mat.STONE.id : m == Mat.SAND.id ? Mat.SANDSTONE.id : Mat.TERRACOTTA.id; }
        // leaves: first every tree by itself, then what was built, which may not lean on a tree of the woods (those move when the game plants its own)
        for (int pass = 0; pass < 2; pass++) { final boolean own = pass == 1; BitSet green = new BitSet(N); for (int i = 0; i < N; i++) { if (!leaf[v[i] & 255] || green.get(i) || own && tag[i] == Volume.WILD) continue; boolean on = false; for (int d = 0; d < 6 && !on; d++) { int e = i + step[d]; if (e < 0 || e >= N) continue; int w = v[e]; on = (held.get(e) || !own && tag[e] == Volume.WILD) && (w == Mat.LOG.id || w == Mat.LOG_DARK.id || w == Mat.LOG_PALE.id || w == Mat.LOG_CHERRY.id || barkAt.get(e)); } if (!on) continue; green.set(i); q[b++] = i;
            while (b > 0) { int j = q[--b]; for (int d = 0; d < 6; d++) { int e = j + step[d]; if (e < 0 || e >= N || d == 4 && j % ny == ny - 1 || !leaf[v[e] & 255] || green.get(e) || own && tag[e] == Volume.WILD) continue; green.set(e); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = e; } } }
            for (int i = 0; i < N; i++) if (leaf[v[i] & 255] && !green.get(i) && !(own && tag[i] == Volume.WILD)) { v[i] = 0; I.blocks.remove(i); gone++; } }
        // built air under the sea's level that touches still water would flood: it is water already
        { int[] w = new int[1 << 12]; int m = 0; for (int c = 0; c < I.n2; c++) for (int y = I.sea - 1; y > 0; y--) { int i = c * ny + y; if (v[i] == 0 && tag[i] == Volume.BUILT && damp(v, i, step, I.fluid.id)) { v[i] = I.fluid.id; if (m == w.length) w = Arrays.copyOf(w, m * 2); w[m++] = i; } }
            while (m > 0) { int i = w[--m]; for (int d = 0; d < 6; d++) { int e = i + step[d]; if (d == 4 || e < 0 || e >= N || e % ny == 0 || e % ny >= I.sea || v[e] != 0 || tag[e] != Volume.BUILT) continue; v[e] = I.fluid.id; if (m == w.length) w = Arrays.copyOf(w, m * 2); w[m++] = e; } } }
        for (int i = ny; i < N - ny; i++) if (v[i] == I.fluid.id && i % ny >= I.sea && i % ny < ny - 1) for (int d = 0; d < 6; d++) { int e = i + step[d]; if (e >= 0 && e < N && v[e] == 0) tag[e] = 0; } // beside a spring the air is open air, not a room
        if (seen.keySet().stream().anyMatch(t -> t.startsWith("minecraft:sea_pickle"))) for (int i : new ArrayList<>(I.blocks.keySet())) if (I.blocks.get(i).startsWith("minecraft:sea_pickle") && I.blocks.getOrDefault(i - 1, "").startsWith("minecraft:sea_pickle")) { I.blocks.remove(i); v[i] = 0; }
        // what hung on them, stood on them or was cut in half, until nothing more comes loose
        List<Integer> loose = new ArrayList<>(); for (Map.Entry<Integer, String> e : I.blocks.entrySet()) { Integer f = seen.get(e.getValue()); if (f != null && (f & 128) != 0) loose.add(e.getKey()); }
        for (boolean more = true; more; ) { more = false; for (Iterator<Integer> it = loose.iterator(); it.hasNext(); ) { int i = it.next(); String t = I.blocks.get(i); if (t == null) { it.remove(); continue; } if (i < 1 || i >= N - 1 || !lost(I, i, t, step, leaf)) continue; v[i] = i % ny < I.sea && v[i + 1] == I.fluid.id ? I.fluid.id : 0; I.blocks.remove(i); it.remove(); gone++; more = true; } }
        return gone;
    }
    private static boolean damp(byte[] v, int i, int[] step, byte fluid) { if (v[i + 1] == fluid) return true; for (int d = 0; d < 4; d++) { int e = i + step[d]; if (e >= 0 && e < v.length && v[e] == fluid) return true; } return false; }
    private static final Set<String> SOIL = Set.of("grass_block", "dirt", "coarse_dirt", "podzol", "rooted_dirt", "moss_block", "mud", "muddy_mangrove_roots", "mycelium", "farmland", "dirt_path"), GREEN = Set.of("fern", "short_grass", "tall_grass", "large_fern", "blue_orchid", "poppy", "dandelion", "azure_bluet", "oxeye_daisy", "cornflower", "allium", "azalea", "flowering_azalea", "sweet_berry_bush", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "pink_petals", "lily_of_the_valley");
    private static String at(LargeKit I, int i) { String s = I.blocks.get(i); return s != null ? s : Mat.of(I.v[i] & 255).block; }
    /** Whether an exact block has lost what holds it. */
    private static boolean lost(LargeKit I, int i, String s, int[] step, boolean[] leaf) {
        byte[] v = I.v; String n = Joinery.id(s); boolean up = v[i + 1] == 0 || leaf[v[i + 1] & 255];
        if (n.equals("chain")) return s.contains("axis=y") && (up || v[i + 1] == I.fluid.id); if (n.endsWith("lantern") && !n.equals("sea_lantern")) { if (s.contains("hanging=true")) return up; String b = at(I, i - 1); return v[i - 1] == 0 || leaf[v[i - 1] & 255] || b.contains("_slab") && !b.contains("type=top") && !b.contains("type=double") || Joinery.id(b).endsWith("lantern") && !b.contains("sea_lantern"); }
        if (n.startsWith("cave_vines")) return up || at(I, i + 1).contains("_stairs") && !at(I, i + 1).contains("half=bottom") || at(I, i + 1).contains("_slab");
        if (n.startsWith("potted_") || n.equals("flower_pot") || n.endsWith("candle") || n.endsWith("carpet")) { int m = v[i - 1]; return m == 0 || leaf[m & 255] || n.contains("pot") && at(I, i - 1).contains("decorated_pot"); }
        if (n.endsWith("_trapdoor") && s.contains("open=true") && Mat.kind(v[i - 1]) != 1) { int c = collar(s, i, step); return c < 0 || c >= v.length || v[c] == 0 || leaf[v[c] & 255]; }
        if (GREEN.contains(n) && !s.contains("half=upper")) return !SOIL.contains(Joinery.id(at(I, i - 1))); if (n.endsWith("_bed")) { int d = 0; String f = Joinery.get(s, "facing", "north"); while (!Joinery.FACE[d].equals(f)) d++; int o = s.contains("part=foot") ? i + step[d] : i - step[d]; String t = o < 0 || o >= v.length ? null : I.blocks.get(o); return t == null || !Joinery.id(t).equals(n) || t.contains("part=foot") == s.contains("part=foot"); }
        if (n.endsWith("_door")) { String t = I.blocks.get(s.contains("half=lower") ? i + 1 : i - 1); return t == null || !Joinery.id(t).equals(n); } return false;
    }
    private static int collar(String s, int i, int[] step) { String f = Joinery.get(s, "facing", "north"); int d = 0; while (!Joinery.FACE[d].equals(f)) d++; return i - step[d]; }
    /** Pillars of a few blocks' width that erosion has left under more rock are thickened to a natural waist. Call after the rock is built, before anything is cut into it. */
    static void stout(LargeKit I) {
        int ny = I.ny, nx = I.nx; int[] near = {ny, -ny, ny * nx, -ny * nx}, all = {ny, -ny, ny * nx, -ny * nx, ny * nx + ny, ny * nx - ny, -ny * nx + ny, -ny * nx - ny}; int[] q = new int[10]; List<Integer> fill = new ArrayList<>();
        for (int c = nx * 3; c < I.n2 - nx * 3; c++) { int x = c % nx; if (x < 3 || x >= nx - 3) continue; for (int y = I.sea - 8; y < ny - 5; y++) { int i = c * ny + y; if (Mat.kind(I.v[i]) != 1 || Mat.kind(I.v[i + 1]) != 1) continue; int open = 0; for (int d : near) if (Mat.kind(I.v[i + d]) != 1) open++; if (open < 2) continue;
                int n = 0; q[n++] = i; boolean small = true, over = false; for (int a = 0; a < n && small; a++) { over |= Mat.kind(I.v[Math.min(q[a] + 4, I.v.length - 1)]) == 1; for (int d : near) { int e = q[a] + d; if (e < 0 || e >= I.v.length || Mat.kind(I.v[e]) != 1) continue; boolean had = false; for (int b = 0; b < n; b++) if (q[b] == e) had = true; if (had) continue; if (n >= 9) { small = false; break; } q[n++] = e; } }
                if (small && over) for (int a = 0; a < n; a++) for (int d : all) { int e = q[a] + d; if (e >= 0 && e < I.v.length && Mat.kind(I.v[e]) != 1) { fill.add(e); fill.add((int) I.v[i]); } } } }
        for (int k = 0; k < fill.size(); k += 2) I.v[fill.get(k)] = (byte) (int) fill.get(k + 1);
    }
    /** Routes are walked from the top of the column they start in: where a limb hangs over a landing, start beside it instead. */
    static void origins(LargeKit I) {
        for (int j = 0; j < I.needs.size(); j++) { Volume.Need n = I.needs.get(j); if (n.sail() || I.at(n.ax(), n.az()) < 5) continue; double[] best = null; double d = 12; for (int a = -11; a <= 11; a++) for (int b = -11; b <= 11; b++) { double x = n.ax() + a, z = n.az() + b, q = Math.hypot(a, b); int y = I.inside(x, z) ? I.at(x, z) : -9; if (q < d && y > 0 && y < 5 && I.blocks.containsKey(Joinery.index(I, x, y - 1, z)) | I.tag[Joinery.index(I, x, y - 1, z)] == Volume.BUILT && Joinery.mat(I, x, y - 1, z) != Mat.LOG.id && Joinery.mat(I, x, y - 1, z) != Mat.LOG_CHERRY.id) { d = q; best = new double[]{x, z}; } } if (best != null) I.needs.set(j, new Volume.Need(false, best[0], best[1], n.bx(), n.by(), n.bz(), n.r(), n.name())); }
    }
    /** For the drawing board only (-Dtrace=true): where along the given points the way from (ax, az) stops, with the levels round that place. */
    static void trace(LargeKit I, double ax, double az, List<double[]> way) {
        if (!Boolean.getBoolean("trace")) return; BitSet w = Check.walk(I, ax, az, 5); for (int i = 0; i < way.size(); i++) { double[] q = way.get(i); if (Check.reachedAt(I, w, q[0], q[1], q[2], 1.6)) continue; System.out.printf("stops at %d of %d: %.1f %.1f %.1f%n", i, way.size(), q[0], q[1], q[2]);
            for (int e = -8; e < 9; e++) { StringBuilder b = new StringBuilder(); for (int g = -8; g < 9; g++) { int c = I.cell(q[0] + g, q[2] + e), y0 = (int) q[1] + I.sea; String t = " .... "; for (int y = y0 + 3; y > y0 - 6; y--) if (w.get(c * I.ny + y)) { t = String.format(" o%+d  ", y - y0); break; } if (t.contains("....")) { for (int y = y0 + 3; y > y0 - 6; y--) { int k = Mat.kind(I.get(c, y)); if (k == 1 || k == 3) { t = String.format(" #%+d  ", y - y0 + 1); break; } } } b.append(t); } System.out.println(b); } return; }
        System.out.println("way is whole");
    }
}
