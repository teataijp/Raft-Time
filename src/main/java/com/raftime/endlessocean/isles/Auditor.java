package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.build.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Holds every registered design against the construction standard, for CI (.github/workflows/audit.yml) and tools/isles/coverage.py: one line of a table per design and one per finding.
 * Arguments: shard, shards, seeds, first seed, file, and "old" to time the islands of 2.0 as well. No Minecraft here.
 */
public final class Auditor {
    private Auditor() {}
    private static long at(List<Long> l, double p) { List<Long> s = new ArrayList<>(l); Collections.sort(s); return s.isEmpty() ? 0 : s.get((int) Math.min(s.size() - 1, Math.floor(s.size() * p))); }
    /** ONLY="59-70 113-124" in the environment: just these numbers. */
    private static boolean wanted(int no) { String o = System.getenv("ONLY"); if (o == null || o.isBlank()) return true; for (String p : o.trim().split(" +")) { String[] q = p.split("-"); if (no >= Integer.parseInt(q[0]) && no <= Integer.parseInt(q[q.length - 1])) return true; } return false; }
    public static void main(String[] a) throws Exception {
        int shard = Integer.parseInt(a[0]), of = Integer.parseInt(a[1]), seeds = Integer.parseInt(a[2]); long first = Long.parseLong(a[3]); boolean old = a.length > 5; int k = 0;
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Path.of(a[4])))) {
            for (Layout l : Layouts.game().all()) {
                if (l.no() == 0 || !wanted(l.no()) || l.gen() == 1 && !old || k++ % of != shard) continue; List<Long> draw = new ArrayList<>(), check = new ArrayList<>(); int ok = 0, routes = 0, loose = 0, leaks = 0, bad = 0, wide = 0; Map<String, Integer> kinds = new TreeMap<>(); String size = "";
                for (long s = first; s < first + seeds; s++) try {
                    long t = System.nanoTime(); Volume v = l.design().build(s); if (l.gen() > 1) { Rim.fade(v); Escape.free(v); } long u = System.nanoTime(); List<String> r = Check.problems(v, true); long w = System.nanoTime(); List<Support.Finding> f = Check.audit(v); long x = System.nanoTime(); draw.add((u - t) / 1000000); check.add((x - w) / 1000000);
                    int leak = Baked.of(v).leaks; long must = f.stream().filter(Support.Finding::must).count(); size = v.nx + "x" + v.nz + "x" + v.ny; if (Math.max(v.nx, v.nz) > l.size()) wide++; if (!r.isEmpty()) routes++; if (must > 0) loose++; if (leak > 0) leaks++; if (r.isEmpty() && must == 0 && leak == 0) ok++;
                    for (String q : r) { kinds.merge("route " + q, 1, Integer::sum); out.println("#\t" + l.key() + "\t" + s + "\troute " + q); } long people = v.anchors.stream().filter(q -> q.kind().equals("resident")).count(); if (l.gen() > 1 && l.peopled() != people > 0) { kinds.merge("people", 1, Integer::sum); out.println("#\t" + l.key() + "\t" + s + "\t" + people + " villagers, by Layouts.PEOPLED it should have " + (l.peopled() ? "some" : "none")); } for (Support.Finding q : f) if (!q.must() && (q.kind().equals("no way back out") || q.kind().startsWith("bridge") || q.kind().startsWith("house cut"))) out.println("#\t" + l.key() + "\t" + s + "\t" + q); for (Support.Finding q : f) if (q.must()) { kinds.merge(q.kind(), 1, Integer::sum); out.println("#\t" + l.key() + "\t" + s + "\t" + q); } if (leak > 0) out.println("#\t" + l.key() + "\t" + s + "\t" + leak + " blocks of dry room touch water");
                } catch (RuntimeException | OutOfMemoryError e) { bad++; out.println("#\t" + l.key() + "\t" + s + "\tFAILS to build: " + e); }
                String line = String.join("\t", String.valueOf(l.no()), l.key(), l.kind().name(), size, first + "-" + (first + seeds - 1), String.valueOf(ok), String.valueOf(seeds), String.valueOf(routes), String.valueOf(loose), String.valueOf(leaks), String.valueOf(bad), String.valueOf(wide), at(draw, .5) + "", at(draw, .95) + "", at(draw, 1) + "", at(check, .5) + "", at(check, .95) + "", kinds.toString());
                out.println(line); out.flush(); System.out.println(line);
            }
        }
    }
}
