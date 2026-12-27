package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.build.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.*;

/**
 * Builds drawn islands once and keeps them small: in memory while they are used, on disk for good, so an island never changes under chunks that already exist.
 * Whoever needs an island that nobody has begun builds it on the spot; everyone else waits for that one. Building uses no game code and no lock of the
 * game, so no thread waiting here can be waited for in turn.
 */
final class IsleStore {
    private static final long BUDGET = 96L << 20; private static final int TRIES = 6;
    private static final String NAME = "Endless Ocean islands"; /** Islands drawn before anyone waited for them, and those a chunk had to wait for. */ static final AtomicInteger EARLY = new AtomicInteger(), LATE = new AtomicInteger(), SERVER = new AtomicInteger();
    private static final Semaphore ANY = new Semaphore(2), BIG = new Semaphore(1);
    private static final ExecutorService AHEAD = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, NAME); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY); return t; });
    volatile Path dir; private final LinkedHashMap<Isle, Integer> kept = new LinkedHashMap<>(16, .75f, true); private long weight;

    /** Islands to be drawn before somebody gets there, with the distance that decides who comes first. Each has one job on the thread below, and every job takes what is most urgent then. */
    private static final Map<Isle, Double> WANT = new java.util.concurrent.ConcurrentHashMap<>();
    void ahead(Isle i, double far) {
        if (i.wanted.compareAndSet(false, true)) { WANT.put(i, far); AHEAD.execute(IsleStore::next); } else WANT.computeIfPresent(i, (k, v) -> far);
    }
    private static void next() {
        Isle i = null; double least = Double.MAX_VALUE; for (Map.Entry<Isle, Double> e : WANT.entrySet()) if (e.getValue() < least) { least = e.getValue(); i = e.getKey(); } if (i == null) return; WANT.remove(i);
        try { i.baked(); } catch (Throwable t) { Isles.LOG.error("[Isles] could not prepare {}", i, t); }
    }

    Baked get(Isle i) {
        if (Thread.currentThread().getName().equals("Server thread")) { SERVER.incrementAndGet(); Isles.LOG.debug("[Isles] the server thread waits for {}", i, new Throwable()); }
        FutureTask<Baked> t; synchronized (i) { if (i.baked != null) return i.baked; if (i.task == null) i.task = new FutureTask<>(() -> load(i)); t = i.task; }
        t.run(); Baked b; boolean cut = false; // run() does nothing when another thread has it
        try { for (; ; ) try { b = t.get(); break; } catch (InterruptedException e) { cut = true; } catch (ExecutionException e) { throw new IllegalStateException("island " + i, e.getCause()); } } finally { if (cut) Thread.currentThread().interrupt(); }
        synchronized (i) { if (i.task == t) { i.learn(b); i.baked = b; i.task = null; } } touch(i, b); return b;
    }
    void touch(Isle i, Baked b) {
        List<Isle> out = null; synchronized (kept) { if (kept.put(i, b.weight()) == null) weight += b.weight(); if (weight > BUDGET) for (var it = kept.entrySet().iterator(); weight > BUDGET && kept.size() > 4 && it.hasNext(); ) { var e = it.next(); if (e.getKey() == i) break; weight -= e.getValue(); it.remove(); if (out == null) out = new ArrayList<>(); out.add(e.getKey()); } }
        if (out != null) for (Isle o : out) synchronized (o) { o.baked = null; o.wanted.set(false); }
    }

    private Baked load(Isle i) {
        Path f = dir == null ? null : dir.resolve(i.id() + ".isle");
        if (f != null && Files.exists(f)) try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(f))))) { Baked b = Baked.read(in); b.loose(); return b; } catch (IOException e) { Isles.LOG.warn("[Isles] {} is unreadable ({}), the island is drawn again", f, e.toString()); }
        Baked b = build(i); b.loose();
        if (f != null) try { Files.createDirectories(dir); Path t = Files.createTempFile(dir, i.id(), ".part"); try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(t))))) { b.write(o); } Files.move(t, f, StandardCopyOption.REPLACE_EXISTING); Ledger.keep(dir, i.id(), i.plan().key()); } catch (IOException e) { Isles.LOG.warn("[Isles] could not keep {}: {}", f, e.toString()); }
        return b;
    }
    /** How often an island of 2.1 is drawn again for something that is not held up. */
    private static final int CARE = 4; /** Islands drawn again for that, and time spent looking, in ms. */ static final AtomicInteger UNSOUND = new AtomicInteger(), LOOKING = new AtomicInteger();
    /**
     * What on an island of 2.1 nothing holds up (see build.Support). Designs are audited over many seeds before they are released, so this finds little. Small things are taken away; for the rest
     * the next seed is drawn, as for a blocked route, and the best of a few is kept. The answer hangs on the seed alone, so a world always gets the same island.
     */
    private static int faults(Isle i, Volume v, long seed) {
        long t = System.nanoTime(); List<Support.Finding> f; try { Escape.free(v); f = Support.mend(v); } catch (OutOfMemoryError e) { Isles.LOG.warn("[Isles] no memory to look over {}", i.name()); return 0; } LOOKING.addAndGet((int) ((System.nanoTime() - t) / 1000000)); if (!f.isEmpty()) { UNSOUND.incrementAndGet(); Isles.LOG.info("[Isles] {} seed {}: {} faults, first {}", i.name(), seed, f.size(), f.get(0)); } return f.size();
    }
    /** What keeps a new End layout from being used: blocked routes, and anything the way to the End needs. */
    private static List<String> unfit(Volume v, List<String> bad) { List<String> o = new ArrayList<>(bad); o.addAll(com.raftime.endlessocean.isles.design2.EndCheck.problems(v)); if (Boolean.getBoolean("endlessocean.rejectend")) o.add("refused for a test"); return o; }
    /** The way to the End must always be there: when a new design of the temple cannot be drawn, the one of 2.0 stands in its place, for good. */
    private static Layout spare(Isle i) { return i.plan().kind() == Layout.Kind.PORTAL && i.plan().gen() > 1 ? Layouts.game().get("old/" + i.place.name().toLowerCase(Locale.ROOT)) : null; }
    private Baked fallBack(Isle i, String why) { Layout old = spare(i); Isles.LOG.error("[Isles] {} cannot be drawn as {} ({}); it gets the design of 2.0", i, i.plan().key(), why); i.settle(old); Ledger.keep(dir, i.id(), old.key()); return build(i); }
    private Baked build(Isle i) {
        boolean big = i.size() > 420; Semaphore s = big ? BIG : ANY; s.acquireUninterruptibly();
        try {
            long t = System.nanoTime(); Volume v = null; List<String> bad = List.of(); int drawn = -1, best = -1, least = Integer.MAX_VALUE;
            for (int n = 0; n < (best < 0 ? TRIES : CARE) && least > 0; n++) {
                long seed = i.drawing(n); v = null; v = i.plan().design().build(seed); if (i.plan().gen() == 1) Lamps.mend(v); else Rim.fade(v); drawn = n; bad = Check.problems(v); if (spare(i) != null) bad = unfit(v, bad);
                if (!bad.isEmpty()) { Isles.LOG.info("[Isles] {} seed {} drawn again, blocked: {}", i.name(), seed, bad); continue; }
                int f = i.plan().gen() == 1 ? 0 : faults(i, v, seed); if (f < least) { least = f; best = n; }
            }
            if (best < 0 && spare(i) != null) return fallBack(i, bad.toString()); if (best >= 0) { bad = List.of(); if (best != drawn) { v = null; v = i.plan().design().build(i.drawing(best)); if (i.plan().gen() == 1) Lamps.mend(v); else { Rim.fade(v); Escape.free(v); Support.mend(v); } } }
            if (!bad.isEmpty()) Isles.LOG.warn("[Isles] {} keeps a blocked route after {} tries: {}", i, TRIES, bad);
            Baked b = Baked.of(v); if (b.leaks > 0) Isles.LOG.warn("[Isles] {}: {} blocks of built dry air touch still water and will flood", i, b.leaks); if (Thread.currentThread().getName().startsWith("Endless Ocean")) EARLY.incrementAndGet(); else LATE.incrementAndGet(); Isles.LOG.info("[Isles] drew {} ({}) in {} ms, {} KB", i, v.pal, (System.nanoTime() - t) / 1000000, b.weight() / 1024); if (b.trees != null) Isles.LOG.info("[Isles] {}: {} autumn trees planted, {} left out, {} ms", i, b.trees[0], b.trees[1], b.trees[2]); return b;
        } catch (RuntimeException | OutOfMemoryError e) {
            if (spare(i) != null) return fallBack(i, e.toString()); // a design that fails must not take the world with it: a low green island stands in
            Isles.LOG.error("[Isles] {} could not be drawn", i, e); Volume v = new Volume(120, 60, 1, 24); v.ground(v.field((x, z, c) -> 7 - .22 * Math.sqrt(x * x + z * z))); v.flood(); return Baked.of(v);
        } finally { s.release(); }
    }
}
