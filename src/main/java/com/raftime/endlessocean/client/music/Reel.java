package com.raftime.endlessocean.client.music;

import java.io.IOException;
import java.util.concurrent.*;

/**
 * Plays recordings end to end without losing or adding a single sample. Knows nothing of the game: it is asked for the next
 * frames and gives them, going back to the start of a loop, or on to the recording that follows it, exactly at the loop's end.
 */
public final class Reel implements AutoCloseable {
    /** A recording being read, stereo. read: frames written to out from frame off on, or -1 at the end. */
    public interface Source extends AutoCloseable { int read(float[] out, int off, int frames) throws IOException; @Override void close(); }
    public interface Library { Source open(String name) throws IOException; }
    /** start and end of its loop in frames; end 0: it is played once. then: the recording that may follow at the loop's end, entered at the same start. The bars from start on sound alike in all of them. */
    public record Track(String name, int start, int end, String then) {}

    public static final int RATE = 44100;
    /** Cut by tools/music.py, which prints these numbers. */
    public static final Track GREAT_EXIT = new Track("great_exit_loop", 4410, 1370087, "great_exit"), LEVIATHAN_FIGHT = new Track("leviathan_fight", 264600, 11893074, null);
    /** One of them is drawn for each battle, see session/Songs. */
    public static final java.util.List<Track> PIRATES = java.util.List.of(new Track("pirate_battle", 441000, 7459862, null), new Track("pirate_battle_2", 88200, 3662378, null), new Track("pirate_battle_3", 882000, 5703600, null), new Track("pirate_battle_4", 396900, 7543361, null));
    /** Both sides of a join are the same music, but went through the encoder on their own; this many frames blend one into the other. */
    static final int BLEND = 882;

    private final Library library; private final Executor helper; private volatile Track track; private Source now, next; private long at, passes; private int blend = BLEND; private boolean leaves, closed; private CompletableFuture<Source> again, after; private final float[] a = new float[BLEND * 2];
    /** Whether the recording that follows is to come at the next end of the loop. Read at that very moment. */
    public volatile boolean onward; private volatile boolean moved, over; private volatile String where = "its beginning";

    public Reel(Library l, Executor helper, Track t) { library = l; this.helper = helper; track = t; }
    /** True from the moment the follower has begun. */
    public boolean moved() { return moved; }
    public boolean over() { return over; }
    /** The recording it is in. */
    public String name() { return track.name; }
    /** For logs: name, seconds into it, and how often the loop has gone round. */
    public String where() { return where; }

    /** Opened ahead of time on another thread, so that nobody waits at the join. */
    private CompletableFuture<Source> ahead(String name, int from) {
        return CompletableFuture.supplyAsync(() -> { try { Source s = library.open(name); float[] b = new float[8192]; for (int left = from; left > 0; ) { int n = s.read(b, 0, Math.min(left, 4096)); if (n < 0) throw new IOException(name + " is shorter than its loop"); left -= n; } return s; } catch (IOException e) { throw new CompletionException(e); } }, helper);
    }
    private void prepare() { if (track.end > 0) { again = ahead(track.name, track.start); if (track.then != null && after == null) after = ahead(track.then, track.start); } }

    /** Fills out with up to this many frames. Fewer only at the end, -1 after it. */
    public synchronized int read(float[] out, int frames) throws IOException {
        if (closed || over) return -1; if (now == null) { now = library.open(track.name); prepare(); }
        int done = 0;
        while (done < frames) {
            if (track.end > 0 && at == track.end) { done += join(out, done, frames - done); continue; }
            int most = frames - done; if (track.end > 0) most = (int) Math.min(most, track.end - at); int n = now.read(out, done, most);
            if (n < 0) { if (track.end > 0) throw new IOException(track.name + " ends inside its loop"); over = true; break; } at += n; done += n;
        }
        where = track.name + " " + String.format(java.util.Locale.ROOT, "%.2f", at / (double) RATE) + " s, pass " + (passes + 1); return done == 0 && over ? -1 : done;
    }

    /** The few frames in which one pass hands over to the next. May be spread over two calls. */
    private int join(float[] out, int off, int room) throws IOException {
        if (next == null) { leaves = onward && after != null; try { next = (leaves ? after : again).join(); } catch (CompletionException e) { throw new IOException(e.getCause()); } blend = 0; }
        int n = Math.min(room, BLEND - blend); full(next, out, off, n); full(now, a, 0, n);
        for (int i = 0; i < n; i++) { float k = (blend + i + .5f) / BLEND; for (int c = 0; c < 2; c++) out[(off + i) * 2 + c] = out[(off + i) * 2 + c] * k + a[i * 2 + c] * (1 - k); }
        if ((blend += n) < BLEND) return n;
        now.close(); now = next; next = null; at = track.start + BLEND;
        if (leaves) { drop(again); after = null; track = new Track(track.then, 0, 0, null); moved = true; passes = 0; } else passes++;
        again = null; prepare(); return n;
    }
    private static void full(Source s, float[] b, int off, int n) throws IOException { while (n > 0) { int k = s.read(b, off, n); if (k < 0) throw new IOException("a recording ends at its join"); off += k; n -= k; } }
    private static void drop(CompletableFuture<Source> f) { if (f != null) f.whenComplete((s, e) -> { if (s != null) s.close(); }); }
    @Override public synchronized void close() { if (closed) return; closed = true; if (now != null) now.close(); if (next != null) next.close(); if (next == null || leaves) drop(again); if (next == null || !leaves) drop(after); }
}
