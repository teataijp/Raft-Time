package com.raftime.endlessocean.isles;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/**
 * What a save knows about its chart, kept as endlessocean/isles/DIMENSION/layouts.txt: the keys it was charted with ("knows"), the islands that keep an earlier choice ("keep id key"),
 * and in a world that 2.0 began the islands of the old chart that stay ("old id") and the places of the new, denser chart that stay empty ("none id").
 *
 * An old world is sorted out once, when this version first opens it: it has no such file (2.0) or one that does not say "grid 2". What somebody may have seen stays:
 *   - an island that was ever drawn (its .isle file is there), was promised a building, is named in another file of ours, or
 *   - has any started chunk within its bounds or the belt of sea around it that takes its climate; the headers of the region files tell, whatever state the chunk is in.
 *     A place a map was handed out for and a ship at sea count as started chunks. The start and the End temple always stay.
 * All other islands of the old chart are gone; nobody has a chunk of them. A place of the new chart is allowed when no started chunk lies within its belt and it leaves the usual
 * water to every island that stays. So new chunks always meet old ones on the same drawing, and nothing is decided again later, however much is explored: the answer is in the file.
 * If the file cannot be written the world stays wholly on the old chart for this session. The file as it was before is kept as layouts-before-2.1.txt.
 *
 * Later updates that only bring new designs go the same way without a new grid: the islands somebody saw keep the design they had.
 */
final class Ledger {
    private Ledger() {}
    /** Which state of the lists in Layouts a world was charted by. 2 = 2.1.0-beta.1 and beta.1.1, 3 = beta.2: from 4 (2.1.0) on dens are more common, 5 = 2.2.0: more designs with villages, and as with every rule none comes to an island known without one. */ static final int RULE = 5;

    /** What the file says. known = null: written by nobody, a world of 2.0 or a new one. */
    private static final class Book {
        int grid = 1, rule = 2; Set<String> known; final Map<String, String> pins = new TreeMap<>(); final Set<String> old = new TreeSet<>(), none = new TreeSet<>();
        void read(Path f) throws IOException { known = new LinkedHashSet<>(); for (String s : Files.readAllLines(f)) { String[] w = s.split(" "); switch (w[0]) { case "grid" -> grid = Integer.parseInt(w[1]); case "rule" -> rule = Integer.parseInt(w[1]); case "knows" -> known.addAll(Arrays.asList(w).subList(1, w.length)); case "keep" -> pins.put(w[1], w[2]); case "old" -> old.add(w[1]); case "none" -> none.add(w[1]); default -> {} } } }
        void write(Path dir, List<String> now) throws IOException {
            StringBuilder b = new StringBuilder("# which islands this world was charted with; do not edit\nrule " + RULE + "\ngrid " + grid + "\nknows " + String.join(" ", now) + "\n"); old.forEach(i -> b.append("old ").append(i).append('\n')); none.forEach(i -> b.append("none ").append(i).append('\n')); pins.forEach((i, k) -> b.append("keep ").append(i).append(' ').append(k).append('\n'));
            Files.createDirectories(dir); Path p = dir.resolve("layouts.txt.part"); Files.writeString(p, b); Files.move(p, dir.resolve("layouts.txt"), StandardCopyOption.REPLACE_EXISTING); Files.writeString(dir.resolve("layouts-copy.txt"), b);
        }
    }

    /** a stands on the chart of 2.0 and leaves on the one this world has. regions = folder of the dimension's region files; named = islands other files of ours name; spots = places handed out or taken, x and z. */
    static void open(Atlas a, Path dir, Path regions, Collection<String> named, Collection<int[]> spots) {
        Layouts all = Layouts.game(); List<String> now = all.keys(); Path f = dir.resolve("layouts.txt"); Book b = new Book(); long t = System.nanoTime(); Sea first = a.grid();
        if (Files.exists(f)) try { b.read(f); } catch (IOException | RuntimeException bad) { b = new Book(); try { b.read(dir.resolve("layouts-copy.txt")); Isles.LOG.warn("[Isles] {} is damaged; its copy is used", f); } catch (IOException | RuntimeException e) { Isles.LOG.error("[Isles] {} is unreadable; the islands of this world stay as they were in 2.0 for now", f, bad); a.plan(new Planner(a, all, null, Map.of())); return; } }
        Map<Long, BitSet> made; try { made = started(regions); for (int[] q : spots) mark(made, q[0] >> 4, q[1] >> 4); } catch (IOException e) { Isles.LOG.error("[Isles] could not tell which islands were seen; this world stays as it was for now", e); a.plan(new Planner(a, all, b.known, b.pins, b.rule)); return; }
        try {
            if (b.grid < 2 && b.known == null && made.isEmpty() && !drawn(dir)) { a.chart(first.dense()); b.grid = 2; b.write(dir, now); } // a new world
            else if (b.grid < 2) { if (Files.exists(f)) Files.copy(f, dir.resolve("layouts-before-2.1.txt"), StandardCopyOption.REPLACE_EXISTING); denser(a, b, dir, made, named, all); b.write(dir, now); Isles.LOG.info("[Isles] this world began on the wider chart of 2.0: {} of its islands stay, {} new places stay empty beside them, the rest of the ocean gets the new chart; sorted out in {} ms", b.old.size(), b.none.size(), (System.nanoTime() - t) / 1000000); }
            else {
                merge(a, b); if (b.rule != RULE || !b.known.equals(new HashSet<>(now))) { a.plan(new Planner(a, all, b.known, b.pins, b.rule)); int had = b.pins.size(); for (Isle i : touched(a, dir, made, named)) b.pins.putIfAbsent(i.id(), i.plan().key()); b.write(dir, now); Isles.LOG.info("[Isles] {} islands that somebody has seen keep their design ({} new to the list), the rest of the ocean gets the new ones", b.pins.size(), b.pins.size() - had); }
            }
        } catch (IOException | RuntimeException e) {
            Isles.LOG.error("[Isles] could not sort out the islands of this world or write {}; it stays as it was for now", f, e); Book was = new Book(); try { if (Files.exists(f)) was.read(f); } catch (IOException | RuntimeException x) { was = new Book(); }
            a.chart(first); if (was.grid > 1) merge(a, was); a.plan(new Planner(a, all, was.known, was.pins, was.rule)); return;
        }
        a.plan(new Planner(a, all, now, b.pins)); a.seen = seen(a, dir, made, named, b.rule != RULE);
    }
    /** Islands somebody knew when this save first met a version with dens: written once, so that none turns up where people have been. */
    private static Set<String> seen(Atlas a, Path dir, Map<Long, BitSet> made, Collection<String> named, boolean older) {
        Path f = dir.resolve("no-dens.txt"); try { if (Files.exists(f)) { Set<String> had = new TreeSet<>(Files.readAllLines(f)); if (older) { for (Isle i : touched(a, dir, made, named)) if (a.book.lairOf(i) == null) had.add(i.id()); Files.write(f, had); } return Set.copyOf(had); } /* the lots change with a rule: no den comes to an island known without one */ List<String> l = new ArrayList<>(); if (!made.isEmpty() || drawn(dir)) for (Isle i : touched(a, dir, made, named)) l.add(i.id()); Files.createDirectories(dir); Files.write(f, l); return Set.copyOf(l); }
        catch (IOException | RuntimeException e) { Isles.LOG.error("[Isles] could not tell which islands were seen; no dens in this world for now", e); return null; }
    }
    /** Whether this save is on the chart of 2.1 already. */
    static boolean sorted(Path dir) { try { Book b = new Book(); b.read(dir.resolve("layouts.txt")); return b.grid > 1; } catch (IOException | RuntimeException e) { return false; } }
    private static boolean drawn(Path dir) throws IOException { if (!Files.isDirectory(dir)) return false; try (Stream<Path> s = Files.list(dir)) { return s.anyMatch(p -> p.toString().endsWith(".isle")); } }
    static void mark(Map<Long, BitSet> made, int cx, int cz) { made.computeIfAbsent((long) (cx >> 5) << 32 | cz >> 5 & 0xffffffffL, k -> new BitSet(1024)).set((cz & 31) * 32 + (cx & 31)); }

    /** The one time: chooses what stays of the old chart and what the new one leaves out. */
    private static void denser(Atlas a, Book b, Path dir, Map<Long, BitSet> made, Collection<String> named, Layouts all) {
        a.plan(new Planner(a, all, b.known, b.pins, b.rule)); Set<Isle> stay = touched(a, dir, made, named); for (String id : b.pins.keySet()) { Isle i = byId(a, id); if (i != null) stay.add(i); } if (a.start() != null) stay.add(a.start()); if (a.temple() != null) stay.add(a.temple());
        for (Isle i : stay) { b.pins.putIfAbsent(i.id(), i.plan().key()); b.old.add(i.id()); } a.chart(a.grid().dense()); a.merge(stay, Set.of()); List<Isle> old = new ArrayList<>(); for (String id : b.old) { Isle i = byId(a, id); if (i != null) old.add(i); }
        // the great ones first, because the small ones make room for them
        for (boolean great : new boolean[]{true, false}) {
            Set<Isle> near = new HashSet<>(); for (Isle k : old) near.addAll(a.near(k.x, k.z, 2600)); for (long r : made.keySet()) near.addAll(a.near((int) (r >> 32) * 512 + 256, (int) r * 512 + 256, 1100));
            for (Isle n : near) if ((n.place.group == 3 || n.place.group == 7) == great && !b.old.contains(n.id()) && (seen(a, n, made) || old.stream().anyMatch(k -> Math.abs(k.x - n.x) < 2600 && Math.abs(k.z - n.z) < 2600 && !a.apart(n, k)))) b.none.add(n.id());
            a.merge(old, b.none);
        }
        b.grid = 2;
    }
    /** Puts the islands of the old chart the file names on the new one. */
    private static void merge(Atlas a, Book b) { if (b.old.isEmpty() && b.none.isEmpty()) { a.chart(a.grid().dense()); return; } List<Isle> old = new ArrayList<>(); for (String id : b.old) { Isle i = byId(a, id); if (i == null) Isles.LOG.warn("[Isles] {} is not on the chart of 2.0", id); else old.add(i); } a.chart(a.grid().dense()); a.merge(old, b.none); }

    /** Places that were drawn, promised something or have a started chunk in their waters. */
    static Set<Isle> touched(Atlas a, Path dir, Map<Long, BitSet> made, Collection<String> named) {
        Set<Isle> out = new HashSet<>(); Set<String> ids = new HashSet<>(named); if (Files.isDirectory(dir)) try (Stream<Path> s = Files.list(dir)) { s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".isle")).forEach(n -> ids.add(n.substring(0, n.length() - 5))); } catch (IOException e) { throw new UncheckedIOException(e); }
        for (String id : ids) { Isle i = byId(a, id); if (i != null) out.add(i); }
        for (long r : made.keySet()) for (Isle i : a.near((int) (r >> 32) * 512 + 256, (int) r * 512 + 256, 1100)) if (!out.contains(i) && seen(a, i, made)) out.add(i);
        // a world in which anybody has been keeps its End temple whether or not it was seen: maps and eyes may already have led there
        if (!made.isEmpty() && a.temple() != null) out.add(a.temple());
        return out;
    }
    /** Whether a chunk was started where this place could change it. */
    static boolean seen(Atlas a, Isle i, Map<Long, BitSet> made) {
        int h = belt(a, i), x0 = i.x - h >> 4, x1 = i.x + h >> 4, z0 = i.z - h >> 4, z1 = i.z + h >> 4;
        for (int rx = x0 >> 5; rx <= x1 >> 5; rx++) for (int rz = z0 >> 5; rz <= z1 >> 5; rz++) { BitSet b = made.get((long) rx << 32 | rz & 0xffffffffL); if (b == null) continue; for (int z = Math.max(z0, rz * 32); z <= Math.min(z1, rz * 32 + 31); z++) for (int x = Math.max(x0, rx * 32); x <= Math.min(x1, rx * 32 + 31); x++) if (b.get((z & 31) * 32 + (x & 31))) return true; }
        return false;
    }
    /** Writes down which layout an island carries: when it is drawn, so that no later version has to work it out, and when it gets another one than the chart gave it. A later line outweighs an earlier one. */
    static synchronized void keep(Path dir, String id, String key) {
        if (dir == null || !Files.exists(dir.resolve("layouts.txt"))) return; try { Files.writeString(dir.resolve("layouts.txt"), "keep " + id + " " + key + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (IOException e) { Isles.LOG.error("[Isles] could not note that {} is {}", id, key, e); }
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
