package com.raftime.endlessocean.test;

import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;

/** Self test only: remembers chunk generation tasks that never finished. */
public final class GenProbe {
    private static final boolean ON = Boolean.getBoolean("endlessocean.selftest");
    private static final Map<Object, Long> OPEN = new ConcurrentHashMap<>();
    private static boolean told;
    private GenProbe() {}
    public static void open(Object t) { if (ON) OPEN.put(t, System.currentTimeMillis()); }
    public static void close(Object t) { if (ON) OPEN.remove(t); }

    public static void dump(Object chunkMap) {
        if (!ON) return;
        System.out.println("[PROBE] unfinished tasks " + OPEN.size());
        int n = 0;
        for (var en : OPEN.entrySet()) { if (n++ > 4) break; Object t = en.getKey(); System.out.println("[PROBE] age " + (System.currentTimeMillis() - en.getValue()) + " ms " + fields(t)); holder(chunkMap, t); }
        if (told) return; told = true;
        try { Field f = net.minecraft.server.MinecraftServer.class.getDeclaredField("fatalException"); f.setAccessible(true); Object v = ((java.util.concurrent.atomic.AtomicReference<?>) f.get(null)).get(); System.out.println("[PROBE] fatal " + v); if (v instanceof net.minecraft.ReportedException r) System.out.println(r.getReport().getFriendlyReport(net.minecraft.ReportType.CRASH)); } catch (ReflectiveOperationException x) { System.out.println("[PROBE] " + x); }
        for (Class<?> c = chunkMap.getClass(); c != Object.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) if (f.getName().equals("queueSorter") || f.getName().equals("pendingGenerationTasks")) try { f.setAccessible(true); Object v = f.get(chunkMap); System.out.println("[PROBE] " + f.getName() + " " + (v instanceof List<?> l ? l.size() : v.getClass().getMethod("getDebugStatus").invoke(v))); } catch (Exception x) { System.out.println("[PROBE] " + x); }
        Thread.getAllStackTraces().forEach((th, st) -> { if (th.getName().contains("Worker") || th.getName().contains("IO-")) { StringBuilder b = new StringBuilder("[PROBE] " + th.getName() + " " + th.getState()); for (int i = 0; i < Math.min(14, st.length); i++) b.append(" < ").append(st[i].getClassName().replaceAll(".*\\.", "")).append('.').append(st[i].getMethodName()).append(':').append(st[i].getLineNumber()); System.out.println(b); } });
    }

    /** During play: anything unfinished for this long means a chunk that never arrives. */
    public static void watch(Object chunkMap) { if (ON && OPEN.values().stream().anyMatch(t -> System.currentTimeMillis() - t > 20000)) { System.out.println("[PROBE] stuck while running"); dump(chunkMap); } }

    private static void holder(Object map, Object task) {
        try {
            Field pf = task.getClass().getDeclaredField("pos"); pf.setAccessible(true);
            Field mf = net.minecraft.server.level.ChunkMap.class.getDeclaredField("updatingChunkMap"); mf.setAccessible(true);
            Object h = ((Map<?, ?>) mf.get(map)).get(((net.minecraft.world.level.ChunkPos) pf.get(task)).toLong());
            StringBuilder b = new StringBuilder("[PROBE] holder");
            for (Class<?> c = h.getClass(); c != Object.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers()) && !f.getName().contains("Listener") && !f.getName().contains("Provider")) { f.setAccessible(true); b.append(' ').append(f.getName()).append('=').append(f.get(h)); }
            System.out.println(b);
        } catch (Exception x) { System.out.println("[PROBE] holder " + x); }
    }

    private static String fields(Object o) {
        StringBuilder b = new StringBuilder(o.getClass().getSimpleName());
        for (Field f : o.getClass().getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers())) try {
            f.setAccessible(true); Object v = f.get(o);
            if (v instanceof List<?> l) { b.append(' ').append(f.getName()).append(" size ").append(l.size()).append(" pending "); int i = 0; for (Object x : l) { if (x instanceof CompletableFuture<?> c && !c.isDone()) b.append(i).append(','); i++; } }
            else if (!f.getName().equals("chunkMap") && !f.getName().equals("cache")) b.append(' ').append(f.getName()).append('=').append(v);
        } catch (Exception x) { b.append(x); }
        return b.toString();
    }
}
