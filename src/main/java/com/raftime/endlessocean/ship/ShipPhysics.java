package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.ocean.Ocean;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.neoforge.event.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.*;

import java.lang.Math;

/**
 * Hands the forces of Motion to Sable. Motion owns the velocity of a hull and Sable resolves contacts: whatever a step leaves
 * different from what was asked for was a shore, a dock or another ship, and is taken over with the momentum it carried.
 * Sable also floats and slows every structure in flat water by itself; that share is worked out here and taken back.
 */
public final class ShipPhysics {
    private ShipPhysics() {}

    public static void onPhysics(ForgeSablePrePhysicsTickEvent e) {
        ServerLevel level = e.getPhysicsSystem().getLevel(); if (!Fleet.ready(level)) return;
        long began = System.nanoTime();
        for (Vessel v : Fleet.of(level).all()) { ServerSubLevel s = v.building ? null : v.sub(level); if (s != null) step(level, v, s, e.getPhysicsSystem().getPhysicsHandle(s), e.getTimeStep()); }
        Fleet.spent(System.nanoTime() - began);
    }
    public static void afterPhysics(ForgeSablePostPhysicsTickEvent e) {
        ServerLevel level = e.getPhysicsSystem().getLevel(); if (!Fleet.ready(level)) return;
        for (Vessel v : Fleet.of(level).all()) if (v.stirred) { ServerSubLevel s = v.sub(level); if (s == null) continue; RigidBodyHandle h = e.getPhysicsSystem().getPhysicsHandle(s); h.getLinearVelocity(v.after); h.getAngularVelocity(v.afterSpin); }
    }

    /** A push from outside in blocks per second: recoil, a gust, a blow. */
    public static void shove(Vessel v, double x, double z, double spin) { push(v, x, 0, z, 0, spin, 0); }
    /** The same as an impulse at a point of the world, felt by weight: a raft jumps, a galleon shrugs. */
    public static void impulse(Vessel v, Vec3 at, Vec3 j) {
        Motion.Hull h = v.hull; if (h == null) return; Vec3 r = at.subtract(v.at); double m = h.mass + v.water;
        push(v, j.x / m, 0, j.z / m, Motion.clamp((r.y * j.z - r.z * j.y) / (h.ix * 2 + 4), 0.25), Motion.clamp((r.z * j.x - r.x * j.z) / (h.iy * 2 + 4), 0.3), Motion.clamp((r.x * j.y - r.y * j.x) / (h.iz * 2 + 4), 0.25));
    }
    /** Every change from outside goes through here and is noted, or the next step would take it for a collision, undo it and damage the hull. */
    public static void push(Vessel v, double x, double y, double z, double wx, double wy, double wz) {
        Motion m = v.motion; m.vx += x; m.vy += y; m.vz += z; m.wx += wx; m.wy += wy; m.wz += wz; v.pushed.add(x, y, z); v.spun.add(wx, wy, wz);
    }

    /** Standing currents and winds that push every ship: an acceleration in blocks per second squared by position, zero nearly everywhere. */
    public interface Field { Vec3 at(ServerLevel l, double x, double z); }
    private static final java.util.List<Field> FIELDS = new java.util.concurrent.CopyOnWriteArrayList<>();
    public static void addField(Field f) { FIELDS.add(f); }

    /** Changes the speed of any structure by this much, ship or not. */
    public static void push(ServerSubLevel s, Vec3 dv) {
        Vessel v = Fleet.of(s); if (v != null) { push(v, dv.x, dv.y, dv.z, 0, 0, 0); return; }
        RigidBodyHandle h = RigidBodyHandle.of(s); if (h != null && h.isValid()) h.addLinearAndAngularVelocity(new Vector3d(dv.x, dv.y, dv.z), new Vector3d());
    }

    /**
     * People and animals on deck are only alive where the world around them is loaded and ticking. Where the game cannot make the sea
     * fast enough, a ship would sail out from under them. So the way ahead is asked for early, and a ship with somebody aboard waits at its edge.
     */
    private static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> WAY = net.minecraft.server.level.TicketType.create("endlessocean_way", java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 60);
    /** Switched off only by the test that shows what happens without it. */
    public static boolean waits = true;
    /** The same for a ship whose papers were taken out at speed, see papers, and for the breadth of the lane, see haste. */
    public static boolean fades = true;

    /** Once a tick for ships under way. Keeps v.edge at how much of her speed the loaded world allows, 0 to 1. */
    static void lookout(ServerLevel l, Vessel v, ServerSubLevel s) {
        double speed = Math.hypot(v.motion.vx, v.motion.vz); v.edge = 1; v.fading = fades && papers(v) && speed > v.own + .3; boolean fast = papers(v), fading = fast && v.motion.quick <= PAPER; double pace = fast ? Math.min(speed, v.own) : speed; v.soft = v.shore = 1e9; v.open = 1; aground(l, v, s, speed);
        if (!v.asleep.isEmpty()) { sleepers(l, v, s, true); v.riders = Math.max(v.riders, v.asleep.size()); } if (!waits || v.emptyTicks > 0 && v.riders == 0 || speed < 0.3 && v.power <= 0 && v.wasReady) return;
        // at rest under sail she is about to move the way her bow points
        double ux = speed < 0.3 ? Math.sin(v.yaw) : v.motion.vx / speed, uz = speed < 0.3 ? Math.cos(v.yaw) : v.motion.vz / speed; var b = s.boundingBox(); double hx = (b.maxX() - b.minX()) / 2, hz = (b.maxZ() - b.minZ()) / 2, cx = b.minX() + hx, cz = b.minZ() + hz, bow = Math.abs(ux) * hx + Math.abs(uz) * hz;
        // the way of the next eight seconds is asked for first, in a narrow lane: every ticket makes work around it
        if ((!fast || fading /* the ordinary rule asks for wider sea, and takes over soon */) && (l.getGameTime() + v.id.hashCode()) % 20 == 0) for (double d = 0; d <= bow + Math.max(4, speed) * 8; d += 32) { var c = new net.minecraft.world.level.ChunkPos(BlockPos.containing(cx + ux * d, 0, cz + uz * d)); l.getChunkSource().addRegionTicket(WAY, c, 3, c); }
        // the ground under the hull itself, and as far ahead as she needs to lose her way
        v.lenient = false; boolean here = true; if (fast) here = afloat(l, v, s); else for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) here &= alive(l, v, cx + hx * i, cz + hz * k);
        sleepers(l, v, s, here); double free = 0, most = pace + 2; if (here) while (free < most && alive(l, v, cx + ux * (bow + free + 2), cz + uz * (bow + free + 2))) free += 2;
        v.wasReady = here; v.edge = here ? Math.min(1, free / most) : 0;
        v.waiting = v.edge <= 0 ? v.waiting + 1 : v.lenient ? 60 : 0; if (v.waiting % 60 == 40) for (var p : v.crew) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("endlessocean.ship.waiting"), true);
        if (fast) haste(l, v, s, speed, here);
    }
    /**
     * Where the world under her is there but not yet awake, a ship waits for the creatures on her deck. They hang where they were, though, and she goes on rising and falling: after one high wave they were no longer over
     * her deck, nobody was counted aboard, and she sailed off without them. So whoever sleeps on her deck goes up and down with it, and is counted until awake again.
     */
    private static void sleepers(ServerLevel l, Vessel v, ServerSubLevel s, boolean here) {
        if (v.kind != Vessel.Kind.CREWED || here && v.asleep.isEmpty()) return; var pose = s.logicalPose();
        v.asleep.entrySet().removeIf(e -> { var m = e.getKey(); if (m.isRemoved() || m.level() != l || m.isPassenger()) return true; Vec3 w = Ships.toWorld(pose, e.getValue()); m.setPos(w.x, w.y, w.z); m.setDeltaMovement(Vec3.ZERO); m.fallDistance = 0; return l.isPositionEntityTicking(m.blockPosition()); });
        if (here) return; var b = s.boundingBox();
        for (var m : l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY() + 2, b.maxZ()), m -> !(m instanceof net.minecraft.world.entity.player.Player) && !m.isPassenger() && !v.asleep.containsKey(m) && !l.isPositionEntityTicking(m.blockPosition()) && Ships.under(m) == s)) v.asleep.put(m, Ships.toLocal(pose, m.position()));
        v.riders = Math.max(v.riders, v.asleep.size());
    }
    /** For the test: why a ship with papers found no living ground under her. */
    public static String gap = "";
    /** Whether the ground under the hull itself is alive. The box around a leaning ship also spans her mast heads, some blocks further out than the way ahead is looked at, and she could stop dead at speed for them. */
    private static boolean afloat(ServerLevel l, Vessel v, ServerSubLevel s) {
        var pose = s.logicalPose(); var b = s.getPlot().getBoundingBox(); double hx = (b.maxX() - b.minX() + 1) / 2.0, hz = (b.maxZ() - b.minZ() + 1) / 2.0, lie = heading(pose, Direction.SOUTH), fx = Math.sin(lie), fz = Math.cos(lie); Vec3 c = Ships.toWorld(pose, new Vec3(b.minX() + hx, b.minY(), b.minZ() + hz));
        for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) {
            double x = c.x + fz * hx * i + fx * hz * k, z = c.z - fx * hx * i + fz * hz * k; if (alive(l, v, x, z)) continue;
            if (v.wasReady) gap = "beam " + i + " length " + k + " at " + (int) x + " " + (int) z + ", " + v.free + " blocks free the tick before";
            return false;
        }
        return true;
    }
    /** How quickly she gives up what papers add, in blocks per second every second. */
    private static final double EASE = 6;
    /**
     * Only for ships with speed papers: before the end of the loaded world, and before a shore she would touch, what the papers add comes off her in time. Never more than that: her own speed,
     * the one she would have without papers (v.own), is the floor, and from there on she is an ordinary ship and the rules above hold. Only a shore right ahead may slow her further,
     * and sea that is made more slowly than she sails: there she keeps the pace at which it comes (settle) instead of running up to its end and waiting, again and again.
     */
    private static void haste(ServerLevel l, Vessel v, ServerSubLevel s, double speed, boolean here) {
        if (v.power > 0 && v.hull != null) v.own = Math.max(1, Motion.cruise(v.hull.blocks(v.water), v.power)); double own = v.own;
        // at rest under sail she is about to move the way her bow points
        double way = speed < 0.3 ? v.yaw : Math.atan2(v.motion.vx, v.motion.vz); var pose = s.logicalPose(); var b = s.getPlot().getBoundingBox(); double hx = (b.maxX() - b.minX() + 1) / 2.0, hz = (b.maxZ() - b.minZ() + 1) / 2.0;
        Vec3 c = Ships.toWorld(pose, new Vec3(b.minX() + hx, b.minY(), b.minZ() + hz)); double lie = heading(pose, Direction.SOUTH), fx = Math.sin(lie), fz = Math.cos(lie), off = way - lie, bow = Math.abs(Math.cos(off)) * hz + Math.abs(Math.sin(off)) * hx, side = Math.abs(Math.cos(off)) * hx + Math.abs(Math.sin(off)) * hz;
        // she sails the bend she is in: this much of a turn with every block, half a circle at most
        double bend = speed < 0.3 ? 0 : Math.max(-.1, Math.min(.1, v.motion.wy / Math.max(4, speed)));
        // the way of the next eight seconds is asked for first, in a narrow lane: every ticket makes work around it. A fast ship swings far in a second, so she asks more often.
        // In a bend she also asks for the way straight on, as far as she needs to stop: the helm may be let go at any time
        side += 1 + Math.min(3, Math.abs(bend) * 60); // the stern swings out in a bend
        double near = own + 4, need = near + 4 + Math.max(0, speed * speed - own * own) / (2 * EASE); long now = l.getGameTime() + v.id.hashCode();
        // the next hundred blocks beyond the living sea come first, as wide as her beam and no wider: every row of chunks more costs five. What lies further off, twelve seconds of her course, is only got ready
        if (now % 5 == 0) {
            // broader than what is looked at: waves swing her course a little every tick, and a row of chunks nobody has asked for would end her way all at once
            double first = v.lead + 96, broad = side + (fades ? 3 : .5); ask(l, c.x, c.z, way, bend, -bow, bow + first, broad, 2); if (Math.abs(bend * need) > .2) ask(l, c.x, c.z, way, 0, bow, bow + need, broad, 2);
            if (now % 20 == 0) ask(l, c.x, c.z, way, bend, bow + first, bow + Math.min(400, Math.max(first, Math.max(speed, v.steady) * 12)), 0, 0);
        }
        if (now % 10 == 0) settle(l, v, c, way, bend, bow, side, speed, here);
        // she takes her way off like a ship and not like a cart against a wall: 6 blocks a second every second, so a fast one looks 150 blocks ahead
        v.shore = papers(v) && blocked(l, s, c.x + Math.sin(way) * bow, c.z + Math.cos(way) * bow) ? 0 : 1e9; double free = 0, x = c.x + Math.sin(way) * bow, z = c.z + Math.cos(way) * bow; if (here) for (double pace = speed > 14 ? 4 : 2; free < need; ) {
            double t = turn(way, bend, free + pace), nx = x + Math.sin(t) * pace, nz = z + Math.cos(t) * pace, dx = Math.cos(t) * side, dz = -Math.sin(t) * side;
            // over her whole beam: a hull that straddles two rows of chunks needs both. At the end to half a block, or her pace would fall in steps
            if (alive(l, v, nx, nz) && alive(l, v, nx + dx, nz + dz) && alive(l, v, nx - dx, nz - dz)) {
                x = nx; z = nz; free += pace; if (v.shore > 1e8 && papers(v)) { for (double q = Math.max(0, pace - 1); q >= 0; q--) { double px = x - Math.sin(t) * q, pz = z - Math.cos(t) * q; if (blocked(l, s, px, pz) || blocked(l, s, px + dx, pz + dz) || blocked(l, s, px - dx, pz - dz)) { v.shore = Math.max(0, free - q - 1); break; } } } // block by block, or a thin wall slips through
            } else if (pace > .5) pace /= 2; else break;
        }
        double most = 1e9, slow = EASE, over = Math.max(0, speed * speed - own * own) / 2; v.free = free;
        if (!here) most = own; else if (free < need) { most = Math.sqrt(own * own + 2 * EASE * Math.max(0, free - near)); slow = Math.max(EASE, Math.min(over / Math.max(1, free - near), Math.max(12, over / Math.max(1, free)))); }
        // the one exception is land right ahead: the papers stop pulling, and she touches it at a crawl, slow enough to cost her next to nothing
        if (v.shore < 1e8) { most = Math.min(most, Math.sqrt(LAND * LAND + 2 * EASE * Math.max(0, v.shore - 2))); slow = Math.max(slow, Math.max(0, speed * speed - LAND * LAND) / 2 / Math.max(2, v.shore - 2)); }
        if (v.steady < most) { most = v.steady; slow = Math.max(3, speed > most + 4 ? slow : 0); }
        v.soft = most; v.slow = slow; v.open = Math.max(0, Math.min(1, (v.shore - 4) / 40));
    }
    private static final double LAND = 2.3;
    private static final double PAPER = 1.02;
    /**
     * Whether the rules for speed papers hold. Also after they are taken out, until she is down to her own speed: the ordinary rule stops a ship by a quarter of her speed every tick
     * where a corner of the sea around her is missing, which is a blow to one that is still faster than ordinary ships are.
     */
    static boolean papers(Vessel v) { return v.kind == Vessel.Kind.CREWED && (v.motion.quick > PAPER || v.fading); }
    private static double keel(ServerSubLevel s) { return s.boundingBox().minY() + 0.1; }
    /** Whether something solid stands between her keel and her mast heads here, in a chunk that is known to be there. What hangs in the air above her, or lies deeper, is no shore. */
    private static boolean blocked(ServerLevel l, ServerSubLevel s, double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z); var c = l.getChunkSource().getChunkNow(bx >> 4, bz >> 4); if (c == null) return false; double keel = keel(s);
        int top = c.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, bx & 15, bz & 15); if (top + 1 <= keel) return false;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(); for (int y = (int) Math.floor(keel), end = Math.min(top, (int) s.boundingBox().maxY()); y <= end; y++) if (c.getBlockState(p.set(bx, y, bz)).blocksMotion()) return true;
        return false;
    }
    /** Pushes a ship away from another one she lies against, at a walking pace at most, and turns her bow the way she wants to go. */
    public static void fend(Vessel v, Vec3 other, double turn) {
        double x = v.at.x - other.x, z = v.at.z - other.z, far = Math.max(.1, Math.hypot(x, z)), k = (v.motion.vx * x + v.motion.vz * z) / far < 1.5 ? 1.2 / far : 0, spin = Math.abs(v.motion.wy) < 0.25 || v.motion.wy * turn < 0 ? Math.signum(turn) * 0.06 : 0; push(v, x * k, 0, z * k, 0, spin, 0);
    }
    /** A ship that ran aground slips back into deep water, the way she came, once somebody at the wheel has the sails taken in. */
    private static void aground(ServerLevel l, Vessel v, ServerSubLevel s, double speed) {
        if (v.kind != Vessel.Kind.CREWED || v.holding || l.getGameTime() % 5 != 0) return;
        double hx = (s.boundingBox().maxX() - s.boundingBox().minX()) / 2, hz = (s.boundingBox().maxZ() - s.boundingBox().minZ()) / 2; int nx = (int) Math.ceil(hx / 3), nz = (int) Math.ceil(hz / 3); boolean touch = false; for (int i = -nx; i <= nx && !touch; i++) for (int j = -nz; j <= nz && !touch; j++) touch = blocked(l, s, v.at.x + hx * i / Math.max(1, nx), v.at.z + hz * j / Math.max(1, nz)); // close enough together for a pillar
        if (!touch) { v.came = v.at; v.aground = false; v.slips = v.stuck = 0; return; }
        v.stuck = v.power > 0 && speed < 1 ? v.stuck + 1 : 0; // five seconds under sail without getting anywhere
        if (v.stuck > 20 && v.came != null && !v.aground) { v.aground = true; for (var p : v.crew) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("endlessocean.ship.aground"), true); }
        if (!v.aground || v.power > 0 || !v.steered || v.came == null) return;
        Vec3 d = v.came.subtract(v.at); double far = Math.hypot(d.x, d.z); if (far < 0.5) { v.aground = false; return; }
        // a little lift takes her weight off the sand; she gathers no more way than a boat under oars
        double go = (v.motion.vx * d.x + v.motion.vz * d.z) / far; if (go < 1.5 && v.slips++ < 1200) push(v, d.x / far * 1.2, v.motion.vy < 0.5 ? 1 : 0, d.z / far * 1.2, 0, 0, 0);
    }
    private static double turn(double way, double bend, double d) { return way + Math.max(-Math.PI, Math.min(Math.PI, bend * d)); }
    /**
     * Twice a second: how far the living sea reaches ahead, how fast its end moves on, and from both the pace she can keep. A little below that rate, faster while there is sea in hand and slower
     * when it runs short, and never changed by a jerk. Where no end is in sight she sails as fast as she can.
     */
    private static void settle(ServerLevel l, Vessel v, Vec3 c, double way, double bend, double bow, double side, double speed, boolean here) {
        double sight = Math.min(420, 80 + 10 * Math.max(speed, v.steady)), lead = 0, x = c.x + Math.sin(way) * bow, z = c.z + Math.cos(way) * bow;
        if (here) while (lead < sight) {
            double t = turn(way, bend, lead + 8), nx = x + Math.sin(t) * 8, nz = z + Math.cos(t) * 8, dx = Math.cos(t) * side, dz = -Math.sin(t) * side;
            if (!alive(l, v, nx, nz) || !alive(l, v, nx + dx, nz + dz) || !alive(l, v, nx - dx, nz - dz)) break; x = nx; z = nz; lead += 8;
        }
        double came = v.at.subtract(v.leadAt).horizontalDistance(), top = v.motion.top(); boolean straight = Math.abs(bend) < .01 && came < 40; v.leadAt = v.at;
        if (straight && !v.endless) v.rate += (Math.max(0, Math.min(60, (lead - v.lead + came) * 2)) - v.rate) * .08; // about six seconds
        if (speed < 1 && lead < sight) { v.rate = Math.min(v.rate, 6); v.steady = Math.min(v.steady, 5); } // from rest she feels her way first
        v.endless = lead >= sight; v.lead = lead; if (v.endless) v.rate = Math.max(v.rate, speed);
        double hand = 20 + 2.5 * v.steady, want = v.endless ? top : v.rate * .97 + (lead - hand) / 12; want = Math.max(2, Math.min(top, want));
        v.steady = Math.min(top, v.steady + Math.max(lead < hand / 2 ? -1.5 : -.5, Math.min(v.endless ? 3 : .3, (want - v.steady) * .3)));
    }
    /** Tickets for the chunks of a lane, half as wide as side says to each hand. deep 2: alive, with the ring that takes; 0: only made. */
    private static void ask(ServerLevel l, double x, double z, double way, double bend, double from, double to, double side, int deep) {
        var seen = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(); int n = (int) Math.ceil(side / 8); x += Math.sin(way) * from; z += Math.cos(way) * from;
        for (double d = from; d <= to; d += 8) {
            double t = turn(way, bend, Math.max(0, d)); for (int i = -n; i <= n; i++) { double o = n == 0 ? 0 : side * i / n; var c = new net.minecraft.world.level.ChunkPos(BlockPos.containing(x + Math.cos(t) * o, 0, z - Math.sin(t) * o)); if (seen.add(c.toLong())) l.getChunkSource().addRegionTicket(WAY, c, deep, c); }
            x += Math.sin(t) * 8; z += Math.cos(t) * 8;
        }
    }
    private static boolean alive(ServerLevel l, Vessel v, double x, double z) {
        BlockPos p = BlockPos.containing(x, 0, z); if (l.isPositionEntityTicking(p)) return true;
        // on a busy server a chunk can be there and in range for many seconds before the game lets creatures move in it. A pirate does not lie still for that, her
        // crew finds its feet again, and nobody else does so for longer than three seconds, unless there are creatures aboard: she would sail out from under them
        if (v.kind != Vessel.Kind.GHOST && (v.waiting < 60 || v.riders > 0)) return false; var c = l.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4); boolean there = c != null && c.getFullStatus().isOrAfter(net.minecraft.server.level.FullChunkStatus.ENTITY_TICKING); v.lenient |= there; return there;
    }

    private static void step(ServerLevel level, Vessel v, ServerSubLevel s, RigidBodyHandle h, double dt) {
        MassData md = s.getMassTracker(); if (md == null || md.isInvalid()) return;
        Motion m = v.motion; Motion.Hull hull = hull(v, s, md); if (hull.n == 0) return;
        Pose3dc pose = s.logicalPose(); double px = pose.position().x(), py = pose.position().y(), pz = pose.position().z();
        Matrix3d t = new Matrix3d().rotation(new Quaterniond(pose.orientation())); double[] r = {t.m00, t.m10, t.m20, t.m01, t.m11, t.m21, t.m02, t.m12, t.m22};
        Vector3d lin = h.getLinearVelocity(new Vector3d()), ang = h.getAngularVelocity(new Vector3d());
        if (v.stirred) {
            double dx = v.after.x - m.vx + v.pushed.x, dy = v.after.y - m.vy + v.pushed.y, dz = v.after.z - m.vz + v.pushed.z, lost = Math.hypot(dx, dz);
            boolean hit = lost > 0.2 + 0.25 * dt * Math.hypot(v.bx, v.bz);
            if (hit || Math.abs(dy) > 0.45) {
                double came = Math.max(lost, -((v.after.x + v.pushed.x) * dx + (v.after.z + v.pushed.z) * dz) / lost); // how fast she ran at it: a hard blow may be spread over several steps
                m.vx = v.after.x + v.pushed.x; m.vy = v.after.y + v.pushed.y; m.vz = v.after.z + v.pushed.z; m.wx = v.afterSpin.x + v.spun.x; m.wy = v.afterSpin.y + v.spun.y; m.wz = v.afterSpin.z + v.spun.z;
                if (hit) struck(level, v, s, new Vec3(-dx / lost, 0, -dz / lost), lost, came);
            }
            // engines, propellers and other machines push between two steps
            m.vx += lin.x - v.after.x; m.vy += lin.y - v.after.y; m.vz += lin.z - v.after.z; m.wx += ang.x - v.afterSpin.x; m.wy += ang.y - v.afterSpin.y; m.wz += ang.z - v.afterSpin.z;
        }
        v.pushed.zero(); v.spun.zero();
        Ocean o = Ocean.of(level); boolean waves = o.appliesTo(level) && Math.abs(py - Ocean.rest(level)) < 40;
        if (v.steppedAt != level.getGameTime()) { v.steppedAt = level.getGameTime(); own(level, v, hull, r, px, py, pz, waves ? Ocean.seaLevel(level) : Math.ceil(o.surfaceNear(level, px, py, pz)), lin, ang); }

        // what papers add comes off gently, down to her own speed
        boolean fast = papers(v); if (fast) { double now = Math.hypot(m.vx, m.vz); if (v.soft > 1e8) v.cap = now; else { v.cap = Math.max(v.soft, Math.min(v.cap, now) - v.slow * dt); if (now > v.cap) { m.vx *= v.cap / now; m.vz *= v.cap / now; } } }
        // the edge of the loaded world itself, for every ship alike; one that is still faster than her own speed gets there only over ground that stands still
        if (v.edge < 1 && (!fast || !v.wasReady || Math.hypot(m.vx, m.vz) < v.own + 0.5)) { double most = Motion.TOP * v.edge, now = Math.hypot(m.vx, m.vz); if (now > most) { double k = Math.max(most / now, 1 - 6 * dt); m.vx *= k; m.vz *= k; } }
        double held = Math.hypot(m.vx, m.vz); if (held < 0.1) held = 0;
        for (Field f : FIELDS) { Vec3 a = f.at(level, px, pz); m.vx += a.x * dt; m.vy += a.y * dt; m.vz += a.z * dt; }
        m.pivot = v.kind == Vessel.Kind.CREWED && v.edge < 0.25 && v.power > 0 && !v.holding ? 0.5 : 0; m.water = v.water; m.lift = Ocean.density(level); m.sinking = v.sinking;
        double adrift = v.kind == Vessel.Kind.CREWED && v.crew.isEmpty() || v.holding ? 0 : 1; // a ship left alone stays where it was left
        m.currentX = waves ? o.state.currentX * adrift : 0; m.currentZ = waves ? o.state.currentZ * adrift : 0;
        m.cable = v.holding && v.winch != null; m.ironX = v.ironX; m.ironZ = v.ironZ; m.length = v.cable; m.hold = Cable.hold(EOConfig.ANCHOR_HOLD.get(), v.winches.size()); m.longest = Cable.longest(m.top(), hull.length);
        if (m.cable) { var c = md.getCenterOfMass(); m.winchX = v.winch.getX() + 0.5 - c.x(); m.winchY = v.winch.getY() + 0.5 - c.y(); m.winchZ = v.winch.getZ() + 0.5 - c.z(); }
        m.step(hull, px, py, pz, r, (x, z) -> o.surfaceNear(level, x, py, z), Math.tan(Math.toRadians(waves ? 2 + 15 * o.state.storm : 2)), dt);
        // with papers: while she waits for the sea, neither her stronger sails nor the current push her on, out from under creatures that stand still
        if (fast && v.edge <= 0) { double n = Math.hypot(m.vx, m.vz); if (n > held) { m.vx *= held / n; m.vz *= held / n; } }
        if (m.cable) { v.ironX = m.ironX; v.ironZ = m.ironZ; v.cable = m.length; }

        // ask for the new motion, with gravity and Sable's own water already taken back
        Vector3d dv = new Vector3d(m.vx - v.bx * dt, m.vy - v.by * dt + Motion.G * dt, m.vz - v.bz * dt).sub(lin), dw = new Vector3d(m.wx - v.bwx * dt, m.wy - v.bwy * dt, m.wz - v.bwz * dt).sub(ang);
        if (Double.isFinite(dv.lengthSquared()) && Double.isFinite(dw.lengthSquared())) { h.addLinearAndAngularVelocity(dv, dw); v.stirred = true; }
        machines(s, m, hull, t); v.after.set(m.vx, m.vy, m.vz); v.afterSpin.set(m.wx, m.wy, m.wz);
    }

    /** Forces other mods have queued for this step are added by Sable after us. They are real, so they belong to the ship's motion. */
    private static void machines(ServerSubLevel s, Motion m, Motion.Hull h, Matrix3d t) {
        var all = s.getQueuedForceGroups(); if (all == null) return;
        Vector3d f = new Vector3d(), q = new Vector3d(); for (var g : all.values()) { f.add(g.getForceTotal().getLocalForce()); q.add(g.getForceTotal().getLocalTorque()); }
        if (f.lengthSquared() + q.lengthSquared() < 1e-12) return;
        t.transform(f.div(h.mass)); t.transform(q.set(q.x / h.ix, q.y / h.iy, q.z / h.iz)); m.vx += f.x; m.vy += f.y; m.vz += f.z; m.wx += q.x; m.wy += q.y; m.wz += q.z;
    }

    /** The hull in the form Motion wants it, rebuilt when blocks or weights have changed. */
    private static Motion.Hull hull(Vessel v, ServerSubLevel s, MassData md) {
        HullProfile p = Ships.profile(s); double mass = md.getMass();
        var c = md.getCenterOfMass();
        // Sable moves the centre of mass a moment after the weight has changed, so it is watched as well: a stale one leaves the ship leaning for good
        if (v.hull != null && v.hullOf == p && Math.abs(v.hullMass - mass) < 1e-3 && v.hullAt.distanceSquared(c.x(), c.y(), c.z()) < 1e-6) return v.hull;
        v.hullAt.set(c.x(), c.y(), c.z()); Motion.Hull h = new Motion.Hull(); var in = md.getInertiaTensor(); int all = p.rim.length;
        h.mass = mass; h.ix = Math.max(mass / 3, in.m00()); h.iy = Math.max(mass / 3, in.m11()); h.iz = Math.max(mass / 3, in.m22());
        h.x = new float[all]; h.z = new float[all]; h.low = new float[all]; h.high = new float[all]; h.solid = new float[all];
        double x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9;
        for (int x = 0; x < p.sizeX; x++) for (int z = 0; z < p.sizeZ; z++) {
            int i = x * p.sizeZ + z; if (p.bottom[i] == Float.MAX_VALUE) continue; int n = h.n++;
            h.x[n] = (float) (p.minX + x + 0.5 - c.x()); h.z[n] = (float) (p.minZ + z + 0.5 - c.z()); h.low[n] = (float) (p.bottom[i] - c.y()); h.solid[n] = p.floor[i] - p.bottom[i]; h.high[n] = p.rim[i] - p.bottom[i];
            double room = p.rim[i] - p.floor[i]; h.hold += room; h.holdX += room * h.x[n]; h.holdZ += room * h.z[n];
            x0 = Math.min(x0, h.x[n]); x1 = Math.max(x1, h.x[n]); z0 = Math.min(z0, h.z[n]); z1 = Math.max(z1, h.z[n]);
        }
        if (h.hold > 0) { h.holdX /= h.hold; h.holdZ /= h.hold; }
        if (h.n > 0) { double w = x1 - x0 + 1, l = z1 - z0 + 1; boolean along = v.facing.getAxis() == Direction.Axis.Z; h.length = along ? l : w; h.beam = along ? w : l; h.reach = Math.max(1.5, Math.hypot(Math.max(-x0, x1), Math.max(-z0, z1))); }
        h.trim(); h.fx = v.facing.getStepX(); h.fz = v.facing.getStepZ();
        v.hull = h; v.hullOf = p; v.hullMass = mass; return h;
    }

    /** What Sable adds by itself during this tick: 10.5 of lift per solid block under the flat water line, and a drag of 1.7 per block. */
    private static void own(ServerLevel level, Vessel v, Motion.Hull h, double[] r, double px, double py, double pz, double top, Vector3d lin, Vector3d ang) {
        double sunk = 0, tx = 0, tz = 0, k = 0;
        if (top > -1e6) for (int i = 0; i < h.n; i++) {
            double d = Math.max(0, Math.min(h.solid[i], top - py - r[3] * h.x[i] - r[4] * h.low[i] - r[5] * h.z[i])); if (d <= 0) continue;
            if (v.motion.ashore && !Ocean.of(level).isWet(level, px + r[0] * h.x[i] + r[1] * h.low[i] + r[2] * h.z[i], top - 0.5, pz + r[6] * h.x[i] + r[7] * h.low[i] + r[8] * h.z[i])) continue; // Sable gives no lift over a beach
            // the arm as the world sees it, up from the keel as well: this is what tips a tall narrow raft over when it is not taken back
            double up = h.low[i] + d / 2, X = r[0] * h.x[i] + r[1] * up + r[2] * h.z[i], Z = r[6] * h.x[i] + r[7] * up + r[8] * h.z[i];
            sunk += d; tx -= Z * d; tz += X * d; k += d * (h.x[i] * h.x[i] + h.z[i] * h.z[i]);
        }
        double drag = 1.7 * sunk / h.mass, spin = 1.7 * k / h.iy, lx = 10.5 * (r[0] * tx + r[6] * tz) / h.ix, ly = 10.5 * (r[1] * tx + r[7] * tz) / h.iy, lz = 10.5 * (r[2] * tx + r[8] * tz) / h.iz;
        v.bx = -drag * lin.x; v.by = 10.5 * sunk / h.mass - drag * lin.y; v.bz = -drag * lin.z;
        v.bwx = r[0] * lx + r[1] * ly + r[2] * lz - spin * ang.x; v.bwy = -spin * ang.y; v.bwz = r[6] * lx + r[7] * ly + r[8] * lz - spin * ang.z;
    }

    private static void struck(ServerLevel level, Vessel v, ServerSubLevel s, Vec3 dir, double lost, double came) {
        double blow = lost * (v.mass() + v.water);
        if (lost <= EOConfig.IMPACT_SPEED.get() && (lost < 0.7 || blow < 250) || level.getGameTime() - v.struckAt < 20 || v.sinking) return;
        v.struckAt = level.getGameTime(); v.struckTimes++; ShipDurability.collision(level, v, s, dir, came, blow);
    }

    /** Compass heading as atan2(x, z). Increasing values turn the bow to port (left). */
    public static double heading(Pose3dc pose, Direction f) {
        Vec3 d = Ships.dirToWorld(pose, new Vec3(f.getStepX(), 0, f.getStepZ()));
        return Math.atan2(d.x, d.z);
    }
    public static double wrap(double a) { while (a > Math.PI) a -= 2 * Math.PI; while (a < -Math.PI) a += 2 * Math.PI; return a; }
}
