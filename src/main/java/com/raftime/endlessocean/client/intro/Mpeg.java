package com.raftime.endlessocean.client.intro;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Decodes MPEG-1 and progressive MPEG-2 video, frames in 4:2:0, written from the published standards (ISO 11172-2, 13818-2). Knows nothing of the game.
 * Slices of a picture do not depend on each other, so they are shared out among a few threads.
 */
public final class Mpeg implements AutoCloseable {
    /** A picture in memory: brightness, then the two colour planes of half the size each way. */
    public static final class Frame { public final byte[] y, cb, cr; public int number; Frame(int w, int h) { y = new byte[w * h]; cb = new byte[w * h / 4]; cr = new byte[w * h / 4]; } }

    private static final int I = 1, P = 2, B = 3;
    private final InputStream in; private byte[] buf = new byte[1 << 21]; private int from, to; private boolean dry;
    private final ExecutorService hands; private final int many;
    /** Size shown and size coded: whole blocks of 16. */
    public int width, height, stride, rows; public double rate;
    private int mbw, mbh; private boolean two; private final int[] intra = new int[64], inter = new int[64];
    private Frame older, newer; private final ArrayDeque<Frame> free = new ArrayDeque<>(); private boolean held; private int shown;
    // of the picture under way
    private int kind, dcShift, first; private final int[] fcode = new int[4]; private boolean fullF, fullB, qtype, alternate, intraTable;

    public Mpeg(InputStream in, int threads) throws IOException {
        this.in = in; many = Math.max(1, threads); hands = many == 1 ? null : Executors.newFixedThreadPool(many - 1, r -> { Thread t = new Thread(r, "Endless Ocean film"); t.setDaemon(true); t.setPriority(Thread.NORM_PRIORITY); return t; });
        if (!seek(0xB3)) throw new IOException("no MPEG video"); header(); older = new Frame(stride, rows); newer = new Frame(stride, rows); free.add(new Frame(stride, rows));
    }

    // ------------------------------------------------------------ the stream

    /** Makes room and reads on. False when there is nothing more. */
    private boolean more() throws IOException {
        if (dry) return false; if (from > 0) { System.arraycopy(buf, from, buf, 0, to - from); to -= from; from = 0; } if (to > buf.length - (1 << 16)) buf = Arrays.copyOf(buf, buf.length * 2);
        int n = in.read(buf, to, buf.length - to - 16); if (n < 0) { dry = true; Arrays.fill(buf, to, to + 16, (byte) 0); return false; } to += n; return true;
    }
    /** The next start code at or after a place, as an offset from the beginning of what is unread; -1 at the end. */
    private int code(int at) throws IOException {
        for (int i = at; ; ) { int e = to - from - 3; byte[] b = buf; int o = from; while (i < e) { int c = b[o + i + 2]; if ((c & 0xFE) != 0) i += 3; else if (c == 1 && b[o + i] == 0 && b[o + i + 1] == 0) return i; else i++; } if (!more()) return -1; }
    }
    private int id(int at) { return buf[from + at + 3] & 255; }
    private boolean seek(int id) throws IOException { for (int i = 0; (i = code(i)) >= 0; i += 3) if (id(i) == id) { from += i; return true; } return false; }

    private void header() throws IOException {
        int end; while ((end = code(4)) < 0 && more()) { /* the whole header first */ } if (end < 0) end = to - from; Bits b = new Bits(); b.set(buf, from + 4, from + end);
        width = b.get(12); height = b.get(12); b.get(4); double[] r = {0, 24000 / 1001., 24, 25, 30000 / 1001., 30, 50, 60000 / 1001., 60}; int k = b.get(4); rate = k < r.length ? r[k] : 0; b.get(18); b.get(1); b.get(10); b.get(1);
        int[] a = INTRA; if (b.get(1) == 1) { a = new int[64]; for (int i = 0; i < 64; i++) a[ZIGZAG[i]] = b.get(8); } System.arraycopy(a, 0, intra, 0, 64); if (b.get(1) == 1) for (int i = 0; i < 64; i++) inter[ZIGZAG[i]] = b.get(8); else Arrays.fill(inter, 16);
        if (rate == 0 || width == 0 || height == 0 || width > 4096 || height > 2304) throw new IOException("odd MPEG header"); mbw = width + 15 >> 4; mbh = height + 15 >> 4; stride = mbw * 16; rows = mbh * 16; from += end;
    }

    /**
     * The next picture in the order of showing, or null at the end. It stays untouched until the next call.
     * behind: how many pictures the caller is late; then those that no other needs are left out, but counted.
     */
    public Frame next(int behind) throws IOException {
        for (; ; ) {
            int at = code(0); if (at < 0) { if (!held) return null; held = false; newer.number = shown++; return newer; } from += at; int id = id(0);
            if (id == 0xB3) { header(); continue; } if (id == 0xB5) { extension(); continue; } if (id != 0) { from += 4; continue; }
            // a picture reaches up to the next header above the slices
            int e = 4; for (; ; ) { e = code(e); if (e < 0) { e = to - from; break; } int c = id(e); if (c == 0 || c == 0xB3 || c == 0xB8 || c == 0xB7) break; e += 3; }
            Bits b = new Bits(); b.set(buf, from + 4, from + e); b.get(10); kind = b.get(3); b.get(16); if (kind < I || kind > B) throw new IOException("picture of kind " + kind);
            if (kind != I) { fullF = b.get(1) == 1; fcode[0] = fcode[1] = b.get(3); } if (kind == B) { fullB = b.get(1) == 1; fcode[2] = fcode[3] = b.get(3); } dcShift = 0; qtype = alternate = intraTable = false;
            if (kind == B && behind > 2) { behind--; shown++; from += e; continue; }
            List<int[]> slices = new ArrayList<>(); int last = -1; for (int i = 4; i < e; i += 3) { i = code(i); if (i < 0 || i >= e) break; int c = id(i); if (last >= 0) { slices.get(slices.size() - 1)[1] = from + i; last = -1; } if (c == 0xB5) coding(from + i + 4, from + e); else if (c >= 1 && c <= 0xAF) { slices.add(new int[]{from + i, from + e}); last = i; } }
            Frame out = kind == B ? free.poll() : older; if (kind != B) { older = newer; newer = out; } draw(slices, out); from += e;
            if (kind == B) { free.add(out); out.number = shown++; return out; } if (held) { older.number = shown++; return older; } held = true;
        }
    }
    private void extension() throws IOException { int e; while ((e = code(4)) < 0 && more()) { /* all of it */ } if (e < 0) e = to - from; Bits b = new Bits(); b.set(buf, from + 4, from + e); if (b.get(4) == 1) { two = true; b.get(8); if (b.get(1) != 1 || b.get(2) != 1) throw new IOException("only progressive 4:2:0"); } from += e; }
    /** What MPEG-2 says in addition about a picture. */
    private void coding(int at, int end) throws IOException {
        Bits b = new Bits(); b.set(buf, at, end); if (b.get(4) != 8) return; for (int i = 0; i < 4; i++) fcode[i] = b.get(4); dcShift = b.get(2); if (b.get(2) != 3) throw new IOException("fields"); b.get(1); if (b.get(1) != 1) throw new IOException("interlaced"); if (b.get(1) == 1) throw new IOException("concealment vectors"); qtype = b.get(1) == 1; intraTable = b.get(1) == 1; alternate = b.get(1) == 1; if (intraTable) throw new IOException("the other table"); fullF = fullB = false;
    }

    private void draw(List<int[]> slices, Frame out) throws IOException {
        int n = slices.size(), w = Math.min(many, n); if (w <= 1) { Slice s = new Slice(); for (int[] q : slices) s.run(q[0], q[1], out); return; }
        java.util.concurrent.atomic.AtomicInteger i = new java.util.concurrent.atomic.AtomicInteger(); Runnable r = () -> { Slice s = new Slice(); for (int k; (k = i.getAndIncrement()) < n; ) { int[] q = slices.get(k); s.run(q[0], q[1], out); } };
        List<Future<?>> f = new ArrayList<>(); for (int k = 1; k < w; k++) f.add(hands.submit(r)); RuntimeException bad = null; try { r.run(); } catch (RuntimeException x) { bad = x; }
        for (Future<?> q : f) try { q.get(); } catch (ExecutionException x) { bad = x.getCause() instanceof RuntimeException z ? z : new IllegalStateException(x.getCause()); } catch (InterruptedException x) { throw new InterruptedIOException(); } if (bad != null) throw new IOException("damaged picture", bad);
    }
    @Override public void close() { if (hands != null) hands.shutdownNow(); try { in.close(); } catch (IOException e) { /* only read from */ } }

    // ------------------------------------------------------------ bits

    static final class Bits {
        byte[] d; int at, end, n; long v;
        void set(byte[] d, int at, int end) { this.d = d; this.at = at; this.end = end; n = 0; v = 0; }
        /** Fills up to at least 32 bits; beyond the end come zeros. */
        void fill() { while (n <= 56) { v |= (at < end ? d[at] & 255L : 0) << 56 - n; at++; n += 8; } }
        int peek(int c) { if (n < 32) fill(); return (int) (v >>> 64 - c); }
        void skip(int c) { v <<= c; n -= c; }
        int get(int c) { if (c == 0) return 0; if (n < 32) fill(); int r = (int) (v >>> 64 - c); v <<= c; n -= c; return r; }
        boolean over() { return at - (n >> 3) > end + 8; }
    }

    // ------------------------------------------------------------ one slice

    private final class Slice {
        final Bits b = new Bits(); final int[] c = new int[64], dc = new int[3], mv = new int[4]; Frame out; int mbx, mby, q; boolean fwd, bwd;

        void run(int from, int end, Frame out) {
            this.out = out; mby = (buf[from + 3] & 255) - 1; b.set(buf, from + 4, end); q = scale(b.get(5)); while (b.get(1) == 1) b.get(8);
            int addr = mby * mbw - 1, all = mbw * mbh; boolean start = true; reset(); mv[0] = mv[1] = mv[2] = mv[3] = 0; fwd = bwd = false;
            while (b.peek(23) != 0) {
                int step = 0; for (; ; ) { int k = vlc(STEP, 11); if (k == 34) continue; if (k == 35) { step += 33; continue; } step += k; break; }
                if (start) { addr += step; start = false; } else { if (addr + step >= all) throw new IllegalStateException("beyond the picture"); if (step > 1) { reset(); if (kind == P) { mv[0] = mv[1] = 0; fwd = true; bwd = false; } for (int k = 1; k < step; k++) { addr++; mbx = addr % mbw; mby = addr / mbw; predict(); } } addr++; }
                if (addr >= all) throw new IllegalStateException("beyond the picture"); mbx = addr % mbw; mby = addr / mbw; block(); if (b.over()) throw new IllegalStateException("cut off");
            }
        }
        private int scale(int code) { return two ? qtype ? FINE[code] : code * 2 : code; }
        private void reset() { dc[0] = dc[1] = dc[2] = 128 << dcShift; }
        private int vlc(short[] t, int bits) { int k = t[b.peek(bits)]; if (k < 0) throw new IllegalStateException("no such code"); b.skip(k & 15); return k >> 4; }

        private void block() {
            int t = kind == I ? b.get(1) == 1 ? 1 : b.get(1) == 1 ? 17 : -1 : kind == P ? vlc(TYPE_P, 6) : vlc(TYPE_B, 6); if (t < 0) throw new IllegalStateException("kind of block");
            boolean in = (t & 1) != 0; if ((t & 16) != 0) q = scale(b.get(5));
            if (in) { mv[0] = mv[1] = mv[2] = mv[3] = 0; fwd = kind == P; bwd = false; }
            else {
                reset(); if (kind == P) { fwd = true; bwd = false; if ((t & 8) != 0) vector(0, fullF); else mv[0] = mv[1] = 0; } else { fwd = (t & 8) != 0; bwd = (t & 4) != 0; if (fwd) vector(0, fullF); if (bwd) vector(2, fullB); } predict();
            }
            int cbp = in ? 63 : (t & 2) != 0 ? vlc(PATTERN, 9) : 0; int o = mby * 16 * stride + mbx * 16, oc = mby * 8 * (stride >> 1) + mbx * 8;
            if ((cbp & 32) != 0) coefficients(in, 0, out.y, o, stride); if ((cbp & 16) != 0) coefficients(in, 0, out.y, o + 8, stride); if ((cbp & 8) != 0) coefficients(in, 0, out.y, o + 8 * stride, stride); if ((cbp & 4) != 0) coefficients(in, 0, out.y, o + 8 * stride + 8, stride);
            if ((cbp & 2) != 0) coefficients(in, 1, out.cb, oc, stride >> 1); if ((cbp & 1) != 0) coefficients(in, 2, out.cr, oc, stride >> 1);
        }
        private void vector(int k, boolean full) { mv[k] = part(mv[k], fcode[k], full); mv[k + 1] = part(mv[k + 1], fcode[k + 1], full); }
        /** Vectors are kept in half pixels; whole ones are kept as they are read and doubled on use. */
        private int part(int old, int f, boolean full) { int m = vlc(MOTION, 10); if (m != 0) { boolean neg = b.get(1) == 1; int r = f - 1, d = (m - 1 << r) + (r > 0 ? b.get(r) : 0) + 1; old += neg ? -d : d; int lim = 16 << r; if (old >= lim) old -= lim * 2; else if (old < -lim) old += lim * 2; } return old; }

        private void predict() { if (fwd) { int s = fullF ? 1 : 0; copy(older, mv[0] << s, mv[1] << s, false); } if (bwd) { int s = fullB ? 1 : 0; copy(newer, mv[2] << s, mv[3] << s, fwd); } }
        private void copy(Frame f, int x, int y, boolean mix) { move(f.y, out.y, stride, mbx * 16, mby * 16, 16, x, y, rows, mix); x /= 2; y /= 2; int s = stride >> 1; move(f.cb, out.cb, s, mbx * 8, mby * 8, 8, x, y, rows >> 1, mix); move(f.cr, out.cr, s, mbx * 8, mby * 8, 8, x, y, rows >> 1, mix); }
        private static void move(byte[] a, byte[] o, int s, int px, int py, int n, int x, int y, int high, boolean mix) {
            int hx = x & 1, hy = y & 1, sx = px + (x >> 1), sy = py + (y >> 1); if (sx < 0 || sy < 0 || sx + n + hx > s || sy + n + hy > high) { sx = Math.max(0, Math.min(sx, s - n - hx)); sy = Math.max(0, Math.min(sy, high - n - hy)); } int p = sy * s + sx, d = py * s + px;
            if (!mix) {
                if (hx + hy == 0) for (int j = 0; j < n; j++, p += s, d += s) System.arraycopy(a, p, o, d, n);
                else if (hy == 0) for (int j = 0; j < n; j++, p += s, d += s) for (int i = 0; i < n; i++) o[d + i] = (byte) ((a[p + i] & 255) + (a[p + i + 1] & 255) + 1 >> 1);
                else if (hx == 0) for (int j = 0; j < n; j++, p += s, d += s) for (int i = 0; i < n; i++) o[d + i] = (byte) ((a[p + i] & 255) + (a[p + s + i] & 255) + 1 >> 1);
                else for (int j = 0; j < n; j++, p += s, d += s) for (int i = 0; i < n; i++) o[d + i] = (byte) ((a[p + i] & 255) + (a[p + i + 1] & 255) + (a[p + s + i] & 255) + (a[p + s + i + 1] & 255) + 2 >> 2);
            } else {
                if (hx + hy == 0) for (int j = 0; j < n; j++, p += s, d += s) for (int i = 0; i < n; i++) o[d + i] = (byte) ((o[d + i] & 255) + (a[p + i] & 255) + 1 >> 1);
                else if (hy == 0) for (int j = 0; j < n; j++, p += s, d += s) for (int i = 0; i < n; i++) o[d + i] = (byte) ((o[d + i] & 255) + ((a[p + i] & 255) + (a[p + i + 1] & 255) + 1 >> 1) + 1 >> 1);
                else if (hx == 0) for (int j = 0; j < n; j++, p += s, d += s) for (int i = 0; i < n; i++) o[d + i] = (byte) ((o[d + i] & 255) + ((a[p + i] & 255) + (a[p + s + i] & 255) + 1 >> 1) + 1 >> 1);
                else for (int j = 0; j < n; j++, p += s, d += s) for (int i = 0; i < n; i++) o[d + i] = (byte) ((o[d + i] & 255) + ((a[p + i] & 255) + (a[p + i + 1] & 255) + (a[p + s + i] & 255) + (a[p + s + i + 1] & 255) + 2 >> 2) + 1 >> 1);
            }
        }

        private void coefficients(boolean in, int plane, byte[] o, int at, int s) {
            int[] c = this.c; int i, sum = 0, q = this.q, high = 0; int[] w = in ? intra : inter; final int[] scan = alternate ? ALTERNATE : ZIGZAG;
            if (in) { int k = plane == 0 ? vlc(DC_Y, 9) : vlc(DC_C, 10); if (k > 0) { int d = b.get(k); dc[plane] += d < 1 << k - 1 ? d - (1 << k) + 1 : d; } c[0] = dc[plane] << 3 - dcShift; sum = c[0]; i = 0; } else { i = -1; if (b.peek(1) == 1) { i = 0; boolean neg = (b.peek(2) & 1) == 1; b.skip(2); int v = 3 * q * w[0] >> (two ? 5 : 4); if (!two) { if ((v & 1) == 0) v--; if (v < 0) v = 0; } if (v > 2047) v = 2047; c[0] = neg ? -v : v; sum = c[0]; } }
            for (; ; ) {
                int p = b.peek(16), e = p >= 1024 ? COEF[p >> 7] : COEF_LONG[p]; if (e == 0) throw new IllegalStateException("no such coefficient"); int len = e & 31; b.skip(len); int run = e >> 5 & 63, lev = e >> 11; boolean neg;
                if (run == 62) break; if (run == 63) { run = b.get(6); if (two) { lev = b.get(12); if (lev >= 2048) lev -= 4096; } else { lev = (byte) b.get(8); if (lev == 0) lev = b.get(8); else if (lev == -128) lev = b.get(8) - 256; } neg = lev < 0; if (neg) lev = -lev; } else neg = b.get(1) == 1;
                i += run + 1; if (i > 63) throw new IllegalStateException("too many coefficients"); int z = scan[i], v = (in ? 2 * lev : 2 * lev + 1) * q * w[z] >> (two ? 5 : 4); if (!two && (v & 1) == 0 && v > 0) v--; if (v > 2047) v = neg ? 2048 : 2047; v = neg ? -v : v; c[z] = v; sum += v; high |= z;
            }
            if (two && (sum & 1) == 0) { c[63] ^= 1; high |= 63; }
            if (high == 0 && i <= 0) { int v = c[0] + 4 >> 3; c[0] = 0; for (int y = 0; y < 8; y++, at += s) for (int x = 0; x < 8; x++) { int k = in ? v : (o[at + x] & 255) + v; o[at + x] = (byte) (k < 0 ? 0 : k > 255 ? 255 : k); } return; }
            idct(c); for (int y = 0, k = 0; y < 8; y++, at += s) for (int x = 0; x < 8; x++, k++) { int v = in ? c[k] : (o[at + x] & 255) + c[k]; o[at + x] = (byte) (v < 0 ? 0 : v > 255 ? 255 : v); } Arrays.fill(c, 0);
        }
    }

    // ------------------------------------------------------------ the transform: rows, then columns, in whole numbers

    private static final int W1 = 2841, W2 = 2676, W3 = 2408, W5 = 1609, W6 = 1108, W7 = 565;
    static void idct(int[] b) {
        for (int i = 0; i < 64; i += 8) {
            int x1 = b[i + 4] << 11, x2 = b[i + 6], x3 = b[i + 2], x4 = b[i + 1], x5 = b[i + 7], x6 = b[i + 5], x7 = b[i + 3], x0; if ((x1 | x2 | x3 | x4 | x5 | x6 | x7) == 0) { int v = b[i] << 3; for (int k = 0; k < 8; k++) b[i + k] = v; continue; }
            x0 = (b[i] << 11) + 128; int x8 = W7 * (x4 + x5); x4 = x8 + (W1 - W7) * x4; x5 = x8 - (W1 + W7) * x5; x8 = W3 * (x6 + x7); x6 = x8 - (W3 - W5) * x6; x7 = x8 - (W3 + W5) * x7;
            x8 = x0 + x1; x0 -= x1; x1 = W6 * (x3 + x2); x2 = x1 - (W2 + W6) * x2; x3 = x1 + (W2 - W6) * x3; x1 = x4 + x6; x4 -= x6; x6 = x5 + x7; x5 -= x7; x7 = x8 + x3; x8 -= x3; x3 = x0 + x2; x0 -= x2; x2 = 181 * (x4 + x5) + 128 >> 8; x4 = 181 * (x4 - x5) + 128 >> 8;
            b[i] = x7 + x1 >> 8; b[i + 1] = x3 + x2 >> 8; b[i + 2] = x0 + x4 >> 8; b[i + 3] = x8 + x6 >> 8; b[i + 4] = x8 - x6 >> 8; b[i + 5] = x0 - x4 >> 8; b[i + 6] = x3 - x2 >> 8; b[i + 7] = x7 - x1 >> 8;
        }
        for (int i = 0; i < 8; i++) {
            int x1 = b[i + 32] << 8, x2 = b[i + 48], x3 = b[i + 16], x4 = b[i + 8], x5 = b[i + 56], x6 = b[i + 40], x7 = b[i + 24], x0; if ((x1 | x2 | x3 | x4 | x5 | x6 | x7) == 0) { int v = b[i] + 32 >> 6; for (int k = 0; k < 64; k += 8) b[i + k] = v; continue; }
            x0 = (b[i] << 8) + 8192; int x8 = W7 * (x4 + x5) + 4; x4 = x8 + (W1 - W7) * x4 >> 3; x5 = x8 - (W1 + W7) * x5 >> 3; x8 = W3 * (x6 + x7) + 4; x6 = x8 - (W3 - W5) * x6 >> 3; x7 = x8 - (W3 + W5) * x7 >> 3;
            x8 = x0 + x1; x0 -= x1; x1 = W6 * (x3 + x2) + 4; x2 = x1 - (W2 + W6) * x2 >> 3; x3 = x1 + (W2 - W6) * x3 >> 3; x1 = x4 + x6; x4 -= x6; x6 = x5 + x7; x5 -= x7; x7 = x8 + x3; x8 -= x3; x3 = x0 + x2; x0 -= x2; x2 = 181 * (x4 + x5) + 128 >> 8; x4 = 181 * (x4 - x5) + 128 >> 8;
            b[i] = x7 + x1 >> 14; b[i + 8] = x3 + x2 >> 14; b[i + 16] = x0 + x4 >> 14; b[i + 24] = x8 + x6 >> 14; b[i + 32] = x8 - x6 >> 14; b[i + 40] = x0 - x4 >> 14; b[i + 48] = x3 - x2 >> 14; b[i + 56] = x7 - x1 >> 14;
        }
    }

    // ------------------------------------------------------------ the tables of the standard

    private static final int[] ZIGZAG = {0, 1, 8, 16, 9, 2, 3, 10, 17, 24, 32, 25, 18, 11, 4, 5, 12, 19, 26, 33, 40, 48, 41, 34, 27, 20, 13, 6, 7, 14, 21, 28, 35, 42, 49, 56, 57, 50, 43, 36, 29, 22, 15, 23, 30, 37, 44, 51, 58, 59, 52, 45, 38, 31, 39, 46, 53, 60, 61, 54, 47, 55, 62, 63};
    private static final int[] ALTERNATE = {0, 8, 16, 24, 1, 9, 2, 10, 17, 25, 32, 40, 48, 56, 57, 49, 41, 33, 26, 18, 3, 11, 4, 12, 19, 27, 34, 42, 50, 58, 35, 43, 51, 59, 20, 28, 5, 13, 6, 14, 21, 29, 36, 44, 52, 60, 37, 45, 53, 61, 22, 30, 7, 15, 23, 31, 38, 46, 54, 62, 39, 47, 55, 63};
    private static final int[] INTRA = {8, 16, 19, 22, 26, 27, 29, 34, 16, 16, 22, 24, 27, 29, 34, 37, 19, 22, 26, 27, 29, 34, 34, 38, 22, 22, 26, 27, 29, 34, 37, 40, 22, 26, 27, 29, 32, 35, 40, 48, 26, 27, 29, 32, 35, 40, 48, 58, 26, 27, 29, 34, 38, 46, 56, 69, 27, 29, 35, 38, 46, 56, 69, 83};
    private static final int[] FINE = {0, 1, 2, 3, 4, 5, 6, 7, 8, 10, 12, 14, 16, 18, 20, 22, 24, 28, 32, 36, 40, 44, 48, 52, 56, 64, 72, 80, 88, 96, 104, 112};

    /** Values and their codes, taken apart by spaces; looked up by the next bits, each entry value * 16 + length. */
    private static short[] table(int bits, String s) { short[] t = new short[1 << bits]; Arrays.fill(t, (short) -1); String[] w = s.trim().split("\\s+"); for (int i = 0; i < w.length; i += 2) { int v = Integer.parseInt(w[i]), n = w[i + 1].length(), c = Integer.parseInt(w[i + 1], 2) << bits - n; for (int k = 0; k < 1 << bits - n; k++) t[c + k] = (short) (v * 16 + n); } return t; }
    /** 34 is stuffing, 35 stands for 33 more. */
    private static final short[] STEP = table(11, "1 1 2 011 3 010 4 0011 5 0010 6 00011 7 00010 8 0000111 9 0000110 10 00001011 11 00001010 12 00001001 13 00001000 14 00000111 15 00000110 16 0000010111 17 0000010110 18 0000010101 19 0000010100 20 0000010011 21 0000010010 22 00000100011 23 00000100010 24 00000100001 25 00000100000 26 00000011111 27 00000011110 28 00000011101 29 00000011100 30 00000011011 31 00000011010 32 00000011001 33 00000011000 34 00000001111 35 00000001000");
    /** 1 drawn anew, 2 with differences, 4 from the later picture, 8 from the earlier one, 16 with a new scale. */
    private static final short[] TYPE_P = table(6, "10 1 2 01 8 001 1 00011 26 00010 18 00001 17 000001"), TYPE_B = table(6, "12 10 14 11 4 010 6 011 8 0010 10 0011 1 00011 30 00010 26 000011 22 000010 17 000001");
    private static final short[] PATTERN = table(9, "60 111 4 1101 8 1100 16 1011 32 1010 12 10011 48 10010 20 10001 40 10000 28 01111 44 01110 52 01101 56 01100 1 01011 61 01010 2 01001 62 01000 24 001111 36 001110 3 001101 63 001100 5 0010111 9 0010110 17 0010101 33 0010100 6 0010011 10 0010010 18 0010001 34 0010000 7 00011111 11 00011110 19 00011101 35 00011100 13 00011011 49 00011010 21 00011001 41 00011000 14 00010111 50 00010110 22 00010101 42 00010100 15 00010011 51 00010010 23 00010001 43 00010000 25 00001111 37 00001110 26 00001101 38 00001100 29 00001011 45 00001010 53 00001001 57 00001000 30 00000111 46 00000110 54 00000101 58 00000100 31 000000111 47 000000110 55 000000101 59 000000100 27 000000011 39 000000010 0 000000001");
    private static final short[] MOTION = table(10, "0 1 1 01 2 001 3 0001 4 000011 5 0000101 6 0000100 7 0000011 8 000001011 9 000001010 10 000001001 11 0000010001 12 0000010000 13 0000001111 14 0000001110 15 0000001101 16 0000001100");
    private static final short[] DC_Y = table(9, "0 100 1 00 2 01 3 101 4 110 5 1110 6 11110 7 111110 8 1111110 9 11111110 10 111111110 11 111111111"), DC_C = table(10, "0 00 1 01 2 10 3 110 4 1110 5 11110 6 111110 7 1111110 8 11111110 9 111111110 10 1111111110 11 1111111111");
    /** Run and level: level * 2048 + run * 32 + length. Run 62 ends the block, 63 announces plain numbers. The short table answers the first nine bits, the long one those that begin with six zeros. */
    private static final int[] COEF = new int[512], COEF_LONG = new int[1024];
    static {
        String s = "0,1 11 1,1 011 0,2 0100 2,1 0101 0,3 00101 3,1 00111 4,1 00110 1,2 000110 5,1 000111 6,1 000101 7,1 000100 0,4 0000110 2,2 0000100 8,1 0000111 9,1 0000101 0,5 00100110 0,6 00100001 1,3 00100101 3,2 00100100 10,1 00100111 11,1 00100011 12,1 00100010 13,1 00100000 0,7 0000001010 1,4 0000001100 2,3 0000001011 4,2 0000001111 5,2 0000001001 14,1 0000001110 15,1 0000001101 16,1 0000001000"
            + " 0,8 000000011101 0,9 000000011000 0,10 000000010011 0,11 000000010000 1,5 000000011011 2,4 000000010100 3,3 000000011100 4,3 000000010010 6,2 000000011110 7,2 000000010101 8,2 000000010001 17,1 000000011111 18,1 000000011010 19,1 000000011001 20,1 000000010111 21,1 000000010110 0,12 0000000011010 0,13 0000000011001 0,14 0000000011000 0,15 0000000010111 1,6 0000000010110 1,7 0000000010101 2,5 0000000010100 3,4 0000000010011 5,3 0000000010010 9,2 0000000010001 10,2 0000000010000 22,1 0000000011111 23,1 0000000011110 24,1 0000000011101 25,1 0000000011100 26,1 0000000011011"
            + " 6,3 0000000000010100 11,2 0000000000011010 12,2 0000000000011001 13,2 0000000000011000 14,2 0000000000010111 15,2 0000000000010110 16,2 0000000000010101 27,1 0000000000011111 28,1 0000000000011110 29,1 0000000000011101 30,1 0000000000011100 31,1 0000000000011011 1,15 0000000000010011 1,16 0000000000010010 1,17 0000000000010001 1,18 0000000000010000 62,0 10 63,0 000001";
        Map<String, String> m = new LinkedHashMap<>(); String[] w = s.split(" "); for (int i = 0; i < w.length; i += 2) m.put(w[i], w[i + 1]);
        for (int l = 16; l <= 31; l++) m.put("0," + l, "000000000" + five(47 - l)); for (int l = 32; l <= 40; l++) m.put("0," + l, "0000000000" + five(56 - l)); for (int l = 8; l <= 14; l++) m.put("1," + l, "0000000000" + five(39 - l));
        m.forEach((k, c) -> { int r = Integer.parseInt(k.substring(0, k.indexOf(','))), l = Integer.parseInt(k.substring(k.indexOf(',') + 1)), n = c.length(), v = l << 11 | r << 5 | n; if (n <= 9) { int a = Integer.parseInt(c, 2) << 9 - n; for (int i = 0; i < 1 << 9 - n; i++) COEF[a + i] = v; } else { int a = Integer.parseInt(c, 2) << 16 - n; for (int i = 0; i < 1 << 16 - n; i++) COEF_LONG[a + i] = v; } });
    }
    private static String five(int v) { return Integer.toBinaryString(32 | v).substring(1); }
}
