package com.raftime.endlessocean.isles.design2;

import java.util.*;

/** A drawn floor plan: rows from the back wall to the lane, an optional upper floor and options (see Plans). */
public final class Plan {
    public enum Use { HOME, WORK, STALL, STORE, HALL }
    public final Setting k; public final Use use; public final String name; final char[][] rows, upper; /** Width and depth. */ public final int U, D; final int h, h2, over, open; final String roof; private final Map<String, String> o = new HashMap<>(); /** Beds in it. */ public final int beds;

    Plan(Setting k, Use use, String name, String opts, List<String> low, List<String> up) {
        this.k = k; this.use = use; this.name = name; for (String w : opts.trim().split("\\s+")) if (!w.isEmpty()) { int i = w.indexOf('='); if (i < 0) o.put(w, "1"); else o.put(w.substring(0, i), w.substring(i + 1)); }
        D = low.size(); int m = 0; for (String s : low) m = Math.max(m, s.length()); for (String s : up) m = Math.max(m, s.length()); U = m; rows = grid(low); upper = up.isEmpty() ? null : grid(up); h = num("h", 3); h2 = num("h2", 3); over = num("over", 1); open = num("open", 0); roof = get("roof", "gable");
        int b = 0; for (char[][] g : upper == null ? new char[][][]{rows} : new char[][][]{rows, upper}) for (char[] c : g) for (char q : c) if (q == 'B') b++; beds = b;
    }
    /** Row 0 of the result is the one at the lane. */
    private char[][] grid(List<String> l) { char[][] g = new char[D][U]; for (int d = 0; d < D; d++) { String s = d < l.size() ? l.get(l.size() - 1 - d) : ""; for (int u = 0; u < U; u++) g[d][u] = u < s.length() ? s.charAt(u) : ' '; } return g; }
    int num(String n, int d) { return o.containsKey(n) ? Integer.parseInt(o.get(n)) : d; }
    String get(String n, String d) { return o.getOrDefault(n, d); }
    boolean loft() { return o.containsKey("loft"); }
    boolean piles() { return o.containsKey("piles"); }
    boolean stone() { return o.containsKey("stone"); }
    boolean tall() { return o.containsKey("tall"); }
    /** Next to the water, or anywhere. */
    boolean shore() { return o.containsKey("shore"); }
    /** "profession:title" of every work place, J first. */
    public String[] jobs() { return o.containsKey("job") ? o.get("job").split(",") : new String[0]; }
    /** Where the lane meets it: the open cell of the front row nearest to the first door. */
    int entry() {
        int door = U / 2; found: for (int d = 0; d < D; d++) { int a = -1, b = -1; for (int u = 0; u < U; u++) if (rows[d][u] == 'D' || rows[d][u] == 'G') { if (a < 0) a = u; b = u; } if (a >= 0) { door = (a + b) / 2; break found; } }
        int best = door; double far = 99; for (int u = 0; u < U; u++) if (",_DG.".indexOf(rows[0][u]) >= 0 && Math.abs(u - door) < far) { far = Math.abs(u - door); best = u; } return best;
    }
    @Override public String toString() { return k.key() + "." + use.name().toLowerCase(Locale.ROOT) + "." + name; }
}
