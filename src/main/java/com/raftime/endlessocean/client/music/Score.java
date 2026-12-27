package com.raftime.endlessocean.client.music;

import java.util.EnumMap;

/** Decides what is played and how loud, from what happens to the player. Plain numbers in, plain numbers out. */
public final class Score {
    public enum Part { GREAT_EXIT, PIRATE_BATTLE, LEVIATHAN_FIGHT }
    /** What is known this moment. off: blocks beyond the shore of the spawn island, below 0 on it. leap: the guardian bursts out of the sea right now. */
    public record Scene(boolean aboard, double off, boolean pirates, boolean leviathan, boolean leap) {}
    /** So far off the shore boarding still counts as leaving the island; so far out the second part of the Great Exit is queued. */
    public static final double COAST = 100, OPEN = 30, GRACE = 3;
    private static final double[] IN = {3, 1, 1}, OUT = {4, 5, 5};

    public static final class Voice {
        private boolean on, wanted, climax; private double level;
        public boolean on() { return on; }
        public boolean wanted() { return wanted; }
        /** Loudness, 0 to 1, eased at both ends. */
        public float gain() { return (float) (level * level * (3 - 2 * level)); }
        private void stop() { on = wanted = climax = false; level = 0; }
    }
    private final EnumMap<Part, Voice> voices = new EnumMap<>(Part.class); private final EnumMap<Part, Boolean> allowed = new EnumMap<>(Part.class); private double ashore = 99; private boolean was, onward;
    public Score() { for (Part p : Part.values()) { voices.put(p, new Voice()); allowed.put(p, true); } }

    public Voice voice(Part p) { return voices.get(p); }
    public void allow(Part p, boolean on) { allowed.put(p, on); }
    /** Whether the second part of the Great Exit is to follow at the end of the loop. */
    public boolean onward() { return onward; }
    /** The second part has begun: it is played to its end, wherever the ship goes. */
    public void climax() { voices.get(Part.GREAT_EXIT).climax = true; onward = false; }
    /** A recording has come to its end by itself. */
    public void ended(Part p) { voices.get(p).stop(); }
    /** Everything falls silent at once, as when the world is left. */
    public void clear() { voices.values().forEach(Voice::stop); ashore = 99; was = onward = false; }
    public boolean silent() { return voices.values().stream().noneMatch(v -> v.on); }

    /** Lets dt seconds pass. */
    public void step(double dt, Scene s) {
        // a jump, a swing on the rope or a wave that lifts somebody off the planks is not going ashore
        ashore = s.aboard ? 0 : ashore + dt; boolean aboard = ashore < GRACE, boards = aboard && !was; was = aboard;
        boolean exits = allowed.get(Part.GREAT_EXIT), beast = s.leviathan && allowed.get(Part.LEVIATHAN_FIGHT), pirates = s.pirates && !s.leviathan && allowed.get(Part.PIRATE_BATTLE), battle = s.leviathan || s.pirates;
        Voice exit = voice(Part.GREAT_EXIT), b = voice(Part.LEVIATHAN_FIGHT);
        // it begins only for somebody who steps aboard at the island; whoever comes home by ship does not leave again by that
        if (!exit.on && boards && s.off <= COAST && !battle && exits) exit.on = true;
        ease(Part.GREAT_EXIT, dt, aboard && !battle && exits); onward = exit.on && exit.wanted && !exit.climax && s.off > OPEN;
        if (beast && !b.on) { b.on = true; if (s.leap) b.level = 1; } // the first blow of the music falls together with the burst
        if (pirates) voice(Part.PIRATE_BATTLE).on = true;
        ease(Part.LEVIATHAN_FIGHT, dt, beast); ease(Part.PIRATE_BATTLE, dt, pirates);
    }
    private void ease(Part p, double dt, boolean want) {
        Voice v = voice(p); if (!v.on) return; v.wanted = want; int i = p.ordinal(); v.level = Math.max(0, Math.min(1, v.level + (want ? dt / IN[i] : -dt / OUT[i]))); if (!want && v.level <= 0) v.stop();
    }
}
