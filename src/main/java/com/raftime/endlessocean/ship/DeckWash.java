package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.Weather;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Water that comes over the side. It only exists while the sea outside the hull, on the side the wave comes from, stands
 * higher than that side of the ship. Both sides can evaluate it; the player's own client applies it.
 */
public final class DeckWash {
    private DeckWash() {}
    /** True on a client whose player is being dragged, which defeats the crouching edge guard. */
    public static boolean localPull;

    // the gust this client was told about; only ever read on the client
    private static float gust, gustX, gustZ; private static long gustAt = Long.MIN_VALUE;
    public static void gust(float strength, float x, float z, long now) { gust = strength; gustX = x; gustZ = z; gustAt = now; }

    /** What drags on this player, in blocks per tick: water on the deck, or on a client the wind of a gust. Null when nothing does. */
    public static Vec3 flow(Level l, Player p) {
        Vec3 w = water(l, p);
        return w != null || !l.isClientSide ? w : wind(l, p);
    }

    /** A gust only leans on people: well under walking pace, and nothing at all for whoever crouches or stands behind something. */
    private static Vec3 wind(Level l, Player p) {
        long t = l.getGameTime() - gustAt;
        if (t < 0 || t > 100 || p.isShiftKeyDown() || p.isSpectator() || !p.isAlive() || p.isInWater() || Ships.under(p) == null) return null;
        double e = t < 40 ? t / 40.0 : (100 - t) / 60.0, exposed = Weather.exposure(l, p, gustX, gustZ);
        return exposed <= 0.01 ? null : new Vec3(gustX, 0, gustZ).scale(0.04 * gust * e * exposed);
    }

    /** Direction the bulk of the swell runs in, as a level unit vector. Null in a dead calm. */
    public static Vec3 heading(WaveState s) {
        double dx = 0, dz = 0;
        for (int i = 0; i < WaveModel.COUNT; i++) { double k = 2 * Math.PI / WaveModel.LENGTH[i], a = WaveModel.amplitude(i, s); dx += a * WaveModel.KX[i] / k; dz += a * WaveModel.KZ[i] / k; }
        double m = Math.hypot(dx, dz);
        return m < 1e-6 ? null : new Vec3(dx / m, 0, dz / m);
    }

    /** Where the sea stands highest against the side it runs at: the hull block there and how far the water is above it. */
    public record Side(net.minecraft.core.BlockPos block, double over) {}
    public static Side side(Ocean o, Level l, SubLevel ship, double y, Vec3 dir) {
        HullProfile h = Ships.profile(ship);
        var b = ship.boundingBox();
        double cx = (b.minX() + b.maxX()) / 2, cz = (b.minZ() + b.maxZ()) / 2, hx = (b.maxX() - b.minX()) / 2, hz = (b.maxZ() - b.minZ()) / 2;
        double wide = Math.abs(dir.z) * hx + Math.abs(dir.x) * hz, deep = Math.min(64, Math.abs(dir.x) * hx + Math.abs(dir.z) * hz + 1);
        Side best = null;
        for (int i = -2; i <= 2; i++) for (double r = deep; r > -deep; r -= 0.5) {
            Vec3 w = new Vec3(cx - dir.z * wide * i * 0.35 - dir.x * r, y, cz + dir.x * wide * i * 0.35 - dir.z * r), c = Ships.toLocal(ship.logicalPose(), w);
            float top = h.topAt(c.x, c.z);
            if (Float.isNaN(top)) continue;
            // a wall one block in from the edge keeps the water out just as well
            Vec3 n = Ships.toLocal(ship.logicalPose(), w.add(dir)); float in = h.topAt(n.x, n.z);
            double rim = Ships.toWorld(ship.logicalPose(), new Vec3(c.x, Float.isNaN(in) ? top : Math.max(top, in), c.z)).y;
            double over = o.surface(l, w.x - dir.x * 1.5, w.z - dir.z * 1.5, 0) - rim;
            if (best == null || over > best.over) best = new Side(net.minecraft.core.BlockPos.containing(c.x, top - 0.5, c.z), over);
            break;
        }
        return best;
    }

    /** Speed of the water around this player in blocks per tick, or null when the deck is dry. */
    private static Vec3 water(Level l, Player p) {
        Ocean o = Ocean.of(l);
        if (!o.appliesTo(l) || p.isSpectator() || p.getAbilities().flying || !p.isAlive()) return null;
        WaveState s = o.state;
        if (s.waveHeight < 2 && !s.rogueActive) return null;
        SubLevel ship = Ships.under(p);
        if (ship == null) return null;
        double t = Ocean.time(l, 0), dx = 0, dz = 0, speed;
        double front = WaveModel.rogueDistance(p.getX(), p.getZ(), t, s);
        if (s.rogueActive && front > -9 && front < 40) { dx = s.rogueDirX; dz = s.rogueDirZ; speed = 0.5; }
        else {
            Vec3 run = heading(s); if (run == null) return null;
            dx = run.x; dz = run.z; speed = Math.min(0.26, 0.1 + 0.02 * (s.waveHeight - 2));
        }
        double over = overtop(o, l, ship, p.position(), dx, dz);
        if (over <= 0.1) return null;
        double exposed = Weather.exposure(l, p, dx, dz);
        return exposed <= 0.01 ? null : new Vec3(dx, 0, dz).scale(speed * Math.min(1, over) * exposed);
    }

    /** How far the wave stands above the ship's side it is about to cross. Zero or less means it stays outside. */
    public static double overtop(Ocean o, Level l, SubLevel ship, Vec3 at, double dx, double dz) {
        HullProfile h = Ships.profile(ship);
        Vec3 edge = null; int gap = 0; double side = -1e9;
        for (double r = 0; r < 48 && gap < 4; r += 0.5) {
            Vec3 w = at.add(-dx * r, 0, -dz * r), c = Ships.toLocal(ship.logicalPose(), w);
            float top = h.topAt(c.x, c.z);
            if (Float.isNaN(top)) { gap++; continue; }
            gap = 0; edge = w;
            // the rail or wall may be a block or two in from the outermost plank
            double y = Ships.toWorld(ship.logicalPose(), new Vec3(c.x, top, c.z)).y;
            side = Math.max(y, side - 0.75);
        }
        if (edge == null) return 0;
        double water = o.surface(l, edge.x - dx * 1.5, edge.z - dz * 1.5, 0);
        return Math.min(water - side, water - at.y);
    }

    /** Speed builds over about a second under moving water and drains away again once it has passed. */
    public static Vec3 carry(Vec3 now, Vec3 water) {
        Vec3 v = water == null ? now.scale(0.9) : now.add(water.subtract(now).scale(0.08));
        return v.lengthSqr() < 1e-5 ? Vec3.ZERO : v;
    }
}
