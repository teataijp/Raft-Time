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
    /** Fingers and thumb of both hands, bare and gloved: their skin is taken from the end of the arm. Right hand first, then its glove, then the left. */
    private static final net.minecraft.client.model.geom.ModelPart[] FINGERS = new net.minecraft.client.model.geom.ModelPart[4];
    private static net.minecraft.client.model.geom.ModelPart fingers(int side, boolean glove) {
        int n = (side > 0 ? 0 : 2) + (glove ? 1 : 0); if (FINGERS[n] != null) return FINGERS[n];
        int u = side > 0 ? 44 : glove ? 52 : 36, v = side > 0 ? glove ? 44 : 28 : 60; var mesh = new net.minecraft.client.model.geom.builders.MeshDefinition(); var g = new net.minecraft.client.model.geom.builders.CubeDeformation(glove ? 0.18f : -0.05f);
        for (int i = 0; i < 5; i++) {
            var skin = net.minecraft.client.model.geom.builders.CubeListBuilder.create().texOffs(u + Math.min(i, 3), v).addBox(-0.5f, 0, -0.5f, 1, 2, 1, g);
            mesh.getRoot().addOrReplaceChild("f" + i, skin, net.minecraft.client.model.geom.PartPose.ZERO).addOrReplaceChild("tip", skin, net.minecraft.client.model.geom.PartPose.offset(0, 1.9f, 0));
        }
        return FINGERS[n] = net.minecraft.client.model.geom.builders.LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }
    /** One of a player's own arms, from the shoulder to a spot given as right, up, ahead of their feet, with the fingers closed so far around what is there. Ahead is +z here. */
    public static void arm(net.minecraft.client.player.AbstractClientPlayer p, int side, Vec3 hand, double close, PoseStack ps, MultiBufferSource b, int light) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer r)) return;
        var m = r.getModel(); var arm = side > 0 ? m.rightArm : m.leftArm; var sleeve = side > 0 ? m.rightSleeve : m.leftSleeve; boolean slim = p.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        Vec3 from = new Vec3(side * 0.33, 1.2, 0.02), d = hand.subtract(from); int none = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        ps.pushPose(); ps.translate(-from.x, from.y, from.z);
        // the back of the hand looks forward while the arm hangs, up and a little outward on the wheel
        Vec3 y = new Vec3(-d.x, d.y, d.z).normalize(), back = new Vec3(-side * 0.5, 1, 1); back = back.subtract(y.scale(back.dot(y))).normalize(); Vec3 x = y.cross(back.reverse());
        ps.mulPose(new org.joml.Quaternionf().setFromNormalized(new org.joml.Matrix3f((float) x.x, (float) x.y, (float) x.z, (float) y.x, (float) y.y, (float) y.z, (float) -back.x, (float) -back.y, (float) -back.z)));
        float k = 0.9375f, l = (float) Mth.clamp((d.length() - 0.05) / (10 / 16.0), 0.7, 1.3); var solid = RenderType.entitySolid(p.getSkin().texture()); var clear = RenderType.entityTranslucent(p.getSkin().texture());
        boolean shown = arm.visible, sleeved = sleeve.visible, glove = p.isModelPartShown(side > 0 ? net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE : net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE);
        ps.pushPose(); ps.scale(k, l, k); ps.translate(side * (slim ? 0.5f : 1) / 16f, 0, 0);
        arm.resetPose(); arm.setPos(0, 0, 0); arm.visible = true; arm.render(ps, b.getBuffer(solid), light, none);
        sleeve.resetPose(); sleeve.setPos(0, 0, 0); sleeve.visible = glove; sleeve.render(ps, b.getBuffer(clear), light, none);
        arm.resetPose(); sleeve.resetPose(); arm.visible = shown; sleeve.visible = sleeved; ps.popPose();
        ps.scale(k, k, k); for (int layer = 0; layer < (glove ? 2 : 1); layer++) {
            var hands = fingers(side, layer == 1); int n = slim ? 3 : 4;
            for (int i = 0; i < 5; i++) {
                var f = hands.getChild("f" + i); f.visible = i < n || i == 4; float c = (float) Mth.clamp(close * 1.3 - (i % 4) * 0.1, 0, 1);
                if (i < 4) { f.setPos(i + 0.5f - n / 2f, 10 * l / k - 0.4f, -1.45f); f.xRot = 0.12f + 1.1f * c; f.getChild("tip").xRot = 0.2f + 1.3f * c; }
                else { f.setPos(side * (n / 2f - 0.55f), 10 * l / k - 0.9f, 1.4f); f.xRot = 0.15f - 0.75f * c; f.zRot = -side * 0.5f * (1 - c); f.getChild("tip").xRot = -0.1f - 0.9f * c; }
            }
            hands.render(ps, b.getBuffer(layer == 0 ? solid : clear), light, none);
        }
        ps.popPose();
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
