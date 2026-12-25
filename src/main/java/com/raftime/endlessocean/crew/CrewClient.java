package com.raftime.endlessocean.crew;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.ship.*;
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
    private static Map<UUID, CrewNet.Enemy> enemies = Map.of(); private static CrewNet.Enemy looked; private static float shown, bar = 1;
    private static boolean battle; static void receive(CrewNet.Battle b) { battle = b.on(); }
    /** Whether pirates are attacking this player or their ship, for the music. */
    public static boolean battle() { return battle; }
    static void receive(CrewNet.Enemies e) { Map<UUID, CrewNet.Enemy> m = new HashMap<>(); e.ships().forEach(x -> m.put(x.ship(), x)); enemies = m; if (looked != null && m.get(looked.ship()) != null) looked = m.get(looked.ship()); }
    /** For the tests: the ship whose label is up, or null. */
    public static String label() { return looked == null || shown < 0.5f ? null : EnemyYard.Type.values()[looked.type()] + " " + looked.level() + " " + looked.hull() + "% danger " + looked.danger(); }
    /** Once a tick: whose label is wanted. It fades in fast, and stays for a moment when the ship slips out from under the crosshair. */
    private static void look() {
        Minecraft mc = Minecraft.getInstance(); CrewNet.Enemy e = mc.player == null || mc.level == null || mc.screen != null || enemies.isEmpty() ? null : enemies.get(aimed(mc)); if (e != null && (looked == null || !e.ship().equals(looked.ship()))) { if (shown > 0.3f && looked != null) { shown -= 0.34f; return; } bar = e.hull() / 100f; }
        if (e != null) looked = e; if (looked == null) return; if (!enemies.containsKey(looked.ship())) shown = Math.min(shown, 0.5f); shown = Math.max(0, Math.min(1.6f, shown + (e != null ? 0.3f : -0.06f))); bar += (looked.hull() / 100f - bar) * 0.25f; if (shown <= 0) looked = null;
    }

    @SubscribeEvent public static void out(ClientPlayerNetworkEvent.LoggingOut e) { sight = new CrewNet.Sight(List.of(), List.of(), Optional.empty(), Component.empty()); enemies = Map.of(); battle = false; looked = null; shown = 0; }
    // the press is taken before the game sees it, and only when an enemy ship is under the crosshair: any other pick block works as ever
    @SubscribeEvent public static void mouse(InputEvent.MouseButton.Pre e) { Minecraft mc = Minecraft.getInstance(); if (e.getAction() == GLFW.GLFW_PRESS && mc.options.keyPickItem.matchesMouse(e.getButton()) && point(mc)) e.setCanceled(true); }
    @SubscribeEvent public static void key(InputEvent.Key e) { Minecraft mc = Minecraft.getInstance(); if (e.getAction() == GLFW.GLFW_PRESS && mc.options.keyPickItem.getKey().getType() != InputConstants.Type.MOUSE && mc.options.keyPickItem.matches(e.getKey(), e.getScanCode())) keyed = point(mc); }
    /** Key presses cannot be taken back, so the pick that follows one is dropped instead. */
    private static boolean keyed;
    @SubscribeEvent public static void pick(InputEvent.InteractionKeyMappingTriggered e) { if (keyed && e.isPickBlock()) { e.setCanceled(true); e.setSwingHand(false); } }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) { keyed = false; look(); }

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

    private static final int[] DANGER = {0x8FCB8A, 0xF0D9A0, 0xF0A24A, 0xF0584A};
    /** Class, level and hull of the enemy ship under the crosshair, small and always the same size on the screen, over her masts. */
    @SubscribeEvent
    public static void label(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS || looked == null) return; Minecraft mc = Minecraft.getInstance(); if (mc.level == null || mc.player == null || mc.options.hideGui || !(Ships.byId(mc.level, looked.ship()) instanceof ClientSubLevel s)) return;
        float a = Math.min(1, shown); int alpha = (int) (a * 255); if (alpha < 12) return; var x = s.boundingBox(); var q = s.renderPose(e.getPartialTick().getGameTimeDeltaPartialTick(false)).position(); Vec3 w = new Vec3(q.x(), x.maxY() + 2.5, q.z()).subtract(e.getCamera().getPosition());
        double far = w.length(); if (far > 60) w = w.scale(60 / far); double fov = Math.tan(Math.toRadians(mc.options.fov().get()) / 2) / 0.7; float k = (float) (Math.min(60, far) * 0.0021 * fov);
        PoseStack ps = new PoseStack(); ps.translate(w.x, w.y, w.z); ps.mulPose(e.getCamera().rotation()); ps.scale(k, -k, k); if (sight.mark().filter(m -> m.equals(looked.ship())).isPresent()) ps.translate(0, -20, 0);
        MultiBufferSource.BufferSource b = mc.renderBuffers().bufferSource(); Font f = mc.font; int tone = DANGER[Math.max(0, Math.min(3, looked.danger()))]; Component name = Component.translatable("endlessocean.enemy." + EnemyYard.Type.values()[looked.type()].name().toLowerCase(Locale.ROOT)); String lv = "" + looked.level();
        int badge = Math.max(13, f.width(lv) + 6), wide = Math.max(74, badge + 5 + f.width(name)), left = -wide / 2;
        // badge with the level, the class beside it, and the hull below: a dark bed with a slim bar
        quad(ps, b, left - 3, -15, left + wide + 3, 3, 0x0D171D, (int) (alpha * 0.55f)); quad(ps, b, left, -13, left + badge, -2, tone, alpha); quad(ps, b, left, -0.5f, left + wide, 1.5f, 0x05090C, (int) (alpha * 0.8f)); quad(ps, b, left, -0.5f, left + wide * Math.max(0, Math.min(1, bar)), 1.5f, 0xD8463C, alpha); b.endBatch(RenderType.textBackgroundSeeThrough());
        f.drawInBatch(lv, left + (badge - f.width(lv)) / 2f + 0.5f, -11.5f, alpha << 24 | 0x10181C, false, ps.last().pose(), b, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT); f.drawInBatch(name, left + badge + 5, -11.5f, alpha << 24 | (looked.hostile() ? 0xFFFFFF : 0xDAD6CC), false, ps.last().pose(), b, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT); b.endBatch();
    }
    private static void quad(PoseStack ps, MultiBufferSource b, float x0, float y0, float x1, float y1, int rgb, int a) {
        var v = b.getBuffer(RenderType.textBackgroundSeeThrough()); var m = ps.last().pose(); int c = a << 24 | rgb; v.addVertex(m, x0, y0, 0).setColor(c).setLight(LightTexture.FULL_BRIGHT); v.addVertex(m, x0, y1, 0).setColor(c).setLight(LightTexture.FULL_BRIGHT); v.addVertex(m, x1, y1, 0).setColor(c).setLight(LightTexture.FULL_BRIGHT); v.addVertex(m, x1, y0, 0).setColor(c).setLight(LightTexture.FULL_BRIGHT);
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
