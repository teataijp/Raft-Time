package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.Weather;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

/** Crew controls, 20 times a second: sails, wheel, rudder, anchor, paddles and unattended behaviour. */
public final class ShipControl {
    /** What a player is currently operating, and their latest input. */
    public static final class Station { public BlockPos pos; ResourceKey<Level> dim; boolean wheel; public boolean left, right, fire; public float yaw, pitch; }
    private static final Map<UUID, Station> STATIONS = new HashMap<>();
    /** Feet to block centre. Must stay beyond what a player can click from, or a wheel used at arm's length is lost again at once. */
    private static final double REACH = 6.5;

    private ShipControl() {}
    public static void clear() { STATIONS.clear(); CLAIMS.clear(); }

    // ---- places held by crew that are no players. A claim lapses after two seconds unless it is renewed, and players take precedence.
    private record Claim(UUID who, long until) {}
    private static final Map<net.minecraft.core.GlobalPos, Claim> CLAIMS = new HashMap<>();
    /** Reserves a weapon or wheel for an entity. False when a player or another entity has it. */
    public static boolean claim(ServerLevel level, BlockPos pos, net.minecraft.world.entity.Entity who) {
        if (operator(level, pos) != null) return false;
        if (CLAIMS.size() > 256) CLAIMS.values().removeIf(c -> c.until < level.getGameTime());
        var k = net.minecraft.core.GlobalPos.of(level.dimension(), pos.immutable()); Claim c = CLAIMS.get(k);
        if (c != null && c.until >= level.getGameTime() && !c.who.equals(who.getUUID())) return false;
        CLAIMS.put(k, new Claim(who.getUUID(), level.getGameTime() + 40)); return true;
    }
    public static boolean taken(ServerLevel level, BlockPos pos) { if (operator(level, pos) != null) return true; Claim c = CLAIMS.get(net.minecraft.core.GlobalPos.of(level.dimension(), pos)); return c != null && c.until >= level.getGameTime(); }
    public static void stations(java.util.function.BiConsumer<UUID, BlockPos> f) { STATIONS.forEach((u, s) -> f.accept(u, s.pos)); }
    public static Station station(ServerPlayer p) { return STATIONS.get(p.getUUID()); }

    public static ServerPlayer operator(ServerLevel level, BlockPos pos) {
        for (var e : STATIONS.entrySet()) if (e.getValue().pos.equals(pos) && e.getValue().dim == level.dimension()) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
            if (p != null && holds(p, e.getValue())) return p;
            drop(level.getServer(), e.getKey());
            return null;
        }
        return null;
    }

    /** A station ends when the block is gone, the player dies or changes dimension, or they are carried out of reach. */
    private static boolean holds(ServerPlayer p, Station s) {
        if (!p.isAlive() || p.isSpectator() || p.serverLevel().dimension() != s.dim) return false;
        BlockState st = p.serverLevel().getBlockState(s.pos);
        // nobody steers a ship that is going down
        if (s.wheel && Fleet.at(p.serverLevel(), s.pos) instanceof Vessel v && v.sinking) return false;
        return (s.wheel ? st.getBlock() instanceof ShipWheelBlock : st.getBlock() instanceof WeaponBlock)
                && p.position().distanceToSqr(Ships.worldCenter(p.serverLevel(), s.pos)) <= REACH * REACH;
    }

    public static boolean operate(ServerPlayer p, BlockPos pos) {
        ServerPlayer other = operator(p.serverLevel(), pos);
        if (other != null && other != p) return false;
        leave(p);
        Station s = new Station(); s.pos = pos.immutable(); s.dim = p.serverLevel().dimension(); s.wheel = p.serverLevel().getBlockState(pos).getBlock() instanceof ShipWheelBlock; s.yaw = p.getYRot(); s.pitch = p.getXRot();
        STATIONS.put(p.getUUID(), s);
        Net.sendStation(p, pos, true);
        return true;
    }

    /** Whether a player may work the gear at this spot. Tells them when not. Gear that stands on land is anybody's. */
    public static boolean allowed(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.Player p) {
        Vessel v = Fleet.at(level, pos); if (v == null || Diplomacy.maySteer(v, p)) return true;
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable("endlessocean.ship.not_yours", Fleet.title(v)), true); return false;
    }

    public static void leave(ServerPlayer p) { drop(p.server, p.getUUID()); }

    /** The wheel or weapon at this spot is gone, so whoever held it is free to move again. */
    public static void vacate(ServerLevel level, BlockPos pos) {
        for (UUID id : List.copyOf(STATIONS.keySet())) { Station s = STATIONS.get(id); if (s.pos.equals(pos) && s.dim == level.dimension()) drop(level.getServer(), id); }
    }

    private static void drop(MinecraftServer server, UUID id) {
        Station s = STATIONS.remove(id);
        if (s == null) return;
        ServerLevel l = s.wheel ? server.getLevel(s.dim) : null; Vessel v = l == null ? null : Fleet.at(l, s.pos);
        if (v != null) { v.releaseFrom = v.rudder; v.releaseTicks = 0; }
        PacketDistributor.sendToAllPlayers(new Net.StationState(id, s.pos, false));
    }

    /** Ends the stations of players who can no longer hold them. Once per server tick. */
    public static void check(MinecraftServer server) {
        for (UUID id : List.copyOf(STATIONS.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !holds(p, STATIONS.get(id))) drop(server, id);
        }
    }

    static void tick(ServerLevel level, Vessel v, ServerSubLevel ship) {
        if (v.sinking || v.core == null) return;
        Motion m = v.motion;
        // wheel
        boolean steering = false;
        for (Station s : STATIONS.values()) if (s.wheel && s.dim == level.dimension() && ship == Ships.containing(level, s.pos)) {
            steering = true;
            double in = (s.right ? 1 : 0) - (s.left ? 1 : 0);
            v.rudder = Math.max(-1, Math.min(1, v.rudder + in * 0.045));
        }
        v.steered = steering; if (steering) v.releaseTicks = 1000;
        else if (v.releaseTicks < 100) {
            double t = ++v.releaseTicks / 100.0;
            v.rudder = v.releaseFrom * (1 - t * t * (3 - 2 * t));
        } else if (v.kind == Vessel.Kind.CREWED) v.rudder = 0; // a ghost's helm belongs to its crew code

        // sails always drive forward, a little better with the wind behind them; closing them lets the ship coast
        double power = 0, high = 0;
        for (BlockPos p : v.sails) if (level.getBlockEntity(p) instanceof SailBlockEntity s && s.isOpen()) { SailBlock.Size z = s.size(); power += z.power; high += z.power * (p.getY() + z.height * 0.55); }
        v.power = power; m.thrust = m.side = 0;
        // papers that go in or out change her pace within a few seconds, not with a jerk
        m.quick += Math.max(-0.01, Math.min(0.01, Upgrades.factor(v, Upgrades.Kind.SPEED) - m.quick)); double calm = Motion.calm(Ocean.of(level).appliesTo(level) ? Math.max(Ocean.of(level).state.waveHeight, Ocean.of(level).local(level, v.at.x, v.at.z) * Ocean.LOCAL_HEIGHT) : 0); m.ceiling = m.ceiling > 1e6 ? calm : m.ceiling + Math.max(-0.25, Math.min(0.25, calm - m.ceiling));
        if (power > 0) {
            Vec3 wind = Weather.wind(level); double yaw = v.yaw, along = wind.x * Math.sin(yaw) + wind.z * Math.cos(yaw), across = wind.x * -Math.cos(yaw) + wind.z * Math.sin(yaw), shift = EOConfig.WIND_SHIFT.get();
            m.thrust = m.push(power) * (1 + (m.quick * m.quick - 1) * v.open) * (1 + shift * along); m.side = m.push(power) * 0.5 * across; m.sideHeight = Math.max(0, high / power - ship.getMassTracker().getCenterOfMass().y());
        }
        // the rudder needs a wet blade and moving water
        boolean wet = false;
        for (BlockPos p : v.rudders) if (rudderWet(level, p)) { wet = true; break; }
        m.rudder = wet ? v.rudder : 0; m.turnRate = Math.toRadians(EOConfig.TURN_RATE.get()); m.dragScale = 0.1;

        anchor(level, v, ship);

        // nobody aboard: furl once, then lie still
        if (v.emptyTicks == 0) v.furled = false;
        else if (v.emptyTicks > 60 && !v.furled && v.kind == Vessel.Kind.CREWED) {
            v.furled = true;
            for (BlockPos p : v.sails) if (level.getBlockEntity(p) instanceof SailBlockEntity s) s.setOpen(false);
        }
    }

    // ---------------------------------------------------------------- anchor

    private static void anchor(ServerLevel level, Vessel v, ServerSubLevel ship) {
        if (v.winch != null && !v.winches.contains(v.winch) || v.winches.isEmpty()) { v.winch = null; v.anchorDown = v.holding = false; }
        float before = v.anchorProgress;
        v.anchorProgress = v.anchorDown ? Math.min(1, before + 1f / EOConfig.ANCHOR_DROP.get()) : Math.max(0, before - 1f / EOConfig.ANCHOR_RAISE.get());
        if (v.anchorDown && !v.holding && v.anchorProgress >= 1) {
            v.holding = true; v.motion.dragged = 0; double sea = Ocean.rest(level);
            level.sendParticles(ParticleTypes.SPLASH, v.ironX, sea + 0.3, v.ironZ, 40, 0.6, 0.3, 0.6, 0.3); level.sendParticles(ParticleTypes.BUBBLE, v.ironX, sea - 2, v.ironZ, 30, 0.5, 1, 0.5, 0.05);
            level.playSound(null, v.ironX, sea, v.ironZ, net.minecraft.sounds.SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.BLOCKS, 1.2f, 0.7f);
        }
        if (!v.holding) return;
        // ploughing through the seabed is seen and felt
        if (v.motion.dragged > 1) { v.motion.dragged = 0; level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, v.ironX, Ocean.rest(level) - 1, v.ironZ, 16, 0.6, 0.4, 0.6, 0.1); Vec3 w = Ships.worldCenter(level, v.winch); level.playSound(null, w.x, w.y, w.z, Reg.SOUND_CHAIN.get(), SoundSource.BLOCKS, 0.7f, 0.6f); }
        // the chain runs out over the winch
        if (v.cable - v.heard > 5) { v.heard = v.cable; Vec3 w = Ships.worldCenter(level, v.winch); level.playSound(null, w.x, w.y, w.z, Reg.SOUND_CHAIN.get(), SoundSource.BLOCKS, 0.8f, 1.25f); }
        // lying quietly, the crew takes in what hangs loose, and no more: she is not hauled back to her iron
        if (Math.abs(v.speed()) < 0.8 && v.motion.slack > 0.3) { v.cable -= Math.min(0.1, v.motion.slack); v.heard = Math.min(v.heard, v.cable); }
    }

    /** Lets go or takes in the anchor. It is thrown to the side the wheel is turned to, so near that it takes hold at once. Raised, it lets go at once as well, and can be let go again without waiting. */
    public static void toggleAnchor(ServerLevel level, Vessel v, BlockPos winch) {
        SubLevel ship = v.sub(level); if (ship == null || v.sinking) return;
        v.anchorDown = !v.anchorDown; v.holding = false; Fleet.of(level).setDirty();
        Vec3 w = Ships.worldCenter(level, winch);
        if (v.anchorDown) {
            v.winch = winch.immutable(); double way = Math.max(0, v.speed()), yaw = v.yaw; Vec3 f = new Vec3(Math.sin(yaw), 0, Math.cos(yaw)), starboard = new Vec3(-f.z, 0, f.x);
            BlockState st = level.getBlockState(winch); Direction out = st.hasProperty(AnchorWinchBlock.FACING) ? st.getValue(AnchorWinchBlock.FACING) : Direction.NORTH;
            double fall = EOConfig.ANCHOR_DROP.get() / 20.0; // the ship sails on while the iron sinks
            // abeam of where the cable leaves her: of the winch, or amidships where that stands further aft (see Motion)
            HullProfile p = Ships.profile(ship); double length = v.hull != null ? v.hull.length : Math.max(p.sizeX, p.sizeZ), beam = v.hull != null ? v.hull.beam : Math.min(p.sizeX, p.sizeZ); var c = ship.logicalPose().position(); Vec3 mid = new Vec3(c.x(), w.y, c.z());
            // to the side the wheel is turned to, or the one the winch looks over, or, if it looks over bow or stern, the one it stands on: never under her keel
            double looks = Ships.dirToWorld(ship.logicalPose(), new Vec3(out.getStepX(), 0, out.getStepZ())).dot(starboard), stands = w.subtract(mid).dot(starboard); Vec3 side = starboard.scale(Math.abs(v.rudder) > 0.1 ? Math.signum(v.rudder) : Math.abs(looks) > 0.5 ? Math.signum(looks) : stands < -0.3 ? -1 : 1);
            Vec3 from = w.add(f.scale(Math.max(0, mid.subtract(w).dot(f))));
            Vec3 at = mid.add(f.scale(from.subtract(mid).dot(f) + way * fall)).add(side.scale(beam / 2 + Cable.side(way, length)));
            v.ironX = at.x; v.ironZ = at.z; v.cable = v.heard = Math.hypot(at.x - from.x - f.x * way * fall, at.z - from.z - f.z * way * fall); v.motion.dragged = 0; v.anchorProgress = 0;
        }
        level.playSound(null, w.x, w.y, w.z, Reg.SOUND_CHAIN.get(), SoundSource.BLOCKS, 1.4f, v.anchorDown ? 1f : 0.85f);
    }

    public static boolean rudderWet(ServerLevel level, BlockPos p) {
        if (!(level.getBlockState(p).getBlock() instanceof RudderBlock)) return false;
        Vec3 w = Ships.worldCenter(level, p).subtract(0, 0.6, 0);
        return w.y < Ocean.of(level).surfaceNear(level, w.x, w.y, w.z);
    }

    // ---------------------------------------------------------------- paddles

    /** One paddle stroke. Returns false when the blade never reached the water. */
    public static boolean stroke(ServerLevel level, ServerPlayer p) {
        SubLevel ship = Ships.under(p); Vessel v = Fleet.of(ship);
        if (v == null || v.core == null || v.sinking) return false;
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot()), blade = null;
        Ocean o = Ocean.of(level);
        for (double r = 0.8; r <= 2.0 && blade == null; r += 0.3) {
            Vec3 c = p.position().add(look.x * r, 0, look.z * r), l = Ships.toLocal(ship.logicalPose(), c);
            if (Ships.profile(ship).covers(l.x, l.z)) continue;
            double y = o.surfaceNear(level, c.x, c.y, c.z);
            if (p.getY() - y < 1.7 && p.getY() - y > -1.2) blade = new Vec3(c.x, y, c.z);
        }
        if (blade == null) return false;
        level.sendParticles(Ocean.spray(level), blade.x, blade.y + 0.1, blade.z, 14, 0.25, 0.05, 0.25, 0.1);
        level.sendParticles(ParticleTypes.BUBBLE, blade.x, blade.y - 0.2, blade.z, 6, 0.2, 0.1, 0.2, 0.02);
        level.playSound(null, blade.x, blade.y, blade.z, Reg.SOUND_PADDLE.get(), SoundSource.PLAYERS, 0.8f, 0.9f + level.random.nextFloat() * 0.2f);
        Vec3 ll = Ships.dirToLocal(ship.logicalPose(), look); Direction f = v.facing, r = f.getClockWise();
        double ahead = ll.x * f.getStepX() + ll.z * f.getStepZ(), right = ll.x * r.getStepX() + ll.z * r.getStepZ();
        // one person's strength moves a raft smartly, a sloop slowly and a galleon not at all
        double weight = Math.min(1.3, 8 / Math.max(1, v.mass() + v.water)), push = EOConfig.PADDLE_POWER.get() * weight, max = EOConfig.PADDLE_MAX.get(), now = v.motion.ahead;
        boolean side = Math.abs(right) >= Math.abs(ahead); double way = side || ahead < 0 ? push : -push;
        way = way > 0 ? Math.max(0, Math.min(way, max - now)) : Math.min(0, Math.max(way, -max - now));
        // a stroke on the port side swings the bow to starboard and the other way round
        ShipPhysics.shove(v, Math.sin(v.yaw) * way, Math.cos(v.yaw) * way, side ? (right > 0 ? 1 : -1) * 0.2 * weight : 0);
        return true;
    }
}
