package com.raftime.endlessocean.test;

import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;

/** Self test only: remembers chunk generation tasks that never finished. */
public final class GenProbe {
    private static final boolean ON = Boolean.getBoolean("endlessocean.selftest");
    private static final Set<Object> OPEN = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private GenProbe() {}
    public static void open(Object t) { if (ON) OPEN.add(t); }
    public static void close(Object t) { if (ON) OPEN.remove(t); }

    public static void dump(Object chunkMap) {
        if (!ON) return;
        System.out.println("[PROBE] unfinished tasks " + OPEN.size());
        int n = 0;
        for (Object t : OPEN) { if (n++ > 8) break; System.out.println("[PROBE] " + fields(t)); }
        for (Class<?> c = chunkMap.getClass(); c != Object.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) if (f.getName().equals("queueSorter") || f.getName().equals("pendingGenerationTasks")) try { f.setAccessible(true); Object v = f.get(chunkMap); System.out.println("[PROBE] " + f.getName() + " " + (v instanceof List<?> l ? l.size() : v.getClass().getMethod("getDebugStatus").invoke(v))); } catch (Exception x) { System.out.println("[PROBE] " + x); }
        Thread.getAllStackTraces().forEach((th, st) -> { if (th.getName().contains("Worker") || th.getName().contains("IO-")) { StringBuilder b = new StringBuilder("[PROBE] " + th.getName() + " " + th.getState()); for (int i = 0; i < Math.min(14, st.length); i++) b.append(" < ").append(st[i].getClassName().replaceAll(".*\\.", "")).append('.').append(st[i].getMethodName()).append(':').append(st[i].getLineNumber()); System.out.println(b); } });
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
