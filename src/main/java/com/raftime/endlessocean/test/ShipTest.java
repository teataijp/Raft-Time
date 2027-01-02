package com.raftime.endlessocean.test;

import com.mojang.authlib.GameProfile;
import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.combat.AmmoType;
import com.raftime.endlessocean.entity.*;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.item.RepairHammerItem;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.*;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.*;

/**
 * Checks of the fleet on a real server in the ocean world, enabled with -Dendlessocean.shiptest=true. A second start on the
 * same world checks what was saved. Players are server-side mocks: rules are tested, client prediction and looks are not.
 */
public final class ShipTest {
    private ShipTest() {}
    private static int checks, failed, wait = 40; private static boolean built;
    private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>();
    private static MinecraftServer srv; private static ServerLevel l, hell; private static int names;
    private static final Map<Vessel, ServerPlayer> HELM = new LinkedHashMap<>(); private static final List<ServerPlayer> IDLE = new ArrayList<>();
    private static Vec3 sea, p1; private static Vessel raft, small, mid, big, giant, grand, other; private static double n1, n2, n3, course, round; private static Mob mob; private static int bad; private static FloatingEntity find;

    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static String left = ""; private static int aged, still;
    /** A real party of FTB Teams, made with its own commands as players make it. */
    private static void ftb(ServerPlayer a, ServerPlayer b) {
        UUID x = a.getUUID(), y = b.getUUID(); boolean apart = !Teams.allied(x, y); var c = srv.getCommands(); String id = "?";
        c.performPrefixedCommand(a.createCommandSourceStack().withPermission(2), "ftbteams party create mates"); c.performPrefixedCommand(a.createCommandSourceStack(), "ftbteams party invite " + b.getScoreboardName());
        try { Object api = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI").getMethod("api").invoke(null), m = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API").getMethod("getManager").invoke(api); Object t = ((Optional<?>) Class.forName("dev.ftb.mods.ftbteams.api.TeamManager").getMethod("getTeamForPlayerID", UUID.class).invoke(m, x)).orElseThrow(); id = String.valueOf(Class.forName("dev.ftb.mods.ftbteams.api.Team").getMethod("getShortName").invoke(t)); } catch (ReflectiveOperationException e) { id = e.toString(); }
        c.performPrefixedCommand(b.createCommandSourceStack(), "ftbteams party join " + id);
        check("an FTB party sails together", apart && Teams.allied(x, y) && Teams.allied(y, x) && Teams.mates(x).size() == 2, "strangers before " + apart + ", party " + id + ", mates " + Teams.mates(x).size());
        c.performPrefixedCommand(b.createCommandSourceStack(), "ftbteams party leave"); check("and parts again", !Teams.allied(x, y), "");
    }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r}); }
    private static void during(int ticks, Runnable r) { for (int i = 0; i < ticks; i++) step(0, "during", r); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }

    public static ServerPlayer mock(MinecraftServer s, String name) {
        CommonListenerCookie c = CommonListenerCookie.createInitial(new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name), false);
        ServerPlayer p = new ServerPlayer(s, s.overworld(), c.gameProfile(), c.clientInformation());
        Connection k = new Connection(PacketFlow.SERVERBOUND); new EmbeddedChannel(k); NetworkRegistry.configureMockConnection(k);
        s.getPlayerList().placeNewPlayer(k, p, c); p.setInvulnerable(true); return p;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!built) {
            built = true; srv = e.getServer(); l = srv.overworld(); srv.tickRateManager().setTickRate(100);
            try { if (Fleet.of(l).all().isEmpty()) script(); else reload(); } catch (Throwable t) { t.printStackTrace(); check("script", false, t.toString()); }
        }
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) if (p.connection != null) p.connection.resetPosition();
        // helmsmen stand on their ships and take the loaded world with them
        HELM.forEach((v, p) -> { ServerSubLevel s = v.sub(l); if (s != null && v.core != null) { ShipSpots.put(p, s, spot(v)); l.getChunkSource().move(p); } });
        if (wait-- > 0) return;
        if (STEPS.isEmpty()) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); wait = Integer.MAX_VALUE; srv.halt(false); return; }
        Object[] s = STEPS.poll();
        try { ((Runnable) s[2]).run(); } catch (Throwable t) { check((String) s[1], false, "threw " + t); t.printStackTrace(); }
        wait = STEPS.isEmpty() ? 1 : (int) STEPS.peek()[0];
    }

    // ---------------------------------------------------------------- building

    private static Vec3 spot(Vessel v) { return new Vec3(v.core.getX() + 0.5, v.core.getY() + 1, v.core.getZ() + 0.5); }
    private static BlockPos on(Vessel v, int x, int y, int z) { return v.core.offset(x, y, z); }
    private static void set(Vessel v, int x, int y, int z, BlockState s) { l.setBlock(on(v, x, y, z), s, 3); }
    private static ServerSubLevel sub(Vessel v) { return v.sub(l); }
    private static int blocks(Vessel v) { return sub(v) == null ? 0 : Ships.profile(sub(v)).blocks; }
    private static double knots(Vessel v) { return Math.hypot(v.motion.vx, v.motion.vz); }
    private static ChestBlockEntity chest(Vessel v, int x, int y, int z) { set(v, x, y, z, Blocks.CHEST.defaultBlockState()); return (ChestBlockEntity) l.getBlockEntity(on(v, x, y, z)); }
    private static BlockState winch() { return Reg.ANCHOR_WINCH.get().defaultBlockState().setValue(AnchorWinchBlock.FACING, Direction.WEST); }

    /** A hull with the core in the middle of its floor, bow to the south: floor, walls, then ballast above the floor until the count is right. */
    private static Vessel hull(Vec3 at, int len, int wide, int walls, int count) {
        ServerPlayer owner = mock(srv, "Helm" + names++); BlockPos c = BlockPos.containing(at.x, 180, at.z); LinkedHashSet<BlockPos> all = new LinkedHashSet<>(); int hx = wide / 2, z0 = -(len / 2), z1 = z0 + len - 1;
        for (int z = z0; z <= z1; z++) for (int x = -hx; x <= hx; x++) all.add(c.offset(x, 0, z));
        for (int y = 1; y <= walls; y++) for (int z = z0; z <= z1; z++) for (int x = -hx; x <= hx; x++) if (z == z0 || z == z1 || x == -hx || x == hx) all.add(c.offset(x, y, z));
        // mirrored so the hull stays even, and clear of the middle line where masts and people stand
        for (int y = 1; y < walls; y++) for (int z = 0; z < z1; z++) for (int x = 2; x < hx; x++) for (int q = 0; q < 4; q++) if (all.size() < count) all.add(c.offset((q & 2) == 0 ? x : -x, y, (q & 1) == 0 ? z : -z));
        for (BlockPos p : all) l.setBlock(p, p.equals(c) ? Reg.RAFT_CORE.get().defaultBlockState().setValue(RaftCoreBlock.FACING, Direction.SOUTH) : Blocks.OAK_PLANKS.defaultBlockState(), 2 | 16);
        Vessel v = Shipyard.assemble(l, all, c, Vessel.Kind.CREWED); if (v == null) throw new IllegalStateException("not assembled");
        v.owner = owner.getUUID(); v.ownerName = owner.getGameProfile().getName(); Shipyard.afloat(l, v, new Vec3(at.x, 63, at.z));
        set(v, 0, 0, z0 - 1, Reg.RUDDER.get().defaultBlockState().setValue(RudderBlock.FACING, Direction.SOUTH));
        HELM.put(v, owner); return v;
    }
    private static void mast(Vessel v, SailBlock b, int x, int z) { for (int i = 0; i < b.size.height; i++) set(v, x, 1 + i, z, b.defaultBlockState().setValue(SailBlock.FACING, Direction.SOUTH).setValue(SailBlock.PART, i)); }
    private static void sails(Vessel v, boolean open) { for (BlockPos p : List.copyOf(v.sails)) if (l.getBlockEntity(p) instanceof SailBlockEntity s) s.setOpen(open); }
    private static void remove(Vessel v) { ServerPlayer p = HELM.remove(v); if (p != null) IDLE.add(p); ServerSubLevel s = v.sub(l); Fleet.of(l).close(l, v); if (s != null) { s.getPlot().destroyAllBlocks(); Shipyard.discard(l, s); } }
    /** Lean toward the ship's east side, in degrees. */
    private static double lean(Vessel v) { return -Math.toDegrees(Math.asin(Ships.dirToWorld(sub(v).logicalPose(), new Vec3(1, 0, 0)).y)); }
    private static int slept, waited, held; private static Vec3 from;
    /** How the cow of the storm is, and the sea under it. */
    private static String lies() {
        BlockPos p = mob.blockPosition(); var c = l.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4); double near = 1e9; for (ServerPlayer q : l.players()) near = Math.min(near, q.position().subtract(mob.position()).horizontalDistance());
        return "cow at " + mob.position() + ", age " + mob.tickCount + ", removed " + mob.isRemoved() + ", its chunk " + (c == null ? "not there" : c.getFullStatus() + "") + (l.isPositionEntityTicking(p) ? ", alive" : ", asleep") + ", nearest player " + f(near) + ", over her deck " + (Ships.under(mob) == sub(big)) + "; ship at " + big.at + ", speed " + f(knots(big)) + ", allowed " + f(big.edge) + ", held to her deck " + big.asleep.size();
    }
    /** How far the middle of her floor lies under the surface. */
    private static double depth(Vessel v) { Vec3 w = Crew.world(l, v.core); return Ocean.of(l).surface(l, w.x, w.z, 0) - w.y; }
    private static double ride(Vessel v) { return Crew.world(l, v.core).y - Ocean.of(l).surface(l, v.at.x, v.at.z, 0); }

    // ---------------------------------------------------------------- the first start

    private static void script() {
        step(0, "helm", () -> { String r = HelmCheck.all(); System.out.print(r); check("the helm's camera, by numbers", HelmCheck.failures() == 0, HelmCheck.count() + " looks at ships from 3 to 60 blocks"); });
        step(0, "world", () -> {
            Atlas a = Isles.of(l); check("this world is an ocean and its waves run", a != null && Ocean.of(l).active, ""); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); ShipPhysics.waits = false; /* this test measures hulls at five times the usual pace, not how fast the sea is made; DeckTest does that */
            search: for (int r = 700; r < 8000; r += 100) for (int k = 0; k < 24; k++) {
                int x = (int) (Math.cos(k * .2618) * r), z = (int) (Math.sin(k * .2618) * r); if (Ocean.chart(l, x, z + 200, 700).length > 0) continue;
                boolean deep = true; for (int q = -100; q <= 500 && deep; q += 20) for (int w = -160; w <= 160 && deep; w += 40) deep = a.ground(x + w, z + q) < 50;
                if (deep) { sea = new Vec3(x, 63, z); break search; }
            }
            PackReport.ready(l, sea); check("open water found", sea != null, sea + ""); Isle home = a.start(); double calm = 0;
            for (int i = 0; i < 40; i++) calm = Math.max(calm, Ocean.of(l).damping(l, home.x + Math.cos(i * 7.3) * home.radius() * .5, home.z + Math.sin(i * 7.3) * home.radius() * .5));
            double out = Ocean.of(l).damping(l, sea.x, sea.z); check("waves are held back around an island and free at sea", calm < .3 && out > .95, f(calm) + " there, " + f(out) + " here");
            for (String n : List.of("raft_core", "medium_sail", "large_sail", "grand_sail")) check("recipe " + n, srv.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("endlessocean", n)).isPresent(), "");
        });
        step(1, "arrive", () -> { ServerPlayer p = mock(srv, "Founder"); IDLE.add(p); p.teleportTo(l, sea.x, 66, sea.z, 0, 0); l.getChunkSource().move(p); });
        // only a ship for the second start, for machines that are too slow for everything in one go
        if ("restart".equals(System.getProperty("endlessocean.shiptest.only"))) {
            step(200, "one ship", () -> giant = hull(sea.add(70, 0, 0), 26, 11, 5, 700)); step(5, "rig", () -> { for (int z : new int[]{-6, 6}) mast(giant, Reg.LARGE_SAIL.get(), 0, z); set(giant, -5, 6, 0, winch()); }); step(120, "settled", () -> check("she floats", !giant.sinking && Math.abs(ride(giant)) < 5, f(ride(giant)))); ending(); return;
        }
        step(200, "launch", () -> {
            ServerPlayer p = IDLE.remove(0); p.setPos(sea.x, 63.5, sea.z); p.setXRot(70); p.setYRot(0); ItemStack core = new ItemStack(Reg.RAFT_CORE.get(), 2); p.setItemInHand(InteractionHand.MAIN_HAND, core);
            var r = core.use(l, p, InteractionHand.MAIN_HAND); raft = Fleet.of(l).ownedBy(p.getUUID()).stream().findFirst().orElse(null);
            check("a raft core used on water launches a raft", raft != null && core.getCount() == 1, r.getResult() + ""); HELM.put(raft, p); check("its nine blocks move as one structure", blocks(raft) == 9, blocks(raft) + " blocks, mass " + sub(raft).getMassTracker().getMass());
        });
        step(100, "afloat", () -> {
            check("the raft rides the surface", Math.abs(ride(raft)) < .6, "core " + f(ride(raft)) + " from the surface"); check("its owner counts as aboard", raft.crew.size() == 1, raft.crew.size() + "");
            ServerPlayer p = HELM.get(raft); Direction port = raft.facing.getCounterClockWise(); Vec3 left = Ships.dirToWorld(sub(raft).logicalPose(), new Vec3(port.getStepX(), 0, port.getStepZ()));
            p.setPos(Ships.toWorld(sub(raft).logicalPose(), spot(raft).add(port.getStepX() * 1.1, 0, port.getStepZ() * 1.1))); p.setYRot((float) Math.toDegrees(Math.atan2(-left.x, left.z))); n3 = raft.speed(); n1 = raft.motion.wy; n2 = raft.motion.vx * Math.sin(raft.yaw) + raft.motion.vz * Math.cos(raft.yaw); boolean ok = ShipControl.stroke(l, p);
            check("a stroke on the port side moves the raft on and its bow to starboard", ok && raft.motion.wy < n1 && raft.motion.vx * Math.sin(raft.yaw) + raft.motion.vz * Math.cos(raft.yaw) > n2 + .3, "stroke " + ok + " spin " + f(raft.motion.wy));
        });

        // ---- several ships at once, against the speed table
        step(6, "stroke lasts", () -> check("the stroke still drives the raft six ticks later and has not hurt her", raft.speed() > n3 + .3 && raft.motion.wy < -.05 && raft.damage.isEmpty(), "speed through the water " + f(n3) + " to " + f(raft.speed()) + ", spin " + f(raft.motion.wy) + ", " + raft.damage.size() + " damaged"));
        step(1, "pack up", () -> {
            ServerPlayer p = HELM.remove(raft); IDLE.add(p); p.getInventory().clearContent(); ServerSubLevel s = sub(raft); boolean ok = Shipyard.packUp(l, raft, p);
            check("a bare raft packs up into its core and is gone at once", ok && p.getInventory().countItem(Reg.RAFT_CORE.get().asItem()) == 1 && Fleet.of(l).get(raft.id) == null && s.isRemoved() && Ships.byId(l, raft.id) == null && l.getBlockState(raft.core).isAir(), "packed " + ok); p.getInventory().clearContent();
        });
        step(1, "fleet", () -> { small = hull(sea.add(-115, 0, 0), 5, 3, 0, 15); mid = hull(sea.add(-25, 0, 0), 10, 5, 0, 50); big = hull(sea.add(15, 0, 0), 14, 7, 3, 180); giant = hull(sea.add(70, 0, 0), 26, 11, 5, 700); });
        step(5, "rig", () -> { mast(small, Reg.SAIL.get(), 0, 1); for (int z : new int[]{-3, 3}) for (int x : new int[]{-1, 1}) mast(mid, Reg.SAIL.get(), x, z); for (int z : new int[]{-3, 3}) mast(big, Reg.MEDIUM_SAIL.get(), 0, z); for (int z : new int[]{-6, 6}) mast(giant, Reg.LARGE_SAIL.get(), 0, z); });
        step(1, "stow badly", () -> { for (int z = -1; z <= 1; z++) set(small, 1, 1, z, Blocks.STONE.defaultBlockState()); });
        // she rocks a little on the swell, so what counts is how she lies on the whole
        step(100, "loaded raft", () -> { n1 = n2 = 0; bad = 0; });
        during(120, () -> { n1 += lean(small); n2 = Math.max(n2, Math.toDegrees(small.motion.tilt)); bad++; });
        step(1, "stowed badly", () -> { check("a small raft with a heavy load on one side sits level", Math.abs(n1 / bad) < 2 && n2 < 8 && !small.sinking, "leans " + f(n1 / bad) + " degrees on the whole, " + f(n2) + " at most"); for (int z = -1; z <= 1; z++) set(small, 1, 1, z, Blocks.AIR.defaultBlockState()); });
        step(120, "still", () -> { for (Vessel v : List.of(small, mid, big, giant)) { check("a hull of " + (int) v.size() + " lies level and quiet", Math.toDegrees(v.motion.tilt) < 3.5 && knots(v) < 1, "tilt " + f(Math.toDegrees(v.motion.tilt)) + " speed " + f(knots(v)) + " hold " + f(v.hold()) + " ride " + f(ride(v))); sails(v, true); } n3 = srv.getAverageTickTimeNanos() / 1e6; });
        step(900, "speeds", () -> {
            for (Vessel v : List.of(small, mid, big, giant)) { double want = Motion.cruise(v.size(), v.sailPower()); check("speed of " + (int) v.size() + " ship blocks under sail " + v.sailPower(), Math.abs(v.speed() - want) < want * .07 + .1, f(v.speed()) + " against " + f(want)); }
            System.out.println("[XTEST] note four ships sailing: " + f(srv.getAverageTickTimeNanos() / 1e6) + " ms a tick, " + f(Fleet.cost) + " of it ours, before " + f(n3)); check("they keep their course", Math.abs(ShipPhysics.wrap(mid.yaw)) < .2, f(Math.toDegrees(mid.yaw)) + " degrees");
            set(mid, 0, 1, 2, Reg.WHEEL.get().defaultBlockState()); set(mid, -2, 1, 0, winch()); set(giant, -5, 6, 0, winch()); set(small, -1, 1, 0, winch());
        });
        step(5, "helm", () -> { check("a wheel takes a helmsman", ShipControl.operate(HELM.get(mid), on(mid, 0, 1, 2)), ""); n1 = mid.yaw; });
        during(60, () -> { var s = ShipControl.station(HELM.get(mid)); if (s != null) s.right = true; });
        step(1, "turned", () -> check("the rudder turns the ship to starboard", ShipPhysics.wrap(mid.yaw - n1) < -.2, f(Math.toDegrees(ShipPhysics.wrap(mid.yaw - n1))) + " degrees at rudder " + f(mid.rudder)));

        // ---- anchors
        step(1, "let go", () -> { ShipControl.toggleAnchor(l, mid, on(mid, -2, 1, 0)); Vec3 star = new Vec3(-Math.cos(mid.yaw), 0, Math.sin(mid.yaw)), to = new Vec3(mid.ironX - mid.at.x, 0, mid.ironZ - mid.at.z); check("the anchor flies to the side the wheel is turned to", to.dot(star) > 2, f(to.dot(star)) + " blocks to starboard"); ShipControl.leave(HELM.get(mid)); ShipControl.toggleAnchor(l, giant, on(giant, -5, 6, 0)); });
        step(8, "holding", () -> { check("both anchors hold within half a second", mid.holding && giant.holding, ""); p1 = new Vec3(giant.ironX, 0, giant.ironZ); n1 = mid.yaw; n2 = n3 = 0; course = giant.yaw; round = 0; });
        during(200, () -> { round += Math.abs(ShipPhysics.wrap(giant.yaw - course)); course = giant.yaw; n3 += Math.abs(ShipPhysics.wrap(mid.yaw - n1)); n1 = mid.yaw; n2 = Math.max(n2, Math.hypot(mid.at.x - mid.ironX, mid.at.z - mid.ironZ)); });
        step(1, "swung", () -> { check("a fast light ship swings round its anchor", Math.toDegrees(n3) > 70 && n2 < 26, f(Math.toDegrees(n3)) + " degrees in 10 s, never further than " + f(n2)); double slid = Math.hypot(giant.ironX - p1.x, giant.ironZ - p1.z); check("a ship of 700 blocks comes round on hers, and the iron stays where it fell", slid < 1 && Math.toDegrees(round) > 100, f(Math.toDegrees(round)) + " degrees in 10 s, iron moved " + f(slid) + " blocks, " + f(giant.cable) + " of cable out"); n1 = mid.motion.wy; ShipControl.toggleAnchor(l, mid, mid.winch); ShipControl.toggleAnchor(l, giant, giant.winch); sails(small, false); });
        step(6, "raised", () -> check("raising it mid-swing sets the ship free at once, still turning", !mid.holding && Math.abs(mid.motion.wy) > .02, "spin " + f(Math.toDegrees(n1)) + " then " + f(Math.toDegrees(mid.motion.wy))));
        step(100, "slow", () -> { p1 = small.at; ShipControl.toggleAnchor(l, small, on(small, -1, 1, 0)); });
        step(260, "halted", () -> { double d = small.at.subtract(p1).horizontalDistance(); check("a slow ship comes to rest at its anchor", knots(small) < .5 && d < 12, f(knots(small)) + " blocks/s after " + f(d) + " blocks"); p1 = small.at; });
        step(200, "held", () -> check("and stays there", small.at.subtract(p1).horizontalDistance() < 1.5, f(small.at.subtract(p1).horizontalDistance()) + " blocks in 10 s"));

        // ---- lean
        step(1, "load", () -> { sails(big, false); sails(giant, false); sails(mid, false); n1 = lean(big); for (int z = -5; z <= 4; z++) set(big, 2, 1, z, Blocks.STONE.defaultBlockState()); });
        step(200, "leans", () -> { double n = lean(big); check("a load on one side leaves her level", Math.abs(n) < 3.5, f(n1) + " to " + f(n) + " degrees toward the load"); for (int z = -5; z <= 4; z++) set(big, 2, 1, z, Blocks.AIR.defaultBlockState()); });

        // ---- crew work, guns, recoil, war
        step(1, "gun", () -> {
            set(small, 1, 1, 0, Reg.CANNON.get().defaultBlockState()); ChestBlockEntity c = chest(small, 0, 1, -2); c.setItem(4, new ItemStack(Reg.AMMO.get(AmmoType.IRON_SHOT).get(), 3)); c.setItem(5, new ItemStack(Items.OAK_PLANKS, 9));
            other = hull(small.at.add(26, 0, 0), 7, 5, 2, 60); ServerPlayer p = HELM.remove(other); IDLE.add(p); p.teleportTo(l, small.at.x, 90, small.at.z, 0, 0); p.setNoGravity(true);
            mob = EntityType.IRON_GOLEM.create(l); mob.setNoAi(true); mob.moveTo(Crew.world(l, small.core).add(0, 1, 0)); l.addFreshEntity(mob);
        });
        step(60, "crew", () -> {
            BlockPos g = on(small, 1, 1, 0); check("crew finds the weapon and it is free", Crew.freeWeapons(l, small).size() == 1, Crew.weapons(l, small) + ""); check("crew claims it", Crew.claim(l, g, mob) && ShipControl.taken(l, g), ""); check("crew loads it out of a chest", Crew.load(l, small, g) && Crew.count(l, small, s -> s.is(Reg.AMMO.get(AmmoType.IRON_SHOT).get())) == 2, "");
            check("not ready before its reload time", !Crew.fire(l, g, mob, Crew.aimAt(l, other)), ""); check("strangers are not at war", !Diplomacy.hostile(l, small, other), ""); check("deck has room", Crew.deck(l, small, small.at, 20).size() > 3, Crew.deck(l, small, small.at, 20).size() + "");
        });
        step(105, "fire", () -> { BlockPos g = on(small, 1, 1, 0); Vec3 t = Crew.aimAt(l, other); n1 = small.motion.vx; bad = small.damage.size(); n2 = blocks(other); boolean ok = Crew.covers(l, g, t) && Crew.fire(l, g, mob, t); check("crew fires at a ship", ok, "range " + f(t.distanceTo(Crew.world(l, g)))); check("the gun kicks the light ship back", small.motion.vx < n1 - .3, f(n1) + " to " + f(small.motion.vx)); });
        step(5, "recoil lasts", () -> check("she still runs back five ticks later, unhurt by it", small.motion.vx < n1 - .25 && small.damage.size() <= bad, f(n1) + " to " + f(small.motion.vx) + ", " + bad + " damaged before, " + small.damage.size() + " after"));
        step(35, "hit", () -> {
            check("the shot harms a ship nobody is aboard, as only players' may", !other.damage.isEmpty() || blocks(other) < n2, other.damage.size() + " damaged, " + blocks(other) + " of " + (int) n2 + " blocks left"); check("which starts a war", Diplomacy.hostile(l, small, other) && Crew.enemies(l, small, 80).contains(other), "");
            BlockPos p = on(other, 0, 0, 1), w = on(small, 0, 0, 1); n1 = other.worn(p); ShipDurability.damage(l, p, 5, ShipDurability.Cause.WEATHER); ShipDurability.damage(l, p, 5, ShipDurability.Cause.CREATURE); check("weather and creatures leave a ship without people alone", other.worn(p) == n1, "");
            UUID mine = other.owner; ServerPlayer guest = IDLE.stream().filter(q -> q.getUUID().equals(mine)).findFirst().orElseThrow(); other.crew.add(guest); boolean own = ShipDurability.mayHarm(other, ShipDurability.Cause.CREATURE); UUID real = other.owner; other.owner = HELM.get(small).getUUID(); check("a stranger aboard does not lay a ship open, one of her own does", own && !ShipDurability.mayHarm(other, ShipDurability.Cause.CREATURE), "");
            if (net.neoforged.fml.ModList.get().isLoaded("ftbteams")) ftb(guest, HELM.get(small)); else { var board = srv.getScoreboard(); var team = board.addPlayerTeam("mates"); board.addPlayerToTeam(guest.getScoreboardName(), team); board.addPlayerToTeam(HELM.get(small).getScoreboardName(), team); check("a vanilla team sails together where FTB Teams is missing", Teams.allied(other.owner, guest.getUUID()) && Teams.mates(other.owner).size() == 2 && ShipDurability.mayHarm(other, ShipDurability.Cause.CREATURE), ""); board.removePlayerTeam(team); } other.owner = real; other.crew.clear();
            check("crew goes over to the other ship", Crew.transfer(l, mob, other) && Ships.over(l, mob.position()) == sub(other), mob.position() + ""); mob.discard();
            ShipDurability.damage(l, w, 40, ShipDurability.Cause.PLAYER); check("damage is kept with the ship it belongs to", Math.abs(small.worn(w) - 40) < .01 && other.worn(w) == 0, ""); int planks = Crew.count(l, small, s -> s.is(Items.OAK_PLANKS)); String worn = Crew.damaged(l, small) + ", core " + small.core + ", planks " + planks + ", chests " + small.chests; boolean listed = Crew.damaged(l, small).stream().anyMatch(d -> d.pos().equals(w)), mended = Crew.repair(l, small, w);
            check("crew mends it with planks from the chest", listed && mended && small.worn(w) < 20 && Crew.count(l, small, s -> s.is(Items.OAK_PLANKS)) == planks - 1, "listed " + listed + ", mended " + mended + ", worn " + f(small.worn(w)) + " of " + worn);
            set(small, 2, 0, 1, Reg.NET.get().defaultBlockState().setValue(CollectionNetBlock.FACING, Direction.EAST));
        });
        step(3, "drift", () -> { find = new FloatingCrate(Reg.CRATE.get(), l); ((FloatingCrate) find).items.setItem(0, new ItemStack(Items.STRING, 2)); Vec3 w = Crew.world(l, on(small, 4, 0, 1)); find.setPos(w.x, 62.2, w.z); l.addFreshEntity(find); });
        step(60, "caught", () -> { check("a net on any ship holds a crate that drifts by", find.isCaught(), find.position() + " net " + Crew.world(l, on(small, 2, 0, 1))); find.discard(); });

        // ---- ramming
        step(1, "aim", () -> { remove(small); remove(other); Vec3 at = big.at; small = hull(at.add(Math.sin(big.yaw) * 45, 0, Math.cos(big.yaw) * 45), 5, 3, 0, 15); n2 = blocks(big); n1 = 0; p1 = small.at; sails(big, true); });
        during(400, () -> { if (small.damage.isEmpty() && blocks(small) >= 16) n1 = big.speed(); });
        step(1, "rammed", () -> { check("a ship under sail stoves in a raft", small.sinking || !small.damage.isEmpty() || blocks(small) < 16, small.damage.size() + " damaged, " + blocks(small) + " of 16 blocks left"); check("and hardly loses way herself", big.speed() > n1 * .6 && blocks(big) > n2 - 3, f(n1) + " to " + f(big.speed())); check("the raft was pushed along", small.at.subtract(p1).horizontalDistance() > 1, f(small.at.subtract(p1).horizontalDistance())); });

        // ---- the same again with plates of netherite
        step(1, "plated", () -> { remove(small); Vec3 at = big.at; small = hull(at.add(Math.sin(big.yaw) * 45, 0, Math.cos(big.yaw) * 45), 5, 3, 0, 15); p1 = small.at; ItemStack two = new ItemStack(Reg.NETHERITE_HULL.get()); two.grow(1); boolean no = Fittings.fit(l, small, new ItemStack(Items.NETHERITE_INGOT)), a = Fittings.fit(l, small, two), b = Fittings.fit(l, small, two);
            var slot = Fittings.slot(l, small); check("one hull of netherite fits a ship, and nothing else", !no && a && !b && two.getCount() == 1 && Fittings.armoured(small) && slot.getItem(0).getCount() == 1 && !slot.canPlaceItem(0, new ItemStack(Items.DIAMOND)), "left in hand " + two.getCount()); small.struckTimes = 0; });
        during(400, () -> {});
        step(1, "unharmed", () -> { check("rammed, she is pushed but not scratched", small.struckTimes > 0 && small.damage.isEmpty() && blocks(small) == 16 && small.at.subtract(p1).horizontalDistance() > 1, small.struckTimes + " blows, " + small.damage.size() + " damaged, " + blocks(small) + " of 16 blocks, pushed " + f(small.at.subtract(p1).horizontalDistance()));
            BlockPos p = on(small, 0, 0, 1); for (var c : new ShipDurability.Cause[]{ShipDurability.Cause.WEATHER, ShipDurability.Cause.IMPACT}) ShipDurability.damage(l, p, 20, c); float dry = small.worn(p); ShipDurability.damage(l, p, 5, ShipDurability.Cause.CREATURE); float bite = small.worn(p); ShipDurability.damage(l, p, 5, ShipDurability.Cause.PLAYER); check("waves and rocks do nothing, teeth and cannon still do", dry == 0 && bite == 5 && small.worn(p) == 10, dry + ", " + bite + ", " + small.worn(p));
            var slot = Fittings.slot(l, small); ItemStack off = slot.removeItem(0, 1); check("taken off, it comes back and she is wood again", off.is(Reg.NETHERITE_HULL.get()) && !Fittings.armoured(small) && Fittings.strip(l, small).isEmpty(), off + ""); slot.setItem(0, off); check("and back through the slot", Fittings.armoured(small), ""); });

        // ---- storm
        step(1, "storm", () -> { ShipPhysics.waits = true; remove(small); sails(mid, true); cow(); EOConfig.STORM_DAMAGE.set(0.0); SeaData d = SeaData.get(srv); Weather.begin(d, l.random); d.stormHeight = 8; d.rogueAt = -1; d.stormStart = d.activeTicks - EOConfig.STORM_RAMP.get() * 20L; WaveState w = Ocean.of(l).state.copy(); w.storm = .8; w.waveHeight = 7; Ocean.of(l).state = w; });
        step(20, "she stays", () -> { if (mob.isRemoved() || l.getEntity(mob.getUUID()) != mob) { System.out.println("[XTEST] note the cow never came into the world (removed " + mob.isRemoved() + ", age " + mob.tickCount + "), there instead: " + l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(mob.position(), mob.position()).inflate(12)).stream().map(m -> m.getType().toShortString()).toList()); cow(); } });
        step(60, "settled", () -> { p1 = Ships.toLocal(sub(big).logicalPose(), mob.position()); n1 = n2 = n3 = 0; bad = 0; slept = waited = held = 0; from = big.at; System.out.println("[XTEST] note the cow and the sea when it starts: " + lies()); });
        during(400, () -> { n1 = Math.max(n1, Math.toDegrees(big.motion.tilt)); n2 = Math.max(n2, Math.toDegrees(mid.motion.tilt)); n3 = Math.max(n3, Math.abs(ride(mid))); boolean awake = l.isPositionEntityTicking(mob.blockPosition()); if (!awake) slept++; else if (!mob.onGround()) bad++; if (big.edge <= 0) waited++; if (!big.asleep.isEmpty()) held++; if (l.getGameTime() % 100 == 0) System.out.println("[XTEST] note " + lies()); });
        step(1, "weathered", () -> { ShipPhysics.waits = false;
            check("ships follow storm waves without standing on end", n1 < 32 && n2 < 36 && n3 < 4, "tilt " + f(n1) + " and " + f(n2) + ", off the surface " + f(n3)); double slid = Ships.toLocal(sub(big).logicalPose(), mob.position()).distanceTo(p1); check("a cow keeps its feet on the deck", slid < 4 && mob.isAlive() && bad < 60, "moved " + f(slid) + ", in the air for " + bad + " of 400 ticks awake, asleep for " + slept + ", held to the deck for " + held + ", she waited for " + waited + " and made " + f(big.at.subtract(from).horizontalDistance()) + " blocks, " + lies());
            mob.discard(); SeaData d = SeaData.get(srv); Weather.end(d, l.random); d.nextStorm = Long.MAX_VALUE / 2; WaveState w = Ocean.of(l).state.copy(); w.storm = 0; w.waveHeight = .4; Ocean.of(l).state = w; EOConfig.STORM_DAMAGE.set(1.0); sails(big, false); sails(mid, false);
        });

        // ---- flooding, patching, sinking, the wreck
        step(200, "hole", () -> { chest(big, 1, 1, 0).setItem(7, new ItemStack(Items.EMERALD, 13)); check("a sound hull keeps the sea out", big.holes.isEmpty() && big.water < .01 && big.hold() > 50, "hold " + f(big.hold()) + " water " + f(big.water)); n1 = big.at.y; l.destroyBlock(on(big, -2, 0, 4), false); });
        step(300, "leaks", () -> {
            check("a hole in the floor is found and lets water in", big.holes.size() == 1 && Crew.holes(big).contains(on(big, -2, 0, 4)) && big.water > 2, big.holes.size() + " holes, " + f(big.water) + " blocks of water"); HullProfile h = Ships.profile(sub(big)); check("water stands in the hold", h.flood > on(big, 0, 1, 0).getY() - .1, h.flood + "");
            n2 = big.water; ((ChestBlockEntity) l.getBlockEntity(on(big, 1, 1, 0))).setItem(8, new ItemStack(Items.OAK_PLANKS, 4)); check("crew patches it from the chest", Crew.patch(l, big, on(big, -2, 0, 4)), "");
        });
        step(100, "patched", () -> { Fittings.fit(l, big, new ItemStack(Reg.NETHERITE_HULL.get())); check("patched, she is pumped dry", big.holes.isEmpty() && big.water < n2, f(n2) + " to " + f(big.water)); n1 = n3 = 0; bad = 0; });
        during(120, () -> { n1 += depth(big); bad++; });
        step(1, "holed", () -> { n1 /= bad; bad = 0; for (int[] h : new int[][]{{-2, -4}, {2, -4}, {-2, 4}, {2, 4}, {0, 5}, {0, -5}}) l.destroyBlock(on(big, h[0], 0, h[1]), false); });
        step(240, "fills", () -> n2 = big.water);
        during(120, () -> { n3 += depth(big); bad++; });
        step(1, "settles", () -> check("water aboard presses her down", n3 / bad > n1 + .15 || big.sinking, f(n1) + " to " + f(n3 / bad) + " under the surface with " + f(n2) + " to " + f(big.water) + " blocks of water"));
        step(2200, "sinks", () -> check("left alone with six holes she founders", big.sinking || Fleet.of(l).get(big.id) == null, "water " + f(big.water) + " of " + f(big.hold())));
        step(2000, "wreck", () -> {
            check("her record is closed", Fleet.of(l).get(big.id) == null && sub(big) == null, "at " + big.at); BlockPos w = Shipyard.LAST_WRECK; int planks = 0, em = 0, under = 0, plates = 0;
            if (w != null) for (BlockPos p : BlockPos.betweenClosed(w.offset(-14, -9, -14), w.offset(14, 9, 14))) { if (l.getBlockState(p).is(Blocks.OAK_PLANKS)) { planks++; if (p.getY() < 55) under++; } if (l.getBlockEntity(p) instanceof ChestBlockEntity c) { em += c.countItem(Items.EMERALD); plates += c.countItem(Reg.NETHERITE_HULL.get()); } }
            check("she lies on the seabed as ordinary blocks", planks > 110 && under > 100, planks + " planks at " + w); check("with her cargo", em == 13, em + " emeralds"); check("and her netherite hull", plates == 1, plates + ""); HELM.remove(big);
        });

        // ---- a grand ship, and what the restart will look at
        step(1, "grand", () -> { giant.motion.vx = giant.motion.vz = 0; grand = hull(giant.at.add(-60, 0, 0), 48, 17, 8, 2500); });
        step(5, "masts", () -> { for (int z : new int[]{-18, -6, 6, 18}) mast(grand, Reg.GRAND_SAIL.get(), 0, z); });
        step(150, "set", () -> { check("her masts stand twenty high", l.getBlockState(on(grand, 0, 20, 6)).is(Reg.GRAND_SAIL.get()) && grand.sails.size() == 4, grand.sails.size() + " sails"); sails(grand, true); });
        step(1000, "sailed", () -> { double want = Motion.cruise(grand.size(), grand.sailPower()); check("speed of the grand ship of " + (int) grand.size() + " blocks", Math.abs(grand.speed() - want) < want * .08, f(grand.speed()) + " against " + f(want)); System.out.println("[XTEST] note grand ship: " + f(srv.getAverageTickTimeNanos() / 1e6) + " ms a tick, " + f(Fleet.cost) + " of it ours"); remove(grand); });
        // ---- a lake high above the sea
        step(1, "lake", () -> { BlockPos c = BlockPos.containing(giant.at.x + 40, 120, giant.at.z); for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = -3; y <= 0; y++) l.setBlock(c.offset(x, y, z), (Math.abs(x) == 6 || Math.abs(z) == 6 || y == -3 ? Blocks.STONE : Blocks.WATER).defaultBlockState(), 2 | 16); other = null; BlockPos b = Shipyard.berth(l, c.getCenter()); if (b != null) other = Shipyard.launch(l, b, Direction.EAST, IDLE.get(0)); n1 = c.getY() + .89; });
        step(100, "lake lies", () -> { boolean up = other != null && sub(other) != null; double y = up ? Crew.world(l, other.core).y : 0; check("a raft floats on a lake above the sea", up && Math.abs(y - n1) < .6 && !other.sinking, "core at " + f(y) + ", water at " + f(n1)); if (up) remove(other); });

        // ---- the same code on the lava sea of the Nether
        step(1, "nether", () -> { hell = srv.getLevel(net.minecraft.world.level.Level.NETHER); ServerPlayer p = IDLE.get(0); p.setInvulnerable(true); p.setNoGravity(true); p.teleportTo(hell, 8, 100, 8, 0, 0); hell.getChunkSource().move(p); });
        step(300, "lava", () -> {
            BlockPos b = null; for (int x = -90; x < 106 && b == null; x += 3) for (int z = -90; z < 106 && b == null; z += 3) if (hell.hasChunk(x >> 4, z >> 4)) b = Shipyard.berth(hell, new Vec3(x, 31.5, z)); check("there is a berth on lava", b != null, b + ""); if (b == null) return;
            other = Shipyard.launch(hell, b, Direction.NORTH, IDLE.get(0)); check("a raft core on lava launches an obsidian raft", other != null && other.sub(hell) != null && hell.getBlockState(other.core.north()).is(Blocks.OBSIDIAN), "at " + b); });
        step(120, "floats on lava", () -> { if (other == null || other.sub(hell) == null) { check("it floats on the lava", false, "gone"); return; } double y = Ships.worldCenter(hell, other.core).y; check("it floats on the lava", Math.abs(y - Ocean.rest(hell)) < 1 && !other.sinking, "core at " + f(y)); Fleet.of(hell).close(hell, other); });

        ending();
    }
    /** What the second start will look at. */
    private static void ending() {
        step(1, "save", () -> {
            check("the fleet knows its owners", Fleet.of(l).ownedBy(giant.owner).size() == 1, ""); ServerPlayer h = HELM.get(giant); BlockPos p = on(giant, 1, 0, 9); ShipDurability.damage(l, p, 30, ShipDurability.Cause.PLAYER); h.getInventory().clearContent(); h.getInventory().add(new ItemStack(Items.OAK_PLANKS, 2)); check("the hammer still repairs", RepairHammerItem.strike(l, h, p, new ItemStack(Reg.HAMMER.get())), "");
            ShipDurability.damage(l, on(giant, 2, 0, 9), 20, ShipDurability.Cause.PLAYER); Fleet.rename(l, giant, "Second Wind"); Fittings.fit(l, giant, new ItemStack(Reg.NETHERITE_HULL.get())); l.destroyBlock(on(giant, 1, 0, 11), false); ShipControl.toggleAnchor(l, giant, on(giant, -5, 6, 0)); chest(giant, 1, 1, 0).setItem(3, new ItemStack(Items.DIAMOND, 21));
        });
        step(100, "last", () -> { check("one ship is ready for the restart", Fleet.of(l).get(giant.id) == giant && giant.holes.size() == 1 && giant.holding, giant.holes.size() + " holes, anchor " + giant.holding); for (Vessel v : List.copyOf(Fleet.of(l).all())) if (v != giant) remove(v); });
        step(60, "end", () -> {});
    }

    // ---------------------------------------------------------------- after a restart

    private static void reload() {
        Vessel v = Fleet.of(l).all().iterator().next(); EOConfig.WIND_SHIFT.set(0.0);
        check("the ship is on record after a restart", v.name.equals("Second Wind") && v.owner != null && v.core != null, v.name + " of " + v.ownerName + " at " + v.at); check("with her anchor, damage and hole", v.anchorDown && v.holding && !v.damage.isEmpty() && v.holes.size() == 1 && v.water > 0, v.damage.size() + " damaged, " + v.holes.size() + " holes, water " + f(v.water)); check("still fitted with netherite", Fittings.armoured(v), Fittings.fitted(v) + ""); p1 = v.at;
        step(5, "back", () -> { ServerPlayer p = mock(srv, v.ownerName); IDLE.add(p); if (p.position().distanceTo(v.at) > 60) p.teleportTo(l, v.at.x, v.at.y + 8, v.at.z, 0, 0); l.getChunkSource().move(p); });
        step(400, "loaded", () -> {
            check("she loads again", sub(v) != null, ""); if (sub(v) == null) return; check("close to where she lay", v.at.subtract(p1).horizontalDistance() < 20, f(v.at.subtract(p1).horizontalDistance())); check("afloat", !v.sinking && Math.abs(v.at.y - 63) < 8, v.at.y + "");
            check("her cargo is intact", l.getBlockEntity(on(v, 1, 1, 0)) instanceof ChestBlockEntity c && c.countItem(Items.DIAMOND) == 21, ""); check("the owner is aboard again", v.crew.size() == 1, IDLE.get(0).position() + " ship " + v.at);
        });
        step(20, "gone", () -> {});
    }
    /** A cow on her deck. The pack's Shiny now and then puts a creature of its own in the place of one that is about to come; ours then stands in the air for ever and looks as if the ship had lost it, so another one is asked for. */
    private static void cow() { for (int i = 0; i < 8; i++) { mob = EntityType.COW.create(l); mob.goalSelector.removeAllGoals(g -> true); mob.moveTo(Crew.world(l, on(big, 0, 1, 1))); if (l.addFreshEntity(mob) && l.getEntity(mob.getUUID()) == mob) return; System.out.println("[XTEST] note the cow was not let into the world, another one is asked for"); mob.discard(); } }
}
