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
    /** Takes away solid blocks no chain of faces joins to the ground, then leaves no branch holds. Call after Joinery.finish. Returns how many went. */
    static int loose(LargeKit I) {
        final int ny = I.ny, nx = I.nx, N = I.v.length; final byte[] v = I.v, tag = I.tag; boolean[] solid = new boolean[256], leaf = new boolean[256]; for (Mat m : Mat.values()) { solid[m.id] = (m.kind == 1 || m.kind == 3) && m != Mat.LAVA && m != Mat.LANTERN && m != Mat.TORCH && m != Mat.SOUL_FIRE; leaf[m.id] = m.block.endsWith("_leaves"); }
        Map<Integer, Integer> odd = new HashMap<>(); for (Map.Entry<Integer, String> e : I.blocks.entrySet()) { int f = faces(e.getValue()); if (f != ALL) odd.put(e.getKey(), f); } BitSet exact = new BitSet(N); for (int k : odd.keySet()) exact.set(k); int[] step = {ny, ny * nx, -ny, -ny * nx, 1, -1}, back = {2, 3, 0, 1, 5, 4}; BitSet held = new BitSet(N); int[] q = new int[1 << 16]; int b = 0, gone = 0;
        java.util.function.IntUnaryOperator face = i -> exact.get(i) ? odd.get(i) : ALL; for (int c = 0; c < I.n2; c++) { int k = c * ny, y = 0; while (y < ny && solid[v[k + y] & 255] && !exact.get(k + y)) y++; held.set(k, k + y); }
        for (int i = 0; i < N; i++) { if (!solid[v[i] & 255] || held.get(i) || tag[i] == Volume.WILD) continue; int f = face.applyAsInt(i); boolean on = false; for (int d = 0; d < 6 && !on; d++) { int e = i + step[d]; if ((f >> d & 1) == 0 || e < 0 || e >= N || d == 4 && i % ny == ny - 1) continue; on = held.get(e) && (face.applyAsInt(e) >> back[d] & 1) == 1; } if (!on) continue; held.set(i); q[b++] = i;
            while (b > 0) { int j = q[--b], g = face.applyAsInt(j); for (int d = 0; d < 6; d++) { int e = j + step[d]; if ((g >> d & 1) == 0 || e < 0 || e >= N || d == 4 && j % ny == ny - 1 || held.get(e) || !solid[v[e] & 255] || tag[e] == Volume.WILD || (face.applyAsInt(e) >> back[d] & 1) == 0) continue; held.set(e); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = e; } } }
        for (int i = 0; i < N; i++) if (solid[v[i] & 255] && !held.get(i) && tag[i] != Volume.WILD) { String s = I.blocks.get(i); if (s != null && faces(s) == 0) continue; boolean wet = i % ny < I.sea && (v[i + 1] == I.fluid.id || i > ny && v[i - ny] == I.fluid.id || i + ny < N && v[i + ny] == I.fluid.id); v[i] = wet ? I.fluid.id : Mat.AIR.id; tag[i] = Volume.BUILT; I.blocks.remove(i); gone++; }
        BitSet green = new BitSet(N); for (int i = 0; i < N; i++) { if (!leaf[v[i] & 255] || green.get(i) || tag[i] == Volume.WILD) continue; boolean on = false; for (int d = 0; d < 6 && !on; d++) { int e = i + step[d]; if (e < 0 || e >= N) continue; int w = v[e]; on = held.get(e) && (w == Mat.LOG.id || w == Mat.LOG_DARK.id || w == Mat.LOG_PALE.id || w == Mat.LOG_CHERRY.id); } if (!on) continue; green.set(i); q[b++] = i;
            while (b > 0) { int j = q[--b]; for (int d = 0; d < 6; d++) { int e = j + step[d]; if (e < 0 || e >= N || d == 4 && j % ny == ny - 1 || !leaf[v[e] & 255] || green.get(e) || tag[e] == Volume.WILD) continue; green.set(e); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = e; } } }
        for (int i = 0; i < N; i++) if (leaf[v[i] & 255] && !green.get(i) && tag[i] != Volume.WILD) { v[i] = 0; I.blocks.remove(i); gone++; }
        // what hung on them
        for (Iterator<Map.Entry<Integer, String>> it = I.blocks.entrySet().iterator(); it.hasNext(); ) { Map.Entry<Integer, String> e = it.next(); int i = e.getKey(); String s = e.getValue(), n = Joinery.id(s); int h = n.equals("lantern") || n.equals("soul_lantern") ? s.contains("hanging=true") ? i + 1 : i - 1 : n.startsWith("potted_") || n.endsWith("candle") || n.endsWith("carpet") ? i - 1 : -1; if (h >= 0 && (v[h] == 0 || leaf[v[h] & 255])) { v[i] = 0; it.remove(); gone++; } } return gone;
    }
    /** Routes are walked from the top of the column they start in: where a limb hangs over a landing, start beside it instead. */
    static void origins(LargeKit I) {
        for (int j = 0; j < I.needs.size(); j++) { Volume.Need n = I.needs.get(j); if (n.sail() || I.at(n.ax(), n.az()) < 5) continue; double[] best = null; double d = 12; for (int a = -11; a <= 11; a++) for (int b = -11; b <= 11; b++) { double x = n.ax() + a, z = n.az() + b, q = Math.hypot(a, b); int y = I.inside(x, z) ? I.at(x, z) : -9; if (q < d && y > 0 && y < 5 && I.blocks.containsKey(Joinery.index(I, x, y - 1, z)) | I.tag[Joinery.index(I, x, y - 1, z)] == Volume.BUILT && Joinery.mat(I, x, y - 1, z) != Mat.LOG.id && Joinery.mat(I, x, y - 1, z) != Mat.LOG_CHERRY.id) { d = q; best = new double[]{x, z}; } } if (best != null) I.needs.set(j, new Volume.Need(false, best[0], best[1], n.bx(), n.by(), n.bz(), n.r(), n.name())); }
    }
}
