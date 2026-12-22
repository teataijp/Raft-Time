package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.AdventureData;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ChunkPos;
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
    private static double releaseFrom; private static int releaseTicks = 1000;
    private static int emptyDeck; private static boolean furled;

    private ShipControl() {}
    public static void clear() { STATIONS.clear(); releaseTicks = 1000; releaseFrom = 0; emptyDeck = 0; furled = false; }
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

    public static void leave(ServerPlayer p) { drop(p.server, p.getUUID()); }

    /** The wheel or weapon at this spot is gone, so whoever held it is free to move again. */
    public static void vacate(ServerLevel level, BlockPos pos) {
        for (UUID id : List.copyOf(STATIONS.keySet())) { Station s = STATIONS.get(id); if (s.pos.equals(pos) && s.dim == level.dimension()) drop(level.getServer(), id); }
    }

    private static void drop(MinecraftServer server, UUID id) {
        Station s = STATIONS.remove(id);
        if (s == null) return;
        if (s.wheel) { releaseFrom = AdventureData.get(server).rudder; releaseTicks = 0; }
        PacketDistributor.sendToAllPlayers(new Net.StationState(id, s.pos, false));
    }

    public static void tick(ServerLevel level, AdventureData d, SubLevel ship) {
        for (UUID id : List.copyOf(STATIONS.keySet())) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p == null || !holds(p, STATIONS.get(id))) drop(level.getServer(), id);
        }
        if (ship == null) return;

        // wheel
        boolean steering = false;
        for (Station s : STATIONS.values()) if (level.getBlockState(s.pos).getBlock() instanceof ShipWheelBlock && ship == Ships.containing(level, s.pos)) {
            steering = true;
            double in = (s.right ? 1 : 0) - (s.left ? 1 : 0);
            d.rudder = Math.max(-1, Math.min(1, d.rudder + in * 0.045));
        }
        if (steering) releaseTicks = 1000;
        else if (releaseTicks < 100) {
            double t = ++releaseTicks / 100.0;
            d.rudder = releaseFrom * (1 - t * t * (3 - 2 * t));
        } else d.rudder = 0;

        // sails always drive forward; closing them lets the ship coast
        int open = 0;
        for (BlockPos p : ShipStructure.SAILS) if (level.getBlockEntity(p) instanceof SailBlockEntity s && s.isOpen()) open++;
        double target = switch (Math.min(open, 4)) { case 0 -> 0; case 1 -> EOConfig.SAIL_1.get(); case 2 -> EOConfig.SAIL_2.get(); case 3 -> EOConfig.SAIL_3.get(); default -> EOConfig.SAIL_4.get(); };
        if (target > d.speed) d.speed = Math.min(target, d.speed + 1.6 / 20);
        else d.speed += (target - d.speed) * (target == 0 ? 0.0125 : 0.03);
        if (Math.abs(d.speed) < 0.01 && open == 0) d.speed = 0;

        // rudder needs a wet blade and moving water
        boolean wet = false;
        for (BlockPos p : ShipStructure.RUDDERS) if (rudderWet(level, p)) { wet = true; break; }
        double flow = Math.max(-1, Math.min(1, d.speed / 2.5));
        double turn = wet ? -d.rudder * flow * Math.toRadians(EOConfig.TURN_RATE.get()) : 0;
        if (Math.abs(turn) > 1e-4) d.yawRate += (turn - d.yawRate) * 0.08; else d.yawRate *= 0.945;

        // anchor
        boolean hasWinch = !ShipStructure.WINCHES.isEmpty();
        if (!hasWinch && d.anchorDown) d.anchorDown = false;
        float before = d.anchorProgress;
        d.anchorProgress = d.anchorDown ? Math.min(1, before + 1f / EOConfig.ANCHOR_DROP.get()) : Math.max(0, before - 1f / EOConfig.ANCHOR_RAISE.get());
        if (d.anchorDown && before < 1 && d.anchorProgress >= 1) {
            Vec3 w = Ships.worldCenter(level, d.corePos);
            d.anchorX = w.x; d.anchorZ = w.z; d.anchorYaw = ShipPhysics.shipHeading(level, d, ship);
        }
        if (d.anchorDown && d.anchorProgress >= 1) { d.speed = 0; d.yawRate = 0; }

        // nobody aboard while others are online: furl once, then drift
        boolean aboard = false;
        for (ServerPlayer p : level.players()) if (p.isAlive() && Ships.under(p) == ship) { aboard = true; break; }
        if (aboard) { emptyDeck = 0; furled = false; }
        else {
            // the ship drifts even with the crew far away, so animals aboard must keep ticking or it leaves them behind
            if (emptyDeck++ % 40 == 0) { BlockPos at = BlockPos.containing(Ships.worldCenter(level, d.corePos)); level.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(at), 4, at); }
            if (emptyDeck > 60 && !furled) {
                furled = true;
                for (BlockPos p : ShipStructure.SAILS) if (level.getBlockEntity(p) instanceof SailBlockEntity s) s.setOpen(false);
            }
        }
        d.setDirty();
    }

    public static boolean rudderWet(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (!(s.getBlock() instanceof RudderBlock)) return false;
        Vec3 w = Ships.worldCenter(level, p).subtract(0, 0.6, 0);
        return Ocean.of(level).isSeaColumn(level, w.x, w.z) && w.y < Ocean.of(level).surface(level, w.x, w.z, 0);
    }

    public static void toggleAnchor(ServerLevel level, BlockPos winch) {
        AdventureData d = AdventureData.get(level.getServer());
        d.anchorDown = !d.anchorDown; d.setDirty();
        Vec3 w = Ships.worldCenter(level, winch);
        level.playSound(null, w.x, w.y, w.z, Reg.SOUND_CHAIN.get(), SoundSource.BLOCKS, 1.4f, d.anchorDown ? 1f : 0.85f);
    }

    /** One paddle stroke. Returns false when the blade never reached the water. */
    public static boolean stroke(ServerLevel level, ServerPlayer p) {
        AdventureData d = AdventureData.get(level.getServer());
        SubLevel ship = Ships.byId(level, d.shipId);
        if (ship == null || Ships.under(p) != ship) return false;
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 blade = null;
        Ocean o = Ocean.of(level);
        for (double r = 0.8; r <= 2.0 && blade == null; r += 0.3) {
            Vec3 c = p.position().add(look.x * r, 0, look.z * r);
            Vec3 l = Ships.toLocal(ship.logicalPose(), c);
            if (Ships.profile(ship).covers(l.x, l.z) || !o.isSeaColumn(level, c.x, c.z)) continue;
            double y = o.surface(level, c.x, c.z, 0);
            if (p.getY() - y < 1.7 && p.getY() - y > -1.2) blade = new Vec3(c.x, y, c.z);
        }
        if (blade == null) return false;
        level.sendParticles(ParticleTypes.SPLASH, blade.x, blade.y + 0.1, blade.z, 14, 0.25, 0.05, 0.25, 0.1);
        level.sendParticles(ParticleTypes.BUBBLE, blade.x, blade.y - 0.2, blade.z, 6, 0.2, 0.1, 0.2, 0.02);
        level.playSound(null, blade.x, blade.y, blade.z, Reg.SOUND_PADDLE.get(), SoundSource.PLAYERS, 0.8f, 0.9f + level.random.nextFloat() * 0.2f);
        if (d.anchorDown && d.anchorProgress >= 1) return true;
        BlockState core = level.getBlockState(d.corePos);
        if (!(core.getBlock() instanceof RaftCoreBlock)) return true;
        Direction f = core.getValue(RaftCoreBlock.FACING);
        Vec3 ll = Ships.dirToLocal(ship.logicalPose(), look);
        double ahead = ll.x * f.getStepX() + ll.z * f.getStepZ();
        Direction r = f.getClockWise();
        double right = ll.x * r.getStepX() + ll.z * r.getStepZ();
        double push = EOConfig.PADDLE_POWER.get(), max = EOConfig.PADDLE_MAX.get();
        if (Math.abs(right) >= Math.abs(ahead)) {
            addSpeed(d, push, max);
            // a stroke on the port side swings the bow to starboard and the other way round
            d.yawRate += (right > 0 ? 1 : -1) * 0.16;
            d.yawRate = Math.max(-0.7, Math.min(0.7, d.yawRate));
        } else addSpeed(d, ahead > 0 ? -push : push, max);
        d.setDirty();
        return true;
    }

    private static void addSpeed(AdventureData d, double v, double max) {
        if (v > 0 && d.speed < max) d.speed = Math.min(max, d.speed + v);
        if (v < 0 && d.speed > -max) d.speed = Math.max(-max, d.speed + v);
    }
}
