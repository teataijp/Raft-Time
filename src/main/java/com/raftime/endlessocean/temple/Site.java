package com.raftime.endlessocean.temple;

import com.raftime.endlessocean.isles.*;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * A place with a trial. key names the trial and its loot table and says what is drawn there; id names the place for the life of the world, whatever is drawn on it:
 * progress, stations and the reward hang on the id, so never read the kind of trial from it.
 */
public record Site(String key, String id, int x, int z, double radius, List<Isle.Place> places) {
    /** Which trial an island holds, or null. */
    @Nullable public static String key(Isle i) { return i.trial() ? i.name() : null; }
    @Nullable static Site of(Isle i) { String k = key(i); List<Isle.Place> p = k == null ? null : i.placesNow(); return p == null ? null : new Site(k, i.id(), i.x, i.z, i.radius(), p); }
    public String title() { StringBuilder b = new StringBuilder(); for (String w : key.split("_")) b.append(b.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)); return b.toString(); }
    @Override public String toString() { return key + " at " + x + " " + z; }
}
