package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.session.AdventureData;
import dev.ryanhcode.sable.mixinterface.player_freezing.PlayerFreezeExtension;
import dev.ryanhcode.sable.network.packets.tcp.ClientboundFreezePlayerPacket;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Finds somewhere to stand aboard. */
public final class ShipSpots {
    private ShipSpots() {}

    private static boolean free(ServerLevel l, BlockPos p) { BlockState s = l.getBlockState(p); return s.getCollisionShape(l, p).isEmpty() && s.getFluidState().isEmpty(); }
    public static boolean standable(ServerLevel l, BlockPos feet) {
        BlockState f = l.getBlockState(feet.below());
        return !f.getCollisionShape(l, feet.below()).isEmpty() && free(l, feet) && free(l, feet.above());
    }

    /** Local feet position nearest the core. Falls back to the first gap above the core, which always exists. */
    public static Vec3 safeLocal(ServerLevel l, AdventureData d, int skip) {
        BlockPos c = d.corePos;
        BlockPos best = null; double bd = 1e9; int seen = 0;
        for (int r = 0; r <= 12 && (best == null || r <= 3); r++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
            for (int y = -4; y <= 8; y++) {
                BlockPos p = c.offset(x, y, z);
                if (!standable(l, p)) continue;
                double s = x * x + z * z + Math.abs(y - 1) * 3 + (seen < skip ? 0 : 0);
                if (skip > 0 && r <= 3) { skip--; if (best == null) { best = p; bd = s + 1000; } continue; }
                if (s < bd) { bd = s; best = p; }
            }
        }
        if (best == null) for (int y = 1; y < 380; y++) { BlockPos p = c.above(y); if (free(l, p) && free(l, p.above())) { best = p; break; } }
        if (best == null) best = c.above();
        return new Vec3(best.getX() + 0.5, best.getY(), best.getZ() + 0.5);
    }

    public static void put(ServerPlayer p, SubLevel ship, Vec3 local) {
        Vec3 w = Ships.toWorld(ship.logicalPose(), local);
        p.stopRiding();
        // Sable puts a returning player back at their logout spot on their next tick, which may no longer have a floor
        ((PlayerFreezeExtension) p).sable$freezeTo(null, null);
        p.setDeltaMovement(Vec3.ZERO); p.fallDistance = 0;
        p.teleportTo(p.server.overworld(), w.x, w.y + 0.08, w.z, p.getYRot(), p.getXRot());
        p.resetFallDistance();
    }

    /**
     * A player's game forgets every vessel when they respawn, but Sable goes by player id and believes they still have them.
     * Left alone they would hang in the air beside a ship they cannot see. This makes it send them all again.
     */
    public static void resend(ServerPlayer p) {
        var c = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(p.serverLevel());
        if (c == null) return;
        for (SubLevel s : c.getAllSubLevels()) {
            if (!(s instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel v) || !v.getTrackingPlayers().remove(p.getUUID())) continue;
            var at = v.getPlot().plotPos; var o = c.getOrigin();
            p.connection.send(new ClientboundCustomPayloadPacket(new dev.ryanhcode.sable.network.packets.tcp.ClientboundStopTrackingSubLevelPacket(net.minecraft.world.level.ChunkPos.asLong(at.x - o.x, at.z - o.y))));
        }
    }

    /** Replaces the spot Sable told the client to wait at with the one chosen here, so both sides agree. */
    public static void holdClient(ServerPlayer p, SubLevel ship) {
        Vec3 at = Ships.toLocal(ship.logicalPose(), p.position());
        p.connection.send(new ClientboundCustomPayloadPacket(new ClientboundFreezePlayerPacket(ship.getUniqueId(), new Vector3d(at.x, at.y, at.z))));
    }

    public static boolean toShip(ServerPlayer p, boolean preferLast) {
        ServerLevel l = p.server.overworld();
        AdventureData d = AdventureData.get(p.server);
        SubLevel ship = Ships.byId(l, d.shipId);
        if (ship == null) return false;
        Vec3 last = d.lastLocal.get(p.getUUID());
        boolean ok = preferLast && last != null && standable(l, BlockPos.containing(last.x, last.y + 0.2, last.z));
        put(p, ship, ok ? last : safeLocal(l, d, 0));
        return true;
    }
}
