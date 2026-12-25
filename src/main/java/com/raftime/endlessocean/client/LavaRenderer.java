package com.raftime.endlessocean.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.ocean.Ocean;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The top layer of the Nether's lava sea, drawn here instead of with the chunks so that it can stay out of hulls. It looks like the
 * game's own: the same picture at the same height. A few chunks are read again each tick, so a changed shore is right within seconds.
 */
public final class LavaRenderer {
    private LavaRenderer() {}
    public static ShaderInstance shader;
    /** Height of the block layer that is taken over; it is the one below Ocean.seaLevel of hot dimensions. */
    private static final int LAYER = 31, PER_TICK = 24;
    private static volatile boolean on; private static ClientLevel of;
    /** Per chunk the lava columns, one bit row per x. */
    private static final Long2ObjectOpenHashMap<short[]> CHUNKS = new Long2ObjectOpenHashMap<>();
    private static VertexBuffer mesh; private static boolean dirty; private static int next, baseX, baseZ, reach;

    /** Called from chunk building threads. */
    public static boolean replaces(int y, FluidState f) { return on && y == LAYER && f.is(FluidTags.LAVA); }

    public static void tick(Minecraft mc) {
        ClientLevel l = mc.level; boolean want = l != null && mc.player != null && Ocean.hot(l) && l.getMinBuildHeight() <= LAYER && l.getMaxBuildHeight() > LAYER && EOConfig.WAVES.get() && shader != null;
        if (l != of) { of = l; CHUNKS.clear(); dirty = true; }
        if (want != on) { on = want; if (l != null) mc.levelRenderer.allChanged(); }
        if (!on) return;
        // rings around the camera, the nearest chunks first, over and over
        ChunkPos c = new ChunkPos(BlockPos.containing(mc.gameRenderer.getMainCamera().getPosition())); int r = Math.min(24, mc.options.getEffectiveRenderDistance()), w = 2 * r + 1;
        if (r != reach) { reach = r; next = 0; dirty = true; }
        for (int n = 0; n < PER_TICK; n++) { int[] o = ring(next = (next + 1) % (w * w)); read(l, c.x + o[0], c.z + o[1]); }
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) read(l, c.x + x, c.z + z);
        if (Math.abs(c.getMinBlockX() - baseX) > 32 || Math.abs(c.getMinBlockZ() - baseZ) > 32) { dirty = true; CHUNKS.keySet().removeIf((long k) -> Math.abs(ChunkPos.getX(k) - c.x) > r + 3 || Math.abs(ChunkPos.getZ(k) - c.z) > r + 3); baseX = c.getMinBlockX(); baseZ = c.getMinBlockZ(); }
    }
    /** The n-th place of a square spiral. */
    private static int[] ring(int n) {
        if (n == 0) return new int[]{0, 0}; int k = (int) Math.ceil((Math.sqrt(n + 1) - 1) / 2), side = 2 * k, i = n - (2 * k - 1) * (2 * k - 1), q = i / side, s = i % side - k;
        return switch (q) { case 0 -> new int[]{s, -k}; case 1 -> new int[]{k, s}; case 2 -> new int[]{-s, k}; default -> new int[]{-k, -s}; };
    }
    private static void read(ClientLevel l, int cx, int cz) {
        LevelChunk c = l.getChunkSource().getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false); if (c == null) return;
        var s = c.getSection(c.getSectionIndex(LAYER)); short[] now = new short[16]; if (!s.hasOnlyAir()) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) if (s.getFluidState(x, LAYER & 15, z).is(FluidTags.LAVA)) now[x] |= (short) (1 << z);
        long k = ChunkPos.asLong(cx, cz); if (!java.util.Arrays.equals(now, CHUNKS.get(k))) { CHUNKS.put(k, now); dirty = true; }
    }

    private static void build() {
        dirty = false; if (mesh != null) { mesh.close(); mesh = null; }
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION); int n = 0;
        for (var e : CHUNKS.long2ObjectEntrySet()) {
            int x0 = ChunkPos.getX(e.getLongKey()) * 16 - baseX, z0 = ChunkPos.getZ(e.getLongKey()) * 16 - baseZ; short[] m = e.getValue();
            for (int x = 0; x < 16; ) {
                int row = m[x] & 0xffff, to = x + 1; while (to < 16 && m[to] == m[x]) to++;
                for (int z = 0; z < 16; ) { if ((row >> z & 1) == 0) { z++; continue; } int f = z; while (z < 16 && (row >> z & 1) != 0) z++; n++; b.addVertex(x0 + x, 0, z0 + f); b.addVertex(x0 + x, 0, z0 + z); b.addVertex(x0 + to, 0, z0 + z); b.addVertex(x0 + to, 0, z0 + f); }
                x = to;
            }
        }
        MeshData d = b.build(); if (d == null) return;
        mesh = new VertexBuffer(VertexBuffer.Usage.DYNAMIC); mesh.bind(); mesh.upload(d); VertexBuffer.unbind();
    }

    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS || !on || shader == null) return;
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null || mc.level != of) return;
        if (dirty) build(); if (mesh == null) return; Vec3 cam = e.getCamera().getPosition();
        OceanRenderer.hulls(shader, e.getPartialTick().getGameTimeDeltaPartialTick(false), cam);
        var t = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.withDefaultNamespace("block/lava_still")); shader.setSampler("Atlas", mc.getTextureManager().getTexture(InventoryMenu.BLOCK_ATLAS));
        shader.safeGetUniform("Sprite").set(t.getU0(), t.getV0(), t.getU1(), t.getV1()); shader.safeGetUniform("Origin").set((float) (baseX - cam.x), (float) (LAYER + 8 / 9.0 - cam.y), (float) (baseZ - cam.z));
        RenderSystem.enableDepthTest(); RenderSystem.depthMask(true); RenderSystem.disableBlend(); RenderSystem.disableCull();
        mesh.bind(); mesh.drawWithShader(e.getModelViewMatrix(), e.getProjectionMatrix(), shader); VertexBuffer.unbind(); RenderSystem.enableCull();
    }
}
