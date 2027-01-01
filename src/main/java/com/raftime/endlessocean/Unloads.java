package com.raftime.endlessocean;

/** What the tests ask about the unloading of chunks, see UnloadMixin. */
public final class Unloads {
    private Unloads() {}
    /** How often something that came back was left for the next tick. */
    public static volatile int waited;
    /** As the game does it, to compare: -Dendlessocean.unloads.circle=true. */
    public static final boolean CIRCLE = Boolean.getBoolean("endlessocean.unloads.circle");
}
