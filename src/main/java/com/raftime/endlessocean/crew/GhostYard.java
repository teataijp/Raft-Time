package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Builds ghost ships: black hulls with a verdigris belt, whale ribs standing out of their sides, and cold lanterns.
 * 0 is the Wisp, an open cutter with one gun; 1 the Mourner, two masts and four guns; 2 the Tidewarden, a high-sterned ship with six guns and
 * a ballista. The bow points south while building. Sails, wheel and guns are those players build with, so the wreck is worth a dive.
 */
final class GhostYard {
    private GhostYard() {}
    static final int[] HALF = {6, 9, 13}, BEAM = {2, 3, 4}, DEEP = {2, 3, 4}, CREW = {2, 5, 9};

    private static int width(int size, int y, int z) {
        double h = HALF[size], t = z > 0 ? 1 - Math.pow(z / (h + 1), size == 0 ? 2.2 : 2.8) : 1 - 0.35 * Math.pow(-z / (h + 1), 3);
        return Math.abs(z) > h ? -1 : (int) Math.round(BEAM[size] * t * (0.6 + 0.4 * Math.min(1, (y + 0.4) / DEEP[size])));
    }
    private static boolean in(int size, int x, int y, int z) { return y >= 0 && Math.abs(x) <= width(size, Math.min(y, DEEP[size]), z); }

    /** The plan as places relative to the middle of the keel. Chests are kept apart, with their loot. */
    static Map<BlockPos, BlockState> plan(int size, RandomSource r, Map<BlockPos, String> chests) {
        Map<BlockPos, BlockState> b = new LinkedHashMap<>(); int h = HALF[size], d = DEEP[size], w = BEAM[size], deck = d + 1;
        BlockState hull = Blocks.DARK_OAK_PLANKS.defaultBlockState(), belt = Blocks.WARPED_PLANKS.defaultBlockState(), rail = Blocks.WARPED_FENCE.defaultBlockState(), bone = Blocks.BONE_BLOCK.defaultBlockState(), lamp = Blocks.SOUL_LANTERN.defaultBlockState();
        // hull and deck: every cell of the solid shape that has open air or water beside or below it
        for (int z = -h; z <= h; z++) for (int y = 0; y <= d; y++) for (int x = -w; x <= w; x++) {
            if (!in(size, x, y, z)) continue; boolean shell = y == 0 || y == d || !in(size, x - 1, y, z) || !in(size, x + 1, y, z) || !in(size, x, y, z - 1) || !in(size, x, y, z + 1) || !in(size, x, y - 1, z);
            if (shell) b.put(new BlockPos(x, y, z), y == d - 1 && size > 0 || y == d && (Math.abs(x) == width(size, d, z) || size == 0) ? belt : hull);
        }
        // a hatch into the hold with a ladder on a post
        int hz = size == 0 ? -3 : -2; for (int y = 1; y < d; y++) { b.put(new BlockPos(0, y, hz - 1), Blocks.DARK_OAK_LOG.defaultBlockState()); b.put(new BlockPos(0, y, hz), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH)); } b.remove(new BlockPos(0, d, hz));
        // rail with gaps for the guns
        Set<Integer> ports = size == 0 ? Set.of() : size == 1 ? Set.of(-3, 3) : Set.of(-5, 1, 6);
        for (int z = -h; z <= h; z++) { int e = width(size, d, z); for (int x = -e; x <= e; x++) { boolean edge = Math.abs(x) == e || Math.abs(x) > width(size, d, z + 1) || Math.abs(x) > width(size, d, z - 1); if (edge && !(ports.contains(z) && Math.abs(x) == e)) b.put(new BlockPos(x, deck, z), rail); } }
        for (int z : ports) for (int s : new int[]{-1, 1}) b.put(new BlockPos(s * width(size, d, z), deck, z), Reg.CANNON.get().defaultBlockState().setValue(WeaponBlock.FACING, s > 0 ? Direction.EAST : Direction.WEST));
        if (size == 0) { b.remove(new BlockPos(0, deck, h)); b.put(new BlockPos(0, deck, h - 2), Reg.CANNON.get().defaultBlockState().setValue(WeaponBlock.FACING, Direction.SOUTH)); }
        // masts
        int[] at = size == 0 ? new int[]{1} : size == 1 ? new int[]{-5, 5} : new int[]{-3, 4, 9}; for (int i = 0; i < at.length; i++) { SailBlock s = (size == 2 && i < 2 ? Reg.LARGE_SAIL : Reg.MEDIUM_SAIL).get(); for (int p = 0; p < s.size.height; p++) b.put(new BlockPos(0, deck + p, at[i]), s.defaultBlockState().setValue(SailBlock.FACING, Direction.SOUTH).setValue(SailBlock.PART, p)); }
        // whale ribs out of the sides, bent inward at the top
        for (int z = -h + 3; z <= h - 3; z += size == 0 ? 3 : 4) { if (ports.contains(z)) continue; int e = width(size, d, z); for (int s : new int[]{-1, 1}) { for (int y = d - 1; y <= deck + size; y++) b.put(new BlockPos(s * (e + 1), y, z), bone); b.put(new BlockPos(s * e, deck + size + 1, z), bone); } }
        // a beak of bone with a lantern under it
        for (int i = 1; i <= size + 2; i++) b.put(new BlockPos(0, d + i / 2, h + i), bone.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z)); b.put(new BlockPos(0, d + (size + 2) / 2 - 1, h + size + 2), lamp.setValue(LanternBlock.HANGING, true));
        for (int i = 1; i <= size + 2; i++) if (i / 2 != (i - 1) / 2) b.put(new BlockPos(0, d + i / 2, h + i - 1), bone.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        // the stern: a cabin with a lantern row, and torn pennants
        if (size > 0) {
            int z1 = -h + (size == 1 ? 3 : 5), e = width(size, d, -h + 1) - 1, high = 3;
            for (int z = -h + 1; z <= z1; z++) for (int x = -e; x <= e; x++) for (int y = 0; y < high; y++) { boolean wall = Math.abs(x) == e || z == -h + 1 || z == z1, roof = y == high - 1; if (!wall && !roof) { b.remove(new BlockPos(x, deck + y, z)); continue; } if (z == z1 && x == 0 && !roof) { b.remove(new BlockPos(x, deck + y, z)); continue; } b.put(new BlockPos(x, deck + y, z), roof ? belt : y == 1 && (x + z & 1) == 0 ? Blocks.CYAN_STAINED_GLASS.defaultBlockState() : hull); }
            for (int x = -e; x <= e; x += 2) b.put(new BlockPos(x, deck + high, -h + 1), lamp);
            chests.put(new BlockPos(0, deck, -h + 2), "ghost_captain"); if (size == 2) b.put(new BlockPos(0, deck + high, z1 - 1), Reg.BALLISTA.get().defaultBlockState().setValue(WeaponBlock.FACING, Direction.NORTH));
        } else { b.put(new BlockPos(0, deck, -h), lamp); }
        for (int x : new int[]{-w, w}) if (size > 0) for (int y = 0; y < 2 + r.nextInt(3); y++) b.put(new BlockPos(x, deck + size + 2 + y, -h + 3), y == 0 ? bone : r.nextInt(3) == 0 ? Blocks.COBWEB.defaultBlockState() : Blocks.GRAY_WOOL.defaultBlockState());
        // cargo
        if (size == 0) chests.put(new BlockPos(1, 1, -1), "ghost"); else { chests.put(new BlockPos(-1, 1, 1), "ghost"); chests.put(new BlockPos(1, 1, 3), "ghost_powder"); if (size == 2) { chests.put(new BlockPos(-2, 1, -4), "ghost"); chests.put(new BlockPos(2, 1, -5), "ghost"); } }
        chests.keySet().forEach(p -> b.put(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH)));
        b.put(new BlockPos(0, 0, -h - 1), Reg.RUDDER.get().defaultBlockState().setValue(RudderBlock.FACING, Direction.SOUTH)); b.put(new BlockPos(0, 0, 0), Reg.RAFT_CORE.get().defaultBlockState().setValue(RaftCoreBlock.FACING, Direction.SOUTH));
        // only what hangs together may sail
        Set<BlockPos> body = new HashSet<>(); ArrayDeque<BlockPos> q = new ArrayDeque<>(); q.add(BlockPos.ZERO); body.add(BlockPos.ZERO);
        while (!q.isEmpty()) { BlockPos p = q.poll(); for (BlockPos n : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) if (p.distManhattan(n) <= 2 && b.containsKey(n) && !body.contains(n)) { BlockPos i = n.immutable(); body.add(i); q.add(i); } }
        b.keySet().retainAll(body); chests.keySet().retainAll(body); return b;
    }

    static Vessel build(ServerLevel l, Vec3 at, int size, RandomSource r) {
        Map<BlockPos, String> chests = new LinkedHashMap<>(); Map<BlockPos, BlockState> plan = plan(size, r, chests); BlockPos base = BlockPos.containing(at.x, l.getMaxBuildHeight() - 60, at.z);
        for (BlockPos p : plan.keySet()) if (!l.getBlockState(base.offset(p)).isAir()) return null;
        List<BlockPos> all = new ArrayList<>(); plan.forEach((p, s) -> { BlockPos q = base.offset(p); l.setBlock(q, s, 2 | 16); all.add(q); });
        for (BlockPos p : all) { BlockState s = l.getBlockState(p); if (s.getBlock() instanceof CrossCollisionBlock) l.setBlock(p, Block.updateFromNeighbourShapes(s, l, p), 2 | 16); }
        // ordinary chests with an ordinary loot table: the pack's own chest handling gives every player their share
        chests.forEach((p, t) -> { if (l.getBlockEntity(base.offset(p)) instanceof RandomizableContainer c) c.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "chests/" + t)), r.nextLong()); });
        Vessel v = Shipyard.assemble(l, all, base, Vessel.Kind.GHOST); if (v == null) return null; Shipyard.afloat(l, v, new Vec3(at.x, com.raftime.endlessocean.ocean.Ocean.seaLevel(l), at.z)); return v;
    }
}
