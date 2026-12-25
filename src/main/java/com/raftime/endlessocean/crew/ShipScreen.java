package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.Reg;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/** The ship's menu on the screen, in the colours of the helm: everything drawn from plain areas, so it is sharp at any size. */
final class ShipScreen extends AbstractContainerScreen<ShipMenu> {
    private static final int GOLD = ActionWheel.GOLD, PALE = ActionWheel.PALE, DIM = ActionWheel.DIM, GREEN = 0x8FCB8A, RED = 0xF07A5A, BLUE = 0x7DB7D8;
    ShipScreen(ShipMenu m, Inventory inv, Component t) { super(m, inv, t); imageWidth = ShipMenu.WIDE; imageHeight = ShipMenu.HIGH; }

    /** A dark plate with a gold line along the top, as the helm's display has it. */
    static void plate(GuiGraphics g, int x, int y, int w, int h) { g.fillGradient(x, y, x + w, y + h, 0xEC14222A, 0xF20A1217); g.renderOutline(x, y, w, h, 0xFF3A4246); g.fill(x, y, x + w, y + 1, 0xFF000000 | GOLD); g.fill(x + 2, y + 2, x + w - 2, y + 3, 0x30D8B36A); }
    private static void well(GuiGraphics g, int x, int y, int rim) { g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF000000 | rim); g.fill(x, y, x + 16, y + 16, 0xFF0A1115); }

    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos; plate(g, x, y, imageWidth, imageHeight); CrewNet.Book b = menu.book; g.fill(x + 10, y + 20, x + imageWidth - 10, y + 21, 0x40D8B36A); g.fill(x + 10, y + ShipMenu.BAG_Y - 8, x + imageWidth - 10, y + ShipMenu.BAG_Y - 7, 0x40D8B36A);
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i); int sx = x + s.x, sy = y + s.y; if (!(s instanceof ShipMenu.Place p)) { well(g, sx, sy, i == 0 ? 0x6B5C3C : 0x2A3439); continue; }
            int most = b == null ? 0 : b.figures()[8], room = menu.room(), state = b == null ? 0 : b.berths().get(p.i).state(); boolean full = s.hasItem();
            well(g, sx, sy, full ? tint(state) : p.i < room ? 0x6B5C3C : 0x222B30); if (full || p.i < room) continue;
            // locked berths say how large the ship has to be; those of Echoes that signed on alone show a hand
            if (p.i < most) g.drawCenteredString(font, "✔", sx + 8, sy + 4, 0xFF000000 | GREEN); else if (b != null && b.needs()[p.i] > 0) { String n = "" + b.needs()[p.i]; var ps = g.pose(); ps.pushPose(); ps.translate(sx + 8, sy + 5, 0); if (n.length() > 2) ps.scale(0.75f, 0.75f, 1); g.drawString(font, n, -font.width(n) / 2, 0, 0xFF55606A, false); ps.popPose(); }
        }
        if (menu.getSlot(0).getItem().isEmpty()) g.renderFakeItem(Reg.NETHERITE_HULL.get().getDefaultInstance(), x + ShipMenu.HULL_X, y + ShipMenu.HULL_Y); if (menu.getSlot(0).getItem().isEmpty()) { g.pose().pushPose(); g.pose().translate(0, 0, 200); g.fill(x + ShipMenu.HULL_X, y + ShipMenu.HULL_Y, x + ShipMenu.HULL_X + 16, y + ShipMenu.HULL_Y + 16, 0xC00A1115); g.pose().popPose(); }
        if (b == null) return; int[] f = b.figures(); int ly = y + 26, lx = x + 12, w = 98;
        bar(g, lx, ly, w, Component.translatable("endlessocean.menu.hull"), f[2] + "%", f[2] / 100f, f[2] > 85 ? GREEN : f[2] > 60 ? GOLD : RED);
        bar(g, lx, ly + 16, w, Component.translatable("endlessocean.menu.water"), f[5] + "%", f[5] / 100f, BLUE);
        row(g, lx, ly + 32, w, "endlessocean.menu.holes", f[4] + "", f[4] > 0 ? RED : DIM); row(g, lx, ly + 42, w, "endlessocean.menu.speed", String.format(Locale.ROOT, "%.1f", Math.abs(b.speed()) < 0.05 ? 0 : Math.abs(b.speed())), PALE);
        row(g, lx, ly + 52, w, "endlessocean.menu.sails", f[6] + " / " + f[7], f[6] > 0 ? PALE : DIM); row(g, lx, ly + 62, w, "endlessocean.menu.size", f[0] + "", PALE); row(g, lx, ly + 72, w, "endlessocean.menu.weight", f[1] + "", PALE);
    }
    /** The rim of a berth tells from afar whether all is well with it. */
    private static int tint(int state) { return switch (state) { case Berths.ABOARD -> GREEN; case Berths.FALLEN, Berths.NO_RELIC, Berths.NO_FUEL, Berths.LIMIT, Berths.NO_ROOM -> RED; case Berths.COMING -> GOLD; default -> 0x66747C; }; }
    private void row(GuiGraphics g, int x, int y, int w, String key, String val, int color) { g.drawString(font, Component.translatable(key), x, y, 0xFF000000 | DIM, false); g.drawString(font, val, x + w - font.width(val), y, 0xFF000000 | color, false); }
    private void bar(GuiGraphics g, int x, int y, int w, Component c, String val, float t, int color) {
        g.drawString(font, c, x, y, 0xFF000000 | DIM, false); g.drawString(font, val, x + w - font.width(val), y, 0xFF000000 | color, false); g.fill(x, y + 10, x + w, y + 12, 0xFF1E292F); g.fill(x, y + 10, x + Math.round(w * Mth.clamp(t, 0, 1)), y + 12, 0xFF000000 | color);
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        CrewNet.Book b = menu.book; String name = b == null || b.name().isEmpty() ? Component.translatable("endlessocean.orders.ship").getString() : b.name(); g.drawString(font, font.plainSubstrByWidth(name, 200), 12, 8, 0xFF000000 | GOLD, false);
        if (b != null && b.repairs()) { Component c = Component.translatable("endlessocean.orders.repairs"); g.drawString(font, c, imageWidth - 12 - font.width(c), 8, 0xFF000000 | DIM, false); }
        g.drawString(font, Component.translatable("endlessocean.menu.fitting"), ShipMenu.HULL_X + 22, ShipMenu.HULL_Y + 4, 0xFF000000 | DIM, false);
        if (!menu.crewed) { int y = 40; for (var l : font.split(Component.translatable("endlessocean.menu.no_echoes"), 100)) { g.drawString(font, l, ShipMenu.CREW_X, y, 0xFF000000 | DIM, false); y += 10; } return; }
        // summoners all look alike, so each berth shows in its corner whose relic lies in it
        for (Slot s : menu.slots) if (s instanceof ShipMenu.Place && s.hasItem()) { var in = s.getItem().get(net.minecraft.core.component.DataComponents.CONTAINER); ItemStack r = in == null || in.getSlots() <= 7 ? ItemStack.EMPTY : in.getStackInSlot(7); if (r.isEmpty()) continue; var ps = g.pose(); ps.pushPose(); ps.translate(s.x + 7, s.y + 7, 160); ps.scale(0.65f, 0.65f, 0.65f); g.renderFakeItem(r, 0, 0); ps.popPose(); }
        int have = 0; if (b != null) { have = b.guests().size(); for (CrewNet.Berth q : b.berths()) if (!q.owner().isEmpty()) have++; }
        g.drawString(font, Component.translatable("endlessocean.menu.crew"), ShipMenu.CREW_X, 25, 0xFF000000 | DIM, false); String n = b == null ? "" : have + " / " + b.figures()[8]; g.drawString(font, n, ShipMenu.CREW_X + 94 - font.width(n), 25, 0xFF000000 | PALE, false);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) { super.render(g, mx, my, pt); renderTooltip(g, mx, my); }
    // the ship and the sea stay in sight around the menu
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { renderBg(g, pt, mx, my); }
    @Override public boolean isPauseScreen() { return false; }

    private Component line(String key, ChatFormatting c, Object... a) { return Component.translatable(key, a).withStyle(c); }
    @Override protected List<Component> getTooltipFromContainerItem(ItemStack s) { List<Component> t = new ArrayList<>(super.getTooltipFromContainerItem(s)); if (hoveredSlot instanceof ShipMenu.Place p) t.addAll(1, about(p)); return t; }
    private List<Component> about(ShipMenu.Place p) {
        List<Component> t = new ArrayList<>(); CrewNet.Book b = menu.book; if (b == null) return t; CrewNet.Berth q = b.berths().get(p.i);
        if (p.hasItem()) {
            String[] says = {"coming", "aboard", "fallen", "resting", "no_relic", "no_fuel", "limit", "away", "coming", "no_room"}; t.add(line("endlessocean.berth." + says[Mth.clamp(q.state(), 0, 9)], q.state() == Berths.ABOARD ? ChatFormatting.GREEN : ChatFormatting.GOLD, q.secs()));
            if (q.yours()) t.add(line("endlessocean.berth.open", ChatFormatting.GRAY)); else { t.add(line("endlessocean.berth.of", ChatFormatting.GRAY, q.owner())); if (b.mine()) t.add(line("endlessocean.berth.send", ChatFormatting.GRAY)); } return t;
        }
        int most = b.figures()[8]; if (p.i < menu.room()) t.add(line("endlessocean.berth.empty", ChatFormatting.WHITE)); else if (p.i < most) { t.add(b.guests().get(Math.min(b.guests().size() - 1, p.i - menu.room())).copy().withStyle(ChatFormatting.GREEN)); t.add(line("endlessocean.berth.guest", ChatFormatting.GRAY)); }
        else t.add(b.needs()[p.i] == 0 ? line("endlessocean.berth.never", ChatFormatting.GRAY) : line("endlessocean.berth.locked", ChatFormatting.GRAY, b.needs()[p.i])); return t;
    }
    @Override protected void renderTooltip(GuiGraphics g, int mx, int my) {
        if (menu.getCarried().isEmpty() && hoveredSlot != null && !hoveredSlot.hasItem()) { if (hoveredSlot instanceof ShipMenu.Place p) { g.renderComponentTooltip(font, about(p), mx, my); return; } if (hoveredSlot.index == 0) { g.renderComponentTooltip(font, List.of(Component.translatable("endlessocean.menu.fitting"), line("endlessocean.menu.fitting_empty", ChatFormatting.GRAY)), mx, my); return; } }
        super.renderTooltip(g, mx, my);
    }
    /** A right click on an Echo opens its own window; the ship's people send somebody else's Echo home with a left click. */
    @Override public boolean mouseClicked(double mx, double my, int button) {
        ShipMenu.Place p = null; for (Slot s : menu.slots) if (s instanceof ShipMenu.Place q && isHovering(s.x, s.y, 16, 16, mx, my)) p = q;
        if (p != null && p.hasItem() && menu.getCarried().isEmpty() && menu.book != null) {
            boolean yours = menu.book.berths().get(p.i).yours(); int id = button == 1 && yours ? ShipMenu.SHOW + p.i : button == 0 && !yours && menu.book.mine() ? ShipMenu.BACK + p.i : 0;
            if (id > 0) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); return true; }
        }
        return super.mouseClicked(mx, my, button);
    }
}
