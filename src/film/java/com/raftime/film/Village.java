package com.raftime.film;

import com.raftime.endlessocean.isles.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.*;

import java.io.File;
import java.util.*;

/** Single pictures of the people of the islands, no ship and no film clock: the world is stopped with the game's own tick freeze and drawn until it has settled. */
final class Village {
    private Village() {}
    private static final Minecraft mc = Minecraft.getInstance();
    private static net.minecraft.server.level.ServerLevel l() { return Stage.l; }
    private static void say(String s) { Stage.say(s); }

    static void run(String what) throws Exception {
        say("take " + what);
        Reel.resting = true; int far = Integer.getInteger("endlessocean.filmfar", 12);
        mc.submit(() -> { wide = mc.getWindow().getWidth(); high = mc.getWindow().getHeight(); mc.options.pauseOnLostFocus = false; mc.options.renderDistance().set(far); mc.options.fov().set(60); mc.options.hideGui = true; mc.setScreen(null); }).join();
        Stage.on(() -> { var r = Stage.srv.getGameRules(); for (var k : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOMOBSPAWNING)) r.getRule(k).set(false, Stage.srv); l().setWeatherParameters(12000, 0, false, false); com.raftime.endlessocean.crew.CrewConfig.ENEMIES.set(false); Stage.sea(.4); Stage.me.setInvulnerable(true); Stage.me.setGameMode(GameType.SPECTATOR); });
        switch (what) { case "dig" -> dig(); case "trade" -> { settle(); trade(); } default -> { settle(); life(); } }
    }

    // ---- the place and its people
    private static Isle isle; private static BlockPos bell;
    /** The first settlement from the middle of the world that has a bell and enough people. */
    private static void settle() throws Exception {
        List<Isle> all = new ArrayList<>(Isles.of(l()).near(0, 0, 5000)); all.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))); int most = 0; long t0 = System.currentTimeMillis();
        for (Isle i : all) { if (!i.drawn()) continue; int n = i.places("resident").size(); if (n > 0) say("settlement " + i + ", " + n + " people, bells " + i.places("bell").size()); if (n > most && !i.places("bell").isEmpty()) { most = n; isle = i; } if (most >= 6 || System.currentTimeMillis() - t0 > 600_000) break; }
        if (isle == null) throw new IllegalStateException("no settlement"); bell = isle.places("bell").get(0).pos(); say("we go to " + isle + ", bell " + bell);
        Stage.on(() -> { l().setDayTime(3000); Stage.me.teleportTo(l(), bell.getX() + .5, bell.getY() + 14, bell.getZ() + .5, 0, 60); });
        for (int i = 0; i < 150; i++) { Stage.ticks(20); if (people().size() >= most) break; } say("moved in: " + people().size() + " of " + most);
    }
    private static List<Villager> people() { return Stage.get(() -> l().getEntitiesOfClass(Villager.class, new AABB(bell).inflate(110), v -> v.isAlive())); }
    private static void life() throws Exception {
        for (int k = 0; k < 2; k++) {
            int n = k; Stage.on(() -> l().setDayTime(n == 0 ? 3000 : 9500)); Stage.ticks(20 * 100); freeze(true); List<Villager> all = people(); for (Villager v : all) say((n == 0 ? "work " : "bell ") + v.getName().getString() + " at " + v.blockPosition() + ", " + v.getBrain().getActiveNonCoreActivity().map(Object::toString).orElse("-"));
            List<View> views = new ArrayList<>(); for (Villager v : all) { View b = Stage.get(() -> best(v, all, n == 0, false)); if (b != null) views.add(b); } views.sort(Comparator.comparingDouble(q -> -q.score)); int taken = 0; List<View> had = new ArrayList<>();
            for (View q : views) { if (taken >= 3) break; if (had.stream().anyMatch(o -> o.at.distanceTo(q.at) < 5)) continue; had.add(q); say("view " + q); stand(q); picture((n == 0 ? "work_" : "bell_") + taken++); }
            freeze(false);
        }
    }
    private static void freeze(boolean on) { Stage.on(() -> Stage.srv.tickRateManager().setFrozen(on)); }

    // ---- where to stand
    private record View(Vec3 eye, Vec3 at, double score) {}
    private static final double[] FAR = {2.8, 3.8, 5, 6.5}, UP = {1.7, 2.6, 3.8};
    /** The place around somebody from which most people, and houses behind them, are seen with the sun at one's back. For a trade: on one's own feet and near. */
    private static View best(Villager v, List<Villager> all, boolean morning, boolean near) {
        View b = null; Vec3 at = v.position().add(0, 1.35, 0);
        for (int a = 0; a < 32; a++) for (double d : near ? new double[]{2.1, 2.6} : FAR) for (double up : near ? new double[]{1.62} : UP) {
            double w = a * Math.PI / 16; Vec3 eye = v.position().add(Math.sin(w) * d, up, Math.cos(w) * d), look = at.subtract(eye).normalize(), flat = new Vec3(look.x, 0, look.z).normalize(); if (!l().noCollision(new AABB(eye, eye).inflate(.35)) || !clear(eye, at)) continue;
            if (near) { BlockPos f = BlockPos.containing(eye.x, v.getY() + .01, eye.z); if (l().getBlockState(f.below()).getCollisionShape(l(), f.below()).isEmpty() || !l().noCollision(new AABB(eye.x - .3, v.getY() + .01, eye.z - .3, eye.x + .3, v.getY() + 1.8, eye.z + .3))) continue; }
            double s = flat.x * (morning ? -1 : 1) - 2.5 * look.dot(Vec3.directionFromRotation(0, v.yBodyRot)) /* faces, not backs */ + (l().canSeeSky(v.blockPosition().above()) ? 2 : 0) + (l().canSeeSky(BlockPos.containing(eye)) ? 1 : 0); for (Villager o : all) { Vec3 q = o.position().add(0, 1.35, 0), e = q.subtract(eye); if (o != v && e.length() < 16 && e.normalize().dot(look) > .8 && clear(eye, q)) s += 2.2 - e.length() * .08 - .7 * e.normalize().dot(Vec3.directionFromRotation(0, o.yBodyRot)); }
            for (int i = -4; i <= 4; i++) for (int j = -3; j <= 2; j++) { double r = i * Math.toRadians(11); Vec3 q = new Vec3(flat.x * Math.cos(r) - flat.z * Math.sin(r), j * .17, flat.x * Math.sin(r) + flat.z * Math.cos(r)); BlockHitResult h = l().clip(new ClipContext(eye, eye.add(q.scale(40)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, Stage.me)); if (h.getType() == HitResult.Type.MISS) continue; double z = h.getLocation().distanceTo(eye); if (z < 2.4) s -= .8; else if (z > 5 && built(l().getBlockState(h.getBlockPos()))) s += .16; }
            if (b == null || s > b.score) b = new View(eye, at, s);
        }
        return b;
    }
    private static boolean built(BlockState s) { return s.is(BlockTags.PLANKS) || s.is(BlockTags.STAIRS) || s.is(BlockTags.SLABS) || s.is(BlockTags.LOGS) || s.is(BlockTags.DOORS) || s.is(BlockTags.WALLS) || s.is(BlockTags.FENCES) || s.is(BlockTags.TRAPDOORS); }
    private static boolean clear(Vec3 a, Vec3 b) { return l().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, Stage.me)).getType() == HitResult.Type.MISS; }
    private static float yaw(Vec3 d) { return (float) Math.toDegrees(Math.atan2(-d.x, d.z)); } private static float pitch(Vec3 d) { return (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())); }
    private static void stand(View q) throws InterruptedException { Vec3 d = q.at.subtract(q.eye); Stage.on(() -> { Stage.me.setGameMode(GameType.SPECTATOR); Stage.me.teleportTo(l(), q.eye.x, q.eye.y - 1.62, q.eye.z, yaw(d), pitch(d)); }); Stage.ticks(20); }

    // ---- a trade, opened the way a player does it
    private static void trade() throws Exception {
        Stage.on(() -> l().setDayTime(9500)); Stage.ticks(20 * 100); List<Villager> all = people(); Villager who = null; View b = null; for (Villager v : all) { View q = Stage.get(() -> com.raftime.endlessocean.echo.Quests.line(v, Stage.me) == null ? null : best(v, all, false, true)); if (q != null && (b == null || q.score > b.score)) { b = q; who = v; } }
        if (b == null) { say("FAIL nobody with a quest can be reached"); return; } View q = b; Villager v = who; say("trade with " + v.getName().getString() + ", " + q);
        // the window covers the middle, so the person stands to the left of it
        Vec3 d = q.at.subtract(q.eye); Stage.on(() -> { v.setNoAi(true); v.setYRot(yaw(d.reverse())); v.setYHeadRot(yaw(d.reverse())); v.setYBodyRot(yaw(d.reverse())); Stage.me.setGameMode(GameType.SURVIVAL); Stage.me.getInventory().clearContent(); Stage.me.teleportTo(l(), q.eye.x, v.getY(), q.eye.z, yaw(d) + 33, 4); }); Stage.ticks(40);
        mc.submit(() -> { mc.options.guiScale().set(3); mc.resizeDisplay(); }).join(); settleView();
        var open = com.raftime.endlessocean.test.ClientTest.class.getDeclaredField("screens"); open.setAccessible(true); open.set(null, true); // the test client shuts every window otherwise
        Stage.on(() -> say("the click: " + Stage.me.interactOn(v, InteractionHand.MAIN_HAND)));
        for (int i = 0; i < 100 && !(mc.screen instanceof MerchantScreen s && !s.getMenu().getOffers().isEmpty()); i++) Stage.ticks(10); if (!(mc.screen instanceof MerchantScreen)) { say("FAIL no trade window: " + mc.screen); return; } grab("trade_top");
        mc.submit(() -> { MerchantScreen s = (MerchantScreen) mc.screen; int n = s.getMenu().getOffers().size(); for (int i = 0; i < n; i++) s.mouseScrolled(s.getGuiLeft() + 40, s.getGuiTop() + 60, 0, -1); double g = mc.getWindow().getGuiScale(); point((s.getGuiLeft() + 44.5) * g, (s.getGuiTop() + 18 + Math.min(n - 1, 6) * 20 + 9.5) * g); say("offers " + n); }).join(); grab("trade_quest");
    }
    private static void point(double x, double y) {
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), x, y);
        try { for (String[] f : new String[][]{{"xpos", "" + x}, {"ypos", "" + y}}) { var q = MouseHandler.class.getDeclaredField(f[0]); q.setAccessible(true); q.setDouble(mc.mouseHandler, Double.parseDouble(f[1])); } } catch (ReflectiveOperationException e) { say("FAIL pointer: " + e); }
    }

    // ---- the brush, through the player's own eyes
    private static void dig() throws Exception {
        BlockPos home = Stage.get(() -> l().getSharedSpawnPos()); Stage.on(() -> { l().setDayTime(4500); Stage.me.teleportTo(l(), home.getX(), home.getY() + 30, home.getZ(), 0, 60); }); Stage.ticks(200);
        List<BlockPos> spots = new ArrayList<>(); for (int r = 0; r <= 14; r++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (Math.max(Math.abs(x), Math.abs(z)) == r) { int cx = (home.getX() >> 4) + x, cz = (home.getZ() >> 4) + z; spots.addAll(Stage.get(() -> { List<BlockPos> o = new ArrayList<>(); for (var e : l().getChunk(cx, cz).getBlockEntities().values()) if (e instanceof net.minecraft.world.level.block.entity.BrushableBlockEntity) o.add(e.getBlockPos().immutable()); return o; })); }
        say("things to brush: " + spots.size() + " near " + home + " " + spots.subList(0, Math.min(12, spots.size()))); BlockPos g = null; Vec3 feet = null; double top = -9;
        for (BlockPos p : spots) for (int a = 0; a < 16; a++) for (int h = 0; h < 3; h++) { double w = a * Math.PI / 8; Vec3 f = Vec3.atBottomCenterOf(p).add(Math.sin(w) * 2.1, h, Math.cos(w) * 2.1); double s = Stage.get(() -> { BlockPos u = BlockPos.containing(f).below(); return !l().getBlockState(p.above()).isAir() || l().getBlockState(u).getCollisionShape(l(), u).isEmpty() || !l().noCollision(new AABB(f.x - .3, f.y + .01, f.z - .3, f.x + .3, f.y + 1.8, f.z + .3)) || !clear(f.add(0, 1.62, 0), Vec3.atCenterOf(p).add(0, .52, 0)) ? -9. : (l().canSeeSky(p.above()) ? 1 : 0) + (clear(Vec3.atCenterOf(p).add(0, .6, 0), Vec3.atCenterOf(p).add(20, 50, 0)) ? 3 : 0) + Math.sin(w) * .5 - weeds(p) * .3; }); if (s > top) { top = s; g = p; feet = f; } }
        if (g == null) { say("FAIL nothing to brush that can be reached"); return; } BlockPos p = g; Vec3 f = feet, d = Vec3.atCenterOf(p).add(0, .45, 0).subtract(f.add(0, 1.62, 0)); say("brush at " + p + " from " + f);
        Stage.on(() -> {
            var key = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("echo_warrior", "archaeology/battlefield_common_viking")); var table = Stage.srv.reloadableRegistries().getLootTable(key); com.raftime.endlessocean.EOConfig.DIG_SHARE.set(5.0);
            var ps = new net.minecraft.world.level.storage.loot.LootParams.Builder(l()).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(p)).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, Stage.me).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ARCHAEOLOGY);
            long seed = 1; while (seed < 5000 && table.getRandomItems(ps, seed).stream().noneMatch(i -> com.raftime.endlessocean.echo.Quests.person(i) != null)) seed++; say("lies in it: " + table.getRandomItems(ps, seed)); ((net.minecraft.world.level.block.entity.BrushableBlockEntity) l().getBlockEntity(p)).setLootTable(key, seed);
            Stage.me.setGameMode(GameType.SURVIVAL); Stage.me.getInventory().clearContent(); Stage.me.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH)); Stage.me.teleportTo(l(), f.x, f.y, f.z, yaw(d), pitch(d)); });
        // the hand is only drawn with the bars; those are left out by a listener
        bars = false; mc.submit(() -> { mc.options.hideGui = false; mc.options.fov().set(62); }).join(); Stage.ticks(60); settleView(); Reel.resting = true;
        for (int want = 2; want <= 3; want++) { mc.submit(() -> mc.options.keyUse.setDown(true)).join(); int dusted = 0; for (int i = 0; i < 600 && dusted < want; i++) { Stage.ticks(1); dusted = Stage.get(() -> l().getBlockState(p).getOptionalValue(BlockStateProperties.DUSTED).orElse(9)); } say("dusted " + dusted); freeze(true); picture("brush_" + want); if (dusted > 3) break; freeze(false); }
    }

    /** Grass and flowers around a block, which hide what lies in it. */
    private static int weeds(BlockPos p) { int n = 0; for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 1, -1), p.offset(1, 1, 1))) if (!l().getBlockState(q).isAir()) n++; return n; }

    // ---- the pictures
    static void box(RenderHighlightEvent.Block e) { if (!bars) e.setCanceled(true); }
    static boolean bars = true; private static int wide, high, frames; private static volatile String name; private static volatile boolean waiting; private static String sections = ""; private static int same; private static long since;
    static void gui(RenderGuiEvent.Pre e) { if (!bars) e.setCanceled(true); }
    /** Draws small until every piece of land in view is built. */
    private static void settleView() throws InterruptedException {
        mc.submit(() -> { org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 384, 216); same = 0; since = System.nanoTime(); waiting = true; Reel.resting = false; }).join(); long t0 = System.currentTimeMillis(); while (waiting && System.currentTimeMillis() - t0 < 900_000) Thread.sleep(50);
        mc.submit(() -> org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), wide, high)).join(); say("built after " + (System.currentTimeMillis() - t0) / 1000 + " s, " + sections);
    }
    private static void picture(String n) throws InterruptedException { settleView(); grab(n); Reel.resting = true; }
    /** Shader packs mix each picture with those before, so some are thrown away first. */
    private static void grab(String n) throws InterruptedException { mc.submit(() -> { frames = 0; name = n; }).join(); while (name != null) Thread.sleep(50); }
    static void after(RenderFrameEvent.Post e) {
        if (waiting) { String s = mc.levelRenderer.getSectionStatistics(); same = Objects.equals(s, sections) && mc.levelRenderer.hasRenderedAllSections() ? same + 1 : 0; sections = s; if (same >= 6 && System.nanoTime() - since > 8e9) waiting = false; }
        String n = name; if (n == null || mc.getMainRenderTarget().width != wide || ++frames < 24) return; new File("film/live").mkdirs();
        try (var i = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { i.writeToFile(new File("film/live/" + n + ".png")); say("picture " + n + " " + i.getWidth() + "x" + i.getHeight()); } catch (java.io.IOException x) { say("FAIL picture: " + x); } name = null;
    }
}
