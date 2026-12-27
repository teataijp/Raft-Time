package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Natural rock that hangs on too little, found by the same measure as the audit. For any volume. */
final class Ledges {
    private Ledges() {}
    static boolean crag(Volume I, int i) { int m = I.v[i] & 255, k = Mat.kind(m); return (k == 1 || k == 3) && I.tag[i] == Volume.AUTO && Mat.of(m).use != 'B' && m != LAVA.id; }
    /** Breaks off natural ledges that hang on too thin a neck, by the same measure as the audit: arm = blocks sideways to rock that stands on the sea floor. Whatever carries a building or stands in the sea is left alone, unless rests is set: then a piece that leans on something built counts as part of it. Gives how many pieces it dealt with. */
    static int shed(Volume I, boolean rests) {
        final byte[] v = I.v, tag = I.tag; final int nx = I.nx, ny = I.ny, n2 = I.n2, sea = I.sea; int done = 0;
        byte[] arm = new byte[v.length]; int[] q = new int[1 << 16], D = {nx * ny, -nx * ny, ny, -ny}; int a = 0, b = 0; for (int c = 0; c < n2; c++) for (int i = c * ny, e = i + ny; i < e && crag(I, i); i++) arm[i] = 1;
        for (int i = 0; i < arm.length; i++) if (arm[i] == 1) for (int d : D) { int j = i + d; if (j >= 0 && j < arm.length && arm[j] == 0 && crag(I, j)) { if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = i; break; } }
        int first = b; while (a < b) { int stop = b; for (; a < stop; a++) for (int d : D) { int i = q[a], j = i + d; if (j < 0 || j >= arm.length || arm[j] != 0 || !crag(I, j)) continue; arm[j] = (byte) Math.min(126, arm[i] + 1); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = j; }
            for (int k = stop, e = b; k < e; k++) for (int d = -1; d < 2; d += 2) for (int j = q[k] + d; j % ny != 0 && j % ny != ny - 1 && arm[j] == 0 && crag(I, j); j += d) { arm[j] = arm[q[k]]; if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = j; } }
        // q now holds the overhangs ring by ring; from every ring outward: what hangs beyond, and by how much
        int[] seen = new int[arm.length], all = {ny, -ny, nx * ny, -nx * ny, 1, -1}, w = new int[2048]; int id = 0, from = 1, ring = 0;
        for (int f = first; f < b; f++) { int k = arm[q[f]], i0 = q[f]; if (k < 2 || k > 16) continue; if (k != ring) { ring = k; from = id + 1; } if (seen[i0] >= from) continue; id++; int e = 0, cut = 0; Set<Integer> cols = new HashSet<>(); boolean keep = false, lean = false; w[e++] = i0; seen[i0] = id; for (int g = 0; g < e && !keep; g++) { int i = w[g]; if (arm[i] == k) { cut++; cols.add(i / ny); } else if (!rests && i % ny <= sea) keep = true; else if ( v[i + 1] != 0 && tag[i + 1] == Volume.BUILT) { if (rests) lean = true; else keep = true; } if (e > 1900) keep = true; for (int d : all) { int j = i + d; if (j < 0 || j >= arm.length || arm[j] < k || seen[j] == id) continue; if (seen[j] >= from) { keep = true; break; } /* the rest of a large one already met */ seen[j] = id; w[e++] = j; } }
            int beyond = e - cut; if (keep || beyond < 60 || cut == 0 || beyond / (double) cut <= 1.5 * (5 + 2.5 * cut / cols.size())) continue; done++; if (rests) for (int g = 0; g < e && !lean; g++) for (int d : all) { int j = w[g] + d; if (j >= 0 && j < v.length && tag[j] == Volume.BUILT && v[j] != 0 && (Mat.kind(v[j]) & 1) == 1) lean = true; } if (lean) { for (int g = 0; g < e; g++) if (arm[w[g]] > k) tag[w[g]] = Volume.BUILT; continue; } for (int g = 0; g < e; g++) if (arm[w[g]] > k) { v[w[g]] = w[g] % ny < sea ? I.fluid.id : 0; I.blocks.remove(w[g]); arm[w[g]] = 0; } }
        return done;
    }
}
