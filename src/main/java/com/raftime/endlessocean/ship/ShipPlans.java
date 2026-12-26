package com.raftime.endlessocean.ship;

import java.util.*;

/**
 * Plans of the three enemy ships, free of Minecraft so that tools/ships can draw and measure them outside the game. A plan is a
 * list of block states by place: x across (0 is the keel), y up (0 is the keel), z along, the bow at the high end (south).
 *
 * Every hull comes from the same few lines: a section that rounds out from the keel to the bilge, a bow that closes in a curve and
 * rakes forward, a stern that is drawn in under water and stays broad above it. Type, level band and seed decide the rest.
 */
public final class ShipPlans {
    private ShipPlans() {}
    public enum Type { CARRIER, WARSHIP, FIGHTER }
    public enum Side { PORT, STARBOARD, BOW }
    public record P(int x, int y, int z) { P add(int a, int b, int c) { return new P(x + a, y + b, z + c); } }
    public record Gun(P gun, P stand, Side side) {}
    public record Chest(P pos, String role) {}

    /** Looks and guns change at levels 4, 8 and 13. */
    public static int band(int level) { return level < 4 ? 0 : level < 8 ? 1 : level < 13 ? 2 : 3; }

    public static final class Plan {
        public final Type type; public final int level, band; public final long seed; public final Map<P, String> blocks = new LinkedHashMap<>();
        public final List<Gun> guns = new ArrayList<>(); public final List<Chest> chests = new ArrayList<>(); public final List<P> deck = new ArrayList<>(); public P helm, helmStand, captain;
        /** From the keel's middle to the ends and the sides, and the height of the main deck. */
        public int stern, bow, half, deckY;
        Plan(Type t, int level, long seed) { type = t; this.level = Math.max(1, level); band = band(this.level); this.seed = seed; }
    }
    public static Plan draw(Type t, int level, long seed) { return new Yard(new Plan(t, level, seed)).build(); }

    /** Timber and colours. side: hull above the water, belly: below it, strake: the painted band, trim: rails and wales. */
    private record Coat(String side, String belly, String strake, String trim, String deck, String flag, String mark) {}
    private static final Coat[][] COATS = {
        // carriers: warm light timber, a pale band, flags in ochre and green
        {new Coat("spruce", "dark_oak", "birch", "dark_oak", "oak", "yellow", "green"), new Coat("oak", "spruce", "birch", "spruce", "birch", "orange", "white"), new Coat("jungle", "dark_oak", "oak", "dark_oak", "spruce", "green", "yellow")},
        // battle ships: black sides with a broad pale gun strake, red flags
        {new Coat("dark_oak", "mangrove", "birch", "dark_oak", "spruce", "red", "black"), new Coat("dark_oak", "spruce", "mangrove", "birch", "oak", "red", "white"), new Coat("dark_oak", "dark_oak", "oak", "mangrove", "spruce", "black", "red")},
        // fighters: red or orange hulls, blue flags
        {new Coat("mangrove", "dark_oak", "dark_oak", "birch", "spruce", "light_blue", "white"), new Coat("acacia", "spruce", "dark_oak", "dark_oak", "oak", "blue", "white"), new Coat("spruce", "dark_oak", "mangrove", "mangrove", "birch", "cyan", "black")}};

    private static final class Yard {
        final Plan p; final Map<P, String> b; final Random r; final Coat c; final Type t; final int band;
        final int S, B, W, D, bilge, quarter, lift, fore; final double full, close, rake, tuck;
        /** quarter: last z of the raised stern deck, lift: how far it is raised, fore: first z of the raised bow deck. */
        Yard(Plan p) {
            this.p = p; b = p.blocks; t = p.type; band = p.band; r = new Random(p.seed * 0x9E3779B97F4A7C15L + t.ordinal() * 7919L + 17); for (int i = 0; i < 5; i++) r.nextInt(); c = COATS[t.ordinal()][r.nextInt(3)];
            int more = r.nextInt(3);
            switch (t) {
                case CARRIER -> { S = 18 + more; B = 18 + more; W = 6; D = 6; bilge = 3; quarter = -10 - more; lift = 3; fore = 12 + more; full = 0.70; close = 2.3; rake = 0.10; tuck = 3; }
                case WARSHIP -> { S = 17 + more; B = 17 + more; W = 5; D = 6; bilge = 3; quarter = -8 - more / 2; lift = 3; fore = 12 + more; full = 0.58; close = 2.0; rake = 0.13; tuck = 3; }
                default -> { S = 9 + more / 2; B = 10 + (more + 1) / 2; W = 3; D = 4; bilge = 2; quarter = -5; lift = 1; fore = 99; full = 0.42; close = 1.8; rake = 0.20; tuck = 2; }
            }
            p.stern = S; p.bow = B; p.half = W; p.deckY = D;
        }

        // ---------------------------------------------------------------- lines

        /** Half the width of the hull at a height and a place along it, or -1 outside. */
        int half(int y, int z) {
            if (y < 0) return -1; double low = 1 - Math.min(1, y / (double) D); int back = -S + (int) Math.round(low * tuck); if (z < back || z > B) return -1;
            double u = (z + S) / (double) (S + B), end = 1 - rake * Math.pow(low, 1.2), w = Math.min(1, Math.pow((y + 0.7) / (bilge + 0.7), 0.6)); if (u > end + 1e-9) return -1;
            if (u > full) w *= Math.pow(Math.max(0, 1 - Math.pow((u - full) / (end - full + 0.03), close)), 0.72);
            double aft = 0.32; if (u < aft) { double q = (aft - u) / aft; w *= 1 - q * q * (0.24 + 0.62 * Math.pow(low, 0.8)); }
            return (int) Math.round(W * w);
        }
        boolean in(int x, int y, int z) { return Math.abs(x) <= half(Math.min(y, D), z) && y >= 0; }
        /** On the outline of the deck, seen from above. */
        boolean edge(int x, int z) { return in(x, D, z) && !(in(x - 1, D, z) && in(x + 1, D, z) && in(x, D, z - 1) && in(x, D, z + 1)); }

        void put(int x, int y, int z, String s) { b.put(new P(x, y, z), s); }
        void put(P q, String s) { b.put(q, s); }
        String at(int x, int y, int z) { return b.get(new P(x, y, z)); }
        void clear(int x, int y, int z) { b.remove(new P(x, y, z)); }
        static String planks(String w) { return w + "_planks"; }
        static String stairs(String w, String facing, boolean top) { return w + "_stairs[facing=" + facing + ",half=" + (top ? "top" : "bottom") + "]"; }
        static String slab(String w, boolean top) { return w + "_slab[type=" + (top ? "top" : "bottom") + "]"; }
        static String out(int x) { return x > 0 ? "east" : "west"; }
        static String in(int x) { return x > 0 ? "west" : "east"; }

        Plan build() {
            hull(); deck(); stern(); if (fore < 90) forecastle(); bulwark(); rig(); guns(); hold(); fittings(); if (band < 2) wear(); else plate();
            put(0, 0, 0, "endlessocean:raft_core[facing=south]"); keepWhole(); walkways(); return p;
        }

        // ---------------------------------------------------------------- hull

        String side(int x, int y, int z) {
            // the dark bottom reaches a little above the water, so that she is seen to lie in it: a pale strake right at the surface looks like a gap
            if (y <= bilge || t == Type.FIGHTER && y == bilge + 1) return planks(c.belly); if (t == Type.FIGHTER) return planks(c.side);
            if (y == D) return planks(c.trim); return planks(y == D - 2 || t == Type.WARSHIP && y == D - 1 ? c.strake : c.side);
        }
        void hull() {
            for (int z = -S; z <= B; z++) for (int y = 0; y <= D; y++) { int h = half(y, z); for (int x = -h; x <= h; x++) {
                boolean shell = !in(x - 1, y, z) || !in(x + 1, y, z) || !in(x, y, z - 1) || !in(x, y, z + 1) || y == 0 || !in(x, y - 1, z); if (!shell) continue;
                String s = side(x, y, z);
                // under a bulge the timber is cut back, so that the hull rounds instead of climbing in blocks
                if (y > 0 && y < D && !in(x, y - 1, z)) { String w = y <= bilge ? c.belly : null; if (w != null && x != 0 && in(x - Integer.signum(x), y - 1, z) && !in(x + Integer.signum(x), y, z)) s = stairs(w, in(x), true); }
                put(x, y, z, s);
            } }
            // stem and sternpost
            for (int y = 0; y <= D; y++) { int f = B; while (f > 0 && half(y, f) < 0) f--; put(0, y, f, "stripped_" + c.trim + "_log[axis=y]"); int a = -S; while (half(y, a) < 0) a++; put(0, y, a, "stripped_" + c.trim + "_log[axis=y]"); }
        }

        void deck() { for (int z = -S; z <= B; z++) { int h = half(D, z); for (int x = -h; x <= h; x++) if (!edge(x, z)) put(x, D, z, planks(c.deck)); } }

        /** The raised deck at the stern, with the great cabin under it on the large ships. */
        void stern() {
            int f = D + lift; for (int z = -S; z <= quarter; z++) { int h = half(D, z); for (int x = -h; x <= h; x++) {
                boolean e = edge(x, z), front = z == quarter;
                for (int y = D + 1; y < f; y++) if (e || front) put(x, y, z, planks(e && y == D + 1 ? c.side : e ? c.strake : c.side));
                put(x, f, z, planks(e || front ? c.trim : c.deck));
            } }
            if (lift < 2) { for (int x = -W; x <= W; x++) if (in(x, D, quarter + 1) && !edge(x, quarter + 1)) put(x, f, quarter + 1, slab(c.trim, false)); return; }
            // front wall: an archway, a window on each side of it, and stairs up along the rail
            clear(0, D + 1, quarter); clear(0, D + 2, quarter); int e = half(D, quarter);
            for (int s : new int[]{-1, 1}) { put(2 * s, D + 2, quarter, glass()); int x = s * (e - 1); if (t == Type.CARRIER && s < 0) continue; for (int i = 0; i < lift - 1; i++) { put(x, D + 1 + i, quarter + lift - 1 - i, stairs(c.deck, "north", false)); for (int y = D + 1; y < D + 1 + i; y++) put(x, y, quarter + lift - 1 - i, planks(c.side)); } put(x, f, quarter, stairs(c.deck, "north", false)); }
            // windows across the stern between posts, a gallery under them, windows along the sides
            int h = half(D, -S); for (int x = -h; x <= h; x++) { boolean post = Math.abs(x) == h || (h % 2 == 0 ? x % 2 == 0 && x != 0 : x % 2 != 0); for (int y = D + 1; y < f; y++) put(x, y, -S, post ? "stripped_" + c.trim + "_log[axis=y]" : glass()); put(x, D, -S - 1, stairs(c.trim, "south", true)); if (!post) put(x, f, -S - 1, slab(c.trim, false)); }
            for (int z = -S + 3; z <= quarter - 2; z += 3) for (int s : new int[]{-1, 1}) put(s * half(D, z), D + 2, z, glass());
            // inside: carpet, table, books, a lamp
            for (int z = -S + 2; z <= quarter - 2; z++) put(0, D + 1, z, c.flag + "_carpet"); int m = (-S + quarter) / 2; put(1, D + 1, m, c.trim + "_fence"); put(1, D + 2, m, "oak_pressure_plate"); put(-half(D, m) + 1, D + 1, m, "bookshelf"); put(0, f - 1, m, "lantern[hanging=true]");
            p.chests.add(new Chest(new P(half(D, -S + 2) - 1, D + 1, -S + 2), "captain")); put(p.chests.get(0).pos, "chest[facing=west]");
        }
        String glass() { return band > 1 && t == Type.CARRIER ? "yellow_stained_glass_pane" : "glass_pane"; }

        void forecastle() {
            int f = D + 1; for (int z = fore; z <= B; z++) { int h = half(D, z); for (int x = -h; x <= h; x++) put(x, f, z, planks(edge(x, z) ? c.side : c.deck)); }
            for (int x = -W; x <= W; x++) if (in(x, D, fore - 1) && !edge(x, fore - 1)) put(x, f, fore - 1, stairs(c.deck, "south", false));
        }
        /** Height of the deck people stand on at a place. */
        int floor(int z) { return z <= quarter ? D + lift : z >= fore ? D + 1 : D; }

        /** Sides that rise a little toward both ends, capped with a rail. The stern deck has balusters instead. */
        void bulwark() {
            for (int z = -S; z <= B; z++) for (int x = -W; x <= W; x++) {
                if (!edge(x, z)) continue; int f = floor(z);
                if (z <= quarter && lift > 1) { boolean back = z == -S; put(x, f + 1, z, back ? planks(c.side) : c.trim + "_fence"); if (back) put(x, f + 2, z, slab(c.trim, false)); continue; }
                put(x, f + 1, z, planks(c.side)); boolean high = t != Type.FIGHTER && z < fore && z > fore - 5; if (high) { put(x, f + 2, z, planks(c.side)); f++; } put(x, f + 2, z, slab(c.trim, false));
            }
            if (t == Type.FIGHTER) for (int z = quarter + 1; z <= B - 4; z++) for (int x = -W; x <= W; x++) if (edge(x, z)) clear(x, D + 2, z);
            // where the stern deck begins its rail closes off the drop, but not over the stairs
            if (lift > 1) { int e = half(D, quarter); for (int x = -e + 2; x <= e - 2; x++) put(x, D + lift + 1, quarter, c.trim + "_fence"); if (t == Type.CARRIER) put(-(e - 1), D + lift + 1, quarter, c.trim + "_fence"); }
        }

        // ---------------------------------------------------------------- masts, sails, flags

        void mast(String sail, int high, int z, int flag) {
            int f = floor(z) + 1; for (int i = 0; i < high; i++) put(0, f + i, z, "endlessocean:" + sail + "[facing=south,part=" + i + "]"); int y = f + high; put(0, y, z, c.trim + "_fence");
            if (flag <= 0) return; put(0, y + 1, z, c.trim + "_fence"); for (int i = 1; i <= flag; i++) { put(0, y + 1, z - i, (i % 2 == 1 ? c.flag : c.mark) + "_wool"); if (i < flag) put(0, y, z - i, (i % 2 == 1 || flag < 4 ? c.flag : c.mark) + "_wool"); }
        }
        void rig() {
            switch (t) {
                case CARRIER -> { if (band > 1) mast("grand_sail", 20, 0, 5); else mast("large_sail", 14, 0, 4); if (band == 1) mast("large_sail", 14, 10, 2); else mast("medium_sail", 9, 10, 2); if (band > 2) mast("medium_sail", 9, quarter - 5, 2); }
                case WARSHIP -> { if (band > 1) mast("grand_sail", 20, 0, 5); else mast("large_sail", 14, 0, 4); mast(band == 1 || band > 2 ? "large_sail" : "medium_sail", band == 1 || band > 2 ? 14 : 9, 10, 3); mast("medium_sail", 9, quarter - 5, 2); }
                default -> { mast("large_sail", 14, 2, 4); if (band > 0) mast("large_sail", 14, -4, 2); else mast("medium_sail", 9, -4, 2); }
            }
            // bowsprit, rising forward, and the ensign at the stern
            int y = floor(B) + 1, n = t == Type.FIGHTER ? 5 : 7; for (int i = 0; i < n; i++) put(0, y + i / 3, B + 1 + i, "stripped_" + c.trim + "_log[axis=z]"); for (int i = 3; i < n; i += 3) put(0, y + i / 3 - 1, B + 1 + i, stairs(c.trim, "north", true)); clear(0, y + 1, B); put(0, y, B, planks(c.trim));
            int f = D + lift; for (int i = 1; i <= 4; i++) put(0, f + i, -S, i == 1 && lift > 1 ? planks(c.trim) : c.trim + "_fence"); int w = t == Type.FIGHTER ? 2 : 3; for (int i = 1; i <= w; i++) { put(0, f + 4, -S - i, c.flag + "_wool"); put(0, f + 3, -S - i, (i == w ? c.mark : c.flag) + "_wool"); }
        }

        // ---------------------------------------------------------------- guns

        void gun(int x, int z) {
            int f = floor(z) + 1, s = Integer.signum(x); if (!edge(x, z)) return; put(x, f, z, "endlessocean:cannon[facing=" + out(x) + "]"); clear(x, f + 1, z); clear(x, f + 2, z);
            p.guns.add(new Gun(new P(x, f, z), new P(x - s, f, z), x > 0 ? Side.PORT : Side.STARBOARD));
        }
        void guns() {
            int[] at = switch (t) { case CARRIER -> new int[][]{{4}, {4}, {4, -4}, {4, -4, 8}}[band]; case WARSHIP -> new int[][]{{3, -3}, {3, -3, 7}, {3, -3, 7, quarter - 3}, {3, -3, 7, quarter - 3, 5}}[band]; default -> new int[][]{{-1}, {-1}, {-1, 5}, {-1, 5}}[band]; };
            for (int z : at) for (int s : new int[]{1, -1}) gun(s * half(D, z), z);
            int bow = switch (t) { case CARRIER -> 0; case WARSHIP -> band == 0 ? 0 : 2; default -> band == 1 ? 1 : 0; };
            for (int i = 0; i < bow; i++) {
                int x = bow == 1 ? 1 : i == 0 ? 2 : -2, z = B; while (half(D, z) <= Math.abs(x)) z--; while (edge(x, z)) z--; z++; int f = floor(z) + 1;
                for (int q = z; q <= B; q++) for (int y = f; y <= f + 2; y++) clear(x, y, q); put(x, f, z, "endlessocean:cannon[facing=south]"); clear(x, f, z - 1); p.guns.add(new Gun(new P(x, f, z), new P(x, f, z - 1), Side.BOW));
            }
        }

        // ---------------------------------------------------------------- below

        void hold() {
            // a stairway down through the deck, wide enough to walk, and a grating beside it
            int x = t == Type.FIGHTER ? 1 : 2, z = t == Type.FIGHTER ? 0 : t == Type.CARRIER ? -2 : -1, n = D - 1;
            for (int i = 0; i < n; i++) { put(x, D - 1 - i, z - i, stairs(c.deck, "south", false)); if (i < 3) clear(x, D, z - i); for (int y = D - i; y < D; y++) clear(x, y, z - i); }
            if (t != Type.FIGHTER) {
                for (int q = 0; q < 3; q++) for (int k = 0; k < 3; k++) put(-1 - k, D, 5 + q, c.trim + "_trapdoor[facing=north,half=top,open=false]");
                // bulkheads with a doorway part the hold: stores forward, cargo or powder amidships, bread and rope aft
                for (int bz : new int[]{9, quarter + 1}) for (int y = 1; y < D; y++) for (int q = -W; q <= W; q++) if (in(q, y, bz) && at(q, y, bz) == null && !(q == 0 && y < 4)) put(q, y, bz, planks(c.side));
                for (int q : new int[]{-S + 6, 0, 6, 12}) if (at(0, D - 1, q) == null) put(0, D - 1, q, "lantern[hanging=true]");
            } else put(-1, D - 1, 3, "lantern[hanging=true]");
            cargo();
        }
        /** Stands something on whatever is under it in the hold. */
        P stow(int x, int z, String s) { boolean on = false; for (int y = 0; y < D - 1; y++) { String u = at(x, y, z), o = at(x, y + 1, z); on |= u != null; if (u != null && o == null && !(u.contains("half=bottom"))) { put(x, y + 1, z, s); return new P(x, y + 1, z); } if (on && u == null) return null; } return null; }
        void chest(int x, int z, String role) { P q = stow(x, z, "chest[facing=" + (x == 0 ? "south" : in(x)) + "]"); if (q != null) p.chests.add(new Chest(q, role)); }
        void cargo() {
            switch (t) {
                case CARRIER -> {
                    chest(-3, 3, "cargo"); chest(3, 6, "cargo"); chest(-3, -4, "cargo"); chest(-2, quarter - 3, "stores"); chest(2, 11, "stores"); chest(1, quarter - 2, "powder"); if (band > 1) { chest(-3, 7, "cargo"); chest(3, 1, "cargo"); }
                    String[] goods = {"barrel[facing=up]", "hay_block", "stripped_oak_log[axis=z]", "brown_wool", "composter", "barrel[facing=up]"};
                    for (int z = quarter + 3; z <= 7; z++) for (int s : new int[]{-1, 1}) if (r.nextInt(3) > 0) { String g = goods[r.nextInt(goods.length)]; if (stow(s * 4, z, g) != null && r.nextInt(3) == 0) stow(s * 4, z, goods[r.nextInt(goods.length)]); }
                    // lashed on deck, high in the middle of each heap
                    for (int[] h : new int[][]{{-4, quarter + 4, 4}, {4, 6, 3}, {-4, 7, 2}}) for (int i = 0; i < h[2]; i++) for (int k = 0; k < 2; k++) { int x = h[0] - Integer.signum(h[0]) * k, z = h[1] + i; if (!in(x, D, z) || edge(x, z) || at(x, D + 1, z) != null || at(x, D, z) == null) continue; put(x, D + 1, z, goods[r.nextInt(4)]); if (k == 0 && i > 0 && i < h[2] - 1) put(x, D + 2, z, r.nextBoolean() ? "barrel[facing=up]" : c.flag + "_wool"); }
                }
                case WARSHIP -> { chest(-2, 4, "powder"); chest(2, 6, "powder"); chest(-2, quarter - 2, "stores"); chest(2, 11, "stores"); if (band > 1) chest(-2, -4, "cargo"); for (int z = -4; z <= 7; z++) for (int s : new int[]{-1, 1}) if (r.nextInt(3) == 0) stow(s * 3, z, r.nextBoolean() ? "barrel[facing=up]" : "gray_wool"); }
                default -> { chest(-1, -2, "stores"); chest(-1, 5, "powder"); if (band > 1) chest(0, 6, "cargo"); }
            }
        }

        // ---------------------------------------------------------------- what makes her a ship

        void fittings() {
            int f = D + lift; put(0, 1, -S + (int) Math.round((1 - 1.0 / D) * tuck) - 1, "endlessocean:rudder[facing=south]");
            p.helm = new P(0, f + 1, quarter - 1); put(p.helm, "endlessocean:ship_wheel[facing=south]"); p.helmStand = p.helm.add(0, 0, -1); p.captain = p.helm.add(t == Type.FIGHTER ? 1 : 2, 0, -1);
            // lanterns at the stern: one for each rank
            int h = half(D, -S), lamps = t == Type.FIGHTER ? 1 : t == Type.CARRIER ? 2 : 3; if (lamps > 1) for (int s : new int[]{-1, 1}) { put(s * h, f + 2, -S, c.trim + "_fence"); put(s * h, f + 3, -S, "lantern[hanging=false]"); } if (lamps != 2) put(0, f + 5, -S, "lantern[hanging=false]");
            if (t == Type.FIGHTER) return;
            for (int z = -S + 4; z <= quarter - 1; z += 5) for (int s : new int[]{-1, 1}) { P q = new P(s * half(D, z), f + 1, z); if (b.getOrDefault(q, "").endsWith("_fence")) put(q.add(0, 1, 0), "lantern[hanging=false]"); }
            // coaming around the grating, a boat keel down in the waist
            for (int z = 4; z <= 8; z++) for (int x = -4; x <= 0; x++) if ((z == 4 || z == 8 || x == -4 || x == 0) && at(x, D + 1, z) == null && x != 0 && x != -4) put(x, D + 1, z, slab(c.trim, false));
            if (t == Type.WARSHIP) for (int z = -5; z <= -2; z++) { put(-1, D + 1, z, z == -5 ? stairs("spruce", "north", true) : z == -2 ? stairs("spruce", "south", true) : slab("spruce", false)); put(-2, D + 1, z, z == -5 ? stairs("spruce", "north", true) : z == -2 ? stairs("spruce", "south", true) : stairs("spruce", "west", true)); }
            // anchor at the bow
            int az = fore + 1; for (int s : new int[]{-1, 1}) { int x = s * half(D, az); if (edge(x, az) && (s > 0 || t == Type.WARSHIP)) { put(x, D + 2, az, "endlessocean:anchor[facing=" + out(x) + "]"); clear(x, D + 3, az); } }
            // lids of the lower ports along the gun strake
            if (t == Type.WARSHIP) for (int z = quarter + 1; z <= fore - 1; z += 3) for (int s : new int[]{-1, 1}) { int y = D - 2, x = s * (half(y, z) + 1); if (half(y, z) == half(D, z) && at(x, y, z) == null) put(x, y, z, (c.strake.equals("mangrove") ? "birch" : "mangrove") + "_trapdoor[facing=" + out(s) + ",half=bottom,open=true]"); }
        }

        /** Patches and gaps on ships that nobody keeps up. Nothing under the water line, nothing people stand on. */
        void wear() {
            String[] odd = {"oak", "spruce", "birch", "dark_oak", "jungle"}; double much = band == 0 ? 0.13 : 0.05;
            for (P q : List.copyOf(b.keySet())) {
                String s = b.get(q); if (q.y <= bilge) continue; boolean skin = q.y <= D && !in(q.x + Integer.signum(q.x), q.y, q.z);
                if (s.endsWith("_planks") && (skin || q.y == D + 1 && edge(q.x, q.z)) && r.nextDouble() < much) put(q, planks(odd[r.nextInt(odd.length)]));
                else if (q.y > D + 1 && edge(q.x, q.z) && (s.endsWith("_fence") || s.contains("_slab")) && q.y <= D + lift + 2 && at(q.x, q.y + 1, q.z) == null && r.nextDouble() < much * 1.4) b.remove(q);
                else if (s.contains("glass_pane") && r.nextDouble() < much) put(q, planks(odd[r.nextInt(odd.length)]));
            }
        }
        /** Copper along the water line, and iron at the gun ports of the highest. */
        void plate() {
            String belt = band > 2 ? "waxed_exposed_cut_copper" : "waxed_oxidized_cut_copper"; int from = t == Type.FIGHTER ? bilge + 1 : bilge - 1, to = t == Type.FIGHTER ? bilge + 1 : bilge;
            for (P q : List.copyOf(b.keySet())) if (q.y >= from && q.y <= to && !in(q.x + Integer.signum(q.x), q.y, q.z) && Math.abs(q.x) == half(q.y, q.z)) {
                String s = b.get(q); if (s.endsWith("_planks")) put(q, belt); else if (s.contains("_stairs[")) put(q, belt + s.substring(s.indexOf("_stairs[")));
            }
            if (band > 2) for (Gun g : p.guns) if (g.side != Side.BOW) { int x = g.gun.x + Integer.signum(g.gun.x); P q = new P(x, g.gun.y - 1, g.gun.z); if (!b.containsKey(q)) put(q, "iron_trapdoor[facing=" + out(x) + ",half=bottom,open=true]"); }
        }

        // ---------------------------------------------------------------- checks that shape the plan

        /** Only what hangs together may sail. */
        void keepWhole() {
            Set<P> body = new HashSet<>(); ArrayDeque<P> q = new ArrayDeque<>(); P o = new P(0, 0, 0); q.add(o); body.add(o);
            while (!q.isEmpty()) { P a = q.poll(); for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) { if (Math.abs(x) + Math.abs(y) + Math.abs(z) > 2) continue; P n = a.add(x, y, z); if (b.containsKey(n) && body.add(n)) q.add(n); } }
            b.keySet().retainAll(body); p.chests.removeIf(e -> !b.getOrDefault(e.pos, "").startsWith("chest")); p.guns.removeIf(e -> !body.contains(e.gun));
        }
        /** Places on the open decks where somebody can appear. */
        void walkways() {
            for (int z = -S + 2; z <= B - 3; z++) for (int x = -W + 1; x < W; x++) { int f = floor(z); if (in(x, D, z) && !edge(x, z) && at(x, f, z) != null && at(x, f + 1, z) == null && at(x, f + 2, z) == null) p.deck.add(new P(x, f + 1, z)); }
        }
    }
}
