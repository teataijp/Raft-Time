package com.raftime.endlessocean.crew;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.*;
import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.block.ShipWheelBlock;
import com.raftime.endlessocean.client.ClientState;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.*;

/**
 * The orders a helmsman can give, on a wheel that is open while the key is held. It lies over the game and is no screen, so the ship is
 * steered meanwhile: the mouse points, letting go chooses. A short tap leaves it open, to be used by clicking.
 */
@EventBusSubscriber(modid = EndlessOcean.ID, value = Dist.CLIENT)
public final class ActionWheel {
    private ActionWheel() {}
    /** Does not show up as a clash in the controls: at the wheel it comes first, and elsewhere it does nothing. */
    private static final IKeyConflictContext AT_WHEEL = new IKeyConflictContext() { @Override public boolean isActive() { return atWheel(); } @Override public boolean conflicts(IKeyConflictContext o) { return o == this; } };
    public static final KeyMapping KEY = new KeyMapping("key.endlessocean.orders", AT_WHEEL, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.endlessocean");

    @EventBusSubscriber(modid = EndlessOcean.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e) { e.register(KEY); }
        @SubscribeEvent public static void screens(RegisterMenuScreensEvent e) { e.register(ShipMenu.TYPE.get(), ShipScreen::new); }
        @SubscribeEvent public static void layers(RegisterGuiLayersEvent e) { e.registerAbove(VanillaGuiLayers.TITLE, ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "orders"), ActionWheel::draw); e.registerBelow(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "pirate_label"), CrewClient::draw); }
    }

    /** One choice: a picture, a word, what it does; live is false for things that cannot be done now, and on marks the order in force. */
    private record Choice(String icon, String text, boolean live, boolean on, Runnable act) {}
    static final int INK = 0x0D171D, GOLD = 0xD8B36A, PALE = 0xE9E4D6, DIM = 0x9FA9AE;
    private static CrewNet.Helm helm; private static boolean open, held; private static long since; private static double px, py; private static int pick = -1; private static float shown; private static final float[] swell = new float[8]; private static int hints; private static float seen;
    private static List<Choice> last = List.of();
    static void receive(CrewNet.Helm h) { helm = h; }

    /** Whether the wheel is on the screen and has the mouse. */
    public static boolean open() { return open; }
    public static boolean atWheel() { Minecraft mc = Minecraft.getInstance(); return ClientState.station != null && mc.level != null && mc.player != null && mc.level.getBlockState(ClientState.station).getBlock() instanceof ShipWheelBlock; }
    /** For the tests: clicks a tab of the ship's menu, and whether it is open then. */
    public static boolean tab(int i) { return Minecraft.getInstance().screen instanceof ShipScreen s && s.press(i); }
    /** For the tests. */
    public static String report() { StringBuilder b = new StringBuilder("open " + open + " pick " + pick + " of"); for (Choice c : choices()) b.append(' ').append(c.text.substring(c.text.lastIndexOf('.') + 1)).append(c.live ? "" : "(off)").append(c.on ? "(on)" : ""); return b.toString(); }

    private static List<Choice> choices() {
        List<Choice> out = new ArrayList<>(); ClientState.Seen q = ClientState.station == null ? null : ClientState.at(ClientState.station); boolean down = q != null && q.is.down();
        out.add(new Choice("menu", "endlessocean.orders.menu", true, false, () -> send(CrewNet.Act.MENU)));
        out.add(new Choice(down ? "raise" : "drop", helm != null && !helm.winch() ? "endlessocean.orders.no_winch" : down ? "endlessocean.orders.raise" : "endlessocean.orders.drop", helm == null || helm.winch(), false, () -> send(CrewNet.Act.ANCHOR)));
        out.add(new Choice("name", helm != null && !helm.name().isEmpty() ? "endlessocean.orders.rename" : "endlessocean.orders.name", true, false, () -> Minecraft.getInstance().setScreen(new NameScreen(helm == null ? "" : helm.name()))));
        if (helm != null && helm.hands() > 0) {
            out.add(new Choice("repairs", "endlessocean.orders.repairs", true, helm.repairs(), () -> send(CrewNet.Act.REPAIRS)));
            out.add(new Choice("free", "endlessocean.orders.free", true, !helm.repairs(), () -> send(CrewNet.Act.FREE)));
        }
        return out;
    }
    private static void send(int what) { PacketDistributor.sendToServer(new CrewNet.Act(what)); }

    // ------------------------------------------------------------ keys and mouse

    /** Every key press comes past here before the game sees it. True when it was for the wheel. */
    public static boolean key(int key, int scan, int action) {
        if (open && key == GLFW.GLFW_KEY_ESCAPE) { if (action == GLFW.GLFW_PRESS) close(); return true; }
        return KEY.getKey().getType() != InputConstants.Type.MOUSE && KEY.matches(key, scan) && press(action);
    }
    private static boolean press(int action) {
        Minecraft mc = Minecraft.getInstance(); if (mc.screen != null || mc.getOverlay() != null || !atWheel()) { boolean was = held; held = false; return was && action == GLFW.GLFW_RELEASE; }
        if (action == GLFW.GLFW_PRESS) { if (open) choose(); else { open = true; held = true; since = net.minecraft.Util.getMillis(); px = py = 0; pick = -1; hints = 9; Arrays.fill(swell, 0); sound(1.5f, 0.15f); } }
        else if (action == GLFW.GLFW_RELEASE && held) { held = false; if (open && (pick >= 0 || net.minecraft.Util.getMillis() - since > 250)) choose(); }
        return true;
    }
    /** Does what is pointed at, or nothing when the pointer is in the middle. */
    private static void choose() { List<Choice> c = choices(); int i = pick; close(); if (i < 0 || i >= c.size()) return; if (!c.get(i).live) { sound(0.6f, 0.3f); return; } sound(1, 0.25f); c.get(i).act.run(); }
    private static void close() { open = false; pick = -1; }
    private static void sound(float pitch, float volume) { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, volume)); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void button(InputEvent.MouseButton.Pre e) {
        if (KEY.matchesMouse(e.getButton()) && press(e.getAction())) { e.setCanceled(true); return; }
        if (!open || Minecraft.getInstance().screen != null) return; e.setCanceled(true); if (e.getAction() != GLFW.GLFW_PRESS) return;
        if (e.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) choose(); else if (e.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) close();
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void scroll(InputEvent.MouseScrollingEvent e) {
        if (!open) return; e.setCanceled(true); int n = choices().size(), d = e.getScrollDeltaY() < 0 ? 1 : e.getScrollDeltaY() > 0 ? -1 : 0; if (d == 0) return;
        int i = pick < 0 ? (d > 0 ? 0 : n - 1) : Math.floorMod(pick + d, n); double a = i * Math.PI * 2 / n; px = Math.sin(a) * 40; py = -Math.cos(a) * 40; aim();
    }
    /** Mouse movement in pixels of the window. */
    public static void move(double dx, double dy) {
        double g = Minecraft.getInstance().getWindow().getGuiScale(); px += dx / g; py += dy / g; double r = Math.hypot(px, py); if (r > 48) { px *= 48 / r; py *= 48 / r; } aim();
    }
    private static void aim() { int was = pick, n = choices().size(); pick = Math.hypot(px, py) < 13 ? -1 : (int) Math.floorMod(Math.round(Math.atan2(px, -py) / (Math.PI * 2 / n)), (long) n); if (pick >= 0 && pick != was) sound(1.9f, 0.08f); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance(); if (open && (!atWheel() || mc.screen != null || !mc.player.isAlive())) { close(); held = false; } if (!atWheel()) { if (seen > 0 && helm != null) hints++; seen = 0; helm = null; } else seen++;
    }
    @SubscribeEvent public static void out(ClientPlayerNetworkEvent.LoggingOut e) { open = held = false; helm = null; hints = 0; }

    // ------------------------------------------------------------ drawing

    private static void draw(GuiGraphics g, DeltaTracker d) {
        Minecraft mc = Minecraft.getInstance(); float dt = Math.min(3, d.getRealtimeDeltaTicks()); if (open) last = choices(); shown = Mth.clamp(shown + (open ? dt : -dt * 1.4f) / 2.6f, 0, 1);
        if (shown <= 0) { hint(g, mc); return; } int n = last.size(); if (n == 0) return;
        for (int i = 0; i < n; i++) swell[i] += ((open && i == pick ? 1 : 0) - swell[i]) * Math.min(1, dt * 0.45f);
        float k = 1 - (1 - shown) * (1 - shown) * (1 - shown), outer = Math.min(88, Math.min(g.guiWidth(), g.guiHeight()) * 0.4f), inner = outer * 0.42f; float s = 0.8f + 0.2f * k;
        PoseStack ps = g.pose(); ps.pushPose(); ps.translate(g.guiWidth() / 2f, g.guiHeight() / 2f, 300); ps.scale(s, s, 1); Font f = mc.font; float step = Mth.TWO_PI / n, gap = 1.6f;
        for (int i = 0; i < n; i++) {
            float w = swell[i], o = outer + 5 * w, a = i * step; Choice c = last.get(i);
            ring(g, inner, o, a - step / 2, a + step / 2, gap, mix(INK, GOLD, 0.3f * w), (0.74f + 0.1f * w) * k, mix(INK, GOLD, 0.6f * w), (0.86f + 0.06f * w) * k);
            ring(g, inner - 0.2f, inner + 1.4f + 1.2f * w, a - step / 2, a + step / 2, gap, GOLD, (0.35f + 0.65f * w) * k, GOLD, (0.35f + 0.65f * w) * k);
            // the order in force has a bright rim
            if (c.on) ring(g, o - 2.4f, o, a - step / 2, a + step / 2, gap, GOLD, 0.95f * k, GOLD, 0.95f * k);
        }
        // the middle: a dark disc, a mark that shows where the mouse points, and the ship's name
        ring(g, 0, inner - 3, 0, Mth.TWO_PI, 0, INK, 0.62f * k, INK, 0.78f * k); ring(g, inner - 4, inner - 3, 0, Mth.TWO_PI, 0, GOLD, 0.45f * k, GOLD, 0.45f * k);
        double r = Math.hypot(px, py); if (open && r > 3) { float a = (float) Math.atan2(px, -py), h = (float) Math.min(1, r / 13) * 0.16f; ring(g, inner - 7, inner - 4.6f, a - h, a + h, 0, PALE, 0.9f * k, PALE, 0.9f * k); }
        String name = helm != null && !helm.name().isEmpty() ? helm.name() : Component.translatable("endlessocean.orders.ship").getString(); lines(g, f, Component.literal(name), 0, -5, (int) (inner * 1.5f), GOLD, k);
        Component below = Component.translatable(pick >= 0 && pick < n ? "endlessocean.orders.let_go" : "endlessocean.orders.cancel"); small(g, f, below, 0, 9, DIM, k);
        for (int i = 0; i < n; i++) {
            Choice c = last.get(i); float w = swell[i], a = i * step, m = (inner + outer) / 2 + 2 + 3 * w, x = Mth.sin(a) * m, y = -Mth.cos(a) * m, z = 1 + 0.18f * w; int ink = !c.live ? DIM : w > 0.5f ? 0xFFFFFF : PALE;
            ps.pushPose(); ps.translate(x, y - 8, 0); ps.scale(z, z, 1); g.setColor(1, 1, 1, k * (c.live ? 1 : 0.4f)); com.mojang.blaze3d.systems.RenderSystem.enableBlend(); g.blit(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "textures/gui/orders/" + c.icon + ".png"), -8, -8, 0, 0, 16, 16, 16, 16); g.setColor(1, 1, 1, 1); ps.popPose();
            lines(g, f, Component.translatable(c.text), x, y + 9, (int) Math.min(50, m * step * 0.86f), ink, k);
        }
        ps.popPose();
    }
    /** Said in the first seconds at the wheel until somebody has used it. */
    private static void hint(GuiGraphics g, Minecraft mc) {
        if (hints >= 2 || seen < 25 || seen > 190 || mc.screen != null || mc.options.hideGui || !atWheel()) return; float a = Mth.clamp(Math.min(seen - 25, 190 - seen) / 15, 0, 1); if (a < 0.05f) return;
        Component c = Component.translatable("endlessocean.orders.hint", KEY.getTranslatedKeyMessage()); g.drawString(mc.font, c, (g.guiWidth() - mc.font.width(c)) / 2, g.guiHeight() - 60, argb(PALE, a), true);
    }
    private static void lines(GuiGraphics g, Font f, Component c, float x, float y, int wide, int color, float a) {
        List<FormattedCharSequence> l = f.split(c, wide); if (l.size() > 2) l = l.subList(0, 2); PoseStack ps = g.pose(); ps.pushPose(); ps.translate(x, y - (l.size() - 1) * 4, 0);
        for (int i = 0; i < l.size(); i++) g.drawString(f, l.get(i), -f.width(l.get(i)) / 2, i * 9 - 4, argb(color, a), true); ps.popPose();
    }
    private static void small(GuiGraphics g, Font f, Component c, float x, float y, int color, float a) { PoseStack ps = g.pose(); ps.pushPose(); ps.translate(x, y, 0); float z = Minecraft.getInstance().getWindow().getGuiScale() >= 3 ? 0.75f : 1; ps.scale(z, z, 1); if (f.width(c) * z < 66) g.drawString(f, c, -f.width(c) / 2, 0, argb(color, a), false); ps.popPose(); }

    /** A piece of a ring from angle a to b, clockwise from the top, gap wide apart from its neighbours, from one colour inside to another outside, with soft edges. */
    private static void ring(GuiGraphics g, float r0, float r1, float a, float b, float gap, int c0, float a0, int c1, float a1) {
        VertexConsumer v = g.bufferSource().getBuffer(RenderType.gui()); Matrix4f m = g.pose().last().pose(); int n = Math.max(2, (int) Math.ceil((b - a) * r1 / 3)); float e = 0.6f;
        int in = argb(c0, a0), out = argb(c1, a1), in0 = c0 & 0xFFFFFF, out0 = c1 & 0xFFFFFF;
        // the gap is as wide at the inner edge as at the outer one
        float i0 = gap / 2 / Math.max(1, r0), o0 = gap / 2 / r1;
        for (int i = 0; i < n; i++) {
            float t = i / (float) n, u = (i + 1) / (float) n, p0 = Mth.lerp(t, a + i0, b - i0), p1 = Mth.lerp(u, a + i0, b - i0), q0 = Mth.lerp(t, a + o0, b - o0), q1 = Mth.lerp(u, a + o0, b - o0);
            quad(v, m, r1, q0, out, r0, p0, in, r0, p1, in, r1, q1, out); quad(v, m, r1 + e, q0, out0, r1, q0, out, r1, q1, out, r1 + e, q1, out0); if (r0 > e) quad(v, m, r0, p0, in, r0 - e, p0, in0, r0 - e, p1, in0, r0, p1, in);
        }
        g.flush();
    }
    private static void quad(VertexConsumer v, Matrix4f m, float r0, float a0, int c0, float r1, float a1, int c1, float r2, float a2, int c2, float r3, float a3, int c3) { at(v, m, r0, a0, c0); at(v, m, r1, a1, c1); at(v, m, r2, a2, c2); at(v, m, r3, a3, c3); }
    private static void at(VertexConsumer v, Matrix4f m, float r, float a, int c) { v.addVertex(m, Mth.sin(a) * r, -Mth.cos(a) * r, 0).setColor(c); }
    /** The game draws text that is almost clear as if it were solid. */
    static int argb(int rgb, float a) { return Mth.clamp((int) (a * 255), 5, 255) << 24 | rgb & 0xFFFFFF; }
    static int mix(int a, int b, float t) { int r = 0; for (int s = 0; s <= 16; s += 8) r |= Math.round(Mth.lerp(t, a >> s & 255, b >> s & 255)) << s; return r; }
}
