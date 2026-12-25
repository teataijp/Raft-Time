package com.raftime.endlessocean.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.raftime.endlessocean.net.PortNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;

import java.util.*;

/** Opens and feeds the screen of the Port Bench, and draws the light over ships that have just been called. */
public final class PortClient {
    private PortClient() {}
    private static final Map<UUID, Light> LIGHTS = new HashMap<>();
    private record Light(PortNet.Beacon at, long until, int ticks) {}

    public static void receive(PortNet.Ledger p) { Minecraft mc = Minecraft.getInstance(); if (mc.screen instanceof PortScreen s && s.bench.equals(p.bench())) s.fill(p.ships()); else if (p.open() && mc.screen == null) mc.setScreen(new PortScreen(p.bench(), p.ships())); }
    public static void receive(PortNet.Word p) { if (Minecraft.getInstance().screen instanceof PortScreen s) s.say(p.text()); }
    public static void receive(PortNet.Beacon p) { var l = Minecraft.getInstance().level; if (l != null) LIGHTS.put(p.ship(), new Light(p, l.getGameTime() + p.ticks(), p.ticks())); }
    public static void clear() { LIGHTS.clear(); }

    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || LIGHTS.isEmpty()) return; Minecraft mc = Minecraft.getInstance(); if (mc.level == null || mc.player == null) return;
        long now = mc.level.getGameTime(); float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false); Vec3 cam = e.getCamera().getPosition(); MultiBufferSource.BufferSource b = mc.renderBuffers().bufferSource();
        LIGHTS.values().removeIf(q -> now > q.until || now < q.until - q.ticks - 20);
        for (Light q : LIGHTS.values()) {
            Vec3 at = new Vec3(q.at.x(), q.at.y(), q.at.z()); ClientState.Seen s = ClientState.FLEET.get(q.at.ship()); var sub = s == null ? null : s.sub(); if (sub != null) { var c = sub.renderPose(pt).position(); at = new Vec3(c.x(), at.y, c.z()); }
            // it is there to be found from afar and fades for whoever stands next to it
            double near = Math.hypot(mc.player.getX() - at.x, mc.player.getZ() - at.z); float k = (float) Math.min(1, Math.max(0, (near - 6) / 14)) * Math.min(1, (q.until - now) / 60f); if (k <= 0.02f) continue;
            PoseStack ps = new PoseStack(); ps.translate(at.x - cam.x - 0.5, at.y - cam.y + 1, at.z - cam.z - 0.5); float r = 0.16f + (float) Math.min(0.5, near / 400);
            BeaconRenderer.renderBeaconBeam(ps, b, BeaconRenderer.BEAM_LOCATION, pt, 1, now, 0, 160, (int) (255 * k) << 24 | 0xF2C879, r, r * 1.35f);
        }
        b.endBatch();
    }
}
