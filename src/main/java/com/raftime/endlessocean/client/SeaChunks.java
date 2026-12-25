package com.raftime.endlessocean.client;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.ocean.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.core.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which columns of water the moving sea draws instead of the game: open sea only, never next to anything else, so the outermost
 * ring always lies still and joins the game's own water. In the Nether the same is done with open lava, but only around ships,
 * to keep it out of their hulls. Chunk builders ask here on their own threads and leave a note of what they really left out;
 * only that is drawn, so nothing is ever missing or there twice while chunks are rebuilt.
 */
public final class SeaChunks {
    private SeaChunks() {}
    static final int CELL = Ocean.CELL; private static final short[] NONE = new short[16];
    private static final long LINGER = 500_000_000L;

    /** One chunk. Rows of 16 bits, one row per x, one bit per z. */
    static final class Patch {
        final int cx, cz; private Patch(int x, int z) { cx = x; cz = z; }
        short[] base = NONE, wet = NONE; volatile short[] own = NONE; boolean inRange, whole;
        /** What the last build of the chunk left out, and what it drew itself. */
        private final short[] left = new short[16], kept = new short[16]; private long changed; private boolean moved;
        short[] drawn = NONE; byte[] light; int[] tint; long tinted;
        private synchronized void note(int x, int z, boolean out) { int b = 1 << z; boolean was = (left[x] & b) != 0; if (out) { left[x] |= (short) b; kept[x] &= (short) ~b; } else { left[x] &= (short) ~b; kept[x] |= (short) b; } if (was != out) { changed = System.nanoTime(); moved = true; } }
        /** What is ours is always drawn, even while an older build of the chunk still shows it too, and what a build no longer leaves out stays until that build is on the screen: for a moment there may be two still surfaces in one place, but never none. */
        private synchronized void settle() {
            short[] o = own; if (!moved && wet == seen && o == claimed) return; boolean linger = System.nanoTime() - changed < LINGER; short[] d = new short[16]; boolean all = true; seen = wet; claimed = o;
            for (int x = 0; x < 16; x++) { d[x] = (short) ((o[x] | left[x] | (linger ? drawn[x] : 0)) & wet[x]); all &= d[x] == -1; } drawn = d; whole = all; if (!linger) moved = false;
        }
        private short[] seen, claimed;
        /** Water in a finished chunk that neither the game nor the sea draws; for the tests. */
        synchronized int holes() { int n = 0; for (int x = 0; x < 16; x++) n += Integer.bitCount(left[x] & wet[x] & ~drawn[x] & 0xffff); return n; }
        synchronized String of(int x, int z) { int b = 1 << z; return "wet " + ((wet[x] & b) != 0) + ", open " + ((base[x] & b) != 0) + ", ours " + ((own[x] & b) != 0) + ", left out " + ((left[x] & b) != 0) + ", kept " + ((kept[x] & b) != 0) + ", drawn " + ((drawn[x] & b) != 0); }
        /** False while the game still draws water here that should be moving. */
        private synchronized boolean ready() { if (!inRange) return false; short[] o = own; for (int x = 0; x < 16; x++) if ((kept[x] & o[x]) != 0) return false; return true; }
        boolean any() { for (short s : drawn) if (s != 0) return true; return false; }
        boolean has(int x, int z) { return (drawn[x] >> z & 1) != 0; }
    }
    static final ConcurrentHashMap<Long, Patch> ALL = new ConcurrentHashMap<>();
    private static ClientLevel of; private static volatile boolean on; private static volatile int layer = WaveModel.WATER_BLOCK_Y; static boolean hot, broken; private static int next, ticks; public static int rebuilds;
    static boolean on() { return on; }
    static Patch at(int cx, int cz) { return ALL.get(ChunkPos.asLong(cx, cz)); }
    static boolean drawn(int x, int z) { Patch p = at(x >> 4, z >> 4); return p != null && p.has(x & 15, z & 15); }

    /** Called from chunk building threads for every block of water and lava. */
    public static boolean replaces(int x, int y, int z, FluidState f) {
        if (y != layer) return false; Patch p = at(x >> 4, z >> 4); if (p == null) return false;
        boolean out = on && f.isSource() && (p.own[x & 15] >> (z & 15) & 1) != 0; p.note(x & 15, z & 15, out); return out;
    }

    public static int holes() { int n = 0; for (Patch p : ALL.values()) n += p.holes(); return n; }
    public static String who(int x, int z) { Patch p = at(x >> 4, z >> 4); return p == null ? "unknown chunk" : p.of(x & 15, z & 15); }
    /** How far from the camera the swell is drawn. */
    static int reach() { return Math.min(EOConfig.WAVE_RANGE.get(), Minecraft.getInstance().options.getEffectiveRenderDistance()) * 16; }

    public static void loaded(net.neoforged.neoforge.event.level.ChunkEvent.Load e) {
        if (!(e.getLevel() instanceof ClientLevel l) || l != of || !(e.getChunk() instanceof LevelChunk c)) return; // everything else is found by the round
        read(c); for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { Patch p = at(c.getPos().x + a, c.getPos().z + b); if (p != null) p.tinted = l.getGameTime(); claim(l, p); }
    }
    public static void unloaded(net.neoforged.neoforge.event.level.ChunkEvent.Unload e) { if (e.getLevel() == of) ALL.remove(e.getChunk().getPos().toLong()); }

    static void tick(Minecraft mc) {
        ClientLevel l = mc.level; if (l != of) { of = l; ALL.clear(); on = broken = false; Arrays.fill(DAMP_X, Integer.MIN_VALUE); }
        if (l == null) return; hot = Ocean.hot(l); layer = Ocean.seaLevel(l) - 1;
        boolean want = EOConfig.WAVES.get() && !broken && IrisBridge.usable() && (hot || Ocean.client().appliesTo(l)) && l.getMinBuildHeight() <= layer && l.getMaxBuildHeight() > layer; if (want != on) { on = want; next = 0; for (Patch p : ALL.values()) claim(l, p); }
        ticks++; ChunkPos c = new ChunkPos(BlockPos.containing(mc.gameRenderer.getMainCamera().getPosition()));
        if (on) {
            int r = hot ? 6 : reach() / 16 + 3, w = 2 * r + 1; for (int n = 0; n < 8; n++) { int[] o = ring(next = (next + 1) % (w * w)); again(l, c.x + o[0], c.z + o[1]); }
            if (ticks % 5 == 0) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) again(l, c.x + x, c.z + z);
        }
        for (Patch p : ALL.values()) p.settle();
        if (ticks % 100 == 0) ALL.values().removeIf(p -> !l.hasChunk(p.cx, p.cz));
        if (on && !hot) damp(l, mc.gameRenderer.getMainCamera().getPosition());
    }
    private static void again(ClientLevel l, int cx, int cz) {
        LevelChunk c = l.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false); if (c == null) return;
        if (read(c)) { Ocean.client().touched(cx, cz); for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) claim(l, at(cx + a, cz + b)); } else claim(l, at(cx, cz));
    }
    /** The n-th place of a square spiral. */
    private static int[] ring(int n) {
        if (n == 0) return new int[]{0, 0}; int k = (int) Math.ceil((Math.sqrt(n + 1) - 1) / 2), side = 2 * k, i = n - (2 * k - 1) * (2 * k - 1), q = i / side, s = i % side - k;
        return switch (q) { case 0 -> new int[]{s, -k}; case 1 -> new int[]{k, s}; case 2 -> new int[]{-s, k}; default -> new int[]{-k, -s}; };
    }

    /** Looks at the surface of a chunk. True when it has changed. */
    private static boolean read(LevelChunk c) {
        int cx = c.getPos().x, cz = c.getPos().z; Patch p = ALL.computeIfAbsent(c.getPos().toLong(), k -> new Patch(cx, cz)); short[] base = new short[16], wet = new short[16];
        if (layer >= c.getMinBuildHeight() && layer < c.getMaxBuildHeight()) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            FluidState f = c.getFluidState(x, layer, z); if (!f.isSource() || !f.is(hot ? FluidTags.LAVA : FluidTags.WATER)) continue; wet[x] |= (short) (1 << z);
            if (hot ? c.getBlockState(new BlockPos(cx * 16 + x, layer + 1, cz * 16 + z)).isAir() : Ocean.isOpen(c, x, z)) base[x] |= (short) (1 << z);
        }
        var data = c.getLevel().getLightEngine().getLayerListener(LightLayer.BLOCK).getDataLayerData(SectionPos.of(cx, layer + 1 >> 4, cz)); byte[] light = null;
        if (data != null && !data.isEmpty()) { light = new byte[256]; for (int i = 0; i < 256; i++) light[i] = (byte) data.get(i >> 4, layer + 1 & 15, i & 15); } p.light = light;
        if (!Arrays.equals(wet, p.wet)) p.wet = wet; if (Arrays.equals(base, p.base)) return false; p.base = base; return true;
    }
    /** Decides which columns are ours: open, with open water all around, close enough, and where there is any swell to show. */
    private static void claim(ClientLevel l, Patch p) {
        if (p == null) return; p.inRange = on && near(p); short[] own = NONE;
        if (p.inRange) {
            own = new short[16]; boolean[] calm = new boolean[36]; if (!hot) { Ocean o = Ocean.client(); for (int i = 0; i < 36; i++) calm[i] = o.cell(l, p.cx * 4 + i / 6 - 1, p.cz * 4 + i % 6 - 1) <= 0; }
            Patch w = at(p.cx - 1, p.cz), e = at(p.cx + 1, p.cz);
            for (int x = 0; x < 16; x++) {
                int m = open(p, x) & (x > 0 ? open(p, x - 1) : open(w, p.cx - 1, p.cz, 15)) & (x < 15 ? open(p, x + 1) : open(e, p.cx + 1, p.cz, 0)); int row = m >> 1 & 0xffff;
                if (!hot) for (int k = 0; k < 4; k++) { boolean still = true; for (int a = 0; a < 3; a++) for (int b = 0; b < 3; b++) still &= calm[(x / 4 + a) * 6 + k + b]; if (still) row &= ~(15 << k * 4); }
                own[x] = (short) row;
            }
        }
        if (Arrays.equals(own, p.own)) return; p.own = own; rebuilds++; Minecraft.getInstance().levelRenderer.setSectionDirty(p.cx, layer >> 4, p.cz);
    }
    private static int open(Patch p, int x) { return open(p, p.cx, p.cz, x); }
    /** A row and its two neighbours are open where the result has a bit; shifted by one, bit 0 being the column before the chunk. */
    private static int open(Patch p, int cx, int cz, int x) {
        if (p == null) return 0; Patch n = at(cx, cz - 1), s = at(cx, cz + 1); int m = (p.base[x] & 0xffff) << 1 | (n == null ? 0 : (n.base[x] & 0xffff) >> 15) | (s == null ? 0 : (s.base[x] & 1) << 17); return m & m << 1 & m >> 1;
    }
    private static boolean near(Patch p) {
        double x0 = p.cx * 16, z0 = p.cz * 16;
        if (hot) { for (ClientState.Seen q : ClientState.FLEET.values()) { var s = q.sub(); if (s == null) continue; var b = s.boundingBox(); double m = p.inRange ? 12 : 4; if (b.maxX() > x0 - m && b.minX() < x0 + 16 + m && b.maxZ() > z0 - m && b.minZ() < z0 + 16 + m) return true; } return false; }
        Vec3 c = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(); double dx = Math.max(0, Math.max(x0 - c.x, c.x - x0 - 16)), dz = Math.max(0, Math.max(z0 - c.z, c.z - z0 - 16)); return Math.sqrt(dx * dx + dz * dz) < reach() + (p.inRange ? 48 : 20);
    }

    // ---- how high the swell runs, cell by cell, eased so that a wall put up in the water calms it gently
    private static final int GRID = 128; private static final int[] DAMP_X = new int[GRID * GRID], DAMP_Z = new int[GRID * GRID]; private static final float[] DAMP = new float[GRID * GRID], GOAL = new float[GRID * GRID];
    private static void damp(ClientLevel l, Vec3 cam) {
        Ocean o = Ocean.client(); int r = reach() / CELL + 8, mx = Mth.floor(cam.x) >> 2, mz = Mth.floor(cam.z) >> 2;
        for (int x = mx - r; x <= mx + r; x++) for (int z = mz - r; z <= mz + r; z++) {
            int i = index(x, z); boolean fresh = DAMP_X[i] != x || DAMP_Z[i] != z;
            if (fresh || (x * 3 + z + ticks & 7) == 0) { Patch p = at(x >> 2, z >> 2); GOAL[i] = p != null && !p.ready() ? 0 : (float) o.strength(l, x, z); }
            if (fresh) { DAMP_X[i] = x; DAMP_Z[i] = z; DAMP[i] = GOAL[i]; } else DAMP[i] += (GOAL[i] - DAMP[i]) * 0.15f;
        }
    }
    private static int index(int x, int z) { return (x & GRID - 1) * GRID + (z & GRID - 1); }
    static float damp(int cellX, int cellZ) { int i = index(cellX, cellZ); return DAMP_X[i] == cellX && DAMP_Z[i] == cellZ ? DAMP[i] : 0; }

    /** Colour of the water by biome at every fourth block, corners included. */
    static int[] tint(ClientLevel l, Patch p) {
long now = l.getGameTime(); if (p.tint != null && (p.tinted < 0 || now >= p.tinted && now - p.tinted < 20)) return p.tint;
        int[] t = new int[25]; for (int i = 0; i < 25; i++) t[i] = net.minecraft.client.renderer.BiomeColors.getAverageWaterColor(l, new BlockPos(p.cx * 16 + i / 5 * 4, layer, p.cz * 16 + i % 5 * 4));
        // colours blend with the chunks around, so they are looked at again until all of those are there
        boolean all = p.tint != null; for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) all &= l.hasChunk(p.cx + a, p.cz + b); p.tinted = all ? -1 : now; return p.tint = t;
    }
}
