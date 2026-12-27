package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/** What an End layout must keep, whatever it looks like. Names of what is wrong; empty when players can win and leave through it. Run on the finished, turned volume. */
public final class EndCheck {
    private EndCheck() {}
    /** Whole-block boxes a layout declared under a name: x0 y0 z0 x1 y1 z1 as cells and raw levels, both ends included. */
    static List<int[]> boxes(Volume v, String kind) {
        List<int[]> o = new ArrayList<>(); Anchor p = null; for (Anchor a : v.anchors) if (a.kind().equals(Anchor.HOOK) && a.arg().equals(kind)) { if (p == null) { p = a; continue; } int x = cx(v, a.x()), z = cz(v, a.z()), X = cx(v, p.x()), Z = cz(v, p.z()); o.add(new int[]{Math.min(x, X), Math.min(a.y(), p.y()) + v.sea, Math.min(z, Z), Math.max(x, X), Math.max(a.y(), p.y()) + v.sea, Math.max(z, Z)}); p = null; } return o;
    }
    private static int cx(Volume v, double x) { return (int) Math.floor(x + v.nx / 2.); } private static int cz(Volume v, double z) { return (int) Math.floor(z + v.nz / 2.); }
    private static Anchor hook(Volume v, String n) { for (Anchor a : v.anchors) if (a.kind().equals(Anchor.HOOK) && a.arg().equals(n)) return a; return null; }
    private static boolean in(int[] b, int x, int y, int z) { return x >= b[0] && y >= b[1] && z >= b[2] && x <= b[3] && y <= b[4] && z <= b[5]; }
    private static boolean hard(int m) { int k = Mat.kind(m); return k == 1 || k == 3; }

    /** Everywhere somebody gets to who walks, falls, climbs one block at a time and swims in any direction. */
    private static BitSet dive(Volume v, Anchor g, int top) {
        BitSet o = new BitSet(); int[] q = new int[1 << 18], D = {v.ny, -v.ny, v.nx * v.ny, -v.nx * v.ny}, n = new int[10]; int a = 0, b = 0, s = v.cell(g.x(), g.z()) * v.ny + g.y() + v.sea; o.set(s); q[b++] = s;
        while (a < b) { int i = q[a++], y = i % v.ny, c = i / v.ny, x = c % v.nx, z = c / v.nx, k = 0; if (x < 1 || z < 1 || x > v.nx - 2 || z > v.nz - 2 || y < v.sea - 14 || y > top) continue; boolean wet = Mat.kind(v.v[i]) == 2, on = hard(v.v[i - 1]);
            if (room(v, i - 1)) n[k++] = i - 1; if (wet && room(v, i + 1)) n[k++] = i + 1; for (int d : D) { if (room(v, i + d) && (on || wet || Mat.kind(v.v[i - 1]) == 2)) n[k++] = i + d; if ((on || wet) && room(v, i + 1) && hard(v.v[i + d]) && room(v, i + d + 1)) n[k++] = i + d + 1; }
            for (int e = 0; e < k; e++) if (!o.get(n[e])) { o.set(n[e]); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = n[e]; } }
        return o;
    }
    private static boolean room(Volume v, int i) { return !hard(v.v[i]) && !hard(v.v[i + 1]); }

    public static List<String> problems(Volume v) {
        List<String> bad = new ArrayList<>(); for (String n : new String[]{"turn", "frame", "gate", "quay", "ring"}) if (hook(v, n) == null) bad.add("no hook " + n); for (String n : new String[]{"door", "seal", "hall"}) if (boxes(v, n).isEmpty()) bad.add("no box " + n); if (!bad.isEmpty()) return bad;
        Anchor f = hook(v, "frame"); int fx = cx(v, f.x()), fy = f.y() + v.sea, fz = cz(v, f.z()), n = 0;
        for (var e : v.blocks.entrySet()) if (e.getValue().contains("end_portal_frame")) { int c = e.getKey() / v.ny, y = e.getKey() % v.ny, dx = c % v.nx - fx, dz = c / v.nx - fz; String look = dz == -2 ? "south" : dz == 2 ? "north" : dx == -2 ? "east" : dx == 2 ? "west" : "-"; n++; if (y != fy || Math.min(Math.abs(dx), Math.abs(dz)) > 1 || !e.getValue().contains("facing=" + look) || !e.getValue().contains("eye=false")) bad.add("frame at " + dx + " " + (y - fy) + " " + dz); }
        if (n != 12) bad.add(n + " frames"); for (int x = -1; x < 2; x++) for (int z = -1; z < 2; z++) { int c = (fz + z) * v.nx + fx + x; if (!hard(v.get(c, fy - 1))) bad.add("no floor in the frames"); for (int y = 0; y < 4; y++) if (v.get(c, fy + y) != 0) bad.add("the frames are not clear"); }
        List<int[]> doors = boxes(v, "door"), halls = boxes(v, "hall"), seals = boxes(v, "seal"); for (int[] d : doors) for (int x = d[0]; x <= d[3]; x++) for (int z = d[2]; z <= d[5]; z++) for (int y = d[1]; y <= d[4]; y++) if (!hard(v.get(z * v.nx + x, y))) { bad.add("a gap in the door"); x = z = 9999; break; }
        // all the room one can get to from the frames with the door shut: within the declared hall, dry, behind blocks nobody can break
        BitSet seen = new BitSet(); int[] q = new int[1 << 16], D = {1, -1, v.ny, -v.ny, v.nx * v.ny, -v.nx * v.ny}; int a = 0, b = 0, s = (fz * v.nx + fx) * v.ny + fy + 1; q[b++] = s; seen.set(s); boolean out = false, wet = false, thin = false;
        while (a < b && !out) { int i = q[a++], y = i % v.ny, x = i / v.ny % v.nx, z = i / v.ny / v.nx; boolean ok = false; for (int[] h : halls) ok |= in(h, x, y, z); if (!ok) out = true; wet |= Mat.kind(v.v[i]) == 2; for (int d : D) { int j = i + d; if (hard(v.v[j])) { int Y = j % v.ny, X = j / v.ny % v.nx, Z = j / v.ny / v.nx; boolean kept = false; for (int[] h : seals) kept |= in(h, X, Y, Z); thin |= !kept; continue; } if (!seen.get(j)) { seen.set(j); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = j; } } }
        if (out) bad.add("a way out of the shut hall"); if (wet) bad.add("water in the hall"); if (thin) bad.add("walls of the hall outside the seal"); if (b < 300) bad.add("hardly any room at the frames");
        Anchor from = hook(v, "quay"); for (Anchor g : v.anchors) if (g.kind().equals(Anchor.SECRET)) { BitSet w = dive(v, from, v.sea + Math.max(14, g.y() + 22)); int c = v.cell(g.x(), g.z()) * v.ny + g.y() + v.sea; if (!w.get(c) && !w.get(c + 1)) bad.add("the secret cannot be reached"); }
        double r = hook(v, "ring").r(); int low = 0; for (int c = 0; c < v.n2; c++) if (hypot(v.X[c], v.Z[c]) >= r && v.sea - v.floor(c) - 1 < 25) low++; if (low > 0) bad.add("shallows in the fight water"); return bad;
    }
}
