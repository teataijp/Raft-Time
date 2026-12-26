package com.raftime.endlessocean.isles;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/**
 * What a save knows about its layouts, kept as endlessocean/isles/DIMENSION/layouts.txt: the keys it was charted with and the islands that keep an earlier choice.
 *
 * How an old world is recognised: it has no such file (2.0), or its list of keys is not the one of this version (any later update). Then, once, before anything is
 * drawn, every place gets a line "keep" with the layout it had until now when
 *   - its island was ever drawn (its .isle file is there), or a building was promised to it, or
 *   - any chunk was started within its bounds and the belt of sea around it that takes its climate; the headers of the region files tell, whatever state the chunk is in.
 * Every other place is undiscovered and is charted by the new list. New chunks therefore always meet old ones on the same drawing. The start and the End temple are drawn
 * when a world is first opened, so they always stay. If the file cannot be written the world stays as it was for this session.
 */
final class Ledger {
    private Ledger() {}
    private static final int RULE = 1;

    /** regions = folder of the dimension's region files. */
    static void open(Atlas a, Path dir, Path regions, Collection<String> promised) {
        Layouts all = Layouts.game(); List<String> now = all.keys(); Path f = dir.resolve("layouts.txt"); Set<String> known = null; Map<String, String> pins = new TreeMap<>(); boolean read = false;
        if (Files.exists(f)) try { known = new LinkedHashSet<>(); for (String s : Files.readAllLines(f)) { String[] w = s.split(" "); switch (w[0]) { case "knows" -> known.addAll(Arrays.asList(w).subList(1, w.length)); case "keep" -> pins.put(w[1], w[2]); default -> {} } } read = true; }
            catch (IOException | RuntimeException e) { Isles.LOG.error("[Isles] {} is unreadable; the islands of this world stay as they were in 2.0 for now", f, e); a.plan(new Planner(a, all, null, pins)); return; }
        if (read && known.equals(new HashSet<>(now))) { a.plan(new Planner(a, all, now, pins)); return; }
        Planner before = new Planner(a, all, known, pins); a.plan(before); int had = pins.size(); long t = System.nanoTime(); Set<Isle> touched;
        try { touched = touched(a, dir, regions, promised); } catch (IOException e) { Isles.LOG.error("[Isles] could not tell which islands were seen; this world stays as it was for now", e); return; }
        for (Isle i : touched) pins.putIfAbsent(i.id(), i.plan().key());
        try {
            StringBuilder b = new StringBuilder("# which islands this world was charted with; do not edit\nrule " + RULE + "\nknows " + String.join(" ", now) + "\n"); pins.forEach((i, k) -> b.append("keep ").append(i).append(' ').append(k).append('\n'));
            Files.createDirectories(dir); Path p = dir.resolve("layouts.txt.part"); Files.writeString(p, b); Files.move(p, f, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { Isles.LOG.error("[Isles] could not write {}; this world stays as it was for now", f, e); return; }
        a.plan(new Planner(a, all, now, pins)); if (!pins.isEmpty()) Isles.LOG.info("[Isles] {} islands that somebody has seen keep their design ({} new to the list), the rest of the ocean gets the new ones; looked up in {} ms", pins.size(), pins.size() - had, (System.nanoTime() - t) / 1000000);
    }

    /** Places that were drawn, promised something or have a started chunk in their waters. */
    static Set<Isle> touched(Atlas a, Path dir, Path regions, Collection<String> promised) throws IOException {
        Set<Isle> out = new HashSet<>(); Set<String> ids = new HashSet<>(promised); if (Files.isDirectory(dir)) try (Stream<Path> s = Files.list(dir)) { s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".isle")).forEach(n -> ids.add(n.substring(0, n.length() - 5))); }
        for (String id : ids) { Isle i = byId(a, id); if (i != null) out.add(i); }
        Map<Long, BitSet> started = started(regions);
        for (var e : started.entrySet()) {
            int rx = (int) (e.getKey() >> 32), rz = (int) (long) e.getKey(); BitSet b = e.getValue();
            for (Isle i : a.near(rx * 512 + 256, rz * 512 + 256, 1100)) { if (out.contains(i)) continue; int h = belt(a, i), x0 = Math.max(0, (i.x - h >> 4) - rx * 32), x1 = Math.min(31, (i.x + h >> 4) - rx * 32), z0 = Math.max(0, (i.z - h >> 4) - rz * 32), z1 = Math.min(31, (i.z + h >> 4) - rz * 32);
                near: for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) if (b.get(z * 32 + x)) { out.add(i); break near; } }
        }
        // a world in which anybody has been keeps its End temple whether or not it was seen: maps and eyes may already have led there
        if (!started.isEmpty() && a.temple() != null) out.add(a.temple());
        return out;
    }
    /** Writes down that an island carries another layout than the chart would give it. A later line outweighs an earlier one. */
    static synchronized void keep(Path dir, String id, String key) {
        if (dir == null) return; try { Files.createDirectories(dir); Files.writeString(dir.resolve("layouts.txt"), "keep " + id + " " + key + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (IOException e) { Isles.LOG.error("[Isles] could not note that {} is {}", id, key, e); }
    }
    /** Half the width of all a place can ever change: the widest layout on it, its slope and the sea that takes its climate. */
    static int belt(Atlas a, Isle i) { return i.place.size / 2 + Planner.SLACK + Planner.SLOPE / 2 + a.around() + 8; }
    /** The place with a name, or null when the chart has none. */
    static Isle byId(Atlas a, String id) { try { int q = id.lastIndexOf('_'), p = id.lastIndexOf('_', q - 1); int x = Integer.parseInt(id.substring(p + 1, q)), z = Integer.parseInt(id.substring(q + 1)); for (Isle i : a.near(x, z, 1)) if (i.id().equals(id)) return i; } catch (RuntimeException e) { /* some other file */ } return null; }

    /** Chunks that exist in any state, by region: a chunk without a place in the file's first table was never started. */
    static Map<Long, BitSet> started(Path regions) throws IOException {
        Map<Long, BitSet> out = new HashMap<>(); if (!Files.isDirectory(regions)) return out; List<Path> files; try (Stream<Path> s = Files.list(regions)) { files = s.filter(p -> p.getFileName().toString().matches("r\\.-?\\d+\\.-?\\d+\\.mca")).toList(); }
        for (Path p : files) {
            String[] n = p.getFileName().toString().split("\\."); BitSet b = new BitSet(1024); byte[] h; try (InputStream in = Files.newInputStream(p)) { h = in.readNBytes(4096); }
            for (int k = 0; k + 3 < h.length; k += 4) if ((h[k] | h[k + 1] | h[k + 2] | h[k + 3]) != 0) b.set(k / 4); if (!b.isEmpty()) out.put((long) Integer.parseInt(n[1]) << 32 | Integer.parseInt(n[2]) & 0xffffffffL, b);
        }
        return out;
    }
}
