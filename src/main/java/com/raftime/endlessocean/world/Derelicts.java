package com.raftime.endlessocean.world;

import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.world.WreckBuilder.Hull;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.*;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

import java.util.*;

/** Empty ships adrift. They are separate structures with their own blocks and chests, and never accept a crew's controls. */
public final class Derelicts {
    private Derelicts() {}

    /** Now and then one drifts into sight of a ship at sea. */
    public static void tick(ServerLevel l, SeaData d) {
        if (l.getGameTime() % 100 != 0 || d.activeTicks < 3600 || d.phase != SeaData.Phase.NONE) return;
        for (Vessel v : Fleet.of(l).all()) {
            if (v.crew.isEmpty() || v.kind != Vessel.Kind.CREWED || v.sinking || l.random.nextInt(34) != 0) continue;
            if (Fleet.of(l).all().stream().anyMatch(o -> o.kind == Vessel.Kind.DERELICT && o.at.distanceTo(v.at) < 260)) continue;
            double a = v.yaw + (l.random.nextDouble() - 0.5) * 1.6; spawn(l, v.at.add(Math.sin(a) * 90, 0, Math.cos(a) * 90), l.random); return;
        }
    }

    public static Vessel spawn(ServerLevel l, Vec3 at, RandomSource r) {
        int bx = Mth.floor(at.x), bz = Mth.floor(at.z);
        Ocean o = Ocean.of(l);
        for (int dx = -16; dx <= 16; dx += 8) for (int dz = -16; dz <= 16; dz += 8) if (!l.hasChunk(bx + dx >> 4, bz + dz >> 4) || o.cell(l, Math.floorDiv(bx + dx, 4), Math.floorDiv(bz + dz, 4)) < 0.9) return null;
        if (Ships.over(l, new Vec3(at.x, 63, at.z)) != null) return null;
        int k = r.nextInt(10); Hull h = k < 5 ? Hull.FISHING : k < 8 ? Hull.MERCHANT : Hull.WARSHIP;
        BlockPos base = new BlockPos(bx, 150, bz);
        LinkedHashSet<BlockPos> blocks = new LinkedHashSet<>();
        Map<BlockPos, Boolean> chests = new LinkedHashMap<>();
        WreckBuilder.hull(new WreckBuilder.Sink() {
            @Override public void set(int x, int y, int z, Block b) { BlockPos p = base.offset(x, y, z); if (b == Blocks.AIR) return; l.setBlock(p, b.defaultBlockState(), 2 | 16); blocks.add(p); }
            @Override public void chest(int x, int y, int z, Block b, boolean main) { set(x, y, z, b); chests.put(base.offset(x, y, z), main); }
        }, h, r, 0.03f, false);
        for (BlockPos p : blocks) { BlockState b = l.getBlockState(p); if (b.getBlock() instanceof CrossCollisionBlock) l.setBlock(p, Block.updateFromNeighbourShapes(b, l, p), 2 | 16); }
        // only one connected body may set sail
        LinkedHashSet<BlockPos> body = new LinkedHashSet<>(); ArrayDeque<BlockPos> q = new ArrayDeque<>(); BlockPos first = base.offset(0, 0, 0);
        q.add(first); body.add(first);
        while (!q.isEmpty()) { BlockPos p = q.poll(); for (BlockPos n : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) if (p.distManhattan(n) <= 2 && blocks.contains(n) && !body.contains(n)) { BlockPos i = n.immutable(); body.add(i); q.add(i); } }
        for (BlockPos p : blocks) if (!body.contains(p)) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        // ordinary chests with a loot table, which is what the pack's own chest handling expects
        chests.forEach((p, main) -> { if (body.contains(p) && l.getBlockEntity(p) instanceof RandomizableContainer c) { c.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("endlessocean", main ? "chests/wreck_main" : h == Hull.WARSHIP ? "chests/wreck_war" : "chests/wreck")), r.nextLong()); } });
        Vessel v = Shipyard.assemble(l, body, null, Vessel.Kind.DERELICT); if (v == null) return null;
        Shipyard.afloat(l, v, new Vec3(at.x, 63, at.z)); return v;
    }
}
