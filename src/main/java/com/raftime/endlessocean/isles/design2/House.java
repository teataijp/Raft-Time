package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;

/**
 * One building raised from a drawn floor plan (see Plans for the signs). Local axes: u along the front from the left, d from the front row to the back, y above the sea; seen from the lane
 * the left of the plan is on the left. In block names @F is the side that looks at the lane, @B the back, @L and @R the sides, @U and @D the axes along u and d.
 */
public final class House {
    public enum Wear { LIVED, ABANDONED, RUINED }
    /** What a resident needs: feet beside it are found by the villager itself. at = column, y above the sea. */
    public record Spot(int c, int y, String what) {}

    public final Settlement s; public final Masonry w; public final Plan p; public final Setting k; public final Wear wear; final Rng r; final int ox, oz, front; final boolean mirror; /** Level of the feet on the ground floor. */ public final int y0;
    public final List<Spot> beds = new ArrayList<>(), jobs = new ArrayList<>(), doors = new ArrayList<>(), chests = new ArrayList<>(); final int U, D; private final char[][] g; private final char[][] up; private final String post, beam, low, wall, floor, roof, roofF, wood, pane; private final int bedColour;

    /** ox, oz = cell of the front left corner of the plan (as seen from the lane, before mirroring); front = side that looks at the lane, 0 north .. 3 west. */
    House(Settlement s, Plan p, int ox, int oz, int front, boolean mirror, int y0, Wear wear, long seed) {
        this.s = s; w = s.w; this.p = p; k = p.k; this.ox = ox; this.oz = oz; this.front = front; this.mirror = mirror; this.y0 = y0; this.wear = wear; r = new Rng(seed); U = p.U; D = p.D; g = p.rows; up = p.upper;
        boolean two = r.random() < .4; wall = p.get("wall", two ? k.g("wall2") : k.g("wall")); post = k.g("post"); beam = k.g("beam"); low = k.g("low"); floor = p.get("floor", k.g("floor")); boolean alt = r.random() < .35; roof = p.get("roofing", alt ? k.g("roof2") : k.g("roof")); roofF = p.get("roofing", "").isEmpty() ? alt ? k.g("roof2F") : k.g("roofF") : roof + "s"; wood = k.g("wood"); pane = k.g("pane"); bedColour = r.integers(3);
    }

    /** The side each work block looks at, in the order of jobs. */
    private final List<Character> side = new ArrayList<>();
    /** Gives a work place to another trade: "librarian|grand_librarian". */
    void trade(int i, String what) { Spot s = jobs.get(i); w.set(s.c(), s.y(), name(station(what.substring(0, what.indexOf('|')), side.get(i)))); jobs.set(i, new Spot(s.c(), s.y(), what)); }

    // ---------------------------------------------------------------- axes
    static final int[] DX = Masonry.DX, DZ = Masonry.DZ;
    int right() { return front + (mirror ? 1 : 3) & 3; } // the viewer looks from the lane toward the back
    /** Column of a local cell, or -1. */
    public int c(int u, int d) { int b = front + 2 & 3, q = front + 3 & 3; if (mirror) u = U - 1 - u; int x = ox + DX[q] * u + DX[b] * d, z = oz + DZ[q] * u + DZ[b] * d; return x < 0 || z < 0 || x >= w.I.nx || z >= w.I.nz ? -1 : z * w.I.nx + x; }
    private int real(char t) { return switch (t) { case 'F' -> front; case 'B' -> front + 2 & 3; case 'R' -> right(); default -> right() + 2 & 3; }; }
    String name(String n) {
        if (n.indexOf('@') < 0) return n; StringBuilder b = new StringBuilder(); for (int i = 0; i < n.length(); i++) { char q = n.charAt(i); if (q != '@') { b.append(q); continue; } char t = n.charAt(++i); if (t == 'U' || t == 'D') b.append((front & 1) == 0 == (t == 'U') ? "x" : "z"); else b.append(Masonry.DIR[real(t)]); } return b.toString();
    }
    void put(int u, int y, int d, String n) { int q = c(u, d); if (q >= 0) w.set(q, y, name(n)); }
    void add(int u, int y, int d, String n) { int q = c(u, d); if (q >= 0) w.fill(q, y, name(n)); }
    boolean hard(int u, int y, int d) { int q = c(u, d); return q < 0 || w.hard(q, y); }
    static final int[] LU = {0, 1, 0, -1}, LD = {-1, 0, 1, 0}; static final char[] LN = {'F', 'R', 'B', 'L'}; // local directions: front, right, back, left
    char at(char[][] m, int u, int d) { return u < 0 || d < 0 || u >= U || d >= D ? ' ' : m[d][u]; }

    // ---------------------------------------------------------------- what the signs mean
    String roofName() { return roof; }
    String roofFull() { return roofF; }
    String wallName() { return wall; }
    boolean inPlan(int u, int d) { return at(g, u, d) != ' '; }
    boolean wallAt(int u, int d) { return wallish(up != null && !p.loft() && at(up, u, d) != ' ' ? at(up, u, d) : at(g, u, d)); }
    /** An upper wall stands on this cell. */
    boolean tall(int u, int d) { return up != null && at(up, u, d) != ' '; }
    /** Inside the walls or on the veranda. */
    boolean within(int c) { for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) if (c(u, d) == c && at(g, u, d) != ' ') return true; return false; }
    /** Loft floor above this cell. */
    boolean lofty(int u, int d) { return up != null && p.loft() && at(up, u, d) != ' '; }
    void window(int u, int y, int d) { if (!pane.equals("air") && hard(u, y, d)) put(u, y, d, pane); }
    static boolean wallish(char q) { return "#OWDGE".indexOf(q) >= 0; }
    /** Roof overhead? Everything of the plan but open decks and yards. */
    boolean covered(int u, int d) { char q = at(g, u, d); return q != ' ' && q != '_' && q != '~' && q != '!' && d >= p.open && !yard(u, d); }
    /** Things that stand on an open deck. */
    private boolean yard(int u, int d) { if (".,#OWDGEo=-+".indexOf(at(g, u, d)) >= 0) return false; for (int e = 0; e < 4; e++) if (at(g, u + LU[e], d + LD[e]) == '_') return true; return false; }

    private boolean[][] court;
    /** Open to the sky, but with house on every side. */
    boolean court(int u, int d) {
        if (court == null) { court = new boolean[D][U]; boolean[][] seen = new boolean[D][U]; for (int a = 0; a < D; a++) for (int b = 0; b < U; b++) { if (seen[a][b] || !sky(b, a)) continue; List<int[]> q = new ArrayList<>(List.of(new int[]{b, a})); seen[a][b] = true; boolean shut = true;
            for (int i = 0; i < q.size(); i++) for (int e = 0; e < 4; e++) { int x = q.get(i)[0] + LU[e], z = q.get(i)[1] + LD[e]; if (at(g, x, z) == ' ' || at(g, x, z) == '~') shut = false; else if (sky(x, z) && !seen[z][x]) { seen[z][x] = true; q.add(new int[]{x, z}); } }
            if (shut) for (int[] c : q) court[c[1]][c[0]] = true; } }
        return u >= 0 && d >= 0 && u < U && d < D && court[d][u];
    }
    private boolean sky(int u, int d) { return at(g, u, d) == '_' || at(g, u, d) != ' ' && yard(u, d); }
    /** Makes the opening read as a court from above and from below: a pavement in two colours, a rim of another colour on the roof round it, and a beam over every side one walks in by. */
    private void courts(int top) {
        for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) {
            if (court(u, d)) { if (at(g, u, d) != 'u') put(u, y0 - 1, d, (u + d & 1) == 0 ? k.g("low") : k.g("path2")); continue; } int side = -1; boolean by = false; for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) by |= court(u + a, d + b); if (!by) continue; for (int e = 0; e < 4; e++) if (court(u + LU[e], d + LD[e])) side = e;
if (!tall(u, d) && covered(u, d)) put(u, top + 1, d, p.get("band", k.g("roof2F"))); if (side >= 0 && covered(u, d) && !wallish(at(g, u, d)) && at(g, u, d) != 'o') put(u, top - 1, d, w1("beam", (side & 1) == 0 ? "@U" : "@D")); }
    }

    // ---------------------------------------------------------------- raising it
    void build() {
        int h = p.h, top = y0 + h; clear(); foundation(); boolean[][] m = new boolean[D][U]; for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) m[d][u] = covered(u, d);
        for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) { char q = g[d][u]; if (q != ' ' && q != '~' && q != '!') put(u, y0 - 1, d, "ntvhfJKmsprwxyzCn".indexOf(q) >= 0 && k == Setting.DESERT ? floor : wallish(q) && !p.piles() ? k.g("base") : q == '_' && !p.piles() ? k.g("path2") : floor); }
        storey(g, y0, h);
        if (up != null && p.loft()) {
            for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) if (up[d][u] != ' ') put(u, top, d, floor); new Roof(this, m, top, p.roof, p.over).lay();
        } else if (up != null) {
            for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) { char q = up[d][u]; if (q == ' ') continue; if (Character.isDigit(g[d][u]) && q != '#' && q != 'O') continue; put(u, top, d, wallish(q) && k != Setting.HIGHLAND ? edge(u, d) : floor); }
            storey(up, top + 1, p.h2); boolean[][] a = new boolean[D][U], b = new boolean[D][U]; for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) { a[d][u] = up[d][u] != ' ' && up[d][u] != '_'; b[d][u] = m[d][u] && up[d][u] == ' ' && !Character.isDigit(g[d][u]); }
            new Roof(this, a, top + 1 + p.h2, p.roof, p.over).lay(); new Roof(this, b, top, p.get("low", "flat"), 0).lay();
        } else new Roof(this, m, top, p.roof, p.over).lay();
        courts(top); if (up != null) terrace(top + 1); lamps(g, y0, h, up != null && !p.loft()); if (up != null && !p.loft()) lamps(up, top + 1, p.h2, false);
        furnish(g, y0, h); if (up != null) furnish(up, top + 1, p.h2); outside(); if (wear != Wear.LIVED) decay();
    }
    /** A railing round the open part of the upper floor. */
    private void terrace(int y) { for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) if (up[d][u] == '_') for (int e = 0; e < 4; e++) if (at(up, u + LU[e], d + LD[e]) == ' ' && !Character.isDigit(at(g, u + LU[e], d + LD[e]))) { put(u, y, d, k.g("rail")); break; } }
    private String edge(int u, int d) { return beam.endsWith("_log") ? beam + "[axis=" + (at(up, u - 1, d) == ' ' || at(up, u + 1, d) == ' ' ? "@D" : "@U") + "]" : beam.equals("polished_basalt") ? beam + "[axis=@U]" : beam; }
    /** Takes the hill out of the rooms and a step around them. */
    private void clear() {
        int t = y0 + p.h + (up != null ? p.h2 + 1 : 0) + 3; for (int d = -1; d <= D; d++) for (int u = -1; u <= U; u++) { int q = c(u, d); if (q < 0) continue; boolean in = at(g, u, d) != ' '; if (!in && !touches(u, d)) continue; for (int y = y0; y < t; y++) if (in || w.hard(q, y) && !w.mine.get(w.i(q, y)) || w.wild(q, y)) if (in || !s.lane(q)) w.set(q, y, "air"); }
    }
    private boolean touches(int u, int d) { for (int e = 0; e < 4; e++) { char q = at(g, u + LU[e], d + LD[e]); if (q != ' ') return true; } return false; }

    private void foundation() {
        for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) {
            char q = g[d][u]; int e = c(u, d); if (q == ' ' || e < 0) continue; int a = w.ground(e); if (a > y0 - 1) a = Math.min(a, y0 - 1); boolean rim = touchesOut(u, d);
            if (q == '~') { for (int y = Math.max(-w.I.sea + 1, a); y < y0; y++) put(u, y, d, k.g("base")); continue; } // solid ramp or quay, shaped by outside()
            if (q == '!') continue;
            if (p.piles()) { boolean pile = pile(u, d); if (pile) for (int y = a - 2; y < y0 - 1; y++) put(u, y, d, k.g("pile").endsWith("_log") ? k.g("pile") + "[axis=y]" : k.g("pile")); }
            else for (int y = a - 1; y < y0 - 1; y++) put(u, y, d, rim ? (y < a + 1 || Grid.hash(e, y, 7) < .22 ? k.g("base2") : k.g("base")) : k.g("base2"));
        }
        if (p.piles()) for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) if (g[d][u] != ' ' && g[d][u] != '~' && g[d][u] != '!') { // bearers from pile to pile under the floor
            boolean row = line(d, D), col = line(u, U); if ((row || col) && !pile(u, d)) add(u, y0 - 2, d, w1("beam", row ? "@U" : "@D")); }
    }
    private String w1(String key, String axis) { String b = k.g(key); return b.endsWith("_log") || b.equals("polished_basalt") ? b + "[axis=" + axis + "]" : b; }
    private boolean touchesOut(int u, int d) { for (int e = 0; e < 4; e++) if (at(g, u + LU[e], d + LD[e]) == ' ') return true; return false; }
    private static boolean line(int i, int n) { int m = n - 1, parts = Math.max(1, Math.round(m / 4f)); for (int j = 0; j <= parts; j++) if (Math.round(m * j / (float) parts) == i) return true; return false; }
    private boolean pile(int u, int d) { if (line(u, U) && line(d, D)) return true; char q = at(g, u, d); if (q != 'O' && q != 'o') return false; for (int e = 0; e < 4; e++) if (at(g, u + LU[e], d + LD[e]) == ' ') return true; return false; }

    private void storey(char[][] m, int y, int h) {
        for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) {
            char q = m[d][u]; boolean out = false; for (int e = 0; e < 4; e++) { char a = at(m, u + LU[e], d + LD[e]); if (!wallish(a) && a != '.' && ", _~!o=".indexOf(a) >= 0) out = true; }
            boolean along = wallish(at(m, u - 1, d)) || wallish(at(m, u + 1, d)); String top = w1("beam", along ? "@U" : "@D"), lo = m == up ? wall : low;
            switch (q) {
                case 'O' -> { for (int i = 0; i < h; i++) put(u, y + i, d, post.endsWith("_log") || post.equals("polished_basalt") ? post + "[axis=y]" : post); }
                case '#', 'E' -> { put(u, y, d, lo); for (int i = 1; i < h - 1; i++) put(u, y + i, d, i == h - 2 && h > 3 && !p.get("band", "").isEmpty() && out ? p.get("band", "") : wall); put(u, y + h - 1, d, top); }
                case 'W' -> { put(u, y, d, lo); int hi = h > 3 && p.tall() ? 2 : 1; for (int i = 1; i < h - 1; i++) put(u, y + i, d, i <= hi ? glass(u, d, m) : wall); put(u, y + h - 1, d, top); }
                case 'D' -> door(m, u, y, d, h, top);
                case 'G' -> { for (int i = 0; i < h - 1; i++) put(u, y + i, d, "air"); put(u, y + h - 1, d, h > 3 ? top : "air"); if (h <= 3) put(u, y + h - 1, d, wood + "_slab[type=top]"); if (m == g) doors.add(new Spot(c(u, d), y, "G")); }
                case 'o' -> { for (int i = 0; i < h - 1; i++) put(u, y + i, d, p.stone() ? post : post.endsWith("_log") ? post + "[axis=y]" : k.g("rail")); put(u, y + h - 1, d, top); }
                case '=' -> { put(u, y, d, k.g("rail")); }
                default -> {}
            }
        }
    }
    private String glass(int u, int d, char[][] m) { if (!pane.equals("air")) return pane; char s = side(m, u, d); return wood + "_trapdoor[facing=@" + s + ",open=true,half=bottom]"; }
    /** The side of a wall that looks outside. */
    private char side(char[][] m, int u, int d) { for (int e = 0; e < 4; e++) if (at(m, u + LU[e], d + LD[e]) == ' ') return LN[e]; for (int e = 0; e < 4; e++) if (",_=o~".indexOf(at(m, u + LU[e], d + LD[e])) >= 0) return LN[e]; return 'F'; }
    private void door(char[][] m, int u, int y, int d, int h, String top) {
        char in = 'x'; for (int e = 0; e < 4; e++) { char a = at(m, u + LU[e], d + LD[e]); if (!wallish(a) && ", _~!o=".indexOf(a) < 0 && (in == 'x' || !wallish(at(m, u - LU[e], d - LD[e])))) in = LN[e]; } // it opens inward, across the way through
        for (int e = 0; e < 4 && in == 'x'; e++) { char a = at(m, u + LU[e], d + LD[e]), b = at(m, u - LU[e], d - LD[e]); if (",_".indexOf(a) >= 0 && !wallish(b) && b != 'o') in = LN[e]; } if (in == 'x') in = 'B'; // between a yard and the street, or two yards
        int e = in == 'F' ? 0 : in == 'R' ? 1 : in == 'B' ? 2 : 3; boolean pairL = at(m, u - 1, d) == 'D' || at(m, u, d - 1) == 'D', pairR = at(m, u + 1, d) == 'D' || at(m, u, d + 1) == 'D'; int lu = LU[e + 3 & 3], ld = LD[e + 3 & 3]; boolean other = at(m, u + lu, d + ld) == 'D'; boolean left = pairL || pairR ? !other : Grid.hash(u, d, r.integers(99)) < .5; if (mirror && (pairL || pairR)) left = !left;
        String t = wood + "_door[facing=@" + in + ",hinge=" + (left ? "left" : "right") + ",half="; if (wear == Wear.LIVED || Grid.hash(u, d, 5) < .4) { put(u, y, d, t + "lower]"); put(u, y + 1, d, t + "upper]"); } for (int i = 2; i < h - 1; i++) put(u, y + i, d, wall); put(u, y + h - 1, d, top); if (m == g) doors.add(new Spot(c(u, d), y, "D"));
    }

    // ---------------------------------------------------------------- light
    /** Beams across every room with lanterns under them. */
    private void lamps(char[][] m, int y, int h, boolean ceiling) {
        boolean[][] seen = new boolean[D][U]; for (int d0 = 0; d0 < D; d0++) for (int u0 = 0; u0 < U; u0++) {
            if (seen[d0][u0] || !inside(m, u0, d0)) continue; List<int[]> room = new ArrayList<>(); ArrayDeque<int[]> q = new ArrayDeque<>(); q.add(new int[]{u0, d0}); seen[d0][u0] = true;
            while (!q.isEmpty()) { int[] a = q.poll(); room.add(a); for (int e = 0; e < 4; e++) { int u = a[0] + LU[e], d = a[1] + LD[e]; if (u >= 0 && d >= 0 && u < U && d < D && !seen[d][u] && inside(m, u, d)) { seen[d][u] = true; q.add(new int[]{u, d}); } } }
            int lo = 99, hi = -1; for (int[] a : room) { lo = Math.min(lo, a[1]); hi = Math.max(hi, a[1]); } int n = Math.max(1, Math.round((hi - lo + 1) / 5f)); if (room.size() < 4) n = 1; if (wear == Wear.RUINED) n = 0;
            for (int i = 0; i < n; i++) {
                int d = lo + (int) ((hi - lo + 1) * (i + .5) / n); for (int t = 0; t < 9; t++) { int e = d + ((t & 1) == 0 ? t / 2 : -(t + 1) / 2); if (e < lo || e > hi) continue; boolean clear = true; for (int u = 0; u < U; u++) if (Character.isDigit(at(m, u, e)) || at(m, u, e) == 'l') clear = false; if (clear) { d = e; break; } } int a = 99, b = -1; for (int[] t : room) if (t[1] == d) { a = Math.min(a, t[0]); b = Math.max(b, t[0]); } if (b < 0) continue; int e = b; for (int u = a; u <= b; u++) if (!inside(m, u, d)) { e = u - 1; break; } // the first unbroken stretch
                if (e - a > 11) e = a + 11; boolean roofed = true; for (int u = a; u <= e; u++) if (at(m, u, d) == '_') roofed = false; if (!roofed) continue;
                if (!ceiling) for (int u = a; u <= e; u++) if (!hard(u, y + h, d)) put(u, y + h, d, w1("beam", "@U")); // a tie beam from wall to wall
                int u = (a + e) / 2; if (Character.isDigit(at(m, u, d))) u++; for (int t = 0; t <= e - a; t++) { int v = (a + e) / 2 + ((t & 1) == 0 ? t / 2 : -(t + 1) / 2); if (v >= a && v <= e && ".-+".indexOf(at(m, v, d)) >= 0) { u = v; break; } } // over free floor: whoever climbs on a table must not get stuck under the lamp
                if (hard(u, y + h, d) && !hard(u, y + h - 1, d)) { if (wear == Wear.LIVED) put(u, y + h - 1, d, "lantern[hanging=true]"); else if (wear == Wear.ABANDONED) put(u, y + h - 1, d, "chain[axis=y]"); }
            }
        }
    }
    private boolean inside(char[][] m, int u, int d) { char q = at(m, u, d); return q != ' ' && q != '~' && q != '!' && q != '_' && !wallish(q) && q != 'o' && q != '=' && (m != g || d >= p.open && !yard(u, d)); }

    // ---------------------------------------------------------------- furniture
    /** Away from the wall something stands against, back wall first. */
    private char off(char[][] m, int u, int d) { int[] o = {2, 3, 1, 0}; if (at(m, u, d) == 'h' || at(m, u, d) == 'H') for (int e : new int[]{0, 1, 3, 2}) { char a = at(m, u + LU[e], d + LD[e]); if (!wallish(a) && a != ' ' && a != 'h' && a != 'H') return LN[e]; } for (int e : o) { char q = at(m, u + LU[e], d + LD[e]); if (wallish(q) && q != 'D' && q != 'G' || q == '=') { int t = e + 2 & 3; char a = at(m, u + LU[t], d + LD[t]); if (!wallish(a)) return LN[t]; } } return 'F'; }
    static char turn(char q) { return q == 'F' ? 'B' : q == 'B' ? 'F' : q == 'L' ? 'R' : 'L'; }
    private void furnish(char[][] m, int y, int h) {
        for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) {
            char q = m[d][u], o = off(m, u, d); String to = "[facing=@" + o + "]";
            switch (q) {
                case 'B' -> { for (int e = 0; e < 4; e++) if (at(m, u + LU[e], d + LD[e]) == 'b') { char f = LN[e + 2 & 3]; String b = k.list("beds")[(bedColour + beds.size()) % 3] + "_bed[facing=@" + f + ",part="; put(u, y, d, b + "head]"); put(u + LU[e], y, d + LD[e], b + "foot]"); beds.add(new Spot(c(u, d), y, "bed")); break; } }
                case 'J', 'K', 'Q' -> { String[] j = p.jobs()[q == 'J' ? 0 : q == 'K' ? 1 : 2].split(":"); put(u, y, d, station(j[0], o)); jobs.add(new Spot(c(u, d), y, j[0] + "|" + j[1])); side.add(o); }
                case 'r' -> put(u, y, d, Grid.hash(u, d, 3 + ox) < .5 ? "barrel[facing=up]" : "barrel[facing=@" + o + "]");
                case 'R' -> { put(u, y, d, "barrel[facing=@" + o + "]"); put(u, y + 1, d, Grid.hash(u, d, 9 + oz) < .6 ? "barrel[facing=@" + o + "]" : p.get("z", "barrel[facing=up]").split(";")[0].replace("@I", "@" + o)); }
                case 'C' -> { put(u, y, d, "chest" + to); chests.add(new Spot(c(u, d), y, "side")); }
                case 't' -> { put(u, y, d, wood + "_stairs[facing=@" + turn(o) + ",half=top]"); /* a fence as a leg is higher than a villager can step down from */ }
                case 'T' -> { put(u, y, d, wood + "_stairs[facing=@" + turn(o) + ",half=top]"); if (Grid.hash(u, d, 4 + ox) < .5) put(u, y + 1, d, Grid.hash(u, d, 5) < .5 ? "potted_" + plant() : "candle[candles=2,lit=" + (wear == Wear.LIVED) + "]"); }
                case 'c' -> { char f = 'F'; for (int e = 0; e < 4; e++) { char a = at(m, u + LU[e], d + LD[e]); if (a == 't' || a == 'T') f = LN[e]; } put(u, y, d, wood + "_stairs[facing=@" + turn(f) + "]"); } // the back of the seat is away from the table
                case 'h' -> { put(u, y, d, "furnace[facing=@" + o + ",lit=" + (wear == Wear.LIVED) + "]"); flue(u, y + 1, d); }
                case 'H' -> { put(u, y, d, p.get("fire", "blast_furnace[facing=@F,lit=true]").replace("@F", "@" + o)); flue(u, y + 1, d); }
                case 's' -> { put(u, y, d, "bookshelf"); if (h > 2 && Grid.hash(u, d, 8) < .7) put(u, y + 1, d, "bookshelf"); }
                case 'm' -> put(u, y, d, "crafting_table");
                case 'w' -> put(u, y, d, "water_cauldron[level=3]");
                case 'p' -> put(u, y, d, "decorated_pot[facing=@F]");
                case 'v' -> { put(u, y, d, wood + "_stairs[facing=@" + turn(o) + ",half=top]"); put(u, y + 1, d, "potted_" + plant()); }
                case 'f' -> put(u, y, d, wood + "_stairs[facing=@" + turn(o) + ",half=top]");
                case 'F' -> { put(u, y, d, wood + "_stairs[facing=@" + turn(o) + ",half=top]"); String z = p.get("top", ""); if (!z.isEmpty()) put(u, y + 1, d, z.split(";")[(u + d) % z.split(";").length]); }
                case 'x', 'y', 'z' -> { String[] z = p.get(String.valueOf(q), "barrel[facing=up]").split(";"); String b = z[(u + d + r.integers(2)) % z.length].replace("@I", "@" + o); put(u, y, d, b); if (q != 'y' && z.length > 1 && Grid.hash(u, d, 11 + ox) < .45 && Masonry.look(Masonry.id(b)).kind == 1 && b.indexOf("slab") < 0 && !b.startsWith("sea_pickle")) put(u, y + 1, d, z[0].replace("@I", "@" + o)); }
                case '-' -> put(u, y - 1, d, k.list("beds")[bedColour] + "_wool"); // let into the floor: villagers hop at the edge of a carpet
                case '+' -> put(u, y - 1, d, p.get("mat", "brown") + "_wool");
                case 'l' -> { for (int i = 0; i <= h; i++) put(u, y + i, d, "scaffolding[bottom=false,distance=0]"); } // players climb it, villagers go round it; a ladder carries them up and never down
                case 'a' -> put(u, y, d, "hay_block[axis=@U]");
                case 'g' -> { put(u, y, d, k == Setting.DESERT || k == Setting.TROPICAL ? "sand" : "farmland[moisture=7]"); }
                case 'u' -> { put(u, y - 1, d, "water"); put(u, y - 2, d, k.g("base2")); }
                case 'L' -> put(u, y, d, "lantern[hanging=false]");
                case 'e' -> { put(u, y, d, "bell[attachment=floor,facing=@F]"); s.bell(c(u, d), y); }
                default -> { if (Character.isDigit(q)) step(m, u, y, d, q - '1'); }
            }
        }
    }
    private String plant() { return switch (k) { case TEMPERATE -> "blue_orchid"; case TROPICAL -> "fern"; case MANGROVE -> "mangrove_propagule"; case GLACIAL -> "spruce_sapling"; case VOLCANIC -> "red_mushroom"; case DESERT -> "cactus"; case HIGHLAND -> "azure_bluet"; default -> "azalea_bush"; }; }
    static String station(String job, char o) {
        String f = "[facing=@" + o + "]"; return switch (job) { case "farmer" -> "composter[level=4]"; case "fisherman" -> "barrel[facing=up]"; case "shepherd" -> "loom" + f; case "fletcher" -> "fletching_table"; case "librarian" -> "lectern" + f; case "cartographer" -> "cartography_table"; case "cleric" -> "brewing_stand"; case "armorer" -> "blast_furnace[facing=@" + o + ",lit=false]"; case "butcher" -> "smoker" + f; case "leatherworker" -> "water_cauldron[level=2]"; case "mason" -> "stonecutter" + f; case "toolsmith" -> "smithing_table"; case "weaponsmith" -> "grindstone[face=floor,facing=@" + o + "]"; case "shipwright" -> "endlessocean:port_bench" + f; default -> throw new IllegalArgumentException(job); };
    }
    /** A stair to the upper floor: 1, 2, 3 ... rise one block each. */
    private void step(char[][] m, int u, int y, int d, int n) {
        char to = 'B'; for (int e = 0; e < 4; e++) { char a = at(m, u + LU[e], d + LD[e]); if (a == '1' + n + 1) to = LN[e]; else if (a == '1' + n - 1 && !hasNext(m, u, d, n)) to = LN[e + 2 & 3]; }
        for (int i = 0; i < n; i++) put(u, y + i, d, i == n - 1 ? k.g("step").equals("mangrove") ? wood + "_planks" : stairFull() : stairFull()); put(u, y + n, d, stairs() + "_stairs[facing=@" + to + "]"); for (int i = 1; i <= 3; i++) if (y + n + i <= y + p.h + 2) put(u, y + n + i, d, "air");
    }
    private boolean hasNext(char[][] m, int u, int d, int n) { for (int e = 0; e < 4; e++) if (at(m, u + LU[e], d + LD[e]) == '1' + n + 1) return true; return false; }
    private String stairs() { return k == Setting.DESERT ? "sandstone" : k == Setting.CRYSTAL ? "polished_diorite" : k == Setting.VOLCANIC ? "blackstone" : wood; }
    private String stairFull() { return k == Setting.DESERT ? "sandstone" : k == Setting.CRYSTAL ? "polished_diorite" : k == Setting.VOLCANIC ? "blackstone" : wood + "_planks"; }
    /** A chimney from here through the roof, with smoke while somebody lives there. */
    private void flue(int u, int y, int d) {
        int q = c(u, d); if (q < 0) return; int t = y; for (int i = y; i < y + 16; i++) if (w.mine.get(w.i(q, i)) && w.hard(q, i)) t = i; for (int e = 0; e < 4; e++) { int n = c(u + LU[e], d + LD[e]); if (n >= 0) for (int i = y; i < y + 14; i++) if (w.mine.get(w.i(n, i)) && w.hard(n, i)) t = Math.max(t, i); }
        for (int i = y; i <= t + 1; i++) put(u, i, d, k.g("flue")); String f = k.g("flue"); put(u, t + 2, d, f.equals("terracotta") ? "sandstone_wall" : f.replaceAll("s$", "") + "_wall"); if (wear == Wear.LIVED) s.smoke(q, t + 3);
    }

    // ---------------------------------------------------------------- outside
    private void outside() {
        // lanterns by the doors on a real bracket
        for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) if ((g[d][u] == 'D' || g[d][u] == 'G' && at(g, u - 1, d) != 'G') && wear == Wear.LIVED) for (int e = 0; e < 4; e++) {
            char a = at(g, u + LU[e], d + LD[e]); if (a != ' ') continue; for (int q = -1; q <= 1; q += 2) { int su = u + LD[e] * q, sd = d + LU[e] * q; char b = at(g, su, sd); if (b == 'D' || b == 'G' || !wallish(b)) continue; int lu = su + LU[e], ld = sd + LD[e]; if (at(g, lu, ld) != a) continue; int y = y0 + 2, lc = c(lu, ld); if (lc < 0 || s.lane(lc)) continue; if (hard(lu, y, ld) || hard(lu, y - 1, ld) || !hard(su, y, sd)) continue; put(lu, y, ld, wood + "_fence"); put(lu, y - 1, ld, "lantern[hanging=true]"); break; } break; }
        String x = p.get("feat", ""); if (x.contains("shade")) shades(); if (x.contains("buttress")) buttress(); if (x.contains("bank")) bank(); if (x.contains("jars")) jars(); if (x.contains("boxes")) boxes();
        for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) { if (g[d][u] == '~') slip(u, d); }
    }
    private void outer(char want, java.util.function.BiConsumer<int[], Integer> f) { for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) if (g[d][u] == want) for (int e = 0; e < 4; e++) if (at(g, u + LU[e], d + LD[e]) == ' ') f.accept(new int[]{u, d}, e); }
    /** A little roof over every window. */
    private void shades() { outer('W', (a, e) -> add(a[0] + LU[e], y0 + (p.h > 3 && p.tall() ? 3 : 2), a[1] + LD[e], (k == Setting.VOLCANIC || k == Setting.CRYSTAL ? "waxed_copper" : wood) + "_trapdoor[facing=@" + LN[e] + ",half=top,open=false]")); }
    /** Herbs under the windows. */
    private void boxes() { outer('W', (a, e) -> { int u = a[0] + LU[e], d = a[1] + LD[e], q = c(u, d); if (q >= 0 && !s.lane(q) && !hard(u, y0, d)) { put(u, y0, d, wood + "_trapdoor[facing=@" + LN[e] + ",half=top,open=false]"); put(u, y0 + 1, d, "potted_" + plant()); } }); }
    /** Sloping stone against the posts. */
    private void buttress() { outer('O', (a, e) -> { int u = a[0] + LU[e], d = a[1] + LD[e], q = c(u, d); if (q < 0 || s.lane(q) || at(g, u + LU[e], d + LD[e]) != ' ' || e == 0) return; int b = Math.min(w.under(q, y0 + 1), y0); for (int y = b - 1; y <= y0; y++) put(u, y, d, k.g("base")); put(u, y0 + 1, d, k.g("step") + "_stairs[facing=@" + LN[e + 2 & 3] + "]"); }); }
    /** Earth heaped against the long walls. */
    private void bank() { for (int d = 0; d < D; d++) for (int s0 = -1; s0 <= 1; s0 += 2) for (int o = 1; o <= 3; o++) { int e = s0 < 0 ? 0 : U - 1; if (!wallish(g[d][e]) || g[d][e] == 'D' || g[d][e] == 'G') continue; int u = e + s0 * o, q = c(u, d); if (q < 0 || s.lane(q) || s.taken(q)) break; int t = y0 + (o == 1 ? 2 : o == 2 ? 1 : 0), b = Math.min(w.under(q, y0 + 2), t); if (o == 1 && g[d][e] == 'W') t = y0 + 1; for (int y = b - 1; y < t; y++) put(u, y, d, y == t - 1 ? s.turf() : "dirt"); } }
    /** Rainwater jars under the corners of the eaves. */
    private void jars() { for (int s0 = 0; s0 < 2; s0++) { int u = s0 == 0 ? -1 : U, d = p.open + 1, q = c(u, d); if (q < 0 || s.lane(q) || s.taken(q) || hard(u, y0, d) || !hard(u, y0 - 1, d) || !hard(s0 == 0 ? 0 : U - 1, y0, d)) continue; put(u, y0, d, s0 == 0 ? "water_cauldron[level=3]" : "decorated_pot[facing=@F]"); } }
    /** A slipway: each row toward the water lies one step lower. */
    private void slip(int u, int d) { int n = 0; while (at(g, u, d + n) == '~') n++; int t = y0 - n; int q = c(u, d); if (q < 0) return; for (int y = t + 1; y < y0 + 2; y++) put(u, y, d, y < 0 ? "water" : "air"); put(u, t, d, k.g("step") + "_stairs[facing=@B" + (t < 0 ? ",waterlogged=true" : "") + "]"); for (int y = Math.max(-w.I.sea + 1, t - 1); y > -w.I.sea && !w.own(q, y); y--) put(u, y, d, k.g("base")); }

    // ---------------------------------------------------------------- after the people have gone
    private void decay() {
        List<Integer> own = new ArrayList<>(); int hi = y0; for (int d = -2; d <= D + 1; d++) for (int u = -2; u <= U + 1; u++) { int q = c(u, d); if (q < 0) continue; for (int y = y0 - 1; y < y0 + 22; y++) if (w.mine.get(w.i(q, y)) && !s.lane(q)) { own.add(w.i(q, y)); hi = Math.max(hi, y); } }
        if (wear == Wear.RUINED) { // one corner gave way: everything above a slope that starts there is gone, and lies below it
            int cu = r.random() < .5 ? 0 : U - 1, cd = r.random() < .5 ? D - 1 : p.open; double slope = r.uniform(.55, .8), base = r.uniform(.2, 1.4), reach = Math.max(U, D); int fell = 0;
            for (int d = -2; d <= D + 1; d++) for (int u = -2; u <= U + 1; u++) { int q = c(u, d); if (q < 0) continue; double a = Math.hypot(u - cu, d - cd), t = y0 + base + a * slope + 1.6 * Grid.fbm(u / 2.3, d / 2.3, ox + 77, 2); for (int y = Math.max(y0, (int) Math.ceil(t)); y <= hi; y++) if (w.mine.get(w.i(q, y))) { String n = w.at(q, y); if (n.contains("_bed[") || n.startsWith("chest")) continue; w.set(q, y, "air"); fell++; } }
            for (int n = Math.min(26, fell / 10), i = 0, z = 0; i < n && z < 300; z++) { int u = (int) Math.rint(cu + r.normal() * U * .3), d = (int) Math.rint(cd + r.normal() * D * .3), q = c(u, d); if (q < 0 || s.lane(q) || at(g, u, d) == ' ' && s.taken(q)) continue; int y = w.ground(q); if (y > y0 + 1 || y < y0 - 3) continue; String t = r.random() < .5 ? k.g("low") : r.random() < .5 ? k.g("base2") : wall; String under = w.at(q, y - 1); if (under.contains("stairs") || under.contains("slab") || under.contains("_bed") || under.contains("fence") || under.startsWith("chest") || w.mat(q, y - 1).kind != 1 || !w.square(q, y - 1, 0) || !w.square(q, y - 1, 1)) continue; w.set(q, y, r.random() < .3 ? roof + "_slab[type=bottom]" : t); i++; }
        }
        for (int j : own) { int q = j / w.I.ny, y = j % w.I.ny - w.I.sea; if (!w.mine.get(j)) continue; String n = w.at(q, y), id = Masonry.id(n); double e = Grid.hash(q, y, 31);
            if (id.endsWith("_pane") && e < .55) w.set(q, y, e < .2 ? "cobweb" : "air"); else if (id.endsWith("carpet") && e < .6 || id.startsWith("potted") && e < .8 || id.startsWith("candle")) w.set(q, y, "air"); else if (id.equals("water_cauldron")) w.set(q, y, "cauldron"); else if (id.equals("cobblestone") && e < .5) w.set(q, y, "mossy_cobblestone"); else if (id.equals("stone_bricks") && e < .5) w.set(q, y, e < .25 ? "mossy_stone_bricks" : "cracked_stone_bricks"); else if (id.equals("polished_blackstone_bricks") && e < .5) w.set(q, y, "cracked_polished_blackstone_bricks"); else if (id.equals("mud_bricks") && e < .4) w.set(q, y, "packed_mud"); }
        // webs in the corners, moss on what is left
        for (int d = 0; d < D; d++) for (int u = 0; u < U; u++) if (at(g, u, d) == '.' && r.random() < .10) { int y = y0 + p.h - 1; if (hard(u, y + 1, d) && !hard(u, y, d)) { int n = 0; for (int e = 0; e < 4; e++) { int q = c(u + LU[e], d + LD[e]); if (q >= 0 && w.square(q, y, 0) && w.square(q, y, 1) && w.mat(q, y).kind == 1) n++; } if (n > 0) put(u, y, d, "cobweb"); } else if (hard(u, y0 - 1, d) && !hard(u, y0, d) && w.mat(c(u, d), y0 - 1).kind == 1) put(u, y0, d, "moss_carpet"); }
        beds.clear(); jobs.clear();
    }
}
