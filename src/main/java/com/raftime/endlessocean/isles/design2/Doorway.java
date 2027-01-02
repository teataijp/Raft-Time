package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;

/**
 * Last look at the houses of a large island: a door nobody can walk to, because a road was banked up against it, a tree of the street below grew before it or the ground falls away there, gets the
 * shortest way that costs least: soil, leaves, kerbs and fences give way, a missing floor is filled up from the ground. Walls, windows, beds and roofs are never touched. Call after Tidy.loose.
 */
final class Doorway {
    private Doorway() {}
    private static final int R = 13, UP = 8;
    private static final String[] SOFT = {"_leaves", "gravel", "dirt", "grass", "cobblestone", "andesite", "_slab", "_fence", "tuff", "farmland", "moss", "hay_block", "barrel", "composter", "podzol", "mud", "carpet", "blackstone", "deepslate"};

    /** Every house people live in must have a door, and one must get to it: what fails turns the audit red. Call last, with the landing in I.needs already. */
    static void homes(LargeKit I, Settlement... all) {
        Anchor land = null; for (Anchor a : I.anchors) if (a.kind().equals(Anchor.LANDING)) { land = a; break; } if (land == null) return;
        BitSet w = walk(I, land.x(), land.z(), 1); for (Settlement s : all) for (House h : s.houses) if (lived(h) && !entered(I, w, h)) { int c = h.c(h.U / 2, h.D / 2); if (Boolean.getBoolean("faults")) System.out.println("nobody gets into " + h.p + " at " + (c < 0 ? "?" : (int) Math.floor(I.X[c]) + " " + h.y0 + " " + (int) Math.floor(I.Z[c]))); I.mustWalk("into " + h.p.name + ", which has no way in", land.x(), land.z(), 0, I.ny * 2, 0, 1); }
    }
    private static boolean lived(House h) { return h.wear == House.Wear.LIVED && !h.doors.isEmpty(); }
    /** Whether somebody from the landing stands in one of its doorways. */
    private static boolean entered(LargeKit I, BitSet w, House h) { for (House.Spot d : h.doors) if (w.get(d.c() * I.ny + I.sea + d.y())) return true; return false; }
    private static final String[] THIN = {"_door", "carpet", "grass", "fern", "tulip", "poppy", "dandelion", "cornflower", "allium", "daisy", "bluet", "orchid", "bush", "snow", "cobweb", "vine", "petals", "roots", "carrots", "wheat", "potatoes", "beetroots"};

    /** Opens what it can; returns how many doors it saw to. from = a place on the way from the landing. */
    static int open(LargeKit I, String floor, Settlement... all) {
        Anchor land = null; for (Anchor a : I.anchors) if (a.kind().equals(Anchor.LANDING)) { land = a; break; } if (land == null) return 0; int done = 0, last = -1, step = -1; Set<Integer> given = new HashSet<>(); Map<Integer, Object[]> was = new HashMap<>();
        for (int pass = 0; pass < 9; pass++) {
            BitSet w = walk(I, land.x(), land.z()); int[] best = null; int cost = 90, at = -1; if (last >= 0) { if (!w.get(last) || !w.get(step)) { for (Map.Entry<Integer, Object[]> e : was.entrySet()) { int i = e.getKey(); I.v[i] = (byte) e.getValue()[0]; I.tag[i] = (byte) e.getValue()[1]; if (e.getValue()[2] == null) I.blocks.remove(i); else I.blocks.put(i, (String) e.getValue()[2]); } done--; w = walk(I, land.x(), land.z()); } last = -1; was.clear(); } // what did not help is put back
            Map<Integer, Integer> shut = new LinkedHashMap<>(); // door -> side to look at, 0 = both
            for (Map.Entry<Integer, String> e : I.blocks.entrySet()) { String t = e.getValue(); if (!t.contains("_door[") || !t.contains("half=lower")) continue; int i = e.getKey(), a = t.contains("facing=north") || t.contains("facing=south") ? I.ny * I.nx : I.ny; boolean fore = beside(w, i + a), aft = beside(w, i - a); if (!fore || !aft) shut.put(i, fore ? -a : aft ? a : 0); }
            // a house without any way in: its doorway may have been built over
            Set<Integer> bare = new HashSet<>(); for (Settlement s : all) for (House h : s.houses) if (lived(h) && !entered(I, w, h)) for (House.Spot d : h.doors) { int i = d.c() * I.ny + I.sea + d.y(); if (!shut.containsKey(i) && !I.blocks.getOrDefault(i, "").contains("_door[")) { shut.put(i, 0); bare.add(i); } }
            for (int i : shut.keySet()) { if (given.contains(i) || upstairs(I, i, shut.keySet(), given)) continue; int[] way = plan(I, w, i, shut.get(i), cost); if (way != null) { best = way; cost = way[0]; at = i; } }
            if (best == null) return done; given.add(at); last = at; step = best[2]; for (int n = 1; n < best.length; n++) for (int y = -9; y < 5; y++) { int i = best[n] + y; if (i >= 0 && i < I.v.length) was.putIfAbsent(i, new Object[]{I.v[i], I.tag[i], I.blocks.get(i)}); } if (bare.contains(at)) for (int y = 0; y < 2; y++) { I.v[at + y] = 0; I.tag[at + y] = Volume.BUILT; I.blocks.remove(at + y); } carve(I, best, floor); done++;
        }
        return done;
    }
    /** The door of an upper floor waits for the one below: whoever gets in there finds the stairs. */
    private static boolean upstairs(LargeKit I, int i, Set<Integer> shut, Set<Integer> given) { int c = i / I.ny; for (int a = -7; a <= 7; a++) for (int b = -7; b <= 7; b++) for (int y = 3; y < 7; y++) { int j = (c + a * I.nx + b) * I.ny + i % I.ny - y; if (shut.contains(j) && !given.contains(j)) return true; } return false; }
    private static boolean beside(BitSet w, int i) { return w.get(i) || w.get(i - 1); }
    /** What Check.walk finds, less the steps at which the head would hit the ceiling. */
    private static BitSet walk(LargeKit I, double x, double z) { return walk(I, x, z, 3); }
    /** fall = how deep one may drop on the way; 1 = every step can be taken back. */
    private static BitSet walk(LargeKit I, double x, double z, int fall) {
        BitSet any = Check.walk(I, x, z, 6), w = new BitSet(); int ny = I.ny, n = 0, m = 0; int[] q = new int[1 << 16], D = {ny, -ny, ny * I.nx, -ny * I.nx}; for (int i = any.nextSetBit(0); i >= 0; i = any.nextSetBit(i + 1)) if (Math.hypot(I.X[i / ny] - x, I.Z[i / ny] - z) <= 6) { w.set(i); if (n == q.length) q = Arrays.copyOf(q, n * 2); q[n++] = i; }
        while (m < n) { int i = q[m++], y = i % ny; for (int d : D) { int c = i - y + d; if (c < 0 || c >= I.v.length) continue; for (int k = 1; k >= -fall; k--) { int g = y + k, j = c + g, hi = Math.max(y, g); if (g < 1 || g >= ny - 3 || w.get(j) || !any.get(j) || block(I, i - y + hi) || block(I, i - y + hi + 1) || block(I, c + hi) || block(I, c + hi + 1)) continue; w.set(j); if (n == q.length) q = Arrays.copyOf(q, n * 2); q[n++] = j; } } }
        return w;
    }
    private static boolean block(LargeKit I, int i) { return hard(I, i) && I.tag[i] != Volume.WILD; }
    private static boolean hard(LargeKit I, int i) { int k = Mat.kind(I.v[i] & 255); return (k == 1 || k == 3) && !I.blocks.getOrDefault(i, "").contains("_door["); }
    /** What it costs to have a block out of the way: nothing for air, -1 for what has to stay. */
    private static int free(LargeKit I, int i) {
        if (I.v[i] == I.fluid.id) return -1; if (!hard(I, i)) { String t = I.blocks.get(i); if (t == null) return 0; t = Joinery.id(t); for (String o : THIN) if (t.contains(o)) return 0; return -1; } if (I.tag[i] == Volume.WILD || I.v[i] == Mat.CHEST.id) return -1; String s = I.blocks.get(i); if (s == null) return I.tag[i] == Volume.AUTO ? 3 : -1; s = Joinery.id(s); boolean soft = false; for (String o : SOFT) soft |= s.contains(o); if (!soft) return -1; if (s.endsWith("_leaves")) return 1; String up = I.blocks.get(i + 1); return up != null && hard(I, i + 1) && !up.contains("_slab") && !up.contains("_leaves") && !s.contains("gravel") && !s.contains("dirt") && !s.contains("grass") ? -1 : 4; // two courses of stone are a wall
    }
    /** Cost first, then the feet of every step from the door outward. */
    private static int[] plan(LargeKit I, BitSet w, int door, int side, int most) {
        int ny = I.ny, nx = I.nx, y0 = door % ny, c0 = door / ny, S = 2 * R + 1, H = 2 * UP + 1; if (c0 % nx < R + 1 || c0 % nx > nx - R - 2 || c0 / nx < R + 1 || c0 / nx > I.nz - R - 2 || y0 < UP + 2 || y0 > ny - UP - 5) return null;
        int[] dist = new int[S * S * H], prev = new int[S * S * H]; Arrays.fill(dist, Integer.MAX_VALUE); PriorityQueue<long[]> q = new PriorityQueue<>(Comparator.comparingLong(a -> a[0])); final String t = I.blocks.get(door); final boolean any = t == null || !t.contains("_door["), ns = !any && (t.contains("facing=north") || t.contains("facing=south")); int start = (R * S + R) * H + UP; dist[start] = 0; prev[start] = -1; q.add(new long[]{0, start});
        while (!q.isEmpty()) {
            long[] o = q.poll(); int k = (int) o[1], ky = k % H, kx = k / H % S, kz = k / H / S; if (o[0] > dist[k]) continue; if (o[0] >= most) return null; int c = (c0 / nx + kz - R) * nx + c0 % nx + kx - R, i = c * ny + y0 + ky - UP;
            if (k != start && w.get(i)) { int n = 0; for (int j = k; j >= 0; j = prev[j]) n++; int[] way = new int[n + 1]; way[0] = (int) o[0]; for (int j = k; j >= 0; j = prev[j]) way[n--] = ((c0 / nx + j / H / S - R) * nx + c0 % nx + j / H % S - R) * ny + y0 + j % H - UP; return way; }
            if (kx == 0 || kz == 0 || kx == S - 1 || kz == S - 1) continue; boolean here = I.blocks.getOrDefault(i, "").contains("_door[");
            for (int d = 0; d < 4; d++) { int e = c + (d == 0 ? 1 : d == 1 ? -1 : d == 2 ? nx : -nx), m = k + (d == 0 ? H : d == 1 ? -H : d == 2 ? H * S : -H * S); if (k == start && !any && (ns != (d > 1) || side != 0 && (e - c) * ny != side)) continue;
                for (int up = here ? 0 : 1; up >= (here ? 0 : -1); up--) { if (ky + up < 1 || ky + up >= H - 1) continue; int j = e * ny + y0 + ky + up - UP, g = 1; if (up != 0 && I.blocks.getOrDefault(j, "").contains("_door[")) continue; int[] room = up > 0 ? new int[]{j, j + 1, i + 2} : up < 0 ? new int[]{j, j + 1, j + 2} : new int[]{j, j + 1}; for (int f : room) { int b = free(I, f); if (b < 0) { g = -1; break; } g += b; } if (g < 0) continue;
                    if (!hard(I, j - 1)) { int deep = 1; while (deep < 9 && !hard(I, j - 1 - deep) && I.v[j - 1 - deep] != I.fluid.id) deep++; if (deep > 7 || I.v[j - 1] == I.fluid.id || I.tag[j - 1] == Volume.WILD || I.blocks.getOrDefault(j - 1, "").contains("door")) continue; g += 1 + deep; }
                    if (dist[k] + g < dist[m + up]) { dist[m + up] = dist[k] + g; prev[m + up] = k; q.add(new long[]{dist[k] + g, m + up}); } } }
        }
        return null;
    }
    private static void carve(LargeKit I, int[] way, String floor) {
        byte id = (byte) Joinery.look("minecraft:" + floor).id; for (int n = 2; n < way.length; n++) { int i = way[n]; boolean door = I.blocks.getOrDefault(i, "").contains("_door["); if (!door) { int top = Math.max(i % I.ny, Math.max(way[n - 1] % I.ny, n + 1 < way.length ? way[n + 1] % I.ny : 0)) - i % I.ny + 2; for (int y = 0; y < top; y++) if (hard(I, i + y) || I.blocks.getOrDefault(i + y, "").contains("cobweb")) { I.v[i + y] = 0; I.tag[i + y] = Volume.BUILT; I.blocks.remove(i + y); } }
            for (int y = 1; y < 9 && !hard(I, i - y); y++) { I.v[i - y] = id; I.tag[i - y] = Volume.BUILT; I.blocks.put(i - y, "minecraft:" + floor); } }
        if (Boolean.getBoolean("faults")) System.out.println("way made to a door, cost " + way[0] + ", " + (way.length - 2) + " steps " + Arrays.stream(way).skip(1).mapToObj(i -> (int) Math.floor(I.X[i / I.ny]) + "," + (i % I.ny - I.sea) + "," + (int) Math.floor(I.Z[i / I.ny])).toList() + ", at " + (int) Math.floor(I.X[way[1] / I.ny]) + " " + (way[1] % I.ny - I.sea) + " " + (int) Math.floor(I.Z[way[1] / I.ny]));
    }
}
