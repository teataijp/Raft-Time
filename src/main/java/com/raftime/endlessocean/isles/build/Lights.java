package com.raftime.endlessocean.isles.build;

import java.util.*;

/** Whether every light is fastened to something that belongs there. Only for the audit: a lamp alone in the air, or on a scrap that is hardly more than the lamp, is a fault. */
public final class Lights {
    private Lights() {}
    /** So many blocks make a thing of its own that can carry a lamp. */ private static final int THING = 40;
    private static final String[] LIGHT = {"glowstone", "lantern", "froglight", "shroomlight", "torch", "end_rod", "candle", "campfire", "jack_o", "redstone_lamp", "copper_bulb"}, LINK = {"chain", "iron_bars", "fence", "_wall", "rod"};
    private static boolean any(String s, String[] of) { for (String q : of) if (s.contains(q)) return true; return false; }
    private static boolean firm(Volume v, int i) { return (Mat.kind(v.v[i] & 255) & 1) == 1; }
    /** Adds a finding for each group of lights that hangs on nothing. */
    public static List<Support.Finding> check(Volume v, List<Support.Finding> out) {
        final int ny = v.ny, N = v.v.length; final int[] D = {1, -1, ny, -ny, ny * v.nx, -ny * v.nx}; final byte[] kind = new byte[256]; for (Mat m : Mat.values()) kind[m.id] = (byte) (any(m.block, LIGHT) ? 1 : 0);
        Map<String, Byte> names = new HashMap<>(); Map<Integer, Byte> exact = new HashMap<>(); for (Map.Entry<Integer, String> e : v.blocks.entrySet()) { byte k = names.computeIfAbsent(e.getValue(), s -> (byte) (any(s, LIGHT) ? 1 : any(s, LINK) ? 2 : 0)); exact.put(e.getKey(), k); }
        java.util.function.IntUnaryOperator at = i -> { Byte k = exact.get(i); return v.v[i] == 0 ? 0 : k != null ? k : kind[v.v[i] & 255]; }; // 1 = a light, 2 = what a light hangs on
        BitSet done = new BitSet(N); for (int i = 0; i < N; i++) {
            if (v.v[i] == 0 || at.applyAsInt(i) != 1 || done.get(i)) continue; ArrayDeque<Integer> q = new ArrayDeque<>(List.of(i)); done.set(i); boolean held = false; int size = 0;
            while (!q.isEmpty()) { int k = q.poll(); size++; for (int d : D) { int e = k + d; if (e < 0 || e >= N || v.v[e] == 0 || Math.abs(d) == 1 && e / ny != k / ny) continue; if (at.applyAsInt(e) > 0) { if (!done.get(e)) { done.set(e); q.add(e); } } else if (!held) held = firm(v, e) ? thing(v, e, D, at) : Mat.of(v.v[e] & 255).block.contains("wart") || exact.getOrDefault(k, (byte) 0) == 0 && v.v[k] == Mat.SHROOMLIGHT.id; } }
            if (!held) out.add(new Support.Finding(true, "light on nothing", (int) Math.floor(v.X[i / ny]), i % ny - v.sea, (int) Math.floor(v.Z[i / ny]), size, v.blocks.getOrDefault(i, Mat.of(v.v[i] & 255).block).replace("minecraft:", "")));
        }
        return out;
    }
    private static boolean thing(Volume v, int from, int[] D, java.util.function.IntUnaryOperator at) { Set<Integer> seen = new HashSet<>(Set.of(from)); ArrayDeque<Integer> w = new ArrayDeque<>(seen); while (!w.isEmpty() && seen.size() < THING) { int u = w.poll(); for (int d : D) { int g = u + d; if (g >= 0 && g < v.v.length && !seen.contains(g) && firm(v, g) && at.applyAsInt(g) != 1) { seen.add(g); w.add(g); } } } return seen.size() >= THING; }
}
