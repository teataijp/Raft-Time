package com.raftime.endlessocean.isles.build;

/** An island design. Must be a pure function of the seed: no Minecraft, no shared state, safe on any thread. */
@FunctionalInterface
public interface Blueprint {
    /** Seeds are 0 .. 999,999, like the ones the pictures were made with. */
    Volume build(long seed);
}
