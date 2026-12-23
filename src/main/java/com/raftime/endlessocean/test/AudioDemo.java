package com.raftime.endlessocean.test;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.world.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/** Puts one real client in each kind of place for a while, so that what it plays can be recorded and compared. */
public final class AudioDemo {
    private AudioDemo() {}
    private static final int LENGTH = 300;
    private static final String[] SCENES = {"calm_deck", "sailing", "cabin_calm", "cabin_open_door", "underwater", "beach", "inland", "cellar", "cannon_near", "cannon_far", "cannon_from_cabin", "sharks", "storm_building", "storm_deck", "storm_deck2", "storm_cabin", "storm_lightning", "boss_sounds"};
    private static int t = -1, ready; private static ServerLevel l; private static AdventureData d; private static ServerSubLevel ship; private static BlockPos beach, inland; private static Mob shark; private static float bitten;
    private static BlockPos at(int x, int y, int z) { return d.corePos.offset(x, y, z); }
    private static void set(int x, int y, int z, BlockState b) { l.setBlock(at(x, y, z), b, 3); }
    private static void say(String m) { System.out.println("[AUDIO] t=" + t + " " + m); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer s = e.getServer(); l = s.overworld(); d = AdventureData.get(s);
        List<ServerPlayer> ps = s.getPlayerList().getPlayers();
        if (t < 0) { if (!ps.isEmpty() && ++ready > 300) t = 0; return; }
        if (ps.isEmpty()) { if (++ready > 900) s.halt(false); return; }
        t++; ServerPlayer a = ps.get(0);
        if (d.started) ship = (ServerSubLevel) Ships.byId(l, d.shipId);
        try { run(s, a); } catch (Throwable x) { say("ERROR " + x); x.printStackTrace(); }
        if (t % 100 == 0) say("tick " + s.getAverageTickTimeNanos() / 1e6 + " ms at " + a.position() + " health " + a.getHealth());
    }

    private static void deck(ServerPlayer a, double x, double z) { a.setDeltaMovement(Vec3.ZERO); ShipSpots.put(a, ship, new Vec3(d.corePos.getX() + x, d.corePos.getY() + 1, d.corePos.getZ() + z)); }
    private static void cabin(boolean door) {
        for (int x = -2; x <= 2; x++) for (int z = 1; z <= 5; z++) for (int y = 1; y <= 4; y++) if (x == -2 || x == 2 || z == 1 || z == 5 || y == 4) set(x, y, z, Blocks.OAK_PLANKS.defaultBlockState());
        for (int y = 1; y <= 2; y++) set(0, y, 1, door ? Blocks.AIR.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState());
    }
    private static void cannon(Vec3 at) { l.playSound(null, at.x, at.y, at.z, Reg.SOUND_CANNON.get(), SoundSource.BLOCKS, 8f, 1f); }

    private static void run(MinecraftServer s, ServerPlayer a) {
        a.getFoodData().setFoodLevel(20);
        if (t == 20) say("start " + Adventure.start(s));
        if (t == 200) { for (int x = -4; x <= 4; x++) for (int z = -6; z <= 6; z++) if (l.getBlockState(at(x, 0, z)).isAir()) set(x, 0, z, Reg.FOUNDATION.get().defaultBlockState()); d.nextStorm = Long.MAX_VALUE / 2; l.setDayTime(6000); }
        int k = (t - 300) / LENGTH, u = (t - 300) % LENGTH;
        if (t < 300) return;
        if (k >= SCENES.length) { if (u == 5) s.halt(false); return; }
        String n = SCENES[k]; Vec3 c = Ships.worldCenter(l, d.corePos);
        if (u == 0) { say("scene " + n); l.getServer().getPlayerList().broadcastSystemMessage(net.minecraft.network.chat.Component.literal("SCENE " + n), false); a.setHealth(a.getMaxHealth()); a.setInvulnerable(!n.equals("sharks")); }
        switch (n) {
            case "calm_deck" -> { if (u == 0) { d.anchorDown = false; deck(a, .5, -3.5); } }
            case "sailing" -> { d.speed = 4.4; if (u == 0) deck(a, .5, -3.5); if (u == LENGTH - 1) d.speed = 0; }
            case "cabin_calm" -> { if (u == 0) { cabin(false); deck(a, .5, 3.5); } }
            case "cabin_open_door" -> { if (u == 0) cabin(true); }
            case "underwater" -> { if (u == 0) a.setHealth(20); if (u % 40 == 0) { a.teleportTo(l, c.x + 14, 56, c.z, 0, 0); a.setAirSupply(300); } }
            case "beach" -> { if (u == 0) { island(); a.teleportTo(l, beach.getX() + .5, beach.getY(), beach.getZ() + .5, 0, 0); } }
            case "inland" -> { if (u == 0) a.teleportTo(l, inland.getX() + .5, inland.getY(), inland.getZ() + .5, 0, 0); }
            case "cellar" -> { if (u == 0) for (BlockPos p : BlockPos.betweenClosed(inland.offset(-3, -1, -3), inland.offset(3, 4, 3))) l.setBlock(p, Math.abs(p.getX() - inland.getX()) == 3 || Math.abs(p.getZ() - inland.getZ()) == 3 || p.getY() == inland.getY() - 1 || p.getY() == inland.getY() + 4 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2); }
            case "cannon_near" -> { if (u == 0) deck(a, .5, -3.5); if (u % 100 == 60) cannon(c.add(5, 1, -3)); }
            case "cannon_far" -> { if (u % 100 == 60) cannon(c.add(100, 1, 0)); }
            case "cannon_from_cabin" -> { if (u == 0) { cabin(false); deck(a, .5, 3.5); } if (u % 100 == 60) cannon(c.add(5, 1, -3)); }
            case "sharks" -> {
                if (u == 0) { a.teleportTo(l, c.x + 24, 62, c.z, 0, 0); bitten = 0; shark = (Mob) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("benssharks:blue_shark")).create(l); shark.moveTo(c.x + 58, 57, c.z); l.addFreshEntity(shark); }
                if (a.getHealth() < a.getMaxHealth()) { float h = a.getMaxHealth() - a.getHealth(); bitten += h; a.setHealth(a.getMaxHealth()); say("bitten for " + h + " after " + u + " ticks"); }
                if (u % 40 == 0) say("shark " + String.format("%.1f", shark.distanceTo(a)) + " away, in water " + a.isInWater());
                if (u == LENGTH - 1) { say("sharks took " + bitten); shark.discard(); }
            }
            case "storm_building" -> { if (u == 0) { cabin(true); deck(a, .5, -3.5); Weather.begin(d, l.random); } }
            case "storm_deck" -> { if (u == 0) { d.stormStart = d.activeTicks - com.raftime.endlessocean.EOConfig.STORM_RAMP.get() * 20L - 200; d.stormPeak = 6000; } keep(a); }
            case "storm_deck2" -> keep(a);
            case "storm_cabin" -> { if (u == 0) { cabin(false); deck(a, .5, 3.5); } }
            case "storm_lightning" -> { if (u == 0) deck(a, .5, -3.5); keep(a); if (u == 40 || u == 150) s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withPermission(4), "raft lightning"); }
            case "boss_sounds" -> { keep(a); if (u == 20) l.playSound(null, c.x + 20, 63, c.z, Reg.SOUND_ROAR.get(), SoundSource.HOSTILE, 5f, 1f); if (u == 200) l.playSound(null, c.x + 14, 62, c.z, Reg.SOUND_BIG_SPLASH.get(), SoundSource.HOSTILE, 5f, 1f); }
        }
        if (t % 40 == 0 && n.startsWith("storm")) say(String.format("waves %.1f storm %.2f damaged blocks %d ship %s", Ocean.of(l).state.waveHeight, Ocean.of(l).state.storm, d.damage.size(), c));
    }
    private static void keep(ServerPlayer a) { if (t % 10 == 0 && Ships.over(l, a.position()) != ship) { say("washed off, put back"); deck(a, .5, -3.5); } }

    /** The nearest larger island: a spot on its beach and one as far from the sea as it offers. */
    private static void island() {
        OceanLayout y = ((OceanChunkGenerator) l.getChunkSource().getGenerator()).layout();
        var i = y.islandsNear(0, 0, 4000).stream().filter(q -> q.radius() > 60 && !q.biome().toString().contains("VOLCAN")).min(Comparator.comparingDouble(q -> Math.hypot(q.x(), q.z()))).orElseThrow();
        int best = 0; inland = beach = null;
        for (int[] v : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int r = 0; while (r < 300) { r += 3; l.getChunk((i.x() + v[0] * r) >> 4, (i.z() + v[1] * r) >> 4); if (l.getHeight(Heightmap.Types.OCEAN_FLOOR, i.x() + v[0] * r, i.z() + v[1] * r) < 62) break; }
            if (r > best) { best = r; beach = ground(i.x() + v[0] * (r - 5), i.z() + v[1] * (r - 5)); }
        }
        inland = ground(i.x(), i.z()); say("island " + i.biome() + " " + i.site() + " radius about " + best + " beach " + beach + " inland " + inland);
    }
    private static BlockPos ground(int x, int z) { l.getChunk(x >> 4, z >> 4); return new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z); }
}
