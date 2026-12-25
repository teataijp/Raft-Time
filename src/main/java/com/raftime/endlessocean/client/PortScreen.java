package com.raftime.endlessocean.client;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.net.PortNet;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.*;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

/** The ledger on the Port Bench: ships on the left, the chosen one on the right with her picture, her state and what can be done with her. */
public class PortScreen extends Screen {
    private static final ResourceLocation PAPER = ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "textures/gui/port_bench.png");
    private static final int W = 316, H = 206, ROW = 26, ROWS = 6, LX = 14, LY = 30, LW = 116, RX = 142, RW = 160, INK = 0xFF3B2A1A, FADED = 0xFF8A6F4C, RED = 0xFF9C2F22, GREEN = 0xFF4E7A35;
    final BlockPos bench; private List<PortNet.Row> ships; private UUID chosen; private int top, age, x0, y0; private Component word; private long wordAt; private Button store, summon;

    public PortScreen(BlockPos bench, List<PortNet.Row> ships) { super(Component.translatable("endlessocean.port.title")); this.bench = bench; this.ships = ships; if (!ships.isEmpty()) chosen = ships.get(0).id(); }
    void fill(List<PortNet.Row> l) { ships = l; if (pick() == null) chosen = l.isEmpty() ? null : l.get(0).id(); top = Mth.clamp(top, 0, Math.max(0, l.size() - ROWS)); buttons(); }
    void say(Component c) { word = c; wordAt = Util.getMillis(); }
    private PortNet.Row pick() { for (PortNet.Row r : ships) if (r.id().equals(chosen)) return r; return null; }
    private static Component t(String k, Object... a) { return Component.translatable("endlessocean.port." + k, a); }

    @Override protected void init() {
        x0 = (width - W) / 2; y0 = (height - H) / 2;
        store = addRenderableWidget(new Plank(x0 + RX, y0 + 150, 76, t("store"), b -> order(1))); summon = addRenderableWidget(new Plank(x0 + RX + 84, y0 + 150, 76, t("summon"), b -> order(2))); buttons();
    }
    private void buttons() { if (store == null) return; PortNet.Row r = pick(); store.active = r != null && r.busy().isEmpty() && r.noStore().isEmpty(); summon.active = r != null && r.busy().isEmpty() && r.noSummon().isEmpty(); }
    private void order(int n) { if (chosen != null) { word = null; PacketDistributor.sendToServer(new PortNet.Order(bench, chosen, n)); } }
    @Override public void tick() { if (++age % 20 == 0) PacketDistributor.sendToServer(new PortNet.Order(bench, chosen == null ? Util.NIL_UUID : chosen, 0)); if (minecraft.player == null || !minecraft.player.isAlive() || minecraft.player.position().distanceTo(com.raftime.endlessocean.ship.Ships.worldCenter(minecraft.level, bench)) > 10) onClose(); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean keyPressed(int k, int s, int m) { if (super.keyPressed(k, s, m)) return true; if (minecraft.options.keyInventory.matches(k, s)) { onClose(); return true; } return false; }

    @Override public boolean mouseClicked(double mx, double my, int b) {
        int i = row(mx, my); if (i >= 0 && b == 0) { chosen = ships.get(i).id(); word = null; buttons(); minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1.1f, 0.5f)); return true; }
        return super.mouseClicked(mx, my, b);
    }
    private int row(double mx, double my) { if (mx < x0 + LX || mx >= x0 + LX + LW || my < y0 + LY || my >= y0 + LY + ROW * ROWS) return -1; int i = top + (int) (my - y0 - LY) / ROW; return i < ships.size() ? i : -1; }
    @Override public boolean mouseScrolled(double mx, double my, double dx, double dy) { top = Mth.clamp(top - (int) Math.signum(dy), 0, Math.max(0, ships.size() - ROWS)); return true; }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { super.renderBackground(g, mx, my, pt); g.blit(PAPER, x0, y0, 0, 0, W, H, 512, 256); }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt); g.drawString(font, title, x0 + LX + 2, y0 + 14, INK, false);
        if (ships.isEmpty()) { wrap(g, t("none"), x0 + LX + 4, y0 + LY + 8, LW - 8, 8, FADED); wrap(g, t("none.hint"), x0 + RX + 8, y0 + 50, RW - 16, 8, FADED); return; }
        int over = row(mx, my);
        for (int k = 0; k < ROWS && top + k < ships.size(); k++) {
            PortNet.Row r = ships.get(top + k); int x = x0 + LX, y = y0 + LY + k * ROW; boolean on = r.id().equals(chosen);
            if (on) { g.fill(x, y, x + LW, y + ROW - 1, 0x40A06A28); g.fill(x, y, x + 2, y + ROW - 1, RED); g.renderOutline(x, y, LW, ROW - 1, 0x806E4824); } else if (over == top + k) g.fill(x, y, x + LW, y + ROW - 1, 0x22603A14);
            g.drawString(font, cut(r.name(), LW - (r.mine() ? 10 : 22)), x + 5, y + 4, INK, false); if (!r.mine()) g.blit(PAPER, x + LW - 16, y + 4, 316, 68, 11, 9, 512, 256);
            small(g, where(r), x + 5, y + 15, r.stored() ? FADED : GREEN);
        }
        if (ships.size() > ROWS) { int all = ROW * ROWS, h = Math.max(12, all * ROWS / ships.size()), y = y0 + LY + (all - h) * top / (ships.size() - ROWS); g.fill(x0 + LX + LW + 2, y, x0 + LX + LW + 4, y + h, 0x88603A14); }
        PortNet.Row r = pick(); if (r != null) card(g, r, mx, my);
    }

    private Component where(PortNet.Row r) { return r.stored() ? t("is.stored") : r.distance() >= 0 ? t("is.near", r.distance()) : t("is.far", place(r.dimension())); }
    private static Component place(String id) { return Component.literal(switch (id) { case "minecraft:overworld" -> "Overworld"; case "minecraft:the_nether" -> "Nether"; case "minecraft:the_end" -> "End"; default -> id.substring(id.indexOf(':') + 1).replace('_', ' '); }); }

    private void card(GuiGraphics g, PortNet.Row r, int mx, int my) {
        int x = x0 + RX, y = y0 + 14; g.drawString(font, cut(r.name(), RW), x + (RW - Math.min(RW, font.width(r.name()))) / 2, y, INK, false);
        picture(g, r, x + 4, y + 13, RW - 8, 66);
        int ly = y + 85; small(g, r.mine() ? t("size", r.blocks()) : t("size.of", r.blocks(), r.owner()), x + 2, ly, INK); small(g, where(r), x + 2, ly + 10, r.stored() ? FADED : GREEN);
        Component crew = r.crew() == 0 ? t("crew.none") : t("crew", r.crew()); small(g, crew, x + 2, ly + 20, INK); if (r.plated()) small(g, t("plated"), x + 2, ly + 30, INK);
        // her condition as a gauge, with the water she carries under it
        int gx = x + 92, gw = 66, k = Math.round((gw - 2) * r.condition() / 100f); small(g, t("condition", r.condition()), gx, ly, INK); g.fill(gx, ly + 9, gx + gw, ly + 14, 0xFF6B4A2B); g.fill(gx + 1, ly + 10, gx + 1 + k, ly + 13, r.condition() > 66 ? GREEN : r.condition() > 33 ? 0xFFB98A2E : RED);
        if (r.water() > 0) small(g, t("water", r.water()), gx, ly + 18, 0xFF2F5F8A);
        boolean fresh = word != null && Util.getMillis() - wordAt < 8000; Component say = r.busy().isPresent() ? r.busy().get() : fresh ? word : null; int color = r.busy().isPresent() ? GREEN : INK;
        if (say == null) { if (store.isMouseOver(mx, my) && r.noStore().isPresent()) say = r.noStore().get(); else if (summon.isMouseOver(mx, my) && r.noSummon().isPresent()) say = r.noSummon().get(); else if (r.noSummon().isPresent()) say = r.noSummon().get(); else if (!r.stored() && r.noStore().isPresent()) say = r.noStore().get(); else say = store.isMouseOver(mx, my) ? t("store.hint") : summon.isMouseOver(mx, my) ? t("summon.hint") : null; color = !store.active && store.isMouseOver(mx, my) || !summon.active ? RED : FADED; }
        if (say != null) wrap(g, say, x + 2, y0 + 173, RW - 4, 3, color);
    }

    /** The ship from the side in the colours of a map, afloat on a line of water. */
    private void picture(GuiGraphics g, PortNet.Row r, int x, int y, int w, int h) {
        if (r.w() <= 0 || r.picture().length != r.w() * r.h()) { Component c = t("no_picture"); small(g, c, x + 8, y + h / 2 - 3, FADED); return; }
        int k = Mth.clamp(Math.min((w - 12) / r.w(), (h - 10) / r.h()), 1, 6), px = x + (w - r.w() * k) / 2, py = y + h - 7 - r.h() * k; byte[] p = r.picture();
        for (int c = 0; c < r.h(); c++) for (int a = 0; a < r.w(); ) {
            int id = p[c * r.w() + a] & 63, b = a + 1; while (b < r.w() && (p[c * r.w() + b] & 63) == id) b++;
            if (id != 0) { int q = MapColor.byId(id).col; boolean lit = c == 0 || (p[(c - 1) * r.w() + a] & 63) == 0; q = shade(q, lit ? 1 : 0.86f); g.fill(px + a * k, py + c * k, px + b * k, py + c * k + k, q); }
            a = b;
        }
        for (int a = 0; a < w - 6; a++) { int up = Mth.floor(Math.sin(a * 0.42) * 1.1 + 0.5); g.fill(x + 3 + a, y + h - 8 - Math.max(0, k / 2) + up, x + 4 + a, y + h - 3, 0x9A3E7391); }
    }
    private static int shade(int rgb, float f) { return 0xFF000000 | (int) ((rgb >> 16 & 255) * f) << 16 | (int) ((rgb >> 8 & 255) * f) << 8 | (int) ((rgb & 255) * f); }

    private FormattedCharSequence cut(Component c, int w) { return font.width(c) <= w ? c.getVisualOrderText() : net.minecraft.locale.Language.getInstance().getVisualOrder(FormattedText.composite(font.substrByWidth(c, w - font.width("...")), FormattedText.of("..."))); }
    private void small(GuiGraphics g, Component c, int x, int y, int color) { g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(0.8f, 0.8f, 1); g.drawString(font, c, 0, 0, color, false); g.pose().popPose(); }
    private void wrap(GuiGraphics g, Component c, int x, int y, int w, int most, int color) { int i = 0; for (FormattedCharSequence s : font.split(c, (int) (w / 0.8f))) { if (i >= most) break; g.pose().pushPose(); g.pose().translate(x, y + i++ * 8, 0); g.pose().scale(0.8f, 0.8f, 1); g.drawString(font, s, 0, 0, color, false); g.pose().popPose(); } }

    /** A wooden button in the manner of the desk. */
    private static final class Plank extends Button {
        Plank(int x, int y, int w, Component c, OnPress p) { super(x, y, w, 18, c, p, DEFAULT_NARRATION); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int v = !active ? 118 : isHoveredOrFocused() ? 99 : 80; g.blit(PAPER, getX(), getY(), 316, v, width - 4, height, 512, 256); g.blit(PAPER, getX() + width - 4, getY(), 428, v, 4, height, 512, 256);
            var f = net.minecraft.client.Minecraft.getInstance().font; g.drawString(f, getMessage(), getX() + (width - f.width(getMessage())) / 2, getY() + 5, active ? 0xFFF6E6C2 : 0xFFA08C70, active);
        }
    }
}
