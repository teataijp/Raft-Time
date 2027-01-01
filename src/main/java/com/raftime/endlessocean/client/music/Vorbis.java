package com.raftime.endlessocean.client.music;

import com.jcraft.jogg.*;
import com.jcraft.jorbis.*;

import java.io.*;

/** Reads an Ogg Vorbis file, stereo, frame by frame, with the decoder the game brings along. */
public final class Vorbis implements Reel.Source {
    private static final int CHUNK = 8192;
    private final InputStream in; private final SyncState sync = new SyncState(); private final StreamState stream = new StreamState(); private final Page page = new Page(); private final Packet packet = new Packet(); private final Info info = new Info(); private final DspState dsp = new DspState(); private final Block block;
    private final float[][][] pcm = new float[1][][]; private final int[] index; private boolean end;

    public Vorbis(InputStream in) throws IOException { this(in, Reel.RATE); }
    public Vorbis(InputStream in, int rate) throws IOException {
        this.in = in; sync.init(); if (!turn()) throw new IOException("not an Ogg file"); stream.init(page.serialno()); info.init(); Comment c = new Comment(); c.init(); stream.pagein(page);
        for (int i = 0; i < 3; i++) { if (!next()) throw new IOException("the headers are cut off"); if (info.synthesis_headerin(c, packet) < 0) throw new IOException("not a Vorbis file"); }
        if (info.channels != 2 || info.rate != rate) throw new IOException("expected stereo at " + rate); dsp.synthesis_init(info); block = new Block(dsp); index = new int[info.channels];
    }
    /** The next page of the file. */
    private boolean turn() throws IOException {
        for (; ; ) { int r = sync.pageout(page); if (r == 1) return true; int at = sync.buffer(CHUNK), n = in.read(sync.data, at, CHUNK); if (n < 0) return false; sync.wrote(n); }
    }
    private boolean next() throws IOException { for (; ; ) { int r = stream.packetout(packet); if (r == 1) return true; if (r == 0) { if (!turn()) return false; stream.pagein(page); } } }

    @Override public int read(float[] out, int off, int frames) throws IOException {
        for (; ; ) {
            int n = end ? 0 : dsp.synthesis_pcmout(pcm, index);
            if (n > 0) { n = Math.min(n, frames); float[][] p = pcm[0]; for (int i = 0; i < n; i++) { out[(off + i) * 2] = p[0][index[0] + i]; out[(off + i) * 2 + 1] = p[1][index[1] + i]; } dsp.synthesis_read(n); return n; }
            if (end || !next()) { end = true; return -1; } if (block.synthesis(packet) == 0) dsp.synthesis_blockin(block);
        }
    }
    @Override public void close() { end = true; try { in.close(); } catch (IOException e) { /* only read from */ } }
}
