package com.raftime.endlessocean.client.music;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.logging.LogUtils;
import com.raftime.endlessocean.*;
import com.raftime.endlessocean.boss.Guardian;
import com.raftime.endlessocean.client.*;
import com.raftime.endlessocean.client.sound.Muffle;
import com.raftime.endlessocean.crew.CrewClient;
import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.ocean.Ocean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.client.sounds.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;

/** The owner's music in the game: tells the Score what happens, and keeps a channel of the sound engine supplied for every voice of it. */
public final class Music {
    private Music() {}
    private static final Score SCORE = new Score(); private static final Map<Score.Part, Deck> DECKS = new ConcurrentHashMap<>();
    /** What a part begins with. The song of a pirate battle comes from the server and is asked for only here, so it stays until its music has faded. */
    private static Reel.Track first(Score.Part p) { return switch (p) { case GREAT_EXIT -> Reel.GREAT_EXIT; case PIRATE_BATTLE -> Reel.PIRATES.get(Math.floorMod(CrewClient.song(), Reel.PIRATES.size())); case LEVIATHAN_FIGHT -> Reel.LEVIATHAN_FIGHT; }; }
    private static final ExecutorService HELPER = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "Endless Ocean music"); t.setDaemon(true); return t; });
    private static long clock; private static boolean fight, leap; private static float room = 1;

    /** The server tells when the fight with the guardian of the End temple begins and ends for this player. */
    public static void receive(Net.Fight f) { fight = f.on(); leap |= f.leap(); }

    /** One recording on its way into the engine. Survives the loss of its channel. */
    private static final class Deck {
        final Score.Part part; final Reel reel; volatile Play play; int wait;
        Deck(Score.Part p) { part = p; reel = new Reel(n -> new Vorbis(Minecraft.getInstance().getResourceManager().open(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "sounds/music/" + n + ".ogg"))), HELPER, first(p)); }
    }

    public static void tick(Minecraft mc) {
        long now = System.nanoTime(); double dt = Math.min(.25, (now - clock) / 1e9); clock = now; if (mc.level == null || mc.player == null) { reset(mc); return; } if (mc.isPaused()) return;
        for (Score.Part p : Score.Part.values()) SCORE.allow(p, on(p)); SCORE.step(dt, scene(mc, mc.player)); leap = false;
        for (Score.Part p : Score.Part.values()) {
            Deck d = DECKS.get(p); if (!SCORE.voice(p).on()) { if (d != null) { log(p, "falls silent"); drop(mc, d); } continue; }
            if (d == null) { DECKS.put(p, d = new Deck(p)); log(p, "begins with " + d.reel.name()); }
            if (p == Score.Part.GREAT_EXIT) { if (d.reel.moved()) SCORE.climax(); if (d.reel.onward != SCORE.onward()) { log(p, SCORE.onward() ? "will go on" : d.reel.moved() ? "has gone on to its climax" : "stays in its loop"); d.reel.onward = SCORE.onward(); } }
            keep(mc, d);
        }
        others(mc, dt);
    }

    /** Whoever jumped or swam off still counts for their ship until they stand on something else; for the music they are off once they are clear of her. */
    private static boolean aboard(LocalPlayer p) { var m = ClientState.mine(); if (m == null || m.sub() == null || p.isSpectator()) return false; var b = m.sub().boundingBox(); return p.getX() > b.minX() - 1.5 && p.getX() < b.maxX() + 1.5 && p.getZ() > b.minZ() - 1.5 && p.getZ() < b.maxZ() + 1.5 && p.getY() > b.minY() - 1 && p.getY() < b.maxY() + 6; }
    private static Score.Scene scene(Minecraft mc, LocalPlayer p) {
        boolean sea = mc.level.dimension() == Level.OVERWORLD && Ocean.client().appliesTo(mc.level); double off = 1e9; double[] i = Ocean.client().isles(); if (sea) for (int k = 0; k + 2 < i.length; k += 3) if (i[k] == 0 && i[k + 1] == 0) off = Math.hypot(p.getX(), p.getZ()) - i[k + 2];
        return new Score.Scene(sea && p.isAlive() && (ClientState.station != null || aboard(p)), off, CrewClient.battle(), fight, leap);
    }

    // ------------------------------------------------------------ the engine

    /** Keeps the channel of a voice alive. The engine throws it away when a slider is at 0, and on every reload of the resources; the reel then waits where it is. */
    private static void keep(Minecraft mc, Deck d) {
        float level = SCORE.voice(d.part).gain() * volume(d.part);
        if (d.play != null) {
            if (Muffle.playing(mc).containsKey(d.play)) { d.play.level(level); return; }
            // it may only have played everything there was
            if (d.reel.over()) { log(d.part, "has come to its end"); SCORE.ended(d.part); drop(mc, d); return; } log(d.part, "lost its channel"); d.play = null; d.wait = 10;
        }
        if (d.wait-- > 0 || deaf(mc)) return;
        Play p = new Play(d.reel, d.part); p.level(level); mc.getSoundManager().play(p); p.channel = Muffle.playing(mc).get(p); if (p.channel == null) d.wait = 40; else { d.play = p; feed(); }
    }
    private static void drop(Minecraft mc, Deck d) { DECKS.remove(d.part); if (d.play != null) mc.getSoundManager().stop(d.play); Reel r = d.reel; HELPER.execute(r::close); }
    /** Leaving the world. */
    public static void reset(Minecraft mc) { for (Deck d : List.copyOf(DECKS.values())) drop(mc, d); SCORE.clear(); fight = leap = false; room = 1; }

    /** The game refills streams once a tick, and a tick can take a second where chunks are made. While we play, a thread of our own sees to it. */
    private static Thread feeder;
    private static void feed() {
        if (feeder != null && feeder.isAlive()) return;
        feeder = new Thread(() -> { try { while (true) { for (Deck d : DECKS.values()) { Play p = d.play; if (p != null && p.channel != null) p.channel.execute(Channel::updateStream); } Thread.sleep(80); } } catch (InterruptedException e) { /* never asked to */ } }, "Endless Ocean music feeder"); feeder.setDaemon(true); feeder.start();
    }

    private static final class Play extends AbstractTickableSoundInstance {
        private final Reel reel; private volatile ChannelAccess.ChannelHandle channel;
        Play(Reel r, Score.Part p) { super(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "music." + p.name().toLowerCase(Locale.ROOT))), SoundSource.RECORDS, SoundInstance.createUnseededRandom()); reel = r; relative = true; attenuation = Attenuation.NONE; looping = false; delay = 0; }
        void level(float v) { volume = v; }
        @Override public void tick() {} // the level is set by the score
        @Override public boolean canStartSilent() { return true; }
        @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary l, Sound s, boolean loop) { return CompletableFuture.completedFuture(new Tape(reel)); }
    }
    /** It plays through the Jukebox/Note Blocks slider, as the owner wants it. With that at 0 it is as if we had no music: nobody else has to make way for it. */
    private static boolean deaf(Minecraft mc) { return mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0 || mc.options.getSoundSourceVolume(SoundSource.RECORDS) <= 0; }
    public static boolean ours(SoundInstance s) { return s instanceof Play; }
    /** Hands the reel to the engine in quarters of a second: four of them are always queued, so a decision is never more than a second old. */
    private static final class Tape implements AudioStream {
        private static final AudioFormat FORMAT = new AudioFormat(Reel.RATE, 16, 2, true, false); private static final int FRAMES = Reel.RATE / 4; private final Reel reel; private final float[] buf = new float[FRAMES * 2];
        Tape(Reel r) { reel = r; }
        @Override public AudioFormat getFormat() { return FORMAT; }
        @Override public ByteBuffer read(int size) throws IOException {
            int n = reel.read(buf, Math.min(FRAMES, Math.max(1, size / 4))); if (n <= 0) return null; ByteBuffer b = BufferUtils.createByteBuffer(n * 4); for (int i = 0; i < n * 2; i++) b.putShort((short) Math.max(-32768, Math.min(32767, Math.round(buf[i] * 32767)))); return b.flip();
        }
        @Override public void close() {} // the reel outlives its channel
    }

    // ------------------------------------------------------------ everybody else's music

    /** While ours plays, no other background music begins. */
    public static void select(SelectMusicEvent e) { if (!SCORE.silent() && !deaf(Minecraft.getInstance()) && e.getPlayingMusic() == null) e.setMusic(null); }
    /** What was playing already steps back, goes on unheard and returns afterwards. Jukeboxes are not background music and are left alone. */
    private static void others(Minecraft mc, double dt) {
        boolean deaf = deaf(mc), ours = !deaf && Arrays.stream(Score.Part.values()).anyMatch(p -> SCORE.voice(p).wanted()); float old = room; room = (float) Math.max(0, Math.min(1, room + (ours ? -dt / 1.5 : deaf || SCORE.silent() ? dt / 4 : 0)));
        if (fight && !deaf && mc.level.getGameTime() % 10 == 0) hush(mc); if (room >= 1 && old >= 1) return; float slider = mc.options.getSoundSourceVolume(SoundSource.MUSIC);
        Muffle.playing(mc).forEach((s, h) -> { if (s.getSource() == SoundSource.MUSIC && !ours(s)) { float v = Math.max(0, Math.min(1, s.getVolume() * slider)) * room; h.execute(c -> c.setVolume(v)); } });
    }
    /** Cataclysm gives every Leviathan its own boss music. For the guardian of the temple the owner's takes its place; any other keeps it. */
    private static boolean theirs(SoundInstance s) { ResourceLocation l = s.getLocation(); return l.getNamespace().equals("cataclysm") && l.getPath().contains("leviathan") && l.getPath().contains("music"); }
    /** Whether the Leviathan nearest to the player is the guardian. */
    private static boolean guards(Minecraft mc) {
        Entity best = null; for (Entity e : mc.level.entitiesForRendering()) if (com.raftime.endlessocean.boss.Encounter.LEVIATHAN.equals(EntityType.getKey(e.getType())) && (best == null || e.distanceToSqr(mc.player) < best.distanceToSqr(mc.player))) best = e; return best == null ? fight : Guardian.is(best);
    }
    /** For PlaySoundEvent. */
    public static boolean silences(SoundInstance s) { Minecraft mc = Minecraft.getInstance(); return mc.player != null && mc.level != null && theirs(s) && !deaf(mc) && guards(mc); }
    private static void hush(Minecraft mc) { List<SoundInstance> l = new ArrayList<>(); Muffle.playing(mc).forEach((s, h) -> { if (theirs(s)) l.add(s); }); if (!l.isEmpty() && guards(mc)) for (SoundInstance s : l) { LogUtils.getLogger().info("[Music] {} makes way", s.getLocation()); mc.getSoundManager().stop(s); } }

    // ------------------------------------------------------------ settings, tests

    private static boolean on(Score.Part p) { return (switch (p) { case GREAT_EXIT -> EOConfig.M_EXIT; case PIRATE_BATTLE -> EOConfig.M_PIRATES; case LEVIATHAN_FIGHT -> EOConfig.M_LEVIATHAN; }).get(); }
    private static float volume(Score.Part p) { return (switch (p) { case GREAT_EXIT -> EOConfig.MV_EXIT; case PIRATE_BATTLE -> EOConfig.MV_PIRATES; case LEVIATHAN_FIGHT -> EOConfig.MV_LEVIATHAN; }).get().floatValue(); }
    private static void log(Score.Part p, String what) { Deck d = DECKS.get(p); LogUtils.getLogger().info("[Music] {} {}{}", p, what, d == null ? "" : ", " + d.reel.where()); }
    /** One line for logs and automated runs. */
    public static String report() { StringBuilder b = new StringBuilder(); DECKS.forEach((p, d) -> b.append(String.format(Locale.ROOT, "%s %.2f %s%s%s; ", p, SCORE.voice(p).gain(), d.reel.where(), d.reel.onward ? " then on" : "", d.play == null ? " no channel" : ""))); return b.append("others ").append(String.format(Locale.ROOT, "%.2f", room)).toString(); }
    /** What plays, for checks: "GREAT_EXIT in", "GREAT_EXIT climax out PIRATE_BATTLE in", "none". */
    public static String state() { StringBuilder b = new StringBuilder(); for (Score.Part p : Score.Part.values()) if (playing(p)) b.append(b.isEmpty() ? "" : " ").append(p).append(p == Score.Part.GREAT_EXIT && moved() ? " climax" : "").append(SCORE.voice(p).wanted() ? " in" : " out"); return b.isEmpty() ? "none" : b.toString(); }
    /** All music the engine is playing, whosever it is. */
    public static String heard(Minecraft mc) { StringBuilder b = new StringBuilder(); Muffle.playing(mc).forEach((s, h) -> { if (s.getSource() == SoundSource.MUSIC || s.getSource() == SoundSource.RECORDS || s.getLocation().getPath().contains("music")) b.append(s.getLocation()).append(' ').append(s.getSource()).append(' ').append(s.getClass().getName()).append("; "); }); return b.toString(); }
    /** The recording a part is playing, or "none". */
    public static String track(Score.Part p) { Deck d = DECKS.get(p); return d == null || d.play == null ? "none" : d.reel.name(); }
    public static boolean playing(Score.Part p) { Deck d = DECKS.get(p); return d != null && d.play != null; }
    public static boolean moved() { Deck d = DECKS.get(Score.Part.GREAT_EXIT); return d != null && d.reel.moved(); }
}
