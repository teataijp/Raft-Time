package com.raftime.endlessocean.client.sound;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.client.*;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.*;
import net.minecraft.util.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.function.*;

/**
 * The bed of sea, rain and wind around the player. Each layer knows how loud it should be now and glides there; layers that
 * nobody could hear give their channel back. Crossfades keep the summed power level, so nothing dips half way.
 */
public final class Soundscape {
    private Soundscape() {}
    private static final List<Layer> LAYERS = new ArrayList<>();
    private static final Layer
            CALM = new Layer("sea_calm", Reg.SOUND_SEA_CALM, SoundSource.AMBIENT, 0.12f, 0.12f), ROUGH = new Layer("sea_rough", Reg.SOUND_SEA_ROUGH, SoundSource.AMBIENT, 0.12f, 0.12f),
            HEAVY = new Layer("sea_storm", Reg.SOUND_SEA_STORM, SoundSource.AMBIENT, 0.12f, 0.12f), INSIDE = new Layer("sea_inside", Reg.SOUND_SEA_INSIDE, SoundSource.AMBIENT, 0.12f, 0.12f),
            SURF = new Layer("shore_surf", Reg.SOUND_SURF, SoundSource.AMBIENT, 0.08f, 0.10f), HULL = new Layer("hull_wash", Reg.SOUND_HULL, SoundSource.AMBIENT, 0.08f, 0.12f),
            UNDER = new Layer("underwater", Reg.SOUND_UNDERWATER, SoundSource.AMBIENT, 0.25f, 0.15f),
            RAIN_LIGHT = new Layer("rain_light", Reg.SOUND_RAIN_LIGHT, SoundSource.WEATHER, 0.12f, 0.14f), RAIN_HEAVY = new Layer("rain_heavy", Reg.SOUND_RAIN_HEAVY, SoundSource.WEATHER, 0.12f, 0.14f),
            RAIN_DECK = new Layer("rain_deck", Reg.SOUND_RAIN_DECK, SoundSource.WEATHER, 0.15f, 0.15f), RAIN_ROOF = new Layer("rain_roof", Reg.SOUND_RAIN_ROOF, SoundSource.WEATHER, 0.15f, 0.14f),
            WIND = new Layer("wind_low", Reg.SOUND_WIND_LOW, SoundSource.WEATHER, 0.10f, 0.12f), HOWL = new Layer("wind_howl", Reg.SOUND_WIND_HOWL, SoundSource.WEATHER, 0.10f, 0.12f),
            DRAUGHT = new Layer("wind_inside", Reg.SOUND_WIND_INSIDE, SoundSource.WEATHER, 0.12f, 0.12f);

    private static boolean active; private static int time, nextBreak, nextCall; private static float under, wetRain = 1, surfClear = 1, duck, held; private static Entity boss;

    /** True while the sea of this world is being played. */
    static boolean active() { return active; }

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) { reset(); return; }
        if (mc.isPaused()) return;
        if (!Ocean.client().appliesTo(mc.level)) {
            if (active) { active = false; boss = null; Listener.forget(); Muffle.forget(); StormSky.clear(); }
            for (Layer a : LAYERS) { a.want = 0; a.now *= 0.6f; a.step(mc); }
            return;
        }
        if (!active) { active = true; time = 0; under = 0; nextBreak = 60; nextCall = 200; Listener.forget(); }
        time++;
        Listener.tick(mc); mix(mc); Muffle.tick(mc);
        for (Layer a : LAYERS) a.step(mc);
        breakers(mc); calls(mc);
    }

    /** Leaving the world. */
    public static void reset() {
        if (!active && LAYERS.stream().allMatch(a -> a.loop == null)) return;
        active = false; boss = null;
        for (Layer a : LAYERS) { a.drop(Minecraft.getInstance()); a.now = a.want = 0; a.wait = 0; }
        Listener.forget(); Muffle.forget(); StormSky.clear();
    }

    // ------------------------------------------------------------ mix

    private static void mix(Minecraft mc) {
        Ocean o = Ocean.client(); WaveState s = o.state; Vec3 ear = Listener.ear;
        float storm = (float) s.storm, h = (float) s.waveHeight, e = Listener.enclosure;
        under += ((Listener.wet ? 1 : 0) - under) * 0.3f; if (under < 0.003f) under = 0;
        float air = Mth.sqrt(Mth.clamp(1 - under, 0, 1)), out = Mth.sqrt(1 - Mth.clamp(e, 0, 1)) * air, in = Mth.sqrt(Mth.clamp(e, 0, 1)) * air, ground = 1 - Listener.depth;
        float shut = Mth.lerp(e, 1, 0.2f) * Mth.lerp(under, 1, 0.04f);
        // headroom: a storm is louder than a calm by the sounds that rise out of it, not by a wall of noise that buries them.
        // For a moment after something enormous the whole bed steps back, the way a film would mix it
        held *= 0.965f; duck += (held - duck) * (held > duck ? 0.6f : 0.15f);
        float room = (1 - 0.45f * smooth(Math.max(storm, h / 9), 0.2f, 0.75f)) * (1 - 0.5f * duck);
        double ocean = EOConfig.V_OCEAN.get() * room, storms = EOConfig.V_STORM.get() * room;

        // ---- the sea. Climbing the mast takes the listener away from it much more slowly than walking inland does
        double away = Math.hypot(Listener.sea, Math.max(0, Listener.height - 8) * 0.35), carried = away / (1 + 0.35 * storm);
        float fall = fall(carried), bed = (Listener.overSea ? 1 : 0.6f) * fall;
        // the bed breathes with the swell that passes under the listener
        if (Listener.overSea && h > 0.2f) bed *= 1 + 0.14f * (float) Mth.clamp((o.surface(mc.level, ear.x, ear.z, 0) - WaveModel.SEA_SURFACE) / (h * 0.5), -1, 1);
        float a = smooth(h, 0.8f, 2.2f) * Mth.HALF_PI, b = smooth(h, 3.8f, 6.5f) * Mth.HALF_PI, sky = Muffle.air(Listener.sea);
        CALM.to(Mth.cos(a) * Mth.lerp(smooth(h, 0.1f, 0.9f), 0.6f, 0.9f) * bed * out * ocean, shut * sky);
        ROUGH.to(Mth.sin(a) * Mth.cos(b) * Mth.lerp(smooth(h, 1, 4), 0.75f, 0.95f) * bed * out * ocean, shut * sky);
        HEAVY.to(Mth.sin(b) * Mth.lerp(smooth(h, 5, 12), 0.8f, 1) * bed * out * ocean, shut * sky);
        INSIDE.to(in * Mth.lerp(smooth(h, 0.2f, 7), 0.45f, 1) * fall * (1 - 0.6f * Listener.depth) * ocean, Mth.lerp(under, 1, 0.1f));
        UNDER.to(Mth.sqrt(under) * Mth.lerp(storm, 0.8f, 1) * ocean, 1);

        // ---- surf at the nearest beach
        if (time % 5 == 0) surfClear += ((Listener.shore < 90 && Muffle.blocked(mc, Listener.shoreAt) ? 0.3f : 1) - surfClear) * 0.4f;
        SURF.place(Listener.shoreAt);
        SURF.to(Listener.shore >= Listener.FAR ? 0 : fall(Listener.shore / (1 + 0.35 * storm)) * Mth.lerp(smooth(h, 0.2f, 4), 0.7f, 1) * Mth.lerp(surfClear, 0.7f, 1) * out * ocean, shut * surfClear * Muffle.air(Listener.shore));

        // ---- the ship's own water
        ClientState.Seen own = Listener.aboard ? ClientState.mine() : null; float speed = own == null ? 0 : Mth.clamp(Math.abs(own.speed) / 6f, 0, 1.4f);
        HULL.pitch = 0.94f + 0.1f * Math.min(1, speed);
        HULL.to(speed < 0.06f ? 0 : Math.min(1, (float) Math.pow(speed, 0.8)) * 0.85f * air * (1 - 0.45f * e) * ocean, Mth.lerp(e, 1, 0.25f) * Mth.lerp(under, 1, 0.04f));

        // ---- rain. Snow is silent and a desert island only hears it from out at sea
        if (time % 20 == 1) { BlockPos at = BlockPos.containing(ear); wetRain = Listener.overSea && !snows(mc, at) || falls(mc, at) == Biome.Precipitation.RAIN ? 1 : 0.2f; }
        float rain = mc.level.getRainLevel(1) * wetRain, c = smooth(storm, 0.35f, 0.8f) * Mth.HALF_PI, open = 1 - Listener.roof, sheet = 0.88f + 0.12f * drift(0.9f, 3);
        RAIN_LIGHT.to(rain * Mth.cos(c) * Mth.lerp(smooth(storm, 0.15f, 0.4f), 0.45f, 0.9f) * out * storms, shut);
        RAIN_HEAVY.to(rain * Mth.sin(c) * sheet * out * storms, shut);
        RAIN_DECK.to(rain * open * open * Mth.lerp(smooth(storm, 0.15f, 0.7f), 0.4f, 0.9f) * (Listener.aboard ? 1 : 0.4f) * air * storms, Mth.lerp(under, 1, 0.04f));
        RAIN_ROOF.to(rain * Mth.sqrt(Listener.roof) * (0.3f + 0.7f * e) * Mth.lerp(smooth(storm, 0.15f, 0.7f), 0.5f, 1) * ground * air * storms, Mth.lerp(under, 1, 0.1f));

        // ---- wind. Two slow drifts that never line up, plus gusts announced by the server
        float gust = StormSky.gustLevel(), inland = Mth.lerp(smooth((float) Listener.sea, 8, 80), 1, 0.45f), mast = Mth.clamp((float) (Listener.height - 6) / 30, 0, 1);
        float slow = drift(0.35f, 0), quick = drift(1.1f, 7);
        WIND.pitch = 0.97f + 0.06f * slow; HOWL.pitch = 0.95f + 0.07f * quick + 0.05f * gust; DRAUGHT.pitch = 0.97f + 0.05f * slow;
        WIND.to(((0.14f + 0.62f * smooth(storm, 0.02f, 0.9f)) * (0.72f + 0.28f * slow) * (1 + 0.3f * mast) + 0.25f * gust) * inland * out * storms, shut);
        HOWL.to((smooth(storm, 0.3f, 0.95f) * 0.68f * (0.6f + 0.4f * quick) * (1 + 0.4f * mast) + 0.35f * gust * smooth(storm, 0.1f, 0.5f)) * (Listener.aboard ? 1 : 0.55f) * inland * out * storms, shut);
        DRAUGHT.to((smooth(storm, 0.1f, 0.75f) * 0.8f * (0.75f + 0.25f * slow) + 0.2f * gust) * inland * in * ground * storms, Mth.lerp(under, 1, 0.1f));
    }

    private static Biome.Precipitation falls(Minecraft mc, BlockPos p) { return mc.level.getBiome(p).value().getPrecipitationAt(p); }
    private static boolean snows(Minecraft mc, BlockPos p) { return falls(mc, p) == Biome.Precipitation.SNOW; }

    /** Level of the sea after this many blocks of land: about a fifth at 30, next to nothing at 100. */
    static float fall(double d) { return (float) (1 / (1 + Math.pow(Math.max(0, d) / 12, 1.6))) * (1 - smooth((float) d, 60, 112)); }
    static float smooth(float v, float from, float to) { float t = Mth.clamp((v - from) / (to - from), 0, 1); return t * t * (3 - 2 * t); }
    /** Slow, never repeating movement between 0 and 1. */
    private static float drift(float speed, float seed) { float t = time / 20f * speed; return 0.5f + 0.5f * (0.5f * Mth.sin(t * 0.61f + seed) + 0.3f * Mth.sin(t * 1.27f + seed * 2.3f) + 0.2f * Mth.sin(t * 2.13f + seed * 4.1f)); }

    // ------------------------------------------------------------ single sounds

    private static final Map<String, Float> HUGE = Map.of("thunder_near", 1f, "thunder_mid", 0.8f, "boss_roar", 1f, "boss_splash", 0.8f, "boss_warning", 0.6f, "rogue_wave", 0.8f, "wave_slam", 0.7f, "cannon", 0.7f, "crash", 0.6f, "lightning_charge", 0.7f);
    /** Something enormous was heard: the bed makes way for it and flows back over the next seconds. */
    static void makeWay(String sound, float level) { Float f = HUGE.get(sound); if (f != null) held = Math.max(held, f * Mth.clamp(level, 0, 1)); }

    /** Now and then a crest turns over somewhere around the ship. */
    private static void breakers(Minecraft mc) {
        double h = Ocean.client().state.waveHeight;
        if (h < 1.6 || Listener.sea > 25 || Listener.wet || Listener.enclosure > 0.95f) { nextBreak = Math.max(nextBreak, 20); return; }
        if (--nextBreak > 0) return;
        RandomSource r = mc.level.random; double mean = Mth.clampedMap(h, 1.6, 9, 170, 45);
        nextBreak = (int) Mth.clamp(-Math.log(1 - r.nextDouble()) * mean, 14, mean * 3);
        Ocean o = Ocean.client(); Vec3 best = null;
        for (int i = 0; i < 7; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 12 + r.nextDouble() * 34, x = Listener.ear.x + Math.cos(a) * d, z = Listener.ear.z + Math.sin(a) * d;
            if (!o.isSeaColumn(mc.level, x, z)) continue;
            double y = o.surface(mc.level, x, z, 0); if (best == null || y > best.y) best = new Vec3(x, y, z);
        }
        if (best == null) return;
        double d = best.distanceTo(Listener.ear);
        play(mc, Reg.SOUND_WAVE_BREAK.get(), SoundSource.AMBIENT, best, (float) (Mth.clampedMap(h, 1.6, 8, 0.3, 0.85) * (0.75 + 0.25 * r.nextDouble()) / (1 + d / 45)), 0.88f + r.nextFloat() * 0.2f);
    }

    /** Whether a sound of Cataclysm's Leviathan at this place is the guardian's; other Leviathans sound as their mod wants. */
    public static boolean guardian(double x, double y, double z) { return boss != null && boss.isAlive() && boss.distanceToSqr(x, y, z) < 70 * 70; }
    /** During the fight the Leviathan is heard far below between its attacks. */
    private static void calls(Minecraft mc) {
        if (time % 40 == 0) {
            boss = null;
            for (Entity x : mc.level.entitiesForRendering()) if (com.raftime.endlessocean.boss.Guardian.is(x) && x.isAlive()) { boss = x; break; }
            if (boss == null) nextCall = 160 + mc.level.random.nextInt(200);
        }
        if (boss == null || --nextCall > 0) return;
        RandomSource r = mc.level.random; nextCall = 360 + r.nextInt(541);
        Vec3 to = boss.position().subtract(Listener.ear); double flat = Math.max(1, to.horizontalDistance());
        play(mc, Reg.SOUND_BOSS_CALL.get(), SoundSource.HOSTILE, new Vec3(Listener.ear.x + to.x / flat * 45, WaveModel.SEA_SURFACE - 25, Listener.ear.z + to.z / flat * 45), 0.55f + r.nextFloat() * 0.35f, 0.92f + r.nextFloat() * 0.14f);
    }

    /** Plays a sound at a place with exactly this loudness; the place only gives it its direction and its muffling. Sliders are applied on the way. */
    public static void play(Minecraft mc, SoundEvent s, SoundSource c, Vec3 at, float volume, float pitch) { if (volume <= 0.01f) return; makeWay(s.getLocation().getPath(), volume); mc.getSoundManager().play(new Spot(s, c, at, Math.min(1, volume), pitch)); }

    private static final class Spot extends AbstractSoundInstance {
        Spot(SoundEvent s, SoundSource c, Vec3 at, float v, float p) { super(s, c, SoundInstance.createUnseededRandom()); x = at.x; y = at.y; z = at.z; volume = v; pitch = p; attenuation = Attenuation.NONE; }
    }

    // ------------------------------------------------------------ volume sliders

    public static double slider(String p) {
        if (p.startsWith("boss")) return EOConfig.V_BOSS.get();
        if (p.startsWith("hook") || p.equals("reel") || p.equals("net")) return EOConfig.V_HOOK.get();
        if (p.startsWith("rain_") || p.startsWith("wind_") || p.startsWith("thunder_") || p.equals("lightning_charge") || p.equals("storm")) return EOConfig.V_STORM.get();
        if (p.startsWith("sea_") || p.equals("shore_surf") || p.equals("hull_wash") || p.equals("underwater") || p.equals("ocean_ambience")) return EOConfig.V_OCEAN.get();
        if (p.startsWith("wave") || p.equals("rogue_wave")) return EOConfig.V_WAVES.get();
        return switch (p) { case "crash" -> EOConfig.V_CREAK.get(); case "cannon", "harpoon", "ballista", "reload" -> EOConfig.V_WEAPON.get(); default -> EOConfig.V_SAIL.get(); };
    }

    // ------------------------------------------------------------ loops

    /** One endless sound. The level lives here and not in the playing instance, so it survives a lost channel. */
    private static final class Layer {
        final String name; final Supplier<SoundEvent> sound; final SoundSource source; final float up, down; final boolean placed;
        float want, now, hf = 1, pitch = 1; Vec3 at = Vec3.ZERO; Loop loop; int wait;
        Layer(String n, Supplier<SoundEvent> s, SoundSource c, float up, float down) { name = n; sound = s; source = c; this.up = up; this.down = down; placed = n.equals("shore_surf"); LAYERS.add(this); }
        void to(double level, float treble) { want = (float) Mth.clamp(level, 0, 1); hf = Mth.clamp(treble, 0, 1); }
        void place(Vec3 p) { at = p; }

        void step(Minecraft mc) {
            now += (want - now) * (want > now ? up : down);
            if (Math.abs(want - now) < 0.0005f) now = want;
            SoundManager m = mc.getSoundManager();
            if (wait > 0) wait--;
            // a sound the engine refused or lost (muted category, no free channel, resource reload) never says so itself
            if (loop != null && Muffle.handle(mc, loop) == null) { drop(mc); wait = 10; }
            if (loop != null && want < 0.01f && now < 0.01f) drop(mc);
            if (loop == null) {
                // while its category is muted the engine would take the sound and throw it away again, over and over
                if (want < 0.013f || wait > 0 || mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0 || mc.options.getSoundSourceVolume(source) <= 0) return;
                Loop l = new Loop(this); l.follow(); loop = l; m.play(l);
                if (Muffle.handle(mc, l) == null) { drop(mc); wait = 40; return; }
            } else {
                // the file may still be loading; fading in before it really plays would end in a click
                if (loop.tone.started || ++loop.tone.age > 100) loop.fade = Math.min(1, loop.fade + 0.08f);
                loop.follow();
            }
            Muffle.set(mc, loop, loop.tone, hf);
        }
        void drop(Minecraft mc) { if (loop == null) return; Loop l = loop; loop = null; l.end(); mc.getSoundManager().stop(l); }
    }

    public static final class Loop extends AbstractTickableSoundInstance {
        private final Layer of; private final Muffle.Tone tone; private float fade;
        private Loop(Layer a) {
            super(a.sound.get(), a.source, SoundInstance.createUnseededRandom()); of = a; looping = true; delay = 0; relative = !a.placed; attenuation = Attenuation.NONE; volume = 0;
            tone = Muffle.adopt(this); tone.hf = a.hf;
        }
        private void follow() { volume = of.now * fade; pitch = of.pitch; if (of.placed) { x = of.at.x; y = of.at.y; z = of.at.z; } }
        private void end() { stop(); }
        @Override public boolean canStartSilent() { return true; }
        /** Everything is set by the layer; this only makes sure that a loop nobody owns any more goes away. */
        @Override public void tick() { if (of.loop != this) stop(); }
    }

    /** One line for logs and automated runs. A star marks layers that hold a channel right now. */
    public static String report() {
        if (!active) return "off";
        StringBuilder b = new StringBuilder(String.format(Locale.ROOT, "enc=%.2f roof=%.2f depth=%.2f sea=%.0f shore=%.0f high=%.0f%s%s%s storm=%.2f waves=%.1f gust=%.2f duck=%.2f |", Listener.enclosure, Listener.roof, Listener.depth, Listener.sea, Listener.shore, Listener.height,
                Listener.wet ? " wet" : "", Listener.aboard ? " aboard" : "", boss != null ? " boss" : "", Ocean.client().state.storm, Ocean.client().state.waveHeight, StormSky.gustLevel(), duck));
        for (Layer a : LAYERS) if (a.now >= 0.005f || a.loop != null) b.append(String.format(Locale.ROOT, " %s%s=%.2f/%.2f", a.name, a.loop != null ? "*" : "", a.now, a.hf));
        return b.toString();
    }
}
