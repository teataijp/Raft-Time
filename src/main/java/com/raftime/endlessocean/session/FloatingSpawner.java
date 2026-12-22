package com.raftime.endlessocean.session;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.entity.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.util.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;

import java.util.List;

/** Keeps useful wreckage drifting past the crew. */
public final class FloatingSpawner {
    private FloatingSpawner() {}

    public static void tick(ServerLevel l, AdventureData d) {
        if (l.getGameTime() % 20 != 0) return;
        SubLevel ship = Ships.byId(l, d.shipId);
        if (ship == null) return;
        Vec3 c = Ships.worldCenter(l, d.corePos);
        List<FloatingEntity> all = l.getEntitiesOfClass(FloatingEntity.class, new AABB(c, c).inflate(190, 60, 190));
        int near = 0;
        for (FloatingEntity e : all) {
            double dist = e.position().distanceTo(c);
            if (dist < 62 && !e.isCaught()) near++;
            boolean crewNear = false;
            for (ServerPlayer p : l.players()) if (p.distanceTo(e) < 100) crewNear = true;
            // a box the crew has emptied is only litter
            boolean kept = e.claimed && !(e instanceof FloatingContainer b && b.items.isEmpty());
            if (dist > 110 && !crewNear && !kept && !e.isCaught() && e.hooked == 0) e.discard();
        }
        int min = EOConfig.FLOATING_MIN.get(), max = EOConfig.FLOATING_MAX.get();
        int want = near < min ? Math.min(2, min - near) : near < max && l.random.nextInt(4) == 0 ? 1 : 0;
        double yaw = ShipPhysics.shipHeading(l, d, ship);
        for (int i = 0; i < want; i++) {
            double a = d.speed > 2 ? yaw + (l.random.nextDouble() - 0.5) * 1.9 : l.random.nextDouble() * Math.PI * 2;
            double r = d.speed > 2 ? Mth.nextDouble(l.random, 38, 58) : Mth.nextDouble(l.random, 22, 48);
            Vec3 at = c.add(Math.sin(a) * r, 0, Math.cos(a) * r);
            int n = l.random.nextInt(12) == 0 ? 2 + l.random.nextInt(2) : 1;
            for (int k = 0; k < n; k++) spawn(l, at.add(n == 1 ? 0 : l.random.nextGaussian() * 2.5, 0, n == 1 ? 0 : l.random.nextGaussian() * 2.5), c);
        }
    }

    private static void spawn(ServerLevel l, Vec3 at, Vec3 toward) {
        RandomSource r = l.random;
        Ocean o = Ocean.of(l);
        if (!l.hasChunk(Mth.floor(at.x) >> 4, Mth.floor(at.z) >> 4) || !o.isSeaColumn(l, at.x, at.z) || Ships.over(l, new Vec3(at.x, 63, at.z)) != null) return;
        int roll = r.nextInt(100);
        FloatingEntity e = roll < 72 ? debris(l, scrap(r)) : roll < 88 ? container(l, FloatingContainer.Kind.BARREL, at) : roll < 95 ? container(l, FloatingContainer.Kind.CRATE, at) : container(l, FloatingContainer.Kind.CHEST, at);
        // pieces drift gently toward and past the raft, so an idle crew still has something to catch
        Vec3 to = toward.add(r.nextGaussian() * 7, 0, r.nextGaussian() * 7).subtract(at).multiply(1, 0, 1).normalize().scale(0.45 + r.nextDouble() * 0.5);
        place(l, e, at, to);
    }

    public static void place(ServerLevel l, FloatingEntity e, Vec3 at, Vec3 drift) {
        e.driftX = drift.x; e.driftZ = drift.z;
        e.setPos(at.x, Ocean.of(l).surface(l, at.x, at.z, 0) - 0.4, at.z);
        e.setYRot(l.random.nextFloat() * 360);
        l.addFreshEntity(e);
    }

    public static DebrisEntity debris(ServerLevel l, ItemStack s) { DebrisEntity e = new DebrisEntity(Reg.DEBRIS.get(), l); e.setStack(s); return e; }

    private static ItemStack scrap(RandomSource r) {
        int k = r.nextInt(100);
        if (k < 30) return new ItemStack(Items.OAK_PLANKS, 2 + r.nextInt(4));
        if (k < 46) return new ItemStack(Items.OAK_LOG, 1 + r.nextInt(2));
        if (k < 64) return new ItemStack(Items.STICK, 2 + r.nextInt(4));
        if (k < 82) return new ItemStack(Items.STRING, 1 + r.nextInt(3));
        return new ItemStack(Items.WHITE_WOOL, 1 + r.nextInt(2));
    }

    /** Fills a container from its loot table. The frame roll inside happens here, once, at the original position. */
    public static FloatingContainer container(ServerLevel l, FloatingContainer.Kind k, Vec3 at) {
        FloatingContainer c = new FloatingContainer(Reg.CONTAINER.get(), l);
        c.setKind(k);
        LootTable t = l.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("endlessocean", "floating/" + k.name().toLowerCase())));
        t.fill(c.items, new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, at).create(LootContextParamSets.CHEST), l.random.nextLong());
        return c;
    }

    /** Enough wood and string within arm's reach for four hooks and four paddles, plus a table. */
    public static void starter(ServerLevel l, Vec3 c) {
        ItemStack[] s = {new ItemStack(Items.OAK_PLANKS, 12), new ItemStack(Items.STICK, 8), new ItemStack(Items.STRING, 5), new ItemStack(Items.OAK_LOG, 3),
                new ItemStack(Items.OAK_PLANKS, 8), new ItemStack(Items.STRING, 5), new ItemStack(Items.STICK, 8), new ItemStack(Items.OAK_LOG, 3)};
        for (int i = 0; i < s.length; i++) {
            double a = Math.PI * 2 * i / s.length + 0.3;
            place(l, debris(l, s[i]), c.add(Math.sin(a) * 3.1, 0, Math.cos(a) * 3.1), Vec3.ZERO);
        }
    }
}
