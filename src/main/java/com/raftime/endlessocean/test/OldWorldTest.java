package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.Baked;
import com.raftime.endlessocean.temple.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/**
 * Opens a world that 2.0.0-beta.5 made (ci/tests.txt runs that version first: names with ~) and looks whether anything a player has seen changed.
 * On the second start it compares every choice with the first.
 */
public final class OldWorldTest {
    private OldWorldTest() {}
    private static int checks, failed;
    private static void check(String n, boolean ok, Object note) { checks++; if (!ok) failed++; System.out.println("[OLDTEST] " + (ok ? "ok   " : "FAIL ") + n + " - " + note); }

    @SubscribeEvent
    public static void go(ServerStartedEvent e) {
        try { run(e.getServer().overworld()); } catch (Throwable x) { x.printStackTrace(); check("without an exception", false, x); }
        System.out.println("[OLDTEST] DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false);
    }
    private static void run(ServerLevel l) throws Exception {
        Atlas a = Isles.of(l); Path root = l.getServer().getWorldPath(LevelResource.ROOT), dir = root.resolve("endlessocean/isles/overworld"), shot = root.resolve("plans.txt"); Map<String, String> kept = a.kept(); boolean again = Files.exists(shot);
        List<Isle> all = a.near(0, 0, 25000); Map<String, Isle> by = a.near(0, 0, 30000).stream().collect(Collectors.toMap(Isle::id, i -> i)); String now = all.stream().map(i -> i.id() + " " + i.plan().key()).sorted().collect(Collectors.joining("\n"));
        check("the world has its list of layouts", Files.exists(dir.resolve("layouts.txt")) && !kept.isEmpty(), kept.size() + " islands kept");
        if (again) { ServerLevel hell = l.getServer().getLevel(net.minecraft.world.level.Level.NETHER); check("a restart changes no choice", now.equals(Files.readString(shot)), all.size() + " places"); if (hell != null && Isles.of(hell) != null) check("the Nether keeps its list too", !Isles.of(hell).kept().isEmpty(), Isles.of(hell).kept().size()); return; }

        // what beta 5 drew
        List<String> drawn; try (Stream<Path> s = Files.list(dir)) { drawn = s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".isle")).map(n -> n.substring(0, n.length() - 5)).toList(); }
        int other = 0, moved = 0, redrawn = 0, looked = 0; for (String id : drawn) { Isle i = by.get(id); if (i == null) { moved++; continue; } if (!i.plan().key().equals("old/" + i.place.name().toLowerCase(Locale.ROOT))) { other++; continue; }
            if (i.plan().kind() == Layout.Kind.TRIAL) { i.baked(); continue; } /* 2.1 no longer builds the raft of the picture at their moorings; what stands comes from the file */
            if (looked++ < 12) try (DataInputStream in = new DataInputStream(new BufferedInputStream(new java.util.zip.GZIPInputStream(Files.newInputStream(dir.resolve(id + ".isle")))))) { if (in.readInt() != 4) System.out.println("[OLDTEST] " + id + " is not a file of beta 5"); }
            Baked b = i.baked(); if (looked <= 12) { boolean same = false; for (int n = 0; n < 6 && !same; n++) { Baked f = Baked.of(i.plan().design().build(i.drawing(n))); same = f.nx == b.nx && f.ny == b.ny; for (int c = 0; same && c < b.nx * b.nz; c += 7) for (int y = 0; y < b.ny; y++) if (f.code(c, y) != b.code(c, y)) { same = false; break; } } if (!same) { redrawn++; System.out.println("[OLDTEST] not the same drawing: " + i); } } }
        check("islands beta 5 drew are where they were", moved == 0 && !drawn.isEmpty(), moved + " of " + drawn.size() + " have no place"); check("and keep their design", other == 0, other + " have another"); System.out.println("[OLDTEST] old designs that draw another island today than their file holds: " + redrawn + " of " + Math.min(12, looked));

        // two charts meet: around every chunk on disk it has to be the old one, and what is new keeps its distance
        Map<Long, BitSet> made = Isles.onDisk(l); Atlas old = OldWorlds.before(a); List<String> bad = OldWorlds.differences(old, a, made); check("around every made chunk lie the islands of beta 5", bad.isEmpty(), made.values().stream().mapToInt(BitSet::cardinality).sum() + " chunks in " + made.size() + " regions, " + bad);
        List<String> had = old.near(0, 0, 25000).stream().map(Isle::id).toList(); long stay = all.stream().filter(i -> had.contains(i.id())).count(); check("away from them the chart is the denser one", stay < had.size() / 2 && all.size() > had.size() * 1.15, had.size() + " places in beta 5, " + all.size() + " now, " + stay + " of them old"); check("the old list lies beside the new one", Files.readAllLines(dir.resolve("layouts.txt")).contains("grid 2"), "");
        List<Isle> edge = OldWorlds.edge(old, a, made, 3);
        // every place with a chunk in its bounds
        int chunks = Isles.onDisk(l).values().stream().mapToInt(BitSet::cardinality).sum(); Map<Isle, Double> part = part(a, l, all); long changed = part.keySet().stream().filter(i -> !i.layout().isEmpty() || i.type() != i.place).count(); part.values().removeIf(q -> q >= 1);
        check("no island with a chunk in its bounds has changed", changed == 0 && chunks > 0, changed + " changed, " + chunks + " chunks on disk, " + part.size() + " islands begun and not finished");
        // half old, half new: finish it now and hold every block against the one drawing
        List<Isle> half = part.entrySet().stream().filter(q -> q.getValue() > .08 && q.getValue() < .95).sorted(Comparator.comparingDouble(q -> Math.abs(q.getValue() - .5))).limit(3).map(Map.Entry::getKey).toList(); IsleTest.failed = 0;
        for (Isle i : half) { System.out.printf(Locale.ROOT, "[OLDTEST] %s was %.0f%% made by beta 5%n", i, 100 * part.get(i)); IsleTest.whole(l, a, i); } if (half.isEmpty()) System.out.println("[OLDTEST] no island was left half made"); else check("old and new chunks of an island meet on one drawing", IsleTest.failed == 0, half + ", " + IsleTest.failed + " of its checks failed");

        IsleTest.failed = 0; for (Isle i : edge) IsleTest.whole(l, a, i); check("new islands next to old water stand whole", !edge.isEmpty() && IsleTest.failed == 0, edge + ", " + IsleTest.failed + " of its checks failed");
        Isle t = a.temple(); check("the End temple is the old one", t.layout().isEmpty() && t.type() == IsleType.END_TEMPLE, t + " " + t.plan().key());
        // the trial beta 5 played
        CompoundTag k = Temples.Book.of(l).save(new CompoundTag(), l.registryAccess()); int won = 0; for (String id : k.getAllKeys()) if (k.getCompound(id).getBoolean("won")) { Isle i = by.get(id); boolean good = i != null && i.trial(); if (good) { i.places(); int r = i.size() / 2 >> 4; for (int x = (i.x >> 4) - r; x <= (i.x >> 4) + r; x++) for (int z = (i.z >> 4) - r; z <= (i.z >> 4) + r; z++) l.getChunk(x, z); Trial q = Temples.open(l, i); good = q != null && q.won(); boolean chest = i.placesNow().stream().filter(p -> p.arg().equals("reward")).allMatch(p -> l.getBlockState(p.pos()).getBlock() instanceof ChestBlock); good &= chest; } if (good) won++; else System.out.println("[OLDTEST] lost: " + id + " " + k.getCompound(id) + " " + i); }
        if (k.getAllKeys().isEmpty()) System.out.println("[OLDTEST] no trial was played in this world"); else check("a finished trial is still finished and its chest stands", won > 0 && won == k.getAllKeys().stream().filter(id -> k.getCompound(id).getBoolean("won")).count(), won + " won of " + k.getAllKeys());

        long fresh = all.stream().filter(i -> !kept.containsKey(i.id())).count(), differ = all.stream().filter(i -> !kept.containsKey(i.id()) && i.type() != i.place).count(); check("the rest of the ocean is charted anew", differ > fresh / 10, differ + " of " + fresh + " untouched places carry another island than in beta 5");
        List<Isle> open = all.stream().filter(i -> !kept.containsKey(i.id())).toList(); long trials = open.stream().filter(Isle::trial).count(); System.out.println("[OLDTEST] trials on untouched places " + trials + " of " + open.size());
        Files.writeString(shot, now);
        ServerLevel hell = l.getServer().getLevel(net.minecraft.world.level.Level.NETHER); if (hell != null && Isles.of(hell) != null) nether(hell, root.resolve("endlessocean/isles/nether"));
    }
    /** The lava ocean: what beta 5 drew or began keeps its design, and what it left half made is finished on the same drawing. */
    private static void nether(ServerLevel l, Path dir) throws Exception {
        Atlas a = Isles.of(l); List<Isle> all = a.near(0, 0, 8000); Set<String> drawn = new HashSet<>(); if (Files.isDirectory(dir)) try (Stream<Path> s = Files.list(dir)) { s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".isle")).forEach(n -> drawn.add(n.substring(0, n.length() - 5))); }
        Map<Long, BitSet> made = Isles.onDisk(l); List<String> bad = OldWorlds.differences(OldWorlds.before(a), a, made); check("around every made chunk of the Nether lie the islands of beta 5", bad.isEmpty(), made.values().stream().mapToInt(BitSet::cardinality).sum() + " chunks, " + bad);
        Map<String, Isle> by = all.stream().collect(Collectors.toMap(Isle::id, i -> i)); long lost = drawn.stream().filter(n -> !by.containsKey(n)).count(), other = drawn.stream().filter(by::containsKey).filter(n -> !by.get(n).layout().isEmpty()).count();
        check("Nether islands beta 5 drew keep place and design", !drawn.isEmpty() && lost + other == 0, drawn.size() + " drawn, " + lost + " without a place, " + other + " with another design, " + a.kept().size() + " kept"); Map<Long, BitSet> before = Isles.onDisk(l); Map<Isle, Double> part = part(a, l, all); long changed = part.keySet().stream().filter(i -> !i.layout().isEmpty()).count(); check("no Nether island with a chunk in its bounds has changed", changed == 0 && !part.isEmpty(), changed + " of " + part.size());
        int seen = 0; for (Isle i : part.entrySet().stream().filter(q -> q.getValue() < .97).sorted(Comparator.comparingDouble(q -> -q.getValue())).limit(3).map(Map.Entry::getKey).toList()) { Baked b = i.baked(); int x0 = i.x - b.nx / 2, z0 = i.z - b.nz / 2, y0 = a.sea.level() - b.sea, rock = 0, holes = 0, fresh = 0; String where = ""; net.minecraft.core.BlockPos.MutableBlockPos p = new net.minecraft.core.BlockPos.MutableBlockPos();
            // a fortress or an arena cuts its rooms into the rock: their boxes do not count
            List<net.minecraft.world.level.levelgen.structure.BoundingBox> built = new ArrayList<>(); int r = b.nx / 32 + 7; for (int cx = (i.x >> 4) - r; cx <= (i.x >> 4) + r; cx++) for (int cz = (i.z >> 4) - r; cz <= (i.z >> 4) + r; cz++) for (var st : l.getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getAllStarts().values()) if (st.isValid()) for (var q : st.getPieces()) built.add(q.getBoundingBox().inflatedBy(2));
            for (int c = 0; c < b.nx * b.nz; c++) { if (b.ring(c)) continue; int x = x0 + c % b.nx, z = z0 + c / b.nx; var ch = l.getChunk(x >> 4, z >> 4); for (int y = Math.max(1, 6 - y0); y < b.ny && y + y0 < 120; y++) { if (b.code(c, y) != Baked.GUARDED) continue; rock++; if (ch.getBlockState(p.set(x, y0 + y, z)).isAir()) { if (built.stream().anyMatch(q -> q.isInside(p))) continue; holes++; BitSet g = before.get((long) (x >> 9) << 32 | (z >> 9) & 0xffffffffL); if (g == null || !g.get((z >> 4 & 31) * 32 + (x >> 4 & 31))) fresh++; if (holes % 2000 == 1) where += p.toShortString() + "; "; } } }
            seen++; check("old and new chunks meet on " + i.name(), rock > 1000 && holes < rock * .02, String.format(Locale.ROOT, "%.0f%% made by beta 5, %d holes in %d blocks of rock, %d of them in new chunks, for example %s", 100 * part.get(i), holes, rock, fresh, where)); }
        if (seen == 0) System.out.println("[OLDTEST] no Nether island was left half made"); System.out.println("[OLDTEST] untouched Nether islands with a new design: " + all.stream().filter(i -> !i.layout().isEmpty()).count() + " of " + all.size());
    }
    /** Islands with a chunk on disk inside the bounds of their place, and how much of them is there. */
    private static Map<Isle, Double> part(Atlas a, ServerLevel l, List<Isle> all) throws IOException {
        Map<Long, BitSet> made = Isles.onDisk(l); Map<Isle, Double> out = new HashMap<>();
        for (Isle i : all) { int h = i.place.size / 2, n = 0, m = 0; for (int x = i.x - h >> 4; x <= i.x + h >> 4; x++) for (int z = i.z - h >> 4; z <= i.z + h >> 4; z++) { n++; BitSet b = made.get((long) (x >> 5) << 32 | (z >> 5) & 0xffffffffL); if (b != null && b.get((z & 31) * 32 + (x & 31))) m++; } if (m > 0) out.put(i, m / (double) n); }
        return out;
    }
}
