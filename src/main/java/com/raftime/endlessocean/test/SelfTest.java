package com.raftime.endlessocean.test;

import com.mojang.authlib.GameProfile;
import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.boss.Encounter;
import com.raftime.endlessocean.combat.AmmoType;
import com.raftime.endlessocean.entity.*;
import com.raftime.endlessocean.item.RepairHammerItem;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.world.*;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.*;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.nio.file.*;
import java.util.*;
import java.util.function.*;

/**
 * Scripted checks on a real dedicated server, enabled with -Dendlessocean.selftest=true. Crew members are server-side
 * mock connections: they exercise every server rule, but they do not prove client prediction or rendering.
 */
public final class SelfTest {
    private SelfTest() {}
    private static final List<String> OUT = new ArrayList<>(); private static int fails;
    private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>();
    private static int wait = 60; private static boolean built;
    private static MinecraftServer srv; private static ServerLevel l; private static AdventureData d;
    private static ServerPlayer a, b; private static ServerSubLevel ship; private static Entity cow; private static Vec3 mark, mark2; private static double num, num2; private static FloatingContainer box; private static LivingEntity target;

    private static void check(String n, boolean ok, String info) { String s = (ok ? "PASS " : "FAIL ") + n + " :: " + info; OUT.add(s); if (!ok) fails++; System.out.println("[SELFTEST] " + s); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r}); }
    private static String f(double v) { return String.format("%.2f", v); }

    public static ServerPlayer mock(MinecraftServer s, String name) {
        CommonListenerCookie c = CommonListenerCookie.createInitial(new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name), false);
        ServerPlayer p = new ServerPlayer(s, s.overworld(), c.gameProfile(), c.clientInformation());
        Connection k = new Connection(PacketFlow.SERVERBOUND); new EmbeddedChannel(k); NetworkRegistry.configureMockConnection(k);
        s.getPlayerList().placeNewPlayer(k, p, c);
        return p;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!built) { built = true; srv = e.getServer(); l = srv.overworld(); d = AdventureData.get(srv); srv.tickRateManager().setTickRate(200); if (d.started) afterRestart(); else script(); }
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) if (p.connection != null) p.connection.resetPosition();
        if (cow != null && cow.isAlive() && !l.isPositionEntityTicking(cow.blockPosition())) frozen++;
        if (wait-- > 0) return;
        if (STEPS.isEmpty()) { finish(); return; }
        Object[] s = STEPS.poll();
        try { ((Runnable) s[2]).run(); } catch (Throwable t) { check((String) s[1], false, "threw " + t); t.printStackTrace(); }
        wait = STEPS.isEmpty() ? 5 : (int) STEPS.peek()[0];
    }

    private static void finish() {
        built = true; wait = Integer.MAX_VALUE;
        System.out.println("[SELFTEST] DONE " + OUT.size() + " checks, " + fails + " failed");
        try { Files.write(Path.of(System.getProperty("endlessocean.selftest.out", "selftest.txt")), OUT); } catch (java.io.IOException x) { x.printStackTrace(); }
        srv.halt(false);
    }

    /** Presses Respawn for a test player the boss killed. */
    private static ServerPlayer revive(ServerPlayer p) {
        if (p.isAlive()) return p;
        var k = p.connection; ServerPlayer n = srv.getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED);
        k.player = n; n.setInvulnerable(true);
        return n;
    }

    private static final List<FloatingEntity> floats = new ArrayList<>();
    private static PathfinderMob shark;
    /** Wild flotsam would otherwise take places in the net under test. */
    private static void strays() { List<Entity> old = new ArrayList<>(); l.getAllEntities().forEach(e -> { if (e instanceof FloatingEntity && e != box && !floats.contains(e)) old.add(e); }); old.forEach(Entity::discard); }
    private static double far, regen, apart; private static boolean healed;
    private static Vec3 ShipDir(double n) { double y = ShipPhysics.shipHeading(l, d, ship); return new Vec3(Math.sin(y) * n, 0, Math.cos(y) * n); }
    private static int washed, early, frozen; private static double jump, lastPush;
    private static BlockPos deck(int x, int y, int z) { return d.corePos.offset(x, y, z); }
    private static Vec3 world(BlockPos p) { return Ships.worldCenter(l, p); }
    private static Vec3 local(Entity e) { return Ships.toLocal(ship.logicalPose(), e.position()).subtract(Vec3.atLowerCornerOf(d.corePos)); }
    private static void stand(ServerPlayer p, int x, int z) { ShipSpots.put(p, ship, new Vec3(d.corePos.getX() + x + .5, d.corePos.getY() + 1, d.corePos.getZ() + z + .5)); l.getChunkSource().move(p); }
    private static int count(Item i) { int n = 0; for (ItemEntity e : l.getEntitiesOfClass(ItemEntity.class, new AABB(world(d.corePos), world(d.corePos)).inflate(60))) if (e.getItem().is(i)) n += e.getItem().getCount(); return n; }
    private static int has(ServerPlayer p, Item i) { return p.getInventory().countItem(i); }
    private static BlockState st(Block b) { return b.defaultBlockState(); }

    private static void script() {
        step(0, "setup", () -> { a = mock(srv, "TesterA"); b = mock(srv, "TesterB"); });
        step(10, "start", () -> {
            a.getInventory().add(new ItemStack(Items.DIAMOND, 5)); a.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD)); b.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            var err = Adventure.start(srv); check("start succeeds", err == null, String.valueOf(err));
            ship = (ServerSubLevel) Ships.byId(l, d.shipId); check("raft is a moving structure", ship != null, "id " + d.shipId);
            check("inventories, armour and offhand cleared", a.getInventory().isEmpty() && b.getInventory().isEmpty(), "");
            int n = 0; for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (l.getBlockState(deck(x, 0, z)).is(Reg.FOUNDATION.get())) n++;
            check("eight foundations around the core", n == 8 && l.getBlockState(d.corePos).is(Reg.RAFT_CORE.get()), n + " foundations");
            check("staging removed", l.getBlockState(Adventure.STAGE).isAir(), "");
            a.getInventory().add(new ItemStack(Items.DIAMOND, 3)); var again = Adventure.start(srv); check("repeat start refused without clearing", again != null && has(a, Items.DIAMOND) == 3, ""); a.getInventory().clearContent();
            check("starter debris in reach", l.getEntitiesOfClass(DebrisEntity.class, new AABB(world(d.corePos), world(d.corePos)).inflate(4.5, 4, 4.5)).size() >= 6, "");
        });
        step(200, "float", () -> {
            Vec3 c = world(d.corePos); double s = Ocean.of(l).surface(l, c.x, c.z, 0);
            check("raft rides the surface", Math.abs(c.y - s) < 0.5, "core " + f(c.y) + " sea " + f(s)); num = c.y;
            cow = EntityType.COW.create(l); cow.moveTo(world(deck(1, 1, 1))); ((Mob) cow).setNoAi(false); ((Mob) cow).goalSelector.removeAllGoals(g -> true); l.addFreshEntity(cow);
            stand(a, 0, -1); a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHEST));
            var hit = new BlockHitResult(Vec3.atCenterOf(deck(-1, 0, -1)).add(0, .5, 0), Direction.UP, deck(-1, 0, -1), false);
            var r = a.gameMode.useItemOn(a, l, a.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            check("player places a chest on the deck", l.getBlockState(deck(-1, 1, -1)).is(Blocks.CHEST), r.toString());
            if (l.getBlockEntity(deck(-1, 1, -1)) instanceof ChestBlockEntity ch) ch.setItem(3, new ItemStack(Items.GOLD_INGOT, 7));
            l.setBlock(deck(0, 1, 1), st(Reg.SAIL.get()).setValue(SailBlock.FACING, Direction.NORTH), 3); for (int i = 1; i < 5; i++) l.setBlock(deck(0, 1 + i, 1), st(Reg.SAIL.get()).setValue(SailBlock.PART, i), 3);
            l.setBlock(deck(1, 1, 0), st(Reg.WHEEL.get()), 3); l.setBlock(deck(0, 0, 2), st(Reg.RUDDER.get()).setValue(RudderBlock.FACING, Direction.NORTH), 3); l.setBlock(deck(-1, 1, 0), st(Reg.ANCHOR_WINCH.get()).setValue(AnchorWinchBlock.FACING, Direction.WEST), 3);
            mark = local(cow);
        });
        step(30, "sail", () -> { mark = local(cow); mark2 = world(d.corePos); l.getBlockState(deck(0, 3, 1)).useWithoutItem(l, a, new BlockHitResult(Vec3.atCenterOf(deck(0, 3, 1)), Direction.NORTH, deck(0, 3, 1), false)); check("clicking an upper mast part opens the sail", ((SailBlockEntity) l.getBlockEntity(deck(0, 1, 1))).isOpen(), ""); stand(a, 0, 0); });
        for (int i = 0; i < 300; i++) step(1, "aboard", () -> stand(a, 0, 0));
        step(1, "sailing", () -> {
            stand(a, 0, 0); Vec3 c = world(d.corePos); check("one sail reaches 2.8 blocks/s", Math.abs(d.speed - 2.8) < .15, f(d.speed)); double go = c.distanceTo(mark2);
            check("ship crossed chunk borders", go > 35, f(go) + " blocks"); Vec3 n = local(cow); check("animal kept its place on the moving deck", n.distanceTo(mark) < .35 && cow.isAlive(), "slid " + f(n.distanceTo(mark)) + ", " + frozen + " ticks in unloaded chunks");
            check("chest contents intact while moving", l.getBlockEntity(deck(-1, 1, -1)) instanceof ChestBlockEntity ch && ch.getItem(3).getCount() == 7, "");
            num = ShipPhysics.shipHeading(l, d, ship); check("wheel accepts an operator", ShipControl.operate(a, deck(1, 1, 0)), ""); check("second operator refused", !ShipControl.operate(b, deck(1, 1, 0)), "");
        });
        step(1, "functional", () -> {
            for (int x = -5; x <= -2; x++) for (int z = -1; z <= 1; z++) l.setBlock(deck(x, 0, z), st(Reg.FOUNDATION.get()), 3);
            l.setBlock(deck(-3, 1, 0), st(Blocks.FURNACE), 3); var fu = (AbstractFurnaceBlockEntity) l.getBlockEntity(deck(-3, 1, 0)); fu.setItem(0, new ItemStack(Items.RAW_IRON, 1)); fu.setItem(1, new ItemStack(Items.COAL, 1));
            l.setBlock(deck(-4, 2, 0), st(Blocks.HOPPER), 3); l.setBlock(deck(-4, 1, 0), st(Blocks.BARREL), 3); ((HopperBlockEntity) l.getBlockEntity(deck(-4, 2, 0))).setItem(0, new ItemStack(Items.WHEAT, 5));
            l.setBlock(deck(-5, 1, 1), st(Blocks.PISTON).setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, Direction.UP), 3); l.setBlock(deck(-5, 1, 0), st(Blocks.REDSTONE_BLOCK), 3);
            l.setBlock(deck(-2, 1, 1), st(Blocks.CAULDRON), 3); l.setBlock(deck(-4, 1, -1), st(Blocks.OAK_DOOR).setValue(DoorBlock.FACING, Direction.NORTH), 3); });
        for (int i = 0; i < 60; i++) step(1, "steer", () -> { stand(a, 0, 0); var s = ShipControl.station(a); if (s != null) s.right = true; });
        step(1, "steered", () -> { double t = ShipPhysics.wrap(ShipPhysics.shipHeading(l, d, ship) - num); check("rudder turns the ship right", t < -.12, f(Math.toDegrees(t)) + " deg, rudder " + f(d.rudder)); check("animal kept its place while turning", local(cow).distanceTo(mark) < .5, "slid " + f(local(cow).distanceTo(mark)) + ", " + frozen + " ticks in unloaded chunks"); num2 = d.rudder; });
        for (int i = 0; i < 90; i++) { final int k = i; step(1, "jumping", () -> { stand(a, 0, 0); var s = ShipControl.station(a); if (s != null) s.right = true; if (k % 22 == 2 && cow.onGround()) { cow.setDeltaMovement(0, .42, 0); cow.hasImpulse = true; } }); }
        step(1, "jumped", () -> { check("four jumps during a turn land where they began", local(cow).distanceTo(mark) < .35 && cow.isAlive(), "slid " + f(local(cow).distanceTo(mark)) + " at " + f(d.speed) + " blocks/s"); num2 = d.rudder; ShipControl.leave(a); });
        step(1, "keep", () -> stand(a, 0, 0));
        step(49, "half", () -> check("wheel is part way back after 2.5 s", d.rudder > .2 * num2 && d.rudder < .8 * num2, f(d.rudder)));
        step(52, "centre", () -> { check("wheel centred after 5 s", Math.abs(d.rudder) < .01, f(d.rudder)); stand(a, 0, 0); l.getBlockState(deck(-1, 1, 0)).useWithoutItem(l, a, new BlockHitResult(Vec3.atCenterOf(deck(-1, 1, 0)), Direction.UP, deck(-1, 1, 0), false)); });
        step(70, "anchored", () -> { check("anchor set after 3 s", d.anchorProgress >= 1, f(d.anchorProgress)); mark = world(d.corePos); num = ShipPhysics.shipHeading(l, d, ship); stand(a, 0, 0); });
        step(200, "hold", () -> {
            check("furnace smelts aboard", ((AbstractFurnaceBlockEntity) l.getBlockEntity(deck(-3, 1, 0))).getItem(2).is(Items.IRON_INGOT), ""); check("hopper feeds a barrel aboard", ((BarrelBlockEntity) l.getBlockEntity(deck(-4, 1, 0))).countItem(Items.WHEAT) == 5, ""); check("redstone drives a piston aboard", l.getBlockState(deck(-5, 1, 1)).getValue(net.minecraft.world.level.block.piston.PistonBaseBlock.EXTENDED), ""); Vec3 c = world(d.corePos).subtract(mark).multiply(1, 0, 1); check("anchor holds against an open sail", c.length() < 1.2 && Math.abs(ShipPhysics.wrap(ShipPhysics.shipHeading(l, d, ship) - num)) < .1, "moved " + f(c.length())); stand(a, 0, 0); ((SailBlockEntity) l.getBlockEntity(deck(0, 1, 1))).setOpen(false); });
        step(5, "rowing", () -> { d.speed = 0; d.anchorDown = false; d.anchorProgress = 0; a.setPos(world(deck(-5, 1, 1))); l.getChunkSource().move(a); a.setYRot(yawToward(new Vec3(-1, 0, 0))); boolean ok = ShipControl.stroke(l, a); check("port stroke moves forward and turns right", ok && d.speed > .5 && d.yawRate < 0, "speed " + f(d.speed) + " turn " + f(d.yawRate)); a.setYRot(yawToward(new Vec3(1, 0, 0))); a.setPos(world(deck(1, 1, 1))); boolean ok2 = ShipControl.stroke(l, a); check("matching starboard stroke cancels the turn", ok2 && Math.abs(d.yawRate) < .02, f(d.yawRate));
            a.setPos(world(d.corePos).add(0, 6, 0)); check("a paddle out of reach does nothing", !ShipControl.stroke(l, a), ""); d.speed = 0; d.yawRate = 0; d.anchorDown = true; });
        step(80, "split", () -> {
            stand(a, 0, 0); for (int i = 2; i <= 12; i++) l.setBlock(deck(i, 0, -1), st(Blocks.OAK_PLANKS), 3); for (int x = 8; x <= 12; x++) for (int z = -5; z <= 3; z++) l.setBlock(deck(x, 0, z), st(Blocks.OAK_PLANKS), 3);
            l.setBlock(deck(10, 1, -1), st(Blocks.CHEST), 3); ((ChestBlockEntity) l.getBlockEntity(deck(10, 1, -1))).setItem(0, new ItemStack(Items.EMERALD, 13)); });
        step(20, "cut", () -> { num = Ships.profile(ship).blocks; l.destroyBlock(deck(4, 0, -1), false); });
        step(20, "after split", () -> { int blocks = Ships.profile(ship).blocks; check("larger half without the core is dropped", l.getBlockState(deck(10, 0, -1)).isAir() && l.getBlockState(d.corePos).is(Reg.RAFT_CORE.get()), num + " -> " + blocks + " blocks"); check("severed chest drops its contents exactly once", count(Items.EMERALD) == 13, count(Items.EMERALD) + " emeralds"); check("ship id unchanged by the split", Ships.byId(l, d.shipId) == ship, ""); });
        step(5, "durability", () -> {
            BlockPos p = deck(2, 0, -1); l.setBlock(p, st(Blocks.OAK_PLANKS), 3); ShipDurability.damage(l, p, 30); check("plank damage is tracked", Math.abs(ShipDurability.hp(d, p, l.getBlockState(p)) - 20) < .01, "");
            a.getInventory().clearContent(); a.getInventory().add(new ItemStack(Items.OAK_PLANKS, 2)); ItemStack h = new ItemStack(Reg.HAMMER.get()); RepairHammerItem.strike(l, a, p, h); check("hammer repairs and spends one plank", ShipDurability.hp(d, p, l.getBlockState(p)) >= 45 && has(a, Items.OAK_PLANKS) == 1, "hp " + f(ShipDurability.hp(d, p, l.getBlockState(p))));
            ShipDurability.damage(l, p, 60); check("plank breaks at zero", l.getBlockState(p).isAir(), ""); check("core cannot be damaged", !ShipDurability.damage(l, d.corePos, 1e6f) && l.getBlockState(d.corePos).is(Reg.RAFT_CORE.get()), "");
            a.setInvulnerable(true); b.setInvulnerable(true); l.explode(null, world(d.corePos).x, world(d.corePos).y + 1, world(d.corePos).z, 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT); check("core survives an explosion", l.getBlockState(d.corePos).is(Reg.RAFT_CORE.get()), ""); a.setInvulnerable(false); b.setInvulnerable(false); });
        step(20, "isolated core", () -> {
            for (int x = -3; x <= 3; x++) for (int y = -1; y <= 6; y++) for (int z = -3; z <= 3; z++) if (x != 0 || y != 0 || z != 0) l.setBlock(deck(x, y, z), st(Blocks.AIR), 3);
            Vec3 s = ShipSpots.safeLocal(l, d, 0); check("isolated core still offers a spawn", s.y == d.corePos.getY() + 1, s.toString()); l.setBlock(deck(0, 1, 0), st(Blocks.STONE), 3); l.setBlock(deck(0, 2, 0), st(Blocks.STONE), 3); s = ShipSpots.safeLocal(l, d, 0); check("blocked core spawns above the obstruction", s.y == d.corePos.getY() + 3, s.toString());
            check("lone core still floats", Math.abs(world(d.corePos).y - 63) < 2, f(world(d.corePos).y)); l.setBlock(deck(0, 1, 0), st(Blocks.AIR), 3); l.setBlock(deck(0, 2, 0), st(Blocks.AIR), 3); for (int x = -4; x <= 4; x++) for (int z = -6; z <= 6; z++) if (x != 0 || z != 0) l.setBlock(deck(x, 0, z), st(Reg.FOUNDATION.get()), 3); List<Entity> old = new ArrayList<>(); l.getAllEntities().forEach(e -> { if (e instanceof ItemEntity) old.add(e); }); old.forEach(Entity::discard); });
        step(40, "hook", () -> { stand(a, 4, 0); a.getInventory().clearContent(); a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Reg.WOODEN_HOOK.get())); for (int i = 1; i < 36; i++) a.getInventory().setItem(i, new ItemStack(Items.DIRT, 64)); a.getInventory().setItem(35, ItemStack.EMPTY);
            box = new FloatingContainer(Reg.CONTAINER.get(), l); box.items.setItem(0, new ItemStack(Items.COPPER_INGOT, 9)); box.items.setItem(5, new ItemStack(Items.BREAD, 4)); Vec3 at = a.position().add(Ships.dirToWorld(ship.logicalPose(), new Vec3(9, 0, 0))); FloatingSpawner.place(l, box, at, Vec3.ZERO);
            HookEntity h = Reg.WOODEN_HOOK.get().throwHook(a, a.getMainHandItem(), 0); h.setPos(box.position().add(0, .8, 0)); h.setDeltaMovement(0, -.1, 0); });
        for (int i = 0; i < 100; i++) step(1, "reel", () -> { HookEntity h = HookEntity.of(a); if (h != null) h.reel(a); });
        step(1, "reeled", () -> { int iron = has(a, Items.COPPER_INGOT) + count(Items.COPPER_INGOT), bread = has(a, Items.BREAD) + count(Items.BREAD); check("hooked cargo is delivered once, overflow dropped", box.isRemoved() && iron == 9 && bread == 4, "copper " + iron + " bread " + bread + " removed " + box.isRemoved()); a.getInventory().clearContent(); });
        step(1, "net", () -> { l.setBlock(deck(5, 0, 2), st(Blocks.OAK_PLANKS), 3); l.setBlock(deck(6, 0, 2), st(Reg.NET.get()).setValue(CollectionNetBlock.FACING, Direction.EAST), 3); box = new FloatingContainer(Reg.CONTAINER.get(), l); box.items.setItem(1, new ItemStack(Items.COAL, 11)); FloatingSpawner.place(l, box, world(deck(7, 0, 2)), Vec3.ZERO); floats.clear(); strays(); });
        for (int i = 0; i < 29; i++) step(1, "only ours", () -> strays());
        step(1, "caught", () -> { check("net holds a container without emptying it", box.isCaught() && !box.isRemoved() && box.items.getItem(1).getCount() == 11, "caught " + box.isCaught()); box.items.getItem(1).shrink(5); floats.clear();
            for (int i = 0; i < 5; i++) { FloatingEntity e = FloatingSpawner.debris(l, new ItemStack(Items.STRING, 2)); FloatingSpawner.place(l, e, world(deck(8, 0, 1 + i % 3)), Vec3.ZERO); floats.add(e); } });
        for (int i = 0; i < 59; i++) step(1, "only ours", () -> strays());
        step(1, "finds caught", () -> { long n = floats.stream().filter(FloatingEntity::isCaught).count(), stray = l.getEntitiesOfClass(DebrisEntity.class, new AABB(BlockPos.containing(world(deck(6, 0, 2)))).inflate(4), e -> e.isCaught() && !floats.contains(e)).size(); num = n; check("a net also holds four loose finds", n + stray == 4, n + " of 5 held, " + stray + " others; " + floats.stream().map(e -> local(e) + (e.isRemoved() ? " gone" : "")).toList()); a.getInventory().clearContent(); stand(a, 4, 2);
            l.getBlockState(deck(6, 0, 2)).useWithoutItem(l, a, new BlockHitResult(Vec3.atCenterOf(deck(6, 0, 2)), Direction.UP, deck(6, 0, 2), false)); check("clicking a net empties it into the player", has(a, Items.STRING) == num * 2 && num > 0 && has(a, Items.COAL) == 6 && box.isRemoved(), has(a, Items.STRING) + " string, " + has(a, Items.COAL) + " coal"); floats.forEach(Entity::discard); a.getInventory().clearContent();
            var h = Ships.profile(ship); check("a net does not push the sea aside", !h.covers(deck(6, 0, 2).getX() + .5, deck(6, 0, 2).getZ() + .5) && h.covers(deck(5, 0, 2).getX() + .5, deck(5, 0, 2).getZ() + .5), "");
            FloatingEntity e = FloatingSpawner.debris(l, new ItemStack(Items.STICK)); FloatingSpawner.place(l, e, world(d.corePos).add(ShipDir(18)), Vec3.ZERO); floats.clear(); floats.add(e); d.anchorDown = false; d.anchorProgress = 0; for (int x = -1; x <= 1; x++) l.setBlock(deck(x, 0, -7), st(Reg.NET.get()).setValue(CollectionNetBlock.FACING, Direction.NORTH), 3); });
        for (int i = 0; i < 160; i++) step(1, "trawl", () -> { d.speed = 2.8; d.yawRate = 0; stand(a, 0, 0); stand(b, 0, 1); });
        step(1, "trawled", () -> { check("a net on the bow of a moving ship catches what it meets", floats.get(0).isCaught(), "at " + local(floats.get(0))); floats.forEach(Entity::discard); d.speed = 0; d.anchorDown = true; for (int x = -1; x <= 1; x++) l.setBlock(deck(x, 0, -7), st(Blocks.AIR), 3); });
        step(20, "hearts", () -> { float max = a.getMaxHealth(); ItemStack h = new ItemStack(Reg.TIDAL_HEART.get(), 3); h.finishUsingItem(l, a); h.finishUsingItem(l, a); check("two Tidal Hearts add four hearts", a.getMaxHealth() == max + 8 && h.getCount() == 1, f(max) + " to " + f(a.getMaxHealth())); com.raftime.endlessocean.item.TidalHeartItem.refresh(a, false); check("hearts are not counted twice", a.getMaxHealth() == max + 8, "");
            a.setInvulnerable(false); a.kill(); a = revive(a); check("a respawn puts the player aboard", a.position().distanceTo(world(d.corePos)) < 6, local(a) + " over " + (Ships.over(l, a.position()) == ship) + " alive " + a.isAlive()); check("extra hearts survive death", a.getMaxHealth() == max + 8 && a.getHealth() == max + 8, f(a.getHealth()) + " of " + f(a.getMaxHealth()));
            check("legendary odds rise at 4,000 blocks", LegendaryRoll.chance("island_main", 3999) == 5 && LegendaryRoll.chance("island_main", 4000) == 30 && LegendaryRoll.chance("wreck_main", 1e6) == 28, "");
            var table = srv.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, net.minecraft.resources.ResourceLocation.parse("endlessocean:chests/island_main"))); int[] n = new int[2], hearts = new int[1]; Set<String> names = new TreeSet<>(); boolean over = false;
            for (int k = 0; k < 2; k++) for (int i = 0; i < 400; i++) for (ItemStack s : table.getRandomItems(new net.minecraft.world.level.storage.loot.LootParams.Builder(l).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, new Vec3(d.spawnX + (k == 0 ? 500 : 9000), 64, d.spawnZ)).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST))) {
                boolean heart = s.is(Reg.TIDAL_HEART.get()); if (!heart && s.get(net.minecraft.core.component.DataComponents.RARITY) != Rarity.EPIC || s.is(Items.END_PORTAL_FRAME)) continue; n[k]++; if (heart) hearts[0]++; else { names.add(s.getHoverName().getString()); for (var en : s.getEnchantments().entrySet()) if (en.getIntValue() > en.getKey().value().getMaxLevel()) over = true; } }
            check("legendary finds are rare near home and common far out", n[0] > 4 && n[0] < 45 && n[1] > 120 && hearts[0] > 20 && over, n[0] + " near, " + n[1] + " far in 400 chests, " + hearts[0] + " hearts, " + names.size() + " kinds " + names); });
        step(1, "weapons", () -> { l.setBlock(deck(0, 1, -5), st(Reg.CANNON.get()).setValue(WeaponBlock.FACING, Direction.NORTH), 3); a.getInventory().clearContent(); a.getInventory().add(new ItemStack(Reg.AMMO.get(AmmoType.IRON_SHOT).get(), 2)); stand(a, 0, -4); check("gunner takes the cannon", ShipControl.operate(a, deck(0, 1, -5)), ""); target = (LivingEntity) EntityType.IRON_GOLEM.create(l); target.setNoGravity(true); ((Mob) target).setNoAi(true); target.moveTo(world(deck(0, 1, -5)).add(Ships.dirToWorld(ship.logicalPose(), new Vec3(0, 0, -14)))); l.addFreshEntity(target); num = target.getHealth(); });
        for (int i = 0; i < 230; i++) step(1, "fire", () -> { stand(a, 0, -4); var s = ShipControl.station(a); if (s == null) return; Vec3 v = target.getBoundingBox().getCenter().subtract(world(deck(0, 1, -5)).add(0, .55, 0)); s.yaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z)); s.pitch = (float) -Math.toDegrees(Math.atan2(v.y + .5, v.horizontalDistance())); s.fire = true; });
        step(1, "fired", () -> { check("cannon hits for 35 per shot", num - target.getHealth() >= 34, "health " + num + " -> " + target.getHealth()); WeaponBlockEntity w = (WeaponBlockEntity) l.getBlockEntity(deck(0, 1, -5)); check("two shots spent two cannonballs", has(a, Reg.AMMO.get(AmmoType.IRON_SHOT).get()) == 0 && w.loaded.isEmpty(), "left " + has(a, Reg.AMMO.get(AmmoType.IRON_SHOT).get())); ShipControl.leave(a); target.discard();
            a.getInventory().add(new ItemStack(Reg.AMMO.get(AmmoType.IRON_SHOT).get(), 1)); ShipControl.operate(a, deck(0, 1, -5)); });
        for (int i = 0; i < 104; i++) step(1, "reload", () -> stand(a, 0, -4));
        step(1, "dismount", () -> { ShipControl.leave(a); WeaponBlockEntity w = (WeaponBlockEntity) l.getBlockEntity(deck(0, 1, -5)); int n = has(a, Reg.AMMO.get(AmmoType.IRON_SHOT).get()) + w.loaded.getCount(); check("leaving mid-cycle keeps exactly one round", n == 1, n + " rounds"); });
        step(1, "sweep", () -> {
            stand(a, 0, 3); stand(b, 0, 4); var s = Ocean.of(l).state.copy(); s.waveHeight = 5; s.storm = 1; Ocean.of(l).state = s; Vec3 up = Ships.dirToWorld(ship.logicalPose(), new Vec3(1, 0, 0)); num = Weather.exposure(l, a, -up.x, -up.z);
            for (int z = 1; z <= 5; z++) for (int y = 1; y <= 3; y++) l.setBlock(deck(2, y, z), st(Blocks.STONE), 3); });
        step(3, "walls", () -> { stand(a, 0, 3); Vec3 up = Ships.dirToWorld(ship.logicalPose(), new Vec3(1, 0, 0)); num2 = Weather.exposure(l, a, -up.x, -up.z); for (int z = 1; z <= 5; z++) for (int y = 2; y <= 3; y++) l.setBlock(deck(2, y, z), st(Blocks.AIR), 3); double low = Weather.exposure(l, a, -up.x, -up.z);
            check("open deck is fully exposed", num > .99, f(num)); check("a full wall shelters", num2 < .01, f(num2)); check("a low wall helps partly", low > .2 && low < .9, f(low)); d.stormStart = -1; });
        step(1, "rogue", () -> { for (int z = 1; z <= 5; z++) l.setBlock(deck(2, 1, z), st(Blocks.AIR), 3); d.damage.clear(); Weather.begin(d, l.random); stand(a, 0, 3); a.setShiftKeyDown(true); a.setDeltaMovement(Vec3.ZERO); Vec3 c = a.position(); var s = Ocean.of(l).state.copy(); Weather.rogue(l, d, s, 10); Vec3 dir = Ships.dirToWorld(ship.logicalPose(), new Vec3(-1, 0, 0)).multiply(1, 0, 1).normalize(); s.rogueDirX = dir.x; s.rogueDirZ = dir.z; s.rogueX = c.x - dir.x * 30; s.rogueZ = c.z - dir.z * 30; s.rogueStart = Ocean.time(l, 0); Ocean.of(l).state = s; num = 0; num2 = 0; mark = Vec3.ZERO; washed = 0; early = 0; jump = 0; lastPush = 0;
            for (int x = -2; x <= 2; x++) for (int z = -6; z <= -2; z++) for (int y = 1; y <= 4; y++) if (Math.abs(x) == 2 || z == -6 || z == -2 || y == 4) l.setBlock(deck(x, y, z), st(Blocks.OAK_PLANKS), 3); });
        for (int i = 0; i < 70; i++) step(1, "rogue run", () -> { Vec3 fa = DeckWash.flow(l, a), fb = DeckWash.flow(l, b); mark = DeckWash.carry(mark, fa); if (fa != null) { washed++; if (WaveModel.rogueDistance(a.getX(), a.getZ(), Ocean.time(l, 0), Ocean.of(l).state) > 27) early++; } num = Math.max(num, mark.length()); jump = Math.max(jump, mark.length() - lastPush); lastPush = mark.length(); num2 = Math.max(num2, fb == null ? 0 : fb.length()); stand(a, 0, 3); a.setShiftKeyDown(true); stand(b, 0, -4); });
        step(1, "rogue done", () -> { check("a wave taller than the side drags an exposed player", num > .1 && washed > 5, "speed " + f(num) + " over " + washed + " ticks"); check("nothing pushes before the wave crosses the side", early == 0, early + " early ticks"); check("the drag builds up instead of launching", jump < .05, "largest step " + f(jump)); check("a cabin protects its occupant", num2 < .05, "push " + f(num2)); check("test waves are limited to natural storms", Weather.naturalStorm(d), ""); check("a rogue wave slams the hull within limits", !d.damage.isEmpty() && d.damage.size() <= 15 && d.damage.values().stream().allMatch(v -> v < 75), d.damage.size() + " damaged"); Weather.end(d, l.random); });
        step(1, "storm curve", () -> { long at = d.activeTicks, st = d.stormStart; int pk = d.stormPeak, ramp = EOConfig.STORM_RAMP.get() * 20; d.activeTicks += 10000; d.stormPeak = 3600; double lo = 1, hi = 0; for (int i = 0; i < 3600; i += 20) { d.stormStart = d.activeTicks - ramp - i; double v = Weather.target(d); lo = Math.min(lo, v); hi = Math.max(hi, v); } d.stormStart = d.activeTicks; double first = Weather.target(d); d.activeTicks = at; d.stormStart = st; d.stormPeak = pk; check("a storm builds, swells and eases", first < .01 && lo > .6 && hi > .97 && lo < hi - .1, f(lo) + " to " + f(hi)); });
        step(1, "lightning", () -> { d.damage.clear(); stand(a, 0, 3); stand(b, 0, -4); num = b.getHealth(); check("lightning gathers once", StormDanger.aim(l, d) && !StormDanger.aim(l, d), ""); });
        for (int i = 0; i < 55; i++) step(1, "charging", () -> { stand(a, 0, 3); stand(b, 0, -4); });
        step(1, "struck", () -> { check("lightning marks the highest point", !d.damage.isEmpty() && d.damage.size() <= 4, d.damage.size() + " damaged"); check("a roof shelters from lightning", b.getHealth() >= num, f(b.getHealth())); d.damage.clear(); l.setBlock(deck(0, 5, -4), st(Blocks.LIGHTNING_ROD), 3); StormDanger.aim(l, d); });
        for (int i = 0; i < 55; i++) step(1, "rod", () -> { stand(a, 0, 3); stand(b, 0, -4); });
        step(1, "gust", () -> { check("a lightning rod prevents all damage", d.damage.isEmpty(), d.damage.size() + " damaged"); l.setBlock(deck(0, 5, -4), st(Blocks.AIR), 3); for (int i = 0; i < 5; i++) l.setBlock(deck(0, 1 + i, 0), st(Reg.SAIL.get()).setValue(SailBlock.PART, i), 3); ((SailBlockEntity) l.getBlockEntity(deck(0, 1, 0))).setOpen(true); EOConfig.SAIL_TEAR.set(1.0); });
        step(2, "blow", () -> StormDanger.gust(l, d, 1));
        for (int i = 0; i < 45; i++) step(1, "blowing", () -> { stand(a, 0, 3); stand(b, 0, -4); });
        step(1, "torn", () -> { BlockPos p = deck(0, 1, 0); check("a gust tears an open sail without destroying it", l.getBlockEntity(p) instanceof SailBlockEntity s && !s.isOpen() && Math.abs(ShipDurability.hp(d, p, l.getBlockState(p)) - 30) < .1, "hp " + f(ShipDurability.hp(d, p, l.getBlockState(p)))); d.damage.clear(); StormDanger.gust(l, d, 1); });
        for (int i = 0; i < 45; i++) step(1, "furled", () -> { stand(a, 0, 3); stand(b, 0, -4); });
        step(1, "furled safe", () -> { check("a furled sail is safe in a gust", d.damage.isEmpty(), ""); EOConfig.SAIL_TEAR.set(0.35); l.setBlock(deck(0, 1, 0), st(Blocks.AIR), 3); d.damage.clear(); });
        step(1, "impact slow", () -> { List<Entity> old = new ArrayList<>(); l.getAllEntities().forEach(e -> { if (e instanceof FloatingEntity) old.add(e); }); old.forEach(Entity::discard); d.damage.clear(); d.anchorDown = false; d.anchorProgress = 0; d.yawRate = 0; double y = ShipPhysics.shipHeading(l, d, ship); Vec3 c = world(d.corePos); mark = c; mark2 = new Vec3(Math.sin(y), 0, Math.cos(y)); for (int i = 14; i < 16; i++) for (int k = -14; k <= 14; k++) for (int h = 56; h < 68; h++) l.setBlock(BlockPos.containing(c.x + mark2.x * i + mark2.z * k, h, c.z + mark2.z * i - mark2.x * k), st(Blocks.STONE), 2); });
        for (int i = 0; i < 90; i++) step(1, "slow", () -> { stand(a, 0, 3); stand(b, 0, -4); d.speed = 2; });
        step(1, "slow done", () -> { check("slow contact does no damage", d.damage.isEmpty(), d.damage.size() + " damaged"); check("shore stops the ship", world(d.corePos).subtract(mark).dot(mark2) < 13, f(world(d.corePos).subtract(mark).dot(mark2)) + " blocks forward"); num = Ships.profile(ship).blocks; });
        for (int i = 0; i < 60; i++) step(1, "back", () -> { stand(a, 0, 3); stand(b, 0, -4); d.speed = -4; });
        for (int i = 0; i < 60; i++) step(1, "fast", () -> { stand(a, 0, 3); stand(b, 0, -4); if (d.damage.isEmpty() && Ships.profile(ship).blocks == num) d.speed = 10; });
        step(1, "fast done", () -> { check("fast contact damages the bow", !d.damage.isEmpty() || Ships.profile(ship).blocks < num, d.damage.size() + " damaged, " + (num - Ships.profile(ship).blocks) + " broken"); for (int i = 13; i < 18; i++) for (int k = -16; k <= 16; k++) for (int h = 56; h < 68; h++) l.setBlock(BlockPos.containing(mark.x + mark2.x * i + mark2.z * k, h, mark.z + mark2.z * i - mark2.x * k), st(h < 63 ? Blocks.WATER : Blocks.AIR), 2); d.damage.clear(); d.speed = 0; d.anchorDown = true; });
        step(1, "pocket", () -> { BlockPos p = BlockPos.containing(world(d.corePos).add(25, 0, 0)).atY(54); for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -1, -2), p.offset(2, 3, 2))) l.setBlock(q, st(Math.abs(q.getX() - p.getX()) == 2 || Math.abs(q.getZ() - p.getZ()) == 2 || q.getY() == p.getY() - 1 || q.getY() == p.getY() + 3 ? Blocks.GLASS : Blocks.AIR), 2); cow = EntityType.COW.create(l); cow.moveTo(p.getX() + .5, p.getY(), p.getZ() + .5); l.addFreshEntity(cow); target = EntityType.COW.create(l); target.moveTo(p.getX() + 8, p.getY(), p.getZ()); l.addFreshEntity(target); });
        step(20, "pocket check", () -> { check("sealed hull keeps breathable air", !cow.isInWater() && cow.isAlive(), "in water " + cow.isInWater()); check("open water is water", target.isInWater(), ""); cow.discard(); target.discard(); });
        for (int i = 0; i < 640; i++) { final int k = i; step(1, "stranded", () -> { stand(b, 0, -4); Vec3 c = world(d.corePos).add(70, 0, 0); a.setPos(c.x, 61.5, c.z); a.setHealth(20); a.setAirSupply(300); l.getChunkSource().move(a); a.doTick(); if (k == 550) check("no rescue before 60 seconds", !Adventure.acceptRescue(a), Adventure.strandedTicks(a) + " ticks"); }); }
        step(1, "rescue", () -> { boolean ok = Adventure.acceptRescue(a); check("rescue offered after 60 seconds returns aboard", ok && Ships.over(l, a.position()) == ship, "accepted " + ok + " after " + Adventure.strandedTicks(a)); });
        step(1, "shark", () -> { PathfinderMob s = (PathfinderMob) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("benssharks:blue_shark")).create(l); s.moveTo(world(d.corePos).add(30, -5, 0)); l.addFreshEntity(s); check("blue shark circles instead of hunting", s.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof SharkHabits.Investigate) && s.targetSelector.getAvailableGoals().stream().noneMatch(g -> g.getGoal() instanceof net.minecraft.world.entity.ai.goal.target.TargetGoal), s.targetSelector.getAvailableGoals().size() + " target goals"); shark = s; });
        step(3, "shark size", () -> { var size = shark.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE); double set = size.getBaseValue(); size.setBaseValue(1); shark.refreshDimensions(); float w = shark.getBbWidth(), h = shark.getBbHeight(); size.setBaseValue(set); shark.refreshDimensions(); check("sharks are twice their normal size", Math.abs(shark.getBbWidth() / w - 2) < .05 && Math.abs(shark.getBbHeight() / h - 2) < .05, f(w) + "x" + f(h) + " to " + f(shark.getBbWidth()) + "x" + f(shark.getBbHeight())); shark.discard(); });
        step(1, "frames", () -> { check("frame odds flat to 3,000", FrameRoll.chance("barrel", 0) == .01 && FrameRoll.chance("island", 3000) == 2, ""); check("frame odds interpolate", Math.abs(FrameRoll.chance("wreck", 4000) - 7.75) < 1e-6 && FrameRoll.chance("island", 3000.1) > 2 && FrameRoll.chance("chest", 1e6) == 4, f(FrameRoll.chance("wreck", 4000)));
            var g = (OceanChunkGenerator) l.getChunkSource().getGenerator(); int n = 0, w = 0; double sum = 0; Random r = new Random(5); for (int k = 0; k < 40; k++) { double an = r.nextDouble() * 6.283; int last = 0; Set<Long> seen = new HashSet<>(); for (int s = 0; s < 8000; s += 20) { int x = (int) (Math.cos(an) * s), z = (int) (Math.sin(an) * s); for (var i : g.layout().islandsNear(x, z, 200)) if (Math.hypot(i.x() - x, i.z() - z) < 180 && seen.add(((long) i.x() << 32) ^ i.z())) n++; } } check("island spacing along straight routes", 320000.0 / n > 1900 && 320000.0 / n < 4200, f(320000.0 / n) + " blocks per island sighted within 180"); });
        step(1, "derelict", () -> { var s = Derelicts.spawn(l, d, world(d.corePos).add(45, 0, 0), l.random); check("derelict spawns as its own structure", s != null && !s.getUniqueId().equals(d.shipId), ""); ship.getUniqueId(); });
        step(120, "derelict floats", () -> { UUID id = d.derelicts.isEmpty() ? null : d.derelicts.iterator().next(); var s = Ships.byId(l, id); double y = s == null ? -99 : s.logicalPose().position().y; check("derelict stays afloat", y > 60 && y < 68, f(y)); });
        step(1, "wreck alongside", () -> { ServerSubLevel s = (ServerSubLevel) Ships.byId(l, d.derelicts.iterator().next()); d.speed = 0; d.anchorDown = true; Vec3 c = world(d.corePos); var bb = ship.boundingBox(); double w = (s.boundingBox().maxX() - s.boundingBox().minX()) / 2; Adventure.place(l, s, new Vec3(bb.maxX() + w - 1, s.logicalPose().position().y, c.z)); });
        step(5, "wreck contact", () -> num = ShipPhysics.touching((ServerSubLevel) Ships.byId(l, d.derelicts.iterator().next()), ship)[0]);
        step(240, "wreck cleared", () -> { int[] n = ShipPhysics.touching((ServerSubLevel) Ships.byId(l, d.derelicts.iterator().next()), ship); check("a wreck against the hull is pushed clear", n[1] == 0 && n[0] <= 2, f(num) + " columns within a block, then " + n[0] + ", overlapping " + n[1]); });
        step(1, "loose items", () -> { floats.clear(); int[][] q = {{0, 1, 3}, {0, -1, 0}, {3, 1, 6}, {-3, 0, 2}}; for (int[] k : q) { FloatingEntity e = FloatingSpawner.debris(l, new ItemStack(Items.STICK)); FloatingSpawner.place(l, e, world(deck(k[0], k[1], k[2])), Vec3.ZERO); Vec3 w = world(deck(k[0], k[1], k[2])); e.setPos(w.x, w.y, w.z); floats.add(e); } num = floats.stream().filter(e -> Ships.over(l, e.position()) == ship).count(); });
        step(200, "loose items cleared", () -> { long n = floats.stream().filter(e -> !e.isRemoved() && Ships.over(l, e.position()) == ship).count(); check("items on, in and under the hull drift clear", num == 4 && n == 0, f(num) + " touching, then " + n); floats.forEach(Entity::discard); });
        step(1, "items under way", () -> { floats.clear(); d.anchorDown = false; d.anchorProgress = 0; double y = ShipPhysics.shipHeading(l, d, ship); Vec3 c = world(d.corePos); for (int i = -2; i <= 2; i++) { FloatingEntity e = FloatingSpawner.debris(l, new ItemStack(Items.STICK)); FloatingSpawner.place(l, e, c.add(Math.sin(y) * 24 + Math.cos(y) * i * 2, 0, Math.cos(y) * 24 - Math.sin(y) * i * 2), Vec3.ZERO); floats.add(e); } });
        for (int i = 0; i < 110; i++) step(1, "sail over", () -> { d.speed = 8; d.yawRate = 0; stand(a, 0, 3); stand(b, 0, -4); });
        step(1, "sailed over", () -> { double y = ShipPhysics.shipHeading(l, d, ship); Vec3 c = world(d.corePos), f = new Vec3(Math.sin(y), 0, Math.cos(y)); long n = floats.stream().filter(e -> !e.isRemoved() && !e.isCaught() && (Ships.over(l, e.position()) == ship || e.position().subtract(c).dot(f) > 4)).count(); check("a moving ship leaves drifting items behind", n == 0, n + " still ahead or aboard, " + floats.stream().filter(FloatingEntity::isCaught).count() + " in a net; " + floats.stream().map(e -> local(e) + (e.isCaught() ? " caught" : "")).toList()); floats.forEach(Entity::discard); d.speed = 0; d.anchorDown = true; });
        step(1, "unrelated boss", () -> { for (UUID id : d.derelicts) { var s = Ships.byId(l, id); if (s != null) { ((ServerSubLevel) s).getPlot().destroyAllBlocks(); s.markRemoved(); } } d.derelicts.clear(); Entity e = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(Encounter.LEVIATHAN).create(l); check("cataclysm:the_leviathan exists", e != null && EntityType.getKey(e.getType()).equals(Encounter.LEVIATHAN), String.valueOf(e)); check("benssharks:blue_shark exists", net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(net.minecraft.resources.ResourceLocation.parse("benssharks:blue_shark")), ""); e.moveTo(world(d.corePos).add(0, 40, 50)); l.addFreshEntity(e); ((LivingEntity) e).die(l.damageSources().genericKill()); check("an unrelated Leviathan death cannot win", !d.victorySaved && d.phase == AdventureData.Phase.NONE, d.phase.toString()); e.discard(); });
        step(1, "ring", () -> { stand(a, 0, 0); int y = 5; for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) l.setBlock(deck(x, 4, z), st(Blocks.OAK_PLANKS), 3); for (int i = 1; i < 4; i++) l.setBlock(deck(0, i, 0), st(Blocks.OAK_LOG), 3); a.getInventory().clearContent(); a.getInventory().add(new ItemStack(Items.ENDER_EYE, 13)); List<BlockPos> fr = new ArrayList<>();
            for (int i = -1; i <= 1; i++) { put(fr, i, y, -2, Direction.SOUTH); put(fr, i, y, 2, Direction.NORTH); put(fr, -2, y, i, Direction.EAST); put(fr, 2, y, i, Direction.WEST); } for (int i = 0; i < 11; i++) Encounter.insertEye(l, fr.get(i), a, a.getMainHandItem()); check("eleven eyes do nothing", d.phase == AdventureData.Phase.NONE, ""); Encounter.insertEye(l, fr.get(11), a, a.getMainHandItem()); check("twelfth eye on a moving deck starts the encounter", d.phase == AdventureData.Phase.EMERGING, d.phase + " exit " + d.exitPos); check("exactly twelve eyes used", has(a, Items.ENDER_EYE) == 1, ""); check("no End portal was created", !l.getBlockState(deck(0, y, 0)).is(Blocks.END_PORTAL), ""); check("a second summon is refused", !Encounter.begin(l, d, world(d.corePos), BlockPos.ZERO), ""); });
        step(100, "ascending", () -> { Entity e = d.bossId == null ? null : l.getEntity(d.bossId); check("Leviathan rises from the ring", e != null && e.getY() > 80, e == null ? "missing" : f(e.getY())); });
        step(120, "combat", () -> { LivingEntity e = (LivingEntity) l.getEntity(d.bossId); check("combat begins in the sea", d.phase == AdventureData.Phase.COMBAT && e != null && e.getY() < 66, d.phase + " y " + (e == null ? "-" : f(e.getY()))); check("the Leviathan is twice its normal size", e != null && Math.abs(e.getBbWidth() - 9) < .01 && Math.abs(e.getBbHeight() - 6) < .01, e == null ? "" : f(e.getBbWidth()) + " by " + f(e.getBbHeight())); check("its head and tail boxes grew too", e != null && e.getParts() != null && e.getParts().length == 3 && Math.abs(e.getParts()[0].getBbWidth() - 5.6) < .01 && Math.abs(e.getParts()[1].getBbWidth() - 3) < .01, e == null || e.getParts() == null ? "" : Arrays.stream(e.getParts()).map(p -> f(p.getBbWidth()) + "x" + f(p.getBbHeight()) + " at " + f(p.distanceTo(e))).toList().toString()); check("original health kept", e != null && e.getMaxHealth() == 400, e == null ? "" : f(e.getMaxHealth())); check("storm forced, no rogue waves", d.bossStorm && d.rogueAt < 0, ""); num = e.getHealth(); num2 = 0; far = 0; e.setHealth(e.getHealth() - 50); num = e.getHealth(); e.heal(30); check("the Leviathan cannot heal", e.getHealth() == num, f(e.getHealth())); regen = num; check("the fight starts beside the ship", e.position().subtract(world(d.corePos)).horizontalDistance() < 50, f(e.position().subtract(world(d.corePos)).horizontalDistance())); num = 400; e.setPos(world(d.corePos).add(130, -8, 0)); });
        step(40, "leashed", () -> { LivingEntity e = (LivingEntity) l.getEntity(d.bossId); double r = e == null ? 999 : e.position().subtract(world(d.corePos)).horizontalDistance(); check("dragged far away, it returns to the ship", r <= 50, f(r)); Encounter.breachOnly = true; });
        for (int i = 0; i < 1500; i++) step(1, "fight", () -> { stand(a, 0, 3); stand(b, 1, 3); a.setHealth(20); b.setHealth(20); if (num2 > 67 && num < 400) return; LivingEntity e = (LivingEntity) l.getEntity(d.bossId); if (e != null) { far = Math.max(far, e.position().subtract(world(d.corePos)).horizontalDistance()); if (e.getHealth() > regen + .01) healed = true; regen = Math.min(regen, e.getHealth()); } if (e != null && e.getY() > 66) { if (e.getParts() != null) for (var p : e.getParts()) apart = Math.max(apart, p.distanceTo(e)); num2 = Math.max(num2, e.getY()); e.invulnerableTime = 0; float h = e.getHealth(); boolean hit = e.hurt(l.damageSources().source(Reg.SHIP_WEAPON), 20); if (hit) num = Math.min(num, e.getHealth()); } });
        step(1, "beam", () -> { try {
            Entity e = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("cataclysm:abyss_blast")).create(l); BlockPos t = deck(1, 0, 1); d.damage.remove(t.asLong()); l.setBlock(t, st(Reg.FOUNDATION.get()), 3); for (int i = 1; i < 12; i++) if (!l.getBlockState(t.above(i)).isAir()) l.setBlock(t.above(i), st(Blocks.AIR), 3);
            Vec3 from = Ships.toWorld(ship.logicalPose(), Vec3.atCenterOf(t).add(0, 6, 0)), to = Ships.toWorld(ship.logicalPose(), Vec3.atCenterOf(t).add(0, -6, 0)); e.setPos(from); var m = Arrays.stream(e.getClass().getDeclaredMethods()).filter(x -> x.getName().equals("raytraceEntities")).findFirst().orElseThrow(); m.setAccessible(true); m.invoke(e, l, from, to);
            var fy = e.getClass().getDeclaredField("collidePosX"); fy.setAccessible(true); double x = ((Number) fy.get(e)).doubleValue(); check("beam ends at the hull, not in storage", Math.abs(x - world(t).x) < 3, f(x)); check("beam wears hull instead of deleting it", d.damage.get(t.asLong()) == ShipDurability.BEAM && !l.getBlockState(t).isAir(), String.valueOf(d.damage.get(t.asLong()))); l.setBlock(d.corePos, st(Blocks.AIR), 3);
        } catch (ReflectiveOperationException x) { check("beam", false, x.toString()); } });
        step(3, "breached", () -> { Encounter.breachOnly = false; check("it stays within 50 blocks of the ship", far <= 50, "furthest " + f(far)); check("its health never rises", !healed, ""); check("head and tail boxes follow the leap", apart > 3 && apart < 21, "furthest " + f(apart)); check("Leviathan breaches above the surface", num2 > 67, "peak y " + f(num2)); check("breach is a vulnerable window", num < 400, "health " + f(num)); check("core survived the boss", l.getBlockState(d.corePos).is(Reg.RAFT_CORE.get()), Ships.profile(ship).blocks + " blocks left"); LivingEntity e = (LivingEntity) l.getEntity(d.bossId); if (e == null) { check("boss present", false, "gone"); return; } e.setHealth(1); e.invulnerableTime = 0; e.hurt(l.damageSources().genericKill(), 10000); check("its death ends combat", d.phase == AdventureData.Phase.DYING, d.phase.toString()); });
        step(260, "victory", () -> check("victory saved before the gate", d.victorySaved && !d.bossStorm, d.phase.toString()));
        step(120, "gate", () -> { check("gate stands about 100 blocks ahead", d.gatePos.lengthSqr() > 1 && Math.abs(d.gatePos.subtract(world(d.corePos)).multiply(1, 0, 1).length() - 100) < 15, d.gatePos + " " + d.gateWidth + "x" + d.gateHeight); check("gate at least 80 x 60", d.gateWidth >= 80 && d.gateHeight >= 60, ""); check("fast crossing is detected", Encounter.crossed(d.gatePos.add(-Math.sin(d.gateYaw) * 9, 6, -Math.cos(d.gateYaw) * 9), d.gatePos.add(Math.sin(d.gateYaw) * 9, 6, Math.cos(d.gateYaw) * 9), d.gatePos, d.gateYaw, d.gateWidth, d.gateHeight), ""); d.anchorDown = false; d.anchorProgress = 0; b.teleportTo(l, world(d.corePos).x + 90, 64, world(d.corePos).z, 0, 0); });
        for (int i = 0; i < 420; i++) step(1, "cross", () -> { if (d.phase == AdventureData.Phase.GATE) d.speed = 8; if (srv.getTickCount() % 100 == 0) System.out.println("[DBG] gate core " + world(d.corePos) + " gate " + d.gatePos + " yaw " + d.gateYaw + " heading " + ShipPhysics.shipHeading(l, d, ship) + " speed " + d.speed + " anchor " + d.anchorProgress); });
        step(60, "credits", () -> { check("crossing shows credits once", d.phase == AdventureData.Phase.COMPLETE && d.creditsShown, d.phase + " credits " + d.creditsShown); });
        step(1, "large build", () -> { System.out.println("[SELFTEST] note: after the boss A alive " + a.isAlive() + ", B alive " + b.isAlive()); a = revive(a); b = revive(b); d.speed = 0; for (int x = -12; x <= 12; x++) for (int z = -30; z <= 30; z++) for (int y = 0; y <= 6; y++) if (y == 0 || y == 6 || Math.abs(x) == 12 || Math.abs(z) == 30) if (l.getBlockState(deck(x, y, z)).isAir()) l.setBlock(deck(x, y, z), st(Blocks.OAK_PLANKS), 3); });
        step(400, "large build cost", () -> { check("large ship stays affordable", srv.getAverageTickTimeNanos() / 1e6 < 25, Ships.profile(ship).blocks + " blocks, " + f(srv.getAverageTickTimeNanos() / 1e6) + " ms per tick"); if (l.getBlockEntity(deck(3, 1, 3)) == null) { l.setBlock(deck(3, 1, 3), st(Blocks.CHEST), 3); ((ChestBlockEntity) l.getBlockEntity(deck(3, 1, 3))).setItem(4, new ItemStack(Items.DIAMOND, 21)); }
            box = new FloatingContainer(Reg.CONTAINER.get(), l); box.items.setItem(1, new ItemStack(Items.COAL, 6)); l.setBlock(deck(-13, 0, 2), st(Reg.NET.get()).setValue(CollectionNetBlock.FACING, Direction.EAST), 3); FloatingSpawner.place(l, box, world(deck(-13, 0, 2)), Vec3.ZERO); box.catchIn(deck(-13, 0, 2), Vec3.atCenterOf(deck(-13, 0, 2)).add(-.55, 0, 0)); l.setBlock(deck(-11, 1, 0), st(Reg.ANCHOR_WINCH.get()).setValue(AnchorWinchBlock.FACING, Direction.WEST), 3); d.anchorDown = true; d.damage.put(deck(5, 0, 5).asLong(), 12f); stand(a, 4, 4); });
        step(90, "save", () -> { stand(a, 4, 4); Vec3 c = world(d.corePos); try { Files.writeString(Path.of("selftest-snapshot.txt"), c.x + "," + c.y + "," + c.z + "," + ShipPhysics.shipHeading(l, d, ship) + "," + Ships.profile(ship).blocks + "," + d.activeTicks + "," + d.shipId); } catch (java.io.IOException x) { throw new RuntimeException(x); } srv.getPlayerList().remove(a); srv.getPlayerList().remove(b); });
        step(5, "empty", () -> num = d.activeTicks);
        step(100, "frozen", () -> check("nothing advances with nobody online", d.activeTicks == num && srv.tickRateManager().isFrozen(), d.activeTicks + " ticks"));
    }
    private static void put(List<BlockPos> o, int x, int y, int z, Direction f) { l.setBlock(deck(x, y, z), st(Blocks.END_PORTAL_FRAME).setValue(EndPortalFrameBlock.FACING, f), 3); o.add(deck(x, y, z)); }
    private static float yawToward(Vec3 localDir) { Vec3 v = Ships.dirToWorld(ship.logicalPose(), localDir); return (float) Math.toDegrees(Math.atan2(-v.x, v.z)); }

    private static String[] snap; private static int waited, loaded;
    private static void afterRestart() {
        step(40, "restart", () -> { try { snap = Files.readString(Path.of("selftest-snapshot.txt")).split(","); } catch (java.io.IOException x) { throw new RuntimeException(x); } check("clock did not run while offline", Math.abs(d.activeTicks - Long.parseLong(snap[5])) <= 10, d.activeTicks + " vs " + snap[5]); a = mock(srv, "TesterA"); });
        for (int i = 0; i < 380; i++) step(1, "boarding", () -> { if (mark != null) return; waited++; ship = (ServerSubLevel) Ships.byId(l, d.shipId); if (ship != null && loaded == 0) loaded = waited; if (ship == null && waited % 40 == 0) { var cp = new net.minecraft.world.level.ChunkPos(BlockPos.containing(d.shipAt)); System.out.println("[SELFTEST] ship still missing after " + waited + " steps, chunk " + cp + " loaded " + l.hasChunk(cp.x, cp.z) + " ticking " + l.isPositionEntityTicking(BlockPos.containing(d.shipAt)) + " player " + a.position() + " ship at " + d.shipAt); } if (ship != null && mark == null && Ships.over(l, a.position()) == ship && a.tickCount >= 0 && local(a).y < 3) mark = local(a); });
        step(1, "boarded", () -> check("player returned to the saved deck spot", mark != null && mark.distanceTo(new Vec3(4.5, 1, 4.5)) < 1.2, mark + " after " + waited + " steps, ship seen at step " + loaded));
        step(40, "restored", () -> { ship = (ServerSubLevel) Ships.byId(l, d.shipId); check("ship restored with the same id", ship != null && snap[6].equals(d.shipId.toString()), String.valueOf(d.shipId)); if (ship == null) return; Vec3 c = world(d.corePos), was = new Vec3(Double.parseDouble(snap[0]), Double.parseDouble(snap[1]), Double.parseDouble(snap[2])); check("ship position restored", c.subtract(was).multiply(1, 0, 1).length() < 3, f(c.distanceTo(was)) + " blocks off"); check("block count restored", Ships.profile(ship).blocks == Integer.parseInt(snap[4]), Ships.profile(ship).blocks + " vs " + snap[4]);
            check("chest restored once", l.getBlockEntity(deck(3, 1, 3)) instanceof ChestBlockEntity ch && ch.countItem(Items.DIAMOND) == 21, ""); check("block damage restored", d.damage.get(deck(5, 0, 5).asLong()) == 12f, ""); check("anchor restored", d.anchorDown && d.anchorProgress >= 1, ""); check("completed run stays complete, no second credits", d.phase == AdventureData.Phase.COMPLETE && d.creditsShown, d.phase.toString());
            var n = l.getEntitiesOfClass(FloatingContainer.class, new AABB(world(deck(-13, 0, 2)), world(deck(-13, 0, 2))).inflate(4), FloatingContainer::isCaught); check("netted container and partial contents restored", n.size() == 1 && n.get(0).items.countItem(Items.COAL) == 6, n.size() + " found");
            check("deck spot is remembered while aboard", a.isAlive() && d.lastLocal.containsKey(a.getUUID()), "alive " + a.isAlive()); srv.getPlayerList().remove(a); l.setBlock(deck(4, 0, 4), st(Blocks.AIR), 3); l.setBlock(deck(4, 6, 4), st(Blocks.AIR), 3); d.speed = 0; });
        step(20, "rejoin", () -> a = mock(srv, "TesterA"));
        step(12, "rejoined", () -> { Vec3 p = local(a); check("missing standing spot falls back near the core", Math.hypot(p.x - .5, p.z - .5) < 4, p.toString()); });
    }
}
