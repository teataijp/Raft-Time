package com.raftime.endlessocean.test;

import com.raftime.endlessocean.client.music.*;
import com.raftime.endlessocean.client.music.Score.*;
import com.raftime.endlessocean.session.Songs;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ForkJoinPool;

/** Checks of the music that need no game: ./gradlew musicTest. The state machine on made-up voyages, and the joins sample by sample against the files. With a second argument the whole voyage is written there as raw 32-bit stereo. */
public final class MusicTest {
    private MusicTest() {}
    private static int checks, failed;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }

    public static void main(String[] a) throws Exception {
        score(); songs(); if (a.length > 0) { Reel.Library l = n -> new Vorbis(new BufferedInputStream(Files.newInputStream(Path.of(a[0], n + ".ogg")))); joins(l); if (a.length > 1) voyage(l, Path.of(a[1])); }
        System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); if (failed > 0) System.exit(1);
    }

    // ---------------------------------------------------------------- the state machine

    private static final double DT = .05;
    private static Score run(Score s, double seconds, boolean aboard, double off, boolean pirates, boolean beast) { for (double t = 0; t < seconds - 1e-9; t += DT) s.step(DT, new Scene(aboard, off, pirates, beast, false)); return s; }
    private static float g(Score s, Part p) { return s.voice(p).gain(); }
    private static final Part X = Part.GREAT_EXIT, P = Part.PIRATE_BATTLE, L = Part.LEVIATHAN_FIGHT;
    public static void score() {
        Score s = run(new Score(), 20, false, -40, false, false); check("silence ashore", s.silent(), "");
        run(s, 1, true, -5, false, false); float one = g(s, X); run(s, 2.1, true, -5, false, false); check("it fades in over three seconds aboard", s.voice(X).on() && one > .1 && one < .5 && g(s, X) > .999, one + ", " + g(s, X));
        run(s, 2.5, false, 5, false, false); check("a jump of two and a half seconds changes nothing", g(s, X) > .999 && s.voice(X).wanted(), "" + g(s, X)); run(s, 60, true, 29, false, false); check("it stays in the loop near the island", !s.onward(), "");
        run(s, 1, true, 31, false, false); check("thirty blocks out the climax is queued", s.onward(), ""); run(s, 1, true, 25, false, false); check("turning back in time cancels it", !s.onward() && g(s, X) > .999, "");
        run(s, 5, false, 25, false, false); float half = g(s, X); check("ashore for five seconds: half gone", half > .3 && half < .7 && s.voice(X).on(), "" + half); run(s, 3.1, true, 25, false, false); check("back aboard before it has faded: up again, never restarted", g(s, X) > .999, "");
        run(s, 1, true, 130, false, false); s.climax(); run(s, 30, true, 40, false, false); check("after the hand-over the way back changes nothing", !s.onward() && g(s, X) > .999, ""); s.ended(X); run(s, 60, true, 400, false, false); check("after the end there is silence", s.silent(), "");
        run(s, 60, true, 20, false, false); check("coming home by ship does not begin it", s.silent(), ""); run(s, 10, false, 5, false, false); run(s, 1, true, 5, false, false); check("a later departure does", s.voice(X).on(), "");
        run(s, 7.2, false, 5, false, false); check("ashore for more than seven seconds: over", s.silent(), ""); run(s, 1, true, 5, false, false); check("then it begins anew", s.voice(X).on() && !s.voice(X).wanted() == false, "");
        run(s, 4, true, 5, true, false); check("pirates: theirs in, Great Exit out", g(s, P) > .999 && g(s, X) < .01, g(s, P) + " " + g(s, X)); run(s, 1, true, 5, true, true); run(s, 4, true, 5, true, true); check("the Leviathan goes before pirates", g(s, L) > .999 && g(s, P) < .01, g(s, L) + " " + g(s, P));
        run(s, 2, true, 5, false, false); float out = g(s, L); check("it fades over five seconds", out > .5 && out < .8, "" + out); run(s, 1, true, 5, false, true); check("and comes back when the fight does", g(s, L) > out, ""); run(s, 5.1, true, 5, false, false); check("then all is still", s.silent(), "");
        Score q = new Score(); q.step(DT, new Scene(true, 900, false, true, true)); check("the leap begins at full strength", g(q, L) > .999, "" + g(q, L)); q = run(new Score(), 30, true, 101, false, false); check("boarding far out plays nothing", q.silent(), "");
        q = new Score(); q.allow(X, false); q.allow(P, false); run(q, 5, true, 0, false, false); run(q, 5, true, 0, true, false); check("what is switched off stays silent", q.silent(), "");
    }

    private static void songs() {
        check("as many songs as are drawn from", Songs.COUNT == Reel.PIRATES.size() && Reel.PIRATES.stream().map(Reel.Track::name).distinct().count() == 4, Reel.PIRATES.size() + "");
        Random chance = new Random(5); Songs s = new Songs(chance::nextInt); UUID a = new UUID(1, 1), b = new UUID(2, 2); int[] n = new int[4]; long now = 0; boolean same = true;
        for (int i = 0; i < 4000; i++) { int k = s.of(a, now, now + 100); n[k]++; for (int q = 0; q < 5; q++) same &= s.of(a, now += 90, now + 100) == k; now += 199; same &= s.of(a, now, now + 100) == k; now += 200; }
        check("all four come up, equally often", Arrays.stream(n).allMatch(k -> k > 900 && k < 1100), Arrays.toString(n) + " of 4000 battles"); check("a battle keeps its song, also when it drops out for less than the fade", same, "");
        int differ = 0; for (int i = 0; i < 400; i++) { now += 1000; if (s.of(a, now, now + 100) != s.of(b, now, now + 100)) differ++; } check("two ships draw for themselves", differ > 250 && differ < 350, differ + " of 400 differ");
    }

    // ---------------------------------------------------------------- the joins

    private static float[] whole(Reel.Library l, String n) throws IOException { float[] b = new float[1 << 24]; int k = 0; try (Reel.Source s = l.open(n)) { for (int r; (r = s.read(b, k, 4096)) >= 0; k += r) if ((k + 8192) * 2 > b.length) b = Arrays.copyOf(b, b.length * 2); } return Arrays.copyOf(b, k * 2); }
    /** Greatest difference and greatest step from one frame to the next. */
    private static double apart(float[] a, int i, float[] b, int j, int n) { double m = 0; for (int k = 0; k < n * 2; k++) m = Math.max(m, Math.abs(a[i * 2 + k] - b[j * 2 + k])); return m; }
    private static double step(float[] a, int i, int n) { double m = 0; for (int k = 0; k < n; k++) for (int c = 0; c < 2; c++) m = Math.max(m, Math.abs(a[(i + k) * 2 + c] - a[(i + k - 1) * 2 + c])); return m; }
    /** Plays frames and compares them with the files: the same everywhere but in the blends, which must fit in unheard. */
    private static void joins(Reel.Library l) throws Exception {
        List<Reel.Track> all = new ArrayList<>(Reel.PIRATES); all.add(0, Reel.GREAT_EXIT); all.add(Reel.LEVIATHAN_FIGHT); for (Reel.Track t : all) {
            float[] f = whole(l, t.name()); int len = t.end() - t.start(), B = 882; double energy = 0; for (float v : f) energy += v * v; int[] at = {1000, f.length / 6, f.length / 3}; StringBuilder probe = new StringBuilder(); for (int i : at) probe.append(String.format(Locale.ROOT, " %.6f", f[i * 2]));
            System.out.println("[XTEST] note " + t.name() + ": " + f.length / 2 + " frames, level " + Math.sqrt(energy / f.length) + ", at " + Arrays.toString(at) + probe);
            // the bars after the start and those after the end are the same music: only the encoder makes a difference
            double diff = 0, loud = 0; int more = Math.min(2100, f.length / 2 - t.end()); for (int i = 0; i < more * 2; i++) { double x = f[t.start() * 2 + i], y = f[t.end() * 2 + i]; diff += (x - y) * (x - y); loud += x * x; } double db = 10 * Math.log10(diff / loud); check(t.name() + " comes round at the right place", more > B && db < -12, String.format(Locale.ROOT, "%.1f dB", db));
            try (Reel r = new Reel(l, ForkJoinPool.commonPool(), t)) {
                int n = t.end() + len + len / 3; float[] o = new float[n * 2]; int k = 0, call = 0; float[] b = new float[22050]; while (k < n) { int m = r.read(b, Math.min(n - k, 11025 - call++ % 7 * 311)); System.arraycopy(b, 0, o, k * 2, m * 2); k += m; }
                double first = apart(o, 0, f, 0, t.end()), second = apart(o, t.end() + B, f, t.start() + B, len - B), third = apart(o, t.end() + len + B, f, t.start() + B, len / 3 - B), jump = Math.max(step(o, t.end() - 2, B + 4), step(o, t.end() + len - 2, B + 4)), usual = step(f, t.end() - 22050, 22050);
                check(t.name() + " loops sample by sample", first == 0 && second == 0 && third == 0, first + " " + second + " " + third); check(t.name() + " has no click at its joins", jump <= usual * 1.05, jump + " of usually " + usual);
            }
        }
        float[] f = whole(l, "great_exit_loop"), g = whole(l, "great_exit"); int S = 4410, E = 1370087, len = E - S, B = 882;
        try (Reel r = new Reel(l, ForkJoinPool.commonPool(), Reel.GREAT_EXIT)) {
            float[] o = new float[(E + 2 * len + g.length / 2) * 2], b = new float[22050]; int k = 0; for (int m; (m = r.read(b, 11025)) >= 0; k += m) { System.arraycopy(b, 0, o, k * 2, m * 2); if (k > E + len + 1000000) r.onward = true; }
            int J = E + 2 * len; check("three passes, then the climax from its first beat to its end", r.moved() && r.over() && k == J + g.length / 2 - S, k + " frames, expected " + (J + g.length / 2 - S));
            check("the hand-over is sample-exact", apart(o, J - 44100, f, E - 44100, 44100) == 0 && apart(o, J + B, g, S + B, g.length / 2 - S - B) == 0, ""); double jump = step(o, J - 2, B + 4), usual = step(o, J - 22050, 22050); check("and has no click", jump <= usual * 1.05, jump + " of usually " + usual);
        }
        try (Reel r = new Reel(l, ForkJoinPool.commonPool(), Reel.GREAT_EXIT)) { float[] b = new float[22050]; r.onward = true; int k = 0; while (k < E - 20000) k += r.read(b, 11025); r.onward = false; while (k < E + 20000) k += r.read(b, 11025); check("a cancelled hand-over stays in the loop", !r.moved(), r.where()); }
    }

    /** The way the game puts it together: aboard, a short stay ashore, out to sea, the climax; another day pirates in the middle of the loop. */
    private static void voyage(Reel.Library l, Path to) throws Exception {
        Files.createDirectories(to); Score s = new Score(); Map<Part, Reel> on = new EnumMap<>(Part.class); int n = (int) (Reel.RATE * DT); float[] b = new float[n * 2], mix = new float[n * 2]; Map<Part, Float> was = new EnumMap<>(Part.class); ByteBuffer raw = ByteBuffer.allocate(n * 8).order(ByteOrder.LITTLE_ENDIAN); String told = "";
        try (OutputStream o = new BufferedOutputStream(Files.newOutputStream(to.resolve("voyage.f32")))) {
            for (int i = 0; i * DT < 420; i++) {
                double t = i * DT; boolean aboard = t > 2 && !(t > 40 && t < 45) && t < 320 || t > 330, pirates = t > 350 && t < 380; double off = t < 85 ? 10 : t < 320 ? 110 + t : 10; s.step(DT, new Scene(aboard, off, pirates, false, false)); Arrays.fill(mix, 0);
                for (Part p : Part.values()) {
                    if (!s.voice(p).on()) { Reel r = on.remove(p); if (r != null) r.close(); was.remove(p); continue; } Reel r = on.computeIfAbsent(p, q -> new Reel(l, ForkJoinPool.commonPool(), q == X ? Reel.GREAT_EXIT : q == P ? Reel.PIRATES.get(0) : Reel.LEVIATHAN_FIGHT)); if (p == X) { if (r.moved()) s.climax(); r.onward = s.onward(); }
                    int m = r.read(b, n); if (m < 0) { s.ended(p); continue; } float g0 = was.getOrDefault(p, 0f), g1 = s.voice(p).gain(); was.put(p, g1); for (int k = 0; k < m * 2; k++) mix[k] += b[k] * (g0 + (g1 - g0) * (k / 2) / n);
                }
                String now = ""; for (Part p : Part.values()) if (s.voice(p).on()) now += p + (s.voice(p).wanted() ? " in " : " out ") + (p == X && on.get(p).moved() ? "climax " : ""); if (!now.equals(told)) { told = now; System.out.printf(Locale.ROOT, "[XTEST] note voyage %.2f s: %s%n", t, now.isEmpty() ? "silence" : now); }
                raw.clear(); for (float v : mix) raw.putFloat(v); o.write(raw.array());
            }
        }
    }
}
