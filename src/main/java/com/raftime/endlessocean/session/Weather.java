package com.raftime.endlessocean.session;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;

/** Schedules calm seas, natural storms, rogue waves and the boss storm, all on the active-play clock. */
public final class Weather {
    private Weather() {}

    public static void schedule(SeaData d, RandomSource r) {
        d.nextStorm = d.activeTicks + Mth.nextInt(r, EOConfig.STORM_MIN.get(), Math.max(EOConfig.STORM_MIN.get(), EOConfig.STORM_MAX.get())) * 1200L;
        d.setDirty();
    }

    public static void begin(SeaData d, RandomSource r) {
        d.stormStart = d.activeTicks;
        d.stormPeak = Mth.nextInt(r, EOConfig.PEAK_MIN.get(), Math.max(EOConfig.PEAK_MIN.get(), EOConfig.PEAK_MAX.get())) * 20;
        d.stormHeight = Mth.nextDouble(r, EOConfig.STORM_SEA_MIN.get(), Math.max(EOConfig.STORM_SEA_MIN.get(), EOConfig.STORM_SEA_MAX.get()));
        d.rogueAt = r.nextDouble() < EOConfig.ROGUE_CHANCE.get() ? d.stormStart + EOConfig.STORM_RAMP.get() * 20L + d.stormPeak / 3 + r.nextInt(Math.max(1, d.stormPeak / 3)) : -1;
        d.setDirty();
    }

    public static void end(SeaData d, RandomSource r) { d.stormStart = -1; d.bossStorm = false; d.rogueAt = -1; schedule(d, r); }

    public static boolean naturalStorm(SeaData d) { return d.stormStart >= 0 && !d.bossStorm; }

    /** Between building up and dying down: the only time gusts and lightning come. */
    public static boolean peak(SeaData d) { long t = d.activeTicks - d.stormStart, ramp = EOConfig.STORM_RAMP.get() * 20L; return naturalStorm(d) && t >= ramp && t < ramp + d.stormPeak; }

    /** Storm strength from the schedule, 0 to 1. Within the peak it swells and eases about every 70 seconds, each swell worse than the last. */
    public static double target(SeaData d) {
        if (d.bossStorm) return 1;
        if (d.stormStart < 0) return 0;
        double t = d.activeTicks - d.stormStart, ramp = EOConfig.STORM_RAMP.get() * 20.0;
        if (t < ramp) return 0.85 * smooth(t / ramp);
        if (t < ramp + d.stormPeak) {
            double u = (t - ramp) / d.stormPeak; int n = Math.max(1, (int) Math.round(d.stormPeak / 1400.0));
            return (0.85 + 0.15 * smooth(u / 0.65)) * (1 - 0.22 * (0.5 - 0.5 * Math.cos(2 * Math.PI * n * u)));
        }
        return smooth(1 - (t - ramp - d.stormPeak) / ramp);
    }
    private static double smooth(double x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }

    public static void tick(ServerLevel l, SeaData d) {
        Ocean o = Ocean.of(l);
        WaveState s = o.state.copy();
        RandomSource r = l.random;
        if (d.nextStorm < 0) schedule(d, r);
        if (d.stormStart < 0 && !d.bossStorm && d.activeTicks >= d.nextStorm) begin(d, r);
        if (naturalStorm(d) && d.activeTicks - d.stormStart > EOConfig.STORM_RAMP.get() * 40L + d.stormPeak) end(d, r);
        if (d.bossStorm) d.rogueAt = -1;

        double want = target(d);
        s.storm += Mth.clamp(want - s.storm, -0.004, 0.004);
        double calm = Mth.lerp(0.5 + 0.5 * Math.sin(d.activeTicks / 5200.0), EOConfig.CALM_MIN.get(), EOConfig.CALM_MAX.get());
        double height = Mth.lerp(s.storm, calm, d.bossStorm ? EOConfig.BOSS_SEA.get() : d.stormHeight);
        s.waveHeight += Mth.clamp(height - s.waveHeight, -0.02, 0.02);
        // currents turn slowly with position in time and strengthen with the weather
        double a = Math.sin(d.activeTicks / 24000.0 * 1.7) * 2.4, c = 0.25 + 0.35 * (0.5 + 0.5 * Math.sin(d.activeTicks / 9000.0)) + 0.9 * s.storm;
        s.currentX = Math.cos(a) * c; s.currentZ = Math.sin(a) * c;

        if (d.rogueAt > 0 && d.activeTicks >= d.rogueAt && naturalStorm(d) && !s.rogueActive) { d.rogueAt = -1; rogue(l, d, s, Mth.nextDouble(r, EOConfig.ROGUE_MIN.get(), Math.max(EOConfig.ROGUE_MIN.get(), EOConfig.ROGUE_MAX.get()))); }
        double t = Ocean.time(l, 0);
        if (s.rogueActive) {
            if (d.bossStorm || (t - s.rogueStart) * WaveModel.ROGUE_SPEED > WaveModel.ROGUE_TRAVEL || t < s.rogueStart) s.rogueActive = false;
            else for (ServerPlayer p : l.players()) {
                // one long roar for each player, from the side the wave comes from, begun so that it breaks as the crest arrives
                double dist = WaveModel.rogueDistance(p.getX(), p.getZ(), t, s);
                if (dist < 0 || dist > WaveModel.ROGUE_SPEED * 5.5 || !HEARD.add(p.getUUID())) continue;
                double off = Math.min(dist, 24);
                p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(Reg.SOUND_ROGUE.get()), SoundSource.WEATHER, p.getX() - s.rogueDirX * off, p.getY() + 3, p.getZ() - s.rogueDirZ * off, 3f, 1f, l.random.nextLong()));
            }
        }
        o.state = s;
        announce(l, d, s);
        StormDanger.tick(l, d);
        // a storm brings its rain and takes it away again; between storms the sky keeps its own weather
        boolean rain = s.storm > 0.2; if (rain ? !l.isRaining() || !l.isThundering() : raining) l.setWeatherParameters(rain ? 0 : 12000, rain ? 1200 : 0, rain, rain); raining = rain;
        sweep(l);
    }

    private static boolean raining;
    /** The wind over a level: a direction that wanders over minutes, with its strength as length (0.35 to 1). It is the same for every ship, also far from our seas. */
    public static Vec3 wind(net.minecraft.world.level.Level l) {
        double t = l.getGameTime() / 20.0, a = 1.9 * Math.sin(t / 410) + 1.3 * Math.sin(t / 173 + 2) + t / 1500, power = 0.55 + 0.2 * Math.sin(t / 97) + 0.25 * (Ocean.of(l).appliesTo(l) ? Ocean.of(l).state.storm : 0);
        return new Vec3(Math.cos(a), 0, Math.sin(a)).scale(power);
    }

    private static final java.util.Set<java.util.UUID> HEARD = new java.util.HashSet<>();

    /** Tells the crew once as a storm builds and once when it has blown over. */
    private static void announce(ServerLevel l, SeaData d, WaveState s) {
        if (naturalStorm(d)) {
            if (d.stormCalled) return;
            d.stormCalled = true;
            if (d.activeTicks - d.stormStart < EOConfig.STORM_RAMP.get() * 20L) say(l, "endlessocean.storm.coming");
        } else if (d.stormCalled && (d.bossStorm || s.storm < 0.1)) { d.stormCalled = false; if (!d.bossStorm) say(l, "endlessocean.storm.passed"); }
    }
    private static void say(ServerLevel l, String key) { for (ServerPlayer p : l.players()) p.displayClientMessage(Component.translatable(key), true); }

    public static void rogue(ServerLevel l, SeaData d, WaveState s, double height) {
        Vec3 c = l.players().isEmpty() ? Vec3.ZERO : l.players().get(l.random.nextInt(l.players().size())).position();
        // it runs through the ships at sea, not through whoever is ashore
        var out = Fleet.of(l).loaded(l).stream().filter(v -> !v.crew.isEmpty() && Ocean.of(l).damping(l, v.at.x, v.at.z) > 0.5).toList(); if (!out.isEmpty()) c = out.get(l.random.nextInt(out.size())).at;
        double a = l.random.nextDouble() * Math.PI * 2;
        s.rogueActive = true; s.rogueDirX = Math.cos(a); s.rogueDirZ = Math.sin(a);
        s.rogueX = c.x - s.rogueDirX * 260; s.rogueZ = c.z - s.rogueDirZ * 260;
        s.rogueHeight = height; s.rogueStart = Ocean.time(l, 0); HEARD.clear();
    }

    /** Spray and noise where water runs over a deck. The drag itself is applied by each player's own game, see DeckWash. */
    private static void sweep(ServerLevel l) {
        if (l.getGameTime() % 6 != 0) return;
        for (ServerPlayer p : l.players()) {
            Vec3 w = DeckWash.flow(l, p);
            if (w == null || w.length() < 0.03) continue;
            Vec3 d = w.normalize();
            l.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH, p.getX() - d.x, p.getY() + 0.4, p.getZ() - d.z, 40, 0.8, 0.3, 0.8, 0.4);
            l.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.WEATHER, 0.7f, 0.7f);
        }
    }

    /** Share of the body the incoming water can reach: three rays traced upstream against real blocks. */
    public static double exposure(net.minecraft.world.level.Level l, net.minecraft.world.entity.player.Player p, double dx, double dz) {
        int open = 0;
        for (double h : new double[]{0.25, 0.9, 1.45}) {
            Vec3 a = new Vec3(p.getX(), p.getY() + h, p.getZ());
            if (l.clip(new ClipContext(a, a.add(-dx * 7, 0.4, -dz * 7), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) open++;
        }
        return open / 3.0;
    }
}
