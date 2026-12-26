package com.raftime.endlessocean.client.sound;

import com.raftime.endlessocean.EndlessOcean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import org.lwjgl.openal.*;

import java.util.*;

/**
 * Takes the treble out of sounds that come through walls, water or a long stretch of air, with a low-pass filter on the
 * OpenAL source itself. What to do is worked out on the game thread; OpenAL is only ever touched on the sound thread.
 * Only this mod's sounds and those of the guardian Leviathan are treated.
 */
public final class Muffle {
    private Muffle() {}

    /** Written by the game thread, read by the sound thread. */
    static final class Tone { volatile float gain = 1, hf = 1; volatile boolean started; float sentGain = 1, sentHf = 1; int age; }

    private static final Map<SoundInstance, Tone> TONES = Collections.synchronizedMap(new WeakHashMap<>());
    /** Short sounds that are playing now, looked at in turn so that one outlasting a dive or a closed door follows it. */
    private static final ArrayDeque<SoundInstance> LIVE = new ArrayDeque<>();
    private static Boolean physics;

    static boolean ours(SoundInstance s) {
        if (s.getSource() == SoundSource.MUSIC || s.getSource() == SoundSource.RECORDS) return false;
        ResourceLocation l = s.getLocation(); String p = l.getPath();
        return l.getNamespace().equals(EndlessOcean.ID) || l.getNamespace().equals("cataclysm") && (p.contains("leviathan") || p.contains("abyss_blast")) && !p.contains("music") && Soundscape.guardian(s.getX(), s.getY(), s.getZ());
    }

    // ------------------------------------------------------------ game thread

    /** Called when the engine is asked to play something, before it has a source. */
    public static void prepare(SoundInstance s) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread() || mc.level == null || mc.player == null || !Soundscape.active() || !ours(s)) return;
        // Sound Physics Remastered traces every one-shot itself; two filters would fight over the same source
        if (physics == null) physics = ModList.get().isLoaded("sound_physics_remastered");
        if (physics) return;
        Tone t = new Tone(); measure(mc, s, t); t.sentGain = t.gain; t.sentHf = t.hf;
        TONES.put(s, t);
        if (s.getAttenuation() != SoundInstance.Attenuation.NONE) Soundscape.makeWay(s.getLocation().getPath(), t.gain * (float) Mth.clampedMap(Listener.world(mc.level, new Vec3(s.getX(), s.getY(), s.getZ())).distanceTo(Listener.ear), 20, 80, 1, 0));
        if (LIVE.size() < 64) LIVE.add(s);
    }

    private static void measure(Minecraft mc, SoundInstance s, Tone t) {
        float gain = 1, hf = 1;
        if (!s.isRelative()) {
            Vec3 at = Listener.world(mc.level, new Vec3(s.getX(), s.getY(), s.getZ()));
            hf = air(at.distanceTo(Listener.ear));
            if (blocked(mc, at)) { gain = Mth.lerp(Listener.enclosure, 0.85f, 0.6f); hf *= Mth.lerp(Listener.enclosure, 0.35f, 0.1f); }
        }
        if (Listener.wet) { gain *= 0.6f; hf *= 0.05f; }
        t.gain = gain; t.hf = hf;
    }

    /** Share of the treble left after this many blocks of air. */
    static float air(double d) { return d <= 30 ? 1 : (float) Math.max(0.06, Math.exp(-(d - 30) / 110)); }

    /** True when something solid stands between the ear and this place. Only the stretch near the listener is traced. */
    static boolean blocked(Minecraft mc, Vec3 at) {
        Vec3 ear = Listener.ear, way = at.subtract(ear); double d = way.length();
        if (d < 1.5) return false;
        HitResult h = mc.level.clip(new ClipContext(ear, d > 48 ? ear.add(way.scale(48 / d)) : at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        // the block that makes the sound does not hide it
        return h.getType() != HitResult.Type.MISS && Listener.world(mc.level, h.getLocation()).distanceToSqr(at) > 1.7;
    }

    static void tick(Minecraft mc) {
        SoundInstance s = LIVE.poll(); if (s == null) return;
        Tone t = TONES.get(s); if (t == null) return;
        ChannelAccess.ChannelHandle h = handle(mc, s);
        if (h == null) { if (++t.age < 3) LIVE.add(s); return; }
        measure(mc, s, t); send(h, t, 0.05f); LIVE.add(s);
    }

    /** Gives a loop its own tone, set by hand from then on. */
    static Tone adopt(SoundInstance loop) { Tone t = new Tone(); TONES.put(loop, t); return t; }
    static void set(Minecraft mc, SoundInstance loop, Tone t, float hf) { t.hf = hf; ChannelAccess.ChannelHandle h = handle(mc, loop); if (h != null) send(h, t, 0.012f); }

    private static void send(ChannelAccess.ChannelHandle h, Tone t, float step) {
        float g = t.gain, f = t.hf;
        if (Math.abs(g - t.sentGain) < step && Math.abs(f - t.sentHf) < step) return;
        t.sentGain = g; t.sentHf = f;
        h.execute(c -> filter(c.source, g, f));
    }

    /** Everything that has a channel of the engine right now. */
    public static Map<SoundInstance, ChannelAccess.ChannelHandle> playing(Minecraft mc) { return mc.getSoundManager().soundEngine.instanceToChannel; }
    static ChannelAccess.ChannelHandle handle(Minecraft mc, SoundInstance s) { return mc.getSoundManager().soundEngine.instanceToChannel.get(s); }

    static void forget() { LIVE.clear(); TONES.clear(); }

    // ------------------------------------------------------------ sound thread

    public static void started(PlaySoundSourceEvent e) { Tone t = TONES.get(e.getSound()); if (t != null) { t.started = true; filter(e.getChannel().source, t.gain, t.hf); } }

    /** One filter object serves every source: OpenAL copies its settings at the moment it is attached. It lives as long as the audio device. */
    private static int shared; private static int errors;
    private static volatile boolean renewed = true;

    /** The engine has opened a (new) device, so names from the old one mean nothing any more. */
    public static void engineLoaded() { renewed = true; }

    private static void filter(int source, float gain, float hf) {
        try {
            if (renewed) { renewed = false; shared = 0; errors = 0; }
            if (errors > 4 || AL.getCapabilities().alGenFilters == 0) return;
            if (shared == 0) {
                shared = EXTEfx.alGenFilters();
                EXTEfx.alFilteri(shared, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
                if (AL10.alGetError() != AL10.AL_NO_ERROR) { shared = 0; errors = 99; return; }
            }
            EXTEfx.alFilterf(shared, EXTEfx.AL_LOWPASS_GAIN, Mth.clamp(gain, 0, 1));
            EXTEfx.alFilterf(shared, EXTEfx.AL_LOWPASS_GAINHF, Mth.clamp(hf, 0, 1));
            AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, shared);
            // reading the error also clears it, so the game never logs ours
            if (AL10.alGetError() != AL10.AL_NO_ERROR) errors++; else errors = 0;
        } catch (Throwable x) { errors = 99; }
    }
}
