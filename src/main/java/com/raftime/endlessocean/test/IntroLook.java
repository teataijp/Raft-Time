package com.raftime.endlessocean.test;

import com.raftime.endlessocean.client.intro.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.openal.AL10;

import java.io.File;
import java.util.Locale;

/** Watches the opening film in the automated client run: pictures at set moments, what the listener really hears of the game, odd window shapes, other windows that want to open. */
public final class IntroLook {
    private IntroLook() {}
    private static final double[] AT = {2, 7, 15, 22, 26, 33, 37, 42, 53, 68, 81, 88, 91}, FADE = {.05, .75, 1.5, 2.25, 2.9}; private static int next, round, fades; private static Opening.State was = Opening.State.OFF; private static long since, frames, worst, prev; private static int act; private static float loudest;
    private static void say(String s) { System.out.println("[CLIENTTEST] intro " + s); } private static void check(String n, boolean ok, Object d) { System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static float heard() { return AL10.alGetListenerf(AL10.AL_GAIN); }

    static void order(String[] a) {
        Minecraft mc = Minecraft.getInstance(); switch (a[1]) {
            case "mute" -> Opening.mute = a[2].equals("1");
            case "space" -> { String k = a[2].equals("1") ? "keydown" : "keyup"; try { new ProcessBuilder("bash", "-c", "xdotool search --name 'Minecraft' windowfocus; sleep .2; xdotool " + k + " space").inheritIO().start(); } catch (java.io.IOException x) { check("a key", false, x); } }
            case "done" -> { check("the game is heard again", Math.abs(heard() - mc.options.getSoundSourceVolume(SoundSource.MASTER)) < .01 && Opening.ear() == 1, "listener " + heard() + ", setting " + mc.options.getSoundSourceVolume(SoundSource.MASTER)); Opening.mute = false; }
        }
    }
    public static void frame() {
        Minecraft mc = Minecraft.getInstance(); Opening.State s = Opening.state(); long n = System.nanoTime();
        if (s != was) { say(was + " to " + s + " at " + System.currentTimeMillis() + (was == Opening.State.FILM ? ", " + frames + " frames, slowest " + worst / 1000000 + " ms" : "")); if (s == Opening.State.FILM) { round++; next = act = 0; frames = worst = 0; prev = n; loudest = 0; } fades = 0; was = s; since = n; }
        if (s == Opening.State.FILM) {
            frames++; worst = Math.max(worst, n - prev); prev = n; loudest = Math.max(loudest, heard()); double t = Opening.time(); if (round > 1) { if (next == 0 && t > 5) { next = 1; check("the game is silent under it", loudest == 0 && mc.options.getSoundSourceVolume(SoundSource.MASTER) == 1, "listener " + loudest + ", setting " + mc.options.getSoundSourceVolume(SoundSource.MASTER)); } if (next == 1 && Opening.touching()) { next = 2; shot("intro_hint"); } return; }
            long w = mc.getWindow().getWindow(); // window shapes, and a window and a message that must not come through
            if (act == 0 && t > 24) { act++; mc.setScreen(new ChatScreen("hello")); SystemToast.add(mc.getToasts(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION, Component.literal("A message"), Component.literal("nobody should see now")); } if (act == 1 && t > 30) { act++; check("other windows wait", mc.screen instanceof Curtain, mc.screen); GLFW.glfwSetWindowSize(w, 700, 700); } if (act == 2 && t > 35) { act++; GLFW.glfwSetWindowSize(w, 1280, 400); } if (act == 3 && t > 39) { act++; GLFW.glfwSetWindowSize(w, 1280, 720); }
            if (next < AT.length && t >= AT[next]) { shot(String.format(Locale.ROOT, "intro_%02.0f_picture_%d", AT[next], Opening.number())); next++; if (next == 2) check("the game is silent", loudest == 0 && mc.options.getSoundSourceVolume(SoundSource.MASTER) == 1, "listener " + loudest + ", setting " + mc.options.getSoundSourceVolume(SoundSource.MASTER)); }
        }
        if (s == Opening.State.FADE && round == 1 && fades < FADE.length && (n - since) / 1e9 >= FADE[fades]) { say(String.format(Locale.ROOT, "fade %.2f s, listener %.3f", (n - since) / 1e9, heard())); shot(String.format(Locale.ROOT, "intro_fade_%d", fades++)); }
    }
    private static void shot(String n) {
        File f = new File(System.getProperty("endlessocean.pictures", "screenshots"), n + ".png"); f.getParentFile().mkdirs(); var t = Minecraft.getInstance().getMainRenderTarget(); try (var i = Screenshot.takeScreenshot(t)) { i.writeToFile(f); say("picture " + n + " " + i.getWidth() + "x" + i.getHeight() + " at " + String.format(Locale.ROOT, "%.3f", Opening.time())); } catch (java.io.IOException x) { check("picture " + n, false, x); }
    }
}
