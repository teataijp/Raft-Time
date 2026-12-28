package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.combat.AmmoType;
import com.raftime.endlessocean.crew.*;
import com.raftime.endlessocean.entity.ShipProjectile;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * Checks of crews, boarding and ghost ships, enabled with -Dendlessocean.crewtest=true. With the Echo Warrior mod present its Echoes are
 * used; without it wolves stand in for them, which tests the crew work but nothing of the mod.
 */
public final class CrewTest {
    private CrewTest() {}
    private static int checks, failed, wait = 40; private static boolean built, real, threw;
    private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>(); private static MinecraftServer srv; private static ServerLevel l;
    private static final Map<Vessel, ServerPlayer> HELM = new LinkedHashMap<>(); private static Vec3 sea, p1; private static Vessel a, b, g; private static ServerPlayer alice, bob, carol; private static Mob swimmer;
    private static final List<Mob> crew = new ArrayList<>(), other = new ArrayList<>(); private static int n1, n2, shots, over; private static String whose = ""; private static int mine, loaded, before; private static String hull() { return "sinking " + a.sinking + ", there " + (a.sub(l) != null) + ", holes " + a.holes.size() + ", water " + f(a.water) + ", at " + a.at; } private static double d1, theirs; private static int early = -1; private static long first = -1; private static final Set<Integer> SEEN = new HashSet<>();

    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    /** Every shot while the ghost fights: who fired, from how far, how near it came to the other hull and how long it flew. */
    private static final Map<Integer, String[]> SHOTS = new LinkedHashMap<>();
    private static void trace(ShipProjectile x) {
        if (g == null || g.sub(l) == null || a.sub(l) == null) return; Vessel by = Fleet.at(l, x.from()), to = by == g ? a : g; var b = to.sub(l).boundingBox(); double near = Math.sqrt(new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).distanceToSqr(x.position()));
        String[] s = SHOTS.computeIfAbsent(x.getId(), k -> new String[]{(by == g ? "ghost" : by == a ? "ours" : "?") + " from " + f(a.at.distanceTo(g.at)), "1e9", ""}); if (near < Double.parseDouble(s[1])) s[1] = f(near); s[2] = "age " + x.tickCount + " at y " + f(x.getY()) + " v " + f(x.getDeltaMovement().length()) + (l.isPositionEntityTicking(x.blockPosition()) ? "" : " FROZEN");
    }
    private static String who(Vessel v) { return Crews.hands(v.id).stream().map(m -> EntityType.getKey(m.getType()).getPath() + " " + Crews.duty(m) + " hp " + f(m.getHealth()) + " age " + m.tickCount + (aboard(m, v) ? "" : " OFF " + m.position().subtract(v.at)) + (l.isPositionEntityTicking(m.blockPosition()) ? "" : " FROZEN")).toList().toString(); }
    /** What holds a ship back: the lookout, her sails, or the sea around her that is not loaded (x for ground that does not tick, bow up, 8 blocks a step). */
    private static String helm() {
        int open = 0; for (BlockPos p : g.sails) if (l.getBlockEntity(p) instanceof SailBlockEntity b && b.isOpen()) open++; StringBuilder m = new StringBuilder();
        for (int z = 7; z >= -3; z--) { for (int x = -2; x <= 2; x++) { double fx = Math.sin(g.yaw), fz = Math.cos(g.yaw); m.append(l.isPositionEntityTicking(BlockPos.containing(g.at.x + (fx * z - fz * x) * 8, 64, g.at.z + (fz * z + fx * x) * 8)) ? '.' : 'x'); } m.append('/'); }
        return "allowed " + f(g.edge) + " of her speed, " + open + " of " + g.sails.size() + " sails open, pull " + f(g.sailPower()) + ", rudder " + f(g.rudder) + ", ground " + m;
    }
    private static void note(String s) { System.out.println("[XTEST] note " + s); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r}); }
    private static void during(int ticks, Runnable r) { for (int i = 0; i < ticks; i++) step(0, "during", r); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!built) {
            built = true; srv = e.getServer(); l = srv.overworld(); srv.tickRateManager().setTickRate(100); if (Integer.getInteger("endlessocean.crewtest.sim") != null) srv.getPlayerList().setSimulationDistance(Integer.getInteger("endlessocean.crewtest.sim")); real = Echoes.present(); if (!real) Echoes.standIn = EntityType.WOLF;
            try { if (Boolean.getBoolean("endlessocean.crewtest.archer")) archer(); else if (Fleet.of(l).all().isEmpty()) { script(); } else reload(); } catch (Throwable t) { t.printStackTrace(); check("script", false, t.toString()); }
        }
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) if (p.connection != null) p.connection.resetPosition();
        HELM.forEach((v, p) -> { ServerSubLevel s = v.sub(l); if (s != null) { ShipSpots.put(p, s, new Vec3(v.core.getX() + 0.5, v.core.getY() + 1, v.core.getZ() + 0.5)); l.getChunkSource().move(p); } });
        if (a != null) for (Entity x : l.getEntitiesOfClass(ShipProjectile.class, new AABB(a.at, a.at).inflate(150))) { trace((ShipProjectile) x); if (SEEN.add(x.getId())) { shots++; Vessel by = Fleet.at(l, ((ShipProjectile) x).from()); whose += by == null ? "unknown " : by == g ? "ghost " : by == a ? "ours " : "other "; if (by == a) mine++; if (BLANK && by == g && g != null) x.discard(); if (g != null && Fleet.at(l, ((ShipProjectile) x).from()) == g && early < 0) early = Raiders.LAST_WARNING < 0 ? 0 : (int) (l.getGameTime() - first); } }
        if (Raiders.LAST_WARNING >= 0 && first < 0) first = Raiders.LAST_WARNING;
        if (archer != null) measure(); if (wait-- > 0) return;
        if (STEPS.isEmpty()) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); wait = Integer.MAX_VALUE; srv.halt(false); return; }
        Object[] s = STEPS.poll(); try { ((Runnable) s[2]).run(); } catch (Throwable t) { if (!s[1].equals("during") || !threw) check((String) s[1], false, "threw " + t); if (!threw) t.printStackTrace(); threw = s[1].equals("during"); }
        wait = STEPS.isEmpty() ? 1 : (int) STEPS.peek()[0];
    }

    // ---------------------------------------------------------------- building

    @SubscribeEvent public static void fell(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) { if (crew.contains(e.getEntity())) note("one of ours fell to " + e.getSource().type().msgId() + " from " + e.getSource().getDirectEntity() + " at tick " + l.getGameTime()); }
    @SubscribeEvent public static void gone(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e) { if (e.getEntity() instanceof Mob m && crew.contains(m) && m.isAlive()) note("one of ours left the world, " + m.getRemovalReason() + ", at " + (a == null ? m.position() : m.position().subtract(a.at)) + " tick " + l.getGameTime()); }
    private static BlockPos on(Vessel v, int x, int y, int z) { return v.core.offset(x, y, z); }
    private static void set(Vessel v, int x, int y, int z, BlockState s) { l.setBlock(on(v, x, y, z), s, 3); }
    /** 13 long, 7 wide, walls two high, a gun on a stand at each side, a chest, one mast. */
    private static Vessel hull(Vec3 at, ServerPlayer owner) {
        BlockPos c = BlockPos.containing(at.x, 180, at.z); List<BlockPos> all = new ArrayList<>();
        for (int z = -6; z <= 6; z++) for (int x = -3; x <= 3; x++) for (int y = 0; y <= 2; y++) if (y == 0 || Math.abs(z) == 6 || Math.abs(x) == 3) all.add(c.offset(x, y, z));
        for (int x : new int[]{-2, 2}) for (int y = 1; y <= 2; y++) all.add(c.offset(x, y, 2));
        for (BlockPos p : all) l.setBlock(p, p.equals(c) ? Reg.RAFT_CORE.get().defaultBlockState().setValue(RaftCoreBlock.FACING, Direction.SOUTH) : Blocks.OAK_PLANKS.defaultBlockState(), 2 | 16);
        Vessel v = Shipyard.assemble(l, all, c, Vessel.Kind.CREWED); v.owner = owner.getUUID(); v.ownerName = owner.getGameProfile().getName(); Shipyard.afloat(l, v, new Vec3(at.x, 63, at.z));
        for (int x : new int[]{-2, 2}) set(v, x, 3, 2, Reg.CANNON.get().defaultBlockState()); set(v, 0, 1, -5, Blocks.CHEST.defaultBlockState()); set(v, 0, 0, -7, Reg.RUDDER.get().defaultBlockState().setValue(RudderBlock.FACING, Direction.SOUTH));
        for (int i = 0; i < 5; i++) set(v, 0, 1 + i, 4, Reg.SAIL.get().defaultBlockState().setValue(SailBlock.FACING, Direction.SOUTH).setValue(SailBlock.PART, i)); HELM.put(v, owner); return v;
    }
    /** The chest of a test ship, put back when a ball has taken it. */
    private static ChestBlockEntity chest(Vessel v) { if (!(l.getBlockEntity(on(v, 0, 1, -5)) instanceof ChestBlockEntity)) set(v, 0, 1, -5, Blocks.CHEST.defaultBlockState()); return (ChestBlockEntity) l.getBlockEntity(on(v, 0, 1, -5)); }
    private static int has(Vessel v, Item i) { return Crew.count(l, v, s -> s.is(i)); }
    private static Item ball() { return Reg.AMMO.get(AmmoType.IRON_SHOT).get(); }
    /** Our own people instead of the mod's, by name. */
    private static final String[] OURS = System.getProperty("endlessocean.crewtest.ours") == null ? null : System.getProperty("endlessocean.crewtest.ours").split(","); private static int ours;
    private static Mob echo(Vessel v, UUID owner, int x, int z) {
        if (OURS != null) { Mob m = com.raftime.endlessocean.echo.Heroes.stray(l, OURS[ours++ % OURS.length], owner); Vec3 w = Crew.world(l, on(v, x, 1, z)); m.moveTo(w.x, w.y - 0.4, w.z); l.addFreshEntity(m); return m; }
        String[] kinds = {"roman_legionary_echo"}; Entity e = (real ? BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("echo_warrior", kinds[0])) : EntityType.WOLF).create(l); TamableAnimal t = (TamableAnimal) e; if (!real) t.setTame(true, true); t.setOwnerUUID(owner);
        Vec3 w = Crew.world(l, on(v, x, 1, z)); t.moveTo(w.x, w.y - 0.4, w.z); l.addFreshEntity(t); return t;
    }
    private static void remove(Vessel v) { HELM.remove(v); ServerSubLevel s = v.sub(l); Fleet.of(l).close(l, v); if (s != null) { for (BlockPos p : v.chests) Clearable.tryClear(l.getBlockEntity(p)); s.getPlot().destroyAllBlocks(); Shipyard.discard(l, s); } }
    private static boolean aboard(Mob m, Vessel v) { return m.isAlive() && Ships.under(m) == v.sub(l) && Ships.over(l, m.position()) == v.sub(l); }
    private static List<ServerPlayer> players() { return List.of(alice, bob); }
    private static void sails(Vessel v, boolean open) { for (BlockPos p : List.copyOf(v.sails)) if (l.getBlockEntity(p) instanceof SailBlockEntity s) s.setOpen(open); }
    private static void away(ServerPlayer p, double x) { HELM.values().remove(p); p.setNoGravity(true); p.teleportTo(l, sea.x + x, 90, a.at.z - 40, 0, 0); l.getChunkSource().move(p); }

    private static int tries; private static long since;
    /**
     * Makes the sea of the test before anything happens on it, as wide as ghosts come from and ships sail to. Without this a slow machine
     * tests how fast it makes the world. Afterwards only what lies around the players is alive, as in play.
     */
    private static void ready() {
        final int R = 15; step(20, "sea", () -> { since = System.nanoTime(); area(R, true); });
        for (int i = 0; i < 600; i++) step(20, "sea made", () -> { int n = 0, all = (2 * R + 1) * (2 * R + 1); for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) if (l.hasChunk(((int) sea.x >> 4) + x, ((int) sea.z >> 4) + z)) n++; if (n == all || STEPS.isEmpty() || !STEPS.peek()[1].equals("sea made")) { note(n + " of " + all + " chunks of sea ready after " + f((System.nanoTime() - since) / 1e9) + " s"); area(R, false); while (STEPS.peek()[1].equals("sea made")) STEPS.poll(); } });
    }
    private static void area(int R, boolean on) { for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) l.setChunkForced(((int) sea.x >> 4) + x, ((int) sea.z >> 4) + z, on); }
    /** Calls an enemy ship and waits up to a minute for it: the sea a hundred blocks away has to be loaded first, as it has in play. */
    private static void call(int size) { step(20, "call", () -> g = null); recall(size); }
    private static void recall(int size) {
        step(1, "tries", () -> tries = 0); for (int i = 0; i < 1200; i++) step(0, "hail", () -> { if (g == null && l.getGameTime() % 20 == 0) { tries++; g = Raiders.spawn(l, a, size == 0 ? EnemyYard.Type.FIGHTER : EnemyYard.Type.WARSHIP, size == 0 ? 1 : size == 1 ? 5 : 15); if (g != null && tries > 1) note("the enemy came at try " + tries); } if (g != null) while (!STEPS.isEmpty() && STEPS.peek()[1].equals("hail")) STEPS.poll(); });
        step(1, "called", () -> { if (g == null) { int n = 0, far = 0; for (int i = 0; i < 64; i++) { double k = i * Math.PI / 32; far++; if (l.hasChunk((int) (a.at.x + Math.sin(k) * 110) >> 4, (int) (a.at.z + Math.cos(k) * 110) >> 4)) n++; } note("no enemy came: " + n + " of " + far + " places at 110 blocks loaded, ship at " + a.at + ", damping " + f(Ocean.of(l).damping(l, a.at.x, a.at.z)) + ", others " + Fleet.of(l).all().stream().map(v -> v.kind + " " + f(v.at.distanceTo(a.at))).toList()); } });
    }

    // ---------------------------------------------------------------- the script

    // ---- the mod's archer looks whether anybody looks at her: a line from each player's eye to her head

    private static long tickFrom, slowest; private static int ticks, chunks; private static double longest; private static Mob archer; private static int road;
    @SubscribeEvent public static void before(ServerTickEvent.Pre e) { tickFrom = System.nanoTime(); }
    private static void measure() { slowest = Math.max(slowest, System.nanoTime() - tickFrom); ticks++; if (archer != null) for (ServerPlayer p : srv.getPlayerList().getPlayers()) for (Mob m : crew) longest = Math.max(longest, p.getEyePosition().distanceTo(m.position())); if (bob != null) road = Math.max(road, between()); }
    /** Chunks there are halfway to the friend, where nobody is: only a look all the way across brings any. */
    private static int between() { int n = 0; for (int x = 400; x <= 1100; x += 16) if (l.getChunkSource().getChunkNow(BlockPos.containing(sea.x + x, 0, 0).getX() >> 4, BlockPos.containing(0, 0, sea.z).getZ() >> 4) != null) n++; return n; }
    private static void fresh() { slowest = 0; ticks = 0; longest = 0; road = 0; chunks = l.getChunkSource().getLoadedChunksCount(); }
    /** Whether the time since fresh() was calm. Chunks: only what the world loads for the players themselves may come. */
    private static void calm(String n) { int more = l.getChunkSource().getLoadedChunksCount() - chunks; check(n, more < 60 && slowest < 1_000_000_000L, more + " chunks more, slowest of " + ticks + " ticks " + slowest / 1000000 + " ms, longest line " + f(longest) + ", captain at " + alice.position() + " eye " + alice.getEyePosition() + ", crew at " + crew.stream().map(m -> m.position() + (m.isAlive() ? "" : " dead")).toList()); }
    private static void archer() {
        step(0, "world", () -> {
            Atlas t = Isles.of(l); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); CrewConfig.ENEMY_MINUTES.set(10000);
            search: for (int r = 2200; r < 9000; r += 100) for (int k = 0; k < 24; k++) { int x = (int) (Math.cos(k * .2618) * r), z = (int) (Math.sin(k * .2618) * r); if (Ocean.chart(l, x, z, 700).length > 0) continue; boolean deep = true; for (int q = -240; q <= 240 && deep; q += 24) for (int w = -240; w <= 240 && deep; w += 24) deep = t.ground(x + w, z + q) < 50; if (deep) { sea = new Vec3(x, 63, z); break search; } }
            PackReport.ready(l, sea); check("open water found", sea != null, sea + " Echo Warrior present: " + real);
            alice = ShipTest.mock(srv, "Alice"); alice.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); alice.setNoGravity(true); alice.teleportTo(l, sea.x, 90, sea.z, 0, 0); l.getChunkSource().move(alice);
        });
        ready(); step(100, "launch", () -> { a = hull(sea, alice); set(a, 1, 1, -3, Blocks.WHITE_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD).setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)); set(a, 1, 1, -4, Blocks.WHITE_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)); });
        String[] kinds = {"egyptian_archer", "aztec_warrior", "roman_legionary", "guandao_warrior"};
        step(200, "summoners", () -> { srv.tickRateManager().setTickRate(20); for (int i = 0; i < 4; i++) { alice.getInventory().setItem(i, WheelTest.summoner(kinds[i] + "_relic")); ShipMenu.open(alice, a); alice.containerMenu.clicked(40 + i, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, alice); alice.containerMenu.broadcastChanges(); alice.closeContainer(); check(kinds[i] + ": a berth takes the summoner", alice.getInventory().getItem(i).isEmpty(), alice.getInventory().getItem(i) + ""); } });
        step(300, "aboard", () -> { for (Entity e : l.getAllEntities()) if (e instanceof Mob x && Echoes.real(x) && x.isAlive()) crew.add(x); archer = crew.isEmpty() ? null : crew.get(0); check("four of the mod's people are aboard", crew.size() == 4 && crew.stream().allMatch(m -> aboard(m, a)), crew + ""); });
        step(60, "settled", CrewTest::fresh); step(60, "nothing", () -> calm("the archer aboard, nobody looks anywhere"));
        for (float[] q : new float[][]{{0, 60}, {90, 45}, {180, 30}, {270, 75}, {180, 5}, {0, 89}}) {
            step(1, "look", () -> { fresh(); alice.setYRot(q[0]); alice.setYHeadRot(q[0]); alice.setXRot(q[1]); }); step(80, "looked", () -> { HitResult h = alice.pick(6, 1, false); calm("the captain looks " + (int) q[0] + " " + (int) q[1] + " at " + h.getType() + " " + h.getLocation() + (h instanceof net.minecraft.world.phys.BlockHitResult b ? " " + l.getBlockState(b.getBlockPos()) : "")); });
        }
        step(1, "use", () -> { fresh(); BlockPos c = on(a, 0, 0, 2); alice.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK)); alice.gameMode.useItemOn(alice, l, alice.getMainHandItem(), InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(c), Direction.UP, c, false)); }); step(40, "used", () -> calm("the captain uses a deck block"));
        step(1, "night", () -> { l.setDayTime(18000); HELM.clear(); Vec3 w = Crew.world(l, on(a, 0, 1, -3)); alice.teleportTo(l, w.x, w.y, w.z, 0, 0); }); step(10, "bed", () -> { fresh(); var r = alice.startSleepInBed(on(a, 1, 1, -3)); note("to bed: " + r + ", sleeping " + alice.isSleeping()); }); step(60, "slept", () -> { calm("the captain sleeps aboard"); if (alice.isSleeping()) alice.stopSleepInBed(true, true); HELM.put(a, alice); l.setDayTime(6000); });
        step(40, "friend", () -> { bob = ShipTest.mock(srv, "Bob"); bob.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); bob.setNoGravity(true); bob.teleportTo(l, sea.x + 1500, 120, sea.z, 0, 0); l.getChunkSource().move(bob); note("a friend 1500 blocks away"); });
        step(400, "friend there", CrewTest::fresh); for (int i = 0; i < 60; i++) step(60, "friend settles", () -> { int more = l.getChunkSource().getLoadedChunksCount() - chunks; fresh(); if (more == 0) while (!STEPS.isEmpty() && STEPS.peek()[1].equals("friend settles")) STEPS.poll(); }); step(100, "friend stays", () -> { int more = l.getChunkSource().getLoadedChunksCount() - chunks; check("a friend sails 1500 blocks away", longest > 1000 && road == 0 && slowest < 1_000_000_000L, road + " chunks on the way to the friend, " + more + " more in all, slowest of " + ticks + " ticks " + slowest / 1000000 + " ms, longest line " + f(longest)); });
    }

    /** -Dendlessocean.crewtest.blank=true: her balls vanish as they leave the gun, and "and shots hit home" has to fail. */
    private static final boolean BLANK = Boolean.getBoolean("endlessocean.crewtest.blank");
    /** -Dendlessocean.crewtest.fights=N: the first fight of the script N times, each with a new ship and crew. In every other one our guns stay empty, so that her aim shows without her being shot to pieces first. */
    private static final int FIGHTS = Integer.getInteger("endlessocean.crewtest.fights", 0); private static final List<double[]> TALLY = new ArrayList<>(); private static int hits, dry;
    private static void fights() {
        for (int k = 0; k < FIGHTS; k++) { boolean silent = k % 2 == 1; int no = k;
            step(1, "clear", () -> { HELM.values().remove(alice); for (Mob m : crew) m.discard(); crew.clear(); if (a != null) remove(a); a = null; alice.teleportTo(l, sea.x - 40, 90, sea.z + 60, 0, 0); l.getChunkSource().move(alice); });
            for (int i = 0; i < 20; i++) step(20, "a place for her", () -> { if (a == null && l.isPositionEntityTicking(BlockPos.containing(sea.add(-40, 0, 60)))) a = hull(sea.add(-40, 0, 60), alice); });
            step(60, "crew", () -> { for (int i = 0; i < 3; i++) crew.add(echo(a, alice.getUUID(), i % 2 == 0 ? 1 : -1, -3 + i)); }); step(20, "signed on", () -> { for (Mob m : crew) Crews.sign(alice, m); chest(a).clearContent(); if (!silent) { chest(a).setItem(0, new ItemStack(Items.OAK_PLANKS, 12)); chest(a).setItem(1, new ItemStack(ball(), 16)); } });
            call(1); step(1, "met", () -> { shots = mine = 0; SHOTS.clear(); SEEN.clear(); Raiders.LAST_WARNING = first = -1; early = -1; hits = 0; if (g != null) { n1 = Ships.profile(a.sub(l)).blocks; over = Ships.profile(g.sub(l)).blocks; } });
            during(1600, () -> { if (g != null && a.sub(l) != null) hits = Math.max(hits, a.damage.size() + n1 - Ships.profile(a.sub(l)).blocks); });
            step(1, "fought", () -> { if (g == null) { note("FIGHT " + no + ": nobody came"); return; } double[] near = SHOTS.values().stream().filter(q -> q[0].startsWith("ghost")).mapToDouble(q -> Double.parseDouble(q[1])).sorted().toArray(); for (double d : near) TALLY.add(new double[]{silent ? 1 : 0, no, d});
                if (hits == 0) dry++; int lost = g.sub(l) == null ? over : over - Ships.profile(g.sub(l)).blocks; note("FIGHT " + no + (silent ? " silent" : " answered") + ": her shots " + near.length + ", in our box " + Arrays.stream(near).filter(d -> d < .01).count() + ", within a block " + Arrays.stream(near).filter(d -> d < 1).count() + ", blocks of ours worn or broken " + hits + ", hers lost " + lost + ", hands left " + Crews.hands(g.id).size() + ", first ball " + early + ", misses " + Arrays.toString(near)); if (Fleet.of(l).get(g.id) != null) remove(g); g = null; });
        }
        step(20, "tally", () -> { check("she hurts our ship in every fight", dry == 0, dry + " of " + FIGHTS + " without a scratch"); for (int w = 0; w < 2; w++) { int W = w; double[] d = TALLY.stream().filter(t -> t[0] == W).mapToDouble(t -> t[2]).sorted().toArray(); if (d.length == 0) continue; long n = TALLY.stream().filter(t -> t[0] == W).mapToDouble(t -> t[1]).distinct().count(), dry = TALLY.stream().filter(t -> t[0] == W).mapToDouble(t -> t[1]).distinct().filter(q -> TALLY.stream().noneMatch(t -> t[1] == q && t[2] < .01)).count();
            note("AIM " + (w == 1 ? "silent" : "answered") + ": " + n + " fights, " + d.length + " shots, " + Arrays.stream(d).filter(q -> q < .01).count() + " in our box, half within " + f(d[d.length / 2]) + ", nine in ten within " + f(d[d.length * 9 / 10]) + ", " + dry + " fights without one"); } });
    }

    /** Writes the PvP style into the settings of Echo Warrior. */
    private static void style(double k) throws ReflectiveOperationException { var m = Class.forName("com.yuriscat.echowarrior.config.TunerConfig").getDeclaredMethod("save", Map.class); m.setAccessible(true); m.invoke(null, Map.of("pvpStyle", k)); }

    private static void script() {
        step(0, "world", () -> {
            Atlas t = Isles.of(l); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); CrewConfig.ENEMY_WARNING.set(6); CrewConfig.ENEMY_SINK.set(3); CrewConfig.ENEMY_MINUTES.set(10000);
            search: for (int r = 2200; r < 9000; r += 100) for (int k = 0; k < 24; k++) { int x = (int) (Math.cos(k * .2618) * r), z = (int) (Math.sin(k * .2618) * r); if (Ocean.chart(l, x, z, 700).length > 0) continue; boolean deep = true; for (int q = -240; q <= 240 && deep; q += 24) for (int w = -240; w <= 240 && deep; w += 24) deep = t.ground(x + w, z + q) < 50; if (deep) { sea = new Vec3(x, 63, z); break search; } }
            if (real) try { style(1); } catch (ReflectiveOperationException e) { check("style set", false, e + ""); } // its own default: the settings outlive the world, and an earlier run on this machine left its style there
            PackReport.ready(l, sea); check("open water found", sea != null, sea + " Echo Warrior present: " + real);
            alice = ShipTest.mock(srv, "Alice"); bob = ShipTest.mock(srv, "Bob"); carol = ShipTest.mock(srv, "Carol"); for (ServerPlayer p : List.of(alice, bob, carol)) { p.setNoGravity(true); p.teleportTo(l, sea.x, 90, sea.z, 0, 0); l.getChunkSource().move(p); }
        });
        ready();
        step(100, "launch", () -> { a = hull(sea, alice); });

        // ---- signing on
        step(60, "sign", () -> {
            check("a hull of " + Ships.profile(a.sub(l)).blocks + " blocks has room for four to seven", Crews.berths(l, a) >= 4 && Crews.berths(l, a) <= 7, Crews.berths(l, a) + ""); int most = CrewConfig.BERTHS_MAX.get(); CrewConfig.BERTHS_MAX.set(3); CrewConfig.BERTHS_MIN.set(3);
            for (int i = 0; i < 4; i++) crew.add(echo(a, alice.getUUID(), i % 2 == 0 ? 1 : -1, -3 + i)); other.add(echo(a, bob.getUUID(), 0, 0)); n1 = most;
        });
        step(20, "signed", () -> {
            alice.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); var r = net.neoforged.neoforge.common.CommonHooks.onInteractEntity(alice, crew.get(0), InteractionHand.MAIN_HAND); check("a click with an empty hand signs an Echo on", r == InteractionResult.SUCCESS && Crews.hands(a.id).size() == 1, r + " " + crew.get(0).position());
            alice.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK)); check("a click with something in hand is left alone", net.neoforged.neoforge.common.CommonHooks.onInteractEntity(alice, crew.get(1), InteractionHand.MAIN_HAND) == null, ""); alice.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            check("somebody else's Echo is refused", !Crews.sign(alice, other.get(0)) && !Crews.sign(bob, crew.get(1)), ""); Crews.sign(alice, crew.get(1)); Crews.sign(alice, crew.get(2)); Crews.sign(alice, crew.get(3)); check("the berths are the limit", Crews.hands(a.id).size() == 3, Crews.hands(a.id).size() + " of 3");
            CrewConfig.BERTHS_MIN.set(2); CrewConfig.BERTHS_MAX.set(12); other.remove(0).discard(); crew.remove(3).discard();
        });

        if (FIGHTS > 0) { fights(); return; }

        // ---- repairs
        step(5, "damage", () -> { ShipDurability.damage(l, on(a, 1, 0, -2), 30, ShipDurability.Cause.PLAYER); l.destroyBlock(on(a, -1, 0, -2), false); });
        step(300, "nothing", () -> { check("without materials nothing is mended", a.worn(on(a, 1, 0, -2)) > 29 && a.holes.size() == 1, a.worn(on(a, 1, 0, -2)) + " worn, " + a.holes.size() + " holes"); chest(a).setItem(0, new ItemStack(Items.OAK_PLANKS, 12)); Mob z = EntityType.DROWNED.create(l); z.setNoAi(true); z.setNoGravity(true); Vec3 w = Crew.world(l, on(a, 0, -1, 0)); z.moveTo(w.x, w.y - 1.2, w.z); l.addFreshEntity(z); swimmer = z; });
        during(400, () -> { Vec3 w = Crew.world(l, on(a, 0, -1, 0)); swimmer.setPos(w.x, w.y - 1.2, w.z); });
        step(1, "mended", () -> { note("a drowned swam under the keel meanwhile, jobs " + crew.stream().map(Crews::duty).toList()); swimmer.discard(); check("with planks in the chest the hole is closed and the worn block mended", a.holes.isEmpty() && a.worn(on(a, 1, 0, -2)) == 0, a.holes.size() + " holes, " + a.worn(on(a, 1, 0, -2)) + " worn; hole block " + l.getBlockState(on(a, -1, 0, -2)) + ", holes at " + Crew.holes(a).stream().map(p -> p.subtract(a.core).toShortString()).toList() + ", hands at " + crew.stream().map(m -> Ships.toLocal(a.sub(l).logicalPose(), m.position()).subtract(Vec3.atLowerCornerOf(a.core)) + " " + Crews.duty(m)).toList()); check("and the planks are used up for it", has(a, Items.OAK_PLANKS) < 12 && has(a, Items.OAK_PLANKS) >= 8, has(a, Items.OAK_PLANKS) + " of 12 left"); });

        step(1, "flood", () -> { chest(a).setItem(0, new ItemStack(Items.OAK_PLANKS, 12)); l.destroyBlock(on(a, 1, 0, 1), false); a.water = a.hold() * 0.5; n2 = 0; });
        during(300, () -> { if (!l.getBlockState(on(a, 1, 0, 1)).blocksMotion()) n2++; });
        step(1, "closed", () -> d1 = a.water);
        step(60, "bailed", () -> { check("a hole is closed with water standing in the hold, and the water falls", a.holes.isEmpty() && !a.sinking && a.water < d1 - 1, a.holes.size() + " holes, water " + f(a.water) + " of " + f(a.hold()) + ", planks " + has(a, Items.OAK_PLANKS)); a.water = 0; });

        // ---- footing
        step(1, "sail", () -> { sails(a, true); over = 0; ShipControl.operate(alice, on(a, 0, 1, 3)); });
        during(600, () -> { a.rudder = 0.8; for (Mob m : crew) if (!aboard(m, a)) over++; });
        step(1, "sailed", () -> { check("the crew keeps its feet on a ship that sails and turns", over < 40 && crew.stream().allMatch(m -> aboard(m, a)), over + " of 1800 ticks off deck, speed " + f(a.speed())); Mob m = crew.get(0); m.setPos(a.at.x + 14, 62, a.at.z); });
        step(60, "back", () -> { check("whoever is swept away comes back aboard", aboard(crew.get(0), a), crew.get(0).position() + " ship " + a.at); sails(a, false); });

        // ---- rules for the coming of ghosts
        step(100, "rules", () -> {
            check("enemies may come at sea", Raiders.hunts(l, a), "damping " + f(Ocean.of(l).damping(l, a.at.x, a.at.z)));
            int from = CrewConfig.SAFE.get(); CrewConfig.SAFE.set(50000); check("none near the start island", !Raiders.hunts(l, a) && Raiders.spawn(l, a, EnemyYard.Type.FIGHTER, 1) == null, ""); CrewConfig.SAFE.set(from);
        });

        // ---- an enemy ship: approach, warning, broadside, answer
        call(1); step(1, "ghost", () -> { chest(a).setItem(1, new ItemStack(ball(), 16)); shots = 0; Raiders.LAST_WARNING = first = -1; early = -1; check("an enemy ship appears on the horizon", g != null && g.kind == Vessel.Kind.GHOST && g.at.distanceTo(a.at) > 55, g == null ? "" : g.name + " at " + f(g.at.distanceTo(a.at))); n2 = 0; });
        step(100, "crewed", () -> {
            check("with a crew of hostile sailors", Crews.hands(g.id).size() == 5, Crews.hands(g.id).stream().map(m -> EntityType.getKey(m.getType()).getPath()).toList() + ""); check("holding its fire at first", Raiders.LAST_WARNING < 0 && shots == 0, ""); check("afloat and level", !g.sinking && Math.toDegrees(g.motion.tilt) < 12 && g.hold() > 60, "tilt " + f(Math.toDegrees(g.motion.tilt)) + " hold " + f(g.hold()) + " water " + f(g.water) + " blocks " + Ships.profile(g.sub(l)).blocks + " lost " + f(g.lost) + ", core " + g.core + ", holes " + Crew.holes(g).stream().map(q -> q.subtract(g.core).toShortString() + " " + l.getBlockState(q)).toList());
            Set<String> t = new TreeSet<>(); for (BlockPos p : g.chests) if (l.getBlockEntity(p) instanceof RandomizableContainer c && c.getLootTable() != null) t.add(c.getLootTable().location().getPath()); check("its loot lies in ordinary chests with loot tables", t.size() >= 2 && t.stream().allMatch(x -> x.startsWith("chests/enemy_")), t + " in " + g.chests.size() + " chests"); boolean legend = false; for (int i = 0; i < 400; i++) for (String k : t) { SimpleContainer box = new SimpleContainer(27); srv.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("endlessocean", k))).fill(box, new net.minecraft.world.level.storage.loot.LootParams.Builder(l).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, g.at).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST), i); for (int q = 0; q < 27; q++) legend |= box.getItem(q).is(Reg.TIDAL_HEART.get()) || box.getItem(q).getHoverName().getContents().toString().contains("legend"); } check("and never holds a legendary find", !legend, "400 rolls each"); d1 = g.at.distanceTo(a.at); n1 = Ships.profile(a.sub(l)).blocks; over = Ships.profile(g.sub(l)).blocks; Crews.cost = 0; p1 = new Vec3(0, l.getGameTime(), 0); });
        step(1, "sound", () -> { a.damage.clear(); hits = 0; }); during(1500, () -> { if (a.sub(l) != null) hits = Math.max(hits, a.damage.size() + n1 - Ships.profile(a.sub(l)).blocks); if (l.getGameTime() % 150 == 0) note("fight: apart " + f(g.at.distanceTo(a.at)) + ", ghost " + helm() + " speed " + f(g.speed()) + " yaw " + f(Math.toDegrees(g.yaw)) + ", fuse " + Raiders.LAST_WARNING + " now " + l.getGameTime() + "; hers " + who(g) + "; ours " + who(a)); if (g.at.distanceTo(a.at) < d1) d1 = g.at.distanceTo(a.at); });
        step(1, "fought", () -> {
            SHOTS.forEach((i, s) -> note("shot " + String.join(", ", s)));
            check("it closes in without ramming", d1 < 60, "nearest " + f(d1)); check("its guns give warning before they fire", early >= 38, "first ball " + early + " ticks after the first fuse, " + shots + " shots by both"); check("the crew answers with rounds from the chest", has(a, ball()) < 16, has(a, ball()) + " of 16 left; jobs " + crew.stream().map(Crews::duty).toList()); check("and shots hit home", g.sub(l) != null && Ships.profile(g.sub(l)).blocks < over && hits > 0 /* at any moment of the fight: our crew mends what she hits, and a ball flies three blocks a tick, so one that struck may never be seen inside our hull */, "at worst " + hits + " blocks of ours worn or broken; ghost lost " + (g.sub(l) == null ? "all" : over - Ships.profile(g.sub(l)).blocks) + " blocks, " + g.holes.size() + " holes, water " + f(g.water) + "; ours " + (n1 - Ships.profile(a.sub(l)).blocks) + ", " + a.holes.size() + " holes, water " + f(a.water) + ", planks " + has(a, Items.OAK_PLANKS));
            note("tick " + f(srv.getAverageTickTimeNanos() / 1e6) + " ms with both crews at work, of which the crews and ghosts themselves " + f(Crews.cost / 1e6 / Math.max(1, l.getGameTime() - p1.y)));
        });

        // ---- nobody of the owner's team aboard
        step(1, "leave", () -> { away(alice, a.at.x - sea.x + 40); a.damage.clear(); chest(a).clearContent(); });
        step(260, "alone", () -> { check("an enemy ship may not harm a ship whose people are away", !Rules.mayHit(l, g, a) && Rules.mayHit(l, a, g), ""); a.damage.clear(); n1 = Ships.profile(a.sub(l)).blocks; shots = mine = 0; whose = ""; loaded = (int) Crew.weapons(l, a).stream().filter(w -> w.loaded()).count(); before = a.holes.size(); note("left alone " + hull()); });
        // our own crew may still fire at an enemy in reach what was in the barrels when the chest was emptied; nobody else may fire at all
        step(500, "spared", () -> {
            // she may still go down of a hole from the fight; of a new one she may not
            if (a.sinking || a.sub(l) == null) { note("our ship went down by herself: " + hull()); check("and leaves it in peace", before > 0 && shots == mine && mine <= loaded, before + " holes from the fight, " + shots + " shots " + whose + "with " + loaded + " of our guns loaded before, " + hull()); return; }
            check("and leaves it in peace", a.damage.isEmpty() && Ships.profile(a.sub(l)).blocks == n1 && shots == mine && mine <= loaded, a.damage.size() + " damaged, " + shots + " shots " + whose + "with " + loaded + " of our guns loaded before"); });

        // ---- beaten
        // the old one has broken off, as it should with nobody to fight; the next steps need one that means it
        step(1, "back aboard", () -> { HELM.put(a, alice); if (Fleet.of(l).get(g.id) != null) { check("it has broken off", Raiders.leaving(g.id), ""); remove(g); } g = null; });
        // the first fight may have sunk us; what follows is about people, so it begins on a sound ship
        step(1, "a sound ship", () -> { if (!a.sinking && a.holes.isEmpty() && !Boolean.getBoolean("endlessocean.crewtest.sunk") /* as if the first fight had cost us our ship */) return; note("our ship was going down after the first fight, another one takes her place"); HELM.values().remove(alice); for (Mob m : crew) m.discard(); crew.clear(); remove(a); a = null; alice.teleportTo(l, sea.x - 40, 90, sea.z + 60, 0, 0); l.getChunkSource().move(alice); });
        // the fight may have drifted far from where it began: she is built once the sea there is awake again
        for (int i = 0; i < 20; i++) step(20, "a place for her", () -> { if (a == null && l.isPositionEntityTicking(BlockPos.containing(sea.add(-40, 0, 60)))) a = hull(sea.add(-40, 0, 60), alice); }); step(120, "she lies well", () -> check("there is a ship for what follows", a != null, "sea awake " + l.isPositionEntityTicking(BlockPos.containing(sea.add(-40, 0, 60)))));
        step(20, "recruits", () -> { crew.removeIf(m -> !m.isAlive()); n1 = crew.size(); for (int i = n1; i < 3; i++) crew.add(echo(a, alice.getUUID(), i % 2 == 0 ? 1 : -1, -3 + i)); });
        step(30, "new one", () -> { if (n1 < 3) note((3 - n1) + " fell in the first fight; others take their places"); });
        during(80, () -> { for (Mob m : crew) if (m.isAlive() && Fleet.under(m) == a && !Crews.hands(a.id).contains(m)) Crews.sign(alice, m); });
        step(1, "signed on", () -> note("hands " + Crews.hands(a.id).size() + ", people " + crew.stream().map(m -> (m.isAlive() ? "" : "dead ") + (Fleet.under(m) == a ? "aboard" : "at " + m.position()) + " " + Crews.duty(m)).toList() + ", ship at " + a.at + (a.sinking ? " sinking" : "") + ", water " + f(a.water) + ", berths " + Crews.berths(l, a)));
        recall(1); step(1, "again", () -> check("another enemy ship comes", g != null, ""));
        step(100, "alongside", () -> { chest(a).clearContent(); for (Mob m : crew) m.setHealth(m.getMaxHealth()); int fit = (int) crew.stream().filter(Mob::isAlive).count(); if (fit < 3) note("the guns cost us " + (3 - fit)); check("our crew is at its place", fit > 0 && Crews.hands(a.id).size() == fit && Crews.hands(g.id).size() == 5, Crews.hands(a.id).size() + " and " + Crews.hands(g.id).size()); Shipyard.afloat(l, g, a.at.add(11, 0, 0)); Crews.point(alice, g.id); over = n2 = 0; theirs = 9; d1 = life(crew); });
        during(300, () -> { int n = 0, k = 0; for (Mob m : crew) if (g.id.equals(Crews.place(m))) n++; for (Mob m : Crews.hands(g.id)) if (a.id.equals(Crews.place(m))) k++; over = Math.max(over, n); n2 = Math.max(n2, k); for (Mob m : Crews.hands(g.id)) theirs = Math.min(theirs, m.getHealth() / m.getMaxHealth()); });
        step(1, "melee", () -> { check("our crew boards an enemy ship that lies alongside", over > 0, over + " over at once"); check("enemies come over the rail too", n2 > 0, n2 + " over at once"); check("both sides wound each other", life(crew) < d1 && theirs < 1, "ours " + f(d1) + " to " + f(life(crew)) + ", theirs left " + f(life(Crews.hands(g.id))) + " of " + Crews.hands(g.id).size() + " hands, worst wound left " + f(theirs)); });
        // their captain follows the crew across
        step(1, "storm", () -> { HELM.remove(a); HELM.put(g, alice); });
        step(60, "stormed", () -> { check("an enemy ship does not run from people who come aboard", !Raiders.leaving(g.id) && g.crew.contains(alice), "aboard " + g.crew.size()); check("and our Echoes still fight in their captain's name", Rules.captain(l, a) == alice, ""); check("while our own ship, now empty, is spared", !Rules.mayHit(l, g, a), ""); HELM.remove(g); HELM.put(a, alice); });
        step(10, "slain", () -> p1 = g.at);
        // in somebody's name, or an Echo without an owner shrugs it off, and of a kind that a samurai does not dodge, which he does up to four times in five
        during(80, () -> { for (Mob m : Crews.hands(g.id)) if (l.getGameTime() % 11 == 0) { boolean by = m.hurt(new net.minecraft.world.damagesource.DamageSource(l.damageSources().genericKill().typeHolder(), alice), 1e6f); if (m.isAlive()) note("blow " + by + " leaves " + who(g) + " invulnerable for " + m.invulnerableTime); } });
        step(200, "beaten", () -> { check("a ship without her crew goes down", g.sinking || Fleet.of(l).get(g.id) == null, "sinking " + g.sinking + ", hands " + Crews.hands(g.id).stream().map(m -> m + " " + m.getHealth()).toList()); alice.teleportTo(l, g.at.x, 80, g.at.z, 0, 0); HELM.values().remove(alice); });
        during(3000, () -> { if (Fleet.of(l).get(g.id) != null) alice.setPos(g.at.x, 80, g.at.z); });
        step(1, "wreck", () -> { BlockPos w = Shipyard.WRECKS.get(g.id); /* the latest wreck may be another ship's */ int planks = 0, loot = 0; if (w != null) for (BlockPos p : BlockPos.betweenClosed(w.offset(-26, -12, -26), w.offset(26, 16, 26))) { if (l.getBlockState(p).is(net.minecraft.tags.BlockTags.PLANKS)) planks++; if (l.getBlockEntity(p) instanceof RandomizableContainer c && c.getLootTable() != null) loot++; } check("the wreck lies on the seabed with its chests", Fleet.of(l).get(g.id) == null && planks > 60 && loot >= 2, planks + " planks, " + loot + " chests at " + w + ", our own ship " + (Fleet.of(l).get(a.id) == null ? "went down too, at " + Shipyard.WRECKS.get(a.id) : "is afloat")); });

        // ---- gone without a trace
        step(1, "return", () -> HELM.put(a, alice));
        call(2); step(1, "third", () -> { check("the largest kind sails too", g != null, ""); });
        step(140, "watch", () -> { if (g == null) return; check("she floats with nine hands", !g.sinking && Crews.hands(g.id).size() == 9, Crews.hands(g.id).size() + " hands, tilt " + f(Math.toDegrees(g.motion.tilt)) + ", " + Ships.profile(g.sub(l)).blocks + " blocks, water " + f(g.water)); p1 = g.at; n1 = Crews.hands(g.id).get(0).getId(); HELM.clear(); for (ServerPlayer p : List.of(alice, bob, carol)) { p.setPos(g.at.x + 260, 90, g.at.z); l.getChunkSource().move(p); } });
        step(500, "gone", () -> { if (g == null) return; check("an enemy ship nobody is near is gone without a trace", Fleet.of(l).get(g.id) == null && g.sub(l) == null && l.getEntity(n1) == null && l.getEntitiesOfClass(ItemEntity.class, new AABB(p1, p1).inflate(60)).isEmpty(), ""); });

        // ---- two players' ships
        step(1, "gather", () -> { HELM.clear(); alice.setPos(sea.x, 90, sea.z); bob.setPos(sea.x + 14, 90, sea.z); carol.setPos(sea.x, 90, sea.z); for (ServerPlayer p : List.of(alice, bob, carol)) l.getChunkSource().move(p); });
        step(200, "clear away", () -> { remove(a); for (Mob m : crew) m.discard(); crew.clear(); other.clear(); });
        // not in the same tick: the game still remembers the chunks of the plot that was just given up
        step(5, "second", () -> { a = hull(sea, alice); b = hull(sea.add(11, 0, 0), bob); });
        step(60, "crews", () -> { for (int i = 0; i < 4; i++) { Mob m = echo(a, alice.getUUID(), i % 2 == 0 ? 1 : -1, -3 + i); m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(60); m.setHealth(60); crew.add(m); } for (int i = 0; i < 2; i++) other.add(echo(b, bob.getUUID(), 1, -2 + i)); });
        step(20, "enrol", () -> {
            for (Mob m : crew) Crews.sign(alice, m); for (Mob m : other) Crews.sign(bob, m); check("both ships have a crew", Crews.hands(a.id).size() == 4 && Crews.hands(b.id).size() == 2, "gap " + f(Crew.gap(l, a, b)));
            srv.setPvpAllowed(false); Crews.point(alice, b.id); check("without PvP on the server no player's ship is marked or harmed", !Rules.mayHit(l, a, b), ""); srv.setPvpAllowed(true); check("with it they may harm each other", Rules.mayHit(l, a, b) && Rules.mayHit(l, b, a), "");
            if (real) note("PvP style of Echo Warrior: " + Echoes.pvpStyle()); else Echoes.testStyle = Echoes.PEACE; if (!real) Crews.point(alice, b.id);
        });
        step(80, "peace", () -> { if (real) { check("the mod's own style is read", Echoes.pvpStyle() == Echoes.BRIEF, Echoes.pvpStyle() + ""); Crews.point(alice, b.id); } check(real ? "in the style 'brief retaliation' nobody boards a ship that did no harm" : "in the style 'cooperation' nobody boards", crew.stream().allMatch(m -> a.id.equals(Crews.place(m))), ""); Crews.point(alice, b.id); if (!real) Echoes.testStyle = Echoes.CONFLICT; else try { style(2); check("the style can be changed while the server runs", Echoes.pvpStyle() == Echoes.CONFLICT, ""); } catch (ReflectiveOperationException e) { check("style set", false, e + ""); } });
        step(1, "mark", () -> { Crews.point(alice, b.id); over = 0; });
        during(600, () -> { int n = 0; for (Mob m : crew) if (b.id.equals(Crews.place(m)) && aboard(m, b)) n++; over = Math.max(over, n); });
        step(1, "fight", () -> { check("the party jumps across", over >= 2, over + " aboard her at once, gap " + f(Crew.gap(l, a, b))); check("and fights her crew", other.stream().anyMatch(m -> !m.isAlive() || m.getHealth() < m.getMaxHealth()), other.stream().map(m -> m.isAlive() ? f(m.getHealth()) : "fell").toList() + ""); Crews.point(alice, b.id); });
        step(120, "recalled", () -> { check("a second mark calls everybody home", crew.stream().filter(Mob::isAlive).allMatch(m -> aboard(m, a)), crew.stream().map(m -> m.isAlive() ? Crews.duty(m) + (aboard(m, a) ? "" : " missing at " + m.position().subtract(a.at) + " placed on " + (a.id.equals(Crews.place(m)) ? "ours" : "theirs")) : "fell").toList() + ""); other.removeIf(m -> { m.discard(); return true; }); Crews.point(alice, b.id); });
        step(140, "again", () -> { check("they go for the owner too", crew.stream().anyMatch(m -> b.id.equals(Crews.place(m))), ""); HELM.remove(b); away(bob, 60); });
        step(260, "clear", () -> { check("when nobody is left to fight they come back by themselves", crew.stream().filter(Mob::isAlive).allMatch(m -> aboard(m, a)), ""); HELM.put(b, bob); });
        step(60, "third time", () -> { Crews.point(alice, b.id); Crews.point(alice, b.id); });
        step(140, "apart", () -> { n1 = (int) crew.stream().filter(m -> b.id.equals(Crews.place(m))).count(); Shipyard.afloat(l, b, a.at.add(45, 0, 0)); });
        step(120, "separated", () -> { check("when the ships part the party returns", n1 > 0 && crew.stream().filter(Mob::isAlive).allMatch(m -> aboard(m, a)), n1 + " were over, now " + crew.stream().map(m -> m.isAlive() ? Crews.duty(m) + (aboard(m, a) ? "" : " missing at " + m.position().subtract(a.at) + " placed on " + (a.id.equals(Crews.place(m)) ? "ours" : "theirs")) : "fell").toList() + ", gap " + f(Crew.gap(l, a, b))); Crews.point(alice, b.id); });

        // ---- teams, and shots
        step(20, "shots", () -> {
            HELM.remove(b); away(bob, 60); chest(a).setItem(1, new ItemStack(ball(), 8)); var t = srv.getScoreboard().addPlayerTeam("crew_test"); srv.getScoreboard().addPlayerToTeam("Alice", t); srv.getScoreboard().addPlayerToTeam("Bob", t);
            if (!net.neoforged.fml.ModList.get().isLoaded("ftbteams")) check("players of one vanilla team sail together", Teams.allied(alice.getUUID(), bob.getUUID()) && !Rules.mayHit(l, a, b), ""); b.damage.clear(); n1 = Ships.profile(b.sub(l)).blocks; fire();
        });
        step(60, "friendly", () -> { if (!net.neoforged.fml.ModList.get().isLoaded("ftbteams")) check("a shot at a friend does no harm", b.damage.isEmpty() && Ships.profile(b.sub(l)).blocks == n1, b.damage.size() + " damaged"); srv.getScoreboard().removePlayerTeam(srv.getScoreboard().getPlayerTeam("crew_test")); });
        step(130, "enemy", () -> { check("the rules allow a shot at a player's ship whose owner is away", Rules.mayHit(l, a, b), ""); b.damage.clear(); fire(); });
        for (int k = 0; k < 4; k++) step(60, "next shot", () -> { /* a ball may pass between the masts of a ship that swings at anchor */ if (b.damage.isEmpty() && Ships.profile(b.sub(l)).blocks == n1) { System.out.println("[XTEST] note that shot missed her"); fire(); } });
        step(60, "harm", () -> check("a player's ship may be fired on while its owner is away", !b.damage.isEmpty() || Ships.profile(b.sub(l)).blocks < n1, b.damage.size() + " damaged, " + Ships.profile(b.sub(l)).blocks + " of " + n1));
        call(0); step(1, "leave", () -> { check("one more enemy is about when the server stops", g != null, ""); note("signed on at the end: " + Crews.hands(a.id).size()); });
        step(100, "end", () -> {});
    }

    private static void reload() {
        var all = List.copyOf(Fleet.of(l).all()); check("no enemy ship is carried over into the next session", all.stream().noneMatch(v -> v.kind == Vessel.Kind.GHOST), all.stream().map(v -> v.kind + " " + v.ownerName).toList() + "");
        a = all.stream().filter(v -> v.ownerName.equals("Alice")).findFirst().orElseThrow();
        step(5, "back", () -> { alice = ShipTest.mock(srv, "Alice"); bob = carol = alice; alice.setNoGravity(true); alice.teleportTo(l, a.at.x, a.at.y + 6, a.at.z, 0, 0); l.getChunkSource().move(alice); HELM.put(a, alice); });
        step(400, "crew back", () -> { var h = Crews.hands(a.id); check("the crew is at its posts again after a restart", h.size() >= 1 && h.stream().allMatch(m -> aboard(m, a)), h.size() + " hands"); });
        step(20, "end", () -> {});
    }
    /** Health of a crew as shares of the full measure, so that kinds can be compared. */
    private static double life(List<Mob> of) { double n = 0; for (Mob m : of) if (m.isAlive()) n += m.getHealth() / m.getMaxHealth(); return n; }
    private static void fire() { BlockPos w = on(a, 2, 3, 2); if (l.getBlockEntity(w) instanceof WeaponBlockEntity e) { if (e.loaded.isEmpty()) e.seat(l, new ItemStack(ball())); ShipProjectile s = new ShipProjectile(Reg.PROJECTILE.get(), l); Vec3 m = Crew.world(l, w).add(0, 2, 0), t = Crew.aimAt(l, b); double k = t.distanceTo(m) / 3; s.launch(null, AmmoType.IRON_SHOT, m, t.subtract(m).scale(1 / k).add(0, 0.045 * k / 2, 0), w); l.addFreshEntity(s); } }
}
