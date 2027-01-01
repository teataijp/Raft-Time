package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.client.*;
import com.raftime.endlessocean.client.sound.Soundscape;
import com.raftime.endlessocean.ship.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;

import java.io.File;
import java.util.*;

/** The hands and eyes of the automated client run. ClientDemo on the server sends it orders as chat lines that start with a mark; nobody else ever sees them. */
public final class ClientTest {
    private ClientTest() {}
    static final String MARK = "\u0001eo ";
    private static final ArrayDeque<String[]> SHOTS = new ArrayDeque<>(); /** Sodium calls itself done between two batches, so there the count has to hold for a while. */
    private static final boolean SODIUM = net.neoforged.fml.ModList.get().isLoaded("sodium"); private static String stats; private static long since; private static int waited, built, dead, t; private static long asked;
    private static UUID follow; private static Vec3 from, to; private static final Map<String, KeyMapping> KEYS = new HashMap<>(); private static boolean trace;
    private static void say(String s) { System.out.println("[CLIENTTEST] " + s); }
    private static void check(String n, boolean ok, String d) { System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }

    public static void chat(ClientChatReceivedEvent e) {
        String s = e.getMessage().getString(); if (!s.startsWith(MARK)) return; e.setCanceled(true);
        try { order(Minecraft.getInstance(), s.substring(MARK.length()).split(" ")); } catch (Throwable x) { check("order " + s, false, x + ""); x.printStackTrace(); }
    }

    private static void order(Minecraft mc, String[] a) {
        switch (a[0]) {
            // shot NAME [settle seconds]: waits until the chunks in sight are built, at most that long
            case "shot", "wait", "drawn" -> { SHOTS.add(a); if (SHOTS.size() == 1) { waited = 0; asked = System.nanoTime(); } }
            case "opening" -> IntroLook.order(a);
            case "cam" -> mc.options.setCameraType(CameraType.valueOf(a[1]));
            case "hud" -> mc.options.hideGui = a[1].equals("0");
            case "far" -> mc.options.renderDistance().set(Integer.parseInt(a[1]));
            case "fov" -> mc.options.fov().set(Integer.parseInt(a[1]));
            case "key" -> KEYS.get(a[1]).setDown(a[2].equals("1"));
            case "look" -> { mc.player.setYRot(Float.parseFloat(a[1])); mc.player.setXRot(Float.parseFloat(a[2])); mc.player.yRotO = mc.player.getYRot(); mc.player.xRotO = mc.player.getXRot(); }
            // follow SHIP s u a s u a: the eye and what it looks at, to starboard, up and ahead of the core; the frame turns with the ship but never leans
            case "follow" -> { follow = UUID.fromString(a[1]); from = vec(a, 2); to = vec(a, 5); }
            // aim SHIP: turns the view to the middle of a ship. pick: a real press of the middle mouse button, as far as the game can tell
            case "aim" -> { var q = ClientState.FLEET.get(UUID.fromString(a[1])); if (q == null || q.sub() == null) { check("aim", false, "ship not in sight"); return; } var b = q.sub().boundingBox(); Vec3 d = new Vec3((b.minX() + b.maxX()) / 2, b.minY() * .6 + b.maxY() * .4, (b.minZ() + b.maxZ()) / 2).subtract(mc.player.getEyePosition()); order(mc, new String[]{"look", "" + Math.toDegrees(Math.atan2(-d.x, d.z)), "" + -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()))}); }
            case "pick" -> { boolean taken = net.neoforged.neoforge.client.ClientHooks.onMouseButtonPre(2, 1, 0); say("middle mouse " + (taken ? "went to the crew" : "is an ordinary pick block")); if (!taken) KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(2)); }
            // click ENTITY: an empty-handed right click on it
            case "click" -> { var x = mc.level.getEntity(Integer.parseInt(a[1])); if (x == null) { check("click", false, "no such creature here"); return; } mc.gameMode.interact(mc.player, x, net.minecraft.world.InteractionHand.MAIN_HAND); }
            case "waves" -> { EOConfig.WAVES.set(a[1].equals("1")); SeaRenderer.spent = SeaRenderer.frames = 0; }
            // what the moving sea has cost since it was last switched, and how much of it there is
            case "cost" -> { say(String.format(Locale.ROOT, "sea: %.3f ms a frame, %.3f in this run over %d frames, %d quads, %d chunk rebuilds", SeaRenderer.bench(), SeaRenderer.spent / 1e6 / Math.max(1, SeaRenderer.frames), SeaRenderer.frames, SeaRenderer.quads, SeaChunks.rebuilds)); check("the sea is drawn", SeaRenderer.quads > 0 && !SeaRenderer.broken(), SeaRenderer.quads + " quads, " + SeaChunks.strays() + " chunks of ours beyond the waves"); SeaRenderer.spent = SeaRenderer.frames = SeaChunks.rebuilds = 0; }
            // who X Z: who draws the water of a column. again X Z: builds its chunk anew
            case "who" -> { int x = Integer.parseInt(a[1]), z = Integer.parseInt(a[2]); say("water at " + x + " " + z + ": " + mc.level.getBlockState(new BlockPos(x, 62, z)) + ", " + SeaChunks.who(x, z) + ", built " + mc.levelRenderer.isSectionCompiled(new BlockPos(x, 62, z)) + ", player in " + mc.player.chunkPosition()); }
            case "again" -> mc.levelRenderer.setSectionDirty(Integer.parseInt(a[1]) >> 4, 3, Integer.parseInt(a[2]) >> 4);
            // drift VX VZ EYE: flies on by itself, blocks a second at this height, as a ship would; gaps: looks for sea without a surface from now on; report: what it found
            case "echoes" -> { long now = System.nanoTime(); int fps = mc.getFps(); say("echoes: " + a[1] + ": " + com.raftime.endlessocean.client.EchoRenderer.cost() + ", " + fps + " frames a second"); }
            case "drift" -> { drift = a.length < 4 ? null : vec(a, 1); drifted = System.nanoTime(); }
            case "gaps" -> { gaps = looks = seen = holed = theirs = 0; watch = true; }
            case "report" -> { watch = false; if (SeaRenderer.packed()) say("no hole check with a shader pack; look at the pictures"); else check("the sea has a surface as far as one can see", holed == 0 && looks > 5, gaps + " of " + seen + " points without water in " + looks + " looks, " + holed + " of them with a hole larger than a few points; " + theirs + " more where the game draws its own water and had not listed the chunk yet"); }
            // the helm: pace SECONDS a frame counts for; film NAME PICTURES EVERY: pictures of frames in a row; orbit, scroll and perspective go through the game's own mouse and key handling
            // jitter NAME SECONDS: writes down for every frame where the ship and her helmsman really are on the screen, view bobbing and all, as on a screen of 1080 lines
            case "jitter" -> { TRACE.clear(); traced = a[1]; traceUntil = System.nanoTime() + (long) (Double.parseDouble(a[2]) * 1e9); }
            case "pace" -> HelmCamera.pace = Double.parseDouble(a[1]);
            case "lagging" -> { helmed = Integer.parseInt(a[1]); }
            case "film" -> { film = a[1]; frames = Integer.parseInt(a[2]); every = Integer.parseInt(a[3]); filmed = 0; }
            case "orbit" -> mc.player.turn(Double.parseDouble(a[1]) / 0.15, Double.parseDouble(a[2]) / 0.15);
            case "scroll" -> net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new InputEvent.MouseScrollingEvent(0, Double.parseDouble(a[1]), false, false, false, 0, 0));
            case "perspective" -> KeyMapping.click(mc.options.keyTogglePerspective.getKey());
            case "bird" -> { double[] b = HelmCamera.extent(); boolean whole = b != null && b[0] > -1 && b[1] < 1 && b[2] > -1 && b[3] < 1; check("bird's-eye view, " + a[1], whole && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK && mc.gameRenderer.getMainCamera().isDetached() && mc.gameRenderer.getMainCamera().getFluidInCamera() == net.minecraft.world.level.material.FogType.NONE, (b == null ? "not up" : String.format(Locale.ROOT, "ship from %.2f %.2f to %.2f %.2f", b[0], b[2], b[1], b[3])) + "; " + HelmCamera.report()); }
            case "eyes" -> check("own eyes, " + a[1], !HelmCamera.active() && mc.options.getCameraType() == CameraType.FIRST_PERSON && !mc.gameRenderer.getMainCamera().isDetached() && mc.gameRenderer.getMainCamera().getPosition().distanceTo(mc.player.getEyePosition()) < 2, HelmCamera.report());
            // the orders at the wheel: keys and buttons go in where the operating system hands them to the game. screens 1 leaves windows open, which are closed otherwise
            case "screens" -> { screens = a[1].equals("1"); if (!screens && mc.screen != null) mc.setScreen(null); }
            case "gui" -> { mc.options.guiScale().set(Integer.parseInt(a[1])); mc.resizeDisplay(); }
            case "raw" -> mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), Integer.parseInt(a[1]), 0, Integer.parseInt(a[2]), 0);
            case "button" -> say("button " + a[1] + (net.neoforged.neoforge.client.ClientHooks.onMouseButtonPre(Integer.parseInt(a[1]), 1, 0) ? " was taken" : " went on to the game"));
            case "point" -> com.raftime.endlessocean.crew.ActionWheel.move(Double.parseDouble(a[1]) * mc.getWindow().getGuiScale(), Double.parseDouble(a[2]) * mc.getWindow().getGuiScale());
            case "orders" -> { String r = com.raftime.endlessocean.crew.ActionWheel.report(), w = String.join(" ", Arrays.copyOfRange(a, 1, a.length)); check("the action wheel, " + w, r.equals(w), r); }
            case "rival" -> { int n = 0; while (RIVAL.consumeClick()) n++; check("another mod's key on R hears " + a[1] + " presses " + String.join(" ", Arrays.copyOfRange(a, 2, a.length)), n == Integer.parseInt(a[1]), n + ""); }
            case "window" -> check("the window " + a[1] + " is open", mc.screen != null && mc.screen.getClass().getSimpleName().startsWith(a[1]), mc.screen + "");
            case "nowindow" -> check("no window is open", mc.screen == null, mc.screen + "");
            case "slot" -> mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, Integer.parseInt(a[1]), Integer.parseInt(a[2]), net.minecraft.world.inventory.ClickType.valueOf(a[3]), mc.player);
            // hover, press: moves the pointer over a slot of the open window, and clicks there
            case "hover", "press" -> { if (!(mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> c)) { check(a[0], false, "no window"); return; } var q = c.getMenu().getSlot(Integer.parseInt(a[1])); double x = c.getGuiLeft() + q.x + 8, y = c.getGuiTop() + q.y + 8; if (a[0].equals("press")) { c.mouseClicked(x, y, Integer.parseInt(a[2])); c.mouseReleased(x, y, Integer.parseInt(a[2])); } else try { var m = net.minecraft.client.MouseHandler.class.getDeclaredMethod("onMove", long.class, double.class, double.class); m.setAccessible(true); m.invoke(mc.mouseHandler, mc.getWindow().getWindow(), x * mc.getWindow().getGuiScale(), y * mc.getWindow().getGuiScale()); } catch (ReflectiveOperationException r) { check("hover", false, r + ""); } }
            case "type" -> { for (char q : String.join(" ", Arrays.copyOfRange(a, 1, a.length)).toCharArray()) mc.screen.charTyped(q, 0); }
            case "tab" -> check("a click opens tab " + a[1], com.raftime.endlessocean.crew.ActionWheel.tab(Integer.parseInt(a[1])), "");
            case "close" -> { if (mc.screen != null) mc.screen.onClose(); }
            case "battle" -> check("the music hears of a battle: " + a[1], com.raftime.endlessocean.crew.CrewClient.battle() == a[1].equals("1"), "");
            case "label" -> { String q = com.raftime.endlessocean.crew.CrewClient.label(); check("her label is up, " + a[1] + " " + a[2], q != null && q.startsWith(a[1] + " " + a[2] + " "), q + ""); }
            // turns the helm's view until some enemy ship is in the middle
            case "aimbird" -> { for (var q : ClientState.FLEET.values()) if (q.sub() != null && q.sub() != Ships.under(mc.player)) { var c = mc.gameRenderer.getMainCamera(); var b = q.sub().logicalPose().position(); double yaw = Math.toDegrees(Math.atan2(-(b.x() - c.getPosition().x), b.z() - c.getPosition().z)); double far = Math.hypot(b.x() - c.getPosition().x, b.z() - c.getPosition().z), pitch = -Math.toDegrees(Math.atan2(b.y() + 3 - c.getPosition().y, far)); mc.player.turn(net.minecraft.util.Mth.wrapDegrees(yaw - c.getYRot()) / 0.15, (pitch - c.getXRot()) / 0.15); return; } }
            // mates SHIP NUMBER: how many Echoes this client sees, all of them standing on the deck of the ship
            case "ondeck" -> { var q = ClientState.FLEET.get(UUID.fromString(a[1])); if (q == null || q.sub() == null) { check("the client sees the " + a[2] + " ship after " + a[3] + " s", false, "ship not in sight"); return; } Vec3 p = Ships.toLocal(q.sub().logicalPose(), mc.player.position()).subtract(Vec3.atLowerCornerOf(q.is.core())); check("the client sees itself on the " + a[2] + " ship after " + a[3] + " s", Ships.under(mc.player) == q.sub() && !mc.player.isInWater() && mc.player.isAlive() && p.length() < 12, String.format(Locale.ROOT, "at %.2f %.2f %.2f, %.2f from the core, ground %s", p.x, p.y, p.z, p.subtract(.5, 1, .5).length(), mc.player.onGround())); }
            case "mates" -> { var q = ClientState.FLEET.get(UUID.fromString(a[1])); int n = 0, on = 0; StringBuilder d = new StringBuilder(); for (var x : mc.level.entitiesForRendering()) if (com.raftime.endlessocean.crew.Echoes.real(x)) { n++; boolean here = q != null && q.sub() != null && Ships.under(x) == q.sub(); if (here) on++; d.append(' ').append(x.getType().toShortString()).append(here ? "" : " OFF at " + x.position()); } check("this client sees " + a[2] + " Echoes on deck", n == on && on == Integer.parseInt(a[2]), n + " seen, " + on + " on deck:" + d); }
            case "free" -> follow = null;
            case "music" -> { String w = String.join(" ", Arrays.copyOfRange(a, 2, a.length)), q = com.raftime.endlessocean.client.music.Music.state(); check("music, " + a[1].replace('_', ' '), q.equals(w), q + " | " + com.raftime.endlessocean.client.music.Music.report() + " | " + com.raftime.endlessocean.client.music.Music.heard(mc)); }
            case "song" -> { String q = com.raftime.endlessocean.client.music.Music.track(com.raftime.endlessocean.client.music.Score.Part.PIRATE_BATTLE); check("music, " + a[1].replace('_', ' '), q.equals(a[2]), q + " | " + com.raftime.endlessocean.client.music.Music.report()); }
            case "hear" -> { String q = com.raftime.endlessocean.client.music.Music.heard(mc); check("music, " + a[1].replace('_', ' '), q.contains(a[3]) == a[2].equals("1"), q); }
            case "volume" -> mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.valueOf(a[2])).set(Double.parseDouble(a[1]));
            case "vanilla" -> mc.getMusicManager().startPlaying(net.minecraft.sounds.Musics.CREATIVE);
            case "pause" -> { // by the clock, since the server stands still meanwhile
                mc.setScreen(null); mc.pauseGame(false); long ms = Long.parseLong(a[1]); Thread t = new Thread(() -> { try { Thread.sleep(1500); String[] r = new String[1]; mc.submit(() -> { r[0] = com.raftime.endlessocean.client.music.Music.report(); }).join(); Thread.sleep(ms); mc.submit(() -> { String q = com.raftime.endlessocean.client.music.Music.report(); check("a paused game holds its music", mc.isPaused() && q.equals(r[0]), r[0] + " then " + q); mc.setScreen(null); }).join(); } catch (InterruptedException e) { } }); t.setDaemon(true); t.start();
            }
            case "trace" -> trace = a[1].equals("1");
            case "assets" -> assets(mc);
            case "sounds" -> sounds(mc);
            default -> check("order", false, String.join(" ", a));
        }
    }
    private static Vec3 vec(String[] a, int i) { return new Vec3(Double.parseDouble(a[i]), Double.parseDouble(a[i + 1]), Double.parseDouble(a[i + 2])); }

    private static boolean screens; private static final KeyMapping RIVAL = new KeyMapping("endlessocean.test.rival", 82, "key.categories.endlessocean");
    private static Vec3 drift; private static long drifted; private static boolean watch; private static int gaps, looks, seen, holed, theirs, wait, told;
    /** Reads the depth of the finished picture back: wherever a line of sight meets the open sea in a chunk that is on the screen, there must be water and not the bottom or the sky. Shader packs draw elsewhere, so there it cannot be used. */
    public static void look(RenderLevelStageEvent e) {
        if (!watch || SeaRenderer.packed() || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS || ++wait % 6 != 0) return; Minecraft mc = Minecraft.getInstance(); var l = mc.level; if (l == null) return;
        var main = mc.getMainRenderTarget(); int w = main.width, h = main.height; var b = org.lwjgl.system.MemoryUtil.memAllocFloat(w * h);
        try {
            com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, main.frameBufferId); org.lwjgl.opengl.GL11.glReadPixels(0, 0, w, h, org.lwjgl.opengl.GL11.GL_DEPTH_COMPONENT, org.lwjgl.opengl.GL11.GL_FLOAT, b);
            var in = new org.joml.Matrix4d(e.getProjectionMatrix()).mul(new org.joml.Matrix4d(e.getModelViewMatrix())).invert(); Vec3 c = e.getCamera().getPosition(); double sea = 62.89 - c.y, most = (mc.options.getEffectiveRenderDistance() - 1.5) * 16; int n = 0, bad = 0; String first = "";
            if (sea < -2) for (int y = 2; y < h; y += 4) for (int x = 2; x < w; x += 8) {
                double nx = (2.0 * x + 1) / w - 1, ny = (2.0 * y + 1) / h - 1; var far = in.transformProject(new org.joml.Vector3d(nx, ny, .999)); if (far.y >= -1e-3) continue; double t = sea / far.y, px = far.x * t, pz = far.z * t; if (px * px + pz * pz > most * most) continue;
                int bx = (int) Math.floor(px + c.x), bz = (int) Math.floor(pz + c.z); boolean there = true; for (int i = -1; i <= 1 && there; i++) for (int k = -1; k <= 1; k++) there &= l.getChunkSource().hasChunk((bx >> 4) + i, (bz >> 4) + k);
                if (!there || !com.raftime.endlessocean.ocean.Ocean.isOpen(l, bx, bz) || !mc.levelRenderer.isSectionCompiled(new BlockPos(bx, 62, bz))) continue;
                // at so flat an angle a line of sight at the edge of a chunk may as well meet the next one
                boolean edge = false; for (int i = -1; i <= 1 && !edge; i++) for (int k = -1; k <= 1; k++) edge |= !mc.levelRenderer.isSectionCompiled(BlockPos.containing(px + c.x + i * .7, 62, pz + c.z + k * .7)); if (edge) continue; n++;
                float d = b.get(y * w + x); var hit = in.transformProject(new org.joml.Vector3d(nx, ny, 2.0 * d - 1)); if (d < 1 && hit.y > sea - 5) continue; if (!SeaChunks.owed(bx, bz)) { theirs++; continue; } bad++; if (first.isEmpty()) first = String.format(Locale.ROOT, "%.0f blocks off at %d %d: %s", Math.hypot(px, pz), bx, bz, SeaChunks.who(bx, bz));
            }
            looks++; seen += n; gaps += bad; if (bad > 24) holed++; if (bad > 0) { say("gap: " + bad + " of " + n + ", first " + first + "; sheets beyond " + SeaChunks.sheets()); if (bad > 40 && told++ < 6) Screenshot.grab(new File("."), "gap_" + told + ".png", main, q -> {}); }
        } finally { org.lwjgl.system.MemoryUtil.memFree(b); main.bindWrite(false); }
    }

    private static final List<double[]> TRACE = new ArrayList<>(); private static String traced; private static long traceUntil;
    public static void seen(RenderLevelStageEvent e) {
        if (traced == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return; Minecraft mc = Minecraft.getInstance(); BlockPos w = CrewPoses.wheel(mc.player); var q = w == null ? null : ClientState.at(w); var s = q == null ? null : q.sub(); if (s == null) return;
        var pose = s.renderPose(); Vec3 cam = e.getCamera().getPosition(); var m = new org.joml.Matrix4f(e.getProjectionMatrix()).mul(e.getModelViewMatrix()); var b = s.getPlot().getBoundingBox(); float pt = mc.getTimer().getGameTimeDeltaPartialTick(true); BlockPos c = q.is.core();
        Vec3 a = Ships.toLocal(s.lastPose(), new Vec3(mc.player.xOld, mc.player.yOld, mc.player.zOld)), z = Ships.toLocal(s.logicalPose(), mc.player.position()); boolean held = dev.ryanhcode.sable.Sable.HELPER.getTrackingSubLevel(mc.player) == s; Vec3 body = held ? Ships.toWorld(pose, a.lerp(z, pt)) : mc.player.getPosition(pt);
        Vec3[] p = {c.getCenter(), new Vec3(b.minX(), c.getY(), b.minZ()), new Vec3(b.maxX() + 1, c.getY(), b.maxZ() + 1), new Vec3(c.getX() + .5, b.maxY() + 1, c.getZ() + .5), null, w.getCenter()}; double[] r = new double[26]; int i = 0;
        r[i++] = System.nanoTime() / 1e9; r[i++] = mc.getTimer().getRealtimeDeltaTicks() / 20; r[i++] = pt; r[i++] = cam.x; r[i++] = cam.y; r[i++] = cam.z; r[i++] = e.getCamera().getYRot(); r[i++] = e.getCamera().getXRot(); r[i++] = pose.position().x(); r[i++] = pose.position().y(); r[i++] = pose.position().z(); r[i++] = held ? 1 : 0;
        for (Vec3 x : p) { Vec3 o = (x == null ? body : Ships.toWorld(pose, x)).subtract(cam); var v = m.transform(new org.joml.Vector4f((float) o.x, (float) o.y, (float) o.z, 1)); r[i++] = v.x / v.w * 540 * mc.getWindow().getWidth() / mc.getWindow().getHeight(); r[i++] = v.y / v.w * 540; } r[i++] = -Math.toDegrees(ShipPhysics.heading(pose, q.facing())); r[i++] = a.lerp(z, pt).distanceTo(Vec3.atBottomCenterOf(w)); TRACE.add(r);
        if (System.nanoTime() < traceUntil) return; StringBuilder o = new StringBuilder("t,dt,pt,camx,camy,camz,yaw,pitch,shipx,shipy,shipz,held,corex,corey,ax,ay,bx,by,topx,topy,bodyx,bodyy,wheelx,wheely,shipyaw,slip\n"); for (double[] x : TRACE) { for (int k = 0; k < x.length; k++) o.append(k > 0 ? "," : "").append(String.format(Locale.ROOT, "%.5f", x[k])); o.append('\n'); }
        try { java.nio.file.Files.writeString(new File("screenshots", "trace_" + traced + ".csv").toPath(), o); } catch (java.io.IOException x) { say(x + ""); } say("traced " + traced + ", " + TRACE.size() + " frames"); traced = null;
    }
    private static int helmed; private static long watched;
    private static String film; private static int frames, every, filmed;
    public static void before(RenderFrameEvent.Pre e) {
        if (drift != null && Minecraft.getInstance().player instanceof net.minecraft.client.player.LocalPlayer q) { long n = System.nanoTime(); double s = Math.min(.5, (n - drifted) / 1e9); drifted = n; q.setPos(q.getX() + drift.x * s, q.getY() + net.minecraft.util.Mth.clamp(drift.z - q.getEyeHeight() - q.getY(), -5 * s, 5 * s), q.getZ() + drift.y * s); q.xo = q.xOld = q.getX(); q.yo = q.yOld = q.getY(); q.zo = q.zOld = q.getZ(); q.setDeltaMovement(Vec3.ZERO); return; }
        Minecraft mc = Minecraft.getInstance(); if (follow == null || mc.player == null || !mc.player.isSpectator()) return;
        ClientState.Seen s = ClientState.FLEET.get(follow); var b = s == null ? null : s.sub(); if (b == null) return;
        var pose = b.renderPose(e.getPartialTick().getGameTimeDeltaPartialTick(false)); double yaw = ShipPhysics.heading(pose, s.facing());
        Vec3 c = Ships.toWorld(pose, s.is.core().getCenter()), eye = spot(c, yaw, from), look = spot(c, yaw, to).subtract(eye); var p = mc.player;
        p.setPos(eye.x, eye.y - p.getEyeHeight(), eye.z); p.xo = p.xOld = p.getX(); p.yo = p.yOld = p.getY(); p.zo = p.zOld = p.getZ(); p.setDeltaMovement(Vec3.ZERO);
        p.setYRot((float) Math.toDegrees(Math.atan2(-look.x, look.z))); p.setXRot((float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()))); p.yRotO = p.getYRot(); p.xRotO = p.getXRot(); p.yHeadRot = p.yHeadRotO = p.getYRot();
    }
    private static Vec3 spot(Vec3 c, double yaw, Vec3 q) { return new Vec3(c.x - Math.cos(yaw) * q.x + Math.sin(yaw) * q.z, c.y + q.y, c.z + Math.sin(yaw) * q.x + Math.cos(yaw) * q.z); }

    public static void after(RenderFrameEvent.Post e) {
        Minecraft mc = Minecraft.getInstance(); if (helmed > 0) { helmed--; long n = System.nanoTime(); say(String.format(Locale.ROOT, "watch %.3f yaw %.1f %s", (n - watched) / 1e9, mc.gameRenderer.getMainCamera().getYRot(), HelmCamera.report())); watched = n; }
        if (film != null && mc.level != null) { if (filmed % every == 0) { String n = String.format(Locale.ROOT, "%s_%02d", film, filmed / every); Screenshot.grab(new File("."), n + ".png", mc.getMainRenderTarget(), x -> {}); say(n + ": " + HelmCamera.report()); } if (++filmed >= frames * every) { say("film " + film + " done"); film = null; } }
        String[] a = SHOTS.peek(); if (a == null || mc.level == null) return;
        double most = a.length > 2 ? Double.parseDouble(a[2]) : 0, age = (System.nanoTime() - asked) / 1e9; waited++; String st = mc.levelRenderer.getSectionStatistics(); boolean same = st != null && st.equals(stats); stats = st; built = mc.levelRenderer.hasRenderedAllSections() && (same || !SODIUM) ? built + 1 : 0; if (built == 0) since = System.nanoTime();
        // drawn NAME SECONDS SHIP: waits until a ship is on the screen
        if (a[0].equals("drawn")) {
            var q = ClientState.FLEET.get(UUID.fromString(a[3])); boolean on = q != null && q.drawn(); if (!on && age < most) return; SHOTS.poll(); waited = 0; asked = System.nanoTime(); try { new File("screenshots", a[1] + ".ok").createNewFile(); } catch (java.io.IOException x) { say(x + ""); }
            check("the client has drawn the ship", on, String.format(Locale.ROOT, "after %.1f s%s", age, q == null ? ", not in sight" : q.sub() == null ? ", no structure" : "")); return;
        }
        if (waited < 3 || most > 0 && age < most && (age < 2 || built < 8 || SODIUM && System.nanoTime() - since < 6e9)) return;
        SHOTS.poll(); waited = 0; asked = System.nanoTime();
        // "wait" leaves an empty file instead of a picture
        if (a[0].equals("wait")) { try { new File("screenshots", a[1] + ".ok").createNewFile(); } catch (java.io.IOException x) { say(x + ""); } say(String.format(Locale.ROOT, "chunks drawn after %.1f s, %s", age, mc.levelRenderer.getSectionStatistics())); return; }
        Screenshot.grab(new File("."), a[1] + ".png", mc.getMainRenderTarget(), x -> {});
        say(String.format(Locale.ROOT, "shot %s after %.1f s, %d frames a second, %s, at %.1f %.1f %.1f, wet %s, hold %.2f", a[1], age, mc.getFps(), mc.levelRenderer.getSectionStatistics(), mc.gameRenderer.getMainCamera().getPosition().x, mc.gameRenderer.getMainCamera().getPosition().y, mc.gameRenderer.getMainCamera().getPosition().z, mc.gameRenderer.getMainCamera().getFluidInCamera(), Ships.holdWater(mc.level, mc.gameRenderer.getMainCamera().getPosition())));
    }

    private static net.minecraft.client.gui.screens.Screen asks; private static long asksFrom; private static int asksTimes;
    /** Before the world: windows of a big pack that want to be answered (warnings, a first start) are named and answered, and the world is opened if nobody has. */
    private static void waiting(Minecraft mc) {
        long n = System.nanoTime(); if (mc.screen != asks) { asks = mc.screen; asksFrom = n; asksTimes = 0; } if (asks == null || (n - asksFrom) / 1e9 < 8 + 20 * asksTimes || asksTimes > 5) return; asksTimes++;
        var all = asks.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.AbstractButton b && b.active && b.visible).map(c -> (net.minecraft.client.gui.components.AbstractButton) c).toList();
        say("waiting at " + asks.getClass().getName() + " \"" + asks.getTitle().getString() + "\", buttons " + all.stream().map(b -> b.getMessage().getString()).toList());
        if (asks instanceof net.minecraft.client.gui.screens.TitleScreen) { if (new File("saves/world").isDirectory()) mc.createWorldOpenFlows().openWorld("world", () -> say("the world did not open")); return; }
        for (var b : all) if (b.getMessage().getString().toLowerCase(Locale.ROOT).matches(".*(proceed|continue|skip|know what|anyway|yes|^ok$|okay|done|finish).*")) { say("pressing " + b.getMessage().getString()); b.onPress(); return; }
    }
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null || mc.player == null) { waiting(mc); return; }
        if (KEYS.isEmpty()) { Options o = mc.options; KEYS.putAll(Map.of("use", o.keyUse, "attack", o.keyAttack, "forward", o.keyUp, "back", o.keyDown, "left", o.keyLeft, "right", o.keyRight, "jump", o.keyJump, "sneak", o.keyShift)); o.pauseOnLostFocus = false; }
        if (mc.player.isDeadOrDying()) { if (++dead == 40) { mc.player.respawn(); say("pressed Respawn"); } return; }
        dead = 0; if (mc.screen != null && !screens && !(mc.screen instanceof PortScreen) && !IntroLook.mine(mc.screen)) mc.setScreen(null);
        var own = ClientState.mine(); var s = own == null ? null : own.sub();
        if (trace && s != null || ++t % 40 == 0) {
            Vec3 p = s == null ? null : Ships.toLocal(s.logicalPose(), mc.player.position()).subtract(Vec3.atLowerCornerOf(own.is.core()));
            say(String.format(Locale.ROOT, "fps %d aboard %s local %s world %.1f %.2f %.1f ground %s ships %d", mc.getFps(), s != null, p == null ? "-" : String.format(Locale.ROOT, "%.2f %.2f %.2f", p.x, p.y, p.z), mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.onGround(), ClientState.FLEET.size()));
        }
        if (t % 40 == 0) say("sound " + Soundscape.report());
    }

    // ---------------------------------------------------------------- what the resource packs hold

    private static boolean ours(ResourceLocation k) { return k.getNamespace().equals(EndlessOcean.ID); }
    private static void lang(String key, List<String> bad) { if (!I18n.exists(key)) bad.add("no text " + key); }
    private static void quads(Minecraft mc, String what, BakedModel m, BlockState s, List<String> bad) {
        if (m == mc.getModelManager().getMissingModel()) { bad.add("no model " + what); return; }
        RandomSource r = RandomSource.create(1); int n = 0;
        for (int i = -1; i < 6; i++) for (BakedQuad q : m.getQuads(s, i < 0 ? null : Direction.values()[i], r)) { n++; if (q.getSprite().contents().name().getPath().equals("missingno")) { bad.add("no texture on " + what); return; } }
        if (n == 0) bad.add("nothing to draw in " + what);
    }
    private static void assets(Minecraft mc) {
        List<String> bad = new ArrayList<>(); int n = 0;
        for (Item i : BuiltInRegistries.ITEM) if (ours(BuiltInRegistries.ITEM.getKey(i))) { n++; lang(i.getDescriptionId(), bad); quads(mc, "item " + i, mc.getItemRenderer().getItemModelShaper().getItemModel(i), null, bad); }
        for (Block b : BuiltInRegistries.BLOCK) if (ours(BuiltInRegistries.BLOCK.getKey(b))) { lang(b.getDescriptionId(), bad); for (BlockState s : b.getStateDefinition().getPossibleStates()) { n++; quads(mc, "block " + s, mc.getBlockRenderer().getBlockModelShaper().getBlockModel(s), s, bad); } }
        for (String p : Parts.ALL) { n++; quads(mc, "part " + p, mc.getModelManager().getModel(Parts.id(p)), null, bad); }
        for (var t : BuiltInRegistries.ENTITY_TYPE) if (ours(BuiltInRegistries.ENTITY_TYPE.getKey(t))) lang(t.getDescriptionId(), bad);
        for (String t : new String[]{"sail", "sail_medium", "sail_large", "sail_grand", "sail_plain", "chain"}) { n++; if (mc.getResourceManager().getResource(Parts.tex(t)).isEmpty()) bad.add("no picture " + t); }
        lang(ClientEvents.RETURN.getName(), bad); lang(ClientEvents.RETURN.getCategory(), bad); lang("itemGroup.endlessocean", bad);
        check("every model, texture and name is there", bad.isEmpty(), n + " looked at" + (bad.isEmpty() ? "" : "; " + bad.size() + " wrong: " + bad.subList(0, Math.min(12, bad.size()))));
    }

    private static void sounds(Minecraft mc) {
        List<String> bad = new ArrayList<>(); int n = 0, files = 0; var m = mc.getSoundManager();
        for (SoundEvent s : BuiltInRegistries.SOUND_EVENT) {
            if (!ours(BuiltInRegistries.SOUND_EVENT.getKey(s))) continue; n++; WeighedSoundEvents w = m.getSoundEvent(s.getLocation()); if (w == null) { bad.add("no entry " + s.getLocation()); continue; }
            if (w.getSubtitle() != null && !I18n.exists(((net.minecraft.network.chat.contents.TranslatableContents) w.getSubtitle().getContents()).getKey())) bad.add("no subtitle text " + s.getLocation());
            RandomSource r = RandomSource.create(3); Set<ResourceLocation> seen = new HashSet<>();
            for (int i = 0; i < 40; i++) { Sound x = w.getSound(r); if (!seen.add(x.getPath())) continue; files++; if (mc.getResourceManager().getResource(x.getPath()).isEmpty()) bad.add("no file " + x.getPath()); }
            // and once through the engine, close by
            var i = new net.minecraft.client.resources.sounds.SimpleSoundInstance(s, SoundSource.BLOCKS, 0.6f, 1, RandomSource.create(4), mc.player.getX(), mc.player.getY(), mc.player.getZ()); m.play(i);
        }
        check("every sound event has its files and its subtitle", bad.isEmpty(), n + " events, " + files + " files" + (bad.isEmpty() ? "" : "; " + bad));
    }
}
