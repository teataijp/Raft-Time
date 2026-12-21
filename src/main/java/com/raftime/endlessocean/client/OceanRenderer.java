package com.raftime.endlessocean.client;

import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.platform.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.*;
import org.lwjgl.opengl.*;

import java.lang.Math;

/** Draws the moving sea: one static mesh around the camera, displaced in the shader by the shared wave model. */
public final class OceanRenderer {
    private OceanRenderer() {}
    public static ShaderInstance shader;
    private static VertexBuffer mesh; private static RenderTarget copy;
    private static DynamicTexture shore, hull; private static final int SHORE = 96;
    private static int shoreX = Integer.MIN_VALUE, shoreZ; private static long shoreAt; private static HullProfile hullOf; private static float hullBase;
    private static volatile boolean enabled = true;

    /** Called from chunk building threads. */
    public static boolean replaces(int x, int y, int z, FluidState f) {
        return y == WaveModel.WATER_BLOCK_Y && enabled && Ocean.get(true).active && Math.abs(x) < 15_000_000 && Math.abs(z) < 15_000_000 && f.is(FluidTags.WATER);
    }

    public static void refreshEnabled() { boolean e = EOConfig.WAVES.get(); if (e != enabled) { enabled = e; if (Minecraft.getInstance().level != null) Minecraft.getInstance().levelRenderer.allChanged(); } }

    private static void buildMesh() {
        int n = 176; float reach = 620;
        float[] c = new float[2 * n + 1];
        for (int i = -n; i <= n; i++) { float u = Math.abs(i) / (float) n; c[i + n] = Math.signum(i) * Math.min(Math.abs(i) * 0.5f, 28) + Math.signum(i) * (float) Math.pow(Math.max(0, u - 56f / n) / (1 - 56f / n), 2.3) * (reach - 28); }
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        for (int i = 0; i < 2 * n; i++) for (int k = 0; k < 2 * n; k++) { b.addVertex(c[i], 0, c[k]); b.addVertex(c[i], 0, c[k + 1]); b.addVertex(c[i + 1], 0, c[k + 1]); b.addVertex(c[i + 1], 0, c[k]); }
        mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
        mesh.bind(); mesh.upload(b.buildOrThrow()); VertexBuffer.unbind();
    }

    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance(); ClientLevel l = mc.level; Ocean o = Ocean.get(true);
        if (l == null || shader == null || !enabled || !o.appliesTo(l)) return;
        Vec3 cam = e.getCamera().getPosition();
        if (cam.y > 700) return;
        if (mesh == null) buildMesh();
        RenderTarget main = mc.getMainRenderTarget();
        if (copy == null) copy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        if (copy.width != main.width || copy.height != main.height) copy.resize(main.width, main.height, Minecraft.ON_OSX);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId); GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        copy.copyDepthFrom(main);
        main.bindWrite(false);

        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        double t = Ocean.time(l, pt); WaveState s = o.state;
        // the mesh moves in whole blocks so vertices never swim over the waves
        double ox = Math.floor(cam.x), oz = Math.floor(cam.z);
        updateShore(l, o, ox, oz);
        for (int i = 0; i < WaveModel.COUNT; i++) set("Wave" + i, (float) WaveModel.KX[i], (float) WaveModel.KZ[i], (float) WaveModel.amplitude(i, s), (float) WaveModel.phase(i, ox, oz, t));
        if (s.rogueActive) {
            set("Rogue", (float) WaveModel.rogueDistance(ox, oz, t, s), (float) s.rogueDirX, (float) s.rogueDirZ, (float) (s.rogueHeight * 0.8));
            set("RogueSide", (float) (-(ox - s.rogueX) * s.rogueDirZ + (oz - s.rogueZ) * s.rogueDirX));
        } else set("Rogue", 0, 0, 0, 0);
        set("Origin", (float) (ox - cam.x), (float) (WaveModel.SEA_SURFACE - cam.y), (float) (oz - cam.z));
        set("OriginMod", (float) Mth.positiveModulo(ox, 1024), (float) Mth.positiveModulo(oz, 1024));
        set("ShoreMap", (float) (shoreX * Ocean.CELL - ox), (float) (shoreZ * Ocean.CELL - oz), 1f / (SHORE * Ocean.CELL));
        float day = Mth.clamp(Mth.cos(l.getTimeOfDay(pt) * Mth.TWO_PI) * 2 + 0.5f, 0.07f, 1f) * (1 - 0.55f * (float) s.storm);
        float a = l.getSunAngle(pt); set("SunDir", -Mth.sin(a), Math.max(0.05f, Mth.cos(a)), 0.0f, day);
        Vec3 sky = l.getSkyColor(cam, pt); float[] fog = RenderSystem.getShaderFogColor();
        set("Sky", (float) sky.x, (float) sky.y, (float) sky.z); set("Horizon", fog[0], fog[1], fog[2]);
        set("Storm", (float) s.storm); set("Seconds", (float) (t % 3600)); set("Options", EOConfig.REFLECTIONS.get() ? 1 : 0, 0);
        ship(pt, cam, ox, oz);
        shader.setSampler("SceneColor", copy.getColorTextureId()); shader.setSampler("SceneDepth", copy.getDepthTextureId()); shader.setSampler("Shore", shore);
        if (hull != null) shader.setSampler("Hull", hull);

        RenderSystem.enableDepthTest(); RenderSystem.depthMask(true); RenderSystem.disableBlend(); RenderSystem.disableCull();
        // fog is restored by the caller for whatever is drawn next
        mesh.bind(); mesh.drawWithShader(e.getModelViewMatrix(), e.getProjectionMatrix(), shader); VertexBuffer.unbind();
        RenderSystem.enableCull();
    }

    private static void ship(float pt, Vec3 cam, double ox, double oz) {
        ClientSubLevel sub = ClientState.clientShip();
        if (sub == null) { set("HullMap", 0, 0, 0, 0); set("WakeSpeed", 0); return; }
        HullProfile h = Ships.profile(sub);
        if (h.sizeX == 0) { set("HullMap", 0, 0, 0, 0); set("WakeSpeed", 0); return; }
        if (h != hullOf) {
            hullOf = h; hullBase = ClientState.core.getY();
            if (hull != null) hull.close();
            NativeImage img = new NativeImage(h.sizeX, h.sizeZ, true);
            for (int x = 0; x < h.sizeX; x++) for (int z = 0; z < h.sizeZ; z++) {
                int i = x * h.sizeZ + z, r = 0, g = 0, b = 0;
                if (h.bottom[i] != Float.MAX_VALUE) { r = code(h.bottom[i]) + 1; g = code(h.rim[i]); b = code(h.top[i]); }
                img.setPixelRGBA(x, z, 0xff000000 | b << 16 | g << 8 | r);
            }
            hull = new DynamicTexture(img); hull.setFilter(false, false);
        }
        Pose3dc p = sub.renderPose(pt); Vector3dc rp = p.rotationPoint();
        // plot coordinates are tens of millions of blocks out, so everything is shifted next to the hull before floats are used
        Matrix4d m = new Matrix4d().translate(p.position().x() - cam.x, p.position().y() - cam.y, p.position().z() - cam.z).rotate(new Quaterniond(p.orientation())).translate(-(rp.x() - h.minX), -(rp.y() - hullBase), -(rp.z() - h.minZ)).invert();
        Uniform u = null; if (shader.getUniform("ShipInv") instanceof Uniform q) u = q;
        if (u != null) u.set(new Matrix4f(m));
        set("HullMap", 0, 0, h.sizeX, h.sizeZ); set("HullY", 0);
        double yaw = ShipPhysics.heading(p, sub.getLevel().getBlockState(ClientState.core).hasProperty(com.raftime.endlessocean.block.RaftCoreBlock.FACING) ? sub.getLevel().getBlockState(ClientState.core).getValue(com.raftime.endlessocean.block.RaftCoreBlock.FACING) : net.minecraft.core.Direction.SOUTH);
        Vec3 mid = Ships.toWorld(p, new Vec3(h.minX + h.sizeX / 2.0, ClientState.core.getY(), h.minZ + h.sizeZ / 2.0));
        set("Wake", (float) (mid.x - ox), (float) (mid.z - oz), (float) Math.sin(yaw), (float) Math.cos(yaw)); set("WakeSpeed", Math.max(0, ClientState.speed));
    }
    private static int code(float y) { return Mth.clamp(Math.round(y - hullBase + 64), 0, 254); }

    private static void updateShore(ClientLevel l, Ocean o, double ox, double oz) {
        int cx = Mth.floor(ox / Ocean.CELL) - SHORE / 2, cz = Mth.floor(oz / Ocean.CELL) - SHORE / 2;
        if (shore == null) { shore = new DynamicTexture(SHORE, SHORE, true); }
        if (Math.abs(cx - shoreX) < 8 && Math.abs(cz - shoreZ) < 8 && l.getGameTime() - shoreAt < 40 && l.getGameTime() >= shoreAt) return;
        shoreX = cx; shoreZ = cz; shoreAt = l.getGameTime();
        NativeImage img = shore.getPixels();
        for (int x = 0; x < SHORE; x++) for (int z = 0; z < SHORE; z++) { int v = (int) (o.cell(l, cx + x, cz + z) * 255); img.setPixelRGBA(x, z, 0xff000000 | v << 16 | v << 8 | v); }
        shore.upload(); shore.setFilter(true, false);
    }

    private static void set(String n, float... v) {
        var u = shader.safeGetUniform(n);
        switch (v.length) { case 1 -> u.set(v[0]); case 2 -> u.set(v[0], v[1]); case 3 -> u.set(v[0], v[1], v[2]); default -> u.set(v[0], v[1], v[2], v[3]); }
    }
}
