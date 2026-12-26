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
        if (again) { check("a restart changes no choice", now.equals(Files.readString(shot)), all.size() + " places"); return; }

        // what beta 5 drew
        List<String> drawn; try (Stream<Path> s = Files.list(dir)) { drawn = s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".isle")).map(n -> n.substring(0, n.length() - 5)).toList(); }
        int other = 0, moved = 0, redrawn = 0, looked = 0; for (String id : drawn) { Isle i = by.get(id); if (i == null) { moved++; continue; } if (!i.plan().key().equals("old/" + i.place.name().toLowerCase(Locale.ROOT))) { other++; continue; }
            if (looked++ < 12) try (DataInputStream in = new DataInputStream(new BufferedInputStream(new java.util.zip.GZIPInputStream(Files.newInputStream(dir.resolve(id + ".isle")))))) { if (in.readInt() != 4) System.out.println("[OLDTEST] " + id + " is not a file of beta 5"); }
            Baked b = i.baked(); if (looked <= 12) { boolean same = false; for (int n = 0; n < 6 && !same; n++) { Baked f = Baked.of(i.plan().design().build(i.drawing(n))); same = f.nx == b.nx && f.ny == b.ny; for (int c = 0; same && c < b.nx * b.nz; c += 7) for (int y = 0; y < b.ny; y++) if (f.code(c, y) != b.code(c, y)) { same = false; break; } } if (!same) redrawn++; } }
        check("islands beta 5 drew are where they were", moved == 0 && !drawn.isEmpty(), moved + " of " + drawn.size() + " have no place"); check("and keep their design", other == 0, other + " have another"); check("the old designs still draw the same island", redrawn == 0, redrawn + " of " + Math.min(12, looked) + " differ from their file");

        // every place with a chunk in its bounds
        Map<Long, BitSet> made = Isles.onDisk(l); int chunks = made.values().stream().mapToInt(BitSet::cardinality).sum(), changed = 0; Map<Isle, Double> part = new HashMap<>();
        for (Isle i : all) { int h = i.place.size / 2, n = 0, m = 0; for (int x = i.x - h >> 4; x <= i.x + h >> 4; x++) for (int z = i.z - h >> 4; z <= i.z + h >> 4; z++) { n++; BitSet b = made.get((long) (x >> 5) << 32 | (z >> 5) & 0xffffffffL); if (b != null && b.get((z & 31) * 32 + (x & 31))) m++; } if (m == 0) continue; if (!i.layout().isEmpty() || !i.type().equals(i.place)) changed++; if (m < n) part.put(i, m / (double) n); }
        check("no island with a chunk in its bounds has changed", changed == 0 && chunks > 0, changed + " changed, " + chunks + " chunks on disk, " + part.size() + " islands begun and not finished");
        // half old, half new: finish it now and hold every block against the one drawing
        List<Isle> half = part.entrySet().stream().filter(q -> q.getValue() > .08 && q.getValue() < .95).sorted(Comparator.comparingDouble(q -> Math.abs(q.getValue() - .5))).limit(3).map(Map.Entry::getKey).toList(); IsleTest.failed = 0;
        for (Isle i : half) { System.out.printf(Locale.ROOT, "[OLDTEST] %s was %.0f%% made by beta 5%n", i, 100 * part.get(i)); IsleTest.whole(l, a, i); } check("old and new chunks of an island meet on one drawing", !half.isEmpty() && IsleTest.failed == 0, half + ", " + IsleTest.failed + " of its checks failed");

        Isle t = a.temple(); check("the End temple is the old one", t.layout().isEmpty() && t.type() == IsleType.END_TEMPLE, t + " " + t.plan().key());
        // the trial beta 5 played
        CompoundTag k = Temples.Book.of(l).save(new CompoundTag(), l.registryAccess()); int won = 0; for (String id : k.getAllKeys()) if (k.getCompound(id).getBoolean("won")) { Isle i = by.get(id); boolean good = i != null && i.trial(); if (good) { i.places(); int r = i.size() / 2 >> 4; for (int x = (i.x >> 4) - r; x <= (i.x >> 4) + r; x++) for (int z = (i.z >> 4) - r; z <= (i.z >> 4) + r; z++) l.getChunk(x, z); Trial q = Temples.open(l, i); good = q != null && q.won(); boolean chest = i.placesNow().stream().filter(p -> p.arg().equals("reward")).allMatch(p -> l.getBlockState(p.pos()).getBlock() instanceof ChestBlock); good &= chest; } if (good) won++; else System.out.println("[OLDTEST] lost: " + id + " " + k.getCompound(id) + " " + i); }
        check("a finished trial is still finished and its chest stands", won > 0 && won == k.getAllKeys().stream().filter(id -> k.getCompound(id).getBoolean("won")).count(), won + " won of " + k.getAllKeys());

        long fresh = all.stream().filter(i -> !kept.containsKey(i.id())).count(), differ = all.stream().filter(i -> !kept.containsKey(i.id()) && i.type() != i.place).count(); check("the rest of the ocean is charted anew", differ > fresh / 10, differ + " of " + fresh + " untouched places carry another island than in beta 5");
        List<Isle> open = all.stream().filter(i -> !kept.containsKey(i.id())).toList(); long trials = open.stream().filter(Isle::trial).count(); System.out.println("[OLDTEST] trials on untouched places " + trials + " of " + open.size());
        Files.writeString(shot, now);
    }
}
