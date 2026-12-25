package com.raftime.endlessocean.crew;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.ship.Ships;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.*;

/** Pointing at ships with the pick block key, and the mark over the ship that was pointed out. */
@EventBusSubscriber(modid = EndlessOcean.ID, value = Dist.CLIENT)
public final class CrewClient {
    private CrewClient() {}
    private static CrewNet.Sight sight = new CrewNet.Sight(List.of(), List.of(), Optional.empty(), Component.empty());
    static void receive(CrewNet.Sight s) { sight = s; }
    private static final double REACH = 170;

    @SubscribeEvent public static void out(ClientPlayerNetworkEvent.LoggingOut e) { sight = new CrewNet.Sight(List.of(), List.of(), Optional.empty(), Component.empty()); }
    // the press is taken before the game sees it, and only when an enemy ship is under the crosshair: any other pick block works as ever
    @SubscribeEvent public static void mouse(InputEvent.MouseButton.Pre e) { Minecraft mc = Minecraft.getInstance(); if (e.getAction() == GLFW.GLFW_PRESS && mc.options.keyPickItem.matchesMouse(e.getButton()) && point(mc)) e.setCanceled(true); }
    @SubscribeEvent public static void key(InputEvent.Key e) { Minecraft mc = Minecraft.getInstance(); if (e.getAction() == GLFW.GLFW_PRESS && mc.options.keyPickItem.getKey().getType() != InputConstants.Type.MOUSE && mc.options.keyPickItem.matches(e.getKey(), e.getScanCode())) keyed = point(mc); }
    /** Key presses cannot be taken back, so the pick that follows one is dropped instead. */
    private static boolean keyed;
    @SubscribeEvent public static void pick(InputEvent.InteractionKeyMappingTriggered e) { if (keyed && e.isPickBlock()) { e.setCanceled(true); e.setSwingHand(false); } }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) { keyed = false; }

    private static boolean point(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null || mc.player.isSpectator() || sight.foes().isEmpty() && sight.own().isEmpty()) return false;
        UUID at = aimed(mc); if (at == null) return false; PacketDistributor.sendToServer(new CrewNet.Point(at)); return true;
    }
    private static UUID aimed(Minecraft mc) {
        boolean bird = com.raftime.endlessocean.client.HelmCamera.active(); var cam = mc.gameRenderer.getMainCamera(); // from the bird's-eye view one points with the middle of the picture
        Vec3 a = bird ? cam.getPosition() : mc.player.getEyePosition(), b = a.add((bird ? new Vec3(cam.getLookVector()) : mc.player.getViewVector(1)).scale(REACH));
        BlockHitResult h = mc.level.clip(new net.minecraft.world.level.ClipContext(a, b, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
        // a rail or mast of the ship underfoot is only in the way where it can be picked; past that reach one points over it
        boolean over = h.getType() == HitResult.Type.BLOCK && Ships.containing(mc.level, h.getBlockPos()) instanceof SubLevel own && own == Ships.under(mc.player) && Ships.worldCenter(mc.level, h.getBlockPos()).distanceTo(a) > mc.player.blockInteractionRange() + 1;
        if (h.getType() == HitResult.Type.BLOCK && !over) {
            SubLevel s = Ships.containing(mc.level, h.getBlockPos()); if (s == null) return null; UUID id = s.getUniqueId(); if (sight.foes().contains(id)) return id;
            // the own ship calls the crew back, but only from afar: near blocks are for building
            return sight.mark().isPresent() && sight.own().contains(id) && Ships.worldCenter(mc.level, h.getBlockPos()).distanceTo(a) > mc.player.blockInteractionRange() + 4 && Ships.under(mc.player) != s ? id : null;
        }
        // rigging and rails are thin at a distance, so a ship counts as a whole there
        UUID best = null; double bd = 1e18; for (UUID id : sight.foes()) { if (!(Ships.byId(mc.level, id) instanceof ClientSubLevel s)) continue; var x = s.boundingBox(); Optional<Vec3> p = new AABB(x.minX(), x.minY(), x.minZ(), x.maxX(), x.maxY(), x.maxZ()).inflate(1).clip(a, b); if (p.isPresent() && p.get().distanceToSqr(a) < bd) { bd = p.get().distanceToSqr(a); best = id; } }
        return best;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS || sight.mark().isEmpty()) return; Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui || !(Ships.byId(mc.level, sight.mark().get()) instanceof ClientSubLevel s)) return;
        var x = s.boundingBox(); var q = s.renderPose(e.getPartialTick().getGameTimeDeltaPartialTick(false)).position(); Vec3 cam = e.getCamera().getPosition(), w = new Vec3(q.x(), x.maxY() + 2, q.z()).subtract(cam);
        // far marks are drawn closer and keep their size on the screen
        double far = w.length(); if (far > 60) w = w.scale(60 / far); float k = (float) (0.025 * Math.max(1, Math.min(60, far) / 11)); float bob = (float) Math.sin((mc.level.getGameTime() % 40) * Math.PI / 20) * 2;
        PoseStack ps = new PoseStack(); ps.translate(w.x, w.y, w.z); ps.mulPose(e.getCamera().rotation()); ps.scale(k, -k, k);
        MultiBufferSource.BufferSource b = mc.renderBuffers().bufferSource(); Font f = mc.font; Component n = Component.empty().append(sight.name()).append(" " + (int) far + " m");
        // the game lays the backing over the letters, so they are written once more on top
        f.drawInBatch(n, -f.width(n) / 2f, -10, 0xFFFFD9C8, false, ps.last().pose(), b, Font.DisplayMode.SEE_THROUGH, 0x60200000, LightTexture.FULL_BRIGHT);
        b.endBatch(); f.drawInBatch(n, -f.width(n) / 2f, -10, 0xFFFFD9C8, false, ps.last().pose(), b, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
        ps.scale(2, 2, 2); f.drawInBatch("▼", -f.width("▼") / 2f, 1 + bob * 0.5f, 0xFFFF5030, false, ps.last().pose(), b, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT); b.endBatch();
    }
}
