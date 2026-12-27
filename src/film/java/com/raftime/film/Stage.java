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
    static MinecraftServer srv; static ServerLevel l; static ServerPlayer me; static Vessel ship; static EnemyYard.Plan plan; static Vec3 start; static Isle isle; private static Shot shot; private static volatile long ticks; private static boolean moored;
    static void say(String s) { System.out.println("[FILM] " + s); }
    static void tick(ServerTickEvent.Post e) {
        ticks++; if (moored && !Reel.running() && ship != null) { steer(0, start); }
        if (srv != null || e.getServer().getPlayerList().getPlayers().isEmpty()) return; srv = e.getServer(); l = srv.overworld(); me = srv.getPlayerList().getPlayers().get(0);
        Thread t = new Thread(() -> { try { script(); } catch (Throwable x) { say("FAIL " + x); x.printStackTrace(); } say("THE END"); }, "film stage"); t.setDaemon(true); t.start();
    }
    static <T> T get(Supplier<T> s) { return srv.submit(s).join(); }
    static void on(Runnable r) { srv.submit(r).join(); }
    static void ticks(int n) throws InterruptedException { long until = ticks + n; while (ticks < until) Thread.sleep(5); }

    /** The course of the shot as the heading of a ship: 0 is south, -90 degrees west. */
    static double course; static Vec3 ahead(double q, double starboard) { return new Vec3(Math.sin(course) * q - Math.cos(course) * starboard, 0, Math.cos(course) * q + Math.sin(course) * starboard); }
    /** Way ahead in blocks a second on a straight course through a place. Sails, waves and helm still work on her. */
    static void steer(double speed, Vec3 line) {
        var m = ship.motion; double sin = Math.sin(course), cos = Math.cos(course), dx = line.x - ship.at.x, dz = line.z - ship.at.z, along = m.vx * sin + m.vz * cos, side = m.vx * -cos + m.vz * sin, off = dx * -cos + dz * sin;
        double want = speed != 0 ? speed + (Reel.running() ? Math.max(-2, Math.min(4, (dx * sin + dz * cos) * .5)) : 0) : moored ? Math.max(-1, Math.min(1, (dx * sin + dz * cos) * .5)) : 0; push = speed == 0 ? 0 : Math.max(-2, Math.min(6, push + (want - along) * .06)); // the sea holds a fast ship back, so what is still missing is added up
        double da = (want - along) * .5 + push, ds = (Math.max(-1, Math.min(1, off * .5)) - side) * .25; ShipPhysics.shove(ship, da * sin - ds * cos, da * cos + ds * sin, (ShipPhysics.wrap(course - ship.yaw) * .4 - m.wy) * .3);
    }
    /** Turns her on the spot to the course of the shot. */
    private static void turn() {
        var s = ship.sub(l); var pose = s.logicalPose(); var pos = new org.joml.Vector3d(pose.position()); var q = new org.joml.Quaterniond().rotateY(course); var system = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(l).physicsSystem();
        system.getPipeline().teleport(s, pos, q); pose.orientation().set(q); s.updateLastPose(); s.updateBoundingBox();
    }
    private static double push;
    static void sea(double height) { SeaData d = SeaData.get(srv); if (d.stormStart >= 0) Weather.end(d, l.random); d.nextStorm = Long.MAX_VALUE / 2; WaveState w = Ocean.of(l).state.copy(); w.storm = 0; w.waveHeight = height; w.rogueActive = false; Ocean.of(l).state = w; }

    /** Where every shot is filmed, in the world with the seed "raft": x and z. Null while the scout looks for it. */
    private static final double[] SITE = site(System.getProperty("endlessocean.filmsite", "")); private static double[] site(String s) { return s.isEmpty() ? null : Arrays.stream(s.split("_")).mapToDouble(Double::parseDouble).toArray(); }
    private static int tried;
    /** Deep water to sail south through, past a drawn island that stands ahead and to one side. */
    private static void lane(int side, int off, int ahead) {
        Atlas a = Isles.of(l); List<Isle> all = new ArrayList<>(a.near(0, 0, 6000)); all.removeIf(i -> !i.drawn() || Math.hypot(i.x, i.z) < 900); all.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))); String want = System.getProperty("endlessocean.filmisle", "");
        double[] fixed = SITE; if (fixed != null && tried == 0) { start = new Vec3(fixed[0], 63, fixed[1]); say("site " + start + ", bottom " + a.ground((int) start.x, (int) start.z)); return; }
        int skip = Integer.getInteger("endlessocean.filmskip", 0) + tried; for (Isle i : all) {
            if (!want.isEmpty() && !i.type.name().equals(want)) continue; Vec3 o = new Vec3(i.x, 63, i.z).subtract(ahead(ahead, side * (off + i.radius * .6))); boolean deep = true;
            for (int q = -110; q <= 320 && deep; q += 12) for (int w = -36; w <= 36 && deep; w += 12) { Vec3 p = o.add(ahead(q, w)); double g = a.ground((int) p.x, (int) p.z); deep = g < shot.shallow() && g > shot.deepest(); } if (!deep) continue; say("place " + i + " size " + (int) i.radius + ", bottom " + a.ground((int) o.x, (int) o.z));
            if (skip-- > 0) continue; isle = i; start = o; say("start " + start); return;
        }
        throw new IllegalStateException("no such place");
    }
    static BlockPos on(int x, int y, int z) { return ship.core.offset(x, y, z); }
    static BlockPos on(BlockPos p) { return ship.core.offset(p); }

    /** Weed that grows right up to the surface sticks out of the troughs of the waves and stands on the horizon like grass. For the film it is cut short. Also says whether a ruin stands in the way. */
    private static final Set<Long> CUT = new HashSet<>(); private static int cut;
    /** For the film: the tones of a warm ocean, whatever sea this is. */
    private static void tint(net.minecraft.world.level.chunk.LevelChunk k) {
        var warm = l.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(net.minecraft.world.level.biome.Biomes.WARM_OCEAN); k.fillBiomesFromNoise((x, y, z, s) -> warm, l.getChunkSource().randomState().sampler()); k.setUnsaved(true); l.getChunkSource().chunkMap.resendBiomesForChunks(List.of(k));
    }
    /** Sand and the game's own coral along the way of the camera. */
    private static void reef() {
        var r = net.minecraft.util.RandomSource.create(4); int n = 0; for (int q = -40; q <= 186; q++) for (int w = -48; w <= 48; w++) { BlockPos p = floor(start.add(ahead(q, w))); if (p != null && !l.getBlockState(p).is(net.minecraft.world.level.block.Blocks.SAND) && l.getBlockState(p).isSolid()) { l.setBlock(p, net.minecraft.world.level.block.Blocks.SAND.defaultBlockState(), 2 | 16); } }
        var f = l.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE).get(ResourceLocation.withDefaultNamespace("warm_ocean_vegetation")); if (f != null) for (int i = 0; i < 520; i++) { BlockPos p = floor(start.add(ahead(-30 + r.nextInt(212), -46 + r.nextInt(92)))); if (p != null && f.place(l, l.getChunkSource().getGenerator(), r, p.above())) n++; } int[] lamps = {0}; for (int q = -45; q <= 230; q++) for (int w = -56; w <= 56; w++) for (int y = 30; y < 60; y++) { BlockPos p = BlockPos.containing(start.add(ahead(q, w)).with(Direction.Axis.Y, y)); if (l.hasChunkAt(p) && l.getBlockState(p).is(net.minecraft.world.level.block.Blocks.SEA_PICKLE)) { l.setBlock(p, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2 | 16); lamps[0]++; } } say("reef of " + n + " corals, " + lamps[0] + " pickles taken away");
    }
    private static BlockPos floor(Vec3 v) { BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos((int) Math.floor(v.x), 58, (int) Math.floor(v.z)); if (!l.hasChunkAt(p)) return null; while (p.getY() > 20 && !l.getBlockState(p).isSolid()) p.move(0, -1, 0); return p.immutable(); }
    /** Beyond where the camera leaves the water the ground is bare and dark, so that the sea has a colour of its own from above and not that of a meadow. */
    private static void deepen(net.minecraft.world.level.chunk.LevelChunk k, int cx, int cz) {
        Vec3 dir = ahead(1, 0); BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(); var dark = net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState(); var water = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState();
        for (int i = 0; i < 16; i++) for (int j = 0; j < 16; j++) { double wx = cx * 16 + i, wz = cz * 16 + j; if ((wx - start.x) * dir.x + (wz - start.z) * dir.z < 184 + 7 * Math.sin(wx * .13 + wz * .07) + 5 * Math.sin(wz * .21 - wx * .05)) continue; for (int y = 56; y > 24; y--) { BlockState s = k.getBlockState(p.set((int) wx, y, (int) wz)); if (s.isSolid()) { if (y < 50) l.setBlock(p.immutable(), dark, 2 | 16); break; } if (!s.is(net.minecraft.world.level.block.Blocks.WATER)) l.setBlock(p.immutable(), water, 2 | 16 | 32); } }
    }
    static void trim() {
        ChunkPos c = me.chunkPosition(); int r = srv.getPlayerList().getViewDistance() + 2, top = shot.reef() ? 47 : 25; var water = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(); BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = c.x - r; x <= c.x + r; x++) for (int z = c.z - r; z <= c.z + r; z++) { if (CUT.contains(ChunkPos.asLong(x, z))) continue; var k = l.getChunkSource().getChunkNow(x, z); if (k == null) continue; CUT.add(ChunkPos.asLong(x, z)); if (!Shot.without("tint")) tint(k);
            if (shot.reef()) deepen(k, x, z);
            for (int i = 0; i < 16; i++) for (int j = 0; j < 16; j++) for (int y = 62; y > top; y--) { BlockState s = k.getBlockState(p.set(x * 16 + i, y, z * 16 + j)); if (s.is(net.minecraft.world.level.block.Blocks.KELP) || s.is(net.minecraft.world.level.block.Blocks.KELP_PLANT)) { l.setBlock(p.immutable(), water, 2 | 16 | 32); cut++; } } }
    }
    /** Lists places with deep open water from which a drawn island stands ahead and a little to one side, for the two courses of the film. */
    private static void scout() {
        Atlas a = Isles.of(l); List<Isle> all = new ArrayList<>(a.near(0, 0, 9000)); all.removeIf(i -> !i.drawn() || i.radius < 40 || Math.hypot(i.x, i.z) < 900); all.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z)));
        for (int deg : new int[]{-108, 0}) { double c = Math.toRadians(deg), ux = Math.sin(c), uz = Math.cos(c); int n = 0;
            for (Isle i : all) { int here = 0; for (int d = 360; d <= 480; d += 20) for (int e = -28; e <= 28; e += 4) {
                if (here > 1 || Math.abs(e) < 8 || d * Math.sin(Math.toRadians(Math.abs(e))) < i.radius * .9 + 25) continue; double b = c + Math.toRadians(e), x = i.x - Math.sin(b) * (d + i.radius * .4), z = i.z - Math.cos(b) * (d + i.radius * .4); boolean ok = true; double lo = 99, hi = 0;
                for (int q = -60; q <= 300 && ok; q += 10) for (int r = -36; r <= 36 && ok; r += 9) { double g = a.ground((int) (x + ux * q - uz * r), (int) (z + uz * q + ux * r)); lo = Math.min(lo, g); hi = Math.max(hi, g); ok = g > 30 && g < 46; }
                if (ok && n++ < 50) { here++; say("course " + deg + " site " + (int) x + "_" + (int) z + " bottom " + (int) lo + "-" + (int) hi + " " + i.type + " radius " + (int) i.radius + ", " + d + " off, " + Math.abs(e) + (e > 0 ? " to port" : " to starboard")); }
            } } say(n + " sites on course " + deg); }
    }
    private static boolean ruin() { for (int q = -70; q <= 260; q += 2) for (int w = -24; w <= 24; w += 2) for (int y = 47; y < 63; y += 3) { BlockPos p = BlockPos.containing(start.add(ahead(q, w)).with(Direction.Axis.Y, y)); if (l.hasChunkAt(p) && !l.getBlockState(p).getFluidState().is(net.minecraft.tags.FluidTags.WATER)) { say("in the way at " + p + ": " + l.getBlockState(p)); return true; } } return false; }

    private static void launch() {
        plan = EnemyYard.plan(EnemyYard.Type.WARSHIP, 16, Long.getLong("endlessocean.filmhull", 2L)); BlockPos c = BlockPos.containing(start.x, 200, start.z); Set<BlockPos> all = new LinkedHashSet<>();
        for (int i = 0; i < plan.places().length; i++) { BlockPos p = c.offset(plan.places()[i]); all.add(p); l.setBlock(p, plan.states()[i], 2 | 16); }
        for (BlockPos p : all) { BlockState s = l.getBlockState(p); if (s.getBlock() instanceof net.minecraft.world.level.block.CrossCollisionBlock) l.setBlock(p, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(s, l, p), 2 | 16); }
        ship = Shipyard.assemble(l, all, c, Vessel.Kind.CREWED); if (ship == null) throw new IllegalStateException("not assembled"); ship.owner = me.getUUID(); ship.ownerName = "Captain"; Shipyard.afloat(l, ship, start); if (course != 0) turn();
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
        String name = System.getProperty("endlessocean.film"); int far = Integer.getInteger("endlessocean.filmfar", 16); if (name.equals("scout")) { on(Stage::scout); return; } shot = Shots.of(name); course = Math.toRadians(shot.course()); say("take " + name + ", view " + far);
        Minecraft mc = Minecraft.getInstance(); mc.submit(() -> { mc.options.pauseOnLostFocus = false; mc.options.renderDistance().set(far); mc.options.hideGui = true; mc.setScreen(null); }).join();
        on(() -> { EOConfig.WIND_SHIFT.set(0.0); EOConfig.HELM_VIEW.set(false); CrewConfig.ENEMIES.set(false); ShipPhysics.waits = false; var r = srv.getGameRules(); for (var k : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_MOBGRIEFING)) r.getRule(k).set(false, srv); l.setWeatherParameters(12000, 0, false, false); l.setDayTime(shot.daytime()); sea(shot.waves());
            me.setGameMode(GameType.CREATIVE); me.setInvulnerable(true); me.getInventory().clearContent(); me.getAbilities().flying = true; me.onUpdateAbilities(); });
        for (; tried < 8; tried++) {
            on(() -> { lane(Integer.getInteger("endlessocean.filmside", 1), 70, 230); me.teleportTo(l, start.x, 90, start.z, (float) -Math.toDegrees(course), 20); });
            long t0 = System.currentTimeMillis(); int r = far + 1, there = 0, all = (2 * r - 3) * (2 * r - 3); while (System.currentTimeMillis() - t0 < 1500_000) { ticks(20); there = get(() -> { int n = 0; ChunkPos c = me.chunkPosition(); for (int x = 2 - r; x < r - 1; x++) for (int z = 2 - r; z < r - 1; z++) if (l.getChunkSource().getChunkNow(c.x + x, c.z + z) != null) n++; return n; }); if (there >= all) break; } say("chunks " + there + " of " + all + " after " + (System.currentTimeMillis() - t0) / 1000 + " s"); if (SITE != null || !get(Stage::ruin)) break;
        }
        on(Stage::launch); ticks(40); moored = true; on(Stage::trim); if (shot.reef() && !Shot.without("reef")) on(Stage::reef); on(() -> { List<Entity> loose = new ArrayList<>(); l.getAllEntities().forEach(loose::add); for (Entity e : loose) if (e instanceof net.minecraft.world.entity.item.ItemEntity || e instanceof Mob) e.discard(); /* stray fish look out of the troughs as specks */ });
        BlockPos w = on(plan.posts().helm()), at = on(plan.posts().helmStand()); on(() -> { me.setGameMode(GameType.ADVENTURE); me.getAbilities().flying = false; me.onUpdateAbilities(); ShipSpots.put(me, ship.sub(l), at.getBottomCenter()); }); ticks(40);
        for (int i = 0; i < 20 && !get(() -> ShipControl.operate(me, w)); i++) ticks(10); ticks(20); say("captain at the wheel: " + get(() -> ShipControl.operator(l, w) == me)); on(() -> sails(true));
        mc.submit(() -> Shot.gaze(mc, 0)).join(); ticks(10);
        if (shot.hands() > 0) { String[] k = {"japanese_samurai", "viking_berserker", "roman_legionary", "guandao_warrior", "aztec_warrior", "egyptian_archer"}; String[] c = new String[Math.min(shot.hands(), 12)]; for (int i = 0; i < c.length; i++) c[i] = k[i % k.length]; on(() -> crew(c)); ticks(120); say("hands on deck: " + get(() -> Crews.hands(ship.id).size()) + " of " + c.length + ", berths " + get(() -> Crews.berths(l, ship))); }
        on(() -> { for (ServerPlayer p : l.players()) say("player " + p.getClass().getSimpleName() + " " + p.getScoreboardName() + " raw " + p.getX() + " " + p.getY() + " " + p.getZ()); for (Mob m : Crews.hands(ship.id)) { say(m.getType().toShortString() + " raw " + m.getX() + " " + m.getY() + " " + m.getZ()); if (m instanceof OwnableEntity o && o.getOwner() != null) say("  its owner " + o.getOwner().getClass().getSimpleName() + " raw " + o.getOwner().getX() + " " + o.getOwner().getY() + " " + o.getOwner().getZ()); } });
        shot.ship = ship.id; on(() -> shot.set()); ticks(100); say("ship at " + ship.at + " yaw " + ship.yaw + ", moving " + ship.motion.vx + " " + ship.motion.vz);
        Reel.roll(shot); while (Reel.done == null) Thread.sleep(50); say("hands in the end: " + get(() -> { StringBuilder b = new StringBuilder(); for (Mob m : Crews.hands(ship.id)) b.append(m.getType().toShortString()).append(' ').append(Crews.duty(m)).append(", "); return b + ""; }));
    }
}
