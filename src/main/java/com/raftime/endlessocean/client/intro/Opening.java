package com.raftime.endlessocean.client.intro;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.logging.LogUtils;
import com.raftime.endlessocean.*;
import com.raftime.endlessocean.net.IntroNet;
import com.raftime.endlessocean.session.Intro;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

/**
 * The opening film in the player's game: black from the end of the loading screen, the film, black again, and then the world comes up slowly in picture and sound.
 * Everything is drawn last of all over the finished picture, and the game's sound is turned down at the listener's ear. No setting is ever written: a crash leaves nothing behind.
 */
public final class Opening {
    private Opening() {}
    private static final Logger LOG = LogUtils.getLogger();
    public enum State { OFF, LOADING, BLACK, FILM, HOLD, FADE }
    private static final double PICTURE = 3, SOUND = 4;
    private static volatile State state = State.OFF; private static long since, touched, level, begun; private static int calm, waits; private static Film film; private static ShaderInstance shader; private static final java.util.ArrayDeque<Screen> LATER = new java.util.ArrayDeque<>(); private static boolean armed, back; private static double held; private static long last;
    /** Share of the game's own volume that is heard, 0 to 1. Read by the mixin of the listener. */
    private static volatile float ear = 1; private static float sent = 1;
    /** For tests: called with the finished picture. */
    public static Runnable watcher; public static boolean mute, broken;

    public static float ear() { return ear; }
    public static State state() { return state; }
    public static double time() { return film == null ? -1 : film.time(); }
    public static int number() { return film == null ? -1 : film.number(); }
    private static double age() { return (System.nanoTime() - since) / 1e9; }
    private static void turn(State s) { state = s; since = System.nanoTime(); calm = waits = 0; }

    public static void shaders(RegisterShadersEvent e) {
        try { e.registerShader(new ShaderInstance(e.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "film"), DefaultVertexFormat.POSITION_TEX), s -> shader = s); } catch (java.io.IOException x) { LOG.warn("[Intro] no shader for the film: {}", x.toString()); }
    }

    // ------------------------------------------------------------ the course of things

    public static void receive(IntroNet.Show p) {
        if (!p.on()) { if (state != State.OFF && state != State.FADE) { LOG.info("[Intro] the server's time for it is up"); hold(); } return; } if (state != State.OFF) return;
        if (!Intro.allowed() || !EOConfig.INTRO.get()) { say(IntroNet.Said.DONE); return; }
        Minecraft mc = Minecraft.getInstance(); LOG.info("[Intro] the opening film is due"); LATER.clear(); back = armed = false; held = 0; touched = 0; begun = last = System.nanoTime(); turn(State.LOADING); ear(0);
        film = new Film(() -> open(mc, "film.m1v"), () -> open(mc, "film.ogg"), mc.options.soundDevice().get());
    }
    private static java.io.InputStream open(Minecraft mc, String n) throws java.io.IOException { if (broken) throw new java.io.IOException("broken for a test"); return mc.getResourceManager().open(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "intro/" + n)); }
    private static void say(int what) { if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(new IntroNet.Said(what)); }
    static void touched() { touched = System.nanoTime(); }
    public static boolean touching() { return touched != 0 && System.nanoTime() - touched < 1_000_000_000L; }

    /** The film is over, was skipped or cannot be shown. */
    private static void hold() {
        if (film != null) { LOG.info("[Intro] over after {} s: {} pictures shown, {} left out{}{}", String.format(java.util.Locale.ROOT, "%.1f", film.time()), film.shown, film.missed, film.trouble == null ? "" : ", picture: " + film.trouble, film.voice.trouble == null ? "" : ", sound: " + film.voice.trouble); film.close(); film = null; }
        turn(State.HOLD); say(IntroNet.Said.ENDED);
    }
    /** Leaves everything as it was, at once. */
    public static void drop() { if (film != null) film.close(); film = null; LATER.clear(); boolean was = state != State.OFF; state = State.OFF; if (was || ear != 1) ear(1); }

    /** The game's sounds go on, only nobody hears them; so nothing has piled up when they come back. */
    private static void ear(float v) { ear = v; if (Math.abs(v - sent) < .004f && v != 0 && v != 1) return; sent = v; Minecraft mc = Minecraft.getInstance(); mc.getSoundManager().updateSourceVolume(SoundSource.MASTER, mc.options.getSoundSourceVolume(SoundSource.MASTER)); }

    private static boolean loading(Screen s) { return s instanceof ReceivingLevelScreen || s instanceof LevelLoadingScreen || s instanceof ProgressScreen || s instanceof GenericMessageScreen || s instanceof ConnectScreen; }
    private static boolean leaving(Screen s) { return s instanceof DisconnectedScreen || s instanceof TitleScreen || s instanceof DeathScreen || s instanceof ErrorScreen || loading(s); }
    private static boolean covers() { return state == State.BLACK || state == State.FILM || state == State.HOLD || state == State.FADE && !back; }

    /** Messages, titles and chat wait until the world is wholly there: neither are they drawn before, nor does their time run. */
    public static boolean quiet() { return covers(); }
    /** The fade shows the world and the game's own bars, nothing that other mods or the chat have to say. */
    public static void layer(RenderGuiLayerEvent.Pre e) { if (!quiet()) return; ResourceLocation n = e.getName(); if (!n.getNamespace().equals("minecraft") || n.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CHAT) || n.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.TITLE) || n.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.OVERLAY_MESSAGE)) e.setCanceled(true); }
    /** Other mods greet a new player with windows of their own: they open one after the other when the world is in sight. A window that asks again takes its own old place. */
    private static void keep(Screen n) { LATER.removeIf(o -> o == n || o.getClass() == n.getClass()); if (LATER.size() < 8) LATER.add(n); LOG.info("[Intro] {} waits for the end of the film", n.getClass().getName()); }
    private static void next(Minecraft mc) { while (!LATER.isEmpty()) { Screen n = LATER.poll(); if (n instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> c && c.getMenu() != mc.player.containerMenu) continue; mc.setScreen(n); return; } }
    /** No other mod gets to see keys and mouse while the film runs. */
    public static void key(ScreenEvent.KeyPressed.Pre e) { if (e.getScreen() instanceof Curtain) { touched(); e.setCanceled(true); } }
    /** Nor does anybody draw something of their own on it, which the fade would show. */
    public static void drawn(ScreenEvent.Render.Pre e) { if (e.getScreen() instanceof Curtain) e.setCanceled(true); }
    public static void letter(ScreenEvent.CharacterTyped.Pre e) { if (e.getScreen() instanceof Curtain) e.setCanceled(true); }
    public static void button(ScreenEvent.MouseButtonPressed.Pre e) { if (e.getScreen() instanceof Curtain) { touched(); e.setCanceled(true); } }
    public static void wheel(ScreenEvent.MouseScrolled.Pre e) { if (e.getScreen() instanceof Curtain) e.setCanceled(true); }
    public static void opening(ScreenEvent.Opening e) { Screen n = e.getNewScreen(); if (!covers() || n == null || n instanceof Curtain || leaving(n)) return; keep(n); e.setCanceled(true); }
    public static void tick(ClientTickEvent.Post e) {
        if (state == State.OFF && LATER.isEmpty()) return; Minecraft mc = Minecraft.getInstance(); if (mc.level == null || mc.player == null) return; if ((state == State.OFF || back) && mc.screen == null) next(mc); if (state == State.OFF) return; if (state != State.LOADING || mc.screen != null) { if (!back) { Vec3 v = mc.player.getDeltaMovement(); mc.player.setDeltaMovement(0, Math.min(0, v.y), 0); } }
        if (covers() && !(mc.screen instanceof Curtain) && (mc.screen == null || !leaving(mc.screen))) { if (mc.screen != null) keep(mc.screen); mc.setScreen(new Curtain()); }
    }
    /** While the film runs the world is drawn only now and then: often enough that its pieces get built, seldom enough that the film stays smooth. */
    public static boolean hides() { if (state != State.FILM || film == null || film.dark()) return false; long n = System.nanoTime(); if (n - level > 1_000_000_000L) { level = n; return false; } return true; }

    // ------------------------------------------------------------ the picture

    /** At the end of every frame, before it goes to the window. */
    public static void frame(Minecraft mc) {
        if (state == State.OFF) { if (watcher != null) watcher.run(); return; } long n = System.nanoTime(); double dt = Math.min(2, (n - last) / 1e9); last = n; if (mc.level == null || mc.player == null) { drop(); return; }
        try { step(mc, dt); paint(mc); } catch (RuntimeException x) { LOG.error("[Intro] the film is given up", x); if (state == State.HOLD || state == State.FADE) drop(); else hold(); }
        if (watcher != null) watcher.run();
    }
    private static void step(Minecraft mc, double dt) {
        if (film != null) film.voice.volume = mute ? 0 : mc.options.getSoundSourceVolume(SoundSource.MASTER);
        if (state == State.LOADING) { if (loading(mc.screen)) return; turn(State.BLACK); }
        if (state == State.BLACK || state == State.FILM) {
            boolean down = mc.isWindowActive() && InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_SPACE); if (!down) { armed = true; held = 0; } else if (armed) { touched(); held += held == 0 ? 1e-3 : dt; } if (held >= 1) { LOG.info("[Intro] skipped"); hold(); return; }
            if (film == null || film.trouble != null || shader == null) { hold(); return; }
        }
        switch (state) {
            // the first pictures of the world take long, with a shader pack above all; they are over with before the film begins
            case BLACK -> { if (dt < .2) calm++; if (film.primed() && (calm >= 5 && age() > .5 || age() > 8)) { film.begin(); say(IntroNet.Said.RUNS); turn(State.FILM); LOG.info("[Intro] begins {} s after it was asked for", (System.nanoTime() - begun) / 1000000000L); } else if (age() > 40) { LOG.warn("[Intro] it does not get ready"); hold(); } }
            case FILM -> { if (film.ended()) hold(); }
            case HOLD -> { calm = mc.levelRenderer.hasRenderedAllSections() ? calm + 1 : 0; if (age() > .5 && calm > 5 || age() > 4) turn(State.FADE); }
            case FADE -> { double s = Math.min(1, age() / SOUND); ear((float) (s * s)); if (age() >= PICTURE && !back) { back = true; say(IntroNet.Said.DONE); if (mc.screen instanceof Curtain) { mc.setScreen(null); next(mc); } } if (s >= 1) { state = State.OFF; ear(1); LOG.info("[Intro] the world is back"); } }
            default -> { }
        }
    }
    private static void paint(Minecraft mc) {
        if (state == State.OFF || state == State.LOADING || state == State.FADE && age() >= PICTURE) return; double f = state == State.FADE ? age() / PICTURE : 0; float black = (float) (1 - f * f * (3 - 2 * f)); boolean pictures = state == State.FILM && film != null && film.due();
        var t = mc.getMainRenderTarget(); t.bindWrite(true); RenderSystem.disableScissor(); RenderSystem.disableDepthTest(); RenderSystem.depthMask(false); RenderSystem.disableCull(); RenderSystem.colorMask(true, true, true, true); RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc();
        if (shader == null) { if (black > .5f) { RenderSystem.clearColor(0, 0, 0, 1); RenderSystem.clear(org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX); } }
        else {
            quad(1, 1, 1, 1, 0, black); if (pictures) { float w = t.width / (float) t.height, s = film.width() / (float) film.height(); for (int i = 0; i < 3; i++) RenderSystem.setShaderTexture(i, film.tex(i)); quad(Math.min(1, s / w), Math.min(1, w / s), film.across(), film.down(), 1, 1); }
        }
        if (touched != 0 && (state == State.FILM || state == State.BLACK)) { double a = (System.nanoTime() - touched) / 1e9; if (a < 2.5) hint(mc, (float) Math.min(1, Math.min(a / .15 + .3, (2.5 - a) / .5))); }
        RenderSystem.disableBlend(); RenderSystem.enableCull(); RenderSystem.depthMask(true); RenderSystem.enableDepthTest(); t.unbindWrite();
    }
    /** x and y: how much of the window it fills. u and v: how much of the texture is picture, the rest only fills up whole blocks. */
    private static void quad(float x, float y, float u, float v, float film, float opaque) {
        RenderSystem.setShader(() -> shader); shader.safeGetUniform("Film").set(film); shader.safeGetUniform("Opaque").set(opaque); shader.safeGetUniform("Grain").set((float) (System.nanoTime() / 16_000_000L % 1000));
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX); b.addVertex(-x, -y, 0).setUv(0, v); b.addVertex(x, -y, 0).setUv(u, v); b.addVertex(x, y, 0).setUv(u, 0); b.addVertex(-x, y, 0).setUv(0, 0); BufferUploader.drawWithShader(b.buildOrThrow());
    }
    private static void hint(Minecraft mc, float a) {
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight(), c = (int) (a * 200) << 24; if (c >>> 24 < 8) return;
        RenderSystem.backupProjectionMatrix(); RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, (float) (mc.getWindow().getWidth() / mc.getWindow().getGuiScale()), (float) (mc.getWindow().getHeight() / mc.getWindow().getGuiScale()), 0, 1000, 21000), VertexSorting.ORTHOGRAPHIC_Z); var m = RenderSystem.getModelViewStack(); m.pushMatrix(); m.translation(0, 0, -11000); RenderSystem.applyModelViewMatrix();
        try { GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource()); Component s = Component.translatable("endlessocean.intro.skip"); int l = mc.font.width(s), x = w - l - 12, y = h - 22; g.drawString(mc.font, s, x, y, c | 0xFFFFFF, true); if (held > 0) { g.fill(x, y + 11, x + l, y + 12, c & 0x60000000 | 0xFFFFFF); g.fill(x, y + 11, x + (int) (l * Math.min(1, held)), y + 12, c | 0xFFFFFF); } g.flush(); }
        finally { m.popMatrix(); RenderSystem.applyModelViewMatrix(); RenderSystem.restoreProjectionMatrix(); }
    }
}
