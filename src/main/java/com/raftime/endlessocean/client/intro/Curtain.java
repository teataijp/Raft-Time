package com.raftime.endlessocean.client.intro;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Takes keys and mouse while the film runs, so that nothing else does. It draws nothing: the film lies over the whole finished picture. */
public final class Curtain extends Screen {
    Curtain() { super(Component.empty()); }
    @Override protected void init() { GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN); }
    @Override public void removed() { if (!minecraft.mouseHandler.isMouseGrabbed()) GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL); }
    @Override public void render(GuiGraphics g, int x, int y, float pt) {}
    @Override public void renderBackground(GuiGraphics g, int x, int y, float pt) {}
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean keyPressed(int key, int scan, int mods) { Opening.touched(); return true; }
    @Override public boolean mouseClicked(double x, double y, int b) { Opening.touched(); return true; }
}
