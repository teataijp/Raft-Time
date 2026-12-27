package com.raftime.endlessocean.session;

import java.util.*;
import java.util.function.IntUnaryOperator;

/** Which piece of music belongs to which pirate battle. Drawn on the server, once for each battle a ship gets into, so that everybody aboard hears the same. Plain numbers, no game. */
public final class Songs {
    /** How many there are to draw from: Reel.PIRATES. */
    public static final int COUNT = 4;
    /** Ticks after the end of a battle in which its music is still fading out: whoever is attacked again within them is in the same battle. */
    public static final int FADE = 100;
    private record Song(int nr, long until) {}
    private final Map<UUID, Song> songs = new HashMap<>(); private final IntUnaryOperator chance;
    /** For tests: the next draws bring this one. -1: chance decides. */
    public int next = -1;
    public Songs(IntUnaryOperator chance) { this.chance = chance; }

    /** The song of a ship that is attacked now, in a battle that lasts until then unless it is renewed. */
    public int of(UUID ship, long now, long until) {
        Song s = songs.get(ship); if (s == null || now >= s.until + FADE) { songs.values().removeIf(o -> now >= o.until + FADE); s = new Song(next >= 0 ? next : chance.applyAsInt(COUNT), until); }
        songs.put(ship, new Song(s.nr, Math.max(until, s.until))); return s.nr;
    }
    public void clear() { songs.clear(); next = -1; }
}
