package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.combat.AmmoType;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * The enemy ships as things that float (-Dendlessocean.enemytest=true): what building them costs, how they lie, how fast they are,
 * where people can walk, their guns, a storm, and how they go down. Who sails them is CrewTest's business.
 */
public final class EnemyTest {
    private EnemyTest() {}
    private static int checks, failed, wait = 60, waited; private static boolean built; private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>(); private static MinecraftServer srv; private static ServerLevel l; private static ServerPlayer p; private static Vec3 sea, eye, mark; private static long began; private static double ms, last, worst, bare, n1;
    private static final EnemyYard.Type[] TYPES = EnemyYard.Type.values(); private static final Vessel[] SHIP = new Vessel[3]; private static final double[] TILT = new double[3], LEAN = new double[3], FAST = new double[3], YAW = new double[3], WET = new double[3]; private static int count; private static CompletableFuture<EnemyYard.Plan> drawing; private static EnemyYard.Build work; private static final List<Double> TOOK = new ArrayList<>(), TICKS = new ArrayList<>();

    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void note(String s) { System.out.println("[XTEST] note " + s); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r, null}); }
    private static void when(int most, java.util.function.BooleanSupplier b, String n, Runnable r) { STEPS.add(new Object[]{most, n, r, b}); }
    private static void during(int ticks, Runnable r) { for (int i = 0; i < ticks; i++) step(0, "during", r); }

    @SubscribeEvent public static void pre(ServerTickEvent.Pre e) { began = System.nanoTime(); }
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        last = (System.nanoTime() - began) / 1e6;
        if (!built) { built = true; srv = e.getServer(); l = srv.overworld(); srv.tickRateManager().setTickRate(100); try { script(); } catch (Throwable t) { t.printStackTrace(); check("script", false, t + ""); } }
        for (ServerPlayer q : srv.getPlayerList().getPlayers()) if (q.connection != null) q.connection.resetPosition();
        if (p != null) { Vec3 c = eye; int n = 0; double x = 0, z = 0; for (Vessel v : SHIP) if (v != null && v.sub(l) != null) { x += v.at.x; z += v.at.z; n++; } if (n > 0) c = new Vec3(x / n, 130, z / n); p.teleportTo(l, c.x, 130, c.z, 0, 0); p.setNoGravity(true); l.getChunkSource().move(p); }
        if (STEPS.isEmpty()) { if (wait == -99) return; wait = -99; System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.halt(false); return; }
        Object[] s = STEPS.peek(); waited++; if (s[3] == null ? waited <= (int) s[0] : waited < (int) s[0] && !((java.util.function.BooleanSupplier) s[3]).getAsBoolean()) return;
        STEPS.poll(); waited = 0; try { ((Runnable) s[2]).run(); } catch (Throwable t) { check((String) s[1], false, "threw " + t); t.printStackTrace(); }
    }

    private static void sails(Vessel v, boolean open) { ClientDemo.sails(l, v, open); }
    private static void remove(int i) { Vessel v = SHIP[i]; SHIP[i] = null; if (v != null && Fleet.of(l).get(v.id) == v) Shipyard.dissolve(l, v); }
    /** Everything somebody can walk to from a place, up and down one step at a time. */
    private static Set<BlockPos> walk(Vessel v, BlockPos from) {
        Set<BlockPos> all = new HashSet<>(Crew.deck(l, v, v.at, 9000)), seen = new HashSet<>(); ArrayDeque<BlockPos> q = new ArrayDeque<>(); if (all.contains(from)) { q.add(from); seen.add(from); }
        while (!q.isEmpty()) { BlockPos a = q.poll(); for (Direction d : Direction.Plane.HORIZONTAL) for (int h = -1; h <= 1; h++) { BlockPos b = a.relative(d).above(h); if (all.contains(b) && seen.add(b)) q.add(b); } } return seen;
    }
    /** One ship built the way the game builds them: drawn off thread, laid a little every tick. */
    private static void order(int i, int level, long seed, int off) {
        step(1, "draw", () -> { eye = sea; drawing = EnemyYard.draw(TYPES[i], level, seed); TOOK.clear(); TICKS.clear(); });
        when(400, () -> drawing.isDone(), "drawn", () -> work = EnemyYard.lay(l, sea.add(off, 0, 0), drawing.join()));
        when(2500, () -> { if (work.done()) return true; TICKS.add(last); long a = System.nanoTime(); boolean d = work.step(1_500_000); TOOK.add((System.nanoTime() - a) / 1e6); return d; }, "laid", () -> {
            Vessel v = SHIP[i] = work.ship(); check(TYPES[i] + " level " + level + " is built", v != null, TOOK.size() + " steps"); if (v == null) return; double join = TOOK.get(TOOK.size() - 1), most = TOOK.stream().mapToDouble(d -> d).max().orElse(0), mid = TOOK.stream().mapToDouble(d -> d).average().orElse(0);
            note(TYPES[i] + " level " + level + ": " + drawing.join().places().length + " blocks, " + TOOK.size() + " steps, mean " + f(mid) + " ms, longest " + f(most) + ", last " + f(join) + "; whole ticks of the server meanwhile: mean " + f(TICKS.stream().mapToDouble(d -> d).average().orElse(0)) + ", longest " + f(TICKS.stream().mapToDouble(d -> d).max().orElse(0)) + " ms");
        });
    }

    private static void script() {
        step(0, "world", () -> { SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); ShipPhysics.waits = false; srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv); sea = eye = ClientDemo.openSea(l).add(0, 0, 60); PackReport.ready(l, sea); p = ShipTest.mock(srv, "Watcher"); });
        step(3000, "arrived", () -> {});
        int[] levels = {1, 5, 10, 16}; long seed = 3;
        for (int k = 0; k < levels.length; k++) {
            int level = levels[k]; seed += 2; for (int i = 0; i < 3; i++) {
                order(i, level, seed, (i - 1) * 60);
            }
            step(60, "calm", () -> { Arrays.fill(TILT, 0); Arrays.fill(LEAN, 0); count = 0; });
            during(120, () -> { count++; for (int i = 0; i < 3; i++) { Vessel v = SHIP[i]; if (v == null) continue; TILT[i] = Math.max(TILT[i], Math.toDegrees(v.motion.tilt)); LEAN[i] += Math.toDegrees(Math.asin(Ships.dirToWorld(v.sub(l).logicalPose(), new Vec3(0, 0, 1)).y)); } });
            step(0, "lie", () -> { for (int i = 0; i < 3; i++) if (SHIP[i] != null) lie(i, level); });
            step(700, "sail", () -> { for (int i = 0; i < 3; i++) { Vessel v = SHIP[i]; if (v == null) continue; double want = Motion.cruise(v.size(), v.sailPower()); FAST[i] = v.speed(); { double d = Ocean.of(l).surface(l, v.at.x, v.at.z, 0) - Crew.world(l, v.core).y + .5; check(TYPES[i] + " level " + level + " lies as deep under sail", d > 2 && d < 4.1, f(d) + " blocks"); } check(TYPES[i] + " level " + level + " sails as her weight and canvas say", Math.abs(v.speed() - want) < want * .1 + .1 && !v.sinking && v.water < 1, f(v.speed()) + " against " + f(want) + ", pull " + v.sailPower() + ", water " + f(v.water)); YAW[i] = v.yaw; v.rudder = 1; check(TYPES[i] + " level " + level + " loses nothing by sailing", v.lost == 0 && v.damage.isEmpty() && v.struckTimes == 0, "lost " + f(v.lost) + ", " + v.damage.size() + " damaged, struck " + v.struckTimes + " times"); }
                check("fighters are the fastest, carriers the slowest at level " + level, FAST[2] > FAST[1] + .3 && FAST[1] > FAST[0] + .1 && FAST[1] < 6 && FAST[0] < 5, Arrays.toString(FAST)); });
            during(120, () -> { for (Vessel v : SHIP) if (v != null) v.rudder = 1; });
            step(0, "turned", () -> { double[] a = new double[3]; for (int i = 0; i < 3; i++) if (SHIP[i] != null) { a[i] = Math.abs(Math.toDegrees(ShipPhysics.wrap(SHIP[i].yaw - YAW[i]))); SHIP[i].rudder = 0; } check("the fighter turns quickest at level " + level, a[0] > 4 && a[1] > 4 && a[2] > Math.max(a[0], a[1]) * 1.2, f(a[0]) + ", " + f(a[1]) + ", " + f(a[2]) + " degrees in 6 s"); });
            if (level == 10) { storm(); sink(); } else step(1, "clear", () -> { for (int i = 0; i < 3; i++) remove(i); });
        }
        // the same place without her, with her at rest, and with her under sail; medians, because the sea is still being made now and then
        for (int i = 0; i < 3; i++) {
            int t = i; step(500, "cost", TICKS::clear); during(300, () -> TICKS.add(last)); step(0, "cost", () -> bare = median()); order(i, 10, 21, 0); step(200, "cost", () -> { TICKS.clear(); Fleet.spentSoFar(); n1 = 0; });
            during(300, () -> { TICKS.add(last); n1 += Fleet.spentSoFar(); }); step(0, "cost", () -> { ms = median(); FAST[t] = n1 / 300; sails(SHIP[t], true); }); step(200, "cost", TICKS::clear); during(300, () -> TICKS.add(last));
            step(0, "cost", () -> { double sail = median(); note(TYPES[t] + " alone, " + Ships.profile(SHIP[t].sub(l)).blocks + " blocks: empty sea " + f(bare) + " ms a tick, with her at rest " + f(ms) + " (" + f(FAST[t]) + " of it ours), sailing " + f(sail)); check(TYPES[t] + " is bearable", ms - bare < 14 && sail - bare < 16, ""); remove(t); });
        }
    }
    private static double median() { List<Double> a = new ArrayList<>(TICKS); Collections.sort(a); return a.isEmpty() ? 0 : a.get(a.size() / 2); }

    private static void lie(int i, int level) {
        Vessel v = SHIP[i]; ServerSubLevel s = v.sub(l); EnemyYard.Posts o = EnemyYard.posts(v); String n = TYPES[i] + " level " + level; HullProfile h = Ships.profile(s); double deep = Ocean.of(l).surface(l, v.at.x, v.at.z, 0) - Ships.toWorld(s.logicalPose(), new Vec3(v.core.getX() + .5, v.core.getY(), v.core.getZ() + .5)).y;
        check(n + " lies level", TILT[i] < 5 && Math.abs(LEAN[i] / count) < 2.5 && !v.sinking, "at most " + f(TILT[i]) + " degrees, bow up " + f(LEAN[i] / count) + ", draught " + f(deep) + ", hold " + f(v.hold()) + ", weight " + f(v.size()));
        EnemyYard.Plan plan = EnemyYard.plan(TYPES[i], level, o.seed()); int gone = 0; for (int k = 0; k < plan.places().length; k++) if (!l.getBlockState(v.core.offset(plan.places()[k])).is(plan.states()[k].getBlock())) gone++; check(n + " is built block for block", gone == 0, gone + " of " + plan.places().length + " missing");
        check(n + " has her bottom in the water and could cross four blocks of it", deep > (i == 2 ? 2 : 2.5) && deep < 3.9, f(deep) + " blocks, sides " + (EnemyYard.Type.FIGHTER == TYPES[i] ? 4 : 6) + " high");
        check(n + " keeps the sea out", v.water < 1 && v.holes.isEmpty() && v.hold() > 40, "water " + f(v.water) + ", holes " + v.holes.size());
        Set<BlockPos> way = walk(v, o.helmStand()); long cut = o.guns().stream().filter(g -> !way.contains(g.stand())).count(), off = o.deck().stream().filter(d -> !way.contains(d)).count(), shut = o.chests().stream().filter(c -> !(l.getBlockEntity(c.pos()) instanceof ChestBlockEntity) || way.stream().noneMatch(w -> w.distSqr(c.pos()) <= 5)).count();
        check(n + " can be walked from the wheel to every post", way.contains(o.captain()) && cut == 0 && off <= o.deck().size() / 12 && shut == 0 && o.deck().size() - off >= (i == 2 ? 5 : 12), way.size() + " places, guns cut off " + cut + " of " + o.guns().size() + ", deck places " + off + " of " + o.deck().size() + ", chests " + shut + " of " + o.chests().size());
        check(n + " has her wheel, rudder and sails", l.getBlockState(o.helm()).is(Reg.WHEEL.get()) && !v.rudders.isEmpty() && !v.sails.isEmpty() && v.weapons.size() == o.guns().size(), v.rudders.size() + " rudders, " + v.sails.size() + " sails, " + v.weapons.size() + " weapons");
        // one shot from each gun, straight out over the water
        int fired = 0, able = 0; for (EnemyYard.Gun g : o.guns()) { Vec3 to = Ships.toWorld(s.logicalPose(), g.gun().getCenter().add(switch (g.side()) { case PORT -> new Vec3(40, 0, 0); case STARBOARD -> new Vec3(-40, 0, 0); default -> new Vec3(0, 0, 40); })); to = new Vec3(to.x, 64, to.z); if (Crew.covers(l, g.gun(), to)) able++; WeaponBlockEntity w = (WeaponBlockEntity) l.getBlockEntity(g.gun()); if (w.seat(l, new ItemStack(Reg.AMMO.get(AmmoType.IRON_SHOT).get()))) fired++; }
        check(n + " bears with every gun on a ship 40 blocks off", able == o.guns().size() && fired == able, able + " bear, " + fired + " load, of " + o.guns().size());
        check(n + " is as tough as her level", Math.abs(v.toughness - EnemyYard.toughness(level)) < 1e-4, v.toughness + ""); BlockPos b = o.deck().get(o.deck().size() / 2).below(); float full = ShipDurability.maxHp(v, l.getBlockState(b)); float hp = ShipDurability.hp(l, b); ShipDurability.damage(l, b, full * .9f, ShipDurability.Cause.PLAYER); check(n + ": a block bears what the level says", !l.getBlockState(b).isAir() && Math.abs(hp - full) < .01 && Math.abs(ShipDurability.hp(l, b) - full * .1f) < .1, l.getBlockState(b).getBlock() + " " + f(full)); ShipDurability.repair(l, b, 10000);
        check(n + " sits where she was put", Math.abs(v.toughness) > 0 && s.logicalPose().position().y() > 55 && v.at.subtract(sea.add((i - 1) * 60, 0, 0)).horizontalDistance() < 12, f(v.at.x - sea.x) + " " + f(v.at.y) + " " + f(v.at.z - sea.z)); BlockPos bench = BlockPos.containing(p.position()); var no = Port.refusal(p, bench, v.id, false); var no2 = Port.refusal(p, bench, v.id, true); check(n + " cannot be put away or called at a Port Bench", no != null && no2 != null, no == null ? "allowed" : no.getString()); sails(v, true);
    }

    private static void storm() {
        step(1, "storm", () -> { Arrays.fill(TILT, 0); Arrays.fill(LEAN, 99); Arrays.fill(YAW, -99); Arrays.fill(FAST, 0); Arrays.fill(WET, -99); count = 0; SeaData d = SeaData.get(srv); Weather.begin(d, l.random); d.stormHeight = 9; d.stormPeak = 4000; d.rogueAt = Long.MAX_VALUE / 2; EOConfig.STORM_DAMAGE.set(0.0); WaveState w = Ocean.of(l).state.copy(); w.storm = .9; w.waveHeight = 9; Ocean.of(l).state = w; });
        during(700, () -> { count++; for (int i = 0; i < 3; i++) if (SHIP[i] != null) { double d = Ocean.of(l).surface(l, SHIP[i].at.x, SHIP[i].at.z, 0) - Crew.world(l, SHIP[i].core).y + .5; LEAN[i] = Math.min(LEAN[i], d); YAW[i] = Math.max(YAW[i], d); FAST[i] = Math.max(FAST[i], SHIP[i].water); WET[i] = Math.max(WET[i], SHIP[i].awash()); } for (int i = 0; i < 3; i++) if (SHIP[i] != null) TILT[i] = Math.max(TILT[i], Math.toDegrees(SHIP[i].motion.tilt)); });
        step(0, "stormed", () -> { for (int i = 0; i < 3; i++) { Vessel v = SHIP[i]; if (v != null) check(TYPES[i] + " rides out a storm", !v.sinking && v.flooded() < .5 && TILT[i] < 40, "tilt " + f(TILT[i]) + ", water " + f(100 * v.flooded()) + " percent, lost " + f(v.lost)); if (v != null) { note(TYPES[i] + " in the storm: the middle of her keel between " + f(LEAN[i]) + " and " + f(YAW[i]) + " blocks under the surface (negative: out of the water)"); check(TYPES[i] + " takes no water aboard at any moment of a storm of nine blocks", count == 700 && FAST[i] == 0 && WET[i] < .1, "most water in the hold " + f(FAST[i]) + ", her rail at the closest " + f(-WET[i]) + " above the sea on average, over " + count + " ticks"); }}
            SeaData d = SeaData.get(srv); Weather.end(d, l.random); d.nextStorm = Long.MAX_VALUE / 2; WaveState w = Ocean.of(l).state.copy(); w.storm = 0; w.waveHeight = .4; Ocean.of(l).state = w; EOConfig.STORM_DAMAGE.set(1.0); for (Vessel v : SHIP) if (v != null) sails(v, false); });
    }
    private static final Set<BlockPos> WRECKS = new HashSet<>(); private static int down; private static final double[] GONE = new double[3];
    private static void sink() {
        step(200, "holed", () -> { WRECKS.clear(); down = 0; Arrays.fill(GONE, 0); Shipyard.LAST_WRECK = null; for (Vessel v : SHIP) if (v != null) { int n = 0; for (int z = -6; z <= 6 && n < 8; z++) for (int x = -1; x <= 1 && n < 8; x += 2) { BlockPos b = v.core.offset(x, 0, z); if (l.getBlockState(b).blocksMotion()) { l.destroyBlock(b, false); n++; } } } });
        when(6000, () -> { down++; if (Shipyard.LAST_WRECK != null) WRECKS.add(Shipyard.LAST_WRECK); boolean all = true; for (int i = 0; i < 3; i++) { if (SHIP[i] == null) continue; boolean gone = Fleet.of(l).get(SHIP[i].id) == null; if (gone && GONE[i] == 0) GONE[i] = down / 20.0; if (SHIP[i].sinking && last > worst) worst = last; all &= gone; } return all; }, "sunk", () -> {
            check("all three go down and lie on the seabed", WRECKS.size() == 3 && GONE[0] > 0 && GONE[1] > 0 && GONE[2] > 0, WRECKS + " after " + Arrays.toString(GONE) + " s, longest tick while sinking " + f(worst));
            for (BlockPos w : WRECKS) { int n = 0, dry = 0; for (BlockPos b : BlockPos.betweenClosed(w.offset(-24, -4, -24), w.offset(24, 12, 24))) { BlockState q = l.getBlockState(b); if (q.is(net.minecraft.tags.BlockTags.PLANKS)) { n++; if (b.getY() > 62) dry++; } } check("a wreck of timber", n > 80 && dry == 0, n + " planks at " + w.toShortString()); }
            worst = 0; Arrays.fill(SHIP, null);
        });
    }
}
