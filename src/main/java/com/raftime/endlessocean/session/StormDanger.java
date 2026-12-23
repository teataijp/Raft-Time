package com.raftime.endlessocean.session;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

import java.util.*;

/**
 * What a storm does to a crew that ignores it: waves against the side, gusts in open sails, lightning in the masthead.
 * Each is heard first and has an answer. With nobody aboard the ship nothing happens to it, and during the fight with the
 * Leviathan wind and lightning are only for show.
 */
public final class StormDanger {
    private StormDanger() {}
    private static final int GUST_LEAD = 40, CHARGE = 50;
    /** Times on the active-play clock; -1 means nothing is planned. */
    private static long slamAt, nextGust = -1, gustPeak = -1, nextBolt = -1, nextFar = -1, strikeAt = -1;
    private static double rogueHit = -1, gustX, gustZ, gustPower;
    private static BlockPos target; private static boolean rod;

    public static void clear() { slamAt = 0; nextGust = gustPeak = nextBolt = nextFar = strikeAt = -1; rogueHit = -1; target = null; }

    private static boolean forShow(AdventureData d) { return d.bossStorm || d.phase == AdventureData.Phase.EMERGING || d.phase == AdventureData.Phase.COMBAT || d.phase == AdventureData.Phase.DYING; }
    private static long after(ServerLevel l, AdventureData d, int min, int max) { return d.activeTicks + Mth.nextInt(l.random, min * 20, Math.max(min, max) * 20); }

    /** Living crew on the ship itself. Spectators, the dead and anyone swimming or ashore do not count. */
    private static List<ServerPlayer> aboard(ServerLevel l, SubLevel ship) {
        List<ServerPlayer> out = new ArrayList<>();
        if (ship != null) for (ServerPlayer p : l.players()) if (p.isAlive() && !p.isSpectator() && Ships.under(p) == ship) out.add(p);
        return out;
    }

    public static void tick(ServerLevel l, AdventureData d) {
        SubLevel ship = Ships.byId(l, d.shipId);
        long now = d.activeTicks;
        // whatever has already been announced runs its course
        if (gustPeak >= 0 && now >= gustPeak) { gustPeak = -1; gustHits(l, d, ship); }
        if (strikeAt >= 0) charge(l, d, ship);
        boolean show = forShow(d);
        if (!show && Weather.naturalStorm(d) && ship != null && now % 5 == 0) slams(l, d, ship);

        if (!show && !Weather.peak(d) || show && !d.bossStorm) { nextGust = nextBolt = nextFar = -1; return; }
        if (nextGust < 0) nextGust = after(l, d, 5, 20);
        if (nextBolt < 0) nextBolt = after(l, d, Math.max(5, EOConfig.BOLT_MIN.get() / 2), EOConfig.BOLT_MAX.get());
        if (nextFar < 0) nextFar = after(l, d, 2, 8);
        if (now >= nextGust) { nextGust = after(l, d, EOConfig.GUST_MIN.get(), EOConfig.GUST_MAX.get()); gust(l, d, Ocean.of(l).state.storm * Mth.nextDouble(l.random, 0.7, 1)); }
        if (now >= nextFar) { nextFar = after(l, d, 4, 14); far(l, d, ship, show); }
        if (now >= nextBolt) {
            nextBolt = after(l, d, EOConfig.BOLT_MIN.get(), EOConfig.BOLT_MAX.get());
            if (!show && !aboard(l, ship).isEmpty()) aim(l, d);
        }
    }

    // ------------------------------------------------------------ waves

    /** Blocks the sea cannot hurt. Chests, sails and weapons are passed over too, so that no wave empties a hold. */
    private static boolean spared(BlockState s) { return s.is(Reg.REINFORCED_FOUNDATION.get()) || s.hasBlockEntity(); }
    /** A tiny raft bobs over what would shake a ship. */
    private static double bulk(SubLevel ship) { return Mth.clamp(Ships.profile(ship).blocks / 40.0, 0.5, 1); }

    private static void slams(ServerLevel l, AdventureData d, SubLevel ship) {
        Ocean o = Ocean.of(l); WaveState s = o.state;
        Vec3 c = Ships.worldCenter(l, d.corePos);
        if (s.rogueActive && rogueHit != s.rogueStart) {
            var b = ship.boundingBox(); double left = WaveModel.rogueDistance((b.minX() + b.maxX()) / 2, (b.minZ() + b.maxZ()) / 2, Ocean.time(l, 0), s);
            double half = Math.abs(s.rogueDirX) * (b.maxX() - b.minX()) / 2 + Math.abs(s.rogueDirZ) * (b.maxZ() - b.minZ()) / 2;
            if (left < half + 4 && left > -8) {
                Vec3 dir = new Vec3(s.rogueDirX, 0, s.rogueDirZ);
                DeckWash.Side at = DeckWash.side(o, l, ship, c.y, dir);
                // it strikes as soon as it stands over the side, and at the latest when the crest is under the ship
                if (at != null && (at.over() > 1.5 || left < 0) && o.damping(l, c.x, c.z) > 0.5) {
                    rogueHit = s.rogueStart; slamAt = after(l, d, EOConfig.SLAM_MIN.get(), EOConfig.SLAM_MAX.get());
                    if (!aboard(l, ship).isEmpty()) slam(l, d, ship, dir, at, 2.75, 3.2, 10);
                }
                return;
            }
        }
        if (d.activeTicks < slamAt || s.storm < 0.25 || s.waveHeight < 3) return;
        Vec3 dir = DeckWash.heading(s);
        DeckWash.Side at = dir == null ? null : DeckWash.side(o, l, ship, c.y, dir);
        if (at == null || at.over() < 0.9 || aboard(l, ship).isEmpty()) return;
        slamAt = after(l, d, EOConfig.SLAM_MIN.get(), EOConfig.SLAM_MAX.get());
        slam(l, d, ship, dir, at, Mth.clamp(at.over(), 0.6, 2), 2.2, 5);
    }

    private static void slam(ServerLevel l, AdventureData d, SubLevel ship, Vec3 dir, DeckWash.Side at, double force, double radius, int limit) {
        double yaw = ShipPhysics.shipHeading(l, d, ship), along = Math.sin(yaw) * dir.x + Math.cos(yaw) * dir.z;
        // square on the beam takes all of it, bow first a third, running before the sea two thirds
        double share = 1 - (along < 0 ? 2 / 3.0 : 1 / 3.0) * along * along;
        Vec3 w = Ships.worldCenter(l, at.block());
        if (!l.getBlockState(at.block()).is(Reg.REINFORCED_FOUNDATION.get()))
            ShipDurability.blast(l, ship, w, radius, (float) (EOConfig.SLAM_DAMAGE.get() * EOConfig.STORM_DAMAGE.get() * force * share * bulk(ship)), limit, StormDanger::spared);
        l.playSound(null, w.x, w.y, w.z, Reg.SOUND_WAVE_SLAM.get(), SoundSource.WEATHER, (float) (1.2 + 0.6 * force), 0.92f + l.random.nextFloat() * 0.16f);
        l.sendParticles(ParticleTypes.SPLASH, w.x - dir.x, w.y + 1, w.z - dir.z, (int) (120 * force), 1.2, 0.8, 1.2, 0.6);
        l.sendParticles(ParticleTypes.CLOUD, w.x - dir.x, w.y + 1.2, w.z - dir.z, (int) (14 * force), 1, 0.7, 1, 0.08);
    }

    // ------------------------------------------------------------ wind

    /** Starts a gust. Everybody hears it now; it bites two seconds later. */
    public static void gust(ServerLevel l, AdventureData d, double power) {
        Vec3 run = DeckWash.heading(Ocean.of(l).state);
        double a = (run == null ? 0 : Math.atan2(run.z, run.x)) + (l.random.nextDouble() - 0.5) * 1.2;
        gustX = Math.cos(a); gustZ = Math.sin(a); gustPower = Mth.clamp(power, 0, 1); gustPeak = d.activeTicks + GUST_LEAD;
        Net.sendAll(l, new Net.Gust((float) gustPower, (float) gustX, (float) gustZ));
        if (forShow(d)) return;
        // whoever holds a wheel or a weapon has both hands on something
        for (ServerPlayer p : aboard(l, Ships.byId(l, d.shipId))) if (ShipControl.station(p) == null) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new Net.Lean((float) gustPower, (float) gustX, (float) gustZ));
    }

    private static void gustHits(ServerLevel l, AdventureData d, SubLevel ship) {
        if (forShow(d) || aboard(l, ship).isEmpty()) return;
        int open = 0;
        for (BlockPos p : List.copyOf(ShipStructure.SAILS)) {
            if (!(l.getBlockEntity(p) instanceof SailBlockEntity s) || !s.isOpen()) continue;
            open++;
            if (EOConfig.STORM_DAMAGE.get() > 0 && l.random.nextDouble() < EOConfig.SAIL_TEAR.get() * gustPower) tear(l, d, p, s);
        }
        if (d.anchorDown && d.anchorProgress >= 1) return;
        double push = gustPower * (0.4 + 0.3 * Math.min(open, 4));
        ShipPhysics.shove(ship.getUniqueId(), gustX * push, gustZ * push);
        d.yawRate += (l.random.nextBoolean() ? 1 : -1) * 0.1 * gustPower; d.setDirty();
    }

    /** A torn sail drops by itself. The cloth lasts three such tears without repair, and a sound one never goes at once. */
    private static void tear(ServerLevel l, AdventureData d, BlockPos p, SailBlockEntity s) {
        BlockState st = l.getBlockState(p);
        Vec3 w = Ships.worldCenter(l, p.above(2));
        float max = ShipDurability.maxHp(st), hp = ShipDurability.hp(d, p, st), hurt = max * 0.4f * EOConfig.STORM_DAMAGE.get().floatValue();
        s.setOpen(false);
        l.playSound(null, w.x, w.y, w.z, Reg.SOUND_SAIL_TEAR.get(), SoundSource.BLOCKS, 2f, 0.95f + l.random.nextFloat() * 0.1f);
        ShipDurability.damage(l, p, hp > max / 2 ? Math.min(hurt, hp - 1) : hurt);
    }

    // ------------------------------------------------------------ lightning

    /** A bolt into the open sea, somewhere in sight. */
    private static void far(ServerLevel l, AdventureData d, SubLevel ship, boolean show) {
        if (ship == null && l.players().isEmpty()) return;
        Vec3 c = ship != null ? Ships.worldCenter(l, d.corePos) : l.players().get(l.random.nextInt(l.players().size())).position();
        for (int i = 0; i < 8; i++) {
            double a = l.random.nextDouble() * Math.PI * 2, r = Mth.nextDouble(l.random, 40, 200), x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
            // beyond the loaded chunks there is nothing to tell land from sea, and nobody close enough to mind
            if (l.hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4) && !Ocean.of(l).isSeaColumn(l, x, z)) continue;
            // this one gives no warning, so it never comes down on top of anybody
            if (l.players().stream().anyMatch(p -> Math.hypot(p.getX() - x, p.getZ() - z) < 6)) continue;
            Vec3 w = new Vec3(x, Ocean.of(l).surface(l, x, z, 0), z);
            Net.sendAll(l, new Net.Strike(w.x, w.y, w.z, false));
            if (!show) jolt(l, w);
            return;
        }
    }

    /** Picks the highest point of the ship, or a lightning rod near it, and lets the charge build. False when that is not possible now. */
    public static boolean aim(ServerLevel l, AdventureData d) {
        SubLevel ship = Ships.byId(l, d.shipId);
        if (ship == null || strikeAt >= 0) return false;
        HullProfile h = Ships.profile(ship);
        BlockPos top = null; double best = -1e9;
        for (int x = 0; x < h.sizeX; x++) for (int z = 0; z < h.sizeZ; z++) {
            float t = h.topAt(h.minX + x + 0.5, h.minZ + z + 0.5);
            if (Float.isNaN(t)) continue;
            // a little chance, or on a flat raft it would always be the same plank
            double y = Ships.toWorld(ship.logicalPose(), new Vec3(h.minX + x + 0.5, t, h.minZ + z + 0.5)).y + l.random.nextDouble() * 0.8;
            if (y > best) { best = y; top = BlockPos.containing(h.minX + x, t - 0.5, h.minZ + z); }
        }
        if (top == null) return false;
        BlockPos near = null; double reach = EOConfig.ROD_RADIUS.get();
        for (BlockPos p : rods(ship)) { double r = Math.hypot(p.getX() - top.getX(), p.getZ() - top.getZ()); if (r <= reach) { reach = r; near = p; } }
        rod = near != null; target = rod ? near : top; strikeAt = d.activeTicks + CHARGE;
        Vec3 w = Ships.worldCenter(l, target);
        l.playSound(null, w.x, w.y, w.z, Reg.SOUND_CHARGE.get(), SoundSource.WEATHER, 2.5f, 1f);
        return true;
    }
    private static List<BlockPos> rods(SubLevel ship) {
        List<BlockPos> out = new ArrayList<>();
        for (PlotChunkHolder c : ship.getPlot().getLoadedChunks()) c.getChunk().findBlocks(s -> s.is(Blocks.LIGHTNING_ROD), (p, s) -> out.add(p.immutable()));
        return out;
    }

    private static void charge(ServerLevel l, AdventureData d, SubLevel ship) {
        if (ship == null || target == null) { strikeAt = -1; return; }
        Vec3 w = Ships.toWorld(ship.logicalPose(), Vec3.atCenterOf(target).add(0, 0.5, 0));
        long left = strikeAt - d.activeTicks;
        if (left > 0) {
            double k = 1 - left / (double) CHARGE;
            l.sendParticles(ParticleTypes.ELECTRIC_SPARK, w.x, w.y + 0.2, w.z, 2 + (int) (16 * k * k), 0.25 + 0.6 * k, 0.2 + 0.5 * k, 0.25 + 0.6 * k, 0.05 + 0.25 * k);
            return;
        }
        BlockPos at = target; strikeAt = -1; target = null;
        Net.sendAll(l, new Net.Strike(w.x, w.y, w.z, true));
        double scale = EOConfig.STORM_DAMAGE.get();
        if (rod || scale <= 0 || forShow(d)) return;
        List<ServerPlayer> crew = aboard(l, ship);
        for (ServerPlayer p : crew) {
            // it runs down the mast, so what counts is how close someone stands to the foot of it
            double r = Math.hypot(p.getX() - w.x, p.getZ() - w.z);
            if (r < 4 && p.getY() < w.y + 3 && p.getY() > w.y - 9 && open(l, p)) p.hurt(l.damageSources().lightningBolt(), (float) (EOConfig.BOLT_HEARTS.get() * 2 * scale * (1 - r / 4)));
        }
        jolt(l, w);
        if (crew.isEmpty()) return;
        BlockState s = l.getBlockState(at);
        if (s.getBlock() instanceof SailBlock) { BlockPos foot = at.below(s.getValue(SailBlock.PART)); if (l.getBlockEntity(foot) instanceof SailBlockEntity be) tear(l, d, foot, be); }
        else ShipDurability.blast(l, ship, Ships.worldCenter(l, at), 2.2, (float) (EOConfig.BOLT_HULL.get() * scale * bulk(ship)), 4, StormDanger::spared);
    }

    /** Nothing overhead. */
    private static boolean open(ServerLevel l, ServerPlayer p) {
        Vec3 a = p.getEyePosition();
        return l.clip(new ClipContext(a, a.add(0, 40, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }

    /** Sea water carries some of it to swimmers close by. */
    private static void jolt(ServerLevel l, Vec3 w) {
        double scale = EOConfig.STORM_DAMAGE.get();
        if (scale > 0) for (ServerPlayer p : l.players()) {
            double r = p.position().distanceTo(w);
            if (r < 10 && p.isAlive() && !p.isSpectator() && p.isInWater() && Ships.under(p) == null) p.hurt(l.damageSources().lightningBolt(), (float) (4 * scale * (1 - r / 10)));
        }
    }
}
