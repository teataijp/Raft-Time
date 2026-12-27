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
    /** What hangs over one ship. Times are on the active-play clock; -1 means nothing is planned. */
    public static final class Exposure { long slamAt, nextBolt = -1, strikeAt = -1; double rogueHit = -1; BlockPos target; boolean rod; }
    /** Wind and distant lightning are the same for everyone. */
    private static long nextGust = -1, gustPeak = -1, nextFar = -1; private static double gustX, gustZ, gustPower;

    public static void clear() { nextGust = gustPeak = nextFar = -1; }

    private static boolean forShow(SeaData d) { return d.bossStorm; }
    private static long after(ServerLevel l, SeaData d, int min, int max) { return d.activeTicks + Mth.nextInt(l.random, min * 20, Math.max(min, max) * 20); }

    /** Ships in open water with somebody aboard. Weather only harms these: a ship left alone, and one in a sheltered lagoon, is safe. */
    private static List<Vessel> exposed(ServerLevel l) { List<Vessel> out = new ArrayList<>(); for (Vessel v : Fleet.of(l).all()) if (!v.crew.isEmpty() && !v.sinking && v.loaded(l) && Ocean.of(l).damping(l, v.at.x, v.at.z) > 0.4) out.add(v); return out; }

    public static void tick(ServerLevel l, SeaData d) {
        long now = d.activeTicks; boolean show = forShow(d), rough = !show && Weather.naturalStorm(d), peak = !show && Weather.peak(d);
        List<Vessel> out = rough || gustPeak >= 0 ? exposed(l) : List.of();
        // whatever has already been announced runs its course
        if (gustPeak >= 0 && now >= gustPeak) { gustPeak = -1; if (!show) for (Vessel v : out) gustHits(l, d, v); }
        for (Vessel v : Fleet.of(l).all()) if (v.storm.strikeAt >= 0) charge(l, d, v);
        for (Vessel v : out) {
            if (rough && (now + v.id.hashCode()) % 5 == 0) slams(l, d, v);
            if (!peak) { v.storm.nextBolt = -1; continue; }
            if (v.storm.nextBolt < 0) v.storm.nextBolt = after(l, d, Math.max(5, EOConfig.BOLT_MIN.get() / 2), EOConfig.BOLT_MAX.get());
            if (now >= v.storm.nextBolt) { v.storm.nextBolt = after(l, d, EOConfig.BOLT_MIN.get(), EOConfig.BOLT_MAX.get()); aim(l, d, v); }
        }
        if (!show && !peak) { nextGust = nextFar = -1; return; }
        if (nextGust < 0) nextGust = after(l, d, 5, 20);
        if (nextFar < 0) nextFar = after(l, d, 2, 8);
        if (now >= nextGust) { nextGust = after(l, d, EOConfig.GUST_MIN.get(), EOConfig.GUST_MAX.get()); gust(l, d, Ocean.of(l).state.storm * Mth.nextDouble(l.random, 0.7, 1)); }
        if (now >= nextFar) { nextFar = after(l, d, 4, 14); far(l, show); }
    }

    // ------------------------------------------------------------ waves

    /** Blocks the sea cannot hurt. Chests, sails and weapons are passed over too, so that no wave empties a hold. */
    private static boolean spared(BlockState s) { return s.is(Reg.REINFORCED_FOUNDATION.get()) || s.hasBlockEntity(); }
    /** A tiny raft bobs over what would shake a ship. */
    private static double bulk(SubLevel ship) { return Mth.clamp(Ships.profile(ship).blocks / 40.0, 0.5, 1); }

    private static void slams(ServerLevel l, SeaData d, Vessel v) {
        SubLevel ship = v.sub(l); Exposure x = v.storm; if (ship == null) return;
        Ocean o = Ocean.of(l); WaveState s = o.state;
        Vec3 c = Ships.worldCenter(l, v.heart(ship));
        if (s.rogueActive && x.rogueHit != s.rogueStart) {
            var b = ship.boundingBox(); double left = WaveModel.rogueDistance((b.minX() + b.maxX()) / 2, (b.minZ() + b.maxZ()) / 2, Ocean.time(l, 0), s);
            double half = Math.abs(s.rogueDirX) * (b.maxX() - b.minX()) / 2 + Math.abs(s.rogueDirZ) * (b.maxZ() - b.minZ()) / 2;
            if (left < half + 4 && left > -8) {
                Vec3 dir = new Vec3(s.rogueDirX, 0, s.rogueDirZ);
                DeckWash.Side at = DeckWash.side(o, l, ship, c.y, dir);
                // it strikes as soon as it stands over the side, and at the latest when the crest is under the ship
                if (at != null && (at.over() > 1.5 || left < 0) && o.damping(l, c.x, c.z) > 0.5) {
                    x.rogueHit = s.rogueStart; x.slamAt = after(l, d, EOConfig.SLAM_MIN.get(), EOConfig.SLAM_MAX.get());
                    slam(l, v, ship, dir, at, 2.75, 3.2, 10);
                }
                return;
            }
        }
        if (d.activeTicks < x.slamAt || s.storm < 0.25 || s.waveHeight < 3) return;
        Vec3 dir = DeckWash.heading(s);
        DeckWash.Side at = dir == null ? null : DeckWash.side(o, l, ship, c.y, dir);
        if (at == null || at.over() < 0.9) return;
        x.slamAt = after(l, d, EOConfig.SLAM_MIN.get(), EOConfig.SLAM_MAX.get());
        slam(l, v, ship, dir, at, Mth.clamp(at.over(), 0.6, 2), 2.2, 5);
    }

    private static void slam(ServerLevel l, Vessel v, SubLevel ship, Vec3 dir, DeckWash.Side at, double force, double radius, int limit) {
        double yaw = v.yaw, along = Math.sin(yaw) * dir.x + Math.cos(yaw) * dir.z;
        // square on the beam takes all of it, bow first a third, running before the sea two thirds
        double share = 1 - (along < 0 ? 2 / 3.0 : 1 / 3.0) * along * along;
        Vec3 w = Ships.worldCenter(l, at.block());
        if (!l.getBlockState(at.block()).is(Reg.REINFORCED_FOUNDATION.get()))
            ShipDurability.blast(l, ship, w, radius, (float) (EOConfig.SLAM_DAMAGE.get() * EOConfig.STORM_DAMAGE.get() * force * share * bulk(ship)), limit, ShipDurability.Cause.WEATHER, StormDanger::spared);
        l.playSound(null, w.x, w.y, w.z, Reg.SOUND_WAVE_SLAM.get(), SoundSource.WEATHER, (float) (1.2 + 0.6 * force), 0.92f + l.random.nextFloat() * 0.16f);
        l.sendParticles(ParticleTypes.SPLASH, w.x - dir.x, w.y + 1, w.z - dir.z, (int) (120 * force), 1.2, 0.8, 1.2, 0.6);
        l.sendParticles(ParticleTypes.CLOUD, w.x - dir.x, w.y + 1.2, w.z - dir.z, (int) (14 * force), 1, 0.7, 1, 0.08);
    }

    // ------------------------------------------------------------ wind

    /** Starts a gust. Everybody hears it now; it bites two seconds later. */
    public static void gust(ServerLevel l, SeaData d, double power) {
        Vec3 run = DeckWash.heading(Ocean.of(l).state);
        double a = (run == null ? 0 : Math.atan2(run.z, run.x)) + (l.random.nextDouble() - 0.5) * 1.2;
        gustX = Math.cos(a); gustZ = Math.sin(a); gustPower = Mth.clamp(power, 0, 1); gustPeak = d.activeTicks + GUST_LEAD;
        Net.sendAll(l, new Net.Gust((float) gustPower, (float) gustX, (float) gustZ));
        if (forShow(d)) return;
        // whoever holds a wheel or a weapon has both hands on something
        for (Vessel v : exposed(l)) for (ServerPlayer p : v.crew) if (ShipControl.station(p) == null) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new Net.Lean((float) gustPower, (float) gustX, (float) gustZ));
    }

    private static void gustHits(ServerLevel l, SeaData d, Vessel v) {
        double open = 0;
        for (BlockPos p : List.copyOf(v.sails)) {
            if (!(l.getBlockEntity(p) instanceof SailBlockEntity s) || !s.isOpen()) continue;
            open += s.size().power;
            if (EOConfig.STORM_DAMAGE.get() > 0 && l.random.nextDouble() < EOConfig.SAIL_TEAR.get() * gustPower) tear(l, p, s);
        }
        // the wind takes hold of the canvas high up: the ship slips aside and lies over
        double push = gustPower * (0.5 + 8 * Math.min(6, open) / (20 + v.mass()));
        if (!v.holding) ShipPhysics.shove(v, gustX * push, gustZ * push, (l.random.nextBoolean() ? 1 : -1) * 0.1 * gustPower);
        double lean = Math.min(0.2, 0.04 + open * 6 / (60 + v.mass() * 4)) * gustPower; ShipPhysics.push(v, 0, 0, 0, gustZ * lean, 0, -gustX * lean);
    }

    /** A torn sail drops by itself. The cloth lasts three such tears without repair, and a sound one never goes at once. */
    private static void tear(ServerLevel l, BlockPos p, SailBlockEntity s) {
        BlockState st = l.getBlockState(p);
        Vec3 w = Ships.worldCenter(l, p.above(s.size().height / 2));
        Vessel of = Fleet.at(l, p); float max = ShipDurability.maxHp(of, st), hp = ShipDurability.hp(l, p), hurt = max / (float) Upgrades.factor(of, Upgrades.Kind.HULL) * 0.4f * EOConfig.STORM_DAMAGE.get().floatValue();
        s.setOpen(false);
        l.playSound(null, w.x, w.y, w.z, Reg.SOUND_SAIL_TEAR.get(), SoundSource.BLOCKS, 2f, 0.95f + l.random.nextFloat() * 0.1f);
        ShipDurability.damage(l, p, hp > max / 2 ? Math.min(hurt, hp - 1) : hurt, ShipDurability.Cause.WEATHER);
    }

    // ------------------------------------------------------------ lightning

    /** A bolt into the open sea, somewhere in sight. */
    private static void far(ServerLevel l, boolean show) {
        if (l.players().isEmpty()) return;
        Vec3 c = l.players().get(l.random.nextInt(l.players().size())).position();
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
    public static boolean aim(ServerLevel l, SeaData d, Vessel v) {
        SubLevel ship = v.sub(l); Exposure e = v.storm;
        if (ship == null || e.strikeAt >= 0) return false;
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
        e.rod = near != null; e.target = e.rod ? near : top; e.strikeAt = d.activeTicks + CHARGE;
        Vec3 w = Ships.worldCenter(l, e.target);
        l.playSound(null, w.x, w.y, w.z, Reg.SOUND_CHARGE.get(), SoundSource.WEATHER, 2.5f, 1f);
        return true;
    }
    private static List<BlockPos> rods(SubLevel ship) {
        List<BlockPos> out = new ArrayList<>();
        for (PlotChunkHolder c : ship.getPlot().getLoadedChunks()) c.getChunk().findBlocks(s -> s.is(Blocks.LIGHTNING_ROD), (p, s) -> out.add(p.immutable()));
        return out;
    }

    private static void charge(ServerLevel l, SeaData d, Vessel v) {
        SubLevel ship = v.sub(l); Exposure e = v.storm; if (ship == null || e.target == null) { e.strikeAt = -1; return; }
        Vec3 w = Ships.toWorld(ship.logicalPose(), Vec3.atCenterOf(e.target).add(0, 0.5, 0));
        long left = e.strikeAt - d.activeTicks;
        if (left > 0) {
            double k = 1 - left / (double) CHARGE;
            l.sendParticles(ParticleTypes.ELECTRIC_SPARK, w.x, w.y + 0.2, w.z, 2 + (int) (16 * k * k), 0.25 + 0.6 * k, 0.2 + 0.5 * k, 0.25 + 0.6 * k, 0.05 + 0.25 * k);
            return;
        }
        BlockPos at = e.target; e.strikeAt = -1; e.target = null;
        Net.sendAll(l, new Net.Strike(w.x, w.y, w.z, true));
        double scale = EOConfig.STORM_DAMAGE.get();
        if (e.rod || scale <= 0 || forShow(d)) return;
        for (ServerPlayer p : v.crew) {
            // it runs down the mast, so what counts is how close someone stands to the foot of it
            double r = Math.hypot(p.getX() - w.x, p.getZ() - w.z);
            if (r < 4 && p.getY() < w.y + 3 && p.getY() > w.y - 9 && open(l, p)) p.hurt(l.damageSources().lightningBolt(), (float) (EOConfig.BOLT_HEARTS.get() * 2 * scale * (1 - r / 4)));
        }
        jolt(l, w);
        if (v.crew.isEmpty()) return;
        BlockState s = l.getBlockState(at);
        if (s.getBlock() instanceof SailBlock) { BlockPos foot = at.below(s.getValue(SailBlock.PART)); if (l.getBlockEntity(foot) instanceof SailBlockEntity be) tear(l, foot, be); }
        else ShipDurability.blast(l, ship, Ships.worldCenter(l, at), 2.2, (float) (EOConfig.BOLT_HULL.get() * scale * bulk(ship)), 4, ShipDurability.Cause.WEATHER, StormDanger::spared);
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
