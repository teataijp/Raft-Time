package com.raftime.endlessocean.session;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.CollectionNetBlockEntity;
import com.raftime.endlessocean.entity.FloatingCrate;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.*;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** What the open sea yields to a ship under way: a crate of stores every 20 to 30 minutes of sailing, and a trickle in her nets. A ship at rest gets neither. */
public final class Salvage {
    private Salvage() {}
    public static final ResourceKey<LootTable> CATCH = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("endlessocean", "gameplay/net"));
    /** Slower than this, in blocks a second, a ship counts as lying still. */
    private static final double UNDER_WAY = 1.5;
    /** Nets beyond this many share what these would catch. */
    private static final int NETS = 4;

    public static void tick(ServerLevel l) {
        long t = l.getGameTime(); if (t % 20 != 0) return;
        for (Vessel v : List.copyOf(Fleet.of(l).all())) {
            if (v.kind == Vessel.Kind.DERELICT) { clear(l, v); continue; }
            if (v.kind != Vessel.Kind.CREWED || v.crew.isEmpty() || v.sinking || v.holding || Math.hypot(v.motion.vx, v.motion.vz) < UNDER_WAY) continue;
            if (EOConfig.CRATES.get()) lookOut(l, v);
            if (t % 100 == 0) haul(l, v);
        }
    }

    // ---------------------------------------------------------------- crates

    /** Ticks of sailing until the next crate. */
    public static int next(RandomSource r) { int a = EOConfig.CRATE_MIN.get(), b = Math.max(a, EOConfig.CRATE_MAX.get()); return Mth.nextInt(r, a * 1200, b * 1200); }

    private static void lookOut(ServerLevel l, Vessel v) {
        if (v.crateAt < 0) v.crateAt = next(l.random);
        v.sailed += 20; if (v.sailed < v.crateAt) return;
        // near land, or with another crate still about, it waits for a better place
        if (nearHome(l, v.at) || !l.getEntitiesOfClass(FloatingCrate.class, new net.minecraft.world.phys.AABB(v.at, v.at).inflate(160, 60, 160), c -> !c.isOpened()).isEmpty()) return;
        double way = Math.atan2(v.motion.vx, v.motion.vz), d = Mth.nextDouble(l.random, 72, 108), side = Mth.nextDouble(l.random, 12, 34) * (l.random.nextBoolean() ? 1 : -1);
        Vec3 at = v.at.add(Math.sin(way) * d + Math.cos(way) * side, 0, Math.cos(way) * d - Math.sin(way) * side);
        if (nearHome(l, at) || crate(l, at) == null) return;
        v.sailed = 0; v.crateAt = next(l.random);
    }
    private static boolean nearHome(ServerLevel l, Vec3 p) { Atlas a = Isles.of(l); Isle s = a == null ? null : a.start(); return s != null && Math.hypot(p.x - s.x, p.z - s.z) < s.radius() + 300; }

    /** Sets a full crate adrift. Null where there is no open sea, or a ship in the way. */
    public static FloatingCrate crate(ServerLevel l, Vec3 at) {
        Ocean o = Ocean.of(l); if (!o.appliesTo(l)) return null;
        for (int i = 0; i < 5; i++) {
            double x = at.x + (i == 1 ? 6 : i == 2 ? -6 : 0), z = at.z + (i == 3 ? 6 : i == 4 ? -6 : 0); int bx = Mth.floor(x), bz = Mth.floor(z);
            if (!l.hasChunk(bx >> 4, bz >> 4) || o.cell(l, Math.floorDiv(bx, Ocean.CELL), Math.floorDiv(bz, Ocean.CELL)) < 0.9 || Ships.over(l, new Vec3(x, 63, z)) != null) return null;
        }
        FloatingCrate c = new FloatingCrate(Reg.CRATE.get(), l); double a = l.random.nextDouble() * Math.PI * 2, s = 0.1 + l.random.nextDouble() * 0.2;
        c.driftX = Math.cos(a) * s; c.driftZ = Math.sin(a) * s; c.setPos(at.x, o.surface(l, at.x, at.z, 0) - c.draft(), at.z); c.setYRot(l.random.nextInt(4) * 90); c.fill(l);
        return l.addFreshEntity(c) ? c : null;
    }

    // ---------------------------------------------------------------- nets

    private static void haul(ServerLevel l, Vessel v) {
        double minutes = EOConfig.NET_MINUTES.get(); if (v.nets.isEmpty() || minutes <= 0) return; List<BlockPos> wet = new ArrayList<>();
        for (BlockPos p : v.nets) { Vec3 w = Ships.worldCenter(l, p); double up = w.y - Ocean.of(l).surfaceNear(l, w.x, w.y, w.z); if (up < 0.8 && up > -4 && !Ships.isDry(l, w, 0)) wet.add(p); }
        double chance = 100 / (minutes * 1200) * Math.min(1, NETS / (double) Math.max(1, wet.size()));
        for (BlockPos p : wet) if (l.random.nextDouble() < chance && l.getBlockEntity(p) instanceof CollectionNetBlockEntity n) {
            Vec3 w = Ships.worldCenter(l, p);
            for (ItemStack s : l.getServer().reloadableRegistries().getLootTable(CATCH).getRandomItems(new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, w).create(LootContextParamSets.CHEST))) n.stow(s);
            l.playSound(null, w.x, w.y, w.z, Reg.SOUND_NET.get(), SoundSource.BLOCKS, 0.4f, 1.1f);
        }
    }

    // ---------------------------------------------------------------- what earlier versions left

    /** Empty ships adrift are no more. An old one goes as soon as it loads with nobody aboard; one whose chests hold somebody's things sinks instead and keeps them. */
    private static void clear(ServerLevel l, Vessel v) {
        ServerSubLevel s = v.sub(l); if (s == null || v.core != null || v.sinking || !v.crew.isEmpty()) return;
        for (BlockPos p : v.chests) if (l.getBlockEntity(p) instanceof BaseContainerBlockEntity c && !(c instanceof RandomizableContainer r && r.getLootTable() != null) && !c.isEmpty()) { Flooding.founder(l, v, s); return; }
        Shipyard.dissolve(l, v);
    }
}
