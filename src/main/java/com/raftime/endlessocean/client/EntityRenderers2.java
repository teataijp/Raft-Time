package com.raftime.endlessocean.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.raftime.endlessocean.combat.*;
import com.raftime.endlessocean.entity.*;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import org.joml.Matrix4f;

public final class EntityRenderers2 {
    private EntityRenderers2() {}
    private static void bob(FloatingEntity e, float pt, PoseStack ps) {
        float t = e.tickCount + pt + e.getId() * 17;
        ps.mulPose(Axis.YP.rotationDegrees(-e.getYRot() + (e.isCaught() ? 0 : t * 0.35f)));
        if (!e.isCaught()) { ps.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.06f) * 7)); ps.mulPose(Axis.ZP.rotationDegrees(Mth.cos(t * 0.047f) * 8)); }
    }

    public static class Container extends EntityRenderer<FloatingContainer> {
        public Container(EntityRendererProvider.Context c) { super(c); shadowRadius = 0; }
        @Override public ResourceLocation getTextureLocation(FloatingContainer e) { return InventoryMenu.BLOCK_ATLAS; }
        @Override public void render(FloatingContainer e, float yaw, float pt, PoseStack ps, MultiBufferSource b, int light) {
            ps.pushPose(); ps.translate(0, 0.47, 0); bob(e, pt, ps); ps.scale(0.94f, 0.94f, 0.94f); ps.translate(-0.5, -0.5, -0.5);
            switch (e.kind()) {
                case BARREL -> Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.BARREL.defaultBlockState(), ps, b, light, OverlayTexture.NO_OVERLAY);
                case CHEST -> Parts.draw("floating_chest", ps, b, light, OverlayTexture.NO_OVERLAY);
                case CRATE -> Parts.draw("crate", ps, b, light, OverlayTexture.NO_OVERLAY);
            }
            ps.popPose(); super.render(e, yaw, pt, ps, b, light);
        }
    }

    public static class Debris extends EntityRenderer<DebrisEntity> {
        private final ItemRenderer items; public Debris(EntityRendererProvider.Context c) { super(c); items = c.getItemRenderer(); shadowRadius = 0; }
        @Override public ResourceLocation getTextureLocation(DebrisEntity e) { return InventoryMenu.BLOCK_ATLAS; }
        @Override public void render(DebrisEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource b, int light) {
            ItemStack s = e.stack(); boolean block = s.getItem() instanceof BlockItem; int n = Math.min(3, 1 + s.getCount() / 2);
            for (int i = 0; i < n; i++) { ps.pushPose(); ps.translate((i - (n - 1) / 2f) * 0.3, 0.2 + i * 0.03, (i % 2) * 0.24); bob(e, pt, ps); ps.mulPose(Axis.YP.rotationDegrees(i * 70)); if (!block) ps.mulPose(Axis.XP.rotationDegrees(82)); float k = block ? 1.05f : 0.9f; ps.scale(k, k, k); items.renderStatic(s, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ps, b, e.level(), e.getId()); ps.popPose(); }
            super.render(e, yaw, pt, ps, b, light);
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
        return pl.getEyePosition(pt).add(mc.gameRenderer.getMainCamera().getNearPlane().getPointOnPlane(s * (1.005f + 0.05f * Mth.cos(c)) * k / wide, (-0.68f - 0.034f * Mth.cos(c) + 0.062f * Mth.sin(c)) * k).scale(960 / fov));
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
