package com.raftime.endlessocean.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.client.sound.*;
import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.ocean.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.sounds.*;
import net.minecraft.util.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import org.joml.Matrix4f;

import java.util.*;

/** Lightning and gusts as this client sees and hears them: bolt, flash, and thunder that arrives when it should. */
public final class StormSky {
    private StormSky() {}

    private static final class Flash {
        final Vec3 at; final float power; final boolean bolt, glow; final double tall; final long seed; final int second, third; int age; VertexBuffer mesh;
        Flash(Vec3 at, float power, boolean bolt, boolean glow, double tall, RandomSource r) { this.at = at; this.power = power; this.bolt = bolt; this.glow = glow; this.tall = tall; seed = r.nextLong(); second = 3 + r.nextInt(3); third = second + 4 + r.nextInt(4); }
        /** A first stroke, a return stroke a moment later that lingers, sometimes a last flutter. */
        float light(float partial) { float a = age + partial; return Math.max(pulse(a, 1.6f), Math.max(0.95f * pulse(a - second, 4f), (seed & 1) == 0 ? 0.45f * pulse(a - third, 4f) : 0)); }
        private static float pulse(float a, float length) { return a < 0 ? 0 : (float) Math.exp(-a / length); }
        void close() { if (mesh != null) { mesh.close(); mesh = null; } }
    }
    private static final int LIFE = 30;
    private static final List<Flash> FLASHES = new ArrayList<>();

    private static final class Boom { final Vec3 at; int wait; Boom(Vec3 at, int wait) { this.at = at; this.wait = wait; } }
    private static final List<Boom> BOOMS = new ArrayList<>();
    private static Vec3 struck; private static int since, farIn = 200;
    private static float gust, gustPower; private static int gustAge = 1000;

    private static boolean here(Minecraft mc) { return mc.level != null && mc.player != null && Ocean.get(true).appliesTo(mc.level); }

    // ------------------------------------------------------------ packets

    public static void strike(Net.Strike p) {
        Minecraft mc = Minecraft.getInstance(); if (!here(mc)) return;
        Vec3 at = new Vec3(p.x(), p.y(), p.z()); double d = at.distanceTo(ear(mc));
        add(new Flash(at, (float) Mth.clampedMap(d, 60, 420, 1, 0.25), true, d > 160, 110 + mc.level.random.nextInt(40), mc.level.random));
        struck = at; since = 0; thunder(mc, at);
    }

    public static void gust(Net.Gust p) {
        Minecraft mc = Minecraft.getInstance(); if (!here(mc)) return;
        gustPower = Mth.clamp(p.strength(), 0, 1); gustAge = 0;
        // it is heard coming from where the wind blows
        double n = Math.max(1e-4, Math.hypot(p.dirX(), p.dirZ())); float inland = (float) Mth.clampedMap(Listener.sea, 8, 80, 1, 0.45);
        Soundscape.play(mc, Reg.SOUND_GUST.get(), SoundSource.WEATHER, ear(mc).add(-p.dirX() / n * 25, 4, -p.dirZ() / n * 25), (0.4f + 0.6f * gustPower) * inland * (1 - 0.6f * Listener.enclosure), 0.94f + mc.level.random.nextFloat() * 0.12f);
    }
    /** How much the present gust adds to the wind, 0 to 1. */
    public static float gustLevel() { return gust; }

    /** The game's own lightning gets our thunder too, unless the server already announced this very strike. */
    public static void vanillaThunder(double x, double y, double z) {
        Minecraft mc = Minecraft.getInstance(); if (!here(mc)) return;
        Vec3 at = new Vec3(x, y, z); if (struck != null && since < 60 && struck.distanceToSqr(at) < 900) return;
        struck = at; since = 0; thunder(mc, at);
    }

    private static Vec3 ear(Minecraft mc) { return Listener.ear.distanceToSqr(mc.player.getEyePosition()) < 1024 ? Listener.ear : mc.player.getEyePosition(); }
    /** About a second per 110 blocks: enough to count, short enough to belong to the flash. */
    private static void thunder(Minecraft mc, Vec3 at) { if (BOOMS.size() < 16) BOOMS.add(new Boom(at, (int) Math.min(80, at.distanceTo(ear(mc)) / 110 * 20))); }

    // ------------------------------------------------------------ time

    public static void tick(Minecraft mc) {
        if (!here(mc) || mc.isPaused()) return;
        since++;
        for (Iterator<Flash> i = FLASHES.iterator(); i.hasNext(); ) { Flash f = i.next(); if (++f.age > LIFE) { f.close(); i.remove(); } }
        for (int i = BOOMS.size() - 1; i >= 0; i--) { Boom b = BOOMS.get(i); if (--b.wait <= 0) { BOOMS.remove(i); boom(mc, b.at); } }
        // rises for two seconds, passes in three
        gustAge++;
        float g = gustAge < 40 ? ease(gustAge / 40f) : 1 - ease((gustAge - 40) / 60f);
        gust += (g * gustPower - gust) * 0.2f; if (gust < 0.002f) gust = 0;
        // the vanilla sky flash lights the clouds, the land and the sea; the game itself ignores it when flashes are hidden
        if (light(0, true) > 0.45f) mc.level.setSkyFlashTime(2);
        far(mc);
    }
    private static float ease(float t) { t = Mth.clamp(t, 0, 1); return t * t * (3 - 2 * t); }

    private static void boom(Minecraft mc, Vec3 at) {
        double d = at.distanceTo(ear(mc)); RandomSource r = mc.level.random;
        SoundEvent s = (d < 80 ? Reg.SOUND_THUNDER_NEAR : d < 250 ? Reg.SOUND_THUNDER_MID : Reg.SOUND_THUNDER_FAR).get();
        float v = d < 80 ? 1 : d < 250 ? (float) Mth.map(d, 80, 250, 0.95, 0.65) : (float) Mth.clampedMap(d, 250, 900, 0.6, 0.2);
        Soundscape.play(mc, s, SoundSource.WEATHER, at, v, 0.92f + r.nextFloat() * 0.14f);
    }

    /** Weather beyond the horizon: seldom and faint while the storm gathers, all around once it is here. */
    private static void far(Minecraft mc) {
        float s = (float) Ocean.get(true).state.storm; RandomSource r = mc.level.random;
        if (s < 0.25f) { farIn = Math.max(farIn, 40 + r.nextInt(100)); return; }
        if (--farIn > 0) return;
        float k = (s - 0.25f) / 0.75f; farIn = (int) (Mth.lerp(k, 600, 130) * (0.45 + 1.1 * r.nextDouble()));
        double a = r.nextDouble() * Math.PI * 2, d = Mth.lerp(k, 800, 480) + r.nextInt(160); Vec3 e = ear(mc);
        Vec3 at = new Vec3(e.x + Math.cos(a) * d, WaveModel.SEA_SURFACE, e.z + Math.sin(a) * d);
        add(new Flash(at, 0.1f + 0.14f * k + 0.06f * r.nextFloat(), r.nextFloat() < 0.2f + 0.25f * k, true, 120 + r.nextInt(60), r));
        // some are too far to be heard at all while the storm is young
        if (r.nextFloat() < 0.55f + 0.45f * k) thunder(mc, at);
    }

    private static void add(Flash f) { if (FLASHES.size() >= 8) FLASHES.remove(0).close(); FLASHES.add(f); }
    public static void clear() { for (Flash f : FLASHES) f.close(); FLASHES.clear(); BOOMS.clear(); struck = null; gust = gustPower = 0; gustAge = 1000; farIn = 200; }

    // ------------------------------------------------------------ light

    private static float light(float partial, boolean near) { float m = 0; for (Flash f : FLASHES) if (!near || f.power > 0.45f) m = Math.max(m, f.light(partial) * f.power); return m; }
    private static boolean hidden(Minecraft mc) { return mc.options.hideLightningFlash().get(); }

    /** Lights up the haze and, through it, the horizon of the sea. */
    public static void fog(ViewportEvent.ComputeFogColor e) {
        Minecraft mc = Minecraft.getInstance(); if (FLASHES.isEmpty() || hidden(mc) || Listener.wet) return;
        float k = Math.min(0.7f, light((float) e.getPartialTick(), false) * 0.75f);
        e.setRed(Mth.lerp(k, e.getRed(), 0.80f)); e.setGreen(Mth.lerp(k, e.getGreen(), 0.86f)); e.setBlue(Mth.lerp(k, e.getBlue(), 1));
    }

    /** A strike close by dazzles for a moment. */
    public static void dazzle(RenderGuiEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance(); if (FLASHES.isEmpty() || !here(mc) || hidden(mc)) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false), m = 0; Vec3 eye = ear(mc);
        for (Flash f : FLASHES) if (f.power > 0.9f) m = Math.max(m, f.light(pt) * (float) Mth.clampedMap(f.at.distanceTo(eye), 10, 90, 0.32, 0));
        int a = (int) (m * (1 - 0.85f * Listener.enclosure) * 255); if (a < 4) return;
        e.getGuiGraphics().fill(0, 0, e.getGuiGraphics().guiWidth(), e.getGuiGraphics().guiHeight(), a << 24 | 0xE8F0FF);
    }

    // ------------------------------------------------------------ bolt

    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || FLASHES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance(); ShaderInstance shader = GameRenderer.getPositionColorShader(); if (shader == null || !here(mc)) return;
        Vec3 cam = e.getCamera().getPosition(); float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false); boolean calm = hidden(mc);
        double reach = mc.options.getEffectiveRenderDistance() * 16 * 4 * 0.7;
        RenderSystem.enableDepthTest(); RenderSystem.depthMask(false); RenderSystem.disableCull(); RenderSystem.enableBlend(); RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        for (Flash f : FLASHES) {
            Vec3 v = f.at.subtract(cam); double flat = Math.max(1, v.horizontalDistance());
            // without flicker the bolt just fades
            float glow = calm ? 0.6f * Math.max(0, 1 - (f.age + pt) / 14) : f.light(pt); if (glow < 0.01f) continue;
            if (f.mesh == null) f.mesh = build(f, v, flat);
            // what lies beyond the far plane is drawn nearer and smaller, which looks the same
            float k = (float) Math.min(1, reach / flat);
            Matrix4f m = new Matrix4f(e.getModelViewMatrix()).translate((float) v.x * k, (float) v.y * k, (float) v.z * k).scale(k);
            float c = Math.min(1, glow * (f.bolt ? 1 : 0.9f)); RenderSystem.setShaderColor(c, c, c, 1);
            f.mesh.bind(); f.mesh.drawWithShader(m, e.getProjectionMatrix(), shader);
        }
        VertexBuffer.unbind(); RenderSystem.setShaderColor(1, 1, 1, 1); RenderSystem.defaultBlendFunc(); RenderSystem.disableBlend(); RenderSystem.enableCull(); RenderSystem.depthMask(true);
    }

    /** Drawn flat, facing the viewer, relative to the point that was hit: u runs sideways, height upwards. */
    private static VertexBuffer build(Flash f, Vec3 view, double dist) {
        double n0 = view.horizontalDistance(); float sx = n0 < 0.01 ? 1 : (float) (-view.z / n0), sz = n0 < 0.01 ? 0 : (float) (view.x / n0); RandomSource r = RandomSource.create(f.seed);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        if (f.glow) { float w = (float) Math.min(260, 60 + dist * 0.22), a = Math.min(0.55f, 0.14f + f.power * 1.1f); halo(b, sx, sz, (float) f.tall * 0.8f, w, (float) f.tall * 0.55f, a); }
        if (f.bolt) {
            float w = (float) (0.22 + dist * 0.0022); int n = 26; float[] u = new float[n + 1], h = new float[n + 1];
            float lean = (r.nextFloat() - 0.5f) * (float) f.tall * 0.5f, walk = 0;
            for (int i = 0; i <= n; i++) {
                float t = i / (float) n;
                walk = walk * 0.86f + (r.nextFloat() - 0.5f) * (float) f.tall * 0.075f;
                // jagged on the way, exact at the point that is hit
                u[i] = lean * (1 - t) + walk * Math.min(1, (1 - t) * 5); h[i] = (float) f.tall * (1 - t);
            }
            for (int i = 0; i < n; i++) {
                stroke(b, sx, sz, u[i], h[i], u[i + 1], h[i + 1], w, 1);
                if (i > 2 && i < n - 4 && r.nextFloat() < 0.3f) branch(b, sx, sz, r, u[i], h[i], w * 0.6f, r.nextBoolean() ? 1 : -1, 4 + r.nextInt(6), (float) f.tall / n, 1);
            }
        }
        if (!f.glow && !f.bolt) halo(b, sx, sz, 0, 1, 1, 0.01f);
        VertexBuffer m = new VertexBuffer(VertexBuffer.Usage.STATIC); m.bind(); m.upload(b.buildOrThrow()); VertexBuffer.unbind(); return m;
    }

    private static void branch(BufferBuilder b, float sx, float sz, RandomSource r, float u, float h, float w, int side, int steps, float step, int deeper) {
        for (int i = 0; i < steps && h > step; i++) {
            float u2 = u + side * step * (0.35f + r.nextFloat() * 1.1f), h2 = h - step * (0.3f + r.nextFloat() * 0.8f), left = 1 - i / (float) steps;
            stroke(b, sx, sz, u, h, u2, h2, w * left, 0.75f * left);
            if (deeper > 0 && i > 0 && r.nextFloat() < 0.25f) branch(b, sx, sz, r, u2, h2, w * 0.5f, -side, 2 + r.nextInt(3), step * 0.8f, deeper - 1);
            u = u2; h = h2;
        }
    }

    /** A white core inside a blue glow that fades to nothing at its edges. */
    private static void stroke(BufferBuilder b, float sx, float sz, float u, float h, float u2, float h2, float w, float a) {
        ribbon(b, sx, sz, u, h, u2, h2, w * 6, 0.35f, 0.45f, 1, 0.35f * a); ribbon(b, sx, sz, u, h, u2, h2, w, 0.9f, 0.94f, 1, a);
    }
    private static void ribbon(BufferBuilder b, float sx, float sz, float u, float h, float u2, float h2, float w, float red, float green, float blue, float a) {
        float du = u2 - u, dh = h2 - h, n = Math.max(1e-4f, Mth.sqrt(du * du + dh * dh)), pu = -dh / n * w, ph = du / n * w;
        for (int s = -1; s <= 1; s += 2) {
            point(b, sx, sz, u, h, red, green, blue, a); point(b, sx, sz, u2, h2, red, green, blue, a);
            point(b, sx, sz, u2 + pu * s, h2 + ph * s, red, green, blue, 0); point(b, sx, sz, u + pu * s, h + ph * s, red, green, blue, 0);
        }
    }
    /** Cloud lit from within: bright in the middle, gone at the rim. */
    private static void halo(BufferBuilder b, float sx, float sz, float h, float w, float t, float a) {
        int n = 20; float[] ring = {0, 0.35f, 0.7f, 1}, fade = {1, 0.62f, 0.18f, 0};
        for (int k = 0; k < 3; k++) for (int i = 0; i < n; i++) {
            float p = i * Mth.TWO_PI / n, q = (i + 1) * Mth.TWO_PI / n;
            point(b, sx, sz, Mth.cos(p) * w * ring[k], h + Mth.sin(p) * t * ring[k], 0.62f, 0.70f, 1, a * fade[k]); point(b, sx, sz, Mth.cos(q) * w * ring[k], h + Mth.sin(q) * t * ring[k], 0.62f, 0.70f, 1, a * fade[k]);
            point(b, sx, sz, Mth.cos(q) * w * ring[k + 1], h + Mth.sin(q) * t * ring[k + 1], 0.62f, 0.70f, 1, a * fade[k + 1]); point(b, sx, sz, Mth.cos(p) * w * ring[k + 1], h + Mth.sin(p) * t * ring[k + 1], 0.62f, 0.70f, 1, a * fade[k + 1]);
        }
    }
    private static void point(BufferBuilder b, float sx, float sz, float u, float h, float red, float green, float blue, float a) { b.addVertex(sx * u, h, sz * u).setColor(red, green, blue, a); }
}
