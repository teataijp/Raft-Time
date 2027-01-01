package com.raftime.endlessocean.isles.build;

import java.util.*;

/**
 * Is everything on an island held up? Reads the blocks as the game will place them, exact states included, and names what is not, with coordinates in the design's own
 * terms (x, z centred, y above the sea), so it can be found in the code. For designers, by Audit: too slow for every island a player meets.
 *
 * Contact is by faces: a slab gives none at its open half, a chain only at its ends, a corner never counts. Chains may carry a hanging deck, never rock.
 * Findings with must = true break the construction standard; the others are for a pair of eyes (a bold overhang, a fence that does not join).
 */
public final class Support {
    public record Finding(boolean must, String kind, int x, int y, int z, int n, String what) {
        @Override public String toString() { return (must ? "" : "(look) ") + kind + " at " + x + " " + y + " " + z + (n > 1 ? ", " + n + " blocks" : "") + ": " + what; }
    }
    // faces: north -z, east +x, south +z, west -x, up, down
    private static final int N = 1, E = 2, S = 4, W = 8, U = 16, D = 32, SIDES = 15, ALL = 63; private static final String[] FACE = {"north", "east", "south", "west", "up", "down"};
    private static final int[] BACK = {2, 3, 0, 1, 5, 4};
    /** SOLID carries, FRAME carries but is thin, ROPE carries only by its ends, HUNG is held by something and carries nothing. */
    private enum Sort { AIR, WET, SOLID, FRAME, LEAF, ROPE, HUNG }

    /** One block state: touch = faces where it reaches its neighbour, firm = faces something flat can be fixed to, mid = faces a lamp or chain can be fixed to, host = the face that holds it (-1 none asked). */
    private static final class State {
        final String text, name; final Map<String, String> p = new HashMap<>(); Sort sort = Sort.SOLID; int touch = ALL, firm = ALL, mid = ALL, host = -1; boolean full = true;
        State(String t) {
            text = t; int b = t.indexOf('['); String q = b < 0 ? t : t.substring(0, b); name = q.startsWith("minecraft:") ? q.substring(10) : q; if (b > 0) for (String w : t.substring(b + 1, t.length() - 1).split(",")) { int e = w.indexOf('='); if (e > 0) p.put(w.substring(0, e).trim(), w.substring(e + 1).trim()); }
            String n = name; int f = face(get("facing", "north"));
            if (n.equals("air") || n.equals("cave_air")) set(Sort.AIR, 0, 0, 0);
            else if (n.equals("water") || n.equals("lava") || n.equals("bubble_column")) set(Sort.WET, 0, 0, 0);
            else if (n.endsWith("_leaves")) set(Sort.LEAF, ALL, 0, 0);
            else if (n.endsWith("_slab")) { String k = get("type", "bottom"); if (!k.equals("double")) { int m = k.equals("top") ? U : D; set(Sort.FRAME, m | SIDES, m, m); } }
            else if (n.endsWith("_stairs")) { int m = get("half", "bottom").equals("top") ? U : D, k = get("shape", "straight").startsWith("outer") ? 0 : 1 << f; set(Sort.FRAME, ALL, m | k, m | k); }
            else if (n.endsWith("_wall_hanging_sign")) { set(Sort.HUNG, 0, 0, 0); host = -2; }
            else if (n.endsWith("_hanging_sign")) hung(4);
            else if (n.endsWith("_wall_sign") || n.endsWith("wall_banner") || n.endsWith("wall_torch") || n.endsWith("_wall_fan") || n.endsWith("_wall_head") || n.endsWith("_wall_skull") || n.equals("ladder") || n.equals("tripwire_hook")) hung(BACK[f]);
            else if (n.endsWith("_fence") || n.endsWith("_wall") || n.equals("iron_bars") || n.endsWith("glass_pane")) { int m = U | D; boolean told = false; for (int i = 0; i < 4; i++) { String k = p.get(FACE[i]); if (k != null) told = true; if (k != null && !k.equals("false") && !k.equals("none")) m |= 1 << i; } set(Sort.FRAME, told ? m : ALL, 0, U | D); }
            else if (n.endsWith("_fence_gate")) set(Sort.FRAME, f % 2 == 0 ? E | W : N | S, 0, 0);
            else if (n.endsWith("_trapdoor")) { boolean top = get("half", "bottom").equals("top"); if (get("open", "false").equals("true")) set(Sort.FRAME, 1 << BACK[f] | U | D, 1 << BACK[f], 1 << BACK[f]); else set(Sort.FRAME, SIDES | (top ? U : D), top ? U : D, top ? U : D); }
            else if (n.endsWith("_door")) { set(Sort.HUNG, D | U, 0, 0); host = get("half", "lower").equals("lower") ? 5 : -1; }
            else if (n.endsWith("_bed")) set(Sort.FRAME, D | SIDES, 0, 0);
            else if (n.equals("chain")) { String a = get("axis", "y"); int m = a.equals("y") ? U | D : a.equals("x") ? E | W : N | S; set(Sort.ROPE, m, 0, m); }
            else if (n.equals("lantern") || n.equals("soul_lantern")) hung(get("hanging", "false").equals("true") ? 4 : 5);
            else if (n.equals("bell")) { String a = get("attachment", "floor"); hung(a.equals("floor") ? 5 : a.equals("ceiling") ? 4 : f); }
            else if (n.endsWith("_button") || n.equals("lever")) { String a = get("face", "wall"); hung(a.equals("floor") ? 5 : a.equals("ceiling") ? 4 : BACK[f]); }
            else if (n.endsWith("amethyst_bud") || n.equals("amethyst_cluster")) hung(BACK[face(get("facing", "up"))]);
            else if (n.equals("pointed_dripstone")) { hung(get("vertical_direction", "up").equals("up") ? 5 : 4); mid = U | D; }
            else if (n.equals("vine") || n.equals("glow_lichen") || n.equals("sculk_vein")) { set(Sort.HUNG, 0, 0, 0); host = -3; }
            else if (n.equals("cocoa")) hung(f);
            else if (n.equals("hanging_roots") || n.equals("spore_blossom") || n.startsWith("cave_vines") || n.startsWith("weeping_vines") || n.equals("mangrove_propagule") && get("hanging", "false").equals("true")) { hung(4); mid = D; }
            else if (n.equals("lightning_rod") || n.equals("end_rod")) { int k = face(get("facing", "up")); set(Sort.FRAME, 1 << k | 1 << BACK[k], 0, 1 << k | 1 << BACK[k]); }
            else if (n.equals("lily_pad")) { set(Sort.HUNG, 0, 0, 0); host = -4; }
            else if (laid(n)) { hung(5); mid = plantStack(n) ? U : 0; }
            else if (n.equals("farmland") || n.equals("dirt_path")) { firm = D | SIDES; full = false; }
            else if (n.contains("glass") || n.equals("ice") || n.equals("sea_lantern") || n.equals("glowstone")) full = false; // whole, but a chest opens under it
            else if (small(n)) set(Sort.FRAME, D | SIDES, 0, U);
            if (sort != Sort.SOLID) full = false;
        }
        private void set(Sort s, int t, int f, int m) { sort = s; touch = t; firm = f; mid = m; }
        private void hung(int h) { set(Sort.HUNG, 1 << h, 0, 0); host = h; }
        String get(String k, String d) { return p.getOrDefault(k, d); }
        boolean falls() { return name.equals("sand") || name.equals("red_sand") || name.equals("gravel") || name.endsWith("_concrete_powder") || name.endsWith("anvil"); }
        /** A plant that carries more of itself. */
        static boolean plantStack(String n) { return n.equals("bamboo") || n.equals("sugar_cane") || n.equals("cactus") || n.startsWith("twisting_vines") || n.startsWith("kelp") || n.startsWith("big_dripleaf"); }
        private static final Set<String> LAID = Set.of("torch", "soul_torch", "redstone_torch", "rail", "powered_rail", "detector_rail", "redstone_wire", "repeater", "comparator", "cake", "snow", "short_grass", "endlessocean:dry_grass", "tall_grass", "fern", "large_fern", "dead_bush", "seagrass", "tall_seagrass", "kelp", "kelp_plant", "sea_pickle", "turtle_egg", "pink_petals", "sugar_cane", "bamboo", "cactus", "sweet_berry_bush", "wheat", "carrots", "potatoes", "beetroots", "melon_stem", "pumpkin_stem", "nether_wart", "crimson_roots", "warped_roots", "nether_sprouts", "crimson_fungus", "warped_fungus", "brown_mushroom", "red_mushroom", "azalea", "flowering_azalea", "small_dripleaf", "big_dripleaf", "big_dripleaf_stem", "flower_pot", "twisting_vines", "twisting_vines_plant", "chorus_flower",
            "poppy", "dandelion", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley", "wither_rose", "torchflower", "sunflower", "lilac", "rose_bush", "peony", "pitcher_plant", "campfire", "soul_campfire");
        static boolean laid(String n) { return LAID.contains(n) || n.endsWith("_sapling") || n.endsWith("carpet") || n.endsWith("_pressure_plate") || n.endsWith("_sign") || n.endsWith("_banner") || n.endsWith("candle") || n.endsWith("_coral") || n.endsWith("_coral_fan") || n.startsWith("potted_") || n.endsWith("_head") && !n.startsWith("piston") || n.endsWith("_skull"); }
        private static final Set<String> SMALL = Set.of("chest", "trapped_chest", "ender_chest", "lectern", "composter", "cauldron", "water_cauldron", "lava_cauldron", "brewing_stand", "enchanting_table", "stonecutter", "decorated_pot", "hopper", "conduit", "daylight_detector", "scaffolding", "cobweb", "mangrove_roots", "grindstone");
        static boolean small(String n) { return SMALL.contains(n) || n.endsWith("anvil") || n.endsWith("shulker_box"); }
        private static int face(String s) { for (int i = 0; i < 6; i++) if (FACE[i].equals(s)) return i; return 0; }
    }

    private final Volume v; private final int[] step; private final List<State> table = new ArrayList<>(); private final Map<String, Integer> ids = new HashMap<>(); private final char[] at; private final BitSet held, exact; /** Everything that is not plain rock, water or air, in order: most rules ask nothing else. */ private int[] odd = new int[1 << 12]; private int odds; private final List<Finding> out = new ArrayList<>(); private final Map<String, Integer> many = new LinkedHashMap<>();
    /** How many findings of one kind are written out one by one. */
    private static final int EACH = 6;

    private Support(Volume v) {
        this.v = v; int ny = v.ny, n = v.v.length; step = new int[]{-v.nx * ny, ny, v.nx * ny, -ny, 1, -1}; at = new char[n]; held = new BitSet(n); char[] usual = new char[256]; char air = id("air"); for (Mat m : Mat.values()) usual[m.ordinal()] = id(v.looks.getOrDefault(m, m.block));
        for (int i = 0; i < n; i++) at[i] = v.tag[i] == Volume.WILD ? air : usual[v.v[i] & 255];
        exact = new BitSet(n); v.blocks.forEach((i, s) -> { at[i] = id(s); exact.set(i); }); boolean[] seek = Mat.set(Mat.LANTERN, Mat.SOUL_FIRE, Mat.TORCH, Mat.VINE, Mat.FLOWERS, Mat.WHEAT, Mat.KELP);
        for (int i = 0; i < n; i++) if (seek[v.v[i] & 255] && v.tag[i] != Volume.WILD && !exact.get(i)) fit(i, Mat.of(v.v[i] & 255));
        boolean[] plain = new boolean[table.size()]; for (int k = 0; k < plain.length; k++) { Sort q = table.get(k).sort; plain[k] = q == Sort.AIR || q == Sort.WET || q == Sort.SOLID; } for (int i = 0; i < n; i++) if (!plain[at[i]] || exact.get(i) && table.get(at[i]).sort == Sort.SOLID) { odd = more(odd, odds); odd[odds++] = i; }
    }
    private char id(String s) { Integer k = ids.get(s); if (k == null) { ids.put(s, k = table.size()); table.add(new State(s)); } return (char) (int) k; }
    private State st(int i) { return table.get(at[i]); }
    private int next(int i, int d) { int y = i % v.ny, c = i / v.ny, x = c % v.nx, z = c / v.nx; if (d == 0 && z == 0 || d == 1 && x == v.nx - 1 || d == 2 && z == v.nz - 1 || d == 3 && x == 0 || d == 4 && y == v.ny - 1 || d == 5 && y == 0) return -1; return i + step[d]; }
    private boolean solidMat(int i) { return v.tag[i] != Volume.WILD && (Mat.KIND[v.v[i] & 255] & 1) == 1; }
    /** The same choices as IslePlacer.fit, for materials that look for their hold by themselves. */
    private void fit(int i, Mat m) {
        String look = v.looks.get(m); boolean down = i % v.ny > 0 && solidMat(i - 1), up = i % v.ny < v.ny - 1 && solidMat(i + 1);
        switch (m) {
            case LANTERN, SOUL_FIRE -> { if (look != null && !look.contains("lantern") || down) return; if (up) at[i] = id(m.block + "[hanging=true]"); else { at[i] = id("sea_lantern"); find(true, "lamp in mid-air", i, 1, "nothing above or below; the game puts a froglight here"); } }
            case TORCH -> { if (down || look != null) return; for (int d = 0; d < 4; d++) { int j = next(i, d); if (j >= 0 && solidMat(j)) { at[i] = id("wall_torch[facing=" + FACE[BACK[d]] + "]"); return; } } at[i] = id("glowstone"); find(true, "lamp in mid-air", i, 1, "a torch without floor or wall; the game puts glowstone here"); }
            default -> { if (!down || m == Mat.VINE) at[i] = id("air"); } // the game leaves out plants without ground, and vines find their wall
        }
    }

    // ---------------------------------------------------------------- the findings
    public static List<Finding> findings(Volume v) { Support s = new Support(v); s.joined(); s.fixtures(); s.arms(); s.stems(); s.foliage(); s.chests(); s.many.forEach((k, n) -> { if (n > EACH) s.out.add(new Finding(!k.startsWith("?"), k.startsWith("?") ? k.substring(1) : k, 0, 0, 0, 1, "and " + (n - EACH) + " more of these elsewhere")); }); return s.out; }
    /**
     * For the game, on an island nobody has seen in the audit: takes away small things that nothing holds (a lamp, a tuft of leaves, a loose plank), which spares drawing the whole island again.
     * Never touches what the island is played by: chests, doors, beds, and anything a hook or label stands on. Gives the faults that are left.
     */
    public static List<Finding> mend(Volume v) {
        for (int pass = 0; ; pass++) {
            Support s = new Support(v); s.waste = new BitSet(); s.joined(); s.fixtures(); s.arms(); s.stems(); s.foliage(); s.chests(); BitSet w = s.waste; for (Anchor a : v.anchors) { int c = v.cell(a.x(), a.z()), y = a.y() + v.sea; if (c >= 0) for (int k = -1; k < 3; k++) if (y + k >= 0 && y + k < v.ny) w.clear(c * v.ny + y + k); }
            if (w.isEmpty() || pass == 3) return s.out.stream().filter(Finding::must).toList();
            for (int i = w.nextSetBit(0); i >= 0; i = w.nextSetBit(i + 1)) { boolean wet = false; if (i % v.ny < v.sea) for (int d = 0; d < 5; d++) { int j = s.next(i, d); if (j >= 0 && v.v[j] == v.fluid.id) wet = true; } v.v[i] = wet ? v.fluid.id : 0; v.tag[i] = Volume.AUTO; v.blocks.remove(i); }
        }
    }
    private BitSet waste; /** A loose piece larger than this is part of the picture, and worth another drawing. */ private static final int SCRAP = 40;
    private void drop(int i) { if (waste != null) waste.set(i); }
    private void drop(int[] w, int e) { if (waste != null && e <= SCRAP) for (int k = 0; k < e; k++) waste.set(w[k]); }
    private void find(boolean must, String kind, int i, int n, String what) { if (many.merge((must ? "" : "?") + kind, 1, Integer::sum) > EACH) return; int c = i / v.ny; out.add(new Finding(must, kind, (int) Math.floor(v.X[c]), i % v.ny - v.sea, (int) Math.floor(v.Z[c]), n, what)); }
    private static boolean carries(State s) { return s.sort == Sort.SOLID || s.sort == Sort.FRAME; }

    /** Spreads from the seabed through every pair of faces that meet. What is left hangs in the air, or on chains. */
    private void joined() {
        int ny = v.ny, n = at.length, b = 0; int[] q = new int[1 << 16]; boolean[] solid = new boolean[table.size()], bears = new boolean[solid.length]; for (int k = 0; k < solid.length; k++) { solid[k] = table.get(k).sort == Sort.SOLID; bears[k] = carries(table.get(k)); }
        // whole columns up from the seabed need no search; from them it goes sideways and into thin things
        for (int c = 0; c < v.n2; c++) { int y = 0; while (y < ny && solid[at[c * ny + y]]) y++; held.set(c * ny, c * ny + y); }
        for (int c = 0; c < v.n2; c++) for (int i = c * ny, e = held.nextClearBit(i); i < e && i < (c + 1) * ny; i++) for (int d = 0; d < 5; d++) { int j = next(i, d); if (j >= 0 && bears[at[j]] && !held.get(j)) { q = more(q, b); q[b++] = i; break; } }
        spread(q, b); BitSet rope = new BitSet(n), seen = new BitSet(n);
        // chains fixed to something that stands, from above or from the side
        for (int k0 = 0; k0 < odds; k0++) { int i = odd[k0]; if (st(i).sort == Sort.ROPE && !rope.get(i)) for (int d = 0; d < 5; d++) { if ((st(i).touch >> d & 1) == 0) continue; int j = next(i, d); if (j < 0 || !held.get(j) || (st(j).mid >> BACK[d] & 1) == 0) continue; int e = BACK[d]; for (int k = i; k >= 0 && st(k).sort == Sort.ROPE && (st(k).touch >> e & 1) == 1; k = next(k, e)) rope.set(k); } }
        int[] w = new int[1 << 12];
        for (int i = 0; i < n; i++) {
            if (held.get(i) || seen.get(i) || !carries(st(i))) continue; int a = 0, e = 0, ties = 0; boolean rock = true; Map<String, Integer> names = new HashMap<>(); w[e++] = i; seen.set(i);
            while (a < e) { int k = w[a++]; State s = st(k); names.merge(s.name, 1, Integer::sum); if (v.tag[k] == Volume.BUILT || Mat.of(v.v[k] & 255).use == 'B') rock = false;
                for (int d = 0; d < 6; d++) { int j = next(k, d); if (j < 0) continue; State t = st(j); if (t.sort == Sort.ROPE && rope.get(j) && (t.touch >> BACK[d] & 1) == 1) ties++; if (carries(t) && !seen.get(j) && !held.get(j) && (s.touch >> d & 1) == 1 && (t.touch >> BACK[d] & 1) == 1) { seen.set(j); if (e == w.length) w = Arrays.copyOf(w, e * 2); w[e++] = j; } } }
            if (ties > 0 && !rock && e <= 16 * ties) { for (int k = 0; k < e; k++) held.set(w[k]); continue; }
            drop(w, e); find(true, ties > 0 ? "too heavy for its chains" : rock ? "rock in mid-air" : "loose", w[lowest(w, e)], e, common(names) + (ties > 0 ? " on " + ties + " chain ends" : ""));
        }
        for (int k0 = 0; k0 < odds; k0++) { int i = odd[k0]; if (st(i).sort != Sort.ROPE || rope.get(i)) continue; int t = st(i).touch, up = next(i, (t & U) != 0 ? 4 : (t & E) != 0 ? 1 : 0); if (up >= 0 && st(up).sort == Sort.ROPE && (st(up).touch & t) != 0) continue; drop(i); find(true, "chain without an anchor", i, 1, "its " + ((t & U) != 0 ? "upper" : "far") + " end meets " + (up < 0 ? "nothing" : st(up).text)); }
    }
    private static int[] more(int[] q, int b) { return b == q.length ? Arrays.copyOf(q, b * 2) : q; }
    private int lowest(int[] w, int e) { int b = 0; for (int k = 1; k < e; k++) if (w[k] % v.ny < w[b] % v.ny) b = k; return b; }
    private void spread(int[] q, int b) {
        for (int a = 0; a < b; a++) { int i = q[a], y = i % v.ny, c = i / v.ny, x = c % v.nx, z = c / v.nx, touch = st(i).touch;
            for (int d = 0; d < 6; d++) { if ((touch >> d & 1) == 0 || d == 0 && z == 0 || d == 1 && x == v.nx - 1 || d == 2 && z == v.nz - 1 || d == 3 && x == 0 || d == 4 && y == v.ny - 1 || d == 5 && y == 0) continue; int j = i + step[d]; if (held.get(j)) continue; State t = st(j); if (!carries(t) || (t.touch >> BACK[d] & 1) == 0) continue; held.set(j); q = more(q, b); q[b++] = j; } }
    }
    private static String common(Map<String, Integer> m) { StringBuilder b = new StringBuilder(); m.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(3).forEach(e -> b.append(b.isEmpty() ? "" : ", ").append(e.getKey()).append(' ').append(e.getValue())); return b.toString(); }

    /** Everything that is fixed to a face of something else, gravity, and things that come in two halves. */
    private void fixtures() {
        for (int k0 = 0; k0 < odds; k0++) {
            int i = odd[k0]; State s = st(i); boolean exact = this.exact.get(i); if (s.sort == Sort.AIR || s.sort == Sort.WET || s.sort == Sort.LEAF || !exact && s.sort != Sort.HUNG) continue; int below = next(i, 5), above = next(i, 4); State u = below < 0 ? null : st(below); String n = s.name;
            if (exact && u != null && s.falls() && (u.sort == Sort.AIR || u.sort == Sort.WET || u.sort == Sort.HUNG)) find(true, "will fall", i, 1, n + " over " + u.name);
            if (exact && n.equals("dirt_path") && above >= 0 && st(above).full) find(true, "path under a block", i, 1, "turns to dirt under " + st(above).name);
            if (s.host >= 0) {
                int j = next(i, s.host); State h = j < 0 ? null : st(j); boolean upper = "upper".equals(s.p.get("half"));
                if (!upper && (h == null || !holds(s, n, h, BACK[s.host]))) { if (!n.endsWith("_door") && !n.endsWith("_bed")) drop(i); find(true, (n.contains("lantern") || n.contains("torch") ? "lamp" : n.contains("sign") || n.contains("banner") ? "sign or banner" : n.equals("ladder") ? "ladder" : "fixture") + " without hold", i, 1, plain(s) + " needs its " + FACE[s.host] + " side held, there is " + plain(h)); }
                else if (exact && !upper && soil(n) && !earth(h, j)) { drop(i); find(true, "plant on the wrong ground", i, 1, n + " on " + h.name); }
            } else if (s.host == -2) { int f = State.face(s.get("facing", "north")); boolean ok = false; for (int d : new int[]{(f + 1) % 4, (f + 3) % 4}) { int j = next(i, d); if (j >= 0 && (carries(st(j)) && (st(j).touch >> BACK[d] & 1) == 1 || st(j).host == -2)) ok = true; } if (!ok) drop(i); if (!ok) find(true, "sign or banner without hold", i, 1, n + " facing " + FACE[f] + " needs a wall at one end"); }
            else if (s.host == -3) { boolean ok = false; String want = ""; for (int d = 0; d < 6; d++) if ("true".equals(s.p.get(FACE[d]))) { want += FACE[d] + " "; int j = next(i, d); if (j >= 0 && (st(j).firm >> BACK[d] & 1) == 1) ok = true; } if (above >= 0 && st(above).name.equals(n)) ok = true; if (!ok) drop(i); if (!ok) find(true, "vine without a wall", i, 1, n + " on side " + (want.isEmpty() ? "(none given)" : want.trim())); }
            else if (s.host == -4 && (u == null || u.sort != Sort.WET)) find(true, "fixture without hold", i, 1, "lily_pad needs water below");
            if (n.endsWith("_sign")) legible(i, s, n); String way = s.p.get("facing"); if (exact && way != null && !WAYS.contains(way)) find(true, "no such state", i, 1, s.text + ": the game puts something else here");
            if (!exact) continue; halves(i, s, n, below, above);
            if ((n.endsWith("_fence") || n.endsWith("_wall") || n.endsWith("glass_pane") || n.equals("iron_bars")) && !s.p.containsKey("north") && !s.p.containsKey("east") && !s.p.containsKey("south") && !s.p.containsKey("west")) for (int d = 0; d < 4; d++) { int j = next(i, d); if (j >= 0 && st(j).name.equals(n)) { find(false, "does not join", i, 1, n + " beside another: the state names no side (north=true ...), so it is placed as a lone post"); break; } }
        }
    }
    private static final Set<String> WAYS = Set.of(FACE);
    /** Nothing may stand between a sign and the eyes of somebody four blocks away (Sight.SPACE): whole blocks, thin ones and leaves cover it, water and herbs do not. */
    private void legible(int i, State s, String n) {
        int f; if (s.p.containsKey("facing")) f = State.face(s.p.get("facing")); else { int r = Integer.parseInt(s.get("rotation", "0")); if (r % 4 != 0) return; f = new int[]{2, 3, 0, 1}[r / 4]; }
        int j = i, away = 0; for (int[] q : Sight.SPACE) { while (away < q[0]) { j = next(j, f); if (j < 0) return; away++; } if (i % v.ny + q[1] >= v.ny) continue; State o = st(j + q[1]); if (o.sort == Sort.SOLID || o.sort == Sort.FRAME || o.sort == Sort.LEAF) { find(true, "sign covered", i, 1, n + " facing " + FACE[f] + " has " + o.name + " " + q[0] + " in front of it" + (q[1] > 0 ? ", one up" : "")); return; } }
    }
    private static String plain(State s) { return s == null ? "nothing" : s.text.replace("minecraft:", ""); }
    /** Whether face of h can hold s. */
    private static boolean holds(State s, String n, State h, int face) {
        boolean mid = (h.mid >> face & 1) == 1, touch = carries(h) && (h.touch >> face & 1) == 1;
        if (n.endsWith("lantern")) return mid; if (n.endsWith("_hanging_sign")) return mid || h.name.endsWith("_hanging_sign");
        if (n.endsWith("torch") && s.host == 5 || n.endsWith("candle") || n.endsWith("_pressure_plate") || n.equals("bell") && s.host == 4) return mid;
        if (n.endsWith("carpet")) return h.sort != Sort.AIR && h.sort != Sort.WET;
        if (n.equals("flower_pot") || n.startsWith("potted_") || n.endsWith("campfire") || n.endsWith("_sign") || n.endsWith("banner") || n.endsWith("_head") || n.endsWith("_skull")) return touch;
        if (n.equals("snow")) return (h.firm >> face & 1) == 1 || h.sort == Sort.LEAF; if (h.name.equals("farmland") || h.name.equals("dirt_path")) return true;
        if (mid && h.sort == Sort.HUNG) { String a = n.replace("_plant", "").replace("_stem", ""), b = h.name.replace("_plant", "").replace("_stem", ""); return a.equals(b); }
        return (h.firm >> face & 1) == 1;
    }
    private static final Set<String> GREEN = Set.of("poppy", "dandelion", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley", "torchflower", "sunflower", "lilac", "rose_bush", "peony", "short_grass", "endlessocean:dry_grass", "tall_grass", "fern", "large_fern", "pink_petals", "azalea", "flowering_azalea", "sweet_berry_bush", "sugar_cane", "bamboo"), CROPS = Set.of("wheat", "carrots", "potatoes", "beetroots", "melon_stem", "pumpkin_stem"),
        EARTH = Set.of("grass_block", "podzol", "mycelium", "moss_block", "mud", "muddy_mangrove_roots", "farmland", "clay"), LOOSE = Set.of("sand", "red_sand", "gravel");
    private static boolean soil(String n) { return n.endsWith("_sapling") || GREEN.contains(n) || CROPS.contains(n); }
    /** Ground a plant lives on. Plain stone of the island's own top turns to grass with the biome. */
    private boolean earth(State h, int j) {
        String n = h.name; int k = v.v[j] & 255; if (h.sort == Sort.HUNG || n.contains("dirt") && !n.equals("dirt_path") || EARTH.contains(n) || LOOSE.contains(n)) return true;
        return !exact.get(j) && v.tag[j] == Volume.AUTO && Mat.of(k).use == 'N' && !v.looks.containsKey(Mat.of(k));
    }
    private static final Set<String> TALL = Set.of("tall_grass", "large_fern", "sunflower", "lilac", "rose_bush", "peony", "tall_seagrass", "small_dripleaf", "pitcher_plant");
    private void halves(int i, State s, String n, int below, int above) {
        boolean door = n.endsWith("_door"), bed = n.endsWith("_bed"), low = s.get("half", "lower").equals("lower"), foot = s.get("part", "foot").equals("foot"); if (!door && !bed && !TALL.contains(n)) return; int f = State.face(s.get("facing", "north"));
        int j = bed ? next(i, foot ? f : BACK[f]) : low ? above : below; State o = j < 0 ? null : st(j); boolean ok = o != null && o.name.equals(n) && (bed ? o.get("part", "foot").equals("foot") != foot : o.get("half", "lower").equals("lower") != low);
        for (String k : bed ? new String[]{"facing"} : door ? new String[]{"facing", "hinge", "open"} : new String[0]) ok = ok && Objects.equals(o.p.get(k), s.p.get(k));
        if (!ok && !door && !bed) drop(i); if (!ok) find(true, "half a " + (door ? "door" : bed ? "bed" : "plant"), i, 1, plain(s) + " finds " + plain(o) + " where its other half belongs");
    }
    /** A chest opens only when no whole block lies on it; and every declared chest has to be one. */
    private void chests() {
        for (int k0 = 0; k0 < odds; k0++) { int i = odd[k0]; if (st(i).name.equals("chest") || st(i).name.equals("trapped_chest")) { int a = next(i, 4); if (a >= 0 && st(a).full) find(true, "chest cannot open", i, 1, "under " + st(a).name); } }
        for (Anchor a : v.anchors) if (a.kind().equals(Anchor.CHEST)) { int x = (int) Math.floor(a.x() + v.nx / 2.), z = (int) Math.floor(a.z() + v.nz / 2.), y = a.y() + v.sea; boolean in = x >= 0 && z >= 0 && y >= 0 && x < v.nx && z < v.nz && y < v.ny; int i = in ? (z * v.nx + x) * v.ny + y : 0; if (!in || !st(i).name.endsWith("chest")) out.add(new Finding(true, "no chest at its mark", (int) Math.floor(a.x()), a.y(), (int) Math.floor(a.z()), 1, a.arg() + " finds " + (in ? st(i).name : "the edge of the grid"))); }
    }

    // ---------------------------------------------------------------- rock
    private boolean rock(int i) { int m = v.v[i], k = Mat.KIND[m & 255]; return (k == 1 || k == 3) && v.tag[i] == Volume.AUTO && Mat.of(m & 255).use != 'B' && m != Mat.LAVA.id; }
    /**
     * Overhangs. arm = blocks sideways to the nearest rock that stands on the sea floor in one piece. Going in from the tips, every piece of rock with an arm of k or more
     * must hold on to the rest by a cross-section that suits what hangs on it: mass beyond divided by cross-section is the mean length that is carried.
     */
    private void arms() {
        int ny = v.ny, n = at.length; byte[] arm = new byte[n]; int[] q = new int[1 << 18]; int a = 0, b = 0;
        for (int c = 0; c < v.n2; c++) for (int y = 0; y < ny && rock(c * ny + y); y++) arm[c * ny + y] = 1;
        for (int i = 0; i < n; i++) if (arm[i] == 1) for (int d = 0; d < 4; d++) { int j = next(i, d); if (j >= 0 && arm[j] == 0 && rock(j)) { q = more(q, b); q[b++] = i; break; } }
        while (a < b) { // one ring after the other; up and down costs nothing
            int stop = b; for (; a < stop; a++) for (int d = 0; d < 4; d++) { int i = q[a], j = next(i, d); if (j < 0 || arm[j] != 0 || !rock(j)) continue; arm[j] = (byte) Math.min(126, arm[i] + 1); q = more(q, b); q[b++] = j; }
            for (int k = stop, e = b; k < e; k++) for (int d = 4; d < 6; d++) for (int j = next(q[k], d); j >= 0 && arm[j] == 0 && rock(j); j = next(j, d)) { arm[j] = arm[q[k]]; q = more(q, b); q[b++] = j; }
        }
        int[] count = new int[128]; for (byte k : arm) if (k > 1) count[k]++; int[][] by = new int[128][]; for (int k = 0; k < 128; k++) { by[k] = new int[count[k]]; count[k] = 0; } for (int i = 0; i < n; i++) if (arm[i] > 1) by[arm[i]][count[arm[i]]++] = i;
        BitSet mine = new BitSet(n); for (int[] l : by) for (int i : l) mine.set(i); Union u = new Union(mine, n); Set<Integer> told = new HashSet<>();
        for (int k = 126; k > 1; k--) {
            if (by[k].length == 0) continue; for (int i : by[k]) u.add(i); for (int i : by[k]) for (int d = 0; d < 6; d++) { int j = next(i, d); if (j >= 0 && arm[j] >= k) u.join(i, j); }
            Map<Integer, int[]> cut = new HashMap<>(); for (int i : by[k]) { int[] g = cut.computeIfAbsent(u.root(i), z -> new int[]{0, i, 0, -1}); g[0]++; if (g[3] != i / ny) { g[2]++; g[3] = i / ny; } } // cells come column by column
            for (var e : cut.entrySet()) { int s = e.getValue()[0], beyond = u.mass(e.getKey()) - s; if (beyond < 60) continue; double thick = s / (double) e.getValue()[2], most = 5 + 2.5 * thick, is = beyond / (double) s; if (is <= most || !told.add(u.first(e.getKey()))) continue; find(is > 1.7 * most, "thin hold of an overhang", e.getValue()[1], beyond, String.format(Locale.ROOT, "%d blocks of rock hang on a section of %d (%.1f thick); it can take about %.0f", beyond, s, thick, most * s)); }
        }
    }
    /** Rock that stands: whatever is above a level must have a section there that suits it. Works on whole upright runs of rock, from the top down. */
    private void stems() {
        int ny = v.ny, n = 0, low = Math.max(1, v.sea - 12); int[] col = new int[v.n2 * 2], top = new int[v.n2 * 2], bot = new int[v.n2 * 2], first = new int[v.n2 + 1];
        for (int c = 0; c < v.n2; c++) { first[c] = n; for (int y = ny - 1; y >= low; y--) { if (!rock(c * ny + y)) continue; int t = y; while (y > 0 && rock(c * ny + y - 1)) y--; col = more(col, n); top = more(top, n); bot = more(bot, n); col[n] = c; top[n] = t; bot[n++] = y; } } first[v.n2] = n;
        int[][] at = new int[ny][], end = new int[ny][]; int[] a = new int[ny], b = new int[ny]; for (int k = 0; k < n; k++) { a[top[k]]++; b[bot[k]]++; } for (int y = 0; y < ny; y++) { at[y] = new int[a[y]]; end[y] = new int[b[y]]; a[y] = b[y] = 0; } for (int k = 0; k < n; k++) { at[top[k]][a[top[k]]++] = k; end[bot[k]][b[bot[k]]++] = k; }
        int[] up = new int[n], open = new int[n]; long[] mass = new long[n]; boolean[] told = new boolean[n], on = new boolean[n]; int[] live = new int[16]; int m = 0;
        for (int y = ny - 1; y > low; y--) {
            for (int k : at[y]) { up[k] = k; open[k] = 1; on[k] = true; live = more(live, m); live[m++] = k; }
            for (int k : at[y]) { int c = col[k], x = c % v.nx, z = c / v.nx; for (int d = 0; d < 4; d++) { if (d == 0 && z == 0 || d == 1 && x == v.nx - 1 || d == 2 && z == v.nz - 1 || d == 3 && x == 0) continue; int e = c + (d == 0 ? -v.nx : d == 1 ? 1 : d == 2 ? v.nx : -1); for (int g = first[e]; g < first[e + 1]; g++) if (on[g] && top[g] >= y && bot[g] <= y) { int p = top(up, k), q = top(up, g); if (p == q) continue; if (mass[p] < mass[q]) { int t = p; p = q; q = t; } up[q] = p; mass[p] += mass[q]; open[p] += open[q]; told[p] |= told[q]; } } }
            int keep = 0; for (int k = 0; k < m; k++) if (up[live[k]] == live[k]) live[keep++] = live[k]; m = keep; for (int k = 0; k < m; k++) mass[live[k]] += open[live[k]]; for (int k : end[y]) open[top(up, k)]--;
            for (int k = 0; k < m; k++) {
                int p = live[k], s = open[p]; if (s < 1 || mass[p] < 150 || told[p]) continue; double tall = mass[p] / (double) s, most = 14 + 5 * Math.sqrt(s); if (tall <= most) continue; told[p] = true; int where = -1; for (int g = 0; g < n && where < 0; g++) if (on[g] && top[g] >= y && bot[g] < y && top(up, g) == p) where = col[g] * ny + y; if (where < 0 || !held.get(where)) continue;
                find(tall > 1.7 * most, "thin stem", where, (int) mass[p], String.format(Locale.ROOT, "%d blocks of rock stand on %d", mass[p], s));
            }
        }
    }
    private static int top(int[] up, int k) { while (up[k] != k) k = up[k] = up[up[k]]; return k; }
    /** Leaves that no branch reaches, and foliage far from any wood. */
    private void foliage() {
        int n = at.length; BitSet seen = new BitSet(n); int[] w = new int[1 << 12];
        for (int k0 = 0; k0 < odds; k0++) {
            int i = odd[k0]; if (st(i).sort != Sort.LEAF || seen.get(i)) continue; int e = 0; w[e++] = i; seen.set(i); List<Integer> near = new ArrayList<>();
            for (int a = 0; a < e; a++) { boolean wood = false; for (int d = 0; d < 6; d++) { int j = next(w[a], d); if (j < 0) continue; State t = st(j); if (carries(t) && held.get(j)) wood = true; if (t.sort == Sort.LEAF && !seen.get(j)) { seen.set(j); w = more(w, e); w[e++] = j; } } if (wood) near.add(w[a]); }
            if (near.isEmpty()) { drop(w, e); find(true, "leaves without a branch", w[lowest(w, e)], e, st(i).name); continue; }
            Map<Integer, Integer> dist = new HashMap<>(); ArrayDeque<Integer> q = new ArrayDeque<>(near); int m = 1, last = i; for (int k : near) dist.put(k, 1);
            while (!q.isEmpty()) { int k = q.poll(); m = dist.get(k); last = k; for (int d = 0; d < 6; d++) { int j = next(k, d); if (j >= 0 && st(j).sort == Sort.LEAF && dist.putIfAbsent(j, m + 1) == null) q.add(j); } }
            if (m > 8) find(false, "foliage far from wood", last, 1, st(i).name + ", " + m + " blocks from the nearest branch");
        }
    }
    /** Groups of blocks that only grow, over a fixed set of cells: a cell's number is its rank in the set. */
    private static final class Union {
        private final long[] set; private final int[] before, up, mass, first; private final BitSet in; private int n;
        Union(BitSet cells, int size) { set = Arrays.copyOf(cells.toLongArray(), (size >> 6) + 1); before = new int[set.length]; int k = 0; for (int w = 0; w < set.length; w++) { before[w] = k; k += Long.bitCount(set[w]); } up = new int[k]; mass = new int[k]; first = new int[k]; in = new BitSet(k); }
        private int no(int i) { return before[i >> 6] + Long.bitCount(set[i >> 6] & (1L << (i & 63)) - 1); }
        void add(int i) { int k = no(i); if (in.get(k)) return; in.set(k); up[k] = k; mass[k] = 1; first[k] = n++; }
        void join(int i, int j) { int a = top(up, no(i)), b = top(up, no(j)); if (a == b) return; if (mass[a] < mass[b]) { int t = a; a = b; b = t; } up[b] = a; mass[a] += mass[b]; first[a] = Math.min(first[a], first[b]); }
        int root(int i) { return top(up, no(i)); }
        int mass(int r) { return mass[r]; }
        /** The block it began with: names an overhang while it grows. */
        int first(int r) { return first[r]; }
    }
}
