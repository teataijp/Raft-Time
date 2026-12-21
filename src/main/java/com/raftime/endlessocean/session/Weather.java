package com.raftime.endlessocean.session;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;

/** Schedules calm seas, natural storms, rogue waves and the boss storm, all on the active-play clock. */
public final class Weather {
    private Weather() {}

    public static void schedule(AdventureData d, RandomSource r) {
        d.nextStorm = d.activeTicks + Mth.nextInt(r, EOConfig.STORM_MIN.get(), Math.max(EOConfig.STORM_MIN.get(), EOConfig.STORM_MAX.get())) * 1200L;
        d.setDirty();
    }

    public static void begin(AdventureData d, RandomSource r) {
        d.stormStart = d.activeTicks;
        d.stormPeak = Mth.nextInt(r, EOConfig.PEAK_MIN.get(), Math.max(EOConfig.PEAK_MIN.get(), EOConfig.PEAK_MAX.get())) * 20;
        d.stormHeight = Mth.nextDouble(r, EOConfig.STORM_WAVE_MIN.get(), Math.max(EOConfig.STORM_WAVE_MIN.get(), EOConfig.STORM_WAVE_MAX.get()));
        d.rogueAt = r.nextDouble() < EOConfig.ROGUE_CHANCE.get() ? d.stormStart + EOConfig.STORM_RAMP.get() * 20L + d.stormPeak / 3 + r.nextInt(Math.max(1, d.stormPeak / 3)) : -1;
        d.setDirty();
    }

    public static void end(AdventureData d, RandomSource r) { d.stormStart = -1; d.bossStorm = false; d.rogueAt = -1; schedule(d, r); }

    public static boolean naturalStorm(AdventureData d) { return d.stormStart >= 0 && !d.bossStorm; }

    /** Storm strength from the schedule, 0 to 1. */
    public static double target(AdventureData d) {
        if (d.bossStorm) return 1;
        if (d.stormStart < 0) return 0;
        double t = d.activeTicks - d.stormStart, ramp = EOConfig.STORM_RAMP.get() * 20.0;
        if (t < ramp) return smooth(t / ramp);
        if (t < ramp + d.stormPeak) return 1;
        return smooth(1 - (t - ramp - d.stormPeak) / ramp);
    }
    private static double smooth(double x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }

    public static void tick(ServerLevel l, AdventureData d) {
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
        double height = Mth.lerp(s.storm, calm, d.bossStorm ? Mth.lerp(0.4, EOConfig.STORM_WAVE_MIN.get(), EOConfig.STORM_WAVE_MAX.get()) : d.stormHeight);
        s.waveHeight += Mth.clamp(height - s.waveHeight, -0.02, 0.02);
        // currents turn slowly with position in time and strengthen with the weather
        double a = Math.sin(d.activeTicks / 24000.0 * 1.7) * 2.4 + d.spawnX * 0.001, c = 0.25 + 0.35 * (0.5 + 0.5 * Math.sin(d.activeTicks / 9000.0)) + 0.9 * s.storm;
        s.currentX = Math.cos(a) * c; s.currentZ = Math.sin(a) * c;

        if (d.rogueAt > 0 && d.activeTicks >= d.rogueAt && naturalStorm(d) && !s.rogueActive) { d.rogueAt = -1; rogue(l, d, s, Mth.nextDouble(r, EOConfig.ROGUE_MIN.get(), EOConfig.ROGUE_MAX.get())); }
        double t = Ocean.time(l, 0);
        if (s.rogueActive) {
            if (d.bossStorm || (t - s.rogueStart) * WaveModel.ROGUE_SPEED > WaveModel.ROGUE_TRAVEL || t < s.rogueStart) s.rogueActive = false;
            else if (l.getGameTime() % 30 == 0) for (ServerPlayer p : l.players()) {
                double dist = WaveModel.rogueDistance(p.getX(), p.getZ(), t, s);
                if (dist > -30 && dist < 240) l.playSound(null, p.getX() - s.rogueDirX * Math.min(dist, 30), p.getY(), p.getZ() - s.rogueDirZ * Math.min(dist, 30), Reg.SOUND_ROGUE.get(), SoundSource.WEATHER, (float) Mth.clamp(2.4 - dist / 110, 0.35, 2.4), 0.8f);
            }
        }
        o.state = s;
        boolean rain = s.storm > 0.2;
        if (rain != l.isRaining()) l.setWeatherParameters(rain ? 0 : 1_000_000, rain ? 1_000_000 : 0, rain, rain);
        if (l.getGameTime() % 1 == 0) sweep(l, o);
    }

    public static void rogue(ServerLevel l, AdventureData d, WaveState s, double height) {
        Vec3 c = d.shipId != null && Ships.byId(l, d.shipId) != null ? Ships.worldCenter(l, d.corePos) : l.players().isEmpty() ? Vec3.ZERO : l.players().get(0).position();
        double a = l.random.nextDouble() * Math.PI * 2;
        s.rogueActive = true; s.rogueDirX = Math.cos(a); s.rogueDirZ = Math.sin(a);
        s.rogueX = c.x - s.rogueDirX * 260; s.rogueZ = c.z - s.rogueDirZ * 260;
        s.rogueHeight = height; s.rogueStart = Ocean.time(l, 0);
    }

    /** Big water carries exposed players off the deck. Crouching does not help; standing behind something solid does. */
    private static void sweep(ServerLevel l, Ocean o) {
        WaveState s = o.state;
        if (s.waveHeight < 2 && !s.rogueActive) return;
        double t = Ocean.time(l, 0);
        for (ServerPlayer p : l.players()) {
            if (p.isSpectator() || p.getAbilities().flying || !p.isAlive() || Ships.under(p) == null) continue;
            double rogue = WaveModel.rogueOffset(p.getX(), p.getZ(), t, s);
            double swell = WaveModel.offset(p.getX(), p.getZ(), t, s) - rogue;
            // how far the feet stand above the water the hull is riding on
            double freeboard = p.getY() - o.surface(l, p.getX(), p.getZ(), 0);
            double force = 0, dx = 0, dz = 0;
            double front = WaveModel.rogueDistance(p.getX(), p.getZ(), t, s);
            if (rogue > 2 && front > -4 && front < 9 && freeboard < s.rogueHeight * 0.75) { force = 0.42 * Math.min(1, rogue / 5); dx = s.rogueDirX; dz = s.rogueDirZ; }
            else if (swell > s.waveHeight * 0.36 && freeboard < s.waveHeight * 0.45) {
                double[] v = WaveModel.orbital(p.getX(), p.getZ(), t, s);
                double m = Math.hypot(v[0], v[1]);
                if (m > 0.8) { force = Mth.clamp((s.waveHeight - 2) * 0.05, 0, 0.2); dx = v[0] / m; dz = v[1] / m; }
            }
            if (force <= 0) continue;
            double e = exposure(l, p, dx, dz);
            if (e <= 0.01) continue;
            force *= e;
            Vec3 m = p.getDeltaMovement();
            double along = m.x * dx + m.z * dz;
            if (along < force * 3) {
                // a little lift defeats the crouch edge guard
                p.setDeltaMovement(m.x + dx * force, Math.max(m.y, 0.12), m.z + dz * force);
                p.hurtMarked = true;
            }
            if (p.tickCount % 6 == 0) {
                l.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH, p.getX() - dx, p.getY() + 0.8, p.getZ() - dz, 50, 0.6, 0.6, 0.6, 0.5);
                l.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.WEATHER, 0.8f, 0.7f);
            }
        }
    }

    /** Share of the body the incoming water can reach: three rays traced upstream against real blocks. */
    public static double exposure(ServerLevel l, ServerPlayer p, double dx, double dz) {
        int open = 0;
        for (double h : new double[]{0.25, 0.9, 1.45}) {
            Vec3 a = new Vec3(p.getX(), p.getY() + h, p.getZ());
            if (l.clip(new ClipContext(a, a.add(-dx * 7, 0.4, -dz * 7), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) open++;
        }
        return open / 3.0;
    }
}
