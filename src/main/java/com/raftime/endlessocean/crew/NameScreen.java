package com.raftime.endlessocean.crew;

import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** A line to write the ship's name on. */
final class NameScreen extends Screen {
    private final String was; private EditBox line;
    NameScreen(String was) { super(Component.translatable(was.isEmpty() ? "endlessocean.orders.name" : "endlessocean.orders.rename")); this.was = was; }
    @Override protected void init() {
        String now = line == null ? was : line.getValue(); int x = width / 2 - 100, y = height / 2 - 34; line = new EditBox(font, x + 12, y + 28, 176, 18, title); line.setMaxLength(32); line.setValue(now); line.setHint(Component.translatable("endlessocean.name.hint")); addRenderableWidget(line); setInitialFocus(line);
        addRenderableWidget(new Plate(x + 12, y + 52, 86, 16, Component.translatable("endlessocean.name.paint"), this::done)); addRenderableWidget(new Plate(x + 102, y + 52, 86, 16, Component.translatable("gui.cancel"), this::onClose));
    }
    private void done() { PacketDistributor.sendToServer(new CrewNet.Name(line.getValue().strip())); onClose(); }
    @Override public boolean keyPressed(int k, int s, int m) { if (k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER) { done(); return true; } return super.keyPressed(k, s, m); }
    @Override public boolean isPauseScreen() { return false; }
    // the sea stays in sight behind it
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { int x = width / 2 - 100, y = height / 2 - 34; ShipScreen.plate(g, x, y, 200, 78); g.drawCenteredString(font, title, width / 2, y + 10, 0xFF000000 | ActionWheel.GOLD); }

    /** A button in the look of the ship's own windows. */
    static final class Plate extends net.minecraft.client.gui.components.AbstractButton {
        private final Runnable act; Plate(int x, int y, int w, int h, Component c, Runnable act) { super(x, y, w, h, c); this.act = act; }
        @Override public void onPress() { act.run(); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) { boolean on = isHoveredOrFocused(); g.fill(getX(), getY(), getX() + width, getY() + height, on ? 0xE03A3324 : 0xE0162229); g.renderOutline(getX(), getY(), width, height, 0xFF000000 | (on ? ActionWheel.GOLD : 0x5E5A48)); g.drawCenteredString(net.minecraft.client.Minecraft.getInstance().font, getMessage(), getX() + width / 2, getY() + (height - 8) / 2, 0xFF000000 | ActionWheel.PALE); }
        @Override protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput o) { defaultButtonNarrationText(o); }
    }
}
