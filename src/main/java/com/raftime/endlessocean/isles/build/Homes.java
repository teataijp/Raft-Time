package com.raftime.endlessocean.isles.build;

import java.util.*;

/** Whether something was laid through a house after it was finished: a road, a bridge, a root, a ramp. Compares every house with what it was. Only for the audit. */
final class Homes {
    private Homes() {}
    /** So many changed blocks are a stray lamp or a step at the door. */ private static final int STRAY = 5;
    static List<Support.Finding> check(Volume v, List<Support.Finding> out) {
        for (Volume.Home h : v.homes) {
            int cut = 0, filled = 0, first = -1; Map<String, Integer> gone = new TreeMap<>(); boolean dear = false;
            for (int k = 0; k < h.at().length; k++) {
                int i = h.at()[k]; String was = name(h.was()[k], h.block()[k]), now = name(v.v[i], v.blocks.get(i)); if (was.equals(now)) continue; boolean solid = h.was()[k] != 0, full = v.v[i] != 0; if (!solid && !full) continue;
                if (solid) { cut++; gone.merge(was + ">" + now, 1, Integer::sum); dear |= was.endsWith("_bed") || was.endsWith("_door") || was.endsWith("chest"); } else filled++; if (first < 0) first = i;
            }
            if (cut + filled <= STRAY && !dear) continue; int c = first / v.ny;
            out.add(new Support.Finding(false, "house cut into", (int) Math.floor(v.X[c]), first % v.ny - v.sea, (int) Math.floor(v.Z[c]), cut + filled, h.name() + ", " + cut + " replaced, " + filled + " filled in: " + gone.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(4).toList()));
        }
        return out;
    }
    private static String name(byte m, String b) { if (m == 0) return "air"; if (b == null) return Mat.of(m & 255).block; int k = b.indexOf('['); String s = k < 0 ? b : b.substring(0, k); return s.startsWith("minecraft:") ? s.substring(10) : s; }
}
