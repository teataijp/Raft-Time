package com.raftime.endlessocean.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.raftime.endlessocean.ship.Ships;
import com.raftime.endlessocean.skill.*;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.*;

/** Draws the skills of Echoes: cubes of light that belong to the ground they were made on, so that on a ship they sail along. */
public final class SkillRenderer {
    private SkillRenderer() {}
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    // shader packs add what glows to the picture behind it: solid colours turn white and dark things vanish. There solid and dark parts are drawn like any
    // creature that light falls on, and only the thin coloured ones glow
    private static final RenderType GLOW = RenderType.entityTranslucentEmissive(WHITE), PLAIN = RenderType.entityTranslucent(WHITE);
    /** Boxes in one picture; beyond that further looks are drawn with fewer. */
    private static final int MOST = 3000; private static final double FAR = 72;
    private static final class Play { SkillNet.Cast c; Kit kit; double begun, end; final Shapes.Scene s = new Shapes.Scene(); Vec3[] links; }
    private static final class Sign { SkillNet.Puff p; double begun; }
    private static final class Shot { SkillNet.Fly f; Kit kit; double begun; Vec3 at; String fig; }
    private static final List<Play> PLAYS = new ArrayList<>(); private static final List<Sign> SIGNS = new ArrayList<>(); private static final Map<Integer, Shot> SHOTS = new LinkedHashMap<>();
    /** How many boxes the last picture had, for the test. */
    public static int drawn, plays;

    public static void clear() { PLAYS.clear(); SIGNS.clear(); SHOTS.clear(); }
    private static double now(float pt) { return Minecraft.getInstance().level.getGameTime() % 100000 + pt; }
    public static void receive(CustomPacketPayload p) {
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return; double t = now(0);
        if (p instanceof SkillNet.Cast c) {
            Kit k = Kit.of(c.kit()); if (k == null || PLAYS.size() >= 40) return; Play q = new Play(); q.c = c; q.kit = k; q.begun = t; float len = 0; for (Step l : k.skills.get(0).look()) len = Math.max(len, l.num("at", 0) + l.num("t", 0.6f)); q.end = len * 20; q.s.colours = k.colours; q.s.seed = c.body() * 7L + (long) t; q.s.end = in(c, c.end()); q.s.strikes = c.strikes().stream().map(v -> in(c, v)).toArray(double[][]::new);
            q.links = new Vec3[c.ids().length]; for (int i = 0; i < q.links.length; i++) { Entity e = mc.level.getEntity(c.ids()[i]); q.links[i] = e == null ? null : e.position(); } boolean me = false; for (int i : c.ids()) me |= mc.player != null && i == mc.player.getId(); q.s.friend = me; PLAYS.add(q);
        } else if (p instanceof SkillNet.Puff x) {
            if (x.kind() == SkillNet.END) { SHOTS.remove(x.on()); if (x.size() <= 0) return; }
            if (x.kind() == SkillNet.ORBIT) SIGNS.removeIf(s -> s.p.kind() == SkillNet.ORBIT && s.p.on() == x.on()); if (SIGNS.size() >= 160) SIGNS.remove(0); Sign s = new Sign(); s.p = x; s.begun = t; SIGNS.add(s);
        } else if (p instanceof SkillNet.Fly f) { Kit k = Kit.of(f.kit()); if (k == null || SHOTS.size() >= 120) return; Shot s = new Shot(); s.f = f; s.kit = k; s.begun = t; s.at = f.at(); s.fig = k.basic.word("fig"); if (s.fig.isEmpty()) s.fig = "tracer"; SHOTS.put(f.id(), s); }
    }
    /** A place on the ground of a skill, seen from the Echo as it stood: left, up, ahead. */
    private static double[] in(SkillNet.Cast c, Vec3 v) { Vec3 d = v.subtract(c.from().at()), f = c.dir(); return new double[]{d.x * f.z - d.z * f.x, d.y, d.x * f.x + d.z * f.z}; }

    private static Pose3dc pose(net.minecraft.world.level.Level l, UUID ship, float pt) { SubLevel s = ship == null ? null : Ships.byId(l, ship); return s instanceof ClientSubLevel c ? c.renderPose(pt) : null; }
    private static Vec3 of(Entity e, float pt) { return e.getPosition(pt); }

    // ---------------------------------------------------------------- every picture

    private static final Quads OUT = new Quads();
    public static void render(RenderLevelStageEvent e) {
        // after the water, or the sea behind a deck would be painted over what is on it
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || PLAYS.isEmpty() && SIGNS.isEmpty() && SHOTS.isEmpty() || IrisBridge.shadow()) return; Minecraft mc = Minecraft.getInstance(); if (mc.level == null) { clear(); return; }
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false); double t = now(pt); Vec3 cam = e.getCamera().getPosition(); MultiBufferSource.BufferSource b = mc.renderBuffers().bufferSource(); plays = PLAYS.size(); drawn = 0;
        PLAYS.removeIf(q -> over(t - q.begun, q.end)); SIGNS.removeIf(s -> over(t - s.begun, s.p.ticks())); SHOTS.values().removeIf(s -> over(t - s.begun, 90));
        if (IrisBridge.pack()) { pass(mc, b, PLAIN, 1, t, pt, cam); pass(mc, b, GLOW, 2, t, pt, cam); } else pass(mc, b, GLOW, 0, t, pt, cam);
    }
    private static boolean over(double age, double end) { return age > end || age < -2; }
    /** part: 0 everything, 1 only what is solid or dark, 2 only the rest. */
    private static void pass(Minecraft mc, MultiBufferSource.BufferSource b, RenderType type, int part, double t, float pt, Vec3 cam) {
        OUT.v = b.getBuffer(type); OUT.n = 0; OUT.part = part; for (Play q : PLAYS) play(mc, q, (t - q.begun) / 20, pt, cam); for (Sign s : SIGNS) if (OUT.n < MOST) sign(mc, s.p, Math.max(0, t - s.begun), pt, cam); for (Shot s : SHOTS.values()) shot(mc, s, Math.max(0, t - s.begun), pt, cam);
        drawn += OUT.n; OUT.v = null; b.endBatch(type);
    }
    private static void play(Minecraft mc, Play q, double t, float pt, Vec3 cam) {
        SkillNet.Cast c = q.c; Pose3dc p = pose(mc.level, c.from().ship(), pt); if (c.from().ship() != null && p == null) return; Vec3 o = p == null ? c.from().at() : Ships.toWorld(p, c.from().at()); if (o.distanceToSqr(cam) > FAR * FAR) return;
        Vec3 z = c.dir(), x = new Vec3(z.z, 0, -z.x), y = new Vec3(0, 1, 0); if (p != null) { x = Ships.dirToWorld(p, x); y = Ships.dirToWorld(p, y); z = Ships.dirToWorld(p, z); } OUT.frame(o.subtract(cam), x, y, z); Shapes.Scene s = q.s;
        Entity me = mc.level.getEntity(c.body()), foe = mc.level.getEntity(c.foe()); s.rider = me == null ? s.rider : local(of(me, pt).subtract(o), x, y, z); s.foe = foe == null || !foe.isAlive() ? s.foe : local(of(foe, pt).subtract(o), x, y, z);
        List<double[]> l = new ArrayList<>(); for (int i = 0; i < q.links.length; i++) { Entity e = mc.level.getEntity(c.ids()[i]); if (e != null) q.links[i] = of(e, pt); if (q.links[i] != null) l.add(local(q.links[i].subtract(o), x, y, z)); } s.links = l.toArray(double[][]::new);
        double left = 1 - OUT.n / (double) MOST; if (left <= 0) return; Shapes h = new Shapes(OUT, s, left > 0.6 ? 1 : 0.45); // some look different on a ship, because they do something else there
        for (Step k : q.kit.skills.get(0).look()) if (!k.has("ground") || k.is("ground", "ship") == (p != null)) h.draw(k, t);
    }
    private static double[] local(Vec3 d, Vec3 x, Vec3 y, Vec3 z) { return new double[]{d.dot(x), d.dot(y), d.dot(z)}; }
    private static final Vec3 X = new Vec3(1, 0, 0), Y = new Vec3(0, 1, 0), Z = new Vec3(0, 0, 1);

    private static void shot(Minecraft mc, Shot s, double age, float pt, Vec3 cam) {
        Vec3 at, v = s.f.v(); if (s.f.back() && mc.level.getEntity(s.f.body()) instanceof Entity b) { Vec3 to = of(b, pt).add(0, b.getEyeHeight() - 0.4, 0).subtract(s.at); double far = to.length(), go = Math.min(far, v.length() * age); at = far < 0.1 ? s.at : s.at.add(to.scale(go / far)); v = to; } else at = s.at.add(v.scale(age)).add(0, -s.f.g() * age * (age - 1) / 2, 0); v = v.add(0, s.f.back() ? 0 : -s.f.g() * age, 0);
        if (at.distanceToSqr(cam) > FAR * FAR) return; OUT.frame(at.subtract(cam), X, Y, Z); Shapes.Scene c = new Shapes.Scene(); c.colours = s.kit.colours; boolean spins = Set.of("yarn", "planet", "lifebelt", "cork", "flask", "bag", "mine").contains(s.fig); double pitch = Math.atan2(v.y, v.horizontalDistance());
        new Shapes(OUT, c, 1).figure(s.fig, 0, 0, 0, Math.atan2(v.x, v.z), spins ? age * 0.5 : pitch, 0.8, 1); if (spins) return; Vec3 d = v.normalize().scale(-0.5); for (int i = 1; i < 4; i++) OUT.box(d.x * i, d.y * i, d.z * i, 0.1, 0.1, 0.1, 0, s.kit.colours[1], 0.5 - i * 0.12);
    }

    /** Small signs, on whoever they belong to. */
    private static void sign(Minecraft mc, SkillNet.Puff p, double age, float pt, Vec3 cam) {
        Entity on = p.kind() == SkillNet.END ? null : mc.level.getEntity(p.on()); Vec3 at; if (on != null) at = of(on, pt); else { Pose3dc q = pose(mc.level, p.at().ship(), pt); if (p.at().ship() != null && q == null) return; at = q == null ? p.at().at() : Ships.toWorld(q, p.at().at()); } if (at.distanceToSqr(cam) > FAR * FAR) return;
        double k = age / p.ticks(), a = Math.min(1, (1 - k) * 2.5), s = p.size(), tall = on == null ? 0 : on.getBbHeight(), wide = on == null ? 0.4 : on.getBbWidth() / 2; int c = p.colour() & 0xffffff; Random r = new Random(p.on() * 31L + p.kind() + (long) at.x); OUT.frame(at.subtract(cam), X, Y, Z);
        switch (p.kind()) {
            case SkillNet.HIT, SkillNet.END, SkillNet.BURST -> { int n = p.kind() == SkillNet.BURST ? 18 : 8; double y = on == null ? 0 : tall * 0.55; for (int i = 0; i < n; i++) { double an = r.nextDouble() * 6.283, up = r.nextDouble() * 1.4 - 0.5, d = (0.25 + r.nextDouble() * 0.8) * s * (1 - (1 - k) * (1 - k)); dot(Math.cos(an) * d, y + up * d - k * k * 0.3, Math.sin(an) * d, 0.15 * s * (1 - k * 0.7), c, a); } }
            case SkillNet.BLOCK -> { for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) { double f = on == null ? 0 : Math.toRadians(-on.getVisualRotationYInDegrees()), dx = Math.sin(f), dz = Math.cos(f); OUT.box(dx * (wide + 0.45) + dz * i * 0.36, tall * 0.55 + j * 0.42, dz * (wide + 0.45) - dx * i * 0.36, 0.32, 0.38, 0.06, f, (i + j) % 2 == 0 ? c : 0xffffff, a * 0.7); } }
            case SkillNet.HEAL, SkillNet.RISE -> { for (int i = 0; i < 4; i++) { double an = i * 1.57 + r.nextDouble(), y = tall * 0.3 + (k + i * 0.12) * 1.3, x = Math.cos(an) * (wide + 0.2), z = Math.sin(an) * (wide + 0.2), q = 0.09 * s; if (p.kind() == SkillNet.HEAL) { OUT.box(x, y, z, q * 3, q, q, 0, c, a); OUT.box(x, y, z, q, q * 3, q, 0, c, a); } else OUT.box(x, y, z, q, q * 3, q, 0, c, a); } }
            case SkillNet.MARK -> { double y = tall + 0.55 + Math.sin(age * 0.2) * 0.05, q = 0.16 * s; for (int i = 0; i < 3; i++) for (int j = -i; j <= i; j++) OUT.box(j * q, y + i * q, 0, q, q, q, 0, i == 2 ? 0xffffff : c, a); }
            case SkillNet.GIFT -> { for (int i = 0; i < 6; i++) { double an = i * 1.047 + age * 0.06; OUT.box(Math.cos(an) * (wide + 0.25), 0.05, Math.sin(an) * (wide + 0.25), 0.12, 0.04, 0.12, 0, c, a * 0.6 * Math.min(1, k * 4)); } }
            case SkillNet.RING -> { int n = 26; for (int i = 0; i < n; i++) { double an = i * 6.283 / n, d = s * (0.2 + 0.8 * k); OUT.box(Math.sin(an) * d, 0.3, Math.cos(an) * d, 6.283 * d / n, 0.2, 0.12, an, c, a * 0.7); } }
            case SkillNet.GHOST -> { double q = 0.4 + k * 0.7; for (int i = -1; i <= 1; i += 2) { OUT.box(i * q, tall * 0.5, 0, wide * 1.4, tall * 0.8, wide * 0.8, 0, c, a * 0.35); } }
            case SkillNet.LAMP -> { double q = 0.2 + 0.03 * Math.sin(age * 0.15), f = Math.min(1, (1 - k) * 10); OUT.box(0, 0.2, 0, q, q * 1.4, q, 0, 0xffffff, f); OUT.box(0, 0.2, 0, q * 2.2, q * 2.6, q * 2.2, 0, c, f * 0.3); OUT.box(0, 0.2, 0, q * 4, q * 4.4, q * 4, 0, c, f * 0.1); }
            case SkillNet.MINE -> { OUT.box(0, 0.16, 0, 0.34, 0.3, 0.34, 0, 0x2b2438, 1); boolean on2 = (int) age / 8 % 2 == 0; OUT.box(0, 0.36, 0, 0.12, 0.12, 0.12, 0, on2 ? c : 0xffffff, 1); }
            case SkillNet.LINE -> { Entity to = mc.level.getEntity(p.to()); if (on == null || to == null) return; Vec3 d = of(to, pt).add(0, to.getBbHeight() * 0.6, 0).subtract(at); OUT.bar(0, tall * 0.6, 0, d.x, d.y, d.z, 0.09 * (1 - k * 0.6), c, a); OUT.bar(0, tall * 0.6, 0, d.x, d.y, d.z, 0.22, c, a * 0.2); }
            case SkillNet.SLASH -> { Entity to = mc.level.getEntity(p.to()); double yaw = to != null ? Math.atan2(to.getX() - at.x, to.getZ() - at.z) : 0; int n = 12; double tilt = (p.on() + (int) (at.x * 7)) % 2 == 0 ? 1 : -1; for (int i = 0; i < n * Math.min(1, k * 2.5); i++) { double q = i / (double) n, an = yaw + (q - 0.5) * 1.9 * tilt, w = 0.07 + 0.2 * Math.sin(q * 3.14); OUT.box(Math.sin(an) * s * 0.85, tall * 0.6 + (q - 0.5) * 0.7, Math.cos(an) * s * 0.85, s * 0.16, 0.05, w, an, c, a * 0.85); } }
            case SkillNet.FAN -> { Vec3 d = p.at().at(); double yaw = Math.atan2(d.x, d.z); for (int j = 0; j < 3; j++) { double far = s * (k * 1.2 - j * 0.16); if (far < 0.4 || far > s) continue; for (int i = -4; i <= 4; i++) { double an = yaw + i * 0.11; OUT.box(Math.sin(an) * far, 1.2, Math.cos(an) * far, 0.12 * far + 0.05, 0.12 + far * 0.08, 0.08, an, j == 1 ? 0xffffff : c, a * 0.7); } } }
            case SkillNet.ORBIT -> { Kit q = Kit.of(p.colour()); if (q == null || on == null) return; Step o = null; for (Kit.Skill z : q.skills) for (Step x : z.steps()) if (x.block.equals("orbit")) o = x; if (o == null) return; Shapes.Scene sc = new Shapes.Scene(); sc.colours = q.colours; Shapes h = new Shapes(OUT, sc, 1); double t = now(pt) * 0.05, rad = Math.min(1.35, s), f = Math.min(1, Math.min(age / 4 + 0.6, (1 - k) * 8)); for (int i = 0; i < p.to(); i++) { boolean rounds = o.is("what", "hurt") || !(on instanceof net.minecraft.world.entity.LivingEntity); double an = rounds ? i * 6.283 / p.to() + t * 1.6 : Math.toRadians(((net.minecraft.world.entity.LivingEntity) on).yBodyRot) + (i % 3 == 0 ? 0 : i % 3 == 1 ? 3.1416 : -1.5708) + Math.sin(t * 0.9 + i) * 0.3; /* guards keep to both sides and behind */ h.figure(o.word("fig"), Math.cos(an) * rad, 1.1 + Math.sin(t * 2 + i) * 0.12, Math.sin(an) * rad, -an, 0, o.is("fig", "planet") ? 0.25 + i % 3 * 0.06 : 0.55, f * 0.95); } }
            default -> {} }
    }
    private static void dot(double x, double y, double z, double q, int c, double a) { OUT.box(x, y, z, q, q, q, 0, c, a); OUT.box(x, y, z, q * 1.9, q * 1.9, q * 1.9, 0, c, a * 0.22); }

    /** Turns boxes into the faces that look at the camera. */
    private static final class Quads implements Shapes.Sink {
        VertexConsumer v; int n, part; private double ox, oy, oz; private Vec3 x, y, z; private final double[][] p = new double[8][3];
        void frame(Vec3 o, Vec3 x, Vec3 y, Vec3 z) { ox = o.x; oy = o.y; oz = o.z; this.x = x; this.y = y; this.z = z; }
        private void put(int i, double a, double b, double c) { double[] q = p[i]; q[0] = ox + x.x * a + y.x * b + z.x * c; q[1] = oy + x.y * a + y.y * b + z.y * c; q[2] = oz + x.z * a + y.z * b + z.z * c; }
        @Override public void box(double cx, double cy, double cz, double sx, double sy, double sz, double yaw, int rgb, double a) {
            if (a < 0.02) return; double s = Math.sin(yaw), c = Math.cos(yaw); for (int i = 0; i < 8; i++) { double dx = ((i & 1) == 0 ? -.5 : .5) * sx, dy = ((i & 2) == 0 ? -.5 : .5) * sy, dz = ((i & 4) == 0 ? -.5 : .5) * sz; put(i, cx + dx * c + dz * s, cy + dy, cz - dx * s + dz * c); } hex(rgb, a);
        }
        @Override public void bar(double x0, double y0, double z0, double x1, double y1, double z1, double w, int rgb, double a) {
            double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, l = Math.sqrt(dx * dx + dy * dy + dz * dz); if (l < 1e-6 || a < 0.02) return; dx /= l; dy /= l; dz /= l; double rx = dz, rz = -dx, q = Math.hypot(rx, rz); if (q < 0.05) { rx = 1; rz = 0; q = 1; } rx *= w / 2 / q; rz *= w / 2 / q; double ux = dy * rz, uy = dz * rx - dx * rz, uz = -dy * rx;
            for (int i = 0; i < 8; i++) { double s = (i & 1) == 0 ? -1 : 1, t = (i & 2) == 0 ? -1 : 1; boolean e = (i & 4) != 0; put(i, (e ? x1 : x0) + rx * s + ux * t, (e ? y1 : y0) + uy * t, (e ? z1 : z0) + rz * s + uz * t); } hex(rgb, a);
        }
        /** Light that is added up needs stronger colours to look the same. */
        private static int deep(int c) { return c * c / 255 * 3 / 4 + c / 6; }
        // corners of each face in turn, the axis it stands across, and how bright it is: a little darker below and at the sides, or cubes would look flat
        private static final int[][] F = {{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}}; private static final float[] SHADE = {0.9f, 0.9f, 0.72f, 1, 0.82f, 0.82f};
        private void hex(int rgb, double a) {
            n++; if (part != 0) { boolean solid = a >= 0.55 || (rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255) < 260; if (solid != (part == 1)) return; if (solid) a = a >= 0.55 ? 1 : a; else rgb = deep(rgb >> 16 & 255) << 16 | deep(rgb >> 8 & 255) << 8 | deep(rgb & 255); }
            int al = (int) (Mth.clamp(a, 0, 1) * 255); double mx = (p[0][0] + p[7][0]) / 2, my = (p[0][1] + p[7][1]) / 2, mz = (p[0][2] + p[7][2]) / 2;
            for (int i = 0; i < 6; i++) { int[] f = F[i]; double fx = (p[f[0]][0] + p[f[2]][0]) / 2, fy = (p[f[0]][1] + p[f[2]][1]) / 2, fz = (p[f[0]][2] + p[f[2]][2]) / 2; if ((fx - mx) * fx + (fy - my) * fy + (fz - mz) * fz >= 0) continue; float s = SHADE[i]; int c = al << 24 | (int) ((rgb >> 16 & 255) * s) << 16 | (int) ((rgb >> 8 & 255) * s) << 8 | (int) ((rgb & 255) * s);
                for (int j = 0; j < 4; j++) { double[] q = p[f[j]]; v.addVertex((float) q[0], (float) q[1], (float) q[2]).setColor(c).setUv(j == 1 || j == 2 ? 1 : 0, j >= 2 ? 1 : 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0); } }
        }
    }
}
