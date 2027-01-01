package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.ocean.Ocean;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.*;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Where ships begin and end: launching, building from blocks, and laying a wreck on the seabed. */
public final class Shipyard {
    private Shipyard() {}

    /** A clear patch of water for a new raft near a point, as the block of water under the core. Null when there is none within reach. */
    public static BlockPos berth(ServerLevel l, Vec3 near) {
        BlockPos best = null; double bd = 1e9; int bx = Mth.floor(near.x), bz = Mth.floor(near.z);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            double d = x * x + z * z; if (d >= bd || d > 18) continue;
            for (int y = Mth.floor(near.y) + 2; y >= Mth.floor(near.y) - 5; y--) { BlockPos p = new BlockPos(bx + x, y, bz + z); if (clear(l, p)) { best = p; bd = d; break; } }
        }
        return best;
    }
    private static boolean clear(ServerLevel l, BlockPos c) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos p = c.offset(x, 0, z); if (!l.getBlockState(p).getFluidState().is(Ocean.fluid(l)) || l.getBlockState(p).blocksMotion()) return false;
            for (int y = 1; y <= 3; y++) { BlockState s = l.getBlockState(p.above(y)); if (!s.getFluidState().isEmpty() || !s.getCollisionShape(l, p.above(y)).isEmpty()) return false; }
        }
        Vec3 w = c.getCenter(); return Ships.over(l, w) == null && Ships.over(l, w.add(1.6, 0, 1.6)) == null && Ships.over(l, w.add(-1.6, 0, -1.6)) == null && Ships.over(l, w.add(1.6, 0, -1.6)) == null && Ships.over(l, w.add(-1.6, 0, 1.6)) == null;
    }

    /** The first nine blocks of a new ship, afloat at a berth. */
    public static Vessel launch(ServerLevel l, BlockPos berth, Direction facing, ServerPlayer owner) {
        BlockPos c = berth.above(2); List<BlockPos> blocks = new ArrayList<>();
        BlockState plank = (Ocean.hot(l) ? Blocks.OBSIDIAN : Reg.FOUNDATION.get()).defaultBlockState();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { BlockPos p = c.offset(x, 0, z); l.setBlock(p, x == 0 && z == 0 ? Reg.RAFT_CORE.get().defaultBlockState().setValue(RaftCoreBlock.FACING, facing) : plank, 2 | 16); blocks.add(p); }
        Vessel v = assemble(l, blocks, c, Vessel.Kind.CREWED); if (v == null) return null;
        if (owner != null) { v.owner = owner.getUUID(); v.ownerName = owner.getGameProfile().getName(); }
        afloat(l, v, v.at); return v;
    }

    /** Turns placed blocks into a vessel. They must hang together; core is the raft core among them, or null for a hull without one. Clears them away again and returns null if Sable refuses. */
    public static Vessel assemble(ServerLevel l, Collection<BlockPos> blocks, BlockPos core, Vessel.Kind kind) {
        int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
        for (BlockPos p : blocks) { x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ()); x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ()); }
        BlockPos anchor = core != null ? core : blocks.iterator().next();
        ServerSubLevel s = SubLevelAssemblyHelper.assembleBlocks(l, anchor, blocks, new BoundingBox3i(x0, y0, z0, x1, y1, z1));
        BlockPos at = s == null || s.isRemoved() ? null : s.getPlot().getCenterBlock();
        if (at == null || core != null && !l.getBlockState(at).is(Reg.RAFT_CORE.get())) {
            // never leave a hull hanging in the sky
            for (BlockPos p : blocks) { net.minecraft.world.Clearable.tryClear(l.getBlockEntity(p)); l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16); }
            return null;
        }
        return Fleet.of(l).add(l, s, kind, core == null ? null : at);
    }

    /** Sets a vessel down on the water at a place, about as deep as it will lie there. */
    public static void afloat(ServerLevel l, Vessel v, Vec3 at) {
        ServerSubLevel s = v.sub(l); if (s == null) return; HullProfile p = Ships.profile(s); double cover = 0, surface = Ocean.of(l).surfaceNear(l, at.x, at.y, at.z);
        for (int i = 0; i < p.rim.length; i++) if (p.bottom[i] < p.minY + 1.5) cover++;
        if (surface < -1e6) surface = at.y;
        double deep = Math.min(6, s.getMassTracker().getMass() / Math.max(1, cover) / Ocean.density(l));
        place(l, s, new Vec3(at.x, surface - deep + s.logicalPose().rotationPoint().y - p.minY, at.z)); v.at = new Vec3(at.x, surface, at.z); still(v);
    }
    /** How deep a hull of this weight lies in water that carries this much, from her keel up. NaN when it would close over her. */
    static double draught(HullProfile p, double mass, double density) {
        double lo = 0, hi = 0, room = 0; for (int i = 0; i < p.rim.length; i++) if (p.bottom[i] != Float.MAX_VALUE) { hi = Math.max(hi, p.rim[i] - p.minY); room += p.rim[i] - p.bottom[i]; }
        if (room * density < mass * 1.02) return Double.NaN;
        for (int n = 0; n < 24; n++) { double d = (lo + hi) / 2, f = 0; for (int i = 0; i < p.rim.length; i++) if (p.bottom[i] != Float.MAX_VALUE) f += Math.max(0, Math.min(p.rim[i], p.minY + d) - p.bottom[i]); if (f * density < mass) lo = d; else hi = d; }
        return hi;
    }
    /** Lays a ship level and still with the middle of her outline over a point of the sea, her keel this deep, her bow this way, held by her anchor if she has one. */
    static void moor(ServerLevel l, Vessel v, ServerSubLevel s, Vec3 at, double depth, double yaw) {
        var b = s.getPlot().getBoundingBox(); var pose = s.logicalPose(); var rp = pose.rotationPoint(); double surface = Ocean.rest(l);
        var turn = new org.joml.Quaterniond().rotationY(yaw - Math.atan2(v.facing.getStepX(), v.facing.getStepZ()));
        var d = turn.transform(new org.joml.Vector3d((b.minX() + b.maxX() + 1) / 2.0 - rp.x(), b.minY() - rp.y(), (b.minZ() + b.maxZ() + 1) / 2.0 - rp.z())); var pos = new org.joml.Vector3d(at.x - d.x, surface - depth - d.y, at.z - d.z);
        SubLevelContainer.getContainer(l).physicsSystem().getPipeline().teleport(s, pos, turn); pose.position().set(pos); pose.orientation().set(turn); s.updateLastPose(); s.updateBoundingBox();
        still(v); v.at = new Vec3(pos.x, pos.y, pos.z); v.yaw = v.heading(s); v.rudder = 0; v.releaseTicks = 1000; v.edge = 1;
        ShipStructure.survey(v, s); for (BlockPos p : v.sails) if (l.getBlockEntity(p) instanceof SailBlockEntity q) q.setOpen(false); v.furled = true;
        if (!v.winches.isEmpty()) { v.winch = v.winches.get(0); Vec3 w = Ships.toWorld(pose, v.winch.getCenter()); v.ironX = w.x + Math.sin(yaw) * 5; v.ironZ = w.z + Math.cos(yaw) * 5; v.cable = 8; v.anchorDown = v.holding = true; v.anchorProgress = 1; }
        Fleet.of(l).setDirty();
    }
    static void still(Vessel v) { Motion m = v.motion; m.vx = m.vy = m.vz = m.wx = m.wy = m.wz = 0; m.forget(); v.pushed.zero(); v.spun.zero(); v.stirred = false; }

    /** Moves a structure so its centre of mass sits at a world position, keeping its orientation. */
    public static void place(ServerLevel l, ServerSubLevel s, Vec3 at) {
        var pos = new org.joml.Vector3d(at.x, at.y, at.z);
        SubLevelContainer.getContainer(l).physicsSystem().getPipeline().teleport(s, pos, s.logicalPose().orientation());
        s.logicalPose().position().set(pos);
        s.updateLastPose(); s.updateBoundingBox();
    }

    /** Takes a ship of no more than nine blocks out of the water again and hands back its core. */
    public static boolean packUp(ServerLevel l, Vessel v, ServerPlayer p) {
        ServerSubLevel s = v.sub(l); if (s == null || v.core == null || Ships.profile(s).blocks - v.graves.size() > 9) return false; Graves.abandon(l, v);
        Vec3 w = v.at; List<BlockPos> all = blocks(l, s); Fleet.of(l).close(l, v);
        for (BlockPos b : all) { if (!b.equals(v.core)) Block.dropResources(l.getBlockState(b), l, BlockPos.containing(w), l.getBlockEntity(b)); }
        for (BlockPos b : all) { net.minecraft.world.Clearable.tryClear(l.getBlockEntity(b)); l.setBlock(b, Blocks.AIR.defaultBlockState(), 2); }
        discard(l, s);
        net.minecraft.world.item.ItemStack core = new net.minecraft.world.item.ItemStack(Reg.RAFT_CORE.get()); if (!p.getInventory().add(core)) p.drop(core, false);
        net.minecraft.world.item.ItemStack hull = v.fitting; v.fitting = net.minecraft.world.item.ItemStack.EMPTY; if (!hull.isEmpty() && !p.getInventory().add(hull)) p.drop(hull, false);
        for (var paper : Upgrades.unload(v)) if (!p.getInventory().add(paper)) p.drop(paper, false);
        return true;
    }

    /**
     * Takes an emptied structure out of the world at once. Left to Sable it stays until the next tick, and in between its queued
     * splits or a stopping server's save would trip over it. Never call this while Sable walks through its structures.
     */
    public static void discard(ServerLevel l, ServerSubLevel s) {
        var c = SubLevelContainer.getContainer(l); if (c.getSubLevel(s.getUniqueId()) != s) return; free(l, s); c.removeSubLevel(s, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
    }

    /** Lets go of every creature that holds on to a structure. One that still did when the structure was gone would stop the server in its next step ("Body has been removed"). */
    private static void free(ServerLevel l, ServerSubLevel s) { for (var e : l.getAllEntities()) if (e instanceof net.minecraft.world.entity.LivingEntity && !(e instanceof net.minecraft.world.entity.player.Player) && e instanceof dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension m) letGo(m, s); }
    /** What it stands on, and what it last bumped into: the second is kept until it moves again, which may be long after the ship is gone. */
    private static void letGo(dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension m, SubLevel s) { if (m.sable$getTrackingSubLevel() == s) m.sable$setTrackingSubLevel(null); var c = m.sable$getCollisionInfo(); if (c != null && c.firstCollisions != null) c.firstCollisions.remove(s); }

    /** Takes a whole ship out of the world without a sound and without dropping anything. */
    public static void dissolve(ServerLevel l, Vessel v) {
        ServerSubLevel s = v.sub(l); if (s == null) return; Graves.abandon(l, v); List<BlockPos> all = blocks(l, s); Fleet.of(l).close(l, v);
        // a chest nobody has opened would otherwise roll its treasure while it is taken away, and drop it
        for (BlockPos p : all) { var be = l.getBlockEntity(p); if (be instanceof net.minecraft.world.RandomizableContainer c) c.setLootTable(null); net.minecraft.world.Clearable.tryClear(be); l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16 | 32); }
        discard(l, s);
    }

    static List<BlockPos> blocks(ServerLevel l, SubLevel s) {
        List<BlockPos> out = new ArrayList<>(); var b = s.getPlot().getBoundingBox(); if (b == null) return out; BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = b.minY(); y <= b.maxY(); y++) for (int x = b.minX(); x <= b.maxX(); x++) for (int z = b.minZ(); z <= b.maxZ(); z++) if (!l.getBlockState(m.set(x, y, z)).isAir()) out.add(m.immutable());
        return out;
    }

    /** A sunk ship becomes part of the seabed: its blocks go into the world where it lies, chests and all, and its record ends. */
    public static void settle(ServerLevel l, Vessel v, ServerSubLevel s) {
        Graves.abandon(l, v);
        List<BlockPos> all = blocks(l, s); if (all.isEmpty()) { BlockPos at = BlockPos.containing(v.at); Fleet.of(l).close(l, v); discard(l, s); Fittings.salvage(l, v, List.of(), at); Upgrades.salvage(l, v, List.of(), at); return; }
        if (v.core != null) l.setBlock(v.core, (Ocean.hot(l) ? Blocks.OBSIDIAN : Reg.FOUNDATION.get()).defaultBlockState(), 2);
        BlockPos heart = v.heart(s); Vec3 w = Ships.toWorld(s.logicalPose(), heart.getCenter());
        int turn = Math.floorMod((int) Math.round(ShipPhysics.heading(s.logicalPose(), Direction.SOUTH) / (Math.PI / 2)), 4);
        Rotation rot = switch (turn) { case 1 -> Rotation.COUNTERCLOCKWISE_90; case 2 -> Rotation.CLOCKWISE_180; case 3 -> Rotation.CLOCKWISE_90; default -> Rotation.NONE; };
        BlockPos to = BlockPos.containing(w); int best = 0, score = Integer.MAX_VALUE;
        // rest on the ground: as low as it goes without running deep into it or into anything somebody has built
        for (int dy = 3; dy >= -4; dy--) {
            var t = new SubLevelAssemblyHelper.AssemblyTransform(heart, to.above(dy), turn, rot, l); int stuck = 0, on = 0;
            for (BlockPos p : all) { BlockPos q = t.apply(p); l.getChunk(q.getX() >> 4, q.getZ() >> 4); BlockState b = l.getBlockState(q); if (b.hasBlockEntity() || b.getDestroySpeed(l, q) < 0) stuck += 1000; else if (b.blocksMotion()) stuck++; if (l.getBlockState(q.below()).blocksMotion()) on++; }
            int c = stuck * 4 - Math.min(on, 12) * 5 + Math.abs(dy) * 2; if (c < score) { score = c; best = dy; }
        }
        var t = new SubLevelAssemblyHelper.AssemblyTransform(heart, to.above(best), turn, rot, l);
        all.removeIf(p -> { BlockPos q = t.apply(p); BlockState b = l.getBlockState(q); return q.getY() <= l.getMinBuildHeight() || (b.hasBlockEntity() || b.getDestroySpeed(l, q) < 0) && !l.getBlockState(p).hasBlockEntity(); });
        Fleet.of(l).close(l, v);
        SubLevelAssemblyHelper.moveBlocks(l, t, all);
        for (BlockPos p : blocks(l, s)) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        discard(l, s); Fittings.salvage(l, v, all.stream().map(t::apply).toList(), t.apply(heart)); Upgrades.salvage(l, v, all.stream().map(t::apply).toList(), t.apply(heart));
        LAST_WRECK = t.apply(heart); if (WRECKS.size() > 32) WRECKS.clear(); WRECKS.put(v.id, LAST_WRECK);
    }
    /** Where the latest wreck came to rest, for the log and the tests. */
    public static BlockPos LAST_WRECK; public static final java.util.Map<java.util.UUID, BlockPos> WRECKS = new java.util.HashMap<>();
}
