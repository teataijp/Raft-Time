package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.File;
import java.util.*;
import java.util.function.Supplier;

/**
 * Stages for one real client in the automated run (-Dendlessocean.scenes=all or a list): places ships, moves the camera, asks
 * for pictures and checks how a player fares on a moving deck. The script runs on its own thread and does everything to the
 * world through the server's queue, so it can simply wait.
 */
public final class ClientDemo {
    private ClientDemo() {}
    private static MinecraftServer srv; private static ServerLevel l; private static volatile long ticks; private static ServerPlayer me; private static Vec3 sea; private static int berths, failed, checks;
    private static final String SCENES = System.getProperty("endlessocean.scenes", "all"), PICTURES = System.getProperty("endlessocean.pictures", "client/screenshots");
    /** Milliseconds each server tick takes longer, to see how a client fares with an overloaded server. */
    private static volatile int lag;
    private interface Job { void run() throws Exception; }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        ticks++; if (lag != 0) try { Thread.sleep(lag > 0 ? lag : 45 + (long) (Math.random() * 70)); } catch (InterruptedException x) { lag = 0; } if (srv != null) return;
        srv = e.getServer(); l = srv.overworld(); Thread t = new Thread(ClientDemo::script, "client demo"); t.setDaemon(true); t.start();
    }

    // ---------------------------------------------------------------- tools of the script

    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void say(String s) { System.out.println("[DEMO] " + s); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    private static String f(Vec3 v) { return v == null ? "-" : f(v.x) + " " + f(v.y) + " " + f(v.z); }
    /** Runs on the server thread and waits for the answer. */
    private static <T> T get(Supplier<T> s) { return srv.submit(s).join(); }
    private static void on(Runnable r) { srv.submit(r).join(); }
    private static void ticks(int n) throws InterruptedException { long until = ticks + n; while (ticks < until) Thread.sleep(5); }
    private static void order(String s) { on(() -> { me = srv.getPlayerList().getPlayers().stream().findFirst().orElse(null); if (me != null) me.sendSystemMessage(Component.literal(ClientTest.MARK + s)); }); }
    /** Takes a picture once the chunks in sight are drawn, at most settle seconds from now, and waits for the file. */
    private static void shot(String name, int settle) throws InterruptedException {
        File f = new File(PICTURES, name + ".png"); order("shot " + name + (settle > 0 ? " " + settle : "")); long until = System.currentTimeMillis() + settle * 1000L + 40000;
        while (!f.exists() && System.currentTimeMillis() < until) Thread.sleep(20); if (!f.exists()) check("picture " + name, false, "never came");
    }
    /** Waits until this slow machine has built the chunks in sight, ships included: new pieces are built in the order they came. */
    private static int waits;
    private static void quiet(int most) throws InterruptedException {
        ticks(20); String n = "wait" + waits++; File f = new File(PICTURES, n + ".ok"); f.getParentFile().mkdirs(); order("wait " + n + " " + most); long until = System.currentTimeMillis() + most * 1000L + 30000;
        while (!f.exists() && System.currentTimeMillis() < until) Thread.sleep(20);
    }
    private static void scene(String name, Job j) {
        if (!SCENES.equals("all") && !List.of(SCENES.split(",")).contains(name)) return; say("scene " + name); long t0 = System.currentTimeMillis();
        try { j.run(); } catch (Throwable t) { check("scene " + name, false, "threw " + t); t.printStackTrace(); }
        try { for (String k : new String[]{"use", "attack", "forward", "back", "left", "right", "jump", "sneak"}) order("key " + k + " 0"); order("trace 0"); order("free"); order("cam FIRST_PERSON"); order("hud 0"); order("far 7"); order("fov 70"); order("pace 0"); on(() -> { calm(); for (Vessel v : List.copyOf(Fleet.of(l).all())) remove(v); }); ticks(20); } catch (Exception e) { say("clean-up " + e); }
        say("scene " + name + " took " + (System.currentTimeMillis() - t0) / 1000 + " s, " + Fleet.of(l).all().size() + " ships left");
    }

    /** The riddle of every trial on its own island, from the eyes of a player four blocks away. */
    private static void signs() throws InterruptedException {
        for (String key : com.raftime.endlessocean.temple.Temples.KEYS) {
            var isle = get(() -> com.raftime.endlessocean.temple.Temples.nearest(l, BlockPos.ZERO, key)); if (isle == null) { check("sign " + key, false, "no island"); continue; } com.raftime.endlessocean.isles.Isle.Place q = null; for (var p : isle.places()) if (p.arg().startsWith("sign:") && p.arg().endsWith(".trial")) q = p; if (q == null) { check("sign " + key, false, "no riddle"); continue; }
            var p = q; int[] w = com.raftime.endlessocean.isles.build.Sight.WAY[com.raftime.endlessocean.isles.build.Sight.way((int) p.r())]; Vec3 at = Vec3.atCenterOf(p.pos()), eye = new Vec3(at.x + w[0] * 4, p.pos().getY() + 1.62, at.z + w[1] * 4), d = at.subtract(eye);
            order("free"); on(() -> { me.setGameMode(GameType.CREATIVE); me.getAbilities().flying = true; me.onUpdateAbilities(); me.teleportTo(l, eye.x, eye.y - 1.62, eye.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()))); }); order("hud 0"); ticks(120); quiet(90);
            String s = get(() -> { var t = com.raftime.endlessocean.temple.Temples.open(l, isle); return t == null ? "asleep" : t.inscriptions().unread(p); }); check("sign " + key, s.isEmpty(), s + " at " + p.pos()); shot("sign_" + key, 20);
        }
    }
    private static void spectate() { on(() -> { ShipControl.leave(me); me.setGameMode(GameType.SPECTATOR); }); order("hud 0"); }
    /** A camera that stands still in the world. */
    private static void stand(ServerLevel w, Vec3 eye, Vec3 at) {
        order("free"); on(() -> { me.setGameMode(GameType.SPECTATOR); Vec3 d = at.subtract(eye); me.teleportTo(w, eye.x, eye.y - 1.62, eye.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()))); });
    }
    /** A camera that keeps its place beside a ship: starboard, up, ahead of the core. */
    private static void follow(Vessel v, double s, double u, double a, double ts, double tu, double ta) {
        on(() -> { me.setGameMode(GameType.SPECTATOR); if (me.position().distanceTo(v.at) > 60) me.teleportTo(l, v.at.x, v.at.y + 25, v.at.z, 0, 30); }); order("follow " + v.id + " " + f(s) + " " + f(u) + " " + f(a) + " " + f(ts) + " " + f(tu) + " " + f(ta));
    }
    private static void aboard(Vessel v, double x, double y, double z, GameType g) throws InterruptedException {
        order("free"); on(() -> { me.setGameMode(g); me.getAbilities().flying = false; me.onUpdateAbilities(); me.setYRot((float) -Math.toDegrees(v.yaw)); me.setXRot(8); ShipSpots.put(me, v.sub(l), new Vec3(v.core.getX() + 0.5 + x, v.core.getY() + y, v.core.getZ() + 0.5 + z)); }); ticks(30);
    }
    private static void hold(ItemStack s) { on(() -> { me.getInventory().clearContent(); me.setItemInHand(InteractionHand.MAIN_HAND, s); }); }

    // ---------------------------------------------------------------- weather

    private static void calm() { SeaData d = SeaData.get(srv); if (d.stormStart >= 0) Weather.end(d, l.random); d.nextStorm = Long.MAX_VALUE / 2; sea(0, 0.4); l.setDayTime(3500); }
    private static void storm(double height) { SeaData d = SeaData.get(srv); Weather.begin(d, l.random); d.stormHeight = height; d.rogueAt = -1; d.activeTicks += EOConfig.STORM_RAMP.get() * 20L; d.stormPeak = 4000; sea(0.9, height); }
    private static void sea(double storm, double height) { WaveState w = Ocean.of(l).state.copy(); w.storm = storm; w.waveHeight = height; w.rogueActive = false; Ocean.of(l).state = w; }

    // ---------------------------------------------------------------- ships

    private static BlockPos on(Vessel v, int x, int y, int z) { return v.core.offset(x, y, z); }
    private static void set(Vessel v, int x, int y, int z, BlockState s) { l.setBlock(on(v, x, y, z), s, 3); }
    private static void mast(Vessel v, SailBlock b, int x, int y, int z) { for (int i = 0; i < b.size.height; i++) set(v, x, y + i, z, b.defaultBlockState().setValue(SailBlock.FACING, Direction.SOUTH).setValue(SailBlock.PART, i)); }
    static void sails(ServerLevel l, Vessel v, boolean open) { for (BlockPos p : List.copyOf(v.sails)) if (l.getBlockEntity(p) instanceof SailBlockEntity s) s.setOpen(open); }
    private static void remove(Vessel v) { ServerSubLevel s = v.sub(l); Fleet.of(l).close(l, v); if (s == null) return; var b = s.getPlot().getBoundingBox(); if (b == null) return;
        // quietly: breaking a thousand blocks at once would drown the sound engine and litter the sea
        for (BlockPos p : BlockPos.betweenClosedStream(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).map(BlockPos::immutable).filter(p -> !l.getBlockState(p).isAir()).toList()) { net.minecraft.world.Clearable.tryClear(l.getBlockEntity(p)); l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16 | 32); } Shipyard.discard(l, s); }

    /** Half the width of a hull this far along, from the stern (0) to the bow (1). */
    private static double half(double u, double wide) { return wide * (u < 0.15 ? 0.72 + u * 1.87 : u < 0.6 ? 1 : Math.sqrt(Math.max(0, 1 - Math.pow((u - 0.6) / 0.44, 2)))); }
    /** A ship such as a player would build: pointed bow, spruce sides, an oak deck with a hatch over the hold. Bow to the south, the core in the bottom; deck 0 leaves the hold open. */
    static Vessel boat(ServerLevel l, ServerPlayer owner, Vec3 at, int len, int wide, int walls, boolean deck) {
        BlockPos c = BlockPos.containing(at.x, 170, at.z); Map<BlockPos, BlockState> all = new LinkedHashMap<>(); int z0 = -(len / 2); Set<Long> in = new HashSet<>();
        for (int z = 0; z < len; z++) { int h = (int) Math.round(half((z + 0.5) / len, wide / 2.0) - 0.5); for (int x = -h; x <= h; x++) in.add(BlockPos.asLong(x, 0, z0 + z)); }
        for (long k : in) {
            BlockPos p = BlockPos.of(k); boolean edge = false; for (Direction d : Direction.Plane.HORIZONTAL) edge |= !in.contains(p.relative(d).asLong());
            all.put(c.offset(p), (edge && walls > 0 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS).defaultBlockState());
            for (int y = 1; y <= walls; y++) if (edge) all.put(c.offset(p.getX(), y, p.getZ()), (y == walls ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS).defaultBlockState());
            if (deck && !edge && !(Math.abs(p.getX()) <= 1 && Math.abs(p.getZ()) <= 1)) all.put(c.offset(p.getX(), walls - 1, p.getZ()), Blocks.OAK_PLANKS.defaultBlockState());
        }
        all.put(c, Reg.RAFT_CORE.get().defaultBlockState().setValue(RaftCoreBlock.FACING, Direction.SOUTH));
        all.forEach((p, s) -> l.setBlock(p, s, 2 | 16)); Vessel v = Shipyard.assemble(l, all.keySet(), c, Vessel.Kind.CREWED); if (v == null) throw new IllegalStateException("not assembled");
        if (owner != null) { v.owner = owner.getUUID(); v.ownerName = owner.getGameProfile().getName(); } Shipyard.afloat(l, v, new Vec3(at.x, 63, at.z));
        l.setBlock(v.core.offset(0, Math.min(1, walls), z0 - 1), Reg.RUDDER.get().defaultBlockState().setValue(RudderBlock.FACING, Direction.SOUTH), 3); return v;
    }
    /** The four sizes the owner asked to see, each with the sail that suits it. */
    private static Vessel size(int k, Vec3 at) throws InterruptedException {
        Vessel v = get(() -> switch (k) { case 0 -> boat(l, me, at, 7, 5, 0, false); case 1 -> boat(l, me, at, 15, 7, 3, true); case 2 -> boat(l, me, at, 27, 11, 5, true); default -> boat(l, me, at, 48, 17, 8, true); }); ticks(5);
        on(() -> {
            int d = new int[]{1, 3, 5, 8}[k]; // the first block above the deck
            switch (k) {
                case 0 -> mast(v, Reg.SAIL.get(), 0, d, 1);
                case 1 -> { mast(v, Reg.MEDIUM_SAIL.get(), 0, d, 3); set(v, 0, d, -5, wheel()); set(v, -3, d + 1, 0, winch()); }
                case 2 -> { mast(v, Reg.LARGE_SAIL.get(), 0, d, 6); mast(v, Reg.LARGE_SAIL.get(), 0, d, -5); set(v, 0, d, -11, wheel()); set(v, -5, d + 1, 0, winch()); for (int z = -2; z <= 2; z += 4) { set(v, 5, d, z, Blocks.AIR.defaultBlockState()); set(v, -5, d, z, Blocks.AIR.defaultBlockState()); set(v, 4, d, z, Reg.CANNON.get().defaultBlockState().setValue(WeaponBlock.FACING, Direction.EAST)); set(v, -4, d, z, Reg.BALLISTA.get().defaultBlockState().setValue(WeaponBlock.FACING, Direction.WEST)); } }
                default -> { for (int z : new int[]{-16, -4, 10}) mast(v, Reg.GRAND_SAIL.get(), 0, d, z); set(v, 0, d, -21, wheel()); set(v, -8, d + 1, 0, winch()); for (int z = -10; z <= 6; z += 4) { set(v, 8, d, z, Blocks.AIR.defaultBlockState()); set(v, -8, d, z, Blocks.AIR.defaultBlockState()); set(v, 7, d, z, Reg.CANNON.get().defaultBlockState().setValue(WeaponBlock.FACING, Direction.EAST)); set(v, -7, d, z, Reg.CANNON.get().defaultBlockState().setValue(WeaponBlock.FACING, Direction.WEST)); } }
            }
        });
        ticks(90); quiet(60); return v; // an unmanned ship furls its sails once; from now on they stay as they are set
    }
    static BlockState wheel() { return Reg.WHEEL.get().defaultBlockState().setValue(ShipWheelBlock.FACING, Direction.SOUTH); }
    static BlockState winch() { return Reg.ANCHOR_WINCH.get().defaultBlockState().setValue(AnchorWinchBlock.FACING, Direction.WEST); }
    /** A fresh piece of open sea for each ship, with its chunks loaded. */
    private static Vec3 berth(int apart) throws InterruptedException { Vec3 p = sea.add((berths++ % 3 - 1) * apart, 0, 0); stand(l, p.add(0, 20, -30), p); ticks(100); quiet(90); return p; }
    public static Vec3 openSea(ServerLevel l) {
        Atlas a = Isles.of(l);
        for (int r = 500; r < 8000; r += 100) for (int k = 0; k < 24; k++) {
            int x = (int) (Math.cos(k * .2618) * r), z = (int) (Math.sin(k * .2618) * r); if (Ocean.chart(l, x, z + 200, 600).length > 0) continue;
            boolean deep = true; for (int q = -100; q <= 400 && deep; q += 20) for (int w = -160; w <= 160 && deep; w += 40) deep = a.ground(x + w, z + q) < 50;
            if (deep) return new Vec3(x, 63, z);
        }
        throw new IllegalStateException("no open sea");
    }

    // ---------------------------------------------------------------- the script

    private static void script() {
        try {
            if (List.of(SCENES.split(",")).stream().anyMatch(n -> n.startsWith("sail") || n.equals("upgrades"))) ready();
            long t0 = System.currentTimeMillis(); while (srv.getPlayerList().getPlayers().isEmpty()) { if (System.currentTimeMillis() - t0 > 600_000) { check("a client joins", false, "nobody came in ten minutes"); return; } Thread.sleep(200); }
            me = srv.getPlayerList().getPlayers().get(0); check("a client joins", true, me.getGameProfile().getName() + " at " + f(me.position()) + " after " + (System.currentTimeMillis() - t0) / 1000 + " s");
            if (SCENES.equals("intro")) { intro(); return; }
            on(() -> { srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, srv); srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv); me.setInvulnerable(true); calm(); EOConfig.WIND_SHIFT.set(0.0); });
            ticks(200); on(() -> sea = openSea(l)); say("open sea at " + f(sea)); order("far 7");
            scene("bay", ClientDemo::bay); scene("signs", ClientDemo::signs); scene("hang", ClientDemo::hang); scene("fleet", ClientDemo::fleet); scene("swatch", ClientDemo::swatch); scene("autumn", ClientDemo::autumn); scene("anchor", ClientDemo::anchor); scene("flood", ClientDemo::flood);
            scene("storm", ClientDemo::storm); scene("hands", ClientDemo::hands); scene("deck", ClientDemo::deck); scene("respawn", ClientDemo::respawned); scene("lag", ClientDemo::lagging); scene("sound", ClientDemo::sound); scene("nether", ClientDemo::nether); scene("crew", ClientDemo::crew); scene("temples", ClientDemo::temples); scene("guardian", ClientDemo::guardian); scene("water", ClientDemo::water); scene("hulls", ClientDemo::hulls); scene("still", ClientDemo::still); scene("night", ClientDemo::night); scene("port", ClientDemo::port); scene("echoes", ClientDemo::echoes); scene("skills", ClientDemo::skills); scene("crate", ClientDemo::crate); scene("grapple", ClientDemo::grapple); scene("helm_raft", () -> helm(0)); scene("helm_sloop", () -> helm(1)); scene("helm_grand", () -> helm(2)); scene("helm_sails", ClientDemo::sailing); scene("helm_cliff", ClientDemo::cliffs); scene("orders", ClientDemo::orders); scene("mates", ClientDemo::mates); scene("gaze", ClientDemo::gaze); scene("ourcrew", ClientDemo::ourCrew); scene("upgrades", ClientDemo::upgrades); scene("people", ClientDemo::people); scene("village", ClientDemo::village); scene("helm_smooth", ClientDemo::smooth); scene("music", ClientDemo::music); scene("musicpause", ClientDemo::musicPause); scene("pirates", ClientDemo::pirates);
        } catch (Throwable t) { check("script", false, t + ""); t.printStackTrace(); }
        finally { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.execute(() -> srv.halt(false)); }
    }

    /** The opening film: at the first join, by itself; then once more without its own sound, to hear that the game is silent; then skipped with a real key. See IntroLook. */
    private static void intro() throws Exception {
        long t0 = System.nanoTime(); check("the film is offered at the first join", get(() -> com.raftime.endlessocean.session.Intro.watching(me)), ""); while (get(() -> com.raftime.endlessocean.session.Intro.watching(me)) && System.nanoTime() - t0 < 400e9) Thread.sleep(100);
        double s = (System.nanoTime() - t0) / 1e9; check("and is over by itself", s > 80 && s < 300, String.format(Locale.ROOT, "%.0f s with loading", s)); ticks(60); shot("intro_after", 0);
        for (int k = 0; k < 2; k++) { int n = k; order("opening mute " + (n == 0 ? 1 : 0)); ticks(20); on(() -> com.raftime.endlessocean.session.Intro.show(me)); Thread.sleep(n == 0 ? 25000 : 12000); order("opening space 1"); Thread.sleep(3000); order("opening space 0"); t0 = System.nanoTime(); while (get(() -> com.raftime.endlessocean.session.Intro.watching(me)) && System.nanoTime() - t0 < 60e9) Thread.sleep(50); check("skipped with Space held, round " + (n + 1), (System.nanoTime() - t0) / 1e9 < 14, String.format(Locale.ROOT, "%.1f s after the key was let go", (System.nanoTime() - t0) / 1e9)); ticks(100); }
        // a film that cannot be played: the world comes at once
        order("opening mute 0"); order("opening broken 1"); ticks(20); on(() -> com.raftime.endlessocean.session.Intro.show(me)); t0 = System.nanoTime(); Thread.sleep(500); while (get(() -> com.raftime.endlessocean.session.Intro.watching(me)) && System.nanoTime() - t0 < 60e9) Thread.sleep(50);
        check("a film that cannot be played gives way at once", (System.nanoTime() - t0) / 1e9 < 14, String.format(Locale.ROOT, "%.1f s", (System.nanoTime() - t0) / 1e9)); order("opening broken 0"); ticks(100);
        order("opening done"); ticks(40); shot("intro_end", 0);
    }

    /** The enemy ships: each alone, from the bow, the side and the stern, on deck and below, at two levels, in calm and in a storm; then the three together. */
    private static void enemies() throws Exception {
        EnemyYard.Type[] all = EnemyYard.Type.values(); Vec3 at = berth(0);
        for (int k = 0; k < 2; k++) for (int i = 0; i < 3; i++) {
            int level = k == 0 ? 2 : 14, seed = 7 + i * 4 + k; EnemyYard.Type t = all[i]; String m = "enemy_" + (k == 0 ? "low_" : "high_") + t.name().toLowerCase(Locale.ROOT); double big = i == 2 ? .62 : 1; stand(l, at.add(0, 20, -50), at); ticks(100); quiet(90);
            on(ClientDemo::calm); Vessel q = get(() -> EnemyYard.build(l, at, t, level, seed)); check(m + " is built", q != null, ""); if (q == null) continue; ticks(10);
            follow(q, 24 * big, 9 * big, 34 * big, 0, 7, 0); ticks(60); quiet(90); posed(m + "_bow", q); follow(q, 34 * big, 7 * big, 0, 0, 7 * big, 0); ticks(30); quiet(40); posed(m + "_side", q); follow(q, -16 * big, 13 * big, -36 * big, 0, 7, 0); ticks(30); quiet(40); posed(m + "_stern", q);
            BlockPos h = EnemyYard.posts(q).captain(); aboard(q, h.getX() - q.core.getX(), h.getY() - q.core.getY(), h.getZ() - q.core.getZ(), GameType.ADVENTURE); order("look " + f(-Math.toDegrees(q.yaw)) + " 18"); ticks(10); shot(m + "_deck", 0);
            aboard(q, 0, i == 2 ? 1 : 2, i == 2 ? 4 : 7, GameType.ADVENTURE); order("look " + f(180 - Math.toDegrees(q.yaw)) + " 8"); ticks(10); shot(m + "_hold", 0); spectate();
            check(m + " has lost nothing on the way", q.lost == 0 && q.damage.isEmpty() && q.water < 1, "struck " + q.struckTimes + ", lost " + f(q.lost) + ", " + q.damage.size() + " damaged");
            if (k == 1) {
                on(() -> storm(9)); ticks(120); follow(q, 32 * big, 8, 24 * big, 0, 7, 0); ticks(40); posed("enemy_storm_" + t.name().toLowerCase(Locale.ROOT), q); check(t + " rides the storm", !q.sinking && q.flooded() < .5, f(Math.toDegrees(q.motion.tilt)) + " degrees, sails open " + q.sailPower());
                if (i == 1) { on(() -> { calm(); l.setDayTime(12800); }); ticks(100); follow(q, -18, 10, -34, 0, 6, 0); ticks(40); posed("enemy_dusk", q); }
            }
            on(() -> Shipyard.dissolve(l, q)); ticks(20);
        }
        on(ClientDemo::calm); stand(l, at.add(0, 20, -50), at); ticks(150); quiet(90); Vessel[] v = new Vessel[3]; int[] off = {-46, 0, 36}; on(() -> { for (int i = 0; i < 3; i++) v[i] = EnemyYard.build(l, at.add(off[i], 0, i * 5), all[i], 6, 20 + i); }); ticks(10);
        follow(v[1], -58, 17, 54, 0, 7, 0); ticks(50); quiet(60); posed("enemy_fleet_bow", v); follow(v[1], 50, 26, -58, 0, 5, 0); ticks(40); quiet(40); posed("enemy_fleet_stern", v); on(() -> { for (Vessel q : v) Shipyard.dissolve(l, q); });
    }
    /** A picture under full sail, without letting them sail out of the loaded world while the camera gets ready. */
    private static void posed(String name, Vessel... all) throws InterruptedException { on(() -> { for (Vessel q : all) sails(l, q, true); }); ticks(25); shot(name, 0); on(() -> { for (Vessel q : all) sails(l, q, false); }); } // no hand on her speed: a sudden stop counts as running into something

    /** Our Echoes in the game: each as on the design sheet; the first one named also from behind, walking, fighting and in the mod's own window. */
    private static void echoes() throws Exception {
        String[] who = System.getProperty("endlessocean.echoes.who", "lucerne_hale").split(","); if (who[0].equals("all")) who = com.raftime.endlessocean.echo.Cast.ALL.stream().map(com.raftime.endlessocean.echo.Cast.Hero::id).toArray(String[]::new);
        Vec3 c = sea.add(0, 100, 0); BlockPos b = BlockPos.containing(c); stand(l, c.add(0, 6, 8), c); ticks(60); on(() -> { calm(); fill(b.getX() - 12, b.getY() - 1, b.getZ() - 12, b.getX() + 12, b.getY() - 1, b.getZ() + 12, Blocks.SMOOTH_STONE.defaultBlockState()); l.setDayTime(5000); }); order("hud 0"); boolean first = true; for (int i = 0; i < 200 && !get(() -> l.isPositionEntityTicking(b)); i++) ticks(10); ticks(60); quiet(90);
        for (String id : who) {
            on(() -> { me.setGameMode(GameType.CREATIVE); me.getAbilities().flying = true; me.onUpdateAbilities(); me.teleportTo(l, c.x, c.y + 1, c.z + 5, 180, 0); }); ticks(10); ItemStack box = get(() -> EchoTest.box(id)); String said = get(() -> { me.setItemInHand(InteractionHand.MAIN_HAND, box); return com.raftime.endlessocean.crew.Echoes.plain(me, box); });
            net.minecraft.world.entity.Mob m = get(() -> { for (var e : l.getAllEntities()) if (e instanceof com.raftime.endlessocean.echo.Performer q && q.who().equals(id) && e instanceof net.minecraft.world.entity.Mob x && x.isAlive()) return x; return null; }); check(id + " comes", m != null, said); if (m == null) { on(() -> EchoTest.dismiss(l, box)); continue; }
            on(() -> { m.setNoAi(true); m.moveTo(c.x, c.y, c.z, 0, 0); m.setYBodyRot(0); m.setYHeadRot(0); }); stand(l, c.add(1.1, 1.5, 3.1), c.add(0, 1.12, 0)); ticks(30); shot("echo_" + id, 0);
            if (Boolean.getBoolean("endlessocean.echoes.work")) labour(l, c, m, id); else if (Boolean.getBoolean("endlessocean.echoes.skills")) deed(l, c, m, id);
            else if (first) {
                first = false; stand(l, c.add(-1.4, 1.8, -3.2), c.add(0, 1.1, 0)); ticks(15); shot("echo_" + id + "_back", 0); stand(l, c.add(4.4, 1.6, 0.6), c.add(0, 1, 0.6)); ticks(10);
                for (int i = 0; i < 3; i++) { on(() -> { m.setPos(c.x, c.y, c.z - 1); }); for (int k = 0; k < 14 + i * 3; k++) { on(() -> m.setPos(m.getX(), c.y, m.getZ() + 0.14)); ticks(1); } shot("echo_" + id + "_walk_" + i, 0); }
                on(() -> m.moveTo(c.x, c.y, c.z, 0, 0)); stand(l, c.add(2.6, 1.7, 2.6), c.add(0, 1, 0.4)); ticks(15);
                for (String s : List.of("aim", "swing", "slam", "thrust", "raise", "spin")) for (int i = 1; i < 4; i++) { int at = i; on(() -> ((com.raftime.endlessocean.skill.Caster) m).act(s, 200)); ticks(at * 50); shot("echo_" + id + "_" + s + "_" + i, 0); ticks(210 - at * 50); }
                // the skill itself, against somebody who can take it
                net.minecraft.world.entity.Mob foe = get(() -> { var z = net.minecraft.world.entity.EntityType.HUSK.create(l); z.moveTo(c.x, c.y, c.z + 9, 180, 0); z.setNoAi(true); z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400); z.setHealth(400); l.addFreshEntity(z); return z; });
                stand(l, c.add(6.5, 3, 3), c.add(0, 1, 4)); ticks(20); on(() -> { m.setNoAi(false); me.setLastHurtMob(foe); com.raftime.endlessocean.skill.Skills.use((com.raftime.endlessocean.skill.Caster) m, foe); }); for (int i = 0; i < 8; i++) { ticks(5); shot("echo_" + id + "_skill_" + i, 0); }
                check("the skill hurts its target", foe.getHealth() < 400, foe.getHealth() + ""); on(() -> { foe.discard(); m.setNoAi(true); });
                order("free"); on(() -> { me.setGameMode(GameType.CREATIVE); me.teleportTo(l, c.x, c.y, c.z + 4, 180, 10); }); order("screens 1"); ticks(10); on(() -> { me.setShiftKeyDown(false); box.use(l, me, InteractionHand.MAIN_HAND); }); ticks(30); shot("echo_" + id + "_window", 0); on(() -> me.closeContainer()); order("close"); order("screens 0"); ticks(10);
            }
            on(() -> EchoTest.dismiss(l, box)); ticks(5);
        }
        // twelve at once, walking about, and the same place without them
        List<net.minecraft.world.entity.Mob> many = new ArrayList<>(); stand(l, c.add(0, 3.2, 9), c.add(0, 0.8, 0)); ticks(40); order("echoes before"); ticks(100); order("echoes without");
        on(() -> { var all = com.raftime.endlessocean.echo.Cast.ALL; for (int i = 0; i < 12; i++) { var m = com.raftime.endlessocean.echo.Heroes.stray(l, all.get(i * 5 + 1).id(), me.getUUID()); m.setNoAi(true); m.moveTo(c.x - 5 + i % 6 * 2, c.y, c.z - 1 + i / 6 * 2.4, 0, 0); m.setYBodyRot(0); m.setYHeadRot(0); l.addFreshEntity(m); many.add(m); } }); ticks(60); order("echoes warm"); ticks(100); order("echoes twelve"); shot("echo_twelve", 0);
        on(() -> { l.setDayTime(18000); }); ticks(40); shot("echo_twelve_night", 0); on(() -> { many.forEach(net.minecraft.world.entity.Entity::discard); l.setDayTime(5000); });
    }

    /** The five postures of ship's work, each at two moments, the wheel and the gun with something to stand at. */
    private static void labour(ServerLevel l, Vec3 c, net.minecraft.world.entity.Mob m, String id) throws Exception {
        BlockPos b = BlockPos.containing(c).south(); stand(l, c.add(2.6, 1.5, 1.9), c.add(0, 0.95, 0.3)); ticks(10);
        for (String s : List.of("wheel", "fire", "mend", "haul", "lookout")) {
            on(() -> { l.setBlock(b, s.equals("wheel") ? Reg.WHEEL.get().defaultBlockState().setValue(ShipWheelBlock.FACING, net.minecraft.core.Direction.SOUTH) : s.equals("fire") ? Reg.CANNON.get().defaultBlockState() : s.equals("haul") ? Reg.SAIL.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 3); ((com.raftime.endlessocean.skill.Caster) m).act(s, s.equals("fire") ? 40 : 200); });
            ticks(s.equals("fire") ? 14 : 22); shot("work_" + id + "_" + s + "_0", 0); ticks(8); shot("work_" + id + "_" + s + "_1", 0); ticks(12);
        }
        on(() -> { l.setBlock(b, Blocks.AIR.defaultBlockState(), 3); ((com.raftime.endlessocean.skill.Caster) m).act("", 1); });
        // sitting in a boat, and in the water
        var boat = get(() -> { var q = new net.minecraft.world.entity.vehicle.Boat(l, c.x, c.y, c.z); l.addFreshEntity(q); m.startRiding(q, true); return q; }); ticks(20); shot("work_" + id + "_sit", 0); on(() -> { m.stopRiding(); boat.discard(); m.moveTo(c.x, c.y, c.z, 0, 0); });
        BlockPos g = BlockPos.containing(c).below(); on(() -> { for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y <= 2; y++) l.setBlock(g.offset(x, -y, z), y == 2 || Math.abs(x) == 2 || Math.abs(z) == 2 ? Blocks.GLASS.defaultBlockState() : Blocks.WATER.defaultBlockState(), 2 | 16); m.moveTo(c.x, c.y - 1.6, c.z, 0, 0); }); ticks(20); shot("work_" + id + "_swim_0", 0); ticks(6); shot("work_" + id + "_swim_1", 0);
        on(() -> { for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y <= 2; y++) l.setBlock(g.offset(x, -y, z), y == 0 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2 | 16); m.moveTo(c.x, c.y, c.z, 0, 0); });
    }
    /** The active skill of one of them, seen from the side, three moments. */
    private static void deed(ServerLevel l, Vec3 c, net.minecraft.world.entity.Mob m, String id) throws Exception {
        net.minecraft.world.entity.Mob foe = get(() -> { var z = net.minecraft.world.entity.EntityType.HUSK.create(l); z.moveTo(c.x + 3, c.y, c.z + 4, 180, 0); z.setNoAi(true); z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400); z.setHealth(400); l.addFreshEntity(z); return z; });
        stand(l, c.add(6, 3, 0.5), c.add(1.2, 1, 2)); ticks(15); on(() -> { m.setNoAi(false); m.setHealth(m.getMaxHealth() * 0.6f); me.setLastHurtMob(foe); com.raftime.endlessocean.skill.Skills.use((com.raftime.endlessocean.skill.Caster) m, foe); }); for (int i = 0; i < 3; i++) { ticks(7); shot("deed_" + id + "_" + i, 0); }
        on(() -> { foe.discard(); m.setNoAi(true); });
    }

    /** The Port Bench, its ledger, a ship that is called with the light over her, and the plates of a netherite hull. */
    private static void port() throws Exception {
        Isle i = Isles.of(l).start(); Atlas a = Isles.of(l); double out = i.radius() * 2; while (out > 0 && a.ground((int) (i.x + Math.cos(0.4) * out), (int) (i.z + Math.sin(0.4) * out)) < 63) out--; int bx = (int) (i.x + Math.cos(0.4) * (out - 4)), bz = (int) (i.z + Math.sin(0.4) * (out - 4));
        stand(l, new Vec3(bx, 80, bz), new Vec3(bx + 40, 63, bz + 20)); ticks(200); BlockPos b = get(() -> new BlockPos(bx, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz), bz));
        on(() -> { for (int x = -2; x <= 2; x++) for (int z = -2; z <= 3; z++) { l.setBlock(b.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3); for (int y = 0; y < 4; y++) l.setBlock(b.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3); } l.setBlock(b, Reg.PORT_BENCH.get().defaultBlockState(), 3); });
        Vec3 c = b.getCenter(); stand(l, c.add(0.9, 1.1, 1.5), c); ticks(60); quiet(60); stand(l, c.add(0.9, 1.1, 1.5), c); ticks(20); shot("port_bench_front", 0); stand(l, c.add(-1.5, 1, -1.3), c); ticks(30); shot("port_bench_back", 5);
        // a small fleet: one stored, one at sea in sight, one far away
        Vec3 near = new Vec3(i.x + Math.cos(0.4) * (i.radius() + 90), 63, i.z + Math.sin(0.4) * (i.radius() + 90)); Vessel sloop = get(() -> boat(l, me, near, 15, 7, 3, true)), brig = get(() -> boat(l, me, near.add(-10, 0, 45), 27, 11, 5, true)); ticks(5);
        on(() -> { mast(sloop, Reg.MEDIUM_SAIL.get(), 0, 3, 3); set(sloop, 0, 3, -5, wheel()); set(sloop, -3, 4, 0, winch()); mast(brig, Reg.LARGE_SAIL.get(), 0, 5, 6); mast(brig, Reg.LARGE_SAIL.get(), 0, 5, -5); set(brig, 0, 5, -11, wheel()); set(brig, -5, 6, 0, winch()); Fleet.rename(l, sloop, "Wren"); Fleet.rename(l, brig, "Perseverance"); Fittings.fit(l, brig, new ItemStack(Reg.NETHERITE_HULL.get())); ShipDurability.damage(l, on(sloop, 1, 0, 1), 30, ShipDurability.Cause.IMPACT); }); ticks(60);
        follow(brig, 16, 5, 4, 0, 2, 0); ticks(60); quiet(60); shot("port_plated", 0); follow(brig, 7, 1.5, 3, 4, 1, 0); ticks(40); shot("port_plated_near", 5);
        order("free"); on(() -> { me.setGameMode(GameType.CREATIVE); me.getAbilities().flying = false; me.onUpdateAbilities(); me.teleportTo(l, c.x, b.getY(), c.z + 1.4, 180, 35); me.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Reg.NETHERITE_HULL.get())); }); ticks(40); order("hud 1"); shot("port_hand_hull", 5); on(() -> me.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Reg.PORT_BENCH.get()))); ticks(20); shot("port_hand_bench", 5); on(() -> me.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        on(() -> l.getBlockState(b).useWithoutItem(l, me, new net.minecraft.world.phys.BlockHitResult(c, Direction.UP, b, false))); ticks(40); shot("port_ledger_sea", 0);
        Component no = get(() -> Port.order(me, b, sloop.id, false)); check("a client's ship is stored", no == null, no == null ? "" : no.getString()); ticks(60); on(() -> com.raftime.endlessocean.net.PortNet.show(me, b, false)); ticks(10); shot("port_ledger_stored", 0);
        no = get(() -> Port.order(me, b, sloop.id, true)); check("and called", no == null, no == null ? "" : no.getString()); ticks(6); shot("port_ledger_busy", 0); for (int k = 0; k < 400 && Port.busy(sloop.id); k++) ticks(5); ticks(20); shot("port_ledger_arrived", 0); on(() -> me.closeContainer()); order("close");
        Vessel back = get(() -> Fleet.find(srv, sloop.id)); check("she lies at a berth near by", back != null && back.at.distanceTo(c) < 400, back == null ? "gone" : f(back.at)); if (back == null) return;
        order("look " + f(-Math.toDegrees(Math.atan2(back.at.x - c.x, back.at.z - c.z))) + " 2"); ticks(20); quiet(60); shot("port_beam", 0); follow(back, 20, 9, -14, 0, 4, 2); ticks(60); quiet(60); shot("port_berth", 0);
    }

    private record Actor(net.minecraft.world.entity.Mob m, String kit) implements com.raftime.endlessocean.skill.Caster {
        public net.minecraft.world.entity.LivingEntity body() { return m; } public String kit() { return kit; } public int rank() { return 20; } public net.minecraft.world.entity.LivingEntity master() { return me; } public void act(String move, int ticks) {}
    }
    private static net.minecraft.world.entity.Mob man(Vessel v, net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> t, double x, double y, double z) {
        net.minecraft.world.entity.Mob m = t.create(l); m.goalSelector.removeAllGoals(g -> true); m.targetSelector.removeAllGoals(g -> true); m.setPersistenceRequired(); m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(150); m.setHealth(150); m.setSilent(true);
        Vec3 w = Ships.toWorld(v.sub(l).logicalPose(), new Vec3(v.core.getX() + 0.5 + x, v.core.getY() + y, v.core.getZ() + 0.5 + z)); m.moveTo(w.x, w.y, w.z, (float) -Math.toDegrees(v.yaw), 0); l.addFreshEntity(m); return m;
    }
    /** All sixty active skills on the deck of a ship, each at two moments with the world held still, then small signs and twelve at once. */
    private static void skills() throws Exception {
        Vec3 at = berth(0); Vessel v = get(() -> boat(l, me, at, 48, 17, 4, true)); ticks(60); follow(v, -8, 9, -1, 0, 5, 7); ticks(60); quiet(90); String only = System.getProperty("endlessocean.skills", ""); int seen = 0, casts = 0;
        for (var k : com.raftime.endlessocean.skill.Kit.all()) {
            if (!only.isEmpty() && !List.of(only.split(",")).contains(k.id)) continue; var s = k.skills.get(0); double len = 0, last = 0; for (var q : s.look()) { len = Math.max(len, q.num("at", 0) + q.num("t", .6f)); last = Math.max(last, q.num("at", 0)); }
            double far = Math.clamp(s.reach() * .7, 2.6, 8), t1 = Math.clamp(len * .3, .25, 1), t2 = last > t1 + .2 ? last + .2 : Math.min(len * .7, t1 + 1.5); List<net.minecraft.world.entity.Mob> all = new ArrayList<>(); Actor[] a = new Actor[1];
            on(() -> { a[0] = new Actor(man(v, net.minecraft.world.entity.EntityType.VINDICATOR, 0, 4, 3), k.id); all.add(a[0].m); all.add(man(v, net.minecraft.world.entity.EntityType.HUSK, 0, 4, 3 + far)); all.add(man(v, net.minecraft.world.entity.EntityType.HUSK, 2.5, 4, 4 + far)); }); ticks(8);
            boolean go = get(() -> { com.raftime.endlessocean.skill.Skills.use(a[0], all.get(1)); return com.raftime.endlessocean.skill.Skills.cooldown(a[0], 0) < 0.1; }); casts++; if (!go) say("refused " + k.id); ticks((int) (t1 * 20)); on(() -> srv.tickRateManager().setFrozen(true)); ticks(6); shot(String.format("skill_%02d_%s_1", k.number + 1, k.id), 0);
            on(() -> srv.tickRateManager().setFrozen(false)); ticks((int) ((t2 - t1) * 20)); on(() -> srv.tickRateManager().setFrozen(true)); ticks(6); shot(String.format("skill_%02d_%s_2", k.number + 1, k.id), 0); if (go) seen++; on(() -> srv.tickRateManager().setFrozen(false)); ticks((int) Math.max(4, (len - t2) * 20)); on(() -> { com.raftime.endlessocean.skill.Skills.gone(a[0]); all.forEach(net.minecraft.world.entity.Entity::discard); }); ticks(4);
        }
        check("every active skill was used aboard", seen == casts, seen + " of " + casts); if (!only.isEmpty()) return;
        // basic attacks, marks and things that circle, then a crowd
        String[] few = {"cass_orrery", "jory_flint", "selwyn_tarr", "finch_arbor", "wilder_moss", "caspar_bellweather", "corin_pell", "nim_saltwhistle", "lucerne_hale", "tilda_fray", "nerida_bloom", "elia_harrow"}; List<Actor> men = new ArrayList<>(); List<net.minecraft.world.entity.Mob> foes = new ArrayList<>();
        on(() -> { for (int i = 0; i < 12; i++) { men.add(new Actor(man(v, net.minecraft.world.entity.EntityType.VINDICATOR, i % 4 * 3 - 4.5, 4, i / 4 * -3 + 0.5), few[i])); foes.add(man(v, net.minecraft.world.entity.EntityType.HUSK, i % 6 * 2 - 5, 4, 4 + i / 6 * 3)); } }); follow(v, -11, 11, -9, 0, 4, 2); ticks(40);
        for (int n = 0; n < 60; n++) { int q = n; on(() -> { for (int i = 0; i < 12; i++) { foes.get(i).setHealth(150); com.raftime.endlessocean.skill.Skills.tick(men.get(i), foes.get(i)); if (q % 15 == i) com.raftime.endlessocean.skill.Skills.strike(men.get(i), foes.get(i)); } }); ticks(1); if (n == 20 || n == 40) { on(() -> srv.tickRateManager().setFrozen(true)); ticks(6); shot("skill_crowd_" + n, 0); on(() -> srv.tickRateManager().setFrozen(false)); } }
        on(() -> { men.forEach(m -> { com.raftime.endlessocean.skill.Skills.gone(m); m.m.discard(); }); foes.forEach(net.minecraft.world.entity.Entity::discard); });
    }

    private static void bay() throws Exception {
        order("far 10"); ticks(100); quiet(120); shot("bay_spawn", 0); Vec3 at = me.position(); order("hud 0");
        for (int i = 0; i < 4; i++) { int q = i; on(() -> me.connection.teleport(at.x, at.y, at.z, q * 90, 4)); ticks(10); shot("bay_beach_" + i, 10); }
        Isle i = Isles.of(l).start(); order("far 16"); double r = i.radius();
        for (int k = 0; k < 4; k++) { double a = k * Math.PI / 2 + 0.6; Vec3 e = new Vec3(i.x + Math.cos(a) * (r + 45), 70, i.z + Math.sin(a) * (r + 45)); stand(l, e, new Vec3(i.x, 74, i.z)); ticks(200); quiet(120); shot("bay_sea_" + k, 0); }
        stand(l, new Vec3(i.x + r * 1.1, 150, i.z + r * 1.1), new Vec3(i.x, 63, i.z)); ticks(200); quiet(120); shot("bay_air", 0);
    }

    private static void hang() throws Exception {
        Isle i = get(() -> Isles.of(l).near(0, 0, 9000).stream().filter(q -> q.type() == IsleType.HANGING_ISLES).min(Comparator.comparingDouble(q -> Math.hypot(q.x, q.z))).orElse(null)); check("there are Hanging Isles", i != null, i == null ? "" : i.x + " " + i.z); if (i == null) return;
        order("far 18"); double r = i.radius(); stand(l, new Vec3(i.x, 160, i.z), new Vec3(i.x + 50, 63, i.z)); ticks(900);
        for (int k = 0; k < 3; k++) { double a = k * 2.1 + 0.4; stand(l, new Vec3(i.x + Math.cos(a) * r * .95, 72, i.z + Math.sin(a) * r * .95), new Vec3(i.x, 100, i.z)); ticks(200); quiet(150); shot("hang_sea_" + k, 0); }
        stand(l, new Vec3(i.x + r * .9, 210, i.z + r * .7), new Vec3(i.x, 90, i.z)); ticks(200); quiet(150); shot("hang_air", 0);
        stand(l, new Vec3(i.x + 25, 68, i.z + 25), new Vec3(i.x - 30, 120, i.z - 20)); ticks(100); quiet(90); shot("hang_below", 0);
    }

    private static final String[] NAMES = {"small", "medium", "large", "grand"}; private static final double[] SPAN = {9, 17, 28, 46}, TALL = {4, 7, 11, 16};
    private static void fleet() throws Exception {
        for (int k = 0; k < 4; k++) {
            Vessel v = size(k, berth(0)); double s = SPAN[k], t = TALL[k];
            follow(v, s, t * .8, s * .9, 0, t * .8, 0); shot("ship_" + NAMES[k] + "_furled", 30);
            on(() -> sails(l, v, true)); ticks(110); say(NAMES[k] + " " + Ships.profile(v.sub(l)).blocks + " blocks, weight " + f(v.mass()) + ", sail " + v.sailPower());
            shot("ship_" + NAMES[k] + "_bow", 10); follow(v, -s, t * .5, -s * .5, 0, t * .8, 0); shot("ship_" + NAMES[k] + "_stern", 0); follow(v, s * 1.15, t * .6, 0, 0, t * .8, 0); ticks(100); shot("ship_" + NAMES[k] + "_side", 0);
            follow(v, s * .5, -3, s * .5, 0, 0, 0); shot("ship_" + NAMES[k] + "_below", 0); follow(v, 0, t * 2.6, -s * .7, 0, 0, 0); shot("ship_" + NAMES[k] + "_top", 0);
            if (k > 0) { follow(v, 0, new int[]{0, 3, 5, 8}[k] + 1.6, k == 1 ? -6 : k == 2 ? -12.4 : -22.4, 0, new int[]{0, 3, 5, 8}[k] + 2, 10); shot("ship_" + NAMES[k] + "_helm", 0); }
            on(() -> remove(v)); ticks(10);
        }
        // five open hulls side by side: the sea has to stay out of the four nearest
        Vec3 at = berth(0); List<Vessel> five = new ArrayList<>(); for (int i = 0; i < 5; i++) { int q = i; five.add(get(() -> boat(l, me, at.add((q - 2) * 11, 0, 0), 11, 7, 3, false))); ticks(10); } ticks(60); quiet(60);
        Vessel m = five.get(2); on(() -> sea(0.1, 1.2)); follow(m, 0, 16, -20, 0, 0, 1); ticks(60); shot("hulls_five", 20); follow(m, 0, 12, -3, 0, 0, 0); shot("hulls_near", 0); follow(m, 14, 4, -9, 6, 0, 0); shot("hulls_low", 0); follow(m, 0, 1.4, -2, 0, 1.2, 6); shot("hull_inside", 0);
        on(() -> { for (Vessel v : five) remove(v); });
    }

    /** The same view with the moving sea and with the game's own water. */
    private static void both(String n) throws InterruptedException { ticks(10); quiet(150); shot(n, 0); order("waves 0"); ticks(30); quiet(60); shot(n + "_vanilla", 0); order("waves 1"); ticks(30); quiet(60); }
    private static void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) { for (BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) l.setBlock(p, s, 3); }
    /** Does the moving sea look like water, and does it keep out of everything that is not open sea? */
    private static void water() throws Exception {
        Vec3 p = berth(0); int x = (int) p.x, z = (int) p.z; BlockState stone = Blocks.STONE.defaultBlockState(), wet = Blocks.WATER.defaultBlockState(); order("far 10"); ticks(60); quiet(120); order("waves 1");
        stand(l, p.add(0, 45, -60), p.add(0, 0, 20)); ticks(40); quiet(60); both("water_air"); order("cost"); stand(l, p.add(0, 4, -25), p.add(0, 0, 10)); ticks(20); both("water_low"); order("cost");
        order("far 14"); stand(l, p.add(0, 24, 0), p.add(0, 0, 90)); ticks(100); quiet(200); both("water_horizon"); on(() -> sea(.3, 2.5)); ticks(60); shot("water_horizon_swell", 0); on(ClientDemo::calm); order("far 10");
        // a stone quay with a spring on it, a fall from a pillar, and a pool with a wall just under the surface
        on(() -> { fill(x - 4, 58, z - 4, x + 4, 63, z + 4, stone); fill(x + 12, 58, z - 1, x + 14, 74, z + 1, stone); fill(x - 16, 58, z - 4, x - 8, 62, z + 4, stone); fill(x - 15, 62, z - 3, x - 9, 62, z + 3, wet); l.setBlock(new BlockPos(x, 64, z), wet, 3); l.setBlock(new BlockPos(x + 13, 75, z), wet, 3); }); ticks(200);
        Vec3 eye = p.add(0, 9, -19), at = p.add(0, -1, 0); stand(l, eye, at); quiet(60); both("water_join"); on(() -> sea(.4, 3)); ticks(60); shot("water_join_swell", 0); stand(l, p.add(13, 4, -9), p.add(13, 2, 0)); ticks(20); shot("water_fall_swell", 0); on(ClientDemo::calm); ticks(40); both("water_fall");
        stand(l, p.add(4, -5, -14), p.add(0, 2, 6)); ticks(30); both("water_under"); stand(l, p.add(0, -4, -40), p.add(0, 12, -20)); ticks(20); shot("water_under_up", 0);
        on(() -> storm(8)); Vec3 w = p.add(0, 0, 200); stand(l, w.add(0, 9, 0), w.add(0, 0, 40)); ticks(60); quiet(100); ticks(20); both("water_storm"); order("cost"); stand(l, w.add(0, 40, 0), w.add(0, 0, 70)); ticks(20); quiet(100); shot("water_storm_air", 0); on(ClientDemo::calm); ticks(60);
        // the first island: its beach, a cave of its own at sea level if it has one, and one dug for the purpose
        Isle i = Isles.of(l).start(); double r = i.radius(); Vec3 mid = new Vec3(i.x, 63, i.z); stand(l, new Vec3(i.x, 110, i.z), mid); ticks(300); quiet(120); BlockPos[] spots = get(() -> places(i)); say("beach " + spots[0] + " cave " + spots[1] + " rock " + spots[2]);
        if (spots[0] != null) { Vec3 b = spots[0].getCenter(), out = b.subtract(mid).multiply(1, 0, 1).normalize(); stand(l, b.add(out.scale(16)).add(0, 7, 0), b.subtract(out.scale(6))); ticks(60); quiet(60); both("water_beach"); stand(l, b.subtract(out.scale(5)).add(0, 4, 0), b.add(out.scale(20))); ticks(30); both("water_beach_out"); }
        if (spots[1] != null) { Vec3 c = spots[1].getCenter(); on(() -> { for (int a = -8; a <= 8; a += 4) for (int b = -8; b <= 8; b += 4) { BlockPos q = spots[1].offset(a, 2, b); if (l.isEmptyBlock(q)) l.setBlock(q, Blocks.LIGHT.defaultBlockState(), 3); } }); stand(l, c.add(0, 2.2, 0), c.add(8, 0, 5)); ticks(60); quiet(60); both("water_cave_natural"); }
        if (spots[2] != null) {
            int a = spots[2].getX(), c = spots[2].getZ(); on(() -> { fill(a - 6, 59, c - 6, a + 6, 66, c + 6, stone); fill(a - 5, 61, c - 5, a + 5, 65, c + 5, Blocks.AIR.defaultBlockState()); fill(a - 5, 60, c - 5, a + 5, 62, c + 5, wet); fill(a - 5, 62, c - 5, a + 5, 62, c - 2, stone); for (int q = -4; q < 5; q += 4) l.setBlock(new BlockPos(a + q, 63, c - 4), Blocks.TORCH.defaultBlockState(), 3); }); ticks(60);
            stand(l, new Vec3(a + .5, 64.8, c - 3), new Vec3(a + .5, 62, c + 5)); ticks(40); quiet(100); for (int q = -4; q <= 4; q += 4) order("who " + (a + q) + " " + (c + 2)); both("water_cave_dug"); stand(l, new Vec3(a + 2.5, 64.8, c - 2), new Vec3(a + 2.5, 62, c + 5)); ticks(20); quiet(60); shot("water_cave_dug_step", 0); stand(l, new Vec3(a + .5, 64.8, c - 3), new Vec3(a + .5, 62, c + 5)); ticks(20); for (int q = -4; q <= 4; q += 4) { order("who " + (a + q) + " " + (c + 2)); order("again " + (a + q) + " " + (c + 2)); } ticks(40); quiet(60); shot("water_cave_dug_again", 0); check("no swell in a cave", Math.abs(Ocean.of(l).surface(l, a, c + 2, 0) - WaveModel.SEA_SURFACE) < 1e-6, f(Ocean.of(l).surface(l, a, c + 2, 0)));
        }
    }
    /** The dug cave with the moving sea off from the very start: is a hole in the water there the game's own doing? */
    private static void still() throws Exception {
        order("waves 0"); order("far 10"); Isle i = Isles.of(l).start(); stand(l, new Vec3(i.x, 110, i.z), new Vec3(i.x, 63, i.z)); ticks(300); quiet(120); BlockPos p = get(() -> places(i))[2]; int a = p.getX(), c = p.getZ(); BlockState stone = Blocks.STONE.defaultBlockState(), wet = Blocks.WATER.defaultBlockState();
        on(() -> { fill(a - 6, 59, c - 6, a + 6, 66, c + 6, stone); fill(a - 5, 61, c - 5, a + 5, 65, c + 5, Blocks.AIR.defaultBlockState()); fill(a - 5, 60, c - 5, a + 5, 62, c + 5, wet); fill(a - 5, 62, c - 5, a + 5, 62, c - 2, stone); for (int q = -4; q < 5; q += 4) l.setBlock(new BlockPos(a + q, 63, c - 4), Blocks.TORCH.defaultBlockState(), 3); }); ticks(60);
        stand(l, new Vec3(a + .5, 64.8, c - 3), new Vec3(a + .5, 62, c + 5)); ticks(40); quiet(100); shot("still_cave", 0); order("again " + a + " " + (c + 2)); ticks(40); quiet(60); shot("still_cave_again", 0); order("waves 1");
    }
    private static final TicketType<net.minecraft.world.level.ChunkPos> READY = TicketType.create("endlessocean_test", Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 3000);
    /** Makes the sea for that before anybody joins; the client is only started when this is said to be done. */
    private static void ready() throws InterruptedException {
        Vec3 at = get(() -> openSea(l)); int cx = (int) at.x >> 4, cz = (int) at.z >> 4, made = 0; long t0 = System.currentTimeMillis();
        for (int z = -17; z <= 46; z += 4) {
            int q = z; on(() -> { for (int x = -17; x <= 17; x++) for (int k = 0; k < 4; k++) { var c = new net.minecraft.world.level.ChunkPos(cx + x, cz + q + k); l.getChunkSource().addRegionTicket(READY, c, 0, c); } }); long t1 = System.currentTimeMillis();
            while (System.currentTimeMillis() - t1 < 60000 && !get(() -> { for (int x = -17; x <= 17; x++) for (int k = 0; k < 4; k++) if (l.getChunkSource().getChunkNow(cx + x, cz + q + k) == null) return false; return true; })) Thread.sleep(250); made += 140;
        }
        say("sea ready: " + made + " chunks made in " + (System.currentTimeMillis() - t0) / 1000 + " s");
    }
    /** Minutes of fast sailing with a far view while chunks come slowly: ahead, back over the wake, from high above, and home again over chunks that left and come back. */
    private static void sail(boolean waves) throws Exception {
        // the sea is made beforehand and the whole view built, or there would be nothing yet where the fault would show
        order("waves " + (waves ? 1 : 0)); order("far 16"); stand(l, sea.add(0, 9, 0), sea.add(0, 7, 40)); ticks(100);
        for (int k = 0; k < 4; k++) { order("look " + k * 90 + " 10"); quiet(100); } order("gaps");
        // heading, height of the eye, pitch, milliseconds each server tick takes longer: at first the sea ahead only, so that what falls behind is rebuilt out of sight, then all round
        double[][] legs = {{12, 71, 5, 0}, {12, 104, 16, 0}, {-12, 71, 5, 40}, {-12, 140, 30, 0}, {12, 71, 5, 0}}; int n = 0;
        for (double[] g : legs) {
            lag = (int) g[3]; order("drift 0 " + g[0] + " " + g[1]); double way = g[0] > 0 ? 0 : 180; order("look " + way + " " + g[2]); Thread.sleep(22000); shot("sail_" + n + "_ahead", 0);
            for (int k : new int[]{180, 120, 240}) { order("look " + (way + k) + " " + g[2]); Thread.sleep(1200); shot("sail_" + n + "_" + k, 0); Thread.sleep(3500); } n++; say("leg " + n + " at " + f(get(me::position)) + ", " + srv.getAverageTickTimeNanos() / 1000000 + " ms a tick");
        }
        lag = 0; order("report"); order("drift"); if (waves) order("cost"); order("waves 1");
    }
    /** The floating crate: close by, from a deck at a distance, in a storm, at dusk, open, held by a net, sinking; and a net with a catch in it. */
    private static void crate() throws Exception {
        Vec3 p = berth(0).add(0, 0, 120); stand(l, p.add(0, 12, -14), p); ticks(80); quiet(120); var c = get(() -> Salvage.crate(l, p)); check("a crate floats", c != null, ""); if (c == null) return; on(() -> c.driftX = c.driftZ = 0);
        for (int i = 0; i < 4; i++) { double a = i * Math.PI / 2 + .6; eye(c, Math.sin(a) * 4.6, 3, Math.cos(a) * 4.6, .9); shot("crate_near_" + i, 20); }
        eye(c, 4, 2, 12, 5); shot("crate_gulls", 0); order("fov 30"); shot("crate_gulls_near", 0); order("fov 70"); for (int d : new int[]{40, 80, 110}) { eye(c, 0, 7, -d, 3); ticks(60); quiet(60); eye(c, 0, 7, -d, 3); shot("crate_far_" + d, 0); }
        on(() -> sea(.4, 3)); ticks(60); for (int i = 0; i < 3; i++) { eye(c, 5, 3, 5, .8); shot("crate_swell_" + i, 0); } on(() -> l.setDayTime(12900)); ticks(30); eye(c, 9, 5, 20, 1); shot("crate_dusk", 0); on(() -> l.setDayTime(16000)); ticks(30); eye(c, 9, 5, 20, 1); shot("crate_night", 0); eye(c, 0, 7, -80, 3); quiet(40); eye(c, 0, 7, -80, 3); shot("crate_night_far", 0); on(ClientDemo::calm);
        on(() -> { me.setGameMode(GameType.SURVIVAL); me.teleportTo(l, c.getX() + 2.4, 63, c.getZ(), 90, 10); }); ticks(5); order("click " + c.getId()); ticks(20); check("a real click opens it", get(() -> me.containerMenu != me.inventoryMenu && c.isOpened()), ""); order("hud 1"); shot("crate_open", 0); order("hud 0"); on(() -> me.closeContainer()); ticks(10);
        on(() -> { me.setGameMode(GameType.CREATIVE); me.teleportTo(l, c.getX(), c.getY() + 1.9, c.getZ(), 0, 40); }); ticks(60); Vec3 at = get(me::position); check("a player stands on it in the swell", at.y - c.getY() > 1.5 && at.subtract(c.position()).horizontalDistance() < 1.5, f(at.subtract(c.position()))); order("cam THIRD_PERSON_BACK"); shot("crate_stand", 0); order("cam FIRST_PERSON"); spectate();
        Vessel v = size(1, p.add(0, 0, 60)); BlockPos n = on(v, -4, 1, 1); on(() -> { for (int z = 0; z < 3; z++) set(v, -4, 1, z, Reg.NET.get().defaultBlockState().setValue(CollectionNetBlock.FACING, Direction.WEST)); if (l.getBlockEntity(n.north()) instanceof CollectionNetBlockEntity b) { b.stow(new ItemStack(Items.COD, 2)); b.stow(new ItemStack(Items.KELP, 3)); b.stow(new ItemStack(Items.STICK, 2)); } c.setPos(Crew.world(l, n.west(3)).add(0, -.7, 0)); }); ticks(60);
        check("the net holds it", get(c::isCaught), ""); follow(v, 11, 5, 7, 4, .5, 1); quiet(60); shot("crate_moored", 0); follow(v, 6.5, 2.6, -3.5, 4, 1.4, 0); shot("crate_net_catch", 0); on(() -> { sails(l, v, true); }); ticks(120); follow(v, 12, 6, 8, 3, .5, 0); shot("crate_towed", 0);
        on(() -> { c.castOff(); c.items.clearContent(); }); for (int i = 0; i < 3; i++) { ticks(22); eye(c, 5, 4, 5, .5); shot("crate_sinks_" + i, 0); }
    }
    /** A still camera beside something that drifts. */
    private static void eye(net.minecraft.world.entity.Entity e, double x, double y, double z, double up) throws InterruptedException { Vec3 q = get(e::position); stand(l, q.add(x, y, z), q.add(0, up, 0)); ticks(12); }
    /** Moonlit water, and a ship on it. */
    private static void night() throws Exception {
        Vec3 p = berth(0).add(0, 0, 150); on(() -> l.setDayTime(16000)); stand(l, p.add(0, 4, -25), p.add(0, 0, 10)); ticks(60); both("night_low"); Vessel v = size(1, p); follow(v, 14, 8, -16, 0, 0, 2); ticks(20); both("night_ship"); on(() -> l.setDayTime(3500));
    }
    /** A beach, a natural cave with water at sea level, and rock high enough to dig in. */
    private static BlockPos[] places(Isle i) {
        BlockPos[] out = new BlockPos[3]; int n = (int) i.radius() + 10, most = 0; var top = net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE;
        for (int a = -n; a <= n; a += 2) for (int b = -n; b <= n; b += 2) {
            int x = (int) i.x + a, z = (int) i.z + b, h = l.getHeight(top, x, z); BlockPos p = new BlockPos(x, 62, z); boolean wet = l.getFluidState(p).isSource();
            if (out[0] == null && h == 63 && wet && l.getHeight(top, x + 3, z) == 64 && l.getFluidState(p.east(3)).isEmpty()) out[0] = p;
            if (h > 67 && wet && l.isEmptyBlock(p.above()) && l.isEmptyBlock(p.above(2))) { int room = 0; for (BlockPos q : BlockPos.betweenClosed(p.offset(-4, 0, -4), p.offset(4, 0, 4))) if (l.getFluidState(q).isSource() && l.isEmptyBlock(q.above()) && l.getHeight(top, q.getX(), q.getZ()) > 66) room++; if (room > most) { most = room; out[1] = p; } }
            if (out[2] == null && h > 72) { boolean all = true; for (int q = 0; q < 9; q++) all &= l.getHeight(top, x + (q / 3 - 1) * 6, z + (q % 3 - 1) * 6) > 69; if (all) out[2] = p; }
        }
        return out;
    }
    /** Six open hulls in the swell, tilted, one of them in water the game draws, and the view out of a hold. */
    private static void hulls() throws Exception {
        Vec3 at = berth(0).add(0, 0, 150); stand(l, at.add(0, 20, -30), at); ticks(60); List<Vessel> all = new ArrayList<>(); for (int i = 0; i < 6; i++) { int q = i; all.add(get(() -> boat(l, me, at.add((q - 2.5) * 11, 0, 0), 11, 7, 3, false))); ticks(10); } ticks(60); quiet(90); Vessel m = all.get(2);
        follow(m, 0, 16, -20, 0, 0, 1); ticks(40); both("hulls_calm"); order("cost"); on(() -> sea(.5, 3.5)); ticks(100); shot("hulls_swell", 0); follow(m, 0, 8, -7, 0, 0, 0); shot("hulls_swell_near", 0); follow(m, 14, 3, -9, 6, 0, 0); shot("hulls_swell_low", 0); follow(m, 0, 1.4, -2, 0, 1.4, 6); shot("hulls_swell_inside", 0); follow(m, 0, 3.6, -3, 3, 2.5, 6); shot("hulls_swell_rim", 0);
        on(() -> l.destroyBlock(on(m, 1, 0, 2), false)); ticks(20); on(() -> m.water = m.hold() * .5); ticks(40); follow(m, 5, 8, -6, 0, 0, 0); shot("hulls_flooded", 0); follow(m, 0, 2.6, -3, 0, 1, 3); shot("hulls_flooded_inside", 0);
        on(() -> { calm(); for (Vessel v : all) remove(v); }); ticks(20); Vessel v = size(1, at); on(() -> { sails(l, v, true); sea(.1, .6); }); ticks(160); follow(v, 14, 12, -16, 0, 0, -4); shot("hulls_wake", 10); follow(v, 0, 5.2, -6, 0, 3, 14); shot("hulls_deck", 0); on(() -> storm(8)); ticks(80); shot("hulls_deck_storm", 0); follow(v, 24, 9, -14, 0, 3, 0); shot("hulls_storm", 0);
    }

    /** A ship for the helm: five blocks long, a sloop of 15 or a grand ship of 60, and where its wheel is. */
    private static final String[] HELMS = {"raft", "sloop", "grand"}; private static final int[][] SPOT = {{1, -1}, {3, -5}, {9, -26}};
    private static Vessel helmed(int k, Vec3 at) throws InterruptedException {
        Vessel v = get(() -> k == 0 ? boat(l, me, at, 5, 5, 0, false) : k == 1 ? boat(l, me, at, 15, 7, 3, true) : boat(l, me, at, 60, 19, 9, true)); ticks(5); int d = SPOT[k][0];
        on(() -> { if (k == 0) mast(v, Reg.SAIL.get(), 0, d, 1); else if (k == 1) mast(v, Reg.MEDIUM_SAIL.get(), 0, d, 3); else for (int z : new int[]{-18, -2, 16}) mast(v, Reg.GRAND_SAIL.get(), 0, d, z); set(v, 0, d, SPOT[k][1], wheel()); if (k > 0) set(v, k == 1 ? -3 : -9, d + 1, 0, winch()); }); ticks(90); quiet(60); return v;
    }
    /** Takes the wheel with a real right click and films hands and camera on their way. */
    private static void take(Vessel v, int k, String n, int pictures) throws InterruptedException { take(v, HELMS[k], SPOT[k][0], SPOT[k][1], n, pictures); }
    private static void take(Vessel v, String ship, int y, int z, String n, int pictures) throws InterruptedException {
        BlockPos w = on(v, 0, y, z); hold(ItemStack.EMPTY); aboard(v, 0, y, z - 1, GameType.ADVENTURE); ticks(20); order("hud 1"); double yaw = -Math.toDegrees(v.yaw); order("look " + f(yaw) + " 42"); ticks(6);
        if (pictures > 0) { order("pace 0.1"); order("film " + n + " " + pictures + " 2"); } order("key use 1"); ticks(20); order("key use 0"); for (int i = 0; i < 60 && get(() -> ShipControl.station(me) == null); i++) ticks(5); boolean has = get(() -> ShipControl.operator(l, w) == me); if (pictures > 0) check("a right click takes the wheel of the " + ship, has, ""); if (!has) check("the wheel is held", get(() -> ShipControl.operate(me, w)), ""); ticks(pictures > 0 ? 40 * pictures / 2 : 100); order("pace 0");
    }
    private static void helm(int k) throws Exception {
        String n = "helm_" + HELMS[k]; order("far " + (k == 2 ? 12 : 8)); Vessel v = helmed(k, berth(0)); take(v, k, n + "_take", 15); ticks(60); quiet(40); shot(n + "_furled", 0); order("bird " + n + "_furled");
        order("gaps"); on(() -> sails(l, v, true)); ticks(200); shot(n + "_set", 0); order("bird " + n + "_set"); ticks(80); shot(n + "_speed", 0); order("bird " + n + "_speed"); say(n + " sails at " + f(v.speed()));
        order("key right 1"); ticks(70); shot(n + "_turn", 0); order("bird " + n + "_turn"); double before = v.yaw; order("key right 0"); ticks(40); check("she turns under the helm, " + n, v.rudder > .3 || Math.abs(v.yaw - before) > .02, f(v.rudder));
        order("lagging 400"); order("key left 1"); ticks(40); order("key left 0"); ticks(40); double was = v.rudder; order("orbit 100 0"); ticks(20); shot(n + "_side", 0); order("bird " + n + "_side"); order("orbit 80 -15"); ticks(20); shot(n + "_front_low", 0); order("bird " + n + "_front_low"); check("looking round does not steer, " + n, Math.abs(v.rudder - was) < .06, f(was) + " to " + f(v.rudder)); order("orbit 180 70"); ticks(20); shot(n + "_down", 0); order("orbit 0 -55"); ticks(20);
        for (int i = 0; i < 5; i++) order("scroll 1"); ticks(80); shot(n + "_nearer", 0); for (int i = 0; i < 5; i++) order("scroll 1"); ticks(100); shot(n + "_close", 0); order("scroll 1"); ticks(200); order("eyes " + n + "_scrolled_in"); order("scroll -1"); ticks(200); for (int i = 0; i < 20; i++) order("scroll -1"); ticks(100); shot(n + "_far", 0); for (int i = 0; i < 10; i++) order("scroll 1"); ticks(80); check("the hotbar stays, " + n, get(() -> me.getInventory().selected) == 0, "");
        order("perspective"); ticks(300); order("eyes " + n + "_f5"); shot(n + "_own_eyes", 0); order("perspective"); ticks(300); order("bird " + n + "_f5_again");
        order("report"); on(() -> { EOConfig.STORM_DAMAGE.set(0.0); storm(9); }); ticks(120); for (int i = 0; i < 4; i++) { ticks(35); shot(n + "_storm_" + i, 0); order("bird " + n + "_storm_" + i); }
        on(() -> { calm(); sails(l, v, false); }); ticks(100); order("pace 0.1"); order("film " + n + "_leave 9 2"); on(() -> ShipControl.leave(me)); ticks(260); order("pace 0"); order("eyes " + n + "_left"); shot(n + "_left", 0); on(() -> EOConfig.STORM_DAMAGE.set(1.0));
    }
    /** A crew the way a player gets one: in survival, summoners from the crafting table without fuel, put in by hand from the action wheel, at anchor and under way; on a sloop with 1, 4 and 8, and on a raft. */
    private static void mates() throws Exception {
        order("far 8"); String[] k = {"roman_legionary_relic", "aztec_warrior_relic", "japanese_samurai_relic", "viking_berserker_relic", "egyptian_archer_relic", "guandao_warrior_relic"};
        for (int kind = 1; kind >= 0; kind--) {
            Vessel v = helmed(kind, berth(0)); take(v, kind, "", 0); String n = kind == 1 ? "sloop" : "raft"; on(() -> { me.setGameMode(GameType.SURVIVAL); me.getInventory().clearContent(); for (int i = 0; i < 8; i++) me.getInventory().setItem(i, WheelTest.crafted(k[i % k.length])); }); ticks(20); order("screens 1");
            int most = get(() -> Math.min(8, com.raftime.endlessocean.crew.Crews.berths(l, v))), in = 0; if (kind == 1) { order("raw " + R + " 1"); ticks(4); order("point 40 20"); ticks(4); order("raw " + R + " 0"); ticks(60); check("at anchor", v.anchorDown, ""); }
            for (int want : kind == 1 ? new int[]{1, 4, 8} : new int[]{most}) {
                order("raw " + R + " 1"); ticks(5); order("point 0 -40"); ticks(4); order("raw " + R + " 0"); ticks(15); order("window ShipScreen"); long t = ticks; for (; in < want; in++) order("slot " + (40 + in) + " 0 QUICK_MOVE"); int w = want;
                for (int i = 0; i < 60 && get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size()) < w; i++) ticks(1); long took = ticks - t; check(want + " Echoes on deck of the " + n + " within a second", get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size()) == want && took <= 20, get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size()) + " after " + took + " ticks");
                ticks(20); shot("mates_" + n + "_" + want + "_menu", 0); order("close"); ticks(30); order("mates " + v.id + " " + want); shot("mates_" + n + "_" + want + "_helm", 0);
                if (kind == 1 && want == 4) { order("raw " + R + " 1"); ticks(4); order("point 40 -12"); ticks(4); order("raw " + R + " 0"); on(() -> sails(l, v, true)); ticks(200); say("under way at " + f(v.speed())); }
            }
            order("screens 0"); int[] off = {0}; Set<String> does = new TreeSet<>(); Map<net.minecraft.world.entity.Entity, Set<BlockPos>> places = new HashMap<>(); order("key right 1"); ticks(20); order("key right 0"); for (int i = 0; i < 200; i++) { ticks(5); on(() -> { for (var m : com.raftime.endlessocean.crew.Crews.hands(v.id)) { if (Ships.under(m) != v.sub(l)) off[0]++; does.add(com.raftime.endlessocean.crew.Crews.duty(m)); places.computeIfAbsent(m, x -> new HashSet<>()).add(BlockPos.containing(Ships.toLocal(v.sub(l).logicalPose(), m.position()))); } }); }
            check("in fifty seconds under way they walk about and nobody leaves the deck of the " + n, off[0] <= 2 && places.values().stream().filter(s -> s.size() > 3).count() >= Math.max(1, places.size() - 1), off[0] + " times off, places " + places.values().stream().map(Set::size).toList() + ", " + does); order("mates " + v.id + " " + most);
            spectate(); double s = kind == 1 ? 9 : 5; for (int i = 0; i < 3; i++) { follow(v, i == 1 ? -s : s, s * .6, i == 2 ? s : -s * .3, 0, kind == 1 ? 3 : 1, 0); ticks(60); shot("mates_" + n + "_deck_" + i, i == 0 ? 15 : 0); } if (kind == 1) { follow(v, 0, 4.8, -5, 0, 4, 6); ticks(10); shot("mates_sloop_among", 0); } order("free"); on(() -> { ShipControl.leave(me); remove(v); }); ticks(20);
        }
    }
    /** Canal Row, the Crooked Library and Mistral Roost where they are drawn in autumn: from the air on two sides, from the sea, from the landing, and one of the crowns close by. The same places in every version. */
    private static void autumn() throws Exception {
        String[][] want = {{"canal_row", "autumn"}, {"the_crooked_library", "autumn"}, {"mistral_roost", "russet"}}; List<Isle> all = get(() -> { List<Isle> q = new ArrayList<>(Isles.of(l).near(0, 0, 6000)); q.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))); return q; }); on(() -> { calm(); l.setDayTime(4000); }); order("hud 0"); order("far 16"); int seen = 0;
        String only = System.getProperty("endlessocean.autumn", "012"); // which of the three, by number: a shader pack takes half an hour for each
        for (String[] w : want) {
            if (only.indexOf('0' + seen) < 0) { seen++; continue; } Isle i = null; for (Isle q : all) if (q.drawn() && q.layout().equals(w[0]) && q.baked().pal.startsWith(w[1])) { i = q; break; } check("there is " + w[0] + " in " + w[1], i != null, i + ""); if (i == null) continue; Isle at = i; String n = "autumn_" + seen++; double r = i.size() * .5; int h = (int) (r / 16) + 1; Vec3 mid = new Vec3(i.x, 70, i.z); var b = i.baked();
            stand(l, new Vec3(i.x, 170, i.z), mid); long t = System.nanoTime(); for (int x = -h; x <= h; x++) for (int z = -h; z <= h; z++) { int X = x, Z = z; on(() -> l.getChunk((at.x >> 4) + X, (at.z >> 4) + Z)); } say(i + ", " + b.pal + ": made in " + (System.nanoTime() - t) / 1000000000 + " s"); ticks(200); quiet(400);
            for (int k = 0; k < 2; k++) { double s = k == 0 ? 1 : -1; stand(l, new Vec3(i.x + s * r * .62, 63 + r * .55, i.z + s * r * .62), mid); ticks(200); quiet(500); ticks(100); shot(n + "_air_" + k, 0); }
            Isle.Place land = i.places(com.raftime.endlessocean.isles.build.Anchor.LANDING).stream().findFirst().orElse(null); Vec3 q = land == null ? new Vec3(i.x + r * .5, 63, i.z) : land.pos().getCenter(), out = q.subtract(mid).multiply(1, 0, 1).normalize(); stand(l, new Vec3(q.x + out.x * 34, 71, q.z + out.z * 34), new Vec3(i.x, 78, i.z)); ticks(200); quiet(400); shot(n + "_sea", 0); stand(l, q.add(out.x * 3, 5, out.z * 3), new Vec3(i.x, 78, i.z)); ticks(100); quiet(300); shot(n + "_landing", 0);
            // a crown near the middle, and tufts, where there are any
            BlockPos leaf = null, tuft = null; double near = 1e9, close = 1e9; int[] sum = new int[2]; for (int c = 0; c < b.nx * b.nz; c++) { int x = c % b.nx - b.nx / 2, z = c / b.nx - b.nz / 2; double d = Math.hypot(x, z); boolean low = true; for (int y = b.sea; y < b.ny; y++) { var s = IslePlacer.drawn(b, c, y); if (s == null) continue; String k = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(); if (k.equals("autumn_leaves") || k.equals("golden_leaves")) { sum[k.startsWith("a") ? 0 : 1]++; if (low && d < near) { near = d; leaf = new BlockPos(i.x + x, 63 + y - b.sea, i.z + z); } low = false; } else if (k.equals("dry_grass") && d < close) { close = d; tuft = new BlockPos(i.x + x, 63 + y - b.sea, i.z + z); } } }
            say(i + ", " + b.pal + ": " + sum[0] + " autumn and " + sum[1] + " golden leaves"); if (leaf != null) { Vec3 c = leaf.getCenter(), eye = null; for (int a = 0; a < 60 && eye == null; a++) { Vec3 e = c.add(Math.sin(a * .8) * (10 + a / 8), -1.5 + a % 3, Math.cos(a * .8) * (10 + a / 8)); if (get(() -> l.getBlockState(BlockPos.containing(e)).isAir() && l.clip(new net.minecraft.world.level.ClipContext(e, c, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, me)).getLocation().distanceTo(c) < 3)) eye = e; } if (eye == null) eye = c.add(8, 5, 8); stand(l, eye, c); ticks(100); quiet(200); for (int k = 0; k < 2; k++) { shot(n + "_crown_" + k, 0); ticks(25); } }
            if (tuft != null) { stand(l, tuft.getCenter().add(4, 2.6, 4), tuft.getCenter()); ticks(100); quiet(150); shot(n + "_grass", 0); }
        }
    }
    /** Leaves, grasses and the like as the islands use them, side by side: what the design tool promises against what the game shows. */
    private static void swatch() throws Exception {
        Vec3 c = sea.add(0, 60, 0); BlockPos b = BlockPos.containing(c); var all = com.raftime.endlessocean.isles.build.Mat.class; String[] rows = {"LEAVES LEAVES_JUNGLE LEAVES_PINE LEAVES_CHERRY LEAVES_AUTUMN LEAVES_GOLD LEAVES_ACACIA LEAVES_PALE", "GRASS GRASS_LUSH GRASS_DRY GRASS_COLD GRASS_CHERRY GRASS_DARK MOSS PODZOL", "WHEAT FLOWERS AMETHYST PORTAL SEA_LANTERN CRIMSON WARPED CORAL_PINK"};
        stand(l, c.add(0, 9, 14), c); ticks(100); on(() -> { calm(); l.setDayTime(5000); fill(b.getX() - 14, b.getY() - 1, b.getZ() - 10, b.getX() + 14, b.getY() - 1, b.getZ() + 10, Blocks.GRASS_BLOCK.defaultBlockState());
            for (int z = 0; z < 3; z++) { String[] w = rows[z].split(" "); for (int x = 0; x < w.length; x++) { var m = Enum.valueOf(all, w[x]); var s = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(m.block)).defaultBlockState(); int n = m.kind == 4 && z == 2 ? 1 : 2; for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) for (int y = 0; y < n; y++) l.setBlock(b.offset(-12 + x * 3 + i, y, -6 + z * 5 + j), s, 18); } } });
        order("hud 0"); ticks(60); stand(l, c.add(0, 9, 14), c); ticks(60); quiet(60); shot("swatch", 0); stand(l, c.add(-9, 3, 7), c.add(-11, 0, 4.5)); ticks(40); shot("swatch_grass", 0);
    }
    /** The nearest settlement as a visitor finds it: at work in the morning, about the bell at noon, in bed at night. */
    private static void village() throws Exception {
        order("far 10"); Isle isle = null; int looked = 0; for (Isle i : get(() -> { List<Isle> a = new ArrayList<>(Isles.of(l).near(0, 0, 5000)); a.sort(Comparator.comparingDouble(q -> Math.hypot(q.x, q.z))); return a; })) { if (looked++ > 14) break; if (get(() -> i.places(com.raftime.endlessocean.isles.design2.Settlement.RESIDENT)).size() >= 5) { isle = i; break; } }
        check("there is a settlement near the start", isle != null, looked + " islands looked at"); if (isle == null) return; Isle at = isle; List<Isle.Place> homes = get(() -> at.places(com.raftime.endlessocean.isles.design2.Settlement.RESIDENT)); BlockPos first = homes.get(0).pos(); say("settlement " + at + ", " + homes.size() + " homes, first bed " + first);
        on(() -> { l.setDayTime(3000); calm(); srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(true, srv); me.setGameMode(GameType.SPECTATOR); me.teleportTo(l, first.getX(), first.getY() + 14, first.getZ() + 10, 180, 50); }); ticks(400); quiet(90); order("hud 0");
        for (int day = 0; day < 3; day++) {
            int time = day == 0 ? 3000 : day == 1 ? 9500 : 14500; on(() -> l.setDayTime(time)); ticks(700); List<net.minecraft.world.entity.npc.Villager> all = get(() -> { List<net.minecraft.world.entity.npc.Villager> v = new ArrayList<>(l.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, new net.minecraft.world.phys.AABB(first).inflate(110))); v.removeIf(q -> !q.getTags().contains(com.raftime.endlessocean.isles.settle.Residents.TAG)); return v; });
            check("everybody has become somebody, at " + time, !all.isEmpty() && all.stream().allMatch(v -> com.raftime.endlessocean.echo.People.who(v) != null) && all.stream().map(com.raftime.endlessocean.echo.People::who).distinct().count() == all.size(), all.stream().map(v -> v.getName().getString()).toList() + "");
            for (int i = 0; i < Math.min(5, all.size()); i++) { var v = all.get(i * all.size() / Math.min(5, all.size())); Vec3 p = v.position(), best = null; for (int k = 0; k < 16 && best == null; k++) { Vec3 e = p.add(Math.sin(k * .7) * 3.4, 2, Math.cos(k * .7) * 3.4); if (get(() -> l.getBlockState(BlockPos.containing(e)).isAir() && l.clip(new net.minecraft.world.level.ClipContext(e, p.add(0, 1.2, 0), net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, me)).getType() == net.minecraft.world.phys.HitResult.Type.MISS)) best = e; } if (best == null) best = p.add(0, 2.4, 1); stand(l, best, v.position().add(0, 1, 0)); ticks(12); shot("village_" + time + "_" + i, 0); }
        }
        on(() -> { me.teleportTo(l, first.getX(), first.getY() + 16, first.getZ() + 18, 180, 40); l.setDayTime(9500); }); ticks(200); quiet(60); shot("village_wide", 0); on(() -> srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, srv));
    }
    /** People of the settlements: standing about, at work, asleep, and what they offer. */
    private static void people() throws Exception {
        Vec3 c = sea.add(0, 100, 0); BlockPos b = BlockPos.containing(c); stand(l, c.add(0, 6, 8), c); ticks(60); on(() -> { calm(); fill(b.getX() - 12, b.getY() - 1, b.getZ() - 12, b.getX() + 12, b.getY() - 1, b.getZ() + 12, Blocks.SMOOTH_STONE.defaultBlockState()); l.setDayTime(5000); }); order("hud 0"); for (int i = 0; i < 200 && !get(() -> l.isPositionEntityTicking(b)); i++) ticks(10); ticks(60); quiet(90);
        String[] who = "lucerne_hale,mab_thistledown,bram_ostrel,finch_arbor,rusk_calder,thea_brine,posy_grimm,tansy_rivet".split(","), work = "hammer,study,tend,hammer,study,tend,hammer,study".split(","); List<net.minecraft.world.entity.npc.Villager> all = new ArrayList<>();
        for (int i = 0; i < 8; i++) { int n = i; all.add(get(() -> { var v = net.minecraft.world.entity.EntityType.VILLAGER.create(l); v.setNoAi(true); v.setSilent(true); v.moveTo(c.x - 4.2 + n * 1.2, c.y, c.z, 0, 0); v.setYBodyRot(0); v.setYHeadRot(0); v.getPersistentData().putString("eoPerson", who[n]); v.setCustomName(Component.translatable("endlessocean.echo." + who[n] + ".name")); v.setVillagerData(new net.minecraft.world.entity.npc.VillagerData(net.minecraft.world.entity.npc.VillagerType.PLAINS, net.minecraft.world.entity.npc.VillagerProfession.LIBRARIAN, 5)); v.setVillagerXp(250); v.setOffers(com.raftime.endlessocean.isles.settle.Wares.of("shipwright", "temperate")); l.addFreshEntity(v); return v; })); }
        stand(l, c.add(0, 1.8, 6.2), c.add(0, 0.9, 0)); ticks(40); shot("people_stand", 0); on(() -> { for (int i = 0; i < 8; i++) for (ServerPlayer p : l.players()) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.raftime.endlessocean.echo.People.Seen(all.get(i).getId(), who[i], work[i], 400)); }); ticks(30); shot("people_work_0", 0); ticks(9); shot("people_work_1", 0); stand(l, c.add(4, 2, 3.4), c.add(1.2, 0.9, 0)); ticks(20); shot("people_work_side", 0);
        on(() -> { for (int i = 0; i < 4; i++) { BlockPos q = b.offset(-3 + i * 2, 0, 3); var d = net.minecraft.core.Direction.from2DDataValue(i); var s = Blocks.RED_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, d); l.setBlock(q, s.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD), 18); if (i % 2 == 0) l.setBlock(q.relative(d.getOpposite()), s, 18); all.get(i).startSleeping(q); } }); stand(l, c.add(0, 4, 8), c.add(0, 0.3, 3)); ticks(30); shot("people_asleep", 0);
        for (int k = 0; k < 2; k++) { int n = k; order("free"); on(() -> { me.setGameMode(GameType.SURVIVAL); me.getInventory().clearContent(); if (n == 1) me.getInventory().add(new ItemStack(com.raftime.endlessocean.echo.EchoReg.RELICS.get("rusk_calder").get())); var v = all.get(4); me.teleportTo(l, v.getX(), v.getY(), v.getZ() + 2, 180, 5); }); order("screens 1"); ticks(20); on(() -> me.interactOn(all.get(4), InteractionHand.MAIN_HAND)); ticks(30); shot("people_trade_" + k, 0); on(() -> me.closeContainer()); order("close"); order("screens 0"); ticks(10); }
        // one of ours comes out of the ground under the brush, at a block as Echo Warrior lays them
        BlockPos g = b.offset(0, 0, 6); on(() -> {
            all.forEach(net.minecraft.world.entity.Entity::discard); for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) l.setBlock(g.offset(x, 0, z), Blocks.SAND.defaultBlockState(), 18); l.setBlock(g, Blocks.SUSPICIOUS_SAND.defaultBlockState(), 18); var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("echo_warrior", "archaeology/battlefield_common_viking")); var table = srv.reloadableRegistries().getLootTable(key); EOConfig.DIG_SHARE.set(5.0);
            var ps = new net.minecraft.world.level.storage.loot.LootParams.Builder(l).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(g)).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, me).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ARCHAEOLOGY);
            long seed = 1; while (seed < 5000 && table.getRandomItems(ps, seed).stream().noneMatch(i -> com.raftime.endlessocean.echo.Quests.person(i) != null)) seed++; ((net.minecraft.world.level.block.entity.BrushableBlockEntity) l.getBlockEntity(g)).setLootTable(key, seed); });
        stand(l, Vec3.atCenterOf(g).add(1.2, 1.6, 1.6), Vec3.atCenterOf(g).add(0, 0.3, 0)); on(() -> me.setGameMode(GameType.CREATIVE)); boolean[] over = {false}; for (int i = 0; i < 14 && !over[0]; i++) { on(() -> over[0] = !(l.getBlockEntity(g) instanceof net.minecraft.world.level.block.entity.BrushableBlockEntity q) || q.brush(l.getGameTime(), me, net.minecraft.core.Direction.UP)); ticks(11); if (i == 6) shot("people_brush", 0); }
        ticks(5); shot("people_dug_up", 0); List<net.minecraft.world.entity.item.ItemEntity> out = get(() -> l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(g).inflate(3))); check("one of ours is dug up", out.stream().anyMatch(i -> com.raftime.endlessocean.echo.Quests.person(i.getItem()) != null), out + ""); on(() -> EOConfig.DIG_SHARE.set(1.0));
    }
    /** Eight of our own people as the crew of a sloop under sail: at work by themselves, and all who stand near the mast at a rope. */
    private static void ourCrew() throws Exception {
        order("far 8"); String[] k = "lucerne_hale,rusk_calder,nella_coil,mab_thistledown,finch_arbor,dorrit_vane,brin_tallow,tobin_reyl".split(","); Vessel v = helmed(1, berth(0)); take(v, 1, "", 0);
        on(() -> { me.setGameMode(GameType.SURVIVAL); me.getInventory().clearContent(); for (int i = 0; i < 8; i++) me.getInventory().setItem(i, EchoTest.box(k[i])); com.raftime.endlessocean.crew.ShipMenu.open(me, v); for (int i = 0; i < 8; i++) me.containerMenu.clicked(40 + i, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, me); me.closeContainer(); }); for (int i = 0; i < 100 && get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size()) < 8; i++) ticks(2);
        check("eight of ours aboard", get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size()) == 8, get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id) + "")); on(() -> sails(l, v, true)); ticks(160); order("hud 0"); say("under way at " + f(v.speed()));
        spectate(); Set<String> seen = new TreeSet<>(); follow(v, 9, 6, -3, 0, 3, 0); ticks(60); quiet(60); for (int i = 0; i < 6; i++) { for (int j = 0; j < 12; j++) { ticks(5); on(() -> { for (var m : com.raftime.endlessocean.crew.Crews.hands(v.id)) if (m instanceof com.raftime.endlessocean.echo.Performer p && p.moveTime(0) < p.moveTicks()) seen.add(p.move()); }); } shot("ourcrew_" + i, 0); }
        check("they do something by themselves", !seen.isEmpty(), seen + "");
        for (int i = 0; i < 3; i++) { on(() -> { for (var m : com.raftime.endlessocean.crew.Crews.hands(v.id)) { BlockPos best = null; double d = 5; for (BlockPos q : v.sails) { Vec3 w = Crew.world(l, q); double n = Math.hypot(w.x - m.getX(), w.z - m.getZ()); if (n > 0.9 && n < d) { d = n; best = q; } } if (best == null) continue; Vec3 w = Crew.world(l, best); float y = (float) Math.toDegrees(Math.atan2(w.z - m.getZ(), w.x - m.getX())) - 90; m.setYRot(y); m.setYHeadRot(y); m.setYBodyRot(y); ((com.raftime.endlessocean.skill.Caster) m).act("haul", 60); } });
            follow(v, i == 0 ? 6 : i == 1 ? -6 : 3, 4.5, i == 2 ? 6 : 1, 0, 2.5, 0); ticks(24); shot("ourcrew_haul_" + i, 0); ticks(40); }
        order("free"); on(() -> remove(v));
    }
    /** Tick times, the raw places of players and Echoes, and every chunk that is loaded or made, while somebody watches. */
    public static final class Watch {
        long from, worst, sum; int n; double line; String odd = ""; final List<String> far = new ArrayList<>(); int all; private Vec3 home; private Vessel v;
        @net.neoforged.bus.api.SubscribeEvent public void pre(net.neoforged.neoforge.event.tick.ServerTickEvent.Pre e) { from = System.nanoTime(); }
        @net.neoforged.bus.api.SubscribeEvent public void post(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) {
            long t = System.nanoTime() - from; worst = Math.max(worst, t); sum += t; n++;
            for (var m : com.raftime.endlessocean.crew.Crews.hands(v.id)) for (ServerPlayer p : l.players()) { double d = p.getEyePosition().distanceTo(m.position()); if (d > line) { line = d; if (d > 64 && odd.length() < 1200) odd += " | " + p.getScoreboardName() + " eye " + p.getEyePosition() + " raw " + p.getX() + " " + p.getZ() + ", " + net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath() + " " + m.position() + " age " + m.tickCount; } }
        }
        @net.neoforged.bus.api.SubscribeEvent public void load(net.neoforged.neoforge.event.level.ChunkEvent.Load e) {
            if (e.getLevel() != l) return; var c = e.getChunk().getPos(); all++; double d = Math.min(Math.hypot(c.getMiddleBlockX() - home.x, c.getMiddleBlockZ() - home.z), Math.hypot(c.getMiddleBlockX() - v.core.getX(), c.getMiddleBlockZ() - v.core.getZ())); if (d > 500 && far.size() < 4000) far.add(c.toString());
        }
        void fresh() { worst = sum = n = 0; line = 0; odd = ""; far.clear(); all = 0; home = me.position(); }
        void tell(String s) { check(s, far.isEmpty() && worst < 1_000_000_000L, n + " ticks, " + f(sum / 1e6 / Math.max(1, n)) + " ms on average, " + worst / 1000000 + " at most, " + all + " chunks loaded, " + far.size() + " of them far off " + far.subList(0, Math.min(6, far.size())) + ", longest line " + f(line) + odd); }
    }
    /** All six kinds of the Echo Warrior mod's people aboard, called by their berths, while the captain looks at things, at the wheel and away from it. */
    private static void gaze() throws Exception {
        order("far 8"); String[] k = {"aztec_warrior_relic", "egyptian_archer_relic", "roman_legionary_relic", "guandao_warrior_relic", "viking_berserker_relic", "japanese_samurai_relic"}; Vessel v = helmed(1, berth(0)); take(v, 1, "", 0); Watch w = new Watch(); w.v = v; on(w::fresh);
        on(() -> { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(w); me.setGameMode(GameType.SURVIVAL); me.getInventory().clearContent(); for (int i = 0; i < 6; i++) me.getInventory().setItem(i, WheelTest.crafted(k[i])); }); ticks(100); on(() -> w.tell("the captain alone aboard")); on(w::fresh);
        on(() -> { com.raftime.endlessocean.crew.ShipMenu.open(me, v); for (int i = 0; i < 6; i++) me.containerMenu.clicked(40 + i, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, me); me.closeContainer(); }); for (int i = 0; i < 100 && get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size()) < 6; i++) ticks(2);
        check("six kinds aboard", get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size()) == 6, get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id) + "")); ticks(40); on(() -> w.tell("they come aboard"));
        for (int place = 0; place < 2; place++) {
            String at = place == 0 ? "at the wheel" : "on deck"; if (place == 1) { on(() -> ShipControl.leave(me)); ticks(60); }
            for (Object[] q : new Object[][]{{"the deck", 180.0, 55.0}, {"the wheel", 0.0, 40.0}, {"the mast", 0.0, -50.0}, {"the sea", 90.0, 12.0}}) { order("look " + f(-Math.toDegrees(v.yaw) + (double) q[1]) + " " + f((double) q[2])); on(w::fresh); ticks(100); on(() -> { var h = me.pick(8, 1, false); w.tell(at + " the captain looks at " + q[0] + " (" + h.getType() + ")"); }); }
            if (place == 0) { on(() -> sails(l, v, true)); ticks(100); on(w::fresh); ticks(100); on(() -> w.tell("under way at " + f(v.speed()))); on(() -> sails(l, v, false)); }
        }
        on(w::fresh); on(() -> { for (var m : com.raftime.endlessocean.crew.Crews.hands(v.id)) m.hurt(l.damageSources().genericKill(), 1e6f); }); ticks(700); on(() -> w.tell("they fall and are called again")); say(get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size()) + " back aboard");
        on(() -> { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(w); remove(v); });
    }
    /** The nearest water for a raft that far off an island's shore, from the chart alone. */
    private static Vec3 offing(Isle i, double min, double max) {
        Atlas a = Isles.of(l); for (double r = i.radius() + min; r < i.radius() + max; r += 6) for (int k = 0; k < 32; k++) { int x = (int) (i.x + Math.cos(k * .196) * r), z = (int) (i.z + Math.sin(k * .196) * r); boolean deep = true; for (int q = -8; q <= 8 && deep; q += 4) for (int w = -8; w <= 8 && deep; w += 4) deep = a.ground(x + q, z + w) < 58; if (deep) return new Vec3(x, 63, z); }
        throw new IllegalStateException("no water off the island");
    }
    /** The owner's music through a whole voyage, by the client's own account; with "wave" the run records what one hears. */
    private static void music() throws Exception {
        order("volume 1 RECORDS"); order("volume 1 MUSIC"); order("far 7"); double r = com.raftime.endlessocean.client.music.Score.COAST; Isle home = Isles.of(l).start(); check("there is a spawn island", home != null, ""); if (home == null) return;
        Vec3 near = get(() -> offing(home, 14, 70)), out = get(() -> offing(home, r + 15, 1200)); say("spawn island " + f(home.radius()) + ", raft at " + f(near) + ", then " + f(out)); if (Math.hypot(out.x, out.z) < home.radius() + r) check("the second raft is far enough", false, f(out));
        stand(l, out.add(0, 20, -30), out); ticks(200); Vessel w = size(0, out); stand(l, near.add(0, 20, -30), near); ticks(200); Vessel v = size(0, near); order("vanilla"); ticks(60); order("music the_game's_own_ashore none"); order("hear the_game's_own_ashore 1 minecraft:"); aboard(v, 1, 1, -1, GameType.ADVENTURE); ticks(100); order("music on_the_raft GREAT_EXIT in"); quiet(5);
        on(() -> { me.teleportTo(l, near.x, 75, near.z - 20, 0, 0); me.setGameMode(GameType.SPECTATOR); }); ticks(100); order("music off_the_raft_five_seconds GREAT_EXIT out"); aboard(v, 1, 1, -1, GameType.ADVENTURE); ticks(80); order("music back_on_it GREAT_EXIT in");
        order("volume 0 RECORDS"); ticks(60); order("music slider_at_nothing none"); order("volume 1 RECORDS"); ticks(60); order("music slider_up_again GREAT_EXIT in"); order("volume 0 MUSIC"); ticks(60); order("music the_Music_slider_does_not_matter GREAT_EXIT in"); order("volume 1 MUSIC"); ticks(700); order("music thirty_blocks_out_the_second_part_follows_the_loop GREAT_EXIT climax in");
        aboard(w, 1, 1, -1, GameType.ADVENTURE); ticks(60); order("music far_from_the_shore GREAT_EXIT climax in"); ticks(760); order("music and_plays_on GREAT_EXIT climax in");
        on(() -> { com.raftime.endlessocean.crew.CrewConfig.SAFE.set(0); com.raftime.endlessocean.crew.CrewConfig.ENEMY_WARNING.set(20); srv.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); }); Vessel g = get(() -> com.raftime.endlessocean.crew.Raiders.spawn(l, w, EnemyYard.Type.FIGHTER, 1, w.at.add(60, 0, 0)));
        for (int i = 0; i < 60 && !get(() -> com.raftime.endlessocean.crew.Raiders.battling(me)); i++) ticks(10); ticks(140); order("music pirates PIRATE_BATTLE in"); ticks(200); on(() -> remove(g)); ticks(130); order("music they_are_gone PIRATE_BATTLE out"); ticks(140); order("music and_it_has_faded none");
        // the four songs: each battle has one of them, which stays while its music is heard; the second long enough to go round once
        for (int k = 0; k < 4; k++) {
            int nr = k, time = k == 1 ? 1800 : 240; String name = "pirate_battle" + (k == 0 ? "" : "_" + (k + 1)), n = "battle_" + (k + 1);
            on(() -> { com.raftime.endlessocean.crew.Raiders.SONGS.next = nr; com.raftime.endlessocean.crew.Raiders.engage(me, w.id, l.getGameTime() + time); com.raftime.endlessocean.crew.Raiders.SONGS.next = (nr + 1) % 4; }); ticks(time - 20); order("music " + n + " PIRATE_BATTLE in"); order("song " + n + " " + name); ticks(65);
            if (k == 0) { order("music it_drops_out PIRATE_BATTLE out"); on(() -> com.raftime.endlessocean.crew.Raiders.engage(me, w.id, l.getGameTime() + 100)); ticks(60); order("music and_comes_back PIRATE_BATTLE in"); order("song with_the_same_song " + name); ticks(80); }
            order("song " + n + "_fades_with_its_song " + name); ticks(120); order("music " + n + "_has_faded none");
        }
        on(() -> { com.raftime.endlessocean.crew.Raiders.SONGS.next = -1; remove(w); });
        // a Leviathan of the sea has its own music, the guardian of the temple the owner's
        on(() -> { me.setInvulnerable(false); me.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, -1, 9)); }); Vec3 deep = berth(0); Vessel q = size(1, deep); aboard(q, 0, 3, 2, GameType.SURVIVAL);
        var wild = get(() -> { var e = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(com.raftime.endlessocean.boss.Encounter.LEVIATHAN).create(l); e.moveTo(q.at.x + 25, 52, q.at.z, 0, 0); l.addFreshEntity(e); if (e instanceof net.minecraft.world.entity.Mob m) m.setTarget(me); return e; });
        for (int i = 0; i < 10; i++) { ticks(20); on(() -> { if (wild instanceof net.minecraft.world.entity.Mob m && !m.isRemoved()) { if (m.distanceTo(me) > 40) m.teleportTo(q.at.x + 25, 52, q.at.z); m.setTarget(me); } }); }
        say("wild Leviathan: " + get(() -> wild.isRemoved() ? "removed" : f(wild.position()) + " scale " + ((net.minecraft.world.entity.LivingEntity) wild).getScale())); order("music a_wild_Leviathan none"); order("hear a_wild_Leviathan 1 cataclysm:"); on(() -> { wild.discard(); remove(q); me.setInvulnerable(true); }); ticks(200);
        Isle i = Isles.of(l).temple(); Vec3 at = new Vec3(i.x + Math.cos(2.2) * 205, 63, i.z + Math.sin(2.2) * 205); stand(l, at.add(0, 20, -30), at); on(() -> com.raftime.endlessocean.boss.Temple.settle(l, true)); ticks(200); quiet(60); Vessel h = size(1, at); on(() -> EOConfig.STORM_DAMAGE.set(0.0)); aboard(h, 0, 3, 2, GameType.ADVENTURE); on(() -> com.raftime.endlessocean.boss.Temple.settle(l, false));
        for (int k = 0; k < 400 && get(() -> beast() == null); k++) ticks(2); ticks(20); order("music before_the_leap none"); say("guardian: " + get(() -> SeaData.get(srv).phase + ", " + (beast() == null ? "none" : f(beast().position())) + ", shore " + f(com.raftime.endlessocean.boss.Temple.ashore(me)))); for (int k = 0; k < 600 && !get(() -> com.raftime.endlessocean.boss.Encounter.fighting(me)); k++) ticks(2); ticks(16); order("music the_guardian_leaps LEVIATHAN_FIGHT in"); ticks(400); order("music the_fight LEVIATHAN_FIGHT in"); order("hear the_fight 0 cataclysm:"); say("guardian: " + get(() -> SeaData.get(srv).phase + ", " + (beast() == null ? "none" : f(beast().position()))));
        on(() -> { com.raftime.endlessocean.boss.Encounter.dismiss(l, SeaData.get(srv)); com.raftime.endlessocean.boss.Temple.settle(l, true); }); ticks(50); order("music it_is_over LEVIATHAN_FIGHT out"); ticks(120); order("music and_silent none"); ticks(20); on(() -> EOConfig.STORM_DAMAGE.set(1.0));
    }
    /** For a game without a server of its own, which can be paused. */
    private static void musicPause() throws Exception {
        order("volume 1 RECORDS"); Isle home = Isles.of(l).start(); Vec3 near = get(() -> offing(home, 14, 70));
        stand(l, near.add(0, 20, -30), near); ticks(200); Vessel v = size(0, near); aboard(v, 1, 1, -1, GameType.ADVENTURE); ticks(120); order("music on_the_raft GREAT_EXIT in"); order("screens 1"); order("pause 6000"); ticks(100); order("music after_the_pause GREAT_EXIT in"); ticks(10);
    }
    /** The three classes at sea, each as she comes, with her label under the crosshair from own eyes and from the helm, in low and high levels. */
    private static void pirates() throws Exception {
        var C = com.raftime.endlessocean.crew.CrewConfig.RANGE_FIGHTER; List<net.neoforged.neoforge.common.ModConfigSpec.IntValue> ranges = List.of(C, com.raftime.endlessocean.crew.CrewConfig.RANGE_WARSHIP, com.raftime.endlessocean.crew.CrewConfig.RANGE_CARRIER);
        on(() -> { com.raftime.endlessocean.crew.CrewConfig.SAFE.set(0); com.raftime.endlessocean.crew.CrewConfig.ENEMIES.set(false); srv.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); }); order("far 14"); int k = 0;
        for (EnemyYard.Type t : EnemyYard.Type.values()) for (int level : new int[]{1, 6, 16}) {
            if (level == 6 && t != EnemyYard.Type.WARSHIP) continue; boolean fight = level == 6 || t == EnemyYard.Type.FIGHTER && level == 1; Vessel v = helmed(1, berth(0)); String n = "pirate_" + t.name().toLowerCase(Locale.ROOT) + "_" + level; on(() -> { me.setInvulnerable(true); for (var q : ranges) q.set(10); }); aboard(v, 2, 3, -3, GameType.ADVENTURE); ticks(20);
            Vessel g = get(() -> com.raftime.endlessocean.crew.Raiders.spawn(l, v, t, level, v.at.add(Math.sin(v.yaw + .5) * 80, 0, Math.cos(v.yaw + .5) * 80))); check(n + " comes", g != null, ""); if (g == null) { on(() -> remove(v)); continue; }
            // kept in place until this slow machine has drawn her
            String w = "wait" + waits++; File ok = new File(PICTURES, w + ".ok"); new File(PICTURES).mkdirs(); order("drawn " + w + " 150 " + g.id); for (int i = 0; i < 400 && !ok.exists(); i++) { on(() -> Shipyard.afloat(l, g, v.at.add(Math.sin(v.yaw + .5) * 74, 0, Math.cos(v.yaw + .5) * 74))); ticks(20); } say(n + " lies at " + g.at + ", structure " + get(() -> g.sub(l) != null) + ", ours at " + v.at); order("hud 1"); order("aim " + g.id); ticks(6); order("aim " + g.id); ticks(8); shot(n + "_far", 0); order("label " + t + " " + level);
            on(() -> Shipyard.afloat(l, g, v.at.add(Math.sin(v.yaw + .5) * 44, 0, Math.cos(v.yaw + .5) * 44))); ticks(20); order("aim " + g.id); ticks(6); order("aim " + g.id); ticks(8); shot(n + "_near", 0); order("label " + t + " " + level);
            if (k++ == 0) { take(v, "sloop", SPOT[1][0], SPOT[1][1], "", 0); on(() -> Shipyard.afloat(l, g, v.at.add(Math.sin(v.yaw + .3) * 78, 0, Math.cos(v.yaw + .3) * 78))); ticks(300); on(() -> Shipyard.afloat(l, g, v.at.add(Math.sin(v.yaw + .3) * 78, 0, Math.cos(v.yaw + .3) * 78))); ticks(20); order("aimbird"); ticks(60); shot(n + "_helm", 0); say("label at the helm"); order("label " + t + " " + level); on(() -> ShipControl.leave(me)); ticks(40);
                on(() -> Shipyard.afloat(l, g, v.at.add(Math.sin(v.yaw + .5) * 125, 0, Math.cos(v.yaw + .5) * 125))); aboard(v, 2, 3, -3, GameType.ADVENTURE); ticks(120); order("aim " + g.id); ticks(10); order("aim " + g.id); ticks(20); shot(n + "_distant", 0); order("label " + t + " " + level); }
            if (fight) { on(() -> { C.set(110); ranges.get(1).set(90); ranges.get(2).set(60); }); for (int i = 0; i < 80 && com.raftime.endlessocean.crew.Raiders.LAST_WARNING < l.getGameTime() - 40; i++) ticks(10); for (int i = 0; i < 4; i++) { order("aim " + g.id); ticks(8); shot(n + "_fight_" + i, 0); ticks(60); } order("battle 1"); }
            spectate(); order("hud 0"); double s = t == EnemyYard.Type.FIGHTER ? 15 : 25; follow(g, s, 8, s * .8, 0, 5, 0); ticks(20); shot(n + "_bow", 20); if (fight) { follow(v, -26, 14, -20, 0, 3, 6); ticks(30); shot(n + "_battle", 0); } order("free"); on(() -> { remove(v); com.raftime.endlessocean.crew.Raiders.dismiss(l, g); }); ticks(30);
        }
        check("no pirate ship was thrown out of the sea", com.raftime.endlessocean.crew.Raiders.FLUNG == 0, com.raftime.endlessocean.crew.Raiders.FLUNG + " times"); ticks(120); order("battle 0");
    }
    private static final int R = 82, ESC = 256;
    /** The action wheel and the ship's menu, with an Echo in it where the mod is there. */
    private static void orders() throws Exception {
        order("far 8"); Vessel v = helmed(1, berth(0)); take(v, "sloop", SPOT[1][0], SPOT[1][1], "", 0); shot("orders_hint", 0); ticks(200); order("bird orders"); on(() -> sails(l, v, true)); ticks(120); order("rival 0 before");
        order("raw " + R + " 1"); ticks(10); shot("orders_open", 0); order("orders open true pick -1 of menu drop name"); order("rival 0 while the wheel is held"); order("point 40 20"); ticks(8); order("orders open true pick 1 of menu drop name"); shot("orders_anchor", 0);
        double was = v.rudder; order("key right 1"); ticks(20); order("key right 0"); ticks(5); check("she is steered with the action wheel open", Math.abs(v.rudder - was) > .2, f(was) + " to " + f(v.rudder)); order("raw " + R + " 0"); ticks(30); check("letting go drops the anchor", v.anchorDown, ""); order("orders open false pick -1 of menu raise name");
        order("raw " + R + " 1"); ticks(6); order("raw " + R + " 0"); ticks(8); order("point 40 20"); order("button 1"); ticks(5); check("the right button calls it off", v.anchorDown, ""); order("raw " + R + " 1"); order("raw " + R + " 0"); ticks(4); order("point 40 20"); ticks(4); order("button 0"); ticks(20); check("a tap leaves it open and a click chooses", !v.anchorDown, "");
        order("raw " + R + " 1"); ticks(12); order("raw " + R + " 0"); ticks(10); check("letting go in the middle does nothing", !v.anchorDown, "");
        // with the view further off, where the scroll wheel zooms until the action wheel is open; and in the helmsman's own eyes
        for (int i = 0; i < 4; i++) order("scroll -1"); ticks(60); order("raw " + R + " 1"); ticks(8); order("scroll -1"); order("orders open true pick 0 of menu drop name"); ticks(6); shot("orders_far", 0); order("bird with the wheel open"); order("raw " + ESC + " 1"); order("raw " + R + " 0"); ticks(5); order("orders open false pick -1 of menu drop name");
        order("perspective"); ticks(200); order("eyes with the wheel closed"); order("raw " + R + " 1"); ticks(10); shot("orders_eyes", 0); order("raw " + ESC + " 1"); order("raw " + R + " 0"); order("perspective"); ticks(200); order("bird after own eyes");
        // the name
        order("screens 1"); order("raw " + R + " 1"); ticks(4); order("point -40 20"); ticks(4); order("raw " + R + " 0"); ticks(10); order("window NameScreen"); order("type Grey Gull"); ticks(5); shot("orders_name", 0); order("raw 257 1"); ticks(20); check("the ship has her name", v.name.equals("Grey Gull"), v.name); order("nowindow");
        // the menu
        boolean echo = com.raftime.endlessocean.crew.Echoes.present(); on(() -> { ShipDurability.damage(l, on(v, 1, 0, -2), 30, ShipDurability.Cause.PLAYER); me.getInventory().clearContent(); if (echo) { String[] k = {"roman_legionary_relic", "aztec_warrior_relic", "japanese_samurai_relic", "viking_berserker_relic"}; for (int i = 0; i < 4; i++) me.getInventory().setItem(i, WheelTest.summoner(k[i])); } me.getInventory().setItem(8, new ItemStack(Reg.NETHERITE_HULL.get())); });
        order("raw " + R + " 1"); ticks(4); order("point 0 -40"); ticks(4); order("raw " + R + " 0"); ticks(20); order("window ShipScreen"); shot("menu_empty", 0); int bar = echo ? 40 : 28; order("press 0 0"); order("press " + (bar + 8) + " 0"); order("press 0 0"); for (int i = 0; i < 30 && !get(() -> Fittings.armoured(v)); i++) ticks(5); check("the hull is fitted by hand", get(() -> Fittings.armoured(v)), ""); order("hover 0"); ticks(5); shot("menu_hull", 0);
        if (echo) {
            for (int i = 0; i < 3; i++) order("slot " + (bar + i) + " 0 QUICK_MOVE"); ticks(120); check("three Echoes come aboard", get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size()) == Math.min(3, get(() -> com.raftime.endlessocean.crew.Crews.berths(l, v))), get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size()) + ""); order("hover 1"); ticks(10); shot("menu_crew", 0); order("hover 12"); ticks(5); shot("menu_locked", 0);
            order("press 1 1"); ticks(20); order("window SummonerScreen"); shot("menu_echo", 0); order("close"); ticks(20); order("window ShipScreen"); order("close"); ticks(30); order("nowindow"); order("bird after the menus");
            order("raw " + R + " 1"); ticks(6); order("orders open true pick -1 of menu drop rename repairs free(on)"); order("point -30 36"); ticks(8); shot("orders_crew", 0); order("raw " + R + " 0"); ticks(20); check("focus repairs is ordered", get(() -> com.raftime.endlessocean.crew.Berths.repairs(l, v.id)), "");
            for (int g : new int[]{1, 3, 4}) { order("gui " + g); ticks(5); order("raw " + R + " 1"); ticks(6); order("point -40 -14"); ticks(8); shot("orders_gui" + g, 0); order("raw " + ESC + " 1"); order("raw " + R + " 0"); ticks(5); }
            order("gui 3"); on(() -> com.raftime.endlessocean.crew.CrewNet.act(me, 0)); ticks(20); shot("menu_gui3", 0); order("close"); order("gui 2"); ticks(5);
        } else { order("close"); ticks(10); }
        order("screens 0"); on(() -> ShipControl.leave(me)); ticks(60); order("raw " + R + " 1"); order("raw " + R + " 0"); order("orders open false pick -1 of menu drop name"); order("rival 1 away from the wheel");
    }
    /** The tab "Ship upgrades" with real clicks, at every size the window allows, and a fast ship. */
    private static void upgrades() throws Exception {
        EOConfig.SPEED_CALM.set(100);
        Vessel v = helmed(1, berth(0)); on(() -> { me.setGameMode(GameType.SURVIVAL); me.setInvulnerable(true); }); take(v, 1, "", 0); boolean echo = com.raftime.endlessocean.crew.Echoes.present(); int bar = echo ? 40 : 28, first = bar + 9; var K = Upgrades.Kind.values(); order("hud 1"); order("screens 1"); order("gui 2");
        on(() -> { Fleet.rename(l, v, "Grey Gull"); me.getInventory().clearContent(); for (int i = 0; i < 4; i++) me.getInventory().setItem(i, new ItemStack(K[i].item(), i == 0 ? 64 : 12 + i)); me.getInventory().setItem(4, new ItemStack(Reg.GOLD_COIN.get(), 23)); me.getInventory().setItem(5, new ItemStack(K[0].item(), 64)); });
        on(() -> com.raftime.endlessocean.crew.CrewNet.act(me, 0)); ticks(20); order("window ShipScreen"); shot("upgrades_ship_tab", 0); order("tab 1"); ticks(10); shot("upgrades_empty", 0); order("hover " + (first + 1)); ticks(5); shot("upgrades_empty_hint", 0);
        order("press " + bar + " 0"); order("press " + first + " 0"); ticks(15); check("speed papers go in by hand", get(() -> Upgrades.count(v, K[0])) == 64, get(() -> Upgrades.count(v, K[0])) + ""); for (int i = 1; i < 4; i++) order("slot " + (bar + i) + " 0 QUICK_MOVE"); ticks(15); check("and the others by shift-click", get(() -> Upgrades.count(v, K[1]) == 13 && Upgrades.count(v, K[2]) == 14 && Upgrades.count(v, K[3]) == 15), ""); order("hover " + first); ticks(10); shot("upgrades_some", 0);
        order("press " + (bar + 5) + " 0"); order("press " + first + " 0"); ticks(15); check("the 101st stays in the hand of a real client", get(() -> Upgrades.count(v, K[0]) == 100 && me.containerMenu.getCarried().getCount() == 28), get(() -> Upgrades.count(v, K[0]) + " and " + me.containerMenu.getCarried().getCount())); order("press " + (bar + 5) + " 0"); on(() -> { Upgrades.set(l, v, K[1], 1000); Upgrades.set(l, v, K[2], 1234567); }); ticks(15); order("hover " + (first + 2)); ticks(5); shot("upgrades_many", 0); order("hover " + bar); on(() -> EOConfig.SPEED_CALM.set(25)); ticks(15); shot("upgrades_held", 0); on(() -> EOConfig.SPEED_CALM.set(100)); ticks(10);
        for (int g = 1; g <= 4; g++) { order("gui " + g); ticks(5); order("hover " + bar); ticks(8); shot("upgrades_gui" + g, 0); order("tab 0"); ticks(8); shot("upgrades_ship_gui" + g, 0); order("tab 1"); ticks(5); }
        order("gui 2"); order("tab 0"); order("close"); order("screens 0"); ticks(10); on(() -> { mast(v, Reg.GRAND_SAIL.get(), 0, 3, 5); mast(v, Reg.LARGE_SAIL.get(), 0, 3, -3); }); ticks(60); on(() -> { me.getInventory().clearContent(); sails(l, v, true); }); double fast = 0, slow = 1e9; int held = 0; for (int i = 0; i < 120; i++) { ticks(5); fast = Math.max(fast, v.speed()); if (v.edge < 1) held++; if (i == 60) shot("upgrades_fast", 0); if (i == 119) shot("upgrades_fast_later", 0); }
        check("a real client sails with 100 speed papers", here() && fast > 20, f(fast) + " blocks a second at best, eased off in " + held + " of 120 looks, helmsman still there " + get(() -> ShipControl.station(me) != null)); trace("papers", v); on(() -> ShipControl.leave(me));
        aboard(v, 1, 3, -2, GameType.SURVIVAL); Vec3 p = feet(v); double most = 0; for (int i = 0; i < 40; i++) { ticks(10); Vec3 q = feet(v); if (q == null) break; most = Math.max(most, q.distanceTo(p)); } check("and stands on her deck", here() && most < 1, "moved " + f(most) + " at " + f(v.speed())); shot("upgrades_deck", 0); on(() -> remove(v));
    }
    /** All four sails, from the wheel, from right behind it, from the chase view and from the side; set and furled. */
    private static void sailing() throws Exception {
        order("far 8"); for (int k = 0; k < 4; k++) {
            Vessel v = k == 0 ? helmed(0, berth(0)) : size(k, berth(0)); int[] w = new int[][]{SPOT[0], {3, -5}, {5, -11}, {8, -21}}[k]; String n = "sail_" + NAMES[k]; take(v, NAMES[k], w[0], w[1], "", 0); for (int i = 0; i < 20; i++) order("scroll -1"); for (int i = 0; i < 10; i++) order("scroll 1"); ticks(60); shot(n + "_furled", 0); on(() -> sails(l, v, true)); ticks(150); quiet(30); shot(n + "_chase", 0); order("bird " + n);
            for (int i = 0; i < 10; i++) order("scroll 1"); ticks(100); shot(n + "_close", 0); order("scroll 1"); ticks(160); shot(n + "_eyes", 0); double s = SPAN[k], t = TALL[k]; follow(v, s, t * .5, s * .15, 0, t * .75, 0); order("hud 0"); ticks(90); on(() -> sails(l, v, true)); ticks(130); shot(n + "_side", 20); follow(v, 2.5, w[0] + 1.6, -SPAN[k] * .28, 0, w[0] + 2.4, SPAN[k] * .3); shot(n + "_under", 0); order("free"); order("scroll -1"); on(() -> remove(v)); ticks(10);
        }
    }
    /** Records where the ship stands on the screen, frame by frame: straight ahead, in a turn, in a swell, in a storm, with a server that stumbles, from close by and from the helmsman's own eyes. */
    private static void smooth() throws Exception {
        order("far 4"); order("pace 0"); for (int k = 0; k < 2; k++) {
            Vessel v = helmed(k, berth(0)); String n = k == 0 ? "raft" : "fast"; if (k == 1) { on(() -> { mast(v, Reg.GRAND_SAIL.get(), 0, 3, 5); mast(v, Reg.LARGE_SAIL.get(), 0, 3, -3); }); ticks(60); }
            take(v, k, "", 0); for (int i = 0; i < 20; i++) order("scroll -1"); for (int i = 0; i < 10; i++) order("scroll 1"); on(() -> { sails(l, v, true); sea(0, .4); }); ticks(300); trace(n + "_calm", v);
            order("key right 1"); ticks(30); trace(n + "_turn", v); order("key right 0"); order("key left 1"); ticks(22); order("key left 0"); ticks(40); on(() -> v.rudder = 0); ticks(60);
            on(() -> sea(.3, 3)); ticks(120); trace(n + "_swell", v); on(() -> { EOConfig.STORM_DAMAGE.set(0.0); storm(9); }); ticks(200); trace(n + "_storm", v); on(ClientDemo::calm); ticks(200);
            lag = -1; ticks(60); trace(n + "_stumbling", v); lag = 0; ticks(60); for (int i = 0; i < 10; i++) order("scroll 1"); ticks(100); trace(n + "_close", v); order("scroll 1"); ticks(80); trace(n + "_eyes", v); order("scroll -1"); for (int i = 0; i < 10; i++) order("scroll -1"); order("waves 0"); order("far 2"); ticks(200); trace(n + "_quick", v); order("key right 1"); ticks(20); trace(n + "_quickturn", v); order("key right 0"); order("waves 1"); order("far 4"); ticks(20); on(() -> { EOConfig.STORM_DAMAGE.set(1.0); remove(v); }); ticks(20);
        }
    }
    private static void trace(String n, Vessel v) throws InterruptedException { say(n + " at " + f(v.speed()) + " blocks a second"); order("jitter " + n + " 8"); File f = new File(PICTURES, "trace_" + n + ".csv"); long until = System.currentTimeMillis() + 60000; while (!f.exists() && System.currentTimeMillis() < until) Thread.sleep(50); check("traced " + n, f.exists(), ""); }
    /** Rock astern, over the ship and beside it, and everything that ends the view. */
    private static void cliffs() throws Exception {
        order("far 8"); BlockState stone = Blocks.STONE.defaultBlockState(); Vessel v = helmed(1, berth(0)); on(() -> ShipControl.toggleAnchor(l, v, on(v, -3, 4, 0))); take(v, 1, "", 0); for (int i = 0; i < 20; i++) order("scroll -1"); for (int i = 0; i < 10; i++) order("scroll 1"); ticks(400); int x = (int) v.at.x, z = (int) v.at.z; double yaw = v.yaw; shot("cliff_none", 10); // at anchor, or the current carries her off
        on(() -> { for (int i = -26; i <= 26; i++) for (int y = 58; y < 104 + (i * 7 & 7); y++) for (int q = 0; q < 5; q++) l.setBlock(new BlockPos(x + i, y, z - 13 - q - (y * 3 + i >> 3 & 3)), stone, 2); }); ticks(100); quiet(60); shot("cliff_astern", 0); order("bird cliff_astern");
        on(() -> fill(x - 20, 77, z - 13, x + 20, 79, z + 16, stone)); ticks(100); quiet(60); shot("cliff_overhang", 0); order("orbit 90 0"); ticks(30); shot("cliff_overhang_side", 0);
        on(() -> { fill(x - 20, 77, z - 13, x + 20, 79, z + 16, Blocks.AIR.defaultBlockState()); for (int y = 58; y < 110; y++) for (int q = -20; q <= 20; q++) l.setBlock(new BlockPos(x + 9 + (y + q >> 3 & 1), y, z + q), stone, 2); }); ticks(100); quiet(60); shot("cliff_beside", 0); order("bird cliff_beside"); check("she still lies by the rock", v.at.subtract(x, v.at.y, z).length() < 6, f(v.at.x - x) + " " + f(v.at.z - z) + ", turned " + f(Math.toDegrees(v.yaw - yaw))); order("orbit 270 0"); ticks(60);
        // a hard blow, death, and a ship that goes down
        on(() -> { me.setInvulnerable(false); me.setGameMode(GameType.SURVIVAL); me.setHealth(20); me.hurt(l.damageSources().generic(), 9); }); ticks(100); check("a hard blow tears the hands off the wheel", get(() -> ShipControl.station(me) == null), ""); order("eyes blow"); shot("helm_blow", 0);
        on(() -> me.setHealth(20)); take(v, 1, "", 0); order("bird before_death"); ticks(10); on(() -> me.kill()); ticks(200); on(() -> { me = srv.getPlayerList().getPlayers().get(0); me.setInvulnerable(true); }); ticks(100); order("eyes death"); on(() -> me.teleportTo(l, v.at.x, 66, v.at.z, 0, 0)); for (int i = 0; i < 60 && v.sub(l) == null; i++) ticks(10); ticks(60);
        take(v, 1, "", 0); order("bird before_sinking"); ticks(10); on(() -> Flooding.founder(l, v, v.sub(l))); ticks(140); check("nobody holds the wheel of a sinking ship", get(() -> ShipControl.station(me) == null), ""); order("eyes sinking"); shot("helm_sinking", 0);
    }

    private static void anchor() throws Exception {
        Vessel v = size(1, berth(0)); follow(v, 16, 14, -16, 0, 0, 3); on(() -> sails(l, v, true)); ticks(260); say("speed " + f(v.speed())); shot("anchor_before", 0);
        BlockPos w = on(v, -3, 4, 0); on(() -> { v.rudder = 1; ShipControl.toggleAnchor(l, v, w); }); Vec3 iron = new Vec3(v.ironX, 63, v.ironZ), side = new Vec3(Math.cos(v.yaw), 0, -Math.sin(v.yaw)), ahead = new Vec3(Math.sin(v.yaw), 0, Math.cos(v.yaw));
        for (int i = 0; i < 3; i++) { shot("anchor_throw_" + i, 0); ticks(4); }
        stand(l, iron.add(ahead.scale(-6)).add(0, 30, 0).subtract(side.scale(26)), iron); double turned = 0, yaw = v.yaw;
        for (int i = 0; i < 8; i++) { ticks(30); turned += Math.abs(ShipPhysics.wrap(v.yaw - yaw)); yaw = v.yaw; shot("anchor_swing_" + i, 0); say("swing " + i + " turned " + f(Math.toDegrees(turned)) + " lean " + f(Math.toDegrees(v.motion.tilt)) + " pull " + f(v.motion.tension)); }
        check("the ship swings round her anchor in front of the client", Math.toDegrees(turned) > 60, f(Math.toDegrees(turned)) + " degrees"); follow(v, 12, 3, 6, 0, 2, 0); shot("anchor_chain", 0); follow(v, 12, -5, 6, 0, -3, 0); shot("anchor_chain_below", 0);
        on(() -> { sails(l, v, false); }); ticks(160); follow(v, -11, 5, 5, -3, 2, 0); shot("anchor_rest", 0); on(() -> ShipControl.toggleAnchor(l, v, w)); ticks(130); shot("anchor_up", 0);
    }

    private static void flood() throws Exception {
        Vec3 at = berth(0); Vessel v = get(() -> boat(l, me, at, 17, 9, 4, false)); ticks(5); on(() -> { mast(v, Reg.MEDIUM_SAIL.get(), 0, 1, 3); set(v, 1, 1, -3, Blocks.CHEST.defaultBlockState()); set(v, 2, 1, -3, Reg.REINFORCED_FOUNDATION.get().defaultBlockState()); }); ticks(90); quiet(60);
        follow(v, 7, 11, -9, 0, 0, 0); shot("hold_dry", 20); on(() -> l.destroyBlock(on(v, 2, 0, 2), false)); ticks(60); check("the hole lets water in", v.holes.size() == 1 && v.water > 0, v.holes.size() + " holes, " + f(v.water)); shot("hold_leak", 0);
        aboard(v, 0, 1, -4, GameType.ADVENTURE); for (double s : new double[]{.25, .6}) { on(() -> v.water = v.hold() * s); ticks(50); order("look " + f(-Math.toDegrees(v.yaw)) + " 25"); shot("hold_inside_" + (int) (s * 100), 0); say("player wet " + get(me::isInWater) + " at " + f(Ships.toLocal(v.sub(l).logicalPose(), me.position()).subtract(Vec3.atLowerCornerOf(v.core))) + " water at " + f(Ships.profile(v.sub(l)).flood - v.core.getY())); }
        for (double s : new double[]{.3, .6}) { on(() -> v.water = v.hold() * s); follow(v, 7, 11, -9, 0, 0, 0); ticks(60); shot("hold_" + (int) (s * 100), 0); follow(v, 17, 5, 9, 0, 1, 0); shot("hold_out_" + (int) (s * 100), 0); say("lean " + f(Math.toDegrees(v.motion.tilt)) + " water " + f(v.water) + " of " + f(v.hold())); }
        on(() -> Flooding.founder(l, v, v.sub(l))); for (int i = 0; i < 5; i++) { follow(v, 17, 6 + i * 1.5, 9, 0, 0, 0); shot("sinking_" + i, 0); ticks(35); }
        UUID id = v.id; Vec3 last = v.at; for (int i = 0; i < 90 && Fleet.of(l).get(id) != null; i++) { last = v.at; if (i == 3) { follow(v, 13, 3, 10, 0, 1, 0); shot("sinking_under", 0); } ticks(20); }
        check("she becomes a wreck", Fleet.of(l).get(id) == null, "at " + f(last)); Vec3 w = last; stand(l, w.add(15, 5, 12), w); ticks(60); shot("wreck", 30); stand(l, w.add(9, 12, -9), w); ticks(20); shot("wreck_above", 30);
        check("her chest lies in the wreck", get(() -> BlockPos.betweenClosedStream(BlockPos.containing(w).offset(-12, -8, -12), BlockPos.containing(w).offset(12, 8, 12)).anyMatch(p -> l.getBlockState(p).is(Blocks.CHEST))), "");
    }

    private static void storm() throws Exception {
        Vessel v = size(2, berth(0)); on(() -> { storm(9); sails(l, v, true); }); ticks(160); follow(v, 34, 10, 22, 0, 6, 0); shot("storm_ship_0", 15); ticks(40); follow(v, -30, 5, 16, 0, 6, 0); shot("storm_ship_1", 0); follow(v, 60, 32, -60, 0, 0, 0); ticks(20); shot("storm_wide", 10);
        aboard(v, 2, 5, -8, GameType.ADVENTURE); order("look " + f(-Math.toDegrees(v.yaw)) + " 6"); for (int i = 0; i < 3; i++) { ticks(35); shot("storm_deck_" + i, 0); say("aboard " + (Ships.under(me) == v.sub(l)) + " lean " + f(Math.toDegrees(v.motion.tilt))); }
        order("cam THIRD_PERSON_BACK"); ticks(20); shot("storm_deck_third", 0); order("cam FIRST_PERSON"); spectate(); follow(v, 40, 12, -30, 0, 4, 0);
        on(() -> { SeaData d = SeaData.get(srv); WaveState w = Ocean.of(l).state.copy(); Weather.rogue(l, d, w, 18); w.rogueX = v.at.x - w.rogueDirX * 130; w.rogueZ = v.at.z - w.rogueDirZ * 130; Ocean.of(l).state = w; });
        for (int i = 0; i < 9; i++) { ticks(8); shot("storm_rogue_" + i, 0); }
        on(() -> StormDanger.aim(l, SeaData.get(srv), v)); for (int i = 0; i < 9; i++) { ticks(3); shot("storm_bolt_" + i, 0); }
        on(() -> l.setDayTime(18000)); ticks(20); shot("storm_night", 0); check("the ship is still afloat", !v.sinking && v.sub(l) != null, f(v.at));
    }

    private static void hands() throws Exception {
        Vec3 at = berth(0); Vessel r = get(() -> Shipyard.launch(l, Shipyard.berth(l, at), Direction.SOUTH, me)); ticks(20); quiet(60); hold(new ItemStack(Reg.PADDLE.get())); aboard(r, -1, 1, 0, GameType.ADVENTURE); order("hud 1"); double yaw = -Math.toDegrees(r.yaw);
        order("look " + f(yaw + 90) + " 25"); ticks(10); shot("paddle_rest", 15); order("key use 1"); for (int i = 0; i < 5; i++) { ticks(5); shot("paddle_first_" + i, 0); } say("raft speed after paddling " + f(r.speed()));
        order("cam THIRD_PERSON_FRONT"); for (int i = 0; i < 3; i++) { ticks(5); shot("paddle_front_" + i, 0); } order("cam THIRD_PERSON_BACK"); ticks(5); shot("paddle_back", 0); order("key use 0"); order("cam FIRST_PERSON"); check("the client paddles the raft", r.speed() > .8 && r.damage.isEmpty(), "speed through the water " + f(r.speed()) + ", " + r.damage.size() + " damaged"); ticks(60);
        // the hook, thrown and reeled with the real mouse button
        for (Item h : new Item[]{Reg.WOODEN_HOOK.get(), Reg.DIAMOND_HOOK.get()}) {
            String n = h == Reg.WOODEN_HOOK.get() ? "hook_wood" : "hook_diamond"; hold(new ItemStack(h)); order("look " + f(yaw + 60) + " 5"); ticks(10); shot(n + "_ready", 0); order("key use 1"); ticks(30); order("key use 0"); ticks(12); shot(n + "_out", 0);
            check("the hook flies", get(() -> com.raftime.endlessocean.entity.HookEntity.of(me) != null), ""); order("cam THIRD_PERSON_BACK"); ticks(5); shot(n + "_back", 0); order("cam THIRD_PERSON_FRONT"); order("key use 1"); ticks(6); shot(n + "_reel_front", 0); order("cam FIRST_PERSON"); ticks(4); shot(n + "_reel", 0); ticks(120); order("key use 0"); ticks(5);
            on(() -> { var e = com.raftime.endlessocean.entity.HookEntity.of(me); if (e != null) e.discard(); });
        }
        on(() -> remove(r)); Vessel v = size(1, berth(0)); hold(ItemStack.EMPTY); aboard(v, 0, 3, -6, GameType.ADVENTURE); on(() -> sails(l, v, true)); ticks(100); check("the wheel is taken", get(() -> ShipControl.operate(me, on(v, 0, 3, -5))), ""); ticks(30);
        yaw = -Math.toDegrees(v.yaw); order("look " + f(yaw) + " 12"); shot("wheel_ahead", 0); order("look " + f(yaw) + " 38"); shot("wheel_down", 0); order("key right 1"); for (int i = 0; i < 4; i++) { ticks(6); shot("wheel_turning_" + i, 0); }
        check("the client's own key turns the rudder", v.rudder > .3, f(v.rudder)); order("cam THIRD_PERSON_BACK"); ticks(10); shot("wheel_back", 0); order("cam THIRD_PERSON_FRONT"); ticks(4); shot("wheel_front", 0); order("key right 0"); order("cam FIRST_PERSON");
        Vec3 before = get(() -> Ships.toLocal(v.sub(l).logicalPose(), me.position())); ticks(60); Vec3 now = get(() -> Ships.toLocal(v.sub(l).logicalPose(), me.position())); check("the helmsman stays at the wheel", now.distanceTo(before) < .3, f(now.distanceTo(before)));
        on(() -> ShipControl.leave(me)); hold(new ItemStack(Reg.HAMMER.get())); BlockPos p = on(v, 0, 2, -3); on(() -> ShipDurability.damage(l, p, 30, ShipDurability.Cause.PLAYER)); order("look " + f(-Math.toDegrees(v.yaw)) + " 62"); ticks(3); order("look " + f(-Math.toDegrees(v.yaw) + 55) + " 50"); ticks(5); order("key use 1"); ticks(12); shot("hammer", 0); order("key use 0");
        // a deck that leans
        on(() -> { for (int z = -4; z <= 4; z++) for (int y = 1; y < 3; y++) if (l.getBlockState(on(v, 2, 0, z)).blocksMotion() && l.getBlockState(on(v, 2, y, z)).isAir()) set(v, 2, y, z, Blocks.IRON_BLOCK.defaultBlockState()); }); ticks(160);
        say("lean " + f(Math.toDegrees(v.motion.tilt))); yaw = -Math.toDegrees(v.yaw); order("look " + f(yaw) + " 5"); shot("lean_first", 0); order("cam THIRD_PERSON_BACK"); ticks(4); shot("lean_third", 0); order("look " + f(yaw + 90) + " 5"); ticks(4); shot("lean_third_side", 0); order("cam FIRST_PERSON"); spectate(); follow(v, 0, 5, 14, 0, 4, 0); shot("lean_out", 0);
    }

    /** Turns the client's view to a spot and throws the hook in its hand there with the real button. */
    private static boolean cast(Supplier<Vec3> at) throws InterruptedException {
        double[] a = get(() -> { Vec3 d = at.get().subtract(me.getEyePosition()); return new double[]{Math.toDegrees(Math.atan2(-d.x, d.z)), -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()))}; }); order("look " + f(a[0]) + " " + f(a[1])); ticks(10); order("key use 1"); for (int i = 0; i < 300 && !get(me::isUsingItem); i++) ticks(1); ticks(8); order("key use 0");
        for (int i = 0; i < 200; i++) { ticks(1); if (get(() -> { var h = com.raftime.endlessocean.entity.HookEntity.of(me); return h != null && h.held(); })) return true; } return false;
    }
    private static boolean hooked() { return get(() -> com.raftime.endlessocean.entity.HookEntity.of(me) != null); }
    /** The real client on a rope, in survival on a server that throws out fliers: up a cliff, under a beam, in the rigging, out of the water; and somebody else on one. */
    private static void grapple() throws Exception {
        check("the server throws out fliers", !srv.isFlightAllowed(), "allow-flight " + srv.isFlightAllowed()); Vec3 b = berth(0).add(0, 0, 60); int x = (int) b.x, z = (int) b.z; BlockState stone = Blocks.STONE.defaultBlockState(), log = Blocks.OAK_LOG.defaultBlockState();
        on(() -> { fill(x - 6, 65, z - 3, x + 13, 65, z + 3, stone); fill(x + 6, 66, z - 3, x + 13, 85, z + 3, stone); fill(x - 40, 86, z - 2, x - 40, 86, z + 2, log); fill(x - 54, 74, z - 2, x - 50, 74, z + 2, stone); }); stand(l, b.add(-10, 25, -30), b); ticks(60); quiet(90);
        order("free"); on(() -> { me.setGameMode(GameType.SURVIVAL); me.getAbilities().flying = false; me.onUpdateAbilities(); me.teleportTo(l, x + .5, 66.1, z + .5, -90, 0); }); hold(new ItemStack(Reg.IRON_HOOK.get())); order("hud 1"); ticks(30); shot("grapple_ready", 10);
        check("the client's hook bites the cliff", cast(() -> new Vec3(x + 6, 85.5, z + .5)), f(me.position())); shot("grapple_hint", 0); order("key forward 1"); order("key use 1"); ticks(4); shot("grapple_reel_first", 0); int t = 0; while (t++ < 500 && !(get(() -> me.onGround() && me.getY() > 85.9))) ticks(1); order("key use 0"); order("key forward 0"); ticks(40); check("and pulls it 20 blocks up onto the top", here() && get(() -> me.getY() > 85.9 && me.getX() > x + 5.7), f(me.position()) + " after " + t + " ticks");
        // the swing, from behind the player and from their eyes
        on(() -> me.teleportTo(l, x - 50.5, 75.1, z + .5, -90, 0)); ticks(30); quiet(40); order("cam THIRD_PERSON_BACK"); check("it bites the beam", cast(() -> new Vec3(x - 39.7, 86, z + .5)), f(me.position())); order("look -90 0"); order("key forward 1"); double lo = 1e9, hi = -1e9; for (int i = 0; i < 60; i++) { ticks(1); if (i % 9 == 0) shot("grapple_swing_" + i / 9, 0); lo = Math.min(lo, me.getX() - x + 39.5); hi = Math.max(hi, me.getX() - x + 39.5); }
        order("key forward 0"); order("cam FIRST_PERSON"); for (int i = 0; i < 200; i++) { ticks(1); if (i % 50 == 20) shot("grapple_swing_first_" + i / 50, 0); lo = Math.min(lo, me.getX() - x + 39.5); hi = Math.max(hi, me.getX() - x + 39.5); } check("it swings under the beam and is not thrown out", here() && hooked() && hi > 4, "from " + f(lo) + " to " + f(hi) + ", hangs at " + f(me.position()));
        order("cam THIRD_PERSON_FRONT"); order("key sneak 1"); ticks(12); order("key sneak 0"); order("key use 1"); ticks(5); shot("grapple_reel_front", 0); order("key use 0"); ticks(30); Vec3 was = me.position(); order("key jump 1"); ticks(20); order("key jump 0"); check("a jump lets go", !hooked(), f(was) + " to " + f(me.position())); order("cam FIRST_PERSON"); ticks(60);
        // somebody else, moved by the server the way their own game would
        ServerPlayer mate = get(() -> { ServerPlayer q = ShipTest.mock(srv, "Mate"); q.setPos(x - 47.5, 78, z + .5); q.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Reg.DIAMOND_HOOK.get())); q.setYRot(-90); q.setYBodyRot(-90); q.setYHeadRot(-90); q.setXRot(-40); com.raftime.endlessocean.grapple.Grapple.TEST.put(q.getUUID(), new com.raftime.endlessocean.grapple.Rider(q, (h, n, over) -> h.told(q, (float) n, over))); ((com.raftime.endlessocean.item.HookItem) q.getMainHandItem().getItem()).throwHook(q, q.getMainHandItem(), 1); return q; });
        stand(l, new Vec3(x - 43, 79, z - 11), new Vec3(x - 42, 80, z)); order("hud 0"); for (int i = 0; i < 90; i++) { on(() -> { if (com.raftime.endlessocean.entity.HookEntity.of(mate) instanceof com.raftime.endlessocean.entity.HookEntity h && h.held()) mate.travel(Vec3.ZERO); }); ticks(1); if (i > 20 && i % 12 == 0) shot("grapple_other_" + i / 12, 0); }
        on(() -> { com.raftime.endlessocean.grapple.Grapple.TEST.clear(); srv.getPlayerList().remove(mate); }); order("hud 1");
        // a ship under way
        Vec3 far = berth(0).add(0, 0, 180); stand(l, far.add(0, 20, -30), far); ticks(100); quiet(60); Vessel v = size(2, far); hold(new ItemStack(Reg.DIAMOND_HOOK.get())); aboard(v, -2.5, 5, 1, GameType.SURVIVAL); on(() -> sails(l, v, true)); ticks(200); Supplier<Vec3> mast = () -> Ships.toWorld(v.sub(l).logicalPose(), Vec3.atLowerCornerOf(v.core).add(.5, 17.5, 5.95)); check("it bites the mast of a ship under way", cast(mast), f(feet(v)) + ", " + f(v.speed()) + " blocks a second"); order("cam THIRD_PERSON_BACK"); order("key use 1"); ticks(3); order("key use 0"); shot("grapple_ship_0", 0); com.raftime.endlessocean.entity.HookEntity.why = ""; double off = 0;
        for (int i = 0; i < 100; i++) { ticks(1); Vec3 q = feet(v); off = Math.max(off, Math.hypot(q.x - .5, q.z - 6)); if (i % 40 == 20) shot("grapple_ship_" + (1 + i / 40), 0); } check("it hangs from the mast as she sails", here() && hooked() && off < 14, "at most " + f(off) + " from the mast, " + f(feet(v)) + " " + com.raftime.endlessocean.entity.HookEntity.why); order("cam FIRST_PERSON"); shot("grapple_ship_first", 0); order("key use 1"); ticks(60); order("key use 0"); check("and comes down in one piece", here(), f(feet(v))); on(() -> remove(v));
    }

    /** Pointing at ships, ghost ships, and a crew at work on a moving deck. */
    private static void crew() throws Exception {
        on(() -> { com.raftime.endlessocean.crew.CrewConfig.SAFE.set(0); com.raftime.endlessocean.crew.CrewConfig.ENEMY_WARNING.set(8); srv.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); if (!com.raftime.endlessocean.crew.Echoes.present()) com.raftime.endlessocean.crew.Echoes.standIn = net.minecraft.world.entity.EntityType.WOLF; });
        Vessel v = size(2, berth(0)); List<net.minecraft.world.entity.Mob> men = new ArrayList<>(); order("hud 1");
        on(() -> { set(v, 2, 5, -9, Blocks.CHEST.defaultBlockState()); if (l.getBlockEntity(on(v, 2, 5, -9)) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c) { c.setItem(0, new ItemStack(Reg.AMMO.get(com.raftime.endlessocean.combat.AmmoType.IRON_SHOT).get(), 16)); c.setItem(1, new ItemStack(Reg.AMMO.get(com.raftime.endlessocean.combat.AmmoType.BOLT).get(), 16)); } });
        aboard(v, 2, 5, -7, GameType.CREATIVE); order("look " + f(-Math.toDegrees(v.yaw)) + " 60"); ticks(10); order("pick"); ticks(20); check("middle click on the deck picks the block", get(() -> !me.getMainHandItem().isEmpty()), get(() -> me.getMainHandItem() + "")); aboard(v, 2, 5, -7, GameType.ADVENTURE); hold(ItemStack.EMPTY);
        boolean echo = com.raftime.endlessocean.crew.Echoes.present();
        on(() -> { for (int i = 0; i < 4; i++) { var t = (net.minecraft.world.entity.TamableAnimal) (echo ? net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("echo_warrior", "roman_legionary_echo")) : net.minecraft.world.entity.EntityType.WOLF).create(l); if (!echo) t.setTame(true, true); t.setOwnerUUID(me.getUUID()); Vec3 w = Crew.world(l, on(v, i % 2 == 0 ? -2 : 2, 5, -1 - i)); t.moveTo(w.x, w.y - .4, w.z); l.addFreshEntity(t); men.add(t); } sails(l, v, true); });
        ticks(60); shot("crew_hint", 0); order("click " + men.get(0).getId()); ticks(20); check("a right click signs one on", get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size()) == 1, ""); on(() -> { for (var m : men.subList(1, 4)) com.raftime.endlessocean.crew.Crews.sign(me, m); }); ticks(200); check("the crew signs on", get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size()) == 4, "echoes " + echo + ", " + get(() -> com.raftime.endlessocean.crew.Crews.hands(v.id).size())); order("look " + f(-Math.toDegrees(v.yaw)) + " 12"); ticks(5); shot("crew_deck", 0); order("cam THIRD_PERSON_BACK"); ticks(5); shot("crew_deck_third", 0); order("cam FIRST_PERSON");
        for (int i = 0; i < 40; i++) ticks(5); check("and stays aboard under way", get(() -> men.stream().allMatch(m -> m.isAlive() && Ships.under(m) == v.sub(l))), "speed " + f(v.speed()));
        order("far 12"); on(() -> sails(l, v, false)); ticks(100);
        Vessel g = null; for (int i = 0; i < 8 && g == null; i++) { g = get(() -> com.raftime.endlessocean.crew.Raiders.spawn(l, v, EnemyYard.Type.WARSHIP, 5)); if (g == null) ticks(60); } check("an enemy ship comes", g != null, ""); if (g == null) return; Vessel h = g; ticks(60); quiet(40);
        order("aim " + h.id); ticks(4); order("aim " + h.id); shot("ghost_far", 0); order("pick"); ticks(20); check("middle click on it marks it", h.id.equals(get(() -> com.raftime.endlessocean.crew.Crews.marked(v.id))), "at " + f(h.at.distanceTo(v.at)) + " blocks"); order("aim " + h.id); ticks(6); shot("ghost_marked", 0);
        for (int i = 0; i < 120 && h.at.distanceTo(v.at) > 45 && Fleet.of(l).get(h.id) != null; i++) ticks(10); say("ghost at " + f(h.at.distanceTo(v.at))); order("aim " + h.id); ticks(3); shot("ghost_near", 0);
        long was = com.raftime.endlessocean.crew.Raiders.LAST_WARNING; for (int i = 0; i < 300 && com.raftime.endlessocean.crew.Raiders.LAST_WARNING == was; i++) ticks(2); check("its guns warn", com.raftime.endlessocean.crew.Raiders.LAST_WARNING != was, ""); order("aim " + h.id); for (int i = 0; i < 4; i++) { ticks(5); shot("ghost_warning_" + i, 0); }
        spectate(); order("hud 0"); follow(h, 16, 9, 18, 0, 5, 0); shot("ghost_bow", 10); follow(h, -20, 6, -10, 0, 5, 0); shot("ghost_side", 0); on(() -> l.setDayTime(15000)); ticks(10); shot("ghost_night", 0); follow(v, 30, 16, -24, 0, 4, 0); ticks(20); shot("ghost_battle", 0);
        on(() -> { for (var m : men) m.discard(); });
    }

    private static void temples() throws Exception {
        order("far 14"); Atlas a = Isles.of(l); List<Isle> all = new ArrayList<>(); if (a.temple() != null) all.add(a.temple());
        for (IsleType t : new IsleType[]{IsleType.HEART_OF_THE_TIDE, IsleType.STORMSPIRE}) get(() -> a.near(0, 0, 9000).stream().filter(q -> q.type() == t).min(Comparator.comparingDouble(q -> Math.hypot(q.x, q.z)))).ifPresent(all::add);
        for (Isle i : all) {
            String n = i.type().name().toLowerCase(Locale.ROOT); stand(l, new Vec3(i.x, 170, i.z), new Vec3(i.x + 40, 63, i.z)); ticks(700); double r = i.radius();
            for (int k = 0; k < 2; k++) { double q = .7 + k * 2.4; stand(l, new Vec3(i.x + Math.cos(q) * (r + 25), 76, i.z + Math.sin(q) * (r + 25)), new Vec3(i.x, 92, i.z)); ticks(200); quiet(100); shot("temple_" + n + "_" + k, 0); }
        }
    }

    /** The guardian of the End temple shows itself: once from the bird's-eye view at the wheel, once from the deck. The world runs slowly while it flies, for this machine draws few frames. */
    private static void guardian() throws Exception {
        order("far 10"); Atlas a = Isles.of(l); Isle i = a.temple(); double r = 205; Vec3 at = new Vec3(i.x + Math.cos(2.2) * r, 63, i.z + Math.sin(2.2) * r); stand(l, at.add(0, 20, -30), at); on(() -> com.raftime.endlessocean.boss.Temple.settle(l, true)); ticks(200); quiet(120); Vessel v = helmed(1, at); on(() -> EOConfig.STORM_DAMAGE.set(0.0));
        for (int k = 0; k < 3; k++) {
            String n = k == 0 ? "guardian_bird" : k == 1 ? "guardian_deck" : "guardian_night"; if (k == 2) on(() -> l.setDayTime(18000)); if (k != 1) { take(v, 1, "", 0); ticks(200); } else { on(() -> ShipControl.leave(me)); ticks(60); aboard(v, 1, 3, 5, GameType.ADVENTURE); order("hud 1"); ticks(100); } quiet(60); shot(n + "_before", 0); on(() -> com.raftime.endlessocean.boss.Temple.settle(l, false));
            for (int q = 0; q < 200 && get(() -> beast() == null); q++) ticks(2); check(n + ": it comes", get(() -> beast() != null), ""); on(() -> srv.tickRateManager().setTickRate(8));
            int m = 0; for (int q = 0; q < 200 && get(() -> beast() != null && beast().getY() < 58); q++) { if (q % 12 == 5 && m < 5) { see(k); shot(n + "_signs_" + m++, 0); } ticks(2); }
            on(() -> srv.tickRateManager().setTickRate(3)); for (int q = 0; q < 9; q++) { see(k); shot(n + "_leap_" + q, 0); say(n + " leap " + q + ": " + get(() -> beast() == null ? "gone" : f(beast().position())) + ", ship " + f(v.at)); ticks(6); }
            on(() -> srv.tickRateManager().setTickRate(20)); ticks(40); see(k); shot(n + "_roar", 0); ticks(200); see(k); shot(n + "_fight", 0); on(() -> { com.raftime.endlessocean.boss.Encounter.dismiss(l, SeaData.get(srv)); com.raftime.endlessocean.boss.Temple.settle(l, true); }); ticks(100);
        }
    }
    private static net.minecraft.world.entity.Entity beast() { UUID b = SeaData.get(srv).bossId; return b == null ? null : l.getEntity(b); }
    /** From the deck one looks at it. */
    private static void see(int k) throws InterruptedException { if (k != 1) return; Vec3 d = get(() -> beast() == null ? null : beast().position().add(0, 2, 0).subtract(me.getEyePosition())); if (d == null) return; order("look " + f(Math.toDegrees(Math.atan2(-d.x, d.z))) + " " + f(-Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())))); ticks(1); }

    private static Vec3 feet(Vessel v) { return get(() -> v.sub(l) == null ? null : Ships.toLocal(v.sub(l).logicalPose(), me.position()).subtract(Vec3.atLowerCornerOf(v.core))); }
    private static boolean here() { return get(() -> srv.getPlayerList().getPlayers().contains(me) && me.connection.isAcceptingMessages()); }
    /** A real client dies on their own ship under way, presses the button and has to stay on her deck: a raft and a ship with a hold, ten seconds each, as server and client see it. */
    private static void respawned() throws Exception {
        for (int k = 0; k < 2; k++) {
            Vessel v = size(k, berth(0)); String n = NAMES[k] + " ship"; on(() -> { v.owner = me.getUUID(); v.ownerName = me.getScoreboardName(); Fleet.of(l).setDirty(); }); aboard(v, k == 0 ? 1 : 2, k == 0 ? 1 : 3, k == 0 ? -1 : -3, GameType.SURVIVAL); on(() -> sails(l, v, true)); ticks(200);
            check("the " + n + " makes way before the death", v.speed() > 1, f(v.speed()) + " blocks a second"); ServerPlayer old = me; Vec3 died = get(() -> v.at); on(() -> { old.getInventory().clearContent(); old.setInvulnerable(false); old.kill(); }); check("they are dead", get(old::isDeadOrDying), "");
            // the client presses Respawn by itself after two seconds; sails that close over an empty deck are set again, for she is to be under way
            ServerPlayer now = old; for (int i = 0; i < 120 && (now == null || now == old || !now.isAlive()); i++) { ticks(5); now = get(() -> { sails(l, v, true); return srv.getPlayerList().getPlayers().stream().findFirst().orElse(null); }); }
            check("they came back", now != null && now != old && now.isAlive(), now + ""); if (now == null || now == old) { on(() -> remove(v)); continue; } me = now; on(() -> me.setInvulnerable(true)); order("hud 0"); double pace = v.speed(); Vec3 from = get(() -> v.at);
            ticks(10); Vec3 a = feet(v), b = a; shot("respawn_" + NAMES[k] + "_0", 0); double most = 0; int wet = 0, off = 0; StringBuilder line = new StringBuilder(); // the first look is half a second after
            for (int i = 1; i <= 10 && here(); i++) {
                ticks(20); order("ondeck " + v.id + " " + NAMES[k] + " " + i); b = feet(v); if (b == null) { off++; break; } if (get(me::isInWater)) wet++; if (!get(() -> Ships.under(me) == v.sub(l))) off++; most = Math.max(most, b.distanceTo(a)); line.append(i).append(" s: ").append(f(b)).append(" (").append(f(b.subtract(.5, 1, .5).length())).append(" from the core); ");
            }
            check("back on the " + n + " under way, and there for ten seconds", here() && get(me::isAlive) && a != null && off == 0 && wet == 0 && most < 1, "moved " + f(most) + ", " + off + " looks off her, " + wet + " in the water; " + line); check("  the client was not thrown out", here(), ""); double far = get(() -> v.at).distanceTo(from);
            check("  she was under way all the while", far > 8, f(far) + " blocks since they came back, " + f(from.distanceTo(died)) + " before it, " + f(pace) + " blocks a second then"); shot("respawn_" + NAMES[k] + "_10", 0); on(() -> remove(v)); ticks(20);
        }
    }
    /** A real client in survival on ships under way, on a server that throws out fliers. */
    private static void deck() throws Exception {
        check("the server throws out fliers", !srv.isFlightAllowed(), "allow-flight " + srv.isFlightAllowed());
        for (int k : new int[]{2, 0, 1}) {
            Vessel v = size(k, berth(0)); int d = new int[]{1, 3, 5}[k]; double px = k == 0 ? 1 : 2, pz = k == 0 ? -1 : -3; aboard(v, px, d, pz, GameType.SURVIVAL); order("trace 1"); on(() -> sails(l, v, true)); ticks(200); Vec3 a = feet(v); double most = 0, air = 0, fast = 0;
            for (int i = 0; i < 60; i++) { ticks(10); Vec3 b = feet(v); if (b == null) break; most = Math.max(most, b.distanceTo(a)); fast = Math.max(fast, v.speed()); if (!get(me::onGround)) air++; }
            check("standing on the " + NAMES[k] + " ship under way", here() && most < .5, "moved " + f(most) + " on deck in 30 s at up to " + f(fast) + " blocks a second, off the ground in " + (int) air + " of 60 looks");
            order("look " + f(-Math.toDegrees(v.yaw)) + " 10"); a = feet(v); order("key jump 1"); ticks(60); order("key jump 0"); ticks(25); Vec3 b = feet(v); check("jumping on it", here() && b.subtract(a).horizontalDistance() < .8 && Math.abs(b.y - a.y) < .3, f(b.subtract(a)));
            if (k == 0) { on(() -> remove(v)); ticks(5); continue; }
            a = feet(v); order("key forward 1"); ticks(20); order("key forward 0"); ticks(15); b = feet(v); check("walking forward on it", here() && Math.abs(b.z - a.z) > 1 && Math.abs(b.z - a.z) < 7 && Math.abs(b.x - a.x) < 1.2, f(b.subtract(a)));
            // an anchor thrown at speed, the ship whipping round it
            aboard(v, px, d, pz, GameType.SURVIVAL); ticks(20); a = feet(v); most = 0; BlockPos w = k == 1 ? on(v, -3, 4, 0) : on(v, -5, 6, 0); on(() -> { v.rudder = 1; ShipControl.toggleAnchor(l, v, w); }); for (int i = 0; i < 24; i++) { ticks(10); most = Math.max(most, feet(v).distanceTo(a)); }
            check("standing while the anchor swings her round", here() && most < 1.5, "moved " + f(most) + ", spin " + f(Math.toDegrees(v.motion.wy)) + " degrees a second"); on(() -> ShipControl.toggleAnchor(l, v, w));
            on(() -> { EOConfig.STORM_DAMAGE.set(0.0); storm(8); }); ticks(80); aboard(v, px, d, pz, GameType.SURVIVAL); ticks(20); a = feet(v); most = air = 0; for (int i = 0; i < 40; i++) { ticks(10); b = feet(v); most = Math.max(most, b.distanceTo(a)); if (!get(me::onGround)) air++; }
            check("standing through a storm of 8 blocks", here() && most < 4 && get(() -> Ships.under(me) == v.sub(l)), "moved " + f(most) + ", off the ground in " + (int) air + " of 40 looks, lean " + f(Math.toDegrees(v.motion.tilt))); shot("deck_storm_" + NAMES[k], 0);
            on(() -> { EOConfig.STORM_DAMAGE.set(1.0); calm(); }); ticks(5); on(() -> remove(v)); ticks(20);
        }
    }

    /** The same on a server that manages ten ticks a second or fewer, now and then stands still, and has to make the sea as she sails. */
    private static void lagging() throws Exception {
        for (int k : new int[]{2, 0}) for (int ms : new int[]{100, 200}) {
            lag = 0; Vessel v = size(k, berth(0)); aboard(v, k == 0 ? 1 : 2, new int[]{1, 3, 5}[k], k == 0 ? -1 : -3, GameType.SURVIVAL); on(() -> sails(l, v, true)); ticks(100); Vec3 a = feet(v), from = v.at; lag = ms; double most = 0, fast = 0; int air = 0, slow = 0, n = 40000 / ms;
            // twice as fast as her sails allow, so that she runs into sea that is not there yet
            for (int i = 0; i < n / 4; i++) { int q = i; on(() -> { ShipPhysics.shove(v, net.minecraft.util.Mth.clamp(Math.sin(v.yaw) * 11 * v.edge - v.motion.vx, -1, 1), net.minecraft.util.Mth.clamp(Math.cos(v.yaw) * 11 * v.edge - v.motion.vz, -1, 1), 0); if (q % 25 == 24) try { Thread.sleep(1500); } catch (InterruptedException x) { } }); ticks(4); Vec3 b = feet(v); if (b == null) break; most = Math.max(most, b.distanceTo(a)); fast = Math.max(fast, v.speed()); if (!get(me::onGround)) air++; if (v.edge < 1) slow++; }
            lag = 0; ticks(40); Vec3 b = feet(v); double end = b == null ? 999 : b.distanceTo(a);
            check("standing on the " + NAMES[k] + " ship, " + (50 + ms) + " ms a tick and pauses", here() && most < 2 && end < 1, "at most " + f(most) + " away, in the end " + f(end) + ", up to " + f(fast) + " blocks a second, " + f(v.at.subtract(from).horizontalDistance()) + " blocks sailed, off the ground in " + air + " and held back in " + slow + " of " + n / 4 + " looks"); shot("lag_" + NAMES[k] + "_" + ms, 0); on(() -> remove(v)); ticks(20);
        }
    }

    private static void sound() throws Exception {
        order("assets"); order("sounds"); ticks(200); Vec3 at = berth(0).add(0, 0, 150); stand(l, at.add(0, 20, -30), at); ticks(60); List<Vessel> all = new ArrayList<>(); for (int i = 0; i < 4; i++) { int q = i; all.add(get(() -> boat(l, me, at.add((q - 1.5) * 16, 0, 0), 13, 7, 2, false))); ticks(10); }
        on(() -> { for (Vessel v : all) { mast(v, Reg.MEDIUM_SAIL.get(), 0, 1, 2); set(v, -1, 1, -3, Reg.CANNON.get().defaultBlockState()); } }); ticks(90); aboard(all.get(1), 1, 1, -2, GameType.ADVENTURE); say("sound: aboard at rest"); ticks(160); on(() -> { for (Vessel v : all) sails(l, v, true); }); say("sound: four ships under sail"); ticks(400);
        on(() -> storm(9)); say("sound: storm"); ticks(300); on(() -> StormDanger.gust(l, SeaData.get(srv), 1)); ticks(140); on(() -> remove(all.get(1))); say("sound: the ship under the player is gone"); ticks(100); on(ClientDemo::calm); say("sound: calm"); ticks(200);
        Isle i = Isles.of(l).start(); on(() -> { me.setGameMode(GameType.SPECTATOR); var p = l.getSharedSpawnPos(); me.teleportTo(l, p.getX(), p.getY(), p.getZ(), 0, 0); }); say("sound: on the beach"); ticks(300);
    }

    private static void nether() throws Exception {
        ServerLevel hell = srv.getLevel(net.minecraft.world.level.Level.NETHER); stand(hell, new Vec3(8, 60, 8), new Vec3(30, 32, 30)); ticks(400);
        BlockPos b = get(() -> { for (int r = 0; r < 140; r += 5) for (int k = 0; k < 24; k++) { int x = (int) (8 + Math.cos(k * .26) * r), z = (int) (8 + Math.sin(k * .26) * r); if (!hell.hasChunk(x >> 4, z >> 4)) continue; boolean open = true; for (int i = -8; i <= 8 && open; i += 4) for (int j = -8; j <= 8 && open; j += 4) open = hell.getBlockState(new BlockPos(x + i, 31, z + j)).is(Blocks.LAVA) && hell.getBlockState(new BlockPos(x + i, 40, z + j)).isAir(); if (!open) continue; BlockPos q = Shipyard.berth(hell, new Vec3(x, 31.5, z)); if (q != null) return q; } return null; });
        check("a berth on the lava", b != null, b + ""); if (b == null) return; Vessel v = get(() -> Shipyard.launch(hell, b, Direction.NORTH, me)); check("an obsidian raft", v != null, ""); if (v == null) return; ticks(20);
        on(() -> { for (int x = -2; x <= 2; x++) for (int z = -4; z <= 3; z++) if (hell.getBlockState(v.core.offset(x, 0, z)).isAir()) hell.setBlock(v.core.offset(x, 0, z), Blocks.OBSIDIAN.defaultBlockState(), 3); for (int y = 1; y <= 2; y++) for (int z = -4; z <= 3; z++) for (int x = -2; x <= 2; x++) if (Math.abs(x) == 2 || z == -4 || z == 3) hell.setBlock(v.core.offset(x, y, z), (y == 2 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState(), 3); for (int i = 0; i < 5; i++) hell.setBlock(v.core.offset(0, 1 + i, -2), Reg.SAIL.get().defaultBlockState().setValue(SailBlock.FACING, Direction.NORTH).setValue(SailBlock.PART, i), 3); }); ticks(90);
        quiet(60); on(() -> sails(hell, v, true)); ticks(30); Vec3 at = v.at; stand(hell, at.add(9, 5, 8), at.add(0, 2, 0)); ticks(40); shot("nether_ship_0", 40); stand(hell, at.add(-7, 7, -5), at); ticks(10); shot("nether_ship_1", 10); stand(hell, v.at.add(-1, 9, 5), v.at); ticks(10); shot("nether_ship_2", 10); stand(hell, v.at.add(0, 3.1, 2.4), v.at.add(5, 2.2, -12)); ticks(8); shot("nether_sea", 10); say("nether ship at " + f(v.at) + " lava at " + Ocean.rest(hell));
        order("free"); on(() -> { me.setGameMode(GameType.ADVENTURE); me.setInvulnerable(true); ShipSpots.put(me, v.sub(hell), Vec3.atBottomCenterOf(v.core.above()).add(1, 0, 1)); }); ticks(60); shot("nether_aboard", 0); check("a player stands on it unharmed", get(() -> me.onGround() && !me.isInLava() && me.getRemainingFireTicks() <= 0), f(me.position())); on(() -> { me.setGameMode(GameType.SPECTATOR); Fleet.of(hell).close(hell, v); me.teleportTo(l, 0, 120, 0, 0, 0); }); ticks(40);
    }
}
