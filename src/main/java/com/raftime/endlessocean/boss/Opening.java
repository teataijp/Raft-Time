package com.raftime.endlessocean.boss;

import com.mojang.logging.LogUtils;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.session.SeaData;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

/**
 * How the guardian of the End temple shows itself: the sea darkens and rumbles, something huge passes under the hull, then it bursts out of the water
 * beside the ship, flies across the bow and falls back with a wave that rocks everybody and hurts nobody. The way of the leap is chosen in the real sea, clear of land and of every ship.
 */
final class Opening {
    private Opening() {}
    static final int SIGNS = 110, FLIGHT = 72; private static final double SPAN = 38;
    private record Way(Vec3 a, Vec3 b) {}
    /** Keeps the place of the leap alive for as long as it takes. */
    private static final TicketType<ChunkPos> TICKET = TicketType.create("endlessocean_leap", Comparator.comparingLong(ChunkPos::toLong), 400);
    private static UUID hero, ship; private static Way way; private static Vec3 last, launch, wave, drift = Vec3.ZERO; private static int t, late, ripple; private static double side = 1; private static long told;

    static void clear() { hero = ship = null; way = null; last = launch = wave = null; drift = Vec3.ZERO; t = late = ripple = 0; }

    /** Where those it came for were last. */
    static Vec3 beside() { return last; }
    static boolean flying() { return launch != null; }
    /** Looks for a place near somebody and starts. False without room for it in the loaded sea around them. */
    static boolean begin(ServerLevel l, ServerPlayer p, double wide, double tall) {
        Vessel v = Fleet.under(p); Way w = way(l, p, v, wide, 5); if (w == null) { if (l.getGameTime() - told > 1200) { told = l.getGameTime(); LogUtils.getLogger().info("The guardian of the End temple finds no deep water near {} yet", p.blockPosition()); } return false; }
        clear(); hero = p.getUUID(); ship = v == null ? null : v.id; way = w; side = l.random.nextBoolean() ? 1 : -1; ChunkPos c = new ChunkPos(net.minecraft.core.BlockPos.containing(w.a.lerp(w.b, .5))); l.getChunkSource().addRegionTicket(TICKET, c, 6, c); return true;
    }
    /** Has the sea ahead of somebody made before they need it. */
    static void prepare(ServerLevel l, ServerPlayer p) { Vessel v = Fleet.under(p); Vec3 at = v == null ? p.position() : p.position().add(new Vec3(v.motion.vx, 0, v.motion.vz).scale(6)); ChunkPos c = new ChunkPos(net.minecraft.core.BlockPos.containing(at)); l.getChunkSource().addRegionTicket(TICKET, c, 6, c); }
    /** Whether that place is in the world yet. A fast ship can be ahead of it, and beyond its edge the animal would vanish. */
    private static boolean lives(ServerLevel l, Vec3 p) { return l.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(p)); }

    // ---------------------------------------------------------------- where

    /** Across the bow if there is room, else alongside, else anywhere around, else on one spot. lead: seconds until it lands. */
    private static Way way(ServerLevel l, ServerPlayer p, Vessel v, double wide, double lead) {
        ServerSubLevel s = v == null ? null : v.sub(l); Vec3 c = p.position(), f, run = Vec3.ZERO; double len = 1, beam = 1;
        if (s != null) { HullProfile h = Ships.profile(s); len = Math.max(h.sizeX, h.sizeZ) / 2.; beam = Math.min(h.sizeX, h.sizeZ) / 2.; c = Encounter.core(l, s); f = new Vec3(Math.sin(v.yaw), 0, Math.cos(v.yaw)); run = new Vec3(v.motion.vx, 0, v.motion.vz).scale(lead); }
        else { double y = Math.toRadians(p.getYRot()); f = new Vec3(-Math.sin(y), 0, Math.cos(y)); }
        Vec3 r = new Vec3(-f.z, 0, f.x); double w = 4.5 + wide;
        for (int deep : Waters.DEPTHS) { // first of all ahead and to one side, coming across the bow: that is where whoever steers is looking, from the deck and from above
            for (int k = -1; k < 2; k += 2) { Vec3 o = r.scale(k * side); Way q = way(l, c.add(f.scale(len + 9 + w)).add(o.scale(beam + 6)), o.scale(-.8).add(f.scale(.6)), run, w, deep); if (q != null) return q; }
            for (int k = -1; k < 2; k += 2) { Way q = way(l, c.add(f.scale(len + 13 + w)), r.scale(k * side), run, w, deep); if (q != null) return q; }
            for (int k = -1; k < 2; k += 2) { Way q = way(l, c.add(r.scale(k * side * (beam + 11 + w))).add(f.scale(5)), f, run, w, deep); if (q != null) return q; }
            for (double d = len + 14 + w; d < len + 50; d += 8) for (int i = 0; i < 16; i++) { double a = i * Math.PI / 8; Vec3 u = new Vec3(Math.cos(a), 0, Math.sin(a)); Way q = way(l, c.add(u.scale(d)), new Vec3(-u.z, 0, u.x), run, w, deep); if (q != null) return q; }
        }
        Vec3 q = Waters.find(l, c, len + 20, len + 80, 9); return q == null || !lives(l, q) ? null : new Way(q, q.add(r.scale(4)));
    }
    private static Way way(ServerLevel l, Vec3 m, Vec3 u, Vec3 run, double w, int deep) {
        Vec3 a = new Vec3(m.x - u.x * SPAN / 2, Waters.SEA - 1, m.z - u.z * SPAN / 2), b = new Vec3(m.x + u.x * SPAN / 2, Waters.SEA - 1, m.z + u.z * SPAN / 2);
        return Waters.least(l, a.x, a.z, 7) >= deep && Waters.least(l, b.x, b.z, 9) >= deep && Waters.least(l, b.x + run.x, b.z + run.z, 9) >= deep && Waters.open(l, a, b.add(run), 6) && lives(l, a) && lives(l, b) && lives(l, b.add(run)) && Waters.clear(l, a, b, w + 5) ? new Way(a, b) : null;
    }

    // ---------------------------------------------------------------- what happens

    /** One tick of it. True once it is back in the water and the fight is on, null if it cannot go on. */
    static Boolean tick(ServerLevel l, SeaData d, Mob b) {
        if (way == null) return null; ServerPlayer p = hero == null ? null : l.getServer().getPlayerList().getPlayer(hero); Vessel v = Fleet.of(l).get(ship); ServerSubLevel s = v == null ? null : v.sub(l);
        Vec3 c = s != null ? Encounter.core(l, s) : p != null && p.level() == l ? p.position() : last != null ? last : way.a; last = c; double tall = Encounter.tall(b), high = b.getBbHeight(); t++;
        b.setNoAi(true); b.setInvulnerable(true); b.noPhysics = true; b.fallDistance = 0; b.setSilent(true);
        if (launch == null) {
            if (t == 1) for (ServerPlayer q : l.players()) if (q.position().distanceTo(c) < 260) { PacketDistributor.sendToPlayer(q, new TempleStorm.Gloom(SIGNS - 25)); Temple.say(q, "endlessocean.temple.stirs", "Something huge moves beneath the waves"); }
            if (t % 34 == 2) l.playSound(null, c.x, 50, c.z, Reg.SOUND_BOSS_CALL.get(), SoundSource.HOSTILE, 5, .5f + .06f * (t / 34)); if (t % 28 == 12) l.playSound(null, c.x, 55, c.z, Reg.SOUND_THUNDER_MID.get(), SoundSource.HOSTILE, 1.6f, .5f);
            // under the hull from the far side, then round to where it will rise; round the ship if there is no room below her
            double keel = s != null ? Math.min(Waters.SEA - 2, s.boundingBox().minY()) : Waters.SEA - 3, k = Math.min(1, t / (double) SIGNS); Vec3 far = c.subtract(way.a).multiply(1, 0, 1); far = far.lengthSqr() < 1 ? new Vec3(1, 0, 0) : far.normalize();
            Vec3 q = k < .7 ? c.add(far.scale(Mth.lerp(k / .7, 44, -14))) : c.add(far.scale(-14)).lerp(way.a, ease((k - .7) / .3)); double under = keel - 2.5 - high, y = Math.min(under, Waters.SEA - 5 - high) - (k > .7 ? 6 * (k - .7) / .3 : 0), bed = Waters.SEA - Waters.least(l, q.x, q.z, 3) + 1;
            if (bed > y && q.subtract(c).horizontalDistance() < 26) { q = c.add(new Vec3(-far.z, 0, far.x).scale(26 + Encounter.wide(b))).add(far.scale(Mth.lerp(Math.min(1, k / .7), 40, -14))); bed = Waters.SEA - Waters.least(l, q.x, q.z, 3) + 1; }
            if (lives(l, q)) Encounter.place(b, new Vec3(q.x, Math.max(bed, y), q.z)); if (t % 2 == 0) Encounter.bubbles(l, new Vec3(q.x, 0, q.z), 16); if (k > .7 && t % 2 == 1) Encounter.bubbles(l, way.a, 26);
            if (s != null && t % 22 == 0) ShipPhysics.push(v, 0, .25, 0, (l.random.nextDouble() - .5) * .12, 0, (l.random.nextDouble() - .5) * .12); // she trembles
            if (t < SIGNS) return false;
            Way now = p != null ? way(l, p, v, Encounter.wide(b), FLIGHT / 20.) : way; if (now == null) { if (late >= 100 && way.a.distanceTo(c) < 90 && Waters.clear(l, way.a, way.b, 8)) now = way; else if ((late += 5) < 600) { if (late % 100 == 5) { StringBuilder o = new StringBuilder(); for (int i = 0; i < 8; i++) for (int r = 20; r < 90; r += 20) o.append(Waters.depth(l, c.x + Math.cos(i * .785) * r, c.z + Math.sin(i * .785) * r)).append(r > 70 ? " | " : " "); LogUtils.getLogger().info("The guardian waits for room beside {}, {} blocks a second, sea around: {}", c, v == null ? 0 : Math.hypot(v.motion.vx, v.motion.vz), o); } t = SIGNS - 5; return false; } else { LogUtils.getLogger().info("The guardian of the End temple found no room to leap near {}", c); return null; } }
            way = now; launch = c; t = 0; d.portalPos = way.a; d.exitPos = way.b; d.setDirty(); com.raftime.endlessocean.session.Battles.leviathanLeaps(l, FLIGHT); Encounter.splash(l, way.a, 15); jets(l, new Vec3(way.a.x, Waters.SEA, way.a.z), 90, 5, 1.1); l.playSound(null, way.a.x, Waters.SEA, way.a.z, Reg.SOUND_WAVE_BREAK.get(), SoundSource.HOSTILE, 5, .7f); return false;
        }
        // it keeps pace with her, so a ship under way does not run into it, for as long as that leads over deep water
        Vec3 run = c.subtract(launch).multiply(1, 0, 1); if (run.length() < 60 && Waters.least(l, way.b.x + run.x, way.b.z + run.z, 7) >= Waters.DEPTHS[2] && lives(l, way.b.add(run))) drift = run;
        double k = Math.min(1, t / (double) FLIGHT), y0 = Waters.SEA - 9 - tall; Vec3 q = way.a.lerp(way.b, k).add(drift); Encounter.place(b, new Vec3(q.x, y0 + 4 * (26 + 2 * tall) * k * (1 - k), q.z));
        // water pours off it and a pale light clings to it, so it reads against a black sky; at its highest a bolt far behind shows the whole of it
        if (b.getY() > Waters.SEA - high) { double wide = 2 + Encounter.wide(b); Vec3 m = b.position().add(0, high * .4, 0); Encounter.spray(l, ParticleTypes.FALLING_WATER, m, 40, wide, high * .4, wide, 0); Encounter.spray(l, ParticleTypes.CLOUD, m, 5, wide, high * .3, wide, .03); Encounter.spray(l, ParticleTypes.GLOW, m, 7, wide, high * .4, wide, .02); if (t % 2 == 0) Encounter.spray(l, ParticleTypes.END_ROD, m, 3, wide, high * .4, wide, .02); }
        if (t < 26 && t % 3 == 0) jets(l, new Vec3(way.a.x + drift.x, Waters.SEA, way.a.z + drift.z), 16, 4, .8);
        if (t == FLIGHT * 2 / 5) { Vec3 u = q.subtract(c).multiply(1, 0, 1).normalize(), at = q.add(u.scale(70)); LightningBolt e = EntityType.LIGHTNING_BOLT.create(l); if (e != null) { e.moveTo(at.x, Waters.SEA, at.z); e.setVisualOnly(true); l.addFreshEntity(e); } }
        if (t < FLIGHT) return false;
        land(l, d, b, q); return true;
    }
    /** Water thrown up in a crown around a point, as high as a mast for a strength of 1. */
    private static void jets(ServerLevel l, Vec3 p, int n, double r, double up) { for (int i = 0; i < n; i++) { double a = l.random.nextDouble() * Math.PI * 2, x = Math.cos(a), z = Math.sin(a), q = r * (.4 + .6 * l.random.nextDouble()), v = up * (.4 + .7 * l.random.nextDouble()); Encounter.spray(l, i % 3 == 0 ? ParticleTypes.POOF : ParticleTypes.CLOUD, new Vec3(p.x + x * q, p.y + .5, p.z + z * q), 0, x * .28 * up, v, z * .28 * up, 1); } }
    private static double ease(double x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }

    private static void land(ServerLevel l, SeaData d, Mob b, Vec3 at) {
        wave = new Vec3(at.x, Waters.SEA, at.z); d.exitPos = new Vec3(at.x, Waters.SEA - 1, at.z); Encounter.splash(l, wave, 18); Encounter.splash(l, wave, 8); jets(l, wave, 170, 8, 1.5); ripple = 1; way = null;
        for (Vessel v : Fleet.of(l).loaded(l)) { Vec3 u = v.at.subtract(wave).multiply(1, 0, 1); double m = u.length(), k = 1 - m / 90; if (k <= 0 || m < 1) continue; u = u.scale(1 / m); k = .35 + .65 * k; ShipPhysics.push(v, u.x * 2 * k, 1.1 * k, u.z * 2 * k, u.z * .55 * k, 0, -u.x * .55 * k); }
        for (ServerPlayer p : l.players()) { Vec3 u = p.position().subtract(wave).multiply(1, 0, 1); double m = u.length(); if (m > 45 || m < .1 || !p.isInWater() || Ships.under(p) != null) continue; u = u.scale(1 / m); p.push(u.x * .7, .3, u.z * .7); p.hurtMarked = true; }
    }
    /** What follows the fall: the ring of the wave, then the roar with which the fight begins. */
    static void after(ServerLevel l, Mob b) {
        if (ripple == 0 || wave == null) return; int n = ripple++;
        if (n < 46 && n % 2 == 0) { double r = 6 + n * 1.1; int c = (int) (10 + r); for (int i = 0; i < c; i++) { double a = i * Math.PI * 2 / c; Vec3 p = new Vec3(wave.x + Math.cos(a) * r, 0, wave.z + Math.sin(a) * r); if (Waters.depth(l, p.x, p.z) > 0) Encounter.foam(l, p, 3); } }
        if (n == 14) { for (ServerPlayer p : l.players()) if (p.position().distanceTo(wave) < 300) { l.playSound(null, p.blockPosition(), Reg.SOUND_ROAR.get(), SoundSource.HOSTILE, 5, .6f); Temple.say(p, "endlessocean.temple.wakes", "The guardian of the temple wakes"); } bar(b, true); }
        if (n > 46) ripple = 0;
    }

    /** Its health bar belongs to the fight. The bar is Cataclysm's own; without a way to it, it is simply there from the start. */
    static void bar(Mob b, boolean on) { try { for (Class<?> c = b.getClass(); c != null; c = c.getSuperclass()) for (var f : c.getDeclaredFields()) if (ServerBossEvent.class.isAssignableFrom(f.getType())) { f.setAccessible(true); if (f.get(b) instanceof ServerBossEvent e) e.setVisible(on); } } catch (ReflectiveOperationException | RuntimeException x) { LogUtils.getLogger().warn("The guardian's bar shows early: {}", x.toString()); } }
}
