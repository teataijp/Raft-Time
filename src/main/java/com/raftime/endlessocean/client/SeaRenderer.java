package com.raftime.endlessocean.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.*;
import org.joml.*;

import java.lang.Math;
import java.util.*;

/**
 * The part of the sea that moves. It is ordinary water in every way but its height: the game's own picture, colour, light and
 * render type, drawn right before the other translucent blocks, so a shader pack treats it like any other water. Hulls stay dry
 * because the surface is simply not built inside them. Water the game draws itself (lakes, sheltered corners, or all of it when
 * the moving sea is off) is kept out of hulls by a lid that only writes depth, the way the game does it for boats.
 */
public final class SeaRenderer {
    private SeaRenderer() {}
    private static final float TOP = 8 / 9f - 0.001f;
    private static final ByteBufferBuilder BYTES = new ByteBufferBuilder(1 << 20), LIDS = new ByteBufferBuilder(1 << 14); private static VertexBuffer mesh, lava; private static boolean filled, melted;
    /** Corner of the block grid the current mesh is built around. */
    private static int ox, oz; private static boolean pack, sea; private static int id; private static float u0, v0, u1, v1;
    /** Time spent, for the tests. */
    public static long spent, frames; public static int quads; public static boolean packed() { return IrisBridge.pack(); } public static boolean broken() { return SeaChunks.broken; }

    private static boolean stale = true, cold = true; private static Vec3 from, hearth;
    public static void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre e) { stale = cold = true; SeaChunks.frame++; }

    /** Called at the start of every layer of terrain, also while Iris draws shadows. */
    public static void layer(RenderType type, double x, double y, double z, Matrix4f view, Matrix4f projection) {
        boolean water = type == RenderType.translucent(); if (!water && type != RenderType.solid()) return;
        Minecraft mc = Minecraft.getInstance(); ClientLevel l = mc.level; if (l == null) return;
        try {
            boolean shadow = IrisBridge.shadow(); Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
            // built once a frame, by whichever pass comes first: were the shadows a frame behind, the waves would shade themselves
            if (water && (stale || !cam.equals(from))) { long t = System.nanoTime(); water(mc, l, cam); spent += System.nanoTime() - t; frames++; stale = false; from = cam; }
            if (!water && SeaChunks.hot && (cold || !cam.equals(hearth))) { melt(mc, l, cam); cold = false; hearth = cam; }
            if (water && filled) draw(type, mesh, view, projection, x, y, z); if (!water && melted && SeaChunks.hot) draw(type, lava, view, projection, x, y, z);
            if (water && !shadow) lids(mc, l, new Vec3(x, y, z), view, projection);
        } catch (RuntimeException e) { SeaChunks.broken = true; com.mojang.logging.LogUtils.getLogger().error("The moving sea could not be drawn; still water takes its place", e); }
    }
    /** Milliseconds one frame of the sea takes here, once the machine has warmed up. */
    public static double bench() { Minecraft mc = Minecraft.getInstance(); Vec3 c = mc.gameRenderer.getMainCamera().getPosition(); long t = 0; for (int i = 0; i < 400; i++) { if (i == 200) t = System.nanoTime(); water(mc, mc.level, c); } return (System.nanoTime() - t) / 200e6; }
    private static void draw(RenderType type, VertexBuffer b, Matrix4f view, Matrix4f projection, double x, double y, double z) {
        type.setupRenderState(); ShaderInstance s = RenderSystem.getShader(); float dx = (float) (ox - x), dy = (float) (WaveModel.WATER_BLOCK_Y - y), dz = (float) (oz - z);
        // the game's own shader measures fog from the offset position; a pack measures it itself
        boolean offset = !IrisBridge.pack() && s.CHUNK_OFFSET != null; if (s.CHUNK_OFFSET != null) s.CHUNK_OFFSET.set(offset ? dx : 0, offset ? dy : 0, offset ? dz : 0);
        b.bind(); b.drawWithShader(offset ? view : new Matrix4f(view).translate(dx, dy, dz), projection, s); if (offset) s.CHUNK_OFFSET.set(0f, 0f, 0f); VertexBuffer.unbind(); type.clearRenderState();
    }
    private static VertexBuffer upload(VertexBuffer to, BufferBuilder b) {
        MeshData d = b.build(); if (d == null) return null; if (to == null) to = new VertexBuffer(VertexBuffer.Usage.DYNAMIC); to.bind(); to.upload(d); VertexBuffer.unbind(); return to;
    }
    private static BufferBuilder begin(Minecraft mc, String picture, net.minecraft.world.level.block.Block block) {
        pack = IrisBridge.pack(); id = pack ? IrisBridge.id(block.defaultBlockState()) : -1;
        TextureAtlasSprite t = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.withDefaultNamespace(picture)); float k = t.uvShrinkRatio(), mu = (t.getU0() + t.getU1()) / 2, mv = (t.getV0() + t.getV1()) / 2;
        u0 = Mth.lerp(k, t.getU0(), mu); u1 = Mth.lerp(k, t.getU1(), mu); v0 = Mth.lerp(k, t.getV0(), mv); v1 = Mth.lerp(k, t.getV1(), mv);
        return new BufferBuilder(BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
    }

    // ---------------------------------------------------------------- hulls

    /** A ship as the sea sees it. */
    private static final class Hull {
        final HullProfile h; final Matrix4d in; final AABB box; final Pose3dc pose; final ClientState.Seen seen;
        /** Middle of the hull and its heading, for the wake. */
        final double mx, mz, fx, fz, half, wide; final float speed;
        Hull(ClientState.Seen q, HullProfile h, float pt) {
            this.h = h; seen = q; ClientSubLevel s = q.sub(); pose = s.renderPose(pt); var b = s.boundingBox(); box = new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).inflate(2);
            var p = pose.position(); var r = pose.rotationPoint(); in = new Matrix4d().translate(p.x() - ox, p.y() - WaveModel.WATER_BLOCK_Y, p.z() - oz).rotate(new Quaterniond(pose.orientation())).translate(-(r.x() - h.minX), -r.y(), -(r.z() - h.minZ)).invert();
            double yaw = ShipPhysics.heading(pose, q.facing()); Vec3 m = Ships.toWorld(pose, new Vec3(h.minX + h.sizeX / 2.0, q.is.core().getY(), h.minZ + h.sizeZ / 2.0)); mx = m.x - ox; mz = m.z - oz; fx = Math.sin(yaw); fz = Math.cos(yaw);
            boolean along = q.facing().getAxis() == net.minecraft.core.Direction.Axis.X; half = (along ? h.sizeX : h.sizeZ) / 2.0; wide = (along ? h.sizeZ : h.sizeX) / 2.0; speed = Math.max(0, q.speed);
        }
        /** True where the hull keeps the surface out; coordinates of the mesh. */
        boolean holds(double x, double y, double z) {
            int i = (int) Math.floor(in.m00() * x + in.m10() * y + in.m20() * z + in.m30()), k = (int) Math.floor(in.m02() * x + in.m12() * y + in.m22() * z + in.m32()); if (i < 0 || k < 0 || i >= h.sizeX || k >= h.sizeZ) return false;
            int c = i * h.sizeZ + k; double ly = in.m01() * x + in.m11() * y + in.m21() * z + in.m31(); return h.bottom[c] != Float.MAX_VALUE && ly > h.bottom[c] && (ly <= h.rim[c] || ly < h.top[c]);
        }
        boolean over(double x0, double z0, double x1, double z1) { return box.maxX > x0 + ox && box.minX < x1 + ox && box.maxZ > z0 + oz && box.minZ < z1 + oz; }
    }
    private static final List<Hull> HULLS = new ArrayList<>(), NEAR = new ArrayList<>();
    private static void hulls(float pt) { HULLS.clear(); for (ClientState.Seen q : ClientState.FLEET.values()) { if (q.sub() == null || !q.drawn()) continue; HullProfile h = Ships.profile(q.sub()); if (h.sizeX > 0) HULLS.add(new Hull(q, h, pt)); } }
    private static void near(double x0, double z0, double x1, double z1) { NEAR.clear(); for (Hull h : HULLS) if (h.over(x0, z0, x1, z1)) NEAR.add(h); }
    private static boolean held(double x, double y, double z) { for (int i = 0; i < NEAR.size(); i++) if (NEAR.get(i).holds(x, y, z)) return true; return false; }

    // ---------------------------------------------------------------- the swell

    private static final int N = WaveModel.COUNT;
    private static double[] ax = new double[0], az = new double[0]; private static final double[] AMP = new double[N]; private static int first, span; private static WaveState now; private static double time; private static float far; private static double cx, cz; private static float height;
    /** sin and cos of every wave along both axes: any point of the sea is then a few products away. */
    private static void waves(int reach) {
        first = -reach - 64; span = 2 * reach + 144; if (ax.length != span * N * 2) { ax = new double[span * N * 2]; az = new double[span * N * 2]; }
        for (int i = 0; i < N; i++) {
            AMP[i] = WaveModel.amplitude(i, now); double p = WaveModel.phase(i, ox + first, oz, time), q = WaveModel.KZ[i] * first;
            for (int k = 0; k < span; k++) { int j = (k * N + i) * 2; double a = p + WaveModel.KX[i] * k, b = q + WaveModel.KZ[i] * k; ax[j] = Math.sin(a); ax[j + 1] = Math.cos(a); az[j] = Math.sin(b); az[j + 1] = Math.cos(b); }
        }
    }
    // the corners of one chunk: height above the block layer, slope and foam
    private static final float[] H = new float[289], SX = new float[289], SZ = new float[289], F = new float[289]; private static final int[] C = new int[289]; private static final boolean[] IN = new boolean[289];
    private static void corner(int c, int x, int z) {
        double gx = (double) (x + ox) / SeaChunks.CELL - 0.5, gz = (double) (z + oz) / SeaChunks.CELL - 0.5; int ix = Mth.floor(gx), iz = Mth.floor(gz); float qx = (float) (gx - ix), qz = (float) (gz - iz);
        float a = SeaChunks.damp(ix, iz), b = SeaChunks.damp(ix + 1, iz), d = SeaChunks.damp(ix, iz + 1), e = SeaChunks.damp(ix + 1, iz + 1), k = (a + (b - a) * qx) * (1 - qz) + (d + (e - d) * qx) * qz;
        double dx = x - cx, dz = z - cz, r = Math.sqrt(dx * dx + dz * dz); if (r >= far) k = 0; else if (r > far - 32) k *= Mth.clamp((far - (float) r) / 32, 0, 1);
        H[c] = TOP; SX[c] = SZ[c] = F[c] = 0; if (k <= 0) return;
        double h = 0, sx = 0, sz = 0; int i = (x - first) * N * 2, j = (z - first) * N * 2;
        for (int n = 0; n < N; n++, i += 2, j += 2) { double s = ax[i] * az[j + 1] + ax[i + 1] * az[j], t = (ax[i + 1] * az[j + 1] - ax[i] * az[j]) * AMP[n]; h += s * AMP[n]; sx += t * WaveModel.KX[n]; sz += t * WaveModel.KZ[n]; }
        if (now.rogueActive) { double wx = x + ox, wz = z + oz, o = WaveModel.rogueOffset(wx, wz, time, now); if (Math.abs(o) > 0.01) { h += o; sx += WaveModel.rogueOffset(wx + .5, wz, time, now) - WaveModel.rogueOffset(wx - .5, wz, time, now); sz += WaveModel.rogueOffset(wx, wz + .5, time, now) - WaveModel.rogueOffset(wx, wz - .5, time, now); } }
        H[c] += (float) (h * k); SX[c] = (float) (sx * k); SZ[c] = (float) (sz * k);
        // white caps on the high waves of a storm, torn into patches
        float tall = height * k; if (tall > 1.2f) { float cap = ((float) (h * k) / tall - 0.42f) * 2.6f + (Math.abs(SX[c]) + Math.abs(SZ[c]) - 0.35f) * 0.5f; if (cap > 0) F[c] = Math.min(0.75f, cap * ragged(x + ox, z + oz) * Math.min(1, (tall - 1.2f) / 2)); }
    }
    private static float ragged(int x, int z) { float t = (float) (time % 3600), a = (x & 1023) * 0.83f, b = (z & 1023) * 0.71f; float n = 0.5f + 0.5f * Mth.sin(a + 1.7f * Mth.sin(b * 0.6f + t * 0.35f)) * Mth.sin(b - t * 0.5f + 1.3f * Mth.sin(a * 0.7f)); return n * 1.3f; }
    /** Froth along a moving hull and the two arms of its wake. */
    private static float wake(Hull h, float x, float z) {
        double dx = x - h.mx, dz = z - h.mz, along = dx * h.fx + dz * h.fz, side = Math.abs(dx * h.fz - dz * h.fx), k = Math.min(1, h.speed / 6), len = 10 + h.speed * 4, back = h.half * 0.6 - along; if (back < 0 || back > len + h.half || side > h.wide + len * .4 + 3) return 0;
        double w = side - (h.wide * 0.85 + back * 0.22), out = 1 - back / (len + h.half), arm = Math.exp(-w * w / 1.4), mid = along < -h.half && side < h.wide ? 0.5 * Math.max(0, 1 + (along + h.half) / (len * .6)) : 0;
        return (float) (k * out * Math.max(arm, mid) * (0.35 + 0.65 * ragged((int) x + ox, (int) z + oz)));
    }

    private record Piece(SeaChunks.Patch p, int x, int z, double far, int step) {}
    private static int step(int px, int pz, SeaChunks.Patch p) {
        int x = px * 16 - ox, z = pz * 16 - oz; double d = Math.max(Math.abs(x + 8 - cx), Math.abs(z + 8 - cz)); if (d < 48 || p == null || !p.whole) return 1;
        for (Hull h : HULLS) if (h.over(x, z, x + 16, z + 16)) return 1; return d < 96 ? 2 : 4;
    }
    private static final ArrayList<Piece> PIECES = new ArrayList<>();

    private static void water(Minecraft mc, ClientLevel l, Vec3 cam) {
        filled = false; float pt = mc.getTimer().getGameTimeDeltaPartialTick(false); ox = Mth.floor(cam.x) & ~15; oz = Mth.floor(cam.z) & ~15; cx = cam.x - ox; cz = cam.z - oz; hulls(pt); quads = 0;
        sea = !SeaChunks.hot && !SeaChunks.broken; boolean hold = false; if (!SeaChunks.hot) for (Hull h : HULLS) hold |= !Float.isNaN(h.h.flood);
        if (!sea && !hold) return; BufferBuilder b = begin(mc, "block/water_still", Blocks.WATER); if (pack) IrisBridge.begin(b, id, 0, 0, 0, 0);
        if (sea) {
            now = Ocean.client().state; time = Ocean.time(l, pt); height = (float) now.waveHeight; int reach = SeaChunks.reach(); far = reach; waves(reach); Frustum f = mc.levelRenderer.getFrustum(); PIECES.clear(); double tall = 4 + height * Math.max(1, Ocean.client().boost()) + (now.rogueActive ? now.rogueHeight : 0);
            for (SeaChunks.Patch p : SeaChunks.ALL.values()) {
                p.settle(); // a build that came on the screen a moment ago counts from this very frame on
                int x = p.cx * 16 - ox, z = p.cz * 16 - oz; if (!p.any()) continue; double dx = x + 8 - cx, dz = z + 8 - cz;
                // a shader pack also asks for water out of sight, for the shadows and light it casts into view
                if (!(pack && dx * dx + dz * dz < 72 * 72) && !f.isVisible(new AABB(p.cx * 16, 62 - tall, p.cz * 16, p.cx * 16 + 16, 63 + tall, p.cz * 16 + 16))) continue; PIECES.add(new Piece(p, x, z, dx * dx + dz * dz, step(p.cx, p.cz, p)));
            }
            PIECES.sort(Comparator.comparingDouble(p -> -p.far)); boolean below = mc.gameRenderer.getMainCamera().getFluidInCamera() == FogType.WATER && Double.isNaN(Ships.holdWater(l, cam)); for (Piece p : PIECES) piece(b, l, p, below);
        }
        if (hold) for (Hull h : HULLS) if (!Float.isNaN(h.h.flood) && h.pose.position().distanceSquared(cam.x, cam.y, cam.z) < 128 * 128) hold(b, l, h);
        if (pack) IrisBridge.end(b); VertexBuffer up = upload(mesh, b); if (up != null) { mesh = up; filled = true; }
    }

    private static void piece(BufferBuilder b, ClientLevel l, Piece q, boolean below) {
        SeaChunks.Patch p = q.p; int s = q.step, x0 = q.x, z0 = q.z; near(x0, z0, x0 + 16, z0 + 16); boolean ships = !NEAR.isEmpty();
        for (int x = 0; x <= 16; x += s) for (int z = 0; z <= 16; z += s) corner(x * 17 + z, x0 + x, z0 + z);
        // where the neighbour is coarser, follow its straight edges
        int w = step(p.cx - 1, p.cz, SeaChunks.at(p.cx - 1, p.cz)), e = step(p.cx + 1, p.cz, SeaChunks.at(p.cx + 1, p.cz)), n0 = step(p.cx, p.cz - 1, SeaChunks.at(p.cx, p.cz - 1)), s0 = step(p.cx, p.cz + 1, SeaChunks.at(p.cx, p.cz + 1));
        edge(w, s, 0, 1); edge(e, s, 16 * 17, 1); edge(n0, s, 0, 17); edge(s0, s, 16, 17); lapW = w == s && SeaChunks.at(p.cx - 1, p.cz) != null ? 0 : LAP; lapE = e == s && SeaChunks.at(p.cx + 1, p.cz) != null ? 0 : LAP; lapN = n0 == s && SeaChunks.at(p.cx, p.cz - 1) != null ? 0 : LAP; lapS = s0 == s && SeaChunks.at(p.cx, p.cz + 1) != null ? 0 : LAP;
        double ex = Math.max(0, Math.max(x0 - cx, cx - x0 - 16)), ez = Math.max(0, Math.max(z0 - cz, cz - z0 - 16)); boolean beyond = ex * ex + ez * ez >= far * far;
        int[] tint = SeaChunks.tint(l, p); boolean wake = false; for (Hull h : HULLS) wake |= h.speed > 1 && Math.hypot(x0 + 8 - h.mx, z0 + 8 - h.mz) < 30 + h.half * 2 + h.speed * 4;
        for (int x = 0; x <= 16; x += s) for (int z = 0; z <= 16; z += s) {
            int c = x * 17 + z; if (ships) IN[c] = held(x0 + x, H[c], z0 + z);
            float foam = F[c]; if (wake) for (int i = 0; i < HULLS.size(); i++) { Hull h = HULLS.get(i); if (h.speed > 1) foam = Math.max(foam, wake(h, x0 + x, z0 + z)); }
            // without a shader pack the game lights every flat top alike, so the slopes get a little light and shade here
            float shade = pack ? 1 : Mth.clamp(1 - (SX[c] * 0.55f + SZ[c] * 0.35f), 0.72f, 1.22f); C[c] = color(tint, x, z, shade, foam);
        }
        // the far side first, so that a crest is blended over what lies behind it
        boolean fx = x0 + 8 > cx, fz = z0 + 8 > cz;
        for (int i = 0; i < 16; i += s) for (int k = 0; k < 16; k += s) {
            int x = fx ? 16 - s - i : i, z = fz ? 16 - s - k : k; if (s == 1 && !p.has(x, z, beyond)) continue; int c = x * 17 + z, light = 15 << 20 | (p.light == null ? 0 : p.light[x << 4 | z] << 4);
            if (pack) IrisBridge.begin(b, id, 0, x0 + x, 0, z0 + z);
            if (ships) { int n = (IN[c] ? 1 : 0) + (IN[c + 1] ? 1 : 0) + (IN[c + 17] ? 1 : 0) + (IN[c + 18] ? 1 : 0); if (n == 4) continue; if (n > 0) { split(b, x0 + x, z0 + z, c, light, below); continue; } }
            // seen from below, the upper side is still there for the sun: a shader pack finds the light under water through it
            quads++; if (below) { put(b, x0, z0, c + 17 * s, u1, v0, light); put(b, x0, z0, c + 18 * s, u1, v1, light); put(b, x0, z0, c + s, u0, v1, light); put(b, x0, z0, c, u0, v0, light); }
            if (!below || pack) { put(b, x0, z0, c, u0, v0, light); put(b, x0, z0, c + s, u0, v1, light); put(b, x0, z0, c + 18 * s, u1, v1, light); put(b, x0, z0, c + 17 * s, u1, v0, light); }
        }
    }
    private static void edge(int other, int own, int start, int stride) {
        if (other <= own) return; for (int k = own; k < 16; k += own) { int m = k % other; if (m == 0) continue; int a = start + (k - m) * stride, b = a + other * stride, c = start + k * stride; float t = (float) m / other; H[c] = Mth.lerp(t, H[a], H[b]); SX[c] = Mth.lerp(t, SX[a], SX[b]); SZ[c] = Mth.lerp(t, SZ[a], SZ[b]); F[c] = Mth.lerp(t, F[a], F[b]); }
    }
    /** Only where faces of different size meet, or our sea and the game's: equal ones share their corners to the last bit, and a lap there is blended twice and seen from below as a fine line. */
    private static final float LAP = 0.008f; private static float lapW, lapE, lapN, lapS;
    private static void put(BufferBuilder b, int x0, int z0, int c, float u, float v, int light) {
        float nx = -SX[c], nz = -SZ[c], n = 1 / Mth.sqrt(nx * nx + nz * nz + 1); int x = c / 17, z = c % 17; // a hair over the edge of the chunk, or single points of the bottom shine through where large faces meet small ones
        b.addVertex(x0 + x + (x == 0 ? -lapW : x == 16 ? lapE : 0), H[c], z0 + z + (z == 0 ? -lapN : z == 16 ? lapS : 0), C[c], u, v, OverlayTexture.NO_OVERLAY, light, nx * n, n, nz * n);
    }
    private static int color(int[] t, int x, int z, float shade, float foam) {
        int i = Math.min(3, x >> 2), k = Math.min(3, z >> 2), c = i * 5 + k; int a = t[c], d = t[c + 6]; if (a != d || t[c + 1] != a || t[c + 5] != a) { float fx = x / 4f - i, fz = z / 4f - k; a = net.minecraft.util.FastColor.ARGB32.lerp(fx, net.minecraft.util.FastColor.ARGB32.lerp(fz, a | 0xff000000, t[c + 1] | 0xff000000), net.minecraft.util.FastColor.ARGB32.lerp(fz, t[c + 5] | 0xff000000, d | 0xff000000)); }
        // shader packs warm the colour of water a little: froth that is plain white would turn pink there
        return 0xff000000 | mix(a >> 16 & 255, shade, foam, pack ? 163 : 255) << 16 | mix(a >> 8 & 255, shade, foam, pack ? 226 : 255) << 8 | mix(a & 255, shade, foam, 255);
    }
    private static int mix(int v, float shade, float foam, int froth) { return Mth.clamp((int) (v * shade * (1 - foam) + froth * foam), 0, 255); }

    private static final int FINE = 4; private static final boolean[] SUB = new boolean[(FINE + 1) * (FINE + 1)];
    /** A block of surface at a hull's edge: cut into sixteen, leaving out what lies inside. What remains ends within the planks. */
    private static void split(BufferBuilder b, int x, int z, int c, int light, boolean below) {
        for (int i = 0; i <= FINE; i++) for (int k = 0; k <= FINE; k++) SUB[i * (FINE + 1) + k] = held(x + (float) i / FINE, blend(H, c, i, k), z + (float) k / FINE);
        for (int i = 0; i < FINE; i++) for (int k = 0; k < FINE; k++) { int s = i * (FINE + 1) + k; if (SUB[s] && SUB[s + 1] && SUB[s + FINE + 1] && SUB[s + FINE + 2]) continue; quads++; for (int n = 0; n < (below && pack ? 8 : 4); n++) { int m = below && n < 4 ? 3 - n : n & 3; part(b, x, z, c, i + (m >> 1), k + (m == 1 || m == 2 ? 1 : 0), light); } }
    }
    private static float blend(float[] v, int c, int i, int k) { float p = (float) i / FINE, q = (float) k / FINE; return Mth.lerp(p, Mth.lerp(q, v[c], v[c + 1]), Mth.lerp(q, v[c + 17], v[c + 18])); }
    private static void part(BufferBuilder b, int x, int z, int c, int i, int k, int light) {
        float nx = -blend(SX, c, i, k), nz = -blend(SZ, c, i, k), n = 1 / Mth.sqrt(nx * nx + nz * nz + 1), p = (float) i / FINE, q = (float) k / FINE; int near = C[c + (i * 2 >= FINE ? 17 : 0) + (k * 2 >= FINE ? 1 : 0)];
        b.addVertex(x + p, blend(H, c, i, k), z + q, near, Mth.lerp(p, u0, u1), Mth.lerp(q, v0, v1), OverlayTexture.NO_OVERLAY, light, nx * n, n, nz * n);
    }

    // ---------------------------------------------------------------- water in a hold

    /** It stays level while the ship leans, and can be seen from below by whoever stands in it. */
    private static void hold(BufferBuilder b, ClientLevel l, Hull q) {
        HullProfile h = q.h; if (h.hold <= 0) return; Pose3dc pose = q.pose; Vec3 up = Ships.dirToLocal(pose, new Vec3(0, 1, 0)); double mx = h.minX + h.sizeX / 2.0, mz = h.minZ + h.sizeZ / 2.0, kx = up.x / Math.max(0.3, up.y), kz = up.z / Math.max(0.3, up.y);
        int tint = 0xff000000 | BiomeColors.getAverageWaterColor(l, BlockPos.containing(pose.position().x(), pose.position().y(), pose.position().z()));
        for (int x = 0; x < h.sizeX; x++) for (int z = 0; z < h.sizeZ; z++) {
            int i = x * h.sizeZ + z; if (h.bottom[i] == Float.MAX_VALUE || h.rim[i] <= h.floor[i]) continue; double lx = h.minX + x, lz = h.minZ + z, mid = h.flood - kx * (lx + 0.5 - mx) - kz * (lz + 0.5 - mz); if (mid <= h.floor[i] + 0.02) continue;
            int light = LevelRenderer.getLightColor(l, BlockPos.containing(lx, Math.min(h.rim[i], mid) + 0.2, lz)); Vec3[] w = new Vec3[4];
            for (int k = 0; k < 4; k++) { double px = lx + (k >> 1), pz = lz + (k == 1 || k == 2 ? 1 : 0); w[k] = Ships.toWorld(pose, new Vec3(px, Math.max(h.floor[i] + 0.01, Math.min(h.rim[i], h.flood - kx * (px - mx) - kz * (pz - mz))), pz)); }
            if (pack) IrisBridge.begin(b, id, 0, Mth.floor(w[0].x) - ox, Mth.floor(w[0].y) - WaveModel.WATER_BLOCK_Y, Mth.floor(w[0].z) - oz);
            for (int j = 0; j < 8; j++) { int k = j < 4 ? j : 7 - j; b.addVertex((float) (w[k].x - ox), (float) (w[k].y - WaveModel.WATER_BLOCK_Y), (float) (w[k].z - oz), tint, k > 1 ? u1 : u0, k == 1 || k == 2 ? v1 : v0, OverlayTexture.NO_OVERLAY, light, 0, j < 4 ? 1 : -1, 0); }
        }
    }

    // ---------------------------------------------------------------- lava

    /** The open lava around ships: as still as the game's own, but not in their hulls. */
    private static void melt(Minecraft mc, ClientLevel l, Vec3 cam) {
        melted = false; float pt = mc.getTimer().getGameTimeDeltaPartialTick(false); ox = Mth.floor(cam.x) & ~15; oz = Mth.floor(cam.z) & ~15; hulls(pt); if (HULLS.isEmpty() && SeaChunks.ALL.values().stream().noneMatch(SeaChunks.Patch::any)) return;
        BufferBuilder b = begin(mc, "block/lava_still", Blocks.LAVA); float top = 31 - WaveModel.WATER_BLOCK_Y + TOP; Arrays.fill(H, top); Arrays.fill(SX, 0); Arrays.fill(SZ, 0); int day = (int) (255 * l.getShade(net.minecraft.core.Direction.UP, true)); Arrays.fill(C, 0xff000000 | day << 16 | day << 8 | day); int light = LightTexture.FULL_BRIGHT;
        for (SeaChunks.Patch p : SeaChunks.ALL.values()) {
            if (!p.any()) continue; int x0 = p.cx * 16 - ox, z0 = p.cz * 16 - oz; near(x0, z0, x0 + 16, z0 + 16); boolean ships = !NEAR.isEmpty(); if (ships) for (int c = 0; c < 289; c++) IN[c] = held(x0 + c / 17, top, z0 + c % 17);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                if (!p.has(x, z)) continue; int c = x * 17 + z; if (pack) IrisBridge.begin(b, id, 15, x0 + x, 31 - WaveModel.WATER_BLOCK_Y, z0 + z);
                if (ships) { int n = (IN[c] ? 1 : 0) + (IN[c + 1] ? 1 : 0) + (IN[c + 17] ? 1 : 0) + (IN[c + 18] ? 1 : 0); if (n == 4) continue; if (n > 0) { split(b, x0 + x, z0 + z, c, light, false); continue; } }
                put(b, x0, z0, c, u0, v0, light); put(b, x0, z0, c + 1, u0, v1, light); put(b, x0, z0, c + 18, u1, v1, light); put(b, x0, z0, c + 17, u1, v0, light);
            }
        }
        if (pack) IrisBridge.end(b); VertexBuffer up = upload(lava, b); if (up != null) { lava = up; melted = true; }
    }

    // ---------------------------------------------------------------- lids

    /** Where a hull lies in water that the game draws, a sheet on that surface keeps it out: it fills only the depth buffer, a hair towards the eye. */
    private static void lids(Minecraft mc, ClientLevel l, Vec3 cam, Matrix4f view, Matrix4f projection) {
        if (SeaChunks.hot || HULLS.isEmpty()) return; BufferBuilder b = null; BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Hull h : HULLS) {
            Vec3 m = h.box.getCenter(); if (m.distanceToSqr(cam) > 160 * 160) continue; boolean ours = sea && Math.abs(m.y - WaveModel.SEA_SURFACE) < 40;
            double top = ours ? WaveModel.WATER_BLOCK_Y : Ocean.client().surfaceNear(l, m.x, h.pose.position().y(), m.z); if (top == Ocean.NONE) continue; int by = ours ? WaveModel.WATER_BLOCK_Y : Mth.floor(top); NEAR.clear(); NEAR.add(h);
            float y = by - WaveModel.WATER_BLOCK_Y + TOP; double away = Math.sqrt(m.distanceToSqr(cam)); y += (cam.y > by + TOP ? 1 : -1) * (float) (0.01 + away * 0.0015);
            for (int x = Mth.floor(h.box.minX); x <= Mth.floor(h.box.maxX); x++) for (int z = Mth.floor(h.box.minZ); z <= Mth.floor(h.box.maxZ); z++) {
                if (ours && SeaChunks.drawn(x, z) || !l.getFluidState(at.set(x, by, z)).is(net.minecraft.tags.FluidTags.WATER)) continue; int lx = x - ox, lz = z - oz;
                for (int i = 0; i <= FINE; i++) for (int k = 0; k <= FINE; k++) SUB[i * (FINE + 1) + k] = held(lx + (float) i / FINE, y, lz + (float) k / FINE);
                for (int i = 0; i < FINE; i++) for (int k = 0; k < FINE; k++) {
                    int s = i * (FINE + 1) + k; if (!(SUB[s] && SUB[s + 1] && SUB[s + FINE + 1] && SUB[s + FINE + 2])) continue; if (b == null) b = new BufferBuilder(LIDS, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
                    float a = lx + (float) i / FINE, c = lz + (float) k / FINE, w = 1f / FINE; boolean down = cam.y < by + TOP; b.addVertex(a, y, c); b.addVertex(down ? a + w : a, y, down ? c : c + w); b.addVertex(a + w, y, c + w); b.addVertex(down ? a : a + w, y, down ? c + w : c);
                }
            }
        }
        if (b == null) return; VertexBuffer up = upload(lid, b); if (up != null) { lid = up; draw(RenderType.waterMask(), lid, view, projection, cam.x, cam.y, cam.z); }
    }
    private static VertexBuffer lid;
}
