package com.raftime.endlessocean.isles.build;

import java.util.*;

/** Draws a design with many seeds and holds every one against the construction standard: tools/isles/check.sh DesignClass [seeds 32] [first seed 1]. Exit code 1 when a seed fails. */
public final class Audit {
    static Blueprint design(String n) throws ReflectiveOperationException {
        for (String p : new String[]{"", "com.raftime.endlessocean.isles.design2.", "com.raftime.endlessocean.isles.design."}) try { if (p.isEmpty() && !n.contains(".")) continue; return (Blueprint) Class.forName(p + n).getDeclaredConstructor().newInstance(); } catch (ClassNotFoundException e) { /* the next one */ } throw new ClassNotFoundException(n);
    }
    public static void main(String[] a) throws Exception {
        Blueprint d = design(a[0]); int n = a.length > 1 ? Integer.parseInt(a[1]) : 32, bad = 0; long first = a.length > 2 ? Long.parseLong(a[2]) : 1; List<Long> ms = new ArrayList<>(); Map<String, Integer> kinds = new TreeMap<>();
        for (long s = first; s < first + n; s++) {
            long t = System.nanoTime(); Volume v; try { v = d.build(s); Rim.fade(v); Escape.free(v); } catch (RuntimeException e) { bad++; System.out.println("seed " + s + ": FAILS to build"); e.printStackTrace(System.out); continue; } ms.add((System.nanoTime() - t) / 1000000);
            List<String> routes = Check.problems(v, true); List<Support.Finding> f = Check.audit(v); int must = 0, look = 0; for (Support.Finding q : f) { if (q.must()) must++; else look++; kinds.merge((q.must() ? "" : "(look) ") + q.kind(), 1, Integer::sum); } int leaks = Baked.of(v).leaks; boolean ok = routes.isEmpty() && must == 0 && leaks == 0; if (!ok) bad++;
            System.out.println("seed " + s + ": " + (ok ? "ok" : "FAILS") + ", " + ms.get(ms.size() - 1) + " ms, " + v.nx + "x" + v.nz + "x" + v.ny + (routes.isEmpty() ? "" : ", blocked " + routes) + (leaks > 0 ? ", " + leaks + " blocks of dry room touch water" : "") + (look > 0 ? ", " + look + " to look at" : "")); for (Support.Finding q : f) System.out.println("    " + q);
        }
        Collections.sort(ms); System.out.println(a[0] + ": " + (n - bad) + " of " + n + " seeds pass" + (ms.isEmpty() ? "" : "; built in " + ms.get(ms.size() / 2) + " ms (median), " + ms.get(ms.size() - 1) + " ms (longest)") + (kinds.isEmpty() ? "" : "; findings " + kinds)); if (bad > 0) System.exit(1);
    }
}
