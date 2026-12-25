package com.raftime.endlessocean.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.raftime.endlessocean.EndlessOcean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;

/** Moving model pieces, exported from the same Blockbench sources as the static blocks. */
public final class Parts {
    private Parts() {}
    public static final String[] ALL = {"sail_yard", "wheel_rim", "rudder_blade", "anchor_drum", "anchor_iron", "cannon_barrel", "harpoon_arm", "ballista_bow", "floating_crate", "crate_mast", "crate_lantern", "crate_glow", "crate_flag", "gull_body", "gull_wing", "gull_wing_left", "hook_head", "hook_head_iron", "hook_head_diamond", "shot", "shot_explosive", "shot_incendiary", "harpoon_shaft", "bolt_shaft"};
    public static ModelResourceLocation id(String n) { return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "part/" + n)); }

    /** Draws a part around its own 16x16x16 cube, with the origin at the cube's corner. */
    public static void draw(String n, PoseStack ps, MultiBufferSource b, int light, int overlay) {
        BakedModel m = Minecraft.getInstance().getModelManager().getModel(id(n));
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(ps.last(), b.getBuffer(Sheets.cutoutBlockSheet()), null, m, 1, 1, 1, light, overlay, ModelData.EMPTY, null);
    }
    /** One of a player's own arms, from the shoulder to a spot given as right, up, ahead of their feet. Ahead is +z here. */
    public static void arm(net.minecraft.client.player.AbstractClientPlayer p, int side, Vec3 hand, PoseStack ps, MultiBufferSource b, int light) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer r)) return;
        var m = r.getModel(); var arm = side > 0 ? m.rightArm : m.leftArm; var sleeve = side > 0 ? m.rightSleeve : m.leftSleeve;
        Vec3 from = new Vec3(side * 0.33, 1.2, 0.02), d = hand.subtract(from);
        ps.pushPose(); ps.translate(-from.x, from.y, from.z);
        ps.mulPose(new org.joml.Quaternionf().rotationTo(0, 1, 0, (float) -d.x, (float) d.y, (float) d.z));
        float k = 0.9375f; ps.scale(k, (float) Mth.clamp(d.length() / (10 / 16.0), 0.7, 1.3), k); ps.translate(side * (p.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM ? 0.5f : 1) / 16f, 0, 0);
        boolean shown = arm.visible, sleeved = sleeve.visible;
        arm.resetPose(); arm.setPos(0, 0, 0); arm.visible = true; arm.render(ps, b.getBuffer(RenderType.entitySolid(p.getSkin().texture())), light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        sleeve.resetPose(); sleeve.setPos(0, 0, 0); sleeve.visible = p.isModelPartShown(side > 0 ? net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE : net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE);
        sleeve.render(ps, b.getBuffer(RenderType.entityTranslucent(p.getSkin().texture())), light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        arm.resetPose(); sleeve.resetPose(); arm.visible = shown; sleeve.visible = sleeved; ps.popPose();
    }
    /** Turns a part modelled facing south to a block's facing, about the block centre. */
    public static void face(PoseStack ps, Direction d) { ps.translate(0.5, 0, 0.5); ps.mulPose(Axis.YP.rotationDegrees(-d.toYRot())); ps.translate(-0.5, 0, -0.5); }

    /** A sagging rope between two points, relative to the current pose origin. */
    public static void rope(PoseStack ps, MultiBufferSource b, Vec3 from, Vec3 to, double sag, float width, int light, ResourceLocation tex) {
        VertexConsumer v = b.getBuffer(RenderType.entityCutoutNoCull(tex)); Matrix4f m = ps.last().pose();
        int n = 14; Vec3 d = to.subtract(from); double len = d.length(); if (len < 1e-3) return;
        Vec3 side = d.cross(new Vec3(0, 1, 0)); side = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize(); Vec3 up = side.cross(d).normalize();
        for (int k = 0; k < 2; k++) { Vec3 w = (k == 0 ? side : up).scale(width / 2);
            for (int i = 0; i < n; i++) { double t0 = i / (double) n, t1 = (i + 1) / (double) n; Vec3 a = from.add(d.scale(t0)).subtract(0, Math.sin(t0 * Math.PI) * sag, 0), c = from.add(d.scale(t1)).subtract(0, Math.sin(t1 * Math.PI) * sag, 0);
                float u0 = (float) (t0 * len), u1 = (float) (t1 * len);
                vert(v, m, ps, a.subtract(w), 0, u0, light); vert(v, m, ps, a.add(w), 1, u0, light); vert(v, m, ps, c.add(w), 1, u1, light); vert(v, m, ps, c.subtract(w), 0, u1, light); } }
    }
    private static void vert(VertexConsumer v, Matrix4f m, PoseStack ps, Vec3 p, float u, float w, int light) { v.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(-1).setUv(u, w).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps.last(), 0, 1, 0); }
    public static ResourceLocation tex(String n) { return ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "textures/entity/" + n + ".png"); }
}
