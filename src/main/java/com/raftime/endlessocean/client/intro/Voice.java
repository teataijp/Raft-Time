package com.raftime.endlessocean.client.intro;

import com.raftime.endlessocean.client.music.Vorbis;
import org.lwjgl.openal.*;
import org.lwjgl.system.MemoryUtil;

import java.io.*;
import java.nio.*;

/**
 * The sound of the film, and its clock. It has an output of its own beside the game's, so that the game can be silent meanwhile and nothing of its settings is touched.
 * OpenAL is only used on this one thread, with a context that belongs to the thread. Without any sound the clock simply runs on.
 */
final class Voice extends Thread {
    interface Source { InputStream open() throws IOException; }
    private static final int RATE = 48000, PIECE = 4800, PIECES = 6;
    private final Source source; private final String device; volatile float volume = 1; private volatile boolean go, stop; volatile boolean ready; volatile String trouble;
    /** The film's zero on the computer's clock. Drawn gently toward what is really heard. */
    private volatile long zero; private volatile boolean runs;

    Voice(Source s, String device) { super("Endless Ocean film sound"); source = s; this.device = device; setDaemon(true); }
    void begin() { zero = System.nanoTime(); runs = true; go = true; }
    /** Fades out within a moment and ends. */
    void quit() { stop = true; }
    /** Seconds into the film. */
    double time() { return runs ? (System.nanoTime() - zero) / 1e9 : 0; }

    @Override
    public void run() {
        long dev = 0, ctx = 0; ByteBuffer raw = MemoryUtil.memAlloc(PIECE * 4); Vorbis in = null;
        try {
            in = new Vorbis(new BufferedInputStream(source.open(), 1 << 16), RATE); dev = device.isEmpty() ? 0 : ALC10.alcOpenDevice(device); if (dev == 0) dev = ALC10.alcOpenDevice((ByteBuffer) null); if (dev == 0) throw new IOException("no sound device");
            ALCCapabilities caps = ALC.createCapabilities(dev); if (!caps.ALC_EXT_thread_local_context) throw new IOException("no context for one thread"); ctx = ALC10.alcCreateContext(dev, (IntBuffer) null); if (ctx == 0 || !EXTThreadLocalContext.alcSetThreadContext(ctx)) throw new IOException("no sound context"); AL.createCapabilities(caps);
            int src = AL10.alGenSources(); AL10.alSourcei(src, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE); int[] sizes = new int[PIECES * 2]; int head = 0, tail = 0; float[] pcm = new float[PIECE * 2]; long gone = 0; boolean dry = false; float fade = 1; float sent = -1;
            for (int i = 0; i < PIECES; i++) { int n = fill(in, pcm, raw); if (n == 0) { dry = true; break; } int b = AL10.alGenBuffers(); AL10.alBufferData(b, AL10.AL_FORMAT_STEREO16, raw, RATE); AL10.alSourceQueueBuffers(src, b); sizes[tail++ % sizes.length] = n; }
            ready = true; while (!go && !stop) Thread.sleep(2); boolean first = true; long since = System.nanoTime();
            while (true) {
                if (stop && (fade -= .04f) <= 0) break; float g = volume * Math.max(0, fade); if (g != sent) { AL10.alListenerf(AL10.AL_GAIN, g); sent = g; } if (first && !stop) { AL10.alSourcePlay(src); zero = System.nanoTime(); first = false; }
                for (int k = AL10.alGetSourcei(src, AL10.AL_BUFFERS_PROCESSED); k > 0; k--) { int b = AL10.alSourceUnqueueBuffers(src); gone += sizes[head++ % sizes.length]; int n = dry ? 0 : fill(in, pcm, raw); if (n == 0) { dry = true; AL10.alDeleteBuffers(b); } else { AL10.alBufferData(b, AL10.AL_FORMAT_STEREO16, raw, RATE); AL10.alSourceQueueBuffers(src, b); sizes[tail++ % sizes.length] = n; } }
                int state = AL10.alGetSourcei(src, AL10.AL_SOURCE_STATE); if (state != AL10.AL_PLAYING) { if (dry && head == tail) break; AL10.alSourcePlay(src); }
                else { double heard = (gone + AL10.alGetSourcei(src, AL11.AL_SAMPLE_OFFSET)) / (double) RATE, off = time() - heard; if (heard > 0) zero += (long) (off * 1e9 * (Math.abs(off) > .12 ? 1 : .03)); }
                if (AL10.alGetError() != AL10.AL_NO_ERROR && System.nanoTime() - since > 2_000_000_000L) throw new IOException("the sound device went away"); Thread.sleep(8);
            }
        } catch (InterruptedException e) { /* told to end */ } catch (Throwable e) { trouble = e.toString(); } finally {
            ready = true; if (ctx != 0) { EXTThreadLocalContext.alcSetThreadContext(0); AL.setCurrentThread(null); ALC10.alcDestroyContext(ctx); } if (dev != 0) ALC10.alcCloseDevice(dev); MemoryUtil.memFree(raw); if (in != null) in.close();
        }
    }
    private static int fill(Vorbis in, float[] pcm, ByteBuffer raw) throws IOException {
        int n = 0; while (n < PIECE) { int k = in.read(pcm, n, PIECE - n); if (k < 0) break; n += k; } raw.clear(); for (int i = 0; i < n * 2; i++) raw.putShort((short) Math.max(-32768, Math.min(32767, Math.round(pcm[i] * 32767)))); raw.flip(); return n;
    }
}
