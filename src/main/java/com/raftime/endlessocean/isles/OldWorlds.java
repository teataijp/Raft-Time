package com.raftime.endlessocean.isles;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** Rehearses on paper what Ledger does with a world of 2.0: ships' tracks as region files, nothing drawn. The real thing is test/OldWorldTest. Runs without Minecraft too. */
public final class OldWorlds {
    private OldWorlds() {}
    private static int cx(long c) { return (int) (c >> 32); } private static int cz(long c) { return (int) c; } private static long at(int x, int z) { return (long) x << 32 | z & 0xffffffffL; }
    /** The chart of 2.0 for the same world, every place with the island it had there. */
    public static Atlas before(Atlas a) { Sea s = a.sea; Atlas o = new Atlas(a.seed, s); a.asked().forEach(o::promise); o.plan(new Planner(o, Layouts.game(), null, Map.of())); return o; }
    /** Whether the islands around these chunks (region, then chunk bits) are the same on both charts, and no new island crowds one that stays; empty is right. */
    public static List<String> differences(Atlas old, Atlas a, Map<Long, BitSet> made) {
        List<String> bad = new ArrayList<>(); for (var e : made.entrySet()) e.getValue().stream().forEach(b -> { int x = (cx(e.getKey()) * 32 + (b & 31)) * 16, z = (cz(e.getKey()) * 32 + (b >> 5)) * 16; Set<String> was = around(old, x, z), is = around(a, x, z); if (!was.equals(is) && bad.size() < 20) bad.add("at " + x + " " + z + " was " + was + ", is " + is); });
        Set<String> had = old.near(0, 0, 14000).stream().map(Isle::id).collect(Collectors.toSet()); List<Isle> all = a.near(0, 0, 14000); for (Isle k : all) if (had.contains(k.id())) for (Isle i : a.near(k.x, k.z, 2600)) if (!had.contains(i.id()) && !a.apart(i, k)) bad.add(i.id() + " is too close to " + k.id()); return bad;
    }
    /** New islands nearest to these chunks. */
    public static List<Isle> edge(Atlas old, Atlas a, Map<Long, BitSet> made, int n) {
        List<int[]> at = new ArrayList<>(); for (var e : made.entrySet()) e.getValue().stream().filter(b -> b % 5 == 0).forEach(b -> at.add(new int[]{(cx(e.getKey()) * 32 + (b & 31)) * 16, (cz(e.getKey()) * 32 + (b >> 5)) * 16})); Set<String> had = old.near(0, 0, 25000).stream().map(Isle::id).collect(Collectors.toSet());
        Set<Isle> near = new HashSet<>(); for (long r : made.keySet()) near.addAll(a.near(cx(r) * 512 + 256, cz(r) * 512 + 256, 1600)); Map<Isle, Double> far = new HashMap<>(); for (Isle i : near) if (!had.contains(i.id()) && i.group() < 3) far.put(i, at.stream().mapToDouble(p -> Math.hypot(p[0] - i.x, p[1] - i.z)).min().orElse(1e9)); return far.entrySet().stream().sorted(Map.Entry.comparingByValue()).limit(n).map(Map.Entry::getKey).toList();
    }
    /** Chunks along a few voyages from the middle, eight to each side, and their files. */
    private static Set<Long> sail(Path regions, Random r, int ways, Set<Long> made) throws IOException {
        for (int k = 0; k < ways; k++) { double x = 0, z = 0, a = r.nextDouble() * 6.283; if (k > 0 && r.nextBoolean()) { long c = made.stream().skip(r.nextInt(made.size())).findFirst().orElse(0L); x = cx(c); z = cz(c); } for (int n = 60 + r.nextInt(400); n > 0; n--) { x += Math.cos(a); z += Math.sin(a); a += (r.nextDouble() - .5) * .2; for (int i = -8; i <= 8; i++) for (int j = -8; j <= 8; j++) made.add(at((int) x + i, (int) z + j)); } }
        Map<Long, byte[]> f = new HashMap<>(); for (long c : made) f.computeIfAbsent(at(cx(c) >> 5, cz(c) >> 5), q -> new byte[4096])[((cz(c) & 31) * 32 + (cx(c) & 31)) * 4 + 3] = 1; Files.createDirectories(regions); for (var e : f.entrySet()) Files.write(regions.resolve("r." + cx(e.getKey()) + "." + cz(e.getKey()) + ".mca"), e.getValue()); return made;
    }
    private static String list(Atlas a) { return a.near(0, 0, 14000).stream().map(i -> i.id() + " " + i.plan().key()).sorted().collect(Collectors.joining("\n")); }
    private static Set<String> around(Atlas a, int x, int z) { return a.near(x, z, 1100).stream().filter(i -> { int h = Ledger.belt(a, i); return x + 15 >= i.x - h && x <= i.x + h && z + 15 >= i.z - h && z <= i.z + h; }).map(Isle::id).collect(Collectors.toCollection(TreeSet::new)); }

    /** What goes wrong in this many worlds of a sea; empty is right. counts: kept, left out, islands on the merged chart, on the old one, on the new one. */
    public static List<String> mistakes(Sea sea, int worlds, int[] counts) throws IOException {
        List<String> bad = new ArrayList<>();
        for (int w = 1; w <= worlds; w++) {
            Path dir = Files.createTempDirectory("oldworld"); try {
                Random r = new Random(w); long seed = w * 6700417L; Path isles = dir.resolve("isles"), regions = dir.resolve("region"); Set<Long> made = sail(regions, r, 1 + w % 5, new LinkedHashSet<>()); Atlas old = new Atlas(seed, sea), a = new Atlas(seed, sea); old.plan(new Planner(old, Layouts.game(), null, Map.of()));
                int[] spot = {r.nextInt(9000) - 4500, r.nextInt(9000) - 4500}; Ledger.open(a, isles, regions, Set.of(), List.of(spot)); if (a.grid().k() == 1) { bad.add(w + ": stayed on the old chart"); continue; } made.add(at(spot[0] >> 4, spot[1] >> 4));
                int n = 0; for (long c : made) if (n++ % 7 == 0) { Set<String> x = around(old, cx(c) * 16, cz(c) * 16), y = around(a, cx(c) * 16, cz(c) * 16); if (!x.equals(y)) { bad.add(w + ": at chunk " + cx(c) + " " + cz(c) + " was " + x + ", is " + y); break; } }
                Set<String> before = old.near(0, 0, 14000).stream().map(Isle::id).collect(Collectors.toSet()); List<Isle> all = a.near(0, 0, 14000), kept = all.stream().filter(i -> before.contains(i.id())).toList(); counts[0] += kept.size(); counts[2] += all.size(); counts[3] += before.size(); counts[4] += new Atlas(seed, sea.dense()).near(0, 0, 14000).size();
                for (Isle k : kept) if (k.plan().gen() != 1 || k.type() != k.place) { bad.add(w + ": " + k.id() + " is " + k.plan().key() + " now"); break; }
                close: for (Isle k : kept) for (Isle i : all) if (i != k && !before.contains(i.id()) && !a.apart(i, k)) { bad.add(w + ": " + i.id() + " is too close to " + k.id()); break close; }
                if (a.temple() != null && !a.temple().id().equals(old.temple().id())) bad.add(w + ": the End temple moved"); String first = list(a); Atlas b = new Atlas(seed, sea); Ledger.open(b, isles, regions, Set.of(), List.of()); if (!list(b).equals(first)) bad.add(w + ": the second start differs");
                sail(regions, r, 3, made); Atlas c = new Atlas(seed, sea); Ledger.open(c, isles, regions, Set.of("volcano_1_1"), List.of(new int[]{5000, 5000})); if (!list(c).equals(first)) bad.add(w + ": sailing on changed the chart"); counts[1] += (int) Files.readAllLines(isles.resolve("layouts.txt")).stream().filter(s -> s.startsWith("none ")).count();
                Files.writeString(isles.resolve("layouts.txt"), "grid x"); Atlas d = new Atlas(seed, sea); Ledger.open(d, isles, regions, Set.of(), List.of()); if (!list(d).equals(first)) bad.add(w + ": a damaged file changed the chart");
                if (w == 1) { Path no = dir.resolve("file"); Files.writeString(no, ""); Atlas e = new Atlas(seed, sea); Ledger.open(e, no, regions, Set.of(), List.of()); if (!list(e).equals(list(old))) bad.add("where nothing can be written the world does not stay on the old chart"); Atlas g = new Atlas(seed, sea); Ledger.open(g, dir.resolve("new"), dir.resolve("none"), Set.of(), List.of()); if (!list(g).equals(list(new Atlas(seed, sea.dense())))) bad.add("a new world is not on the new chart"); }
            } finally { try (Stream<Path> s = Files.walk(dir)) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); } }
        }
        return bad;
    }
    public static void main(String[] a) throws IOException { int[] n = new int[5]; List<String> bad = mistakes(Sea.OVERWORLD, Integer.parseInt(a[0]), n); bad.forEach(System.out::println); System.out.println(a[0] + " worlds, " + bad.size() + " mistakes; islands within 14,000 blocks: " + n[3] + " on the old chart, " + n[4] + " on the new one, " + n[2] + " together, of them " + n[0] + " kept, " + n[1] + " new places left out"); }
}
