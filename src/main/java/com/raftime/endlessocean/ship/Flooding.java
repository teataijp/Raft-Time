package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.SailBlockEntity;
import com.raftime.endlessocean.ocean.Ocean;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Water in the hold: in through holes below the water line, out again once they are closed, and the end of a ship that takes too much. */
public final class Flooding {
    private Flooding() {}
    private static final int STEP = 5;

    /** Called when hull blocks went or came. Decides which missing blocks are holes, and which holes have been closed. */
    static void hullChanged(ServerLevel l, Vessel v, ServerSubLevel s, long[] gone) {
        if (v.kind == Vessel.Kind.DERELICT) return;
        for (long h : v.holes.toLongArray()) { BlockState b = l.getBlockState(BlockPos.of(h)); if (b.blocksMotion()) v.holes.remove(h); }
        // every missing block is first taken for a hole; those that make no difference to the hold are forgotten
        int known = v.holes.size(); for (long g : gone) if (!l.getBlockState(BlockPos.of(g)).blocksMotion() && v.holes.size() < known + 48) v.holes.add(g);
        if (v.holes.isEmpty()) { Ships.invalidate(s); return; }
        HullProfile.Scan scan = new HullProfile.Scan(s); double whole = scan.with(v.holes).hold;
        for (long h : v.holes.toLongArray()) { v.holes.remove(h); if (whole - scan.with(v.holes).hold >= 0.9) v.holes.add(h); }
        Ships.invalidate(s);
    }

    static void tick(ServerLevel l, Vessel v, ServerSubLevel s) {
        if (v.hull == null) return;
        if (v.sinking) { sink(l, v, s); return; }
        if ((l.getGameTime() + v.id.hashCode()) % STEP != 0) return;
        Motion m = v.motion; HullProfile p = Ships.profile(s); double dt = STEP / 20.0, cap = p.hold, in = 0, hx = 0, hz = 0; int open = 0;
        var com = s.getMassTracker().getCenterOfMass(); if (com == null) return;
        double inside = Float.isNaN(p.flood) ? -1e9 : p.flood;
        if (cap > 0 && v.kind != Vessel.Kind.DERELICT) {
            for (long h : v.holes) {
                BlockPos b = BlockPos.of(h); Vec3 w = Ships.toWorld(s.logicalPose(), Vec3.atBottomCenterOf(b)); double head = Ocean.of(l).surfaceNear(l, w.x, w.y, w.z) - w.y - 0.15;
                if (head <= 0) continue;
                open++; hx += b.getX() + 0.5 - com.x(); hz += b.getZ() + 0.5 - com.z();
                // the sea keeps working its way in: planks alone would float for ever, and a holed ship is meant to go down
                in += EOConfig.FLOOD_RATE.get() * Math.sqrt(head);
                if (l.getGameTime() % 10 == 0 && inside < b.getY() + 1) l.sendParticles(Ocean.spray(l), w.x, w.y + 0.5, w.z, 10, 0.3, 0.2, 0.3, 0.2);
            }
            // a hull pressed down past its rim fills over the side; one wave passing over does not count
            double over = 0; int n = 0;
            for (int i = 0; i < p.rim.length; i += Math.max(1, p.rim.length / 40)) if (p.bottom[i] != Float.MAX_VALUE && p.rim[i] > p.floor[i]) { Vec3 w = Ships.toWorld(s.logicalPose(), new Vec3(p.minX + i / p.sizeZ + 0.5, p.rim[i], p.minZ + i % p.sizeZ + 0.5)); over += Ocean.of(l).surfaceNear(l, w.x, w.y, w.z) - w.y; n++; }
            v.awash += ((n == 0 ? -1 : over / n) - v.awash) * 0.06; if (v.awash > 0.1) { in += 6 * Math.sqrt(v.awash); open++; }
        } else v.awash += ((Double.isNaN(m.sea) ? -1 : m.sea - s.boundingBox().maxY()) - v.awash) * 0.06; // nothing left above water
        if (in > 0) v.water = Math.min(cap, v.water + in * dt * (EOConfig.FLOODING.get() ? 1 : 0));
        if (open == 0 && v.water > 0) v.water = Math.max(0, v.water - (EOConfig.DRAIN_RATE.get() * (1 + 0.5 * v.crew.size())) * dt);
        v.water = Math.min(v.water, cap); p.flood = p.levelFor(v.water);

        // it gathers on the side the hole is on, and on whichever side already lies lower
        double full = cap <= 0 ? 0 : v.water / cap, lie = 0.45 * (1 - full); var up = Ships.dirToLocal(s.logicalPose(), new Vec3(0, 1, 0));
        m.waterX = v.hull.holdX + (open > 0 ? (hx / Math.max(1, v.holes.size()) - v.hull.holdX) * lie : 0) - up.x * v.hull.beam * lie; m.waterZ = v.hull.holdZ + (open > 0 ? (hz / Math.max(1, v.holes.size()) - v.hull.holdZ) * lie : 0) - up.z * v.hull.beam * lie;
        // shot to pieces: a raft has no hold to fill, but one that lost most of its timber goes down all the same
        double broken = v.lost / Math.max(1, v.lost + v.hull.mass);
        m.soak = Math.max(clamp((full - 0.6) / 0.35), clamp((broken - 0.5) / 0.15));
        if (v.kind != Vessel.Kind.DERELICT && (m.soak >= 1 && (cap <= 0 || full > 0.93 || broken > 0.65) || cap <= 0 && v.awash > 0.8 && !pressed(l, v, s))) founder(l, v, s);
    }
    /** Whether a pirate has run over her: a sound raft comes up again when the other hull has passed. */
    private static boolean pressed(ServerLevel l, Vessel v, ServerSubLevel s) {
        var b = s.boundingBox(); for (Vessel o : Fleet.of(l).near(l, v.at, 60)) { if (o == v || o.kind != Vessel.Kind.GHOST || o.sinking || !(o.sub(l) instanceof ServerSubLevel q)) continue; var c = q.boundingBox(); if (c.minX() < b.maxX() + 1 && c.maxX() > b.minX() - 1 && c.minZ() < b.maxZ() + 1 && c.maxZ() > b.minZ() - 1 && c.maxY() > b.maxY()) return true; } return false;
    }
    private static double clamp(double x) { return Math.max(0, Math.min(1, x)); }

    /** The point of no return. */
    public static void founder(ServerLevel l, Vessel v, ServerSubLevel s) {
        if (v.sinking) return; Graves.abandon(l, v);
        v.sinking = true; v.sinkTicks = 0; v.motion.soak = 1; v.motion.thrust = 0; v.motion.side = 0; v.holding = v.anchorDown = false; Fleet.of(l).setDirty();
        for (BlockPos p : v.sails) if (l.getBlockEntity(p) instanceof SailBlockEntity b) b.setOpen(false);
        if (v.kind == Vessel.Kind.DERELICT) return; // an old hull is put away quietly
        Vec3 w = v.at; l.playSound(null, w.x, w.y, w.z, Reg.SOUND_CRASH.get(), SoundSource.BLOCKS, 4, 0.5f);
        for (ServerPlayer p : l.players()) if (p.distanceToSqr(w) < 96 * 96 || Teams.allied(v.owner, p.getUUID())) p.displayClientMessage(Component.translatable("endlessocean.ship.sinking", Fleet.title(v)), true);
    }

    private static void sink(ServerLevel l, Vessel v, ServerSubLevel s) {
        v.motion.soak = 1; v.water = Math.max(v.water, v.hull.hold); v.sinkTicks++;
        if (v.sinkTicks % 4 == 0) { var b = s.boundingBox(); l.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, v.at.x, b.maxY(), v.at.z, 12, (b.maxX() - b.minX()) / 4, 0.5, (b.maxZ() - b.minZ()) / 4, 0.1); }
        // measured on the hull itself: against the ground the wanted speed never quite comes to rest
        if (v.sinkTicks == 1 || Math.abs(v.at.y - v.lastY) > 0.25) { v.lastY = v.at.y; v.still = 0; } else v.still++;
        // lying still on the bottom for two seconds, or after four minutes wherever it hangs
        if (v.sinkTicks > 60 && v.still > 40 || v.sinkTicks > 4800) Shipyard.settle(l, v, s);
    }
}
