package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.session.AdventureData;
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

    public static float hp(AdventureData d, BlockPos pos, BlockState s) { return maxHp(s) - d.damage.getOrDefault(pos.asLong(), 0f); }

    /** Applies damage at a block inside a vessel. Returns true when the block broke. */
    public static boolean damage(ServerLevel level, BlockPos pos, float amount) {
        BlockState s = level.getBlockState(pos);
        if (s.isAir() || amount <= 0 || Float.isInfinite(maxHp(s)) || Ships.containing(level, pos) == null) return false;
        AdventureData d = AdventureData.get(level.getServer());
        float total = d.damage.getOrDefault(pos.asLong(), 0f) + amount;
        d.setDirty();
        if (total >= maxHp(s)) {
            d.damage.remove(pos.asLong());
            crack(level, pos, -1);
            level.destroyBlock(pos, true);
            return true;
        }
        d.damage.put(pos.asLong(), total);
        crack(level, pos, stage(total, maxHp(s)));
        return false;
    }

    /** Area damage around a world point, limited to a number of blocks so one hit can never erase a ship. */
    public static int blast(ServerLevel level, SubLevel sub, Vec3 world, double radius, float centre, int limit) { return blast(level, sub, world, radius, centre, limit, s -> false); }
    /** The same, passing over blocks that this kind of blow does not harm. */
    public static int blast(ServerLevel level, SubLevel sub, Vec3 world, double radius, float centre, int limit, java.util.function.Predicate<BlockState> spare) {
        Vec3 l = Ships.toLocal(sub.logicalPose(), world);
        java.util.List<BlockPos> hits = new java.util.ArrayList<>();
        int r = (int) Math.ceil(radius);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(l).offset(-r, -r, -r), BlockPos.containing(l).offset(r, r, r)))
            if (p.getCenter().distanceTo(l) <= radius && !level.getBlockState(p).isAir() && !spare.test(level.getBlockState(p))) hits.add(p.immutable());
        hits.sort(java.util.Comparator.comparingDouble(p -> p.getCenter().distanceToSqr(l)));
        int broken = 0;
        for (int i = 0; i < Math.min(limit, hits.size()); i++) {
            double k = 1 - hits.get(i).getCenter().distanceTo(l) / (radius + 0.5);
            if (damage(level, hits.get(i), (float) (centre * Math.max(0.15, k)))) broken++;
        }
        return broken;
    }

    static void collision(ServerLevel level, SubLevel ship, Vec3 dir, double speed) {
        Vec3 at = Ships.toWorld(ship.logicalPose(), leading(ship, Ships.dirToLocal(ship.logicalPose(), dir)));
        blast(level, ship, at, 2.2, (float) (12 + (speed - EOConfig.IMPACT_SPEED.get()) * 20), 10);
        level.playSound(null, at.x, at.y, at.z, Reg.SOUND_CRASH.get(), SoundSource.BLOCKS, 2f, 0.9f);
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
        AdventureData d = AdventureData.get(level.getServer());
        float cur = d.damage.getOrDefault(pos.asLong(), 0f);
        if (cur <= 0) return false;
        cur -= amount;
        if (cur <= 0) { d.damage.remove(pos.asLong()); crack(level, pos, -1); }
        else { d.damage.put(pos.asLong(), cur); crack(level, pos, stage(cur, maxHp(level.getBlockState(pos)))); }
        d.setDirty();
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
    public static void refresh(ServerLevel level) {
        AdventureData d = AdventureData.get(level.getServer());
        for (long k : d.damage.keySet().toLongArray()) {
            BlockPos pos = BlockPos.of(k);
            if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            BlockState s = level.getBlockState(pos);
            if (s.isAir()) d.damage.remove(k); else crack(level, pos, stage(d.damage.get(k), maxHp(s)));
        }
    }
}
