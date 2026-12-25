package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.SailBlock;
import com.raftime.endlessocean.entity.*;
import com.raftime.endlessocean.grapple.*;
import com.raftime.endlessocean.item.HookItem;
import com.raftime.endlessocean.session.SeaData;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.*;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.*;

import java.util.*;
import java.util.function.*;

/**
 * Hooks on a real server (-Dendlessocean.grappletest=true). A stand-in player is moved by the same code as a real one and reports each step
 * with the packets a real game sends, so the server's own checks have their say. Keys, lag and looks are for the client run.
 */
public final class GrappleTest {
    private GrappleTest() {}
    private static MinecraftServer srv; private static ServerLevel l; private static volatile long ticks; private static int checks, failed; private static volatile ServerPlayer p; private static volatile Rider r; private static Vec3 sea;
    private static int refused, hover, longest; private static double fell, most, stretch; private static volatile boolean drive;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    private static String f(Vec3 v) { return v == null ? "-" : f(v.x) + " " + f(v.y) + " " + f(v.z); }
    private static <T> T get(Supplier<T> s) { return srv.submit(s).join(); }
    private static void on(Runnable q) { srv.submit(q).join(); }
    private static void ticks(int n) throws InterruptedException { long until = ticks + n; while (ticks < until) Thread.sleep(1); }
    private static boolean until(int n, Supplier<Boolean> b) throws InterruptedException { for (int i = 0; i < n; i++) { if (get(b)) return true; ticks(1); } return get(b); }
    private static HookEntity hook() { return get(() -> HookEntity.of(p)); }

    /** After the hooks have ticked and before the connections would: what the server would hold against a flier here ends in a kick after 80 of these. */
    @SubscribeEvent public static void look(LevelTickEvent.Post e) { if (e.getLevel() != l || p == null || !drive) return; if (p.connection.clientIsFloating) hover++; else hover = 0; longest = Math.max(longest, hover); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (srv == null) { srv = e.getServer(); l = srv.overworld(); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv); Thread t = new Thread(GrappleTest::script, "grapple test"); t.setDaemon(true); t.start(); }
        if (p != null) { try { if (drive) step(); } catch (Throwable x) { x.printStackTrace(); check("a tick on the rope", false, x + ""); drive = false; } l.getChunkSource().move(p); }
        ticks++;
    }
    /** The player as their own game has them. Sable leaves hulls to that side and does nothing about them for a ServerPlayer, so this has to be another kind of player. It is in no level. */
    private static class Body extends Player {
        Body(ServerPlayer p) { super(p.level(), p.blockPosition(), 0, p.getGameProfile()); setPos(p.position()); setInvulnerable(true); }
        @Override public boolean isSpectator() { return false; } @Override public boolean isCreative() { return false; }
    }
    private static Body b;
    /** One tick of a real game: move by itself, then tell the server. */
    private static void step() {
        Vec3 from = b.position(); b.baseTick(); b.travel(Vec3.ZERO); EntityMovementExtension m = (EntityMovementExtension) b; Vec3 to = b.position(); boolean ground = b.onGround();
        // walking, which the stand-in has no keys for
        if (ground && !r.reel) b.setDeltaMovement(b.getDeltaMovement().add(r.leanX * .1, 0, r.leanZ * .1));
        most = Math.max(most, to.distanceTo(from)); HookEntity h = HookEntity.of(p); if (h != null && h.held() && r.riding() && !ground && h.anchor() != null) stretch = Math.max(stretch, to.add(0, 1.2, 0).distanceTo(h.anchor()) - r.length());
        SubLevel deck = m.sable$getTrackingSubLevel(); Vec3 say = deck == null ? to : Ships.toLocal(deck.logicalPose(), to); p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(say.x, say.y, say.z, ground)); fell = Math.max(fell, p.fallDistance);
        if (p.position().distanceTo(to) > .1) { refused++; accept(); p.setPos(to); }
    }
    /** The stand-in never answers a teleport, so the server is made to stop waiting for that. */
    private static void accept() { try { var w = net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredField("awaitingPositionFromClient"); w.setAccessible(true); w.set(p.connection, null); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); } }

    private static void counter(String n, int v) { try { var w = net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredField(n); w.setAccessible(true); w.setInt(p.connection, v); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); } }
    private static void to(Vec3 at) throws InterruptedException { on(() -> { HookEntity h = HookEntity.of(p); if (h != null) h.discard(); ((EntityMovementExtension) p).sable$setTrackingSubLevel(null); p.setPos(at); p.setDeltaMovement(Vec3.ZERO); p.fallDistance = 0; b = new Body(p); refused = longest = hover = 0; fell = most = 0; stretch = -9; accept(); r = new Rider(b, (h2, len, over) -> h2.told(p, (float) len, over)); Grapple.TEST.put(p.getUUID(), r); }); boolean was = drive; drive = false; // everything a hook flies through has to be there
        if (!ready(at)) { if (!until(1500, () -> ready(at))) check("the world is there", false, f(at)); ticks(15); } drive = was; }
    private static boolean ready(Vec3 at) { for (int i = -2; i <= 2; i++) for (int k = -1; k <= 1; k++) if (!l.isPositionEntityTicking(BlockPos.containing(at.x + i * 16, at.y, at.z + k * 16))) return false; return true; }
    private static void keys(boolean reel, boolean out, boolean jump, double x, double z) { on(() -> { r.reel = reel; r.out = out; r.jump = jump; r.leanX = x; r.leanZ = z; }); }
    private static void hold(ItemStack s) { on(() -> p.setItemInHand(InteractionHand.MAIN_HAND, s)); }
    private static void look(Vec3 at) { Vec3 d = at.subtract(p.getEyePosition()); p.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z))); p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()))); p.yHeadRot = p.getYRot(); }
    private static void fling(Vec3 at) { on(() -> { look(at); ((HookItem) p.getMainHandItem().getItem()).throwHook(p, p.getMainHandItem(), 1); }); }
    private static boolean cast(Vec3 at) throws InterruptedException { fling(at); return until(40, () -> { HookEntity h = HookEntity.of(p); return h != null && h.held(); }); }
    private static void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block b) { on(() -> { for (BlockPos q : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) l.setBlock(q, b.defaultBlockState(), 2); }); }
    private static void fair(String n) { check(n + ": the server lets every step pass", refused == 0 && longest < 40, refused + " refused, at most " + longest + " ticks counted as flying"); }

    private static void script() {
        try {
            on(() -> { sea = ClientDemo.openSea(l); ServerPlayer q = ShipTest.mock(srv, "Climber"); q.setGameMode(GameType.SURVIVAL); q.setInvulnerable(true); q.setPos(sea.x, 100, sea.z); p = q; }); ticks(200);
            part("cliff", GrappleTest::cliff); part("swing", GrappleTest::swing); part("limits", GrappleTest::limits); part("crate", GrappleTest::crate); part("ship", GrappleTest::ship); part("landing", GrappleTest::landing);
        } catch (Throwable t) { t.printStackTrace(); check("script", false, t + ""); }
        finally { drive = false; System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.execute(() -> srv.halt(false)); }
    }
    private interface Part { void run() throws Exception; }
    private static void part(String n, Part q) { try { q.run(); } catch (Throwable t) { t.printStackTrace(); check(n, false, "threw " + t); } drive = false; }

    /** Four hooks up a cliff of 20 blocks. */
    private static void cliff() throws Exception {
        int x = (int) sea.x, z = (int) sea.z, before = 999; fill(x - 6, 99, z - 3, x + 12, 99, z + 3, Blocks.STONE); fill(x + 6, 100, z - 3, x + 12, 119, z + 3, Blocks.STONE);
        ItemStack arm = new ItemStack(Reg.DIAMOND_HOOK.get()); arm.set(DataComponents.ITEM_NAME, Component.translatable("endlessocean.legend.long_arm")); check("the Long Arm is known", HookItem.grade(arm) == 3 && HookItem.grade(new ItemStack(Reg.DIAMOND_HOOK.get())) == 2, HookItem.grade(arm) + "");
        for (ItemStack s : List.of(new ItemStack(Reg.WOODEN_HOOK.get()), new ItemStack(Reg.IRON_HOOK.get()), new ItemStack(Reg.DIAMOND_HOOK.get()), arm)) {
            String n = "hook " + HookItem.grade(s); to(new Vec3(x + .5, 100, z + .5)); hold(s); drive = true; ticks(5); boolean bit = cast(new Vec3(x + 6, 119.5, z + .5)); if (!bit) { check(n + " bites the cliff", false, get(() -> { HookEntity h = HookEntity.of(p); return f(p.position()) + (h == null ? ", no hook" : ", hook at " + f(h.position()) + " going " + f(h.getDeltaMovement()) + ", " + h.tickCount + " ticks old, has " + h.target()); })); continue; }
            Vec3 a = get(() -> HookEntity.of(p).anchor()); check(n + " bites the cliff", a.distanceTo(new Vec3(x + 6, 119.5, z + .5)) < .6, "at " + f(a)); check(n + " wears", s.getDamageValue() == 2, s.getDamageValue() + ""); ticks(3); Vec3 q = p.position(); check(n + " tugs at once", q.x > x + .55 && q.y > 100.2, f(q));
            keys(true, false, false, 1, 0); long t0 = ticks; boolean up = until(140, () -> p.onGround() && p.getY() > 119.9); int t = (int) (ticks - t0); check(n + " pulls up 20 blocks onto the top", up && t < before + 6, t + " ticks to " + f(p.position()) + ", fastest " + f(most * 20) + " blocks a second, arrivals " + r.arrivals); before = t;
            check(n + " lets go at the hold", hook() == null, ""); fair(n); drive = false;
        }
        fill(x + 6, 100, z - 3, x + 12, 119, z + 3, Blocks.AIR); fill(x + 24, 98, z - 3, x + 24, 112, z + 3, Blocks.STONE); Vec3 far = new Vec3(x + 24, 104, z + .5);
        to(new Vec3(x - 5.5, 100, z + .5)); hold(new ItemStack(Reg.WOODEN_HOOK.get())); drive = true; ticks(3); check("a wooden hook does not reach 29 blocks", !cast(far), ""); to(new Vec3(x - 5.5, 100, z + .5)); hold(new ItemStack(Reg.IRON_HOOK.get())); check("an iron one does", cast(far), "");
    }

    /** From a ledge under a beam: hang, pump, let out rope, leap. */
    private static void swing() throws Exception {
        int x = (int) sea.x + 40, z = (int) sea.z; Vec3 ledge = new Vec3(x - 10.5, 109, z + .5), beam = new Vec3(x + .3, 120, z + .5); fill(x, 120, z - 2, x, 120, z + 2, Blocks.OAK_LOG); fill(x - 14, 108, z - 2, x - 10, 108, z + 2, Blocks.STONE);
        to(ledge); ticks(20); hold(new ItemStack(Reg.IRON_HOOK.get())); drive = true; ticks(4); if (!cast(beam)) { check("bites a beam overhead", false, f(p.position())); return; }
        keys(false, false, false, 1, 0); double fast = 0, down = 0, py = p.getY(), low = 999, far = -99, was = -1; int turns = 0; for (int i = 0; i < 160; i++) { ticks(1); double q = p.getX() - x - .5; if (q * was < 0) { turns++; fast = Math.max(fast, b.getDeltaMovement().length()); } was = q; down += Math.max(0, py - p.getY()); py = p.getY(); far = Math.max(far, q); low = Math.min(low, p.getY()); keys(false, false, false, Math.signum(b.getDeltaMovement().x), 0); }
        check("swings to and fro", turns >= 3 && far > 6, turns + " crossings, " + f(far) + " past the beam, lowest " + f(low) + ", " + f(fast * 20) + " blocks a second at the bottom"); check("the rope keeps its length", stretch < .15, "stretched by " + f(stretch)); check("a swing does not add up to a fall", fell < 16 && down > fell * 2, "went down " + f(down) + " in all, fall counted " + f(fell));
        keys(false, false, false, 0, 0); ticks(200); double len = r.length(); fair("swing"); keys(false, true, false, 0, 0); ticks(20); check("sneaking lets out rope", r.length() > len + 4, f(len) + " to " + f(r.length())); keys(false, false, false, 0, 0); ticks(100); fair("hanging");
        fill(x - 14, 108, z - 2, x - 10, 108, z + 2, Blocks.AIR); // or the swing ends where it began
        // half a second of swinging that arrives in one tick, with the counters of a live connection
        keys(false, false, false, 1, 0); for (int i = 0; i < 200 && b.getDeltaMovement().length() < 1.1; i++) { keys(false, false, false, b.getDeltaMovement().x < 0 ? -1 : 1, 0); ticks(1); } double[] far2 = new double[1];
        on(() -> { drive = false; p.connection.resetPosition(); counter("tickCount", 1); counter("knownMovePacketCount", 0); counter("receivedMovePacketCount", 0); Vec3 q = p.position(); refused = 0; for (int i = 0; i < 12; i++) step(); far2[0] = p.position().distanceTo(q); counter("tickCount", 0); drive = true; }); check("a hitch does not throw them back", refused == 0 && far2[0] > 8, "12 steps and " + f(far2[0]) + " blocks at once, " + refused + " refused");
        keys(true, false, false, 0, 0); ticks(8); for (int i = 0; i < 300 && !(b.getDeltaMovement().x > .7 && p.getX() - x > 3); i++) { keys(false, false, false, b.getDeltaMovement().x < 0 ? -1 : 1, 0); ticks(1); }
        Vec3 from = p.position(), v = b.getDeltaMovement(); keys(false, false, true, 1, 0); ticks(2); Vec3 w = b.getDeltaMovement(); check("a jump lets go with a push", hook() == null && r.leaps == 1 && w.x >= v.x - .05 && w.y > v.y - .1, f(v) + " to " + f(w)); keys(false, false, false, 1, 0); ticks(14); check("and the speed stays", p.getX() - from.x > v.x * 12, "flew " + f(p.getX() - from.x) + " in 16 ticks, now " + f(b.getDeltaMovement().x)); fair("leap"); check("a leap is no licence to go anywhere", !get(() -> Grapple.allows(p, from.x + 300, from.y, from.z)), "");
        fill(x - 14, 108, z - 2, x - 10, 108, z + 2, Blocks.STONE); to(ledge); ticks(3); boolean again = cast(beam); fill(x, 120, z - 2, x, 120, z + 2, Blocks.AIR); ticks(3); check("no hold without its block", again && hook() == null, "");
    }

    /** What the server does not take from anybody. */
    private static void limits() throws Exception {
        int x = (int) sea.x + 40, z = (int) sea.z; fill(x, 112, z - 2, x, 114, z + 2, Blocks.STONE); Vec3 at = new Vec3(x - 10.5, 109, z + .5), aim = new Vec3(x, 113.5, z + .5); hold(new ItemStack(Reg.IRON_HOOK.get()));
        to(at); check("bites for the checks", cast(aim), ""); HookEntity h = hook(); on(() -> { h.told(p, Float.NaN, false); h.told(p, 1e9f, false); }); check("nonsense lengths are not taken", h.sag(5) <= 3, f(h.sag(5))); on(() -> p.setPos(x - 60, 109, z)); ticks(3); check("too far away and it is gone", hook() == null, "");
        to(at); cast(aim); fill(x - 5, 105, z - 4, x - 5, 118, z + 4, Blocks.STONE); ticks(10); boolean still = hook() != null; ticks(24); check("a line cut off by a wall lets go after a moment", still && hook() == null, "after 10 ticks still there " + still); fill(x - 5, 105, z - 4, x - 5, 118, z + 4, Blocks.AIR);
        // standing in the air above the hold is flying, whatever a game says
        to(at); cast(aim); on(() -> p.setPos(x, 119, z + .5)); int n = 0; for (int i = 0; i < 80; i++) { on(() -> { p.setOnGround(false); p.connection.clientIsFloating = true; }); ticks(1); if (get(() -> p.connection.clientIsFloating)) n++; } check("nobody hovers above their hook", n > 25, "counted as flying in " + n + " of 80 ticks");
        on(() -> EOConfig.HOOK_GRAPPLE.set(false)); to(at); check("switched off, stone does not hold", !cast(aim), ""); fill(x, 112, z - 2, x, 114, z + 2, Blocks.WAXED_OXIDIZED_COPPER); to(at); check("but temple copper does", cast(aim), ""); on(() -> EOConfig.HOOK_GRAPPLE.set(true)); to(at); fill(x, 112, z - 2, x, 114, z + 2, Blocks.AIR);
    }

    private static void crate() throws Exception {
        int x = (int) sea.x + 40, z = (int) sea.z; fill(x - 14, 64, z - 2, x - 10, 64, z + 2, Blocks.STONE); to(new Vec3(x - 11.5, 65, z + .5)); hold(new ItemStack(Reg.WOODEN_HOOK.get()));
        FloatingEntity c = get(() -> { FloatingCrate q = new FloatingCrate(Reg.CRATE.get(), l); q.setPos(x, 62.5, z + .5); l.addFreshEntity(q); return q; }); ticks(30);
        Vec3 was = p.position(), lay = c.position(); fling(lay.add(0, .4, 0)); boolean on = until(40, () -> HookEntity.of(p) != null && HookEntity.of(p).target() == c); check("a crate is hooked, not climbed", on && !hook().held(), f(lay)); if (!on) return;
        for (int i = 0; i < 200 && hook() != null; i++) { on(() -> { HookEntity h = HookEntity.of(p); if (h != null) h.reel(p); }); ticks(1); }
        check("and comes to the thrower", hook() == null && (c.isRemoved() || c.position().subtract(was).horizontalDistance() < 5.1) && p.position().distanceTo(was) < .2, "from " + f(lay) + " to " + f(c.position()) + ", thrower moved " + f(p.position().distanceTo(was)));
    }

    /** On a ship under sail: swing from her yard, fall behind, and climb her side out of the water. */
    private static void ship() throws Exception {
        Vec3 at = sea.add(0, 0, 90); to(at.add(0, 12, 0)); ticks(100); Vessel v = get(() -> ClientDemo.boat(l, p, at, 27, 11, 5, true)); ticks(5);
        on(() -> { for (int i = 0; i < 14; i++) { l.setBlock(v.core.offset(0, 5 + i, -5), Reg.LARGE_SAIL.get().defaultBlockState().setValue(SailBlock.FACING, Direction.SOUTH).setValue(SailBlock.PART, i), 3); l.setBlock(v.core.offset(0, 5 + i, 7), Blocks.OAK_LOG.defaultBlockState(), 3); } for (int i = -4; i < 0; i++) l.setBlock(v.core.offset(i, 18, 7), Blocks.OAK_LOG.defaultBlockState(), 3); });
        ticks(60); on(() -> ClientDemo.sails(l, v, true)); Function<Vec3, Vec3> w = q -> Ships.toWorld(v.sub(l).logicalPose(), Vec3.atLowerCornerOf(v.core).add(q)), in = q -> Ships.toLocal(v.sub(l).logicalPose(), q).subtract(Vec3.atLowerCornerOf(v.core)); Vec3 spot = new Vec3(-2.5, 5.05, 1.5);
        drive = false; for (int i = 0; i < 160; i++) { on(() -> p.setPos(w.apply(spot))); ticks(1); }
        to(get(() -> w.apply(spot))); hold(new ItemStack(Reg.DIAMOND_HOOK.get())); drive = true; ticks(10); Vec3 a0 = get(() -> in.apply(p.position())); double speed = v.speed(); check("stands on the deck of a ship under sail", speed > 1.5 && a0.distanceTo(new Vec3(-2.5, 5, 1.5)) < 1, f(speed) + " blocks a second, at " + f(a0));
        boolean bit = cast(get(() -> w.apply(new Vec3(-2.5, 18.3, 7.2)))); check("bites a yard of the sailing ship", bit && hook().ship() == v.sub(l), ""); if (!bit) return; Vec3 h0 = get(() -> in.apply(HookEntity.of(p).anchor())), s0 = v.at;
        keys(true, false, false, 0, 0); ticks(6); keys(false, false, false, 0, 1); double wide = 0; for (int i = 0; i < 120; i++) { ticks(1); Vec3 q = get(() -> in.apply(p.position())); wide = Math.max(wide, Math.hypot(q.x - h0.x, q.z - h0.z)); } Vec3 h1 = get(() -> HookEntity.of(p) == null ? null : in.apply(HookEntity.of(p).anchor()));
        check("the hold moves with her", h1 != null && h1.distanceTo(h0) < .05 && v.at.distanceTo(s0) > 10, "ship made " + f(v.at.distanceTo(s0)) + ", hold moved " + (h1 == null ? "away" : f(h1.distanceTo(h0))) + " on her"); check("and so does the swing", wide < 14 && stretch < .8, "at most " + f(wide) + " from under the hold, stretch " + f(stretch)); fair("under sail");
        keys(true, false, false, 0, 1); boolean top = until(100, () -> r.arrivals > 0); check("up into her rigging", top, f(get(() -> in.apply(p.position()))) + ", hold " + f(h0)); keys(false, false, false, 0, 0); ticks(20);
        // overboard, abeam
        Vec3 water = get(() -> w.apply(new Vec3(-13, 0, 2))); drive = false; to(new Vec3(water.x, 61.6, water.z)); drive = true; ticks(6); boolean wet = get(() -> b.isInWater()); bit = cast(get(() -> w.apply(new Vec3(-4.9, 5.4, 4.5)).add(v.motion.vx * .2, 0, v.motion.vz * .2))); check("a swimmer hooks her side", wet && bit && hook().ship() == v.sub(l), "in water " + wet + ", bit " + bit + " at " + f(get(() -> in.apply(p.position())))); if (!bit) return;
        ticks(30); double back = get(() -> HookEntity.of(p) == null ? 99. : p.position().distanceTo(HookEntity.of(p).anchor())); check("she tows them along", back < 16, f(back) + " behind the hold"); Vec3 side = get(() -> Ships.dirToWorld(v.sub(l).logicalPose(), new Vec3(1, 0, 0))); keys(true, false, false, side.x, side.z);
        boolean aboard = until(160, () -> { Vec3 q = in.apply(p.position()); return p.onGround() && q.y > 4 && Math.abs(q.x) < 6; }); check("and the rope brings them aboard", aboard, f(get(() -> in.apply(p.position()))) + ", arrivals " + r.arrivals); fair("boarding");
    }

    private static void landing() throws Exception {
        on(() -> { p.setInvulnerable(false); p.removeAllEffects(); }); ticks(80); double[] hurt = new double[2]; on(() -> { for (int i = 0; i < 2; i++) { p.setHealth(20); p.invulnerableTime = 0; if (i == 1) Grapple.soften(p); p.causeFallDamage(13, 1, p.damageSources().fall()); hurt[i] = 20 - p.getHealth(); } }); check("a landing after a swing hurts half as much, not nothing", hurt[1] > 1 && hurt[1] < hurt[0] * .5, f(hurt[0]) + " and " + f(hurt[1]));
    }
}
