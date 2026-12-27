package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.build.Blueprint;

/**
 * What can be drawn on a place. no and key are those of docs/atm10/isles2/register.json; the key is what saves remember, so it never changes.
 * span = blocks from shore to shore, size = width of the grid with its slope under water. type = what the rest of the mod takes the island for (NEW for the new designs).
 * gen 1 = the islands of 2.0, keys "old/...". rare = one of the extreme skylines that share one small budget.
 */
public record Layout(int no, String key, int span, int size, Kind kind, Setting setting, int sites, boolean rare, IsleType type, int gen, Blueprint design) {
    /** Class of size, and with it the places a layout may stand on. sites = flat places looked for when a design names none. */
    public enum Kind { SKERRY(0), SMALL(1), MEDIUM(2), LARGE(2), GRAND(12), TRIAL(0), PORTAL(0), NETHER(1); final int sites; Kind(int s) { sites = s; } }
    /** Mood of a card: the climate it asks for and how far a place may stray from it. Only a guess where the design says for itself. */
    public enum Setting {
        TEMPERATE(0, 0, .4, .7), DESERT(.78, -.6, .15, .2), HIGHLAND(-.2, 0, .3, .6), MANGROVE(.5, .5, .3, .2), ASH(.36, -.4, .3, .3), REEF(.5, .1, .3, .5), CRYSTAL(0, 0, .5, .7), GLACIAL(-.72, 0, .15, .6), NETHER(0, 0, 2, 2), END(0, 0, 2, 2);
        final double temp, humid, warm, wet; Setting(double t, double h, double w, double r) { temp = t; humid = h; warm = w; wet = r; }
        double temp(double t) { return Math.max(temp - warm, Math.min(temp + warm, t)); }
        double humid(double h) { return Math.max(humid - wet, Math.min(humid + wet, h)); }
    }
    /** Whether villagers live there: their number is audited against the drawing. */
    public boolean peopled() { return gen > 1 && Layouts.PEOPLED.contains(no); }
    public Layout withRare() { return new Layout(no, key, span, size, kind, setting, sites, true, type, gen, design); }
    public Layout withSites(int n) { return new Layout(no, key, span, size, kind, setting, n, rare, type, gen, design); }
    /** The number the rest of the mod knows as group (see IsleType). */
    public int group() { return switch (kind) { case SKERRY, SMALL -> 0; case MEDIUM -> 1; case LARGE -> 2; case GRAND -> 3; case TRIAL -> type == IsleType.HEART_OF_THE_TIDE ? 4 : 5; case PORTAL -> 8; case NETHER -> no == 124 ? 7 : 6; }; }
    /** For people: "The Last Mooring". */
    public String title() { StringBuilder b = new StringBuilder(); for (String w : key.substring(key.indexOf('/') + 1).split("_")) if (!w.isEmpty()) b.append(b.isEmpty() ? "" : " ").append(b.isEmpty() || !w.matches("of|the") ? Character.toUpperCase(w.charAt(0)) + w.substring(1) : w); return b.toString(); }
}
