package com.raftime.film;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

import java.io.*;

/** A prop: the tricorne of one of our own Echo designs (Lucerne Hale) on the captain's head. */
final class Hat extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation CLOTH = ResourceLocation.fromNamespaceAndPath("eofilm", "textures/hat.png"); private static float[][] quads;
    private Hat(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> r) { super(r); }
    static void layers(EntityRenderersEvent.AddLayers e) { for (var s : e.getSkins()) if (e.getSkin(s) instanceof PlayerRenderer r) r.addLayer(new Hat(r)); }
    private static float[][] quads() {
        if (quads == null) try (Reader in = new InputStreamReader(Hat.class.getResourceAsStream("/assets/eofilm/hat.json"))) { quads = new Gson().fromJson(in, float[][].class); } catch (IOException x) { throw new UncheckedIOException(x); } return quads;
    }
    /** The design's head is nine units high and stands at 25.35, a player's is eight and a half with its hair and hangs from the neck, upside down as models do. */
    private static Vector3f at(float[] q, int i) { float s = 8.6f / 9 / 16; return new Vector3f(q[i * 5] * s, -(q[i * 5 + 1] - 25.35f) * s, -q[i * 5 + 2] * s); }
    @Override public void render(PoseStack ps, MultiBufferSource b, int light, AbstractClientPlayer p, float swing, float amount, float pt, float age, float yaw, float pitch) {
        ps.pushPose(); getParentModel().head.translateAndRotate(ps); VertexConsumer v = b.getBuffer(RenderType.entityCutoutNoCull(CLOTH)); var o = ps.last();
        for (float[] q : quads()) { Vector3f a = at(q, 0), n = at(q, 1).sub(a).cross(at(q, 2).sub(a)); if (n.lengthSquared() < 1e-12) continue; n.normalize(); for (int i = 0; i < 4; i++) { Vector3f c = at(q, i); v.addVertex(o, c.x, c.y, c.z).setColor(-1).setUv(q[i * 5 + 3] / 128, q[i * 5 + 4] / 64).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(o, n.x, n.y, n.z); } }
        ps.popPose();
    }
}
