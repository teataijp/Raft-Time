package com.raftime.film;

import java.util.*;

/** How far the dragon's jaw stands open in this picture, in radians. */
public final class Jaw {
    private Jaw() {}
    public static float open; private static final Set<String> NAMES = new TreeSet<>(); private static int told;
    public static boolean is(String n) { String s = n.toLowerCase(Locale.ROOT); return s.contains("jaw"); }
    static void tell() { if (told++ == 3) System.out.println("[FILM] bones: " + NAMES); }
    public static void heard(String n) { if (told < 3) NAMES.add(n); }
}
