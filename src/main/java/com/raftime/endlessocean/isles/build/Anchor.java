package com.raftime.endlessocean.isles.build;

/** A place in a design the game needs to know: centred x and z, y above the sea (0 = first block above water). kind is one of the constants. */
public record Anchor(String kind, double x, int y, double z, String arg, double r) {
    public static final String LANDING = "landing", SPAWN = "spawn", CHEST = "chest", SITE = "site", SECRET = "secret", GUARD = "guard", HOOK = "hook", LABEL = "label", MOORING = "mooring";
}
