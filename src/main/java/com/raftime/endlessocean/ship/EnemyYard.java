package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.ocean.Ocean;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.Util;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * Builds the enemy ships that {@link ShipPlans} draws. Drawing happens off the server thread; laying her down takes many ticks, each
 * with a budget, high above the sea where nobody sees it. Who sails her, her loot and her name are up to whoever ordered her: chests come empty.
 */
public final class EnemyYard {
    private EnemyYard() {}
    public enum Type { CARRIER, WARSHIP, FIGHTER; ShipPlans.Type plan() { return ShipPlans.Type.values()[ordinal()]; } }
    public enum Side { PORT, STARBOARD, BOW }

    /** A place to work a gun: the gun, where its gunner stands, and the side of the ship it fires to. */
    public record Gun(BlockPos gun, BlockPos stand, Side side) {}
    /** role: cargo, stores, powder or captain. */
    public record Chest(BlockPos pos, String role) {}
    /** Where things are on a ship, in her own blocks. blocks: how many her hull was built with. Not saved: gone when the server stops. */
    public record Posts(Type type, int level, long seed, int blocks, List<Gun> guns, BlockPos helm, BlockPos helmStand, List<Chest> chests, List<BlockPos> deck, BlockPos captain) {
        Posts from(BlockPos o) {
            return new Posts(type, level, seed, blocks, guns.stream().map(g -> new Gun(g.gun.offset(o), g.stand.offset(o), g.side)).toList(), helm.offset(o), helmStand.offset(o), chests.stream().map(c -> new Chest(c.pos.offset(o), c.role)).toList(), deck.stream().map(d -> d.offset(o)).toList(), captain.offset(o));
        }
    }
    /** Ready to build. The posts in it count from the core. */
    public record Plan(Posts posts, BlockPos[] places, BlockState[] states, int core, BlockPos low, BlockPos high) {}

    /** How much more, or less, every block of a ship of this level bears. */
    public static float toughness(int level) { return 0.6f + 1.9f * (Math.max(1, Math.min(20, level)) - 1) / 19f; }

    /** Null for a ship that did not come from this yard since the server started. */
    public static Posts posts(Vessel v) {
        if (v == null || v.plan == null || v.core == null) return null;
        if (v.posts == null || !v.core.equals(v.postsAt)) { v.posts = v.plan.posts.from(v.core); v.postsAt = v.core; } return v.posts;
    }

    // ---------------------------------------------------------------- drawing

    public static CompletableFuture<Plan> draw(Type t, int level, long seed) { return CompletableFuture.supplyAsync(() -> plan(t, level, seed), Util.backgroundExecutor()); }
    private static BlockPos at(ShipPlans.P p) { return new BlockPos(p.x(), p.y(), p.z()); }
    public static Plan plan(Type t, int level, long seed) {
        ShipPlans.Plan d = ShipPlans.draw(t.plan(), level, seed); Map<String, BlockState> known = new HashMap<>(); List<Map.Entry<ShipPlans.P, String>> all = new ArrayList<>(d.blocks.entrySet()); all.sort(Comparator.comparingInt(e -> e.getKey().y()));
        BlockPos[] places = new BlockPos[all.size()]; BlockState[] states = new BlockState[all.size()]; int x0 = 0, y0 = 0, z0 = 0, x1 = 0, y1 = 0, z1 = 0, hull = 0;
        for (int i = 0; i < places.length; i++) {
            BlockPos p = places[i] = at(all.get(i).getKey()); states[i] = known.computeIfAbsent(all.get(i).getValue(), EnemyYard::state); if (states[i].blocksMotion()) hull++;
            x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ()); x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ());
        }
        Posts posts = new Posts(t, d.level, seed, hull, d.guns.stream().map(g -> new Gun(at(g.gun()), at(g.stand()), Side.valueOf(g.side().name()))).toList(), at(d.helm), at(d.helmStand), d.chests.stream().map(c -> new Chest(at(c.pos()), c.role())).toList(), d.deck.stream().map(EnemyYard::at).toList(), at(d.captain));
        return new Plan(posts, places, states, Arrays.asList(places).indexOf(BlockPos.ZERO), new BlockPos(x0, y0, z0), new BlockPos(x1, y1, z1));
    }
    private static BlockState state(String s) { try { return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), s, false).blockState(); } catch (CommandSyntaxException e) { throw new IllegalStateException("no such block: " + s, e); } }

    // ---------------------------------------------------------------- building

    private static final TicketType<ChunkPos> READY = TicketType.create("endlessocean_yard", Comparator.comparingLong(ChunkPos::toLong), 200);
    /** Begins a ship that will lie at a place of the sea, bow to the south. Call {@link Build#step} every tick until it says it is done. */
    public static Build lay(ServerLevel l, Vec3 at, Plan p) { return new Build(l, at, p); }
    /** The same in one go, for commands and tests. Null when there is no room. */
    public static Vessel build(ServerLevel l, Vec3 at, Type t, int level, long seed) {
        Build b = lay(l, at, plan(t, level, seed)); for (int x = b.c0.x; x <= b.c1.x; x++) for (int z = b.c0.z; z <= b.c1.z; z++) l.getChunk(x, z);
        while (!b.step(Long.MAX_VALUE / 4)) ; return b.ship();
    }

    public static final class Build {
        private final ServerLevel l; private final Vec3 at; private final Plan plan; private final BlockPos base; private final ChunkPos c0, c1; private int placed, joined, waited; private boolean done; private Vessel ship, begun;
        private Build(ServerLevel l, Vec3 at, Plan plan) {
            this.l = l; this.at = at; this.plan = plan; base = BlockPos.containing(at.x, l.getMaxBuildHeight() - 60, at.z);
            c0 = new ChunkPos(base.offset(plan.low).offset(-1, 0, -1)); c1 = new ChunkPos(base.offset(plan.high).offset(1, 0, 1));
        }
        /** Null until done, and when she could not be built. */
        public Vessel ship() { return ship; }
        public boolean done() { return done; }
        /**
         * Works for about this long. True once she is afloat, or given up: then {@link #ship} is null. Only her core is handed to Sable as a
         * structure; everything else is added to it afterwards, because taking over a whole ship at once would hold the server up for longer than a tick.
         */
        public boolean step(long nanos) {
            if (done) return true; long until = System.nanoTime() + nanos;
            if (begun == null) {
                // never make the server wait for the world
                if (!loaded()) { if (waited++ % 100 == 0) { ChunkPos m = new ChunkPos(base); l.getChunkSource().addRegionTicket(READY, m, 3, m); } if (waited > 1200) cancel(); return done; }
                for (BlockPos p : plan.places) if (!l.getBlockState(base.offset(p)).isAir()) { cancel(); return true; }
                l.setBlock(base, plan.states[plan.core], 2 | 16); begun = Shipyard.assemble(l, List.of(base), base, Vessel.Kind.GHOST); if (begun == null) { done = true; return true; }
                begun.building = true; begun.plan = plan; begun.toughness = toughness(plan.posts.level); hold(null); return false;
            }
            ServerSubLevel s = begun.sub(l); if (s == null) { cancel(); return true; }
            for (int n = 0; placed < plan.places.length; n++) { if ((n & 7) == 7 && System.nanoTime() > until) { hold(null); return false; } int i = placed++; if (i == plan.core) continue; BlockPos q = begun.core.offset(plan.places[i]); /* a structure grows only from its edge, and the first layer reaches far beyond it */ s.getPlot().expandIfNecessary(q); if (!l.setBlock(q, plan.states[i], 2 | 16)) { cancel(); return true; } }
            for (int n = 0; joined < plan.places.length; n++) {
                if ((n & 7) == 7 && System.nanoTime() > until) { hold(null); return false; } int i = joined++; if (!(plan.states[i].getBlock() instanceof CrossCollisionBlock)) continue;
                BlockPos q = begun.core.offset(plan.places[i]); l.setBlock(q, Block.updateFromNeighbourShapes(plan.states[i], l, q), 2 | 16);
            }
            if (waited >= 0) { waited = -1; hold(null); return false; }
            // down to the sea, as deep as she will lie, so that she neither drops nor jumps when she appears
            HullProfile h = Ships.profile(s); double deep = Shipyard.draught(h, s.getMassTracker().getMass(), Ocean.density(l)); if (Double.isNaN(deep)) deep = 3; double sea = Ocean.of(l).surfaceNear(l, at.x, Ocean.seaLevel(l), at.z); if (sea < -1e6) sea = Ocean.seaLevel(l);
            hold(new Vec3(at.x, sea - deep + begun.core.getY() - h.minY, at.z)); begun.building = false; begun.lost = 0; begun.at = new Vec3(at.x, sea, at.z); Fleet.of(l).setDirty(); ship = begun; done = true; return true;
        }
        /** Keeps her upright and still with the underside of her core at a point, or in the yard. */
        private void hold(Vec3 to) {
            var s = begun.sub(l); if (s == null) return; if (to == null) to = new Vec3(base.getX() + .5, base.getY(), base.getZ() + .5); var pose = s.logicalPose(); var rp = pose.rotationPoint(); BlockPos c = begun.core;
            var pos = new org.joml.Vector3d(to.x + rp.x() - c.getX() - .5, to.y + rp.y() - c.getY(), to.z + rp.z() - c.getZ() - .5); var turn = new org.joml.Quaterniond(); var system = SubLevelContainer.getContainer(l).physicsSystem();
            system.getPipeline().teleport(s, pos, turn); pose.position().set(pos); pose.orientation().set(turn); s.updateLastPose(); s.updateBoundingBox();
            var h = system.getPhysicsHandle(s); h.addLinearAndAngularVelocity(h.getLinearVelocity(new org.joml.Vector3d()).negate(), h.getAngularVelocity(new org.joml.Vector3d()).negate()); Shipyard.still(begun);
        }
        private boolean loaded() { for (int x = c0.x; x <= c1.x; x++) for (int z = c0.z; z <= c1.z; z++) if (l.getChunkSource().getChunkNow(x, z) == null) return false; return true; }
        /** Takes away what stands already. Nothing happens to a finished ship. */
        public void cancel() {
            if (done) return; done = true; if (begun == null) return; if (begun.sub(l) != null) Shipyard.dissolve(l, begun); else Fleet.of(l).close(l, begun);
        }
    }
}
