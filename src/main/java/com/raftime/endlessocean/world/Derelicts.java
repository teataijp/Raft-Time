package com.raftime.endlessocean.world;

import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.world.OceanLayout.Hull;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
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

    public static void tick(ServerLevel l, AdventureData d) {
        if (l.getGameTime() % 100 != 0) return;
        SubLevel ship = Ships.byId(l, d.shipId);
        if (ship == null) return;
        Vec3 c = Ships.worldCenter(l, d.corePos);
        int near = 0;
        for (UUID id : List.copyOf(d.derelicts)) {
            SubLevel s = Ships.byId(l, id);
            if (s != null && s.isRemoved()) { d.derelicts.remove(id); continue; }
            if (s != null && new Vec3(s.logicalPose().position().x, 63, s.logicalPose().position().z).distanceTo(c) < 260) near++;
        }
        if (near > 0 || d.phase != AdventureData.Phase.NONE && d.phase != AdventureData.Phase.COMPLETE || d.activeTicks < 3600 || l.random.nextInt(34) != 0) return;
        double a = ShipPhysics.shipHeading(l, d, ship) + (l.random.nextDouble() - 0.5) * 1.6;
        spawn(l, d, c.add(Math.sin(a) * 90, 0, Math.cos(a) * 90), l.random);
    }

    public static ServerSubLevel spawn(ServerLevel l, AdventureData d, Vec3 at, RandomSource r) {
        int bx = Mth.floor(at.x), bz = Mth.floor(at.z);
        Ocean o = Ocean.of(l);
        for (int dx = -16; dx <= 16; dx += 8) for (int dz = -16; dz <= 16; dz += 8) if (!l.hasChunk(bx + dx >> 4, bz + dz >> 4) || o.cell(l, Math.floorDiv(bx + dx, 4), Math.floorDiv(bz + dz, 4)) < 0.9) return null;
        if (Ships.over(l, new Vec3(at.x, 63, at.z)) != null) return null;
        int k = r.nextInt(10); Hull h = k < 5 ? Hull.FISHING : k < 8 ? Hull.MERCHANT : Hull.WARSHIP;
        BlockPos base = new BlockPos(bx, 200, bz);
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
        // contents are rolled here, against the place the ship was found, so towing it changes nothing
        chests.forEach((p, main) -> { if (body.contains(p) && l.getBlockEntity(p) instanceof RandomizableContainer c) { c.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("endlessocean", main ? "chests/wreck_main" : h == Hull.WARSHIP ? "chests/wreck_war" : "chests/wreck")), r.nextLong()); c.unpackLootTable(null); } });
        int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
        for (BlockPos p : body) { x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ()); x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ()); }
        ServerSubLevel s = SubLevelAssemblyHelper.assembleBlocks(l, first, body, new BoundingBox3i(x0, y0, z0, x1, y1, z1));
        if (s == null || s.isRemoved()) {   // never leave a hull hanging in the sky
            for (BlockPos p : body) { net.minecraft.world.Clearable.tryClear(l.getBlockEntity(p)); l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16); }
            return null;
        }
        double line = s.getPlot().getBoundingBox().minY() + (h == Hull.FISHING ? 0.7 : h == Hull.MERCHANT ? 2.0 : 2.6);
        CompoundTag t = s.getUserDataTag() == null ? new CompoundTag() : s.getUserDataTag().copy();
        t.putDouble(ShipPhysics.WATERLINE, line); s.setUserDataTag(t);
        double com = s.logicalPose().rotationPoint().y;
        Adventure.place(l, s, new Vec3(at.x, o.surface(l, at.x, at.z, 0) + com - line, at.z));
        d.derelicts.add(s.getUniqueId()); d.setDirty();
        return s;
    }
}
