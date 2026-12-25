package com.raftime.endlessocean.client;

import com.mojang.blaze3d.vertex.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Lava standing in the holds of leaking ships in the Nether. Water in a hold is drawn with the sea. */
public final class HoldRenderer {
    private HoldRenderer() {}

    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS || !SeaChunks.hot || ClientState.FLEET.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        Vec3 cam = e.getCamera().getPosition(); float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false); MultiBufferSource.BufferSource b = null; RenderType type = RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS);
        for (ClientState.Seen q : ClientState.FLEET.values()) {
            if (Float.isNaN(q.is.flood())) continue; ClientSubLevel s = q.sub(); if (s == null) continue;
            HullProfile h = Ships.profile(s); if (h.sizeX == 0 || h.hold <= 0) continue; Pose3dc pose = s.renderPose(pt); if (Vec3.ZERO.add(pose.position().x(), pose.position().y(), pose.position().z()).distanceToSqr(cam) > 128 * 128) continue;
            if (b == null) b = mc.renderBuffers().bufferSource();
            VertexConsumer v = b.getBuffer(type); boolean lava = com.raftime.endlessocean.ocean.Ocean.hot(mc.level);
            TextureAtlasSprite t = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.withDefaultNamespace(lava ? "block/lava_still" : "block/water_still")); int color = lava ? 0xFFFFFFFF : 0xD02F6FB8;
            // the direction of up in the ship's own blocks tells how the level surface cuts through the hold
            Vec3 up = Ships.dirToLocal(pose, new Vec3(0, 1, 0)); double mx = h.minX + h.sizeX / 2.0, mz = h.minZ + h.sizeZ / 2.0, kx = up.x / Math.max(0.3, up.y), kz = up.z / Math.max(0.3, up.y);
            for (int x = 0; x < h.sizeX; x++) for (int z = 0; z < h.sizeZ; z++) {
                int i = x * h.sizeZ + z; if (h.bottom[i] == Float.MAX_VALUE || h.rim[i] <= h.floor[i]) continue;
                double lx = h.minX + x, lz = h.minZ + z, mid = h.flood - kx * (lx + 0.5 - mx) - kz * (lz + 0.5 - mz); if (mid <= h.floor[i] + 0.02) continue;
                int light = lava ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(mc.level, BlockPos.containing(lx, Math.min(h.rim[i], mid) + 0.2, lz));
                // seen from above and, by whoever stands in it, from below
                for (int j = 0; j < 8; j++) {
                    int k = j < 4 ? j : 7 - j;
                    double cx = lx + (k == 2 || k == 3 ? 1 : 0), cz = lz + (k == 1 || k == 2 ? 1 : 0), y = Math.max(h.floor[i] + 0.01, Math.min(h.rim[i], h.flood - kx * (cx - mx) - kz * (cz - mz)));
                    Vec3 w = Ships.toWorld(pose, new Vec3(cx, y, cz)).subtract(cam);
                    v.addVertex((float) w.x, (float) w.y, (float) w.z).setColor(color).setUv(k == 2 || k == 3 ? t.getU1() : t.getU0(), k == 1 || k == 2 ? t.getV1() : t.getV0()).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, j < 4 ? 1 : -1, 0);
                }
            }
        }
        if (b != null) b.endBatch(type);
    }
}
