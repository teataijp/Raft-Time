package com.raftime.endlessocean.test;

import net.minecraft.server.level.*;

import java.lang.management.*;
import java.lang.reflect.Field;
import java.util.*;

/** Watches while new sea is made, and changes nothing: every ten seconds what the server thread and the workers do and how long the queues are, and where the time went as a tree. */
public final class SeaWatch implements AutoCloseable {
    private static final class Node { int n; final Map<String, Node> in = new HashMap<>(); }
    private final ServerLevel l; private final Thread t; private volatile boolean stop; private Node all = new Node(), now = new Node(); private int trees;
    SeaWatch(ServerLevel l) { this.l = l; on = true; turned = ""; t = new Thread(this::run, "sea watch"); t.setDaemon(true); t.start(); }
    public static volatile boolean on, guard = Boolean.getBoolean("endlessocean.seawatch.guard");
    /** Unloads put into the queue since the last look: how many, and of which chunks. Only the server thread writes. */
    private static volatile int puts; private static final Map<Long, int[]> WHO = new java.util.concurrent.ConcurrentHashMap<>(); private static final Map<Long, ChunkHolder> HOLD = new java.util.concurrent.ConcurrentHashMap<>();
    public static void back(ServerLevel l, long p, ChunkHolder h) { puts++; WHO.computeIfAbsent(p, k -> new int[1])[0]++; HOLD.put(p, h); }
    private static String tell(Object o) {
        StringBuilder b = new StringBuilder(o.getClass().getSimpleName()).append('{'); for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) try { f.setAccessible(true); Object v = f.get(o); String s = null;
            if (v == null) s = "null"; else if (v instanceof java.util.concurrent.CompletableFuture<?> q) s = q.isDone() ? "done" : "NOT DONE"; else if (v instanceof java.util.concurrent.atomic.AtomicReferenceArray<?> a) { s = ""; for (int i = 0; i < a.length(); i++) s += a.get(i) == null ? "-" : a.get(i) instanceof java.util.concurrent.CompletableFuture<?> q ? q.isDone() ? "D" : "w" : "?"; } else if (v instanceof Number || v instanceof Boolean || v instanceof net.minecraft.world.level.ChunkPos || v instanceof net.minecraft.world.level.chunk.status.ChunkStatus || v instanceof java.util.concurrent.atomic.AtomicReference || v instanceof ChunkGenerationTask && !(o instanceof ChunkGenerationTask)) s = v.toString(); if (s != null) b.append(f.getName()).append('=').append(s).append(' '); } catch (Throwable x) { /* not this one */ }
        return b.append('}').toString();
    }
    /** The chunk that came back most, everything it says of itself, and the tasks that are still at work. */
    private String back(double s) {
        int n = puts; puts = 0; var top = WHO.entrySet().stream().sorted((x, y) -> y.getValue()[0] - x.getValue()[0]).limit(4).toList(); StringBuilder b = new StringBuilder(String.format(Locale.ROOT, "%.0f unloads queued a second, of %d chunks", n / s, WHO.size())); if (n > 20000) for (var e : top) { ChunkHolder h = HOLD.get(e.getKey()); b.append("\n[XTEST] tree   ").append(e.getValue()[0]).append("x ").append(new net.minecraft.world.level.ChunkPos(e.getKey())).append(' ').append(tell(h)); }
        if (n > 20000 && field(l.getChunkSource().chunkMap, "pendingGenerationTasks") instanceof Collection<?> c) try { int i = 0; for (Object o : c) { if (i++ == 6) break; b.append("\n[XTEST] tree   task ").append(tell(o)); } } catch (RuntimeException x) { /* it changed meanwhile */ } WHO.clear(); HOLD.clear(); return b.toString();
    }
    private int slow; private static volatile String turned = "";
    private static void say(String s) { System.out.println("[XTEST] note " + s); }
    static Object field(Object o, String n) { for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) try { Field f = c.getDeclaredField(n); f.setAccessible(true); return f.get(o); } catch (NoSuchFieldException x) { /* perhaps further up */ } catch (Exception x) { return x; } return null; }
    private static String size(Object o) { try { if (o == null) return "none"; if (o instanceof Collection<?> c) return "" + c.size(); if (o instanceof Map<?, ?> m) return "" + m.size(); return o.getClass().getSimpleName(); } catch (Throwable x) { return "?"; } }
    /** Names of the queues that chunks go through, with their lengths; read from outside the server thread, so only about right. */
    private String queues() {
        ChunkMap m = l.getChunkSource().chunkMap; StringBuilder b = new StringBuilder(); for (String n : List.of("updatingChunkMap", "visibleChunkMap", "pendingUnloads", "toDrop", "unloadQueue", "pendingGenerationTasks", "chunkSaveCooldowns", "mfix$protoChunksToDrop")) b.append(n).append(' ').append(size(field(m, n))).append(", ");
        Object q = field(m, "unloadQueue"); return b.append("unloadQueue is a ").append(q == null ? null : q.getClass().getName()).append(", waiting for the server thread ").append(l.getChunkSource().getPendingTasksCount()).toString();
    }
    private void add(Node root, StackTraceElement[] st) {
        root.n++; Node a = root; int deep = 0; for (int i = st.length - 1; i >= 0 && deep < 34; i--) { String c = st[i].getClassName(); if (c.startsWith("java.lang.Thread") || c.contains("$$Lambda")) continue; a = a.in.computeIfAbsent(c.substring(c.lastIndexOf('.') + 1) + "." + st[i].getMethodName(), k -> new Node()); a.n++; deep++; }
    }
    private static void print(Node a, int of, String in, StringBuilder b) { a.in.entrySet().stream().sorted((x, y) -> y.getValue().n - x.getValue().n).forEach(e -> { Node k = e.getValue(); if (k.n * 100 < of * 3) return; String name = e.getKey(); while (k.in.size() == 1 && k.in.values().iterator().next().n == k.n && name.length() < 150) { var one = k.in.entrySet().iterator().next(); name += " > " + one.getKey(); k = one.getValue(); } b.append("\n[XTEST] tree ").append(in).append(100 * k.n / of).append("% ").append(name); print(k, of, in + "  ", b); }); }
    private void tree(String what, Node a) { StringBuilder b = new StringBuilder(what + ", " + a.n + " samples of the server thread:"); print(a, Math.max(1, a.n), "", b); say(b.toString()); }
    private void run() {
        Thread server = l.getServer().getRunningThread(); var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean(); long t0 = System.nanoTime(), from = t0, gc = gc(), cpu = os.getProcessCpuTime(); int before = made, tick = l.getServer().getTickCount(); Map<String, Integer> work = new TreeMap<>(); List<Thread> others = new ArrayList<>();
        while (!stop) try {
            Thread.sleep(20); var st = server.getStackTrace(); add(now, st); add(all, st);
            if (others.isEmpty() || now.n % 100 == 1) { others.clear(); for (Thread q : Thread.getAllStackTraces().keySet()) if (q.getName().startsWith("Worker-") || q.getName().contains("Ocean") || q.getName().startsWith("IO-")) others.add(q); }
            if (now.n % 5 == 0) for (Thread q : others) { var s = q.getStackTrace(); String at = "idle"; if (s.length > 0 && !s[0].getMethodName().contains("park")) for (var e : s) { String c = e.getClassName(); if (c.startsWith("java.") || c.startsWith("jdk.") || c.startsWith("it.")) continue; at = c.substring(c.lastIndexOf('.') + 1) + "." + e.getMethodName(); break; } else if (s.length > 0) for (var e : s) { String c = e.getClassName(); if (c.startsWith("com.raftime")) { at = "WAITS in " + c.substring(c.lastIndexOf('.') + 1) + "." + e.getMethodName(); break; } } work.merge(q.getName().replaceAll("[-#]?\\d+", "") + " " + at, 1, Integer::sum); }
            long t = System.nanoTime(); if (t - from < 10e9) continue; double s = (t - from) / 1e9; long g = gc(), c = os.getProcessCpuTime(); int ticks = l.getServer().getTickCount(), n = made;
            say(String.format(Locale.ROOT, "watch %.0f s: %.1f new chunks a second, %.1f ticks a second of %.1f ms, processors used %.2f of %d, collecting garbage %d ms, load %.1f; %s", (t - t0) / 1e9, (n - before) / s, (ticks - tick) / s, l.getServer().getAverageTickTimeNanos() / 1e6, (c - cpu) / 1e9 / s, os.getAvailableProcessors(), g - gc, os.getSystemLoadAverage(), queues()));
            say("  others: " + work.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(9).map(e -> e.getValue() + "x " + e.getKey()).toList());
            boolean lame = (n - before) / s < 4; int p = puts; say("  " + back(s)); if (lame && !guard && p > 20000 && ++slow == 4) { guard = true; turned = String.format(Locale.ROOT, ", GUARD ON after %.0f s", (t - t0) / 1e9); say("from here on an unload that puts itself back waits for the next tick"); } if (lame && trees++ < 5) tree("slow ten seconds", now); now = new Node(); work.clear(); from = t; before = n; tick = ticks; gc = g; cpu = c;
        } catch (InterruptedException x) { return; } catch (Throwable x) { say("watch: " + x); }
    }
    static String turned() { return turned; }
    private static long gc() { long n = 0; for (var g : ManagementFactory.getGarbageCollectorMXBeans()) n += g.getCollectionTime(); return n; }
    static volatile int made; @net.neoforged.bus.api.SubscribeEvent public static void load(net.neoforged.neoforge.event.level.ChunkEvent.Load e) { if (e.isNewChunk() && e.getLevel() instanceof ServerLevel) made++; }
    @Override public void close() { stop = true; on = false; try { t.join(2000); } catch (InterruptedException x) { Thread.currentThread().interrupt(); } tree("the whole lane", all); }
}
