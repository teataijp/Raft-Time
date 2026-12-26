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
    private static boolean battle; private static int song; static void receive(CrewNet.Battle b) { battle = b.on(); if (battle) song = b.song(); }
    /** Whether pirates are attacking this player or their ship, for the music. */
    public static boolean battle() { return battle; }
    /** The song the server drew for the battle. */
    public static int song() { return song; }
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
    /** Nothing is said about a ship that is not on the screen yet. */
    private static boolean drawn(UUID ship) { var q = com.raftime.endlessocean.client.ClientState.FLEET.get(ship); return q != null && q.drawn(); }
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
        UUID best = null; double bd = 1e18; for (UUID id : sight.foes()) { if (!drawn(id) || !(Ships.byId(mc.level, id) instanceof ClientSubLevel s)) continue; var x = s.boundingBox(); Optional<Vec3> p = new AABB(x.minX(), x.minY(), x.minZ(), x.maxX(), x.maxY(), x.maxZ()).inflate(1).clip(a, b); if (p.isPresent() && p.get().distanceToSqr(a) < bd) { bd = p.get().distanceToSqr(a); best = id; } }
        // the camera over the ship looks down at her own deck and shows no crosshair: there the ship straight ahead in the picture is meant
        if (best == null && bird) { double wide = 0.24, yaw = Math.atan2(b.x - a.x, b.z - a.z); for (UUID id : sight.foes()) { if (!drawn(id) || !(Ships.byId(mc.level, id) instanceof ClientSubLevel s)) continue; var p = s.logicalPose().position(); double dx = p.x() - a.x, dz = p.z() - a.z, off = Math.abs(net.minecraft.util.Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(dx, dz) - yaw))) * Math.PI / 180; if (off < wide && dx * dx + dz * dz < REACH * REACH) { wide = off; best = id; } } }
        return best;
    }

    private static final int[] DANGER = {0x8FCB8A, 0xF0D9A0, 0xF0A24A, 0xF0584A};
    private static float px, py; private static boolean ahead;
    /** Where the top of her masts is on the screen, found with the very matrices the world is drawn with, so it fits every camera and field of view. */
    @SubscribeEvent
    public static void label(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || looked == null) return; Minecraft mc = Minecraft.getInstance(); ahead = false; if (mc.level == null || !drawn(looked.ship()) || !(Ships.byId(mc.level, looked.ship()) instanceof ClientSubLevel s)) return;
        var x = s.boundingBox(); var q = s.renderPose(e.getPartialTick().getGameTimeDeltaPartialTick(false)).position(); Vec3 w = new Vec3(q.x(), x.maxY() + 1.5, q.z()).subtract(e.getCamera().getPosition());
        var v = new org.joml.Vector4f((float) w.x, (float) w.y, (float) w.z, 1).mul(e.getModelViewMatrix()).mul(e.getProjectionMatrix()); if (v.w <= 0.05f) return; ahead = true; px = v.x / v.w; py = v.y / v.w;
    }
    /** Class, level and hull of the pirate ship under the crosshair: a badge with her level, the class beside it and a slim bar below. It stays inside the picture when her masts do not. */
    static void draw(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d) {
        Minecraft mc = Minecraft.getInstance(); if (looked == null || !ahead || mc.options.hideGui || mc.player == null) return; int a = (int) (Math.min(1, shown) * 255); if (a < 12) return; Font f = mc.font;
        int tone = DANGER[Math.max(0, Math.min(3, looked.danger()))]; Component name = Component.translatable("endlessocean.enemy." + EnemyYard.Type.values()[looked.type()].name().toLowerCase(Locale.ROOT)); String lv = "" + looked.level(); int badge = Math.max(12, f.width(lv) + 6), wide = Math.max(78, badge + 5 + f.width(name));
        float x = Math.max(wide / 2f + 8, Math.min(g.guiWidth() - wide / 2f - 8, (px + 1) / 2 * g.guiWidth())), y = Math.max(24, Math.min(g.guiHeight() * 0.7f, (1 - py) / 2 * g.guiHeight() - 4)); if (sight.mark().filter(m -> m.equals(looked.ship())).isPresent()) y = Math.max(24, y - 14);
        // a whole number of pixels, or the letters of a small label blur
        double k = mc.getWindow().getGuiScale(); PoseStack ps = g.pose(); ps.pushPose(); ps.translate(Math.round(x * k) / k, Math.round(y * k) / k, 0); int l = -wide / 2;
        g.fill(l - 3, -17, l + wide + 3, 2, (int) (a * 0.5f) << 24 | 0x0D171D); g.fill(l, -14, l + badge, -3, a << 24 | tone); g.drawString(f, lv, l + (badge - f.width(lv) + 1) / 2, -12, a << 24 | 0x10181C, false); g.drawString(f, name, l + badge + 5, -12, a << 24 | (looked.hostile() ? 0xFFFFFF : 0xE4DFD2), true);
        g.fill(l, -2, l + wide, 0, (int) (a * 0.8f) << 24 | 0x05090C); g.fill(l, -2, l + Math.round(wide * Math.max(0, Math.min(1, bar))), 0, a << 24 | 0xD8463C); ps.popPose();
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
