package com.raftime.endlessocean.test;

import com.raftime.endlessocean.client.intro.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.openal.AL10;

import java.io.File;
import java.util.Locale;

/** Watches the opening film in the automated client run: pictures at set moments, what the listener really hears of the game, odd window shapes, other windows that want to open. */
public final class IntroLook {
    private IntroLook() {}
    private static final double[] AT = {2, 7, 15, 22, 26, 33, 37, 42, 53, 68, 81, 88, 91}, FADE = {.05, .75, 1.5, 2.25, 2.9}; private static int next, round, fades; private static Opening.State was = Opening.State.OFF; private static long since, frames, worst, prev; private static int act; private static float loudest; private static int before, lags; private static double lag, lagMost, lagAt;
    /** Another mod's window. */ private static class Greeting extends net.minecraft.client.gui.screens.Screen { static final java.util.List<String> SEEN = new java.util.ArrayList<>(); static int keys; Greeting(String t) { super(Component.literal(t)); } @Override protected void init() { SEEN.add(getTitle().getString()); } @Override public void render(net.minecraft.client.gui.GuiGraphics g, int x, int y, float pt) { super.render(g, x, y, pt); g.drawCenteredString(font, getTitle(), width / 2, height / 2, -1); } }
    private static final class Second extends Greeting { Second(String t) { super(t); } }
    static boolean mine(net.minecraft.client.gui.screens.Screen s) { return s instanceof Curtain || s instanceof Greeting; }
    private static void greet(Minecraft mc) {
        mc.setScreen(new Greeting("First greeting")); mc.setScreen(new Second("Second greeting")); mc.gui.setTimes(10, 70, 20); mc.gui.setTitle(Component.literal("A title of another mod")); mc.gui.getChat().addMessage(Component.literal("A chat line sent during the film"));
        SystemToast.add(mc.getToasts(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION, Component.literal("A message"), Component.literal("sent during the film"));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.KeyPressed.Pre e) -> { if (e.getScreen() instanceof Curtain) Greeting.keys++; });
    }
    private static long back; private static int after;
    /** What came during the film is there when the world is. */
    private static void after(Minecraft mc, long n) {
        if (after == 0) { after++; back = n; check("the first window opens after it", mc.screen instanceof Greeting && !(mc.screen instanceof Second), mc.screen); shot("intro_greeting"); mc.setScreen(null); }
        else if (after == 1 && n - back > 1_000_000_000L) { after++; check("then the second", mc.screen instanceof Second, mc.screen + ", shown " + Greeting.SEEN); mc.setScreen(null); check("no key went to anybody else", Greeting.keys == 0, Greeting.keys); }
    }
    private static void say(String s) { System.out.println("[CLIENTTEST] intro " + s); } private static void check(String n, boolean ok, Object d) { System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static float heard() { return AL10.alGetListenerf(AL10.AL_GAIN); }

    static void order(String[] a) {
        Minecraft mc = Minecraft.getInstance(); switch (a[1]) {
            case "broken" -> Opening.broken = a[2].equals("1");
            case "mute" -> Opening.mute = a[2].equals("1");
            case "space" -> { if (!a[2].equals("1")) return; /* down and up from one hand: on a busy machine two of them overtook each other */ try { new ProcessBuilder("bash", "-c", "xdotool search --name 'Minecraft' windowfocus; sleep .2; xdotool keydown space; echo \"[CLIENTTEST] intro key down at $(date +%s%3N)\"; sleep 3; xdotool keyup space; echo \"[CLIENTTEST] intro key up at $(date +%s%3N)\"").inheritIO().start(); } catch (java.io.IOException x) { check("a key", false, x); } }
            case "done" -> { check("the game is heard again", Math.abs(heard() - mc.options.getSoundSourceVolume(SoundSource.MASTER)) < .01 && Opening.ear() == 1, "listener " + heard() + ", setting " + mc.options.getSoundSourceVolume(SoundSource.MASTER)); Opening.mute = false; }
        }
    }
    public static void frame() {
        Minecraft mc = Minecraft.getInstance(); Opening.State s = Opening.state(); long n = System.nanoTime();
        if (s != was) { say(was + " to " + s + " at " + System.currentTimeMillis() + (was == Opening.State.FILM ? ", " + frames + " frames, slowest " + worst / 1000000 + " ms" : "")); if (s == Opening.State.FILM) { round++; next = act = 0; frames = worst = 0; prev = n; loudest = 0; } fades = 0; was = s; since = n; }
        if (s == Opening.State.FILM) {
            frames++; worst = Math.max(worst, n - prev); prev = n; loudest = Math.max(loudest, heard()); double t = Opening.time(); if (round == 1 && t > 1 && t < 91) { double l = t - Opening.number() / 60.0; lag += l; lags++; if (l > lagMost) { lagMost = l; lagAt = t; } } if (round > 1) { if (next == 0 && t > 5) { next = 1; check("the game is silent under it", loudest == 0 && mc.options.getSoundSourceVolume(SoundSource.MASTER) == 1, "listener " + loudest + ", setting " + mc.options.getSoundSourceVolume(SoundSource.MASTER)); } if (next == 1 && Opening.touching()) { next = 2; shot("intro_hint"); } return; }
            long w = mc.getWindow().getWindow(); // window shapes, and a window and a message that must not come through
            if (act == 0 && t > 24) { act++; greet(mc); mc.setScreen(null); try { new ProcessBuilder("bash", "-c", "xdotool search --name 'Minecraft' windowfocus; sleep .2; xdotool key j e t").inheritIO().start(); } catch (java.io.IOException x) { check("a key", false, x); } } else if (act == 1 && t > 30) { act++; check("other windows wait", mc.screen instanceof Curtain, mc.screen); GLFW.glfwSetWindowSize(w, 700, 700); } if (act == 2 && t > 35) { act++; GLFW.glfwSetWindowSize(w, 1280, 400); } if (act == 3 && t > 39) { act++; GLFW.glfwSetWindowSize(w, 1280, 720); }
            if (act == 4 && t > 46) { act++; mc.getWindow().toggleFullScreen(); before = Opening.number(); } if (act == 5 && t > 49) { act++; shot("intro_fullscreen"); mc.getWindow().toggleFullScreen(); mc.options.pauseOnLostFocus = true; mc.setWindowActive(false); } if (act == 6 && t > 52) { act++; check("goes on in full screen and without the focus, no menu", mc.screen instanceof Curtain && !mc.isPaused() && Opening.number() > before + 100, mc.screen + ", picture " + Opening.number() + " after " + before); mc.setWindowActive(true); mc.options.pauseOnLostFocus = false; }
            if (next < AT.length && t >= AT[next]) { shot(String.format(Locale.ROOT, "intro_%02.0f_picture_%d", AT[next], Opening.number())); next++; if (next == 2) check("the game is silent", loudest == 0 && mc.options.getSoundSourceVolume(SoundSource.MASTER) == 1, "listener " + loudest + ", setting " + mc.options.getSoundSourceVolume(SoundSource.MASTER)); }
        }
        if (round == 1 && s != Opening.State.FILM && lags > 0) { check("the picture keeps up with the sound", lag / lags < .25, String.format(Locale.ROOT, "%.3f s behind on average, at most %.2f at second %.0f, %d frames", lag / lags, lagMost, lagAt, lags)); lags = 0; }
        if (round == 1 && s == Opening.State.OFF) after(mc, n);
        if (s == Opening.State.FADE && round == 1 && fades < FADE.length && (n - since) / 1e9 >= FADE[fades]) { if (fades == 1) check("a toast that came during the film is still to be seen", mc.getToasts().getToast(SystemToast.class, SystemToast.SystemToastId.PERIODIC_NOTIFICATION) != null, ""); say(String.format(Locale.ROOT, "fade %.2f s, listener %.3f", (n - since) / 1e9, heard())); shot(String.format(Locale.ROOT, "intro_fade_%d", fades++)); }
    }
    private static void shot(String n) {
        File f = new File(System.getProperty("endlessocean.pictures", "screenshots"), n + ".png"); f.getParentFile().mkdirs(); var t = Minecraft.getInstance().getMainRenderTarget(); try (var i = Screenshot.takeScreenshot(t)) { i.writeToFile(f); say("picture " + n + " " + i.getWidth() + "x" + i.getHeight() + " at " + String.format(Locale.ROOT, "%.3f", Opening.time())); } catch (java.io.IOException x) { check("picture " + n, false, x); }
    }
}
