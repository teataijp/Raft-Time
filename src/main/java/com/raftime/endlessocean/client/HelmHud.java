package com.raftime.endlessocean.client;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.ship.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.Locale;

/** A small panel in the lower right corner, a sixth of the picture wide at most, for whoever holds the wheel: compass, speed, rudder, sails, anchor and leaks. */
final class HelmHud {
    private HelmHud() {}
    private static final int WIDE = 146, HIGH = 58, GOLD = 0xD8B36A, PALE = 0xE9E4D6, DIM = 0x9FA9AE, RED = 0xF07A5A;
    private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    private static float alpha; private static boolean told;

    static void register(RegisterGuiLayersEvent e) { e.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "helm"), HelmHud::draw); }

    private static void draw(GuiGraphics g, DeltaTracker d) {
        Minecraft mc = Minecraft.getInstance(); if (mc.player == null || mc.level == null || mc.options.hideGui || !EOConfig.HELM_HUD.get()) return; BlockPos w = CrewPoses.wheel(mc.player); ClientState.Seen q = w == null ? null : ClientState.at(w); var s = q == null ? null : q.sub();
        if (s == null) { alpha = 0; if (told && w == null) { told = false; EOConfig.HELM_HINTS.set(Math.min(3, EOConfig.HELM_HINTS.get() + 1)); EOConfig.HELM_HINTS.save(); } return; } float pt = d.getGameTimeDeltaPartialTick(false); alpha = Math.min(1, alpha + d.getRealtimeDeltaTicks() * 0.12f); if (alpha < 0.05f) return;
        float size = Mth.clamp(g.guiWidth() * 0.17f / WIDE, 0.62f, 0.75f); int x = 0, y = 0, sx = g.guiWidth() - Mth.ceil(WIDE * size) - 4, sy = g.guiHeight() - Mth.ceil(HIGH * size) - (sx < g.guiWidth() / 2 + 93 ? 50 : 4);
        g.pose().pushPose(); g.pose().translate(sx, sy, 0); g.pose().scale(size, size, 1); Font f = mc.font; g.fill(x, y, x + WIDE, y + HIGH, color(0x0D171D, 0.45f)); g.fill(x, y, x + WIDE, y + 1, color(GOLD, 0.8f));
        // the compass runs under a fixed mark; north is up on every map, which is 180 in the game's own count
        double head = HelmRig.wrap(-Math.toDegrees(ShipPhysics.heading(s.renderPose(pt), q.facing())) + 180); if (head < 0) head += 360; int mid = x + WIDE / 2; g.enableScissor(sx + Mth.ceil(3 * size), sy, sx + Mth.floor((WIDE - 3) * size), sy + Mth.ceil(16 * size)); // knows nothing of the scale
        for (int a = 0; a < 360; a += 15) { double off = HelmRig.wrap(a - head) * 0.75; if (Math.abs(off) > WIDE / 2.0) continue; float fade = (float) Math.min(1, 1.15 - Math.abs(off) / (WIDE / 2.0)); int px = mid + (int) Math.round(off); if (a % 45 == 0) { String n = POINTS[a / 45]; g.drawString(f, n, px - f.width(n) / 2, y + 5, color(a % 90 == 0 ? PALE : DIM, fade), false); } else g.fill(px, y + 8, px + 1, y + 11, color(DIM, fade * 0.8f)); }
        g.disableScissor(); g.fill(mid, y + 1, mid + 1, y + 4, color(GOLD, 1)); g.fill(mid - 1, y + 1, mid + 2, y + 2, color(GOLD, 1));
        text(g, f, Component.translatable("endlessocean.helm.speed", String.format(Locale.ROOT, "%.1f", Math.abs(q.speed) < 0.05 ? 0 : Math.abs(q.speed))), x + 6, y + 19, PALE); text(g, f, Component.literal(Math.round(head) % 360 + "°"), x + WIDE - 6 - f.width(Math.round(head) % 360 + "°"), y + 19, DIM);
        // rudder
        int bar = WIDE - 12, r = Math.round(Mth.lerp(pt, q.rudderOld, q.rudder) * bar / 2); g.fill(x + 6, y + 30, x + 6 + bar, y + 32, color(PALE, 0.18f)); g.fill(mid + Math.min(0, r), y + 30, mid + Math.max(1, r), y + 32, color(GOLD, 1)); g.fill(mid, y + 29, mid + 1, y + 33, color(PALE, 0.7f));
        int[] sails = HelmCamera.sails(mc, s); text(g, f, sails[1] == 0 ? Component.translatable("endlessocean.helm.no_sails") : Component.translatable("endlessocean.helm.sails", sails[0], sails[1]), x + 6, y + 36, sails[0] > 0 ? PALE : DIM);
        Net.Ship is = q.is; String anchor = is.holding() ? "holds" : is.down() ? "falling" : is.anchor() > 0.01 ? "rising" : "up"; Component a = Component.translatable("endlessocean.helm.anchor." + anchor); text(g, f, a, x + WIDE - 6 - f.width(a), y + 36, anchor.equals("up") ? DIM : GOLD);
        HullProfile h = Ships.profile(s); int holes = is.holes().length, full = Float.isNaN(h.flood) || h.hold <= 0 ? 0 : (int) Math.round(Math.min(1, h.below(h.flood) / h.hold) * 100); boolean fine = holes == 0 && full == 0;
        text(g, f, fine ? Component.translatable("endlessocean.helm.sound") : Component.translatable("endlessocean.helm.leaks", holes), x + 6, y + 46, fine ? DIM : RED); if (full > 0) { Component c = Component.translatable("endlessocean.helm.flooded", full); text(g, f, c, x + WIDE - 6 - f.width(c), y + 46, RED); }
        g.pose().popPose();
        // up in the sky, for a few seconds, the first three times ever
        double t = HelmCamera.held(); if (EOConfig.HELM_HINTS.get() >= 3 || t > 7 || !HelmCamera.active() || mc.screen != null) return; told = true; float k = (float) Mth.clamp(Math.min(t - 1.5, 7 - t), 0, 1) * 0.85f; if (k < 0.05f) return;
        Component c = Component.translatable("endlessocean.helm.hint", mc.options.keyTogglePerspective.getTranslatedKeyMessage(), mc.options.keyShift.getTranslatedKeyMessage()); g.pose().pushPose(); g.pose().translate(g.guiWidth() / 2f, 28, 0); g.pose().scale(0.75f, 0.75f, 1); g.drawString(f, c, -f.width(c) / 2, 0, color(PALE, k), true); g.pose().popPose();
    }
    private static void text(GuiGraphics g, Font f, Component c, int x, int y, int color) { g.drawString(f, c, x, y, color(color, 1), false); }
    /** The game draws text that is almost clear as if it were solid, so it never gets quite there. */
    private static int color(int rgb, float a) { return Mth.clamp((int) (a * alpha * 255), 5, 255) << 24 | rgb; }
}
