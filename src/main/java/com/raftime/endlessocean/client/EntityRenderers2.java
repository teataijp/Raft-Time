package com.raftime.endlessocean.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.raftime.endlessocean.combat.*;
import com.raftime.endlessocean.entity.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import org.joml.Matrix4f;

public final class EntityRenderers2 {
    private EntityRenderers2() {}
    /** The crate leans with the slope of the swell it lies on, its pennant flies in the wind, its lantern glows, and gulls circle over it until somebody has opened it. */
    public static class Crate extends EntityRenderer<FloatingCrate> {
        public Crate(EntityRendererProvider.Context c) { super(c); shadowRadius = 0; }
        @Override public ResourceLocation getTextureLocation(FloatingCrate e) { return InventoryMenu.BLOCK_ATLAS; }
        @Override public void render(FloatingCrate e, float yaw, float pt, PoseStack ps, MultiBufferSource b, int light) {
            Ocean o = Ocean.client(); float t = e.tickCount + pt + e.getId() * 17; Vec3 p = e.getPosition(pt); double up = 0; float lx = 0, lz = 0;
            light = brighter(e, p.add(0, 2, 0), light);
            if (!e.isCaught() && !e.isSinking() && o.isSeaColumn(e.level(), p.x, p.z)) {
                // the server's word on its height comes a little late; the sea drawn here is the one it has to sit in
                double off = o.surface(e.level(), p.x, p.z, pt) - e.draft() - p.y; up = off * Mth.clamp(3 - 2 * Math.abs(off), 0, 1);
                lx = (float) Math.toDegrees(Math.atan((o.surface(e.level(), p.x, p.z + 1.2, pt) - o.surface(e.level(), p.x, p.z - 1.2, pt)) / 2.4)); lz = (float) Math.toDegrees(Math.atan((o.surface(e.level(), p.x + 1.2, p.z, pt) - o.surface(e.level(), p.x - 1.2, p.z, pt)) / 2.4));
                lx += Mth.sin(t * 0.045f) * 2.5f; lz += Mth.cos(t * 0.037f) * 2.5f;
            }
            ps.pushPose(); ps.translate(0, up + 0.7, 0); ps.mulPose(Axis.XP.rotationDegrees(-lx)); ps.mulPose(Axis.ZP.rotationDegrees(lz)); ps.translate(0, -0.7, 0);
            // the box others bump into does not turn, so the crate only swings a little about it
            ps.mulPose(Axis.YP.rotationDegrees(e.getYRot() + (e.isCaught() ? 0 : Mth.sin(t * 0.011f) * 9)));
            ps.translate(-0.5, 0, -0.5); Parts.draw("floating_crate", ps, b, light, OverlayTexture.NO_OVERLAY);
            ps.translate(0.72, 1.62, -0.72); Parts.draw("crate_mast", ps, b, light, OverlayTexture.NO_OVERLAY);
            ps.pushPose(); ps.translate(0.5, 1.06, 0.82); ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.07f) * 9)); ps.mulPose(Axis.XP.rotationDegrees(Mth.cos(t * 0.053f) * 7)); ps.translate(-0.5, -1, -0.5); Parts.draw("crate_lantern", ps, b, light, OverlayTexture.NO_OVERLAY); Parts.draw("crate_glow", ps, b, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY); ps.translate(0.5, 0.58, 0.5); halo(e, ps, pt); ps.popPose();
            ps.translate(0.5, 1.62, 0.5); ps.mulPose(Axis.YP.rotationDegrees(150));
            for (int i = 0; i < 3; i++) { ps.mulPose(Axis.YP.rotationDegrees(Mth.sin(t * 0.22f - i * 1.1f) * (8 + 7 * i))); ps.pushPose(); ps.scale(1, 1 - i * 0.24f, 1); ps.translate(0, -0.5, -0.5); Parts.draw("crate_flag", ps, b, light, OverlayTexture.NO_OVERLAY); ps.popPose(); ps.translate(0.34, 0, 0); }
            ps.popPose();
            if (e.gulls > 0) for (int i = 0; i < 3; i++) gull(ps, b, light, t, i, up, e.gulls);
            super.render(e, yaw, pt, ps, b, light);
        }
        /** After sunset a soft shine round the lantern, which keeps its size on the screen the further off it is. Noted here by place and strength, drawn once the sea is there: before it, the water would cover it. */
        private static final java.util.Map<Integer, org.joml.Vector4f> SHINE = new java.util.HashMap<>();
        private static void halo(FloatingCrate e, PoseStack ps, float pt) {
            if (!(e.level() instanceof net.minecraft.client.multiplayer.ClientLevel l) || e.isSinking()) return; float dark = Mth.clamp((0.9f - l.getSkyDarken(pt)) * 2, 0, 1); if (dark <= 0) return;
            org.joml.Vector3f at = ps.last().pose().getTranslation(new org.joml.Vector3f()); SHINE.put(e.getId(), new org.joml.Vector4f(at, dark));
        }
        public static void shine(net.neoforged.neoforge.client.event.RenderLevelStageEvent e) {
            if (e.getStage() != net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_WEATHER || SHINE.isEmpty()) return;
            var b = Minecraft.getInstance().renderBuffers().bufferSource(); VertexConsumer v = b.getBuffer(RenderType.dragonRays());
            for (var q : SHINE.values()) {
                Matrix4f m = new Matrix4f().translation(q.x, q.y, q.z).rotate(e.getCamera().rotation()); float r = 0.45f + (float) Math.sqrt(q.x * q.x + q.y * q.y + q.z * q.z) * 0.012f; int a = (int) (150 * q.w);
                for (int s = -1; s < 2; s += 2) for (int i = 0; i < 12; i++) { float p = s * i * Mth.PI / 6, o = p + s * Mth.PI / 6; v.addVertex(m, 0, 0, 0).setColor(255, 176, 84, a); v.addVertex(m, Mth.cos(p) * r, Mth.sin(p) * r, 0).setColor(255, 140, 50, 0); v.addVertex(m, Mth.cos(o) * r, Mth.sin(o) * r, 0).setColor(255, 140, 50, 0); }
            }
            b.endBatch(RenderType.dragonRays()); SHINE.clear();
        }
        /** They wheel at three heights, beat their wings now and then, and climb away once the crate is open. */
        private static void gull(PoseStack ps, MultiBufferSource b, int light, float t, int i, double up, float share) {
            float a = t * (0.021f + 0.004f * i) + i * 2.3f, r = 3.4f + i * 1.1f + (1 - share) * 9, beat = Mth.sin(t * 0.045f + i * 2) > 0.2f ? Mth.sin(t * 0.55f + i) * 34 : 8 + Mth.sin(t * 0.09f + i) * 6;
            ps.pushPose(); ps.translate(Mth.sin(a) * r, up + 5 + i * 1.7 + Mth.sin(t * 0.031f + i * 1.7f) * 0.8 + (1 - share) * 14, Mth.cos(a) * r); ps.mulPose(Axis.YP.rotation(a + Mth.HALF_PI)); ps.mulPose(Axis.ZP.rotationDegrees(-16)); ps.scale(0.62f * Math.min(1, share * 3), 0.62f * Math.min(1, share * 3), 0.62f * Math.min(1, share * 3));
            ps.pushPose(); ps.translate(-0.5, -0.5, -0.5); Parts.draw("gull_body", ps, b, light, OverlayTexture.NO_OVERLAY); ps.popPose();
            for (int s = -1; s <= 1; s += 2) { ps.pushPose(); if (s < 0) ps.mulPose(Axis.YP.rotationDegrees(180)); ps.translate(0.09, 0.04, 0); ps.mulPose(Axis.ZP.rotationDegrees(beat)); ps.translate(0, -0.5, -0.5); Parts.draw(s < 0 ? "gull_wing_left" : "gull_wing", ps, b, light, OverlayTexture.NO_OVERLAY); ps.popPose(); }
            ps.popPose();
        }
    }

    private static Vec3 hand(Entity o, float pt) {
        Vec3 p = o.getPosition(pt);
        if (!(o instanceof Player pl)) return p.add(0, o.getBbHeight() * 0.6, 0);
        Minecraft mc = Minecraft.getInstance();
        if (pl != mc.player || !mc.options.getCameraType().isFirstPerson()) return CrewPoses.ropeHandWorld(pl, pt);
        // the same spot on screen as the fist, whatever the field of view
        int s = (pl.getMainArm() == HumanoidArm.RIGHT) == (pl.getMainHandItem().getItem() instanceof com.raftime.endlessocean.item.HookItem) ? 1 : -1;
        float c = CrewPoses.reelCycle(pl, pt), wide = mc.getWindow().getWidth() / (float) mc.getWindow().getHeight();
        double fov = mc.options.fov().get(); float k = ClientEvents.handScale(fov);
        Vec3 eye = pl.getEyePosition(pt), at = eye.add(mc.gameRenderer.getMainCamera().getNearPlane().getPointOnPlane(s * (1.005f + 0.05f * Mth.cos(c)) * k / wide, (-0.68f - 0.034f * Mth.cos(c) + 0.062f * Mth.sin(c)) * k).scale(960 / fov));
        // face to face with a wall the spot would be inside it; nearer on the same line of sight it looks the same
        var wall = pl.level().clip(new net.minecraft.world.level.ClipContext(eye, at, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, pl)); if (wall.getType() == HitResult.Type.MISS) return at;
        var s2 = Ships.containing(pl.level(), wall.getBlockPos()); Vec3 w = s2 == null ? wall.getLocation() : Ships.toWorld(s2.logicalPose(), wall.getLocation()); return eye.add(at.subtract(eye).scale(Math.max(0.1, w.distanceTo(eye) * 0.8 / at.distanceTo(eye))));
    }

    /** Light for a line between two places: the brighter end, so that one end under water does not blacken all of it. */
    private static int brighter(Entity e, Vec3 other, int light) {
        int o = net.minecraft.client.renderer.LevelRenderer.getLightColor(e.level(), net.minecraft.core.BlockPos.containing(other));
        return net.minecraft.client.renderer.LightTexture.pack(Math.max(net.minecraft.client.renderer.LightTexture.block(light), net.minecraft.client.renderer.LightTexture.block(o)), Math.max(net.minecraft.client.renderer.LightTexture.sky(light), net.minecraft.client.renderer.LightTexture.sky(o)));
    }

    public static class Hook extends EntityRenderer<HookEntity> {
        public Hook(EntityRendererProvider.Context c) { super(c); }
        @Override public ResourceLocation getTextureLocation(HookEntity e) { return Parts.tex("rope"); }
        @Override public boolean shouldRender(HookEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) { return true; }
        @Override public void render(HookEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource b, int light) {
            Entity o = e.owner(); if (o == null) return;
            Vec3 at = e.getPosition(pt), hold = e.held() ? e.hold() : null; ps.pushPose();
            // in a block of a ship it sits still on the ship as this frame draws it
            if (hold != null && e.ship() instanceof dev.ryanhcode.sable.sublevel.ClientSubLevel s) hold = Ships.toWorld(s.renderPose(pt), hold);
            if (hold != null && hold.distanceToSqr(at) < 400) { ps.translate(hold.x - at.x, hold.y - at.y, hold.z - at.z); at = hold; }
            Vec3 h = hand(o, pt).subtract(at);
            light = brighter(e, o.getEyePosition(pt), light);
            ps.pushPose(); ps.mulPose(Axis.YP.rotation((float) Math.atan2(-h.x, -h.z))); ps.translate(-0.5, -0.4, -0.5); Parts.draw(e.tier() == 0 ? "hook_head" : e.tier() == 1 ? "hook_head_iron" : "hook_head_diamond", ps, b, light, OverlayTexture.NO_OVERLAY); ps.popPose();
            Parts.rope(ps, b, new Vec3(0, 0.1, 0), h, hold != null ? e.sag(h.length()) : e.target() != null ? 0.12 : Math.min(1.2, h.length() * 0.05), 0.075f, light, getTextureLocation(e)); ps.popPose();
        }
    }

    public static class Shot extends EntityRenderer<ShipProjectile> {
        public Shot(EntityRendererProvider.Context c) { super(c); }
        @Override public ResourceLocation getTextureLocation(ShipProjectile e) { return Parts.tex("rope"); }
        @Override public boolean shouldRender(ShipProjectile e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) { return true; }
        @Override public void render(ShipProjectile e, float yaw, float pt, PoseStack ps, MultiBufferSource b, int light) {
            AmmoType a = e.ammo(); if (a.weapon == WeaponKind.HARPOON) light = brighter(e, Ships.worldCenter(e.level(), e.from()).add(0, 1, 0), light); ps.pushPose(); ps.mulPose(Axis.YP.rotationDegrees(e.getViewYRot(pt))); ps.mulPose(Axis.XP.rotationDegrees(-e.getViewXRot(pt)));
            if (a == AmmoType.SCATTER_SHOT) ps.scale(0.4f, 0.4f, 0.4f); ps.translate(-0.5, -0.5, -0.5);
            Parts.draw(switch (a.weapon) { case CANNON -> a == AmmoType.EXPLOSIVE_SHOT ? "shot_explosive" : a == AmmoType.INCENDIARY_SHOT ? "shot_incendiary" : "shot"; case HARPOON -> "harpoon_shaft"; case BALLISTA -> "bolt_shaft"; }, ps, b, light, OverlayTexture.NO_OVERLAY); ps.popPose();
            if (a.weapon == WeaponKind.HARPOON) Parts.rope(ps, b, Vec3.ZERO, Ships.worldCenter(e.level(), e.from()).add(0, 0.2, 0).subtract(e.getPosition(pt)), e.held() != null ? 0.1 : 0.8, a == AmmoType.REINFORCED_HARPOON ? 0.13f : 0.08f, light, a == AmmoType.REINFORCED_HARPOON ? Parts.tex("chain") : Parts.tex("rope"));
        }
    }

    public static class Rift extends EntityRenderer<RiftEntity> {
        public Rift(EntityRendererProvider.Context c) { super(c); }
        @Override public ResourceLocation getTextureLocation(RiftEntity e) { return Parts.tex("rope"); }
        @Override public boolean shouldRender(RiftEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) { return true; }
        @Override public void render(RiftEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource b, int light) {
            float g = Mth.lerp(pt, e.grownOld, e.grown); g = g * g * (3 - 2 * g); float w = e.width() / 2, h = e.height();
            ps.pushPose();
            if (e.upright()) { ps.mulPose(Axis.YP.rotationDegrees(e.getYRot())); h *= g; } else { ps.mulPose(Axis.XP.rotationDegrees(90)); w *= g; ps.translate(0, -e.height() / 2 * g, 0); h = e.height() * g; }
            Matrix4f m = ps.last().pose(); VertexConsumer v = b.getBuffer(RenderType.endGateway());
            v.addVertex(m, -w, 0, 0); v.addVertex(m, w, 0, 0); v.addVertex(m, w, h, 0); v.addVertex(m, -w, h, 0);
            v.addVertex(m, -w, h, 0); v.addVertex(m, w, h, 0); v.addVertex(m, w, 0, 0); v.addVertex(m, -w, 0, 0);
            // violet rim that breathes slowly
            VertexConsumer r = b.getBuffer(RenderType.lightning()); float t = (e.tickCount + pt) * 0.05f, th = (e.upright() ? 2.2f : 0.3f) * (1 + 0.2f * Mth.sin(t));
            for (int s = 0; s < 2; s++) { float z = s == 0 ? 0.03f : -0.03f; bar(r, m, -w - th, 0, -w, h, z, true, false); bar(r, m, w, 0, w + th, h, z, false, true); barV(r, m, -w, h, w, h + th, z); }
            ps.popPose();
        }
        private static void bar(VertexConsumer v, Matrix4f m, float x0, float y0, float x1, float y1, float z, boolean fadeL, boolean fadeR) { int a = fadeL ? 0 : 200, c = fadeR ? 0 : 200; v.addVertex(m, x0, y0, z).setColor(150, 60, 255, a); v.addVertex(m, x1, y0, z).setColor(150, 60, 255, c); v.addVertex(m, x1, y1, z).setColor(150, 60, 255, c); v.addVertex(m, x0, y1, z).setColor(150, 60, 255, a); }
        private static void barV(VertexConsumer v, Matrix4f m, float x0, float y0, float x1, float y1, float z) { v.addVertex(m, x0, y0, z).setColor(150, 60, 255, 200); v.addVertex(m, x1, y0, z).setColor(150, 60, 255, 200); v.addVertex(m, x1, y1, z).setColor(150, 60, 255, 0); v.addVertex(m, x0, y1, z).setColor(150, 60, 255, 0); }
    }
}
