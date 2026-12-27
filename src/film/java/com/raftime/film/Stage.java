package com.raftime.film;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.crew.*;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.*;
import java.util.*;
import java.util.function.Supplier;

/** Sets the stage on the server: open sea with an island on the horizon, our ship, her captain (the player) and her crew. Then it hands over to the reel. */
final class Stage {
    private Stage() {}
    static MinecraftServer srv; static ServerLevel l; static ServerPlayer me; static Vessel ship; static EnemyYard.Plan plan; static Vec3 start; static Isle isle; private static volatile long ticks; private static boolean moored;
    static void say(String s) { System.out.println("[FILM] " + s); }
    static void tick(ServerTickEvent.Post e) {
        ticks++; if (moored && !Reel.running() && ship != null) { steer(0, start); }
        if (srv != null || e.getServer().getPlayerList().getPlayers().isEmpty()) return; srv = e.getServer(); l = srv.overworld(); me = srv.getPlayerList().getPlayers().get(0);
        Thread t = new Thread(() -> { try { script(); } catch (Throwable x) { say("FAIL " + x); x.printStackTrace(); } say("THE END"); }, "film stage"); t.setDaemon(true); t.start();
    }
    static <T> T get(Supplier<T> s) { return srv.submit(s).join(); }
    static void on(Runnable r) { srv.submit(r).join(); }
    static void ticks(int n) throws InterruptedException { long until = ticks + n; while (ticks < until) Thread.sleep(5); }

    /** Way ahead in blocks a second, on a straight course south; with a line to keep, she comes back to it. Sails, waves and helm still work on her. */
    static void steer(double speed, Vec3 line) {
        var m = ship.motion; double vx = line == null ? 0 : Math.max(-1, Math.min(1, (line.x - ship.at.x) * .5)), vz = speed; if (speed == 0) { vz = Math.max(-1, Math.min(1, (line.z - ship.at.z) * .5)); if (!moored) vz = 0; }
        // the sea holds a fast ship back, so what is still missing is added up
        push = speed == 0 ? 0 : Math.max(-2, Math.min(6, push + (vz - m.vz) * .06)); ShipPhysics.shove(ship, (vx - m.vx) * .25, (vz - m.vz) * .5 + push, (-ship.yaw * .4 - m.wy) * .3);
    }
    private static double push;
    static void sea(double height) { SeaData d = SeaData.get(srv); if (d.stormStart >= 0) Weather.end(d, l.random); d.nextStorm = Long.MAX_VALUE / 2; WaveState w = Ocean.of(l).state.copy(); w.storm = 0; w.waveHeight = height; w.rogueActive = false; Ocean.of(l).state = w; }

    private static int tried;
    /** Deep water to sail south through, past a drawn island that stands ahead and to one side. */
    private static void lane(int side, int off, int ahead) {
        Atlas a = Isles.of(l); List<Isle> all = new ArrayList<>(a.near(0, 0, 6000)); all.removeIf(i -> !i.drawn() || Math.hypot(i.x, i.z) < 900); all.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))); String want = System.getProperty("endlessocean.filmisle", "");
        int skip = Integer.getInteger("endlessocean.filmskip", 0) + tried; for (Isle i : all) {
            if (!want.isEmpty() && !i.type.name().equals(want)) continue; int x = (int) (i.x + side * (off + i.radius * .6)), z = i.z - ahead; boolean deep = true;
            for (int q = -120; q <= 320 && deep; q += 16) for (int w = -36; w <= 36 && deep; w += 18) deep = a.ground(x + w, z + q) < 46; if (!deep) continue;
            if (skip-- > 0) continue; isle = i; start = new Vec3(x, 63, z); say("island " + i + " size " + i.radius + ", start " + start + ", bottom " + a.ground(x, z)); return;
        }
        throw new IllegalStateException("no such place");
    }
    static BlockPos on(int x, int y, int z) { return ship.core.offset(x, y, z); }
    static BlockPos on(BlockPos p) { return ship.core.offset(p); }

    /** Weed that grows right up to the surface sticks out of the troughs of the waves and stands on the horizon like grass. For the film it is cut short. Also says whether a ruin stands in the way. */
    private static final Set<Long> CUT = new HashSet<>(); private static int top = Integer.getInteger("endlessocean.filmweed", 52), cut;
    /** Fish and loose things lie in the troughs of the waves as green and yellow specks. */
    static void sweep() { List<Entity> o = new ArrayList<>(); l.getAllEntities().forEach(o::add); for (Entity e : o) if (e instanceof net.minecraft.world.entity.item.ItemEntity || e instanceof Mob) e.discard(); }
    static void trim() {
        ChunkPos c = me.chunkPosition(); int r = srv.getPlayerList().getViewDistance() + 2; var water = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(); BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = c.x - r; x <= c.x + r; x++) for (int z = c.z - r; z <= c.z + r; z++) { if (CUT.contains(ChunkPos.asLong(x, z))) continue; var k = l.getChunkSource().getChunkNow(x, z); if (k == null) continue; CUT.add(ChunkPos.asLong(x, z));
            for (int i = 0; i < 16; i++) for (int j = 0; j < 16; j++) for (int y = 62; y > top; y--) { BlockState s = k.getBlockState(p.set(x * 16 + i, y, z * 16 + j)); if (s.is(net.minecraft.world.level.block.Blocks.KELP) || s.is(net.minecraft.world.level.block.Blocks.KELP_PLANT)) { l.setBlock(p.immutable(), water, 2 | 16 | 32); cut++; } } }
    }
    private static boolean ruin() { for (int q = -70; q <= 260; q += 2) for (int w = -20; w <= 30; w += 2) for (int y = 40; y < 63; y += 3) { BlockPos p = new BlockPos((int) start.x + w, y, (int) start.z + q); if (l.hasChunkAt(p) && !l.getBlockState(p).getFluidState().is(net.minecraft.tags.FluidTags.WATER)) { say("in the way at " + p + ": " + l.getBlockState(p)); return true; } } return false; }

    private static void launch() {
        plan = EnemyYard.plan(EnemyYard.Type.WARSHIP, 16, Long.getLong("endlessocean.filmhull", 2L)); BlockPos c = BlockPos.containing(start.x, 200, start.z); Set<BlockPos> all = new LinkedHashSet<>();
        for (int i = 0; i < plan.places().length; i++) { BlockPos p = c.offset(plan.places()[i]); all.add(p); l.setBlock(p, plan.states()[i], 2 | 16); }
        for (BlockPos p : all) { BlockState s = l.getBlockState(p); if (s.getBlock() instanceof net.minecraft.world.level.block.CrossCollisionBlock) l.setBlock(p, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(s, l, p), 2 | 16); }
        ship = Shipyard.assemble(l, all, c, Vessel.Kind.CREWED); if (ship == null) throw new IllegalStateException("not assembled"); ship.owner = me.getUUID(); ship.ownerName = "Captain"; Shipyard.afloat(l, ship, start);
        say("hull of " + all.size() + " blocks, from " + plan.low() + " to " + plan.high());
    }
    static void sails(boolean open) { for (BlockPos p : List.copyOf(ship.sails)) if (l.getBlockEntity(p) instanceof com.raftime.endlessocean.block.SailBlockEntity s) s.setOpen(open); }

    private static Method method(Class<?> c, String n, int args) throws ReflectiveOperationException { for (Method m : c.getDeclaredMethods()) if (m.getName().equals(n) && m.getParameterCount() == args) { m.setAccessible(true); return m; } throw new NoSuchMethodException(c + "." + n); }
    /** Signs Echoes on the way a player does: a summoner with its relic in each of the ship's berths. */
    private static void crew(String... kinds) {
        try {
            Class<?> sum = Class.forName("com.yuriscat.echowarrior.compat.item.EchoSummonerItem1211"); Method relic = method(sum, "setRelicStack", 2); Berths b = Berths.of(srv); Method arrive = method(Berths.class, "arrive", 5);
            for (int i = 0; i < kinds.length; i++) { ItemStack s = new ItemStack(item("test_echo_summoner")); relic.invoke(null, s, new ItemStack(item(kinds[i] + "_relic"))); arrive.invoke(b, l, ship.id, i, s, me); }
        } catch (ReflectiveOperationException | LinkageError e) { say("FAIL crew: " + e); }
    }
    private static net.minecraft.world.item.Item item(String n) { return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("echo_warrior", n)); }
    /** Gives one hand its work for this tick, through the crew's own orders: it walks there and does it as it does in the game. */
    static void order(Mob m, String job, BlockPos spot, BlockPos stand) {
        try {
            if (hand == null) { hand = method(Crews.class, "sailor", 1); Class<?> s = Class.forName("com.raftime.endlessocean.crew.Sailor"); order = method(s, "order", 4); jobs = Class.forName("com.raftime.endlessocean.crew.Sailor$Job"); }
            Object s = hand.invoke(null, m); if (s == null) return; for (Object j : jobs.getEnumConstants()) if (j.toString().equals(job)) order.invoke(s, j, spot, stand, null);
        } catch (ReflectiveOperationException e) { say("FAIL order: " + e); }
    }
    private static Method hand, order; private static Class<?> jobs;
    static void swing(Mob m) { try { if (blow == null) blow = method(Echoes.class, "swing", 1); blow.invoke(null, m); } catch (ReflectiveOperationException e) { say("FAIL swing: " + e); } }
    private static Method blow;

    private static void script() throws Exception {
        String name = System.getProperty("endlessocean.film"); int far = Integer.getInteger("endlessocean.filmfar", 16); Shot shot = Shots.of(name); say("take " + name + ", view " + far); Reel.resting = true;
        Minecraft mc = Minecraft.getInstance(); mc.submit(() -> { mc.options.pauseOnLostFocus = false; mc.options.renderDistance().set(far); mc.options.hideGui = true; mc.setScreen(null); }).join();
        on(() -> { EOConfig.WIND_SHIFT.set(0.0); EOConfig.HELM_VIEW.set(false); CrewConfig.ENEMIES.set(false); ShipPhysics.waits = false; var r = srv.getGameRules(); for (var k : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_MOBGRIEFING)) r.getRule(k).set(false, srv); l.setWeatherParameters(12000, 0, false, false); l.setDayTime(shot.daytime()); sea(shot.waves());
            me.setGameMode(GameType.CREATIVE); me.setInvulnerable(true); me.getInventory().clearContent(); me.getAbilities().flying = true; me.onUpdateAbilities(); });
        for (; tried < 8; tried++) {
            on(() -> { lane(Integer.getInteger("endlessocean.filmside", 1), 70, 230); me.teleportTo(l, start.x, 90, start.z, 0, 20); });
            long t0 = System.currentTimeMillis(); int r = far + 1, there = 0, all = (2 * r - 3) * (2 * r - 3); while (System.currentTimeMillis() - t0 < 1500_000) { ticks(20); there = get(() -> { int n = 0; ChunkPos c = me.chunkPosition(); for (int x = 2 - r; x < r - 1; x++) for (int z = 2 - r; z < r - 1; z++) if (l.getChunkSource().getChunkNow(c.x + x, c.z + z) != null) n++; return n; }); if (there >= all) break; } say("chunks " + there + " of " + all + " after " + (System.currentTimeMillis() - t0) / 1000 + " s"); if (!get(Stage::ruin)) break;
        }
        on(Stage::launch); ticks(40); moored = true; on(Stage::trim); on(() -> { for (Entity e : l.getAllEntities()) if (e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard(); });
        BlockPos w = on(plan.posts().helm()), at = on(plan.posts().helmStand()); on(() -> { me.setGameMode(GameType.ADVENTURE); me.getAbilities().flying = false; me.onUpdateAbilities(); ShipSpots.put(me, ship.sub(l), at.getBottomCenter()); }); ticks(40);
        for (int i = 0; i < 20 && !get(() -> ShipControl.operate(me, w)); i++) ticks(10); ticks(20); say("captain at the wheel: " + get(() -> ShipControl.operator(l, w) == me)); on(() -> sails(true));
        if (shot.hands() > 0) { String[] k = {"japanese_samurai", "viking_berserker", "roman_legionary", "guandao_warrior", "egyptian_archer", "aztec_warrior"}; String[] c = new String[Math.min(shot.hands(), 12)]; for (int i = 0; i < c.length; i++) c[i] = k[i % k.length]; on(() -> crew(c)); ticks(120); say("hands on deck: " + get(() -> Crews.hands(ship.id).size()) + " of " + c.length + ", berths " + get(() -> Crews.berths(l, ship))); }
        shot.ship = ship.id; on(() -> shot.set()); ticks(100); say("ship at " + ship.at + " yaw " + ship.yaw + ", moving " + ship.motion.vx + " " + ship.motion.vz);
        // the client must have been sent all the land the server has
        for (int i = 0, had = -1, same = 0; i < 600 && same < 12; i++) { ticks(20); int n = mc.submit(() -> mc.level.getChunkSource().getLoadedChunksCount()).join(); same = n == had ? same + 1 : 0; had = n; if (same == 12) say("the client has " + n + " chunks"); }
        Reel.roll(shot); while (Reel.done == null) Thread.sleep(50); say("hands in the end: " + get(() -> { StringBuilder b = new StringBuilder(); for (Mob m : Crews.hands(ship.id)) b.append(m.getType().toShortString()).append(' ').append(Crews.duty(m)).append(", "); return b + ""; }));
    }
}
