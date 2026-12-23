package com.raftime.endlessocean.test;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.boss.Encounter;
import com.raftime.endlessocean.combat.AmmoType;
import com.raftime.endlessocean.entity.*;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.world.*;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/** A staged voyage for real clients in the automated run: sailing, storm, islands, wrecks, the boss and the gate. */
public final class Demo {
    private Demo() {}
    /** Scene time stands still this long so that slow test clients can take their pictures. */
    private static int t = -1, ready, hold, real; private static Vec3 view = new Vec3(-16, 7, 12); private static boolean follow; private static BlockPos fixed;
    private static MinecraftServer s; private static ServerLevel l; private static AdventureData d; private static ServerSubLevel ship;
    private static BlockPos at(int x, int y, int z) { return d.corePos.offset(x, y, z); }
    private static void set(int x, int y, int z, BlockState b) { l.setBlock(at(x, y, z), b, 3); }
    private static void say(String m) { System.out.println("[DEMO] t=" + t + " " + m); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        s = e.getServer(); l = s.overworld(); d = AdventureData.get(s);
        List<ServerPlayer> ps = s.getPlayerList().getPlayers();
        int need = Integer.getInteger("endlessocean.demo.players", 2);
        if (t < 0) { if (ps.size() >= need && ++ready > 300) { t = 0; } return; }
        if (ps.isEmpty()) { if (++ready > 1200) s.halt(false); return; }
        real++;
        boolean still = hold > 0; if (still) hold--; else t++;
        ServerPlayer a = null, b = null; for (ServerPlayer p : ps) if (p.getGameProfile().getName().equals("Crew1")) a = p; else b = p;
        if (d.started) ship = (ServerSubLevel) Ships.byId(l, d.shipId);
        try { if (!still) scene(a, b); else if (t == 700 || t == 820) d.rudder = Math.sin(real * .03); } catch (Throwable x) { say("ERROR " + x); x.printStackTrace(); }
        if (follow && b != null && ship != null) { Vec3 c = fixed != null ? Vec3.atCenterOf(fixed) : Ships.worldCenter(l, d.corePos), v = c.add(view); if (t % 10 == 0) { float yaw = (float) Math.toDegrees(Math.atan2(v.x - c.x, c.z - v.z)), pitch = (float) Math.toDegrees(Math.atan2(v.y - c.y - 2, Math.hypot(c.x - v.x, c.z - v.z))); b.teleportTo(l, v.x, v.y, v.z, yaw, pitch); } }
        if (t % 100 == 0) { StringBuilder o = new StringBuilder(); for (ServerPlayer p : ps) o.append(p.getGameProfile().getName()).append(" ").append(ship == null ? "-" : Ships.toLocal(ship.logicalPose(), p.position()).subtract(Vec3.atLowerCornerOf(d.corePos))).append(" ping ").append(p.connection.latency()).append("; "); say(String.format("tick %.1f ms ", s.getAverageTickTimeNanos() / 1e6) + o); }
    }

    private static void scene(ServerPlayer a, ServerPlayer b) {
        if (t == 20) say("start " + Adventure.start(s));
        if (t == 300) build();
        if (t == 340) { for (ServerPlayer p : s.getPlayerList().getPlayers()) ShipSpots.put(p, ship, new Vec3(d.corePos.getX() + (p == a ? 1.5 : -.5), d.corePos.getY() + 1, d.corePos.getZ() + .5)); say("both aboard"); }
        if (t == 345) for (ServerPlayer p : s.getPlayerList().getPlayers()) p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(com.raftime.endlessocean.Reg.PADDLE.get()));
        if (t == 360) hold = 450; if (t == 545) hold = 330; if (t == 700 || t == 820) hold = 330;
        if (t == 1000 && b != null) { ShipControl.leave(a); b.setGameMode(GameType.SPECTATOR); follow = true; view = new Vec3(-10, 2.6, 1); hold = 260; say("nets"); }
        if (t == 520) for (ServerPlayer p : s.getPlayerList().getPlayers()) p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(p == a ? Reg.IRON_HOOK.get() : Reg.DIAMOND_HOOK.get()));
        if (t == 535) for (ServerPlayer p : s.getPlayerList().getPlayers()) { p.setYRot(p == a ? 90 : 0); ((com.raftime.endlessocean.item.HookItem) p.getMainHandItem().getItem()).throwHook(p, p.getMainHandItem(), .7f); say("hook out"); }
        if (t == 680) for (ServerPlayer p : s.getPlayerList().getPlayers()) { p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); }
        if (t == 700) say("wheel " + ShipControl.operate(a, at(0, 1, 5)));
        if (t == 700 && b != null) ShipSpots.put(b, ship, new Vec3(d.corePos.getX() + 2.5, d.corePos.getY() + 1, d.corePos.getZ() + 3.5));
        if (t == 820 && b != null) { ShipControl.leave(a); say("wheel swap " + ShipControl.operate(b, at(0, 1, 5))); }
        if (t == 940 && b != null) ShipControl.leave(b);
        if (t == 1500 && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("benssharks:blue_shark")).create(l) instanceof Mob m) { m.moveTo(Ships.worldCenter(l, d.corePos).add(5, -5, 4)); l.addFreshEntity(m); m.setNoAi(true); say("shark " + m.getBbWidth() + " wide"); }
        if (t == 950) { for (BlockPos p : ShipStructure.SAILS) ((SailBlockEntity) l.getBlockEntity(p)).setOpen(true); say("sails open"); }
        if (t > 700 && t < 940) d.rudder = Math.sin((t - 700) * .05);
        if (t == 1040 && a != null) { say("death on deck"); a.kill(); hold = 200; }
        if (t == 1100 && b != null) { b.setGameMode(GameType.SPECTATOR); follow = true; view = new Vec3(-16, 7, 12); say("camera out"); }
        if (t == 1500) { d.speed = 0; for (BlockPos p : ShipStructure.SAILS) ((SailBlockEntity) l.getBlockEntity(p)).setOpen(false); d.anchorDown = true; view = new Vec3(9, -4, 9); say("anchor and hull from below"); }
        if (t == 1700) { d.anchorDown = false; view = new Vec3(14, 6, -14); Weather.begin(d, l.random); d.stormStart -= 1200; say("storm"); }
        if (t == 2150) { var w = Ocean.of(l).state.copy(); Weather.rogue(l, d, w, 18); w.rogueX += w.rogueDirX * 120; w.rogueZ += w.rogueDirZ * 120; Ocean.of(l).state = w; view = new Vec3(-24, 12, 22); say("rogue wave"); }
        if (t == 2500) { Weather.end(d, l.random); OceanLayout y = ((OceanChunkGenerator) l.getChunkSource().getGenerator()).layout(); int n = 0; for (var i : y.islandsNear(0, 0, 1400)) if (n++ < 40) say("island " + i.biome() + " " + i.site() + " " + i.x() + "," + i.z()); }
        String[] want = {"TROPICAL", "VOLCANIC", "FROZEN", "DESERT", "JUNGLE", "ROCKY"};
        for (int k = 0; k < want.length; k++) if (t == 2600 + k * 500) { OceanLayout y = ((OceanChunkGenerator) l.getChunkSource().getGenerator()).layout(); final String q = want[k]; y.islandsNear(0, 0, 2600).stream().filter(i -> i.biome().name().equals(q)).min(Comparator.comparingDouble(i -> Math.hypot(i.x(), i.z()) + (i.site() == OceanLayout.Site.NONE ? 900 : 0))).ifPresent(i -> { fixed = new BlockPos(i.x(), 70, i.z()); view = new Vec3(i.radius() * 0.8 + 8, 24, i.radius() * 0.8 + 8); say("view " + i); }); }
        if (t == 5700) { OceanLayout y = ((OceanChunkGenerator) l.getChunkSource().getGenerator()).layout(); y.wrecksNear(0, 0, 900).stream().filter(w -> w.hull() == OceanLayout.Hull.MERCHANT && !w.deep()).min(Comparator.comparingDouble(w -> Math.hypot(w.x(), w.z()))).ifPresent(w -> { fixed = new BlockPos(w.x(), (int) y.seabed(w.x(), w.z()) + 3, w.z()); view = new Vec3(13, 5, 13); say("wreck " + w); }); }
        if (t == 6000) { view = new Vec3(10, 30, 10); say("wreck from above"); }
        if (t == 6150) { fixed = null; view = new Vec3(-20, 14, 16); ring(a); }
        if (t == 6370) view = new Vec3(-30, 12, 30);
        if (t == 6500) Encounter.breachOnly = true;
        if (t > 6300 && t < 8200 && a != null && a.isAlive()) { a.setInvulnerable(true); if (t % 5 == 0 && Ships.over(l, a.position()) != ship) { ShipSpots.put(a, ship, new Vec3(d.corePos.getX() + 1.5, d.corePos.getY() + 1, d.corePos.getZ() - 1.5)); say("put back aboard"); } }
        if (t > 6500 && t < 8200 && t % 5 == 0 && a != null) { if (a.isAlive()) a.setHealth(20); Entity x = d.bossId == null ? null : l.getEntity(d.bossId); if (t % 200 == 0) say("boss " + (x == null ? "gone" : x.getBbWidth() + " wide, " + String.format("%.0f from the ship ", x.position().subtract(Ships.worldCenter(l, d.corePos)).horizontalDistance()) + x.position() + " hp " + ((LivingEntity) x).getHealth())); }
        if (t == 8200) { Encounter.breachOnly = false; if (l.getEntity(d.bossId) instanceof LivingEntity x) x.kill(); say("killed " + d.phase); view = new Vec3(-30, 16, 30); }
        if (t > 8700 && d.phase == AdventureData.Phase.GATE && d.gatePos.lengthSqr() > 1) { if (t < 8900) { double yaw = d.gateYaw; view = new Vec3(-Math.sin(yaw) * 26 + 8, 12, -Math.cos(yaw) * 26); } else d.speed = 9; if (t % 100 == 0) say("gate " + d.gatePos + " core " + Ships.worldCenter(l, d.corePos)); }
        if (t == 9500) say("end " + d.phase + " credits " + d.creditsShown);
        if (t == 9700) s.halt(false);
    }

    private static void build() {
        BlockState f = Reg.FOUNDATION.get().defaultBlockState();
        for (int x = -3; x <= 3; x++) for (int z = -7; z <= 6; z++) if (!(Math.abs(x) == 3 && z < -5) && l.getBlockState(at(x, 0, z)).isAir()) set(x, 0, z, f);
        for (int z = -5; z <= 6; z++) { set(-3, 1, z, Blocks.OAK_FENCE.defaultBlockState()); set(3, 1, z, Blocks.OAK_FENCE.defaultBlockState()); }
        for (int z : new int[]{-4, 2}) for (int i = 0; i < 5; i++) set(0, 1 + i, z, Reg.SAIL.get().defaultBlockState().setValue(SailBlock.FACING, Direction.NORTH).setValue(SailBlock.PART, i));
        set(0, 1, 5, Reg.WHEEL.get().defaultBlockState().setValue(ShipWheelBlock.FACING, Direction.NORTH)); set(0, 0, 7, Reg.RUDDER.get().defaultBlockState().setValue(RudderBlock.FACING, Direction.NORTH));
        set(-3, 1, 0, Reg.ANCHOR_WINCH.get().defaultBlockState().setValue(AnchorWinchBlock.FACING, Direction.WEST)); set(3, 1, -2, Reg.CANNON.get().defaultBlockState().setValue(WeaponBlock.FACING, Direction.EAST)); set(3, 1, 1, Reg.BALLISTA.get().defaultBlockState().setValue(WeaponBlock.FACING, Direction.EAST)); set(0, 1, -7, Reg.HARPOON_LAUNCHER.get().defaultBlockState().setValue(WeaponBlock.FACING, Direction.NORTH));
        for (int z = -2; z <= 1; z++) set(-4, 0, z, Reg.NET.get().defaultBlockState().setValue(CollectionNetBlock.FACING, Direction.WEST));
        set(-4, 0, 3, Reg.NET.get().defaultBlockState().setValue(CollectionNetBlock.FACING, Direction.WEST)); set(2, 1, 4, Blocks.CHEST.defaultBlockState()); set(-2, 1, 4, Blocks.BARREL.defaultBlockState()); set(2, 1, 5, Blocks.CRAFTING_TABLE.defaultBlockState()); set(-2, 1, 5, Reg.ROPE_COIL.get().defaultBlockState()); set(-2, 1, -3, Blocks.LANTERN.defaultBlockState());
        if (l.getBlockEntity(at(2, 1, 4)) instanceof ChestBlockEntity c) c.setItem(0, new ItemStack(Items.GOLD_INGOT, 5));
        FloatingContainer x = new FloatingContainer(Reg.CONTAINER.get(), l); x.setKind(FloatingContainer.Kind.CHEST); FloatingSpawner.place(l, x, Ships.worldCenter(l, at(-5, 0, 3)), Vec3.ZERO); x.catchIn(at(-4, 0, 3), Vec3.atCenterOf(at(-4, 0, 3)).add(-.55, 0, 0));
        Adventure.nameShip(l, d.corePos, "Second Wind"); say("built");
    }

    private static void ring(ServerPlayer a) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) set(x, 7, z, Blocks.OAK_PLANKS.defaultBlockState()); set(1, 6, 0, Blocks.OAK_LOG.defaultBlockState()); for (int y = 1; y < 6; y++) set(1, y, 0, Blocks.OAK_LOG.defaultBlockState());
        List<BlockPos> f = new ArrayList<>(); BlockState q = Blocks.END_PORTAL_FRAME.defaultBlockState();
        for (int i = -1; i <= 1; i++) { set(i, 8, -2, q.setValue(EndPortalFrameBlock.FACING, Direction.SOUTH)); set(i, 8, 2, q.setValue(EndPortalFrameBlock.FACING, Direction.NORTH)); set(-2, 8, i, q.setValue(EndPortalFrameBlock.FACING, Direction.EAST)); set(2, 8, i, q.setValue(EndPortalFrameBlock.FACING, Direction.WEST)); f.addAll(List.of(at(i, 8, -2), at(i, 8, 2), at(-2, 8, i), at(2, 8, i))); }
        ItemStack e = new ItemStack(Items.ENDER_EYE, 12); for (BlockPos p : f) Encounter.insertEye(l, p, a, e); say("ring lit " + d.phase);
    }
}
