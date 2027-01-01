package com.raftime.endlessocean.client.intro;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

/** Decodes ahead on a thread of its own and hands over whichever picture is due by the clock of the sound. Late pictures are left out, the sound never waits. */
final class Film implements AutoCloseable {
    private static final int AHEAD = 12;
    private static final class Slot { ByteBuffer y, cb, cr; int number; float light; }
    final Voice voice; private final Voice.Source source; private final Thread hand; private final ArrayDeque<Slot> free = new ArrayDeque<>(), ready = new ArrayDeque<>(); private boolean closed, over; private int done;
    private int width, height, stride, rows; private double rate = 60; private final int[] tex = new int[3]; private boolean made, any; private float light; volatile String trouble; int shown, missed; private int last = -1;

    Film(Voice.Source picture, Voice.Source sound, String device) {
        source = picture; voice = new Voice(sound, device); voice.start(); hand = new Thread(this::decode, "Endless Ocean film picture"); hand.setDaemon(true); hand.setPriority(Thread.NORM_PRIORITY + 1); hand.start();
    }
    private void decode() {
        List<Slot> all = new ArrayList<>();
        try (Mpeg m = new Mpeg(source.open(), Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)))) {
            synchronized (this) { width = m.width; height = m.height; stride = m.stride; rows = m.rows; rate = m.rate; } int n = stride * rows;
            for (int i = 0; i < AHEAD; i++) { Slot s = new Slot(); s.y = MemoryUtil.memAlloc(n); s.cb = MemoryUtil.memAlloc(n / 4); s.cr = MemoryUtil.memAlloc(n / 4); all.add(s); } synchronized (this) { free.addAll(all); }
            for (int next = 0; ; ) {
                Slot s; synchronized (this) { while (!closed) { late(); if (!free.isEmpty()) break; wait(10); } if (closed) return; s = free.poll(); } Mpeg.Frame f = m.next(Math.max(0, (int) (voice.time() * rate) - next)); if (f == null) { synchronized (this) { over = true; free.add(s); } return; }
                next = f.number + 1; s.number = f.number; s.y.clear(); s.y.put(f.y).flip(); s.cb.clear(); s.cb.put(f.cb).flip(); s.cr.clear(); s.cr.put(f.cr).flip(); long sum = 0; int k = 0; for (int i = 0; i < f.y.length; i += 997, k++) sum += f.y[i] & 255; s.light = sum / (float) k; synchronized (this) { ready.add(s); done++; }
            }
        } catch (InterruptedException | InterruptedIOException e) { /* closed */ } catch (Throwable e) { trouble = e.toString(); } finally {
            synchronized (this) { while (!closed) try { wait(); } catch (InterruptedException e) { closed = true; } ready.clear(); free.clear(); for (Slot s : all) { MemoryUtil.memFree(s.y); MemoryUtil.memFree(s.cb); MemoryUtil.memFree(s.cr); } all.clear(); }
        }
    }
    /** Gives up pictures that are past already. Left to the drawing, a game with few frames a second would take only so many away each time, and the picture would fall further and further behind the sound. */
    private void late() { int want = (int) (voice.time() * rate + .01); while (ready.size() > 1) { Slot a = ready.poll(); if (ready.peek().number > want) { ready.addFirst(a); return; } free.add(a); missed++; } }
    synchronized boolean primed() { return voice.ready && (done >= AHEAD - 2 || over); }
    void begin() { voice.begin(); }
    double time() { return voice.time(); }
    synchronized boolean ended() { return over && ready.isEmpty() || voice.time() > 600; }
    /** Hardly anything to see just now. */
    boolean dark() { return !any || light < 17.5f; }
    int width() { return width; } int height() { return height; } float across() { return width / (float) stride; } float down() { return height / (float) rows; }

    /** On the render thread: brings the due picture to the graphics card. True when there is one to show; it is then bound to nothing, see tex(). */
    boolean due() {
        synchronized (this) {
            if (closed) return false; int want = (int) (voice.time() * rate + .01); Slot take = null; while (!ready.isEmpty() && ready.peek().number <= want) { if (take != null) { free.add(take); missed++; } take = ready.poll(); }
            if (take != null) { if (!made) make(); upload(0, stride, rows, take.y); upload(1, stride / 2, rows / 2, take.cb); upload(2, stride / 2, rows / 2, take.cr); GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4); light = take.light; last = take.number; any = true; shown++; free.add(take); notifyAll(); }
            return any;
        }
    }
    int number() { return last; }
    int tex(int i) { return tex[i]; }
    private void make() {
        for (int i = 0; i < 3; i++) { tex[i] = GlStateManager._genTexture(); RenderSystem.bindTexture(tex[i]); int f = GL11.GL_LINEAR; GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, f); GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, f); GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE); GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE); GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
            GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R8, i == 0 ? stride : stride / 2, i == 0 ? rows : rows / 2, 0, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, null); } made = true;
    }
    private void upload(int i, int w, int h, ByteBuffer b) {
        GlStateManager._glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0); GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 1); GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0); GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0); GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0); RenderSystem.bindTexture(tex[i]); GlStateManager._texSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, w, h, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, MemoryUtil.memAddress(b));
    }
    /** On the render thread. */
    @Override public void close() { voice.quit(); synchronized (this) { closed = true; notifyAll(); } hand.interrupt(); if (made) for (int i = 0; i < 3; i++) GlStateManager._deleteTexture(tex[i]); made = any = false; }
}
