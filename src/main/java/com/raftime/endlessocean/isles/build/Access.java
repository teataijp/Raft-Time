package com.raftime.endlessocean.isles.build;

import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/**
 * Whether a player who lands gets to what a design furnished: every chest seen from a place one can stand on, every door open on both sides, no built room closed. Only for the audit.
 * A chest of the kinds main and side out of reach is a fault. Secrets, doors and rooms are named to look at: a wall to break, a ladder or a dive may be meant. hook("hidden", x, y, z, r) says so and keeps the audit quiet within r.
 */
public final class Access {
    private Access() {}
    private static boolean hard(Volume v, int i) { int k = Mat.kind(v.v[i] & 255); return k == 1 || k == 3; }
    /** So near the edge of the grid nothing may stand above the sea: it would be sawn off there. */ private static final int RIM = 4;
    public static List<Support.Finding> check(Volume v, List<Support.Finding> out) {
        int cut = 0, at = -1; for (int c = 0; c < v.n2; c++) { int x = c % v.nx, z = c / v.nx; if (Math.min(Math.min(x, z), Math.min(v.nx - 1 - x, v.nz - 1 - z)) >= RIM) continue; for (int y = v.sea; y < v.ny; y++) if (v.v[c * v.ny + y] != 0 && v.v[c * v.ny + y] != v.fluid.id) { if (cut++ == 0) at = c * v.ny + y; } } if (cut > 0) out.add(new Support.Finding(true, "cut off at the rim", (int) Math.floor(v.X[at / v.ny]), at % v.ny - v.sea, (int) Math.floor(v.Z[at / v.ny]), cut, "stands within " + RIM + " columns of the edge of the grid"));
        Anchor from = null; for (Anchor a : v.anchors) if (a.kind().equals(Anchor.LANDING)) { from = a; break; } if (from == null) return out; final BitSet w = walk(v, from.x(), from.z(), 6); if (w.isEmpty()) return out; final int ny = v.ny;
        for (Anchor a : v.anchors) if (a.kind().equals(Anchor.CHEST) && !hidden(v, a.x(), a.y(), a.z()) && !sees(v, w, v.cell(a.x(), a.z()), a.y() + v.sea)) out.add(new Support.Finding(!a.arg().equals("secret"), "chest out of reach", (int) Math.floor(a.x()), a.y(), (int) Math.floor(a.z()), 1, a.arg()));
        for (Map.Entry<Integer, String> e : v.blocks.entrySet()) { String t = e.getValue(); if (!t.contains("_door[") || !t.contains("half=lower")) continue; int c = e.getKey() / ny, y = e.getKey() % ny, d = t.contains("facing=east") || t.contains("facing=west") ? 1 : v.nx; boolean f = stands(w, v, c + d, y), g = stands(w, v, c - d, y); if ((!f || !g) && !hidden(v, v.X[c], y - v.sea, v.Z[c])) out.add(new Support.Finding(false, f || g ? "door leads nowhere" : "door out of reach", (int) Math.floor(v.X[c]), y - v.sea, (int) Math.floor(v.Z[c]), 1, t.replace("minecraft:", "").replaceAll("\\[.*", ""))); }
        // rooms: places to stand in air somebody built, under a roof, that nobody gets to
        BitSet left = new BitSet(); for (int c = 0; c < v.n2; c++) { boolean roof = false; for (int y = ny - 3; y > 0; y--) { int i = c * ny + y; if (hard(v, i + 2)) roof = true; if (roof && v.v[i] == 0 && v.tag[i] == Volume.BUILT && v.v[i + 1] == 0 && hard(v, i - 1) && !w.get(i)) left.set(i); } }
        for (int s = left.nextSetBit(0); s >= 0; s = left.nextSetBit(s)) { ArrayDeque<Integer> q = new ArrayDeque<>(List.of(s)); left.clear(s); int n = 0; boolean open = false; while (!q.isEmpty()) { int i = q.poll(), c = i / ny; n++; for (int d : new int[]{1, -1, v.nx, -v.nx}) for (int k = -1; k < 2; k++) { int j = (c + d) * ny + i % ny + k; if (j < 0 || j >= v.v.length) continue; open |= w.get(j); if (left.get(j)) { left.clear(j); q.add(j); } } } int c = s / ny; if (n >= 9 && !hidden(v, v.X[c], s % ny - v.sea, v.Z[c])) out.add(new Support.Finding(false, open ? "way in too low" : "closed room", (int) Math.floor(v.X[c]), s % ny - v.sea, (int) Math.floor(v.Z[c]), n, open ? "a step under a lintel, or a drop with no way back" : "nobody gets in")); }
        return out;
    }
    private static boolean hidden(Volume v, double x, double y, double z) { for (Anchor a : v.anchors) if (a.kind().equals(Anchor.HOOK) && a.arg().equals("hidden") && hypot(a.x() - x, a.z() - z) <= a.r() && Math.abs(a.y() - y) <= Math.max(4, a.r())) return true; return false; }
    private static boolean stands(BitSet w, Volume v, int c, int y) { for (int k = -1; k < 2; k++) if (c >= 0 && c < v.n2 && w.get(c * v.ny + y + k)) return true; return false; }
    /** The places Check.walk finds, less those behind a step where the head would hit: whoever steps up or down needs two free blocks at the higher level on both sides. */
    private static BitSet walk(Volume v, double x, double z, double r) {
        BitSet any = Check.walk(v, x, z, r), seen = new BitSet(); int ny = v.ny, nx = v.nx, n = 0, m = 0; int[] q = new int[1 << 16], D = {1, -1, nx, -nx}; for (int c = 0; c < v.n2; c++) if (hypot(v.X[c] - x, v.Z[c] - z) <= r) for (int y = 1; y < ny - 3; y++) if (any.get(c * ny + y)) { seen.set(c * ny + y); if (n == q.length) q = Arrays.copyOf(q, n * 2); q[n++] = c * ny + y; }
        while (m < n) { int i = q[m++], c = i / ny, y = i % ny, cx = c % nx, cz = c / nx; for (int d = 0; d < 4; d++) { if (d == 0 && cx == nx - 1 || d == 1 && cx == 0 || d == 2 && cz == v.nz - 1 || d == 3 && cz == 0) continue; int e = c + D[d]; for (int k = 1; k >= -3; k--) { int g = y + k, j = e * ny + g; if (g < 1 || g >= ny - 3 || seen.get(j) || !any.get(j)) continue; int hi = Math.max(y, g); if (hard(v, c * ny + hi) || hard(v, c * ny + hi + 1) || hard(v, e * ny + hi) || hard(v, e * ny + hi + 1)) continue; seen.set(j); if (n == q.length) q = Arrays.copyOf(q, n * 2); q[n++] = j; } } } return seen;
    }
    private static final String[] THIN = {"slab", "stairs", "fence", "pane", "bars", "chain", "carpet", "_door", "trapdoor", "_bed", "_wall"};
    /** A clear line from the eyes of somebody within reach to the chest. */
    private static boolean sees(Volume v, BitSet w, int c, int y) {
        if (c < 0) return false; int nx = v.nx, cx = c % nx, cz = c / nx; for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) for (int k = -3; k <= 2; k++) { int X = cx + b, Z = cz + a; if (X < 0 || Z < 0 || X >= nx || Z >= v.nz || y + k < 1 || !w.get((Z * nx + X) * v.ny + y + k)) continue; double ex = X + .5, ey = y + k + 1.6, ez = Z + .5; boolean ok = true; for (int i = 1; i < 24 && ok; i++) { double t = i / 24.; int gx = (int) (ex + (cx + .5 - ex) * t), gy = (int) (ey + (y + .8 - ey) * t), gz = (int) (ez + (cz + .5 - ez) * t); if (gx == cx && gy == y && gz == cz) break; if (gx == X && gz == Z) continue; int m = (gz * nx + gx) * v.ny + gy; if (!hard(v, m)) continue; String s = v.blocks.getOrDefault(m, ""); ok = false; for (String q : THIN) ok |= s.contains(q); } if (ok) return true; } return false;
    }
}
