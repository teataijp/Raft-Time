package com.raftime.film;

import com.raftime.film.mixin.ServerClockMixin;
import com.raftime.endlessocean.client.ClientState;
import com.raftime.endlessocean.ship.*;
import net.minecraft.Util;
import net.minecraft.client.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.*;

/**
 * Records a shot picture by picture. While it runs, the game's own clock (Util.timeSource) stands still and moves on by exactly
 * 1/30 s before each frame; the client and the server inside it read that clock, so both wait for the picture, however long it takes.
 */
public final class Reel {
    private Reel() {}
    enum State { OFF, RUNUP, HOLD, ROLL }
    static final double FPS = Integer.getInteger("endlessocean.filmfps", 30);
    private static volatile State state = State.OFF; private static volatile Shot shot; private static net.minecraft.util.TimeSource.NanoTimeSource clock;
    private static long base, frames, now; private static volatile long nanos; private static boolean moved; private static int runup, held, frame, warm; private static String sections = ""; private static long steady; private static int same; private static boolean surveyed; private static double[] first;
    private static Process ffmpeg; private static WritableByteChannel out; private static ByteBuffer pixels; private static long began, last; private static final StringBuilder LOG = new StringBuilder();
    static volatile long serverTicks; private static long expected; static volatile String done;
    private static double[] view; static double time;
    private static void say(String s) { System.out.println("[FILM] " + s); }

    private static volatile long beat = System.nanoTime(); private static Thread drawing;
    /** Whoever stands still for long says where. */
    private static void watch() {
        Thread t = new Thread(() -> { int told = 0; while (true) { nap(5000); if (!running() || System.nanoTime() - beat < 25e9 || told > 5) continue; told++; beat = System.nanoTime(); say("FAIL nothing moves, server tick " + serverTicks + " of " + expected); for (Thread q : new Thread[]{drawing, Minecraft.getInstance().getSingleplayerServer().getRunningThread()}) { StringBuilder b = new StringBuilder(q.getName()); for (var f : q.getStackTrace()) b.append("\n[FILM]   ").append(f); say(b + ""); } } }, "film watch"); t.setDaemon(true); t.start();
    }
    /** Asked from the director's thread; begins with the next frame. */
    static void roll(Shot s) { done = null; shot = s; }
    public static boolean running() { return state != State.OFF; }
    /** While the stage is being set nothing is drawn: a client that draws slowly is also sent its chunks slowly. */
    static volatile boolean resting;
    public static boolean blind() { return state == State.OFF && resting || state == State.RUNUP || state == State.ROLL && (!STILLS.isEmpty() && !STILLS.contains(frame)); }
    private static final int FROM = (int) (FPS * Double.parseDouble(System.getProperty("endlessocean.filmfrom", "0")));
    /** Only these pictures are drawn and kept, the world runs on unseen between them: a cheap look at a take. */
    /** Pictures drawn in moving time and thrown away before the first: some light in a shader pack only finds its place while time runs. */
    private static final int LEAD = 24;
    private static final Set<Integer> STILLS = new TreeSet<>(); static { for (String q : System.getProperty("endlessocean.filmstills", "").split("_")) if (!q.isEmpty()) STILLS.add((int) Math.round(Double.parseDouble(q) * FPS)); }
    /** Ticks since the start, in thirds: every picture lasts two of them. */
    public static long thirds() { return frames * 2; }
    public static int stepThirds() { return moved ? 2 : 0; }
    public static double[] view() { return view; }
    private static final Map<String, Object> TOLD = new HashMap<>();
    /** Notes what the shader is told whenever it changes. */
    public static int told(String what, int v) { if (running() && !Objects.equals(TOLD.put(what, v), v)) say("the shader hears " + what + " " + v + ", frame " + frame + " " + state); int w = view == null || shot == null || Shot.without("force") ? -1 : shot.wet(view); return w >= 0 ? w : v; }
    public static org.joml.Vector2i light(org.joml.Vector2i v) {
        if (!running() || view == null || shot == null) return null; var l = Minecraft.getInstance().level; var p = net.minecraft.core.BlockPos.containing(view[0], view[1], view[2]); int b = l.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p) * 16, s = l.getBrightness(net.minecraft.world.level.LightLayer.SKY, p) * 16;
        if (!Objects.equals(TOLD.put("light", v + ""), v + "")) say("the shader hears light " + v + ", at the eye it is " + b + " " + s + ", frame " + frame + " " + state); return shot.own() || Shot.without("light") ? null : new org.joml.Vector2i(b, s);
    }
    /** The game's own camera, for shots that only watch. */
    public static boolean own() { return shot != null && shot.own(); }
    private static int told; public static int wet(Object game) { double[] v = view; int w = !running() || v == null || shot == null ? -1 : shot.wet(v); if (w >= 0 && (w == 1) != game.toString().equals("WATER") && told++ < 12) say("note: the game says " + game + " at height " + v[1] + ", frame " + frame); return w; }

    /** World time, shader time and the count its dither goes by hang on the frame alone, so that several machines can share one take. */
    private static final long WORLD = 20000; private static boolean ran, told2;
    public static float shaderTime(float v) { if (!running()) return v; if (!told2) { told2 = true; say("shader time is ours, it was " + v); } return (float) (200 + Math.max(frame, 1 - LEAD) / FPS); }
    public static int shaderCount(int v) { return state == State.ROLL ? 5000 + frame : v; }

    /** Called at the head of every frame. */
    public static void advance() {
        Minecraft mc = Minecraft.getInstance(); var srv = mc.getSingleplayerServer(); if (shot == null || srv == null || mc.level == null) return;
        if (state == State.OFF) {
            if (drawing == null) { drawing = Thread.currentThread(); watch(); } beat = System.nanoTime();
            clock = Util.timeSource; nanos = Util.getNanos(); Util.timeSource = () -> nanos; frames = 0; frame = 0; runup = (int) Math.round(shot.runup * FPS) - LEAD; state = State.RUNUP; wide = mc.getWindow().getWidth(); high = mc.getWindow().getHeight(); size(mc, 384, 216); expected = -1; view = null; LOG.setLength(0); LOG.append("frame,seconds,ticks,partial,shipx,shipy,shipz,shipyaw,camx,camy,camz,camyaw,campitch,real_s\n"); last = System.nanoTime();
            // a tick may be under way: let it end and see where the count stands
            nap(400); expected = serverTicks;
            // the server's ticks fall into the very frames in which the client ticks, one for one: ships are eased by the packets that came in between
            now = base = nanos = ((ServerClockMixin) (Object) srv).film$next() - 49_000_000L; say("lockstep from server tick " + expected); moved = false; ran = FROM <= LEAD; long t = WORLD - Math.round((shot.runup - LEAD / FPS) * 20); srv.submit(() -> srv.getWorldData().overworldData().setGameTime(t)); mc.level.setGameTime(t); return;
        }
        beat = System.nanoTime(); moved = false; if (state == State.HOLD && !surveyed) { double[] v = shot.survey(hull(1)); if (v == null) surveyed = true; else view = v; } if (state == State.HOLD || warm > 0) return; // time stands still, the picture settles
        step(srv); if (state == State.RUNUP && --runup <= 0) { state = State.HOLD; held = same = 0; surveyed = false; }
    }
    private static void step(net.minecraft.client.server.IntegratedServer srv) {
        moved = true; frames++; long to = base + Math.round(frames * 1e9 / FPS), next = ((ServerClockMixin) (Object) srv).film$next(); if (to >= next) expected += (to - next) / 50_000_000L + 1; nanos = now = to;
        java.util.concurrent.locks.LockSupport.unpark(srv.getRunningThread()); long t0 = System.nanoTime();
        while (serverTicks < expected) { if (System.nanoTime() - t0 > 120e9) { say("FAIL the server stands at " + serverTicks + " of " + expected); say("THE END"); expected = serverTicks; } Thread.onSpinWait(); nap(1); }
        nap(6); // its packets are on their way to this thread's queue
        if (state == State.HOLD || state == State.RUNUP) time = -(runup - 1 + LEAD) / FPS; else time = frame / FPS;
    }
    /** While the land is being built the picture may be small: only its angle of view counts, and a small one costs next to nothing. */
    private static int wide, high; private static boolean full;
    private static void size(Minecraft mc, int w, int h) { full = w == wide; if (wide > 700) org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), w, h); }
    private static void nap(int ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    /** Where the ship is drawn in this frame, and from there the camera. */
    public static void before(RenderFrameEvent.Pre e) {
        if (!running()) return; Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; if (mc.screen != null) mc.setScreen(null); CameraType c = shot.own() ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK; if (mc.options.getCameraType() != c) mc.options.setCameraType(c);
        if (!moved && view != null) { Glide.put(mc, shot, time, mc.getTimer().getGameTimeDeltaPartialTick(false)); return; } float pt = mc.getTimer().getGameTimeDeltaPartialTick(false); Glide.put(mc, shot, time, pt); Hull h = hull(pt); shot.frame(mc, h, time, pt); view = first = shot.camera(h, time);
    }
    /** The ship as drawn: middle of the core, heading, and her own frame to place things in. */
    record Hull(Vec3 at, double yaw, dev.ryanhcode.sable.companion.math.Pose3dc pose, net.minecraft.core.BlockPos core) {
        /** Starboard, up from the resting sea, ahead: level, but turning with her. */
        Vec3 level(double s, double u, double a, double yaw) { return new Vec3(at.x - Math.cos(yaw) * s + Math.sin(yaw) * a, 62.9 + u, at.z + Math.sin(yaw) * s + Math.cos(yaw) * a); }
    }
    private static Hull hull(float pt) {
        UUID id = shot.ship; ClientState.Seen q = id == null ? null : ClientState.FLEET.get(id); var s = q == null ? null : q.sub(); if (s == null) return null;
        var pose = s.renderPose(pt); return new Hull(Ships.toWorld(pose, q.is.core().getCenter()), ShipPhysics.heading(pose, q.facing()), pose, q.is.core());
    }
    public static void fov(ViewportEvent.ComputeFov e) { if (running() && view != null && !shot.own()) e.setFOV(view[5]); }
    /** No blur of being under water or swimming on top of the pack's own. */
    private static volatile long tickBegan; public static boolean late() { long b = tickBegan; return b != 0 && running() && System.nanoTime() - b > 50_000_000L; }
    public static void serverTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Pre e) { tickBegan = System.nanoTime(); Shot s = shot; if (running() && s != null) s.tick(e.getServer(), (nanos - base) / 1e9 - s.runup); }
    public static void serverDone(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) { Shot s = shot; if (running() && s != null) s.tock(e.getServer()); tickBegan = 0; serverTicks++; }

    public static void after(RenderFrameEvent.Post e) {
        if (!running()) return; Minecraft mc = Minecraft.getInstance(); try { picture(mc); } finally { Glide.back(mc); }
    }
    private static void picture(Minecraft mc) {
        long n = System.nanoTime(); double real = (n - last) / 1e9; last = n;
        if (state == State.HOLD) {
            held++; String st = mc.levelRenderer.getSectionStatistics(); if (!Objects.equals(st, sections) || !mc.levelRenderer.hasRenderedAllSections()) { steady = n; same = 0; } else same++; sections = st; if (held % 10 == 1) say(String.format(Locale.ROOT, "settling, frame %d took %.2f s, %s", held, real, st));
            if (held < shot.settle || (n - steady < 4_000_000_000L || same < 3) && held < 4000) return; if (!surveyed) { surveyed = true; view = first; held = same = 0; steady = n; return; } if (!ran && state == State.HOLD && frame <= 0) { ran = true; frame = 1 - LEAD; warm = 0; state = State.ROLL; say("runs on small up to frame " + (FROM - LEAD)); return; } // the frames of the other machines are drawn too, but tiny: wings and hands start their round with the first picture
            if (!full) { size(mc, wide, high); held = same = 0; steady = n; return; } if (mc.getMainRenderTarget().width != wide) { if (held > 300) { say("FAIL the window stays small"); wide = mc.getMainRenderTarget().width; } return; } state = State.ROLL; if (FROM <= LEAD) frame = 1 - LEAD; else frame++; warm = 0; open(mc); began = System.nanoTime(); return;
        }
        if (state != State.ROLL) return;
        if (!full) { if (frame % 60 == 0) say("small, frame " + frame); if (frame >= FROM - LEAD) { state = State.HOLD; surveyed = true; held = same = 0; steady = n; return; } frame++; return; }
        if (frame < Math.max(0, FROM)) { frame++; return; }
        // after a cut the picture settles first: shader packs mix each frame with the ones before
        if (moved && !blind() && (shot.cuts(frame) || !STILLS.isEmpty())) warm = shot.settle + (STILLS.isEmpty() ? 0 : 8); if (warm > 0 && --warm > 0) return;
        save(mc, real); if (++frame >= Math.round(shot.length * FPS) || stop) finish(mc);
    }
    private static void open(Minecraft mc) {
        var t = mc.getMainRenderTarget(); pixels = MemoryUtil.memAlloc(t.width * t.height * 3); try {
            File f = new File("film/" + shot.name + ".mp4"); f.getParentFile().mkdirs();
            ffmpeg = new ProcessBuilder("ffmpeg", "-nostdin", "-loglevel", "warning", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", t.width + "x" + t.height, "-r", "" + (int) FPS, "-i", "-", "-vf", "vflip,scale=out_color_matrix=bt709:out_range=tv,format=yuv420p", "-c:v", "libx264", "-preset", "slow", "-crf", "8", "-color_primaries", "bt709", "-color_trc", "bt709", "-colorspace", "bt709", "-color_range", "tv", "-movflags", "+faststart", f.getPath()).redirectErrorStream(true).redirectOutput(new File("film/" + shot.name + "_ffmpeg.log")).start(); // its input is a pipe, so -nostdin only stops it from reading keys
            out = Channels.newChannel(ffmpeg.getOutputStream());
        } catch (IOException x) { throw new UncheckedIOException(x); }
        say("rolling " + shot.name + " at " + t.width + "x" + t.height + ", held " + held + " frames");
    }
    private static Vec3 was, step;
    /** The ship must move evenly from picture to picture, or the take is worth nothing. */
    private static void even(Hull h) {
        if (h == null) return; if (was != null) { Vec3 s = h.at.subtract(was); if (step != null && s.distanceTo(step) > .005 + shot.bump() && uneven++ < 5) { say(String.format(Locale.ROOT, "FAIL uneven: frame %d, step %s after %s", frame, s, step)); if (uneven >= 5 && STILLS.isEmpty()) stop = true; } step = s; } was = h.at;
    }
    private static int uneven; private static boolean stop;
    private static void save(Minecraft mc, double real) {
        var t = mc.getMainRenderTarget(); boolean seen = !blind(); if (seen) GlStateHelper.read(t.frameBufferId, t.width, t.height, pixels); try { pixels.rewind(); while (seen && STILLS.isEmpty() && pixels.hasRemaining()) out.write(pixels); } catch (IOException x) { say("FAIL ffmpeg: " + x); }
        Hull h = hull(mc.getTimer().getGameTimeDeltaPartialTick(false)); even(h); double[] v = view;
        LOG.append(String.format(Locale.ROOT, "%d,%.4f,%d,%.3f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.3f,%.3f,%.2f\n", frame, frame / FPS, serverTicks, mc.getTimer().getGameTimeDeltaPartialTick(false), h == null ? 0 : h.at.x, h == null ? 0 : h.at.y, h == null ? 0 : h.at.z, h == null ? 0 : Math.toDegrees(h.yaw), v[0], v[1], v[2], v[3], v[4], real));
        if (still(frame)) shot(mc, t.width, t.height); if (frame % 45 == 0) { var c = mc.gameRenderer.getMainCamera(); say("eye " + c.getPosition() + ", block " + mc.level.getBlockState(c.getBlockPosition()) + ", fluid " + c.getFluidInCamera() + ", surface " + com.raftime.endlessocean.ocean.Ocean.client().surface(mc.level, c.getPosition().x, c.getPosition().z, 0) + ", fog " + com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart() + " " + com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd() + " " + Arrays.toString(com.mojang.blaze3d.systems.RenderSystem.getShaderFogColor()) + ", biome " + mc.level.getBiome(c.getBlockPosition()).getRegisteredName()); } if (frame % 15 == 0) say(String.format(Locale.ROOT, "%s frame %d, %.2f s each", shot.name, frame, (System.nanoTime() - began) / 1e9 / Math.max(1, frame)));
    }
    /** The first picture, and then one of each second, as a file of its own while the take goes on. */
    private static boolean still(int f) { return STILLS.contains(f) || STILLS.isEmpty() && f % (int) FPS == 0; }
    private static void shot(Minecraft mc, int w, int h) {
        var im = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB); int[] row = new int[w]; for (int y = 0; y < h; y++) { int at = (h - 1 - y) * w * 3; for (int x = 0; x < w; x++, at += 3) row[x] = (pixels.get(at) & 255) << 16 | (pixels.get(at + 1) & 255) << 8 | pixels.get(at + 2) & 255; im.setRGB(0, y, w, 1, row, 0, w); }
        try { new File("film/live").mkdirs(); javax.imageio.ImageIO.write(im, "png", new File(String.format("film/live/%s_%03d.png", shot.name, frame))); } catch (IOException x) { say("still: " + x); }
    }
    private static void finish(Minecraft mc) {
        try { out.close(); ffmpeg.waitFor(); Files.writeString(Path.of("film/" + shot.name + ".csv"), LOG); } catch (IOException | InterruptedException x) { say("FAIL " + x); } MemoryUtil.memFree(pixels);
        String s = String.format(Locale.ROOT, "%s done, %d frames, %.2f s each, ffmpeg %d", shot.name, frame, (System.nanoTime() - began) / 1e9 / frame, ffmpeg.exitValue()); say(s);
        // back to the wall clock, from where the film's stands
        long shift = nanos - clock.getAsLong(); var c = clock; Util.timeSource = () -> c.getAsLong() + shift; state = State.OFF; shot = null; view = null; done = s;
    }
    private static final class GlStateHelper {
        static void read(int fbo, int w, int h, ByteBuffer to) {
            int was = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING); GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo); GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0); GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1); GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
            to.clear(); GL11.glReadPixels(0, 0, w, h, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, to); GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4); GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, was);
        }
    }
}
