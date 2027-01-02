package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.neoforged.neoforge.common.Tags;

/** Structural hit points for blocks that are part of a moving vessel. */
public final class ShipDurability {
    private ShipDurability() {}
    /** Wear per tick from a Leviathan beam held on one block. A plank lasts half a second. */
    public static final float BEAM = 5;

    public static float maxHp(BlockState s) {
        if (s.is(Reg.RAFT_CORE.get())) return Float.POSITIVE_INFINITY;
        if (s.is(Reg.REINFORCED_FOUNDATION.get())) return 200;
        if (s.is(Reg.FOUNDATION.get())) return 75;
        if (s.is(Blocks.OBSIDIAN) || s.is(Blocks.CRYING_OBSIDIAN) || s.is(Blocks.NETHERITE_BLOCK) || s.is(Blocks.END_PORTAL_FRAME)) return 1000;
        if (s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES)) return 10;
        if (s.is(BlockTags.PLANKS)) return 50;
        if (s.is(BlockTags.LOGS)) return 65;
        if (s.is(BlockTags.WOOL) || s.is(BlockTags.LEAVES)) return 15;
        if (s.getSoundType() == SoundType.METAL || s.is(BlockTags.NEEDS_IRON_TOOL) || s.is(Tags.Blocks.STORAGE_BLOCKS_IRON)) return 250;
        if (s.is(BlockTags.MINEABLE_WITH_PICKAXE)) return 100;
        if (s.is(BlockTags.MINEABLE_WITH_AXE)) return 50;
        return 25;
    }

    /** The same on a certain ship, which may be tougher than others. Null for no ship. */
    public static float maxHp(Vessel v, BlockState s) { return v == null ? maxHp(s) : (float) (maxHp(s) * v.toughness * Upgrades.factor(v, Upgrades.Kind.HULL)); }

    /** Where a blow comes from. Unless one of its own people is aboard, only other players may harm a ship: a stranger on deck does not lay it open to storms and ghosts. */
    public enum Cause { PLAYER, CREATURE, WEATHER, IMPACT }
    public static boolean mayHarm(Vessel v, Cause c) {
        if (v == null || c == Cause.PLAYER || v.kind == Vessel.Kind.GHOST && c != Cause.WEATHER) return true;
        return v.kind == Vessel.Kind.CREWED && v.owner != null ? v.crew.stream().anyMatch(p -> Diplomacy.owns(v, p.getUUID())) : !v.crew.isEmpty();
    }

    public static float hp(ServerLevel level, BlockPos pos) { Vessel v = Fleet.at(level, pos); return maxHp(v, level.getBlockState(pos)) - (v == null ? 0 : v.worn(pos)); }

    /** Applies damage at a block inside a vessel. Returns true when the block broke. */
    public static boolean damage(ServerLevel level, BlockPos pos, float amount, Cause cause) {
        BlockState s = level.getBlockState(pos);
        if (s.isAir() || amount <= 0 || Float.isInfinite(maxHp(s))) return false;
        Vessel v = Fleet.at(level, pos); if (v == null || v.sinking || Graves.is(v, pos) || !mayHarm(v, cause) || (cause == Cause.WEATHER || cause == Cause.IMPACT) && Fittings.armoured(v)) return false;
        // the loot of a pirate is what the fight is about: her chests go down with her instead of spilling into the sea
        if (v.kind == Vessel.Kind.GHOST && s.hasBlockEntity() && level.getBlockEntity(pos) instanceof net.minecraft.world.RandomizableContainer) return false;
        if (cause == Cause.PLAYER || cause == Cause.CREATURE) v.foughtAt = level.getGameTime();
        float total = v.worn(pos) + amount;
        Fleet.of(level).setDirty();
        if (total >= maxHp(v, s)) {
            v.damage.remove(pos.asLong());
            crack(level, pos, -1);
            if (s.blocksMotion()) v.lost += Motion.BLOCK;
            level.destroyBlock(pos, v == null || v.kind != Vessel.Kind.GHOST); // no litter of splinters around pirates: their loot is in their chests
            return true;
        }
        v.damage.put(pos.asLong(), total);
        crack(level, pos, stage(total, maxHp(v, s)));
        return false;
    }

    /** Area damage around a world point, limited to a number of blocks so one hit can never erase a ship. */
    public static int blast(ServerLevel level, SubLevel sub, Vec3 world, double radius, float centre, int limit, Cause cause) { return blast(level, sub, world, radius, centre, limit, cause, s -> false); }
    /** The same, passing over blocks that this kind of blow does not harm. */
    public static int blast(ServerLevel level, SubLevel sub, Vec3 world, double radius, float centre, int limit, Cause cause, java.util.function.Predicate<BlockState> spare) {
        Vec3 l = Ships.toLocal(sub.logicalPose(), world);
        java.util.List<BlockPos> hits = new java.util.ArrayList<>();
        int r = (int) Math.ceil(radius);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(l).offset(-r, -r, -r), BlockPos.containing(l).offset(r, r, r)))
            if (p.getCenter().distanceTo(l) <= radius && !level.getBlockState(p).isAir() && !spare.test(level.getBlockState(p))) hits.add(p.immutable());
        hits.sort(java.util.Comparator.comparingDouble(p -> p.getCenter().distanceToSqr(l)));
        int broken = 0;
        for (int i = 0; i < Math.min(limit, hits.size()); i++) {
            double k = 1 - hits.get(i).getCenter().distanceTo(l) / (radius + 0.5);
            if (damage(level, hits.get(i), (float) (centre * Math.max(0.15, k)), cause)) broken++;
        }
        return broken;
    }

    /** A hull ran into something. The blow is momentum: what a galleon hardly feels stoves a raft in. */
    static void collision(ServerLevel level, Vessel v, SubLevel ship, Vec3 dir, double speed, double blow) {
        Vec3 at = Ships.toWorld(ship.logicalPose(), leading(ship, Ships.dirToLocal(ship.logicalPose(), dir)));
        Vessel other = null; var b = ship.boundingBox();
        for (Vessel o : Fleet.of(level).near(level, v.at, 160)) { SubLevel s = o == v ? null : o.sub(level); if (s == null) continue; var c = s.boundingBox(); if (c.minX() < b.maxX() + 1 && c.maxX() > b.minX() - 1 && c.minZ() < b.maxZ() + 1 && c.maxZ() > b.minZ() - 1) { other = o; break; } }
        Cause cause = other != null && other.kind == Vessel.Kind.CREWED && !other.crew.isEmpty() ? Cause.PLAYER : other != null && other.kind == Vessel.Kind.GHOST ? Cause.CREATURE : Cause.IMPACT;
        if (cause == Cause.PLAYER) Diplomacy.wrong(level, v, other);
        // pirates handle their ships badly enough to bump into people, which should cost those a plank and not the ship
        if (other != null && other.kind == Vessel.Kind.GHOST && v.kind == Vessel.Kind.CREWED) blow *= 0.15;
        // a player's ship that touches ground gently is scratched, whatever she weighs: only the blow of another hull, or of some speed, breaks timber
        boolean ground = other == null && v.kind == Vessel.Kind.CREWED; double soft = ground ? EOConfig.SOFT_TOUCH.get() : 0; int most = Knock.most(speed, blow, soft); v.knock = speed; v.knocked = 0;
        // one grounding is one blow: a long scrape along a reef costs no more timber than its hardest knock would alone
        if (ground && soft > 0) { if (level.getGameTime() - v.groundAt > Knock.APART) v.gave = 0; v.groundAt = level.getGameTime(); most -= v.gave; }
        if (most <= 0) { if (!Fittings.armoured(v)) scrape(level, v, ship, at, (float) (4 + 3 * speed)); level.playSound(null, at.x, at.y, at.z, Reg.SOUND_CRASH.get(), SoundSource.BLOCKS, 0.5f, 1.2f); return; }
        // netherite plates: the other side takes the blow, whoever it is
        if (!Fittings.armoured(v)) { v.knocked = blast(level, ship, at, Knock.radius(blow), (float) (Knock.force(speed, blow, soft) * EOConfig.RAM_DAMAGE.get()), most, cause); if (ground) v.gave += v.knocked; }
        level.playSound(null, at.x, at.y, at.z, Reg.SOUND_CRASH.get(), SoundSource.BLOCKS, 2f, 0.9f);
    }

    /** Wears the few blocks nearest to a point, but none beyond half of what it can bear, however often it happens. */
    private static void scrape(ServerLevel level, Vessel v, SubLevel ship, Vec3 world, float amount) {
        if (!mayHarm(v, Cause.IMPACT)) return; Vec3 l = Ships.toLocal(ship.logicalPose(), world);
        for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(l).offset(-1, -1, -1), BlockPos.containing(l).offset(1, 1, 1))) {
            BlockState s = level.getBlockState(q); if (s.isAir() || q.getCenter().distanceTo(l) > 1.2) continue; float max = maxHp(v, s), had = v.worn(q), now = Math.min(max / 2, had + amount * EOConfig.RAM_DAMAGE.get().floatValue());
            if (Float.isInfinite(max) || now <= had) continue; BlockPos p = q.immutable(); v.damage.put(p.asLong(), now); crack(level, p, stage(now, max)); Fleet.of(level).setDirty();
        }
    }

    /** The outermost hull block in a local direction, near the ship's centre line. */
    private static Vec3 leading(SubLevel ship, Vec3 dir) {
        var bb = ship.getPlot().getBoundingBox();
        Vec3 c = new Vec3((bb.minX() + bb.maxX() + 1) / 2.0, 0, (bb.minZ() + bb.maxZ() + 1) / 2.0);
        double reach = Math.max(bb.maxX() - bb.minX(), bb.maxZ() - bb.minZ()) + 2;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (double t = reach; t > 0; t -= 0.5) for (int y = bb.minY(); y <= bb.maxY(); y++) {
            m.set(Math.floor(c.x + dir.x * t), y, Math.floor(c.z + dir.z * t));
            if (!ship.getLevel().getBlockState(m).isAir()) return Vec3.atCenterOf(m);
        }
        return new Vec3(c.x, bb.minY() + 0.5, c.z);
    }

    public static boolean repair(ServerLevel level, BlockPos pos, float amount) {
        Vessel v = Fleet.at(level, pos); float cur = v == null ? 0 : v.worn(pos);
        if (cur <= 0) return false;
        cur -= amount;
        if (cur <= 0) { v.damage.remove(pos.asLong()); crack(level, pos, -1); }
        else { v.damage.put(pos.asLong(), cur); crack(level, pos, stage(cur, maxHp(v, level.getBlockState(pos)))); }
        Fleet.of(level).setDirty();
        return true;
    }

    private static int stage(float dmg, float max) { return Math.min(9, (int) (dmg / max * 10)); }

    static void crack(ServerLevel level, BlockPos pos, int stage) {
        Vec3 w = Ships.worldCenter(level, pos);
        // ids are negative so they never collide with a player's own mining animation
        int id = -2 - (Long.hashCode(pos.asLong()) & 0x3fffffff);
        for (ServerPlayer p : level.players()) if (p.position().distanceToSqr(w) < 128 * 128) p.connection.send(new ClientboundBlockDestructionPacket(id, pos, stage));
    }

    /** Clients drop crack overlays after 20 seconds, so they are refreshed for as long as the damage remains. */
    static void refresh(ServerLevel level, Vessel v) {
        for (long k : v.damage.keySet().toLongArray()) {
            BlockPos pos = BlockPos.of(k);
            if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            BlockState s = level.getBlockState(pos);
            if (s.isAir()) v.damage.remove(k); else crack(level, pos, stage(v.damage.get(k), maxHp(v, s)));
        }
    }
}
