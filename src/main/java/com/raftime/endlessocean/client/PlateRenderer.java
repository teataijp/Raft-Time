package com.raftime.endlessocean.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The sign of a Netherite Reinforced Hull: a dark strake around the ship below the edge of her deck, and another along the keel. */
public final class PlateRenderer {
    private PlateRenderer() {}
    private static final double OUT = 0.03;

    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return; Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        Vec3 cam = e.getCamera().getPosition(); float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false); MultiBufferSource.BufferSource b = null; RenderType type = RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS);
        for (ClientState.Seen q : ClientState.FLEET.values()) {
            if (!q.is.plated() || !q.drawn()) continue; ClientSubLevel s = q.sub(); if (s == null) continue; Pose3dc pose = s.renderPose(pt);
            if (cam.distanceToSqr(pose.position().x(), pose.position().y(), pose.position().z()) > 144 * 144) continue; HullProfile h = Ships.profile(s); if (b == null) b = mc.renderBuffers().bufferSource();
            TextureAtlasSprite t = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.withDefaultNamespace("block/netherite_block")); VertexConsumer v = b.getBuffer(type);
            for (int x = 0; x < h.sizeX; x++) for (int z = 0; z < h.sizeZ; z++) {
                int i = x * h.sizeZ + z; float low = h.bottom[i], top = h.floor[i]; if (low == Float.MAX_VALUE) continue;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int nx = x + d.getStepX(), nz = z + d.getStepZ(), k = nx * h.sizeZ + nz; float next = nx < 0 || nz < 0 || nx >= h.sizeX || nz >= h.sizeZ ? Float.MAX_VALUE : h.bottom[k];
                    if (next <= low) continue; int light = LevelRenderer.getLightColor(mc.level, new BlockPos(h.minX + nx, (int) Math.floor(top - 0.5), h.minZ + nz));
                    // where the next column begins higher up this side only shows below it: no deck edge to mark there
                    if (next >= top) strake(v, t, pose, cam, h.minX + x + 0.5, h.minZ + z + 0.5, d, top - 0.4, top - 0.1, light);
                    strake(v, t, pose, cam, h.minX + x + 0.5, h.minZ + z + 0.5, d, low, low + 0.18, light);
                }
            }
        }
        if (b != null) b.endBatch(type);
    }

    private static void strake(VertexConsumer v, TextureAtlasSprite t, Pose3dc pose, Vec3 cam, double cx, double cz, Direction d, double y0, double y1, int light) {
        double ox = d.getStepX(), oz = d.getStepZ(), sx = -oz, sz = ox, r = 0.5 + OUT; Vec3 n = Ships.dirToWorld(pose, new Vec3(ox, 0, oz)), up = Ships.dirToWorld(pose, new Vec3(0, 1, 0));
        for (int face = 0; face < 3; face++) for (int k = 0; k < 4; k++) {
            // the front, and a lip above and below so that the plate has a thickness
            boolean right = k == 1 || k == 2, high = k >= 2; double y = face == 0 ? high ? y1 : y0 : face == 1 ? y1 : y0, out = face == 0 ? r : (face == 1) == high ? 0.5 : r; double side = right ? r : -r;
            Vec3 w = Ships.toWorld(pose, new Vec3(cx + ox * out - sx * side, y, cz + oz * out - sz * side)).subtract(cam), m = face == 0 ? n : face == 1 ? up : up.reverse();
            v.addVertex((float) w.x, (float) w.y, (float) w.z).setColor(-1).setUv(t.getU(right ? 1 : 0), t.getV(high ? 0.3f : 0.62f)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal((float) m.x, (float) m.y, (float) m.z);
        }
    }
}
